package de.studienplaner.service;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Der Ablauf beim Beenden der App (reine Klasse, kein Spring, kein JavaFX; die Schritte kommen als Parameter, die Uhr auch).
 * Reihenfolge: (1) Stand notieren, (2) {@code CHECKPOINT SYNC}, (3) SQL-Export ({@link DatenExport}), (4) Spring und Datenbank schließen,
 * (5) die geschlossene Datei als {@code -sauber}-Sicherung kopieren. Jeder Schritt fängt seine Fehler selbst ab; das Beenden blockiert nie. Scheitert das Schließen,
 * gibt es keine -sauber-Kopie (die Datei wäre nicht sicher sauber).
 */
public final class DatenBeenden {

    private DatenBeenden() {
    }

    /**
     * @param ort        der benutzte Datenordner; leer, wenn schon der Start ihn nicht bestimmen konnte
     * @param winzig     die Datenbank war beim Start winzig: stand.txt bleibt dann unverändert
     * @param stand      der aktuelle Stand (wird erst nach dem Notieren-Entscheid abgefragt); darf werfen
     * @param checkpoint {@code CHECKPOINT SYNC} auf der offenen Datenbank; darf werfen
     * @param schliessen Spring samt Datenbank schließen; darf werfen
     * @return ob die -sauber-Kopie entstanden ist
     */
    public static boolean beenden(Optional<DatenPfad.Ort> ort, boolean winzig, Supplier<DatenStand> stand, Runnable checkpoint,
                                  Runnable schliessen, LocalDateTime jetzt) {
        return beenden(ort, winzig, stand, checkpoint, null, schliessen, jetzt);
    }

    /**
     * Wie oben, mit dem SQL-Export ({@link DatenExport}): nach dem Checkpoint, solange die Datenbank noch offen ist, schreibt {@code export}
     * das Skript in die übergebene Datei. Scheitert der Export, läuft das Beenden unverändert weiter.
     *
     * @param export schreibt das Skript (H2: {@code SCRIPT TO}) in die Datei; null = kein Export; darf werfen
     */
    public static boolean beenden(Optional<DatenPfad.Ort> ort, boolean winzig, Supplier<DatenStand> stand, Runnable checkpoint,
                                  java.util.function.Consumer<java.nio.file.Path> export, Runnable schliessen, LocalDateTime jetzt) {
        return beenden(ort, winzig, stand, checkpoint, export, schliessen, jetzt, null);
    }

    /**
     * Wie oben, mit der Prüfung der geschlossenen Datei: {@code zaehler} öffnet eine Kopie und zählt ({@link DatenZaehler#ausDatei});
     * die {@code -sauber}-Kopie entsteht nur, wenn die Zahlen mit dem Stand vor dem Schließen übereinstimmen ({@link DatenSicherung}).
     *
     * @param zaehler null = keine Prüfung (wie früher)
     * @return ob eine geprüfte {@code -sauber}-Kopie entstanden ist
     */
    public static boolean beenden(Optional<DatenPfad.Ort> ort, boolean winzig, Supplier<DatenStand> standQuelle, Runnable checkpoint,
                                  java.util.function.Consumer<java.nio.file.Path> export, Runnable schliessen, LocalDateTime jetzt,
                                  java.util.function.Function<java.nio.file.Path, Optional<DatenStand>> zaehler) {
        // Der Stand wird nur einmal gelesen: nach dem Schließen gibt es keine Datenbank mehr, die ihn liefern könnte.
        DatenStand[] gemerkt = new DatenStand[1];
        Supplier<DatenStand> stand = () -> {
            if (gemerkt[0] == null) {
                gemerkt[0] = standQuelle.get();
            }
            return gemerkt[0];
        };
        try {
            if (!winzig) { // eine winzige Datenbank beim Start: stand.txt bleibt, sonst wäre der Alarm weg
                // Der Stand beim Beenden wird immer notiert, der Höchststand nur, wenn nichts niedriger ist (ein Verlust überschreibt ihn nie).
                ort.ifPresent(o -> DatenStandDatei.beimBeenden(o, stand.get()));
            }
        } catch (RuntimeException ignorieren) {
            // Das Beenden darf nie an der Stand-Datei scheitern.
        }
        try {
            checkpoint.run();
        } catch (RuntimeException ignorieren) {
            // ohne Checkpoint schließt die Datenbank trotzdem
        }
        try {
            if (export != null) {
                ort.ifPresent(o -> exportieren(o, winzig, stand.get(), export, jetzt));
            }
        } catch (RuntimeException exportFehler) {
            // Das Beenden darf nie am Export scheitern; P6: nicht still, ins Log nur die Klasse (die Meldung kann Pfade oder Daten enthalten)
            org.slf4j.LoggerFactory.getLogger(DatenBeenden.class).warn("Export beim Beenden fehlgeschlagen: {}", exportFehler.getClass().getName());
        }
        try {
            schliessen.run();
        } catch (RuntimeException nichtGeschlossen) {
            return false;
        }
        try {
            return ort.map(o -> {
                if (zaehler == null || gemerkt[0] == null) { // ohne Prüfung oder ohne bekannten Stand: wie früher
                    return DatenSicherung.sauberSichern(o, jetzt).status() == DatenSicherung.Status.ERSTELLT;
                }
                return DatenSicherung.sauberSichern(o, jetzt, gemerkt[0], zaehler).status() == DatenSicherung.Status.ERSTELLT;
            }).orElse(false);
        } catch (RuntimeException ignorieren) {
            return false;
        }
    }

    /**
     * Der SQL-Export samt Begleitdatei {@code .stand} (eine Regel für das Beenden und den Zwischen-Export): ein Stand deutlich unter dem
     * Höchststand (oder eine winzige Datenbank) heißt {@code -verdaechtig} und verdrängt keinen guten Export.
     *
     * @return die neue Datei; leer, wenn nichts geschrieben wurde
     */
    public static Optional<Path> exportieren(DatenPfad.Ort ort, boolean winzig, DatenStand stand, Consumer<Path> schreiber, LocalDateTime jetzt) {
        boolean verdaechtig = winzig || DatenStandPruefung.pruefen(DatenStandDatei.lesen(ort), stand).isPresent();
        Optional<Path> datei = DatenExport.exportieren(ort, jetzt, verdaechtig, schreiber);
        datei.ifPresent(d -> DatenExport.standNotieren(d, stand)); // Begleitdatei: was der Export enthalten muss
        return datei;
    }

    /**
     * Der Zwischen-Export, während die App lange läuft: nur, wenn sich der Stand von dem des neuesten guten Exports unterscheidet. So verdrängen
     * Stunden im Tray keine älteren guten Exporte ({@link DatenExport#BEHALTEN}).
     *
     * @return die neue Datei; leer, wenn nichts zu tun war oder nichts geschrieben wurde
     */
    public static Optional<Path> zwischenExport(DatenPfad.Ort ort, boolean winzig, DatenStand stand, Consumer<Path> schreiber, LocalDateTime jetzt) {
        Optional<DatenStand> letzter = DatenExport.neuester(ort).flatMap(d -> DatenStandDatei.lesenAus(DatenExport.standDatei(d)));
        if (letzter.filter(stand::equals).isPresent()) {
            return Optional.empty();
        }
        return exportieren(ort, winzig, stand, schreiber, jetzt);
    }
}
