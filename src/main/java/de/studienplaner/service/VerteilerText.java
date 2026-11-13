package de.studienplaner.service;

/** Die Sätze der Verteiler-Warnungen (orange, blockieren nie); Texte mit Zahlen sind Methoden. */
public final class VerteilerText {

    private VerteilerText() {
    }

    public static final String LERNFREI = "Dieser Tag ist lernfrei.";
    // Die Gründe, warum an einem Tag kein Platz mehr ist (Zeile im Fenster "Überfälliges nachholen").
    public static final String GRUND_LERNFREI = "Der Tag ist lernfrei.";
    public static final String GRUND_MODULE = "Module pro Tag erreicht.";
    public static final String GRUND_EINHEITEN_MODUL = "Einheiten pro Modul und Tag erreicht.";
    public static final String GRUND_TAGESLIMIT = "Tageslimit erreicht.";
    public static final String GRUND_ZEIT = "Keine freie Zeit mehr im Lernfenster (Pausen, Arbeit, Termine).";
    public static final String TERMIN = "Dort liegt schon ein Termin.";
    public static final String EINHEIT = "Dort liegt schon eine andere Lerneinheit.";

    public static String fenster(int von, int bis) {
        return "Außerhalb deiner Lernzeit (" + von + " bis " + bis + " Uhr).";
    }

    public static String arbeitsabstand(int minuten) {
        return "Zu nah an der Arbeit (mindestens " + minuten + " Minuten, bei längerem Weg der Weg).";
    }

    public static String pausen(int gleich, int zweites, int drittes) {
        return "Zu wenig Pause zu einer anderen Einheit (" + gleich + " Minuten im selben Modul, " + zweites + " beim 2. und " + drittes + " beim 3. Modul).";
    }

    public static String moduleProTag(int max) {
        return "Mehr als " + max + (max == 1 ? " Modul" : " Module") + " an einem Tag.";
    }

    public static String einheitenProModul(int max) {
        return "Mehr als " + max + (max == 1 ? " Einheit" : " Einheiten") + " desselben Moduls an einem Tag.";
    }

    public static String tageslimit(int stunden) {
        return "Mehr als " + stunden + " Stunden Lernen an einem Tag.";
    }

    /** Der konkrete Satz bei Überlappung mit einer Lerneinheit (Kalender: Sperre für Lerneinheiten, orange Warnung für Termine). */
    public static String ueberschneidetEinheit(String kuerzel, java.time.LocalTime um) {
        return "Überschneidet Lerneinheit " + kuerzel + " um " + um + ".";
    }

    /** Der konkrete Satz bei zu wenig Pause zu einer Lerneinheit (die nächste am Tag). */
    public static String zuNahAnEinheit(String kuerzel, java.time.LocalTime um) {
        return "Zu nah an Lerneinheit " + kuerzel + " um " + um + " (Pause mindestens " + LernplanAnalyse.PAUSE_GLEICHES_MODUL + " Minuten im selben Modul, "
                + LernplanAnalyse.PAUSE_ZWEITES_MODUL + " beim 2. und " + LernplanAnalyse.PAUSE_DRITTES_MODUL + " beim 3. Modul).";
    }

    /** Hinweis unten, wenn ein Zug im Kalender gesperrt ist; nichts hat sich geändert. */
    public static String nichtVerschoben(String grund) {
        return "Nicht verschoben: " + grund;
    }

    /** Meldung nach dem Ziehen eines Termins (Vorlesung, Übung, sonstiger Termin) mit Warnungen; gespeichert ist er trotzdem. */
    public static String terminVerschobenMitWarnung(java.util.List<String> warnungen) {
        return "Termin verschoben, aber: " + String.join(" ", warnungen);
    }

    public static final String VERSCHOBEN = "Einheit verschoben.";

    /** Meldung nach dem Ziehen, wenn Regeln verletzt sind: Die Einheit liegt trotzdem dort (orange Warnung, nichts blockiert). */
    public static String verschobenMitWarnung(java.util.List<String> verstoesse) {
        return "Einheit verschoben, aber: " + String.join(" ", verstoesse);
    }
}
