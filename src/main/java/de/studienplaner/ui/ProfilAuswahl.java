package de.studienplaner.ui;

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
import static de.studienplaner.ui.Formularbausteine.bestaetigen;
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
    private final Map<Long, Integer> erreichteCpJeProfil = new HashMap<>();
    // Wird nach jedem Speichern ausgeführt (z. B. Statusleiste aktualisieren).
    private final Runnable nachDemSpeichern;
    // Wird mit dem gewählten Profil aufgerufen, wenn es geöffnet werden soll.
    private final Consumer<Studiengang> profilOeffnen;

    private final TableView<Studiengang> tabelle = new TableView<>();
    private final MeldungBox meldung = Formularbausteine.meldung();
    private final VBox tabellenBereich;
    private final ProfilFormular formular;

    public ProfilAuswahl(StudiengangService service, StatistikService statistikService,
                         Runnable nachDemSpeichern, Consumer<Studiengang> profilOeffnen) {
        this.service = service;
        this.statistikService = statistikService;
        this.nachDemSpeichern = nachDemSpeichern;
        this.profilOeffnen = profilOeffnen;

        tabelleEinrichten();

        Button oeffnen = new Button("Profil öffnen");
        oeffnen.setOnAction(event -> ausgewaehltesProfilOeffnen());
        // Binding: Der Knopf ist automatisch gesperrt, solange keine Zeile ausgewählt ist.
        oeffnen.disableProperty().bind(tabelle.getSelectionModel().selectedItemProperty().isNull());

        Button neu = new Button("Neues Profil erstellen");
        neu.setOnAction(event -> zeigeFormular(true));

        // Rot, unten bei den anderen Knöpfen: löscht das gewählte Profil (gleiche Methode wie das ✕).
        Button loeschen = new Button("Profil löschen");
        loeschen.setStyle("-fx-background-color: #c62828; -fx-text-fill: white;");
        loeschen.setOnAction(event -> profilLoeschen(tabelle.getSelectionModel().getSelectedItem()));
        loeschen.disableProperty().bind(tabelle.getSelectionModel().selectedItemProperty().isNull());
        // Leeres Element mit allem freien Platz: schiebt "Profil löschen" nach rechts.
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);

        // Tabelle, Knöpfe und Meldung bilden einen Bereich, den wir als Ganzes ausblenden.
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        tabellenBereich = new VBox(10, tabelle, new HBox(10, oeffnen, neu, abstand, loeschen), meldung);
        VBox.setVgrow(tabellenBereich, Priority.ALWAYS);

        // Methodenverweise: Das Formular meldet "gespeichert" bzw. "abgebrochen" an diese Seite zurück.
        // Nach dem Löschen aus dem Formular: Formular zu, Tabelle (schon neu geladen) wieder sichtbar.
        formular = new ProfilFormular(service, statistikService, this::profilGespeichert, () -> zeigeFormular(false),
                this::profilLoeschenMitRueckfrage, () -> zeigeFormular(false));
        sichtbar(formular, false);

        setSpacing(10);
        setPadding(new Insets(15));
        getChildren().addAll(ueberschrift("Meine Profile"), tabellenBereich, formular);
        Formularbausteine.auswahlBeiLeerklickLoeschen(this, tabelle);

        tabelleAktualisieren();
    }

    /** Fenster schließen: Das offene Profilformular fragt bei Änderungen. */
    @Override
    public boolean verlassenErlaubt() {
        return !formular.isVisible() || formular.verlassenErlaubt();
    }

    /** Lädt die Profile neu aus der Datenbank. */
    public void tabelleAktualisieren() {
        List<Studiengang> profile = service.alleProfile();
        erreichteCpJeProfil.clear();
        for (Studiengang profil : profile) {
            erreichteCpJeProfil.put(profil.getId(), statistikService.statistikVon(profil.getId()).erreichteCp());
        }
        tabelle.getItems().setAll(profile);
    }

    /** Schaltet zwischen Tabelle und Formular um. */
    private void zeigeFormular(boolean formularAnzeigen) {
        sichtbar(formular, formularAnzeigen);
        sichtbar(tabellenBereich, !formularAnzeigen);
        if (formularAnzeigen) {
            meldung.setText("");
        }
    }

    private void profilGespeichert(Studiengang profil) {
        zeigeFormular(false);
        tabelleAktualisieren();
        zeigeMeldung("Profil '" + profil.getProfilName() + "' gespeichert.", Color.GREEN);
        nachDemSpeichern.run();
    }

    /** ✎: Das Formular im Bearbeiten-Modus mit den Werten dieses Profils öffnen. */
    private void profilBearbeiten(Studiengang profil) {
        formular.bearbeiten(profil);
        zeigeFormular(true);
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
        boolean bestaetigt = bestaetigen("Profil löschen",
                "Profil '" + name + "' wirklich löschen? Alle Modulbereiche, Module und Versuche "
                        + "dieses Profils werden mit gelöscht.",
                "Löschen");
        if (!bestaetigt) {
            return false;
        }
        service.profilLoeschen(profil.getId());
        tabelleAktualisieren();
        // Gleiches Runnable wie nach dem Speichern: aktualisiert die Statusleiste.
        nachDemSpeichern.run();
        zeigeMeldung("'" + name + "' gelöscht.", Color.GREEN);
        return true;
    }

    private void zeigeMeldung(String text, Color farbe) {
        meldung.setText(text);
        meldung.setTextFill(farbe);
    }

    /** Legt die Spalten der Tabelle und den Doppelklick fest. */
    private void tabelleEinrichten() {
        // Nur einfache Felder des Studiengangs, keine Module (LAZY, würde hier einen Fehler auslösen).
        tabelle.getColumns().add(spalte("Profil", Studiengang::getProfilName));
        tabelle.getColumns().add(spalte("Semester", Formularbausteine::semesterMitLage));
        tabelle.getColumns().add(zahlenSpalte("Regelstudienzeit", Studiengang::getRegelstudienzeit));
        TableColumn<Studiengang, Integer> cpSpalte =
                zahlenSpalte("CP erreicht", profil -> erreichteCpJeProfil.get(profil.getId()));
        Formularbausteine.kopfTooltip(cpSpalte, "Startwert plus CP bestandener Module.");
        tabelle.getColumns().add(cpSpalte);
        tabelle.getColumns().add(zahlenSpalte("CP gesamt", Studiengang::getGesamtCp));
        // Ganz rechts: ✎ und ✕ für jede Zeile. Methodenverweise geben an, was beim Klick passiert.
        tabelle.getColumns().add(aktionsSpalte(this::profilBearbeiten, this::profilLoeschen));

        // Die Spalten teilen sich die volle Breite und wachsen mit dem Fenster mit.
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabelle.setPlaceholder(new Label("Noch keine Profile gespeichert."));
        Formularbausteine.ausrichten(tabelle);

        // RowFactory: Für jede Zeile erzeugen wir das Zeilenobjekt selbst
        // und hängen einen Maus-Handler daran. Zwei Klicks = Profil öffnen.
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
