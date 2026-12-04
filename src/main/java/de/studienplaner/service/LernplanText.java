package de.studienplaner.service;

/**
 * Alle Texte des Lernplaners an einer Stelle (rein, getestet; Muster {@link PrognoseText}). Einfache Wörter, ganze Sätze, keine
 * Auslassungspunkte. Die Punkte heißen über die {@link Leistungseinheit}. Lauf C1: Lerneinheit, Abhaken, Heute-Ansicht.
 */
public final class LernplanText {

    private LernplanText() {
    }

    /** Hilfetext der Art "Lerneinheit" in der Auswahl der Arten. */
    public static final String HILFE_LERNEINHEIT = Sprache.t("Eine Zeit zum Lernen für ein Modul, an einem Tag mit Uhrzeit. Du hakst sie ab, "
            + "wenn du gelernt hast.", "A time to study for a module, on a day with a time. You check it off "
            + "when you have studied.");

    // bleibt deutsch: wird als Titel der Kalendereinträge gespeichert und von BlockTitel und Tests verglichen
    public static final String NAME_VORSATZ = "Lerneinheit";
    public static final String MODUL_FEHLT = Sprache.t("Wähle ein Modul für die Lerneinheit.", "Choose a module for the study session.");
    public static final String EIN_TAG = Sprache.t("Eine Lerneinheit hat genau einen Tag.", "A study session has exactly one day.");
    public static final String DATUM = Sprache.t("Datum", "Date");
    public static final String TITEL_TIPP = Sprache.t("Leer lassen: Die Lerneinheit heißt dann „Lerneinheit“ und das Kürzel (sonst der Name) des Moduls.",
            "Leave empty: the session is then named “Lerneinheit” plus the module code (or name otherwise).");

    /** Überschriften der Heute-Ansicht: oben das Lernen, darunter alle übrigen Einträge. */
    public static final String GRUPPE_LERNEN = Sprache.t("Lerneinheiten / Übungsblätter", "Study sessions / exercise sheets");
    public static final String GRUPPE_TERMINE = Sprache.t("Termine", "Events");

    // ---- Analyse (C2a)
    public static final String DANGER_GRUND = Sprache.t("Bis zur Prüfung bleibt nicht genug Zeit.", "There is not enough time before the exam.");
    public static final String MEHR_ALS_NERD = Sprache.t("Das ist mehr als Nerd. Das ist nur ein Hinweis.", "That is more than Nerd. This is only a hint.");
    public static final String WARN_OHNE_TERMIN = Sprache.t("Für dieses Modul ist noch kein Prüfungstermin eingetragen.", "No exam date is entered for this module yet.");
    public static String warnOhneLp() {
        return Leistungseinheit.text(Sprache.t("Für dieses Modul sind keine {LP} eingetragen. Ohne {LP} kann nichts geplant werden.",
                "No {LP} are entered for this module. Nothing can be planned without {LP}."));
    }
    public static final String OHNE_KLAUSUR_HINWEIS = Sprache.t("Keine Klausur: Die Zeit wird gleichmäßig bis zur Abgabe verteilt.",
            "No exam: the time is spread evenly until the deadline.");

    /** "Es fehlen 3 h bis Rookie." (Minuten werden auf ganze Stunden aufgerundet); ohne Stufe: der eigene Wert des Moduls. */
    public static String fehltBis(long minuten, Lernstufe ziel) {
        long h = (minuten + 59) / 60;
        if (Sprache.englisch()) {
            return h + " h missing to reach " + (ziel == null ? "your own value" : ziel.getAnzeigename()) + ".";
        }
        return "Es fehlen " + h + " h bis " + (ziel == null ? "zu deinem eigenen Wert" : ziel.getAnzeigename()) + ".";
    }

    // ---- Optionen (C2a), Meldungen der Plausibilität
    public static final String FENSTER_BEGINN_ZU_SPAET = Sprache.t("Der Beginn des Lernzeitfensters muss vor dem Ende liegen.",
            "The start of the study window must be before its end.");
    public static final String FENSTER_ENDE_ZU_FRUEH = Sprache.t("Das Ende des Lernzeitfensters muss nach dem Beginn liegen.",
            "The end of the study window must be after its start.");
    public static final String LIMIT_ZU_KLEIN = Sprache.t("Das Tageslimit muss mindestens 1 Stunde sein.", "The daily limit must be at least 1 hour.");
    public static final String LIMIT_VIEL = Sprache.t("Mehr als 10 Stunden Lernen pro Tag ist sehr viel. Soll das Limit wirklich so hoch sein?",
            "More than 10 hours of studying per day is a lot. Should the limit really be this high?");

