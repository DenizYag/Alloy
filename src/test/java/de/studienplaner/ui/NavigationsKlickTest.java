package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.LeistenListe;
import de.studienplaner.service.Navigationsziel;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Ein Klick öffnet die Liste und hält sie offen (pinnt), auch wenn die Maus Leiste und Liste verlässt. Mit echtem Takt des Toolkits. */
@org.junit.jupiter.api.Tag("ui")
class NavigationsKlickTest {

    private static final boolean TOOLKIT = toolkitStarten();

    private static boolean toolkitStarten() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
            return true;
        } catch (IllegalStateException schonGestartet) {
            return true;
        } catch (Throwable keinToolkit) {
            return false;
        }
    }

    private static void imFx(Runnable aktion) throws InterruptedException {
        Throwable[] fehler = {null};
        CountDownLatch fertig = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                aktion.run();
            } catch (Throwable t) {
                fehler[0] = t;
            } finally {
                fertig.countDown();
            }
        });
        assertThat(fertig.await(120, TimeUnit.SECONDS)).isTrue();
        if (fehler[0] != null) {
            throw new AssertionError(fehler[0]);
        }
    }

    private static Navigationsleiste aufbauen() throws InterruptedException {
        Navigationsleiste[] leiste = new Navigationsleiste[1];
        imFx(() -> {
            leiste[0] = new Navigationsleiste(k -> { }, () -> { }, () -> { }, () -> { });
            BorderPane wurzel = new BorderPane();
            wurzel.setTop(leiste[0]);
            StackPane stapel = new StackPane(wurzel, leiste[0].overlay());
            Scene szene = new Scene(stapel, 1280, 820);
            szene.getStylesheets().add(NavigationsKlickTest.class.getResource("/studienplaner.css").toExternalForm());
            leiste[0].anzeigen(new Studiengang("Mein Profil", 180, 6), Navigationsziel.MODULE);
            stapel.applyCss();
            stapel.layout();
        });
        return leiste[0];
    }

    private static boolean warteBis(BooleanSupplierImFx bedingung) throws InterruptedException {
        boolean[] erfuellt = {false};
        for (int versuch = 0; versuch < 60 && !erfuellt[0]; versuch++) {
            Thread.sleep(50);
            imFx(() -> erfuellt[0] = bedingung.getAsBoolean());
        }
        return erfuellt[0];
    }

    private interface BooleanSupplierImFx extends BooleanSupplier {
    }

    private static void maus(Navigationsleiste leiste, LeistenListe art, boolean darauf) throws InterruptedException {
        imFx(() -> {
            if (darauf) {
                leiste.knopf(art).getOnMouseEntered().handle(null);
            } else {
                leiste.getOnMouseExited().handle(null);
            }
        });
    }

    @Test
    void einKlickAufDieDurchHoverGeoeffneteListeHaeltSieOffenAuchBeimVerlassen() throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        Navigationsleiste leiste = aufbauen();
        maus(leiste, LeistenListe.STUDIUM, true);
        assertThat(warteBis(() -> leiste.offeneListe() == LeistenListe.STUDIUM)).as("Hover öffnet").isTrue();

        imFx(() -> leiste.umschalten(LeistenListe.STUDIUM)); // Klick: pinnt, schließt nicht
        assertThat(leiste.offeneListe()).isEqualTo(LeistenListe.STUDIUM);

        maus(leiste, LeistenListe.STUDIUM, false); // Maus verlässt die Leiste
        Thread.sleep(600); // länger als die 250 ms des Schließens
        imFx(() -> assertThat(leiste.offeneListe()).as("gepinnt: bleibt offen").isEqualTo(LeistenListe.STUDIUM));

        imFx(() -> leiste.umschalten(LeistenListe.STUDIUM)); // zweiter Klick schließt
        assertThat(warteBis(() -> leiste.offeneListe() == null)).as("zweiter Klick schließt").isTrue();
    }

    @Test
    void einKlickBeiGeschlossenerListeOeffnetUndPinntSie() throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        Navigationsleiste leiste = aufbauen();

        imFx(() -> leiste.umschalten(LeistenListe.PLANUNG));
        assertThat(leiste.offeneListe()).isEqualTo(LeistenListe.PLANUNG);
        maus(leiste, LeistenListe.PLANUNG, false);
        Thread.sleep(600);
        imFx(() -> assertThat(leiste.offeneListe()).isEqualTo(LeistenListe.PLANUNG));
    }

    @Test
    void einKlickAufEinenAnderenKnopfWechseltUndPinntDieNeueListe() throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        Navigationsleiste leiste = aufbauen();
        imFx(() -> leiste.umschalten(LeistenListe.STUDIUM));

        imFx(() -> leiste.umschalten(LeistenListe.ARBEIT));

        assertThat(leiste.offeneListe()).isEqualTo(LeistenListe.ARBEIT);
        maus(leiste, LeistenListe.ARBEIT, false);
        Thread.sleep(600);
        imFx(() -> assertThat(leiste.offeneListe()).isEqualTo(LeistenListe.ARBEIT));
    }

    @Test
    void daruebersfahrenAufEinenAnderenKnopfWechseltAuchBeiGepinnterListeOhneDieNeueZuPinnen() throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        Navigationsleiste leiste = aufbauen();
        imFx(() -> leiste.umschalten(LeistenListe.STUDIUM));

        maus(leiste, LeistenListe.ARBEIT, true);

        imFx(() -> assertThat(leiste.offeneListe()).isEqualTo(LeistenListe.ARBEIT));
        maus(leiste, LeistenListe.ARBEIT, false);
        assertThat(warteBis(() -> leiste.offeneListe() == null)).as("die neue Liste ist nicht gepinnt und schließt").isTrue();
    }

    @Test
    void eineAuswahlSchliesstDieGepinnteListe() throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        Navigationsleiste leiste = aufbauen();
        imFx(() -> leiste.umschalten(LeistenListe.STUDIUM));

        imFx(() -> leiste.eintragWaehlen(Navigationsziel.KLAUSUREN));

        assertThat(warteBis(() -> leiste.offeneListe() == null)).isTrue();
        // und sie ist nicht mehr gepinnt: ein neues Verlassen ohne Klick ändert nichts, ein Klick öffnet wieder
        imFx(() -> leiste.umschalten(LeistenListe.STUDIUM));
        assertThat(leiste.offeneListe()).isEqualTo(LeistenListe.STUDIUM);
    }

    /** Runde 15b: der Klick auf eine Gruppe in der Leiste öffnet ihre Bereichs-Übersicht (die Liste klappt beim Überfahren auf). */
    @Test
    void einKlickAufEineGruppeOeffnetIhreUebersicht() throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        java.util.List<Navigationsziel> besucht = new java.util.ArrayList<>();
        Navigationsleiste[] leiste = new Navigationsleiste[1];
        imFx(() -> {
            leiste[0] = new Navigationsleiste(besucht::add, () -> { }, () -> { }, () -> { });
            leiste[0].anzeigen(new Studiengang("Mein Profil", 180, 6), Navigationsziel.MODULE);
            for (LeistenListe art : java.util.List.of(LeistenListe.STUDIUM, LeistenListe.PLANUNG, LeistenListe.ARBEIT)) {
                leiste[0].knopf(art).fire();
            }
        });
        assertThat(besucht).containsExactly(Navigationsziel.STUDIUM_UEBERSICHT, Navigationsziel.PLANUNG_UEBERSICHT,
                Navigationsziel.ARBEIT_UEBERSICHT);
    }
}
