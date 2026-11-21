package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Runde 9 (6W): ein Artikel der Wishlist (Lifestyle › Finanzen › Wishlist): Name, Preis, optional Link, Wunschpreis, Kaufdatum, schon gespart,
 * Reihenfolge. Die Profil-Nummer ist keine Verknüpfung; die Zeilen gehen mit dem Profil (ProfilDaten).
 */
@Entity
@Table(name = "wunsch")
public class Wunsch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "name", nullable = false, length = 80)
    private String name;

    @Column(name = "link", length = 500)
    private String link;

    @Column(name = "preis", precision = 12, scale = 2)
    private BigDecimal preis;

    @Column(name = "wunschpreis", precision = 12, scale = 2)
    private BigDecimal wunschpreis;

    @Column(name = "kaufdatum")
    private LocalDate kaufdatum;

    @Column(name = "gespart", precision = 12, scale = 2)
    private BigDecimal gespart;

    @Column(name = "reihenfolge")
    private Integer reihenfolge;

    protected Wunsch() {
    }

    public Wunsch(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLink() { return link; }
    public void setLink(String link) { this.link = link; }
    public BigDecimal getPreis() { return preis; }
    public void setPreis(BigDecimal preis) { this.preis = preis; }
    public BigDecimal getWunschpreis() { return wunschpreis; }
    public void setWunschpreis(BigDecimal wunschpreis) { this.wunschpreis = wunschpreis; }
    public LocalDate getKaufdatum() { return kaufdatum; }
    public void setKaufdatum(LocalDate kaufdatum) { this.kaufdatum = kaufdatum; }
    public BigDecimal getGespart() { return gespart; }
    public void setGespart(BigDecimal gespart) { this.gespart = gespart; }
    public Integer getReihenfolge() { return reihenfolge; }
    public void setReihenfolge(Integer reihenfolge) { this.reihenfolge = reihenfolge; }
}
