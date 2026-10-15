package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurZeile;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.ui.Formularbausteine.GrundKnopf;
import de.studienplaner.ui.Formularbausteine.TabellenAktion;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.List;
import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Klausurübersicht: pro Modul eine Zeile (der relevante geplante Versuch), nach Datum sortiert.
 * Die Ansicht kennt nur DTOs und ruft nur Services auf; Auswahl der Zeile, Sortierung, Resttage und
 * Warnungen kommen vom KlausurService. Den Termin trägt man im Formular "Klausurtermin" ein
 * (KlausurFormular), das die Liste ersetzt.
 */
public class KlausurAnsicht extends VBox {

    private static final String OHNE_AUSWAHL = "Wähle zuerst eine Zeile in der Tabelle.";

    private final KlausurService klausurService;
    private final ModulService modulService;
    private final Studiengang studiengang;
    // Zeigt eine Seite im Hauptfenster (StudienplanerFx.zeigeUnterseite).
    private final Consumer<Node> seiteZeigen;

    private final Label naechste = new Label();
    private final CheckBox mitErgebnis = new CheckBox("Vergangene Termine mit Ergebnis anzeigen");
    private final TableView<KlausurZeile> tabelle = new TableView<>();
    private final GrundKnopf terminKnopf = new GrundKnopf(new Button("Termin bearbeiten"));
    private final GrundKnopf versucheKnopf = new GrundKnopf(new Button("Versuche des Moduls"));
    // Alles, was das Formular ersetzt.
    private final VBox liste;
    private final Label meldung = new Label();
    private KlausurFormular formular;

    public KlausurAnsicht(KlausurService klausurService, ModulService modulService, Studiengang studiengang,
                          Consumer<Node> seiteZeigen) {
        this.klausurService = klausurService;
        this.modulService = modulService;
        this.studiengang = studiengang;
        this.seiteZeigen = seiteZeigen;

        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox kopf = new HBox(10, ueberschrift("Klausurübersicht"), abstand, mitErgebnis);
        kopf.setAlignment(Pos.CENTER_LEFT);

        mitErgebnis.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> laden());
        tabelleEinrichten();
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        terminKnopf.knopf().setOnAction(event -> formularOeffnen(gewaehlteZeile()));
        versucheKnopf.knopf().setOnAction(event -> versuchsseiteOeffnen(gewaehlteZeile()));
        HBox knoepfe = new HBox(10, terminKnopf, versucheKnopf);

