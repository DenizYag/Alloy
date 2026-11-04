package de.studienplaner.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.persistence.Column;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Ein Prüfungsversuch eines Moduls in einem bestimmten Semester.
 * <p>
 * Ein Modul kann mehrere Versuche haben (z. B. S1 nicht bestanden, S2 geplant).
 * So bleibt die Geschichte erhalten, auch wenn das Modul neu eingeplant wird.
 */
@Entity
public class Versuch {

    // Höchstlänge eines Kommentars. "static final" = Konstante, auch in Annotationen nutzbar.
    public static final int MAX_KOMMENTAR_LAENGE = 500;
    // Höchstlänge des automatischen Änderungsvermerks.
    public static final int MAX_VERMERK_LAENGE = 200;

    // Höchstlänge des Prüfungsorts.
    public static final int MAX_ORT_LAENGE = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Viele Versuche gehören zu einem Modul. LAZY: Das Modul wird nur bei Bedarf geladen.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "modul_id")
    private Modul modul;

    // Integer statt int, damit der Wert leer (null) sein darf.
    // Leer nur bei nachgetragenen Versuchen (Semester unbekannt), die Regel dazu prüft später der Service.
    // @Min/@Max greifen nur, wenn ein Wert gesetzt ist; null gilt als gültig.
    @Min(value = 1, message = "Das Semester muss mindestens 1 sein")
    @Max(value = 20, message = "Das Semester darf höchstens 20 sein")
    private Integer semester;

    // Ein neuer Versuch ist zunächst nur eingeplant.
    @NotNull
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50)
    private Versuchsergebnis ergebnis = Versuchsergebnis.GEPLANT;

    // Nur bei BESTANDEN gesetzt, sonst null.
    @DecimalMin(value = "1.0", message = "Beste Note ist 1,0")
    @DecimalMax(value = "4.0", message = "Eine bestandene Note ist höchstens 4,0")
    private Double note;

    // Freier Text des Nutzers zum Versuch, z. B. "krank". Automatische Notizen stehen NICHT hier,
    // sondern in aenderungsvermerk.
    // Darf leer sein; die neue Spalte ist nullable, damit die bestehende DB weiter funktioniert.
    @Size(max = MAX_KOMMENTAR_LAENGE, message = "Der Kommentar darf höchstens 500 Zeichen lang sein")
    @Column(length = MAX_KOMMENTAR_LAENGE)
    private String kommentar;

    // Nur die NEUESTE automatische Notiz, z. B. "Note von 2,0 auf 1,7 geändert".
    // Getrennt vom Kommentar, damit der Text des Nutzers unverändert bleibt.
    // nullable: Die neue Spalte darf in der bestehenden DB leer sein (ddl-auto=update).
    @Size(max = MAX_VERMERK_LAENGE, message = "Der Änderungsvermerk darf höchstens 200 Zeichen lang sein")
    @Column(length = MAX_VERMERK_LAENGE)
    private String aenderungsvermerk;

    // 1. oder 2. Prüfungstermin im Semester. null gilt überall als 1 (bestehende Daten); ohne Semester
    // gibt es keinen Termin. Die Regeln prüft der ModulService.
    private Integer terminNr;

    // Klausurtermin (alles optional, nullable wegen ddl-auto=update). Die Regeln prüft der KlausurService.
    private LocalDate pruefungsdatum;
    private LocalTime pruefungsuhrzeit;
    // Art dieses Versuchs (Klausur, Referat, ...). null gilt überall als KLAUSUR (bestehende Daten); additiv und nullable.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50)
    private Pruefungsform art;
    @Column(length = MAX_ORT_LAENGE)
    private String pruefungsort;

    // Notenspiegel der Klausur: Anzahl Teilnehmer je Note, Schlüssel "1,0" bis "5,0". Eigene Tabelle
    // (neu, ändert keine bestehende Spalte). Gehört zum Versuch, bleibt beim Zurücksetzen auf GEPLANT erhalten.
    @ElementCollection
    @CollectionTable(name = "versuch_notenspiegel", joinColumns = @JoinColumn(name = "versuch_id"))
    @jakarta.persistence.MapKeyColumn(name = "note")
    @Column(name = "anzahl")
    private Map<String, Integer> notenspiegel = new LinkedHashMap<>();

    protected Versuch() {
        // von JPA benötigt
    }

    /** Neuer, eingeplanter Versuch im angegebenen Semester (null = Semester unbekannt). */
    public Versuch(Integer semester) {
        this.semester = semester;
    }

    public Long getId() { return id; }

    public Modul getModul() { return modul; }
    // Paket-sichtbar: Nur Modul.addVersuch()/removeVersuch() soll die Beziehung setzen.
    void setModul(Modul modul) { this.modul = modul; }

    public Integer getSemester() { return semester; }
    public void setSemester(Integer semester) { this.semester = semester; }

    public Versuchsergebnis getErgebnis() { return ergebnis; }
    public void setErgebnis(Versuchsergebnis ergebnis) { this.ergebnis = ergebnis; }

    public Double getNote() { return note; }
    public void setNote(Double note) { this.note = note; }

    public String getKommentar() { return kommentar; }
    public void setKommentar(String kommentar) { this.kommentar = kommentar; }

    public String getAenderungsvermerk() { return aenderungsvermerk; }
    public void setAenderungsvermerk(String aenderungsvermerk) { this.aenderungsvermerk = aenderungsvermerk; }

    public Integer getTerminNr() { return terminNr; }
    public void setTerminNr(Integer terminNr) { this.terminNr = terminNr; }

    /** Der Termin im Semester: 1 oder 2 (null gilt als 1). */
    public int getTermin() { return terminNr == null ? 1 : terminNr; }

    public LocalDate getPruefungsdatum() { return pruefungsdatum; }
    public void setPruefungsdatum(LocalDate pruefungsdatum) { this.pruefungsdatum = pruefungsdatum; }

    public LocalTime getPruefungsuhrzeit() { return pruefungsuhrzeit; }
    public void setPruefungsuhrzeit(LocalTime pruefungsuhrzeit) { this.pruefungsuhrzeit = pruefungsuhrzeit; }

    public Pruefungsform getArt() { return art; }
    public void setArt(Pruefungsform art) { this.art = art; }
    /** Die Art mit Standard: null gilt als Klausur. */
    public Pruefungsform getArtOderKlausur() { return art == null ? Pruefungsform.KLAUSUR : art; }

    public Map<String, Integer> getNotenspiegel() { return notenspiegel; }

    public String getPruefungsort() { return pruefungsort; }
    public void setPruefungsort(String pruefungsort) { this.pruefungsort = pruefungsort; }
}
