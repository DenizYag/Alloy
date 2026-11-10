package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.WeisheitText;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.Scene;
import javafx.scene.layout.Region;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Weisheit des Tages im Menü bei 1280 x 820: Sie darf nicht an der Begrüßung oder einem langen Studiengangnamen scheitern. */
@org.junit.jupiter.api.Tag("ui")
class ZitatSichtbarTest {

    private static final WeisheitText.Zitat ZITAT = new WeisheitText.Zitat("Ein erfundener Satz über das Lernen, der etwas länger ist als nur ein paar Worte.",
            "Erfundener Name");

    private static ProfilMenue menue(Studiengang profil, WeisheitText.Zitat zitat) {
        ProfilMenue menue = new ProfilMenue(profil, 63, () -> { }, () -> { }, () -> { }, () -> { }, () -> { }, () -> { }, () -> { }, zitat, new Region());
        Scene szene = new Scene(menue, 1280, 820);
        szene.getStylesheets().add(ZitatSichtbarTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 4; i++) {
            menue.applyCss();
            menue.layout();
        }
        return menue;
    }

    private static Label label(Node wurzel, String klasse) {
        return wurzel.lookupAll("." + klasse).stream().filter(n -> n instanceof Label).map(n -> (Label) n).findFirst().orElseThrow();
    }

    /**
     * Render-Test bei 1280 x 820 für alle 40 Zitate: Zitat und Name stehen ganz da (nichts mit "…" gekürzt), das Zitat in größerer Schrift als der Name,
     * der Name darunter, und der ganze Block endet über den Kacheln.
     */
    @Test
    void jedesDerVierzigZitateSteht1280x820GanzUndOhneKuerzungUeberDenKacheln() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Studiengang profil = new Studiengang("Informatik", 180, 6);
            profil.setNutzerName("Alex");
            for (WeisheitText.Zitat z : WeisheitText.alle()) {
                ProfilMenue menue = menue(profil, z);
                Label titel = label(menue, "weisheit-titel");
                Label text = label(menue, "weisheit-zitat");
                Label autor = label(menue, "weisheit-autor");
                assertThat(text.getText()).isEqualTo(z.text());
                assertThat(autor.getText()).isEqualTo(z.autor());
                assertThat(sichtbarBisWurzel(titel) && sichtbarBisWurzel(text) && sichtbarBisWurzel(autor)).as(z.text()).isTrue();
                assertThat(SeitenPruefung.gekuerzt(menue)).as("nichts gekürzt: " + z.text()).isEmpty();
                assertThat(text.getFont().getSize()).as("Zitat größer als der Name").isGreaterThan(autor.getFont().getSize());
                javafx.geometry.Bounds t = text.localToScene(text.getBoundsInLocal());
                javafx.geometry.Bounds a = autor.localToScene(autor.getBoundsInLocal());
                assertThat(a.getMinY()).as("Name unter dem Zitat").isGreaterThanOrEqualTo(t.getMaxY() - 1);
                // Der Text hat seine volle Höhe (nicht zusammengedrückt): so hoch wie seine bevorzugte Höhe bei der Breite.
                assertThat(text.getHeight()).as("Zitat nicht zusammengedrückt").isGreaterThanOrEqualTo(text.prefHeight(text.getWidth()) - 1);
                Node kachel = menue.lookupAll(".karte").stream().findFirst().orElse(null);
                if (kachel != null) {
                    assertThat(a.getMaxY()).as("Block endet über den Kacheln: " + z.text())
                            .isLessThanOrEqualTo(kachel.localToScene(kachel.getBoundsInLocal()).getMinY());
                }
                assertThat(a.getMaxX()).isLessThanOrEqualTo(1280);
                assertThat(t.getMaxX()).isLessThanOrEqualTo(1280);
            }
        });
    }

    @Test
    void dieWeisheitNutztNurCssKlassenKeinSetStyle() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Studiengang profil = new Studiengang("Informatik", 180, 6);
            ProfilMenue menue = menue(profil, ZITAT);
            for (String klasse : java.util.List.of("weisheit-titel", "weisheit-zitat", "weisheit-autor")) {
                assertThat(label(menue, klasse).getStyle()).as(klasse).isEmpty();
            }
        });
    }

    private static boolean sichtbar(Studiengang profil) {
        ProfilMenue menue = new ProfilMenue(profil, 63, () -> { }, () -> { }, () -> { }, () -> { }, () -> { }, () -> { }, () -> { },
                ZITAT, new Region());
        Scene szene = new Scene(menue, 1280, 820);
        szene.getStylesheets().add(ZitatSichtbarTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 4; i++) {
            menue.applyCss();
            menue.layout();
        }
        List<Node> alle = new ArrayList<>();
        sammeln(menue, alle);
        return alle.stream().anyMatch(n -> n instanceof javafx.scene.control.Label l && l.getText() != null
                && l.getText().equals("Weisheit des Tages") && l.isVisible() && sichtbarBisWurzel(l));
    }

    private static boolean sichtbarBisWurzel(Node knoten) {
        for (Node n = knoten; n != null; n = n.getParent()) {
            if (!n.isVisible()) {
                return false;
            }
        }
        return true;
    }

    private static void sammeln(Node knoten, List<Node> liste) {
        liste.add(knoten);
        if (knoten instanceof javafx.scene.Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, liste));
        }
    }

    @Test
    void dieWeisheitBleibtSichtbarMitNutzernameOhneNutzernameUndBeiLangemStudiengangsnamen() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Studiengang kurz = new Studiengang("Informatik", 180, 6);
            kurz.setNutzerName("Alex");
            assertThat(sichtbar(kurz)).as("kurzer Name mit Nutzername").isTrue();

            Studiengang ohneName = new Studiengang("Informatik", 180, 6);
            assertThat(sichtbar(ohneName)).as("ohne Nutzername (so entsteht ein Import-Profil)").isTrue();

            Studiengang lang = new Studiengang("Wirtschaftsinformatik mit erfundener Vertiefung und langem Zusatz im Namen", 180, 6);
            assertThat(sichtbar(lang)).as("langer Studiengangname ohne Nutzername").isTrue();
        });
    }
}
