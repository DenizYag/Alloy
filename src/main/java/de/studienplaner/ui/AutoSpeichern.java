package de.studienplaner.ui;

import de.studienplaner.service.EntwurfText;
import de.studienplaner.service.ZwischenspeicherRegel;
import de.studienplaner.service.ZwischenspeicherRegel.Entscheidung;

import java.util.function.BooleanSupplier;

/**
 * Die Option "Automatisch zwischenspeichern" in der Oberfläche: der Schalter (Hook), die Entscheidung nach
 * {@link ZwischenspeicherRegel} und die zwei Meldungen. Alle Stellen, die beim Verlassen fragen, gehen über
 * {@link FormularAuswahl#pruefen}; nur dort wird entschieden und gemeldet. StudienplanerFx setzt den Schalter beim Start aus der
 * Option; ohne ihn (Tests) ist die Vorgabe "aus", also bleibt es bei den Rückfragen.
 */
final class AutoSpeichern {

    /** Ist "Automatisch zwischenspeichern" an? Vorgabe: aus. */
    static BooleanSupplier an = () -> false;

    /** Das Formular hat selbst gezeigt, warum es nicht speichert (zum Beispiel roter Rand): dann keine rote Meldung dazu. */
    private static boolean stumm;

    private AutoSpeichern() {
    }

    /** Der nächste Fehlschlag meldet nichts (der Grund steht schon am Feld). Gilt genau einmal. */
    static void fehlerStumm() {
        stumm = true;
    }

    static Entscheidung entscheide(boolean aenderungen, boolean immerFragen) {
        stumm = false;
        // Die Option wird nur gelesen (Datenbankzugriff), wenn es etwas zu speichern gibt: Ohne Änderung ist die Entscheidung immer KEINE.
        return ZwischenspeicherRegel.entscheide(aenderungen, aenderungen && an.getAsBoolean(), immerFragen);
    }

    /**
     * Die grüne Meldung nach dem stillen Speichern. Hat der Speichervorgang schon selbst eine Erfolgsmeldung gezeigt (zum Beispiel
     * "Profil gespeichert"), ersetzt sie diese, damit nur EINE Erfolgsmeldung steht; ein Hinweis oder Fehler bleibt stehen.
     *
     * @param vorher {@link Statusband#gezaehlt()} vor dem Speichern
     */
    static void melden(long vorher) {
        if (Statusband.gezaehlt() == vorher || Statusband.letzterTyp() == MeldungBox.Typ.ERFOLG) {
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, EntwurfText.AUTO_GESPEICHERT);
        }
    }

    /** Die rote Meldung, wenn das stille Speichern nicht ging und der Nutzer bleibt (eine eigene Fehlermeldung des Formulars bleibt stehen). */
    static void fehlschlag(long vorher) {
        boolean still = stumm;
        stumm = false;
        if (!still && Statusband.gezaehlt() == vorher) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, EntwurfText.AUTO_FEHLER);
        }
    }
}
