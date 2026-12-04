package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.FensterText;
import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.VersuchLoeschenText;
import de.studienplaner.service.VersuchZeile;
import de.studienplaner.service.Warnstufe;
import de.studienplaner.ui.Formularbausteine.GrundKnopf;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static de.studienplaner.ui.Formularbausteine.abschnittskopf;
import static de.studienplaner.ui.Formularbausteine.aktionsSpalte;
import static de.studienplaner.ui.Formularbausteine.bestaetigen;
import static de.studienplaner.ui.Formularbausteine.nummernSpalte;
import static de.studienplaner.ui.Formularbausteine.semesterMitLage;
import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Versuche eines Moduls: Kopfzeile, Tabelle aller Versuche (mit ✎ und ✕), darunter "Versuch einplanen" und
 * "Früheren Fehlversuch eintragen", rechts das feste Feld (RechtesFeld, 320 px) mit den Zuständen "nichts
 * ausgewählt" (Zusammenfassung des Moduls), Statistik (Klick auf eine Zeile) und Formular (Doppelklick, ✎,
 * "Versuch einplanen").
 * <p>
 * Ergebnisse (Bestanden mit Note, Nicht bestanden, Zurücksetzen auf Geplant) trägt man im Versuch-Formular ein; die
 * Rückfragen zu den Folgen kommen von dort. Die Ansicht kennt nur DTOs und ruft nur Services auf. Nach Aktualisieren,
 * Abbrechen oder Löschen ist nichts markiert. Doppelklick auf Datum oder Uhrzeit bearbeitet direkt in der Tabelle.
 */
public class VersuchAnsicht extends VBox implements Verlassbar {

    // Kommentare in der Tabelle werden nach so vielen Zeichen abgeschnitten (Tooltip zeigt alles).
    private static final int KOMMENTAR_KURZ = 40;
    // Anzeige für Versuche ohne Semester (z. B. aus einem vorherigen Studiengang).
    private static final String UNBEKANNT = "unbekannt";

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
    private final MeldungBox haertefallHinweis = Formularbausteine.meldung();

    // --- Tabelle und Knöpfe ---
    private final TableView<VersuchZeile> tabelle = new TableView<>();
    private final GrundKnopf einplanenKnopf = new GrundKnopf(new Button(AnsichtText.VERSUCH_EINPLANEN));
    private final GrundKnopf nachtragenKnopf = new GrundKnopf(new Button(AnsichtText.FRUEHEREN_FEHLVERSUCH_EINTRAGEN));
    private final RechtesFeld rechts;
    private final MeldungBox meldung = Formularbausteine.meldung();

