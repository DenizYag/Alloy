package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.FehlerText;
import de.studienplaner.service.KlausurGruppen;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.EinplanKandidat;
import de.studienplaner.service.ErgebnisFolgen;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.VersuchVorschlag;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.Notenspiegel;
import de.studienplaner.service.SemesterDatum;
import de.studienplaner.service.VersuchDetail;
import de.studienplaner.service.VersuchZeile;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static de.studienplaner.ui.Formularbausteine.bestaetigen;
import static de.studienplaner.ui.Formularbausteine.formularKnoepfe;
import static de.studienplaner.ui.Formularbausteine.notenfeldEinrichten;
import static de.studienplaner.ui.Formularbausteine.semesterMitLage;
import static de.studienplaner.ui.Formularbausteine.sichtbar;

/**
 * Das gemeinsame Versuch-Formular: EINE Komponente für die Klausurübersicht, das Modul ("Versuche des Moduls"), den
 * Kalender (Doppelklick auf eine Klausur) und den Planer (eingebetteter Abschnitt Sprache.t("Versuch einplanen", "Schedule attempt")).
 * Überall dieselben Felder und dieselben Prüfungen: Modul, Semester, Termin, Datum (nur Prüfungsphase), Uhrzeit, Ort,
 * Ergebnis, Note, Kommentar, Änderungsvermerk und (bei Ergebnis) der Notenspiegel.
 * <p>
 * Zwei Layouts (der frühere Vollseiten-Modus entfällt, er wird nirgends mehr gebraucht): SEITENPANEL (Beschriftung über
 * dem Feld, schmale Spalte: Kalender und Klausurübersicht) und EINGEBETTET (mehrere Felder nebeneinander, Planer).
 * Der Kommentar steht immer direkt im Formular, der Notenspiegel nur bei einem Ergebnis, die Uhrzeit immer als Feld.
 * Drei Modi: Versuch bearbeiten, neuer Versuch für ein festes Modul, neuer Versuch mit Modulauswahl.
 * <p>
 * Alle Regeln stehen im ModulService bzw. KlausurService (einplanbareTermine, versuchTerminAendern, ergebnisAendern mit
 * ergebnisFolgen, ergebnisZuruecksetzen, Prüfungsphase). Das Formular zeigt nur an und ruft sie auf. Vor dem Speichern
 * wird alles Eingegebene geprüft; bei einem Fehler erscheint eine rote Meldung und das Formular bleibt offen.
 */
class VersuchFormular extends VBox {

    /** Wie das Formular aufgebaut ist. */
    enum Layout { EINGEBETTET, SEITENPANEL }

    private enum Modus { BEARBEITEN, NEU_FEST, NEU_AUSWAHL }

    /** Signal "Rückfrage mit Abbrechen beantwortet": nichts wird geändert, das Formular bleibt offen. */
    static final class Abgebrochen extends RuntimeException {
    }

    // Erste Option: kein Semester.
    private static final String UNBEKANNT = "unbekannt";

    private final ModulService modulService;
    private final KlausurService klausurService;
    private final Studiengang studiengang;
    private final Layout layout;
    // Nach dem Speichern (mit grüner Meldung), nach Abbrechen, nach Löschen (null = kein Löschen-Knopf).
    private final Consumer<String> gespeichert;
    private final Runnable abgebrochen;
    private final Consumer<VersuchZeile> loeschen;

    private final Label titel = new Label();
    private final Button zurueckKnopf = new Button();
    private final Label modulName = new Label();
    private final ComboBox<ModulZeile> modulAuswahl = new ComboBox<>();
    private final ComboBox<Integer> semesterAuswahl = new ComboBox<>();
    private final ComboBox<Integer> terminAuswahl = new ComboBox<>();
    private final ComboBox<de.studienplaner.model.Pruefungsform> artAuswahl = new ComboBox<>();
    private final Label artLabel = Formularbausteine.beschriftung(de.studienplaner.service.KlausurTerminText.ART);
    private final DatePicker datumFeld = new DatePicker();
    private final TextField uhrzeitFeld = new TextField();
    private final TextField ortFeld = new TextField();
    // Hinweiszeilen unter dem Datum: "Datum zurückgesetzt …" und "Ohne Datum werden auch Uhrzeit und Ort entfernt."
    private final MeldungBox datumHinweis = Formularbausteine.meldung();
    private final MeldungBox leerHinweis = Formularbausteine.meldung();
    private final StackPane datumBox = new StackPane(datumFeld);
    // Wrapper für die Felder, die nacheinander freigegeben werden (FormularSchritte): Der Tooltip mit dem Grund
    // hängt am Wrapper, weil JavaFX an gesperrten Controls keinen zeigt.
    private final StackPane semesterBox = new StackPane(semesterAuswahl);
    private final StackPane terminBox = new StackPane(terminAuswahl);
    private final StackPane uhrzeitBox = new StackPane(uhrzeitFeld);
    private final StackPane ortBox = new StackPane(ortFeld);
    private final StackPane ergebnisBox = new StackPane();
    private final Tooltip sperrTipp = TooltipFabrik.neu();
    private final java.util.Map<Node, Tooltip> sperrTipps = new java.util.HashMap<>();
    private Formularbausteine.GrundKnopf speichernKnopf;
    private final ToggleGroup ergebnisGruppe = new ToggleGroup();
    private final RadioButton geplantWahl = new RadioButton(Sprache.t("Geplant", "Planned"));
    private final RadioButton nichtBestandenWahl = new RadioButton(Sprache.t("Nicht bestanden", "Failed"));
    private final RadioButton bestandenWahl = new RadioButton(Sprache.t("Bestanden", "Passed"));
    private final TextField note = new TextField();
    private final TextArea kommentar = new TextArea();
    private final Label zaehler = new Label();
    private final TextField vermerk = new TextField();
    private final Map<String, TextField> notenspiegelFelder = new LinkedHashMap<>();
    private final Label notenspiegelZeile = new Label();
    private final MeldungBox notenspiegelWarnung = Formularbausteine.meldung();
    private final TitledPane notenspiegelPane = new TitledPane();
    private final VBox knopfBereich = new VBox();

    // Beschriftungen und Zeilen, die je nach Modus und Ergebnis ein- oder ausgeblendet werden.
    private Label modulLabel;
    private Label semesterLabel;
    private Label terminLabel;
    private Label uhrzeitLabel;
    private Label ergebnisLabel;
    private Label noteLabel;
    private Label kommentarLabel;
    private Label vermerkLabel;
    private FlowPane ergebnisAuswahl;
    private VBox kommentarBox;

    // Zustand: bearbeitet = der Versuch (null bei einem neuen), modul = sein Modul.
    private Modus modus = Modus.NEU_FEST;
    private VersuchZeile bearbeitet;
    private ModulZeile modul;
    private int nummer;
    private Integer vorSemester;
    // Module, die sich wegen einer unerfüllten verbindlichen Voraussetzung nicht einplanen lassen (Modul-Id → Grund): In der Auswahl
    // stehen sie ausgegraut mit Tooltip und lassen sich nicht anklicken.
    private final java.util.Map<Long, String> gesperrteModule = new java.util.HashMap<>();
    // Vorgeschlagener Termin (nur zusammen mit vorSemester, siehe VersuchVorschlag); null = keine Vorgabe.
    private Integer vorTermin;
    private List<Integer> semesterKandidaten = List.of();
    // Prüfungsphase des gewählten Semesters (null = kein Semester gewählt) und dessen Nummer.
    private SemesterDatum.Pruefungsphase phase;
    private Integer phaseSemester;
    // Auswahlkalender: Beim Öffnen steht kurz der erste erlaubte Tag als Wert (damit der Monat stimmt).
    private PhasenWahl kalender;
    // true, solange die Felder gefüllt werden: Die Listener sollen dann nichts tun.
    private boolean wirdGefuellt;
    // Das Feld mit rotem Rahmen nach einem FEHLER (null = keins).
    private Node fehlerFeld;

    /**
     * @param layout      EINGEBETTET (Planer) oder SEITENPANEL (Kalender, Klausurübersicht, Versuchsseite)
     * @param gespeichert bekommt nach dem Speichern die grüne Meldung
     * @param abbrechen   wird bei "Abbrechen" (und beim Zurück-Knopf) aufgerufen
     * @param loeschen    bekommt den Versuch bei "Versuch löschen"; null = der Knopf fehlt
     */
    VersuchFormular(ModulService modulService, KlausurService klausurService, Studiengang studiengang,
                    Layout layout, Consumer<String> gespeichert, Runnable abbrechen,
                    Consumer<VersuchZeile> loeschen) {
        this.modulService = modulService;
        this.klausurService = klausurService;
        this.studiengang = studiengang;
        this.layout = layout;
        this.gespeichert = gespeichert;
        this.abgebrochen = abbrechen;
        this.loeschen = loeschen;
        feldernEinrichten();
        Node inhalt = inhaltBauen();
        titel.getStyleClass().add("ueberschrift");
        zurueckKnopf.setOnAction(event -> abgebrochen.run());
        sichtbar(zurueckKnopf, false);
        setSpacing(8);
        getStyleClass().add("inhaltsfeld"); // ein Klick hier löscht nie die Auswahl der Tabellen (Leerklick)
        getChildren().addAll(zurueckKnopf, titel, inhalt);
        getChildren().add(notenspiegelPane);
        fruehererHinweis.getStyleClass().add("plausi-hinweis");
        fruehererHinweis.setWrapText(true);
        fruehererKnopf.setOnAction(event -> fruehereAbschliessen());
        fruehererBereich.getChildren().addAll(fruehererHinweis, fruehererKnopf);
        sichtbar(fruehererBereich, false);
        getChildren().addAll(fruehererBereich, knopfBereich);
    }

    // Regel "ein geplanter Versuch je Modul": steht ein späterer Termin schon da, zeigt der Versuch ⚠ und diesen Knopf
    private final Label fruehererHinweis = new Label();
    private final javafx.scene.control.Button fruehererKnopf =
            new javafx.scene.control.Button(de.studienplaner.service.GeplantText.KNOPF_FRUEHERER);
    private final VBox fruehererBereich = new VBox(4);
    private de.studienplaner.service.GeplantRegel.Folge fruehereFolge;

