package de.studienplaner.ui;

import de.studienplaner.service.ImportText;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.ProfilEingabe;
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
import javafx.scene.control.ToggleGroup;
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
    private final Label cpUebersicht = new Label();
    private final TextField erlaubteVersuche = zahlenFeld(4);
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
        this(service, statistikService, gespeichert, abgebrochen, loeschen, geloescht, null, null);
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
        this(null, null, p -> { }, zurueck, p -> false, () -> { }, vorbelegung, bestaetigt);
        this.importPruefen = pruefen;
    }

    private ProfilFormular(StudiengangService service, StatistikService statistikService,
                           Consumer<Studiengang> gespeichert, Runnable abgebrochen,
                           Predicate<Studiengang> loeschen, Runnable geloescht,
                           ProfilEingabe vorbelegung, Consumer<ProfilEingabe> bestaetigt) {
        this.importBestaetigt = bestaetigt;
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

        // Schmal (das Formular steht im rechten Feld, 320 px): die Beschriftung steht über dem Feld.
        abschluss.setMaxWidth(Double.MAX_VALUE);
        VBox raster = new VBox(8, KalenderFormular.feld("Dein Name", nutzerName),
                KalenderFormular.feld("Studiengang", name), KalenderFormular.feld("Abschluss", abschluss),
                KalenderFormular.feld("1. Fachsemester", new HBox(10, winter, sommer)),
                KalenderFormular.feld("Aktuelles Semester", aktuellesSemester),
                KalenderFormular.feld(Leistungseinheit.text("Gesamt-{LP}"), gesamtCp),
                KalenderFormular.feld("Regelstudienzeit (Semester)", regelstudienzeit),
                // Feld mit grauem Hilfetext darunter; die Übersichtszeile füllt bearbeiten().
                KalenderFormular.feld(Leistungseinheit.text("Bereits erreichte {LP}"), startwertFeld(erreichteCp, cpUebersicht)),
                KalenderFormular.feld("Erlaubte Prüfungsversuche pro Modul", erlaubteVersuche));

        setSpacing(10);
        getChildren().addAll(formularUeberschrift, raster, knopfBereich, meldung);
        // Speichern bleibt gesperrt, bis die Pflichtfelder da sind (Pflichtfelder).
        name.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        abschluss.valueProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        for (TextField zahlenFeld : java.util.List.of(aktuellesSemester, gesamtCp, regelstudienzeit, erlaubteVersuche)) {
            zahlenFeld.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        }
        setzeModus(null);
        if (vorbelegung != null) {
            vorbelegen(vorbelegung);
        }
        zustand.merken(stand());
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
                regelstudienzeit.getText(), erreichteCp.getText(), erlaubteVersuche.getText());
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
        // Zahlen aus dem StatistikService (readOnly-Transaktion); das Formular rechnet nichts.
        Statistik statistik = statistikService.statistikVon(profil.getId());
        cpUebersichtZeigen(cpUebersicht, statistik.modulCp(), statistik.erreichteCp(), statistik.gesamtCp());
        meldung.setText("");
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
            Studiengang profil;
            if (bearbeitetesProfil == null) {
                profil = service.profilAnlegen(name.getText(), abschluss.getValue(),
                        zahl(aktuellesSemester), zahl(gesamtCp), zahl(regelstudienzeit),
                        zahlOderNull(erreichteCp), zahl(erlaubteVersuche), gewaehlteLage(), nutzerName.getText());
            } else {
                profil = service.profilAendern(bearbeitetesProfil.getId(), name.getText(), abschluss.getValue(),
                        zahl(aktuellesSemester), zahl(gesamtCp), zahl(regelstudienzeit),
                        zahlOderNull(erreichteCp), zahl(erlaubteVersuche), gewaehlteLage(), nutzerName.getText());
            }

            zuruecksetzen();
            // Das vom Service zurückgegebene Objekt ist der aktuelle Stand aus der Datenbank.
            gespeichert.accept(profil);
            return true;
        } catch (IllegalArgumentException fehler) {
            // Der Service hat die Eingabe abgelehnt: Meldung zeigen, Felder stehen lassen.
            meldung.setText(fehler.getMessage());
            meldung.setTextFill(Color.RED);
            return false;
        }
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
