package de.studienplaner.ui;

import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EinstellungService.OptionsZeile;
import de.studienplaner.service.Option;
import de.studienplaner.service.OptionenText;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Die Seite "Allgemeine Optionen": Einstellungen pro Profil in den Blöcken Kalender, Anzeige und Daten. Jede Änderung wird
 * sofort gespeichert (Meldung "Gespeichert."), es gibt keinen Speichern-Knopf und deshalb keine offene Eingabe, die man
 * beim Verlassen retten müsste. Alle Werte, Standardwerte und Texte kommen aus {@link Option}, {@link EinstellungService} und
 * {@link OptionenText}; Farben und Größen stehen in studienplaner.css.
 */
final class OptionenAnsicht extends VBox {

    private final EinstellungService service;
    private final Long profilId;
    private final Runnable geaendert;
    private final Map<Option, ComboBox<Integer>> auswahlen = new LinkedHashMap<>();
    private final Formularbausteine.GrundKnopf zuruecksetzen;
    // true, solange die Werte nur angezeigt werden: Dann speichert eine Wertänderung nichts.
    private boolean laedt;

    OptionenAnsicht(EinstellungService service, Long profilId) {
        this(service, profilId, () -> { });
    }

    /** @param stineImport öffnet den Import-Ablauf (Knopf "Aus Stine importieren") */
    OptionenAnsicht(EinstellungService service, Long profilId, Runnable stineImport) {
        this(service, profilId, stineImport, () -> { });
    }

    /** @param geaendert läuft nach jeder gespeicherten Änderung (z. B. blendet die Leiste die Tipps ein oder aus) */
    OptionenAnsicht(EinstellungService service, Long profilId, Runnable stineImport, Runnable geaendert) {
        super(8);
        this.geaendert = geaendert;
        this.service = service;
        this.profilId = profilId;
        getStyleClass().add("optionen-seite");
        setPadding(new Insets(15));

        Button knopf = new Button(OptionenText.ZURUECKSETZEN);
        knopf.setOnAction(event -> zuruecksetzen());
        zuruecksetzen = new Formularbausteine.GrundKnopf(knopf);

        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox kopf = new HBox(10, Formularbausteine.ueberschrift(OptionenText.SEITE), abstand, zuruecksetzen);
        kopf.setAlignment(Pos.CENTER_LEFT);
        getChildren().add(kopf);

        for (Option.Gruppe gruppe : Option.Gruppe.values()) {
            getChildren().add(Formularbausteine.abschnittskopf(OptionenText.gruppe(gruppe)));
            GridPane raster = rasterErzeugen();
            int zeile = 0;
            for (Option option : Option.values()) {
                if (option.getGruppe() == gruppe) {
                    raster.add(textSpalte(OptionenText.bezeichnung(option), OptionenText.erklaerung(option),
                            OptionenText.standard(option)), 0, zeile);
                    raster.add(auswahlFuer(option), 1, zeile);
                    zeile++;
                }
            }
            getChildren().add(raster);
        }

        getChildren().add(Formularbausteine.abschnittskopf(OptionenText.GRUPPE_DATEN));
        GridPane daten = rasterErzeugen();
        Button stine = new Button(OptionenText.STINE_KNOPF);
        stine.setOnAction(event -> stineImport.run());
        // Das Info-Symbol steht am Ende der Beschreibungszeile, ohne eigenen Text.
        HBox beschreibung = new HBox(6, grauerText(OptionenText.STINE_ERKLAERUNG), InfoHinweis.symbol(OptionenText.STINE_INFO_TIPP));
        beschreibung.setAlignment(Pos.CENTER_LEFT);
        beschreibung.getStyleClass().add("optionen-stine-beschreibung");
        VBox stineText = new VBox(2, Formularbausteine.beschriftung(OptionenText.STINE_TITEL), beschreibung);
        GridPane.setValignment(stineText, VPos.TOP);
        daten.add(stineText, 0, 0);
        daten.add(stine, 1, 0);
        getChildren().add(daten);

        Region fuellung = new Region();
        VBox.setVgrow(fuellung, Priority.ALWAYS);
        getChildren().addAll(fuellung, InfoHinweis.tippZeile(OptionenText.TIPP));

        werteLaden();
    }

    private static GridPane rasterErzeugen() {
        GridPane raster = new GridPane();
        raster.setHgap(24);
        raster.setVgap(12);
        ColumnConstraints links = new ColumnConstraints();
        links.setPrefWidth(480);
        links.setMaxWidth(480);
        ColumnConstraints rechts = new ColumnConstraints();
        rechts.setPrefWidth(200);
        raster.getColumnConstraints().addAll(links, rechts);
        return raster;
    }

    /** Beschriftung, kurze Erklärung und (falls vorhanden) der Standardwert in einer Spalte. */
    private static VBox textSpalte(String bezeichnung, String erklaerung, String standard) {
        VBox spalte = new VBox(2, Formularbausteine.beschriftung(bezeichnung), grauerText(erklaerung));
        if (standard != null) {
            spalte.getChildren().add(grauerText(standard));
        }
        GridPane.setValignment(spalte, VPos.TOP);
        return spalte;
    }

    private static Label grauerText(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("optionen-erklaerung");
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    private ComboBox<Integer> auswahlFuer(Option option) {
        ComboBox<Integer> box = new ComboBox<>();
        box.getItems().setAll(option.getErlaubt());
        box.getStyleClass().add("optionen-auswahl");
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer wert) {
                return wert == null ? "" : OptionenText.wert(option, wert);
            }

            @Override
            public Integer fromString(String text) {
                return null;
            }
        });
        box.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!laedt && jetzt != null) {
                speichern(option, jetzt);
            }
        });
        // Die Erklärung der Option steht auch als Tooltip am Dropdown.
        box.setTooltip(TooltipFabrik.neu(OptionenText.erklaerung(option)));
        auswahlen.put(option, box);
        return box;
    }

    private void speichern(Option option, int wert) {
        try {
            service.setzen(profilId, option, wert);
            einheitUebernehmen();
            geaendert.run();
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, OptionenText.GESPEICHERT);
        } catch (IllegalArgumentException e) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, e.getMessage());
        }
        werteLaden();
    }

    private void zuruecksetzen() {
        if (Formularbausteine.bestaetigen(OptionenText.RUECKFRAGE_TITEL, OptionenText.RUECKFRAGE_TEXT,
                OptionenText.RUECKFRAGE_JA)) {
            service.zuruecksetzen(profilId);
            einheitUebernehmen();
            geaendert.run();
            werteLaden();
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, OptionenText.ZURUECKGESETZT);
        }
    }

    /** Die gewählte Bezeichnung der Punkte gilt sofort für alle danach geöffneten Ansichten (Leistungseinheit). */
    private void einheitUebernehmen() {
        Leistungseinheit.setzen(service.einheit(profilId));
    }

    /** Zeigt die geltenden Werte; der Knopf "Auf Standard zurücksetzen" ist gesperrt, solange alles auf dem Standard steht. */
    private void werteLaden() {
        laedt = true;
        List<OptionsZeile> zeilen = service.alle(profilId);
        boolean alleStandard = true;
        for (OptionsZeile zeile : zeilen) {
            auswahlen.get(zeile.option()).setValue(zeile.wert());
            alleStandard &= zeile.istStandard();
        }
        zuruecksetzen.setGrund(alleStandard ? OptionenText.SCHON_STANDARD : null);
        laedt = false;
    }
}
