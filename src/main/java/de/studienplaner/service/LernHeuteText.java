package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Die Texte des Reiters "Heute" im Lern-Planer, des Nachholens und des Lernplan-Teils der Menü-Box "Dieses Semester"; Texte mit Zahlen sind Methoden. */
public final class LernHeuteText {

    private LernHeuteText() {
    }

    public static final String REITER_PLAENE = "Pläne";
    public static final String REITER_HEUTE = "Heute";
    public static final String UEBERFAELLIG = "Überfällig";
    public static final String UEBERFAELLIG_TIPP = "Lerneinheiten vor heute und Blätter nach der Abgabe, nicht abgehakt, mit einer Prüfung vor dir.";
    public static final String NICHTS_UEBERFAELLIG = "Nichts überfällig. Alle Einheiten vor heute sind erledigt oder gehören zu einer Prüfung, die vorbei ist.";
    /** Der Knopf (Karte "Heute" im Menü und Reiter "Heute" im Lern-Planer) und der Titel des Fensters: überall derselbe Name. */
    public static final String NACHHOLEN = "Überfälliges nachholen";
    /** Der frühere Link in der Box "Lernfortschritt" (Runde 13: Überfälliges steht im Menü nur noch in der Karte "Heute"). */
    public static final String NACHHOLEN_LINK = "Nachholen ›";
    public static final String NACHHOLEN_TIPP = "Zeigt einen Vorschlag, wo du die überfälligen Einheiten nachholen kannst. Es wird nichts verschoben, bis du bestätigst.";
    public static final String NACHHOLEN_TITEL = NACHHOLEN;
    /** Höchstens zwei kurze Sätze; die Regeln des Verteilers stehen nicht hier (sie gelten ohnehin). */
    public static final String NACHHOLEN_ERKLAERUNG = "Überfällige Einheiten bekommen neue Termine. Es wird nichts gelöscht.";
    /** Grund in der Zeile, wenn zwischen dem gewählten Tag und der Prüfung kein Tag liegt. */
    public static String grundKeinTag(LocalDate pruefung) {
        return "Bis zur Prüfung am " + tag(pruefung) + " bleibt kein Tag.";
    }

    /** Grund in der Zeile: gesucht wurde bis einen Tag vor die Prüfung, kein Tag hatte Platz. */
    public static String grundBisPruefung(LocalDate pruefung) {
        return "Bis zur Prüfung am " + tag(pruefung) + " ist kein Platz frei.";
    }

    /** Grund in der Zeile bei Material mit laufender Frist: gesucht wurde bis zur Abgabe, kein Tag hatte Platz. */
    public static String grundBisAbgabe(LocalDate abgabe) {
        return "Bis zur Abgabe am " + tag(abgabe) + " ist kein Platz frei.";
    }

    /** Grund in der Zeile bei Material mit laufender Frist, wenn der gewählte Tag nach der Abgabe liegt. */
    public static String grundAbgabeVorbei(LocalDate abgabe) {
        return "Die Abgabe am " + tag(abgabe) + " liegt vor dem gewählten Tag.";
    }

    /**
     * Die eine Sammelzeile unter der Tabelle (null = keine): Einheiten ohne Platz zuerst, dann Einheiten über dem Tageslimit, sonst der Grund, warum heute kein
     * Platz mehr ist. Der Grund je Einheit steht in ihrer Zeile.
     */
    public static String sammelzeile(int ohnePlatz, int ueberLimit, String heuteGrund) {
        if (ohnePlatz > 0) {
            return "⚠ " + keinPlatzWarnung(ohnePlatz);
        }
        if (ueberLimit > 0) {
            return "⚠ " + limitWarnung(ueberLimit);
        }
        return heuteGrund == null ? null : "⚠ " + heuteKeinPlatz(heuteGrund);
    }
    public static final String AB_TITEL = "Nachholen ab";
    public static final String LIMIT_SCHALTER = "Tageslimit überschreiten";
    /** Der Hinweis zum Schalter, ein kurzer Satz (gilt für jede Wahl bei „Nachholen ab“). */
    public static final String LIMIT_HINWEIS = "Das Tageslimit darf überschritten werden.";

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
        return anzahl == 1 ? "1 Einheit liegt über dem Tageslimit." : anzahl + " Einheiten liegen über dem Tageslimit.";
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
    public static final String BOX_TITEL = "Lernplaner - Fortschritt";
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

    public static String tageUeberfaellig(long tage) {
        return tage <= 0 ? "Seit heute" : tage == 1 ? "1 Tag" : tage + " Tage"; // ein Blatt ist schon am Abgabetag überfällig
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

    /** Orange Zeile in der Vorschau (ein Satz): so viele Einheiten finden vor der Prüfung keinen Platz; der Grund steht in ihrer Zeile. */
    public static String keinPlatzWarnung(int anzahl) {
        return anzahl == 1 ? "1 Einheit hat keinen Platz." : anzahl + " Einheiten haben keinen Platz.";
    }

    /** Meldung nach dem Verschieben, wenn ein Teil keinen Platz hatte (Warnung). */
    public static String verschobenTeilweise(int verschoben, int ohnePlatz) {
        return verschoben(verschoben) + " " + keinPlatzWarnung(ohnePlatz);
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
