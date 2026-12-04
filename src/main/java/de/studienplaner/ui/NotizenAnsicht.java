package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.FensterText;
import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.ProduktivService;
import de.studienplaner.service.ProduktivService.NotizZeile;
import de.studienplaner.service.ProduktivService.ToDoZeile;
import de.studienplaner.service.NotizDatei;
import de.studienplaner.service.ProduktivText;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Die Seite „Notizen“ (Bereich Produktivität) mit zwei Reitern. „To-do“: Eingabezeile (Text, Fälligkeit, Modul) und Tabelle mit Haken, Text,
 * Fällig (überfällig orange), Modul, ✎ und ✕. „Notizen“: links Suche und Liste, rechts Titel, Modul und Text. Verlassen mit Änderungen fragt
 * über {@link FormularAuswahl} (Automatisch zwischenspeichern beachtet).
 */
final class NotizenAnsicht extends BorderPane implements Verlassbar {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final ProduktivService dienst;
    private final Long profilId;
    private final List<ModulZeile> module;
    private final Map<Long, String> namen;

    // To-do
    private final TextField todoText = new TextField();
    private final DatePicker todoFaellig = new DatePicker();
    private final ComboBox<ModulZeile> todoModul = new ComboBox<>();
    private final Button todoKnopf = new Button(FensterText.HINZUFUEGEN);
    private Formularbausteine.GrundKnopf todoGrund;
    private Long todoBearbeitet;

    // Notizen
    private final TextField suche = new TextField();
    private final ListView<NotizZeile> liste = new ListView<>();
    private final TextField titel = new TextField();
    private final ComboBox<ModulZeile> notizModul = new ComboBox<>();
    private final ComboBox<ModulZeile> notizFilter = new ComboBox<>();
    private final Long startModulId;
    private final TextArea text = new TextArea();
    private Formularbausteine.GrundKnopf notizSpeichern;
    private Long notizId;
    private final Label notizGeaendert = new Label();
    private static final DateTimeFormatter NOTIZ_ZEIT = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm");
    private String notizAusgang = "";
    private boolean laedt;

    NotizenAnsicht(ProduktivService dienst, Long profilId, List<ModulZeile> module, Map<Long, String> namen) {
        this(dienst, profilId, module, namen, null);
    }

    /** Mit {@code startModulId} (aus „Notizen (n) ›“ im Modul-Panel) startet die Notizenliste gefiltert auf dieses Modul. */
    NotizenAnsicht(ProduktivService dienst, Long profilId, List<ModulZeile> module, Map<Long, String> namen, Long startModulId) {
        this.startModulId = startModulId;
        this.dienst = dienst;
        this.profilId = profilId;
        this.module = module;
        this.namen = namen;
        setPadding(new Insets(15));
        Node todo = todoReiter();
        Node notizen = notizReiter();
        // P6: Der Reiterwechsel fragt nie: beide Reiter bleiben gebaut und behalten ihre Eingaben; nur der Seitenwechsel (geheZu) schützt.
        ReiterLeiste reiter = new ReiterLeiste(i -> setCenter(i == 0 ? todo : notizen), ProduktivText.TODO, ProduktivText.NOTIZEN);
        VBox kopf = new VBox(8, Formularbausteine.ueberschrift(ProduktivText.NOTIZEN), reiter);
        kopf.setPadding(new Insets(0, 0, 10, 0));
        setTop(kopf);
        setCenter(todo);
        if (startModulId != null) {
            reiter.waehlen(1); // aus dem Modul-Panel: gleich die Notizen zeigen
        }
    }

    private void modulAuswahl(ComboBox<ModulZeile> box) {
        box.getItems().setAll(module);
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(ModulZeile m) {
                return m == null ? "" : m.name();
            }

            @Override
            public ModulZeile fromString(String s) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(box, Sprache.t("Modul (optional)", "Module (optional)"));
    }

    private ModulZeile modul(Long id) {
        return id == null ? null : module.stream().filter(m -> m.id().equals(id)).findFirst().orElse(null);
    }

    // ---------------------------------------------------------------- To-do

