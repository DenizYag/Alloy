package de.studienplaner.service;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

/**
 * Die Einstellungsdatei {@value DatenPfad#EINSTELLUNGSDATEI} neben dem Programm (reine Klasse, kein Spring, kein JavaFX): Sie nennt den
 * Datenordner und den Sicherungsordner und merkt Wünsche vor, die erst beim nächsten Start gelten ({@link DatenUmzug}). Lesen und
 * Schreiben werfen nie; geschrieben wird erst in eine {@code .tmp}-Datei und dann umbenannt, andere Schlüssel bleiben stehen.
 * <ul>
 *   <li>{@value #DATENORDNER}, {@value #SICHERUNGSORDNER}: der gültige Ordner (absolut). Fehlt der Schlüssel, gilt der Standard.</li>
 *   <li>{@value #DATENORDNER_NEU}, {@value #SICHERUNGSORDNER_NEU}: der Wunsch für den nächsten Start (ein Ordner oder
 *       {@value #STANDARD} = zurück zum Standard).</li>
 *   <li>{@value #KOPIEREN}: {@code ja} = beim Wechsel des Datenordners die Datenbank kopieren (nie verschieben).</li>
 * </ul>
 */
public final class DatenOrtDatei {

    public static final String DATENORDNER = "datenordner";
    public static final String SICHERUNGSORDNER = "sicherungsordner";
    public static final String DATENORDNER_NEU = "datenordner.neu";
    public static final String SICHERUNGSORDNER_NEU = "sicherungsordner.neu";
    public static final String KOPIEREN = "datenordner.kopieren";
    /** Wert eines Wunschs: zurück zum Standard (der Schlüssel des gültigen Ordners wird entfernt). */
    public static final String STANDARD = "standard";

    private DatenOrtDatei() {
    }

    /** Ein Wunsch für den nächsten Start: ein Ordner, zurück zum Standard oder keiner. */
    public record Wunsch(Optional<Path> ordner, boolean standard) {

        public static final Wunsch KEIN = new Wunsch(Optional.empty(), false);

        public boolean vorhanden() {
            return standard || ordner.isPresent();
        }
    }

    /** Der Inhalt der Datei; alles leer, wenn es sie nicht gibt oder sie sich nicht lesen lässt. */
    public record Einstellung(Optional<Path> datenordner, Optional<Path> sicherungsordner, Wunsch datenordnerNeu,
                              Wunsch sicherungsordnerNeu, boolean kopieren) {

        public static final Einstellung LEER = new Einstellung(Optional.empty(), Optional.empty(), Wunsch.KEIN, Wunsch.KEIN, false);
    }

    /** Liest die Datei; wirft nie. */
    public static Einstellung lesen(Path datei) {
        Properties p = laden(datei);
        if (p.isEmpty()) {
            return Einstellung.LEER;
        }
        return new Einstellung(pfad(p.getProperty(DATENORDNER)), pfad(p.getProperty(SICHERUNGSORDNER)),
                wunsch(p.getProperty(DATENORDNER_NEU)), wunsch(p.getProperty(SICHERUNGSORDNER_NEU)),
                "ja".equalsIgnoreCase(text(p.getProperty(KOPIEREN))));
    }

    /**
     * Setzt einen Schlüssel (oder entfernt ihn bei {@code wert == null}); alle anderen Schlüssel bleiben. @return ob geschrieben wurde
     */
    public static boolean setzen(Path datei, String schluessel, String wert) {
        return setzen(datei, java.util.Collections.singletonMap(schluessel, wert));
    }

    /** Wie {@link #setzen(Path, String, String)} für mehrere Schlüssel in EINEM Schreibvorgang (null = entfernen). */
    public static boolean setzen(Path datei, java.util.Map<String, String> aenderungen) {
        try {
            Properties p = laden(datei);
            aenderungen.forEach((schluessel, wert) -> {
                if (wert == null) {
                    p.remove(schluessel);
                } else {
                    p.setProperty(schluessel, wert);
                }
            });
            Path ordner = datei.toAbsolutePath().getParent();
            if (ordner != null) {
                Files.createDirectories(ordner);
            }
            Path tmp = datei.resolveSibling(datei.getFileName() + ".tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                p.store(w, "Studienplaner: Datenordner und Sicherungsordner");
            }
            try {
                Files.move(tmp, datei, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException nichtAtomar) {
                Files.move(tmp, datei, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException | RuntimeException nichtGeschrieben) {
            return false;
        }
    }

    /**
     * Merkt einen neuen Datenordner für den nächsten Start vor ({@link DatenUmzug}); der laufende Betrieb ändert sich nicht.
     *
     * @param ziel     der neue Ordner; null = zurück zum Standard
     * @param kopieren die Datenbank beim Wechsel kopieren (nie verschieben)
     * @return ob die Datei geschrieben wurde
     */
    public static boolean datenordnerVormerken(Path datei, Path ziel, boolean kopieren) {
        Map<String, String> m = new java.util.LinkedHashMap<>();
        m.put(DATENORDNER_NEU, ziel == null ? STANDARD : ziel.toAbsolutePath().normalize().toString());
        m.put(KOPIEREN, kopieren ? "ja" : "nein");
        return setzen(datei, m);
    }

    /** Merkt einen neuen Sicherungsordner für den nächsten Start vor; null = zurück zum Standard. */
    public static boolean sicherungsordnerVormerken(Path datei, Path ziel) {
        return setzen(datei, SICHERUNGSORDNER_NEU, ziel == null ? STANDARD : ziel.toAbsolutePath().normalize().toString());
    }

    private static Properties laden(Path datei) {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(datei, StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (IOException | RuntimeException keineDatei) {
            return new Properties();
        }
        return p;
    }

    private static String text(String wert) {
        return wert == null ? "" : wert.strip();
    }

    private static Optional<Path> pfad(String wert) {
        String t = text(wert);
        if (t.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Path.of(t));
        } catch (RuntimeException ungueltig) {
            return Optional.empty();
        }
    }

    private static Wunsch wunsch(String wert) {
        if (STANDARD.equalsIgnoreCase(text(wert))) {
            return new Wunsch(Optional.empty(), true);
        }
        Optional<Path> p = pfad(wert);
        return p.isPresent() ? new Wunsch(p, false) : Wunsch.KEIN;
    }
}
