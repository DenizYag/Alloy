package de.studienplaner.ui;

import de.studienplaner.service.Notenrechnung;
import de.studienplaner.service.PanelTexte;
import de.studienplaner.service.PrognoseDaten;
import de.studienplaner.service.PrognoseDaten.OffenesModul;
import de.studienplaner.service.PrognoseService;
import de.studienplaner.service.PrognoseText;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static de.studienplaner.ui.Formularbausteine.abschnittskopf;
import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;
import static de.studienplaner.ui.Formularbausteine.zahlenSpalte;

/**
 * Die Seite Prognose: Gesamtnote bisher, Zielnoten-Rechner und Was-wäre-wenn (Tabelle der offenen Module mit Annahme-Note);
 * rechts das Ergebnis des Was-wäre-wenn. Hier wird nichts berechnet: Zahlen und Sätze kommen aus {@link PrognoseService},
 * {@link Notenrechnung} und {@link PrognoseText}. Die Annahmen leben nur im Speicher dieser Seite und werden nirgends
 * gespeichert; deshalb gibt es keine Rückfrage "Änderungen speichern?" beim Verlassen. Farben und Größen stehen in
 * studienplaner.css (Klassen der Statuskarte des Stundenkontos).
 */
final class PrognoseAnsicht extends VBox {

    /** Eintrag der Zielnote: der Platzhalter ({@code stufe} null) ist grau und nicht wählbar. */
    record ZielEintrag(BigDecimal stufe, String text) {
        boolean waehlbar() {
            return stufe != null;
        }

        @Override
        public String toString() {
            return text;
        }
    }

    /** Eintrag der Annahme-Note: "–" (keine Annahme, {@code note} null) oder eine der zehn Stufen. */
    record NotenWahl(BigDecimal note, String text) {
        @Override
        public String toString() {
            return text;
        }
    }

    static final ZielEintrag PLATZHALTER = new ZielEintrag(null, "Wähle eine Zielnote");

    private final PrognoseService service;
    private final PrognoseDaten daten;
    // Nur im Speicher: Modul-Id -> angenommene Note.
    private final Map<Long, BigDecimal> annahmen = new HashMap<>();
    private final List<NotenWahl> notenWahl;

    private final ComboBox<ZielEintrag> zielAuswahl = new ComboBox<>();
    private final Label zielAntwort = new Label();
    private final TableView<OffenesModul> tabelle = new TableView<>();
    private final TrackerRechts rechts = new TrackerRechts();
    private final Formularbausteine.GrundKnopf zuruecksetzen = new Formularbausteine.GrundKnopf(new Button("Zurücksetzen"));

    PrognoseAnsicht(PrognoseService service, Long studiengangId) {
        super(10);
        this.service = service;
        this.daten = service.datenVon(studiengangId);
        List<NotenWahl> liste = new java.util.ArrayList<>();
        liste.add(new NotenWahl(null, "–"));
        Notenrechnung.stufen().forEach(s -> liste.add(new NotenWahl(s, PrognoseText.stufe(s))));
        this.notenWahl = List.copyOf(liste);

        VBox links = new VBox(10);
        HBox.setHgrow(links, Priority.ALWAYS);
        if (!daten.ohneWertungNamen().isEmpty()) {
            MeldungBox warnung = new MeldungBox(MeldungBox.Typ.HINWEIS, PrognoseText.ohneWertung(daten.ohneWertungNamen().size()));
            StatusSymbol.hinweisAn(warnung, String.join(", ", daten.ohneWertungNamen()));
            links.getChildren().add(warnung);
        }
        for (String hinweis : daten.hinweise()) {
            links.getChildren().add(new MeldungBox(MeldungBox.Typ.HINWEIS, hinweis));
        }
        links.getChildren().addAll(gesamtnoteKarte(), zielKarte(), wasWaereWenn());

        HBox inhalt = new HBox(10, links, rechts);
        VBox.setVgrow(inhalt, Priority.ALWAYS);
        setPadding(new Insets(15));
        getChildren().addAll(ueberschrift("Prognose"), inhalt);
        Formularbausteine.auswahlBeiLeerklickLoeschen(this, tabelle);
        tabelle.getItems().setAll(daten.offen());
        neuRechnen();
    }

    // ---------- Gesamtnote bisher ----------

