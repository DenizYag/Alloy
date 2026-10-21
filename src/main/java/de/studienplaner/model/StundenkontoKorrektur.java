package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Die Korrektur des Stundenkontos aus Runde 13 (Tabelle "stundenkonto_korrektur"). Seit Runde 14 gibt es stattdessen
 * Buchungen ({@link StundenkontoBuchung}); vorhandene Zeilen werden beim Start einmal als Buchung übernommen
 * (StundenkontoUebernahme) und bleiben als Altbestand liegen. Neue Korrekturen entstehen nicht mehr.
 */
@Entity
@Table(name = "stundenkonto_korrektur", uniqueConstraints = @UniqueConstraint(columnNames = {"job_id", "jahr", "monat"}))
public class StundenkontoKorrektur {

    public static final int MAX_KOMMENTAR_LAENGE = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(nullable = false)
    private int jahr;

    @Column(nullable = false)
    private int monat;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal stunden;

    @Column(length = MAX_KOMMENTAR_LAENGE)
    private String kommentar;

    // Neue nullable Spalte: true, sobald die Zeile als Buchung (Grund "Sonstiges") übernommen wurde. Die Zeile selbst bleibt
    // bestehen (nichts wird gelöscht); die Markierung verhindert, dass sie ein zweites Mal übernommen wird.
    @Column(name = "uebernommen")
    private Boolean uebernommen;

    /** Für JPA. */
    protected StundenkontoKorrektur() {
    }

    public StundenkontoKorrektur(Long jobId, YearMonth monat, BigDecimal stunden, String kommentar) {
        this.jobId = jobId;
        this.jahr = monat.getYear();
        this.monat = monat.getMonthValue();
        this.stunden = stunden;
        this.kommentar = kommentar;
    }

    public Long getId() { return id; }
    public Long getJobId() { return jobId; }
    public YearMonth getMonat() { return YearMonth.of(jahr, monat); }
    public BigDecimal getStunden() { return stunden; }
    public void setStunden(BigDecimal stunden) { this.stunden = stunden; }
    public String getKommentar() { return kommentar; }
    public void setKommentar(String kommentar) { this.kommentar = kommentar; }
}
