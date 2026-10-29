package de.studienplaner.ui;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Ein Formular im Bearbeiten-Modus gehört zur Auswahl der Tabelle: Ändert sich die Auswahl (andere Zeile oder
 * aufgehoben), endet der Bearbeiten-Modus und das Formular kehrt in den Ausgangszustand zurück. Bei ungespeicherten
 * Änderungen kommt vorher die Frage "Änderungen speichern?" mit "Speichern", "Verwerfen" und "Abbrechen" (Abbrechen
 * behält Auswahl und Formular).
 * <p>
 * Die Entscheidung steht in {@link #folge} und {@link #pruefen} (reine Logik, ohne Oberfläche, getestet); den Dialog zeigt
 * {@link AenderungenDialog}.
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

    /** Antwort auf die Frage "Änderungen speichern?" (Esc und Schließen zählen als ABBRECHEN). */
    enum Antwort { SPEICHERN, VERWERFEN, ABBRECHEN }

    /** Was aus der Prüfung folgt. */
    enum Ergebnis {
        /** Es gab nichts Ungespeichertes (oder der Nutzer hat für diese Aktion eben schon geantwortet): ohne Dialog weiter. */
        KEINE_AENDERUNG,
        /** Gespeichert: weiter. Die Seite hat dabei meist neu geladen. */
        GESPEICHERT,
        /** Verworfen: weiter; das Formular ist zurückgesetzt, die Seite wurde NICHT neu geladen. */
        VERWORFEN,
        /** Abbrechen oder Speichern mit Fehler (die Meldung steht im Formular): Die Aktion wird nicht ausgeführt. */
        BLEIBEN;

        /** Darf die ausgelöste Aktion weiterlaufen? */
        boolean weiter() {
            return this != BLEIBEN;
        }
    }

    // Der eine Wächter der App: nie zwei Dialoge zugleich, keine zweite Frage für dieselbe Aktion.
    private static final Aenderungswaechter WAECHTER = new Aenderungswaechter(System::currentTimeMillis);

    /**
     * Reine Entscheidung der Rückfrage (ohne Oberfläche, getestet).
     * <ul>
     *   <li>Keine Änderungen: kein Dialog.</li>
     *   <li>Ein Dialog ist schon offen: BLEIBEN (kein zweiter).</li>
     *   <li>Die Aktion wurde eben schon beantwortet: kein zweiter Dialog.</li>
     *   <li>Speichern: gelingt es, geht die Aktion weiter; schlägt es fehl, bleibt man im Formular (BLEIBEN).</li>
     *   <li>Verwerfen: {@code verwerfen} setzt das Formular zurück, die Aktion geht weiter.</li>
     *   <li>Abbrechen: BLEIBEN.</li>
     * </ul>
     *
     * @param speichern speichert wie "Aktualisieren"; true = gelungen
     * @param verwerfen setzt das Formular in den Ausgangszustand (damit keine zweite Prüfung mehr fragt)
     */
    static Ergebnis pruefen(boolean aenderungen, Supplier<Antwort> frage, BooleanSupplier speichern, Runnable verwerfen,
                            Aenderungswaechter waechter) {
        if (!aenderungen) {
            return Ergebnis.KEINE_AENDERUNG;
        }
        if (waechter.dialogOffen()) {
            return Ergebnis.BLEIBEN;
        }
        if (waechter.freigegeben()) {
            return Ergebnis.KEINE_AENDERUNG;
        }
        waechter.dialogBeginnt();
        Antwort antwort;
        try {
            antwort = frage.get();
        } finally {
            waechter.dialogEndet();
        }
        switch (antwort) {
            case SPEICHERN -> {
                if (!speichern.getAsBoolean()) {
                    return Ergebnis.BLEIBEN;
                }
                waechter.freigeben();
                return Ergebnis.GESPEICHERT;
            }
            case VERWERFEN -> {
                verwerfen.run();
                waechter.freigeben();
                return Ergebnis.VERWORFEN;
            }
            default -> {
                return Ergebnis.BLEIBEN;
            }
        }
    }

    /** Für Tests: Eine frühere Antwort gilt nicht mehr für die nächste Prüfung. */
    static void waechterZuruecksetzen() {
        WAECHTER.zuruecksetzen();
    }

    /** Mit einer eigenen Frage (zum Beispiel "Zwischenspeichern?") und dem Wächter der App. */
    static Ergebnis pruefen(boolean aenderungen, Supplier<Antwort> frage, BooleanSupplier speichern, Runnable verwerfen) {
        return pruefen(aenderungen, frage, speichern, verwerfen, WAECHTER);
    }

    /** Mit dem echten Dialog und dem Wächter der App. */
    static Ergebnis pruefen(boolean aenderungen, BooleanSupplier speichern, Runnable verwerfen) {
        return pruefen(aenderungen, AenderungenDialog::fragen, speichern, verwerfen, WAECHTER);
    }

    /** Wie oben für ein Formular mit {@code hatAenderungen()}. */
    static Ergebnis pruefen(BooleanSupplier hatAenderungen, BooleanSupplier speichern, Runnable verwerfen) {
        return pruefen(hatAenderungen.getAsBoolean(), speichern, verwerfen);
    }

    /**
     * Frage stellen (es gibt Änderungen, der Aufrufer hat das geprüft): true = die Aktion darf weiterlaufen (gespeichert oder
     * verworfen), false = im Formular bleiben. Wer wissen muss, ob gespeichert oder verworfen wurde, nimmt {@link #frage}.
     */
    static boolean speichernOderBleiben(BooleanSupplier speichern) {
        return frage(speichern).weiter();
    }

    /** Wie {@link #speichernOderBleiben}, aber mit der Unterscheidung GESPEICHERT oder VERWORFEN. */
    static Ergebnis frage(BooleanSupplier speichern) {
        return pruefen(true, speichern, () -> { });
    }
}
