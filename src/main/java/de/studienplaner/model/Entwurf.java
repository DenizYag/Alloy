package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Ein zwischengespeicherter Stand eines mehrstufigen Ablaufs (Stine-Import oder Lernplan): höchstens einer je Profil und Art. Die
 * Profil-Nummer ist keine Verknüpfung (0 = Ablauf ohne geöffnetes Profil); der Service räumt auf. Die Daten sind der AUSGEWERTETE Stand
 * als Text, beim Import nie der Rohtext des Leistungskontos oder des Modulhandbuchs.
 */
@Entity
@Table(name = "entwurf", indexes = @Index(name = "ix_entwurf_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class Entwurf {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    /** IMPORT oder LERNPLAN als Text. */
    @Column(nullable = false, length = 20)
    private String art;

    /** Unterscheidet mehrere Entwürfe einer Art (Lernplan: Semesternummer); null = der einzige Entwurf der Art. */
    @Column(length = 50)
    private String schluessel;

    @Column(nullable = false)
    private int schritt;

    @Column(length = 200)
    private String beschreibung;

    @Lob
    @Column(nullable = false)
    private String daten;

    @Column(name = "zuletzt_geaendert", nullable = false)
    private LocalDateTime zuletztGeaendert;

    /** Für JPA. */
    protected Entwurf() {
    }

    public Entwurf(Long studiengangId, String art) {
        this.studiengangId = studiengangId;
        this.art = art;
    }

    public Long getId() { return id; }
    public String getSchluessel() { return schluessel; }
    public Long getStudiengangId() { return studiengangId; }
    public String getArt() { return art; }
    public int getSchritt() { return schritt; }
    public String getBeschreibung() { return beschreibung; }
    public String getDaten() { return daten; }
    public LocalDateTime getZuletztGeaendert() { return zuletztGeaendert; }

    public void setzen(String schluessel, int schritt, String beschreibung, String daten, LocalDateTime zeit) {
        this.schluessel = schluessel;
        this.schritt = schritt;
        this.beschreibung = beschreibung;
        this.daten = daten;
        this.zuletztGeaendert = zeit;
    }
}
