package de.studienplaner.service;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Wo die Datenbank liegt, unabhängig vom Arbeitsverzeichnis (reine Klasse, kein Spring, kein JavaFX). Der Datenordner wird so bestimmt:
 * <ol>
 *   <li>Die Systemeigenschaft {@value #SCHALTER} nennt den Ordner (Tests, später jpackage). Dann wird die Einstellungsdatei NICHT gelesen.</li>
 *   <li>Sonst die Einstellungsdatei {@value #EINSTELLUNGSDATEI} neben dem Programm (Schlüssel {@code datenordner}, in den Optionen änderbar).</li>
 *   <li>Sonst: vom Ort der Klasse (z. B. {@code target/classes}) aufwärts bis zum Ordner mit {@code pom.xml}; dort liegt {@code data}.</li>
 *   <li>Sonst (installiertes Programm ohne {@code pom.xml}): {@code data} neben dem Programm.</li>
 * </ol>
 * Der Sicherungsordner folgt derselben Reihenfolge ({@value #SCHALTER_SICHERUNG}, Schlüssel {@code sicherungsordner}); ohne Angabe ist er
 * {@code <Datenordner>/sicherung}. Aus dem Datenordner folgen die Datei und die URL für Spring ({@link #jdbcUrl}). Das Programm liegt im
 * Ordner mit {@code pom.xml}, sonst dort, wo die Klassen liegen ({@link #programmOrdner}).
 */
public final class DatenPfad {

    /** Systemeigenschaft: überschreibt den Datenordner. */
    public static final String SCHALTER = "studienplaner.datenordner";
    /** Systemeigenschaft: überschreibt den Sicherungsordner. */
    public static final String SCHALTER_SICHERUNG = "studienplaner.sicherungsordner";
    /** Die Einstellungsdatei neben dem Programm ({@link DatenOrtDatei}). */
    public static final String EINSTELLUNGSDATEI = "studienplaner.properties";
    /** Anfang der URL für eine H2-Datei (damit Tests den Text nicht selbst schreiben). */
    public static final String URL_VORSATZ = "jdbc:h2:" + "file:";
    public static final String DB_NAME = "studienplaner";
    /**
     * Die Optionen der URL: {@code DB_CLOSE_ON_EXIT=FALSE}: H2 schließt die Datenbank nicht selbst beim Beenden der JVM, das macht {@code stop()}
     * in der richtigen Reihenfolge. {@code AUTO_COMPACT_FILL_RATE=0} und {@code MAX_COMPACT_TIME=0}: H2 verdichtet die Datei weder im Betrieb noch
     * beim Schließen (es schreibt Chunks nicht um und verschiebt sie nicht). Hintergrund: Mehrmals öffnete H2 eine sauber beendete Datei auf einem
     * alten Stand (Chunk 2021) zurück, weil kein neuerer Chunk-Satz mehr vollständig gültig war; das Umschreiben beim Schließen ist der Verdacht
     * (nicht belegt, im Versuch mit erfundenen Daten nicht reproduzierbar). Der Preis: Die Datei wächst schneller; sie ist klein (unter 1 MB).
     */
    public static final String URL_OPTION = ";DB_CLOSE_ON_EXIT=FALSE;AUTO_COMPACT_FILL_RATE=0;MAX_COMPACT_TIME=0";

    private DatenPfad() {
    }

    /**
     * Der Datenordner und der Sicherungsordner (absolut, ohne Endschrägstrich) und was daraus folgt. Ohne Sicherungsordner ist er
     * {@code <Datenordner>/sicherung}.
     */
    public record Ort(Path datenordner, Path sicherungsordner) {

        public Ort {
            sicherungsordner = sicherungsordner == null ? datenordner.resolve("sicherung") : sicherungsordner;
        }

        /** Nur mit Datenordner: Der Sicherungsordner ist der Standard. */
        public Ort(Path datenordner) {
            this(datenordner, null);
        }

        /** Die Datenbankdatei {@code studienplaner.mv.db}. */
        public Path dbDatei() {
            return datenordner.resolve(DB_NAME + ".mv.db");
        }

        /** Liegt der Sicherungsordner im Standard ({@code <Datenordner>/sicherung}), also zusammen mit den Daten? */
        public boolean sicherungStandard() {
            return sicherungsordner.equals(datenordner.resolve("sicherung"));
        }

        /** "jdbc:h2:file:C:/…/data/studienplaner;DB_CLOSE_ON_EXIT=FALSE": absolut, mit Schrägstrichen (Leerzeichen bleiben). */
        public String jdbcUrl() {
            return DatenPfad.jdbcUrl(datenordner);
        }
    }

    /** Für den Start: Schalter aus den Systemeigenschaften, Ort aus der Klasse {@code anker} (z. B. dem Launcher). */
    public static Ort bestimme(Class<?> anker) {
        return bestimme(codeOrt(anker), System.getProperty(SCHALTER), System.getProperty(SCHALTER_SICHERUNG));
    }

    /** Wo die Einstellungsdatei liegt (neben dem Programm), wenn das Programm aus der Klasse {@code anker} läuft. */
    public static Path einstellungsdatei(Class<?> anker) {
        return programmOrdner(codeOrt(anker)).resolve(EINSTELLUNGSDATEI);
    }

    /** Der Standard-Datenordner (ohne Schalter und ohne Datei) für das Programm aus der Klasse {@code anker}. */
    public static Path standardDatenordner(Class<?> anker) {
        return standardDatenordner(codeOrt(anker));
    }

    /**
     * @param codeOrt Ordner oder Jar, aus dem das Programm läuft
     * @param schalter Wert der Systemeigenschaft; leer oder null = nicht gesetzt
     */
    public static Ort bestimme(Path codeOrt, String schalter) {
        return bestimme(codeOrt, schalter, null);
    }

    /**
     * Reihenfolge: Schalter vor Einstellungsdatei vor {@code pom.xml}-Ordner vor "neben dem Programm" (siehe Klassenbeschreibung). Ist der
     * Schalter für den Datenordner gesetzt, wird die Datei nicht gelesen (Tests bleiben von der Einstellung des Nutzers unberührt).
     *
     * @param schalterSicherung Wert der Systemeigenschaft für den Sicherungsordner; leer oder null = nicht gesetzt
     */
    public static Ort bestimme(Path codeOrt, String schalter, String schalterSicherung) {
        Path programm = programmOrdner(codeOrt);
        boolean schalterGesetzt = schalter != null && !schalter.isBlank();
        DatenOrtDatei.Einstellung datei = schalterGesetzt ? DatenOrtDatei.Einstellung.LEER
                : DatenOrtDatei.lesen(programm.resolve(EINSTELLUNGSDATEI));
        Path daten = schalterGesetzt ? absolut(Path.of(schalter.strip()))
                : datei.datenordner().map(p -> aufgeloest(programm, p)).orElseGet(() -> standardDatenordner(codeOrt));
        Path sicherung = schalterSicherung != null && !schalterSicherung.isBlank() ? absolut(Path.of(schalterSicherung.strip()))
                : datei.sicherungsordner().map(p -> aufgeloest(programm, p)).orElse(null);
        return new Ort(daten, sicherung);
    }

    /** Der Ordner mit {@code pom.xml} (Entwicklung), sonst der Ordner, in dem die Klassen oder das Jar liegen (installiertes Programm). */
    public static Path programmOrdner(Path codeOrt) {
        Path ordner = Files.isDirectory(codeOrt) ? codeOrt : codeOrt.toAbsolutePath().getParent();
        Path start = ordner == null ? Path.of("").toAbsolutePath() : ordner.toAbsolutePath();
        for (Path p = start; p != null; p = p.getParent()) {
            if (Files.isRegularFile(p.resolve("pom.xml"))) {
                return absolut(p);
            }
        }
        return absolut(start);
    }

    private static Path standardDatenordner(Path codeOrt) {
        return absolut(programmOrdner(codeOrt).resolve("data"));
    }

    /** Ein relativer Pfad in der Einstellungsdatei gilt ab dem Programmordner. */
    private static Path aufgeloest(Path programm, Path p) {
        return absolut(p.isAbsolute() ? p : programm.resolve(p));
    }

    /**
     * Die URL für Spring. Ein Semikolon im Pfad geht nicht: H2 liest es als Trennzeichen der Einstellungen.
     *
     * @throws IllegalArgumentException bei einem Semikolon im Pfad
     */
    public static String jdbcUrl(Path datenordner) {
        String pfad = schraegstriche(absolut(datenordner).toString());
        if (pfad.contains(";")) {
            throw new IllegalArgumentException(Sprache.t("Der Datenordner darf kein Semikolon im Pfad haben.", "The data folder path must not contain a semicolon."));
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
                return ausQuelle(quelle.getLocation().toURI());
            }
        } catch (URISyntaxException | RuntimeException unlesbar) {
            // fällt unten auf das Arbeitsverzeichnis zurück
        }
        return Path.of("").toAbsolutePath();
    }

    /**
     * Runde 11 (Prüfung 26.11.): der Ort als Datei. Aus der gepackten App kommt „nested:/C:/…/app.jar/!BOOT-INF/classes/!/“ (Spring Boot)
     * oder „jar:file:/C:/…/app.jar!/…“; gemeint ist die JAR-Datei. Sonst eine normale Datei-Adresse.
     */
    static Path ausQuelle(java.net.URI ort) {
        String text = ort.toString();
        if (text.startsWith("jar:")) {
            text = text.substring(4);
        }
        if (text.startsWith("nested:")) {
            text = "file:" + text.substring("nested:".length());
        }
        int innen = text.indexOf('!');
        if (innen >= 0) {
            text = text.substring(0, innen);
        }
        if (text.endsWith("/") && text.toLowerCase(java.util.Locale.ROOT).contains(".jar/")) {
            text = text.substring(0, text.length() - 1);
        }
        return Path.of(java.net.URI.create(text));
    }
}
