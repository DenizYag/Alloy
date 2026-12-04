package de.studienplaner.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.ColumnDefault;

import java.util.ArrayList;
import java.util.List;

/**
 * Ein Studiengang, z. B. "B.Sc. Informatik" mit 180 CP und 6 Semestern Regelstudienzeit.
 */
@Entity
public class Studiengang {

    // Höchstlänge des optionalen Nutzernamens.
    public static final int MAX_NUTZERNAME_LAENGE = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Runde 9: Name, Gesamt-LP und Regelstudienzeit prüft der StudiengangService, sobald ein Studium angelegt wird. Ein Profil ohne Studium
    // hat einen leeren Namen und 0 (keine Fantasie-Werte; die Spalten bleiben, wie sie sind).
    private String name;

    private int gesamtCp;

    private int regelstudienzeit;

    /** Runde 9: false = Profil ohne Studium („Studium noch nicht angelegt“); null = alte Profile, die immer ein Studium haben. */
    @Column(name = "studium_angelegt")
    private Boolean studiumAngelegt;

    /** Runde 9: Profilbild als PNG (höchstens 256 × 256, {@code ProfilBild}); null = Initialen und Farbe. Bleibt lokal. */
    @jakarta.persistence.Lob
    @Column(name = "profilbild")
    private byte[] profilbild;

