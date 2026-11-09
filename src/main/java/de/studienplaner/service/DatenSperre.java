package de.studienplaner.service;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Schützt vor einem zweiten Start auf demselben Datenordner (reine Klasse, kein Spring, kein JavaFX; wirft nie): Beim Start wird {@value #SPERRDATEI}
 * im Datenordner gesperrt (Dateisperre des Betriebssystems, fällt beim Beenden oder Absturz von selbst weg), die eigene Prozessnummer steht
 * in {@value #NUMMERDATEI}. Scheitert die Sperre, läuft schon eine App: Der Start bricht mit einer klaren Meldung ab, bevor irgendetwas
 * gesichert oder geöffnet wird. Nur Zahlen, keine Inhalte. Zwei Fenster auf derselben Datei gelten als Gefahr für die Daten.
 */
public final class DatenSperre {

    public static final String SPERRDATEI = "studienplaner.lock";
    public static final String NUMMERDATEI = "studienplaner.pid";

    /** Die gehaltenen Sperren dieses Prozesses (offen bleiben sie, bis {@link #freigeben()} oder das Ende des Prozesses). */
    private static final List<FileChannel> GEHALTEN = new ArrayList<>();

    private DatenSperre() {
    }

    /**
     * @param erhalten     die Sperre gehört jetzt diesem Prozess
     * @param andereNummer bei {@code erhalten == false}: die Prozessnummer der laufenden App, wenn sie lesbar ist
     */
    public record Ergebnis(boolean erhalten, Optional<Long> andereNummer) {
    }

    /** Sperrt den Datenordner; bei einem unerwarteten Fehler (kein Schreibrecht und Ähnliches) gilt der Start trotzdem als erlaubt. */
    public static synchronized Ergebnis belegen(Path datenordner, long eigeneNummer) {
        Path sperrdatei = datenordner.resolve(SPERRDATEI);
        FileChannel kanal = null;
        try {
            Files.createDirectories(datenordner);
            kanal = FileChannel.open(sperrdatei, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            FileLock sperre;
            try {
                sperre = kanal.tryLock();
            } catch (OverlappingFileLockException gleicherProzess) {
                sperre = null; // dieselbe JVM hält sie schon
            }
            if (sperre == null) {
                kanal.close();
                return new Ergebnis(false, nummerLesen(datenordner));
            }
            Files.writeString(datenordner.resolve(NUMMERDATEI), Long.toString(eigeneNummer));
            GEHALTEN.add(kanal);
            return new Ergebnis(true, Optional.empty());
        } catch (IOException | RuntimeException keineSperre) {
            if (kanal != null) {
                try {
                    kanal.close();
                } catch (IOException ignorieren) {
                    // nichts zu retten
                }
            }
            return new Ergebnis(true, Optional.empty()); // lieber starten als wegen einer Nebendatei nicht starten
        }
    }

    /** Gibt alle Sperren dieses Prozesses frei (beim Beenden; Tests). */
    public static synchronized void freigeben() {
        for (FileChannel kanal : GEHALTEN) {
            try {
                kanal.close(); // schließt auch die Sperre
            } catch (IOException ignorieren) {
                // das Betriebssystem räumt beim Prozessende auf
            }
        }
        GEHALTEN.clear();
    }

    private static Optional<Long> nummerLesen(Path datenordner) {
        try {
            return Optional.of(Long.parseLong(Files.readString(datenordner.resolve(NUMMERDATEI)).trim()));
        } catch (IOException | RuntimeException keineNummer) {
            return Optional.empty();
        }
    }
}
