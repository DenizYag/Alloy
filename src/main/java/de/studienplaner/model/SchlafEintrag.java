package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Eine Nacht (Bereich Leben): Datum des Abends, Einschlafen, Aufwachen (auch nach Mitternacht), Qualität 1 bis 5 (optional).
 * Die Profil-Nummer ist keine Verknüpfung (wie bei {@link Einstellung}); der StudiengangService löscht die Zeilen mit dem Profil.
 */
@Entity
@Table(name = "schlaf_eintrag", indexes = @Index(name = "ix_schlaf_eintrag_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class SchlafEintrag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "datum", nullable = false)
    private LocalDate datum;

    @Column(name = "einschlafen", nullable = false)
    private LocalTime einschlafen;

    @Column(name = "aufwachen", nullable = false)
    private LocalTime aufwachen;

    @Column(name = "qualitaet")
    private Integer qualitaet;

    /** Für JPA. */
    protected SchlafEintrag() {
    }

    public SchlafEintrag(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public LocalDate getDatum() { return datum; }
    public void setDatum(LocalDate datum) { this.datum = datum; }
    public LocalTime getEinschlafen() { return einschlafen; }
    public void setEinschlafen(LocalTime einschlafen) { this.einschlafen = einschlafen; }
    public LocalTime getAufwachen() { return aufwachen; }
    public void setAufwachen(LocalTime aufwachen) { this.aufwachen = aufwachen; }
    public Integer getQualitaet() { return qualitaet; }
    public void setQualitaet(Integer qualitaet) { this.qualitaet = qualitaet; }
}
