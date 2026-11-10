package de.studienplaner.ui;

import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.NachholenService;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.layout.Region;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Der Reiter "Heute" im Lern-Planer: Fortschritt des aktiven Plans und der Lage von heute, darunter die überfälligen Einheiten mit dem Knopf
 * "Überfälliges nachholen" (Vorschau und Bestätigung im {@link NachholenDialog}). Die Seite zeigt nur an und ruft den {@link NachholenService}; nichts
 * wird verschoben, ohne dass der Nutzer es bestätigt.
 */
final class LernplanHeuteAnsicht extends VBox {

    private final NachholenService service;
    private final Long profilId;
    private final Supplier<LocalDate> heute;
    private final Supplier<javafx.stage.Window> fenster;
    private final Label fortschritt = new Label();
    private final Label heuteZeile = new Label();
    private final TableView<NachholenService.Ueberfaellig> tabelle = new TableView<>();
    private final Button nachholen = new Button(LernHeuteText.NACHHOLEN);
    private final Formularbausteine.GrundKnopf nachholenGrund = new Formularbausteine.GrundKnopf(nachholen);

    LernplanHeuteAnsicht(NachholenService service, Long profilId, Supplier<LocalDate> heute, Supplier<javafx.stage.Window> fenster) {
        super(10);
        this.service = service;
        this.profilId = profilId;
        this.heute = heute;
        this.fenster = fenster;
        setPadding(new Insets(15));

        fortschritt.setWrapText(true);
        heuteZeile.setWrapText(true);
        fortschritt.setMinHeight(Region.USE_PREF_SIZE);
        heuteZeile.setMinHeight(Region.USE_PREF_SIZE);
        tabelle.getColumns().add(spalte(LernHeuteText.SPALTE_MODUL, 150, u -> u.modul()));
        tabelle.getColumns().add(spalte(LernHeuteText.SPALTE_EINHEIT, 200, u -> u.titel()));
        tabelle.getColumns().add(spalte(LernHeuteText.SPALTE_GEPLANT, 110, u -> LernHeuteText.tag(u.datum())));
        tabelle.getColumns().add(spalte(LernHeuteText.SPALTE_TAGE, 90, u -> LernHeuteText.tageUeberfaellig(ChronoUnit.DAYS.between(u.datum(), this.heute.get()))));
        tabelle.getColumns().add(spalte(LernHeuteText.SPALTE_PRUEFUNG, 110, u -> LernHeuteText.tag(u.pruefung())));
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.setPlaceholder(new Label(LernHeuteText.NICHTS_UEBERFAELLIG));
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        nachholenGrund.setHinweis(LernHeuteText.NACHHOLEN_TIPP);
        nachholen.setOnAction(event -> NachholenDialog.zeigen(this.fenster.get(), service, profilId, Fortschrittsmelder::melden));
        Fortschrittsmelder.binden(this, this::neuLaden); // Haken in Karte oder Kalender und das Nachholen rechnen den Reiter sofort neu
        Label ueberschrift = Formularbausteine.ueberschrift(LernHeuteText.REITER_HEUTE);
        HBox kopf = new HBox(10, Formularbausteine.erklaertesLabel(LernHeuteText.UEBERFAELLIG, LernHeuteText.UEBERFAELLIG_TIPP));
        getChildren().addAll(ueberschrift, fortschritt, heuteZeile, kopf, tabelle, nachholenGrund);
        neuLaden();
    }

    private static TableColumn<NachholenService.Ueberfaellig, String> spalte(String titel, double breite,
                                                                           Function<NachholenService.Ueberfaellig, String> wert) {
        TableColumn<NachholenService.Ueberfaellig, String> s = new TableColumn<>(titel);
        s.setCellValueFactory(z -> new ReadOnlyStringWrapper(wert.apply(z.getValue())));
        s.setMinWidth(breite);
        s.setPrefWidth(breite);
        s.setSortable(false);
        s.setReorderable(false);
        return s;
    }

    /** Lädt alles neu (nach dem Verschieben und beim Öffnen des Reiters). */
    void neuLaden() {
        NachholenService.Fortschritt f = service.fortschritt(profilId);
        fortschritt.setText(f.aktiverPlan() ? f.planName() + ": " + f.text() : LernHeuteText.KEIN_PLAN);
        heuteZeile.setText(LernHeuteText.heuteZeile(f.heuteGeplant(), f.heuteErledigt()));
        List<NachholenService.Ueberfaellig> offen = service.ueberfaellige(profilId);
        tabelle.getItems().setAll(offen); // "Überfälliges nachholen" bleibt klickbar: ohne Überfälliges sagt die Vorschau "Nichts zu verteilen."
    }

    // ---------- für Tests ----------

    TableView<NachholenService.Ueberfaellig> tabelleFuerTest() {
        return tabelle;
    }

    String fortschrittFuerTest() {
        return fortschritt.getText();
    }

    boolean nachholenGesperrtFuerTest() {
        return nachholen.isDisabled();
    }

    void nachholenOeffnenFuerTest() {
        nachholen.fire();
    }
}
