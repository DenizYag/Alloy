package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.FensterText;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.SemesterDatum;
import de.studienplaner.service.SemesterplanBewertung;
import de.studienplaner.service.SemesterplanDaten;
import de.studienplaner.service.SemesterplanDaten.GruppeDaten;
import de.studienplaner.service.SemesterplanDaten.ModulPlan;
import de.studienplaner.service.SemesterplanKandidat;
import de.studienplaner.service.SemesterplanService;
import de.studienplaner.service.SemesterplanText;
import de.studienplaner.service.SemesterplanVerteiler;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Der Ablauf „Semesterplan“: 1 Einstellungen (Semester, Punkte, Module, Zeitwünsche mit Prio-Reglern), 2 Module (passende Module mit Haken
 * „Im Plan“, Anwesend-Haken, Gruppen), 3 Plan (Wochenplan, gewählte Module mit Gruppe, Schlössern und Status, Bewertung und Warnungen).
 * Der Plan ist ein Entwurf ({@link EntwurfAblauf}, {@link EntwurfSteuerung}); „Als aktiven Plan verwenden“ trägt ihn in den Kalender ein.
 * Alle Zahlen und Texte kommen aus {@link SemesterplanService}, {@link SemesterplanVerteiler}, {@link SemesterplanBewertung} und
 * {@link SemesterplanText}; die Seite rechnet nichts.
 */
final class SemesterplanAssistent extends BorderPane implements Verlassbar, de.studienplaner.service.EntwurfAblauf {

    /** Aktivieren-Rückfrage: Antwort null = Abbrechen, sonst „Prüfungsversuche anlegen“ an oder aus. Tests ersetzen sie. */
    static java.util.function.Function<String, Boolean> aktivierenFrage = AktivierenDialog::fragen;
    /** „Lernplan für diese Module erstellen?“; Tests ersetzen sie. */
    static BiPredicate<String, String> lernplanFrage = (titel, text) -> Formularbausteine.bestaetigen(titel, text, Sprache.t("Lernplan erstellen", "Create study plan"), Sprache.t("Nein", "No"));

    private final SemesterplanService service;
    private final Long profilId;
    private final Runnable zurListe;
    private final java.util.function.BiConsumer<Integer, List<Long>> lernplanOeffnen;
    private final Supplier<Window> fenster;
    private final EntwurfSteuerung steuerung;
    private final SchrittAnzeige schritte = new SchrittAnzeige(SemesterplanText.SCHRITTE.size(), this::geheZu);
    private final VBox inhalt = new VBox(10);
    private final SemesterplanService.Grundlage grundlage;
    private SemesterplanDaten d;
    private String ausgang;
    private int aktuell;
    private ImportFuss.Knoepfe fuss;
    private List<SemesterplanKandidat> kandidaten = List.of();
    private Map<Long, String> namen = Map.of();
    private SemesterplanVerteiler.Ergebnis ergebnis;
    private final Set<String> gesehen = new HashSet<>();
    private boolean fertig;
    private Formularbausteine.GrundKnopf hinzufuegenKnopf;

    SemesterplanAssistent(SemesterplanService service, Long profilId, Map<Long, String> namen, EntwurfSteuerung steuerung, Runnable zurListe,
                          java.util.function.BiConsumer<Integer, List<Long>> lernplanOeffnen, Supplier<Window> fenster) {
        this.service = service;
        this.profilId = profilId;
        this.namen = namen;
        this.steuerung = steuerung;
        this.zurListe = zurListe;
        this.lernplanOeffnen = lernplanOeffnen;
        this.fenster = fenster;
        this.grundlage = service.grundlage(profilId);
        this.d = service.neuerPlan(profilId, grundlage.standardSemester());
        ausgangSetzen();
        VBox kopf = new VBox(8, Formularbausteine.ueberschrift(SemesterplanText.TITEL), schritte);
        kopf.setPadding(new Insets(15, 15, 0, 15));
        setTop(kopf);
        ScrollPane scroll = new ScrollPane(inhalt);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        // ohne Rahmen und ohne Fokus: keine Linie direkt unter den Schritten, ein Klick ins Leere markiert nichts
        scroll.getStyleClass().add("panel-scroll");
        scroll.setFocusTraversable(false);
        inhalt.setPadding(new Insets(16, 15, 12, 15));
        setCenter(scroll);
        fuss = ImportFuss.bauen(Sprache.t("Weiter", "Next"),() -> geheZu(aktuell - 1), () -> geheZu(aktuell + 1), zurListe);
        BorderPane.setMargin(fuss.fuss(), new Insets(0, 15, 12, 15));
        setBottom(fuss.fuss());
        geheZu(0);
    }

    private void ausgangSetzen() {
        ausgang = d.alsText();
    }

    boolean hatAenderungen() {
        return !d.alsText().equals(ausgang);
    }

    // ---------------------------------------------------------------- Schritte

    /** Warum ein Schritt (noch) nicht geht; null = erreichbar. */
    String sperrGrund(int schritt) {
        if (schritt >= 1 && d.mindestLp <= 0) {
            return SemesterplanText.MINDEST_FEHLT;
        }
        if (schritt >= 2 && d.module.stream().noneMatch(mp -> mp.imPlan && waehlbar(mp.modulId))) {
            return kandidaten().stream().noneMatch(k -> !k.gesperrt()) ? SemesterplanText.KEINE_MODULE : SemesterplanText.WEITER_OHNE_MODUL;
        }
        return null;
    }

    private boolean waehlbar(long modulId) {
        return kandidaten().stream().anyMatch(k -> k.modulId() == modulId && !k.gesperrt());
    }

