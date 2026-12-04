package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.FehlerText;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulAnzeige;
import de.studienplaner.service.ModulDetail;
import de.studienplaner.service.ModulEingabe;
import de.studienplaner.service.ModulFeldText;
import de.studienplaner.service.ModulInfo;
import de.studienplaner.service.ModulPlausibilitaet;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.VoraussetzungText;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Map;
import java.util.List;

import static de.studienplaner.ui.Formularbausteine.notenfeldEinrichten;
import static de.studienplaner.ui.Formularbausteine.aktionsSpalte;
import static de.studienplaner.ui.Formularbausteine.auswahlFuellen;
import static de.studienplaner.ui.Formularbausteine.formularKnoepfe;
import static de.studienplaner.ui.Formularbausteine.nurSichtbarWenn;
import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;
import static de.studienplaner.ui.Formularbausteine.versuchSpalte;
import static de.studienplaner.ui.Formularbausteine.zahl;
import static de.studienplaner.ui.Formularbausteine.zahlenSpalte;
import static de.studienplaner.ui.Formularbausteine.zahlSetzen;
import static de.studienplaner.ui.Formularbausteine.zahlenFeld;
import static de.studienplaner.ui.Formularbausteine.optionalesZahlenfeld;

/**
 * Module eines Profils: Tabelle aller Module (mit ✎ Bearbeiten und ✕ Löschen) und ein
 * Formular für ein neues oder ein bestehendes Modul. Ein Doppelklick auf eine Zeile öffnet
 * die Versuchsseite des Moduls (VersuchAnsicht) an Stelle der Tabelle.
 * <p>
 * Die Ansicht spricht nur mit ModulService und ModulbereichService. Sie bekommt fertige
 * ModulZeilen und liest vom Studiengang nur einfache Felder (Id, Semesterlage), kein LAZY.
 * Das Formular erscheint erst nach "Neues Modul", und zwar statt der Tabelle.
 */
public class ModulAnsicht extends VBox implements Verlassbar {

    private final ModulService modulService;
    private final KlausurService klausurService;
    private final ModulbereichService modulbereichService;
    private final StatistikService statistikService;
    private final Studiengang studiengang;

    // --- Tabellenbereich ---
    private final TableView<ModulZeile> tabelle = new TableView<>();
    // Tabelle und rechtes Feld nebeneinander; die Versuchsseite ersetzt beide.
    private HBox inhalt;
    private final RechtspanelSteuerung<ModulZeile> steuerung;
    // Öffnet das Fenster "Materialplan" des gewählten Moduls (null, solange es niemand setzt, zum Beispiel in Tests); gelesen wird beim Zeichnen des Panels.
    private java.util.function.Consumer<ModulZeile> materialOeffner;
    // Anzeigename je Modul-Id (Kürzel, sonst Name); wird bei jedem Neuladen der Tabelle frisch geholt.
    private Map<Long, String> kuerzelNamen = Map.of();

    // --- Formular ---
    private final VBox formular;
    private final TrackerFormular panelFormular = new TrackerFormular() {
        @Override
        public javafx.scene.Node knoten() {
            return formular;
        }

        @Override
        public boolean hatAenderungen() {
            return ModulAnsicht.this.hatAenderungen();
        }

        @Override
        public boolean speichern() {
            return speichernOk();
        }
    };
    private final TextField name = new TextField();
    private final TextField cp = zahlenFeld(6);
    // Das Regelsemester gibt es im Modell weiter, die UI blendet es vorerst aus (immer null).
    private final ComboBox<BereichAuswahl> bereich = new ComboBox<>();
    private final TextField kuerzel = new TextField();
    // Wintersemester, Sommersemester, Jedes Semester, Unbekannt (Standard): nie leer.
    private final ComboBox<Semesterlage> angeboten = new ComboBox<>();
    // Die Marke "Vorschlag" steht neben dem Dropdown, solange die Herkunft VORSCHLAG ist und der Nutzer nichts ändert.
    private final Label angebotenMarke = HerkunftMarke.vorschlag(Herkunft.VORSCHLAG);
    // Einklappbarer Bereich mit allen weiteren Angaben (standardmäßig zu).
    private final TitledPane weitere = new TitledPane();
    private final TextArea studienleistung = new TextArea();
    private final ComboBox<Wahl<Pruefungsform>> pruefungsform = new ComboBox<>();
    private final TextField pruefungsformText = new TextField();
    private VBox pruefungsformTextBox;
    private final TextField pruefungsdauer = optionalesZahlenfeld();
    private final ComboBox<Wahl<Boolean>> muendlich = new ComboBox<>();
    private final TextField benotung = new TextField();
    private final TextField uebungsCp = dezimalFeld();
    private final TextField praesenz = dezimalFeld();
    private final Label praesenzStunden = new Label();
    private final TextField selbststudium = optionalesZahlenfeld();
    private final TextField lernaufwand = optionalesZahlenfeld();
    private final ComboBox<Wertung> wertung = WertungAuswahl.erstellen(true);
    // Verbindliche Voraussetzungen (eigener einklappbarer Abschnitt); den Kreis-Hinweis fragt der Service.
    private final VoraussetzungenFelder voraussetzungen = new VoraussetzungenFelder(this::freigabeAktualisieren,
            gruppen -> ModulAnsicht.this.modulService.voraussetzungsKreis(ModulAnsicht.this.studiengang.getId(),
                    ModulAnsicht.this.bearbeitet == null ? null : ModulAnsicht.this.bearbeitet.id(), gruppen));
    private final SchalterZelle nachgetragen = new SchalterZelle(Sprache.t("Bereits bestanden / anerkannt (nachgetragen)", "Already passed / recognised (added later)"));
    private final TextField note = new TextField();
    // Optionaler Kommentar am BESTANDEN-Versuch, nur bei "nachgetragen".
    private final TextArea kommentar = new TextArea();
    private final Label zaehler = new Label();
    // Überschrift wechselt zwischen "Neues Modul" und "Modul bearbeiten".
    private final Label formularUeberschrift = ueberschrift("");
    // Die Zeile, die gerade bearbeitet wird; null = Modus "Neu".
    // Aus ihr kommen beim Speichern die Werte, die das Formular nicht zeigt
    // (Regelsemester, "nachgetragen").
    private ModulZeile bearbeitet;
    // Platz für die Knopfzeile; setzeModus() baut sie je nach Modus neu (mit/ohne Löschen).
    private final VBox knopfBereich = new VBox();

    // Die gerade offene Versuchsseite (Doppelklick auf ein Modul); null = keine.
    private VersuchAnsicht offeneVersuche;
    // true, wenn das Bearbeiten-Formular von der Versuchsseite aus geöffnet wurde.
    private boolean zurueckZuVersuchen;


