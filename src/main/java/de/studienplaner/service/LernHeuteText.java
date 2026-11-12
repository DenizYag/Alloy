package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Die Texte des Reiters "Heute" im Lern-Planer, des Nachholens und der Menü-Box "Lernfortschritt"; Texte mit Zahlen sind Methoden. */
public final class LernHeuteText {

    private LernHeuteText() {
    }

    public static final String REITER_PLAENE = "Pläne";
    public static final String REITER_HEUTE = "Heute";
    public static final String UEBERFAELLIG = "Überfällig";
    public static final String UEBERFAELLIG_TIPP = "Lerneinheiten vor heute, die nicht abgehakt sind und deren Modul noch eine Prüfung vor sich hat.";
    public static final String NICHTS_UEBERFAELLIG = "Nichts überfällig. Alle Einheiten vor heute sind erledigt oder gehören zu einer Prüfung, die vorbei ist.";
    /** Der Knopf (Karte "Heute" im Menü und Reiter "Heute" im Lern-Planer) und der Titel des Fensters: überall derselbe Name. */
    public static final String NACHHOLEN = "Überfälliges nachholen";
    /** Der Link in der Box "Lernfortschritt" neben der Zahl der überfälligen Einheiten. */
    public static final String NACHHOLEN_LINK = "Nachholen ›";
    public static final String NACHHOLEN_TIPP = "Zeigt einen Vorschlag, wo du die überfälligen Einheiten nachholen kannst. Es wird nichts verschoben, bis du bestätigst.";
    public static final String NACHHOLEN_TITEL = NACHHOLEN;
    /** Der erste Satz sagt, warum verschoben wird. */
    public static final String NACHHOLEN_WARUM = "Diese Einheiten waren fällig und sind nicht abgehakt. Neue Termine siehst du unten.";
    public static final String NACHHOLEN_ERKLAERUNG = NACHHOLEN_WARUM + " Sie kommen zuerst auf freie Zeit heute ab jetzt, was nicht passt auf die ersten freien Tage "
            + "danach vor der Prüfung. Die Regeln des Verteilers gelten (Lernzeit, Abstand zur Arbeit, Pausen, Module und Einheiten pro Tag). Für ein überfälliges Blatt "
            + "entsteht eine Einheit „Blatt n nachholen“; seine Frist wird nicht mehr geprüft. Gelöscht wird nichts.";
    public static final String AB_TITEL = "Nachholen ab";
    public static final String LIMIT_SCHALTER = "Tageslimit heute überschreiten";
    public static final String LIMIT_TIPP = "Die Einheiten dürfen heute über dem Tageslimit liegen (orange Warnung). Arbeitsabstand und Pausen gelten weiter. Nur bei „Heute“.";

    public static String abText(NachholenService.Ab ab) {
        return switch (ab) {
            case HEUTE -> "Heute";
            case MORGEN -> "Morgen";
            case IN_3_TAGEN -> "In 3 Tagen";
            case IN_1_WOCHE -> "In 1 Woche";
        };
    }

    /** Die Zeile, wenn bei "Heute" nicht alles heute Platz findet. */
    public static String heuteKeinPlatz(String grund) {
        return "Heute ist kein Platz mehr: " + grund;
    }

    public static String limitWarnung(int anzahl) {
        return anzahl == 1 ? "1 Einheit liegt heute über dem Tageslimit." : anzahl + " Einheiten liegen heute über dem Tageslimit.";
    }