    // ---- Seite Lernplaner (C2b)
    public static final String SEITE = Sprache.t("Lern-Planer", "Study planner");
    public static final String LEER = Sprache.t("Keine Lernpläne vorhanden", "No study plans yet");
    public static final String LEER_ERKLAERUNG = Sprache.t("Mit „Neuer Lernplan“ prüfst du, ob deine Zeit bis zu den Klausuren reicht.",
            "Use “New study plan” to check whether your time is enough until the exams.");
    public static final String KOPF_NAME = Sprache.t("Name", "Name");
    public static final String KOPF_SEMESTER = Sprache.t("Semester", "Semester");
    public static final String KOPF_AKTIV = Sprache.t("Status", "Status");
    public static final String KOPF_MODULE = Sprache.t("Module", "Modules");
    public static final String KOPF_FORTSCHRITT = Sprache.t("Fortschritt", "Progress");
    public static final String AKTIV_JA = Sprache.t("✓ Aktiv", "✓ Active");
    public static final String UEBERSICHT_TITEL = Sprache.t("Dein Lern-Planer", "Your study planner");
    public static final String NEU = Sprache.t("Neuer Lernplan", "New study plan");
    public static final String BEARBEITEN = Sprache.t("Bearbeiten", "Edit");
    public static final String AKTIV_SETZEN = Sprache.t("Als Hauptplan verwenden", "Use as main plan");
    public static final String AKTIV_SETZEN_TIPP = Sprache.t("Dieser Plan erscheint im Menü und in Heute.", "This plan appears in the menu and in Today.");
    public static final String LOESCHEN = Sprache.t("Löschen", "Delete");
    public static final String GRUND_AUSWAHL = Sprache.t("Wähle zuerst einen Lernplan.", "Select a study plan first.");
    public static final String STUFEN_FRAGE = Sprache.t("Was bedeutet Rookie, Boss und Nerd? ›", "What do Rookie, Boss and Nerd mean? ›");
    public static final String ZURUECK_ZUM_PLAN = Sprache.t("Zurück zum vorherigen Lernplan", "Back to the previous study plan");
    public static final String ZURUECK_ZUM_LERNPLANER = Sprache.t("Zurück zum Lern-Planer", "Back to the study planner");
    public static final String GRUND_SCHON_AKTIV = Sprache.t("Dieser Lernplan ist schon aktiv.", "This study plan is already active.");
    /** Runde 13c: die Frage ist der Titel. */
    public static String loeschenTitel(String name) {
        return Sprache.englisch() ? "Delete study plan “" + name + "”?" : "Lernplan „" + name + "“ löschen?";
    }
    public static final String LOESCHEN_JA = Sprache.t("Löschen", "Delete");
    public static final String ERFOLG_AKTIV = Sprache.t("Der Lernplan ist jetzt aktiv.", "The study plan is now active.");
    public static final String ERFOLG_GELOESCHT = Sprache.t("Der Lernplan wurde gelöscht.", "The study plan was deleted.");
    public static final String PLAN_SEMESTER = Sprache.t("Semester", "Semester");
    public static final String PLAN_STATUS = Sprache.t("Status", "Status");
    public static final String PLAN_AKTIV = Sprache.t("Aktiv", "Active");
    public static final String PLAN_NICHT_AKTIV = Sprache.t("Nicht aktiv", "Not active");
    public static final String PLAN_FORTSCHRITT = Sprache.t("Fortschritt", "Progress");
    public static final String PLAN_MODULE_KOPF = Sprache.t("Module", "Modules");
    public static final String PLAN_OHNE_MODULE = Sprache.t("In diesem Plan steht noch kein Modul.", "This plan has no module yet.");

    public static String loeschenText(int offeneEinheiten) {
        if (Sprache.englisch()) {
            return offeneEinheiten <= 0 ? "" : (offeneEinheiten == 1 ? "1 open study session" : offeneEinheiten + " open study sessions")
                    + " will leave the calendar. Completed ones stay.";
        }
        return offeneEinheiten <= 0 ? "" : (offeneEinheiten == 1 ? "1 offene Lerneinheit" : offeneEinheiten + " offene Lerneinheiten")
                + " verlassen den Kalender. Erledigte bleiben.";
    }

    /** "12 von 30 h" (Minuten werden auf ganze Stunden gerundet). */
    public static String stundenVon(int erledigtMin, int geplantMin) {
        return LernplanWochenplan.stundenZahl(erledigtMin) + Sprache.t(" von ", " of ") + LernplanWochenplan.stundenZahl(geplantMin) + " h";
    }

    /** "80 von 105 h" bis zum Ziel, darüber "105 + 15 h" (geplant plus Bonus). */
    public static String fortschrittStunden(int erledigtMin, int geplantMin, int bonusMin) {
        return bonusMin > 0 ? LernplanWochenplan.stundenZahl(geplantMin) + " + " + LernplanWochenplan.stundenZahl(bonusMin) + " h"
                : stundenVon(erledigtMin, geplantMin);
    }

    /** Der Tooltip am ?-Symbol hinter der Zahl, nur bei Bonus. */
    public static String bonusTooltip(int geplantMin, int bonusMin) {
        return Sprache.englisch() ? LernplanWochenplan.stundenZahl(geplantMin) + " h were planned. You studied " + LernplanWochenplan.stundenZahl(bonusMin)
                + " h extra."
                : LernplanWochenplan.stundenZahl(geplantMin) + " h waren im Plan. " + LernplanWochenplan.stundenZahl(bonusMin)
                + " h hast du zusätzlich gelernt.";
    }

