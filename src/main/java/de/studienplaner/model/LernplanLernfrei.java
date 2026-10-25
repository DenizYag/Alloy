package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

/** Ein lernfreier Zeitraum eines Lernplans (von und bis einschließlich); die Plan-Nummer ist keine Verknüpfung, der Service räumt auf. */
@Entity
@Table(name = "lernplan_lernfrei")
public class LernplanLernfrei {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "lernplan_id", nullable = false)
    private Long lernplanId;

    @Column(nullable = false)
    private LocalDate von;

    @Column(nullable = false)
    private LocalDate bis;

    /** Für JPA. */
    protected LernplanLernfrei() {
    }

    public LernplanLernfrei(Long lernplanId, LocalDate von, LocalDate bis) {
        this.lernplanId = lernplanId;
        this.von = von;
        this.bis = bis;
    }

    public Long getLernplanId() { return lernplanId; }
    public LocalDate getVon() { return von; }
    public LocalDate getBis() { return bis; }
}
