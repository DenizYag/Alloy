package de.studienplaner.ui;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.VersuchZeile;
import de.studienplaner.service.Warnstufe;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.aktionsSpalte;
import static de.studienplaner.ui.Formularbausteine.bestaetigen;
import static de.studienplaner.ui.Formularbausteine.formularKnoepfe;
import static de.studienplaner.ui.Formularbausteine.formularRaster;
import static de.studienplaner.ui.Formularbausteine.nummernSpalte;
import static de.studienplaner.ui.Formularbausteine.semesterMitLage;
import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;
import static de.studienplaner.ui.Formularbausteine.zahl;
import static de.studienplaner.ui.Formularbausteine.zahlenSpinner;

/**
 * Versuche eines Moduls: Kopfzeile, Tabelle aller Versuche (mit ✎ und ✕) und Aktionen.
 * <p>
 * Die Ansicht kennt nur DTOs (ModulZeile, VersuchZeile) und ruft nur den ModulService auf.
 * Alle Regeln prüft der Service; Fehler erscheinen rot, das Formular bleibt stehen.
 * Jede Service-Methode gibt eine aktuelle ModulZeile zurück: Damit wird die Seite erneuert.
 */
public class VersuchAnsicht extends VBox {

    /** Welche Aktion das Formular gerade ausführt. */
    private enum Aktion { FEHLVERSUCH, BESTANDEN, NOTE_KORRIGIEREN, VERSUCH_BEARBEITEN, NACHTRAGEN }

    // Kommentare in der Tabelle werden nach so vielen Zeichen abgeschnitten (Tooltip zeigt alles).
    private static final int KOMMENTAR_KURZ = 40;
    // Anzeige für Versuche ohne Semester (vor der App nachgetragen).
    private static final String UNBEKANNT = "unbekannt";

    private final ModulService modulService;
    private final Studiengang studiengang;
    private ModulZeile modul;

    // --- Kopfzeile ---
    private final Label titel = ueberschrift("");
    private final Label details = new Label();
    private final Label versuchsInfo = new Label();

    // --- Tabelle ---
    private final TableView<VersuchZeile> tabelle = new TableView<>();

    // --- Aktionsknöpfe unter der Tabelle ---
    private final Button fehlversuchKnopf = new Button("Fehlversuch eintragen");
    private final Button bestandenKnopf = new Button("Bestanden eintragen");
    private final Button noteKnopf = new Button("Note korrigieren");
    private final Button nachtragenKnopf = new Button("Früheren Fehlversuch nachtragen");
    private final Label planungsHinweis = new Label(
            "Das Modul ist nicht eingeplant. Ergebnisse lassen sich erst eintragen, wenn es in "
                    + "einem Semester eingeplant ist (Einplanen kommt im Planer, Schritt 3.4).");
    private final HBox knoepfe = new HBox(8, fehlversuchKnopf, bestandenKnopf, noteKnopf, nachtragenKnopf);

    // --- Formular für die gewählte Aktion ---
    private final Label formularTitel = new Label();
    private final ToggleGroup ergebnisGruppe = new ToggleGroup();
    private final RadioButton nichtBestandenWahl = new RadioButton("Nicht bestanden");
    private final RadioButton bestandenWahl = new RadioButton("Bestanden");
    private final Label ergebnisLabel = new Label("Ergebnis");
    private final HBox ergebnisAuswahl = new HBox(15, nichtBestandenWahl, bestandenWahl);
    private final TextField note = new TextField();
    private final Label noteLabel = new Label("Note");
    private final Spinner<Integer> anzahl = zahlenSpinner(1, 3, 1);
    private final Label anzahlLabel = new Label("Anzahl");
    private final TextArea kommentar = new TextArea();
    private final Label zaehler = new Label();
    private final Label kommentarLabel = new Label("Kommentar");
    private final VBox kommentarBox = new VBox(2, kommentar, zaehler);
    private final VBox formular;
    private Aktion aktion;
    // Der Versuch, der mit ✎ bearbeitet wird (nur bei Aktion VERSUCH_BEARBEITEN).
    private VersuchZeile bearbeiteterVersuch;
    // Platz für die Knopfzeile (Speichern, Abbrechen, ggf. Versuch löschen).
    private final VBox knopfBereich = new VBox();

    private final Label meldung = new Label();

