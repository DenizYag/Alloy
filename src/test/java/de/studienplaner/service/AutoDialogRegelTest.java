package de.studienplaner.service;

import de.studienplaner.service.AutoDialogRegel.Dialog;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 14: höchstens ein automatischer Dialog je Öffnen, der Monatsabschluss vor dem Wochenrückblick. */
class AutoDialogRegelTest {

    @Test
    void derMonatsabschlussGehtVorUndDerRueckblickWartet() {
        assertThat(AutoDialogRegel.waehlen(true, true, false)).contains(Dialog.MONATSABSCHLUSS);
        // nächstes Öffnen: Monatsabschluss erledigt, jetzt kommt der Rückblick
        assertThat(AutoDialogRegel.waehlen(false, true, false)).contains(Dialog.WOCHENRUECKBLICK);
        assertThat(AutoDialogRegel.waehlen(true, false, false)).contains(Dialog.MONATSABSCHLUSS);
        assertThat(AutoDialogRegel.waehlen(false, false, false)).isEmpty();
    }

    @Test
    void solangeEinerOffenIstKommtKeinZweiter() {
        assertThat(AutoDialogRegel.waehlen(true, true, true)).isEmpty();
        assertThat(AutoDialogRegel.waehlen(false, true, true)).isEmpty();
    }
}
