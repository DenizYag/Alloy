package de.studienplaner.service;

import java.time.DayOfWeek;
import java.util.List;

/** Alle Texte des Semester-Planers (rein). Texte mit Zahlen sind Methoden; die Punkte heißen wie im Profil ({@link Leistungseinheit}). */
public final class SemesterplanText {

    public static final String TITEL = "Semester-Planer";
    public static final List<String> SCHRITTE = List.of("Einstellungen", "Module", "Plan");
    public static final String NEU = "Neuer Semesterplan";
    public static final String LEER = "Noch kein Semesterplan für dieses Semester. Lege einen an: Der Planer schlägt Module und Übungsgruppen vor.";
    public static final String KEINE_MODULE = "Für dieses Semester gibt es keine passenden Module (alle bestanden oder nur im anderen Semester angeboten).";
    public static final String KEIN_MODUL_PASST = "Kein Modul passt in den Plan.";
    public static final String KEINE_GRUPPENZEITEN = "Keine Gruppenzeiten";
    public static final String ANWESEND_TIPP = "Gehst du hier hin bzw. bist du anwesend? Nur Termine mit Haken dürfen sich nicht überschneiden.";
    public static final String PFLICHT_IMMER = "Pflichtmodule immer einplanen";
    public static final String PFLICHT_IMMER_TIPP = "Module aus Pflichtbereichen, die laut Studienplan in diesem oder einem früheren Semester dran sind.";
    public static final String NEU_WUERFELN = "Neu würfeln";
    public static final String NEU_WUERFELN_TIPP = "Wählt andere Module und Gruppen; Fixiertes bleibt.";
    /** P5: „Neu würfeln“ rechnet im Hintergrund; scheitert es unerwartet, steht das am Knopf. */
    public static final String NEU_WUERFELN_FEHLER = "Neu würfeln hat nicht geklappt. Versuche es noch einmal.";
    /** P7: Das Ergebnis kam an, nachdem der Entwurf geändert oder die Seite verlassen wurde. */
    public static final String NEU_WUERFELN_VERWORFEN = "Neu würfeln wurde abgebrochen, weil du inzwischen etwas geändert oder die Seite verlassen hast.";
    public static final String KEIN_ANDERER = "Es gibt keinen anderen gültigen Plan. Der bisher beste bleibt.";
    public static final String FIXIEREN = "Fixieren";
    public static final String SPEICHERN = "Plan speichern";
    public static final String AKTIVIEREN = "Als aktiven Plan verwenden";
    public static final String DEAKTIVIEREN = "Nicht mehr aktiv";
    public static final String AKTIV = "Aktiv";
    public static final String ENTWURF = "Entwurf";
    public static final String VERSUCHE_SCHALTER = "Prüfungsversuche anlegen";
    public static final String VERSUCHE_TIPP = "Legt je Modul einen geplanten Prüfungsversuch in diesem Semester an (ohne Datum), wenn die Regeln es erlauben.";
    public static final String LERNPLAN_FRAGE = "Lernplan für diese Module erstellen?";
    public static final String GRUPPEN = "Gruppen";
    public static final String GRUPPEN_FENSTER = "Gruppen einfügen";
    public static final String GRUPPEN_ANLEITUNG = "Füge aus Stine die Kleingruppen-Übersicht oder die Seite einer Kleingruppe mit ihren Terminen ein; der Rest des Textes stört nicht. Mehrmals einfügen ergänzt. Namen, Räume und Links werden nicht gelesen.";
    public static final String VORLESUNG = "Vorlesung";
    public static final String VORLESUNG_TIPP = "Füge die Termine-Tabelle der Vorlesung aus Stine ein, oder trag Tag und Uhrzeit unten von Hand ein.";
    public static final String GEWAEHLT = "Gewählt";
    public static final String ANGENOMMEN = "Angenommen";
    public static final String ABGELEHNT = "Abgelehnt";
    public static final String KEINE_ANDERE_GRUPPE = "Für dieses Modul gibt es keine andere passende Gruppe.";
    public static final String WEITER_OHNE_MODUL = "Hake mindestens ein Modul an.";
    public static final String SEMESTER_FEHLT = "Wähle ein Semester.";
    public static final String MINDEST_FEHLT = "Gib an, wie viele Punkte du mindestens schaffen willst.";

