package de.studienplaner.ui;

import de.studienplaner.service.LebenService;
import de.studienplaner.service.LohnBudgetText;
import de.studienplaner.service.LohnTeilsumme;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.collections.FXCollections;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Runde 13b: „Gehört dieser Eingang zu diesen offenen Posten?“ Eine Lohn-Einnahme mit Job-Profil: die offenen Einsätze als Tabelle mit Haken (neueste zuerst,
 * darüber „Alle auswählen“; der Vorschlag
 * aus {@link LohnTeilsumme} ist vorgewählt), darunter die gewählte Summe. „Übernehmen“ setzt die gewählten auf Erhalten, „Gehört nicht dazu“ beendet
 * die Frage für diesen Eingang, „Nicht jetzt“ lässt alles (die Auswertung fragt beim nächsten Öffnen wieder). Rechnen und Speichern tut
 * {@link LebenService}; der Dialog zeigt nur.
 */
final class LohnAbgleichDialog {

    /** Was der Nutzer gewählt hat. */
    enum Art { UEBERNEHMEN, NICHT_DAZU, NICHT_JETZT }

    record Antwort(Art art, List<LohnTeilsumme.Posten> gewaehlt) { }

    /** Eine Zeile der Tabelle: ein offener Posten und sein Haken. */
    static final class Zeile {
        final LohnTeilsumme.Posten posten;
        boolean gewaehlt;

        Zeile(LohnTeilsumme.Posten posten, boolean gewaehlt) {
            this.posten = posten;
            this.gewaehlt = gewaehlt;
        }
    }

    /** Höhe einer Tabellenzeile für die Vorgabe der Tabellenhöhe (Raster 4 px). */
    private static final double ZEILE_PX = 28;

    private final Dialog<Antwort> dialog = new Dialog<>();
    private final List<Zeile> zeilen = new ArrayList<>();
    private final TableView<Zeile> tabelle = new TableView<>();
    private HakenSpalte<Zeile> haken;
    private final ButtonType uebernehmen = new ButtonType(LohnBudgetText.UEBERNEHMEN, ButtonBar.ButtonData.OK_DONE);
    private final ButtonType nichtDazu = new ButtonType(LohnBudgetText.NICHT_DAZU, ButtonBar.ButtonData.NO);
    private final ButtonType nichtJetzt = new ButtonType(LohnBudgetText.NICHT_JETZT, ButtonBar.ButtonData.CANCEL_CLOSE);
    private final Label summe = Formularbausteine.grauerText("");
    /** Runde 13c: „Alle auswählen“ über der Tabelle (Ein/Aus nur als SchalterZelle); {@code setzt} trennt das Nachführen vom Klick. */
    private final SchalterZelle alle = new SchalterZelle(LohnBudgetText.ALLE_AUSWAEHLEN);
    private boolean setzt;

    private final LohnTeilsumme.Vorschlag vorschlag;

    LohnAbgleichDialog(LohnTeilsumme.Vorschlag v) {
        this.vorschlag = v;
        dialog.setTitle(LohnBudgetText.DIALOG_TITEL);
        dialog.setHeaderText(null);
        Formularbausteine.stylen(dialog.getDialogPane());
        dialog.getDialogPane().getButtonTypes().setAll(uebernehmen, nichtDazu, nichtJetzt);
        // Runde 13c: neueste zuerst (die Suche in LohnTeilsumme rechnet weiter älteste zuerst)
        v.offen().reversed().forEach(p -> zeilen.add(new Zeile(p, v.gewaehlt().contains(p))));
        haken = new HakenSpalte<>(LohnBudgetText.HAKEN_KOPF, LohnBudgetText.HAKEN_KOPF_TIPP, z -> z.gewaehlt, z -> false, z -> null, (z, an) -> {
            z.gewaehlt = an;
            aktualisieren(v);
        }, an -> {
            zeilen.forEach(z -> z.gewaehlt = an);
            aktualisieren(v);
        });
        TableColumn<Zeile, String> tag = Formularbausteine.spalte("Datum", z -> LohnBudgetText.tag(z.posten.datum()));
        TableColumn<Zeile, String> betrag = Formularbausteine.spalte("Betrag", z -> de.studienplaner.service.LebenRechnung.euro(z.posten.betrag(), false));
        Formularbausteine.rechts(betrag);
        tabelle.getColumns().add(haken.spalte());
        tabelle.getColumns().add(tag);
        tabelle.getColumns().add(betrag);
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.setItems(FXCollections.observableArrayList(zeilen));
        tabelle.setPrefHeight((Math.min(zeilen.size(), 10) + 1) * ZEILE_PX + 8);
        haken.leertasteInstallieren(tabelle);
        alle.setTooltip(TooltipFabrik.neu(LohnBudgetText.HAKEN_KOPF_TIPP));
        alle.selectedProperty().addListener((o, a, an) -> {
            if (!setzt) {
                zeilen.forEach(z -> z.gewaehlt = an);
                aktualisieren(v);
            }
        });
        VBox inhalt = new VBox(8, Formularbausteine.abschnittskopf(LohnBudgetText.DIALOG_FRAGE), new Label(LohnBudgetText.eingang(v.datum(), v.betrag(), v.jobName())));
        if (v.gewaehlt().isEmpty()) {
            inhalt.getChildren().add(Formularbausteine.grauerText(LohnBudgetText.KEIN_VORSCHLAG));
        }
        inhalt.getChildren().addAll(alle, tabelle, summe);
        inhalt.setPrefWidth(420);
        dialog.getDialogPane().setContent(inhalt);
        knopf(uebernehmen).setTooltip(TooltipFabrik.neu(LohnBudgetText.UEBERNEHMEN_TIPP));
        knopf(nichtDazu).setTooltip(TooltipFabrik.neu(LohnBudgetText.NICHT_DAZU_TIPP));
        knopf(nichtJetzt).setTooltip(TooltipFabrik.neu(LohnBudgetText.NICHT_JETZT_TIPP));
        knopf(uebernehmen).setDefaultButton(true);
        dialog.setResultConverter(t -> new Antwort(t == uebernehmen ? Art.UEBERNEHMEN : t == nichtDazu ? Art.NICHT_DAZU : Art.NICHT_JETZT,
                t == uebernehmen ? gewaehlt() : List.of()));
        aktualisieren(v);
    }

