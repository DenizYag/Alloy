package de.studienplaner.ui;

import de.studienplaner.service.JobService.TerminZeile;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;
import javafx.util.Callback;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.util.List;

/**
 * Bearbeiten in der Terminliste des Arbeits (Gegenstück zur ZellBearbeitung der Klausurübersicht): Ein
 * Doppelklick auf Datum, Zeit oder Ort bearbeitet genau diese Zelle; alle anderen Doppelklicks und das ✎ öffnen das
 * Formular rechts. Enter oder ein Klick woanders (Fokusverlust) speichert, Esc verwirft. Bei einem Fehler springt der
 * Wert zurück, die Zelle bekommt kurz den roten Rahmen und die Meldung steht als FEHLER im Statusband. Bearbeitbare
 * Zellen: Hover #F0F7FF (CSS-Klasse "bearbeitbar"), Textcursor, Tooltip "Doppelklick zum Ändern". Die Monatszeilen
 * "Gehalt …" sind nicht bearbeitbar.
 * <ul>
 *   <li>Datum: DatePicker; nur bei Einzelterminen (eine Serie ändert man im Formular über die Wiederholung).</li>
 *   <li>Zeit: Text "14:00–16:00".</li>
 *   <li>Ort: Textfeld, höchstens 100 Zeichen.</li>
 * </ul>
 */
final class TerminZellBearbeitung {

    static final List<String> SPALTEN = List.of("Datum", "Zeit", "Ort");

    /** Was die Seite beim Bearbeiten tut. */
    interface Aktionen {
        /** Grund, warum diese Zelle nicht bearbeitbar ist (wird als HINWEIS gezeigt); null = bearbeitbar. */
        String sperrGrund(TerminZeile zeile, String spalte);

        /** Speichert den neuen Wert; bei ungültiger Eingabe wirft sie IllegalArgumentException. */
        void speichern(TerminZeile zeile, String spalte, String eingabe);

        /** Läuft nach dem Speichern: die Seite lädt neu (die Zeile bleibt gewählt). */
        void nachSpeichern(TerminZeile zeile);

        /** Der aktuelle Text, der im Editor steht ("14:00–16:00", der Ort, …). */
        String aktuellerWert(TerminZeile zeile, String spalte);
    }

