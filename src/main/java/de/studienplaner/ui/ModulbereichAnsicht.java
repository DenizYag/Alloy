package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.BereichsFarbe;
import de.studienplaner.service.BereichFortschritt;
import de.studienplaner.service.DeinStudiumDaten;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.PanelTexte;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.BereichStatistik;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.StatistikService;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static de.studienplaner.ui.Formularbausteine.cpUebersichtZeigen;
import static de.studienplaner.ui.Formularbausteine.kopfTooltip;
import static de.studienplaner.ui.Formularbausteine.aktionsSpalte;
import static de.studienplaner.ui.Formularbausteine.formularKnoepfe;
import static de.studienplaner.ui.Formularbausteine.nurSichtbarWenn;
import static de.studienplaner.ui.Formularbausteine.optionaleZahl;
import static de.studienplaner.ui.Formularbausteine.optionalesZahlenfeld;
import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;
import static de.studienplaner.ui.Formularbausteine.zahl;
import static de.studienplaner.ui.Formularbausteine.zahlenSpalte;
import static de.studienplaner.ui.Formularbausteine.zahlOderNull;
import static de.studienplaner.ui.Formularbausteine.zahlSetzen;
import static de.studienplaner.ui.Formularbausteine.zahlenFeld;

/**
 * Modulbereiche eines Profils: Tabelle aller Bereiche (mit ✎ und ✕) und ein Formular
 * für einen neuen oder einen bestehenden Bereich.
 * <p>
 * Gleiches Muster wie ModulAnsicht: "Neuer Modulbereich", ✎ und Doppelklick zeigen das
 * Formular an Stelle der Tabelle. Speichern, Abbrechen und Löschen führen zur Tabelle zurück.
 * Die Ansicht kennt den Studiengang nur zum Anzeigen (Id, Gesamt-CP); die Regeln prüft der Service.
 */
public class ModulbereichAnsicht extends VBox implements Verlassbar {

    private final ModulbereichService service;
    private final StatistikService statistikService;
    // Auswertung je Bereichs-Id (erreichte CP inkl. Module), beim Laden der Tabelle geholt.
    private final Map<Long, BereichStatistik> statistikJeBereich = new HashMap<>();
    // Graue Zeile "Aus Modulen: … · Gesamt: …" unter "Bereits erreichte CP" (nur beim Bearbeiten).
    private final Label cpUebersicht = new Label();
    private final Studiengang studiengang;
    // Die Zahlen von "Dein Studium" (rechts ohne Auswahl), vom StatistikService geholt.
    private DeinStudiumDaten deinStudium = DeinStudiumDaten.von(new de.studienplaner.service.Statistik(0, 0, null, 0, 0, List.of(),
            false, 0, java.util.Map.of(), java.util.Map.of()));

    private final Label info = new Label();

    // --- Tabellenbereich ---
    private final TableView<Modulbereich> tabelle = new TableView<>();
    // Als Feld gespeichert, damit wir die Spalte später ein- und ausblenden können.
    private final TableColumn<Modulbereich, String> modulanzahlSpalte =
            spalte(Sprache.t("Modulanzahl", "Modules"),ModulbereichAnsicht::modulText);

