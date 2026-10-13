package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit-Tests ohne Spring und ohne Datenbank.
 */
class FehlversuchServiceTest {

    private final FehlversuchService service = new FehlversuchService();

    private Studiengang studiengang;
    private Modul modul;

    // @BeforeEach läuft vor jedem Test neu: Jeder Test startet mit frischen Objekten.
    @BeforeEach
    void vorbereiten() {
        studiengang = new Studiengang("Informatik", 180, 6);
        studiengang.setErlaubteVersuche(4);
        modul = service.erstelleModul(studiengang, "Mathe 1", 8, 1, null);
    }

    /** Hilfsmethode: trägt mehrere Fehlversuche nacheinander ein. */
    private void fehlversuche(int anzahl) {
        for (int i = 0; i < anzahl; i++) {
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
        // assertThatThrownBy prüft, dass der Code eine Ausnahme wirft.
        assertThatThrownBy(() -> service.markiereBestanden(modul, 5.0))
                .isInstanceOf(IllegalArgumentException.class);

        // Das Modul darf dabei nicht verändert worden sein.
        assertThat(modul.getStatus()).isEqualTo(ModulStatus.OFFEN);
        assertThat(modul.getNote()).isNull();
    }

    @Test
    void neuesModulUebernimmtMaxVersucheVomStudiengang() {
        assertThat(modul.getMaxVersuche()).isEqualTo(4);
        assertThat(studiengang.getModule()).containsExactly(modul);
    }

    // ---------- Sperren (2.4b) ----------

    @Test
    void vierterFehlversuchKlapptFuenfterWirdAbgelehnt() {
        fehlversuche(4);
        assertThat(modul.getFehlversuche()).isEqualTo(4);

        assertThatThrownBy(() -> service.registriereFehlversuch(modul))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("aufgebraucht");
        // Der Zähler bleibt bei 4 stehen.
        assertThat(modul.getFehlversuche()).isEqualTo(4);
    }

    @Test
    void fehlversuchBeiBestandenemModulWirdAbgelehnt() {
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

        assertThatThrownBy(() -> service.markiereBestanden(modul, 3.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("endgültig nicht bestanden");
        assertThat(modul.getStatus()).isEqualTo(ModulStatus.NICHT_BESTANDEN);
        assertThat(modul.getNote()).isNull();
    }

    @Test
    void bestehenImViertenVersuchKlappt() {
        fehlversuche(3); // der 4. Versuch ist der letzte

        service.markiereBestanden(modul, 4.0);

        assertThat(modul.getStatus()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(modul.getNote()).isEqualTo(4.0);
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
