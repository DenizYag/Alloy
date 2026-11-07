package de.studienplaner.service;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Wo die Datenbank liegt, unabhängig vom Arbeitsverzeichnis (reine Klasse, kein Spring, kein JavaFX). Der Ordner {@code data} wird
 * so bestimmt:
 * <ol>
 *   <li>Die Systemeigenschaft {@value #SCHALTER} nennt den Ordner (Tests, später jpackage).</li>
 *   <li>Sonst: vom Ort der Klasse (z. B. {@code target/classes}) aufwärts bis zum Ordner mit {@code pom.xml}; dort liegt {@code data}.</li>
 *   <li>Sonst (installiertes Programm ohne {@code pom.xml}): {@code data} neben dem Programm.</li>
 * </ol>
 * Aus dem Ordner folgen die Datei, der Sicherungsordner und die URL für Spring ({@link #jdbcUrl}).
 */
public final class DatenPfad {

    /** Systemeigenschaft: überschreibt den Datenordner. */
    public static final String SCHALTER = "studienplaner.datenordner";
    /** Anfang der URL für eine H2-Datei (damit Tests den Text nicht selbst schreiben). */
    public static final String URL_VORSATZ = "jdbc:h2:" + "file:";
    public static final String DB_NAME = "studienplaner";
    /** Einzige Option der URL: H2 schließt die Datenbank nicht selbst beim Beenden der JVM, das macht {@code stop()} in der richtigen Reihenfolge. */
    public static final String URL_OPTION = ";DB_CLOSE_ON_EXIT=FALSE";

    private DatenPfad() {
    }

    /** Der Datenordner (absolut, ohne Endschrägstrich) und was daraus folgt. */
    public record Ort(Path datenordner) {

        /** Die Datenbankdatei {@code studienplaner.mv.db}. */
        public Path dbDatei() {
            return datenordner.resolve(DB_NAME + ".mv.db");
        }

        public Path sicherungsordner() {
            return datenordner.resolve("sicherung");
        }

        /** "jdbc:h2:file:C:/…/data/studienplaner;DB_CLOSE_ON_EXIT=FALSE": absolut, mit Schrägstrichen (Leerzeichen bleiben). */
        public String jdbcUrl() {
            return DatenPfad.jdbcUrl(datenordner);
        }
    }

    /** Für den Start: Schalter aus den Systemeigenschaften, Ort aus der Klasse {@code anker} (z. B. dem Launcher). */
    public static Ort bestimme(Class<?> anker) {
        return bestimme(codeOrt(anker), System.getProperty(SCHALTER));
    }

    /**
     * @param codeOrt Ordner oder Jar, aus dem das Programm läuft
     * @param schalter Wert der Systemeigenschaft; leer oder null = nicht gesetzt
     */
    public static Ort bestimme(Path codeOrt, String schalter) {
        if (schalter != null && !schalter.isBlank()) {
            return new Ort(absolut(Path.of(schalter.strip())));
        }
        Path ordner = Files.isDirectory(codeOrt) ? codeOrt : codeOrt.toAbsolutePath().getParent();
        for (Path p = ordner == null ? null : ordner.toAbsolutePath(); p != null; p = p.getParent()) {
            if (Files.isRegularFile(p.resolve("pom.xml"))) {
                return new Ort(absolut(p.resolve("data")));
            }
        }
        return new Ort(absolut((ordner == null ? Path.of("") : ordner).resolve("data")));
    }

    /**
     * Die URL für Spring. Ein Semikolon im Pfad geht nicht: H2 liest es als Trennzeichen der Einstellungen.
     *
     * @throws IllegalArgumentException bei einem Semikolon im Pfad
     */
    public static String jdbcUrl(Path datenordner) {
        String pfad = schraegstriche(absolut(datenordner).toString());
        if (pfad.contains(";")) {
            throw new IllegalArgumentException("Der Datenordner darf kein Semikolon im Pfad haben.");
        }
        return URL_VORSATZ + pfad + "/" + DB_NAME + URL_OPTION;
    }

    /**
     * Der Ordner, in dem die Datei einer H2-URL liegt ("jdbc:h2:file:./data/studienplaner" ergibt {@code <Arbeitsordner>/data}); so
     * zeigt die App den Ordner, den die Datenbank WIRKLICH öffnet. Leer bei allem, was keine Datei-URL ist (Speicher, Server).
     */
    public static java.util.Optional<Path> ordnerAusUrl(String url) {
        if (url == null || !url.strip().startsWith(URL_VORSATZ)) {
            return java.util.Optional.empty();
        }
        String rest = url.strip().substring(URL_VORSATZ.length());
        int einstellungen = rest.indexOf(';');
        if (einstellungen >= 0) {
            rest = rest.substring(0, einstellungen);
        }
        try {
            if (rest.startsWith("~/")) {
                rest = System.getProperty("user.home") + "/" + rest.substring(2);
            }
            return java.util.Optional.ofNullable(absolut(Path.of(rest)).getParent());
        } catch (RuntimeException ungueltig) {
            return java.util.Optional.empty();
        }
    }

    /** Backslashes zu Schrägstrichen, ohne Endschrägstrich. */
    static String schraegstriche(String pfad) {
        String s = pfad.replace('\\', '/');
        return s.length() > 1 && s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }

    private static Path absolut(Path p) {
        return p.toAbsolutePath().normalize();
    }

    private static Path codeOrt(Class<?> anker) {
        try {
            var quelle = anker.getProtectionDomain().getCodeSource();
            if (quelle != null && quelle.getLocation() != null) {
                return Path.of(quelle.getLocation().toURI());
            }
        } catch (URISyntaxException | RuntimeException unlesbar) {
            // fällt unten auf das Arbeitsverzeichnis zurück
        }
        return Path.of("").toAbsolutePath();
    }
}