    // EnumType.STRING speichert den Namen ("BACHELOR") statt der Position (0).
    // So bleiben die Daten korrekt, auch wenn man die Enum-Werte später umsortiert.
    // @ColumnDefault: Standardwert in der Datenbank, damit bereits gespeicherte Zeilen
    // beim Hinzufügen der neuen Spalte einen gültigen Wert bekommen.
    // bleibt deutsch: Bean-Validation-Meldungen in Annotationen müssen Compile-Zeit-Konstanten sein (kein Sprache.t möglich)
    @NotNull(message = "Bitte einen Abschluss wählen")
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50)
    @ColumnDefault("'BACHELOR'")
    private Abschluss abschluss = Abschluss.BACHELOR;

    @Min(value = 1, message = "Das aktuelle Semester muss mindestens 1 sein")
    @ColumnDefault("1")
    private int aktuellesSemester = 1;

    // CP, die beim Einrichten der App schon vorhanden waren (z. B. aus früheren Semestern).
    @Min(value = 0, message = "Die erreichten Punkte dürfen nicht negativ sein")
    @ColumnDefault("0")
    private int erreichteCp = 0;

    // Erlaubte Prüfungsversuche pro Modul INSGESAMT (Standard 4: 3 Fehlversuche, der 4. muss klappen).
    // Jedes neue Modul übernimmt diesen Wert als maxVersuche.
    // @ColumnDefault gilt für die neue Spalte ERLAUBTE_VERSUCHE.
    @Min(value = 1, message = "Es muss mindestens 1 Prüfungsversuch erlaubt sein")
    @ColumnDefault("4")
    private int erlaubteVersuche = 4;

    // Lage des 1. Fachsemesters. Daraus folgt die Lage jedes Semesters.
    // Erlaubt sind nur WINTER und SOMMER (BEIDE prüft der StudiengangService).
    @NotNull(message = "Bitte angeben, ob das 1. Fachsemester ein Winter- oder Sommersemester ist")
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50)
    @ColumnDefault("'WINTER'")
    private Semesterlage ersteSemesterLage = Semesterlage.WINTER;

    // Optionaler Name für die Begrüßung im Menü ("Hallo …!"). nullable, damit die bestehende DB
    // ohne Löschen weiterläuft (ddl-auto=update legt die Spalte leer an).
    @Size(max = MAX_NUTZERNAME_LAENGE, message = "Der Name darf höchstens 50 Zeichen lang sein")
    @Column(length = MAX_NUTZERNAME_LAENGE)
    private String nutzerName;

    // Persönliche Angaben und Studienverlauf (A2.1b). Alle nullable und additiv: null = nicht angegeben, Verhalten wie vorher.
    // Kein Enum, damit keine CHECK-Regel in bestehenden Datenbanken entsteht.
    public static final int MAX_HOCHSCHULE_LAENGE = 100;
    /** Anzahl der Akzentfarben für den Initialen-Kreis (0 bis 5); null = Standardgrau. */
    public static final int AVATAR_FARBEN = 6;

    @Column(length = MAX_HOCHSCHULE_LAENGE)
    private String hochschule;

    // "2024W" (WiSe 24/25) oder "2025S" (SoSe 25), gelesen von Studienverlauf.
    @Column(length = 5)
    private String studienbeginn;

    // null = 0
    private Integer angerechneteFachsemester;

    // Eine der zehn Notenstufen (1,0 bis 4,0), Startwert der Zielnote in der Prognose.
    @Column(precision = 2, scale = 1)
    private java.math.BigDecimal wunschNote;

    private Integer avatarFarbe;

    // Ein Studiengang hat viele Module. "mappedBy" verweist auf das Feld "studiengang" in Modul.
    // cascade = ALL: Module werden mit dem Studiengang gespeichert bzw. gelöscht.
    @OneToMany(mappedBy = "studiengang", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("regelsemester ASC NULLS LAST, name ASC")
    private List<Modul> module = new ArrayList<>();

    // Ein Studiengang hat viele Modulbereiche – gleiches Prinzip wie bei den Modulen.
    @OneToMany(mappedBy = "studiengang", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("name ASC")
    private List<Modulbereich> modulbereiche = new ArrayList<>();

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

    /** Wie addModul: setzt beide Seiten der Beziehung. */
    public void addModulbereich(Modulbereich modulbereich) {
        modulbereiche.add(modulbereich);
        modulbereich.setStudiengang(this);
    }

    public void removeModulbereich(Modulbereich modulbereich) {
        modulbereiche.remove(modulbereich);
        modulbereich.setStudiengang(null);
    }

    public Long getId() { return id; }

    public String getName() { return name; }
    public byte[] getProfilbild() { return profilbild; }
    public void setProfilbild(byte[] profilbild) { this.profilbild = profilbild; }
    public boolean isStudiumAngelegt() { return !Boolean.FALSE.equals(studiumAngelegt); }
    public void setStudiumAngelegt(boolean angelegt) { this.studiumAngelegt = angelegt ? null : Boolean.FALSE; }
    public void setName(String name) { this.name = name; }

    public int getGesamtCp() { return gesamtCp; }
    public void setGesamtCp(int gesamtCp) { this.gesamtCp = gesamtCp; }

    public int getRegelstudienzeit() { return regelstudienzeit; }
    public void setRegelstudienzeit(int regelstudienzeit) { this.regelstudienzeit = regelstudienzeit; }

    public Abschluss getAbschluss() { return abschluss; }
    public void setAbschluss(Abschluss abschluss) { this.abschluss = abschluss; }

    public int getAktuellesSemester() { return aktuellesSemester; }
    public void setAktuellesSemester(int aktuellesSemester) { this.aktuellesSemester = aktuellesSemester; }

    public int getErreichteCp() { return erreichteCp; }
    public void setErreichteCp(int erreichteCp) { this.erreichteCp = erreichteCp; }

    public int getErlaubteVersuche() { return erlaubteVersuche; }
    public void setErlaubteVersuche(int erlaubteVersuche) { this.erlaubteVersuche = erlaubteVersuche; }

    public Semesterlage getErsteSemesterLage() { return ersteSemesterLage; }
    public void setErsteSemesterLage(Semesterlage ersteSemesterLage) { this.ersteSemesterLage = ersteSemesterLage; }

    public String getNutzerName() { return nutzerName; }
    public void setNutzerName(String nutzerName) { this.nutzerName = nutzerName; }

    public String getHochschule() { return hochschule; }
    public void setHochschule(String hochschule) { this.hochschule = hochschule; }

    public String getStudienbeginn() { return studienbeginn; }
    public void setStudienbeginn(String studienbeginn) { this.studienbeginn = studienbeginn; }

    public Integer getAngerechneteFachsemester() { return angerechneteFachsemester; }
    public void setAngerechneteFachsemester(Integer angerechneteFachsemester) { this.angerechneteFachsemester = angerechneteFachsemester; }

    public java.math.BigDecimal getWunschNote() { return wunschNote; }
    public void setWunschNote(java.math.BigDecimal wunschNote) { this.wunschNote = wunschNote; }

    public Integer getAvatarFarbe() { return avatarFarbe; }
    public void setAvatarFarbe(Integer avatarFarbe) { this.avatarFarbe = avatarFarbe; }

    /**
     * Lage eines Fachsemesters bei gegebener Lage des 1. Semesters: Ungerade Semester (1, 3, 5 ...) haben dieselbe Lage
     * wie das 1. Semester, gerade (2, 4, 6 ...) die andere. Beispiel: 1. Semester im Winter → Semester 2 ist ein Sommersemester.
     * Nur für die gespeicherte bzw. eine NEUE Lage (Lagenwechsel, Semester-Hinweis); die Lage im Planer kommt aus
     * {@code SemesterDatum.lage} (P2: eine Quelle, die Instanz-Methode ist entfallen).
     */
    public static Semesterlage semesterlage(Semesterlage ersteLage, int semester) {
        // % 2 ist der Rest bei Division durch 2: 1 bei ungeraden, 0 bei geraden Zahlen.
        boolean ungerade = semester % 2 == 1;
        return ungerade ? ersteLage : ersteLage.andere();
    }

    /** Anzeigename mit Abschluss-Kürzel, z. B. "B.Sc. Wirtschaftsinformatik". */
    public String getProfilName() {
        if (!isStudiumAngelegt()) {
            return de.studienplaner.service.Sprache.t("kein Studium", "no degree program"); // Runde 9: Profil ohne Studium
        }
        return abschluss.getKuerzel() + " " + name;
    }

    public List<Modul> getModule() { return module; }

    public List<Modulbereich> getModulbereiche() { return modulbereiche; }
}
