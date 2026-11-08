package de.studienplaner.ui;

import de.studienplaner.model.Pruefungsform;
import de.studienplaner.service.EntwurfAblauf;
import de.studienplaner.service.EntwurfJson;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.KlausurTerminEntwurf;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.KlausurTerminImportService.ModulWahl;
import de.studienplaner.service.KlausurTerminParser;
import de.studienplaner.service.GeplantRegel;
import de.studienplaner.service.KlausurTerminPlan;
import de.studienplaner.service.KlausurTerminPlan.Ergebnis;
import de.studienplaner.service.KlausurTerminPlan.Zeile;
import de.studienplaner.service.KlausurTerminText;
import de.studienplaner.service.EinleseZustand;
import de.studienplaner.service.ImportFehler;
import de.studienplaner.service.ImportText;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.util.Duration;
import javafx.scene.layout.HBox;
import java.util.concurrent.Executor;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Der Klausur-Termin-Import in drei Schritten: 1 Text aus STiNE einfügen, 2 Vorschau (Tabelle, jede Zelle änderbar, Fehler rot
 * umrandet), 3 Ergebnis. Die Oberfläche rechnet nichts: Lesen macht der {@link KlausurTerminParser}, die Regeln je Zeile der
 * {@link KlausurTerminPlan}, Speichern der {@link KlausurTerminImportService} (alles oder nichts). Der Text selbst wird nicht aufbewahrt.
 */
final class KlausurTerminImportAnsicht extends BorderPane implements Verlassbar, EntwurfAblauf {

    private final KlausurTerminImportService dienst;
    private final Long profilId;
    private final Runnable zurueck;
    // Das gewählte Semester (vorgewählt: das aktuelle); Plan, Prüfungsphase und Hinweise richten sich danach
    private KlausurTerminImportService.Kontext kontext;
    private int semesterNr;

    private List<ModulWahl> module;
    private Map<Long, KlausurTerminPlan.ModulStand> stand;
    private KlausurTerminPlan.Regeln regeln;
    private final List<Zeile> zeilen = new ArrayList<>();
    private List<Ergebnis> ergebnisse = List.of();
    private String textSemester;
    private int schritt;
    private boolean fertig;

    private final TextArea eingabe = new TextArea();
    private final SchrittAnzeige schritte = new SchrittAnzeige(3, this::klick);
    private final TableView<Zeile> tabelle = new TableView<>();
    private HakenSpalte<Zeile> haken;
    private TableColumn<Zeile, java.util.List<String>> warnSpalte;
    private ImportFuss.Knoepfe fuss;
    // Zwischenspeichern: null = ohne Entwürfe (Tests); der Text des zuletzt gespeicherten oder geöffneten Stands
    private EntwurfSteuerung entwurfSteuerung;
    private String gespeicherterStand = "";

    // Einlesen im Hintergrund wie beim Leistungskonto: Karte (Ladekreis, Haken, Kreuz) und Entprellen nach dem Einfügen
    private static final long ENTPRELLEN_MS = 400;
    private final EinleseZustand zustand = new EinleseZustand(System::currentTimeMillis);
    private final StatusKarte karte = new StatusKarte(zustand, KlausurTerminText.FEHLER_TIPP);
    private final PauseTransition entprellen;
    private final Executor executor;
    private KlausurTerminParser.Ergebnis gelesen;
    private int lauf;

    KlausurTerminImportAnsicht(KlausurTerminImportService dienst, Long profilId, Runnable zurueck) {
        this(dienst, profilId, zurueck, HintergrundArbeit.THREAD, ENTPRELLEN_MS);
    }

