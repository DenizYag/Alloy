package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Runde 15 (13): die Texte zu Sparzielen (Texte mit Zahlen als Methoden). */
public final class SparzielText {

    public static final String DATUM_FELD = Sprache.t("Bis wann (Datum), leer = ohne Termin", "By when (date), empty = no deadline");
    public static final String DATUM_HILFE = Sprache.t("Mit Zielbetrag und Datum rechnet die App, wie viel du im Monat zurücklegen musst. Gezählt werden dein"
            + " Startbetrag und alle Buchungen der Kategorie „Sparen“ ab dem Tag, an dem du das Datum setzt.",
            "With a target amount and date the app works out how much you must put aside each month. Your"
            + " starting amount and all entries in the category “Sparen” from the day you set the date are counted.");
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern(Sprache.t("dd.MM.yyyy", "dd/MM/yyyy"));

    private SparzielText() {
    }

    /** Antwort je Zeile: „Gespart 40 % (800,00 € von 2.000,00 €). Um das Ziel bis 31.12.2026 zu erreichen, lege ab jetzt 150,00 € im Monat zurück (es fehlen 1.200,00 €).“ */
    public static String zeile(SparzielRechnung.Stand s, LocalDate datum) {
        if (Sprache.englisch()) {
            String stand = "Saved " + Math.round(s.anteil() * 100) + "% (" + FinanzPrognose.euro(s.erreicht()) + " of " + FinanzPrognose.euro(s.ziel()) + ").";
            if (s.geschafft()) {
                return stand + " Goal reached.";
            }
            if (s.abgelaufen()) {
                return stand + " The date " + TAG.format(datum) + " has passed, " + FinanzPrognose.euro(s.fehlt()) + " is still missing.";
            }
            return stand + " To reach the goal by " + TAG.format(datum) + ", put aside " + FinanzPrognose.euro(s.rate())
                    + " per month from now on (" + FinanzPrognose.euro(s.fehlt()) + " missing)."
                    + (s.imPlan() ? "" : " Your savings rate is not enough for that.");
        }
        String stand = "Gespart " + Math.round(s.anteil() * 100) + " % (" + FinanzPrognose.euro(s.erreicht()) + " von " + FinanzPrognose.euro(s.ziel()) + ").";
        if (s.geschafft()) {
            return stand + " Ziel erreicht.";
        }
        if (s.abgelaufen()) {
            return stand + " Das Datum " + TAG.format(datum) + " ist vorbei, es fehlen noch " + FinanzPrognose.euro(s.fehlt()) + ".";
        }
        return stand + " Um das Ziel bis " + TAG.format(datum) + " zu erreichen, lege ab jetzt " + FinanzPrognose.euro(s.rate())
                + " im Monat zurück (es fehlen " + FinanzPrognose.euro(s.fehlt()) + ")."
                + (s.imPlan() ? "" : " Deine Sparrate reicht dafür nicht.");
    }
}
