package de.studienplaner.ui;

import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.PreisPrognose;
import de.studienplaner.service.WunschService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runde 9 (6W): Reiter „Wishlist“ (Lifestyle › Finanzen, nach Vermögensaufbau). Links die Artikel mit dem Satz, wie viel man je Monat zur Seite
 * legen sollte (keine Grafik), darunter das Formular. Ein Klick auf einen Artikel zeigt rechts den Preisverlauf, die Prognose und, wenn es
 * sich lohnt, „Als Aufgabe in den Kalender“. Die Seite rechnet nichts: {@link WunschService}.
 */
final class WishlistAnsicht extends BorderPane {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final WunschService dienst;
    private final Long profilId;
    private final VBox liste = new VBox(6);
    private final VBox rechts = new VBox(10);
    final TextField name = new TextField();
    final TextField preis = new TextField();
    final TextField link = new TextField();
    final TextField wunschpreis = new TextField();
    final TextField gespart = new TextField();
    final DatePicker kaufdatum = new DatePicker();
    private final Formularbausteine.GrundKnopf speichern;
    private Long bearbeitet;
    private Long gewaehlt;

    WishlistAnsicht(WunschService dienst, Long profilId) {
        this.dienst = dienst;
        this.profilId = profilId;
        setPadding(new Insets(15));
        Button knopf = new Button(Symbole.HINZUFUEGEN + " Hinzufügen");
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> speichern());
        speichern = new Formularbausteine.GrundKnopf(knopf);
        for (TextField f : List.of(preis, wunschpreis, gespart)) {
            Formularbausteine.geldFeld(f);
        }
        name.setPromptText("z. B. Kopfhörer");
        preis.setPromptText("Pflicht");
        link.setPromptText("optional");
        wunschpreis.setPromptText("optional");
        gespart.setPromptText("optional");
        KalenderFormular.datumFeldEinrichten(kaufdatum);
        name.textProperty().addListener((o, a, b) -> pruefen());
        preis.textProperty().addListener((o, a, b) -> pruefen());
        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(6);
        form.addRow(0, Formularbausteine.beschriftung("Artikel"), name, Formularbausteine.beschriftung("Preis (€)"), preis);
        form.addRow(1, Formularbausteine.beschriftung("Kaufen am"), kaufdatum, Formularbausteine.beschriftung("Wunschpreis (€)"), wunschpreis);
        form.addRow(2, Formularbausteine.beschriftung("Link"), link, Formularbausteine.beschriftung("Schon gespart (€)"), gespart);
        ScrollPane rollen = new ScrollPane(liste);
        rollen.setFitToWidth(true);
        rollen.getStyleClass().add("edge-to-edge");
        VBox.setVgrow(rollen, Priority.ALWAYS);
        VBox links = new VBox(10, LebenBausteine.kopf("Wishlist", Formularbausteine.grauerText("Was du dir wünschst und wann es sich ausgeht.")),
                rollen, Formularbausteine.abschnittskopf("Artikel"), form, speichern);
        setCenter(links);
        rechts.setPrefWidth(LebenBausteine.RECHTS_BREITE + 80);
        rechts.setMinWidth(LebenBausteine.RECHTS_BREITE + 80);
        setRight(rechts);
        BorderPane.setMargin(rechts, new Insets(0, 0, 0, 16));
        neuLaden();
        pruefen();
    }

    private void pruefen() {
        speichern.setFehler(name.getText().isBlank() ? "Gib dem Artikel einen Namen." : preis.getText().isBlank() ? "Trag den Preis ein." : null);
    }

    private static BigDecimal geld(TextField f) {
        return de.studienplaner.service.ArbeitRechnung.betragLesen(f.getText());
    }

    boolean speichern() {
        if (speichern.fehler() != null) {
            FehlerKonzept.amKnopf(speichern.fehler(), speichern);
            return false;
        }
        try {
            gewaehlt = dienst.speichern(profilId, bearbeitet, name.getText(), geld(preis), link.getText(), geld(wunschpreis), kaufdatum.getValue(),
                    geld(gespart));
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, bearbeitet == null ? "Artikel hinzugefügt." : "Artikel gespeichert.");
        leeren();
        neuLaden();
        return true;
    }

    private void leeren() {
        bearbeitet = null;
        for (TextField f : List.of(name, preis, link, wunschpreis, gespart)) {
            f.clear();
        }
        kaufdatum.setValue(null);
        speichern.knopf().setText(Symbole.HINZUFUEGEN + " Hinzufügen");
    }

    void neuLaden() {
        List<WunschService.Zeile> zeilen = dienst.liste(profilId);
        liste.getChildren().clear();
        if (zeilen.isEmpty()) {
            liste.getChildren().add(Formularbausteine.grauerText("Noch nichts auf der Liste. Trag unten deinen ersten Wunsch ein."));
        }
        for (WunschService.Zeile z : zeilen) {
            liste.getChildren().add(zeile(z));
        }
        if (gewaehlt == null && !zeilen.isEmpty()) {
            gewaehlt = zeilen.get(0).id();
        }
        zeilen.stream().filter(z -> z.id().equals(gewaehlt)).findFirst().ifPresentOrElse(this::detail, () -> rechts.getChildren().clear());
    }

    private VBox zeile(WunschService.Zeile z) {
        Label titel = new Label(z.name() + " · " + LebenRechnung.euro(z.preis(), false));
        titel.getStyleClass().add("leben-wert");
        Label satz = new Label((z.plan().passt() ? "" : Symbole.WARNUNG + " ") + z.plan().satz());
        satz.setWrapText(true);
        satz.getStyleClass().add(z.plan().passt() ? "optionen-erklaerung" : "hinweis-warnung");
        Region l = new Region();
        HBox.setHgrow(l, Priority.ALWAYS);
        Button aendern = Formularbausteine.symbolKnopf(Symbole.BEARBEITEN, "Ändern", "symbol-knopf");
        aendern.setOnAction(e -> bearbeiten(z));
        Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, "Löschen", Formularbausteine.SYMBOL_ROT);
        weg.setOnAction(e -> {
            if (Formularbausteine.bestaetigen("Artikel löschen", "„" + z.name() + "“ mit seinem Preisverlauf löschen?", "Löschen")) {
                dienst.loeschen(profilId, z.id());
                gewaehlt = null;
                neuLaden();
            }
        });
        HBox kopf = new HBox(8, titel, l, aendern, weg);
        kopf.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(2, kopf, satz);
        box.getStyleClass().addAll("wunsch-zeile", z.id().equals(gewaehlt) ? "wunsch-zeile-gewaehlt" : "wunsch-zeile-ruhe");
        box.setOnMouseClicked(e -> {
            gewaehlt = z.id();
            neuLaden();
        });
        return box;
    }

    private void bearbeiten(WunschService.Zeile z) {
        bearbeitet = z.id();
        name.setText(z.name());
        preis.setText(Formularbausteine.geldText(z.preis().toPlainString()).orElse(""));
        link.setText(z.link() == null ? "" : z.link());
        wunschpreis.setText(z.wunschpreis() == null ? "" : Formularbausteine.geldText(z.wunschpreis().toPlainString()).orElse(""));
        gespart.setText(z.gespart() == null ? "" : Formularbausteine.geldText(z.gespart().toPlainString()).orElse(""));
        kaufdatum.setValue(z.kaufdatum());
        speichern.knopf().setText("Speichern");
    }

    /** Rechts: Preisverlauf (Diagramm), Prognose, Preis eintragen oder abrufen, To-do im Kalender. */
    private void detail(WunschService.Zeile z) {
        rechts.getChildren().clear();
        rechts.getChildren().add(Formularbausteine.abschnittskopf(z.name()));
        if (z.verlauf().size() >= 2) {
            Map<LocalDate, Double> punkte = new LinkedHashMap<>();
            z.verlauf().forEach(p -> punkte.put(p.datum(), p.preis().doubleValue()));
            Map<String, Map<LocalDate, Double>> linien = new LinkedHashMap<>();
            linien.put("Preis", punkte);
            if (z.wunschpreis() != null) {
                Map<LocalDate, Double> w = new LinkedHashMap<>();
                w.put(z.verlauf().get(0).datum(), z.wunschpreis().doubleValue());
                w.put(z.verlauf().get(z.verlauf().size() - 1).datum(), z.wunschpreis().doubleValue());
                linien.put("Wunschpreis", w);
            }
            javafx.scene.chart.LineChart<Number, Number> diagramm = LebenBausteine.linien("€", linien, true);
            diagramm.setLegendVisible(false);
            diagramm.setPrefHeight(220);
            rechts.getChildren().addAll(LebenBausteine.legende(null, List.copyOf(linien.keySet())), diagramm);
        } else {
            rechts.getChildren().add(Formularbausteine.grauerText("Der Preisverlauf erscheint ab zwei Preisen."));
        }
        z.prognose().ifPresent(p -> {
            Label satz = new Label(p.satz());
            satz.setWrapText(true);
            satz.getStyleClass().addAll("lauf-antwort", p.guterPreis() ? "lauf-antwort-gut" : "lauf-antwort-info");
            rechts.getChildren().add(satz);
            Label werte = Formularbausteine.grauerText("Tief " + PreisPrognose.TAGE + " Tage " + LebenRechnung.euro(p.tief(), false) + " · Schnitt "
                    + LebenRechnung.euro(p.schnitt(), false) + " · Schätzung");
            rechts.getChildren().add(werte);
            if (p.guterPreis() || z.kaufdatum() != null && !z.kaufdatum().isAfter(LocalDate.now().plusDays(7))) {
                Button aufgabe = new Button("Als Aufgabe in den Kalender");
                aufgabe.setOnAction(e -> {
                    dienst.alsAufgabe(profilId, z.id());
                    Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Aufgabe „Kaufen: " + z.name() + "“ im Kalender.");
                });
                rechts.getChildren().add(aufgabe);
            }
        });
        TextField neuerPreis = new TextField();
        neuerPreis.setPromptText("Preis heute");
        Formularbausteine.geldFeld(neuerPreis);
        Button eintragen = new Button("Eintragen");
        eintragen.setOnAction(e -> {
            try {
                dienst.preisEintragen(profilId, z.id(), geld(neuerPreis), LocalDate.now(), de.studienplaner.model.WunschPreis.HAND);
                neuLaden();
            } catch (IllegalArgumentException falsch) {
                FehlerKonzept.amFeld(neuerPreis, falsch.getMessage(), eintragen);
            }
        });
        HBox preisZeile = new HBox(8, neuerPreis, eintragen);
        preisZeile.setAlignment(Pos.CENTER_LEFT);
        rechts.getChildren().add(preisZeile);
        if (z.link() != null) {
            if (dienst.abrufErlaubt(profilId)) {
                Button abrufen = new Button("Preis jetzt abrufen");
                abrufen.setOnAction(e -> {
                    abrufen.setDisable(true);
                    HintergrundArbeit.THREAD.execute(() -> {
                        java.util.Optional<BigDecimal> p = dienst.preisAbrufen(profilId, z.id());
                        javafx.application.Platform.runLater(() -> {
                            Statusband.zeigen(p.isPresent() ? MeldungBox.Typ.ERFOLG : MeldungBox.Typ.HINWEIS, p.map(x -> "Preis abgerufen: "
                                    + LebenRechnung.euro(x, false) + ".").orElse("Die Seite zeigt keinen lesbaren Preis. Trag ihn von Hand ein."));
                            neuLaden();
                        });
                    });
                });
                rechts.getChildren().add(abrufen);
            } else {
                rechts.getChildren().add(Formularbausteine.grauerText("Preise abrufen ist in den Einstellungen aus (Allgemein)."));
            }
        }
        if (z.kaufdatum() != null) {
            rechts.getChildren().add(Formularbausteine.grauerText("Kaufen am " + TAG.format(z.kaufdatum())));
        }
    }

    VBox listeFuerTest() {
        return liste;
    }

    VBox rechtsFuerTest() {
        return rechts;
    }
}
