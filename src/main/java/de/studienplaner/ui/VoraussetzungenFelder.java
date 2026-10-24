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
 * Baustein im Modul-Formular: der einklappbare Abschnitt "Verbindliche Voraussetzungen". Ein Modul ist ein Satz von Zeilen: Die
 * Zeilen sind durch "und" verbunden (alle müssen erfüllt sein), die Module innerhalb einer Zeile durch "oder" (eines davon genügt).
 * Das Dropdown "Voraussetzung hinzufügen" legt IMMER eine neue Zeile an (= "und"); in jeder Zeile fügt das Dropdown
 * "+ oder anderes Modul" eine Alternative hinzu; ✕ entfernt eine Zeile bzw. ein Modul (Chip). Darunter steht "Mindestens bestandene
 * LP". Regeln und Texte stehen im Service ({@link Voraussetzungen}, {@link VoraussetzungText}); hier wird nur angezeigt. Der Rückruf
 * läuft erst nach dem vollständigen Aufbau ({@code bereit}) und nie beim Laden.
 */
final class VoraussetzungenFelder {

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

    /** Wählt im Dropdown "Voraussetzung hinzufügen": legt IMMER eine neue Zeile an. */
    void modulWaehlenFuerTest(Ziel ziel) {
        neueZeile(ziel);
    }

    /** Wählt in einer Zeile "+ oder anderes Modul": fügt dort eine Alternative hinzu. */
    void alternativeWaehlenFuerTest(int zeile, Ziel ziel) {
        alternative(zeilen.get(zeile), ziel);
    }

    /** Die Module, die das Dropdown "Voraussetzung hinzufügen" anbietet. */
    List<Ziel> angeboteneModuleFuerTest() {
        return angebote();
    }

    void schwelleSetzenFuerTest(String text) {
        mindestLp.setText(text);
    }

    /** Die Zeilen als Ids (UND zwischen den Zeilen, ODER innerhalb). */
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

    /** Die Wörter zwischen den Zeilen und Modulen in der Reihenfolge der Anzeige ("und" bzw. "oder"). */
    List<String> verbindungswoerterFuerTest() {
        List<String> woerter = new ArrayList<>();
        for (Node n : zeilenBox.lookupAll(".voraussetzung-und")) {
            woerter.add(((Label) n).getText());
        }
        for (Node n : zeilenBox.lookupAll(".voraussetzung-oder")) {
            woerter.add(((Label) n).getText());
        }
        return woerter;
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

    private void alternative(List<Ziel> zeile, Ziel ziel) {
        if (ziel != null && !gewaehlt(ziel)) {
            zeile.add(ziel);
            neuBauen();
            melden();
        }
    }

    /** Baut die Zeilen neu auf (nach jeder Änderung); die Eingabefelder bleiben stehen. */
    private void neuBauen() {
        zeilenBox.getChildren().clear();
        for (int i = 0; i < zeilen.size(); i++) {
            if (i > 0) {
                Label und = new Label(VoraussetzungText.UND);
                und.getStyleClass().add("voraussetzung-und");
                zeilenBox.getChildren().add(und);
            }
            zeilenBox.getChildren().add(zeilenBlock(zeilen.get(i)));
        }
        neueZeileBox.getChildren().setAll(auswahl(VoraussetzungText.VORAUSSETZUNG_HINZUFUEGEN, null, this::neueZeile));
        Formularbausteine.sichtbar(leer, zeilen.isEmpty());
        hinweiseAktualisieren();
    }

    /** Eine Zeile: die Alternativen als Chips mit "oder" dazwischen, das Dropdown "+ oder anderes Modul" und ✕ für die ganze Zeile. */
    private Node zeilenBlock(List<Ziel> zeile) {
        FlowPane chips = new FlowPane(6, 4);
        for (int i = 0; i < zeile.size(); i++) {
            if (i > 0) {
                Label oder = new Label(VoraussetzungText.ODER);
                oder.getStyleClass().add("voraussetzung-oder");
                chips.getChildren().add(oder);
            }
            Ziel ziel = zeile.get(i);
            Label name = new Label(ziel.name());
            Button weg = new Button("✕");
            weg.getStyleClass().add("voraussetzung-chip-x");
            weg.setTooltip(new Tooltip(VoraussetzungText.MODUL_ENTFERNEN));
            weg.setOnAction(event -> {
                zeile.remove(ziel);
                if (zeile.isEmpty()) {
                    zeilen.remove(zeile);
                }
                neuBauen();
                melden();
            });
            HBox chip = new HBox(4, name, weg);
            chip.setAlignment(Pos.CENTER_LEFT);
            chip.getStyleClass().add("voraussetzung-chip");
            chips.getChildren().add(chip);
        }
        ComboBox<Ziel> alternative = auswahl(VoraussetzungText.ALTERNATIVE_HINZUFUEGEN, VoraussetzungText.TIPP_ALTERNATIVE,
                ziel -> alternative(zeile, ziel));

        Button zeileWeg = new Button("✕");
        zeileWeg.getStyleClass().add("voraussetzung-chip-x");
        zeileWeg.setTooltip(new Tooltip(VoraussetzungText.ZEILE_ENTFERNEN));
        zeileWeg.setOnAction(event -> {
            zeilen.remove(zeile);
            neuBauen();
            melden();
        });
        HBox unten = new HBox(6, alternative, zeileWeg);
        unten.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(alternative, Priority.ALWAYS);

        VBox block = new VBox(6, chips, unten);
        block.getStyleClass().add("voraussetzung-gruppe");
        return block;
    }

    /** Ein Dropdown mit den noch wählbaren Modulen; die Wahl ruft {@code aktion} (danach wird alles neu gebaut). */
    private ComboBox<Ziel> auswahl(String platzhalter, String tooltip, java.util.function.Consumer<Ziel> aktion) {
        ComboBox<Ziel> box = new ComboBox<>();
        box.getItems().setAll(angebote());
        box.setPromptText(box.getItems().isEmpty() ? VoraussetzungText.KEINE_MODULE : platzhalter);
        box.setDisable(box.getItems().isEmpty());
        box.setMaxWidth(Double.MAX_VALUE);
        if (tooltip != null) {
            box.setTooltip(new Tooltip(tooltip));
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
        mindestLp.getStyleClass().remove("fehlerfeld");
        if (fehler != null) {
            mindestLp.getStyleClass().add("fehlerfeld");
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
