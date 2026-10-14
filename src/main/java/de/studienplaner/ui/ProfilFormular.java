package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.Statistik;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

import java.util.function.Consumer;
import java.util.function.Predicate;

import static de.studienplaner.ui.Formularbausteine.cpUebersichtZeigen;
import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.startwertFeld;
import static de.studienplaner.ui.Formularbausteine.formularKnoepfe;
import static de.studienplaner.ui.Formularbausteine.formularRaster;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;
import static de.studienplaner.ui.Formularbausteine.zahl;
import static de.studienplaner.ui.Formularbausteine.zahlenSpinner;

/**
 * Formular zum Anlegen oder Bearbeiten eines Profils (nur das Formular, ohne Tabelle).
 * <p>
 * Das Formular sammelt nur Eingaben. Ob sie gültig sind, entscheidet der StudiengangService.
 * Was nach "Speichern" oder "Abbrechen" passiert, bestimmt die aufrufende Ansicht.
 * Gleiches Muster wie in ModulbereichAnsicht: Id gesetzt = Modus "Bearbeiten", null = "Neu".
 */
public class ProfilFormular extends VBox {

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

    private final TextField name = new TextField();
    // Optional, nur für die Begrüßung im Menü ("Hallo …!").
    private final TextField nutzerName = new TextField();
    private final ComboBox<Abschluss> abschluss = new ComboBox<>();
    private final Spinner<Integer> aktuellesSemester = zahlenSpinner(1, 20, 1);
    private final Spinner<Integer> gesamtCp = zahlenSpinner(1, 400, 180);
    private final Spinner<Integer> regelstudienzeit = zahlenSpinner(1, 20, 6);
    private final Spinner<Integer> erreichteCp = zahlenSpinner(0, 400, 0);
    private final Label cpUebersicht = new Label();
    private final Spinner<Integer> erlaubteVersuche = zahlenSpinner(1, 10, 4);
    private final Label meldung = new Label();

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
        this.service = service;
        this.statistikService = statistikService;
        this.gespeichert = gespeichert;
        this.abgebrochen = abgebrochen;
        this.loeschen = loeschen;
        this.geloescht = geloescht;

        name.setPromptText("z. B. Wirtschaftsinformatik");
        nutzerName.setPromptText("optional, für die Begrüßung");
        abschluss.getItems().addAll(Abschluss.values());
        abschluss.setPromptText("Bitte wählen");
        abschluss.setConverter(new AbschlussAnzeige());
        winter.setToggleGroup(lageGruppe);
        sommer.setToggleGroup(lageGruppe);
        winter.setSelected(true); // Neu: Wintersemester ist vorausgewählt

        GridPane raster = formularRaster();
        raster.addRow(0, new Label("Dein Name"), nutzerName);
        raster.addRow(1, new Label("Studiengang"), name);
        raster.addRow(2, new Label("Abschluss"), abschluss);
        raster.addRow(3, new Label("1. Fachsemester"), new HBox(15, winter, sommer));
        raster.addRow(4, new Label("Aktuelles Semester"), aktuellesSemester);
        raster.addRow(5, new Label("Gesamt-CP"), gesamtCp);
        raster.addRow(6, new Label("Regelstudienzeit (Semester)"), regelstudienzeit);
        // Feld mit grauem Hilfetext darunter; die Übersichtszeile füllt bearbeiten().
        raster.addRow(7, new Label("Bereits erreichte CP"), startwertFeld(erreichteCp, cpUebersicht));
        raster.addRow(8, new Label("Erlaubte Prüfungsversuche pro Modul"), erlaubteVersuche);

        setSpacing(10);
        getChildren().addAll(formularUeberschrift, raster, knopfBereich, meldung);
        setzeModus(null);
    }

    /**
     * Füllt das Formular mit den Werten eines Profils und schaltet in den Modus "Bearbeiten".
     * Nur einfache Felder, kein getModule()/getModulbereiche() (LAZY).
     */
    public void bearbeiten(Studiengang profil) {
        name.setText(profil.getName());
        nutzerName.setText(profil.getNutzerName() == null ? "" : profil.getNutzerName());
        abschluss.setValue(profil.getAbschluss());
        aktuellesSemester.getValueFactory().setValue(profil.getAktuellesSemester());
        gesamtCp.getValueFactory().setValue(profil.getGesamtCp());
        regelstudienzeit.getValueFactory().setValue(profil.getRegelstudienzeit());
        erreichteCp.getValueFactory().setValue(profil.getErreichteCp());
        erlaubteVersuche.getValueFactory().setValue(profil.getErlaubteVersuche());
        // Den gespeicherten Wert auswählen; die ToggleGroup wählt den anderen Knopf ab.
        (profil.getErsteSemesterLage() == Semesterlage.SOMMER ? sommer : winter).setSelected(true);
        // Zahlen aus dem StatistikService (readOnly-Transaktion); das Formular rechnet nichts.
        Statistik statistik = statistikService.statistikVon(profil.getId());
        cpUebersichtZeigen(cpUebersicht, statistik.modulCp(), statistik.erreichteCp(), statistik.gesamtCp());
        meldung.setText("");
        setzeModus(profil);
    }

    /**
     * Passt Überschrift und Knopfzeile an den Modus an (profil = null bedeutet "Neu").
     * Den roten Knopf "Profil löschen" gibt es nur beim Bearbeiten.
     */
    private void setzeModus(Studiengang profil) {
        bearbeitetesProfil = profil;
        boolean bearbeiten = profil != null;
        formularUeberschrift.setText(bearbeiten ? "Profil bearbeiten" : "Neues Profil");
        knopfBereich.getChildren().setAll(formularKnoepfe(this::speichern, this::abbrechen,
                bearbeiten ? this::loeschenGeklickt : null, "Profil löschen"));
    }

    private void abbrechen() {
        zuruecksetzen();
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

    /** Liest die Eingaben und ruft je nach Modus "anlegen" oder "ändern" im Service auf. */
    private void speichern() {
        try {
            Studiengang profil;
            if (bearbeitetesProfil == null) {
                profil = service.profilAnlegen(name.getText(), abschluss.getValue(),
                        zahl(aktuellesSemester), zahl(gesamtCp), zahl(regelstudienzeit),
                        zahl(erreichteCp), zahl(erlaubteVersuche), gewaehlteLage(), nutzerName.getText());
            } else {
                profil = service.profilAendern(bearbeitetesProfil.getId(), name.getText(), abschluss.getValue(),
                        zahl(aktuellesSemester), zahl(gesamtCp), zahl(regelstudienzeit),
                        zahl(erreichteCp), zahl(erlaubteVersuche), gewaehlteLage(), nutzerName.getText());
            }

            zuruecksetzen();
            // Das vom Service zurückgegebene Objekt ist der aktuelle Stand aus der Datenbank.
            gespeichert.accept(profil);
        } catch (IllegalArgumentException fehler) {
            // Der Service hat die Eingabe abgelehnt: Meldung zeigen, Felder stehen lassen.
            meldung.setText(fehler.getMessage());
            meldung.setTextFill(Color.RED);
        }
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
        aktuellesSemester.getValueFactory().setValue(1);
        gesamtCp.getValueFactory().setValue(180);
        regelstudienzeit.getValueFactory().setValue(6);
        erreichteCp.getValueFactory().setValue(0);
        erlaubteVersuche.getValueFactory().setValue(4);
        meldung.setText("");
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
