package de.studienplaner.ui;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.Statistik;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static de.studienplaner.ui.Formularbausteine.aktionsSpalte;
import static de.studienplaner.ui.Formularbausteine.auswahlFuellen;
import static de.studienplaner.ui.Formularbausteine.bestaetigen;
import static de.studienplaner.ui.Formularbausteine.semesterMitLage;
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

    /** Art eines Knotens im Baum. */
    private enum Art { WURZEL, ANERKANNT, NICHT_EINGEPLANT, SEMESTER }

    /** Ein Knoten im Baum. toString() ist die Beschriftung, die der TreeView anzeigt. */
    private record Knoten(Art art, int semester, String text) {
        @Override
        public String toString() {
            return text;
        }
    }

    private final ModulService modulService;
    private final StatistikService statistikService;
    private final StudiengangService studiengangService;
    // Nicht final: Nach "aktuelles Semester setzen" kommt vom Service ein neues Objekt.
    private Studiengang studiengang;
    // Meldet ein geändertes Profil an das Hauptfenster (damit Menü und Leiste aktuell sind).
    private final Consumer<Studiengang> profilGeaendert;

    // Auswahl "Aktuelles Semester" über dem Baum.
    private final ComboBox<Integer> aktuellesSemester = new ComboBox<>();
    // Während die Auswahl neu gefüllt wird, soll sie den Service nicht aufrufen.
    private boolean auswahlWirdGefuellt;

    private final TreeView<Knoten> baum = new TreeView<>();
    private final VBox mitte = new VBox(10);
    private final Label meldung = new Label();
    private final PlanerStatistik statistik = new PlanerStatistik();
    // Zuletzt geladene Statistik; nur für "hat das Profil schon Daten?" beim Knotenwechsel.
    private Statistik letzteStatistik;

    // Alle Module des Profils, frisch vom Service (nach jeder Aktion neu geladen).
    private List<ModulZeile> module = List.of();
    // Der gewählte Knoten, gemerkt als Art + Semester, damit er nach dem Neuaufbau bleibt.
    private Art gewaehlteArt = Art.SEMESTER;
    private int gewaehltesSemester;
    // Während der Baum neu gebaut wird, sollen Auswahl-Ereignisse nichts überschreiben.
    private boolean baumWirdGebaut;

    /**
     * @param profilGeaendert bekommt das Profil, nachdem das aktuelle Semester geändert wurde
     */
    public PlanerSeite(ModulService modulService, StatistikService statistikService,
                       StudiengangService studiengangService, Studiengang studiengang,
                       Consumer<Studiengang> profilGeaendert) {
        this.modulService = modulService;
        this.statistikService = statistikService;
        this.studiengangService = studiengangService;
        this.studiengang = studiengang;
        this.profilGeaendert = profilGeaendert;
        // Beim Öffnen ist das aktuelle Semester des Profils gewählt (Fallback in baumBauen).
        this.gewaehltesSemester = studiengang.getAktuellesSemester();

        baum.setPrefWidth(240);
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

        mitte.setPadding(new Insets(15));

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

        // Eigene Zellen: Tooltip und Doppelklick nur bei Semesterknoten.
        baum.setCellFactory(b -> new SemesterZelle());

        VBox links = new VBox(6, new Label("Aktuelles Semester"), aktuellesSemester, baum);
        links.setPadding(new Insets(8));
        VBox.setVgrow(baum, Priority.ALWAYS);
        setLeft(links);
        setCenter(mitte);
        // Rechts: Statistik des Profils (eigene Klasse PlanerStatistik, in einer ScrollPane).
        setRight(statistik);

        neuLaden();
    }

    // ---------- Laden und Baum ----------

    /**
     * Lädt alle Module und die Statistik neu, baut den Baum (mit CP-Summen) und zeigt die Mitte.
     * Läuft nach jeder Aktion (Einplanen, Verschieben, Rausnehmen, zurück von der Versuchsseite).
     */
    private void neuLaden() {
        module = modulService.alleModule(studiengang.getId());
        // Der Service rechnet in einer readOnly-Transaktion; hier kommt nur das DTO an.
        letzteStatistik = statistikService.statistikVon(studiengang.getId());
        statistik.anzeigen(letzteStatistik);
        baumBauen();
        semesterAuswahlFuellen();
        mitteAnzeigen();
        semesterStatistikAnzeigen();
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
     * Zelle im Semesterbaum: zeigt den Text des Knotens. Nur Semesterknoten haben einen Tooltip
     * und reagieren auf Doppelklick; "Anerkannt" und "Nicht eingeplant" tun dabei nichts.
     */
    private class SemesterZelle extends TreeCell<Knoten> {
        SemesterZelle() {
            setOnMouseClicked(event -> {
                Knoten knoten = getItem();
                if (event.getClickCount() == 2 && !isEmpty() && knoten != null
                        && knoten.art() == Art.SEMESTER) {
                    aktuellesSemesterSetzen(knoten.semester());
                }
            });
        }

        @Override
        protected void updateItem(Knoten knoten, boolean leer) {
            super.updateItem(knoten, leer);
            setText(leer || knoten == null ? null : knoten.toString());
            setTooltip(!leer && knoten != null && knoten.art() == Art.SEMESTER
                    ? new Tooltip("Doppelklick: als aktuelles Semester festlegen.") : null);
        }
    }

    /** Abschnitt 4 der Statistik: nur bei einem gewählten Semester und wenn es Daten gibt. */
    private void semesterStatistikAnzeigen() {
        if (gewaehlteArt == Art.SEMESTER && letzteStatistik.hatDaten()) {
            statistik.semesterAnzeigen(semesterName(gewaehltesSemester), geplanteCp(gewaehltesSemester));
        } else {
            statistik.semesterAnzeigen(null, null);
        }
    }

    private void baumBauen() {
        baumWirdGebaut = true;
        TreeItem<Knoten> wurzel = new TreeItem<>(new Knoten(Art.WURZEL, 0, "Studienverlauf"));
        wurzel.setExpanded(true);
        // Zuerst die anerkannten (nachgetragenen) Module, mit CP-Summe wie bei den Semestern.
        int anerkanntCp = anerkannt().stream().mapToInt(ModulZeile::creditPoints).sum();
        wurzel.getChildren().add(new TreeItem<>(new Knoten(Art.ANERKANNT, 0,
                "Anerkannt (" + anerkannt().size() + ")" + (anerkanntCp > 0 ? " · " + anerkanntCp + " CP" : ""))));
        wurzel.getChildren().add(new TreeItem<>(new Knoten(Art.NICHT_EINGEPLANT, 0,
                "Nicht eingeplant (" + nichtEingeplant().size() + ")")));
        for (int n = 1; n <= anzahlSemester(); n++) {
            wurzel.getChildren().add(new TreeItem<>(new Knoten(Art.SEMESTER, n, semesterKnotenText(n))));
        }
        baum.setRoot(wurzel);

        // Den vorher gewählten Knoten wieder auswählen (gleiche Art und gleiches Semester).
        // Beim Öffnen ist das das aktuelle Semester des Profils (siehe Konstruktor).
        TreeItem<Knoten> auswahl = null;
        TreeItem<Knoten> nichtEingeplantKnoten = null;
        for (TreeItem<Knoten> eintrag : wurzel.getChildren()) {
            Knoten knoten = eintrag.getValue();
            if (knoten.art() == Art.NICHT_EINGEPLANT) {
                nichtEingeplantKnoten = eintrag;
            }
            if (knoten.art() == gewaehlteArt
                    && (gewaehlteArt != Art.SEMESTER || knoten.semester() == gewaehltesSemester)) {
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

    /**
     * Wie viele Semester der Baum zeigt: mindestens die Regelstudienzeit, aber auch bis zum
     * aktuellen Semester und bis zum höchsten geplanten Semester.
     */
    private int anzahlSemester() {
        int hoechstesGeplant = module.stream()
                .filter(m -> m.geplantesSemester() != null)
                .mapToInt(ModulZeile::geplantesSemester)
                .max().orElse(0);
        return Math.max(studiengang.getRegelstudienzeit(),
                Math.max(studiengang.getAktuellesSemester(), hoechstesGeplant));
    }

    /** z. B. "3. Semester (WiSe) · aktuell · 12 CP". Nur Anzeige, keine Regel. */
    private String semesterKnotenText(int semester) {
        int cp = geplanteCp(semester);
        String text = semesterName(semester);
        if (semester == studiengang.getAktuellesSemester()) {
            text += " · aktuell";
        }
        return cp > 0 ? text + " · " + cp + " CP" : text;
    }

    /** "3. Semester (WiSe)"; die Lage berechnet der Studiengang. */
    private String semesterName(int semester) {
        return semester + ". Semester (" + studiengang.semesterlage(semester).getKuerzel() + ")";
    }

    /** Summe der CP aller in diesem Semester eingeplanten Module (für Baum und Statistik). */
    private int geplanteCp(int semester) {
        return geplantIn(semester).stream().mapToInt(ModulZeile::creditPoints).sum();
    }

    private List<ModulZeile> geplantIn(int semester) {
        return module.stream()
                .filter(m -> m.geplantesSemester() != null && m.geplantesSemester() == semester)
                .toList();
    }

    /** Anerkannt: nachgetragene, bestandene Module (Werte aus der ModulZeile). */
    private List<ModulZeile> anerkannt() {
        return module.stream()
                .filter(m -> m.nachgetragen() && m.status() == ModulStatus.BESTANDEN)
                .toList();
    }

    /** Nicht eingeplant und nicht bestanden: Kandidaten fürs Einplanen. */
    private List<ModulZeile> nichtEingeplant() {
        return module.stream()
                .filter(m -> m.geplantesSemester() == null && m.status() != ModulStatus.BESTANDEN)
                .toList();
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
                m -> Notenformat.anzeige(m.status() == ModulStatus.BESTANDEN, m.note())));
        tabelle.getColumns().add(spalte("Kommentar", m -> m.hatKommentar() ? "✓" : ""));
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
        tabelle.getColumns().add(versuchSpalte());
        tabelleEinstellen(tabelle, "Alle offenen Module sind eingeplant.");
        tabelle.getItems().setAll(nichtEingeplant());

        mitte.getChildren().addAll(ueberschrift("Nicht eingeplant"),
                new Label("Zum Einplanen links ein Semester wählen."), tabelle);
    }

    private void semesterAnzeigen(int semester) {
        TableView<ModulZeile> tabelle = new TableView<>();
        tabelle.getColumns().add(spalte("Name", ModulZeile::name));
        tabelle.getColumns().add(zahlenSpalte("CP", ModulZeile::creditPoints));
        tabelle.getColumns().add(spalte("Bereich", PlanerSeite::bereichText));
        tabelle.getColumns().add(spalte("Status", PlanerSeite::statusText));
        tabelle.getColumns().add(versuchSpalte());
        // ↔ öffnet das Verschieben-Formular, ✕ nimmt das Modul nach Rückfrage raus.
        VBox verschiebenFormular = new VBox(6);
        sichtbar(verschiebenFormular, false);
        tabelle.getColumns().add(aktionsSpalte(
                "↔", "Verschieben", m -> verschiebenZeigen(verschiebenFormular, m, semester),
                "✕", "Rausnehmen", m -> rausnehmen(m, semester)));
        tabelleEinstellen(tabelle, "In diesem Semester ist noch nichts eingeplant.");
        tabelle.getItems().setAll(geplantIn(semester));

        mitte.getChildren().addAll(ueberschrift(semesterName(semester)), einplanenBereich(semester),
                tabelle, verschiebenFormular);
    }

    /** Gemeinsame Einstellungen beider Tabellen, inklusive Doppelklick → Versuchsseite. */
    private void tabelleEinstellen(TableView<ModulZeile> tabelle, String leerText) {
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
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

    /** Knopf "Modul einplanen" und darunter (erst nach Klick) Auswahl + "Einplanen". */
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
        auswahlFuellen(auswahl, nichtEingeplant(), "Modul auswählen", "keine Module zum Einplanen");

        // Text zur gewählten Zeile; ein Listener setzt ihn (kein bind).
        Label versuchHinweis = new Label();
        versuchHinweis.setStyle("-fx-text-fill: #444444;");
        auswahl.valueProperty().addListener((eigenschaft, vorher, jetzt) -> versuchHinweis.setText(
                jetzt == null ? "" : jetzt.versuchText() + ", bisher " + jetzt.fehlversuche() + " Fehlversuche"));

        Button einplanen = new Button("Einplanen");
        einplanen.setOnAction(event -> einplanen(auswahl.getValue(), semester));
        VBox formular = new VBox(6, new HBox(10, auswahl, einplanen), versuchHinweis);
        sichtbar(formular, false);

        Button oeffnen = new Button("Modul einplanen");
        oeffnen.setOnAction(event -> sichtbar(formular, !formular.isVisible()));
        return new VBox(6, oeffnen, formular);
    }

    private void einplanen(ModulZeile modul, int semester) {
        if (modul == null) {
            zeigeMeldung("Bitte ein Modul auswählen.", Color.RED);
            return;
        }
        try {
            modulService.einplanen(modul.id(), semester);
            neuLaden();
            zeigeMeldung("'" + modul.name() + "' im " + semester + ". Semester eingeplant.", Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            // z. B. "Das Modul wird nur im Sommersemester angeboten, ..." aus dem Service.
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    // ---------- Verschieben und Rausnehmen ----------

    /** Füllt das kleine Formular unter der Tabelle für dieses Modul und zeigt es. */
    private void verschiebenZeigen(VBox formular, ModulZeile modul, int vonSemester) {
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
        // Alle Semester außer dem jetzigen. Ob das Ziel erlaubt ist, prüft der Service.
        List<Integer> semester = IntStream.rangeClosed(1, anzahlSemester())
                .filter(n -> n != vonSemester).boxed().toList();
        auswahlFuellen(ziel, semester, "Semester auswählen", "kein anderes Semester");

        Button verschieben = new Button("Verschieben");
        verschieben.setOnAction(event -> verschieben(modul, ziel.getValue()));
        Button abbrechen = new Button("Abbrechen");
        abbrechen.setOnAction(event -> sichtbar(formular, false));

        formular.getChildren().setAll(new Label("'" + modul.name() + "' verschieben nach:"),
                new HBox(10, ziel, verschieben, abbrechen));
        sichtbar(formular, true);
        meldung.setText("");
    }

    private void verschieben(ModulZeile modul, Integer zielSemester) {
        if (zielSemester == null) {
            zeigeMeldung("Bitte ein Semester auswählen.", Color.RED);
            return;
        }
        try {
            modulService.planungVerschieben(modul.id(), zielSemester);
            neuLaden();
            zeigeMeldung("'" + modul.name() + "' ins " + zielSemester + ". Semester verschoben.", Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    private void rausnehmen(ModulZeile modul, int semester) {
        if (!bestaetigen("Modul rausnehmen", "Modul '" + modul.name() + "' aus dem " + semester
                + ". Semester rausnehmen? Der Versuch wird entfernt, bisherige Versuche bleiben.", "Rausnehmen")) {
            return;
        }
        try {
            modulService.ausplanen(modul.id());
            neuLaden();
            zeigeMeldung("'" + modul.name() + "' aus dem " + semester + ". Semester rausgenommen.", Color.GREEN);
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
        VersuchAnsicht versuche = new VersuchAnsicht(modulService, studiengang, modul,
                "Zurück zum Planer", this::neuLaden, null);
        versuche.setPadding(new Insets(15));
        setCenter(versuche);
    }

    // ---------- Kleine Helfer ----------

    private static String bereichText(ModulZeile modul) {
        return modul.bereichName() == null ? "" : modul.bereichName();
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
