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
 * Ein Lauf (Fitness, Reiter Laufen): Datum, Strecke in Kilometern (zwei Nachkommastellen) und Dauer in Sekunden. Nur lokal, nie in Logs.
 * Die Profil-Nummer ist keine Verknüpfung (wie bei {@link Einstellung}); der StudiengangService löscht die Zeilen mit dem Profil.
 */
@Entity
@Table(name = "lauf_eintrag", indexes = @Index(name = "ix_lauf_eintrag_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class LaufEintrag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "datum", nullable = false)
    private LocalDate datum;

    @Column(name = "km", precision = 6, scale = 2)
    private BigDecimal km;

    @Column(name = "sekunden", nullable = false)
    private int sekunden;

    /** Die Linie der Strecke aus einer GPX/TCX-Datei („Breite,Länge;…“, höchstens 300 Punkte); null = von Hand eingetragen. */
    @jakarta.persistence.Lob
    @Column(name = "strecke")
    private String strecke;

    /** Für JPA. */
    protected LaufEintrag() {
    }

    public LaufEintrag(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public LocalDate getDatum() { return datum; }
    public void setDatum(LocalDate datum) { this.datum = datum; }
    public BigDecimal getKm() { return km; }
    public void setKm(BigDecimal km) { this.km = km; }
    public int getSekunden() { return sekunden; }
    public void setSekunden(int sekunden) { this.sekunden = sekunden; }
    public String getStrecke() { return strecke; }
    public void setStrecke(String strecke) { this.strecke = strecke; }
}
