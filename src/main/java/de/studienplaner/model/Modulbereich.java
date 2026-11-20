package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.ArrayList;
import java.util.List;

/**
 * Ein Modulbereich innerhalb eines Studiengangs, z. B. "Wahlpflicht" oder "Informatik".
 * Er legt fest, wie viele CP (und ggf. Module) man in diesem Bereich braucht.
 */
@Entity
public class Modulbereich {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Bitte einen Namen für den Modulbereich angeben")
    private String name;

    // So viele CP muss man in diesem Bereich mindestens sammeln.
    @Min(value = 0, message = "Die Mindestpunkte dürfen nicht negativ sein")
    private int mindestCp;

    // true = Pflichtbereich: Alle Module, die die Mindest-CP füllen, müssen als Module ANGELEGT sein
    // (nicht abgeschlossen). false = Wahlpflicht, Module müssen nicht sofort angelegt werden.
    // Wirkung: StatistikService.berechneBereich liefert eine Warnung, solange CP fehlen.
    // Die Spalte heißt wie früher; sie steht in bestehenden Datenbanken als NOT NULL.
    @Column(name = "pflichtbereich", nullable = false)
    private boolean pflichtbereich = false;

    // Integer statt int: Der Wert darf null sein, also "keine Vorgabe".
    // @Min greift nur, wenn ein Wert gesetzt ist; null ist erlaubt.
    @Min(value = 0, message = "Die Mindestanzahl Module darf nicht negativ sein")
    private Integer mindestModule;

    @Min(value = 0, message = "Die Höchstanzahl Module darf nicht negativ sein")
    private Integer maximalModule;

    // CP, die in diesem Bereich beim Einrichten schon erreicht waren.
    @Min(value = 0, message = "Die erreichten Punkte dürfen nicht negativ sein")
    private int erreichteCp = 0;

    // Wertung der Module dieses Bereichs in der Gesamtnote; ein Modul kann sie überschreiben.
    // Pflicht im Service (null wird NORMAL); die Spalte bleibt nullable wegen ddl-auto=update (WertungReparatur füllt Altdaten).
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50)
    private Wertung wertung;

    // Stelle in der Reihenfolge der Bereiche (1 = ganz vorn); null = noch keine (die Reparatur beim Start vergibt sie einmalig).
    private Integer position;

    // Schlüssel der Bereichsfarbe (BereichsFarbe); null = Farbe nach der Reihenfolge im Profil, nichts gespeichert.
    @Column(length = 30)
    private String farbe;

    // Wahl- oder Freibereich (Semester-Planer: seine Module haben immer niedrigere Priorität als Pflichtbereiche); null = aus.
    @Column(name = "wahl_frei")
    private Boolean wahlFrei;

    // Viele Modulbereiche gehören zu einem Studiengang. LAZY: Der Studiengang wird nur bei Bedarf geladen.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "studiengang_id")
    private Studiengang studiengang;

    // Die Module dieses Bereichs. "mappedBy" verweist auf das Feld "modulbereich" in Modul.
    // Kein cascade: Die Module gehören dem Studiengang, der Modulbereich ordnet sie nur zu.
    @OneToMany(mappedBy = "modulbereich")
    @OrderBy("regelsemester ASC NULLS LAST, name ASC")
    private List<Modul> module = new ArrayList<>();

    protected Modulbereich() {
        // von JPA benötigt
    }

    public Modulbereich(String name, int mindestCp) {
        this.name = name;
        this.mindestCp = mindestCp;
    }

    public Modulbereich(String name, int mindestCp, boolean pflichtbereich) {
        this(name, mindestCp);
        this.pflichtbereich = pflichtbereich;
    }

    /** Ordnet ein Modul diesem Bereich zu und setzt beide Seiten der Beziehung. */
    public void addModul(Modul modul) {
        module.add(modul);
        modul.setModulbereich(this);
    }

    /** Löst die Zuordnung. Das Modul selbst bleibt im Studiengang erhalten. */
    public void removeModul(Modul modul) {
        module.remove(modul);
        modul.setModulbereich(null);
    }

    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }

    public boolean isWahlFrei() { return Boolean.TRUE.equals(wahlFrei); }
    public void setWahlFrei(boolean wahlFrei) { this.wahlFrei = wahlFrei; }

    public String getFarbe() { return farbe; }
    public void setFarbe(String farbe) { this.farbe = farbe; }

    public Wertung getWertung() { return wertung; }
    public void setWertung(Wertung wertung) { this.wertung = wertung; }

    public Long getId() { return id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getMindestCp() { return mindestCp; }
    public void setMindestCp(int mindestCp) { this.mindestCp = mindestCp; }

    // Bei boolean heißt der Getter nach Java-Konvention "is..." statt "get...".
    public boolean isPflichtbereich() { return pflichtbereich; }
    public void setPflichtbereich(boolean pflichtbereich) { this.pflichtbereich = pflichtbereich; }

    public Integer getMindestModule() { return mindestModule; }
    public void setMindestModule(Integer mindestModule) { this.mindestModule = mindestModule; }

    public Integer getMaximalModule() { return maximalModule; }
    public void setMaximalModule(Integer maximalModule) { this.maximalModule = maximalModule; }

    public int getErreichteCp() { return erreichteCp; }
    public void setErreichteCp(int erreichteCp) { this.erreichteCp = erreichteCp; }

    public Studiengang getStudiengang() { return studiengang; }
    // Paket-sichtbar: Nur Studiengang.addModulbereich() soll die Beziehung setzen.
    void setStudiengang(Studiengang studiengang) { this.studiengang = studiengang; }

    public List<Modul> getModule() { return module; }
}