    /** Spalte Fortschritt der Planliste: "73 %", mit Bonus "100 % + 15 h". */
    public static String planFortschritt(int prozent, int bonusMin) {
        return bonusMin > 0 ? prozent(prozent) + " + " + LernplanWochenplan.stundenZahl(bonusMin) + " h" : prozent(prozent);
    }

    /** "Ziel Nerd" in der Plan-Statistik. */
    public static String planZiel(Lernstufe ziel) {
        return Sprache.t("Ziel ", "Goal ") + ziel.getAnzeigename();
    }

    /** Nur wenn der Plan für weniger reicht als das Ziel: "Der Plan reicht nur für Boss." bzw. "Der Plan reicht noch nicht für Rookie."; sonst null. */
    public static String planReichtNur(Lernstufe ziel, Lernstufenbewertung.Stufe ist) {
        Lernstufenbewertung.Stufe gewuenscht = Lernstufenbewertung.Stufe.valueOf(ziel.name());
        if (ist.ordinal() >= gewuenscht.ordinal()) {
            return null;
        }
        boolean en = Sprache.englisch();
        return ist == Lernstufenbewertung.Stufe.ROOKIE || ist == Lernstufenbewertung.Stufe.BOSS || ist == Lernstufenbewertung.Stufe.NERD
                ? (en ? "The plan only covers " : "Der Plan reicht nur für ") + ist.name().charAt(0) + ist.name().substring(1).toLowerCase(java.util.Locale.GERMAN) + "."
                : (en ? "The plan does not cover " : "Der Plan reicht noch nicht für ") + Lernstufe.ROOKIE.getAnzeigename() + ".";
    }

    public static String prozent(int prozent) {
        return prozent + " %";
    }

    /** Beschriftung der Ist-Stufe in Tabellen und Statistik. */
    public static String stufe(Lernstufenbewertung.Stufe stufe) {
        return switch (stufe) {
            case NICHT_GEPLANT -> Sprache.t("Nicht geplant", "Not planned");
            case LUECKE -> Sprache.t("Lücke unter Rookie", "Gap below Rookie");
            case ROOKIE -> "Rookie"; // bleibt deutsch: Stufenname, in beiden Sprachen gleich
            case BOSS -> "Boss"; // bleibt deutsch: Stufenname, in beiden Sprachen gleich
            case NERD -> "Nerd"; // bleibt deutsch: Stufenname, in beiden Sprachen gleich
            case MEHR_ALS_NERD -> Sprache.t("Mehr als Nerd", "More than Nerd");
        };
    }

    // ---- Ablauf "Neuer Lernplan" (C2b)
    public static final String ABLAUF_TITEL = Sprache.t("Neuer Lernplan", "New study plan");
    public static final String ABLAUF_ERKLAERUNG = Sprache.t("Hier siehst du, ob deine Zeit bis zu den Klausuren reicht. Es wird noch nichts gespeichert.",
            "Here you see whether your time is enough until the exams. Nothing is saved yet.");
    public static final java.util.List<String> SCHRITTE = java.util.List.of(Sprache.t("Module", "Modules"), Sprache.t("Wochenplan", "Weekly plan"),
            Sprache.t("Speichern", "Save"));
    public static final String SCHRITT_GESPERRT = Sprache.t("Kommt mit dem nächsten Ausbau", "Coming in a later update");
    public static final String SPEICHERN = Sprache.t("Plan speichern", "Save plan");
    public static final String NAME_FEHLT = Sprache.t("Gib dem Lernplan einen Namen.", "Give the study plan a name.");
    public static final String SPEICHERN_TITEL = Sprache.t("Fast fertig", "Almost done");
    public static final String ERFOLG_GESPEICHERT = Sprache.t("Der Lernplan wurde gespeichert.", "The study plan was saved.");
    public static final String ERFOLG_AKTUALISIERT = Sprache.t("Der Lernplan wurde aktualisiert.", "The study plan was updated.");
    public static final String KEINE_NEUEN = Sprache.t("Es werden keine neuen Lerneinheiten angelegt.", "No new study sessions are created.");
    public static final String KONFLIKT_BEARBEITEN = Sprache.t("Bearbeiten", "Edit");
    public static final String KONFLIKT_NEU = Sprache.t("Neuen Plan anlegen", "Create new plan");
    public static final String KONFLIKT_TITEL = Sprache.t("Lernplan für dieses Semester", "Study plan for this semester");
    public static final String BEARBEITEN_HINWEIS = Sprache.t("Beim Speichern werden die offenen Lerneinheiten ab heute durch die neuen ersetzt.",
            "When saving, the open study sessions from today are replaced by the new ones.");

    public static String konfliktText(String semester) {
        return Sprache.englisch() ? "You already have a study plan for " + semester + ". Edit it?" : "Du hast schon einen Lernplan für " + semester + ". Bearbeiten?";
    }

