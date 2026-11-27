package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDate;

/**
 * Ein gespeicherter Lernplan eines Profils. Die Profil-ID ist bewusst keine Verknüpfung (wie bei {@link Einstellung}): Der
 * StudiengangService löscht die Pläne mit dem Profil. Die Ziel-Stufe steht als Text (kein Enum-Typ, keine CHECK-Regel). Die Lerneinheiten
 * des Plans sind Kalendereinträge der Art LERNEINHEIT mit der Nummer dieses Plans.
 */
@Entity
@Table(name = "lernplan", indexes = @Index(name = "ix_lernplan_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class Lernplan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(name = "semester_nummer", nullable = false)
    private int semesterNummer;

    @Column(name = "semester_text", length = 40)
    private String semesterText;

    @Column(nullable = false)
    private boolean aktiv;

    @Column(name = "ziel_stufe", length = 20)
    private String zielStufe;

    @Column(name = "plan_start")
    private LocalDate planStart;

    @Column(name = "erstellt_am")
    private LocalDate erstelltAm;

    /** Option "Lernmaterial als Einheiten verwenden"; null = Standard (An, wenn ein Modul Material hat). Nur additiv, nullable. */
    @Column(name = "material_als_einheiten")
    private Boolean materialAlsEinheiten;

    /** Für JPA. */
    protected Lernplan() {
    }

    public Lernplan(Long studiengangId, String name, int semesterNummer, String semesterText, String zielStufe, LocalDate planStart,
                    LocalDate erstelltAm) {
        this.studiengangId = studiengangId;
        this.name = name;
        this.semesterNummer = semesterNummer;
        this.semesterText = semesterText;
        this.zielStufe = zielStufe;
        this.planStart = planStart;
        this.erstelltAm = erstelltAm;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getSemesterNummer() { return semesterNummer; }
    public void setSemesterNummer(int semesterNummer) { this.semesterNummer = semesterNummer; }
    public String getSemesterText() { return semesterText; }
    public void setSemesterText(String semesterText) { this.semesterText = semesterText; }
    public boolean isAktiv() { return aktiv; }
    public void setAktiv(boolean aktiv) { this.aktiv = aktiv; }
    public String getZielStufe() { return zielStufe; }
    public void setZielStufe(String zielStufe) { this.zielStufe = zielStufe; }
    public LocalDate getPlanStart() { return planStart; }
    public void setPlanStart(LocalDate planStart) { this.planStart = planStart; }
    public LocalDate getErstelltAm() { return erstelltAm; }
    public Boolean getMaterialAlsEinheiten() { return materialAlsEinheiten; }
    public void setMaterialAlsEinheiten(Boolean materialAlsEinheiten) { this.materialAlsEinheiten = materialAlsEinheiten; }
}
