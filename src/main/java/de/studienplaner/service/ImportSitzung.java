package de.studienplaner.service;

import java.util.EnumSet;
import java.util.Set;

/**
 * Alles, was der Stine-Import während des Ablaufs im Speicher hält (rein, ohne JavaFX): Handbuch (Datei, Leseergebnis), Konto (Text,
 * Leseergebnis), das Ziel mit den bestätigten Profilangaben, die Auswahl des Nutzers in der Vorschau und der aktuelle Schritt.
 * Ein Schritt ist erreichbar, wenn alle davor liegenden Pflichtschritte fertig sind (Handbuch Pflicht, Konto freiwillig, Ziel gültig).
 * Ändert sich ein früherer Schritt, wird die Vorschau ungültig und neu berechnet; die Auswahl des Nutzers bleibt, soweit ihr
 * Schlüssel (Bereichsname, Modulkürzel) noch vorkommt. Nichts davon wird gespeichert, solange der Import nicht läuft.
 */
public final class ImportSitzung {

    public enum Schritt { HANDBUCH, KONTO, ZIEL, VORSCHAU }

    /** Wie weit das Lesen eines Schritts ist (OFFEN = nichts eingegeben). */
    public enum Stand { OFFEN, LAEDT, FERTIG, FEHLER }

    private Stand handbuchStand = Stand.OFFEN;
    private HandbuchErgebnis handbuch;
    private boolean handbuchDatei;
    private Stand kontoStand = Stand.OFFEN;
    private LeistungskontoErgebnis konto;
    private boolean kontoText;
    private ProfilEingabe profil;
    private ImportZiel.Art zielArt = ImportZiel.Art.NEUES_PROFIL;
    private Long zielProfilId;
    private ImportZiel.Modus modus = ImportZiel.Modus.ERGAENZEN;
    private boolean bestehendBestaetigt;
    private ImportVorschau vorschau;
    private ImportAuswahl auswahl = new ImportAuswahl();
    private Schritt aktuell = Schritt.HANDBUCH;
    private final Set<Schritt> besucht = EnumSet.of(Schritt.HANDBUCH);

    // ---------------------------------------------------------------- Eingaben der Schritte

    /** Das Handbuch hat einen neuen Stand: Eine Änderung macht die Vorschau ungültig. */
    public void handbuch(boolean dateiGewaehlt, Stand stand, HandbuchErgebnis ergebnis) {
        if (stand != handbuchStand || ergebnis != handbuch) {
            vorschau = null;
        }
        handbuchDatei = dateiGewaehlt;
        handbuchStand = stand;
        handbuch = stand == Stand.FERTIG ? ergebnis : null;
    }

    /** Das Konto hat einen neuen Stand (OFFEN = kein Text). */
    public void konto(boolean textVorhanden, Stand stand, LeistungskontoErgebnis ergebnis) {
        if (stand != kontoStand || ergebnis != konto) {
            vorschau = null;
        }
        kontoText = textVorhanden;
        kontoStand = stand;
        konto = stand == Stand.FERTIG ? ergebnis : null;
    }

    /** Die bestätigten Profilangaben des Ziels (null = noch nicht bestätigt). */
    public void profil(ProfilEingabe profil) {
        this.profil = profil;
    }

    /** Die Wahl im Schritt Ziel (sie bleibt, auch wenn man den Schritt verlässt). */
    public void zielWahl(ImportZiel.Art art, Long profilId, ImportZiel.Modus modus) {
        this.zielArt = art;
        this.zielProfilId = profilId;
        this.modus = modus;
    }

    /** "Weiter" im Schritt Ziel mit einem bestehenden Profil: Das Ziel ist bestätigt. */
    public void bestehendBestaetigen() {
        bestehendBestaetigt = true;
    }

    public ImportZiel.Art zielArt() { return zielArt; }
    public Long zielProfilId() { return zielProfilId; }
    public ImportZiel.Modus modus() { return modus; }

    /** Das bestätigte Ziel; null, solange der Schritt Ziel nicht bestätigt ist (neues Profil: Angaben fehlen noch). */
    public ImportZiel ziel() {
        if (zielArt == ImportZiel.Art.NEUES_PROFIL) {
            return profil == null ? null : ImportZiel.neuesProfil(profil);
        }
        return bestehendBestaetigt && zielProfilId != null ? ImportZiel.bestehend(zielProfilId, modus) : null;
    }

    /** Die neu berechnete Vorschau: Die Auswahl des Nutzers wird auf sie übertragen. */
    public void vorschau(ImportVorschau neu) {
        if (letzteVorschau != null && letzteVorschau != neu) {
            auswahl = auswahl.uebertragen(letzteVorschau, neu);
        }
        vorschau = neu;
        letzteVorschau = neu;
    }

    // Die zuletzt berechnete Vorschau bleibt als Bezug für die Übertragung der Auswahl, auch wenn sie ungültig wurde.
    private ImportVorschau letzteVorschau;

    // ---------------------------------------------------------------- Lesen

    public Stand handbuchStand() { return handbuchStand; }
    public HandbuchErgebnis handbuch() { return handbuch; }
    public Stand kontoStand() { return kontoStand; }
    public LeistungskontoErgebnis konto() { return konto; }
    public ProfilEingabe profil() { return profil; }
    public ImportAuswahl auswahl() { return auswahl; }
    public Schritt aktuell() { return aktuell; }

