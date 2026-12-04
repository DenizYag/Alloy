package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.service.AufgabenBegriffe;
import de.studienplaner.service.Sprache;
import de.studienplaner.service.AufgabenTerminRegeln;
import de.studienplaner.service.Bearbeitungszeit;
import de.studienplaner.service.EintragZeile;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderEingabe;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.ModulAuswahl;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.SemesterDatum;
import de.studienplaner.service.LernplanText;
import de.studienplaner.service.StandardDatum;
import de.studienplaner.service.SerienBegriffe;
import de.studienplaner.service.VorkommenZusammenbau;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Eingabeformular für Kalendereinträge (schmale Spalte links, Beschriftung über dem Feld). Erst nach der
 * Wahl der Art erscheinen die passenden Felder. Dasselbe Formular dient zum Anlegen und Bearbeiten; beim
 * Bearbeiten darf die Art wechseln (gleiche Felder behalten ihren Wert). Alle Regeln prüft der KalenderService.
 * Für die Art "Arbeit" erscheint stattdessen das gemeinsame {@link EinsatzFormular} (dasselbe wie im Arbeit; mit
 * Job-Profil, Serien-Bearbeitung und Ausnahmen); eine bestehende Arbeit lässt sich nicht in eine andere Art verwandeln
 * und umgekehrt, deshalb ist "Arbeit" beim Bearbeiten eines anderen Eintrags gesperrt.
 */
class KalenderFormular extends VBox {

    /** Eintrag der Modulauswahl; id null = "kein Modul". */
    private record ModulWahl(Long id, String name) {
    }

    /** Eintrag der Auswahl "Bis": Semesterende, frei gewähltes Datum oder ohne Ende. */
    private record BisWahl(Art art, SemesterDatum semester, String text) {
        enum Art { SEMESTER, DATUM, OHNE }
    }

    private static final ModulWahl KEIN_MODUL = new ModulWahl(null, Sprache.t("kein Modul", "no module"));
    private static final List<DayOfWeek> WOCHE = List.of(DayOfWeek.values());
    private static final BisWahl BIS_DATUM = new BisWahl(BisWahl.Art.DATUM, null, Sprache.t("Datum wählen", "Choose date"));
    private static final BisWahl BIS_OHNE = new BisWahl(BisWahl.Art.OHNE, null, Sprache.t("Ohne Ende", "No end"));

    private final KalenderService service;
    private final JobService jobService;
    private final Long studiengangId;
    // Wird nach Speichern und Löschen aufgerufen (die Liste lädt neu).
    private final Runnable geaendert;
    // Das Formular der Art "Arbeit" (gemeinsam mit dem Arbeit).
    private final EinsatzFormular einsatz;
    // true beim Bearbeiten eines anderen Eintrags als Arbeit: "Arbeit" ist dann nicht wählbar.
    private boolean arbeitGesperrt;
    // Das aktuelle Semester des Profils (Vorgabe für Start und Ende).
    private final SemesterDatum aktuellesSemester;

    private final Label kopf = ueberschrift(Sprache.t("Eintrag hinzufügen", "Add entry"));
    /** Ein Eintrag der Art-Auswahl: der Platzhalter, eine Zwischenüberschrift oder eine echte Art. */
    private record ArtWahl(KalenderArt art, String text, boolean ueberschrift) {
    }

    private static final ArtWahl PLATZHALTER = new ArtWahl(null, Sprache.t("Bitte auswählen", "Please select"), false);
    private final ComboBox<ArtWahl> artAuswahl = new ComboBox<>();
    private final Label artHilfe = new Label();
    // Serien-Bearbeitung (wie im Einsatz-Formular): "Nur diesen …" / "Alle … der Serie" für jede wiederholende Art.
    private final RadioButton nurDieser = new RadioButton();
    private final RadioButton alleSerie = new RadioButton();
    private final ToggleGroup umfangGruppe = new ToggleGroup();
    private final Label umfangHinweis = Formularbausteine.grauerText("");
    private final VBox umfangBox = new VBox(4, nurDieser, alleSerie, umfangHinweis);
    private VBox artBox;
    private VBox wochentageBox;
    private HBox wochentageZeile;
    private VBox verfuegbarTagBox;
    private VBox fristTagBox;
    private VBox faelligDatumBox;
    // P6: die Beschriftungen, deren Wort an der Art hängt, als Referenzen (kein Zugriff über Kinder-Indizes)
    private final Label fristTagName = Formularbausteine.beschriftung(Sprache.t("Abgabe bis (Wochentag)", "Due by (weekday)"));
    private final Label faelligDatumName = Formularbausteine.beschriftung(Sprache.t("Abgabe bis (Datum)", "Due by (date)"));
    private final Label ausnahmeFristName = Formularbausteine.beschriftung(Sprache.t("Abgabe bis (Datum)", "Due by (date)"));
    private final Label vonName = Formularbausteine.beschriftung(Sprache.t("Von", "From"));
    private VBox woechentlichHuelle;
    private VBox mitFristHuelle;
    private VBox zeitraumHuelle;
    // true beim Bearbeiten eines Eintrags einer Serie (nicht Arbeit): Dann gilt "Nur diesen …" oder "Alle … der Serie".
    private boolean serieModus;
    // Der gewählte Tag der Serie (für "Nur diesen …").
    private LocalDate vorkommen;
    private String felderBasis = "";
    // Grund, warum das Modul gesperrt ist (bestanden); null = frei. Die Serien-Sperre kommt dazu.
    private String modulGrundBasis;
    private static final String TITEL_PLATZHALTER = Sprache.t("z. B. Übungsblatt 3", "e.g. Exercise sheet 3");
    private static final String TITEL_TIPP = Sprache.t("Höchstens 80 Zeichen.", "At most 80 characters.");
    private final TextField titelFeld = new TextField();
    private final ComboBox<ModulWahl> modulAuswahl = new ComboBox<>();
    private final Label modulHinweis = Formularbausteine.grauerText(ModulAuswahl.KEINE_OFFENEN);
    private final Label lernplanHinweis = Formularbausteine.grauerText("");
    private List<ModulZeile> alleModule = List.of();
    private final TextField ortFeld = new TextField();
    private final TextArea kommentarFeld = new TextArea();

    // Fester Termin
    private final List<ToggleButton> tagesKnoepfe = WOCHE.stream().map(KalenderFormular::tagesKnopf).toList();
    private final TextField beginnFeld = new TextField();
    private final TextField endeFeld = new TextField();

    // Wöchentliche Aufgabe
    private final ComboBox<DayOfWeek> verfuegbarTag = tagAuswahl();
    private final TextField verfuegbarUhr = new TextField();
    private final SchalterZelle woechentlich = new SchalterZelle(Sprache.t("Wöchentlich", "Weekly"));
    private final SchalterZelle mitFrist = new SchalterZelle(Sprache.t("Mit Abgabefrist", "With due date"));
    private final ComboBox<DayOfWeek> fristTag = tagAuswahl();
    private final TextField fristUhr = new TextField();

    // Zeitraum (fester Termin und Aufgabe): "Von" (Standard heute) und "Bis" sind wählbar.
    private final DatePicker vonDatum = new DatePicker();
    private VBox vonBox;
    private final ComboBox<BisWahl> bisAuswahl = new ComboBox<>();
    private final DatePicker bisDatum = new DatePicker();
    private LocalDate startdatumWert;

    // Bei "Nur diesen Termin / diese Aufgabe": das Datum dieses einen Vorkommens (ein anderes Datum verschiebt nur dieses).
    private final DatePicker vorkommenDatumFeld = new DatePicker();
    private VBox vorkommenDatumBox;

    // Einmalige Frist
    private final DatePicker faelligDatum = new DatePicker();
    // Lauf Material-Wochen: bei einem Blatt aus dem Materialplan der Satz, dass eine geänderte Frist nur für dieses Blatt gilt.
    private final Label blattFristHinweis = new Label(de.studienplaner.service.MaterialplanText.BLATT_FRIST_NUR_DIESES);
    private final SchalterZelle mitVerfuegbarDatum = new SchalterZelle(Sprache.t("Verfügbar ab angeben", "Set available from"));
    private final DatePicker verfuegbarDatumFeld = new DatePicker();
    private final TextField einmaligVerfuegbarUhr = new TextField();
    // true, solange bearbeiten() die Art setzt (dann soll der Standard des Hakens nicht greifen).
    private boolean laedt;
    private final TextField faelligUhr = new TextField();

    private final VBox titelBox;
    private final VBox modulBox;
    private final VBox ortBox;
    private final VBox kommentarBox;
    private final VBox festerBox;
    private final VBox aufgabeBox;
    private final VBox fristBox;
    private final VBox verfuegbarBox;
    private final VBox zeitraumBox;
    private Label zeitraumKopf;
    private final VBox bisDatumBox;
    private final VBox bisBox;
    private final VBox fristFelder;
    private final HBox knopfBereich = new HBox();
    private final MeldungBox meldung = Formularbausteine.meldung();

    // null = Modus "Neu", sonst der bearbeitete Eintrag.
    private EintragZeile bearbeitet;

    // Geplante Bearbeitungszeit (nur Übungsblatt): Auswahl in Minuten, leer = "Nicht festgelegt" (Altbestand). Bei "Nur diesen
    // Termin" ist der erste Eintrag "Wie die Serie (…)" (WIE_SERIE). Die Wahl je Modus steht in dauerSerie bzw. dauerAusnahme.
    private final ComboBox<Integer> dauerAuswahl = new ComboBox<>();
    // "Nur diesen Termin" einer wöchentlichen Aufgabe: Datum von "Verfügbar ab" und "Abgabe bis" (ersetzt Wochentag und "Datum").
    private final DatePicker ausnahmeVerfuegbarDatum = new DatePicker();
    private final DatePicker ausnahmeFristDatum = new DatePicker();
    private VBox ausnahmeVerfuegbarBox;
    private VBox ausnahmeFristBox;
    // Das Datum von "Abgabe bis" ist eigens gesetzt (es wandert dann nicht mit "Verfügbar ab"); alterVerfuegbar = Stand vor der Änderung.
    private boolean fristEigens;
    private LocalDate alterVerfuegbar;
    private Integer dauerSerie;
    private Integer dauerAusnahme;
    private boolean dauerFuellt;
    private final VBox dauerBox;
    private final java.util.function.IntSupplier einheitsdauer;

