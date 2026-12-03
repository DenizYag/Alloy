package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/** Runde 15: ein Teilschritt (Meilenstein) eines {@link Ziel}s, zum Abhaken; Reihenfolge über {@code position}. */
@Entity
@Table(name = "ziel_schritt", indexes = {@Index(name = "ix_ziel_schritt_profil", columnList = "studiengang_id"),
        @Index(name = "ix_ziel_schritt_ziel", columnList = "ziel_id")})
public class ZielSchritt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "ziel_id", nullable = false)
    private Long zielId;

    @Column(name = "text", nullable = false, length = 200)
    private String text;

    @Column(name = "erledigt")
    private Boolean erledigt;

    @Column(name = "reihenfolge")
    private Integer position;

    /** Für JPA. */
    protected ZielSchritt() {
    }

    public ZielSchritt(Long studiengangId, Long zielId, String text, boolean erledigt, int position) {
        this.studiengangId = studiengangId;
        this.zielId = zielId;
        this.text = text;
        this.erledigt = erledigt;
        this.position = position;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public Long getZielId() { return zielId; }
    public String getText() { return text; }
    public boolean isErledigt() { return Boolean.TRUE.equals(erledigt); }
    public void setErledigt(boolean erledigt) { this.erledigt = erledigt; }
    public int getPosition() { return position == null ? 0 : position; }
}
