package de.studienplaner.service;

import de.studienplaner.service.Aufwandsrechnung.Aufwand;

import java.math.BigDecimal;

/** Alle Texte des Blocks "Aufwand" im Modul-Panel an einer Stelle (Zahlen mit Komma, Stunden als "h"). */
public final class AufwandText {

    public static final String BLOCK = "Aufwand";
    public static final String SPALTE_GESAMT = "Gesamt";
    public static final String SPALTE_LERNAUFWAND = "Lernaufwand";
    public static final String STANDARD = "Standard";
    public static final String PRAESENZ = "Präsenz";
    public static final String UEBUNGEN = "davon Übungen";
    public static final String HANDBUCH = "Handbuch";
    public static final String EIGENER_WERT = "Eigener Wert";
    public static final String ENTSPRICHT_NERD = "entspricht Nerd";
    public static final String ERSETZT_RECHNUNG = "ersetzt die Rechnung";

    public static final String TIPP_GESAMT = "Gesamtaufwand: CP mal Stunden pro CP der Stufe.";
    public static final String TIPP_LERNAUFWAND = "Lernaufwand: Zeit, die du allein lernen musst. Gesamtaufwand minus Präsenz.";
    public static final String TIPP_PRAESENZ = "Präsenz: Zeit in Vorlesung und Übung vor Ort.";
    public static final String TIPP_GESCHAETZT = "Geschätzt: Im Modul steht keine Präsenz. Die App nimmt CP mal 28 durch 3.";
    public static final String TIPP_UEBUNGEN = "Zeit für Übungen. Sie steckt schon im Lernaufwand und wird nicht dazugerechnet.";
    public static final String TIPP_HANDBUCH = "Selbststudium laut Modulhandbuch, nur zum Vergleich.";
    public static final String TIPP_EIGENER_WERT = "Dein eigener Lernaufwand. Er ersetzt die Rechnung der App.";

    private AufwandText() {
    }

    /** "Rookie", "Boss · Standard", "Nerd". */
    public static String stufeName(Lernstufe stufe) {
        return stufe == Lernstufe.STANDARD ? stufe.getAnzeigename() + " · " + STANDARD : stufe.getAnzeigename();
    }

    /** Die kurze Erklärung der Stufe (Tooltip). */
    public static String stufeTooltip(Lernstufe stufe) {
        return switch (stufe) {
            case ROOKIE -> "Rookie: 20 Stunden pro CP. Für Stoff, der dir leichtfällt.";
            case BOSS -> "Boss: 25 Stunden pro CP. Der Standard.";
            case NERD -> "Nerd: 30 Stunden pro CP. Für gründliches Lernen.";
        };
    }

    /** Ganze Stunden, HALF_UP gerundet: "94 h". */
    public static String stunden(BigDecimal stunden) {
        return Aufwandsrechnung.ganzeStunden(stunden) + " h";
    }

    /** Stunden mit Komma ohne überflüssige Nullen: "75 h", "37,5 h". */
    public static String stundenGenau(BigDecimal stunden) {
        return ModulFeldText.zahl(stunden) + " h";
    }

    /** Der Wert der Zeile "davon Übungen": "75 h (3 CP, nur Info)". */
    public static String uebungenWert(Aufwand a) {
        return stundenGenau(a.uebungsStunden()) + " (" + ModulFeldText.zahl(a.uebungsCp()) + " CP, nur Info)";
    }

    /** Der Wert der Zeile "Handbuch": "124 h Selbststudium (entspricht Nerd)". */
    public static String handbuchWert(Aufwand a) {
        return a.handbuchStunden() + " h Selbststudium" + (a.entsprichtNerd() ? " (" + ENTSPRICHT_NERD + ")" : "");
    }

    /** Der Wert der Zeile "Eigener Wert": "90 h (ersetzt die Rechnung)". */
    public static String eigenerWert(Aufwand a) {
        return a.eigenerLernaufwand() + " h (" + ERSETZT_RECHNUNG + ")";
    }
}
