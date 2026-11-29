package de.studienplaner.service;

import de.studienplaner.service.TippText.Tipp;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class TippAuswahlTest {

    private static final Tipp A = Tipp.aus("Allgemein A.", null);
    private static final Tipp B = Tipp.aus("Allgemein B.", null);
    private static final Tipp C = Tipp.aus("Allgemein C.", null);
    private static final Tipp MODUL_1 = Tipp.aus("Modul eins.", Navigationsziel.MODULE);
    private static final Tipp MODUL_2 = Tipp.aus("Modul zwei.", Navigationsziel.MODULE);
    private static final Tipp PLANER = Tipp.aus("Planer.", Navigationsziel.PLANER);

    private long jetzt;

    private TippAuswahl auswahl(Tipp... tipps) {
        return new TippAuswahl(List.of(tipps), new Random(42), () -> jetzt);
    }

    @Test
    void imDurchgangKommtJederTippGenauEinmalUndDannWirdNeuGemischt() {
        TippAuswahl a = auswahl(A, B, C, MODUL_1, PLANER);
        for (int runde = 0; runde < 20; runde++) {
            Set<Tipp> gesehen = new HashSet<>();
            for (int i = 0; i < 5; i++) {
                assertThat(gesehen.add(a.weiter(null))).as("Runde %d, Tipp %d", runde, i).isTrue();
            }
        }
    }

    /** Runde 15: Strg + K und Strg + N kommen dreimal je Durchgang, die anderen einmal; nie derselbe Tipp direkt hintereinander. */
    @Test
    void tippsZuStrgKUndStrgNKommenDreimalSoOftOhneDirekteWiederholung() {
        Tipp k = TippText.nachId("ALLE_STRG_K").orElseThrow();
        Tipp n = TippText.nachId("ALLE_STRG_N").orElseThrow();
        assertThat(TippText.gewicht(k)).isEqualTo(3);
        assertThat(TippText.gewicht(n)).isEqualTo(3);
        assertThat(TippText.gewicht(A)).isEqualTo(1);
        TippAuswahl a = auswahl(A, B, k, n);
        java.util.Map<Tipp, Integer> anzahl = new java.util.HashMap<>();
        Tipp davor = null;
        for (int i = 0; i < 8 * 50; i++) { // 50 Durchgänge zu je 1 + 1 + 3 + 3
            Tipp jetztTipp = a.weiter(null);
            assertThat(jetztTipp).as("Tipp %d", i).isNotSameAs(davor);
            anzahl.merge(jetztTipp, 1, Integer::sum);
            davor = jetztTipp;
        }
        assertThat(anzahl.get(k)).isGreaterThan(2 * anzahl.get(A));
        assertThat(anzahl.get(n)).isGreaterThan(2 * anzahl.get(B));
    }

    @Test
    void derErsteTippDesNeuenDurchgangsIstNieDerLetzteDesAlten() {
        TippAuswahl a = auswahl(A, B, MODUL_1);
        Tipp davor = a.weiter(null);
        for (int i = 0; i < 500; i++) {
            Tipp jetztTipp = a.weiter(null);
            assertThat(jetztTipp).isNotSameAs(davor);
            davor = jetztTipp;
        }
    }

    @Test
    void aufEinerSeiteMitEigenenTippsKommenNurDiese() {
        // Wunsch des Nutzers (17.11.2026): keine Tipps zu anderen Seiten, solange die Seite eigene hat (vorher: danach die übrigen)
        TippAuswahl a = auswahl(A, B, C, MODUL_1, MODUL_2, PLANER);
        List<Tipp> folge = new ArrayList<>();
        folge.add(a.seitenwechsel(Navigationsziel.MODULE, null));
        for (int i = 0; i < 5; i++) {
            folge.add(a.weiter(null));
        }
        assertThat(folge.subList(0, 2)).containsExactlyInAnyOrder(MODUL_1, MODUL_2);
        assertThat(folge).containsOnly(MODUL_1, MODUL_2);
        assertThat(folge.get(2)).as("nie derselbe zweimal hintereinander").isNotEqualTo(folge.get(1));
    }

    @Test
    void gibtEsKeinenTippZurSeiteKommenAlleAnderenDran() {
        TippAuswahl a = auswahl(A, B, MODUL_1);
        Set<Tipp> gesehen = new HashSet<>();
        gesehen.add(a.seitenwechsel(Navigationsziel.KALENDER, null));
        gesehen.add(a.weiter(null));
        gesehen.add(a.weiter(null));
        assertThat(gesehen).containsExactlyInAnyOrder(A, B, MODUL_1);
    }

    @Test
    void einTippDerNichtInDieBreitePasstWirdUebersprungenPasstKeinerGibtEsKeinen() {
        TippAuswahl a = auswahl(Tipp.aus("Kurz.", null), Tipp.aus("Ein sehr langer Tipp, der nicht passt.", null),
                Tipp.aus("Auch kurz.", null));
        for (int i = 0; i < 30; i++) {
            assertThat(a.weiter(t -> t.text().length() <= 12).text()).hasSizeLessThanOrEqualTo(12);
        }
        assertThat(a.weiter(t -> false)).isNull();
        assertThat(a.aktuell()).isNull();
        // wird es wieder breiter, kommt ein Tipp zurück
        assertThat(a.aktualisieren(t -> true)).isNotNull();
    }

    @Test
    void dieDiashowWechseltNachSechsSekunden() {
        TippAuswahl a = auswahl(A, B, C);
        Tipp erster = a.aktualisieren(null);
        jetzt = TippAuswahl.ANZEIGE_MS - 1;
        assertThat(a.aktualisieren(null)).isSameAs(erster);
        assertThat(a.restMs()).isEqualTo(1);
        jetzt = TippAuswahl.ANZEIGE_MS;
        Tipp zweiter = a.aktualisieren(null);
        assertThat(zweiter).isNotSameAs(erster);
        jetzt = TippAuswahl.ANZEIGE_MS + 5_999;
        assertThat(a.aktualisieren(null)).isSameAs(zweiter);
        assertThat(TippAuswahl.ANZEIGE_MS).isEqualTo(6_000);
    }

    @Test
    void solangePausiertWirdLaeuftDieZeitNichtDanachGiltDieVolleAnzeigedauer() {
        TippAuswahl a = auswahl(A, B, C);
        Tipp erster = a.aktualisieren(null);
        jetzt = 5_000;
        a.pausieren(true);
        jetzt = 100_000;
        assertThat(a.aktualisieren(null)).isSameAs(erster);
        a.pausieren(false);
        jetzt = 100_000 + TippAuswahl.ANZEIGE_MS - 1;
        assertThat(a.aktualisieren(null)).isSameAs(erster);
        jetzt = 100_000 + TippAuswahl.ANZEIGE_MS;
        assertThat(a.aktualisieren(null)).isNotSameAs(erster);
    }

    @Test
    void ausgeschaltetGibtEsKeineTippsUndEinschaltenBringtSieZurueck() {
        TippAuswahl a = auswahl(A, B);
        assertThat(a.weiter(null)).isNotNull();
        a.setAktiv(false);
        assertThat(a.weiter(null)).isNull();
        assertThat(a.aktualisieren(null)).isNull();
        assertThat(a.seitenwechsel(null, null)).isNull();
        a.setAktiv(true);
        assertThat(a.aktualisieren(null)).isNotNull();
    }

    @Test
    void einzigerTippDarfWiederkommenUndOhneTippsGibtEsNull() {
        TippAuswahl eins = auswahl(A);
        assertThat(eins.weiter(null)).isSameAs(A);
        assertThat(eins.weiter(null)).isSameAs(A);
        assertThat(new TippAuswahl(List.of(), new Random(1), () -> 0).weiter(null)).isNull();
    }
}
