package de.studienplaner.ui;

import de.studienplaner.service.LebenService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.ZieleService;
import de.studienplaner.service.ZieleService.SchrittZeile;
import de.studienplaner.service.ZieleService.ZielZeile;
import de.studienplaner.service.ZieleText;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Runde 15 (6): der Reiter „Ziele“. Links die Ziele (Fortschritt in %, Zieldatum), rechts das Formular (Titel, Zieldatum, Modul, „Ziel
 * erreicht“) und darunter die Teilschritte: Haken, hinzufügen und entfernen speichern sofort. Mit Modul gilt das Ziel als erreicht, sobald das
 * Modul bestanden ist. Alle Regeln stehen im {@link ZieleService}.
 */
final class ZieleAnsicht extends BorderPane implements Verlassbar {

    private final ZieleService dienst;
    private final Long profilId;
    private final List<ModulZeile> module;
    private final Runnable geaendert;

    private final ListView<ZielZeile> liste = new ListView<>();
    private final Label formularTitel = new Label();
    private final TextField titel = new TextField();
    private final DatePicker datum = new DatePicker();
    private final ComboBox<ModulZeile> modul = new ComboBox<>();
    private final ComboBox<LebenService.PlanZeile> sparziel = new ComboBox<>();
    private final SchalterZelle erreicht = new SchalterZelle(ZieleText.ERREICHT);
    private final VBox schrittFlaeche = new VBox(6);
    private final Formularbausteine.GrundKnopf speichern;
    private Long gewaehlt;
    private String ausgang = "";
    private boolean laedt;

    ZieleAnsicht(ZieleService dienst, Long profilId, List<ModulZeile> module, Runnable geaendert) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.module = module;
        this.geaendert = geaendert;
        setPadding(new Insets(15));
        setTop(Formularbausteine.ueberschrift(ZieleText.REITER_ZIELE));
        BorderPane.setMargin(getTop(), new Insets(0, 0, 10, 0));

