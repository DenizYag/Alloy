package de.studienplaner.service;

import de.studienplaner.service.NavigationsModell.Eintragszustand;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class NavigationsModellTest {

    @Test
    void esGibtDreiGruppenMitHoechstensSiebenEintraegen() {
        assertThat(NavigationsModell.gruppen()).containsExactly(NavigationsGruppe.STUDIUM, NavigationsGruppe.PLANUNG,
                NavigationsGruppe.ARBEIT);
        for (NavigationsGruppe gruppe : NavigationsGruppe.values()) {
            assertThat(gruppe.eintraege()).as(gruppe.getTitel()).isNotEmpty().hasSizeLessThanOrEqualTo(7);
        }
    }

    @Test
    void dieGruppenHabenDieEintraegeDesPlans() {
        assertThat(NavigationsGruppe.STUDIUM.eintraege()).containsExactly(Navigationsziel.MODULBEREICHE,
                Navigationsziel.MODULE, Navigationsziel.KLAUSUREN, Navigationsziel.PROGNOSE);
        assertThat(NavigationsGruppe.PLANUNG.eintraege()).containsExactly(Navigationsziel.PLANER, Navigationsziel.KALENDER,
                Navigationsziel.LERNPLANER, Navigationsziel.SEMESTERPLANER);
        assertThat(NavigationsGruppe.ARBEIT.eintraege()).containsExactly(Navigationsziel.ARBEIT_EINSAETZE,
                Navigationsziel.ARBEIT_JOBPROFILE, Navigationsziel.ARBEIT_STUNDENKONTO);
        assertThat(Arrays.stream(NavigationsGruppe.values()).map(NavigationsGruppe::getTitel))
                .containsExactly("Studium", "Planung", "Arbeit");
    }

    @Test
    void keinZielStehtInZweiListenUndMenueOptionenProfilHabenKeineGruppe() {
        long inListen = Arrays.stream(NavigationsGruppe.values()).mapToLong(g -> g.eintraege().size()).sum();
        assertThat(inListen).isEqualTo(Arrays.stream(Navigationsziel.values()).filter(z -> z.getGruppe() != null).count());
        assertThat(Navigationsziel.MENUE.getGruppe()).isNull();
        assertThat(Navigationsziel.OPTIONEN.getGruppe()).isNull();
        assertThat(Navigationsziel.PROFIL_BEARBEITEN.getGruppe()).isNull();
    }

    @Test
    void nurLernplanerUndSemesterplanerSindNochNichtGebaut() {
        assertThat(Arrays.stream(Navigationsziel.values()).filter(z -> !z.istGebaut()))
                .containsExactly(Navigationsziel.LERNPLANER, Navigationsziel.SEMESTERPLANER);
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
        assertThat(NavigationsModell.zustand(Navigationsziel.LERNPLANER, Navigationsziel.MODULE))
                .isEqualTo(Eintragszustand.GESPERRT);
        assertThat(NavigationsModell.zustand(Navigationsziel.LERNPLANER, Navigationsziel.LERNPLANER))
                .isEqualTo(Eintragszustand.GESPERRT); // eine ungebaute Seite ist nie "aktuell"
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
        assertThat(NavigationsModell.wechselt(Navigationsziel.MODULE, Navigationsziel.LERNPLANER)).isFalse();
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
        assertThat(NavigationText.tooltip(Navigationsziel.LERNPLANER, Navigationsziel.MODULE)).isEqualTo("Bald verfügbar");
        assertThat(NavigationText.tooltip(Navigationsziel.MODULE, Navigationsziel.MODULE)).isEqualTo(NavigationText.AKTUELL);
        assertThat(NavigationText.tooltip(Navigationsziel.PLANER, Navigationsziel.MODULE)).isNull();
        for (String text : new String[] {NavigationText.MENUE, NavigationText.MENUE_TOOLTIP, NavigationText.BALD_VERFUEGBAR,
                NavigationText.AKTUELL, NavigationText.AKTUELL_ZEICHEN}) {
            assertThat(text).doesNotContain("…").doesNotContain("...");
        }
        for (Navigationsziel ziel : Navigationsziel.values()) {
            assertThat(ziel.getTitel()).isNotBlank().doesNotContain("…");
        }
    }
}
