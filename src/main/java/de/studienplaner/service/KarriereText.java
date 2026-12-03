package de.studienplaner.service;

import de.studienplaner.model.BewerbungStatus;

/** Runde 15: alle Texte des Bereichs Karriere (Bewerbungen, Statistik, Lebenslauf) an einer Stelle; Texte mit Zahlen sind Methoden. */
public final class KarriereText {

    public static final String BEREICH = "Bewerbungen, Fristen und dein Bewerbungsziel.";
    public static final String BEWERBUNGEN = "Bewerbungen";

    // Formular
    public static final String NEU = "Neue Bewerbung";
    public static final String BEARBEITEN = "Bewerbung bearbeiten";
    public static final String FIRMA = "Firma";
    public static final String STELLE = "Stelle";
    public static final String STATUS = "Status";
    public static final String BEWORBEN_AM = "Beworben am";
    public static final String FRIST = "Frist";
    public static final String GESPRAECH = "Gespräch";
    public static final String LINK = "Link";
    public static final String NOTIZ = "Notiz";
    public static final String FIRMA_FEHLT = "Trag die Firma ein.";
    public static final String ZU_LANG = "Der Text ist zu lang.";
    public static final String UHRZEIT_OHNE_DATUM = "Die Uhrzeit braucht ein Datum.";
    public static final String GESPEICHERT = "Bewerbung gespeichert.";
    public static final String GELOESCHT = "Bewerbung gelöscht.";
    public static final String LEER = "Noch keine Bewerbung. Trag oben die erste ein.";
    public static final String SPALTE_LEER = "Keine";
    public static final String WEITER_TIPP = "In die nächste Spalte schieben.";
    public static final String BEARBEITEN_TIPP = "Bewerbung bearbeiten.";
    public static final String LOESCHEN_TIPP = "Bewerbung löschen.";
    public static final String LINK_TIPP = "Nur zum Merken, die App öffnet keine Links.";
    public static final String FRIST_TIPP = "Bis wann du dich bewerben kannst. Steht im Kalender, solange die Bewerbung auf der Merkliste steht.";
    public static final String GESPRAECH_TIPP = "Datum und Uhrzeit (optional) des Gesprächs; steht im Kalender.";

    // Bewerbungsziel
    public static final String ZIEL = "Bewerbungsziel";
    public static final String ZIEL_TIPP = "Wie viele Bewerbungen du dir pro Tag, Woche (Montag bis Sonntag) oder Monat vornimmst. Gezählt wird das Datum „Beworben am“.";
    public static final String ZIEL_SPEICHERN = "Ziel speichern";
    public static final String ZIEL_ENTFERNEN = "Ziel entfernen";
    public static final String ZIEL_GESPEICHERT = "Bewerbungsziel gespeichert.";
    public static final String ZIEL_ENTFERNT = "Bewerbungsziel entfernt.";
    public static final String ZIEL_LEER = "Noch kein Ziel. Wähle eine Anzahl und einen Zeitraum.";
    public static final String ZIEL_ERREICHT = "Ziel erreicht";
    public static final String OFFEN = "Offen";
    public static final String BEWORBEN = "Beworben";
    public static final String ZIEL_ENTFERNEN_FRAGE = "Bewerbungsziel entfernen?";
    public static final String SEIT_ANTWORT = "Seit Antwort";

    private KarriereText() {
    }

    public static String status(BewerbungStatus s) {
        return switch (s) {
            case MERKLISTE -> "Merkliste";
            case BEWORBEN -> "Beworben";
            case GESPRAECH -> "Gespräch";
            case ZUSAGE -> "Zusage";
            case ABSAGE -> "Absage";
        };
    }

    /** Titel der vierten Spalte (Zusage und Absage). */
    public static final String ERGEBNIS = "Zusage/Absage";

    /** Zeitraum in der Auswahl („pro Woche“). */
    public static String proZeitraum(KarriereRegeln.Zeitraum z) {
        return switch (z) {
            case TAG -> "pro Tag";
            case WOCHE -> "pro Woche";
            case MONAT -> "pro Monat";
        };
    }

    /** „3 von 5 diese Woche“. */
    public static String zielStand(KarriereRegeln.Fortschritt f) {
        String wann = switch (f.ziel().zeitraum()) {
            case TAG -> "heute";
            case WOCHE -> "diese Woche";
            case MONAT -> "diesen Monat";
        };
        return f.gezaehlt() + " von " + f.ziel().anzahl() + " " + wann;
    }

    public static String prozentWert(Integer p) {
        return p == null ? "–" : p + " %";
    }

    /** Kennzahl „Seit Antwort“. */
    public static String tage(Integer tage) {
        return tage == null ? "–" : tage == 1 ? "1 Tag" : tage + " Tage";
    }

    /** Zusatz unter „Gespräch“ (null = noch keine Bewerbung). */
    public static String quoteGespraech(Integer p) {
        return p == null ? "" : p + " % der Bewerbungen";
    }

    /** Zusatz unter „Zusage“ (null = noch kein Gespräch). */
    public static String quoteZusage(Integer p) {
        return p == null ? "" : p + " % der Gespräche";
    }

    /** Titel im Kalender. */
    public static String kalenderFrist(String firma) {
        return "Bewerbungsfrist " + firma;
    }

    public static String kalenderGespraech(String firma) {
        return "Gespräch " + firma;
    }

    /** Nächster Schritt im Menü: eine Bewerbungsfrist in höchstens drei Tagen. */
    public static String fristBald(String firma, int tage) {
        return "Bewerbung bei " + firma + (tage == 0 ? ": Frist heute" : tage == 1 ? ": Frist morgen" : ": Frist in " + tage + " Tagen");
    }

    /** Nächster Schritt im Menü: das Bewerbungsziel ist im laufenden Zeitraum noch nicht erreicht. */
    public static String zielRest(int rest, KarriereRegeln.Zeitraum zeitraum) {
        return "Noch " + rest + (rest == 1 ? " Bewerbung " : " Bewerbungen ")
                + switch (zeitraum) { case TAG -> "heute"; case WOCHE -> "diese Woche"; case MONAT -> "diesen Monat"; };
    }

    public static final String TITEL = "Karriere";
    public static final String BEWORBEN_TIPP = "Leer = heute, sobald die Bewerbung nicht mehr auf der Merkliste steht.";

    public static String loeschenFrage(String firma) {
        return "Bewerbung bei „" + firma + "“ löschen?";
    }

    public static String hoechstens(int zeichen) {
        return "Höchstens " + zeichen + " Zeichen.";
    }
}
