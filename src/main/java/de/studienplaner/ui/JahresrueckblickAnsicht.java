package de.studienplaner.ui;

import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.Jahresrueckblick;
import de.studienplaner.service.JahresrueckblickService;
import de.studienplaner.service.JahresrueckblickText;
import de.studienplaner.service.Navigationsziel;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/**
 * Runde 15: die Seite „Dein Jahr“. Eine Kachel je Zahl (Punkte, Ø Note, gelernt, gearbeitet, Ersparnis), darunter die Erfolge des Jahres.
 * Kacheln von Bereichen, die aus sind, fehlen. Die Ansicht rechnet nichts: alles kommt aus {@link JahresrueckblickService}.
 */
final class JahresrueckblickAnsicht extends VBox {

    private static final double KACHEL_BREITE = 180;

    JahresrueckblickAnsicht(JahresrueckblickService service, Long profilId) {
        super(16);
        setPadding(new Insets(4, 0, 0, 0));
        Jahresrueckblick j = service.dieses(profilId);
        getChildren().add(Formularbausteine.ueberschrift(JahresrueckblickText.ueberschrift(j.jahr())));

        FlowPane kacheln = new FlowPane(12, 12);
        if (AppBereiche.sichtbar(Navigationsziel.MODULE)) {
            kacheln.getChildren().add(kachel(JahresrueckblickText.punkte(), String.valueOf(j.lp()), null));
            kacheln.getChildren().add(kachel(JahresrueckblickText.NOTE, JahresrueckblickText.note(j.schnitt()), null));
        }
        if (AppBereiche.sichtbar(Navigationsziel.LERN_TIMER)) {
            kacheln.getChildren().add(kachel(JahresrueckblickText.LERNEN, JahresrueckblickText.stunden(j.lernMinuten()), null));
        }
        if (AppBereiche.sichtbar(Navigationsziel.ARBEIT_EINSAETZE)) {
            kacheln.getChildren().add(kachel(JahresrueckblickText.ARBEIT, JahresrueckblickText.stunden(j.arbeitMinuten()), null));
        }
        if (AppBereiche.sichtbar(Navigationsziel.FINANZEN)) {
            kacheln.getChildren().add(kachel(JahresrueckblickText.ERSPARNIS, JahresrueckblickText.geld(j.ersparnis()),
                    JahresrueckblickText.ERSPARNIS_TOOLTIP));
        }
        getChildren().add(kacheln);

        getChildren().add(Formularbausteine.abschnittskopf(JahresrueckblickText.ERFOLGE));
        if (j.erfolge().isEmpty()) {
            getChildren().add(Formularbausteine.grauerText(JahresrueckblickText.KEINE_ERFOLGE));
        } else {
            for (String titel : j.erfolge()) {
                getChildren().add(new Label("✓ " + titel));
            }
        }
    }

    private static VBox kachel(String beschriftung, String wert, String tooltip) {
        Label zahl = new Label(wert);
        zahl.getStyleClass().add("karte-zahl");
        Label text = new Label(beschriftung);
        text.getStyleClass().add("karte-beschriftung");
        VBox karte = new VBox(4, text, zahl);
        karte.getStyleClass().add("karte");
        karte.setPadding(new Insets(16));
        karte.setPrefWidth(KACHEL_BREITE);
        if (tooltip != null) {
            javafx.scene.control.Tooltip.install(karte, TooltipFabrik.neu(tooltip));
        }
        return karte;
    }
}
