package de.studienplaner.ui;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.PlanerKnoten;
import de.studienplaner.service.PlanerKnoten.Art;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.PlanerZeile;
import de.studienplaner.service.Statistik;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.Warnstufe;
import de.studienplaner.ui.Formularbausteine.TabellenAktion;
import javafx.beans.property.ReadOnlyObjectWrapper;
import de.studienplaner.ui.Formularbausteine.GrundKnopf;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableCell;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.TreeTableRow;
import javafx.scene.control.TreeTableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static de.studienplaner.ui.Formularbausteine.aktionsSpalte;
import static de.studienplaner.ui.Formularbausteine.auswahlFuellen;
import static de.studienplaner.ui.Formularbausteine.bestaetigen;
import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;
import static de.studienplaner.ui.Formularbausteine.versuchSpalte;
import static de.studienplaner.ui.Formularbausteine.zahlenSpalte;

/**
 * Planer: links ein Semesterbaum (Anerkannt, Nicht eingeplant, Semester), in der Mitte die Module
 * des gewählten Knotens,
 * rechts die Statistik des Profils (PlanerStatistik, Zahlen vom StatistikService).
 * Hier werden Module eingeplant, verschoben und rausgenommen.
 * <p>
 * Die Seite kennt nur DTOs (ModulZeile, Statistik) und ruft nur Services auf. Ob ein Modul
 * in ein Semester passt (WiSe/SoSe, nach dem letzten Versuch, nicht bestanden ...), prüft
 * der Service; Fehler erscheinen als rote Meldung.
 */
public class PlanerSeite extends BorderPane {

    private final ModulService modulService;
    private final KlausurService klausurService;
    private final StatistikService statistikService;
    private final StudiengangService studiengangService;
    private final PlanerService planerService;
    // Nicht final: Nach "aktuelles Semester setzen" kommt vom Service ein neues Objekt.
    private Studiengang studiengang;
    // Meldet ein geändertes Profil an das Hauptfenster (damit Menü und Leiste aktuell sind).
    private final Consumer<Studiengang> profilGeaendert;

    // Auswahl "Aktuelles Semester" über dem Baum.
    private final ComboBox<Integer> aktuellesSemester = new ComboBox<>();
    // Während die Auswahl neu gefüllt wird, soll sie den Service nicht aufrufen.
    private boolean auswahlWirdGefuellt;

    // Baum mit Spalten: Warnungen | Name (Baumspalte) | Eingeplant | Bestanden.
    private final TreeTableView<PlanerKnoten> baum = new TreeTableView<>();
    private final VBox mitte = new VBox(10);
    private final Label meldung = new Label();
    private final PlanerStatistik statistik = new PlanerStatistik();
    // Zuletzt geladene Statistik; nur für "hat das Profil schon Daten?" beim Knotenwechsel.
    private Statistik letzteStatistik;

    // Alle Module des Profils, frisch vom Service (nach jeder Aktion neu geladen).
    private List<ModulZeile> module = List.of();
    // Knoten "Nicht eingeplant", vom Service (beim Neuladen geholt).
    private List<ModulZeile> nichtEingeplant = List.of();
    // Knoten des Baums mit Summen und Warnungen, vom PlanerService (beim Neuladen geholt).
    private List<PlanerKnoten> knoten = List.of();
    // Der gewählte Knoten, gemerkt als Art + Semester, damit er nach dem Neuaufbau bleibt.
    private Art gewaehlteArt = Art.SEMESTER;
    private int gewaehltesSemester;
    // Während der Baum neu gebaut wird, sollen Auswahl-Ereignisse nichts überschreiben.
    private boolean baumWirdGebaut;