    private List<SemesterplanKandidat> kandidaten() {
        if (kandidaten.isEmpty() || kandidatenSemester != d.semester) {
            kandidaten = service.kandidaten(profilId, d.semester);
            kandidatenSemester = d.semester;
            // neue Module sind im Plan (Standard: alle wählbaren angehakt)
            kandidaten.stream().filter(k -> !k.gesperrt()).forEach(k -> d.modulOderNeu(k.modulId()));
        }
        return kandidaten;
    }

    private int kandidatenSemester = -1;

    void geheZu(int schritt) {
        if (schritt < 0 || schritt >= SemesterplanText.SCHRITTE.size()) {
            return;
        }
        String grund = sperrGrund(schritt);
        if (grund != null) {
            FehlerKonzept.amKnopf(grund, fuss.weiter());
            return;
        }
        aktuell = schritt;
        inhalt.getChildren().setAll(switch (schritt) {
            case 0 -> schritt1();
            case 1 -> schritt2();
            default -> schritt3();
        });
        schritte.aktualisieren(aktuell, i -> i < aktuell, this::sperrGrund, (i, f) -> (f ? "✓ " : (i + 1) + " ") + SemesterplanText.SCHRITTE.get(i));
        fuss.zurueck().setGrund(aktuell == 0 ? ImportText_ZURUECK_GRUND : null);
        ImportFuss.weiterSetzen(fuss.weiter(), aktuell == 2 ? Sprache.t("Du bist im letzten Schritt. Speichere den Plan oder verwende ihn als aktiven Plan.",
                "You are on the last step. Save the plan or use it as the active plan.") : sperrGrund(aktuell + 1));
    }

    private static final String ImportText_ZURUECK_GRUND = Sprache.t("Du bist im ersten Schritt.", "You are on the first step.");

    // ---------------------------------------------------------------- Schritt 1: Einstellungen

    private Node schritt1() {
        ComboBox<SemesterDatum> semester = new ComboBox<>(FXCollections.observableArrayList(grundlage.semester()));
        semester.setConverter(new StringConverter<>() {
            @Override
            public String toString(SemesterDatum s) {
                return s == null ? "" : de.studienplaner.service.SemesterName.mitAktuell(s.name(), s.aktuell());
            }

            @Override
            public SemesterDatum fromString(String s) {
                return null;
            }
        });
        grundlage.semester().stream().filter(s -> s.nummer() == d.semester).findFirst().ifPresent(semester::setValue);
        semester.setPrefWidth(240);
        semester.valueProperty().addListener((o, a, n) -> {
            if (n != null && n.nummer() != d.semester) {
                d.semester = n.nummer();
                d.geplant = false;
                kandidaten = List.of();
                geheZu(0);
            }
        });
        TextField mindest = Formularbausteine.zahlenFeld(d.mindestLp);
        mindest.setPrefWidth(80);
        mindest.textProperty().addListener((o, a, n) -> {
            d.mindestLp = Formularbausteine.zahlOderNull(mindest);
            ImportFuss.weiterSetzen(fuss.weiter(), sperrGrund(1));
            hinweisMindest(mindest);
        });
        ComboBox<Integer> module = new ComboBox<>(FXCollections.observableArrayList(java.util.stream.IntStream.rangeClosed(1, 12).boxed().toList()));
        module.setValue(d.hoechstensModule);
        module.valueProperty().addListener((o, a, n) -> d.hoechstensModule = n == null ? 6 : n);
        ComboBox<Integer> lp = new ComboBox<>(FXCollections.observableArrayList(grundlage.lpWerte()));
        lp.setValue(d.hoechsteLp > 0 ? d.hoechsteLp : grundlage.lpWerte().isEmpty() ? null : grundlage.lpWerte().get(grundlage.lpWerte().size() - 1));
        lp.valueProperty().addListener((o, a, n) -> d.hoechsteLp = n == null ? 0 : n);
        SchalterZelle pflicht = new SchalterZelle(SemesterplanText.PFLICHT_IMMER);
        pflicht.setSelected(d.pflichtImmer);
        pflicht.selectedProperty().addListener((o, a, n) -> d.pflichtImmer = n);
        pflicht.setTooltip(TooltipFabrik.geteilt(SemesterplanText.PFLICHT_IMMER_TIPP));

        GridPane links = new GridPane();
        links.setHgap(12);
        links.setVgap(10);
        links.addRow(0, Formularbausteine.beschriftung(Sprache.t("Semester", "Semester")), semester);
        links.addRow(1, Formularbausteine.erklaertesLabel(Leistungseinheit.text(Sprache.t("Mindestens {LP}", "At least {LP}")),
                Leistungseinheit.text(Sprache.t("So viele {LP} willst du mindestens schaffen. Ab dem 1,2-Fachen warnt der Plan.",
                        "You want to earn at least this many {LP}. From 1.2 times that the plan warns you."))), mindest);
        links.addRow(2, Formularbausteine.beschriftung(Sprache.t("Höchstens Module", "At most modules")), module);
        links.addRow(3, Formularbausteine.erklaertesLabel(Leistungseinheit.text(Sprache.t("Höchste {LP} je Modul", "Maximum {LP} per module")),
                Leistungseinheit.text(Sprache.t("Module mit mehr {LP} kommen nicht in Frage.", "Modules with more {LP} are not considered."))), lp);
        links.add(pflicht, 0, 4, 2, 1);
        links.add(mindestHinweis, 0, 5, 2, 1);
        mindestHinweis.getStyleClass().add("plausi-hinweis");
        mindestHinweis.setWrapText(true);
        hinweisMindest(mindest);

        GridPane rechts = new GridPane();
        rechts.setHgap(12);
        rechts.setVgap(10);
        SemesterplanDaten.Wuensche w = d.wuensche;
        int z = 0;
        rechts.add(Formularbausteine.abschnittskopf(Sprache.t("Zeitwünsche", "Time preferences")), 0, z++, 3, 1);
        wunsch(rechts, z++, Sprache.t("Wenig Tage", "Few days"), new Label(), w.wenigTage, p -> w.wenigTage = p);
        wunsch(rechts, z++, Sprache.t("Tage nah beieinander", "Days close together"), new Label(), w.tageNah, p -> w.tageNah = p);
        wunsch(rechts, z++, Sprache.t("Wunschtage", "Preferred days"), tageWahl(w.wunschtage), w.wunschtagePrio, p -> w.wunschtagePrio = p);
        wunsch(rechts, z++, Sprache.t("Ausgeschlossene Tage", "Excluded days"), tageWahl(w.ausgeschlossen), w.ausgeschlossenPrio, p -> w.ausgeschlossenPrio = p);
        wunsch(rechts, z++, Sprache.t("Früheste Uhrzeit", "Earliest time"), uhrzeit(w.frueheste, t -> w.frueheste = t), w.fruehestePrio, p -> w.fruehestePrio = p);
        wunsch(rechts, z++, Sprache.t("Späteste Uhrzeit", "Latest time"),uhrzeit(w.spaeteste, t -> w.spaeteste = t), w.spaetestePrio, p -> w.spaetestePrio = p);
        ComboBox<Integer> pause = new ComboBox<>(FXCollections.observableArrayList(0, 15, 30, 45, 60, 90, 120));
        pause.setValue(w.pauseMinuten);
        pause.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer m) {
                return m == null ? "" : m + " min";
            }