    /** Die gültige Vorschau; null, wenn sie neu berechnet werden muss. */
    public ImportVorschau vorschau() { return vorschau; }

    // ---------------------------------------------------------------- Schritte

    /** Warum ein Schritt nicht erreichbar ist (einfache Worte); null, wenn er erreichbar ist. */
    public String sperrGrund(Schritt schritt) {
        if (schritt == Schritt.HANDBUCH) {
            return null;
        }
        String grund = handbuchGrund();
        if (grund != null) {
            return grund;
        }
        if (schritt == Schritt.KONTO) {
            return null;
        }
        grund = kontoGrund();
        if (grund != null) {
            return grund;
        }
        if (schritt == Schritt.ZIEL) {
            return null;
        }
        return ziel() == null ? ImportText.SPERRE_ZIEL : null;
    }

    private String handbuchGrund() {
        return switch (handbuchStand) {
            case FERTIG -> null;
            case LAEDT -> ImportText.HANDBUCH_LIEST_GRUND;
            case FEHLER -> ImportText.HANDBUCH_FEHLER_GRUND;
            case OFFEN -> ImportText.SPERRE_HANDBUCH;
        };
    }

    private String kontoGrund() {
        return switch (kontoStand) {
            case OFFEN, FERTIG -> null;
            case LAEDT -> ImportText.KONTO_LIEST_GRUND;
            case FEHLER -> ImportText.KONTO_FEHLER_GRUND;
        };
    }

    public boolean erreichbar(Schritt schritt) {
        return sperrGrund(schritt) == null;
    }

    /** Hat der Schritt sein Ergebnis (Haken in der Anzeige)? Das freiwillige Konto zählt erst mit gelesenem Text. */
    public boolean fertig(Schritt schritt) {
        return switch (schritt) {
            case HANDBUCH -> handbuchStand == Stand.FERTIG;
            case KONTO -> kontoStand == Stand.FERTIG;
            case ZIEL -> ziel() != null;
            case VORSCHAU -> false;
        };
    }

    /** Wechselt den Schritt, wenn er erreichbar ist; ändert nie Daten. */
    public boolean wechseln(Schritt schritt) {
        if (!erreichbar(schritt)) {
            return false;
        }
        aktuell = schritt;
        besucht.add(schritt);
        return true;
    }

    public boolean besucht(Schritt schritt) {
        return besucht.contains(schritt);
    }

    /** Gibt es etwas, das beim Verlassen verloren ginge? */
    public boolean hatEingaben() {
        return handbuchDatei || kontoText || profil != null || bestehendBestaetigt || auswahl.istGeaendert();
    }

    /** Beginnt leer (Abbrechen, Verlassen, erneuter Start). */
    public void zuruecksetzen() {
        handbuchStand = Stand.OFFEN;
        handbuch = null;
        handbuchDatei = false;
        kontoStand = Stand.OFFEN;
        konto = null;
        kontoText = false;
        profil = null;
        zielArt = ImportZiel.Art.NEUES_PROFIL;
        zielProfilId = null;
        modus = ImportZiel.Modus.ERGAENZEN;
        bestehendBestaetigt = false;
        vorschau = null;
        letzteVorschau = null;
        auswahl = new ImportAuswahl();
        aktuell = Schritt.HANDBUCH;
        besucht.clear();
        besucht.add(Schritt.HANDBUCH);
    }

    // ---------------------------------------------------------------- Entwurf (Zwischenspeichern)

    /** Der Stand zum Zwischenspeichern; null, solange noch kein Handbuch gelesen ist (dann gibt es nichts zu speichern). */
    public ImportEntwurfDaten entwurfDaten() {
        if (handbuch == null) {
            return null;
        }
        // Der 9-Argumente-Konstruktor lässt Name und alle persönlichen Felder (Hochschule, Studienbeginn ...) leer: sie kommen nie in den Entwurf.
        ProfilEingabe ohneName = profil == null ? null : new ProfilEingabe(profil.name(), profil.abschluss(), profil.aktuellesSemester(),
                profil.gesamtCp(), profil.regelstudienzeit(), profil.erreichteCp(), profil.erlaubteVersuche(), profil.ersteSemesterLage(), null);
        return new ImportEntwurfDaten(handbuch, konto, ohneName, zielArt.name(), zielProfilId, modus.name(), bestehendBestaetigt,
                auswahl.alsDaten());
    }

    /** Stellt den Stand aus einem Entwurf wieder her (Handbuch und Konto gelten als gelesen); die Vorschau wird neu berechnet. */
    public void wiederherstellen(ImportEntwurfDaten d) {
        if (d.handbuch() == null) {
            throw new EntwurfUnlesbar("kein Handbuch");
        }
        zuruecksetzen();
        try {
            handbuch(true, Stand.FERTIG, d.handbuch());
            konto(d.konto() != null, d.konto() != null ? Stand.FERTIG : Stand.OFFEN, d.konto());
            profil(d.profil());
            zielWahl(ImportZiel.Art.valueOf(d.zielArt()), d.zielProfilId(), ImportZiel.Modus.valueOf(d.modus()));
            if (d.bestehendBestaetigt()) {
                bestehendBestaetigen();
            }
            auswahl = ImportAuswahl.aus(d.auswahl());
        } catch (IllegalArgumentException fehler) {
            throw new EntwurfUnlesbar(fehler);
        }
    }
}