    /**
     * @param modul           die Zeile aus der Modultabelle (Startwerte für die Kopfzeile)
     * @param zurueckText     Beschriftung des Zurück-Knopfs, z. B. "Zurück zu den Modulen"
     * @param zurueck         wird beim Klick auf den Zurück-Knopf ausgeführt
     * @param modulBearbeiten öffnet das Bearbeiten-Formular der ModulAnsicht für dieses Modul;
     *                        null = Knopf "Modul bearbeiten" wird nicht angezeigt (z. B. im Planer)
     */
    public VersuchAnsicht(ModulService modulService, Studiengang studiengang, ModulZeile modul,
                          String zurueckText, Runnable zurueck, Consumer<ModulZeile> modulBearbeiten) {
        this.modulService = modulService;
        this.studiengang = studiengang;
        this.modul = modul;

        Button zurueckKnopf = new Button(zurueckText);
        zurueckKnopf.setOnAction(event -> zurueck.run());
        // Gibt die aktuelle ModulZeile weiter (nach Aktionen ist sie neuer als die aus der Tabelle).
        Button modulBearbeitenKnopf = new Button("Modul bearbeiten");
        if (modulBearbeiten != null) {
            modulBearbeitenKnopf.setOnAction(event -> modulBearbeiten.accept(this.modul));
        } else {
            sichtbar(modulBearbeitenKnopf, false);
        }

        tabelleEinrichten();
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        fehlversuchKnopf.setOnAction(event -> oeffneFormular(Aktion.FEHLVERSUCH));
        bestandenKnopf.setOnAction(event -> oeffneFormular(Aktion.BESTANDEN));
        noteKnopf.setOnAction(event -> oeffneFormular(Aktion.NOTE_KORRIGIEREN));
        nachtragenKnopf.setOnAction(event -> oeffneFormular(Aktion.NACHTRAGEN));
        planungsHinweis.setWrapText(true);
        planungsHinweis.setStyle("-fx-text-fill: #444444;");

        formular = formularBauen();
        sichtbar(formular, false);

        setSpacing(10);
        getChildren().addAll(new HBox(10, zurueckKnopf, modulBearbeitenKnopf), titel, details,
                versuchsInfo, tabelle, planungsHinweis, knoepfe, formular, meldung);

        aktualisieren(modul);
    }

    // ---------- Kopfzeile und Tabelle ----------

    /** Übernimmt eine neue ModulZeile (vom Service) und lädt die Versuche neu. */
    private void aktualisieren(ModulZeile neu) {
        modul = neu;
        titel.setText(modul.name());
        String bereich = modul.bereichName() == null ? "kein Bereich" : modul.bereichName();
        String text = modul.creditPoints() + " CP   |   Bereich: " + bereich
                + "   |   Status: " + modul.status().getAnzeigename();
        if (modul.note() != null) {
            text += "   |   Note: " + Notenformat.formatieren(modul.note());
        }
        details.setText(text);
        versuchsInfo.setText(versuchsInfoText());

        tabelle.getItems().setAll(modulService.versuche(modul.id()));
        knoepfeAnpassen();
    }

    /**
     * Text zu den Versuchen, nur aus Werten der ModulZeile (keine eigene Zählung):
     * z. B. "Versuch Nr. 2 von 4, bisher 1 Fehlversuche, geplant in Semester 2 (SoSe)".
     */
    private String versuchsInfoText() {
        if (modul.status() == ModulStatus.BESTANDEN || modul.warnstufe() == Warnstufe.AUFGEBRAUCHT) {
            // "bestanden" bzw. "endgültig nicht bestanden" kommt fertig aus dem Service.
            return modul.versuchText() + ", bisher " + modul.fehlversuche() + " Fehlversuche";
        }
        String text = "Versuch Nr. " + modul.versuchNummer() + " von " + modul.maxVersuche()
                + ", bisher " + modul.fehlversuche() + " Fehlversuche";
        if (modul.warnstufe() == Warnstufe.LETZTER_VERSUCH) {
            text += " (letzter Versuch)";
        }
        Integer geplant = modul.geplantesSemester();
        text += geplant == null ? ", nicht eingeplant" : ", geplant in " + semesterMitLage(studiengang, geplant);
        return text;
    }

