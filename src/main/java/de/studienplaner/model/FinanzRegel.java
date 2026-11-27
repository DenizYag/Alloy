package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * Eine gelernte Kategorie: Buchungen dieses Empfängers (Schlüssel aus {@code FinanzMuster.schluessel}) bekommen diese Kategorie. Die
 * Profil-Nummer ist keine Verknüpfung; die Zeilen gehen mit dem Profil (ProfilDaten).
 */
@Entity
@Table(name = "finanz_regel", indexes = @Index(name = "ix_finanz_regel_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class FinanzRegel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "schluessel", nullable = false, length = 120)
    private String schluessel;

    @Column(name = "kategorie", nullable = false, length = 60)
    private String kategorie;

    /** Für JPA. */
    protected FinanzRegel() {
    }

    public FinanzRegel(Long studiengangId, String schluessel, String kategorie) {
        this.studiengangId = studiengangId;
        this.schluessel = schluessel.length() > 120 ? schluessel.substring(0, 120) : schluessel;
        this.kategorie = kategorie;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public String getSchluessel() { return schluessel; }
    public String getKategorie() { return kategorie; }
    public void setKategorie(String kategorie) { this.kategorie = kategorie; }
}