        liste = new VBox(10, kopf, naechste, tabelle, knoepfe);
        VBox.setVgrow(liste, Priority.ALWAYS);
        setSpacing(10);
        setPadding(new Insets(15));
        getChildren().addAll(liste, meldung);
        Formularbausteine.auswahlBeiLeerklickLoeschen(this, tabelle);
        laden();
    }

    private void tabelleEinrichten() {
        tabelle.getColumns().add(Formularbausteine.warnSpalte(KlausurZeile::warnungen));
        tabelle.getColumns().add(spalte("Semester", this::semesterText));
        tabelle.getColumns().add(spalte("Modul", KlausurZeile::modulName));
        tabelle.getColumns().add(spalte("Termin", z -> Formularbausteine.terminText(z.terminNr())));
        tabelle.getColumns().add(datumSpalte());
        tabelle.getColumns().add(spalte("Uhrzeit", z -> z.uhrzeit() == null ? "–" : Datumsformat.uhrzeit(z.uhrzeit())));
        tabelle.getColumns().add(spalte("Ort", z -> z.ort() == null ? "–" : z.ort()));
        tabelle.getColumns().add(restSpalte());
        tabelle.getColumns().add(spalte("Versuch",
                z -> z.versuchNr() + " von " + z.maxVersuche()));
        tabelle.getColumns().add(Formularbausteine.aktionsSpalte(List.of(
                new TabellenAktion<KlausurZeile>("✎", "Klausurtermin bearbeiten", Formularbausteine.SYMBOL_GRAU,
                        this::formularOeffnen),
                new TabellenAktion<KlausurZeile>("✕", "Termin entfernen", Formularbausteine.SYMBOL_ROT,
                        this::terminEntfernen, z -> z.datum() != null))));
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.spaltenBreiten(tabelle);
        tabelle.setPlaceholder(new Label("Noch keine Klausuren geplant. Plane zuerst ein Modul im Planer ein. "
                + "Den Termin trägst du danach hier ein: Zeile wählen und 'Termin bearbeiten' klicken."));

        tabelle.getSelectionModel().selectedItemProperty().addListener((eigenschaft, vorher, jetzt) ->
                knoepfeAnpassen());
        // Doppelklick öffnet das Formular; leere Zeilen tun nichts.
        tabelle.setRowFactory(t -> {
            TableRow<KlausurZeile> zeile = new TableRow<>() {
                @Override
                protected void updateItem(KlausurZeile z, boolean leer) {
                    super.updateItem(z, leer);
                    zeileStylen(this);
                }

                @Override
                public void updateSelected(boolean gewaehlt) {
                    super.updateSelected(gewaehlt);
                    zeileStylen(this);
                }
            };
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    formularOeffnen(zeile.getItem());
                }
            });
            return zeile;
        });
    }

    private static boolean vergangen(KlausurZeile z) {
        return z.ergebnis() != Versuchsergebnis.GEPLANT;
    }

    /**
     * Vergangene Klausuren (mit Ergebnis): Text grau, Hintergrund hellgrau; gewählt: Auswahlfarbe mit
     * weißem Text. Zeilen mit Warnung: heller oranger Hintergrund (wie überall), gewählt: Auswahlfarbe.
     */
    private static void zeileStylen(TableRow<KlausurZeile> zeile) {
        KlausurZeile z = zeile.getItem();
        if (zeile.isEmpty() || z == null) {
            zeile.setStyle("");
        } else if (zeile.isSelected()) {
            zeile.setStyle("-fx-background-color: #0096C9; -fx-text-fill: white;");
        } else if (vergangen(z)) {
            zeile.setStyle("-fx-background-color: #EFEFEF;");
        } else if (!z.warnungen().isEmpty()) {
            zeile.setStyle(Formularbausteine.WARN_ZEILE);
        } else {
            zeile.setStyle("");
        }
    }

    /** "Mo, 12.02.2027"; ohne Datum grau und kursiv "Kein Termin"; vergangene Zeilen grau. */
    private TableColumn<KlausurZeile, KlausurZeile> datumSpalte() {
        TableColumn<KlausurZeile, KlausurZeile> spalte = spalte("Datum", z -> z);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(KlausurZeile z, boolean leer) {
                super.updateItem(z, leer);
                if (leer || z == null) {
                    setText(null);
                    setStyle("");
                    return;
                }
                setText(z.datum() == null ? "Kein Termin" : Datumsformat.datumMitWochentag(z.datum()));
                setStyle(z.datum() == null ? "-fx-text-fill: gray; -fx-font-style: italic;" : "");
            }
        });
        return spalte;
    }

    /** "2. (SoSe)"; ohne Semester "unbekannt". */
    private String semesterText(KlausurZeile z) {
        return z.semester() == null ? "unbekannt" : z.semester() + ". (" + z.semesterLage().getKuerzel() + ")";
    }

    /** "Verbleibend": heute, morgen, in 5 Tagen, vor 3 Tagen (rot bei geplantem Versuch). */
    private TableColumn<KlausurZeile, KlausurZeile> restSpalte() {
        TableColumn<KlausurZeile, KlausurZeile> spalte = spalte("Verbleibend", z -> z);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(KlausurZeile z, boolean leer) {
                super.updateItem(z, leer);
                if (leer || z == null || z.datum() == null) {
                    setText(null);
                    setStyle("");
                    return;
                }
                setText(z.resttageText());
                boolean vorbei = z.resttage() < 0 && z.ergebnis() == Versuchsergebnis.GEPLANT;
                setStyle(vorbei ? "-fx-text-fill: #c62828; -fx-font-weight: bold;" : "");
            }
        });
        return spalte;
    }

    /** Lädt die Zeilen vom Service, setzt "Nächste Klausur" und fügt die Trennzeilen ein. */
    private void laden() {
        List<KlausurZeile> zeilen = klausurService.klausurUebersicht(studiengang.getId(), mitErgebnis.isSelected());
        tabelle.getItems().setAll(zeilen);
        knoepfeAnpassen();

        // Die Liste ist nach Datum sortiert: die erste geplante Klausur ab heute ist die nächste.
        KlausurZeile naechsteKlausur = zeilen.stream()
                .filter(z -> z.datum() != null && z.resttage() >= 0 && z.ergebnis() == Versuchsergebnis.GEPLANT)
                .findFirst().orElse(null);
        naechste.setText(naechsteKlausur == null ? "Keine anstehende Klausur eingetragen."
                : "Nächste Klausur: " + naechsteKlausur.modulName() + " am "
                + Datumsformat.datum(naechsteKlausur.datum()) + " (" + naechsteKlausur.resttageText() + ")");
    }

    /** Die gewählte Zeile, sonst null. */
    private KlausurZeile gewaehlteZeile() {
        return tabelle.getSelectionModel().getSelectedItem();
    }

    private void knoepfeAnpassen() {
        String grund = gewaehlteZeile() == null ? OHNE_AUSWAHL : null;
        terminKnopf.setGrund(grund);
        versucheKnopf.setGrund(grund);
    }

    /** ✎, Doppelklick und Knopf: Formular "Klausurtermin" ersetzt die Liste. */
    private void formularOeffnen(KlausurZeile zeile) {
        if (zeile == null) {
            return;
        }
        String semester = zeile.semester() == null ? "unbekannt"
                : "Semester " + zeile.semester() + " (" + zeile.semesterLage().getKuerzel() + ")";
        formular = new KlausurFormular(klausurService, zeile.versuchId(), zeile.modulName(), semester,
                Formularbausteine.terminText(zeile.terminNr()), "Versuch " + zeile.versuchNr() + " von " + zeile.maxVersuche(), zeile.datum(), zeile.uhrzeit(),
                zeile.ort(), this::formularSchliessen, () -> versuchsseiteOeffnen(zeile));
        sichtbar(liste, false);
        meldung.setText("");
        getChildren().add(getChildren().indexOf(meldung), formular);
    }

    private void formularSchliessen(String text) {
        getChildren().remove(formular);
        formular = null;
        sichtbar(liste, true);
        laden();
        if (text != null) {
            zeigeMeldung(text, Color.GREEN);
        }
    }

    /** Versuchsseite des Moduls; Zurück lädt die Übersicht neu. */
    private void versuchsseiteOeffnen(KlausurZeile zeile) {
        if (zeile == null) {
            return;
        }
        try {
            ModulZeile modul = modulService.alleModule(studiengang.getId()).stream()
                    .filter(m -> m.id().equals(zeile.modulId()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Das Modul wurde nicht gefunden."));
            VersuchAnsicht versuche = new VersuchAnsicht(modulService, klausurService, studiengang, modul,
                    "Zurück zur Klausurübersicht", this::zurueckZurUebersicht, null, zeile.versuchId(),
                    () -> { });
            versuche.setPadding(new Insets(15));
            seiteZeigen.accept(versuche);
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    private void zurueckZurUebersicht() {
        if (formular != null) {
            getChildren().remove(formular);
            formular = null;
            sichtbar(liste, true);
        }
        laden();
        seiteZeigen.accept(this);
    }

    /** ✕: Termin entfernen, mit Rückfrage (Standard "Abbrechen"); der Versuch bleibt bestehen. */
    private void terminEntfernen(KlausurZeile zeile) {
        String text = "Termin für " + zeile.modulName() + " (" + Datumsformat.datum(zeile.datum())
                + ") entfernen? Der Versuch bleibt bestehen.";
        if (!Formularbausteine.bestaetigen("Termin entfernen", text, "Termin entfernen")) {
            return;
        }
        try {
            klausurService.terminEntfernen(zeile.versuchId());
            laden();
            zeigeMeldung("Termin für " + zeile.modulName() + " entfernt.", Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    private void zeigeMeldung(String text, Color farbe) {
        meldung.setText(text);
        meldung.setTextFill(farbe);
    }
}
