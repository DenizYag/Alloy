package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.EinplanKandidat;
import de.studienplaner.service.KlausurGruppen;
import de.studienplaner.service.KlausurGruppen.Eintrag;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurZeile;
import de.studienplaner.service.LernplanText;
import de.studienplaner.service.ModulAnzeige;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.VersuchLoeschenText;
import de.studienplaner.service.VersuchVorschlag;
import de.studienplaner.ui.Formularbausteine.TabellenAktion;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Klausurübersicht: jeder Versuch eine Zeile in der Gruppe seines Semesters (höchstes Semester oben, "Ohne Semester"
 * unten) mit einer nicht auswählbaren Kopfzeile je Semester; abgeschlossene Semester sind gestreift, das aktuelle ist
 * hellblau. Nichts wechselt die Seite: Rechts steht immer ein festes Feld (320 px) mit vier Zuständen:
 * <ol>
 *   <li>nichts gewählt: die geplanten Klausuren des aktuellen Semesters,</li>
 *   <li>eine Zeile gewählt: die Klausur-Statistik,</li>
 *   <li>Doppelklick oder ✎: das Versuch-Formular (SEITENPANEL) zum Bearbeiten,</li>
 *   <li>"Versuch eintragen": dasselbe Formular im Erstellen-Modus.</li>
 * </ol>
 * Die Ansicht kennt nur DTOs und ruft nur Services auf; Sortierung (KlausurGruppen), Resttage, Warnungen und
 * Statistik kommen vom KlausurService.
 */
public class KlausurAnsicht extends VBox implements Verlassbar {

    private static final double RECHTS_BREITE = 320;
    /** "Modul" ist fest (gemessen vorher rund 280 px, jetzt die Hälfte): Kürzel genügen, der volle Name steht im Tooltip. */
    /** Höchstbreite der Spalte Modul; fest ist sie so breit wie das längste Kürzel (Formularbausteine.modulSpalteNachKuerzel). */
    static final double MODUL_BREITE = Formularbausteine.MODUL_KUERZEL_MAX;
    /** "Ort" ist die einzige wachsende Spalte (Räume sind oft lang). */
    static final double ORT_MIN = 80;
    /** "⚠ 12/28" in 13 px; mehr Platz hat die Tabelle bei 1280 px nicht (Summe aller Spalten höchstens 920). */
    static final double BILANZ_BREITE = 64;

    private final KlausurService klausurService;
    private final ModulService modulService;
    private final Studiengang studiengang;

    private final Label naechste = new Label();
    private static final String SP_MODUL = Sprache.t("Modul", "Module");
    private static final String SP_TERMIN = Sprache.t("Termin", "Event");
    private static final String SP_DATUM = Sprache.t("Datum", "Date");
    private static final String SP_UHRZEIT = Sprache.t("Uhrzeit", "Time");
    private static final String SP_ORT = Sprache.t("Ort", "Place");
    private static final String SP_VERBLEIBEND = Sprache.t("Verbleibend", "Remaining");
    private static final String SP_VERSUCH = Sprache.t("Versuch", "Attempt");

    private final SchalterZelle mitErgebnis = new SchalterZelle(Sprache.t("Vergangene abgeschlossene Termine anzeigen", "Show past completed events"));
    private final TableView<Eintrag> tabelle = new TableView<>();
    private final HBox kopf;
    private final VBox tabellenSeite;
    private final Button eintragenKnopf = new Button(VersuchVorschlag.KNOPF_NEU);
    // Sperrt den Knopf mit Grund-Tooltip (GrundKnopf-Regel), z. B. bei einem bestandenen Modul.
    private final Formularbausteine.GrundKnopf eintragenGrund = new Formularbausteine.GrundKnopf(eintragenKnopf);
    // Das gemeinsame rechte Feld (320 px), auch auf der Versuchsseite des Moduls benutzt.
    private final RechtesFeld rechts;
    private final MeldungBox meldung = Formularbausteine.meldung();
    // Das offene Formular (Zustand 3 oder 4), sonst null; bearbeiteteZeile ist null im Erstellen-Modus.
    private VersuchFormular formular;
    private KlausurZeile bearbeiteteZeile;
    // true, solange das Programm selbst die Auswahl der Tabelle ändert (der Listener soll dann nichts tun).
    private boolean ignoriereAuswahl;
    // Je Semester: Modul-ID → Name des Lernplans (Spalte "Lernplan"); der Setter kommt nach dem Konstruktor, gelesen wird erst beim Zeichnen.
    private java.util.function.IntFunction<Map<Long, String>> lernplanNamen = nr -> Map.of();
    private final Map<Integer, Map<Long, String>> planCache = new java.util.HashMap<>();

    // Je Semester: Modul-ID → Lernbilanz (Spalte "Lernbilanz"); der Setter kommt nach dem Konstruktor, gelesen wird erst beim Zeichnen.
    private java.util.function.IntFunction<Map<Long, de.studienplaner.service.Lernbilanz>> lernbilanzen = nr -> Map.of();
    private final Map<Integer, Map<Long, de.studienplaner.service.Lernbilanz>> bilanzCache = new java.util.HashMap<>();

    /** Liefert je Semester die Lernbilanz der Module (Modul-ID → erledigt von Soll) für die Spalte "Lernbilanz". */
    void lernbilanzSetzen(java.util.function.IntFunction<Map<Long, de.studienplaner.service.Lernbilanz>> bilanzen) {
        this.lernbilanzen = bilanzen;
        bilanzCache.clear();
        tabelle.refresh();
        if (!bilanzGebunden) {
            bilanzGebunden = true;
            // Ein Haken irgendwo ändert die Bilanz: Spalte "Bilanz" rechnet sofort neu.
            Fortschrittsmelder.binden(this, () -> {
                bilanzCache.clear();
                tabelle.refresh();
            });
        }
    }

