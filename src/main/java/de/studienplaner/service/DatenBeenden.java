package de.studienplaner.service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Der Ablauf beim Beenden der App (reine Klasse, kein Spring, kein JavaFX; die Schritte kommen als Parameter, die Uhr auch).
 * Reihenfolge: (1) Stand notieren, (2) {@code CHECKPOINT SYNC}, (3) Spring und Datenbank schließen, (4) die geschlossene Datei als
 * {@code -sauber}-Sicherung kopieren. Jeder Schritt fängt seine Fehler selbst ab; das Beenden blockiert nie. Scheitert das Schließen,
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
        try {
            if (!winzig) { // eine winzige Datenbank beim Start: stand.txt bleibt, sonst wäre der Alarm weg
                // Der Stand beim Beenden wird immer notiert, der Höchststand nur, wenn nichts niedriger ist (ein Verlust überschreibt ihn nie).
                ort.ifPresent(o -> DatenStandDatei.beimBeenden(o.datenordner(), stand.get()));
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
            schliessen.run();
        } catch (RuntimeException nichtGeschlossen) {
            return false;
        }
        try {
            return ort.map(o -> DatenSicherung.sauberSichern(o.datenordner(), jetzt).status() == DatenSicherung.Status.ERSTELLT).orElse(false);
        } catch (RuntimeException ignorieren) {
            return false;
        }
    }
}
