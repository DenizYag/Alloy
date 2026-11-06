package de.studienplaner.ui;

import de.studienplaner.service.LagenText;
import de.studienplaner.service.LagenVerschiebung;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.Notenrechnung;
import de.studienplaner.service.ProfilEingabe;
import de.studienplaner.service.ProfilText;
import de.studienplaner.service.PrognoseText;
import de.studienplaner.service.Studienverlauf;
import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.Statistik;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static de.studienplaner.ui.Formularbausteine.cpUebersichtZeigen;
import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.formularKnoepfe;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;
import static de.studienplaner.ui.Formularbausteine.zahl;
import static de.studienplaner.ui.Formularbausteine.zahlOderNull;
import static de.studienplaner.ui.Formularbausteine.zahlSetzen;
import static de.studienplaner.ui.Formularbausteine.zahlenFeld;

/**
 * Formular zum Anlegen oder Bearbeiten eines Profils (nur das Formular, ohne Tabelle).
 * <p>
 * Das Formular sammelt nur Eingaben. Ob sie gültig sind, entscheidet der StudiengangService.
 * Was nach "Speichern" oder "Abbrechen" passiert, bestimmt die aufrufende Ansicht.
 * Gleiches Muster wie in ModulbereichAnsicht: Id gesetzt = Modus "Bearbeiten", null = "Neu".
 */
public class ProfilFormular extends VBox implements Verlassbar {

    private final StudiengangService service;
    // Nur für die graue Zeile "Aus Modulen: … · Gesamt: …" im Bearbeiten-Modus.
    private final StatistikService statistikService;
    // Wird mit dem gespeicherten Profil aufgerufen (neu angelegt oder geändert).
    private final Consumer<Studiengang> gespeichert;
    // Wird ausgeführt, wenn der Benutzer abbricht.
    private final Runnable abgebrochen;
    // Löschen mit Rückfrage, dieselbe Methode wie das ✕ in der Profiltabelle.
    // Predicate: gibt true zurück, wenn wirklich gelöscht wurde (false = Rückfrage abgebrochen).
    private final Predicate<Studiengang> loeschen;
    // Wird nach erfolgreichem Löschen ausgeführt (z. B. zurück zur Profilauswahl).
    private final Runnable geloescht;
    // Nur im Import-Modus: bekommt die geprüften Angaben statt eines gespeicherten Profils (sonst null).
    private final Consumer<ProfilEingabe> importBestaetigt;
    private Consumer<ProfilEingabe> importPruefen;

    private final TextField name = new TextField();
    // Optional, nur für die Begrüßung im Menü ("Hallo …!").
    private final TextField nutzerName = new TextField();
    private final ComboBox<Abschluss> abschluss = new ComboBox<>();
    private final TextField aktuellesSemester = zahlenFeld(1);
    private final TextField gesamtCp = zahlenFeld(180);
    private final TextField regelstudienzeit = zahlenFeld(6);
    private final TextField erreichteCp = zahlenFeld(0);
    private final Label cpUebersicht = Formularbausteine.grauZeile();
    private final TextField erlaubteVersuche = zahlenFeld(4);

    // Optionale persönliche Angaben (nicht im Import): Hochschule, Studienbeginn, angerechnete Fachsemester, Wunschnote.
    private final TextField hochschule = new TextField();
    private final ComboBox<Studienverlauf.Eintrag> studienbeginn = new ComboBox<>();
    private final TextField angerechnet = zahlenFeld(0);
    private final ComboBox<BigDecimal> wunschNote = new ComboBox<>();
    // Graue Zeilen: das berechnete Fachsemester (nur mit Studienbeginn) und der Hinweis ab Überschreitung der Regelstudienzeit.
    private final Label fachsemesterZeile = Formularbausteine.grauZeile();
    private final Label hinweisZeile = Formularbausteine.grauZeile();
    // "Aktuelles Semester" und "1. Fachsemester": nur sichtbar, solange kein (erreichter) Studienbeginn gewählt ist.
    private Node alteSemesterZeile;
    // Flag: Die Studienbeginn-Liste wird gerade umgebaut (kein Rückruf).
    private boolean beginnUmbau;
    // So viele Halbjahre hat "Ältere anzeigen" der Liste zusätzlich angehängt (je Klick 2); beim Schließen der Liste wieder 0.
    private int beginnZusatz;
    // Flag: Die Liste wird nach einer Auswahl von "Ältere anzeigen" (Tastatur) neu geöffnet; das Schließen setzt nichts zurück.
    private boolean beginnHaeltOffen;
    // Die Rückfrage vor dem Verschieben von Versuchen: wahr = Weiter (Tests setzen eine feste Antwort).
    private Predicate<LagenVerschiebung.Plan> lagenFrage = LagenDialog::bestaetigen;

    void lagenFrage(Predicate<LagenVerschiebung.Plan> frage) {
        this.lagenFrage = frage;
    }

