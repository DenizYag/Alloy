package de.studienplaner.ui;

import de.studienplaner.service.ZieleRechnung;
import de.studienplaner.service.ZieleService;
import de.studienplaner.service.ZieleService.GewohnheitZeile;
import de.studienplaner.service.ZieleText;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Runde 15 (5): der Reiter „Gewohnheiten“. Oben der Stand von heute, links die Liste (Haken für heute, Serie, ✎ ✕), rechts das Formular
 * (Name, Wochentage) und darunter die Heatmap der letzten {@value ZieleRechnung#WOCHEN} Wochen. Alle Regeln stehen im {@link ZieleService}.
 */
final class GewohnheitenAnsicht extends BorderPane implements Verlassbar {

    private final ZieleService dienst;
    private final Long profilId;
    private final Runnable geaendert;

    private final Label stand = new Label();
    private final VBox zeilen = new VBox(4);
    private final VBox heatmapFlaeche = new VBox(8);
    private final Label formularTitel = new Label();
    private final TextField name = new TextField();
    private final List<ToggleButton> tage = new ArrayList<>();
    private final Formularbausteine.GrundKnopf speichern;
    private Long gewaehlt;
    private String ausgang = "";

    GewohnheitenAnsicht(ZieleService dienst, Long profilId, Runnable geaendert) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.geaendert = geaendert;
        setPadding(new Insets(15));

        stand.getStyleClass().add("leben-wert");
        Label hinweis = Formularbausteine.grauerText(ZieleText.GEWOHNHEIT_HINWEIS);
        hinweis.setWrapText(true);
        hinweis.setMinHeight(Region.USE_PREF_SIZE);
        VBox kopf = new VBox(8, Formularbausteine.ueberschrift(ZieleText.REITER_GEWOHNHEITEN), stand, hinweis);
        setTop(kopf);
        BorderPane.setMargin(kopf, new Insets(0, 0, 10, 0));

        ScrollPane liste = new ScrollPane(zeilen);
        liste.setFitToWidth(true);
        liste.setPrefWidth(420);
        liste.setMinWidth(420);
        setLeft(liste);

        name.setPromptText(ZieleText.NAME_PROMPT);
        name.textProperty().addListener((o, a, n) -> fehlerZeigen());
        HBox tageZeile = new HBox(4);
        for (DayOfWeek tag : DayOfWeek.values()) {
            ToggleButton knopf = new ToggleButton(ZieleText.tagKurz(tag));
            knopf.setUserData(tag);
            knopf.selectedProperty().addListener((o, a, n) -> fehlerZeigen());
            tage.add(knopf);
            tageZeile.getChildren().add(knopf);
        }
        Label erklaerung = Formularbausteine.grauerText(ZieleText.TAGE_ERKLAERUNG);
        erklaerung.setWrapText(true);
        erklaerung.setMinHeight(Region.USE_PREF_SIZE);
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, () -> zeigen(null), this::loeschen, ZieleText.GEWOHNHEIT_LOESCHEN_KNOPF);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        formularTitel.getStyleClass().add("notiz-karte-titel");
        VBox formular = new VBox(10, formularTitel, Formularbausteine.beschriftung(ZieleText.NAME), name,
                Formularbausteine.beschriftung(ZieleText.WOCHENTAGE), tageZeile, erklaerung, knoepfe);
        formular.getStyleClass().add("notiz-editor");
        VBox rechts = new VBox(16, formular, heatmapFlaeche);
        HBox.setHgrow(rechts, Priority.ALWAYS);
        BorderPane.setMargin(rechts, new Insets(0, 0, 0, 16));
        setCenter(rechts);

        laden();
        zeigen(null);
    }

    /** Liste, Stand und Heatmap neu aus der Datenbank. */
    void laden() {
        List<GewohnheitZeile> liste = dienst.gewohnheiten(profilId);
        ZieleService.HeuteStand heute = ZieleService.HeuteStand.aus(liste);
        stand.setText(ZieleText.heuteStand(heute.erledigt(), heute.faellig()));
        zeilen.getChildren().clear();
        if (liste.isEmpty()) {
            zeilen.getChildren().add(Formularbausteine.grauerText(ZieleText.GEWOHNHEIT_LEER));
        }
        liste.forEach(z -> zeilen.getChildren().add(zeile(z)));
        heatmapZeigen(liste.size());
    }

    private HBox zeile(GewohnheitZeile z) {
        ErledigtSymbol haken = new ErledigtSymbol(z.heuteErledigt(), "-token-text-grau", 20, () -> abhaken(z, !z.heuteErledigt()));
        Label gewohnheit = new Label(z.name());
        Label tageText = Formularbausteine.grauerText(ZieleText.wochentage(z.tage()) + (z.heuteFaellig() ? "" : " · " + ZieleText.HEUTE_FREI));
        Label serie = new Label(ZieleText.serie(z.serie()));
        serie.setTooltip(TooltipFabrik.geteilt(ZieleText.serieTooltip(z.serie(), z.rekord())));
        Button bearbeiten = Formularbausteine.symbolKnopf(Symbole.BEARBEITEN, "Bearbeiten", Formularbausteine.SYMBOL_GRAU);
        bearbeiten.setOnAction(e -> bearbeiten(z));
        Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, "Löschen", Formularbausteine.SYMBOL_ROT);
        weg.setOnAction(e -> loeschen(z.id(), z.name()));
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        VBox text = new VBox(2, gewohnheit, tageText);
        HBox zeile = new HBox(8, haken, text, abstand, serie, bearbeiten, weg);
        zeile.setAlignment(Pos.CENTER_LEFT);
        zeile.getStyleClass().add("notiz-karte");
        zeile.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                bearbeiten(z);
            }
        });
        return zeile;
    }

    private void abhaken(GewohnheitZeile z, boolean erledigt) {
        try {
            dienst.abhaken(z.id(), dienst.heute(), erledigt);
        } catch (IllegalArgumentException falsch) {
            Statusband.zeigen(MeldungBox.Typ.WARNUNG, falsch.getMessage());
        }
        laden();
        geaendert.run();
    }

    private void heatmapZeigen(int anzahl) {
        List<ZieleRechnung.Feld> felder = dienst.heatmap(profilId).stream().flatMap(List::stream).filter(f -> !f.zukunft()).toList();
        Map<LocalDate, Integer> erledigt = new HashMap<>();
        Map<LocalDate, Integer> faellig = new HashMap<>();
        felder.forEach(f -> {
            erledigt.put(f.tag(), f.erledigt());
            faellig.put(f.tag(), f.faellig());
        });
        LocalDate heute = dienst.heute();
        Heatmap karte = new Heatmap(erledigt, felder.isEmpty() ? heute : felder.get(0).tag(), heute, Math.max(1, anzahl),
                (tag, wert) -> ZieleText.feldTooltip(tag, wert, faellig.getOrDefault(tag, 0)));
        heatmapFlaeche.getChildren().setAll(Formularbausteine.ueberschrift(ZieleText.HEATMAP), karte);
    }

    // ---------- Formular

    private void bearbeiten(GewohnheitZeile z) {
        if (verlassenErlaubt()) {
            zeigen(z);
        }
    }

    private void zeigen(GewohnheitZeile z) {
        gewaehlt = z == null ? null : z.id();
        name.setText(z == null ? "" : z.name());
        tage.forEach(t -> t.setSelected(z == null || z.tage().contains((DayOfWeek) t.getUserData())));
        formularTitel.setText(z == null ? ZieleText.NEUE_GEWOHNHEIT : ZieleText.BEARBEITEN);
        speichern.bestehend(z != null);
        ausgang = stand();
        fehlerZeigen();
    }

    private Set<DayOfWeek> gewaehlteTage() {
        Set<DayOfWeek> s = new TreeSet<>();
        tage.stream().filter(ToggleButton::isSelected).forEach(t -> s.add((DayOfWeek) t.getUserData()));
        return s;
    }

    private String fehlt() {
        if (name.getText() == null || name.getText().isBlank()) {
            return ZieleText.NAME_FEHLT;
        }
        return gewaehlteTage().isEmpty() ? ZieleText.TAGE_FEHLEN : null;
    }

    private void fehlerZeigen() {
        if (speichern != null) {
            speichern.setFehler(fehlt());
        }
    }

    private String stand() {
        return name.getText() + "|" + gewaehlteTage();
    }

    boolean hatAenderungen() {
        boolean leerNeu = gewaehlt == null && name.getText().isBlank();
        return !stand().equals(ausgang) && !leerNeu;
    }

    boolean speichern() {
        String fehler = fehlt();
        if (fehler != null) {
            FehlerKonzept.amFeld(name, fehler, speichern);
            return false;
        }
        try {
            dienst.gewohnheitSpeichern(profilId, gewaehlt, name.getText(), gewaehlteTage());
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(name, falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, ZieleText.GEWOHNHEIT_GESPEICHERT);
        zeigen(null);
        laden();
        geaendert.run();
        return true;
    }

    private void loeschen() {
        if (gewaehlt == null) {
            zeigen(null);
        } else {
            loeschen(gewaehlt, name.getText());
        }
    }

    private void loeschen(Long id, String gewohnheit) {
        if (Formularbausteine.loeschen(ZieleText.gewohnheitLoeschen(gewohnheit))) {
            dienst.gewohnheitLoeschen(id);
            if (Objects.equals(id, gewaehlt)) {
                zeigen(null);
            }
            laden();
            geaendert.run();
        }
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, () -> zeigen(null)).weiter();
    }
}
