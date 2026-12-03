package de.studienplaner.ui;

import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.Erfolge;
import de.studienplaner.service.Jahresrueckblick;
import de.studienplaner.service.JahresrueckblickService;
import de.studienplaner.service.JahresrueckblickText;
import de.studienplaner.service.MotivationText;
import de.studienplaner.service.Navigationsziel;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.Locale;

/**
 * Runde 15d: die Seite „Dein Jahr“. Oben gleich breite Kennzahl-Kacheln, darunter links die Achievements des Jahres als Badges,
 * rechts die Höhepunkte. Kacheln von Bereichen, die aus sind, fehlen. Die Ansicht rechnet nichts: alles kommt aus {@link JahresrueckblickService}.
 */
final class JahresrueckblickAnsicht extends VBox {

    JahresrueckblickAnsicht(JahresrueckblickService service, Long profilId) {
        super(16);
        setPadding(new Insets(4, 0, 0, 0));
        Jahresrueckblick j = service.dieses(profilId);
        getChildren().add(Formularbausteine.ueberschrift(JahresrueckblickText.ueberschrift(j.jahr())));

        HBox kacheln = new HBox(12);
        if (AppBereiche.sichtbar(Navigationsziel.MODULE)) {
            kachel(kacheln, JahresrueckblickText.punkte(), String.valueOf(j.lp()), JahresrueckblickText.inModulen(j.bestandene()), null);
            kachel(kacheln, JahresrueckblickText.NOTE, JahresrueckblickText.note(j.schnitt()), null, null);
        }
        if (AppBereiche.sichtbar(Navigationsziel.LERN_TIMER)) {
            kachel(kacheln, JahresrueckblickText.LERNEN, JahresrueckblickText.stunden(j.lernMinuten()),
                    JahresrueckblickText.anLerntagen(j.lernTage()), null);
        }
        if (AppBereiche.sichtbar(Navigationsziel.ARBEIT_EINSAETZE)) {
            kachel(kacheln, JahresrueckblickText.ARBEIT, JahresrueckblickText.stunden(j.arbeitMinuten()), null, null);
        }
        if (AppBereiche.sichtbar(Navigationsziel.FINANZEN)) {
            kachel(kacheln, JahresrueckblickText.ERSPARNIS, JahresrueckblickText.geld(j.ersparnis()), null, JahresrueckblickText.ERSPARNIS_TOOLTIP);
        }
        getChildren().add(kacheln);

        FlowPane raster = new FlowPane(8, 8);
        if (j.abzeichen().isEmpty()) {
            raster.getChildren().add(Formularbausteine.grauerText(JahresrueckblickText.KEINE_ERFOLGE));
        }
        for (Erfolge.Abzeichen a : j.abzeichen()) {
            Label badge = new Label(a.titel());
            badge.getStyleClass().addAll("badge", "stufe-text-" + a.erfolg().stufe.name().toLowerCase(Locale.ROOT));
            badge.setTooltip(TooltipFabrik.neu(MotivationText.stufe(a.erfolg().stufe) + " · " + MotivationText.bereich(a.erfolg().groesse.bereich)));
            raster.getChildren().add(badge);
        }
        ScrollPane scroll = new ScrollPane(raster);
        scroll.getStyleClass().add("jahr-raster");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox links = panel(JahresrueckblickText.ERFOLGE, scroll);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        VBox hoehe = new VBox(8);
        if (j.lernMonat() != null && AppBereiche.sichtbar(Navigationsziel.LERN_TIMER)) {
            hoehe.getChildren().add(zeile(JahresrueckblickText.BESTER_LERNMONAT, JahresrueckblickText.monat(j.lernMonat())));
        }
        if (j.arbeitMonat() != null && AppBereiche.sichtbar(Navigationsziel.ARBEIT_EINSAETZE)) {
            hoehe.getChildren().add(zeile(JahresrueckblickText.BESTER_ARBEITSMONAT, JahresrueckblickText.monat(j.arbeitMonat())));
        }
        if (!j.abzeichen().isEmpty()) {
            hoehe.getChildren().add(zeile(JahresrueckblickText.ACHIEVEMENTS, JahresrueckblickText.anzahlAchievements(j.abzeichen().size())));
        }
        if (hoehe.getChildren().isEmpty()) {
            hoehe.getChildren().add(Formularbausteine.grauerText(JahresrueckblickText.KEINE_HOEHEPUNKTE));
        }
        VBox rechts = panel(JahresrueckblickText.HOEHEPUNKTE, hoehe);
        rechts.setPrefWidth(340);
        rechts.setMinWidth(340);

        HBox unten = new HBox(12, links, rechts);
        HBox.setHgrow(links, Priority.ALWAYS);
        VBox.setVgrow(unten, Priority.ALWAYS);
        getChildren().add(unten);
    }

    private static VBox panel(String titel, Node inhalt) {
        Label kopf = new Label(titel);
        kopf.getStyleClass().add("abschnitt-titel");
        VBox box = new VBox(12, kopf, inhalt);
        box.getStyleClass().add("glas-karte");
        return box;
    }

    private static HBox zeile(String titel, String wert) {
        Label t = new Label(titel);
        t.getStyleClass().add("kennzahl-titel");
        Label w = new Label(wert);
        w.getStyleClass().addAll("badge", "badge-akzent");
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        return new HBox(8, t, luecke, w);
    }

    private static void kachel(HBox zeile, String beschriftung, String wert, String zusatz, String tooltip) {
        Label titel = new Label(beschriftung);
        titel.getStyleClass().add("kennzahl-titel");
        Label zahl = new Label(wert);
        zahl.getStyleClass().add("kennzahl-wert");
        VBox karte = new VBox(titel, zahl);
        if (zusatz != null) {
            Label z = new Label(zusatz);
            z.getStyleClass().add("kennzahl-zusatz");
            karte.getChildren().add(z);
        }
        karte.getStyleClass().addAll("glas-karte", "kennzahl");
        karte.setPrefWidth(0);
        karte.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(karte, Priority.ALWAYS);
        if (tooltip != null) {
            Tooltip.install(karte, TooltipFabrik.neu(tooltip));
        }
        zeile.getChildren().add(karte);
    }
}
