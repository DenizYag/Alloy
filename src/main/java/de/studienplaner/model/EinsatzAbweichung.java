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
 * Ausnahme für einen einzelnen Tag einer Serie (Tabelle "einsatz_abweichung"): Titel, Beginn, Ende, Ort und Kommentar
 * dieses einen Vorkommens. Ein Feld mit null bedeutet: Es gilt der Wert der Serie; bei Texten bedeutet der leere Text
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
    public void setEntfaellt(boolean entfaellt) { this.entfaellt = entfaellt ? Boolean.TRUE : null; }
    /** Hat die Zeile keine Felder und kein "entfällt"? Dann ist sie überflüssig. */
    public boolean istLeer() {
        return !istEntfallen() && titel == null && beginn == null && ende == null && ort == null && kommentar == null;
    }

    public void setWerte(String titel, LocalTime beginn, LocalTime ende, String ort, String kommentar) {
        this.titel = titel;
        this.beginn = beginn;
        this.ende = ende;
        this.ort = ort;
        this.kommentar = kommentar;
    }
}
