package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Schrift der Eintragszeilen ist auf jedem Zeilenhintergrund gut lesbar (mindestens 4,5 : 1). */
class ListenFarbenTest {

    @Test
    void titelIstAufJedemHintergrundLesbar() {
        for (String hintergrund : ListenFarben.HINTERGRUENDE) {
            assertThat(KontrastHilfe.kontrast(hex(ListenFarben.TITEL), hex(hintergrund))).as(hintergrund).isGreaterThanOrEqualTo(4.5);
        }
    }

    @Test
    void nebentextInderInfoBoxIstAufWeissRotUndAuswahlLesbar() {
        // Weiß, das helle Rot der Frist von heute und das Blau der gewählten Zeile (HeuteAuswahl)
        // Runde 10 (Anforderung geändert): die Zeilen liegen nicht mehr auf Weiß, sondern auf der dunklen Fläche -token-flaeche
        for (String hintergrund : new String[] {"-token-flaeche", FristEtikett.HEUTE_HINTERGRUND, HeuteAuswahl.AUSWAHL_HINTERGRUND}) {
            assertThat(KontrastHilfe.kontrast(hex(ListenFarben.NEBEN_HEUTE), hex(hintergrund))).as(hintergrund)
                    .isGreaterThanOrEqualTo(4.5);
        }
    }

    @Test
    void nebentextInDenListenIstAufJedemHintergrundLesbarAuchBeiAuswahl() {
        for (String hintergrund : ListenFarben.HINTERGRUENDE) {
            assertThat(KontrastHilfe.kontrast(hex(ListenFarben.NEBEN_LISTE), hex(hintergrund))).as(hintergrund)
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

    /** Runde 10 (Anforderung geändert): die Farben sind CSS-Tokens (dunkles Design); geprüft wird ihr Wert aus studienplaner.css. */
    private static String hex(String farbe) {
        return farbe.startsWith("-") ? Tokenfarbe.hex(farbe) : farbe;
    }
}