    // --- Formular ---
    private final VBox formular;
    private final RechtspanelSteuerung<Modulbereich> steuerung;
    // Das Formular im rechten Feld, wie es die Steuerung braucht.
    private final TrackerFormular panelFormular = new TrackerFormular() {
        @Override
        public javafx.scene.Node knoten() {
            return formular;
        }

        @Override
        public boolean hatAenderungen() {
            return ModulbereichAnsicht.this.hatAenderungen();
        }

        @Override
        public boolean speichern() {
            return speichernOk();
        }
    };
    private final Label formularUeberschrift = ueberschrift("");
    private final TextField name = new TextField();
    private final TextField mindestCp = zahlenFeld(0);
    // "Steht an Stelle": 1 bis Anzahl der Bereiche (neu: eine Stelle mehr, vorbelegt ganz hinten).
    private final ComboBox<Integer> position = new ComboBox<>();
    // Die Bereiche in der Reihenfolge der Seite (wie der Service sie liefert).
    private List<Modulbereich> reihenfolge = List.of();
    private final SchalterZelle pflichtbereich = new SchalterZelle(Sprache.t("Pflichtbereich (alle Module müssen angelegt sein)", "Required area (all modules must be created)"));
    // Wahl- oder Freibereich (Semester-Planer); Bereiche mit "Wahl" oder "Frei" im Namen schlagen ihn nur vor (Hinweis darunter).
    private final SchalterZelle wahlFrei = new SchalterZelle(de.studienplaner.service.WahlFreiVorschlag.SCHALTER);
    private final Label wahlFreiHinweis = new Label(de.studienplaner.service.WahlFreiVorschlag.HINWEIS);
    private final ComboBox<Wertung> wertung = WertungAuswahl.erstellen(false);
    private final BereichsFarbWahl farbWahl = new BereichsFarbWahl();
    // Schaltet das Feld "Bereits erreichte CP" ein und aus (gleiches Muster wie die Modulanzahl).
    private final SchalterZelle cpVorgabe = new SchalterZelle(Leistungseinheit.text(Sprache.t("Bereits erreichte {LP} angeben", "Enter {LP} already earned")));
    private final TextField erreichteCp = zahlenFeld(0);
    // Schaltet die beiden Felder zur Modulanzahl ein und aus.
    private final SchalterZelle modulVorgabe = new SchalterZelle(Sprache.t("Vorgabe zur Modulanzahl?", "Set a module count?"));
    private final TextField mindestModule = optionalesZahlenfeld();
    private final TextField maximalModule = optionalesZahlenfeld();
    // Platz für die Knopfzeile; setzeModus() baut sie je nach Modus neu (mit/ohne Löschen).
    private final VBox knopfBereich = new VBox();
    // Id des gerade bearbeiteten Bereichs; null = Modus "Neu".
    private Long bearbeiteteId;
    // Name beim Laden, für Rückfrage und Meldung (das Namensfeld könnte schon geändert sein).
    private String bearbeiteterName;

    // Zurück-Knöpfe gibt es hier nicht: Das übernimmt die Navigationsleiste oben.
    public ModulbereichAnsicht(ModulbereichService service, StatistikService statistikService,
                               Studiengang studiengang) {
        this.service = service;
        this.statistikService = statistikService;
        this.studiengang = studiengang;

        tabelleEinrichten();
        // Rechts: Statistik des gewählten Bereichs (ohne Auswahl die Übersicht), "hinzufügen" und ✎ zeigen das Formular.
        steuerung = new RechtspanelSteuerung<>(tabelle, Modulbereich::getId,
                () -> PanelInhalte.bereichUebersicht(deinStudium, this::neuerBereich),
                b -> {
                    BereichStatistik s = statistikJeBereich.get(b.getId());
                    return s == null ? PanelInhalte.bereichUebersicht(deinStudium, this::neuerBereich)
                            : PanelInhalte.bereich(BereichFortschritt.von(s), this::neuerBereich);
                });
        steuerung.beiAuswahlBearbeiten(this::bereichBearbeiten); // Runde 13c: Master-Detail
        formular = formularBauen();
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        HBox.setHgrow(tabelle, Priority.ALWAYS);
        HBox inhalt = new HBox(10, tabelle, steuerung.rechts());
        VBox.setVgrow(inhalt, Priority.ALWAYS);

        setSpacing(10);
        setPadding(new Insets(15));
        getChildren().addAll(ueberschrift(Sprache.t("Modulbereiche", "Module areas")), info, inhalt);
        Formularbausteine.auswahlBeiLeerklickLoeschen(this, tabelle);

        tabelleAktualisieren();
    }

    // ---------- Tabelle ----------

