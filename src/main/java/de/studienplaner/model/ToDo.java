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
 * Ein To-do (Seite Notizen, Bereich Produktivität): Text, Haken, optional Fälligkeit und Modul.
 * Die Profil-Nummer ist keine Verknüpfung (wie bei {@link Einstellung}); der StudiengangService löscht die Zeilen mit dem Profil.
 */
@Entity
@Table(name = "todo", indexes = @Index(name = "ix_todo_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class ToDo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "text", nullable = false, length = 500)
    private String text;

    @Column(name = "erledigt", nullable = false)
    private boolean erledigt;

    @Column(name = "faellig")
    private LocalDate faellig;

    @Column(name = "modul_id")
    private Long modulId;

    /** Zuletzt angelegt oder geändert (sortiert den Modul-Filter); alte Einträge haben keinen Wert. */
    @Column(name = "geaendert")
    private java.time.LocalDateTime geaendert;

    /** Für JPA. */
    protected ToDo() {
    }

    public ToDo(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public boolean isErledigt() { return erledigt; }
    public void setErledigt(boolean erledigt) { this.erledigt = erledigt; }
    public LocalDate getFaellig() { return faellig; }
    public void setFaellig(LocalDate faellig) { this.faellig = faellig; }
    public Long getModulId() { return modulId; }
    public void setModulId(Long modulId) { this.modulId = modulId; }
    public java.time.LocalDateTime getGeaendert() { return geaendert; }
    public void setGeaendert(java.time.LocalDateTime geaendert) { this.geaendert = geaendert; }
}
