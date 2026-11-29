package de.studienplaner.ui;

import de.studienplaner.service.ArbeitsstundenAngaben;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.ArbeitsstundenEinsatz;
import de.studienplaner.service.ArbeitsstundenPdf;
import de.studienplaner.service.ArbeitsstundenText;
import de.studienplaner.service.ArbeitsstundenZeitraum;
import de.studienplaner.service.ArbeitsstundenZeitraum.Zeitraum;
import de.studienplaner.service.JobFilter;
import de.studienplaner.service.JobService;
import de.studienplaner.service.SemesterName;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.stream.IntStream;

/**
 * Das kleine Fenster "Arbeitsstunden als PDF" auf der Seite Arbeit (Einsätze): Zeitraum (Monat, eigener Zeitraum oder ganzes Semester),
 * Job, drei Schalter (Wegzeit, Name, Unterschriftsfeld). Der Dialog rechnet nichts: Zeitraum-Regeln stehen in
 * {@link ArbeitsstundenZeitraum}, die Einsätze liefert {@link JobService#arbeitsstundenEinsaetze}, das PDF {@link ArbeitsstundenPdf}
 * (läuft in {@link HintergrundArbeit}). Fehlerkonzept: Rand nach Berührung oder Klick, "Als PDF exportieren" grau und klickbar mit dem Grund.
 */
final class ArbeitsstundenDialog {

    enum Art {
        MONAT(ArbeitsstundenText.ART_MONAT), EIGENER(ArbeitsstundenText.ART_EIGENER), SEMESTER(ArbeitsstundenText.ART_SEMESTER);

        private final String text;

        Art(String text) {
            this.text = text;
        }
    }

    private record JobWahl(JobFilter filter, String text) {
    }

    /** Der zuletzt benutzte Ordner (in dieser Sitzung); null = Dokumente. */
    private static Path letzterOrdner;

    private final JobService service;
    private final Long studiengangId;
    private final ArbeitsstundenAngaben angaben;
    private final LocalDate heute;
    private final ComboBox<Art> artAuswahl = new ComboBox<>();
    private final ComboBox<YearMonth> monatAuswahl = new ComboBox<>();
    private final DatePicker vonFeld = new DatePicker();
    private final DatePicker bisFeld = new DatePicker();
    private final ComboBox<Integer> semesterAuswahl = new ComboBox<>();
    private final ComboBox<JobWahl> jobAuswahl = new ComboBox<>();
    private final SchalterZelle wegSchalter = new SchalterZelle(ArbeitsstundenText.WEGZEIT);
    private final SchalterZelle nameSchalter = new SchalterZelle(ArbeitsstundenText.NAME);
    private final SchalterZelle unterschriftSchalter = new SchalterZelle(ArbeitsstundenText.UNTERSCHRIFT);
    private final HBox zeitraumZeile = new HBox(8);
    private final Button exportieren = new Button(ArbeitsstundenText.KNOPF);
    private final Formularbausteine.GrundKnopf exportKnopf = new Formularbausteine.GrundKnopf(exportieren);
    private final Stage fenster = new Stage();
    /** Austauschbar für Tests. */
    Executor executor = HintergrundArbeit.THREAD;
    /** Austauschbar für Tests (kein echtes Explorer-Fenster). */
    OrdnerOeffnen.Weg ordnerWeg = OrdnerOeffnen::imDateimanager;
    private boolean gespeichert;
    /** Der Knopf, der den Dialog geöffnet hat: Dort steht die Blase, wenn der Ordner nicht aufgeht (der Dialog ist dann zu). */
    private final Node ausloeser;

    private ArbeitsstundenDialog(JobService service, Long studiengangId, Node ausloeser) {
        this.service = service;
        this.studiengangId = studiengangId;
        this.ausloeser = ausloeser;
        this.angaben = service.arbeitsstundenAngaben(studiengangId);
        this.heute = service.heute();
    }

    /** @param ausloeser der Knopf auf der Seite (sein Fenster wird Besitzer); null in Tests */
    static ArbeitsstundenDialog zeigen(Node ausloeser, JobService service, Long studiengangId) {
        ArbeitsstundenDialog dialog = new ArbeitsstundenDialog(service, studiengangId, ausloeser);
        dialog.aufbauen(ausloeser == null || ausloeser.getScene() == null ? null : ausloeser.getScene().getWindow());
        dialog.fenster.show();
        return dialog;
    }

