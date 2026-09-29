package de.studienplaner.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.ArrayList;
import java.util.List;

/**
 * Ein Studiengang, z. B. "B.Sc. Informatik" mit 180 CP und 6 Semestern Regelstudienzeit.
 */
@Entity
public class Studiengang {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Bitte einen Namen angeben")
    private String name;

    @Min(value = 1, message = "Das CP-Ziel muss mindestens 1 sein")
    private int gesamtCp;

    @Min(value = 1, message = "Die Regelstudienzeit muss mindestens 1 Semester betragen")
    private int regelstudienzeit;

    // Ein Studiengang hat viele Module. "mappedBy" verweist auf das Feld "studiengang" in Modul.
    // cascade = ALL: Module werden mit dem Studiengang gespeichert bzw. gelöscht.
    @OneToMany(mappedBy = "studiengang", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("semester ASC, name ASC")
    private List<Modul> module = new ArrayList<>();

    protected Studiengang() {
        // von JPA benötigt
    }

    public Studiengang(String name, int gesamtCp, int regelstudienzeit) {
        this.name = name;
        this.gesamtCp = gesamtCp;
        this.regelstudienzeit = regelstudienzeit;
    }

    /** Hilfsmethode, die beide Seiten der Beziehung konsistent hält. */
    public void addModul(Modul modul) {
        module.add(modul);
        modul.setStudiengang(this);
    }

    public void removeModul(Modul modul) {
        module.remove(modul);
        modul.setStudiengang(null);
    }

    public Long getId() { return id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getGesamtCp() { return gesamtCp; }
    public void setGesamtCp(int gesamtCp) { this.gesamtCp = gesamtCp; }

    public int getRegelstudienzeit() { return regelstudienzeit; }
    public void setRegelstudienzeit(int regelstudienzeit) { this.regelstudienzeit = regelstudienzeit; }

    public List<Modul> getModule() { return module; }
}
