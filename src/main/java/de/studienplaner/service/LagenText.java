package de.studienplaner.service;

import java.util.List;

/** Texte zum Verschieben der Versuche, wenn sich die Lage des 1. Fachsemesters ändert (Texte mit Zahlen sind Methoden). */
public final class LagenText {

    private LagenText() {
    }

    public static final String TITEL = Sprache.t("Beim Speichern ändert sich", "Saving will change");
    public static final String EINLEITUNG = Sprache.t("Beim Speichern ändert sich:", "Saving will change:");
    public static final String WEITER = Sprache.t("Weiter", "Next");
    public static final String ABBRECHEN = Sprache.t("Abbrechen", "Cancel");

    // Spalten der Tabelle im Dialog.
    public static final String SPALTE_MODUL = Sprache.t("Modul", "Module");
    public static final String SPALTE_TERMIN = Sprache.t("Termin", "Date slot");
    public static final String SPALTE_AKTION = Sprache.t("Aktion", "Action");
    public static final String SPALTE_VORHER = Sprache.t("Vorher", "Before");
    public static final String SPALTE_NACHHER = Sprache.t("Nachher", "After");
    public static final String SPALTE_DATUM = Sprache.t("Datum", "Date");
    public static final String AKTION_RUECKT = Sprache.t("Rückt", "Moves");
    public static final String AKTION_ANERKANNT = Sprache.t("Anerkannt", "Credited");
    public static final String AKTION_FEHLT = Sprache.t("Semester fehlt", "Semester missing");
    public static final String DATUM_BLEIBT = Sprache.t("bleibt", "stays");
    public static final String DATUM_ENTFAELLT = Sprache.t("entfällt", "removed");
    /** Nachher-Spalte, wenn der Versuch kein Semester mehr hat (Anerkannt, Semester fehlt). */
    public static final String KEIN_SEMESTER = "–";

    /** Die Zeile über der Tabelle: "5 Versuche: 3 rücken, 1 Anerkannt, 1 Semester fehlt." (Gruppen ohne Versuch entfallen). */
    public static String zahlen(int rueckt, int anerkannt, int fehlt) {
        boolean en = Sprache.englisch();
        List<String> teile = new java.util.ArrayList<>();
        if (rueckt > 0) {
            teile.add(rueckt + (en ? " moving" : rueckt == 1 ? " rückt" : " rücken"));
        }
        if (anerkannt > 0) {
            teile.add(anerkannt + (en ? " credited" : " Anerkannt"));
        }
        if (fehlt > 0) {
            teile.add(fehlt + (en ? " semester missing" : " Semester fehlt"));
        }
        int gesamt = rueckt + anerkannt + fehlt;
        String kopf = en ? (gesamt == 1 ? "1 attempt: " : gesamt + " attempts: ") : (gesamt == 1 ? "1 Versuch: " : gesamt + " Versuche: ");
        return kopf + String.join(", ", teile) + ".";
    }

    /** Die Termin-Spalte: "1." bzw. "1. → 2.", wenn der Termin im Zielsemester wechselt. */
    public static String termin(int alt, int neu) {
        return alt == neu ? alt + "." : alt + ". → " + neu + ".";
    }

    /** Der Vermerk am Versuch (wie beim Ändern im Versuchsformular). */
    public static String vermerk(int von, int nach) {
        return Sprache.englisch() ? "Semester changed from " + von + " to " + nach + "." : "Semester von " + von + " auf " + nach + " geändert.";
    }

    /** Der Vermerk, wenn nur der Termin im selben Semester wechselt (wie beim Ändern im Versuchsformular). */
    public static String vermerkTermin(int von, int nach) {
        return Sprache.englisch() ? "Date slot changed from " + von + " to " + nach + "." : "Termin von " + von + ". auf " + nach + ". Termin geändert.";
    }