    /** Zeigt nur die Knöpfe, die beim aktuellen Stand des Moduls Sinn ergeben. */
    private void knoepfeAnpassen() {
        boolean bestanden = modul.status() == ModulStatus.BESTANDEN;
        boolean offen = !bestanden && modul.warnstufe() != Warnstufe.AUFGEBRAUCHT;
        boolean eingeplant = modul.geplantesSemester() != null;

        sichtbar(fehlversuchKnopf, offen && eingeplant);
        sichtbar(bestandenKnopf, offen && eingeplant);
        sichtbar(planungsHinweis, offen && !eingeplant);
        sichtbar(noteKnopf, bestanden);
        sichtbar(nachtragenKnopf, offen);
    }

    private void tabelleEinrichten() {
        tabelle.getColumns().add(nummernSpalte("Nr."));
        tabelle.getColumns().add(semesterSpalte());
        tabelle.getColumns().add(spalte("Ergebnis", VersuchAnsicht::ergebnisText));
        tabelle.getColumns().add(spalte("Note", VersuchAnsicht::noteSpaltenText));
        tabelle.getColumns().add(kommentarSpalte());
        // Ganz rechts: ✎ öffnet das Formular für diesen Versuch, ✕ löscht ihn nach Rückfrage.
        tabelle.getColumns().add(aktionsSpalte(this::versuchBearbeiten, this::versuchLoeschen));
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabelle.setPlaceholder(new Label("Noch keine Versuche."));

        // Doppelklick auf eine Versuchszeile: dieselbe Methode wie ✎.
        // isEmpty(): leere Zeilen unter dem letzten Versuch lösen nichts aus.
        tabelle.setRowFactory(t -> {
            TableRow<VersuchZeile> zeile = new TableRow<>();
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    versuchBearbeiten(zeile.getItem());
                }
            });
            return zeile;
        });
    }

    /** "Semester 2 (SoSe)"; ohne Semester "unbekannt" mit erklärendem Tooltip. */
    private TableColumn<VersuchZeile, String> semesterSpalte() {
        TableColumn<VersuchZeile, String> spalte = spalte("Semester", this::semesterText);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                setTooltip(!leer && UNBEKANNT.equals(text)
                        ? new Tooltip("Früherer Versuch, das Semester wurde nicht erfasst.") : null);
            }
        });
        return spalte;
    }

    private String semesterText(VersuchZeile versuch) {
        return versuch.semester() == null ? UNBEKANNT : semesterMitLage(studiengang, versuch.semester());
    }

    private static String ergebnisText(VersuchZeile versuch) {
        return versuch.ergebnis().getAnzeigename();
    }

    private static String noteSpaltenText(VersuchZeile versuch) {
        return Notenformat.formatieren(versuch.note());
    }

    /** Kommentar gekürzt in der Zelle, voller Text im Tooltip. */
    private static TableColumn<VersuchZeile, String> kommentarSpalte() {
        TableColumn<VersuchZeile, String> spalte = spalte("Kommentar", VersuchZeile::kommentar);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                if (leer || text == null) {
                    setText(null);
                    setTooltip(null);
                } else {
                    // Nur die erste Zeile, höchstens KOMMENTAR_KURZ Zeichen, dann "…".
                    String ersteZeile = text.lines().findFirst().orElse("");
                    boolean gekuerzt = ersteZeile.length() > KOMMENTAR_KURZ || !ersteZeile.equals(text);
                    String kurz = ersteZeile.length() > KOMMENTAR_KURZ
                            ? ersteZeile.substring(0, KOMMENTAR_KURZ) : ersteZeile;
                    setText(gekuerzt ? kurz + " …" : kurz);
                    setTooltip(new Tooltip(text));
                }
            }
        });
        return spalte;
    }

    // ---------- ✎ und ✕ in der Versuchstabelle ----------

    /** ✎: Formular für genau diesen Versuch öffnen. */
    private void versuchBearbeiten(VersuchZeile versuch) {
        bearbeiteterVersuch = versuch;
        oeffneFormular(Aktion.VERSUCH_BEARBEITEN);
    }

    /** ✕ in der Tabelle: löschen mit Rückfrage, grüne oder rote Meldung. */
    private void versuchLoeschen(VersuchZeile versuch) {
        try {
            if (versuchLoeschenMitRueckfrage(versuch)) {
                zeigeMeldung("Versuch gelöscht.", Color.GREEN);
            }
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /**
     * Knopf "Versuch löschen" im Formular: gleiche Methode wie ✕. Danach Formular zu,
     * Versuchsseite neu. Verweigert der Service (z. B. geplanter Versuch), bleibt das
     * Formular offen; die rote Meldung erscheint direkt darunter.
     */
    private void versuchAusFormularLoeschen() {
        try {
            if (versuchLoeschenMitRueckfrage(bearbeiteterVersuch)) {
                schliesseFormular();
                zeigeMeldung("Versuch gelöscht.", Color.GREEN);
            }
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /**
     * Die einzige Lösch-Methode für Versuche: Rückfrage (Standard "Abbrechen"), löschen,
     * Kopfzeile und Tabelle neu laden. Die Regeln prüft der Service.
     *
     * @return true, wenn gelöscht wurde; false, wenn die Rückfrage abgebrochen wurde
     * @throws IllegalArgumentException wenn der Service das Löschen verweigert
     */
    private boolean versuchLoeschenMitRueckfrage(VersuchZeile versuch) {
        // Text aus der VersuchZeile: Bei einem eingeplanten Versuch das Semester nennen.
        String text;
        if (versuch.ergebnis() == Versuchsergebnis.GEPLANT && versuch.semester() != null) {
            text = "Der Versuch ist im " + versuch.semester() + ". Semester eingeplant. "
                    + "Löschen nimmt ihn aus dem Planer. Wirklich löschen?";
        } else {
            // Nr. wie in der Tabelle: Position in der Liste, beginnend bei 1.
            int nummer = tabelle.getItems().indexOf(versuch) + 1;
            text = "Versuch Nr. " + nummer + " wirklich löschen? Der Status des Moduls wird danach neu berechnet.";
        }
        if (!bestaetigen("Versuch löschen", text, "Löschen")) {
            return false;
        }
        aktualisieren(modulService.versuchLoeschen(versuch.id()));
        return true;
    }

    // ---------- Formular ----------

    private VBox formularBauen() {
        note.setPromptText("z. B. 1,7");
        kommentar.setPromptText("optional");
        kommentar.setPrefRowCount(3);
        kommentar.setWrapText(true);
        // Zähler "x / 500": Ein Listener setzt den Text bei jeder Änderung (kein bind).
        kommentar.textProperty().addListener((eigenschaft, vorher, jetzt) -> zaehlerAktualisieren());
        zaehler.setStyle("-fx-font-size: 11px;");

        nichtBestandenWahl.setToggleGroup(ergebnisGruppe);
        bestandenWahl.setToggleGroup(ergebnisGruppe);
        // Beim Umschalten des Ergebnisses das Notenfeld ein- oder ausblenden.
        ergebnisGruppe.selectedToggleProperty().addListener((eigenschaft, vorher, jetzt) -> notenfeldAnpassen());

        GridPane raster = formularRaster();
        raster.addRow(0, ergebnisLabel, ergebnisAuswahl);
        raster.addRow(1, noteLabel, note);
        raster.addRow(2, anzahlLabel, anzahl);
        raster.addRow(3, kommentarLabel, kommentarBox);

        formularTitel.setStyle("-fx-font-weight: bold;");
        // Die Knopfzeile füllt oeffneFormular() je nach Aktion (Löschen nur beim Bearbeiten).
        return new VBox(8, formularTitel, raster, knopfBereich);
    }

    private void zaehlerAktualisieren() {
        int laenge = kommentar.getText() == null ? 0 : kommentar.getText().length();
        zaehler.setText(laenge + " / " + Versuch.MAX_KOMMENTAR_LAENGE);
        // Rot als Hinweis; abgelehnt wird ein zu langer Kommentar trotzdem erst vom Service.
        zaehler.setTextFill(laenge > Versuch.MAX_KOMMENTAR_LAENGE ? Color.RED : Color.web("#444444"));
    }

    /** Öffnet das Formular für eine Aktion und zeigt nur die passenden Felder. */
    private void oeffneFormular(Aktion neueAktion) {
        aktion = neueAktion;
        note.clear();
        kommentar.clear();
        anzahl.getValueFactory().setValue(1);
        ergebnisGruppe.selectToggle(null);

        boolean bearbeiten = aktion == Aktion.VERSUCH_BEARBEITEN;
        // Einheitliche Knopfzeile; "Versuch löschen" nur beim Bearbeiten eines Versuchs.
        knopfBereich.getChildren().setAll(formularKnoepfe(this::ausfuehren, this::schliesseFormular,
                bearbeiten ? this::versuchAusFormularLoeschen : null, "Versuch löschen"));
        // Ergebnis-Auswahl nur beim Bearbeiten und nur, wenn der Service es erlaubt.
        boolean ergebnisWaehlbar = bearbeiten && bearbeiteterVersuch.ergebnisAenderbar();
        sichtbar(ergebnisLabel, ergebnisWaehlbar);
        sichtbar(ergebnisAuswahl, ergebnisWaehlbar);
        // fehlversuchNachtragen(modulId, anzahl) hat keinen Kommentar-Parameter.
        boolean mitKommentar = aktion != Aktion.NACHTRAGEN;
        sichtbar(kommentarLabel, mitKommentar);
        sichtbar(kommentarBox, mitKommentar);
        sichtbar(anzahlLabel, aktion == Aktion.NACHTRAGEN);
        sichtbar(anzahl, aktion == Aktion.NACHTRAGEN);

        if (bearbeiten) {
            // Vorbelegen aus der Zeile: Kommentar, Note und (falls wählbar) das Ergebnis.
            VersuchZeile v = bearbeiteterVersuch;
            kommentar.setText(v.kommentar() == null ? "" : v.kommentar());
            note.setText(Notenformat.formatieren(v.note()));
            if (ergebnisWaehlbar) {
                ergebnisGruppe.selectToggle(v.ergebnis() == Versuchsergebnis.BESTANDEN
                        ? bestandenWahl : nichtBestandenWahl);
            }
            int nummer = tabelle.getItems().indexOf(v) + 1;
            formularTitel.setText("Versuch Nr. " + nummer + " bearbeiten (" + semesterText(v) + ")");
        } else {
            formularTitel.setText(switch (aktion) {
                case FEHLVERSUCH -> "Fehlversuch eintragen";
                case BESTANDEN -> "Bestanden eintragen";
                case NOTE_KORRIGIEREN -> "Note korrigieren (bisher " + Notenformat.formatieren(modul.note()) + ")";
                case NACHTRAGEN -> "Frühere Fehlversuche nachtragen (vor der App, ohne Semester)";
                default -> "";
            });
        }
        notenfeldAnpassen();
        zaehlerAktualisieren();
        meldung.setText("");
        // Das Formular ersetzt Tabelle und Knöpfe (Bedienregel: nicht daneben).
        sichtbar(tabelle, false);
        sichtbar(knoepfe, false);
        sichtbar(planungsHinweis, false);
        sichtbar(formular, true);
    }

    /** Notenfeld nur zeigen, wenn eine Note zur Aktion bzw. zum Ergebnis gehört. */
    private void notenfeldAnpassen() {
        boolean mitNote;
        if (aktion == Aktion.VERSUCH_BEARBEITEN) {
            // Sichtbar, wenn "Bestanden" gewählt ist oder der Versuch (nicht änderbar) bestanden ist.
            mitNote = bestandenWahl.isSelected()
                    || (!bearbeiteterVersuch.ergebnisAenderbar()
                    && bearbeiteterVersuch.ergebnis() == Versuchsergebnis.BESTANDEN);
        } else {
            mitNote = aktion == Aktion.BESTANDEN || aktion == Aktion.NOTE_KORRIGIEREN;
        }
        sichtbar(noteLabel, mitNote);
        sichtbar(note, mitNote);
    }

    private void schliesseFormular() {
        aktion = null;
        bearbeiteterVersuch = null;
        sichtbar(formular, false);
        sichtbar(knoepfe, true);
        sichtbar(tabelle, true);
        knoepfeAnpassen(); // Hinweis und Knöpfe passend zum Stand des Moduls
    }

    /** Führt die gewählte Aktion über den ModulService aus. */
    private void ausfuehren() {
        try {
            ModulZeile neu;
            String erfolg;
            switch (aktion) {
                case FEHLVERSUCH -> {
                    // Rückfrage beim letzten Versuch. Ob es der letzte ist, sagt die Warnstufe
                    // aus der ModulZeile (berechnet im Service), keine Zählung in der UI.
                    if (modul.warnstufe() == Warnstufe.LETZTER_VERSUCH && !bestaetigen("Letzter Versuch",
                            "Das ist dein letzter möglicher Versuch. Wirklich als nicht bestanden eintragen?",
                            "Eintragen")) {
                        return;
                    }
                    neu = modulService.fehlversuchEintragen(modul.id(), kommentar.getText());
                    erfolg = "Fehlversuch eingetragen.";
                }
                case BESTANDEN -> {
                    double wert = pflichtNote();
                    neu = modulService.bestandenEintragen(modul.id(), wert, kommentar.getText());
                    erfolg = "Als bestanden eingetragen: Note " + Notenformat.formatieren(wert) + ".";
                }
                case NOTE_KORRIGIEREN -> {
                    double wert = pflichtNote();
                    neu = modulService.noteKorrigieren(modul.id(), wert, kommentar.getText());
                    erfolg = "Note korrigiert: " + Notenformat.formatieren(wert) + ".";
                }
                case VERSUCH_BEARBEITEN -> {
                    neu = versuchSpeichern();
                    erfolg = "Versuch geändert.";
                }
                case NACHTRAGEN -> {
                    int wieViele = zahl(anzahl);
                    neu = modulService.fehlversuchNachtragen(modul.id(), wieViele);
                    erfolg = wieViele == 1 ? "Früherer Fehlversuch nachgetragen."
                            : wieViele + " frühere Fehlversuche nachgetragen.";
                }
                default -> throw new IllegalStateException("Unbekannte Aktion: " + aktion);
            }
            schliesseFormular();
            aktualisieren(neu);
            zeigeMeldung(erfolg, Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            // Regeln stehen im Service; hier nur anzeigen. Das Formular bleibt offen.
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /**
     * Speichert das ✎-Formular mit den vorhandenen Service-Methoden:
     * Ergebnis geändert → ergebnisAendern, danach ggf. kommentarAendern.
     * Bestanden und Note geändert → erst ggf. kommentarAendern, dann noteKorrigieren
     * (so steht der Vermerk "Note geändert von …" über dem neuen Kommentar).
     * Sonst → nur kommentarAendern.
     */
    private ModulZeile versuchSpeichern() {
        VersuchZeile v = bearbeiteterVersuch;
        String neuerKommentar = kommentar.getText();
        boolean kommentarGeaendert = !textOderLeer(neuerKommentar).strip().equals(textOderLeer(v.kommentar()));

        Versuchsergebnis neuesErgebnis = v.ergebnis();
        if (v.ergebnisAenderbar()) {
            neuesErgebnis = bestandenWahl.isSelected() ? Versuchsergebnis.BESTANDEN : Versuchsergebnis.NICHT_BESTANDEN;
        }

        if (neuesErgebnis != v.ergebnis()) {
            Double neueNote = neuesErgebnis == Versuchsergebnis.BESTANDEN ? pflichtNote() : null;
            ModulZeile neu = modulService.ergebnisAendern(v.id(), neuesErgebnis, neueNote);
            return kommentarGeaendert ? modulService.kommentarAendern(modul.id(), v.id(), neuerKommentar) : neu;
        }

        if (v.ergebnis() == Versuchsergebnis.BESTANDEN) {
            double neueNote = pflichtNote();
            if (v.note() == null || Double.compare(v.note(), neueNote) != 0) {
                if (kommentarGeaendert) {
                    modulService.kommentarAendern(modul.id(), v.id(), neuerKommentar);
                }
                return modulService.noteKorrigieren(modul.id(), neueNote, null);
            }
        }
        return modulService.kommentarAendern(modul.id(), v.id(), neuerKommentar);
    }

    private static String textOderLeer(String text) {
        return text == null ? "" : text;
    }

    /**
     * Note aus dem Feld lesen; leer ist hier nicht erlaubt.
     * Nur Eingabe-Prüfung (Zahl ja/nein). Ob 1,0 bis 4,0 gilt, prüft der Service.
     */
    private double pflichtNote() {
        Double wert = Notenformat.parsen(note.getText());
        if (wert == null) {
            throw new IllegalArgumentException("Bitte eine Note eingeben, z. B. 1,7.");
        }
        return wert;
    }

    private void zeigeMeldung(String text, Color farbe) {
        meldung.setText(text);
        meldung.setTextFill(farbe);
    }
}
