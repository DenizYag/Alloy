package de.studienplaner.service;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Der SQL-Export beim Beenden (reine Klasse, kein Spring, kein JavaFX): ein Skript {@code studienplaner-<Zeit>.sql} (H2 {@code SCRIPT TO}) im
 * Sicherungsordner. Es ist ein Rückweg, der nicht von der Datenbankdatei abhängt: Fällt die Datei auf einen alten Stand zurück (so geschehen),
 * lässt sich der letzte gute Stand aus dem Skript wieder herstellen. Das Skript enthält alle Daten und bleibt nur lokal ({@code data/} ist nicht
 * im Repository).
 * <ul>
 *   <li>Es wird nur im Sicherungsordner geschrieben, über {@code .tmp} und Umbenennen; nie überschrieben, nie blockierend (jeder Fehler gibt
 *       "kein Export" zurück).</li>
 *   <li>Aufbewahrung: die {@value #BEHALTEN} neuesten; ein Export aus einem verdächtigen Stand (deutlich weniger Daten als der Höchststand)
 *       heißt {@code -verdaechtig}, wird getrennt gezählt ({@value #VERDAECHTIG_BEHALTEN}) und verdrängt nie einen guten. Andere Dateien bleiben
 *       unberührt.</li>
 * </ul>
 */
public final class DatenExport {

    public static final int BEHALTEN = 5;
    public static final int VERDAECHTIG_BEHALTEN = 2;
    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final Pattern NAME = Pattern.compile("studienplaner-(\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2})(-verdaechtig)?\\.sql");

    private DatenExport() {
    }

    /** Ein Export im Sicherungsordner: Datei, Zeit aus dem Namen, aus einem verdächtigen Stand ({@code -verdaechtig}). */
    public record Eintrag(Path datei, LocalDateTime zeit, boolean verdaechtig) {
    }

    /**
     * Schreibt den Export und räumt auf.
     *
     * @param verdaechtig der Stand liegt deutlich unter dem Höchststand (oder die Datenbank war winzig)
     * @param schreiber   schreibt das Skript in die übergebene Datei (H2: {@code SCRIPT TO}); darf werfen
     * @return die neue Datei; leer, wenn nichts geschrieben wurde (Fehler, leere Datei, Name schon vergeben)
     */
    public static Optional<Path> exportieren(DatenPfad.Ort ort, LocalDateTime jetzt, boolean verdaechtig, Consumer<Path> schreiber) {
        Path ordner = ort.sicherungsordner();
        Path tmp = null;
        try {
            Files.createDirectories(ordner);
            Path ziel = ordner.resolve("studienplaner-" + ZEIT.format(jetzt) + (verdaechtig ? "-verdaechtig" : "") + ".sql");
            if (Files.exists(ziel)) {
                return Optional.empty();
            }
            tmp = ordner.resolve(ziel.getFileName() + ".tmp");
            Files.deleteIfExists(tmp); // nur die eigene halbe Datei eines früheren Versuchs
            schreiber.accept(tmp);
            if (!Files.isRegularFile(tmp) || Files.size(tmp) == 0) {
                Files.deleteIfExists(tmp);
                return Optional.empty();
            }
            try {
                Files.move(tmp, ziel, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException nichtAtomar) {
                Files.move(tmp, ziel);
            }
            tmp = null;
            aufraeumen(ordner);
            return Optional.of(ziel);
        } catch (IOException | RuntimeException problem) {
            if (tmp != null) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException | RuntimeException ignorieren) {
                    // die halbe Datei bleibt liegen, zählt aber nie als Export (Endung .tmp)
                }
            }
            return Optional.empty();
        }
    }

    /**
     * Die Sicherung VOR einem bewussten Löschen (zum Beispiel doppelter Versuche): ein SQL-Skript {@code vor-loeschen-<Zeit>.sql} im
     * Sicherungsordner. Der Name gehört nicht zu den Exporten des Beendens, die Aufbewahrung dort fasst es nie an. Nie überschreiben; leer bei jedem
     * Fehler (dann darf nicht gelöscht werden).
     */
    public static Optional<Path> vorLoeschen(DatenPfad.Ort ort, LocalDateTime jetzt, Consumer<Path> schreiber) {
        Path tmp = null;
        try {
            Files.createDirectories(ort.sicherungsordner());
            Path ziel = ort.sicherungsordner().resolve("vor-loeschen-" + ZEIT.format(jetzt) + ".sql");
            if (Files.exists(ziel)) {
                return Optional.empty();
            }
            tmp = ort.sicherungsordner().resolve(ziel.getFileName() + ".tmp");
            Files.deleteIfExists(tmp);
            schreiber.accept(tmp);
            if (!Files.isRegularFile(tmp) || Files.size(tmp) == 0) {
                Files.deleteIfExists(tmp);
                return Optional.empty();
            }
            Files.move(tmp, ziel);
            return Optional.of(ziel);
        } catch (IOException | RuntimeException problem) {
            try {
                if (tmp != null) {
                    Files.deleteIfExists(tmp);
                }
            } catch (IOException | RuntimeException ignorieren) {
                // die halbe Datei bleibt liegen, zählt aber nie als Sicherung (Endung .tmp)
            }
            return Optional.empty();
        }
    }

    /** Die Begleitdatei eines Exports: {@code <Name>.stand} mit den Zahlen, die der Export enthalten muss (Grundlage der Vollständigkeitsprüfung). */
    public static Path standDatei(Path export) {
        return export.resolveSibling(export.getFileName() + ".stand");
    }

    public static void standNotieren(Path export, DatenStand stand) {
        try {
            Files.writeString(standDatei(export), stand.alsText());
        } catch (IOException | RuntimeException ignorieren) {
            // ohne Begleitdatei bietet die Wiederherstellung diesen Export nicht an
        }
    }

    /** Der neueste Export aus einem guten Stand (nicht {@code -verdaechtig}); leer, wenn es keinen gibt. */
    public static Optional<Path> neuester(DatenPfad.Ort ort) {
        try {
            return eintraege(ort.sicherungsordner()).stream().filter(e -> !e.verdaechtig()).max(Comparator.comparing(Eintrag::zeit)).map(Eintrag::datei);
        } catch (IOException | RuntimeException keinOrdner) {
            return Optional.empty();
        }
    }

    /** Alle Exporte im Sicherungsordner, neueste zuerst (auch verdächtige); leer, wenn es keinen gibt oder der Ordner nicht lesbar ist. */
    public static List<Eintrag> alle(DatenPfad.Ort ort) {
        try {
            return eintraege(ort.sicherungsordner()).stream().sorted(Comparator.comparing(Eintrag::zeit).reversed()).toList();
        } catch (IOException | RuntimeException keinOrdner) {
            return List.of();
        }
    }

    /** Der Befehl für H2: {@code SCRIPT TO '<Datei>'} (Schrägstriche, ein Hochkomma im Pfad wird verdoppelt). */
    public static String skriptBefehl(Path datei) {
        return "SCRIPT TO '" + datei.toAbsolutePath().toString().replace('\\', '/').replace("'", "''") + "'";
    }

    private static void aufraeumen(Path ordner) throws IOException {
        for (boolean verdaechtig : new boolean[] {false, true}) {
            List<Eintrag> gruppe = new ArrayList<>(eintraege(ordner).stream().filter(e -> e.verdaechtig() == verdaechtig).toList());
            gruppe.sort(Comparator.comparing(Eintrag::zeit).reversed());
            int behalten = verdaechtig ? VERDAECHTIG_BEHALTEN : BEHALTEN;
            for (int i = behalten; i < gruppe.size(); i++) {
                Files.deleteIfExists(gruppe.get(i).datei()); // nur eine Datei mit dem Namen eines Exports
                Files.deleteIfExists(standDatei(gruppe.get(i).datei())); // und seine Begleitdatei
            }
        }
    }

    private static List<Eintrag> eintraege(Path ordner) throws IOException {
        List<Eintrag> liste = new ArrayList<>();
        if (!Files.isDirectory(ordner)) {
            return liste;
        }
        try (Stream<Path> dateien = Files.list(ordner)) {
            for (Path p : (Iterable<Path>) dateien::iterator) {
                Matcher m = NAME.matcher(p.getFileName().toString());
                if (m.matches() && Files.isRegularFile(p)) {
                    liste.add(new Eintrag(p, LocalDateTime.parse(m.group(1), ZEIT), m.group(2) != null));
                }
            }
        }
        return liste;
    }
}
