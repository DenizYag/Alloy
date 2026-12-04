package de.studienplaner.ui;

import de.studienplaner.service.FensterText;
import de.studienplaner.service.Sprache;
import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.KleingruppenParser;
import de.studienplaner.service.Lehrzeit;
import de.studienplaner.service.SemesterplanDaten;
import de.studienplaner.service.SemesterplanDaten.GruppeDaten;
import de.studienplaner.service.SemesterplanDaten.ModulPlan;
import de.studienplaner.service.SemesterplanDaten.ZeitDaten;
import de.studienplaner.service.SemesterplanText;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Das Fenster „Gruppen“ eines Moduls im Semester-Planer: Stine-Text der Kleingruppen einfügen (der Text wird nur gelesen, nie gespeichert;
 * Personen und Links liest der {@link KleingruppenParser} nicht), Haken „Möglich“ je Gruppe, Vorlesung von Hand (Wochentag, von, bis) oder als
 * Plenum-Text im selben Format. „Übernehmen“ gibt eine geänderte Kopie zurück; „Abbrechen“ ändert nichts.
 */
final class GruppenFenster {

    private final Stage fenster = new Stage();
    private final ModulPlan arbeit;
    private final Consumer<ModulPlan> uebernehmen;
    private final TextArea eingabe = new TextArea();
    private final Label gelesen = new Label();
    private final TableView<GruppeDaten> tabelle = new TableView<>();
    private final ComboBox<DayOfWeek> tag = new ComboBox<>();
    private final TextField von = new TextField();
    private final TextField bis = new TextField();
    private final TextArea plenum = new TextArea();
    private final Label vorlesungText = new Label();
    private final VBox vorlesungListe = new VBox(4);
    private final Formularbausteine.GrundKnopf uebernehmenKnopf;
    private final String ausgang;
    private HakenSpalte<GruppeDaten> moeglich;