    /**
     * Die Zusammenfassung in Schritt 3: "Es werden 84 Lerneinheiten vom 12.11. bis 20.02. im Kalender angelegt. Dein Plan: 3 Module, Ziel Boss."
     *
     * @param ziel die gemeinsame Ziel-Stufe; null = die Module haben verschiedene Ziele
     */
    public static String zusammenfassung(int einheiten, java.time.LocalDate von, java.time.LocalDate bis, int module, Lernstufe ziel) {
        boolean en = Sprache.englisch();
        java.time.format.DateTimeFormatter tag = java.time.format.DateTimeFormatter.ofPattern("dd.MM.");
        String anlegen;
        if (einheiten == 0) {
            anlegen = KEINE_NEUEN;
        } else if (einheiten == 1) {
            anlegen = en ? "1 study session is created in the calendar on " + von.format(tag) + "."
                    : "Es wird 1 Lerneinheit am " + von.format(tag) + " im Kalender angelegt.";
        } else {
            anlegen = en ? einheiten + " study sessions are created in the calendar from " + von.format(tag) + " to " + bis.format(tag) + "."
                    : "Es werden " + einheiten + " Lerneinheiten vom " + von.format(tag) + " bis " + bis.format(tag) + " im Kalender angelegt.";
        }
        if (en) {
            return anlegen + " Your plan: " + module + (module == 1 ? " module, " : " modules, ")
                    + (ziel == null ? "different goals" : "goal " + ziel.getAnzeigename()) + ".";
        }
        return anlegen + " Dein Plan: " + module + (module == 1 ? " Modul, " : " Module, ")
                + (ziel == null ? "verschiedene Ziele" : "Ziel " + ziel.getAnzeigename()) + ".";
    }

    /** Beschriftung eines Schritts: "1 Analyse", erledigt "✓ Analyse". */
    public static String schrittText(int index, boolean erledigt) {
        return (erledigt ? "✓" : String.valueOf(index + 1)) + " " + SCHRITTE.get(index);
    }

    public static final String FELD_NAME = Sprache.t("Name", "Name");
    public static final String FELD_SEMESTER = Sprache.t("Semester", "Semester");
    public static final String FELD_PLANSTART = Sprache.t("Planstart", "Plan start");
    public static final String FELD_ZIEL = Sprache.t("Ziel-Stufe", "Goal level");
    public static final String FELD_ZIEL_ALLE = Sprache.t("Ziel für alle Module", "Goal for all modules");
    public static final String PANEL_ZIEL = Sprache.t("Ziel", "Goal");
    public static final String TIPP_PLANSTART = Sprache.t("Ab diesem Tag wird geplant. Frühere Tage zählen nicht.", "Planning starts on this day. Earlier days do not count.");
    public static final String TIPP_ZIEL = Sprache.t("Diese Stufe gilt für alle Module. In der Tabelle kannst du sie je Modul ändern.",
            "This level applies to all modules. You can change it per module in the table.");
    public static final String TIPP_NAME = Sprache.t("So heißt der Lernplan später in der Liste.", "This is how the study plan is named in the list later.");
    public static final String KOPF_MODUL = Sprache.t("Modul", "Module");
    public static final String KOPF_PRUEFUNG = Sprache.t("Prüfungsdatum", "Exam date");
    public static final String KOPF_TERMIN = Sprache.t("Termin", "Date slot");
    /** Titel über der Auswahl des aktuellen Semesters im Klausur-Planer. */
    public static final String AKTUELLES_SEMESTER_AENDERN = Sprache.t("Aktuelles Semester ändern", "Change current semester");
    public static final String KOPF_ZIEL = Sprache.t("Ziel-Stufe", "Goal level");
    public static final String OHNE_MODULE = Sprache.t("Keine Module mit geplanter Prüfung", "No modules with a planned exam");
    /** Das ?-Symbol an der Ziel-Stufe: Stunden aus der Aufwandsrechnung, Einheiten aus der Einheitsdauer des Profils. */
    public static String stufenErklaerung() {
        return Sprache.englisch()
                ? "Rookie, Boss and Nerd are study rhythms. For a module with " + Lernstufe.BASIS_LP + " " + Leistungseinheit.name()
                + ": Rookie about " + Einheitsdauer.stunden(Lernstufe.ROOKIE) + ", Boss " + Einheitsdauer.stunden(Lernstufe.BOSS) + ", Nerd "
                + Einheitsdauer.stunden(Lernstufe.NERD) + ". " + Einheitsdauer.einheitenSatz()
                : "Rookie, Boss und Nerd sind Lernrhythmen. Für ein Modul mit " + Lernstufe.BASIS_LP + " " + Leistungseinheit.name()
                + ": Rookie etwa " + Einheitsdauer.stunden(Lernstufe.ROOKIE) + ", Boss " + Einheitsdauer.stunden(Lernstufe.BOSS) + ", Nerd "
                + Einheitsdauer.stunden(Lernstufe.NERD) + ". " + Einheitsdauer.einheitenSatz();
    }

