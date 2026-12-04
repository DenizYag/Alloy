package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.EinsatzDatum;
import de.studienplaner.service.JobService.TerminZeile;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.DateCell;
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
 * Bearbeiten in der Terminliste des Arbeits (Gegenstück zur ZellBearbeitung der Klausurübersicht, mit deren gemeinsamen
 * Bausteinen für Kennzeichnung, Datumsfeld und Fehlerrahmen): Ein Doppelklick auf Datum, Zeit, Ort oder Titel bearbeitet
 * genau diese Zelle für ALLE Einsätze (Lohn, Gehalt, Altbestand, einzeln oder Teil einer Serie); alle anderen Doppelklicks und das ✎ öffnen das
 * Formular rechts. Enter oder ein Klick woanders (Fokusverlust) speichert, Esc verwirft. Bei einem Fehler springt der
 * Wert zurück, die Zelle bekommt kurz den roten Rahmen und die Meldung steht als FEHLER im Statusband. Bearbeitbare
 * Zellen: Hover #F0F7FF (CSS-Klasse "bearbeitbar"), Textcursor, Tooltip "Doppelklick zum Ändern". Die Monatszeilen
 * "Gehalt …" sind nicht bearbeitbar.
 * <ul>
 *   <li>Datum: DatePicker; bei einem Einsatz einer Serie verschiebt es nur diesen Einsatz (die Serie bleibt).</li>
 *   <li>Zeit: Text "14:00–16:00".</li>
 *   <li>Ort: Textfeld, höchstens 100 Zeichen. Titel: Textfeld, höchstens 80 Zeichen (leer = Name der Job-Profil).</li>
 * </ul>
 */
final class TerminZellBearbeitung {

    static final List<String> SPALTEN = List.of("Datum", "Zeit", "Ort", "Titel");

    /** Was die Seite beim Bearbeiten tut. */
    interface Aktionen {
        /** Grund, warum diese Zelle nicht bearbeitbar ist (wird als HINWEIS gezeigt); null = bearbeitbar. */
        String sperrGrund(TerminZeile zeile, String spalte);

        /**
         * Speichert den neuen Wert; bei ungültiger Eingabe wirft sie IllegalArgumentException. Die Rückgabe sind HINWEISE
         * (z. B. "Status wurde auf Geplant gesetzt, weil das Datum in der Zukunft liegt."), meist eine leere Liste.
         */
        List<String> speichern(TerminZeile zeile, String spalte, String eingabe);

        /** Läuft nach dem Speichern: die Seite lädt neu (die Zeile bleibt gewählt). */
        void nachSpeichern(TerminZeile zeile);

        /** Der aktuelle Text, der im Editor steht ("14:00–16:00", der Ort, …). */
        String aktuellerWert(TerminZeile zeile, String spalte);

        /**
         * Die Grenzen {Beschäftigt seit, Beschäftigt bis} des Job-Profils der Zeile für den Datumspicker (null in einem Wert =
         * keine Einschränkung; null = keine Grenzen). Ein getipptes Datum außerhalb wird trotzdem gespeichert (WARNUNG).
         */
        default LocalDate[] grenzen(TerminZeile zeile) {
            return null;
        }
    }

    private TerminZellBearbeitung() {
    }

    private static String englischerName(String schluessel) {
        return switch (schluessel) {
            case "Datum" -> "Date";
            case "Zeit" -> "Time";
            case "Ort" -> "Place";
            case "Titel" -> "Title";
            default -> schluessel;
        };
    }

