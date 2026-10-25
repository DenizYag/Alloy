package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Ein Modul im Lernplan mit seiner Ziel-Stufe (Text). Beide Nummern sind bewusst keine Verknüpfungen: Der Service räumt sie auf. */
@Entity
@Table(name = "lernplan_modul")
public class LernplanModul {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "lernplan_id", nullable = false)
    private Long lernplanId;

    @Column(name = "modul_id", nullable = false)
    private Long modulId;

    @Column(name = "ziel_stufe", length = 20)
    private String zielStufe;

    /** Für JPA. */
    protected LernplanModul() {
    }

    public LernplanModul(Long lernplanId, Long modulId, String zielStufe) {
        this.lernplanId = lernplanId;
        this.modulId = modulId;
        this.zielStufe = zielStufe;
    }

    public Long getId() { return id; }
    public Long getLernplanId() { return lernplanId; }
    public Long getModulId() { return modulId; }
    public String getZielStufe() { return zielStufe; }
    public void setZielStufe(String zielStufe) { this.zielStufe = zielStufe; }
}
