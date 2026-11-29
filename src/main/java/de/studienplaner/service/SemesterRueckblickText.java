package de.studienplaner.service;

/** Runde 14 (B7): die Texte des Semester-Rückblicks nach dem Erhöhen des Semesters; Texte mit Zahlen sind Methoden. */
public final class SemesterRueckblickText {

    private SemesterRueckblickText() {
    }

    public static final String PLANEN = "Neues Semester planen";
    public static final String SCHLIESSEN = "Schließen";
    /** Runde 15: Link an abgeschlossenen Semestern im Klausur-Planer (Statistik rechts), jederzeit statt nur nach „Erhöhen“. */
    public static final String LINK = "Rückblick ›";
    public static final String LINK_TIPP = "Zeigt, wie dieses Semester gelaufen ist: Prüfungen, Noten und Lernzeit.";
    public static final String LEER = "In diesem Semester ist keine Prüfung und keine Lernzeit eingetragen.";
    public static final String NICHTS_BESTANDEN = "Kein Modul bestanden.";

    public static String titel(int semester) {
        return "Rückblick auf Semester " + semester;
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
        String fehl = r.fehlversuche() == 0 ? "" : r.fehlversuche() == 1 ? " · 1 Fehlversuch" : " · " + r.fehlversuche() + " Fehlversuche";
        DialogFrage.Punkt module = r.bestandene() == 0 ? DialogFrage.punkt(NICHTS_BESTANDEN + fehl)
                : new DialogFrage.Punkt(String.valueOf(r.bestandene()), (r.bestandene() == 1 ? "Modul" : "Module") + " bestanden · " + r.lp() + " "
                        + Leistungseinheit.name() + fehl, false);
        DialogFrage.Punkt note = r.schnitt() == null ? null : new DialogFrage.Punkt(PrognoseText.note(r.schnitt()), "Ø Note des Semesters", false);
        DialogFrage.Punkt lernen = !mitLernzeit || r.lernMinuten() == 0 ? null
                : new DialogFrage.Punkt(LernbilanzText.stunden(r.lernMinuten()), "gelernt (abgehakte Lerneinheiten)", false);
        return DialogFrage.von(titel(r.semester()), module, note, lernen);
    }
}
