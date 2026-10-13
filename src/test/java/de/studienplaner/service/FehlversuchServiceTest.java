package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit-Tests ohne Spring und ohne Datenbank.
 * Ergebnisse brauchen einen GEPLANTEN Versuch; den legt die Hilfsmethode einplanen() an.
 */
class FehlversuchServiceTest {

    private final FehlversuchService service = new FehlversuchService();

    private Studiengang studiengang;
    private Modul modul;
    // Jeder neue Versuch kommt ein Semester später als der vorige.
    private int naechstesSemester;

    // @BeforeEach läuft vor jedem Test neu: Jeder Test startet mit frischen Objekten.
    @BeforeEach
    void vorbereiten() {
        studiengang = new Studiengang("Informatik", 180, 6);
        studiengang.setErlaubteVersuche(4);
        modul = service.erstelleModul(studiengang, "Mathe 1", 8, 1, null);
        naechstesSemester = 1;
    }

    /** Hilfsmethode: plant einen neuen Versuch im nächsten Semester ein (Ergebnis GEPLANT). */
    private Versuch einplanen() {
        Versuch versuch = new Versuch(naechstesSemester++);
        modul.addVersuch(versuch);
        return versuch;
    }

    /** Hilfsmethode: plant nacheinander Versuche ein und trägt jeweils "nicht bestanden" ein. */
    private void fehlversuche(int anzahl) {
        for (int i = 0; i < anzahl; i++) {
            einplanen();
            service.registriereFehlversuch(modul);
        }
    }

    @Test
    void nachZweiFehlversuchenIstEsVersuchDreiOhneWarnung() {
        fehlversuche(2);

        Versuchsinfo info = service.versuchsInfo(modul);

        assertThat(info.versuchNummer()).isEqualTo(3);
        assertThat(info.maxVersuche()).isEqualTo(4);
        assertThat(info.warnung()).isEqualTo(Warnstufe.KEINE);
        assertThat(modul.getStatus()).isEqualTo(ModulStatus.NICHT_BESTANDEN);
    }

    @Test
    void nachDreiFehlversuchenKommtDerLetzteVersuch() {
        fehlversuche(3);

        Versuchsinfo info = service.versuchsInfo(modul);

        assertThat(info.versuchNummer()).isEqualTo(4);
        assertThat(info.warnung()).isEqualTo(Warnstufe.LETZTER_VERSUCH);
    }

    @Test
    void nachVierFehlversuchenSindAlleVersucheAufgebraucht() {
        fehlversuche(4);

        assertThat(service.versuchsInfo(modul).warnung()).isEqualTo(Warnstufe.AUFGEBRAUCHT);
    }

    @Test
    void noteFuenfWirdBeimBestehenAbgelehnt() {
        Versuch geplant = einplanen();

        // assertThatThrownBy prüft, dass der Code eine Ausnahme wirft.
        assertThatThrownBy(() -> service.markiereBestanden(modul, 5.0))
                .isInstanceOf(IllegalArgumentException.class);

        // Das Modul und der Versuch dürfen dabei nicht verändert worden sein.
        assertThat(modul.getStatus()).isEqualTo(ModulStatus.OFFEN);
        assertThat(modul.getNote()).isNull();
        assertThat(geplant.getErgebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
    }

    @Test
    void neuesModulUebernimmtMaxVersucheVomStudiengang() {
        assertThat(modul.getMaxVersuche()).isEqualTo(4);
        assertThat(studiengang.getModule()).containsExactly(modul);
    }

    // ---------- Ergebnis nur an einem geplanten Versuch (B2) ----------

    @Test
    void ergebnisOhneGeplantenVersuchWirdAbgelehnt() {
        assertThatThrownBy(() -> service.registriereFehlversuch(modul))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Bitte das Modul zuerst in einem Semester einplanen.");
        assertThatThrownBy(() -> service.markiereBestanden(modul, 2.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Bitte das Modul zuerst in einem Semester einplanen.");
        assertThat(modul.getVersuche()).isEmpty();
    }

    @Test
    void ergebnisWirdAmGeplantenVersuchEingetragen() {
        Versuch geplant = einplanen();

        service.markiereBestanden(modul, 1.7);

        assertThat(geplant.getErgebnis()).isEqualTo(Versuchsergebnis.BESTANDEN);
        assertThat(geplant.getNote()).isEqualTo(1.7);
        // Danach gibt es keinen geplanten Versuch mehr.
        assertThat(modul.getGeplanterVersuch()).isNull();
    }

    // ---------- Sperren (2.4b) ----------

    @Test
    void vierterFehlversuchKlapptFuenfterWirdAbgelehnt() {
        fehlversuche(4);
        assertThat(modul.getFehlversuche()).isEqualTo(4);

        // Auch mit einem geplanten 5. Versuch greift die Sperre.
        einplanen();
        assertThatThrownBy(() -> service.registriereFehlversuch(modul))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("aufgebraucht");
        // Der Zähler bleibt bei 4 stehen.
        assertThat(modul.getFehlversuche()).isEqualTo(4);
    }

    @Test
    void fehlversuchBeiBestandenemModulWirdAbgelehnt() {
        einplanen();
        service.markiereBestanden(modul, 2.3);

        assertThatThrownBy(() -> service.registriereFehlversuch(modul))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bereits bestanden");
        assertThat(modul.getStatus()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(modul.getFehlversuche()).isZero();
    }

    @Test
    void bestehenNachAufgebrauchtenVersuchenWirdAbgelehnt() {
        fehlversuche(4);
        einplanen();

        assertThatThrownBy(() -> service.markiereBestanden(modul, 3.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("endgültig nicht bestanden");
        assertThat(modul.getStatus()).isEqualTo(ModulStatus.NICHT_BESTANDEN);
        assertThat(modul.getNote()).isNull();
    }

    @Test
    void bestehenImViertenVersuchKlappt() {
        fehlversuche(3); // der 4. Versuch ist der letzte
        einplanen();

        service.markiereBestanden(modul, 4.0);

        assertThat(modul.getStatus()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(modul.getNote()).isEqualTo(4.0);
        assertThat(modul.getFehlversuche()).isEqualTo(3);
    }

    @Test
    void versuchNummerGehtNichtUeberMaxVersuche() {
        fehlversuche(4);

        Versuchsinfo info = service.versuchsInfo(modul);

        // Keine "Versuch Nr. 5": Die Nummer bleibt bei 4, die Warnstufe zeigt das Ende an.
        assertThat(info.versuchNummer()).isEqualTo(4);
        assertThat(info.warnung()).isEqualTo(Warnstufe.AUFGEBRAUCHT);
    }
}
