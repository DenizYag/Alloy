package de.studienplaner.service;

import java.math.BigDecimal;
import java.util.Locale;

/** Die Texte der Seite Prognose in Klartext (rein, getestet). */
public final class PrognoseText {

    private PrognoseText() {
    }

    /** "2,13" (zwei Stellen mit Komma). */
    public static String gesamtnote(BigDecimal note) {
        return String.format(Locale.GERMANY, "%.2f", note);
    }

    /** "2,0" (eine Stelle mit Komma). */
    public static String stufe(BigDecimal stufe) {
        return String.format(Locale.GERMANY, "%.1f", stufe);
    }

    /** "Note 2,0 · gut" bzw. "Note 5,0" ohne Prädikat. */
    public static String notenzeile(BigDecimal gesamtnote) {
        String praedikat = Notenrechnung.praedikat(gesamtnote);
        return "Note " + stufe(Notenrechnung.stufe(gesamtnote)) + (praedikat == null ? "" : " · " + praedikat);
    }

    /** Die Antwort des Zielrechners. */
    public static String antwort(Notenrechnung.Ziel ziel, BigDecimal zielStufe) {
        String z = stufe(zielStufe);
        return switch (ziel.art()) {
            case SICHER -> "Das hast du schon sicher. Auch mit lauter 4,0 in den restlichen Modulen bleibt es bei einer "
                    + z + ".";
            case ERREICHBAR -> "Dafür brauchst du in den restlichen Modulen einen Schnitt von höchstens "
                    + gesamtnote(ziel.maxRestSchnitt()) + ". Mit lauter " + stufe(ziel.naechsteStufe())
                    + " klappt es.";
            case UNERREICHBAR -> "Das ist nicht mehr erreichbar. Bestenfalls wird deine Gesamtnote "
                    + gesamtnote(ziel.besteGesamtnote()) + ".";
            case KEIN_REST -> ziel.aktuell().isEmpty()
                    ? "Es sind keine Module mehr offen und es gibt noch keine Note."
                    : "Es sind keine Module mehr offen. Deine Note steht fest: " + gesamtnote(ziel.aktuell().get())
                    + (ziel.erreicht() ? " (erreicht)." : " (nicht erreicht).");
        };
    }

    /** Was sich durch eingegebene Noten ändert: besser (▲), schlechter (▼) oder gleich. */
    public static String unterschied(BigDecimal alt, BigDecimal neu) {
        int vergleich = neu.compareTo(alt);
        if (vergleich == 0) {
            return "Unverändert gegenüber heute.";
        }
        BigDecimal diff = neu.subtract(alt).abs();
        return vergleich < 0 ? "▲ " + gesamtnote(diff) + " besser als heute" : "▼ " + gesamtnote(diff) + " schlechter als heute";
    }

    public static String ohneWertung(int anzahl) {
        return anzahl == 1
                ? "1 Modul ohne festgelegte Wertung zählt einfach. Lege sie fest unter Module."
                : anzahl + " Module ohne festgelegte Wertung zählen einfach. Lege sie fest unter Module.";
    }

    public static String fehlendeCp(int cp) {
        return "Es fehlen noch " + cp + " CP als Module. Die Rechnung gilt nur für die angelegten Module.";
    }

    public static String startwert(int cp) {
        return cp + " CP ohne Modul in der App haben keine Note und zählen hier nicht.";
    }

    public static final String MASTER_HINWEIS = "Die Regeln gelten für den B.Sc. Wirtschaftsinformatik.";
    public static final String KEINE_NOTE = "Noch keine Note vorhanden. Trage bei einem bestandenen Modul eine Note ein.";
}
