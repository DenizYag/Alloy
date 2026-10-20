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

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Status eines einzelnen Vorkommens eines Arbeitstermins (Tabelle "arbeitsstatus"). Kein Eintrag bedeutet GEPLANT;
 * wird wieder GEPLANT gewählt, wird die Zeile gelöscht. Der KalenderService löscht die Zeilen mit dem Eintrag.
 */
@Entity
@Table(name = "arbeitsstatus", uniqueConstraints = @UniqueConstraint(columnNames = {"eintrag_id", "vorkommen_datum"}))
public class ArbeitStatusEintrag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "eintrag_id", nullable = false)
    private Long eintragId;

    @Column(name = "vorkommen_datum", nullable = false)
    private LocalDate vorkommenDatum;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50, nullable = false)
    private ArbeitStatus status;

    @Column(name = "geaendert_am")
    private LocalDateTime geaendertAm;

    // Daten der Status (neue nullable Spalten); leer, wenn ein Status übersprungen oder zurückgesetzt wurde.
    @Column(name = "fertig_am")
    private LocalDate fertigAm;
    @Column(name = "abgeschickt_am")
    private LocalDate abgeschicktAm;
    @Column(name = "erhalten_am")
    private LocalDate erhaltenAm;

    /** Für JPA. */
    protected ArbeitStatusEintrag() {
    }

    public ArbeitStatusEintrag(Long eintragId, LocalDate vorkommenDatum, ArbeitStatus status,
                               LocalDateTime geaendertAm) {
        this.eintragId = eintragId;
        this.vorkommenDatum = vorkommenDatum;
        this.status = status;
        this.geaendertAm = geaendertAm;
    }

    public Long getId() { return id; }
    public Long getEintragId() { return eintragId; }
    public LocalDate getVorkommenDatum() { return vorkommenDatum; }
    public ArbeitStatus getStatus() { return status; }
    public void setStatus(ArbeitStatus status, LocalDateTime geaendertAm) {
        this.status = status;
        this.geaendertAm = geaendertAm;
    }
    public LocalDateTime getGeaendertAm() { return geaendertAm; }
    public LocalDate getFertigAm() { return fertigAm; }
    public LocalDate getAbgeschicktAm() { return abgeschicktAm; }
    public LocalDate getErhaltenAm() { return erhaltenAm; }
    public void setDaten(LocalDate fertig, LocalDate abgeschickt, LocalDate erhalten) {
        this.fertigAm = fertig;
        this.abgeschicktAm = abgeschickt;
        this.erhaltenAm = erhalten;
    }
}
