package de.studienplaner.ui;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.ErgebnisFolgen;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.VersuchZeile;
import de.studienplaner.service.Warnstufe;
import de.studienplaner.ui.Formularbausteine.GrundKnopf;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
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
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static de.studienplaner.ui.Formularbausteine.aktionsSpalte;
import static de.studienplaner.ui.Formularbausteine.bestaetigen;
import static de.studienplaner.ui.Formularbausteine.formularKnoepfe;
import static de.studienplaner.ui.Formularbausteine.formularRaster;
import static de.studienplaner.ui.Formularbausteine.notenfeldEinrichten;
import static de.studienplaner.ui.Formularbausteine.nummernSpalte;
import static de.studienplaner.ui.Formularbausteine.semesterMitLage;
import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Versuche eines Moduls: Kopfzeile, Tabelle aller Versuche (mit ✎ und ✕) und Aktionen.
 * <p>
 * Die Ansicht kennt nur DTOs (ModulZeile, VersuchZeile) und ruft nur den ModulService auf.
 * Alle Regeln prüft der Service; Fehler erscheinen rot, das Formular bleibt stehen.
 * Jede Service-Methode gibt eine aktuelle ModulZeile zurück: Damit wird die Seite erneuert.
 * Nach jeder Änderung wird außerdem der Callback "onGeaendert" aufgerufen (der Planer lädt dann
 * Baum, Tabelle und Statistik sofort neu).
 */
public class VersuchAnsicht extends VBox {

    /** Welche Aktion das Formular gerade ausführt. */
    private enum Aktion { FEHLVERSUCH, BESTANDEN, VERSUCH_BEARBEITEN, NACHTRAGEN, EINPLANEN }

    /** Signal "Rückfrage mit Abbrechen beantwortet": ausfuehren() fängt es und ändert nichts. */
    private static final class AbgebrochenException extends RuntimeException {
    }

    // Kommentare in der Tabelle werden nach so vielen Zeichen abgeschnitten (Tooltip zeigt alles).
    private static final int KOMMENTAR_KURZ = 40;
    // Anzeige für Versuche ohne Semester (z. B. aus einem vorherigen Studiengang).
    private static final String UNBEKANNT = "unbekannt";
    // Erste Option beim Nachtragen: kein Semester.
    private static final String UNBEKANNT_NACHTRAGEN = "unbekannt / vorheriger Studiengang";
    private static final String OHNE_AUSWAHL = "Wähle zuerst einen Versuch in der Tabelle.";

    private final ModulService modulService;
    private final KlausurService klausurService;
    private final Studiengang studiengang;
    private ModulZeile modul;
    // Wird nach jeder erfolgreichen Änderung aufgerufen (z. B. damit der Planer sofort neu lädt).
    private final Runnable onGeaendert;

    // --- Kopfzeile ---
    private final Label titel = ueberschrift("");
    private final Label details = new Label();
    private final Label versuchsInfo = new Label();
    // Rot, nur wenn alle Versuche aufgebraucht sind.
    private final Label haertefallHinweis = new Label();

    // --- Tabelle ---
    private final TableView<VersuchZeile> tabelle = new TableView<>();

    // --- Aktionsknöpfe unter der Tabelle ---
    // GrundKnopf: ausgegraut MIT Tooltip, der den Grund nennt (JavaFX zeigt an gesperrten Knöpfen sonst keinen).
    private final GrundKnopf einplanenKnopf = new GrundKnopf(new Button("Versuch einplanen"));
    private final GrundKnopf bestandenKnopf = new GrundKnopf(new Button("Bestanden eintragen"));
    private final GrundKnopf fehlversuchKnopf = new GrundKnopf(new Button("Fehlversuch eintragen"));
    private final GrundKnopf zuruecksetzenKnopf = new GrundKnopf(new Button("Auf geplant zurücksetzen"));
    private final GrundKnopf nachtragenKnopf = new GrundKnopf(new Button("Früheren Fehlversuch eintragen"));
    // Erste Zeile, überall gleiche Reihenfolge.
    private final HBox ergebnisKnoepfe = new HBox(8, einplanenKnopf, bestandenKnopf, fehlversuchKnopf,
            zuruecksetzenKnopf);
    // Zweite Zeile: "Früheren Fehlversuch eintragen" mit grauer Erklärung DARÜBER.
    private final Label nachtragenHinweis =
            Formularbausteine.grauerText("Für Versuche z. B. aus einem vorherigen Studiengang.");
    // Daneben: Klausurtermin des gewählten eingeplanten Versuchs (Formular KlausurFormular).
    private final GrundKnopf terminKnopf = new GrundKnopf(new Button("Klausurtermin eintragen"));
    private final HBox nachtragenKnoepfe = new HBox(8, nachtragenKnopf, terminKnopf);
    private final VBox nachtragenZeile = new VBox(3, nachtragenHinweis, nachtragenKnoepfe);
    // Das offene Klausurformular (null = keins); es ersetzt Tabelle und Knöpfe.
    private KlausurFormular klausurFormular;
    private final VBox knoepfe = new VBox(10, ergebnisKnoepfe, nachtragenZeile);
    // Gewählter Versuch in der Tabelle (Id), damit die Auswahl nach dem Neuladen bleibt.
    private Long gewaehlteVersuchId;
    // Der Versuch, für den das Formular "Fehlversuch/Bestanden eintragen" gerade offen ist.
    private VersuchZeile ergebnisVersuch;
    // Gründe der Service-Sperren (beim Neuladen geholt): null = Knopf möglich.
    private String einplanenGrund;
    private String nachtragenGrund;

