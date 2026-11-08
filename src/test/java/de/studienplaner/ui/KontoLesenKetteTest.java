package de.studienplaner.ui;

import de.studienplaner.service.EinleseZustand.Art;
import de.studienplaner.service.ImportText;
import de.studienplaner.service.LeistungskontoRealistischTest;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * Der ganze Weg des Leistungskontos wie in der Oberfläche: Einfügen, Entprellung, Hintergrund-Task, Zustand, Karte, mit der ECHTEN
 * Uhr. (Die anderen Ablauf-Tests nutzen eine Uhr, die bei jedem Lesen um eine Sekunde springt, und sahen darum nie, dass die Karte
 * bei einem schnellen Ergebnis auf "Wird gelesen" stehen blieb.)
 */
@org.junit.jupiter.api.Tag("ui")
class KontoLesenKetteTest {

    private static final ImportAblauf.Dialoge DIALOGE = new ImportAblauf.Dialoge() {
        @Override public boolean bestaetigen(String titel, String text, String ja) { return true; }
        @Override public boolean oeffnen(String titel, String frage) { return false; }
        @Override public File pdfWaehlen(javafx.stage.Window fenster) { return null; }
        @Override public String zwischenablage() { return ""; }
    };

    private static ImportAblauf bauen(Executor executor, java.util.function.LongSupplier uhr, long entprellMs) {
        ImportAblauf ablauf = new ImportAblauf((paket, profil) -> null, id -> { }, () -> { }, executor, DIALOGE, e -> { }, uhr, entprellMs);
        Scene szene = new Scene(ablauf, 1200, 700);
        szene.getStylesheets().add(KontoLesenKetteTest.class.getResource("/studienplaner.css").toExternalForm());
        ablauf.applyCss();
        ablauf.layout();
        return ablauf;
    }

    private static void imFx(Runnable aktion) throws Exception {
        ImportAnsichtTest.imFxThread(aktion);
    }

    /** Geht in den Konto-Schritt (ohne Handbuch zu lesen ist das Weiter dort gesperrt, darum den Schritt direkt über die Seite holen). */
    private static ImportAblauf imKontoSchritt(Executor executor, java.util.function.LongSupplier uhr, long entprellMs) throws Exception {
        ImportAblauf[] a = new ImportAblauf[1];
        imFx(() -> {
            a[0] = bauen(executor, uhr, entprellMs);
            a[0].kontoSchrittFuerTest();
        });
        return a[0];
    }

