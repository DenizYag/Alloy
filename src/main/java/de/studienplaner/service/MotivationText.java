package de.studienplaner.service;

import java.math.BigDecimal;

/** Phase 2 (Gruppe A): alle Texte von Lern-Serie, Erfolgen, Wochenrückblick und nächstem Schritt. Texte mit Zahlen sind Methoden. */
public final class MotivationText {

    private MotivationText() {
    }

    // ---------- Lern-Serie

    public static String serie(int tage) {
        return "🔥 " + tage + (tage == 1 ? " Tag" : " Tage") + " Lern-Serie";
    }

    public static String serieTooltip(int rekord, boolean heuteErfuellt) {
        return "Tage in Folge mit einer erledigten Lerneinheit oder mindestens " + LernSerie.MIN_MINUTEN + " Minuten Lernzeit. Rekord: "
                + rekord + (rekord == 1 ? " Tag." : " Tage.") + (heuteErfuellt ? "" : " Lerne heute, damit die Serie weiterläuft.");
    }

    // ---------- Erfolge

    public static final String ERFOLGE = "Achievements";

    public static String erfolgTitel(Erfolge.Erfolg e) {
        int z = e.ziel;
        return switch (e.groesse) {
            case KLAUSUREN -> z == 1 ? "Erste Klausur bestanden" : z + " Klausuren bestanden";
            case LP -> z == 100 ? "Studium geschafft" : z + " % geschafft";
            case EINSER -> "Note bis 1,3";
            case SEMESTER_OHNE_FEHLVERSUCH -> "Semester ohne Fehlversuch";
            case LERNEINHEITEN -> "Erste Lerneinheit";
            case LERN_MINUTEN -> z / 60 + " Stunden gelernt";
            case SERIE, SERIE_REKORD -> z + " Tage in Folge";
            case LERN_WOCHEN -> "Woche mit 10 Stunden Lernzeit";
            case ABGEHAKT -> z + "-mal abgehakt";
            case EINSAETZE -> z == 1 ? "Erster Einsatz" : z + " Einsätze";
            case ARBEIT_MINUTEN -> z / 60 + " Stunden gearbeitet";
            case ARBEIT_MONATE -> "Monat mit 40 Stunden Arbeit";
            case BUCHUNGEN -> z == 1 ? "Erste Buchung" : z + " Buchungen";
            case BUDGET_MONATE -> z == 1 ? "Monat im Budget" : z + " Monate im Budget";
            case PLUS_MONATE -> z == 1 ? "Monat im Plus" : z + " Monate im Plus";
            case TRAININGSTAGE -> z == 1 ? "Erstes Training" : z + " Trainingstage";
            case LAUF_KM -> z + " km gelaufen";
            case GUTE_NAECHTE -> z + " Nächte mit 7 Stunden Schlaf";
            case WIEGEN -> z + "-mal gewogen";
            case HAKEN_TAGE -> z + " Tage mit Haken";
            case GEWOHNHEIT_SERIE -> z + " Tage Habit in Folge";
            case ZIELE_ERREICHT -> z == 1 ? "Erstes Ziel erreicht" : z + " Ziele erreicht";
            case REFLEXION_TAGE -> z + " Tage reflektiert";
            case ERSTE_SCHRITTE -> "Erste Schritte geschafft";
        };
    }

    /** Was noch fehlt, in der Einheit der Größe („noch 3 Klausuren“). */
    public static String noch(Erfolge.Groesse g, int fehlend) {
        int n = Math.max(1, fehlend);
        boolean eins = n == 1;
        return switch (g) {
            case LP -> nochLp(n);
            case LERN_MINUTEN, ARBEIT_MINUTEN -> nochStunden(n);
            case SERIE, SERIE_REKORD, GEWOHNHEIT_SERIE -> nochTage(n);
            case ABGEHAKT -> "noch " + n + "-mal abhaken";
            case WIEGEN -> "noch " + n + "-mal wiegen";
            default -> "noch " + n + " " + switch (g) {
                case KLAUSUREN -> eins ? "Klausur" : "Klausuren";
                case EINSER -> eins ? "Note bis 1,3" : "Noten bis 1,3";
                case SEMESTER_OHNE_FEHLVERSUCH -> "Semester ohne Fehlversuch";
                case LERNEINHEITEN -> eins ? "Lerneinheit" : "Lerneinheiten";
                case LERN_WOCHEN -> eins ? "Woche mit 10 Stunden" : "Wochen mit 10 Stunden";
                case EINSAETZE -> eins ? "Einsatz" : "Einsätze";
                case ARBEIT_MONATE -> eins ? "Monat mit 40 Stunden" : "Monate mit 40 Stunden";
                case BUCHUNGEN -> eins ? "Buchung" : "Buchungen";
                case BUDGET_MONATE -> eins ? "Monat im Budget" : "Monate im Budget";
                case PLUS_MONATE -> eins ? "Monat im Plus" : "Monate im Plus";
                case TRAININGSTAGE -> eins ? "Trainingstag" : "Trainingstage";
                case LAUF_KM -> "km";
                case GUTE_NAECHTE -> eins ? "Nacht mit 7 Stunden" : "Nächte mit 7 Stunden";
                case HAKEN_TAGE -> eins ? "Tag mit Haken" : "Tage mit Haken";
                case ZIELE_ERREICHT -> eins ? "Ziel erreichen" : "Ziele erreichen";
                case REFLEXION_TAGE -> eins ? "Tag reflektieren" : "Tage reflektieren";
                case ERSTE_SCHRITTE -> eins ? "Schritt offen" : "Schritte offen";
                default -> "";
            };
        };
    }

