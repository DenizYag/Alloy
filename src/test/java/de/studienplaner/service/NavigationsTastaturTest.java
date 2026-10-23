package de.studienplaner.service;

import de.studienplaner.service.NavigationsTastatur.Ergebnis;
import de.studienplaner.service.NavigationsTastatur.Ort;
import de.studienplaner.service.NavigationsTastatur.Taste;
import de.studienplaner.service.NavigationsTastatur.Zustand;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NavigationsTastaturTest {

    // Gruppen: 0 Studium, 1 Planung (Lernplaner und Semesterplaner gesperrt), 2 Arbeit.
    private static final Navigationsziel AKTUELL = Navigationsziel.MODULE;

    private static Ergebnis taste(Taste t, Zustand z) {
        return NavigationsTastatur.taste(t, z, AKTUELL);
    }

    private static Zustand leiste(int gruppe, boolean offen) {
        return new Zustand(Ort.LEISTE, gruppe, 0, offen);
    }

    private static Zustand liste(int gruppe, int eintrag) {
        return new Zustand(Ort.LISTE, gruppe, eintrag, true);
    }

    @Test
    void linksUndRechtsWechselnDieGruppeMitUmlauf() {
        assertThat(taste(Taste.RECHTS, leiste(0, false)).zustand()).isEqualTo(leiste(1, false));
        assertThat(taste(Taste.RECHTS, leiste(2, false)).zustand()).isEqualTo(leiste(0, false));
        assertThat(taste(Taste.LINKS, leiste(0, false)).zustand()).isEqualTo(leiste(2, false));
        assertThat(taste(Taste.LINKS, leiste(1, false)).verarbeitet()).isTrue();
    }

    @Test
    void beiOffenerListeZeigtDerGruppenwechselDieNeueListeUndDerFokusBleibtAmKnopf() {
        Ergebnis e = taste(Taste.RECHTS, leiste(0, true));

        assertThat(e.zustand()).isEqualTo(leiste(1, true));
    }

    @Test
    void ausDerListeWechseltDerPfeilDieGruppeUndLandetImErstenKlickbarenEintrag() {
        assertThat(taste(Taste.RECHTS, liste(0, 2)).zustand()).isEqualTo(liste(1, 0));
        assertThat(taste(Taste.LINKS, liste(0, 2)).zustand()).isEqualTo(liste(2, 0));
    }

    @Test
    void pfeilRunterEnterUndLeertasteOeffnenDieListeUndGehenHinein() {
        for (Taste t : new Taste[] {Taste.RUNTER, Taste.ENTER, Taste.LEERTASTE}) {
            Ergebnis e = taste(t, leiste(1, false));
            assertThat(e.verarbeitet()).as(t.name()).isTrue();
            assertThat(e.zustand()).as(t.name()).isEqualTo(liste(1, 0)); // Planer
            assertThat(e.waehlen()).isNull();
        }
    }

    @Test
    void pfeilHochAufDerGruppeIstNichtBelegt() {
        assertThat(taste(Taste.HOCH, leiste(0, false)).verarbeitet()).isFalse();
    }

    @Test
    void inDerListeBewegenPfeilHochUndRunterMitUmlauf() {
        assertThat(taste(Taste.RUNTER, liste(0, 0)).zustand()).isEqualTo(liste(0, 1));
        assertThat(taste(Taste.RUNTER, liste(0, 3)).zustand()).isEqualTo(liste(0, 0));
        assertThat(taste(Taste.HOCH, liste(0, 0)).zustand()).isEqualTo(liste(0, 3));
        assertThat(taste(Taste.HOCH, liste(0, 2)).zustand()).isEqualTo(liste(0, 1));
    }

    @Test
    void gesperrteEintraegeWerdenUebersprungen() {
        // Planung: Planer (0), Kalender (1), Lernplaner (2, gesperrt), Semesterplaner (3, gesperrt).
        assertThat(taste(Taste.RUNTER, liste(1, 1)).zustand()).isEqualTo(liste(1, 0));
        assertThat(taste(Taste.HOCH, liste(1, 0)).zustand()).isEqualTo(liste(1, 1));
    }

    @Test
    void enterUndLeertasteWaehlenDenEintragUndSchliessen() {
        for (Taste t : new Taste[] {Taste.ENTER, Taste.LEERTASTE}) {
            Ergebnis e = taste(t, liste(1, 1));
            assertThat(e.waehlen()).as(t.name()).isEqualTo(Navigationsziel.KALENDER);
            assertThat(e.zustand()).isEqualTo(leiste(1, false));
        }
        // Die aktuelle Seite wählen: schließt, der Wechsel selbst tut dann nichts (NavigationsModell.wechselt).
        assertThat(taste(Taste.ENTER, liste(0, 1)).waehlen()).isEqualTo(Navigationsziel.MODULE);
    }

    @Test
    void escSchliesstUndGibtDenFokusAnDieGruppeZurueck() {
        Ergebnis ausListe = taste(Taste.ESC, liste(2, 1));
        assertThat(ausListe.verarbeitet()).isTrue();
        assertThat(ausListe.zustand()).isEqualTo(leiste(2, false));

        Ergebnis ausLeiste = taste(Taste.ESC, leiste(1, true));
        assertThat(ausLeiste.verarbeitet()).isTrue();
        assertThat(ausLeiste.zustand()).isEqualTo(leiste(1, false));
    }

    @Test
    void escOhneOffeneListeWirdNichtVerbraucht() {
        assertThat(taste(Taste.ESC, leiste(0, false)).verarbeitet()).isFalse();
    }

    @Test
    void tabIstNichtSacheDerPfeilregelnUndBleibtUnveraendert() {
        Ergebnis e = taste(Taste.TAB, liste(0, 2));

        assertThat(e.verarbeitet()).isFalse();
        assertThat(e.zustand()).isEqualTo(liste(0, 2));
    }

    private static NavigationsTastatur.LeistenFokus menue() {
        return new NavigationsTastatur.LeistenFokus(NavigationsTastatur.Element.MENUE, 0);
    }

    private static NavigationsTastatur.LeistenFokus gruppe(int i) {
        return new NavigationsTastatur.LeistenFokus(NavigationsTastatur.Element.GRUPPE, i);
    }

    private static NavigationsTastatur.LeistenFokus profil() {
        return new NavigationsTastatur.LeistenFokus(NavigationsTastatur.Element.PROFIL, 0);
    }

    @Test
    void tabWandertImKreisMenueStudiumPlanungArbeitProfilUndZurueck() {
        assertThat(NavigationsTastatur.ring(true)).containsExactly(menue(), gruppe(0), gruppe(1), gruppe(2), profil());
        assertThat(NavigationsTastatur.tab(menue(), false, true)).isEqualTo(gruppe(0));
        assertThat(NavigationsTastatur.tab(gruppe(0), false, true)).isEqualTo(gruppe(1));
        assertThat(NavigationsTastatur.tab(gruppe(1), false, true)).isEqualTo(gruppe(2));
        assertThat(NavigationsTastatur.tab(gruppe(2), false, true)).isEqualTo(profil());
        assertThat(NavigationsTastatur.tab(profil(), false, true)).isEqualTo(menue()); // Umlauf: Profil ist das letzte Element
    }

    @Test
    void shiftTabLaeuftRueckwaertsMitUmlauf() {
        assertThat(NavigationsTastatur.tab(profil(), true, true)).isEqualTo(gruppe(2));
        assertThat(NavigationsTastatur.tab(gruppe(0), true, true)).isEqualTo(menue());
        assertThat(NavigationsTastatur.tab(menue(), true, true)).isEqualTo(profil());
    }

    @Test
    void aufDemMenuGibtEsNurDasProfilmenue() {
        assertThat(NavigationsTastatur.ring(false)).containsExactly(profil());
        assertThat(NavigationsTastatur.tab(profil(), false, false)).isEqualTo(profil());
        assertThat(NavigationsTastatur.tab(profil(), true, false)).isEqualTo(profil());
        assertThat(NavigationsTastatur.tab(menue(), false, false)).isEqualTo(profil()); // unbekannter Fokus: erstes Element
    }

    @Test
    void escSchliesstInStufenErstListeDannProfilmenueDannVerlaesstEsDieLeiste() {
        assertThat(NavigationsTastatur.esc(true, false)).isEqualTo(NavigationsTastatur.EscFolge.LISTE_SCHLIESSEN);
        assertThat(NavigationsTastatur.esc(true, true)).isEqualTo(NavigationsTastatur.EscFolge.LISTE_SCHLIESSEN);
        assertThat(NavigationsTastatur.esc(false, true)).isEqualTo(NavigationsTastatur.EscFolge.PROFILMENUE_SCHLIESSEN);
        assertThat(NavigationsTastatur.esc(false, false)).isEqualTo(NavigationsTastatur.EscFolge.LEISTE_VERLASSEN);
    }

    @Test
    void esGibtNurDieDreiGruppenDerLeiste() {
        assertThat(NavigationsModell.gruppen()).hasSize(3);
    }
}
