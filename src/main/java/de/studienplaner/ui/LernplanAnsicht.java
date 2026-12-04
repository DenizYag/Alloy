package de.studienplaner.ui;

import de.studienplaner.service.EntwurfText;
import de.studienplaner.service.Sprache;
import de.studienplaner.service.LernplanPlan;
import de.studienplaner.service.LernplanPlan.ModulFortschritt;
import de.studienplaner.service.LernplanText;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Die Seite Lernplaner im Rechtspanel-Muster (wie Module und Profile): links die Tabelle der Pläne (Name, Semester, Aktiv, Module,
 * Fortschritt), rechts die Statistik des gewählten Plans (je Modul Balken, Prozent, "x von y h", Ziel- und Ist-Stufe), ohne Auswahl eine
 * Übersicht. Fest unten im Panel stehen "Neuer Lernplan", "Bearbeiten", "Als Hauptplan verwenden" und "Löschen" (ohne Auswahl gesperrt mit Grund).
 * Die Seite rechnet nichts: Pläne und Texte kommen aus dem Service. Entwürfe (unvollständige Pläne) stehen als Zeile mit
 * dem Status "Unvollständig" in derselben Tabelle.
 */
final class LernplanAnsicht extends BorderPane {

    /** Rückfrage vor dem Löschen (in Tests austauschbar). */
    interface Rueckfrage {
        boolean fragen(String titel, String text, String ja);
    }

    private final Supplier<List<LernplanPlan>> plaene;
    private final Consumer<LernplanPlan> aktivSetzen;
    private final Consumer<LernplanPlan> loeschen;
    private final Rueckfrage rueckfrage;

    private final TableView<LernplanPlan> tabelle = new TableView<>();
    private final TrackerRechts rechts = new TrackerRechts();
    private final Formularbausteine.GrundKnopf bearbeitenKnopf;
    private final Formularbausteine.GrundKnopf aktivKnopf;
    private final Formularbausteine.GrundKnopf loeschenKnopf;
    private final Button neuKnopf;
    private final Consumer<LernplanPlan> bearbeiten;

    LernplanAnsicht(Supplier<List<LernplanPlan>> plaene, Runnable neu, Consumer<LernplanPlan> bearbeiten,
                    Consumer<LernplanPlan> aktivSetzen, Consumer<LernplanPlan> loeschen) {
        this(plaene, neu, bearbeiten, aktivSetzen, loeschen, (titel, text, ja) -> Formularbausteine.bestaetigen(
                de.studienplaner.service.DialogFrage.kurz(titel, text), ja, Sprache.t("Abbrechen", "Cancel"), true));
    }

    LernplanAnsicht(Supplier<List<LernplanPlan>> plaene, Runnable neu, Consumer<LernplanPlan> bearbeiten,
                    Consumer<LernplanPlan> aktivSetzen, Consumer<LernplanPlan> loeschen, Rueckfrage rueckfrage) {
        this.plaene = plaene;
        this.bearbeiten = bearbeiten;
        this.aktivSetzen = aktivSetzen;
        this.loeschen = loeschen;
        this.rueckfrage = rueckfrage;
        setPadding(new Insets(15));

        neuKnopf = PanelFuss.knopf(LernplanText.NEU, neu);
        neuKnopf.getStyleClass().add("hauptknopf");
        bearbeitenKnopf = new Formularbausteine.GrundKnopf(PanelFuss.knopf(LernplanText.BEARBEITEN, this::aktuellBearbeiten));
        aktivKnopf = new Formularbausteine.GrundKnopf(PanelFuss.knopf(LernplanText.AKTIV_SETZEN, this::aktuellAktiv));
        loeschenKnopf = new Formularbausteine.GrundKnopf(PanelFuss.knopf(LernplanText.LOESCHEN, this::aktuellLoeschen));

        // links: Überschrift und Tabelle
        Label titel = Formularbausteine.ueberschrift(LernplanText.SEITE);
        tabelleAufbauen();
        VBox links = new VBox(8, titel, tabelle);
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        setCenter(links);
        BorderPane.setMargin(rechts, new Insets(0, 0, 0, 15));
        setRight(rechts);

        tabelle.getSelectionModel().selectedItemProperty().addListener((o, alt, neuePlan) -> rechtsZeigen());
        neuLaden();
    }

