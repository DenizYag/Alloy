package de.studienplaner.service;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Sichert beim Start die Datenbankdatei (reine Klasse, kein Spring, kein JavaFX; läuft VOR dem Start von Spring, die Uhr kommt als
 * Parameter). Die Kopie heißt {@code <data>/sicherung/studienplaner-JJJJ-MM-TT_HH-MM-SS.mv.db}; sie entsteht zuerst als {@code .tmp}
 * und wird dann umbenannt, damit nie eine halbe Datei als Sicherung zählt.
 * <ul>
 *   <li>Fehlt die Datenbank (erste Installation): nichts, keine Meldung.</li>
 *   <li>Ein Fehler wird nie geworfen, sondern als {@link Status#FEHLER} gemeldet; die App startet trotzdem.</li>
 *   <li>Mindestabstand {@value #ABSTAND_MINUTEN} Minuten zur letzten Sicherung derselben Klasse.</li>
 *   <li>Unter {@value #WINZIG_GRENZE} Byte ist die Datei "winzig" (Namenszusatz {@code -winzig}). Winzige werden getrennt gezählt und
 *       verdrängen nie normale Sicherungen.</li>
 *   <li>Aufbewahrung normal: die {@value #NORMAL_BEHALTEN} neuesten plus die erste und die größte Sicherung jedes Tages (bis
 *       {@value #TAGE} Tage zurück); winzig: die {@value #WINZIG_BEHALTEN} neuesten. Andere Dateien im Ordner bleiben unberührt.</li>
 *   <li>"-verdaechtig" ({@link #verdaechtig}): getrennt gezählt, die {@value #VERDAECHTIG_BEHALTEN} neuesten; sie verdrängt nie eine gute.</li>
 * </ul>
 */
public final class DatenSicherung {

    public static final long WINZIG_GRENZE = 100 * 1024;
    public static final int ABSTAND_MINUTEN = 10;
    public static final int NORMAL_BEHALTEN = 10;
    public static final int WINZIG_BEHALTEN = 5;
    public static final int TAGE = 14;

    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final Pattern NAME = Pattern.compile(
            "^studienplaner-(\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2})(-winzig|-verdaechtig)?\\.mv\\.db$");
    /** Endung der Begleitdatei: der Stand beim letzten Beenden, kopiert zum Zeitpunkt der Sicherung. */
    public static final String BEGLEIT_ENDUNG = ".stand";
    public static final int VERDAECHTIG_BEHALTEN = 5;

    /** Die Klasse einer Sicherung; jede wird getrennt gezählt und verdrängt nie eine andere. */
    private enum Art { NORMAL, WINZIG, VERDAECHTIG;

        String zusatz() {
            return switch (this) {
                case NORMAL -> "";
                case WINZIG -> "-winzig";
                case VERDAECHTIG -> "-verdaechtig";
            };
        }
    }

    public enum Status {
        /** Die Kopie liegt im Sicherungsordner. */
        ERSTELLT,
        /** Zu kurz nach der letzten Sicherung (oder der Name gibt es schon): nichts getan. */
        UEBERSPRUNGEN,
        /** Es gibt noch keine Datenbank (erste Installation). */
        KEINE_QUELLE,
        /** Das Kopieren ging nicht; {@code grund} nennt die Art. */
        FEHLER
    }

    /**
     * @param datei     die neue Sicherung (nur bei ERSTELLT)
     * @param grund     kurze technische Ursache (nur bei FEHLER)
     * @param geloescht wie viele alte Sicherungen die Aufbewahrung entfernt hat
     */
    public record Ergebnis(Status status, Path datei, String grund, int geloescht) {
    }

    private record Eintrag(Path datei, LocalDateTime zeit, Art art, long groesse) {
    }

    private DatenSicherung() {
    }

    /** Sichert {@code <datenordner>/studienplaner.mv.db}; wirft nie. */
    public static Ergebnis sichern(Path datenordner, LocalDateTime jetzt) {
        Path quelle = datenordner.resolve(DatenPfad.DB_NAME + ".mv.db");
        Path ordner = datenordner.resolve("sicherung");
        Path tmp = null;
        try {
            if (!Files.exists(quelle)) {
                return new Ergebnis(Status.KEINE_QUELLE, null, null, 0);
            }
            if (!Files.isRegularFile(quelle)) {
                return fehler("Die Datenbank ist keine Datei");
            }
            Art art = Files.size(quelle) < WINZIG_GRENZE ? Art.WINZIG : verdaechtig(datenordner) ? Art.VERDAECHTIG : Art.NORMAL;
            Files.createDirectories(ordner);
            if (zuNah(eintraege(ordner), art, jetzt)) {
                return new Ergebnis(Status.UEBERSPRUNGEN, null, null, 0);
            }
            Path ziel = ordner.resolve("studienplaner-" + ZEIT.format(jetzt) + art.zusatz() + ".mv.db");
            if (Files.exists(ziel)) {
                return new Ergebnis(Status.UEBERSPRUNGEN, null, null, 0);
            }
            tmp = ordner.resolve(ziel.getFileName() + ".tmp");
            Files.copy(quelle, tmp, StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.move(tmp, ziel, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException nichtAtomar) {
                Files.move(tmp, ziel);
            }
            tmp = null;
            begleitdateiKopieren(datenordner, ziel);
            return new Ergebnis(Status.ERSTELLT, ziel, null, aufraeumen(ordner, jetzt));
        } catch (IOException | RuntimeException problem) {
            if (tmp != null) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException | RuntimeException ignorieren) {
                    // die halbe Kopie bleibt, zählt aber nie als Sicherung (Endung .tmp)
                }
            }
            return fehler(problem.getClass().getSimpleName());
        }
    }

    /**
     * Verdächtig: Der Stand beim letzten Beenden (Begleitdatei {@value DatenStandDatei#LETZTER}) liegt deutlich unter dem Höchststand
     * (gleiche Regel wie die Verlust-Warnung). Das gelingt ohne die Datenbank zu öffnen; fehlt eine der beiden Dateien, gilt die
     * Sicherung als normal. Eine reine Größenregel würde den Verlust vom 07.11. nicht erkennen (die kleinere Datei war nur 2 % kleiner).
     */
    private static boolean verdaechtig(Path datenordner) {
        var hoechst = DatenStandDatei.lesen(datenordner);
        var letzter = DatenStandDatei.lesenLetzter(datenordner);
        return hoechst.isPresent() && letzter.isPresent() && DatenStandPruefung.pruefen(hoechst, letzter.get()).isPresent();
    }

    /** Kopiert den Stand beim letzten Beenden neben die Sicherung ({@code <Name>.stand}); ein Fehler ist hier nie schlimm. */
    private static void begleitdateiKopieren(Path datenordner, Path sicherung) {
        Path stand = DatenStandDatei.letzterDatei(datenordner);
        try {
            if (Files.isRegularFile(stand)) {
                Files.copy(stand, begleitdatei(sicherung), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException ignorieren) {
            // ohne Begleitdatei gilt die Sicherung als normal
        }
    }

    private static Path begleitdatei(Path sicherung) {
        String name = sicherung.getFileName().toString();
        return sicherung.resolveSibling(name.substring(0, name.length() - ".mv.db".length()) + BEGLEIT_ENDUNG);
    }

    /** Zeitpunkt der neuesten Sicherung (aus dem Dateinamen, jede Klasse); leer, wenn es keine gibt oder der Ordner fehlt. */
    public static java.util.Optional<LocalDateTime> letzte(Path datenordner) {
        try {
            return eintraege(datenordner.resolve("sicherung")).stream().map(Eintrag::zeit).max(Comparator.naturalOrder());
        } catch (IOException | RuntimeException keinOrdner) {
            return java.util.Optional.empty();
        }
    }

    /** Ist die vorhandene Datenbank unter der Winzig-Grenze? Nein, wenn es sie nicht gibt; bei unlesbarer Größe ja (vorsichtig). */
    public static boolean quelleWinzig(Path datenordner) {
        Path quelle = datenordner.resolve(DatenPfad.DB_NAME + ".mv.db");
        try {
            return Files.exists(quelle) && Files.size(quelle) < WINZIG_GRENZE;
        } catch (IOException | RuntimeException unlesbar) {
            return true;
        }
    }

    private static Ergebnis fehler(String grund) {
        return new Ergebnis(Status.FEHLER, null, grund, 0);
    }

    /** Gibt es in derselben Klasse (normal oder winzig) eine Sicherung, die weniger als den Mindestabstand zurückliegt? */
    private static boolean zuNah(List<Eintrag> alle, Art art, LocalDateTime jetzt) {
        Duration abstand = Duration.ofMinutes(ABSTAND_MINUTEN);
        return alle.stream().filter(e -> e.art() == art).anyMatch(e -> {
            Duration d = Duration.between(e.zeit(), jetzt);
            return !d.isNegative() && d.compareTo(abstand) < 0;
        });
    }

    /** Wendet die Aufbewahrung an; gibt die Zahl der entfernten Sicherungen zurück. */
    private static int aufraeumen(Path ordner, LocalDateTime jetzt) throws IOException {
        List<Eintrag> alle = eintraege(ordner);
        int weg = 0;
        for (Art art : Art.values()) {
            List<Eintrag> gruppe = alle.stream().filter(e -> e.art() == art)
                    .sorted(Comparator.comparing(Eintrag::zeit).reversed()).toList();
            Set<Path> behalten = new HashSet<>();
            gruppe.stream().limit(art == Art.NORMAL ? NORMAL_BEHALTEN : art == Art.WINZIG ? WINZIG_BEHALTEN : VERDAECHTIG_BEHALTEN)
                    .forEach(e -> behalten.add(e.datei()));
            if (art == Art.NORMAL) {
                // Je Tag (bis TAGE zurück) bleiben die erste und die größte Sicherung; bei gleicher Größe gilt die frühere.
                LocalDate grenze = jetzt.toLocalDate().minusDays(TAGE);
                Map<LocalDate, Eintrag> ersteJeTag = new HashMap<>();
                Map<LocalDate, Eintrag> groessteJeTag = new HashMap<>();
                for (Eintrag e : gruppe) {
                    if (!e.zeit().toLocalDate().isBefore(grenze)) {
                        ersteJeTag.merge(e.zeit().toLocalDate(), e, (a, b) -> a.zeit().isBefore(b.zeit()) ? a : b);
                        groessteJeTag.merge(e.zeit().toLocalDate(), e, (a, b) -> b.groesse() > a.groesse()
                                || (b.groesse() == a.groesse() && b.zeit().isBefore(a.zeit())) ? b : a);
                    }
                }
                ersteJeTag.values().forEach(e -> behalten.add(e.datei()));
                groessteJeTag.values().forEach(e -> behalten.add(e.datei()));
            }
            for (Eintrag e : gruppe) {
                if (!behalten.contains(e.datei())) {
                    try {
                        Files.delete(e.datei());
                        Files.deleteIfExists(begleitdatei(e.datei())); // die Begleitdatei geht mit ihrer Sicherung
                        weg++;
                    } catch (IOException | RuntimeException ignorieren) {
                        // bleibt liegen; beim nächsten Start nochmal
                    }
                }
            }
        }
        return weg;
    }

    /** Nur Dateien mit genau unserem Namensmuster; alles andere im Ordner ist fremd und wird nie angefasst. */
    private static List<Eintrag> eintraege(Path ordner) throws IOException {
        List<Eintrag> liste = new ArrayList<>();
        try (Stream<Path> dateien = Files.list(ordner)) {
            for (Path p : (Iterable<Path>) dateien::iterator) {
                Matcher m = NAME.matcher(p.getFileName().toString());
                if (m.matches() && Files.isRegularFile(p)) {
                    try {
                        Art art = m.group(2) == null ? Art.NORMAL : m.group(2).equals("-winzig") ? Art.WINZIG : Art.VERDAECHTIG;
                        liste.add(new Eintrag(p, LocalDateTime.parse(m.group(1), ZEIT), art, Files.size(p)));
                    } catch (DateTimeParseException unlesbar) {
                        // gleicht dem Muster, ist aber kein Datum: fremd
                    }
                }
            }
        }
        return liste;
    }
}