    private void fruehereZeigen(Long versuchId) {
        fruehereFolge = versuchId == null ? null : modulService.fruehererTermin(versuchId);
        boolean da = fruehereFolge != null && fruehereFolge.aktion() != de.studienplaner.service.GeplantRegel.Aktion.KEINE;
        fruehererHinweis.setText(da ? "⚠ " + de.studienplaner.service.GeplantText.nochGeplant(fruehereFolge.altTermin()) : "");
        sichtbar(fruehererBereich, da);
    }

    /** Knopf "Früheren Termin auf Nicht bestanden setzen": mit der Rückfrage der Regel, ohne Bestätigung ändert sich nichts. */
    private void fruehereAbschliessen() {
        if (fruehereFolge == null || bearbeitet == null
                || FehlversuchFrage.fragen(fruehereFolge.text()) != de.studienplaner.service.GeplantRegel.Wahl.ALTEN_ABSCHLIESSEN) {
            return;
        }
        try {
            modulService.fruehereAbschliessen(bearbeitet.id());
            gespeichert.accept(Sprache.englisch() ? "Date slot " + fruehereFolge.altTermin() + " is set to Failed." : "Der " + fruehereFolge.altTermin() + ". Termin steht auf Nicht bestanden.");
        } catch (IllegalArgumentException fehler) {
            FehlerKonzept.amKnopf(fehler.getMessage(), knopfBereich);
        }
    }

    /** Klappt den Notenspiegel auf (z. B. nach "Notenspiegel eintragen" im Statistik-Feld). */
    void notenspiegelAufklappen() {
        notenspiegelPane.setExpanded(true);
    }

    /** Alle Eingaben als ein Text: Grundlage für "Änderungen speichern?". */
    private String zustand() {
        StringBuilder sb = new StringBuilder();
        sb.append(modulAuswahl.getValue() == null ? "" : modulAuswahl.getValue().id()).append('|')
                .append(semesterAuswahl.getValue()).append('|').append(terminAuswahl.getValue()).append('|')
                .append(datumFeld.getEditor().getText()).append('|').append(uhrzeitFeld.getText()).append('|')
                .append(ortFeld.getText()).append('|').append(artAuswahl.getValue()).append('|').append(gewaehltesErgebnis()).append('|')
                .append(note.getText()).append('|').append(kommentar.getText());
        notenspiegelFelder.values().forEach(f -> sb.append('|').append(f.getText()));
        return sb.toString();
    }

    // Ausgangszustand nach dem vollständigen Laden; vorher gilt nichts als geändert (FormularZustand).
    private final FormularZustand ausgangszustand = new FormularZustand();

    /** Id des Versuchs im Bearbeiten-Modus; null im Neu-Modus (das Formular hängt dann an keiner Tabellenzeile). */
    Long bearbeiteterVersuchId() {
        return modus == Modus.BEARBEITEN && bearbeitet != null ? bearbeitet.id() : null;
    }

    /** Hat der Nutzer seit dem Öffnen etwas geändert? */
    boolean hatAenderungen() {
        return ausgangszustand.geaendert(zustand());
    }

    /** Merkt sich den frisch geladenen Stand. */
    private void zustandMerken() {
        ausgangszustand.merken(zustand());
    }

    /** Zusätzlich ein Knopf ganz oben ("‹ Zurück zur Klausurübersicht"), der wie "Abbrechen" wirkt. */
    VersuchFormular zurueckKnopf(String text) {
        zurueckKnopf.setText(text);
        sichtbar(zurueckKnopf, true);
        return this;
    }

    // ---------- Aufbau ----------

