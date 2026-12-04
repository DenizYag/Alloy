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
 *   <li>"-sauber" ({@link #sauberSichern}): Kopie nach dem Schließen der Datenbank beim Beenden; getrennt gezählt, die
 *       {@value #SAUBER_BEHALTEN} neuesten.</li>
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
            "^studienplaner-(\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2})(-winzig|-verdaechtig|-sauber)?\\.mv\\.db$");
    /** Endung der Begleitdatei: der Stand beim letzten Beenden, kopiert zum Zeitpunkt der Sicherung. */
    public static final String BEGLEIT_ENDUNG = ".stand";
    public static final int VERDAECHTIG_BEHALTEN = 5;
    public static final int SAUBER_BEHALTEN = 5;

    /** Die Klasse einer Sicherung; jede wird getrennt gezählt und verdrängt nie eine andere. */
    private enum Art { NORMAL, WINZIG, VERDAECHTIG, SAUBER;

        String zusatz() {
            return switch (this) {
                case NORMAL -> "";
                case WINZIG -> "-winzig";
                case VERDAECHTIG -> "-verdaechtig";
                case SAUBER -> "-sauber";
            };
        }

        int behalten() {
            return switch (this) {
                case NORMAL -> NORMAL_BEHALTEN;
                case WINZIG -> WINZIG_BEHALTEN;
                case VERDAECHTIG -> VERDAECHTIG_BEHALTEN;
                case SAUBER -> SAUBER_BEHALTEN;
            };
        }

        static Art ausZusatz(String zusatz) {
            for (Art a : values()) {
                if (a.zusatz().equals(zusatz == null ? "" : zusatz)) {
                    return a;
                }
            }
            return NORMAL;
        }
    }

    public enum Status {
        /** Die Kopie liegt im Sicherungsordner. */
        ERSTELLT,
        /** Zu kurz nach der letzten Sicherung (oder der Name gibt es schon): nichts getan. */
        UEBERSPRUNGEN,
        /** Es gibt noch keine Datenbank (erste Installation). */
        KEINE_QUELLE,
        /** Nach dem Beenden geprüft: Die Zahlen der geschlossenen Datei weichen vom erwarteten Stand ab; Kopie liegt als -verdaechtig da. */
        ABWEICHEND,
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

    /** Mit dem Standard-Sicherungsordner {@code <datenordner>/sicherung}. */
    public static Ergebnis sichern(Path datenordner, LocalDateTime jetzt) {
        return sichern(new DatenPfad.Ort(datenordner), jetzt);
    }

    /** Sichert die Datenbankdatei des Ortes in den Sicherungsordner des Ortes; wirft nie. */
    public static Ergebnis sichern(DatenPfad.Ort ort, LocalDateTime jetzt) {
        Path quelle = ort.dbDatei();
        try {
            if (!Files.exists(quelle)) {
                return new Ergebnis(Status.KEINE_QUELLE, null, null, 0);
            }
            if (!Files.isRegularFile(quelle)) {
                return fehler(Sprache.t("Die Datenbank ist keine Datei", "The database is not a file"));
            }
            Art art = Files.size(quelle) < WINZIG_GRENZE ? Art.WINZIG : verdaechtig(ort) ? Art.VERDAECHTIG : Art.NORMAL;
            return kopieren(ort, quelle, art, jetzt);
        } catch (IOException | RuntimeException problem) {
            return fehler(problem.getClass().getSimpleName());
        }
    }

    /**
     * Nach dem sauberen Schließen der Datenbank (App beendet): Kopie mit dem Zusatz {@code -sauber}. Eigene Zählung
     * ({@value #SAUBER_BEHALTEN} neueste), ohne Mindestabstand; eine winzige Datei wird nicht als sauber gesichert. Wirft nie.
     */
    public static Ergebnis sauberSichern(Path datenordner, LocalDateTime jetzt) {
        return sauberSichern(new DatenPfad.Ort(datenordner), jetzt);
    }

    public static Ergebnis sauberSichern(DatenPfad.Ort ort, LocalDateTime jetzt) {
        Path quelle = ort.dbDatei();
        try {
            if (!Files.isRegularFile(quelle)) {
                return new Ergebnis(Status.KEINE_QUELLE, null, null, 0);
            }
            if (Files.size(quelle) < WINZIG_GRENZE) {
                return new Ergebnis(Status.UEBERSPRUNGEN, null, null, 0);
            }
            return kopieren(ort, quelle, Art.SAUBER, jetzt);
        } catch (IOException | RuntimeException problem) {
            return fehler(problem.getClass().getSimpleName());
        }
    }

    /**
     * Wie {@link #sauberSichern(DatenPfad.Ort, LocalDateTime)}, aber mit Prüfung: Die geschlossene Datei wird auf einer Kopie geöffnet und
     * gezählt ({@code zaehler}); nur bei Übereinstimmung mit {@code erwartet} (dem Stand vor dem Schließen) entsteht {@code -sauber}.
     * Sonst wird die Kopie als {@code -verdaechtig} abgelegt (eigene Zählung, verdrängt nie eine gute), die Zahlen stehen in der Datei
     * {@value DatenSauberWarnung#NAME} und der nächste Start meldet sie. Eine bestandene Prüfung löscht diese Warnung. Wirft nie.
     *
     * @return ERSTELLT = geprüft und sauber; ABWEICHEND = abgelegt, aber nicht sauber
     */
    public static Ergebnis sauberSichern(DatenPfad.Ort ort, LocalDateTime jetzt, DatenStand erwartet,
                                         java.util.function.Function<Path, java.util.Optional<DatenStand>> zaehler) {
        Path quelle = ort.dbDatei();
        try {
            if (!Files.isRegularFile(quelle)) {
                return new Ergebnis(Status.KEINE_QUELLE, null, null, 0);
            }
            if (Files.size(quelle) < WINZIG_GRENZE) {
                return new Ergebnis(Status.UEBERSPRUNGEN, null, null, 0);
            }
            java.util.Optional<DatenStand> gefunden = zaehler.apply(quelle);
            boolean passt = gefunden.isPresent() && gefunden.get().equals(erwartet);
            Ergebnis kopie = passt ? kopieren(ort, quelle, Art.SAUBER, jetzt, false) : kopieren(ort, quelle, Art.VERDAECHTIG, jetzt, true);
            if (passt) {
                DatenSauberWarnung.loeschen(ort);
                return kopie;
            }
            DatenSauberWarnung.schreiben(ort, erwartet, gefunden);
            return new Ergebnis(Status.ABWEICHEND, kopie.datei(), kopie.grund(), kopie.geloescht());
        } catch (IOException | RuntimeException problem) {
            return fehler(problem.getClass().getSimpleName());
        }
    }

    /** Die neueste Sicherung mit Zusatz {@code -sauber}; leer, wenn es keine gibt. */
    public static java.util.Optional<Path> neuesteSaubere(Path datenordner) {
        return neuesteSaubere(new DatenPfad.Ort(datenordner));
    }

    public static java.util.Optional<Path> neuesteSaubere(DatenPfad.Ort ort) {
        try {
            return eintraege(ort.sicherungsordner()).stream().filter(e -> e.art() == Art.SAUBER)
                    .max(Comparator.comparing(Eintrag::zeit)).map(Eintrag::datei);
        } catch (IOException | RuntimeException keinOrdner) {
            return java.util.Optional.empty();
        }
    }

    /** Gemeinsamer Teil: Kopie über {@code .tmp}, umbenennen, Begleitdatei, Aufbewahrung. */
    private static Ergebnis kopieren(DatenPfad.Ort ort, Path quelle, Art art, LocalDateTime jetzt) {
        return kopieren(ort, quelle, art, jetzt, false);
    }

    private static Ergebnis kopieren(DatenPfad.Ort ort, Path quelle, Art art, LocalDateTime jetzt, boolean ohneAbstand) {
        Path ordner = ort.sicherungsordner();
        Path tmp = null;
        try {
            Files.createDirectories(ordner);
            if (art != Art.SAUBER && !ohneAbstand && zuNah(eintraege(ordner), art, jetzt)) {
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
            begleitdateiKopieren(ort, ziel);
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
    private static boolean verdaechtig(DatenPfad.Ort ort) {
        var hoechst = DatenStandDatei.lesen(ort);
        var letzter = DatenStandDatei.lesenLetzter(ort);
        return hoechst.isPresent() && letzter.isPresent() && DatenStandPruefung.pruefen(hoechst, letzter.get()).isPresent();
    }

    /** Kopiert den Stand beim letzten Beenden neben die Sicherung ({@code <Name>.stand}); ein Fehler ist hier nie schlimm. */
    private static void begleitdateiKopieren(DatenPfad.Ort ort, Path sicherung) {
        Path stand = DatenStandDatei.letzterDatei(ort);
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
        return letzte(new DatenPfad.Ort(datenordner));
    }

    public static java.util.Optional<LocalDateTime> letzte(DatenPfad.Ort ort) {
        try {
            return eintraege(ort.sicherungsordner()).stream().map(Eintrag::zeit).max(Comparator.naturalOrder());
        } catch (IOException | RuntimeException keinOrdner) {
            return java.util.Optional.empty();
        }
    }

    /** Ist die vorhandene Datenbank unter der Winzig-Grenze? Nein, wenn es sie nicht gibt; bei unlesbarer Größe ja (vorsichtig). */
    public static boolean quelleWinzig(Path datenordner) {
        return quelleWinzig(new DatenPfad.Ort(datenordner));
    }

    public static boolean quelleWinzig(DatenPfad.Ort ort) {
        Path quelle = ort.dbDatei();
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
            gruppe.stream().limit(art.behalten()).forEach(e -> behalten.add(e.datei()));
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
                        Art art = Art.ausZusatz(m.group(2));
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
