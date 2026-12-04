package de.studienplaner.service;

import java.math.BigDecimal;

/** Phase 2 (Gruppe A): alle Texte von Lern-Serie, Erfolgen, Wochenrückblick und nächstem Schritt. Texte mit Zahlen sind Methoden. */
public final class MotivationText {

    private MotivationText() {
    }

    // ---------- Lern-Serie

    public static String serie(int tage) {
        return Sprache.englisch() ? "🔥 " + tage + "-day study streak" : "🔥 " + tage + (tage == 1 ? " Tag" : " Tage") + " Lern-Serie";
    }

    public static String serieTooltip(int rekord, boolean heuteErfuellt) {
        return Sprache.englisch()
                ? "Days in a row with a completed study session or at least " + LernSerie.MIN_MINUTEN + " minutes of study time. Record: "
                + rekord + (rekord == 1 ? " day." : " days.") + (heuteErfuellt ? "" : " Study today to keep the streak going.")
                : "Tage in Folge mit einer erledigten Lerneinheit oder mindestens " + LernSerie.MIN_MINUTEN + " Minuten Lernzeit. Rekord: "
                + rekord + (rekord == 1 ? " Tag." : " Tage.") + (heuteErfuellt ? "" : " Lerne heute, damit die Serie weiterläuft.");
    }

    // ---------- Erfolge

    public static final String ERFOLGE = Sprache.t("Achievements", "Achievements");

