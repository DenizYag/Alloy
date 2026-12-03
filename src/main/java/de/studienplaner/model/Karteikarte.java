package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDate;

/**
 * Runde 15 (9): eine Karteikarte (Lern-Planer, Reiter Karteikarten): Vorder- und Rückseite, Modul, Leitner-Fach und nächste Fälligkeit.
 * Profil- und Modul-Nummer sind keine Verknüpfungen; die Zeilen gehen mit dem Profil (ProfilDaten). Ein gelöschtes Modul lässt die Karte
 * stehen, sie zählt dann als „ohne Modul“.
 */
@Entity
@Table(name = "karteikarte", indexes = @Index(name = "ix_karteikarte_profil", columnList = "studiengang_id"))
public class Karteikarte {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "modul_id")
    private Long modulId;

    @Column(name = "vorderseite", length = 500)
    private String vorderseite;

    @Column(name = "rueckseite", length = 1000)
    private String rueckseite;

    @Column(name = "fach")
    private Integer fach;

    @Column(name = "faellig")
    private LocalDate faellig;

    /** Für JPA. */
    protected Karteikarte() {
    }

    public Karteikarte(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public Long getModulId() { return modulId; }
    public void setModulId(Long modulId) { this.modulId = modulId; }
    public String getVorderseite() { return vorderseite; }
    public void setVorderseite(String vorderseite) { this.vorderseite = vorderseite; }
    public String getRueckseite() { return rueckseite; }
    public void setRueckseite(String rueckseite) { this.rueckseite = rueckseite; }
    public Integer getFach() { return fach; }
    public void setFach(Integer fach) { this.fach = fach; }
    public LocalDate getFaellig() { return faellig; }
    public void setFaellig(LocalDate faellig) { this.faellig = faellig; }
}
