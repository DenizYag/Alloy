package de.studienplaner.ui;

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

    static final String JA = "ja";
    static final String NEIN = "nein";

    private final LebenService leben;
    private final StudiengangService studiengaenge;
    private final Long profilId;
    // Person und Studium (Datensatz Studiengang)
    final TextField nutzerName = textFeld("Pflicht");
    final TextField bezeichnung = textFeld("z. B. Informatik");
    final ComboBox<Abschluss> abschluss = auswahl(Abschluss.values());
    final TextField hochschule = textFeld("z. B. Universität Hamburg");
    final ComboBox<Studienverlauf.Eintrag> studienbeginn = new ComboBox<>();
    final TextField angerechnet = zahlFeld("0");
    // Stammdaten (DATEN_STAMM_…)
    final DatePicker geburtsdatum = new DatePicker();
    final TextField groesse = zahlFeld("z. B. 178");
    final ComboBox<LebenRechnung.Geschlecht> geschlecht = auswahl(LebenRechnung.Geschlecht.values());
    final ComboBox<Stammdaten.Familienstand> familienstand = auswahl(Stammdaten.Familienstand.values());
    final TextField kinder = zahlFeld("0");
    final ComboBox<Integer> steuerklasse = auswahl(new Integer[] {1, 2, 3, 4, 5, 6});
    final ComboBox<String> kirchensteuer = auswahl(new String[] {JA, NEIN});
    final ComboBox<Stammdaten.Bundesland> bundesland = auswahl(Stammdaten.Bundesland.values());
    final ComboBox<Stammdaten.Krankenversicherung> kv = auswahl(Stammdaten.Krankenversicherung.values());
    final TextField kasse = textFeld("z. B. Name der Kasse");
    final TextField zusatzbeitrag = zahlFeld("z. B. 2,9");
    final TextField pkvBeitrag = zahlFeld("nur privat");
    final ComboBox<String> rentenpflicht = auswahl(new String[] {JA, NEIN});
    final ComboBox<Stammdaten.Studium> studium = auswahl(Stammdaten.Studium.values());
    final ComboBox<Stammdaten.Studienart> studienart = auswahl(Stammdaten.Studienart.values());
    final ComboBox<Stammdaten.Beschaeftigung> beschaeftigung = auswahl(Stammdaten.Beschaeftigung.values());
    final TextField brutto = zahlFeld("z. B. 12.000,00");
    final ComboBox<String> bafoeg = auswahl(new String[] {JA, NEIN});
    final TextField wohnort = textFeld("z. B. Hamburg");
    final TextField kmUni = zahlFeld("einfache Strecke");
    final TextField uniTage = zahlFeld("0 bis 7");
    final TextField kmArbeit = zahlFeld("einfache Strecke");
    final TextField arbeitsTage = zahlFeld("0 bis 7");
    final TextField homeoffice = zahlFeld("0 bis 7");
    final ComboBox<Stammdaten.Verkehrsmittel> verkehrsmittel = auswahl(Stammdaten.Verkehrsmittel.values());
    final TextField semesterbeitrag = zahlFeld("z. B. 330,00");
    // Runde 9 (F1): Brutto aus den Job-Profilen oder von Hand; einbehaltene Lohnsteuer (Lohnsteuerbescheinigung)
    final TextField lohnsteuer = zahlFeld("aus der Lohnsteuerbescheinigung");
    private final Label bruttoHerkunft = Formularbausteine.grauerText("");
    final javafx.scene.control.Hyperlink zurArbeit = new javafx.scene.control.Hyperlink("Zur Seite Arbeit ›");
    final Button wiederBerechnen = new Button("Wieder berechnen");
    private final HBox herkunft = new HBox(8, bruttoHerkunft, zurArbeit, wiederBerechnen);
    private final Button konten = new Button("Konten und IBAN-Teil ›");
    private boolean bruttoVonHand;
    private Double bruttoBerechnet;
    private Runnable arbeitOeffnen;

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
        Formularbausteine.platzhalterAuswahl(geschlecht, "nicht angegeben");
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
        Formularbausteine.platzhalterAuswahl(studienbeginn, "nicht angegeben");
        for (TextField f : List.of(brutto, pkvBeitrag, semesterbeitrag, lohnsteuer)) {
            Formularbausteine.geldFeld(f);
        }
        Button knopf = new Button("Speichern");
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
        Label schutz = Formularbausteine.grauerText("Bleibt nur auf diesem Rechner.");
        javafx.scene.control.Tooltip.install(schutz, TooltipFabrik.neu("Keine Steuer-ID, keine ganze IBAN, keine Sozialversicherungsnummer."));
        VBox links = new VBox(12, liste, schutz, speichern);
        links.setMinWidth(170);
        links.setPrefWidth(170);
        HBox.setHgrow(seite, Priority.ALWAYS);
        seite.setAlignment(Pos.TOP_LEFT);
        getChildren().addAll(links, seite);
        for (TextField f : List.of(nutzerName, bezeichnung, hochschule, angerechnet, groesse, kinder, kasse, zusatzbeitrag, pkvBeitrag, brutto, wohnort,
                kmUni, uniTage, kmArbeit, arbeitsTage, homeoffice, semesterbeitrag, lohnsteuer)) {
            f.textProperty().addListener((o, a, b) -> pruefen());
        }
        for (ComboBox<?> c : List.of(abschluss, studienbeginn, geschlecht, familienstand, steuerklasse, kirchensteuer, bundesland, kv, rentenpflicht,
                studium, studienart, beschaeftigung, bafoeg, verkehrsmittel)) {
            c.valueProperty().addListener((o, a, b) -> pruefen());
        }
        geburtsdatum.valueProperty().addListener((o, a, b) -> pruefen());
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
            feld.setHgrow(Priority.ALWAYS);
            feld.setFillWidth(true);
            feld.setMinWidth(180);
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
            case NAME -> studiengaenge == null ? null : paar("Dein Name", nutzerName, "Steht oben rechts und im Menü.");
            case GEBURTSDATUM -> paar("Geburtsdatum", geburtsdatum, "Für das Alter (Körper, Steuern).");
            case STUDIENGANG -> studiengaenge == null ? null : paar("Studiengang", bezeichnung, null);
            case ABSCHLUSS -> studiengaenge == null ? null : paar("Abschluss", abschluss, null);
            case HOCHSCHULE -> studiengaenge == null ? null : paar("Hochschule", hochschule, null);
            case STUDIENBEGINN -> studiengaenge == null ? null : paar("Studienbeginn", studienbeginn, "Daraus rechnet die App das Fachsemester.");
            case ANGERECHNETE_FACHSEMESTER -> studiengaenge == null ? null : paar("Angerechnete Fachsemester", angerechnet, null);
            case STUDIUM -> paar("Studium", studium, null);
            case STUDIENART -> paar("Erst- oder Zweitstudium", studienart, "Zweitstudium: nach einer Ausbildung oder einem Abschluss.");
            case KM_UNI -> paar("Weg zur Uni (km)", kmUni, "Einfache Strecke.");
            case UNI_TAGE -> paar("Uni-Tage je Woche", uniTage, null);
            case SEMESTERBEITRAG -> paar("Semesterbeitrag (€)", semesterbeitrag, "Je Semester.");
            case BAFOEG -> paar("BAföG", bafoeg, null);
            case BESCHAEFTIGUNG -> paar("Job", beschaeftigung, null);
            case STEUERKLASSE -> paar("Steuerklasse", steuerklasse, "Steht auf der Lohnabrechnung.");
            case KIRCHENSTEUER -> paar("Kirchensteuer", kirchensteuer, "8 % in Bayern und Baden-Württemberg, sonst 9 %.");
            case BUNDESLAND -> paar("Bundesland", bundesland, null);
            case KV -> paar("Krankenversicherung", kv, null);
            case KASSE -> paar("Kasse", kasse, null);
            case ZUSATZBEITRAG -> paar("Zusatzbeitrag (%)", zusatzbeitrag, "Steht auf der Seite deiner Kasse.");
            case PKV_BEITRAG -> paar("Privat: Beitrag (€/Monat)", pkvBeitrag, null);
            case RENTENPFLICHT -> paar("Rentenversicherungspflicht", rentenpflicht, "Werkstudenten: ja; Minijob: meist ja (Befreiung möglich).");
            case KM_ARBEIT -> paar("Weg zur Arbeit (km)", kmArbeit, "Einfache Strecke.");
            case ARBEITS_TAGE -> paar("Arbeitstage je Woche", arbeitsTage, null);
            case HOMEOFFICE_TAGE -> paar("Davon Homeoffice", homeoffice, "6 € je Tag (Seite Steuern).");
            case VERKEHRSMITTEL -> paar("Verkehrsmittel", verkehrsmittel, null);
            case BRUTTO_JAHR -> paar("Brutto im Jahr (€)", new VBox(2, brutto, herkunft),
                    "Für Netto (Seite Arbeit) und Steuern. Ohne eigene Zahl aus den Job-Profilen.");
            case LOHNSTEUER_EINBEHALTEN -> paar("Einbehaltene Lohnsteuer (€)", lohnsteuer,
                    "Steht auf der Lohnsteuerbescheinigung. Dann ist die Erstattung genauer.");
            case FAMILIENSTAND -> paar("Familienstand", familienstand, "Verheiratet: doppelte Pauschbeträge, Splitting.");
            case KINDER -> paar("Kinder", kinder, null);
            case WOHNORT -> paar("Wohnort", wohnort, null);
            case KONTEN -> paar("Konten", konten, "Erste und letzte 4 Zeichen der IBAN deiner Konten: so erkennt die App Umbuchungen.");
            case GROESSE -> paar("Größe (cm)", groesse, "Dieselbe Angabe wie bei Lifestyle › Körper.");
            case GESCHLECHT -> paar("Geschlecht", geschlecht, "Dieselbe Angabe wie bei Lifestyle › Körper.");
        };
    }

    private static Node[] paar(String titel, Node feld, String tipp) {
        Label l = Formularbausteine.beschriftung(titel);
        if (feld instanceof javafx.scene.layout.Region r) {
            r.setMaxWidth(Double.MAX_VALUE);
        }
        return new Node[] {tipp == null ? l : Formularbausteine.erklaert(l, tipp), feld};
    }

    private static TextField zahlFeld(String hinweis) {
        TextField f = new TextField();
        f.setPromptText(hinweis);
        return f;
    }

    private static TextField textFeld(String hinweis) {
        TextField f = new TextField();
        f.setPromptText(hinweis);
        return f;
    }

    private static <T> ComboBox<T> auswahl(T[] werte) {
        ComboBox<T> c = new ComboBox<>(FXCollections.observableArrayList(werte));
        Formularbausteine.platzhalterAuswahl(c, "nicht angegeben");
        return c;
    }

    /** „Aus deinen Job-Profilen berechnet“ mit Link zur Seite Arbeit, oder „von Hand“ mit „Wieder berechnen“ (nur wenn es Job-Profile gibt). */
    private void bruttoHerkunftZeigen() {
        boolean jobs = bruttoBerechnet != null;
        bruttoHerkunft.setText(bruttoVonHand ? "von Hand" : jobs ? "Aus deinen Job-Profilen berechnet" : "");
        Formularbausteine.sichtbar(zurArbeit, !bruttoVonHand && jobs && arbeitOeffnen != null);
        Formularbausteine.sichtbar(wiederBerechnen, bruttoVonHand && jobs);
        Formularbausteine.sichtbar(herkunft, bruttoVonHand || jobs);
    }

    /** Runde 9: der Link zur Seite Arbeit; null = keiner (der Bereich Arbeit ist aus, {@code AppBereiche.sichtbar}). */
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
        kasse.setText(s.kasse() == null ? "" : s.kasse());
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
        bafoeg.setValue(jaNein(s.bafoeg()));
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
                    jaNein(kirchensteuer.getValue()), steuerklasse.getValue(), kv.getValue(), leer(kasse), dez(zusatzbeitrag), dez(pkvBeitrag),
                    jaNein(rentenpflicht.getValue()), studium.getValue(), studienart.getValue(), beschaeftigung.getValue(), dez(brutto), leer(wohnort),
                    dez(kmUni), dez(kmArbeit), verkehrsmittel.getValue(), ganz(uniTage), ganz(arbeitsTage), ganz(homeoffice), dez(semesterbeitrag),
                    jaNein(bafoeg.getValue()), dez(lohnsteuer), bruttoVonHand).mitBrutto(bruttoVonHand ? dez(brutto) : null));
        } catch (IllegalArgumentException unlesbar) {
            return Optional.empty();
        }
    }

    private static String leer(TextField f) {
        return f.getText() == null || f.getText().isBlank() ? null : f.getText().strip();
    }

    private static Integer ganz(TextField f) {
        Double d = dez(f);
        if (d != null && d != Math.rint(d)) {
            throw new IllegalArgumentException("ganze Zahl");
        }
        return d == null ? null : d.intValue();
    }

    private static Double dez(TextField f) {
        java.math.BigDecimal b = de.studienplaner.service.ArbeitRechnung.zahlLesen(f.getText(), false, "keine Zahl");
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
        String fehler = s.isEmpty() ? "Eine Zahl ist unlesbar (z. B. 12,5)." : s.get().fehler(leben.heute()).orElse(null);
        if (fehler == null && studiengaenge != null && nutzerName.getText().isBlank()) {
            fehler = "Gib deinen Namen ein.";
        }
        if (fehler == null && studiengaenge != null && !angerechnet.getText().isBlank()
                && Formularbausteine.optionaleZahlSicher(angerechnet.getText()) == null) {
            fehler = "Angerechnete Fachsemester: eine ganze Zahl.";
        }
        if (fehler == null) {
            Integer g = Formularbausteine.optionaleZahlSicher(groesse.getText());
            if (!groesse.getText().isBlank() && (g == null || g < 100 || g > 250)) {
                fehler = "Die Größe liegt zwischen 100 und 250 cm.";
            }
        }
        speichern.setFehler(fehler);
    }

    private String stand() {
        return gelesen().map(Stammdaten::toString).orElse("?") + "|" + groesse.getText() + "|" + geschlecht.getValue() + "|" + nutzerName.getText()
                + "|" + bezeichnung.getText() + "|" + abschluss.getValue() + "|" + hochschule.getText() + "|" + studienbeginn.getValue() + "|"
                + angerechnet.getText();
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang);
    }

    boolean speichern() {
        String fehler = speichern.fehler();
        if (fehler != null) {
            FehlerKonzept.amKnopf(fehler, speichern);
            return false;
        }
        try {
            if (studiengaenge != null) {
                studiengaenge.studienangabenSetzen(profilId, nutzerName.getText(), bezeichnung.getText(), abschluss.getValue(), leer(hochschule),
                        studienbeginn.getValue() == null ? null : studienbeginn.getValue().wert(),
                        Formularbausteine.optionaleZahlSicher(angerechnet.getText()));
            }
            leben.stammdatenSetzen(profilId, gelesen().orElseThrow());
            LebenService.Koerper alt = leben.koerper(profilId);
            leben.koerperSetzen(profilId, new LebenService.Koerper(Formularbausteine.optionaleZahlSicher(groesse.getText()), alt.alter(),
                    geschlecht.getValue(), alt.aktivitaet()));
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), speichern);
            return false;
        }
        ruhe.stop();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Stammdaten gespeichert.");
        ausgang = stand();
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
