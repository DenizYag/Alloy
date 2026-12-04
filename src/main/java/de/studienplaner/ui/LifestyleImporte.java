package de.studienplaner.ui;

import de.studienplaner.service.AppleHealthImport;
import de.studienplaner.service.KontoauszugLeser;
import de.studienplaner.service.LaufImport;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LifestyleService;
import de.studienplaner.service.Sprache;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

/**
 * Die Datei-Importe im Lifestyle an einem Ort: Die Übersicht und die Reiter rufen dieselben Methoden. Jede liest nur (Dateien werden nie
 * gespeichert), übergibt an den Dienst und gibt die Meldung zurück; ein Fehler kommt als {@link IllegalArgumentException} mit Text für den Nutzer.
 */
final class LifestyleImporte {

    static final List<String> APPLE_ENDUNGEN = List.of(".zip", ".xml");
    static final String APPLE_FORMATE = Sprache.t("export.zip aus Apple Health (Schritte, Ernährung, Gewicht, Schlaf)",
            "export.zip from Apple Health (steps, nutrition, weight, sleep)");
    static final String APPLE_HILFE = Sprache.t("Auf dem iPhone: Health › Profilbild › „Alle Gesundheitsdaten exportieren“, die export.zip auf den Rechner"
            + " übertragen und hierher ziehen. Übernommen wird alles, was darin steht; fehlt etwas (z. B. Ernährung), kommt der Rest trotzdem.",
            "On the iPhone: Health › profile picture › “Export All Health Data”, copy export.zip to this computer"
            + " and drop it here. Everything in it is imported; if something is missing (e.g. nutrition), the rest still comes in.");
    static final List<String> LAUF_ENDUNGEN = List.of(".gpx", ".tcx", ".csv", ".gz", ".zip");
    static final String LAUF_FORMATE = Sprache.t("Strava-Export (.zip), GPX oder TCX", "Strava export (.zip), GPX or TCX");
    static final String LAUF_HILFE = Sprache.t("Strava ohne Abo: im Browser Einstellungen › Mein Konto › „Konto herunterladen oder löschen“ › Archiv"
            + " anfordern; die .zip aus der Mail hierher ziehen. Einzelne Läufe: bei der Aktivität ⋯ › „GPX exportieren“. Doppelte erkennt die App.",
            "Strava without subscription: in the browser, Settings › My Account › “Download or Delete Your Account” › request the archive;"
            + " drop the .zip from the email here. Single runs: on the activity ⋯ › “Export GPX”. The app detects duplicates.");
    static final List<String> KONTO_ENDUNGEN = List.of(".pdf", ".csv", ".txt");
    static final String KONTO_FORMATE = Sprache.t("Kontoauszüge als PDF oder CSV, auch mehrere", "Bank statements as PDF or CSV, several allowed");
    private static final String DATEI_NICHT_LESBAR = Sprache.t("Die Datei ließ sich nicht lesen. Wähle export.zip oder export.xml aus Apple Health.",
            "The file could not be read. Choose export.zip or export.xml from Apple Health.");
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private LifestyleImporte() {
    }

    /** Alles aus einem Apple-Health-Export. */
    static String appleHealth(LifestyleService dienst, Long profilId, File datei) {
        AppleHealthImport.Gesamt g;
        try {
            g = AppleHealthDatei.lesen(datei, xml -> AppleHealthImport.lesen(xml, ZoneId.systemDefault()));
        } catch (IOException | IllegalArgumentException falsch) {
            throw new IllegalArgumentException(DATEI_NICHT_LESBAR);
        }
        if (g.leer()) {
            throw new IllegalArgumentException(Sprache.t("Im Export stehen keine Schritte, kein Essen, kein Gewicht und kein Schlaf.",
                    "The export contains no steps, no food, no weight and no sleep."));
        }
        LifestyleService.AppleZahlen z = dienst.appleHealthImportieren(profilId, g);
        return Sprache.t("Apple Health übernommen. ", "Apple Health imported. ") + z.text(g) + ".";
    }

    /**
     * Apple Health im Hintergrund: Ein Export ist oft mehrere hundert MB groß; die Seite bleibt bedienbar, das Feld zeigt „Wird gelesen“.
     * Danach Meldung im Statusband und {@code danach} (neu laden), ein Fehler steht am Feld.
     */
    static void appleHealthStarten(LifestyleService dienst, Long profilId, File datei, Ablagefeld feld, Runnable danach) {
        imHintergrund(feld, () -> appleHealth(dienst, profilId, datei), danach, DATEI_NICHT_LESBAR);
    }

