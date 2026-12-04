package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Eine Einnahme oder Ausgabe (Finanzen): Datum, Betrag (positiv, zwei Nachkommastellen), Kategorie, Notiz, optional monatlich wiederkehrend.
 * Die Profil-Nummer ist keine Verknüpfung (wie bei {@link Einstellung}); der StudiengangService löscht die Zeilen mit dem Profil.
 */
@Entity
@Table(name = "finanz_eintrag", indexes = @Index(name = "ix_finanz_eintrag_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class FinanzEintrag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "datum", nullable = false)
    private LocalDate datum;

    @Column(name = "betrag", precision = 12, scale = 2)
    private BigDecimal betrag;

    @Column(name = "einnahme", nullable = false)
    private boolean einnahme;

    @Column(name = "kategorie", nullable = false, length = 60)
    private String rubrik;

    @Column(name = "notiz", length = 200)
    private String notiz;

    @Column(name = "monatlich", nullable = false)
    private boolean monatlich;

    /** P7: „Läuft bis“ einer monatlichen Buchung: letzter Monat, in dem sie noch zählt (inklusive, der Tag zählt nicht); null = ohne Ende. */
    @Column(name = "monatlich_bis")
    private LocalDate monatlichBis;

    /** Das Konto (z. B. „Mein Konto“, „Gemeinsames Konto“); null = keins angegeben. */
    @Column(name = "konto", length = 60)
    private String konto;

    /** Nur bei Import aus einem Kontoauszug: Schlüssel gegen doppelten Import (Datum, Betrag, Text-Prüfsumme). */
    @Column(name = "import_schluessel", length = 120)
    private String importSchluessel;

    /** Runde 7: gehört zu den Fixkosten (Haken „Fix“); null = nein (ältere Zeilen). */
    @Column(name = "fix")
    private Boolean fix;
    /** Runde 7: Name des Fixkosten-Bündels (z. B. „Katzenfutter“); null = keins. */
    @Column(name = "buendel", length = 60)
    private String buendel;
    /** Runde 7: Rhythmus des Bündels (Name von FinanzMuster.Rhythmus, steht bei jeder Buchung des Bündels gleich); null = keins. */
    @Column(name = "buendel_rhythmus", length = 30)
    private String buendelRhythmus;
    /** Runde 9: Kategorie von Hand gesetzt (die App ändert sie nie automatisch, z. B. nicht zur Umbuchung); null = nein. */
    @Column(name = "kategorie_von_hand")
    private Boolean kategorieVonHand;
    /** Runde 13b: das Job-Profil einer Lohn-Einnahme (Kategorie „Job“); null = keins. Keine Verknüpfung (wie die Profil-Nummer). */
    @Column(name = "job_id")
    private Long jobId;
    /** Runde 13b: Lohn-Abgleich erledigt (übernommen oder „Gehört nicht dazu“); null = noch offen. */
    @Column(name = "lohn_abgeglichen")
    private Boolean lohnAbgeglichen;
    /** Runde 15 (12): Vertrag einer monatlichen Buchung (Beginn, Monate Mindestlaufzeit, Kündigungsfrist, Verlängerung); Laufzeit null = kein Vertrag. */
    @Column(name = "vertrag_beginn")
    private LocalDate vertragBeginn;
    @Column(name = "vertrag_laufzeit")
    private Integer vertragLaufzeit;
    @Column(name = "vertrag_frist")
    private Integer vertragFrist;
    @Column(name = "vertrag_verlaengerung")
    private Integer vertragVerlaengerung;
    /** Runde 17: Vertrag aus dem Vertragsfenster; Kündigung null = alte Form oben (Monate) oder kein Vertrag. Mindestlaufzeit null = jederzeit. */
    @Column(name = "vertrag_mindest_bis")
    private LocalDate vertragMindestBis;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "vertrag_kuendigung", length = 50)
    private VertragKuendigung vertragKuendigung;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "vertrag_danach", length = 50)
    private VertragDanach vertragDanach;
    /** Runde 17: Rhythmus der Zahlung (Name von FinanzMuster.Rhythmus) und Betrag je Zahlung; null = monatlich. Die Buchung trägt den Monatsanteil. */
    @Column(name = "vertrag_rhythmus", length = 30)
    private String vertragRhythmus;
    @Column(name = "vertrag_zahlung", precision = 12, scale = 2)
    private BigDecimal vertragZahlung;

    /** Für JPA. */
    protected FinanzEintrag() {
    }

    public FinanzEintrag(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public LocalDate getDatum() { return datum; }
    public void setDatum(LocalDate datum) { this.datum = datum; }
    public BigDecimal getBetrag() { return betrag; }
    public void setBetrag(BigDecimal betrag) { this.betrag = betrag; }
    public boolean isEinnahme() { return einnahme; }
    public void setEinnahme(boolean einnahme) { this.einnahme = einnahme; }
    public String getRubrik() { return rubrik; }
    public void setRubrik(String rubrik) { this.rubrik = rubrik; }
    public String getNotiz() { return notiz; }
    public void setNotiz(String notiz) { this.notiz = notiz; }
    public boolean isMonatlich() { return monatlich; }
    public void setMonatlich(boolean monatlich) { this.monatlich = monatlich; }
    public LocalDate getMonatlichBis() { return monatlichBis; }
    public void setMonatlichBis(LocalDate monatlichBis) { this.monatlichBis = monatlichBis; }

    public String getKonto() { return konto; }
    public void setKonto(String konto) { this.konto = konto; }
    public String getImportSchluessel() { return importSchluessel; }
    public void setImportSchluessel(String importSchluessel) { this.importSchluessel = importSchluessel; }
    public boolean isFix() { return Boolean.TRUE.equals(fix); }
    public void setFix(boolean fix) { this.fix = fix; }
    public String getBuendel() { return buendel; }
    public void setBuendel(String buendel) { this.buendel = buendel; }
    public String getBuendelRhythmus() { return buendelRhythmus; }
    public void setBuendelRhythmus(String buendelRhythmus) { this.buendelRhythmus = buendelRhythmus; }
    public boolean isKategorieVonHand() { return Boolean.TRUE.equals(kategorieVonHand); }
    public void setKategorieVonHand(boolean vonHand) { this.kategorieVonHand = vonHand ? Boolean.TRUE : null; }
    public Long getJobId() { return jobId; }
    public void setJobId(Long jobId) { this.jobId = jobId; }
    public boolean isLohnAbgeglichen() { return Boolean.TRUE.equals(lohnAbgeglichen); }
    public void setLohnAbgeglichen(boolean erledigt) { this.lohnAbgeglichen = erledigt ? Boolean.TRUE : null; }
    public LocalDate getVertragBeginn() { return vertragBeginn; }
    public Integer getVertragLaufzeit() { return vertragLaufzeit; }
    public Integer getVertragFrist() { return vertragFrist; }
    public Integer getVertragVerlaengerung() { return vertragVerlaengerung; }

    public LocalDate getVertragMindestBis() { return vertragMindestBis; }
    public VertragKuendigung getVertragKuendigung() { return vertragKuendigung; }
    public VertragDanach getVertragDanach() { return vertragDanach; }
    public String getVertragRhythmus() { return vertragRhythmus; }
    public BigDecimal getVertragZahlung() { return vertragZahlung; }

    /** Runde 17: Vertrag in alter (Laufzeit in Monaten) oder neuer Form. */
    public boolean isVertrag() {
        return vertragKuendigung != null || vertragLaufzeit != null;
    }

    /** Runde 15 (alte Form): Laufzeit null entfernt den Vertrag (alle Werte leer); sonst gilt die alte Form, die neue wird leer. */
    public void setVertrag(LocalDate beginn, Integer laufzeit, Integer frist, Integer verlaengerung) {
        setVertragNeu(null, null, null, null, null, null);
        this.vertragBeginn = laufzeit == null ? null : beginn;
        this.vertragLaufzeit = laufzeit;
        this.vertragFrist = laufzeit == null ? null : frist;
        this.vertragVerlaengerung = laufzeit == null ? null : verlaengerung;
    }

    /** Runde 17 (neue Form, Vertragsfenster): Kündigung null entfernt den Vertrag; die alte Form wird immer leer (eine Wahrheit). */
    public void setVertragNeu(LocalDate beginn, LocalDate mindestBis, VertragKuendigung kuendigung, VertragDanach danach, String rhythmus,
                              BigDecimal zahlung) {
        boolean an = kuendigung != null;
        this.vertragLaufzeit = null;
        this.vertragFrist = null;
        this.vertragVerlaengerung = null;
        this.vertragBeginn = an ? beginn : null;
        this.vertragMindestBis = an ? mindestBis : null;
        this.vertragKuendigung = kuendigung;
        this.vertragDanach = an ? danach : null;
        this.vertragRhythmus = an ? rhythmus : null;
        this.vertragZahlung = an ? zahlung : null;
    }
}