    public ModulAnsicht(ModulService modulService, KlausurService klausurService,
                        ModulbereichService modulbereichService, StatistikService statistikService, Studiengang studiengang) {
        this.modulService = modulService;
        this.klausurService = klausurService;
        this.modulbereichService = modulbereichService;
        this.statistikService = statistikService;
        this.studiengang = studiengang;

        tabelleEinrichten();
        // Rechts: Statistik des gewählten Moduls (ohne Auswahl die Übersicht); "hinzufügen" und ✎ zeigen das Formular.
        steuerung = new RechtspanelSteuerung<>(tabelle, ModulZeile::id,
                () -> PanelInhalte.modulUebersicht(statistikService.modulUebersichtVon(studiengang.getId()), this::neuesModul),
                z -> PanelInhalte.modul(z, modulService.detail(z.id()), studiengang, this::neuesModul,
                        () -> versucheOeffnen(z), materialOeffner == null ? null : () -> materialOeffner.accept(z),
                        planerOeffner == null ? null : () -> planerOeffner.accept(z), notenbedarf.apply(z.id()).orElse(null),
                        notizOeffner == null ? 0 : notizAnzahl.apply(z.id()), notizOeffner == null ? null : () -> notizOeffner.accept(z)));
        steuerung.beiAuswahlBearbeiten(this::modulBearbeiten); // Runde 13c: Master-Detail
        formular = formularBauen();
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        HBox.setHgrow(tabelle, Priority.ALWAYS);
        inhalt = new HBox(10, tabelle, steuerung.rechts());
        VBox.setVgrow(inhalt, Priority.ALWAYS);

        setSpacing(10);
        setPadding(new Insets(15));
        // Runde 13 (P4): Filter „Nur dieses Semester“ rechts im Kopf (wie in der Klausurübersicht); welche Module passen, sagt der Service.
        nurDiesesSemester.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> tabelleAktualisieren());
        Tooltip.install(nurDiesesSemester, TooltipFabrik.geteilt(de.studienplaner.service.SemesterBoxText.FILTER_TIPP));
        javafx.scene.layout.Region abstand = new javafx.scene.layout.Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox kopf = new HBox(10, ueberschrift(Sprache.t("Module", "Modules")), abstand, nurDiesesSemester);
        kopf.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        getChildren().addAll(kopf, inhalt);
        Formularbausteine.auswahlBeiLeerklickLoeschen(this, tabelle);

