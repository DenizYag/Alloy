package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.Zitat;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.Region;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Weisheit des Tages im Menü bei 1280 x 820: Sie darf nicht an der Begrüßung oder einem langen Studiengangnamen scheitern. */
@org.junit.jupiter.api.Tag("ui")
class ZitatSichtbarTest {

    private static final Zitat ZITAT = new Zitat("Ein erfundener Satz über das Lernen, der etwas länger ist als nur ein paar Worte.",
            "Erfundene Person", "Erfundenes Werk", "Eine Erklärung.");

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
