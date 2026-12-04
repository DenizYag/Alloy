package de.studienplaner.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;

/**
 * Reine Logik (ohne JavaFX): die Klartext-Texte der Statuskarte im Stundenkonto. Zahl und Satz wiederholen sich nie: Die Zahl steht mit
 * Worten da ("165,57 h im Minus"), der Satz darunter sagt nur, was das heißt. Ob ein Stand "ausgeglichen" ist, entscheidet die Anzeige
 * mit zwei Nachkommastellen (HALF_UP): 0,004 h ist ausgeglichen, 0,005 h nicht.
 */
public final class StundenkontoText {

    /** Minus, Plus oder ausgeglichen. */
    public enum Art { MINUS, PLUS, AUSGEGLICHEN }

    /** Die große Zahl und ihre Wörter: {@code zahl} "165,57 h", {@code wort} "im Minus" (bei ausgeglichen steht nur "ausgeglichen"). */
    public record Anzeige(String zahl, String wort) {

        /** Alles in einem Text: "165,57 h im Minus". */
        public String text() {
            return wort.isEmpty() ? zahl : zahl + " " + wort;
        }
    }

    private StundenkontoText() {
    }

    /** Die Art eines Stands in Minuten (genau 0 Minuten ist ausgeglichen). */
    public static Art art(int minuten) {
        return art(BigDecimal.valueOf(minuten).divide(BigDecimal.valueOf(60), 10, RoundingMode.HALF_UP));
    }

    /** Die Art eines Stands in Stunden: Was auf zwei Stellen gerundet 0,00 ergibt, ist ausgeglichen. */
    public static Art art(BigDecimal stunden) {
        int vorzeichen = stunden.setScale(2, RoundingMode.HALF_UP).signum();
        return vorzeichen < 0 ? Art.MINUS : vorzeichen > 0 ? Art.PLUS : Art.AUSGEGLICHEN;
    }

    /** Die Zahl mit Wort, ohne Vorzeichen: "165,57 h" + "im Minus", "12,50 h" + "im Plus", "ausgeglichen". */
    public static Anzeige anzeige(int minuten) {
        return switch (art(minuten)) {
            case MINUS -> new Anzeige(Stundenkonto.stundenText(minuten), Sprache.t("im Minus", "in deficit"));
            case PLUS -> new Anzeige(Stundenkonto.stundenText(minuten), Sprache.t("im Plus", "in surplus"));
            case AUSGEGLICHEN -> new Anzeige(Sprache.t("ausgeglichen", "balanced"), "");
        };
    }

    /** Der eine Satz unter der Zahl, ohne die Zahl zu wiederholen. */
    public static String satz(int minuten) {
        return switch (art(minuten)) {
            case MINUS -> Sprache.t("Du hast bisher weniger gearbeitet, als vereinbart war.",
                    "You have worked less so far than agreed.");
            case PLUS -> Sprache.t("Du hast bisher mehr gearbeitet, als vereinbart war.",
                    "You have worked more so far than agreed.");
            case AUSGEGLICHEN -> Sprache.t("Du hast genau so viel gearbeitet, wie vereinbart war.",
                    "You have worked exactly as much as agreed.");
        };
    }

    /**
     * "Gezählt bis Ende September" (der letzte abgeschlossene Monat; das Jahr steht nur, wenn es nicht das laufende ist); ohne
     * abgeschlossenen Monat "Noch kein Monat abgeschlossen".
     */
    public static String gezaehltBis(YearMonth letzterAbgeschlossener, YearMonth heute) {
        return letzterAbgeschlossener == null ? Sprache.t("Noch kein Monat abgeschlossen", "No month completed yet")
                : Sprache.t("Gezählt bis Ende ", "Counted until end of ") + monat(letzterAbgeschlossener, heute);
    }

    /** "Ende Oktober voraussichtlich: 219,73 h im Minus" (die Prognose bis zum Monatsende). */
    public static String endeVoraussichtlich(YearMonth monat, int minuten, YearMonth heute) {
        return Sprache.englisch() ? "Expected end of " + monat(monat, heute) + ": " + anzeige(minuten).text()
                : "Ende " + monat(monat, heute) + " voraussichtlich: " + anzeige(minuten).text();
    }

    /** "Vereinbart: 16 Std./Woche · 69,28 h pro Monat". */
    public static String vereinbart(BigDecimal sollProWoche, int sollProMonatMinuten) {
        return Sprache.t("Vereinbart: ", "Agreed: ") + Stundenkonto.zahlOhneNullen(sollProWoche)
                + Sprache.t(" Std./Woche · ", " hrs/week · ")
                + Stundenkonto.stundenText(sollProMonatMinuten) + Sprache.t(" pro Monat", " per month");
    }

    /** "Oktober", mit Jahr ("Dezember 2025"), wenn es nicht das Jahr von {@code heute} ist. */
    public static String monat(YearMonth monat, YearMonth heute) {
        String name = ArbeitRechnung.monatName(monat.getMonth());
        return monat.getYear() == heute.getYear() ? name : name + " " + monat.getYear();
    }
}
