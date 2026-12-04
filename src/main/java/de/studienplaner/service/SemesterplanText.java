package de.studienplaner.service;

import java.time.DayOfWeek;
import java.util.List;

/** Alle Texte des Semester-Planers (rein). Texte mit Zahlen sind Methoden; die Punkte heißen wie im Profil ({@link Leistungseinheit}). */
public final class SemesterplanText {

    public static final String TITEL = Sprache.t("Semester-Planer", "Semester planner");
    public static final List<String> SCHRITTE = List.of(Sprache.t("Einstellungen", "Settings"), Sprache.t("Module", "Modules"), Sprache.t("Plan", "Plan"));
    public static final String NEU = Sprache.t("Neuer Semesterplan", "New semester plan");
    public static final String LEER = Sprache.t("Noch kein Semesterplan für dieses Semester. Lege einen an: Der Planer schlägt Module und Übungsgruppen vor.",
            "No semester plan for this semester yet. Create one: the planner suggests modules and tutorial groups.");
    public static final String KEINE_MODULE = Sprache.t("Für dieses Semester gibt es keine passenden Module (alle bestanden oder nur im anderen Semester angeboten).",
            "There are no suitable modules for this semester (all passed or only offered in the other semester).");
    public static final String KEIN_MODUL_PASST = Sprache.t("Kein Modul passt in den Plan.", "No module fits into the plan.");
    public static final String KEINE_GRUPPENZEITEN = Sprache.t("Keine Gruppenzeiten", "No group times");
    public static final String ANWESEND_TIPP = Sprache.t("Gehst du hier hin bzw. bist du anwesend? Nur Termine mit Haken dürfen sich nicht überschneiden.",
            "Are you going or attending? Only events with a checkmark must not overlap.");
    public static final String PFLICHT_IMMER = Sprache.t("Pflichtmodule immer einplanen", "Always plan compulsory modules");
    public static final String PFLICHT_IMMER_TIPP = Sprache.t("Module aus Pflichtbereichen, die laut Studienplan in diesem oder einem früheren Semester dran sind.",
            "Modules from compulsory areas that are due in this or an earlier semester according to the study plan.");
    public static final String NEU_WUERFELN = Sprache.t("Neu würfeln", "Reshuffle");
    public static final String NEU_WUERFELN_TIPP = Sprache.t("Wählt andere Module und Gruppen; Fixiertes bleibt.", "Picks other modules and groups; pinned items stay.");
    /** P5: „Neu würfeln“ rechnet im Hintergrund; scheitert es unerwartet, steht das am Knopf. */
    public static final String NEU_WUERFELN_FEHLER = Sprache.t("Neu würfeln hat nicht geklappt. Versuche es noch einmal.", "Reshuffle failed. Try again.");
    /** P7: Das Ergebnis kam an, nachdem der Entwurf geändert oder die Seite verlassen wurde. */
    public static final String NEU_WUERFELN_VERWORFEN = Sprache.t("Neu würfeln wurde abgebrochen, weil du inzwischen etwas geändert oder die Seite verlassen hast.",
            "Reshuffle was cancelled because you changed something or left the page in the meantime.");
    public static final String KEIN_ANDERER = Sprache.t("Es gibt keinen anderen gültigen Plan. Der bisher beste bleibt.", "There is no other valid plan. The best so far stays.");
    public static final String FIXIEREN = Sprache.t("Fixieren", "Pin");
    public static final String SPEICHERN = Sprache.t("Plan speichern", "Save plan");
    public static final String AKTIVIEREN = Sprache.t("Als aktiven Plan verwenden", "Use as active plan");
    public static final String DEAKTIVIEREN = Sprache.t("Nicht mehr aktiv", "No longer active");
    public static final String AKTIV = Sprache.t("Aktiv", "Active");
    public static final String ENTWURF = Sprache.t("Entwurf", "Draft");
    public static final String VERSUCHE_SCHALTER = Sprache.t("Prüfungsversuche anlegen", "Create exam attempts");
    public static final String VERSUCHE_TIPP = Sprache.t("Legt je Modul einen geplanten Prüfungsversuch in diesem Semester an (ohne Datum), wenn die Regeln es erlauben.",
            "Creates one planned exam attempt per module in this semester (without a date) if the rules allow it.");
    public static final String LERNPLAN_FRAGE = Sprache.t("Lernplan für diese Module erstellen?", "Create a study plan for these modules?");
    public static final String GRUPPEN = Sprache.t("Gruppen", "Groups");
    public static final String GRUPPEN_FENSTER = Sprache.t("Gruppen einfügen", "Paste groups");
    public static final String GRUPPEN_ANLEITUNG = Sprache.t("Füge aus Stine die Kleingruppen-Übersicht oder die Seite einer Kleingruppe mit ihren Terminen ein; der Rest des Textes stört nicht. Mehrmals einfügen ergänzt. Namen, Räume und Links werden nicht gelesen.",
            "Paste the small-group overview from Stine or the page of one small group with its dates; the rest of the text does no harm. Pasting several times adds to it. Names, rooms and links are not read.");
    public static final String VORLESUNG = Sprache.t("Vorlesung", "Lecture");
    public static final String VORLESUNG_TIPP = Sprache.t("Füge die Termine-Tabelle der Vorlesung aus Stine ein, oder trag Tag und Uhrzeit unten von Hand ein.",
            "Paste the lecture's dates table from Stine, or enter day and time by hand below.");
    public static final String GEWAEHLT = Sprache.t("Gewählt", "Chosen");
    public static final String ANGENOMMEN = Sprache.t("Angenommen", "Accepted");
    public static final String ABGELEHNT = Sprache.t("Abgelehnt", "Declined");
    public static final String KEINE_ANDERE_GRUPPE = Sprache.t("Für dieses Modul gibt es keine andere passende Gruppe.", "This module has no other suitable group.");
    public static final String WEITER_OHNE_MODUL = Sprache.t("Hake mindestens ein Modul an.", "Check at least one module.");
    public static final String SEMESTER_FEHLT = Sprache.t("Wähle ein Semester.", "Choose a semester.");
    public static final String MINDEST_FEHLT = Sprache.t("Gib an, wie viele Punkte du mindestens schaffen willst.", "Enter how many points you want to earn at least.");

