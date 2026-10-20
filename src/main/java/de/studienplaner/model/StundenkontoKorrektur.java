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
 * Eine Korrektur des Stundenkontos für einen Monat (Tabelle "stundenkonto_korrektur"), z. B. Urlaub oder Krankheit:
 * Stunden mit Vorzeichen, die zum Saldo des Monats addiert werden. Pro Job-Profil und Monat gibt es höchstens eine.
 * Wert 0 bedeutet: keine Korrektur (die Zeile wird gelöscht).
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