    private VBox gesamtnoteKarte() {
        Label beschriftung = new Label("Deine Gesamtnote bisher");
        beschriftung.getStyleClass().add("karte-beschriftung");
        VBox karte = new VBox(2, beschriftung);
        karte.getStyleClass().addAll("konto-karte", "karte-null");
        Optional<BigDecimal> note = service.aktuelleGesamtnote(daten);
        if (note.isEmpty()) {
            Label leer = new Label(PrognoseText.KEINE_NOTE);
            leer.getStyleClass().add("karte-satz");
            leer.setWrapText(true);
            karte.getChildren().add(leer);
            return karte;
        }
        Label zahl = new Label(PrognoseText.gesamtnote(note.get()));
        zahl.getStyleClass().add("karte-zahl");
        Label wort = new Label(PrognoseText.notenzeile(note.get()));
        wort.getStyleClass().add("karte-wort");
        HBox zahlZeile = new HBox(10, zahl, wort);
        zahlZeile.setAlignment(Pos.BASELINE_LEFT);
        // Zur Kontrolle der Gewichtssumme: CP je Wertung im Tooltip.
        StatusSymbol.hinweisAn(zahlZeile, PrognoseText.lpAufstellung(daten));
        Label satz = new Label(PrognoseText.einfluss(daten.moduleMitNote(), daten.lpMitNote()));
        satz.getStyleClass().add("karte-satz");
        satz.setWrapText(true);
        karte.getChildren().addAll(zahlZeile, satz);
        return karte;
    }

    // ---------- Zielrechner ----------

