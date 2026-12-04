package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.FensterText;
import de.studienplaner.service.AnsichtText;
import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.Stammdaten;
import de.studienplaner.service.StammdatenFelder;
import de.studienplaner.service.StammdatenFelder.Abschnitt;
import de.studienplaner.service.StammdatenFelder.Feld;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.Studienverlauf;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reiter „Stammdaten“ der Einstellungen: alles, was der Nutzer als Person angibt. Runde 9 (6b): nach Bereichen geordnet
 * ({@link StammdatenFelder}, eine Stelle), links die Abschnitte (Person, Studium, Arbeit, Finanzen, Körper; nur die sichtbaren Bereiche),
 * rechts genau EIN Abschnitt, ohne Scrollen. Die Uni-Angaben (Bezeichnung, Abschluss, Hochschule, Studienbeginn, angerechnete
 * Fachsemester) und der Name stehen weiter im Datensatz des Studiengangs. Ausgeblendete Felder behalten ihre Werte. Wie alle Einstellungen
 * speichert der Reiter sofort nach kurzer Ruhe (600 ms); bei einem Fehler bleibt „Speichern“ grau und der Klick nennt den Grund.
 */
final class StammdatenAnsicht extends HBox {

    static final String JA = Sprache.t("ja", "yes");
    static final String NEIN = Sprache.t("nein", "no");

    private final LebenService leben;
    private final StudiengangService studiengaenge;
    private final Long profilId;
    // Person und Studium (Datensatz Studiengang)
    final TextField nutzerName = textFeld(Sprache.t("Pflicht", "Required"));
    final TextField bezeichnung = textFeld(Sprache.t("z. B. Informatik", "e.g. Computer Science"));
    final ComboBox<Abschluss> abschluss = auswahl(Abschluss.values());
    final TextField hochschule = textFeld(Sprache.t("z. B. Universität Hamburg", "e.g. University of Hamburg"));
    final ComboBox<Studienverlauf.Eintrag> studienbeginn = new ComboBox<>();
    final TextField angerechnet = zahlFeld("0");
    // Runde 10 (Prüfung 22.11.): die Zahlen des Studiums (vorher Seite „Studiengang“); mit Gesamt-Punkten und Regelstudienzeit ist es angelegt
    final TextField gesamtLp = zahlFeld(Sprache.t("z. B. 180", "e.g. 180"));
    final TextField regelstudienzeit = zahlFeld(Sprache.t("z. B. 6", "e.g. 6"));
    final TextField startLp = zahlFeld("0");
    final TextField versuche = zahlFeld("4");
    // Stammdaten (DATEN_STAMM_…)
    final DatePicker geburtsdatum = new DatePicker();
    final TextField groesse = zahlFeld(Sprache.t("z. B. 178", "e.g. 178"));
    final ComboBox<LebenRechnung.Geschlecht> geschlecht = auswahl(LebenRechnung.Geschlecht.values());
    final ComboBox<Stammdaten.Familienstand> familienstand = auswahl(Stammdaten.Familienstand.values());
    final TextField kinder = zahlFeld("0");
    final ComboBox<Integer> steuerklasse = auswahl(new Integer[] {1, 2, 3, 4, 5, 6});
    final ComboBox<String> kirchensteuer = auswahl(new String[] {JA, NEIN});
    final ComboBox<Stammdaten.Bundesland> bundesland = auswahl(Stammdaten.Bundesland.values());
    final ComboBox<Stammdaten.Krankenversicherung> kv = auswahl(Stammdaten.Krankenversicherung.values());
    /** Runde 10 (4.7): gängige Kassen zur Auswahl ({@code KassenWerte}), fehlt eine, tippt man den Namen ein. */
    final ComboBox<String> kasse = new ComboBox<>();
    final TextField zusatzbeitrag = zahlFeld(Sprache.t("z. B. 2,9", "e.g. 2.9"));
    final TextField pkvBeitrag = zahlFeld(Sprache.t("nur privat", "private only"));
    final ComboBox<String> rentenpflicht = auswahl(new String[] {JA, NEIN});
    final ComboBox<Stammdaten.Studium> studium = auswahl(Stammdaten.Studium.values());
    final ComboBox<Stammdaten.Studienart> studienart = auswahl(Stammdaten.Studienart.values());
    final ComboBox<Stammdaten.Beschaeftigung> beschaeftigung = auswahl(Stammdaten.Beschaeftigung.values());
    final TextField brutto = zahlFeld(Sprache.t("z. B. 12.000,00", "e.g. 12,000.00"));
    // Runde 10 (4.5, 4.6, 4.8, 4.9): Felder, die etwas speisen
    final TextField bafoeg = zahlFeld(Sprache.t("€ im Monat", "€ per month"));
    final DatePicker bafoegBis = new DatePicker();
    final TextField bafoegDarlehen = zahlFeld("50");
    final TextField bafoegHoechstdauer = zahlFeld(Sprache.t("Regelstudienzeit", "Standard period"));
    final ComboBox<Stammdaten.Wohnsituation> wohnsituation = auswahl(Stammdaten.Wohnsituation.values());
    final TextField notgroschen = zahlFeld("3");
    final ComboBox<String> kindergeld = auswahl(new String[] {JA, NEIN});
    final TextField unterhalt = zahlFeld(Sprache.t("€ im Monat", "€ per month"));
    final TextField zielgewicht = zahlFeld("kg");
    final TextField schlafziel = zahlFeld("8");
    final ComboBox<Stammdaten.Ernaehrung> ernaehrung = auswahl(Stammdaten.Ernaehrung.values());
    final TextField unvertraeglich = textFeld(Sprache.t("z. B. Laktose", "e.g. lactose"));
    private final VBox warnungen = new VBox(4);
    final TextField wohnort = textFeld(Sprache.t("z. B. Hamburg", "e.g. Hamburg"));
    final TextField kmUni = zahlFeld(Sprache.t("einfache Strecke", "one way"));
    final TextField uniTage = zahlFeld(Sprache.t("0 bis 7", "0 to 7"));
    final TextField kmArbeit = zahlFeld(Sprache.t("einfache Strecke", "one way"));
    final TextField arbeitsTage = zahlFeld(Sprache.t("0 bis 7", "0 to 7"));
    final TextField homeoffice = zahlFeld(Sprache.t("0 bis 7", "0 to 7"));
    final ComboBox<Stammdaten.Verkehrsmittel> verkehrsmittel = auswahl(Stammdaten.Verkehrsmittel.values());
    final TextField semesterbeitrag = zahlFeld(Sprache.t("z. B. 330,00", "e.g. 330.00"));
    // Runde 9 (F1): Brutto aus den Job-Profilen oder von Hand; einbehaltene Lohnsteuer (Lohnsteuerbescheinigung)
    final TextField lohnsteuer = zahlFeld(Sprache.t("aus der Lohnsteuerbescheinigung", "from the annual tax statement"));
    private final Label bruttoHerkunft = Formularbausteine.grauerText("");
    final javafx.scene.control.Hyperlink zurArbeit = new javafx.scene.control.Hyperlink(AnsichtText.ZUR_SEITE_ARBEIT);
    final Button wiederBerechnen = new Button(AnsichtText.WIEDER_BERECHNEN);
    private final HBox herkunft = new HBox(8, bruttoHerkunft, zurArbeit, wiederBerechnen);
    private final Button konten = new Button(AnsichtText.KONTEN_UND_IBAN_TEIL);
    private boolean bruttoVonHand;
    private Double bruttoBerechnet;
    private Runnable arbeitOeffnen;
    // Runde 10 (Prüfung 26.11.): nach dem Speichern bekommt das Hauptfenster das Profil (Studium angelegt öffnet die Seiten von Studium)
    private java.util.function.Consumer<Studiengang> gespeichert = p -> { };