    private TerminZellBearbeitung() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void installieren(TableView<TerminZeile> tabelle, Aktionen aktionen) {
        for (TableColumn spalte : tabelle.getColumns()) {
            String name = Formularbausteine.spaltenTitel(spalte);
            if (!SPALTEN.contains(name)) {
                continue;
            }
            Callback<TableColumn, TableCell> alt = spalte.getCellFactory();
            spalte.setCellFactory(s -> {
                TableCell zelle = alt.call((TableColumn) s);
                zelle.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
                    TerminZeile zeile = zeileVon(tabelle, zelle);
                    if (event.getClickCount() != 2 || zeile == null || zeile.gehaltZeile() || zeile.istKopf()) {
                        return;
                    }
                    event.consume(); // der Doppelklick auf der Zelle öffnet NICHT das Formular
                    String grund = aktionen.sperrGrund(zeile, name);
                    if (grund != null) {
                        Statusband.zeigen(MeldungBox.Typ.HINWEIS, grund);
                        return;
                    }
                    new Sitzung(tabelle, zelle, name, zeile, aktionen).starten();
                });
                Runnable markieren = () -> markieren(tabelle, zelle);
                zelle.indexProperty().addListener((o, x, y) -> markieren.run());
                zelle.itemProperty().addListener((o, x, y) -> markieren.run());
                zelle.emptyProperty().addListener((o, x, y) -> markieren.run());
                return zelle;
            });
        }
    }

    private static TerminZeile zeileVon(TableView<TerminZeile> tabelle, TableCell<?, ?> zelle) {
        int index = zelle.getIndex();
        if (zelle.isEmpty() || index < 0 || index >= tabelle.getItems().size()) {
            return null;
        }
        return tabelle.getItems().get(index);
    }

    /** Hover-Farbe, Textcursor und Tooltip nur bei gefüllten Zeilen, die keine Monatszeile sind. */
    private static void markieren(TableView<TerminZeile> tabelle, TableCell<?, ?> zelle) {
        TerminZeile zeile = zeileVon(tabelle, zelle);
        boolean ja = zeile != null && !zeile.gehaltZeile() && !zeile.istKopf();
        zelle.getStyleClass().remove("bearbeitbar");
        Object alt = zelle.getProperties().remove("bearbeitTipp");
        if (alt instanceof Tooltip tipp) {
            Tooltip.uninstall(zelle, tipp);
        }
        if (ja) {
            zelle.getStyleClass().add("bearbeitbar");
            Platform.runLater(() -> {
                if (zelle.getStyleClass().contains("bearbeitbar") && !zelle.getProperties().containsKey("warnTipp")
                        && !zelle.getProperties().containsKey("bearbeitTipp")) {
                    Tooltip tipp = new Tooltip("Doppelklick zum Ändern");
                    tipp.setShowDelay(Duration.millis(400));
                    Tooltip.install(zelle, tipp);
                    zelle.getProperties().put("bearbeitTipp", tipp);
                }
            });
        }
    }

    /** Eine einzelne Bearbeitung (ein Editor in einer Zelle). */
    private static final class Sitzung {
        private final TableView<TerminZeile> tabelle;
        private final TableCell<?, ?> zelle;
        private final String spalte;
        private final TerminZeile zeile;
        private final Aktionen aktionen;
        private boolean fertig;
        private DatePicker datumFeld;
        private TextField textFeld;

        Sitzung(TableView<TerminZeile> tabelle, TableCell<?, ?> zelle, String spalte, TerminZeile zeile,
                Aktionen aktionen) {
            this.tabelle = tabelle;
            this.zelle = zelle;
            this.spalte = spalte;
            this.zeile = zeile;
            this.aktionen = aktionen;
        }

        void starten() {
            Node editor = "Datum".equals(spalte) ? datumEditor() : textEditor();
            zelle.setText(null);
            zelle.setGraphic(editor);
            Platform.runLater(() -> {
                if (datumFeld != null) {
                    datumFeld.getEditor().requestFocus();
                    datumFeld.getEditor().selectAll();
                } else {
                    textFeld.requestFocus();
                    textFeld.selectAll();
                }
            });
        }

        private Node textEditor() {
            textFeld = new TextField(aktionen.aktuellerWert(zeile, spalte));
            textFeld.setOnAction(event -> speichern(textFeld.getText()));
            textFeld.setOnKeyPressed(event -> {
                if (event.getCode() == KeyCode.ESCAPE) {
                    verwerfen();
                    event.consume();
                }
            });
            textFeld.focusedProperty().addListener((o, a, hat) -> {
                if (!hat) {
                    speichern(textFeld.getText());
                }
            });
            return textFeld;
        }

        private Node datumEditor() {
            datumFeld = new DatePicker(zeile.datum());
            datumFeld.setEditable(true);
            datumFeld.setPromptText("TT.MM.JJJJ");
            datumFeld.setConverter(new StringConverter<>() {
                @Override
                public String toString(LocalDate datum) {
                    return Datumsformat.datum(datum);
                }

                @Override
                public LocalDate fromString(String text) {
                    try {
                        return Datumsformat.datumLesen(text);
                    } catch (IllegalArgumentException fehler) {
                        return null;
                    }
                }
            });
            datumFeld.getEditor().setText(Datumsformat.datum(zeile.datum()));
            datumFeld.getEditor().setOnAction(event -> speichern(datumFeld.getEditor().getText()));
            datumFeld.setOnKeyPressed(event -> {
                if (event.getCode() == KeyCode.ESCAPE && !datumFeld.isShowing()) {
                    verwerfen();
                    event.consume();
                }
            });
            datumFeld.getEditor().focusedProperty().addListener((o, a, hat) -> {
                if (!hat && !datumFeld.isShowing()) {
                    speichern(datumFeld.getEditor().getText());
                }
            });
            // Nach der Wahl im aufgeklappten Kalender speichern.
            datumFeld.showingProperty().addListener((o, a, zeigt) -> {
                if (!zeigt) {
                    speichern(datumFeld.getEditor().getText());
                }
            });
            return datumFeld;
        }

        private void verwerfen() {
            if (fertig) {
                return;
            }
            fertig = true;
            zuruecksetzen();
        }

        private void zuruecksetzen() {
            zelle.setGraphic(null);
            tabelle.refresh();
        }

        private void speichern(String eingabe) {
            if (fertig) {
                return;
            }
            fertig = true;
            try {
                aktionen.speichern(zeile, spalte, eingabe);
                zelle.setGraphic(null);
                Statusband.zeigen(MeldungBox.Typ.ERFOLG, spalte + " gespeichert."
                        + (zeile.serie() && !"Datum".equals(spalte) ? " Gilt nur für diesen Einsatz, die Serie bleibt." : ""));
                aktionen.nachSpeichern(zeile);
            } catch (IllegalArgumentException fehler) {
                // Der Wert springt zurück, die Zelle zeigt kurz den roten Rahmen, die Meldung steht unten.
                zuruecksetzen();
                zelle.getStyleClass().add("fehlerfeld");
                PauseTransition pause = new PauseTransition(Duration.seconds(1.5));
                pause.setOnFinished(event -> zelle.getStyleClass().remove("fehlerfeld"));
                pause.play();
                Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            }
        }
    }
}