    // Die Module hinter der kurzen Zeile "N Module passen nicht zur neuen Lage." (nur bei diesem Fehler an der Meldung installiert).
    private final Tooltip lagenDetail = TooltipFabrik.neu();

    // Breit = eigene Seite (Zahlenfelder in Reihen); sonst das schmale Feld rechts (alles untereinander).
    private final boolean breit;
    private final MeldungBox meldung = Formularbausteine.meldung();

    // Teile, die sich je nach Modus (Neu / Bearbeiten) ändern.
    private final Label formularUeberschrift = ueberschrift("");
    // Platz für die Knopfzeile; sie wird bei jedem Moduswechsel neu gebaut (mit/ohne Löschen).
    private final VBox knopfBereich = new VBox();
    // Das bearbeitete Profil; null = Modus "Neu".
    private Studiengang bearbeitetesProfil;
    // Lage des 1. Fachsemesters: zwei Auswahlknöpfe. Die ToggleGroup sorgt dafür,
    // dass immer nur einer von beiden gewählt ist (wie bei einem Radio-Sender).
    private final ToggleGroup lageGruppe = new ToggleGroup();
    private final RadioButton winter = new RadioButton("Wintersemester");
    private final RadioButton sommer = new RadioButton("Sommersemester");

    /**
     * @param loeschen  Löschen mit Rückfrage (true = gelöscht); Fehler des Services als Exception
     * @param geloescht läuft nach erfolgreichem Löschen
     */
    public ProfilFormular(StudiengangService service, StatistikService statistikService,
                          Consumer<Studiengang> gespeichert, Runnable abgebrochen,
                          Predicate<Studiengang> loeschen, Runnable geloescht) {
        this(service, statistikService, gespeichert, abgebrochen, loeschen, geloescht, null, null, false);
    }

    /** Wie oben; {@code breit} = das Formular steht auf einer eigenen Seite (Klasse formular-spalte, Zahlenfelder in Reihen). */
    public ProfilFormular(StudiengangService service, StatistikService statistikService,
                          Consumer<Studiengang> gespeichert, Runnable abgebrochen,
                          Predicate<Studiengang> loeschen, Runnable geloescht, boolean breit) {
        this(service, statistikService, gespeichert, abgebrochen, loeschen, geloescht, null, null, breit);
    }

    /**
     * Dasselbe Formular für den Import (Schritt "Profil"): Es legt nichts an, sondern gibt die geprüften Angaben weiter; die
     * Felder sind vorbelegt, der Knopf heißt "Importieren", der zweite "Zurück".
     *
     * @param pruefen     prüft die Angaben (Regeln des StudiengangService); wirft IllegalArgumentException mit Klartext
     * @param vorbelegung die Angaben aus dem Import (Name darf leer sein)
     * @param bestaetigt  bekommt die geprüften Angaben
     * @param zurueck     läuft bei "Zurück"
     */
    public ProfilFormular(Consumer<ProfilEingabe> pruefen, ProfilEingabe vorbelegung, Consumer<ProfilEingabe> bestaetigt,
                          Runnable zurueck) {
        this(null, null, p -> { }, zurueck, p -> false, () -> { }, vorbelegung, bestaetigt, false);
        this.importPruefen = pruefen;
    }

