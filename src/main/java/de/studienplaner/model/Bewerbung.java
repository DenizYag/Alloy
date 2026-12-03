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

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Runde 15 (Karriere): eine Bewerbung. Frist und Gesprächstermin stehen nur hier; der Kalender liest sie bei jedem Aufruf (keine Kopie).
 * Die Profil-Nummer ist keine Verknüpfung (wie bei {@link Einstellung}); die Zeilen gehen mit dem Profil ({@code ProfilDaten}).
 */
@Entity
@Table(name = "bewerbung", indexes = @Index(name = "ix_bewerbung_profil", columnList = "studiengang_id"))
public class Bewerbung {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "firma", nullable = false, length = 100)
    private String firma;

    @Column(name = "stelle", length = 100)
    private String stelle;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", length = 50, nullable = false)
    private BewerbungStatus status;

    /** Seit wann der Status gilt (für „Tage seit letzter Antwort“). */
    @Column(name = "status_seit")
    private LocalDate statusSeit;

    @Column(name = "beworben_am")
    private LocalDate beworbenAm;

    @Column(name = "frist")
    private LocalDate frist;

    @Column(name = "gespraech_datum")
    private LocalDate gespraechDatum;

    @Column(name = "gespraech_zeit")
    private LocalTime gespraechZeit;

    /** Nur Text, die App öffnet ihn nie. */
    @Column(name = "link", length = 300)
    private String link;

    @Column(name = "notiz", length = 500)
    private String notiz;

    /** Für JPA. */
    protected Bewerbung() {
    }

    public Bewerbung(Long studiengangId) {
        this.studiengangId = studiengangId;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public String getFirma() { return firma; }
    public void setFirma(String firma) { this.firma = firma; }
    public String getStelle() { return stelle; }
    public void setStelle(String stelle) { this.stelle = stelle; }
    public BewerbungStatus getStatus() { return status; }
    public void setStatus(BewerbungStatus status) { this.status = status; }
    public LocalDate getStatusSeit() { return statusSeit; }
    public void setStatusSeit(LocalDate statusSeit) { this.statusSeit = statusSeit; }
    public LocalDate getBeworbenAm() { return beworbenAm; }
    public void setBeworbenAm(LocalDate beworbenAm) { this.beworbenAm = beworbenAm; }
    public LocalDate getFrist() { return frist; }
    public void setFrist(LocalDate frist) { this.frist = frist; }
    public LocalDate getGespraechDatum() { return gespraechDatum; }
    public void setGespraechDatum(LocalDate gespraechDatum) { this.gespraechDatum = gespraechDatum; }
    public LocalTime getGespraechZeit() { return gespraechZeit; }
    public void setGespraechZeit(LocalTime gespraechZeit) { this.gespraechZeit = gespraechZeit; }
    public String getLink() { return link; }
    public void setLink(String link) { this.link = link; }
    public String getNotiz() { return notiz; }
    public void setNotiz(String notiz) { this.notiz = notiz; }
}