    private boolean bilanzGebunden;

    /** Runde 14 (B5): Klausur-Bereitschaft der aktuellen Klausuren (Modul-ID → Bereitschaft); ohne Setter (Lern-Planer aus) keine. */
    private java.util.function.Supplier<Map<Long, de.studienplaner.service.KlausurBereitschaft>> bereitschaft = Map::of;
    private Map<Long, de.studienplaner.service.KlausurBereitschaft> bereitschaftJetzt = Map.of();

    // Die Tipp-Zeile unter der Tabelle; mit Bereitschaft nennt sie, wo die steht (Runde 15)
    private javafx.scene.layout.HBox tipp;

    void bereitschaftSetzen(java.util.function.Supplier<Map<Long, de.studienplaner.service.KlausurBereitschaft>> quelle) {
        this.bereitschaft = quelle;
        javafx.scene.layout.HBox neu = InfoHinweis.tippZeile(de.studienplaner.service.KlausurTerminText.UEBERSICHT_TIPP);
        tabellenSeite.getChildren().set(tabellenSeite.getChildren().indexOf(tipp), neu);
        tipp = neu;
        if (formular == null && tabelle.getSelectionModel().isEmpty()) {
            rechts.zeigeNichts(); // die Liste steht schon: neu zeichnen, damit die Bereitschaft dabei ist
        }
    }

    private de.studienplaner.service.Lernbilanz bilanzVon(Eintrag e) {
        if (e == null || e.istKopf() || e.zeile().semester() == null) {
            return null;
        }
        return bilanzCache.computeIfAbsent(e.zeile().semester(), lernbilanzen::apply).get(e.zeile().modulId());
    }

