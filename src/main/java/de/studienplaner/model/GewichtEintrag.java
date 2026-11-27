package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Ein Gewicht (Bereich Leben): Datum und Kilogramm mit einer Nachkommastelle. Nur lokal, nie in Logs.
 * Die Profil-Nummer ist keine Verknüpfung (wie bei {@link Einstellung}); der StudiengangService löscht die Zeilen mit dem Profil.
 */
@Entity
@Table(name = "gewicht_eintrag", indexes = @Index(name = "ix_gewicht_eintrag_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class GewichtEintrag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "datum", nullable = false)
    private LocalDate datum;

    @Column(name = "kg", precision = 5, scale = 1)
    private BigDecimal kg;

    /** Für JPA. */
    protected GewichtEintrag() {
    }

    public GewichtEintrag(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public LocalDate getDatum() { return datum; }
    public void setDatum(LocalDate datum) { this.datum = datum; }
    public BigDecimal getKg() { return kg; }
    public void setKg(BigDecimal kg) { this.kg = kg; }
}
