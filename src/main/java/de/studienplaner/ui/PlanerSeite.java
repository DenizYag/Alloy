package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.FensterText;
import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.EinplanKandidat;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.KlausurGruppen;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.PlanerKnoten;
import de.studienplaner.service.PlanerKnoten.Art;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.PlanerZeile;
import de.studienplaner.service.Statistik;
import de.studienplaner.service.VersuchLoeschenText;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.Warnstufe;
import de.studienplaner.ui.Formularbausteine.TabellenAktion;
import javafx.beans.property.ReadOnlyObjectWrapper;
import de.studienplaner.ui.Formularbausteine.GrundKnopf;
import javafx.application.Platform;
import javafx.geometry.Insets;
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
import java.util.Map;
import de.studienplaner.service.LernplanText;
import java.util.function.Consumer;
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
public class PlanerSeite extends BorderPane implements Verlassbar {

    // Spaltenköpfe: die Breitenregeln unten erkennen die Spalten an diesem Text (Sprache steht seit dem Start fest)
    private static final String COL_MODUL = Sprache.t("Modul", "Module");
    private static final String COL_BEREICH = Sprache.t("Bereich", "Area");
    private static final String COL_TERMIN = Sprache.t("Termin", "Date slot");
    private static final String COL_VERSUCH = Sprache.t("Versuch", "Attempt");
    private static final String COL_DATUM = Sprache.t("Datum", "Date");

    private final ModulService modulService;
    private final KlausurService klausurService;
    private final StatistikService statistikService;
    private final StudiengangService studiengangService;
    private final PlanerService planerService;
    // Nicht final: Nach "aktuelles Semester setzen" kommt vom Service ein neues Objekt.
    private Studiengang studiengang;
    // Meldet ein geändertes Profil an das Hauptfenster (damit Menü und Leiste aktuell sind).
    private final Consumer<Studiengang> profilGeaendert;
    /**
     * Runde 14 (B7): bekommt das abgeschlossene Semester, wenn das aktuelle erhöht wurde (Semester-Rückblick); ohne Setter nichts. Runde 15: derselbe
     * Rückblick über den Link „Rückblick ›“ an jedem abgeschlossenen Semester (Statistik rechts).
     */
    private java.util.function.IntConsumer semesterErhoeht;

    void semesterErhoehtSetzen(java.util.function.IntConsumer rueckblick) {
        this.semesterErhoeht = rueckblick;
        semesterStatistikAnzeigen(); // die Statistik steht schon: jetzt mit dem Link
    }

    // Auswahl "Aktuelles Semester" über dem Baum.
    private final ComboBox<Integer> aktuellesSemester = new ComboBox<>();
    // Während die Auswahl neu gefüllt wird, soll sie den Service nicht aufrufen.
    private boolean auswahlWirdGefuellt;
    // Die Rückfrage "Dein Studienbeginn wird im Profil zurückgesetzt": wahr = Weiter (Tests setzen eine feste Antwort).
    private java.util.function.BooleanSupplier beginnFrage = BeginnZurueckDialog::bestaetigen;

    void beginnFrage(java.util.function.BooleanSupplier frage) {
        this.beginnFrage = frage;
    }

    // Baum mit Spalten: Warnungen | Name (Baumspalte) | Eingeplant | Bestanden.
    private final TreeTableView<PlanerKnoten> baum = new TreeTableView<>();
    private final VBox mitte = new VBox(10);
    private final MeldungBox meldung = Formularbausteine.meldung();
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
    // true, solange die Seite die Auswahl nach Sprache.t("Abbrechen", "Cancel") selbst zurücksetzt (der Listener soll dann nichts tun).
    private boolean baumWirdZurueckgesetzt;
    // Das Formular "Versuch einplanen" der Semestertabelle in der Mitte (null, wenn dort keins steht) und sein Zurücksetzen.
    private VersuchFormular aktuellesFormular;
    private Runnable formularZuruecksetzen;

    /**
     * @param profilGeaendert bekommt das Profil, nachdem das aktuelle Semester geändert wurde
     */
    public PlanerSeite(ModulService modulService, KlausurService klausurService, StatistikService statistikService,
                       StudiengangService studiengangService, PlanerService planerService,
                       Studiengang studiengang, Consumer<Studiengang> profilGeaendert) {
        this(modulService, klausurService, statistikService, studiengangService, planerService, studiengang, profilGeaendert, null);
    }

