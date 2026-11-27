package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Runde 9 (6W): ein Preis eines Wunsches an einem Tag; Quelle HAND (eingetragen) oder ABRUF (von der Shop-Seite gelesen). */
@Entity
@Table(name = "wunsch_preis", indexes = @Index(name = "ix_wunsch_preis_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class WunschPreis {

    public static final String HAND = "HAND";
    public static final String ABRUF = "ABRUF";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "wunsch_id", nullable = false)
    private Long wunschId;

    @Column(name = "datum", nullable = false)
    private LocalDate datum;

    @Column(name = "preis", precision = 12, scale = 2, nullable = false)
    private BigDecimal preis;

    @Column(name = "quelle", length = 10)
    private String quelle;

    protected WunschPreis() {
    }

    public WunschPreis(Long studiengangId, Long wunschId, LocalDate datum, BigDecimal preis, String quelle) {
        this.studiengangId = studiengangId;
        this.wunschId = wunschId;
        this.datum = datum;
        this.preis = preis;
        this.quelle = quelle;
    }

    public Long getId() { return id; }
    public Long getWunschId() { return wunschId; }
    public LocalDate getDatum() { return datum; }
    public BigDecimal getPreis() { return preis; }
    public void setPreis(BigDecimal preis) { this.preis = preis; }
    public String getQuelle() { return quelle; }
    public void setQuelle(String quelle) { this.quelle = quelle; }
}