    private ProfilFormular(StudiengangService service, StatistikService statistikService,
                           Consumer<Studiengang> gespeichert, Runnable abgebrochen,
                           Predicate<Studiengang> loeschen, Runnable geloescht,
                           ProfilEingabe vorbelegung, Consumer<ProfilEingabe> bestaetigt, boolean breit) {
        this.importBestaetigt = bestaetigt;
        this.breit = breit;
        if (breit) {
            getStyleClass().add("formular-spalte");
        }
        this.service = service;
        this.statistikService = statistikService;
        this.gespeichert = gespeichert;
        this.abgebrochen = abgebrochen;
        this.loeschen = loeschen;
        this.geloescht = geloescht;

        name.setPromptText("z. B. Wirtschaftsinformatik");
        Formularbausteine.optional(nutzerName, "Nur für die Begrüßung im Menü.");
        abschluss.getItems().addAll(Abschluss.values());
        Formularbausteine.platzhalterAuswahl(abschluss, "Bitte wählen");
        abschluss.setConverter(new AbschlussAnzeige());
        winter.setToggleGroup(lageGruppe);
        sommer.setToggleGroup(lageGruppe);
        winter.setSelected(true); // Neu: Wintersemester ist vorausgewählt

        // Die Beschriftung steht über dem Feld. Breit (eigene Seite): Zahlenfelder in Reihen; schmal (Feld rechts, 320 px): untereinander.
        abschluss.setMaxWidth(Double.MAX_VALUE);
        boolean mitDetails = bestaetigt == null; // im Import gibt es die persönlichen Angaben nicht
        List<Node> zeilen = new ArrayList<>();
        zeilen.add(KalenderFormular.feld("Dein Name", nutzerName));
        zeilen.add(KalenderFormular.feld("Studiengang", name));
        if (mitDetails) {
            hochschuleEinrichten();
            zeilen.add(feldMitHilfe(ProfilText.HOCHSCHULE, ProfilText.HOCHSCHULE_ERKLAERUNG, hochschule));
        }
        zeilen.add(KalenderFormular.feld("Abschluss", abschluss));
        if (mitDetails) {
            studienbeginnEinrichten();
            zeilen.add(paar(feldMitHilfe(ProfilText.STUDIENBEGINN, ProfilText.BEGINN_ERKLAERUNG, studienbeginn),
                    feldMitHilfe(ProfilText.ANGERECHNETE_FACHSEMESTER, ProfilText.ANGERECHNET_ERKLAERUNG, angerechnet)));
            zeilen.add(fachsemesterZeile);
            zeilen.add(hinweisZeile);
        }
        alteSemesterZeile = paar(KalenderFormular.feld("Aktuelles Semester", aktuellesSemester),
                KalenderFormular.feld("1. Fachsemester", new HBox(10, winter, sommer)));
        zeilen.add(alteSemesterZeile);
        zeilen.add(paar(KalenderFormular.feld("Regelstudienzeit (Semester)", regelstudienzeit),
                KalenderFormular.feld(Leistungseinheit.text("Gesamt-{LP}"), gesamtCp)));
        // Die graue Übersichtszeile unter dem Paar füllt bearbeiten().
        zeilen.add(paar(KalenderFormular.feld(Leistungseinheit.text("Bereits erreichte {LP}"), erreichteCp),
                KalenderFormular.feld("Erlaubte Prüfungsversuche pro Modul", erlaubteVersuche)));
        zeilen.add(cpUebersicht);
        if (mitDetails) {
            wunschnoteEinrichten();
            zeilen.add(feldMitHilfe(ProfilText.WUNSCHNOTE, ProfilText.WUNSCHNOTE_ERKLAERUNG, wunschNote));
        }
        // Ids nur zum Wiederfinden (Tests); Farben und Maße kommen aus dem CSS.
        name.setId("studiengang-name");
        winter.setId("erste-lage-winter");
        sommer.setId("erste-lage-sommer");
        abschluss.setId("abschluss");
        hochschule.setId("hochschule");
        studienbeginn.setId("studienbeginn");
        angerechnet.setId("angerechnete-fachsemester");
        wunschNote.setId("wunschnote");
        fachsemesterZeile.setId("fachsemester-zeile");
        hinweisZeile.setId("regelstudienzeit-hinweis");
        aktuellesSemester.setId("aktuelles-semester");
        regelstudienzeit.setId("regelstudienzeit");
        alteSemesterZeile.setId("alte-semester");
        VBox raster = new VBox(8);
        raster.getChildren().addAll(zeilen);

        setSpacing(10);
        getChildren().addAll(formularUeberschrift, raster, knopfBereich, meldung);
        // Speichern bleibt gesperrt, bis die Pflichtfelder da sind (Pflichtfelder).
        name.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        abschluss.valueProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        for (TextField zahlenFeld : List.of(aktuellesSemester, gesamtCp, regelstudienzeit, erlaubteVersuche)) {
            zahlenFeld.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        }
        if (mitDetails) {
            // Die graue Fachsemester-Zeile, die Sichtbarkeit der alten Felder und die Liste hängen an diesen Eingaben.
            for (TextField feld : List.of(aktuellesSemester, regelstudienzeit, angerechnet)) {
                feld.textProperty().addListener((eigenschaft, vorher, jetzt) -> semesterAnzeigeAktualisieren());
            }
            beginnListeAufbauen(null);
            semesterAnzeigeAktualisieren();
        }
        setzeModus(null);
        if (vorbelegung != null) {
            vorbelegen(vorbelegung);
        }
        zustand.merken(stand());
    }

    // ---------- Persönliche Angaben: Aufbau ----------

    /** Zwei Felder nebeneinander (breit) oder untereinander (schmal). */
    private Node paar(Node links, Node rechts) {
        if (!breit) {
            return new VBox(8, links, rechts);
        }
        // Beide Hälften gleich breit: bevorzugte Breite 0, den Platz teilen sich beide.
        for (Node zelle : List.of(links, rechts)) {
            ((Region) zelle).setPrefWidth(0);
        }
        return new HBox(10, links, rechts);
    }

