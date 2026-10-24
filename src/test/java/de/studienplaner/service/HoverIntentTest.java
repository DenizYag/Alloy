package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static de.studienplaner.service.LeistenListe.ARBEIT;
import static de.studienplaner.service.LeistenListe.PLANUNG;
import static de.studienplaner.service.LeistenListe.PROFIL;
import static de.studienplaner.service.LeistenListe.STUDIUM;
import static org.assertj.core.api.Assertions.assertThat;

class HoverIntentTest {

    private final HoverIntent<LeistenListe> hover = new HoverIntent<>();

    @Test
    void dieListeOeffnetErstNachEinhundertzwanzigMillisekunden() {
        hover.betritt(STUDIUM, 0);

        assertThat(hover.tick(119)).isNull();
        assertThat(hover.wartezeit(100)).isEqualTo(20);
        assertThat(hover.tick(120)).isEqualTo(STUDIUM);
        assertThat(hover.wartezeit(130)).isNull(); // nichts wartet mehr
    }

    @Test
    void einKurzesUeberfahrenOeffnetNicht() {
        hover.betritt(STUDIUM, 0);
        hover.verlaesst(60);

        assertThat(hover.tick(500)).isNull();
        assertThat(hover.wartezeit(500)).isNull();
    }

    @Test
    void verlassenSchliesstErstNachZweihundertfuenfzigMillisekunden() {
        hover.klick(STUDIUM);
        hover.verlaesst(1000);

        assertThat(hover.tick(1249)).isEqualTo(STUDIUM);
        assertThat(hover.wartezeit(1200)).isEqualTo(50);
        assertThat(hover.tick(1250)).isNull();
    }

    @Test
    void derWegVomKnopfInDieListeSchliesstNicht() {
        hover.klick(STUDIUM);
        hover.verlaesst(1000); // Maus verlässt den Knopf
        hover.betrittListe(1030); // und ist kurz danach in der Liste

        assertThat(hover.tick(2000)).isEqualTo(STUDIUM);
        assertThat(hover.wartezeit(2000)).isNull();
        // Verlässt sie die Liste, läuft die Frist neu.
        hover.verlaesst(2000);
        assertThat(hover.tick(2249)).isEqualTo(STUDIUM);
        assertThat(hover.tick(2250)).isNull();
    }

    @Test
    void zurueckkehrenInnerhalbDerFristHaeltDieListeOffen() {
        hover.klick(PLANUNG);
        hover.verlaesst(0);
        hover.betritt(PLANUNG, 200); // wieder auf demselben Knopf

        assertThat(hover.tick(1000)).isEqualTo(PLANUNG);
    }

    @Test
    void beiOffenerListeWechseltDasUeberfahrenEinerAnderenGruppeSofort() {
        hover.klick(STUDIUM);
        hover.verlaesst(1000);
        hover.betritt(ARBEIT, 1010); // schneller Gruppenwechsel, keine Verzögerung

        assertThat(hover.offen()).isEqualTo(ARBEIT);
        assertThat(hover.tick(1011)).isEqualTo(ARBEIT);
        assertThat(hover.wartezeit(1011)).isNull(); // die alte Schließfrist ist aufgehoben
        // Hin und her bleibt ohne Flackern: sofort offen, kein Schließen dazwischen.
        hover.verlaesst(1020);
        hover.betritt(STUDIUM, 1030);
        hover.verlaesst(1040);
        hover.betritt(ARBEIT, 1050);
        assertThat(hover.tick(1500)).isEqualTo(ARBEIT);
    }

    @Test
    void derKandidatWechseltMitDemKnopfUndZaehltNeu() {
        hover.betritt(STUDIUM, 0);
        hover.verlaesst(50);
        hover.betritt(ARBEIT, 60);

        assertThat(hover.tick(150)).isNull(); // 90 ms auf ARBEIT
        assertThat(hover.tick(180)).isEqualTo(ARBEIT);
    }

