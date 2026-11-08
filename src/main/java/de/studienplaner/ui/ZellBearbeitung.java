package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.SemesterDatum;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;
import javafx.util.Callback;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Bearbeiten in der Tabelle (wiederverwendbarer Baustein): Ein Doppelklick auf eine Zelle der Spalten "Datum",
 * "Uhrzeit" oder "Ort" bearbeitet genau diese Zelle; alle anderen Doppelklicks und das ✎ öffnen das Formular.
 * <ul>
 *   <li>Datum: DatePicker, nur die Prüfungsphase des Semesters ist wählbar, öffnet im ersten gültigen Monat;</li>
 *   <li>Uhrzeit: Textfeld HH:mm, Platzhalter 00:00, leer = keine Uhrzeit, 00:00 ist echt;</li>
 *   <li>Ort: Textfeld, höchstens 100 Zeichen.</li>
 * </ul>
 * Enter oder ein Klick woanders (Fokusverlust) speichert, Esc verwirft. Gespeichert wird nur bei geändertem Wert, über
 * dieselbe Service-Methode wie im Formular (KlausurService.terminSetzen mit allen Prüfungen). Bei einem Fehler springt
 * der Wert zurück, die Zelle bekommt kurz den roten Rahmen und die Meldung steht als FEHLER im Statusband unten.
 */
final class ZellBearbeitung {

    /** Was die Tabelle über ihre Zeilen weiß. */
    interface Quelle<T> {
        /** Id des Versuchs der Zeile; null = nicht bearbeitbar (z. B. Kopfzeilen der Semestergruppen). */
        Long versuchId(T zeile);

        LocalDate datum(T zeile);

        LocalTime uhrzeit(T zeile);

        String ort(T zeile);

        Integer semester(T zeile);

        /** Das Ergebnis des Eintrags ("Bestanden, 2,0"); null = noch geplant. Wer so einen Eintrag ändert, löscht das Ergebnis. */
        default String ergebnis(T zeile) {
            return null;
        }
    }

    private ZellBearbeitung() {
    }

    // ---------- Klick außerhalb beendet die Bearbeitung (für ALLE Tabellen) ----------

    /** Der gerade offene Editor einer Zellbearbeitung (höchstens einer) und was ein Klick außerhalb tut. */
    private record Offen(Node editor, Runnable beenden) {
    }

    private static Offen offen;

    /** Meldet einen geöffneten Editor an; {@code beenden} speichert oder verwirft wie bei einem Fokusverlust. */
    static void editorOffen(Node editor, Runnable beenden) {
        offen = new Offen(editor, beenden);
    }

    /** Der Editor ist fertig (gespeichert oder verworfen). */
    static void editorGeschlossen(Node editor) {
        if (offen != null && offen.editor() == editor) {
            offen = null;
        }
    }

    /**
     * Reine Regel: Liegt der Klick außerhalb des Editors? Ein Klick auf den Editor oder einen seiner Teile (Textfeld, Pfeilknopf
     * des Datumspickers) gehört dazu; der aufgeklappte Kalender des Pickers ist ein eigenes Fenster, seine Klicks erreichen die
     * Szene nie. Ein Ziel, das kein Knoten ist (die Szene selbst), und {@code null} zählen als außerhalb.
     */
    static boolean ausserhalb(Object ziel, Node editor) {
        for (Node knoten = ziel instanceof Node n ? n : null; knoten != null; knoten = knoten.getParent()) {
            if (knoten == editor) {
                return false;
            }
        }
        return true;
    }

    /**
     * Wird vom zentralen Klick-Filter der Szene bei jedem Mausklick gerufen (auch ins Leere, wo es keinen Fokuswechsel gibt): Ein
     * Klick außerhalb des offenen Editors beendet die Bearbeitung wie ein Fokusverlust.
     */
    static void klick(Object ziel) {
        Offen aktuell = offen;
        if (aktuell != null && ausserhalb(ziel, aktuell.editor())) {
            offen = null;
            aktuell.beenden().run();
        }
    }

    // ---------- reine Eingabelogik (testbar ohne Oberfläche) ----------

    /** Ort aus dem Eingabefeld: leer = kein Ort (null), sonst getrimmt; über 100 Zeichen wird abgelehnt. */
    static String ortLesen(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String ort = text.strip();
        if (ort.length() > Versuch.MAX_ORT_LAENGE) {
            throw new IllegalArgumentException("Der Ort darf höchstens " + Versuch.MAX_ORT_LAENGE + " Zeichen haben.");
        }
        return ort;
    }