    public static String stufe(Erfolge.Stufe s) {
        return switch (s) {
            case BRONZE -> "Bronze";
            case SILBER -> "Silber";
            case GOLD -> "Gold";
            case DIAMANT -> "Diamant";
        };
    }

    public static String bereich(Erfolge.Bereich b) {
        return switch (b) {
            case STUDIUM -> "Studium";
            case LERNEN -> "Lernen";
            case ARBEIT -> "Arbeit";
            case FINANZEN -> "Finanzen";
            case LIFESTYLE -> "Lifestyle";
            case PERSOENLICH -> "Persönlich";
        };
    }

    /** Tooltip einer Karte im Album: Stufe, Bereich, Punkte und ob der Erfolg mehrfach zählt. */
    public static String erfolgTooltip(Erfolge.Erfolg e) {
        return stufe(e.stufe) + " · " + bereich(e.groesse.bereich) + " · " + e.stufe.xp + " XP"
                + (e.wiederholbar ? ". Zählt jedes Mal mit, die Zahl im Pokal sagt, wie oft." : ".");
    }

    public static String mitAnzahl(String titel, int anzahl) {
        return titel + " (" + anzahl + "-mal)";
    }

    public static String erreichtAm(java.time.LocalDate tag) {
        return "erreicht am " + datum(tag);
    }

    public static String zuerstAm(java.time.LocalDate tag) {
        return "zuerst am " + datum(tag);
    }

    // ---------- Runde 15: Account-Level

    public static String level(int level) {
        return "★ Level " + level;
    }

    public static String levelFortschritt(AccountLevel.Stand s) {
        return zahl(s.xpImLevel()) + " / " + zahl(s.xpFuerNaechstes()) + " XP · noch " + zahl(s.xpFuerNaechstes() - s.xpImLevel())
                + " XP bis Level " + (s.level() + 1);
    }

    public static String levelTooltip(AccountLevel.Stand s) {
        return "Dein Level wächst mit Achievements (Bronze " + Erfolge.Stufe.BRONZE.xp + ", Silber " + Erfolge.Stufe.SILBER.xp + ", Gold "
                + Erfolge.Stufe.GOLD.xp + ", Diamant " + Erfolge.Stufe.DIAMANT.xp + " XP) und " + AccountLevel.XP_JE_LERNTAG
                + " XP je Lerntag. Bisher " + zahl(s.xp()) + " XP, noch " + zahl(s.xpFuerNaechstes() - s.xpImLevel()) + " XP bis Level "
                + (s.level() + 1) + ". Alle " + AccountLevel.LEVEL_JE_AUSSEHEN + " Level ändert sich das Aussehen.";
    }

    /** Die Meldung beim Menü-Aufbau: Aufstieg und neue Erfolge in einem Satz; null = nichts zu melden. */
    public static String meldung(java.util.List<String> neueErfolge, Integer neuesLevel) {
        String aufstieg = neuesLevel == null ? null : "Level-Aufstieg: Du bist jetzt Level " + neuesLevel + "!";
        if (neueErfolge.isEmpty()) {
            return aufstieg;
        }
        return aufstieg == null ? neueErfolge(neueErfolge) : aufstieg + " " + neueErfolge(neueErfolge);
    }

    private static String zahl(int n) {
        return String.format(java.util.Locale.GERMANY, "%,d", n);
    }

