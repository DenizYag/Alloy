package de.studienplaner.service;

import de.studienplaner.service.Aufwandsrechnung.Aufwand;
import de.studienplaner.service.Aufwandsrechnung.Stufenzeile;

import java.math.BigDecimal;
import java.util.List;

/**
 * Alle Texte des Blocks "Aufwand" im Modul-Panel an einer Stelle. Der Block beantwortet nur eine Frage: "Wie viele Stunden muss ich
 * für dieses Modul allein lernen?" Einfache Wörter, Zahlen mit Stunden als "h"; die Beispielzahlen kommen aus der
 * {@link Aufwandsrechnung}, hier wird nichts gerechnet.
 */
public final class AufwandText {

    public static final String BLOCK = "Aufwand";
    public static final String UNTERZEILE = "Zeit zum Lernen, je nach Tempo";
    public static final String UNTERZEILE_EIGENER = "Zeit zum Lernen";
    public static final String STANDARD = "Standard";
    public static final String PRAESENZ = "Dazu: Vorlesung und Übung";
    public static final String EIGENER_WERT = "Dein Wert";

    public static final String TIPP_EIGENER_WERT = "Dein eigener Lernaufwand. Er ersetzt die Rechnung der App.";

    public static final String LINK_RECHNEN = "Wie wird das gerechnet ›";
    public static final String RECHNEN_EIGENER = "Du hast einen eigenen Wert eingetragen. Er ersetzt die Rechnung.";

    private AufwandText() {
    }

    /** Der Tooltip an der Marke "geschätzt". */
    public static String tippGeschaetzt() {
        return "Geschätzt: Im Modul fehlt die Zeit in Vorlesung und Übung. Die App nimmt " + Leistungseinheit.name()
                + " × 28 ÷ 3 Stunden.";
    }

    /** Der Satz im Popover, wenn die Zeit in Vorlesung und Übung geschätzt ist. */
    public static String rechnenGeschaetzt() {
        return "Die Zeit in Vorlesung und Übung ist geschätzt (" + Leistungseinheit.name()
                + " × 28 ÷ 3 Stunden), weil sie im Modul fehlt.";
    }

    /** "Rookie", "Boss · Standard", "Nerd". */
    public static String stufeName(Lernstufe stufe) {
        return stufe == Lernstufe.STANDARD ? stufe.getAnzeigename() + " · " + STANDARD : stufe.getAnzeigename();
    }

    /** Der Tooltip der Stufe: "Rookie: entspannt, 20 Stunden pro LP." usw. */
    public static String stufeTooltip(Lernstufe stufe) {
        String beschreibung = switch (stufe) {
            case ROOKIE -> "entspannt, " + stufe.getStundenProCp() + " Stunden pro " + Leistungseinheit.name() + ".";
            case BOSS -> "normal, " + stufe.getStundenProCp() + " Stunden pro " + Leistungseinheit.name() + ". Das ist der Standard.";
            case NERD -> "gründlich, " + stufe.getStundenProCp() + " Stunden pro " + Leistungseinheit.name() + ".";
        };
        return stufe.getAnzeigename() + ": " + beschreibung;
    }

    /** Ganze Stunden, HALF_UP gerundet: "94 h". */
    public static String stunden(BigDecimal stunden) {
        return Aufwandsrechnung.ganzeStunden(stunden) + " h";
    }

    /** Stunden mit Komma ohne überflüssige Nullen: "75 h", "37,5 h". */
    public static String stundenGenau(BigDecimal stunden) {
        return ModulFeldText.zahl(stunden) + " h";
    }

    /** Wert der Zeile "Dein Wert": "15 h". */
    public static String eigenerWert(Aufwand a) {
        return a.eigenerLernaufwand() + " h";
    }

    /**
     * Die Sätze im Popover "Wie wird das gerechnet": allgemeine Regel, Rechnung mit den Zahlen dieses Moduls (Standard-Stufe) und,
     * wenn die Zeit in Vorlesung und Übung fehlt, der Hinweis auf die Schätzung. Mit eigenem Wert nur der Satz dazu.
     */
    public static List<String> rechnenSaetze(Aufwand a) {
        if (a.eigenerLernaufwand() != null) {
            return List.of(RECHNEN_EIGENER);
        }
        Stufenzeile standard = a.stufen().stream().filter(s -> s.stufe() == Lernstufe.STANDARD).findFirst().orElseThrow();
        List<String> saetze = new java.util.ArrayList<>();
        saetze.add("Pro " + Leistungseinheit.name() + " planst du " + Lernstufe.ROOKIE.getStundenProCp() + " Stunden (" + Lernstufe.ROOKIE.getAnzeigename()
                + "), " + Lernstufe.BOSS.getStundenProCp() + " Stunden (" + Lernstufe.BOSS.getAnzeigename() + ") oder "
                + Lernstufe.NERD.getStundenProCp() + " Stunden (" + Lernstufe.NERD.getAnzeigename() + ") ein. "
                + "Davon geht die Zeit in Vorlesung und Übung ab, den Rest lernst du allein.");
        saetze.add("Bei diesem Modul: " + a.creditPoints() + " " + Leistungseinheit.name() + " × " + Lernstufe.STANDARD.getStundenProCp() + " h = "
                + stunden(standard.gesamt()) + ", minus " + stunden(a.praesenz()) + " Vorlesung und Übung = "
                + stunden(standard.lernaufwand()) + ".");
        if (a.praesenzGeschaetzt()) {
            saetze.add(rechnenGeschaetzt());
        }
        return saetze;
    }
}
