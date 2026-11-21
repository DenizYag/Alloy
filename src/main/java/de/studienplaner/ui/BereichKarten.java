package de.studienplaner.ui;

import de.studienplaner.service.AppBereich;
import de.studienplaner.service.AppBereiche;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Runde 9 (6a, 6c): „Wofür willst du die App nutzen?“ als große anklickbare Karten (Symbol, Titel, ein Satz), Mehrfachauswahl. Die Liste kommt
 * aus dem Register ({@link AppBereiche#abschaltbare()}, darunter je die Unterbereiche, z. B. die Teile von Lifestyle), nie fest im Fenster.
 * Ein Bereich, der einen anderen braucht (Lernen braucht Studium), ist ohne ihn grau und nennt den Grund im Tooltip.
 */
final class BereichKarten extends VBox {

    private final Set<String> gewaehlt = new LinkedHashSet<>();
    private final Map<String, VBox> karten = new LinkedHashMap<>();
    private final Consumer<Set<String>> geaendert;

    /** @param gewaehlt Schlüssel der Bereiche, die an sind; {@code geaendert} bekommt nach jedem Klick die neue Auswahl */
    BereichKarten(Set<String> gewaehlt, Consumer<Set<String>> geaendert) {
        super(8);
        this.geaendert = geaendert;
        this.gewaehlt.addAll(gewaehlt);
        FlowPane haupt = new FlowPane(8, 8);
        for (AppBereich b : AppBereiche.abschaltbare()) {
            VBox karte = karte(b, false);
            if (!AppBereiche.unterbereiche(b).isEmpty()) {
                HBox teile = new HBox(6);
                AppBereiche.unterbereiche(b).forEach(u -> teile.getChildren().add(karte(u, true)));
                karte.getChildren().add(teile);
            }
            haupt.getChildren().add(karte);
        }
        getChildren().add(haupt);
        aktualisieren();
    }

    private VBox karte(AppBereich b, boolean klein) {
        Label titel = new Label(b.name());
        titel.getStyleClass().add("bereich-karte-titel");
        VBox karte;
        if (klein) {
            karte = new VBox(2, titel);
        } else {
            SVGPath symbol = new SVGPath();
            symbol.setContent(b.symbol().pfad());
            symbol.getStyleClass().add("bereich-karte-symbol");
            Label satz = new Label(b.beschreibung());
            satz.setWrapText(true);
            satz.getStyleClass().add("bereich-karte-satz");
            karte = new VBox(4, new HBox(8, symbol, titel), satz);
        }
        karte.getStyleClass().addAll("bereich-karte", klein ? "bereich-karte-klein" : "bereich-karte-gross");
        karte.setAlignment(Pos.TOP_LEFT);
        karte.setOnMouseClicked(e -> {
            if (!karte.isDisabled()) {
                umschalten(b.schluessel());
                e.consume();
            }
        });
        karten.put(b.schluessel(), karte);
        return karte;
    }

    void umschalten(String schluessel) {
        if (!gewaehlt.remove(schluessel)) {
            gewaehlt.add(schluessel);
        }
        aktualisieren();
        geaendert.accept(gewaehlt());
    }

    private void aktualisieren() {
        Set<String> aus = aus();
        karten.forEach((k, karte) -> {
            AppBereich b = AppBereiche.nachSchluessel(k).orElseThrow();
            boolean fehlt = b.braucht().stream().anyMatch(n -> !gewaehlt.contains(n));
            karte.pseudoClassStateChanged(GEWAEHLT, gewaehlt.contains(k) && AppBereiche.wirksamAn(b, aus));
            karte.setDisable(fehlt);
            javafx.scene.control.Tooltip.install(karte, TooltipFabrik.neu(fehlt ? "Braucht " + String.join(", ", b.braucht().stream()
                    .map(n -> AppBereiche.nachSchluessel(n).map(AppBereich::name).orElse(n)).toList()) + "." : b.beschreibung()));
        });
    }

    private static final javafx.css.PseudoClass GEWAEHLT = javafx.css.PseudoClass.getPseudoClass("gewaehlt");

    /** Die gewählten Bereiche (Schlüssel). */
    Set<String> gewaehlt() {
        return Set.copyOf(gewaehlt);
    }

    /** Die ausgeschalteten Bereiche, wie sie gespeichert werden (alle abschaltbaren und Unterbereiche, die nicht gewählt sind). */
    Set<String> aus() {
        Set<String> aus = new LinkedHashSet<>();
        for (AppBereich b : BereicheAbschnitt.mitUnterbereichen()) {
            if (!gewaehlt.contains(b.schluessel())) {
                aus.add(b.schluessel());
            }
        }
        return aus;
    }
}