    // ---- Schritt 1 "Module" (C2c)
    public static final String KOPF_STATUS = Sprache.t("Status", "Status");
    public static final String FEHLT = Sprache.t("fehlt", "missing");
    public static final String TERMIN_FEHLT_HINWEIS = Sprache.t("Trage den Termin unter Klausuren ein.", "Enter the date under Exams.");
    public static final String WEITER_GRUND = Sprache.t("Es gibt noch kein Modul mit Prüfungstermin.", "There is no module with an exam date yet.");
    /** Es gibt Module, aber keines hat einen Prüfungstermin (nur graue Zeilen). */
    public static final String KEIN_TERMIN_ANGEHAKT = Sprache.t("Es ist kein Modul mit Prüfungstermin angehakt. "
            + "Trage den Termin unter Klausurenübersicht oder im Klausur-Planer ein, oder direkt per Doppelklick auf die Zeile. ",
            "No module with an exam date is checked. "
            + "Enter the date under Exam overview or in the exam planner, or directly by double-clicking the row. ")
            + KlausurTerminText.HINWEIS_TERMINE;
    public static final String OHNE_TERMIN_TIPP = Sprache.t("Erst Prüfungstermin eintragen", "Enter an exam date first");
    public static final String TIPP_SEMESTER = Sprache.t("Für welches Semester du planst. Es zählen die Module mit Prüfung in diesem Semester.",
            "Which semester you are planning for. Modules with an exam in this semester count.");
    public static final String WOCHE_ZURUECK = Sprache.t("Vorherige Woche", "Previous week");
    public static final String WOCHE_VOR = Sprache.t("Nächste Woche", "Next week");
    public static final String WOCHE_HEUTE = Sprache.t("Heute", "Today");
    public static final String NEU_BERECHNEN = Sprache.t("Neu berechnen", "Recalculate");
    public static final String NEU_BERECHNEN_TIPP = Sprache.t("Rechnet den Wochenplan mit den aktuellen Zielen neu und bringt die Standard-Verteilung zurück.",
            "Recalculates the weekly plan with the current goals and restores the default distribution.");
    public static final String NEU_MISCHEN = Sprache.t("Neu mischen", "Shuffle");
    public static final String NEU_MISCHEN_TIPP = Sprache.t("Gefällt dir nicht?", "Not happy with it?");
    /** Der Text des Knopfes, solange die Maus darüber steht. */
    public static final String NEU_MISCHEN_HOVER = Sprache.t("Gefällt dir nicht?", "Not happy with it?");
    public static final String NEU_MISCHEN_UNMOEGLICH = Sprache.t("Keine andere Verteilung möglich.", "No other distribution possible.");
    /** Kurze Rückmeldung nach einem Klick auf "Neu mischen" (Blase am Knopf). */
    public static final String NEU_GEMISCHT = Sprache.t("Neu gemischt", "Shuffled");
    public static final String ENTWURF_ERSETZEN_TITEL = Sprache.t("Entwurf ersetzen?", "Replace draft?");
    public static final String ENTWURF_ERSETZEN_FRAGE = Sprache.t("Deine Verschiebungen von Hand gehen verloren.", "Your manual moves will be lost.");
    public static final String ENTWURF_ERSETZEN_JA = Sprache.t("Ersetzen", "Replace");
    public static final String RECHTS_TITEL = Sprache.t("Dein Wochenplan", "Your weekly plan");
    public static final String RECHTS_ERKLAERUNG = Sprache.t("So viele Stunden sind für jedes Modul geplant.", "This many hours are planned for each module.");
    public static final String KEINE_EINHEITEN = Sprache.t("Keine Lerneinheiten in dieser Woche.", "No study sessions this week.");
    public static final String BELEGT = Sprache.t("Belegt", "Busy");
    public static final String BELEGT_TIPP = Sprache.t("Diese Zeit ist durch einen Termin oder Arbeitseinsatz belegt.", "This time is taken by an event or work shift.");

    /** "12 h in dieser Woche" */
    public static String inDieserWoche(String stunden) {
        return stunden + Sprache.t(" in dieser Woche", " this week");
    }

    /** Prüfungstag im Kopf der Woche: "Prüfung Mathe". */
    public static String pruefungKopf(String modul) {
        return Sprache.t("Prüfung ", "Exam ") + modul;
    }

    /** Tooltip einer Lerneinheit: "Mathe · 09:00–10:00 · 1 h". */
    public static String einheitTooltip(String modul, String zeit, int dauerMinuten) {
        return modul + " · " + zeit + " · " + LernplanWochenplan.stundenText(dauerMinuten);
    }
    public static final String SPEICHERN_FEHLT = Sprache.t("Das Speichern von Lernplänen kommt mit dem nächsten Ausbau.", "Saving study plans comes in a later update.");

    public static String statusWort(LernplanStatus status) {
        return switch (status) {
            case REICHT -> Sprache.t("Reicht", "Enough");
            case KNAPP -> Sprache.t("Knapp", "Tight");
            case REICHT_NICHT -> Sprache.t("Reicht nicht", "Not enough");
        };
    }

    /** Die EINE Zahl für fehlende Stunden: auf ganze Stunden aufgerundet (für Satz und Tooltip). */
    public static long fehltStunden(long zielMin, long gesamtMin) {
        return Math.max(0, (zielMin - gesamtMin + 59) / 60);
    }

    /** Tooltip des Status: "131 von 150 h möglich" (die möglichen Stunden sind Ziel minus die fehlenden, also dieselbe Zahl wie im Satz). */
    public static String moeglich(long zielMin, long gesamtMin) {
        long ziel = Math.round(zielMin / 60.0);
        long moeglich = Math.max(0, ziel - fehltStunden(zielMin, gesamtMin));
        return Sprache.englisch() ? moeglich + " of " + ziel + " h possible" : moeglich + " von " + ziel + " h möglich";
    }

