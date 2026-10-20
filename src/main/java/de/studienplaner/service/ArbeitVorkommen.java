package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Verguetung;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Ein Einsatz als reine Rechengrundlage für die Statistik (ohne Datenbank).
 *
 * @param verguetung   null bei "Ohne Job-Profil"
 * @param stundenlohn  nur bei LOHN: der Betrag je Einheit
 * @param einheitMinuten Länge der Einheit in Minuten (null = 60)
 * @param minuten      Dauer in Minuten (0 ohne Uhrzeit)
 * @param status       Status des Einsatzes; bei Gehalt-Job-Profile unbenutzt (der Status liegt am Monat)
 */
public record ArbeitVorkommen(Long eintragId, LocalDate datum, Long jobId, Verguetung verguetung,
                              BigDecimal stundenlohn, Integer einheitMinuten, int minuten, ArbeitStatus status) {

    /** Ohne Einheit (Stundenlohn). */
    public ArbeitVorkommen(Long eintragId, LocalDate datum, Long jobId, Verguetung verguetung, BigDecimal stundenlohn,
                           int minuten, ArbeitStatus status) {
        this(eintragId, datum, jobId, verguetung, stundenlohn, null, minuten, status);
    }

    /** Der Verdienst dieses Einsatzes: nur bei Lohn (Minuten ÷ Einheit × Betrag), sonst null. */
    public BigDecimal verdienst() {
        if (verguetung != Verguetung.LOHN || stundenlohn == null) {
            return null;
        }
        return ArbeitRechnung.lohn(minuten, stundenlohn, einheitMinuten);
    }

    /** Hat der Einsatz einen eigenen Status? (Nicht bei Gehalt-Job-Profile.) */
    public boolean hatEigenenStatus() {
        return verguetung != Verguetung.GEHALT;
    }

    /** Ausgefallen: zählt in keiner Statistik. */
    public boolean ausgefallen() {
        return status == ArbeitStatus.AUSGEFALLEN;
    }
}