    /** Mit eigenem Ausführer und eigener Wartezeit (Tests). */
    KlausurTerminImportAnsicht(KlausurTerminImportService dienst, Long profilId, Runnable zurueck, Executor executor, long entprellMs) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.zurueck = zurueck;
        this.executor = executor;
        this.kontext = dienst.kontext(profilId);
        this.semesterNr = kontext.semester();
        this.regeln = dienst.regeln(profilId, semesterNr);
        this.entprellen = new PauseTransition(Duration.millis(entprellMs));
        getStyleClass().add("import-seite");
        addEventFilter(MouseEvent.MOUSE_PRESSED, this::klickPruefen);
        eingabe.setWrapText(true);
        entprellen.setOnFinished(e -> textLesen());
        eingabe.textProperty().addListener((o, a, b) -> textGeaendert());
        karte.beiAenderung(this::textFussAktualisieren);
        setTop(schritte);
        textSchritt();
    }

    // ---------- Schritte ----------

    private void klick(int ziel) {
        if (ziel == 0 && schritt == 1) {
            textSchritt();
        } else if (ziel == 1 && schritt == 0 && gelesen != null) {
            vorschauSchritt();
        }
    }

    private void schritteAktualisieren() {
        schritte.aktualisieren(schritt, i -> i < schritt || fertig && i < 2,
                i -> i == 0 && schritt == 1 || i == 1 && schritt == 0 && gelesen != null ? null : KlausurTerminText.GRUND_LEER,
                (i, ok) -> (ok ? "✓ " : "") + new String[] {KlausurTerminText.SCHRITT_TEXT, KlausurTerminText.SCHRITT_VORSCHAU,
                        KlausurTerminText.SCHRITT_ERGEBNIS}[i]);
    }

    /** Der Text hat sich geändert: Das Ergebnis ist ungültig, nach kurzer Pause wird neu gelesen (Karte zeigt den Ladekreis). */
    private void textGeaendert() {
        gelesen = null;
        textSemester = null;
        hinweisFuellen(hinweisStufe1);
        notizAktualisieren();
        String text = eingabe.getText();
        if (text == null || text.isBlank()) {
            entprellen.stop();
            zustand.leeren();
        } else {
            lauf = zustand.starten();
            entprellen.playFromStart();
        }
        karte.aktualisieren();
        textFussAktualisieren();
    }

    private void textLesen() {
        int dieserLauf = lauf;
        String text = eingabe.getText();
        HintergrundArbeit.starten(executor, () -> {
            KlausurTerminParser.Ergebnis e = KlausurTerminParser.lesen(text);
            if (e.zeilen().isEmpty()) {
                throw new ImportFehler(KlausurTerminText.KEINE_PRUEFUNG);
            }
            return e;
        }, e -> {
            long ohne = e.zeilen().stream().filter(p -> p.datum() == null).count();
            if (zustand.fertig(dieserLauf, KlausurTerminText.gelesen(e.zeilen().size(), ohne))) {
                gelesen = e;
                textSemesterUebernehmen();
            }
            karte.aktualisieren();
            textFussAktualisieren();
        }, grund -> {
            zustand.fehler(dieserLauf, grund instanceof ImportFehler ? grund.getMessage() : KlausurTerminText.NICHT_GELESEN);
            karte.aktualisieren();
            textFussAktualisieren();
        });
    }

    /**
     * Der Text ist gelesen: Steht sein Semester im Studienverlauf, ist es im Feld "Semester" gewählt (auch schon in Stufe 1), sonst bleibt die
     * bisherige Wahl (zu Beginn das aktuelle Semester).
     */
    private void textSemesterUebernehmen() {
        textSemester = gelesen.semester();
        hinweisFuellen(hinweisStufe1);
        Integer ausText = dienst.semesterAusText(profilId, textSemester);
        if (ausText != null && ausText != semesterNr) {
            semesterNr = ausText;
            kontext = dienst.kontext(profilId, ausText);
            regeln = dienst.regeln(profilId, ausText);
        }
        if (semesterFeld != null) {
            semesterFeld.setValue(semesterFeld.getItems().stream().filter(w -> w.nr() == semesterNr).findFirst().orElse(null));
        }
        notizAktualisieren();
    }

    private void textSchritt() {
        schritt = 0;
        fuss = ImportFuss.bauen(KlausurTerminText.WEITER, null, this::vorschauSchritt, zurueck);
        Button einfuegen = new Button(ImportText.ZWISCHENABLAGE);
        einfuegen.setOnAction(event -> {
            String inhalt = Clipboard.getSystemClipboard().getString();
            if (inhalt == null || inhalt.isBlank()) {
                Statusband.zeigen(MeldungBox.Typ.FEHLER, ImportText.ZWISCHENABLAGE_LEER);
            } else {
                eingabe.selectAll(); // über die Editierung, damit Strg + Z den Text zurückholt
                eingabe.replaceSelection(inhalt);
            }
        });
        Button leeren = new Button(ImportText.ZURUECKSETZEN);
        leeren.setTooltip(TooltipFabrik.geteilt(ImportText.ZURUECKSETZEN_TIPP));
        leeren.setOnAction(event -> {
            eingabe.selectAll();
            eingabe.replaceSelection("");
        });
        hinweisFuellen(hinweisStufe1);
        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift(KlausurTerminText.TITEL), text(KlausurTerminText.ANLEITUNG), semesterZeile(),
                hinweisStufe1, eingabe, new HBox(8, einfuegen, leeren), karte, text(KlausurTerminText.DATENSCHUTZ));
        VBox.setVgrow(eingabe, Priority.ALWAYS);
        inhalt.setPadding(new Insets(15));
        BorderPane seite = new BorderPane(inhalt);
        seite.setBottom(fuss.fuss());
        setCenter(seite);
        textFussAktualisieren();
    }

    private void textFussAktualisieren() {
        if (schritt != 0 || fuss == null) {
            return;
        }
        String grund = switch (zustand.art()) {
            case FERTIG -> gelesen == null ? KlausurTerminText.WEITER_GRUND_LIEST : null;
            case LAEDT -> KlausurTerminText.WEITER_GRUND_LIEST;
            case FEHLER -> KlausurTerminText.WEITER_GRUND_FEHLER;
            default -> KlausurTerminText.GRUND_LEER;
        };
        ImportFuss.weiterSetzen(fuss.weiter(), grund);
        schritteAktualisieren();
    }

    private void vorschauSchritt() {
        if (gelesen == null) {
            return;
        }
        module = dienst.module(profilId);
        textSemester = gelesen.semester(); // das Semester selbst steht schon: Der Text hat es beim Lesen gewählt, das Feld kann es danach ändern
        zeilen.clear();
        for (KlausurTerminParser.Pruefung p : gelesen.zeilen()) {
            zeilen.add(new Zeile(p, KlausurTerminImportService.modulFinden(module, p)));
        }
        KlausurTerminPlan.standardAuswahl(zeilen, dienst.stand(profilId, semesterNr)); // schon eingetragene Zeilen sind nicht gewählt
        vorschauZeigen();
        gespeicherterStand = "";
    }

    /** Zeigt die Vorschau für die Zeilen in {@code zeilen} (frisch gelesen oder aus einem Entwurf). */
    private void vorschauZeigen() {
        schritt = 1;
        module = dienst.module(profilId);
        stand = dienst.stand(profilId, semesterNr);
        tabelleBauen();
        fuss = ImportFuss.bauen(KlausurTerminText.UEBERNEHMEN, this::textSchritt, this::uebernehmen, zurueck);
        VBox hinweisVorschau = new VBox(6);
        hinweisFuellen(hinweisVorschau);
        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift(KlausurTerminText.TITEL), semesterZeile(), hinweisVorschau);
        inhalt.getChildren().addAll(tabelle, text(KlausurTerminText.alleInsAktuelle(semesterAnzeige())));
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        inhalt.setPadding(new Insets(15));
        BorderPane seite = new BorderPane(inhalt);
        seite.setBottom(fuss.fuss());
        setCenter(seite);
        neuBerechnen();
    }

    private final VBox hinweisStufe1 = new VBox(6);

    /** Orange Hinweiskästen oben: Beschriftung und Prüfdaten widersprechen sich; das Semester aus dem Text liegt nicht im Studienverlauf. */
    private void hinweisFuellen(VBox box) {
        box.getChildren().clear();
        if (gelesen != null && gelesen.widerspruch()) {
            box.getChildren().add(hinweisKasten(KlausurTerminText.semesterWiderspruch(gelesen.beschriftung(), gelesen.daten())));
        }
        if (textSemester != null && dienst.semesterAusText(profilId, textSemester) == null) {
            box.getChildren().add(hinweisKasten(KlausurTerminText.semesterNichtImVerlauf(textSemester)));
        }
        box.setManaged(!box.getChildren().isEmpty());
        box.setVisible(!box.getChildren().isEmpty());
    }

    private Label hinweisKasten(String inhalt) {
        Label kasten = text(inhalt);
        kasten.getStyleClass().add("import-warnung");
        kasten.setMaxWidth(Double.MAX_VALUE);
        return kasten;
    }

    /** Der Name des gewählten Semesters, z. B. "S1 WiSe 26/27". */
    private String semesterAnzeige() {
        return dienst.semester(profilId).stream().filter(w -> w.nr() == semesterNr).map(KlausurTerminImportService.SemesterWahl::text)
                .findFirst().orElse(kontext.semesterName());
    }

    /** Für Tests: die Texte der Hinweiskästen (Stufe 1 und Vorschau). */
    List<String> semesterHinweiseFuerTest() {
        List<String> texte = new ArrayList<>();
        Node wurzel = getCenter();
        sammeln(wurzel, texte);
        return texte;
    }

    private static void sammeln(Node knoten, List<String> texte) {
        if (knoten instanceof Label l && l.getStyleClass().contains("import-warnung") && knoten.isVisible()) {
            texte.add(l.getText());
        }
        if (knoten instanceof javafx.scene.Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, texte));
        }
    }

    private ComboBox<KlausurTerminImportService.SemesterWahl> semesterFeld;
    private Label semesterNotiz;

    private void notizAktualisieren() {
        if (semesterNotiz == null) {
            return;
        }
        boolean zeigen = textSemester != null && Objects.equals(dienst.semesterAusText(profilId, textSemester), semesterNr);
        semesterNotiz.setVisible(zeigen);
        semesterNotiz.setManaged(zeigen);
    }

    /** Für Tests: steht die Anmerkung "Aus dem Text übernommenes Semester" neben dem Feld? */
    boolean semesterNotizSichtbarFuerTest() {
        return semesterNotiz != null && semesterNotiz.isVisible();
    }

    /** Das Feld "Semester" (Stufe 1 und Vorschau zeigen denselben Stand): vorgewählt das aktuelle, eine Änderung rechnet die Vorschau neu. */
    private HBox semesterZeile() {
        List<KlausurTerminImportService.SemesterWahl> liste = dienst.semester(profilId);
        ComboBox<KlausurTerminImportService.SemesterWahl> box = new ComboBox<>();
        box.getStyleClass().add("semester-auswahl");
        box.getItems().setAll(liste);
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(KlausurTerminImportService.SemesterWahl w) {
                return w == null ? "" : de.studienplaner.service.KlausurGruppen.mitAktuellMarke(w.text(), w.aktuell());
            }

            @Override
            public KlausurTerminImportService.SemesterWahl fromString(String t) {
                return null;
            }
        });
        box.setValue(liste.stream().filter(w -> w.nr() == semesterNr).findFirst().orElse(null));
        box.setTooltip(TooltipFabrik.geteilt(KlausurTerminText.SEMESTER_TIPP));
        box.valueProperty().addListener((o, a, b) -> {
            if (b != null && b.nr() != semesterNr) {
                semesterSetzen(b.nr());
            }
        });
        semesterFeld = box;
        // Anmerkung, solange das gewählte Semester das aus dem Text ist
        Label notiz = new Label(KlausurTerminText.SEMESTER_AUS_TEXT);
        notiz.getStyleClass().add("import-hinweis");
        semesterNotiz = notiz;
        notizAktualisieren();
        HBox zeile = new HBox(8, Formularbausteine.beschriftung(KlausurTerminText.SEMESTER), box, notiz);
        zeile.setAlignment(Pos.CENTER_LEFT);
        return zeile;
    }

    /** Wählt das Semester: Regeln, Stand, Prüfungsphase und Hinweise gelten danach für dieses Semester; die Vorschau wird neu gerechnet. */
    private void semesterSetzen(int nr) {
        semesterNr = nr;
        kontext = dienst.kontext(profilId, nr);
        regeln = dienst.regeln(profilId, nr);
        notizAktualisieren();
        if (schritt == 1) {
            vorschauZeigen();
        }
    }

    /** Für Tests: das Auswahlfeld "Semester" und die Wahl wie ein Klick. */
    ComboBox<KlausurTerminImportService.SemesterWahl> semesterFeldFuerTest() {
        return semesterFeld;
    }

    void semesterSetzenFuerTest(int nr) {
        semesterSetzen(nr);
    }

    int semesterFuerTest() {
        return semesterNr;
    }

    /** Die Frage vor dem Anpassen der Modul-Art (Titel, Text, Weiter, Nochmal); in Tests ersetzbar. */
    static java.util.function.Function<String[], Boolean> artFrage = t -> Formularbausteine.bestaetigen(t[0], t[1], t[2], t[3]);

    private void uebernehmen() {
        List<Zeile> abweichend = KlausurTerminPlan.artAbweichungen(zeilen, ergebnisse);
        boolean anpassen = false;
        if (!abweichend.isEmpty()) {
            List<String> liste = new ArrayList<>();
            for (Zeile z : abweichend) {
                var m = stand.get(z.modulId);
                liste.add(KlausurTerminText.artZeile(m.kuerzel() == null || m.kuerzel().isBlank() ? m.name() : m.kuerzel(),
                        KlausurTerminText.artName(m.art()), KlausurTerminText.artName(z.art)));
            }
            if (!artFrage.apply(new String[] {KlausurTerminText.ART_WARNUNG_TITEL, KlausurTerminText.artWarnung(liste),
                    KlausurTerminText.ART_WEITER, KlausurTerminText.ART_NOCHMAL})) {
                return;
            }
            anpassen = true;
        }
        // Danach EIN Fenster mit allem, was überschrieben, ersetzt oder durchgefallen gesetzt wird (feste Reihenfolge: erst Art, dann diese Liste)
        List<String> liste = KlausurTerminPlan.warnliste(zeilen, ergebnisse, stand);
        boolean fehlversuch = false; // ein geplanter Termin würde durchfallen (nicht: neu als Fehlversuch gesetzt, das steht fest)
        for (int i = 0; i < zeilen.size(); i++) {
            Ergebnis e = ergebnisse.get(i);
            fehlversuch |= zeilen.get(i).gewaehlt && e.sperre() == null && e.aktion() != KlausurTerminPlan.Aktion.KEINE && e.warnText() != null
                    && !e.neuFehlversuch();
        }
        GeplantRegel.Wahl wahl = GeplantRegel.Wahl.FRAGEN;
        if (!liste.isEmpty()) {
            wahl = UebernehmenFrage.fragen(liste, fehlversuch);
            if (wahl == null) {
                return;
            }
        }
        try {
            ergebnisZeigen(dienst.uebernehmen(profilId, semesterNr, zeilen, ergebnisse, anpassen, wahl));
            String zwei = String.join(" ", dienst.zweiGeplant(zeilen, ergebnisse));
            if (!zwei.isEmpty()) {
                Statusband.zeigen(MeldungBox.Typ.WARNUNG, zwei); // erlaubt, nur ein Hinweis
            }
        } catch (IllegalArgumentException fehler) {
            FehlerKonzept.amKnopf(fehler.getMessage(), fuss == null ? null : fuss.weiter());
        }
    }

    private void ergebnisZeigen(KlausurTerminImportService.Zusammenfassung z) {
        schritt = 2;
        fertig = true;
        ergebnisBestaetigt = null;
        if (entwurfSteuerung != null) {
            entwurfSteuerung.abgeschlossen(this);
        }
        Button uebersicht = new Button(KlausurTerminText.ZUR_UEBERSICHT);
        uebersicht.getStyleClass().add("hauptknopf");
        uebersicht.setOnAction(event -> zurueck.run());
        VBox inhalt = new VBox(12, Formularbausteine.ueberschrift(KlausurTerminText.TITEL), text(KlausurTerminText.ergebnis(z)), uebersicht);
        inhalt.setPadding(new Insets(15));
        setCenter(inhalt);
        schritteAktualisieren();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, KlausurTerminText.ergebnis(z));
    }

    /** Nur die Vorschau lässt sich zwischenspeichern (Auswahl und Zuordnungen, nie der Text); der eingefügte Text allein geht verloren. */
    @Override
    public boolean verlassenErlaubt() {
        if (fertig || schritt != 1 || entwurfSteuerung == null) {
            return true;
        }
        return entwurfSteuerung.verlassen(this, !entwurfAlsText().equals(gespeicherterStand), () -> gespeicherterStand = entwurfAlsText(),
                () -> { });
    }

    void entwurfSteuerungSetzen(EntwurfSteuerung steuerung) {
        this.entwurfSteuerung = steuerung;
    }

    @Override
    public EntwurfService.Art art() {
        return EntwurfService.Art.KLAUSUR_TERMINE;
    }

    @Override
    public int schritt() {
        return schritt;
    }

    @Override
    public int schritteGesamt() {
        return 3;
    }

    @Override
    public String beschreibung() {
        return KlausurTerminText.TITEL;
    }

    @Override
    public String entwurfAlsText() {
        return EntwurfJson.schreiben(KlausurTerminEntwurf.von(textSemester, semesterNr, zeilen));
    }

    @Override
    public void entwurfLaden(String daten, int ziel) {
        KlausurTerminEntwurf entwurf = EntwurfJson.lesen(daten, KlausurTerminEntwurf.class);
        List<Zeile> geladen = entwurf.zeilenBauen();
        if (geladen.isEmpty()) {
            throw new de.studienplaner.service.EntwurfUnlesbar("leer");
        }
        textSemester = entwurf.semester();
        if (entwurf.zielSemester() != null && entwurf.zielSemester() >= 1) { // ältere Entwürfe haben keins: es bleibt das aktuelle
            semesterNr = entwurf.zielSemester();
            kontext = dienst.kontext(profilId, semesterNr);
            regeln = dienst.regeln(profilId, semesterNr);
        }
        zeilen.clear();
        zeilen.addAll(geladen);
        vorschauZeigen();
        gespeicherterStand = entwurfAlsText();
    }

    // ---------- Vorschau ----------

    private void neuBerechnen() {
        ergebnisse = KlausurTerminPlan.pruefen(zeilen, stand, regeln);
        tabelle.refresh();
        haken.aktualisieren(zeilen);
        List<String> gruende = KlausurTerminPlan.sperrGruende(zeilen, ergebnisse);
        String grund = gruende.isEmpty() ? null : String.join("\n", gruende); // der rote Grund steht unter den Knöpfen (ImportFuss)
        ImportFuss.weiterSetzen(fuss.weiter(), grund);
        schritteAktualisieren();
    }

    private boolean fehlerGewaehlt() {
        for (int i = 0; i < zeilen.size(); i++) {
            if (zeilen.get(i).gewaehlt && ergebnisse.get(i).sperre() == null && ergebnisse.get(i).hatFehler()) {
                return true;
            }
        }
        return false;
    }

    private Ergebnis ergebnis(Zeile z) {
        int i = zeilen.indexOf(z);
        return i < 0 || i >= ergebnisse.size() ? null : ergebnisse.get(i);
    }

    private void tabelleBauen() {
        tabelle.getColumns().clear();
        tabelle.getItems().setAll(zeilen);
        tabelle.setFixedCellSize(34);
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        haken = new HakenSpalte<>(KlausurTerminText.KOPF_HAKEN, KlausurTerminText.KOPF_HAKEN_TIPP, z -> z.gewaehlt,
                z -> ergebnis(z) == null || ergebnis(z).sperre() != null,
                z -> ergebnis(z) == null ? null : ergebnis(z).sperre(),
                (z, an) -> {
                    z.gewaehlt = an;
                    neuBerechnen();
                }, an -> {
                    for (Zeile z : zeilen) {
                        Ergebnis e = ergebnis(z);
                        if (e != null && e.sperre() == null) {
                            z.gewaehlt = an;
                        }
                    }
                    neuBerechnen();
                });
        haken.leertasteInstallieren(tabelle);
        TableColumn<Zeile, java.util.List<String>> warn = warnSpalte = Formularbausteine.warnSpalte(z -> {
            Ergebnis e = ergebnis(z);
            String text = e == null ? null : e.fehlerText(artText(z));
            List<String> texte = new ArrayList<>();
            if (text != null) {
                texte.add(text);
            }
            warnungenDerZeile(z).forEach(w -> texte.add(w.text()));
            return texte;
        });
        tabelle.getColumns().addAll(List.of(haken.spalte(), warn, modulSpalte(), artSpalte(),
                datumSpalte(),
                textSpalte(KlausurTerminText.KOPF_UHRZEIT, Math.max(textBreite("00:00") + 32, textBreite(KlausurTerminText.KOPF_UHRZEIT) + 24), z -> z.uhrzeit == null ? "" : Datumsformat.uhrzeit(z.uhrzeit), (z, t) -> {
                    LocalTime u = Datumsformat.uhrzeitOptional(t);
                    z.uhrzeit = u;
                    return null;
                }, z -> null),
                textSpalte(KlausurTerminText.KOPF_ORT, 110, z -> z.ort == null ? "" : z.ort, (z, t) -> {
                    z.ort = de.studienplaner.service.KlausurService.terminPruefen(z.datum == null ? LocalDate.of(2000, 1, 2) : z.datum,
                            null, t);
                    return null;
                }, z -> null),
                versuchSpalte(), terminSpalte(), statusSpalte()));
        for (TableColumn<Zeile, ?> s : tabelle.getColumns()) {
            s.setSortable(false);
        }
        TabellenAufbau.ordnen(tabelle); // ⚠ steht wie in jeder Tabelle ganz links
        // Orange Zellen (sperren nie): Modul bei fehlender Voraussetzung, Status wenn mit dem gelöschten Ergebnis ein anderer Termin durchfällt
        Formularbausteine.warnFelder(tabelle, this::warnungenDerZeile);
    }

    /** Die orangen Hinweise einer GEWÄHLTEN Zeile (eine abgewählte wird nicht übernommen, also auch nicht gewarnt). */
    private List<de.studienplaner.service.Warnung> warnungenDerZeile(Zeile z) {
        Ergebnis e = ergebnis(z);
        return e == null || !z.gewaehlt ? List.of() : e.warnungen();
    }

    private String artText(Zeile z) {
        var m = z.modulId == null ? null : stand.get(z.modulId);
        return m == null ? "" : KlausurTerminText.artAbweichung(KlausurTerminText.artName(m.art()), KlausurTerminText.artName(z.art));
    }

    /** Eine feste Spalte: genau so breit wie ihr Inhalt, wächst nie (nur "Status" nimmt den Rest). */
    private static TableColumn<Zeile, Zeile> spalte(String kopf, double breite) {
        TableColumn<Zeile, Zeile> s = new TableColumn<>(kopf);
        s.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue()));
        s.setMinWidth(breite);
        s.setPrefWidth(breite);
        s.setMaxWidth(breite);
        s.setReorderable(false);
        return s;
    }

    private static final double TEXT_SCHRIFT = 14; // etwas größer als die Tabellenschrift: gemessene Breiten haben Luft
    private static final double AUSWAHL_RAND = 56;  // Pfeil der Auswahl (25) plus Innenabstand von Auswahl und Zelle

    private static double textBreite(String text) {
        javafx.scene.text.Text t = new javafx.scene.text.Text(text);
        t.setFont(javafx.scene.text.Font.font(TEXT_SCHRIFT));
        return Math.ceil(t.getLayoutBounds().getWidth());
    }

    /** Breite einer Auswahl-Spalte: der längste Text plus Pfeil und Rand (Kopf mitgerechnet). */
    private static double auswahlBreite(String kopf, java.util.stream.Stream<String> texte) {
        double text = texte.mapToDouble(KlausurTerminImportAnsicht::textBreite).max().orElse(0);
        return Math.max(text + AUSWAHL_RAND, textBreite(kopf) + 24);
    }

    private TableColumn<Zeile, Zeile> modulSpalte() {
        TableColumn<Zeile, Zeile> s = spalte(KlausurTerminText.KOPF_MODUL,
                Math.min(200, auswahlBreite(KlausurTerminText.KOPF_MODUL, java.util.stream.Stream.concat(module.stream().map(ModulWahl::kurz),
                        zeilen.stream().map(z -> KlausurTerminText.nichtAngelegt(z.name()))))));
        ModulWahl neu = new ModulWahl(-1L, KlausurTerminText.NEUES_MODUL, null, null);
        s.setCellFactory(sp -> new TableCell<>() {
            private final ComboBox<ModulWahl> box = new ComboBox<>();
            private boolean fuellt;

            {
                Formularbausteine.zellenAuswahl(this, box);
                box.setConverter(new StringConverter<>() {
                    @Override
                    public String toString(ModulWahl m) {
                        return m == null ? "" : m.kurz();
                    }

                    @Override
                    public ModulWahl fromString(String t) {
                        return null;
                    }
                });
                // In der Liste das Kürzel, der volle Name im Tooltip; das unbekannte Kürzel steht grau und nicht wählbar oben (id null)
                box.setCellFactory(l -> modulZelle(false));
                box.setButtonCell(modulZelle(true));
                box.valueProperty().addListener((o, a, b) -> {
                    Zeile z = getItem();
                    if (fuellt || z == null || b == null || b.id() == null) {
                        return;
                    }
                    if (b == neu) {
                        Long id = schnellAnlegen(z);
                        if (id != null) {
                            z.modulId = id;
                        }
                    } else {
                        z.modulId = b.id();
                    }
                    spaeter(() -> aendern(z, () -> { }));
                });
            }

            @Override
            protected void updateItem(Zeile z, boolean leer) {
                super.updateItem(z, leer);
                if (leer || z == null) {
                    setGraphic(null);
                    FehlerZelle.setzen(this, null);
                    return;
                }
                fuellt = true;
                ModulWahl gewaehlt = module.stream().filter(m -> m.id().equals(z.modulId)).findFirst().orElse(null);
                // Ohne Modul steht das Kürzel (oder die Nummer) aus dem Text als grauer, nicht wählbarer Eintrag ganz oben und ist vorgewählt
                ModulWahl platzhalter = gewaehlt == null ? new ModulWahl(null, z.name(), null, null) : null;
                List<ModulWahl> liste = new ArrayList<>();
                if (platzhalter != null) {
                    liste.add(platzhalter);
                }
                liste.addAll(module);
                liste.add(neu);
                box.getItems().setAll(liste);
                box.setValue(gewaehlt != null ? gewaehlt : platzhalter);
                fuellt = false;
                Ergebnis e = ergebnis(z);
                String grund = e == null ? null : e.modulFehler();
                box.setTooltip(grund != null ? TooltipFabrik.geteilt(grund) : gewaehlt == null ? null : TooltipFabrik.geteilt(gewaehlt.name()));
                Formularbausteine.zellenAuswahl(this, box);
                FehlerZelle.setzen(this, grund);
            }
        });
        return s;
    }

    /** Zelle der Modul-Auswahl: Kürzel, voller Name im Tooltip; der Platzhalter (id null) ist grau und in der Liste nicht wählbar. */
    private static ListCell<ModulWahl> modulZelle(boolean knopf) {
        ListCell<ModulWahl> zelle = Formularbausteine.platzhalterZelle(m -> m.id() == null ? KlausurTerminText.nichtAngelegt(m.kurz()) : m.kurz(), m -> m.id() == null, knopf);
        zelle.itemProperty().addListener((o, a, m) -> zelle.setTooltip(m == null || m.id() == null ? null : TooltipFabrik.geteilt(m.name())));
        return zelle;
    }

    private TableColumn<Zeile, Zeile> artSpalte() {
        TableColumn<Zeile, Zeile> s = spalte(KlausurTerminText.ART, auswahlBreite(KlausurTerminText.ART,
                java.util.Arrays.stream(Pruefungsform.values()).map(f -> f.getKurzname() + " ✓")));
        s.setCellFactory(sp -> new TableCell<>() {
            private final ComboBox<Pruefungsform> box = new ComboBox<>();
            private boolean fuellt;

            {
                Formularbausteine.zellenAuswahl(this, box);
                box.getItems().setAll(Pruefungsform.values());
                box.setCellFactory(l -> new ListCell<>() {
                    @Override
                    protected void updateItem(Pruefungsform form, boolean leer) {
                        super.updateItem(form, leer);
                        getStyleClass().remove("art-modul");
                        if (leer || form == null) {
                            setText(null);
                            return;
                        }
                        boolean istModulArt = form == modulArt(getItem() == null ? null : zeileDerZelle());
                        setText(form.getKurzname() + (istModulArt ? " ✓" : ""));
                        setTooltip(TooltipFabrik.geteilt(form.getAnzeigename() + (istModulArt ? " (" + KlausurTerminText.ART_DES_MODULS + ")" : "")));
                        if (istModulArt) {
                            getStyleClass().add("art-modul");
                        }
                    }
                });
                box.setButtonCell(new ListCell<>() {
                    @Override
                    protected void updateItem(Pruefungsform form, boolean leer) {
                        super.updateItem(form, leer);
                        setText(leer || form == null ? null : form.getKurzname());
                        setTooltip(leer || form == null ? null : TooltipFabrik.geteilt(form.getAnzeigename()));
                    }
                });
                box.valueProperty().addListener((o, a, b) -> {
                    Zeile z = getItem();
                    if (!fuellt && z != null && b != null) {
                        z.art = b;
                        spaeter(() -> aendern(z, () -> { }));
                    }
                });
            }

            private Zeile zeileDerZelle() {
                return getItem();
            }

            @Override
            protected void updateItem(Zeile z, boolean leer) {
                super.updateItem(z, leer);
                if (leer || z == null) {
                    setGraphic(null);
                    FehlerZelle.setzen(this, null);
                    return;
                }
                fuellt = true;
                box.setValue(z.art);
                fuellt = false;
                Ergebnis e = ergebnis(z);
                box.setDisable(e != null && e.sperre() != null);
                Formularbausteine.zellenAuswahl(this, box);
                FehlerZelle.setzen(this, e != null && e.artAbweichung() ? artText(z) : null);
            }
        });
        return s;
    }

    /** Die Art, die das Modul der Zeile laut Modulhandbuch hat (null = keine Angabe). */
    private Pruefungsform modulArt(Zeile z) {
        var m = z == null || z.modulId == null ? null : stand.get(z.modulId);
        return m == null ? null : m.art();
    }

    private TableColumn<Zeile, Zeile> textSpalte(String kopf, double breite, Function<Zeile, String> lesen,
                                                  BiFunction<Zeile, String, String> schreiben, Function<Zeile, String> fehler) {
        TableColumn<Zeile, Zeile> s = spalte(kopf, breite);
        s.setCellFactory(sp -> new TableCell<>() {
            private final TextField feld = new TextField();

            {
                feld.getStyleClass().add("zellen-feld");
                Runnable uebernehmen = () -> {
                    Zeile z = getItem();
                    if (z == null || feld.getText().strip().equals(lesen.apply(z))) {
                        return;
                    }
                    try {
                        aendern(z, () -> schreiben.apply(z, feld.getText()));
                    } catch (IllegalArgumentException ungueltig) {
                        feld.setText(lesen.apply(z));
                        ZellBearbeitung.fehlerRahmen(this);
                        Statusband.zeigen(MeldungBox.Typ.FEHLER, ungueltig.getMessage());
                    }
                };
                feld.setOnAction(event -> uebernehmen.run());
                feld.focusedProperty().addListener((o, a, b) -> {
                    if (!b) {
                        uebernehmen.run();
                    }
                });
            }

            @Override
            protected void updateItem(Zeile z, boolean leer) {
                super.updateItem(z, leer);
                if (leer || z == null) {
                    setGraphic(null);
                    FehlerZelle.setzen(this, null);
                    return;
                }
                feld.setText(lesen.apply(z));
                Ergebnis e = ergebnis(z);
                feld.setDisable(e != null && e.sperre() != null);
                setGraphic(feld);
                FehlerZelle.setzen(this, fehler.apply(z));
            }
        });
        return s;
    }

    private TableColumn<Zeile, Zeile> versuchSpalte() {
        TableColumn<Zeile, Zeile> s = spalte(KlausurTerminText.KOPF_VERSUCH, auswahlBreite(KlausurTerminText.KOPF_VERSUCH, java.util.stream.Stream.of("4")));
        s.setCellFactory(sp -> new TableCell<>() {
            private final ComboBox<Integer> box = new ComboBox<>();
            private boolean fuellt;

            {
                Formularbausteine.zellenAuswahl(this, box);
                box.getItems().setAll(1, 2, 3, 4);
                box.valueProperty().addListener((o, a, b) -> {
                    Zeile z = getItem();
                    if (!fuellt && z != null && b != null) {
                        z.versuchNr = b;
                        spaeter(() -> aendern(z, () -> { }));
                    }
                });
            }

            @Override
            protected void updateItem(Zeile z, boolean leer) {
                super.updateItem(z, leer);
                Ergebnis e = leer || z == null ? null : ergebnis(z);
                setText(null);
                if (e == null || e.aktion() != KlausurTerminPlan.Aktion.NEU && !e.vorhanden() || e.sperre() != null) {
                    setGraphic(null);
                    FehlerZelle.setzen(this, null);
                    return;
                }
                if (e.vorhanden()) {
                    // Ein vorhandener Eintrag hat seine Nummer schon: nur Anzeige (berechnet, wird nicht gespeichert), keine Auswahl
                    setGraphic(null);
                    FehlerZelle.setzen(this, null);
                    setText(String.valueOf(e.versuchNr()));
                    setAlignment(javafx.geometry.Pos.CENTER);
                    setTooltip(TooltipFabrik.geteilt(KlausurTerminText.VERSUCH_ANZEIGE_TIPP));
                    return;
                }
                fuellt = true;
                box.setValue(e.versuchNr());
                fuellt = false;
                Formularbausteine.zellenAuswahl(this, box);
                FehlerZelle.setzen(this, e.versuchFehler());
            }
        });
        return s;
    }

    private TableColumn<Zeile, Zeile> terminSpalte() {
        TableColumn<Zeile, Zeile> s = spalte(KlausurTerminText.KOPF_TERMIN, auswahlBreite(KlausurTerminText.KOPF_TERMIN, java.util.stream.Stream.of("2.")));
        s.setCellFactory(sp -> new TableCell<>() {
            private final ComboBox<Integer> box = new ComboBox<>();
            private boolean fuellt;

            {
                Formularbausteine.zellenAuswahl(this, box);
                box.getItems().setAll(1, 2);
                box.setConverter(new StringConverter<>() {
                    @Override
                    public String toString(Integer t) {
                        return t == null ? "" : t + ".";
                    }

                    @Override
                    public Integer fromString(String text) {
                        return null;
                    }
                });
                box.valueProperty().addListener((o, a, b) -> {
                    Zeile z = getItem();
                    if (!fuellt && z != null && b != null) {
                        z.termin = b;
                        spaeter(() -> aendern(z, () -> { }));
                    }
                });
            }

            @Override
            protected void updateItem(Zeile z, boolean leer) {
                super.updateItem(z, leer);
                Ergebnis e = leer || z == null ? null : ergebnis(z);
                if (e == null || e.aktion() != KlausurTerminPlan.Aktion.NEU && !e.vorhanden() || e.sperre() != null) {
                    setGraphic(null);
                    FehlerZelle.setzen(this, null);
                    return;
                }
                fuellt = true;
                box.setValue(e.termin());
                fuellt = false;
                Formularbausteine.zellenAuswahl(this, box);
                FehlerZelle.setzen(this, e.terminFehler());
            }
        });
        return s;
    }

    private TableColumn<Zeile, Zeile> statusSpalte() {
        TableColumn<Zeile, Zeile> s = spalte(KlausurTerminText.KOPF_STATUS, statusBreite());
        s.setMaxWidth(Double.MAX_VALUE); // die einzige wachsende Spalte
        s.setCellFactory(sp -> new TableCell<>() {
            private final CheckBox ersetzen = new CheckBox(KlausurTerminText.ERSETZEN);

            {
                ersetzen.setOnAction(event -> {
                    if (getItem() != null) {
                        Zeile z = getItem();
                        z.ersetzen = ersetzen.isSelected();
                        spaeter(() -> aendern(z, () -> { }));
                    }
                });
            }

            @Override
            protected void updateItem(Zeile z, boolean leer) {
                super.updateItem(z, leer);
                Ergebnis e = leer || z == null ? null : ergebnis(z);
                setText(null);
                setGraphic(null);
                setTooltip(null);
                if (e == null) {
                    return;
                }
                if (e.frageErsetzen()) {
                    ersetzen.setSelected(z.ersetzen);
                    setGraphic(ersetzen);
                }
                // Nur das Stichwort steht in der Zelle (nie abgeschnitten, die Spalte ist breit genug); der volle Text im Tooltip
                setText(KlausurTerminPlan.statusKurz(e));
                String lang = KlausurTerminPlan.statusLang(e);
                // Mit einer Warnung in dieser Zelle zeigt die Warnmarkierung den vollen Text (kein zweiter Tooltip)
                boolean markiert = warnungenDerZeile(z).stream().anyMatch(w -> w.feld() == de.studienplaner.service.WarnFeld.STATUS);
                if (lang != null && !markiert) {
                    setTooltip(TooltipFabrik.geteilt(lang));
                }
            }
        });
        return s;
    }

    /** Breit genug für das längste Stichwort samt Haken "Ersetzen?" (gemessen, damit nie etwas abgeschnitten wird). */
    static double statusBreite() {
        double text = 0;
        for (String s : List.of(KlausurTerminPlan.STATUS_NEU, KlausurTerminPlan.STATUS_GESPERRT, KlausurTerminPlan.SCHON_EINGETRAGEN,
                de.studienplaner.service.GeplantText.WIRD_FEHLVERSUCH, de.studienplaner.service.GeplantText.VERSCHIEBT,
                KlausurTerminPlan.OHNE_TERMIN, de.studienplaner.service.ErgebnisAendernText.STATUS_KURZ, KlausurTerminPlan.WIRD_ERSETZT,
                de.studienplaner.service.GeplantText.NEUER_FEHLVERSUCH, de.studienplaner.service.GeplantText.SPAETER_GEPLANT)) {
            text = Math.max(text, new javafx.scene.text.Text(s).getLayoutBounds().getWidth());
        }
        double haken = new javafx.scene.text.Text(KlausurTerminText.ERSETZEN).getLayoutBounds().getWidth() + 40;
        return Math.ceil(text + haken + 16);
    }

    /** Eine Zeile wurde geändert: Sie wird gewählt (sonst bliebe "Übernehmen" bei "Schon eingetragen" grau), dann alles neu gerechnet. */
    void aendern(Zeile z, Runnable aenderung) {
        aenderung.run();
        Ergebnis e = ergebnis(z);
        if (e == null || e.sperre() == null) {
            z.gewaehlt = true;
        }
        neuBerechnen();
    }

    // ---------- Regel "Ergebnis ändern" ----------

    /** Die Zeile, deren Rückfrage der Nutzer mit "Weiter" bestätigt hat; sie gilt, solange er in dieser Zeile bleibt. */
    private Zeile ergebnisBestaetigt;

    /**
     * Der Nutzer klickt in den Inhalt der Zeile. Hat sie einen Eintrag mit Ergebnis, kommt die Rückfrage (einmal je Aufenthalt in der Zeile).
     *
     * @return false = "Zeile zurücksetzen": die Zeile hat wieder ihre Ausgangswerte und der Klick gilt nicht
     */
    boolean zeileBetreten(Zeile z) {
        if (z == ergebnisBestaetigt) {
            return true;
        }
        ergebnisBestaetigt = null;
        String ergebnis = z.modulId == null ? null : KlausurTerminPlan.vorhandenesErgebnis(z, stand.get(z.modulId));
        if (ergebnis == null || ergebnis(z) != null && ergebnis(z).sperre() != null) {
            return true;
        }
        if (ErgebnisAendernFrage.fragen(ergebnis)) {
            ergebnisBestaetigt = z;
            return true;
        }
        z.zuruecksetzen();
        neuBerechnen();
        return false;
    }

    /** Ein Klick in den Inhalt einer Zeile (nicht Haken, nicht ⚠) prüft die Regel; ein Klick woanders beendet die Bestätigung. */
    private void klickPruefen(MouseEvent event) {
        javafx.scene.Node n = event.getTarget() instanceof javafx.scene.Node kn ? kn : null;
        while (n != null && !(n instanceof TableCell)) {
            n = n.getParent();
        }
        TableCell<?, ?> zelle = (TableCell<?, ?>) n;
        Zeile z = zelle != null && zelle.getTableRow() != null && zelle.getTableRow().getItem() instanceof Zeile kz ? kz : null;
        boolean inhalt = z != null && zelle.getTableColumn() != haken.spalte() && zelle.getTableColumn() != warnSpalte;
        if (!inhalt) {
            if (z != ergebnisBestaetigt) {
                ergebnisBestaetigt = null;
            }
        } else if (!zeileBetreten(z)) {
            event.consume();
        }
    }

    /** Für Tests: Wer in die Zeile klickt, bekommt die Rückfrage (true = er darf ändern). */
    boolean klickInZeileFuerTest(Zeile z) {
        return zeileBetreten(z);
    }

    /** Für Tests: Klick woanders, die Bestätigung gilt nicht mehr. */
    void zeileVerlassenFuerTest() {
        ergebnisBestaetigt = null;
    }

    /** Ein Tag ist wählbar, wenn das Speichern ihn annimmt (Prüfungsphase des aktuellen Semesters, eine Regel für alle Stellen). */
    boolean tagWaehlbar(LocalDate tag) {
        return regeln.datumFehler(tag) == null;
    }

    /** Das Datum wählt man im Kalender; nur Tage der erlaubten Prüfungsphase sind wählbar (gleiche Regel wie beim Speichern). */
    private TableColumn<Zeile, Zeile> datumSpalte() {
        TableColumn<Zeile, Zeile> s = spalte(KlausurTerminText.KOPF_DATUM, 124);
        s.setCellFactory(sp -> new TableCell<>() {
            private final DatePicker feld = ZellBearbeitung.datumFeld(null);
            // Öffnet im ersten erlaubten Monat des gewählten Semesters, ohne einen Wert zu setzen (eine Stelle für alle Prüfungstermine)
            private final PhasenWahl kalender = PhasenWahl.einrichten(feld, () -> dienst.pruefungsphase(profilId, semesterNr));
            private boolean fuellt;

            {
                feld.setEditable(false);
                feld.getStyleClass().add("zellen-feld");
                feld.setDayCellFactory(p -> kalender.tagMerken(new DateCell() {
                    @Override
                    public void updateItem(LocalDate tag, boolean leer) {
                        super.updateItem(tag, leer);
                        setDisable(!leer && tag != null && !tagWaehlbar(tag));
                    }
                }));
                feld.valueProperty().addListener((o, a, b) -> {
                    Zeile z = getItem();
                    // Der vorläufige Wert beim Öffnen ist keine Wahl; ein Klick auf einen Tag schon
                    if (!fuellt && z != null && b != null && !b.equals(z.datum) && (!kalender.vorlaeufig() || kalender.tagGeklickt())) {
                        aendern(z, () -> z.datum = b);
                    }
                });
                feld.showingProperty().addListener((o, a, zeigt) -> {
                    Zeile z = getItem();
                    LocalDate wahl = feld.getValue();
                    if (!zeigt && z != null && kalender.tagGeklickt() && wahl != null && !wahl.equals(z.datum)) {
                        aendern(z, () -> z.datum = wahl); // der Klick galt dem vorgeschlagenen ersten Tag (der Wert änderte sich nicht)
                    }
                });
            }

            @Override
            protected void updateItem(Zeile z, boolean leer) {
                super.updateItem(z, leer);
                if (leer || z == null) {
                    setGraphic(null);
                    FehlerZelle.setzen(this, null);
                    return;
                }
                fuellt = true;
                feld.setValue(z.datum);
                fuellt = false;
                Ergebnis e = ergebnis(z);
                feld.setDisable(e != null && e.sperre() != null);
                setGraphic(feld);
                FehlerZelle.setzen(this, e == null ? null : e.datumFehler());
            }
        });
        return s;
    }

    /** Erst nach dem Ereignis neu rechnen und zeichnen (nicht mitten im Aktualisieren der Zelle). */
    private static void spaeter(Runnable aktion) {
        javafx.application.Platform.runLater(aktion);
    }

    // ---------- Schnell anlegen ----------

    /** Kleines Fenster: Name und Kürzel aus dem Text, nur die Punkte fehlen. @return die Id des neuen Moduls, null bei Abbruch */
    private Long schnellAnlegen(Zeile z) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(KlausurTerminText.QUICK_TITEL);
        TextField name = new TextField(z.quelle.name());
        TextField kuerzel = new TextField(z.quelle.kuerzel() == null ? "" : z.quelle.kuerzel());
        TextField punkte = new TextField();
        Label fehler = new Label();
        fehler.getStyleClass().add("plausi-fehler");
        fehler.setWrapText(true);
        GridPane raster = new GridPane();
        raster.setHgap(8);
        raster.setVgap(8);
        raster.setPadding(new Insets(12));
        raster.addRow(0, Formularbausteine.beschriftung(KlausurTerminText.QUICK_NAME), name);
        raster.addRow(1, Formularbausteine.beschriftung(KlausurTerminText.QUICK_KUERZEL), kuerzel);
        raster.addRow(2, Formularbausteine.beschriftung(KlausurTerminText.QUICK_PUNKTE), punkte);
        raster.add(text(KlausurTerminText.QUICK_HINWEIS), 0, 3, 2, 1);
        raster.add(fehler, 0, 4, 2, 1);
        dialog.getDialogPane().setContent(raster);
        ButtonType anlegen = new ButtonType(KlausurTerminText.QUICK_ANLEGEN, javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(anlegen, ButtonType.CANCEL);
        Long[] neu = {null};
        dialog.getDialogPane().lookupButton(anlegen).addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            for (TextField f : List.of(name, kuerzel, punkte)) {
                FehlerZelle.setzen(f, false);
            }
            try {
                if (!punkte.getText().strip().matches("\\d{1,3}")) {
                    FehlerZelle.setzen(punkte, true);
                    throw new IllegalArgumentException(KlausurTerminText.QUICK_PUNKTE_FEHLT);
                }
                neu[0] = dienst.modulAnlegen(profilId, name.getText(), kuerzel.getText(), Integer.parseInt(punkte.getText().strip()));
            } catch (IllegalArgumentException ungueltig) {
                fehler.setText(ungueltig.getMessage());
                if (ungueltig.getMessage().toLowerCase().contains("name")) {
                    FehlerZelle.setzen(name, true);
                }
                if (ungueltig.getMessage().toLowerCase().contains("kürzel")) {
                    FehlerZelle.setzen(kuerzel, true);
                }
                event.consume(); // das Fenster bleibt offen, der Grund steht darin
            }
        });
        dialog.showAndWait();
        if (neu[0] != null) {
            moduleNeuLaden();
        }
        return neu[0];
    }

    /** Nach einem neuen Modul: Auswahl und Stand (im gewählten Semester) neu lesen. */
    private void moduleNeuLaden() {
        module = dienst.module(profilId);
        stand = dienst.stand(profilId, semesterNr);
    }

    private static Label text(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("optionen-erklaerung");
        label.setWrapText(true);
        label.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        return label;
    }

    /** Fügt den Text aus der Zwischenablage ein (Knopf im Test und für spätere Bedienung). */
    void einfuegen() {
        String text = Clipboard.getSystemClipboard().getString();
        if (text != null) {
            eingabe.setText(text);
        }
    }

    /** Für Tests: setzt den Text wie ein Einfügen. */
    void textSetzen(String text) {
        eingabe.setText(text);
    }

    /** Für Tests: liest den Text sofort und geht zur Vorschau. */
    void weiter() {
        entprellen.stop();
        gelesen = KlausurTerminParser.lesen(eingabe.getText());
        textSemesterUebernehmen(); // wie nach dem Lesen im Hintergrund
        vorschauSchritt();
    }

    /** Für Tests: der Text ist gelesen, aber die Vorschau noch nicht offen (Stufe 1). */
    void nurLesenFuerTest() {
        entprellen.stop();
        gelesen = KlausurTerminParser.lesen(eingabe.getText());
        textSemesterUebernehmen();
    }

    /** Für Tests: das Modul wurde angelegt (Quick-Add) und der Zeile zugeordnet. */
    void modulZugeordnetFuerTest(Zeile z, Long modulId) {
        moduleNeuLaden();
        aendern(z, () -> z.modulId = modulId);
    }

    /** Für Tests: der Klick auf "Übernehmen". */
    void uebernehmenFuerTest() {
        uebernehmen();
    }

    List<Zeile> zeilenFuerTest() {
        return zeilen;
    }

    void neuBerechnenFuerTest() {
        neuBerechnen();
    }

    /** Für Tests: der Stand der Karte. */
    EinleseZustand zustandFuerTest() {
        return zustand;
    }

    void jetztLesenFuerTest() {
        entprellen.stop();
        textLesen();
    }

    StatusKarte karteFuerTest() {
        return karte;
    }

    TableView<Zeile> tabelle() {
        return tabelle;
    }

    List<Ergebnis> ergebnisse() {
        return ergebnisse;
    }

    ImportFuss.Knoepfe fuss() {
        return fuss;
    }
}
