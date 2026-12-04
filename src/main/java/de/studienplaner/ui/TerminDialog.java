package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.GeplantRegel;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernplanText;
import de.studienplaner.service.ModulService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * Das kleine Fenster "Termin eintragen" aus dem Modul-Panel des Lern-Planers (Nachbesserung 6): Datum, Uhrzeit und Ort für den geplanten Versuch des Moduls,
 * ohne geplanten Versuch zusätzlich das Semester (vorbelegt). Es speichert über dieselben Dienste wie Klausur-Planer und Klausurübersicht
 * ({@link KlausurService#terminSetzen}, ohne Versuch {@link ModulService#einplanen}); keine eigene Regel. Fehlerkonzept: Rand nach Berührung oder Klick,
 * Blase nach Klick, "Speichern" grau und klickbar, solange das Datum fehlt.
 */
final class TerminDialog {

    private final ModulService modulService;
    private final KlausurService klausurService;
    private final Studiengang studiengang;
    private final long modulId;
    private final String modulName;
    private final Long versuchId;
    private final Runnable danach;
    private final DatePicker datumFeld = new DatePicker();
    private final TextField uhrzeitFeld = new TextField();
    private final TextField ortFeld = new TextField();
    private final ComboBox<Integer> semesterAuswahl = new ComboBox<>();
    private final Button speichern = new Button(LernplanText.TERMIN_SPEICHERN);
    private final Formularbausteine.GrundKnopf speichernKnopf = new Formularbausteine.GrundKnopf(speichern);
    private final Stage fenster = new Stage();
    private boolean gespeichert;

    private TerminDialog(ModulService modulService, KlausurService klausurService, Studiengang studiengang, long modulId, String modulName, Long versuchId,
                         Runnable danach) {
        this.modulService = modulService;
        this.klausurService = klausurService;
        this.studiengang = studiengang;
        this.modulId = modulId;
        this.modulName = modulName;
        this.versuchId = versuchId;
        this.danach = danach;
    }

    /**
     * @param versuchId der geplante Versuch des Moduls; null = keiner, dann fragt das Fenster das Semester ({@code semester} vorbelegt)
     * @param danach    läuft nach dem Speichern (Lern-Planer rechnet neu)
     */
    static TerminDialog zeigen(Window besitzer, ModulService modulService, KlausurService klausurService, Studiengang studiengang, long modulId, String modulName,
                               Long versuchId, int semester, Runnable danach) {
        TerminDialog dialog = new TerminDialog(modulService, klausurService, studiengang, modulId, modulName, versuchId, danach);
        dialog.aufbauen(besitzer, semester);
        dialog.fenster.show();
        return dialog;
    }

    private void aufbauen(Window besitzer, int semester) {
        GridPane felder = new GridPane();
        felder.setHgap(10);
        felder.setVgap(8);
        int zeile = 0;
        if (versuchId == null) {
            int bis = Math.max(Math.max(studiengang.getRegelstudienzeit(), studiengang.getAktuellesSemester()), semester);
            semesterAuswahl.getItems().setAll(IntStream.rangeClosed(1, bis).boxed().toList());
            semesterAuswahl.setValue(semester);
            felder.addRow(zeile++, Formularbausteine.beschriftung(LernplanText.TERMIN_SEMESTER), semesterAuswahl);
        }
        KalenderFormular.datumFeldEinrichten(datumFeld); // Format TT.MM.JJJJ wie überall
        // derselbe Auswahlkalender wie im Klausur-Planer: Tage außerhalb der Prüfungsphase des Semesters sind nicht wählbar, der Klick zählt
        PhasenWahl.einrichten(datumFeld, () -> klausurService.pruefungsphase(gewaehltesSemester(semester), studiengang.getAktuellesSemester()))
                .tage(() -> Sprache.t("Semester ", "Semester ") + gewaehltesSemester(semester));
        Formularbausteine.optional(uhrzeitFeld, Sprache.t("Format HH:MM. Leer = keine Uhrzeit.", "Format HH:MM. Empty = no time."));
        Formularbausteine.optional(ortFeld, Sprache.t("Leer = kein Ort.", "Empty = no place."));
        felder.addRow(zeile++, Formularbausteine.beschriftung(LernplanText.TERMIN_DATUM), datumFeld);
        felder.addRow(zeile++, Formularbausteine.beschriftung(LernplanText.TERMIN_UHRZEIT), uhrzeitFeld);
        felder.addRow(zeile, Formularbausteine.beschriftung(LernplanText.TERMIN_ORT), ortFeld);

        speichern.setOnAction(event -> speichern());
        Button abbrechen = new Button(LernplanText.TERMIN_ABBRECHEN);
        abbrechen.setOnAction(event -> fenster.close());
        HBox knoepfe = new HBox(10, speichernKnopf, abbrechen);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        datumFeld.getEditor().textProperty().addListener((o, a, b) -> abgleichen());
        uhrzeitFeld.textProperty().addListener((o, a, b) -> abgleichen());
        ortFeld.textProperty().addListener((o, a, b) -> abgleichen());

        VBox inhalt = new VBox(12, Formularbausteine.ueberschrift(LernplanText.TERMIN_EINTRAGEN + " · " + modulName), felder, knoepfe);
        inhalt.setPadding(new Insets(16));
        // eigenes Fenster mit Formular: die Sprechblasen des Fehlerkonzepts brauchen ihre eigene Ebene
        Scene szene = new Scene(new StackPane(inhalt, Sprechblase.installieren()));
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        fenster.setTitle(LernplanText.TERMIN_EINTRAGEN);
        if (besitzer != null) {
            fenster.initOwner(besitzer);
            fenster.initModality(Modality.WINDOW_MODAL);
        }
        abgleichen();
    }

    private int gewaehltesSemester(int vorbelegt) {
        if (versuchId != null) {
            Integer s = klausurService.versuchKopf(versuchId).semester();
            return s == null ? vorbelegt : s;
        }
        return semesterAuswahl.getValue() == null ? vorbelegt : semesterAuswahl.getValue();
    }

    /** Die Fehler, die das Speichern verhindern: Datum fehlt oder ist kein Datum, Uhrzeit ungültig. */
    private List<Sprechblase.Ziel> fehler() {
        List<Sprechblase.Ziel> liste = new ArrayList<>();
        String text = datumFeld.getEditor().getText();
        if (text == null || text.isBlank()) {
            liste.add(new Sprechblase.Ziel(datumFeld, LernplanText.TERMIN_DATUM_FEHLT));
        } else {
            Sprechblase.Ziel ungueltig = FehlerKonzept.datumZiel(datumFeld);
            if (ungueltig != null) {
                liste.add(ungueltig);
            }
        }
        try {
            Datumsformat.uhrzeitOptional(uhrzeitFeld.getText());
        } catch (IllegalArgumentException ungueltig) {
            liste.add(new Sprechblase.Ziel(uhrzeitFeld, ungueltig.getMessage()));
        }
        return liste;
    }

    /** Ränder, Knopf (grau und klickbar, Tooltip mit dem Grund) und offene Blasen nach jeder Änderung abgleichen. */
    private void abgleichen() {
        List<Sprechblase.Ziel> fehler = fehler();
        FehlerKonzept.anwenden(List.<Node>of(datumFeld, uhrzeitFeld, ortFeld), fehler, speichernKnopf);
        speichernKnopf.setHinweis(fehler.isEmpty() ? null : fehler.get(0).text());
    }

    /** Speichern: bei fehlenden Angaben Blasen (nichts gespeichert), sonst über den Dienst, dann schließen und {@code danach}. */
    boolean speichern() {
        if (FehlerKonzept.zeigen(fehler(), speichernKnopf)) {
            return false;
        }
        try {
            LocalDate datum = Datumsformat.datumLesen(datumFeld.getEditor().getText());
            LocalTime uhrzeit = Datumsformat.uhrzeitOptional(uhrzeitFeld.getText());
            if (versuchId != null) {
                GeplantRegel.Wahl wahl = GeplantRegel.Wahl.FRAGEN;
                GeplantRegel.Folge folge = klausurService.geplantFolge(versuchId, datum);
                if (folge.aktion() == GeplantRegel.Aktion.DURCHFALLEN) { // dieselbe Rückfrage wie im Klausur-Planer
                    wahl = FehlversuchFrage.fragen(folge.text());
                    if (wahl == null) {
                        return false;
                    }
                }
                klausurService.terminSetzen(versuchId, datum, uhrzeit, ortFeld.getText(), wahl, false);
            } else {
                modulService.einplanen(modulId, semesterAuswahl.getValue(), 1, datum, uhrzeit, ortFeld.getText());
            }
        } catch (IllegalArgumentException fehler) {
            FehlerKonzept.amFeld(fehler.getMessage().contains("Uhrzeit") || fehler.getMessage().toLowerCase(Locale.ROOT).contains("time") ? uhrzeitFeld : datumFeld, fehler.getMessage(), speichernKnopf);
            return false;
        }
        gespeichert = true;
        fenster.close();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, LernplanText.terminGespeichert(modulName));
        if (danach != null) {
            danach.run();
        }
        return true;
    }

    // ---------- für Tests ----------

    DatePicker datumFuerTest() {
        return datumFeld;
    }

    TextField uhrzeitFuerTest() {
        return uhrzeitFeld;
    }

    TextField ortFuerTest() {
        return ortFeld;
    }

    ComboBox<Integer> semesterFuerTest() {
        return semesterAuswahl;
    }

    Formularbausteine.GrundKnopf speichernFuerTest() {
        return speichernKnopf;
    }

    boolean gespeichertFuerTest() {
        return gespeichert;
    }

    Stage fensterFuerTest() {
        return fenster;
    }
}
