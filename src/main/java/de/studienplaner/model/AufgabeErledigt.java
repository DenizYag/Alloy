package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/**
 * Merkt, dass ein einzelnes Vorkommen einer Aufgabe oder Frist erledigt ist. Der Schlüssel ist derselbe wie bei der
 * Auswahl im Kalender: Eintrag-ID plus Beginn des Vorkommens. So wird bei einer wöchentlichen Aufgabe nur das
 * einzelne Vorkommen abgehakt. Kein Eintrag bedeutet "offen". Die Eintrag-ID ist bewusst keine Verknüpfung: Der
 * KalenderService löscht die Zeilen selbst mit, wenn er einen Eintrag löscht.
 */
@Entity
@Table(name = "aufgabe_erledigt",
        uniqueConstraints = @UniqueConstraint(columnNames = {"eintrag_id", "vorkommen_beginn"}))
public class AufgabeErledigt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "eintrag_id", nullable = false)
    private Long eintragId;

    @Column(name = "vorkommen_beginn", nullable = false)
    private LocalDateTime vorkommenBeginn;

    @Column(name = "erledigt_am")
    private LocalDateTime erledigtAm;

    /** Für JPA. */
    protected AufgabeErledigt() {
    }

    public AufgabeErledigt(Long eintragId, LocalDateTime vorkommenBeginn, LocalDateTime erledigtAm) {
        this.eintragId = eintragId;
        this.vorkommenBeginn = vorkommenBeginn;
        this.erledigtAm = erledigtAm;
    }

    public Long getId() { return id; }
    public Long getEintragId() { return eintragId; }
    public LocalDateTime getVorkommenBeginn() { return vorkommenBeginn; }
    public LocalDateTime getErledigtAm() { return erledigtAm; }
}
