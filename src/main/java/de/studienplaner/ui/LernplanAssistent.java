package de.studienplaner.ui;

import de.studienplaner.service.EntwurfText;
import de.studienplaner.service.Sprache;
import de.studienplaner.service.KlausurGruppen;
import de.studienplaner.service.LernfreieZeit;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.Lernstufe;
import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.LernplanEntwurf;
import de.studienplaner.service.LernplanSemester;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LernplanStatus;
import de.studienplaner.service.LernplanText;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import de.studienplaner.service.LernplanUebersicht;
import de.studienplaner.service.LernplanWochenplan;
import de.studienplaner.service.MaterialplanText;
import de.studienplaner.service.ModulAnzeige;
import de.studienplaner.service.Navigationsziel;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Der Ablauf "Neuer Lernplan": 1 Module, 2 Wochenplan, 3 Speichern. Schritt 1 fragt, für welches Semester geplant wird, und zeigt je
 * Modul mit Prüfung ein Wort: Reicht, Knapp, Reicht nicht. Rechts steht das Panel des gewählten Moduls mit dem Satz, was fehlt, und EINER
 * Empfehlung als Hauptknopf (mit dem Effekt im Knopftext). Alle Zahlen und Texte kommen aus {@link LernplanService} und
 * {@link LernplanText}; die Seite rechnet nichts. Der Entwurf lebt im Speicher; Verlassen mit Änderungen fragt über den AenderungenDialog.
 */
final class LernplanAssistent extends BorderPane implements Verlassbar, de.studienplaner.service.EntwurfAblauf {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    /** Die Breite der Spur eines Schalters (aus dem CSS, Raster 4/8), für die Breite der Spalte Material. */
    private static final double SCHALTER_SPUR = 28; // kompakter Schalter in der Tabelle (schalter-klein)
    /** Zeilenhöhe der Tabelle; mit der Spalte Material zwei Zeilen hoch (oben Text und Link, darunter der Schalter), Raster 4. */
    private static final double ZEILE = 32;
    private static final double ZEILE_MIT_MATERIAL = 44;
    private double zeilenHoehe = ZEILE;

    private final LernplanService service;
    private final Long profilId;
    private final Runnable zurueck;
    private final Consumer<Navigationsziel> navigation;
    private final BiConsumer<Long, Runnable> versuchOeffner;
    private Consumer<Long> planOeffner = id -> { };
    // Öffnet einen gespeicherten Plan im angegebenen Schritt (Rückweg aus dem Planer); ohne Verdrahtung wie planOeffner.
    private BiConsumer<Long, Integer> planSchrittOeffner = (id, schritt) -> planOeffner.accept(id);
    /** Öffnet einen zwischengespeicherten Entwurf (Nummer). */
    private Consumer<Long> entwurfOeffner = id -> { };
    /** Öffnet einen Plan (Nummer) aus dem zwischengespeicherten Entwurf (Nummer, kann null sein). */
    private BiConsumer<Long, Long> planVomEntwurfOeffner = (plan, entwurf) -> { };
    // Links mit Kontext (Semester für den Planer, Reiter der Optionen); ohne Setter geht nur das Ziel an "navigation".
    private BiConsumer<Navigationsziel, Object> navigationKontext;
    private final LernplanEntwurf entwurf;
    private LernplanEntwurf ausgang;

    private void ausgangSetzen() {
        ausgang = entwurf.kopie();
        beruehrt = false;
    }
    private final SchrittAnzeige schritte = new SchrittAnzeige(LernplanText.SCHRITTE.size(), this::geheZu);
    private final TableView<ModulZeile> tabelle = new TableView<>();
    private final TrackerRechts panel = new TrackerRechts();
    private final VBox schritt1 = new VBox(14);
    private final VBox lernfreiZeilen = new VBox(6);
    private VBox platzhalterOhneModule;
    /** P6: die Erklärung im Platzhalter als Referenz (ausgetauscht ohne Kinder-Index). */
    private Node ohneModuleText;
    private final List<LernfreiZeile> lernfrei = new ArrayList<>();
    private final VBox inhalt = new VBox();
    private ImportFuss.Knoepfe fuss;
    private int aktuell;
    private boolean laedt;
    // true, sobald der Nutzer einen Schritt vorwärts gegangen ist; allein zurückblättern setzt es nicht, der unberührte Start fragt nicht
    private boolean beruehrt;
    // true nach "Plan speichern" und beim Wechsel in den vorhandenen Plan: Der Ablauf ist erledigt, das Verlassen fragt nicht mehr
    private boolean fertig;
    // Frage beim Bearbeiten eines gespeicherten Plans (ohne Entwurf); Tests ersetzen sie
    static java.util.function.Supplier<FormularAuswahl.Antwort> aenderungenFrage = AenderungenDialog::fragen;
    private HakenSpalte<ModulZeile> haken;
    private TableColumn<ModulZeile, ModulAnzeige> modulSpalte;
    private List<ModulZeile> zeilen = List.of();
    private Map<Long, String> anzeigeNamen = Map.of();
    private Map<Long, Integer> termine = Map.of();
    // Materialplan je Modul (Schritt 1): null = nicht verdrahtet (die Spalte bleibt dann leer); Status und Kurzstatus werden beim Rechnen geholt
    private MaterialZugriff material;
    private Map<Long, de.studienplaner.model.ModulStatus> materialStati = Map.of();
    private Map<Long, String> materialKurz = Map.of();
    // Die Summe je Modul ("14 Stück") für die Zelle; die Aufschlüsselung (materialKurz) steht im Tooltip.
    private Map<Long, String> materialSumme = Map.of();
    private TableColumn<ModulZeile, ModulZeile> materialSpalte;
    // Schalter "Stoff einplanen" je Modul in der Spalte Material: nur Module mit Material haben eine Wahl (An = true); materialLaedt: Der Zustand
    // wird nur angezeigt, der Entwurf bleibt unberührt
    private Map<Long, Boolean> materialModule = Map.of();
    private boolean materialLaedt;
    // die orange Hinweiszeile in Schritt 2: Stücke ohne Platz (null = keine)
    private MeldungBox materialHinweis;
    // die letzte Warnung nach dem Ziehen einer Einheit (orange Zeile über dem Wochenplan, nicht nur im Statusband); null = keine
    private String ziehWarnung;
    private MeldungBox ziehHinweis;
    // die gewählte Zeile ohne Haken oder gesperrt (für das Panel); sonst null
    private ModulZeile andereZeile;
    private boolean nameVomNutzer;
    private TextField nameFeld;
    private ComboBox<Lernstufe> zielAlle;
    private ComboBox<LernplanSemester.Wahl> semesterBox;
    private DatePicker startFeld;
    // Zwischenspeichern: null = der Ablauf kennt keine Entwürfe (zum Beispiel beim Bearbeiten eines gespeicherten Plans)
    private EntwurfSteuerung entwurfSteuerung;
    private LernplanAnalyse.Ergebnis ergebnis;
    private LernplanWochenplanAnsicht wochenplanAnsicht;
    private Node zusammenfassung;
    private TableView<UebersichtZeile> uebersicht;
    private Long gewaehltesModul;

    /** Die Frage, wenn es für das Semester schon einen Plan gibt: den bearbeiten oder einen neuen (mit den freien Modulen) anlegen. */
    enum Konflikt { BEARBEITEN, NEU, ABBRECHEN }

    interface Dialoge {
        Konflikt konflikt(String semester);
    }

