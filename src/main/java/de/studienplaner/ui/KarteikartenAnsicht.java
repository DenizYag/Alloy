package de.studienplaner.ui;

import de.studienplaner.service.KarteikartenService;
import de.studienplaner.service.Sprache;
import de.studienplaner.service.KarteikartenService.KarteZeile;
import de.studienplaner.service.KarteikartenText;
import de.studienplaner.service.ModulZeile;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.control.ChoiceDialog;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Runde 15 (9): der Reiter „Karteikarten“ im Lern-Planer. Links die Karten (Filter je Modul), rechts das Formular (Modul, Vorder- und
 * Rückseite). „Fällige lernen“ zeigt die heute fälligen Karten nacheinander: Frage, umdrehen, gewusst oder nicht gewusst (Leitner im
 * {@link KarteikartenService}). Beim Beenden zählt die Zeit als Lernzeit (Modul des Filters, sonst freie Lernzeit).
 */
final class KarteikartenAnsicht extends BorderPane implements Verlassbar {

    private final KarteikartenService dienst;
    private final Long profilId;
    private final List<ModulZeile> module;
    private final Runnable geaendert;

    private final ComboBox<ModulZeile> filter = new ComboBox<>();
    private final Label faellig = new Label();
    private final Button lernenKnopf = new Button(KarteikartenText.LERNEN);
    private final Formularbausteine.GrundKnopf lernen = new Formularbausteine.GrundKnopf(lernenKnopf);
    private final ListView<KarteZeile> liste = new ListView<>();
    private final ComboBox<ModulZeile> modul = new ComboBox<>();
    private final TextArea vorne = new TextArea();
    private final TextArea hinten = new TextArea();
    private final Label formularTitel = new Label(KarteikartenText.NEU);
    private Formularbausteine.GrundKnopf speichern;
    private final Node uebersicht;
    private Long kartenId;
    private String ausgang = "";
    private boolean laedt;

    // Lernmodus
    private final List<KarteZeile> runde = new ArrayList<>();
    private int position;
    private int gewusst;
    private long beginn;
    private Long rundenModul;
    private boolean umgedreht;
    private final Label lernStand = new Label();
    private final Label lernModul = new Label();
    private final Label frage = new Label();
    private final Label antwort = new Label();
    private final Button umdrehen = new Button(KarteikartenText.UMDREHEN);
    private final Button jaKnopf = new Button(KarteikartenText.GEWUSST);
    private final Button neinKnopf = new Button(KarteikartenText.NICHT_GEWUSST);
    private final VBox lernFlaeche;

    KarteikartenAnsicht(KarteikartenService dienst, Long profilId, List<ModulZeile> module, Runnable geaendert) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.module = module;
        this.geaendert = geaendert;
        setPadding(new Insets(15));

        auswahl(filter, KarteikartenText.ALLE_MODULE);
        filter.getItems().add(0, null);
        filter.setPrefWidth(240);
        filter.valueProperty().addListener((o, a, n) -> {
            if (!laedt) {
                laden();
            }
        });
        lernenKnopf.getStyleClass().add("hauptknopf");
        lernenKnopf.setOnAction(e -> lernenStarten());
        faellig.getStyleClass().add("leben-wert");
        Label erklaerung = Formularbausteine.grauerText(KarteikartenText.ERKLAERUNG);
        erklaerung.setWrapText(true);
        erklaerung.setMinHeight(Region.USE_PREF_SIZE);
        Button importKnopf = new Button(KarteikartenText.IMPORT);
        importKnopf.setTooltip(TooltipFabrik.geteilt(KarteikartenText.IMPORT_TIPP));
        importKnopf.setOnAction(e -> importieren());
        HBox leiste = new HBox(12, filter, faellig, lernen, importKnopf);
        leiste.setAlignment(Pos.CENTER_LEFT);
        setTop(new VBox(8, Formularbausteine.ueberschrift(KarteikartenText.REITER), erklaerung, leiste));
        BorderPane.setMargin(getTop(), new Insets(0, 0, 10, 0));

