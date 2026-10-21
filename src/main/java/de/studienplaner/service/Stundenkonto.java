package de.studienplaner.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Das Stundenkonto eines Job-Profils mit Gehalt (monatlich): Es zeigt pro Monat, ob man im Plus oder Minus ist, und den
 * Gesamtstand. Reine Rechnung (ohne JavaFX und Datenbank), alles in ganzen Minuten; erst die Anzeige macht Stunden mit zwei
 * Nachkommastellen daraus. Das Konto dokumentiert nur: Das Gehalt wird nie durch Minusstunden gekürzt.
 * <p>
 * <b>Definitionen</b> (das Konto gibt es nur, wenn "Soll-Stunden pro Woche" gesetzt ist):
 * <ul>
 *   <li>Soll eines Monats = Soll-Stunden pro Woche × Wochen pro Monat (Standard 4,33) × 60 Minuten, HALF_UP auf ganze
 *       Minuten. Im ersten Monat (wirksamer Beginn) und im letzten (Beschäftigt bis) anteilig: Tage der Beschäftigung im Monat
 *       ÷ Tage des Monats, HALF_UP.</li>
 *   <li>Ist eines Monats = Minuten aller Einsätze des Monats mit Datum bis einschließlich heute, ohne Ausgefallene und
 *       Krank (auch ohne Status Fertig: Ein vergangener Einsatz gilt als gearbeitet). Krank-Einsätze zählen in voller Dauer
 *       als Gutschrift.</li>
 *   <li>Saldo eines Monats = Ist − Soll + Buchungen (Gutschriften wie Urlaub, Krank, Feiertag; Sonstiges auch als Abzug).</li>
 *   <li>Kontostand = Startsaldo + Summe der Salden aller ABGESCHLOSSENEN Monate (vor dem laufenden Monat, ab dem wirksamen
 *       Beginn bis höchstens zum Beschäftigt-bis-Monat). Monate ohne Einsätze zählen mit Ist 0.</li>
 *   <li>Der laufende Monat zählt nicht zum Kontostand; er zeigt Ist bisher, Soll und "voraussichtlich" (Ist bis heute plus
 *       geplante Einsätze bis Monatsende − Soll + Buchungen) sowie den Kontostand voraussichtlich zum Monatsende.</li>
 *   <li>Künftige Monate gehören nicht in die Liste.</li>
 * </ul>
 */
public final class Stundenkonto {

    /** Wochen pro Monat, wenn nichts anderes eingetragen ist (52 ÷ 12, auf zwei Stellen). */
    public static final BigDecimal STANDARD_WOCHEN = new BigDecimal("4.33");

    private static final BigDecimal SECHZIG = BigDecimal.valueOf(60);

    private Stundenkonto() {
    }

    /**
     * Ein Monat des Kontos.
     *
     * @param gutschriftMinuten Summe der Buchungen mit Datum in diesem Monat (Urlaub, Krank, Feiertag, Sonstiges)
     * @param restMinuten     nur im laufenden Monat: geplante, nicht ausgefallene Einsätze nach heute bis Monatsende
     * @param kontoMinuten    Konto nach diesem Monat (Startsaldo + alle Salden bis hierher); im laufenden Monat das Konto
     *                        voraussichtlich zum Monatsende
     */
    public record Monat(YearMonth monat, int sollMinuten, int istMinuten, int restMinuten, int gutschriftMinuten,
                        boolean laufend, int kontoMinuten, Anteil anteil) {

        /** Ohne anteiliges Soll (ein ganzer Monat). */
        public Monat(YearMonth monat, int sollMinuten, int istMinuten, int restMinuten, int gutschriftMinuten,
                     boolean laufend, int kontoMinuten) {
            this(monat, sollMinuten, istMinuten, restMinuten, gutschriftMinuten, laufend, kontoMinuten, null);
        }

        /** Stunden der noch kommenden, nicht ausgefallenen Einsätze bis Monatsende; nur im laufenden Monat, sonst 0. */
        public int geplantMinuten() {
            return laufend ? restMinuten : 0;
        }

        /** Die Rechnung des laufenden Monats geht sichtbar auf: Ist + Geplant + Gutschriften − Soll = Saldo (voraussichtlich). */
        public int saldoAnzeigeMinuten() {
            return laufend ? voraussichtlichMinuten() : saldoMinuten();
        }

        /**
         * Angerechnet = gearbeitete Stunden + Gutschriften; im laufenden Monat zählen die geplanten Einsätze bis Monatsende
         * dazu (Prognose), damit die Zeile aufgeht.
         */
        public int angerechnetMinuten() {
            return istMinuten + geplantMinuten() + gutschriftMinuten;
        }

        /** Differenz = Angerechnet − Vereinbart (das Soll). */
        public int differenzMinuten() {
            return angerechnetMinuten() - sollMinuten;
        }

        /** Tooltip von "Angerechnet": "0,18 h gearbeitet + 9,00 h Gutschriften" (+ " + 5,93 h geplant" im laufenden Monat). */
        public String angerechnetText() {
            return stundenText(istMinuten) + " gearbeitet" + (laufend ? " + " + stundenText(geplantMinuten()) + " geplant" : "")
                    + " + " + stundenText(gutschriftMinuten) + " Gutschriften";
        }

        /** Ist − Soll + Buchungen (im laufenden Monat mit dem Ist bis heute). */
        public int saldoMinuten() {
            return istMinuten - sollMinuten + gutschriftMinuten;
        }

        /** Ist bis heute plus geplante Einsätze bis Monatsende − Soll + Buchungen. */
        public int voraussichtlichMinuten() {
            return istMinuten + restMinuten - sollMinuten + gutschriftMinuten;
        }
    }

