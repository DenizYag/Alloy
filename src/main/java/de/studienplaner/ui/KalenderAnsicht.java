package de.studienplaner.ui;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.Sprache;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EintragZeile;
import de.studienplaner.service.IcsExport;
import de.studienplaner.service.IcsText;
import de.studienplaner.service.JobService;
import de.studienplaner.service.JobService.EinsatzDetail;
import de.studienplaner.service.KalenderNavigation;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulAnzeige;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.Option;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Kalender-Seite: links das Formular "Eintrag hinzufügen" (feste Breite 320), in der Mitte wahlweise Tag,
 * Woche, Monat oder die Tabelle "Einträge", rechts in der Monatsansicht die Tagesliste (250). Alle Ansichten
 * teilen sich den gewählten Tag. Alle Rechnungen machen der KalenderService und die reinen Klassen
 * KalenderNavigation, KalenderLayout und TagesLayout.
 */
public class KalenderAnsicht extends HBox implements Verlassbar {

    private static final double FORMULAR_BREITE = 320;
    // bleibt deutsch: interne Schlüssel der Ansichten (case-Labels, UserData); der Knopftext kommt aus ansichtText
    private static final String ANSICHT_TAG = "Tag";
    private static final String ANSICHT_WOCHE = "Woche";
    private static final String ANSICHT_MONAT = "Monat";
    private static final String ANSICHT_EINTRAEGE = "Einträge";
    private static String ansichtText(String schluessel) {
        return switch (schluessel) {
            case ANSICHT_TAG -> Sprache.t("Tag", "Day");
            case ANSICHT_WOCHE -> Sprache.t("Woche", "Week");
            case ANSICHT_MONAT -> Sprache.t("Monat", "Month");
            default -> Sprache.t("Einträge", "Entries");
        };
    }

    private static final List<String> ANSICHTEN =List.of(ANSICHT_TAG, ANSICHT_WOCHE, ANSICHT_MONAT, ANSICHT_EINTRAEGE);

    private final KalenderService kalenderService;
    private final JobService jobService;
    private final Runnable zuTaetigkeiten;
    private final Studiengang studiengang;
    private final KalenderFormular formular;
    private final ScrollPane links;
    private final ModulService modulService;
    private final KlausurService klausurService;
    private final EinstellungService einstellungService;
    private final TableView<EintragZeile> tabelle = new TableView<>();
    private final KalenderKopf kopf;
    private final KalenderMonatsansicht monatsansicht;
    private final KalenderZeitansicht tagesansicht;
    private final KalenderZeitansicht wochenansicht;
    private final KalenderTagesliste tagesliste;
    // Suche: Feld oben, Trefferliste in der rechten Seitenleiste (statt der Tagesliste, solange gesucht wird)
    private final javafx.scene.control.TextField sucheFeld = new javafx.scene.control.TextField();
    private final javafx.scene.control.Button sucheLeeren = new javafx.scene.control.Button(Symbole.ENTFERNEN);
    private KalenderSuchliste suchliste;
    private java.util.List<de.studienplaner.service.KalenderTermin> sucheBestand;
    private final VBox tabellenSeite;
    private final VBox inhalt = new VBox();
    private final MeldungBox meldung = Formularbausteine.meldung();
    // Gewähltes Vorkommen (Hover und Auswahl) für Monat, Woche und Tag gemeinsam.
    private final VorkommenAuswahl auswahl = new VorkommenAuswahl();
    private final ToggleGroup gruppe = new ToggleGroup();
    private final Map<String, ToggleButton> knoepfe = new LinkedHashMap<>();

    // Gemeinsamer Zustand aller Ansichten: der gewählte Tag; der Monat nur für die Monatsansicht
    // (ein Klick auf einen Tag eines anderen Monats ändert den angezeigten Monat nicht).
    private LocalDate tag;
    private YearMonth monat;
    // Name der gewählten Schaltfläche.
    private String ansicht = ANSICHT_MONAT;

    /** Öffnet den Kalender in der Tagesansicht auf diesem Tag (Info-Box "Heute"). */
    public KalenderAnsicht(KalenderService kalenderService, JobService jobService, ModulService modulService,
                           KlausurService klausurService, EinstellungService einstellungService, Studiengang studiengang,
                           Runnable zuTaetigkeiten, LocalDate startTag) {
        this(kalenderService, jobService, modulService, klausurService, einstellungService, studiengang, zuTaetigkeiten);
        tagesansichtOeffnen(startTag);
    }

    /**
     * Öffnet den Kalender in der Monatsansicht im Monat des Eintrags, mit gewähltem Tag und dem Eintrag im
     * Bearbeiten-Modus (Doppelklick in der Info-Box "Heute"); bei einer Klausur öffnet sich das Versuch-Formular.
     */
    public KalenderAnsicht(KalenderService kalenderService, JobService jobService, ModulService modulService,
                           KlausurService klausurService, EinstellungService einstellungService, Studiengang studiengang,
                           Runnable zuTaetigkeiten, KalenderTermin termin) {
        this(kalenderService, jobService, modulService, klausurService, einstellungService, studiengang, zuTaetigkeiten);
        tag = termin.start().toLocalDate();
        monat = YearMonth.from(tag);
        anzeigen();
        auswahl.waehlen(VorkommenAuswahl.schluessel(termin));
        eintragBearbeiten(termin.eintragId(), termin.ursprung());
    }