        liste.getStyleClass().add("notiz-liste");
        liste.setPlaceholder(new Label(KarteikartenText.LEER));
        liste.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(KarteZeile k, boolean leer) {
                super.updateItem(k, leer);
                setText(null);
                if (leer || k == null) {
                    setGraphic(null);
                    return;
                }
                Label t = new Label(k.vorderseite());
                t.getStyleClass().add("notiz-karte-titel");
                t.setWrapText(true);
                Label stand = new Label(KarteikartenText.stand(k.fach(), k.faellig(), k.istFaellig()));
                stand.getStyleClass().add("notiz-karte-datum");
                Label m = new Label(modulName(k.modulId()));
                m.getStyleClass().addAll("todo-schild", "todo-schild-modul");
                HBox fuss = new HBox(8, stand, m);
                fuss.setAlignment(Pos.CENTER_LEFT);
                VBox karte = new VBox(4, t, fuss);
                karte.getStyleClass().add("notiz-karte");
                karte.setMaxWidth(320);
                setGraphic(karte);
            }
        });
        liste.getSelectionModel().selectedItemProperty().addListener((o, alt, neu) -> {
            if (laedt || neu == null || Objects.equals(neu.id(), kartenId)) {
                return;
            }
            if (!verlassenErlaubt()) {
                laedt = true;
                liste.getSelectionModel().select(alt);
                laedt = false;
                return;
            }
            zeigen(neu);
        });
        Button neu = new Button(KarteikartenText.NEU);
        neu.setOnAction(e -> {
            if (verlassenErlaubt()) {
                zeigen(null);
                vorne.requestFocus();
            }
        });
        VBox links = new VBox(8, liste, neu);
        VBox.setVgrow(liste, Priority.ALWAYS);
        links.setPrefWidth(360);
        links.setMinWidth(360);

        auswahl(modul, KarteikartenText.MODUL);
        modul.setPrefWidth(240);
        vorne.setPromptText(KarteikartenText.VORNE);
        vorne.setWrapText(true);
        vorne.setPrefRowCount(4);
        hinten.setPromptText(KarteikartenText.HINTEN);
        hinten.setWrapText(true);
        hinten.setPrefRowCount(5);
        HBox knoepfe = Formularbausteine.formularKnoepfe(Sprache.t("Speichern", "Save"), Sprache.t("Abbrechen", "Cancel"), this::speichern,
                () -> zeigen(kartenId == null ? null : liste.getSelectionModel().getSelectedItem()), this::loeschen, Sprache.t("Karte löschen", "Delete flashcard"), null);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        formularTitel.getStyleClass().add("notiz-karte-titel");
        VBox rechts = new VBox(10, formularTitel, Formularbausteine.beschriftung(KarteikartenText.MODUL), modul,
                Formularbausteine.beschriftung(KarteikartenText.VORNE), vorne, Formularbausteine.beschriftung(KarteikartenText.HINTEN), hinten, knoepfe);
        rechts.getStyleClass().add("notiz-editor");
        HBox.setHgrow(rechts, Priority.ALWAYS);
        vorne.textProperty().addListener((o, a, n) -> fehlerZeigen());
        hinten.textProperty().addListener((o, a, n) -> fehlerZeigen());
        modul.valueProperty().addListener((o, a, n) -> fehlerZeigen());
        uebersicht = new HBox(16, links, rechts);

        // Lernmodus: eine Karte auf einer ruhigen Fläche
        frage.getStyleClass().add("karteikarte-frage");
        antwort.getStyleClass().add("karteikarte-antwort");
        for (Label l : List.of(frage, antwort)) {
            l.setWrapText(true);
            l.setMinHeight(Region.USE_PREF_SIZE);
        }
        lernStand.getStyleClass().add("notiz-karte-datum");
        lernModul.getStyleClass().addAll("todo-schild", "todo-schild-modul");
        umdrehen.getStyleClass().add("hauptknopf");
        umdrehen.setOnAction(e -> umdrehen());
        jaKnopf.getStyleClass().add("hauptknopf");
        jaKnopf.setOnAction(e -> antworten(true));
        neinKnopf.setOnAction(e -> antworten(false));
        Button beenden = new Button(KarteikartenText.BEENDEN);
        beenden.setOnAction(e -> lernenBeenden());
        HBox kopf = new HBox(10, lernStand, lernModul);
        kopf.setAlignment(Pos.CENTER_LEFT);
        HBox aktionen = new HBox(10, umdrehen, jaKnopf, neinKnopf);
        aktionen.setAlignment(Pos.CENTER);
        VBox karte = new VBox(16, kopf, frage, antwort, aktionen);
        karte.getStyleClass().add("timer-flaeche");
        karte.setMaxWidth(560);
        lernFlaeche = new VBox(12, karte, beenden);
        lernFlaeche.setAlignment(Pos.TOP_CENTER);

        setCenter(uebersicht);
        laden();
        zeigen(null);
    }

    private void auswahl(ComboBox<ModulZeile> box, String platzhalter) {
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
        Formularbausteine.platzhalterAuswahl(box, platzhalter);
    }

    private ModulZeile modulZeile(Long id) {
        return id == null ? null : module.stream().filter(m -> m.id().equals(id)).findFirst().orElse(null);
    }

    private String modulName(Long id) {
        ModulZeile m = modulZeile(id);
        return m == null ? KarteikartenText.OHNE_MODUL : m.name();
    }

    private Long filterModul() {
        return filter.getValue() == null ? null : filter.getValue().id();
    }

    /** Liste und Zahl der fälligen Karten neu (die Wahl bleibt). */
    void laden() {
        Long gewaehlt = kartenId;
        laedt = true;
        liste.getItems().setAll(dienst.karten(profilId, filterModul()));
        liste.getItems().stream().filter(k -> k.id().equals(gewaehlt)).findFirst().ifPresent(k -> liste.getSelectionModel().select(k));
        laedt = false;
        int anzahl = (int) liste.getItems().stream().filter(KarteZeile::istFaellig).count();
        faellig.setText(KarteikartenText.faellig(anzahl));
        lernen.setGrund(anzahl == 0 ? KarteikartenText.LERNEN_GESPERRT : null);
    }

    private void zeigen(KarteZeile k) {
        kartenId = k == null ? null : k.id();
        modul.setValue(k == null ? filter.getValue() : modulZeile(k.modulId()));
        vorne.setText(k == null ? "" : k.vorderseite());
        hinten.setText(k == null ? "" : k.rueckseite());
        formularTitel.setText(k == null ? KarteikartenText.NEU : KarteikartenText.stand(k.fach(), k.faellig(), k.istFaellig()));
        speichern.bestehend(k != null);
        if (k == null) {
            laedt = true;
            liste.getSelectionModel().clearSelection();
            laedt = false;
        }
        ausgang = stand();
        fehlerZeigen();
    }

    private String fehlt() {
        if (modul.getValue() == null) {
            return KarteikartenText.MODUL_FEHLT;
        }
        if (vorne.getText() == null || vorne.getText().isBlank()) {
            return KarteikartenText.VORNE_FEHLT;
        }
        return hinten.getText() == null || hinten.getText().isBlank() ? KarteikartenText.HINTEN_FEHLT : null;
    }

    private void fehlerZeigen() {
        if (speichern != null) {
            speichern.setFehler(fehlt());
        }
    }

    private String stand() {
        return (modul.getValue() == null ? "" : modul.getValue().id()) + "|" + vorne.getText() + "|" + hinten.getText();
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang) && !(kartenId == null && vorne.getText().isBlank() && hinten.getText().isBlank());
    }

    boolean speichern() {
        String fehler = fehlt();
        if (fehler != null) {
            FehlerKonzept.amFeld(modul.getValue() == null ? modul : vorne.getText().isBlank() ? vorne : hinten, fehler, speichern);
            return false;
        }
        try {
            dienst.speichern(profilId, kartenId, modul.getValue().id(), vorne.getText(), hinten.getText());
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(vorne, falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, KarteikartenText.GESPEICHERT);
        zeigen(null);
        laden();
        geaendert.run();
        return true;
    }

    private void loeschen() {
        if (kartenId == null) {
            zeigen(null);
            return;
        }
        if (Formularbausteine.loeschen(Sprache.t("Karte ", "Flashcard ") + de.studienplaner.service.RueckfrageText.nameLoeschen(vorne.getText()))) {
            dienst.loeschen(kartenId);
            zeigen(null);
            laden();
            geaendert.run();
        }
    }

    /** Datei wählen, Modul wählen, Karten anlegen; die Meldung nennt neue und übersprungene Karten. */
    private void importieren() {
        if (module.isEmpty() || !verlassenErlaubt()) {
            return;
        }
        FileChooser wahl = new FileChooser();
        wahl.setTitle(KarteikartenText.IMPORT_DATEITITEL);
        wahl.getExtensionFilters().add(new FileChooser.ExtensionFilter(KarteikartenText.IMPORT_DATEITYP, "*.txt", "*.tsv", "*.csv"));
        File datei = wahl.showOpenDialog(getScene() == null ? null : getScene().getWindow());
        if (datei == null) {
            return;
        }
        List<String> namen = module.stream().map(ModulZeile::name).toList();
        ChoiceDialog<String> dialog = new ChoiceDialog<>(filter.getValue() != null ? filter.getValue().name() : namen.get(0), namen);
        dialog.setTitle(KarteikartenText.IMPORT_MODUL_TITEL);
        dialog.setHeaderText(null);
        dialog.setContentText(KarteikartenText.IMPORT_MODUL_FRAGE);
        Formularbausteine.stylen(dialog.getDialogPane());
        String gewaehlt = dialog.showAndWait().orElse(null);
        if (gewaehlt == null) {
            return;
        }
        ModulZeile ziel = module.get(namen.indexOf(gewaehlt));
        String inhalt;
        try {
            inhalt = Files.readString(datei.toPath(), StandardCharsets.UTF_8);
        } catch (IOException | UncheckedIOException nichtLesbar) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, KarteikartenText.IMPORT_LESEFEHLER);
            return;
        }
        KarteikartenService.ImportErgebnis e = dienst.importieren(profilId, ziel.id(), inhalt);
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, KarteikartenText.importiert(e.importiert(), e.uebersprungen()));
        laden();
        geaendert.run();
    }

    // ---------- Lernmodus

    void lernenStarten() {
        if (!verlassenErlaubt()) {
            return;
        }
        runde.clear();
        runde.addAll(dienst.faellige(profilId, filterModul()));
        if (runde.isEmpty()) {
            return;
        }
        rundenModul = filterModul();
        position = 0;
        gewusst = 0;
        beginn = dienst.jetztMillis();
        karteZeigen();
        setCenter(lernFlaeche);
    }

    private void karteZeigen() {
        KarteZeile k = runde.get(position);
        umgedreht = false;
        lernStand.setText(KarteikartenText.fortschritt(position + 1, runde.size()));
        lernModul.setText(modulName(k.modulId()));
        frage.setText(k.vorderseite());
        antwort.setText(k.rueckseite());
        aktionen();
    }

    private void aktionen() {
        Formularbausteine.sichtbar(antwort, umgedreht);
        Formularbausteine.sichtbar(umdrehen, !umgedreht);
        Formularbausteine.sichtbar(jaKnopf, umgedreht);
        Formularbausteine.sichtbar(neinKnopf, umgedreht);
    }

    void umdrehen() {
        umgedreht = true;
        aktionen();
    }

    void antworten(boolean gewusstJa) {
        dienst.antworten(runde.get(position).id(), gewusstJa);
        if (gewusstJa) {
            gewusst++;
        }
        position++;
        if (position < runde.size()) {
            karteZeigen();
        } else {
            lernenBeenden();
        }
    }

    /** Beendet den Lernmodus: die Zeit zählt als Lernzeit, die Meldung nennt Karten und Minuten. */
    void lernenBeenden() {
        if (getCenter() != lernFlaeche) {
            return;
        }
        int minuten = dienst.lernzeitSpeichern(profilId, rundenModul, beginn);
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, KarteikartenText.fertig(position, gewusst, minuten));
        if (minuten > 0) {
            Fortschrittsmelder.melden();
        }
        setCenter(uebersicht);
        laden();
        geaendert.run();
    }

    @Override
    public boolean verlassenErlaubt() {
        lernenBeenden(); // wer mitten im Lernen die Seite wechselt, behält seine Lernzeit
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern,
                () -> zeigen(kartenId == null ? null : liste.getSelectionModel().getSelectedItem())).weiter();
    }

    // ---------- Tests

    ListView<KarteZeile> listeFuerTest() {
        return liste;
    }

    ComboBox<ModulZeile> modulFuerTest() {
        return modul;
    }

    TextArea vorneFuerTest() {
        return vorne;
    }

    TextArea hintenFuerTest() {
        return hinten;
    }

    Label frageFuerTest() {
        return frage;
    }

    boolean lerntFuerTest() {
        return getCenter() == lernFlaeche;
    }
}
