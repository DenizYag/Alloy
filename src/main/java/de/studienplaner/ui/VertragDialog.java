package de.studienplaner.ui;

import de.studienplaner.model.VertragDanach;
import de.studienplaner.model.VertragKuendigung;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.DialogFrage;
import de.studienplaner.service.FensterText;
import de.studienplaner.service.FinanzMuster;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.VertragText;
import de.studienplaner.service.VertragsFrist;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Runde 17: das Fenster „Vertrag“ (Reiter Verträge: ✎, „Neuer Vertrag“, „Übernehmen“), gebaut wie {@link BudgetFenster}. Anbieter, Betrag,
 * Rhythmus, Kategorie, Beginn, Mindestlaufzeit bis, Kündigungsfrist und „Danach“; „Kündigen bis“ und „Nächste Verlängerung“ rechnet
 * {@link VertragsFrist}. Speichern ändert die EINE monatliche Buchung ({@link LebenService#vertragSpeichern}); ✕ nimmt nur die Vertragsdaten weg.
 */
final class VertragDialog {

    private final Stage fenster = new Stage();
    private final LebenService dienst;
    private final Long profilId;
    private final Long id;
    private final Runnable gespeichert;
    // ohne private: der Test füllt die Felder
    final TextField name = new TextField();
    final TextField betrag = new TextField();
    final ComboBox<FinanzMuster.Rhythmus> rhythmus = new ComboBox<>();
    final ComboBox<String> kategorie = new ComboBox<>();
    final DatePicker beginn = new DatePicker();
    final DatePicker mindestBis = new DatePicker();
    final ComboBox<VertragKuendigung> kuendigung = new ComboBox<>();
    final ComboBox<VertragDanach> danach = new ComboBox<>();
    final Label kuendigenBis = new Label();
    final Label verlaengerung = new Label();
    private final Formularbausteine.GrundKnopf speichern;
    private boolean bereit;
    private String ausgang;

    private VertragDialog(LebenService dienst, Long profilId, Long id, Runnable gespeichert) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.id = id;
        this.gespeichert = gespeichert;
        Button knopf = new Button(FensterText.SPEICHERN);
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> speichern());
        speichern = new Formularbausteine.GrundKnopf(knopf);
    }

    /** @param id die Buchung (auch eine ohne Vertrag, Vorschlag „Laufzeit fehlt“); null = neuer Vertrag */
    static VertragDialog zeigen(Window besitzer, LebenService dienst, Long profilId, Long id, Runnable gespeichert) {
        VertragDialog d = new VertragDialog(dienst, profilId, id, gespeichert);
        d.aufbauen(besitzer);
        d.fenster.show();
        return d;
    }

    static VertragDialog fuerTest(LebenService dienst, Long profilId, Long id, Runnable gespeichert) {
        VertragDialog d = new VertragDialog(dienst, profilId, id, gespeichert);
        d.aufbauen(null);
        return d;
    }

    private void aufbauen(Window besitzer) {
        VertragsFrist.Daten d = id == null ? new VertragsFrist.Daten("", null, FinanzMuster.Rhythmus.MONATLICH, null, dienst.heute(), null,
                VertragKuendigung.EIN_MONAT, VertragDanach.MONATLICH) : dienst.vertragDaten(profilId, id);
        name.setText(d.name());
        betrag.setText(d.betrag() == null ? "" : Formularbausteine.geldText(d.betrag().toPlainString()).orElse(""));
        Formularbausteine.geldFeld(betrag);
        Formularbausteine.feldBreite(betrag, Formularbausteine.Feldbreite.MITTEL);
        rhythmus.setConverter(text(FinanzMuster.Rhythmus::text));
        rhythmus.getItems().setAll(VertragsFrist.RHYTHMEN);
        rhythmus.setValue(d.rhythmus());
        rhythmus.setTooltip(TooltipFabrik.geteilt(VertragText.RHYTHMUS_HILFE));
        List<String> kategorien = new ArrayList<>(dienst.kategorien(profilId));
        if (d.kategorie() != null && !kategorien.contains(d.kategorie())) {
            kategorien.add(d.kategorie());
        }
        kategorie.getItems().setAll(kategorien);
        Formularbausteine.platzhalterAuswahl(kategorie, VertragText.KATEGORIE_WAEHLEN);
        kategorie.setValue(d.kategorie());
        KalenderFormular.datumFeldEinrichten(beginn);
        KalenderFormular.datumFeldEinrichten(mindestBis);
        KalenderFormular.datumSetzen(beginn, d.beginn());
        KalenderFormular.datumSetzen(mindestBis, d.mindestBis());
        Formularbausteine.optional(mindestBis, VertragText.MINDEST_HILFE);
        kuendigung.setConverter(text(VertragText::kuendigung));
        kuendigung.getItems().setAll(VertragKuendigung.values());
        kuendigung.setValue(d.kuendigung());
        danach.setConverter(text(VertragText::danach));
        danach.getItems().setAll(VertragDanach.values());
        danach.setValue(d.danach());
        danach.setTooltip(TooltipFabrik.geteilt(VertragText.DANACH_HILFE));
        for (TextField t : List.of(name, betrag, beginn.getEditor(), mindestBis.getEditor())) {
            t.textProperty().addListener((o, a, n) -> pruefen());
        }
        for (ComboBox<?> c : List.of(rhythmus, kategorie, kuendigung, danach)) {
            c.valueProperty().addListener((o, a, n) -> pruefen());
        }
        beginn.valueProperty().addListener((o, a, n) -> pruefen());
        mindestBis.valueProperty().addListener((o, a, n) -> pruefen());

        Button abbrechen = new Button(FensterText.ABBRECHEN);
        abbrechen.setOnAction(e -> schliessenFragen());
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox knoepfe = new HBox(8, speichern, abbrechen, luecke);
        if (id != null) {
            Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, VertragText.ENTFERNEN, Formularbausteine.SYMBOL_ROT);
            weg.setOnAction(e -> entfernen());
            knoepfe.getChildren().add(weg);
        }
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        VBox inhalt = new VBox(12, Formularbausteine.ueberschrift(id == null ? VertragText.FENSTER_NEU : VertragText.FENSTER_BEARBEITEN),
                KalenderFormular.feld(VertragText.NAME, name),
                zeile(KalenderFormular.feld(VertragText.BETRAG, betrag), KalenderFormular.feld(VertragText.RHYTHMUS, rhythmus)),
                KalenderFormular.feld(VertragText.KATEGORIE, kategorie),
                zeile(KalenderFormular.feld(VertragText.BEGINN, beginn), KalenderFormular.feld(VertragText.MINDEST, mindestBis)),
                zeile(KalenderFormular.feld(VertragText.KUENDIGUNG, kuendigung), KalenderFormular.feld(VertragText.DANACH, danach)),
                zeile(KalenderFormular.feld(VertragText.KUENDIGEN_BIS, kuendigenBis), KalenderFormular.feld(VertragText.VERLAENGERUNG, verlaengerung)),
                knoepfe);
        kuendigenBis.getStyleClass().add("leben-wert");
        verlaengerung.getStyleClass().add("leben-wert");
        inhalt.setPadding(new Insets(16));
        inhalt.setPrefWidth(460);
        Scene szene = new Scene(new StackPane(inhalt, Sprechblase.installieren()));
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster);
        fenster.setTitle(id == null ? VertragText.FENSTER_NEU : VertragText.FENSTER_BEARBEITEN);
        fenster.setResizable(false);
        fenster.setOnCloseRequest(e -> {
            e.consume();
            schliessenFragen();
        });
        if (besitzer != null) {
            fenster.initOwner(besitzer);
            fenster.initModality(Modality.WINDOW_MODAL);
        }
        speichern.bestehend(id != null);
        ausgang = stand();
        bereit = true;
        pruefen();
    }

    private static HBox zeile(Node links, Node rechts) {
        HBox box = new HBox(12, links, rechts);
        box.setAlignment(Pos.TOP_LEFT);
        return box;
    }

    private static <T> StringConverter<T> text(Function<T, String> anzeige) {
        return new StringConverter<>() {
            @Override
            public String toString(T wert) {
                return wert == null ? "" : anzeige.apply(wert);
            }

            @Override
            public T fromString(String s) {
                return null;
            }
        };
    }

    /** Der Betrag je Zahlung; null, wenn leer, unlesbar, nicht über 0 oder mit mehr als zwei Nachkommastellen. */
    private BigDecimal wert() {
        try {
            BigDecimal b = ArbeitRechnung.betragLesen(betrag.getText());
            return b == null || b.signum() <= 0 || b.stripTrailingZeros().scale() > 2 ? null : b;
        } catch (IllegalArgumentException unlesbar) {
            return null;
        }
    }

    private VertragsFrist.Daten daten() {
        return new VertragsFrist.Daten(name.getText() == null ? "" : name.getText().strip(), wert(), rhythmus.getValue(), kategorie.getValue(),
                VonBisFelder.datum(beginn), VonBisFelder.datum(mindestBis), kuendigung.getValue(), danach.getValue());
    }

    private List<Sprechblase.Ziel> fehler() {
        List<Sprechblase.Ziel> liste = new ArrayList<>();
        VertragsFrist.Daten d = daten();
        if (d.name().isEmpty()) {
            liste.add(new Sprechblase.Ziel(name, VertragText.NAME_FEHLT));
        }
        if (d.betrag() == null || d.rhythmus() == null || VertragsFrist.monatsanteil(d.betrag(), d.rhythmus()).signum() <= 0) {
            liste.add(new Sprechblase.Ziel(betrag, VertragText.BETRAG_FEHLT));
        }
        if (d.kategorie() == null) {
            liste.add(new Sprechblase.Ziel(kategorie, VertragText.KATEGORIE_FEHLT));
        }
        Sprechblase.Ziel b = FehlerKonzept.datumZiel(beginn);
        if (b != null || d.beginn() == null) {
            liste.add(b != null ? b : new Sprechblase.Ziel(beginn, VertragText.BEGINN_FEHLT));
        }
        Sprechblase.Ziel m = FehlerKonzept.datumZiel(mindestBis);
        if (m != null) {
            liste.add(m);
        } else {
            VertragsFrist.mindestFehler(d.beginn(), d.mindestBis()).ifPresent(t -> liste.add(new Sprechblase.Ziel(mindestBis, t)));
        }
        return liste;
    }

    private void pruefen() {
        if (!bereit) {
            return;
        }
        List<Sprechblase.Ziel> fehler = fehler();
        FehlerKonzept.anwenden(List.<Node>of(name, betrag, kategorie, beginn, mindestBis), fehler, speichern);
        vorschau();
    }

    /** „Kündigen bis“ und „Nächste Verlängerung“ aus den Feldern (noch nicht gespeichert); ohne gültigen Beginn „erst mit Beginn“. */
    private void vorschau() {
        VertragsFrist.Daten d = daten();
        if (d.beginn() == null || d.kuendigung() == null || d.danach() == null || VertragsFrist.mindestFehler(d.beginn(), d.mindestBis()).isPresent()) {
            kuendigenBis.setText(VertragText.NOCH_OFFEN);
            verlaengerung.setText(VertragText.NOCH_OFFEN);
            return;
        }
        VertragsFrist.Stand s = VertragsFrist.stand(VertragsFrist.vertrag(id, d, null), dienst.heute());
        kuendigenBis.setText(VertragText.datum(s.kuendbarBis()));
        verlaengerung.setText(VertragText.datum(s.naechsteVerlaengerung()));
    }

    private String stand() {
        return name.getText() + "|" + betrag.getText() + "|" + rhythmus.getValue() + "|" + kategorie.getValue() + "|" + beginn.getEditor().getText()
                + "|" + mindestBis.getEditor().getText() + "|" + kuendigung.getValue() + "|" + danach.getValue();
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang);
    }

    boolean speichern() {
        if (FehlerKonzept.zeigen(fehler(), speichern)) {
            return false;
        }
        try {
            dienst.vertragSpeichern(profilId, id, daten());
        } catch (IllegalArgumentException grund) {
            FehlerKonzept.amKnopf(grund.getMessage(), speichern);
            return false;
        }
        fertig(VertragText.GESPEICHERT);
        return true;
    }

    /** Nimmt nach Rückfrage die Vertragsdaten weg; die Buchung bleibt. */
    private void entfernen() {
        if (Formularbausteine.bestaetigen(DialogFrage.von(VertragText.entfernenFrage(name.getText())), VertragText.ENTFERNEN_KNOPF,
                FensterText.ABBRECHEN, true)) {
            dienst.vertragEntfernen(profilId, id);
            fertig(VertragText.ENTFERNT);
        }
    }

    private void fertig(String meldung) {
        ausgang = stand();
        fenster.close();
        gespeichert.run();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, meldung);
    }

    private void schliessenFragen() {
        if (FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, () -> ausgang = stand()).weiter()) {
            fenster.close();
        }
    }

    /** Der erste Fehler der Felder (null = Speichern möglich). */
    String fehlerFuerTest() {
        List<Sprechblase.Ziel> fehler = fehler();
        return fehler.isEmpty() ? null : fehler.get(0).text();
    }
}