    public static final String VERSCHIEBEN = "Verschieben";
    public static final String SCHLIESSEN = "Schließen";
    public static final String KEIN_PLATZ = "Kein Platz bis zur Prüfung";
    public static final String NICHTS_ZU_VERSCHIEBEN = "Keine Einheit hat einen neuen Platz.";
    public static final String NICHTS_ZU_VERTEILEN = "Nichts zu verteilen.";
    public static final String SPALTE_MODUL = "Modul";
    public static final String SPALTE_EINHEIT = "Einheit";
    public static final String SPALTE_GEPLANT = "Geplant am";
    public static final String SPALTE_TAGE = "Überfällig";
    public static final String SPALTE_PRUEFUNG = "Prüfung";
    public static final String SPALTE_NEU = "Neuer Platz";
    public static final String FORTSCHRITT = "Fortschritt";
    public static final String KEIN_PLAN = "Du hast noch keinen aktiven Lernplan. Lege im Reiter Pläne einen an.";
    public static final String BOX_TITEL = "Lernfortschritt";
    public static final String BOX_KEIN_PLAN = "Noch kein aktiver Lernplan.";
    public static final String BOX_OEFFNEN = "Zum Lern-Planer ›";

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter KURZ = DateTimeFormatter.ofPattern("dd.MM. HH:mm");

    public static String tag(LocalDate datum) {
        return datum.format(TAG);
    }

    /** Der neue Platz in der Vorschau: "12.11. 09:00 (60 Minuten Abstand ...)" ohne Warnung. */
    public static String neuerPlatz(java.time.LocalDateTime beginn) {
        return beginn.format(KURZ);
    }

    /** Der Abschnitt über den überfälligen Lerneinheiten und Blättern in der Karte "Heute". */
    public static final String UEBERFAELLIG_TITEL = "Überfällig";

    /** Der Hinweis bei überfälligen Blättern: Sie lassen sich nicht nachholen, ihre Frist ist vorbei. */
    public static final String BLATT_FRIST_VORBEI = "Frist vorbei";

    /** Im Fenster "Überfälliges nachholen": Das Blatt bleibt am Datum liegen; zum Nachholen entsteht eine eigene Einheit. */
    public static String blaetterHinweis(int anzahl) {
        return (anzahl == 1 ? "1 Blatt" : anzahl + " Blätter") + ": " + BLATT_FRIST_VORBEI + ", das Blatt bleibt am Datum liegen.";
    }

    public static String tageUeberfaellig(long tage) {
        return tage == 1 ? "1 Tag" : tage + " Tage";
    }

    public static String ueberfaelligZeile(int anzahl) {
        return anzahl + " überfällig";
    }

    public static String frage(int anzahl) {
        return anzahl == 1 ? "Eine Einheit an den neuen Platz verschieben?" : anzahl + " Einheiten an ihren neuen Platz verschieben?";
    }

    public static String verschoben(int anzahl) {
        return anzahl == 1 ? "Eine Einheit verschoben." : anzahl + " Einheiten verschoben.";
    }

    /** Orange Hinweis in der Vorschau: so viele Einheiten finden vor der Prüfung keinen Platz; sie bleiben, wo sie sind. */
    public static String keinPlatzWarnung(int anzahl) {
        return (anzahl == 1 ? "Für 1 Einheit gibt es" : "Für " + anzahl + " Einheiten gibt es") + " vor der Prüfung keinen Platz. "
                + (anzahl == 1 ? "Sie bleibt liegen, wo sie ist." : "Sie bleiben liegen, wo sie sind.");
    }

    /** Meldung nach dem Verschieben, wenn ein Teil keinen Platz hatte (Warnung). */
    public static String verschobenTeilweise(int verschoben, int ohnePlatz) {
        return verschoben(verschoben) + " Für " + ohnePlatz + (ohnePlatz == 1 ? " Einheit" : " Einheiten") + " gab es keinen Platz, sie bleiben liegen.";
    }

    /** Fortschritt des aktiven Plans: "34 % erledigt (12 von 35 Stunden)". */
    public static String fortschritt(int prozent, int erledigtMin, int geplantMin) {
        return prozent + " % erledigt (" + stunden(erledigtMin) + " von " + stunden(geplantMin) + " Stunden)";
    }

    public static String heuteZeile(int geplant, int erledigt) {
        return geplant == 0 ? "Heute keine Lerneinheit geplant." : "Heute: " + erledigt + " von " + geplant + " Einheiten erledigt.";
    }

    private static String stunden(int minuten) {
        double h = minuten / 60.0;
        return h == Math.rint(h) ? String.valueOf((int) h) : String.format(java.util.Locale.GERMANY, "%.1f", h);
    }
}