    private static final String[] TAGE = Sprache.englisch()
            ? new String[] {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"}
            : new String[] {"Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag"};
    private static final String[] KURZ = Sprache.englisch()
            ? new String[] {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"}
            : new String[] {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};

    private SemesterplanText() {
    }

    public static String tag(DayOfWeek tag) {
        return TAGE[tag.getValue() - 1];
    }

    public static String tagKurz(DayOfWeek tag) {
        return KURZ[tag.getValue() - 1];
    }

    public static String prio(int prio) {
        return prio <= SemesterplanDaten.EGAL ? Sprache.t("Egal", "Don't care")
                : prio == SemesterplanDaten.NETT ? Sprache.t("Nett", "Nice to have") : Sprache.t("Wichtig", "Important");
    }

    public static String zuWenigLp(int lp, int mindest) {
        return Leistungseinheit.text(Sprache.englisch() ? "You reach " + lp + " {LP}, at least " + mindest + " were planned."
                : "Du kommst auf " + lp + " {LP}, geplant waren mindestens " + mindest + ".");
    }

    public static String vielLp(int lp, int mindest) {
        return Leistungseinheit.text(Sprache.englisch() ? "With " + lp + " {LP} you plan clearly more than " + mindest + "."
                : "Mit " + lp + " {LP} planst du deutlich mehr als " + mindest + ".");
    }

    public static String vieleTage(int tage) {
        return Sprache.englisch() ? "You are on campus on " + tage + " days." : "Du bist an " + tage + " Tagen in der Uni.";
    }

    public static String langeLuecke(DayOfWeek tag, int minuten) {
        return Sprache.englisch() ? "On " + tag(tag) + " you have a gap of " + LernplanWochenplan.stundenZahl(minuten) + " hours."
                : "Am " + tag(tag) + " hast du " + LernplanWochenplan.stundenZahl(minuten) + " Stunden Lücke.";
    }

    public static String jobUeberschneidung(DayOfWeek tag) {
        return Sprache.englisch() ? "On " + tag(tag) + " an event overlaps with your work."
                : "Am " + tag(tag) + " überschneidet sich ein Termin mit deiner Arbeit.";
    }

    public static String wunschVerfehlt(String wunsch, int prozent) {
        return Sprache.englisch() ? "Important wish only " + prozent + "% met: " + wunsch + "."
                : "Wichtiger Wunsch nur zu " + prozent + " % erreicht: " + wunsch + ".";
    }

    public static String vorlesungUeberschneidet(String modul) {
        return modul + Sprache.t(": Die Vorlesung überschneidet sich mit einem Termin, bei dem du anwesend bist.",
                ": The lecture overlaps with an event you attend.");
    }

    public static String keineMoeglicheGruppe(String modul) {
        return modul + Sprache.t(": Keine Gruppe ist als möglich markiert.", ": No group is marked as possible.");
    }

    public static String alleGruppenUeberschneiden(String modul) {
        return modul + Sprache.t(": Alle Gruppen überschneiden sich mit Terminen, bei denen du anwesend bist.",
                ": All groups overlap with events you attend.");
    }

    public static String gesamt(int prozent) {
        return Sprache.englisch() ? "Total " + prozent + "%" : "Gesamt " + prozent + " %";
    }

    public static String summe(int module, int lp) {
        return Leistungseinheit.text(Sprache.englisch() ? module + (module == 1 ? " module, " : " modules, ") + lp + " {LP}"
                : module + (module == 1 ? " Modul, " : " Module, ") + lp + " {LP}");
    }

    /** Kurze Erklärung je Zeitwunsch (Tooltip am „?“); der Regler daneben sagt, wie wichtig er ist. */
    public static String wunschErklaerung(String titel) {
        // bleibt deutsch: die Schlüssel sind die Titel aus SemesterplanBewertung und dem Assistenten (Vergleichswerte)
        return switch (titel) {
            case "Wenig Tage" -> Sprache.t("Möglichst wenige Tage mit Terminen in der Woche; die übrigen Tage bleiben frei.",
                    "As few days with events per week as possible; the other days stay free.");
            case "Tage nah beieinander" -> Sprache.t("Die Tage mit Terminen liegen dicht zusammen (z. B. Mo bis Mi statt Mo, Mi, Fr).",
                    "The days with events lie close together (e.g. Mon to Wed instead of Mon, Wed, Fri).");
            case "Wunschtage" -> Sprache.t("An diesen Tagen dürfen gern Termine liegen.", "Events are welcome on these days.");
            case "Ausgeschlossene Tage" -> Sprache.t("An diesen Tagen möglichst keine Termine (z. B. für deinen Job).",
                    "Preferably no events on these days (e.g. for your job).");
            case "Früheste Uhrzeit" -> Sprache.t("Kein Termin soll vor dieser Uhrzeit beginnen.", "No event should start before this time.");
            case "Späteste Uhrzeit" -> Sprache.t("Kein Termin soll nach dieser Uhrzeit enden.", "No event should end after this time.");
            case "Mindestpause zwischen zwei Terminen" -> Sprache.t("So viel Zeit soll zwischen zwei Terminen am selben Tag liegen (Wege, Essen).",
                    "This much time should lie between two events on the same day (travel, meals).");
            default -> titel;
        };
    }

    /** "3 Gruppen erkannt, 2 Vorlesungszeiten." (wöchentliche Zeiten, nicht einzelne Termine) */
    public static String gelesen(int gruppen, int vorlesung) {
        if (Sprache.englisch()) {
            String text = gruppen + (gruppen == 1 ? " group" : " groups") + " found";
            if (vorlesung > 0) {
                text += ", " + vorlesung + (vorlesung == 1 ? " lecture time" : " lecture times");
            }
            return text + ".";
        }
        String text = gruppen + (gruppen == 1 ? " Gruppe" : " Gruppen") + " erkannt";
        if (vorlesung > 0) {
            text += ", " + vorlesung + (vorlesung == 1 ? " Vorlesungszeit" : " Vorlesungszeiten");
        }
        return text + ".";
    }

    public static String zeit(Lehrzeit z) {
        return tagKurz(z.wochentag()) + " " + z.von() + "–" + z.bis() + (z.intervallWochen() == 2 ? Sprache.t(" (14-täglich)", " (biweekly)") : "");
    }

    public static String aktiviert(int termine, int versuche, int versucheNicht) {
        if (Sprache.englisch()) {
            String text = termine + (termine == 1 ? " series" : " series") + " in the calendar";
            if (versuche > 0 || versucheNicht > 0) {
                text += ", " + versuche + (versuche == 1 ? " exam attempt" : " exam attempts") + " created";
                if (versucheNicht > 0) {
                    text += " (" + versucheNicht + " not possible)";
                }
            }
            return text + ".";
        }
        String text = termine + (termine == 1 ? " Serie" : " Serien") + " im Kalender";
        if (versuche > 0 || versucheNicht > 0) {
            text += ", " + versuche + (versuche == 1 ? " Prüfungsversuch" : " Prüfungsversuche") + " angelegt";
            if (versucheNicht > 0) {
                text += " (" + versucheNicht + " nicht möglich)";
            }
        }
        return text + ".";
    }

    public static String deaktiviert(int entfernt) {
        return Sprache.englisch() ? entfernt + " series removed from the calendar. Exam attempts stay."
                : entfernt + (entfernt == 1 ? " Serie" : " Serien") + " aus dem Kalender entfernt. Prüfungsversuche bleiben.";
    }

    public static String planName(String semesterName, int nummer) {
        return "Plan " + nummer + " " + semesterName; // bleibt deutsch: wird als Plan-Name gespeichert; "Plan" ist in beiden Sprachen gleich
    }

    /** "Gruppe 2 · Di 10:00–12:00" (der volle Gruppenname steht im Tooltip). */
    public static String gruppeKurz(int nummer, String zeiten) {
        return Sprache.t("Gruppe ", "Group ") + nummer + " · " + zeiten;
    }

    /** Kurzer Titel eines Blocks im Wochenplan: "Bei-1 Ü2" bzw. "Bei-1 V" (der volle Titel steht im Tooltip). */
    public static String blockKurz(String modul, Integer gruppe) {
        return modul + (gruppe == null ? Sprache.t(" V", " L") : Sprache.t(" Ü", " T") + gruppe);
    }

    public static String vorschlag(String gruppe) {
        return Sprache.t("Vorschlag: ", "Suggestion: ") + gruppe + ".";
    }
}
