package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Eine Buchung im Stundenkonto eines Job-Profils (Tabelle "stundenkonto_buchung"): Urlaub, Krank oder Feiertag als
 * Gutschrift, "Sonstiges" mit freiem Vorzeichen. Es sind beliebig viele Buchungen pro Monat möglich; sie zählen im Monat
 * ihres Datums. Der Grund steht als Text (keine Enum-Spalte, damit spätere Gründe nie an einer Datenbankregel scheitern).
 */
@Entity
@Table(name = "stundenkonto_buchung")
public class StundenkontoBuchung {

    public static final int MAX_KOMMENTAR_LAENGE = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(nullable = false)
    private LocalDate datum;

    @Column(nullable = false, length = 50)
    private String grund;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal stunden;

    @Column(length = MAX_KOMMENTAR_LAENGE)
    private String kommentar;

    /** Für JPA. */
    protected StundenkontoBuchung() {
    }

    public StundenkontoBuchung(Long jobId, LocalDate datum, BuchungsGrund grund, BigDecimal stunden, String kommentar) {
        this.jobId = jobId;
        setzen(datum, grund, stunden, kommentar);
    }

    public void setzen(LocalDate datum, BuchungsGrund grund, BigDecimal stunden, String kommentar) {
        this.datum = datum;
        this.grund = grund.name();
        this.stunden = stunden;
        this.kommentar = kommentar;
    }

    public Long getId() { return id; }
    public Long getJobId() { return jobId; }
    public LocalDate getDatum() { return datum; }
    public YearMonth getMonat() { return YearMonth.from(datum); }
    public BuchungsGrund getGrund() { return BuchungsGrund.valueOf(grund); }
    public BigDecimal getStunden() { return stunden; }
    public String getKommentar() { return kommentar; }
}
