package de.studienplaner.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static de.studienplaner.service.Navigationsziel.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Das Bereich-Register: Zuordnung, Sichtbarkeit, Abhängigkeiten, Sperren, Tipps und ein Test-Bereich nur im Test. */
class AppBereicheTest {

    /** Ein Bereich, den es nur in diesem Test gibt (eigene Gruppe, eine Seite und eine Kachel aus dem Bestand). */
    static final AppBereich TEST_LEBEN = new AppBereich("LEBEN", "Leben", MenueSymbol.KALENDER, "Nur im Test.", true,
            new NavigationsGruppe("Leben"), List.of(PROGNOSE),
            List.of(new AppBereich.Kachel(PROGNOSE, "Leben", "Nur im Test", MenueSymbol.KALENDER)), Set.of(), Set.of(), Set.of());

    @AfterEach
    void aufraeumen() {
        AppBereiche.ausSetzen(Set.of());
    }

    @Test
    void dieZuordnungFolgtE1() {
        for (Navigationsziel z : List.of(MODULBEREICHE, MODULE, KLAUSUREN, PLANER, PROGNOSE, SEMESTERPLANER, KLAUSUR_IMPORT)) {
            assertThat(AppBereiche.besitzer(z)).as(z.name()).contains(AppBereiche.STUDIUM);
        }
        assertThat(AppBereiche.besitzer(LERNPLANER)).contains(AppBereiche.LERNEN);
        for (Navigationsziel z : List.of(ARBEIT_EINSAETZE, ARBEIT_JOBPROFILE, ARBEIT_STUNDENKONTO)) {
            assertThat(AppBereiche.besitzer(z)).contains(AppBereiche.ARBEIT);
        }
        assertThat(AppBereiche.besitzer(KALENDER)).contains(AppBereiche.KALENDER_FEST);
        assertThat(AppBereiche.besitzer(ICS_IMPORT)).contains(AppBereiche.KALENDER_FEST);
        for (Navigationsziel z : List.of(MENUE, OPTIONEN, PROFIL_BEARBEITEN)) {
            assertThat(AppBereiche.besitzer(z)).isEmpty();
        }
        // jede Seite außer Menü, Einstellungen und Profil hat genau einen Bereich
        for (Navigationsziel z : Navigationsziel.values()) {
            long besitzer = AppBereiche.alle().stream().filter(b -> b.enthaelt(z)).count();
            assertThat(besitzer).as(z.name()).isEqualTo(List.of(MENUE, OPTIONEN, PROFIL_BEARBEITEN).contains(z) ? 0 : 1);
        }
        assertThat(AppBereiche.abschaltbare()).extracting(AppBereich::name).containsExactly("Studium", "Lernen", "Arbeit");
        assertThat(AppBereiche.festeNamen()).containsExactly("Kalender");
    }

    @Test
    void allesAnZeigtDieGruppenWieHeute() {
        assertThat(AppBereiche.gruppen(Set.of())).containsExactly(NavigationsGruppe.STUDIUM, NavigationsGruppe.PLANUNG, NavigationsGruppe.ARBEIT);
        assertThat(AppBereiche.eintraege(NavigationsGruppe.PLANUNG, Set.of())).containsExactly(KALENDER, LERNPLANER);
        assertThat(AppBereiche.kacheln(Set.of())).extracting(AppBereich.Kachel::titel).containsExactly("Modulbereiche", "Module",
                "Klausurübersicht", "Klausur-Planer", "Prognose", "Semester-Planer", "Kalender", "Lern-Planer", "Arbeit");
    }

    @Test
    void arbeitAusVerschwindetUeberall() {
        Set<String> aus = Set.of("ARBEIT");
        assertThat(AppBereiche.gruppen(aus)).containsExactly(NavigationsGruppe.STUDIUM, NavigationsGruppe.PLANUNG);
        assertThat(AppBereiche.kacheln(aus)).extracting(AppBereich.Kachel::titel).doesNotContain("Arbeit").hasSize(8);
        assertThat(AppBereiche.sichtbar(ARBEIT_STUNDENKONTO, aus)).isFalse();
        assertThat(AppBereiche.sichtbar(KALENDER, aus)).isTrue();
        assertThat(AppBereiche.sichtbar(MENUE, aus)).isTrue();
        assertThat(AppBereiche.sichtbar(null, aus)).isTrue();
    }

    @Test
    void studiumAusSchaltetLernenWirksamAus() {
        Set<String> aus = Set.of("STUDIUM");
        assertThat(AppBereiche.wirksamAn(AppBereiche.LERNEN, aus)).isFalse();
        assertThat(AppBereiche.sichtbar(LERNPLANER, aus)).isFalse();
        assertThat(AppBereiche.gruppen(aus)).containsExactly(NavigationsGruppe.PLANUNG, NavigationsGruppe.ARBEIT);
        assertThat(AppBereiche.eintraege(NavigationsGruppe.PLANUNG, aus)).containsExactly(KALENDER);
        assertThat(AppBereiche.sperrgrund(AppBereiche.LERNEN, aus)).contains("Lernen braucht Studium. Schalte zuerst Studium ein.");
        // der gespeicherte Wert von Lernen bleibt an: mit Studium kommt es zurück
        assertThat(AppBereiche.wirksamAn(AppBereiche.LERNEN, AppBereiche.umschalten("STUDIUM", true, aus))).isTrue();
    }

