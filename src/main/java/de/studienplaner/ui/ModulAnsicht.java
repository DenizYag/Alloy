package de.studienplaner.ui;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.StatistikService;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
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

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import static de.studienplaner.ui.Formularbausteine.semesterAufzaehlung;
import static de.studienplaner.ui.Formularbausteine.notenfeldEinrichten;
import static de.studienplaner.ui.Formularbausteine.aktionsSpalte;
import static de.studienplaner.ui.Formularbausteine.auswahlFuellen;
import static de.studienplaner.ui.Formularbausteine.bestaetigen;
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
    private final CheckBox soSe = new CheckBox("SoSe-Modul");
    private final CheckBox wiSe = new CheckBox("WiSe-Modul");
    private final ComboBox<Wertung> wertung = WertungAuswahl.erstellen(true);
    private final CheckBox nachgetragen = new CheckBox("Bereits bestanden / anerkannt (nachgetragen)");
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

    private final MeldungBox meldung = Formularbausteine.meldung();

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
                z -> PanelInhalte.modul(z, studiengang, this::neuesModul));
        formular = formularBauen();
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        HBox.setHgrow(tabelle, Priority.ALWAYS);
        inhalt = new HBox(10, tabelle, steuerung.rechts());
        VBox.setVgrow(inhalt, Priority.ALWAYS);

        setSpacing(10);
        setPadding(new Insets(15));
        getChildren().addAll(ueberschrift("Module"), inhalt);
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
        TableColumn<ModulZeile, Double> spalte = spalte("Note", ModulZeile::note);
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
        tabelle.getColumns().add(spalte("Modul", ModulZeile::name));
        tabelle.getColumns().add(zahlenSpalte("CP", ModulZeile::creditPoints));
        tabelle.getColumns().add(spalte("Bereich", ModulAnsicht::bereichText));
        tabelle.getColumns().add(spalte("Angeboten", ModulAnsicht::angebotenText));
        tabelle.getColumns().add(spalte("Status", ModulAnsicht::statusText));
        tabelle.getColumns().add(noteSpalte());
        // Versuch mit Warnfarbe (orange = letzter Versuch, rot = aufgebraucht).
        tabelle.getColumns().add(versuchSpalte());
        tabelle.getColumns().add(semesterSpalte());
        TableColumn<ModulZeile, String> kommentarSpalte = spalte("Kommentar", ModulAnsicht::kommentarText);
        // Nur ein Haken: mittig, obwohl die Spalte "Kommentar" heißt.
        kommentarSpalte.getProperties().put("ausrichtung", "mitte");
        tabelle.getColumns().add(kommentarSpalte);
        // Ganz rechts: ✎ öffnet das Formular im Bearbeiten-Modus, ✕ löscht nach Rückfrage.
        tabelle.getColumns().add(aktionsSpalte(this::modulBearbeiten, this::modulLoeschen));

        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.spaltenBreiten(tabelle);
        tabelle.setPlaceholder(new Label("Noch keine Module angelegt. Klicke rechts auf 'Modul hinzufügen'."));

        // Doppelklick auf eine Zeile öffnet die Versuchsseite dieses Moduls.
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

    /** Ersetzt Tabelle und Formular durch die Versuchsseite des Moduls. */
    private void versucheOeffnen(ModulZeile zeile) {
        // Methodenverweise: versucheSchliessen läuft bei "Zurück zu den Modulen",
        // modulAusVersuchenBearbeiten beim Knopf "Modul bearbeiten" auf der Versuchsseite.
        offeneVersuche = new VersuchAnsicht(modulService, klausurService, studiengang, zeile, "Zurück zu den Modulen",
                this::versucheSchliessen, this::modulAusVersuchenBearbeiten);
        sichtbar(inhalt, false);
        meldung.setText("");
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
        steuerung.laden(modulService.alleModule(studiengang.getId()));
    }

    // Kleine Methoden für den Text der Spalten. "" statt null: Die Zelle bleibt einfach leer.

    private static String bereichText(ModulZeile zeile) {
        return Formularbausteine.leerAlsStrich(zeile.bereichName());
    }

    private static String angebotenText(ModulZeile zeile) {
        return zeile.semesterTyp().getAnzeigename();
    }

    private static String statusText(ModulZeile zeile) {
        return zeile.status().getAnzeigename();
    }

    /**
     * Spalte "Semester": alle Semester, in denen das Modul eingeplant ist, kurz ("3. (WiSe), 4. (SoSe)"),
     * "–" wenn keines. Der Tooltip der Zelle schreibt sie aus ("3. Semester (WiSe), …").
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
                setTooltip(zeile.geplanteSemester().isEmpty() ? null : new Tooltip(geplantText(zeile, true)));
            }
        });
        // Sortieren nach dem frühesten eingeplanten Semester (nicht eingeplant zuletzt).
        spalte.setComparator(Comparator.comparing(
                (ModulZeile z) -> z.geplanteSemester().isEmpty() ? Integer.MAX_VALUE : z.geplanteSemester().get(0)));
        Label kopf = new Label("Semester");
        kopf.setTooltip(new Tooltip("Semester, in denen das Modul eingeplant ist."));
        spalte.setGraphic(kopf);
        return spalte;
    }

    /**
     * Die eingeplanten Semester als Text, kurz "3. (WiSe), 4. (SoSe)" oder lang
     * "3. Semester (WiSe), 4. Semester (SoSe)"; "–" wenn nicht eingeplant. Die Lage (WiSe/SoSe)
     * berechnet der Studiengang; braucht ihn, deshalb nicht static.
     */
    private String geplantText(ModulZeile zeile, boolean lang) {
        if (zeile.geplanteSemester().isEmpty()) {
            return "–";
        }
        return zeile.geplanteSemester().stream()
                .map(n -> n + (lang ? ". Semester (" : ". (") + studiengang.semesterlage(n).getKuerzel() + ")")
                .collect(Collectors.joining(", "));
    }

    private static String kommentarText(ModulZeile zeile) {
        return zeile.hatKommentar() ? "✓" : "–";
    }

    // ---------- Formular ----------

    private VBox formularBauen() {
        name.setPromptText("z. B. Mathematik 1");
        // Speichern bleibt gesperrt, bis die Pflichtfelder da sind (Pflichtfelder).
        name.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        cp.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        bereich.valueProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        // Hinweis "leer = unbenotet bestanden", Tooltip und genug Breite (gemeinsamer Baustein).
        notenfeldEinrichten(note);

        // Hinweis unter den Ankreuzfeldern, etwas kleiner und grau.
        Label hinweis = new Label("nichts oder beides = in jedem Semester");
        hinweis.setStyle("-fx-font-size: 11px; -fx-text-fill: gray;");
        VBox angeboten = new VBox(4, new HBox(15, soSe, wiSe), hinweis);

        nachgetragen.setWrapText(true);
        Formularbausteine.optional(kommentar, "Zum Beispiel, woher das Modul anerkannt wurde.");
        kommentar.setPrefRowCount(3);
        kommentar.setWrapText(true);
        zaehler.setStyle("-fx-font-size: 11px;");
        // Zähler "x / 500" wie auf der Versuchsseite: ein Listener setzt den Text (kein bind).
        kommentar.textProperty().addListener((eigenschaft, vorher, jetzt) -> zaehlerAktualisieren());
        zaehlerAktualisieren();
        VBox kommentarBox = KalenderFormular.feld("Kommentar", new VBox(2, kommentar, zaehler));
        VBox noteBox = KalenderFormular.feld("Note", note);
        // Note und Kommentar stehen ganz unten: Ausgeblendet hinterlassen sie so keine Lücke.
        VBox raster = new VBox(8, KalenderFormular.feld("Name", name), KalenderFormular.feld("CP", cp),
                KalenderFormular.feld("Bereich", bereich), KalenderFormular.feld("Angeboten", angeboten),
                KalenderFormular.feld("Wertung", new VBox(4, wertung,
                        InfoHinweis.hilfeZeile(de.studienplaner.service.WertungsHilfe.TIPP_MODUL,
                                de.studienplaner.service.WertungsHilfe.TOOLTIP))), nachgetragen, noteBox, kommentarBox);

        // Note und Kommentar nur bei "nachgetragen" sichtbar; beim Abhaken beide leeren.
        nurSichtbarWenn(nachgetragen.selectedProperty(), noteBox, kommentarBox);
        nachgetragen.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!jetzt) {
                note.clear();
                kommentar.clear();
            }
        });

        // Die Knopfzeile füllt setzeModus() (mit "Modul löschen" nur beim Bearbeiten).
        return new VBox(10, formularUeberschrift, raster, knopfBereich, meldung);
    }

    // ---------- Pflichtfelder und Änderungen ----------

    private final FormularZustand zustand = new FormularZustand();
    private Formularbausteine.GrundKnopf speichernKnopf;

    private String pflichtGrund() {
        if (bereich.getItems().isEmpty()) {
            return "Lege zuerst einen Modulbereich an.";
        }
        return Pflichtfelder.grund(Pflichtfelder.Pflichtfeld.eingabe("Name", name.getText()),
                Pflichtfelder.Pflichtfeld.eingabe("CP", cp.getText()),
                Pflichtfelder.Pflichtfeld.auswahl("einen Bereich", bereich.getValue() != null));
    }

    private void freigabeAktualisieren() {
        if (speichernKnopf != null) {
            speichernKnopf.setGrund(pflichtGrund());
        }
    }

    /** Alle Eingaben als ein Text (Ausgangszustand nach dem Laden, siehe FormularZustand). */
    private String stand() {
        return String.join("|", name.getText(), cp.getText(), String.valueOf(bereich.getValue()),
                String.valueOf(soSe.isSelected()), String.valueOf(wiSe.isSelected()),
                String.valueOf(nachgetragen.isSelected()), note.getText(), kommentar.getText(), String.valueOf(wertung.getValue()));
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
        zaehler.setTextFill(laenge > Versuch.MAX_KOMMENTAR_LAENGE ? Color.RED : Color.web("#444444"));
    }

    /** "Neues Modul": leeres Formular im Modus "Neu". */
    private void neuesModul() {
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
    private void modulBearbeiten(ModulZeile zeile) {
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
        // Umkehrung von Semesterlage.ausAuswahl: BEIDE = nichts angehakt.
        soSe.setSelected(zeile.semesterTyp() == Semesterlage.SOMMER);
        wiSe.setSelected(zeile.semesterTyp() == Semesterlage.WINTER);
        wertung.setValue(zeile.wertung());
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
        formularUeberschrift.setText(bearbeiten ? "Modul bearbeiten" : "Neues Modul");
        sichtbar(nachgetragen, !bearbeiten);
        // "bearbeitet" wird erst beim Klick auf Abbrechen gelesen: die Zeile im Formular.
        javafx.scene.layout.HBox knoepfe = formularKnoepfe(this::speichern,
                () -> formularBeenden(bearbeitet, null),
                bearbeiten ? this::modulAusFormularLoeschen : null, "Modul löschen");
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
        String text = "Modul '" + zeile.name() + "' wirklich löschen? Alle Versuche und Kommentare "
                + "dieses Moduls werden mit gelöscht.";
        // Eingeplant? Dann ausdrücklich alle Semester nennen, deren Planer-Einträge mit verschwinden.
        List<Integer> geplant = zeile.geplanteSemester();
        if (geplant.size() == 1) {
            text += " Das Modul ist im " + geplant.get(0) + ". Semester eingeplant. "
                    + "Der eingeplante Versuch wird ebenfalls gelöscht.";
        } else if (geplant.size() > 1) {
            text += " Das Modul ist im " + semesterAufzaehlung(geplant) + " Semester eingeplant. "
                    + "Die eingeplanten Versuche werden ebenfalls gelöscht.";
        }
        boolean bestaetigt = bestaetigen("Modul löschen", text, "Löschen");
        if (!bestaetigt) {
            return false;
        }
        modulService.modulLoeschen(zeile.id());
        return true;
    }

    /** Liest die Eingaben und ruft je nach Modus "anlegen" oder "ändern" im Service auf. */
    private void speichern() {
        speichernOk();
    }

    /** Speichert wie der Knopf; true = gelungen (bei einem Fehler steht die Meldung im Formular). */
    private boolean speichernOk() {
        // Die Pflichtfelder sperren "Speichern" schon; derselbe Grund gilt, wenn der Dialog "Speichern" ruft.
        String grund = pflichtGrund();
        if (grund != null) {
            zeigeMeldung(grund, Color.RED);
            return false;
        }
        BereichAuswahl gewaehlt = bereich.getValue();
        try {
            // Die Umrechnung der Ankreuzfelder steht im Enum, nicht in der UI.
            Semesterlage lage = Semesterlage.ausAuswahl(soSe.isSelected(), wiSe.isSelected());

            ModulZeile gespeichert;
            String text;
            if (bearbeitet == null) {
                boolean istNachgetragen = nachgetragen.isSelected();
                gespeichert = modulService.modulAnlegen(
                        studiengang.getId(),
                        name.getText(),
                        zahl(cp),
                        null, // Regelsemester: in der UI ausgeblendet
                        gewaehlt.id(),
                        lage,
                        istNachgetragen,
                        istNachgetragen ? Notenformat.parsen(note.getText()) : null,
                        istNachgetragen ? kommentar.getText() : null, // Länge prüft der Service
                        wertung.getValue());
                text = "angelegt";
            } else {
                // Regelsemester und "nachgetragen" zeigt das Formular nicht: unverändert übernehmen.
                gespeichert = modulService.modulAendern(
                        bearbeitet.id(),
                        name.getText(),
                        zahl(cp),
                        bearbeitet.regelsemester(),
                        gewaehlt.id(),
                        lage,
                        bearbeitet.nachgetragen(),
                        wertung.getValue());
                text = "geändert";
            }

            formularBeenden(gespeichert, "Modul '" + gespeichert.name() + "' " + text + ".");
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
        soSe.setSelected(false);
        wiSe.setSelected(false);
        wertung.setValue(null); // "Wie der Bereich"
        nachgetragen.setSelected(false); // der Listener leert Note und Kommentar
        kommentar.clear(); // falls der Haken schon aus war, feuert der Listener nicht

        // Bereiche frisch laden: Sie könnten seit dem letzten Öffnen geändert worden sein.
        // Nur Id und Name übernehmen, kein Entity-Objekt in der Auswahl.
        // auswahlFuellen: grauer Hinweis "auswählen", ohne Bereiche gesperrt (Formularbausteine).
        auswahlFuellen(bereich, modulbereichService.modulbereicheVon(studiengang.getId()).stream()
                        .map(b -> new BereichAuswahl(b.getId(), b.getName()))
                        .toList(),
                "auswählen", "keine Bereiche angelegt");
    }

    /** Fehler bei offenem Formular stehen im Formular, alles andere im Statusband. */
    private void zeigeMeldung(String text, Color farbe) {
        boolean fehler = farbe == Color.RED;
        if (fehler && steuerung.formularOffen()) {
            meldung.setText(text);
            meldung.setTextFill(farbe);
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
