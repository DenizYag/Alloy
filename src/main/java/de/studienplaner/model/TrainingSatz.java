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
 * Eine importierte Übung eines Trainingstags (Fitness): Datum, Übung, Gewicht, Wiederholungen, Sätze. Der Schlüssel erkennt Doppelte.
 * Die Profil-Nummer ist keine Verknüpfung (wie bei {@link Einstellung}); der StudiengangService löscht die Zeilen mit dem Profil.
 */
@Entity
@Table(name = "training_satz", indexes = @Index(name = "ix_training_satz_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class TrainingSatz {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "datum", nullable = false)
    private LocalDate datum;

    @Column(name = "uebung", nullable = false, length = 120)
    private String uebung;

    @Column(name = "gewicht_kg", precision = 7, scale = 2)
    private BigDecimal gewichtKg;

    @Column(name = "wiederholungen", nullable = false)
    private int wiederholungen;

    @Column(name = "saetze", nullable = false)
    private int saetze;

    @Column(name = "schluessel", nullable = false, length = 300)
    private String schluessel;

    /** Runde 6: Dauer der ganzen Einheit dieses Tages in Minuten, wenn beim Eintragen angegeben (nullable, additiv). */
    @Column(name = "dauer_min")
    private Integer dauerMin;

    /** Für JPA. */
    protected TrainingSatz() {
    }

    public TrainingSatz(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public LocalDate getDatum() { return datum; }
    public void setDatum(LocalDate datum) { this.datum = datum; }
    public String getUebung() { return uebung; }
    public void setUebung(String uebung) { this.uebung = uebung; }
    public BigDecimal getGewichtKg() { return gewichtKg; }
    public void setGewichtKg(BigDecimal gewichtKg) { this.gewichtKg = gewichtKg; }
    public int getWiederholungen() { return wiederholungen; }
    public void setWiederholungen(int wiederholungen) { this.wiederholungen = wiederholungen; }
    public int getSaetze() { return saetze; }
    public void setSaetze(int saetze) { this.saetze = saetze; }
    public String getSchluessel() { return schluessel; }
    public void setSchluessel(String schluessel) { this.schluessel = schluessel; }
    public Integer getDauerMin() { return dauerMin; }
    public void setDauerMin(Integer dauerMin) { this.dauerMin = dauerMin; }
}