    private final Formularbausteine.GrundKnopf speichern;
    private final StackPane seite = new StackPane();
    private final Map<Abschnitt, Node> seiten = new EnumMap<>(Abschnitt.class);
    private final Map<Abschnitt, ToggleButton> knoepfe = new EnumMap<>(Abschnitt.class);
    private String ausgang;

    StammdatenAnsicht(LebenService leben, Long profilId) {
        this(leben, null, profilId);
    }

    /** @param studiengaenge Name und Uni-Angaben (null in schmalen Tests: dann fehlen diese Felder) */
    StammdatenAnsicht(LebenService leben, StudiengangService studiengaenge, Long profilId) {
        super(16);
        this.leben = leben;
        this.studiengaenge = studiengaenge;
        this.profilId = profilId;
        setPadding(new Insets(4, 0, 0, 0));
        KalenderFormular.datumFeldEinrichten(geburtsdatum);
        KalenderFormular.datumFeldEinrichten(bafoegBis);
        for (Region r : List.<Region>of(geburtsdatum, bafoegBis)) {
            Formularbausteine.feldBreite(r, Formularbausteine.Feldbreite.MITTEL);
        }
        kasse.setEditable(true);
        kasse.getItems().setAll(de.studienplaner.service.KassenWerte.namen(leben.heute().getYear()));
        Formularbausteine.feldBreite(kasse, Formularbausteine.Feldbreite.LANG);
        // eine gewählte Kasse schlägt ihren Zusatzbeitrag vor; eine eingetippte bekommt den Durchschnitt als Vorschlag
        kasse.valueProperty().addListener((o, a, n) -> {
            if (laedt) {
                return;
            }
            de.studienplaner.service.KassenWerte.zusatzbeitrag(n, leben.heute().getYear())
                    .ifPresent(z -> zusatzbeitrag.setText(LebenRechnung.zahl(z, 2)));
        });
        zusatzbeitrag.setPromptText(LebenRechnung.zahl(de.studienplaner.service.KassenWerte.durchschnitt(leben.heute().getYear()), 1) + Sprache.t(" (Schnitt)", " (average)"));
        kv.valueProperty().addListener((o, a, n) -> versicherungZeigen());
        Formularbausteine.geldFeld(unterhalt);
        Formularbausteine.geldFeld(bafoeg);
        geschlecht.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(LebenRechnung.Geschlecht g) {
                return g == null ? "" : g.text();
            }

            @Override
            public LebenRechnung.Geschlecht fromString(String t) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(geschlecht, Sprache.t("nicht angegeben", "not specified"));
        abschluss.setConverter(new ProfilFormular.AbschlussAnzeige());
        studienbeginn.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Studienverlauf.Eintrag e) {
                return e == null ? "" : e.text();
            }

