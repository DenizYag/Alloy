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
 * Runde 15: ein Ziel mit Zieldatum, optional einem Modul (bestanden = erreicht) und Teilschritten ({@link ZielSchritt}). „Erreicht“ setzt
 * der Nutzer von Hand. Die Profil-Nummer ist keine Verknüpfung; die Zeilen gehen mit dem Profil (ProfilDaten).
 */
@Entity
@Table(name = "ziel", indexes = @Index(name = "ix_ziel_profil", columnList = "studiengang_id"))
public class Ziel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "titel", nullable = false, length = 200)
    private String titel;

    @Column(name = "zieldatum")
    private LocalDate zieldatum;

    @Column(name = "modul_id")
    private Long modulId;

    /** Optional: Sparplan (FinanzPlan), dessen Fortschritt gilt; nie zugleich mit einem Modul. */
    @Column(name = "sparplan_id")
    private Long sparplanId;

    @Column(name = "erreicht")
    private Boolean erreicht;

    /** Für JPA. */
    protected Ziel() {
    }

    public Ziel(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public String getTitel() { return titel; }
    public void setTitel(String titel) { this.titel = titel; }
    public LocalDate getZieldatum() { return zieldatum; }
    public void setZieldatum(LocalDate zieldatum) { this.zieldatum = zieldatum; }
    public Long getModulId() { return modulId; }
    public void setModulId(Long modulId) { this.modulId = modulId; }
    public Long getSparplanId() { return sparplanId; }
    public void setSparplanId(Long sparplanId) { this.sparplanId = sparplanId; }
    public boolean isErreicht() { return Boolean.TRUE.equals(erreicht); }
    public void setErreicht(boolean erreicht) { this.erreicht = erreicht; }
}
