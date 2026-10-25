package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Zahlen und Sätze der beiden rechten Felder der Modulbereiche ("Dein Studium" und der gewählte Bereich). Alles erfunden. */
class BereichsStatistikTest {

    private final StatistikService service = new StatistikService(null);

    private static Modul modul(String name, int cp, Double note) {
        Modul modul = new Modul(name, cp, 1);
        if (note != null) {
            Versuch versuch = new Versuch(1);
            versuch.setErgebnis(Versuchsergebnis.BESTANDEN);
            versuch.setNote(note);
            modul.addVersuch(versuch);
        }
        return modul;
    }

    private static Modulbereich bereich(Studiengang profil, String name, int noetig, int start, Modul... module) {
        Modulbereich bereich = new Modulbereich(name, noetig);
        bereich.setErreichteCp(start);
        profil.addModulbereich(bereich);
        for (Modul modul : module) {
            profil.addModul(modul);
            bereich.addModul(modul);
        }
        return bereich;
    }

    private DeinStudiumDaten dein(Studiengang profil) {
        return DeinStudiumDaten.von(service.berechne(profil));
    }

    private BereichFortschritt bereich(Studiengang profil, String name) {
        return BereichFortschritt.von(service.berechne(profil).bereiche().stream().filter(b -> b.name().equals(name)).findFirst().orElseThrow());
    }

    // ---------------------------------------------------------------- Dein Studium

    @Test
    void erreichtVonGesamtOffenUndFortschrittOhneDieSummeAllerModule() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        profil.setErreichteCp(63);
        // 135 LP Wahlpflichtmodule angelegt, keines bestanden: ändert nichts an den Zahlen des Studiums
        Modulbereich wahl = bereich(profil, "Wahlpflicht", 36, 0);
        for (int i = 0; i < 15; i++) {
            profil.addModul(modul("W" + i, 9, null));
            wahl.addModul(profil.getModule().get(i));
        }

        DeinStudiumDaten d = dein(profil);