    /** Der Spaltenkopf kann englisch sein; die Zuordnung (SPALTEN) bleibt über die deutschen Schlüssel. */
    static String schluessel(String titel) {
        return switch (titel == null ? "" : titel) {
            case "Date" -> "Datum";
            case "Time" -> "Zeit";
            case "Place" -> "Ort";
            case "Title" -> "Titel";
            default -> titel;
        };
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void installieren(TableView<TerminZeile> tabelle, Aktionen aktionen) {
        for (TableColumn spalte : tabelle.getColumns()) {
            String name = schluessel(Formularbausteine.spaltenTitel(spalte));
            if (!SPALTEN.contains(name)) {
                continue;
            }
            Callback<TableColumn, TableCell> alt = spalte.getCellFactory();
            spalte.setCellFactory(s -> {
                TableCell zelle = alt.call((TableColumn) s);
                zelle.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
                    TerminZeile zeile = zeileVon(tabelle, zelle);
                    if (event.getClickCount() != 2 || zeile == null || zeile.monatsZeile() || zeile.istKopf()) {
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
                Runnable markieren = () -> markieren(tabelle, zelle, name);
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

    /** Hover-Farbe, Textcursor und Tooltip nur bei gefüllten Zeilen, die keine Monatszeile sind (gemeinsamer Baustein). */
    private static void markieren(TableView<TerminZeile> tabelle, TableCell<?, ?> zelle, String spalte) {
        TerminZeile zeile = zeileVon(tabelle, zelle);
        boolean ja = zeile != null && !zeile.monatsZeile() && !zeile.istKopf();
        // Ein verschobener Einsatz sagt im Tooltip der Datumszelle, wo er ursprünglich stand.
        ZellBearbeitung.bearbeitbarSetzen(zelle, ja, ja && "Datum".equals(spalte) ? zeile.verschobenText() : null);
    }

    /** Eine einzelne Bearbeitung (ein Editor in einer Zelle). */
    private static final class Sitzung {
        private final TableView<TerminZeile> tabelle;
        private final TableCell<?, ?> zelle;
        private final String spalte;
        private final TerminZeile zeile;
        private final Aktionen aktionen;
        private boolean fertig;
        private Node editor;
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
            editor = "Datum".equals(spalte) ? datumEditor() : textEditor();
            zelle.setText(null);
            zelle.setGraphic(editor);
            // Ein Klick außerhalb (auch ins Leere) beendet die Bearbeitung wie ein Fokusverlust (zentraler Klick-Filter).
            ZellBearbeitung.editorOffen(editor, () -> speichern(datumFeld != null ? datumFeld.getEditor().getText()
                    : textFeld.getText()));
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
            datumFeld = ZellBearbeitung.datumFeld(zeile.datum());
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
            // Nach der Wahl eines Tages im aufgeklappten Kalender speichern. Der Wert des Pickers zählt, nicht der Text des
            // Feldes: Beim Schließen des Kalenders ist der Text oft noch der alte (dann ginge die Wahl verloren).
            datumFeld.valueProperty().addListener((o, a, neu) -> {
                if (neu != null) {
                    speichern(Datumsformat.datum(neu));
                }
            });
            // Tage außerhalb der Beschäftigung des Job-Profils sind grau und nicht wählbar.
            LocalDate[] grenzen = aktionen.grenzen(zeile);
            if (grenzen != null) {
                datumFeld.setDayCellFactory(picker -> new DateCell() {
                    @Override
                    public void updateItem(LocalDate tag, boolean leerZelle) {
                        super.updateItem(tag, leerZelle);
                        boolean aus = !leerZelle && tag != null && !EinsatzDatum.waehlbar(tag, grenzen[0], grenzen[1]);
                        setDisable(aus);
                        setStyle(aus ? "-fx-background-color: -token-hover; -fx-text-fill: -token-text-grau;" : "");
                        setTooltip(aus ? TooltipFabrik.geteilt(EinsatzDatum.graueTagHinweis(tag, grenzen[0], grenzen[1])) : null);
                    }
                });
            }
            return datumFeld;
        }

        private void verwerfen() {
            if (fertig) {
                return;
            }
            fertig = true;
            ZellBearbeitung.editorGeschlossen(editor);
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
            ZellBearbeitung.editorGeschlossen(editor);
            try {
                List<String> hinweise = aktionen.speichern(zeile, spalte, eingabe);
                zelle.setGraphic(null);
                String text = (Sprache.englisch() ? englischerName(spalte) + " saved." : spalte + " gespeichert.")
                        + (zeile.serie() && !"Datum".equals(spalte)
                                ? Sprache.t(" Gilt nur für diesen Einsatz, die Serie bleibt.", " Applies to this shift only, the series stays.") : "");
                Statusband.zeigen(hinweise.isEmpty() ? MeldungBox.Typ.ERFOLG : MeldungBox.Typ.HINWEIS,
                        hinweise.isEmpty() ? text : text + " " + String.join(" ", hinweise));
                aktionen.nachSpeichern(zeile);
            } catch (IllegalArgumentException fehler) {
                // Der Wert springt zurück, die Zelle zeigt kurz den roten Rahmen, die Meldung steht unten.
                zuruecksetzen();
                ZellBearbeitung.fehlerRahmen(zelle);
                Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            }
        }
    }
}
