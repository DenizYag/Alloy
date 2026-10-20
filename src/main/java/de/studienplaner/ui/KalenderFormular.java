package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.service.EintragZeile;
import de.studienplaner.service.KalenderEingabe;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.SemesterDatum;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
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
 */
class KalenderFormular extends VBox {

    /** Eintrag der Modulauswahl; id null = "kein Modul". */
    private record ModulWahl(Long id, String name) {
    }

    /** Eintrag der Auswahl "Bis": Semesterende, frei gewähltes Datum oder ohne Ende. */
    private record BisWahl(Art art, SemesterDatum semester, String text) {
        enum Art { SEMESTER, DATUM, OHNE }
    }

    private static final ModulWahl KEIN_MODUL = new ModulWahl(null, "kein Modul");
    private static final List<DayOfWeek> WOCHE = List.of(DayOfWeek.values());
    private static final BisWahl BIS_DATUM = new BisWahl(BisWahl.Art.DATUM, null, "Datum wählen …");
    private static final BisWahl BIS_OHNE = new BisWahl(BisWahl.Art.OHNE, null, "Ohne Ende");

    private final KalenderService service;
    private final Long studiengangId;
    // Wird nach Speichern und Löschen aufgerufen (die Liste lädt neu).
    private final Runnable geaendert;
    // Das aktuelle Semester des Profils (Vorgabe für Start und Ende).
    private final SemesterDatum aktuellesSemester;

    private final Label kopf = ueberschrift("Eintrag hinzufügen");
    /** Ein Eintrag der Art-Auswahl: der Platzhalter, eine Zwischenüberschrift oder eine echte Art. */
    private record ArtWahl(KalenderArt art, String text, boolean ueberschrift) {
    }

    private static final ArtWahl PLATZHALTER = new ArtWahl(null, "Bitte auswählen …", false);
    private final ComboBox<ArtWahl> artAuswahl = new ComboBox<>();
    private final Label artHilfe = new Label();
    private final TextField titelFeld = new TextField();
    private final ComboBox<ModulWahl> modulAuswahl = new ComboBox<>();
    private final TextField ortFeld = new TextField();
    private final TextArea kommentarFeld = new TextArea();

    // Fester Termin
    private final List<ToggleButton> tagesKnoepfe = WOCHE.stream().map(KalenderFormular::tagesKnopf).toList();
    private final TextField beginnFeld = new TextField();
    private final TextField endeFeld = new TextField();

    // Wöchentliche Aufgabe
    private final ComboBox<DayOfWeek> verfuegbarTag = tagAuswahl();
    private final TextField verfuegbarUhr = new TextField();
    private final CheckBox woechentlich = new CheckBox("Wöchentlich");
    private final CheckBox mitFrist = new CheckBox("Mit Abgabefrist");
    private final ComboBox<DayOfWeek> fristTag = tagAuswahl();
    private final TextField fristUhr = new TextField();

    // Zeitraum (fester Termin und Aufgabe): "Von" ist nur eine Information, "Bis" ist wählbar.
    private final TextField vonFeld = new TextField();
    private final ComboBox<BisWahl> bisAuswahl = new ComboBox<>();
    private final DatePicker bisDatum = new DatePicker();
    private LocalDate startdatumWert;

    // Einmalige Frist
    private final DatePicker faelligDatum = new DatePicker();
    private final CheckBox mitVerfuegbarDatum = new CheckBox("Verfügbar ab angeben");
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
    private final VBox bisDatumBox;
    private final VBox fristFelder;
    private final HBox knopfBereich = new HBox();
    private final MeldungBox meldung = Formularbausteine.meldung();

    // null = Modus "Neu", sonst der bearbeitete Eintrag.
    private EintragZeile bearbeitet;

