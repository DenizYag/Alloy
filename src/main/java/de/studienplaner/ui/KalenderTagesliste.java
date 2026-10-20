package de.studienplaner.ui;

import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.FristDringlichkeit;
import de.studienplaner.service.KalenderText;
import de.studienplaner.service.TagesZeilen;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Tagesliste rechts neben der Monatsansicht (feste Breite 250): alle Termine des gewählten Tages,
 * chronologisch. ✎ und Doppelklick bearbeiten den ganzen Eintrag, ✕ löscht ihn. Die Liste rechnet nichts,
 * sie zeigt nur die KalenderTermine, die der Service geliefert hat.
 */
class KalenderTagesliste extends VBox {

    static final double BREITE = 250;

    // Abschnittsköpfe (Titel, Abschnittskopf, Inhalt): oben die Tagesliste, unten "Anstehend".
    private final VBox tagKopf = Formularbausteine.abschnittskopf("");
    private final VBox anstehendKopf = Formularbausteine.abschnittskopf("Anstehend");
    private final ListView<TagesZeilen.TagesZeile> anstehendListe = new ListView<>();
    private LocalDate heute = LocalDate.now();
    private TagesZeilen.TagesZeile zuletzt;
    private final ListView<KalenderTermin> liste = new ListView<>();
    private java.util.function.Supplier<java.time.LocalDateTime> jetzt;
    // Auswahl im Raster: das Vorkommen wird gewählt (VorkommenAuswahl), damit es dort umrandet ist.
    private Consumer<KalenderTermin> gewaehltTermin;

