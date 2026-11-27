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
 * Der Materialplan eines Moduls: wie viele Folien, Skripte, Übungsblätter und eigene Zeilen es gibt und wann sie freigegeben werden. Aus diesen Angaben berechnet
 * {@code Materialtermine} alle Termine; die erzeugten Kalendereinträge tragen die Nummer dieses Plans ({@code materialplan_id}). Neue Tabelle,
 * alle Felder außer den Pflichtangaben nullable; der Wochentag steht als Zahl (1 = Montag bis 7 = Sonntag), keine Enum-Spalte.
 */
@Entity
@Table(name = "materialplan", indexes = @Index(name = "ix_materialplan_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class Materialplan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "modul_id", nullable = false)
    private Long modulId;

    @Column(nullable = false)
    private int folien;

    @Column(nullable = false)
    private int blaetter;

    @Column(name = "erstes_datum", nullable = false)
    private LocalDate erstesDatum;

    @Column(name = "letztes_datum", nullable = false)
    private LocalDate letztesDatum;

    @Column(nullable = false)
    private int wochentag;

    @Column(nullable = false)
    private LocalTime uhrzeit;

    /** 1 = jede Woche, 2 = alle 2 Wochen. */
    @Column(name = "rhythmus_wochen", nullable = false)
    private int rhythmusWochen = 1;

    /** Tage von der Freigabe bis zur Abgabe der Blätter; null = keine Abgabefrist. */
    @Column(name = "frist_tage")
    private Integer fristTage;

    /** Lauf Regeln-Anzeigen: true = die Anzahlen gelten je Termin-Runde; null = Gesamtzahl (ältere Pläne). Neue Spalte, nullable. */
    @Column(name = "anzahl_je_runde")
    private Boolean anzahlJeRunde;

    public Boolean getAnzahlJeRunde() { return anzahlJeRunde; }
    public void setAnzahlJeRunde(Boolean jeRunde) { this.anzahlJeRunde = jeRunde; }

    /** Ausfallzeiträume als Text {@code von/bis;von/bis} (Tage einschließlich), leer = keine. */
    @Column(length = 2000)
    private String ausfall;

    // ---- Umbau "drei feste Zeilen + Sonstiges" (nur neue, nullable Spalten; ältere Pläne haben sie leer) ----
    // Die alten Spalten folien/wochentag/uhrzeit gelten jetzt für die Zeile Folien. Fehlen Wochentag und Uhrzeit der Übungsblätter,
    // gelten die alten (so wurden ältere Pläne gespeichert).

    @Column(name = "skript_anzahl")
    private Integer skriptAnzahl;

    @Column(name = "skript_wochentag")
    private Integer skriptWochentag;

    @Column(name = "skript_uhrzeit")
    private LocalTime skriptUhrzeit;

    @Column(name = "blaetter_wochentag")
    private Integer blaetterWochentag;

    @Column(name = "blaetter_uhrzeit")
    private LocalTime blaetterUhrzeit;

    /** Eigene Zeilen als Text, eine Zeile je Eintrag: {@code Name<TAB>Anzahl<TAB>Wochentag<TAB>Uhrzeit}. */
    @Column(length = 4000)
    private String sonstiges;

    /** Für JPA. */
    protected Materialplan() {
    }

    public Materialplan(Long studiengangId, Long modulId) {
        this.studiengangId = studiengangId;
        this.modulId = modulId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public Long getModulId() { return modulId; }
    public int getFolien() { return folien; }
    public void setFolien(int folien) { this.folien = folien; }
    public int getBlaetter() { return blaetter; }
    public void setBlaetter(int blaetter) { this.blaetter = blaetter; }
    public LocalDate getErstesDatum() { return erstesDatum; }
    public void setErstesDatum(LocalDate erstesDatum) { this.erstesDatum = erstesDatum; }
    public LocalDate getLetztesDatum() { return letztesDatum; }
    public void setLetztesDatum(LocalDate letztesDatum) { this.letztesDatum = letztesDatum; }
    public int getWochentag() { return wochentag; }
    public void setWochentag(int wochentag) { this.wochentag = wochentag; }
    public LocalTime getUhrzeit() { return uhrzeit; }
    public void setUhrzeit(LocalTime uhrzeit) { this.uhrzeit = uhrzeit; }
    public int getRhythmusWochen() { return rhythmusWochen; }
    public void setRhythmusWochen(int rhythmusWochen) { this.rhythmusWochen = rhythmusWochen; }
    public Integer getFristTage() { return fristTage; }
    public void setFristTage(Integer fristTage) { this.fristTage = fristTage; }
    public String getAusfall() { return ausfall; }
    public void setAusfall(String ausfall) { this.ausfall = ausfall; }
    public Integer getSkriptAnzahl() { return skriptAnzahl; }
    public void setSkriptAnzahl(Integer skriptAnzahl) { this.skriptAnzahl = skriptAnzahl; }
    public Integer getSkriptWochentag() { return skriptWochentag; }
    public void setSkriptWochentag(Integer skriptWochentag) { this.skriptWochentag = skriptWochentag; }
    public LocalTime getSkriptUhrzeit() { return skriptUhrzeit; }
    public void setSkriptUhrzeit(LocalTime skriptUhrzeit) { this.skriptUhrzeit = skriptUhrzeit; }
    public Integer getBlaetterWochentag() { return blaetterWochentag; }
    public void setBlaetterWochentag(Integer blaetterWochentag) { this.blaetterWochentag = blaetterWochentag; }
    public LocalTime getBlaetterUhrzeit() { return blaetterUhrzeit; }
    public void setBlaetterUhrzeit(LocalTime blaetterUhrzeit) { this.blaetterUhrzeit = blaetterUhrzeit; }
    public String getSonstiges() { return sonstiges; }
    public void setSonstiges(String sonstiges) { this.sonstiges = sonstiges; }
}
