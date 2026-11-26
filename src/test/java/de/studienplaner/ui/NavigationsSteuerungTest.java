package de.studienplaner.ui;

import de.studienplaner.service.Navigationsziel;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Der eine Wechselweg: Schutz vor dem Wechsel, die aktuelle Seite öffnet neu, bei Arbeit wechselt auf einen anderen Reiter nur der Reiter. */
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

    /** Runde 11 (offen A4): Scheitert der Aufbau einer Seite, wird das gemeldet; der Nutzer bleibt, wo er war. */
    @Test
    void einFehlerBeimAufbauDerSeiteWirdGemeldetUndDerOrtBleibt() {
        seite(Navigationsziel.MENUE);
        nav.geheZu(Navigationsziel.MENUE);
        nav.registrieren(Navigationsziel.MODULE, () -> {
            throw new IllegalStateException("Aufbau gescheitert");
        });
        nav.aufbauFehlerSetzen((ziel, fehler) -> protokoll.add("fehler " + ziel + " " + fehler.getClass().getSimpleName()));
        protokoll.clear();

        assertThat(nav.geheZu(Navigationsziel.MODULE)).isFalse();

        assertThat(protokoll).containsExactly("fehler MODULE IllegalStateException");
        assertThat(nav.aktuell()).isEqualTo(Navigationsziel.MENUE);
    }

    @Test
    void einKlickAufDieAktuelleSeiteOeffnetSieNeu() {
        seite(Navigationsziel.MODULE);
        nav.geheZu(Navigationsziel.MODULE);
        protokoll.clear();

        assertThat(nav.geheZu(Navigationsziel.MODULE)).isTrue();

        assertThat(protokoll).containsExactly("zeige MODULE");
        assertThat(nav.aktuell()).isEqualTo(Navigationsziel.MODULE);
    }

    @Test
    void dasNeuOeffnenFragtErstUndBeiAbbruchBleibtDieSeiteUnveraendert() {
        seite(Navigationsziel.MODULE);
        nav.geheZu(Navigationsziel.MODULE);
        protokoll.clear();

        darf = false; // "Zurück" im Dialog
        nav.geheZu(Navigationsziel.MODULE);
        assertThat(protokoll).isEmpty();
        assertThat(nav.aktuell()).isEqualTo(Navigationsziel.MODULE);

        darf = true; // "Speichern" oder "Nicht speichern"
        nav.geheZu(Navigationsziel.MODULE);
        assertThat(protokoll).containsExactly("zeige MODULE");
    }

    @Test
    void ungebauteSeitenUndFehlendeZieleTunNichts() {
        // Block F: Der Semester-Planer war die letzte ungebaute Seite; es bleibt die Prüfung der fehlenden Ziele.
        seite(Navigationsziel.SEMESTERPLANER);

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
        protokoll.clear();
        assertThat(nav.geheZu(Navigationsziel.ARBEIT_STUNDENKONTO)).as("derselbe Reiter: die Seite öffnet neu").isTrue();
        assertThat(protokoll).containsExactly("zeige ARBEIT_STUNDENKONTO");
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