    /**
     * @param bearbeiten      Doppelklick/✎ auf einen Eintrag der Tagesliste
     * @param loeschen        ✕ in der Tagesliste
     * @param tagWaehlen      Klick auf einen Eintrag von "Anstehend": den Tag im Kalender wählen
     * @param anstehendOeffnen Doppelklick auf einen Eintrag von "Anstehend": wie in der Tagesliste bearbeiten
     */
    KalenderTagesliste(Consumer<KalenderTermin> bearbeiten, Consumer<KalenderTermin> loeschen,
                       Consumer<LocalDate> tagWaehlen, Consumer<KalenderTermin> anstehendOeffnen,
                       java.util.function.Supplier<java.time.LocalDateTime> jetzt,
                       Consumer<KalenderTermin> gewaehlt) {
        this.jetzt = jetzt;
        this.gewaehltTermin = gewaehlt;
        liste.getStyleClass().add("kalender-liste");
        anstehendListe.getStyleClass().add("kalender-liste");
        anstehendEinrichten(tagWaehlen, anstehendOeffnen);
        liste.setOnMouseClicked(event -> {
            KalenderTermin t = liste.getSelectionModel().getSelectedItem();
            if (t != null && event.getClickCount() == 1) {
                gewaehltTermin.accept(t);
            }
        });
        liste.setPlaceholder(new Label("Keine Einträge an diesem Tag."));
        liste.setCellFactory(l -> new ListCell<>() {
            private final Label zeit = new Label();
            private final Label titel = new Label();
            private final Label info = new Label();
            private final Button bearbeitenKnopf = Formularbausteine.symbolKnopf("✎", "Eintrag bearbeiten",
                    Formularbausteine.SYMBOL_GRAU);
            private final Button loeschenKnopf = Formularbausteine.symbolKnopf("✕", "Eintrag löschen",
                    Formularbausteine.SYMBOL_ROT);
            private final VBox inhalt;
            private final Label pille = FristEtikett.neu();
            private final Region streifen = new Region();
            private final HBox gesamt;

            {
                zeit.setStyle("-fx-text-fill: #555555; -fx-font-size: 11px;");
                titel.setFont(Font.font(null, FontWeight.BOLD, 12));
                titel.setWrapText(true);
                info.setStyle(Formularbausteine.GRAUER_TEXT);
                info.setWrapText(true);
                Region abstand = new Region();
                HBox.setHgrow(abstand, Priority.ALWAYS);
                HBox kopf = new HBox(2, zeit, abstand, bearbeitenKnopf, loeschenKnopf);
                kopf.setAlignment(Pos.CENTER_LEFT);
                HBox untenZeile = new HBox(6, pille, info);
                untenZeile.setAlignment(Pos.CENTER_LEFT);
                inhalt = new VBox(1, kopf, titel, untenZeile);
                streifen.setMinWidth(4);
                streifen.setPrefWidth(4);
                HBox.setHgrow(inhalt, Priority.ALWAYS);
                gesamt = new HBox(6, streifen, inhalt);
                selectedProperty().addListener((o, a, b) -> hintergrund());
                bearbeitenKnopf.setOnAction(event -> bearbeiten.accept(getItem()));
                loeschenKnopf.setOnAction(event -> loeschen.accept(getItem()));
                setOnMouseClicked(event -> {
                    if (event.getClickCount() == 2 && !isEmpty()) {
                        bearbeiten.accept(getItem());
                    }
                });
                setPrefWidth(0); // die Zelle richtet sich nach der Listenbreite (Umbruch statt Bildlauf)
            }

            @Override
            protected void updateItem(KalenderTermin t, boolean leer) {
                super.updateItem(t, leer);
                if (leer || t == null) {
                    setGraphic(null);
                    setStyle(""); // leere Zeilen werden nie gekennzeichnet (die Zelle wird wiederverwendet)
                    return;
                }
                zeit.setText(KalenderText.tagesZeit(t));
                titel.setText(t.titel());
                // Klausuren löscht man nicht hier: ✕ fehlt, ✎ öffnet das Infofeld (siehe KalenderAnsicht).
                Formularbausteine.sichtbar(loeschenKnopf, !t.istKlausur());
                // Nur vorhandene Teile: "Vorlesung · Hörsaal 3" (die Art steht immer).
                info.setText(KalenderText.infoZeile(t.art(), t.modulName(), t.ort()));
                streifen.setStyle("-fx-background-color: " + KalenderMonatsansicht.farbe(t.art()) + ";");
                // Fristen und geplante Klausuren: Etikett mit Dringlichkeit, bei "heute" hell roter Eintrag.
                frist = FristDringlichkeit.von(t, jetzt.get());
                FristEtikett.anwenden(pille, frist);
                hintergrund();
                setGraphic(gesamt);
            }

            private FristDringlichkeit.Frist frist;

            /** Hell roter Hintergrund bei "heute"; ausgewählt gilt die hellblaue Auswahl (CSS). */
            private void hintergrund() {
                setStyle(istBearbeitet(getItem()) ? BearbeitetMarkierung.listenStil() : isSelected() ? "" : FristEtikett.hintergrund(frist));
            }
        });
        VBox.setVgrow(liste, Priority.ALWAYS);

        getStyleClass().add(Leerklick.INHALTSFELD);
        setSpacing(8);
        setPadding(new Insets(0));
        setMinWidth(BREITE);
        setPrefWidth(BREITE);
        setMaxWidth(BREITE);
        // Obere zwei Drittel: Tagesliste; unteres Drittel: "Anstehend".
        VBox.setVgrow(liste, Priority.ALWAYS);
        anstehendListe.prefHeightProperty().bind(heightProperty().multiply(0.30));
        anstehendListe.minHeightProperty().bind(heightProperty().multiply(0.30));
        anstehendListe.maxHeightProperty().bind(heightProperty().multiply(0.30));
        getChildren().addAll(tagKopf, liste, anstehendKopf, anstehendListe);
    }

