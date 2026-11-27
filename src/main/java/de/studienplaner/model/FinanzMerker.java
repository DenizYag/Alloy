package de.studienplaner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * Runde 8: Was sich der Nutzer zu Finanzen merkt, je Profil: ein umbenannter oder entfernter Eintrag der „Größten Ausgaben“ und die gelernte
 * steuerliche Zuordnung eines Empfängers. Art, Schlüssel (Name bzw. Empfänger) und Wert (neuer Name, Steuerposten; leer = nur entfernt). Die
 * Profil-Nummer ist keine Verknüpfung; die Zeilen gehen mit dem Profil (ProfilDaten).
 */
@Entity
@Table(name = "finanz_merker", indexes = @Index(name = "ix_finanz_merker_profil", columnList = "studiengang_id")) // P5: jede Seite liest nach Profil
public class FinanzMerker {

    /** Ein Eintrag der größten Ausgaben, umbenannt (Wert = neuer Name). */
    public static final String NAME = "AUSGABE_NAME";
    /** Ein Eintrag der größten Ausgaben, entfernt (kein Wert). */
    public static final String AUS = "AUSGABE_AUS";
    /** Steuerposten eines Empfängers (Wert = Name des Postens), gelernt aus der Zuordnung auf der Seite Steuern. */
    public static final String STEUER = "STEUER";
    /** Runde 9: der IBAN-Teil eines eigenen Kontos (Schlüssel = Kontoname, Wert = 8 Zeichen, z. B. DE123456); nie die ganze IBAN. */
    public static final String KONTO_IBAN = "KONTO_IBAN";
    /** Runde 13b: das Job-Profil eines Lohn-Absenders (Schlüssel = Empfänger wie bei den Kategorien, Wert = Nummer des Job-Profils). */
    public static final String LOHN_JOB = "LOHN_JOB";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "studiengang_id", nullable = false)
    private Long studiengangId;

    @Column(name = "art", nullable = false, length = 30)
    private String art;

    @Column(name = "schluessel", nullable = false, length = 120)
    private String schluessel;

    @Column(name = "wert", length = 120)
    private String wert;

    /** Für JPA. */
    protected FinanzMerker() {
    }

    public FinanzMerker(Long studiengangId, String art, String schluessel, String wert) {
        this.studiengangId = studiengangId;
        this.art = art;
        this.schluessel = kurz(schluessel);
        this.wert = wert == null ? null : kurz(wert);
    }

    private static String kurz(String t) {
        return t.length() > 120 ? t.substring(0, 120) : t;
    }

    public Long getId() { return id; }
    public Long getStudiengangId() { return studiengangId; }
    public String getArt() { return art; }
    public String getSchluessel() { return schluessel; }
    public String getWert() { return wert; }
    public void setWert(String wert) { this.wert = wert == null ? null : kurz(wert); }
}
