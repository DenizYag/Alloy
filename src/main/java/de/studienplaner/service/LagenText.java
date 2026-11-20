package de.studienplaner.service;

import java.util.List;

/** Texte zum Verschieben der Versuche, wenn sich die Lage des 1. Fachsemesters ändert (Texte mit Zahlen sind Methoden). */
public final class LagenText {

    private LagenText() {
    }

    public static final String TITEL = "Beim Speichern ändert sich";
    public static final String EINLEITUNG = "Beim Speichern ändert sich:";
    public static final String WEITER = "Weiter";
    public static final String ABBRECHEN = "Abbrechen";

    // Spalten der Tabelle im Dialog.
    public static final String SPALTE_MODUL = "Modul";
    public static final String SPALTE_TERMIN = "Termin";
    public static final String SPALTE_AKTION = "Aktion";
    public static final String SPALTE_VORHER = "Vorher";
    public static final String SPALTE_NACHHER = "Nachher";
    public static final String SPALTE_DATUM = "Datum";
    public static final String AKTION_RUECKT = "Rückt";
    public static final String AKTION_ANERKANNT = "Anerkannt";
    public static final String AKTION_FEHLT = "Semester fehlt";
    public static final String DATUM_BLEIBT = "bleibt";
    public static final String DATUM_ENTFAELLT = "entfällt";
    /** Nachher-Spalte, wenn der Versuch kein Semester mehr hat (Anerkannt, Semester fehlt). */
    public static final String KEIN_SEMESTER = "–";

    /** Die Zeile über der Tabelle: "5 Versuche: 3 rücken, 1 Anerkannt, 1 Semester fehlt." (Gruppen ohne Versuch entfallen). */
    public static String zahlen(int rueckt, int anerkannt, int fehlt) {
        List<String> teile = new java.util.ArrayList<>();
        if (rueckt > 0) {
            teile.add(rueckt + (rueckt == 1 ? " rückt" : " rücken"));
        }
        if (anerkannt > 0) {
            teile.add(anerkannt + " Anerkannt");
        }
        if (fehlt > 0) {
            teile.add(fehlt + " Semester fehlt");
        }
        int gesamt = rueckt + anerkannt + fehlt;
        return (gesamt == 1 ? "1 Versuch: " : gesamt + " Versuche: ") + String.join(", ", teile) + ".";
    }

    /** Die Termin-Spalte: "1." bzw. "1. → 2.", wenn der Termin im Zielsemester wechselt. */
    public static String termin(int alt, int neu) {
        return alt == neu ? alt + "." : alt + ". → " + neu + ".";
    }

    /** Der Vermerk am Versuch (wie beim Ändern im Versuchsformular). */
    public static String vermerk(int von, int nach) {
        return "Semester von " + von + " auf " + nach + " geändert.";
    }

    /** Der Vermerk, wenn nur der Termin im selben Semester wechselt (wie beim Ändern im Versuchsformular). */
    public static String vermerkTermin(int von, int nach) {
        return "Termin von " + von + ". auf " + nach + ". Termin geändert.";
    }

    /** Der Vermerk, wenn das Semester wegfällt (Anerkannt oder fehlt; wie beim Ändern im Versuchsformular). */
    public static String vermerkOhneSemester(int von) {
        return "Semester von " + von + " auf unbekannt geändert.";
    }

    /** Statusmeldung nach dem Speichern: Bei diesen Modulen ist das Datum des geplanten Versuchs weggefallen. */
    public static String terminNeuEintragen(List<String> module) {
        return "Termin neu eintragen: " + String.join(", ", module) + ". Das Datum fiel weg, weil der Versuch in ein anderes Semester rückte.";
    }

    /** Die EINE Zeile unter dem Formular, wenn die Lage nicht zu ändern ist (kein Modulname, keine Semesternamen). */
    public static String fehlerZeile(int module) {
        return (module == 1 ? "1 Modul passt" : module + " Module passen") + " nicht zur neuen Lage.";
    }

    /**
     * Die orange Warnung beim Laden eines Profils: Versuche passen nicht zur Lage des 1. Fachsemesters (es wird nichts geändert). Nennt das
     * Profil, alle Module und wo man es ändert (Runde 8: vorher ohne Profil und nur zwei Module; die Meldung ist jetzt ganz lesbar).
     */
    public static String moduleOhneLage(String profil, List<String> module) {
        return "Profil „" + profil + "“: Im falschen Semester geplant: " + String.join(", ", module)
                + ". Ändern unter Studium › Module (Versuch ✎).";
    }

    /** Ein Modul in der Warnung oben: „Mathe (nur WiSe)“. */
    public static String modulMitLage(String name, de.studienplaner.model.Semesterlage lage) {
        return "„" + name + "“ (nur " + lage.getKuerzel() + ")";
    }

    /** Fehler (nur Tooltip), wenn das Verschieben eines geplanten Versuchs ein Semester über die Obergrenze brächte. */
    public static String zuSpaet(String modul, int semester, int hoechstens) {
        return "'" + modul + "': Der geplante Versuch in Semester " + semester + " müsste über Semester " + hoechstens
                + " hinaus rücken. Verschiebe ihn zuerst selbst in ein früheres Semester.";
    }

    /** Fehler (nur Tooltip), wenn ein Versuch mit Ergebnis im Weg liegt, der nicht rücken darf. */
    public static String imWeg(String modul, int semester) {
        return "'" + modul + "': Der geplante Versuch in Semester " + semester
                + " kann nicht rücken, weil im Zielsemester ein Versuch mit Ergebnis liegt. Verschiebe zuerst einen der beiden.";
    }

    /** Alle Fehler in einem Text (Tooltip): die ersten zwei, dazu "Und 3 weitere." */
    public static String fehler(List<String> fehler) {
        String text = String.join(" ", fehler.subList(0, Math.min(2, fehler.size())));
        return fehler.size() > 2 ? text + " Und " + (fehler.size() - 2) + " weitere." : text;
    }
}