            @Override
            public Studienverlauf.Eintrag fromString(String t) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(studienbeginn, Sprache.t("nicht angegeben", "not specified"));
        for (TextField f : List.of(brutto, pkvBeitrag, semesterbeitrag, lohnsteuer)) {
            Formularbausteine.geldFeld(f);
        }
        Formularbausteine.feldBreite(lohnsteuer, Formularbausteine.Feldbreite.MITTEL); // der Hinweis passt sonst nicht hinein
        Button knopf = new Button(FensterText.SPEICHERN);
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> speichern());
        speichern = new Formularbausteine.GrundKnopf(knopf);
        wiederBerechnen.setOnAction(e -> {
            bruttoVonHand = false;
            brutto.setText(geld(bruttoBerechnet));
            bruttoHerkunftZeigen();
            pruefen();
        });
        zurArbeit.setOnAction(e -> {
            if (arbeitOeffnen != null) {
                arbeitOeffnen.run();
            }
        });
        brutto.textProperty().addListener((o, a, n) -> {
            if (!laedt && !bruttoVonHand && !n.equals(geld(bruttoBerechnet))) {
                bruttoVonHand = true; // überschrieben
                bruttoHerkunftZeigen();
            }
        });
        herkunft.setAlignment(Pos.CENTER_LEFT);
        konten.setOnAction(e -> KontenFenster.zeigen(getScene() == null ? null : getScene().getWindow(), leben, profilId, () -> { }));

        // links: die sichtbaren Abschnitte; rechts: einer davon
        ToggleGroup gruppe = new ToggleGroup();
        VBox liste = new VBox(4);
        for (Abschnitt a : StammdatenFelder.sichtbar(AppBereiche.aus())) {
            ToggleButton k = new ToggleButton(a.titel());
            k.getStyleClass().add("stammdaten-abschnitt");
            k.setMaxWidth(Double.MAX_VALUE);
            k.setToggleGroup(gruppe);
            k.setOnAction(e -> zeigen(a));
            knoepfe.put(a, k);
            liste.getChildren().add(k);
            seiten.put(a, abschnitt(a));
        }
        Label schutz = Formularbausteine.grauerText(Sprache.t("Bleibt nur auf diesem Rechner.", "Stays on this computer only."));
        javafx.scene.control.Tooltip.install(schutz, TooltipFabrik.neu(Sprache.t("Keine Steuer-ID, keine ganze IBAN, keine Sozialversicherungsnummer.",
                "No tax ID, no full IBAN, no social security number.")));
        VBox links = new VBox(12, liste, schutz, speichern, warnungen);
        links.setMinWidth(170);
        links.setPrefWidth(170);
        HBox.setHgrow(seite, Priority.ALWAYS);
        seite.setAlignment(Pos.TOP_LEFT);
        getChildren().addAll(links, seite);
        for (TextField f : List.of(gesamtLp, regelstudienzeit, startLp, versuche)) {
            f.textProperty().addListener((o, a, b) -> pruefen());
        }
        for (TextField f : List.of(nutzerName, bezeichnung, hochschule, angerechnet, groesse, kinder, zusatzbeitrag, pkvBeitrag, brutto, wohnort,
                kmUni, uniTage, kmArbeit, arbeitsTage, homeoffice, semesterbeitrag, lohnsteuer, bafoeg, bafoegDarlehen, bafoegHoechstdauer,
                notgroschen, unterhalt, zielgewicht, schlafziel, unvertraeglich)) {
            f.textProperty().addListener((o, a, b) -> pruefen());
        }
        for (ComboBox<?> c : List.of(abschluss, studienbeginn, geschlecht, familienstand, steuerklasse, kirchensteuer, bundesland, kv, rentenpflicht,
                studium, studienart, beschaeftigung, verkehrsmittel, kasse, wohnsituation, kindergeld, ernaehrung)) {
            c.valueProperty().addListener((o, a, b) -> pruefen());
        }
        geburtsdatum.valueProperty().addListener((o, a, b) -> pruefen());
        bafoegBis.valueProperty().addListener((o, a, b) -> pruefen());
        laden();
        zeigen(knoepfe.keySet().iterator().next());
    }

    /** Zeigt einen Abschnitt (der Knopf links ist gewählt). */
    void zeigen(Abschnitt a) {
        Node n = seiten.get(a);
        if (n == null) {
            return;
        }
        knoepfe.get(a).setSelected(true);
        seite.getChildren().setAll(n);
    }

    /** Ein Abschnitt als Raster; mehr als acht Zeilen stehen in zwei Spalten nebeneinander (nie Scrollen). */
    private Node abschnitt(Abschnitt a) {
        List<Node[]> zeilen = new ArrayList<>();
        for (Feld f : StammdatenFelder.felder(a)) {
            Node[] z = zeile(f);
            if (z != null) {
                zeilen.add(z);
            }
        }
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(8);
        boolean zweiSpalten = zeilen.size() > 8;
        int proSpalte = zweiSpalten ? (zeilen.size() + 1) / 2 : Math.max(1, zeilen.size());
        for (int spalte = 0; spalte < (zweiSpalten ? 2 : 1); spalte++) {
            ColumnConstraints titel = new ColumnConstraints();
            titel.setMinWidth(170);
            titel.setPrefWidth(170);
            ColumnConstraints feld = new ColumnConstraints();
            feld.setMinWidth(180); // Runde 10 (4.4): die Feldspalte wächst nicht, jedes Feld hat seine Breite (feld-kurz/-mittel/-lang)
            g.getColumnConstraints().addAll(titel, feld);
        }
        for (int i = 0; i < zeilen.size(); i++) {
            int spalte = i / proSpalte * 2;
            g.add(zeilen.get(i)[0], spalte, i % proSpalte);
            g.add(zeilen.get(i)[1], spalte + 1, i % proSpalte);
        }
        VBox box = new VBox(12, Formularbausteine.abschnittskopf(a.titel()), g);
        box.setPadding(new Insets(0, 4, 0, 0));
        return box;
    }

    /** Titel und Feld einer Zeile; null, wenn das Feld hier fehlt (ohne StudiengangService die Uni-Angaben). */
    private Node[] zeile(Feld f) {
        return switch (f) {
            case NAME -> studiengaenge == null ? null : paar(Sprache.t("Dein Name", "Your name"), nutzerName,
                    Sprache.t("Steht oben rechts und im Menü.", "Shown at the top right and in the menu."));
            case GEBURTSDATUM -> paar(Sprache.t("Geburtsdatum", "Date of birth"), geburtsdatum,
                    Sprache.t("Für das Alter (Körper, Steuern).", "For your age (body, taxes)."));
            case STUDIENGANG -> studiengaenge == null ? null : paar(Sprache.t("Studiengang", "Degree program"), bezeichnung, null);
            case ABSCHLUSS -> studiengaenge == null ? null : paar(Sprache.t("Abschluss", "Degree"), abschluss, null);
            case HOCHSCHULE -> studiengaenge == null ? null : paar(Sprache.t("Hochschule", "University"), hochschule, null);
            case STUDIENBEGINN -> studiengaenge == null ? null : paar(Sprache.t("Studienbeginn", "Start of studies"), studienbeginn,
                    Sprache.t("Daraus rechnet die App das Fachsemester.", "The app calculates your subject semester from it."));
            case ANGERECHNETE_FACHSEMESTER -> studiengaenge == null ? null : paar(Sprache.t("Angerechnete Fachsemester", "Credited semesters"), angerechnet, null);
            case GESAMT_LP -> studiengaenge == null ? null : paar(de.studienplaner.service.Leistungseinheit.text(Sprache.t("Gesamt-{LP}", "Total {LP}")), gesamtLp,
                    Sprache.t("Steht im Modulhandbuch deines Studiengangs. Mit Gesamt-Punkten und Regelstudienzeit ist dein Studium angelegt.",
                            "Found in your program's module handbook. With total points and standard period of study your studies are set up."));
            case REGELSTUDIENZEIT -> studiengaenge == null ? null : paar(Sprache.t("Regelstudienzeit (Semester)", "Standard period of study (semesters)"), regelstudienzeit, null);
            case START_LP -> studiengaenge == null ? null : paar(de.studienplaner.service.Leistungseinheit.text(Sprache.t("Schon erreichte {LP}", "{LP} already earned")), startLp,
                    Sprache.t("Punkte, die du vor der App schon hattest (ohne eingetragene Module).", "Points you already had before the app (without entered modules)."));
            case VERSUCHE -> studiengaenge == null ? null : paar(Sprache.t("Prüfungsversuche je Modul", "Exam attempts per module"), versuche,
                    Sprache.t("Jedes neue Modul übernimmt diesen Wert.", "Every new module takes this value."));
            case STUDIUM -> paar(Sprache.t("Studium", "Studies"), studium, null);
            case STUDIENART -> paar(Sprache.t("Erst- oder Zweitstudium", "First or second degree"), studienart,
                    Sprache.t("Zweitstudium: nach einer Ausbildung oder einem Abschluss.", "Second degree: after vocational training or a degree."));
            case KM_UNI -> paar(Sprache.t("Weg zur Uni (km)", "Distance to university (km)"), kmUni, Sprache.t("Einfache Strecke.", "One way."));
            case UNI_TAGE -> paar(Sprache.t("Uni-Tage je Woche", "University days per week"), uniTage, null);
            case SEMESTERBEITRAG -> paar(Sprache.t("Semesterbeitrag (€)", "Semester fee (€)"), semesterbeitrag, Sprache.t("Je Semester.", "Per semester."));
            case BAFOEG -> paar(Sprache.t("BAföG (€ je Monat)", "BAföG (€ per month)"), bafoeg,
                    Sprache.t("Zählt bei Finanzen als Einnahme, wenn es nicht schon im Kontoauszug steht.", "Counts as income in Finances if it is not already in the bank statement."));
            case BAFOEG_BIS -> paar(Sprache.t("Bewilligt bis", "Approved until"), bafoegBis,
                    Sprache.t("Zwei Monate vorher erinnert die App an den Folgeantrag.", "The app reminds you of the follow-up application two months before."));
            case BAFOEG_DARLEHEN -> paar(Sprache.t("Davon Darlehen (%)", "Of which loan (%)"), bafoegDarlehen,
                    Sprache.t("Meist die Hälfte. Zurückzuzahlen sind höchstens 10.010 €.", "Usually half. At most 10,010 € has to be repaid."));
            case BAFOEG_HOECHSTDAUER -> paar(Sprache.t("Förderungshöchstdauer", "Maximum funding period"), bafoegHoechstdauer,
                    Sprache.t("In Semestern; meist die Regelstudienzeit.", "In semesters; usually the standard period of study."));
            case WOHNSITUATION -> paar(Sprache.t("Wohnsituation", "Living situation"), wohnsituation,
                    Sprache.t("Bei den Eltern ist die BAföG-Wohnpauschale kleiner.", "When living with your parents the BAföG housing allowance is smaller."));
            case NOTGROSCHEN -> paar(Sprache.t("Notgroschen (Monate)", "Emergency fund (months)"), notgroschen,
                    Sprache.t("So viele Monatsausgaben als Rücklage (Vermögensaufbau).", "This many months of expenses as a reserve (wealth building)."));
            case KINDERGELD -> paar(Sprache.t("Kindergeld", "Child benefit"), kindergeld,
                    Sprache.t("Zählt als Einnahme, wenn es nicht im Kontoauszug steht; endet mit 25.", "Counts as income if it is not in the bank statement; ends at 25."));
            case UNTERHALT -> paar(Sprache.t("Unterhalt der Eltern (€ je Monat)", "Support from parents (€ per month)"), unterhalt,
                    Sprache.t("Nur, wenn er nicht überwiesen wird.", "Only if it is not transferred."));
            case ZIELGEWICHT -> paar(Sprache.t("Zielgewicht (kg)", "Target weight (kg)"), zielgewicht,
                    Sprache.t("Linie im Gewicht-Diagramm.", "Line in the weight chart."));
            case SCHLAFZIEL -> paar(Sprache.t("Schlafziel (Stunden)", "Sleep goal (hours)"), schlafziel,
                    Sprache.t("Daraus rechnet die Seite Schlaf die Schlafschuld.", "The Sleep page calculates your sleep debt from it."));
            case ERNAEHRUNG -> paar(Sprache.t("Ernährung", "Diet"), ernaehrung, Sprache.t("Steht auf der Seite Ernährung.", "Shown on the Nutrition page."));
            case UNVERTRAEGLICH -> paar(Sprache.t("Unverträglichkeiten", "Intolerances"), unvertraeglich,
                    Sprache.t("Bleibt nur auf diesem Rechner.", "Stays on this computer only."));
            case BESCHAEFTIGUNG -> paar(Sprache.t("Job", "Job"), beschaeftigung, null);
            case STEUERKLASSE -> paar(Sprache.t("Steuerklasse", "Tax class"), steuerklasse, Sprache.t("Steht auf der Lohnabrechnung.", "Shown on your payslip."));
            case KIRCHENSTEUER -> paar(Sprache.t("Kirchensteuer", "Church tax"), kirchensteuer,
                    Sprache.t("8 % in Bayern und Baden-Württemberg, sonst 9 %.", "8 % in Bavaria and Baden-Württemberg, otherwise 9 %."));
            case BUNDESLAND -> paar(Sprache.t("Bundesland", "Federal state"), bundesland, null);
            case KV -> paar(Sprache.t("Krankenversicherung", "Health insurance"), kv, null);
            case KASSE -> paar(Sprache.t("Kasse", "Insurer"), kasse, null);
            case ZUSATZBEITRAG -> paar(Sprache.t("Zusatzbeitrag (%)", "Additional contribution (%)"), zusatzbeitrag,
                    Sprache.t("Steht auf der Seite deiner Kasse.", "Shown on your insurer's website."));
            case PKV_BEITRAG -> paar(Sprache.t("Privat: Beitrag (€/Monat)", "Private: contribution (€/month)"), pkvBeitrag, null);
            case RENTENPFLICHT -> paar(Sprache.t("Rentenversicherungspflicht", "Pension insurance obligation"), rentenpflicht,
                    Sprache.t("Werkstudenten: ja; Minijob: meist ja (Befreiung möglich).", "Working students: yes; minijob: usually yes (exemption possible)."));
            case KM_ARBEIT -> paar(Sprache.t("Weg zur Arbeit (km)", "Distance to work (km)"), kmArbeit, Sprache.t("Einfache Strecke.", "One way."));
            case ARBEITS_TAGE -> paar(Sprache.t("Arbeitstage je Woche", "Work days per week"), arbeitsTage, null);
            case HOMEOFFICE_TAGE -> paar(Sprache.t("Davon Homeoffice", "Of which home office"), homeoffice,
                    Sprache.t("6 € je Tag (Seite Steuern).", "6 € per day (Taxes page)."));
            case VERKEHRSMITTEL -> paar(Sprache.t("Verkehrsmittel", "Mode of transport"), verkehrsmittel, null);
            case BRUTTO_JAHR -> paar(Sprache.t("Brutto im Jahr (€)", "Gross per year (€)"), new VBox(2, brutto, herkunft),
                    Sprache.t("Für Netto (Seite Arbeit) und Steuern. Ohne eigene Zahl aus den Job-Profilen.",
                            "For net pay (Work page) and taxes. Without your own figure, taken from the job profiles."));
            case LOHNSTEUER_EINBEHALTEN -> paar(Sprache.t("Einbehaltene Lohnsteuer (€)", "Income tax withheld (€)"), lohnsteuer,
                    Sprache.t("Steht auf der Lohnsteuerbescheinigung. Dann ist die Erstattung genauer.", "Shown on the annual tax statement. Then the refund is more exact."));
            case FAMILIENSTAND -> paar(Sprache.t("Familienstand", "Marital status"), familienstand,
                    Sprache.t("Verheiratet: doppelte Pauschbeträge, Splitting.", "Married: double allowances, joint assessment."));
            case KINDER -> paar(Sprache.t("Kinder", "Children"), kinder, null);
            case WOHNORT -> paar(Sprache.t("Wohnort", "Place of residence"), wohnort, null);
            case KONTEN -> paar(Sprache.t("Konten", "Accounts"), konten,
                    Sprache.t("Erste und letzte 4 Zeichen der IBAN deiner Konten: so erkennt die App Umbuchungen.",
                            "First and last 4 characters of the IBAN of your accounts: this is how the app recognises transfers."));
            case GROESSE -> paar(Sprache.t("Größe (cm)", "Height (cm)"), groesse,
                    Sprache.t("Dieselbe Angabe wie bei Lifestyle › Körper.", "The same value as in Lifestyle › Body."));
            case GESCHLECHT -> paar(Sprache.t("Geschlecht", "Gender"), geschlecht,
                    Sprache.t("Dieselbe Angabe wie bei Lifestyle › Körper.", "The same value as in Lifestyle › Body."));
        };
    }

    private static Node[] paar(String titel, Node feld, String tipp) {
        Label l = Formularbausteine.beschriftung(titel);
        return new Node[] {tipp == null ? l : Formularbausteine.erklaert(l, tipp), feld};
    }

    private static TextField zahlFeld(String hinweis) {
        TextField f = new TextField();
        f.setPromptText(hinweis);
        Formularbausteine.feldBreite(f, Formularbausteine.Feldbreite.KURZ);
        return f;
    }

    private static TextField textFeld(String hinweis) {
        TextField f = new TextField();
        f.setPromptText(hinweis);
        Formularbausteine.feldBreite(f, Formularbausteine.Feldbreite.LANG);
        return f;
    }

    private static <T> ComboBox<T> auswahl(T[] werte) {
        ComboBox<T> c = new ComboBox<>(FXCollections.observableArrayList(werte));
        Formularbausteine.platzhalterAuswahl(c, Sprache.t("nicht angegeben", "not specified"));
        Formularbausteine.feldBreite(c, Formularbausteine.Feldbreite.MITTEL);
        return c;
    }

    /** Runde 10 (4.7): privat versichert: nur der eigene Beitrag zählt; Kasse und Zusatzbeitrag sind gesperrt (gespeicherte Werte bleiben). */
    private void versicherungZeigen() {
        boolean privat = kv.getValue() == Stammdaten.Krankenversicherung.PRIVAT;
        pkvBeitrag.setDisable(!privat);
        kasse.setDisable(privat);
        zusatzbeitrag.setDisable(privat);
    }

    /** „Aus deinen Job-Profilen berechnet“ mit Link zur Seite Arbeit, oder „von Hand“ mit „Wieder berechnen“ (nur wenn es Job-Profile gibt). */
    private void bruttoHerkunftZeigen() {
        boolean jobs = bruttoBerechnet != null;
        bruttoHerkunft.setText(bruttoVonHand ? Sprache.t("von Hand", "manual") : jobs ? Sprache.t("Aus deinen Job-Profilen berechnet", "Calculated from your job profiles") : "");
        Formularbausteine.sichtbar(zurArbeit, !bruttoVonHand && jobs && arbeitOeffnen != null);
        Formularbausteine.sichtbar(wiederBerechnen, bruttoVonHand && jobs);
        Formularbausteine.sichtbar(herkunft, bruttoVonHand || jobs);
    }

    /** Runde 9: der Link zur Seite Arbeit; null = keiner (der Bereich Arbeit ist aus, {@code AppBereiche.sichtbar}). */
    void gespeichertSetzen(java.util.function.Consumer<Studiengang> nachDemSpeichern) {
        gespeichert = nachDemSpeichern == null ? p -> { } : nachDemSpeichern;
    }

    /**
     * Runde 10 (Prüfung 26.11.): Pflichtfelder mit Blase am Feld. Immer der Name; ist der Bereich Studium an, auch Bezeichnung, Gesamt-Punkte
     * und Regelstudienzeit (ohne sie gibt es kein Studium, und Module bleiben gesperrt).
     */
    private List<Sprechblase.Ziel> pflichtFehler() {
        List<Sprechblase.Ziel> ziele = new ArrayList<>();
        if (studiengaenge == null) {
            return ziele;
        }
        if (nutzerName.getText().isBlank()) {
            ziele.add(new Sprechblase.Ziel(nutzerName, de.studienplaner.service.ProfilText.PFLICHT_NAME));
        }
        if (de.studienplaner.service.AppBereiche.an(de.studienplaner.service.AppBereiche.STUDIUM)) {
            if (bezeichnung.getText().isBlank()) {
                ziele.add(new Sprechblase.Ziel(bezeichnung, de.studienplaner.service.ProfilText.PFLICHT_STUDIENGANG));
            }
            if (gesamtLp.getText().isBlank()) {
                ziele.add(new Sprechblase.Ziel(gesamtLp, de.studienplaner.service.ProfilText.pflichtGesamt()));
            }
            if (regelstudienzeit.getText().isBlank()) {
                ziele.add(new Sprechblase.Ziel(regelstudienzeit, de.studienplaner.service.ProfilText.PFLICHT_REGELSTUDIENZEIT));
            }
        }
        return ziele;
    }

    List<Node> pflichtFehlerFuerTest() {
        return pflichtFehler().stream().map(Sprechblase.Ziel::feld).toList();
    }

    Abschnitt abschnittFuerTest() {
        return knoepfe.entrySet().stream().filter(e -> e.getValue().isSelected()).map(java.util.Map.Entry::getKey).findFirst().orElse(null);
    }

    /** Der Abschnitt, in dem ein Feld steht (für den Sprung zur ersten Blase). */
    private Abschnitt abschnittVon(Node feld) {
        for (var e : seiten.entrySet()) {
            for (Node n = feld; n != null; n = n.getParent()) {
                if (n == e.getValue()) {
                    return e.getKey();
                }
            }
        }
        return null;
    }

    void arbeitOeffnerSetzen(Runnable oeffnen) {
        arbeitOeffnen = oeffnen;
        bruttoHerkunftZeigen();
    }

    // ---------------------------------------------------------------- Laden und Speichern

    void laden() {
        laedt = true;
        Stammdaten s = leben.stammdaten(profilId);
        LebenService.Koerper k = leben.koerper(profilId);
        if (studiengaenge != null) {
            Studiengang p = studiengaenge.alleProfile().stream().filter(x -> x.getId().equals(profilId)).findFirst().orElseThrow();
            nutzerName.setText(p.getNutzerName() == null ? "" : p.getNutzerName());
            bezeichnung.setText(p.getName() == null ? "" : p.getName());
            abschluss.setValue(p.isStudiumAngelegt() || p.getName() != null && !p.getName().isBlank() ? p.getAbschluss() : null);
            hochschule.setText(p.getHochschule() == null ? "" : p.getHochschule());
            List<Studienverlauf.Eintrag> beginn = Studienverlauf.beginnListe(Math.max(6, p.getRegelstudienzeit()), 0, leben.heute(),
                    p.getStudienbeginn()).stream().filter(Studienverlauf.Eintrag::waehlbar).toList();
            studienbeginn.getItems().setAll(beginn);
            studienbeginn.setValue(beginn.stream().filter(e -> e.wert().equals(p.getStudienbeginn())).findFirst().orElse(null));
            angerechnet.setText(p.getAngerechneteFachsemester() == null ? "" : p.getAngerechneteFachsemester().toString());
            boolean an = p.isStudiumAngelegt();
            gesamtLp.setText(an ? String.valueOf(p.getGesamtCp()) : "");
            regelstudienzeit.setText(an ? String.valueOf(p.getRegelstudienzeit()) : "");
            startLp.setText(an ? String.valueOf(p.getErreichteCp()) : "");
            versuche.setText(an ? String.valueOf(p.getErlaubteVersuche()) : "");
        }
        geburtsdatum.setValue(s.geburtsdatum());
        groesse.setText(k.groesseCm() == null ? "" : k.groesseCm().toString());
        geschlecht.setValue(k.geschlecht());
        familienstand.setValue(s.familienstand());
        kinder.setText(t(s.kinder()));
        steuerklasse.setValue(s.steuerklasse());
        kirchensteuer.setValue(jaNein(s.kirchensteuer()));
        bundesland.setValue(s.bundesland());
        kv.setValue(s.kv());
        kasse.setValue(s.kasse());
        zusatzbeitrag.setText(z(s.zusatzbeitrag()));
        pkvBeitrag.setText(geld(s.pkvBeitrag()));
        rentenpflicht.setValue(jaNein(s.rentenpflicht()));
        studium.setValue(s.studium());
        studienart.setValue(s.studienart());
        beschaeftigung.setValue(s.beschaeftigung());
        bruttoVonHand = LebenService.bruttoVonHand(s);
        bruttoBerechnet = leben.bruttoAusJobs(profilId, leben.heute().getYear()).orElse(null);
        brutto.setText(geld(bruttoVonHand ? s.bruttoJahr() : bruttoBerechnet));
        lohnsteuer.setText(geld(s.lohnsteuerEinbehalten()));
        bruttoHerkunftZeigen();
        Stammdaten.Mehr m = s.mehr();
        bafoeg.setText(geld(m.bafoegBetrag()));
        bafoegBis.setValue(m.bafoegBis());
        bafoegDarlehen.setText(t(m.bafoegDarlehen()));
        bafoegHoechstdauer.setText(t(m.bafoegHoechstdauer()));
        wohnsituation.setValue(m.wohnsituation());
        notgroschen.setText(t(m.notgroschenMonate()));
        kindergeld.setValue(jaNein(m.kindergeld()));
        unterhalt.setText(geld(m.unterhalt()));
        zielgewicht.setText(leben.zielgewicht(profilId).map(z -> LebenRechnung.zahl(z, 1)).orElse(""));
        schlafziel.setText(z(m.schlafziel()));
        ernaehrung.setValue(m.ernaehrung());
        unvertraeglich.setText(m.unvertraeglich() == null ? "" : m.unvertraeglich());
        versicherungZeigen();
        wohnort.setText(s.wohnort() == null ? "" : s.wohnort());
        kmUni.setText(z(s.kmUni()));
        uniTage.setText(t(s.uniTage()));
        kmArbeit.setText(z(s.kmArbeit()));
        arbeitsTage.setText(t(s.arbeitsTage()));
        homeoffice.setText(t(s.homeofficeTage()));
        verkehrsmittel.setValue(s.verkehrsmittel());
        semesterbeitrag.setText(geld(s.semesterbeitrag()));
        ausgang = stand();
        laedt = false;
        fehlerZeigen();
    }

    private static String t(Integer i) {
        return i == null ? "" : i.toString();
    }

    private static String z(Double d) {
        return d == null ? "" : d == Math.rint(d) ? String.valueOf(d.longValue()) : LebenRechnung.zahl(d, 2);
    }

    private static String geld(Double d) {
        return d == null ? "" : Formularbausteine.geldText(String.valueOf(d)).orElse("");
    }

    private static String jaNein(Boolean b) {
        return b == null ? null : b ? JA : NEIN;
    }

    private static Boolean jaNein(String s) {
        return s == null ? null : JA.equals(s);
    }

    /** Die Angaben aus den Feldern; leer, wenn eine Zahl unlesbar ist (dann steht der Grund am Knopf). */
    Optional<Stammdaten> gelesen() {
        try {
            return Optional.of(new Stammdaten(geburtsdatum.getValue(), familienstand.getValue(), ganz(kinder), bundesland.getValue(),
                    jaNein(kirchensteuer.getValue()), steuerklasse.getValue(), kv.getValue(), leerText(kasse.getValue()), dez(zusatzbeitrag),
                    dez(pkvBeitrag),
                    jaNein(rentenpflicht.getValue()), studium.getValue(), studienart.getValue(), beschaeftigung.getValue(), dez(brutto), leer(wohnort),
                    dez(kmUni), dez(kmArbeit), verkehrsmittel.getValue(), ganz(uniTage), ganz(arbeitsTage), ganz(homeoffice), dez(semesterbeitrag),
                    dez(bafoeg) == null ? null : dez(bafoeg) > 0, dez(lohnsteuer), bruttoVonHand).mitBrutto(bruttoVonHand ? dez(brutto) : null)
                    .mitMehr(new Stammdaten.Mehr(wohnsituation.getValue(), dez(bafoeg), bafoegBis.getValue(), ganz(bafoegDarlehen),
                            ganz(bafoegHoechstdauer), ganz(notgroschen), jaNein(kindergeld.getValue()), dez(unterhalt), ernaehrung.getValue(),
                            leer(unvertraeglich), dez(schlafziel))));
        } catch (IllegalArgumentException unlesbar) {
            return Optional.empty();
        }
    }

    private static String leerText(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private static String leer(TextField f) {
        return f.getText() == null || f.getText().isBlank() ? null : f.getText().strip();
    }

    private static Integer ganz(TextField f) {
        Double d = dez(f);
        if (d != null && d != Math.rint(d)) {
            throw new IllegalArgumentException("ganze Zahl"); // bleibt deutsch: wird sofort gefangen, nie angezeigt
        }
        return d == null ? null : d.intValue();
    }

    private static Double dez(TextField f) {
        java.math.BigDecimal b = de.studienplaner.service.ArbeitRechnung.zahlLesen(f.getText(), false, "keine Zahl"); // bleibt deutsch: Fehlertext wird gefangen, nie angezeigt
        return b == null ? null : b.doubleValue();
    }

    private final javafx.animation.PauseTransition ruhe = new javafx.animation.PauseTransition(javafx.util.Duration.millis(600));
    private boolean laedt;

    private void pruefen() {
        if (laedt) {
            return;
        }
        fehlerZeigen();
        if (speichern.fehler() == null && hatAenderungen()) {
            ruhe.setOnFinished(e -> {
                if (speichern.fehler() == null && hatAenderungen()) {
                    speichern();
                }
            });
            ruhe.playFromStart();
        }
    }

    private void fehlerZeigen() {
        Optional<Stammdaten> s = gelesen();
        String fehler = s.isEmpty() ? Sprache.t("Eine Zahl ist unlesbar (z. B. 12,5).", "A number is unreadable (e.g. 12.5).") :s.get().fehler(leben.heute()).orElse(null);
        List<Sprechblase.Ziel> pflicht = pflichtFehler();
        if (fehler == null && !pflicht.isEmpty()) {
            fehler = pflicht.get(0).text();
        }
        if (fehler == null && studiengaenge != null && !angerechnet.getText().isBlank()
                && Formularbausteine.optionaleZahlSicher(angerechnet.getText()) == null) {
            fehler = Sprache.t("Angerechnete Fachsemester: eine ganze Zahl.", "Credited semesters: a whole number.");
        }
        if (fehler == null && studiengaenge != null) {
            for (TextField f : List.of(gesamtLp, regelstudienzeit, startLp, versuche)) {
                if (!f.getText().isBlank() && Formularbausteine.optionaleZahlSicher(f.getText()) == null) {
                    fehler = Sprache.t("Studium: nur ganze Zahlen.", "Studies: whole numbers only.");
                }
            }
            if (fehler == null && gesamtLp.getText().isBlank() != regelstudienzeit.getText().isBlank()) {
                fehler = de.studienplaner.service.Leistungseinheit.text(Sprache.t("Für das Studium brauchst du Gesamt-{LP} und Regelstudienzeit.",
                        "For your studies you need total {LP} and standard period of study."));
            }
        }
        if (fehler == null) {
            // P6: die Grenzen stehen nur in LebenRechnung (der Dienst prüft dort auch)
            Integer g = Formularbausteine.optionaleZahlSicher(groesse.getText());
            if (!groesse.getText().isBlank()) {
                fehler = g == null ? LebenRechnung.GROESSE_FEHLER : LebenRechnung.groesseFehler(g).orElse(null);
            }
        }
        if (fehler == null && !zielgewicht.getText().isBlank()) {
            Double z = dezSicher(zielgewicht);
            fehler = z == null ? LebenRechnung.GEWICHT_FEHLER : LebenRechnung.gewichtFehler(z).orElse(null);
        }
        speichern.setFehler(fehler);
        // Runde 10 (Prüfung 26.11.): roter Rand an fehlenden Pflichtfeldern (nach Berührung bzw. nach dem Klick auf Speichern)
        FehlerKonzept.anwenden(List.of(nutzerName, bezeichnung, gesamtLp, regelstudienzeit), pflicht, null);
        // Runde 10 (4.7): Warnungen blockieren nie (⚠ unter „Speichern“)
        warnungen.getChildren().clear();
        s.ifPresent(st -> de.studienplaner.service.StammdatenPlausibilitaet.warnungen(st, leben.heute(), fachsemester(), regelstudienzeit())
                .forEach(w -> {
                    Label l = new Label(Symbole.WARNUNG + " " + w);
                    l.setWrapText(true);
                    l.getStyleClass().add("hinweis-warnung");
                    warnungen.getChildren().add(l);
                }));
    }

    private static Double dezSicher(TextField f) {
        try {
            return dez(f);
        } catch (IllegalArgumentException unlesbar) {
            return null;
        }
    }

    private Studiengang profil() {
        return studiengaenge == null ? null : studiengaenge.alleProfile().stream().filter(x -> x.getId().equals(profilId)).findFirst().orElse(null);
    }

    private Integer fachsemester() {
        Studiengang p = profil();
        return p == null || !p.isStudiumAngelegt() ? null : p.getAktuellesSemester();
    }

    private Integer regelstudienzeit() {
        Studiengang p = profil();
        return p == null || !p.isStudiumAngelegt() ? null : p.getRegelstudienzeit();
    }

    List<String> warnungenFuerTest() {
        return warnungen.getChildren().stream().map(n -> ((Label) n).getText()).toList();
    }

    private String stand() {
        return gelesen().map(Stammdaten::toString).orElse("?") + "|" + groesse.getText() + "|" + zielgewicht.getText() + "|" + geschlecht.getValue()
                + "|" + nutzerName.getText()
                + "|" + bezeichnung.getText() + "|" + abschluss.getValue() + "|" + hochschule.getText() + "|" + studienbeginn.getValue() + "|"
                + angerechnet.getText() + "|" + gesamtLp.getText() + "|" + regelstudienzeit.getText() + "|" + startLp.getText() + "|"
                + versuche.getText();
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang);
    }

    boolean speichern() {
        String fehler = speichern.fehler();
        if (fehler != null) {
            List<Sprechblase.Ziel> pflicht = pflichtFehler();
            if (pflicht.isEmpty()) {
                FehlerKonzept.amKnopf(fehler, speichern);
                return false;
            }
            Abschnitt ziel = abschnittVon(pflicht.get(0).feld());
            if (ziel != null) {
                zeigen(ziel); // die Blasen stehen an sichtbaren Feldern
            }
            List<Sprechblase.Ziel> sichtbar = pflicht.stream().filter(z -> abschnittVon(z.feld()) == ziel).toList();
            if (getScene() != null) {
                getScene().getRoot().applyCss();
                getScene().getRoot().layout();
            }
            FehlerKonzept.zeigen(sichtbar, speichern);
            return false;
        }
        try {
            if (studiengaenge != null) {
                studiengaenge.studienangabenSetzen(profilId, nutzerName.getText(), bezeichnung.getText(), abschluss.getValue(), leer(hochschule),
                        studienbeginn.getValue() == null ? null : studienbeginn.getValue().wert(),
                        Formularbausteine.optionaleZahlSicher(angerechnet.getText()));
                studiengaenge.studienzahlenSetzen(profilId, Formularbausteine.optionaleZahlSicher(gesamtLp.getText()),
                        Formularbausteine.optionaleZahlSicher(regelstudienzeit.getText()), Formularbausteine.optionaleZahlSicher(startLp.getText()),
                        Formularbausteine.optionaleZahlSicher(versuche.getText()));
            }
            leben.stammdatenSetzen(profilId, gelesen().orElseThrow());
            leben.zielgewichtSetzen(profilId, zielgewicht.getText().isBlank() ? null : dez(zielgewicht));
            LebenService.Koerper alt = leben.koerper(profilId);
            leben.koerperSetzen(profilId, new LebenService.Koerper(Formularbausteine.optionaleZahlSicher(groesse.getText()), alt.alter(),
                    geschlecht.getValue(), alt.aktivitaet()));
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), speichern);
            return false;
        }
        ruhe.stop();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.t("Stammdaten gespeichert.", "Personal details saved."));
        ausgang = stand();
        Studiengang neu = profil();
        if (neu != null) {
            gespeichert.accept(neu);
        }
        return true;
    }

    Formularbausteine.GrundKnopf speichernFuerTest() {
        return speichern;
    }

    List<Abschnitt> abschnitteFuerTest() {
        return List.copyOf(knoepfe.keySet());
    }

    Node seiteFuerTest() {
        return seite.getChildren().isEmpty() ? null : seite.getChildren().get(0);
    }
}
