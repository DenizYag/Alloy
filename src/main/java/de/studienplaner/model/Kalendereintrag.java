package de.studienplaner.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Set;

/**
 * Ein Eintrag im Kalender eines Studiengangs. Je nach Art (und damit Typ) sind nur bestimmte Felder
 * gefüllt, alle anderen bleiben null. Die Regeln dazu prüft der KalenderService.
 */
@Entity
public class Kalendereintrag {

    public static final int MAX_TITEL_LAENGE = 80;
    public static final int MAX_KOMMENTAR_LAENGE = 300;
    public static final int MAX_ORT_LAENGE = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "studiengang_id")
    private Studiengang studiengang;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50, nullable = false)
    private KalenderArt art;

    @Column(nullable = false, length = MAX_TITEL_LAENGE)
    private String titel;

    // Optional: gehört der Eintrag zu einem Modul?
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "modul_id")
    private Modul modul;

    @Column(length = MAX_KOMMENTAR_LAENGE)
    private String kommentar;

    // Optional, nur bei Arten mit Ort.
    @Column(length = MAX_ORT_LAENGE)
    private String ort;

    // Fester Termin: Wochentage, an denen er stattfindet (EAGER: werden immer gebraucht).
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "kalendereintrag_wochentage", joinColumns = @JoinColumn(name = "kalendereintrag_id"))
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50, name = "wochentag")
    private Set<DayOfWeek> wochentage = EnumSet.noneOf(DayOfWeek.class);

    private LocalTime beginn;
    private LocalTime ende;

    // Fester Termin und wöchentliche Aufgabe: Wiederholung ab/bis (bis = offen, wenn null).
    private LocalDate startdatum;
    private LocalDate enddatum;

    // Wöchentliche Aufgabe: ab wann in der Woche verfügbar, optional bis wann abzugeben.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50)
    private DayOfWeek verfuegbarWochentag;
    private LocalTime verfuegbarUhrzeit;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50)
    private DayOfWeek fristWochentag;
    private LocalTime fristUhrzeit;

    // Einmalige Frist.
    private LocalDate faelligDatum;
    private LocalTime faelligUhrzeit;

    // Einmalige Aufgabe: optional "Verfügbar ab" (Datum; die Uhrzeit steht in verfuegbarUhrzeit).
    private LocalDate verfuegbarDatum;

    // Nur Übungsblatt: geplante Bearbeitungszeit in Minuten (null = nicht festgelegt, Altbestand). Neue Spalte, nullable.
    @Column(name = "dauer_minuten")
    private Integer dauerMinuten;

    // Nur Lerneinheiten: zu welchem Lernplan sie gehören (null = von Hand angelegt). Neue Spalte, nullable, keine Verknüpfung.
    @Column(name = "lernplan_id")
    private Long lernplanId;

    // Nur Übungsblatt aus einem Materialplan: eigene Abgabe nur dieses Blatts (null = die Frist des Materialplans gilt). Neue Spalte, nullable.
    @Column(name = "frist_abweichung")
    private LocalDate fristAbweichung;

    // Nur Einträge, die ein Materialplan erzeugt hat (Folien, Blätter, Lerneinheiten dazu): dessen Nummer (null = von Hand angelegt). Neue Spalte, nullable.
    @Column(name = "materialplan_id")
    private Long materialplanId;

    // Nur bei der Art ARBEIT: zu welchem Job gehört der Termin (null = "Ohne Job"). Neue Spalte, nullable.
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "job_id")
    private Job job;

    // Nur Einträge aus dem Kalender-Import (ICS): Quelle (STINE oder MOODLE), UID der Quelle (nie angezeigt), ursprüngliches Datum des
    // Vorkommens und "Anwesenheitspflicht" (null/false = blockiert nie). Neue Spalten, nullable.
    @Column(name = "import_quelle", length = 20)
    private String importQuelle;
    @Column(name = "import_uid", length = 255)
    private String importUid;
    @Column(name = "import_vorkommen")
    private LocalDate importVorkommen;
    @Column(name = "blockiert_lernzeit")
    private Boolean blockiertLernzeit;

    // Lern-Timer: der zuletzt erreichte Stand ("Bis Seite 12"); null = keiner.
    @Column(name = "lern_stand", length = 100)
    private String lernStand;


    /** Für JPA. */
    protected Kalendereintrag() {
    }

    public Kalendereintrag(Studiengang studiengang, KalenderArt art, String titel) {
        this.studiengang = studiengang;
        this.art = art;
        this.titel = titel;
    }

    public Long getId() { return id; }
    public Studiengang getStudiengang() { return studiengang; }
    public KalenderArt getArt() { return art; }
    public void setArt(KalenderArt art) { this.art = art; }
    /**
     * Der Typ ergibt sich aus der Art und, bei Aufgaben-Arten, aus dem Haken "Wöchentlich": Ein Wochentag bei
     * "Verfügbar ab" bedeutet wöchentlich, sonst ist es eine einmalige Aufgabe oder Frist.
     */
    public KalenderTyp getTyp() {
        if (art.getTyp() == KalenderTyp.FESTER_TERMIN) {
            return KalenderTyp.FESTER_TERMIN;
        }
        return verfuegbarWochentag != null ? KalenderTyp.WOECHENTLICHE_AUFGABE : KalenderTyp.EINMALIGE_FRIST;
    }
    public String getTitel() { return titel; }
    public void setTitel(String titel) { this.titel = titel; }
    public Modul getModul() { return modul; }
    public void setModul(Modul modul) { this.modul = modul; }
    public String getOrt() { return ort; }
    public void setOrt(String ort) { this.ort = ort; }
    public String getKommentar() { return kommentar; }
    public void setKommentar(String kommentar) { this.kommentar = kommentar; }
    public Set<DayOfWeek> getWochentage() { return wochentage; }
    public void setWochentage(Set<DayOfWeek> neu) {
        wochentage.clear();
        if (neu != null) {
            wochentage.addAll(neu);
        }
    }
    public LocalTime getBeginn() { return beginn; }
    public void setBeginn(LocalTime beginn) { this.beginn = beginn; }
    public LocalTime getEnde() { return ende; }
    public void setEnde(LocalTime ende) { this.ende = ende; }
    public LocalDate getStartdatum() { return startdatum; }
    public void setStartdatum(LocalDate startdatum) { this.startdatum = startdatum; }
    public LocalDate getEnddatum() { return enddatum; }
    public void setEnddatum(LocalDate enddatum) { this.enddatum = enddatum; }
    public DayOfWeek getVerfuegbarWochentag() { return verfuegbarWochentag; }
    public void setVerfuegbarWochentag(DayOfWeek w) { this.verfuegbarWochentag = w; }
    public LocalTime getVerfuegbarUhrzeit() { return verfuegbarUhrzeit; }
    public void setVerfuegbarUhrzeit(LocalTime u) { this.verfuegbarUhrzeit = u; }
    public DayOfWeek getFristWochentag() { return fristWochentag; }
    public void setFristWochentag(DayOfWeek w) { this.fristWochentag = w; }
    public LocalTime getFristUhrzeit() { return fristUhrzeit; }
    public void setFristUhrzeit(LocalTime u) { this.fristUhrzeit = u; }
    public LocalDate getVerfuegbarDatum() { return verfuegbarDatum; }
    public void setVerfuegbarDatum(LocalDate d) { this.verfuegbarDatum = d; }
    public LocalDate getFaelligDatum() { return faelligDatum; }
    public void setFaelligDatum(LocalDate d) { this.faelligDatum = d; }
    public LocalDate getFristAbweichung() { return fristAbweichung; }
    public void setFristAbweichung(LocalDate d) { this.fristAbweichung = d; }
    /** Die Abgabe der einmaligen Frist: die eigene Abweichung dieses Blatts, sonst das Datum aus dem Materialplan. Einzige Stelle dieser Rechnung. */
    public LocalDate abgabeDatum() { return fristAbweichung != null ? fristAbweichung : faelligDatum; }
    public LocalTime getFaelligUhrzeit() { return faelligUhrzeit; }
    public void setFaelligUhrzeit(LocalTime u) { this.faelligUhrzeit = u; }
    public Long getLernplanId() { return lernplanId; }
    public void setLernplanId(Long lernplanId) { this.lernplanId = lernplanId; }
    public Long getMaterialplanId() { return materialplanId; }
    public void setMaterialplanId(Long materialplanId) { this.materialplanId = materialplanId; }
    public Integer getDauerMinuten() { return dauerMinuten; }
    public void setDauerMinuten(Integer dauerMinuten) { this.dauerMinuten = dauerMinuten; }
    public String getImportQuelle() { return importQuelle; }
    public String getImportUid() { return importUid; }
    public LocalDate getImportVorkommen() { return importVorkommen; }
    public boolean isBlockiertLernzeit() { return Boolean.TRUE.equals(blockiertLernzeit); }
    public void setBlockiertLernzeit(boolean b) { this.blockiertLernzeit = b; }
    /** Kam der Eintrag aus dem Kalender-Import? */
    public boolean istImportiert() { return importQuelle != null; }
    public void importMarkieren(String quelle, String uid, LocalDate vorkommen) {
        this.importQuelle = quelle;
        this.importUid = uid;
        this.importVorkommen = vorkommen;
    }
    public Job getJob() { return job; }
    public void setJob(Job job) { this.job = job; }
    public String getLernStand() { return lernStand; }
    public void setLernStand(String lernStand) { this.lernStand = lernStand; }
}