        liste.getStyleClass().add("notiz-liste");
        liste.setPlaceholder(new Label(ZieleText.ZIEL_LEER));
        liste.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(ZielZeile z, boolean leer) {
                super.updateItem(z, leer);
                setText(null);
                setGraphic(leer || z == null ? null : karte(z));
            }
        });
        liste.getSelectionModel().selectedItemProperty().addListener((o, alt, neu) -> {
            if (laedt || neu == null || Objects.equals(neu.id(), gewaehlt)) {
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
        Button neu = new Button(ZieleText.NEUES_ZIEL);
        neu.setOnAction(e -> {
            if (verlassenErlaubt()) {
                zeigen(null);
                titel.requestFocus();
            }
        });
        VBox links = new VBox(8, liste, neu);
        VBox.setVgrow(liste, Priority.ALWAYS);
        links.setPrefWidth(380);
        links.setMinWidth(380);
        setLeft(links);

        titel.setPromptText(ZieleText.ZIEL_TITEL_PROMPT);
        datum.setPromptText(ZieleText.ZIELDATUM);
        modul.getItems().add(null);
        modul.getItems().addAll(module);
        modul.setConverter(new StringConverter<>() {
            @Override
            public String toString(ModulZeile m) {
                return m == null ? "" : m.name();
            }

            @Override
            public ModulZeile fromString(String s) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(modul, ZieleText.MODUL_PROMPT);
        modul.setPrefWidth(280);
        modul.setTooltip(TooltipFabrik.geteilt(ZieleText.MODUL_ERKLAERUNG));
        sparziel.getItems().add(null);
        sparziel.getItems().addAll(dienst.sparplaene(profilId));
        sparziel.setConverter(new StringConverter<>() {
            @Override
            public String toString(LebenService.PlanZeile p) {
                return p == null ? "" : p.name();
            }

            @Override
            public LebenService.PlanZeile fromString(String s) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(sparziel, ZieleText.SPARZIEL_PROMPT);
        sparziel.setPrefWidth(280);
        sparziel.setTooltip(TooltipFabrik.geteilt(ZieleText.SPARZIEL_ERKLAERUNG));
        // Modul oder Sparziel: die zuletzt getroffene Wahl gilt
        modul.valueProperty().addListener((o, a, n) -> {
            if (n != null) {
                sparziel.setValue(null);
            }
        });
        sparziel.valueProperty().addListener((o, a, n) -> {
            if (n != null) {
                modul.setValue(null);
            }
        });
        titel.textProperty().addListener((o, a, n) -> fehlerZeigen());
        datum.valueProperty().addListener((o, a, n) -> fehlerZeigen());

        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, () -> zeigen(aktuelle()), this::loeschen, ZieleText.ZIEL_LOESCHEN);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        formularTitel.getStyleClass().add("notiz-karte-titel");
        VBox formular = new VBox(10, formularTitel, Formularbausteine.beschriftung(ZieleText.ZIEL_TITEL), titel,
                Formularbausteine.beschriftung(ZieleText.ZIELDATUM), datum, Formularbausteine.beschriftung(ZieleText.MODUL_PROMPT), modul,
                Formularbausteine.beschriftung(ZieleText.SPARZIEL_PROMPT), sparziel, erreicht, knoepfe);
        formular.getStyleClass().add("notiz-editor");
        VBox rechts = new VBox(16, formular, schrittFlaeche);
        HBox.setHgrow(rechts, Priority.ALWAYS);
        BorderPane.setMargin(rechts, new Insets(0, 0, 0, 16));
        setCenter(rechts);

        laden();
        zeigen(null);
    }

    private VBox karte(ZielZeile z) {
        Label t = new Label(z.titel());
        t.getStyleClass().add("notiz-karte-titel");
        t.setWrapText(true);
        ProgressBar balken = new ProgressBar(z.prozent() / 100.0);
        balken.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(balken, Priority.ALWAYS);
        Label prozent = new Label(ZieleText.prozent(z.prozent()));
        HBox fortschritt = new HBox(8, balken, prozent);
        fortschritt.setAlignment(Pos.CENTER_LEFT);
        Label frist = new Label(ZieleText.bis(z.zieldatum(), dienst.heute()));
        frist.getStyleClass().add("notiz-karte-datum");
        Label schritte = new Label(z.modulBestanden() ? ZieleText.MODUL_BESTANDEN : z.sparplanId() != null ? ZieleText.SPARZIEL_FORTSCHRITT : ZieleText.schritte(z.erledigteSchritte(), z.schritte().size()));
        schritte.getStyleClass().add("notiz-karte-datum");
        VBox karte = new VBox(4, t, fortschritt, frist, schritte);
        karte.getStyleClass().add("notiz-karte");
        karte.setMaxWidth(340);
        return karte;
    }

    /** Liste neu aus der Datenbank (die Wahl bleibt). */
    void laden() {
        Long merk = gewaehlt;
        laedt = true;
        liste.getItems().setAll(dienst.ziele(profilId, module));
        liste.getItems().stream().filter(z -> z.id().equals(merk)).findFirst().ifPresent(z -> liste.getSelectionModel().select(z));
        laedt = false;
    }

    private ZielZeile aktuelle() {
        return liste.getItems().stream().filter(z -> z.id().equals(gewaehlt)).findFirst().orElse(null);
    }

    // ---------- Teilschritte (speichern sofort)

    private void schritteZeigen(ZielZeile z) {
        schrittFlaeche.getChildren().clear();
        if (z == null) {
            return;
        }
        schrittFlaeche.getChildren().add(Formularbausteine.ueberschrift(ZieleText.TEILSCHRITTE));
        for (SchrittZeile s : z.schritte()) {
            ErledigtSymbol haken = new ErledigtSymbol(s.erledigt(), "-token-text-grau", 20, () -> {
                dienst.schrittAbhaken(s.id(), !s.erledigt());
                neuLaden();
            });
            Label text = new Label(s.text());
            Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, ZieleText.SCHRITT_ENTFERNEN, Formularbausteine.SYMBOL_ROT);
            weg.setOnAction(e -> {
                if (Formularbausteine.loeschen("Teilschritt " + de.studienplaner.service.RueckfrageText.nameLoeschen(s.text()))) {
                    dienst.schrittEntfernen(s.id());
                    neuLaden();
                }
            });
            Region abstand = new Region();
            HBox.setHgrow(abstand, Priority.ALWAYS);
            HBox zeile = new HBox(8, haken, text, abstand, weg);
            zeile.setAlignment(Pos.CENTER_LEFT);
            schrittFlaeche.getChildren().add(zeile);
        }
        TextField neu = new TextField();
        neu.setPromptText(ZieleText.SCHRITT_PROMPT);
        neu.setOnAction(e -> {
            try {
                dienst.schrittHinzufuegen(z.id(), neu.getText());
            } catch (IllegalArgumentException falsch) {
                Statusband.zeigen(MeldungBox.Typ.WARNUNG, falsch.getMessage());
                return;
            }
            neuLaden();
        });
        schrittFlaeche.getChildren().add(neu);
    }

    /** Nach einer Änderung an den Teilschritten: Liste und Schrittliste neu, das Formular bleibt wie es ist. */
    private void neuLaden() {
        laden();
        schritteZeigen(aktuelle());
        geaendert.run();
    }

    // ---------- Formular

    private void zeigen(ZielZeile z) {
        gewaehlt = z == null ? null : z.id();
        titel.setText(z == null ? "" : z.titel());
        datum.setValue(z == null ? null : z.zieldatum());
        modul.setValue(z == null || z.modulId() == null ? null : module.stream().filter(m -> m.id().equals(z.modulId())).findFirst().orElse(null));
        sparziel.setValue(z == null || z.sparplanId() == null ? null
                : sparziel.getItems().stream().filter(s -> s != null && s.id().equals(z.sparplanId())).findFirst().orElse(null));
        erreicht.setSelected(z != null && z.handErreicht());
        formularTitel.setText(z == null ? ZieleText.NEUES_ZIEL : ZieleText.BEARBEITEN);
        speichern.bestehend(z != null);
        if (z == null) {
            laedt = true;
            liste.getSelectionModel().clearSelection();
            laedt = false;
        }
        schritteZeigen(z);
        ausgang = stand();
        fehlerZeigen();
    }

    private String fehlt() {
        if (titel.getText() == null || titel.getText().isBlank()) {
            return ZieleText.TITEL_FEHLT;
        }
        return datum.getValue() == null ? ZieleText.DATUM_FEHLT : null;
    }

    private void fehlerZeigen() {
        if (speichern != null) {
            speichern.setFehler(fehlt());
        }
    }

    private String stand() {
        LocalDate d = datum.getValue();
        return titel.getText() + "|" + d + "|" + (modul.getValue() == null ? "" : modul.getValue().id()) + "|"
                + (sparziel.getValue() == null ? "" : sparziel.getValue().id()) + "|" + erreicht.isSelected();
    }

    boolean hatAenderungen() {
        boolean leerNeu = gewaehlt == null && titel.getText().isBlank() && datum.getValue() == null;
        return !stand().equals(ausgang) && !leerNeu;
    }

    boolean speichern() {
        String fehler = fehlt();
        if (fehler != null) {
            FehlerKonzept.amFeld(titel.getText().isBlank() ? titel : datum, fehler, speichern);
            return false;
        }
        Long id;
        try {
            id = dienst.zielSpeichern(profilId, gewaehlt, titel.getText(), datum.getValue(), modul.getValue() == null ? null : modul.getValue().id(),
                    sparziel.getValue() == null ? null : sparziel.getValue().id(), erreicht.isSelected());
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(titel, falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, ZieleText.ZIEL_GESPEICHERT);
        gewaehlt = id; // ein neues Ziel bleibt gewählt, damit gleich Teilschritte dazukommen
        laden();
        zeigen(aktuelle());
        geaendert.run();
        return true;
    }

    private void loeschen() {
        ZielZeile z = aktuelle();
        if (z == null) {
            zeigen(null);
        } else if (Formularbausteine.loeschen(ZieleText.zielLoeschen(z.titel()))) {
            dienst.zielLoeschen(z.id());
            zeigen(null);
            laden();
            geaendert.run();
        }
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, () -> zeigen(aktuelle())).weiter();
    }
}
