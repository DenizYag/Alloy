package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/**
 * Phase 2 (A3): der Wochenrückblick „Deine Woche“ (rein, ohne JavaFX und Spring). Ab Montag zeigt das Menü einmal je Kalenderwoche die
 * letzte Woche (Montag bis Sonntag) im Vergleich zur Woche davor, bis man ihn schließt. Ohne jede Zahl in beiden Wochen kommt er nicht.
 */
public final class WochenRueckblick {

    /** Zahlen einer Woche; {@code budget} = anteiliges Monatsbudget (null = keins). */
    public record Woche(LocalDate montag, int lernMinuten, int erledigt, int arbeitMinuten, BigDecimal ausgaben, BigDecimal budget) { }

    /** Welche Zeilen sichtbar sind (nur sichtbare Bereiche). */
    public record Sichtbar(boolean lernen, boolean erledigt, boolean arbeit, boolean finanzen) { }

    /** @param besser true = grün, false = rot, null = neutral (die Richtung steht immer auch als ▲/▼ im Text) */
    public record Zeile(String titel, String wert, String vergleich, Boolean besser) { }

    public record Inhalt(String untertitel, List<Zeile> zeilen) { }

    private WochenRueckblick() {
    }

    /** Die Kalenderwoche eines Tages, z. B. „2026-W48“ (so wird „geschlossen“ gemerkt). */
    public static String schluessel(LocalDate tag) {
        return tag.get(IsoFields.WEEK_BASED_YEAR) + "-W" + tag.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
    }

    /** Zeigen? Nicht, wenn er in dieser Woche schon geschlossen wurde. */
    public static boolean zeigen(LocalDate heute, String geschlossen) {
        return !schluessel(heute).equals(geschlossen);
    }

    /** Montag der letzten abgeschlossenen Woche. */
    public static LocalDate letzterMontag(LocalDate heute) {
        return heute.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1);
    }

    /** Ausgaben (ohne Umbuchung und Sparen, mit wiederkehrenden Buchungen) vom ersten bis zum letzten Tag einschließlich. */
    public static BigDecimal ausgaben(List<LebenRechnung.Buchung> alle, LocalDate von, LocalDate bis) {
        BigDecimal summe = BigDecimal.ZERO;
        for (YearMonth m = YearMonth.from(von); !m.isAfter(YearMonth.from(bis)); m = m.plusMonths(1)) {
            for (LebenRechnung.Buchung b : LebenRechnung.monat(alle, m).buchungen()) {
                if (!b.einnahme() && FinanzKategorien.zaehlt(b) && !b.datum().isBefore(von) && !b.datum().isAfter(bis)) {
                    summe = summe.add(b.betrag());
                }
            }
        }
        return summe;
    }

    /** Die Zeilen; null, wenn in beiden Wochen nichts gezählt wurde. */
    public static Inhalt inhalt(Woche letzte, Woche davor, Sichtbar s) {
        List<Zeile> zeilen = new ArrayList<>();
        boolean etwas = false;
        if (s.lernen()) {
            int d = letzte.lernMinuten() - davor.lernMinuten();
            zeilen.add(new Zeile(MotivationText.LERNZEIT, ArbeitRechnung.stundenText(letzte.lernMinuten()),
                    MotivationText.vergleich(Integer.signum(d), ArbeitRechnung.stundenText(Math.abs(d))), d == 0 ? null : d > 0));
            etwas |= letzte.lernMinuten() + davor.lernMinuten() > 0;
        }
        if (s.erledigt()) {
            int d = letzte.erledigt() - davor.erledigt();
            zeilen.add(new Zeile(MotivationText.ERLEDIGT, MotivationText.erledigt(letzte.erledigt()),
                    MotivationText.vergleich(Integer.signum(d), String.valueOf(Math.abs(d))), d == 0 ? null : d > 0));
            etwas |= letzte.erledigt() + davor.erledigt() > 0;
        }
        if (s.arbeit()) {
            int d = letzte.arbeitMinuten() - davor.arbeitMinuten();
            zeilen.add(new Zeile(MotivationText.ARBEIT, ArbeitRechnung.stundenText(letzte.arbeitMinuten()),
                    MotivationText.vergleich(Integer.signum(d), ArbeitRechnung.stundenText(Math.abs(d))), null));
            etwas |= letzte.arbeitMinuten() + davor.arbeitMinuten() > 0;
        }
        if (s.finanzen()) {
            BigDecimal d = letzte.ausgaben().subtract(davor.ausgaben());
            Boolean besser = letzte.budget() != null && letzte.budget().signum() > 0
                    ? Boolean.valueOf(letzte.ausgaben().compareTo(letzte.budget()) <= 0) : d.signum() == 0 ? null : Boolean.valueOf(d.signum() < 0);
            zeilen.add(new Zeile(MotivationText.AUSGABEN, MotivationText.ausgaben(letzte.ausgaben(), letzte.budget()),
                    MotivationText.vergleich(d.signum(), ArbeitRechnung.geld(d.abs())), besser));
            etwas |= letzte.ausgaben().signum() != 0 || davor.ausgaben().signum() != 0;
        }
        if (!etwas) {
            return null;
        }
        return new Inhalt(MotivationText.wocheUntertitel(letzte.montag(), letzte.montag().plusDays(6)), zeilen);
    }
}