    private Node todoReiter() {
        todoText.setPromptText(Sprache.t("Neues To-do eintippen, Enter legt es an", "Type a new to-do, Enter adds it"));
        todoText.setOnAction(e -> todoSpeichern());
        KalenderFormular.datumFeldEinrichten(todoFaellig);
        Formularbausteine.optional(todoFaellig, Sprache.t("Leer = ohne Fälligkeit.", "Empty = no due date."));
        todoFaellig.setPrefWidth(150);
        modulAuswahl(todoModul);
        todoModul.setPrefWidth(200);
        todoKnopf.getStyleClass().add("hauptknopf");
        todoKnopf.setOnAction(e -> todoSpeichern());
        todoGrund = new Formularbausteine.GrundKnopf(todoKnopf);
        Button leeren = new Button(FensterText.ABBRECHEN);
        leeren.setOnAction(e -> todoLeeren());
        HBox zweite = new HBox(8, todoFaellig, todoModul, todoGrund, leeren);
        zweite.setAlignment(Pos.CENTER_LEFT);
        VBox eingabe = new VBox(8, todoText, zweite);
        eingabe.getStyleClass().add("todo-eingabe");

        // Wunsch des Nutzers: „Alle“ zuerst und als Standard
        todoFilter = new ReiterLeiste(i -> todosLaden(), Sprache.t("Alle", "All"), Sprache.t("Offen", "Open"), Sprache.t("Erledigt", "Done"));
        todoListe.getStyleClass().add("todo-liste");
        todoListe.setCellFactory(l -> new ToDoZelle());
        todoListe.setPlaceholder(Formularbausteine.beschriftung(ProduktivText.TODO_LEER));
        todoListe.setFocusTraversable(true);
        todoListe.setOnKeyPressed(e -> {
            ToDoZeile t = todoListe.getSelectionModel().getSelectedItem();
            if (t != null && e.getCode() == javafx.scene.input.KeyCode.SPACE) {
                dienst.todoErledigt(t.id(), !t.erledigt());
                todosLaden();
                e.consume();
            }
        });
        VBox.setVgrow(todoListe, Priority.ALWAYS);
        todosLaden();
        todoText.textProperty().addListener((o, a, n) -> todoGrund.setFehler(n == null || n.isBlank() ? ProduktivText.TODO_TEXT_FEHLT : null));
        todoGrund.setFehler(ProduktivText.TODO_TEXT_FEHLT);
        Label hinweis = Formularbausteine.grauerText(Sprache.t("Kreis anklicken (oder Leertaste) hakt ab; Doppelklick bearbeitet.", "Click the circle (or press Space) to tick off; double-click to edit."));
        VBox links = new VBox(10, eingabe, todoFilter, todoListe, hinweis);
        links.setPrefWidth(640);
        links.setMaxWidth(640);
        modulAuswahl(todoModulFilter);
        // im Filter steht hinter jedem Modul die Zahl offener To-dos; oben das Modul, an dem du zuletzt etwas eingetragen hast
        todoModulFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(ModulZeile m) {
                return m == null ? "" : m.name() + " (" + offenJeModul.getOrDefault(m.id(), 0) + ")";
            }

            @Override
            public ModulZeile fromString(String s) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(todoModulFilter, Sprache.t("Alle Module", "All modules"));
        todoModulFilter.getItems().add(0, null);
        todoModulFilter.setMaxWidth(Double.MAX_VALUE);
        todoModulFilter.valueProperty().addListener((o, a, n) -> {
            if (!filterLaedt) {
                todosLaden();
            }
        });
        todoZahlen.setHgap(16);
        todoZahlen.setVgap(6);
        VBox rechts = new VBox(10, Formularbausteine.abschnittskopf(Sprache.t("Überblick", "Overview")), todoZahlen,
                Formularbausteine.abschnittskopf(Sprache.t("Nach Modul", "By module")),
                todoModulFilter);
        rechts.setPrefWidth(300);
        rechts.setMinWidth(300);
        rechts.getStyleClass().add("todo-ueberblick");
        HBox seite = new HBox(24, links, rechts);
        HBox.setHgrow(links, Priority.ALWAYS);
        todosLaden();
        return seite;
    }

    private ReiterLeiste todoFilter;
    private final ComboBox<ModulZeile> todoModulFilter = new ComboBox<>();
    private Map<Long, Integer> offenJeModul = Map.of();
    private boolean filterLaedt;
    private final GridPane todoZahlen = new GridPane();
    private final ListView<ToDoZeile> todoListe = new ListView<>();