    KalenderFormular(KalenderService service, Long studiengangId, List<ModulZeile> module,
                     List<SemesterDatum> semester, Runnable geaendert) {
        this.service = service;
        this.studiengangId = studiengangId;
        this.geaendert = geaendert;
        this.aktuellesSemester = semester.stream().filter(SemesterDatum::aktuell).findFirst()
                .orElse(semester.get(0));

        // Art: nur die Namen. Der Typ ergibt sich aus der Art und dem Haken "Wöchentlich".
        // KLAUSUR ist keine wählbare Art (Klausuren gehören der Klausurübersicht).
        // Erster Eintrag: "Bitte auswählen …" (wählbar, setzt zurück auf "nichts gewählt"). Dazu zwei nicht wählbare
        // Zwischenüberschriften: "Feste Termine" und "Aufgaben und Fristen".
        List<KalenderArt> waehlbar = java.util.Arrays.stream(KalenderArt.values())
                .filter(KalenderArt::isWaehlbar).toList();
        List<ArtWahl> eintraege = new java.util.ArrayList<>();
        eintraege.add(PLATZHALTER);
        eintraege.add(new ArtWahl(null, "Feste Termine", true));
        waehlbar.stream().filter(a -> a.getTyp() == KalenderTyp.FESTER_TERMIN)
                .forEach(a -> eintraege.add(new ArtWahl(a, a.getAnzeigename(), false)));
        eintraege.add(new ArtWahl(null, "Aufgaben und Fristen", true));
        waehlbar.stream().filter(a -> a.getTyp() != KalenderTyp.FESTER_TERMIN)
                .forEach(a -> eintraege.add(new ArtWahl(a, a.getAnzeigename(), false)));
        artAuswahl.getItems().setAll(eintraege);
        artAuswahl.setValue(PLATZHALTER);
        // Zellen der aufgeklappten Liste: Breite nie größer als die ComboBox (prefWidth 0, lange Texte mit "…").
        artAuswahl.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(ArtWahl wahl, boolean leer) {
                super.updateItem(wahl, leer);
                setPrefWidth(0);
                setTextOverrun(javafx.scene.control.OverrunStyle.ELLIPSIS);
                getStyleClass().remove("art-eintrag");
                if (leer || wahl == null) {
                    setText(null);
                    setStyle("");
                    setMouseTransparent(false);
                    return;
                }
                setText(wahl.text());
                setMouseTransparent(wahl.ueberschrift());
                setFocusTraversable(!wahl.ueberschrift());
                if (wahl.ueberschrift()) {
                    // Immer gut lesbar: fett, dunkelgrau, kein Auswahl- oder Hover-Hintergrund, nicht anklickbar.
                    setStyle("-fx-font-weight: bold; -fx-text-fill: #546E7A; -fx-background-color: transparent;"
                            + " -fx-opacity: 1; -fx-padding: 6 3 2 6;");
                } else if (wahl == PLATZHALTER) {
                    setStyle("-fx-font-style: italic; -fx-text-fill: #757575; -fx-padding: 3 3 3 6;");
                    getStyleClass().add("art-eintrag");
                } else {
                    setStyle("-fx-padding: 3 3 3 16;");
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
        artAuswahl.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(ArtWahl wahl, boolean leer) {
                super.updateItem(wahl, leer);
                setText(leer || wahl == null ? PLATZHALTER.text() : wahl.text());
                setStyle(leer || wahl == null || wahl == PLATZHALTER
                        ? "-fx-font-style: italic; -fx-text-fill: #757575;" : "");
            }
        });
        artAuswahl.setMaxWidth(Double.MAX_VALUE);

        titelFeld.setPromptText("höchstens 80 Zeichen");
        modulAuswahl.getItems().add(KEIN_MODUL);
        module.forEach(m -> modulAuswahl.getItems().add(new ModulWahl(m.id(), m.name())));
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
        modulAuswahl.setPromptText("kein Modul");
        modulAuswahl.setMaxWidth(Double.MAX_VALUE);
        ortFeld.setPromptText("optional, höchstens 100 Zeichen");

        kommentarFeld.setPromptText("optional, höchstens 300 Zeichen");
        kommentarFeld.setPrefRowCount(3);
        kommentarFeld.setWrapText(true);

        for (TextField uhr : List.of(beginnFeld, endeFeld, verfuegbarUhr, fristUhr, faelligUhr, einmaligVerfuegbarUhr)) {
            Formularbausteine.uhrzeitFeldEinrichten(uhr);
        }
        datumFeldEinrichten(bisDatum);
        datumFeldEinrichten(faelligDatum);
        datumFeldEinrichten(verfuegbarDatumFeld);
        verfuegbarTag.setMaxWidth(Double.MAX_VALUE);
        fristTag.setMaxWidth(Double.MAX_VALUE);

        // "Von" ist ausgegraut, bleibt aber lesbar.
        // Deutlich als deaktiviert erkennbar: graue Schrift auf grauem Hintergrund.
        vonFeld.setDisable(true);
        vonFeld.setStyle("-fx-opacity: 1; -fx-text-fill: #757575; -fx-control-inner-background: #EEEEEE;");
        bisAuswahlFuellen(semester);

        // Gruppen je Typ
        HBox tage = new HBox(3);
        tage.getChildren().addAll(tagesKnoepfe);
        festerBox = new VBox(8, feld("Wochentage", tage),
                new HBox(10, feld("Beginn", beginnFeld), feld("Ende", endeFeld)));
        fristFelder = new VBox(8, new HBox(10, feld("Abgabe bis (Wochentag)", fristTag), feld("Uhrzeit", fristUhr)));
        aufgabeBox = new VBox(8, new HBox(10, feld("Verfügbar ab (Wochentag)", verfuegbarTag),
                feld("Uhrzeit", verfuegbarUhr)), mitFrist, fristFelder);
        bisDatumBox = new VBox(feld("Datum", bisDatum));
        zeitraumBox = new VBox(8, ueberschriftKlein("Von wann bis wann wiederholt sich das?"), feld("Von", vonFeld),
                feld("Bis", bisAuswahl), bisDatumBox);
        // Einmalig (Haken "Wöchentlich" aus): optional "Verfügbar ab" mit Datum und Uhrzeit, dazu die Frist.
        verfuegbarBox = new VBox(8, new HBox(10, feld("Verfügbar ab (Datum)", verfuegbarDatumFeld),
                feld("Uhrzeit", einmaligVerfuegbarUhr)));
        fristBox = new VBox(8, mitVerfuegbarDatum, verfuegbarBox,
                new HBox(10, feld("Abgabe bis (Datum)", faelligDatum), feld("Uhrzeit", faelligUhr)));
        titelBox = feld("Titel", titelFeld);
        modulBox = feld("Modul", modulAuswahl);
        ortBox = feld("Ort", ortFeld);
        kommentarBox = feld("Kommentar", kommentarFeld);

        bisAuswahl.valueProperty().addListener((eigenschaft, vorher, jetzt) -> bisDatumAnpassen());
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
            artHilfe.setText(jetzt == null ? "" : hilfeText(jetzt));
            sichtbar(artHilfe, jetzt != null);
            // Standard des Hakens: an bei Übungsblatt und Folien, aus bei Hausarbeit, Präsentation, Sonstige Frist.
            if (!laedt && jetzt != null) {
                woechentlich.setSelected(jetzt.getTyp() == KalenderTyp.WOECHENTLICHE_AUFGABE);
            }
            felderAnpassen();
        });

        setSpacing(10);
        // Kurzer grauer Hilfetext zur gewählten Art.
        artHilfe.setWrapText(true);
        artHilfe.setStyle(Formularbausteine.GRAUER_TEXT);
        sichtbar(artHilfe, false);
        getChildren().addAll(kopf, new VBox(3, feld("Was möchtest du eintragen?", artAuswahl), artHilfe), woechentlich, titelBox, modulBox, ortBox, festerBox, aufgabeBox,
                zeitraumBox, fristBox, kommentarBox, knopfBereich, meldung);
        zuruecksetzen();
    }

    // ---------- Bausteine ----------

    /** Die gewählte Art; null, solange "Bitte auswählen …" gewählt ist. */
    private KalenderArt gewaehlteArt() {
        ArtWahl wahl = artAuswahl.getValue();
        return wahl == null ? null : wahl.art();
    }

    /** Wählt die Art (null = "Bitte auswählen …"). */
    private void artSetzen(KalenderArt art) {
        artAuswahl.setValue(art == null ? PLATZHALTER : artAuswahl.getItems().stream()
                .filter(w -> w.art() == art).findFirst().orElse(PLATZHALTER));
    }

    /** Kurzer Hilfetext zur Art, in einfachen Worten. */
    static String hilfeText(KalenderArt art) {
        return switch (art) {
            case VORLESUNG, UEBUNG -> "Ein fester Termin mit Uhrzeit, meist jede Woche.";
            case ARBEIT -> "Deine Arbeitszeiten, zum Beispiel Dienstag 09:00–15:00.";
            case SONSTIGES_TERMIN -> "Ein Termin, der zu keiner anderen Art passt.";
            case UEBUNGSBLATT -> "Ein Aufgabenblatt mit Start und Abgabefrist, einmalig oder jede Woche.";
            case FOLIEN -> "Vorlesungsfolien, die du bis zu einer Frist durcharbeiten willst, einmalig oder jede Woche.";
            case HAUSARBEIT -> "Eine Abgabe mit Frist.";
            case PRAESENTATION -> "Ein Vortrag mit Frist.";
            case SONSTIGE_FRIST -> "Eine Frist, die zu keiner anderen Art passt.";
            case KLAUSUR -> "";
        };
    }

    private static Label ueberschriftKlein(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-weight: bold;");
        return label;
    }

    private static ToggleButton tagesKnopf(DayOfWeek tag) {
        ToggleButton knopf = new ToggleButton(tag.getDisplayName(TextStyle.SHORT, Locale.GERMAN).replace(".", ""));
        knopf.setUserData(tag);
        knopf.setMinWidth(36);
        knopf.setPrefWidth(36);
        knopf.setMaxWidth(36);
        knopf.setStyle("-fx-padding: 4 0 4 0;");
        return knopf;
    }

    private static ComboBox<DayOfWeek> tagAuswahl() {
        ComboBox<DayOfWeek> auswahl = new ComboBox<>();
        auswahl.getItems().setAll(WOCHE);
        auswahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(DayOfWeek tag) {
                return tag == null ? "" : tag.getDisplayName(TextStyle.FULL, Locale.GERMAN);
            }

            @Override
            public DayOfWeek fromString(String text) {
                return null;
            }
        });
        return auswahl;
    }

    /** Beschriftung über dem Feld (wegen der schmalen Spalte). */
    private static VBox feld(String beschriftung, Node feld) {
        VBox box = new VBox(2, new Label(beschriftung), feld);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    private static void datumFeldEinrichten(DatePicker picker) {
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

    private static void datumSetzen(DatePicker picker, LocalDate datum) {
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
     * Füllt "Bis": Ende des aktuellen Semesters, Ende der folgenden Semester, "Datum wählen …", "Ohne Ende".
     * Frühere Semester als das aktuelle fehlen (ein Ende in der Vergangenheit wäre sinnlos).
     */
    private void bisAuswahlFuellen(List<SemesterDatum> semester) {
        bisAuswahl.getItems().clear();
        for (SemesterDatum s : semester) {
            if (s.nummer() < aktuellesSemester.nummer()) {
                continue;
            }
            String text = (s.aktuell() ? "Ende des aktuellen Semesters" : "Ende " + s.name()) + " · "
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

    private void vonTextSetzen() {
        vonFeld.setText(startdatumWert.equals(aktuellesSemester.start())
                ? "Aktuelles Semester: " + aktuellesSemester.bezeichnung() + " – ab "
                + Datumsformat.datum(startdatumWert)
                : "Ab " + Datumsformat.datum(startdatumWert));
    }

    /** Zeigt nur die Felder, die zur gewählten Art passen. */
    private void felderAnpassen() {
        KalenderArt art = gewaehlteArt();
        boolean gewaehlt = art != null;
        boolean aufgabenArt = gewaehlt && art.hatWoechentlichHaken();
        boolean woech = aufgabenArt && woechentlich.isSelected();
        boolean fest = gewaehlt && !aufgabenArt;
        sichtbar(titelBox, gewaehlt);
        sichtbar(kommentarBox, gewaehlt);
        sichtbar(knopfBereich, gewaehlt);
        sichtbar(modulBox, gewaehlt && art.isModulErlaubt());
        sichtbar(ortBox, gewaehlt && art.isOrtErlaubt());
        sichtbar(woechentlich, aufgabenArt);
        sichtbar(festerBox, fest);
        sichtbar(aufgabeBox, woech);
        sichtbar(zeitraumBox, fest || woech);
        sichtbar(fristBox, aufgabenArt && !woech);
        sichtbar(verfuegbarBox, aufgabenArt && !woech && mitVerfuegbarDatum.isSelected());
        // Bei der wöchentlichen Aufgabe kann (außer bei Folien) eine Frist angegeben werden.
        sichtbar(mitFrist, woech && art != KalenderArt.FOLIEN);
        sichtbar(fristFelder, woech && art != KalenderArt.FOLIEN && mitFrist.isSelected());
        bisDatumAnpassen();
    }

    // ---------- Modi ----------

    /** Einzige Stelle, die die Felder leert: Modus "Neu" mit den Vorgaben. */
    void zuruecksetzen() {
        bearbeitet = null;
        kopf.setText("Eintrag hinzufügen");
        artSetzen(null);
        woechentlich.setSelected(false);
        titelFeld.setText("");
        modulAuswahl.setValue(KEIN_MODUL);
        ortFeld.setText("");
        kommentarFeld.setText("");
        tagesKnoepfe.forEach(k -> k.setSelected(false));
        uhrSetzen(beginnFeld, null, "09:00");
        uhrSetzen(endeFeld, null, "10:00");
        verfuegbarTag.setValue(DayOfWeek.MONDAY);
        uhrSetzen(verfuegbarUhr, null, "08:00");
        mitFrist.setSelected(false);
        fristTag.setValue(DayOfWeek.SUNDAY);
        uhrSetzen(fristUhr, null, "23:59");
        startdatumWert = aktuellesSemester.start();
        vonTextSetzen();
        bisWaehlen(aktuellesSemester.ende());
        datumSetzen(bisDatum, null);
        datumSetzen(faelligDatum, service.heute());
        uhrSetzen(faelligUhr, null, "23:59");
        // Bei neuen einmaligen Aufgaben ist "Verfügbar ab" vorbelegt (abwählbar: dann nur die Frist).
        mitVerfuegbarDatum.setSelected(true);
        datumSetzen(verfuegbarDatumFeld, service.heute());
        uhrSetzen(einmaligVerfuegbarUhr, null, "08:00");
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
                .append(einmaligVerfuegbarUhr.getText());
        return sb.toString();
    }

    private void zustandMerken() {
        geladenerZustand = zustand();
    }

    /** Hat der Nutzer seit dem Öffnen etwas geändert? */
    boolean hatAenderungen() {
        return !zustand().equals(geladenerZustand);
    }

    /** Lädt einen Eintrag zum Bearbeiten; die Art darf gewechselt werden. */
    void bearbeiten(EintragZeile zeile) {
        zuruecksetzen();
        bearbeitet = zeile;
        KalenderEingabe e = zeile.eingabe();
        kopf.setText("Eintrag bearbeiten");
        laedt = true;
        artSetzen(e.art());
        // Der Haken ergibt sich aus dem Typ des gespeicherten Eintrags.
        woechentlich.setSelected(e.typ() == KalenderTyp.WOECHENTLICHE_AUFGABE);
        laedt = false;
        titelFeld.setText(e.titel());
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
        meldung.setText("");
        knoepfeSetzen();
        felderAnpassen();
        zustandMerken();
    }

    /** Welcher Eintrag gerade bearbeitet wird (null im Modus "Neu"). */
    Long bearbeiteteId() {
        return bearbeitet == null ? null : bearbeitet.id();
    }

    private void knoepfeSetzen() {
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::abbrechen,
                bearbeitet == null ? null : this::loeschen, "Eintrag löschen");
        knopfBereich.getChildren().setAll(knoepfe);
        HBox.setHgrow(knoepfe, Priority.ALWAYS);
    }

    // ---------- Aktionen ----------

    private void abbrechen() {
        zuruecksetzen();
        if (beiAbbrechen != null) {
            beiAbbrechen.run();
        }
    }

    private Runnable beiAbbrechen;

    /** Wird nach "Abbrechen" gerufen (die Seite beendet damit den Bearbeiten-Modus). */
    void beiAbbrechen(Runnable aktion) {
        this.beiAbbrechen = aktion;
    }

    /** Entfernt den roten Rahmen von den Datumsfeldern und setzt ihn bei jedem Feld, dessen Text kein Datum ist. */
    private void ungueltigeDatenMarkieren(boolean setzen) {
        for (DatePicker feld : List.of(bisDatum, faelligDatum, verfuegbarDatumFeld)) {
            feld.getStyleClass().remove("fehlerfeld");
            if (setzen && feld.isVisible()) {
                try {
                    Datumsformat.datumLesen(feld.getEditor().getText());
                } catch (IllegalArgumentException fehler) {
                    feld.getStyleClass().add("fehlerfeld");
                }
            }
        }
    }

    /** Speichert wie der Knopf; true = gelungen (bei einem Fehler steht die Meldung im Formular). */
    boolean speichern() {
        ungueltigeDatenMarkieren(false);
        try {
            KalenderEingabe eingabe = eingabeLesen();
            if (bearbeitet == null) {
                service.eintragAnlegen(studiengangId, eingabe);
            } else {
                service.eintragAendern(bearbeitet.id(), eingabe);
            }
            zuruecksetzen();
            zeigeMeldung("Eintrag '" + eingabe.titel().strip() + "' gespeichert.", Color.GREEN);
            geaendert.run();
            return true;
        } catch (IllegalArgumentException fehler) {
            if (Datumsformat.DATUM_UNGUELTIG.equals(fehler.getMessage())) {
                ungueltigeDatenMarkieren(true);
            }
            zeigeMeldung(fehler.getMessage(), Color.RED);
            return false;
        }
    }

    private void loeschen() {
        EintragZeile zeile = bearbeitet;
        if (zeile == null || !Formularbausteine.bestaetigen("Eintrag löschen",
                "Eintrag '" + zeile.titel() + "' mit allen Wiederholungen löschen?", "Eintrag löschen")) {
            return;
        }
        try {
            service.eintragLoeschen(zeile.id());
            zuruecksetzen();
            zeigeMeldung("Eintrag '" + zeile.titel() + "' gelöscht.", Color.GREEN);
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
            throw new IllegalArgumentException("Wähle eine Art.");
        }
        ModulWahl modul = modulAuswahl.getValue();
        Long modulId = art.isModulErlaubt() && modul != null ? modul.id() : null;
        String ort = art.isOrtErlaubt() ? ortFeld.getText() : null;
        String titel = titelFeld.getText();
        String kommentar = kommentarFeld.getText();
        // Der Typ: feste Art = Termin; Aufgaben-Art mit Haken "Wöchentlich" = wöchentlich, sonst einmalig.
        KalenderTyp typ = !art.hatWoechentlichHaken() ? KalenderTyp.FESTER_TERMIN
                : woechentlich.isSelected() ? KalenderTyp.WOECHENTLICHE_AUFGABE : KalenderTyp.EINMALIGE_FRIST;
        return switch (typ) {
            case FESTER_TERMIN -> {
                Set<DayOfWeek> tage = EnumSet.noneOf(DayOfWeek.class);
                tagesKnoepfe.stream().filter(ToggleButton::isSelected)
                        .forEach(k -> tage.add((DayOfWeek) k.getUserData()));
                yield new KalenderEingabe(art, titel, modulId, kommentar, ort, tage, uhrLesen(beginnFeld),
                        uhrLesen(endeFeld), startdatumWert, enddatumLesen(), null, null, null, null, null, null);
            }
            case WOECHENTLICHE_AUFGABE -> {
                boolean frist = art != KalenderArt.FOLIEN && mitFrist.isSelected();
                yield new KalenderEingabe(art, titel, modulId, kommentar, ort, null, null, null, startdatumWert,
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
    }

    private void zeigeMeldung(String text, Color farbe) {
        meldung.setText(text);
        meldung.setTextFill(farbe);
    }
}
