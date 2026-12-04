package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.LagenText;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.aktionsSpalte;
import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;
import static de.studienplaner.ui.Formularbausteine.zahlenSpalte;

/**
 * Startseite: Tabelle "Meine Profile". Ein Profil kann geöffnet, bearbeitet (✎), gelöscht (✕)
 * oder neu angelegt werden.
 * <p>
 * Das Formular für ein neues Profil erscheint erst nach Klick auf "Neues Profil erstellen",
 * und zwar statt der Tabelle. So bleibt die Seite auch bei kleinem Fenster übersichtlich.
 */
public class ProfilAuswahl extends VBox implements Verlassbar {

    private final StudiengangService service;
    private final StatistikService statistikService;
    // Erreichte CP (Startwert + bestandene Module) je Profil-Id, beim Laden der Tabelle vom
    // StatistikService geholt. Die Tabelle liest nur aus dieser Map, sie rechnet nichts.
    private final Map<Long, de.studienplaner.service.Statistik> statistikJeProfil = new HashMap<>();
    // Wird nach jedem Speichern ausgeführt (z. B. Statusleiste aktualisieren).
    private final Runnable nachDemSpeichern;
    // Wird mit dem gewählten Profil aufgerufen, wenn es geöffnet werden soll.
    private final Consumer<Studiengang> profilOeffnen;

    private final TableView<Studiengang> tabelle = new TableView<>();
    private final ProfilFormular formular;
    private final RechtspanelSteuerung<Studiengang> steuerung;
    private final TrackerFormular panelFormular = new TrackerFormular() {
        @Override
        public javafx.scene.Node knoten() {
            return formular;
        }

        @Override
        public boolean hatAenderungen() {
            return formular.hatAenderungen();
        }

        @Override
        public boolean speichern() {
            return formular.speichernOk();
        }
    };

    public ProfilAuswahl(StudiengangService service, StatistikService statistikService,
                         Runnable nachDemSpeichern, Consumer<Studiengang> profilOeffnen) {
        this.service = service;
        this.statistikService = statistikService;
        this.nachDemSpeichern = nachDemSpeichern;
        this.profilOeffnen = profilOeffnen;

        tabelleEinrichten();

        Button oeffnen = new Button(AnsichtText.PROFIL_OEFFNEN);
        oeffnen.setOnAction(event -> ausgewaehltesProfilOeffnen());
        // Binding: Der Knopf ist automatisch gesperrt, solange keine Zeile ausgewählt ist.
        oeffnen.disableProperty().bind(tabelle.getSelectionModel().selectedItemProperty().isNull());

        // Rot, unten bei den anderen Knöpfen: löscht das gewählte Profil (gleiche Methode wie das ✕).
        Button loeschen = new Button(AnsichtText.PROFIL_LOESCHEN);
        loeschen.setStyle("-fx-background-color: -token-fehler; -fx-text-fill: -token-auf-farbe;");
        loeschen.setOnAction(event -> profilLoeschen(tabelle.getSelectionModel().getSelectedItem()));
        loeschen.disableProperty().bind(tabelle.getSelectionModel().selectedItemProperty().isNull());
        // Leeres Element mit allem freien Platz: schiebt "Profil löschen" nach rechts.
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);

        // Rechts: Statistik des gewählten Profils (ohne Auswahl die Übersicht); "erstellen" und ✎ zeigen das Formular.
        steuerung = new RechtspanelSteuerung<>(tabelle, Studiengang::getId,
                () -> PanelInhalte.profilUebersicht(tabelle.getItems().size(), this::neuesProfil),
                p -> statistikJeProfil.containsKey(p.getId())
                        ? PanelInhalte.profil(p, statistikJeProfil.get(p.getId()), this::neuesProfil)
                        : PanelInhalte.profilUebersicht(tabelle.getItems().size(), this::neuesProfil));
        formular = new ProfilFormular(service, statistikService, this::profilGespeichert, steuerung::beenden,
                this::profilLoeschenMitRueckfrage, steuerung::beenden);
        steuerung.beiAuswahlBearbeiten(this::profilBearbeiten); // Runde 13c: Master-Detail

        VBox.setVgrow(tabelle, Priority.ALWAYS);
        VBox links = new VBox(10, tabelle, new HBox(10, oeffnen, abstand, loeschen));
        HBox.setHgrow(links, Priority.ALWAYS);
        HBox inhalt = new HBox(10, links, steuerung.rechts());
        VBox.setVgrow(inhalt, Priority.ALWAYS);

        setSpacing(10);
        setPadding(new Insets(15));
        getChildren().addAll(ueberschrift(Sprache.t("Meine Profile", "My profiles")), inhalt);
        Formularbausteine.auswahlBeiLeerklickLoeschen(this, tabelle);