        tabelleAktualisieren();
    }

    // ---------- Tabelle ----------

    /**
     * Spalte "Note": Der Wert ist die Zahl aus ModulZeile.note (null, solange nicht bestanden, und bei B).
     * Weil die Spalte Zahlen enthält, sortiert JavaFX nach Zahl (1,3 vor 2,0), nicht nach Text.
     * Die Zelle formatiert nur (Notenformat: Komma, eine Stelle); leere Note = leere Zelle.
     */
    private static TableColumn<ModulZeile, Double> noteSpalte() {
        TableColumn<ModulZeile, Double> spalte = spalte(Sprache.t("Note", "Grade"), ModulZeile::note);
        spalte.setStyle("-fx-alignment: CENTER-RIGHT;");
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(Double note, boolean leer) {
                super.updateItem(note, leer);
                // Ob bestanden ist, steht in der ModulZeile der Zeile (Status vom Service), nicht in der Note:
                // bestanden ohne Note zeigt "B". Sortiert wird weiter nach der Zahl (B wie eine leere Zelle).
                ModulZeile zeile = leer ? null : getTableRow().getItem();
                setText(zeile == null ? null
                        : Formularbausteine.leerAlsStrich(
                                Notenformat.anzeige(zeile.status() == ModulStatus.BESTANDEN, note)));
            }
        });
        return spalte;
    }

    private void tabelleEinrichten() {
        // Nur Werte aus ModulZeile: Der Service hat alles schon in seiner Transaktion gelesen.
        // Das Kürzel (eigenes oder berechnet) statt des langen Namens; der Tooltip nennt den vollen Namen, sortiert wird nach dem Namen.
        TableColumn<ModulZeile, ModulAnzeige> modulSpalte = ModulZelle.spalte(Sprache.t("Modul", "Module"),z -> ModulAnzeige.von(z.name(), kuerzelNamen.get(z.id())));
        modulSpalte.setSortable(true);
        modulSpalte.setComparator(Comparator.comparing(ModulAnzeige::name, String.CASE_INSENSITIVE_ORDER));
        tabelle.getColumns().add(modulSpalte);
        TableColumn<ModulZeile, Integer> cpSpalte = zahlenSpalte(Leistungseinheit.name(), ModulZeile::creditPoints);
        tabelle.getColumns().add(cpSpalte);
        bereichSpalte = BereichsChip.spalte(Sprache.t("Bereich", "Area"),ModulZeile::bereichName, ModulZeile::bereichFarbe);
        tabelle.getColumns().add(bereichSpalte);
        angebotenSpalte = spalte(Sprache.t("Angeboten", "Offered"),ModulAnsicht::angebotenText);
        tabelle.getColumns().add(angebotenSpalte);
        statusSpalte = spalte(Sprache.t("Status", "Status"), ModulAnsicht::statusText);
        tabelle.getColumns().add(statusSpalte);
        TableColumn<ModulZeile, Double> noteSpalte = noteSpalte();
        tabelle.getColumns().add(noteSpalte);
        // Versuch mit Warnfarbe (orange = letzter Versuch, rot = aufgebraucht).
        versuchSpalte = versuchSpalte();
        tabelle.getColumns().add(versuchSpalte);
        semesterSpalte = semesterSpalte();
        tabelle.getColumns().add(semesterSpalte);
        TableColumn<ModulZeile, String> kommentarSpalte = spalte(Sprache.t("Kommentar", "Comment"), ModulAnsicht::kommentarText);
        // Nur ein Haken: mittig, obwohl die Spalte "Kommentar" heißt.
        kommentarSpalte.getProperties().put("ausrichtung", "mitte");
        tabelle.getColumns().add(kommentarSpalte);
        // Ganz rechts: ✎ öffnet das Formular im Bearbeiten-Modus, ✕ löscht nach Rückfrage.
        tabelle.getColumns().add(aktionsSpalte(this::modulBearbeiten, this::modulLoeschen));

        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.spaltenBreiten(tabelle);
        // Bei 1280 x 820 ist nur "Modul" (zeigt das Kürzel) beweglich; alle anderen Spalten haben genau die Breite ihres Kopfes oder Inhalts
        // (Bereich, Angeboten, Status, Versuch und Semester nach dem Inhalt, siehe spaltenAnInhaltLegen), nehmen nie mehr Platz und zeigen nie "…".
        modulSpalte.setMinWidth(MODUL_MIN);
        modulSpalte.setPrefWidth(MODUL_PREF);
        modulSpalte.setMaxWidth(Double.MAX_VALUE);
        festeBreite(cpSpalte, CP_MIN);
        festeBreite(noteSpalte, NOTE_MIN);
        festeBreite(kommentarSpalte, KOMMENTAR_MIN); // der Kopf "Kommentar"; der Inhalt ist nur ein Haken
        spaltenAnInhaltLegen(List.of());
        tabelle.setPlaceholder(new Label(KEINE_MODULE));

        // Doppelklick auf eine Zeile bearbeitet das Modul im rechten Feld (wie ✎); die Versuchsseite öffnet der Link im Panel.
        tabelle.setRowFactory(t -> {
            TableRow<ModulZeile> zeile = new TableRow<>();
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    modulBearbeiten(zeile.getItem());
                }
            });
            return zeile;
        });
    }

    /** Ersetzt Tabelle und Formular durch die Versuchsseite des Moduls. */
    /** Setzt den Öffner für "Versuch planen ›": der Klausur-Planer mit diesem Modul und dem passenden Semester; "Abbrechen" führt hierher zurück. */
    void planerOeffnerSetzen(java.util.function.Consumer<ModulZeile> oeffner) {
        this.planerOeffner = oeffner;
        steuerung.anzeigen();
    }

    private java.util.function.Consumer<ModulZeile> planerOeffner;

    /** Runde 15: „Notizen (n) ›“ im Modul-Panel; {@code anzahl} liefert n je Modul-Nummer, {@code oeffner} zeigt die Notizen dieses Moduls. */
    void notizenOeffnerSetzen(java.util.function.Function<Long, Integer> anzahl, java.util.function.Consumer<ModulZeile> oeffner) {
        this.notizAnzahl = anzahl;
        this.notizOeffner = oeffner;
        steuerung.anzeigen();
    }

    private java.util.function.Function<Long, Integer> notizAnzahl = id -> 0;
    private java.util.function.Consumer<ModulZeile> notizOeffner;

    /** Runde 14 (B8): Notenbedarf je Modul aus der Prognose (Modul-Nummer → Satz); ohne Setter keiner. */
    private java.util.function.Function<Long, java.util.Optional<String>> notenbedarf = id -> java.util.Optional.empty();

    void notenbedarfSetzen(java.util.function.Function<Long, java.util.Optional<String>> quelle) {
        this.notenbedarf = quelle;
        steuerung.anzeigen();
    }

    /** Setzt den Öffner für den Link "Materialplan ›" im Modul-Panel. */
    void materialplanOeffnerSetzen(java.util.function.Consumer<ModulZeile> oeffner) {
        this.materialOeffner = oeffner;
        steuerung.anzeigen();
    }

    /** Öffnet die Versuchsseite des Moduls mit dieser Nummer (Link "Versuch planen ›"); gibt es das Modul nicht, bleibt die Tabelle. */
    void versucheFuerModulOeffnen(long modulId) {
        modulService.modulListe(studiengang.getId()).stream().filter(z -> z.id() == modulId).findFirst().ifPresent(this::versucheOeffnen);
    }

    private void versucheOeffnen(ModulZeile zeile) {
        // Methodenverweise: versucheSchliessen läuft bei "Zurück zu den Modulen",
        // modulAusVersuchenBearbeiten beim Knopf "Modul bearbeiten" auf der Versuchsseite.
        offeneVersuche = new VersuchAnsicht(modulService, klausurService, studiengang, zeile, Sprache.t("Zurück zu den Modulen", "Back to modules"),
                this::versucheSchliessen, this::modulAusVersuchenBearbeiten);
        sichtbar(inhalt, false);
        getChildren().add(offeneVersuche);
    }

    /**
     * Knopf "Modul bearbeiten" auf der Versuchsseite: dasselbe Formular wie ✎ in der Tabelle.
     * Danach (Speichern oder Abbrechen) geht es zurück zur Versuchsseite, nicht zur Tabelle.
     */
    private void modulAusVersuchenBearbeiten(ModulZeile zeile) {
        getChildren().remove(offeneVersuche);
        offeneVersuche = null;
        sichtbar(inhalt, true);
        zurueckZuVersuchen = true;
        modulBearbeiten(zeile);
    }

    /** Entfernt die Versuchsseite und zeigt die Tabelle mit frischen Daten. */
    private void versucheSchliessen() {
        getChildren().remove(offeneVersuche);
        offeneVersuche = null;
        // Neu laden: Status, Versuch und Kommentar-✓ können sich geändert haben.
        tabelleAktualisieren();
        sichtbar(inhalt, true);
    }

    private void tabelleAktualisieren() {
        kuerzelNamen = modulService.anzeigeNamen(studiengang.getId()); // vor dem Laden: die Zellen lesen es beim Zeichnen
        List<ModulZeile> alle = modulService.modulListe(studiengang.getId());
        // Runde 13 (P4): gefiltert nur, wenn der Schalter an ist; „Alle Semester“ in der Spalte Semester rechnet weiter mit allen Modulen
        List<ModulZeile> zeilen = nurDiesesSemester.isSelected() ? modulService.modulListe(studiengang.getId(), true) : alle;
        letztesSemester = de.studienplaner.service.SemesterListeText.letztes(studiengang.getRegelstudienzeit(), studiengang.getAktuellesSemester(), alle);
        tabelle.setPlaceholder(new Label(nurDiesesSemester.isSelected() ? de.studienplaner.service.SemesterBoxText.FILTER_LEER : KEINE_MODULE));
        spaltenAnInhaltLegen(zeilen);
        steuerung.laden(zeilen);
    }

    private static final String KEINE_MODULE = Sprache.t("Noch keine Module angelegt. Klicke rechts auf 'Modul hinzufügen'.",
            "No modules created yet. Click 'Add module' on the right.");
    // Runde 13 (P4): Filter „Nur dieses Semester“ (Module mit Versuch im aktuellen Semester)
    private final SchalterZelle nurDiesesSemester = new SchalterZelle(de.studienplaner.service.SemesterBoxText.FILTER);

    // Breiten der festen Spalten (Köpfe vollständig, gemessen bei 1280 x 820); "Modul" ist die einzige bewegliche Spalte.
    private static final double MODUL_MIN = 64;
    private static final double MODUL_PREF = 120;
    private static final double CP_MIN = 40;
    private static final double NOTE_MIN = 42;
    private static final double KOMMENTAR_MIN = 80;
    private static final double BEREICH_MIN = 72;
    private static final double ANGEBOTEN_MIN = 92;
    private static final double STATUS_MIN = 64;
    private static final double VERSUCH_MIN = 70;
    private static final double SEMESTER_MIN = 100;
    /** Innenabstand der Zelle um den Chip des Bereichs (6 px links und rechts, der Chip bringt seinen eigenen mit) plus 2 px Luft für die Zellenränder. */
    private static final double CHIP_LUFT = 14;

    /** Das letzte Semester des Studienverlaufs (für "Alle Semester" in der Spalte Semester). */
    private int letztesSemester;
    private TableColumn<ModulZeile, ?> bereichSpalte;
    private TableColumn<ModulZeile, ?> angebotenSpalte;
    private TableColumn<ModulZeile, ?> statusSpalte;
    private TableColumn<ModulZeile, ?> versuchSpalte;
    private TableColumn<ModulZeile, ?> semesterSpalte;

    private static void festeBreite(TableColumn<?, ?> spalte, double breite) {
        spalte.setMinWidth(breite);
        spalte.setPrefWidth(breite);
        spalte.setMaxWidth(breite);
    }

    /**
     * Legt Bereich, Angeboten, Status, Versuch und Semester auf die Breite ihres längsten Inhalts (mindestens die Breite des Kopfes): kein
     * "…", und weil jede dieser Spalten fest ist, wächst nur "Modul" mit dem Fenster.
     */
    private void spaltenAnInhaltLegen(List<ModulZeile> zeilen) {
        festeBreite(bereichSpalte, Math.max(BEREICH_MIN, zeilen.stream().map(ModulZeile::bereichName).filter(n -> n != null && !n.isBlank()).distinct()
                .mapToDouble(BereichsChip::breite).max().orElse(0) + CHIP_LUFT));
        festeBreite(angebotenSpalte, Math.max(ANGEBOTEN_MIN, zeilen.stream()
                .mapToDouble(z -> Formularbausteine.zellenBreite(angebotenText(z), false)).max().orElse(0)));
        festeBreite(statusSpalte, Math.max(STATUS_MIN, zeilen.stream()
                .mapToDouble(z -> Formularbausteine.zellenBreite(statusText(z), false)).max().orElse(0)));
        festeBreite(versuchSpalte, Math.max(VERSUCH_MIN, zeilen.stream().mapToDouble(z -> Formularbausteine.zellenBreite(z.versuchText(),
                z.warnstufe() != de.studienplaner.service.Warnstufe.KEINE)).max().orElse(0)));
        festeBreite(semesterSpalte, Math.max(SEMESTER_MIN, zeilen.stream()
                .mapToDouble(z -> Formularbausteine.zellenBreite(geplantText(z, false), false)).max().orElse(0)));
    }

    // Kleine Methoden für den Text der Spalten. "" statt null: Die Zelle bleibt einfach leer.

    private static String angebotenText(ModulZeile zeile) {
        return zeile.semesterTyp().getAnzeigename();
    }

    private static String statusText(ModulZeile zeile) {
        return zeile.status().getAnzeigename();
    }

    /**
     * Spalte "Semester": das erste Semester, in dem das Modul eingeplant ist, mit Halbjahr ("S3 WiSe 26/27"), bei mehreren " +n";
     * "–" wenn keines. Der Tooltip der Zelle nennt alle.
     * Die Überschrift ist ein Label als Grafik, weil nur ein Control einen Tooltip haben kann.
     */
    private TableColumn<ModulZeile, ModulZeile> semesterSpalte() {
        TableColumn<ModulZeile, ModulZeile> spalte = spalte("", zeile -> zeile);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(ModulZeile zeile, boolean leer) {
                super.updateItem(zeile, leer);
                if (leer || zeile == null) {
                    setText(null);
                    setTooltip(null);
                    return;
                }
                setText(geplantText(zeile, false));
                Formularbausteine.spalteWaechstMit(this, getText()); // mehrere Semester: nur diese Spalte wird breiter, nichts wird gekürzt
                setTooltip(zeile.geplanteSemester().isEmpty() ? null : TooltipFabrik.geteilt(geplantText(zeile, true)));
            }
        });
        // Sortieren nach dem frühesten eingeplanten Semester (nicht eingeplant zuletzt).
        spalte.setComparator(Comparator.comparing(
                (ModulZeile z) -> z.geplanteSemester().isEmpty() ? Integer.MAX_VALUE : z.geplanteSemester().get(0)));
        spalte.setGraphic(Formularbausteine.erklaert(new Label(AnsichtText.SEMESTER), Sprache.t("Semester, in denen das Modul eingeplant ist.", "Semesters in which the module is planned.")));
        spalte.getStyleClass().add("spalte-kopf-klein"); // Kopf zentriert und kleiner (CSS)
        spalte.setMinWidth(SEMESTER_MIN); // "S3 WiSe 26/27 +1"; nichts wird gekürzt
        return spalte;
    }

    /**
     * Die eingeplanten Semester als Text, "S3 WiSe 26/27, S4 SoSe 27"
     * (Kurz und lang gleich); "–" wenn nicht eingeplant. Das Halbjahr berechnet der Studiengang; braucht ihn, deshalb nicht static.
     */
    private String geplantText(ModulZeile zeile, boolean lang) {
        List<String> mitLage = zeile.geplanteSemester().stream().map(n -> Formularbausteine.semesterMitLage(studiengang, n)).toList();
        // Zelle: "S4 WiSe 26/27", bei mehreren "+n"; der Tooltip nennt alle (Texte aus SemesterListeText)
        return lang ? de.studienplaner.service.SemesterListeText.tooltip(mitLage)
                : de.studienplaner.service.SemesterListeText.zelle(mitLage, de.studienplaner.service.SemesterListeText.jedes(zeile.geplanteSemester(), letztesSemester));
    }

    private static String kommentarText(ModulZeile zeile) {
        return zeile.hatKommentar() ? Symbole.ERLEDIGT : "–";
    }

    // ---------- Formular ----------

    private VBox formularBauen() {
        name.setPromptText(Sprache.t("z. B. Mathematik 1", "e.g. Mathematics 1"));
        // Speichern bleibt gesperrt, bis die Pflichtfelder da sind (Pflichtfelder).
        name.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        cp.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren()); // auch für Übungs-CP gegen CP
        bereich.valueProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        // Hinweis "leer = unbenotet bestanden", Tooltip und genug Breite (gemeinsamer Baustein).
        notenfeldEinrichten(note);

        Formularbausteine.optional(kuerzel, ModulFeldText.TIPP_KUERZEL);
        angeboten.getItems().setAll(Semesterlage.values());
        angeboten.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Semesterlage lage) {
                return lage == null ? "" : lage.getAuswahlname();
            }

            @Override
            public Semesterlage fromString(String text) {
                return null;
            }
        });
        angeboten.setTooltip(TooltipFabrik.geteilt(ModulFeldText.TIPP_ANGEBOTEN));
        angeboten.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(angeboten, Priority.ALWAYS);
        sichtbar(angebotenMarke, false);
        // Ändert der Nutzer das Dropdown, ist es sein Wert: Die Marke "Vorschlag" verschwindet.
        angeboten.valueProperty().addListener((eigenschaft, vorher, jetzt) -> sichtbar(angebotenMarke, false));
        HBox angebotenZeile = new HBox(8, angeboten, angebotenMarke);
        angebotenZeile.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        weitereAngabenBauen();

        nachgetragen.setWrapText(true);
        Formularbausteine.optional(kommentar, Sprache.t("Zum Beispiel, woher das Modul anerkannt wurde.", "For example, where the module was recognised from."));
        kommentar.setPrefRowCount(3);
        kommentar.setWrapText(true);
        zaehler.setStyle("-fx-font-size: 11px;");
        // Zähler "x / 500" wie auf der Versuchsseite: ein Listener setzt den Text (kein bind).
        kommentar.textProperty().addListener((eigenschaft, vorher, jetzt) -> zaehlerAktualisieren());
        zaehlerAktualisieren();
        VBox kommentarBox = KalenderFormular.feld(Sprache.t("Kommentar", "Comment"),new VBox(2, kommentar, zaehler));
        VBox noteBox = KalenderFormular.feld(Sprache.t("Note", "Grade"), note);
        // Note und Kommentar stehen ganz unten: Ausgeblendet hinterlassen sie so keine Lücke.
        VBox raster = new VBox(8, KalenderFormular.feld(Sprache.t("Name", "Name"), name), KalenderFormular.feld(ModulFeldText.KUERZEL, kuerzel),
                KalenderFormular.feld(Leistungseinheit.name(), cp),
                KalenderFormular.feld(Sprache.t("Bereich", "Area"), bereich),
                KalenderFormular.feld(ModulFeldText.ANGEBOTEN, angebotenZeile),
                KalenderFormular.feld(Sprache.t("Wertung", "Weighting"), wertung), weitere, voraussetzungen.abschnitt(), nachgetragen, noteBox, kommentarBox);

        // Note und Kommentar nur bei "nachgetragen" sichtbar; beim Abhaken beide leeren.
        nurSichtbarWenn(nachgetragen.selectedProperty(), noteBox, kommentarBox);
        nachgetragen.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!jetzt) {
                note.clear();
                kommentar.clear();
            }
        });

        // Die Knopfzeile füllt setzeModus() (mit "Modul löschen" nur beim Bearbeiten).
        VBox formular = new VBox(10, formularUeberschrift, raster, knopfBereich);
        WertungsHilfeLink.untenAnhaengen(formular, true);
        return formular;
    }

    // ---------- Pflichtfelder und Änderungen ----------

    private final FormularZustand zustand = new FormularZustand();
    private Formularbausteine.GrundKnopf speichernKnopf;

    /**
     * Was fehlt oder unmöglich ist, in der Reihenfolge des Formulars (Feld und Satz für die Blase). Unmögliche Werte werden nicht gespeichert:
     * Das Feld hat den roten Rand, der Klick auf den grauen Knopf zeigt die Blase.
     */
    private List<Sprechblase.Ziel> fehler() {
        List<Sprechblase.Ziel> ziele = new java.util.ArrayList<>(Pflichtfelder.ziele(
                Pflichtfelder.Pflichtfeld.eingabe(Sprache.t("Name", "Name"), name.getText(), name),
                Pflichtfelder.Pflichtfeld.eingabe(Leistungseinheit.name(), cp.getText(), cp),
                Pflichtfelder.Pflichtfeld.auswahl(Sprache.t("einen Bereich", "an area"),bereich.getValue() != null, bereich)));
        if (bereich.getItems().isEmpty()) {
            ziele.replaceAll(ziel -> ziel.feld() == bereich ? new Sprechblase.Ziel(bereich, FehlerText.MODUL_KEIN_BEREICH) : ziel);
        }
        ziele.addAll(plausiFehler);
        ziele.addAll(voraussetzungen.fehlerZiele());
        return ziele;
    }

    private List<javafx.scene.Node> fehlerFelder() {
        List<javafx.scene.Node> felder = new java.util.ArrayList<>(List.of(name, cp, bereich));
        felder.addAll(plausiFelder.values());
        felder.add(voraussetzungen.schwelleFeld());
        return felder;
    }

    private void freigabeAktualisieren() {
        plausibilitaetZeigen();
        FehlerKonzept.anwenden(fehlerFelder(), fehler(), speichernKnopf);
    }

    // ---------- Plausibilität (ModulPlausibilitaet: unmöglich = Fehler am Feld, ungewöhnlich = Hinweis) ----------

    private final Map<ModulPlausibilitaet.Feld, Label> plausiTexte = new EnumMap<>(ModulPlausibilitaet.Feld.class);
    private final Map<ModulPlausibilitaet.Feld, TextField> plausiFelder = new EnumMap<>(ModulPlausibilitaet.Feld.class);
    // Die unmöglichen Werte (Feld und Satz für die Blase); gesetzt von plausibilitaetZeigen.
    private final List<Sprechblase.Ziel> plausiFehler = new java.util.ArrayList<>();

    /** Das Feld mit einer Zeile darunter, in der der Grund oder der Hinweis steht (leer = unsichtbar). */
    private Node mitPlausibilitaet(ModulPlausibilitaet.Feld feld, TextField eingabe, Node anzeige) {
        Label text = new Label();
        text.setWrapText(true);
        text.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        sichtbar(text, false);
        plausiTexte.put(feld, text);
        plausiFelder.put(feld, eingabe);
        eingabe.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        return new VBox(4, anzeige, text);
    }

    /** Liest die Felder (unfertige Eingaben ergeben keinen Befund) und zeigt Fehler und Hinweise unter den Feldern. */
    private void plausibilitaetZeigen() {
        List<ModulPlausibilitaet.Befund> befunde;
        try {
            befunde = ModulPlausibilitaet.pruefe(infoLesen(), cp.getText() == null || cp.getText().isBlank() ? null : zahl(cp));
        } catch (RuntimeException unfertig) {
            befunde = List.of();
        }
        plausiFehler.clear();
        for (var eintrag : plausiTexte.entrySet()) {
            ModulPlausibilitaet.Feld feld = eintrag.getKey();
            ModulPlausibilitaet.Befund befund = befunde.stream().filter(b -> b.feld() == feld).findFirst().orElse(null);
            Label label = eintrag.getValue();
            boolean fehler = befund != null && befund.schwere() == ModulPlausibilitaet.Schwere.UNMOEGLICH;
            // Ein Hinweis (ungewöhnlich) steht als Text unter dem Feld; ein Fehler (unmöglich) nur als roter Rand und Blase.
            boolean hinweis = befund != null && !fehler;
            label.setText(hinweis ? befund.text() : "");
            sichtbar(label, hinweis);
            label.getStyleClass().removeAll("plausi-fehler", "plausi-hinweis");
            if (hinweis) {
                label.getStyleClass().add("plausi-hinweis");
            }
            if (fehler) {
                plausiFehler.add(new Sprechblase.Ziel(plausiFelder.get(feld), befund.text()));
            }
        }
    }

    /** Alle Eingaben als ein Text (Ausgangszustand nach dem Laden, siehe FormularZustand). */
    private String stand() {
        return String.join("|", name.getText(), cp.getText(), String.valueOf(bereich.getValue()),
                kuerzel.getText(), String.valueOf(angeboten.getValue()), studienleistung.getText(),
                String.valueOf(pruefungsform.getValue()), pruefungsformText.getText(), pruefungsdauer.getText(),
                String.valueOf(muendlich.getValue()), benotung.getText(), uebungsCp.getText(), praesenz.getText(),
                selbststudium.getText(), lernaufwand.getText(),
                String.valueOf(nachgetragen.isSelected()), note.getText(), kommentar.getText(), String.valueOf(wertung.getValue()),
                voraussetzungen.stand());
    }

    /** Hat der Nutzer im offenen Formular etwas geändert? */
    boolean hatAenderungen() {
        return steuerung.formularOffen() && zustand.geaendert(stand());
    }

    /** Seitenwechsel und Fenster schließen: offenes Formular oder offene Versuchsseite fragen bei Änderungen. */
    @Override
    public boolean verlassenErlaubt() {
        if (steuerung.formularOffen()) {
            return steuerung.verlassenOk();
        }
        return offeneVersuche == null || offeneVersuche.verlassenErlaubt();
    }

    private void zaehlerAktualisieren() {
        int laenge = kommentar.getText() == null ? 0 : kommentar.getText().length();
        zaehler.setText(laenge + " / " + Versuch.MAX_KOMMENTAR_LAENGE);
        // Rot als Hinweis; abgelehnt wird ein zu langer Kommentar trotzdem erst vom Service.
        zaehler.setTextFill(laenge > Versuch.MAX_KOMMENTAR_LAENGE ? Tokenfarbe.von("-token-fehler") : Tokenfarbe.von("-token-text-grau")); // Runde 10: lesbar auf dunkel
    }

    /** "Neues Modul": leeres Formular im Modus "Neu". */
    void neuesModul() {
        if (!steuerung.darfOeffnen(null)) {
            return;
        }
        zuruecksetzen();
        setzeModus(null);
        steuerung.zeigeFormular(panelFormular, null);
        zustand.merken(stand());
    }

    /**
     * ✎: Formular im Modus "Bearbeiten", vorbelegt aus der ModulZeile.
     * Nur Werte aus der Zeile, kein Nachladen von Entities (kein LAZY).
     */
    void modulBearbeiten(ModulZeile zeile) {
        if (!steuerung.darfOeffnen(zeile.id())) {
            return;
        }
        zuruecksetzen(); // lädt auch die Bereiche frisch
        name.setText(zeile.name());
        zahlSetzen(cp, zeile.creditPoints());
        // Den Bereich mit derselben Id auswählen. Ohne Bereich bleibt grau "auswählen" stehen.
        bereich.getItems().stream()
                .filter(auswahl -> auswahl.id().equals(zeile.bereichId()))
                .findFirst()
                .ifPresent(bereich::setValue);
        wertung.setValue(zeile.wertung());
        detailLaden(zeile);
        setzeModus(zeile);
        steuerung.zeigeFormular(panelFormular, zeile.id());
        zustand.merken(stand()); // erst jetzt ist das Formular ganz geladen
    }

    /**
     * Stellt Überschrift und sichtbare Felder auf "Neu" (null) oder "Bearbeiten".
     * "nachgetragen" und Note gibt es nur beim Anlegen: modulAendern im Service kann
     * den Haken nicht ändern und hat keinen Parameter für die Note.
     */
    private void setzeModus(ModulZeile zeile) {
        bearbeitet = zeile;
        boolean bearbeiten = zeile != null;
        formularUeberschrift.setText(bearbeiten ? Sprache.t("Modul bearbeiten", "Edit module") : Sprache.t("Neues Modul", "New module"));
        sichtbar(nachgetragen, !bearbeiten);
        // "bearbeitet" wird erst beim Klick auf Abbrechen gelesen: die Zeile im Formular.
        javafx.scene.layout.HBox knoepfe = formularKnoepfe(this::speichern,
                () -> formularBeenden(bearbeitet, null),
                bearbeiten ? this::modulAusFormularLoeschen : null, Sprache.t("Modul löschen", "Delete module"));
        speichernKnopf = Formularbausteine.speichernKnopf(knoepfe);
        knopfBereich.getChildren().setAll(knoepfe);
        freigabeAktualisieren();
    }

    /**
     * Formular schließen (nach Speichern oder Abbrechen). Kam man von der Versuchsseite,
     * öffnet sie sich wieder mit der aktuellen Zeile (z. B. geändertem Namen), sonst die Tabelle.
     *
     * @param aktuell     die aktuelle ModulZeile (null bei Abbrechen eines neuen Moduls)
     * @param gruenerText Erfolgsmeldung oder null
     */
    private void formularBeenden(ModulZeile aktuell, String gruenerText) {
        boolean zurueck = zurueckZuVersuchen && aktuell != null;
        zurueckZuVersuchen = false;
        steuerung.beenden();
        bearbeitet = null;
        if (zurueck) {
            versucheOeffnen(aktuell);
        } else {
            tabelleAktualisieren();
        }
        if (gruenerText != null) {
            zeigeMeldung(gruenerText, Color.GREEN);
        }
    }

    /** ✕ in der Tabelle: löschen mit Rückfrage, danach Tabelle neu und grüne Meldung. */
    private void modulLoeschen(ModulZeile zeile) {
        try {
            if (modulLoeschenMitRueckfrage(zeile)) {
                tabelleAktualisieren();
                zeigeMeldung("'" + zeile.name() + "' gelöscht.", Color.GREEN);
            }
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /**
     * Knopf "Modul löschen" im Formular (auch wenn es über die Versuchsseite geöffnet wurde):
     * danach immer zur Modultabelle, nicht zurück zur Versuchsseite (das Modul gibt es nicht mehr).
     * Verweigert der Service, bleibt das Formular offen und zeigt die rote Meldung.
     */
    private void modulAusFormularLoeschen() {
        ModulZeile zeile = bearbeitet;
        try {
            if (modulLoeschenMitRueckfrage(zeile)) {
                zurueckZuVersuchen = false;
                steuerung.beenden();
                bearbeitet = null;
                tabelleAktualisieren();
                zeigeMeldung("'" + zeile.name() + "' gelöscht.", Color.GREEN);
            }
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /**
     * Die einzige Lösch-Methode für Module: Rückfrage (Standard "Abbrechen"), dann löschen.
     *
     * @return true, wenn gelöscht wurde; false, wenn die Rückfrage abgebrochen wurde
     * @throws IllegalArgumentException wenn der Service das Löschen verweigert
     */
    private boolean modulLoeschenMitRueckfrage(ModulZeile zeile) {
        // Runde 13c: Frage zuerst, darunter nur Zahlen (eingeplante Versuche, offene Lerneinheiten) und die Voraussetzung.
        String abhaengig = VoraussetzungText.loeschenHinweis(modulService.voraussetzungFuer(zeile.id()));
        boolean bestaetigt = Formularbausteine.loeschen(de.studienplaner.service.RueckfrageText.modulLoeschen(zeile.name(),
                zeile.geplanteSemester().size(), modulService.offeneLerneinheitenAnzahl(zeile.id()), abhaengig));
        if (!bestaetigt) {
            return false;
        }
        LoeschSchutz.ausfuehren(() -> modulService.modulLoeschen(zeile.id()));
        return true;
    }

    /** Liest die Eingaben und ruft je nach Modus "anlegen" oder "ändern" im Service auf. */
    private void speichern() {
        speichernOk();
    }

    /** Speichert wie der Knopf; true = gelungen (bei einem Fehler steht die Meldung im Formular). */
    private boolean speichernOk() {
        // Fehlt etwas: Blase an jedem Feld (auch wenn der Dialog "Speichern" ruft), nichts wird gespeichert.
        freigabeAktualisieren();
        if (FehlerKonzept.zeigen(fehler(), speichernKnopf)) {
            return false;
        }
        BereichAuswahl gewaehlt = bereich.getValue();
        try {
            Semesterlage lage = angeboten.getValue();
            ModulInfo info = infoLesen();

            ModulZeile gespeichert;
            String text;
            if (bearbeitet == null) {
                boolean istNachgetragen = nachgetragen.isSelected();
                gespeichert = modulService.modulAnlegen(studiengang.getId(), new ModulEingabe(name.getText(), zahl(cp),
                        null, // Regelsemester: in der UI ausgeblendet
                        gewaehlt.id(), lage, istNachgetragen,
                        istNachgetragen ? Notenformat.parsen(note.getText()) : null,
                        istNachgetragen ? kommentar.getText() : null, // Länge prüft der Service
                        wertung.getValue(), info, null, voraussetzungen.eingabe()));
                text = Sprache.t("angelegt", "created");
            } else {
                // Regelsemester und "nachgetragen" zeigt das Formular nicht: unverändert übernehmen.
                gespeichert = modulService.modulAendern(bearbeitet.id(), new ModulEingabe(name.getText(), zahl(cp),
                        bearbeitet.regelsemester(), gewaehlt.id(), lage, bearbeitet.nachgetragen(), null, null,
                        wertung.getValue(), info, null, voraussetzungen.eingabe()));
                text = Sprache.t("geändert", "changed");
            }

            // Unmögliche Werte kommen nie bis hierher (Formular und Service); Ungewöhnliches stand schon vorher unter dem Feld.
            formularBeenden(gespeichert, Sprache.t("Modul '", "Module '") + gespeichert.name() + "' " + text + ".");
            return true;
        } catch (IllegalArgumentException fehler) {
            // Formular bleibt, wie es ist: Man kann direkt korrigieren.
            zeigeMeldung(fehler.getMessage(), Color.RED);
            return false;
        }
    }

    /** Setzt alle Felder auf Startwerte und lädt die Bereiche des Profils neu. */
    private void zuruecksetzen() {
        name.clear();
        zahlSetzen(cp, 6);
        kuerzel.clear();
        angeboten.setValue(Semesterlage.UNBEKANNT);
        weitere.setExpanded(false);
        studienleistung.clear();
        pruefungsform.setValue(pruefungsform.getItems().get(0));
        pruefungsformText.clear();
        pruefungsdauer.clear();
        muendlich.setValue(muendlich.getItems().get(0));
        benotung.clear();
        uebungsCp.clear();
        praesenz.clear();
        selbststudium.clear();
        lernaufwand.clear();
        voraussetzungen.leeren(modulService.voraussetzungsKandidaten(studiengang.getId()));
        sichtbar(angebotenMarke, false);
        wertung.setValue(null); // "Wie der Bereich"
        nachgetragen.setSelected(false); // der Listener leert Note und Kommentar
        kommentar.clear(); // falls der Haken schon aus war, feuert der Listener nicht

        // Bereiche frisch laden: Sie könnten seit dem letzten Öffnen geändert worden sein.
        // Nur Id und Name übernehmen, kein Entity-Objekt in der Auswahl.
        // auswahlFuellen: grauer Hinweis "auswählen", ohne Bereiche gesperrt (Formularbausteine).
        auswahlFuellen(bereich, modulbereichService.modulbereicheVon(studiengang.getId()).stream()
                        .map(b -> new BereichAuswahl(b.getId(), b.getName()))
                        .toList(),
                Sprache.t("auswählen", "choose"), Sprache.t("keine Bereiche angelegt", "no areas created"));
    }

    // ---------- Weitere Angaben ----------

    /** Der Text unter dem Feld (Fehler oder Hinweis), leer ohne Befund (für den Aufbau-Test). */
    String plausibilitaetTextFuerTest(ModulPlausibilitaet.Feld feld) {
        if (plausiTexte.get(feld).isVisible()) {
            return plausiTexte.get(feld).getText();
        }
        return plausiFehler.stream().filter(ziel -> ziel.feld() == plausiFelder.get(feld)).map(Sprechblase.Ziel::text).findFirst().orElse("");
    }

    boolean feldMarkiertFuerTest(ModulPlausibilitaet.Feld feld) {
        return FehlerZelle.hat(plausiFelder.get(feld));
    }

    /** Der erste Fehler, der "Speichern" grau macht; null = möglich (für den Aufbau-Test). */
    String speichernGrundFuerTest() {
        List<Sprechblase.Ziel> fehler = fehler();
        return fehler.isEmpty() ? null : fehler.get(0).text();
    }

    /** Füllt Name und ersten Bereich, damit nur noch die Plausibilität über "Speichern" entscheidet (für den Aufbau-Test). */
    void pflichtfelderFuellenFuerTest(String modulName) {
        name.setText(modulName);
        bereich.getSelectionModel().selectFirst();
    }

    /** Das Formular als Knoten (für den Aufbau-Test). */
    SchalterZelle diesesSemesterFuerTest() {
        return nurDiesesSemester;
    }

    TableView<ModulZeile> tabelleFuerTest() {
        return tabelle;
    }

    javafx.scene.Node formularFuerTest() {
        return formular;
    }

    /** Der Baustein der Voraussetzungen (für den Aufbau-Test). */
    VoraussetzungenFelder voraussetzungenFuerTest() {
        return voraussetzungen;
    }

    void uebungsCpSetzenFuerTest(String wert) {
        uebungsCp.setText(wert);
    }

    void lernaufwandSetzenFuerTest(String wert) {
        lernaufwand.setText(wert);
    }

    /** Speichert wie der Knopf (für den Aufbau-Test); true = gespeichert, das Formular ist zu. */
    boolean speichernFuerTest() {
        return speichernOk();
    }

    /** Ist ein Formular offen? (für den Aufbau-Test) */
    boolean formularOffenFuerTest() {
        return steuerung.formularOffen();
    }

    /** Runde 13c (für Tests): die Id des Moduls im Formular (null = keins oder Neu). */
    Long bearbeitetFuerTest() {
        return steuerung.bearbeiteteId();
    }

    /** Ist der Bereich "Weitere Angaben" aufgeklappt? (für den Aufbau-Test) */
    boolean weitereAufgeklappt() {
        return weitere.isExpanded();
    }

    /** Die gewählte Semesterlage im Formular (für den Aufbau-Test). */
    Semesterlage angebotenWert() {
        return angeboten.getValue();
    }

    /** Steht die Marke "Vorschlag" neben dem Dropdown "Angeboten"? (für den Aufbau-Test) */
    boolean angebotenMarkeSichtbar() {
        return angebotenMarke.isVisible();
    }

    /** Ein Eintrag einer Auswahl mit einem Wert (null = "nicht angegeben") und seinem Text. */
    private record Wahl<T>(T wert, String text) {
        @Override
        public String toString() {
            return text;
        }
    }

    /** Dezimalfeld (Komma oder Punkt, höchstens zwei Nachkommastellen) mit dem Platzhalter "optional". */
    private static TextField dezimalFeld() {
        TextField feld = new TextField();
        feld.setPromptText(Formularbausteine.OPTIONAL);
        feld.setTextFormatter(new TextFormatter<>(
                aenderung -> aenderung.getControlNewText().matches("\\d{0,3}([.,]\\d{0,2})?") ? aenderung : null));
        return feld;
    }

    /** Liest ein Dezimalfeld; leer ergibt null. */
    private static BigDecimal dezimal(TextField feld) {
        String text = feld.getText() == null ? "" : feld.getText().strip().replace(',', '.');
        if (text.endsWith(".")) {
            text = text.substring(0, text.length() - 1);
        }
        return text.isEmpty() ? null : new BigDecimal(text);
    }

    /** Liest ein optionales Ganzzahlfeld; eine zu große Zahl ist ein Fehler mit Ausweg (nicht ein Programmfehler). */
    private static Integer ganz(TextField feld) {
        try {
            return Formularbausteine.optionaleZahl(feld);
        } catch (NumberFormatException zuGross) {
            throw new IllegalArgumentException(Sprache.t("Eine Zahl in den weiteren Angaben ist zu groß. Gib einen kleineren Wert ein.",
                    "A number in the further details is too large. Enter a smaller value."));
        }
    }

    private static <T> void waehlen(ComboBox<Wahl<T>> auswahl, T wert) {
        auswahl.getItems().stream().filter(w -> java.util.Objects.equals(w.wert(), wert)).findFirst()
                .ifPresent(auswahl::setValue);
    }

    /** Baut den einklappbaren Bereich "Weitere Angaben" (zu, bis dort etwas steht). */
    private void weitereAngabenBauen() {
        Formularbausteine.optional(studienleistung, Sprache.t("Zum Beispiel: Übungsaufgaben bestehen. Höchstens 500 Zeichen.", "For example: pass the exercises. At most 500 characters."));
        studienleistung.setPrefRowCount(2);
        studienleistung.setWrapText(true);
        pruefungsform.getItems().add(new Wahl<>(null, ModulFeldText.PLATZHALTER_FORM));
        for (Pruefungsform form : Pruefungsform.values()) {
            pruefungsform.getItems().add(new Wahl<>(form, form.getAnzeigename()));
        }
        pruefungsform.setValue(pruefungsform.getItems().get(0));
        pruefungsform.setMaxWidth(Double.MAX_VALUE);
        Formularbausteine.optional(pruefungsformText, Sprache.t("Höchstens 200 Zeichen.", "At most 200 characters."));
        pruefungsformTextBox = KalenderFormular.feld(ModulFeldText.PRUEFUNGSFORM_TEXT, pruefungsformText);
        sichtbar(pruefungsformTextBox, false);
        // Den Freitext gibt es nur bei "Sonstige".
        pruefungsform.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            boolean sonstige = jetzt != null && jetzt.wert() == Pruefungsform.SONSTIGE;
            sichtbar(pruefungsformTextBox, sonstige);
            if (!sonstige) {
                pruefungsformText.clear();
            }
        });
        pruefungsdauer.setTooltip(TooltipFabrik.geteilt(ModulFeldText.TIPP_PRUEFUNGSDAUER));
        muendlich.getItems().addAll(new Wahl<>(null, ModulFeldText.UNBEKANNT), new Wahl<>(Boolean.TRUE, ModulFeldText.JA),
                new Wahl<>(Boolean.FALSE, ModulFeldText.NEIN));
        muendlich.setValue(muendlich.getItems().get(0));
        muendlich.setMaxWidth(Double.MAX_VALUE);
        Formularbausteine.optional(benotung, Sprache.t("Höchstens 300 Zeichen.", "At most 300 characters."));
        uebungsCp.setTooltip(TooltipFabrik.geteilt(ModulFeldText.tippUebungsCp()));
        praesenz.setTooltip(TooltipFabrik.geteilt(ModulFeldText.TIPP_PRAESENZ));
        // Live-Anzeige der Stunden hinter dem Feld: "= 56 h" (Setzen über einen Listener, kein bind).
        praesenz.textProperty().addListener((eigenschaft, vorher, jetzt) -> praesenzStundenAnzeigen());
        HBox praesenzZeile = new HBox(8, praesenz, praesenzStunden);
        praesenzZeile.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        selbststudium.setTooltip(TooltipFabrik.geteilt(ModulFeldText.TIPP_SELBSTSTUDIUM));
        lernaufwand.setTooltip(TooltipFabrik.geteilt(ModulFeldText.TIPP_EIGENER_LERNAUFWAND));

        VBox inhalt = new VBox(8, KalenderFormular.feld(ModulFeldText.STUDIENLEISTUNG, studienleistung),
                KalenderFormular.feld(ModulFeldText.PRUEFUNGSFORM, pruefungsform), pruefungsformTextBox,
                KalenderFormular.feld(ModulFeldText.DAUER, mitPlausibilitaet(ModulPlausibilitaet.Feld.PRUEFUNGSDAUER, pruefungsdauer, pruefungsdauer)),
                KalenderFormular.feld(ModulFeldText.MUENDLICH, muendlich),
                KalenderFormular.feld(ModulFeldText.BENOTUNG, benotung),
                KalenderFormular.feld(ModulFeldText.uebungsCp(), mitPlausibilitaet(ModulPlausibilitaet.Feld.UEBUNGS_CP, uebungsCp, uebungsCp)),
                KalenderFormular.feld(ModulFeldText.PRAESENZ, mitPlausibilitaet(ModulPlausibilitaet.Feld.PRAESENZ, praesenz, praesenzZeile)),
                KalenderFormular.feld(ModulFeldText.SELBSTSTUDIUM, mitPlausibilitaet(ModulPlausibilitaet.Feld.SELBSTSTUDIUM, selbststudium, selbststudium)),
                KalenderFormular.feld(ModulFeldText.EIGENER_LERNAUFWAND, mitPlausibilitaet(ModulPlausibilitaet.Feld.EIGENER_LERNAUFWAND, lernaufwand, lernaufwand)));
        weitere.setText(ModulFeldText.BLOCK);
        weitere.setContent(inhalt);
        weitere.setExpanded(false);
        weitere.setAnimated(false);
    }

    private void praesenzStundenAnzeigen() {
        BigDecimal sws;
        try {
            sws = dezimal(praesenz);
        } catch (NumberFormatException unvollstaendig) {
            sws = null;
        }
        praesenzStunden.setText(sws == null ? "" : "= " + ModulFeldText.swsInStunden(sws) + " h");
    }

    /** Liest alle weiteren Angaben aus den Feldern (Präsenz: SWS × 14 = Stunden). */
    private ModulInfo infoLesen() {
        BigDecimal sws = dezimal(praesenz);
        Pruefungsform form = pruefungsform.getValue() == null ? null : pruefungsform.getValue().wert();
        return new ModulInfo(kuerzel.getText(), studienleistung.getText(), form, pruefungsformText.getText(),
                ganz(pruefungsdauer), muendlich.getValue() == null ? null : muendlich.getValue().wert(),
                benotung.getText(), dezimal(uebungsCp), sws == null ? null : ModulFeldText.swsInStunden(sws),
                ganz(selbststudium), ganz(lernaufwand));
    }

    /** Füllt die Felder der weiteren Angaben aus dem Service; der Bereich klappt auf, wenn dort schon etwas steht. */
    private void detailLaden(ModulZeile zeile) {
        ModulDetail d = modulService.detail(zeile.id());
        ModulInfo i = d.info();
        kuerzel.setText(i.kuerzel() == null ? "" : i.kuerzel());
        angeboten.setValue(zeile.semesterTyp());
        studienleistung.setText(i.studienleistung() == null ? "" : i.studienleistung());
        waehlen(pruefungsform, i.pruefungsform());
        pruefungsformText.setText(i.pruefungsformText() == null ? "" : i.pruefungsformText());
        pruefungsdauer.setText(i.pruefungMinuten() == null ? "" : String.valueOf(i.pruefungMinuten()));
        waehlen(muendlich, i.muendlichMoeglich());
        benotung.setText(i.benotung() == null ? "" : i.benotung());
        uebungsCp.setText(i.uebungsCp() == null ? "" : ModulFeldText.zahl(i.uebungsCp()));
        praesenz.setText(i.praesenzStunden() == null ? "" : ModulFeldText.stundenInSws(i.praesenzStunden()));
        selbststudium.setText(i.selbststudiumStunden() == null ? "" : String.valueOf(i.selbststudiumStunden()));
        lernaufwand.setText(i.eigenerLernaufwandStunden() == null ? "" : String.valueOf(i.eigenerLernaufwandStunden()));
        weitere.setExpanded(d.hatWeitereAngaben());
        voraussetzungen.laden(zeile.id(), modulService.voraussetzungsKandidaten(studiengang.getId()), d.voraussetzungen());
        // Die Marke "Vorschlag" gehört zum Wert, solange er nicht vom Nutzer geändert wird.
        sichtbar(angebotenMarke, d.herkunftVon(ModulFeld.SEMESTERLAGE) == Herkunft.VORSCHLAG);
    }

    /** Fehler bei offenem Formular stehen als Blase am Knopf, alles andere im Statusband. */
    private void zeigeMeldung(String text, Color farbe) {
        boolean fehler = farbe == Color.RED;
        if (fehler && steuerung.formularOffen()) {
            FehlerKonzept.amKnopf(text, knopfBereich);
        } else {
            Statusband.zeigen(fehler ? MeldungBox.Typ.FEHLER : MeldungBox.Typ.ERFOLG, text);
        }
    }

    /**
     * Ein Eintrag der Bereichsauswahl: nur Id und Name, kein Entity-Objekt.
     * toString() bestimmt den Text in der aufgeklappten Liste der ComboBox.
     */
    private record BereichAuswahl(Long id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }
}