    private void aufbauen(Window besitzer) {
        artAuswahl.getItems().setAll(angaben.studium() ? List.of(Art.values()) : List.of(Art.MONAT, Art.EIGENER)); // ohne Studium keine Semester
        artAuswahl.setValue(Art.MONAT);
        artAuswahl.setConverter(text(a -> a.text));

        YearMonth aktuell = YearMonth.from(heute);
        List<YearMonth> monate = new ArrayList<>();
        for (int i = 0; i < 48; i++) {
            monate.add(aktuell.minusMonths(i));
        }
        monatAuswahl.getItems().setAll(monate);
        monatAuswahl.setValue(ArbeitsstundenZeitraum.standardMonat(heute));
        monatAuswahl.setConverter(text(ArbeitRechnung::monatText));

        int bis = Math.max(angaben.regelstudienzeit(), angaben.aktuellesSemester());
        semesterAuswahl.getItems().setAll(IntStream.rangeClosed(1, Math.max(1, bis)).boxed().toList());
        semesterAuswahl.setValue(Math.max(1, angaben.aktuellesSemester()));
        semesterAuswahl.setConverter(text(n -> SemesterName.mitAktuell(
                SemesterName.name(n, angaben.aktuellesSemester(), heute), n == angaben.aktuellesSemester())));

        KalenderFormular.datumFeldEinrichten(vonFeld);
        KalenderFormular.datumFeldEinrichten(bisFeld);

        List<JobWahl> jobs = new ArrayList<>();
        jobs.add(new JobWahl(JobFilter.ALLE, ArbeitsstundenText.ALLE_JOBS));
        service.jobsListe(studiengangId).forEach(j -> jobs.add(new JobWahl(JobFilter.job(j.id()), j.name())));
        jobAuswahl.getItems().setAll(jobs);
        jobAuswahl.setValue(jobs.get(0));
        jobAuswahl.setConverter(text(JobWahl::text));

        wegSchalter.setSelected(true);

        GridPane felder = new GridPane();
        felder.setHgap(10);
        felder.setVgap(8);
        felder.addRow(0, Formularbausteine.beschriftung(ArbeitsstundenText.ZEITRAUM), artAuswahl);
        felder.add(zeitraumZeile, 1, 1);
        felder.addRow(2, Formularbausteine.beschriftung(ArbeitsstundenText.JOB), jobAuswahl);
        VBox schalter = new VBox(8, wegSchalter, nameSchalter, unterschriftSchalter);
        felder.add(schalter, 1, 3);

        exportieren.setOnAction(event -> exportieren());
        Button abbrechen = new Button(ArbeitsstundenText.ABBRECHEN);
        abbrechen.setOnAction(event -> fenster.close());
        HBox knoepfe = new HBox(10, exportKnopf, abbrechen);
        knoepfe.setAlignment(Pos.CENTER_LEFT);

        artAuswahl.valueProperty().addListener((o, a, b) -> zeitraumZeileSetzen());
        for (ComboBox<?> box : List.of(monatAuswahl, semesterAuswahl, jobAuswahl)) {
            box.valueProperty().addListener((o, a, b) -> abgleichen());
        }
        for (DatePicker feld : List.of(vonFeld, bisFeld)) {
            feld.getEditor().textProperty().addListener((o, a, b) -> abgleichen());
            feld.valueProperty().addListener((o, a, b) -> abgleichen());
        }
        zeitraumZeileSetzen();

        VBox inhalt = new VBox(12, Formularbausteine.ueberschrift(ArbeitsstundenText.DIALOG_TITEL), felder, knoepfe);
        inhalt.setPadding(new Insets(16));
        inhalt.setPrefWidth(420);
        // eigenes Fenster mit Formular: die Sprechblasen des Fehlerkonzepts brauchen ihre eigene Ebene
        Scene szene = new Scene(new StackPane(inhalt, Sprechblase.installieren()));
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        fenster.setTitle(ArbeitsstundenText.DIALOG_TITEL);
        if (besitzer != null) {
            fenster.initOwner(besitzer);
            fenster.initModality(Modality.WINDOW_MODAL);
        }
        abgleichen();
    }

