package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Ein Import im Lifestyle (für „Zuletzt importiert“): wann, welche Art, wie viel. Nie Dateiname oder Inhalt. Die Profil-Nummer ist keine
 * Verknüpfung (wie bei {@link Einstellung}); der StudiengangService löscht die Zeilen mit dem Profil.
 */
@Entity
@Table(name = "import_protokoll", indexes = @Index(name = "ix_import_protokoll_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class ImportProtokoll {

    public static final int ART_MAX = 50;
    public static final int TEXT_MAX = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "zeit", nullable = false)
    private LocalDateTime zeit;

    @Column(name = "art", nullable = false, length = ART_MAX)
    private String art;

    @Column(name = "text", length = TEXT_MAX)
    private String text;

    /** Nur bei Kontoauszügen: Konto und erster/letzter Buchungstag des Auszugs (nullable, kam in Runde 5 dazu). */
    @Column(name = "konto", length = 60)
    private String konto;

    @Column(name = "von")
    private java.time.LocalDate von;

    @Column(name = "bis")
    private java.time.LocalDate bis;

    /** Für JPA. */
    protected ImportProtokoll() {
    }

    public ImportProtokoll(Long studiengangId, LocalDateTime zeit, String art, String text) {
        this.studiengangId = studiengangId;
        this.zeit = zeit;
        this.art = art.length() > ART_MAX ? art.substring(0, ART_MAX) : art;
        this.text = text == null ? null : text.length() > TEXT_MAX ? text.substring(0, TEXT_MAX) : text;
    }

    /** Merkt Konto und Zeitraum eines Kontoauszugs. */
    public ImportProtokoll auszug(String konto, java.time.LocalDate von, java.time.LocalDate bis) {
        this.konto = konto == null ? null : konto.length() > 60 ? konto.substring(0, 60) : konto;
        this.von = von;
        this.bis = bis;
        return this;
    }

    public String getKonto() { return konto; }
    public java.time.LocalDate getVon() { return von; }
    public java.time.LocalDate getBis() { return bis; }
    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public LocalDateTime getZeit() { return zeit; }
    public String getArt() { return art; }
    public String getText() { return text; }
}
