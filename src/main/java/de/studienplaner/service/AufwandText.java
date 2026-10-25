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

    public static final String BLOCK = "Aufwand";
    public static final String UNTERZEILE = "Empfohlene Zeitspannen zum Lernen";
    public static final String STANDARD = "Standard";
    public static final String EIGENER_WERT = "Dein Wert";
    public static final String TIPP_EIGENER_WERT = "Dein eigener Lernaufwand. Er ersetzt die Rechnung der App.";

    public static final String LINK_RECHNEN = "Wie wird das gerechnet ›";
    public static final String RECHNEN_EIGENER = "Du hast einen eigenen Wert eingetragen. Er ersetzt die Rechnung.";
    /** Was in der Lernzeit enthalten ist: alles, egal wie die Vorlesungen bearbeitet werden. */
    public static final String RECHNEN_ENTHALTEN = "In dieser Zeit ist alles enthalten: Vorlesungen, Übungen, Nacharbeit und "
            + "Prüfungsvorbereitung. Wie du die Vorlesungen bearbeitest, entscheidest du selbst. Ob vor Ort, nebenbei oder zu Hause "
            + "mit den Folien: Die Zeit zählt immer mit.";

    private AufwandText() {
    }

    /** "Rookie", "Boss · Standard", "Nerd". */
    public static String stufeName(Lernstufe stufe) {
        return stufe == Lernstufe.STANDARD ? stufe.getAnzeigename() + " · " + STANDARD : stufe.getAnzeigename();
    }

    /** Der Tooltip der Stufe: "Rookie: entspannt, 20 Lerneinheiten bei 6 LP." usw. */
    public static String stufeTooltip(Lernstufe stufe) {
        String beschreibung = switch (stufe) {
            case ROOKIE -> "entspannt, ";
            case BOSS -> "normal, ";
            case NERD -> "gründlich, ";
        } + stufe.getEinheitenJeBasis() + " Lerneinheiten bei " + Lernstufe.BASIS_LP + " " + Leistungseinheit.name() + "."
                + (stufe == Lernstufe.STANDARD ? " Das ist der Standard." : "");
        return stufe.getAnzeigename() + ": " + beschreibung;
    }

    /** "Rookie, Boss und Nerd sind Lernrhythmen. Bei 6 LP sind das 20, 28 oder 35 Lerneinheiten zu je 2 Stunden. ..." */
    public static String rhythmus() {
        return "Rookie, Boss und Nerd sind Lernrhythmen. Bei " + Lernstufe.BASIS_LP + " " + Leistungseinheit.name() + " sind das "
                + Lernstufe.ROOKIE.getEinheitenJeBasis() + ", " + Lernstufe.BOSS.getEinheitenJeBasis() + " oder "
                + Lernstufe.NERD.getEinheitenJeBasis() + " Lerneinheiten zu je " + Lernstufe.REFERENZ_MINUTEN / 60
                + " Stunden. Größere Module brauchen mehr, kleinere weniger.";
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
        return List.of(rhythmus(),
                RECHNEN_ENTHALTEN,
                "Bei diesem Modul: " + a.creditPoints() + " " + Leistungseinheit.name() + " mit " + Lernstufe.STANDARD.getAnzeigename()
                        + " ergeben " + stunden(Aufwandsrechnung.lernzeit(a.creditPoints(), Lernstufe.STANDARD)) + ".");
    }
}
