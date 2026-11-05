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
 *   <li>Aufbewahrung normal: die {@value #NORMAL_BEHALTEN} neuesten plus die erste Sicherung jedes Tages (bis {@value #TAGE} Tage
 *       zurück); winzig: die {@value #WINZIG_BEHALTEN} neuesten. Andere Dateien im Ordner bleiben unberührt.</li>
 * </ul>
 */
public final class DatenSicherung {

    public static final long WINZIG_GRENZE = 100 * 1024;
    public static final int ABSTAND_MINUTEN = 10;
    public static final int NORMAL_BEHALTEN = 10;
    public static final int WINZIG_BEHALTEN = 5;
    public static final int TAGE = 14;

    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final Pattern NAME = Pattern.compile("^studienplaner-(\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2})(-winzig)?\\.mv\\.db$");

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

    private record Eintrag(Path datei, LocalDateTime zeit, boolean winzig) {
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
            boolean winzig = Files.size(quelle) < WINZIG_GRENZE;
            Files.createDirectories(ordner);
            if (zuNah(eintraege(ordner), winzig, jetzt)) {
                return new Ergebnis(Status.UEBERSPRUNGEN, null, null, 0);
            }
            Path ziel = ordner.resolve("studienplaner-" + ZEIT.format(jetzt) + (winzig ? "-winzig" : "") + ".mv.db");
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

    /** Zeitpunkt der neuesten Sicherung (aus dem Dateinamen, normal oder winzig); leer, wenn es keine gibt oder der Ordner fehlt. */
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
    private static boolean zuNah(List<Eintrag> alle, boolean winzig, LocalDateTime jetzt) {
        Duration abstand = Duration.ofMinutes(ABSTAND_MINUTEN);
        return alle.stream().filter(e -> e.winzig() == winzig).anyMatch(e -> {
            Duration d = Duration.between(e.zeit(), jetzt);
            return !d.isNegative() && d.compareTo(abstand) < 0;
        });
    }

    /** Wendet die Aufbewahrung an; gibt die Zahl der entfernten Sicherungen zurück. */
    private static int aufraeumen(Path ordner, LocalDateTime jetzt) throws IOException {
        List<Eintrag> alle = eintraege(ordner);
        int weg = 0;
        for (boolean winzig : new boolean[]{false, true}) {
            List<Eintrag> gruppe = alle.stream().filter(e -> e.winzig() == winzig)
                    .sorted(Comparator.comparing(Eintrag::zeit).reversed()).toList();
            Set<Path> behalten = new HashSet<>();
            gruppe.stream().limit(winzig ? WINZIG_BEHALTEN : NORMAL_BEHALTEN).forEach(e -> behalten.add(e.datei()));
            if (!winzig) {
                LocalDate grenze = jetzt.toLocalDate().minusDays(TAGE);
                Map<LocalDate, Eintrag> ersteJeTag = new HashMap<>();
                for (Eintrag e : gruppe) {
                    if (!e.zeit().toLocalDate().isBefore(grenze)) {
                        ersteJeTag.merge(e.zeit().toLocalDate(), e, (a, b) -> a.zeit().isBefore(b.zeit()) ? a : b);
                    }
                }
                ersteJeTag.values().forEach(e -> behalten.add(e.datei()));
            }
            for (Eintrag e : gruppe) {
                if (!behalten.contains(e.datei())) {
                    try {
                        Files.delete(e.datei());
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
                        liste.add(new Eintrag(p, LocalDateTime.parse(m.group(1), ZEIT), m.group(2) != null));
                    } catch (DateTimeParseException unlesbar) {
                        // gleicht dem Muster, ist aber kein Datum: fremd
                    }
                }
            }
        }
        return liste;
    }
}
