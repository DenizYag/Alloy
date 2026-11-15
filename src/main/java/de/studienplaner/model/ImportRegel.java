package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Eine gelernte Modul-Zuordnung des Kalender-Imports (Block C2): Termine dieser Quelle mit diesem Schlüssel gehören zu diesem Modul. Schlüsselart
 * KATEGORIE (Kurscode aus CATEGORIES, höchstens 40 Zeichen) oder TITELKERN (der normalisierte Titel). Entsteht nur, wenn der Nutzer selbst ein Modul wählt.
 * Profil und Modul sind bewusst keine Verknüpfung (wie bei {@link Einstellung}): Ein gelöschtes Modul lässt die Regel liegen, sie wird beim nächsten Lesen
 * ignoriert und gelöscht; der StudiengangService löscht die Zeilen mit dem Profil. Art und Quelle sind Text, damit es keine Enum-Spalte und keine CHECK-Regel gibt.
 */
@Entity
@Table(name = "import_regel",
        uniqueConstraints = @UniqueConstraint(columnNames = {"studiengang_id", "quelle", "art", "schluessel"}))
public class ImportRegel {

    public static final String KATEGORIE = "KATEGORIE";
    public static final String TITELKERN = "TITELKERN";
    public static final int MAX_SCHLUESSEL = 80;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(nullable = false, length = 20)
    private String quelle;

    @Column(nullable = false, length = 20)
    private String art;

    @Column(nullable = false, length = MAX_SCHLUESSEL)
    private String schluessel;

    @Column(name = "modul_id", nullable = false)
    private Long modulId;

    /** Für JPA. */
    protected ImportRegel() {
    }

    public ImportRegel(Long studiengangId, String quelle, String art, String schluessel, Long modulId) {
        this.studiengangId = studiengangId;
        this.quelle = quelle;
        this.art = art;
        this.schluessel = schluessel;
        this.modulId = modulId;
    }

    public Long getId() { return id; }

    public Long getStudiengangId() { return studiengangId; }

    public String getQuelle() { return quelle; }

    public String getArt() { return art; }

    public String getSchluessel() { return schluessel; }

    public Long getModulId() { return modulId; }
    public void setModulId(Long modulId) { this.modulId = modulId; }
}
