package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.scene.control.TableView;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Ein Formular im Bearbeiten-Modus gehört zur Auswahl der Tabelle: Ändert sich die Auswahl (andere Zeile oder
 * aufgehoben), endet der Bearbeiten-Modus und das Formular kehrt in den Ausgangszustand zurück. Bei ungespeicherten
 * Änderungen kommt vorher die Frage "Änderungen speichern?" ("Speichern" oder "Abbrechen"; Abbrechen behält
 * Auswahl und Formular).
 * <p>
 * Die Entscheidung steht in {@link #folge} (reine Logik, ohne Oberfläche, getestet); {@link #verbinden} hängt sie an
 * eine Tabelle.
 */
final class FormularAuswahl {

    /** Was bei einem Wechsel der Auswahl passiert. */
    enum Folge {
        /** Das Formular bleibt, wie es ist. */
        NICHTS,
        /** Das Formular kehrt ohne Rückfrage in den Ausgangszustand zurück (nichts ungespeichert). */
        ZURUECKSETZEN,
        /** Es gibt ungespeicherte Änderungen: erst fragen, dann zurücksetzen oder alles lassen. */
        FRAGEN
    }

    private FormularAuswahl() {
    }

    /**
     * @param formularOffen ein Formular ist offen (Bearbeiten oder Neu)
     * @param bearbeitet    Schlüssel der Zeile im Bearbeiten-Modus; null = Neu-Modus (hängt an keiner Zeile)
     * @param neueAuswahl   Schlüssel der jetzt gewählten Zeile; null = Auswahl aufgehoben
     * @param aenderungen   das Formular enthält ungespeicherte Änderungen
     */
    static Folge folge(boolean formularOffen, Object bearbeitet, Object neueAuswahl, boolean aenderungen) {
        if (!formularOffen) {
            return Folge.NICHTS;
        }
        if (neueAuswahl == null && bearbeitet == null) {
            return Folge.NICHTS; // Neu-Modus: ein Leerklick lässt ihn offen
        }
        if (Objects.equals(bearbeitet, neueAuswahl)) {
            return Folge.NICHTS;
        }
        return aenderungen ? Folge.FRAGEN : Folge.ZURUECKSETZEN;
    }

    /** Antwort auf die Frage "Änderungen speichern?". */
    enum Antwort { SPEICHERN, ABBRECHEN }

    /**
     * Der EINE Dialog für ungespeicherte Änderungen: "Änderungen speichern?" mit "Speichern" (Standard) und
     * "Abbrechen". Einen Knopf "Verwerfen" gibt es nicht.
     */
    static Antwort fragen() {
        return Formularbausteine.speichernFragen("Änderungen speichern?",
                "Im Formular gibt es Änderungen, die noch nicht gespeichert sind. Jetzt speichern?")
                ? Antwort.SPEICHERN : Antwort.ABBRECHEN;
    }

    /**
     * Reine Entscheidung: Bei "Speichern" wird gespeichert wie bei "Aktualisieren"; nur wenn das gelingt, darf die
     * ursprünglich gewünschte Aktion weiterlaufen. Bei einem Fehler (die Meldung steht im Formular) und bei
     * "Abbrechen" bleibt alles, wie es ist.
     *
     * @param speichern speichert das Formular; true = gelungen
     * @return true = die gewünschte Aktion darf weiterlaufen
     */
    static boolean entscheiden(Antwort antwort, BooleanSupplier speichern) {
        return antwort == Antwort.SPEICHERN && speichern.getAsBoolean();
    }

    /** Frage stellen und entscheiden: true = weitermachen (gespeichert), false = im Formular bleiben. */
    static boolean speichernOderBleiben(BooleanSupplier speichern) {
        return entscheiden(fragen(), speichern);
    }

    /**
     * Hängt die Regel an eine Tabelle, deren Formular außerhalb der Tabelle steht.
     *
     * @param schluessel   Schlüssel einer Zeile (z. B. die Versuch-Id)
     * @param formularOffen ist ein Formular offen?
     * @param bearbeitet   Schlüssel der Zeile im Bearbeiten-Modus (null = Neu-Modus)
     * @param aenderungen  gibt es ungespeicherte Änderungen?
     * @param speichern    speichert das Formular wie "Aktualisieren"; true = gelungen
     * @param zuruecksetzen bringt das Formular in den Ausgangszustand (Neu-Modus bzw. rechtes Feld im Grundzustand)
     */
    static <T> void verbinden(TableView<T> tabelle, Function<T, Object> schluessel, BooleanSupplier formularOffen,
                              Supplier<Object> bearbeitet, BooleanSupplier aenderungen, BooleanSupplier speichern,
                              Runnable zuruecksetzen) {
        boolean[] ignorieren = {false};
        tabelle.getSelectionModel().selectedItemProperty().addListener((eigenschaft, alt, neu) -> {
            if (ignorieren[0]) {
                return;
            }
            Folge folge = folge(formularOffen.getAsBoolean(), bearbeitet.get(),
                    neu == null ? null : schluessel.apply(neu), aenderungen.getAsBoolean());
            switch (folge) {
                case NICHTS -> {
                }
                case ZURUECKSETZEN -> zuruecksetzen.run();
                case FRAGEN -> {
                    if (speichernOderBleiben(speichern)) {
                        zuruecksetzen.run();
                    } else {
                        // Abbrechen: Auswahl und Formular bleiben, wie sie waren.
                        Object zurueck = bearbeitet.get();
                        Platform.runLater(() -> {
                            ignorieren[0] = true;
                            try {
                                tabelle.getSelectionModel().clearSelection();
                                tabelle.getItems().stream().filter(z -> Objects.equals(schluessel.apply(z), zurueck))
                                        .findFirst().ifPresent(tabelle.getSelectionModel()::select);
                            } finally {
                                ignorieren[0] = false;
                            }
                        });
                    }
                }
            }
        });
    }
}
