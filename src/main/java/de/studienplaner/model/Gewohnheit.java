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
 * Runde 15: eine Gewohnheit (Bereich Ziele und Gewohnheiten): Name und die Wochentage, an denen sie fällig ist ("1234567" = täglich,
 * Ziffern wie {@link java.time.DayOfWeek#getValue()}). Die Profil-Nummer ist keine Verknüpfung; die Zeilen gehen mit dem Profil (ProfilDaten).
 */
@Entity
@Table(name = "gewohnheit", indexes = @Index(name = "ix_gewohnheit_profil", columnList = "studiengang_id"))
public class Gewohnheit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "wochentage", length = 7)
    private String wochentage;

    /** Null = feste Wochentage; sonst „X-mal pro Woche“ an beliebigen Tagen (1 bis 7, dann gilt wochentage nicht). */
    @Column(name = "pro_woche")
    private Integer proWoche;

    @Column(name = "angelegt")
    private LocalDate angelegt;

    /** Für JPA. */
    protected Gewohnheit() {
    }

    public Gewohnheit(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getWochentage() { return wochentage; }
    public void setWochentage(String wochentage) { this.wochentage = wochentage; }
    public Integer getProWoche() { return proWoche; }
    public void setProWoche(Integer proWoche) { this.proWoche = proWoche; }
    public LocalDate getAngelegt() { return angelegt; }
    public void setAngelegt(LocalDate angelegt) { this.angelegt = angelegt; }
}