    // ---------- Album auf der Profilseite

    public static final String FILTER_ALLE = "Alle";
    public static final String FILTER_ERREICHT = "Erreicht";
    public static final String FILTER_OFFEN = "Offen";
    public static final String ZURUECK = "‹";
    public static final String WEITER = "›";
    public static final String ZURUECK_NAME = "Vorherige Seite";
    public static final String WEITER_NAME = "Nächste Seite";
    public static final String LEER_ERREICHT = "Noch kein Achievement erreicht. Leg los!";
    public static final String LEER_OFFEN = "Alle Achievements erreicht. Stark!";

    public static String seite(int seite, int seiten) {
        return "Seite " + seite + " von " + seiten;
    }

    public static String erreichtVon(int erreicht, int alle) {
        return erreicht + " von " + alle + " erreicht";
    }

    private static String datum(java.time.LocalDate tag) {
        return tag.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }

    public static String nochLp(int lp) {
        return "noch " + Math.max(1, lp) + " " + Leistungseinheit.name();
    }

    public static String nochStunden(int minuten) {
        return "noch " + ArbeitRechnung.stundenText(Math.max(1, minuten));
    }

    public static String nochTage(int tage) {
        return "noch " + Math.max(1, tage) + (tage <= 1 ? " Tag" : " Tage");
    }

    /** Die Meldung beim Menü-Aufbau: ein neuer Erfolg mit Namen, mehrere mit Anzahl. */
    public static String neueErfolge(java.util.List<String> titel) {
        return titel.size() == 1 ? "Neues Achievement: " + titel.get(0) + ". Alle Achievements stehen unter Profil ansehen."
                : titel.size() + " neue Achievements. Alle Achievements stehen unter Profil ansehen.";
    }

    // ---------- Wochenrückblick

    public static final String WOCHE_TITEL = "Deine Woche";
    public static final String SCHLIESSEN = "Schließen";
    public static final String LERNZEIT = "Gelernt";
    public static final String ERLEDIGT = "Erledigt";
    public static final String ARBEIT = "Gearbeitet";
    public static final String AUSGABEN = "Ausgaben";

    public static String wocheUntertitel(java.time.LocalDate von, java.time.LocalDate bis) {
        return "Letzte Woche, " + datum(von) + " bis " + datum(bis) + ", im Vergleich zur Woche davor.";
    }

    public static String erledigt(int anzahl) {
        return anzahl + (anzahl == 1 ? " Aufgabe oder Lerneinheit" : " Aufgaben und Lerneinheiten");
    }

    public static String ausgaben(BigDecimal ausgaben, BigDecimal budget) {
        return ArbeitRechnung.geld(ausgaben) + (budget == null || budget.signum() <= 0 ? "" : " von " + ArbeitRechnung.geld(budget) + " Budget");
    }

    /** „▲ 2,50 h mehr als in der Vorwoche“; der Unterschied ist schon als Text gebaut. */
    public static String vergleich(int vorzeichen, String unterschied) {
        return vorzeichen == 0 ? "= wie in der Vorwoche"
                : (vorzeichen > 0 ? "▲ " : "▼ ") + unterschied + (vorzeichen > 0 ? " mehr" : " weniger") + " als in der Vorwoche";
    }

    // ---------- Nächster Schritt

    public static final String ALLES_ERLEDIGT = "Alles erledigt 🎉";
    public static final String SCHRITT_TITEL = "Nächster Schritt";
    public static final String SCHRITT_TOOLTIP = "Dein nächster Schritt: das Wichtigste, was gerade offen ist. Klick führt hin.";

    public static String ueberfaellig(int anzahl) {
        return "▶ " + anzahl + (anzahl == 1 ? " Lerneinheit ist überfällig" : " Lerneinheiten sind überfällig");
    }

    public static String klausurOhnePlan(String modul, int tage) {
        return "▶ " + modul + (tage == 0 ? " heute" : tage == 1 ? " morgen" : " in " + tage + " Tagen") + ": Lernplan anlegen";
    }

    public static String einsaetzeOhneStatus(int anzahl) {
        return "▶ " + (anzahl == 1 ? "Einsatz von gestern: Status setzen" : anzahl + " Einsätze von gestern: Status setzen");
    }

    public static String lohnOffen(int anzahl) {
        return "▶ " + (anzahl == 1 ? "Lohn oder Gehalt noch offen" : anzahl + "-mal Lohn oder Gehalt noch offen");
    }
}