    /**
     * @param profilGeaendert bekommt das Profil, nachdem das aktuelle Semester geändert wurde
     */
    public PlanerSeite(ModulService modulService, KlausurService klausurService, StatistikService statistikService,
                       StudiengangService studiengangService, PlanerService planerService,
                       Studiengang studiengang, Consumer<Studiengang> profilGeaendert) {
        this.modulService = modulService;
        this.klausurService = klausurService;
        this.planerService = planerService;
        this.statistikService = statistikService;
        this.studiengangService = studiengangService;
        this.studiengang = studiengang;
        this.profilGeaendert = profilGeaendert;
        // Beim Öffnen ist das aktuelle Semester des Profils gewählt (Fallback in baumBauen).
        this.gewaehltesSemester = studiengang.getAktuellesSemester();

        // Layout: Baum 350 px (330 bis 380, Spalten 40|215|40|40), Statistik ca. 220 px, die Mitte nimmt den Rest (min 480).
        baum.setFixedCellSize(24);
        baum.setStyle("-fx-font-size: 12px;");
        mitte.setMinWidth(480);
        baumSpaltenEinrichten();
        // Listener: Wenn der Nutzer einen anderen Knoten wählt, Mitte neu anzeigen.
        baum.getSelectionModel().selectedItemProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (baumWirdGebaut || jetzt == null) {
                return;
            }
            gewaehlteArt = jetzt.getValue().art();
            gewaehltesSemester = jetzt.getValue().semester();
            meldung.setText("");
            mitteAnzeigen();
            // Beim Knotenwechsel nur Abschnitt 4 ("Eingeplant") neu, Abschnitte 1 bis 3 bleiben.
            semesterStatistikAnzeigen();
        });

        // Seitenränder 8 px: bei der Mindestbreite des Fensters (1200) reicht die Mitte noch für alle Spalten.
        mitte.setPadding(new Insets(15, 8, 15, 8));

        // Auswahl "Aktuelles Semester": Texte wie im Baum ("3. Semester (WiSe)").
        aktuellesSemester.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer semester) {
                return semester == null ? "" : semesterName(semester);
            }

            @Override
            public Integer fromString(String text) {
                return null; // nicht bearbeitbar, wird nicht gebraucht
            }
        });
        aktuellesSemester.setMaxWidth(Double.MAX_VALUE);
        aktuellesSemester.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!auswahlWirdGefuellt && jetzt != null) {
                aktuellesSemesterSetzen(jetzt);
            }
        });

        VBox links = new VBox(6, new Label("Aktuelles Semester"), aktuellesSemester, baum);
        // Schmaler Rand (4 px links/rechts), damit der Baum möglichst viel der 320 px bekommt.
        links.setPadding(new Insets(8, 4, 8, 4));
        links.setPrefWidth(350);
        links.setMinWidth(330);
        links.setMaxWidth(380);
        VBox.setVgrow(baum, Priority.ALWAYS);
        setLeft(links);
        setCenter(mitte);
        // Rechts: Statistik des Profils (eigene Klasse PlanerStatistik, in einer ScrollPane).
        setRight(statistik);

        neuLaden();
    }

    // ---------- Laden und Baum ----------

    /**
     * Lädt alle Module, die Knoten (Summen, Warnungen) und die Statistik neu, baut den Baum und zeigt die
     * Mitte. Läuft nach jeder Aktion (Einplanen, Verschieben, Rausnehmen, zurück von der Versuchsseite).
     */
    private void neuLaden() {
        datenLaden();
        mitteAnzeigen();
        semesterStatistikAnzeigen();
    }

    /**
     * Nach einer Änderung auf der Versuchsseite (Callback "onGeaendert"): Baum, Statistik und die
     * Daten rechts sofort neu, OHNE die Mitte zu ersetzen (dort bleibt die Versuchsseite offen).
     * Der gewählte Knoten und der aufgeklappte Baum bleiben erhalten.
     */
    private void nachAenderungAktualisieren() {
        datenLaden();
        semesterStatistikAnzeigen();
    }

    /** Holt alle Daten vom Service und baut Statistik, Baum und die Auswahl "Aktuelles Semester" neu. */
    private void datenLaden() {
        module = modulService.alleModule(studiengang.getId());
        nichtEingeplant = modulService.nichtEingeplant(studiengang.getId());
        knoten = planerService.knoten(studiengang.getId());
        // Der Service rechnet in einer readOnly-Transaktion; hier kommt nur das DTO an.
        letzteStatistik = statistikService.statistikVon(studiengang.getId());
        statistik.anzeigen(letzteStatistik);
        baumBauen();
        baum.refresh(); // Zeilen neu stylen (aktuelles Semester)
        semesterAuswahlFuellen();
    }

    /** Füllt die Auswahl "Aktuelles Semester" (1 bis N wie im Baum) und wählt das aktuelle vor. */
    private void semesterAuswahlFuellen() {
        auswahlWirdGefuellt = true;
        aktuellesSemester.getItems().setAll(IntStream.rangeClosed(1, anzahlSemester()).boxed().toList());
        aktuellesSemester.setValue(studiengang.getAktuellesSemester());
        auswahlWirdGefuellt = false;
    }

    /**
     * Macht ein Semester zum aktuellen (Auswahl oben oder Doppelklick im Baum). Die Grenzen prüft
     * der StudiengangService. Danach: Profil im Hauptfenster aktualisieren, Baum ("aktuell") und
     * Auswahl neu, gewählter Knoten bleibt, grüne Meldung.
     */
    private void aktuellesSemesterSetzen(int semester) {
        if (semester == studiengang.getAktuellesSemester()) {
            return;
        }
        try {
            studiengang = studiengangService.aktuellesSemesterSetzen(studiengang.getId(), semester);
            profilGeaendert.accept(studiengang);
            neuLaden();
            zeigeMeldung(semester + ". Semester ist jetzt das aktuelle Semester.", Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            semesterAuswahlFuellen(); // Auswahl zurück auf den gespeicherten Wert
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /**
     * Spalten des Baums von links nach rechts: 1. Warnungen ("⚠ n", Tooltip mit allen Warnungen),
     * 2. Name (Baumspalte: Die Einrückung bleibt immer gleich), 3. Eingeplant (blau), 4. Bestanden (grün).
     * Doppelklick auf ein Semester macht es zum aktuellen Semester.
     */
    private void baumSpaltenEinrichten() {
        TreeTableColumn<PlanerKnoten, PlanerKnoten> warn = baumSpalte("");
        warn.setSortable(false);
        warn.setReorderable(false);
        warn.setResizable(false);
        warn.setGraphic(Formularbausteine.warnKopf());
        warn.setMinWidth(40);
        warn.setPrefWidth(40);
        warn.setMaxWidth(40);
        warn.setCellFactory(s -> new TreeTableCell<>() {
            @Override
            protected void updateItem(PlanerKnoten k, boolean leer) {
                super.updateItem(k, leer);
                if (leer || k == null || k.warnungen().isEmpty()) {
                    setText(null);
                    setTooltip(null);
                    setStyle("");
                    return;
                }
                setText(Formularbausteine.warnZeichen(k.warnungen().size()));
                stylen();
                setTooltip(Formularbausteine.warnTooltip(Formularbausteine.warnText(k.warnungen())));
            }

            @Override
            public void updateSelected(boolean gewaehlt) {
                super.updateSelected(gewaehlt);
                if (getText() != null) {
                    stylen();
                }
            }

            // Orange bleibt auch in der ausgewählten (hellblauen) Zeile gut lesbar.
            private void stylen() {
                setStyle(Formularbausteine.WARN_STIL + " -fx-padding: 0 0 0 4;");
            }
        });

        TreeTableColumn<PlanerKnoten, PlanerKnoten> name = baumSpalte("Semester");
        name.setSortable(false);
        name.setReorderable(false);
        // Der Name nimmt als einzige Spalte den Rest der Breite (die anderen sind fest), mindestens 190 px.
        name.setMinWidth(215);
        name.setPrefWidth(215);
        name.setCellFactory(s -> new TreeTableCell<>() {
            @Override
            protected void updateItem(PlanerKnoten k, boolean leer) {
                super.updateItem(k, leer);
                setText(leer || k == null ? null : k.name());
                // Kein Zeilenumbruch; ist der Name länger als die Spalte, zeigt der Tooltip ihn ganz.
                setWrapText(false);
                // Notbremse: nie "…". Der Text passt bei 320 px vollständig (geprüft).
                setTextOverrun(javafx.scene.control.OverrunStyle.CLIP);
                stylen();
                setTooltip(leer || k == null ? null : new Tooltip(k.name()
                        + (k.art() == Art.SEMESTER ? "\nDoppelklick: als aktuelles Semester festlegen." : "")));
            }

            @Override
            public void updateSelected(boolean gewaehlt) {
                super.updateSelected(gewaehlt);
                stylen();
            }

            private void stylen() {
                // Ausgewählte Zeile (hellblau): dunkler, fetter Text.
                setStyle("-fx-padding: 0 2 0 2;"
                        + (isSelected() ? " -fx-text-fill: #0D2B45; -fx-font-weight: bold;" : ""));
            }
        });

        TreeTableColumn<PlanerKnoten, PlanerKnoten> eingeplant = cpSpalte("Gepl.", "Eingeplant (CP)", "#1565c0", "#0D47A1",
                PlanerKnoten::eingeplanteCp);
        TreeTableColumn<PlanerKnoten, PlanerKnoten> bestanden = cpSpalte("Best.", "Bestanden (CP)", "#2e7d32", "#1B5E20",
                PlanerKnoten::bestandeneCp);

        baum.getColumns().add(warn);
        baum.getColumns().add(name);
        baum.getColumns().add(eingeplant);
        baum.getColumns().add(bestanden);
        // Die Baumspalte (Pfeile und Einrückung) ist der Name, nicht die Warnspalte.
        baum.setTreeColumn(name);
        baum.setColumnResizePolicy(TreeTableView.CONSTRAINED_RESIZE_POLICY);

        // Doppelklick nur bei Semesterknoten; "Anerkannt" und "Nicht eingeplant" tun dabei nichts.
        baum.setRowFactory(t -> {
            // Die Zeile stylt sich selbst: bei jedem Neuzeichnen (auch baum.refresh()) und bei Auswahlwechsel.
            TreeTableRow<PlanerKnoten> zeile = new TreeTableRow<>() {
                @Override
                protected void updateItem(PlanerKnoten k, boolean leer) {
                    super.updateItem(k, leer);
                    zeileStylen(this);
                }

                @Override
                public void updateSelected(boolean gewaehlt) {
                    super.updateSelected(gewaehlt);
                    zeileStylen(this);
                }
            };
            zeile.setOnMouseClicked(event -> {
                PlanerKnoten k = zeile.getItem();
                if (event.getClickCount() == 2 && !zeile.isEmpty() && k != null && k.art() == Art.SEMESTER) {
                    aktuellesSemesterSetzen(k.semester());
                }
            });
            return zeile;
        });
    }

    /**
     * Markiert das aktuelle Semester: fett, hellblauer Hintergrund, 4 px blauer Streifen links.
     * Ist die Zeile gewählt, gilt die Auswahlfarbe; Streifen und fette Schrift bleiben.
     * Das aktuelle Semester kommt aus dem Profil (studiengang), die UI rechnet nichts.
     */
    private void zeileStylen(TreeTableRow<PlanerKnoten> zeile) {
        // Kinder nur 12 px eingerückt (Standard ist mehr): spart Platz für den Text.
        String stil = "-fx-indentation: 12;";
        PlanerKnoten k = zeile.getItem();
        boolean aktuell = !zeile.isEmpty() && k != null && k.art() == Art.SEMESTER
                && k.semester() == studiengang.getAktuellesSemester();
        // Feste Auswahlfarbe (auch ohne Fokus): hellblau mit dunklem Text in den Zellen.
        String auswahl = "#BBDEFB";
        if (aktuell) {
            String grund = zeile.isSelected() ? auswahl : "#E3F2FD";
            stil += " -fx-font-weight: bold; -fx-background-color: linear-gradient(to right,"
                    + " #1976D2 0px, #1976D2 4px, " + grund + " 4px, " + grund + " 100%);";
        } else if (!zeile.isEmpty() && zeile.isSelected()) {
            stil += " -fx-background-color: " + auswahl + ";";
        }
        zeile.setStyle(stil);
    }

    /** Spalte, deren Wert der ganze Knoten ist (die Zellen lesen sich daraus, was sie brauchen). */
    private static TreeTableColumn<PlanerKnoten, PlanerKnoten> baumSpalte(String titel) {
        TreeTableColumn<PlanerKnoten, PlanerKnoten> spalte = new TreeTableColumn<>(titel);
        spalte.setCellValueFactory(p -> new ReadOnlyObjectWrapper<>(p.getValue().getValue()));
        return spalte;
    }

    /** CP-Spalte (rechtsbündig, schmal, feste Breite); ein leerer Wert (null) zeigt "–". */
    private static TreeTableColumn<PlanerKnoten, PlanerKnoten> cpSpalte(
            String titel, String hinweis, String farbe, String farbeGewaehlt,
            java.util.function.Function<PlanerKnoten, Integer> wert) {
        TreeTableColumn<PlanerKnoten, PlanerKnoten> spalte = baumSpalte("");
        // Kurze Überschrift mit Tooltip (eine Spalte hat selbst keinen Tooltip, deshalb ein Label als Grafik).
        Label kopf = new Label(titel);
        kopf.setTooltip(new Tooltip(hinweis));
        spalte.setGraphic(kopf);
        spalte.setSortable(false);
        spalte.setReorderable(false);
        spalte.setResizable(false);
        spalte.setMinWidth(40);
        spalte.setPrefWidth(40);
        spalte.setMaxWidth(40);
        spalte.setCellFactory(s -> new TreeTableCell<>() {
            @Override
            protected void updateItem(PlanerKnoten k, boolean leer) {
                super.updateItem(k, leer);
                Integer cp = leer || k == null ? null : wert.apply(k);
                // Leerer Knoten (keine Zeile) bleibt leer; ein Knoten ohne Wert zeigt "–".
                setText(leer || k == null ? null : cp == null ? "–" : String.valueOf(cp));
                stylen();
            }

            @Override
            public void updateSelected(boolean gewaehlt) {
                super.updateSelected(gewaehlt);
                stylen();
            }

            // Ausgewählte Zeile (hellblau): dunkleres Blau bzw. Grün; sonst die normale Farbe.
            private void stylen() {
                setStyle("-fx-alignment: CENTER; -fx-font-weight: bold; -fx-text-fill: "
                        + (isSelected() ? farbeGewaehlt : farbe) + ";");
            }
        });
        return spalte;
    }

    /** Abschnitt 4 der Statistik: nur bei einem gewählten Semester und wenn es Daten gibt. */
    private void semesterStatistikAnzeigen() {
        if (gewaehlteArt == Art.SEMESTER && letzteStatistik.hatDaten()) {
            statistik.semesterAnzeigen(semesterName(gewaehltesSemester), geplanteCp(gewaehltesSemester),
                    bestandeneCp(gewaehltesSemester));
        } else {
            statistik.semesterAnzeigen(null, null, null);
        }
    }

    private void baumBauen() {
        baumWirdGebaut = true;
        // Der erste Knoten des Services ist die Wurzel, alle anderen hängen darunter.
        TreeItem<PlanerKnoten> wurzel = new TreeItem<>(knoten.get(0));
        wurzel.setExpanded(true);
        for (PlanerKnoten kind : knoten.subList(1, knoten.size())) {
            wurzel.getChildren().add(new TreeItem<>(kind));
        }
        baum.setRoot(wurzel);

        // Den vorher gewählten Knoten wieder auswählen (gleiche Art und gleiches Semester).
        // Beim Öffnen ist das das aktuelle Semester des Profils (siehe Konstruktor).
        TreeItem<PlanerKnoten> auswahl = null;
        TreeItem<PlanerKnoten> nichtEingeplantKnoten = null;
        for (TreeItem<PlanerKnoten> eintrag : wurzel.getChildren()) {
            PlanerKnoten k = eintrag.getValue();
            if (k.art() == Art.NICHT_EINGEPLANT) {
                nichtEingeplantKnoten = eintrag;
            }
            if (k.art() == gewaehlteArt
                    && (gewaehlteArt != Art.SEMESTER || k.semester() == gewaehltesSemester)) {
                auswahl = eintrag;
            }
        }
        // Gibt es den Knoten nicht (z. B. aktuelles Semester nicht gesetzt): "Nicht eingeplant".
        if (auswahl == null) {
            auswahl = nichtEingeplantKnoten;
            gewaehlteArt = Art.NICHT_EINGEPLANT;
        }
        baum.getSelectionModel().select(auswahl);
        // Den gewählten Knoten auch sichtbar machen (hinscrollen) und markieren.
        int zeile = baum.getRow(auswahl);
        baum.scrollTo(zeile);
        baum.getFocusModel().focus(zeile);
        baumWirdGebaut = false;
    }

    /** Wie viele Semester der Baum zeigt (Zahl der Semesterknoten vom PlanerService). */
    private int anzahlSemester() {
        return (int) knoten.stream().filter(k -> k.art() == Art.SEMESTER).count();
    }

    /** "3. Semester (WiSe)"; die Lage berechnet der Studiengang. */
    private String semesterName(int semester) {
        return semester + ". Semester (" + studiengang.semesterlage(semester).getKuerzel() + ")";
    }

    /**
     * Eingeplante CP in diesem Semester (für Statistik): der Wert des Semesterknotens (PlanerService).
     */
    private int geplanteCp(int semester) {
        return semesterKnoten(semester).eingeplanteCp();
    }

    /** Bestandene CP in diesem Semester (PlanerService). */
    private int bestandeneCp(int semester) {
        return semesterKnoten(semester).bestandeneCp();
    }

    private PlanerKnoten semesterKnoten(int semester) {
        return knoten.stream().filter(k -> k.art() == Art.SEMESTER && k.semester() == semester)
                .findFirst().orElseThrow();
    }

    /** Anerkannt: nachgetragene, bestandene Module (Werte aus der ModulZeile). */
    private List<ModulZeile> anerkannt() {
        return module.stream()
                .filter(m -> m.nachgetragen() && m.status() == ModulStatus.BESTANDEN)
                .toList();
    }

    /**
     * Knoten "Nicht eingeplant": vom Service (nicht bestanden, ohne eingeplanten Versuch, auch mit
     * Fehlversuchen, ohne aufgebrauchte Module). Beim Neuladen geholt.
     */
    private List<ModulZeile> nichtEingeplant() {
        return nichtEingeplant;
    }

    /**
     * Kandidaten zum Einplanen in DIESES Semester: Der Service liefert nur Module, die er beim
     * Einplanen auch annehmen würde (u. a. passende Semesterlage, Semester frei, Versuche übrig).
     */
    private List<ModulZeile> einplanbarIn(int semester) {
        return modulService.einplanbareModule(studiengang.getId(), semester);
    }

    // ---------- Mitte ----------

    /** Zeigt in der Mitte den Inhalt des gewählten Knotens. */
    private void mitteAnzeigen() {
        setCenter(mitte);
        mitte.getChildren().clear();
        switch (gewaehlteArt) {
            case ANERKANNT -> anerkanntAnzeigen();
            case NICHT_EINGEPLANT -> nichtEingeplantAnzeigen();
            case SEMESTER -> semesterAnzeigen(gewaehltesSemester);
            case WURZEL -> mitte.getChildren().add(new Label("Bitte links ein Semester wählen."));
        }
        mitte.getChildren().add(meldung);
    }

    /** Anerkannte Module: nur anzeigen, kein Einplanen. Doppelklick öffnet die Versuchsseite. */
    private void anerkanntAnzeigen() {
        TableView<ModulZeile> tabelle = new TableView<>();
        tabelle.getColumns().add(spalte("Name", ModulZeile::name));
        tabelle.getColumns().add(zahlenSpalte("CP", ModulZeile::creditPoints));
        tabelle.getColumns().add(spalte("Bereich", PlanerSeite::bereichText));
        tabelle.getColumns().add(spalte("Note",
                m -> Formularbausteine.leerAlsStrich(
                        Notenformat.anzeige(m.status() == ModulStatus.BESTANDEN, m.note()))));
        tabelle.getColumns().add(spalte("Kommentar", m -> m.hatKommentar() ? "✓" : "–"));
        // Nur ein Haken: mittig, obwohl die Spalte "Kommentar" heißt.
        tabelle.getColumns().get(tabelle.getColumns().size() - 1).getProperties().put("ausrichtung", "mitte");
        tabelleEinstellen(tabelle, "Noch keine anerkannten Module.");
        tabelle.getItems().setAll(anerkannt());

        mitte.getChildren().addAll(ueberschrift("Anerkannt"), tabelle);
    }

    private void nichtEingeplantAnzeigen() {
        TableView<ModulZeile> tabelle = new TableView<>();
        tabelle.getColumns().add(spalte("Name", ModulZeile::name));
        tabelle.getColumns().add(zahlenSpalte("CP", ModulZeile::creditPoints));
        tabelle.getColumns().add(spalte("Bereich", PlanerSeite::bereichText));
        tabelle.getColumns().add(spalte("Angeboten", PlanerSeite::angebotenText));
        tabelle.getColumns().add(zahlenSpalte("Fehlversuche", ModulZeile::fehlversuche));
        tabelle.getColumns().add(versuchSpalte()); // der nächste Versuch
        tabelleEinstellen(tabelle, "Alle offenen Module sind eingeplant.");
        tabelle.getItems().setAll(nichtEingeplant());

        mitte.getChildren().addAll(ueberschrift("Nicht eingeplant"),
                Formularbausteine.grauerText("Diese Module haben keinen eingeplanten Versuch."),
                new Label("Zum Einplanen links ein Semester wählen."), tabelle);
    }

    /**
     * Semestertabelle: ALLE Versuche, die in diesem Semester liegen (eingeplant, nicht bestanden,
     * bestanden), eine Zeile pro Modul (R1). ↔ und ✕ nur bei eingeplanten Zeilen.
     */
    private void semesterAnzeigen(int semester) {
        TableView<PlanerZeile> tabelle = new TableView<>();
        // Ganz links: ⚠ mit sofortigem Tooltip (Warnung vom Service, nur ein Hinweis).
        tabelle.getColumns().add(Formularbausteine.warnSpalte(PlanerZeile::warnungen));
        // "Name" wächst (großer prefWidth-Anteil), "Versuch" ist breit genug für den ganzen Text.
        TableColumn<PlanerZeile, String> nameSpalte = spalte("Name", PlanerZeile::name);
        tabelle.getColumns().add(nameSpalte);
        tabelle.getColumns().add(zahlenSpalte("CP", PlanerZeile::creditPoints));
        tabelle.getColumns().add(spalte("Bereich", z -> Formularbausteine.leerAlsStrich(z.bereichName())));
        TableColumn<PlanerZeile, String> ergebnisSpalte = spalte("Ergebnis", PlanerSeite::ergebnisText);
        tabelle.getColumns().add(ergebnisSpalte);
        TableColumn<PlanerZeile, PlanerZeile> versuchSpalte = planerVersuchSpalte();
        tabelle.getColumns().add(versuchSpalte);
        // ✎ öffnet die Versuchsseite (wie Doppelklick), ↔ verschiebt (nur eingeplante Zeilen),
        // ✕ entfernt den Versuch nach Rückfrage (eingeplant: rausnehmen, mit Ergebnis: löschen).
        VBox verschiebenFormular = new VBox(6);
        sichtbar(verschiebenFormular, false);
        tabelle.getColumns().add(aktionsSpalte(List.of(
                new TabellenAktion<PlanerZeile>("✎", "Versuchsseite öffnen", Formularbausteine.SYMBOL_GRAU,
                        z -> versucheOeffnen(z.modulId(), z.versuchId())),
                new TabellenAktion<PlanerZeile>("↔", "Verschieben", Formularbausteine.SYMBOL_GRAU,
                        z -> verschiebenZeigen(verschiebenFormular, z, semester), PlanerZeile::eingeplant),
                new TabellenAktion<PlanerZeile>("✕", "Versuch entfernen", Formularbausteine.SYMBOL_ROT,
                        z -> entfernen(z, semester)))));
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabelle.setPlaceholder(new Label("In diesem Semester gibt es noch keine Versuche."));
        Formularbausteine.spaltenBreiten(tabelle);
        // Nur in dieser Tabelle steht der Terminzusatz im Text ("4 von 4 (letzter) · 1. Termin"): 180 px.
        versuchSpalte.setMinWidth(180);
        versuchSpalte.setPrefWidth(180);
        versuchSpalte.setMaxWidth(180);
        Formularbausteine.auswahlBeiLeerklickLoeschen(mitte, tabelle);
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        // Doppelklick: Versuchsseite des Moduls, mit dem Versuch DIESES Semesters ausgewählt.
        tabelle.setRowFactory(t -> {
            TableRow<PlanerZeile> zeile = new TableRow<>();
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    versucheOeffnen(zeile.getItem().modulId(), zeile.getItem().versuchId());
                }
            });
            // Zeilen mit Warnung bekommen einen hellen orangen Hintergrund.
            Formularbausteine.warnZeile(zeile, PlanerZeile::warnungen);
            return zeile;
        });
        tabelle.getItems().setAll(modulService.versucheImSemester(studiengang.getId(), semester));

        mitte.getChildren().addAll(ueberschrift(semesterName(semester)), einplanenBereich(semester),
                tabelle, verschiebenFormular);
    }

    /** "Geplant", "Nicht bestanden" oder bei bestanden nur die Note ("3,0") bzw. "B". */
    private static String ergebnisText(PlanerZeile z) {
        return Notenformat.ergebnisAnzeige(z.ergebnis(), z.note());
    }

    /** Spalte "Versuch" der Semestertabelle: Text vom Service, beim letzten möglichen Versuch orange. */
    private static TableColumn<PlanerZeile, PlanerZeile> planerVersuchSpalte() {
        TableColumn<PlanerZeile, PlanerZeile> spalte = spalte("Versuch", z -> z);

        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(PlanerZeile z, boolean leer) {
                super.updateItem(z, leer);
                setText(leer || z == null ? null : z.versuchText());
                setStyle(!leer && z != null && z.warnstufe() == Warnstufe.LETZTER_VERSUCH
                        ? "-fx-text-fill: #e65100; -fx-font-weight: bold;" : "");
            }
        });
        return spalte;
    }

    /**
     * Gemeinsame Einstellungen beider Tabellen ("Anerkannt", "Nicht eingeplant"): ✎ rechts und
     * Doppelklick öffnen die Versuchsseite.
     */
    private void tabelleEinstellen(TableView<ModulZeile> tabelle, String leerText) {
        tabelle.getColumns().add(aktionsSpalte(List.of(new TabellenAktion<ModulZeile>(
                "✎", "Versuchsseite öffnen", Formularbausteine.SYMBOL_GRAU, this::versucheOeffnen))));
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.spaltenBreiten(tabelle);
        tabelle.setPlaceholder(new Label(leerText));
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        tabelle.setRowFactory(t -> {
            TableRow<ModulZeile> zeile = new TableRow<>();
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    versucheOeffnen(zeile.getItem());
                }
            });
            return zeile;
        });
    }

    // ---------- Einplanen ----------

    /**
     * Abschnitt "Modul einplanen" über der Semestertabelle (nur bei einem Semesterknoten): fette
     * Überschrift, darunter Modulauswahl, Auswahl "Termin" und der Knopf "Einplanen" (gesperrt mit
     * Tooltip, bis ein Modul gewählt ist).
     */
    private VBox einplanenBereich(int semester) {
        ComboBox<ModulZeile> auswahl = new ComboBox<>();
        // Converter: bestimmt den Text der Einträge (auch in der aufgeklappten Liste).
        auswahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(ModulZeile modul) {
                return modul == null ? "" : modul.name() + " (" + modul.creditPoints() + " CP, "
                        + modul.semesterTyp().getAnzeigename() + ")";
            }

            @Override
            public ModulZeile fromString(String text) {
                return null; // nicht bearbeitbar, wird nicht gebraucht
            }
        });
        // R6: auch Module, die schon in diesem oder in ANDEREN Semestern eingeplant sind, solange ein
        // Termin frei ist (R1/R2 prüft der Service).
        auswahlFuellen(auswahl, einplanbarIn(semester), "Modul auswählen", "keine Module zum Einplanen");

        // Text zur gewählten Zeile; ein Listener setzt ihn (kein bind).
        Label versuchHinweis = new Label();
        versuchHinweis.setStyle("-fx-text-fill: #444444;");

        // Termin: immer sichtbar und bedienbar, vorbelegt mit "1. Termin"; nach der Modulwahl nur die
        // gültigen Termine (vom Service).
        ComboBox<Integer> termin = new ComboBox<>();
        Formularbausteine.terminAuswahlFuellen(termin, List.of(1, 2), 1, false);

        GrundKnopf einplanen = new GrundKnopf(new Button("Einplanen"));
        einplanen.setGrund("Wähle zuerst ein Modul.");
        einplanen.knopf().setOnAction(event -> einplanen(auswahl.getValue(),
                termin.getValue() == null ? 1 : termin.getValue(), semester));

        auswahl.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            versuchHinweis.setText(jetzt == null ? "" : einplanHinweis(jetzt));
            einplanen.setGrund(jetzt == null ? "Wähle zuerst ein Modul." : null);
            if (jetzt == null) {
                Formularbausteine.terminAuswahlFuellen(termin, List.of(1, 2), 1, false);
            } else {
                Formularbausteine.terminAuswahlFuellen(termin,
                        modulService.einplanbareTermine(jetzt.id(), semester), termin.getValue(), false);
            }
        });

        Label titel = new Label("Modul einplanen");
        titel.setStyle("-fx-font-weight: bold;");
        HBox zeile = new HBox(10, auswahl, termin, einplanen);
        zeile.setAlignment(Pos.CENTER_LEFT);
        return new VBox(6, titel, zeile, versuchHinweis);
    }

    /**
     * Text unter der Auswahl: Versuchsstand und, falls schon anderswo eingeplant,
     * "Schon eingeplant in: 3., 4. Semester." Nur Werte aus der ModulZeile.
     */
    private static String einplanHinweis(ModulZeile modul) {
        // versuchText ist kurz ("1 von 4"); "endgültig nicht bestanden" steht schon als ganzer Satz da.
        String text = (Character.isDigit(modul.versuchText().charAt(0)) ? "Versuch " : "")
                + modul.versuchText() + ", bisher " + modul.fehlversuche() + " Fehlversuche";
        if (!modul.geplanteSemester().isEmpty()) {
            text += ". Schon eingeplant in: " + modul.geplanteSemester().stream()
                    .map(n -> n + ".")
                    .collect(Collectors.joining(", ")) + " Semester.";
        }
        return text;
    }

    private void einplanen(ModulZeile modul, int termin, int semester) {
        if (modul == null) {
            zeigeMeldung("Bitte ein Modul auswählen.", Color.RED);
            return;
        }
        try {
            modulService.einplanen(modul.id(), semester, termin);
            neuLaden();
            zeigeMeldung("'" + modul.name() + "': Versuch für " + semesterName(semester)
                            + Formularbausteine.terminZusatz(termin) + " eingeplant.",
                    Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            // z. B. "Das Modul wird nur im Sommersemester angeboten, ..." aus dem Service.
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    // ---------- Verschieben und Rausnehmen ----------

    /** Füllt das kleine Formular unter der Tabelle für dieses Modul und zeigt es. */
    private void verschiebenZeigen(VBox formular, PlanerZeile modul, int vonSemester) {
        ComboBox<Integer> ziel = new ComboBox<>();
        ziel.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer semester) {
                return semester == null ? "" : semesterName(semester);
            }

            @Override
            public Integer fromString(String text) {
                return null;
            }
        });
        // Nur erlaubte Ziele vom Service (Lage passt, frei, nach dem letzten Ergebnis), ohne das jetzige.
        // Das eigene Semester bleibt in der Liste, wenn dort der andere Termin frei ist.
        List<Integer> semester = modulService.semesterFuerVersuch(modul.versuchId()).stream()
                .filter(n -> n != vonSemester || modulService.termineFuerVersuch(modul.versuchId(), n).size() > 1)
                .toList();
        auswahlFuellen(ziel, semester, "Semester auswählen", "kein passendes freies Semester");
        // Termin im Zielsemester; Vorauswahl = bisheriger Termin (soweit möglich).
        ComboBox<Integer> termin = new ComboBox<>();
        Integer bisherigerTermin = modul.versuchText().contains("2. Termin") ? 2 : 1;
        Formularbausteine.terminAuswahlFuellen(termin, List.of(1, 2), bisherigerTermin, false);
        ziel.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (jetzt != null) {
                Formularbausteine.terminAuswahlFuellen(termin,
                        modulService.termineFuerVersuch(modul.versuchId(), jetzt), termin.getValue(), false);
            }
        });

        Button verschieben = new Button("Verschieben");
        verschieben.setOnAction(event -> verschieben(modul, vonSemester, ziel.getValue(),
                termin.getValue() == null ? 1 : termin.getValue()));
        Button abbrechen = new Button("Abbrechen");
        abbrechen.setOnAction(event -> sichtbar(formular, false));

        formular.getChildren().setAll(new Label("'" + modul.name() + "' verschieben nach:"),
                new HBox(10, ziel, termin, verschieben, abbrechen));
        sichtbar(formular, true);
        meldung.setText("");
    }

    /** R5: verschiebt genau den Versuch aus "vonSemester"; ein belegtes Ziel lehnt der Service ab. */
    private void verschieben(PlanerZeile modul, int vonSemester, Integer zielSemester, int terminNr) {
        if (zielSemester == null) {
            zeigeMeldung("Bitte ein Semester auswählen.", Color.RED);
            return;
        }
        try {
            modulService.planungVerschieben(modul.modulId(), vonSemester, zielSemester, terminNr);
            neuLaden();
            zeigeMeldung("'" + modul.name() + "': Versuch auf " + semesterName(zielSemester)
                            + Formularbausteine.terminZusatz(terminNr) + " verschoben.",
                    Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /**
     * ✕: entfernt den Versuch dieser Zeile nach Rückfrage (Standard "Abbrechen").
     * Eingeplant: rausnehmen (ausplanen, R5). Mit Ergebnis: Versuch löschen (versuchLoeschen),
     * die Rückfrage sagt "Das Ergebnis geht verloren." Danach alles neu laden.
     */
    private void entfernen(PlanerZeile zeile, int semester) {
        String wo = "'" + zeile.name() + "' im " + semesterName(semester);
        boolean eingeplant = zeile.eingeplant();
        String text = eingeplant
                ? "Versuch von " + wo + " rausnehmen? Andere Versuche und Einplanungen bleiben."
                : "Versuch von " + wo + " löschen? Das Ergebnis geht verloren. "
                        + "Status und Fehlversuche des Moduls werden neu berechnet.";
        if (!bestaetigen(eingeplant ? "Versuch rausnehmen" : "Versuch löschen", text,
                eingeplant ? "Rausnehmen" : "Löschen")) {
            return;
        }
        try {
            if (eingeplant) {
                // R5: nur den Versuch in DIESEM Semester entfernen, andere Einplanungen bleiben.
                modulService.ausplanen(zeile.modulId(), semester);
            } else {
                modulService.versuchLoeschen(zeile.versuchId());
            }
            neuLaden();
            zeigeMeldung("'" + zeile.name() + "': Versuch für " + semesterName(semester)
                    + (eingeplant ? " ausgeplant." : " gelöscht."), Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    // ---------- Versuchsseite ----------

    /**
     * Doppelklick: Versuchsseite des Moduls in der Mitte. "Zurück zum Planer" lädt neu
     * und zeigt wieder denselben Knoten (er ist in gewaehlteArt/gewaehltesSemester gemerkt).
     * "Modul bearbeiten" gibt es hier nicht (null): Das Formular gehört zur Modulseite.
     */
    private void versucheOeffnen(ModulZeile modul) {
        versucheOeffnen(modul.id(), null);
    }

    /**
     * Versuchsseite mit einem vorgewählten Versuch (null = der früheste eingeplante).
     * Die Seite bekommt die allgemeine ModulZeile (nächster Versuch) aus "module".
     */
    private void versucheOeffnen(Long modulId, Long versuchId) {
        ModulZeile allgemein = module.stream()
                .filter(m -> m.id().equals(modulId))
                .findFirst()
                .orElseThrow();
        VersuchAnsicht versuche = new VersuchAnsicht(modulService, klausurService, studiengang, allgemein,
                "Zurück zum Planer", this::neuLaden, null, versuchId,
                this::nachAenderungAktualisieren);
        // Die Mitte hat schon ihren Rand; ohne zweiten Rand passt die Versuchstabelle in die Mitte.
        versuche.setPadding(Insets.EMPTY);
        versuche.setMinWidth(480);
        setCenter(versuche);
    }

    // ---------- Kleine Helfer ----------

    private static String bereichText(ModulZeile modul) {
        return Formularbausteine.leerAlsStrich(modul.bereichName());
    }

    private static String angebotenText(ModulZeile modul) {
        return modul.semesterTyp().getAnzeigename();
    }

    private static String statusText(ModulZeile modul) {
        return modul.status().getAnzeigename();
    }

    private void zeigeMeldung(String text, Color farbe) {
        meldung.setText(text);
        meldung.setTextFill(farbe);
    }
}