    private GruppenFenster(ModulPlan plan, Consumer<ModulPlan> uebernehmen) {
        this.arbeit = kopie(plan);
        this.uebernehmen = uebernehmen;
        this.ausgang = stand();
        Button knopf = new Button(FensterText.UEBERNEHMEN);
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> fertig());
        uebernehmenKnopf = new Formularbausteine.GrundKnopf(knopf);
    }

    /** Öffnet das Fenster; {@code uebernehmen} bekommt die geänderte Kopie. */
    static GruppenFenster zeigen(Window besitzer, String modulName, ModulPlan plan, Consumer<ModulPlan> uebernehmen) {
        GruppenFenster f = new GruppenFenster(plan, uebernehmen);
        f.aufbauen(besitzer, modulName);
        f.fenster.show();
        return f;
    }

    private static ModulPlan kopie(ModulPlan plan) {
        SemesterplanDaten d = new SemesterplanDaten();
        d.module.add(plan);
        return d.kopie().module.get(0);
    }

    private void aufbauen(Window besitzer, String modulName) {
        eingabe.setPromptText(SemesterplanText.GRUPPEN_ANLEITUNG);
        eingabe.setWrapText(true);
        eingabe.setPrefRowCount(5);
        Button lesen = new Button(AnsichtText.EINLESEN);
        lesen.setOnAction(e -> gruppenLesen());
        gelesen.getStyleClass().add("optionen-erklaerung");

        tabelleAufbauen();
        tabelle.setPrefHeight(200);

        tag.getItems().setAll(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY);
        tag.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(DayOfWeek t) {
                return t == null ? "" : SemesterplanText.tag(t);
            }

            @Override
            public DayOfWeek fromString(String s) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(tag, Sprache.t("Wochentag", "Weekday"));
        Formularbausteine.uhrzeitFeldEinrichten(von, true);
        Formularbausteine.uhrzeitFeldEinrichten(bis, true);
        Button vorlesungDazu = new Button(AnsichtText.VORLESUNG_EINTRAGEN);
        vorlesungDazu.setOnAction(e -> vorlesungVonHand());
        plenum.setPromptText(SemesterplanText.VORLESUNG_TIPP);
        plenum.setWrapText(true);
        plenum.setPrefRowCount(2);
        Button plenumLesen = new Button(AnsichtText.VORLESUNG_EINLESEN);
        plenumLesen.setOnAction(e -> plenumLesen());
        vorlesungText.setWrapText(true);
        GridPane hand = new GridPane();
        hand.setHgap(8);
        hand.setVgap(8);
        hand.addRow(0, tag, von, bis, vorlesungDazu);
        tag.setPrefWidth(140);
        von.setPrefWidth(72);
        bis.setPrefWidth(72);

        Button abbrechen = new Button(FensterText.ABBRECHEN);
        abbrechen.setOnAction(e -> schliessenFragen());
        HBox knoepfe = new HBox(8, uebernehmenKnopf, abbrechen);
        knoepfe.setAlignment(Pos.CENTER_LEFT);

        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift(SemesterplanText.GRUPPEN_FENSTER + " · " + modulName),
                eingabe, new HBox(8, lesen, gelesen), tabelle,
                Formularbausteine.abschnittskopf(SemesterplanText.VORLESUNG), new HBox(8, plenum, plenumLesen), hand,
                vorlesungText, vorlesungListe, knoepfe);
        inhalt.setPadding(new Insets(16));
        inhalt.setPrefWidth(720);
        HBox.setHgrow(plenum, javafx.scene.layout.Priority.ALWAYS);
        Scene szene = new Scene(new StackPane(inhalt, Sprechblase.installieren()));
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        fenster.setTitle(SemesterplanText.GRUPPEN_FENSTER);
        fenster.setOnCloseRequest(e -> {
            e.consume();
            schliessenFragen();
        });
        if (besitzer != null) {
            fenster.initOwner(besitzer);
            fenster.initModality(Modality.WINDOW_MODAL);
        }
        anzeigen();
    }

    private void tabelleAufbauen() {
        moeglich = new HakenSpalte<>(Sprache.t("Möglich", "Possible"), Sprache.t("Alle Gruppen an oder aus.", "Turn all groups on or off."), g -> g.moeglich, g -> false, g -> null, (g, an) -> {
            g.moeglich = an;
            anzeigen();
        }, an -> arbeit.gruppen.forEach(g -> g.moeglich = an));
        TableColumn<GruppeDaten, String> name = Formularbausteine.spalte(Sprache.t("Gruppe", "Group"), g -> g.name);
        TableColumn<GruppeDaten, String> zeit = Formularbausteine.spalte(Sprache.t("Zeit", "Time"), g -> zeiten(g.zeiten));
        TableColumn<GruppeDaten, String> termine = Formularbausteine.spalte(Sprache.t("Termine", "Events"), g -> String.valueOf(g.zeiten.stream()
                .map(z -> z.lehrzeit(null, null)).filter(java.util.Objects::nonNull).mapToInt(z -> z.termine().size()).sum()));
        tabelle.getColumns().add(moeglich.spalte());
        tabelle.getColumns().add(name);
        tabelle.getColumns().add(zeit);
        tabelle.getColumns().add(termine);
        tabelle.getColumns().add(Formularbausteine.aktionsSpalte(List.of(new Formularbausteine.TabellenAktion<GruppeDaten>(Symbole.ENTFERNEN, Sprache.t("Gruppe entfernen", "Remove group"),
                Formularbausteine.SYMBOL_ROT, g -> {
                    arbeit.gruppen.remove(g);
                    anzeigen();
                }))));
        for (TableColumn<GruppeDaten, String> fest : List.of(zeit, termine)) {
            double breite = fest == zeit ? 220 : 80;
            fest.setMinWidth(breite);
            fest.setPrefWidth(breite);
            fest.setMaxWidth(breite);
        }
        moeglich.leertasteInstallieren(tabelle);
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.setPlaceholder(Formularbausteine.beschriftung(Sprache.t("Noch keine Gruppen. Füge den Text aus Stine ein und klicke „Einlesen“.", "No groups yet. Paste the text from Stine and click “Read”.")));
    }

    /** "Mo 14:00–16:00, Di 10:00–12:00" */
    static String zeiten(List<ZeitDaten> zeiten) {
        List<String> teile = new ArrayList<>();
        for (ZeitDaten z : zeiten) {
            Lehrzeit l = z.lehrzeit(null, null);
            if (l != null) {
                teile.add(SemesterplanText.zeit(l));
            }
        }
        return teile.isEmpty() ? "–" : String.join(", ", teile);
    }

    /** Liest den eingefügten Text; der Text selbst wird danach geleert und nie gespeichert. */
    void gruppenLesen() {
        KleingruppenParser.Ergebnis e = KleingruppenParser.lesen(eingabe.getText());
        eingabe.clear();
        if (e.leer()) {
            FehlerKonzept.amFeld(eingabe, Sprache.t("Im Text stehen keine Gruppen im Stine-Format.", "The text contains no groups in Stine format."), uebernehmenKnopf);
            return;
        }
        // Mehrmals einfügen ergänzt (z. B. jede Kleingruppen-Seite einzeln); Plenum-Termine („*“) kommen zur Vorlesung
        arbeit.gruppenErgaenzen(e.gruppen().stream().map(GruppeDaten::aus).toList());
        arbeit.vorlesungErgaenzen(e.plenum().stream().map(ZeitDaten::aus).toList());
        gelesen.setText(SemesterplanText.gelesen(e.gruppen().size(), e.plenum().size()));
        anzeigen();
    }

    private void plenumLesen() {
        KleingruppenParser.Ergebnis e = KleingruppenParser.lesen(plenum.getText());
        plenum.clear();
        List<Lehrzeit> zeiten = new ArrayList<>(e.plenum());
        e.gruppen().forEach(g -> zeiten.addAll(g.zeiten())); // ein Plenum mit Kopfzeile zählt auch als Vorlesung
        if (zeiten.isEmpty()) {
            FehlerKonzept.amFeld(plenum, Sprache.t("Im Text steht keine Zeit im Stine-Format.", "The text contains no time in Stine format."), uebernehmenKnopf);
            return;
        }
        arbeit.vorlesungErgaenzen(zeiten.stream().map(ZeitDaten::aus).toList());
        gelesen.setText(SemesterplanText.gelesen(0, zeiten.size()));
        anzeigen();
    }

    private void vorlesungVonHand() {
        try {
            if (tag.getValue() == null) {
                FehlerKonzept.amFeld(tag, Sprache.t("Wähle den Wochentag.", "Select the weekday."), uebernehmenKnopf);
                return;
            }
            LocalTime a = Datumsformat.uhrzeitOptional(von.getText());
            LocalTime b = Datumsformat.uhrzeitOptional(bis.getText());
            if (a == null || b == null) {
                FehlerKonzept.amFeld(a == null ? von : bis, Sprache.t("Gib Beginn und Ende an.", "Enter a start and an end."), uebernehmenKnopf);
                return;
            }
            arbeit.vorlesung.add(ZeitDaten.aus(Lehrzeit.woechentlich(tag.getValue(), a, b)));
            von.clear();
            bis.clear();
            anzeigen();
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(bis, falsch.getMessage(), uebernehmenKnopf);
        }
    }

    private void anzeigen() {
        tabelle.setItems(FXCollections.observableArrayList(arbeit.gruppen));
        moeglich.aktualisieren(arbeit.gruppen);
        tabelle.refresh();
        vorlesungText.setText(arbeit.vorlesung.isEmpty() ? Sprache.t("Keine Vorlesung eingetragen.", "No lecture entered.") : "");
        vorlesungText.setVisible(arbeit.vorlesung.isEmpty());
        vorlesungText.setManaged(arbeit.vorlesung.isEmpty());
        vorlesungListe.getChildren().clear();
        for (ZeitDaten z : List.copyOf(arbeit.vorlesung)) {
            Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, Sprache.t("Diese Zeit entfernen", "Remove this time"), Formularbausteine.SYMBOL_ROT);
            weg.setOnAction(e -> {
                arbeit.vorlesung.remove(z);
                anzeigen();
            });
            HBox zeile = new HBox(8, Formularbausteine.beschriftung(zeitMitZeitraum(z)), weg);
            zeile.setAlignment(Pos.CENTER_LEFT);
            vorlesungListe.getChildren().add(zeile);
        }
    }

    /** "Mo 08:15–09:45 · 12.10.2026 bis 26.10.2026 · 14-täglich" */
    private static String zeitMitZeitraum(ZeitDaten z) {
        String text = zeiten(List.of(z));
        if (z.start != null && z.ende != null) {
            java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy");
            text += " · " + f.format(java.time.LocalDate.parse(z.start)) + Sprache.t(" bis ", " to ") + f.format(java.time.LocalDate.parse(z.ende));
        }
        return z.intervall == 2 ? text + Sprache.t(" · 14-täglich", " · every 2 weeks") : text;
    }

    private String stand() {
        SemesterplanDaten d = new SemesterplanDaten();
        d.module.add(arbeit);
        return d.alsText();
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang);
    }

    private void fertig() {
        uebernehmen.accept(arbeit);
        fenster.close();
    }

    private void schliessenFragen() {
        // dieselbe Rückfrage wie überall: Speichern übernimmt, Verwerfen schließt, Abbrechen bleibt
        FormularAuswahl.Ergebnis e = FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, () -> {
            uebernehmen.accept(arbeit);
            return true;
        }, () -> { });
        if (e.weiter()) {
            fenster.close();
        }
    }

    // ---------- für Tests

    TextArea eingabeFuerTest() {
        return eingabe;
    }

    ModulPlan arbeitFuerTest() {
        return arbeit;
    }

    Node wurzelFuerTest() {
        return fenster.getScene().getRoot();
    }
}
