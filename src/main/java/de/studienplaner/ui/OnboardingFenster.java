package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.FensterText;
import de.studienplaner.service.AnsichtText;
import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfAblauf;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.EntwurfUnlesbar;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.Stammdaten;
import de.studienplaner.service.StammdatenFelder.Abschnitt;
import de.studienplaner.service.StudiengangService;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Runde 9 (6a): „Neues Profil erstellen“ als eigenes Fenster (modal, feste Größe) in drei Schritten, mit Entwurf ({@link EntwurfAblauf},
 * {@link EntwurfSteuerung}): 1. Wofür willst du die App nutzen? ({@link BereichKarten}), 2. die Stammdaten, die zu den gewählten Bereichen
 * passen (Pflicht nur der Name; der Rest jederzeit unter Einstellungen › Stammdaten), 3. Zusammenfassung und „Profil erstellen“. Das Profil
 * hat danach noch kein Studium ({@link StudiengangService#profilOhneStudium}); Studium-Details und Stine kommen nicht hier vor. Der Entwurf
 * enthält nie den Namen der Person.
 */
final class OnboardingFenster implements EntwurfAblauf {

    static final int SCHRITTE = 3;

    private final Stage fenster = new Stage();
    private final StudiengangService studiengaenge;
    private final LebenService leben;
    private final EinstellungService einstellungen;
    private final EntwurfSteuerung entwurf;
    private final Consumer<Studiengang> erstellt;
    private final StackPane inhalt = new StackPane();
    private final SchrittAnzeige anzeige = new SchrittAnzeige(SCHRITTE, this::geheZuSchritt);
    private final Formularbausteine.GrundKnopf weiter;
    private final Button zurueck = new Button(AnsichtText.ZURUECK);
    private BereichKarten karten;
    private Set<String> gewaehlt = Set.copyOf(BereicheAbschnitt.mitUnterbereichen().stream().map(b -> b.schluessel()).toList());
    private int schritt;
    private boolean geaendert;

    final TextField name = new TextField();
    final DatePicker geburtsdatum = new DatePicker();
    final AvatarFarbWahl farbe = new AvatarFarbWahl();
    final TextField studiengang = new TextField();
    final ComboBox<Abschluss> abschluss = new ComboBox<>(FXCollections.observableArrayList(Abschluss.values()));
    final TextField hochschule = new TextField();
    // Runde 10 (Prüfung 26.11.): ohne diese beiden gibt es kein Studium (Module blieben gesperrt); bei Bereich Studium Pflicht
    final TextField gesamtLp = new TextField();
    final TextField regelstudienzeit = new TextField();
    final ComboBox<Stammdaten.Beschaeftigung> job = new ComboBox<>(FXCollections.observableArrayList(Stammdaten.Beschaeftigung.values()));
    final ComboBox<Integer> steuerklasse = new ComboBox<>(FXCollections.observableArrayList(1, 2, 3, 4, 5, 6));
    final ComboBox<Stammdaten.Familienstand> familienstand = new ComboBox<>(FXCollections.observableArrayList(Stammdaten.Familienstand.values()));
    final TextField groesse = new TextField();
    final ComboBox<LebenRechnung.Geschlecht> geschlecht = new ComboBox<>(FXCollections.observableArrayList(LebenRechnung.Geschlecht.values()));

    private OnboardingFenster(StudiengangService studiengaenge, LebenService leben, EinstellungService einstellungen, EntwurfService entwuerfe,
                              Consumer<Studiengang> erstellt) {
        this.studiengaenge = studiengaenge;
        this.leben = leben;
        this.einstellungen = einstellungen;
        this.entwurf = new EntwurfSteuerung(entwuerfe, null);
        this.erstellt = erstellt;
        Button knopf = new Button(AnsichtText.WEITER);
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> weiter());
        weiter = new Formularbausteine.GrundKnopf(knopf);
    }

    /** Öffnet das Fenster; fragt nach einem vorhandenen Entwurf. {@code erstellt} bekommt das neue Profil. */
    static OnboardingFenster zeigen(Window besitzer, StudiengangService studiengaenge, LebenService leben, EinstellungService einstellungen,
                                    EntwurfService entwuerfe, Consumer<Studiengang> erstellt) {
        OnboardingFenster f = new OnboardingFenster(studiengaenge, leben, einstellungen, entwuerfe, erstellt);
        f.aufbauen(besitzer);
        if (f.entwurf.beimOeffnen(f) == EntwurfSteuerung.Start.ABGEBROCHEN) {
            return f;
        }
        f.fenster.show();
        return f;
    }

    static OnboardingFenster fuerTest(StudiengangService studiengaenge, LebenService leben, EinstellungService einstellungen, EntwurfService entwuerfe,
                                      Consumer<Studiengang> erstellt) {
        OnboardingFenster f = new OnboardingFenster(studiengaenge, leben, einstellungen, entwuerfe, erstellt);
        f.aufbauen(null);
        return f;
    }

    private void aufbauen(Window besitzer) {
        KalenderFormular.datumFeldEinrichten(geburtsdatum);
        for (ComboBox<?> c : List.of(abschluss, job, steuerklasse, familienstand, geschlecht)) {
            Formularbausteine.platzhalterAuswahl(c, Sprache.t("nicht angegeben", "not specified"));
            c.valueProperty().addListener((o, a, b) -> aenderung());
            c.setMaxWidth(Double.MAX_VALUE);
        }
        abschluss.setConverter(new ProfilFormular.AbschlussAnzeige());
        name.setPromptText(Sprache.t("Pflicht", "Required"));
        studiengang.setPromptText(Sprache.t("z. B. Informatik", "e.g. Computer Science"));
        groesse.setPromptText(Sprache.t("z. B. 178", "e.g. 178"));
        gesamtLp.setPromptText(Sprache.t("z. B. 180", "e.g. 180"));
        regelstudienzeit.setPromptText(Sprache.t("z. B. 6", "e.g. 6"));
        for (TextField f : List.of(name, studiengang, hochschule, groesse, gesamtLp, regelstudienzeit)) {
            f.textProperty().addListener((o, a, b) -> aenderung());
        }
        geburtsdatum.valueProperty().addListener((o, a, b) -> aenderung());
        zurueck.setOnAction(e -> geheZuSchritt(schritt - 1));
        Button abbrechen = new Button(FensterText.ABBRECHEN);
        abbrechen.setOnAction(e -> schliessenFragen());
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox fuss = new HBox(8, abbrechen, luecke, zurueck, weiter);
        fuss.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(inhalt, Priority.ALWAYS);
        inhalt.setAlignment(Pos.TOP_LEFT);
        VBox wurzel = new VBox(12, anzeige, inhalt, fuss);
        wurzel.setPadding(new Insets(0, 16, 16, 16));
        Scene szene = new Scene(new StackPane(wurzel, Sprechblase.installieren()), 760, 620);
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        fenster.setTitle(Sprache.t("Neues Profil", "New profile"));
        fenster.setResizable(false);
        fenster.setOnCloseRequest(e -> {
            e.consume();
            schliessenFragen();
        });
        if (besitzer != null) {
            fenster.initOwner(besitzer);
            fenster.initModality(Modality.WINDOW_MODAL);
        }
        geheZuSchritt(0);
    }

    private void aenderung() {
        geaendert = true;
        pruefen();
    }

    /** Wechselt den Schritt (vorwärts nur, wenn der aktuelle in Ordnung ist). */
    void geheZuSchritt(int ziel) {
        if (ziel < 0 || ziel >= SCHRITTE || ziel > schritt && sperrgrund(schritt) != null) {
            return;
        }
        schritt = ziel;
        inhalt.getChildren().setAll(switch (schritt) {
            case 0 -> schrittBereiche();
            case 1 -> schrittStammdaten();
            default -> schrittZusammenfassung();
        });
        anzeige.aktualisieren(schritt, i -> i < schritt, i -> i > schritt && sperrgrund(schritt) != null ? sperrgrund(schritt) : null,
                (i, fertig) -> (fertig ? Symbole.ERLEDIGT + " " : "") + (i + 1) + ". " + List.of(Sprache.t("Bereiche", "Areas"), Sprache.t("Angaben", "Details"), Sprache.t("Fertig", "Done")).get(i));
        Formularbausteine.sichtbar(zurueck, schritt > 0);
        weiter.knopf().setText(schritt == SCHRITTE - 1 ? Sprache.t("Profil erstellen", "Create profile") : Sprache.t("Weiter", "Next"));
        pruefen();
    }

    /** Warum es nicht weitergeht; null = weiter möglich. */
    private String sperrgrund(int s) {
        if (s == 0 && gewaehlt.isEmpty()) {
            return Sprache.t("Wähle mindestens einen Bereich.", "Choose at least one area.");
        }
        if (s >= 1 && !pflichtFehler().isEmpty()) {
            return pflichtFehler().get(0).text();
        }
        if (s >= 1 && !groesse.getText().isBlank() && Formularbausteine.optionaleZahlSicher(groesse.getText()) == null) {
            return Sprache.t("Die Größe ist eine ganze Zahl in cm.", "Height is a whole number in cm.");
        }
        return null;
    }

    private void pruefen() {
        weiter.setFehler(sperrgrund(schritt));
        if (schritt == 1) {
            FehlerKonzept.anwenden(List.of(name, studiengang, gesamtLp, regelstudienzeit), pflichtFehler(), null);
        }
    }

    /** Runde 10 (Prüfung 26.11.): Pflichtfelder mit Blase am Feld: der Name; mit Bereich Studium auch Studiengang, Gesamt-Punkte, Regelstudienzeit. */
    private List<Sprechblase.Ziel> pflichtFehler() {
        List<Sprechblase.Ziel> ziele = new java.util.ArrayList<>();
        if (name.getText() == null || name.getText().isBlank()) {
            ziele.add(new Sprechblase.Ziel(name, de.studienplaner.service.ProfilText.PFLICHT_NAME));
        }
        if (Abschnitt.STUDIUM.sichtbarBei(gewaehlt)) {
            if (studiengang.getText().isBlank()) {
                ziele.add(new Sprechblase.Ziel(studiengang, de.studienplaner.service.ProfilText.PFLICHT_STUDIENGANG));
            }
            Integer g = Formularbausteine.optionaleZahlSicher(gesamtLp.getText());
            if (g == null || g < 1 || g > 1000) {
                ziele.add(new Sprechblase.Ziel(gesamtLp, de.studienplaner.service.ProfilText.pflichtGesamt()));
            }
            Integer r = Formularbausteine.optionaleZahlSicher(regelstudienzeit.getText());
            if (r == null || r < 1 || r > de.studienplaner.service.Studienverlauf.MAX_SEMESTER) {
                ziele.add(new Sprechblase.Ziel(regelstudienzeit, de.studienplaner.service.ProfilText.PFLICHT_REGELSTUDIENZEIT));
            }
        }
        return ziele;
    }

    List<Node> pflichtFehlerFuerTest() {
        return pflichtFehler().stream().map(Sprechblase.Ziel::feld).toList();
    }

    private Node schrittBereiche() {
        karten = new BereichKarten(gewaehlt, neu -> {
            gewaehlt = neu;
            aenderung();
        });
        return new VBox(12, Formularbausteine.ueberschrift(Sprache.t("Wofür willst du die App nutzen?", "What do you want to use the app for?")),
                Formularbausteine.grauerText(Sprache.t("Wähle alles, was passt. Du kannst es jederzeit unter Profil ansehen ändern.",
                        "Choose everything that fits. You can change it any time under View profile.")), karten);
    }

    private Node schrittStammdaten() {
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(8);
        int z = 0;
        z = zeile(g, z, Sprache.t("Dein Name", "Your name"), name);
        z = zeile(g, z, Sprache.t("Geburtsdatum", "Date of birth"), geburtsdatum);
        z = zeile(g, z, Sprache.t("Profilfarbe", "Profile colour"), farbe);
        if (Abschnitt.STUDIUM.sichtbarBei(gewaehlt)) {
            z = zeile(g, z, Sprache.t("Studiengang", "Degree program"), studiengang);
            z = zeile(g, z, Sprache.t("Abschluss", "Degree"), abschluss);
            z = zeile(g, z, Sprache.t("Hochschule", "University"), hochschule);
            z = zeile(g, z, de.studienplaner.service.Leistungseinheit.text(Sprache.t("Gesamt-{LP}", "Total {LP}")), gesamtLp);
            z = zeile(g, z, Sprache.t("Regelstudienzeit (Semester)", "Standard period of study (semesters)"), regelstudienzeit);
        }
        if (Abschnitt.ARBEIT.sichtbarBei(gewaehlt)) {
            z = zeile(g, z, Sprache.t("Job", "Job"), job);
            z = zeile(g, z, Sprache.t("Steuerklasse", "Tax class"), steuerklasse);
        }
        if (Abschnitt.FINANZEN.sichtbarBei(gewaehlt)) {
            z = zeile(g, z, Sprache.t("Familienstand", "Marital status"), familienstand);
        }
        if (Abschnitt.KOERPER.sichtbarBei(gewaehlt)) {
            z = zeile(g, z, Sprache.t("Größe (cm)", "Height (cm)"), groesse);
            zeile(g, z, Sprache.t("Geschlecht", "Gender"), geschlecht);
        }
        return new VBox(12, Formularbausteine.ueberschrift(Sprache.t("Ein paar Angaben", "A few details")),
                Formularbausteine.grauerText(Abschnitt.STUDIUM.sichtbarBei(gewaehlt)
                        ? Sprache.t("Pflicht: dein Name und für das Studium Studiengang, Gesamt-Punkte und Regelstudienzeit. Alles Weitere jederzeit unter"
                        + " Einstellungen › Stammdaten.",
                        "Required: your name and, for studies, degree program, total points and standard period of study. Everything else any time under"
                        + " Settings › Personal details.")
                        : Sprache.t("Nur der Name ist Pflicht. Alles Weitere jederzeit unter Einstellungen › Stammdaten.",
                        "Only the name is required. Everything else any time under Settings › Personal details.")), g);
    }

    private static int zeile(GridPane g, int z, String titel, Node feld) {
        g.add(Formularbausteine.beschriftung(titel), 0, z);
        if (feld instanceof Region r) {
            r.setPrefWidth(320);
        }
        g.add(feld, 1, z);
        return z + 1;
    }

    private Node schrittZusammenfassung() {
        VBox box = new VBox(8, Formularbausteine.ueberschrift(Sprache.t("Alles bereit", "All set")));
        box.getChildren().add(new Label(AnsichtText.zusammenfassungName(name.getText().strip())));
        box.getChildren().add(new Label(AnsichtText.zusammenfassungBereiche(String.join(", ", BereicheAbschnitt.mitUnterbereichen().stream()
                .filter(b -> gewaehlt.contains(b.schluessel())).map(b -> b.name()).toList()))));
        return box;
    }

    private void weiter() {
        String grund = sperrgrund(schritt);
        if (grund != null) {
            if (schritt == 1 && !pflichtFehler().isEmpty()) {
                FehlerKonzept.zeigen(pflichtFehler(), weiter); // Blase an jedem fehlenden Feld
            } else {
                FehlerKonzept.amKnopf(grund, weiter);
            }
            return;
        }
        if (schritt < SCHRITTE - 1) {
            geheZuSchritt(schritt + 1);
            return;
        }
        erstellen();
    }

    /** Legt das Profil an: Person, Bereiche, Studien-Angaben, Stammdaten, Körper. Prüft alles vorher, damit kein halbes Profil entsteht. */
    Studiengang erstellen() {
        Stammdaten s = Stammdaten.LEER;
        s = new Stammdaten(geburtsdatum.getValue(), familienstand.getValue(), null, null, null, steuerklasse.getValue(), null, null, null, null, null,
                null, null, job.getValue(), null, null, null, null, null, null, null, null, null, null);
        java.util.Optional<String> fehler = s.fehler(leben.heute());
        if (fehler.isPresent()) {
            FehlerKonzept.amKnopf(fehler.get(), weiter);
            return null;
        }
        try {
            Studiengang p = studiengaenge.profilOhneStudium(name.getText(), farbe.gewaehlt());
            for (String aus : karten == null ? new BereichKarten(gewaehlt, x -> { }).aus() : karten.aus()) {
                einstellungen.bereichSetzen(p.getId(), aus, false);
            }
            if (!studiengang.getText().isBlank() || abschluss.getValue() != null || !hochschule.getText().isBlank()) {
                studiengaenge.studienangabenSetzen(p.getId(), name.getText(), studiengang.getText(), abschluss.getValue(),
                        hochschule.getText().isBlank() ? null : hochschule.getText().strip(), null, null);
            }
            if (Abschnitt.STUDIUM.sichtbarBei(gewaehlt)) { // Runde 10: mit den Pflichtangaben ist das Studium gleich angelegt
                studiengaenge.studienzahlenSetzen(p.getId(), Formularbausteine.optionaleZahlSicher(gesamtLp.getText()),
                        Formularbausteine.optionaleZahlSicher(regelstudienzeit.getText()), null, null);
            }
            leben.stammdatenSetzen(p.getId(), s);
            Integer cm = Formularbausteine.optionaleZahlSicher(groesse.getText());
            if (cm != null || geschlecht.getValue() != null) {
                leben.koerperSetzen(p.getId(), new LebenService.Koerper(cm, null, geschlecht.getValue(), null));
            }
            entwurf.abgeschlossen(this);
            geaendert = false;
            fenster.close();
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.englisch() ? "Profile “" + name.getText().strip() + "” created." : "Profil „" + name.getText().strip() + "“ erstellt.");
            Studiengang neu = studiengaenge.alleProfile().stream().filter(x -> x.getId().equals(p.getId())).findFirst().orElse(p);
            erstellt.accept(neu);
            return neu;
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), weiter);
            return null;
        } catch (RuntimeException gescheitert) {
            // nie still: ohne Meldung sah es aus, als täte „Profil erstellen“ nichts
            FehlerKonzept.amKnopf(Sprache.t("Das Profil ließ sich nicht speichern. Versuch es noch einmal.", "The profile could not be saved. Please try again."), weiter);
            return null;
        }
    }

    boolean hatAenderungen() {
        return geaendert;
    }

    private void schliessenFragen() {
        if (entwurf.verlassen(this, hatAenderungen(), () -> Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.t("Entwurf gespeichert.", "Draft saved.")), () -> { })) {
            fenster.close();
        }
    }

    // ---------- Entwurf (ohne den Namen der Person)

    @Override
    public EntwurfService.Art art() {
        return EntwurfService.Art.NEUES_PROFIL;
    }

    @Override
    public int schritt() {
        return schritt;
    }

    @Override
    public int schritteGesamt() {
        return SCHRITTE;
    }

    @Override
    public String beschreibung() {
        return Sprache.t("Neues Profil", "New profile");
    }

    @Override
    public String entwurfAlsText() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("bereiche", String.join(",", gewaehlt));
        m.put("farbe", farbe.gewaehlt() == null ? "" : farbe.gewaehlt().toString());
        m.put("studiengang", studiengang.getText());
        m.put("abschluss", abschluss.getValue() == null ? "" : abschluss.getValue().name());
        m.put("hochschule", hochschule.getText());
        m.put("job", job.getValue() == null ? "" : job.getValue().name());
        StringBuilder b = new StringBuilder();
        m.forEach((k, v) -> b.append(k).append('=').append(v.replace("\n", " ")).append('\n'));
        return b.toString();
    }

    @Override
    public void entwurfLaden(String daten, int s) {
        try {
            Map<String, String> m = new LinkedHashMap<>();
            for (String zeile : daten.split("\n")) {
                int i = zeile.indexOf('=');
                if (i > 0) {
                    m.put(zeile.substring(0, i), zeile.substring(i + 1));
                }
            }
            gewaehlt = m.getOrDefault("bereiche", "").isBlank() ? Set.of() : Set.of(m.get("bereiche").split(","));
            farbe.setzen(m.getOrDefault("farbe", "").isBlank() ? null : Integer.valueOf(m.get("farbe")));
            studiengang.setText(m.getOrDefault("studiengang", ""));
            abschluss.setValue(m.getOrDefault("abschluss", "").isBlank() ? null : Abschluss.valueOf(m.get("abschluss")));
            hochschule.setText(m.getOrDefault("hochschule", ""));
            job.setValue(m.getOrDefault("job", "").isBlank() ? null : Stammdaten.Beschaeftigung.valueOf(m.get("job")));
            geheZuSchritt(0);
            geheZuSchritt(Math.min(s, 1)); // der Name fehlt im Entwurf: höchstens bis zu den Angaben
        } catch (RuntimeException unlesbar) {
            throw new EntwurfUnlesbar(unlesbar.getMessage());
        }
    }

    // ---------- Tests

    BereichKarten kartenFuerTest() {
        return karten;
    }

    Formularbausteine.GrundKnopf weiterFuerTest() {
        return weiter;
    }

    int schrittFuerTest() {
        return schritt;
    }

    Node inhaltFuerTest() {
        return inhalt.getChildren().get(0);
    }
}
