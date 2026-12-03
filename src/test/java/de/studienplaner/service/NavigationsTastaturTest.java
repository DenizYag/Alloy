package de.studienplaner.service;

import de.studienplaner.service.NavigationsTastatur.Ergebnis;
import de.studienplaner.service.NavigationsTastatur.Ort;
import de.studienplaner.service.NavigationsTastatur.Taste;
import de.studienplaner.service.NavigationsTastatur.Zustand;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NavigationsTastaturTest {

    // Block G/H: Die Tastaturregeln werden im Register von Block E geprüft (drei Gruppen); die Gruppen von G und H prüft AppBereicheTest.
    private AutoCloseable registerE;

    @org.junit.jupiter.api.BeforeEach
    void registerVonBlockE() {
        registerE = AppBereiche.fuerTest(List.of(AppBereiche.STUDIUM, AppBereiche.KALENDER_FEST, AppBereiche.LERNEN, AppBereiche.ARBEIT));
    }

    @org.junit.jupiter.api.AfterEach
    void registerZurueck() throws Exception {
        registerE.close();
    }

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
        // Block E: Planung hat Kalender (0) und Lern-Planer (1)
        // Runde 13 (P4): Planung hat jetzt Kalender (0), Semester-Planer (1), Klausur-Planer (2), Lern-Planer (3); der Umlauf bleibt gleich
        assertThat(taste(Taste.RUNTER, liste(1, 0)).zustand()).isEqualTo(liste(1, 1));
        // Runde 15b: Übersicht (0) steht vorn, der Lern-Planer ist jetzt Index 4
        assertThat(taste(Taste.RUNTER, liste(1, 4)).zustand()).isEqualTo(liste(1, 0));
        assertThat(taste(Taste.HOCH, liste(1, 0)).zustand()).isEqualTo(liste(1, 4));
        assertThat(taste(Taste.HOCH, liste(0, 2)).zustand()).isEqualTo(liste(0, 1));
    }

    @Test
    void gesperrteEintraegeWerdenUebersprungen() {
        // Block F: Der Semester-Planer ist gebaut, es gibt keinen gesperrten Eintrag mehr: Runter von Prognose landet auf ihm,
        // von ihm geht es im Kreis zum ersten Eintrag.
        // Runde 10 (Anforderung geändert): „Studiengang“ entfernt, Semester-Planer ist wieder der sechste Eintrag (Index 5).
        // Runde 13 (P4): die beiden Planer stehen in Planung; Studium hat vier Einträge, Prognose ist der letzte (Index 3).
        assertThat(taste(Taste.RUNTER, liste(0, 2)).zustand()).isEqualTo(liste(0, 3));
        // Runde 15b: Übersicht (0) steht vorn, Prognose ist jetzt Index 4
        assertThat(taste(Taste.RUNTER, liste(0, 4)).zustand()).isEqualTo(liste(0, 0));
        assertThat(taste(Taste.HOCH, liste(0, 0)).zustand()).isEqualTo(liste(0, 4));
    }

    @Test
    void enterUndLeertasteWaehlenDenEintragUndSchliessen() {
        for (Taste t : new Taste[] {Taste.ENTER, Taste.LEERTASTE}) {
            Ergebnis e = taste(t, liste(1, 1)); // Block E: Kalender steht in Planung an erster Stelle (Runde 15b: nach der Übersicht)
            assertThat(e.waehlen()).as(t.name()).isEqualTo(Navigationsziel.KALENDER);
            assertThat(e.zustand()).isEqualTo(leiste(1, false));
        }
        // Die aktuelle Seite wählen: schließt, der Wechsel selbst tut dann nichts (NavigationsModell.wechselt).
        // Runde 10 (Anforderung geändert): „Studiengang“ entfernt, Module steht wieder an Index 1.
        assertThat(taste(Taste.ENTER, liste(0, 2)).waehlen()).isEqualTo(Navigationsziel.MODULE); // Runde 15b: nach der Übersicht Index 2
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
    void escSchliesstErstDieListeDannVerlaesstEsDieLeiste() {
        assertThat(NavigationsTastatur.esc(true)).isEqualTo(NavigationsTastatur.EscFolge.LISTE_SCHLIESSEN);
        assertThat(NavigationsTastatur.esc(false)).isEqualTo(NavigationsTastatur.EscFolge.LEISTE_VERLASSEN);
    }

    @Test
    void esGibtNurDieDreiGruppenDerLeiste() {
        assertThat(NavigationsModell.gruppen()).hasSize(3);
    }

    @Test
    void dasProfilFolgtDenTastenregelnDerGruppen() {
        var pille = new NavigationsTastatur.ProfilZustand(NavigationsTastatur.Ort.LEISTE, 0, false);
        // Pfeil runter, Enter und Leertaste öffnen die Liste und gehen auf den ersten Eintrag
        for (Taste t : List.of(Taste.RUNTER, Taste.ENTER, Taste.LEERTASTE)) {
            var e = NavigationsTastatur.profilTaste(t, pille);
            assertThat(e.verarbeitet()).isTrue();
            assertThat(e.zustand()).isEqualTo(new NavigationsTastatur.ProfilZustand(NavigationsTastatur.Ort.LISTE, 0, true));
            assertThat(e.waehlen()).isNull();
        }
        // links, rechts und hoch auf der Pille laufen weiter
        assertThat(NavigationsTastatur.profilTaste(Taste.LINKS, pille).verarbeitet()).isFalse();
        assertThat(NavigationsTastatur.profilTaste(Taste.HOCH, pille).verarbeitet()).isFalse();
        // in der Liste: runter und hoch im Kreis über die drei Einträge
        var ersterEintrag = new NavigationsTastatur.ProfilZustand(NavigationsTastatur.Ort.LISTE, 0, true);
        assertThat(NavigationsTastatur.profilTaste(Taste.HOCH, ersterEintrag).zustand().eintrag()).isEqualTo(2);
        var letzter = new NavigationsTastatur.ProfilZustand(NavigationsTastatur.Ort.LISTE, 2, true);
        assertThat(NavigationsTastatur.profilTaste(Taste.RUNTER, letzter).zustand().eintrag()).isEqualTo(0);
        // Enter wählt den Eintrag, die Liste schließt, der Fokus geht an die Pille
        var gewaehlt = NavigationsTastatur.profilTaste(Taste.ENTER, new NavigationsTastatur.ProfilZustand(
                NavigationsTastatur.Ort.LISTE, 1, true));
        assertThat(gewaehlt.waehlen()).isEqualTo(ProfilAktion.OPTIONEN);
        assertThat(gewaehlt.zustand().offen()).isFalse();
        // Esc schließt die offene Liste und wird nur dann verbraucht
        assertThat(NavigationsTastatur.profilTaste(Taste.ESC, ersterEintrag).verarbeitet()).isTrue();
        assertThat(NavigationsTastatur.profilTaste(Taste.ESC, ersterEintrag).zustand().ort())
                .isEqualTo(NavigationsTastatur.Ort.LEISTE);
        assertThat(NavigationsTastatur.profilTaste(Taste.ESC, pille).verarbeitet()).isFalse();
        // Reihenfolge und Titel der Einträge (Runde 15: „Profil ansehen“ statt „Profil bearbeiten“)
        assertThat(ProfilAktion.values()).extracting(ProfilAktion::getTitel)
                .containsExactly("Profil ansehen", "Einstellungen", "Profil wechseln");
        assertThat(LeistenListe.von(NavigationsGruppe.ARBEIT)).isEqualTo(LeistenListe.ARBEIT);
        assertThat(LeistenListe.PROFIL.gruppe()).isNull();
    }
}