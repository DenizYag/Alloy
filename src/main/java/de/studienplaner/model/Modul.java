package de.studienplaner.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.MapKeyColumn;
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
import jakarta.persistence.Column;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ein Modul innerhalb eines Studiengangs mit seinen Prüfungsversuchen.
 * <p>
 * Status, Note und Fehlversuche werden nicht gespeichert, sondern aus der Liste
 * {@code versuche} berechnet. So können sie nie im Widerspruch zu den Versuchen stehen.
 * Achtung: Die Liste wird LAZY geladen. Die berechneten Getter nur innerhalb
 * einer Transaktion aufrufen (z. B. in einer Methode des ModulService).
 */
@Entity
public class Modul {

    public static final int MAX_KUERZEL_LAENGE = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Bitte einen Modulnamen angeben")
    private String name;

    @Min(value = 1, message = "Ein Modul hat mindestens 1 Punkt")
    private int creditPoints;

    // Semester laut Studienplan (Empfehlung), optional. Das echte Semester steht im Versuch.
    // Integer statt int: null = keine Angabe. @Min/@Max prüfen nur gesetzte Werte.
    @Min(value = 1, message = "Das Regelsemester muss mindestens 1 sein")
    @Max(value = 20, message = "Das Regelsemester darf höchstens 20 sein")
    private Integer regelsemester;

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
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50)
    @ColumnDefault("'BEIDE'")
    private Semesterlage semesterTyp = Semesterlage.BEIDE;

    // Viele Module können zu einem Modulbereich gehören.
    // optional = true: Ein Modul darf (vorerst) ohne Modulbereich sein, die Spalte darf null sein.
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "modulbereich_id")
    private Modulbereich modulbereich;

    // true = Das Modul wurde vor Beginn der App bestanden und nur nachträglich eingetragen.
    // Seine CP stecken dann schon in Studiengang.erreichteCp und dürfen nicht doppelt zählen.
    // Nach dem Anlegen unveränderlich; der ModulService legt dazu einen BESTANDEN-Versuch an.
    // @ColumnDefault("false"): Bestehende Module in der DB gelten als "nicht nachgetragen".
    @ColumnDefault("false")
    private boolean nachgetragen = false;

    // Wertung in der Gesamtnote. null = wie der Bereich (und ohne Bereich: normal). Nullable wegen ddl-auto=update.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50)
    private Wertung wertung;

    // ---------- Weitere Angaben (alle optional, alle nullable; null = nicht angegeben) ----------

    // Kürzel (z. B. aus dem Modulhandbuch), pro Profil eindeutig, wenn gesetzt (prüft der Service).
    @Column(length = MAX_KUERZEL_LAENGE)
    private String kuerzel;

    @Column(length = 500)
    private String studienleistung;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50)
    private Pruefungsform pruefungsform;

    // Freitext, nur bei der Prüfungsform "Sonstige".
    @Column(name = "pruefungsform_text", length = 200)
    private String pruefungsformText;

    // Prüfungsdauer: EIN Wert in Minuten. Die Spalte heißt aus früherer Zeit "pruefung_von_min" und gilt als dieser Wert;
    // die alte Spalte "pruefung_bis_min" bleibt ungenutzt in der Datenbank (nichts wird gelöscht, nichts umgerechnet).
    @Column(name = "pruefung_von_min")
    private Integer pruefungMinuten;

    // Boolean statt boolean: null = unbekannt.
    @Column(name = "muendlich_moeglich")
    private Boolean muendlichMoeglich;

    @Column(length = 300)
    private String benotung;

    @Column(name = "uebungs_cp", precision = 5, scale = 2)
    private BigDecimal uebungsCp;

    // Präsenz in Stunden (0 ist ein echter Wert, z. B. beim Abschlussmodul); das Formular rechnet SWS × 14.
    @Column(name = "praesenz_stunden")
    private Integer praesenzStunden;

    @Column(name = "selbststudium_stunden")
    private Integer selbststudiumStunden;

    @Column(name = "eigener_lernaufwand_stunden")
    private Integer eigenerLernaufwandStunden;

    // Herkunft je Feld (Schlüssel = Name von ModulFeld, Wert = Name von Herkunft), Tabelle modul_herkunft. LAZY: nur in der
    // Transaktion des Service lesen.
    @ElementCollection
    @CollectionTable(name = "modul_herkunft", joinColumns = @JoinColumn(name = "modul_id"))
    @MapKeyColumn(name = "feld", length = 50)
    @Column(name = "quelle", length = 50)
    private Map<String, String> herkunft = new HashMap<>();

    // Alle Prüfungsversuche dieses Moduls, ältester zuerst.
    // cascade = ALL: Versuche werden mit dem Modul gespeichert und gelöscht.
    // orphanRemoval: Ein aus der Liste entfernter Versuch wird auch in der DB gelöscht.
    // Reihenfolge: Versuche ohne Semester (nachgetragen) zuerst, dann nach Semester, dann Id.
    @OneToMany(mappedBy = "modul", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("semester ASC NULLS FIRST, terminNr ASC NULLS FIRST, id ASC")
    private List<Versuch> versuche = new ArrayList<>();

    // Verbindliche Voraussetzungen: Gruppen (ODER innerhalb, UND zwischen den Gruppen) und optional "mindestens X CP bestanden".
    // Neue Tabellen bzw. eine nullable Spalte; LAZY, nur im ModulService lesen.
    @OneToMany(mappedBy = "modul", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("nummer ASC, id ASC")
    private List<Voraussetzungsgruppe> voraussetzungen = new ArrayList<>();

    @Column(name = "voraussetzung_mindest_cp")
    private Integer voraussetzungMindestCp;

    protected Modul() {
        // von JPA benötigt
    }

    /** @param regelsemester Semester laut Studienplan, darf null sein */
    public Modul(String name, int creditPoints, Integer regelsemester) {
        this.name = name;
        this.creditPoints = creditPoints;
        this.regelsemester = regelsemester;
    }

    // ---------- Aus den Versuchen berechnet (kein eigenes Feld in der DB) ----------
    // JPA liest die Felder direkt (die Annotationen stehen an den Feldern).
    // Getter ohne passendes Feld ignoriert JPA deshalb, @Transient ist nicht nötig.

    /** Anzahl der Versuche mit dem Ergebnis NICHT_BESTANDEN. */
    public int getFehlversuche() {
        // stream(): geht die Liste durch; filter(): behält nur passende; count(): zählt.
        return (int) versuche.stream()
                .filter(versuch -> versuch.getErgebnis() == Versuchsergebnis.NICHT_BESTANDEN)
                .count();
    }

    /** BESTANDEN, wenn ein Versuch bestanden ist; sonst NICHT_BESTANDEN bei mindestens 1 Fehlversuch; sonst OFFEN. */
    public ModulStatus getStatus() {
        if (getBestandenerVersuch() != null) {
            return ModulStatus.BESTANDEN;
        }
        return getFehlversuche() >= 1 ? ModulStatus.NICHT_BESTANDEN : ModulStatus.OFFEN;
    }

    /** Note des bestandenen Versuchs, sonst null. */
    public Double getNote() {
        Versuch bestanden = getBestandenerVersuch();
        return bestanden == null ? null : bestanden.getNote();
    }

    /**
     * Der FRÜHESTE eingeplante Versuch (kleinstes Semester), oder null, wenn es keinen gibt.
     * Ein Modul kann in mehreren Semestern eingeplant sein; Ergebnisse gelten immer für diesen.
     */
    public Versuch getGeplanterVersuch() {
        List<Versuch> geplante = getGeplanteVersuche();
        return geplante.isEmpty() ? null : geplante.get(0);
    }

    /** Alle eingeplanten Versuche (Ergebnis GEPLANT), sortiert nach Semester. */
    public List<Versuch> getGeplanteVersuche() {
        return versuche.stream()
                .filter(versuch -> versuch.getErgebnis() == Versuchsergebnis.GEPLANT)
                // Comparator.comparing: sortiert nach dem Semester; eingeplante haben immer eines.
                .sorted(Comparator.comparing(Versuch::getSemester).thenComparing(Versuch::getTermin))
                .toList();
    }

    /**
     * Wahr, wenn das Modul noch nicht bestanden ist und der nächste Fehlversuch
     * das Ende der zulässigen Versuche bedeuten würde.
     */
    public boolean isLetzterVersuch() {
        return getStatus() != ModulStatus.BESTANDEN && getFehlversuche() == maxVersuche - 1;
    }

    /** Wahr, wenn alle zulässigen Versuche aufgebraucht sind. */
    public boolean isVersucheAufgebraucht() {
        return getStatus() != ModulStatus.BESTANDEN && getFehlversuche() >= maxVersuche;
    }

    /** Der bestandene Versuch, oder null, wenn das Modul (noch) nicht bestanden ist. */
    public Versuch getBestandenerVersuch() {
        return versuche.stream()
                .filter(versuch -> versuch.getErgebnis() == Versuchsergebnis.BESTANDEN)
                .findFirst()
                .orElse(null);
    }

    /** Die Wertung, die gilt: die des Moduls, sonst die des Bereichs, sonst NORMAL. */
    public Wertung getWirksameWertung() {
        if (wertung != null) {
            return wertung;
        }
        if (modulbereich != null && modulbereich.getWertung() != null) {
            return modulbereich.getWertung();
        }
        return Wertung.NORMAL;
    }

    public Wertung getWertung() { return wertung; }
    public void setWertung(Wertung wertung) { this.wertung = wertung; }

    public Long getId() { return id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getCreditPoints() { return creditPoints; }
    public void setCreditPoints(int creditPoints) { this.creditPoints = creditPoints; }

    public Integer getRegelsemester() { return regelsemester; }
    public void setRegelsemester(Integer regelsemester) { this.regelsemester = regelsemester; }

    public int getMaxVersuche() { return maxVersuche; }
    public void setMaxVersuche(int maxVersuche) { this.maxVersuche = maxVersuche; }

    public Studiengang getStudiengang() { return studiengang; }
    void setStudiengang(Studiengang studiengang) { this.studiengang = studiengang; }

    public String getKuerzel() { return kuerzel; }
    public void setKuerzel(String kuerzel) { this.kuerzel = kuerzel; }
    public String getStudienleistung() { return studienleistung; }
    public void setStudienleistung(String studienleistung) { this.studienleistung = studienleistung; }
    public Pruefungsform getPruefungsform() { return pruefungsform; }
    public void setPruefungsform(Pruefungsform pruefungsform) { this.pruefungsform = pruefungsform; }
    public String getPruefungsformText() { return pruefungsformText; }
    public void setPruefungsformText(String pruefungsformText) { this.pruefungsformText = pruefungsformText; }
    public Integer getPruefungMinuten() { return pruefungMinuten; }
    public void setPruefungMinuten(Integer pruefungMinuten) { this.pruefungMinuten = pruefungMinuten; }
    public Boolean getMuendlichMoeglich() { return muendlichMoeglich; }
    public void setMuendlichMoeglich(Boolean muendlichMoeglich) { this.muendlichMoeglich = muendlichMoeglich; }
    public String getBenotung() { return benotung; }
    public void setBenotung(String benotung) { this.benotung = benotung; }
    public BigDecimal getUebungsCp() { return uebungsCp; }
    public void setUebungsCp(BigDecimal uebungsCp) { this.uebungsCp = uebungsCp; }
    public Integer getPraesenzStunden() { return praesenzStunden; }
    public void setPraesenzStunden(Integer praesenzStunden) { this.praesenzStunden = praesenzStunden; }
    public Integer getSelbststudiumStunden() { return selbststudiumStunden; }
    public void setSelbststudiumStunden(Integer selbststudiumStunden) { this.selbststudiumStunden = selbststudiumStunden; }
    public Integer getEigenerLernaufwandStunden() { return eigenerLernaufwandStunden; }
    public void setEigenerLernaufwandStunden(Integer eigenerLernaufwandStunden) {
        this.eigenerLernaufwandStunden = eigenerLernaufwandStunden;
    }
    /** Die Herkunft je Feld (Name von ModulFeld → Name von Herkunft); verändern nur über den ModulService. */
    public Map<String, String> getHerkunft() { return herkunft; }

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

    public List<Voraussetzungsgruppe> getVoraussetzungen() { return voraussetzungen; }

    public Integer getVoraussetzungMindestCp() { return voraussetzungMindestCp; }
    public void setVoraussetzungMindestCp(Integer voraussetzungMindestCp) { this.voraussetzungMindestCp = voraussetzungMindestCp; }
}
