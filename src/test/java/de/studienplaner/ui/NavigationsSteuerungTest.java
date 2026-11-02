package de.studienplaner.ui;

import de.studienplaner.service.Navigationsziel;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Der eine Wechselweg: Schutz vor dem Wechsel, aktuelle Seite tut nichts, bei Arbeit wechselt nur der Reiter. */
class NavigationsSteuerungTest {

    private boolean darf = true;
    private final List<String> protokoll = new ArrayList<>();
    private final NavigationsSteuerung nav = new NavigationsSteuerung(() -> darf, z -> protokoll.add("reiter " + z));

    private void seite(Navigationsziel ziel) {
        nav.registrieren(ziel, () -> nav.seiteZeigen(ziel, () -> protokoll.add("zeige " + ziel)));
    }

    @Test
    void einWechselZeigtDieSeiteUndMerktDenOrt() {
        seite(Navigationsziel.MODULE);

        assertThat(nav.geheZu(Navigationsziel.MODULE)).isTrue();

        assertThat(protokoll).containsExactly("zeige MODULE");
        assertThat(nav.aktuell()).isEqualTo(Navigationsziel.MODULE);
    }

    @Test
    void einKlickAufDieAktuelleSeiteTutNichts() {
        seite(Navigationsziel.MODULE);
        nav.geheZu(Navigationsziel.MODULE);
        protokoll.clear();

        assertThat(nav.geheZu(Navigationsziel.MODULE)).isFalse();

        assertThat(protokoll).isEmpty();
    }

    @Test
    void ungebauteSeitenUndFehlendeZieleTunNichts() {
        seite(Navigationsziel.SEMESTERPLANER);

        assertThat(nav.geheZu(Navigationsziel.SEMESTERPLANER)).isFalse();
        assertThat(nav.geheZu(Navigationsziel.PLANER)).isFalse(); // nicht registriert
        assertThat(nav.geheZu(null)).isFalse();
        assertThat(protokoll).isEmpty();
    }

    @Test
    void ohneErlaubnisDerAktuellenSeiteBleibtDerNutzer() {
        seite(Navigationsziel.MODULE);
        seite(Navigationsziel.PLANER);
        nav.geheZu(Navigationsziel.MODULE);
        protokoll.clear();

        darf = false; // der Dialog "Änderungen speichern?" wurde mit "Abbrechen" beantwortet
        nav.geheZu(Navigationsziel.PLANER);

        assertThat(protokoll).isEmpty();
        assertThat(nav.aktuell()).isEqualTo(Navigationsziel.MODULE);

        darf = true; // "Speichern" oder "Verwerfen"
        nav.geheZu(Navigationsziel.PLANER);
        assertThat(nav.aktuell()).isEqualTo(Navigationsziel.PLANER);
    }

    @Test
    void beiArbeitWechseltNurDerReiterOhneNeuesLaden() {
        seite(Navigationsziel.ARBEIT_EINSAETZE);
        seite(Navigationsziel.ARBEIT_STUNDENKONTO);
        nav.geheZu(Navigationsziel.ARBEIT_EINSAETZE);
        protokoll.clear();

        nav.geheZu(Navigationsziel.ARBEIT_STUNDENKONTO);

        assertThat(protokoll).containsExactly("reiter ARBEIT_STUNDENKONTO");
        // Die Seite meldet den Reiterwechsel zurück (erst dann gilt der neue Ort).
        nav.setzeAktuell(Navigationsziel.ARBEIT_STUNDENKONTO);
        assertThat(nav.geheZu(Navigationsziel.ARBEIT_STUNDENKONTO)).isFalse();
    }

    @Test
    void vonAnderenSeitenAufArbeitWirdDieSeiteNeuGebaut() {
        seite(Navigationsziel.MODULE);
        seite(Navigationsziel.ARBEIT_JOBPROFILE);
        nav.geheZu(Navigationsziel.MODULE);
        protokoll.clear();

        nav.geheZu(Navigationsziel.ARBEIT_JOBPROFILE);

        assertThat(protokoll).containsExactly("zeige ARBEIT_JOBPROFILE");
    }

    @Test
    void dieProfilauswahlHatKeinenOrt() {
        seite(Navigationsziel.MENUE);
        nav.setzeAktuell(null);
        assertThat(nav.aktuell()).isNull();
        assertThat(nav.geheZu(Navigationsziel.MENUE)).isTrue();
    }

    @Test
    void derKontextGehtAnDieSeiteUndOhneKontextIstErNull() {
        List<Object> kontexte = new ArrayList<>();
        nav.registrierenMitKontext(Navigationsziel.PLANER, k -> {
            kontexte.add(k);
            nav.seiteZeigen(Navigationsziel.PLANER, () -> { });
        });
        nav.registrieren(Navigationsziel.OPTIONEN, () -> nav.seiteZeigen(Navigationsziel.OPTIONEN, () -> { }));

        assertThat(nav.geheZu(Navigationsziel.PLANER, "3")).isTrue();
        assertThat(nav.geheZu(Navigationsziel.OPTIONEN, "Lern-Planer")).as("Seite ohne Kontext: wird einfach gezeigt").isTrue();
        assertThat(nav.geheZu(Navigationsziel.PLANER)).isTrue();

        assertThat(kontexte).containsExactly("3", null);
    }
}
