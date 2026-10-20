package de.studienplaner.ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Reine Regel für "Speichern" in jedem Formular: Es bleibt gesperrt, bis alle Pflichtfelder gefüllt sind, und der Tooltip nennt
 * die fehlenden ("Gib zuerst Name und CP ein." oder "Wähle zuerst einen Bereich."). Pflichtfelder sind im Formular nicht
 * markiert; optionale Felder tragen den Platzhalter "optional" (Formularbausteine.optional).
 */
final class Pflichtfelder {

    /** Ein Pflichtfeld: {@code text} heißt "Name" (Eingabe) oder "einen Bereich" (Auswahl, mit Artikel). */
    record Pflichtfeld(String text, boolean erledigt, boolean auswahl) {

        /** Ein Eingabefeld; erledigt, wenn etwas drinsteht (nicht nur Leerzeichen). */
        static Pflichtfeld eingabe(String name, String inhalt) {
            return new Pflichtfeld(name, inhalt != null && !inhalt.isBlank(), false);
        }

        /** Eine Auswahl; {@code was} mit Artikel, z. B. "einen Bereich". */
        static Pflichtfeld auswahl(String was, boolean gewaehlt) {
            return new Pflichtfeld(was, gewaehlt, true);
        }
    }

    private Pflichtfelder() {
    }

    /**
     * Der Grund für den gesperrten Speichern-Knopf; null, wenn alles gefüllt ist.
     * "Gib zuerst A, B und C ein." / "Wähle zuerst einen Bereich." / "Gib zuerst Name ein und wähle einen Bereich."
     */
    static String grund(Pflichtfeld... felder) {
        List<String> eingaben = new ArrayList<>();
        List<String> auswahlen = new ArrayList<>();
        for (Pflichtfeld feld : felder) {
            if (!feld.erledigt()) {
                (feld.auswahl() ? auswahlen : eingaben).add(feld.text());
            }
        }
        if (eingaben.isEmpty() && auswahlen.isEmpty()) {
            return null;
        }
        if (auswahlen.isEmpty()) {
            return "Gib zuerst " + aufzaehlung(eingaben) + " ein.";
        }
        if (eingaben.isEmpty()) {
            return "Wähle zuerst " + aufzaehlung(auswahlen) + ".";
        }
        return "Gib zuerst " + aufzaehlung(eingaben) + " ein und wähle " + aufzaehlung(auswahlen) + ".";
    }

    /** "A", "A und B", "A, B und C". */
    static String aufzaehlung(List<String> teile) {
        if (teile.size() == 1) {
            return teile.get(0);
        }
        return String.join(", ", teile.subList(0, teile.size() - 1)) + " und " + teile.get(teile.size() - 1);
    }
}