    KalenderFormular(KalenderService service, JobService jobService, Long studiengangId, List<ModulZeile> module,
                     List<SemesterDatum> semester, Runnable geaendert, Runnable zuTaetigkeiten,
                     java.util.function.IntSupplier einheitsdauer) {
        this.service = service;
        this.einheitsdauer = einheitsdauer;
        this.jobService = jobService;
        this.studiengangId = studiengangId;
        this.geaendert = geaendert;
        this.einsatz = new EinsatzFormular(jobService, studiengangId, jobService.jobsListe(studiengangId), false,
                this::arbeitFertig, this::abbrechen, zuTaetigkeiten);
        this.aktuellesSemester = semester.stream().filter(SemesterDatum::aktuell).findFirst()
                .orElse(semester.get(0));

        // Art: nur die Namen. Der Typ ergibt sich aus der Art und dem Haken "Wöchentlich".
        // KLAUSUR ist keine wählbare Art (Klausuren gehören der Klausurübersicht).
        // Erster Eintrag: "Bitte auswählen" (wählbar, setzt zurück auf "nichts gewählt"). Dazu zwei nicht wählbare
        // Zwischenüberschriften: "Feste Termine" und "Aufgaben und Fristen".
        List<KalenderArt> waehlbar = java.util.Arrays.stream(KalenderArt.values())
                .filter(KalenderArt::isWaehlbar).toList();
        List<ArtWahl> eintraege = new java.util.ArrayList<>();
        eintraege.add(PLATZHALTER);
        eintraege.add(new ArtWahl(null, Sprache.t("Feste Termine", "Fixed events"), true));
        waehlbar.stream().filter(a -> a.getTyp() == KalenderTyp.FESTER_TERMIN)
                .forEach(a -> eintraege.add(new ArtWahl(a, a.getAnzeigename(), false)));
        eintraege.add(new ArtWahl(null, Sprache.t("Aufgaben und Fristen", "Tasks and deadlines"), true));
        waehlbar.stream().filter(a -> a.getTyp() != KalenderTyp.FESTER_TERMIN)
                .forEach(a -> eintraege.add(new ArtWahl(a, a.getAnzeigename(), false)));
        artAuswahl.getItems().setAll(eintraege);
        artAuswahl.setValue(PLATZHALTER);
        // Zellen der aufgeklappten Liste: Breite nie größer als die ComboBox (prefWidth 0); alle Namen passen ganz hinein.
        artAuswahl.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(ArtWahl wahl, boolean leer) {
                super.updateItem(wahl, leer);
                setPrefWidth(0);
                setTextOverrun(javafx.scene.control.OverrunStyle.CLIP); // feste Namen: nie "…" (die Breite reicht, geprüft in UiAufbauTest)
                getStyleClass().removeAll("art-eintrag", "art-gesperrt", "art-ueberschrift", "art-platzhalter", "auswahl-platzhalter");
                setDisable(false);
                if (leer || wahl == null) {
                    setText(null);
                    setMouseTransparent(false);
                    return;
                }
                setText(wahl.text());
                boolean gesperrt = arbeitGesperrt && wahl.art() == KalenderArt.ARBEIT;
                setMouseTransparent(wahl.ueberschrift() || gesperrt);
                setFocusTraversable(!wahl.ueberschrift() && !gesperrt);
                if (gesperrt) {
                    getStyleClass().add("art-gesperrt");
                } else if (wahl.ueberschrift()) {
                    // Immer gut lesbar: fett, dunkelgrau, kein Auswahl- oder Hover-Hintergrund, nicht anklickbar.
                    getStyleClass().add("art-ueberschrift");
                } else if (wahl == PLATZHALTER) {
                    // grau und nie wählbar, wie überall (Formularbausteine.platzhalterZelle)
                    getStyleClass().addAll("auswahl-platzhalter", "art-platzhalter");
                    setDisable(true);
                } else {
                    getStyleClass().add("art-eintrag");
                }
            }
        });
        artAuswahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(ArtWahl wahl) {
                return wahl == null ? "" : wahl.text();
            }

            @Override
            public ArtWahl fromString(String text) {
                return null;
            }
        });
        // Knopfzelle: zeigt die Wahl; beim Platzhalter grau kursiv.
        artAuswahl.setButtonCell(Formularbausteine.platzhalterZelle(ArtWahl::text, wahl -> wahl == PLATZHALTER, true, PLATZHALTER.text()));
        artAuswahl.setMaxWidth(Double.MAX_VALUE);

        titelFeld.setPromptText(TITEL_PLATZHALTER); // Pflicht: kein "optional"
        titelFeld.setTooltip(TooltipFabrik.geteilt(TITEL_TIPP));
        this.alleModule = module;
        modulAuswahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(ModulWahl wahl) {
                return wahl == null ? "" : wahl.name();
            }

            @Override
            public ModulWahl fromString(String text) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(modulAuswahl, Sprache.t("kein Modul", "no module"));
        modulAuswahl.setMaxWidth(Double.MAX_VALUE);
        Formularbausteine.optional(ortFeld, Sprache.t("Höchstens 100 Zeichen.", "At most 100 characters."));

        Formularbausteine.optional(kommentarFeld, Sprache.t("Höchstens 300 Zeichen.", "At most 300 characters."));
        kommentarFeld.setPrefRowCount(3);
        kommentarFeld.setWrapText(true);

        for (TextField uhr : List.of(beginnFeld, endeFeld, verfuegbarUhr, fristUhr, faelligUhr, einmaligVerfuegbarUhr)) {
            Formularbausteine.uhrzeitFeldEinrichten(uhr);
        }
        datumFeldEinrichten(bisDatum);
        datumFeldEinrichten(vorkommenDatumFeld);
        datumFeldEinrichten(ausnahmeVerfuegbarDatum);
        datumFeldEinrichten(ausnahmeFristDatum);
        datumFeldEinrichten(faelligDatum);
        datumFeldEinrichten(verfuegbarDatumFeld);
        verfuegbarTag.setMaxWidth(Double.MAX_VALUE);
        fristTag.setMaxWidth(Double.MAX_VALUE);

        datumFeldEinrichten(vonDatum);
        vonDatum.setTooltip(TooltipFabrik.geteilt(Sprache.t("Ab wann sich der Eintrag wiederholt. Vorbelegt mit heute.", "When the entry starts repeating. Prefilled with today.")));
        // Das Datum im Feld ist die Wahl des Nutzers; startdatumWert folgt ihm (ungültige Eingaben melden erst Speichern).
        vonDatum.getEditor().textProperty().addListener((o, alt, neu) -> {
            try {
                startdatumWert = Datumsformat.datumLesen(neu);
            } catch (IllegalArgumentException ungueltig) {
                // bleibt beim letzten gültigen Datum
            }
        });
        bisAuswahlFuellen(semester);

        // Gruppen je Typ
        HBox tage = tageZeile(tagesKnoepfe);
        wochentageZeile = tage;
        wochentageBox = feld(Sprache.t("Wochentage", "Weekdays"), tage);
        festerBox = new VBox(8, wochentageBox,
                new HBox(10, feld(Sprache.t("Beginn", "Start"), beginnFeld), feld(Sprache.t("Ende", "End"), endeFeld)));
        fristTagBox = feld(fristTagName, fristTag);
        verfuegbarTagBox = feld(Sprache.t("Verfügbar ab (Wochentag)", "Available from (weekday)"), verfuegbarTag);
        ausnahmeVerfuegbarBox = feld(Sprache.t("Verfügbar ab (Datum)", "Available from (date)"), ausnahmeVerfuegbarDatum);
        ausnahmeFristBox = feld(ausnahmeFristName, ausnahmeFristDatum);
        sichtbar(ausnahmeVerfuegbarBox, false);
        sichtbar(ausnahmeFristBox, false);
        fristFelder = new VBox(8, new HBox(10, fristTagBox, ausnahmeFristBox, feld(Sprache.t("Uhrzeit", "Time"), fristUhr)));
        mitFristHuelle = new VBox(mitFrist);
        aufgabeBox = new VBox(8, new HBox(10, verfuegbarTagBox, ausnahmeVerfuegbarBox,
                feld(Sprache.t("Uhrzeit", "Time"), verfuegbarUhr)), mitFristHuelle, fristFelder);
        bisBox = feld(Sprache.t("Bis", "Until"), bisAuswahl);
        bisDatumBox = new VBox(feld(Sprache.t("Datum", "Date"), bisDatum));
        vonBox = feld(vonName, vonDatum);
        zeitraumKopf = ueberschriftKlein(Sprache.t("Von wann bis wann wiederholt sich das?", "How long does this repeat?"));
        zeitraumBox = new VBox(8, zeitraumKopf, vonBox, bisBox, bisDatumBox);
        zeitraumHuelle = new VBox(zeitraumBox);
        woechentlichHuelle = new VBox(woechentlich);
        nurDieser.setToggleGroup(umfangGruppe);
        alleSerie.setToggleGroup(umfangGruppe);
        umfangGruppe.selectedToggleProperty().addListener((o, alt, neu) -> umfangGeaendert(neu));
        sichtbar(umfangBox, false);
        vorkommenDatumBox = feld(Sprache.t("Datum", "Date"), vorkommenDatumFeld);
        sichtbar(vorkommenDatumBox, false);
        // Einmalig (Haken "Wöchentlich" aus): optional "Verfügbar ab" mit Datum und Uhrzeit, dazu die Frist.
        verfuegbarBox = new VBox(8, new HBox(10, feld(Sprache.t("Verfügbar ab (Datum)", "Available from (date)"), verfuegbarDatumFeld),
                feld(Sprache.t("Uhrzeit", "Time"), einmaligVerfuegbarUhr)));
        faelligDatumBox = feld(faelligDatumName, faelligDatum);
        blattFristHinweis.getStyleClass().add("materialplan-hinweis");
        sichtbar(blattFristHinweis, false);
        fristBox = new VBox(8, mitVerfuegbarDatum, verfuegbarBox,
                new HBox(10, faelligDatumBox, feld(Sprache.t("Uhrzeit", "Time"), faelligUhr)), blattFristHinweis);
        titelBox = feld(Sprache.t("Titel", "Title"), titelFeld);
        modulBox = feld(Sprache.t("Modul", "Module"), new VBox(2, modulAuswahl, modulHinweis, lernplanHinweis));
        modulAuswahlFuellen(null);
        ortBox = feld(Sprache.t("Ort", "Place"), ortFeld);
        kommentarBox = feld(Sprache.t("Kommentar", "Comment"), kommentarFeld);
        dauerAuswahl.getItems().setAll(Bearbeitungszeit.auswahl());
        Formularbausteine.platzhalterAuswahl(dauerAuswahl, Bearbeitungszeit.NICHT_FESTGELEGT);
        dauerAuswahl.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Integer minuten) {
                return minuten == null ? "" : minuten == Bearbeitungszeit.WIE_SERIE
                        ? Bearbeitungszeit.wieDieSerie(dauerSerie) : Bearbeitungszeit.text(minuten);
            }

            @Override
            public Integer fromString(String text) {
                return null;
            }
        });
        dauerAuswahl.setMaxWidth(Double.MAX_VALUE);
        dauerBox = feld(Bearbeitungszeit.BESCHRIFTUNG, dauerAuswahl);
        // Die Hilfe steht als Tooltip am Dropdown und an der Beschriftung, nicht als Dauerzeile.
        dauerBox.getChildren().set(0, Formularbausteine.erklaertesLabel(Bearbeitungszeit.BESCHRIFTUNG, Bearbeitungszeit.HILFE));
        dauerAuswahl.setTooltip(TooltipFabrik.neu(Bearbeitungszeit.HILFE)); // eigener Tooltip: dauerFuellen setzt den Text später neu

        bisAuswahl.valueProperty().addListener((eigenschaft, vorher, jetzt) -> bisDatumAnpassen());
        titelFeld.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        modulAuswahl.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            freigabeAktualisieren();
            lernplanHinweisAktualisieren();
        });
        lernplanHinweisAktualisieren();
        tagesKnoepfe.forEach(k -> k.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren()));
        mitFrist.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> sichtbar(fristFelder, jetzt));
        mitVerfuegbarDatum.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> felderAnpassen());
        woechentlich.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> felderAnpassen());
        artAuswahl.valueProperty().addListener((eigenschaft, vorherWahl, jetztWahl) -> {
            // Zwischenüberschriften sind nicht wählbar: Mit der Tastatur wird zum nächsten echten Eintrag gesprungen.
            if (jetztWahl != null && jetztWahl.ueberschrift()) {
                List<ArtWahl> liste = artAuswahl.getItems();
                int ziel = liste.indexOf(jetztWahl) + (liste.indexOf(jetztWahl) > liste.indexOf(vorherWahl) ? 1 : -1);
                javafx.application.Platform.runLater(() -> artAuswahl.setValue(liste.get(Math.max(0, ziel))));
                return;
            }
            KalenderArt vorher = vorherWahl == null ? null : vorherWahl.art();
            KalenderArt jetzt = jetztWahl == null ? null : jetztWahl.art();
            // Beim Bearbeiten eines anderen Eintrags lässt sich nicht zu "Arbeit" wechseln (Arbeit braucht eine Job-Profil).
            if (jetzt == KalenderArt.ARBEIT && arbeitGesperrt) {
                javafx.application.Platform.runLater(() -> artAuswahl.setValue(vorherWahl));
                zeigeMeldung(Sprache.t("Eine Arbeit legst du als neuen Eintrag an.", "Create a job as a new entry."), Tokenfarbe.von("-token-hinweis"));
                return;
            }
            artHilfe.setText(jetzt == null ? "" : AufgabenBegriffe.hilfe(jetzt));
            // Der Hinweis zur Art steht nur beim Hinzufügen, nie beim Bearbeiten.
            sichtbar(artHilfe, jetzt != null && bearbeitet == null);
            // Standard des Hakens: an bei Übungsblatt und Folien, aus bei Hausarbeit, Präsentation, Sonstige Frist.
            if (!laedt && jetzt != null) {
                woechentlich.setSelected(jetzt.getTyp() == KalenderTyp.WOECHENTLICHE_AUFGABE); // Sport: aus = ein einzelner Termin
            }
            felderAnpassen();
            lernplanHinweisAktualisieren();
            // Neue Lerneinheit: Das Ende ergibt sich aus dem Beginn und der Einheitsdauer (Einstellungen).
            if (!laedt && jetzt == KalenderArt.LERNEINHEIT && vorher != KalenderArt.LERNEINHEIT) {
                try {
                    uhrSetzen(endeFeld, uhrLesen(beginnFeld).plusMinutes(einheitsdauer.getAsInt()), "10:00");
                } catch (IllegalArgumentException ungueltig) {
                    // der Beginn ist (noch) unlesbar: das Ende bleibt, wie es ist
                }
            }
            // Wer "Arbeit" wählt, bekommt das leere Einsatz-Formular (Job-Profil, Datum, Zeiten …).
            if (!laedt && jetzt == KalenderArt.ARBEIT && vorher != KalenderArt.ARBEIT) {
                einsatz.neu(null, neuesDatum());
            }
        });

        setSpacing(10);
        // Kurzer grauer Hilfetext zur gewählten Art.
        artHilfe.setWrapText(true);
        artHilfe.getStyleClass().add("art-hilfe");
        sichtbar(artHilfe, false);
        artBox = feld(Sprache.t("Was möchtest du eintragen?", "What do you want to add?"), artAuswahl);
        getChildren().addAll(kopf, new VBox(3, artBox, artHilfe), umfangBox, vorkommenDatumBox, einsatz,
                woechentlichHuelle, titelBox, modulBox, ortBox, festerBox, aufgabeBox, dauerBox,
                zeitraumHuelle, fristBox, kommentarBox, knopfBereich, meldung);
        dauerAuswahl.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!dauerFuellt && jetzt != null) {
                if (nurDiesenTag()) {
                    dauerAusnahme = jetzt == Bearbeitungszeit.WIE_SERIE ? null : jetzt;
                } else {
                    dauerSerie = jetzt;
                }
            }
            freigabeAktualisieren();
        });
        // Von-Bis-Paare (VonBisFelder): Beginn/Ende fester Termine, "Verfügbar ab"/"Frist" einmaliger Aufgaben (Datum plus
        // Uhrzeit) und "Bis" des Zeitraums gegen den Start. Wöchentliche Aufgaben (Wochentag plus Uhrzeit) wiederholen sich im
        // Kreis, dort gibt es kein früher oder später.
        VonBisFelder.zeitPaar(beginnFeld, endeFeld, Sprache.t("Beginn", "Start"), Sprache.t("Ende", "End"), () -> true);
        VonBisFelder.zeitpunktPaar(verfuegbarDatumFeld, einmaligVerfuegbarUhr, faelligDatum, faelligUhr, Sprache.t("Verfügbar ab", "Available from"),
                Sprache.t("Frist", "Deadline"), mitVerfuegbarDatum::isSelected);
        // "Nur diesen Termin": Verschiebt der Nutzer "Verfügbar ab", wandert eine nicht eigens gesetzte Frist mit; eine Frist vor
        // "Verfügbar ab" wird angehoben (HINWEIS). Eine Änderung der Frist macht sie zur eigenen.
        VonBisFelder.beiAenderung(ausnahmeVerfuegbarDatum, () -> alterVerfuegbar = VonBisFelder.datum(ausnahmeVerfuegbarDatum),
                this::ausnahmeVerfuegbarGeaendert);
        VonBisFelder.beiAenderung(ausnahmeFristDatum, () -> { }, () -> {
            fristEigens = true;
            ausnahmeFristAnheben();
        });
        VonBisFelder.beiAenderung(verfuegbarUhr, () -> { }, this::ausnahmeFristAnheben);
        VonBisFelder.beiAenderung(fristUhr, () -> { }, this::ausnahmeFristAnheben);
        VonBisFelder.beiAenderung(bisDatum, () -> { }, this::bisGegenStartAbgleichen);
        VonBisFelder.beiAenderung(vonDatum, () -> { }, this::vonGegenBisAbgleichen);
        zuruecksetzen();
    }

    // ---------- Bausteine ----------

    /**
     * Füllt die Modulauswahl: nur Module, die noch nicht bestanden sind (ModulAuswahl). Das bestandene Modul eines
     * vorhandenen Eintrags bleibt sichtbar, ist aber nicht änderbar (Tooltip); gibt es keine offenen Module, steht der
     * Hinweis "Keine offenen Module." unter dem Feld.
     */
    private void modulAuswahlFuellen(Long aktuell) {
        ModulAuswahl.Ergebnis e = ModulAuswahl.fuer(alleModule.stream().map(m -> new ModulAuswahl.Modul(m.id(), m.name(),
                m.status() == ModulStatus.BESTANDEN)).toList(), aktuell);
        modulAuswahl.getItems().clear();
        if (!e.gesperrt()) {
            modulAuswahl.getItems().add(KEIN_MODUL);
        }
        e.module().forEach(m -> modulAuswahl.getItems().add(new ModulWahl(m.id(), m.name())));
        modulAuswahl.setValue(!e.gesperrt() ? KEIN_MODUL
                : modulAuswahl.getItems().isEmpty() ? null : modulAuswahl.getItems().get(0));
        sichtbar(modulHinweis, e.hinweis() != null);
        // modulBox kann beim ersten Aufruf noch fehlen (Konstruktor); dann setzt der Aufrufer nichts.
        modulGrundBasis = e.gesperrt() ? ModulAuswahl.BESTANDEN_GRUND : null;
        if (modulBox != null) {
            Formularbausteine.sperrGrund(modulBox, modulAuswahl, modulGrundBasis);
        }
    }

    /** Die gewählte Art; null, solange "Bitte auswählen" gewählt ist. */
    private KalenderArt gewaehlteArt() {
        ArtWahl wahl = artAuswahl.getValue();
        return wahl == null ? null : wahl.art();
    }

    /** Ist gerade die Art "Arbeit" gewählt (dann gilt das Einsatz-Formular)? */
    boolean gewaehlteArtIstArbeit() {
        return gewaehlteArt() == KalenderArt.ARBEIT;
    }

    /** Wählt die Art (null = "Bitte auswählen"). */
    private void artSetzen(KalenderArt art) {
        artAuswahl.setValue(art == null ? PLATZHALTER : artAuswahl.getItems().stream()
                .filter(w -> w.art() == art).findFirst().orElse(PLATZHALTER));
    }

    /** Die Frage über "Von" und "Bis": eine ganz normale Beschriftung (kein Fett, auch bei gesperrten Feldern dunkel). */
    private static Label ueberschriftKlein(String text) {
        return Formularbausteine.beschriftung(text);
    }

    static ToggleButton tagesKnopf(DayOfWeek tag) {
        ToggleButton knopf = new ToggleButton(tag.getDisplayName(TextStyle.SHORT, de.studienplaner.service.Sprache.locale()).replace(".", ""));
        knopf.setUserData(tag);
        knopf.setMinWidth(36);
        knopf.setPrefWidth(36);
        knopf.setMaxWidth(Double.MAX_VALUE); // wächst mit der Zeile ({@link #tageZeile}); alle sieben gleich breit
        knopf.getStyleClass().add("tages-knopf");
        return knopf;
    }

    /**
     * Die Zeile der Wochentage: Die sieben Knöpfe teilen sich die ganze Breite der Zeile gleichmäßig auf, damit ein Rahmen (Fehlerrand) genau
     * mit dem letzten Knopf abschließt. Gilt für alle Formulare mit Wochentagen (Kalender, Job-Profil, Einsatz).
     */
    static HBox tageZeile(List<ToggleButton> knoepfe) {
        HBox zeile = new HBox(3);
        zeile.getChildren().addAll(knoepfe);
        knoepfe.forEach(knopf -> HBox.setHgrow(knopf, Priority.ALWAYS));
        return zeile;
    }

    private static ComboBox<DayOfWeek> tagAuswahl() {
        ComboBox<DayOfWeek> auswahl = new ComboBox<>();
        auswahl.getItems().setAll(WOCHE);
        auswahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(DayOfWeek tag) {
                return tag == null ? "" : tag.getDisplayName(TextStyle.FULL, de.studienplaner.service.Sprache.locale());
            }

            @Override
            public DayOfWeek fromString(String text) {
                return null;
            }
        });
        return auswahl;
    }

    /** Beschriftung über dem Feld (wegen der schmalen Spalte). */
    static VBox feld(String beschriftung, Node feld) {
        return feld(Formularbausteine.beschriftung(beschriftung), feld);
    }

    /** Wie oben mit einer Beschriftung, deren Text sich später ändert (die Referenz hält der Aufrufer). */
    private static VBox feld(Label beschriftung, Node feld) {
        VBox box = new VBox(2, beschriftung, feld);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    static void datumFeldEinrichten(DatePicker picker) {
        picker.setEditable(true);
        picker.setPromptText("TT.MM.JJJJ");
        picker.setMaxWidth(Double.MAX_VALUE);
        picker.setConverter(new StringConverter<>() {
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
    }

    static void datumSetzen(DatePicker picker, LocalDate datum) {
        picker.setValue(datum);
        picker.getEditor().setText(Datumsformat.datum(datum));
    }

    private static void uhrSetzen(TextField feld, LocalTime uhrzeit, String vorgabe) {
        feld.setText(uhrzeit == null ? vorgabe : Datumsformat.uhrzeit(uhrzeit));
    }

    private static LocalTime uhrLesen(TextField feld) {
        return Datumsformat.uhrzeitLesen(Formularbausteine.uhrzeitAufgefuellt(feld.getText()));
    }

    private static LocalDate datumLesen(DatePicker picker) {
        return Datumsformat.datumLesen(picker.getEditor().getText());
    }

    /**
     * Füllt "Bis": Ende des aktuellen Semesters, Ende der folgenden Semester, "Datum wählen", "Ohne Ende".
     * Frühere Semester als das aktuelle fehlen (ein Ende in der Vergangenheit wäre sinnlos).
     */
    private void bisAuswahlFuellen(List<SemesterDatum> semester) {
        bisAuswahl.getItems().clear();
        for (SemesterDatum s : semester) {
            if (s.nummer() < aktuellesSemester.nummer()) {
                continue;
            }
            String text = (s.aktuell() ? Sprache.t("Ende des aktuellen Semesters", "End of the current semester") : Sprache.t("Ende ", "End of ") + s.name()) + " · "
                    + Datumsformat.datum(s.ende());
            bisAuswahl.getItems().add(new BisWahl(BisWahl.Art.SEMESTER, s, text));
        }
        bisAuswahl.getItems().addAll(BIS_DATUM, BIS_OHNE);
        bisAuswahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(BisWahl wahl) {
                return wahl == null ? "" : wahl.text();
            }

            @Override
            public BisWahl fromString(String text) {
                return null;
            }
        });
        bisAuswahl.setMaxWidth(Double.MAX_VALUE);
    }

    private void bisDatumAnpassen() {
        BisWahl wahl = bisAuswahl.getValue();
        sichtbar(bisDatumBox, wahl != null && wahl.art() == BisWahl.Art.DATUM);
    }

    /** Wählt in "Bis" den Eintrag, der zum gespeicherten Enddatum passt. */
    private void bisWaehlen(LocalDate enddatum) {
        if (enddatum == null) {
            bisAuswahl.setValue(BIS_OHNE);
            return;
        }
        BisWahl passend = bisAuswahl.getItems().stream()
                .filter(w -> w.art() == BisWahl.Art.SEMESTER && w.semester().ende().equals(enddatum))
                .findFirst().orElse(null);
        if (passend != null) {
            bisAuswahl.setValue(passend);
        } else {
            bisAuswahl.setValue(BIS_DATUM);
            datumSetzen(bisDatum, enddatum);
        }
    }

    /** Der Nutzer hat ein "Bis" vor dem Start gewählt: Der Start ("Von", nur eine Anzeige) wird auf dieses Datum gesetzt. */
    private void bisGegenStartAbgleichen() {
        LocalDate bis = VonBisFelder.datum(bisDatum);
        LocalDate von = VonBisFelder.datum(vonDatum);
        if (bis != null && von != null) {
            LocalDate neuerStart = de.studienplaner.service.VonBisAbgleich.datumNachBis(von, bis).von();
            if (!neuerStart.equals(von)) {
                datumSetzen(vonDatum, neuerStart);
                VonBisFelder.hinweis(java.util.List.of(Sprache.t("Von", "From")));
            }
        }
    }

    /** Der Nutzer hat ein "Von" nach dem Ende gewählt: "Bis" wird auf "Datum wählen" mit diesem Datum gesetzt. */
    private void vonGegenBisAbgleichen() {
        LocalDate von = VonBisFelder.datum(vonDatum);
        BisWahl wahl = bisAuswahl.getValue();
        LocalDate ende = wahl == null || wahl.art() == BisWahl.Art.OHNE ? null
                : wahl.art() == BisWahl.Art.SEMESTER ? wahl.semester().ende() : VonBisFelder.datum(bisDatum);
        if (von != null && ende != null && ende.isBefore(von)) {
            bisAuswahl.setValue(BIS_DATUM);
            datumSetzen(bisDatum, von);
            VonBisFelder.hinweis(java.util.List.of(Sprache.t("Bis", "Until")));
        }
    }

    /** Zeigt das Startdatum im Feld "Von". */
    private void vonTextSetzen() {
        datumSetzen(vonDatum, startdatumWert);
    }

    /** Zeigt nur die Felder, die zur gewählten Art passen. */
    private void felderAnpassen() {
        KalenderArt art = gewaehlteArt();
        boolean gewaehlt = art != null;
        boolean aufgabenArt = gewaehlt && art.hatWoechentlichHaken();
        boolean woech = aufgabenArt && woechentlich.isSelected();
        // Arbeit hat ein eigenes Formular (EinsatzFormular); alle anderen Felder bleiben dann aus.
        boolean arbeit = art == KalenderArt.ARBEIT;
        boolean fest = gewaehlt && !aufgabenArt && !arbeit;
        if (aufgabenArt) {
            // Die Wörter hängen an der Art (AufgabenBegriffe): "Abgabe bis" beim Übungsblatt, "Frist bis" beim Online-Test.
            fristTagName.setText(AufgabenBegriffe.fristName(art) + Sprache.t(" (Wochentag)", " (weekday)"));
            faelligDatumName.setText(AufgabenBegriffe.fristName(art) + Sprache.t(" (Datum)", " (date)"));
            ausnahmeFristName.setText(AufgabenBegriffe.fristName(art) + Sprache.t(" (Datum)", " (date)"));
            mitFrist.setText(AufgabenBegriffe.mitFristName(art));
        }
        sichtbar(einsatz, arbeit);
        sichtbar(titelBox, gewaehlt && !arbeit);
        sichtbar(kommentarBox, gewaehlt && !arbeit);
        sichtbar(knopfBereich, gewaehlt && !arbeit);
        sichtbar(modulBox, gewaehlt && art.isModulErlaubt());
        sichtbar(ortBox, gewaehlt && art.isOrtErlaubt() && !arbeit);
        sichtbar(woechentlich, aufgabenArt || art == KalenderArt.SPORT);
        // Eine Lerneinheit (und Sport ohne „Wöchentlich“) ist ein Einzeltermin: ein Datum statt Wochentagen und Zeitraum.
        boolean einzel = gewaehlt && einzelTermin(art);
        sichtbar(festerBox, fest);
        sichtbar(wochentageBox, !einzel);
        sichtbar(aufgabeBox, woech);
        sichtbar(zeitraumBox, fest || woech);
        sichtbar(zeitraumKopf, !einzel);
        vonName.setText(einzel ? LernplanText.DATUM : Sprache.t("Von", "From"));
        boolean lerneinheit = gewaehlt && art.isEinzeltermin();
        titelFeld.setPromptText(lerneinheit ? LernplanText.standardName(null, "") : TITEL_PLATZHALTER);
        titelFeld.setTooltip(TooltipFabrik.geteilt(lerneinheit ? LernplanText.TITEL_TIPP : TITEL_TIPP));
        sichtbar(fristBox, aufgabenArt && !woech);
        sichtbar(verfuegbarBox, aufgabenArt && !woech && mitVerfuegbarDatum.isSelected());
        // Bei der wöchentlichen Aufgabe kann (außer bei Folien) eine Frist angegeben werden.
        sichtbar(mitFrist, woech && art != KalenderArt.FOLIEN);
        sichtbar(fristFelder, woech && art != KalenderArt.FOLIEN && mitFrist.isSelected());
        // Die Bearbeitungszeit steht unter dem Block "Mit Abgabefrist" (wöchentlich vor dem Zeitraum, einmalig unter der Frist).
        sichtbar(dauerBox, art == KalenderArt.UEBUNGSBLATT);
        getChildren().remove(dauerBox);
        getChildren().add(getChildren().indexOf(woech ? zeitraumHuelle : kommentarBox), dauerBox);
        bisDatumAnpassen();
        if (einzel) {
            sichtbar(bisBox, false);
            sichtbar(bisDatumBox, false);
        } else {
            sichtbar(bisBox, true);
        }
        freigabeAktualisieren();
    }

    // ---------- Modi ----------

    // Der im Kalender gewählte Tag (null = keiner gewählt, dann gilt heute): Vorgabe für das Datum neuer Einträge.
    private LocalDate gewaehlterTag;

    private LocalDate neuesDatum() {
        return StandardDatum.eintrag(gewaehlterTag, service.heute());
    }

    /**
     * Der Kalender meldet den gewählten Tag. Im Modus "Neu" nehmen die Datumsfelder diesen Tag: Ist noch nichts eingegeben,
     * baut sich das Formular neu auf; sonst folgen nur die Felder, die noch den alten Vorschlag zeigen.
     */
    void tagWaehlen(LocalDate neu) {
        LocalDate alt = neuesDatum();
        gewaehlterTag = neu;
        LocalDate jetzt = neuesDatum();
        if (bearbeitet != null || alt.equals(jetzt)) {
            return;
        }
        if (!hatAenderungen()) {
            zuruecksetzen();
            return;
        }
        if (gewaehlteArt() == KalenderArt.ARBEIT) {
            return; // das Einsatz-Formular hat seine eigenen Felder
        }
        if (alt.equals(startdatumWert)) {
            startdatumWert = jetzt;
            vonTextSetzen();
        }
        for (DatePicker feld : List.of(faelligDatum, verfuegbarDatumFeld)) {
            if (alt.equals(VonBisFelder.datum(feld))) {
                datumSetzen(feld, StandardDatum.aufgabe(gewaehlterTag, service.heute()));
            }
        }
        if (verfuegbarTag.getValue() == alt.getDayOfWeek()) {
            verfuegbarTag.setValue(jetzt.getDayOfWeek());
        }
    }

    /** Einzige Stelle, die die Felder leert: Modus "Neu" mit den Vorgaben. */
    void zuruecksetzen() {
        bearbeitet = null;
        sichtbar(blattFristHinweis, false);
        serieModus = false;
        vorkommen = null;
        arbeitGesperrt = false;
        if (artBox != null) {
            Formularbausteine.sperrGrund(artBox, artAuswahl, null);
            sichtbar(umfangBox, false);
            serienSperren();
        }
        modulAuswahlFuellen(null);
        einsatz.neu(null, neuesDatum());
        kopf.setText(Sprache.t("Eintrag hinzufügen", "Add entry"));
        artSetzen(null);
        woechentlich.setSelected(false);
        titelFeld.setText("");
        modulAuswahl.setValue(KEIN_MODUL);
        ortFeld.setText("");
        kommentarFeld.setText("");
        // Mit gewähltem Tag ist dessen Wochentag vorausgewählt.
        tagesKnoepfe.forEach(k -> k.setSelected(gewaehlterTag != null
                && k.getUserData() == StandardDatum.wochentag(gewaehlterTag, service.heute())));
        uhrSetzen(beginnFeld, null, "09:00");
        uhrSetzen(endeFeld, null, "10:00");
        verfuegbarTag.setValue(gewaehlterTag == null ? DayOfWeek.MONDAY
                : StandardDatum.wochentag(gewaehlterTag, service.heute()));
        uhrSetzen(verfuegbarUhr, null, "08:00");
        mitFrist.setSelected(false);
        fristTag.setValue(DayOfWeek.SUNDAY);
        uhrSetzen(fristUhr, null, "23:59");
        // "Von" ist mit heute vorbelegt (änderbar); "Bis" mit dem Semesterende, solange es nicht vor heute liegt.
        startdatumWert = StandardDatum.vonEinerSerie(gewaehlterTag, service.heute());
        vonTextSetzen();
        bisWaehlen(StandardDatum.bisVorschlag(aktuellesSemester.ende(), startdatumWert));
        datumSetzen(bisDatum, null);
        datumSetzen(faelligDatum, StandardDatum.aufgabe(gewaehlterTag, service.heute()));
        uhrSetzen(faelligUhr, null, "23:59");
        // Bei neuen einmaligen Aufgaben ist "Verfügbar ab" vorbelegt (abwählbar: dann nur die Frist).
        mitVerfuegbarDatum.setSelected(true);
        datumSetzen(verfuegbarDatumFeld, StandardDatum.aufgabe(gewaehlterTag, service.heute()));
        uhrSetzen(einmaligVerfuegbarUhr, null, "08:00");
        // Neu: die Einheitsdauer aus den Einstellungen (der nächste Listeneintrag, falls sie nicht darin steht).
        dauerSerie = Bearbeitungszeit.naechsterEintrag(einheitsdauer.getAsInt());
        dauerAusnahme = null;
        dauerFuellen();
        meldung.setText("");
        knoepfeSetzen();
        felderAnpassen();
        zustandMerken();
    }

    private String geladenerZustand = "";

    /** Alle Eingaben als ein Text: Grundlage für "Änderungen speichern?". */
    private String zustand() {
        StringBuilder sb = new StringBuilder();
        sb.append(artAuswahl.getValue() == null ? "" : artAuswahl.getValue().text()).append('|')
                .append(woechentlich.isSelected()).append('|').append(titelFeld.getText()).append('|')
                .append(modulAuswahl.getValue()).append('|').append(ortFeld.getText()).append('|')
                .append(kommentarFeld.getText()).append('|');
        tagesKnoepfe.forEach(k -> sb.append(k.isSelected() ? '1' : '0'));
        sb.append('|').append(beginnFeld.getText()).append('|').append(endeFeld.getText()).append('|')
                .append(verfuegbarTag.getValue()).append('|').append(verfuegbarUhr.getText()).append('|')
                .append(mitFrist.isSelected()).append('|').append(fristTag.getValue()).append('|')
                .append(fristUhr.getText()).append('|').append(startdatumWert).append('|')
                .append(bisAuswahl.getValue()).append('|').append(bisDatum.getEditor().getText()).append('|')
                .append(faelligDatum.getEditor().getText()).append('|').append(faelligUhr.getText()).append('|')
                .append(mitVerfuegbarDatum.isSelected()).append('|')
                .append(verfuegbarDatumFeld.getEditor().getText()).append('|')
                .append(einmaligVerfuegbarUhr.getText()).append('|').append(vorkommenDatumFeld.getEditor().getText())
                .append('|').append(dauerSerie).append('|').append(dauerAusnahme).append('|')
                .append(ausnahmeVerfuegbarDatum.getEditor().getText()).append('|')
                .append(ausnahmeFristDatum.getEditor().getText());
        return sb.toString();
    }

    private void zustandMerken() {
        geladenerZustand = zustand();
    }

    /** Hat der Nutzer seit dem Öffnen etwas geändert? */
    boolean hatAenderungen() {
        if (gewaehlteArt() == KalenderArt.ARBEIT) {
            return einsatz.hatAenderungen();
        }
        return !zustand().equals(geladenerZustand);
    }

    /** Lädt einen Eintrag zum Bearbeiten; die Art darf gewechselt werden. Bei Arbeit gilt der erste Einsatz. */
    void bearbeiten(EintragZeile zeile) {
        bearbeiten(zeile, null);
    }

    /**
     * Wie oben; {@code vorkommen} ist bei einer Arbeit der gewählte Tag (für "Nur diesen Einsatz"). Eine Arbeit wird im
     * Einsatz-Formular geladen, die Art lässt sich dann nur noch zu einer anderen Art ändern.
     */
    void bearbeiten(EintragZeile zeile, LocalDate vorkommen) {
        zuruecksetzen();
        bearbeitet = zeile;
        KalenderEingabe e = zeile.eingabe();
        kopf.setText(Sprache.t("Eintrag bearbeiten", "Edit entry"));
        sichtbar(blattFristHinweis, service.istMaterialBlatt(zeile.id()));
        arbeitGesperrt = e.art() != KalenderArt.ARBEIT;
        laedt = true;
        artSetzen(e.art());
        // Der Haken ergibt sich aus dem Typ des gespeicherten Eintrags.
        woechentlich.setSelected(e.typ() == KalenderTyp.WOECHENTLICHE_AUFGABE
                || e.art() == KalenderArt.SPORT && !Objects.equals(e.startdatum(), e.enddatum()));
        laedt = false;
        titelFeld.setText(e.titel());
        modulAuswahlFuellen(e.modulId());
        modulAuswahl.getItems().stream().filter(w -> Objects.equals(w.id(), e.modulId())).findFirst()
                .ifPresent(modulAuswahl::setValue);
        ortFeld.setText(e.ort() == null ? "" : e.ort());
        kommentarFeld.setText(e.kommentar() == null ? "" : e.kommentar());
        Set<DayOfWeek> tage = e.wochentage() == null ? Set.of() : e.wochentage();
        tagesKnoepfe.forEach(k -> k.setSelected(tage.contains((DayOfWeek) k.getUserData())));
        uhrSetzen(beginnFeld, e.beginn(), "09:00");
        uhrSetzen(endeFeld, e.ende(), "10:00");
        if (e.verfuegbarWochentag() != null) {
            verfuegbarTag.setValue(e.verfuegbarWochentag());
        }
        uhrSetzen(verfuegbarUhr, e.verfuegbarUhrzeit(), "08:00");
        mitFrist.setSelected(e.fristWochentag() != null);
        if (e.fristWochentag() != null) {
            fristTag.setValue(e.fristWochentag());
        }
        uhrSetzen(fristUhr, e.fristUhrzeit(), "23:59");
        // Eintrag mit Zeitraum: Startdatum bleibt erhalten, Ende wird passend gewählt.
        if (e.startdatum() != null) {
            startdatumWert = e.startdatum();
            vonTextSetzen();
            bisWaehlen(e.enddatum());
        }
        if (e.faelligDatum() != null) {
            datumSetzen(faelligDatum, e.faelligDatum());
        }
        uhrSetzen(faelligUhr, e.faelligUhrzeit(), "23:59");
        // Beim Bearbeiten richtet sich der Haken nach den gespeicherten Daten.
        mitVerfuegbarDatum.setSelected(e.verfuegbarDatum() != null);
        if (e.verfuegbarDatum() != null) {
            datumSetzen(verfuegbarDatumFeld, e.verfuegbarDatum());
            uhrSetzen(einmaligVerfuegbarUhr, e.verfuegbarUhrzeit(), "08:00");
        }
        // Altbestand ohne Bearbeitungszeit zeigt "Nicht festgelegt" und bleibt so, bis der Nutzer wählt.
        dauerSerie = e.dauerMinuten();
        dauerAusnahme = null;
        dauerFuellen();
        meldung.setText("");
        knoepfeSetzen();
        felderAnpassen();
        zustandMerken();
        // Beim Bearbeiten ist die Art gesperrt und ohne Hinweistext.
        Formularbausteine.sperrGrund(artBox, artAuswahl, Sprache.t("Die Art lässt sich beim Bearbeiten nicht ändern.", "The type cannot be changed while editing."));
        sichtbar(artHilfe, false);
        this.vorkommen = vorkommen;
        serieModus = e.art() != KalenderArt.ARBEIT && vorkommen != null && service.istSerie(zeile.id());
        if (serieModus) {
            // Standard "Nur diesen …": Die Felder zeigen die Werte dieses Tages (Serie plus Ausnahme).
            nurDieser.setText(SerienBegriffe.nurDieser(e.art()));
            alleSerie.setText(SerienBegriffe.alle(e.art()));
            laedt = true;
            umfangGruppe.selectToggle(nurDieser);
            laedt = false;
            werteSetzen(service.vorkommenWerte(zeile.id(), vorkommen));
            dauerAusnahme = e.art() == KalenderArt.UEBUNGSBLATT ? service.dauerAusnahme(zeile.id(), vorkommen) : null;
            // Das Datum, an dem dieses Vorkommen heute steht (bei einem verschobenen das neue Datum).
            datumSetzen(vorkommenDatumFeld, service.vorkommenDatum(zeile.id(), vorkommen));
            if (e.art().getTyp() == KalenderTyp.WOECHENTLICHE_AUFGABE) {
                // Wirksame Werte dieses Termins: Ausnahme, sonst aus der Serie berechnet.
                datumSetzen(ausnahmeVerfuegbarDatum, service.vorkommenDatum(zeile.id(), vorkommen));
                datumSetzen(ausnahmeFristDatum, service.fristDatum(zeile.id(), vorkommen));
                fristEigens = service.fristEigens(zeile.id(), vorkommen);
            }
            felderMerken();
            zustandMerken();
        }
        sichtbar(umfangBox, serieModus);
        serienSperren();
        if (e.art() == KalenderArt.ARBEIT) {
            try {
                einsatz.bearbeiten(jobService.einsatzDetail(zeile.id(), vorkommen != null ? vorkommen : e.startdatum()));
            } catch (IllegalArgumentException fehler) {
                zeigeMeldung(fehler.getMessage(), Color.RED);
            }
        }
    }

    // ---------- Serien: "Nur diesen …" / "Alle … der Serie" ----------

    /** Ein einzelner Tag statt einer Serie: immer bei der Lerneinheit, bei Sport ohne den Haken „Wöchentlich“. */
    private boolean einzelTermin(KalenderArt art) {
        return art.isEinzeltermin() || art == KalenderArt.SPORT && !woechentlich.isSelected();
    }

    private boolean nurDiesenTag() {
        return serieModus && umfangGruppe.getSelectedToggle() != alleSerie;
    }

    /** Titel, Uhrzeiten, Ort und Kommentar: die Felder, die für einen einzelnen Tag änderbar sind. */
    private String felderStand() {
        return titelFeld.getText() + "|" + beginnFeld.getText() + "|" + endeFeld.getText() + "|"
                + verfuegbarUhr.getText() + "|" + fristUhr.getText() + "|" + ortFeld.getText() + "|"
                + kommentarFeld.getText();
    }

    private void felderMerken() {
        felderBasis = felderStand();
    }

    /** Setzt die änderbaren Felder aus den Werten eines Tages oder der Serie (je nach Art Beginn/Ende oder Uhrzeiten). */
    private void werteSetzen(VorkommenZusammenbau.Werte w) {
        titelFeld.setText(w.titel() == null ? "" : w.titel());
        if (bearbeitet != null && bearbeitet.art().getTyp() == KalenderTyp.FESTER_TERMIN) {
            uhrSetzen(beginnFeld, w.beginn(), "09:00");
            uhrSetzen(endeFeld, w.ende(), "10:00");
        } else {
            uhrSetzen(verfuegbarUhr, w.beginn(), "08:00");
            uhrSetzen(fristUhr, w.ende(), "23:59");
        }
        ortFeld.setText(w.ort() == null ? "" : w.ort());
        kommentarFeld.setText(w.kommentar() == null ? "" : w.kommentar());
    }

    /** Wechsel zwischen "Nur diesen …" und "Alle … der Serie". */
    private void umfangGeaendert(javafx.scene.control.Toggle neu) {
        if (neu == null) {
            laedt = true;
            umfangGruppe.selectToggle(nurDieser); // eine Wahl bleibt immer gewählt
            laedt = false;
            return;
        }
        if (laedt || !serieModus) {
            return;
        }
        // Wurden die Felder noch nicht angefasst, zeigen sie die Werte der neuen Wahl; sonst bleiben die Eingaben.
        boolean sauber = !hatAenderungen();
        if (felderStand().equals(felderBasis)) {
            laedt = true;
            werteSetzen(neu == alleSerie ? service.serieWerte(bearbeitet.id())
                    : service.vorkommenWerte(bearbeitet.id(), vorkommen));
            laedt = false;
            felderMerken();
        }
        serienSperren();
        if (sauber) {
            zustandMerken();
        }
    }

    /**
     * Bei "Nur diesen …" sind Datum, Modul, Art und die Wiederholung gesperrt (Tooltip am Wrapper): Sie gelten für die
     * ganze Serie. Frei bleiben Titel, Beginn und Ende (bzw. die Uhrzeiten einer Aufgabe), Ort und Kommentar. Außerhalb
     * der Serien-Bearbeitung ist nichts gesperrt.
     */
    private void serienSperren() {
        boolean nur = nurDiesenTag();
        KalenderArt art = bearbeitet == null ? null : bearbeitet.art();
        String grund = nur && art != null ? SerienBegriffe.gesperrtGrund(art) : null;
        Formularbausteine.sperrGrund(woechentlichHuelle, woechentlich, grund);
        Formularbausteine.sperrGrund(wochentageBox, wochentageZeile, grund);
        Formularbausteine.sperrGrund(verfuegbarTagBox, verfuegbarTag, grund);
        Formularbausteine.sperrGrund(fristTagBox, fristTag, grund);
        Formularbausteine.sperrGrund(mitFristHuelle, mitFrist, grund);
        // Nur die Eingabefelder werden gesperrt, nie Beschriftungen oder die Frage darüber ("Von" ist immer eine Anzeige).
        Formularbausteine.sperrGrund(vonBox, vonDatum, grund);
        Formularbausteine.sperrGrund(bisBox, bisAuswahl, grund);
        Formularbausteine.sperrGrund(bisDatumBox, bisDatum, grund);
        Formularbausteine.sperrGrund(modulBox, modulAuswahl, grund != null ? grund : modulGrundBasis);
        // Bei "Nur diesen …" ist das Datum frei (verschiebt nur dieses Vorkommen); sonst gibt es das Feld nicht.
        // Bei einer wöchentlichen Aufgabe ersetzen die Datumsfelder von "Verfügbar ab" und "Abgabe bis" Wochentag und "Datum".
        boolean datumsModus = ausnahmeDatumsModus();
        sichtbar(verfuegbarTagBox, !datumsModus);
        sichtbar(ausnahmeVerfuegbarBox, datumsModus);
        sichtbar(fristTagBox, !datumsModus);
        sichtbar(ausnahmeFristBox, datumsModus);
        sichtbar(vorkommenDatumBox, nur && art != null && !datumsModus);
        if (art != null && serieModus) {
            vorkommenDatumFeld.setTooltip(TooltipFabrik.geteilt(SerienBegriffe.verschiebenHinweis(art)));
            umfangHinweis.setText(SerienBegriffe.hinweis(art, nur,
                    Datumsformat.datum(service.vorkommenDatum(bearbeitet.id(), vorkommen))));
        }
        dauerFuellen();
    }

    /** Gilt gerade das Ausnahme-Formular einer wöchentlichen Aufgabe (Datumsfelder statt Wochentag und "Datum")? */
    private boolean ausnahmeDatumsModus() {
        return nurDiesenTag() && bearbeitet != null && bearbeitet.art().getTyp() == KalenderTyp.WOECHENTLICHE_AUFGABE;
    }

    private boolean ausnahmeMitFrist() {
        return ausnahmeDatumsModus() && bearbeitet.eingabe().fristWochentag() != null;
    }

    private void ausnahmeVerfuegbarGeaendert() {
        if (!ausnahmeDatumsModus()) {
            return;
        }
        LocalDate neu = VonBisFelder.datum(ausnahmeVerfuegbarDatum);
        LocalDate frist = VonBisFelder.datum(ausnahmeFristDatum);
        LocalDate gewandert = AufgabenTerminRegeln.fristNachVerfuegbar(alterVerfuegbar, neu, frist, fristEigens);
        if (ausnahmeMitFrist() && gewandert != null && !gewandert.equals(frist)) {
            datumSetzen(ausnahmeFristDatum, gewandert);
            VonBisFelder.hinweis(List.of(AufgabenBegriffe.fristName(bearbeitet.art())));
        }
        ausnahmeFristAnheben();
    }

    /** Eine Frist vor "Verfügbar ab" wird angehoben (nie ein Fehler, HINWEIS im Statusband). */
    private void ausnahmeFristAnheben() {
        if (!ausnahmeMitFrist()) {
            return;
        }
        LocalDate von = VonBisFelder.datum(ausnahmeVerfuegbarDatum);
        LocalDate frist = VonBisFelder.datum(ausnahmeFristDatum);
        LocalTime vonUhr = VonBisFelder.zeit(verfuegbarUhr);
        LocalTime fristUhrzeit = VonBisFelder.zeit(fristUhr);
        if (von == null || vonUhr == null) {
            return;
        }
        LocalDate neu = AufgabenTerminRegeln.fristAngehoben(von.atTime(vonUhr), frist, fristUhrzeit);
        if (neu != null && !neu.equals(frist)) {
            datumSetzen(ausnahmeFristDatum, neu);
            VonBisFelder.hinweis(List.of(AufgabenBegriffe.fristName(bearbeitet.art())));
        }
    }

    /**
     * Füllt das Dropdown der Bearbeitungszeit passend zum Modus (nie leer: ein Wert oder der graue Platzhalter): "Alle … der
     * Serie" und einmalige Einträge zeigen die Zeit der Serie, "Nur diesen Termin" bietet zuerst "Wie die Serie (…)" an.
     */
    private void dauerFuellen() {
        boolean nur = nurDiesenTag();
        // Der Tooltip nennt die aktuelle Einheitsdauer (live aus den Einstellungen).
        javafx.scene.control.Tooltip hilfe = dauerAuswahl.getTooltip();
        if (hilfe != null) {
            hilfe.setText(Bearbeitungszeit.tooltip(einheitsdauer.getAsInt()));
        }
        dauerFuellt = true;
        try {
            List<Integer> liste = new java.util.ArrayList<>();
            if (nur) {
                liste.add(Bearbeitungszeit.WIE_SERIE);
            }
            liste.addAll(Bearbeitungszeit.auswahl());
            dauerAuswahl.getItems().setAll(liste);
            // Integer, nicht int: null (Platzhalter) darf nicht ausgepackt werden.
            Integer wert = dauerSerie;
            if (nur) {
                wert = dauerAusnahme == null ? Integer.valueOf(Bearbeitungszeit.WIE_SERIE) : dauerAusnahme;
            }
            dauerAuswahl.setValue(wert);
        } finally {
            dauerFuellt = false;
        }
    }

    /** "Nur diesen …": speichert die Ausnahme dieses einen Tages (die Serie und alle anderen Tage bleiben). */
    private boolean nurDiesenTagSpeichern() {
        ungueltigeDatenMarkieren(false);
        try {
            KalenderArt art = bearbeitet.art();
            if (titelFeld.getText() == null || titelFeld.getText().isBlank()) {
                throw new IllegalArgumentException(Sprache.t("Gib einen Titel ein.", "Enter a title."));
            }
            boolean fester = art.getTyp() == KalenderTyp.FESTER_TERMIN;
            boolean mitFristZeit = bearbeitet.eingabe().fristWochentag() != null;
            VorkommenZusammenbau.Werte werte = new VorkommenZusammenbau.Werte(titelFeld.getText(),
                    fester ? uhrLesen(beginnFeld) : uhrLesen(verfuegbarUhr),
                    fester ? uhrLesen(endeFeld) : mitFristZeit ? uhrLesen(fristUhr) : null,
                    art.isOrtErlaubt() ? ortFeld.getText() : null, kommentarFeld.getText());
            boolean datumsModus = ausnahmeDatumsModus();
            LocalDate neuesDatum = datumLesen(datumsModus ? ausnahmeVerfuegbarDatum : vorkommenDatumFeld);
            if (neuesDatum == null) {
                throw new IllegalArgumentException(Sprache.t("Gib das Datum ein.", "Enter the date."));
            }
            LocalDate fristDatum = ausnahmeMitFrist() ? datumLesen(ausnahmeFristDatum) : null;
            if (ausnahmeMitFrist() && fristDatum == null) {
                throw new IllegalArgumentException(Sprache.t("Gib das Datum für die Frist ein.", "Enter the date for the deadline."));
            }
            service.abweichungSetzen(bearbeitet.id(), vorkommen, werte);
            if (art == KalenderArt.UEBUNGSBLATT) {
                service.dauerAusnahmeSetzen(bearbeitet.id(), vorkommen, dauerAusnahme);
            }
            // Ein anderes Datum verschiebt nur dieses Vorkommen; die Serie, sein Status und sein Haken bleiben. Bei einer
            // wöchentlichen Aufgabe haben "Verfügbar ab" und "Abgabe bis" je ein eigenes Datum.
            List<String> angepasst = datumsModus
                    ? service.aufgabeTerminSetzen(bearbeitet.id(), vorkommen, neuesDatum, fristDatum) : List.of();
            if (!datumsModus) {
                service.vorkommenVerschieben(bearbeitet.id(), vorkommen, neuesDatum);
            }
            String titel = titelFeld.getText().strip();
            String tag = Datumsformat.datum(neuesDatum);
            zuruecksetzen();
            zeigeMeldung(Sprache.englisch() ? "'" + titel + "' changed on " + tag + "." : "'" + titel + "' am " + tag + " geändert.", Tokenfarbe.von("-konto-plus"));
            VonBisFelder.hinweis(angepasst);
            geaendert.run();
            return true;
        } catch (IllegalArgumentException fehler) {
            if (Datumsformat.DATUM_UNGUELTIG.equals(fehler.getMessage())) {
                ungueltigeDatenMarkieren(true);
                datumFehlerZeigen(fehler.getMessage());
            } else {
                zeigeMeldung(fehler.getMessage(), Color.RED);
            }
            return false;
        }
    }

    /** Das Einsatz-Formular hat gespeichert oder gelöscht: Ausgangszustand, die Ansichten laden neu. */
    private void arbeitFertig(String text) {
        zuruecksetzen();
        zeigeMeldung(text, Tokenfarbe.von("-konto-plus"));
        geaendert.run();
    }

    /** Welcher Eintrag gerade bearbeitet wird (null im Modus "Neu"). */
    Long bearbeiteteId() {
        return bearbeitet == null ? null : bearbeitet.id();
    }

    private Formularbausteine.GrundKnopf speichernKnopf;

    /**
     * "Speichern" bleibt gesperrt, bis die Pflichtfelder da sind (Pflichtfelder): Art, Titel und bei festen Terminen mindestens
     * ein Wochentag. Arbeit hat ihr eigenes Formular mit eigener Sperre.
     */
    /** Ruhige Zeile unter dem Modul einer Lerneinheit: "Zählt für deinen Lernplan <Name>.", wenn das Modul in einem Plan ist. */
    private void lernplanHinweisAktualisieren() {
        ModulWahl modul = modulAuswahl.getValue();
        String plan = gewaehlteArt() == KalenderArt.LERNEINHEIT && modul != null
                ? service.lernplanNameFuerModul(modul.id()).orElse(null) : null;
        lernplanHinweis.setText(plan == null ? "" : de.studienplaner.service.LernplanText.zaehltFuer(plan));
        sichtbar(lernplanHinweis, plan != null);
    }

    private void freigabeAktualisieren() {
        if (speichernKnopf == null) {
            return;
        }
        // Arbeit hat ihr eigenes Formular mit eigenem Knopf: Hier gibt es dann keine Fehler.
        FehlerKonzept.anwenden(List.of(artAuswahl, modulAuswahl, titelFeld, wochentageZeile), fehler(), speichernKnopf);
    }

    /** Die Pflichtfelder der gewählten Art (leer bei Arbeit: eigenes Formular). Eine Lerneinheit braucht ein Modul, aber keinen Titel und keinen Wochentag. */
    private Pflichtfelder.Pflichtfeld[] pflichtfelder() {
        KalenderArt art = gewaehlteArt();
        if (art == KalenderArt.ARBEIT) {
            return new Pflichtfelder.Pflichtfeld[0];
        }
        boolean fest = art != null && !art.hatWoechentlichHaken();
        boolean einzel = art != null && einzelTermin(art);
        boolean hatTag = tagesKnoepfe.stream().anyMatch(ToggleButton::isSelected);
        ModulWahl modul = modulAuswahl.getValue();
        return new Pflichtfelder.Pflichtfeld[] {Pflichtfelder.Pflichtfeld.auswahl(Sprache.t("eine Art", "a type"), art != null, artAuswahl),
                art != null && art.isEinzeltermin() ? Pflichtfelder.Pflichtfeld.auswahl(Sprache.t("ein Modul", "a module"), modul != null && modul.id() != null, modulAuswahl)
                        : Pflichtfelder.Pflichtfeld.eingabe(Sprache.t("Titel", "Title"), titelFeld.getText(), titelFeld),
                Pflichtfelder.Pflichtfeld.auswahl(Sprache.t("mindestens einen Wochentag", "at least one weekday"), !fest || einzel || nurDiesenTag() || hatTag, wochentageZeile)};
    }

    private List<Sprechblase.Ziel> fehler() {
        return Pflichtfelder.ziele(pflichtfelder());
    }

    /** Der Grund als Satz (für den Test); null = alles da. */
    private String pflichtGrund() {
        return gewaehlteArt() == KalenderArt.ARBEIT ? null : Pflichtfelder.grund(pflichtfelder());
    }

    private void knoepfeSetzen() {
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::abbrechen,
                bearbeitet == null ? null : this::loeschen, Sprache.t("Eintrag löschen", "Delete entry"));
        knopfBereich.getChildren().setAll(knoepfe);
        HBox.setHgrow(knoepfe, Priority.ALWAYS);
        speichernKnopf = Formularbausteine.speichernKnopf(knoepfe);
        freigabeAktualisieren();
    }

    // ---------- Aktionen ----------

    private void abbrechen() {
        zuruecksetzen();
        if (beiAbbrechen != null) {
            beiAbbrechen.run();
        }
    }

    private Runnable beiAbbrechen;

    /** Die gewählte Bearbeitungszeit in Minuten (null = "Nicht festgelegt"); für den Aufbau-Test. */
    // ---- für Tests (Lerneinheit) ----

    void artWaehlenFuerTest(KalenderArt art) {
        artSetzen(art);
    }

    boolean wochentageSichtbarFuerTest() {
        return wochentageBox.isVisible() && wochentageBox.isManaged();
    }

    boolean bisSichtbarFuerTest() {
        return bisBox.isVisible() && bisBox.isManaged();
    }

    String datumBeschriftungFuerTest() {
        return vonName.getText();
    }

    String beginnEndeFuerTest() {
        return beginnFeld.getText() + "-" + endeFeld.getText();
    }

    String pflichtGrundFuerTest() {
        return pflichtGrund();
    }

    void titelFuerTest(String titel) {
        titelFeld.setText(titel);
    }

    void woechentlichFuerTest(boolean an) {
        woechentlich.setSelected(an);
    }

    String titelPlatzhalterFuerTest() {
        return titelFeld.getPromptText();
    }

    void modulWaehlenFuerTest(Long modulId) {
        modulAuswahl.getItems().stream().filter(m -> java.util.Objects.equals(m.id(), modulId)).findFirst()
                .ifPresent(modulAuswahl::setValue);
    }

    Integer dauerWert() {
        return dauerAuswahl.getValue();
    }

    /** Datumsfelder von "Verfügbar ab" und "Abgabe bis" im Ausnahme-Modus (für den Aufbau-Test). */
    boolean ausnahmeDatenSichtbar() {
        return ausnahmeVerfuegbarBox.isVisible() && !verfuegbarTagBox.isVisible() && !vorkommenDatumBox.isVisible();
    }

    String ausnahmeVerfuegbarText() {
        return ausnahmeVerfuegbarDatum.getEditor().getText();
    }

    String ausnahmeFristText() {
        return ausnahmeFristDatum.getEditor().getText();
    }

    /** Die Einträge des Dropdowns (für den Aufbau-Test). */
    List<Integer> dauerListe() {
        return List.copyOf(dauerAuswahl.getItems());
    }

    /** Der Tooltip des Dropdowns (für den Aufbau-Test). */
    String dauerHilfe() {
        return dauerAuswahl.getTooltip() == null ? null : dauerAuswahl.getTooltip().getText();
    }

    /** Wählt "Alle … der Serie" oder "Nur diesen …" (für den Aufbau-Test). */
    void umfangWaehlen(boolean alle) {
        umfangGruppe.selectToggle(alle ? alleSerie : nurDieser);
    }

    boolean istSerieModus() {
        return nurDiesenTag();
    }

    /** Wird nach "Abbrechen" gerufen (die Seite beendet damit den Bearbeiten-Modus). */
    void beiAbbrechen(Runnable aktion) {
        this.beiAbbrechen = aktion;
    }

    /** Entfernt den roten Rahmen von den Datumsfeldern und setzt ihn bei jedem Feld, dessen Text kein Datum ist. */
    private void ungueltigeDatenMarkieren(boolean setzen) {
        for (DatePicker feld : List.of(vonDatum, bisDatum, faelligDatum, verfuegbarDatumFeld, vorkommenDatumFeld)) {
            FehlerZelle.setzen(feld, false);
            if (setzen && feld.isVisible()) {
                try {
                    Datumsformat.datumLesen(feld.getEditor().getText());
                } catch (IllegalArgumentException fehler) {
                    FehlerZelle.setzen(feld, true);
                }
            }
        }
    }

    /** Speichert wie der Knopf; true = gelungen (bei einem Fehler steht die Meldung im Formular). */
    boolean speichern() {
        if (gewaehlteArt() == KalenderArt.ARBEIT) {
            return einsatz.speichern();
        }
        freigabeAktualisieren();
        if (FehlerKonzept.zeigen(fehler(), speichernKnopf)) {
            return false;
        }
        if (nurDiesenTag()) {
            return nurDiesenTagSpeichern();
        }
        ungueltigeDatenMarkieren(false);
        try {
            KalenderEingabe eingabe = eingabeLesen();
            if (bearbeitet == null) {
                service.eintragAnlegen(studiengangId, eingabe);
            } else {
                service.eintragAendern(bearbeitet.id(), eingabe);
            }
            zuruecksetzen();
            zeigeMeldung(Sprache.englisch() ? "Entry '" + eingabe.titel().strip() + "' saved." : "Eintrag '" + eingabe.titel().strip() + "' gespeichert.", Tokenfarbe.von("-konto-plus"));
            geaendert.run();
            return true;
        } catch (IllegalArgumentException fehler) {
            if (Datumsformat.DATUM_UNGUELTIG.equals(fehler.getMessage())) {
                ungueltigeDatenMarkieren(true);
                datumFehlerZeigen(fehler.getMessage());
            } else {
                zeigeMeldung(fehler.getMessage(), Color.RED);
            }
            return false;
        }
    }

    private void loeschen() {
        EintragZeile zeile = bearbeitet;
        // Eintrag einer Serie: "Nur diesen …" (entfällt) oder "Ganze Serie" (wie das ✕ in den Listen).
        if (zeile != null && serieModus) {
            var wahl = EinsatzLoeschen.serieFragen(zeile.art(), zeile.titel(), vorkommen);
            if (wahl.isEmpty()) {
                return;
            }
            try {
                if (wahl.get() == de.studienplaner.service.JobService.Umfang.NUR_DIESER) {
                    service.entfaelltSetzen(zeile.id(), vorkommen, true);
                    zuruecksetzen();
                    zeigeMeldung(Sprache.englisch() ? "'" + zeile.titel() + "' is cancelled on " + Datumsformat.datum(vorkommen) + "."
                            : "'" + zeile.titel() + "' am " + Datumsformat.datum(vorkommen) + " entfällt.", Tokenfarbe.von("-konto-plus"));
                } else {
                    service.eintragLoeschen(zeile.id());
                    zuruecksetzen();
                    zeigeMeldung(Sprache.englisch() ? "Entry '" + zeile.titel() + "' deleted." : "Eintrag '" + zeile.titel() + "' gelöscht.", Tokenfarbe.von("-konto-plus"));
                }
                geaendert.run();
            } catch (IllegalArgumentException fehler) {
                zeigeMeldung(fehler.getMessage(), Color.RED);
            }
            return;
        }
        if (zeile == null || !Formularbausteine.loeschen(de.studienplaner.service.RueckfrageText.eintragLoeschen(zeile.titel()))) {
            return;
        }
        try {
            service.eintragLoeschen(zeile.id());
            zuruecksetzen();
            zeigeMeldung(Sprache.englisch() ? "Entry '" + zeile.titel() + "' deleted." : "Eintrag '" + zeile.titel() + "' gelöscht.", Tokenfarbe.von("-konto-plus"));
            geaendert.run();
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /** Ende laut Auswahl "Bis": Semesterende, gewähltes Datum oder null (ohne Ende). */
    private LocalDate enddatumLesen() {
        BisWahl wahl = bisAuswahl.getValue();
        if (wahl == null || wahl.art() == BisWahl.Art.OHNE) {
            return null;
        }
        return wahl.art() == BisWahl.Art.SEMESTER ? wahl.semester().ende() : datumLesen(bisDatum);
    }

    /** Liest nur die Felder, die zur Art gehören; alle anderen bleiben null. */
    private KalenderEingabe eingabeLesen() {
        KalenderArt art = gewaehlteArt();
        if (art == null) {
            throw new IllegalArgumentException(Sprache.t("Wähle eine Art.", "Select a type."));
        }
        ModulWahl modul = modulAuswahl.getValue();
        Long modulId = art.isModulErlaubt() && modul != null ? modul.id() : null;
        String ort = art.isOrtErlaubt() ? ortFeld.getText() : null;
        String titel = titelFeld.getText();
        String kommentar = kommentarFeld.getText();
        // Der Typ: feste Art = Termin; Aufgaben-Art mit Haken "Wöchentlich" = wöchentlich, sonst einmalig.
        KalenderTyp typ = !art.hatWoechentlichHaken() ? KalenderTyp.FESTER_TERMIN
                : woechentlich.isSelected() ? KalenderTyp.WOECHENTLICHE_AUFGABE : KalenderTyp.EINMALIGE_FRIST;
        KalenderEingabe eingabe = switch (typ) {
            case FESTER_TERMIN -> {
                Set<DayOfWeek> tage = EnumSet.noneOf(DayOfWeek.class);
                tagesKnoepfe.stream().filter(ToggleButton::isSelected)
                        .forEach(k -> tage.add((DayOfWeek) k.getUserData()));
                LocalDate beginnTag = datumLesen(vonDatum);
                if (einzelTermin(art)) {
                    // Ein Einzeltermin liegt an genau einem Tag: Wochentag, Von und Bis sind dieses Datum.
                    tage.clear();
                    tage.add(beginnTag.getDayOfWeek());
                }
                yield new KalenderEingabe(art, titel, modulId, kommentar, ort, tage, uhrLesen(beginnFeld),
                        uhrLesen(endeFeld), beginnTag, einzelTermin(art) ? beginnTag : enddatumLesen(), null, null, null, null, null,
                        null);
            }
            case WOECHENTLICHE_AUFGABE -> {
                boolean frist = art != KalenderArt.FOLIEN && mitFrist.isSelected();
                yield new KalenderEingabe(art, titel, modulId, kommentar, ort, null, null, null, datumLesen(vonDatum),
                        enddatumLesen(), verfuegbarTag.getValue(), uhrLesen(verfuegbarUhr),
                        frist ? fristTag.getValue() : null, frist ? uhrLesen(fristUhr) : null, null, null);
            }
            case EINMALIGE_FRIST -> {
                boolean mitStart = mitVerfuegbarDatum.isSelected();
                yield new KalenderEingabe(art, titel, modulId, kommentar, ort, null, null, null, null, null, null,
                        mitStart ? uhrLesen(einmaligVerfuegbarUhr) : null, null, null, datumLesen(faelligDatum),
                        uhrLesen(faelligUhr), mitStart ? datumLesen(verfuegbarDatumFeld) : null);
            }
        };
        return eingabe.mitDauer(art == KalenderArt.UEBUNGSBLATT ? dauerSerie : null);
    }

    /** Fehler stehen als Blase am Knopf (Fehlerkonzept), alles andere als Zeile im Formular. */
    private void zeigeMeldung(String text, Color farbe) {
        if (farbe == Color.RED) { // Fehler: Blase am Knopf, nie farbige Zeile
            FehlerKonzept.amKnopf(text, knopfBereich);
            return;
        }
        meldung.setText(text);
        meldung.setTextFill(farbe);
    }

    /** Ein Datum, das es nicht gibt: Blase an jedem Datumsfeld mit ungültigem Text (am Knopf, wenn keins zu finden ist). */
    private void datumFehlerZeigen(String text) {
        FehlerKonzept.datumFehler(List.of(vonDatum, bisDatum, faelligDatum, verfuegbarDatumFeld, vorkommenDatumFeld), text, knopfBereich);
    }
}