    // Gewählter Versuch (Id), damit die Auswahl nach dem Neuladen bleibt; null = nichts.
    private Long gewaehlteVersuchId;
    // Das kleine Formular "Früheren Fehlversuch eintragen" ist im rechten Feld offen.
    private TextArea nachtragenKommentar;
    private boolean ignoriereAuswahl;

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
        this(modulService, klausurService, studiengang, modul, zurueckText, zurueck, modulBearbeiten, null, () -> { },
                true);
    }

    /**
     * Wie oben, mit einem vorgewählten Versuch und einem Callback, der nach jeder Änderung läuft (Planer: dort ist
     * die Mitte schmal, deshalb steht das rechte Feld unter der Tabelle).
     *
     * @param vorauswahlVersuchId Versuch, der beim Öffnen gewählt ist; null = keiner
     * @param onGeaendert         wird nach jeder erfolgreichen Änderung aufgerufen
     */
    public VersuchAnsicht(ModulService modulService, KlausurService klausurService, Studiengang studiengang,
                          ModulZeile modul, String zurueckText, Runnable zurueck,
                          Consumer<ModulZeile> modulBearbeiten, Long vorauswahlVersuchId, Runnable onGeaendert) {
        this(modulService, klausurService, studiengang, modul, zurueckText, zurueck, modulBearbeiten,
                vorauswahlVersuchId, onGeaendert, false);
    }

    private VersuchAnsicht(ModulService modulService, KlausurService klausurService, Studiengang studiengang,
                           ModulZeile modul, String zurueckText, Runnable zurueck,
                           Consumer<ModulZeile> modulBearbeiten, Long vorauswahlVersuchId, Runnable onGeaendert,
                           boolean seitlich) {
        this.modulService = modulService;
        this.klausurService = klausurService;
        this.studiengang = studiengang;
        this.modul = modul;
        this.gewaehlteVersuchId = vorauswahlVersuchId;
        this.onGeaendert = onGeaendert;
        this.rechts = new RechtesFeld(klausurService, this::notenspiegelOeffnen);
        rechts.nichtsAusgewaehltIst(this::zusammenfassung);

        Button zurueckKnopf = new Button(zurueckText);
        zurueckKnopf.setOnAction(event -> {
            if (verlassenErlaubt()) {
                zurueck.run();
            }
        });
        Button modulBearbeitenKnopf = new Button(AnsichtText.MODUL_BEARBEITEN);
        if (modulBearbeiten != null) {
            modulBearbeitenKnopf.setOnAction(event -> {
                if (verlassenErlaubt()) {
                    modulBearbeiten.accept(this.modul);
                }
            });
        } else {
            sichtbar(modulBearbeitenKnopf, false);
        }

        tabelleEinrichten();
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        // Die Knöpfe unten: "Versuch einplanen" (immer aktiv, sonst mit Grund) und "Früheren Fehlversuch eintragen".
        // Bestanden, Fehlversuch und Zurücksetzen laufen über das Versuch-Formular (Ergebnis-Auswahl).
        einplanenKnopf.knopf().setOnAction(event -> einplanenOeffnen());
        nachtragenKnopf.knopf().setOnAction(event -> nachtragenOeffnen());
        // Beide Knöpfe auf einer Höhe; der Hinweis zum zweiten Knopf ist ein Tooltip am Knopf.
        nachtragenKnopf.setHinweis(
                "Für Versuche, die vor diesem Studiengang liegen, zum Beispiel aus einem früheren Studium.");
        HBox knoepfe = new HBox(8, einplanenKnopf, nachtragenKnopf);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        VBox links = new VBox(10, tabelle, InfoHinweis.tippZeile(de.studienplaner.service.KlausurTerminText.TABELLE_TIPP), knoepfe);
        VBox.setVgrow(links, Priority.ALWAYS);

        Node inhalt;
        if (seitlich) {
            HBox.setHgrow(links, Priority.ALWAYS);
            inhalt = new HBox(10, links, rechts);
        } else {
            rechts.setMinWidth(0);
            rechts.setPrefWidth(Region.USE_COMPUTED_SIZE);
            rechts.setMaxWidth(Double.MAX_VALUE);
            rechts.setPrefHeight(260);
            rechts.setMinHeight(200);
            inhalt = new VBox(10, links, rechts);
        }
        VBox.setVgrow(inhalt, Priority.ALWAYS);

        tabelle.getSelectionModel().selectedItemProperty().addListener((eigenschaft, alt, neu) -> auswahlGeaendert(neu));

        setSpacing(10);
        getChildren().addAll(new HBox(10, zurueckKnopf, modulBearbeitenKnopf), titel, details, versuchsInfo,
                haertefallHinweis, inhalt, meldung);

        aktualisieren(modul);
    }

    // ---------- Kopfzeile und Tabelle ----------

    /** Übernimmt eine neue ModulZeile (vom Service) und lädt die Versuche neu. */
    private void aktualisieren(ModulZeile neu) {
        modul = neu;
        titel.setText(modul.name());
        String bereich = modul.bereichName() == null ? Sprache.t("kein Bereich", "no area") : modul.bereichName();
        String text = modul.creditPoints() + " " + Leistungseinheit.name() + Sprache.t("   |   Bereich: ", "   |   Area: ") + bereich
                + "   |   Status: " + modul.status().getAnzeigename();
        if (modul.status() == ModulStatus.BESTANDEN) {
            text += Sprache.t("   |   Note: ", "   |   Grade: ") + Notenformat.anzeige(true, modul.note());
        }
        details.setText(text);
        versuchsInfo.setText(versuchsInfoText());
        String haertefall = modul.haertefallHinweis();
        haertefallHinweis.zeigen(MeldungBox.Typ.FEHLER, haertefall == null ? "" : haertefall);

        ignoriereAuswahl = true;
        try {
            tabelle.getItems().setAll(modulService.versuche(modul.id()));
            VersuchZeile gewaehlt = tabelle.getItems().stream().filter(v -> v.id().equals(gewaehlteVersuchId))
                    .findFirst().orElse(null);
            if (gewaehlt == null) {
                gewaehlteVersuchId = null;
                tabelle.getSelectionModel().clearSelection();
            } else {
                tabelle.getSelectionModel().select(gewaehlt);
            }
        } finally {
            ignoriereAuswahl = false;
        }
        knoepfeAnpassen();
        if (!rechts.formularOffen() && nachtragenKommentar == null) {
            if (auswahl() == null) {
                rechts.zeigeNichts();
            } else {
                rechts.zeigeStatistik(auswahl().id());
            }
        }
    }

    private VersuchZeile auswahl() {
        return tabelle.getSelectionModel().getSelectedItem();
    }

    /**
     * Die Auswahl der Tabelle hat sich geändert. Ein offenes Formular bleibt bei einem Leerklick offen; ein Klick auf
     * eine andere Zeile fragt bei ungespeicherten Änderungen "Änderungen speichern?".
     */
    private void auswahlGeaendert(VersuchZeile neu) {
        if (ignoriereAuswahl) {
            return;
        }
        // Das Formular im Bearbeiten-Modus gehört zur Auswahl (FormularAuswahl): andere Zeile oder aufgehobene Auswahl
        // beendet es, bei ungespeicherten Änderungen erst nach der Frage "Änderungen speichern?".
        boolean nachtragenOffen = nachtragenKommentar != null;
        boolean aenderungen = nachtragenOffen ? nachtragenKommentar.getText() != null
                && !nachtragenKommentar.getText().isBlank() : rechts.hatAenderungen();
        FormularAuswahl.Folge folge = nachtragenOffen ? FormularAuswahl.folge(true, rechts.formularVersuchId(), neu == null ? null : neu.id(), aenderungen)
                : FormularAuswahl.folgeMitLaden(rechts.formularOffen(), rechts.formularVersuchId(), neu == null ? null : neu.id(), aenderungen);
        if (folge == FormularAuswahl.Folge.NICHTS && (rechts.formularOffen() || nachtragenOffen)) {
            return;
        }
        if (folge == FormularAuswahl.Folge.LADEN || folge == FormularAuswahl.Folge.FRAGEN_UND_LADEN) {
            // Runde 13c (Master-Detail): ein einfacher Klick lädt den anderen Versuch ins offene Formular
            FormularAuswahl.ladenOderZurueck(rechts::formularVersuchId, () -> versuchBearbeiten(neu), this::auswahlSetzen);
            return;
        }
        if (folge == FormularAuswahl.Folge.FRAGEN && !(nachtragenOffen ? nachtragenSpeichernOk()
                : FormularAuswahl.speichernOderBleiben(rechts::formularSpeichern))) {
            Long zurueck = rechts.formularVersuchId();
            ignoriereAuswahl = true;
            try {
                tabelle.getSelectionModel().clearSelection();
                tabelle.getItems().stream().filter(v -> v.id().equals(zurueck)).findFirst()
                        .ifPresent(tabelle.getSelectionModel()::select);
            } finally {
                ignoriereAuswahl = false;
            }
            return;
        }
        nachtragenKommentar = null;
        gewaehlteVersuchId = neu == null ? null : neu.id();
        if (neu == null) {
            rechts.zeigeNichts();
        } else {
            rechts.zeigeStatistik(neu.id());
        }
    }

    /** Setzt für jeden Knopf "möglich" (null) oder den Grund der Sperre (Tooltip); den Grund sagt der Service. */
    private void knoepfeAnpassen() {
        einplanenKnopf.setGrund(modulService.einplanenSperre(modul.id()));
        nachtragenKnopf.setGrund(modulService.nachtragenSperre(modul.id()));
    }

    private String fehlversucheBisher() {
        return Sprache.englisch() ? ", " + modul.fehlversuche() + " failed so far" : ", bisher " + modul.fehlversuche() + " Fehlversuche";
    }

    /** Text zu den Versuchen, nur aus Werten der ModulZeile (keine eigene Zählung). */
    private String versuchsInfoText() {
        if (modul.status() == ModulStatus.BESTANDEN) {
            return (Sprache.englisch() ? "Passed on attempt " + modul.versuchNummer() + " · Grade "
                    : "Bestanden im " + modul.versuchNummer() + ". Versuch · Note ")
                    + Notenformat.anzeige(true, modul.note())
                    + fehlversucheBisher();
        }
        if (modul.warnstufe() == Warnstufe.AUFGEBRAUCHT) {
            return modul.versuchText() + fehlversucheBisher();
        }
        String text = (Sprache.englisch() ? "Attempt no. " + modul.versuchNummer() + " of " + modul.maxVersuche()
                : "Versuch Nr. " + modul.versuchNummer() + " von " + modul.maxVersuche())
                + fehlversucheBisher();
        if (modul.warnstufe() == Warnstufe.LETZTER_VERSUCH) {
            text += Sprache.t(" (letzter Versuch)", " (last attempt)");
        }
        List<Integer> geplant = modul.geplanteSemester();
        text += geplant.isEmpty() ? Sprache.t(", nicht eingeplant", ", not scheduled")
                : Sprache.t(", geplant in ", ", scheduled in ") + geplant.stream().map(n -> semesterMitLage(studiengang, n))
                        .collect(Collectors.joining(", "));
        return text;
    }

    // ---------- Rechtes Feld: Zusammenfassung (nichts ausgewählt) ----------

    /** Zustand "nichts ausgewählt": MODUL (CP, Bereich, Status) und VERSUCHE (Stand, Fehlversuche, Semester, Termin). */
    private Node zusammenfassung() {
        VBox box = new VBox(6);
        box.setPadding(new Insets(10));
        box.setStyle("-fx-font-size: 12px;");
        VBox ersterKopf = abschnittskopf(Sprache.t("Modul", "Module"));
        ersterKopf.setPadding(new Insets(0, 0, 6, 0));
        box.getChildren().addAll(ersterKopf, zeile(Leistungseinheit.name() + ": " + modul.creditPoints()),
                zeile(Sprache.t("Bereich: ", "Area: ") + (modul.bereichName() == null ? "–" : modul.bereichName())),
                zeile(Sprache.t("Status: ", "Status: ") + modul.status().getAnzeigename()));
        box.getChildren().add(abschnittskopf(Sprache.t("Versuche", "Attempts")));
        box.getChildren().add(zeile(modul.status() == ModulStatus.BESTANDEN
                ? (Sprache.englisch() ? "Passed on attempt " + modul.versuchNummer() : "Bestanden im " + modul.versuchNummer() + ". Versuch")
                : (Sprache.englisch() ? "Attempt " + modul.versuchNummer() + " of " + modul.maxVersuche()
                : "Versuch " + modul.versuchNummer() + " von " + modul.maxVersuche())));
        box.getChildren().add(zeile(Sprache.t("Fehlversuche: ", "Failed attempts: ") + modul.fehlversuche()));
        List<Integer> geplant = modul.geplanteSemester();
        box.getChildren().add(zeile(Sprache.t("Geplant in: ", "Scheduled in: ") + (geplant.isEmpty() ? "–" : geplant.stream()
                .map(n -> semesterMitLage(studiengang, n)).collect(Collectors.joining(", ")))));
        VersuchZeile naechster = tabelle.getItems().stream()
                .filter(v -> v.ergebnis() == Versuchsergebnis.GEPLANT && v.datum() != null)
                .min(Comparator.comparing(VersuchZeile::datum)).orElse(null);
        box.getChildren().add(zeile(Sprache.t("Nächster Termin: ", "Next date: ") + (naechster == null ? "–"
                : Datumsformat.datumMitWochentag(naechster.datum())
                + (naechster.uhrzeit() == null ? "" : " · " + Datumsformat.uhrzeit(naechster.uhrzeit())))));
        return box;
    }

    private static Label zeile(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        return label;
    }

    /** Link "Notenspiegel eintragen" im Statistik-Feld: das Formular mit aufgeklapptem Notenspiegel. */
    private void notenspiegelOeffnen() {
        VersuchZeile v = auswahl();
        if (v != null) {
            versuchBearbeiten(v);
            rechts.notenspiegelAufklappen();
        }
    }

    // ---------- Tabelle ----------

    private void tabelleEinrichten() {
        tabelle.getColumns().add(Formularbausteine.warnSpalteMitFeld(VersuchZeile::markierungen));
        tabelle.getColumns().add(nummernSpalte("Nr."));
        tabelle.getColumns().add(semesterSpalte());
        tabelle.getColumns().add(spalte(Sprache.t("Termin", "Date slot"), v -> Formularbausteine.terminText(v.terminNr())));
        // Wie in allen Tabellen: "✓ 2,0" / "✓ B" / "✗" / "–" (die Note steckt im Ergebnis).
        tabelle.getColumns().add(Formularbausteine.ergebnisSpalte(VersuchZeile::ergebnis, VersuchZeile::note));
        tabelle.getColumns().add(terminSpalte());
        tabelle.getColumns().add(spalte(Sprache.t("Uhrzeit", "Time"),
                v -> v.uhrzeit() == null ? "–" : Datumsformat.uhrzeit(v.uhrzeit())));
        TableColumn<VersuchZeile, String> kommentarSpalte = kommentarSpalte();
        tabelle.getColumns().add(kommentarSpalte);
        // Ganz rechts: ✎ öffnet das Formular für diesen Versuch, ✕ löscht ihn nach Rückfrage.
        tabelle.getColumns().add(aktionsSpalte(this::versuchBearbeiten, this::versuchLoeschen));
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.spaltenBreiten(tabelle);
        // "Kommentar" ist rund 160 px breit (Text mit "…", Tooltip zeigt alles); die Spalte "Semester" nimmt den Rest.
        kommentarSpalte.setMinWidth(160);
        kommentarSpalte.setPrefWidth(160);
        kommentarSpalte.setMaxWidth(160);
        for (TableColumn<VersuchZeile, ?> s : tabelle.getColumns()) {
            if ("Semester".equals(s.getText())) {
                s.setMinWidth(120);
                s.setPrefWidth(160);
                s.setMaxWidth(Double.MAX_VALUE);
            }
        }
        Formularbausteine.warnFelder(tabelle, VersuchZeile::markierungen);
        tabelle.setPlaceholder(new Label(AnsichtText.KEINE_VERSUCHE_MODUL));

        // Doppelklick auf eine Versuchszeile: dieselbe Methode wie ✎; das angeklickte Feld (Datum, Uhrzeit, Ort) ist vorgewählt.
        tabelle.setRowFactory(t -> {
            TableRow<VersuchZeile> zeile = new TableRow<>();
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    versuchBearbeiten(zeile.getItem());
                    if (rechts.formular() != null) {
                        rechts.formular().feldVorwaehlen(KlickSpalte.von(event.getTarget()));
                    }
                }
            });
            Formularbausteine.warnZeile(zeile, VersuchZeile::warnungen);
            return zeile;
        });
    }

    /** "Semester 2 (SoSe)"; ohne Semester "unbekannt" mit erklärendem Tooltip. */
    private TableColumn<VersuchZeile, String> semesterSpalte() {
        TableColumn<VersuchZeile, String> spalte = spalte(Sprache.t("Semester", "Semester"), this::semesterText);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                setTooltip(!leer && UNBEKANNT.equals(text)
                        ? TooltipFabrik.geteilt(Sprache.t("Früherer Versuch, das Semester wurde nicht erfasst.", "Earlier attempt, the semester was not recorded.")) : null);
            }
        });
        return spalte;
    }

    /** Spalte "Datum": "12.02.2027" bzw. "–"; der Tooltip zeigt den Ort. */
    private static TableColumn<VersuchZeile, String> terminSpalte() {
        TableColumn<VersuchZeile, String> spalte = spalte(Sprache.t("Datum", "Date"),
                v -> v.datum() == null ? "–" : Datumsformat.datum(v.datum()));
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                VersuchZeile v = leer || getIndex() >= getTableView().getItems().size() ? null
                        : getTableView().getItems().get(getIndex());
                setTooltip(v == null || v.ort() == null ? null : TooltipFabrik.geteilt(Sprache.t("Ort: ", "Place: ") + v.ort()));
            }
        });
        return spalte;
    }

    private String semesterText(VersuchZeile versuch) {
        return versuch.semester() == null ? UNBEKANNT : semesterMitLage(studiengang, versuch.semester());
    }

    /** Spalte "Kommentar": erste Zeile, höchstens KOMMENTAR_KURZ Zeichen mit "…"; der Tooltip zeigt alles. */
    private static TableColumn<VersuchZeile, String> kommentarSpalte() {
        TableColumn<VersuchZeile, String> spalte = spalte(Sprache.t("Kommentar", "Comment"), VersuchZeile::kommentar);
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
                    String ersteZeile = text.lines().findFirst().orElse("");
                    boolean gekuerzt = ersteZeile.length() > KOMMENTAR_KURZ || !ersteZeile.equals(text);
                    setText(ersteZeile.length() > KOMMENTAR_KURZ ? ersteZeile.substring(0, KOMMENTAR_KURZ) + "…"
                            : gekuerzt ? ersteZeile + "…" : ersteZeile);
                    setTooltip(gekuerzt ? TooltipFabrik.geteilt(text) : null);
                }
            }
        });
        return spalte;
    }

    // ---------- Formular im rechten Feld ----------

    private ModulZeile frischesModul() {
        return modulService.alleModule(studiengang.getId()).stream().filter(m -> m.id().equals(modul.id()))
                .findFirst().orElse(modul);
    }

    /** ✎ und Doppelklick: das Versuch-Formular für genau diesen Versuch (Seitenpanel). */
    private void versuchBearbeiten(VersuchZeile versuch) {
        if (!weitermachenOk(versuch.id())) {
            return;
        }
        VersuchFormular formular = new VersuchFormular(modulService, klausurService, studiengang,
                VersuchFormular.Layout.SEITENPANEL, text -> nachAktion(text), this::abbrechen,
                this::versuchAusFormularLoeschen);
        try {
            formular.bearbeiten(versuch.id());
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
            return;
        }
        nachtragenKommentar = null;
        meldung.setText("");
        auswahlSetzen(versuch.id());
        rechts.zeigeFormular(formular, versuch.id());
    }

    /** "Versuch einplanen": neuer Versuch im Formular (mit Datum, Uhrzeit und Ort). */
    private void einplanenOeffnen() {
        if (!weitermachenOk(null)) {
            return;
        }
        VersuchFormular formular = new VersuchFormular(modulService, klausurService, studiengang,
                VersuchFormular.Layout.SEITENPANEL, text -> nachAktion(text), this::abbrechen, null);
        formular.neu(modul);
        nachtragenKommentar = null;
        meldung.setText("");
        auswahlSetzen(null);
        rechts.zeigeFormular(formular, null);
    }

    /** Fragt bei ungespeicherten Änderungen im offenen Formular nach; true = weitermachen. */
    private boolean weitermachenOk(Long neueVersuchId) {
        if (nachtragenKommentar != null) {
            return nachtragenSpeichernOk();
        }
        if (rechts.formularOffen()
                && (rechts.formularVersuchId() == null || !rechts.formularVersuchId().equals(neueVersuchId))) {
            return rechts.aenderungenOk();
        }
        return true;
    }

    /**
     * Zurück, "Modul bearbeiten", Seitenwechsel und Fenster schließen: Das offene Formular (Versuch oder "Früheren
     * Fehlversuch eintragen") fragt bei Änderungen "Änderungen speichern?"; Verwerfen setzt das rechte Feld zurück.
     */
    @Override
    public boolean verlassenErlaubt() {
        if (nachtragenKommentar != null) {
            boolean eingaben = nachtragenKommentar.getText() != null && !nachtragenKommentar.getText().isBlank();
            return FormularAuswahl.pruefen(eingaben, this::fehlversuchNachtragenSpeichern, this::abbrechen).weiter();
        }
        if (rechts.formularOffen()) {
            return FormularAuswahl.pruefen(rechts::hatAenderungen, rechts::formularSpeichern, this::abbrechen).weiter();
        }
        return true;
    }

    /** Das kleine Formular "Früheren Fehlversuch eintragen" mit Kommentar: bei Eingaben "Änderungen speichern?". */
    private boolean nachtragenSpeichernOk() {
        return nachtragenKommentar == null || nachtragenKommentar.getText() == null
                || nachtragenKommentar.getText().isBlank()
                || FormularAuswahl.speichernOderBleiben(this::fehlversuchNachtragenSpeichern);
    }

    /** Trägt den früheren Fehlversuch ein (wie der Knopf "Eintragen"); true = gelungen. */
    private boolean fehlversuchNachtragenSpeichern() {
        try {
            modulService.fehlversuchNachtragen(modul.id(), null, 1, nachtragenKommentar.getText());
            nachAktion(Sprache.t("Fehlversuch nachgetragen.", "Failed attempt added."));
            return true;
        } catch (IllegalArgumentException e) {
            zeigeMeldung(e.getMessage(), Color.RED);
            return false;
        }
    }

    private void auswahlSetzen(Long versuchId) {
        ignoriereAuswahl = true;
        try {
            tabelle.getSelectionModel().clearSelection();
            if (versuchId != null) {
                tabelle.getItems().stream().filter(v -> v.id().equals(versuchId)).findFirst()
                        .ifPresent(tabelle.getSelectionModel()::select);
            }
            gewaehlteVersuchId = versuchId;
        } finally {
            ignoriereAuswahl = false;
        }
    }

    /** Nach Aktualisieren, Einplanen, Eintragen oder Löschen: neu laden, nichts markiert, Zustand "nichts". */
    private void nachAktion(String text) {
        nachtragenKommentar = null;
        auswahlSetzen(null);
        aktualisieren(frischesModul());
        rechts.zeigeNichts();
        onGeaendert.run();
        if (text != null) {
            zeigeMeldung(text, Color.GREEN);
        }
    }

    /** Abbrechen: nichts markiert, Zustand "nichts ausgewählt". */
    private void abbrechen() {
        nachtragenKommentar = null;
        auswahlSetzen(null);
        rechts.zeigeNichts();
    }

    // ---------- Früheren Fehlversuch eintragen ----------

    /**
     * "Früheren Fehlversuch eintragen": ein kleines Formular im rechten Feld (Semester entfällt, das Ergebnis ist
     * "Nicht bestanden", dazu ein Kommentar). Die Logik ist die bestehende (ModulService.fehlversuchNachtragen).
     */
    private void nachtragenOeffnen() {
        if (!weitermachenOk(null)) {
            return;
        }
        auswahlSetzen(null);
        TextArea kommentar = new TextArea();
        Formularbausteine.optional(kommentar);
        kommentar.setPrefRowCount(3);
        kommentar.setWrapText(true);
        Label zaehler = new Label();
        zaehler.setStyle("-fx-font-size: 11px;");
        Runnable zaehlerAktualisieren = () -> {
            int laenge = kommentar.getText() == null ? 0 : kommentar.getText().length();
            zaehler.setText(laenge + " / " + Versuch.MAX_KOMMENTAR_LAENGE);
            zaehler.setTextFill(laenge > Versuch.MAX_KOMMENTAR_LAENGE ? Tokenfarbe.von("-token-fehler") : Tokenfarbe.von("-token-text-grau")); // Runde 10: lesbar auf dunkel
            FehlerZelle.setzen(kommentar, laenge > Versuch.MAX_KOMMENTAR_LAENGE);
        };
        kommentar.textProperty().addListener((o, a, b) -> zaehlerAktualisieren.run());
        zaehlerAktualisieren.run();
        Button eintragen = new Button(AnsichtText.EINTRAGEN);
        eintragen.getStyleClass().add("hauptknopf");
        eintragen.setOnAction(event -> {
            try {
                modulService.fehlversuchNachtragen(modul.id(), null, 1, kommentar.getText());
                nachAktion(Sprache.t("Fehlversuch nachgetragen.", "Failed attempt added."));
            } catch (IllegalArgumentException e) {
                FehlerKonzept.amFeld(kommentar, e.getMessage(), eintragen);
            }
        });
        Button abbrechenKnopf = new Button(FensterText.ABBRECHEN);
        abbrechenKnopf.setOnAction(event -> abbrechen());
        VBox box = new VBox(8, ueberschrift(Sprache.t("Früheren Fehlversuch eintragen", "Add an earlier failed attempt")),
                Formularbausteine.grauerText(Sprache.t("Für einen Versuch aus einem vorherigen Studiengang: Das Semester bleibt "
                        + "unbekannt, das Ergebnis ist 'Nicht bestanden'.", "For an attempt from a previous program: the semester stays "
                        + "unknown, the result is 'Failed'.")),
                Formularbausteine.beschriftung(Sprache.t("Kommentar", "Comment")), kommentar, zaehler, new HBox(10, eintragen, abbrechenKnopf));
        box.setPadding(new Insets(10));
        nachtragenKommentar = kommentar;
        rechts.zeigeInhalt(box);
    }

    // ---------- ✕ und "Versuch löschen" ----------

    /** "Versuch für Semester 3 gelöscht." bzw. ohne Semester "Versuch gelöscht." */
    private String geloeschtText(VersuchZeile versuch) {
        return versuch.semester() == null ? Sprache.t("Versuch gelöscht.", "Attempt deleted.")
                : Sprache.englisch() ? "Attempt for " + semesterMitLage(studiengang, versuch.semester()) + " deleted."
                : "Versuch für " + semesterMitLage(studiengang, versuch.semester()) + " gelöscht.";
    }

    /** ✕ in der Tabelle: löschen mit Rückfrage, Meldung unten. */
    private void versuchLoeschen(VersuchZeile versuch) {
        versuchAusFormularLoeschen(versuch);
    }

    /** Die einzige Lösch-Methode für Versuche: Rückfrage (Standard "Abbrechen"), löschen, alles neu laden. */
    private void versuchAusFormularLoeschen(VersuchZeile versuch) {
        try {
            if (!Formularbausteine.loeschen(VersuchLoeschenText.frage(versuch.ergebnis() != Versuchsergebnis.GEPLANT))) {
                return;
            }
            LoeschSchutz.ausfuehren(() -> modulService.versuchLoeschen(versuch.id()));
            nachAktion(geloeschtText(versuch));
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    private void zeigeMeldung(String text, Color farbe) {
        meldung.setText(text);
        meldung.setTextFill(farbe);
    }
}
