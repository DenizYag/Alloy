package de.studienplaner.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Wiederherstellung aus dem neuesten SQL-Export (reine Klasse, kein Spring, kein JavaFX; wirft nie). Zwei Schritte, nie automatisch:
 * <ol>
 *   <li>{@link #angebot}: Hat die Datenbank deutlich weniger Daten als der neueste gute Export und ist dieser Export nachweislich vollständig
 *       (in einer Wegwerf-Datenbank geladen und gezählt, gleich der Begleitdatei {@code .stand}), gibt es ein Angebot. Der Nutzer entscheidet.</li>
 *   <li>{@link #vormerken}: Bei Ja steht der Wunsch in {@value #MARKE}. {@link #ausfuehren} läuft beim nächsten Start VOR Spring: baut aus dem Export
 *       eine neue Datenbank im Wegwerf-Ordner, prüft sie (Zahlen), kopiert die jetzige Datenbank nach {@code vor-wiederherstellung-<Zeit>.mv.db}
 *       und tauscht erst dann aus. Bei jedem Fehler bleibt die jetzige Datenbank unverändert. Gelöscht wird nie etwas außer dem eigenen Wegwerf-Ordner.</li>
 * </ol>
 */
public final class DatenWiederherstellung {

    public static final String MARKE = "wiederherstellen.txt";
    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private DatenWiederherstellung() {
    }

    /** @param export der Export (im Sicherungsordner); @param inhalt was darin steht (geprüft) */
    public record Angebot(Path export, DatenStand inhalt) {
    }

    /** Das Angebot; leer, wenn die Daten reichen, es keinen vollständigen Export gibt oder etwas nicht lesbar ist. */
    public static Optional<Angebot> angebot(DatenPfad.Ort ort, DatenStand aktuell) {
        try {
            // Nur anbieten, wenn die Datenbank nach derselben Regel wie die Verlust-Warnung zu wenig hat.
            return DatenExport.neuester(ort).flatMap(export -> angebotFuer(ort, export))
                    .filter(a -> DatenStandPruefung.pruefen(Optional.of(a.inhalt()), aktuell).isPresent());
        } catch (RuntimeException unerwartet) {
            return Optional.empty();
        }
    }

    /**
     * Das Angebot für einen selbst gewählten Export (Optionen, "Aus Sicherung wiederherstellen"): ohne die Frage, ob die Datenbank zu wenig hat,
     * aber nur, wenn der Export nachweislich vollständig ist. Leer sonst oder wenn etwas nicht lesbar ist.
     */
    public static Optional<Angebot> angebotFuer(DatenPfad.Ort ort, Path export) {
        try {
            Optional<DatenStand> inhalt = DatenZaehler.ausExport(export);
            if (inhalt.isEmpty() || !vollstaendig(ort, export, inhalt.get())) {
                return Optional.empty();
            }
            return Optional.of(new Angebot(export, inhalt.get()));
        } catch (RuntimeException unerwartet) {
            return Optional.empty();
        }
    }

    /** Vollständig = gleich dem Stand, den die Begleitdatei für den Export nennt; ohne Begleitdatei: gleich dem letzten Stand oder dem Höchststand. */
    private static boolean vollstaendig(DatenPfad.Ort ort, Path export, DatenStand inhalt) {
        Optional<DatenStand> notiert = DatenStandDatei.lesenAus(DatenExport.standDatei(export));
        if (notiert.isPresent()) {
            return notiert.get().equals(inhalt);
        }
        return DatenStandDatei.lesenLetzter(ort).filter(inhalt::equals).isPresent() || DatenStandDatei.lesen(ort).filter(inhalt::equals).isPresent();
    }

    /** Merkt den Wunsch für den nächsten Start vor. @return ob die Marke geschrieben wurde */
    public static boolean vormerken(DatenPfad.Ort ort, Angebot angebot) {
        try {
            Files.createDirectories(ort.sicherungsordner());
            Path marke = ort.sicherungsordner().resolve(MARKE);
            Path tmp = marke.resolveSibling(MARKE + ".tmp");
            Files.writeString(tmp, "export=" + angebot.export().getFileName() + "\n" + angebot.inhalt().alsText());
            Files.move(tmp, marke, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException | RuntimeException nein) {
            return false;
        }
    }

    /** Liegt ein vorgemerkter Wunsch vor? */
    public static boolean vorgemerkt(DatenPfad.Ort ort) {
        return Files.isRegularFile(ort.sicherungsordner().resolve(MARKE));
    }

    /**
     * Beim Start vor Spring. @return die Meldung (Erfolg oder Fehler); leer, wenn nichts vorgemerkt war. Die Marke wird immer entfernt (kein Wiederholen
     * in einer Schleife); die jetzige Datenbank bleibt bei jedem Fehler unberührt.
     */
    public static Optional<String> ausfuehren(DatenPfad.Ort ort, LocalDateTime jetzt) {
        Path marke = ort.sicherungsordner().resolve(MARKE);
        if (!Files.isRegularFile(marke)) {
            return Optional.empty();
        }
        Path wegwerf = null;
        try {
            String text = Files.readString(marke);
            Files.deleteIfExists(marke); // die eigene Marke
            String exportName = text.lines().filter(z -> z.startsWith("export=")).map(z -> z.substring(7).trim()).findFirst().orElse("");
            Optional<DatenStand> erwartet = DatenStand.lesen(text);
            Path export = ort.sicherungsordner().resolve(exportName);
            // Nur ein Export im Sicherungsordner, nie ein Pfad von woanders (kein "..", kein Unterordner).
            if (erwartet.isEmpty() || !export.normalize().getParent().equals(ort.sicherungsordner().normalize()) || !Files.isRegularFile(export)
                    || !exportName.endsWith(".sql")) {
                return Optional.of(DatenSicherungText.wiederherstellenFehler(Sprache.t("der Export fehlt oder ist nicht lesbar", "the export is missing or not readable")));
            }
            if (!DatenZaehler.ausExport(export).equals(erwartet)) {
                return Optional.of(DatenSicherungText.wiederherstellenFehler(Sprache.t("der Export ist nicht vollständig", "the export is incomplete")));
            }
            wegwerf = Files.createTempDirectory(ort.sicherungsordner(), "wiederherstellung-");
            try (Connection c = DriverManager.getConnection(DatenPfad.jdbcUrl(wegwerf), "sa", ""); Statement s = c.createStatement()) {
                s.execute("RUNSCRIPT FROM '" + export.toAbsolutePath().toString().replace('\\', '/').replace("'", "''") + "'");
                s.execute("SHUTDOWN");
            }
            Path neu = wegwerf.resolve(DatenPfad.DB_NAME + ".mv.db");
            if (!DatenZaehler.ausDatei(neu).equals(erwartet)) {
                return Optional.of(DatenSicherungText.wiederherstellenFehler(Sprache.t("die neue Datenbank hat nicht die erwarteten Zahlen", "the new database does not have the expected counts")));
            }
            Path alt = ort.dbDatei();
            Path kopie = null;
            if (Files.isRegularFile(alt)) { // zuerst die Kopie der jetzigen Datenbank, erst danach wird getauscht
                kopie = ort.sicherungsordner().resolve("vor-wiederherstellung-" + ZEIT.format(jetzt) + ".mv.db");
                Files.copy(alt, kopie);
                if (Files.size(kopie) != Files.size(alt)) {
                    return Optional.of(DatenSicherungText.wiederherstellenFehler(Sprache.t("die Kopie der jetzigen Datenbank ist unvollständig", "the copy of the current database is incomplete")));
                }
            }
            Files.move(neu, alt, StandardCopyOption.REPLACE_EXISTING);
            return Optional.of(DatenSicherungText.wiederhergestellt(export.getFileName().toString(), erwartet.get(),
                    kopie == null ? Optional.empty() : Optional.of(kopie.getFileName().toString())));
        } catch (IOException | SQLException | RuntimeException problem) {
            return Optional.of(DatenSicherungText.wiederherstellenFehler(problem.getClass().getSimpleName()));
        } finally {
            wegwerfLoeschen(wegwerf);
        }
    }

    /** Löscht nur den eigenen Wegwerf-Ordner samt Inhalt. */
    private static void wegwerfLoeschen(Path ordner) {
        if (ordner == null) {
            return;
        }
        try (Stream<Path> alle = Files.walk(ordner)) {
            for (Path p : (Iterable<Path>) alle.sorted(java.util.Comparator.reverseOrder())::iterator) {
                Files.deleteIfExists(p);
            }
        } catch (IOException | RuntimeException bleibtLiegen) {
            // ein leerer Hilfsordner im Sicherungsordner, schadet nicht
        }
    }
}