    /** "Englisch: Es fehlen 19 h bis Boss." bei Status Knapp, bei "Reicht nicht" zusätzlich der Grund. */
    public static String problemSatz(String modul, long zielMin, long gesamtMin, Lernstufe ziel, boolean reichtNicht) {
        return modul + ": " + fehltBis(fehltStunden(zielMin, gesamtMin) * 60, ziel) + (reichtNicht ? " " + DANGER_GRUND : "");
    }

    /** "von 87 % auf 90 %" */
    public static String wirkung(int vorher, int nachher) {
        return Sprache.englisch() ? "from " + vorher + " % to " + nachher + " %" : "von " + vorher + " % auf " + nachher + " %";
    }

    // ---- Lernfreie Zeit, Panel, Empfehlung, Plan-Übersicht
    public static final String MAX_MODULE_ERKLAERUNG = Sprache.t("So viele Module lernst du an einem Tag höchstens. Ein drittes Modul legt der Plan nur, "
            + "wenn das Ziel sonst nicht reicht. Zwischen zwei Modulen liegt eine Pause: 1 Stunde vor dem zweiten, 3 Stunden vor dem dritten.",
            "This is the most modules you study on one day. The plan adds a third module only "
            + "if the goal is otherwise out of reach. There is a break between two modules: 1 hour before the second, 3 hours before the third.");
    public static final String EINHEITEN_MODUL_TAG_ERKLAERUNG = Sprache.t("So viele Lerneinheiten eines Moduls liegen an einem Tag höchstens. "
            + "Zwischen zwei Einheiten desselben Moduls liegen 30 Minuten Pause.",
            "This is the most study sessions of one module on a single day. "
            + "There is a 30-minute break between two sessions of the same module.");
    public static final String LERNFREI_TITEL = Sprache.t("Lernfreie Zeit", "Study-free time");
    public static final String LERNFREI_TIPP = Sprache.t("In dieser Zeit wird nicht gelernt, zum Beispiel im Urlaub.", "No studying in this time, for example on vacation.");
    public static final String LERNFREI_NEU = Sprache.t("+ Lernfreie Zeit einfügen", "+ Add study-free time");
    public static final String LERNFREI_VON = Sprache.t("von", "from");
    public static final String LERNFREI_BIS = Sprache.t("bis", "to");
    public static final String ENTFERNEN = Sprache.t("Entfernen", "Remove");
    public static final String LERNFREI_SPERRE = Sprache.t("Eine lernfreie Zeit hat ihr Ende vor dem Beginn. Ändere sie oder entferne sie.",
            "A study-free period ends before it starts. Change or remove it.");
    public static final String LERNFREI_BELEGT = Sprache.t("Lernfrei", "Study-free");

    /** Der Link „Klausur-Planer“ trägt das Semester des Lernplans als Kontext, damit der Klausur-Planer genau dieses Semester zeigt. */
    public static String ohneModuleErklaerung(int semester) {
        return Sprache.englisch() ? "First plan an exam attempt in the [Exam planner|PLANER:" + semester + "], then the module appears here."
                : "Plane zuerst im [Klausur-Planer|PLANER:" + semester + "] einen Prüfungsversuch, dann erscheint das Modul hier.";
    }

    public static final String OPTIONEN_HINWEIS = Sprache.t("Lerndauer, Abstände und Tageslimit änderst du in den [Optionen|OPTIONEN:Lern-Planer].",
            "You change study duration, gaps and daily limit in the [Settings|OPTIONEN:" + OptionenText.REITER_LERNPLANER + "].");
    public static final String OPTIONEN_HINWEIS_TOOLTIP = Sprache.t("Die Einstellungen zum Lernen gelten für alle deine Lernpläne.",
            "The study settings apply to all your study plans.");
    public static final String TERMIN_FEHLT_LINK = Sprache.t("Trage den Termin unter [Klausurenübersicht|KLAUSUREN] oder im [Klausur-Planer|PLANER] ein, oder direkt per Doppelklick auf die Zeile. ",
            "Enter the date under [Exam overview|KLAUSUREN] or in the [Exam planner|PLANER], or directly by double-clicking the row. ")
            + KlausurTerminText.HINWEIS_LINK;
    public static final String PANEL_LEER = Sprache.t("Sobald ein Modul einen Prüfungsversuch hat, siehst du hier, ob die Zeit reicht.",
            "As soon as a module has an exam attempt, you see here whether the time is enough.");
    public static final String PANEL_PRUEFUNG = Sprache.t("Prüfung", "Exam");
    public static final String PANEL_STATUS = Sprache.t("Status", "Status");
    public static final String PANEL_REICHT = Sprache.t("Reicht für dein Ziel.", "Enough for your goal.");
    public static final String NEU_EINPLANEN = Sprache.t("Prüfungsversuche neu einplanen", "Reschedule exam attempts");
    /** Knopf im Modul-Panel des Lern-Planers, wenn die Prüfung kein Datum hat: öffnet das Fenster "Termin eintragen". */
    public static final String TERMIN_EINTRAGEN = Sprache.t("Termin eintragen", "Enter date");
    public static final String TERMIN_EINTRAGEN_TIPP = Sprache.t("Datum, Uhrzeit und Ort der Prüfung eintragen. Danach kannst du das Modul wählen.",
            "Enter the date, time and location of the exam. Then you can select the module.");
    /** Blase am leeren Datum (Fenster "Termin eintragen" und Klausur-Planer, aus dem Lern-Planer geöffnet). */
    public static final String TERMIN_DATUM_FEHLT = Sprache.t("Trage ein Datum ein, dann kannst du das Modul im Lern-Plan wählen.",
            "Enter a date, then you can select the module in the study plan.");
    public static final String TERMIN_DATUM = Sprache.t("Datum", "Date");
    public static final String TERMIN_UHRZEIT = Sprache.t("Uhrzeit", "Time");
    public static final String TERMIN_ORT = Sprache.t("Ort", "Location");
    public static final String TERMIN_SEMESTER = Sprache.t("Semester", "Semester");
    public static final String TERMIN_SPEICHERN = Sprache.t("Speichern", "Save");
    public static final String TERMIN_ABBRECHEN = Sprache.t("Abbrechen", "Cancel");

