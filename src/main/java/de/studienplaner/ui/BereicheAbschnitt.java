package de.studienplaner.ui;

import de.studienplaner.service.AppBereich;
import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.BereichText;
import de.studienplaner.service.EinstellungService;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Der Abschnitt „Bereiche“ am Ende der Seite „Anzeige“ der Einstellungen: eine Zeile je abschaltbarem Bereich aus dem Register
 * ({@link AppBereiche}), gebaut wie die übrigen Optionen dort (Abschnittskopf, Raster, Titel mit ?-Erklärung, Schalter rechts). Eine
 * Änderung speichert sofort ({@link EinstellungService#bereichSetzen}) und meldet sich beim Fenster (grüne Meldung, Leiste und Menü
 * folgen). Gesperrte Schalter (ein Bereich fehlt, oder es wäre keiner mehr an) sind grau, der Grund steht im Tooltip. Wie überall in
 * „Anzeige“ steht die Erklärung nur im ?-Tooltip (auch: Ausgeschaltete Bereiche behalten ihre Daten).
 */
final class BereicheAbschnitt extends VBox {

    private final EinstellungService service;
    private final Long profilId;
    private final Consumer<String> geaendert;
    private final Map<String, SchalterZelle> schalter = new LinkedHashMap<>();
    private final Map<String, StackPane> schalterPlatz = new LinkedHashMap<>();
    // true, solange die Werte nur angezeigt werden: Dann speichert ein Umschalten nichts.
    private boolean laedt;

    /** @param geaendert bekommt nach jedem gespeicherten Umschalten die grüne Meldung (das Fenster zeigt sie und passt Leiste und Menü an) */
    BereicheAbschnitt(EinstellungService service, Long profilId, Consumer<String> geaendert) {
        super(4);
        this.service = service;
        this.profilId = profilId;
        this.geaendert = geaendert;
        GridPane raster = OptionenAnsicht.rasterErzeugen();
        int zeile = 0;
        for (AppBereich bereich : mitUnterbereichen()) {
            // wie jede Option in "Anzeige": Titel mit "?", die Erklärung (samt Hinweis auf die Daten) nur im Tooltip, kein grauer Text
            Node titel = Formularbausteine.erklaert(Formularbausteine.beschriftung(bereich.name()), BereichText.erklaerung(bereich.beschreibung(),
                    AppBereiche.festeNamen()));
            if (AppBereiche.oberbereich(bereich).isPresent()) {
                titel.getStyleClass().add("unterbereich"); // Runde 9: Teile von Lifestyle eingerückt
            }
            GridPane.setValignment(titel, VPos.CENTER);
            raster.add(titel, 0, zeile);
            raster.add(schalterPlatz(bereich), 1, zeile);
            zeile++;
        }
        getChildren().addAll(Formularbausteine.abschnittskopf(BereichText.ABSCHNITT), raster);
        werteLaden();
    }

    private StackPane schalterPlatz(AppBereich bereich) {
        SchalterZelle zelle = new SchalterZelle();
        zelle.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!laedt) {
                umschalten(bereich, jetzt);
            }
        });
        schalter.put(bereich.schluessel(), zelle);
        // Der Platz um den Schalter trägt den Tooltip: Ein gesperrter (grauer) Schalter bekommt selbst keine Maus, sein Grund bleibt lesbar.
        StackPane platz = new StackPane(zelle);
        platz.setPickOnBounds(true);
        platz.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        platz.setMaxWidth(Region.USE_PREF_SIZE);
        schalterPlatz.put(bereich.schluessel(), platz);
        return platz;
    }

    private void umschalten(AppBereich bereich, boolean an) {
        try {
            // Der neue Zustand gilt sofort für alles, was danach gebaut wird (Register), auch für diese Seite.
            AppBereiche.ausSetzen(service.bereichSetzen(profilId, bereich.schluessel(), an));
            werteLaden();
            geaendert.accept(BereichText.geschaltet(bereich.name(), an));
        } catch (IllegalArgumentException gesperrt) {
            werteLaden(); // der Schalter springt zurück; der Grund steht als Blase am Schalter (nie im Statusband)
            FehlerKonzept.amFeld(schalter.get(bereich.schluessel()), gesperrt.getMessage(), schalter.get(bereich.schluessel()));
        }
    }

    /** Zeigt die wirksamen Werte (Lernen steht aus, solange Studium aus ist) und sperrt, was nicht umgeschaltet werden darf. */
    private void werteLaden() {
        laedt = true;
        Set<String> aus = service.bereicheAus(profilId);
        for (AppBereich bereich : mitUnterbereichen()) {
            SchalterZelle zelle = schalter.get(bereich.schluessel());
            boolean an = AppBereiche.wirksamAn(bereich, aus);
            zelle.setSelected(an);
            java.util.Optional<String> grund = AppBereiche.sperrgrund(bereich, aus);
            zelle.setDisable(grund.isPresent());
            zelle.setMouseTransparent(grund.isPresent());
            StackPane platz = schalterPlatz.get(bereich.schluessel());
            if (platz.getProperties().get("javafx.scene.control.Tooltip") instanceof Tooltip alt) {
                Tooltip.uninstall(platz, alt);
            }
            Tooltip.install(platz, TooltipFabrik.geteilt(grund.orElse(BereichText.schalterTipp(bereich.name(), an))));
        }
        laedt = false;
    }

    /** Runde 9: die Hauptbereiche, jeder gefolgt von seinen Unterbereichen. */
    static java.util.List<AppBereich> mitUnterbereichen() {
        java.util.List<AppBereich> liste = new java.util.ArrayList<>();
        for (AppBereich b : AppBereiche.abschaltbare()) {
            liste.add(b);
            liste.addAll(AppBereiche.unterbereiche(b));
        }
        return liste;
    }

    /** Der Schalter eines Bereichs (Tests). */
    SchalterZelle schalterFuerTest(String schluessel) {
        return schalter.get(schluessel);
    }

    /** Der Text des Tooltips am Schalter eines Bereichs (Tests). */
    String tooltipFuerTest(String schluessel) {
        Object t = schalterPlatz.get(schluessel).getProperties().get("javafx.scene.control.Tooltip");
        return t instanceof Tooltip tooltip ? tooltip.getText() : null;
    }
}
