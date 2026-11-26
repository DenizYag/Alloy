package de.studienplaner.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Runde 10 (4.6, 4.8): Einnahmen aus den Stammdaten (BAföG, Kindergeld, Unterhalt), die im Monatsschnitt fehlen, weil sie nicht im
 * Kontoauszug stehen (rein, ohne JavaFX und Spring). Die EINE Regel gegen Doppelzählung: Steht in den letzten 92 Tagen eine Einnahme mit
 * passendem Text (z. B. „BAföG“, „Familienkasse“), kommt sie schon aus dem Kontoauszug und zählt hier nicht.
 */
public final class ZusatzEinnahmen {

    private static final List<String> BAFOEG = List.of("bafög", "bafoeg", "bafog");
    private static final List<String> KINDERGELD = List.of("kindergeld", "familienkasse");
    private static final List<String> UNTERHALT = List.of("unterhalt");

    private ZusatzEinnahmen() {
    }

    /** Was je Monat dazukommt (0, wenn nichts angegeben ist oder alles im Kontoauszug steht). */
    public static BigDecimal jeMonat(Stammdaten s, List<LebenRechnung.Buchung> buchungen, LocalDate heute) {
        Stammdaten.Mehr m = s.mehr();
        double summe = 0;
        boolean bafoegLaeuft = m.bafoegBis() == null || !m.bafoegBis().isBefore(heute);
        if (m.bafoegBetrag() != null && bafoegLaeuft && !imAuszug(buchungen, heute, BAFOEG)) {
            summe += m.bafoegBetrag();
        }
        SteuerWerte.Foerderung f = SteuerWerte.foerderung(heute.getYear());
        boolean kindergeldAlter = s.alter(heute).map(a -> a < f.kindergeldBisAlter()).orElse(true);
        if (Boolean.TRUE.equals(m.kindergeld()) && kindergeldAlter && !imAuszug(buchungen, heute, KINDERGELD)) {
            summe += f.kindergeld();
        }
        if (m.unterhalt() != null && !imAuszug(buchungen, heute, UNTERHALT)) {
            summe += m.unterhalt();
        }
        return BigDecimal.valueOf(summe).setScale(2, RoundingMode.HALF_UP);
    }

    /** Der Monatsschnitt mit diesen Einnahmen. */
    public static FinanzMuster.Schnitt mit(FinanzMuster.Schnitt schnitt, BigDecimal zusatz) {
        if (zusatz.signum() == 0) {
            return schnitt;
        }
        return new FinanzMuster.Schnitt(schnitt.einnahmen().add(zusatz), schnitt.ausgaben(), schnitt.saldo().add(zusatz), schnitt.monate());
    }

    private static boolean imAuszug(List<LebenRechnung.Buchung> buchungen, LocalDate heute, List<String> woerter) {
        return buchungen.stream().filter(LebenRechnung.Buchung::einnahme).filter(b -> !b.datum().isBefore(heute.minusDays(92)))
                .map(b -> ((b.notiz() == null ? "" : b.notiz()) + " " + b.rubrik()).toLowerCase(Locale.GERMAN))
                .anyMatch(t -> woerter.stream().anyMatch(t::contains));
    }
}