    private static VBox feldMitHilfe(String text, String erklaerung, Node feld) {
        VBox box = new VBox(2, Formularbausteine.erklaertesLabel(text, erklaerung), feld);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    private void hochschuleEinrichten() {
        Formularbausteine.optional(hochschule);
        int hoechstens = Studiengang.MAX_HOCHSCHULE_LAENGE;
        hochschule.setTextFormatter(new TextFormatter<String>(
                aenderung -> aenderung.getControlNewText().length() <= hoechstens ? aenderung : null));
    }

    private void studienbeginnEinrichten() {
        Formularbausteine.optional(angerechnet);
        angerechnet.clear();
        studienbeginn.setMaxWidth(Double.MAX_VALUE);
        studienbeginn.setConverter(new StringConverter<>() {
            @Override
            public String toString(Studienverlauf.Eintrag eintrag) {
                return eintrag == null ? "" : eintrag.text();
            }

            @Override
            public Studienverlauf.Eintrag fromString(String text) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(studienbeginn, ProfilText.BEGINN_PLATZHALTER);
        studienbeginn.setCellFactory(liste -> beginnZelle());
        studienbeginn.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (beginnUmbau) {
                return;
            }
            if (jetzt != null && !jetzt.waehlbar()) {
                // "Ältere anzeigen" ist keine Auswahl (etwa per Tastatur gewählt): der alte Wert bleibt, die Liste wächst.
                beginnWertSetzen(vorher);
                beginnErweitern();
                beginnHaeltOffen = true;
                Platform.runLater(() -> {
                    if (!studienbeginn.isShowing()) {
                        studienbeginn.show();
                    }
                    beginnHaeltOffen = false;
                });
                return;
            }
            semesterAnzeigeAktualisieren();
        });
        // Wegklicken, Esc oder eine Auswahl schließt die Liste: dann wieder nur die Halbjahre der Regelstudienzeit; ein gewählter
        // älterer Beginn bleibt als eigener Eintrag stehen.
        studienbeginn.setOnShown(ereignis -> beginnKlickFilterEinbauen());
        studienbeginn.setOnHidden(ereignis -> {
            if (!beginnHaeltOffen && beginnZusatz != 0) {
                beginnZusatz = 0;
                beginnListeAufbauen(beginnWert());
            }
        });
        regelstudienzeit.textProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!studienbeginn.isShowing()) {
                beginnListeAufbauen(beginnWert());
            }
        });
    }

    /**
     * Die Zelle der Liste; "Ältere anzeigen" steht kursiv und grau, denn es ist kein Beginn, sondern eine Aktion.
     */
    private ListCell<Studienverlauf.Eintrag> beginnZelle() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Studienverlauf.Eintrag eintrag, boolean leer) {
                super.updateItem(eintrag, leer);
                setText(leer || eintrag == null ? null : eintrag.text());
                getStyleClass().remove("auswahl-mehr");
                if (!leer && eintrag != null && !eintrag.waehlbar()) {
                    getStyleClass().add("auswahl-mehr");
                }
            }
        };
    }

    /**
     * Ein Klick auf "Ältere anzeigen" hängt zwei Halbjahre an und schließt die Liste NICHT. Die ComboBox schließt sich sonst bei jedem Klick
     * in ihrer Liste, noch bevor die Zelle das Ereignis sieht (Filter der Liste in ihrem Skin). Darum steht der Filter an der Wurzel des
     * Popup-Fensters, die vor der Liste dran ist: Er verbraucht Drücken, Loslassen und Klick auf diesen Eintrag, dann sieht die Liste nichts.
     */
    private void beginnKlickFilterEinbauen() {
        if (!(studienbeginn.getSkin() instanceof ComboBoxListViewSkin<?> skin) || skin.getPopupContent() == null
                || skin.getPopupContent().getScene() == null) {
            return;
        }
        Node wurzel = skin.getPopupContent().getScene().getRoot();
        if (Boolean.TRUE.equals(wurzel.getProperties().get("beginn-filter"))) {
            return;
        }
        wurzel.getProperties().put("beginn-filter", true);
        wurzel.addEventFilter(MouseEvent.ANY, ereignis -> {
            if (ereignis.getEventType() != MouseEvent.MOUSE_PRESSED && ereignis.getEventType() != MouseEvent.MOUSE_RELEASED
                    && ereignis.getEventType() != MouseEvent.MOUSE_CLICKED) {
                return;
            }
            Node knoten = ereignis.getTarget() instanceof Node n ? n : null;
            while (knoten != null && !(knoten instanceof ListCell<?>)) {
                knoten = knoten.getParent();
            }
            if (knoten instanceof ListCell<?> zelle && zelle.getItem() instanceof Studienverlauf.Eintrag eintrag && !eintrag.waehlbar()) {
                ereignis.consume();
                if (ereignis.getEventType() == MouseEvent.MOUSE_RELEASED) {
                    beginnErweitern();
                }
            }
        });
    }

    private void wunschnoteEinrichten() {
        wunschNote.getItems().addAll(Notenrechnung.stufen());
        wunschNote.setMaxWidth(Double.MAX_VALUE);
        wunschNote.setConverter(new StringConverter<>() {
            @Override
            public String toString(BigDecimal stufe) {
                return stufe == null ? "" : PrognoseText.stufe(stufe);
            }

            @Override
            public BigDecimal fromString(String text) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(wunschNote, ProfilText.WUNSCHNOTE_PLATZHALTER);
    }

    // ---------- Persönliche Angaben: Studienbeginn und Fachsemester ----------

    private LocalDate heute() {
        return service != null ? service.heute() : LocalDate.now();
    }

    /** Der gewählte Studienbeginn ("2024W") oder null. */
    private String beginnWert() {
        Studienverlauf.Eintrag gewaehlt = studienbeginn.getValue();
        return gewaehlt == null ? null : gewaehlt.wert();
    }

    /** Die Einträge der Liste: Regelstudienzeit plus {@link #beginnZusatz} Halbjahre; {@code mitgefuehrt} steht, wenn nötig, als eigener Eintrag. */
    private List<Studienverlauf.Eintrag> beginnEintraege(String mitgefuehrt) {
        Integer rsz = zahlLesen(regelstudienzeit);
        return Studienverlauf.beginnListe(rsz == null ? 6 : rsz, beginnZusatz, heute(), mitgefuehrt).stream()
                .filter(e -> e.art() != Studienverlauf.Art.PLATZHALTER).toList(); // der Platzhalter steht grau in der Box
    }

    /** Baut die Liste neu und wählt {@code waehle}; liegt er außerhalb der Liste, steht er als eigener Eintrag darin. */
    private void beginnListeAufbauen(String waehle) {
        List<Studienverlauf.Eintrag> eintraege = beginnEintraege(waehle);
        beginnUmbau = true;
        try {
            studienbeginn.getItems().setAll(eintraege);
            studienbeginn.setValue(eintraege.stream().filter(e -> waehle != null && waehle.equals(e.wert())).findFirst().orElse(null));
        } finally {
            beginnUmbau = false;
        }
        semesterAnzeigeAktualisieren();
    }

    private void beginnWertSetzen(Studienverlauf.Eintrag eintrag) {
        beginnUmbau = true;
        try {
            studienbeginn.setValue(eintrag);
        } finally {
            beginnUmbau = false;
        }
    }

    /** "Ältere anzeigen": zwei Halbjahre mehr, nur angehängt (die offene Liste springt nicht), bis zur Obergrenze; dann fehlt der Eintrag. */
    private void beginnErweitern() {
        beginnZusatz += 2;
        List<Studienverlauf.Eintrag> soll = beginnEintraege(beginnWert());
        beginnUmbau = true;
        try {
            List<Studienverlauf.Eintrag> items = studienbeginn.getItems();
            items.removeIf(e -> !e.waehlbar());
            for (int i = 0; i < soll.size(); i++) {
                if (!items.contains(soll.get(i))) {
                    items.add(Math.min(i, items.size()), soll.get(i));
                }
            }
        } finally {
            beginnUmbau = false;
        }
    }

    /**
     * Mit (erreichtem) Studienbeginn: die graue Zeile "Aktuelles Fachsemester: N", die alten Felder ausgeblendet. Ohne: die alten Felder.
     * Liegt das Fachsemester über der Regelstudienzeit, steht darunter ein grauer Hinweis (ohne Warnzeichen).
     */
    private void semesterAnzeigeAktualisieren() {
        if (alteSemesterZeile == null || importBestaetigt != null) {
            return;
        }
        String beginn = beginnWert();
        Integer berechnet = beginn == null ? null : Studienverlauf.fachsemester(beginn, zahlLesen(angerechnet), heute());
        fachsemesterZeile.setText(berechnet == null ? "" : ProfilText.aktuellesFachsemester(berechnet));
        sichtbar(fachsemesterZeile, berechnet != null);
        sichtbar(alteSemesterZeile, berechnet == null);
        Integer semester = berechnet != null ? berechnet : zahlLesen(aktuellesSemester);
        Integer rsz = zahlLesen(regelstudienzeit);
        Optional<String> hinweis = semester == null || rsz == null ? Optional.empty()
                : Studienverlauf.hinweisRegelstudienzeit(semester, rsz);
        hinweisZeile.setText(hinweis.orElse(""));
        sichtbar(hinweisZeile, hinweis.isPresent());
    }

    /** Ein optionales Zahlenfeld: leer = null. */
    private static Integer zahlLesen(TextField feld) {
        String text = feld.getText();
        try {
            return text == null || text.isBlank() ? null : Integer.valueOf(text.strip());
        } catch (NumberFormatException zuGross) {
            return null;
        }
    }

    /** Füllt die Felder aus den Angaben eines Imports (Neu-Modus bleibt). */
    private void vorbelegen(ProfilEingabe e) {
        name.setText(e.name() == null ? "" : e.name());
        abschluss.setValue(e.abschluss());
        zahlSetzen(aktuellesSemester, e.aktuellesSemester());
        zahlSetzen(gesamtCp, e.gesamtCp());
        zahlSetzen(regelstudienzeit, e.regelstudienzeit());
        zahlSetzen(erreichteCp, e.erreichteCp());
        zahlSetzen(erlaubteVersuche, e.erlaubteVersuche());
        (e.ersteSemesterLage() == Semesterlage.SOMMER ? sommer : winter).setSelected(true);
    }

    // ---------- Pflichtfelder und Änderungen ----------

    private final FormularZustand zustand = new FormularZustand();
    private Formularbausteine.GrundKnopf speichernKnopf;

    private String pflichtGrund() {
        return Pflichtfelder.grund(Pflichtfelder.Pflichtfeld.eingabe("Studiengang", name.getText()),
                Pflichtfelder.Pflichtfeld.eingabe("Aktuelles Semester", aktuellesSemester.getText()),
                Pflichtfelder.Pflichtfeld.eingabe(Leistungseinheit.text("Gesamt-{LP}"), gesamtCp.getText()),
                Pflichtfelder.Pflichtfeld.eingabe("Regelstudienzeit", regelstudienzeit.getText()),
                Pflichtfelder.Pflichtfeld.eingabe("Erlaubte Versuche", erlaubteVersuche.getText()),
                Pflichtfelder.Pflichtfeld.auswahl("einen Abschluss", abschluss.getValue() != null));
    }

    private Runnable beiFreigabe = () -> { };

    private void freigabeAktualisieren() {
        if (speichernKnopf != null) {
            speichernKnopf.setGrund(pflichtGrund());
        }
        beiFreigabe.run();
    }

    /** Import: Der Fuß des Ablaufs fragt hier, warum "Weiter" noch gesperrt ist (null = frei). */
    String importGrund() {
        return pflichtGrund();
    }

    /** Import: wird gerufen, wenn sich ändert, ob die Pflichtfelder da sind. */
    void beiFreigabe(Runnable aktion) {
        this.beiFreigabe = aktion;
    }

    /** Import: prüft die Angaben und gibt sie weiter ("Weiter" im Fuß); false, wenn das Formular offen bleibt. */
    boolean importWeitergeben() {
        return speichernOk();
    }

    /** Import: die Angaben, wie sie jetzt im Formular stehen (auch ungeprüft); null, wenn sie sich nicht lesen lassen. */
    ProfilEingabe entwurf() {
        try {
            return new ProfilEingabe(name.getText(), abschluss.getValue(), zahl(aktuellesSemester), zahl(gesamtCp),
                    zahl(regelstudienzeit), zahlOderNull(erreichteCp), zahl(erlaubteVersuche), gewaehlteLage(), nutzerName.getText());
        } catch (RuntimeException unlesbar) {
            return null;
        }
    }

    /** Alle Eingaben als ein Text: Grundlage für "Änderungen speichern?" (Ausgangszustand nach dem Laden). */
    private String stand() {
        return String.join("|", name.getText(), nutzerName.getText(), String.valueOf(abschluss.getValue()),
                String.valueOf(sommer.isSelected()), aktuellesSemester.getText(), gesamtCp.getText(),
                regelstudienzeit.getText(), erreichteCp.getText(), erlaubteVersuche.getText(), hochschule.getText(),
                String.valueOf(beginnWert()), angerechnet.getText(), String.valueOf(wunschNote.getValue()));
    }

    /** Hat der Nutzer seit dem Öffnen etwas geändert? */
    public boolean hatAenderungen() {
        return zustand.geaendert(stand());
    }

    /** Seitenwechsel und Fenster schließen: bei Änderungen "Änderungen speichern?" (Verwerfen setzt zurück). */
    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(this::hatAenderungen, this::speichernOk, this::zuruecksetzen).weiter();
    }

    /**
     * Füllt das Formular mit den Werten eines Profils und schaltet in den Modus "Bearbeiten".
     * Nur einfache Felder, kein getModule()/getModulbereiche() (LAZY).
     */
    public void bearbeiten(Studiengang profil) {
        name.setText(profil.getName());
        nutzerName.setText(profil.getNutzerName() == null ? "" : profil.getNutzerName());
        abschluss.setValue(profil.getAbschluss());
        zahlSetzen(aktuellesSemester, profil.getAktuellesSemester());
        zahlSetzen(gesamtCp, profil.getGesamtCp());
        zahlSetzen(regelstudienzeit, profil.getRegelstudienzeit());
        zahlSetzen(erreichteCp, profil.getErreichteCp());
        zahlSetzen(erlaubteVersuche, profil.getErlaubteVersuche());
        // Den gespeicherten Wert auswählen; die ToggleGroup wählt den anderen Knopf ab.
        (profil.getErsteSemesterLage() == Semesterlage.SOMMER ? sommer : winter).setSelected(true);
        hochschule.setText(profil.getHochschule() == null ? "" : profil.getHochschule());
        angerechnet.setText(profil.getAngerechneteFachsemester() == null ? "" : String.valueOf(profil.getAngerechneteFachsemester()));
        beginnListeAufbauen(profil.getStudienbeginn());
        wunschNote.setValue(wunschNote.getItems().stream()
                .filter(stufe -> profil.getWunschNote() != null && stufe.compareTo(profil.getWunschNote()) == 0)
                .findFirst().orElse(null));
        // Zahlen aus dem StatistikService (readOnly-Transaktion); das Formular rechnet nichts.
        Statistik statistik = statistikService.statistikVon(profil.getId());
        cpUebersichtZeigen(cpUebersicht, statistik.modulCp(), statistik.erreichteCp(), statistik.gesamtCp());
        meldung.setText("");
        Tooltip.uninstall(meldung, lagenDetail);
        setzeModus(profil);
        zustand.merken(stand()); // erst jetzt ist das Formular ganz geladen
    }

    /**
     * Passt Überschrift und Knopfzeile an den Modus an (profil = null bedeutet "Neu").
     * Den roten Knopf "Profil löschen" gibt es nur beim Bearbeiten.
     */
    private void setzeModus(Studiengang profil) {
        bearbeitetesProfil = profil;
        boolean bearbeiten = profil != null;
        formularUeberschrift.setText(bearbeiten ? "Profil bearbeiten" : "Neues Profil");
        if (importBestaetigt != null) {
            // Im Import steht die Knopfzeile (Zurück, Weiter, Abbrechen) im Fuß des Ablaufs, nicht im Formular; die Karte
            // "Neues Profil anlegen" trägt schon die Überschrift.
            knopfBereich.getChildren().clear();
            formularUeberschrift.setVisible(false);
            formularUeberschrift.setManaged(false);
            freigabeAktualisieren();
            return;
        }
        javafx.scene.layout.HBox knoepfe = formularKnoepfe(this::speichern, this::abbrechen,
                bearbeiten ? this::loeschenGeklickt : null, "Profil löschen");
        speichernKnopf = Formularbausteine.speichernKnopf(knoepfe);
        knopfBereich.getChildren().setAll(knoepfe);
        freigabeAktualisieren();
    }

    private void abbrechen() {
        if (importBestaetigt == null) {
            zuruecksetzen();
        }
        abgebrochen.run();
    }

    /** "Profil löschen": gleiche Rückfrage und Lösch-Methode wie das ✕ in der Tabelle. */
    private void loeschenGeklickt() {
        try {
            if (loeschen.test(bearbeitetesProfil)) {
                zuruecksetzen();
                geloescht.run();
            }
        } catch (IllegalArgumentException fehler) {
            // Der Service hat das Löschen verweigert: Meldung im Formular, Formular bleibt offen.
            meldung.setText(fehler.getMessage());
            meldung.setTextFill(Color.RED);
        }
    }

    /** Leeres Formular im Modus "Neu" (für das rechte Feld der Profilauswahl). */
    public void neu() {
        zuruecksetzen();
    }

    /** Der Speichern-Knopf. */
    private void speichern() {
        speichernOk();
    }

    /**
     * Liest die Eingaben und ruft je nach Modus "anlegen" oder "ändern" im Service auf; true = gelungen. Bei einem Fehler
     * bleibt das Formular offen und zeigt die Meldung.
     */
    boolean speichernOk() {
        Tooltip.uninstall(meldung, lagenDetail);
        String grund = pflichtGrund();
        if (grund != null) {
            meldung.setText(grund);
            meldung.setTextFill(Color.RED);
            return false;
        }
        if (importBestaetigt != null) {
            return importAngabenWeitergeben();
        }
        try {
            ProfilEingabe eingabe = alleAngaben();
            Studiengang profil;
            List<String> datumWeg = List.of();
            if (bearbeitetesProfil == null) {
                profil = service.profilAnlegen(eingabe);
            } else {
                // Ändert sich die Lage des 1. Fachsemesters, fragt der Dialog, bevor Versuche rücken, Anerkannt oder Semester fehlt
                // bekommen; der Service speichert dann Profil und Versuche in EINER Transaktion. Lässt sich ein geplanter Versuch nicht
                // verschieben, steht eine kurze Zeile unter dem Formular.
                LagenVerschiebung.Plan plan = service.lagenwechselPlan(bearbeitetesProfil.getId(), eingabe.ersteSemesterLage(),
                        eingabe.aktuellesSemester());
                if (plan.fehler() != null) {
                    meldung.setText(plan.fehler());
                    meldung.setTextFill(Color.RED);
                    Tooltip.install(meldung, lagenDetail);
                    lagenDetail.setText(plan.detail());
                    return false;
                }
                if (!plan.leer() && !lagenFrage.test(plan)) {
                    return false; // Abbrechen: nichts wurde geändert
                }
                profil = service.profilAendernMitVerschieben(bearbeitetesProfil.getId(), eingabe);
                datumWeg = plan.eintraege().stream().filter(LagenVerschiebung.Eintrag::datumFaelltWeg)
                        .map(LagenVerschiebung.Eintrag::modul).distinct().toList();
            }

            zuruecksetzen();
            // Das vom Service zurückgegebene Objekt ist der aktuelle Stand aus der Datenbank.
            gespeichert.accept(profil);
            if (!datumWeg.isEmpty()) {
                Statusband.zeigen(MeldungBox.Typ.HINWEIS, LagenText.terminNeuEintragen(datumWeg)); // nach "Profil gespeichert"
            }
            return true;
        } catch (IllegalArgumentException fehler) {
            // Der Service hat die Eingabe abgelehnt: Meldung zeigen, Felder stehen lassen.
            meldung.setText(fehler.getMessage());
            meldung.setTextFill(Color.RED);
            return false;
        }
    }

    /**
     * Alle Angaben für Anlegen und Ändern. Mit erreichtem Studienbeginn gelten das berechnete Fachsemester und die Lage dazu
     * (die alten Felder sind dann ausgeblendet); die Akzentfarbe bleibt, wie sie ist.
     */
    private ProfilEingabe alleAngaben() {
        String beginn = beginnWert();
        Integer berechnet = beginn == null ? null : Studienverlauf.fachsemester(beginn, zahlLesen(angerechnet), heute());
        int semester = berechnet != null ? berechnet : zahl(aktuellesSemester);
        Semesterlage lage = berechnet != null ? Studienverlauf.lageErstesSemester(berechnet, heute()) : gewaehlteLage();
        String schule = hochschule.getText();
        return new ProfilEingabe(name.getText(), abschluss.getValue(), semester, zahl(gesamtCp), zahl(regelstudienzeit),
                zahlOderNull(erreichteCp), zahl(erlaubteVersuche), lage, nutzerName.getText(),
                schule == null || schule.isBlank() ? null : schule, beginn, zahlLesen(angerechnet), wunschNote.getValue(),
                bearbeitetesProfil == null ? null : bearbeitetesProfil.getAvatarFarbe());
    }

    /** Import-Modus: prüft die Angaben im Service und gibt sie weiter; bei einem Fehler bleibt das Formular offen. */
    private boolean importAngabenWeitergeben() {
        ProfilEingabe eingabe = new ProfilEingabe(name.getText(), abschluss.getValue(), zahl(aktuellesSemester), zahl(gesamtCp),
                zahl(regelstudienzeit), zahlOderNull(erreichteCp), zahl(erlaubteVersuche), gewaehlteLage(), nutzerName.getText());
        try {
            importPruefen.accept(eingabe);
        } catch (IllegalArgumentException fehler) {
            meldung.setText(fehler.getMessage());
            meldung.setTextFill(Color.RED);
            return false;
        }
        meldung.setText("");
        importBestaetigt.accept(eingabe);
        return true;
    }

    /** Liest die Auswahl der beiden Knöpfe als Semesterlage. */
    private Semesterlage gewaehlteLage() {
        return sommer.isSelected() ? Semesterlage.SOMMER : Semesterlage.WINTER;
    }

    /** Setzt alle Felder auf ihre Startwerte zurück, löscht die Meldung und schaltet auf "Neu". */
    private void zuruecksetzen() {
        setzeModus(null);
        winter.setSelected(true);
        name.clear();
        nutzerName.clear();
        abschluss.setValue(null);
        // Im Neu-Modus gibt es noch keine Module: nur der Hilfetext, keine Übersichtszeile.
        cpUebersicht.setText("");
        sichtbar(cpUebersicht, false);
        zahlSetzen(aktuellesSemester, 1);
        zahlSetzen(gesamtCp, 180);
        zahlSetzen(regelstudienzeit, 6);
        zahlSetzen(erreichteCp, 0);
        zahlSetzen(erlaubteVersuche, 4);
        hochschule.clear();
        angerechnet.clear();
        wunschNote.setValue(null);
        if (importBestaetigt == null) {
            beginnListeAufbauen(null);
        }
        meldung.setText("");
        zustand.merken(stand());
    }

    /** Legt fest, wie ein Abschluss in der Auswahlliste angezeigt wird. */
    private static class AbschlussAnzeige extends StringConverter<Abschluss> {
        @Override
        public String toString(Abschluss wert) {
            if (wert == null) {
                return "";
            }
            return switch (wert) {
                case BACHELOR -> "Bachelor";
                case MASTER -> "Master";
            };
        }

        @Override
        public Abschluss fromString(String text) {
            // Wird nur bei bearbeitbaren ComboBoxen gebraucht, unsere ist es nicht.
            return null;
        }
    }
}