    private static final String[] TAGE = {"Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag"};
    private static final String[] KURZ = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};

    private SemesterplanText() {
    }

    public static String tag(DayOfWeek tag) {
        return TAGE[tag.getValue() - 1];
    }

    public static String tagKurz(DayOfWeek tag) {
        return KURZ[tag.getValue() - 1];
    }

    public static String prio(int prio) {
        return prio <= SemesterplanDaten.EGAL ? "Egal" : prio == SemesterplanDaten.NETT ? "Nett" : "Wichtig";
    }

    public static String zuWenigLp(int lp, int mindest) {
        return Leistungseinheit.text("Du kommst auf " + lp + " {LP}, geplant waren mindestens " + mindest + ".");
    }

    public static String vielLp(int lp, int mindest) {
        return Leistungseinheit.text("Mit " + lp + " {LP} planst du deutlich mehr als " + mindest + ".");
    }

    public static String vieleTage(int tage) {
        return "Du bist an " + tage + " Tagen in der Uni.";
    }

    public static String langeLuecke(DayOfWeek tag, int minuten) {
        return "Am " + tag(tag) + " hast du " + LernplanWochenplan.stundenZahl(minuten) + " Stunden Lücke.";
    }

    public static String jobUeberschneidung(DayOfWeek tag) {
        return "Am " + tag(tag) + " überschneidet sich ein Termin mit deiner Arbeit.";
    }

    public static String wunschVerfehlt(String wunsch, int prozent) {
        return "Wichtiger Wunsch nur zu " + prozent + " % erreicht: " + wunsch + ".";
    }

    public static String vorlesungUeberschneidet(String modul) {
        return modul + ": Die Vorlesung überschneidet sich mit einem Termin, bei dem du anwesend bist.";
    }

    public static String keineMoeglicheGruppe(String modul) {
        return modul + ": Keine Gruppe ist als möglich markiert.";
    }

    public static String alleGruppenUeberschneiden(String modul) {
        return modul + ": Alle Gruppen überschneiden sich mit Terminen, bei denen du anwesend bist.";
    }

    public static String gesamt(int prozent) {
        return "Gesamt " + prozent + " %";
    }

    public static String summe(int module, int lp) {
        return Leistungseinheit.text(module + (module == 1 ? " Modul, " : " Module, ") + lp + " {LP}");
    }

    public static String gruppenZahl(int n) {
        return n == 0 ? "–" : String.valueOf(n);
    }

    /** Kurze Erklärung je Zeitwunsch (Tooltip am „?“); der Regler daneben sagt, wie wichtig er ist. */
    public static String wunschErklaerung(String titel) {
        return switch (titel) {
            case "Wenig Tage" -> "Möglichst wenige Tage mit Terminen in der Woche; die übrigen Tage bleiben frei.";
            case "Tage nah beieinander" -> "Die Tage mit Terminen liegen dicht zusammen (z. B. Mo bis Mi statt Mo, Mi, Fr).";
            case "Wunschtage" -> "An diesen Tagen dürfen gern Termine liegen.";
            case "Ausgeschlossene Tage" -> "An diesen Tagen möglichst keine Termine (z. B. für deinen Job).";
            case "Früheste Uhrzeit" -> "Kein Termin soll vor dieser Uhrzeit beginnen.";
            case "Späteste Uhrzeit" -> "Kein Termin soll nach dieser Uhrzeit enden.";
            case "Mindestpause zwischen zwei Terminen" -> "So viel Zeit soll zwischen zwei Terminen am selben Tag liegen (Wege, Essen).";
            default -> titel;
        };
    }

    /** "3 Gruppen erkannt, 2 Vorlesungszeiten." (wöchentliche Zeiten, nicht einzelne Termine) */
    public static String gelesen(int gruppen, int vorlesung) {
        String text = gruppen + (gruppen == 1 ? " Gruppe" : " Gruppen") + " erkannt";
        if (vorlesung > 0) {
            text += ", " + vorlesung + (vorlesung == 1 ? " Vorlesungszeit" : " Vorlesungszeiten");
        }
        return text + ".";
    }

    public static String zeit(Lehrzeit z) {
        return tagKurz(z.wochentag()) + " " + z.von() + "–" + z.bis() + (z.intervallWochen() == 2 ? " (14-täglich)" : "");
    }

    public static String aktiviert(int termine, int versuche, int versucheNicht) {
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
        return entfernt + (entfernt == 1 ? " Serie" : " Serien") + " aus dem Kalender entfernt. Prüfungsversuche bleiben.";
    }

    public static String planName(String semesterName, int nummer) {
        return "Plan " + nummer + " " + semesterName;
    }

    /** "Gruppe 2 · Di 10:00–12:00" (der volle Gruppenname steht im Tooltip). */
    public static String gruppeKurz(int nummer, String zeiten) {
        return "Gruppe " + nummer + " · " + zeiten;
    }

    /** Kurzer Titel eines Blocks im Wochenplan: "Bei-1 Ü2" bzw. "Bei-1 V" (der volle Titel steht im Tooltip). */
    public static String blockKurz(String modul, Integer gruppe) {
        return modul + (gruppe == null ? " V" : " Ü" + gruppe);
    }

    public static String vorschlag(String gruppe) {
        return "Vorschlag: " + gruppe + ".";
    }
}
