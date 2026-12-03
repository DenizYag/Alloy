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
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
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
 * Runde 15 (5): der Reiter „Habits“. Oben der Stand von heute, links die Liste (Haken für heute, Serie, ✎ ✕), rechts das Formular
 * (Name, Wiederholung: täglich, bestimmte Tage oder X-mal pro Woche) und darunter die Heatmap der letzten {@value ZieleRechnung#WOCHEN} Wochen. Alle Regeln stehen im {@link ZieleService}.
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
    private final HBox tageZeile = new HBox(4);
    private final ToggleGroup art = new ToggleGroup();
    private final ToggleButton artTaeglich = new ToggleButton(ZieleText.ART_TAEGLICH);
    private final ToggleButton artTage = new ToggleButton(ZieleText.ART_TAGE);
    private final ToggleButton artWoche = new ToggleButton(ZieleText.ART_WOCHE);
    private final Spinner<Integer> proWoche = new Spinner<>(1, 7, 3);
    private final HBox wocheZeile = new HBox(8, proWoche, new Label(ZieleText.MAL_PRO_WOCHE));
    private final Label erklaerung = Formularbausteine.grauerText("");
    private final Formularbausteine.GrundKnopf speichern;
    private final VBox tagesKarte = new VBox(8);
    private LocalDate gewaehlterTag;
    private boolean sync;
    private Long gewaehlt;
    private String ausgang = "";

    GewohnheitenAnsicht(ZieleService dienst, Long profilId, Runnable geaendert) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.geaendert = geaendert;
        setPadding(new Insets(15));
        gewaehlterTag = dienst.heute();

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
        liste.setMaxWidth(420);

        name.setPromptText(ZieleText.NAME_PROMPT);
        name.textProperty().addListener((o, a, n) -> fehlerZeigen());
        for (DayOfWeek tag : DayOfWeek.values()) {
            ToggleButton knopf = new ToggleButton(ZieleText.tagKurz(tag));
            knopf.setUserData(tag);
            knopf.selectedProperty().addListener((o, a, n) -> {
                tageGeaendert();
                fehlerZeigen();
            });
            tage.add(knopf);
            tageZeile.getChildren().add(knopf);
        }
        artTaeglich.setUserData(Art.TAEGLICH);
        artTage.setUserData(Art.TAGE);
        artWoche.setUserData(Art.WOCHE);
        HBox artZeile = new HBox(4);
        for (ToggleButton knopf : List.of(artTaeglich, artTage, artWoche)) {
            knopf.setToggleGroup(art);
            artZeile.getChildren().add(knopf);
        }
        // eine Art bleibt immer gewählt
        art.selectedToggleProperty().addListener((o, alt, neu) -> {
            if (neu == null) {
                art.selectToggle(alt);
            } else {
                if (neu == artTaeglich) {
                    alleTageSetzen();
                }
                artAnzeigen();
                fehlerZeigen();
            }
        });
        proWoche.setEditable(false);
        erklaerung.setWrapText(true);
        erklaerung.setMinHeight(Region.USE_PREF_SIZE);
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, () -> zeigen(null), this::loeschen, ZieleText.GEWOHNHEIT_LOESCHEN_KNOPF);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        formularTitel.getStyleClass().add("notiz-karte-titel");
        VBox formular = new VBox(10, formularTitel, Formularbausteine.beschriftung(ZieleText.NAME), name,
                Formularbausteine.beschriftung(ZieleText.WIEDERHOLUNG), artZeile, tageZeile, wocheZeile, erklaerung, knoepfe);
        formular.getStyleClass().add("notiz-editor");
        // links nur die Liste über die volle Höhe; rechts Formular, darunter Heatmap und Tageskarte nebeneinander
        heatmapFlaeche.getStyleClass().add("glas-karte");
        tagesKarte.getStyleClass().add("glas-karte");
        tagesKarte.setMinWidth(240);
        HBox.setHgrow(tagesKarte, Priority.ALWAYS);
        HBox unten = new HBox(16, heatmapFlaeche, tagesKarte);
        VBox rechts = new VBox(16, formular, unten);
        HBox.setHgrow(rechts, Priority.ALWAYS);
        HBox mitte = new HBox(16, liste, rechts);
        setCenter(mitte);

        laden();
        zeigen(null);
    }

    private void alleTageSetzen() {
        if (!sync) {
            sync = true;
            tage.forEach(t -> t.setSelected(true));
            sync = false;
        }
    }

    /** Ein Wochentag-Knopf wurde geändert: abgewählt = „Bestimmte Tage“, alle sieben an = „Täglich“. */
    private void tageGeaendert() {
        if (sync || gewaehlteArt() == Art.WOCHE) {
            return;
        }
        boolean alle = tage.stream().allMatch(ToggleButton::isSelected);
        art.selectToggle(alle ? artTaeglich : artTage);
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
        Label tageText = Formularbausteine.grauerText(z.inWochen()
                ? ZieleText.wocheStand(z.wocheErledigt(), z.proWoche())
                : ZieleText.wochentage(z.tage()) + (z.heuteFaellig() ? "" : " · " + ZieleText.HEUTE_FREI));
        Label wiederholung = new Label(ZieleText.wiederholung(z.tage(), z.proWoche()));
        wiederholung.getStyleClass().addAll("badge", "badge-akzent");
        Label feuer = new Label(ZieleText.FEUER);
        feuer.getStyleClass().add("serie-feuer");
        Label serie = new Label(ZieleText.serieZahl(z.serie(), z.inWochen()), feuer);
        serie.setTooltip(TooltipFabrik.geteilt(ZieleText.serieTooltip(z.serie(), z.rekord(), z.inWochen())));
        Button bearbeiten = Formularbausteine.symbolKnopf(Symbole.BEARBEITEN, "Bearbeiten", Formularbausteine.SYMBOL_GRAU);
        bearbeiten.setOnAction(e -> bearbeiten(z));
        Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, "Löschen", Formularbausteine.SYMBOL_ROT);
        weg.setOnAction(e -> loeschen(z.id(), z.name()));
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        VBox text = new VBox(2, gewohnheit, tageText);
        HBox zeile = new HBox(8, haken, text, abstand, wiederholung, serie, bearbeiten, weg);
        zeile.setAlignment(Pos.CENTER_LEFT);
        zeile.getStyleClass().addAll("notiz-karte", "glas-karte");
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
                (tag, wert) -> ZieleText.feldTooltip(tag, wert, faellig.getOrDefault(tag, 0)), 24, this::tagWaehlen);
        karte.waehle(gewaehlterTag);
        heatmapFlaeche.getChildren().setAll(Formularbausteine.ueberschrift(ZieleText.HEATMAP), karte);
        tagZeigen();
    }

    private void tagWaehlen(LocalDate tag) {
        gewaehlterTag = tag;
        tagZeigen();
    }

    /** Die Karte „Erledigt am …“: je Habit ein Haken; für vergangene Tage trägt er nach. */
    private void tagZeigen() {
        List<ZieleService.TagesZeile> liste = dienst.gewohnheitenAm(profilId, gewaehlterTag);
        VBox inhalt = new VBox(4);
        if (liste.isEmpty()) {
            inhalt.getChildren().add(Formularbausteine.grauerText(ZieleText.TAG_KEINE_HABITS));
        }
        for (ZieleService.TagesZeile t : liste) {
            ErledigtSymbol haken = new ErledigtSymbol(t.erledigt(), "-token-text-grau", 20, () -> tagAbhaken(t));
            Label text = new Label(t.name());
            HBox zeile = new HBox(8, haken, text);
            if (!t.faellig() && !t.erledigt()) {
                zeile.getChildren().add(Formularbausteine.grauerText("· " + ZieleText.TAG_FREI));
            }
            zeile.setAlignment(Pos.CENTER_LEFT);
            inhalt.getChildren().add(zeile);
        }
        ScrollPane scroll = new ScrollPane(inhalt);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        Label titel = new Label(ZieleText.erledigtAm(gewaehlterTag));
        titel.getStyleClass().add("notiz-karte-titel");
        tagesKarte.getChildren().setAll(titel, scroll);
    }

    private void tagAbhaken(ZieleService.TagesZeile t) {
        try {
            dienst.abhaken(t.id(), gewaehlterTag, !t.erledigt());
        } catch (IllegalArgumentException falsch) {
            Statusband.zeigen(MeldungBox.Typ.WARNUNG, falsch.getMessage());
        }
        laden();
        geaendert.run();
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
        sync = true;
        tage.forEach(t -> t.setSelected(z == null || z.tage().contains((DayOfWeek) t.getUserData())));
        proWoche.getValueFactory().setValue(z == null || z.proWoche() == null ? 3 : z.proWoche());
        art.selectToggle(z == null || z.tage().size() == 7 && !z.inWochen() ? artTaeglich : z.inWochen() ? artWoche : artTage);
        sync = false;
        artAnzeigen();
        formularTitel.setText(z == null ? ZieleText.NEUE_GEWOHNHEIT : ZieleText.BEARBEITEN);
        speichern.bestehend(z != null);
        ausgang = stand();
        fehlerZeigen();
    }

    private enum Art { TAEGLICH, TAGE, WOCHE }

    private Art gewaehlteArt() {
        return (Art) art.getSelectedToggle().getUserData();
    }

    /** Zeigt zur Art nur das Passende: die sieben Tage, die Zahl pro Woche oder nichts. */
    private void artAnzeigen() {
        Art a = gewaehlteArt();
        tageZeile.setVisible(a != Art.WOCHE);
        tageZeile.setManaged(a != Art.WOCHE);
        wocheZeile.setVisible(a == Art.WOCHE);
        wocheZeile.setManaged(a == Art.WOCHE);
        erklaerung.setText(a == Art.TAEGLICH ? ZieleText.TAEGLICH_ERKLAERUNG : a == Art.TAGE ? ZieleText.TAGE_ERKLAERUNG : ZieleText.WOCHE_ERKLAERUNG);
    }

    /** Die Tage, die zur Art gehören: täglich alle sieben, bei „X-mal pro Woche“ keine feste Wahl. */
    private Set<DayOfWeek> gewaehlteTage() {
        Set<DayOfWeek> s = new TreeSet<>();
        if (gewaehlteArt() == Art.TAEGLICH) {
            s.addAll(List.of(DayOfWeek.values()));
        } else if (gewaehlteArt() == Art.TAGE) {
            tage.stream().filter(ToggleButton::isSelected).forEach(t -> s.add((DayOfWeek) t.getUserData()));
        }
        return s;
    }

    private Integer proWocheWert() {
        return gewaehlteArt() == Art.WOCHE ? proWoche.getValue() : null;
    }

    private String fehlt() {
        if (name.getText() == null || name.getText().isBlank()) {
            return ZieleText.NAME_FEHLT;
        }
        return gewaehlteArt() == Art.TAGE && gewaehlteTage().isEmpty() ? ZieleText.TAGE_FEHLEN : null;
    }

    private void fehlerZeigen() {
        if (speichern != null) {
            speichern.setFehler(fehlt());
        }
    }

    private String stand() {
        return name.getText() + "|" + gewaehlteArt() + "|" + gewaehlteTage() + "|" + proWocheWert();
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
            dienst.gewohnheitSpeichern(profilId, gewaehlt, name.getText(), gewaehlteTage(), proWocheWert());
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