    private void feldernEinrichten() {
        notenfeldEinrichten(note);
        Formularbausteine.optional(kommentar);
        kommentar.setPrefRowCount(3);
        kommentar.setWrapText(true);
        kommentar.textProperty().addListener((eigenschaft, vorher, jetzt) -> zaehlerAktualisieren());
        zaehler.setStyle("-fx-font-size: 11px;");
        vermerk.setEditable(false);
        vermerk.setFocusTraversable(false);
        vermerk.setStyle("-fx-text-fill: -token-text-grau; -fx-background-color: -token-hover;");

        geplantWahl.setToggleGroup(ergebnisGruppe);
        nichtBestandenWahl.setToggleGroup(ergebnisGruppe);
        bestandenWahl.setToggleGroup(ergebnisGruppe);
        ergebnisGruppe.selectedToggleProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (wirdGefuellt) {
                return;
            }
            // "unbekannt" gibt es nur, wenn das Ergebnis nicht Sprache.t("Geplant", "Planned") ist.
            if (bearbeitet != null) {
                semesterFuerBearbeitenFuellen(gewaehltesSemester());
            }
            ergebnisAbhaengigesAnpassen();
        });

        modulAuswahl.setMaxWidth(Double.MAX_VALUE);
        semesterAuswahl.setMaxWidth(Double.MAX_VALUE);
        if (layout == Layout.SEITENPANEL) { // die 260 px Mindestbreite sprengt das Drei-Spalten-Raster im Planer (Termin wurde angeschnitten)
            semesterAuswahl.getStyleClass().add("semester-auswahl");
        }
        terminAuswahl.setMaxWidth(Double.MAX_VALUE);
        modulAuswahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(ModulZeile m) {
                return m == null ? "" : m.name() + " (" + m.creditPoints() + " " + Leistungseinheit.name() + ")";
            }

            @Override
            public ModulZeile fromString(String text) {
                return null;
            }
        });
        modulAuswahl.setCellFactory(liste -> new javafx.scene.control.ListCell<>() {
            {
                // Ein gesperrtes Modul lässt sich mit der Maus nicht wählen (der Tooltip nennt den Grund).
                addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> sperreEingreifen(e));
                addEventFilter(javafx.scene.input.MouseEvent.MOUSE_RELEASED, e -> sperreEingreifen(e));
            }

            private void sperreEingreifen(javafx.scene.input.MouseEvent e) {
                if (!isEmpty() && getItem() != null && gesperrteModule.containsKey(getItem().id())) {
                    e.consume();
                }
            }

            @Override
            protected void updateItem(ModulZeile m, boolean leer) {
                super.updateItem(m, leer);
                String grund = leer || m == null ? null : gesperrteModule.get(m.id());
                setText(leer || m == null ? null : modulAuswahl.getConverter().toString(m));
                getStyleClass().remove("gesperrt-eintrag");
                if (grund != null) {
                    getStyleClass().add("gesperrt-eintrag");
                }
                setTooltip(grund == null ? null : TooltipFabrik.geteilt(grund));
            }
        });
        // Neuer Versuch mit Modulauswahl: Nach der Wahl gelten Semester und Termine dieses Moduls.
        modulAuswahl.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!wirdGefuellt && modus == Modus.NEU_AUSWAHL) {
                modulGewaehlt(jetzt);
            }
            freigabeAktualisieren();
        });
        semesterAuswahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer semester) {
                if (semester == null) {
                    return "";
                }
                return semester == 0 ? UNBEKANNT : KlausurGruppen.mitAktuellMarke(semesterMitLage(studiengang, semester),
                        semester == studiengang.getAktuellesSemester());
            }

            @Override
            public Integer fromString(String text) {
                return null;
            }
        });
        semesterAuswahl.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!wirdGefuellt) {
                terminAuswahlAktualisieren(null);
                // Anderes Semester = andere Prüfungsphase: ein Datum außerhalb wird geleert (mit Hinweis).
                phaseAktualisieren(true);
            }
        });
        terminAuswahl.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!wirdGefuellt && jetzt != null && !jetzt.equals(vorher)) {
                phaseAktualisieren(true);
            }
        });

        // Datum: Tippen erlaubt; gelesen wird der Text des Feldes (Datumsformat.datumLesen). Leer = kein Termin.
        datumFeld.setEditable(true);
        Formularbausteine.optional(datumFeld, Sprache.t("Format TT.MM.JJJJ. Leer = noch kein Termin.", "Format DD.MM.YYYY. Empty = no date yet."));
        datumFeld.setMaxWidth(Double.MAX_VALUE);
        datumFeld.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate datum) {
                return Datumsformat.datum(datum);
            }

            @Override
            public LocalDate fromString(String text) {
                try {
                    return Datumsformat.datumLesen(text);
                } catch (IllegalArgumentException fehler) {
                    return null; // beim Speichern meldet datumLesen den Fehler
                }
            }
        });
        datumEinrichten();
        Formularbausteine.uhrzeitFeldEinrichten(uhrzeitFeld, true);
        Formularbausteine.optional(uhrzeitFeld); // optional: Platzhalter "optional" statt "00:00"
        // Der rote Rahmen verschwindet bei der nächsten Eingabe.
        datumFeld.getEditor().textProperty().addListener((o, a, b) -> fehlerLoeschen());
        for (javafx.scene.Node feld : new javafx.scene.Node[] {datumFeld, uhrzeitFeld, ortFeld, artAuswahl}) {
            feld.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, event -> {
                if (!ergebnisAendernErlaubt()) {
                    event.consume();
                }
            });
        }
        uhrzeitFeld.textProperty().addListener((o, a, b) -> fehlerLoeschen());
        semesterAuswahl.valueProperty().addListener((o, a, b) -> fehlerLoeschen());
        terminAuswahl.valueProperty().addListener((o, a, b) -> fehlerLoeschen());
        terminAuswahl.valueProperty().addListener((o, a, b) -> freigabeAktualisieren());
        Formularbausteine.optional(ortFeld, Sprache.t("Höchstens 100 Zeichen.", "At most 100 characters."));
        artAuswahl.getItems().setAll(de.studienplaner.model.Pruefungsform.values());
        artAuswahl.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(de.studienplaner.model.Pruefungsform form) {
                return form == null ? "" : form.getKurzname();
            }

            @Override
            public de.studienplaner.model.Pruefungsform fromString(String text) {
                return null;
            }
        });
        artAuswahl.setValue(de.studienplaner.model.Pruefungsform.KLAUSUR);
        artAuswahl.setCellFactory(l -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(de.studienplaner.model.Pruefungsform form, boolean leer) {
                super.updateItem(form, leer);
                setText(leer || form == null ? null : form.getKurzname());
                setTooltip(leer || form == null ? null : TooltipFabrik.geteilt(form.getAnzeigename()));
            }
        });
        artAuswahl.setTooltip(TooltipFabrik.geteilt(Sprache.t("Art der Prüfung", "Type of exam")));
        artAuswahl.valueProperty().addListener((o, a, b) -> artAuswahl.setTooltip(TooltipFabrik.geteilt(b == null ? Sprache.t("Art der Prüfung", "Type of exam") : b.getAnzeigename())));
        artAuswahl.getStyleClass().add("zellen-auswahl"); // kompakt (24 px), damit die Zeile mit Ergebnis nicht höher wird

        // Notenspiegel: einklappbar, standardmäßig zu, 11 kleine Zahlenfelder.
        FlowPane felder = new FlowPane(8, 6);
        for (String stufe : Notenspiegel.NOTEN) {
            TextField feld = Formularbausteine.optionalesZahlenfeld();
            feld.setPromptText(null); // kein Platzhalter: leer zählt als 0, die Überschrift genügt
            feld.setPrefColumnCount(4);
            feld.setPrefWidth(56);
            feld.setMinWidth(56);
            feld.textProperty().addListener((eigenschaft, vorher, jetzt) -> notenspiegelAktualisieren());
            notenspiegelFelder.put(stufe, feld);
            Label name = new Label(stufe);
            name.setStyle("-fx-font-size: 11px;");
            felder.getChildren().add(new VBox(1, name, feld));
        }
        notenspiegelZeile.setWrapText(true);
        VBox inhalt = new VBox(6, felder, notenspiegelZeile, notenspiegelWarnung);
        notenspiegelPane.setText(Sprache.t("Notenspiegel (optional)", "Grade distribution (optional)"));
        notenspiegelPane.setContent(inhalt);
        notenspiegelPane.setExpanded(false);
        notenspiegelPane.setAnimated(false);
        // Änderungen der Note wirken sofort auf die Live-Zeile.
        note.textProperty().addListener((eigenschaft, vorher, jetzt) -> notenspiegelAktualisieren());
    }

    /**
     * Das Datum ist auf die Prüfungsphase des Semesters begrenzt: Tage außerhalb sind ausgegraut und nicht wählbar
     * (Tooltip nennt die Phase). Der Auswahlkalender öffnet im ersten Monat der Phase, wenn der Wert leer ist oder
     * außerhalb liegt (DatumsAnzeige.startTag), sonst bei seinem Wert. Lösung: Beim Öffnen wird kurz der erste
     * erlaubte Tag als Wert gesetzt (der Kalender zeigt dann diesen Monat); schließt man ohne Klick auf einen Tag,
     * wird der vorherige Wert (auch ein alter, ungültiger) wiederhergestellt. Den Klick erkennt ein Filter an der
     * Tageszelle.
     */
    private void datumEinrichten() {
        kalender = PhasenWahl.einrichten(datumFeld, () -> phase);
        kalender.tage(() -> semesterMitLage(studiengang, phaseSemester));
        // Wird das Datum geleert (oder wegen eines Semesterwechsels zurückgesetzt), verschwinden Uhrzeit und Ort; ein
        // Hinweis sagt das nur, wenn wirklich etwas entfernt wurde. Uhrzeit und Ort gibt es nie ohne Datum.
        Runnable leerPruefen = () -> {
            if (wirdGefuellt) {
                return;
            }
            String text = datumFeld.getEditor().getText();
            boolean ohneDatum = text == null || text.isBlank();
            if (ohneDatum && !kalender.vorlaeufig()) {
                boolean etwas = !uhrzeitFeld.getText().isBlank() || !ortFeld.getText().isBlank();
                if (etwas) {
                    uhrzeitFeld.setText("");
                    ortFeld.setText("");
                    leerHinweis.zeigen(MeldungBox.Typ.HINWEIS,
                            "Uhrzeit und Ort wurden entfernt, weil kein Datum mehr da ist.");
                }
            } else if (!ohneDatum) {
                leerHinweis.zeigen(MeldungBox.Typ.HINWEIS, "");
            }
            freigabeAktualisieren();
        };
        datumFeld.getEditor().textProperty().addListener((eigenschaft, vorher, jetzt) -> leerPruefen.run());
    }

    /**
     * Stellt die Prüfungsphase des gewählten Semesters ein. Ohne Semester ist das Datumsfeld gesperrt (Tooltip am
     * umgebenden Feld, weil JavaFX an gesperrten Feldern keinen zeigt). Mit {@code zuruecksetzen} wird ein Datum
     * außerhalb der neuen Phase geleert; eine Zeile sagt das. Nur dann, nie sonst.
     */
    private void phaseAktualisieren(boolean zuruecksetzen) {
        Integer semester = gewaehltesSemester();
        phaseSemester = semester;
        phase = semester == null ? null
                : klausurService.pruefungsphase(semester, studiengang.getAktuellesSemester());
        freigabeAktualisieren();
        if (zuruecksetzen) {
            LocalDate gewaehlt;
            try {
                gewaehlt = Datumsformat.datumLesen(datumFeld.getEditor().getText());
            } catch (IllegalArgumentException fehler) {
                gewaehlt = null;
            }
            boolean ausserhalb = gewaehlt != null && (phase == null || !phase.enthaelt(gewaehlt));
            if (ausserhalb) {
                datumFeld.setValue(null);
                datumFeld.getEditor().setText("");
                datumHinweis.zeigen(MeldungBox.Typ.HINWEIS, "Das Datum wurde zurückgesetzt, weil es nicht in der "
                        + "Prüfungsphase von " + semesterMitLage(studiengang, semester) + " (" + phase.kurz() + ") lag. "
                        + "Bitte wähle ein neues Datum.");
            }
        }
        freigabeAktualisieren();
    }

    /**
     * Gibt die Felder nacheinander frei (FormularSchritte): Modul, dann Semester und Termin, dann Datum, dann Uhrzeit
     * und Ort. Gesperrte Felder sind ausgegraut; der Tooltip am Wrapper nennt den Grund. Sprache.t("Einplanen", "Schedule") bzw.
     * Sprache.t("Aktualisieren", "Update") sind erst mit Modul, Semester und Termin aktiv.
     */
    private void freigabeAktualisieren() {
        boolean hatModul = modul != null;
        Integer semesterWert = semesterAuswahl.getValue();
        boolean hatSemester = semesterWert != null;
        boolean hatTermin = terminAuswahl.getValue() != null || (hatSemester && semesterWert == 0);
        String datumText = datumFeld.getEditor().getText();
        boolean hatDatum = datumText != null && !datumText.isBlank();
        java.util.Set<FormularSchritte.Feld> frei = FormularSchritte.freigegeben(hatModul, hatSemester, hatTermin,
                hatDatum);
        sperren(semesterBox, semesterAuswahl, frei, FormularSchritte.Feld.SEMESTER, hatModul, hatSemester, hatTermin,
                hatDatum);
        sperren(terminBox, terminAuswahl, frei, FormularSchritte.Feld.TERMIN, hatModul, hatSemester, hatTermin,
                hatDatum);
        // Ohne echtes Semester ("unbekannt") gibt es kein Datum.
        boolean datumFrei = frei.contains(FormularSchritte.Feld.DATUM) && gewaehltesSemester() != null;
        datumFeld.setDisable(!datumFrei);
        datumFeld.setStyle(datumFrei ? "" : "-fx-opacity: 1;");
        String datumGrund = datumFrei ? null : frei.contains(FormularSchritte.Feld.DATUM)
                ? Sprache.t("Ohne Semester gibt es kein Datum.", "Without a semester there is no date.")
                : FormularSchritte.grund(FormularSchritte.Feld.DATUM, hatModul, hatSemester, hatTermin, hatDatum);
        tippSetzen(datumBox, datumGrund);
        sperren(uhrzeitBox, uhrzeitFeld, frei, FormularSchritte.Feld.UHRZEIT, hatModul, hatSemester, hatTermin,
                hatDatum);
        sperren(ortBox, ortFeld, frei, FormularSchritte.Feld.ORT, hatModul, hatSemester, hatTermin, hatDatum);
        sperren(ergebnisBox, ergebnisAuswahl, frei, FormularSchritte.Feld.ERGEBNIS, hatModul, hatSemester,
                hatTermin, hatDatum);
        sperren(kommentarBox, kommentar, frei, FormularSchritte.Feld.KOMMENTAR, hatModul, hatSemester, hatTermin,
                hatDatum);
        FehlerKonzept.anwenden(List.of(modulAuswahl, semesterAuswahl, terminAuswahl), fehler(), speichernKnopf);
    }

    /**
     * Was zum Speichern noch fehlt: Die Felder werden nacheinander frei, darum steht nur das erste fehlende da (Modul, dann Semester, dann
     * Termin); die späteren sind gesperrt. Ohne echtes Semester ("unbekannt") braucht es keinen Termin.
     */
    private List<Sprechblase.Ziel> fehler() {
        Integer semesterWert = semesterAuswahl.getValue();
        if (modul == null) {
            return List.of(new Sprechblase.Ziel(modulAuswahl, FehlerText.VERSUCH_MODUL));
        }
        if (semesterWert == null) {
            return List.of(new Sprechblase.Ziel(semesterAuswahl, FehlerText.VERSUCH_SEMESTER));
        }
        if (terminAuswahl.getValue() == null && semesterWert != 0) {
            return List.of(new Sprechblase.Ziel(terminAuswahl, FehlerText.VERSUCH_TERMIN));
        }
        return List.of();
    }

    private void sperren(Node box, Node feld, java.util.Set<FormularSchritte.Feld> frei, FormularSchritte.Feld art,
                         boolean modul, boolean semester, boolean termin, boolean datum) {
        boolean offen = frei.contains(art);
        feld.setDisable(!offen);
        feld.setStyle(offen ? "" : "-fx-opacity: 1;");
        tippSetzen(box, FormularSchritte.grund(art, modul, semester, termin, datum));
    }

    /** Hängt den Grund als Tooltip an den Wrapper (null = frei, kein Tooltip). */
    private void tippSetzen(Node box, String grund) {
        Tooltip tipp = sperrTipps.computeIfAbsent(box, k -> {
            Tooltip t = TooltipFabrik.neu();
            return t;
        });
        Tooltip.uninstall(box, tipp);
        if (grund != null) {
            tipp.setText(grund);
            Tooltip.install(box, tipp);
        }
    }

    /** Baut die Felder je nach Layout zusammen. */
    private Node inhaltBauen() {
        modulLabel = Formularbausteine.beschriftung(Sprache.t("Modul", "Module"));
        semesterLabel = Formularbausteine.beschriftung(Sprache.t("Semester", "Semester"));
        terminLabel = Formularbausteine.beschriftung(Sprache.t("Termin", "Date slot"));
        uhrzeitLabel = Formularbausteine.beschriftung(Sprache.t("Uhrzeit", "Time"));
        ergebnisLabel = Formularbausteine.beschriftung(Sprache.t("Ergebnis", "Result"));
        noteLabel = Formularbausteine.beschriftung(Sprache.t("Note", "Grade"));
        kommentarLabel = Formularbausteine.beschriftung(Sprache.t("Kommentar", "Comment"));
        vermerkLabel = Formularbausteine.beschriftung(Sprache.t("Letzte Änderung", "Last change"));
        ergebnisAuswahl = new FlowPane(15, 4, geplantWahl, nichtBestandenWahl, bestandenWahl);
        ergebnisBox.getChildren().setAll(ergebnisAuswahl);
        kommentarBox = new VBox(2, kommentar, zaehler);

        VBox modulFeld = new VBox(2, modulAuswahl, modulName);
        VBox datumFeldBox = new VBox(2, datumBox, datumHinweis, leerHinweis);

        if (layout == Layout.EINGEBETTET) {
            return eingebettetBauen(modulFeld, datumFeldBox);
        }
        GridPane raster = new GridPane();
        if (layout == Layout.SEITENPANEL) {
            raster.setVgap(3);
            raster.setMaxWidth(Double.MAX_VALUE);
            ColumnConstraints spalte = new ColumnConstraints();
            spalte.setHgrow(Priority.ALWAYS);
            spalte.setFillWidth(true);
            raster.getColumnConstraints().add(spalte);
        }
        int[] zeile = {0};
        zeileAdd(raster, zeile, modulLabel, modulFeld);
        zeileAdd(raster, zeile, semesterLabel, semesterAuswahl);
        zeileAdd(raster, zeile, terminLabel, terminAuswahl);
        zeileAdd(raster, zeile, Formularbausteine.beschriftung(Sprache.t("Datum", "Date")), datumFeldBox);
        zeileAdd(raster, zeile, uhrzeitLabel, uhrzeitFeld);
        zeileAdd(raster, zeile, Formularbausteine.beschriftung(Sprache.t("Ort", "Place")), ortFeld);
        zeileAdd(raster, zeile, ergebnisLabel, ergebnisAuswahl);
        VBox artZelle = zelle(artLabel, artAuswahl);
        HBox.setHgrow(artZelle, Priority.ALWAYS);
        artAuswahl.setMaxWidth(Double.MAX_VALUE);
        raster.add(new HBox(12, zelle(noteLabel, note), artZelle), 0, zeile[0]++); // Note und Art in EINER Zeile
        zeileAdd(raster, zeile, kommentarLabel, kommentarBox);
        zeileAdd(raster, zeile, vermerkLabel, vermerk);
        return raster;
    }

    /**
     * Eingebettete Form (Planer): drei Spalten nebeneinander. Zeile 1: Modul, Semester, Termin. Zeile 2: Datum,
     * Uhrzeit, Ort. Zeile 3: Ergebnis, Note. Darunter Kommentar und letzte Änderung; der Notenspiegel folgt unten.
     */
    private Node eingebettetBauen(VBox modulFeld, VBox datumFeldBox) {
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(6);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(100.0 / 3);
            c.setFillWidth(true);
            g.getColumnConstraints().add(c);
        }
        // Der Kommentar steht immer direkt im Formular (hier eine bis zwei Zeilen).
        kommentar.setPrefRowCount(2);
        Node[] zellen = {
                zelle(modulLabel, modulFeld), zelle(semesterLabel, semesterBox), zelle(terminLabel, terminBox),
                zelle(Formularbausteine.beschriftung(Sprache.t("Datum", "Date")), datumFeldBox), zelle(uhrzeitLabel, uhrzeitBox), zelle(Formularbausteine.beschriftung(Sprache.t("Ort", "Place")), ortBox),
                new HBox(16, zelle(ergebnisLabel, ergebnisBox), zelle(noteLabel, note)), null,
                zelle(kommentarLabel, kommentarBox), zelle(vermerkLabel, vermerk), artZeile()};
        for (int i = 0; i < zellen.length; i++) {
            if (zellen[i] == null) {
                continue; // die Note steht schon bei dem Ergebnis
            }
            if (i < 6) {
                g.add(zellen[i], i % 3, i / 3);
            } else if (i == 6) {
                g.add(zellen[i], 0, 2, 2, 1); // das Ergebnis (drei Auswahlpunkte) mit der Note bekommt zwei Spalten
            } else if (i == 10) {
                g.add(zellen[i], 2, 2); // die Art der Prüfung rechts neben dem Ergebnis, keine zusätzliche Zeile
            } else {
                g.add(zellen[i], 0, i - 5, 3, 1); // Kommentar und letzte Änderung über die ganze Breite
            }
        }
        return g;
    }

    /** Art in EINER Zeile (Beschriftung links, Auswahl rechts), unten ausgerichtet wie die Ergebnis-Auswahl: macht die Zeile nicht höher. */
    private HBox artZeile() {
        HBox zeile = new HBox(8, artLabel, artAuswahl);
        zeile.setAlignment(javafx.geometry.Pos.BOTTOM_LEFT);
        HBox.setHgrow(artAuswahl, Priority.ALWAYS);
        artAuswahl.setMaxWidth(Double.MAX_VALUE);
        return zeile;
    }

    /** Beschriftung (grau, klein) über dem Feld. */
    private static VBox zelle(Label beschriftung, Node feld) {
        VBox box = new VBox(2);
        if (beschriftung != null) {
            box.getChildren().add(beschriftung);
        }
        box.getChildren().add(feld);
        return box;
    }

    /** Fügt Beschriftung und Feld hinzu: untereinander (SEITENPANEL). */
    private void zeileAdd(GridPane raster, int[] zeile, Label beschriftung, Node feld) {
        if (layout == Layout.SEITENPANEL) {
            if (beschriftung.getText().isEmpty()) {
                raster.add(feld, 0, zeile[0]++);
                return;
            }
            raster.add(beschriftung, 0, zeile[0]++);
            raster.add(feld, 0, zeile[0]++);
        } else {
            raster.addRow(zeile[0]++, beschriftung, feld);
        }
    }

    /** Blendet Elemente gemeinsam ein oder aus. */
    private static void zeigen(boolean an, Node... elemente) {
        for (Node element : elemente) {
            sichtbar(element, an);
        }
    }

    // ---------- Öffnen ----------

    private javafx.scene.Node zusatzRechts;
    private boolean mitLoeschenKnopf;

    /**
     * Ein weiterer Knopf ganz rechts in der Knopfzeile (Einplanen, Abbrechen); der Klausur-Planer setzt hier den Klausur-Termin-Import,
     * auch nachdem das Formular schon steht.
     */
    void zusatzKnopfRechtsSetzen(javafx.scene.Node knopf) {
        this.zusatzRechts = knopf;
        if (!knopfBereich.getChildren().isEmpty() && knopfBereich.getChildren().get(0) instanceof javafx.scene.layout.HBox zeile) {
            zusatzAnhaengen(zeile);
        }
    }

    private void zusatzAnhaengen(javafx.scene.layout.HBox zeile) {
        if (zusatzRechts == null) {
            return;
        }
        zeile.setMaxWidth(Double.MAX_VALUE); // sonst bleibt die Zeile so schmal wie ihr Inhalt und der Knopf nicht am rechten Rand
        if (!mitLoeschenKnopf) {
            javafx.scene.layout.Region abstand = new javafx.scene.layout.Region();
            javafx.scene.layout.HBox.setHgrow(abstand, javafx.scene.layout.Priority.ALWAYS);
            zeile.getChildren().add(abstand);
        }
        zeile.getChildren().add(zusatzRechts);
    }

    /** Beschriftung des zweiten Knopfs ("Abbrechen"; nach dem Speichern im Klausur-Planer aus dem Lern-Planer "Zurück zum Lern-Planer"). */
    private String abbrechenText = "Abbrechen";
    private javafx.scene.control.Button abbrechenKnopf;

    /** Setzt die Beschriftung des zweiten Knopfs, auch am schon gezeigten Knopf; die Wirkung bleibt der Rückruf {@code abbrechen}. */
    void abbrechenTextSetzen(String text) {
        abbrechenText = text;
        if (abbrechenKnopf != null) {
            abbrechenKnopf.setText(text);
        }
    }

    /**
     * Aus dem Lern-Planer mit einem Versuch ohne Datum (Nachbesserung 6): Das Feld Sprache.t("Datum", "Date") ist gleich rot markiert, die Blase erscheint nach dem Anzeigen. Bewusste
     * Ausnahme von "Rand erst nach Berührung": Der Nutzer kommt genau wegen des fehlenden Datums.
     */
    void datumFehltZeigen(String text) {
        if (bearbeitet == null || bearbeitet.datum() != null) {
            return;
        }
        FehlerZelle.setzen(datumFeld, true);
        fehlerFeld = datumFeld;
        javafx.application.Platform.runLater(() -> FehlerKonzept.amFeld(datumFeld, text, knopfBereich));
    }

    private void knoepfeSetzen(String speichernText, Runnable loeschenAktion) {
        javafx.scene.layout.HBox knoepfe = formularKnoepfe(speichernText, abbrechenText, this::speichern, abgebrochen, loeschenAktion,
                "Versuch löschen", null);
        abbrechenKnopf = knoepfe.getChildren().stream().filter(n -> n instanceof javafx.scene.control.Button b && abbrechenText.equals(b.getText()))
                .map(n -> (javafx.scene.control.Button) n).findFirst().orElse(null);
        mitLoeschenKnopf = loeschenAktion != null;
        zusatzAnhaengen(knoepfe);
        knopfBereich.getChildren().setAll(knoepfe);
        if (knoepfe.getChildren().get(0) instanceof Formularbausteine.GrundKnopf grundKnopf) {
            speichernKnopf = grundKnopf;
        }
        freigabeAktualisieren();
    }

    /** Der Nutzer hat die Rückfrage "Ergebnis ändern" für den geöffneten Versuch mit "Weiter" bestätigt. */
    private boolean ergebnisBestaetigt;

    /**
     * Regel "Ergebnis ändern": Der erste Klick in Termin oder Art eines Versuchs mit Ergebnis fragt. "Zeile zurücksetzen" lädt die
     * gespeicherten Werte neu (false); "Weiter" erlaubt die Änderung, das Ergebnis wird beim Speichern gelöscht.
     */
    boolean ergebnisAendernErlaubt() {
        if (modus != Modus.BEARBEITEN || bearbeitet == null || ergebnisBestaetigt || wirdGefuellt
                || bearbeitet.ergebnis() == Versuchsergebnis.GEPLANT) {
            return true;
        }
        String ergebnis = de.studienplaner.service.ErgebnisAendernText.ergebnis(bearbeitet.ergebnis(), bearbeitet.note());
        if (ErgebnisAendernFrage.fragen(ergebnis)) {
            ergebnisBestaetigt = true;
            return true;
        }
        bearbeiten(bearbeitet.id());
        return false;
    }

    /**
     * Wählt das Feld vor, das in der Tabelle angeklickt wurde (Sprache.t("Datum", "Date"), Sprache.t("Uhrzeit", "Time"), Sprache.t("Ort", "Place"); sonst null = nichts): Fokus und alles markiert,
     * damit man sofort tippen kann.
     */
    void feldVorwaehlen(String spalte) {
        Node feld = vorwahlFeldFuerTest(spalte);
        if (spalte == null || !List.of("Datum", "Uhrzeit", "Ort").contains(spalte) || feld.getScene() == null) {
            return;
        }
        feld.requestFocus(); // beim Datumsfeld liegt der Fokus beim Picker selbst
        if (feld instanceof javafx.scene.control.TextInputControl text) {
            text.selectAll();
        } else if (feld instanceof DatePicker picker) {
            picker.getEditor().selectAll();
        }
    }

    /** Bearbeitet einen vorhandenen Versuch; alle Werte werden frisch aus dem Service geladen. */
    void bearbeiten(Long versuchId) {
        ergebnisBestaetigt = false;
        VersuchDetail detail = modulService.versuchDetail(versuchId);
        modus = Modus.BEARBEITEN;
        fruehereZeigen(versuchId);
        bearbeitet = detail.versuch();
        modul = detail.modul();
        nummer = detail.nummer();
        VersuchZeile v = bearbeitet;

        wirdGefuellt = true;
        titel.setText(Sprache.t("Versuch bearbeiten", "Edit attempt") + " · " + modul.name());
        modulName.setText(modul.name());
        // Das Modul ist beim Bearbeiten nicht änderbar (nur Anzeige).
        zeigen(true, modulLabel, modulName);
        zeigen(false, modulAuswahl);
        kommentar.setText(v.kommentar() == null ? "" : v.kommentar());
        note.setText(Notenformat.formatieren(v.note())); // bei B bleibt das Feld leer
        zeigen(true, kommentarLabel, kommentarBox);
        String vermerkText = v.aenderungsvermerk();
        vermerk.setText(vermerkText == null ? "" : vermerkText);
        zeigen(vermerkText != null, vermerkLabel, vermerk);

        boolean waehlbar = v.ergebnisAenderbar();
        zeigen(waehlbar, ergebnisLabel, ergebnisBox);
        ergebnisGruppe.selectToggle(switch (v.ergebnis()) {
            case GEPLANT -> geplantWahl;
            case BESTANDEN -> bestandenWahl;
            case NICHT_BESTANDEN -> nichtBestandenWahl;
        });
        zeigen(true, semesterLabel, semesterBox, terminLabel, terminBox);
        // Nur das jetzige Semester und erlaubte Ziele (Service).
        semesterKandidaten = modulService.semesterFuerVersuch(v.id());
        semesterFuerBearbeitenFuellen(v.semester());
        terminAuswahlAktualisieren(v.terminNr());

        datumFeld.setValue(v.datum());
        datumFeld.getEditor().setText(v.datum() == null ? "" : Datumsformat.datum(v.datum()));
        sichtbar(datumHinweis, false);
        uhrzeitFeld.setText(v.uhrzeit() == null ? "" : Datumsformat.uhrzeit(v.uhrzeit()));
        ortFeld.setText(v.ort() == null ? "" : v.ort());
        artAuswahl.setValue(klausurService.art(v.id()));
        notenspiegelFelder.forEach((stufe, feld) -> {
            Integer anzahl = v.notenspiegel() == null ? null : v.notenspiegel().get(stufe);
            feld.setText(anzahl == null ? "" : String.valueOf(anzahl));
        });
        notenspiegelPane.setExpanded(false);
        wirdGefuellt = false;
        // Bestehende Daten bleiben erhalten, auch wenn das Datum außerhalb der Phase liegt (Speichern verlangt dann
        // ein gültiges oder ein geleertes Datum).
        phaseAktualisieren(false);

        ergebnisAbhaengigesAnpassen();
        zaehlerAktualisieren();
        knoepfeSetzen(Sprache.t("Aktualisieren", "Update"),
                loeschen == null ? null : () -> loeschen.accept(bearbeitet));
        zustandMerken();
    }

    /** Das gewählte Modul (nur im Modus "Neu mit Auswahl"); für den Aufbau-Test. */
    /** Die Zellenfabrik der Modulauswahl (für den Aufbau-Test: gesperrte Module ausgegraut mit Tooltip). */
    javafx.util.Callback<javafx.scene.control.ListView<ModulZeile>, javafx.scene.control.ListCell<ModulZeile>> modulZellenFabrikFuerTest() {
        return modulAuswahl.getCellFactory();
    }

    /** Der Grund, warum dieses Modul in der Auswahl gesperrt ist; null = wählbar. */
    String sperrgrundFuerTest(Long modulId) {
        return gesperrteModule.get(modulId);
    }

    ModulZeile gewaehltesModulFuerTest() {
        return modulAuswahl.getValue();
    }

    /** Das Modul, das das Formular zeigt: beim Bearbeiten das feste, sonst das gewählte (Runde 15). */
    ModulZeile angezeigtesModulFuerTest() {
        return modus == Modus.BEARBEITEN ? modul : modulAuswahl.getValue();
    }

    Integer semesterFuerTest() {
        return semesterAuswahl.getValue();
    }

    Integer terminFuerTest() {
        return terminAuswahl.getValue();
    }

    /** Neuer Versuch für ein festes Modul (Versuchsseite des Moduls). */
    void neu(ModulZeile neuesModul) {
        neuVorbereiten(Modus.NEU_FEST, Sprache.t("Versuch einplanen", "Schedule attempt"));
        modul = neuesModul;
        modulName.setText(neuesModul.name());
        zeigen(true, modulLabel, modulName);
        zeigen(false, modulAuswahl);
        wirdGefuellt = true;
        // Nur passende, freie Semester (Service); Vorschlag: das aktuelle Semester, falls dabei.
        semesterKandidaten = modulService.einplanbareSemester(modul.id());
        semesterAuswahlFuellen(semesterKandidaten, false, studiengang.getAktuellesSemester());
        wirdGefuellt = false;
        terminAuswahlAktualisieren(null);
        phaseAktualisieren(false);
        zustandMerken();
    }

    /**
     * Neuer Versuch mit Modulauswahl (Klausurübersicht, Planer): nur die übergebenen Module, die noch einen Versuch
     * aufnehmen können. Das Semester ist {@code vorSemester} vorbelegt, wenn es für das Modul möglich ist.
     */
    void neuMitAuswahl(List<ModulZeile> module, Integer vorSemesterNr) {
        neuMitKandidaten(module.stream().map(m -> new EinplanKandidat(m, null)).toList(), vorSemesterNr);
    }

    /**
     * Wie oben mit Kandidaten: Ein Modul mit Sperrgrund (verbindliche Voraussetzung nicht erfüllt) steht ausgegraut in der Auswahl,
     * der Tooltip nennt den Grund, mit der Maus lässt es sich nicht wählen.
     */
    void neuMitKandidaten(List<EinplanKandidat> kandidaten, Integer vorSemesterNr) {
        gesperrteModule.clear();
        kandidaten.stream().filter(EinplanKandidat::gesperrt).forEach(k -> gesperrteModule.put(k.modul().id(), k.sperrgrund()));
        List<ModulZeile> module = kandidaten.stream().map(EinplanKandidat::modul).toList();
        neuVorbereiten(Modus.NEU_AUSWAHL, layout == Layout.EINGEBETTET ? Sprache.t("Versuch einplanen", "Schedule attempt") : Sprache.t("Versuch eintragen", "Add attempt"));
        this.vorSemester = vorSemesterNr;
        wirdGefuellt = true;
        Formularbausteine.auswahlFuellen(modulAuswahl, module, Sprache.t("Modul auswählen", "Choose module"), Sprache.t("keine Module zum Einplanen", "no modules to schedule"));
        zeigen(true, modulLabel, modulAuswahl);
        zeigen(false, modulName);
        zeigen(true, ergebnisLabel, ergebnisBox);
        modul = null;
        semesterKandidaten = List.of();
        semesterAuswahlFuellen(List.of(), false, null);
        wirdGefuellt = false;
        terminAuswahlAktualisieren(null);
        phaseAktualisieren(false);
        ergebnisAbhaengigesAnpassen();
        zustandMerken();
    }

    /**
     * Wie oben, vorbelegt mit dem Vorschlag zur gewählten Zeile (Modul, Semester, Termin; {@link VersuchVorschlag}). Ist der
     * Vorschlag nicht möglich (Modul nicht in der Liste, Semester passt nicht zur Lage, Termin belegt), gilt die normale
     * Vorbelegung. Alles bleibt änderbar; die Vorbelegung zählt nicht als Änderung.
     */
    void neuMitAuswahl(List<ModulZeile> module, VersuchVorschlag.Vorschlag vorschlag) {
        neuMitKandidaten(module.stream().map(m -> new EinplanKandidat(m, null)).toList(), vorschlag);
    }

    /** Wie oben mit Kandidaten (gesperrte Module ausgegraut). */
    void neuMitKandidaten(List<EinplanKandidat> kandidaten, VersuchVorschlag.Vorschlag vorschlag) {
        neuMitKandidaten(kandidaten, vorschlag.semester());
        List<ModulZeile> module = kandidaten.stream().map(EinplanKandidat::modul).toList();
        vorTermin = vorschlag.terminNr();
        if (!vorschlag.leer()) {
            module.stream().filter(m -> m.id().equals(vorschlag.modulId())).findFirst().ifPresent(modulAuswahl::setValue);
        }
        vorTermin = null;
        zustandMerken();
    }

    /** Wählt das Modul in der Liste vor (nur beim Einplanen); die Vorwahl zählt nicht als Änderung. Gibt es das Modul dort nicht, bleibt alles leer. */
    boolean modulVorwaehlen(long modulId) {
        java.util.Optional<ModulZeile> treffer = modulAuswahl.getItems().stream().filter(m -> m.id() == modulId).findFirst();
        treffer.ifPresent(modulAuswahl::setValue);
        zustandMerken();
        return treffer.isPresent();
    }

    /** Gemeinsame Vorbereitung beider Modi für einen neuen Versuch. */
    private void neuVorbereiten(Modus neuerModus, String titelText) {
        modus = neuerModus;
        bearbeitet = null;
        fruehereZeigen(null);
        vorSemester = null;
        vorTermin = null;
        wirdGefuellt = true;
        titel.setText(titelText);
        zeigen(false, ergebnisLabel, ergebnisBox, noteLabel, note, vermerkLabel, vermerk, notenspiegelPane);
        zeigen(true, kommentarLabel, kommentarBox);
        zeigen(true, semesterLabel, semesterBox, terminLabel, terminBox);
        ergebnisGruppe.selectToggle(geplantWahl);
        note.clear();
        kommentar.clear();
        vermerk.clear();
        notenspiegelFelder.values().forEach(TextField::clear);
        datumFeld.setValue(null);
        datumFeld.getEditor().setText("");
        sichtbar(datumHinweis, false);
        uhrzeitFeld.setText("");
        ortFeld.setText("");
        artAuswahl.setValue(de.studienplaner.model.Pruefungsform.KLAUSUR);
        wirdGefuellt = false;
        knoepfeSetzen(Sprache.t("Einplanen", "Schedule"), null);
    }

    /** Ein Modul wurde gewählt (nur "Neu mit Auswahl"): Semester und Termine dieses Moduls laden. */
    private void modulGewaehlt(ModulZeile gewaehlt) {
        modul = gewaehlt;
        wirdGefuellt = true;
        if (gewaehlt == null) {
            semesterKandidaten = List.of();
            semesterAuswahlFuellen(List.of(), false, null);
        } else {
            semesterKandidaten = modulService.einplanbareSemester(gewaehlt.id());
            Integer wunsch = vorSemester != null ? vorSemester : studiengang.getAktuellesSemester();
            semesterAuswahlFuellen(semesterKandidaten, false, wunsch);
        }
        wirdGefuellt = false;
        // Der vorgeschlagene Termin gilt nur, wenn auch das vorgeschlagene Semester gewählt wurde.
        boolean wieVorgeschlagen = vorSemester != null && vorSemester.equals(gewaehltesSemester());
        terminAuswahlAktualisieren(wieVorgeschlagen ? vorTermin : null);
        phaseAktualisieren(true);
    }

    // ---------- Auswahllisten ----------

    private void semesterAuswahlFuellen(List<Integer> passend, boolean mitUnbekannt, Integer vorbelegung) {
        List<Integer> werte = new ArrayList<>();
        if (mitUnbekannt) {
            werte.add(0);
        }
        werte.addAll(passend);
        Formularbausteine.auswahlFuellen(semesterAuswahl, werte, Sprache.t("Semester auswählen", "Choose semester"),
                modus == Modus.NEU_AUSWAHL && modul == null ? Sprache.t("Wähle zuerst ein Modul", "Choose a module first")
                        : modul != null && gesperrteModule.containsKey(modul.id()) ? gesperrteModule.get(modul.id())
                        : Sprache.t("kein passendes freies Semester", "no suitable free semester"));
        Integer wunsch = vorbelegung == null ? Integer.valueOf(0) : vorbelegung;
        if (werte.contains(wunsch)) {
            semesterAuswahl.setValue(wunsch);
        } else if (!werte.isEmpty()) {
            Integer aktuell = studiengang.getAktuellesSemester();
            semesterAuswahl.setValue(werte.contains(aktuell) ? aktuell : werte.get(0));
        }
    }

    private void semesterFuerBearbeitenFuellen(Integer vorbelegung) {
        semesterAuswahlFuellen(semesterKandidaten, !geplantWahl.isSelected(), vorbelegung);
    }

    /** Termin-Auswahl: nur die Termine, die der Service für dieses Semester als möglich liefert. */
    private void terminAuswahlAktualisieren(Integer bevorzugt) {
        Integer semester = gewaehltesSemester();
        List<Integer> termine;
        if (semester == null || (bearbeitet == null && modul == null)) {
            termine = List.of();
            semester = null;
        } else if (bearbeitet != null) {
            termine = modulService.termineFuerVersuch(bearbeitet.id(), semester);
        } else {
            termine = modulService.einplanbareTermine(modul.id(), semester);
        }
        Integer bisher = bevorzugt != null ? bevorzugt : terminAuswahl.getValue();
        Formularbausteine.terminAuswahlFuellen(terminAuswahl, termine, bisher, semester == null);
    }

    private int gewaehlterTermin() {
        Integer wert = terminAuswahl.getValue();
        return wert == null ? 1 : wert;
    }

    /** Gewähltes Semester; "unbekannt" (0) wird null. */
    private Integer gewaehltesSemester() {
        Integer wert = semesterAuswahl.getValue();
        return wert == null || wert == 0 ? null : wert;
    }

    private Versuchsergebnis gewaehltesErgebnis() {
        return geplantWahl.isSelected() ? Versuchsergebnis.GEPLANT
                : bestandenWahl.isSelected() ? Versuchsergebnis.BESTANDEN : Versuchsergebnis.NICHT_BESTANDEN;
    }

    /** Das Ergebnis, das nach dem Speichern gelten soll (bei nicht änderbarem Ergebnis das jetzige). */
    private Versuchsergebnis zielErgebnis() {
        if (bearbeitet == null) {
            return modus == Modus.NEU_AUSWAHL ? gewaehltesErgebnis() : Versuchsergebnis.GEPLANT;
        }
        return bearbeitet.ergebnisAenderbar() ? gewaehltesErgebnis() : bearbeitet.ergebnis();
    }

    /** Note und Notenspiegel hängen am gewählten Ergebnis. */
    private void ergebnisAbhaengigesAnpassen() {
        if (modus == Modus.NEU_FEST) {
            return;
        }
        Versuchsergebnis ziel = zielErgebnis();
        zeigen(ziel == Versuchsergebnis.BESTANDEN, noteLabel, note);
        // Der Notenspiegel gehört nur zu Klausuren mit Ergebnis; bei Sprache.t("Geplant", "Planned") bleiben die Daten erhalten.
        zeigen(ziel != Versuchsergebnis.GEPLANT, notenspiegelPane);
        notenspiegelAktualisieren();
    }

    private void zaehlerAktualisieren() {
        int laenge = kommentar.getText() == null ? 0 : kommentar.getText().length();
        zaehler.setText(laenge + " / " + Versuch.MAX_KOMMENTAR_LAENGE);
        zaehler.setTextFill(laenge > Versuch.MAX_KOMMENTAR_LAENGE ? Tokenfarbe.von("-token-fehler") : Tokenfarbe.von("-token-text-grau")); // Runde 10: lesbar auf dunkel
    }

    /** Live-Zeile unter dem Notenspiegel: Teilnehmer, eigene Note und Prozentrang. */
    private void notenspiegelAktualisieren() {
        if (modus == Modus.NEU_FEST) {
            return;
        }
        Map<String, Integer> werte = new LinkedHashMap<>();
        for (Map.Entry<String, TextField> e : notenspiegelFelder.entrySet()) {
            try {
                werte.put(e.getKey(), Notenspiegel.zahl(e.getValue().getText()));
            } catch (IllegalArgumentException fehler) {
                werte.put(e.getKey(), 0);
            }
        }
        Double eigene = null;
        if (zielErgebnis() == Versuchsergebnis.BESTANDEN) {
            try {
                eigene = Notenformat.parsen(note.getText());
            } catch (IllegalArgumentException fehler) {
                eigene = null;
            }
        }
        Notenspiegel.Prozentrang rang = Notenspiegel.berechnen(werte, eigene);
        // Ein leerer Notenspiegel (alle Felder leer) zählt nicht: keine Zeile, keine Warnung.
        if (rang.teilnehmer() == 0) {
            notenspiegelZeile.setText("");
            sichtbar(notenspiegelZeile, false);
            notenspiegelWarnung.zeigen(MeldungBox.Typ.WARNUNG, "");
            return;
        }
        sichtbar(notenspiegelZeile, true);
        String notenText = eigene == null ? "" : " · Deine Note " + Notenformat.formatieren(eigene);
        notenspiegelZeile.setText(Sprache.t("Teilnehmer: ", "Participants: ") + rang.teilnehmer() + notenText + " → " + rang.satz());
        String warnung = rang.warnung();
        notenspiegelWarnung.zeigen(MeldungBox.Typ.WARNUNG, warnung == null ? "" : warnung);
    }

    // ---------- Speichern ----------

    /** Nimmt den roten Rahmen weg. */
    private void fehlerLoeschen() {
        if (fehlerFeld != null) {
            FehlerZelle.setzen(fehlerFeld, false);
            fehlerFeld = null;
        }
    }

    /** Rahmt das Eingabefeld rot, zu dem der Fehlertext eindeutig passt (Uhrzeit, Datum, Termin, Semester). */
    private void fehlerMarkieren(String text) {
        fehlerLoeschen();
        if (text == null) {
            return;
        }
        Node feld = null;
        if (text.contains("Uhrzeit") || text.toLowerCase(java.util.Locale.ROOT).contains("time")) {
            feld = uhrzeitFeld;
        } else if (text.contains("Prüfungsphase") || text.contains("Datum")) {
            feld = datumFeld;
        } else if (text.contains("Termin")) {
            feld = terminAuswahl;
        } else if (text.contains("Semester")) {
            feld = semesterAuswahl;
        }
        if (feld != null && !FehlerZelle.hat(feld)) {
            FehlerZelle.setzen(feld, true);
            fehlerFeld = feld;
        }
    }

    /** Das Feld, das {@link #feldVorwaehlen} fokussiert. */
    Node vorwahlFeldFuerTest(String spalte) {
        return "Datum".equals(spalte) ? datumFeld : "Uhrzeit".equals(spalte) ? uhrzeitFeld : ortFeld; // der Fokus des Datumsfeldes liegt beim Picker selbst
    }

    void datumSetzenFuerTest(String text) {
        datumFeld.getEditor().setText(text);
    }

    javafx.scene.control.Button fruehererKnopfFuerTest() {
        return fruehererKnopf;
    }

    Node fruehererBereichFuerTest() {
        return fruehererBereich;
    }

    ComboBox<de.studienplaner.model.Pruefungsform> artFuerTest() {
        return artAuswahl;
    }

    /** Hat der Nutzer die Rückfrage "geplanter Termin wird Fehlversuch" mit Weiter beantwortet? */
    private de.studienplaner.service.GeplantRegel.Wahl bestaetigt = de.studienplaner.service.GeplantRegel.Wahl.FRAGEN;

    /** Fragt vor dem Speichern, wenn der Termin einen geplanten Versuch zum Fehlversuch macht (Regel "ein geplanter Versuch je Modul"). */
    private de.studienplaner.service.GeplantRegel.Wahl geplantBestaetigen(LocalDate datum) {
        if (datum == null) {
            return de.studienplaner.service.GeplantRegel.Wahl.FRAGEN;
        }
        de.studienplaner.service.GeplantRegel.Folge folge;
        if (bearbeitet == null) {
            Integer semester = gewaehltesSemester();
            folge = modul == null || semester == null ? null : modulService.geplantFolge(modul.id(), semester, datum);
        } else {
            folge = Objects.equals(datum, bearbeitet.datum()) ? null : klausurService.geplantFolge(bearbeitet.id(), datum);
        }
        if (folge == null || folge.aktion() != de.studienplaner.service.GeplantRegel.Aktion.DURCHFALLEN) {
            return de.studienplaner.service.GeplantRegel.Wahl.FRAGEN;
        }
        de.studienplaner.service.GeplantRegel.Wahl wahl = FehlversuchFrage.fragen(folge.text());
        if (wahl == null) {
            throw new Abgebrochen();
        }
        return wahl;
    }

    /** Speichert wie Sprache.t("Aktualisieren", "Update")/Sprache.t("Einplanen", "Schedule"); true = gelungen (bei einem Fehler steht die Meldung im Formular). */
    boolean speichern() {
        fehlerLoeschen();
        freigabeAktualisieren();
        if (FehlerKonzept.zeigen(fehler(), knopfBereich)) {
            return false;
        }
        try {
            // 1. Alles Eingegebene lesen und prüfen, bevor etwas gespeichert wird.
            LocalDate datum = Datumsformat.datumLesen(datumFeld.getEditor().getText());
            // Ohne Datum gibt es weder Uhrzeit noch Ort (Hinweiszeile unter dem Datum).
            // Leeres Feld = keine Uhrzeit, 00:00 ist eine echte Uhrzeit, Ungültiges wird abgelehnt (Datumsformat).
            LocalTime eingegeben = Datumsformat.uhrzeitOptional(uhrzeitFeld.getText());
            LocalTime uhrzeit = eingegeben;
            String ort = ortFeld.getText();
            KlausurService.terminPruefen(datum, uhrzeit, ort);
            // Das Datum muss in der Prüfungsphase des gewählten Semesters liegen (der Service prüft es ebenfalls).
            klausurService.datumPruefen(gewaehltesSemester(), studiengang.getAktuellesSemester(), datum);
            List<String> meldungen = new ArrayList<>();
            Map<String, Integer> spiegel = notenspiegelLesen();
            bestaetigt = geplantBestaetigen(datum);
            if (bearbeitet == null) {
                einplanen(datum, uhrzeit, ort, spiegel, meldungen);
            } else {
                versuchSpeichern(datum, uhrzeit, ort, spiegel, meldungen);
            }
            gespeichert.accept(meldungen.isEmpty() ? Sprache.t("Keine Änderung.", "No change.") : String.join(" ", meldungen));
            String zwei = bearbeitet == null ? modulService.zweiGeplantText(modul.id()) : klausurService.zweiGeplantText(bearbeitet.id());
            if (zwei != null) {
                Statusband.zeigen(MeldungBox.Typ.WARNUNG, zwei); // erlaubt, nur ein Hinweis; ohne zweiten geplanten Versuch erscheint er nie
            }
            return true;
        } catch (Abgebrochen abbruch) {
            return false; // Rückfrage mit "Abbrechen" beantwortet: nichts gespeichert
        } catch (IllegalArgumentException fehler) {
            fehlerMarkieren(fehler.getMessage());
            FehlerKonzept.amFeld(fehlerFeld, fehler.getMessage(), knopfBereich);
            return false;
        }
    }

    private Map<String, Integer> notenspiegelLesen() {
        Map<String, Integer> werte = new LinkedHashMap<>();
        for (Map.Entry<String, TextField> e : notenspiegelFelder.entrySet()) {
            String text = e.getValue().getText();
            if (text != null && !text.isBlank()) {
                werte.put(e.getKey(), Notenspiegel.zahl(text));
            }
        }
        return werte;
    }

    /**
     * Neuer Versuch: erst einplanen (mit allen Regeln des Planers), danach - falls ein Ergebnis, ein Kommentar oder ein
     * Notenspiegel angegeben ist - dieselben Schritte wie beim Bearbeiten. Schlägt ein späterer Schritt fehl oder
     * bricht der Nutzer die Rückfrage ab, wird der neue Versuch wieder gelöscht: Es bleibt nichts zurück.
     */
    private void einplanen(LocalDate datum, LocalTime uhrzeit, String ort, Map<String, Integer> spiegel,
                           List<String> meldungen) {
        if (modul == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte ein Modul auswählen.", "Please choose a module."));
        }
        Integer semester = gewaehltesSemester();
        if (semester == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte ein Semester auswählen.", "Please choose a semester."));
        }
        int termin = gewaehlterTermin();
        Versuchsergebnis ziel = zielErgebnis();
        modulService.einplanen(modul.id(), semester, termin, datum, uhrzeit, ort, bestaetigt);
        meldungen.add("Versuch für " + semesterMitLage(studiengang, semester)
                + Formularbausteine.terminZusatz(termin) + " eingeplant.");
        if (artAuswahl.getValue() != de.studienplaner.model.Pruefungsform.KLAUSUR) {
            modulService.versuche(modul.id()).stream()
                    .filter(v -> semester.equals(v.semester()) && v.terminNr() != null && v.terminNr() == termin)
                    .findFirst().ifPresent(v -> klausurService.artSetzen(v.id(), artAuswahl.getValue()));
        }
        boolean weiteres = ziel != Versuchsergebnis.GEPLANT || !textOderLeer(kommentar.getText()).isBlank();
        if (!weiteres) {
            return;
        }
        VersuchZeile neu = modulService.versuche(modul.id()).stream()
                .filter(v -> semester.equals(v.semester()) && v.terminNr() != null && v.terminNr() == termin)
                .findFirst().orElseThrow();
        VersuchZeile vorher = bearbeitet;
        bearbeitet = neu;
        try {
            versuchSpeichern(datum, uhrzeit, ort, spiegel, meldungen);
            bearbeitet = vorher;
        } catch (RuntimeException fehler) {
            try {
                modulService.versuchLoeschen(neu.id());
            } catch (IllegalArgumentException ignoriert) {
                // Der Versuch bleibt dann eingeplant; die Fehlermeldung unten nennt den eigentlichen Grund.
            }
            bearbeitet = vorher;
            meldungen.clear();
            throw fehler;
        }
    }

    /**
     * Speichert die Änderungen mit den vorhandenen Service-Methoden. Reihenfolge:
     * 1. Rückfrage zu den Folgen (vor jeder Änderung; Abbrechen speichert nichts),
     * 2. Kommentar (ein zu langer Text ändert dann nichts anderes),
     * 3. Termin und Semester, Ergebnis,
     * 4. Klausurtermin (Datum, Uhrzeit, Ort), 5. Notenspiegel (nur bei Ergebnis).
     * Kein Service löscht dabei von selbst ein Datum; geleert wird es nur, wenn das Feld leer ist.
     */
    private void versuchSpeichern(LocalDate datum, LocalTime uhrzeit, String ort, Map<String, Integer> spiegel,
                                  List<String> meldungen) {
        VersuchZeile v = bearbeitet;
        ModulZeile neu = modul;
        Versuchsergebnis ziel = zielErgebnis();
        Integer semester = gewaehltesSemester();
        boolean semesterAendert = !Objects.equals(semester, v.semester());
        int termin = semester == null ? 1 : gewaehlterTermin();
        boolean nurTerminAendert = !semesterAendert && semester != null && v.terminNr() != null
                && termin != v.terminNr();
        Double wert = ziel == Versuchsergebnis.BESTANDEN ? optionaleNote() : null; // leer = B

        // 1. Rückfrage zuerst.
        ErgebnisFolgen folgen = null;
        if (ziel != v.ergebnis() && ziel != Versuchsergebnis.GEPLANT) {
            folgen = folgenBestaetigt(modulService, studiengang, v, ziel == Versuchsergebnis.BESTANDEN);
            if (folgen == null) {
                throw new Abgebrochen();
            }
        }
        // 2. Kommentar.
        neu = kommentarSpeichern(modulService, modul.id(), v, kommentar.getText(), meldungen, neu);
        if (nurTerminAendert) {
            neu = modulService.versuchTerminAendern(v.id(), termin);
            meldungen.add(Sprache.englisch() ? "Date slot changed to " + termin + "." : "Termin auf " + termin + ". Termin geändert.");
        }

        // 3. Semester und Ergebnis.
        if (v.ergebnis() == Versuchsergebnis.GEPLANT) {
            if (semesterAendert) {
                if (semester == null) {
                    throw new IllegalArgumentException(Sprache.t("Ein eingeplanter Versuch braucht ein Semester.", "A scheduled attempt needs a semester."));
                }
                neu = modulService.versuchSemesterAendern(v.id(), semester, termin);
                meldungen.add("Versuch auf " + semesterMitLage(studiengang, semester)
                        + Formularbausteine.terminZusatz(termin) + " verschoben.");
            }
            if (ziel != Versuchsergebnis.GEPLANT) {
                neu = ergebnisSetzen(modulService, studiengang, modul.id(), v, ziel, wert, folgen, neu, meldungen);
            }
        } else if (ziel == Versuchsergebnis.GEPLANT) {
            if (v.semester() == null && semester == null) {
                throw new IllegalArgumentException(Sprache.t("Bitte ein Semester auswählen.", "Please choose a semester."));
            }
            if (v.semester() != null && semesterAendert) {
                if (semester == null) {
                    throw new IllegalArgumentException(Sprache.t("Ein eingeplanter Versuch braucht ein Semester.", "A scheduled attempt needs a semester."));
                }
                neu = modulService.versuchSemesterAendern(v.id(), semester, termin);
            }
            modulService.ergebnisZuruecksetzen(v.id(), v.semester() == null ? semester : null);
            if (v.semester() == null && termin == 2) {
                modulService.versuchTerminAendern(v.id(), 2);
            }
            Integer nummer = semester != null ? semester : v.semester();
            meldungen.add("Versuch für " + (nummer == null ? "das Semester" : semesterMitLage(studiengang, nummer))
                    + " auf 'Geplant' zurückgesetzt.");
        } else {
            neu = ergebnisSetzen(modulService, studiengang, modul.id(), v, ziel, wert, folgen, neu, meldungen);
            if (semesterAendert) {
                modulService.versuchSemesterAendern(v.id(), semester, termin);
                String ziel2 = semester == null ? "unbekannt" : semesterMitLage(studiengang, semester);
                meldungen.add(Sprache.englisch() ? "Semester of the attempt changed to " + ziel2 + "." : "Semester des Versuchs auf " + ziel2 + " geändert.");
            }
        }

        // 4. Klausurtermin, nur wenn er sich geändert hat.
        String bereinigterOrt = ort == null || ort.isBlank() ? null : ort.strip();
        if (!Objects.equals(datum, v.datum()) || !Objects.equals(uhrzeit, v.uhrzeit())
                || !Objects.equals(bereinigterOrt, v.ort())) {
            // Regel "Ergebnis ändern": Wurde die Rückfrage bestätigt und das Ergebnis nicht neu gesetzt, ist der Versuch danach wieder geplant
            klausurService.terminSetzen(v.id(), datum, uhrzeit, ort, bestaetigt, ergebnisBestaetigt && ziel == v.ergebnis());
            meldungen.add(datum == null ? Sprache.t("Termin entfernt.", "Date removed.") : Sprache.t("Klausurtermin gespeichert.", "Exam date saved."));
        }
        if (artAuswahl.getValue() != klausurService.art(v.id())) {
            klausurService.artSetzen(v.id(), artAuswahl.getValue());
            meldungen.add(Sprache.t("Art gespeichert.", "Type saved."));
        }
        // 5. Notenspiegel: nur bei einem Ergebnis; bei Sprache.t("Geplant", "Planned") bleiben die Daten unverändert.
        if (ziel != Versuchsergebnis.GEPLANT) {
            Map<String, Integer> alt = v.notenspiegel() == null ? Map.of() : v.notenspiegel();
            if (!alt.equals(spiegel)) {
                klausurService.notenspiegelSetzen(v.id(), spiegel);
                meldungen.add(Sprache.t("Notenspiegel gespeichert.", "Grade distribution saved."));
            }
        }
    }

    private Double optionaleNote() {
        return Notenformat.parsen(note.getText());
    }

    // ---------- gemeinsame Bausteine (auch von VersuchAnsicht genutzt) ----------

    static String semesterText(Studiengang studiengang, VersuchZeile versuch) {
        return versuch.semester() == null ? UNBEKANNT : semesterMitLage(studiengang, versuch.semester());
    }

    static String textOderLeer(String text) {
        return text == null ? "" : text;
    }

    /** Speichert einen geänderten Kommentar (zuerst, damit ein zu langer Text nichts anderes verändert). */
    static ModulZeile kommentarSpeichern(ModulService modulService, Long modulId, VersuchZeile v,
                                         String neuerKommentar, List<String> meldungen, ModulZeile aktuell) {
        if (textOderLeer(neuerKommentar).strip().equals(textOderLeer(v.kommentar()))) {
            return aktuell;
        }
        meldungen.add(Sprache.t("Kommentar gespeichert.", "Comment saved."));
        return modulService.kommentarAendern(modulId, v.id(), neuerKommentar);
    }

    /**
     * Bringt den Versuch auf das Ziel-Ergebnis (Bestanden oder Nicht bestanden) und sammelt die Meldung.
     * Die Rückfrage zu den Folgen ist vorher schon beantwortet (folgen); null, wenn es nichts zu fragen gab.
     */
    static ModulZeile ergebnisSetzen(ModulService modulService, Studiengang studiengang, Long modulId, VersuchZeile v, Versuchsergebnis ziel,
                                     Double wert, ErgebnisFolgen folgen, ModulZeile aktuell,
                                     List<String> meldungen) {
        String wo = v.semester() == null ? Sprache.t("unbekanntes Semester", "unknown semester") : semesterMitLage(studiengang, v.semester());
        if (ziel == v.ergebnis()) {
            if (ziel == Versuchsergebnis.NICHT_BESTANDEN) {
                meldungen.add(Sprache.t("Der Versuch ist schon 'Nicht bestanden'.", "The attempt is already 'Failed'."));
            } else if (!Objects.equals(v.note(), wert)) {
                // Schon bestanden: nur die Note ändern.
                ModulZeile neu = modulService.noteKorrigieren(modulId, wert, null);
                meldungen.add("Note von " + Notenformat.anzeige(true, v.note()) + " auf "
                        + Notenformat.anzeige(true, wert) + " geändert.");
                return neu;
            }
            return aktuell;
        }
        ModulZeile neu = modulService.ergebnisAendern(v.id(), ziel, wert);
        String anfang = (Sprache.englisch() ? "Result for " + wo + " saved: " : "Ergebnis für " + wo + " gespeichert: ") + ziel.getAnzeigename()
                + (ziel == Versuchsergebnis.BESTANDEN ? " (" + Notenformat.anzeige(true, wert) + ")" : "");
        meldungen.add(folgen == null ? anfang + "." : erfolgText(studiengang, anfang, folgen));
        return neu;
    }

    /**
     * Rückfrage vor einem Ergebnis, wenn es Folgen hat (frühere werden Sprache.t("Nicht bestanden", "Failed"), spätere werden
     * gelöscht, mit Liste) oder bei einem Fehlversuch der letzte mögliche Versuch ist. Standard ist "Abbrechen".
     *
     * @return die Vorschau, wenn eingetragen werden soll; null, wenn der Nutzer abgebrochen hat
     */
    static ErgebnisFolgen folgenBestaetigt(ModulService modulService, Studiengang studiengang, VersuchZeile v, boolean bestanden) {
        ErgebnisFolgen vorschau = modulService.ergebnisFolgen(v.id(), bestanden);
        boolean letzter = !bestanden && vorschau.letzterVersuch();
        if (!vorschau.hatFolgen() && !letzter) {
            return vorschau;
        }
        // Runde 13c: Frage als Titel, darunter je Folge ein Punkt (gelöschte Versuche als Liste, frühere, letzter Versuch).
        List<String> teile = new ArrayList<>();
        if (!vorschau.geloeschteVersuche().isEmpty()) {
            teile.add(Sprache.t("Gelöscht:", "Deleted:") + "\n" + vorschau.geloeschteVersuche().stream()
                    .map(g -> semesterText(studiengang, g) + " " + Notenformat.ergebnisAnzeigeLang(g.ergebnis(), g.note()))
                    .collect(Collectors.joining("\n")));
        }
        if (!vorschau.semesterAufNichtBestanden().isEmpty()) {
            teile.add(Sprache.t("Nicht bestanden: ", "Failed: ") + liste(studiengang, vorschau.semesterAufNichtBestanden()));
        }
        if (letzter) {
            teile.add(Sprache.t("Letzter möglicher Versuch.", "Last possible attempt."));
        }
        boolean ja = bestaetigen(bestanden ? Sprache.t("Bestanden eintragen?", "Record pass?") : Sprache.t("Fehlversuch eintragen?", "Record failed attempt?"),
                String.join("\n\n", teile), Sprache.t("Eintragen", "Add"));
        return ja ? vorschau : null;
    }

    /** [1, 3] → "S1 WiSe 25/26, S3 WiSe 26/27" (Semester-Namen aus {@code SemesterName}). */
    static String liste(Studiengang studiengang, List<Integer> semester) {
        return semester.stream().map(n -> semesterMitLage(studiengang, n)).collect(Collectors.joining(", "));
    }

    /** Grüne Meldung nach dem Eintragen, z. B. "Ergebnis für Semester 2 gespeichert: Bestanden (1,7). …". */
    static String erfolgText(Studiengang studiengang, String anfang, ErgebnisFolgen folgen) {
        List<String> teile = new ArrayList<>();
        if (!folgen.semesterAufNichtBestanden().isEmpty()) {
            teile.add(liste(studiengang, folgen.semesterAufNichtBestanden())
                    + (Sprache.englisch() ? (folgen.semesterAufNichtBestanden().size() == 1 ? " was" : " were") : folgen.semesterAufNichtBestanden().size() == 1 ? " wurde" : " wurden")
                    + Sprache.t(" auf 'Nicht bestanden' gesetzt", " set to 'Failed'"));
        }
        if (!folgen.geloeschteSemester().isEmpty()) {
            teile.add(liste(studiengang, folgen.geloeschteSemester())
                    + (Sprache.englisch() ? (folgen.geloeschteSemester().size() == 1 ? " was" : " were") : folgen.geloeschteSemester().size() == 1 ? " wurde" : " wurden") + Sprache.t(" gelöscht", " deleted"));
        }
        return anfang + "." + (teile.isEmpty() ? "" : " " + String.join(", ", teile) + ".");
    }
}
