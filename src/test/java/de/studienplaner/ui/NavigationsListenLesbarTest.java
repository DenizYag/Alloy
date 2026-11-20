package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.LeistenListe;
import de.studienplaner.service.NavigationsGruppe;
import de.studienplaner.service.NavigationsTastatur.Ort;
import de.studienplaner.service.NavigationsTastatur.Taste;
import de.studienplaner.service.NavigationsTastatur.Zustand;
import de.studienplaner.service.Navigationsziel;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Misst die aufklappenden Listen der Leiste mit dem echten CSS: Jeder Eintrag muss seinen Text VOLLSTÄNDIG zeigen. Geprüft wird
 * der ANGEZEIGTE Text-Knoten im Label-Skin gegen den vollen Text (ein "…" oder ein kürzerer Text bedeutet abgeschnitten), nicht
 * nur die Außenmaße der Liste. Pro Öffnen läuft nur EIN Layoutdurchlauf, wie ein Pulse im Fenster (mehrere Durchläufe
 * verdeckten früher den Fehler). Gilt für alle vier Listen, bei breiter, schmaler und sehr schmaler Szene, nach Klick, Hover
 * (mit Animation im Endzustand) und Tastatur.
 */
@org.junit.jupiter.api.Tag("ui")
class NavigationsListenLesbarTest {
    // Block G/H: Diese Prüfungen gelten dem Register von Block E (drei Gruppen); die Gruppen von G und H prüfen AppBereicheTest und
    // ProduktivLebenUiTest. Gleiche Prüfungen, nur das Register ist festgelegt.
    static final java.util.List<de.studienplaner.service.AppBereich> REGISTER_E = java.util.List.of(de.studienplaner.service.AppBereiche.STUDIUM, de.studienplaner.service.AppBereiche.KALENDER_FEST,
            de.studienplaner.service.AppBereiche.LERNEN, de.studienplaner.service.AppBereiche.ARBEIT);
    private AutoCloseable registerE;

    @org.junit.jupiter.api.BeforeEach
    void registerVonBlockE() {
        registerE = de.studienplaner.service.AppBereiche.fuerTest(REGISTER_E);
    }

    @org.junit.jupiter.api.AfterEach
    void registerZurueckE() throws Exception {
        registerE.close();
    }


    private static final boolean TOOLKIT = toolkitStarten();
    private static final double RAND = 8;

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