    public static String erfolgTitel(Erfolge.Erfolg e) {
        int z = e.ziel;
        if (Sprache.englisch()) {
            return switch (e.groesse) {
                case KLAUSUREN -> z == 1 ? "First exam passed" : z + " exams passed";
                case LP -> z == 100 ? "Degree completed" : z + "% done";
                case EINSER -> "Grade 1.3 or better";
                case SEMESTER_OHNE_FEHLVERSUCH -> "Semester without a failed attempt";
                case LERNEINHEITEN -> "First study session";
                case LERN_MINUTEN -> z / 60 + " hours studied";
                case SERIE, SERIE_REKORD -> z + " days in a row";
                case LERN_WOCHEN -> "Week with 10 hours of study";
                case ABGEHAKT -> "Checked off " + z + " times";
                case EINSAETZE -> z == 1 ? "First shift" : z + " shifts";
                case ARBEIT_MINUTEN -> z / 60 + " hours worked";
                case ARBEIT_MONATE -> "Month with 40 hours of work";
                case BUCHUNGEN -> z == 1 ? "First entry" : z + " entries";
                case BUDGET_MONATE -> z == 1 ? "Month within budget" : z + " months within budget";
                case PLUS_MONATE -> z == 1 ? "Month in the black" : z + " months in the black";
                case TRAININGSTAGE -> z == 1 ? "First workout" : z + " workout days";
                case LAUF_KM -> z + " km run";
                case GUTE_NAECHTE -> z + " nights with 7 hours of sleep";
                case WIEGEN -> "Weighed in " + z + " times";
                case HAKEN_TAGE -> z + " days with checkmarks";
                case GEWOHNHEIT_SERIE -> z + " days of habit in a row";
                case ZIELE_ERREICHT -> z == 1 ? "First goal reached" : z + " goals reached";
                case REFLEXION_TAGE -> z + " days reflected";
                case ERSTE_SCHRITTE -> "First steps done";
            };
        }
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
        if (Sprache.englisch()) {
            return switch (g) {
                case LP -> nochLp(n);
                case LERN_MINUTEN, ARBEIT_MINUTEN -> nochStunden(n);
                case SERIE, SERIE_REKORD, GEWOHNHEIT_SERIE -> nochTage(n);
                case ABGEHAKT -> "check off " + n + " more times";
                case WIEGEN -> "weigh in " + n + " more times";
                default -> n + " more " + switch (g) {
                    case KLAUSUREN -> eins ? "exam" : "exams";
                    case EINSER -> eins ? "grade of 1.3 or better" : "grades of 1.3 or better";
                    case SEMESTER_OHNE_FEHLVERSUCH -> "semester without a failed attempt";
                    case LERNEINHEITEN -> eins ? "study session" : "study sessions";
                    case LERN_WOCHEN -> eins ? "week with 10 hours" : "weeks with 10 hours";
                    case EINSAETZE -> eins ? "shift" : "shifts";
                    case ARBEIT_MONATE -> eins ? "month with 40 hours" : "months with 40 hours";
                    case BUCHUNGEN -> eins ? "entry" : "entries";
                    case BUDGET_MONATE -> eins ? "month within budget" : "months within budget";
                    case PLUS_MONATE -> eins ? "month in the black" : "months in the black";
                    case TRAININGSTAGE -> eins ? "workout day" : "workout days";
                    case LAUF_KM -> "km";
                    case GUTE_NAECHTE -> eins ? "night with 7 hours" : "nights with 7 hours";
                    case HAKEN_TAGE -> eins ? "day with checkmark" : "days with checkmarks";
                    case ZIELE_ERREICHT -> eins ? "goal to reach" : "goals to reach";
                    case REFLEXION_TAGE -> eins ? "day to reflect" : "days to reflect";
                    case ERSTE_SCHRITTE -> eins ? "step open" : "steps open";
                    default -> "";
                };
            };
        }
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
            case BRONZE -> Sprache.t("Bronze", "Bronze");
            case SILBER -> Sprache.t("Silber", "Silver");
            case GOLD -> Sprache.t("Gold", "Gold");
            case DIAMANT -> Sprache.t("Diamant", "Diamond");
        };
    }

    public static String bereich(Erfolge.Bereich b) {
        return switch (b) {
            case STUDIUM -> Sprache.t("Studium", "Studies");
            case LERNEN -> Sprache.t("Lernen", "Learning");
            case ARBEIT -> Sprache.t("Arbeit", "Work");
            case FINANZEN -> Sprache.t("Finanzen", "Finances");
            case LIFESTYLE -> Sprache.t("Lifestyle", "Lifestyle");
            case PERSOENLICH -> Sprache.t("Persönlich", "Personal");
        };
    }

    /** Tooltip einer Karte im Album: Stufe, Bereich, Punkte und ob der Erfolg mehrfach zählt. */
    public static String erfolgTooltip(Erfolge.Erfolg e) {
        return stufe(e.stufe) + " · " + bereich(e.groesse.bereich) + " · " + e.stufe.xp + " XP"
                + (e.wiederholbar ? Sprache.t(". Zählt jedes Mal mit, die Zahl im Pokal sagt, wie oft.",
                        ". Counts every time, the number on the trophy shows how often.") : ".");
    }

    public static String mitAnzahl(String titel, int anzahl) {
        return Sprache.englisch() ? titel + " (" + anzahl + " times)" : titel + " (" + anzahl + "-mal)";
    }

    public static String erreichtAm(java.time.LocalDate tag) {
        return Sprache.t("erreicht am ", "reached on ") + datum(tag);
    }

    public static String zuerstAm(java.time.LocalDate tag) {
        return Sprache.t("zuerst am ", "first on ") + datum(tag);
    }

    // ---------- Runde 15: Account-Level

    public static String level(int level) {
        return "★ Level " + level;
    }

    public static String levelFortschritt(AccountLevel.Stand s) {
        return levelXp(s) + " · " + levelRest(s);
    }

    /** Runde 17: links unter dem Level-Balken, z. B. „60 / 700 XP“. */
    public static String levelXp(AccountLevel.Stand s) {
        return zahl(s.xpImLevel()) + " / " + zahl(s.xpFuerNaechstes()) + " XP";
    }

    /** Runde 17: rechts unter dem Level-Balken, z. B. „noch 640 XP bis Level 8“. */
    public static String levelRest(AccountLevel.Stand s) {
        int rest = s.xpFuerNaechstes() - s.xpImLevel();
        return Sprache.englisch() ? zahl(rest) + " XP to level " + (s.level() + 1) : "noch " + zahl(rest) + " XP bis Level " + (s.level() + 1);
    }

    public static String levelTooltip(AccountLevel.Stand s) {
        int rest = s.xpFuerNaechstes() - s.xpImLevel();
        return Sprache.englisch()
                ? "Your level grows with achievements (Bronze " + Erfolge.Stufe.BRONZE.xp + ", Silver " + Erfolge.Stufe.SILBER.xp + ", Gold "
                + Erfolge.Stufe.GOLD.xp + ", Diamond " + Erfolge.Stufe.DIAMANT.xp + " XP) and " + AccountLevel.XP_JE_LERNTAG
                + " XP per study day. So far " + zahl(s.xp()) + " XP, " + zahl(rest) + " XP to level "
                + (s.level() + 1) + ". The look changes every " + AccountLevel.LEVEL_JE_AUSSEHEN + " levels."
                : "Dein Level wächst mit Achievements (Bronze " + Erfolge.Stufe.BRONZE.xp + ", Silber " + Erfolge.Stufe.SILBER.xp + ", Gold "
                + Erfolge.Stufe.GOLD.xp + ", Diamant " + Erfolge.Stufe.DIAMANT.xp + " XP) und " + AccountLevel.XP_JE_LERNTAG
                + " XP je Lerntag. Bisher " + zahl(s.xp()) + " XP, noch " + zahl(rest) + " XP bis Level "
                + (s.level() + 1) + ". Alle " + AccountLevel.LEVEL_JE_AUSSEHEN + " Level ändert sich das Aussehen.";
    }

    /** Die Meldung beim Menü-Aufbau: Aufstieg und neue Erfolge in einem Satz; null = nichts zu melden. */
    public static String meldung(java.util.List<String> neueErfolge, Integer neuesLevel) {
        String aufstieg = neuesLevel == null ? null
                : Sprache.englisch() ? "Level up: You are now level " + neuesLevel + "!" : "Level-Aufstieg: Du bist jetzt Level " + neuesLevel + "!";
        if (neueErfolge.isEmpty()) {
            return aufstieg;
        }
        return aufstieg == null ? neueErfolge(neueErfolge) : aufstieg + " " + neueErfolge(neueErfolge);
    }

    private static String zahl(int n) {
        return String.format(Sprache.locale(), "%,d", n);
    }

    // ---------- Album auf der Profilseite

    public static final String FILTER_ALLE = Sprache.t("Alle", "All");
    public static final String FILTER_ERREICHT = Sprache.t("Erreicht", "Reached");
    public static final String FILTER_OFFEN = Sprache.t("Offen", "Open");
    public static final String ZURUECK = "‹"; // bleibt deutsch: Pfeilzeichen ohne Sprache
    public static final String WEITER = "›"; // bleibt deutsch: Pfeilzeichen ohne Sprache
    public static final String ZURUECK_NAME = Sprache.t("Vorherige Seite", "Previous page");
    public static final String WEITER_NAME = Sprache.t("Nächste Seite", "Next page");
    public static final String LEER_ERREICHT = Sprache.t("Noch kein Achievement erreicht. Leg los!", "No achievement reached yet. Get started!");
    public static final String LEER_OFFEN = Sprache.t("Alle Achievements erreicht. Stark!", "All achievements reached. Great!");

    public static String seite(int seite, int seiten) {
        return Sprache.englisch() ? "Page " + seite + " of " + seiten : "Seite " + seite + " von " + seiten;
    }

    public static String erreichtVon(int erreicht, int alle) {
        return Sprache.englisch() ? erreicht + " of " + alle + " reached" : erreicht + " von " + alle + " erreicht";
    }

    private static String datum(java.time.LocalDate tag) {
        return tag.format(java.time.format.DateTimeFormatter.ofPattern(Sprache.t("dd.MM.yyyy", "dd/MM/yyyy")));
    }

    public static String nochLp(int lp) {
        return Sprache.englisch() ? Math.max(1, lp) + " more " + Leistungseinheit.name() : "noch " + Math.max(1, lp) + " " + Leistungseinheit.name();
    }

    public static String nochStunden(int minuten) {
        return Sprache.t("noch ", "") + ArbeitRechnung.stundenText(Math.max(1, minuten)) + Sprache.t("", " more");
    }

    public static String nochTage(int tage) {
        return Sprache.englisch() ? Math.max(1, tage) + (tage <= 1 ? " more day" : " more days")
                : "noch " + Math.max(1, tage) + (tage <= 1 ? " Tag" : " Tage");
    }

    /** Die Meldung beim Menü-Aufbau: ein neuer Erfolg mit Namen, mehrere mit Anzahl. */
    public static String neueErfolge(java.util.List<String> titel) {
        return Sprache.englisch()
                ? titel.size() == 1 ? "New achievement: " + titel.get(0) + ". All achievements are under View profile."
                : titel.size() + " new achievements. All achievements are under View profile."
                : titel.size() == 1 ? "Neues Achievement: " + titel.get(0) + ". Alle Achievements stehen unter Profil ansehen."
                : titel.size() + " neue Achievements. Alle Achievements stehen unter Profil ansehen.";
    }

    // ---------- Wochenrückblick

    public static final String WOCHE_TITEL = Sprache.t("Deine Woche", "Your week");
    public static final String SCHLIESSEN = Sprache.t("Schließen", "Close");
    public static final String LERNZEIT = Sprache.t("Gelernt", "Studied");
    public static final String ERLEDIGT = Sprache.t("Erledigt", "Done");
    public static final String ARBEIT = Sprache.t("Gearbeitet", "Worked");
    public static final String AUSGABEN = Sprache.t("Ausgaben", "Expenses");

    public static String wocheUntertitel(java.time.LocalDate von, java.time.LocalDate bis) {
        return Sprache.englisch() ? "Last week, " + datum(von) + " to " + datum(bis) + ", compared with the week before."
                : "Letzte Woche, " + datum(von) + " bis " + datum(bis) + ", im Vergleich zur Woche davor.";
    }

    public static String erledigt(int anzahl) {
        return Sprache.englisch() ? anzahl + (anzahl == 1 ? " task or study session" : " tasks and study sessions")
                : anzahl + (anzahl == 1 ? " Aufgabe oder Lerneinheit" : " Aufgaben und Lerneinheiten");
    }

    public static String ausgaben(BigDecimal ausgaben, BigDecimal budget) {
        return ArbeitRechnung.geld(ausgaben) + (budget == null || budget.signum() <= 0 ? ""
                : Sprache.t(" von ", " of ") + ArbeitRechnung.geld(budget) + Sprache.t(" Budget", " budget"));
    }

    /** „▲ 2,50 h mehr als in der Vorwoche“; der Unterschied ist schon als Text gebaut. */
    public static String vergleich(int vorzeichen, String unterschied) {
        if (Sprache.englisch()) {
            return vorzeichen == 0 ? "= same as the previous week"
                    : (vorzeichen > 0 ? "▲ " : "▼ ") + unterschied + (vorzeichen > 0 ? " more" : " less") + " than the previous week";
        }
        return vorzeichen == 0 ? "= wie in der Vorwoche"
                : (vorzeichen > 0 ? "▲ " : "▼ ") + unterschied + (vorzeichen > 0 ? " mehr" : " weniger") + " als in der Vorwoche";
    }

    // ---------- Nächster Schritt

    public static final String ALLES_ERLEDIGT = Sprache.t("Alles erledigt 🎉", "All done 🎉");
    public static final String SCHRITT_TITEL = Sprache.t("Nächster Schritt", "Next step");
    public static final String SCHRITT_TOOLTIP = Sprache.t("Dein nächster Schritt: das Wichtigste, was gerade offen ist. Klick führt hin.",
            "Your next step: the most important thing that is open right now. Click to go there.");

    public static String ueberfaellig(int anzahl) {
        return Sprache.englisch() ? "▶ " + anzahl + (anzahl == 1 ? " study session is overdue" : " study sessions are overdue")
                : "▶ " + anzahl + (anzahl == 1 ? " Lerneinheit ist überfällig" : " Lerneinheiten sind überfällig");
    }

    public static String klausurOhnePlan(String modul, int tage) {
        return Sprache.englisch()
                ? "▶ " + modul + (tage == 0 ? " today" : tage == 1 ? " tomorrow" : " in " + tage + " days") + ": create study plan"
                : "▶ " + modul + (tage == 0 ? " heute" : tage == 1 ? " morgen" : " in " + tage + " Tagen") + ": Lernplan anlegen";
    }

    public static String einsaetzeOhneStatus(int anzahl) {
        return Sprache.englisch()
                ? "▶ " + (anzahl == 1 ? "Shift from yesterday: set status" : anzahl + " shifts from yesterday: set status")
                : "▶ " + (anzahl == 1 ? "Einsatz von gestern: Status setzen" : anzahl + " Einsätze von gestern: Status setzen");
    }

    public static String lohnOffen(int anzahl) {
        return Sprache.englisch()
                ? "▶ " + (anzahl == 1 ? "Pay still open" : "Pay still open " + anzahl + " times")
                : "▶ " + (anzahl == 1 ? "Lohn oder Gehalt noch offen" : anzahl + "-mal Lohn oder Gehalt noch offen");
    }
}