        tabelleAktualisieren();
    }

    /** Fenster schließen: Das offene Profilformular fragt bei Änderungen. */
    @Override
    public boolean verlassenErlaubt() {
        return steuerung.verlassenOk();
    }

    /** Lädt die Profile neu aus der Datenbank. */
    public void tabelleAktualisieren() {
        List<Studiengang> profile = service.alleProfile();
        statistikJeProfil.clear();
        for (Studiengang profil : profile) {
            statistikJeProfil.put(profil.getId(), statistikService.statistikVon(profil.getId()));
        }
        steuerung.laden(profile);
        lagenWarnen(profile);
    }

    // Profil -> Anzahl der Module, für die schon gewarnt wurde (einmal je Start und Profil, solange sich die Zahl nicht ändert)
    private static final java.util.Map<Long, Integer> GEWARNT = new java.util.HashMap<>();

    /** Für Tests: Es wurde noch für kein Profil gewarnt. */
    static void gewarntZuruecksetzen() {
        GEWARNT.clear();
    }

    /**
     * Beim Laden: Passen Versuche eines Profils mit Studienbeginn nicht zur Lage des 1. Fachsemesters, steht eine orange Warnung im
     * Statusband. Es wird nichts verschoben oder geändert; der Nutzer löst es unter "Profil bearbeiten".
     */
    private void lagenWarnen(List<Studiengang> profile) {
        java.util.Map<String, List<String>> neu = new java.util.LinkedHashMap<>();
        for (Studiengang profil : profile) {
            List<String> module = service.moduleOhneLagenpassung(profil.getId());
            Integer vorher = GEWARNT.put(profil.getId(), module.size());
            if (!module.isEmpty() && (vorher == null || vorher != module.size())) {
                neu.put(profil.getProfilName(), module);
            }
        }
        if (!neu.isEmpty()) {
            Statusband.zeigen(MeldungBox.Typ.WARNUNG, neu.entrySet().stream()
                    .map(e -> LagenText.moduleOhneLage(e.getKey(), e.getValue())).collect(java.util.stream.Collectors.joining(" ")));
        }
    }

    private void profilGespeichert(Studiengang profil) {
        steuerung.beenden();
        tabelleAktualisieren();
        zeigeMeldung(Sprache.t("Profil '", "Profile '") + profil.getProfilName() + Sprache.t("' gespeichert.", "' saved."), Color.GREEN);
        nachDemSpeichern.run();
    }

    /** ✎: Das Formular im Bearbeiten-Modus mit den Werten dieses Profils öffnen. */
    private void profilBearbeiten(Studiengang profil) {
        if (!steuerung.darfOeffnen(profil.getId())) {
            return;
        }
        formular.bearbeiten(profil);
        steuerung.zeigeFormular(panelFormular, profil.getId());
    }

    // Runde 9 (6a): „Neues Profil erstellen“ öffnet das Onboarding-Fenster (null = altes Formular rechts, nur in schmalen Tests)
    private Runnable onboarding;

    void onboardingSetzen(Runnable oeffnen) {
        onboarding = oeffnen;
    }

    /** Neu zeichnen, nachdem das Onboarding ein Profil angelegt hat. */
    void neuLaden() {
        tabelleAktualisieren();
    }

    /** "Profil erstellen" im rechten Feld: das Onboarding (Runde 9), ohne es das leere Formular. */
    private void neuesProfil() {
        if (onboarding != null) {
            onboarding.run();
            return;
        }
        if (!steuerung.darfOeffnen(null)) {
            return;
        }
        formular.neu();
        steuerung.zeigeFormular(panelFormular, null);
    }

    // Umhüllt das bewusste Löschen eines Profils (das Hauptfenster passt dabei den Höchststand in stand.txt an); ohne Hüllen läuft es einfach.
    private java.util.function.Consumer<Runnable> loeschUmhuellung = Runnable::run;

    void loeschUmhuellung(java.util.function.Consumer<Runnable> umhuellung) {
        this.loeschUmhuellung = umhuellung;
    }

    /** ✕ in der Tabelle: löschen mit Rückfrage; einen Fehler des Services hier rot anzeigen. */
    private void profilLoeschen(Studiengang profil) {
        try {
            profilLoeschenMitRueckfrage(profil);
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /**
     * Die einzige Lösch-Methode für Profile: Rückfrage, löschen, Tabelle und Statusleiste
     * neu, grüne Meldung. Benutzt vom ✕, vom Knopf "Profil löschen" unter der Tabelle und im Formular
     * (auch im Formular, das über die Kachel "Profil bearbeiten" geöffnet wird).
     *
     * @return true, wenn gelöscht wurde; false, wenn die Rückfrage abgebrochen wurde
     * @throws IllegalArgumentException wenn der Service das Löschen verweigert
     */
    public boolean profilLoeschenMitRueckfrage(Studiengang profil) {
        String name = profil.getProfilName();
        boolean bestaetigt = Formularbausteine.loeschen(de.studienplaner.service.RueckfrageText.profilLoeschen(name));
        if (!bestaetigt) {
            return false;
        }
        loeschUmhuellung.accept(() -> service.profilLoeschen(profil.getId()));
        if (java.util.Objects.equals(steuerung.bearbeiteteId(), profil.getId())) {
            steuerung.beenden();
        }
        tabelleAktualisieren();
        // Gleiches Runnable wie nach dem Speichern: aktualisiert die Statusleiste.
        nachDemSpeichern.run();
        zeigeMeldung("'" + name + "' gelöscht.", Color.GREEN);
        return true;
    }

    /** Erfolge und Fehler stehen im Statusband. */
    private void zeigeMeldung(String text, Color farbe) {
        Statusband.zeigen(farbe == Color.RED ? MeldungBox.Typ.FEHLER : MeldungBox.Typ.ERFOLG, text);
    }

    /** Legt die Spalten der Tabelle und den Doppelklick fest. */
    private void tabelleEinrichten() {
        // Nur einfache Felder des Studiengangs, keine Module (LAZY, würde hier einen Fehler auslösen).
        // Runde 9: der Name der Person (alte Profile: der Studiengang); gleicher Name zweimal: grau die Hochschule bzw. der Studiengang darunter
        TableColumn<Studiengang, String> profilSpalte = spalte(Sprache.t("Profil", "Profile"), de.studienplaner.service.ProfilName::kopf);
        profilSpalte.setCellFactory(s -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(String name, boolean leer) {
                super.updateItem(name, leer);
                Studiengang p = leer || getTableRow() == null ? null : getTableRow().getItem();
                String zweite = p == null ? null : de.studienplaner.service.ProfilName.zweiteZeile(p, tabelle.getItems());
                if (p == null || zweite == null) {
                    setGraphic(null);
                    setText(leer ? null : name);
                    return;
                }
                Label unten = new Label(zweite);
                unten.getStyleClass().add("profil-zweite-zeile");
                setText(null);
                setGraphic(new javafx.scene.layout.VBox(0, new Label(name), unten));
            }
        });
        tabelle.getColumns().add(profilSpalte);
        tabelle.getColumns().add(spalte(Sprache.t("Semester", "Semester"), Formularbausteine::semesterMitLage));
        tabelle.getColumns().add(zahlenSpalte(Sprache.t("Regelstudienzeit", "Standard period"),Studiengang::getRegelstudienzeit));
        TableColumn<Studiengang, Integer> cpSpalte =
                zahlenSpalte(Leistungseinheit.text(Sprache.t("{LP} erreicht", "{LP} earned")), profil -> statistikJeProfil.get(profil.getId()).erreichteCp());
        Formularbausteine.kopfTooltip(cpSpalte, Leistungseinheit.text(Sprache.t("Startwert plus {LP} bestandener Module.", "Starting value plus {LP} of passed modules.")));
        tabelle.getColumns().add(cpSpalte);
        tabelle.getColumns().add(zahlenSpalte(Leistungseinheit.text(Sprache.t("{LP} gesamt", "{LP} total")),Studiengang::getGesamtCp));
        // Ganz rechts: ✎ und ✕ für jede Zeile. Methodenverweise geben an, was beim Klick passiert.
        tabelle.getColumns().add(aktionsSpalte(this::profilBearbeiten, this::profilLoeschen));

        // Die Spalten teilen sich die volle Breite und wachsen mit dem Fenster mit.
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabelle.setPlaceholder(new Label(AnsichtText.NOCH_KEINE_PROFILE_GESPEICHERT_KLICKE));
        Formularbausteine.ausrichten(tabelle);

        // RowFactory: Für jede Zeile erzeugen wir das Zeilenobjekt selbst
        // und hängen einen Maus-Handler daran. Zwei Klicks = Profil öffnen (wie der Knopf "Öffnen"); bearbeiten: ✎.
        tabelle.setRowFactory(t -> {
            TableRow<Studiengang> zeile = new TableRow<>();
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    profilOeffnen.accept(zeile.getItem());
                }
            });
            return zeile;
        });
    }

    private void ausgewaehltesProfilOeffnen() {
        Studiengang ausgewaehlt = tabelle.getSelectionModel().getSelectedItem();
        if (ausgewaehlt != null) {
            profilOeffnen.accept(ausgewaehlt);
        }
    }
}
