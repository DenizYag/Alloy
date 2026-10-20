package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Die Gehaltszahlung eines Gehalt-Jobs für einen Monat (Rechengrundlage der Statistik).
 *
 * @param betrag das Monatsgehalt
 * @param status Status der Zahlung (kein gespeicherter Status = GEPLANT)
 */
public record GehaltsMonat(Long jobId, YearMonth monat, BigDecimal betrag, ArbeitStatus status) {
}
