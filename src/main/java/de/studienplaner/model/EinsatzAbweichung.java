package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Ausnahme für einen einzelnen Tag einer Serie (Tabelle "einsatz_abweichung"): Titel, Beginn, Ende, Ort, Kommentar
 * und geplante Bearbeitungszeit dieses einen Vorkommens. Ein Feld mit null bedeutet: Es gilt der Wert der Serie; bei Texten bedeutet der leere Text
 * "ausdrücklich leer". Die Technik ist allgemein gehalten, bedient wird sie zunächst nur für die Art Arbeit. Der
 * KalenderService löscht die Zeilen mit dem Eintrag.
 */
@Entity
@Table(name = "einsatz_abweichung", uniqueConstraints = @UniqueConstraint(columnNames = {"eintrag_id", "datum"}))
public class EinsatzAbweichung {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "eintrag_id", nullable = false)
    private Long eintragId;

    @Column(nullable = false)
    private LocalDate datum;

    @Column(length = Kalendereintrag.MAX_TITEL_LAENGE)
    private String titel;

    private LocalTime beginn;
    private LocalTime ende;

    @Column(length = Kalendereintrag.MAX_ORT_LAENGE)
    private String ort;

    @Column(length = Kalendereintrag.MAX_KOMMENTAR_LAENGE)
    private String kommentar;

    // Neue nullable Spalte: Dieses eine Vorkommen der Serie entfällt (nicht mehr im Kalender sichtbar). Bei der Art
    // Arbeit bleibt "Ausgefallen" der Status; dort wird die Spalte nicht benutzt.
    @Column(name = "entfaellt")
    private Boolean entfaellt;

    // Neue nullable Spalte: Dieses eine Vorkommen ist auf ein anderes Datum verschoben (die Serie bleibt). Die Identität des
    // Vorkommens bleibt das ursprüngliche Datum ({@link #getDatum()}): Status, Erledigt-Markierung und Ausnahmen hängen daran.
    @Column(name = "neues_datum")
    private LocalDate neuesDatum;

    // Neue nullable Spalte: Abgabe bis (Datum) nur dieses Vorkommens einer wöchentlichen Aufgabe, absolut und eigens gesetzt;
    // null = die Frist folgt der Serie (und wandert mit, wenn "Verfügbar ab" verschoben wird). Die Uhrzeit steht in "ende".
    @Column(name = "frist_datum")
    private LocalDate fristDatum;

    // Neue nullable Spalte: geplante Bearbeitungszeit nur dieses Vorkommens (Übungsblatt); null = Wert der Serie.
    @Column(name = "dauer_minuten")
    private Integer dauerMinuten;

    /** Für JPA. */
    protected EinsatzAbweichung() {
    }

    public EinsatzAbweichung(Long eintragId, LocalDate datum) {
        this.eintragId = eintragId;
        this.datum = datum;
    }

    public Long getId() { return id; }
    public Long getEintragId() { return eintragId; }
    public LocalDate getDatum() { return datum; }
    public String getTitel() { return titel; }
    public LocalTime getBeginn() { return beginn; }
    public LocalTime getEnde() { return ende; }
    public String getOrt() { return ort; }
    public String getKommentar() { return kommentar; }
    public boolean istEntfallen() { return Boolean.TRUE.equals(entfaellt); }
    public LocalDate getFristDatum() { return fristDatum; }
    public void setFristDatum(LocalDate fristDatum) { this.fristDatum = fristDatum; }
    public Integer getDauerMinuten() { return dauerMinuten; }
    public void setDauerMinuten(Integer dauerMinuten) { this.dauerMinuten = dauerMinuten; }
    public LocalDate getNeuesDatum() { return neuesDatum; }
    public boolean istVerschoben() { return neuesDatum != null; }
    public void setNeuesDatum(LocalDate neuesDatum) { this.neuesDatum = neuesDatum; }
    public void setEntfaellt(boolean entfaellt) { this.entfaellt = entfaellt ? Boolean.TRUE : null; }
    /** Hat die Zeile keine Felder, kein "entfällt" und keine Verschiebung? Dann ist sie überflüssig. */
    public boolean istLeer() {
        return !istEntfallen() && neuesDatum == null && fristDatum == null && dauerMinuten == null && titel == null && beginn == null && ende == null && ort == null && kommentar == null;
    }

    public void setWerte(String titel, LocalTime beginn, LocalTime ende, String ort, String kommentar) {
        this.titel = titel;
        this.beginn = beginn;
        this.ende = ende;
        this.ort = ort;
        this.kommentar = kommentar;
    }
}
