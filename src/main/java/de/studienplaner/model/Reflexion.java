package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;

/**
 * Runde 15: die Tagesreflexion, ein Eintrag je Tag: Stimmung 1 bis 5, „Was lief gut“, „Was mache ich morgen“. Gesundheitsnah: nur lokal,
 * nie in Logs oder Meldungen. Die Zeilen gehen mit dem Profil (ProfilDaten).
 */
@Entity
@Table(name = "reflexion", indexes = @Index(name = "ix_reflexion_profil", columnList = "studiengang_id"),
        uniqueConstraints = @UniqueConstraint(name = "uk_reflexion_tag", columnNames = {"studiengang_id", "datum"}))
public class Reflexion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "datum", nullable = false)
    private LocalDate tag;

    @Column(name = "stimmung")
    private Integer stimmung;

    @Column(name = "gut", length = 500)
    private String gut;

    @Column(name = "morgen", length = 500)
    private String morgen;

    /** „Was war objektiv schwach?“; null bei alten Einträgen. */
    @Column(name = "schwach", length = 500)
    private String schwach;

    /** Für JPA. */
    protected Reflexion() {
    }

    public Reflexion(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public LocalDate getTag() { return tag; }
    public void setTag(LocalDate tag) { this.tag = tag; }
    public Integer getStimmung() { return stimmung; }
    public void setStimmung(Integer stimmung) { this.stimmung = stimmung; }
    public String getGut() { return gut; }
    public void setGut(String gut) { this.gut = gut; }
    public String getMorgen() { return morgen; }
    public void setMorgen(String morgen) { this.morgen = morgen; }
    public String getSchwach() { return schwach; }
    public void setSchwach(String schwach) { this.schwach = schwach; }
}
