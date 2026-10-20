package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.YearMonth;

/**
 * Status der monatlichen Gehaltszahlung eines Gehalt-Jobs (Tabelle "job_monat_status"). Kein Eintrag bedeutet
 * GEPLANT; wird wieder GEPLANT gewählt, wird die Zeile gelöscht.
 */
@Entity
@Table(name = "job_monat_status", uniqueConstraints = @UniqueConstraint(columnNames = {"job_id", "jahr", "monat"}))
public class JobMonatStatus {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(nullable = false)
    private int jahr;

    @Column(nullable = false)
    private int monat;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50, nullable = false)
    private ArbeitStatus status;

    // Daten der Status (neue nullable Spalten).
    @Column(name = "fertig_am")
    private java.time.LocalDate fertigAm;
    @Column(name = "abgeschickt_am")
    private java.time.LocalDate abgeschicktAm;
    @Column(name = "erhalten_am")
    private java.time.LocalDate erhaltenAm;

    /** Für JPA. */
    protected JobMonatStatus() {
    }

    public JobMonatStatus(Long jobId, YearMonth monat, ArbeitStatus status) {
        this.jobId = jobId;
        this.jahr = monat.getYear();
        this.monat = monat.getMonthValue();
        this.status = status;
    }

    public Long getId() { return id; }
    public Long getJobId() { return jobId; }
    public YearMonth getJahrMonat() { return YearMonth.of(jahr, monat); }
    public ArbeitStatus getStatus() { return status; }
    public void setStatus(ArbeitStatus status) { this.status = status; }
    public java.time.LocalDate getFertigAm() { return fertigAm; }
    public java.time.LocalDate getAbgeschicktAm() { return abgeschicktAm; }
    public java.time.LocalDate getErhaltenAm() { return erhaltenAm; }
    public void setDaten(java.time.LocalDate fertig, java.time.LocalDate abgeschickt, java.time.LocalDate erhalten) {
        this.fertigAm = fertig;
        this.abgeschicktAm = abgeschickt;
        this.erhaltenAm = erhalten;
    }
}
