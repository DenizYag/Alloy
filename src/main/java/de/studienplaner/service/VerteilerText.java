package de.studienplaner.service;

/** Die Sätze der Verteiler-Warnungen (orange, blockieren nie); Texte mit Zahlen sind Methoden. */
public final class VerteilerText {

    private VerteilerText() {
    }

    public static final String LERNFREI = Sprache.t("Dieser Tag ist lernfrei.", "This day is study-free.");
    // Die Gründe, warum an einem Tag kein Platz mehr ist (Zeile im Fenster "Überfälliges nachholen").
    public static final String GRUND_LERNFREI = Sprache.t("Der Tag ist lernfrei.", "The day is study-free.");
    public static final String GRUND_MODULE = Sprache.t("Module pro Tag erreicht.", "Modules per day reached.");
    public static final String GRUND_EINHEITEN_MODUL = Sprache.t("Einheiten pro Modul und Tag erreicht.", "Sessions per module and day reached.");
    public static final String GRUND_TAGESLIMIT = Sprache.t("Tageslimit erreicht.", "Daily limit reached.");
    public static final String GRUND_ZEIT = Sprache.t("Keine freie Zeit mehr im Lernfenster (Pausen, Arbeit, Termine).",
            "No free time left in the study window (breaks, work, events).");
    public static final String TERMIN = Sprache.t("Dort liegt schon ein Termin.", "There is already an event there.");
    public static final String EINHEIT = Sprache.t("Dort liegt schon eine andere Lerneinheit.", "There is already another study session there.");

    public static String fenster(int von, int bis) {
        return Sprache.englisch() ? "Outside your study hours (" + von + " to " + bis + ")."
                : "Außerhalb deiner Lernzeit (" + von + " bis " + bis + " Uhr).";
    }

    public static String arbeitsabstand(int minuten) {
        return Sprache.englisch() ? "Too close to work (at least " + minuten + " minutes, or the travel time if longer)."
                : "Zu nah an der Arbeit (mindestens " + minuten + " Minuten, bei längerem Weg der Weg).";
    }

    public static String pausen(int gleich, int zweites, int drittes) {
        return Sprache.englisch() ? "Too short a break before another session (" + gleich + " minutes in the same module, "
                + zweites + " for the 2nd and " + drittes + " for the 3rd module)."
                : "Zu wenig Pause zu einer anderen Einheit (" + gleich + " Minuten im selben Modul, " + zweites + " beim 2. und " + drittes + " beim 3. Modul).";
    }

    public static String moduleProTag(int max) {
        return Sprache.englisch() ? "More than " + max + (max == 1 ? " module" : " modules") + " in one day."
                : "Mehr als " + max + (max == 1 ? " Modul" : " Module") + " an einem Tag.";
    }

    public static String einheitenProModul(int max) {
        return Sprache.englisch() ? "More than " + max + (max == 1 ? " session" : " sessions") + " of the same module in one day."
                : "Mehr als " + max + (max == 1 ? " Einheit" : " Einheiten") + " desselben Moduls an einem Tag.";
    }

    public static String tageslimit(int stunden) {
        return Sprache.englisch() ? "More than " + stunden + (stunden == 1 ? " hour" : " hours") + " of studying in one day."
                : "Mehr als " + stunden + " Stunden Lernen an einem Tag.";
    }

    /** Der konkrete Satz bei Überlappung mit einer Lerneinheit (Kalender: Sperre für Lerneinheiten, orange Warnung für Termine). */
    public static String ueberschneidetEinheit(String kuerzel, java.time.LocalTime um) {
        return Sprache.englisch() ? "Overlaps study session " + kuerzel + " at " + um + "."
                : "Überschneidet Lerneinheit " + kuerzel + " um " + um + ".";
    }

    /** Der konkrete Satz bei zu wenig Pause zu einer Lerneinheit (die nächste am Tag). */
    public static String zuNahAnEinheit(String kuerzel, java.time.LocalTime um) {
        return Sprache.englisch()
                ? "Too close to study session " + kuerzel + " at " + um + " (break of at least " + LernplanAnalyse.PAUSE_GLEICHES_MODUL
                + " minutes in the same module, " + LernplanAnalyse.PAUSE_ZWEITES_MODUL + " for the 2nd and "
                + LernplanAnalyse.PAUSE_DRITTES_MODUL + " for the 3rd module)."
                : "Zu nah an Lerneinheit " + kuerzel + " um " + um + " (Pause mindestens " + LernplanAnalyse.PAUSE_GLEICHES_MODUL + " Minuten im selben Modul, "
                + LernplanAnalyse.PAUSE_ZWEITES_MODUL + " beim 2. und " + LernplanAnalyse.PAUSE_DRITTES_MODUL + " beim 3. Modul).";
    }

    /** Hinweis unten, wenn ein Zug im Kalender gesperrt ist; nichts hat sich geändert. */
    public static String nichtVerschoben(String grund) {
        return Sprache.t("Nicht verschoben: ", "Not moved: ") + grund;
    }

    /** Meldung nach dem Ziehen eines Termins (Vorlesung, Übung, sonstiger Termin) mit Warnungen; gespeichert ist er trotzdem. */
    public static String terminVerschobenMitWarnung(java.util.List<String> warnungen) {
        return Sprache.t("Termin verschoben, aber: ", "Event moved, but: ") + String.join(" ", warnungen);
    }

    public static final String VERSCHOBEN = Sprache.t("Einheit verschoben.", "Session moved.");

    /** Meldung nach dem Ziehen, wenn Regeln verletzt sind: Die Einheit liegt trotzdem dort (orange Warnung, nichts blockiert). */
    public static String verschobenMitWarnung(java.util.List<String> verstoesse) {
        return Sprache.t("Einheit verschoben, aber: ", "Session moved, but: ") + String.join(" ", verstoesse);
    }
}
