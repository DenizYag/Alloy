package de.studienplaner.service;

import de.studienplaner.service.NavigationsModell.Eintragszustand;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class NavigationsModellTest {

    @Test
    void esGibtDreiGruppenMitHoechstensSiebenEintraegen() {
        // Block G/H: dazu Produktivität und Leben
        // Runde 10 (Anforderung geändert): Planung ersetzt Lernen und Produktivität; Lifestyle ist ein Schalter
        assertThat(NavigationsModell.gruppen()).containsExactly(NavigationsGruppe.STUDIUM, NavigationsGruppe.PLANUNG,
                NavigationsGruppe.ARBEIT, NavigationsGruppe.LEBEN);
        for (NavigationsGruppe gruppe : NavigationsGruppe.values()) {
            assertThat(gruppe.eintraege()).as(gruppe.getTitel()).isNotEmpty().hasSizeLessThanOrEqualTo(8); // Runde 15b: die Übersicht steht mit in der Liste
        }
    }

    @Test
    void dieGruppenHabenDieEintraegeDesPlans() {
        // Block E (E1): Der Klausur-Planer und der Semester-Planer gehören zu Studium; Planung teilen sich Kalender (fest) und Lernen.
        // Runde 9 (Anforderung geändert): zuerst die neue Seite „Studiengang“
        // Runde 10 (Anforderung geändert): keine Seite „Studiengang“ mehr, die Zahlen stehen in Stammdaten › Studium
        // Runde 13 (P4): Klausur- und Semester-Planer stehen in der Gruppe „Planung“ (Ein/Aus bleibt bei Studium)
        assertThat(NavigationsGruppe.STUDIUM.eintraege()).containsExactly(Navigationsziel.STUDIUM_UEBERSICHT, Navigationsziel.MODULBEREICHE,
                Navigationsziel.MODULE, Navigationsziel.KLAUSUREN, Navigationsziel.PROGNOSE);
        // Runde 10 (Anforderung geändert): Planung ersetzt Lernen und Produktivität; Lifestyle ist ein Schalter
        assertThat(NavigationsGruppe.PLANUNG.eintraege()).containsExactly(Navigationsziel.PLANUNG_UEBERSICHT, Navigationsziel.KALENDER, Navigationsziel.SEMESTERPLANER,
                Navigationsziel.PLANER, Navigationsziel.LERNPLANER, Navigationsziel.NOTIZEN, Navigationsziel.LERN_TIMER, Navigationsziel.ZIELE);
        assertThat(NavigationsGruppe.ARBEIT.eintraege()).containsExactly(Navigationsziel.ARBEIT_UEBERSICHT, Navigationsziel.ARBEIT_EINSAETZE,
                Navigationsziel.ARBEIT_JOBPROFILE, Navigationsziel.ARBEIT_STUNDENKONTO, Navigationsziel.BEWERBUNGEN); // Runde 15b: Übersicht zuerst, kein Lebenslauf
        assertThat(NavigationsGruppe.values().stream().map(NavigationsGruppe::getTitel))
                .containsExactly("Studium", "Planung", "Arbeit", "Lifestyle"); // Block G, H; „Leben“ heißt seit 17.11.2026 Lifestyle
    }

    @Test
    void keinZielStehtInZweiListenUndMenueOptionenProfilHabenKeineGruppe() {
        long inListen = NavigationsGruppe.values().stream().mapToLong(g -> g.eintraege().size()).sum();
        assertThat(inListen).isEqualTo(Arrays.stream(Navigationsziel.values()).filter(z -> z.getGruppe() != null).count());
        assertThat(Navigationsziel.MENUE.getGruppe()).isNull();
        assertThat(Navigationsziel.OPTIONEN.getGruppe()).isNull();
        assertThat(Navigationsziel.PROFIL_BEARBEITEN.getGruppe()).isNull();
    }

    @Test
    void seitBlockFIstJedeSeiteGebaut() {
        // Block F: Der Semester-Planer war die letzte ungebaute Seite ("Bald verfügbar"); jetzt gibt es keine mehr.
        assertThat(Arrays.stream(Navigationsziel.values()).filter(z -> !z.istGebaut())).isEmpty();
    }

    @Test
    void dieAktiveGruppeFolgtDemAktuellenZiel() {
        assertThat(NavigationsModell.aktiveGruppe(Navigationsziel.MODULE)).isEqualTo(NavigationsGruppe.STUDIUM);
        assertThat(NavigationsModell.aktiveGruppe(Navigationsziel.KALENDER)).isEqualTo(NavigationsGruppe.PLANUNG);
        assertThat(NavigationsModell.aktiveGruppe(Navigationsziel.ARBEIT_STUNDENKONTO)).isEqualTo(NavigationsGruppe.ARBEIT);
        // Menü, Optionen, Profil bearbeiten und die Profilauswahl (null): keine Gruppe unterstrichen.
        assertThat(NavigationsModell.aktiveGruppe(Navigationsziel.MENUE)).isNull();
        assertThat(NavigationsModell.aktiveGruppe(Navigationsziel.OPTIONEN)).isNull();
        assertThat(NavigationsModell.aktiveGruppe(Navigationsziel.PROFIL_BEARBEITEN)).isNull();
        assertThat(NavigationsModell.aktiveGruppe(null)).isNull();
    }

    @Test
    void aufDemMenuStehenKeineGruppen() {
        assertThat(NavigationsModell.zeigtGruppen(Navigationsziel.MENUE)).isFalse();
        for (Navigationsziel ziel : Navigationsziel.values()) {
            if (ziel != Navigationsziel.MENUE) {
                assertThat(NavigationsModell.zeigtGruppen(ziel)).as(ziel.name()).isTrue();
            }
        }
    }

    @Test
    void dieAktuelleSeiteIstMarkiertUngebauteSindGesperrt() {
        assertThat(NavigationsModell.zustand(Navigationsziel.MODULE, Navigationsziel.MODULE)).isEqualTo(Eintragszustand.AKTUELL);
        assertThat(NavigationsModell.zustand(Navigationsziel.PLANER, Navigationsziel.MODULE)).isEqualTo(Eintragszustand.KLICKBAR);
        // Block F: der Semester-Planer ist gebaut, also klickbar bzw. aktuell wie jede Seite
        assertThat(NavigationsModell.zustand(Navigationsziel.SEMESTERPLANER, Navigationsziel.MODULE))
                .isEqualTo(Eintragszustand.KLICKBAR);
        assertThat(NavigationsModell.zustand(Navigationsziel.SEMESTERPLANER, Navigationsziel.SEMESTERPLANER))
                .isEqualTo(Eintragszustand.AKTUELL);
    }

    @Test
    void keinEintragWirdAktuellWennManAufMenuOptionenOderProfilIst() {
        for (Navigationsziel ort : new Navigationsziel[] {Navigationsziel.MENUE, Navigationsziel.OPTIONEN,
                Navigationsziel.PROFIL_BEARBEITEN}) {
            for (NavigationsGruppe gruppe : NavigationsGruppe.values()) {
                gruppe.eintraege().forEach(e -> assertThat(NavigationsModell.zustand(e, ort))
                        .isNotEqualTo(Eintragszustand.AKTUELL));
            }
        }
    }

    @Test
    void einKlickWechseltNurAufEineAndereGebauteSeite() {
        assertThat(NavigationsModell.wechselt(Navigationsziel.MODULE, Navigationsziel.PLANER)).isTrue();
        assertThat(NavigationsModell.wechselt(Navigationsziel.MENUE, Navigationsziel.KALENDER)).isTrue();
        assertThat(NavigationsModell.wechselt(null, Navigationsziel.KALENDER)).isTrue();
        assertThat(NavigationsModell.wechselt(Navigationsziel.MODULE, Navigationsziel.MODULE)).isFalse();
        assertThat(NavigationsModell.wechselt(Navigationsziel.MODULE, Navigationsziel.SEMESTERPLANER)).isTrue(); // Block F: gebaut
        assertThat(NavigationsModell.wechselt(Navigationsziel.MODULE, null)).isFalse();
    }

    @Test
    void beiArbeitWechseltNurDerReiterNichtDieSeite() {
        assertThat(NavigationsModell.nurReiterWechsel(Navigationsziel.ARBEIT_EINSAETZE, Navigationsziel.ARBEIT_STUNDENKONTO))
                .isTrue();
        assertThat(NavigationsModell.nurReiterWechsel(Navigationsziel.ARBEIT_EINSAETZE, Navigationsziel.ARBEIT_EINSAETZE))
                .isFalse();
        assertThat(NavigationsModell.nurReiterWechsel(Navigationsziel.MODULE, Navigationsziel.ARBEIT_JOBPROFILE)).isFalse();
        assertThat(NavigationsModell.nurReiterWechsel(null, Navigationsziel.ARBEIT_JOBPROFILE)).isFalse();
        assertThat(Navigationsziel.ARBEIT_JOBPROFILE.istArbeitReiter()).isTrue();
        assertThat(Navigationsziel.PROGNOSE.istArbeitReiter()).isFalse(); // die Prognose-Reiter stehen nicht in der Liste
    }

    @Test
    void textenFehlenAuslassungspunkteUndTooltipsFolgenDemZustand() {
        assertThat(NavigationText.MENUE).isEqualTo("Menü");
        assertThat(NavigationText.tooltip(Navigationsziel.SEMESTERPLANER, Navigationsziel.MODULE)).isNull(); // Block F: gebaut
        assertThat(NavigationText.tooltip(Navigationsziel.MODULE, Navigationsziel.MODULE)).isEqualTo(NavigationText.AKTUELL);
        assertThat(NavigationText.tooltip(Navigationsziel.PLANER, Navigationsziel.MODULE)).isNull();
        for (String text : new String[] {NavigationText.MENUE, NavigationText.MENUE_TOOLTIP, NavigationText.BALD_VERFUEGBAR,
                NavigationText.AKTUELL, NavigationText.BALD_KURZ}) {
            assertThat(text).doesNotContain("…").doesNotContain("...");
        }
        for (Navigationsziel ziel : Navigationsziel.values()) {
            assertThat(ziel.getTitel()).isNotBlank().doesNotContain("…");
        }
    }
}