    /**
     * Das Soll eines Monats ist anteilig, wenn die Beschäftigung in dem Monat beginnt oder endet.
     *
     * @param tage      Tage der Beschäftigung in dem Monat
     * @param monatsTage Tage des Monats
     * @param von       erster Tag der Beschäftigung im Monat
     * @param bis       letzter Tag der Beschäftigung im Monat
     */
    public record Anteil(int tage, int monatsTage, LocalDate von, LocalDate bis) {

        /** "Anteilig: 30 von 31 Tagen seit 02.10." bzw. "... bis 15.10." bzw. "... vom 02.10. bis 15.10.". */
        public String text() {
            boolean ab = von.getDayOfMonth() > 1;
            boolean ende = bis.getDayOfMonth() < monatsTage;
            String zeitraum = ab && ende ? "vom " + kurz(von) + " bis " + kurz(bis) : ab ? "seit " + kurz(von)
                    : "bis " + kurz(bis);
            return "Anteilig: " + tage + " von " + monatsTage + " Tagen " + zeitraum; // das Datum endet schon mit einem Punkt
        }

        private static String kurz(LocalDate d) {
            return String.format("%02d.%02d.", d.getDayOfMonth(), d.getMonthValue());
        }
    }

    /** Der Anteil des Monats, in dem das Job-Profil beschäftigt ist; null bei einem ganzen Monat (oder ohne Beschäftigung). */
    public static Anteil anteil(YearMonth monat, LocalDate beginn, LocalDate bis) {
        if (beginn == null) {
            return null;
        }
        LocalDate von = beginn.isAfter(monat.atDay(1)) ? beginn : monat.atDay(1);
        LocalDate ende = bis != null && bis.isBefore(monat.atEndOfMonth()) ? bis : monat.atEndOfMonth();
        long tage = ende.toEpochDay() - von.toEpochDay() + 1;
        return tage <= 0 || tage == monat.lengthOfMonth() ? null : new Anteil((int) tage, monat.lengthOfMonth(), von, ende);
    }

    /**
     * Das Ergebnis.
     *
     * @param monate  die Monate, neueste zuerst; der laufende Monat (falls es ihn gibt) steht zuerst
     * @param laufend der laufende Monat; null, wenn das Job-Profil in diesem Monat nicht beschäftigt ist
     */
    public record Ergebnis(int sollProMonatMinuten, int startsaldoMinuten, List<Monat> monate, int kontostandMinuten,
                           Monat laufend, BigDecimal sollProWoche) {

        /** Kontostand voraussichtlich zum Monatsende; null ohne laufenden Monat. */
        public Integer kontoVoraussichtlichMinuten() {
            return laufend == null ? null : laufend.kontoMinuten();
        }
    }

    /** Gibt es ein Konto? Nur mit gesetzten (positiven) Soll-Stunden pro Woche. */
    public static boolean hatKonto(BigDecimal sollProWoche) {
        return sollProWoche != null && sollProWoche.signum() > 0;
    }

    // ---------- Soll ----------

    private static BigDecimal wochen(BigDecimal wochenProMonat) {
        return wochenProMonat == null || wochenProMonat.signum() <= 0 ? STANDARD_WOCHEN : wochenProMonat;
    }

    /** Soll eines ganzen Monats in Minuten: 16 h × 4,33 × 60 = 4.156,8 → 4.157. */
    public static int sollMinuten(BigDecimal sollProWoche, BigDecimal wochenProMonat) {
        return sollVoll(sollProWoche, wochenProMonat).setScale(0, RoundingMode.HALF_UP).intValueExact();
    }

