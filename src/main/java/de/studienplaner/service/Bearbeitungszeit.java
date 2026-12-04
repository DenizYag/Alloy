package de.studienplaner.service;

import java.util.List;

/**
 * Geplante Bearbeitungszeit eines Übungsblatts (wie lange man pro Termin am Blatt arbeitet). Sie ist unabhängig von
 * "Verfügbar ab" und der Abgabefrist. Reine Regeln und Texte: die Auswahlliste, die Vorbelegung aus der Einheitsdauer
 * und die Gültigkeit (30 bis 480 Minuten oder leer).
 */
public final class Bearbeitungszeit {

    public static final int MIN_MINUTEN = 30;
    public static final int MAX_MINUTEN = 480;
    public static final String FEHLER = Sprache.t("Die Bearbeitungszeit muss zwischen 30 Minuten und 8 Stunden liegen.",
            "The working time must be between 30 minutes and 8 hours.");
    public static final String NICHT_FESTGELEGT = Sprache.t("Nicht festgelegt", "Not set");
    public static final String BESCHRIFTUNG = Sprache.t("Geplante Bearbeitungszeit", "Planned working time");
    /** Tooltip am Dropdown und seiner Beschriftung (keine Dauerzeile im Formular). */
    public static final String HILFE = Sprache.t("Wie lange arbeitest du ungefähr an diesem Blatt?", "Roughly how long will you work on this sheet?");
    /** Wert der Liste "Nur diesen Termin": keine eigene Zeit, es gilt die der Serie (löscht die Ausnahme). */
    public static final int WIE_SERIE = -1;

    private static final List<Integer> AUSWAHL = List.of(30, 60, 90, 120, 150, 180, 240);

    private Bearbeitungszeit() {
    }

    /** Die wählbaren Einträge in Minuten. */
    public static List<Integer> auswahl() {
        return AUSWAHL;
    }

    /** Gültig ist leer (null) oder ein Wert von 30 bis 480 Minuten. */
    public static boolean gueltig(Integer minuten) {
        return minuten == null || minuten >= MIN_MINUTEN && minuten <= MAX_MINUTEN;
    }

    /** Der Eintrag der Liste, der der Einheitsdauer am nächsten liegt (bei Gleichstand der kleinere). */
    public static int naechsterEintrag(int einheitsdauerMinuten) {
        int bester = AUSWAHL.get(0);
        for (int eintrag : AUSWAHL) {
            if (Math.abs(eintrag - einheitsdauerMinuten) < Math.abs(bester - einheitsdauerMinuten)) {
                bester = eintrag;
            }
        }
        return bester;
    }

    /** Erster Eintrag der Liste bei "Nur diesen Termin": "Wie die Serie (1 h)"; hat die Serie keine Zeit, "Nicht festgelegt". */
    public static String wieDieSerie(Integer serieMinuten) {
        return serieMinuten == null ? NICHT_FESTGELEGT : Sprache.t("Wie die Serie (", "Like the series (") + text(serieMinuten) + ")";
    }

    /** Was "Nicht festgelegt" bedeutet; die Einheitsdauer kommt live aus den Einstellungen. */
    public static String nichtFestgelegtHinweis(int einheitsdauerMinuten) {
        return NICHT_FESTGELEGT + Sprache.t(": Es gilt die Einheitsdauer aus den Einstellungen (aktuell ",
                ": The default duration from the settings applies (currently ")
                + text(einheitsdauerMinuten) + ").";
    }

    /** Der ganze Tooltip des Dropdowns: Hilfe und die Bedeutung von "Nicht festgelegt". */
    public static String tooltip(int einheitsdauerMinuten) {
        return HILFE + "\n" + nichtFestgelegtHinweis(einheitsdauerMinuten);
    }

    /** Die wirksame Zeit eines Termins: die Ausnahme, sonst die Serie, sonst null (nicht festgelegt). */
    public static Integer wirksam(Integer ausnahme, Integer serie) {
        return ausnahme != null ? ausnahme : serie;
    }

    /** Was das Dropdown für einen Wert zeigt: "0:30 h", "1 h", "1,5 h", "2 h" ... */
    public static String text(int minuten) {
        if (minuten < 60) {
            return "0:" + String.format("%02d", minuten) + " h";
        }
        return (minuten % 60 == 0 ? String.valueOf(minuten / 60) : minuten / 60 + "," + minuten % 60 / 6) + " h"; // die Liste hat nur halbe Stunden
    }
}