    private void tabelleAufbauen() {
        TableColumn<LernplanPlan, String> name = new TableColumn<>(LernplanText.KOPF_NAME);
        name.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue().name()));
        TableColumn<LernplanPlan, String> semester = new TableColumn<>(LernplanText.KOPF_SEMESTER);
        semester.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(Formularbausteine.leerAlsStrich(z.getValue().semester())));
        TableColumn<LernplanPlan, String> aktiv = new TableColumn<>(LernplanText.KOPF_AKTIV);
        aktiv.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(statusText(z.getValue())));
        TableColumn<LernplanPlan, String> module = new TableColumn<>(LernplanText.KOPF_MODULE);
        module.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue().modulText()));
        TableColumn<LernplanPlan, String> fortschritt = new TableColumn<>(LernplanText.KOPF_FORTSCHRITT);
        fortschritt.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue().istEntwurf()
                ? EntwurfText.schrittText(z.getValue().entwurf().schritt(), z.getValue().entwurf().schritteGesamt())
                : LernplanText.planFortschritt(z.getValue().prozent(), z.getValue().bonusMin())));
        tabelle.getColumns().add(name);
        tabelle.getColumns().add(semester);
        tabelle.getColumns().add(aktiv);
        tabelle.getColumns().add(module);
        tabelle.getColumns().add(fortschritt);
        tabelle.getColumns().add(Formularbausteine.<LernplanPlan>aktionsSpalte(this::planBearbeiten, this::planLoeschen));
        Formularbausteine.spaltenBreiten(tabelle);
        for (TableColumn<LernplanPlan, String> fest : List.of(aktiv, module, fortschritt)) {
            double breite = fest == fortschritt ? 135 : fest == aktiv ? 110 : 75;
            fest.setMinWidth(breite);
            fest.setPrefWidth(breite);
            fest.setMaxWidth(breite);
        }
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.setRowFactory(t -> {
            TableRow<LernplanPlan> zeile = new TableRow<>();
            zeile.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !zeile.isEmpty()) {
                    planBearbeiten(zeile.getItem());
                }
            });
            return zeile;
        });
        VBox leer = new VBox(4, Formularbausteine.beschriftung(LernplanText.LEER), HilfeLink.satz(LernplanText.LEER_ERKLAERUNG,
                "optionen-erklaerung"));
        leer.setAlignment(Pos.CENTER);
        tabelle.setPlaceholder(leer);
    }

    private static String statusText(LernplanPlan plan) {
        return plan.istEntwurf() ? EntwurfText.UNVOLLSTAENDIG : plan.aktiv() ? LernplanText.AKTIV_JA : "–";
    }

    /** Liest die Pläne neu und zeigt das rechte Feld passend zur Auswahl. */
    void neuLaden() {
        LernplanPlan gewaehlt = tabelle.getSelectionModel().getSelectedItem();
        List<LernplanPlan> liste = plaene.get();
        tabelle.setItems(FXCollections.observableArrayList(liste));
        // Runde 15: ohne eigene Wahl (beim Öffnen, egal über welchen Weg) ist der aktive Plan gewählt, rechts steht gleich seine Statistik
        liste.stream().filter(p -> gewaehlt == null ? p.aktiv() && !p.istEntwurf()
                        : p.name().equals(gewaehlt.name()) && p.istEntwurf() == gewaehlt.istEntwurf()).findFirst()
                .ifPresent(p -> tabelle.getSelectionModel().select(p));
        rechtsZeigen();
    }

    // ---------------------------------------------------------------- Aktionen

    private void planBearbeiten(LernplanPlan plan) {
        bearbeiten.accept(plan);
    }

    private void planLoeschen(LernplanPlan plan) {
        boolean ja = plan.istEntwurf()
                ? rueckfrage.fragen(EntwurfText.loeschenTitel(plan.name()), EntwurfText.LOESCHEN_TEXT, EntwurfText.LOESCHEN_JA)
                : rueckfrage.fragen(LernplanText.loeschenTitel(plan.name()), LernplanText.loeschenText(plan.offeneEinheiten()),
                        LernplanText.LOESCHEN_JA);
        if (ja) {
            loeschen.accept(plan);
            neuLaden();
        }
    }

    private void aktuellBearbeiten() {
        LernplanPlan plan = tabelle.getSelectionModel().getSelectedItem();
        if (plan != null) {
            planBearbeiten(plan);
        }
    }

    private void aktuellAktiv() {
        LernplanPlan plan = tabelle.getSelectionModel().getSelectedItem();
        if (plan != null && !plan.aktiv() && !plan.istEntwurf()) {
            aktivSetzen.accept(plan);
            neuLaden();
        }
    }

    private void aktuellLoeschen() {
        LernplanPlan plan = tabelle.getSelectionModel().getSelectedItem();
        if (plan != null) {
            planLoeschen(plan);
        }
    }

    // ---------------------------------------------------------------- rechtes Feld

    private void rechtsZeigen() {
        LernplanPlan plan = tabelle.getSelectionModel().getSelectedItem();
        bearbeitenKnopf.setGrund(plan == null ? LernplanText.GRUND_AUSWAHL : null);
        loeschenKnopf.setGrund(plan == null ? LernplanText.GRUND_AUSWAHL : null);
        aktivKnopf.setHinweis(LernplanText.AKTIV_SETZEN_TIPP);
        aktivKnopf.setGrund(plan == null ? LernplanText.GRUND_AUSWAHL : plan.istEntwurf() ? EntwurfText.NOCH_NICHT_FERTIG
                : plan.aktiv() ? LernplanText.GRUND_SCHON_AKTIV : null);
        VBox inhalt = TrackerRechts.rahmen();
        if (plan == null) {
            inhalt.getChildren().addAll(Formularbausteine.ueberschrift(LernplanText.UEBERSICHT_TITEL),
                    TrackerRechts.hinweis(LernplanText.LEER_ERKLAERUNG));
        } else {
            inhalt.getChildren().addAll(statistik(plan));
        }
        HBox untere = new HBox(6, bearbeitenKnopf, aktivKnopf, loeschenKnopf);
        PanelFuss.setzen(inhalt, neuKnopf, untere);
        rechts.zeige(inhalt);
    }

    /** Die Statistik des gewählten Plans: Kopfzeilen und je Modul Balken, Prozent, "x von y h", Ziel- und Ist-Stufe. */
    private List<Node> statistik(LernplanPlan plan) {
        java.util.ArrayList<Node> knoten = new java.util.ArrayList<>();
        Label titel = Formularbausteine.ueberschrift(plan.name());
        titel.setWrapText(true);
        knoten.add(titel);
        knoten.add(TrackerRechts.zeile(LernplanText.PLAN_SEMESTER, Formularbausteine.leerAlsStrich(plan.semester())));
        if (plan.istEntwurf()) {
            knoten.add(TrackerRechts.hinweis(plan.entwurf().status()));
            knoten.add(PanelFuss.knopf(EntwurfText.WEITERMACHEN, () -> planBearbeiten(plan)));
            return knoten;
        }
        knoten.add(TrackerRechts.zeile(LernplanText.PLAN_STATUS, plan.aktiv() ? LernplanText.PLAN_AKTIV : LernplanText.PLAN_NICHT_AKTIV));
        knoten.add(TrackerRechts.zeile(LernplanText.PLAN_FORTSCHRITT, LernplanText.planFortschritt(plan.prozent(), plan.bonusMin())));
        knoten.add(TrackerRechts.balken(plan.prozent()));
        knoten.add(Formularbausteine.abschnittskopf(LernplanText.PLAN_MODULE_KOPF));
        if (plan.module().isEmpty()) {
            knoten.add(TrackerRechts.hinweis(LernplanText.PLAN_OHNE_MODULE));
        }
        List<de.studienplaner.service.LernplanService.BestandenImPlan> bestanden = bestandenQuelle == null ? List.of() : bestandenQuelle.get();
        for (ModulFortschritt m : plan.module()) {
            knoten.add(modulBlock(m));
            bestanden.stream().filter(b -> b.planId().equals(plan.id()) && b.modul().equals(m.modul())).findFirst()
                    .ifPresent(b -> knoten.add(bestandenZeile(b)));
        }
        return knoten;
    }

    private java.util.function.Supplier<List<de.studienplaner.service.LernplanService.BestandenImPlan>> bestandenQuelle;
    private java.util.function.Consumer<de.studienplaner.service.LernplanService.BestandenImPlan> ausPlanNehmen;

    /** Bestandene Module im Plan: orange Warnung mit Knopf; erst der Klick nimmt das Modul aus dem Plan. */
    void bestandenSetzen(java.util.function.Supplier<List<de.studienplaner.service.LernplanService.BestandenImPlan>> quelle,
                         java.util.function.Consumer<de.studienplaner.service.LernplanService.BestandenImPlan> ausPlanNehmen) {
        this.bestandenQuelle = quelle;
        this.ausPlanNehmen = ausPlanNehmen;
    }

    private Node bestandenZeile(de.studienplaner.service.LernplanService.BestandenImPlan b) {
        Label warnung = new Label("⚠ " + de.studienplaner.service.LernbilanzText.PANEL_BESTANDEN);
        warnung.getStyleClass().add("lern-ueberfaellig"); // orange, mit ⚠ (nie nur Farbe)
        warnung.setWrapText(true);
        Button knopf = new Button(de.studienplaner.service.LernbilanzText.AUS_PLAN_NEHMEN);
        knopf.setOnAction(event -> {
            ausPlanNehmen.accept(b);
            neuLaden();
        });
        return new VBox(4, warnung, knopf);
    }

    /**
     * Ein Block je Modul: der Name (bricht um), darunter ein Balken über die volle Breite, darunter links "1,5 von 56 h" (mit Bonus
     * "105 + 15 h" und ?-Symbol) und rechts "Ziel Nerd"; reicht der Plan für weniger als das Ziel, steht eine Zeile dazu.
     */
    private static Node modulBlock(ModulFortschritt m) {
        Label name = new Label(m.modul());
        name.setWrapText(true);
        name.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        name.setMaxWidth(Double.MAX_VALUE);
        name.getStyleClass().add("lern-modulname");
        Label stunden = new Label(LernplanText.fortschrittStunden(m.erledigtMin(), m.geplantMin(), m.bonusMin()));
        stunden.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        HBox links = new HBox(4, stunden);
        links.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        if (m.bonusMin() > 0) {
            links.getChildren().add(HilfeSymbol.neu(LernplanText.bonusTooltip(m.geplantMin(), m.bonusMin())));
        }
        Label ziel = new Label(LernplanText.planZiel(m.ziel()));
        ziel.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        javafx.scene.layout.Region abstand = new javafx.scene.layout.Region();
        HBox.setHgrow(abstand, javafx.scene.layout.Priority.ALWAYS);
        HBox zeile = new HBox(6, links, abstand, ziel);
        zeile.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        javafx.scene.layout.VBox block = new javafx.scene.layout.VBox(name, TrackerRechts.balken(m.prozent()), zeile);
        block.getStyleClass().add("lern-modulblock");
        String reicht = LernplanText.planReichtNur(m.ziel(), m.ist());
        if (reicht != null) {
            block.getChildren().add(TrackerRechts.hinweis(reicht));
        }
        return block;
    }

    // ---------------------------------------------------------------- für Tests

    TableView<LernplanPlan> tabelleFuerTest() { return tabelle; }
    TrackerRechts rechtsFuerTest() { return rechts; }
    Formularbausteine.GrundKnopf bearbeitenFuerTest() { return bearbeitenKnopf; }
    Formularbausteine.GrundKnopf aktivFuerTest() { return aktivKnopf; }
    Formularbausteine.GrundKnopf loeschenFuerTest() { return loeschenKnopf; }
    Button neuFuerTest() { return neuKnopf; }
}