    /**
     * Die neuen Werte nach der Bearbeitung einer Zelle: Wird das Datum geleert, verschwinden auch Uhrzeit und Ort.
     *
     * @return {Datum, Uhrzeit, Ort}
     */
    static Object[] neueWerte(String spalte, String eingabe, LocalDate datum, LocalTime uhrzeit, String ort) {
        return switch (spalte) {
            case "Datum" -> {
                LocalDate neu = Datumsformat.datumLesen(eingabe);
                yield new Object[] {neu, neu == null ? null : uhrzeit, neu == null ? null : ort};
            }
            case "Uhrzeit" -> new Object[] {datum, Datumsformat.uhrzeitOptional(eingabe), ort};
            case "Ort" -> new Object[] {datum, uhrzeit, ortLesen(eingabe)};
            default -> throw new IllegalArgumentException("Diese Spalte lässt sich nicht in der Tabelle bearbeiten.");
        };
    }

    // ---------- Einbau in eine Tabelle ----------

    /**
     * Macht die Spalten "Datum", "Uhrzeit" und "Ort" der Tabelle per Doppelklick bearbeitbar (soweit vorhanden).
     *
     * @param nachSpeichern wird nach dem Speichern mit der Versuch-Id gerufen (die Seite lädt neu, die Zeile bleibt
     *                      gewählt)
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static <T> void installieren(TableView<T> tabelle, Quelle<T> quelle, KlausurService klausurService,
                                 Studiengang studiengang, Consumer<Long> nachSpeichern) {
        for (TableColumn spalte : tabelle.getColumns()) {
            String name = Formularbausteine.spaltenTitel(spalte);
            if (!List.of("Datum", "Uhrzeit", "Ort").contains(name)) {
                continue;
            }
            Callback<TableColumn, TableCell> alt = spalte.getCellFactory();
            spalte.setCellFactory(s -> {
                TableCell zelle = alt.call((TableColumn) s);
                zelle.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
                    if (event.getClickCount() != 2 || zelle.isEmpty() || zelle.getIndex() < 0
                            || zelle.getIndex() >= tabelle.getItems().size()) {
                        return;
                    }
                    T zeile = tabelle.getItems().get(zelle.getIndex());
                    if (quelle.versuchId(zeile) == null) {
                        return;
                    }
                    event.consume(); // der Doppelklick auf der Zelle öffnet NICHT das Formular
                    if (!bearbeitbar(name, quelle.datum(zeile) != null)) {
                        Statusband.zeigen(MeldungBox.Typ.HINWEIS, KEIN_DATUM);
                        return;
                    }
                    // Regel "Ergebnis ändern": Mit Ergebnis fragt die Rückfrage, "Zeile zurücksetzen" lässt alles wie es ist
                    String ergebnis = quelle.ergebnis(zeile);
                    if (ergebnis != null && !ErgebnisAendernFrage.fragen(ergebnis)) {
                        return;
                    }
                    Sitzung<T> sitzung = new Sitzung<>(tabelle, zelle, name, zeile, quelle, klausurService, studiengang, nachSpeichern);
                    sitzung.ergebnisLoeschen = ergebnis != null;
                    sitzung.starten();
                });
                // Bearbeitbare Zellen: beim Überfahren hellblau, Textcursor, Tooltip (CSS-Klasse "bearbeitbar").
                Runnable markieren = () -> bearbeitbarMarkieren(tabelle, zelle, quelle, name);
                zelle.indexProperty().addListener((o, x, y) -> markieren.run());
                zelle.itemProperty().addListener((o, x, y) -> markieren.run());
                zelle.emptyProperty().addListener((o, x, y) -> markieren.run());
                return zelle;
            });
        }
    }

    static final String KEIN_DATUM = "Trage zuerst ein Datum ein.";

    /** Der Tooltip bearbeitbarer Zellen (in jeder Tabelle derselbe). */
    static final String TIPP = "Doppelklick zum Ändern";

    /**
     * Die EINE Stelle, die eine Zelle als bearbeitbar kennzeichnet (alle Tabellen mit Zellbearbeitung): CSS-Klasse
     * "bearbeitbar" (Hover #F0F7FF, Textcursor) und der Tooltip "Doppelklick zum Ändern" (nach 400 ms). Hat die Zelle schon
     * einen Warn-Tooltip, bleibt dieser (er erklärt das Problem). {@code zusatz} ist ein weiterer Satz im Tooltip
     * (z. B. "Verschoben, ursprünglich Mo 05.10."); null = keiner.
     */
    static void bearbeitbarSetzen(TableCell<?, ?> zelle, boolean ja, String zusatz) {
        zelle.getStyleClass().remove("bearbeitbar");
        Object alt = zelle.getProperties().remove("bearbeitTipp");
        if (alt instanceof Tooltip tipp) {
            Tooltip.uninstall(zelle, tipp);
        }
        if (ja) {
            zelle.getStyleClass().add("bearbeitbar");
            // Erst nach dem Markieren der Warnzellen prüfen, ob dort schon ein Tooltip hängt.
            Platform.runLater(() -> {
                if (zelle.getStyleClass().contains("bearbeitbar") && !zelle.getProperties().containsKey("warnTipp")
                        && !zelle.getProperties().containsKey("bearbeitTipp")) {
                    Tooltip tipp = TooltipFabrik.neu(zusatz == null ? TIPP : TIPP + "\n" + zusatz);
                    Tooltip.install(zelle, tipp);
                    zelle.getProperties().put("bearbeitTipp", tipp);
                }
            });
        }
    }

