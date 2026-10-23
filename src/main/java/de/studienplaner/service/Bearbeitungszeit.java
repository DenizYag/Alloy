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
    public static final String FEHLER = "Die Bearbeitungszeit muss zwischen 30 Minuten und 8 Stunden liegen.";
    public static final String NICHT_FESTGELEGT = "Nicht festgelegt";
    public static final String BESCHRIFTUNG = "Geplante Bearbeitungszeit";
    public static final String HILFE = "Wie lange arbeitest du ungefähr an diesem Blatt?";
    public static final String SERIE_GRUND = "Die Bearbeitungszeit gilt für die ganze Serie.";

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

    /** Was das Dropdown für einen Wert zeigt: "0:30 h", "1 h", "1,5 h", "2 h" ... */
    public static String text(int minuten) {
        if (minuten < 60) {
            return "0:" + String.format("%02d", minuten) + " h";
        }
        return (minuten % 60 == 0 ? String.valueOf(minuten / 60) : minuten / 60 + "," + minuten % 60 / 6) + " h"; // die Liste hat nur halbe Stunden
    }
}
