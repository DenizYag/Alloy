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
    // /H: "Leben" ist jetzt ein echter Bereich; der Testbereich heißt "Reserve" (dieselbe Prüfung, anderer Name)
    static final AppBereich TEST_LEBEN = new AppBereich("RESERVE", "Reserve", MenueSymbol.KALENDER, "Nur im Test.", true,
            new NavigationsGruppe("Reserve"), List.of(PROGNOSE),
            List.of(new AppBereich.Kachel(PROGNOSE, "Reserve", "Nur im Test", MenueSymbol.KALENDER)), Set.of(), Set.of(), Set.of());

    @AfterEach
    void aufraeumen() {
        AppBereiche.ausSetzen(Set.of());
    }

    @Test
    void dieZuordnungFolgtE1() {
        for (Navigationsziel z : List.of(MODULBEREICHE, MODULE, KLAUSUREN, PLANER, PROGNOSE, SEMESTERPLANER, KLAUSUR_IMPORT)) {
            assertThat(AppBereiche.besitzer(z)).as(z.name()).contains(AppBereiche.STUDIUM);
        }
        // Planung ersetzt Lernen und Produktivität; Lifestyle ist ein Schalter
        assertThat(AppBereiche.besitzer(LERNPLANER)).contains(AppBereiche.PLANUNG);
        assertThat(AppBereiche.besitzer(NOTIZEN)).contains(AppBereiche.PLANUNG);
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
        assertThat(AppBereiche.abschaltbare()).extracting(AppBereich::name).containsExactly("Studium", "Planung", "Arbeit", "Lifestyle", "Karriere", "Ziele"); // Karriere und Ziele
        assertThat(AppBereiche.festeNamen()).containsExactly("Kalender");
    }

    @Test
    void allesAnZeigtDieGruppenWieHeute() {
        // Planung ersetzt Lernen und Produktivität; Lifestyle ist ein Schalter
        assertThat(AppBereiche.gruppen(Set.of())).containsExactly(NavigationsGruppe.STUDIUM, NavigationsGruppe.PLANUNG, NavigationsGruppe.ARBEIT,
                NavigationsGruppe.LEBEN);
        // Semester- und Klausur-Planer stehen jetzt in „Planung“
        assertThat(AppBereiche.eintraege(NavigationsGruppe.PLANUNG, Set.of())).containsExactly(PLANUNG_UEBERSICHT, KALENDER, SEMESTERPLANER, PLANER,
                LERNPLANER, NOTIZEN, LERN_TIMER, ZIELE); // Ziele und Gewohnheiten; Übersicht zuerst
        // Reihenfolge nach Wunsch des Nutzers (17.11.2026): Zeile für Zeile, drei Spalten
        assertThat(AppBereiche.kacheln(Set.of())).extracting(AppBereich.Kachel::titel).containsExactly("Notizen", "Lifestyle", "Kalender",
                "Modulbereiche", "Module", "Klausurübersicht", "Klausur-Planer", "Lern-Planer", "Semester-Planer", "Prognose", "Arbeit",
                "Lern-Timer", "Karriere", "Ziele"); // Lern-Timer als zwölfte Kachel; Karriere und Ziele am Ende
        assertThat(KachelRaster.zeilen(AppBereiche.kacheln(Set.of()).size())).containsExactly(3, 3, 3, 3, 2); // 14 Kacheln, in der letzten Zeile zwei
        // Wunsch des Nutzers (19.11.2026): Lifestyle klappt beim Hover auf wie die anderen Gruppen; die Themen öffnen die Seite beim Reiter
        assertThat(NavigationsGruppe.LEBEN.direkt()).isEmpty();
        assertThat(AppBereiche.eintraege(NavigationsGruppe.LEBEN, Set.of())).startsWith(LIFESTYLE).contains(Navigationsziel.FINANZEN);
        assertThat(NavigationsGruppe.PLANUNG.direkt()).isEmpty();
    }

    /** Klausur- und Semester-Planer stehen in der Gruppe „Planung“, Ein/Aus bleibt beim Bereich Studium. */
    @Test
    void klausurUndSemesterPlanerStehenInPlanungUndHaengenAmStudium() {
        assertThat(AppBereiche.eintraege(NavigationsGruppe.PLANUNG, Set.of())).containsExactly(PLANUNG_UEBERSICHT, KALENDER, SEMESTERPLANER, PLANER,
                LERNPLANER, NOTIZEN, LERN_TIMER, ZIELE); // Ziele und Gewohnheiten; Übersicht zuerst
        assertThat(AppBereiche.eintraege(NavigationsGruppe.STUDIUM, Set.of())).containsExactly(STUDIUM_UEBERSICHT, MODULBEREICHE, MODULE, KLAUSUREN, PROGNOSE);
        assertThat(PLANER.getGruppe()).isEqualTo(NavigationsGruppe.PLANUNG);
        assertThat(SEMESTERPLANER.getGruppe()).isEqualTo(NavigationsGruppe.PLANUNG);
        assertThat(AppBereiche.besitzer(PLANER)).contains(AppBereiche.STUDIUM);
        // Planung aus, Studium an: die beiden Planer stehen trotzdem in „Planung“
        assertThat(AppBereiche.gruppen(Set.of("PLANUNG"))).containsExactly(NavigationsGruppe.STUDIUM, NavigationsGruppe.PLANUNG,
                NavigationsGruppe.ARBEIT, NavigationsGruppe.LEBEN);
        assertThat(AppBereiche.eintraege(NavigationsGruppe.PLANUNG, Set.of("PLANUNG"))).containsExactly(PLANUNG_UEBERSICHT, KALENDER, SEMESTERPLANER, PLANER, ZIELE);
        // Studium aus: beide verschwinden
        assertThat(AppBereiche.eintraege(NavigationsGruppe.PLANUNG, Set.of("STUDIUM"))).containsExactly(PLANUNG_UEBERSICHT, KALENDER, NOTIZEN, LERN_TIMER, ZIELE);
        assertThat(AppBereiche.sichtbar(PLANER, Set.of("STUDIUM"))).isFalse();
        // die Kacheln sagen eindeutig, was welcher Planer tut
        assertThat(AppBereiche.kacheln(Set.of())).filteredOn(k -> k.ziel() == PLANER || k.ziel() == SEMESTERPLANER)
                .extracting(AppBereich.Kachel::zeile).doesNotHaveDuplicates().noneMatch(z -> z.equals("Semester planen"));
    }

    @Test
    void arbeitAusVerschwindetUeberall() {
        Set<String> aus = Set.of("ARBEIT");
        // Planung ersetzt Lernen und Produktivität; Lifestyle ist ein Schalter
        // Die Gruppe „Arbeit“ bleibt, solange Karriere an ist (eigener Schalter)
        assertThat(AppBereiche.gruppen(aus)).containsExactly(NavigationsGruppe.STUDIUM, NavigationsGruppe.PLANUNG, NavigationsGruppe.LEBEN,
                NavigationsGruppe.ARBEIT);
        assertThat(AppBereiche.kacheln(aus)).extracting(AppBereich.Kachel::titel).doesNotContain("Arbeit").hasSize(13); // Mit Lern-Timer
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
        // Planung ersetzt Lernen und Produktivität; Lifestyle ist ein Schalter
        assertThat(AppBereiche.gruppen(aus)).containsExactly(NavigationsGruppe.PLANUNG, NavigationsGruppe.ARBEIT, NavigationsGruppe.LEBEN);
        assertThat(AppBereiche.eintraege(NavigationsGruppe.PLANUNG, aus)).as("Lern-Planer braucht Studium").containsExactly(PLANUNG_UEBERSICHT, KALENDER, NOTIZEN, LERN_TIMER, ZIELE);
        assertThat(AppBereiche.sperrgrund(AppBereiche.LERNEN, aus)).contains("Lernen braucht Studium. Schalte zuerst Studium ein.");
        // der gespeicherte Wert von Lernen bleibt an: mit Studium kommt es zurück
        assertThat(AppBereiche.wirksamAn(AppBereiche.LERNEN, AppBereiche.umschalten("STUDIUM", true, aus))).isTrue();
    }

    @Test
    void mindestensEinBereichBleibtAn() {
        // /H: Produktivität und Leben sind hier aus, dann gilt die Regel wie bisher für Studium, Lernen, Arbeit
        assertThat(AppBereiche.sperrgrund(AppBereiche.ARBEIT, Set.of("STUDIUM", "PLANUNG", "LEBEN", "KARRIERE", "ZIELE"))).contains(BereichText.LETZTER);
        assertThat(AppBereiche.sperrgrund(AppBereiche.STUDIUM, Set.of("ARBEIT", "PLANUNG", "LEBEN", "KARRIERE", "ZIELE"))).contains(BereichText.LETZTER);
        assertThat(AppBereiche.sperrgrund(AppBereiche.ARBEIT, Set.of("STUDIUM"))).as("mit Produktivität und Leben ist Arbeit nicht der letzte").isEmpty();
        assertThat(AppBereiche.sperrgrund(AppBereiche.LERNEN, Set.of("ARBEIT"))).isEmpty();
        assertThat(AppBereiche.sperrgrund(AppBereiche.ARBEIT, Set.of())).isEmpty();
        assertThat(AppBereiche.sperrgrund(AppBereiche.KALENDER_FEST, Set.of())).isEmpty();
        assertThatThrownBy(() -> AppBereiche.umschalten("ARBEIT", false, Set.of("STUDIUM", "PLANUNG", "LEBEN", "KARRIERE", "ZIELE"))).hasMessage(BereichText.LETZTER);
        // Einschalten geht auch, wenn es der letzte ist
        assertThat(AppBereiche.umschalten("ARBEIT", true, Set.of("ARBEIT", "LERNEN"))).containsExactly("LERNEN");
        assertThatThrownBy(() -> AppBereiche.umschalten("KALENDER", false, Set.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tippsFolgenSeiteLinksUndRegister() {
        Set<String> arbeitAus = Set.of("ARBEIT");
        for (TippText.Tipp tipp : TippText.ALLE) {
            boolean zeigtArbeit = tipp.teile().stream().anyMatch(t -> t.ziel() != null && t.ziel().istArbeitReiter())
                    || (tipp.seite() != null && (tipp.seite().istArbeitReiter() || tipp.seite() == ARBEIT_UEBERSICHT)); // Auch die Übersicht gehört zu Arbeit
            assertThat(AppBereiche.tippSichtbar(tipp, arbeitAus)).as(tipp.id()).isEqualTo(!zeigtArbeit);
            assertThat(AppBereiche.tippSichtbar(tipp, Set.of())).as(tipp.id()).isTrue();
        }
        assertThat(AppBereiche.tippSichtbar(TippText.nachId("MODUL_MATERIAL").orElseThrow(), Set.of("PLANUNG"))).isFalse();
        assertThat(AppBereiche.tippSichtbar(TippText.nachId("KLAUSUR_BILANZ").orElseThrow(), Set.of("PLANUNG"))).isFalse();
        assertThat(AppBereiche.tippSichtbar(TippText.nachId("ALLE_MENUE").orElseThrow(), Set.of("STUDIUM"))).isTrue();
        // jeder Tipp-Eintrag im Register gibt es wirklich
        AppBereiche.alle().forEach(b -> b.tipps().forEach(id -> assertThat(TippText.nachId(id)).as(id).isPresent()));
    }

    @Test
    void einTestBereichNurImTestErscheintInGruppenKachelnUndSchaltern() throws Exception {
        List<AppBereich> mitTest = new java.util.ArrayList<>(AppBereiche.STANDARD);
        mitTest.add(TEST_LEBEN);
        try (AutoCloseable zurueck = AppBereiche.fuerTest(mitTest)) {
            // Ohne Produktivität
            assertThat(AppBereiche.gruppen()).containsExactly(NavigationsGruppe.STUDIUM, NavigationsGruppe.PLANUNG, NavigationsGruppe.ARBEIT,
                    NavigationsGruppe.LEBEN, new NavigationsGruppe("Reserve"));
            assertThat(NavigationsModell.gruppen()).hasSize(5);
            assertThat(AppBereiche.abschaltbare()).extracting(AppBereich::name).endsWith("Reserve");
            assertThat(AppBereiche.kacheln()).extracting(AppBereich.Kachel::titel).contains("Reserve"); // Platz nach KACHEL_REIHENFOLGE (Ziel Prognose)
            assertThat(new NavigationsGruppe("Reserve").eintraege()).containsExactly(PROGNOSE);
            AppBereiche.ausSetzen(Set.of("RESERVE"));
            assertThat(AppBereiche.gruppen()).doesNotContain(new NavigationsGruppe("Reserve"));
        }
        assertThat(AppBereiche.alle()).isEqualTo(AppBereiche.STANDARD);
        assertThat(AppBereiche.aus()).isEmpty();
    }

    /** Alte Profile ohne Zeile BEREICH_PLANUNG: aus nur, wenn Lernen UND Produktivität gespeichert aus waren. */
    @Test
    void planungFolgtDenFrueherenSchaltern() {
        java.util.Map<String, String> gespeichert = new java.util.HashMap<>();
        java.util.function.Function<String, java.util.Optional<String>> lesen = k -> java.util.Optional.ofNullable(gespeichert.get(k));
        assertThat(AppBereiche.gespeichertAus("PLANUNG", lesen)).isFalse();
        gespeichert.put("LERNEN", "0");
        assertThat(AppBereiche.gespeichertAus("PLANUNG", lesen)).as("einer der alten an").isFalse();
        gespeichert.put("PRODUKTIVITAET", "0");
        assertThat(AppBereiche.gespeichertAus("PLANUNG", lesen)).as("beide alten aus").isTrue();
        gespeichert.put("PLANUNG", "1");
        assertThat(AppBereiche.gespeichertAus("PLANUNG", lesen)).as("eigene Zeile gewinnt").isFalse();
        assertThat(AppBereiche.gespeichertAus("ARBEIT", lesen)).isFalse();
    }

    @Test
    void derZustandDesProfilsGiltFuerDieNavigation() {
        AppBereiche.ausSetzen(Set.of("ARBEIT"));
        assertThat(NavigationsModell.wechselt(MENUE, ARBEIT_EINSAETZE)).isFalse();
        assertThat(NavigationsModell.oeffnetNeu(ARBEIT_EINSAETZE, ARBEIT_EINSAETZE)).isFalse();
        assertThat(NavigationsModell.wechselt(MENUE, KALENDER)).isTrue();
        // Ohne Produktivität
        assertThat(LeistenListe.values()).containsExactly(LeistenListe.STUDIUM, LeistenListe.PLANUNG,
                LeistenListe.von(NavigationsGruppe.LEBEN), LeistenListe.von(NavigationsGruppe.ARBEIT), LeistenListe.PROFIL); // Arbeit bleibt mit Karriere
        AppBereiche.ausSetzen(Set.of());
        assertThat(NavigationsModell.wechselt(MENUE, ARBEIT_EINSAETZE)).isTrue();
    }

    /** Der Klick auf eine Gruppe führt zu ihrer Übersicht; ohne Übersicht zum ersten Eintrag. */
    @Test
    void dieGruppeFuehrtZurUebersichtOderZumErstenEintrag() {
        assertThat(NavigationsGruppe.STUDIUM.uebersicht()).contains(STUDIUM_UEBERSICHT);
        assertThat(NavigationsGruppe.PLANUNG.uebersicht()).contains(PLANUNG_UEBERSICHT);
        assertThat(NavigationsGruppe.ARBEIT.uebersicht()).contains(ARBEIT_UEBERSICHT);
        assertThat(NavigationsGruppe.LEBEN.uebersicht()).contains(LIFESTYLE);
        // nur Karriere an: die Gruppe Arbeit hat nur noch die Bewerbungen, dorthin führt der Klick
        Set<String> nurKarriere = Set.of("STUDIUM", "PLANUNG", "ARBEIT", "LEBEN", "ZIELE");
        assertThat(AppBereiche.eintraege(NavigationsGruppe.ARBEIT, nurKarriere)).containsExactly(BEWERBUNGEN);
        // der nächste Schritt gehört nur in die Übersicht der Gruppe seiner Seite
        NaechsterSchritt.Schritt frist = new NaechsterSchritt.Schritt("Frist morgen", BEWERBUNGEN);
        assertThat(frist.gehoertZu(NavigationsGruppe.ARBEIT)).isTrue();
        assertThat(frist.gehoertZu(NavigationsGruppe.STUDIUM)).isFalse();
        assertThat(new NaechsterSchritt.Schritt("Alles erledigt", null).gehoertZu(NavigationsGruppe.ARBEIT)).isFalse();
    }
}
