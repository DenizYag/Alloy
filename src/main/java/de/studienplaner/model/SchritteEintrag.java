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
 * Die Schritte eines Tages (Lifestyle, Sport › Schritte): ein Eintrag je Tag und Profil, von Hand oder aus Apple Health (Quelle).
 * Nur lokal, nie in Logs. Die Zeilen gehen mit dem Profil ({@code ProfilDaten}).
 */
@Entity
@Table(name = "schritte_eintrag", indexes = @Index(name = "ix_schritte_eintrag_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class SchritteEintrag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "datum", nullable = false)
    private LocalDate datum;

    @Column(name = "schritte", nullable = false)
    private int schritte;

    /** HAND oder APPLE (Text, kein Enum: keine CHECK-Regel in alten Datenbanken). */
    @Column(name = "quelle", length = 20)
    private String quelle;

    /** Für JPA. */
    protected SchritteEintrag() {
    }

    public SchritteEintrag(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public LocalDate getDatum() { return datum; }
    public void setDatum(LocalDate datum) { this.datum = datum; }
    public int getSchritte() { return schritte; }
    public void setSchritte(int schritte) { this.schritte = schritte; }
    public String getQuelle() { return quelle; }
    public void setQuelle(String quelle) { this.quelle = quelle; }
}