    public static String terminGespeichert(String modul) {
        return Sprache.englisch() ? "Date for " + modul + " saved." : "Termin für " + modul + " gespeichert.";
    }

    public static final String VERSUCH_BEARBEITEN = Sprache.t("Prüfungsversuch bearbeiten", "Edit exam attempt");
    public static final String VERSUCH_BEARBEITEN_TIPP = Sprache.t("Hier änderst du Datum, Uhrzeit und Ort der Prüfung.", "Change the date, time and location of the exam here.");
    public static final String KEINE_HILFE = Sprache.t("Bis zur Prüfung bleibt nicht genug Zeit. Prüfe den Prüfungstermin oder den Planstart.",
            "There is not enough time before the exam. Check the exam date or the plan start.");
    /** Spalte im Klausur-Planer: Haken, wenn das Modul in einem Lernplan des Semesters angehakt ist. */
    // bleibt deutsch: wird in KlausurAnsicht/PlanerSeite als switch-case-Label genutzt (braucht Konstante); UI-Gruppe stellt um, dann Sprache.t("Lernplan", "Study plan")
    public static final String PLANER_SPALTE = Sprache.t("Lernplan", "Study plan");

    public static String imPlanTipp(String planName) {
        return Sprache.t("Im Lernplan: ", "In study plan: ") + planName;
    }

    public static final String HAKEN_KOPF = Sprache.t("Im Plan", "In plan");
    public static final String HAKEN_ALLE_TIPP = Sprache.t("Alle an- oder abhaken", "Check or uncheck all");
    public static final String HAKEN_ALLE_HINWEIS = Sprache.t("Klick auf „Im Plan“ hakt alle Module an oder ab.", "Click “In plan” to check or uncheck all modules.");
    public static final String PLAN_OEFFNEN = Sprache.t("Plan öffnen", "Open plan");

    /** Status eines Moduls, das schon in einem anderen Plan desselben Semesters steht. */
    public static final String IN_PLAN = Sprache.t("Im Plan", "In plan");

    /** Tooltip dazu: in welchem Plan das Modul steht. */
    public static String inPlanTipp(String plan) {
        return Sprache.englisch() ? "The module is already in the plan “" + plan + "” this semester." : "Das Modul steht schon im Plan „" + plan + "“ dieses Semesters.";
    }
    public static final String KEIN_MODUL_ANGEHAKT = Sprache.t("Wähle mindestens ein Modul für den Plan.", "Select at least one module for the plan.");
    public static final String PANEL_ABGEWAEHLT = Sprache.t("Dieses Modul ist abgewählt. Es zählt in diesem Plan nirgends mit.",
            "This module is deselected. It does not count anywhere in this plan.");
    public static final String LERNFREI_HALB = Sprache.t("Trage Beginn und Ende ein, sonst gilt diese Zeile nicht.", "Enter a start and an end, otherwise this row does not apply.");

    /** Tooltip einer grauen Zeile: Das Modul gehört im selben Semester schon zu einem anderen Plan. */
    public static String gesperrtTipp(String plan) {
        return Sprache.englisch() ? "This module is already in the study plan " + plan + " this semester."
                : "Dieses Modul ist in diesem Semester schon im Lernplan " + plan + ".";
    }

    /** Hinweis beim Speichern: erledigte Einheiten abgewählter Module. */
    public static String erledigteBleiben(int anzahl) {
        if (Sprache.englisch()) {
            return anzahl == 1 ? "1 completed session stays in the calendar but no longer counts in the plan."
                    : anzahl + " completed sessions stay in the calendar but no longer count in the plan.";
        }
        return anzahl == 1 ? "1 erledigte Einheit bleibt im Kalender, zählt aber nicht mehr im Plan."
                : anzahl + " erledigte Einheiten bleiben im Kalender, zählen aber nicht mehr im Plan.";
    }

