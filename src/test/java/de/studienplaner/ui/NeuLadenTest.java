package de.studienplaner.ui;

import de.studienplaner.service.EntwurfText;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.ui.FormularAuswahl.Antwort;
import javafx.application.Platform;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ein Klick auf die aktuelle Seite öffnet sie neu, und davor gilt die Verlassen-Regel (Option "Automatisch zwischenspeichern"):
 * keine Änderung: sofort neu; Option an: still speichern (grüne Meldung); Option aus: Frage; Import-Vorschau: fragt immer; Zurück:
 * die Seite bleibt unverändert. Je Seite derselbe Weg über {@link NavigationsSteuerung#geheZu} (Lern-Planer, Profil bearbeiten,
 * Klausurübersicht, Import mit Entwurf, Kalender). Die echten Seiten haben ihre Regel in den eigenen Tests; hier zählt der zentrale Weg.
 */
@Tag("ui")
class NeuLadenTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    /** Die fünf Seiten; der Import fragt immer (sein "Speichern" startet den Import, ist kein Zwischenspeichern). */
    private enum Seite {
        LERN_PLANER(Navigationsziel.LERNPLANER, false),
        PROFIL_BEARBEITEN(Navigationsziel.PROFIL_BEARBEITEN, false),
        KLAUSUR_UEBERSICHT(Navigationsziel.KLAUSUREN, false),
        IMPORT_MIT_ENTWURF(Navigationsziel.OPTIONEN, true),
        KALENDER(Navigationsziel.KALENDER, false);

        final Navigationsziel ziel;
        final boolean immerFragen;

        Seite(Navigationsziel ziel, boolean immerFragen) {
            this.ziel = ziel;
            this.immerFragen = immerFragen;
        }
    }

    private final AtomicInteger gefragt = new AtomicInteger();
    private final AtomicInteger gespeichert = new AtomicInteger();
    private final AtomicInteger verworfen = new AtomicInteger();
    private final List<String> neuGeoeffnet = new ArrayList<>();

    @AfterEach
    void aufraeumen() throws Exception {
        AutoSpeichern.an = () -> false;
        imFx(FormularAuswahl::waechterZuruecksetzen);
    }

    /** Eine Steuerung, deren aktuelle Seite sich wie {@code seite} verhält (Änderungen, Antwort der Frage). */
    private NavigationsSteuerung steuerung(Seite seite, boolean aenderungen, Antwort antwort, boolean speichernGelingt) {
        NavigationsSteuerung[] nav = new NavigationsSteuerung[1];
        nav[0] = new NavigationsSteuerung(() -> FormularAuswahl.pruefen(aenderungen, seite.immerFragen, () -> {
            gefragt.incrementAndGet();
            return antwort;
        }, () -> {
            gespeichert.incrementAndGet();
            return speichernGelingt;
        }, verworfen::incrementAndGet, () -> true).weiter(), z -> { });
        nav[0].registrieren(seite.ziel, () -> nav[0].seiteZeigen(seite.ziel, () -> neuGeoeffnet.add(seite.name())));
        nav[0].setzeAktuell(seite.ziel);
        return nav[0];
    }

    private static void geheZu(NavigationsSteuerung nav, Navigationsziel ziel) throws Exception {
        imFx(() -> {
            FormularAuswahl.waechterZuruecksetzen();
            nav.geheZu(ziel);
        });
    }

    @Test
    void ohneAenderungOeffnetDieSeiteSofortNeuUndNieEineFrage() throws Exception {
        for (Seite seite : Seite.values()) {
            for (boolean optionAn : new boolean[] {true, false}) {
                AutoSpeichern.an = () -> optionAn;
                neuGeoeffnet.clear();
                geheZu(steuerung(seite, false, Antwort.ABBRECHEN, true), seite.ziel);
                assertThat(neuGeoeffnet).as(seite + " Option " + optionAn).containsExactly(seite.name());
            }
        }
        assertThat(gefragt.get()).isZero();
        assertThat(gespeichert.get()).isZero();
    }

    @Test
    void optionAnSpeichertStillUndMeldetGruenAusserDerImportFragtImmer() throws Exception {
        AutoSpeichern.an = () -> true;
        for (Seite seite : Seite.values()) {
            gefragt.set(0);
            gespeichert.set(0);
            neuGeoeffnet.clear();
            geheZu(steuerung(seite, true, Antwort.VERWERFEN, true), seite.ziel);
            if (seite.immerFragen) {
                assertThat(gefragt.get()).as(seite.name()).isEqualTo(1);
                assertThat(gespeichert.get()).as(seite.name()).isZero();
            } else {
                assertThat(gefragt.get()).as(seite.name()).isZero();
                assertThat(gespeichert.get()).as(seite.name()).isEqualTo(1);
                assertThat(Statusband.letzterText()).as(seite.name()).isEqualTo(EntwurfText.AUTO_GESPEICHERT);
            }
            assertThat(neuGeoeffnet).as(seite.name()).containsExactly(seite.name());
        }
    }

    @Test
    void optionAusFragtUndJedeAntwortWirktWieBeimNormalenWechsel() throws Exception {
        AutoSpeichern.an = () -> false;
        for (Seite seite : Seite.values()) {
            neuGeoeffnet.clear();
            gefragt.set(0);
            gespeichert.set(0);
            verworfen.set(0);

            NavigationsSteuerung zurueck = steuerung(seite, true, Antwort.ABBRECHEN, true);
            geheZu(zurueck, seite.ziel);
            assertThat(gefragt.get()).as(seite.name()).isEqualTo(1);
            assertThat(neuGeoeffnet).as(seite.name() + " Zurück: die Seite bleibt unverändert").isEmpty();
            assertThat(zurueck.aktuell()).isEqualTo(seite.ziel);
            assertThat(gespeichert.get() + verworfen.get()).as(seite.name()).isZero();

            geheZu(steuerung(seite, true, Antwort.SPEICHERN, true), seite.ziel);
            assertThat(gespeichert.get()).as(seite.name()).isEqualTo(1);
            assertThat(neuGeoeffnet).as(seite.name()).containsExactly(seite.name());

            neuGeoeffnet.clear();
            geheZu(steuerung(seite, true, Antwort.VERWERFEN, true), seite.ziel);
            assertThat(verworfen.get()).as(seite.name()).isEqualTo(1);
            assertThat(neuGeoeffnet).as(seite.name()).containsExactly(seite.name());
        }
    }

    @Test
    void scheitertDasSpeichernBleibtDieSeiteUndNichtsGehtVerloren() throws Exception {
        for (boolean optionAn : new boolean[] {true, false}) {
            AutoSpeichern.an = () -> optionAn;
            for (Seite seite : Seite.values()) {
                neuGeoeffnet.clear();
                NavigationsSteuerung nav = steuerung(seite, true, Antwort.SPEICHERN, false);
                geheZu(nav, seite.ziel);
                assertThat(neuGeoeffnet).as(seite + " Option " + optionAn).isEmpty();
                assertThat(nav.aktuell()).isEqualTo(seite.ziel);
            }
        }
    }
}
