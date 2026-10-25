package de.studienplaner.service;

/**
 * Alle Texte des Lernplaners an einer Stelle (rein, getestet; Muster {@link PrognoseText}). Einfache Wörter, ganze Sätze, keine
 * Auslassungspunkte. Die Punkte heißen über die {@link Leistungseinheit}. Lauf C1: Lerneinheit, Abhaken, Heute-Ansicht.
 */
public final class LernplanText {

    private LernplanText() {
    }

    /** Hilfetext der Art "Lerneinheit" in der Auswahl der Arten. */
    public static final String HILFE_LERNEINHEIT = "Eine Zeit zum Lernen für ein Modul, an einem Tag mit Uhrzeit. Du hakst sie ab, "
            + "wenn du gelernt hast.";

    public static final String NAME_VORSATZ = "Lerneinheit";
    public static final String MODUL_FEHLT = "Wähle ein Modul für die Lerneinheit.";
    public static final String EIN_TAG = "Eine Lerneinheit hat genau einen Tag.";
    public static final String DATUM = "Datum";
    public static final String TITEL_TIPP = "Leer lassen: Die Lerneinheit heißt dann „Lerneinheit“ und das Kürzel (sonst der Name) des Moduls.";

    /** Überschriften der Heute-Ansicht: oben das Lernen, darunter alle übrigen Einträge. */
    public static final String GRUPPE_LERNEN = "Lerneinheiten / Übungsblätter";
    public static final String GRUPPE_TERMINE = "Termine";

    // ---- Analyse (C2a)
    public static final String DANGER_SATZ = "Das ist zu viel und unrealistisch.";
    public static final String DANGER_GRUND = "Für dieses Modul bleibt bis zur Prüfung nicht genug Zeit.";
    public static final String MEHR_ALS_NERD = "Das ist mehr als Nerd. Das ist nur ein Hinweis.";
    public static final String WARN_OHNE_TERMIN = "Für dieses Modul ist noch kein Prüfungstermin eingetragen.";
    public static final String WARN_OHNE_LP = "Für dieses Modul sind keine Punkte eingetragen. Ohne Punkte kann nichts geplant werden.";
    public static final String OHNE_KLAUSUR_HINWEIS = "Keine Klausur: Die Zeit wird gleichmäßig bis zur Abgabe verteilt.";

    /** "Es fehlen noch 3 h bis Rookie." (Minuten werden auf ganze Stunden aufgerundet); ohne Stufe: der eigene Wert des Moduls. */
    public static String fehltBis(long minuten, Lernstufe ziel) {
        return "Es fehlen noch " + (minuten + 59) / 60 + " h bis " + (ziel == null ? "zu deinem eigenen Wert" : ziel.getAnzeigename()) + ".";
    }

    // ---- Optionen (C2a), Meldungen der Plausibilität
    public static final String FENSTER_BEGINN_ZU_SPAET = "Der Beginn des Lernzeitfensters muss vor dem Ende liegen.";
    public static final String FENSTER_ENDE_ZU_FRUEH = "Das Ende des Lernzeitfensters muss nach dem Beginn liegen.";
    public static final String LIMIT_ZU_KLEIN = "Das Tageslimit muss mindestens 1 Stunde sein.";
    public static final String LIMIT_VIEL = "Mehr als 10 Stunden Lernen pro Tag ist sehr viel. Soll das Limit wirklich so hoch sein?";

    /** Der Standardname: „Lerneinheit <Kürzel>“, ohne Kürzel „Lerneinheit <Modulname>“ (höchstens so lang wie ein Titel erlaubt). */
    public static String standardName(String kuerzel, String modulName) {
        String zusatz = kuerzel != null && !kuerzel.isBlank() ? kuerzel.strip() : modulName == null ? "" : modulName.strip();
        String name = zusatz.isEmpty() ? NAME_VORSATZ : NAME_VORSATZ + " " + zusatz;
        int max = de.studienplaner.model.Kalendereintrag.MAX_TITEL_LAENGE;
        return name.length() <= max ? name : name.substring(0, max).strip();
    }
}
