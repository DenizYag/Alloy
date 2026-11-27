package de.studienplaner.ui;

import de.studienplaner.service.ZwischenspeicherRegel;
import de.studienplaner.service.ZwischenspeicherRegel.Entscheidung;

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
        FRAGEN,
        /** Runde 13c (Master-Detail): die neu gewählte Zeile ohne Rückfrage ins Formular laden. */
        LADEN,
        /** Runde 13c (Master-Detail): erst "Änderungen speichern?", dann die neue Zeile laden; bei Abbrechen bleibt die alte Auswahl. */
        FRAGEN_UND_LADEN
    }

    /**
     * Runde 13c (Master-Detail): wie {@link #folge}, aber steht eine Zeile im Bearbeiten-Formular, lädt ein einfacher Klick auf eine
     * andere Zeile diese ins Formular (statt es zu schließen). Neu-Modus und aufgehobene Auswahl verhalten sich wie bei {@link #folge}.
     */
    static Folge folgeMitLaden(boolean formularOffen, Object bearbeitet, Object neueAuswahl, boolean aenderungen) {
        Folge ohneLaden = folge(formularOffen, bearbeitet, neueAuswahl, aenderungen);
        if (ohneLaden == Folge.NICHTS || bearbeitet == null || neueAuswahl == null) {
            return ohneLaden;
        }
        return aenderungen ? Folge.FRAGEN_UND_LADEN : Folge.LADEN;
    }

    /**
     * Runde 13c: führt LADEN und FRAGEN_UND_LADEN aus. {@code oeffnen} ist dasselbe wie ✎ (es fragt selbst bei Änderungen); steht danach
     * noch der alte Eintrag im Formular (Abbrechen in der Rückfrage), bekommt die Tabelle die alte Auswahl zurück.
     */
    /**
     * Runde 13c (Master-Detail) für Formulare über einer Tabelle ohne Auswahlbindung (Lifestyle): true, wenn ein einfacher Klick auf
     * {@code neu} den Eintrag laden soll; bei Änderungen erst {@code verlassenOk} (die Rückfrage der Seite, false = bleiben).
     */
    static boolean einzelklickLaden(Object bearbeitet, Object neu, boolean aenderungen, BooleanSupplier verlassenOk) {
        Folge f = folgeMitLaden(true, bearbeitet, neu, aenderungen);
        return (f == Folge.LADEN || f == Folge.FRAGEN_UND_LADEN) && verlassenOk.getAsBoolean();
    }

    static <K> void ladenOderZurueck(Supplier<K> bearbeitet, Runnable oeffnen, java.util.function.Consumer<K> auswahlSetzen) {
        K vorher = bearbeitet.get();
        oeffnen.run();
        if (vorher != null && Objects.equals(bearbeitet.get(), vorher)) {
            javafx.application.Platform.runLater(() -> auswahlSetzen.accept(vorher));
        }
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
        return pruefen(aenderungen ? Entscheidung.FRAGEN : Entscheidung.KEINE, frage, speichern, verwerfen, waechter, () -> { }, () -> { });
    }

    /**
     * Wie oben, aber mit der Entscheidung der Regel {@link ZwischenspeicherRegel}: KEINE = nichts zu tun, FRAGEN = die Rückfrage,
     * AUTO = still speichern ohne Dialog. AUTO: Gelingt {@code speichern}, läuft {@code beiAuto} (die grüne Meldung) und das Ergebnis ist
     * GESPEICHERT; sonst läuft {@code beiAutoFehler} und der Nutzer BLEIBT (nichts geht verloren). Ein Dialog, den {@code speichern}
     * selbst zeigt (zum Beispiel der Lagen-Dialog im Profil), bleibt erhalten; "Abbrechen" darin heißt: man bleibt.
     */
    static Ergebnis pruefen(Entscheidung entscheidung, Supplier<Antwort> frage, BooleanSupplier speichern, Runnable verwerfen,
                            Aenderungswaechter waechter, Runnable beiAuto, Runnable beiAutoFehler) {
        return pruefen(entscheidung, frage, speichern, verwerfen, waechter, beiAuto, beiAutoFehler, () -> false, () -> false, () -> false);
    }

    /**
     * Wie oben, mit der Regel für ein ungültiges Formular (Seitenwechsel bei fehlenden Pflichtfeldern): Es gibt nie Blasen und nie einen
     * Wechsel ohne Ausweg. Ist das Formular geändert und ungültig, fragt {@code verwerfenFrage} ("Änderungen verwerfen?"): true = verwerfen
     * (das Formular wird zurückgesetzt, die Aktion geht weiter), false = "Zurück", man bleibt.
     *
     * @param vorabUngueltig schon vor dem Speichern bekannt: dem Formular fehlen Angaben (dann entfällt die Frage "speichern?")
     * @param abgewiesen     das Speichern eben hat ein ungültiges Formular abgewiesen (still, ohne Blase)
     */
    static Ergebnis pruefen(Entscheidung entscheidung, Supplier<Antwort> frage, BooleanSupplier speichern, Runnable verwerfen,
                            Aenderungswaechter waechter, Runnable beiAuto, Runnable beiAutoFehler, BooleanSupplier vorabUngueltig,
                            BooleanSupplier abgewiesen, BooleanSupplier verwerfenFrage) {
        if (entscheidung == Entscheidung.KEINE) {
            return Ergebnis.KEINE_AENDERUNG;
        }
        if (waechter.dialogOffen()) {
            return Ergebnis.BLEIBEN;
        }
        if (waechter.freigegeben()) {
            return Ergebnis.KEINE_AENDERUNG;
        }
        if (entscheidung == Entscheidung.FRAGEN && vorabUngueltig.getAsBoolean()) {
            return verwerfenFragen(verwerfenFrage, verwerfen, waechter);
        }
        if (entscheidung == Entscheidung.AUTO) {
            boolean gelungen;
            waechter.dialogBeginnt(); // auch hier nie zwei Dialoge zugleich (der Lagen-Dialog läuft in einer eigenen Ereignisschleife)
            try {
                gelungen = speichern.getAsBoolean();
            } finally {
                waechter.dialogEndet();
            }
            if (!gelungen) {
                if (abgewiesen.getAsBoolean()) {
                    return verwerfenFragen(verwerfenFrage, verwerfen, waechter); // ungültig: kein Fehler, aber auch kein Gefängnis
                }
                beiAutoFehler.run();
                return Ergebnis.BLEIBEN;
            }
            waechter.freigeben();
            beiAuto.run();
            return Ergebnis.GESPEICHERT;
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
                    return abgewiesen.getAsBoolean() ? verwerfenFragen(verwerfenFrage, verwerfen, waechter) : Ergebnis.BLEIBEN;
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

    /** Die Frage "Änderungen verwerfen?" (Verwerfen oder Zurück) für ein Formular, das sich nicht speichern lässt. */
    private static Ergebnis verwerfenFragen(BooleanSupplier verwerfenFrage, Runnable verwerfen, Aenderungswaechter waechter) {
        waechter.dialogBeginnt();
        boolean verwerfenGewollt;
        try {
            verwerfenGewollt = verwerfenFrage.getAsBoolean();
        } finally {
            waechter.dialogEndet();
        }
        if (!verwerfenGewollt) {
            return Ergebnis.BLEIBEN;
        }
        verwerfen.run();
        waechter.freigeben();
        return Ergebnis.VERWORFEN;
    }

    /** Die Frage "Änderungen verwerfen?"; Tests setzen sie (sonst zeigt sie den echten Dialog). true = verwerfen, false = Zurück. */
    static BooleanSupplier verwerfenFrage = AenderungenDialog::verwerfenFragen;

    /** Für Tests: Eine frühere Antwort gilt nicht mehr für die nächste Prüfung. */
    static void waechterZuruecksetzen() {
        WAECHTER.zuruecksetzen();
    }

    /** Mit einer eigenen Frage (zum Beispiel "Zwischenspeichern?"), dem Wächter der App und der Option "Automatisch zwischenspeichern". */
    static Ergebnis pruefen(boolean aenderungen, Supplier<Antwort> frage, BooleanSupplier speichern, Runnable verwerfen) {
        return pruefen(aenderungen, false, frage, speichern, verwerfen, () -> true);
    }

    /**
     * Die Prüfung der App: entscheidet über {@link AutoSpeichern} (Option an: still speichern und grün melden, sonst fragen).
     *
     * @param immerFragen fragt unabhängig von der Option (neuer Lernplan, Import)
     * @param warGespeichert nach gelungenem stillem Speichern: wurde wirklich gespeichert? (nur dann kommt die Meldung)
     */
    static Ergebnis pruefen(boolean aenderungen, boolean immerFragen, Supplier<Antwort> frage, BooleanSupplier speichern,
                            Runnable verwerfen, BooleanSupplier warGespeichert) {
        Entscheidung entscheidung = AutoSpeichern.entscheide(aenderungen, immerFragen);
        long[] vorher = new long[1];
        boolean[] abgewiesen = new boolean[1];
        return pruefen(entscheidung, frage, () -> {
            if (entscheidung == Entscheidung.AUTO) {
                vorher[0] = Statusband.gezaehlt();
            }
            // Beim Verlassen läuft das Speichern still: keine Blasen, keine roten Meldungen; ein ungültiges Formular wird nur gemerkt
            FehlerKonzept.Versuch versuch = FehlerKonzept.still(speichern);
            abgewiesen[0] = versuch.abgewiesen();
            return versuch.gelungen();
        }, verwerfen, WAECHTER, () -> {
            if (warGespeichert.getAsBoolean()) {
                AutoSpeichern.melden(vorher[0]);
            }
        }, () -> AutoSpeichern.fehlschlag(vorher[0]), () -> !immerFragen && FehlerKonzept.sichtbarUngueltig(), () -> abgewiesen[0],
                () -> verwerfenFrage.getAsBoolean());
    }

    /** Die Frage "Änderungen speichern?"; Tests setzen sie (sonst zeigt sie den echten Dialog). */
    static Supplier<Antwort> standardFrage = AenderungenDialog::fragen;

    /** Mit dem Dialog "Änderungen speichern?" und dem Wächter der App. */
    static Ergebnis pruefen(boolean aenderungen, BooleanSupplier speichern, Runnable verwerfen) {
        return pruefen(aenderungen, standardFrage, speichern, verwerfen);
    }

    /** Wie oben für ein Formular mit {@code hatAenderungen()}. */
    static Ergebnis pruefen(BooleanSupplier hatAenderungen, BooleanSupplier speichern, Runnable verwerfen) {
        return pruefen(hatAenderungen.getAsBoolean(), speichern, verwerfen);
    }

    /**
     * Wie {@link #pruefen(boolean, BooleanSupplier, Runnable)}, fragt aber IMMER (nie still speichern), auch wenn die Option an ist: für
     * Stellen, an denen "Speichern" etwas anderes bedeutet als Zwischenspeichern (der Import startet).
     */
    static Ergebnis pruefenImmerFragen(boolean aenderungen, BooleanSupplier speichern, Runnable verwerfen) {
        return pruefen(aenderungen, true, standardFrage, speichern, verwerfen, () -> true);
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
