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
 * Eine Notiz (Seite Notizen): Titel, Text, optional Modul, zuletzt geändert.
 * Die Profil-Nummer ist keine Verknüpfung (wie bei {@link Einstellung}); der StudiengangService löscht die Zeilen mit dem Profil.
 */
@Entity
@Table(name = "notiz", indexes = @Index(name = "ix_notiz_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class Notiz {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "titel", nullable = false, length = 200)
    private String titel;

    @Lob
    @Column(name = "text")
    private String text;

    @Column(name = "modul_id")
    private Long modulId;

    @Column(name = "geaendert")
    private LocalDateTime geaendert;

    /** Für JPA. */
    protected Notiz() {
    }

    public Notiz(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public String getTitel() { return titel; }
    public void setTitel(String titel) { this.titel = titel; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public Long getModulId() { return modulId; }
    public void setModulId(Long modulId) { this.modulId = modulId; }
    public LocalDateTime getGeaendert() { return geaendert; }
    public void setGeaendert(LocalDateTime geaendert) { this.geaendert = geaendert; }
}
