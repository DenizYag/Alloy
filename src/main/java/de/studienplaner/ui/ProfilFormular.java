package de.studienplaner.ui;

import de.studienplaner.service.FehlerText;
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
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.Node;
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
    // Das aktuelle Semester als Auswahl (gespeichert wird die Nummer); Liste und Technik wie beim Studienbeginn.
    private final ComboBox<Studienverlauf.Eintrag> semesterBox = new ComboBox<>();
    private MehrAuswahl semester;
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
    // Die Technik der Studienbeginn-Liste ("Ältere anzeigen"); nur mit persönlichen Angaben.
    private MehrAuswahl beginn;
    // Kopf mit Initialen-Kreis und Begrüßung (nur mit persönlichen Angaben, nicht im Import) und die Farbpunkte dazu.
    private final AvatarKreis kopfKreis = AvatarKreis.gross();
    private final AvatarFarbWahl farbWahl = new AvatarFarbWahl();
    private final Label kopfHallo = new Label();
    private final Label kopfSeit = new Label();
    private final Label kopfSchule = new Label();
    // Die Rückfrage vor dem Verschieben von Versuchen: wahr = Weiter (Tests setzen eine feste Antwort).
    private Predicate<LagenVerschiebung.Plan> lagenFrage = LagenDialog::bestaetigen;

    void lagenFrage(Predicate<LagenVerschiebung.Plan> frage) {
        this.lagenFrage = frage;
    }

    // Die Module hinter der kurzen Zeile "N Module passen nicht zur neuen Lage." (nur bei diesem Fehler an der Meldung installiert).

    // Breit = eigene Seite (Zahlenfelder in Reihen); sonst das schmale Feld rechts (alles untereinander).
    private final boolean breit;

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
        if (importBestaetigt != null) { // im Import bleibt der Name optional
            Formularbausteine.optional(nutzerName, "Nur für die Begrüßung im Menü.");
        } else { // im Profilformular ist er Pflicht (roter Rand, kein Text)
            nutzerName.setTooltip(TooltipFabrik.geteilt("Pflichtfeld. Der Name steht in der Begrüßung im Menü."));
        }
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
        zeilen.add(merken(KalenderFormular.feld("Dein Name", nutzerName)));
        zeilen.add(merken(KalenderFormular.feld("Studiengang", name)));
        if (mitDetails) {
            hochschuleEinrichten();
            zeilen.add(merken(feldMitHilfe(ProfilText.HOCHSCHULE, ProfilText.HOCHSCHULE_ERKLAERUNG, hochschule)));
        }
        zeilen.add(merken(KalenderFormular.feld("Abschluss", abschluss)));
        if (mitDetails) {
            studienbeginnEinrichten();
            zeilen.add(merken(paar(feldMitHilfe(ProfilText.STUDIENBEGINN, ProfilText.BEGINN_ERKLAERUNG, studienbeginn),
                    feldMitHilfe(ProfilText.ANGERECHNETE_FACHSEMESTER, ProfilText.ANGERECHNET_ERKLAERUNG, angerechnet))));
            zeilen.add(fachsemesterZeile);
            zeilen.add(hinweisZeile);
        }
        semesterEinrichten();
        alteSemesterZeile = paar(KalenderFormular.feld("Aktuelles Semester", semesterBox),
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
        nutzerName.setId("nutzer-name");
        winter.setId("erste-lage-winter");
        sommer.setId("erste-lage-sommer");
        abschluss.setId("abschluss");
        hochschule.setId("hochschule");
        studienbeginn.setId("studienbeginn");
        angerechnet.setId("angerechnete-fachsemester");
        wunschNote.setId("wunschnote");
        fachsemesterZeile.setId("fachsemester-zeile");
        hinweisZeile.setId("regelstudienzeit-hinweis");
        semesterBox.setId("aktuelles-semester");
        regelstudienzeit.setId("regelstudienzeit");
        alteSemesterZeile.setId("alte-semester");
        VBox raster = new VBox(8);
        raster.getChildren().addAll(zeilen);

        setSpacing(10);
        getChildren().add(formularUeberschrift);
        if (mitDetails) {
            getChildren().add(merken(kopfBauen()));
        }
        getChildren().addAll(raster, knopfBereich);
        // Speichern bleibt gesperrt, bis die Pflichtfelder da sind (Pflichtfelder).
        name.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        nutzerName.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        abschluss.valueProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        for (TextField zahlenFeld : List.of(gesamtCp, regelstudienzeit, erlaubteVersuche)) {
            zahlenFeld.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        }
        // Namen und Länge der Semester-Liste hängen an der Regelstudienzeit und an der Lage des 1. Fachsemesters; die Auswahl bleibt.
        regelstudienzeit.textProperty().addListener((eigenschaft, vorher, jetzt) -> semesterListeNeu());
        lageGruppe.selectedToggleProperty().addListener((eigenschaft, vorher, jetzt) -> semesterListeNeu());
        if (mitDetails) {
            // Die graue Fachsemester-Zeile und die Sichtbarkeit der alten Felder hängen an diesen Eingaben.
            for (TextField feld : List.of(regelstudienzeit, angerechnet)) {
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

    // Runde 9: Zeilen mit Person und Uni-Angaben (stehen in den Stammdaten); auf der Seite „Studiengang“ ausgeblendet
    private final List<Node> personZeilen = new ArrayList<>();

    private Node merken(Node zeile) {
        personZeilen.add(zeile);
        return zeile;
    }

    /**
     * Runde 9: die Seite „Studiengang“ (Bereich Studium): nur die Zahlen des Studiums (Semester, Lage, Regelstudienzeit, Gesamt-, erreichte
     * {LP}, Versuche, Wunschnote). Name, Hochschule, Abschluss und Studienbeginn pflegt man in den Stammdaten; sie gehen beim Speichern
     * unverändert mit. Ohne Studium sind die Zahlenfelder leer, „Speichern“ legt das Studium an.
     */
    void nurStudium(boolean angelegt) {
        personZeilen.forEach(z -> Formularbausteine.sichtbar(z, false));
        Formularbausteine.sichtbar(fachsemesterZeile, false);
        Formularbausteine.sichtbar(hinweisZeile, false);
        formularUeberschrift.setText("Studiengang");
        if (!angelegt) {
            for (TextField f : List.of(gesamtCp, regelstudienzeit)) {
                f.setText("");
            }
            speichernKnopf.knopf().setText("Studium anlegen");
        }
        zustand.merken(stand());
    }

    // ---------- Kopf: Initialen-Kreis und Begrüßung ----------

    /**
     * Oben im Formular: der Kreis, "Hallo, Name", "Studium seit …" und die Hochschule (die beiden Zeilen nur, wenn gesetzt) und die
     * Farbpunkte. Breit stehen die Punkte rechts neben dem Text, im schmalen Feld darunter. Der Kopf folgt den Eingaben sofort.
     */
    private Node kopfBauen() {
        kopfHallo.getStyleClass().add("profil-kopf-hallo");
        kopfSeit.getStyleClass().add("profil-kopf-zeile");
        kopfSchule.getStyleClass().add("profil-kopf-zeile");
        for (Label zeile : List.of(kopfHallo, kopfSeit, kopfSchule)) {
            zeile.setWrapText(true);
            zeile.setMinHeight(Region.USE_PREF_SIZE);
        }
        VBox texte = new VBox(2, kopfHallo, kopfSeit, kopfSchule);
        texte.setMinWidth(0);
        HBox.setHgrow(texte, Priority.ALWAYS);
        HBox zeile = new HBox(12, kopfKreis, texte);
        zeile.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        kopfKreis.setId("profil-kreis");
        farbWahl.setId("avatar-farbwahl");
        Node kopf;
        if (breit) {
            farbWahl.setMinWidth(Region.USE_PREF_SIZE);
            zeile.getChildren().add(farbWahl);
            kopf = zeile;
        } else {
            kopf = new VBox(8, zeile, farbWahl);
        }
        farbWahl.beiWahl(farbe -> kopfAktualisieren());
        nutzerName.textProperty().addListener((eigenschaft, vorher, jetzt) -> kopfAktualisieren());
        hochschule.textProperty().addListener((eigenschaft, vorher, jetzt) -> kopfAktualisieren());
        studienbeginn.valueProperty().addListener((eigenschaft, vorher, jetzt) -> kopfAktualisieren());
        kopfAktualisieren();
        return kopf;
    }

    private void kopfAktualisieren() {
        kopfKreis.setzen(nutzerName.getText(), farbWahl.gewaehlt());
        kopfHallo.setText(ProfilText.hallo(nutzerName.getText()));
        String seit = ProfilText.studiumSeit(beginnWert());
        kopfSeit.setText(seit);
        sichtbar(kopfSeit, !seit.isEmpty());
        String schule = hochschule.getText() == null ? "" : hochschule.getText().strip();
        kopfSchule.setText(schule);
        sichtbar(kopfSchule, !schule.isEmpty());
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
        beginn = new MehrAuswahl(studienbeginn, ProfilText.BEGINN_PLATZHALTER, (zusatz, mitgefuehrt) -> {
            Integer rsz = zahlLesen(regelstudienzeit);
            return Studienverlauf.beginnListe(rsz == null ? 6 : rsz, zusatz, heute(), mitgefuehrt).stream()
                    .filter(e -> e.art() != Studienverlauf.Art.PLATZHALTER).toList(); // der Platzhalter steht grau in der Box
        }, this::semesterAnzeigeAktualisieren);
        regelstudienzeit.textProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!studienbeginn.isShowing()) {
                beginnListeAufbauen(beginnWert());
            }
        });
    }

    /** Das Dropdown "Aktuelles Semester" (immer da, auch im Import); die Einträge liefert {@link Studienverlauf#semesterListe}. */
    private void semesterEinrichten() {
        semester = new MehrAuswahl(semesterBox, ProfilText.SEMESTER_PLATZHALTER, (zusatz, mitgefuehrt) -> {
            Integer rsz = zahlLesen(regelstudienzeit);
            return Studienverlauf.semesterListe(gewaehlteLage(), rsz == null ? 6 : rsz, zusatz, heute(), mitgefuehrt);
        }, () -> {
            FehlerZelle.setzen(semesterBox, false);
            freigabeAktualisieren();
            semesterAnzeigeAktualisieren();
        });
        semester.aufbauen("1");
    }

    /** Die Semester-Liste nach einer Änderung von Regelstudienzeit oder Lage neu: andere Namen und Länge, die Auswahl (Nummer) bleibt. */
    private void semesterListeNeu() {
        if (semester != null && !semesterBox.isShowing()) {
            semester.aufbauen(semester.wert());
            semesterAnzeigeAktualisieren();
        }
    }

    /** Das gewählte aktuelle Semester als Nummer; null, wenn nichts gewählt ist. */
    private Integer semesterNummer() {
        String wert = semester.wert();
        return wert == null ? null : Integer.valueOf(wert);
    }

    /** Wie {@code zahl} bei den Zahlenfeldern: Das Pflichtfeld muss gewählt sein. */
    private int semesterPflicht() {
        Integer nummer = semesterNummer();
        if (nummer == null) {
            throw new IllegalArgumentException("Bitte alle Pflichtfelder ausfüllen.");
        }
        return nummer;
    }

    /** Wählt das Semester (Nummer); liegt sie außerhalb der Liste, steht sie als eigener Eintrag darin. Wie ein Setzen des Zahlenfelds. */
    private void semesterSetzen(int nummer) {
        semester.aufbauen(String.valueOf(nummer));
        FehlerZelle.setzen(semesterBox, false);
        freigabeAktualisieren();
        semesterAnzeigeAktualisieren();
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

    /** Baut die Liste neu und wählt {@code waehle}; liegt er außerhalb der Liste, steht er als eigener Eintrag darin. */
    private void beginnListeAufbauen(String waehle) {
        beginn.aufbauen(waehle);
        semesterAnzeigeAktualisieren();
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
        Integer nummer = berechnet != null ? berechnet : semesterNummer();
        Integer rsz = zahlLesen(regelstudienzeit);
        Optional<String> hinweis = nummer == null || rsz == null ? Optional.empty()
                : Studienverlauf.hinweisRegelstudienzeit(nummer, rsz);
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
        semesterSetzen(e.aktuellesSemester());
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
                Pflichtfelder.Pflichtfeld.auswahl("ein aktuelles Semester", semesterNummer() != null),
                Pflichtfelder.Pflichtfeld.eingabe(Leistungseinheit.text("Gesamt-{LP}"), gesamtCp.getText()),
                Pflichtfelder.Pflichtfeld.eingabe("Regelstudienzeit", regelstudienzeit.getText()),
                Pflichtfelder.Pflichtfeld.eingabe("Erlaubte Versuche", erlaubteVersuche.getText()),
                Pflichtfelder.Pflichtfeld.auswahl("einen Abschluss", abschluss.getValue() != null));
    }

    private Runnable beiFreigabe = () -> { };

    /**
     * Im Profilformular (neu und bearbeiten) ist "Dein Name" Pflicht; im Import nicht. Der Grund steht NICHT als Text da: Das Feld bekommt den
     * roten Rand ({@link FehlerZelle}), der gesperrte Knopf nennt ihn im Tooltip.
     */
    private boolean nameFehlt() {
        return importBestaetigt == null && nutzerName.getText() != null && nutzerName.getText().isBlank();
    }

    /**
     * Was fehlt, in der Reihenfolge des Formulars (jeweils mit dem Feld und seinem Satz für die Sprechblase). Dieselbe Liste färbt die
     * Ränder, macht den Knopf grau und füllt die Blasen: Fehlerkonzept.
     */
    private List<Sprechblase.Ziel> fehler() {
        List<Sprechblase.Ziel> ziele = new ArrayList<>();
        if (nameFehlt()) {
            ziele.add(new Sprechblase.Ziel(nutzerName, FehlerText.PROFIL_NAME));
        }
        if (name.getText() == null || name.getText().isBlank()) {
            ziele.add(new Sprechblase.Ziel(name, FehlerText.PROFIL_STUDIENGANG));
        }
        if (abschluss.getValue() == null) {
            ziele.add(new Sprechblase.Ziel(abschluss, FehlerText.PROFIL_ABSCHLUSS));
        }
        if (semester != null && semesterNummer() == null) {
            ziele.add(new Sprechblase.Ziel(semesterBox, FehlerText.PROFIL_SEMESTER));
        }
        if (leer(regelstudienzeit)) {
            ziele.add(new Sprechblase.Ziel(regelstudienzeit, FehlerText.PROFIL_REGELSTUDIENZEIT));
        }
        if (leer(gesamtCp)) {
            ziele.add(new Sprechblase.Ziel(gesamtCp, FehlerText.profilGesamtpunkte()));
        }
        if (leer(erlaubteVersuche)) {
            ziele.add(new Sprechblase.Ziel(erlaubteVersuche, FehlerText.PROFIL_VERSUCHE));
        }
        return ziele;
    }

    private static boolean leer(TextField feld) {
        return feld.getText() == null || feld.getText().isBlank();
    }

    private void freigabeAktualisieren() {
        // der rote Rand steht immer, die Blase erst nach dem Klick
        FehlerKonzept.anwenden(List.of(nutzerName, name, abschluss, semesterBox, regelstudienzeit, gesamtCp, erlaubteVersuche), fehler(),
                speichernKnopf);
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
            return new ProfilEingabe(name.getText(), abschluss.getValue(), semesterPflicht(), zahl(gesamtCp),
                    zahl(regelstudienzeit), zahlOderNull(erreichteCp), zahl(erlaubteVersuche), gewaehlteLage(), nutzerName.getText());
        } catch (RuntimeException unlesbar) {
            return null;
        }
    }

    /** Alle Eingaben als ein Text: Grundlage für "Änderungen speichern?" (Ausgangszustand nach dem Laden). */
    private String stand() {
        return String.join("|", name.getText(), nutzerName.getText(), String.valueOf(abschluss.getValue()),
                String.valueOf(sommer.isSelected()), String.valueOf(semester.wert()), gesamtCp.getText(),
                regelstudienzeit.getText(), erreichteCp.getText(), erlaubteVersuche.getText(), hochschule.getText(),
                String.valueOf(beginnWert()), angerechnet.getText(), String.valueOf(wunschNote.getValue()),
                String.valueOf(farbWahl.gewaehlt()));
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
        zahlSetzen(gesamtCp, profil.getGesamtCp());
        zahlSetzen(regelstudienzeit, profil.getRegelstudienzeit());
        zahlSetzen(erreichteCp, profil.getErreichteCp());
        zahlSetzen(erlaubteVersuche, profil.getErlaubteVersuche());
        // Den gespeicherten Wert auswählen; die ToggleGroup wählt den anderen Knopf ab.
        (profil.getErsteSemesterLage() == Semesterlage.SOMMER ? sommer : winter).setSelected(true);
        semesterSetzen(profil.getAktuellesSemester()); // nach Regelstudienzeit und Lage: davon hängen Länge und Namen der Liste ab
        hochschule.setText(profil.getHochschule() == null ? "" : profil.getHochschule());
        angerechnet.setText(profil.getAngerechneteFachsemester() == null ? "" : String.valueOf(profil.getAngerechneteFachsemester()));
        beginnListeAufbauen(profil.getStudienbeginn());
        farbWahl.setzen(profil.getAvatarFarbe());
        kopfAktualisieren();
        wunschNote.setValue(wunschNote.getItems().stream()
                .filter(stufe -> profil.getWunschNote() != null && stufe.compareTo(profil.getWunschNote()) == 0)
                .findFirst().orElse(null));
        // Zahlen aus dem StatistikService (readOnly-Transaktion); das Formular rechnet nichts.
        Statistik statistik = statistikService.statistikVon(profil.getId());
        cpUebersichtZeigen(cpUebersicht, statistik.modulCp(), statistik.erreichteCp(), statistik.gesamtCp());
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
            // Der Service hat das Löschen verweigert: Blase am Knopf, Formular bleibt offen.
            FehlerKonzept.amKnopf(fehler.getMessage(), knopfBereich);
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
        if (importBestaetigt != null) { // der Import: Der Fuß des Ablaufs ist grau, solange etwas fehlt; hier gilt dasselbe, falls es doch ankommt
            freigabeAktualisieren();
            if (FehlerKonzept.zeigen(fehler(), speichernKnopf)) {
                return false;
            }
            return importAngabenWeitergeben();
        }
        List<Sprechblase.Ziel> mangel = fehler();
        if (!mangel.isEmpty()) { // Blase an jedem fehlerhaften Feld, Fokus ins erste; auch beim Automatisch-Speichern, dann ohne rote Meldung
            freigabeAktualisieren();
            FehlerKonzept.klickMerken(mangel, speichernKnopf); // der Klick: Ränder an allen Feldern mit Fehler (beim Verlassen nichts)
            Sprechblase.zeigen(mangel, speichernKnopf);
            AutoSpeichern.fehlerStumm();
            return false;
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
                    FehlerKonzept.amKnopf(plan.detail() == null || plan.detail().isBlank() ? plan.fehler()
                            : plan.fehler() + "\n" + plan.detail(), speichernKnopf);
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
            // Erst die Meldung, dann der Rückruf: Der Besitzer wechselt dabei die Seite (Menü) und darf sie durch eine genauere ersetzen.
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, ProfilText.GESPEICHERT);
            // Das vom Service zurückgegebene Objekt ist der aktuelle Stand aus der Datenbank.
            gespeichert.accept(profil);
            if (!datumWeg.isEmpty()) {
                Statusband.zeigen(MeldungBox.Typ.HINWEIS, LagenText.terminNeuEintragen(datumWeg)); // nach "Profil gespeichert"
            }
            return true;
        } catch (IllegalArgumentException fehler) {
            // Der Service hat die Eingabe abgelehnt: Blase am Knopf, Felder stehen lassen.
            FehlerKonzept.amKnopf(fehler.getMessage(), speichernKnopf);
            return false;
        }
    }

    /**
     * Alle Angaben für Anlegen und Ändern. Mit erreichtem Studienbeginn gelten das berechnete Fachsemester und die Lage dazu
     * (die alten Felder sind dann ausgeblendet); die Farbe des Kreises kommt aus der Auswahl oben.
     */
    private ProfilEingabe alleAngaben() {
        String beginn = beginnWert();
        Integer berechnet = beginn == null ? null : Studienverlauf.fachsemester(beginn, zahlLesen(angerechnet), heute());
        int aktuell = berechnet != null ? berechnet : semesterPflicht();
        Semesterlage lage = berechnet != null ? Studienverlauf.lageErstesSemester(berechnet, heute()) : gewaehlteLage();
        String schule = hochschule.getText();
        return new ProfilEingabe(name.getText(), abschluss.getValue(), aktuell, zahl(gesamtCp), zahl(regelstudienzeit),
                zahlOderNull(erreichteCp), zahl(erlaubteVersuche), lage, nutzerName.getText(),
                schule == null || schule.isBlank() ? null : schule, beginn, zahlLesen(angerechnet), wunschNote.getValue(),
                farbWahl.gewaehlt(), importBestaetigt == null);
    }

    /** Import-Modus: prüft die Angaben im Service und gibt sie weiter; bei einem Fehler bleibt das Formular offen. */
    private boolean importAngabenWeitergeben() {
        ProfilEingabe eingabe = new ProfilEingabe(name.getText(), abschluss.getValue(), semesterPflicht(), zahl(gesamtCp),
                zahl(regelstudienzeit), zahlOderNull(erreichteCp), zahl(erlaubteVersuche), gewaehlteLage(), nutzerName.getText());
        try {
            importPruefen.accept(eingabe);
        } catch (IllegalArgumentException fehler) {
            FehlerKonzept.amKnopf(fehler.getMessage(), speichernKnopf); // im Import ohne eigenen Knopf: Statusband
            return false;
        }
        importBestaetigt.accept(eingabe);
        return true;
    }

    /** Liest die Auswahl der beiden Knöpfe als Semesterlage. */
    private Semesterlage gewaehlteLage() {
        return sommer.isSelected() ? Semesterlage.SOMMER : Semesterlage.WINTER;
    }

    /** Setzt alle Felder auf ihre Startwerte zurück, löscht die Meldung und schaltet auf "Neu". */
    private void zuruecksetzen() {
        Sprechblase.schliessen();
        setzeModus(null);
        winter.setSelected(true);
        name.clear();
        nutzerName.clear();
        abschluss.setValue(null);
        // Im Neu-Modus gibt es noch keine Module: nur der Hilfetext, keine Übersichtszeile.
        cpUebersicht.setText("");
        sichtbar(cpUebersicht, false);
        zahlSetzen(gesamtCp, 180);
        zahlSetzen(regelstudienzeit, 6);
        semesterSetzen(1);
        zahlSetzen(erreichteCp, 0);
        zahlSetzen(erlaubteVersuche, 4);
        hochschule.clear();
        angerechnet.clear();
        wunschNote.setValue(null);
        farbWahl.setzen(null);
        if (importBestaetigt == null) {
            beginnListeAufbauen(null);
            kopfAktualisieren();
        }
        zustand.merken(stand());
    }

    /** Legt fest, wie ein Abschluss in der Auswahlliste angezeigt wird. */
    static class AbschlussAnzeige extends StringConverter<Abschluss> {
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
