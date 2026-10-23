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
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Baustein im Modul-Formular: der einklappbare Abschnitt "Verbindliche Voraussetzungen". Je Gruppe ein Block mit den gewählten
 * Modulen als Chips mit ✕ (dazwischen "oder") und einem Dropdown "Modul hinzufügen" (nur Module des Profils, ohne das Modul selbst
 * und ohne schon gewählte); zwischen den Blöcken steht "und"; darunter "Mindestens bestandene CP". Regeln und Texte stehen im
 * Service ({@link Voraussetzungen}, {@link VoraussetzungText}); hier wird nur angezeigt. Der Rückruf läuft erst nach dem vollständigen
 * Aufbau ({@code bereit}) und nie beim Laden.
 */
final class VoraussetzungenFelder {

    private final TitledPane abschnitt = new TitledPane();
    private final VBox gruppenBox = new VBox(6);
    private final Label leer = new Label(VoraussetzungText.KEINE);
    private final Button gruppeNeu = new Button(VoraussetzungText.GRUPPE_HINZUFUEGEN);
    private final TextField mindestCp = Formularbausteine.optionalesZahlenfeld();
    private final Label fehlerText = new Label();
    private final Label kreisText = new Label(VoraussetzungText.KREIS);
    private final Runnable geaendert;
    private final Function<List<List<Long>>, Boolean> bildetKreis;

    private final List<List<Ziel>> gruppen = new ArrayList<>();
    private List<Ziel> kandidaten = List.of();
    private Long eigenesModul;
    private boolean laedt;
    private boolean bereit;