    /** Der Vermerk, wenn das Semester wegfällt (Anerkannt oder fehlt; wie beim Ändern im Versuchsformular). */
    public static String vermerkOhneSemester(int von) {
        return Sprache.englisch() ? "Semester changed from " + von + " to unknown." : "Semester von " + von + " auf unbekannt geändert.";
    }

    /** Statusmeldung nach dem Speichern: Bei diesen Modulen ist das Datum des geplanten Versuchs weggefallen. */
    public static String terminNeuEintragen(List<String> module) {
        return Sprache.englisch() ? "Enter the date again: " + String.join(", ", module) + ". The date was removed because the attempt moved to another semester."
                : "Termin neu eintragen: " + String.join(", ", module) + ". Das Datum fiel weg, weil der Versuch in ein anderes Semester rückte.";
    }

    /** Die EINE Zeile unter dem Formular, wenn die Lage nicht zu ändern ist (kein Modulname, keine Semesternamen). */
    public static String fehlerZeile(int module) {
        return Sprache.englisch() ? (module == 1 ? "1 module does" : module + " modules do") + " not fit the new term pattern."
                : (module == 1 ? "1 Modul passt" : module + " Module passen") + " nicht zur neuen Lage.";
    }

    /**
     * Die orange Warnung beim Laden eines Profils: Versuche passen nicht zur Lage des 1. Fachsemesters (es wird nichts geändert). Nennt das
     * Profil, alle Module und wo man es ändert (Runde 8: vorher ohne Profil und nur zwei Module; die Meldung ist jetzt ganz lesbar).
     */
    public static String moduleOhneLage(String profil, List<String> module) {
        return Sprache.englisch() ? "Profile “" + profil + "”: planned in the wrong semester: " + String.join(", ", module)
                + ". Change under Studies › Modules (attempt ✎)."
                : "Profil „" + profil + "“: Im falschen Semester geplant: " + String.join(", ", module)
                + ". Ändern unter Studium › Module (Versuch ✎).";
    }

    /** Ein Modul in der Warnung oben: „Mathe (nur WiSe)“. */
    public static String modulMitLage(String name, de.studienplaner.model.Semesterlage lage) {
        return Sprache.englisch() ? "“" + name + "” (" + lage.getKuerzel() + " only)" : "„" + name + "“ (nur " + lage.getKuerzel() + ")";
    }

    /** Fehler (nur Tooltip), wenn das Verschieben eines geplanten Versuchs ein Semester über die Obergrenze brächte. */
    public static String zuSpaet(String modul, int semester, int hoechstens) {
        return Sprache.englisch() ? "'" + modul + "': The planned attempt in semester " + semester + " would have to move past semester " + hoechstens
                + ". Move it to an earlier semester yourself first."
                : "'" + modul + "': Der geplante Versuch in Semester " + semester + " müsste über Semester " + hoechstens
                + " hinaus rücken. Verschiebe ihn zuerst selbst in ein früheres Semester.";
    }

    /** Fehler (nur Tooltip), wenn ein Versuch mit Ergebnis im Weg liegt, der nicht rücken darf. */
    public static String imWeg(String modul, int semester) {
        return Sprache.englisch() ? "'" + modul + "': The planned attempt in semester " + semester
                + " cannot move because an attempt with a result is in the target semester. Move one of the two first."
                : "'" + modul + "': Der geplante Versuch in Semester " + semester
                + " kann nicht rücken, weil im Zielsemester ein Versuch mit Ergebnis liegt. Verschiebe zuerst einen der beiden.";
    }

    /** Alle Fehler in einem Text (Tooltip): die ersten zwei, dazu "Und 3 weitere." */
    public static String fehler(List<String> fehler) {
        String text = String.join(" ", fehler.subList(0, Math.min(2, fehler.size())));
        int rest = fehler.size() - 2;
        return fehler.size() > 2 ? text + (Sprache.englisch() ? " And " + rest + " more." : " Und " + rest + " weitere.") : text;
    }
}
