package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.BeispielProfilText;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EinstellungService.OptionsZeile;
import de.studienplaner.service.Option;
import de.studienplaner.service.OptionenText;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Die Seite "Einstellungen" mit drei Reitern: "Allgemein" (Speichern, Daten mit drei Import-Karten, Ordner; Standard), "Anzeige" (am Ende der Abschnitt "Bereiche") und "Lern-Planer". Jede Änderung wird
 * sofort gespeichert (Meldung "Gespeichert."), es gibt keinen Speichern-Knopf und deshalb keine offene Eingabe, die man
 * beim Verlassen retten müsste. Alle Werte, Standardwerte und Texte kommen aus {@link Option}, {@link EinstellungService} und
 * {@link OptionenText}; Farben und Größen stehen in studienplaner.css.
 */
final class OptionenAnsicht extends VBox {

    private final EinstellungService service;
    private final Long profilId;
    private final Runnable geaendert;

    /** Die drei Import-Karten im Bereich Daten (Titel, eine Zeile, Knopf "Öffnen"); die Knöpfe führen erst nach dem Setzen irgendwohin. */
    private final Map<String, Button> importKnoepfe = new LinkedHashMap<>();
    private Runnable klausurImport = () -> { };
    private Runnable icsImport = () -> { };
    private ZuordnungenAktion zuordnungen;
    private final javafx.scene.control.Hyperlink zuordnungenZuruecksetzen = new javafx.scene.control.Hyperlink();

    /** Die gelernten Modul-Zuordnungen des Kalender-Imports: Anzahl und Zurücksetzen (mit Rückfrage hier). */
    interface ZuordnungenAktion {
        int anzahl();

        void zuruecksetzen();
    }

    /** Die Karte Klausur-Termin-Import öffnet den Import. */
    void klausurImportOeffnerSetzen(Runnable oeffnen) {
        this.klausurImport = oeffnen;
    }

    /** Die Karte Kalender-Import öffnet den Import. */
    void icsImportOeffnerSetzen(Runnable oeffnen) {
        this.icsImport = oeffnen;
    }

    /** Der kleine Textknopf "Gelernte Zuordnungen (n) zurücksetzen" in der Karte Kalender-Import (nur sichtbar bei n > 0). */
    void zuordnungenSetzen(ZuordnungenAktion aktion) {
        this.zuordnungen = aktion;
        zuordnungenAktualisieren();
    }

    private void zuordnungenAktualisieren() {
        int n = zuordnungen == null ? 0 : zuordnungen.anzahl();
        zuordnungenZuruecksetzen.setText(de.studienplaner.service.IcsText.regelnZuruecksetzen(n));
        zuordnungenZuruecksetzen.setVisible(n > 0);
        zuordnungenZuruecksetzen.setManaged(n > 0);
    }

