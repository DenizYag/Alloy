package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Runde 13b (rein, ohne JavaFX und Spring): Welche offenen Posten eines Lohn-Jobs bezahlt ein Eingang? Gesucht wird die Teilmenge, deren Summe
 * dem Eingang entspricht:
 * <ul>
 *   <li>exakt auf den Cent; sonst die mit der kleinsten Abweichung, höchstens {@link #toleranz} (1 % des Eingangs, mindestens 1 €);</li>
 *   <li>bei gleicher Abweichung die mit den älteren Posten (die Liste ist älteste zuerst);</li>
 *   <li>betrachtet werden nur die {@link #GRENZE} ältesten Posten (2^20 Teilmengen, bleibt unter einer Sekunde); neuere stehen nur zur Wahl.</li>
 * </ul>
 * Ohne passende Teilmenge ist der Vorschlag leer: Der Dialog zeigt alle offenen Posten, keiner ist gewählt.
 */
public final class LohnTeilsumme {

    /** So viele Posten (die ältesten) gehen in die Suche. */
    public static final int GRENZE = 20;
    static final BigDecimal TOLERANZ_ANTEIL = new BigDecimal("0.01");
    static final BigDecimal TOLERANZ_MIN = BigDecimal.ONE;

    /** Ein offener Posten: ein Einsatz (Eintrag und sein Vorkommen-Tag für den Status), angezeigt mit Datum und Betrag. */
    public record Posten(Long eintragId, LocalDate vorkommen, LocalDate datum, BigDecimal betrag) { }

    /** Was der Dialog zeigt: die Buchung, alle offenen Posten (älteste zuerst) und die vorgewählten. */
    public record Vorschlag(Long buchungId, Long jobId, String jobName, LocalDate datum, BigDecimal betrag, List<Posten> offen,
                            List<Posten> gewaehlt) { }

    private LohnTeilsumme() {
    }

    public static BigDecimal toleranz(BigDecimal eingang) {
        return eingang.abs().multiply(TOLERANZ_ANTEIL).max(TOLERANZ_MIN);
    }

    /** Die vorgeschlagenen Posten (Teil von {@code offen}, älteste zuerst); leer, wenn keine Teilmenge in die Toleranz passt. */
    public static List<Posten> suchen(List<Posten> offen, BigDecimal eingang) {
        int n = Math.min(offen.size(), GRENZE);
        long[] cent = new long[n];
        for (int i = 0; i < n; i++) {
            cent[i] = cent(offen.get(i).betrag());
        }
        long ziel = cent(eingang);
        long erlaubt = cent(toleranz(eingang));
        long beste = -1;
        long besteAbweichung = Long.MAX_VALUE;
        // Bit i = Posten i (0 = ältester): aufsteigend durchlaufen heißt, bei gleicher Abweichung gewinnt die kleinere Zahl = ältere Posten.
        for (long maske = 1; maske < 1L << n; maske++) {
            long summe = 0;
            for (int i = 0; i < n; i++) {
                if ((maske & 1L << i) != 0) {
                    summe += cent[i];
                }
            }
            long abweichung = Math.abs(summe - ziel);
            if (abweichung < besteAbweichung) {
                besteAbweichung = abweichung;
                beste = maske;
                if (abweichung == 0) {
                    break;
                }
            }
        }
        List<Posten> gewaehlt = new ArrayList<>();
        if (beste > 0 && besteAbweichung <= erlaubt) {
            for (int i = 0; i < n; i++) {
                if ((beste & 1L << i) != 0) {
                    gewaehlt.add(offen.get(i));
                }
            }
        }
        return gewaehlt;
    }

    public static BigDecimal summe(List<Posten> posten) {
        return posten.stream().map(Posten::betrag).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static long cent(BigDecimal betrag) {
        return betrag.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact();
    }
}