    /** Der echte Dialog: drei Knöpfe, "Abbrechen" ist die Voreinstellung. */
    private static Konflikt konfliktDialog(String semester) {
        javafx.scene.control.ButtonType bearbeiten = new javafx.scene.control.ButtonType(LernplanText.KONFLIKT_BEARBEITEN,
                javafx.scene.control.ButtonBar.ButtonData.OTHER);
        javafx.scene.control.ButtonType neu = new javafx.scene.control.ButtonType(LernplanText.KONFLIKT_NEU,
                javafx.scene.control.ButtonBar.ButtonData.OTHER);
        javafx.scene.control.ButtonType abbrechen = new javafx.scene.control.ButtonType(Sprache.t("Abbrechen", "Cancel"),
                javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE);
        javafx.scene.control.Alert dialog = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION,
                LernplanText.konfliktText(semester), bearbeiten, neu, abbrechen);
        Formularbausteine.stylen(dialog.getDialogPane()); // Runde 10: dunkles Design auch im Dialog
        dialog.setTitle(LernplanText.KONFLIKT_TITEL);
        dialog.setHeaderText(null);
        dialog.getDialogPane().lookupButton(abbrechen).requestFocus();
        java.util.Optional<javafx.scene.control.ButtonType> antwort = dialog.showAndWait();
        return antwort.filter(a -> a == bearbeiten).map(a -> Konflikt.BEARBEITEN)
                .orElseGet(() -> antwort.filter(a -> a == neu).map(a -> Konflikt.NEU).orElse(Konflikt.ABBRECHEN));
    }

    private Dialoge dialoge = LernplanAssistent::konfliktDialog;

    LernplanAssistent(LernplanService service, Long profilId, Runnable zurueck, Consumer<Navigationsziel> navigation) {
        this(service, profilId, null, zurueck, navigation, (versuch, danach) -> { });
    }

    LernplanAssistent(LernplanService service, Long profilId, Long planId, Runnable zurueck, Consumer<Navigationsziel> navigation) {
        this(service, profilId, planId, zurueck, navigation, (versuch, danach) -> { });
    }

    /**
     * @param planId         die Nummer eines gespeicherten Plans zum Bearbeiten; null = neuer Plan
     * @param navigation     führt zu einer anderen Seite (Links in den Texten)
     * @param versuchOeffner öffnet das Formular "Prüfungsversuch bearbeiten" für einen Versuch; der Rückruf läuft nach dem Speichern
     */
    LernplanAssistent(LernplanService service, Long profilId, Long planId, Runnable zurueck, Consumer<Navigationsziel> navigation,
                      BiConsumer<Long, Runnable> versuchOeffner) {
        this.service = service;
        this.profilId = profilId;
        this.zurueck = zurueck;
        this.navigation = navigation;
        this.navigationKontext = (ziel, kontext) -> navigation.accept(ziel);
        this.versuchOeffner = versuchOeffner;
        this.entwurf = planId == null ? service.neuerEntwurf(profilId) : service.entwurfVon(planId);
        if (planId == null) {
            this.entwurf.setName(LernplanSemester.standardName(entwurf.semester()));
        } else {
            nameVomNutzer = true;
        }
        ausgangSetzen();

        Label titel = Formularbausteine.ueberschrift(LernplanText.ABLAUF_TITEL);
        Label erklaerung = HilfeLink.satz(LernplanText.ABLAUF_ERKLAERUNG, "optionen-erklaerung");
        VBox text = new VBox(4, titel, erklaerung);
        text.setPadding(new Insets(4, 15, 0, 15));
        setTop(new VBox(6, schritte, text));

        panel.setMinHeight(300);
        VBox links = new VBox(6, tabelleAufbauen(), TabellenHinweis.doppelklick(), InfoHinweis.tippZeile(LernplanText.HAKEN_ALLE_HINWEIS));
        HBox tabelleUndPanel = new HBox(12, links, panel);
        tabelleUndPanel.setAlignment(Pos.TOP_LEFT);
        HBox.setHgrow(links, Priority.ALWAYS);
        schritt1.getChildren().addAll(einstellungen(), lernfreieZeit(), tabelleUndPanel, new VBox(2, optionenZeile(), stufenInfo()));
        schritt1.setPadding(new Insets(8, 15, 15, 15));
        inhalt.getChildren().add(schritt1);
        setCenter(inhalt);

        for (LernfreieZeit.Zeitraum z : entwurf.lernfrei()) {
            zeileEinfuegen(z.von(), z.bis(), false);
        }
        neuBerechnen();
        zeigeSchritt(0);
    }

    // ---------------------------------------------------------------- Schritte

    private void geheZu(int ziel) {
        if (ziel == aktuell || sperrGrund(ziel) != null) {
            return;
        }
        beruehrt |= ziel > aktuell; // vorwärts gilt als Bedienung, allein zurückblättern nicht
        if (ziel == 1 && ergebnis != null && !service.analyse(profilId, entwurf).equals(ergebnis)) {
            materialplanGeaendert(); // seit der letzten Rechnung hat sich etwas geändert (zum Beispiel der Materialplan): erst neu rechnen, dann den Wochenplan zeigen
        }
        zeigeSchritt(ziel);
    }

    /** Warum ein Schritt nicht erreichbar ist (null = erreichbar). */
    private String sperrGrund(int schritt) {
        if (schritt == 0) {
            return null;
        }
        if (!hatModulMitTermin()) {
            if (ergebnis != null && !ergebnis.module().isEmpty()) {
                return LernplanText.KEIN_TERMIN_ANGEHAKT; // Module da, aber keines mit Termin
            }
            return ergebnis != null && zeilen.stream().anyMatch(ModulZeile::abgewaehlt)
                    ? LernplanText.KEIN_MODUL_ANGEHAKT : LernplanText.WEITER_GRUND;
        }
        if (lernfrei.stream().anyMatch(LernfreiZeile::halb)) {
            return LernplanText.LERNFREI_HALB;
        }
        if (lernfrei.stream().anyMatch(z -> !z.gueltig())) {
            return LernplanText.LERNFREI_SPERRE;
        }
        if (schritt == 2 && (entwurf.name() == null || entwurf.name().isBlank())) {
            return LernplanText.NAME_FEHLT;
        }
        return null;
    }

    private boolean hatModulMitTermin() {
        return ergebnis != null && ergebnis.module().stream().anyMatch(m -> LernplanStatus.von(m) != null);
    }

    private void zeigeSchritt(int schritt) {
        aktuell = schritt;
        inhalt.getChildren().setAll(schritt == 0 ? schritt1 : schritt == 1 ? wochenplan() : speichernSeite());
        schritteAktualisieren();
    }

    /** Schritt 2: der Vorschlag als Wochenplan im Kalenderstil (nichts ist änderbar, "Neu berechnen" rechnet mit den aktuellen Zielen). */
    private Node wochenplan() {
        return wochenplan(null);
    }

    /** Der Wochenplan neu gebaut in derselben Woche wie der jetzige (nach Ziehen, Mischen und Neu berechnen springt die Ansicht nicht auf die erste Woche). */
    private Node wochenplanBehalten() {
        return wochenplan(wochenplanAnsicht == null ? null : wochenplanAnsicht.montag());
    }

    private Node wochenplan(LocalDate woche) {
        LocalDate erste = LernplanWochenplan.ersteWoche(entwurf.planStart(), service.heute());
        LocalDate letzte = LernplanWochenplan.letzteWoche(erste, ergebnis.einheiten(), ergebnis.module());
        LernplanWochenplanAnsicht ansicht = new LernplanWochenplanAnsicht(ergebnis, service.anzeigeNamen(profilId),
                service.belegteTermine(profilId, entwurf, erste, letzte.plusDays(6)), entwurf.lernfrei(), service.heute(), entwurf.planStart(), () -> {
                    entwurf.verschiebungenLeeren(); // "Neu berechnen" beginnt wieder mit dem Vorschlag der Analyse
                    entwurf.setMischStart(null); // und mit der Standard-Verteilung
                    ziehWarnung = null;
                    neuBerechnen();
                    inhalt.getChildren().setAll(wochenplanBehalten());
                });
        ansicht.neuMischenSetzen(() -> neuMischen(ansicht));
        // Material-Einheiten tragen den Titel ihres Stücks und lassen sich nur innerhalb ihres Fensters ziehen (Freigabe bis Abgabe, vor der Prüfung).
        ansicht.materialSetzen(service.materialStuecke(profilId, entwurf), (gezeigt, datum, start) ->
                service.verschiebenSperre(profilId, entwurf, gezeigt, new LernplanAnalyse.Einheit(gezeigt.modulId(), datum, start, gezeigt.dauerMinuten())),
                service.materialOhnePlatz(profilId, entwurf));
        if (woche != null) {
            ansicht.wocheOeffnen(woche);
        }
        // Ziehen: speichert die Verschiebung im Entwurf (gilt auch beim Speichern des Plans) und meldet verletzte Regeln nur als Warnung.
        ansicht.verschiebenSetzen((gezeigt, datum, start) -> {
            LernplanAnalyse.Einheit neu = new LernplanAnalyse.Einheit(gezeigt.modulId(), datum, start, gezeigt.dauerMinuten());
            java.util.List<String> verstoesse = service.verschiebenPruefen(profilId, entwurf, gezeigt, neu);
            entwurf.verschiebungSetzen(gezeigt, neu);
            ziehWarnung = verstoesse.isEmpty() ? null : de.studienplaner.service.VerteilerText.verschobenMitWarnung(verstoesse); // bleibt als orange Zeile stehen
            neuBerechnen();
            inhalt.getChildren().setAll(wochenplanBehalten());
            if (verstoesse.isEmpty()) {
                Statusband.zeigen(MeldungBox.Typ.ERFOLG, de.studienplaner.service.VerteilerText.VERSCHOBEN);
            } else {
                Statusband.zeigen(MeldungBox.Typ.WARNUNG, de.studienplaner.service.VerteilerText.verschobenMitWarnung(verstoesse));
            }
            return verstoesse;
        });
        ansicht.setPadding(new Insets(8, 15, 0, 15));
        wochenplanAnsicht = ansicht;
        VBox seite = new VBox(ansicht, optionenZeile());
        // Stücke ohne Platz: orange Hinweiszeile über dem Wochenplan (nichts wird erzwungen)
        String ohnePlatz = MaterialplanText.keinPlatzHinweis(MaterialplanText.keinPlatzAnzahl(ergebnis.module()));
        if (ohnePlatz != null) {
            MeldungBox hinweis = Formularbausteine.meldung(MeldungBox.Typ.WARNUNG, ohnePlatz);
            VBox.setMargin(hinweis, new Insets(8, 15, 0, 0));
            seite.getChildren().add(0, hinweis);
            materialHinweis = hinweis;
        } else {
            materialHinweis = null;
        }
        if (ziehWarnung != null) { // die Regeln, die das letzte Ziehen verletzt hat: Die Einheit liegt trotzdem dort
            ziehHinweis = Formularbausteine.meldung(MeldungBox.Typ.WARNUNG, ziehWarnung);
            VBox.setMargin(ziehHinweis, new Insets(8, 15, 0, 0));
            seite.getChildren().add(0, ziehHinweis);
        } else {
            ziehHinweis = null;
        }
        seite.setPadding(new Insets(0, 0, 15, 15));
        return seite;
    }

    /** Der Zufallsstartwert von "Neu mischen"; Tests setzen einen festen. */
    static java.util.function.LongSupplier mischStartwert = () -> new java.util.Random().nextLong();

    /**
     * "Neu mischen": Die Lerneinheiten kommen zufällig auf andere Tage (alle Regeln gelten). Ist keine andere Verteilung möglich, steht die Blase am
     * Knopf (nie im Statusband). Hat der Entwurf von Hand verschobene Einheiten, fragt die App vorher "Entwurf ersetzen?".
     */
    private void neuMischen(LernplanWochenplanAnsicht ansicht) {
        long startwert = mischStartwert.getAsLong();
        LernplanEntwurf probe = entwurf.kopie();
        probe.verschiebungenLeeren();
        // Der Dienst probiert bis zu 20 Startwerte (am liebsten eine Änderung in der gezeigten Woche): Ein Klick ergibt eine andere Verteilung oder die Blase.
        if (!service.mischen(profilId, probe, startwert, ansicht.montag())) {
            FehlerKonzept.amKnopf(LernplanText.NEU_MISCHEN_UNMOEGLICH, ansicht.neuMischenKnopf());
            return;
        }
        if (!entwurf.verschiebungen().isEmpty() && !ersetzenFrage.get()) {
            return;
        }
        entwurf.verschiebungenLeeren();
        entwurf.setMischStart(probe.mischStart());
        ziehWarnung = null;
        neuBerechnen();
        inhalt.getChildren().setAll(wochenplanBehalten());
        // Die Ansicht ist neu gebaut: die kurze Rückmeldung steht am neuen Knopf (Blase, nie im Statusband).
        FehlerKonzept.amKnopfNachLayout(LernplanText.NEU_GEMISCHT, wochenplanAnsicht.neuMischenKnopf());
    }

    /** Eine Zeile der Tabelle "Dein Plan". */
    record UebersichtZeile(String modul, String einheiten, String stunden, String intensiv, boolean summe) {
    }

    /** Schritt 3: die Tabelle "Dein Plan", ein Satz, was passiert; "Plan speichern" steht im Fuß. */
    private Node speichernSeite() {
        LernplanUebersicht u = service.uebersicht(profilId, entwurf);
        List<UebersichtZeile> zeilen = new ArrayList<>();
        for (LernplanUebersicht.Zeile z : u.zeilen()) {
            zeilen.add(new UebersichtZeile(z.modul(), String.valueOf(z.einheiten()), LernplanWochenplan.stundenText(z.minuten()),
                    LernplanText.intensivText(z.intensivAb()), false));
        }
        zeilen.add(new UebersichtZeile(LernplanText.SUMME, String.valueOf(u.einheiten()), LernplanWochenplan.stundenText(u.minuten()), "", true));
        uebersicht = uebersichtTabelle(zeilen);
        VBox box = new VBox(10, Formularbausteine.ueberschrift(LernplanText.SPEICHERN_TITEL), Formularbausteine.abschnittskopf(LernplanText.UEBERSICHT_PLAN),
                uebersicht, HilfeLink.satz(service.zusammenfassung(profilId, entwurf), "optionen-erklaerung"));
        int erledigte = service.erledigteAbgewaehlter(profilId, entwurf);
        if (erledigte > 0) {
            box.getChildren().add(HilfeLink.satz(LernplanText.erledigteBleiben(erledigte), "optionen-erklaerung"));
        }
        if (entwurf.planId() != null) {
            box.getChildren().add(HilfeLink.satz(LernplanText.BEARBEITEN_HINWEIS, "optionen-erklaerung"));
        }
        box.setPadding(new Insets(8, 15, 15, 15));
        zusammenfassung = box;
        return box;
    }

    private static TableView<UebersichtZeile> uebersichtTabelle(List<UebersichtZeile> zeilen) {
        TableView<UebersichtZeile> t = new TableView<>(FXCollections.observableArrayList(zeilen));
        TableColumn<UebersichtZeile, String> modul = new TableColumn<>(LernplanText.KOPF_MODUL);
        modul.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue().modul()));
        TableColumn<UebersichtZeile, String> einheiten = new TableColumn<>(LernplanText.KOPF_EINHEITEN);
        einheiten.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue().einheiten()));
        TableColumn<UebersichtZeile, String> stunden = new TableColumn<>(LernplanText.KOPF_STUNDEN);
        stunden.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue().stunden()));
        TableColumn<UebersichtZeile, String> intensiv = new TableColumn<>(LernplanText.KOPF_INTENSIV);
        intensiv.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue().intensiv()));
        for (TableColumn<UebersichtZeile, String> spalte : List.of(modul, einheiten, stunden, intensiv)) {
            spalte.setSortable(false);
            t.getColumns().add(spalte);
        }
        Formularbausteine.spaltenBreiten(t);
        fest(einheiten, 100);
        fest(stunden, 100);
        fest(intensiv, 150);
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        t.setRowFactory(x -> new TableRow<>() {
            @Override
            protected void updateItem(UebersichtZeile z, boolean leer) {
                super.updateItem(z, leer);
                getStyleClass().remove("lern-summe-zeile");
                if (!leer && z != null && z.summe()) {
                    getStyleClass().add("lern-summe-zeile");
                }
            }
        });
        t.setFixedCellSize(32);
        double hoehe = 34 + 32 * zeilen.size();
        t.setMinHeight(hoehe);
        t.setPrefHeight(hoehe);
        t.setMaxHeight(hoehe);
        return t;
    }

    /** Speichert und geht zurück zur Seite Lernplaner. */
    private void speichern() {
        if (speichernAusfuehren()) {
            zurueck.run();
        }
    }

    /** Speichert den Plan (mit der Rückfrage, wenn es für das Semester schon einen gibt); true = gespeichert. */
    private boolean speichernAusfuehren() {
        if (entwurf.planId() == null) {
            var vorhanden = service.planFuerSemester(profilId, entwurf.semester().nummer(), null);
            if (vorhanden.isPresent()) {
                Konflikt antwort = dialoge.konflikt(entwurf.semester().text());
                if (antwort == Konflikt.ABBRECHEN) {
                    return false;
                }
                if (antwort == Konflikt.BEARBEITEN) {
                    fertig = true; // dieser Entwurf wird verworfen: keine Rückfrage beim Wechsel
                    planOeffner.accept(vorhanden.get().id());
                    return false;
                }
            }
        }
        try {
            service.speichern(profilId, entwurf, null);
        } catch (RuntimeException fehler) {
            FehlerKonzept.amKnopf(fehler.getMessage() == null ? Sprache.t("Der Lernplan konnte nicht gespeichert werden.", "The study plan could not be saved.")
                    : fehler.getMessage(), fuss == null ? null : fuss.weiter());
            return false;
        }
        boolean bearbeitet = entwurf.planId() != null;
        ausgangSetzen();
        fertig = true;
        if (entwurfSteuerung != null) {
            entwurfSteuerung.abgeschlossen(this);
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, bearbeitet ? LernplanText.ERFOLG_AKTUALISIERT : LernplanText.ERFOLG_GESPEICHERT);
        return true;
    }

    private void schritteAktualisieren() {
        schritte.aktualisieren(aktuell, i -> i < aktuell, this::sperrGrund, LernplanText::schrittText);
        Runnable zuruecksetzen = aktuell == 0 ? null : () -> geheZu(aktuell - 1);
        boolean letzter = aktuell == LernplanText.SCHRITTE.size() - 1;
        fuss = ImportFuss.bauen(letzter ? LernplanText.SPEICHERN : Sprache.t("Weiter", "Next"), zuruecksetzen, letzter ? this::speichern : () -> geheZu(aktuell + 1),
                zurueck);
        ImportFuss.weiterSetzen(fuss.weiter(), letzter ? sperrGrund(aktuell) : sperrGrund(aktuell + 1));
        setBottom(fuss.fuss());
    }

    // ---------------------------------------------------------------- Einstellungen

    private Node einstellungen() {
        ComboBox<LernplanSemester.Wahl> semester = new ComboBox<>(FXCollections.observableArrayList(service.semesterOptionen(profilId)));
        semester.setConverter(new StringConverter<>() {
            @Override
            public String toString(LernplanSemester.Wahl wahl) {
                return wahl == null ? "" : KlausurGruppen.mitAktuellMarke(wahl.text(), wahl.aktuell());
            }

            @Override
            public LernplanSemester.Wahl fromString(String text) {
                return null;
            }
        });
        semester.setValue(entwurf.semester());
        semester.getStyleClass().add("semester-auswahl");
        semesterBox = semester;

        nameFeld = new TextField(entwurf.name());
        nameFeld.setPrefWidth(220);
        nameFeld.textProperty().addListener((o, alt, neu) -> {
            entwurf.setName(neu);
            if (!laedt) {
                nameVomNutzer = true;
            }
            if (fuss != null) {
                schritteAktualisieren();
            }
        });
        semester.valueProperty().addListener((o, alt, neu) -> {
            if (neu != null && !laedt) {
                entwurf.setSemester(neu);
                if (!nameVomNutzer) {
                    laedt = true;
                    nameFeld.setText(LernplanSemester.standardName(neu));
                    laedt = false;
                }
                gewaehltesModul = null;
                neuBerechnen();
            }
        });
        DatePicker start = datum(entwurf.planStart());
        startFeld = start;
        start.valueProperty().addListener((o, alt, neu) -> {
            if (neu != null && !laedt) {
                entwurf.setPlanStart(neu);
                neuBerechnen();
            }
        });
        ComboBox<Lernstufe> alle = new ComboBox<>(FXCollections.observableArrayList(Lernstufe.values()));
        alle.setConverter(stufenConverter());
        alle.setValue(entwurf.zielStufe());
        alle.setPrefWidth(110);
        alle.valueProperty().addListener((o, alt, neu) -> {
            if (neu != null && !laedt && neu != entwurf.zielStufe()) {
                entwurf.setZielStufe(neu); // gilt für alle Zeilen; Einzeländerungen in der Tabelle bleiben danach möglich
                Platform.runLater(this::neuBerechnen);
            }
        });
        zielAlle = alle;
        return new HBox(12, feld(LernplanText.FELD_SEMESTER, LernplanText.TIPP_SEMESTER, semester),
                feld(LernplanText.FELD_NAME, LernplanText.TIPP_NAME, nameFeld),
                feld(LernplanText.FELD_PLANSTART, LernplanText.TIPP_PLANSTART, start),
                feld(LernplanText.FELD_ZIEL_ALLE, LernplanText.stufenErklaerung(), alle));
    }

    // ---------------------------------------------------------------- Lernfreie Zeit

    /** Eine Zeile "von ... bis ..." der lernfreien Zeit. */
    private final class LernfreiZeile {
        final DatePicker von = datum(null);
        final DatePicker bis = datum(null);
        final HBox box;

        LernfreiZeile(LocalDate vonTag, LocalDate bisTag) {
            KalenderFormular.datumSetzen(von, vonTag);
            KalenderFormular.datumSetzen(bis, bisTag);
            Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, LernplanText.ENTFERNEN, Formularbausteine.SYMBOL_ROT);
            weg.setOnAction(event -> entfernen(this));
            box = new HBox(8, new Label(LernplanText.LERNFREI_VON), von, new Label(LernplanText.LERNFREI_BIS), bis, weg);
            box.setAlignment(Pos.CENTER_LEFT);
            box.getStyleClass().add("lern-lernfrei-zeile");
            von.valueProperty().addListener((o, alt, neu) -> {
                // "bis" folgt "von", solange es noch denselben Tag zeigt
                if (!laedt && neu != null && (bis.getValue() == null || bis.getValue().equals(alt))) {
                    laedt = true;
                    bis.setValue(neu);
                    laedt = false;
                }
                uebernehmen();
            });
            bis.valueProperty().addListener((o, alt, neu) -> uebernehmen());
        }

        LocalDate vonWert() {
            return von.getValue();
        }

        LocalDate bisWert() {
            return bis.getValue();
        }

        boolean gueltig() {
            return vonWert() != null && bisWert() != null && !bisWert().isBefore(vonWert());
        }

        /** Nur ein Tag ist eingetragen: Die Zeile gilt noch nicht. */
        boolean halb() {
            return (vonWert() == null) != (bisWert() == null);
        }
    }

    private Node lernfreieZeit() {
        Button neu = new Button(LernplanText.LERNFREI_NEU);
        neu.setOnAction(event -> zeileEinfuegen(entwurf.planStart(), entwurf.planStart(), true));
        VBox box = new VBox(6, Formularbausteine.erklaertesLabel(LernplanText.LERNFREI_TITEL, LernplanText.LERNFREI_TIPP), lernfreiZeilen,
                neu);
        box.setAlignment(Pos.TOP_LEFT);
        return box;
    }

    private void zeileEinfuegen(LocalDate von, LocalDate bis, boolean uebernehmen) {
        boolean vorher = laedt;
        laedt = true;
        LernfreiZeile zeile = new LernfreiZeile(von, bis);
        laedt = vorher;
        lernfrei.add(zeile);
        lernfreiZeilen.getChildren().add(zeile.box);
        if (uebernehmen) {
            uebernehmen();
        }
    }

    private void entfernen(LernfreiZeile zeile) {
        lernfrei.remove(zeile);
        lernfreiZeilen.getChildren().remove(zeile.box);
        uebernehmen();
    }

    /** Übernimmt die gültigen Zeilen in den Entwurf (Überschneidungen werden zusammengefasst) und rechnet neu. */
    private void uebernehmen() {
        if (laedt) {
            return;
        }
        List<LernfreieZeit.Zeitraum> gueltige = new ArrayList<>();
        for (LernfreiZeile z : lernfrei) {
            boolean ok = z.gueltig() || z.vonWert() == null || z.bisWert() == null;
            // roter Rand am Feld, das fehlt oder falsch ist; der Satz steht in der Blase von "Weiter" (sperrGrund)
            FehlerZelle.setzen(z.bis, !ok || z.halb() && z.bisWert() == null);
            FehlerZelle.setzen(z.von, z.halb() && z.vonWert() == null);
            if (z.gueltig()) {
                gueltige.add(new LernfreieZeit.Zeitraum(z.vonWert(), z.bisWert()));
            }
        }
        entwurf.setLernfrei(gueltige);
        neuBerechnen();
    }

    private static DatePicker datum(LocalDate wert) {
        DatePicker picker = new DatePicker();
        KalenderFormular.datumFeldEinrichten(picker);
        picker.setPrefWidth(150);
        if (wert != null) {
            KalenderFormular.datumSetzen(picker, wert);
        }
        return picker;
    }

    private static VBox feld(String beschriftung, String tipp, Node feld) {
        VBox box = new VBox(3, Formularbausteine.erklaertesLabel(beschriftung, tipp), feld);
        HBox.setHgrow(box, Priority.SOMETIMES);
        return box;
    }

    // ---------------------------------------------------------------- Tabelle

    /** Eine Zeile der Tabelle: ein Modul mit Haken ({@code ergebnis}), ohne Haken (ergebnis null) oder gesperrt ({@code sperre}). */
    record ModulZeile(long id, String name, int lp, LocalDate pruefung, ModulErgebnis ergebnis, LernplanService.Ausschluss sperre) {
        boolean angehakt() {
            return ergebnis != null && pruefung != null;
        }

        /** Kein Prüfungstermin: Das Modul ist nicht wählbar und zählt im Plan nicht. */
        boolean ohneTermin() {
            return sperre == null && pruefung == null;
        }

        boolean hakenGesperrt() {
            return gesperrt() || ohneTermin();
        }

        boolean gesperrt() {
            return sperre != null;
        }

        boolean abgewaehlt() {
            return ergebnis == null && sperre == null && pruefung != null;
        }
    }

    private Node tabelleAufbauen() {
        haken = new HakenSpalte<>(ModulZeile::angehakt, ModulZeile::hakenGesperrt,
                z -> z.ohneTermin() ? LernplanText.OHNE_TERMIN_TIPP : LernplanText.gesperrtTipp(z.sperre().plan()),
                this::hakenSetzen, this::alleHakenSetzen).ohneHakenWenn(ModulZeile::ohneTermin);
        haken.leertasteInstallieren(tabelle);
        TableColumn<ModulZeile, List<String>> warn = Formularbausteine.warnSpalte(z -> z.ohneTermin() ? List.of(LernplanText.WARN_OHNE_TERMIN)
                : z.ergebnis() == null ? List.of() : warnungen(z.ergebnis()));
        TableColumn<ModulZeile, ModulAnzeige> modul = ModulZelle.spalte(LernplanText.KOPF_MODUL,
                z -> ModulAnzeige.von(z.name(), anzeigeNamen.get(z.id())));
        TableColumn<ModulZeile, String> lp = text(Leistungseinheit.name(), z -> String.valueOf(z.lp()));
        TableColumn<ModulZeile, String> pruefung = text(LernplanText.KOPF_PRUEFUNG,
                z -> z.pruefung() == null ? LernplanText.FEHLT : z.pruefung().format(TAG));
        // Termin wie im Klausur-Planer (Versuch.termin, Text über Formularbausteine.terminText); ohne Prüfungstermin leer
        TableColumn<ModulZeile, String> termin = text(LernplanText.KOPF_TERMIN,
                z -> z.pruefung() == null || termine.get(z.id()) == null ? "" : Formularbausteine.terminText(termine.get(z.id())));
        TableColumn<ModulZeile, ModulZeile> ziel = new TableColumn<>(LernplanText.KOPF_ZIEL);
        ziel.setSortable(false);
        ziel.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue()));
        ziel.setCellFactory(s -> new TableCell<>() {
            private final ComboBox<Lernstufe> box = new ComboBox<>(FXCollections.observableArrayList(Lernstufe.values()));
            private ModulZeile aktuelleZeile;

            {
                box.setConverter(stufenConverter());
                box.valueProperty().addListener((o, alt, neu) -> {
                    if (neu != null && aktuelleZeile != null && !laedt && neu != entwurf.ziel(aktuelleZeile.id())) {
                        entwurf.setZiel(aktuelleZeile.id(), neu);
                        // nach dem Ereignis neu rechnen: Die Tabelle wird dabei neu gefüllt
                        Platform.runLater(LernplanAssistent.this::neuBerechnen);
                    }
                });
            }

            @Override
            protected void updateItem(ModulZeile z, boolean leer) {
                super.updateItem(z, leer);
                aktuelleZeile = leer ? null : z;
                if (leer || z == null) {
                    setGraphic(null);
                    return;
                }
                boolean vorher = laedt;
                laedt = true;
                box.setValue(entwurf.ziel(z.id()));
                laedt = vorher;
                // abgewählte und gesperrte Zeilen zählen nicht mit: Das Ziel ist gesperrt
                box.setDisable(z.ergebnis() == null || LernplanStatus.von(z.ergebnis()) == null);
                Formularbausteine.zellenAuswahl(this, box);
            }
        });
        TableColumn<ModulZeile, ModulZeile> status = new TableColumn<>(LernplanText.KOPF_STATUS);
        status.setSortable(false);
        status.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue()));
        status.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(ModulZeile z, boolean leer) {
                super.updateItem(z, leer);
                getStyleClass().removeAll("lern-status-reicht", "lern-status-knapp", "lern-status-nicht");
                setText(null);
                setGraphic(null);
                setTooltip(null);
                if (leer || z == null) {
                    return;
                }
                if (z.gesperrt()) {
                    // Status als Text, "Plan öffnen" daneben als eigener Link
                    setText(LernplanText.IN_PLAN);
                    setTooltip(TooltipFabrik.geteilt(LernplanText.inPlanTipp(z.sperre().plan())));
                    setGraphic(HilfeLink.aktion(LernplanText.PLAN_OEFFNEN,
                            () -> VerweisText.spaeter.accept(() -> planAusEntwurfOeffnen(z.sperre().planId()))));
                    setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
                    return;
                }
                LernplanStatus st = z.ergebnis() == null ? null : LernplanStatus.von(z.ergebnis());
                if (st == null) {
                    setText("–");
                    return;
                }
                setText(LernplanText.statusWort(st));
                getStyleClass().add(statusKlasse(st));
                setTooltip(TooltipFabrik.geteilt(LernplanText.moeglich(z.ergebnis().zielMin(), z.ergebnis().gesamtMin())));
            }
        });
        tabelle.getColumns().add(haken.spalte());
        tabelle.getColumns().add(warn);
        tabelle.getColumns().add(modul);
        tabelle.getColumns().add(lp);
        tabelle.getColumns().add(pruefung);
        tabelle.getColumns().add(termin);
        TableColumn<ModulZeile, ModulZeile> materialSp = new TableColumn<>(MaterialplanText.KOPF_MATERIAL);
        materialSp.setSortable(false);
        materialSp.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue()));
        materialSp.setCellFactory(s -> new TableCell<>() {
            private final SchalterZelle schalter = new SchalterZelle(MaterialplanText.STOFF).klein();
            private ModulZeile aktuelleZeile;

            {
                schalter.setTooltip(TooltipFabrik.geteilt(MaterialplanText.STOFF_TIPP));
                schalter.selectedProperty().addListener((o, alt, neu) -> {
                    if (!materialLaedt && aktuelleZeile != null) {
                        entwurf.setMaterialModul(aktuelleZeile.id(), neu);
                        // nach dem Ereignis neu rechnen: Die Tabelle wird dabei neu gefüllt
                        Platform.runLater(LernplanAssistent.this::neuBerechnen);
                    }
                });
            }

            @Override
            protected void updateItem(ModulZeile z, boolean leer) {
                super.updateItem(z, leer);
                aktuelleZeile = leer ? null : z;
                setText(null);
                setGraphic(null);
                if (leer || z == null || material == null || z.id() <= 0) {
                    return;
                }
                String kurz = materialKurz.getOrDefault(z.id(), MaterialplanText.KEIN_MATERIAL);
                // Eine graue Zeile ist ganz grau: Link und Schalter zeigen beim Klick dieselbe Erklärung wie die Zeile, sonst nichts
                String grund = z.angehakt() ? null : zeilenErklaerung(z);
                Hyperlink link = grund != null ? HilfeLink.gesperrt(MaterialplanText.LINK, grund)
                        // gleicher Link und gleiche Sperre wie im Modul-Panel
                        : MaterialplanLink.neu(materialStati.get(z.id()), () -> material.oeffnen(z.id(), z.name()), () -> neuEinplanen(z.id()));
                boolean hatMaterial = materialModule.containsKey(z.id()) || !MaterialplanText.KEIN_MATERIAL.equals(kurz);
                boolean vorher = materialLaedt;
                materialLaedt = true;
                try {
                    schalter.setSelected(hatMaterial && materialModule.getOrDefault(z.id(), entwurf.materialFuer(z.id())));
                } finally {
                    materialLaedt = vorher;
                }
                schalter.setGesperrt(grund != null ? grund : materialModule.containsKey(z.id()) ? null : MaterialplanText.STOFF_OHNE_MATERIAL);
                // zwei Zeilen: Kurzstatus und Link, darunter der Schalter (neben dem Panel ist die Spalte höchstens etwa 200 px breit)
                Label kurzLabel = new Label(materialSumme.getOrDefault(z.id(), kurz));
                kurzLabel.setMinWidth(Region.USE_PREF_SIZE);
                if (!MaterialplanText.KEIN_MATERIAL.equals(kurz)) {
                    kurzLabel.setTooltip(TooltipFabrik.geteilt(kurz)); // die Aufschlüsselung: "4 Folien, 2 Skript, 6 Blätter"
                }
                link.setMinWidth(Region.USE_PREF_SIZE); // "Materialplan ›" ist immer ganz sichtbar
                HBox oben = new HBox(8, kurzLabel, link);
                oben.setAlignment(Pos.CENTER_LEFT);
                VBox zweiZeilen = new VBox(0, oben, schalter);
                zweiZeilen.setAlignment(Pos.CENTER_LEFT);
                setGraphic(zweiZeilen);
                setContentDisplay(javafx.scene.control.ContentDisplay.GRAPHIC_ONLY);
            }
        });
        materialSpalte = materialSp;
        tabelle.getColumns().add(ziel);
        tabelle.getColumns().add(status);
        Formularbausteine.spaltenBreiten(tabelle);
        modulSpalte = modul;
        fest(ziel, 125);
        status.setMinWidth(135); // "Im Plan" mit dem Link "Plan öffnen" ist der breiteste Inhalt; Platz für die Spalte Material
        Formularbausteine.kopfTooltip(ziel, LernplanText.stufenErklaerung());
        tabelle.getStyleClass().add("auswahl-tabelle");
        // Nur die Spalte Status wächst; alle anderen haben feste Breite (Modul nach dem längsten Text, siehe neuBerechnen).
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        ohneModuleText = ohneModuleErklaerung();
        VBox leer = new VBox(4, Formularbausteine.beschriftung(LernplanText.OHNE_MODULE), ohneModuleText);
        leer.setAlignment(Pos.CENTER);
        platzhalterOhneModule = leer;
        tabelle.setPlaceholder(leer);
        tabelle.setFixedCellSize(zeilenHoehe);
        tabelle.getSelectionModel().selectedItemProperty().addListener((o, alt, neu) -> {
            if (neu != null && !laedt) {
                boolean imPanel = neu.angehakt() || neu.ohneTermin(); // ohne Termin zeigt das Panel den Link zum Eintragen
                gewaehltesModul = imPanel ? neu.id() : null;
                andereZeile = imPanel ? null : neu;
                panelZeigen();
            }
        });
        // Doppelklick: das Formular "Prüfungsversuch bearbeiten" für den Versuch dieser Zeile
        tabelle.setRowFactory(t -> {
            TableRow<ModulZeile> zeile = new TableRow<>() {
                @Override
                protected void updateItem(ModulZeile z, boolean leer) {
                    super.updateItem(z, leer);
                    getStyleClass().removeAll("lern-zeile-gesperrt", "lern-zeile-abgewaehlt");
                    if (!leer && z != null && !z.angehakt()) {
                        getStyleClass().add(z.hakenGesperrt() ? "lern-zeile-gesperrt" : "lern-zeile-abgewaehlt");
                    }
                }
            };
            zeile.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !zeile.isEmpty() && zeile.getItem().ergebnis() != null) {
                    versuchBearbeiten(zeile.getItem().ergebnis());
                }
            });
            return zeile;
        });
        return tabelle;
    }

    /** Warum diese Zeile grau ist (derselbe Satz wie im Tooltip des Hakens und im Panel); für Zeilen mit Haken {@code null}. */
    private static String zeilenErklaerung(ModulZeile z) {
        if (z.angehakt()) {
            return null;
        }
        if (z.gesperrt()) {
            return LernplanText.gesperrtTipp(z.sperre().plan());
        }
        return z.ohneTermin() ? LernplanText.OHNE_TERMIN_TIPP : LernplanText.PANEL_ABGEWAEHLT;
    }

    /** Haken einer Zeile gesetzt oder entfernt: Der Plan rechnet ohne die abgewählten Module neu. */
    private void hakenSetzen(ModulZeile zeile, boolean an) {
        entwurf.setAngehakt(zeile.id(), an);
        gewaehltesModul = an ? zeile.id() : gewaehltesModul;
        andereZeile = an ? null : zeile; // die Auswahl bleibt auf der Zeile
        neuBerechnen();
    }

    /** Übergang aus dem Semester-Planer: das Semester des Plans wählen, dann nur dessen Module anhaken. */
    void ausSemesterplan(int semester, java.util.Collection<Long> module) {
        semesterBox.getItems().stream().filter(w -> w.nummer() == semester).findFirst().ifPresent(semesterBox::setValue);
        nurModuleAnhaken(module);
    }

    /** Nur diese Module angehakt (gesperrte Haken bleiben, wie sie sind). */
    void nurModuleAnhaken(java.util.Collection<Long> module) {
        zeilen.stream().filter(z -> !z.hakenGesperrt()).forEach(z -> entwurf.setAngehakt(z.id(), module.contains(z.id())));
        neuBerechnen();
    }

    private void alleHakenSetzen(boolean an) {
        zeilen.stream().filter(z -> !z.hakenGesperrt()).forEach(z -> entwurf.setAngehakt(z.id(), an));
        // die gewählte Zeile bleibt gewählt, auch wenn ihr Haken jetzt fehlt
        Long gewaehlt = gewaehltesModul;
        andereZeile = an || gewaehlt == null ? null : zeilen.stream().filter(z -> z.id() == gewaehlt && !z.gesperrt()).findFirst().orElse(null);
        neuBerechnen();
    }

    private static String statusKlasse(LernplanStatus st) {
        return switch (st) {
            case REICHT -> "lern-status-reicht";
            case KNAPP -> "lern-status-knapp";
            case REICHT_NICHT -> "lern-status-nicht";
        };
    }

    /** Die Warnungen einer Zeile (⚠ nur bei Problem): fehlender Termin oder fehlende Stunden. */
    private List<String> warnungen(ModulErgebnis m) {
        LernplanStatus st = LernplanStatus.von(m);
        if (m.pruefung() == null) {
            return List.of(LernplanText.TERMIN_FEHLT_HINWEIS);
        }
        List<String> liste = new ArrayList<>();
        if (st != null && st != LernplanStatus.REICHT) {
            liste.add(LernplanText.problemSatz(m.name(), m.zielMin(), m.gesamtMin(), entwurf.ziel(m.id()), st == LernplanStatus.REICHT_NICHT));
        }
        // Material-Stücke, für die der Verteiler keinen Platz fand (orange Warnung, nichts wird erzwungen)
        m.warnungen().stream().filter(w -> w.startsWith(MaterialplanText.WARN_PREFIX)).forEach(liste::add);
        return liste;
    }

    /** Modul nach dem längsten Kürzel bzw. Namen (Kopf "Modul" eingeschlossen), mindestens 80, höchstens 200. */
    private void modulBreiteSetzen() {
        double breit = zeilen.stream().mapToDouble(z -> new javafx.scene.text.Text(ModulAnzeige.von(z.name(), anzeigeNamen.get(z.id())).text())
                .getLayoutBounds().getWidth()).max().orElse(0);
        double wunsch = Math.min(200, Math.max(80, Math.ceil(breit) + 40));
        if (material == null) {
            fest(modulSpalte, wunsch);
        } else { // mit Spalte Material gibt Modul bei Platzmangel nach (bis 80 px; der Tooltip nennt den vollen Namen): nie ein Querscroller
            modulSpalte.setMinWidth(80);
            modulSpalte.setPrefWidth(wunsch);
            modulSpalte.setMaxWidth(wunsch);
        }
    }

    private static void fest(TableColumn<?, ?> spalte, double breite) {
        spalte.setMinWidth(breite);
        spalte.setPrefWidth(breite);
        spalte.setMaxWidth(breite);
    }

    private static TableColumn<ModulZeile, String> text(String kopf, java.util.function.Function<ModulZeile, String> wert) {
        TableColumn<ModulZeile, String> spalte = new TableColumn<>(kopf);
        spalte.setSortable(false);
        spalte.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(wert.apply(z.getValue())));
        return spalte;
    }

    /** "Prüfungsversuch bearbeiten": der Klausur-Planer mit diesem Versuch im Formular, derselbe Weg und Rückweg wie bei "Versuch planen ›". */
    private void versuchBearbeiten(ModulErgebnis m) {
        if (service.pruefungsInfo(profilId, entwurf, m.id()) != null) {
            neuEinplanen(m.id());
        }
    }

    // ---------------------------------------------------------------- Rechnen und Panel

    /** Rechnet neu, füllt die Tabelle und zeigt das Panel (das gewählte Modul bleibt, sonst das erste Problem-Modul, sonst das erste). */
    private void neuBerechnen() {
        ergebnis = service.analyse(profilId, entwurf);
        anzeigeNamen = service.anzeigeNamen(profilId);
        termine = service.terminNummern(profilId, entwurf);
        zeilen = zeilenBauen();
        materialLaden();
        Node bisherigeErklaerung = ohneModuleText; // das Semester kann sich geändert haben
        ohneModuleText = ohneModuleErklaerung();
        platzhalterOhneModule.getChildren().replaceAll(k -> k == bisherigeErklaerung ? ohneModuleText : k);
        boolean vorher = laedt;
        laedt = true;
        tabelle.setItems(FXCollections.observableArrayList(zeilen));
        if (material != null) {
            tabelle.refresh(); // gleiche Zeilen aktualisieren ihre Zellen sonst nicht: Der Schalter "Stoff einplanen" liest den Entwurf
        }
        modulBreiteSetzen();
        // Die Tabelle zeigt alle Module ohne eigene Leiste: Der Seitenrahmen scrollt, nie beide.
        tabellenHoeheSetzen();
        ModulErgebnis wahl = ergebnis.module().stream().filter(m -> gewaehltesModul != null && m.id() == gewaehltesModul).findFirst()
                .orElseGet(() -> ergebnis.module().stream().filter(m -> {
                    LernplanStatus st = LernplanStatus.von(m);
                    return m.pruefung() == null || st == LernplanStatus.KNAPP || st == LernplanStatus.REICHT_NICHT;
                }).findFirst().orElse(ergebnis.module().isEmpty() ? null : ergebnis.module().get(0)));
        gewaehltesModul = wahl == null ? null : wahl.id();
        if (andereZeile != null) {
            // eine abgewählte oder gesperrte Zeile bleibt gewählt, solange es sie gibt
            long id = andereZeile.id();
            andereZeile = zeilen.stream().filter(z -> z.id() == id && !z.angehakt()).findFirst().orElse(null);
        }
        ModulZeile ausgewaehlt = andereZeile != null ? andereZeile : wahl == null ? null
                : zeilen.stream().filter(z -> z.id() == wahl.id()).findFirst().orElse(null);
        if (ausgewaehlt != null) {
            tabelle.getSelectionModel().select(ausgewaehlt);
        }
        laedt = vorher;
        haken.aktualisieren(zeilen);
        panelZeigen();
        if (fuss != null) {
            schritteAktualisieren();
        }
    }

    /** Die Höhe der Tabelle: Kopf plus alle Zeilen (mindestens zwei); das Panel daneben mindestens so hoch. */
    private void tabellenHoeheSetzen() {
        double hoehe = 34 + zeilenHoehe * Math.max(2, zeilen.size());
        tabelle.setMinHeight(hoehe);
        tabelle.setPrefHeight(hoehe);
        tabelle.setMaxHeight(hoehe);
        panel.setPrefHeight(Math.max(hoehe, 330));
    }

    /** Holt Status und Kurzstatus des Materialplans für die Zeilen und stellt die Breite der Spalte ein. */
    private void materialLaden() {
        if (material == null || materialSpalte == null) {
            return;
        }
        materialStati = material.stati();
        List<Long> modulIds = zeilen.stream().map(ModulZeile::id).filter(id -> id > 0).toList();
        materialKurz = material.kurzstatus(modulIds);
        materialSumme = material.kurzsumme(modulIds);
        materialModule = service.materialModule(profilId, entwurf);
        // Text, Link "Materialplan ›" und Schalter "Stoff einplanen": nach dem längsten Kurzstatus, nie gekürzt
        double text = materialSumme.values().stream().mapToDouble(t -> new javafx.scene.text.Text(t).getLayoutBounds().getWidth()).max().orElse(0);
        double link = new javafx.scene.text.Text(MaterialplanText.LINK).getLayoutBounds().getWidth();
        double schalter = new javafx.scene.text.Text(MaterialplanText.STOFF).getLayoutBounds().getWidth() + 8 + SCHALTER_SPUR + 8
                + new javafx.scene.text.Text(de.studienplaner.service.SchalterText.AUS).getLayoutBounds().getWidth();
        double breit = Math.max(Math.ceil(new javafx.scene.text.Text(MaterialplanText.KOPF_MATERIAL).getLayoutBounds().getWidth()) + 24,
                Math.max(Math.ceil(text + 8 + link), Math.ceil(schalter)) + 26);
        fest(materialSpalte, breit);
    }

    /** Nach dem Speichern im Formular des Materialplans: Kurzstatus neu holen, die Tabelle zeichnet neu (die Auswahl bleibt). */
    private void materialAktualisieren() {
        if (material == null || tabelle.getScene() == null) {
            return;
        }
        materialLaden();
        tabelle.refresh();
    }

    /** Die Rückfrage, wenn der Entwurf verschobene Einheiten hat und neu gerechnet werden soll; Tests ersetzen sie. */
    static java.util.function.Supplier<Boolean> ersetzenFrage = () -> Formularbausteine.bestaetigen(LernplanText.ENTWURF_ERSETZEN_TITEL,
            LernplanText.ENTWURF_ERSETZEN_FRAGE, LernplanText.ENTWURF_ERSETZEN_JA);

    /**
     * Der Materialplan eines Moduls wurde gespeichert oder gelöscht: Der Entwurf rechnet neu, sobald man in Schritt 2 kommt (oder dort ist). Hat er von Hand
     * verschobene Einheiten, fragt die App "Entwurf ersetzen?"; bei Nein bleibt alles, wie es ist.
     */
    private void materialplanGeaendert() {
        if (getScene() == null) {
            return;
        }
        if (!entwurf.verschiebungen().isEmpty()) {
            if (!ersetzenFrage.get()) {
                return;
            }
            entwurf.verschiebungenLeeren();
            ziehWarnung = null;
        }
        neuBerechnen();
        if (aktuell == 1) {
            inhalt.getChildren().setAll(wochenplan());
        }
    }

    /** Verdrahtet den Materialplan (Link und Kurzstatus je Modul in Schritt 1). */
    void materialplanSetzen(MaterialZugriff zugriff) {
        this.material = zugriff;
        zeilenHoehe = ZEILE_MIT_MATERIAL;
        tabelle.setFixedCellSize(zeilenHoehe);
        tabellenHoeheSetzen();
        if (!tabelle.getColumns().contains(materialSpalte)) { // die Spalte gibt es nur mit verdrahtetem Materialplan, vor "Status"
            tabelle.getColumns().add(tabelle.getColumns().size() - 1, materialSpalte);
        }
        Fortschrittsmelder.binden(tabelle, this::materialAktualisieren);
        Fortschrittsmelder.materialplanBinden(this, this::materialplanGeaendert);
        modulBreiteSetzen();
        materialLaden();
        tabelle.refresh();
    }

    /** Alle Module des Semesters mit Prüfung: die im Plan, die abgewählten und die in einem anderen Plan; früheste Prüfung zuerst. */
    private List<ModulZeile> zeilenBauen() {
        List<ModulZeile> liste = new ArrayList<>();
        for (ModulErgebnis m : ergebnis.module()) {
            liste.add(new ModulZeile(m.id(), m.name(), m.lp(), m.pruefung(), m, null));
        }
        for (LernplanService.ModulKopf k : service.abgewaehlte(profilId, entwurf)) {
            liste.add(new ModulZeile(k.id(), k.name(), k.lp(), k.pruefung(), null, null));
        }
        for (LernplanService.Ausschluss a : service.ausschluesse(profilId, entwurf)) {
            LernplanService.ModulKopf k = a.kopf();
            liste.add(new ModulZeile(k == null ? -(1L + liste.size()) : k.id(), a.modul(), k == null ? 0 : k.lp(), k == null ? null : k.pruefung(), null, a));
        }
        // nach Prüfung, bei gleichem Tag nach Nummer: Eine Zeile springt beim An- und Abwählen nicht
        liste.sort(java.util.Comparator.comparing(ModulZeile::pruefung, java.util.Comparator.nullsLast(java.util.Comparator.<LocalDate>naturalOrder()))
                .thenComparingLong(ModulZeile::id));
        return liste;
    }

    /** "Plane zuerst im Planer einen Prüfungsversuch ...": der Link öffnet den Planer mit dem Semester dieses Lernplans. */
    private Node ohneModuleErklaerung() {
        return VerweisText.bauenMitKontext(LernplanText.ohneModuleErklaerung(entwurf.semester().nummer()), "optionen-erklaerung",
                (ziel, kontext) -> navigationKontext.accept(ziel, kontext));
    }

    /** Ruhige Zeile mit Info-Symbol unten in Schritt 1 und 2: Wo man Lerndauer, Abstände und Tageslimit ändert (Link zu den Optionen). */
    /** "Was bedeutet Rookie, Boss und Nerd? ›" als Link; das Popover nennt dieselbe Erklärung wie das ?-Symbol der Spalte "Ziel". */
    private Node stufenInfo() {
        return HilfeLink.erstellen(LernplanText.STUFEN_FRAGE, 340,
                () -> List.of(HilfeLink.satz(LernplanText.stufenErklaerung(), "rechnen-zeile")));
    }

    private Node optionenZeile() {
        Node text = VerweisText.bauenMitKontext(LernplanText.OPTIONEN_HINWEIS, "optionen-erklaerung", (ziel, kontext) -> navigationKontext.accept(ziel, kontext));
        return InfoHinweis.zeileMitInhalt(LernplanText.OPTIONEN_HINWEIS_TOOLTIP, text);
    }

    /**
     * Klick auf einen Plan, der Module dieses Entwurfs hält: Ein neuer Plan wird als Entwurf zwischengespeichert und der Plan zum
     * Bearbeiten geöffnet (dort führt "Zurück zum vorherigen Lernplan" zum Entwurf); sonst gilt die übliche Rückfrage beim Verlassen.
     */
    private void planAusEntwurfOeffnen(Long planId) {
        if (entwurfSteuerung != null && entwurf.planId() == null) {
            boolean gesichert;
            try {
                gesichert = entwurfSteuerung.speichern(this);
            } catch (RuntimeException fehler) {
                gesichert = false;
                Statusband.zeigen(MeldungBox.Typ.FEHLER, EntwurfText.AUTO_FEHLER);
            }
            if (!gesichert) {
                return; // "Behalten" oder Fehler: nichts wurde gesichert, also bleibt der Nutzer (nichts geht verloren)
            }
            fertig = true; // der Stand ist zwischengespeichert: keine Rückfrage beim Wechsel
            planVomEntwurfOeffner.accept(planId, entwurfSteuerung.geoeffnetId());
        } else if (verlassenErlaubt()) {
            planOeffner.accept(planId);
        }
    }

    /** Zeigt oben den Knopf "Zurück zum vorherigen Lernplan"; er führt (nach der Rückfrage bei Änderungen) zum Entwurf. */
    void zurueckZumEntwurfSetzen(Runnable zumEntwurf) {
        Button zurueckKnopf = new Button(LernplanText.ZURUECK_ZUM_PLAN);
        zurueckKnopf.setOnAction(event -> {
            if (verlassenErlaubt()) {
                zumEntwurf.run();
            }
        });
        ((VBox) getTop()).getChildren().add(0, zurueckKnopf);
    }

    /**
     * "Prüfungsversuche neu einplanen": Der Stand wird ohne Frage gesichert (neuer Plan als Entwurf, gespeicherter Plan als Plan), der
     * Planer öffnet im Semester des Plans, und sein Knopf "Zurück zum Lernplaner" führt zu diesem Stand zurück.
     */
    private void neuEinplanen() {
        neuEinplanen(null);
    }

    /** Wie oben; mit {@code modulId} ist im Planer dieses Modul vorgewählt ("Versuch planen ›" in Schritt 1), und "Abbrechen" dort führt hierher zurück. */
    private void neuEinplanen(Long modulId) {
        Runnable rueckweg;
        if (entwurf.planId() == null) {
            boolean gesichert = entwurfSteuerung != null && entwurfSteuerung.speichern(this);
            if (!gesichert && modulId == null) {
                return;
            }
            Long entwurfId = gesichert ? entwurfSteuerung.geoeffnetId() : null;
            rueckweg = entwurfId == null ? null : () -> entwurfOeffner.accept(entwurfId);
        } else {
            String grund = sperrGrund(2);
            if (grund != null && modulId == null) {
                FehlerKonzept.amKnopf(grund, fuss == null ? null : fuss.weiter());
                return;
            }
            // Mit Modul ("Versuch planen ›") blockiert der Wechsel nie: Ist der Plan nicht speicherbar, bleibt er, wie er gespeichert ist.
            if (grund == null && !speichernAusfuehren() && modulId == null) {
                return;
            }
            Long planId = entwurf.planId();
            int schritt = aktuell; // "Zurück zum Lern-Planer" führt in den zuletzt besuchten Schritt, wie beim Entwurf
            rueckweg = () -> planSchrittOeffner.accept(planId, schritt);
        }
        ausgangSetzen();
        fertig = true; // gesichert: der Wechsel fragt nicht
        // Hat das Modul im Semester einen Versuch (den, den der Plan zählt), öffnet der Planer gleich "Versuch bearbeiten" dafür; sonst "Versuch hinzufügen".
        LernplanService.PruefungInfo info = modulId == null ? null : service.pruefungsInfo(profilId, entwurf, modulId);
        Long versuchId = info == null ? null : info.versuchId();
        if (modulId != null && material != null) {
            material.klausurPlanerOeffnen(modulId, rueckweg, entwurf.semester().nummer(), versuchId);
        } else {
            navigationKontext.accept(Navigationsziel.PLANER, new PlanerEinstieg(entwurf.semester().nummer(), rueckweg, modulId, true, versuchId));
        }
    }

    /** Öffnet das Fenster "Termin eintragen": Modul, Name, geplanter Versuch (null = keiner), Semester des Plans, Rückruf nach dem Speichern. */
    interface TerminOeffner {
        void oeffnen(long modulId, String modulName, Long versuchId, int semester, Runnable danach);
    }

    private TerminOeffner terminOeffner;

    void terminOeffnerSetzen(TerminOeffner oeffner) {
        this.terminOeffner = oeffner;
        if (ergebnis != null) { // die Seite steht schon (Aufbau im Konstruktor): das Panel bekommt den Knopf
            panelZeigen();
        }
    }

    /** Nach der Rückkehr aus dem Klausur-Planer: das Modul, mit dem man ihn geöffnet hat, ist wieder gewählt. */
    void modulWaehlen(long modulId) {
        gewaehltesModul = modulId;
        andereZeile = null;
        neuBerechnen();
    }

    void entwurfOeffnerSetzen(Consumer<Long> oeffner) {
        this.entwurfOeffner = oeffner;
    }

    void planVomEntwurfOeffnerSetzen(BiConsumer<Long, Long> oeffner) {
        this.planVomEntwurfOeffner = oeffner;
    }

    private ModulErgebnis gewaehlt() {
        return ergebnis == null || gewaehltesModul == null ? null
                : ergebnis.module().stream().filter(m -> m.id() == gewaehltesModul).findFirst().orElse(null);
    }

    /** Das Panel rechts: Modul, Prüfung, Lernzeit, was möglich ist, Status; bei Problem der Satz und die Empfehlung. */
    private void panelZeigen() {
        VBox box = TrackerRechts.rahmen();
        ModulErgebnis m = gewaehlt();
        if (m == null && andereZeile != null) {
            box.getChildren().add(Formularbausteine.ueberschrift(andereZeile.name()));
            box.getChildren().add(TrackerRechts.hinweis(andereZeile.gesperrt() ? LernplanText.gesperrtTipp(andereZeile.sperre().plan())
                    : LernplanText.PANEL_ABGEWAEHLT));
            panel.zeige(box);
            return;
        }
        if (m == null) {
            box.getChildren().add(TrackerRechts.hinweis(LernplanText.PANEL_LEER));
            panel.zeige(box);
            return;
        }
        LernplanService.PruefungInfo info = service.pruefungsInfo(profilId, entwurf, m.id());
        Label name = Formularbausteine.ueberschrift(m.name());
        name.setWrapText(true);
        HBox kopf = new HBox(8, name);
        kopf.setAlignment(Pos.CENTER_LEFT);
        if (info != null && info.bereichName() != null) {
            kopf.getChildren().add(BereichsChip.neu(info.bereichName(), info.bereichFarbe()));
        }
        box.getChildren().add(kopf);
        LernplanStatus st = LernplanStatus.von(m);
        if (info != null) {
            box.getChildren().add(TrackerRechts.zeile(LernplanText.PANEL_PRUEFUNG,
                    LernplanText.pruefungText(info.datum(), info.versuchNr(), info.resttage())));
        }
        if (st == null) {
            // Der Link "Klausur-Planer" wirkt wie "Versuch planen ›": mit diesem Modul, dem Versuch und dem Rückweg hierher (ein Klick auf "Abbrechen" genügt).
            box.getChildren().add(VerweisText.bauenMitKontext(LernplanText.TERMIN_FEHLT_LINK, "lern-hinweis", (ziel, kontext) -> {
                if (ziel == Navigationsziel.PLANER) {
                    neuEinplanen(m.id());
                } else {
                    navigationKontext.accept(ziel, kontext);
                }
            }));
        } else {
            Lernstufe ziel = entwurf.ziel(m.id());
            box.getChildren().add(zielZeile(ziel));
            box.getChildren().add(TrackerRechts.zeile(LernplanText.lernzeitFuer(ziel), LernplanText.stundenGanz(m.zielMin())));
            box.getChildren().add(TrackerRechts.zeile(LernplanText.MOEGLICH, LernplanText.moeglichStunden(m.zielMin(), m.gesamtMin())));
            box.getChildren().add(TrackerRechts.zeile(LernplanText.PANEL_STATUS, LernplanText.statusWort(st), null, statusKlasse(st), false));
            if (st == LernplanStatus.REICHT) {
                box.getChildren().add(TrackerRechts.hinweis(LernplanText.PANEL_REICHT));
            } else if (m.gesamtMin() >= m.zielMin()) { // die Zeit reicht, nur für Material fehlt der Platz: Hinweis statt "Reicht"
                m.warnungen().stream().filter(w -> w.startsWith(MaterialplanText.WARN_PREFIX)).forEach(w -> box.getChildren().add(HilfeLink.satz(w, "lern-hinweis")));
            } else {
                box.getChildren().add(HilfeLink.satz(LernplanText.fehltSatz(m.zielMin(), m.gesamtMin(), ziel, st == LernplanStatus.REICHT_NICHT),
                        st == LernplanStatus.REICHT_NICHT ? "lern-danger" : "lern-hinweis"));
                List<Node> hilfe = empfehlungen(m, ziel);
                box.getChildren().addAll(hilfe);
                if (hilfe.isEmpty()) {
                    box.getChildren().add(HilfeLink.satz(st == LernplanStatus.REICHT_NICHT ? LernplanText.PRUEFE_TERMIN : LernplanText.KEINE_HILFE, "lern-hinweis"));
                }
            }
        }
        if (st == null && terminOeffner != null) {
            // ohne Prüfungsdatum: das kleine Fenster "Termin eintragen" (der Link zum Klausur-Planer oben bleibt die kleinere Alternative)
            Button termin = new Button(LernplanText.TERMIN_EINTRAGEN);
            termin.getStyleClass().add("hauptknopf");
            termin.setTooltip(TooltipFabrik.geteilt(LernplanText.TERMIN_EINTRAGEN_TIPP));
            termin.setOnAction(event -> terminOeffner.oeffnen(m.id(), m.name(), info == null ? null : info.versuchId(), entwurf.semester().nummer(),
                    this::neuBerechnen));
            PanelFuss.setzen(box, termin);
        } else {
            Button bearbeiten = new Button(LernplanText.VERSUCH_BEARBEITEN);
            bearbeiten.setTooltip(TooltipFabrik.geteilt(LernplanText.VERSUCH_BEARBEITEN_TIPP));
            bearbeiten.setDisable(info == null);
            bearbeiten.setOnAction(event -> versuchBearbeiten(m));
            PanelFuss.setzen(box, bearbeiten);
        }
        if (info != null && info.datum() != null) { // unten, direkt über der Trennlinie
            PanelFuss.linkSetzen(box, HilfeLink.aktion(LernplanText.NEU_EINPLANEN, () -> VerweisText.spaeter.accept(this::neuEinplanen)));
        }
        panel.zeige(box);
    }

    /** "Ziel ?   Boss" als Text: Geändert wird die Ziel-Stufe nur in der Tabelle (je Modul) oder oben für alle Module. */
    private Node zielZeile(Lernstufe ziel) {
        return TrackerRechts.zeile(LernplanText.PANEL_ZIEL, ziel.getAnzeigename(), null, null, false, LernplanText.stufenErklaerung());
    }

    private static StringConverter<Lernstufe> stufenConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(Lernstufe stufe) {
                return stufe == null ? "" : stufe.getAnzeigename();
            }

            @Override
            public Lernstufe fromString(String text) {
                return null;
            }
        };
    }

    /** EINE Empfehlung als Hauptknopf (die mit der größten Wirkung), darunter bei Bedarf eine weitere kleiner. */
    private List<Node> empfehlungen(ModulErgebnis m, Lernstufe ziel) {
        record Moeglich(Button knopf, LernplanService.Wirkung wirkung, boolean mitHilfe) { }
        List<Moeglich> liste = new ArrayList<>();
        LernplanService.Wirkung z = service.zielWirkung(profilId, entwurf, m.id());
        if (z != null) {
            Lernstufe tiefer = ziel == Lernstufe.NERD ? Lernstufe.BOSS : Lernstufe.ROOKIE;
            Button k = new Button(LernplanText.zielEmpfehlung(tiefer, z.nachher(), z.reicht()));
            k.setTooltip(TooltipFabrik.geteilt(LernplanText.wirkung(z.vorher(), z.nachher())));
            k.setOnAction(event -> {
                entwurf.setZiel(m.id(), tiefer);
                neuBerechnen();
            });
            liste.add(new Moeglich(k, z, false));
        }
        LernplanService.Wirkung t = service.intensivWirkung(profilId, entwurf, m.id());
        if (t != null) {
            Button k = new Button(LernplanText.intensivEmpfehlung(t.nachher(), t.reicht()));
            k.setTooltip(TooltipFabrik.geteilt(LernplanText.wirkung(t.vorher(), t.nachher())));
            k.setOnAction(event -> {
                entwurf.intensivVerlaengern();
                neuBerechnen();
            });
            liste.add(new Moeglich(k, t, true));
        }
        // beste zuerst: erst die, nach der es reicht, dann die mit der höheren Abdeckung
        liste.sort((a, b) -> a.wirkung().reicht() != b.wirkung().reicht() ? (a.wirkung().reicht() ? -1 : 1)
                : Integer.compare(b.wirkung().nachher(), a.wirkung().nachher()));
        List<Node> knoepfe = new ArrayList<>();
        for (int i = 0; i < Math.min(2, liste.size()); i++) {
            if (i == 1 && liste.get(0).wirkung().reicht()) {
                break; // die Empfehlung allein reicht
            }
            Moeglich mo = liste.get(i);
            mo.knopf().setWrapText(true);
            mo.knopf().setMaxWidth(Double.MAX_VALUE);
            if (i == 0) {
                mo.knopf().getStyleClass().add("hauptknopf");
            } else {
                mo.knopf().setText(LernplanText.WEITERE + mo.knopf().getText());
            }
            Node zeile = mo.knopf();
            if (mo.mitHilfe()) {
                HBox hbox = new HBox(6, mo.knopf(), HilfeSymbol.neu(LernplanText.INTENSIV_ERKLAERT));
                hbox.setAlignment(Pos.CENTER_LEFT);
                HBox.setHgrow(mo.knopf(), Priority.ALWAYS);
                zeile = hbox;
            }
            knoepfe.add(zeile);
        }
        return knoepfe;
    }

    // ---------------------------------------------------------------- Verlassen

    boolean hatAenderungen() {
        // Eine angefangene lernfreie Zeile steht noch nicht im Entwurf, ist aber Bedienung.
        return beruehrt || lernfrei.stream().anyMatch(z -> !z.gueltig()) || entwurf.veraendert(ausgang);
    }

    /** Änderung der Eingaben gegen den Stand beim Öffnen (das Vorwärtsblättern allein zählt nicht). */
    private boolean datenGeaendert() {
        return lernfrei.stream().anyMatch(z -> !z.gueltig()) || entwurf.veraendert(ausgang);
    }

    /**
     * Ein neuer Plan, der noch nie zwischengespeichert wurde, fragt IMMER; ein geöffneter Entwurf oder gespeicherter Plan nur bei
     * Änderungen (auch direkt nach dem Zwischenspeichern nicht ohne neue Änderung). "Speichern" legt den Plan an (wie "Plan speichern").
     */
    @Override
    public boolean verlassenErlaubt() {
        if (fertig) {
            return true;
        }
        if (entwurfSteuerung != null && entwurf.planId() == null) {
            // Neuer Plan: "Zwischenspeichern?" statt "Änderungen speichern?" (der Plan entsteht erst mit "Plan speichern")
            boolean nochNieGespeichert = entwurfSteuerung.geoeffnetId() == null;
            // Noch nie zwischengespeichert: fragt IMMER, auch bei "Automatisch zwischenspeichern" an
            return entwurfSteuerung.verlassen(this, nochNieGespeichert || datenGeaendert(), nochNieGespeichert, this::ausgangSetzen,
                    this::ausgangSetzen);
        }
        return FormularAuswahl.pruefen(datenGeaendert(), aenderungenFrage, () -> {
            String grund = hatModulMitTermin() ? sperrGrund(2) : LernplanText.WEITER_GRUND;
            if (grund != null) {
                FehlerKonzept.amKnopf(grund, fuss == null ? null : fuss.weiter()); // auch beim Zwischenspeichern: Blase am Weiter
                return false;
            }
            return speichernAusfuehren();
        }, this::ausgangSetzen).weiter();
    }

    // ---------------------------------------------------------------- Entwurf (Zwischenspeichern und Weitermachen)

    void entwurfSteuerungSetzen(EntwurfSteuerung steuerung) {
        this.entwurfSteuerung = steuerung;
    }

    @Override
    public de.studienplaner.service.EntwurfService.Art art() {
        return de.studienplaner.service.EntwurfService.Art.LERNPLAN;
    }

    /** Ein Entwurf je Semester. */
    @Override
    public String schluessel() {
        return String.valueOf(entwurf.semester().nummer());
    }

    @Override
    public int schritt() {
        return aktuell;
    }

    @Override
    public int schritteGesamt() {
        return LernplanText.SCHRITTE.size();
    }

    @Override
    public String beschreibung() {
        return entwurf.name() == null || entwurf.name().isBlank() ? Sprache.t("Lernplan ", "Study plan ") + entwurf.semester().text() : entwurf.name().strip();
    }

    @Override
    public String entwurfAlsText() {
        return de.studienplaner.service.EntwurfJson.schreiben(entwurf.alsDaten());
    }

    /**
     * Stellt Name, Semester, Planstart, Ziele, lernfreie Zeiten und die Gegenmaßnahmen wieder her und geht in den gespeicherten Schritt.
     * Die Analyse wird mit den aktuellen Daten neu gerechnet (Module, Kalender und Prüfungen können sich geändert haben).
     */
    @Override
    public void entwurfLaden(String daten, int schritt) {
        LernplanEntwurf geladen = LernplanEntwurf.aus(de.studienplaner.service.EntwurfJson.lesen(daten, LernplanEntwurf.Daten.class));
        // Der Name kommt aus der Nummer (Liste der Semester), nicht aus dem gespeicherten Text: Er folgt der heutigen Semesterlage.
        semesterBox.getItems().stream().filter(w -> w.nummer() == geladen.semester().nummer()).findFirst().ifPresent(geladen::setSemester);
        entwurf.uebernehmenVon(geladen);
        laedt = true;
        nameVomNutzer = true;
        nameFeld.setText(entwurf.name());
        if (semesterBox.getItems().stream().noneMatch(w -> w.equals(entwurf.semester()))) {
            semesterBox.getItems().add(entwurf.semester());
        }
        // der Eintrag der Liste (mit Markierung "aktuell"), nicht die geladene Kopie
        semesterBox.setValue(semesterBox.getItems().stream().filter(w -> w.equals(entwurf.semester())).findFirst().orElse(entwurf.semester()));
        KalenderFormular.datumSetzen(startFeld, entwurf.planStart());
        zielAlle.setValue(entwurf.zielStufe());
        lernfrei.clear();
        lernfreiZeilen.getChildren().clear();
        for (LernfreieZeit.Zeitraum z : entwurf.lernfrei()) {
            zeileEinfuegen(z.von(), z.bis(), false);
        }
        laedt = false;
        gewaehltesModul = null;
        neuBerechnen();
        ausgangSetzen();
        int ziel = Math.max(0, Math.min(schritt, schritteGesamt() - 1));
        while (ziel > 0 && sperrGrund(ziel) != null) {
            ziel--;
        }
        zeigeSchritt(ziel);
    }

    /** Womit "Bearbeiten" in der Rückfrage den vorhandenen Plan öffnet. */
    void navigationMitKontextSetzen(BiConsumer<Navigationsziel, Object> navigationKontext) {
        this.navigationKontext = navigationKontext;
    }

    void planSchrittOeffnerSetzen(BiConsumer<Long, Integer> oeffner) {
        this.planSchrittOeffner = oeffner;
    }

    /** Geht in den Schritt (nur in einen erreichbaren: sonst in den letzten davor); für den Rückweg aus dem Planer. */
    void schrittOeffnen(int schritt) {
        int ziel = Math.max(0, Math.min(schritt, schritteGesamt() - 1));
        while (ziel > 0 && sperrGrund(ziel) != null) {
            ziel--;
        }
        zeigeSchritt(ziel);
    }

    void planOeffnerSetzen(Consumer<Long> planOeffner) {
        this.planOeffner = planOeffner;
    }

    // ---------------------------------------------------------------- für Tests

    SchrittAnzeige schritteFuerTest() { return schritte; }
    void dialogeFuerTest(Dialoge d) { this.dialoge = d; }
    Node zusammenfassungFuerTest() { return zusammenfassung; }
    TableView<UebersichtZeile> uebersichtFuerTest() { return uebersicht; }
    TableView<ModulZeile> tabelleFuerTest() { return tabelle; }
    HakenSpalte<ModulZeile> hakenFuerTest() { return haken; }
    boolean beruehrtFuerTest() { return beruehrt; }
    TrackerRechts panelFuerTest() { return panel; }
    VBox lernfreiFuerTest() { return lernfreiZeilen; }
    LernplanEntwurf entwurfFuerTest() { return entwurf; }
    EntwurfSteuerung entwurfSteuerungFuerTest() { return entwurfSteuerung; }
    LernplanAnalyse.Ergebnis ergebnisFuerTest() { return ergebnis; }
    ImportFuss.Knoepfe fussFuerTest() { return fuss; }
    int schrittFuerTest() { return aktuell; }
    MeldungBox materialHinweisFuerTest() { return materialHinweis; }
    MeldungBox ziehHinweisFuerTest() { return ziehHinweis; }
    LernplanWochenplanAnsicht wochenplanFuerTest() { return wochenplanAnsicht; }
    TextField nameFeldFuerTest() { return nameFeld; }
    ComboBox<Lernstufe> zielAlleFuerTest() { return zielAlle; }
    Long gewaehltFuerTest() { return gewaehltesModul; }
    void doppelklickFuerTest(ModulErgebnis m) { versuchBearbeiten(m); }
}
