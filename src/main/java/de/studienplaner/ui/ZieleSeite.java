package de.studienplaner.ui;

import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.ZieleService;
import de.studienplaner.service.ZieleText;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Die Seite „Ziele und Gewohnheiten“ mit Reitern: Gewohnheiten ({@link GewohnheitenAnsicht}), Ziele ({@link ZieleAnsicht}) und Tagesreflexion
 * ({@link ReflexionAnsicht}). Hier steht nur der Wechsel; ein Reiter lädt beim Öffnen neu.
 */
final class ZieleSeite extends BorderPane implements Verlassbar {

    private final ReiterLeiste reiter;
    private final GewohnheitenAnsicht gewohnheiten;
    private final ZieleAnsicht ziele;
    private final ReflexionAnsicht reflexion;
    private Node aktiv;
    private boolean zurueck;

    /**
     * @param module die Module des Profils (für die Verknüpfung eines Ziels mit einem Modul)
     * @param geaendert läuft nach jeder Änderung (etwa für die Startseite und die Erfolge)
     */
    ZieleSeite(ZieleService dienst, Long profilId, List<ModulZeile> module, Runnable geaendert) {
        gewohnheiten = new GewohnheitenAnsicht(dienst, profilId, geaendert);
        ziele = new ZieleAnsicht(dienst, profilId, module, geaendert);
        reflexion = new ReflexionAnsicht(dienst, profilId, geaendert);
        List<Node> seiten = List.of(gewohnheiten, ziele, reflexion);
        aktiv = gewohnheiten;
        reiter = new ReiterLeiste(index -> {
            // ReiterLeiste wählt schon um; ein Reiter mit offenem Formular fragt vorher (Rückfall auf den alten Reiter)
            if (zurueck || seiten.get(index) == aktiv) {
                return;
            }
            if (!((Verlassbar) aktiv).verlassenErlaubt()) {
                zurueck = true;
                reiter().waehlen(seiten.indexOf(aktiv));
                zurueck = false;
                return;
            }
            aktiv = seiten.get(index);
            if (index == 0) {
                gewohnheiten.laden();
            } else if (index == 1) {
                ziele.laden();
            } else {
                reflexion.laden();
            }
            setCenter(aktiv);
        }, ZieleText.REITER_GEWOHNHEITEN, ZieleText.REITER_ZIELE, ZieleText.REITER_REFLEXION);
        VBox kopf = new VBox(reiter);
        kopf.setPadding(new Insets(15, 15, 0, 15));
        setTop(kopf);
        setCenter(gewohnheiten);
    }

    private ReiterLeiste reiter() {
        return reiter;
    }

    @Override
    public boolean verlassenErlaubt() {
        return ((Verlassbar) aktiv).verlassenErlaubt();
    }

    ReiterLeiste reiterFuerTest() {
        return reiter;
    }
}