    // --- Formular für die gewählte Aktion ---
    private final Label formularTitel = new Label();
    private final ToggleGroup ergebnisGruppe = new ToggleGroup();
    private final RadioButton geplantWahl = new RadioButton("Geplant");
    private final RadioButton nichtBestandenWahl = new RadioButton("Nicht bestanden");
    private final RadioButton bestandenWahl = new RadioButton("Bestanden");
    private final Label ergebnisLabel = new Label("Ergebnis");
    private final HBox ergebnisAuswahl = new HBox(15, geplantWahl, nichtBestandenWahl, bestandenWahl);
    private final TextField note = new TextField();
    private final Label noteLabel = new Label("Note");
    private final TextArea kommentar = new TextArea();
    private final Label zaehler = new Label();
    private final Label kommentarLabel = new Label("Kommentar");
    private final VBox kommentarBox = new VBox(2, kommentar, zaehler);
    // Schreibgeschützt: die neueste automatische Änderungsnotiz (nur beim Bearbeiten, falls vorhanden).
    private final Label vermerkLabel = new Label("Letzte Änderung");
    private final TextField vermerk = new TextField();
    // Semester im Versuchsformular; 0 = "unbekannt" (nur wenn das Ergebnis nicht "Geplant" ist).
    private final Label semesterLabel = new Label("Semester");
    private final ComboBox<Integer> semesterAuswahl = new ComboBox<>();
    // 1. oder 2. Termin im gewählten Semester (nur wählbare Termine, siehe terminAuswahlAktualisieren).
    private final Label terminLabel = new Label("Termin");
    private final ComboBox<Integer> terminAuswahl = new ComboBox<>();
    private final VBox formular;
    private Aktion aktion;
    // Der Versuch, der mit ✎ bearbeitet wird (nur bei Aktion VERSUCH_BEARBEITEN).
    private VersuchZeile bearbeiteterVersuch;
    // Semester, die der Service für den bearbeiteten Versuch als passend und frei liefert.
    private List<Integer> semesterKandidaten = List.of();
    // true, solange oeffneFormular() die Felder füllt: Die Listener sollen dann nichts tun.
    private boolean formularWirdGefuellt;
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
    public VersuchAnsicht(ModulService modulService, KlausurService klausurService, Studiengang studiengang,
                          ModulZeile modul, String zurueckText, Runnable zurueck,
                          Consumer<ModulZeile> modulBearbeiten) {
        this(modulService, klausurService, studiengang, modul, zurueckText, zurueck, modulBearbeiten, null, () -> { });
    }

