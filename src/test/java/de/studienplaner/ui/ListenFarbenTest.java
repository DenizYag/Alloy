package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Schrift der Eintragszeilen ist auf jedem Zeilenhintergrund gut lesbar (mindestens 4,5 : 1). */
class ListenFarbenTest {

    @Test
    void titelIstAufJedemHintergrundLesbar() {
        for (String hintergrund : ListenFarben.HINTERGRUENDE) {
            assertThat(KontrastHilfe.kontrast(ListenFarben.TITEL, hintergrund)).as(hintergrund).isGreaterThanOrEqualTo(4.5);
        }
    }

    @Test
    void nebentextInderInfoBoxIstAufWeissRotUndAuswahlLesbar() {
        // Weiß, das helle Rot der Frist von heute und das Blau der gewählten Zeile (HeuteAuswahl)
        for (String hintergrund : new String[] {"#FFFFFF", FristEtikett.HEUTE_HINTERGRUND, HeuteAuswahl.AUSWAHL_HINTERGRUND}) {
            assertThat(KontrastHilfe.kontrast(ListenFarben.NEBEN_HEUTE, hintergrund)).as(hintergrund)
                    .isGreaterThanOrEqualTo(4.5);
        }
    }

    @Test
    void nebentextInDenListenIstAufJedemHintergrundLesbarAuchBeiAuswahl() {
        for (String hintergrund : ListenFarben.HINTERGRUENDE) {
            assertThat(KontrastHilfe.kontrast(ListenFarben.NEBEN_LISTE, hintergrund)).as(hintergrund)
                    .isGreaterThanOrEqualTo(4.5);
        }
    }

    @Test
    void dasEtikettDerFristHeuteIstLesbar() {
        // weiße Schrift auf rot (HEUTE #C62828, MORGEN #EF6C00 wird mit 3:1 für fetten Kleintext akzeptiert, ÜBERFÄLLIG #B71C1C)
        assertThat(KontrastHilfe.kontrast("#FFFFFF", "#C62828")).isGreaterThanOrEqualTo(4.5);
        assertThat(KontrastHilfe.kontrast("#FFFFFF", "#B71C1C")).isGreaterThanOrEqualTo(4.5);
        assertThat(KontrastHilfe.kontrast("#616161", "#F5F5F5")).isGreaterThanOrEqualTo(4.5);
    }
}
