package de.studienplaner.model;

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
    private Versuchsergebnis ergebnis = Versuchsergebnis.GEPLANT;

    // Nur bei BESTANDEN gesetzt, sonst null.
    @DecimalMin(value = "1.0", message = "Beste Note ist 1,0")
    @DecimalMax(value = "4.0", message = "Eine bestandene Note ist höchstens 4,0")
    private Double note;

    // Freier Text zum Versuch, z. B. "krank" oder "Note geändert von 2,0 auf 1,7".
    // Darf leer sein; die neue Spalte ist nullable, damit die bestehende DB weiter funktioniert.
    @Size(max = MAX_KOMMENTAR_LAENGE, message = "Der Kommentar darf höchstens 500 Zeichen lang sein")
    @Column(length = MAX_KOMMENTAR_LAENGE)
    private String kommentar;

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
}