    /** Die Liste "Anstehend": Titel mit Farbstreifen der Art, darunter "Fr 16.10. · 12:30 · Ort". */
    private void anstehendEinrichten(Consumer<LocalDate> tagWaehlen, Consumer<KalenderTermin> oeffnen) {
        anstehendListe.setPlaceholder(new Label("Nichts in den nächsten 30 Tagen."));
        anstehendListe.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(TagesZeilen.TagesZeile z, boolean leer) {
                super.updateItem(z, leer);
                setPrefWidth(0);
                if (leer || z == null) {
                    setGraphic(null);
                    setText(null);
                    setStyle(""); // leere Zeilen werden nie gekennzeichnet
                    return;
                }
                Region streifen = new Region();
                streifen.setMinWidth(4);
                streifen.setPrefWidth(4);
                streifen.setStyle("-fx-background-color: " + KalenderMonatsansicht.farbe(z.art()) + ";");
                Label titel = new Label(z.titel());
                titel.setStyle("-fx-font-weight: bold; -fx-font-size: 12px;");
                titel.setMinWidth(0);
                Label detail = new Label(z.anstehendText(heute));
                detail.setStyle("-fx-text-fill: #555555; -fx-font-size: 11px;");
                detail.setMinWidth(0);
                FristDringlichkeit.Frist frist = z.frist(jetzt.get());
                Label pille = FristEtikett.neu();
                FristEtikett.anwenden(pille, frist);
                HBox unten = new HBox(6, pille, detail);
                unten.setAlignment(Pos.CENTER_LEFT);
                VBox text = new VBox(1, titel, unten);
                HBox.setHgrow(text, Priority.ALWAYS);
                HBox zeile = new HBox(6, streifen, text);
                setGraphic(zeile);
                setText(null);
                setStyle(istBearbeitet(z.termin()) ? BearbeitetMarkierung.listenStil() : isSelected() ? "" : FristEtikett.hintergrund(frist));
            }
        });
        anstehendListe.setOnMouseClicked(event -> {
            TagesZeilen.TagesZeile z = anstehendListe.getSelectionModel().getSelectedItem();
            if (z != null && event.getClickCount() == 1) {
                gewaehltTermin.accept(z.termin());
            }
            if (event.getClickCount() == 2) {
                // Der erste Klick hat den Kalender neu aufgebaut (und die Auswahl der Liste geleert): der Eintrag
                // des ersten Klicks wird deshalb gemerkt.
                if (z != null || zuletzt != null) {
                    oeffnen.accept((z != null ? z : zuletzt).termin());
                }
            } else if (z != null) {
                zuletzt = z;
                tagWaehlen.accept(z.tag());
            }
        });
    }

    // Schlüssel des bearbeiteten Eintrags (Kennzeichnung in beiden Listen: heller gelber Grund mit Bernstein-Rand).
    private String bearbeitet;

    /** Kennzeichnet den bearbeiteten Eintrag ("<id>" oder "klausur-<versuchId>") in beiden Listen; null = keinen. */
    void bearbeitetSetzen(String eintragSchluessel) {
        bearbeitet = eintragSchluessel;
        liste.refresh();
        anstehendListe.refresh();
    }

    private boolean istBearbeitet(KalenderTermin t) {
        return t != null && VorkommenAuswahl.gehoertZu(VorkommenAuswahl.schluessel(t), bearbeitet);
    }

    /** Markiert den Eintrag mit diesem Schlüssel (VorkommenAuswahl.schluessel) in beiden Listen; null = keinen. */
    void markieren(String schluessel) {
        liste.getSelectionModel().clearSelection();
        anstehendListe.getSelectionModel().clearSelection();
        if (schluessel == null) {
            return;
        }
        liste.getItems().stream().filter(t -> schluessel.equals(VorkommenAuswahl.schluessel(t))).findFirst()
                .ifPresent(liste.getSelectionModel()::select);
        anstehendListe.getItems().stream().filter(z -> schluessel.equals(VorkommenAuswahl.schluessel(z.termin())))
                .findFirst().ifPresent(anstehendListe.getSelectionModel()::select);
    }

    /** Zeigt die Liste "Anstehend" (vom KalenderService). */
    void anstehendZeigen(List<TagesZeilen.TagesZeile> zeilen, LocalDate heuteTag) {
        this.heute = heuteTag;
        anstehendListe.getItems().setAll(zeilen);
        anstehendListe.getSelectionModel().clearSelection();
    }

    /** Zeigt den Tag mit seinen Terminen. */
    void zeigen(LocalDate tag, List<KalenderTermin> termine) {
        zeigen(tag, termine, null);
    }

    /** Wie oben; der Eintrag mit diesem Schlüssel (VorkommenAuswahl.schluessel) bleibt in der Liste markiert. */
    void zeigen(LocalDate tag, List<KalenderTermin> termine, String gewaehlterSchluessel) {
        Formularbausteine.abschnittskopfText(tagKopf, tag.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.GERMAN)
                + ", " + Datumsformat.datum(tag));
        liste.getItems().setAll(termine);
        liste.getSelectionModel().clearSelection();
        if (gewaehlterSchluessel != null) {
            termine.stream().filter(t -> gewaehlterSchluessel.equals(VorkommenAuswahl.schluessel(t))).findFirst()
                    .ifPresent(liste.getSelectionModel()::select);
        }
    }
}
