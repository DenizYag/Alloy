package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Ein Eintrag der Finanz-Prognose: ein Kredit (Restschuld, Sollzins, Rate) oder ein Sparplan (Ziel optional, Startkapital, Rendite, Sparrate).
 * Die Art ist Text (KREDIT oder SPARPLAN), damit es keine Enum-Spalte mit CHECK-Regel gibt. Nur lokal, nie in Logs.
 * Die Profil-Nummer ist keine Verknüpfung (wie bei {@link Einstellung}); der StudiengangService löscht die Zeilen mit dem Profil.
 */
@Entity
@Table(name = "finanz_plan", indexes = @Index(name = "ix_finanz_plan_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class FinanzPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "art", nullable = false, length = 20)
    private String art;

    @Column(name = "name", nullable = false, length = 60)
    private String name;

    /** Kredit: Restschuld. Sparplan: Zielbetrag (null = kein Ziel). */
    @Column(name = "betrag", precision = 12, scale = 2)
    private BigDecimal betrag;

    /** Nur Sparplan: was schon da ist. */
    @Column(name = "startkapital", precision = 12, scale = 2)
    private BigDecimal startkapital;

    /** Sollzins bzw. Rendite in Prozent im Jahr. */
    @Column(name = "zins_prozent", precision = 5, scale = 2)
    private BigDecimal zinsProzent;

    /** Monatliche Rate bzw. Sparrate. */
    @Column(name = "monatlich", precision = 12, scale = 2)
    private BigDecimal monatlich;

    /** Nur Sparpläne: Anlageart als Text (FinanzPrognose.Anlageart), null = nicht angegeben. Kein Enum: keine CHECK-Regel in alten Datenbanken. */
    @Column(name = "anlageart", length = 30)
    private String anlageart;

    /** Sparplan: Kosten je Kauf in Euro (z. B. Ordergebühr); null = 0. */
    @Column(name = "kaufkosten", precision = 8, scale = 2)
    private BigDecimal kaufkosten;

    /** Sparplan: laufende Kosten in Prozent im Jahr (z. B. TER eines ETF, Depotgebühr); null = 0. */
    @Column(name = "laufende_kosten", precision = 5, scale = 2)
    private BigDecimal laufendeKosten;

    /** Runde 15 (13): Sparziel mit Datum (bis wann es erreicht sein soll) und Beginn (ab da zählen Umbuchungen „Sparen“); beides null = kein Datum. */
    @Column(name = "ziel_datum")
    private java.time.LocalDate zielDatum;
    @Column(name = "ziel_beginn")
    private java.time.LocalDate zielBeginn;

    public java.time.LocalDate getZielDatum() { return zielDatum; }
    public java.time.LocalDate getZielBeginn() { return zielBeginn; }

    /** Setzt das Zieldatum; der Beginn ist der Tag, an dem erstmals eines gesetzt wird; null entfernt beides. */
    public void setZielDatum(java.time.LocalDate datum, java.time.LocalDate heute) {
        this.zielDatum = datum;
        this.zielBeginn = datum == null ? null : zielBeginn != null ? zielBeginn : heute;
    }

    public BigDecimal getKaufkosten() { return kaufkosten; }
    public void setKaufkosten(BigDecimal kaufkosten) { this.kaufkosten = kaufkosten; }
    public BigDecimal getLaufendeKosten() { return laufendeKosten; }
    public void setLaufendeKosten(BigDecimal laufendeKosten) { this.laufendeKosten = laufendeKosten; }

    /** Für JPA. */
    protected FinanzPlan() {
    }

    public FinanzPlan(Long studiengangId, String art) {
        this.studiengangId = studiengangId;
        this.art = art;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public String getArt() { return art; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getBetrag() { return betrag; }
    public void setBetrag(BigDecimal betrag) { this.betrag = betrag; }
    public BigDecimal getStartkapital() { return startkapital; }
    public void setStartkapital(BigDecimal startkapital) { this.startkapital = startkapital; }
    public BigDecimal getZinsProzent() { return zinsProzent; }
    public void setZinsProzent(BigDecimal zinsProzent) { this.zinsProzent = zinsProzent; }
    public BigDecimal getMonatlich() { return monatlich; }
    public void setMonatlich(BigDecimal monatlich) { this.monatlich = monatlich; }

    public String getAnlageart() { return anlageart; }
    public void setAnlageart(String anlageart) { this.anlageart = anlageart; }
}
