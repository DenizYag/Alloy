package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Runde 15 (13): die Texte zu Sparzielen (Texte mit Zahlen als Methoden). */
public final class SparzielText {

    public static final String DATUM_FELD = "Bis wann (Datum), leer = ohne Termin";
    public static final String DATUM_HILFE = "Mit Zielbetrag und Datum rechnet die App, wie viel du im Monat zurücklegen musst. Gezählt werden dein"
            + " Startbetrag und alle Buchungen der Kategorie „Sparen“ ab dem Tag, an dem du das Datum setzt.";
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private SparzielText() {
    }

    /** Antwort je Zeile: „Gespart 40 % (800,00 € von 2.000,00 €). Noch 1.200,00 €: 150,00 € im Monat bis 31.12.2026.“ */
    public static String zeile(SparzielRechnung.Stand s, LocalDate datum) {
        String stand = "Gespart " + Math.round(s.anteil() * 100) + " % (" + FinanzPrognose.euro(s.erreicht()) + " von " + FinanzPrognose.euro(s.ziel()) + ").";
        if (s.geschafft()) {
            return stand + " Ziel erreicht.";
        }
        if (s.abgelaufen()) {
            return stand + " Das Datum " + TAG.format(datum) + " ist vorbei, es fehlen noch " + FinanzPrognose.euro(s.fehlt()) + ".";
        }
        return stand + " Noch " + FinanzPrognose.euro(s.fehlt()) + ": " + FinanzPrognose.euro(s.rate()) + " im Monat bis " + TAG.format(datum) + "."
                + (s.imPlan() ? "" : " Deine Sparrate reicht dafür nicht.");
    }
}