    private static BigDecimal sollVoll(BigDecimal sollProWoche, BigDecimal wochenProMonat) {
        return sollProWoche.multiply(wochen(wochenProMonat)).multiply(SECHZIG);
    }

    /**
     * Soll eines Monats: im ersten und im letzten Monat der Beschäftigung anteilig nach Tagen, sonst voll; 0, wenn das
     * Job-Profil in dem Monat nicht beschäftigt ist.
     *
     * @param beginn wirksamer Beginn (null = kein Monat beschäftigt)
     * @param bis    Beschäftigt bis (null = laufend)
     */
    public static int sollImMonat(BigDecimal sollProWoche, BigDecimal wochenProMonat, YearMonth monat, LocalDate beginn,
                                  LocalDate bis) {
        if (beginn == null) {
            return 0;
        }
        LocalDate von = beginn.isAfter(monat.atDay(1)) ? beginn : monat.atDay(1);
        LocalDate ende = bis != null && bis.isBefore(monat.atEndOfMonth()) ? bis : monat.atEndOfMonth();
        long tage = ende.toEpochDay() - von.toEpochDay() + 1;
        if (tage <= 0) {
            return 0;
        }
        return sollVoll(sollProWoche, wochenProMonat).multiply(BigDecimal.valueOf(tage))
                .divide(BigDecimal.valueOf(monat.lengthOfMonth()), 0, RoundingMode.HALF_UP).intValueExact();
    }

    /** Das Monatsgehalt nach Soll-Stunden: Soll-Stunden × Wochen × Stundenlohn, HALF_UP auf zwei Stellen (jeden Monat gleich). */
    public static BigDecimal monatsgehaltNachSoll(BigDecimal sollProWoche, BigDecimal wochenProMonat,
                                                  BigDecimal stundenlohn) {
        return sollProWoche.multiply(wochen(wochenProMonat)).multiply(stundenlohn).setScale(2, RoundingMode.HALF_UP);
    }

    /** Stunden (mit Vorzeichen, bis zu zwei Nachkommastellen) in ganze Minuten, HALF_UP. */
    public static int minuten(BigDecimal stunden) {
        return stunden == null ? 0 : stunden.multiply(SECHZIG).setScale(0, RoundingMode.HALF_UP).intValueExact();
    }

    // ---------- Rechnung ----------

    /**
     * Rechnet das Konto.
     *
     * @param startsaldoMinuten Startsaldo (darf negativ sein)
     * @param beginn            wirksamer Beginn; null = noch keine Monate
     * @param bis               Beschäftigt bis; null = laufend
     * @param heute             heute (aus der Clock)
     * @param vorkommen         die Einsätze des Job-Profils (mit Serien und Ausnahmen; Ausgefallene zählen nicht)
     * @param buchungen         Summe der Buchungen in Minuten je Monat (nach dem Datum der Buchung)
     * @return das Ergebnis; null, wenn es kein Konto gibt (keine Soll-Stunden)
     */
    public static Ergebnis berechnen(BigDecimal sollProWoche, BigDecimal wochenProMonat, int startsaldoMinuten,
                                     LocalDate beginn, LocalDate bis, LocalDate heute, List<ArbeitVorkommen> vorkommen,
                                     Map<YearMonth, Integer> buchungen) {
        if (!hatKonto(sollProWoche)) {
            return null;
        }
        YearMonth aktuell = YearMonth.from(heute);
        YearMonth letzter = bis != null && YearMonth.from(bis).isBefore(aktuell) ? YearMonth.from(bis) : aktuell;
        List<Monat> chronologisch = new ArrayList<>();
        int konto = startsaldoMinuten;
        Monat laufend = null;
        if (beginn != null) {
            for (YearMonth m = YearMonth.from(beginn); !m.isAfter(letzter); m = m.plusMonths(1)) {
                int soll = sollImMonat(sollProWoche, wochenProMonat, m, beginn, bis);
                int ist = 0;
                int rest = 0;
                int krank = 0;
                for (ArbeitVorkommen v : vorkommen) {
                    if (v.ausgefallen() || !YearMonth.from(v.datum()).equals(m)) {
                        continue;
                    }
                    if (v.krank()) {
                        // Ein Krank-Einsatz gilt in voller Dauer als Gutschrift (nicht als Ist); nur vergangene zählen.
                        krank += v.datum().isAfter(heute) ? 0 : v.minuten();
                    } else if (v.datum().isAfter(heute)) {
                        rest += v.minuten();
                    } else {
                        ist += v.minuten();
                    }
                }
                int gutschrift = buchungen.getOrDefault(m, 0) + krank;
                boolean istLaufend = m.equals(aktuell);
                if (istLaufend) {
                    Monat voraus = new Monat(m, soll, ist, rest, gutschrift, true, 0);
                    laufend = new Monat(m, soll, ist, rest, gutschrift, true, konto + voraus.voraussichtlichMinuten(),
                            anteil(m, beginn, bis));
                    chronologisch.add(laufend);
                } else {
                    konto += ist - soll + gutschrift; // künftige Einsätze eines abgeschlossenen Monats gibt es nicht
                    chronologisch.add(new Monat(m, soll, ist, 0, gutschrift, false, konto, anteil(m, beginn, bis)));
                }
            }
        }
        Collections.reverse(chronologisch);
        int sollVoll = sollMinuten(sollProWoche, wochenProMonat);
        return new Ergebnis(sollVoll, startsaldoMinuten, List.copyOf(chronologisch), konto, laufend, sollProWoche);
    }

