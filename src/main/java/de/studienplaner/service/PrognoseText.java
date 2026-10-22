package de.studienplaner.service;

import de.studienplaner.model.Wertung;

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
                    + gesamtnote(ziel.maxRestSchnitt()) + ", also etwa " + stufe(ziel.naechsteStufe()) + " in jedem Modul.";
            case UNERREICHBAR -> "Das ist nicht mehr erreichbar. Die beste mögliche Gesamtnote ist "
                    + gesamtnote(ziel.besteGesamtnote()) + ".";
            case KEIN_REST -> ziel.aktuell().isEmpty()
                    ? "Keine offenen Module mehr und noch keine Note vorhanden."
                    : "Keine offenen Module mehr. Deine Note steht fest: " + gesamtnote(ziel.aktuell().get())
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

    /** Warnhinweis oben auf der Seite. */
    public static String ohneWertung(int anzahl) {
        return anzahl == 1
                ? "Bei 1 Modul ist die Wertung nicht gesetzt (es zählt normal)."
                : "Bei " + anzahl + " Modulen ist die Wertung nicht gesetzt (sie zählen normal).";
    }

    /** Σ(CP mal Faktor) aller angelegten Module; der Faktor kommt aus {@link Wertung}. */
    public static int gewichtssumme(PrognoseDaten d) {
        return d.lpNormal() * Wertung.NORMAL.getFaktor() + d.lpVierfach() * Wertung.VIERFACH.getFaktor();
    }

    /** Wertung eines offenen Moduls in Klartext (nicht gesetzte zählen normal). */
    public static String wertung(PrognoseDaten.OffenesModul m) {
        return m.wertungGesetzt() ? m.wertung().getKurzname() : "Nicht gesetzt, zählt normal";
    }

    /** Welche Module in die Gesamtnote eingehen. */
    public static String einfluss(int module, int cp) {
        return module == 1 ? "Eingerechnet ist 1 Modul mit Note (" + cp + " CP)."
                : "Eingerechnet sind " + module + " Module mit Note (" + cp + " CP).";
    }

    /** CP je Wertung und die Gewichtssumme, zur Kontrolle (Tooltip der Gesamtnote). Der Faktor kommt aus {@link Wertung}. */
    public static String lpAufstellung(PrognoseDaten d) {
        int gewicht = gewichtssumme(d);
        return Wertung.NORMAL.getKurzname() + ": " + d.lpNormal() + " CP · " + Wertung.VIERFACH.getKurzname() + ": "
                + d.lpVierfach() + " CP · " + Wertung.OHNE.getKurzname() + ": " + d.lpOhne() + " CP. Gewichtssumme aller Module: "
                + gewicht + " (CP mal Faktor).";
    }

    public static String fehlendeCp(int cp) {
        return "Es fehlen noch " + cp + " CP als Module. Die Rechnung gilt nur für die angelegten Module.";
    }

    public static String startwert(int cp) {
        return cp + " CP ohne Modul in der App haben keine Note und zählen hier nicht.";
    }

    public static final String MASTER_HINWEIS = "Die Regeln gelten für den B.Sc. Wirtschaftsinformatik.";
    public static final String KEINE_NOTE = "Sobald ein Modul bestanden und benotet ist, erscheint hier deine Gesamtnote.";
}
