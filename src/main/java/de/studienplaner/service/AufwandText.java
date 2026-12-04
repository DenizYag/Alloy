package de.studienplaner.service;

import de.studienplaner.service.Aufwandsrechnung.Aufwand;

import java.math.BigDecimal;
import java.util.List;

/**
 * Alle Texte des Blocks "Aufwand" im Modul-Panel an einer Stelle. Der Block beantwortet nur eine Frage: "Wie viele Stunden soll ich
 * für dieses Modul einplanen?" Einfache Wörter, Zahlen als "h"; die Beispielzahlen kommen aus der {@link Aufwandsrechnung}, hier
 * wird nichts gerechnet.
 */
public final class AufwandText {

    public static final String BLOCK = Sprache.t("Aufwand", "Workload");
    public static final String UNTERZEILE = Sprache.t("Empfohlene Zeitspannen zum Lernen", "Recommended study time");
    public static final String STANDARD = Sprache.t("Standard", "Default");
    public static final String EIGENER_WERT = Sprache.t("Dein Wert", "Your value");
    public static final String TIPP_EIGENER_WERT = Sprache.t("Dein eigener Lernaufwand. Er ersetzt die Rechnung der App.",
            "Your own study workload. It replaces the app's calculation.");

    public static final String LINK_RECHNEN = Sprache.t("Wie wird das gerechnet ›", "How is this calculated ›");
    public static final String RECHNEN_EIGENER = Sprache.t("Du hast einen eigenen Wert eingetragen. Er ersetzt die Rechnung.",
            "You entered your own value. It replaces the calculation.");
    /** Was in der Lernzeit enthalten ist: alles, egal wie die Vorlesungen bearbeitet werden. */
    public static final String RECHNEN_ENTHALTEN = Sprache.t("In dieser Zeit ist alles enthalten: Vorlesungen, Übungen, Nacharbeit und "
            + "Prüfungsvorbereitung. Wie du die Vorlesungen bearbeitest, entscheidest du selbst. Ob vor Ort, nebenbei oder zu Hause "
            + "mit den Folien: Die Zeit zählt immer mit.",
            "This time covers everything: lectures, exercises, review and "
            + "exam preparation. How you work through the lectures is up to you. In person, on the side or at home "
            + "with the slides: the time always counts.");

    private AufwandText() {
    }

    /** "Rookie", "Boss · Standard", "Nerd". */
    public static String stufeName(Lernstufe stufe) {
        return stufe == Lernstufe.STANDARD ? stufe.getAnzeigename() + " · " + STANDARD : stufe.getAnzeigename();
    }

    /** Der Tooltip der Stufe: "Rookie: entspannt, 20 Lerneinheiten bei 6 LP." usw. */
    public static String stufeTooltip(Lernstufe stufe) {
        boolean en = Sprache.englisch();
        String beschreibung = switch (stufe) {
            case ROOKIE -> en ? "relaxed, " : "entspannt, ";
            case BOSS -> en ? "normal, " : "normal, ";
            case NERD -> en ? "thorough, " : "gründlich, ";
        } + (en ? "about " : "etwa ") + Einheitsdauer.stunden(stufe) + (en ? " at " : " bei ") + Lernstufe.BASIS_LP + " " + Leistungseinheit.name() + "."
                + (stufe == Lernstufe.STANDARD ? Sprache.t(" Das ist der Standard.", " This is the default.") : "");
        return stufe.getAnzeigename() + ": " + beschreibung;
    }

    /** Erklärung im Popover "Wie wird das gerechnet": Stunden bei 6 Punkten und Lerneinheiten mit der Einheitsdauer des Profils. */
    public static String rhythmus() {
        return Sprache.englisch()
                ? "Rookie, Boss and Nerd are study paces. At " + Lernstufe.BASIS_LP + " " + Leistungseinheit.name() + " that is about "
                + Einheitsdauer.stunden(Lernstufe.ROOKIE) + ", " + Einheitsdauer.stunden(Lernstufe.BOSS) + " or "
                + Einheitsdauer.stunden(Lernstufe.NERD) + ". " + Einheitsdauer.einheitenSatz()
                + " Bigger modules need more, smaller ones less."
                : "Rookie, Boss und Nerd sind Lernrhythmen. Bei " + Lernstufe.BASIS_LP + " " + Leistungseinheit.name() + " sind das etwa "
                + Einheitsdauer.stunden(Lernstufe.ROOKIE) + ", " + Einheitsdauer.stunden(Lernstufe.BOSS) + " oder "
                + Einheitsdauer.stunden(Lernstufe.NERD) + ". " + Einheitsdauer.einheitenSatz()
                + " Größere Module brauchen mehr, kleinere weniger.";
    }

    /** Ganze Stunden, HALF_UP gerundet: "75 h". */
    public static String stunden(BigDecimal stunden) {
        return ModulFeldText.zahl(stunden.setScale(0, java.math.RoundingMode.HALF_UP)) + " h";
    }

    /** Wert der Zeile "Dein Wert": "15 h". */
    public static String eigenerWert(Aufwand a) {
        return a.eigenerLernaufwand() + " h";
    }

    /**
     * Die Sätze im Popover "Wie wird das gerechnet": die Regel, was darin enthalten ist, und die Rechnung mit den Zahlen dieses
     * Moduls (Standard-Stufe). Mit eigenem Wert nur der Satz dazu.
     */
    public static List<String> rechnenSaetze(Aufwand a) {
        if (a.eigenerLernaufwand() != null) {
            return List.of(RECHNEN_EIGENER);
        }
        String stufe = Lernstufe.STANDARD.getAnzeigename();
        String stunden = stunden(Aufwandsrechnung.lernzeit(a.creditPoints(), Lernstufe.STANDARD));
        return List.of(rhythmus(),
                RECHNEN_ENTHALTEN,
                Sprache.englisch()
                        ? "For this module: " + a.creditPoints() + " " + Leistungseinheit.name() + " at " + stufe + " come to " + stunden + "."
                        : "Bei diesem Modul: " + a.creditPoints() + " " + Leistungseinheit.name() + " mit " + stufe
                        + " ergeben " + stunden + ".");
    }
}