            @Override
            public Integer fromString(String s) {
                return null;
            }
        });
        pause.valueProperty().addListener((o, a, n) -> w.pauseMinuten = n == null ? 0 : n);
        wunsch(rechts, z, Sprache.t("Mindestpause zwischen zwei Terminen", "Minimum break between two events"), pause, w.pausePrio, p -> w.pausePrio = p);
        Label job = Formularbausteine.grauerText(Sprache.t("Arbeitseinsätze werden beachtet: Überschneidungen zeigt der Plan als Warnung.",
                "Work shifts are taken into account: the plan shows overlaps as a warning."));
        job.setWrapText(true);
        rechts.add(job, 0, z + 1, 3, 1);

        HBox zeile = new HBox(32, links, rechts);
        links.setPrefWidth(560);
        return zeile;
    }

    private final Label mindestHinweis = new Label();

    private void hinweisMindest(TextField feld) {
        boolean leer = d.mindestLp <= 0;
        FehlerZelle.setzen(feld, leer && !feld.getText().isEmpty() ? SemesterplanText.MINDEST_FEHLT : null);
        mindestHinweis.setText("");
        Formularbausteine.sichtbar(mindestHinweis, false);
    }

    private static void wunsch(GridPane raster, int zeile, String titel, Node wert, int prio, java.util.function.IntConsumer setzen) {
        Label name = Formularbausteine.beschriftung(titel);
        name.setWrapText(true);
        Node mitHilfe = Formularbausteine.erklaert(name, SemesterplanText.wunschErklaerung(titel));
        if (mitHilfe instanceof javafx.scene.layout.Region region) {
            region.setPrefWidth(240);
        }
        raster.addRow(zeile, mitHilfe, wert, new PrioRegler(prio, setzen));
    }

    /** Mo bis Fr als Umschaltknöpfe (eingedrückt = gewählt); schreibt direkt in die Liste. */
    private static Node tageWahl(List<String> liste) {
        HBox box = new HBox(4);
        for (int i = 1; i <= 5; i++) {
            DayOfWeek tag = DayOfWeek.of(i);
            ToggleButton knopf = new ToggleButton(SemesterplanText.tagKurz(tag));
            knopf.getStyleClass().add("reiter-knopf");
            knopf.setSelected(liste.contains(tag.name()));
            knopf.selectedProperty().addListener((o, a, n) -> {
                liste.remove(tag.name());
                if (n) {
                    liste.add(tag.name());
                }
            });
            box.getChildren().add(knopf);
        }
        return box;
    }

    private Node uhrzeit(String wert, Consumer<String> setzen) {
        TextField feld = new TextField();
        Formularbausteine.uhrzeitFeldEinrichten(feld);
        feld.setText(wert);
        feld.setPrefWidth(80);
        feld.textProperty().addListener((o, a, n) -> {
            try {
                LocalTime t = Datumsformat.uhrzeitOptional(n);
                if (t != null) {
                    setzen.accept(t.toString());
                }
                FehlerZelle.setzen(feld, null);
            } catch (IllegalArgumentException ungueltig) {
                FehlerZelle.setzen(feld, ungueltig.getMessage());
            }
        });
        return feld;
    }

    // ---------------------------------------------------------------- Schritt 2: Module

    private TableView<SemesterplanKandidat> tabelle;

    private Node schritt2() {
        tabelle = new TableView<>();
        anwesendSpalten.clear();
        List<SemesterplanKandidat> liste = kandidaten();
        HakenSpalte<SemesterplanKandidat> imPlan = new HakenSpalte<>(Sprache.t("Im Plan", "In plan"), Sprache.t("Alle wählbaren Module an oder aus.", "Turn all selectable modules on or off."),
                k -> !k.gesperrt() && d.modulOderNeu(k.modulId()).imPlan, SemesterplanKandidat::gesperrt, SemesterplanKandidat::sperrgrund,
                (k, an) -> {
                    d.modulOderNeu(k.modulId()).imPlan = an;
                    nachAenderung2();
                }, an -> liste.stream().filter(k -> !k.gesperrt()).forEach(k -> d.modulOderNeu(k.modulId()).imPlan = an));
        TableColumn<SemesterplanKandidat, List<String>> warn = Formularbausteine.warnSpalte(k -> k.gesperrt() ? List.of(k.sperrgrund()) : List.of());
        TableColumn<SemesterplanKandidat, String> modul = Formularbausteine.spalte(Sprache.t("Modul", "Module"), SemesterplanKandidat::name);
        TableColumn<SemesterplanKandidat, String> lp = Formularbausteine.spalte(Leistungseinheit.name(), k -> String.valueOf(k.lp()));
        TableColumn<SemesterplanKandidat, String> bereich = Formularbausteine.spalte(Sprache.t("Bereich", "Area"), k -> Formularbausteine.leerAlsStrich(k.bereichName()));
        TableColumn<SemesterplanKandidat, Boolean> uebung = anwesendSpalte(Sprache.t("Anwesend Übung", "Attend tutorial"), mp -> mp.anwesendUebung, (mp, an) -> mp.anwesendUebung = an);
        TableColumn<SemesterplanKandidat, Boolean> vorlesung = anwesendSpalte(Sprache.t("Anwesend Vorlesung", "Attend lecture"),mp -> mp.anwesendVorlesung,
                (mp, an) -> mp.anwesendVorlesung = an);
        TableColumn<SemesterplanKandidat, String> gruppen = Formularbausteine.spalte(SemesterplanText.GRUPPEN, k -> {
            ModulPlan mp = d.modulOderNeuOhneAnlegen(k.modulId());
            return mp.gruppen.isEmpty() ? SemesterplanText.KEINE_GRUPPENZEITEN : String.valueOf(mp.gruppen.size());
        });
        TableColumn<SemesterplanKandidat, Void> aktion = new TableColumn<>();
        aktion.setCellFactory(s -> new TableCell<>() {
            private final Button knopf = new Button(SemesterplanText.GRUPPEN);

            {
                knopf.setOnAction(e -> gruppenOeffnen(getTableRow().getItem()));
            }

            @Override
            protected void updateItem(Void wert, boolean leer) {
                super.updateItem(wert, leer);
                SemesterplanKandidat k = leer || getTableRow() == null ? null : getTableRow().getItem();
                setGraphic(k == null || k.gesperrt() ? null : knopf);
            }
        });
        tabelle.getColumns().add(imPlan.spalte());
        tabelle.getColumns().add(warn);
        tabelle.getColumns().add(modul);
        tabelle.getColumns().add(lp);
        tabelle.getColumns().add(bereich);
        tabelle.getColumns().add(uebung);
        tabelle.getColumns().add(vorlesung);
        tabelle.getColumns().add(gruppen);
        tabelle.getColumns().add(aktion);
        Formularbausteine.spaltenBreiten(tabelle);
        fest(lp, 50);
        // Bereich: so breit wie der längste Name (Wichtiges nie abgeschnitten), mindestens 110
        fest(bereich, Math.max(110, liste.stream().map(SemesterplanKandidat::bereichName).filter(java.util.Objects::nonNull)
                .mapToDouble(n -> Formularbausteine.zellenBreite(n, false)).max().orElse(0) + 16));
        fest(uebung, 120);
        fest(vorlesung, 140);
        fest(gruppen, 130);
        fest(aktion, 100);
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.setRowFactory(t -> {
            TableRow<SemesterplanKandidat> zeile = new TableRow<>() {
                @Override
                protected void updateItem(SemesterplanKandidat k, boolean leer) {
                    super.updateItem(k, leer);
                    getStyleClass().remove("gesperrt-eintrag");
                    if (!leer && k != null && k.gesperrt()) {
                        getStyleClass().add("gesperrt-eintrag");
                    }
                }
            };
            zeile.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !zeile.isEmpty() && !zeile.getItem().gesperrt()) {
                    gruppenOeffnen(zeile.getItem());
                }
            });
            return zeile;
        });
        tabelle.setPlaceholder(Formularbausteine.beschriftung(SemesterplanText.KEINE_MODULE));
        tabelle.setItems(FXCollections.observableArrayList(liste));
        imPlan.aktualisieren(liste);
        imPlan.leertasteInstallieren(tabelle);
        anwesendSpalten.forEach(h -> h.aktualisieren(liste));
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        tabelle.setPrefHeight(520);
        Label tipp = Formularbausteine.grauerText(Sprache.t("Doppelklick oder „Gruppen“: Kleingruppen aus Stine einfügen. Module ohne Gruppen zählen mit ihren Punkten.",
                "Double-click or “Groups”: insert small groups from Stine. Modules without groups count with their points."));
        return new VBox(8, tabelle, tipp);
    }

    private static void fest(TableColumn<?, ?> spalte, double breite) {
        spalte.setMinWidth(breite);
        spalte.setPrefWidth(breite);
        spalte.setMaxWidth(breite);
    }

    private TableColumn<SemesterplanKandidat, Boolean> anwesendSpalte(String titel, java.util.function.Predicate<ModulPlan> an,
                                                                      java.util.function.BiConsumer<ModulPlan, Boolean> setzen) {
        HakenSpalte<SemesterplanKandidat> spalte = new HakenSpalte<>(titel, SemesterplanText.ANWESEND_TIPP,
                k -> an.test(d.modulOderNeuOhneAnlegen(k.modulId())), SemesterplanKandidat::gesperrt, SemesterplanKandidat::sperrgrund,
                (k, wert) -> {
                    setzen.accept(d.modulOderNeu(k.modulId()), wert);
                    d.geplant = false;
                    tabelle.refresh();
                }, wert -> kandidaten().stream().filter(k -> !k.gesperrt()).forEach(k -> setzen.accept(d.modulOderNeu(k.modulId()), wert)));
        anwesendSpalten.add(spalte);
        return spalte.spalte();
    }

    private final List<HakenSpalte<SemesterplanKandidat>> anwesendSpalten = new ArrayList<>();

    private void nachAenderung2() {
        d.geplant = false;
        tabelle.refresh();
        ImportFuss.weiterSetzen(fuss.weiter(), sperrGrund(2));
        schritte.aktualisieren(aktuell, i -> i < aktuell, this::sperrGrund, (i, f) -> (f ? "✓ " : (i + 1) + " ") + SemesterplanText.SCHRITTE.get(i));
    }

    private void gruppenOeffnen(SemesterplanKandidat k) {
        if (k == null || k.gesperrt()) {
            return;
        }
        GruppenFenster.zeigen(fenster.get(), namen.getOrDefault(k.modulId(), k.name()), d.modulOderNeu(k.modulId()), neu -> {
            int index = d.module.indexOf(d.modulOderNeu(k.modulId()));
            d.module.set(index, neu);
            d.geplant = false;
            tabelle.refresh();
        });
    }

    // ---------------------------------------------------------------- Schritt 3: Plan

    private Node schritt3() {
        if (!d.geplant) {
            ergebnis = service.planen(profilId, d, d.startwert, Set.of());
            if (ergebnis.gefunden()) {
                SemesterplanService.uebernehmen(d, ergebnis);
                gesehen.add(ergebnis.signatur());
            }
        }
        List<String> draussen = ergebnis == null ? List.of() : ergebnis.draussen();
        SemesterplanVerteiler.Zeitraum zeitraum = service.zeitraum(profilId, d.semester);
        List<SemesterplanBewertung.Teil> teile = SemesterplanVerteiler.teile(SemesterplanService.wahl(d), d, zeitraum);
        Map<Long, String> gruppenNamen = new java.util.HashMap<>();
        d.module.stream().filter(mp -> mp.gewaehlt).forEach(mp -> mp.gruppeMitNummer(mp.gruppe).ifPresent(g -> gruppenNamen.put(mp.modulId, g.name)));
        SemesterWochenplan woche = new SemesterWochenplan(teile, service.jobZeiten(profilId, d.semester), namen, gruppenNamen);
        HBox.setHgrow(woche, Priority.ALWAYS);
        woche.setMinWidth(600);

        Button wuerfeln = new Button(SemesterplanText.NEU_WUERFELN);
        wuerfeln.setTooltip(TooltipFabrik.geteilt(SemesterplanText.NEU_WUERFELN_TIPP));
        Button speichern = new Button(SemesterplanText.SPEICHERN);
        speichern.setOnAction(e -> speichern());
        Button aktivieren = new Button(SemesterplanText.AKTIVIEREN);
        aktivieren.getStyleClass().add("hauptknopf");
        aktivieren.setOnAction(e -> aktivieren());
        wuerfeln.setOnAction(e -> neuWuerfelnImHintergrund(wuerfeln, List.of(wuerfeln, speichern, aktivieren)));
        HBox knoepfe = new HBox(8, wuerfeln, speichern, aktivieren);

        VBox rechts = new VBox(8, Formularbausteine.abschnittskopf(Sprache.t("Gewählte Module", "Selected modules")), modulListe(), hinzufuegen(), knoepfe);
        rechts.setPrefWidth(420);
        rechts.setMinWidth(420);
        HBox oben = new HBox(16, woche, rechts);
        oben.setPrefHeight(470);

        SemesterplanBewertung.Ergebnis b = service.bewerten(profilId, d, draussen);
        return new VBox(10, oben, statusleiste(b));
    }

    private Node modulListe() {
        VBox liste = new VBox(6);
        List<ModulPlan> gewaehlt = d.module.stream().filter(mp -> mp.gewaehlt).toList();
        if (gewaehlt.isEmpty()) {
            liste.getChildren().add(Formularbausteine.grauerText(ergebnis != null && !ergebnis.gefunden() ? ergebnis.grund() : SemesterplanText.KEIN_MODUL_PASST));
        }
        for (ModulPlan mp : gewaehlt) {
            Label name = new Label(vollerName(mp.modulId));
            name.setTooltip(TooltipFabrik.neu(namen.getOrDefault(mp.modulId, "")));
            name.getStyleClass().add("form-beschriftung");
            name.setWrapText(true);
            HBox zeile1 = new HBox(6, schloss(mp.modulFixiert, Sprache.t("Modul fixieren: Neu würfeln behält es.", "Pin module: Reshuffle keeps it."), an -> mp.modulFixiert = an), name);
            zeile1.setAlignment(Pos.CENTER_LEFT);
            Node gruppe;
            if (mp.gruppen.isEmpty()) {
                gruppe = Formularbausteine.grauerText(SemesterplanText.KEINE_GRUPPENZEITEN);
            } else {
                ComboBox<GruppeDaten> wahl = new ComboBox<>(FXCollections.observableArrayList(mp.gruppen.stream()
                        .filter(g -> g.moeglich && (!g.abgelehnt() || (mp.gruppe != null && g.nummer == mp.gruppe))).toList()));
                wahl.setConverter(new StringConverter<>() {
                    @Override
                    public String toString(GruppeDaten g) {
                        return g == null ? "" : SemesterplanText.gruppeKurz(g.nummer, GruppenFenster.zeiten(g.zeiten));
                    }

                    @Override
                    public GruppeDaten fromString(String s) {
                        return null;
                    }
                });
                mp.gruppeMitNummer(mp.gruppe).ifPresent(g -> {
                    wahl.setValue(g);
                    wahl.setTooltip(TooltipFabrik.neu(g.name));
                });
                wahl.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(wahl, Priority.ALWAYS);
                wahl.valueProperty().addListener((o, alt, neu) -> gruppeWechseln(mp, alt, neu, wahl));
                ComboBox<String> status = new ComboBox<>(FXCollections.observableArrayList(SemesterplanDaten.GEWAEHLT, SemesterplanDaten.ANGENOMMEN,
                        SemesterplanDaten.ABGELEHNT));
                status.setConverter(new StringConverter<>() {
                    @Override
                    public String toString(String s) {
                        return s == null ? "" : switch (s) {
                            case SemesterplanDaten.ANGENOMMEN -> SemesterplanText.ANGENOMMEN;
                            case SemesterplanDaten.ABGELEHNT -> SemesterplanText.ABGELEHNT;
                            default -> SemesterplanText.GEWAEHLT;
                        };
                    }

                    @Override
                    public String fromString(String s) {
                        return null;
                    }
                });
                mp.gruppeMitNummer(mp.gruppe).ifPresent(g -> status.setValue(g.status == null ? SemesterplanDaten.GEWAEHLT : g.status));
                status.valueProperty().addListener((o, alt, neu) -> statusSetzen(mp, neu));
                HBox gruppenZeile = new HBox(6, schloss(mp.gruppeFixiert, Sprache.t("Gruppe fixieren: Neu würfeln behält sie.", "Pin group: Reshuffle keeps it."), an -> mp.gruppeFixiert = an), wahl);
                gruppenZeile.setAlignment(Pos.CENTER_LEFT);
                status.setPrefWidth(160);
                HBox statusZeile = new HBox(8, Formularbausteine.beschriftung(Sprache.t("Status", "Status")), status);
                statusZeile.setAlignment(Pos.CENTER_LEFT);
                gruppe = new VBox(4, gruppenZeile, statusZeile);
            }
            Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, Sprache.t("Modul aus dem Plan nehmen", "Remove module from plan"),"aktion-loeschen");
            weg.setOnAction(e -> {
                mp.gewaehlt = false;
                mp.modulFixiert = false;
                mp.gruppeFixiert = false;
                geheZu(2);
            });
            HBox kopf = new HBox(6, zeile1, weg);
            HBox.setHgrow(zeile1, Priority.ALWAYS);
            VBox block = new VBox(4, kopf, gruppe);
            block.getStyleClass().add("lern-modulblock");
            liste.getChildren().add(block);
        }
        ScrollPane scroll = new ScrollPane(liste);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(300);
        return scroll;
    }

    private String vollerName(long modulId) {
        return kandidaten().stream().filter(k -> k.modulId() == modulId).map(SemesterplanKandidat::name).findFirst()
                .orElse(namen.getOrDefault(modulId, ""));
    }

    private static ToggleButton schloss(boolean an, String tipp, Consumer<Boolean> setzen) {
        ToggleButton knopf = new ToggleButton(an ? "🔒" : "🔓");
        knopf.setSelected(an);
        knopf.getStyleClass().add("symbol-knopf");
        knopf.setTooltip(TooltipFabrik.geteilt(tipp));
        knopf.setAccessibleText(tipp);
        knopf.selectedProperty().addListener((o, a, n) -> {
            knopf.setText(n ? "🔒" : "🔓");
            setzen.accept(n);
        });
        return knopf;
    }

    private void gruppeWechseln(ModulPlan mp, GruppeDaten alt, GruppeDaten neu, ComboBox<GruppeDaten> wahl) {
        if (neu == null || (alt != null && alt.nummer == neu.nummer)) {
            return;
        }
        SemesterplanVerteiler.Zeitraum zeitraum = service.zeitraum(profilId, d.semester);
        List<SemesterplanVerteiler.Wahl> andere = SemesterplanService.wahl(d).stream().filter(w -> w.modulId() != mp.modulId).toList();
        mp.gruppe = neu.nummer;
        List<SemesterplanBewertung.Teil> mit = SemesterplanVerteiler.teile(List.of(new SemesterplanVerteiler.Wahl(mp.modulId, neu.nummer)), d, zeitraum);
        if (SemesterplanVerteiler.konflikt(mit, SemesterplanVerteiler.teile(andere, d, zeitraum))) {
            mp.gruppe = alt == null ? null : alt.nummer;
            FehlerKonzept.amFeld(wahl, Sprache.t("Diese Gruppe überschneidet sich mit einem Termin, bei dem du anwesend bist.", "This group overlaps with an event you attend."), wahl);
            javafx.application.Platform.runLater(() -> wahl.setValue(alt));
            return;
        }
        if (neu.status == null) {
            neu.status = SemesterplanDaten.GEWAEHLT;
        }
        geheZu(2);
    }

    private void statusSetzen(ModulPlan mp, String status) {
        Optional<GruppeDaten> g = mp.gruppeMitNummer(mp.gruppe);
        if (g.isEmpty() || status == null || status.equals(g.get().status)) {
            return;
        }
        if (SemesterplanDaten.ABGELEHNT.equals(status)) {
            Optional<GruppeDaten> vorschlag = service.abgelehnt(profilId, d, mp.modulId);
            Statusband.zeigen(MeldungBox.Typ.HINWEIS, vorschlag.map(v -> SemesterplanText.vorschlag(v.name)).orElse(SemesterplanText.KEINE_ANDERE_GRUPPE));
        } else {
            g.get().status = status;
        }
        geheZu(2);
    }

    private Node hinzufuegen() {
        List<SemesterplanKandidat> frei = kandidaten().stream().filter(k -> !k.gesperrt() && !d.modulOderNeuOhneAnlegen(k.modulId()).gewaehlt).toList();
        ComboBox<SemesterplanKandidat> wahl = new ComboBox<>(FXCollections.observableArrayList(frei));
        wahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(SemesterplanKandidat k) {
                return k == null ? "" : k.name();
            }

            @Override
            public SemesterplanKandidat fromString(String s) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(wahl, Sprache.t("Modul hinzufügen", "Add module"));
        wahl.setPrefWidth(260);
        Button knopf = new Button(FensterText.HINZUFUEGEN);
        hinzufuegenKnopf = new Formularbausteine.GrundKnopf(knopf);
        hinzufuegenKnopf.setGrund(frei.isEmpty() ? Sprache.t("Alle passenden Module sind schon im Plan.", "All suitable modules are already in the plan.") : null);
        knopf.setOnAction(e -> {
            SemesterplanKandidat k = wahl.getValue();
            if (k == null) {
                FehlerKonzept.amFeld(wahl, Sprache.t("Wähle ein Modul.", "Choose a module."), hinzufuegenKnopf);
                return;
            }
            ModulPlan mp = d.modulOderNeu(k.modulId());
            mp.imPlan = true;
            Optional<Integer> gruppe = SemesterplanVerteiler.besteAndereGruppe(d, k.modulId(), SemesterplanService.wahl(d),
                    service.jobZeiten(profilId, d.semester), service.zeitraum(profilId, d.semester));
            if (!mp.gruppen.isEmpty() && gruppe.isEmpty()) {
                FehlerKonzept.amFeld(wahl, Sprache.t("Alle Gruppen überschneiden sich mit Terminen, bei denen du anwesend bist.", "All groups overlap with events you attend."), hinzufuegenKnopf);
                return;
            }
            mp.gewaehlt = true;
            mp.gruppe = gruppe.orElse(null);
            mp.gruppeMitNummer(mp.gruppe).ifPresent(g -> g.status = g.status == null ? SemesterplanDaten.GEWAEHLT : g.status);
            geheZu(2);
        });
        return new HBox(8, wahl, hinzufuegenKnopf);
    }

    private Node statusleiste(SemesterplanBewertung.Ergebnis b) {
        Label gesamt = new Label(SemesterplanText.gesamt(b.gesamtProzent()));
        gesamt.getStyleClass().add("wochenplan-summe");
        Label summe = new Label(SemesterplanText.summe(SemesterplanService.wahl(d).size(), b.lp()));
        FlowPane werte = new FlowPane(12, 4);
        for (SemesterplanBewertung.Wert w : b.werte()) {
            if (w.gewicht() > 0) {
                Label chip = new Label(w.wunsch().titel() + " " + w.prozent() + " %");
                chip.setTooltip(TooltipFabrik.geteilt(Sprache.t("Gewicht: ", "Weight: ") + SemesterplanText.prio(w.gewicht() == 1 ? SemesterplanDaten.NETT : SemesterplanDaten.WICHTIG)));
                werte.getChildren().add(chip);
            }
        }
        HBox kopf = new HBox(16, gesamt, summe, werte);
        kopf.setAlignment(Pos.CENTER_LEFT);
        VBox warnungen = new VBox(2);
        for (SemesterplanBewertung.Warnung w : b.warnungen()) {
            Hyperlink link = new Hyperlink("⚠ " + w.text());
            link.getStyleClass().add("text-link");
            link.setWrapText(true);
            link.setOnAction(e -> geheZu(switch (w.stelle()) {
                case EINSTELLUNGEN -> 0;
                case MODULE -> 1;
                case PLAN -> 2;
            }));
            warnungen.getChildren().add(link);
        }
        return new VBox(6, kopf, warnungen);
    }

    void neuWuerfeln() {
        gesehen.add(SemesterplanVerteiler.signatur(SemesterplanService.wahl(d)));
        d.startwert = d.startwert + 1;
        gewuerfelt(service.planen(profilId, d, d.startwert, gesehen));
    }

    /**
     * P5: „Neu würfeln“ per Knopf: Der Verteiler sucht bis {@link SemesterplanVerteiler#ZEITLIMIT_MS} ms, darum im Hintergrund (auf einer Kopie der Daten);
     * die Knöpfe sind solange gesperrt, das Ergebnis kommt auf dem Oberflächen-Thread an.
     */
    private void neuWuerfelnImHintergrund(Button knopf, List<Button> sperren) {
        gesehen.add(SemesterplanVerteiler.signatur(SemesterplanService.wahl(d)));
        d.startwert = d.startwert + 1;
        SemesterplanDaten kopie = d.kopie();
        Set<String> vermeiden = Set.copyOf(gesehen);
        long startwert = d.startwert;
        String stand = d.alsText(); // P6: ändert sich der Entwurf in der Zwischenzeit, gilt das Ergebnis nicht mehr
        sperren.forEach(k -> k.setDisable(true));
        HintergrundArbeit.starten(HintergrundArbeit.THREAD, () -> service.planen(profilId, kopie, startwert, vermeiden), neu -> {
            sperren.forEach(k -> k.setDisable(false));
            if (HintergrundArbeit.nochAktuell(this, stand, d.alsText())) {
                gewuerfelt(neu);
            } else {
                Statusband.zeigen(MeldungBox.Typ.HINWEIS, SemesterplanText.NEU_WUERFELN_VERWORFEN); // P7: nicht stumm
            }
        }, fehler -> {
            sperren.forEach(k -> k.setDisable(false));
            FehlerKonzept.amKnopf(SemesterplanText.NEU_WUERFELN_FEHLER, knopf);
        });
    }

    private void gewuerfelt(SemesterplanVerteiler.Ergebnis neu) {
        if (!neu.gefunden()) {
            Statusband.zeigen(MeldungBox.Typ.WARNUNG, neu.grund());
            return;
        }
        if (!neu.andererGefunden()) {
            Statusband.zeigen(MeldungBox.Typ.HINWEIS, SemesterplanText.KEIN_ANDERER);
        }
        ergebnis = neu;
        SemesterplanService.uebernehmen(d, neu);
        gesehen.add(neu.signatur());
        geheZu(2);
    }

    boolean speichern() {
        if (!steuerung.speichern(this)) {
            return false;
        }
        ausgangSetzen();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.t("Plan gespeichert.", "Plan saved."));
        return true;
    }

    void aktivieren() {
        if (SemesterplanService.wahl(d).isEmpty()) {
            FehlerKonzept.amKnopf(SemesterplanText.KEIN_MODUL_PASST, fuss.weiter());
            return;
        }
        Boolean versuche = aktivierenFrage.apply(service.semesterName(profilId, d.semester));
        if (versuche == null || !speichernStill()) {
            return;
        }
        SemesterplanService.Aktivierung a = service.aktivieren(profilId, steuerung.geoeffnetId(), versuche);
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, SemesterplanText.aktiviert(a.serien(), a.versuche(), a.versucheNicht()));
        if (lernplanFrage.test(SemesterplanText.LERNPLAN_FRAGE, "")) {
            fertig = true;
            lernplanOeffnen.accept(d.semester, a.module());
        }
    }

    private boolean speichernStill() {
        if (!steuerung.speichern(this)) {
            return false;
        }
        ausgangSetzen();
        return true;
    }

    // ---------------------------------------------------------------- Verlassen und Entwurf

    @Override
    public boolean verlassenErlaubt() {
        if (fertig) {
            return true;
        }
        return steuerung.verlassen(this, hatAenderungen(), false, this::ausgangSetzen, this::ausgangSetzen);
    }

    @Override
    public EntwurfService.Art art() {
        return EntwurfService.Art.SEMESTERPLAN;
    }

    @Override
    public int schritt() {
        return aktuell;
    }

    @Override
    public int schritteGesamt() {
        return SemesterplanText.SCHRITTE.size();
    }

    @Override
    public String beschreibung() {
        return d.name;
    }

    @Override
    public String schluessel() {
        return service.schluessel(profilId, steuerung.geoeffnetId(), d.semester);
    }

    @Override
    public String entwurfAlsText() {
        return d.alsText();
    }

    @Override
    public void entwurfLaden(String daten, int schritt) {
        d = SemesterplanDaten.aus(daten);
        kandidaten = List.of();
        ausgangSetzen();
        geheZu(0);
        for (int i = 1; i <= Math.min(schritt, 2); i++) {
            if (sperrGrund(i) == null) {
                geheZu(i);
            }
        }
    }

    // ---------------------------------------------------------------- Tests

    SemesterplanDaten datenFuerTest() {
        return d;
    }

    int aktuellFuerTest() {
        return aktuell;
    }

    /** Das Fenster beim Aktivieren: Schalter „Prüfungsversuche anlegen“ (Standard an). */
    static final class AktivierenDialog {
        private AktivierenDialog() {
        }

        static Boolean fragen(String semester) {
            javafx.scene.control.Dialog<javafx.scene.control.ButtonType> dialog = new javafx.scene.control.Dialog<>();
            Formularbausteine.stylen(dialog.getDialogPane()); // Runde 10: dunkles Design auch im Dialog
            dialog.setTitle(SemesterplanText.AKTIVIEREN);
            SchalterZelle versuche = new SchalterZelle(SemesterplanText.VERSUCHE_SCHALTER);
            versuche.setSelected(true);
            versuche.setTooltip(TooltipFabrik.geteilt(SemesterplanText.VERSUCHE_TIPP));
            Label text = new Label(AnsichtText.termineInKalender(semester));
            text.setWrapText(true);
            VBox inhalt = new VBox(12, text, versuche);
            inhalt.setPrefWidth(420);
            dialog.getDialogPane().setContent(inhalt);
            javafx.scene.control.ButtonType ja = new javafx.scene.control.ButtonType(Sprache.t("Aktivieren", "Activate"),javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
            dialog.getDialogPane().getButtonTypes().addAll(ja, javafx.scene.control.ButtonType.CANCEL);
            dialog.getDialogPane().getStylesheets().add(SemesterplanAssistent.class.getResource("/studienplaner.css").toExternalForm());
            return dialog.showAndWait().filter(ja::equals).map(b -> versuche.isSelected()).orElse(null);
        }
    }
}
