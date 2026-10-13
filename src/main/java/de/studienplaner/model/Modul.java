package de.studienplaner.model;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.CascadeType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.hibernate.annotations.ColumnDefault;

import java.util.ArrayList;
import java.util.List;

/**
 * Ein Modul innerhalb eines Studiengangs, inklusive Note, Status und Prüfungsversuchen.
 */
@Entity
public class Modul {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Bitte einen Modulnamen angeben")
    private String name;

    @Min(value = 1, message = "Ein Modul hat mindestens 1 CP")
    private int creditPoints;

    @Min(value = 1, message = "Das Semester muss mindestens 1 sein")
    private int semester;

    // Note ist optional (null, solange das Modul nicht bestanden ist).
    // Deutsche Skala: 1,0 (sehr gut) bis 4,0 (ausreichend).
    @DecimalMin(value = "1.0", message = "Beste Note ist 1,0")
    @DecimalMax(value = "4.0", message = "Eine bestandene Note ist höchstens 4,0")
    private Double note;

    // EnumType.STRING speichert den Namen ("BESTANDEN") statt der Ordnungszahl.
    // Das bleibt lesbar und ist robust, falls die Enum-Reihenfolge geändert wird.
    @Enumerated(EnumType.STRING)
    private ModulStatus status = ModulStatus.OFFEN;

    // Anzahl bisheriger Fehlversuche
    @Min(0)
    private int fehlversuche = 0;

    // Erlaubte Versuche insgesamt, an der Uni Hamburg 4.
    // Neue Module bekommen den Wert normalerweise aus Studiengang.erlaubteVersuche.
    @Min(value = 1, message = "Mindestens 1 Versuch muss zulässig sein")
    private int maxVersuche = 4;

    // Viele Module gehören zu einem Studiengang. LAZY: Der Studiengang wird nur bei Bedarf geladen.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "studiengang_id")
    private Studiengang studiengang;

    // Wann das Modul angeboten wird. @ColumnDefault: Bereits gespeicherte Module
    // bekommen beim Hinzufügen der neuen Spalte automatisch "BEIDE".
    @NotNull(message = "Bitte eine Semesterlage wählen")
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'BEIDE'")
    private Semesterlage semesterTyp = Semesterlage.BEIDE;

    // Viele Module können zu einem Modulbereich gehören.
    // optional = true: Ein Modul darf (vorerst) ohne Modulbereich sein, die Spalte darf null sein.
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "modulbereich_id")
    private Modulbereich modulbereich;

    // true = Das Modul wurde vor Beginn der App bestanden und nur nachträglich eingetragen.
    // Seine CP stecken dann schon in Studiengang.erreichteCp und dürfen nicht doppelt zählen.
    // @ColumnDefault("false"): Bestehende Module in der DB gelten als "nicht nachgetragen".
    @ColumnDefault("false")
    private boolean nachgetragen = false;

    // Alle Prüfungsversuche dieses Moduls, ältester zuerst.
    // cascade = ALL: Versuche werden mit dem Modul gespeichert und gelöscht.
    // orphanRemoval: Ein aus der Liste entfernter Versuch wird auch in der DB gelöscht.
    // Reihenfolge: Versuche ohne Semester (nachgetragen) zuerst, dann nach Semester, dann Id.
    // (Schritt B1: Die alten Felder status/note/fehlversuche bleiben vorerst bestehen.)
    @OneToMany(mappedBy = "modul", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("semester ASC NULLS FIRST, id ASC")
    private List<Versuch> versuche = new ArrayList<>();

    protected Modul() {
        // von JPA benötigt
    }

    public Modul(String name, int creditPoints, int semester) {
        this.name = name;
        this.creditPoints = creditPoints;
        this.semester = semester;
    }

    /**
     * Wahr, wenn das Modul noch nicht bestanden ist und der nächste Fehlversuch
     * das Ende der zulässigen Versuche bedeuten würde.
     */
    public boolean isLetzterVersuch() {
        return status != ModulStatus.BESTANDEN && fehlversuche == maxVersuche - 1;
    }

    /** Wahr, wenn alle zulässigen Versuche aufgebraucht sind. */
    public boolean isVersucheAufgebraucht() {
        return status != ModulStatus.BESTANDEN && fehlversuche >= maxVersuche;
    }

    public Long getId() { return id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getCreditPoints() { return creditPoints; }
    public void setCreditPoints(int creditPoints) { this.creditPoints = creditPoints; }

    public int getSemester() { return semester; }
    public void setSemester(int semester) { this.semester = semester; }

    public Double getNote() { return note; }
    public void setNote(Double note) { this.note = note; }

    public ModulStatus getStatus() { return status; }
    public void setStatus(ModulStatus status) { this.status = status; }

    public int getFehlversuche() { return fehlversuche; }
    public void setFehlversuche(int fehlversuche) { this.fehlversuche = fehlversuche; }

    public int getMaxVersuche() { return maxVersuche; }
    public void setMaxVersuche(int maxVersuche) { this.maxVersuche = maxVersuche; }

    public Studiengang getStudiengang() { return studiengang; }
    void setStudiengang(Studiengang studiengang) { this.studiengang = studiengang; }

    public Semesterlage getSemesterTyp() { return semesterTyp; }
    public void setSemesterTyp(Semesterlage semesterTyp) { this.semesterTyp = semesterTyp; }

    public Modulbereich getModulbereich() { return modulbereich; }
    // Paket-sichtbar: Nur Modulbereich.addModul()/removeModul() soll die Beziehung setzen.
    void setModulbereich(Modulbereich modulbereich) { this.modulbereich = modulbereich; }

    public boolean isNachgetragen() { return nachgetragen; }
    public void setNachgetragen(boolean nachgetragen) { this.nachgetragen = nachgetragen; }

    /** Hängt einen Versuch an und setzt beide Seiten der Beziehung. */
    public void addVersuch(Versuch versuch) {
        versuche.add(versuch);
        versuch.setModul(this);
    }

    /** Entfernt einen Versuch; orphanRemoval löscht ihn dann in der DB. */
    public void removeVersuch(Versuch versuch) {
        versuche.remove(versuch);
        versuch.setModul(null);
    }

    public List<Versuch> getVersuche() { return versuche; }
}
