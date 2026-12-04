package de.studienplaner.ui;

import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.VertragErkennung;
import de.studienplaner.service.VertragSumme;
import de.studienplaner.service.VertragText;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import de.studienplaner.service.VertragsFrist;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * Finanzen, Reiter „Verträge“: alle Verträge (monatliche Buchungen mit Laufzeit) als Karten mit Betrag, Laufzeit, Kündigungsfrist und dem Badge
 * „kündbar bis“ (Warnung ab {@link VertragsFrist#WARN_TAGE} Tagen vorher). ✎, „Neuer Vertrag“ und „Übernehmen“ öffnen das {@link VertragDialog}.
 * Rechnet nichts selbst.
 */
final class VertragAnsicht extends ScrollPane {

    private final LebenService dienst;
    private final Long profilId;

    VertragAnsicht(LebenService dienst, Long profilId) {
        this.dienst = dienst;
        this.profilId = profilId;
        setFitToWidth(true);
        aufbauen();
    }

    private void aufbauen() {
        VBox karten = new VBox(12);
        var staende = VertragsFrist.staende(dienst.vertraege(profilId), dienst.heute());
        var vorschlaege = dienst.vertragVorschlaege(profilId);
        Button neu = new Button(VertragText.NEU);
        neu.getStyleClass().add("hauptknopf");
        javafx.scene.control.Tooltip.install(neu, TooltipFabrik.neu(VertragText.NEU_HILFE));
        neu.setOnAction(e -> bearbeiten(null));
        Region platz = new Region();
        HBox.setHgrow(platz, Priority.ALWAYS);
        HBox titel = new HBox(8, Formularbausteine.ueberschrift(VertragText.REITER), platz, neu);
        titel.setAlignment(Pos.CENTER_LEFT);
        VBox wurzel = new VBox(12, titel);
        wurzel.setPadding(new Insets(15));
        Map<Long, BigDecimal> betraege = new HashMap<>();
        if (staende.isEmpty()) {
            karten.getChildren().add(hinweis(VertragText.LEER));
        }
        for (VertragsFrist.Stand s : staende) {
            betraege.put(s.vertrag().id(), dienst.vertragBetrag(s.vertrag().id()));
            karten.getChildren().add(karte(betraege.get(s.vertrag().id()), s, this::bearbeiten));
        }
        Label abschnitt = new Label(VertragText.VORSCHLAEGE);
        abschnitt.getStyleClass().add("abschnitt-titel");
        karten.getChildren().add(abschnitt);
        if (vorschlaege.isEmpty()) {
            karten.getChildren().add(hinweis(VertragText.VORSCHLAEGE_LEER));
        }
        vorschlaege.forEach(v -> karten.getChildren().add(vorschlag(v)));
        HBox.setHgrow(karten, Priority.ALWAYS);
        wurzel.getChildren().add(new HBox(16, karten, statistik(VertragSumme.von(staende, betraege), vorschlaege.size())));
        setContent(wurzel);
    }

    /** Öffnet das Vertragsfenster (id null = neuer Vertrag); danach baut sich die Ansicht neu auf. */
    private void bearbeiten(Long id) {
        VertragDialog.zeigen(getScene() == null ? null : getScene().getWindow(), dienst, profilId, id, this::aufbauen);
    }

    private static Label hinweis(String text) {
        Label l = new Label(text);
        l.setWrapText(true);
        l.getStyleClass().add("optionen-erklaerung");
        return l;
    }

    /** Karte eines Vorschlags: Name, Grund als Badge, Betrag; „Übernehmen“ öffnet den Eintrag, „Ausblenden“ merkt sich den Vorschlag. */
    private VBox vorschlag(VertragErkennung.Vorschlag v) {
        boolean erkannt = v.grund() == VertragErkennung.Grund.ERKANNT;
        Label name = new Label(v.name());
        name.getStyleClass().add("leben-wert");
        Label badge = new Label(erkannt ? VertragText.GRUND_ERKANNT : VertragText.GRUND_LAUFZEIT);
        badge.getStyleClass().addAll("badge", "badge-akzent");
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        Button nehmen = new Button(VertragText.UEBERNEHMEN);
        nehmen.getStyleClass().add("hauptknopf");
        javafx.scene.control.Tooltip.install(nehmen, TooltipFabrik.neu(erkannt ? VertragText.UEBERNEHMEN_ERKANNT_HILFE
                : VertragText.UEBERNEHMEN_LAUFZEIT_HILFE));
        nehmen.setOnAction(e -> {
            Long id = erkannt ? dienst.vertragVorschlagUebernehmen(profilId, v) : v.eintragId();
            aufbauen(); // ein übernommener Eintrag steht schon in den Finanzen, auch wenn das Fenster abgebrochen wird
            bearbeiten(id);
        });
        Button aus = new Button(VertragText.AUSBLENDEN);
        javafx.scene.control.Tooltip.install(aus, TooltipFabrik.neu(VertragText.AUSBLENDEN_HILFE));
        aus.setOnAction(e -> {
            dienst.vertragVorschlagAusblenden(profilId, v.schluessel());
            aufbauen();
        });
        HBox kopf = new HBox(8, name, luecke, badge, nehmen, aus);
        kopf.setAlignment(Pos.CENTER_LEFT);
        Label zeile = hinweis(VertragText.betragMonat(LebenRechnung.euro(v.betrag(), false)) + (erkannt ? "  ·  " + VertragText.seit(v.seit()) : ""));
        VBox karte = new VBox(4, kopf, zeile);
        karte.getStyleClass().add("glas-karte");
        karte.setMaxWidth(Double.MAX_VALUE);
        return karte;
    }

    /** Schmale Spalte rechts: Anzahl, Summe pro Monat und Jahr, nächste Frist, Zahl der Vorschläge. */
    private static VBox statistik(VertragSumme.Summe summe, int vorschlaege) {
        Label titel = new Label(VertragText.UEBERSICHT);
        titel.getStyleClass().add("abschnitt-titel");
        Label frist = new Label(VertragText.NAECHSTE_FRIST);
        frist.getStyleClass().add("kennzahl-titel");
        Label fristWert = new Label(summe.naechste() == null ? VertragText.KEINE_FRIST
                : summe.naechste().vertrag().name() + ": " + summe.naechste().text());
        fristWert.setWrapText(true);
        VBox box = new VBox(8, titel, wert(VertragText.anzahl(summe.anzahl())), wert(VertragText.betragMonat(LebenRechnung.euro(summe.proMonat(), false))),
                wert(VertragText.proJahr(LebenRechnung.euro(summe.proJahr(), false))), frist, fristWert, wert(VertragText.vorschlaege(vorschlaege)));
        box.getStyleClass().add("glas-karte");
        box.setMinWidth(260);
        box.setPrefWidth(260);
        box.setMaxWidth(260);
        box.setAlignment(Pos.TOP_LEFT);
        return box;
    }

    private static Label wert(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("leben-wert");
        return l;
    }

    private static VBox karte(BigDecimal betrag, VertragsFrist.Stand s, Consumer<Long> bearbeiten) {
        VertragsFrist.Vertrag v = s.vertrag();
        Label name = new Label(v.name());
        name.getStyleClass().add("leben-wert");
        Label badge = new Label((s.bald() ? Symbole.WARNUNG + " " : "") + s.text());
        badge.getStyleClass().addAll("badge", s.bald() ? "badge-warnung" : "badge-gedaempft");
        if (s.bald()) {
            javafx.scene.control.Tooltip.install(badge, TooltipFabrik.neu(VertragText.baldTooltip()));
        }
        Button knopf = Formularbausteine.symbolKnopf(Symbole.BEARBEITEN, VertragText.BEARBEITEN, Formularbausteine.SYMBOL_GRAU);
        knopf.setOnAction(e -> bearbeiten.accept(v.id()));
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox kopf = new HBox(8, name, luecke, badge, knopf);
        kopf.setAlignment(Pos.CENTER_LEFT);
        Label zeile = new Label(VertragText.betragMonat(LebenRechnung.euro(betrag, false)) + "  ·  "
                + VertragText.laufzeitBis(s.laufzeitEnde()) + "  ·  " + VertragText.frist(v.frist()));
        zeile.setWrapText(true);
        zeile.getStyleClass().add("optionen-erklaerung");
        VBox karte = new VBox(4, kopf, zeile);
        karte.getStyleClass().add("glas-karte");
        karte.setMaxWidth(Double.MAX_VALUE);
        return karte;
    }
}