    /** Die Spalte "Lernbilanz": erledigte von Soll-Einheiten; orange mit ⚠ bei Rückstand, solange die Prüfung aussteht (blockiert nichts). */
    private TableColumn<Eintrag, Eintrag> bilanzSpalte() {
        TableColumn<Eintrag, Eintrag> spalte = spalte(de.studienplaner.service.LernbilanzText.SPALTE, e -> e);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(Eintrag e, boolean leer) {
                super.updateItem(e, leer);
                setText(null);
                setTooltip(null);
                pseudoClassStateChanged(Formularbausteine.WARNFELD, false);
                if (leer || e == null || e.istKopf()) {
                    return;
                }
                de.studienplaner.service.Lernbilanz b = bilanzVon(e);
                if (b == null) {
                    setText(de.studienplaner.service.LernbilanzText.KEIN_PLAN);
                    setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.LernbilanzText.KEIN_PLAN_TIPP));
                    return;
                }
                boolean pruefungOffen = e.zeile().ergebnis() == Versuchsergebnis.GEPLANT && (e.zeile().datum() == null || e.zeile().resttage() >= 0);
                boolean rueckstand = pruefungOffen && b.rueckstand();
                setText((rueckstand ? "⚠ " : "") + de.studienplaner.service.LernbilanzText.zelle(b));
                setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.LernbilanzText.tipp(b, rueckstand)));
                pseudoClassStateChanged(Formularbausteine.WARNFELD, rueckstand);
            }
        });
        return spalte;
    }

    /** Liefert je Semester die Lernpläne der Module (Modul-ID → Plan-Name) für die Spalte "Lernplan". */
    void lernplanNamenSetzen(java.util.function.IntFunction<Map<Long, String>> namen) {
        this.lernplanNamen = namen;
        planCache.clear();
        tabelle.refresh();
    }

    /** Der Lernplan des Semesters der Zeile, in dem das Modul angehakt ist; null = keiner (Kopfzeile, ohne Semester). */
    private String planNameVon(Eintrag e) {
        if (e == null || e.istKopf() || e.zeile().semester() == null) {
            return null;
        }
        return planCache.computeIfAbsent(e.zeile().semester(), lernplanNamen::apply).get(e.zeile().modulId());
    }

    // Der Knopf "Doppelte Versuche (n)" im Kopf; nur sichtbar, wenn es Doppelte gibt (null, bis der Aufrufer die Sicherung setzt).
    private Button doppelteKnopf;

    /**
     * Setzt den Knopf "Doppelte Versuche" in den Kopf; er erscheint nur, wenn Doppelte erkannt werden, und öffnet das Fenster mit Vorschau.
     *
     * @param sicherung schreibt die Sicherung vor dem Löschen und gibt ihren Namen zurück; leer = gescheitert
     */
    void doppelteOeffnerSetzen(java.util.function.Supplier<java.util.Optional<String>> sicherung) {
        doppelteKnopf = new Button();
        doppelteKnopf.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.DoppelteVersucheText.KNOPF_TIPP));
        doppelteKnopf.setOnAction(event -> DoppelteVersucheDialog.zeigen(getScene().getWindow(), modulService, studiengang.getId(), sicherung,
                this::laden));
        kopf.getChildren().add(doppelteKnopf);
        doppelteAktualisieren();
    }

    private void doppelteAktualisieren() {
        if (doppelteKnopf == null) {
            return;
        }
        int anzahl = modulService.doppelteVersuche(studiengang.getId()).size();
        doppelteKnopf.setText(de.studienplaner.service.DoppelteVersucheText.knopf(anzahl));
        doppelteKnopf.setVisible(anzahl > 0);
        doppelteKnopf.setManaged(anzahl > 0);
    }

    /** Der Knopf "Klausur-Termin-Import" im Kopf, rechts neben dem Schalter. */
    void lernbilanzPanelSetzen(java.util.function.Function<Long, de.studienplaner.service.LernbilanzPanel> quelle, Runnable lernplanOeffnen,
                               java.util.function.Consumer<de.studienplaner.service.LernplanService.BestandenImPlan> ausPlanNehmen) {
        rechts.lernbilanzSetzen(quelle, lernplanOeffnen, ausPlanNehmen);
    }

    void importOeffnerSetzen(Runnable oeffnen) {
        Button knopf = new Button(de.studienplaner.service.KlausurTerminText.KNOPF);
        knopf.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.KlausurTerminText.KNOPF_TIPP));
        knopf.setOnAction(event -> oeffnen.run());
        kopf.getChildren().add(knopf);
        rechts.importOeffnerSetzen(oeffnen);
    }

    public KlausurAnsicht(KlausurService klausurService, ModulService modulService, Studiengang studiengang) {
        this.klausurService = klausurService;
        this.modulService = modulService;
        this.studiengang = studiengang;
        this.rechts = new RechtesFeld(klausurService, this::notenspiegelOeffnen);
        rechts.nichtsAusgewaehltIst(this::aktuelleListe);

        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        kopf = new HBox(10, ueberschrift(Sprache.t("Klausurübersicht", "Exam overview")), abstand, mitErgebnis);
        kopf.setAlignment(Pos.CENTER_LEFT);

        // Standardmäßig an: Klausuren mit Ergebnis sind sichtbar und tragen ihren Notenspiegel.
        mitErgebnis.setSelected(true);
        mitErgebnis.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> laden());
        Tooltip.install(mitErgebnis, TooltipFabrik.geteilt(Sprache.t("Blendet Versuche mit Ergebnis (bestanden und nicht bestanden) "
                + "ein oder aus, ganz unabhängig vom Datum.", "Shows or hides attempts with a result (passed and failed) "
                + "regardless of the date.")));
        tabelleEinrichten();
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        // Immer aktiv: das Formular im Erstellen-Modus erscheint im rechten Feld. Der Knopf steht fest unten im Panel
        // (PanelFuss); mit gewählter Zeile heißt er "Weiteren Versuch eintragen" und belegt das Formular vor.
        eintragenKnopf.setOnAction(event -> formularNeuOeffnen());
        rechts.fussSetzen(PanelFuss.fuss(eintragenGrund));

        // Rechts ein festes Feld (320 px) in allen Zuständen.
        tipp = InfoHinweis.tippZeile(de.studienplaner.service.KlausurTerminText.TABELLE_TIPP);
        tabellenSeite = new VBox(10, naechste, tabelle, tipp);
        HBox.setHgrow(tabellenSeite, Priority.ALWAYS);
        HBox mitte = new HBox(10, tabellenSeite, rechts);
        VBox.setVgrow(mitte, Priority.ALWAYS);
        setSpacing(10);
        setPadding(new Insets(15));
        getChildren().addAll(kopf, mitte, meldung);
        // Ein Klick auf freie Fläche der ganzen Seite (leere Zeilen, Rand, Hintergrund) hebt die Auswahl auf.
        Formularbausteine.auswahlBeiLeerklickLoeschen(this, tabelle);
        laden();
        zustandAktuelle();
    }

    /** Spalte mit einem Wert aus der Datenzeile; Kopfzeilen bleiben leer. */
    private static TableColumn<Eintrag, String> textSpalte(String titel,
                                                           java.util.function.Function<KlausurZeile, String> wert) {
        return spalte(titel, e -> e.istKopf() ? "" : wert.apply(e.zeile()));
    }

    /** Feste Breite (min = bevorzugt = max). */
    private static void fest(TableColumn<?, ?> spalte, double breite) {
        spalte.setMinWidth(breite);
        spalte.setPrefWidth(breite);
        spalte.setMaxWidth(breite);
    }

    private void tabelleEinrichten() {
        tabelle.getColumns().add(Formularbausteine.warnSpalteMitFeld(
                (Eintrag e) -> e.istKopf() ? List.<de.studienplaner.service.Warnung>of() : e.zeile().markierungen()));
        tabelle.getColumns().add(modulSpalte());
        tabelle.getColumns().add(textSpalte(SP_TERMIN, z -> Formularbausteine.terminText(z.terminNr())));
        tabelle.getColumns().add(datumSpalte());
        tabelle.getColumns().add(textSpalte(SP_UHRZEIT,
                z -> z.uhrzeit() == null ? "–" : Datumsformat.uhrzeit(z.uhrzeit())));
        tabelle.getColumns().add(textSpalte(SP_ORT, z -> z.ort() == null ? "–" : z.ort()));
        tabelle.getColumns().add(restSpalte());
        tabelle.getColumns().add(textSpalte(SP_VERSUCH, z -> z.versuchNr() + Sprache.t(" von ", " of ") + z.maxVersuche()));
        // Gemeinsame Ergebnis-Spalte wie überall: ✓ 2,0 / ✓ B / ✗ / –.
        tabelle.getColumns().add(Formularbausteine.<Eintrag>ergebnisSpalte(
                e -> e.istKopf() ? null : e.zeile().ergebnis(),
                e -> e.istKopf() ? null : e.zeile().note()));
        // Nur Anzeige (wie im Klausur-Planer): Haken, wenn das Modul in einem Lernplan des Semesters der Zeile angehakt ist.
        tabelle.getColumns().add(bilanzSpalte());
        tabelle.getColumns().add(HakenSpalte.<Eintrag>anzeige(LernplanText.PLANER_SPALTE, e -> planNameVon(e) != null,
                e -> LernplanText.imPlanTipp(planNameVon(e))));
        tabelle.getColumns().add(Formularbausteine.aktionsSpalte(List.of(
                new TabellenAktion<Eintrag>(Symbole.BEARBEITEN, Sprache.t("Versuch bearbeiten", "Edit attempt"), Formularbausteine.SYMBOL_GRAU,
                        e -> formularOeffnen(e.zeile(), false), e -> !e.istKopf()),
                new TabellenAktion<Eintrag>(Symbole.ENTFERNEN, Sprache.t("Versuch löschen", "Delete attempt"), Formularbausteine.SYMBOL_ROT,
                        e -> versuchLoeschen(e.zeile()), e -> !e.istKopf()))));
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.spaltenBreiten(tabelle);
        // Endgültige Breiten (px): ⚠ 36 | Modul fest nach Kürzel (höchstens 140) | Termin 70 | Datum 105 | Uhrzeit 55 | Ort flexibel (mindestens 80) |
        // Verbleibend 90 | Versuch 60 | Ergebnis 72 | Lernplan 72 | Aktionen 72. Nur "Ort" wächst; Gemessenes steht in
        // KlausurLernplanSpalteTest und docs/REGELN-DETAIL.md (A2-B4).
        for (TableColumn<Eintrag, ?> spalte : tabelle.getColumns()) {
            // if/equals statt switch: die Spaltennamen sind je Sprache verschieden (keine konstanten case-Labels)
            String name = String.valueOf(spalte.getText());
            if (name.equals(SP_MODUL)) {
                Formularbausteine.modulSpalteNachKuerzel(spalte, modulService.anzeigeNamen(studiengang.getId()).values());
            } else if (name.equals(SP_TERMIN)) {
                fest(spalte, 70);
            } else if (name.equals(SP_DATUM)) {
                fest(spalte, 105);
            } else if (name.equals(SP_UHRZEIT)) {
                fest(spalte, 55);
            } else if (name.equals(SP_ORT)) {
                spalte.setMinWidth(ORT_MIN);
                spalte.setPrefWidth(ORT_MIN);
            } else if (name.equals(SP_VERBLEIBEND)) {
                fest(spalte, 90);
            } else if (name.equals(SP_VERSUCH)) {
                fest(spalte, 60);
            } else if (name.equals(LernplanText.PLANER_SPALTE)) {
                fest(spalte, HakenSpalte.ANZEIGE_BREITE);
            } else if (name.equals(de.studienplaner.service.LernbilanzText.SPALTE)) {
                fest(spalte, BILANZ_BREITE);
            }
        }
        // Bereich Lernen aus (Bereich-Register): die Spalten mit Lern-Daten fehlen, die Daten selbst bleiben.
        if (!de.studienplaner.service.AppBereiche.sichtbar(de.studienplaner.service.Navigationsziel.LERNPLANER)) {
            tabelle.getColumns().removeIf(s -> LernplanText.PLANER_SPALTE.equals(s.getText())
                    || de.studienplaner.service.LernbilanzText.SPALTE.equals(s.getText()));
        }
        Formularbausteine.warnFelder(tabelle,
                (Eintrag e) -> e.istKopf() ? List.<de.studienplaner.service.Warnung>of() : e.zeile().markierungen());
        tabelle.setPlaceholder(new Label(AnsichtText.KEINE_KLAUSUREN_GEPLANT));

        tabelle.getSelectionModel().selectedItemProperty().addListener((eigenschaft, alt, neu) -> auswahlGeaendert(neu));
        // Doppelklick öffnet das Formular; leere Zeilen und Kopfzeilen tun nichts.
        tabelle.setRowFactory(t -> {
            TableRow<Eintrag> zeile = new TableRow<>() {
                @Override
                protected void updateItem(Eintrag e, boolean leer) {
                    super.updateItem(e, leer);
                    // Kopfzeile: reagiert weder auf Klicks noch auf Hover.
                    setMouseTransparent(!leer && e != null && e.istKopf());
                    zeileStylen(this);
                }

                @Override
                public void updateSelected(boolean gewaehlt) {
                    super.updateSelected(gewaehlt);
                    zeileStylen(this);
                }
            };
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty() && !zeile.getItem().istKopf()) {
                    formularOeffnen(zeile.getItem().zeile(), false);
                    if (formular != null) {
                        formular.feldVorwaehlen(KlickSpalte.von(event.getTarget()));
                    }
                }
            });
            return zeile;
        });
    }

    // ---------- Zustände des rechten Felds ----------

    /**
     * Die Auswahl der Tabelle hat sich geändert (Klick, Tastatur, Leerklick). Kopfzeilen sind nicht wählbar. Ist ein
     * Formular offen, bleibt es bei einem Leerklick offen; ein Klick auf eine andere Zeile fragt bei ungespeicherten
     * Änderungen "Änderungen speichern?".
     */
    private void auswahlGeaendert(Eintrag neu) {
        if (ignoriereAuswahl) {
            return;
        }
        if (neu != null && neu.istKopf()) {
            auswahlSetzen(bearbeiteteZeile);
            return;
        }
        // Das Formular im Bearbeiten-Modus gehört zur Auswahl (FormularAuswahl): andere Zeile oder aufgehobene Auswahl
        // beendet es, bei ungespeicherten Änderungen erst nach der Frage "Änderungen speichern?".
        FormularAuswahl.Folge folge = FormularAuswahl.folgeMitLaden(formular != null,
                bearbeiteteZeile == null ? null : bearbeiteteZeile.versuchId(),
                neu == null ? null : neu.zeile().versuchId(), formular != null && formular.hatAenderungen());
        if (folge == FormularAuswahl.Folge.NICHTS && formular != null) {
            return;
        }
        if (folge == FormularAuswahl.Folge.LADEN || folge == FormularAuswahl.Folge.FRAGEN_UND_LADEN) {
            // Runde 13c (Master-Detail): ein einfacher Klick lädt den anderen Versuch ins offene Formular
            FormularAuswahl.ladenOderZurueck(() -> bearbeiteteZeile == null ? null : bearbeiteteZeile.versuchId(),
                    () -> formularOeffnen(neu.zeile(), false), id -> auswahlSetzen(bearbeiteteZeile));
            return;
        }
        if (folge == FormularAuswahl.Folge.FRAGEN) {
            if (!FormularAuswahl.speichernOderBleiben(formular::speichern)) {
                auswahlSetzen(bearbeiteteZeile);
                return;
            }
            // Gespeichert: die Tabelle wurde neu geladen, die gewünschte Zeile wird wieder gewählt.
            formular = null;
            bearbeiteteZeile = null;
            if (neu != null) {
                auswahlSetzen(neu.zeile());
            }
        }
        formular = null;
        bearbeiteteZeile = null;
        if (neu == null) {
            zustandAktuelle();
        } else {
            zustandStatistik(neu.zeile());
        }
    }

    /** Seitenwechsel und Fenster schließen: Das offene Formular fragt bei Änderungen; Verwerfen setzt das rechte Feld zurück. */
    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(() -> formular != null && formular.hatAenderungen(), () -> formular.speichern(),
                () -> {
                    auswahlSetzen(null);
                    zustandAktuelle();
                }).weiter();
    }

    /** Fragt bei ungespeicherten Änderungen "Änderungen speichern?"; true = weitermachen. */
    private boolean aenderungenOk() {
        if (formular == null || !formular.hatAenderungen()) {
            return true;
        }
        return FormularAuswahl.speichernOderBleiben(formular::speichern);
    }

    // ---------- Hilfen für den Aufbau-Test ----------

    String knopfTextFuerTest() {
        return eintragenKnopf.getText();
    }

    /** Steht der Knopf in der Fußzeile (PanelFuss), also fest unten im rechten Feld? */
    boolean knopfImPanelFuss() {
        for (Node n = eintragenKnopf.getParent(); n != null; n = n.getParent()) {
            if (n.getStyleClass().contains("panel-fuss")) {
                return n.getParent() instanceof javafx.scene.layout.BorderPane seite && seite.getBottom() == n;
            }
        }
        return false;
    }

    /** Wählt die erste Datenzeile der Tabelle (wie ein Klick); false, wenn es keine gibt. */
    boolean ersteZeileWaehlenFuerTest() {
        for (Eintrag e : tabelle.getItems()) {
            if (!e.istKopf()) {
                tabelle.getSelectionModel().select(e);
                return true;
            }
        }
        return false;
    }

    /** Wählt die Datenzeile dieses Moduls (wie ein Klick); false, wenn es sie nicht gibt. */
    boolean zeileWaehlenFuerTest(String modulName) {
        for (Eintrag e : tabelle.getItems()) {
            if (!e.istKopf() && e.zeile().modulName().equals(modulName)) {
                tabelle.getSelectionModel().select(e);
                return true;
            }
        }
        return false;
    }

    TableView<?> tabelleFuerTest() {
        return tabelle;
    }

    boolean eintragenKnopfAktivFuerTest() {
        return !eintragenKnopf.isDisabled();
    }

    String eintragenKnopfTooltipFuerTest() {
        return eintragenGrund.grund();
    }

    KlausurZeile gewaehlteZeileFuerTest() {
        return gewaehlteZeile();
    }

    void eintragenKnopfDruecken() {
        eintragenKnopf.fire();
    }

    VersuchFormular formularFuerTest() {
        return formular;
    }

    /** Setzt die Auswahl der Tabelle selbst (null = nichts), ohne den Listener auszulösen. */
    private void auswahlSetzen(KlausurZeile zeile) {
        ignoriereAuswahl = true;
        try {
            tabelle.getSelectionModel().clearSelection();
            if (zeile != null) {
                tabelle.getItems().stream().filter(e -> !e.istKopf() && e.zeile().versuchId().equals(zeile.versuchId()))
                        .findFirst().ifPresent(e -> {
                            tabelle.getSelectionModel().select(e);
                            tabelle.scrollTo(e);
                        });
            }
        } finally {
            ignoriereAuswahl = false;
        }
    }

    /** Zustand 1: die geplanten Klausuren des aktuellen Semesters. */
    private void zustandAktuelle() {
        formular = null;
        bearbeiteteZeile = null;
        knopfBewerten(null);
        rechts.zeigeNichts();
    }

    /** Der Inhalt von Zustand 1 (das rechte Feld ruft ihn bei "nichts ausgewählt"). */
    private Node aktuelleListe() {
        VBox box = new VBox(8);
        box.setPadding(new Insets(10));
        box.setStyle("-fx-font-size: 12px;");
        Label titel = ueberschrift(Sprache.t("Aktuelle Klausuren · ", "Current exams · ") +de.studienplaner.service.SemesterName.name(
                klausurService.aktuellesSemester(studiengang.getId()), klausurService.aktuellesSemester(studiengang.getId()), klausurService.heute()));
        titel.setWrapText(true);
        titel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
        box.getChildren().add(titel);
        List<KlausurZeile> aktuelle = klausurService.aktuelleKlausuren(studiengang.getId());
        bereitschaftJetzt = aktuelle.isEmpty() ? Map.of() : bereitschaft.get();
        if (aktuelle.isEmpty()) {
            Label leer = new Label(AnsichtText.KEINE_GEPLANTEN_KLAUSUREN_IM_AKTUELLEN);
            leer.setWrapText(true);
            box.getChildren().add(leer);
        }
        for (KlausurZeile z : aktuelle) {
            box.getChildren().add(aktuellerEintrag(z));
        }
        return box;
    }

    /** Ein Eintrag der Liste: Modulname fett, darunter "Fr, 16.10.2026 · 12:30 · Ort", rechts "morgen". */
    private Node aktuellerEintrag(KlausurZeile z) {
        Label name = new Label(z.modulName());
        name.setStyle("-fx-font-weight: bold;");
        name.setWrapText(true);
        Label detail;
        if (z.datum() == null) {
            detail = new Label(AnsichtText.KEIN_TERMIN);
            detail.setStyle("-fx-text-fill: -token-text-grau; -fx-font-style: italic;");
        } else {
            List<String> teile = new ArrayList<>();
            teile.add(Datumsformat.datumMitWochentag(z.datum()));
            if (z.uhrzeit() != null) {
                teile.add(Datumsformat.uhrzeit(z.uhrzeit()));
            }
            if (z.ort() != null && !z.ort().isBlank()) {
                teile.add(z.ort());
            }
            detail = new Label(String.join(" · ", teile));
            detail.setStyle("-fx-text-fill: -token-text-grau;");
        }
        detail.setWrapText(true);
        VBox text = new VBox(1, name, detail);
        HBox.setHgrow(text, Priority.ALWAYS);
        Label rest = new Label(z.datum() == null ? "" : z.resttageText());
        rest.setStyle("-fx-text-fill: " + (z.resttage() != null && z.resttage() < 0 ? "-token-fehler" : "-token-aktiv-text")
                + "; -fx-font-weight: bold;");
        VBox rechtsSpalte = new VBox(1, rest);
        rechtsSpalte.setAlignment(javafx.geometry.Pos.TOP_RIGHT);
        de.studienplaner.service.KlausurBereitschaft b = bereitschaftJetzt.get(z.modulId());
        if (b != null) { // Runde 14 (B5): „✓ 85 %“ unter den Resttagen, Stunden im Tooltip
            Label bereit = new Label(de.studienplaner.service.LernbilanzText.bereitschaft(b));
            bereit.getStyleClass().add(b.stufe().klasse());
            bereit.setMinWidth(Region.USE_PREF_SIZE);
            bereit.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.LernbilanzText.bereitschaftTipp(b)));
            rechtsSpalte.getChildren().add(bereit);
        }
        HBox zeile = new HBox(8, text, rechtsSpalte);
        zeile.setPadding(new Insets(6, 8, 6, 8));
        zeile.setStyle("-fx-background-color: -token-hover; -fx-cursor: hand;");
        zeile.setOnMouseEntered(event -> zeile.setStyle("-fx-background-color: -gruppe-aktuell-grund; -fx-cursor: hand;"));
        zeile.setOnMouseExited(event -> zeile.setStyle("-fx-background-color: -token-hover; -fx-cursor: hand;"));
        // Ein Klick wählt die passende Tabellenzeile (und zeigt damit die Statistik).
        zeile.setOnMouseClicked(event -> {
            tabelle.getItems().stream().filter(e -> !e.istKopf() && e.zeile().versuchId().equals(z.versuchId()))
                    .findFirst().ifPresent(e -> {
                        tabelle.getSelectionModel().select(e);
                        tabelle.scrollTo(e);
                    });
            event.consume();
        });
        return zeile;
    }

    /** Beschriftung und Sperre des Knopfs nach der gewählten Zeile (ohne Zeile immer aktiv); bei jedem Auswahlwechsel neu bewertet. */
    private void knopfBewerten(KlausurZeile zeile) {
        eintragenKnopf.setText(VersuchVorschlag.knopfText(zeile != null));
        eintragenGrund.setGrund(zeile == null ? null : modulService.weitererVersuchSperre(zeile.modulId()));
    }

    /** Zustand 2: die Statistik zum gewählten Versuch. */
    private void zustandStatistik(KlausurZeile z) {
        knopfBewerten(z);
        rechts.zeigeStatistik(z.versuchId());
    }

    /** Zustand 3: das Formular zum Bearbeiten im rechten Feld; die Zeile bleibt markiert. */
    private void formularOeffnen(KlausurZeile zeile, boolean notenspiegelOffen) {
        if (zeile == null) {
            return;
        }
        if (formular != null && (bearbeiteteZeile == null || !bearbeiteteZeile.versuchId().equals(zeile.versuchId()))
                && !aenderungenOk()) {
            return;
        }
        try {
            VersuchFormular neu = new VersuchFormular(modulService, klausurService, studiengang,
                    VersuchFormular.Layout.SEITENPANEL, text -> nachAktion(text, Color.GREEN),
                    () -> nachAktion(null, Color.GREEN), v -> versuchLoeschen(bearbeiteteZeile));
            neu.bearbeiten(zeile.versuchId());
            if (notenspiegelOffen) {
                neu.notenspiegelAufklappen();
            }
            formular = neu;
            bearbeiteteZeile = zeile;
            auswahlSetzen(zeile);
            meldung.setText("");
            rechts.zeigeFormular(neu, zeile.versuchId());
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /** Zustand 4: "Versuch eintragen" - das Formular im Erstellen-Modus (Modulauswahl nach den Planer-Regeln). */
    private void formularNeuOeffnen() {
        if (formular != null && !aenderungenOk()) {
            return;
        }
        VersuchFormular neu = new VersuchFormular(modulService, klausurService, studiengang,
                VersuchFormular.Layout.SEITENPANEL, text -> nachAktion(text, Color.GREEN),
                () -> nachAktion(null, Color.GREEN), null);
        // Mit gewählter Zeile: Modul, Termin und Semester des nächsten Versuchs sind vorbelegt (VersuchVorschlag).
        KlausurZeile gewaehlt = gewaehlteZeile();
        List<EinplanKandidat> module = new java.util.ArrayList<>(modulService.einplanKandidaten(studiengang.getId()));
        // Das Modul der gewählten Zeile ist IMMER vorbelegt, auch wenn es sich gerade nirgends einplanen lässt.
        if (gewaehlt != null && module.stream().noneMatch(k -> k.modul().id().equals(gewaehlt.modulId()))) {
            modulService.alleModule(studiengang.getId()).stream().filter(m -> m.id().equals(gewaehlt.modulId()))
                    .findFirst().ifPresent(m -> module.add(new EinplanKandidat(m, null)));
        }
        neu.neuMitKandidaten(module, modulService.versuchVorschlag(gewaehlt));
        formular = neu;
        bearbeiteteZeile = null;
        auswahlSetzen(null);
        meldung.setText("");
        rechts.zeigeFormular(neu, null);
    }

    /** Link "Notenspiegel eintragen" im Statistik-Feld: Zustand 3 mit aufgeklapptem Notenspiegel. */
    private void notenspiegelOeffnen() {
        formularOeffnen(gewaehlteZeile(), true);
    }

    /**
     * Nach Aktualisieren, Einplanen, Abbrechen oder Löschen: nichts ist mehr markiert, die Liste lädt neu und das
     * rechte Feld zeigt wieder die aktuellen Klausuren (Zustand 1).
     */
    private void nachAktion(String text, Color farbe) {
        formular = null;
        bearbeiteteZeile = null;
        auswahlSetzen(null);
        laden();
        zustandAktuelle();
        if (text != null) {
            zeigeMeldung(text, farbe);
        }
    }

    /** Modul; in Kopfzeilen steht hier die Semesterbezeichnung (11 px fett; das aktuelle Semester dunkelblau). */
    private TableColumn<Eintrag, String> modulSpalte() {
        Map<Long, String> namen = modulService.anzeigeNamen(studiengang.getId());
        TableColumn<Eintrag, String> spalte = spalte(SP_MODUL, e -> e.istKopf() ? e.kopf()
                : ModulAnzeige.von(e.zeile().modulName(), namen.get(e.zeile().modulId())).text());
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                Eintrag e = leer || getIndex() >= getTableView().getItems().size() ? null
                        : getTableView().getItems().get(getIndex());
                boolean kopf = e != null && e.istKopf();
                // Die Kopfzeile ("S2 SoSe 26 · abgeschlossen") ist länger als die schmale Spalte: sie läuft über die leeren Zellen
                // der Zeile, wird also nie gekürzt (Label mit voller Breite statt Zellentext).
                String stil = !kopf ? "" : "-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: "
                        + (e.stand() == KlausurGruppen.Stand.AKTUELL ? "-token-aktiv-text" : "-token-text-grau") + ";";
                if (kopf) {
                    Label kopfText = new Label(text);
                    kopfText.setMinWidth(Region.USE_PREF_SIZE);
                    kopfText.setStyle(stil);
                    setText(null);
                    setGraphic(kopfText);
                    setStyle("-fx-alignment: CENTER-LEFT;");
                } else {
                    setGraphic(null);
                    setText(leer ? null : text);
                    setStyle("");
                }
                // voller Name immer (die schmale Spalte kürzt lange Namen ohne Kürzel)
                setTooltip(leer || kopf || text == null || text.isEmpty() ? null : TooltipFabrik.geteilt(e.zeile().modulName()));
            }
        });
        return spalte;
    }

    private static final String STREIFEN = "linear-gradient(from 0px 0px to 8px 8px, repeat, rgba(90,90,90,0.09) 0%, "
            + "rgba(90,90,90,0.09) 50%, transparent 50%, transparent 100%)";

    /**
     * Zeilenfarben, ohne dass etwas verschoben wird: Streifen und Muster sind reine Hintergrundebenen mit
     * background-insets (keine Border, kein Padding). Datenzeilen: bestanden #E8F5E9 mit 4 px grünem Streifen
     * (#2E7D32) links, nicht bestanden #FFCDD2 mit 4 px rotem Streifen (#D32F2F), Geplantes im aktuellen Semester mit
     * 3 px blauem Streifen (#1976D2); abgeschlossene Semester sind diagonal gestreift; Zeilen mit Warnung heller
     * oranger Hintergrund; gewählt: Auswahlfarbe mit weißem Text. Kopfzeile #F5F5F5 mit 1 px Linie darüber, die des
     * aktuellen Semesters hellblau (#E3F2FD) mit 3 px blauem Streifen.
     */
    private static void zeileStylen(TableRow<Eintrag> zeile) {
        Eintrag e = zeile.getItem();
        if (zeile.isEmpty() || e == null) {
            zeile.setStyle("");
            return;
        }
        boolean aktuell = e.stand() == KlausurGruppen.Stand.AKTUELL;
        if (e.istKopf()) {
            zeile.setStyle(aktuell
                    ? "-fx-background-color: -token-hover, -token-akzent, -gruppe-aktuell-grund; -fx-background-insets: 0, 1 0 0 0, 1 0 0 3;"
                    : "-fx-background-color: -token-hover, -token-hover; -fx-background-insets: 0, 1 0 0 0;");
            return;
        }
        KlausurZeile z = e.zeile();
        String streifen = z.ergebnis() == Versuchsergebnis.NICHT_BESTANDEN ? "-token-fehler"
                : z.ergebnis() == Versuchsergebnis.BESTANDEN ? "-konto-plus" : aktuell ? "-token-akzent" : null;
        int breite = streifen != null && aktuell && z.ergebnis() == Versuchsergebnis.GEPLANT ? 3 : 4;
        String grund = z.ergebnis() == Versuchsergebnis.BESTANDEN ? "-token-hover"
                : z.ergebnis() == Versuchsergebnis.NICHT_BESTANDEN ? "-karte-minus"
                : !z.warnungen().isEmpty() ? "-gruppe-frueher-grund" : "-token-flaeche";
        boolean gewaehlt = zeile.isSelected();
        boolean gestreift = e.stand() == KlausurGruppen.Stand.ABGESCHLOSSEN && !gewaehlt;
        String links = streifen == null ? "0" : "0 0 0 " + breite;
        StringBuilder farben = new StringBuilder();
        StringBuilder insets = new StringBuilder();
        if (streifen != null) {
            farben.append(streifen).append(", ");
            insets.append("0, ");
        }
        farben.append(gewaehlt ? "-gruppe-aktuell-grund" : grund);
        insets.append(links);
        if (gestreift) {
            farben.append(", ").append(STREIFEN);
            insets.append(", ").append(links);
        }
        String stil = "-fx-background-color: " + farben + "; -fx-background-insets: " + insets + ";";
        if (gewaehlt) {
            stil += " -fx-text-background-color: -token-text-grau;"; // gewählte Zeile hellblau: dunkle Schrift
        } else if (z.ergebnis() != Versuchsergebnis.GEPLANT) {
            stil += " -fx-text-background-color: -token-text-grau;";
        }
        zeile.setStyle(stil);
    }

    /** "Mo, 12.02.2027"; ohne Datum grau und kursiv "Kein Termin". */
    private TableColumn<Eintrag, Eintrag> datumSpalte() {
        TableColumn<Eintrag, Eintrag> spalte = spalte(SP_DATUM, e -> e);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(Eintrag e, boolean leer) {
                super.updateItem(e, leer);
                if (leer || e == null || e.istKopf()) {
                    setText(null);
                    setStyle("");
                    return;
                }
                KlausurZeile z = e.zeile();
                setText(z.datum() == null ? Sprache.t("Kein Termin", "No event") : Datumsformat.datumMitWochentag(z.datum()));
                setStyle(z.datum() == null ? "-fx-text-fill: -token-text-grau; -fx-font-style: italic;" : "");
            }
        });
        return spalte;
    }

    /** "Verbleibend": heute, morgen, in 5 Tagen, vor 3 Tagen (rot bei geplantem Versuch). */
    private TableColumn<Eintrag, Eintrag> restSpalte() {
        TableColumn<Eintrag, Eintrag> spalte = spalte(SP_VERBLEIBEND, e -> e);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(Eintrag e, boolean leer) {
                super.updateItem(e, leer);
                if (leer || e == null || e.istKopf() || e.zeile().datum() == null) {
                    setText(null);
                    setStyle("");
                    return;
                }
                KlausurZeile z = e.zeile();
                setText(z.resttageText());
                boolean vorbei = z.resttage() < 0 && z.ergebnis() == Versuchsergebnis.GEPLANT;
                setStyle(vorbei ? "-fx-text-fill: -token-fehler; -fx-font-weight: bold;" : "");
            }
        });
        return spalte;
    }

    /** Lädt die gruppierten Zeilen vom Service und setzt "Nächste Klausur". */
    private void laden() {
        KlausurZeile vorher = gewaehlteZeile();
        laden(vorher == null ? null : vorher.versuchId());
    }

    /** Lädt neu; danach ist die Zeile mit dieser Versuch-Id gewählt (null = nichts), solange es sie noch gibt. */
    private void laden(Long auswahlId) {
        List<Eintrag> eintraege = klausurService.klausurGruppen(studiengang.getId(), mitErgebnis.isSelected());
        planCache.clear(); // Pläne können sich seit dem letzten Laden geändert haben
        doppelteAktualisieren();
        ignoriereAuswahl = true;
        try {
            tabelle.getItems().setAll(eintraege);
            // Die Auswahl bleibt nach dem Neuladen, solange es den Versuch noch gibt.
            if (auswahlId != null) {
                eintraege.stream().filter(e -> !e.istKopf() && e.zeile().versuchId().equals(auswahlId))
                        .findFirst().ifPresent(tabelle.getSelectionModel()::select);
            }
        } finally {
            ignoriereAuswahl = false;
        }

        // Nächste Klausur: das früheste Datum ab heute unter den geplanten Zeilen.
        KlausurZeile naechsteKlausur = eintraege.stream().filter(e -> !e.istKopf()).map(Eintrag::zeile)
                .filter(z -> z.datum() != null && z.resttage() >= 0 && z.ergebnis() == Versuchsergebnis.GEPLANT)
                .min(java.util.Comparator.comparing(KlausurZeile::datum)
                        .thenComparing(KlausurZeile::uhrzeit, java.util.Comparator.nullsLast(
                                java.util.Comparator.<java.time.LocalTime>naturalOrder())))
                .orElse(null);
        naechste.setText(naechsteKlausur == null ? Sprache.t("Keine anstehende Klausur eingetragen.", "No upcoming exam entered.")
                : Sprache.t("Nächste Klausur: ", "Next exam: ") + naechsteKlausur.modulName() + Sprache.t(" am ", " on ")
                + Datumsformat.datum(naechsteKlausur.datum()) + " (" + naechsteKlausur.resttageText() + ")");
    }

    /** Die gewählte Zeile, sonst null. */
    private KlausurZeile gewaehlteZeile() {
        Eintrag e = tabelle.getSelectionModel().getSelectedItem();
        return e == null || e.istKopf() ? null : e.zeile();
    }

    /**
     * ✕ in jeder Zeile und "Versuch löschen" im Formular: den Versuch löschen, mit Rückfrage (Standard "Abbrechen").
     * Es ist dieselbe Service-Methode mit denselben Regeln und Folgen wie das Löschen im Modul-Fenster.
     */
    private void versuchLoeschen(KlausurZeile zeile) {
        if (zeile == null) {
            return;
        }
        if (!Formularbausteine.loeschen(VersuchLoeschenText.frage(zeile.ergebnis() != Versuchsergebnis.GEPLANT))) {
            return;
        }
        try {
            LoeschSchutz.ausfuehren(() -> modulService.versuchLoeschen(zeile.versuchId()));
            nachAktion(Sprache.englisch() ? "Attempt of " + zeile.modulName() + " deleted." : "Versuch von " + zeile.modulName() + " gelöscht.", Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    private void zeigeMeldung(String text, Color farbe) {
        meldung.setText(text);
        meldung.setTextFill(farbe);
    }
}