    /** @param zuTaetigkeiten Link "Zu den Job-Profilen ›" im Einsatz-Formular: wechselt in den Arbeit */
    public KalenderAnsicht(KalenderService kalenderService, JobService jobService, ModulService modulService,
                           KlausurService klausurService, EinstellungService einstellungService, Studiengang studiengang,
                           Runnable zuTaetigkeiten) {
        this.kalenderService = kalenderService;
        this.einstellungService = einstellungService;
        this.jobService = jobService;
        this.zuTaetigkeiten = zuTaetigkeiten;
        this.modulService = modulService;
        this.klausurService = klausurService;
        this.studiengang = studiengang;
        this.tag = kalenderService.heute();
        this.monat = YearMonth.from(tag);

        formular = new KalenderFormular(kalenderService, jobService, studiengang.getId(),
                modulService.alleModule(studiengang.getId()), kalenderService.semesterOptionen(studiengang.getId()),
                this::formularFertig, zuTaetigkeiten == null ? null : this::zuTaetigkeitenGehen, // null: Bereich Arbeit aus, kein Link
                () -> einstellungService.wert(studiengang.getId(), Option.EINHEITSDAUER));
        formular.beiAbbrechen(this::beenden);
        formular.setPadding(new Insets(0, 10, 0, 0));
        // Das Formular kann höher sein als das Fenster: Es liegt in einem Bildlauf, nur senkrecht.
        links = new ScrollPane(formular);
        links.getStyleClass().add(Leerklick.INHALTSFELD);
        links.setFitToWidth(true);
        links.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        links.setMinWidth(FORMULAR_BREITE);
        links.setPrefWidth(FORMULAR_BREITE);
        links.setMaxWidth(FORMULAR_BREITE);
        links.setStyle("-fx-background-color: transparent;");
        links.setFocusTraversable(false);

        tabelleEinrichten();
        tabellenSeite = new VBox(10, ueberschrift(Sprache.t("Einträge", "Entries")), tabelle);
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        // Symbole an Kacheln und in Listen (Erledigt-Kreis); nach jeder Änderung laden alle Ansichten neu.
        KachelSymbole symbole = new KachelSymbole(kalenderService, jobService);
        symbole.nachAenderung(this::alleNeuLaden);        tagesliste = new KalenderTagesliste(this::termineBearbeiten, this::terminLoeschen, this::anstehendTagWaehlen,
                this::termineBearbeiten, kalenderService::jetzt,
                termin -> {
                    auswahl.waehlen(VorkommenAuswahl.schluessel(termin));
                    einzelklickVorkommen(VorkommenAuswahl.schluessel(termin));
                }, symbole);
        // Wählt man im Raster einen Eintrag, ist er in den Listen markiert (und umgekehrt).
        auswahl.beobachten(tagesliste::markieren);
        auswahl.beiEinzelklick(this::einzelklickVorkommen); // Runde 13c: Master-Detail
        monatsansicht = new KalenderMonatsansicht(kalenderService, studiengang.getId(), this::tagGewaehlt,
                this::eintragBearbeitenPerId, this::tagesansichtOeffnen, auswahl, symbole);
        tagesansicht = new KalenderZeitansicht(1, kalenderService, studiengang.getId(), this::tagGewaehlt,
                this::tagesansichtOeffnen, this::eintragBearbeitenPerId, auswahl, symbole);
        wochenansicht = new KalenderZeitansicht(7, kalenderService, studiengang.getId(), this::tagGewaehlt,
                this::tagesansichtOeffnen, this::eintragBearbeitenPerId, auswahl, symbole);
        kopf = new KalenderKopf(this::zuHeute, this::schritt, this::springen);
        kopf.exportSetzen(this::icsExportieren);
        // Erledigt-Kreis: nur das Raster wird neu gezeichnet; in den Listen wird nur der betroffene Eintrag ersetzt.
        symbole.beiErledigt(neu -> {
            rasterNeu();
            tagesliste.erledigtErsetzen(neu);
        });

        // Ansichtsleiste: Tag | Woche | Monat | Einträge.
        HBox leiste = new HBox(6);
        for (String name : ANSICHTEN) {
            ToggleButton knopf = new ToggleButton(ansichtText(name));
            knopf.getStyleClass().add("reiter-knopf"); // Pille wie die Schnellnavigation (CSS)
            knopf.setToggleGroup(gruppe);
            knopf.setUserData(name);
            knoepfe.put(name, knopf);
            leiste.getChildren().add(knopf);
        }
        ansichtsLeiste = leiste;
        sucheEinrichten(leiste);
        // Eine Ansicht bleibt immer gewählt: Ein Klick auf den aktiven Knopf macht nichts.
        gruppe.selectedToggleProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (jetzt == null) {
                vorher.setSelected(true);
                return;
            }
            ansichtWechseln((String) jetzt.getUserData());
        });
        inhalt.setSpacing(4);
        VBox.setVgrow(inhalt, Priority.ALWAYS);
        // Kompakt: wenig Abstand, damit das Zeitraster 24 Stunden ohne Scrollen zeigt.
        VBox mitte = new VBox(4, leiste, kopf, inhalt, meldung);
        HBox.setHgrow(mitte, Priority.ALWAYS);

        setSpacing(15);
        setPadding(new Insets(15));
        getChildren().addAll(links, mitte, tagesliste, suchliste);
        Formularbausteine.auswahlBeiLeerklickLoeschen(this, tabelle);
        // Bearbeiten-Modus wie im Planer (BearbeitenZustand): Auswahl (blau) und bearbeiteter Eintrag (Bernstein) sind
        // unabhängig. Ein Klick ins Leere außerhalb des Kalenderbereichs beendet den Modus (Leerklick-Hook).
        getProperties().put(Leerklick.AKTION, (Runnable) () -> {
            BearbeitenZustand.Folge folge = zustand.leerklick(formularHatAenderungen());
            if (folge == BearbeitenZustand.Folge.FRAGEN_UND_BEENDEN
                    && !FormularAuswahl.speichernOderBleiben(this::formularSpeichern)) {
                return;
            }
            if (folge != BearbeitenZustand.Folge.NICHTS) {
                beenden();
            }
        });
        gruppe.selectToggle(knoepfe.get(ANSICHT_MONAT));
    }

    // ---------- Ansichten ----------

    private KalenderNavigation.Ansicht zeitAnsicht() {
        return switch (ansicht) {
            case ANSICHT_TAG -> KalenderNavigation.Ansicht.TAG;
            case ANSICHT_WOCHE -> KalenderNavigation.Ansicht.WOCHE;
            default -> KalenderNavigation.Ansicht.MONAT;
        };
    }

    /** Der gewählte Tag bleibt beim Wechsel erhalten: Tag, Woche mit diesem Tag, Monat mit diesem Tag. */
    private void ansichtWechseln(String name) {
        ansicht = name;
        if (ANSICHT_MONAT.equals(name)) {
            monat = YearMonth.from(tag);
        }
        Node seite = switch (name) {
            case ANSICHT_TAG -> tagesansicht;
            case ANSICHT_WOCHE -> wochenansicht;
            case ANSICHT_MONAT -> monatsansicht;
            default -> tabellenSeite;
        };
        inhalt.getChildren().setAll(seite);
        VBox.setVgrow(seite, Priority.ALWAYS);
        // Die Tagesliste gehört nur zur Monatsansicht, die Kopfzeile nicht zur Tabelle.
        Formularbausteine.sichtbar(tagesliste, ANSICHT_MONAT.equals(name) && !sucheAktiv());
        Formularbausteine.sichtbar(kopf, !ANSICHT_EINTRAEGE.equals(name));
        anzeigen();
    }

    /** Baut die aktuelle Ansicht mit dem gemeinsamen Zustand neu auf (Monat, Woche oder Tag bleiben). */
    /** Schaltet die Warnungen beim Ziehen ein (weiche Regeln der Lerneinheiten); ohne Aufruf speichert das Ziehen ohne sie. */
    /** Der Knopf "Kalender-Import (ICS)" in der Ansichtsleiste (vorhandene Zeile, kein Zusatzplatz). */
    void importOeffnerSetzen(Runnable oeffnen) {
        Button knopf = new Button(de.studienplaner.service.IcsText.KNOPF);
        knopf.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.IcsText.KNOPF_TIPP));
        knopf.setOnAction(event -> oeffnen.run());
        ansichtsLeiste.getChildren().add(ANSICHTEN.size(), knopf);
    }

    void verschiebenSetzen(KalenderZeitansicht.Verschieber verschieber) {
        tagesansicht.verschiebenSetzen(verschieber);
        wochenansicht.verschiebenSetzen(verschieber);
    }

    private void anzeigen() {
        // Ein neuer Eintrag nimmt das Datum des gewählten Tages (Standarddatum).
        formular.tagWaehlen(tag);
        switch (ansicht) {
            case ANSICHT_TAG -> {
                kopf.setzen(KalenderNavigation.Ansicht.TAG, tag);
                tagesansicht.zeigen(tag);
            }
            case ANSICHT_WOCHE -> {
                kopf.setzen(KalenderNavigation.Ansicht.WOCHE, tag);
                wochenansicht.zeigen(tag);
            }
            case ANSICHT_MONAT -> {
                kopf.setzen(KalenderNavigation.Ansicht.MONAT, monat.atDay(1));
                // P5: Raster, Tagesliste und Anstehend aus einem Lesen der Einträge (früher viermal)
                KalenderService.MonatsDaten daten = kalenderService.monatsDaten(studiengang.getId(),
                        de.studienplaner.service.KalenderLayout.rasterStart(monat), de.studienplaner.service.KalenderLayout.rasterEnde(monat), tag, einstellungService.wert(studiengang.getId(), Option.ANSTEHEND_TAGE),
                        einstellungService.wert(studiengang.getId(), Option.ANSTEHEND_ANZAHL));
                monatsansicht.zeigen(monat, tag, daten.raster(), daten.eintraege());
                tagesliste.zeigen(tag, daten.amTag(), auswahl.gewaehlt());
                tagesliste.anstehendZeigen(daten.anstehend(), kalenderService.heute());
            }
            default -> laden();
        }
    }

    /** Zeichnet nur das Raster (Tag, Woche oder Monat) neu, nicht die Listen rechts. */
    private void rasterNeu() {
        switch (ansicht) {
            case ANSICHT_TAG -> tagesansicht.zeigen(tag);
            case ANSICHT_WOCHE -> wochenansicht.zeigen(tag);
            case ANSICHT_MONAT -> monatsansicht.zeigen(monat, tag);
            default -> { }
        }
    }

    // ---------- Kopfzeile ----------

    private void zuHeute() {
        tag = kalenderService.heute();
        monat = YearMonth.from(tag);
        anzeigen();
    }

    /** ‹ und ›: Der Monat verschiebt nur den angezeigten Monat, Tag und Woche den gewählten Tag. */
    private void schritt(int richtung) {
        if (ANSICHT_MONAT.equals(ansicht)) {
            monat = YearMonth.from(KalenderNavigation.verschieben(monat.atDay(1),
                    KalenderNavigation.Ansicht.MONAT, richtung));
        } else {
            tag = KalenderNavigation.verschieben(tag, zeitAnsicht(), richtung);
        }
        anzeigen();
    }

    /** Auswahl in Tag, Monat oder Jahr. */
    private void springen(LocalDate ziel) {
        LocalDate datum = KalenderNavigation.begrenzen(ziel);
        if (ANSICHT_MONAT.equals(ansicht)) {
            monat = YearMonth.from(datum);
        } else {
            tag = datum;
        }
        anzeigen();
    }

    /** Klick auf einen Eintrag von "Anstehend": Der Tag (und sein Monat) wird im Kalender gewählt. */
    private void anstehendTagWaehlen(LocalDate neu) {
        tag = neu;
        monat = YearMonth.from(neu);
        anzeigen();
    }

    /** Dateidialog, dann die Termine als .ics schreiben (Zeitraum im Service); Meldung nur im Statusband. */
    private void icsExportieren() {
        FileChooser wahl = new FileChooser();
        wahl.setTitle(IcsText.EXPORT);
        wahl.setInitialFileName(IcsText.EXPORT_DATEINAME);
        wahl.getExtensionFilters().add(new FileChooser.ExtensionFilter(IcsText.DATEI_FILTER, "*.ics"));
        File datei = wahl.showSaveDialog(kopf.getScene().getWindow());
        if (datei == null) {
            return;
        }
        Path ziel = datei.toPath();
        if (!ziel.getFileName().toString().toLowerCase().endsWith(".ics")) {
            ziel = ziel.resolveSibling(ziel.getFileName() + ".ics");
        }
        try {
            IcsExport.schreiben(ziel, kalenderService.icsText(studiengang.getId()));
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, IcsText.EXPORT_OK);
        } catch (IOException e) {
            Statusband.zeigen(MeldungBox.Typ.WARNUNG, IcsText.EXPORT_FEHLER);
        }
    }

    /** Klick auf eine Kachel oder einen Tageskopf: Der Tag ist gewählt, die Ansicht bleibt. */
    private void tagGewaehlt(LocalDate neu) {
        tag = neu;
        formular.tagWaehlen(tag);
        if (ANSICHT_MONAT.equals(ansicht)) {
            tagesliste.zeigen(tag, kalenderService.termineAmTagSortiert(studiengang.getId(), tag), auswahl.gewaehlt());
        } else {
            anzeigen();
        }
    }

    /** Doppelklick auf eine Kachel oder einen Tageskopf: die Tagesansicht dieses Tages. */
    private void tagesansichtOeffnen(LocalDate neu) {
        tag = neu;
        if (gruppe.getSelectedToggle() == knoepfe.get(ANSICHT_TAG)) {
            anzeigen();
        } else {
            gruppe.selectToggle(knoepfe.get(ANSICHT_TAG));
        }
    }

    // ---------- Tabelle ----------

    private void tabelleEinrichten() {
        // Nur "Titel" wächst (mindestens 90); alle anderen Spalten sind fest. Breiten für das feste Fenster
        // 1280 x 760: Mitte (ohne Tagesliste) = 1280 - 320 (Formular) - 2 x 15 (Rand) - 15 (Abstand) = 915,
        // Tabelle innen ca. 898. Art 105 + Modul 70 + Ort 60 + Wochentage 110 + Wöchentlich 90 + Uhrzeit 80
        // + Frist 70 + Ab 72 + Bis 72 + Aktion 72 = 801, bleiben 97 für den Titel.
        TableColumn<EintragZeile, String> art = fest(spalte(Sprache.t("Art", "Type"), EintragZeile::artName), 105);
        // Symbol der Art links vom Namen.
        art.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                int index = getIndex();
                boolean gefuellt = !leer && index >= 0 && index < getTableView().getItems().size();
                setText(leer ? null : text);
                setGraphic(gefuellt ? KalenderSymbole.symbol(getTableView().getItems().get(index).art(), Tokenfarbe.hex("-token-text-grau"))
                        : null);
                setGraphicTextGap(4);
            }
        });
        TableColumn<EintragZeile, String> titel = spalte(Sprache.t("Titel", "Title"), EintragZeile::titel);
        titel.setMinWidth(90);
        titel.setPrefWidth(140);
        textMitTooltip(titel);
        TableColumn<EintragZeile, ModulAnzeige> modul = fest(ModulZelle.spalte(Sprache.t("Modul", "Module"), modulService.anzeigeNamen(studiengang.getId()),
                EintragZeile::modulId, z -> Formularbausteine.leerAlsStrich(z.modulName())), 70);
        TableColumn<EintragZeile, String> ort = fest(spalte(Sprache.t("Ort", "Place"),
                z -> Formularbausteine.leerAlsStrich(z.ort())), 60);
        textMitTooltip(ort);

        tabelle.getColumns().add(art);
        tabelle.getColumns().add(titel);
        tabelle.getColumns().add(modul);
        tabelle.getColumns().add(ort);
        // Mit fünf Tagen ("Mo, Di, Mi, Do, Fr") ist die Spalte zu eng: Der Tooltip zeigt dann den ganzen Text.
        TableColumn<EintragZeile, String> wochentage = fest(spalte(Sprache.t("Wochentage", "Weekdays"), EintragZeile::wochentageText), 110);
        textMitTooltip(wochentage);
        tabelle.getColumns().add(wochentage);
        tabelle.getColumns().add(fest(spalte(Sprache.t("Wöchentlich", "Weekly"), EintragZeile::woechentlichText), 90));
        tabelle.getColumns().add(fest(spalte(Sprache.t("Uhrzeit", "Time"), EintragZeile::uhrzeitText), 80));
        tabelle.getColumns().add(fest(spalte(Sprache.t("Frist", "Deadline"), EintragZeile::fristText), 70));
        tabelle.getColumns().add(fest(spalte(Sprache.t("Ab", "From"), EintragZeile::abText), 72));
        tabelle.getColumns().add(fest(spalte(Sprache.t("Bis", "Until"), EintragZeile::bisText), 72));
        tabelle.getColumns().add(Formularbausteine.aktionsSpalte(this::bearbeiten, this::loeschen));
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.ausrichten(tabelle);
        tabelle.setPlaceholder(new Label(AnsichtText.NOCH_KEINE_EINTRAEGE_WAEHLE_LINKS));

        // Doppelklick auf eine gefüllte Zeile bearbeitet; der Tooltip der Zeile zeigt den ganzen Zeitplan.
        tabelle.setRowFactory(t -> {
            TableRow<EintragZeile> zeile = new TableRow<>() {
                @Override
                protected void updateItem(EintragZeile eintrag, boolean leer) {
                    super.updateItem(eintrag, leer);
                    setTooltip(leer || eintrag == null ? null : TooltipFabrik.geteilt(eintrag.zeitplanText()));
                    stilSetzen();
                }

                @Override
                public void updateSelected(boolean gewaehlt) {
                    super.updateSelected(gewaehlt);
                    stilSetzen();
                }

                // Bearbeitete Zeile: Rahmen in Bernstein, unabhängig von der Auswahl (wie im Planer).
                private void stilSetzen() {
                    EintragZeile e = getItem();
                    String stil = isEmpty() || e == null ? null : Formularbausteine.bearbeiteteZeileStil(
                            String.valueOf(e.id()).equals(zustand.bearbeiteteId()), isSelected());
                    setStyle(stil == null ? "" : stil);
                }
            };
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    bearbeiten(zeile.getItem());
                } else if (event.getClickCount() == 1 && !zeile.isEmpty() && zustand.bearbeiteteId() != null
                        && event.isStillSincePress() && !Formularbausteine.aufKnopf(event.getTarget())) {
                    einzeln(() -> bearbeiten(zeile.getItem())); // Runde 13c: Master-Detail
                }
            });
            return zeile;
        });
    }

    /** Feste Breite (min = bevorzugt = max). */
    private static <T> TableColumn<EintragZeile, T> fest(TableColumn<EintragZeile, T> spalte, double breite) {
        spalte.setMinWidth(breite);
        spalte.setPrefWidth(breite);
        spalte.setMaxWidth(breite);
        return spalte;
    }

    /** Text der Zelle, der Tooltip zeigt ihn vollständig. */
    private static void textMitTooltip(TableColumn<EintragZeile, String> spalte) {
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                setTooltip(leer || text == null || text.isEmpty() ? null : TooltipFabrik.geteilt(text));
            }
        });
    }

    /** Tabelle neu laden (Service sortiert nach Typ, Art, Titel). */
    private void laden() {
        tabelle.getItems().setAll(kalenderService.alleEintraege(studiengang.getId()));
    }

    /** Nach Speichern, Ändern und Löschen: alle Ansichten neu; Monat, Woche, Tag und Auswahl bleiben. */
    private void alleNeuLaden() {
        laden();
        anzeigen();
        sucheBestand = null; // Einträge haben sich geändert: Die Suche liest neu
        sucheAktualisieren();
    }

    // ---------- Suche ----------

    private boolean sucheAktiv() {
        return !sucheFeld.getText().isBlank();
    }

    /** Das Suchfeld rechts neben den Ansichten: Suche beim Tippen, ✕ und Esc leeren es (dann kommt die Tagesliste zurück). */
    private void sucheEinrichten(HBox leiste) {
        suchliste = new KalenderSuchliste(this::sucheSpringen);
        Formularbausteine.sichtbar(suchliste, false);
        sucheFeld.setPromptText(de.studienplaner.service.KalenderText.SUCHE_PLATZHALTER);
        sucheFeld.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.KalenderText.SUCHE_TIPP));
        sucheFeld.setPrefWidth(200);
        sucheFeld.setMaxWidth(200);
        sucheLeeren.getStyleClass().add("symbol-knopf");
        sucheLeeren.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.KalenderText.SUCHE_LEEREN_TIPP));
        sucheLeeren.setAccessibleText(de.studienplaner.service.KalenderText.SUCHE_LEEREN_TIPP);
        sucheLeeren.setOnAction(event -> sucheFeld.clear());
        Formularbausteine.sichtbar(sucheLeeren, false);
        sucheFeld.textProperty().addListener((eigenschaft, vorher, jetzt) -> {
            Formularbausteine.sichtbar(sucheLeeren, !jetzt.isBlank());
            sucheAktualisieren();
        });
        sucheFeld.setOnKeyPressed(event -> {
            if (event.getCode() == javafx.scene.input.KeyCode.ESCAPE && !sucheFeld.getText().isEmpty()) {
                sucheFeld.clear();
                event.consume();
            }
        });
        javafx.scene.layout.Region abstand = new javafx.scene.layout.Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox suche = new HBox(2, sucheFeld, sucheLeeren);
        suche.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        leiste.getChildren().addAll(abstand, suche);
    }

    /** Rechnet die Trefferliste neu (leeres Feld: Liste weg, Tagesliste zurück). */
    private void sucheAktualisieren() {
        boolean aktiv = sucheAktiv();
        Formularbausteine.sichtbar(suchliste, aktiv);
        Formularbausteine.sichtbar(tagesliste, !aktiv && ANSICHT_MONAT.equals(ansicht));
        if (!aktiv) {
            sucheBestand = null;
            return;
        }
        if (sucheBestand == null) {
            java.time.LocalDate heute = kalenderService.heute();
            sucheBestand = kalenderService.termineImZeitraum(studiengang.getId(), heute.minusDays(de.studienplaner.service.KalenderSuche.RUECKBLICK_TAGE),
                    heute.plusDays(de.studienplaner.service.KalenderSuche.VORAUS_TAGE));
        }
        java.util.Map<String, String> kuerzel = new java.util.HashMap<>();
        java.util.Map<Long, String> namen = modulService.anzeigeNamen(studiengang.getId());
        modulService.alleModule(studiengang.getId()).forEach(z -> kuerzel.put(z.name(), namen.getOrDefault(z.id(), z.name())));
        suchliste.zeigen(de.studienplaner.service.KalenderSuche.suche(sucheBestand, sucheFeld.getText(), kuerzel));
    }

    /** Klick auf einen Treffer: Der Kalender springt zu seinem Tag (aus der Tabelle "Einträge" in den Monat). */
    private void sucheSpringen(java.time.LocalDate datum) {
        if (ANSICHT_EINTRAEGE.equals(ansicht)) {
            gruppe.selectToggle(knoepfe.get(ANSICHT_MONAT));
        }
        anstehendTagWaehlen(datum);
    }

    /** Das Suchfeld (für Tests). */
    javafx.scene.control.TextField sucheFeldFuerTest() {
        return sucheFeld;
    }

    /** Die Trefferliste (für Tests). */
    KalenderSuchliste suchlisteFuerTest() {
        return suchliste;
    }

    /** Das Datum des gewählten Tages (für Tests). */
    java.time.LocalDate gewaehlterTagFuerTest() {
        return tag;
    }

    /** Runde 13c (für Tests): ein einfacher Klick auf das Vorkommen wie in der Tagesliste; Doppelklick wie dort. */
    void einzelklickFuerTest(KalenderTermin termin) {
        auswahl.waehlen(VorkommenAuswahl.schluessel(termin));
        einzelklickVorkommen(VorkommenAuswahl.schluessel(termin));
    }

    void doppelklickFuerTest(KalenderTermin termin) {
        termineBearbeiten(termin);
    }

    /** Der Schlüssel des Eintrags im Formular (null = keiner). */
    String bearbeitetFuerTest() {
        return zustand.bearbeiteteId();
    }

    // ---------- Bearbeiten und Löschen ----------

    // Zustand des Bearbeiten-Modus: Schlüssel "<id>" für Einträge, "klausur-<versuchId>" für Klausuren.
    private final BearbeitenZustand<String> zustand = new BearbeitenZustand<>();
    // Gesetzt, solange links das Versuch-Formular einer Klausur steht.
    private VersuchFormular klausurFormular;
    // Gesetzt, solange links das Panel eines importierten Termins steht (Kalender-Import ICS).
    private ImportTerminPanel importPanel;
    private ImportTerminPanel.AlleZuordnen importAlle;

    /** "Zuordnung ändern" bei einem importierten Termin gilt auf Wunsch für alle Termine dieses Typs (Kalender-Import-Service). */
    void importAlleSetzen(ImportTerminPanel.AlleZuordnen alle) {
        this.importAlle = alle;
    }
    private HBox ansichtsLeiste;

    private boolean formularHatAenderungen() {
        if (importPanel != null) {
            return importPanel.hatAenderungen();
        }
        if (klausurFormular != null) {
            return klausurFormular.hatAenderungen();
        }
        // Auch der Neu-Modus mit Eingaben zählt: Sie gehen nie ohne Rückfrage verloren.
        return formular.hatAenderungen();
    }

    /**
     * Seitenwechsel und Fenster schließen: Das offene Formular (Eintrag oder Klausur) fragt bei Änderungen; Verwerfen setzt
     * das Formular zurück (beenden).
     */
    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(this::formularHatAenderungen, this::formularSpeichern, this::beenden).weiter();
    }

    /** Link "Zu den Job-Profilen ›" im Einsatz-Formular: bei ungespeicherten Änderungen erst fragen, dann wechseln. */
    private void zuTaetigkeitenGehen() {
        boolean offen = formular.gewaehlteArtIstArbeit() && formular.hatAenderungen();
        if (FormularAuswahl.pruefen(offen, this::formularSpeichern, this::beenden).weiter()) {
            zuTaetigkeiten.run();
        }
    }

    private boolean formularSpeichern() {
        return importPanel != null ? importPanel.speichern() : klausurFormular != null ? klausurFormular.speichern() : formular.speichern();
    }

    /** Kennzeichnet den bearbeiteten Eintrag in allen Darstellungen (oder hebt die Kennzeichnung auf). */
    private void markierungAktualisieren() {
        String schluessel = zustand.bearbeiteteId();
        auswahl.bearbeitetSetzen(schluessel);
        tagesliste.bearbeitetSetzen(schluessel);
        tabelle.refresh();
    }

    /**
     * Zurück in den Ausgangszustand: links "Eintrag hinzufügen", nichts bearbeitet, die blaue Auswahl aufgehoben.
     * Gilt nach Aktualisieren, Abbrechen, Löschen, Leerklick und beim Laden eines anderen Eintrags (dann setzt
     * laden() die Kennzeichnung neu).
     */
    private void beenden() {
        beenden(true);
    }

    private void beenden(boolean formularLeeren) {
        zustand.beendet();
        klausurFormular = null;
        importPanel = null;
        links.setContent(formular);
        if (formularLeeren) {
            formular.zuruecksetzen(); // nach dem Speichern hat das Formular sich selbst geleert (und meldet "gespeichert")
        }
        auswahl.aufheben();
        tabelle.getSelectionModel().clearSelection();
        markierungAktualisieren();
    }

    /** Das Formular hat gespeichert oder gelöscht: Ausgangszustand, alle Ansichten neu. */
    private void formularFertig() {
        beenden(false);
        alleNeuLaden();
    }

    /**
     * Lädt einen Eintrag ins Formular (Doppelklick, ✎). Derselbe Eintrag, der schon bearbeitet wird: nichts passiert,
     * die Eingaben bleiben. Ein anderer Eintrag mit ungespeicherten Änderungen: erst "Änderungen speichern?".
     */
    private void laden(String schluessel, java.util.function.BooleanSupplier ladeAktion) {
        laden(schluessel, null, ladeAktion);
    }

    /** Der Schlüssel ist Eintrag UND Vorkommen: Ein anderer Tag derselben Serie lädt das Formular neu. */
    private void laden(String schluessel, LocalDate vorkommen, java.util.function.BooleanSupplier ladeAktion) {
        BearbeitenZustand.Folge folge = perEinzelklick ? zustand.einzelklickImFormular(schluessel, vorkommen, formularHatAenderungen())
                : zustand.doppelklick(schluessel, vorkommen, formularHatAenderungen());
        if (folge == BearbeitenZustand.Folge.NICHTS) {
            return;
        }
        if (folge == BearbeitenZustand.Folge.FRAGEN_UND_LADEN
                && !FormularAuswahl.speichernOderBleiben(this::formularSpeichern)) {
            return;
        }
        if (ladeAktion.getAsBoolean()) {
            zustand.geladen(schluessel, vorkommen);
            markierungAktualisieren();
        }
    }

    // Runde 13c (Master-Detail): true während eines einfachen Klicks; laden() fragt dann BearbeitenZustand.einzelklickImFormular.
    private boolean perEinzelklick;

    private void einzeln(Runnable laden) {
        perEinzelklick = true;
        try {
            laden.run();
        } finally {
            perEinzelklick = false;
        }
    }

    /**
     * Runde 13c (Master-Detail): Steht ein Eintrag im Formular, lädt ein einfacher Klick auf ein anderes Vorkommen (Raster, Listen)
     * dieses, bei ungespeicherten Änderungen erst nach der Rückfrage. Ohne bearbeiteten Eintrag wählt der Klick nur aus.
     */
    private void einzelklickVorkommen(String vorkommen) {
        if (vorkommen == null || zustand.bearbeiteteId() == null) {
            return;
        }
        einzeln(() -> {
            if (vorkommen.startsWith("klausur-")) {
                klausurInfoZeigen(Long.valueOf(vorkommen.substring("klausur-".length())));
            } else if (vorkommen.contains("|")) {
                Long id = Long.valueOf(vorkommen.substring(0, vorkommen.indexOf('|')));
                eintragBearbeiten(id, vorkommenAusAuswahl(id));
            }
        });
    }

    /** ✎ und Doppelklick in der Tabelle: das Formular links lädt den Eintrag (bei Arbeit den ersten Einsatz). */
    private void bearbeiten(EintragZeile zeile) {
        bearbeiten(zeile, null);
    }

    /** Wie oben mit dem gewählten Tag (bei Arbeit: der Einsatz, für den "Nur diesen Einsatz" gilt). */
    private void bearbeiten(EintragZeile zeile, LocalDate vorkommen) {
        // Bei einer Serie (jede wiederholende Art) gilt der gewählte Tag für "Nur diesen …".
        LocalDate tag = kalenderService.istSerie(zeile.id()) ? ersterEinsatz(zeile, vorkommen) : null;
        laden(String.valueOf(zeile.id()), tag, () -> {
            meldung.setText("");
            klausurFormular = null;
            importPanel = null;
            java.util.Optional<String> quelle = kalenderService.importQuelle(zeile.id());
            if (quelle.isPresent()) { // importierter Termin: nur Modul und "Anwesenheitspflicht", Zeit und Titel kommen aus der Datei
                importPanel = new ImportTerminPanel(kalenderService, modulService.alleModule(studiengang.getId()), zeile,
                        de.studienplaner.service.IcsVorschau.Quelle.anzeige(quelle.get()), this::formularFertig, this::beenden);
                importPanel.alleSetzen(importAlle);
                links.setContent(importPanel);
                return true;
            }
            links.setContent(formular);
            formular.bearbeiten(zeile, tag);
            return true;
        });
    }

    /** Der Tag eines Einsatzes: der gewünschte, wenn es ihn gibt, sonst der erste Einsatz der Serie. */
    private LocalDate ersterEinsatz(EintragZeile zeile, LocalDate gewuenscht) {
        LocalDate start = zeile.eingabe().startdatum();
        if (start == null) {
            return gewuenscht;
        }
        LocalDate von = gewuenscht != null ? gewuenscht : start;
        return kalenderService.termineImZeitraum(studiengang.getId(), von, von.plusDays(7)).stream()
                .filter(t -> t.eintragId().equals(zeile.id())).map(KalenderTermin::ursprung).sorted().findFirst()
                .orElse(start);
    }

    /** Aus der Tagesliste: den ganzen Eintrag (die Serie) bearbeiten, bei Arbeit mit diesem Tag. */
    private void termineBearbeiten(KalenderTermin termin) {
        eintragBearbeiten(termin.eintragId(), termin.ursprung());
    }

    /** Doppelklick auf Balken, Block oder Marker: lädt den Eintrag im Formular links. */
    private void eintragBearbeitenPerId(Long id) {
        eintragBearbeiten(id, vorkommenAusAuswahl(id));
    }

    /** Der Tag des gewählten Vorkommens dieses Eintrags (der erste Klick eines Doppelklicks wählt es); sonst null. */
    private LocalDate vorkommenAusAuswahl(Long id) {
        String gewaehlt = auswahl.gewaehlt();
        if (gewaehlt == null || !gewaehlt.startsWith(id + "|")) {
            return null;
        }
        try {
            return java.time.LocalDateTime.parse(gewaehlt.substring((id + "|").length())).toLocalDate();
        } catch (java.time.format.DateTimeParseException fehler) {
            return null;
        }
    }

    private void eintragBearbeiten(Long id, LocalDate vorkommen) {
        if (id <= KalenderTermin.BEWERBUNG_BASIS) {
            return; // Runde 15: Frist und Gespräch einer Bewerbung ändert man auf der Seite Bewerbungen
        }
        if (id < 0) {
            // Klausuren haben eine negative Id (-versuchId): links das Versuch-Formular.
            klausurInfoZeigen(-id);
            return;
        }
        kalenderService.eintragZeile(id).ifPresent(zeile -> bearbeiten(zeile, vorkommen)); // P5: nur diesen Eintrag laden
    }

    /**
     * Doppelklick auf eine Klausur: links das gemeinsame Versuch-Formular (alle Felder bearbeitbar, ohne Löschen).
     * Nach dem Speichern lädt der Kalender neu; Abbrechen bringt das Eintrags-Formular zurück.
     */
    private void klausurInfoZeigen(Long versuchId) {
        laden("klausur-" + versuchId, () -> {
            meldung.setText("");
            try {
                VersuchFormular klausur = new VersuchFormular(modulService, klausurService, studiengang,
                        VersuchFormular.Layout.SEITENPANEL, text -> {
                            beenden();
                            alleNeuLaden();
                            meldung.setText(text);
                            meldung.setTextFill(Tokenfarbe.von("-konto-plus"));
                        }, this::beenden, null);
                klausur.setPadding(new Insets(0, 10, 0, 0));
                klausur.bearbeiten(versuchId);
                klausurFormular = klausur;
                links.setContent(klausur);
                return true;
            } catch (IllegalArgumentException fehler) {
                meldung.setText(fehler.getMessage());
                meldung.setTextFill(Tokenfarbe.von("-token-fehler"));
                return false;
            }
        });
    }

    private void terminLoeschen(KalenderTermin termin) {
        if (termin.art() == KalenderArt.ARBEIT) {
            arbeitLoeschen(termin);
            return;
        }
        // Eintrag einer Serie: "Nur diesen …" (entfällt) / "Ganze Serie" / "Abbrechen"; sonst wie bisher.
        if (!termin.istKlausur() && kalenderService.istSerie(termin.eintragId())) {
            serieLoeschen(termin);
            return;
        }
        eintragLoeschen(termin.eintragId(), termin.titel());
    }

    /** ✕ bei einem Eintrag einer Serie (Termin oder Aufgabe): Der Tag entfällt oder die ganze Serie wird gelöscht. */
    private void serieLoeschen(KalenderTermin termin) {
        var wahl = EinsatzLoeschen.serieFragen(termin.art(), termin.titel(), termin.start().toLocalDate());
        if (wahl.isEmpty()) {
            return;
        }
        if (wahl.get() == JobService.Umfang.SERIE) {
            eintragLoeschenOhneFrage(termin.eintragId(), termin.titel());
            return;
        }
        try {
            kalenderService.entfaelltSetzen(termin.eintragId(), termin.ursprung(), true);
            if (String.valueOf(termin.eintragId()).equals(zustand.bearbeiteteId())) {
                beenden();
            }
            alleNeuLaden();
            meldung.setText(Sprache.englisch()
                    ? "'" + termin.titel() + "' is cancelled on " + Datumsformat.datum(termin.start().toLocalDate()) + "."
                    : "'" + termin.titel() + "' am " + Datumsformat.datum(termin.start().toLocalDate()) + " entfällt.");
            meldung.setTextFill(Tokenfarbe.von("-konto-plus"));
        } catch (IllegalArgumentException fehler) {
            meldung.setText(fehler.getMessage());
            meldung.setTextFill(Tokenfarbe.von("-token-fehler"));
        }
    }

    /**
     * ✕ bei einem Einsatz in den Listen: Gehört er zu einer Serie, fragt der Dialog "Nur diesen Einsatz" (Ausgefallen,
     * rückgängig machbar) oder "Ganze Serie"; bei einem einzelnen Einsatz wie bisher.
     */
    private void arbeitLoeschen(KalenderTermin termin) {
        try {
            EinsatzDetail detail = jobService.einsatzDetail(termin.eintragId(), termin.ursprung());
            String text = EinsatzLoeschen.fragenUndLoeschen(jobService, detail.eintragId(), detail.ursprung(),
                    termin.titel(), detail.serie());
            if (text == null) {
                return;
            }
            if (String.valueOf(termin.eintragId()).equals(zustand.bearbeiteteId())) {
                beenden();
            }
            alleNeuLaden();
            meldung.setText(text);
            meldung.setTextFill(Tokenfarbe.von("-konto-plus"));
        } catch (IllegalArgumentException fehler) {
            meldung.setText(fehler.getMessage());
            meldung.setTextFill(Tokenfarbe.von("-token-fehler"));
        }
    }

    private void loeschen(EintragZeile zeile) {
        eintragLoeschen(zeile.id(), zeile.titel());
    }

    /** ✕ (Tabelle und Tagesliste): nach Rückfrage den ganzen Eintrag löschen (Standard "Abbrechen"). */
    private void eintragLoeschen(Long id, String titel) {
        if (!Formularbausteine.loeschen(de.studienplaner.service.RueckfrageText.eintragLoeschen(titel))) {
            return;
        }
        eintragLoeschenOhneFrage(id, titel);
    }

    private void eintragLoeschenOhneFrage(Long id, String titel) {
        try {
            kalenderService.eintragLoeschen(id);
            if (String.valueOf(id).equals(zustand.bearbeiteteId())) {
                beenden();
            }
            alleNeuLaden();
            meldung.setText(Sprache.englisch() ? "Entry '" + titel + "' deleted." : "Eintrag '" + titel + "' gelöscht.");
            meldung.setTextFill(Tokenfarbe.von("-konto-plus"));
        } catch (IllegalArgumentException fehler) {
            meldung.setText(fehler.getMessage());
            meldung.setTextFill(Tokenfarbe.von("-token-fehler"));
        }
    }
}
