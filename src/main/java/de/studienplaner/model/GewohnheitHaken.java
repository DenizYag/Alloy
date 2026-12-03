package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;

/** Runde 15: eine Gewohnheit ist an diesem Tag erledigt (höchstens ein Haken je Gewohnheit und Tag). */
@Entity
@Table(name = "gewohnheit_haken", indexes = @Index(name = "ix_gewohnheit_haken_profil", columnList = "studiengang_id"),
        uniqueConstraints = @UniqueConstraint(name = "uk_gewohnheit_haken_tag", columnNames = {"gewohnheit_id", "datum"}))
public class GewohnheitHaken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "gewohnheit_id", nullable = false)
    private Long gewohnheitId;

    @Column(name = "datum", nullable = false)
    private LocalDate tag;

    /** Für JPA. */
    protected GewohnheitHaken() {
    }

    public GewohnheitHaken(Long studiengangId, Long gewohnheitId, LocalDate tag) {
        this.studiengangId = studiengangId;
        this.gewohnheitId = gewohnheitId;
        this.tag = tag;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public Long getGewohnheitId() { return gewohnheitId; }
    public LocalDate getTag() { return tag; }
}