    /**
     * Die Warnung zu einem abgeschlossenen Monat ohne jeden Einsatz und ohne Buchung (er zählt voll als Minus), sonst null.
     * Höchstens zwei kurze Sätze: erst was nicht stimmt, dann was zu tun ist.
     */
    public static String warnung(Monat m) {
        if (m.laufend() || m.sollMinuten() == 0 || m.istMinuten() != 0 || m.gutschriftMinuten() != 0) {
            return null;
        }
        return "Keine Einsätze eingetragen. Das Konto stimmt nur, wenn alle Einsätze eingetragen sind.";
    }

    // ---------- Texte der Zusammenfassung ----------

    /**
     * Der Klartext-Satz zum Stand der abgeschlossenen Monate: "Du bist im Minus: 165,57 Stunden weniger gearbeitet als
     * vereinbart.", "Du bist im Plus: … mehr gearbeitet als vereinbart." oder "Dein Konto ist ausgeglichen."
     */
    public static String klartext(int standMinuten) {
        return switch (vorzeichen(standMinuten)) {
            case MINUS -> "Du bist im Minus: " + zahl(standMinuten) + " Stunden weniger gearbeitet als vereinbart.";
            case PLUS -> "Du bist im Plus: " + zahl(standMinuten) + " Stunden mehr gearbeitet als vereinbart.";
            case NULL -> "Dein Konto ist ausgeglichen.";
        };
    }

    /** "Voraussichtlich Ende Oktober: −219,73 h" (der Stand mit dem laufenden Monat und seinen geplanten Einsätzen). */
    public static String endeText(YearMonth monat, int standMinuten) {
        return "Voraussichtlich Ende " + ArbeitRechnung.monatName(monat.getMonth()) + ": " + vorzeichenText(standMinuten);
    }

    /** "Vereinbart: 16 Std./Woche = 69,28 h pro Monat". */
    public static String vereinbartText(BigDecimal sollProWoche, int sollProMonatMinuten) {
        return "Vereinbart: " + zahlOhneNullen(sollProWoche) + " Std./Woche = " + stundenText(sollProMonatMinuten)
                + " pro Monat";
    }

    // ---------- Anzeige ----------

    /** Vorzeichen eines Werts, für Farbe UND Zeichen (nie nur Farbe). */
    public enum Vorzeichen { PLUS, MINUS, NULL }

    public static Vorzeichen vorzeichen(int minuten) {
        return minuten > 0 ? Vorzeichen.PLUS : minuten < 0 ? Vorzeichen.MINUS : Vorzeichen.NULL;
    }

    private static DecimalFormat format() {
        return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.GERMANY));
    }

    /** Eine Zahl ohne überflüssige Nullen mit Komma: 16 → "16", 12,50 → "12,5". */
    public static String zahlOhneNullen(BigDecimal wert) {
        if (wert == null) {
            return "";
        }
        BigDecimal ohne = wert.stripTrailingZeros();
        return (ohne.scale() < 0 ? ohne.setScale(0) : ohne).toPlainString().replace('.', ',');
    }

    /** Stunden ohne Vorzeichen und ohne Einheit: "69,28". */
    public static String zahl(int minuten) {
        return format().format(ArbeitRechnung.stunden(Math.abs(minuten)));
    }

    /** Mit Vorzeichen, ohne Einheit: "+2,50", "−3,00" (echtes Minuszeichen), "0,00". */
    public static String vorzeichenZahl(int minuten) {
        return (switch (vorzeichen(minuten)) {
            case PLUS -> "+";
            case MINUS -> "−";
            case NULL -> "";
        }) + zahl(minuten);
    }

    /** Mit Vorzeichen und Einheit: "+2,50 h". */
    public static String vorzeichenText(int minuten) {
        return vorzeichenZahl(minuten) + " h";
    }

    /** Ohne Vorzeichen, mit Einheit: "69,28 h". */
    public static String stundenText(int minuten) {
        return zahl(minuten) + " h";
    }
}