    private Button knopf(ButtonType t) {
        return (Button) dialog.getDialogPane().lookupButton(t);
    }

    private void aktualisieren(LohnTeilsumme.Vorschlag v) {
        List<LohnTeilsumme.Posten> g = gewaehlt();
        summe.setText(LohnBudgetText.summe(LohnTeilsumme.summe(g), v.betrag()));
        knopf(uebernehmen).setDisable(g.isEmpty());
        setzt = true;
        alle.setSelected(g.size() == zeilen.size());
        setzt = false;
        haken.aktualisieren(zeilen);
        tabelle.refresh();
    }

    List<LohnTeilsumme.Posten> gewaehlt() {
        return zeilen.stream().filter(z -> z.gewaehlt).map(z -> z.posten).toList();
    }

    // ---------- für Tests

    List<Zeile> zeilenFuerTest() {
        return zeilen;
    }

    /** Wie ein Klick auf den Haken einer Zeile. */
    void hakenSetzenFuerTest(int index, boolean an) {
        zeilen.get(index).gewaehlt = an;
        aktualisieren(vorschlag);
    }

    SchalterZelle alleFuerTest() {
        return alle;
    }

    Label summeFuerTest() {
        return summe;
    }

    Antwort antwortFuerTest(Art art) {
        return dialog.getResultConverter().call(art == Art.UEBERNEHMEN ? uebernehmen : art == Art.NICHT_DAZU ? nichtDazu : nichtJetzt);
    }

    Button uebernehmenFuerTest() {
        return knopf(uebernehmen);
    }

    // ---------- Ablauf

    /** Wendet die Antwort an (über den Dienst); Meldungen ohne Betrag. */
    static void anwenden(LebenService dienst, Long profilId, Long buchungId, Antwort a) {
        switch (a.art()) {
            case UEBERNEHMEN -> {
                int n = dienst.lohnUebernehmen(profilId, buchungId, a.gewaehlt());
                Statusband.zeigen(MeldungBox.Typ.ERFOLG, LohnBudgetText.erhaltenMarkiert(n));
            }
            case NICHT_DAZU -> dienst.lohnAbgleichBeenden(profilId, buchungId);
            case NICHT_JETZT -> { }
        }
    }

    /** Fragt für eine Buchung (wenn es offene Posten gibt). */
    static void fragen(LebenService dienst, Long profilId, Long buchungId) {
        Optional<LohnTeilsumme.Vorschlag> v = dienst.lohnVorschlag(profilId, buchungId);
        if (v.isEmpty()) {
            return;
        }
        Optional<Antwort> a = new LohnAbgleichDialog(v.get()).dialog.showAndWait();
        try {
            anwenden(dienst, profilId, buchungId, a.orElse(new Antwort(Art.NICHT_JETZT, List.of())));
        } catch (IllegalArgumentException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
        }
    }

    /** Beim Öffnen der Auswertung: Gehalt-Eingänge automatisch, dann jeder offene Lohn-Eingang nacheinander. */
    static void alleAbgleichen(LebenService dienst, Long profilId) {
        List<String> gehalt = dienst.gehaltAbgleichen(profilId);
        if (!gehalt.isEmpty()) {
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, String.join(" ", gehalt));
        }
        for (Long id : dienst.lohnOffen(profilId)) {
            fragen(dienst, profilId, id);
        }
    }
}