    private void zuordnungenZuruecksetzen() {
        if (zuordnungen == null || !frage.stellen(de.studienplaner.service.IcsText.REGELN_FRAGE_TITEL, de.studienplaner.service.IcsText.REGELN_FRAGE,
                de.studienplaner.service.IcsText.REGELN_JA)) {
            return;
        }
        zuordnungen.zuruecksetzen();
        zuordnungenAktualisieren();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, de.studienplaner.service.IcsText.REGELN_ZURUECKGESETZT);
    }

    /** Der Knopf "Öffnen" der Karte mit diesem Titel (Tests). */
    Button importKnopf(String titel) {
        return importKnoepfe.get(titel);
    }

    javafx.scene.control.Hyperlink zuordnungenKnopfFuerTest() {
        return zuordnungenZuruecksetzen;
    }

    private VBox karte(String titel, String zeile, Runnable oeffnen) {
        Button knopf = new Button(OptionenText.KARTE_KNOPF);
        knopf.setOnAction(event -> oeffnen.run());
        knopf.setTooltip(TooltipFabrik.geteilt(titel));
        importKnoepfe.put(titel, knopf);
        Region luecke = new Region();
        VBox.setVgrow(luecke, Priority.ALWAYS);
        VBox karte = new VBox(8, Formularbausteine.beschriftung(titel), grauerText(zeile), luecke, knopf);
        karte.getStyleClass().addAll("karte", "daten-karte");
        karte.setMaxWidth(Double.MAX_VALUE);
        return karte;
    }

    private final VBox ordner = new VBox(8);
    private final GridPane ordnerRaster = new GridPane();
    private final VBox ordnerKopf = new VBox();

    /**
     * Im Bereich Ordner: Datenordner und Sicherungsordner je in einer kompakten Zeile (Name, Pfad, "Ändern", "Auf Standard zurück"), darunter die letzte
     * Sicherung. Ein neuer Ordner wird nur vorgemerkt und gilt nach dem Neustart ({@link DatenOrdnerDialog}).
     *
     * @param geoeffnet der Ordner, den die Datenbank wirklich geöffnet hat
     */
    void datenOrteZeigen(DatenOrdnerDialog.Angaben angaben, java.nio.file.Path geoeffnet, String letzteZeile) {
        ordner.getChildren().clear();
        ordnerRaster.getChildren().clear();
        ordnerRaster.setHgap(RASTER_ABSTAND);
        ordnerRaster.setVgap(8);
        ordner.getChildren().add(ordnerRaster);
        ordnerKopf.setVisible(true);
        ordnerKopf.setManaged(true);
        de.studienplaner.service.DatenOrtDatei.Einstellung vorgemerkt = de.studienplaner.service.DatenOrtDatei.lesen(angaben.datei());
        Runnable neu = () -> datenOrteZeigen(angaben, geoeffnet, letzteZeile);
        datenOrtZeile(de.studienplaner.service.DatenOrtText.DATENORDNER_TITEL,
                de.studienplaner.service.DatenOrtText.zeile(geoeffnet, geoeffnet.equals(angaben.standardDaten())), vorgemerkt.datenordnerNeu(),
                knopf -> DatenOrdnerDialog.datenordnerAendern(getScene().getWindow(), angaben, knopf),
                knopf -> DatenOrdnerDialog.datenordnerStandard(angaben, knopf), neu);
        datenOrtZeile(de.studienplaner.service.DatenOrtText.SICHERUNGSORDNER_TITEL,
                de.studienplaner.service.DatenOrtText.zeile(angaben.ort().sicherungsordner(), angaben.ort().sicherungStandard()),
                vorgemerkt.sicherungsordnerNeu(), knopf -> DatenOrdnerDialog.sicherungsordnerAendern(getScene().getWindow(), angaben, knopf),
                knopf -> DatenOrdnerDialog.sicherungsordnerStandard(angaben, knopf), neu);
        wiederherstellenZeile(angaben, neu);
        ordner.getChildren().add(grauerText(letzteZeile));
        if (de.studienplaner.service.DatenOrdnerPruefung.gleichesLaufwerk(geoeffnet, angaben.ort().sicherungsordner())) {
            ordner.getChildren().add(grauerText(de.studienplaner.service.DatenOrtText.GLEICHES_LAUFWERK));
        }
    }

    /** Die dritte Zeile im Ordner-Raster: einen Export wählen und für den nächsten Start zur Wiederherstellung vormerken. */
    private void wiederherstellenZeile(DatenOrdnerDialog.Angaben angaben, Runnable neu) {
        Label name = Formularbausteine.beschriftung(de.studienplaner.service.DatenOrtText.WIEDERHERSTELLEN_TITEL);
        name.setMinWidth(ORDNER_NAME_BREITE);
        name.setPrefWidth(ORDNER_NAME_BREITE);
        List<de.studienplaner.service.DatenExport.Eintrag> exporte = de.studienplaner.service.DatenExport.alle(angaben.ort());
        ComboBox<de.studienplaner.service.DatenExport.Eintrag> auswahl = new ComboBox<>(javafx.collections.FXCollections.observableArrayList(exporte));
        auswahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(de.studienplaner.service.DatenExport.Eintrag e) {
                return e == null ? "" : de.studienplaner.service.DatenOrtText.sicherung(e.zeit(), e.verdaechtig());
            }

            @Override
            public de.studienplaner.service.DatenExport.Eintrag fromString(String text) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(auswahl, exporte.isEmpty() ? de.studienplaner.service.DatenOrtText.KEINE_SICHERUNG
                : de.studienplaner.service.DatenOrtText.SICHERUNG_WAEHLEN);
        auswahl.setDisable(exporte.isEmpty());
        VBox text = new VBox(2, auswahl);
        if (de.studienplaner.service.DatenWiederherstellung.vorgemerkt(angaben.ort())) {
            text.getChildren().add(grauerText(de.studienplaner.service.DatenOrtText.WIEDERHERSTELLEN_VORGEMERKT));
        }
        Button knopf = new Button(de.studienplaner.service.DatenOrtText.AUS_SICHERUNG);
        knopf.setDisable(exporte.isEmpty());
        knopf.setOnAction(event -> {
            if (DatenOrdnerDialog.ausSicherungWiederherstellen(angaben, auswahl.getValue(), knopf)) {
                neu.run();
            }
        });
        ordnerRaster.addRow(ordnerRaster.getRowCount(), name, text, knopf);
        for (javafx.scene.Node n : List.of(name, text, knopf)) {
            GridPane.setValignment(n, VPos.CENTER);
        }
    }

    private void datenOrtZeile(String titel, String wert, de.studienplaner.service.DatenOrtDatei.Wunsch wunsch,
                               java.util.function.Predicate<javafx.scene.Node> aendern, java.util.function.Predicate<javafx.scene.Node> standard, Runnable neu) {
        Label name = Formularbausteine.beschriftung(titel);
        name.setMinWidth(ORDNER_NAME_BREITE);
        name.setPrefWidth(ORDNER_NAME_BREITE);
        Label pfad = grauerText(wert);
        pfad.setTooltip(TooltipFabrik.neu(wert));
        VBox text = new VBox(2, pfad);
        if (wunsch.vorhanden()) {
            text.getChildren().add(grauerText(wunsch.standard() ? de.studienplaner.service.DatenOrtText.VORGEMERKT_STANDARD
                    : de.studienplaner.service.DatenOrtText.vorgemerkt(wunsch.ordner().orElseThrow())));
        }
        text.setMaxWidth(560); // die Knöpfe stehen direkt hinter dem Pfad, nicht am rechten Rand
        Button aendernKnopf = new Button(de.studienplaner.service.DatenOrtText.AENDERN);
        aendernKnopf.setOnAction(event -> {
            if (aendern.test(aendernKnopf)) {
                neu.run();
            }
        });
        Button standardKnopf = new Button(de.studienplaner.service.DatenOrtText.AUF_STANDARD);
        standardKnopf.setOnAction(event -> {
            if (standard.test(standardKnopf)) {
                neu.run();
            }
        });
        // ein Raster für beide Ordner: Die Pfad-Spalte ist so breit wie der längste Pfad, die Knöpfe stehen genau untereinander
        int zeile = ordnerRaster.getRowCount();
        HBox knoepfe = new HBox(8, aendernKnopf, standardKnopf);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        ordnerRaster.addRow(zeile, name, text, knoepfe);
        for (javafx.scene.Node n : List.of(name, text, knoepfe)) {
            GridPane.setValignment(n, VPos.CENTER);
        }
    }

    /** Das eine Raster aller Einstellungen: Beschriftung so breit, Abstand zum Wert so groß. */
    static final double BESCHRIFTUNG_BREITE = 360;
    static final double RASTER_ABSTAND = 24;
    private static final double ORDNER_NAME_BREITE = BESCHRIFTUNG_BREITE;

    private final Map<Option, ComboBox<Integer>> auswahlen = new LinkedHashMap<>();
    private final Map<Option, SchalterZelle> schalter = new LinkedHashMap<>();
    private final Map<Option, javafx.scene.Node> titelBoxen = new LinkedHashMap<>();
    private final Formularbausteine.GrundKnopf zuruecksetzen;
    // true, solange die Werte nur angezeigt werden: Dann speichert eine Wertänderung nichts.
    private boolean laedt;
    private ReiterLeiste reiter;
    private final java.util.List<javafx.scene.control.ToggleButton> tagKnoepfe = new java.util.ArrayList<>();

    OptionenAnsicht(EinstellungService service, Long profilId) {
        this(service, profilId, () -> { });
    }

    /** @param stineImport öffnet den Import-Ablauf (Knopf "Aus Stine importieren") */
    OptionenAnsicht(EinstellungService service, Long profilId, Runnable stineImport) {
        this(service, profilId, stineImport, () -> { });
    }

    /** @param geaendert läuft nach jeder gespeicherten Änderung (z. B. blendet die Leiste die Tipps ein oder aus) */
    OptionenAnsicht(EinstellungService service, Long profilId, Runnable stineImport, Runnable geaendert) {
        super(4);
        this.geaendert = geaendert;
        this.service = service;
        this.profilId = profilId;
        getStyleClass().add("optionen-seite");
        setPadding(new Insets(15));

        Button knopf = new Button(OptionenText.ZURUECKSETZEN);
        knopf.setOnAction(event -> zuruecksetzen());
        zuruecksetzen = new Formularbausteine.GrundKnopf(knopf);

        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        // Beispielprofil: ein neues Profil mit erfundenen Daten zum Ausprobieren (nie ein anderes Profil wird angefasst); die Knöpfe stehen oben neben "Auf Standard
        // zurücksetzen", weil die Seite bei 1280 x 820 keine Zeile mehr frei hat; die Erklärung steht im Tooltip.
        beispielAnlegen.setTooltip(TooltipFabrik.geteilt(BeispielProfilText.ANLEGEN_TIPP + " " + BeispielProfilText.ERKLAERUNG));
        beispielAnlegen.setOnAction(event -> beispielAnlegen());
        beispielLoeschen.setTooltip(TooltipFabrik.geteilt(BeispielProfilText.LOESCHEN_TIPP));
        beispielLoeschen.setOnAction(event -> beispielLoeschen());
        // Runde 15: Gibt es das Beispielprofil schon, steht an der Stelle von „anlegen“ „zurücksetzen“ (geht auch im Beispielprofil selbst)
        beispielZuruecksetzen.setTooltip(TooltipFabrik.geteilt(BeispielProfilText.ZURUECKSETZEN_TIPP));
        beispielZuruecksetzen.setOnAction(event -> beispielZuruecksetzen());
        Formularbausteine.sichtbar(beispielZuruecksetzen, false);
        HBox kopf = new HBox(10, Formularbausteine.ueberschrift(OptionenText.SEITE), abstand, beispielAnlegen, beispielZuruecksetzen, beispielLoeschen,
                zuruecksetzen);
        kopf.setAlignment(Pos.CENTER_LEFT);
        getChildren().add(kopf);

        // Drei Reiter, immer nur einer sichtbar: "Allgemein" (Speichern, Daten, Ordner; Standard), "Anzeige" und "Lern-Planer".
        VBox allgemein = new VBox(4);
        VBox anzeige = new VBox(4);
        VBox lernplaner = new VBox(4);
        for (Option.Gruppe gruppe : List.of(Option.Gruppe.ALLGEMEIN, Option.Gruppe.ANZEIGE, Option.Gruppe.LERNPLANER)) {
            VBox ziel = switch (gruppe) {
                case LERNPLANER -> lernplaner;
                case ANZEIGE -> anzeige;
                case ALLGEMEIN -> allgemein;
            };
            ziel.getChildren().add(Formularbausteine.abschnittskopf(OptionenText.gruppe(gruppe)));
            GridPane raster = rasterErzeugen();
            int zeile = 0;
            for (Option option : Option.values()) {
                if (option.getGruppe() == gruppe) {
                    javafx.scene.Node titelBox = titel(option);
                    titelBoxen.put(option, titelBox);
                    raster.add(titelBox, 0, zeile);
                    raster.add(option == Option.LERN_FREIE_TAGE ? tageFuer(option) : option.istSchalter() ? schalterFuer(option) : auswahlFuer(option), 1, zeile);
                    zeile++;
                }
            }
            if (gruppe == Option.Gruppe.ALLGEMEIN) {
                javafx.scene.Node titel = Formularbausteine.erklaert(Formularbausteine.beschriftung(OptionenText.SPRACHE), OptionenText.SPRACHE_ERKLAERUNG);
                GridPane.setValignment(titel, VPos.CENTER);
                raster.addRow(zeile, titel, sprachAuswahl);
            }
            ziel.getChildren().add(raster);
        }

        // Bereich Daten: drei gleich gebaute Karten nebeneinander (gleiche Breite über drei Spalten zu je einem Drittel), darunter EINE Zeile Datenschutz.
        allgemein.getChildren().add(Formularbausteine.abschnittskopf(OptionenText.GRUPPE_DATEN));
        karten.setHgap(16);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints drittel = new ColumnConstraints();
            drittel.setPercentWidth(100.0 / 3);
            karten.getColumnConstraints().add(drittel);
        }
        VBox ics = karte(de.studienplaner.service.IcsText.TITEL, de.studienplaner.service.IcsText.OPTIONEN_ERKLAERUNG, () -> icsImport.run());
        zuordnungenZuruecksetzen.setOnAction(event -> zuordnungenZuruecksetzen());
        zuordnungenZuruecksetzen.setFocusTraversable(true);
        // der Textknopf steht neben "Öffnen": So liegen die Knöpfe aller drei Karten auf einer Höhe
        Button oeffnen = importKnoepfe.get(de.studienplaner.service.IcsText.TITEL);
        int stelle = ics.getChildren().indexOf(oeffnen); // vor dem Umhängen: ein Knoten hat nur einen Elternteil
        ics.getChildren().remove(oeffnen);
        HBox knopfZeile = new HBox(8, oeffnen, zuordnungenZuruecksetzen);
        knopfZeile.setAlignment(Pos.CENTER_LEFT);
        ics.getChildren().add(stelle, knopfZeile);
        zuordnungenAktualisieren();
        stineKarte = karte(OptionenText.STINE_TITEL, OptionenText.STINE_ERKLAERUNG, stineImport);
        klausurKarte = karte(de.studienplaner.service.KlausurTerminText.TITEL, de.studienplaner.service.KlausurTerminText.OPTIONEN_ERKLAERUNG,
                () -> klausurImport.run());
        icsKarte = ics;
        importKartenZeigen();
        allgemein.getChildren().addAll(karten, grauerText(OptionenText.IMPORT_INFO));
        ordnerKopf.getChildren().setAll(Formularbausteine.abschnittskopf(OptionenText.GRUPPE_ORDNER));
        ordnerKopf.setVisible(false); // erst mit den Ordnerzeilen sichtbar
        ordnerKopf.setManaged(false);
        allgemein.getChildren().addAll(ordnerKopf, ordner);

        // Abschnitt "Bereiche" am Ende von "Anzeige": Schalter je Bereich; eine Änderung meldet sich beim Fenster (Leiste, Menü, grüne Meldung).
        bereicheAbschnitt = new BereicheAbschnitt(service, profilId, meldung -> {
            bereicheGeaendert.accept(meldung);
            importKartenZeigen();
        });
        anzeige.getChildren().add(bereicheAbschnitt);
        anzeigeSeite = anzeige;
        VBox inhalt = new VBox(allgemein);
        // Runde 8: fünfter Reiter „Stammdaten“ (das Formular setzt StudienplanerFx mit stammdatenSetzen ein)
        stammdatenSeite.getChildren().add(Formularbausteine.abschnittskopf(OptionenText.REITER_STAMMDATEN));
        // Runde 10 (Prüfung 22.11.): Stammdaten gleich nach Allgemein
        List<VBox> seiten = List.of(allgemein, stammdatenSeite, anzeige, lernplaner); // Runde 10 (26.11.): ohne Widget
        // Runde 10 (4.4): der Fußtext („gilt nur für dieses Profil, sofort gespeichert“) passt nicht zu den Stammdaten; dort steht links
        // schon „Bleibt nur auf diesem Rechner.“ (nichts doppelt)
        javafx.scene.Node fuss = InfoHinweis.tippZeile(OptionenText.TIPP);
        reiter = new ReiterLeiste(index -> {
            inhalt.getChildren().setAll(seiten.get(index));
            Formularbausteine.sichtbar(fuss, seiten.get(index) != stammdatenSeite);
        }, OptionenText.REITER_ALLGEMEIN, OptionenText.REITER_STAMMDATEN, OptionenText.REITER_ANZEIGE, OptionenText.REITER_LERNPLANER);
        getChildren().add(1, reiter);
        getChildren().add(inhalt);

        Region fuellung = new Region();
        VBox.setVgrow(fuellung, Priority.ALWAYS);
        getChildren().addAll(fuellung, fuss);

        werteLaden();
    }

    // ---------- Beispielprofil

    /** Was die Knöpfe „Beispielprofil anlegen/löschen“ tun (die Sicherung vorher gehört dazu); {@code Optional<String>} = leer: gelungen, sonst der Fehlersatz. */
    interface BeispielAktion {
        /** Die Nummer des vorhandenen Beispielprofils, sonst leer. */
        java.util.Optional<Long> vorhanden();

        java.util.Optional<String> anlegen();

        java.util.Optional<String> loeschen();

        /** Runde 15: öffnet das Profil mit dieser Nummer (nach dem Zurücksetzen des gerade benutzten Beispielprofils). */
        default void oeffnen(Long profilId) {
        }
    }

    /** Die Rückfrage (Titel, Text, Ja-Knopf); Tests ersetzen sie. */
    @FunctionalInterface
    interface Frage {
        boolean stellen(String titel, String text, String ja);
    }

    static Frage frage = Formularbausteine::bestaetigen;

    private final Button beispielAnlegen = new Button(BeispielProfilText.ANLEGEN);
    private final Button beispielLoeschen = new Button(BeispielProfilText.LOESCHEN);
    private final Button beispielZuruecksetzen = new Button(BeispielProfilText.ZURUECKSETZEN);
    private BeispielAktion beispiel;

    void beispielSetzen(BeispielAktion beispiel) {
        beispielSetzen(beispiel, () -> { });
    }

    /** @param nachAenderung läuft nach jedem gelungenen Anlegen oder Löschen (der Profilzähler unten im Fenster wird neu gezählt) */
    void beispielSetzen(BeispielAktion beispiel, Runnable nachAenderung) {
        this.beispiel = beispiel;
        this.beispielGeaendert = nachAenderung;
        beispielKnoepfeZeigen();
    }

    /** Runde 15: ohne Beispielprofil „anlegen“, mit „zurücksetzen“. */
    private void beispielKnoepfeZeigen() {
        boolean da = beispiel != null && beispiel.vorhanden().isPresent();
        Formularbausteine.sichtbar(beispielAnlegen, !da);
        Formularbausteine.sichtbar(beispielZuruecksetzen, da);
    }

    private Runnable beispielGeaendert = () -> { };

    Button beispielAnlegenFuerTest() {
        return beispielAnlegen;
    }

    Button beispielLoeschenFuerTest() {
        return beispielLoeschen;
    }

    Button beispielZuruecksetzenFuerTest() {
        return beispielZuruecksetzen;
    }

    /** Das Beispielprofil darf nie gelöscht oder ersetzt werden, solange man es gerade benutzt (diese Seite gehört zu ihm). */
    private boolean beispielIstAktuell(Button knopf) {
        if (beispiel.vorhanden().filter(id -> id.equals(profilId)).isPresent()) {
            FehlerKonzept.amKnopf(BeispielProfilText.ZUERST_WECHSELN, knopf);
            return true;
        }
        return false;
    }

    private void beispielAnlegen() {
        if (beispiel == null || beispielIstAktuell(beispielAnlegen)) {
            return;
        }
        boolean ersetzen = beispiel.vorhanden().isPresent();
        if (!frage.stellen(ersetzen ? BeispielProfilText.ERSETZEN_TITEL : BeispielProfilText.ANLEGEN_TITEL,
                ersetzen ? BeispielProfilText.ERSETZEN_FRAGE : BeispielProfilText.ANLEGEN_FRAGE,
                ersetzen ? BeispielProfilText.ERSETZEN_JA : BeispielProfilText.ANLEGEN_JA)) {
            return;
        }
        java.util.Optional<String> fehler = beispiel.anlegen();
        if (fehler.isPresent()) {
            FehlerKonzept.amKnopf(fehler.get(), beispielAnlegen);
        } else {
            beispielGeaendert.run();
            beispielKnoepfeZeigen();
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, BeispielProfilText.ANGELEGT);
        }
    }

    /**
     * Runde 15: löscht nur das Beispielprofil und legt es neu an (derselbe Weg wie „anlegen“, mit Sicherung vorher); andere Profile bleiben.
     * War es das gerade benutzte Profil, öffnet danach das neue.
     */
    private void beispielZuruecksetzen() {
        if (beispiel == null) {
            return;
        }
        java.util.Optional<Long> alt = beispiel.vorhanden();
        if (alt.isEmpty()) {
            FehlerKonzept.amKnopf(BeispielProfilText.KEIN_BEISPIEL, beispielZuruecksetzen);
            return;
        }
        if (!frage.stellen(BeispielProfilText.ZURUECKSETZEN_TITEL, BeispielProfilText.ZURUECKSETZEN_FRAGE, BeispielProfilText.ZURUECKSETZEN_JA)) {
            return;
        }
        java.util.Optional<String> fehler = beispiel.anlegen();
        if (fehler.isPresent()) {
            FehlerKonzept.amKnopf(fehler.get(), beispielZuruecksetzen);
            return;
        }
        beispielGeaendert.run();
        if (alt.get().equals(profilId)) {
            beispiel.vorhanden().ifPresent(beispiel::oeffnen);
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, BeispielProfilText.ZURUECKGESETZT);
    }

    private void beispielLoeschen() {
        if (beispiel == null || beispielIstAktuell(beispielLoeschen)) {
            return;
        }
        if (beispiel.vorhanden().isEmpty()) {
            FehlerKonzept.amKnopf(BeispielProfilText.KEIN_BEISPIEL, beispielLoeschen);
            return;
        }
        if (!frage.stellen(BeispielProfilText.LOESCHEN_TITEL, BeispielProfilText.LOESCHEN_FRAGE, BeispielProfilText.LOESCHEN_JA)) {
            return;
        }
        java.util.Optional<String> fehler = beispiel.loeschen();
        if (fehler.isPresent()) {
            FehlerKonzept.amKnopf(fehler.get(), beispielLoeschen);
        } else {
            beispielGeaendert.run();
            beispielKnoepfeZeigen();
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, BeispielProfilText.GELOESCHT);
        }
    }

    /** Öffnet einen Reiter über seinen Namen (Kontext eines Links, zum Beispiel "Lern-Planer"); unbekannt oder null = "Allgemein". */
    void reiterOeffnen(Object name) {
        if (name instanceof de.studienplaner.service.StammdatenFelder.Abschnitt abschnitt) { // Runde 10: direkt ein Abschnitt der Stammdaten
            reiter.waehlen(1);
            if (stammdaten != null) {
                stammdaten.zeigen(abschnitt);
            }
            return;
        }
        reiter.waehlen(reiterIndex(name));
    }

    /**
     * Der Reiter zu einem Namen: Die Links der Tipps tragen den deutschen Namen ({@code OPTIONEN:Lern-Planer}), andere Stellen den
     * sichtbaren (in der englischen Oberfläche übersetzten). Beide Schreibweisen gelten; unbekannt = 0 ("Allgemein").
     */
    static int reiterIndex(Object name) {
        if (name == null) {
            return 0;
        }
        if (OptionenText.REITER_STAMMDATEN.equals(name) || "Stammdaten".equals(name)) {
            return 1;
        }
        if (OptionenText.REITER_ANZEIGE.equals(name) || "Anzeige".equals(name)) {
            return 2;
        }
        if (OptionenText.REITER_LERNPLANER.equals(name) || "Lern-Planer".equals(name)) {
            return 3;
        }
        return 0;
    }

    private final VBox stammdatenSeite = new VBox(4);
    private StammdatenAnsicht stammdaten;

    /** Runde 8: das Formular „Stammdaten“ (braucht den LebenService). */
    void stammdatenSetzen(de.studienplaner.service.LebenService leben) {
        stammdatenSetzen(leben, null);
    }

    /** Runde 9: mit dem Link zur Seite Arbeit (null = Bereich Arbeit aus). */
    void stammdatenSetzen(de.studienplaner.service.LebenService leben, Runnable arbeitOeffnen) {
        stammdatenSetzen(leben, null, arbeitOeffnen);
    }

    /** Runde 9: mit dem StudiengangService (Name und Uni-Angaben stehen im Abschnitt Person bzw. Studium). */
    void stammdatenSetzen(de.studienplaner.service.LebenService leben, de.studienplaner.service.StudiengangService studiengaenge,
                          Runnable arbeitOeffnen) {
        stammdaten = new StammdatenAnsicht(leben, studiengaenge, profilId);
        stammdaten.arbeitOeffnerSetzen(arbeitOeffnen);
        stammdatenSeite.getChildren().setAll(stammdaten);
    }

    /** Runde 10 (Prüfung 26.11.): nach dem Speichern der Stammdaten (z. B. Studium angelegt) übernimmt das Hauptfenster das Profil. */
    void stammdatenGespeichertSetzen(java.util.function.Consumer<de.studienplaner.model.Studiengang> nachDemSpeichern) {
        if (stammdaten != null) {
            stammdaten.gespeichertSetzen(nachDemSpeichern);
        }
    }

    StammdatenAnsicht stammdatenFuerTest() {
        return stammdaten;
    }


    // Der Abschnitt "Bereiche" in "Anzeige" (Referenz gehalten, kein Suchen im Szenengraph).
    private BereicheAbschnitt bereicheAbschnitt;
    private VBox anzeigeSeite;

    /** Ein weiterer Abschnitt am Ende der Seite „Anzeige“. */
    void anzeigeErgaenzen(javafx.scene.Node abschnitt) {
        anzeigeSeite.getChildren().add(abschnitt);
    }

    BereicheAbschnitt bereicheFuerTest() {
        return bereicheAbschnitt;
    }

    // Die drei Import-Karten im Bereich Daten; Stine- und Klausur-Termin-Import gehören zu Studium und fehlen, solange es aus ist.
    private final GridPane karten = new GridPane();
    private VBox stineKarte;
    private VBox klausurKarte;
    private VBox icsKarte;
    private java.util.function.Consumer<String> bereicheGeaendert = meldung -> Statusband.zeigen(MeldungBox.Typ.ERFOLG, meldung);

    /** Was nach dem Umschalten eines Bereichs passiert (das Fenster passt Leiste und Menü an und zeigt die grüne Meldung). */
    void bereicheGeaendertSetzen(java.util.function.Consumer<String> nachUmschalten) {
        this.bereicheGeaendert = nachUmschalten;
    }

    /** Legt die sichtbaren Import-Karten ohne Lücke von links in die Drittel-Spalten (Bereich-Register). */
    private void importKartenZeigen() {
        boolean studium = de.studienplaner.service.AppBereiche.an(de.studienplaner.service.AppBereiche.STUDIUM);
        List<VBox> sichtbar = studium ? List.of(stineKarte, klausurKarte, icsKarte) : List.of(icsKarte);
        karten.getChildren().clear();
        for (int i = 0; i < sichtbar.size(); i++) {
            karten.add(sichtbar.get(i), i, 0);
            GridPane.setFillHeight(sichtbar.get(i), true);
            GridPane.setValignment(sichtbar.get(i), VPos.TOP);
        }
    }

    /**
     * Runde 17: Sprache der App (Deutsch | English). Keine {@link Option} in der DB: Die Sprache muss vor Spring und vor jeder Text-Klasse
     * feststehen, deshalb speichert {@link de.studienplaner.service.Sprache} sie in den Java-Preferences; sie gilt nach dem Neustart.
     */
    private final ComboBox<String> sprachAuswahl = sprachAuswahlBauen();

    private static ComboBox<String> sprachAuswahlBauen() {
        ComboBox<String> box = new ComboBox<>(javafx.collections.FXCollections.observableArrayList("de", "en"));
        box.getStyleClass().add("sprache-auswahl"); // eigene Klasse: keine Option, wie .optionen-auswahl gestaltet
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(String sprache) {
                return sprache == null ? "" : "en".equals(sprache) ? OptionenText.ENGLISCH : OptionenText.DEUTSCH;
            }

            @Override
            public String fromString(String text) {
                return null;
            }
        });
        box.setValue(de.studienplaner.service.Sprache.gespeichert()); // vor dem Zuhörer: Anzeigen speichert nichts
        box.setTooltip(TooltipFabrik.geteilt(OptionenText.SPRACHE_ERKLAERUNG));
        box.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (jetzt == null) {
                return;
            }
            if (de.studienplaner.service.Sprache.merken("en".equals(jetzt))) {
                Statusband.zeigen(MeldungBox.Typ.ERFOLG, OptionenText.SPRACHE_NEUSTART);
            } else {
                FehlerKonzept.amFeld(box, OptionenText.SPRACHE_FEHLER, box);
            }
        });
        return box;
    }

    ReiterLeiste reiterFuerTest() {
        return reiter;
    }

    ComboBox<Integer> auswahlFuerTest(Option option) {
        return auswahlen.get(option);
    }

    /** Der Schalter einer Ein/Aus-Option ({@link Option#istSchalter}). */
    SchalterZelle schalterFuerTest(Option option) {
        return schalter.get(option);
    }

    static GridPane rasterErzeugen() {
        GridPane raster = new GridPane();
        raster.setHgap(RASTER_ABSTAND);
        raster.setVgap(6);
        ColumnConstraints links = new ColumnConstraints();
        links.setPrefWidth(BESCHRIFTUNG_BREITE);
        links.setMinWidth(BESCHRIFTUNG_BREITE);
        links.setMaxWidth(BESCHRIFTUNG_BREITE);
        ColumnConstraints rechts = new ColumnConstraints();
        rechts.setPrefWidth(340);
        raster.getColumnConstraints().addAll(links, rechts);
        return raster;
    }

    /** Der Titel einer Option; Erklärsatz und Standardwert stehen NUR im Tooltip (eine Zeile pro Option, einheitlich für alle). */
    private static javafx.scene.Node titel(Option option) {
        javafx.scene.Node titel = Formularbausteine.erklaert(Formularbausteine.beschriftung(OptionenText.bezeichnung(option)),
                OptionenText.erklaerung(option) + "\n" + OptionenText.standard(option));
        GridPane.setValignment(titel, VPos.CENTER);
        return titel;
    }

    /** Der Tooltip der Standard-Ziel-Stufe nennt die Einheitsdauer; er wird nach jeder Änderung neu gebaut. */
    private void zielStufeTooltipAktualisieren() {
        HBox box = (HBox) titelBoxen.get(Option.LERN_ZIEL_STUFE);
        if (box != null) {
            box.getChildren().setAll(new java.util.ArrayList<>(((HBox) titel(Option.LERN_ZIEL_STUFE)).getChildren()));
            auswahlen.get(Option.LERN_ZIEL_STUFE).setTooltip(TooltipFabrik.geteilt(OptionenText.erklaerung(Option.LERN_ZIEL_STUFE)));
        }
    }

    static Label grauerText(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("optionen-erklaerung");
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    /** Eine Ein/Aus-Option als Schalter; gespeichert wird wie bisher 1 (an) oder 0 (aus). */
    private SchalterZelle schalterFuer(Option option) {
        SchalterZelle zelle = new SchalterZelle();
        zelle.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!laedt) {
                speichern(option, jetzt ? 1 : 0, zelle);
            }
        });
        // Die Erklärung der Option steht auch als Tooltip am Schalter.
        zelle.setTooltip(TooltipFabrik.geteilt(OptionenText.erklaerung(option)));
        schalter.put(option, zelle);
        return zelle;
    }

    private ComboBox<Integer> auswahlFuer(Option option) {
        ComboBox<Integer> box = new ComboBox<>();
        box.getItems().setAll(option.getErlaubt());
        box.getStyleClass().add("optionen-auswahl");
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer wert) {
                return wert == null ? "" : OptionenText.wert(option, wert);
            }

            @Override
            public Integer fromString(String text) {
                return null;
            }
        });
        box.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!laedt && jetzt != null) {
                speichern(option, jetzt, box);
            }
        });
        // Die Erklärung der Option steht auch als Tooltip am Dropdown.
        box.setTooltip(TooltipFabrik.geteilt(OptionenText.erklaerung(option)));
        auswahlen.put(option, box);
        return box;
    }

    /** Sieben Knöpfe Mo bis So für die lernfreien Wochentage; die Option speichert die Maske. */
    private HBox tageFuer(Option option) {
        HBox reihe = new HBox(4);
        for (int i = 0; i < 7; i++) {
            javafx.scene.control.ToggleButton knopf = new javafx.scene.control.ToggleButton(OptionenText.tagKurz(i));
            knopf.getStyleClass().addAll("reiter-knopf", "wochentag-knopf");
            knopf.setTooltip(TooltipFabrik.geteilt(OptionenText.tagVoll(i)));
            knopf.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> {
                if (!laedt) {
                    int maske = 0;
                    for (int k = 0; k < tagKnoepfe.size(); k++) {
                        maske |= tagKnoepfe.get(k).isSelected() ? 1 << k : 0;
                    }
                    speichern(option, maske, knopf);
                }
            });
            tagKnoepfe.add(knopf);
            reihe.getChildren().add(knopf);
        }
        return reihe;
    }

    /** @param anker das Bedienelement, an dem eine Ablehnung als Blase steht (nie im Statusband) */
    private void speichern(Option option, int wert, Node anker) {
        // Ungewöhnliche Werte (z. B. Tageslimit über 10 Stunden) fragen vorher nach; unmögliche lehnt der Service ab.
        var regel = service.pruefen(profilId, option, wert);
        if (regel.art() == de.studienplaner.service.LernOptionenRegeln.Pruefung.Art.UNGEWOEHNLICH
                && !Formularbausteine.bestaetigen(OptionenText.UNGEWOEHNLICH_TITEL, regel.text(), OptionenText.UNGEWOEHNLICH_JA)) {
            werteLaden();
            return;
        }
        try {
            service.setzen(profilId, option, wert);
            einheitUebernehmen();
            geaendert.run();
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, OptionenText.GESPEICHERT);
        } catch (IllegalArgumentException e) {
            FehlerKonzept.amFeld(anker, e.getMessage(), anker);
        }
        werteLaden();
    }

    private void zuruecksetzen() {
        if (Formularbausteine.bestaetigen(de.studienplaner.service.DialogFrage.kurz(OptionenText.RUECKFRAGE_TITEL, OptionenText.RUECKFRAGE_TEXT),
                OptionenText.RUECKFRAGE_JA, "Abbrechen", true)) {
            service.zuruecksetzen(profilId);
            einheitUebernehmen();
            geaendert.run();
            werteLaden();
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, OptionenText.ZURUECKGESETZT);
        }
    }

    /** Die gewählte Bezeichnung der Punkte gilt sofort für alle danach geöffneten Ansichten (Leistungseinheit). */
    private void einheitUebernehmen() {
        Leistungseinheit.setzen(service.einheit(profilId));
        de.studienplaner.service.Einheitsdauer.setzen(service.wert(profilId, de.studienplaner.service.Option.EINHEITSDAUER));
        zielStufeTooltipAktualisieren();
    }

    /** Zeigt die geltenden Werte; der Knopf "Auf Standard zurücksetzen" ist gesperrt, solange alles auf dem Standard steht. */
    private void werteLaden() {
        laedt = true;
        List<OptionsZeile> zeilen = service.alle(profilId);
        boolean alleStandard = true;
        for (OptionsZeile zeile : zeilen) {
            if (zeile.option() == Option.LERN_FREIE_TAGE) {
                for (int k = 0; k < tagKnoepfe.size(); k++) {
                    tagKnoepfe.get(k).setSelected((zeile.wert() & (1 << k)) != 0);
                }
            } else {
                if (zeile.option().istSchalter()) {
                    schalter.get(zeile.option()).setSelected(zeile.wert() == 1);
                } else {
                    auswahlen.get(zeile.option()).setValue(zeile.wert());
                }
            }
            // "Auf Standard zurücksetzen" gilt für das Profil; die App-weite Option (Automatisch zwischenspeichern) bleibt, wie sie ist.
            alleStandard &= zeile.istStandard() || zeile.option().istGlobal();
        }
        zuruecksetzen.setGrund(alleStandard ? OptionenText.SCHON_STANDARD : null);
        laedt = false;
    }
}
