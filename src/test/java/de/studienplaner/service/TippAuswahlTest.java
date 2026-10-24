package de.studienplaner.service;

import de.studienplaner.service.TippText.Tipp;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class TippAuswahlTest {

    private static final Tipp ALLGEMEIN_A = new Tipp("Allgemein A.", null, null);
    private static final Tipp ALLGEMEIN_B = new Tipp("Allgemein B.", null, Navigationsziel.OPTIONEN);
    private static final Tipp MODUL_1 = new Tipp("Modul eins.", Navigationsziel.MODULE, null);
    private static final Tipp MODUL_2 = new Tipp("Modul zwei.", Navigationsziel.MODULE, null);
    private static final Tipp PLANER = new Tipp("Planer.", Navigationsziel.PLANER, null);

    private long jetzt;

    private TippAuswahl auswahl(Tipp... tipps) {
        return new TippAuswahl(List.of(tipps), new Random(42), () -> jetzt);
    }

    @Test
    void nieDerselbeTippZweimalHintereinander() {
        TippAuswahl a = auswahl(ALLGEMEIN_A, ALLGEMEIN_B, MODUL_1);
        Tipp davor = a.wechseln(null);
        for (int i = 0; i < 200; i++) {
            Tipp jetztTipp = a.wechseln(null);
            assertThat(jetztTipp).isNotSameAs(davor);
            davor = jetztTipp;
        }
    }

    @Test
    void einTippZurSeiteHatVorrangSonstKommtEinAllgemeiner() {
        TippAuswahl a = auswahl(ALLGEMEIN_A, ALLGEMEIN_B, MODUL_1, MODUL_2, PLANER);
        List<Tipp> gezeigt = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            gezeigt.add(a.wechseln(Navigationsziel.MODULE));
        }
        // Auf der Modul-Seite kommen nur Modul-Tipps, solange mindestens einer anderer als der letzte da ist
        assertThat(gezeigt).containsOnly(MODUL_1, MODUL_2);

        TippAuswahl ohne = auswahl(ALLGEMEIN_A, ALLGEMEIN_B, MODUL_1, PLANER);
        for (int i = 0; i < 50; i++) {
            assertThat(ohne.wechseln(Navigationsziel.KALENDER).seite()).as("keine Kalender-Tipps: ein allgemeiner").isNull();
        }
    }

    @Test
    void gibtEsNurEinenPassendenKommtDazwischenEinAllgemeiner() {
        TippAuswahl a = auswahl(ALLGEMEIN_A, MODUL_1, PLANER);
        Tipp erster = a.wechseln(Navigationsziel.MODULE);
        assertThat(erster).isEqualTo(MODUL_1);
        Tipp zweiter = a.wechseln(Navigationsziel.MODULE);
        assertThat(zweiter).isNotEqualTo(MODUL_1).isEqualTo(ALLGEMEIN_A);
    }

    @Test
    void jederSeitenwechselGibtEinenNeuenTippUndDieSeiteOhneWechselBehaeltIhn() {
        TippAuswahl a = auswahl(ALLGEMEIN_A, ALLGEMEIN_B, MODUL_1, PLANER);
        Tipp erster = a.wechseln(Navigationsziel.MODULE);
        jetzt = 59_999;
        assertThat(a.aktualisieren(Navigationsziel.MODULE)).isSameAs(erster);
        Tipp neu = a.wechseln(Navigationsziel.PLANER);
        assertThat(neu).isEqualTo(PLANER);
        assertThat(neu).isNotSameAs(erster);
    }

    @Test
    void zurSeiteOffenNachEinerMinuteWechseltDerTipp() {
        TippAuswahl a = auswahl(ALLGEMEIN_A, ALLGEMEIN_B, MODUL_1, MODUL_2);
        Tipp erster = a.aktualisieren(Navigationsziel.MODULE);
        assertThat(erster).isNotNull();
        jetzt = TippAuswahl.WECHSEL_MS - 1;
        assertThat(a.aktualisieren(Navigationsziel.MODULE)).isSameAs(erster);
        jetzt = TippAuswahl.WECHSEL_MS;
        Tipp zweiter = a.aktualisieren(Navigationsziel.MODULE);
        assertThat(zweiter).isNotSameAs(erster);
        // und die neue Minute beginnt von da an
        jetzt = TippAuswahl.WECHSEL_MS + 30_000;
        assertThat(a.aktualisieren(Navigationsziel.MODULE)).isSameAs(zweiter);
    }

    @Test
    void ausgeschaltetGibtEsKeineTippsUndEinschaltenBringtSieZurueck() {
        TippAuswahl a = auswahl(ALLGEMEIN_A, ALLGEMEIN_B);
        assertThat(a.wechseln(null)).isNotNull();
        a.setAktiv(false);
        assertThat(a.wechseln(null)).isNull();
        assertThat(a.aktualisieren(null)).isNull();
        a.setAktiv(true);
        assertThat(a.aktualisieren(null)).isNotNull();
    }

    @Test
    void einzigerTippDarfWiederkommenUndOhneTippsGibtEsNull() {
        TippAuswahl eins = auswahl(ALLGEMEIN_A);
        assertThat(eins.wechseln(null)).isSameAs(ALLGEMEIN_A);
        assertThat(eins.wechseln(null)).isSameAs(ALLGEMEIN_A);
        assertThat(new TippAuswahl(List.of(), new Random(1), () -> 0).wechseln(null)).isNull();
    }
}