    private void tabelleEinrichten() {
        // Ganz links: ⚠ bei einem Pflichtbereich, dem noch Module fehlen (Text vom StatistikService).
        tabelle.getColumns().add(Formularbausteine.warnSpalte(this::warnungenVon));
        // Nur einfache Felder lesen, niemals getModule() (LAZY, würde hier einen Fehler auslösen).
        // Der Name steht als Chip in der Farbe des Bereichs (wirksame Farbe aus der Statistik).
        tabelle.getColumns().add(BereichsChip.spalte(Sprache.t("Name", "Name"),Modulbereich::getName, b -> {
            BereichStatistik auswertung = statistikJeBereich.get(b.getId());
            return auswertung == null ? null : auswertung.farbe();
        }));
        TableColumn<Modulbereich, Integer> noetigSpalte = zahlenSpalte(Sprache.t("Nötig", "Required"),Modulbereich::getMindestCp);
        kopfTooltip(noetigSpalte, Leistungseinheit.text(Sprache.t("So viele {LP} brauchst du in diesem Bereich zum Bestehen.", "You need this many {LP} in this area to pass.")));
        tabelle.getColumns().add(noetigSpalte);
        tabelle.getColumns().add(modulanzahlSpalte);
        // Gesamtwert aus dem StatistikService (Startwert + bestandene Module), nicht nur der Startwert.
        TableColumn<Modulbereich, Integer> cpSpalte = zahlenSpalte(Leistungseinheit.text(Sprache.t("{LP} erreicht", "{LP} earned")),b -> {
            BereichStatistik auswertung = statistikJeBereich.get(b.getId());
            return auswertung == null ? null : auswertung.erreichteCp();
        });
        kopfTooltip(cpSpalte, Leistungseinheit.text(Sprache.t("Startwert plus {LP} bestandener Module.", "Starting value plus {LP} of passed modules.")));
        tabelle.getColumns().add(cpSpalte);
        // ✎ macht dasselbe wie ein Doppelklick, ✕ löscht nach Rückfrage.
        tabelle.getColumns().add(aktionsSpalte(this::bereichBearbeiten,
                b -> bereichLoeschen(b.getId(), b.getName())));

        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.spaltenBreiten(tabelle);
        tabelle.setPlaceholder(new Label(AnsichtText.NOCH_KEINE_MODULBEREICHE_ANGELEGT_KLICKE));

        // Doppelklick auf eine Zeile: Bereich bearbeiten (wie ✎).
        tabelle.setRowFactory(t -> {
            TableRow<Modulbereich> zeile = new TableRow<>();
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    bereichBearbeiten(zeile.getItem());
                }
            });
            Formularbausteine.warnZeile(zeile, this::warnungenVon);
            return zeile;
        });
    }

    /** Warnungen eines Bereichs aus der Statistik (höchstens eine: fehlende Module im Pflichtbereich). */
    private List<String> warnungenVon(Modulbereich bereich) {
        BereichStatistik auswertung = statistikJeBereich.get(bereich.getId());
        return auswertung == null || auswertung.warnung() == null ? List.of() : List.of(auswertung.warnung());
    }

    /** Lädt die Bereiche neu und aktualisiert die Infozeile. */
    private void tabelleAktualisieren() {
        List<Modulbereich> bereiche = service.modulbereicheVon(studiengang.getId());
        statistikJeBereich.clear();
        de.studienplaner.service.Statistik statistikGesamt = statistikService.statistikVon(studiengang.getId());
        deinStudium = DeinStudiumDaten.von(statistikGesamt);
        for (BereichStatistik auswertung : statistikGesamt.bereiche()) {
            statistikJeBereich.put(auswertung.id(), auswertung);
        }
        reihenfolge = bereiche;
        steuerung.laden(bereiche);

        // Spalte "Modulanzahl" nur zeigen, wenn mindestens ein Bereich eine Vorgabe hat.
        // anyMatch prüft die Bedingung und hört beim ersten Treffer auf.
        modulanzahlSpalte.setVisible(bereiche.stream()
                .anyMatch(b -> b.getMindestModule() != null || b.getMaximalModule() != null));

        // Nur eine Summe für die Anzeige; die eigentliche Regel prüft der Service beim Speichern.
        int verplant = ModulbereichService.mindestSumme(bereiche);
        int gesamt = studiengang.getGesamtCp();
        info.setText(Leistungseinheit.text(Sprache.t("Gesamt-{LP}: ", "Total {LP}: ")) + gesamt
                + Leistungseinheit.text(Sprache.t(" | Nötige {LP} verplant: ", " | Required {LP} planned: ")) + verplant
                + Sprache.t(" | noch frei: ", " | still free: ") +ModulbereichService.nochFrei(gesamt, verplant));
    }

    // ---------- Formular ----------

    private VBox formularBauen() {
        name.setPromptText(Sprache.t("z. B. Wahlpflicht", "e.g. Electives"));
        // Speichern bleibt gesperrt, bis die Pflichtfelder da sind (Pflichtfelder).
        name.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        name.textProperty().addListener((eigenschaft, vorher, jetzt) -> wahlFreiHinweisZeigen());
        wahlFrei.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> wahlFreiHinweisZeigen());
        wahlFrei.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.WahlFreiVorschlag.SCHALTER_TIPP));
        wahlFreiHinweis.getStyleClass().add("plausi-hinweis");
        wahlFreiHinweis.setWrapText(true);
        wahlFreiHinweis.managedProperty().bind(wahlFreiHinweis.visibleProperty());
        wahlFreiHinweis.setVisible(false);
        mindestCp.textProperty().addListener((eigenschaft, vorher, jetzt) -> freigabeAktualisieren());
        mindestModule.setTooltip(TooltipFabrik.geteilt(Sprache.t("Leer = keine Vorgabe.", "Empty = no limit.")));
        maximalModule.setTooltip(TooltipFabrik.geteilt(Sprache.t("Leer = keine Vorgabe.", "Empty = no limit.")));

        // Raster mit begrenzter Feldbreite, damit das Formular kompakt bleibt.
        pflichtbereich.setWrapText(true);
        // Graue Zeile "Aus Modulen: … · Gesamt: …", nur beim Bearbeiten (unabhängig vom Haken).
        cpUebersicht.setStyle(Formularbausteine.GRAUER_TEXT);
        cpUebersicht.setWrapText(true);
        VBox erreichteBox = KalenderFormular.feld(Leistungseinheit.text(Sprache.t("Bereits erreichte {LP}", "{LP} already earned")), erreichteCp);
        VBox modulBox = new VBox(8, KalenderFormular.feld(Sprache.t("Mindestanzahl Module", "Minimum modules"), mindestModule),
                KalenderFormular.feld(Sprache.t("Höchstanzahl Module", "Maximum modules"), maximalModule));
        position.setTooltip(TooltipFabrik.geteilt(PanelTexte.BEREICH_POSITION_TIPP));
        VBox raster = new VBox(8, KalenderFormular.feld(Sprache.t("Name", "Name"), name), KalenderFormular.feld(PanelTexte.BEREICH_POSITION, position),
                KalenderFormular.feld(Leistungseinheit.text(Sprache.t("Nötige {LP}", "Required {LP}")), mindestCp),
                pflichtbereich, wahlFrei, wahlFreiHinweis, cpVorgabe, erreichteBox, cpUebersicht, modulVorgabe, modulBox,
                KalenderFormular.feld(Sprache.t("Wertung", "Weighting"), wertung), KalenderFormular.feld(Sprache.t("Farbe", "Colour"), farbWahl));

        // Das Feld ist nur mit Haken sichtbar. Der Listener setzt NICHTS zurück: Ohne Haken wird beim
        // Speichern 0 genommen (siehe speichern), so kann kein Listener einen geladenen Wert überschreiben.
        nurSichtbarWenn(cpVorgabe.selectedProperty(), erreichteBox);
        nurSichtbarWenn(modulVorgabe.selectedProperty(), modulBox);
        // Listener: Beim Abhaken die Felder leeren, damit keine unsichtbaren alten Werte übrig bleiben.
        modulVorgabe.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!jetzt) {
                mindestModule.clear();
                maximalModule.clear();
            }
        });

        VBox formular = new VBox(10, formularUeberschrift, raster, knopfBereich);
        WertungsHilfeLink.untenAnhaengen(formular, false);
        return formular;
    }

    /** Hinweis unter dem Schalter: nur ein Vorschlag, der Schalter wird nie von selbst gesetzt (WahlFreiVorschlag). */
    private void wahlFreiHinweisZeigen() {
        wahlFreiHinweis.setVisible(de.studienplaner.service.WahlFreiVorschlag.vorschlagen(name.getText(), wahlFrei.isSelected()));
    }

    // ---------- Pflichtfelder und Änderungen ----------

    private final FormularZustand zustand = new FormularZustand();
    private Formularbausteine.GrundKnopf speichernKnopf;

    /** Was fehlt, in der Reihenfolge des Formulars (Feld und Satz für die Blase). */
    private List<Sprechblase.Ziel> fehler() {
        return Pflichtfelder.ziele(Pflichtfelder.Pflichtfeld.eingabe(Sprache.t("Name", "Name"), name.getText(), name),
                Pflichtfelder.Pflichtfeld.eingabe(Leistungseinheit.text(Sprache.t("Nötige {LP}", "Required {LP}")),mindestCp.getText(), mindestCp));
    }

    private void freigabeAktualisieren() {
        FehlerKonzept.anwenden(List.of(name, mindestCp), fehler(), speichernKnopf);
    }

    /** Alle Eingaben als ein Text (Ausgangszustand nach dem Laden, siehe FormularZustand). */
    private String stand() {
        return String.join("|", name.getText(), mindestCp.getText(), String.valueOf(pflichtbereich.isSelected()),
                String.valueOf(wahlFrei.isSelected()), String.valueOf(cpVorgabe.isSelected()), erreichteCp.getText(), String.valueOf(modulVorgabe.isSelected()),
                mindestModule.getText(), maximalModule.getText(), String.valueOf(wertung.getValue()),
                String.valueOf(farbWahl.gewaehlt()), String.valueOf(position.getValue()));
    }

    /** Füllt das Dropdown "Steht an Stelle" mit 1 bis {@code anzahl} und wählt {@code gewaehlt}. */
    private void positionenFuellen(int anzahl, int gewaehlt) {
        position.getItems().setAll(java.util.stream.IntStream.rangeClosed(1, anzahl).boxed().toList());
        position.setValue(gewaehlt);
    }

    /** Hat der Nutzer im offenen Formular etwas geändert? */
    boolean hatAenderungen() {
        return steuerung.formularOffen() && zustand.geaendert(stand());
    }

    /** Seitenwechsel und Fenster schließen: bei Änderungen im offenen Formular "Änderungen speichern?". */
    @Override
    public boolean verlassenErlaubt() {
        return steuerung.verlassenOk();
    }

    /** "Neuer Modulbereich": leeres Formular im Modus "Neu", an Stelle der Tabelle. */
    private void neuerBereich() {
        if (!steuerung.darfOeffnen(null)) {
            return;
        }
        zuruecksetzen();
        positionenFuellen(reihenfolge.size() + 1, reihenfolge.size() + 1);
        setzeModus(null);
        steuerung.zeigeFormular(panelFormular, null);
        zustand.merken(stand());
    }

    /**
     * ✎ oder Doppelklick: Formular im Modus "Bearbeiten", vorbelegt aus dem Bereich.
     * Nur einfache Felder, die der Service schon geliefert hat, kein getModule() (LAZY).
     */
    private void bereichBearbeiten(Modulbereich bereich) {
        // Derselbe Bereich ist schon offen: nichts wird neu geladen. Abbrechen in der Rückfrage: alles bleibt.
        if (!steuerung.darfOeffnen(bereich.getId())) {
            return;
        }
        zuruecksetzen();
        name.setText(bereich.getName());
        zahlSetzen(mindestCp, bereich.getMindestCp());
        pflichtbereich.setSelected(bereich.isPflichtbereich());
        wahlFrei.setSelected(bereich.isWahlFrei());
        // Nicht gesetzt (null) wird im Formular als "Zählt normal" gezeigt und beim Speichern so festgelegt.
        wertung.setValue(bereich.getWertung() == null ? Wertung.NORMAL : bereich.getWertung());
        // Wirksame Farbe (bei Altbereichen ohne gespeicherten Wert die nach der Reihenfolge im Profil).
        BereichStatistik farbAuswertung = statistikJeBereich.get(bereich.getId());
        // Alte Schlüssel (vor der Palette mit zehn Farben) zeigen ihre neue Farbe.
        farbWahl.setzen(farbAuswertung != null ? farbAuswertung.farbe()
                : bereich.getFarbe() == null ? null : BereichsFarbe.wirksam(bereich.getFarbe(), 0).name());
        // Wert eintragen UND Haken setzen, wenn der gespeicherte Wert größer 0 ist (Feld wird sichtbar).
        zahlSetzen(erreichteCp, bereich.getErreichteCp());
        cpVorgabe.setSelected(bereich.getErreichteCp() > 0);

        // Erst die Checkbox setzen, dann die Felder füllen:
        // Das Abhaken leert die Felder (Listener), das würde sonst die Werte wieder löschen.
        Integer min = bereich.getMindestModule();
        Integer max = bereich.getMaximalModule();
        modulVorgabe.setSelected(min != null || max != null);
        mindestModule.setText(min == null ? "" : String.valueOf(min));
        maximalModule.setText(max == null ? "" : String.valueOf(max));

        positionenFuellen(Math.max(1, reihenfolge.size()), Math.max(1, reihenfolge.indexOf(bereich) + 1));
        bearbeiteterName = bereich.getName();
        // Zahlen aus dem StatistikService (beim Laden der Tabelle geholt); hier nur Text.
        BereichStatistik auswertung = statistikJeBereich.get(bereich.getId());
        if (auswertung != null) {
            cpUebersichtZeigen(cpUebersicht, auswertung.modulCp(), auswertung.erreichteCp(),
                    auswertung.mindestCp());
        }
        setzeModus(bereich.getId());
        steuerung.zeigeFormular(panelFormular, bereich.getId());
        zustand.merken(stand()); // erst jetzt ist das Formular ganz geladen
    }

    /**
     * Stellt Überschrift und Knopfzeile auf "Neu" (id = null) oder "Bearbeiten".
     * "Bereich löschen" gibt es nur beim Bearbeiten.
     */
    private void setzeModus(Long id) {
        bearbeiteteId = id;
        boolean bearbeiten = id != null;
        formularUeberschrift.setText(bearbeiten ? Sprache.t("Modulbereich bearbeiten", "Edit module area") : Sprache.t("Neuer Modulbereich", "New module area"));
        javafx.scene.layout.HBox knoepfe = formularKnoepfe(this::speichern, steuerung::beenden,
                bearbeiten ? this::loeschen : null, Sprache.t("Bereich löschen", "Delete area"));
        speichernKnopf = Formularbausteine.speichernKnopf(knoepfe);
        knopfBereich.getChildren().setAll(knoepfe);
        freigabeAktualisieren();
    }

    /** Leert alle Felder (die einzige Stelle dafür). Den Modus setzt setzeModus(). */
    private void zuruecksetzen() {
        name.clear();
        zahlSetzen(mindestCp, 0);
        pflichtbereich.setSelected(false);
        wahlFrei.setSelected(false);
        wertung.setValue(Wertung.NORMAL);
        farbWahl.setzen(service.vorgeschlageneFarbe(studiengang.getId()));
        cpVorgabe.setSelected(false);
        zahlSetzen(erreichteCp, 0);
        // Im Neu-Modus gibt es keine Übersichtszeile.
        cpUebersicht.setText("");
        sichtbar(cpUebersicht, false);
        // Abhaken blendet die Felder aus, der Listener leert sie.
        modulVorgabe.setSelected(false);
    }

    /**
     * Liest die Eingaben und ruft je nach Modus "anlegen" oder "ändern" im Service auf.
     * Bei einem Fehler (z. B. leerer Name) bleibt das Formular offen, damit man korrigieren kann.
     */
    private void speichern() {
        speichernOk();
    }

    /** Speichert wie der Knopf; true = gelungen (bei einem Fehler steht die Meldung im Formular). */
    private boolean speichernOk() {
        freigabeAktualisieren();
        if (FehlerKonzept.zeigen(fehler(), speichernKnopf)) {
            return false;
        }
        try {
            String eingabeName = name.getText();
            int eingabeMindestCp = zahl(mindestCp);
            // Ohne Haken gibt es keine Vorgabe: null an den Service.
            Integer eingabeMin = modulVorgabe.isSelected() ? optionaleZahl(mindestModule) : null;
            Integer eingabeMax = modulVorgabe.isSelected() ? optionaleZahl(maximalModule) : null;
            boolean eingabePflicht = pflichtbereich.isSelected();
            // Ohne Haken (oder bei leerem Feld) sind es 0 erreichte CP, kein Fehler.
            int eingabeErreichteCp = cpVorgabe.isSelected() ? zahlOderNull(erreichteCp) : 0;

            Modulbereich bereich;
            String text;
            int gewaehltePosition = position.getValue() == null ? Integer.MAX_VALUE : position.getValue();
            int alteStelle = bearbeiteteId == null ? reihenfolge.size() + 1
                    : reihenfolge.stream().map(Modulbereich::getId).toList().indexOf(bearbeiteteId) + 1;
            if (bearbeiteteId == null) {
                bereich = service.modulbereichAnlegen(studiengang.getId(), eingabeName, eingabeMindestCp,
                        eingabePflicht, eingabeMin, eingabeMax, eingabeErreichteCp, wertung.getValue(), farbWahl.gewaehlt());
                text = Sprache.t("angelegt", "created");
            } else {
                bereich = service.modulbereichAendern(bearbeiteteId, eingabeName, eingabeMindestCp,
                        eingabePflicht, eingabeMin, eingabeMax, eingabeErreichteCp, wertung.getValue(), farbWahl.gewaehlt());
                text = Sprache.t("geändert", "changed");
            }

            service.wahlFreiSetzen(bereich.getId(), wahlFrei.isSelected());
            if (gewaehltePosition != alteStelle) {
                service.positionSetzen(bereich.getId(), gewaehltePosition);
            }
            steuerung.beenden();
            // Lädt die Tabelle neu: aktualisiert auch Infozeile, Spalte "Modulanzahl" und das rechte Feld.
            tabelleAktualisieren();
            zeigeMeldung(Sprache.t("Modulbereich '", "Module area '") +bereich.getName() + "' " + text + ".", Color.GREEN);
            return true;
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
            return false;
        }
    }

    /** Knopf "Bereich löschen" im Formular: dieselbe Methode wie das ✕. */
    private void loeschen() {
        bereichLoeschen(bearbeiteteId, bearbeiteterName);
    }

    /**
     * Die einzige Lösch-Methode für Bereiche (✕ und Knopf "Bereich löschen"):
     * Rückfrage, löschen, zurück zur Tabelle, grüne Meldung. Die Module bleiben erhalten.
     * Verweigert der Service, erscheint eine rote Meldung und die Ansicht bleibt, wie sie ist.
     */
    private void bereichLoeschen(Long id, String bereichName) {
        boolean bestaetigt = Formularbausteine.loeschen(de.studienplaner.service.RueckfrageText.bereichLoeschen(bereichName));
        if (!bestaetigt) {
            return;
        }
        try {
            service.modulbereichLoeschen(id);
            if (java.util.Objects.equals(steuerung.bearbeiteteId(), id)) {
                steuerung.beenden();
            }
            tabelleAktualisieren();
            zeigeMeldung("'" + bereichName + "' gelöscht.", Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /** Fehler bei offenem Formular stehen als Blase am Knopf, alles andere im Statusband. */
    private void zeigeMeldung(String text, Color farbe) {
        boolean fehler = farbe == Color.RED;
        if (fehler && steuerung.formularOffen()) {
            FehlerKonzept.amKnopf(text, knopfBereich);
        } else {
            Statusband.zeigen(fehler ? MeldungBox.Typ.FEHLER : MeldungBox.Typ.ERFOLG, text);
        }
    }

    /** Beschreibt die Modulgrenzen kurz, z. B. "4–6", "ab 4", "bis 6" oder "–". */
    private static String modulText(Modulbereich bereich) {
        Integer min = bereich.getMindestModule();
        Integer max = bereich.getMaximalModule();
        if (min != null && max != null) {
            return min + "–" + max;
        }
        if (min != null) {
            return Sprache.t("ab ", "from ") + min;
        }
        if (max != null) {
            return Sprache.t("bis ", "up to ") + max;
        }
        return "–";
    }

    // ---------- Zugriff für Tests ----------

    TableView<Modulbereich> tabelleFuerTest() { return tabelle; }

    void neuerBereichFuerTest() { neuerBereich(); }
    ComboBox<Integer> positionFuerTest() { return position; }
    void bearbeitenFuerTest(Modulbereich bereich) { bereichBearbeiten(bereich); }
    boolean hatAenderungenFuerTest() { return hatAenderungen(); }

    javafx.scene.Node formularFuerTest() { return formular; }

    BereichsFarbWahl farbWahlFuerTest() { return farbWahl; }
}
