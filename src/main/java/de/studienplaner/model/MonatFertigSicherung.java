package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Sicherung für "Rückgängig" bei der Sammelaktion einer Gehalt-Monatszeile (Tabelle "monat_fertig_sicherung", neu und additiv):
 * Setzt "Fertig" (oder "Erhalten") die Einsätze eines Monats auf Fertig, steht hier je geändertem Einsatz sein Status und seine
 * Status-Daten von VORHER. "Geplant" stellt danach genau das wieder her und löscht die Sicherung. Je Einsatz gibt es höchstens eine
 * Sicherung: eine ältere bleibt erhalten, damit eine zweite Sammelaktion den ursprünglichen Zustand nicht überschreibt.
 */
@Entity
@Table(name = "monat_fertig_sicherung")
public class MonatFertigSicherung {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(nullable = false)
    private int jahr;

    @Column(nullable = false)
    private int monat;

    @Column(name = "eintrag_id", nullable = false)
    private Long eintragId;

    /** Das Vorkommen (sein ursprünglicher Tag, wie beim Status). */
    @Column(name = "vorkommen_datum", nullable = false)
    private LocalDate vorkommenDatum;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "vorheriger_status", length = 50, nullable = false)
    private ArbeitStatus vorherigerStatus;

    @Column(name = "vorher_fertig_am")
    private LocalDate vorherFertigAm;
    @Column(name = "vorher_abgeschickt_am")
    private LocalDate vorherAbgeschicktAm;
    @Column(name = "vorher_erhalten_am")
    private LocalDate vorherErhaltenAm;

    /** Für JPA. */
    protected MonatFertigSicherung() {
    }

    public MonatFertigSicherung(Long jobId, YearMonth monat, Long eintragId, LocalDate vorkommenDatum,
                                ArbeitStatus vorherigerStatus, LocalDate fertigAm, LocalDate abgeschicktAm,
                                LocalDate erhaltenAm) {
        this.jobId = jobId;
        this.jahr = monat.getYear();
        this.monat = monat.getMonthValue();
        this.eintragId = eintragId;
        this.vorkommenDatum = vorkommenDatum;
        this.vorherigerStatus = vorherigerStatus;
        this.vorherFertigAm = fertigAm;
        this.vorherAbgeschicktAm = abgeschicktAm;
        this.vorherErhaltenAm = erhaltenAm;
    }

    public Long getId() { return id; }
    public Long getJobId() { return jobId; }
    public Long getEintragId() { return eintragId; }
    public LocalDate getVorkommenDatum() { return vorkommenDatum; }
    public ArbeitStatus getVorherigerStatus() { return vorherigerStatus; }
    public LocalDate getVorherFertigAm() { return vorherFertigAm; }
    public LocalDate getVorherAbgeschicktAm() { return vorherAbgeschicktAm; }
    public LocalDate getVorherErhaltenAm() { return vorherErhaltenAm; }
}
