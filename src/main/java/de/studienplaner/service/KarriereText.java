package de.studienplaner.service;

import de.studienplaner.model.BewerbungStatus;

/** Runde 15: alle Texte des Bereichs Karriere (Bewerbungen, Statistik, Lebenslauf) an einer Stelle; Texte mit Zahlen sind Methoden. */
public final class KarriereText {

    public static final String BEREICH = Sprache.t("Bewerbungen, Fristen und dein Bewerbungsziel.", "Applications, deadlines and your application goal.");
    public static final String BEWERBUNGEN = Sprache.t("Bewerbungen", "Applications");

    // Formular
    public static final String NEU = Sprache.t("Neue Bewerbung", "New application");
    public static final String BEARBEITEN = Sprache.t("Bewerbung bearbeiten", "Edit application");
    public static final String FIRMA = Sprache.t("Firma", "Company");
    public static final String STELLE = Sprache.t("Stelle", "Position");
    public static final String STATUS = "Status";
    public static final String BEWORBEN_AM = Sprache.t("Beworben am", "Applied on");
    public static final String FRIST = Sprache.t("Frist", "Deadline");
    public static final String GESPRAECH = Sprache.t("Gespräch", "Interview");
    public static final String LINK = "Link";
    public static final String NOTIZ = Sprache.t("Notiz", "Note");
    public static final String FIRMA_FEHLT = Sprache.t("Trag die Firma ein.", "Enter the company.");
    public static final String ZU_LANG = Sprache.t("Der Text ist zu lang.", "The text is too long.");
    public static final String UHRZEIT_OHNE_DATUM = Sprache.t("Die Uhrzeit braucht ein Datum.", "The time needs a date.");
    public static final String GESPEICHERT = Sprache.t("Bewerbung gespeichert.", "Application saved.");
    public static final String GELOESCHT = Sprache.t("Bewerbung gelöscht.", "Application deleted.");
    public static final String LEER = Sprache.t("Noch keine Bewerbung. Leg rechts eine an.", "No applications yet. Create one on the right.");
    public static final String SPALTE_LEER = Sprache.t("Keine", "None");
    public static final String WEITER_TIPP = Sprache.t("In die nächste Spalte schieben.", "Move to the next column.");
    public static final String BEARBEITEN_TIPP = Sprache.t("Bewerbung bearbeiten.", "Edit application.");
    public static final String LOESCHEN_TIPP = Sprache.t("Bewerbung löschen.", "Delete application.");
    public static final String LINK_TIPP = Sprache.t("Nur zum Merken, die App öffnet keine Links.", "Just a reminder; the app doesn't open links.");
    public static final String FRIST_TIPP = Sprache.t("Bis wann du dich bewerben kannst. Steht im Kalender, solange die Bewerbung auf der Merkliste steht.",
            "Until when you can apply. Shown in the calendar while the application is on the saved list.");
    public static final String GESPRAECH_TIPP = Sprache.t("Datum und Uhrzeit (optional) des Gesprächs; steht im Kalender.",
            "Date and time (optional) of the interview; shown in the calendar.");

    // Bewerbungsziel
    public static final String ZIEL = Sprache.t("Bewerbungsziel", "Application goal");
    public static final String ZIEL_TIPP = Sprache.t("Wie viele Bewerbungen du dir pro Tag, Woche (Montag bis Sonntag) oder Monat vornimmst. Gezählt wird das Datum „Beworben am“.",
            "How many applications you aim for per day, week (Monday to Sunday) or month. The “Applied on” date is what counts.");
    public static final String ZIEL_SPEICHERN = Sprache.t("Ziel speichern", "Save goal");
    public static final String ZIEL_ENTFERNEN = Sprache.t("Ziel entfernen", "Remove goal");
    public static final String ZIEL_GESPEICHERT = Sprache.t("Bewerbungsziel gespeichert.", "Application goal saved.");
    public static final String ZIEL_ENTFERNT = Sprache.t("Bewerbungsziel entfernt.", "Application goal removed.");
    public static final String ZIEL_LEER = Sprache.t("Noch kein Ziel. Wähle eine Anzahl und einen Zeitraum.", "No goal yet. Choose a number and a period.");
    public static final String ZIEL_ERREICHT = Sprache.t("Ziel erreicht", "Goal reached");
    public static final String ZIEL_ENTFERNEN_FRAGE = Sprache.t("Bewerbungsziel entfernen?", "Remove application goal?");
    public static final String ZIEL_SETZEN = Sprache.t("Bewerbungsziel setzen", "Set application goal");

