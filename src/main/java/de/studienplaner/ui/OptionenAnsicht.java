package de.studienplaner.ui;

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
 * Die Seite "Allgemeine Optionen": Einstellungen pro Profil in den Blöcken Kalender, Anzeige und Daten. Jede Änderung wird
 * sofort gespeichert (Meldung "Gespeichert."), es gibt keinen Speichern-Knopf und deshalb keine offene Eingabe, die man
 * beim Verlassen retten müsste. Alle Werte, Standardwerte und Texte kommen aus {@link Option}, {@link EinstellungService} und
 * {@link OptionenText}; Farben und Größen stehen in studienplaner.css.
 */
final class OptionenAnsicht extends VBox {

    private final EinstellungService service;
    private final Long profilId;
    private final Runnable geaendert;
    private GridPane datenRaster;

    /** Im Bereich Daten: die Zeile für den Klausur-Termin-Import (Beschreibung links, Knopf rechts, wie beim Stine-Import). */
    void klausurImportOeffnerSetzen(Runnable oeffnen) {
        Button knopf = new Button(de.studienplaner.service.KlausurTerminText.KNOPF);
        knopf.setOnAction(event -> oeffnen.run());
        VBox text = new VBox(2, Formularbausteine.beschriftung(de.studienplaner.service.KlausurTerminText.TITEL),
                grauerText(de.studienplaner.service.KlausurTerminText.OPTIONEN_ERKLAERUNG));
        GridPane.setValignment(text, VPos.TOP);
        datenRaster.add(text, 0, 1);
        datenRaster.add(knopf, 1, 1);
    }

    private final java.util.List<javafx.scene.Node> datenOrtKnoten = new java.util.ArrayList<>();

    /**
     * Im Bereich Daten: Datenordner und Sicherungsordner, je mit "Ändern" und "Auf Standard zurück", dazu die letzte Sicherung. Ein neuer
     * Ordner wird nur vorgemerkt und gilt nach dem Neustart ({@link DatenOrdnerDialog}).
     *
     * @param geoeffnet der Ordner, den die Datenbank wirklich geöffnet hat
     */
    void datenOrteZeigen(DatenOrdnerDialog.Angaben angaben, java.nio.file.Path geoeffnet, String letzteZeile) {
        datenRaster.getChildren().removeAll(datenOrtKnoten);
        datenOrtKnoten.clear();
        de.studienplaner.service.DatenOrtDatei.Einstellung vorgemerkt = de.studienplaner.service.DatenOrtDatei.lesen(angaben.datei());
        Runnable neu = () -> datenOrteZeigen(angaben, geoeffnet, letzteZeile);
        datenOrtZeile(3, de.studienplaner.service.DatenOrtText.DATENORDNER_TITEL,
                de.studienplaner.service.DatenOrtText.zeile(geoeffnet, geoeffnet.equals(angaben.standardDaten())), vorgemerkt.datenordnerNeu(),
                knopf -> DatenOrdnerDialog.datenordnerAendern(getScene().getWindow(), angaben, knopf),
                knopf -> DatenOrdnerDialog.datenordnerStandard(angaben, knopf), neu);
        datenOrtZeile(4, de.studienplaner.service.DatenOrtText.SICHERUNGSORDNER_TITEL,
                de.studienplaner.service.DatenOrtText.zeile(angaben.ort().sicherungsordner(), angaben.ort().sicherungStandard()),
                vorgemerkt.sicherungsordnerNeu(), knopf -> DatenOrdnerDialog.sicherungsordnerAendern(getScene().getWindow(), angaben, knopf),
                knopf -> DatenOrdnerDialog.sicherungsordnerStandard(angaben, knopf), neu);
        VBox letzte = new VBox(2, grauerText(letzteZeile));
        GridPane.setValignment(letzte, VPos.TOP);
        datenRaster.add(letzte, 0, 5);
        datenOrtKnoten.add(letzte);
    }

    private void datenOrtZeile(int zeile, String titel, String wert, de.studienplaner.service.DatenOrtDatei.Wunsch wunsch,
                               java.util.function.Predicate<javafx.scene.Node> aendern, java.util.function.Predicate<javafx.scene.Node> standard, Runnable neu) {
        VBox text = new VBox(2, Formularbausteine.beschriftung(titel), grauerText(wert));
        if (wunsch.vorhanden()) {
            text.getChildren().add(grauerText(wunsch.standard() ? de.studienplaner.service.DatenOrtText.VORGEMERKT_STANDARD
                    : de.studienplaner.service.DatenOrtText.vorgemerkt(wunsch.ordner().orElseThrow())));
        }
        GridPane.setValignment(text, VPos.TOP);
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
        javafx.scene.layout.HBox knoepfe = new javafx.scene.layout.HBox(8, aendernKnopf, standardKnopf);
        GridPane.setValignment(knoepfe, VPos.TOP);
        datenRaster.add(text, 0, zeile);
        datenRaster.add(knoepfe, 1, zeile);
        datenOrtKnoten.add(text);
        datenOrtKnoten.add(knoepfe);
    }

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
        HBox kopf = new HBox(10, Formularbausteine.ueberschrift(OptionenText.SEITE), abstand, beispielAnlegen, beispielLoeschen, zuruecksetzen);
        kopf.setAlignment(Pos.CENTER_LEFT);
        getChildren().add(kopf);

