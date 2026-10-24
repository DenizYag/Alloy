package de.studienplaner.service;

import de.studienplaner.service.ModulAuswahl.Modul;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Auswahl der Module im Kalender-Formular: bestandene sind nicht wählbar (reine Logik). */
class ModulAuswahlTest {

    private static final Modul OFFEN = new Modul(1L, "ZME", false);
    private static final Modul NEU = new Modul(2L, "Analysis", false);
    private static final Modul BESTANDEN = new Modul(3L, "Mathe", true);

    @Test
    void nurNichtBestandeneModuleWerdenAngeboten() {
        ModulAuswahl.Ergebnis e = ModulAuswahl.fuer(List.of(OFFEN, BESTANDEN, NEU), null);

        assertThat(e.module()).containsExactly(OFFEN, NEU);
        assertThat(e.gesperrt()).isFalse();
        assertThat(e.hinweis()).isNull();
    }

    @Test
    void ohneOffeneModuleStehtDerHinweisImFeld() {
        assertThat(ModulAuswahl.fuer(List.of(BESTANDEN), null).hinweis()).isEqualTo("Keine offenen Module.");
        assertThat(ModulAuswahl.fuer(List.of(), null).hinweis()).isEqualTo("Keine offenen Module.");
        assertThat(ModulAuswahl.fuer(List.of(BESTANDEN), null).module()).isEmpty();
    }

    @Test
    void dasBestandeneModulEinesVorhandenenEintragsBleibtSichtbarAberGesperrt() {
        ModulAuswahl.Ergebnis e = ModulAuswahl.fuer(List.of(OFFEN, BESTANDEN), 3L);

        assertThat(e.module()).containsExactly(BESTANDEN);
        assertThat(e.gesperrt()).isTrue();
        assertThat(e.hinweis()).isNull();
        assertThat(ModulAuswahl.BESTANDEN_GRUND).isEqualTo("Dieses Modul ist bestanden.");
    }

    @Test
    void einOffenesModulDesEintragsIstNormalWaehlbar() {
        ModulAuswahl.Ergebnis e = ModulAuswahl.fuer(List.of(OFFEN, BESTANDEN, NEU), 1L);

        assertThat(e.module()).containsExactly(OFFEN, NEU);
        assertThat(e.gesperrt()).isFalse();
    }
}