    private KarriereText() {
    }

    public static String status(BewerbungStatus s) {
        return switch (s) {
            case MERKLISTE -> Sprache.t("Merkliste", "Saved");
            case BEWORBEN -> Sprache.t("Beworben", "Applied");
            case GESPRAECH -> Sprache.t("Gespräch", "Interview");
            case ZUSAGE -> Sprache.t("Zusage", "Offer");
            case ABSAGE -> Sprache.t("Absage", "Rejection");
        };
    }

    /** Titel der vierten Spalte (Zusage und Absage). */
    public static final String ERGEBNIS = Sprache.t("Zusage/Absage", "Offer/Rejection");

    /** Zeitraum in der Auswahl („pro Woche“). */
    public static String proZeitraum(KarriereRegeln.Zeitraum z) {
        return switch (z) {
            case TAG -> Sprache.t("pro Tag", "per day");
            case WOCHE -> Sprache.t("pro Woche", "per week");
            case MONAT -> Sprache.t("pro Monat", "per month");
        };
    }

    private static String zeitraumWann(KarriereRegeln.Zeitraum z) {
        return switch (z) {
            case TAG -> Sprache.t("heute", "today");
            case WOCHE -> Sprache.t("diese Woche", "this week");
            case MONAT -> Sprache.t("diesen Monat", "this month");
        };
    }

    /** „3 / 5 diese Woche“. */
    public static String zielStand(KarriereRegeln.Fortschritt f) {
        return f.gezaehlt() + " / " + f.ziel().anzahl() + " " + zeitraumWann(f.ziel().zeitraum());
    }

    /** Zusatz unter „Gespräch“ (null = noch keine Bewerbung). */
    public static String quoteGespraech(Integer p) {
        return p == null ? "" : p + Sprache.t(" % der Bewerbungen", " % of applications");
    }

    /** Zusatz unter „Zusage“ (null = noch kein Gespräch). */
    public static String quoteZusage(Integer p) {
        return p == null ? "" : p + Sprache.t(" % der Gespräche", " % of interviews");
    }

    /** Titel im Kalender. */
    public static String kalenderFrist(String firma) {
        return Sprache.t("Bewerbungsfrist ", "Application deadline ") + firma;
    }

    public static String kalenderGespraech(String firma) {
        return Sprache.t("Gespräch ", "Interview ") + firma;
    }

    /** Nächster Schritt im Menü: eine Bewerbungsfrist in höchstens drei Tagen. */
    public static String fristBald(String firma, int tage) {
        return Sprache.englisch()
                ? "Application at " + firma + (tage == 0 ? ": deadline today" : tage == 1 ? ": deadline tomorrow" : ": deadline in " + tage + " days")
                : "Bewerbung bei " + firma + (tage == 0 ? ": Frist heute" : tage == 1 ? ": Frist morgen" : ": Frist in " + tage + " Tagen");
    }

    /** Nächster Schritt im Menü: das Bewerbungsziel ist im laufenden Zeitraum noch nicht erreicht. */
    public static String zielRest(int rest, KarriereRegeln.Zeitraum zeitraum) {
        return Sprache.englisch()
                ? rest + (rest == 1 ? " application " : " applications ") + "to go " + zeitraumWann(zeitraum)
                : "Noch " + rest + (rest == 1 ? " Bewerbung " : " Bewerbungen ") + zeitraumWann(zeitraum);
    }

    public static final String TITEL = Sprache.t("Karriere", "Career");
    public static final String BEWORBEN_TIPP = Sprache.t("Leer = heute, sobald die Bewerbung nicht mehr auf der Merkliste steht.",
            "Empty = today, as soon as the application is no longer on the saved list.");

    public static String loeschenFrage(String firma) {
        return Sprache.englisch() ? "Delete application at “" + firma + "”?" : "Bewerbung bei „" + firma + "“ löschen?";
    }

    public static String hoechstens(int zeichen) {
        return Sprache.englisch() ? "At most " + zeichen + " characters." : "Höchstens " + zeichen + " Zeichen.";
    }
}
