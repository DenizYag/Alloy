package de.studienplaner.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/**
 * Notenspiegel einer Klausur und Prozentrang (reine Rechnung ohne JavaFX und ohne Datenbank).
 * Der Notenspiegel ist die Verteilung der veröffentlichten Noten: pro Note die Zahl der Teilnehmer.
 * Prozentrang = Teilnehmer mit Note gleich oder besser als die eigene / alle Teilnehmer x 100,
 * aufgerundet auf eine ganze Zahl. Bessere Note = kleinerer Zahlenwert.
 */
public final class Notenspiegel {

    /** Die Notenstufen in der Reihenfolge der Anzeige; sie sind zugleich die Schlüssel in der Datenbank. */
    public static final List<String> NOTEN = List.of("1,0", "1,3", "1,7", "2,0", "2,3", "2,7", "3,0", "3,3", "3,7",
            "4,0", "5,0");

    /** Höchstens so viele Stellen pro Wert. */
    public static final int MAX_STELLEN = 5;

    /**
     * Ergebnis der Rechnung für eine eigene bestandene Note.
     *
     * @param prozent          "Top x % der bestandenen Ergebnisse"; null, wenn es keinen Prozentrang gibt
     * @param teilnehmer       Summe aller Einträge
     * @param hinweis          Grund, warum es keinen Prozentrang gibt; sonst null
     * @param warnung          Warnung zu den Daten (eigene Note hat keine Einträge); sonst null
     * @param besserAlsProzent "besser als y % der Teilnehmer" (alle mit schlechterer Note inklusive 5,0, abgerundet);
     *                         null, wenn es keinen Prozentrang gibt
     */
    public record Prozentrang(Integer prozent, int teilnehmer, String hinweis, String warnung,
                              Integer besserAlsProzent) {

        /**
         * Der Satz für Statistik-Feld und Live-Zeile in zwei Zeilen: "Unter den Bestandenen: Top 31 %" und
         * "Von allen Teilnehmern warst du besser als 62 %".
         */
        public String satz() {
            return prozent == null ? hinweis : topZeile() + "\n" + besserZeile();
        }

        /** "Unter den Bestandenen: Top 31 %" (gezählt werden nur die Bestandenen). */
        public String topZeile() {
            return Sprache.t("Unter den Bestandenen: Top ", "Among those who passed: top ") + prozent + " %";
        }

        /** "Von allen Teilnehmern warst du besser als 62 %" (gezählt werden alle, auch die Durchgefallenen). */
        public String besserZeile() {
            return Sprache.t("Von allen Teilnehmern warst du besser als ", "Of all participants you did better than ") + besserAlsProzent + " %";
        }
    }

    private Notenspiegel() {
    }

    /**
     * Liest eine Eingabe: leer = 0, sonst nur Ziffern, höchstens {@value #MAX_STELLEN} Stellen.
     *
     * @throws IllegalArgumentException bei negativer Zahl, Zeichen oder zu vielen Stellen
     */
    public static int zahl(String text) {
        String t = text == null ? "" : text.strip();
        if (t.isEmpty()) {
            return 0;
        }
        if (!t.chars().allMatch(c -> c >= '0' && c <= '9')) {
            throw new IllegalArgumentException(Sprache.t("Im Notenspiegel sind nur ganze Zahlen ab 0 erlaubt.", "The grade distribution allows only whole numbers from 0."));
        }
        if (t.length() > MAX_STELLEN) {
            throw new IllegalArgumentException(Sprache.englisch() ? "The grade distribution allows at most " + MAX_STELLEN + " digits."
                    : "Im Notenspiegel sind höchstens " + MAX_STELLEN + " Stellen erlaubt.");
        }
        return Integer.parseInt(t);
    }

    /** Der Schlüssel zu einer Note, z. B. 1.7 → "1,7"; null, wenn es keine Notenstufe ist. */
    public static String schluessel(Double note) {
        if (note == null) {
            return null;
        }
        String s = String.format(java.util.Locale.GERMANY, "%.1f", note);
        return NOTEN.contains(s) ? s : null;
    }

    /** Summe aller Einträge (leere Werte zählen als 0). */
    public static int teilnehmer(Map<String, Integer> werte) {
        int summe = 0;
        for (String note : NOTEN) {
            Integer n = werte == null ? null : werte.get(note);
            summe += n == null ? 0 : n;
        }
        return summe;
    }

    private static int anzahl(Map<String, Integer> werte, String note) {
        Integer n = werte == null ? null : werte.get(note);
        return n == null ? 0 : n;
    }

