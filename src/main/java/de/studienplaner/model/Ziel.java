package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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

    /** Null bei alten Zeilen: dann gilt Modul, Sparziel oder Teilschritte je nach Verknüpfung. */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "art", length = 50)
    private ZielArt art;

    @Column(name = "ist_wert")
    private Integer istWert;

    @Column(name = "soll_wert")
    private Integer sollWert;

    @Column(name = "manuell_prozent")
    private Integer manuellProzent;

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
    public ZielArt getArt() { return art; }
    public void setArt(ZielArt art) { this.art = art; }
    public Integer getIstWert() { return istWert; }
    public void setIstWert(Integer istWert) { this.istWert = istWert; }
    public Integer getSollWert() { return sollWert; }
    public void setSollWert(Integer sollWert) { this.sollWert = sollWert; }
    public Integer getManuellProzent() { return manuellProzent; }
    public void setManuellProzent(Integer manuellProzent) { this.manuellProzent = manuellProzent; }
}
