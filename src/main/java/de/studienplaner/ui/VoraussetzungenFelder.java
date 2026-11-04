package de.studienplaner.ui;

import de.studienplaner.service.VoraussetzungText;
import de.studienplaner.service.Voraussetzungen;
import de.studienplaner.service.VoraussetzungenDetail;
import de.studienplaner.service.VoraussetzungenDetail.Ziel;
import de.studienplaner.service.VoraussetzungenEingabe;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Baustein im Modul-Formular: der einklappbare Abschnitt "Verbindliche Voraussetzungen". Darin steht die Liste der gewählten Module
 * (Chips mit ✕), ein Dropdown "Modul hinzufügen" (jedes gewählte Modul ist eine eigene Voraussetzung, alle müssen erfüllt sein)
 * und darunter "Mindestens bestandene LP". Im Formular gibt es keine Wörter "und" oder "oder". Alte Gruppen mit mehreren Modulen
 * (Altdaten) bleiben lesbar: Sie stehen als ein schreibgeschützter Chip "A oder B" in der Liste und lassen sich nur mit ✕ ganz
 * entfernen. Regeln und Texte stehen im Service ({@link Voraussetzungen}, {@link VoraussetzungText}); hier wird nur angezeigt. Der
 * Rückruf läuft erst nach dem vollständigen Aufbau ({@code bereit}) und nie beim Laden.
 */final class VoraussetzungenFelder {

    private final TitledPane abschnitt = new TitledPane();
    private final VBox zeilenBox = new VBox(4);
    private final VBox neueZeileBox = new VBox();
    private final Label leer = new Label(VoraussetzungText.KEINE);
    private final TextField mindestLp = Formularbausteine.optionalesZahlenfeld();
    private final Label fehlerText = new Label();
    private final Label kreisText = new Label(VoraussetzungText.KREIS);
    private final Runnable geaendert;
    private final Function<List<List<Long>>, Boolean> bildetKreis;

    // Die Zeilen: je Zeile die Alternativen (ODER); zwischen den Zeilen gilt UND.
    private final List<List<Ziel>> zeilen = new ArrayList<>();
    private List<Ziel> kandidaten = List.of();
    private Long eigenesModul;
    private boolean laedt;
    private boolean bereit;

    /**
     * @param geaendert   Rückruf nach einer Änderung (Freigabe von "Speichern" neu bewerten)
     * @param bildetKreis fragt den Service, ob die gewählten Zeilen einen Kreis bilden (nur ein Hinweis)
     */
    VoraussetzungenFelder(Runnable geaendert, Function<List<List<Long>>, Boolean> bildetKreis) {
        this.geaendert = geaendert;
        this.bildetKreis = bildetKreis;
        abschnitt.setText(VoraussetzungText.ABSCHNITT);
        abschnitt.setAnimated(false);
        abschnitt.setExpanded(false);

        Label erklaerung = new Label(VoraussetzungText.ERKLAERUNG);
        erklaerung.setWrapText(true);
        erklaerung.setMinHeight(Region.USE_PREF_SIZE);
        erklaerung.getStyleClass().add("voraussetzung-erklaerung");
        leer.getStyleClass().add("voraussetzung-leer");
        Formularbausteine.optional(mindestLp, VoraussetzungText.tippMindestCp());
        mindestLp.textProperty().addListener((eigenschaft, vorher, jetzt) -> {
            hinweiseAktualisieren();
            melden();
        });
        for (Label text : List.of(fehlerText, kreisText)) {
            text.setWrapText(true);
            text.setMinHeight(Region.USE_PREF_SIZE);
        }
        fehlerText.getStyleClass().add("plausi-fehler");
        kreisText.getStyleClass().add("plausi-hinweis");

        VBox inhalt = new VBox(8, erklaerung, leer, zeilenBox, neueZeileBox,
                KalenderFormular.feld(VoraussetzungText.mindestCp(), mindestLp), fehlerText, kreisText);
        abschnitt.setContent(inhalt);
        neuBauen();
        bereit = true;
    }

    /** Der einklappbare Abschnitt für das Formular. */
    TitledPane abschnitt() {
        return abschnitt;
    }

    /** Füllt den Abschnitt (kein Rückruf): neues Modul = leer; sonst die gespeicherten Voraussetzungen; klappt auf, wenn etwas drinsteht. */
    void laden(Long eigenesModulId, List<Ziel> alleModule, VoraussetzungenDetail detail) {
        laedt = true;
        try {
            this.eigenesModul = eigenesModulId;
            this.kandidaten = alleModule;
            zeilen.clear();
            detail.gruppen().forEach(g -> zeilen.add(new ArrayList<>(g)));
            mindestLp.setText(detail.mindestCp() == null ? "" : String.valueOf(detail.mindestCp()));
            abschnitt.setExpanded(!detail.istLeer());
            neuBauen();
        } finally {
            laedt = false;
        }
    }

    void leeren(List<Ziel> alleModule) {
        laden(null, alleModule, VoraussetzungenDetail.LEER);
    }

    /** Die Eingabe für den Service (Ids je Zeile, Schwelle oder null). */
    VoraussetzungenEingabe eingabe() {
        return new VoraussetzungenEingabe(idListen(), schwelle());
    }

    /** Alle Eingaben als Text für den Vergleich "geändert?"; die Reihenfolge der Zeilen und Module ist egal. */
    String stand() {
        return idListen().stream().map(g -> g.stream().sorted().map(String::valueOf).collect(Collectors.joining(",")))
                .sorted().collect(Collectors.joining("|")) + ";" + (mindestLp.getText() == null ? "" : mindestLp.getText().strip());
    }

    /** Der Grund, warum die Eingaben unmöglich sind (z. B. Schwelle 0); null = möglich. */
    String fehler() {
        Integer schwelle = schwelle();
        return schwelle != null && (schwelle < 1 || schwelle > Voraussetzungen.MAX_CP) ? VoraussetzungText.schwelleBereich() : null;
    }

    // ---------- für den Aufbau-Test ----------

    /** Wählt im Dropdown "Modul hinzufügen": das Modul wird eine eigene Voraussetzung. */
    void modulWaehlenFuerTest(Ziel ziel) {
        neueZeile(ziel);
    }

    /** Die Module, die das Dropdown "Modul hinzufügen" anbietet. */
    List<Ziel> angeboteneModuleFuerTest() {
        return angebote();
    }

    void schwelleSetzenFuerTest(String text) {
        mindestLp.setText(text);
    }

    /** Die Voraussetzungen als Ids (je Eintrag eine Gruppe; Altdaten können mehrere Module enthalten). */
    List<List<Long>> zeilenFuerTest() {
        return idListen();
    }

    String fehlerTextFuerTest() {
        return fehlerText.isVisible() ? fehlerText.getText() : "";
    }

    boolean kreisHinweisFuerTest() {
        return kreisText.isVisible();
    }

    String leerTextFuerTest() {
        return leer.isVisible() ? leer.getText() : "";
    }

    /** Entfernt den Eintrag mit dem Index wie das ✕ am Chip. */
    void chipEntfernenFuerTest(int index) {
        zeilen.remove(index);
        neuBauen();
        melden();
    }

    /** Die Texte der Chips in der Liste (eine Alt-Gruppe als "A oder B"). */
    List<String> chipsFuerTest() {
        List<String> texte = new ArrayList<>();
        for (Node n : zeilenBox.lookupAll(".voraussetzung-chip")) {
            texte.add(((Label) ((HBox) n).getChildren().get(0)).getText());
        }
        return texte;
    }

    /** Alle Beschriftungen im Abschnitt (um zu prüfen, dass das Formular kein "und" oder "oder" zeigt). */
    String alleTexteFuerTest() {
        StringBuilder sb = new StringBuilder();
        for (Node n : abschnitt.getContent().lookupAll("*")) {
            if (n instanceof Label l && l.getText() != null) {
                sb.append(l.getText()).append('|');
            }
        }
        return sb.toString();
    }

    // ---------- Aufbau ----------

    private void melden() {
        if (bereit && !laedt) {
            geaendert.run();
        }
    }

    private Integer schwelle() {
        String text = mindestLp.getText() == null ? "" : mindestLp.getText().strip();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException zuGross) {
            return Integer.MAX_VALUE; // gilt als unmöglich (über der Obergrenze)
        }
    }

    private List<List<Long>> idListen() {
        return zeilen.stream().map(g -> g.stream().map(Ziel::id).toList()).filter(g -> !g.isEmpty()).toList();
    }

    private boolean gewaehlt(Ziel ziel) {
        return zeilen.stream().anyMatch(g -> g.contains(ziel));
    }

    /** Alle Module des Profils, die noch nicht gewählt sind (das Modul selbst nie), nach Name. */
    private List<Ziel> angebote() {
        return kandidaten.stream().filter(z -> !z.id().equals(eigenesModul) && !gewaehlt(z))
                .sorted(Comparator.comparing(Ziel::name)).toList();
    }

    private void neueZeile(Ziel ziel) {
        if (ziel != null && !gewaehlt(ziel)) {
            List<Ziel> zeile = new ArrayList<>();
            zeile.add(ziel);
            zeilen.add(zeile);
            neuBauen();
            melden();
        }
    }

    /** Baut die Liste neu auf (nach jeder Änderung); die Eingabefelder bleiben stehen. */
    private void neuBauen() {
        zeilenBox.getChildren().clear();
        FlowPane chips = new FlowPane(6, 6);
        for (List<Ziel> zeile : zeilen) {
            // Normalfall: ein Modul. Eine Alt-Gruppe mit mehreren Modulen steht lesbar als "A oder B" und geht nur ganz weg.
            Label name = new Label(VoraussetzungText.zeile(zeile.stream().map(Ziel::name).toList()));
            Button weg = new Button("✕");
            weg.getStyleClass().add("voraussetzung-chip-x");
            weg.setTooltip(TooltipFabrik.neu(VoraussetzungText.MODUL_ENTFERNEN));
            weg.setOnAction(event -> {
                zeilen.remove(zeile);
                neuBauen();
                melden();
            });
            HBox chip = new HBox(4, name, weg);
            chip.setAlignment(Pos.CENTER_LEFT);
            chip.getStyleClass().add("voraussetzung-chip");
            chips.getChildren().add(chip);
        }
        if (!zeilen.isEmpty()) {
            zeilenBox.getChildren().add(chips);
        }
        neueZeileBox.getChildren().setAll(auswahl(VoraussetzungText.MODUL_HINZUFUEGEN, null, this::neueZeile));
        Formularbausteine.sichtbar(leer, zeilen.isEmpty());
        hinweiseAktualisieren();
    }

    /** Ein Dropdown mit den noch wählbaren Modulen; die Wahl ruft {@code aktion} (danach wird alles neu gebaut). */
    private ComboBox<Ziel> auswahl(String platzhalter, String tooltip, java.util.function.Consumer<Ziel> aktion) {
        ComboBox<Ziel> box = new ComboBox<>();
        box.getItems().setAll(angebote());
        Formularbausteine.platzhalterAuswahl(box, box.getItems().isEmpty() ? VoraussetzungText.KEINE_MODULE : platzhalter);
        box.setDisable(box.getItems().isEmpty());
        box.setMaxWidth(Double.MAX_VALUE);
        if (tooltip != null) {
            box.setTooltip(TooltipFabrik.neu(tooltip));
        }
        box.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Ziel ziel) {
                return ziel == null ? "" : ziel.auswahlText();
            }

            @Override
            public Ziel fromString(String text) {
                return null;
            }
        });
        box.setOnAction(event -> aktion.accept(box.getValue()));
        return box;
    }

    /** Fehler (unmögliche Schwelle) und Hinweis (Kreis) unter den Feldern. */
    private void hinweiseAktualisieren() {
        String fehler = fehler();
        fehlerText.setText(fehler == null ? "" : fehler);
        Formularbausteine.sichtbar(fehlerText, fehler != null);
        FehlerZelle.setzen(mindestLp, false);
        if (fehler != null) {
            FehlerZelle.setzen(mindestLp, true);
        }
        boolean kreis;
        try {
            kreis = Boolean.TRUE.equals(bildetKreis.apply(idListen()));
        } catch (RuntimeException unbekannt) {
            kreis = false; // nur ein Hinweis: bei einem Fehler keiner
        }
        Formularbausteine.sichtbar(kreisText, kreis);
    }
}