    /** Bestehensquote: Anteil der Teilnehmer ohne 5,0 an allen, ganze Prozent (HALF_UP); null ohne Teilnehmer. */
    public static Integer bestehensquote(Map<String, Integer> werte) {
        int gesamt = teilnehmer(werte);
        if (gesamt == 0) {
            return null;
        }
        return BigDecimal.valueOf(gesamt - anzahl(werte, "5,0")).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(gesamt), 0, RoundingMode.HALF_UP).intValueExact();
    }

    /** Anteil der Bestandenen (ohne 5,0) an allen Teilnehmern in ganzen Prozent (HALF_UP); null ohne Teilnehmer. */
    public static Integer bestandenProzent(Map<String, Integer> werte) {
        return bestehensquote(werte);
    }

    /** Anteil der Durchgefallenen (5,0) an allen Teilnehmern in ganzen Prozent (HALF_UP); null ohne Teilnehmer. */
    public static Integer durchgefallenProzent(Map<String, Integer> werte) {
        int gesamt = teilnehmer(werte);
        if (gesamt == 0) {
            return null;
        }
        return BigDecimal.valueOf(anzahl(werte, "5,0")).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(gesamt), 0, RoundingMode.HALF_UP).intValueExact();
    }

    /** Teilnehmer ohne 5,0. */
    public static int bestanden(Map<String, Integer> werte) {
        return teilnehmer(werte) - anzahl(werte, "5,0");
    }

    /** Teilnehmer mit 5,0. */
    public static int durchgefallen(Map<String, Integer> werte) {
        return anzahl(werte, "5,0");
    }

    /** Durchschnitt ALLER Teilnehmer inklusive 5,0, zwei Nachkommastellen abgeschnitten (DOWN); null ohne Teilnehmer. */
    public static BigDecimal durchschnittAlle(Map<String, Integer> werte) {
        BigDecimal summe = BigDecimal.ZERO;
        int gesamt = 0;
        for (String note : NOTEN) {
            int n = anzahl(werte, note);
            summe = summe.add(new BigDecimal(note.replace(',', '.')).multiply(BigDecimal.valueOf(n)));
            gesamt += n;
        }
        return gesamt == 0 ? null : summe.divide(BigDecimal.valueOf(gesamt), 2, RoundingMode.DOWN);
    }

    /**
     * "Besser als x % der Teilnehmer": Anteil mit schlechterer Note als die eigene, abgerundet. Null ohne
     * Teilnehmer oder ohne eigene Notenstufe (B).
     */
    public static Integer besserAlsProzent(Map<String, Integer> werte, Double eigeneNote) {
        String eigene = schluessel(eigeneNote);
        int gesamt = teilnehmer(werte);
        if (eigene == null || gesamt == 0) {
            return null;
        }
        int schlechter = 0;
        boolean danach = false;
        for (String note : NOTEN) {
            if (danach) {
                schlechter += anzahl(werte, note);
            }
            if (note.equals(eigene)) {
                danach = true;
            }
        }
        return BigDecimal.valueOf(schlechter).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(gesamt), 0, RoundingMode.FLOOR).intValueExact();
    }

    /** Anteil der Teilnehmer mit 5,0 an allen, aufgerundet; null ohne Teilnehmer. */
    public static Integer prozentrangNichtBestanden(Map<String, Integer> werte) {
        int gesamt = teilnehmer(werte);
        if (gesamt == 0) {
            return null;
        }
        return BigDecimal.valueOf(anzahl(werte, "5,0")).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(gesamt), 0, RoundingMode.CEILING).intValueExact();
    }

    /** Durchschnitt aller Noten ohne 5,0, zwei Nachkommastellen abgeschnitten (DOWN); null, wenn es keine gibt. */
    public static BigDecimal durchschnitt(Map<String, Integer> werte) {
        BigDecimal summe = BigDecimal.ZERO;
        int bestanden = 0;
        for (String note : NOTEN) {
            if (note.equals("5,0")) {
                continue;
            }
            int n = anzahl(werte, note);
            summe = summe.add(new BigDecimal(note.replace(',', '.')).multiply(BigDecimal.valueOf(n)));
            bestanden += n;
        }
        return bestanden == 0 ? null : summe.divide(BigDecimal.valueOf(bestanden), 2, RoundingMode.DOWN);
    }

    /**
     * Berechnet den Prozentrang einer bestandenen Note.
     * <ul>
     *   <li>Top x % der Bestandenen = Bestandene mit gleicher oder besserer Note / alle Bestandenen x 100, aufgerundet
     *       (CEILING). Bestandene sind alle Teilnehmer mit einer Note ungleich 5,0.</li>
     *   <li>Besser als y % der Teilnehmer = Teilnehmer mit schlechterer Note (inklusive 5,0) / alle Teilnehmer x 100,
     *       abgerundet (FLOOR).</li>
     * </ul>
     *
     * @param werte      Anzahl je Notenstufe (fehlende Stufen zählen 0)
     * @param eigeneNote die eigene Note; null = "B" (bestanden ohne Note)
     */
    public static Prozentrang berechnen(Map<String, Integer> werte, Double eigeneNote) {
        int gesamt = teilnehmer(werte);
        String eigene = schluessel(eigeneNote);
        if (eigene == null || eigene.equals("5,0")) {
            return new Prozentrang(null, gesamt, Sprache.t("Kein Prozentrang für diese Note", "No percentile for this grade"), null, null);
        }
        if (gesamt == 0) {
            return new Prozentrang(null, 0, Sprache.t("Kein Prozentrang (keine Teilnehmer eingetragen)", "No percentile (no participants entered)"), null, null);
        }
        int bestandene = bestanden(werte);
        if (bestandene == 0) {
            return new Prozentrang(null, gesamt, Sprache.t("Kein Prozentrang (keine Bestandenen im Notenspiegel)", "No percentile (nobody passed in the grade distribution)"), null, null);
        }
        int gleichOderBesser = 0;
        for (String note : NOTEN) {
            gleichOderBesser += anzahl(werte, note);
            if (note.equals(eigene)) {
                break;
            }
        }
        Integer bei = werte.get(eigene);
        String warnung = bei == null || bei == 0 ? Sprache.t("In deinem Notenspiegel hat deine Note keine Einträge.", "Your grade has no entries in the grade distribution.") : null;
        int prozent = BigDecimal.valueOf(gleichOderBesser).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(bestandene), 0, RoundingMode.CEILING).intValueExact();
        return new Prozentrang(prozent, gesamt, null, warnung, besserAlsProzent(werte, eigeneNote));
    }
}
