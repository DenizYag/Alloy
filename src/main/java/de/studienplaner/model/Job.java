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

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Set;

/**
 * Ein Job (Nebenjob, Werkstudent, Honorarkraft) eines Profils. Die Arbeitstermine sind Kalendereinträge der Art
 * ARBEIT, die auf den Job zeigen. Geld ist immer BigDecimal. Die Regeln prüft der JobService.
 */
@Entity
public class Job {

    public static final int MAX_NAME_LAENGE = 60;
    public static final int MAX_ARBEITGEBER_LAENGE = 100;
    public static final int MAX_ORT_LAENGE = 100;
    public static final int MAX_KOMMENTAR_LAENGE = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "studiengang_id")
    private Studiengang studiengang;

    @Column(nullable = false, length = MAX_NAME_LAENGE)
    private String name;

    @Column(length = MAX_ARBEITGEBER_LAENGE)
    private String arbeitgeber;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50, nullable = false)
    private Verguetung verguetung;

    // Nur bei LOHN: der Betrag je Einheit (Einheit = einheitMinuten, null = 60 Minuten, also der Stundenlohn).
    @Column(precision = 10, scale = 2)
    private BigDecimal stundenlohn;

    // Nur bei LOHN: Länge der Einheit in Minuten (z. B. 45 bei einem Honorar je 45 Minuten); null = 60. Neue Spalte.
    @Column(name = "einheit_minuten")
    private Integer einheitMinuten;

    // Nur bei GEHALT: der feste Monatsbetrag, bei "nach Stunden" der Stundenlohn (dieselbe Spalte).
    @Column(precision = 10, scale = 2)
    private BigDecimal monatsgehalt;

    // Nur bei GEHALT: true = Monatsbetrag aus den Ist-Stunden des Monats (Runde 12); null = festes Monatsgehalt. Bleibt
    // für diesen Wert erhalten, damit bestehende Profile unverändert sind.
    @Column(name = "gehalt_nach_stunden")
    private Boolean gehaltNachStunden;

    // Nur bei GEHALT: die Berechnungsart als Text (VARCHAR, keine Enum-Spalte): null, NACH_STUNDEN oder NACH_SOLL_STUNDEN.
    // Ist sie null, gilt der alte Boolean oben. Neue Spalte.
    @Column(name = "gehaltsart", length = 50)
    private String gehaltsartName;

    // Nur bei GEHALT, alles freiwillig und neu (nullable): Soll-Stunden pro Woche schalten das Stundenkonto ein.
    @Column(name = "soll_stunden_pro_woche", precision = 6, scale = 2)
    private BigDecimal sollStundenProWoche;

    @Column(name = "wochen_pro_monat", precision = 5, scale = 2)
    private BigDecimal wochenProMonat;

    @Column(name = "startsaldo_stunden", precision = 8, scale = 2)
    private BigDecimal startsaldoStunden;

    /** Weg zur Arbeit in Minuten (freiwillig, neu und nullable): Davor und danach plant der Lernplaner keine Lerneinheit. */
    @Column(name = "weg_minuten")
    private Integer wegMinuten;

    // Freiwillig: Fehlt "seit", gilt das Datum des ersten Einsatzes als Beginn (JobService.wirksamerBeginn).
    @Column(name = "beschaeftigt_seit")
    private LocalDate beschaeftigtSeit;

    // null = laufend.
    private LocalDate beschaeftigtBis;

    // Feste Zeiten (optional): Wochentage, von, bis, Ort. Sie belegen nur das Termin-Formular vor.
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "job_wochentage", joinColumns = @JoinColumn(name = "job_id"))
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50, name = "wochentag")
    private Set<DayOfWeek> festeWochentage = EnumSet.noneOf(DayOfWeek.class);

    private LocalTime zeitVon;
    private LocalTime zeitBis;

    @Column(length = MAX_ORT_LAENGE)
    private String ort;

    @Column(length = MAX_KOMMENTAR_LAENGE)
    private String kommentar;

    /** Für JPA. */
    protected Job() {
    }

    public Job(Studiengang studiengang, String name, Verguetung verguetung, LocalDate beschaeftigtSeit) {
        this.studiengang = studiengang;
        this.name = name;
        this.verguetung = verguetung;
        this.beschaeftigtSeit = beschaeftigtSeit;
    }

    public Long getId() { return id; }
    public Studiengang getStudiengang() { return studiengang; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getArbeitgeber() { return arbeitgeber; }
    public void setArbeitgeber(String arbeitgeber) { this.arbeitgeber = arbeitgeber; }
    public Verguetung getVerguetung() { return verguetung; }
    public void setVerguetung(Verguetung verguetung) { this.verguetung = verguetung; }
    public BigDecimal getStundenlohn() { return stundenlohn; }
    public void setStundenlohn(BigDecimal stundenlohn) { this.stundenlohn = stundenlohn; }
    public Integer getEinheitMinuten() { return einheitMinuten; }
    public void setEinheitMinuten(Integer einheitMinuten) { this.einheitMinuten = einheitMinuten; }
    public BigDecimal getMonatsgehalt() { return monatsgehalt; }
    public void setMonatsgehalt(BigDecimal monatsgehalt) { this.monatsgehalt = monatsgehalt; }
    public Gehaltsart getGehaltsart() {
        if (gehaltsartName != null) {
            return Gehaltsart.valueOf(gehaltsartName);
        }
        return Boolean.TRUE.equals(gehaltNachStunden) ? Gehaltsart.NACH_STUNDEN : Gehaltsart.FEST;
    }
    public void setGehaltsart(Gehaltsart art) {
        // FEST wird als "leer" gespeichert; der alte Boolean bleibt für NACH_STUNDEN in Takt.
        this.gehaltsartName = art == null || art == Gehaltsart.FEST ? null : art.name();
        this.gehaltNachStunden = art == Gehaltsart.NACH_STUNDEN ? Boolean.TRUE : null;
    }
    /** Gehalt, dessen Monatsbetrag aus den Ist-Stunden des Monats entsteht (der Betrag ist dann der Stundenlohn). */
    public boolean istGehaltNachStunden() {
        return verguetung == Verguetung.GEHALT && getGehaltsart() == Gehaltsart.NACH_STUNDEN;
    }
    /** Gehalt aus Soll-Stunden × Wochen × Stundenlohn, jeden Monat gleich (der Betrag ist der Stundenlohn). */
    public boolean istGehaltNachSoll() {
        return verguetung == Verguetung.GEHALT && getGehaltsart() == Gehaltsart.NACH_SOLL_STUNDEN;
    }
    /** Hat das Job-Profil ein Stundenkonto? Nur bei Gehalt (monatlich) mit gesetzten Soll-Stunden pro Woche. */
    public boolean hatStundenkonto() {
        // Bei "Stundenlohn × Ist-Stunden" gibt es keine vereinbarten Stunden und damit kein Konto.
        return verguetung == Verguetung.GEHALT && getGehaltsart() != Gehaltsart.NACH_STUNDEN
                && de.studienplaner.service.Stundenkonto.hatKonto(sollStundenProWoche);
    }
    public BigDecimal getSollStundenProWoche() { return sollStundenProWoche; }
    public void setSollStundenProWoche(BigDecimal wert) { this.sollStundenProWoche = wert; }
    public BigDecimal getWochenProMonat() { return wochenProMonat; }
    public void setWochenProMonat(BigDecimal wert) { this.wochenProMonat = wert; }
    public Integer getWegMinuten() { return wegMinuten; }
    public void setWegMinuten(Integer minuten) { this.wegMinuten = minuten; }
    public BigDecimal getStartsaldoStunden() { return startsaldoStunden; }
    public void setStartsaldoStunden(BigDecimal wert) { this.startsaldoStunden = wert; }
    public LocalDate getBeschaeftigtSeit() { return beschaeftigtSeit; }
    public void setBeschaeftigtSeit(LocalDate beschaeftigtSeit) { this.beschaeftigtSeit = beschaeftigtSeit; }
    public LocalDate getBeschaeftigtBis() { return beschaeftigtBis; }
    public void setBeschaeftigtBis(LocalDate beschaeftigtBis) { this.beschaeftigtBis = beschaeftigtBis; }
    public Set<DayOfWeek> getFesteWochentage() { return festeWochentage; }
    public void setFesteWochentage(Set<DayOfWeek> neu) {
        festeWochentage.clear();
        if (neu != null) {
            festeWochentage.addAll(neu);
        }
    }
    public LocalTime getZeitVon() { return zeitVon; }
    public void setZeitVon(LocalTime zeitVon) { this.zeitVon = zeitVon; }
    public LocalTime getZeitBis() { return zeitBis; }
    public void setZeitBis(LocalTime zeitBis) { this.zeitBis = zeitBis; }
    public String getOrt() { return ort; }
    public void setOrt(String ort) { this.ort = ort; }
    public String getKommentar() { return kommentar; }
    public void setKommentar(String kommentar) { this.kommentar = kommentar; }
}
