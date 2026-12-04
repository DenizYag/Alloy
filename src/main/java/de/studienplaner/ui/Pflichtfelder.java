package de.studienplaner.ui;

import de.studienplaner.service.FehlerText;
import de.studienplaner.service.Sprache;
import javafx.scene.Node;

import java.util.ArrayList;
import java.util.List;

/**
 * Reine Regel für "Speichern" in jedem Formular: Es bleibt gesperrt, bis alle Pflichtfelder gefüllt sind, und der Tooltip nennt
 * die fehlenden ("Gib zuerst Name und CP ein." oder "Wähle zuerst einen Bereich."). Pflichtfelder sind im Formular nicht
 * markiert; optionale Felder tragen den Platzhalter "optional" (Formularbausteine.optional).
 */
final class Pflichtfelder {

    /** Ein Pflichtfeld: {@code text} heißt "Name" (Eingabe) oder "einen Bereich" (Auswahl, mit Artikel). */
    record Pflichtfeld(String text, boolean erledigt, boolean auswahl, Node feld) {

        /** Ohne Feld (nur für den Grund-Text). */
        Pflichtfeld(String text, boolean erledigt, boolean auswahl) {
            this(text, erledigt, auswahl, null);
        }

        /** Ein Eingabefeld; erledigt, wenn etwas drinsteht (nicht nur Leerzeichen). */
        static Pflichtfeld eingabe(String name, String inhalt) {
            return eingabe(name, inhalt, null);
        }

        /** Wie {@link #eingabe(String, String)}, mit dem Feld, das den roten Rand und die Blase bekommt. */
        static Pflichtfeld eingabe(String name, String inhalt, Node feld) {
            return new Pflichtfeld(name, inhalt != null && !inhalt.isBlank(), false, feld);
        }

        /** Eine Auswahl; {@code was} mit Artikel, z. B. "einen Bereich". */
        static Pflichtfeld auswahl(String was, boolean gewaehlt) {
            return auswahl(was, gewaehlt, null);
        }

        /** Wie {@link #auswahl(String, boolean)}, mit dem Feld, das den roten Rand und die Blase bekommt. */
        static Pflichtfeld auswahl(String was, boolean gewaehlt, Node feld) {
            return new Pflichtfeld(was, gewaehlt, true, feld);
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
            return Sprache.englisch() ? "Enter " + aufzaehlung(eingaben) + " first." : "Gib zuerst " + aufzaehlung(eingaben) + " ein.";
        }
        if (eingaben.isEmpty()) {
            return Sprache.englisch() ? "Choose " + aufzaehlung(auswahlen) + " first." : "Wähle zuerst " + aufzaehlung(auswahlen) + ".";
        }
        return Sprache.englisch() ? "Enter " + aufzaehlung(eingaben) + " first and choose " + aufzaehlung(auswahlen) + "."
                : "Gib zuerst " + aufzaehlung(eingaben) + " ein und wähle " + aufzaehlung(auswahlen) + ".";
    }

    /** Fehlerkonzept: eine Blase je fehlendem Pflichtfeld, in der Reihenfolge des Formulars (Felder ohne Knoten stehen am Knopf). */
    static List<Sprechblase.Ziel> ziele(Pflichtfeld... felder) {
        List<Sprechblase.Ziel> ziele = new ArrayList<>();
        for (Pflichtfeld feld : felder) {
            if (!feld.erledigt()) {
                ziele.add(new Sprechblase.Ziel(feld.feld(), feld.auswahl() ? FehlerText.waehlen(feld.text()) : FehlerText.eingeben(feld.text())));
            }
        }
        return ziele;
    }

    /** "A", "A und B", "A, B und C". */
    static String aufzaehlung(List<String> teile) {
        if (teile.size() == 1) {
            return teile.get(0);
        }
        return String.join(", ", teile.subList(0, teile.size() - 1)) + Sprache.t(" und ", " and ") + teile.get(teile.size() - 1);
    }
}