    /**
     * Wie oben, mit einem vorgewählten Versuch (Doppelklick im Planer: der Versuch dieses Semesters)
     * und einem Callback, der nach jeder Änderung läuft.
     *
     * @param vorauswahlVersuchId Versuch, der beim Öffnen gewählt ist; null = der früheste eingeplante
     * @param onGeaendert         wird nach jeder erfolgreichen Änderung aufgerufen
     */
    public VersuchAnsicht(ModulService modulService, KlausurService klausurService, Studiengang studiengang,
                          ModulZeile modul, String zurueckText, Runnable zurueck,
                          Consumer<ModulZeile> modulBearbeiten, Long vorauswahlVersuchId, Runnable onGeaendert) {
        this.modulService = modulService;
        this.klausurService = klausurService;
        this.studiengang = studiengang;
        this.modul = modul;
        this.gewaehlteVersuchId = vorauswahlVersuchId;
        this.onGeaendert = onGeaendert;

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

        zuruecksetzenKnopf.knopf().setOnAction(event -> zuruecksetzenKlick());
        fehlversuchKnopf.knopf().setOnAction(event -> oeffneFormular(Aktion.FEHLVERSUCH));
        bestandenKnopf.knopf().setOnAction(event -> oeffneFormular(Aktion.BESTANDEN));
        nachtragenKnopf.knopf().setOnAction(event -> oeffneFormular(Aktion.NACHTRAGEN));
        terminKnopf.knopf().setOnAction(event -> klausurFormularOeffnen());
        einplanenKnopf.knopf().setOnAction(event -> oeffneFormular(Aktion.EINPLANEN));
        ergebnisKnoepfe.setAlignment(Pos.CENTER_LEFT);
        // Auswahl in der Tabelle: Die Knöpfe passen sich an (aktiv oder gesperrt mit Grund).
        tabelle.getSelectionModel().selectedItemProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (jetzt != null) {
                gewaehlteVersuchId = jetzt.id();
            }
            auswahlAnpassen();
        });
        haertefallHinweis.setWrapText(true);
        haertefallHinweis.setTextFill(Color.RED);

        formular = formularBauen();
        sichtbar(formular, false);

        setSpacing(10);
        getChildren().addAll(new HBox(10, zurueckKnopf, modulBearbeitenKnopf), titel, details,
                versuchsInfo, haertefallHinweis, tabelle, knoepfe, formular, meldung);
        Formularbausteine.auswahlBeiLeerklickLoeschen(this, tabelle);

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
        if (modul.status() == ModulStatus.BESTANDEN) {
            // "1,7" oder "B" (bestanden ohne Note), über die zentrale Anzeige.
            text += "   |   Note: " + Notenformat.anzeige(true, modul.note());
        }
        details.setText(text);
        versuchsInfo.setText(versuchsInfoText());
        // Härtefall: Text und Bedingung kommen aus dem Service; null = Zeile ausblenden.
        String haertefall = modul.haertefallHinweis();
        haertefallHinweis.setText(haertefall == null ? "" : haertefall);
        sichtbar(haertefallHinweis, haertefall != null);

        tabelle.getItems().setAll(modulService.versuche(modul.id()));
        auswahlWiederherstellen();
        knoepfeAnpassen();
    }

    /**
     * Wählt in der Tabelle: den zuletzt gewählten Versuch (bzw. den vom Planer übergebenen),
     * sonst den frühesten eingeplanten, sonst keinen. Die Tabelle ist nach Semester sortiert,
     * der erste eingeplante ist also der früheste.
     */
    private void auswahlWiederherstellen() {
        VersuchZeile auswahl = tabelle.getItems().stream()
                .filter(v -> v.id().equals(gewaehlteVersuchId))
                .findFirst()
                .orElse(tabelle.getItems().stream()
                        .filter(v -> v.ergebnis() == Versuchsergebnis.GEPLANT)
                        .findFirst()
                        .orElse(null));
        if (auswahl == null) {
            tabelle.getSelectionModel().clearSelection();
        } else {
            tabelle.getSelectionModel().select(auswahl);
        }
    }

    /** Der gewählte Versuch in der Tabelle (egal mit welchem Ergebnis), sonst null. */
    private VersuchZeile gewaehlterVersuch() {
        return tabelle.getSelectionModel().getSelectedItem();
    }

    /**
     * Setzt für jeden Knopf "möglich" (null) oder den Grund der Sperre (Tooltip):
     * Bestanden, Fehlversuch und Zurücksetzen brauchen einen gewählten Versuch; den Rest sagt der Service.
     * Mit gewähltem Versuch sind Bestanden und Fehlversuch immer aktiv, auch bei einem Versuch mit Ergebnis.
     */
    private void auswahlAnpassen() {
        VersuchZeile v = gewaehlterVersuch();
        bestandenKnopf.setGrund(v == null ? OHNE_AUSWAHL : null);
        fehlversuchKnopf.setGrund(v == null ? OHNE_AUSWAHL
                : v.ergebnisAenderbar() ? null : "Das Modul ist nachgetragen. Das Ergebnis lässt sich nicht ändern, "
                + "nur die Note.");
        zuruecksetzenKnopf.setGrund(v == null ? OHNE_AUSWAHL : v.zuruecksetzenSperre());
        einplanenKnopf.setGrund(einplanenGrund);
        nachtragenKnopf.setGrund(nachtragenGrund);
        terminKnopf.setGrund(v != null && v.ergebnis() == Versuchsergebnis.GEPLANT ? null
                : "Wähle zuerst einen eingeplanten Versuch.");
    }

    /** "Klausurtermin eintragen": das Formular ersetzt Tabelle und Knöpfe. */
    private void klausurFormularOeffnen() {
        VersuchZeile v = gewaehlterVersuch();
        if (v == null || v.ergebnis() != Versuchsergebnis.GEPLANT) {
            return;
        }
        int nummer = tabelle.getItems().indexOf(v) + 1;
        klausurFormular = new KlausurFormular(klausurService, v.id(), modul.name(), semesterText(v),
                Formularbausteine.terminText(v.terminNr()), "Versuch " + nummer + " von " + modul.maxVersuche(), v.datum(), v.uhrzeit(), v.ort(),
                this::klausurFormularSchliessen, null);
        sichtbar(tabelle, false);
        sichtbar(knoepfe, false);
        meldung.setText("");
        getChildren().add(getChildren().indexOf(meldung), klausurFormular);
    }

    /** Schließt das Klausurformular; bei gespeichertem Termin neu laden und melden. */
    private void klausurFormularSchliessen(String text) {
        getChildren().remove(klausurFormular);
        klausurFormular = null;
        sichtbar(tabelle, true);
        sichtbar(knoepfe, true);
        if (text != null) {
            aktualisieren(modul);
            onGeaendert.run();
            zeigeMeldung(text, Color.GREEN);
        }
    }

    /**
     * Text zu den Versuchen, nur aus Werten der ModulZeile (keine eigene Zählung):
     * z. B. "Versuch Nr. 2 von 4, bisher 1 Fehlversuche, geplant in Semester 2 (SoSe)".
     */
    private String versuchsInfoText() {
        if (modul.status() == ModulStatus.BESTANDEN) {
            // versuchNummer ist bei BESTANDEN die Nummer des bestandenen Versuchs (vom Service).
            return "Bestanden im " + modul.versuchNummer() + ". Versuch · Note "
                    + Notenformat.anzeige(true, modul.note())
                    + ", bisher " + modul.fehlversuche() + " Fehlversuche";
        }
        if (modul.warnstufe() == Warnstufe.AUFGEBRAUCHT) {
            // "endgültig nicht bestanden" kommt fertig aus dem Service.
            return modul.versuchText() + ", bisher " + modul.fehlversuche() + " Fehlversuche";
        }
        String text = "Versuch Nr. " + modul.versuchNummer() + " von " + modul.maxVersuche()
                + ", bisher " + modul.fehlversuche() + " Fehlversuche";
        if (modul.warnstufe() == Warnstufe.LETZTER_VERSUCH) {
            text += " (letzter Versuch)";
        }
        List<Integer> geplant = modul.geplanteSemester();
        text += geplant.isEmpty() ? ", nicht eingeplant"
                : ", geplant in " + geplant.stream()
                        .map(n -> semesterMitLage(studiengang, n))
                        .collect(Collectors.joining(", "));
        return text;
    }

    /** Holt die Sperrgründe vom Service und setzt alle Knöpfe. Alle Knöpfe sind immer sichtbar. */
    private void knoepfeAnpassen() {
        einplanenGrund = modulService.einplanenSperre(modul.id());
        nachtragenGrund = modulService.nachtragenSperre(modul.id());
        auswahlAnpassen();
    }

    private void tabelleEinrichten() {
        // Ganz links: "⚠ n" mit sofortigem Tooltip mit allen Warnungen des Versuchs.
        tabelle.getColumns().add(Formularbausteine.warnSpalte(VersuchZeile::warnungen));
        tabelle.getColumns().add(nummernSpalte("Nr."));
        tabelle.getColumns().add(semesterSpalte());
        tabelle.getColumns().add(spalte("Termin", v -> Formularbausteine.terminText(v.terminNr())));
        tabelle.getColumns().add(spalte("Ergebnis", VersuchAnsicht::ergebnisText));
        tabelle.getColumns().add(spalte("Note", VersuchAnsicht::noteSpaltenText));
        tabelle.getColumns().add(terminSpalte());
        tabelle.getColumns().add(kommentarSpalte());
        // Ganz rechts: ✎ öffnet das Formular für diesen Versuch, ✕ löscht ihn nach Rückfrage.
        tabelle.getColumns().add(aktionsSpalte(this::versuchBearbeiten, this::versuchLoeschen));
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.spaltenBreiten(tabelle);
        tabelle.setPlaceholder(new Label("Noch keine Versuche. Plane das Modul im Planer ein oder trage "
                + "einen Versuch ein."));

        // Doppelklick auf eine Versuchszeile: dieselbe Methode wie ✎.
        // isEmpty(): leere Zeilen unter dem letzten Versuch lösen nichts aus.
        tabelle.setRowFactory(t -> {
            TableRow<VersuchZeile> zeile = new TableRow<>();
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    versuchBearbeiten(zeile.getItem());
                }
            });
            // Zeilen mit Warnung bekommen einen hellen orangen Hintergrund.
            Formularbausteine.warnZeile(zeile, VersuchZeile::warnungen);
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

    /** Spalte "Prüfungsdatum": "12.02.2027 10:00" bzw. "–"; der Tooltip zeigt den Ort. */
    private static TableColumn<VersuchZeile, String> terminSpalte() {
        TableColumn<VersuchZeile, String> spalte = spalte("Prüfungsdatum",
                v -> Datumsformat.termin(v.datum(), v.uhrzeit()));
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                VersuchZeile v = leer || getIndex() >= getTableView().getItems().size() ? null
                        : getTableView().getItems().get(getIndex());
                setTooltip(v == null || v.ort() == null ? null : new Tooltip("Ort: " + v.ort()));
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
        return Formularbausteine.leerAlsStrich(
                Notenformat.anzeige(versuch.ergebnis() == Versuchsergebnis.BESTANDEN, versuch.note()));
    }

    /** Kommentar gekürzt in der Zelle, voller Text im Tooltip. */
    private static TableColumn<VersuchZeile, String> kommentarSpalte() {
        TableColumn<VersuchZeile, String> spalte = spalte("Kommentar", VersuchZeile::kommentar);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                if (leer) {
                    setText(null);
                    setTooltip(null);
                } else if (text == null || text.isBlank()) {
                    setText("–");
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

    /** "Versuch für Semester 3 gelöscht." bzw. ohne Semester "Versuch gelöscht." */
    private String geloeschtText(VersuchZeile versuch) {
        return versuch.semester() == null ? "Versuch gelöscht."
                : "Versuch für " + semesterMitLage(studiengang, versuch.semester()) + " gelöscht.";
    }

    /** ✕ in der Tabelle: löschen mit Rückfrage, grüne oder rote Meldung. */
    private void versuchLoeschen(VersuchZeile versuch) {
        try {
            if (versuchLoeschenMitRueckfrage(versuch)) {
                zeigeMeldung(geloeschtText(versuch), Color.GREEN);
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
            VersuchZeile geloescht = bearbeiteterVersuch;
            if (versuchLoeschenMitRueckfrage(geloescht)) {
                schliesseFormular();
                zeigeMeldung(geloeschtText(geloescht), Color.GREEN);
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
        nachAktionNeuLaden(modulService.versuchLoeschen(versuch.id()), false);
        return true;
    }

    // ---------- Formular ----------

    private VBox formularBauen() {
        // Hinweis "leer = unbenotet bestanden", Tooltip und genug Breite (gemeinsamer Baustein).
        notenfeldEinrichten(note);
        kommentar.setPromptText("optional");
        kommentar.setPrefRowCount(3);
        kommentar.setWrapText(true);
        // Zähler "x / 500": Ein Listener setzt den Text bei jeder Änderung (kein bind).
        kommentar.textProperty().addListener((eigenschaft, vorher, jetzt) -> zaehlerAktualisieren());
        zaehler.setStyle("-fx-font-size: 11px;");

        geplantWahl.setToggleGroup(ergebnisGruppe);
        nichtBestandenWahl.setToggleGroup(ergebnisGruppe);
        bestandenWahl.setToggleGroup(ergebnisGruppe);
        // Beim Umschalten des Ergebnisses: Notenfeld ein-/ausblenden und die Semesterliste neu füllen
        // ("unbekannt" gibt es nur, wenn das Ergebnis nicht "Geplant" ist).
        ergebnisGruppe.selectedToggleProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (formularWirdGefuellt) {
                return;
            }
            notenfeldAnpassen();
            if (aktion == Aktion.VERSUCH_BEARBEITEN) {
                semesterFuerBearbeitenFuellen(gewaehltesSemesterOderNull());
            }
        });

        GridPane raster = formularRaster();
        // Semester oben: beim Einplanen, Nachtragen und im Versuchsformular.
        raster.addRow(0, semesterLabel, semesterAuswahl);
        raster.addRow(1, terminLabel, terminAuswahl);
        raster.addRow(2, ergebnisLabel, ergebnisAuswahl);
        raster.addRow(3, noteLabel, note);
        raster.addRow(4, kommentarLabel, kommentarBox);
        // Wechselt das Semester, ändert sich die Liste der wählbaren Termine.
        semesterAuswahl.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!formularWirdGefuellt) {
                terminAuswahlAktualisieren(null);
            }
        });
        // Semester-Auswahl: 0 steht für "unbekannt" (null im Service); beim Nachtragen mit anderem Text.
        semesterAuswahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer semester) {
                if (semester == null) {
                    return "";
                }
                if (semester == 0) {
                    return aktion == Aktion.NACHTRAGEN ? UNBEKANNT_NACHTRAGEN : UNBEKANNT;
                }
                return semesterMitLage(studiengang, semester);
            }

            @Override
            public Integer fromString(String text) {
                return null; // nicht bearbeitbar, wird nicht gebraucht
            }
        });
        // Ganz unten: Ausgeblendet hinterlässt die Zeile keine Lücke.
        vermerk.setEditable(false);
        vermerk.setFocusTraversable(false);
        vermerk.setStyle("-fx-text-fill: #666666; -fx-background-color: #eeeeee;");
        raster.addRow(5, vermerkLabel, vermerk);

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
        formularWirdGefuellt = true;
        aktion = neueAktion;
        note.clear();
        kommentar.clear();
        ergebnisGruppe.selectToggle(null);

        boolean bearbeiten = aktion == Aktion.VERSUCH_BEARBEITEN;
        // Einheitliche Knopfzeile; "Versuch löschen" nur beim Bearbeiten eines Versuchs.
        knopfBereich.getChildren().setAll(formularKnoepfe(this::ausfuehren, this::schliesseFormular,
                bearbeiten ? this::versuchAusFormularLoeschen : null, "Versuch löschen"));
        // Fehlversuch/Bestanden gelten für den gewählten Versuch, egal welches Ergebnis er hat.
        if (aktion == Aktion.FEHLVERSUCH || aktion == Aktion.BESTANDEN) {
            ergebnisVersuch = gewaehlterVersuch();
        }
        // Ergebnis-Auswahl nur beim Bearbeiten und nur, wenn der Service es erlaubt.
        boolean ergebnisWaehlbar = bearbeiten && bearbeiteterVersuch.ergebnisAenderbar();
        sichtbar(ergebnisLabel, ergebnisWaehlbar);
        sichtbar(ergebnisAuswahl, ergebnisWaehlbar);
        // Einplanen braucht keinen Kommentar; alle anderen Aktionen haben einen.
        boolean mitKommentar = aktion != Aktion.EINPLANEN;
        sichtbar(kommentarLabel, mitKommentar);
        sichtbar(kommentarBox, mitKommentar);
        // Vermerk nur beim Bearbeiten und nur, wenn der Service einen geliefert hat.
        String vermerkText = bearbeiten ? bearbeiteterVersuch.aenderungsvermerk() : null;
        vermerk.setText(vermerkText == null ? "" : vermerkText);
        sichtbar(vermerkLabel, vermerkText != null);
        sichtbar(vermerk, vermerkText != null);
        // Semester: beim Bearbeiten, Einplanen und Nachtragen.
        boolean mitSemester = bearbeiten || aktion == Aktion.EINPLANEN || aktion == Aktion.NACHTRAGEN;
        sichtbar(semesterLabel, mitSemester);
        sichtbar(semesterAuswahl, mitSemester);
        sichtbar(terminLabel, mitSemester);
        sichtbar(terminAuswahl, mitSemester);

        if (bearbeiten) {
            // Vorbelegen aus der Zeile: Kommentar, Note, Ergebnis und Semester.
            VersuchZeile v = bearbeiteterVersuch;
            kommentar.setText(v.kommentar() == null ? "" : v.kommentar());
            note.setText(Notenformat.formatieren(v.note())); // bei B bleibt das Feld leer
            if (ergebnisWaehlbar) {
                ergebnisGruppe.selectToggle(switch (v.ergebnis()) {
                    case GEPLANT -> geplantWahl;
                    case BESTANDEN -> bestandenWahl;
                    case NICHT_BESTANDEN -> nichtBestandenWahl;
                });
            }
            // Nur das jetzige Semester und erlaubte Ziele (Service).
            semesterKandidaten = modulService.semesterFuerVersuch(v.id());
            semesterFuerBearbeitenFuellen(v.semester());
            terminAuswahlAktualisieren(v.terminNr());
            int nummer = tabelle.getItems().indexOf(v) + 1;
            formularTitel.setText("Versuch Nr. " + nummer + " bearbeiten (" + semesterText(v) + ")");
        } else {
            if (aktion == Aktion.EINPLANEN) {
                // Nur passende, freie Semester (Service); Vorschlag: das aktuelle Semester, falls dabei.
                semesterAuswahlFuellen(modulService.einplanbareSemester(modul.id()), false,
                        studiengang.getAktuellesSemester());
            } else if (aktion == Aktion.NACHTRAGEN) {
                semesterAuswahlFuellen(modulService.nachtragbareSemester(modul.id()), true, null);
            } else {
                // Fehlversuch/Bestanden: vorhandene Werte des Versuchs übernehmen.
                kommentar.setText(ergebnisVersuch.kommentar() == null ? "" : ergebnisVersuch.kommentar());
                note.setText(Notenformat.formatieren(ergebnisVersuch.note()));
            }
            formularTitel.setText(switch (aktion) {
                case FEHLVERSUCH -> "Fehlversuch eintragen (" + semesterText(ergebnisVersuch) + ")";
                case BESTANDEN -> "Bestanden eintragen (" + semesterText(ergebnisVersuch) + ")";
                case NACHTRAGEN -> "Früheren Fehlversuch eintragen";
                case EINPLANEN -> "Versuch einplanen";
                default -> "";
            });
        }
        formularWirdGefuellt = false;
        if (!bearbeiten) {
            terminAuswahlAktualisieren(null);
        }
        notenfeldAnpassen();
        zaehlerAktualisieren();
        meldung.setText("");
        // Das Formular ersetzt Tabelle und Knöpfe (Bedienregel: nicht daneben).
        sichtbar(tabelle, false);
        sichtbar(knoepfe, false);
        sichtbar(formular, true);
    }

    /**
     * Füllt die Semester-Auswahl mit den Semestern, die der Service als passend liefert, auf Wunsch
     * mit "unbekannt" (0) vorne. Ist nichts frei, ist die Auswahl gesperrt und sagt das.
     *
     * @param vorbelegung gewähltes Semester; null = "unbekannt"; nicht in der Liste = erstes Element
     */
    private void semesterAuswahlFuellen(List<Integer> passend, boolean mitUnbekannt, Integer vorbelegung) {
        List<Integer> werte = new ArrayList<>();
        if (mitUnbekannt) {
            werte.add(0);
        }
        werte.addAll(passend);
        Formularbausteine.auswahlFuellen(semesterAuswahl, werte, "Semester auswählen",
                "kein passendes freies Semester");
        Integer wunsch = vorbelegung == null ? Integer.valueOf(0) : vorbelegung;
        if (werte.contains(wunsch)) {
            semesterAuswahl.setValue(wunsch);
        } else if (!werte.isEmpty()) {
            // Zum Beispiel nach dem Wechsel auf "Geplant": "unbekannt" gibt es nicht mehr; Vorschlag
            // ist das aktuelle Semester, falls es passt.
            Integer aktuell = studiengang.getAktuellesSemester();
            semesterAuswahl.setValue(werte.contains(aktuell) ? aktuell : werte.get(0));
        }
    }

    /** Semesterliste im Versuchsformular: "unbekannt" nur, wenn das gewählte Ergebnis nicht "Geplant" ist. */
    private void semesterFuerBearbeitenFuellen(Integer vorbelegung) {
        boolean geplantGewaehlt = geplantWahl.isSelected();
        semesterAuswahlFuellen(semesterKandidaten, !geplantGewaehlt, vorbelegung);
    }

    /**
     * Füllt die Auswahl "Termin" passend zum gewählten Semester (Service): Einplanen und Nachtragen
     * zeigen die freien Termine, das Versuchsformular die für diesen Versuch möglichen. Ohne Semester
     * gibt es keinen Termin (beim Nachtragen gilt dann der 1.).
     */
    private void terminAuswahlAktualisieren(Integer bevorzugt) {
        Integer semester = gewaehltesSemester();
        List<Integer> termine;
        if (semester == null) {
            termine = List.of();
        } else if (aktion == Aktion.VERSUCH_BEARBEITEN) {
            termine = modulService.termineFuerVersuch(bearbeiteterVersuch.id(), semester);
        } else if (aktion == Aktion.NACHTRAGEN) {
            termine = modulService.nachtragbareTermine(modul.id(), semester);
        } else {
            termine = modulService.einplanbareTermine(modul.id(), semester);
        }
        // Beim Wechsel des Semesters die bisherige Wahl behalten, wenn sie noch möglich ist.
        Integer bisher = bevorzugt != null ? bevorzugt : terminAuswahl.getValue();
        Formularbausteine.terminAuswahlFuellen(terminAuswahl, termine, bisher, semester == null);
    }

    /** Gewählter Termin (1 oder 2); ohne Auswahl 1. */
    private int gewaehlterTermin() {
        Integer wert = terminAuswahl.getValue();
        return wert == null ? 1 : wert;
    }

    /** Gewähltes Semester der Auswahl; "unbekannt" (0) wird null. */
    private Integer gewaehltesSemester() {
        Integer wert = semesterAuswahl.getValue();
        return wert == null || wert == 0 ? null : wert;
    }

    /** Wie oben, aber vor dem Umbau der Liste nutzbar (Auswahl kann null sein). */
    private Integer gewaehltesSemesterOderNull() {
        return gewaehltesSemester();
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
            mitNote = aktion == Aktion.BESTANDEN;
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
        knoepfeAnpassen(); // Knöpfe und Gründe passend zum Stand des Moduls
    }

    // ---------- Ausführen ----------

    /**
     * Führt die gewählte Aktion über den ModulService aus.
     * Danach IMMER: Zeilen neu laden (neue VersuchZeile-Objekte), Kopf neu; erst dann das Formular
     * schließen. So benutzt keine spätere Aktion (auch nicht die Vorschau der Folgen) eine veraltete Zeile.
     */
    private void ausfuehren() {
        try {
            ModulZeile neu = modul;
            List<String> meldungen = new ArrayList<>();
            boolean auswahlBehalten = true;
            switch (aktion) {
                case FEHLVERSUCH, BESTANDEN -> {
                    VersuchZeile v = ergebnisVersuch;
                    boolean bestanden = aktion == Aktion.BESTANDEN;
                    Versuchsergebnis ziel = bestanden ? Versuchsergebnis.BESTANDEN : Versuchsergebnis.NICHT_BESTANDEN;
                    Double wert = bestanden ? optionaleNote() : null; // leer = B
                    ErgebnisFolgen folgen = null;
                    if (ziel != v.ergebnis()) {
                        folgen = folgenBestaetigt(v, bestanden);
                        if (folgen == null) {
                            throw new AbgebrochenException();
                        }
                    }
                    neu = kommentarSpeichern(v, meldungen, neu);
                    neu = ergebnisSetzen(v, ziel, wert, folgen, neu, meldungen);
                    // Nach einem Ergebnis für einen eingeplanten Versuch: der nächste eingeplante wird gewählt.
                    auswahlBehalten = v.ergebnis() != Versuchsergebnis.GEPLANT;
                }
                case VERSUCH_BEARBEITEN -> neu = versuchSpeichern(meldungen);
                case NACHTRAGEN -> {
                    Integer semester = gewaehltesSemester();
                    int termin = semester == null ? 1 : gewaehlterTermin();
                    neu = modulService.fehlversuchNachtragen(modul.id(), semester, termin, kommentar.getText());
                    meldungen.add(semester == null ? "Fehlversuch nachgetragen."
                            : "Fehlversuch für " + semesterMitLage(studiengang, semester)
                            + Formularbausteine.terminZusatz(termin) + " nachgetragen.");
                    auswahlBehalten = false;
                }
                case EINPLANEN -> {
                    Integer semester = gewaehltesSemester();
                    if (semester == null) {
                        throw new IllegalArgumentException("Bitte ein Semester auswählen.");
                    }
                    int termin = gewaehlterTermin();
                    neu = modulService.einplanen(modul.id(), semester, termin);
                    meldungen.add("Versuch für " + semesterMitLage(studiengang, semester)
                            + Formularbausteine.terminZusatz(termin) + " eingeplant.");
                    auswahlBehalten = false;
                }
                default -> throw new IllegalStateException("Unbekannte Aktion: " + aktion);
            }
            nachAktionNeuLaden(neu, auswahlBehalten);
            schliesseFormular();
            zeigeMeldung(meldungen.isEmpty() ? "Keine Änderung." : String.join(" ", meldungen), Color.GREEN);
        } catch (AbgebrochenException abgebrochen) {
            // Rückfrage mit "Abbrechen" beantwortet: nichts gespeichert, Formular bleibt offen.
            zeigeMeldung("", Color.BLACK);
        } catch (IllegalArgumentException fehler) {
            // Regeln stehen im Service; hier nur anzeigen. Das Formular bleibt offen.
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /**
     * Nach jeder Aktion: frisch laden, den Callback "onGeaendert" aufrufen (der Planer lädt Baum,
     * Tabelle und Statistik neu). Ohne "auswahlBehalten" wird der nächste eingeplante Versuch gewählt
     * (kleinstes Semester; gibt es keinen, keine Auswahl).
     */
    private void nachAktionNeuLaden(ModulZeile neu, boolean auswahlBehalten) {
        if (!auswahlBehalten) {
            gewaehlteVersuchId = null;
        }
        aktualisieren(neu);
        onGeaendert.run();
    }

    /**
     * Bringt den Versuch auf das Ziel-Ergebnis (Bestanden oder Nicht bestanden) und sammelt die Meldung.
     * Die Rückfrage zu den Folgen ist vorher schon beantwortet (folgen); null, wenn es nichts zu fragen gab.
     */
    private ModulZeile ergebnisSetzen(VersuchZeile v, Versuchsergebnis ziel, Double wert, ErgebnisFolgen folgen,
                                      ModulZeile aktuell, List<String> meldungen) {
        String wo = v.semester() == null ? "unbekanntes Semester" : "Semester " + v.semester();
        if (ziel == v.ergebnis()) {
            if (ziel == Versuchsergebnis.NICHT_BESTANDEN) {
                meldungen.add("Der Versuch ist schon 'Nicht bestanden'.");
            } else if (!Objects.equals(v.note(), wert)) {
                // Schon bestanden: nur die Note ändern.
                ModulZeile neu = modulService.noteKorrigieren(modul.id(), wert, null);
                meldungen.add("Note von " + Notenformat.anzeige(true, v.note()) + " auf "
                        + Notenformat.anzeige(true, wert) + " geändert.");
                return neu;
            }
            return aktuell;
        }
        ModulZeile neu = modulService.ergebnisAendern(v.id(), ziel, wert);
        String anfang = "Ergebnis für " + wo + " gespeichert: " + ziel.getAnzeigename()
                + (ziel == Versuchsergebnis.BESTANDEN ? " (" + Notenformat.anzeige(true, wert) + ")" : "");
        meldungen.add(folgen == null ? anfang + "." : erfolgText(anfang, folgen));
        return neu;
    }

    /** Speichert einen geänderten Kommentar (zuerst, damit ein zu langer Text nichts anderes verändert). */
    private ModulZeile kommentarSpeichern(VersuchZeile v, List<String> meldungen, ModulZeile aktuell) {
        String neuerKommentar = kommentar.getText();
        if (textOderLeer(neuerKommentar).strip().equals(textOderLeer(v.kommentar()))) {
            return aktuell;
        }
        meldungen.add("Kommentar gespeichert.");
        return modulService.kommentarAendern(modul.id(), v.id(), neuerKommentar);
    }

    /**
     * Rückfrage vor einem Ergebnis, wenn es Folgen hat (frühere werden "Nicht bestanden", spätere werden
     * gelöscht, mit Liste) oder bei einem Fehlversuch der letzte mögliche Versuch ist. Die Folgen liefert der
     * Service als Vorschau. Standard-Knopf ist "Abbrechen".
     *
     * @return die Vorschau, wenn eingetragen werden soll; null, wenn der Nutzer abgebrochen hat
     */
    private ErgebnisFolgen folgenBestaetigt(VersuchZeile v, boolean bestanden) {
        ErgebnisFolgen vorschau = modulService.ergebnisFolgen(v.id(), bestanden);
        boolean letzter = !bestanden && vorschau.letzterVersuch();
        if (!vorschau.hatFolgen() && !letzter) {
            return vorschau;
        }
        List<String> teile = new ArrayList<>();
        if (!vorschau.geloeschteVersuche().isEmpty()) {
            teile.add("Diese Versuche werden gelöscht:\n" + vorschau.geloeschteVersuche().stream()
                    .map(g -> "  " + semesterText(g) + " "
                            + Notenformat.ergebnisAnzeigeLang(g.ergebnis(), g.note()))
                    .collect(Collectors.joining("\n")));
        }
        if (!vorschau.semesterAufNichtBestanden().isEmpty()) {
            teile.add("Frühere eingeplante Versuche (Semester " + liste(vorschau.semesterAufNichtBestanden())
                    + ") werden auf 'Nicht bestanden' gesetzt.");
        }
        if (letzter) {
            teile.add("Das ist dein letzter möglicher Versuch.");
        }
        teile.add("Wirklich eintragen?");
        boolean ja = bestaetigen(bestanden ? "Bestanden eintragen" : "Fehlversuch eintragen",
                String.join("\n\n", teile), "Eintragen");
        return ja ? vorschau : null;
    }

    /** [1, 3] → "1, 3". */
    private static String liste(List<Integer> semester) {
        return semester.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }

    /**
     * Grüne Meldung nach dem Eintragen, z. B. "Ergebnis für Semester 2 gespeichert: Bestanden (1,7).
     * Semester 1 wurde auf 'Nicht bestanden' gesetzt, Semester 3 wurde gelöscht."
     */
    private static String erfolgText(String anfang, ErgebnisFolgen folgen) {
        List<String> teile = new ArrayList<>();
        if (!folgen.semesterAufNichtBestanden().isEmpty()) {
            teile.add("Semester " + liste(folgen.semesterAufNichtBestanden())
                    + (folgen.semesterAufNichtBestanden().size() == 1 ? " wurde" : " wurden")
                    + " auf 'Nicht bestanden' gesetzt");
        }
        if (!folgen.geloeschteSemester().isEmpty()) {
            teile.add("Semester " + liste(folgen.geloeschteSemester())
                    + (folgen.geloeschteSemester().size() == 1 ? " wurde" : " wurden") + " gelöscht");
        }
        return anfang + "." + (teile.isEmpty() ? "" : " " + String.join(", ", teile) + ".");
    }

    // ---------- Auf geplant zurücksetzen ----------

    /**
     * Knopf "Auf geplant zurücksetzen" für den gewählten Versuch. Hat er kein Semester, fragt ein kleiner
     * Dialog danach (nur passende, freie Semester, Vorauswahl = aktuelles Semester). Der Service erlaubt
     * es für jeden Versuch mit Ergebnis; spätere Ergebnisse erzeugen nur Warnungen.
     */
    private void zuruecksetzenKlick() {
        VersuchZeile v = gewaehlterVersuch();
        if (v == null) {
            return;
        }
        try {
            Integer semester = null;
            if (v.semester() == null) {
                List<Integer> frei = modulService.nachtragbareSemester(modul.id());
                if (frei.isEmpty()) {
                    throw new IllegalArgumentException("Alle passenden Semester sind belegt.");
                }
                int vorauswahl = frei.contains(studiengang.getAktuellesSemester())
                        ? studiengang.getAktuellesSemester() : frei.get(0);
                Optional<Integer> gewaehlt = Formularbausteine.semesterWaehlen(
                        "Der Versuch hat noch kein Semester. In welchem Semester soll er eingeplant werden?",
                        frei, vorauswahl, "Zurücksetzen", n -> semesterMitLage(studiengang, n));
                if (gewaehlt.isEmpty()) {
                    return; // abgebrochen
                }
                semester = gewaehlt.get();
            } else if (!bestaetigen("Auf geplant zurücksetzen",
                    "Das Ergebnis des Versuchs in " + semesterText(v) + " wird entfernt"
                            + (v.ergebnis() == Versuchsergebnis.BESTANDEN ? " (auch die Note)" : "")
                            + ". Der Versuch ist danach wieder eingeplant. Wirklich zurücksetzen?",
                    "Zurücksetzen")) {
                return;
            }
            ModulZeile neu = modulService.ergebnisZuruecksetzen(v.id(), semester);
            nachAktionNeuLaden(neu, true);
            int wo = semester != null ? semester : v.semester();
            zeigeMeldung("Versuch für Semester " + wo + " auf 'Geplant' zurückgesetzt.", Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    // ---------- Versuchsformular speichern ----------

    /**
     * Speichert das ✎-Formular mit den vorhandenen Service-Methoden und sammelt für die grüne
     * Meldung, was wirklich geändert wurde. Reihenfolge:
     * 1. Rückfrage zu den Folgen (vor jeder Änderung; Abbrechen speichert nichts),
     * 2. Kommentar (ein zu langer Text ändert dann nichts anderes),
     * 3. eingeplanter Versuch: erst Semester, dann Ergebnis;
     *    Versuch mit Ergebnis: bei "Geplant" erst Semester, dann Zurücksetzen; sonst erst Ergebnis, dann Semester.
     *
     * @param meldungen bekommt pro Änderung einen kurzen Satz
     */
    private ModulZeile versuchSpeichern(List<String> meldungen) {
        VersuchZeile v = bearbeiteterVersuch;
        ModulZeile neu = modul;
        Versuchsergebnis ziel = v.ergebnis();
        if (v.ergebnisAenderbar()) {
            ziel = geplantWahl.isSelected() ? Versuchsergebnis.GEPLANT
                    : bestandenWahl.isSelected() ? Versuchsergebnis.BESTANDEN : Versuchsergebnis.NICHT_BESTANDEN;
        }
        Integer semester = gewaehltesSemester();
        boolean semesterAendert = !Objects.equals(semester, v.semester());
        int termin = semester == null ? 1 : gewaehlterTermin();
        // Nur der Termin ändert sich (gleiches Semester): versuchTerminAendern.
        boolean nurTerminAendert = !semesterAendert && semester != null && v.terminNr() != null
                && termin != v.terminNr();
        Double wert = ziel == Versuchsergebnis.BESTANDEN ? optionaleNote() : null; // leer = B

        // 1. Rückfrage zuerst.
        ErgebnisFolgen folgen = null;
        if (ziel != v.ergebnis() && ziel != Versuchsergebnis.GEPLANT) {
            folgen = folgenBestaetigt(v, ziel == Versuchsergebnis.BESTANDEN);
            if (folgen == null) {
                throw new AbgebrochenException();
            }
        }
        // 2. Kommentar.
        neu = kommentarSpeichern(v, meldungen, neu);
        if (nurTerminAendert) {
            neu = modulService.versuchTerminAendern(v.id(), termin);
            meldungen.add("Termin auf " + termin + ". Termin geändert.");
        }

        // 3. Semester und Ergebnis.
        if (v.ergebnis() == Versuchsergebnis.GEPLANT) {
            if (semesterAendert) {
                if (semester == null) {
                    throw new IllegalArgumentException("Ein eingeplanter Versuch braucht ein Semester.");
                }
                neu = modulService.versuchSemesterAendern(v.id(), semester, termin);
                meldungen.add("Versuch auf " + semesterMitLage(studiengang, semester)
                        + Formularbausteine.terminZusatz(termin) + " verschoben.");
            }
            if (ziel != Versuchsergebnis.GEPLANT) {
                neu = ergebnisSetzen(v, ziel, wert, folgen, neu, meldungen);
            }
        } else if (ziel == Versuchsergebnis.GEPLANT) {
            if (v.semester() == null && semester == null) {
                throw new IllegalArgumentException("Bitte ein Semester auswählen.");
            }
            if (v.semester() != null && semesterAendert) {
                if (semester == null) {
                    throw new IllegalArgumentException("Ein eingeplanter Versuch braucht ein Semester.");
                }
                neu = modulService.versuchSemesterAendern(v.id(), semester, termin);
            }
            neu = modulService.ergebnisZuruecksetzen(v.id(), v.semester() == null ? semester : null);
            if (v.semester() == null && termin == 2) {
                neu = modulService.versuchTerminAendern(v.id(), 2);
            }
            meldungen.add("Versuch für Semester " + (semester != null ? semester : v.semester())
                    + " auf 'Geplant' zurückgesetzt.");
        } else {
            neu = ergebnisSetzen(v, ziel, wert, folgen, neu, meldungen);
            if (semesterAendert) {
                neu = modulService.versuchSemesterAendern(v.id(), semester, termin);
                String ziel2 = semester == null ? "unbekannt" : semesterMitLage(studiengang, semester);
                meldungen.add("Semester des Versuchs auf " + ziel2 + " geändert.");
            }
        }
        return neu;
    }

    private static String textOderLeer(String text) {
        return text == null ? "" : text;
    }

    /**
     * Note aus dem Feld lesen; leer ergibt null = "B" (bestanden ohne Note).
     * Nur Eingabe-Prüfung (Zahl ja/nein). Ob 1,0 bis 4,0 gilt, prüft der Service.
     */
    private Double optionaleNote() {
        return Notenformat.parsen(note.getText());
    }

    private void zeigeMeldung(String text, Color farbe) {
        meldung.setText(text);
        meldung.setTextFill(farbe);
    }
}