    private static void imFxThread(Runnable aktion) throws InterruptedException {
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

    /** Aufbau wie im Fenster: Leiste oben, Overlay darüber, echtes CSS. */
    private record Aufbau(Navigationsleiste leiste, StackPane stapel, Scene szene) {
        /** Genau ein Durchlauf (ein Pulse). */
        void layout() {
            stapel.applyCss();
            stapel.layout();
        }
    }

    private static Aufbau aufbauen(double breite) {
        Navigationsleiste leiste = new Navigationsleiste(k -> { }, () -> { }, () -> { }, () -> { });
        BorderPane wurzel = new BorderPane();
        wurzel.setTop(leiste);
        StackPane stapel = new StackPane(wurzel, leiste.overlay());
        Scene szene = new Scene(stapel, breite, 820);
        szene.getStylesheets().add(NavigationsListenLesbarTest.class.getResource("/studienplaner.css").toExternalForm());
        leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), Navigationsziel.MODULE);
        Aufbau aufbau = new Aufbau(leiste, stapel, szene);
        aufbau.layout();
        return aufbau;
    }

    /** Prüft die offene Liste: Texte vollständig, Lage in der Szene, Ausrichtung am Knopf. Probleme als Textzeilen. */
    private static List<String> pruefen(Aufbau a, LeistenListe art, String wie) {
        List<String> probleme = new ArrayList<>();
        a.layout();
        String name = art + " (" + wie + ", Szene " + (int) a.szene().getWidth() + ")";
        var liste = a.leiste().listeFuerTest();
        Bounds lb = liste.localToScene(liste.getLayoutBounds()); // ohne den Schatten
        Button knopf = a.leiste().knopf(art);
        Bounds kb = knopf.localToScene(knopf.getBoundsInLocal());
        double szenenBreite = a.szene().getWidth();
        if (a.leiste().offeneListe() != art) {
            probleme.add(name + ": Liste nicht offen");
            return probleme;
        }
        if (lb.getMinX() < RAND - 0.5 || lb.getMaxX() > szenenBreite - RAND + 0.5) {
            probleme.add(name + ": Liste liegt nicht mit 8 px Rand in der Szene (" + lb.getMinX() + " bis " + lb.getMaxX() + ")");
        }
        double breitesterEintrag = 0;
        for (Node eintrag : liste.getChildren()) {
            Button b = (Button) eintrag;
            Bounds eb = b.localToScene(b.getBoundsInLocal());
            breitesterEintrag = Math.max(breitesterEintrag, b.prefWidth(-1));
            if (eb.getWidth() + 0.5 < b.prefWidth(-1)) {
                probleme.add(name + ": Eintrag '" + b.getAccessibleText() + "' ist mit " + eb.getWidth() + " schmaler als seine Prefbreite "
                        + b.prefWidth(-1));
            }
            HBox zeile = (HBox) b.getGraphic();
            for (Node kind : zeile.getChildren()) {
                if (!(kind instanceof Label label)) {
                    continue;
                }
                label.applyCss();
                Text angezeigt = null;
                for (Node n : label.lookupAll(".text")) {
                    if (n instanceof Text t) {
                        angezeigt = t;
                    }
                }
                String zeigt = angezeigt == null ? "(kein Text-Knoten)" : angezeigt.getText();
                if (!zeigt.equals(label.getText()) || zeigt.contains("…")) {
                    probleme.add(name + ": '" + label.getText() + "' wird als '" + zeigt + "' angezeigt");
                }
                if (angezeigt != null && angezeigt.localToScene(angezeigt.getBoundsInLocal()).getMaxX() > eb.getMaxX() + 0.5) {
                    probleme.add(name + ": '" + label.getText() + "' ragt über den Eintrag hinaus");
                }
            }
        }
        if (lb.getWidth() + 0.5 < Math.min(breitesterEintrag + 12, szenenBreite - 2 * RAND)) {
            probleme.add(name + ": Liste (" + lb.getWidth() + ") schmaler als der breiteste Eintrag (" + breitesterEintrag + ")");
        }
        if (lb.getWidth() + 0.5 < Math.min(kb.getWidth(), szenenBreite - 2 * RAND)) {
            probleme.add(name + ": Liste (" + lb.getWidth() + ") schmaler als ihr Knopf (" + kb.getWidth() + ")");
        }
        // Ausrichtung: Profil rechtsbündig, Gruppen linksbündig; nur wenn der Platz reicht, sonst nach links verschoben.
        if (art.istProfil()) {
            double wunsch = kb.getMaxX() - lb.getWidth();
            if (wunsch >= RAND && Math.abs(lb.getMaxX() - kb.getMaxX()) > 1) {
                probleme.add(name + ": rechte Kante " + lb.getMaxX() + " nicht am Knopf (" + kb.getMaxX() + ")");
            }
        } else if (kb.getMinX() + lb.getWidth() <= szenenBreite - RAND) {
            if (Math.abs(lb.getMinX() - kb.getMinX()) > 1) {
                probleme.add(name + ": linke Kante " + lb.getMinX() + " nicht am Knopf (" + kb.getMinX() + ")");
            }
        } else if (lb.getMinX() >= kb.getMinX()) {
            probleme.add(name + ": nicht nach links verschoben, obwohl der Platz rechts fehlt");
        }
        return probleme;
    }

    private static void alleListen(double breite, List<String> probleme) {
        Aufbau a = aufbauen(breite);
        for (LeistenListe art : LeistenListe.values()) {
            a.leiste().umschalten(art);
            probleme.addAll(pruefen(a, art, "Klick"));
            a.leiste().sofortSchliessenFuerTest();
            a.layout();
        }
    }

    @Test
    void jedeListeZeigtJedenEintragVollstaendigNachKlick() throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        List<String> probleme = new ArrayList<>();
        imFxThread(() -> {
            for (double breite : new double[] {1280, 900, 420}) {
                alleListen(breite, probleme);
            }
        });
        assertThat(probleme).isEmpty();
    }

    @Test
    void listenBleibenNachWechselZwischenGruppenLesbar() throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        List<String> probleme = new ArrayList<>();
        imFxThread(() -> {
            for (double breite : new double[] {1280, 900}) {
                Aufbau a = aufbauen(breite);
                // Wie beim Darüberfahren: ohne Schließen von Liste zu Liste, mit je einem Layoutdurchlauf.
                for (LeistenListe art : new LeistenListe[] {LeistenListe.PLANUNG, LeistenListe.PROFIL, LeistenListe.STUDIUM,
                        LeistenListe.ARBEIT, LeistenListe.PLANUNG, LeistenListe.PROFIL}) {
                    a.leiste().umschalten(art);
                    probleme.addAll(pruefen(a, art, "Wechsel"));
                }
            }
        });
        assertThat(probleme).isEmpty();
    }

    @Test
    void listenSindNachTastaturOeffnenVollstaendigLesbar() throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        List<String> probleme = new ArrayList<>();
        imFxThread(() -> {
            Aufbau a = aufbauen(900);
            List<NavigationsGruppe> gruppen = de.studienplaner.service.NavigationsModell.gruppen();
            for (int i = 0; i < gruppen.size(); i++) {
                // Pfeil nach unten auf dem Gruppenknopf: öffnet die Liste und geht hinein.
                assertThat(a.leiste().tasteDruecken(Taste.RUNTER, new Zustand(Ort.LEISTE, i, 0, false))).isTrue();
                probleme.addAll(pruefen(a, LeistenListe.von(gruppen.get(i)), "Tastatur"));
                a.leiste().sofortSchliessenFuerTest();
            }
            // Profil: Pfeil nach unten auf der Pille.
            a.leiste().fokusFuerTest(new de.studienplaner.service.NavigationsTastatur.LeistenFokus(
                    de.studienplaner.service.NavigationsTastatur.Element.PROFIL, 0));
            assertThat(a.leiste().profilTasteFuerTest(Taste.RUNTER)).isTrue();
            probleme.addAll(pruefen(a, LeistenListe.PROFIL, "Tastatur"));
        });
        assertThat(probleme).isEmpty();
    }

    @Test
    void listenSindNachHoverOeffnenMitAnimationImEndzustandLesbar() throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        for (double breite : new double[] {1280, 900}) {
            for (LeistenListe art : LeistenListe.values()) {
                Object[] halter = new Object[1];
                imFxThread(() -> {
                    Aufbau a = aufbauen(breite);
                    halter[0] = a;
                    a.leiste().knopf(art).getOnMouseEntered().handle(null); // Maus auf die Pille: öffnet nach 120 ms
                });
                Aufbau a = (Aufbau) halter[0];
                boolean[] fertig = {false};
                for (int versuch = 0; versuch < 100 && !fertig[0]; versuch++) {
                    Thread.sleep(50); // Ablauf und Einblenden (140 ms) laufen im echten Takt des Toolkits
                    imFxThread(() -> fertig[0] = a.leiste().offeneListe() == art && a.leiste().listeFuerTest().getOpacity() == 1
                            && a.leiste().listeFuerTest().getTranslateY() == 0);
                }
                assertThat(fertig[0]).as("Hover öffnet " + art).isTrue();
                List<String> probleme = new ArrayList<>();
                imFxThread(() -> probleme.addAll(pruefen(a, art, "Hover")));
                assertThat(probleme).isEmpty();
            }
        }
    }
}
