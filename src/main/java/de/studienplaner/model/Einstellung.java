package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Eine gespeicherte Option eines Profils (Allgemeine Optionen). Es gibt nur eine Zeile, wenn der Nutzer vom Standard
 * abweicht; eine fehlende Zeile bedeutet Standardwert. Die Profil-ID ist bewusst keine Verknüpfung (wie bei
 * {@link AufgabeErledigt}): Der StudiengangService löscht die Zeilen mit dem Profil. Der Wert ist Text, damit es keine
 * Enum-Spalte und keine CHECK-Regel gibt.
 */
@Entity
@Table(name = "einstellung",
        uniqueConstraints = @UniqueConstraint(columnNames = {"studiengang_id", "schluessel"}))
public class Einstellung {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(nullable = false, length = 100)
    private String schluessel;

    @Column(nullable = false, length = 200)
    private String wert;

    /** Für JPA. */
    protected Einstellung() {
    }

    public Einstellung(Long studiengangId, String schluessel, String wert) {
        this.studiengangId = studiengangId;
        this.schluessel = schluessel;
        this.wert = wert;
    }

    public Long getId() { return id; }

    public Long getStudiengangId() { return studiengangId; }

    public String getSchluessel() { return schluessel; }

    public String getWert() { return wert; }
    public void setWert(String wert) { this.wert = wert; }
}