    /** Läufe im Hintergrund (ein Strava-Archiv mit allen Spuren kann mehrere hundert MB groß sein). */
    static void laeufeStarten(LebenService dienst, Long profilId, List<File> dateien, Ablagefeld feld, Runnable danach) {
        imHintergrund(feld, () -> laeufe(dienst, profilId, dateien), danach, Sprache.t("Die Dateien ließen sich nicht lesen.", "The files could not be read."));
    }

    /** Ein langer Import: Feld gesperrt mit „Wird gelesen“, danach Meldung und {@code danach}; Fehler am Feld (nie ein Rohtext der Datei). */
    private static void imHintergrund(Ablagefeld feld, java.util.concurrent.Callable<String> arbeit, Runnable danach, String sonstFehler) {
        feld.beschaeftigt(true);
        HintergrundArbeit.starten(HintergrundArbeit.THREAD, arbeit, meldung -> {
            feld.beschaeftigt(false);
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, meldung);
            danach.run();
        }, fehler -> {
            feld.beschaeftigt(false);
            FehlerKonzept.amKnopf(fehler instanceof IllegalArgumentException ? fehler.getMessage() : sonstFehler, feld);
        });
    }

    /** Läufe aus GPX, TCX (auch .gz), activities.csv oder dem ganzen Strava-Archiv (.zip). */
    static String laeufe(LebenService dienst, Long profilId, List<File> dateien) {
        List<LaufImport.Gelesen> gelesen = new ArrayList<>();
        int unlesbar = 0;
        ZoneId zone = ZoneId.systemDefault();
        for (File f : dateien) {
            String name = f.getName().toLowerCase(Locale.ROOT);
            try {
                if (name.endsWith(".zip")) {
                    gelesen.addAll(LaufAnsicht.stravaArchiv(f, zone));
                } else if (name.endsWith(".csv")) {
                    java.nio.file.Path ordner = f.toPath().getParent();
                    gelesen.addAll(LaufImport.stravaCsv(java.nio.file.Files.readString(f.toPath()), n -> LaufAnsicht.spurLesen(ordner.resolve(n).toFile(), zone), zone));
                } else {
                    LaufAnsicht.spurLesen(f, zone).ifPresent(gelesen::add);
                }
            } catch (IOException | RuntimeException kaputt) {
                unlesbar++;
            }
        }
        if (gelesen.isEmpty()) {
            throw new IllegalArgumentException(Sprache.t("In den Dateien steht kein Lauf mit Zeit und Strecke.", "The files contain no run with time and distance."));
        }
        LebenService.ImportZahlen z = dienst.laufImportieren(profilId, gelesen);
        if (Sprache.englisch()) {
            return z.neu() + (z.neu() == 1 ? " run" : " runs") + " imported" + (z.doppelt() > 0 ? ", " + z.doppelt() + " already there" : "")
                    + (unlesbar > 0 ? ", " + unlesbar + " file(s) unreadable." : ".");
        }
        return z.neu() + (z.neu() == 1 ? " Lauf" : " Läufe") + " übernommen" + (z.doppelt() > 0 ? ", " + z.doppelt() + " schon vorhanden" : "")
                + (unlesbar > 0 ? ", " + unlesbar + " Datei(en) nicht lesbar." : ".");
    }

    /** Ergebnis eines Kontoauszug-Imports: Meldung, Konto und letzter Buchungstag (dorthin springt die Seite). */
    record Konto(String meldung, String konto, LocalDate bis) { }

    /**
     * Kontoauszüge lesen, nach dem Konto fragen und übernehmen.
     *
     * @param kontoWahl bekommt die Frage (Anzahl und Zeitraum); leer = abgebrochen
     * @return leer, wenn abgebrochen
     */
    static Optional<Konto> kontoauszug(LebenService dienst, Long profilId, List<File> dateien, Function<String, Optional<String>> kontoWahl) {
        return kontoauszugUebernehmen(dienst, profilId, kontoauszugLesen(dateien), kontoWahl);
    }

    /** P5: Ergebnis des Lesens im Hintergrund; ein Fehler kommt als Satz zurück, nicht als Ausnahme (die nennt die Datei und käme sonst ins Log). */
    record Gelesen(KontoauszugLeser.Ergebnis ergebnis, String fehler) { }

    /** P5: nur das Lesen (bei PDF langsam), für {@link HintergrundArbeit}; nichts wird gespeichert. */
    static Gelesen kontoauszugLesenFuerHintergrund(List<File> dateien) {
        try {
            return new Gelesen(kontoauszugLesen(dateien), null);
        } catch (IllegalArgumentException falsch) {
            return new Gelesen(null, falsch.getMessage());
        }
    }

    /** Liest und prüft die Kontoauszüge; ein Fehler als IllegalArgumentException mit einem Satz. */
    private static KontoauszugLeser.Ergebnis kontoauszugLesen(List<File> dateien) {
        List<KontoauszugLeser.Ergebnis> teile = new ArrayList<>();
        for (File datei : dateien) {
            if (datei.length() > 20L * 1024 * 1024) {
                throw new IllegalArgumentException(de.studienplaner.service.FehlerText.KONTOAUSZUG_ZU_GROSS);
            }
            try {
                teile.add(KontoauszugLeser.lesen(datei.getName(), java.nio.file.Files.readAllBytes(datei.toPath())));
            } catch (IOException nichtLesbar) {
                throw new IllegalArgumentException(de.studienplaner.service.FehlerText.KONTOAUSZUG_DATEI_UNLESBAR);
            }
        }
        KontoauszugLeser.Ergebnis e = KontoauszugLeser.zusammen(teile);
        KontoauszugLeser.fehler(e).ifPresent(f -> {
            throw new IllegalArgumentException(f);
        });
        return e;
    }

    /** Fragt nach dem Konto und übernimmt die gelesenen Buchungen (Oberflächen-Thread: die Frage ist ein Dialog); leer, wenn abgebrochen. */
    static Optional<Konto> kontoauszugUebernehmen(LebenService dienst, Long profilId, KontoauszugLeser.Ergebnis e, Function<String, Optional<String>> kontoWahl) {
        LocalDate von = e.buchungen().stream().map(KontoauszugLeser.Buchung::datum).min(LocalDate::compareTo).orElseThrow();
        LocalDate bis = e.buchungen().stream().map(KontoauszugLeser.Buchung::datum).max(LocalDate::compareTo).orElseThrow();
        Optional<String> ziel = kontoWahl.apply(Sprache.englisch()
                ? e.buchungen().size() + " entries from " + TAG.format(von) + " to " + TAG.format(bis) + ". Which account?"
                : e.buchungen().size() + " Buchungen vom " + TAG.format(von) + " bis " + TAG.format(bis) + ". In welches Konto?");
        if (ziel.isEmpty()) {
            return Optional.empty();
        }
        LebenService.ImportZahlen z = dienst.kontoauszugImportieren(profilId, ziel.get(), e);
        String meldung = Sprache.englisch()
                ? z.neu() + " entries imported" + (z.doppelt() > 0 ? ", " + z.doppelt() + " already there" : "")
                        + (e.uebersprungen() > 0 ? ", " + e.uebersprungen() + " rows unreadable." : ".")
                : z.neu() + " Buchungen übernommen" + (z.doppelt() > 0 ? ", " + z.doppelt() + " schon vorhanden" : "")
                        + (e.uebersprungen() > 0 ? ", " + e.uebersprungen() + " Zeilen nicht lesbar." : ".");
        return Optional.of(new Konto(meldung, ziel.get().strip(), bis));
    }

    /** Fragt nach dem Konto (vorhandene zur Wahl, ein neues lässt sich eintippen). */
    static Optional<String> kontoFragen(LebenService dienst, Long profilId, String vorgabe, String frage) {
        javafx.scene.control.ChoiceDialog<String> dialog = new javafx.scene.control.ChoiceDialog<>(vorgabe != null ? vorgabe : "Mein Konto", // bleibt deutsch: gespeicherter Kontoname (Tests)
                java.util.stream.Stream.concat(java.util.stream.Stream.of("Mein Konto", "Gemeinsames Konto"), dienst.konten(profilId).stream()).distinct().toList());
        dialog.setTitle(Sprache.t("Kontoauszug importieren", "Import bank statement"));
        dialog.setHeaderText(frage);
        dialog.setContentText(Sprache.t("Konto", "Account"));
        javafx.scene.control.ComboBox<?> feld = (javafx.scene.control.ComboBox<?>) dialog.getDialogPane().lookup(".combo-box");
        if (feld != null) {
            feld.setEditable(true); // ein neues Konto einfach eintippen
        }
        Formularbausteine.stylen(dialog.getDialogPane()); // Runde 15: dunkles Design und eigene Titelleiste
        Optional<String> antwort = dialog.showAndWait();
        if (feld != null && antwort.isPresent() && feld.getEditor().getText() != null && !feld.getEditor().getText().isBlank()) {
            return Optional.of(feld.getEditor().getText().strip());
        }
        return antwort.filter(t -> !t.isBlank());
    }

    /** Öffnet die Dateiauswahl (mehrere Dateien); leer, wenn abgebrochen. */
    static List<File> waehlen(javafx.scene.Node bezug, String titel, String filterName, List<String> endungen) {
        javafx.stage.FileChooser wahl = new javafx.stage.FileChooser();
        wahl.setTitle(titel);
        wahl.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter(filterName, endungen.stream().map(e -> "*" + e).toList()));
        List<File> dateien = wahl.showOpenMultipleDialog(bezug.getScene() == null ? null : bezug.getScene().getWindow());
        return dateien == null ? List.of() : dateien;
    }
}