    @Test
    void mindestensEinBereichBleibtAn() {
        assertThat(AppBereiche.sperrgrund(AppBereiche.ARBEIT, Set.of("STUDIUM"))).contains(BereichText.LETZTER);
        assertThat(AppBereiche.sperrgrund(AppBereiche.STUDIUM, Set.of("ARBEIT"))).contains(BereichText.LETZTER);
        assertThat(AppBereiche.sperrgrund(AppBereiche.LERNEN, Set.of("ARBEIT"))).isEmpty();
        assertThat(AppBereiche.sperrgrund(AppBereiche.ARBEIT, Set.of())).isEmpty();
        assertThat(AppBereiche.sperrgrund(AppBereiche.KALENDER_FEST, Set.of())).isEmpty();
        assertThatThrownBy(() -> AppBereiche.umschalten("ARBEIT", false, Set.of("STUDIUM"))).hasMessage(BereichText.LETZTER);
        // Einschalten geht auch, wenn es der letzte ist
        assertThat(AppBereiche.umschalten("ARBEIT", true, Set.of("ARBEIT", "LERNEN"))).containsExactly("LERNEN");
        assertThatThrownBy(() -> AppBereiche.umschalten("KALENDER", false, Set.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tippsFolgenSeiteLinksUndRegister() {
        Set<String> arbeitAus = Set.of("ARBEIT");
        for (TippText.Tipp tipp : TippText.ALLE) {
            boolean zeigtArbeit = tipp.teile().stream().anyMatch(t -> t.ziel() != null && t.ziel().istArbeitReiter())
                    || (tipp.seite() != null && tipp.seite().istArbeitReiter());
            assertThat(AppBereiche.tippSichtbar(tipp, arbeitAus)).as(tipp.id()).isEqualTo(!zeigtArbeit);
            assertThat(AppBereiche.tippSichtbar(tipp, Set.of())).as(tipp.id()).isTrue();
        }
        assertThat(AppBereiche.tippSichtbar(TippText.nachId("MODUL_MATERIAL").orElseThrow(), Set.of("LERNEN"))).isFalse();
        assertThat(AppBereiche.tippSichtbar(TippText.nachId("KLAUSUR_BILANZ").orElseThrow(), Set.of("LERNEN"))).isFalse();
        assertThat(AppBereiche.tippSichtbar(TippText.nachId("ALLE_MENUE").orElseThrow(), Set.of("STUDIUM"))).isTrue();
        // jeder Tipp-Eintrag im Register gibt es wirklich
        AppBereiche.alle().forEach(b -> b.tipps().forEach(id -> assertThat(TippText.nachId(id)).as(id).isPresent()));
    }

    @Test
    void einTestBereichNurImTestErscheintInGruppenKachelnUndSchaltern() throws Exception {
        List<AppBereich> mitTest = new java.util.ArrayList<>(AppBereiche.STANDARD);
        mitTest.add(TEST_LEBEN);
        try (AutoCloseable zurueck = AppBereiche.fuerTest(mitTest)) {
            assertThat(AppBereiche.gruppen()).containsExactly(NavigationsGruppe.STUDIUM, NavigationsGruppe.PLANUNG, NavigationsGruppe.ARBEIT,
                    new NavigationsGruppe("Leben"));
            assertThat(NavigationsModell.gruppen()).hasSize(4);
            assertThat(AppBereiche.abschaltbare()).extracting(AppBereich::name).endsWith("Leben");
            assertThat(AppBereiche.kacheln()).extracting(AppBereich.Kachel::titel).endsWith("Leben");
            assertThat(new NavigationsGruppe("Leben").eintraege()).containsExactly(PROGNOSE);
            AppBereiche.ausSetzen(Set.of("LEBEN"));
            assertThat(AppBereiche.gruppen()).doesNotContain(new NavigationsGruppe("Leben"));
        }
        assertThat(AppBereiche.alle()).isEqualTo(AppBereiche.STANDARD);
        assertThat(AppBereiche.aus()).isEmpty();
    }

    @Test
    void derZustandDesProfilsGiltFuerDieNavigation() {
        AppBereiche.ausSetzen(Set.of("ARBEIT"));
        assertThat(NavigationsModell.wechselt(MENUE, ARBEIT_EINSAETZE)).isFalse();
        assertThat(NavigationsModell.oeffnetNeu(ARBEIT_EINSAETZE, ARBEIT_EINSAETZE)).isFalse();
        assertThat(NavigationsModell.wechselt(MENUE, KALENDER)).isTrue();
        assertThat(LeistenListe.values()).containsExactly(LeistenListe.STUDIUM, LeistenListe.PLANUNG, LeistenListe.PROFIL);
        AppBereiche.ausSetzen(Set.of());
        assertThat(NavigationsModell.wechselt(MENUE, ARBEIT_EINSAETZE)).isTrue();
    }
}
