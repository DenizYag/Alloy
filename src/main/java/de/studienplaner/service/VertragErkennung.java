package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Runde 16: mögliche Verträge aus vorhandenen Buchungen (reine Logik, Uhr als Parameter).
 * (a) monatliche Ausgabe ohne Laufzeit → „Laufzeit fehlt“; (b) einzelne Ausgaben mit gleichem Empfänger, ähnlichem Betrag (±10 %) und
 * etwa monatlichem Abstand (25–35 Tage), mindestens 3 in Folge und noch aktuell → „wiederkehrende Zahlung erkannt“.
 */
public final class VertragErkennung {

    public enum Grund { LAUFZEIT_FEHLT, ERKANNT }

    /**
     * @param schluessel stabil je Vorschlag (für „Ausblenden“); bei ERKANNT der Empfänger
     * @param eintragId  bei LAUFZEIT_FEHLT die monatliche Buchung, sonst null
     * @param seit       bei ERKANNT die erste Zahlung der Reihe, sonst Datum der Buchung
     * @param letzte     bei ERKANNT die letzte Zahlung der Reihe
     */
    public record Vorschlag(String schluessel, Grund grund, Long eintragId, String name, BigDecimal betrag, LocalDate seit, LocalDate letzte,
                            String rubrik, String notiz) { }

    static final int MIN_TAGE = 25;
    static final int MAX_TAGE = 35;
    static final int MIN_ANZAHL = 3;
    /** Eine Reihe gilt als laufend, wenn die letzte Zahlung höchstens so viele Tage zurückliegt. */
    static final int AKTUELL_TAGE = 50;
    private static final BigDecimal TOLERANZ = new BigDecimal("0.10");

    private VertragErkennung() {
    }

    public static List<Vorschlag> erkennen(List<LebenRechnung.Buchung> buchungen, Set<Long> vertragIds, Set<String> ausgeblendet, LocalDate heute) {
        List<Vorschlag> aus = new ArrayList<>();
        Set<String> monatlicheEmpfaenger = new java.util.HashSet<>();
        for (LebenRechnung.Buchung b : buchungen) {
            if (b.einnahme() || !FinanzKategorien.zaehlt(b)) {
                continue;
            }
            String text = text(b);
            if (b.monatlich()) {
                monatlicheEmpfaenger.add(FinanzMuster.schluessel(text));
                boolean beendet = b.monatlichBis() != null && b.monatlichBis().isBefore(heute.withDayOfMonth(1));
                String key = "L" + b.id();
                if (!vertragIds.contains(b.id()) && !beendet && !ausgeblendet.contains(key)) {
                    aus.add(new Vorschlag(key, Grund.LAUFZEIT_FEHLT, b.id(), FinanzMuster.wer(text), b.betrag().abs(), b.datum(), b.datum(),
                            b.rubrik(), b.notiz()));
                }
            }
        }
        var gruppen = buchungen.stream().filter(b -> !b.einnahme() && !b.monatlich() && FinanzKategorien.zaehlt(b)
                        && !FinanzMuster.schluessel(text(b)).isEmpty())
                .collect(java.util.stream.Collectors.groupingBy(b -> FinanzMuster.schluessel(text(b)), java.util.TreeMap::new,
                        java.util.stream.Collectors.toList()));
        gruppen.forEach((key, liste) -> {
            if (monatlicheEmpfaenger.contains(key) || ausgeblendet.contains("E" + key)) {
                return;
            }
            List<LebenRechnung.Buchung> reihe = reihe(liste);
            LebenRechnung.Buchung letzte = reihe.get(reihe.size() - 1);
            if (reihe.size() >= MIN_ANZAHL && ChronoUnit.DAYS.between(letzte.datum(), heute) <= AKTUELL_TAGE) {
                aus.add(new Vorschlag("E" + key, Grund.ERKANNT, null, FinanzMuster.wer(text(letzte)), letzte.betrag().abs(), reihe.get(0).datum(),
                        letzte.datum(), letzte.rubrik(), letzte.notiz()));
            }
        });
        return aus;
    }

    /** Die letzte zusammenhängende Reihe (Abstand 25–35 Tage, Betrag ±10 % zum Vorgänger); Buchungen näher als 25 Tage zählen nicht mit. */
    private static List<LebenRechnung.Buchung> reihe(List<LebenRechnung.Buchung> liste) {
        List<LebenRechnung.Buchung> sortiert = liste.stream().sorted(Comparator.comparing(LebenRechnung.Buchung::datum)).toList();
        List<LebenRechnung.Buchung> reihe = new ArrayList<>();
        for (LebenRechnung.Buchung b : sortiert) {
            if (reihe.isEmpty()) {
                reihe.add(b);
                continue;
            }
            LebenRechnung.Buchung vor = reihe.get(reihe.size() - 1);
            long tage = ChronoUnit.DAYS.between(vor.datum(), b.datum());
            if (tage < MIN_TAGE) {
                continue;
            }
            if (tage <= MAX_TAGE && aehnlich(vor.betrag().abs(), b.betrag().abs())) {
                reihe.add(b);
            } else {
                reihe.clear();
                reihe.add(b);
            }
        }
        return reihe;
    }

    private static boolean aehnlich(BigDecimal a, BigDecimal b) {
        return a.subtract(b).abs().compareTo(a.multiply(TOLERANZ)) <= 0;
    }

    private static String text(LebenRechnung.Buchung b) {
        return b.notiz() != null && !b.notiz().isBlank() ? b.notiz() : b.rubrik();
    }
}