    /** @param semester das beim Öffnen gewählte Semester (zum Beispiel aus einem Link); null = das aktuelle Semester des Profils */
    public PlanerSeite(ModulService modulService, KlausurService klausurService, StatistikService statistikService,
                       StudiengangService studiengangService, PlanerService planerService,
                       Studiengang studiengang, Consumer<Studiengang> profilGeaendert, Integer semester) {
        this.modulService = modulService;
        this.klausurService = klausurService;
        this.planerService = planerService;
        this.statistikService = statistikService;
        this.studiengangService = studiengangService;
        this.studiengang = studiengang;
        this.profilGeaendert = profilGeaendert;
        // Beim Öffnen ist das aktuelle Semester des Profils gewählt (Fallback in baumBauen).
        this.gewaehltesSemester = semester != null ? semester : studiengang.getAktuellesSemester();

        // Layout: Baum 310 px (300 bis 320, Spalten 40|175|40|40), Statistik ca. 220 px, die Mitte nimmt den Rest (min 480).
        baum.setFixedCellSize(24);
        baum.setStyle("-fx-font-size: 12px;");
        mitte.setMinWidth(480);
        baumSpaltenEinrichten();
        // Listener: Wenn der Nutzer einen anderen Knoten wählt, Mitte neu anzeigen.
        baum.getSelectionModel().selectedItemProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (baumWirdGebaut || baumWirdZurueckgesetzt || jetzt == null) {
                return;
            }
            // Die Mitte wird neu gebaut: Ein offenes Formular mit Eingaben fragt vorher. Bei Abbrechen bleibt der alte Knoten.
            if (!mitteVerlassenOk()) {
                baumWirdZurueckgesetzt = true;
                Platform.runLater(() -> {
                    try {
                        baum.getSelectionModel().select(vorher);
                    } finally {
                        baumWirdZurueckgesetzt = false;
                    }
                });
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
                return semester == null ? "" : KlausurGruppen.mitAktuellMarke(semesterName(semester), semester == studiengang.getAktuellesSemester());
            }

            @Override
            public Integer fromString(String text) {
                return null; // nicht bearbeitbar, wird nicht gebraucht
            }
        });
        aktuellesSemester.setMaxWidth(Double.MAX_VALUE);
        aktuellesSemester.getStyleClass().add("semester-auswahl");
        aktuellesSemester.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!auswahlWirdGefuellt && jetzt != null) {
                aktuellesSemesterSetzen(jetzt);
            }
        });

        VBox links = new VBox(6, Formularbausteine.beschriftung(LernplanText.AKTUELLES_SEMESTER_AENDERN), aktuellesSemester, baum);
        // Schmaler Rand (4 px links/rechts), damit der Baum möglichst viel der 320 px bekommt.
        links.setPadding(new Insets(8, 4, 8, 4));
        links.setPrefWidth(310);
        links.setMinWidth(300);
        links.setMaxWidth(320);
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
        // P5: ein Aufruf liest die Module einmal (Baum, Statistik, Zeilen, „Nicht eingeplant“); der Service rechnet in einer readOnly-Transaktion.
        de.studienplaner.service.PlanerService.Daten daten = planerService.daten(studiengang.getId());
        module = daten.module();
        nichtEingeplant = daten.nichtEingeplant();
        knoten = daten.knoten();
        letzteStatistik = daten.statistik();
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
        // Die Seite baut sich neu auf: Ein offenes Formular mit Eingaben fragt vorher; bei Abbrechen springt die Auswahl zurück.
        if (!mitteVerlassenOk()) {
            semesterAuswahlFuellen();
            return;
        }
        // Mit gesetztem Studienbeginn rechnet das Profil das Semester selbst: Die Änderung setzt den Beginn zurück, darum fragt der Dialog.
        boolean beginnGesetzt = studiengang.getStudienbeginn() != null && !studiengang.getStudienbeginn().isBlank();
        if (beginnGesetzt && !beginnFrage.getAsBoolean()) {
            semesterAuswahlFuellen(); // Abbrechen: nichts ändert sich, die Auswahl springt zurück
            return;
        }
        int vorher = studiengang.getAktuellesSemester();
        try {
            studiengang = beginnGesetzt
                    ? studiengangService.studienbeginnZuruecksetzen(studiengang.getId(), semester)
                    : studiengangService.aktuellesSemesterSetzen(studiengang.getId(), semester);
            profilGeaendert.accept(studiengang);
            neuLaden();
            zeigeMeldung(semesterName(semester) + Sprache.t(" ist jetzt das aktuelle Semester.", " is now the current semester."), Color.GREEN);
            if (semester > vorher && semesterErhoeht != null) {
                semesterErhoeht.accept(vorher);
            }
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

        TreeTableColumn<PlanerKnoten, PlanerKnoten> name = baumSpalte(Sprache.t("Semester", "Semester"));
        name.setSortable(false);
        name.setReorderable(false);
        // Der Name nimmt als einzige Spalte den Rest der Breite (die anderen sind fest), mindestens 190 px.
        name.setMinWidth(175);
        name.setPrefWidth(175);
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
                setTooltip(leer || k == null ? null : TooltipFabrik.geteilt(k.name()
                        + (k.art() == Art.SEMESTER ? Sprache.t("\nDoppelklick: als aktuelles Semester festlegen.", "\nDouble-click: set as current semester.") : "")));
            }

            @Override
            public void updateSelected(boolean gewaehlt) {
                super.updateSelected(gewaehlt);
                stylen();
            }

            private void stylen() {
                // Ausgewählte Zeile (hellblau): dunkler, fetter Text.
                setStyle("-fx-padding: 0 2 0 2;"
                        + (isSelected() ? " -fx-text-fill: -token-aktiv-text; -fx-font-weight: bold;" : ""));
            }
        });

        TreeTableColumn<PlanerKnoten, PlanerKnoten> eingeplant = cpSpalte(Sprache.t("Gepl.", "Sched."), Sprache.t("Eingeplant (", "Scheduled (") + "" + Leistungseinheit.name() + ")", "-token-akzent", "-token-akzent",
                PlanerKnoten::eingeplanteCp);
        TreeTableColumn<PlanerKnoten, PlanerKnoten> bestanden = cpSpalte(Sprache.t("Best.", "Passed"), Sprache.t("Bestanden (", "Passed (") + "" + Leistungseinheit.name() + ")", "-konto-plus", "-konto-plus",
                PlanerKnoten::bestandeneCp);

        baum.getColumns().add(warn);
        baum.getColumns().add(name);
        baum.getColumns().add(eingeplant);
        baum.getColumns().add(bestanden);
        // Die Baumspalte (Pfeile und Einrückung) ist der Name, nicht die Warnspalte.
        baum.setTreeColumn(name);
        baum.setColumnResizePolicy(TreeTableView.CONSTRAINED_RESIZE_POLICY);

        // Doppelklick nur bei Semesterknoten; "Anerkannt" und "Nicht eingeplant" tun dabei nichts.
        // Die Auswahl des Semesterbaums steuert die Seite: der Leerklick lässt ihn in Ruhe.
        baum.getProperties().put(Leerklick.KEIN_LEERKLICK, true);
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
        String auswahl = "-gruppe-aktuell-grund";
        if (aktuell) {
            String grund = zeile.isSelected() ? auswahl : "-gruppe-aktuell-grund";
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
        kopf.setTooltip(TooltipFabrik.geteilt(hinweis));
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
            int semester = gewaehltesSemester;
            statistik.rueckblickSetzen(semesterErhoeht != null && semester < studiengang.getAktuellesSemester()
                    ? () -> semesterErhoeht.accept(semester) : null); // Runde 15: nur abgeschlossene Semester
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

    /** "S3 WiSe 26/27" (siehe SemesterName). */
    private String semesterName(int semester) {
        return de.studienplaner.service.SemesterName.name(semester, studiengang.getAktuellesSemester(), klausurService.heute());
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
     * Kandidaten zum Einplanen in DIESES Semester: Der Service liefert nur Module, die er beim Einplanen auch annehmen würde
     * (u. a. passende Semesterlage, Semester frei, Versuche übrig). Fehlt eine verbindliche Voraussetzung, steht das Modul
     * ausgegraut in der Auswahl, der Tooltip nennt den Grund.
     */
    private List<EinplanKandidat> einplanbarIn(int semester) {
        return modulService.einplanKandidaten(studiengang.getId(), semester);
    }

    // ---------- Mitte ----------

    /** Zeigt in der Mitte den Inhalt des gewählten Knotens. */
    private void mitteAnzeigen() {
        setCenter(mitte);
        mitte.getChildren().clear();
        aktuellesFormular = null;
        formularZuruecksetzen = null;
        switch (gewaehlteArt) {
            case ANERKANNT -> anerkanntAnzeigen();
            case NICHT_EINGEPLANT -> nichtEingeplantAnzeigen();
            case SEMESTER -> semesterAnzeigen(gewaehltesSemester);
            case WURZEL -> mitte.getChildren().add(new Label(AnsichtText.BITTE_LINKS_EIN_SEMESTER_WAEHLEN));
        }
        // Legende der Bereichsfarben unter der Tabelle (nur mit Bereichen im Profil).
        BereichsLegende legende = BereichsLegende.neu(letzteStatistik == null ? List.of() : letzteStatistik.bereiche());
        if (legende != null) {
            mitte.getChildren().add(legende);
        }
        mitte.getChildren().add(meldung);
    }

    /** Kürzel, sonst Name je Modul für die Spalte "Modul" (Tooltip: voller Name). */
    private Map<Long, String> modulNamen() {
        return modulService.anzeigeNamen(studiengang.getId());
    }

    /** Anerkannte Module: nur anzeigen, kein Einplanen. Doppelklick öffnet die Versuchsseite. */
    private void anerkanntAnzeigen() {
        TableView<ModulZeile> tabelle = new TableView<>();
        tabelle.getColumns().add(ModulZelle.spalte(COL_MODUL, modulNamen(), ModulZeile::id, ModulZeile::name));
        tabelle.getColumns().add(zahlenSpalte(Leistungseinheit.name(), ModulZeile::creditPoints));
        tabelle.getColumns().add(BereichsChip.spalte(COL_BEREICH, ModulZeile::bereichName, ModulZeile::bereichFarbe));
        tabelle.getColumns().add(spalte(Sprache.t("Note", "Grade"),
                m -> Formularbausteine.leerAlsStrich(
                        Notenformat.anzeige(m.status() == ModulStatus.BESTANDEN, m.note()))));
        tabelle.getColumns().add(spalte(Sprache.t("Kommentar", "Comment"), m -> m.hatKommentar() ? Symbole.ERLEDIGT : "–"));
        // Nur ein Haken: mittig, obwohl die Spalte "Kommentar" heißt.
        tabelle.getColumns().get(tabelle.getColumns().size() - 1).getProperties().put("ausrichtung", "mitte");
        tabelleEinstellen(tabelle, Sprache.t("Noch keine anerkannten Module.", "No recognized modules yet."));
        tabelle.getItems().setAll(anerkannt());

        mitte.getChildren().addAll(titelZeile(Sprache.t("Anerkannt", "Recognized")), tabelle);
    }

    private void nichtEingeplantAnzeigen() {
        TableView<ModulZeile> tabelle = new TableView<>();
        tabelle.getColumns().add(ModulZelle.spalte(COL_MODUL, modulNamen(), ModulZeile::id, ModulZeile::name));
        tabelle.getColumns().add(zahlenSpalte(Leistungseinheit.name(), ModulZeile::creditPoints));
        tabelle.getColumns().add(BereichsChip.spalte(COL_BEREICH, ModulZeile::bereichName, ModulZeile::bereichFarbe));
        tabelle.getColumns().add(spalte(Sprache.t("Angeboten", "Offered"), PlanerSeite::angebotenText));
        tabelle.getColumns().add(zahlenSpalte(Sprache.t("Fehlversuche", "Failed attempts"), ModulZeile::fehlversuche));
        tabelle.getColumns().add(versuchSpalte()); // der nächste Versuch
        tabelleEinstellen(tabelle, Sprache.t("Alle offenen Module sind eingeplant.", "All open modules are scheduled."));
        tabelle.getItems().setAll(nichtEingeplant());

        mitte.getChildren().addAll(titelZeile(Sprache.t("Nicht eingeplant", "Not scheduled")),
                Formularbausteine.grauerText(Sprache.t("Diese Module haben keinen eingeplanten Versuch.", "These modules have no scheduled attempt.")),
                new Label(AnsichtText.ZUM_EINPLANEN_LINKS_EIN_SEMESTER), tabelle);
    }

    /**
     * Semestertabelle: ALLE Versuche, die in diesem Semester liegen (eingeplant, nicht bestanden,
     * bestanden), eine Zeile pro Modul (R1). ↔ und ✕ nur bei eingeplanten Zeilen.
     */
    private void semesterAnzeigen(int semester) {
        TableView<PlanerZeile> tabelle = new TableView<>();
        // Ganz links: ⚠ mit sofortigem Tooltip (Warnung vom Service, nur ein Hinweis).
        tabelle.getColumns().add(Formularbausteine.warnSpalteMitFeld(PlanerZeile::markierungen));
        // Spalten wie überall: ⚠ | Modul | CP | Bereich | Ergebnis | Termin | Versuch | Datum | Aktionen.
        // Nur "Bereich" wächst; Modul ist fest nach Kürzel, alle anderen sind fest und schmal, damit die
        // Aktionsspalte in der Mitte nie abgeschnitten wird (Nachbesserung 6).
        tabelle.getColumns().add(ModulZelle.spalte(COL_MODUL, modulNamen(), PlanerZeile::modulId, PlanerZeile::name));
        tabelle.getColumns().add(zahlenSpalte(Leistungseinheit.name(), PlanerZeile::creditPoints));
        tabelle.getColumns().add(BereichsChip.spalte(COL_BEREICH, PlanerZeile::bereichName, PlanerZeile::bereichFarbe, true));
        tabelle.getColumns().add(Formularbausteine.ergebnisSpalte(PlanerZeile::ergebnis, PlanerZeile::note));
        tabelle.getColumns().add(spalte(COL_TERMIN, z -> Formularbausteine.terminText(z.terminNr())));
        TableColumn<PlanerZeile, PlanerZeile> versuchSpalte = planerVersuchSpalte();
        tabelle.getColumns().add(versuchSpalte);
        // Schmale Spalte "Datum" (Klausurdatum des Versuchs), zentriert, "–" wenn leer.
        TableColumn<PlanerZeile, String> datumSpalte = spalte(COL_DATUM,
                z -> z.datum() == null ? "–" : Datumsformat.datum(z.datum()));
        tabelle.getColumns().add(datumSpalte);
        // Nur Anzeige: Haken, wenn das Modul in einem Lernplan dieses Semesters angehakt ist (Tooltip: Name des Plans).
        // Erst beim ersten Zeichnen gelesen: Der Setter kommt nach dem Konstruktor.
        Map<Long, String>[] imPlan = new Map[1];
        java.util.function.Supplier<Map<Long, String>> plaene = () -> imPlan[0] == null ? imPlan[0] = lernplanNamen.apply(semester) : imPlan[0];
        // Bereich Lernen aus (Bereich-Register): keine Spalte "Lernplan", die Daten bleiben.
        if (de.studienplaner.service.AppBereiche.sichtbar(de.studienplaner.service.Navigationsziel.LERNPLANER)) {
            tabelle.getColumns().add(HakenSpalte.<PlanerZeile>anzeige(LernplanText.PLANER_SPALTE, z -> plaene.get().containsKey(z.modulId()),
                    z -> LernplanText.imPlanTipp(plaene.get().get(z.modulId()))));
        }
        // Der Abschnitt "Versuch einplanen" über der Tabelle: eintragen, ändern, löschen (gemeinsames Formular).
        VersuchFormular[] formular = new VersuchFormular[1];
        // Bearbeitet (Rahmen bernstein) und ausgewählt (hellblau) sind unabhängig voneinander (BearbeitenZustand).
        BearbeitenZustand<Long> zustand = new BearbeitenZustand<>();
        // Lädt einen Versuch ins Formular (mit Rückfrage bei ungespeicherten Änderungen); Doppelklick und ✎.
        Consumer<Long> bearbeiten = new Consumer<>() {
            @Override
            public void accept(Long id) {
                BearbeitenZustand.Folge folge = zustand.doppelklick(id, formular[0].hatAenderungen());
                if (folge == BearbeitenZustand.Folge.NICHTS) {
                    return;
                }
                if (folge == BearbeitenZustand.Folge.FRAGEN_UND_LADEN) {
                    FormularAuswahl.Ergebnis ergebnis = FormularAuswahl.frage(formular[0]::speichern);
                    if (!ergebnis.weiter()) {
                        return;
                    }
                    if (ergebnis == FormularAuswahl.Ergebnis.GESPEICHERT) {
                        // Gespeichert: die Seite wurde neu aufgebaut, dort jetzt die gewünschte Zeile laden.
                        Platform.runLater(() -> {
                            if (aktuellesBearbeiten != null) {
                                aktuellesBearbeiten.accept(id);
                            }
                        });
                        return;
                    }
                    // Verworfen: nichts wurde neu gebaut, die Zeile wird gleich unten geladen.
                }
                formular[0].bearbeiten(id);
                zustand.geladen(id);
                tabelle.refresh();
            }
        };
        aktuellesBearbeiten = bearbeiten;
        // Zurück zu "Versuch einplanen": nichts mehr als bearbeitet gekennzeichnet.
        Runnable erstellenModus = () -> {
            zustand.beendet();
            formular[0].neuMitKandidaten(einplanbarIn(semester), semester);
            tabelle.refresh();
        };
        // ✎ öffnet die Versuchsseite (wie Doppelklick), ↔ verschiebt (nur eingeplante Zeilen),
        // ✕ entfernt den Versuch nach Rückfrage (eingeplant: rausnehmen, mit Ergebnis: löschen).
        VBox verschiebenFormular = new VBox(6);
        sichtbar(verschiebenFormular, false);
        tabelle.getColumns().add(aktionsSpalte(List.of(
                new TabellenAktion<PlanerZeile>(Symbole.BEARBEITEN, Sprache.t("Versuch bearbeiten", "Edit attempt"), Formularbausteine.SYMBOL_GRAU,
                        z -> bearbeiten.accept(z.versuchId())),
                new TabellenAktion<PlanerZeile>("↔", "Verschieben", Formularbausteine.SYMBOL_GRAU,
                        z -> verschiebenZeigen(verschiebenFormular, z, semester), PlanerZeile::eingeplant),
                new TabellenAktion<PlanerZeile>(Symbole.ENTFERNEN, Sprache.t("Versuch entfernen", "Remove attempt"), Formularbausteine.SYMBOL_ROT,
                        z -> entfernen(z, semester)))));
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabelle.setPlaceholder(new Label(AnsichtText.IN_DIESEM_SEMESTER_GIBT_ES));
        Formularbausteine.spaltenBreiten(tabelle);
        // Endgültige feste Breiten (px): CP 40, Bereich 70, Ergebnis 72, Termin 70, Versuch 60, Datum 80, Lernplan 72.
        for (TableColumn<PlanerZeile, ?> spalte : tabelle.getColumns()) {
            String kopf = String.valueOf(spalte.getText());
            double breite = Leistungseinheit.name().equals(kopf) ? 40
                    : COL_BEREICH.equals(kopf) || COL_TERMIN.equals(kopf) ? 70
                    : COL_VERSUCH.equals(kopf) ? 60
                    : COL_DATUM.equals(kopf) ? 80
                    : LernplanText.PLANER_SPALTE.equals(kopf) ? HakenSpalte.ANZEIGE_BREITE
                    : 0;
            if (breite > 0) {
                spalte.setMinWidth(breite);
                spalte.setPrefWidth(breite);
                spalte.setMaxWidth(breite);
            }
            if (COL_MODUL.equals(spalte.getText())) { // Nachbesserung 6: Modul fest nach Kürzel, es wächst nur "Bereich"
                Formularbausteine.modulSpalteNachKuerzel(spalte, modulNamen().values());
            } else if (COL_BEREICH.equals(spalte.getText())) {
                spalte.setMaxWidth(Double.MAX_VALUE);
            }
        }
        // Mindestens 8 Zeilen bleiben sichtbar, auch wenn der Abschnitt darüber Platz braucht.
        tabelle.setMinHeight(8 * 24 + 30);
        Formularbausteine.auswahlBeiLeerklickLoeschen(mitte, tabelle);
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        // Doppelklick lädt den Versuch in den Abschnitt "Versuch einplanen" (nicht mehr auf die Versuchsseite).
        tabelle.setRowFactory(t -> {
            // Zeilenfarbe: Warnung hell orange, bearbeitete Zeile mit bernsteinfarbenem Rahmen (nichts verschiebt sich).
            // updateItem läuft auch bei tabelle.refresh(), so folgt der Stil dem Zustand (BearbeitenZustand).
            TableRow<PlanerZeile> zeile = new TableRow<>() {
                @Override
                protected void updateItem(PlanerZeile z, boolean leer) {
                    super.updateItem(z, leer);
                    setStyle(zeilenStil(this, zustand));
                }

                @Override
                public void updateSelected(boolean gewaehlt) {
                    super.updateSelected(gewaehlt);
                    setStyle(zeilenStil(this, zustand));
                }
            };
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    bearbeiten.accept(zeile.getItem().versuchId());
                    formular[0].feldVorwaehlen(KlickSpalte.von(event.getTarget())); // shortcut: bei Rückfrage mit Neuaufbau der Seite bleibt die Vorwahl aus
                } else if (event.getClickCount() == 1 && !zeile.isEmpty() && event.isStillSincePress() && !Formularbausteine.aufKnopf(event.getTarget())
                        && zustand.einzelklickImFormular(zeile.getItem().versuchId(), null, formular[0].hatAenderungen())
                        != BearbeitenZustand.Folge.NICHTS) {
                    bearbeiten.accept(zeile.getItem().versuchId()); // Runde 13c (Master-Detail): wie ein Doppelklick
                }
            });
            return zeile;
        });
        Formularbausteine.warnFelder(tabelle, PlanerZeile::markierungen);
        tabelle.getItems().setAll(modulService.versucheImSemester(studiengang.getId(), semester));
        spaltenAnInhaltLegen(tabelle);

        formular[0] = new VersuchFormular(modulService, klausurService, studiengang,
                VersuchFormular.Layout.EINGEBETTET,
                text -> {
                    abbrechenRueckweg = null;
                    neuLaden();
                    if (lernplanRueckweg != null) {
                        // aus dem Lern-Planer geöffnet: Nach dem Speichern heißt der Knopf "Zurück zum Lern-Planer" und führt dorthin (Modul bleibt gewählt)
                        abbrechenRueckweg = lernplanRueckweg;
                        aktuellesFormular.abbrechenTextSetzen(de.studienplaner.service.LernplanText.ZURUECK_ZUM_LERNPLANER);
                    }
                    zeigeMeldung(text, Color.GREEN);
                },
                () -> {
                    // Abbrechen: wieder im Erstellen-Modus, nichts mehr als bearbeitet gekennzeichnet; kam man von woanders, geht es dorthin zurück.
                    tabelle.getSelectionModel().clearSelection();
                    erstellenModus.run();
                    if (abbrechenRueckweg != null) {
                        Runnable zurueck = abbrechenRueckweg;
                        abbrechenRueckweg = null;
                        zurueck.run();
                    }
                },
                v -> tabelle.getItems().stream().filter(z -> z.versuchId().equals(v.id())).findFirst()
                        .ifPresent(z -> entfernen(z, semester)));
        formular[0].neuMitKandidaten(einplanbarIn(semester), semester);
        aktuellesFormular = formular[0];
        semesterTabelle = tabelle;
        formularZuruecksetzen = erstellenModus;
        // Leerklick beendet den Bearbeiten-Modus (bei ungespeicherten Änderungen erst "Änderungen speichern?").
        tabelle.getProperties().put(Leerklick.AKTION, (Runnable) () -> {
            BearbeitenZustand.Folge folge = zustand.leerklick(formular[0].hatAenderungen());
            if (folge == BearbeitenZustand.Folge.FRAGEN_UND_BEENDEN) {
                FormularAuswahl.Ergebnis ergebnis = FormularAuswahl.frage(formular[0]::speichern);
                if (!ergebnis.weiter()) {
                    return;
                }
                if (ergebnis != FormularAuswahl.Ergebnis.GESPEICHERT) {
                    erstellenModus.run(); // verworfen: zurück in den Erstellen-Modus
                }
            }
            if (folge == BearbeitenZustand.Folge.BEENDEN) {
                erstellenModus.run();
            }
            // Nach "Speichern" hat die Seite sich neu aufgebaut: dort ist der Erstellen-Modus schon aktiv.
        });
        if (importOeffner != null) {
            formular[0].zusatzKnopfRechtsSetzen(importKnopf());
        }
        mitte.getChildren().addAll(titelZeile(semesterName(semester)), formular[0],
                tabelle, InfoHinweis.tippZeile(de.studienplaner.service.KlausurTerminText.TABELLE_TIPP), verschiebenFormular);
    }

    /**
     * Legt Termin, Versuch und Datum auf die Breite ihres längsten Inhalts (mindestens die feste Breite der Spalte): kein "…". "Bereich" ist die einzige
     * wachsende Spalte (Nachbesserung 6): Sie wünscht sich den längsten Chip, bekommt aber nur den freien Platz, damit bei 1280 × 820 alle Spalten sichtbar
     * bleiben; ein zu langer Bereich wird gekürzt, der Tooltip des Chips zeigt ihn ganz.
     */
    private static void spaltenAnInhaltLegen(TableView<PlanerZeile> tabelle) {
        List<PlanerZeile> zeilen = tabelle.getItems();
        for (TableColumn<PlanerZeile, ?> spalte : tabelle.getColumns()) {
            String kopf = String.valueOf(spalte.getText());
            double noetig = COL_BEREICH.equals(kopf) ? zeilen.stream().map(PlanerZeile::bereichName).filter(n -> n != null && !n.isBlank()).distinct()
                        .mapToDouble(BereichsChip::breite).max().orElse(0) + 14 // 6 px Innenabstand links und rechts plus 2 px Luft
                    : COL_TERMIN.equals(kopf) ? zeilen.stream().mapToDouble(z -> Formularbausteine.zellenBreite(Formularbausteine.terminText(z.terminNr()), false)).max().orElse(0)
                    : COL_VERSUCH.equals(kopf) ? zeilen.stream().mapToDouble(z -> Formularbausteine.zellenBreite(String.valueOf(z.versuchText()),
                        z.warnstufe() != de.studienplaner.service.Warnstufe.KEINE)).max().orElse(0)
                    : COL_DATUM.equals(kopf) ? zeilen.stream().mapToDouble(z -> Formularbausteine.zellenBreite(z.datum() == null ? "–" : Datumsformat.datum(z.datum()), false)).max().orElse(0)
                    : 0;
            if (COL_BEREICH.equals(spalte.getText())) {
                // die einzige wachsende Spalte: sie möchte den längsten Chip zeigen, nimmt aber nur den freien Platz; ein langer Name bricht im Chip um
                // (nie "…"), deshalb ist sie mindestens so breit wie das längste Wort
                double wort = zeilen.stream().map(PlanerZeile::bereichName).filter(n -> n != null && !n.isBlank()).distinct()
                        .mapToDouble(BereichsChip::wortBreite).max().orElse(0) + 14;
                spalte.setMinWidth(Math.max(spalte.getMinWidth(), wort));
                spalte.setPrefWidth(Math.max(spalte.getMinWidth(), noetig));
            } else if (noetig > 0) {
                // genau der Inhalt, mindestens der Kopf (Nachbesserung 6: kein Platz für feste Reserven, damit alle Spalten sichtbar bleiben)
                double breite = Math.max(noetig, Formularbausteine.zellenBreite(String.valueOf(spalte.getText()), true));
                spalte.setMinWidth(breite);
                spalte.setPrefWidth(breite);
                spalte.setMaxWidth(breite);
            }
        }
    }

    /** Liefert je Semester die Lernpläne der Module (Modul-ID → Plan-Name) für die Spalte "Lernplan". */
    void lernplanNamenSetzen(java.util.function.IntFunction<Map<Long, String>> namen) {
        this.lernplanNamen = namen;
    }

    private final HBox obereZeile = new HBox(8);
    private Button zurueckKnopf;

    /** Oben der Knopf "Zurück zum Lern-Planer" (nur nach dem Link aus dem Lernplan); der Rückweg ist der Lernplan mit seinem Stand. */
    void zurueckZumLernplanerSetzen(Runnable zurueck) {
        lernplanRueckweg = zurueck;
        zurueckKnopf = new Button(de.studienplaner.service.LernplanText.ZURUECK_ZUM_LERNPLANER);
        zurueckKnopf.setOnAction(event -> {
            if (verlassenErlaubt()) {
                zurueck.run();
            }
        });
        obereZeile.getChildren().add(0, zurueckKnopf);
        obenZeigen();
    }

    private Runnable abbrechenRueckweg;
    /** Der Rückweg zum Lern-Planer (nur nach dem Einstieg von dort); er bleibt auch nach dem Speichern. */
    private Runnable lernplanRueckweg;

    /**
     * Der Weg zurück, den Sprache.t("Abbrechen", "Cancel") im Formular "Versuch einplanen" geht (der Ort, von dem man kam); nach dem ersten Speichern oder Abbrechen entfällt er,
     * außer beim Einstieg aus dem Lern-Planer: Dann heißt der Knopf nach dem Speichern "Zurück zum Lern-Planer" und führt dorthin.
     */
    void abbrechenRueckwegSetzen(Runnable zurueck) {
        this.abbrechenRueckweg = zurueck;
    }

    /** Der Kontext eines Links (Rückweg, Versuch zum Bearbeiten oder vorgewähltes Modul); das Semester kam schon über den Konstruktor. */
    void einstiegAnwenden(PlanerEinstieg e) {
        if (e.zurueck() != null) {
            if (e.zurueckKnopf()) {
                zurueckZumLernplanerSetzen(e.zurueck());
            }
            abbrechenRueckwegSetzen(e.zurueck());
        }
        if (e.versuchId() != null) {
            versuchBearbeiten(e.versuchId());
            if (e.zurueckKnopf()) { // aus dem Lern-Planer: fehlt das Datum, ist das Feld markiert, mit Blase
                datumFehltZeigen(de.studienplaner.service.LernplanText.TERMIN_DATUM_FEHLT);
            }
        } else if (e.modulId() != null) {
            modulVorwaehlen(e.modulId());
        }
    }

    /** Wählt das Modul im Formular "Versuch einplanen" vor (Semester wie beim Öffnen gewählt); die Vorwahl zählt nicht als Änderung. */
    void modulVorwaehlen(long modulId) {
        if (aktuellesFormular != null && !aktuellesFormular.modulVorwaehlen(modulId) && semesterTabelle != null) {
            // Runde 15: nicht mehr einplanbar (zum Beispiel alle Versuche verbraucht): sein letzter Versuch im Semester öffnet zum Bearbeiten
            semesterTabelle.getItems().stream().filter(z -> Long.valueOf(modulId).equals(z.modulId())).reduce((a, b) -> b)
                    .ifPresent(z -> versuchBearbeiten(z.versuchId()));
        }
    }

    private TableView<PlanerZeile> semesterTabelle;

    /**
     * Öffnet das Formular "Versuch bearbeiten · Modul" für diesen Versuch, genau als hätte man ihn in der Tabelle zum Bearbeiten angeklickt (Zeile gewählt);
     * Sprache.t("Abbrechen", "Cancel") führt danach über den Rückweg zum Ausgangsort. Gibt es den Versuch im gezeigten Semester nicht, bleibt alles leer.
     */
    void versuchBearbeiten(long versuchId) {
        if (semesterTabelle == null || aktuellesBearbeiten == null) {
            return;
        }
        semesterTabelle.getItems().stream().filter(z -> z.versuchId() != null && z.versuchId() == versuchId).findFirst().ifPresent(z -> {
            aktuellesBearbeiten.accept(versuchId);
            semesterTabelle.getSelectionModel().select(z);
            semesterTabelle.scrollTo(z);
        });
    }

    /** Aus dem Lern-Planer mit einem Versuch ohne Datum: das Feld "Datum" ist markiert, mit Blase {@code text} (nach dem Anzeigen). */
    void datumFehltZeigen(String text) {
        if (aktuellesFormular != null) {
            aktuellesFormular.datumFehltZeigen(text);
        }
    }

    private Runnable importOeffner;

    /** Der Knopf "Klausur-Termin-Import" steht ganz rechts in der Knopfzeile des Formulars (neben Einplanen und Abbrechen). */
    void importOeffnerSetzen(Runnable oeffnen) {
        this.importOeffner = oeffnen;
        if (aktuellesFormular != null) { // Die Seite steht schon (Aufbau im Konstruktor): der Knopf kommt nachträglich hinein
            aktuellesFormular.zusatzKnopfRechtsSetzen(importKnopf());
        }
    }

    /** Die Titelzeile der Mitte: nur der Titel (der Import-Knopf steht in der Knopfzeile des Formulars). */
    private javafx.scene.Node titelZeile(String titel) {
        return ueberschrift(titel);
    }

    /** Der Knopf mit dem Hinweis als Tooltip (kein Text-Link daneben). */
    private Button importKnopf() {
        Button knopf = new Button(de.studienplaner.service.KlausurTerminText.KNOPF);
        knopf.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.KlausurTerminText.KNOPF_TIPP));
        knopf.setOnAction(event -> importOeffner.run());
        return knopf;
    }

    private void obenZeigen() {
        obereZeile.setPadding(new Insets(8, 8, 0, 8));
        setTop(obereZeile);
    }

    javafx.scene.Node zurueckZeileFuerTest() {
        return getTop();
    }

    VersuchFormular formularFuerTest() {
        return aktuellesFormular;
    }

    int gewaehltesSemesterFuerTest() {
        return gewaehltesSemester;
    }

    /**
     * Darf die Mitte neu gebaut werden (anderer Knoten, anderes aktuelles Semester, Löschen, Verschieben)? Ein offenes
     * Formular "Versuch einplanen" mit Eingaben fragt "Änderungen speichern?"; Verwerfen setzt es zurück.
     */
    private boolean mitteVerlassenOk() {
        if (aktuellesFormular == null || getCenter() != mitte) {
            return true;
        }
        return FormularAuswahl.pruefen(aktuellesFormular::hatAenderungen, aktuellesFormular::speichern,
                formularZuruecksetzen).weiter();
    }

    /** Seitenwechsel und Fenster schließen: die Versuchsseite in der Mitte oder das Formular der Semestertabelle fragt. */
    @Override
    public boolean verlassenErlaubt() {
        if (getCenter() instanceof VersuchAnsicht versuche) {
            return versuche.verlassenErlaubt();
        }
        return mitteVerlassenOk();
    }

    /** Zuletzt gebaute Semestertabelle: lädt einen Versuch ins Formular (für "Speichern, dann weiter laden"). */
    private java.util.function.Consumer<Long> aktuellesBearbeiten;
    private java.util.function.IntFunction<Map<Long, String>> lernplanNamen = nr -> Map.of();

    /**
     * Stil einer Zeile der Semestertabelle (Hintergrundebenen, nichts verschiebt sich): Warnung hell orange;
     * bearbeitete Zeile mit 2 px Rahmen in Bernstein (#F9A825) und hellgelbem Grund (#FFF8E1), ist sie auch
     * ausgewählt, bleibt der Rahmen bernsteinfarben und der Grund hellblau (#BBDEFB).
     */
    static String zeilenStil(TableRow<PlanerZeile> zeile, BearbeitenZustand<Long> zustand) {
        PlanerZeile z = zeile.getItem();
        if (zeile.isEmpty() || z == null) {
            return "";
        }
        String bearbeitet = Formularbausteine.bearbeiteteZeileStil(zustand.bearbeitetWird(z.versuchId()),
                zeile.isSelected());
        if (bearbeitet != null) {
            return bearbeitet;
        }
        return !z.warnungen().isEmpty() && !zeile.isSelected() ? Formularbausteine.WARN_ZEILE : "";
    }

    /** Spalte "Versuch" der Semestertabelle: Text vom Service, beim letzten möglichen Versuch orange. */
    private static TableColumn<PlanerZeile, PlanerZeile> planerVersuchSpalte() {
        TableColumn<PlanerZeile, PlanerZeile> spalte = spalte(COL_VERSUCH, z -> z);

        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(PlanerZeile z, boolean leer) {
                super.updateItem(z, leer);
                setText(leer || z == null ? null : z.versuchText());
                boolean letzter = !leer && z != null && z.warnstufe() == Warnstufe.LETZTER_VERSUCH;
                setStyle(letzter ? "-fx-text-fill: -token-hinweis; -fx-font-weight: bold;" : "");
                setTooltip(letzter ? TooltipFabrik.geteilt(Sprache.t("Letzter möglicher Versuch", "Last possible attempt")) : null);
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
                Symbole.BEARBEITEN, Sprache.t("Versuchsseite öffnen", "Open attempts page"), Formularbausteine.SYMBOL_GRAU, this::versucheOeffnen))));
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

    // ---------- Verschieben und Rausnehmen ----------

    /** Füllt das kleine Formular unter der Tabelle für dieses Modul und zeigt es. */
    private void verschiebenZeigen(VBox formular, PlanerZeile modul, int vonSemester) {
        ComboBox<Integer> ziel = new ComboBox<>();
        ziel.getStyleClass().add("semester-auswahl");
        ziel.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer semester) {
                return semester == null ? "" : KlausurGruppen.mitAktuellMarke(semesterName(semester), semester == studiengang.getAktuellesSemester());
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
        auswahlFuellen(ziel, semester, Sprache.t("Semester auswählen", "Choose semester"), Sprache.t("kein passendes freies Semester", "no suitable free semester"));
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

        Button verschieben = new Button(AnsichtText.VERSCHIEBEN);
        verschieben.getStyleClass().add("hauptknopf");
        // Fehlerkonzept: Ohne Zielsemester ist der Knopf grau und das Feld rot; der Klick zeigt die Blase.
        Formularbausteine.GrundKnopf verschiebenKnopf = new Formularbausteine.GrundKnopf(verschieben);
        java.util.function.Supplier<List<Sprechblase.Ziel>> verschiebenFehler = () -> Pflichtfelder.ziele(
                Pflichtfelder.Pflichtfeld.auswahl(Sprache.t("ein Semester", "a semester"), ziel.getValue() != null, ziel));
        verschieben.setOnAction(event -> {
            if (!FehlerKonzept.zeigen(verschiebenFehler.get(), verschiebenKnopf)) {
                verschieben(modul, vonSemester, ziel.getValue(), termin.getValue() == null ? 1 : termin.getValue(), verschiebenKnopf);
            }
        });
        Runnable verschiebenFreigabe = () -> FehlerKonzept.anwenden(List.of(ziel), verschiebenFehler.get(), verschiebenKnopf);
        ziel.valueProperty().addListener((eigenschaft, vorher, jetzt) -> verschiebenFreigabe.run());
        verschiebenFreigabe.run();
        Button abbrechen = new Button(FensterText.ABBRECHEN);
        abbrechen.setOnAction(event -> sichtbar(formular, false));

        formular.getChildren().setAll(Formularbausteine.beschriftung("'" + modul.name() + "' verschieben nach:"),
                new HBox(10, ziel, termin, verschiebenKnopf, abbrechen));
        sichtbar(formular, true);
        meldung.setText("");
    }

    /** R5: verschiebt genau den Versuch aus "vonSemester"; ein belegtes Ziel lehnt der Service ab. */
    private void verschieben(PlanerZeile modul, int vonSemester, Integer zielSemester, int terminNr, javafx.scene.Node knopf) {
        if (!mitteVerlassenOk()) {
            return;
        }
        try {
            modulService.planungVerschieben(modul.modulId(), vonSemester, zielSemester, terminNr);
            neuLaden();
            zeigeMeldung("'" + modul.name() + "': Versuch auf " + semesterName(zielSemester)
                            + Formularbausteine.terminZusatz(terminNr) + Sprache.t(" verschoben.", " moved."),
                    Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            FehlerKonzept.amKnopf(fehler.getMessage(), knopf);
        }
    }

    /**
     * ✕: entfernt den Versuch dieser Zeile nach Rückfrage (Standard Sprache.t("Abbrechen", "Cancel")).
     * Eingeplant: rausnehmen (ausplanen, R5). Mit Ergebnis: Versuch löschen (versuchLoeschen),
     * die Rückfrage sagt "Das Ergebnis geht verloren." Danach alles neu laden.
     */
    private void entfernen(PlanerZeile zeile, int semester) {
        boolean eingeplant = zeile.eingeplant();
        boolean ja = eingeplant
                ? Formularbausteine.bestaetigen(de.studienplaner.service.RueckfrageText.versuchRausnehmen(zeile.name(), semesterName(semester)),
                        Sprache.t("Rausnehmen", "Take out"), Sprache.t("Abbrechen", "Cancel"), true)
                : Formularbausteine.loeschen(VersuchLoeschenText.frage(true));
        if (!ja) {
            return;
        }
        // Die Seite baut sich danach neu auf: Ein offenes Formular mit Eingaben fragt vorher.
        if (!mitteVerlassenOk()) {
            return;
        }
        try {
            // Genau dieser Versuch (bei zwei Terminen im Semester nicht der andere): wirkt wie Rausnehmen.
            LoeschSchutz.ausfuehren(() -> modulService.versuchLoeschen(zeile.versuchId()));
            neuLaden();
            zeigeMeldung("'" + zeile.name() + "': Versuch für " + semesterName(semester)
                    + (eingeplant ? Sprache.t(" ausgeplant.", " unscheduled.") : Sprache.t(" gelöscht.", " deleted.")), Color.GREEN);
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
                "Zurück zum Klausur-Planer", this::neuLaden, null, versuchId,
                this::nachAenderungAktualisieren);
        // Die Mitte hat schon ihren Rand; ohne zweiten Rand passt die Versuchstabelle in die Mitte.
        versuche.setPadding(Insets.EMPTY);
        versuche.setMinWidth(480);
        setCenter(versuche);
    }

    // ---------- Kleine Helfer ----------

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
