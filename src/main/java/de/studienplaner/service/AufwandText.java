package de.studienplaner.service;

import de.studienplaner.service.Aufwandsrechnung.Aufwand;

import java.math.BigDecimal;
import java.util.List;

/** Alle Texte des Blocks "Aufwand" im Modul-Panel an einer Stelle (einfache Sprache, Zahlen mit Komma, Stunden als "h"). */
public final class AufwandText {

    public static final String BLOCK = "Aufwand";
    public static final String EINLEITUNG = "So viele Stunden solltest du für dieses Modul einplanen.";
    public static final String SPALTE_TEMPO = "Lerntempo";
    public static final String SPALTE_GESAMT = "Gesamt";
    public static final String SPALTE_ALLEIN = "Davon allein lernen";
    public static final String STANDARD = "Standard";
    public static final String PRAESENZ = "Zeit vor Ort (Vorlesung, Übung)";
    public static final String UEBUNGEN = "Übungen";
    public static final String HANDBUCH = "Laut Modulhandbuch";
    public static final String EIGENER_WERT = "Dein eigener Wert";
    public static final String EIGENER_ERSETZT = "Dein eigener Wert ersetzt die Rechnung.";
    public static final String KEIN_WERT = "–";
    public static final String ENTSPRICHT_GRUENDLICH = "entspricht Gründlich";

    public static final String TIPP_GESAMT = "Gesamt: Zeit für Vorlesung, Übung und eigenes Lernen zusammen.";
    public static final String TIPP_ALLEIN =
            "Davon allein lernen: Gesamtzeit minus die Zeit, die du in Vorlesung und Übung vor Ort bist.";
    public static final String TIPP_PRAESENZ = "Zeit vor Ort: die Stunden in Vorlesung und Übung.";
    public static final String TIPP_GESCHAETZT = "Geschätzt: Im Modul steht keine Zeit vor Ort. Die App nimmt CP mal 28 durch 3.";
    public static final String TIPP_UEBUNGEN = "Die Übungen sind im Aufwand schon enthalten. Sie werden nicht extra addiert.";
    public static final String TIPP_HANDBUCH = "Selbststudium laut Modulhandbuch, nur zum Vergleich.";
    public static final String TIPP_EIGENER_WERT = "Dein eigener Lernaufwand. Er ersetzt die Rechnung der App.";

    public static final String LINK_RECHNEN = "So wird gerechnet ›";
    public static final List<String> RECHNEN_ZEILEN = List.of(
            "Gesamt = CP × Stunden pro CP.",
            "Davon allein lernen = Gesamt minus Zeit vor Ort.",
            "Zeit vor Ort ohne Angabe: geschätzt als CP × 28 ÷ 3 Stunden.");

    private AufwandText() {
    }

    /** Das Lerntempo in einfacher Sprache: "Entspannt", "Normal", "Gründlich". */
    public static String tempo(Lernstufe stufe) {
        return switch (stufe) {
            case ROOKIE -> "Entspannt";
            case BOSS -> "Normal";
            case NERD -> "Gründlich";
        };
    }

    /** "Entspannt (Rookie) · 20 h pro CP", "Normal (Boss) · 25 h pro CP · Standard", "Gründlich (Nerd) · 30 h pro CP". */
    public static String stufeName(Lernstufe stufe) {
        String text = tempo(stufe) + " (" + stufe.getAnzeigename() + ") · " + stufe.getStundenProCp() + " h pro CP";
        return stufe == Lernstufe.STANDARD ? text + " · " + STANDARD : text;
    }

    /** Ganze Stunden, HALF_UP gerundet: "94 h". */
    public static String stunden(BigDecimal stunden) {
        return Aufwandsrechnung.ganzeStunden(stunden) + " h";
    }

    /** Stunden mit Komma ohne überflüssige Nullen: "75 h", "37,5 h". */
    public static String stundenGenau(BigDecimal stunden) {
        return ModulFeldText.zahl(stunden) + " h";
    }

    /** Wert der Zeile "Übungen": "3 CP" (keine Stundenzahl). */
    public static String uebungenWert(Aufwand a) {
        return ModulFeldText.zahl(a.uebungsCp()) + " CP";
    }

    /** Beschriftung der Zeile "Laut Modulhandbuch": mit Zusatz "(entspricht Gründlich)", wenn der Wert zur Stufe Nerd passt. */
    public static String handbuchName(Aufwand a) {
        return HANDBUCH + (a.entsprichtNerd() ? " (" + ENTSPRICHT_GRUENDLICH + ")" : "");
    }

    /** Wert der Zeile "Laut Modulhandbuch": "33 h Selbststudium". */
    public static String handbuchWert(Aufwand a) {
        return a.handbuchStunden() + " h Selbststudium";
    }

    /** Wert der Zeile "Dein eigener Wert": "15 h". */
    public static String eigenerWert(Aufwand a) {
        return a.eigenerLernaufwand() + " h";
    }
}