    private VBox zielKarte() {
        Label beschriftung = new Label("Meine Zielnote");
        beschriftung.getStyleClass().add("karte-beschriftung");
        zielAuswahl.getItems().add(PLATZHALTER);
        Notenrechnung.stufen().forEach(s -> zielAuswahl.getItems().add(new ZielEintrag(s, PrognoseText.stufe(s))));
        zielAuswahl.setValue(PLATZHALTER);
        zielAuswahl.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(ZielEintrag eintrag, boolean leer) {
                super.updateItem(eintrag, leer);
                getStyleClass().remove("auswahl-platzhalter");
                setText(leer || eintrag == null ? null : eintrag.text());
                setDisable(eintrag != null && !eintrag.waehlbar());
                if (eintrag != null && !eintrag.waehlbar()) {
                    getStyleClass().add("auswahl-platzhalter");
                }
            }
        });
        zielAuswahl.valueProperty().addListener((o, alt, neu) -> zielAnzeigen());
        zielAntwort.getStyleClass().add("karte-satz");
        zielAntwort.setWrapText(true);
        zielAntwort.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        zielAnzeigen();
        VBox karte = new VBox(6, beschriftung, zielAuswahl, zielAntwort);
        karte.getStyleClass().addAll("konto-karte", "karte-null");
        return karte;
    }

    private void zielAnzeigen() {
        ZielEintrag gewaehlt = zielAuswahl.getValue();
        if (gewaehlt == null || !gewaehlt.waehlbar()) {
            zielAntwort.setText("Wähle eine Zielnote, dann siehst du, was du dafür in den restlichen Modulen brauchst.");
            return;
        }
        zielAntwort.setText(PrognoseText.antwort(service.ziel(daten, gewaehlt.stufe()), gewaehlt.stufe()));
    }

    // ---------- Was wäre wenn ----------

    private VBox wasWaereWenn() {
        Label kopf = new Label("Was wäre wenn");
        kopf.getStyleClass().add("karte-beschriftung");
        tabelle.getColumns().add(Formularbausteine.warnSpalte(
                (OffenesModul m) -> m.wertungGesetzt() ? List.of() : List.of("Die Wertung ist nicht gesetzt, das Modul zählt normal.")));
        tabelle.getColumns().add(spalte("Modul", OffenesModul::name));
        tabelle.getColumns().add(zahlenSpalte("CP", OffenesModul::cp));
        tabelle.getColumns().add(spalte("Wertung", PrognoseText::wertung));
        tabelle.getColumns().add(annahmeSpalte());
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabelle.setPlaceholder(new Label("Keine offenen Module."));
        Formularbausteine.ausrichten(tabelle);
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        zuruecksetzen.knopf().setOnAction(event -> {
            annahmen.clear();
            tabelle.refresh();
            neuRechnen();
        });
        HBox leiste = new HBox(10, kopf, zuruecksetzen);
        leiste.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(8, leiste, tabelle,
                InfoHinweis.tippZeile("Hier wird nichts gespeichert. Beim Verlassen der Seite sind deine Annahmen weg."));
        VBox.setVgrow(box, Priority.ALWAYS);
        return box;
    }

    private TableColumn<OffenesModul, OffenesModul> annahmeSpalte() {
        TableColumn<OffenesModul, OffenesModul> spalte = spalte("Annahme-Note", m -> m);
        spalte.setSortable(false);
        spalte.setCellFactory(s -> new TableCell<>() {
            private final ComboBox<NotenWahl> box = new ComboBox<>();

            {
                box.getItems().setAll(notenWahl);
                box.setMaxWidth(Double.MAX_VALUE);
            }

            @Override
            protected void updateItem(OffenesModul modul, boolean leer) {
                super.updateItem(modul, leer);
                box.setOnAction(null);
                if (leer || modul == null) {
                    setGraphic(null);
                    return;
                }
                BigDecimal aktuell = annahmen.get(modul.id());
                box.setValue(notenWahl.stream()
                        .filter(w -> aktuell == null ? w.note() == null : w.note() != null && w.note().compareTo(aktuell) == 0)
                        .findFirst().orElse(notenWahl.get(0)));
                box.setOnAction(event -> {
                    NotenWahl gewaehlt = box.getValue();
                    if (gewaehlt == null || gewaehlt.note() == null) {
                        annahmen.remove(modul.id());
                    } else {
                        annahmen.put(modul.id(), gewaehlt.note());
                    }
                    neuRechnen();
                });
                setGraphic(box);
            }
        });
        return spalte;
    }

    // ---------- Rechtes Feld: Ergebnis ----------

    private void neuRechnen() {
        zuruecksetzen.setGrund(annahmen.isEmpty() ? "Du hast noch keine Annahme eingegeben." : null);
        PrognoseService.WasWaereWenn ergebnis = service.wasWaereWenn(daten, annahmen);
        VBox box = TrackerRechts.rahmen();
        VBox erster = abschnittskopf("Mit deinen Annahmen");
        erster.setPadding(new Insets(0, 0, 6, 0));
        box.getChildren().add(erster);
        if (ergebnis.annahmen() == 0 || ergebnis.neu().isEmpty()) {
            box.getChildren().add(TrackerRechts.hinweis(
                    "Wähle links bei offenen Modulen eine Note. Dann siehst du hier deine neue Gesamtnote."));
        } else {
            BigDecimal neu = ergebnis.neu().get();
            box.getChildren().add(TrackerRechts.zeile("Neue Gesamtnote", PrognoseText.gesamtnote(neu)));
            box.getChildren().add(TrackerRechts.zeile("Note", PrognoseText.notenzeile(neu).replace("Note ", "")));
            if (ergebnis.aktuell().isPresent()) {
                BigDecimal alt = ergebnis.aktuell().get();
                Label unterschied = new Label(PrognoseText.unterschied(alt, neu));
                unterschied.setWrapText(true);
                unterschied.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
                int vergleich = neu.compareTo(alt);
                unterschied.getStyleClass().add(vergleich < 0 ? "konto-plus" : vergleich > 0 ? "konto-minus" : "konto-null");
                box.getChildren().add(unterschied);
            }
            box.getChildren().add(TrackerRechts.hinweis(ergebnis.annahmen() == 1 ? "Mit 1 angenommenen Note."
                    : "Mit " + ergebnis.annahmen() + " angenommenen Noten."));
        }
        box.getChildren().add(abschnittskopf("Wertung der Module"));
        box.getChildren().add(TrackerRechts.zeile("Zählt normal", PanelTexte.cp(daten.lpNormal())));
        box.getChildren().add(TrackerRechts.zeile("Zählt vierfach", PanelTexte.cp(daten.lpVierfach())));
        box.getChildren().add(TrackerRechts.zeile("Zählt nicht", PanelTexte.cp(daten.lpOhne())));
        box.getChildren().add(TrackerRechts.zeile("Gewichtssumme", String.valueOf(PrognoseText.gewichtssumme(daten)),
                "CP mal Faktor aller Module: Dadurch wird die Gesamtnote geteilt."));
        rechts.zeige(box);
    }
}
