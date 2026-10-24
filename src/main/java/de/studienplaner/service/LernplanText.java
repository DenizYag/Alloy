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

    /** Der Standardname: „Lerneinheit <Kürzel>“, ohne Kürzel „Lerneinheit <Modulname>“ (höchstens so lang wie ein Titel erlaubt). */
    public static String standardName(String kuerzel, String modulName) {
        String zusatz = kuerzel != null && !kuerzel.isBlank() ? kuerzel.strip() : modulName == null ? "" : modulName.strip();
        String name = zusatz.isEmpty() ? NAME_VORSATZ : NAME_VORSATZ + " " + zusatz;
        int max = de.studienplaner.model.Kalendereintrag.MAX_TITEL_LAENGE;
        return name.length() <= max ? name : name.substring(0, max).strip();
    }
}
