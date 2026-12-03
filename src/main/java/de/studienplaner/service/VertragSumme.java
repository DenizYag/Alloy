package de.studienplaner.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Runde 15c: Mini-Statistik der Verträge (rein). Gekündigte Verträge zählen nicht mit. */
public final class VertragSumme {

    /** @param naechste Stand mit der nächsten Kündigungsfrist, null wenn kein laufender Vertrag */
    public record Summe(int anzahl, BigDecimal proMonat, BigDecimal proJahr, VertragsFrist.Stand naechste) { }

    private VertragSumme() {
    }

    /** @param staende nach Frist sortiert ({@link VertragsFrist#staende}); @param betraege Monatsbetrag je Vertrags-Id */
    public static Summe von(List<VertragsFrist.Stand> staende, Map<Long, BigDecimal> betraege) {
        var laufend = staende.stream().filter(s -> s.vertrag().gekuendigt() == null).toList();
        BigDecimal monat = laufend.stream().map(s -> betraege.getOrDefault(s.vertrag().id(), BigDecimal.ZERO)).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Summe(laufend.size(), monat, monat.multiply(BigDecimal.valueOf(12)), laufend.isEmpty() ? null : laufend.get(0));
    }
}