    /** Ein To-do als Karte: Kreis zum Abhaken, Text, Fällig- und Modul-Schild, ✎ ✕. */
    private final class ToDoZelle extends javafx.scene.control.ListCell<ToDoZeile> {
        @Override
        protected void updateItem(ToDoZeile t, boolean leer) {
            super.updateItem(t, leer);
            setText(null);
            if (leer || t == null) {
                setGraphic(null);
                setOnMouseClicked(null);
                return;
            }
            Button kreis = new Button(t.erledigt() ? Symbole.ERLEDIGT : "");
            kreis.getStyleClass().addAll("todo-kreis", t.erledigt() ? "todo-kreis-an" : "todo-kreis-aus");
            kreis.setTooltip(TooltipFabrik.geteilt(t.erledigt() ? Sprache.t("Wieder offen", "Reopen") : Sprache.t("Erledigt", "Done")));
            kreis.setOnAction(e -> {
                dienst.todoErledigt(t.id(), !t.erledigt());
                todosLaden();
            });
            Label text = new Label(t.text());
            text.getStyleClass().add(t.erledigt() ? "todo-text-erledigt" : "todo-text");
            text.setWrapText(true);
            text.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(text, Priority.ALWAYS);
            HBox karte = new HBox(10, kreis, text);
            karte.setAlignment(Pos.CENTER_LEFT);
            if (t.faellig() != null) {
                Label f = new Label((t.ueberfaellig() ? "⚠ " : t.heuteFaellig() ? Sprache.t("Heute · ", "Today · ") : "") + TAG.format(t.faellig()));
                f.getStyleClass().addAll("todo-schild", t.ueberfaellig() ? "todo-schild-alt" : t.heuteFaellig() ? "todo-schild-heute" : "todo-schild-normal");
                f.setMinWidth(Region.USE_PREF_SIZE);
                karte.getChildren().add(f);
            }
            if (t.modulId() != null) {
                Label m = new Label(ProduktivService.modulText(t.modulId(), namen));
                m.getStyleClass().addAll("todo-schild", "todo-schild-modul");
                m.setMinWidth(Region.USE_PREF_SIZE);
                m.setMaxWidth(220);
                m.setTooltip(TooltipFabrik.geteilt(m.getText()));
                karte.getChildren().add(m);
            }
            Button bearbeiten = Formularbausteine.symbolKnopf(Symbole.BEARBEITEN, Sprache.t("Bearbeiten", "Edit"), Formularbausteine.SYMBOL_GRAU);
            bearbeiten.setOnAction(e -> todoBearbeiten(t));
            Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, Sprache.t("Löschen", "Delete"), Formularbausteine.SYMBOL_ROT);
            weg.setOnAction(e -> todoLoeschen(t));
            karte.getChildren().addAll(bearbeiten, weg);
            karte.getStyleClass().add("todo-karte");
            setGraphic(karte);
            setOnMouseClicked(e -> {
                if (e.getClickCount() == 2) {
                    todoBearbeiten(t);
                }
            });
        }
    }

    /** Zahlen hinter den Modulen neu und das zuletzt bearbeitete Modul nach oben; die Wahl bleibt. */
    private void modulFilterAuffrischen(List<ToDoZeile> alle) {
        offenJeModul = ProduktivService.offeneJeModul(alle);
        List<Long> zuletzt = dienst.moduleNachLetzterAenderung(profilId);
        List<ModulZeile> sortiert = new java.util.ArrayList<>(module);
        sortiert.sort(java.util.Comparator.comparingInt(m -> zuletzt.contains(m.id()) ? zuletzt.indexOf(m.id()) : Integer.MAX_VALUE));
        ModulZeile gewaehlt = todoModulFilter.getValue();
        filterLaedt = true;
        todoModulFilter.setValue(null);
        todoModulFilter.getItems().setAll(sortiert);
        todoModulFilter.getItems().add(0, null);
        todoModulFilter.setValue(gewaehlt);
        filterLaedt = false;
    }

    private void todosLaden() {
        List<ToDoZeile> alle = dienst.todos(profilId);
        modulFilterAuffrischen(alle);
        int filter = todoFilter == null ? 0 : todoFilter.gewaehlt();
        Long modul = todoModulFilter.getValue() == null ? null : todoModulFilter.getValue().id();
        todoListe.setItems(FXCollections.observableArrayList(ProduktivService.gefiltert(alle, filter, modul)));
        ProduktivService.ToDoZahlen z = ProduktivService.ToDoZahlen.aus(ProduktivService.gefiltert(alle, 0, modul));
        if (todoFilter != null) {
            todoFilter.knoepfeFuerTest().get(0).setText(Sprache.t("Alle (", "All (") + (z.offen() + z.erledigt()) + ")");
            todoFilter.knoepfeFuerTest().get(1).setText(Sprache.t("Offen (", "Open (") + z.offen() + ")");
            todoFilter.knoepfeFuerTest().get(2).setText(Sprache.t("Erledigt (", "Done (") + z.erledigt() + ")");
        }
        todoZahlen.getChildren().clear();
        String[][] zeilen = {{Sprache.t("Offen", "Open"), String.valueOf(z.offen())},
                {Sprache.t("Davon überfällig", "Of which overdue"), z.ueberfaellig() == 0 ? "0" : "⚠ " + z.ueberfaellig()},
                {Sprache.t("Heute fällig", "Due today"), String.valueOf(z.heute())}, {Sprache.t("Erledigt", "Done"), "✓ " + z.erledigt()}};
        for (int i = 0; i < zeilen.length; i++) {
            Label wert = new Label(zeilen[i][1]);
            wert.getStyleClass().add(i == 1 && z.ueberfaellig() > 0 ? "todo-ueberfaellig" : "leben-wert");
            todoZahlen.addRow(i, Formularbausteine.beschriftung(zeilen[i][0]), wert);
        }
    }

    void todoSpeichern() {
        if (todoText.getText() == null || todoText.getText().isBlank()) {
            FehlerKonzept.amFeld(todoText, ProduktivText.TODO_TEXT_FEHLT, todoGrund);
            return;
        }
        LocalDate faellig;
        try {
            faellig = todoFaellig.getEditor().getText().isBlank() ? null : Datumsformat.datumLesen(todoFaellig.getEditor().getText());
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(todoFaellig, falsch.getMessage(), todoGrund);
            return;
        }
        try {
            dienst.todoSpeichern(profilId, todoBearbeitet, todoText.getText(), faellig, todoModul.getValue() == null ? null : todoModul.getValue().id());
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(todoText, falsch.getMessage(), todoGrund);
            return;
        }
        todoLeeren();
        todosLaden();
    }

    private void todoLeeren() {
        todoBearbeitet = null;
        todoText.clear();
        todoFaellig.setValue(null);
        todoFaellig.getEditor().clear();
        todoModul.setValue(null);
        todoKnopf.setText(Sprache.t("Hinzufügen", "Add"));
    }

    private void todoBearbeiten(ToDoZeile t) {
        todoBearbeitet = t.id();
        todoText.setText(t.text());
        todoFaellig.setValue(t.faellig());
        todoModul.setValue(modul(t.modulId()));
        todoKnopf.setText(Sprache.t("Speichern", "Save"));
        todoText.requestFocus();
    }

    private void todoLoeschen(ToDoZeile t) {
        if (Formularbausteine.loeschen(Sprache.t("To-do ", "To-do ") +de.studienplaner.service.RueckfrageText.nameLoeschen(t.text()))) {
            dienst.todoLoeschen(t.id());
            if (Objects.equals(todoBearbeitet, t.id())) {
                todoLeeren();
            }
            todosLaden();
        }
    }

    // ---------------------------------------------------------------- Notizen

    private Node notizReiter() {
        suche.setPromptText(Sprache.t("Notizen durchsuchen", "Search notes"));
        suche.getStyleClass().add("notiz-suche");
        suche.textProperty().addListener((o, a, n) -> notizenLaden());
        liste.getStyleClass().add("notiz-liste");
        liste.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(NotizZeile n, boolean leer) {
                super.updateItem(n, leer);
                setText(null);
                if (leer || n == null) {
                    setGraphic(null);
                    return;
                }
                Label t = new Label(n.titel());
                t.getStyleClass().add("notiz-karte-titel");
                String inhalt = n.text() == null ? "" : n.text().strip().replaceAll("\\s+", " ");
                Label vorschau = new Label(inhalt.isEmpty() ? Sprache.t("Noch kein Text", "No text yet") : inhalt.length() > 90 ? inhalt.substring(0, 90).strip() : inhalt);
                vorschau.getStyleClass().add("notiz-karte-vorschau");
                vorschau.setWrapText(true);
                vorschau.setMaxHeight(36);
                Label datum = new Label(n.geaendert() == null ? "" : NOTIZ_ZEIT.format(n.geaendert()));
                datum.getStyleClass().add("notiz-karte-datum");
                HBox fuss = new HBox(8, datum);
                fuss.setAlignment(Pos.CENTER_LEFT);
                if (n.modulId() != null) {
                    Label m = new Label(ProduktivService.modulText(n.modulId(), namen));
                    m.getStyleClass().addAll("todo-schild", "todo-schild-modul");
                    fuss.getChildren().add(m);
                }
                VBox karte = new VBox(4, t, vorschau, fuss);
                karte.getStyleClass().add("notiz-karte");
                karte.setMaxWidth(320);
                setGraphic(karte);
            }
        });
        liste.getSelectionModel().selectedItemProperty().addListener((o, alt, neu) -> {
            if (laedt || neu == null || Objects.equals(neu.id(), notizId)) {
                return;
            }
            if (!verlassenErlaubt()) {
                laedt = true;
                liste.getSelectionModel().select(alt);
                laedt = false;
                return;
            }
            notizZeigen(neu);
        });
        Button neu = new Button(AnsichtText.NEUE_NOTIZ);
        neu.getStyleClass().add("hauptknopf");
        neu.setOnAction(e -> {
            if (verlassenErlaubt()) {
                notizZeigen(null);
                titel.requestFocus();
            }
        });
        Button export = new Button(AnsichtText.EXPORTIEREN);
        export.setTooltip(TooltipFabrik.geteilt(Sprache.t("Die gewählte Notiz als .txt-Datei speichern.", "Save the selected note as a .txt file.")));
        export.setOnAction(e -> exportieren(false));
        Button alle = new Button(AnsichtText.ALLE_EXPORTIEREN);
        alle.setTooltip(TooltipFabrik.geteilt(Sprache.t("Alle Notizen als .txt-Dateien in einen Ordner speichern.", "Save all notes as .txt files in a folder.")));
        alle.setOnAction(e -> exportieren(true));
        Ablagefeld ziehen = new Ablagefeld(Sprache.t("NOTIZEN IMPORTIEREN", "IMPORT NOTES"),
                Sprache.t("Textdateien (.txt), auch mehrere: jede wird eine Notiz", "Text files (.txt), several allowed: each becomes a note"), List.of(".txt"),
                () -> {
                    List<java.io.File> dateien = LifestyleImporte.waehlen(liste, Sprache.t("Notizen importieren", "Import notes"), Sprache.t("Textdateien", "Text files"),List.of(".txt"));
                    if (!dateien.isEmpty()) {
                        importieren(dateien);
                    }
                }, this::importieren).breit();
        modulAuswahl(notizFilter);
        notizFilter.getItems().add(0, null);
        notizFilter.setMaxWidth(Double.MAX_VALUE);
        Formularbausteine.platzhalterAuswahl(notizFilter, Sprache.t("Alle Module", "All modules"));
        notizFilter.setValue(modul(startModulId));
        notizFilter.valueProperty().addListener((o, a, n) -> notizenLaden());
        VBox links = new VBox(8, suche, notizFilter, liste, new HBox(8, neu, export, alle), ziehen);
        VBox.setVgrow(liste, Priority.ALWAYS);
        links.setPrefWidth(360);
        links.setMinWidth(360);

        titel.setPromptText(Sprache.t("Titel", "Title"));
        titel.getStyleClass().add("notiz-titel");
        modulAuswahl(notizModul);
        notizModul.setPrefWidth(240);
        text.setWrapText(true);
        text.setPromptText(Sprache.t("Schreib hier deine Notiz.", "Write your note here."));
        text.getStyleClass().add("notiz-text");
        HBox knoepfe = Formularbausteine.formularKnoepfe(Sprache.t("Speichern", "Save"), Sprache.t("Abbrechen", "Cancel"), this::notizSpeichern,
                () -> notizZeigen(notizId == null ? null : liste.getSelectionModel().getSelectedItem()), this::notizLoeschen,
                Sprache.t("Notiz löschen", "Delete note"), null);
        notizSpeichern = Formularbausteine.speichernKnopf(knoepfe);
        notizGeaendert.getStyleClass().add("notiz-karte-datum");
        HBox meta = new HBox(12, notizModul, notizGeaendert);
        meta.setAlignment(Pos.CENTER_LEFT);
        VBox rechts = new VBox(10, titel, meta, text, knoepfe);
        rechts.getStyleClass().add("notiz-editor");
        VBox.setVgrow(text, Priority.ALWAYS);
        HBox.setHgrow(rechts, Priority.ALWAYS);
        titel.textProperty().addListener((o, a, n) -> notizSpeichern.setFehler(n == null || n.isBlank() ? ProduktivText.NOTIZ_TITEL_FEHLT : null));
        notizenLaden();
        notizZeigen(null);
        HBox reiter = new HBox(16, links, rechts);
        return reiter;
    }

    /** Jede .txt-Datei wird eine Notiz (Titel = Dateiname); andere Dateien und zu große werden übersprungen. Der Inhalt wird nicht geloggt. */
    int importieren(List<java.io.File> dateien) {
        if (!verlassenErlaubt()) {
            return 0;
        }
        int neu = 0;
        int uebersprungen = 0;
        for (java.io.File f : dateien) {
            try {
                if (!NotizDatei.istText(f.getName()) || f.length() > NotizDatei.MAX_BYTES) {
                    uebersprungen++;
                    continue;
                }
                dienst.notizSpeichern(profilId, null, NotizDatei.titel(f.getName()), NotizDatei.text(java.nio.file.Files.readAllBytes(f.toPath())), null);
                neu++;
            } catch (java.io.IOException | IllegalArgumentException kaputt) {
                uebersprungen++;
            }
        }
        notizenLaden();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.englisch()
                ? neu + (neu == 1 ? " note" : " notes") + " created"
                        + (uebersprungen > 0 ? ", " + uebersprungen + " file(s) skipped (not .txt or too large)." : ".")
                : neu + (neu == 1 ? " Notiz" : " Notizen") + " angelegt"
                        + (uebersprungen > 0 ? ", " + uebersprungen + " Datei(en) übersprungen (keine .txt oder zu groß)." : "."));
        return neu;
    }

    private void exportieren(boolean alle) {
        List<NotizZeile> wahl = alle ? dienst.notizen(profilId, "") : liste.getSelectionModel().getSelectedItem() == null ? List.of()
                : List.of(liste.getSelectionModel().getSelectedItem());
        if (wahl.isEmpty()) {
            FehlerKonzept.amKnopf(alle ? Sprache.t("Es gibt noch keine Notiz.", "There is no note yet.")
                    : Sprache.t("Wähle links zuerst eine Notiz.", "Choose a note on the left first."), liste);
            return;
        }
        javafx.stage.DirectoryChooser ordner = new javafx.stage.DirectoryChooser();
        ordner.setTitle(Sprache.t("Ordner für die .txt-Dateien", "Folder for the .txt files"));
        java.io.File ziel = ordner.showDialog(getScene() == null ? null : getScene().getWindow());
        if (ziel != null) {
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, exportieren(wahl, ziel.toPath()) + Sprache.t(" Datei(en) gespeichert.", " file(s) saved."));
        }
    }

    /** Schreibt die Notizen als .txt (UTF-8) in den Ordner; vorhandene Dateien werden nie überschrieben. */
    static int exportieren(List<NotizZeile> notizen, java.nio.file.Path ordner) {
        java.util.Set<String> vorhanden = new java.util.HashSet<>();
        java.io.File[] da = ordner.toFile().listFiles();
        if (da != null) {
            for (java.io.File f : da) {
                vorhanden.add(f.getName());
            }
        }
        int geschrieben = 0;
        for (NotizZeile n : notizen) {
            String name = NotizDatei.dateiname(n.titel(), vorhanden);
            try {
                java.nio.file.Files.writeString(ordner.resolve(name), n.text() == null ? "" : n.text(), java.nio.charset.StandardCharsets.UTF_8,
                        java.nio.file.StandardOpenOption.CREATE_NEW);
                vorhanden.add(name);
                geschrieben++;
            } catch (java.io.IOException schreibfehler) {
                // eine Datei, die sich nicht schreiben lässt, hält die anderen nicht auf
            }
        }
        return geschrieben;
    }

    private void notizenLaden() {
        ModulZeile filter = notizFilter.getValue();
        List<NotizZeile> zeilen = dienst.notizen(profilId, suche.getText(), filter == null ? null : filter.id());
        laedt = true;
        liste.setItems(FXCollections.observableArrayList(zeilen));
        zeilen.stream().filter(n -> Objects.equals(n.id(), notizId)).findFirst().ifPresent(n -> liste.getSelectionModel().select(n));
        laedt = false;
        boolean ohneSuche = suche.getText() == null || suche.getText().isBlank();
        liste.setPlaceholder(new Label(!ohneSuche ? ProduktivText.NOTIZ_SUCHE_LEER : filter != null ? ProduktivText.NOTIZ_MODUL_LEER : ProduktivText.NOTIZ_LEER));
    }

    private void notizZeigen(NotizZeile n) {
        notizId = n == null ? null : n.id();
        titel.setText(n == null ? "" : n.titel());
        text.setText(n == null ? "" : n.text());
        notizModul.setValue(n == null ? notizFilter.getValue() : modul(n.modulId())); // eine neue Notiz bekommt das gefilterte Modul
        notizGeaendert.setText(n == null || n.geaendert() == null ? Sprache.t("Neue Notiz", "New note") : Sprache.t("Zuletzt geändert am ", "Last changed on ") +NOTIZ_ZEIT.format(n.geaendert()));
        notizAusgang = notizStand();
        notizSpeichern.setFehler(titel.getText().isBlank() ? ProduktivText.NOTIZ_TITEL_FEHLT : null);
    }

    private String notizStand() {
        return titel.getText() + "|" + text.getText() + "|" + (notizModul.getValue() == null ? "" : notizModul.getValue().id());
    }

    boolean hatAenderungen() {
        boolean notiz = !notizStand().equals(notizAusgang) && !(notizId == null && titel.getText().isBlank() && text.getText().isBlank());
        boolean todo = todoBearbeitet != null || !todoText.getText().isBlank();
        return notiz || todo;
    }

    boolean notizSpeichern() {
        if (titel.getText() == null || titel.getText().isBlank()) {
            FehlerKonzept.amFeld(titel, ProduktivText.NOTIZ_TITEL_FEHLT, notizSpeichern);
            return false;
        }
        try {
            notizId = dienst.notizSpeichern(profilId, notizId, titel.getText(), text.getText(), notizModul.getValue() == null ? null : notizModul.getValue().id());
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(titel, falsch.getMessage(), notizSpeichern);
            return false;
        }
        notizAusgang = notizStand();
        notizenLaden();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, ProduktivText.NOTIZ_GESPEICHERT);
        return true;
    }

    private void notizLoeschen() {
        if (notizId == null) {
            notizZeigen(null);
            return;
        }
        if (Formularbausteine.loeschen(Sprache.t("Notiz ", "Note ") +de.studienplaner.service.RueckfrageText.nameLoeschen(titel.getText()))) {
            dienst.notizLoeschen(notizId);
            notizZeigen(null);
            notizenLaden();
        }
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, () -> {
            boolean ok = true;
            if (!notizStand().equals(notizAusgang) && !(notizId == null && titel.getText().isBlank() && text.getText().isBlank())) {
                ok = notizSpeichern();
            }
            if (ok && (todoBearbeitet != null || !todoText.getText().isBlank())) {
                todoSpeichern();
                ok = todoBearbeitet == null && todoText.getText().isBlank();
            }
            return ok;
        }, () -> {
            todoLeeren();
            notizZeigen(notizId == null ? null : liste.getItems().stream().filter(n -> n.id().equals(notizId)).findFirst().orElse(null));
        }).weiter();
    }

    // ---------- Tests

    ListView<ToDoZeile> todoTabelleFuerTest() {
        return todoListe;
    }

    TextField todoTextFuerTest() {
        return todoText;
    }

    TextField titelFuerTest() {
        return titel;
    }

    TextArea textFuerTest() {
        return text;
    }

    ListView<NotizZeile> listeFuerTest() {
        return liste;
    }
}
