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

/**
 * Ein Eintrag im Kalorien-Tracker (Lifestyle, Gewicht › Ernährung): Datum, was, Kalorien, optional Eiweiß, Kohlenhydrate, Fett in Gramm.
 * Nur lokal, nie in Logs. Die Profil-Nummer ist keine Verknüpfung; die Zeilen gehen mit dem Profil ({@code ProfilDaten}).
 */
@Entity
@Table(name = "essen_eintrag", indexes = @Index(name = "ix_essen_eintrag_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class EssenEintrag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "datum", nullable = false)
    private LocalDate datum;

    @Column(name = "name", length = 200)
    private String name;

    @Column(name = "kcal", nullable = false)
    private int kcal;

    @Column(name = "eiweiss", precision = 6, scale = 1)
    private BigDecimal eiweiss;

    @Column(name = "kohlenhydrate", precision = 6, scale = 1)
    private BigDecimal kohlenhydrate;

    @Column(name = "fett", precision = 6, scale = 1)
    private BigDecimal fett;

    /** Für JPA. */
    protected EssenEintrag() {
    }

    public EssenEintrag(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public LocalDate getDatum() { return datum; }
    public void setDatum(LocalDate datum) { this.datum = datum; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getKcal() { return kcal; }
    public void setKcal(int kcal) { this.kcal = kcal; }
    public BigDecimal getEiweiss() { return eiweiss; }
    public void setEiweiss(BigDecimal eiweiss) { this.eiweiss = eiweiss; }
    public BigDecimal getKohlenhydrate() { return kohlenhydrate; }
    public void setKohlenhydrate(BigDecimal kohlenhydrate) { this.kohlenhydrate = kohlenhydrate; }
    public BigDecimal getFett() { return fett; }
    public void setFett(BigDecimal fett) { this.fett = fett; }
}