    /**
     * @param geaendert  Rückruf nach einer Änderung (Freigabe von "Speichern" neu bewerten)
     * @param bildetKreis fragt den Service, ob die gewählten Gruppen einen Kreis bilden (nur ein Hinweis)
     */
    VoraussetzungenFelder(Runnable geaendert, Function<List<List<Long>>, Boolean> bildetKreis) {
        this.geaendert = geaendert;
        this.bildetKreis = bildetKreis;
        abschnitt.setText(VoraussetzungText.ABSCHNITT);
        abschnitt.setAnimated(false);
        abschnitt.setExpanded(false);

        Label ueberschrift = Formularbausteine.beschriftung(VoraussetzungText.SETZT_VORAUS);
        ueberschrift.setTooltip(new Tooltip(VoraussetzungText.TIPP_SETZT_VORAUS));
        leer.getStyleClass().add("voraussetzung-leer");
        gruppeNeu.setTooltip(new Tooltip(VoraussetzungText.TIPP_GRUPPEN));
        gruppeNeu.setOnAction(event -> {
            gruppen.add(new ArrayList<>());
            neuBauen();
            melden();
        });
        Formularbausteine.optional(mindestCp, VoraussetzungText.TIPP_MINDEST_CP);
        mindestCp.textProperty().addListener((eigenschaft, vorher, jetzt) -> {
            hinweiseAktualisieren();
            melden();
        });
        for (Label text : List.of(fehlerText, kreisText)) {
            text.setWrapText(true);
            text.setMinHeight(Region.USE_PREF_SIZE);
        }
        fehlerText.getStyleClass().add("plausi-fehler");
        kreisText.getStyleClass().add("plausi-hinweis");

        VBox inhalt = new VBox(8, ueberschrift, leer, gruppenBox, gruppeNeu,
                KalenderFormular.feld(VoraussetzungText.MINDEST_CP, mindestCp), fehlerText, kreisText);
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
            gruppen.clear();
            detail.gruppen().forEach(g -> gruppen.add(new ArrayList<>(g)));
            mindestCp.setText(detail.mindestCp() == null ? "" : String.valueOf(detail.mindestCp()));
            abschnitt.setExpanded(!detail.istLeer());
            neuBauen();
        } finally {
            laedt = false;
        }
    }

    void leeren(List<Ziel> alleModule) {
        laden(null, alleModule, VoraussetzungenDetail.LEER);
    }

    /** Die Eingabe für den Service (Ids der Gruppen, Schwelle oder null). */
    VoraussetzungenEingabe eingabe() {
        return new VoraussetzungenEingabe(idListen(), schwelle());
    }

    /** Alle Eingaben als Text für den Vergleich "geändert?"; die Reihenfolge der Gruppen und Module ist egal. */
    String stand() {
        return idListen().stream().map(g -> g.stream().sorted().map(String::valueOf).collect(Collectors.joining(",")))
                .sorted().collect(Collectors.joining("|")) + ";" + (mindestCp.getText() == null ? "" : mindestCp.getText().strip());
    }

    /** Der Grund, warum die Eingaben unmöglich sind (z. B. Schwelle 0); null = möglich. */
    String fehler() {
        Integer schwelle = schwelle();
        return schwelle != null && (schwelle < 1 || schwelle > Voraussetzungen.MAX_CP) ? VoraussetzungText.SCHWELLE_BEREICH : null;
    }

    // ---------- für den Aufbau-Test ----------

    /** Wählt ein Modul in der letzten Gruppe (legt sie an, wenn es keine gibt), wie das Dropdown. */
    void modulWaehlenFuerTest(Ziel ziel) {
        if (gruppen.isEmpty()) {
            gruppen.add(new ArrayList<>());
        }
        hinzufuegen(gruppen.get(gruppen.size() - 1), ziel);
    }

    void gruppeHinzufuegenFuerTest() {
        gruppeNeu.fire();
    }

    void schwelleSetzenFuerTest(String text) {
        mindestCp.setText(text);
    }

    /** Die Auswahlen aller Dropdowns (je Gruppe die angebotenen Module). */
    List<List<Ziel>> angeboteneModuleFuerTest() {
        List<List<Ziel>> liste = new ArrayList<>();
        for (Node block : gruppenBox.getChildren()) {
            if (block instanceof VBox gruppe) {
                gruppe.lookupAll(".combo-box").stream().filter(n -> n instanceof ComboBox<?>)
                        .forEach(n -> liste.add(new ArrayList<>(zielItems((ComboBox<?>) n))));
            }
        }
        return liste;
    }

    @SuppressWarnings("unchecked")
    private static List<Ziel> zielItems(ComboBox<?> box) {
        return (List<Ziel>) box.getItems();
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

    int gruppenAnzahlFuerTest() {
        return gruppen.size();
    }

    // ---------- Aufbau ----------

    private void melden() {
        if (bereit && !laedt) {
            geaendert.run();
        }
    }

    private Integer schwelle() {
        String text = mindestCp.getText() == null ? "" : mindestCp.getText().strip();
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
        return gruppen.stream().map(g -> g.stream().map(Ziel::id).toList()).filter(g -> !g.isEmpty()).toList();
    }

    private void hinzufuegen(List<Ziel> gruppe, Ziel ziel) {
        if (ziel != null && !gruppe.contains(ziel)) {
            gruppe.add(ziel);
            neuBauen();
            melden();
        }
    }

    private boolean gewaehlt(Ziel ziel) {
        return gruppen.stream().anyMatch(g -> g.contains(ziel));
    }

    /** Baut die Blöcke neu auf (nach jeder Änderung); die Eingabefelder bleiben stehen. */
    private void neuBauen() {
        gruppenBox.getChildren().clear();
        for (int i = 0; i < gruppen.size(); i++) {
            if (i > 0) {
                Label und = new Label(VoraussetzungText.UND);
                und.getStyleClass().add("voraussetzung-und");
                gruppenBox.getChildren().add(und);
            }
            gruppenBox.getChildren().add(gruppenBlock(gruppen.get(i)));
        }
        Formularbausteine.sichtbar(leer, gruppen.isEmpty());
        hinweiseAktualisieren();
    }

    private Node gruppenBlock(List<Ziel> gruppe) {
        FlowPane chips = new FlowPane(6, 4);
        for (int i = 0; i < gruppe.size(); i++) {
            if (i > 0) {
                Label oder = new Label(VoraussetzungText.ODER);
                oder.getStyleClass().add("voraussetzung-oder");
                chips.getChildren().add(oder);
            }
            Ziel ziel = gruppe.get(i);
            Label name = new Label(ziel.name());
            Button weg = new Button("✕");
            weg.getStyleClass().add("voraussetzung-chip-x");
            weg.setTooltip(new Tooltip(VoraussetzungText.MODUL_ENTFERNEN));
            weg.setOnAction(event -> {
                gruppe.remove(ziel);
                neuBauen();
                melden();
            });
            HBox chip = new HBox(4, name, weg);
            chip.setAlignment(Pos.CENTER_LEFT);
            chip.getStyleClass().add("voraussetzung-chip");
            chips.getChildren().add(chip);
        }

        ComboBox<Ziel> hinzu = new ComboBox<>();
        hinzu.getItems().setAll(kandidaten.stream()
                .filter(z -> !z.id().equals(eigenesModul) && !gewaehlt(z))
                .sorted(Comparator.comparing(Ziel::name)).toList());
        hinzu.setPromptText(hinzu.getItems().isEmpty() ? VoraussetzungText.KEINE_MODULE : VoraussetzungText.MODUL_HINZUFUEGEN);
        hinzu.setDisable(hinzu.getItems().isEmpty());
        hinzu.setMaxWidth(Double.MAX_VALUE);
        hinzu.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Ziel ziel) {
                return ziel == null ? "" : ziel.auswahlText();
            }

            @Override
            public Ziel fromString(String text) {
                return null;
            }
        });
        hinzu.setOnAction(event -> hinzufuegen(gruppe, hinzu.getValue()));

        Button gruppeWeg = new Button("✕");
        gruppeWeg.getStyleClass().add("voraussetzung-chip-x");
        gruppeWeg.setTooltip(new Tooltip(VoraussetzungText.GRUPPE_ENTFERNEN));
        gruppeWeg.setOnAction(event -> {
            gruppen.remove(gruppe);
            neuBauen();
            melden();
        });
        HBox zeile = new HBox(6, hinzu, gruppeWeg);
        zeile.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(hinzu, javafx.scene.layout.Priority.ALWAYS);

        VBox block = new VBox(6, chips, zeile);
        block.getStyleClass().add("voraussetzung-gruppe");
        return block;
    }

    /** Fehler (unmögliche Schwelle) und Hinweis (Kreis) unter den Feldern. */
    private void hinweiseAktualisieren() {
        String fehler = fehler();
        fehlerText.setText(fehler == null ? "" : fehler);
        Formularbausteine.sichtbar(fehlerText, fehler != null);
        mindestCp.getStyleClass().remove("fehlerfeld");
        if (fehler != null) {
            mindestCp.getStyleClass().add("fehlerfeld");
        }
        boolean kreis = false;
        try {
            kreis = Boolean.TRUE.equals(bildetKreis.apply(idListen()));
        } catch (RuntimeException unbekannt) {
            kreis = false; // nur ein Hinweis: bei einem Fehler keiner
        }
        Formularbausteine.sichtbar(kreisText, kreis);
    }
}