    private static <T> StringConverter<T> text(java.util.function.Function<T, String> anzeige) {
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

    /** Zeigt zur Art die passende Zeile: Monat, Von und Bis oder Semester. */
    private void zeitraumZeileSetzen() {
        Art art = artAuswahl.getValue();
        zeitraumZeile.setAlignment(Pos.CENTER_LEFT);
        switch (art) {
            case MONAT -> zeitraumZeile.getChildren().setAll(monatAuswahl);
            case SEMESTER -> zeitraumZeile.getChildren().setAll(semesterAuswahl);
            default -> zeitraumZeile.getChildren().setAll(Formularbausteine.beschriftung(ArbeitsstundenText.VON), vonFeld,
                    Formularbausteine.beschriftung(ArbeitsstundenText.BIS), bisFeld);
        }
        abgleichen();
    }

    /** Der gewählte Zeitraum; null, wenn bei "Eigener Zeitraum" ein Datum fehlt oder kein Datum ist. */
    private Zeitraum zeitraum() {
        return switch (artAuswahl.getValue()) {
            case MONAT -> ArbeitsstundenZeitraum.monat(monatAuswahl.getValue());
            case SEMESTER -> ArbeitsstundenZeitraum.semester(semesterAuswahl.getValue(), angaben.aktuellesSemester(), heute);
            case EIGENER -> {
                LocalDate von = datum(vonFeld);
                LocalDate bis = datum(bisFeld);
                yield von == null || bis == null ? null : new Zeitraum(von, bis);
            }
        };
    }

    private static LocalDate datum(DatePicker feld) {
        String text = feld.getEditor().getText();
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Datumsformat.datumLesen(text);
        } catch (IllegalArgumentException ungueltig) {
            return null;
        }
    }

    /** Die Fehler, die den Export verhindern: Datum fehlt, Ende vor Beginn, keine Einsätze im Zeitraum. */
    private List<Sprechblase.Ziel> fehler() {
        List<Sprechblase.Ziel> liste = new ArrayList<>();
        Art art = artAuswahl.getValue();
        Zeitraum z = zeitraum();
        if (art == Art.EIGENER) {
            for (DatePicker feld : List.of(vonFeld, bisFeld)) {
                if (datum(feld) == null) {
                    String eingabe = feld.getEditor().getText();
                    // leer: eigener Satz; kein Datum: der Satz des Fehlerkonzepts
                    Sprechblase.Ziel ziel = eingabe == null || eingabe.isBlank()
                            ? new Sprechblase.Ziel(feld, ArbeitsstundenText.DATUM_FEHLT) : FehlerKonzept.datumZiel(feld);
                    if (ziel != null) {
                        liste.add(ziel);
                        break; // eine Blase genug: erst Von, dann Bis
                    }
                }
            }
            if (!liste.isEmpty() || z == null) {
                return liste;
            }
            var grund = ArbeitsstundenZeitraum.pruefen(z.von(), z.bis());
            if (grund.isPresent()) {
                liste.add(new Sprechblase.Ziel(bisFeld, grund.get()));
                return liste;
            }
        }
        if (z != null && einsaetze(z).isEmpty()) {
            Node feld = art == Art.EIGENER ? bisFeld : art == Art.MONAT ? monatAuswahl : semesterAuswahl;
            liste.add(new Sprechblase.Ziel(feld, ArbeitsstundenText.KEINE_EINSAETZE));
        }
        return liste;
    }

    private List<ArbeitsstundenEinsatz> einsaetze(Zeitraum z) {
        return service.arbeitsstundenEinsaetze(studiengangId, z.von(), z.bis(), jobAuswahl.getValue().filter());
    }

    /** Ränder, Knopf (grau und klickbar, Tooltip mit dem Grund) und offene Blasen nach jeder Änderung abgleichen. */
    private void abgleichen() {
        List<Sprechblase.Ziel> fehler = fehler();
        FehlerKonzept.anwenden(List.<Node>of(artAuswahl, monatAuswahl, vonFeld, bisFeld, semesterAuswahl, jobAuswahl), fehler, exportKnopf);
        exportKnopf.setHinweis(fehler.isEmpty() ? ArbeitsstundenText.KNOPF_TIPP : fehler.get(0).text());
    }

    /** Dateidialog, dann das PDF im Hintergrund erzeugen und schreiben. */
    boolean exportieren() {
        if (FehlerKonzept.zeigen(fehler(), exportKnopf)) {
            return false;
        }
        Zeitraum z = zeitraum();
        FileChooser wahl = new FileChooser();
        wahl.setTitle(ArbeitsstundenText.DATEIDIALOG_TITEL);
        JobWahl job = jobAuswahl.getValue();
        wahl.setInitialFileName(ArbeitsstundenZeitraum.dateiname(job.text(), job.filter().art() == JobFilter.Art.ALLE, z.von(), z.bis()));
        wahl.getExtensionFilters().add(new FileChooser.ExtensionFilter(ArbeitsstundenText.PDF_DATEITYP, "*.pdf"));
        Path start = startOrdner();
        if (start != null) {
            wahl.setInitialDirectory(start.toFile());
        }
        File datei = wahl.showSaveDialog(fenster);
        if (datei == null) {
            return false;
        }
        Path ziel = datei.toPath();
        if (!ziel.getFileName().toString().toLowerCase().endsWith(".pdf")) {
            ziel = ziel.resolveSibling(ziel.getFileName() + ".pdf");
        }
        speichernNach(ziel);
        return true;
    }