        assertThat(d.erreichtText()).isEqualTo("63 von 180 LP");
        assertThat(d.offenText()).isEqualTo("117 LP");
        assertThat(d.fortschrittProzent()).isEqualTo(35.0);
        assertThat(d.offeneCp()).isEqualTo(117);
    }

    @Test
    void bereicheAbgeschlossenZaehltNurBereicheMitNoetigenLp() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        bereich(profil, "A", 30, 30);
        bereich(profil, "B", 30, 45);
        bereich(profil, "C", 30, 10);
        bereich(profil, "Ohne", 0, 5);

        DeinStudiumDaten d = dein(profil);

        assertThat(d.abgeschlossenText()).isEqualTo("2 von 3");
        assertThat(d.hatBereiche()).isTrue();
    }

    @Test
    void diePruefzeileSagtVerteiltAufBereicheWennDieSummePasst() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        bereich(profil, "A", 100, 0);
        bereich(profil, "B", 80, 0);

        DeinStudiumDaten d = dein(profil);

        assertThat(d.verteilung()).isEqualTo(DeinStudiumDaten.Verteilung.PASST);
        assertThat(d.verteilungText()).isEqualTo("180 von 180 LP");
        assertThat(d.verteilungHinweis()).isNull();
    }

    @Test
    void verlangenDieBereicheWenigerSagtDerHinweisWievieleLpKeinemBereichGehoeren() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        bereich(profil, "A", 100, 0);
        bereich(profil, "B", 73, 0);

        DeinStudiumDaten d = dein(profil);

        assertThat(d.verteilung()).isEqualTo(DeinStudiumDaten.Verteilung.ZU_WENIG);
        assertThat(d.verteilungText()).isNull();
        assertThat(d.verteilungHinweis()).isEqualTo("Die Bereiche verlangen zusammen 173 von 180 LP. 7 LP sind keinem Bereich zugeordnet.");
    }

    @Test
    void verlangenDieBereicheMehrSagtDerHinweisDassDasMehrIstAlsDasStudiumHat() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        bereich(profil, "A", 100, 0);
        bereich(profil, "B", 90, 0);

        DeinStudiumDaten d = dein(profil);

        assertThat(d.verteilung()).isEqualTo(DeinStudiumDaten.Verteilung.ZU_VIEL);
        assertThat(d.verteilungHinweis()).isEqualTo("Die Bereiche verlangen zusammen 190 LP. Das sind 10 LP mehr, als dein Studium hat (180 LP).");
    }

    @Test
    void ohneBereicheOderOhneNoetigeLpGibtEsKeinePruefzeile() {
        assertThat(dein(new Studiengang("WI", 180, 6)).verteilung()).isEqualTo(DeinStudiumDaten.Verteilung.OHNE_BEREICHE);
        Studiengang profil = new Studiengang("WI", 180, 6);
        bereich(profil, "A", 0, 0);
        assertThat(dein(profil).verteilungText()).isNull();
        assertThat(dein(profil).verteilungHinweis()).isNull();
    }

    @Test
    void dieGesamtnoteKommtAusDerNotenrechnungMitWertungOhneBenoteteModuleSteheEinStrich() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        Modulbereich b = bereich(profil, "A", 12, 0, modul("Eins", 6, 1.0), modul("Offen", 6, null));
        assertThat(dein(profil).gesamtnoteText()).isEqualTo("1,00");

        Modul vierfach = modul("Abschluss", 12, 4.0);
        vierfach.setWertung(Wertung.VIERFACH);
        profil.addModul(vierfach);
        b.addModul(vierfach);
        // (6 * 1 * 1,0 + 12 * 4 * 4,0) / (6 + 48) = 198 / 54 = 3,66
        assertThat(dein(profil).gesamtnoteText()).isEqualTo("3,66");

        Studiengang leer = new Studiengang("WI", 180, 6);
        bereich(leer, "A", 12, 0, modul("Nur offen", 6, null));
        assertThat(dein(leer).gesamtnoteText()).isEqualTo("–");
    }

    @Test
    void ohneGesamtLpGibtEsKeineOffenZahl() {
        DeinStudiumDaten ohne = new DeinStudiumDaten(10, 0, 0, null, 0, 0, 0, null, false);
        assertThat(ohne.offenText()).isEqualTo("–");
    }

    // ---------------------------------------------------------------- gewählter Bereich

    @Test
    void wahlpflichtMitSechsunddreissigNoetigenUndFuenfzehnErreichtenIstEinunddreissigOffenMitAuswahl() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        Modul[] module = new Modul[23];
        for (int i = 0; i < 23; i++) {
            module[i] = modul("W" + i, 6, i < 2 ? 2.0 : null);
        }
        bereich(profil, "Wahlpflicht", 36, 3, module);

        BereichFortschritt f = bereich(profil, "Wahlpflicht");

        // 3 Startwert + 2 bestandene Module zu 6 LP = 15
        assertThat(f.erreichtText()).isEqualTo("15 von 36 LP");
        assertThat(f.offenText()).isEqualTo("21 LP");
        assertThat(f.abgeschlossen()).isFalse();
        assertThat(f.statusText()).isEqualTo("Noch nicht abgeschlossen");
        assertThat(f.bestandenText()).isEqualTo("2 von 23");
        assertThat(f.zurAuswahlText()).as("138 LP in Modulen sind mehr als 36 nötig").isEqualTo("23 Module");
    }

    @Test
    void erreichtUeberNoetigIstOffenNullUndAbgeschlossen() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        bereich(profil, "Pflicht", 12, 3, modul("A", 6, 1.0), modul("B", 6, 2.0));

        BereichFortschritt f = bereich(profil, "Pflicht");

        assertThat(f.erreichtText()).isEqualTo("15 von 12 LP");
        assertThat(f.offenText()).isEqualTo("0 LP");
        assertThat(f.abgeschlossen()).isTrue();
        assertThat(f.statusText()).isEqualTo("Abgeschlossen");
        assertThat(f.zurAuswahlText()).as("die Module bringen genau so viele LP wie nötig: keine Auswahl").isNull();
    }

    @Test
    void ohneNoetigeLpGibtEsStattOffenEinenStrichUndKeinenStatus() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        bereich(profil, "Frei", 0, 0, modul("A", 6, 1.0));

        BereichFortschritt f = bereich(profil, "Frei");

        assertThat(f.hatVorgabe()).isFalse();
        assertThat(f.erreichtText()).isEqualTo("6 LP");
        assertThat(f.offenText()).isEqualTo("–");
        assertThat(f.statusText()).isNull();
        assertThat(f.zurAuswahlText()).isNull();
    }

    @Test
    void dieNoteDesBereichsKommtMitFaktorEinsOhneBenoteteModuleSteheEinStrich() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        bereich(profil, "Mit", 12, 0, modul("A", 6, 1.0), modul("B", 6, 2.0));
        bereich(profil, "Ohne", 12, 0, modul("C", 6, null));

        assertThat(PanelTexte.durchschnitt(bereich(profil, "Mit").notenschnitt())).isEqualTo("Ø 1,50");
        assertThat(PanelTexte.durchschnitt(bereich(profil, "Ohne").notenschnitt())).isEqualTo("–");
        assertThat(new BigDecimal("1.50")).isEqualByComparingTo(bereich(profil, "Mit").notenschnitt());
    }
}