    public static String zaehltFuer(String plan) {
        return Sprache.englisch() ? "Counts for your study plan " + plan + "." : "Zählt für deinen Lernplan " + plan + ".";
    }

    public static final String PRUEFE_TERMIN = Sprache.t("Prüfe den Prüfungstermin oder den Planstart.", "Check the exam date or the plan start.");
    public static final String WEITERE = Sprache.t("Weitere Möglichkeit: ", "Another option: ");
    public static final String INTENSIV_ERKLAERT = Sprache.t("Die Intensivphase sind die letzten Wochen vor einer Klausur. Dort lernst du dichter, "
            + "mit mehreren Einheiten pro Tag. Die Länge gilt für den ganzen Plan.",
            "The intensive phase is the last weeks before an exam. You study more densely there, "
            + "with several sessions per day. The length applies to the whole plan.");

    public static String lernzeitFuer(Lernstufe ziel) {
        return Sprache.t("Lernzeit für ", "Study time for ") + ziel.getAnzeigename();
    }

    public static final String MOEGLICH = Sprache.t("Möglich bis zur Prüfung", "Possible until the exam");

    /** "131 h": was bis zur Prüfung möglich ist (Ziel minus die fehlenden Stunden, also dieselbe Zahl wie im Satz). */
    public static String moeglichStunden(long zielMin, long gesamtMin) {
        return Math.max(0, Math.round(zielMin / 60.0) - fehltStunden(zielMin, gesamtMin)) + " h";
    }

    public static String stundenGanz(long minuten) {
        return Math.round(minuten / 60.0) + " h";
    }

    /** "21.01.2028 (1. Versuch), in 87 Tagen" bzw. ohne Datum "noch ohne Termin (1. Versuch)". */
    public static String pruefungText(java.time.LocalDate datum, int versuchNr, Long resttage) {
        boolean en = Sprache.englisch();
        String versuch = en ? "attempt " + versuchNr : versuchNr + ". Versuch";
        if (datum == null) {
            return (en ? "no date yet (" : "noch ohne Termin (") + versuch + ")";
        }
        String wann = resttage == null ? "" : resttage == 0 ? (en ? ", today" : ", heute") : resttage == 1 ? (en ? ", tomorrow" : ", morgen")
                : resttage > 1 ? (en ? ", in " + resttage + " days" : ", in " + resttage + " Tagen") : "";
        return datum.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")) + " (" + versuch + ")" + wann;
    }

    /** Der Satz im Panel: "Es fehlen 19 h bis Boss." (bei "Reicht nicht" mit dem Grund). */
    public static String fehltSatz(long zielMin, long gesamtMin, Lernstufe ziel, boolean reichtNicht) {
        return fehltBis(fehltStunden(zielMin, gesamtMin) * 60, ziel) + (reichtNicht ? " " + DANGER_GRUND : "");
    }

    /** "Intensivphase um 2 Wochen verlängern: danach reicht es" bzw. "... danach reicht es zu 94 %". */
    public static String intensivEmpfehlung(int nachher, boolean reicht) {
        return Sprache.t("Intensivphase um 2 Wochen verlängern: ", "Extend the intensive phase by 2 weeks: ") + danach(nachher, reicht);
    }

    public static String zielEmpfehlung(Lernstufe tiefer, int nachher, boolean reicht) {
        return Sprache.englisch() ? "Lower the goal to " + tiefer.getAnzeigename() + ": " + danach(nachher, reicht)
                : "Ziel auf " + tiefer.getAnzeigename() + " senken: " + danach(nachher, reicht);
    }

    private static String danach(int nachher, boolean reicht) {
        if (Sprache.englisch()) {
            return reicht ? "then it is enough" : "then it is enough to " + nachher + " %";
        }
        return reicht ? "danach reicht es" : "danach reicht es zu " + nachher + " %";
    }

    public static final String UEBERSICHT_PLAN = Sprache.t("Dein Plan", "Your plan");
    public static final String KOPF_EINHEITEN = Sprache.t("Einheiten", "Sessions");
    public static final String KOPF_STUNDEN = Sprache.t("Stunden", "Hours");
    public static final String KOPF_INTENSIV = Sprache.t("Intensivphase", "Intensive phase");
    public static final String SUMME = Sprache.t("Summe", "Total");
    public static final String INTENSIV_NEIN = Sprache.t("Nein", "No");

    public static String intensivText(java.time.LocalDate ab) {
        return ab == null ? INTENSIV_NEIN : Sprache.t("Ja, ab ", "Yes, from ") + ab.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM."));
    }

    /** Der Standardname: „Lerneinheit <Kürzel>“, ohne Kürzel „Lerneinheit <Modulname>“ (höchstens so lang wie ein Titel erlaubt). */
    public static String standardName(String kuerzel, String modulName) {
        String zusatz = kuerzel != null && !kuerzel.isBlank() ? kuerzel.strip() : modulName == null ? "" : modulName.strip();
        String name = zusatz.isEmpty() ? NAME_VORSATZ : NAME_VORSATZ + " " + zusatz;
        int max = de.studienplaner.model.Kalendereintrag.MAX_TITEL_LAENGE;
        return name.length() <= max ? name : name.substring(0, max).strip();
    }
}
