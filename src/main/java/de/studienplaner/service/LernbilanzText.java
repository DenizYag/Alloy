package de.studienplaner.service;

/** Die Texte der Lernbilanz (Spalte in der Klausurübersicht); Texte mit Zahlen sind Methoden. */
public final class LernbilanzText {

    private LernbilanzText() {
    }

    /** Kurz, weil die Spalte schmal ist (die Klausurübersicht hat bei 1280 px keinen Platz für mehr); der Tooltip der Zelle sagt es in Worten. */
    public static final String SPALTE = "Bilanz";
    /** Das Modul steht in keinem Lernplan des Semesters der Zeile. */
    public static final String KEIN_PLAN = "–";
    public static final String KEIN_PLAN_TIPP = "Das Modul steht in keinem Lernplan dieses Semesters, darum gibt es keine Lernbilanz.";

    /** Die Zelle: "7/28" (erledigte / Soll-Einheiten). */
    public static String zelle(Lernbilanz b) {
        return b.erledigtEinheiten() + "/" + b.sollEinheiten();
    }

    /**
     * Der Tooltip: erst die Aussage, dann die Rechnung; bei Rückstand zuerst der Hinweis.
     *
     * @param rueckstandZeigen die Prüfung steht noch aus und es gibt einen Rückstand: Der Tooltip nennt ihn zuerst
     */
    public static String tipp(Lernbilanz b, boolean rueckstandZeigen) {
        String rechnung = b.erledigtEinheiten() + " von " + b.sollEinheiten() + " Lerneinheiten erledigt. Soll: " + b.lp() + " " + Leistungseinheit.name()
                + " ÷ 6 × " + b.stufe().getEinheitenJeBasis() + " Einheiten (" + b.stufe().getAnzeigename() + ", eine Einheit = 2 Stunden). "
                + "Gezählt werden die abgehakten Lerneinheiten des Moduls in diesem Semester.";
        if (!rueckstandZeigen) {
            return rechnung;
        }
        return "Rückstand: Bis heute waren " + b.faelligEinheiten() + " Einheiten des Plans fällig, erledigt sind " + b.erledigtEinheiten() + ". " + rechnung;
    }
}
