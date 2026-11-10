package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.service.AufgabenBegriffe;
import de.studienplaner.service.SerienBegriffe;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Jede Eintragsart ist vollständig: Symbol, Farbe, lesbare Schrift, Hilfetext und Begriffe. Eine künftige Art, der etwas
 * fehlt, bricht diesen Test (reine Prüfung ohne Fenster).
 */
class KalenderArtVollstaendigTest {

    private static String hex(String farbe) {
        return "white".equalsIgnoreCase(farbe) ? "#FFFFFF" : farbe;
    }

    @Test
    void jedeArtHatSymbolFarbeUndNamen() {
        for (KalenderArt art : KalenderArt.values()) {
            assertThat(KalenderSymbole.pfad(art)).as(art.name()).isNotBlank();
            assertThat(KalenderMonatsansicht.farbe(art)).as(art.name()).matches("#[0-9A-Fa-f]{6}");
            assertThat(KalenderMonatsansicht.streifenFarbe(art)).as(art.name()).matches("#[0-9A-Fa-f]{6}");
            assertThat(art.getAnzeigename()).as(art.name()).isNotBlank();
            assertThat(SerienBegriffe.nurDieser(art)).as(art.name()).startsWith("Nur diese");
        }
    }

    @Test
    void dieSchriftIstAufJederKachelfarbeLesbar() {
        for (KalenderArt art : KalenderArt.values()) {
            double kontrast = KontrastHilfe.kontrast(hex(KalenderMonatsansicht.textFarbe(art)),
                    KalenderMonatsansicht.farbe(art));
            assertThat(kontrast).as("Schrift auf " + art).isGreaterThanOrEqualTo(4.5);
        }
    }

    @Test
    void alleKachelfarbenSindVerschiedenUndKeineIstDieMarkierungsfarbe() {
        Set<String> farben = new HashSet<>();
        for (KalenderArt art : KalenderArt.values()) {
            String farbe = KalenderMonatsansicht.farbe(art).toUpperCase();
            if (art == KalenderArt.LERNEINHEIT) {
                // gleiche Farbe wie das Übungsblatt (Entscheidung e), aber ein eigenes Symbol (geschlossenes Buch)
                assertThat(farbe).isEqualToIgnoringCase(KalenderMonatsansicht.farbe(KalenderArt.UEBUNGSBLATT));
                assertThat(KalenderSymbole.pfad(art)).isNotEqualTo(KalenderSymbole.pfad(KalenderArt.UEBUNGSBLATT))
                        .isNotEqualTo(KalenderSymbole.pfad(KalenderArt.VORLESUNG));
                assertThat(farbe).isNotEqualToIgnoringCase(BearbeitetMarkierung.RAND_FARBE);
                continue;
            }
            assertThat(farben.add(farbe)).as(art.name()).isTrue();
            assertThat(farbe).isNotEqualToIgnoringCase(BearbeitetMarkierung.RAND_FARBE);
        }
    }

    @Test
    void dieKennzeichnungDesBearbeitetenEintragsFaelltAufJederFarbeAuf() {
        // Indigo-Rand außen (die Fläche grenzt über einen weißen Ring an den Rand): gegen jede Füllfarbe abgesetzt.
        for (KalenderArt art : KalenderArt.values()) {
            assertThat(KontrastHilfe.kontrast(BearbeitetMarkierung.RAND_FARBE, KalenderMonatsansicht.farbe(art)))
                    .as("Rand gegen " + art).isGreaterThan(1.8);
        }
        assertThat(KontrastHilfe.kontrast(BearbeitetMarkierung.RAND_FARBE, "#FFFFFF")).isGreaterThan(7.0);
    }

    @Test
    void dieNeueArtOnlineTestIstEineAufgabeWieDasUebungsblatt() {
        KalenderArt test = KalenderArt.ONLINE_TEST;
        KalenderArt blatt = KalenderArt.UEBUNGSBLATT;
        assertThat(test.getTyp()).isEqualTo(blatt.getTyp()).isEqualTo(KalenderTyp.WOECHENTLICHE_AUFGABE);
        assertThat(test.isModulErlaubt()).isEqualTo(blatt.isModulErlaubt()).isTrue();
        assertThat(test.isOrtErlaubt()).isEqualTo(blatt.isOrtErlaubt()).isFalse();
        assertThat(test.hatWoechentlichHaken()).isTrue();
        assertThat(test.isWaehlbar()).isTrue();
        assertThat(KalenderMonatsansicht.farbe(test)).as("eigene Farbe, nicht die des Übungsblatts").isNotEqualToIgnoringCase(KalenderMonatsansicht.farbe(blatt));
        assertThat(SerienBegriffe.nurDieser(test)).isEqualTo("Nur diese Aufgabe");
    }

    @Test
    void jedeWaehlbareArtHatHilfetextUndAufgabenartenHabenFristWoerter() {
        for (KalenderArt art : KalenderArt.values()) {
            if (art.isWaehlbar()) {
                assertThat(AufgabenBegriffe.hilfe(art)).as(art.name()).isNotBlank();
            }
            if (art.hatWoechentlichHaken()) {
                assertThat(AufgabenBegriffe.fristName(art)).as(art.name()).endsWith(" bis");
                assertThat(AufgabenBegriffe.mitFristName(art)).as(art.name()).startsWith("Mit ");
                assertThat(AufgabenBegriffe.verfuegbarName(art)).as(art.name()).isEqualTo("Verfügbar ab");
            }
        }
    }
}
