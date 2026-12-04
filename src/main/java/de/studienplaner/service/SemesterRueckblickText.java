package de.studienplaner.service;

/** Runde 14 (B7): die Texte des Semester-Rückblicks nach dem Erhöhen des Semesters; Texte mit Zahlen sind Methoden. */
public final class SemesterRueckblickText {

    private SemesterRueckblickText() {
    }

    public static final String PLANEN = Sprache.t("Neues Semester planen", "Plan new semester");
    public static final String SCHLIESSEN = Sprache.t("Schließen", "Close");
    /** Runde 15: Link an abgeschlossenen Semestern im Klausur-Planer (Statistik rechts), jederzeit statt nur nach „Erhöhen“. */
    public static final String LINK = Sprache.t("Rückblick ›", "Review ›");
    public static final String LINK_TIPP = Sprache.t("Zeigt, wie dieses Semester gelaufen ist: Prüfungen, Noten und Lernzeit.",
            "Shows how this semester went: exams, grades and study time.");
    public static final String LEER = Sprache.t("In diesem Semester ist keine Prüfung und keine Lernzeit eingetragen.",
            "No exam and no study time recorded in this semester.");
    public static final String NICHTS_BESTANDEN = Sprache.t("Kein Modul bestanden.", "No module passed.");

    public static String titel(int semester) {
        return Sprache.englisch() ? "Review of semester " + semester : "Rückblick auf Semester " + semester;
    }

    /**
     * Die Bilanz als Rückfrage-Inhalt (höchstens drei Punkte): bestandene Module mit LP und Fehlversuchen, Ø Note, gelernte Stunden.
     *
     * @param mitLernzeit nur mit sichtbarem Lern-Planer
     */
    public static DialogFrage frage(SemesterRueckblick r, boolean mitLernzeit) {
        if (r.leer() || (!mitLernzeit && r.bestandene() == 0 && r.fehlversuche() == 0)) {
            return DialogFrage.von(titel(r.semester()), DialogFrage.leise(LEER));
        }
        String fehl = r.fehlversuche() == 0 ? ""
                : r.fehlversuche() == 1 ? Sprache.t(" · 1 Fehlversuch", " · 1 failed attempt")
                : " · " + r.fehlversuche() + Sprache.t(" Fehlversuche", " failed attempts");
        DialogFrage.Punkt module = r.bestandene() == 0 ? DialogFrage.punkt(NICHTS_BESTANDEN + fehl)
                : new DialogFrage.Punkt(String.valueOf(r.bestandene()),
                        (r.bestandene() == 1 ? Sprache.t("Modul", "module") : Sprache.t("Module", "modules")) + Sprache.t(" bestanden · ", " passed · ")
                        + r.lp() + " " + Leistungseinheit.name() + fehl, false);
        DialogFrage.Punkt note = r.schnitt() == null ? null
                : new DialogFrage.Punkt(PrognoseText.note(r.schnitt()), Sprache.t("Ø Note des Semesters", "Ø grade of the semester"), false);
        DialogFrage.Punkt lernen = !mitLernzeit || r.lernMinuten() == 0 ? null
                : new DialogFrage.Punkt(LernbilanzText.stunden(r.lernMinuten()),
                        Sprache.t("gelernt (abgehakte Lerneinheiten)", "studied (checked-off study sessions)"), false);
        return DialogFrage.von(titel(r.semester()), module, note, lernen);
    }
}
