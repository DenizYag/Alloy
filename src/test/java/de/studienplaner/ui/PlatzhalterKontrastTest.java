package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Platzhalter sind grau und nie wählbar (Zelle und Knopfzelle); Links, Platzhalter und der gesperrte Kalender-Eintrag erreichen
 * 4,5 : 1 auf den GEMESSENEN Hintergründen (Tabellenkopf: Verlauf #EFEFEF bis #D9D9D9, Textfeld-Rand #E8E8E8; Standard-Platzhalterfarbe
 * von JavaFX war #B2B2B2).
 */
@org.junit.jupiter.api.Tag("ui")
class PlatzhalterKontrastTest {

    private static final boolean TOOLKIT = toolkitStarten();
    // Runde 10 (Anforderung geändert): dunkles Design; die Hintergründe sind die dunklen Flächen aus den CSS-Tokens statt Weiß und Hellgrau
    private static final Color FENSTER = Tokenfarbe.von("-fx-background");
    private static final Color FLAECHE = Tokenfarbe.von("-token-flaeche");
    private static final Color GEWAEHLTE_ZEILE = Tokenfarbe.von("-zeile-auswahl");
    private static final Color HOVER = Tokenfarbe.von("-token-hover");
    private static final Color PLATZHALTER_GRUND = Tokenfarbe.von("-token-hover");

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

    private static void imFx(Runnable aktion) throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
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
        assertThat(fertig.await(30, TimeUnit.SECONDS)).isTrue();
        if (fehler[0] != null) {
            throw new AssertionError(fehler[0]);
        }
    }

    private static double leuchtdichte(Color c) {
        double[] k = {c.getRed(), c.getGreen(), c.getBlue()};
        for (int i = 0; i < 3; i++) {
            k[i] = k[i] <= 0.03928 ? k[i] / 12.92 : Math.pow((k[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * k[0] + 0.7152 * k[1] + 0.0722 * k[2];
    }

    static double kontrast(Color a, Color b) {
        double la = leuchtdichte(a);
        double lb = leuchtdichte(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static Scene szene(javafx.scene.Parent wurzel) {
        Scene szene = new Scene(wurzel, 400, 400);
        szene.getStylesheets().add(PlatzhalterKontrastTest.class.getResource("/studienplaner.css").toExternalForm());
        return szene;
    }

    /** Setzt die Zelle auf den Eintrag mit diesem Index (-1 = leer), wie es die Liste täte. */
    private static <T> void zeigeEintrag(ListCell<T> zelle, ListView<T> liste, int index) {
        zelle.updateListView(liste);
        zelle.updateIndex(index);
    }

    @Test
    void auswahlOhneVorgabeZeigtDenPlatzhalterGrauUndBietetIhnNichtAn() throws Exception {
        imFx(() -> {
            ComboBox<String> box = new ComboBox<>();
            box.getItems().setAll("Eins", "Zwei");
            Formularbausteine.platzhalterAuswahl(box, "Bitte wählen");
            VBox wurzel = new VBox(box);
            Stage fenster = new Stage();
            fenster.setScene(szene(wurzel));
            fenster.show();
            try {
                wurzel.applyCss();
                wurzel.layout();
                ListCell<String> knopf = box.getButtonCell();
                assertThat(knopf.getText()).as("am Anfang").isEqualTo("Bitte wählen");
                box.setValue("Zwei");
                box.setValue(null); // nach einer Wahl wieder leer
                assertThat(knopf.getText()).isEqualTo("Bitte wählen");
                assertThat(knopf.getStyleClass()).contains("auswahl-platzhalter");
                assertThat(box.getItems()).doesNotContain("Bitte wählen");
                box.setValue("Zwei");
                wurzel.layout();
                assertThat(knopf.getText()).isEqualTo("Zwei");
                assertThat(knopf.getStyleClass()).doesNotContain("auswahl-platzhalter");
                // die Listenzelle eines echten Eintrags ist normal und wählbar
                ListView<String> liste = new ListView<>(box.getItems());
                ListCell<String> zelle = box.getCellFactory().call(liste);
                zeigeEintrag(zelle, liste, 0);
                assertThat(zelle.getText()).isEqualTo("Eins");
                assertThat(zelle.isDisable()).isFalse();
            } finally {
                fenster.close();
            }
        });
    }

    @Test
    void einPlatzhalterEintragIstInDerListeGrauUndGesperrtAlsKnopfzelleGrauAberNichtGesperrt() throws Exception {
        imFx(() -> {
            ListView<String> liste = new ListView<>(javafx.collections.FXCollections.observableArrayList("Wähle eine Zielnote", "Note 1,0"));
            ListCell<String> inListe = Formularbausteine.platzhalterZelle(s -> s, s -> s.startsWith("Wähle"), false);
            ListCell<String> knopf = Formularbausteine.platzhalterZelle(s -> s, s -> s.startsWith("Wähle"), true);
            zeigeEintrag(inListe, liste, 0);
            zeigeEintrag(knopf, liste, 0);
            assertThat(inListe.getStyleClass()).contains("auswahl-platzhalter");
            assertThat(inListe.isDisable()).as("nie wählbar").isTrue();
            assertThat(knopf.getStyleClass()).contains("auswahl-platzhalter");
            assertThat(knopf.isDisable()).as("die Anzeige selbst bleibt bedienbar").isFalse();
            zeigeEintrag(inListe, liste, 1);
            assertThat(inListe.getStyleClass()).doesNotContain("auswahl-platzhalter");
            assertThat(inListe.isDisable()).isFalse();
        });
    }

    @Test
    void kontrastDerLinksPlatzhalterUndDesGesperrtenEintragsIstMindestens4Komma5() throws Exception {
        imFx(() -> {
            Button link = new Button("So wird gerechnet");
            link.getStyleClass().add("text-link");
            TextField feld = new TextField();
            feld.setPromptText("erfunden");
            ListCell<String> platzhalter = new ListCell<>();
            platzhalter.getStyleClass().add("auswahl-platzhalter");
            ListCell<String> gesperrt = new ListCell<>();
            gesperrt.getStyleClass().add("art-gesperrt");
            VBox wurzel = new VBox(link, feld, platzhalter, gesperrt);
            Stage fenster = new Stage();
            fenster.setScene(szene(wurzel));
            fenster.show();
            try {
                wurzel.applyCss();
                wurzel.layout();
                Color linkFarbe = (Color) link.getTextFill();
                // Runde 10 (Anforderung geändert): Fenster, Fläche/Tabellenkopf (durchsichtig auf der Fläche), gewählte Zeile, Hover
                for (Color grund : new Color[] {FENSTER, FLAECHE, GEWAEHLTE_ZEILE, HOVER}) {
                    assertThat(kontrast(linkFarbe, grund)).as("Link auf " + grund).isGreaterThanOrEqualTo(4.5);
                }
                Color prompt = null;
                for (var knoten : feld.lookupAll(".text")) {
                    if (knoten instanceof Text t && "erfunden".equals(t.getText())) {
                        prompt = (Color) t.getFill();
                    }
                }
                assertThat(prompt).as("Platzhalterfarbe im Textfeld").isNotNull();
                // Runde 10 (Anforderung geändert): das Feld ist flach dunkel (kein heller Verlauf am Rand mehr); Grund = Feldfläche
                assertThat(kontrast(prompt, FLAECHE)).as("Textfeld-Platzhalter auf der Feldfläche").isGreaterThanOrEqualTo(4.5);
                assertThat(prompt).as("dasselbe Grau wie in Auswahllisten").isEqualTo(platzhalter.getTextFill());
                assertThat(kontrast((Color) platzhalter.getTextFill(), PLATZHALTER_GRUND)).as("Auswahl-Platzhalter").isGreaterThanOrEqualTo(4.5);
                // Runde 10 (Anforderung geändert): der gesperrte Eintrag liegt auf der dunklen Fläche bzw. dem Fenstergrund statt auf Weiß
                assertThat(kontrast((Color) gesperrt.getTextFill(), FLAECHE)).as("gesperrter Eintrag").isGreaterThanOrEqualTo(4.5);
                assertThat(kontrast((Color) gesperrt.getTextFill(), FENSTER)).as("gesperrter Eintrag auf dem Fenster").isGreaterThanOrEqualTo(4.5);
            } finally {
                fenster.close();
            }
        });
    }
}