    /** Erzeugt das PDF mit den gewählten Angaben im Hintergrund und schreibt es nach {@code ziel}; Meldung am Ende (Seite bleibt frei). */
    void speichernNach(Path ziel) {
        Zeitraum z = zeitraum();
        JobWahl job = jobAuswahl.getValue();
        boolean alle = job.filter().art() == JobFilter.Art.ALLE;
        List<ArbeitsstundenEinsatz> einsaetze = einsaetze(z);
        String name = nameSchalter.isSelected() ? angaben.nutzerName() : null;
        ArbeitsstundenPdf.Kopf kopf = new ArbeitsstundenPdf.Kopf(z.von(), z.bis(), job.text(), alle, heute, name,
                wegSchalter.isSelected(), unterschriftSchalter.isSelected());
        exportieren.setDisable(true);
        HintergrundArbeit.starten(executor, () -> {
            byte[] pdf = ArbeitsstundenPdf.erzeugen(kopf, einsaetze);
            ArbeitsstundenPdf.schreiben(ziel, pdf);
            return ziel;
        }, fertig -> {
            exportieren.setDisable(false);
            gespeichert = true;
            letzterOrdner = fertig.toAbsolutePath().getParent();
            fenster.close();
            Statusband.zeigenMitAktion(MeldungBox.Typ.ERFOLG, ArbeitsstundenText.gespeichert(fertig.getFileName().toString()),
                    ArbeitsstundenText.ORDNER_OEFFNEN, ArbeitsstundenText.ORDNER_OEFFNEN_TIPP, () -> ordnerOeffnen(fertig),
                    Statusband.DAUER_PDF_GESPEICHERT_MS);
        }, fehler -> {
            exportieren.setDisable(false);
            Throwable ursache = fehler instanceof IllegalStateException && fehler.getCause() != null ? fehler.getCause() : fehler;
            FehlerKonzept.amKnopf(ursache instanceof IOException ? ArbeitsstundenText.NICHT_GESPEICHERT
                    : ArbeitsstundenText.NICHT_ERZEUGT, exportKnopf);
        });
    }

    private static Path startOrdner() {
        if (letzterOrdner != null && Files.isDirectory(letzterOrdner)) {
            return letzterOrdner;
        }
        Path home = Path.of(System.getProperty("user.home", "."));
        Path dokumente = home.resolve("Documents");
        return Files.isDirectory(dokumente) ? dokumente : Files.isDirectory(home) ? home : null;
    }

    /** Öffnet den Ordner zu {@code pfad} (bei einer Datei ihren Ordner) im Hintergrund; scheitert es, Blase mit Pfad und "Pfad kopieren". */
    void ordnerOeffnen(Path pfad) {
        Path ordner = OrdnerOeffnen.ordnerVon(pfad);
        HintergrundArbeit.starten(executor, () -> {
            ordnerWeg.oeffnen(ordner);
            return ordner;
        }, geoeffnet -> { }, fehler -> FehlerKonzept.amKnopfMitLink(ArbeitsstundenText.ordnerNichtGeoeffnet(ordner.toString()),
                ArbeitsstundenText.PFAD_KOPIEREN, () -> {
                    ClipboardContent inhalt = new ClipboardContent();
                    inhalt.putString(ordner.toString());
                    Clipboard.getSystemClipboard().setContent(inhalt);
                }, ausloeser));
    }

    // ---------- für Tests ----------

    ComboBox<Art> artFuerTest() {
        return artAuswahl;
    }

    ComboBox<YearMonth> monatFuerTest() {
        return monatAuswahl;
    }

    DatePicker vonFuerTest() {
        return vonFeld;
    }

    DatePicker bisFuerTest() {
        return bisFeld;
    }

    ComboBox<Integer> semesterFuerTest() {
        return semesterAuswahl;
    }

    List<String> jobTexteFuerTest() {
        return jobAuswahl.getItems().stream().map(JobWahl::text).toList();
    }

    void jobWaehlenFuerTest(int index) {
        jobAuswahl.setValue(jobAuswahl.getItems().get(index));
    }

    SchalterZelle wegFuerTest() {
        return wegSchalter;
    }

    SchalterZelle nameFuerTest() {
        return nameSchalter;
    }

    SchalterZelle unterschriftFuerTest() {
        return unterschriftSchalter;
    }

    Formularbausteine.GrundKnopf knopfFuerTest() {
        return exportKnopf;
    }

    boolean gespeichertFuerTest() {
        return gespeichert;
    }

    Stage fensterFuerTest() {
        return fenster;
    }
}