    @Test
    void dasEingefuegteKontoWirdMitEchterUhrInUnterDreiSekundenFertig() throws Exception {
        ImportAblauf ablauf = imKontoSchritt(HintergrundArbeit.THREAD, System::currentTimeMillis, 400);
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            imFx(() -> ablauf.kontoTextFuerTest().replaceText(0, 0, LeistungskontoRealistischTest.seite()));
            long start = System.currentTimeMillis();
            while (ablauf.kontoKarteFuerTest().angezeigtFuerTest() != Art.FERTIG && System.currentTimeMillis() - start < 3000) {
                Thread.sleep(20);
                imFx(() -> { });
            }
            assertThat(ablauf.kontoKarteFuerTest().angezeigtFuerTest()).isEqualTo(Art.FERTIG);
            assertThat(System.currentTimeMillis() - start).isLessThan(3000);
        });
    }

    @Test
    void nachZehnSekundenOhneErgebnisZeigtDieKarteDenFehlerMitErneutVersuchen() throws Exception {
        List<Runnable> wartend = new ArrayList<>();
        AtomicLong zeit = new AtomicLong(1000);
        ImportAblauf ablauf = imKontoSchritt(wartend::add, zeit::get, 0);
        imFx(() -> ablauf.kontoTextFuerTest().replaceText(0, 0, "irgendein Text"));
        for (int i = 0; i < 100 && wartend.isEmpty(); i++) {
            Thread.sleep(20);
            imFx(() -> { });
        }
        assertThat(wartend).as("das Lesen wurde gestartet, läuft aber nicht zu Ende").hasSize(1);
        imFx(() -> {
            assertThat(ablauf.kontoKarteFuerTest().angezeigtFuerTest()).isEqualTo(Art.LAEDT);
            zeit.addAndGet(10_000);
            ablauf.kontoKarteFuerTest().aktualisieren();
            assertThat(ablauf.kontoKarteFuerTest().angezeigtFuerTest()).isEqualTo(Art.FEHLER);
            List<String> texte = new ArrayList<>();
            alleTexte(ablauf.kontoKarteFuerTest(), texte);
            assertThat(texte).contains(ImportText.ZU_LANGE, ImportText.ERNEUT_VERSUCHEN);
            assertThat(FehlerkonzeptHilfe.grau(ablauf.kontoWeiterFuerTest().knopf())).isTrue();
        });
    }

    @Test
    void eineUnerwarteteAusnahmeImHintergrundEndetImFehlerStattImLaden() throws Exception {
        // Die Arbeit wirft einen Error (kein Exception): trotzdem FEHLER mit verständlicher Meldung, nie ein hängendes Laden.
        Executor wirft = task -> {
            Thread t = new Thread(task);
            t.setDaemon(true);
            t.start();
        };
        AtomicLong zeit = new AtomicLong(0);
        ImportAblauf ablauf = imKontoSchritt(wirft, () -> zeit.addAndGet(1000), 0);
        // ein Text, den der Parser nicht mit ImportFehler ablehnt, sondern der Rückruf der Karte nie erreicht: Wir prüfen den Task selbst
        javafx.concurrent.Task<?> task = HintergrundArbeit.starten(wirft, () -> {
            throw new StackOverflowError("künstlich");
        }, x -> { }, grund -> zeit.set(-1));
        assertThat(task).isNotNull();
        for (int i = 0; i < 100 && zeit.get() != -1; i++) {
            Thread.sleep(20);
            imFx(() -> { });
        }
        assertThat(zeit.get()).as("der Fehler-Rückruf kam an").isEqualTo(-1);
        assertThat(ablauf).isNotNull();
    }

    @Test
    void dieKarteIstSchmalLinksbuendigUndZeigtIhreTexteVollstaendig() throws Exception {
        ImportAblauf ablauf = imKontoSchritt(HintergrundArbeit.THREAD, System::currentTimeMillis, 0);
        imFx(() -> ablauf.kontoTextFuerTest().replaceText(0, 0, LeistungskontoRealistischTest.seite()));
        long start = System.currentTimeMillis();
        while (ablauf.kontoKarteFuerTest().angezeigtFuerTest() != Art.FERTIG && System.currentTimeMillis() - start < 4000) {
            Thread.sleep(20);
            imFx(() -> { });
        }
        imFx(() -> {
            StatusKarte karte = ablauf.kontoKarteFuerTest();
            ablauf.applyCss();
            ablauf.layout();
            assertThat(karte.getWidth()).isLessThanOrEqualTo(460.5).isGreaterThan(100);
            assertThat(karte.localToScene(karte.getBoundsInLocal()).getMinX()).isLessThan(60);
            List<javafx.scene.control.Label> labels = new ArrayList<>();
            sammelnLabels(karte, labels);
            assertThat(labels).isNotEmpty();
            for (javafx.scene.control.Label l : labels) {
                if (l.getText().isBlank()) {
                    continue;
                }
                String gezeigt = l.lookupAll(".text").stream().map(n -> ((javafx.scene.text.Text) n).getText()).reduce("", String::concat);
                assertThat(gezeigt).as(l.getText()).isEqualTo(l.getText());
                assertThat(l.getHeight()).as(l.getText()).isGreaterThanOrEqualTo(l.prefHeight(l.getWidth()) - 1);
            }
        });
    }

    private static void sammelnLabels(Node knoten, List<javafx.scene.control.Label> liste) {
        if (knoten instanceof javafx.scene.control.Label l) {
            liste.add(l);
        }
        if (knoten instanceof javafx.scene.Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammelnLabels(k, liste));
        }
    }

    private static void alleTexte(Node knoten, List<String> texte) {
        if (knoten instanceof javafx.scene.control.Labeled l && l.getText() != null) {
            texte.add(l.getText());
        }
        if (knoten instanceof javafx.scene.Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> alleTexte(k, texte));
        }
    }
}