    /** Ein Datumsfeld für den Editor in einer Zelle (Format TT.MM.JJJJ, tippbar, strenge Prüfung beim Speichern). */
    static DatePicker datumFeld(LocalDate wert) {
        DatePicker feld = new DatePicker(wert);
        feld.setEditable(true);
        feld.setPromptText("TT.MM.JJJJ");
        feld.setConverter(new StringConverter<>() {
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
        feld.getEditor().setText(wert == null ? "" : Datumsformat.datum(wert));
        return feld;
    }

    /** Bei einem Fehler: Die Zelle zeigt 1,5 Sekunden den roten Rahmen. */
    static void fehlerRahmen(TableCell<?, ?> zelle) {
        FehlerZelle.setzen(zelle, true);
        PauseTransition pause = new PauseTransition(Duration.seconds(1.5));
        pause.setOnFinished(event -> FehlerZelle.setzen(zelle, false));
        pause.play();
    }

    /** Datum ist immer bearbeitbar; Uhrzeit und Ort gibt es nie ohne Datum. */
    static boolean bearbeitbar(String spalte, boolean hatDatum) {
        return "Datum".equals(spalte) || hatDatum;
    }

    /**
     * Die Tipp-Zeile unter einer Tabelle mit direkt bearbeitbaren Zellen (feste Höhe, damit sie die Knöpfe darunter
     * nie verschiebt). Sie nennt nur die Spalten, die die Tabelle wirklich hat.
     */
    static javafx.scene.layout.HBox tippZeile(TableView<?> tabelle) {
        List<String> spalten = tabelle.getColumns().stream().map(Formularbausteine::spaltenTitel)
                .filter(n -> List.of("Datum", "Uhrzeit", "Ort").contains(n)).toList();
        String namen = spalten.size() <= 1 ? String.join("", spalten)
                : String.join(", ", spalten.subList(0, spalten.size() - 1)) + " oder " + spalten.get(spalten.size() - 1);
        return InfoHinweis.tippZeile("Tipp: Doppelklick auf " + (spalten.size() == 1 ? "das " : "")
                + namen + " ändert den Wert direkt in der Tabelle. Doppelklick auf eine andere Spalte öffnet alle Angaben.");
    }

    /**
     * Setzt die CSS-Klasse "bearbeitbar" (Hover #F0F7FF, Textcursor) und den Tooltip "Doppelklick zum Ändern" nur
     * bei gefüllten Zeilen mit Versuch; Kopfzeilen der Gruppen und leere Zeilen bleiben unberührt. Hat die Zelle
     * schon einen Warn-Tooltip, bleibt dieser (er erklärt das Problem).
     */
    private static <T> void bearbeitbarMarkieren(TableView<T> tabelle, TableCell<T, ?> zelle, Quelle<T> quelle,
                                                 String spalte) {
        boolean ja = !zelle.isEmpty() && zelle.getIndex() >= 0 && zelle.getIndex() < tabelle.getItems().size()
                && quelle.versuchId(tabelle.getItems().get(zelle.getIndex())) != null
                && bearbeitbar(spalte, quelle.datum(tabelle.getItems().get(zelle.getIndex())) != null);
        bearbeitbarSetzen(zelle, ja, null);
    }

    /** Eine einzelne Bearbeitung (ein Editor in einer Zelle). */
    private static final class Sitzung<T> {
        private final TableView<T> tabelle;
        private final TableCell<T, ?> zelle;
        private final String spalte;
        private final T zeile;
        private final Quelle<T> quelle;
        private final KlausurService klausurService;
        private final Studiengang studiengang;
        private final Consumer<Long> nachSpeichern;
        private boolean fertig;
        private boolean ergebnisLoeschen;
        private Node editor;
        private DatePicker datumFeld;
        private TextField textFeld;
        private SemesterDatum.Pruefungsphase phase;
        private PhasenWahl kalender;

        Sitzung(TableView<T> tabelle, TableCell<T, ?> zelle, String spalte, T zeile, Quelle<T> quelle,
                KlausurService klausurService, Studiengang studiengang, Consumer<Long> nachSpeichern) {
            this.tabelle = tabelle;
            this.zelle = zelle;
            this.spalte = spalte;
            this.zeile = zeile;
            this.quelle = quelle;
            this.klausurService = klausurService;
            this.studiengang = studiengang;
            this.nachSpeichern = nachSpeichern;
        }

        void starten() {
            if ("Datum".equals(spalte)) {
                datumEditor();
            } else {
                textEditor();
            }
            zelle.setText(null);
            zelle.setGraphic(editor);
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

        private void textEditor() {
            textFeld = new TextField();
            if ("Uhrzeit".equals(spalte)) {
                Formularbausteine.uhrzeitFeldEinrichten(textFeld, true);
                textFeld.setText(quelle.uhrzeit(zeile) == null ? "" : Datumsformat.uhrzeit(quelle.uhrzeit(zeile)));
            } else {
                textFeld.setText(quelle.ort(zeile) == null ? "" : quelle.ort(zeile));
            }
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
            editor = textFeld;
        }

        private void datumEditor() {
            Integer semester = quelle.semester(zeile);
            phase = semester == null ? null
                    : klausurService.pruefungsphase(semester, studiengang.getAktuellesSemester());
            datumFeld = ZellBearbeitung.datumFeld(quelle.datum(zeile));
            kalender = PhasenWahl.einrichten(datumFeld, () -> phase); // öffnet im ersten erlaubten Monat (eine Stelle für alle Prüfungstermine)
            // Nur die Prüfungsphase ist wählbar.
            datumFeld.setDayCellFactory(p -> {
                DateCell tag = new DateCell() {
                    @Override
                    public void updateItem(LocalDate datum, boolean leer) {
                        super.updateItem(datum, leer);
                        boolean ausserhalb = !leer && datum != null && phase != null && !phase.enthaelt(datum);
                        setDisable(ausserhalb);
                        setStyle(ausserhalb ? "-fx-background-color: #EEEEEE; -fx-text-fill: #9E9E9E;" : "");
                        setTooltip(ausserhalb ? TooltipFabrik.geteilt("Außerhalb der Prüfungsphase von Semester "
                                + quelle.semester(zeile) + " (" + phase.kurz() + ")") : null);
                    }
                };
                return kalender.tagMerken(tag);
            });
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
            // Nach der Wahl im Kalender speichern.
            datumFeld.valueProperty().addListener((o, a, neu) -> {
                if (kalender.tagGeklickt() && !kalender.vorlaeufig() && !datumFeld.isShowing()) {
                    speichern(datumFeld.getEditor().getText());
                }
            });
            datumFeld.showingProperty().addListener((o, a, zeigt) -> {
                if (!zeigt && kalender.tagGeklickt()) {
                    speichern(datumFeld.getEditor().getText());
                }
            });
            editor = datumFeld;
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
            Long versuchId = quelle.versuchId(zeile);
            try {
                Object[] neu = neueWerte(spalte, eingabe, quelle.datum(zeile), quelle.uhrzeit(zeile), quelle.ort(zeile));
                boolean gleich = Objects.equals(neu[0], quelle.datum(zeile)) && Objects.equals(neu[1], quelle.uhrzeit(zeile))
                        && Objects.equals(neu[2], quelle.ort(zeile));
                if (gleich) {
                    zuruecksetzen();
                    return;
                }
                de.studienplaner.service.GeplantRegel.Wahl wahl = de.studienplaner.service.GeplantRegel.Wahl.FRAGEN;
                de.studienplaner.service.GeplantRegel.Folge folge = neu[0] == null || Objects.equals(neu[0], quelle.datum(zeile)) ? null
                        : klausurService.geplantFolge(versuchId, (LocalDate) neu[0]);
                if (folge != null && folge.aktion() == de.studienplaner.service.GeplantRegel.Aktion.DURCHFALLEN) {
                    wahl = FehlversuchFrage.fragen(folge.text());
                    if (wahl == null) {
                        zuruecksetzen(); // Abbrechen: nichts wird geändert
                        return;
                    }
                }
                klausurService.terminSetzen(versuchId, (LocalDate) neu[0], (LocalTime) neu[1], (String) neu[2], wahl,
                        ergebnisLoeschen);
                zelle.setGraphic(null);
                Statusband.zeigen(MeldungBox.Typ.ERFOLG, spalte + " gespeichert.");
                nachSpeichern.accept(versuchId);
                String zwei = klausurService.zweiGeplantText(versuchId);
                if (zwei != null) {
                    Statusband.zeigen(MeldungBox.Typ.WARNUNG, zwei);
                }
            } catch (IllegalArgumentException fehler) {
                // Der Wert springt zurück, die Zelle zeigt kurz den roten Rahmen, die Meldung steht unten.
                zuruecksetzen();
                fehlerRahmen(zelle);
                Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            }
        }
    }
}