        // Zwei Reiter, immer nur einer sichtbar: "Anzeige" (Kalender, Anzeige, Daten) und "Lernplaner".
        VBox anzeige = new VBox(4);
        VBox lernplaner = new VBox(4);
        for (Option.Gruppe gruppe : Option.Gruppe.values()) {
            VBox ziel = gruppe == Option.Gruppe.LERNPLANER ? lernplaner : anzeige;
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
            ziel.getChildren().add(raster);
        }

        anzeige.getChildren().add(Formularbausteine.abschnittskopf(OptionenText.GRUPPE_DATEN));
        GridPane daten = rasterErzeugen();
        Button stine = new Button(OptionenText.STINE_KNOPF);
        stine.setOnAction(event -> stineImport.run());
        VBox stineText = new VBox(2, Formularbausteine.beschriftung(OptionenText.STINE_TITEL), grauerText(OptionenText.STINE_ERKLAERUNG));
        GridPane.setValignment(stineText, VPos.TOP);
        daten.add(stineText, 0, 0);
        daten.add(stine, 1, 0);
        datenRaster = daten;
        // Der Info-Text zum Import steht zwischen den beiden Importen (Zeile 0 und 1) und den Ordnern (ab Zeile 3), über beide Spalten.
        javafx.scene.Node importInfo = InfoHinweis.tippZeile(OptionenText.IMPORT_INFO);
        GridPane.setColumnSpan(importInfo, 2);
        daten.add(importInfo, 0, 2);
        anzeige.getChildren().add(daten);

        VBox inhalt = new VBox(anzeige);
        reiter = new ReiterLeiste(index -> inhalt.getChildren().setAll(index == 0 ? anzeige : lernplaner),
                OptionenText.REITER_ANZEIGE, OptionenText.REITER_LERNPLANER);
        getChildren().add(1, reiter);
        getChildren().add(inhalt);

        Region fuellung = new Region();
        VBox.setVgrow(fuellung, Priority.ALWAYS);
        getChildren().addAll(fuellung, InfoHinweis.tippZeile(OptionenText.TIPP));

        werteLaden();
    }

    // ---------- Beispielprofil

    /** Was die Knöpfe „Beispielprofil anlegen/löschen“ tun (die Sicherung vorher gehört dazu); {@code Optional<String>} = leer: gelungen, sonst der Fehlersatz. */
    interface BeispielAktion {
        /** Die Nummer des vorhandenen Beispielprofils, sonst leer. */
        java.util.Optional<Long> vorhanden();

        java.util.Optional<String> anlegen();

        java.util.Optional<String> loeschen();
    }

    /** Die Rückfrage (Titel, Text, Ja-Knopf); Tests ersetzen sie. */
    @FunctionalInterface
    interface Frage {
        boolean stellen(String titel, String text, String ja);
    }

    static Frage frage = Formularbausteine::bestaetigen;

    private final Button beispielAnlegen = new Button(BeispielProfilText.ANLEGEN);
    private final Button beispielLoeschen = new Button(BeispielProfilText.LOESCHEN);
    private BeispielAktion beispiel;

    void beispielSetzen(BeispielAktion beispiel) {
        beispielSetzen(beispiel, () -> { });
    }

    /** @param nachAenderung läuft nach jedem gelungenen Anlegen oder Löschen (der Profilzähler unten im Fenster wird neu gezählt) */
    void beispielSetzen(BeispielAktion beispiel, Runnable nachAenderung) {
        this.beispiel = beispiel;
        this.beispielGeaendert = nachAenderung;
    }

    private Runnable beispielGeaendert = () -> { };

    Button beispielAnlegenFuerTest() {
        return beispielAnlegen;
    }

    Button beispielLoeschenFuerTest() {
        return beispielLoeschen;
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
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, BeispielProfilText.ANGELEGT);
        }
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
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, BeispielProfilText.GELOESCHT);
        }
    }

    /** Öffnet einen Reiter über seinen Namen (Kontext eines Links, zum Beispiel "Lernplaner"); unbekannt = "Anzeige". */
    void reiterOeffnen(Object name) {
        reiter.waehlen(OptionenText.REITER_LERNPLANER.equals(name) ? 1 : 0);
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

    private static GridPane rasterErzeugen() {
        GridPane raster = new GridPane();
        raster.setHgap(24);
        raster.setVgap(6);
        ColumnConstraints links = new ColumnConstraints();
        links.setPrefWidth(360);
        links.setMaxWidth(360);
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

    private static Label grauerText(String text) {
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
        if (Formularbausteine.bestaetigen(OptionenText.RUECKFRAGE_TITEL, OptionenText.RUECKFRAGE_TEXT,
                OptionenText.RUECKFRAGE_JA)) {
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