    @Test
    void einKlickOeffnetSofortUndDerZweiteSchliesst() {
        hover.betritt(STUDIUM, 0);
        hover.klick(STUDIUM);
        assertThat(hover.offen()).isEqualTo(STUDIUM);
        assertThat(hover.wartezeit(10)).isNull(); // der Kandidat ist erledigt

        hover.klick(STUDIUM);
        assertThat(hover.offen()).isNull();
        // Die Maus liegt noch auf dem Knopf: Es öffnet erst wieder nach Verlassen und erneutem Betreten.
        assertThat(hover.tick(1000)).isNull();
    }

    @Test
    void klickAufEineAndereGruppeWechseltDieOffene() {
        hover.klick(STUDIUM);
        hover.klick(ARBEIT);
        assertThat(hover.offen()).isEqualTo(ARBEIT);
    }

    @Test
    void schliessenUndOeffnenSofortRaeumenAlleFristen() {
        hover.betritt(STUDIUM, 0);
        hover.oeffnen(PLANUNG); // Tastatur
        hover.verlaesst(10);
        hover.schliessen(); // Esc, Klick daneben, Seitenwechsel

        assertThat(hover.offen()).isNull();
        assertThat(hover.wartezeit(20)).isNull();
        assertThat(hover.tick(10_000)).isNull();
    }

    @Test
    void ohneEreignisWartetNichts() {
        assertThat(hover.offen()).isNull();
        assertThat(hover.wartezeit(0)).isNull();
        assertThat(hover.tick(0)).isNull();
    }

    @Test
    void dieProfilListeFolgtDenselbenZeitregelnWieDieGruppen() {
        // öffnet nach 120 ms, wechselt von einer Gruppe sofort auf das Profil und zurück, schließt erst 250 ms nach dem Verlassen
        hover.betritt(PROFIL, 0);
        assertThat(hover.tick(119)).isNull();
        assertThat(hover.tick(120)).isEqualTo(PROFIL);
        hover.betritt(STUDIUM, 130);
        assertThat(hover.offen()).isEqualTo(STUDIUM);
        hover.betritt(PROFIL, 140);
        assertThat(hover.offen()).isEqualTo(PROFIL);
        hover.verlaesst(1000);
        assertThat(hover.tick(1249)).isEqualTo(PROFIL);
        assertThat(hover.tick(1250)).isNull();
        hover.klick(PROFIL);
        assertThat(hover.offen()).isEqualTo(PROFIL);
        hover.klick(PROFIL);
        assertThat(hover.offen()).isNull();
    }

    @Test
    void offeneListeWechseltSofortUndVerwirftDenTimerDesAltenKnopfs() {
        hover.klick(STUDIUM);
        hover.verlaesst(1000); // Close-Timer von Studium läuft
        hover.betritt(PLANUNG, 1010);

        assertThat(hover.offen()).isEqualTo(PLANUNG); // sofort, ohne tick
        assertThat(hover.wartezeit(1010)).isNull(); // der Timer von Studium ist verworfen
        assertThat(hover.tick(5000)).isEqualTo(PLANUNG);
    }

    @Test
    void dieLueckeZwischenDenKnoepfenZaehltZurLeiste() {
        hover.klick(STUDIUM);
        hover.verlaesst(1000); // Maus verlässt den Knopf
        hover.imBereich(); // und ist in der Lücke der Leiste

        assertThat(hover.tick(3000)).isEqualTo(STUDIUM);
        assertThat(hover.wartezeit(3000)).isNull();
    }

    @Test
    void dieLeisteVerlassenSchliesstNachZweihundertfuenfzigMillisekunden() {
        hover.klick(ARBEIT);
        hover.imBereich();
        hover.verlaesst(2000);

        assertThat(hover.tick(2249)).isEqualTo(ARBEIT);
        assertThat(hover.tick(2250)).isNull();
    }

    @Test
    void schnellesHinUndHerflackertNicht() {
        hover.klick(STUDIUM);
        hover.verlaesst(100);
        hover.betritt(PLANUNG, 110);
        hover.verlaesst(120);
        hover.betritt(STUDIUM, 130);
        hover.verlaesst(140);
        hover.betritt(ARBEIT, 150);

        assertThat(hover.offen()).isEqualTo(ARBEIT);
        assertThat(hover.tick(1000)).isEqualTo(ARBEIT);
        assertThat(hover.wartezeit(1000)).isNull();
    }
}
