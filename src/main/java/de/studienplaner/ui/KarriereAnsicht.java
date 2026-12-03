package de.studienplaner.ui;

import de.studienplaner.model.BewerbungStatus;
import de.studienplaner.service.BewerbungZeile;
import de.studienplaner.service.KarriereRegeln;
import de.studienplaner.service.KarriereService;
import de.studienplaner.service.KarriereText;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Runde 15: die Seite Karriere. Links das Bewerbungsziel als eine Zeile mit Fortschritt und der Tracker als Kanban,
 * rechts fest das Formular für eine Bewerbung (Merkliste › Beworben › Gespräch › Zusage/Absage). Die Seite rechnet nichts: Regeln in {@link KarriereRegeln},
 * Speichern im {@link KarriereService}, Texte in {@link KarriereText}.
 */
class KarriereAnsicht extends BorderPane implements Verlassbar {

    private static final double FORMULAR_BREITE = 360;
    private final KarriereService service;
    private final Long profilId;
    private final HBox spalten = new HBox(16);
    private final TextField firma = new TextField();
    private final TextField stelle = new TextField();
    private final ComboBox<BewerbungStatus> status = new ComboBox<>();
    private final DatePicker beworbenAm = new DatePicker();
    private final DatePicker frist = new DatePicker();
    private final DatePicker gespraech = new DatePicker();
    private final TextField gespraechZeit = new TextField();
    private final TextField link = new TextField();
    private final TextField notiz = new TextField();
    private final Label formTitel = Formularbausteine.ueberschrift(KarriereText.NEU);
    private final HBox formKnoepfe;
    private final Formularbausteine.GrundKnopf speichernKnopf;
    private final Spinner<Integer> zielAnzahl = new Spinner<>(1, 99, 5);
    private final ComboBox<KarriereRegeln.Zeitraum> zielZeitraum = new ComboBox<>();
    private boolean zielEingabeGeladen;
    private final Button zielEntfernen = new Button(KarriereText.ZIEL_ENTFERNEN);
    private final HBox zielStand = new HBox(12);
    private final HBox eingabe = new HBox(8, zielAnzahl, zielZeitraum);
    private Long bearbeiteId;
    private String ausgang = "";
    private boolean bereit;

    /** @param profilId das gewählte Profil (die Seite zeigt nur dessen Bewerbungen) */
    KarriereAnsicht(KarriereService service, Long profilId) {
        this.service = service;
        this.profilId = profilId;

        status.getItems().setAll(BewerbungStatus.values());
        status.setConverter(new StringConverter<>() {
            @Override
            public String toString(BewerbungStatus s) {
                return s == null ? "" : KarriereText.status(s);
            }

            @Override
            public BewerbungStatus fromString(String s) {
                return null;
            }
        });
        for (DatePicker d : List.of(beworbenAm, frist, gespraech)) {
            KalenderFormular.datumFeldEinrichten(d);
        }
        Formularbausteine.optional(beworbenAm, KarriereText.BEWORBEN_TIPP);
        Formularbausteine.optional(frist, KarriereText.FRIST_TIPP);
        Formularbausteine.optional(gespraech, KarriereText.GESPRAECH_TIPP);
        Formularbausteine.optional(stelle);
        Formularbausteine.optional(link, KarriereText.LINK_TIPP);
        Formularbausteine.optional(notiz);
        Formularbausteine.uhrzeitFeldEinrichten(gespraechZeit, true);

        formKnoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::formLeeren, null, null);
        speichernKnopf = Formularbausteine.speichernKnopf(formKnoepfe);

        HBox gespraechZeile = new HBox(8, gespraech, gespraechZeit);
        gespraechZeit.setPrefWidth(80);
        HBox.setHgrow(gespraech, Priority.ALWAYS);
        VBox formular = new VBox(8, formTitel,
                Formularbausteine.beschriftung(KarriereText.FIRMA), firma,
                Formularbausteine.beschriftung(KarriereText.STELLE), stelle,
                Formularbausteine.beschriftung(KarriereText.STATUS), status,
                Formularbausteine.beschriftung(KarriereText.BEWORBEN_AM), beworbenAm,
                Formularbausteine.beschriftung(KarriereText.FRIST), frist,
                Formularbausteine.beschriftung(KarriereText.GESPRAECH), gespraechZeile,
                Formularbausteine.beschriftung(KarriereText.LINK), link,
                Formularbausteine.beschriftung(KarriereText.NOTIZ), notiz, formKnoepfe);
        for (Region r : List.of(firma, stelle, status, beworbenAm, frist, link, notiz)) {
            r.setMaxWidth(Double.MAX_VALUE);
        }
        formular.getStyleClass().add("glas-karte");
        formular.setPadding(new Insets(16));
        formular.setPrefWidth(FORMULAR_BREITE);
        formular.setMinWidth(FORMULAR_BREITE);
        formular.setMaxWidth(FORMULAR_BREITE);

        // Kopf über die ganze Breite; darunter Spalten und Formular, beide oben bündig. Die Spalten sind so hoch wie ihr Inhalt, höchstens so hoch wie der Platz.
        VBox kopfBereich = new VBox(16, Formularbausteine.ueberschrift(KarriereText.TITEL), zielKarte());
        kopfBereich.setPadding(new Insets(0, 0, 16, 0));
        setTop(kopfBereich);
        ScrollPane rechts = new ScrollPane(formular);
        rechts.setFitToWidth(true);
        rechts.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rechts.getStyleClass().add("kanban-scroll");
        rechts.setMinWidth(FORMULAR_BREITE);
        rechts.setPrefWidth(FORMULAR_BREITE);
        rechts.setMaxWidth(FORMULAR_BREITE);
        HBox.setHgrow(spalten, Priority.ALWAYS);
        spalten.setFillHeight(false); // jede Spalte so hoch wie ihr Inhalt, höchstens der Platz der Mitte (dann scrollt sie in sich)
        HBox mitte = new HBox(16, spalten, rechts);
        mitte.setFillHeight(false);
        mitte.setAlignment(Pos.TOP_LEFT);
        spalten.maxHeightProperty().bind(mitte.heightProperty());
        rechts.maxHeightProperty().bind(mitte.heightProperty());
        setCenter(mitte);
        setPadding(new Insets(16));

        for (var feld : List.of(firma, stelle, link, notiz, gespraechZeit)) {
            feld.textProperty().addListener((o, a, b) -> abgleichen());
        }
        for (DatePicker d : List.of(beworbenAm, frist, gespraech)) {
            d.valueProperty().addListener((o, a, b) -> abgleichen());
            d.getEditor().textProperty().addListener((o, a, b) -> abgleichen());
        }
        status.valueProperty().addListener((o, a, b) -> abgleichen());
        bereit = true;
        formLeeren();
        aktualisieren();
    }

    // ---------- Bewerbungsziel

    private VBox zielKarte() {
        zielZeitraum.getItems().setAll(KarriereRegeln.Zeitraum.values());
        zielZeitraum.setValue(KarriereRegeln.Zeitraum.WOCHE);
        zielZeitraum.setConverter(new StringConverter<>() {
            @Override
            public String toString(KarriereRegeln.Zeitraum z) {
                return z == null ? "" : KarriereText.proZeitraum(z);
            }

            @Override
            public KarriereRegeln.Zeitraum fromString(String s) {
                return null;
            }
        });
        Button speichern = new Button(KarriereText.ZIEL_SPEICHERN);
        speichern.setOnAction(e -> {
            service.zielSetzen(profilId, new KarriereRegeln.Ziel(zielAnzahl.getValue(), zielZeitraum.getValue()));
            aktualisieren();
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, KarriereText.ZIEL_GESPEICHERT);
        });
        zielEntfernen.setOnAction(e -> {
            if (Formularbausteine.loeschen(KarriereText.ZIEL_ENTFERNEN_FRAGE)) {
                service.zielSetzen(profilId, null);
                aktualisieren();
                Statusband.zeigen(MeldungBox.Typ.ERFOLG, KarriereText.ZIEL_ENTFERNT);
            }
        });
        eingabe.getChildren().addAll(speichern, zielEntfernen);
        eingabe.setAlignment(Pos.CENTER_LEFT);
        eingabe.setVisible(false); // klappt per ✎ oder Link auf
        eingabe.setManaged(false);
        zielStand.setAlignment(Pos.CENTER_LEFT);
        return new VBox(8, zielStand, eingabe);
    }

    private void zielAnzeigen() {
        zielStand.getChildren().clear();
        var fortschritt = service.fortschritt(profilId);
        zielEntfernen.setDisable(fortschritt.isEmpty());
        eingabe.setVisible(false);
        eingabe.setManaged(false);
        if (fortschritt.isEmpty()) {
            Hyperlink setzen = new Hyperlink(KarriereText.ZIEL_SETZEN);
            setzen.setOnAction(e -> eingabeUmschalten());
            zielStand.getChildren().add(setzen);
            return;
        }
        KarriereRegeln.Fortschritt f = fortschritt.get();
        if (!zielEingabeGeladen) { // nur beim Aufbau und nach Speichern/Entfernen, sonst überschreibt jedes Aktualisieren eine laufende Eingabe
            zielAnzahl.getValueFactory().setValue(f.ziel().anzahl());
            zielZeitraum.setValue(f.ziel().zeitraum());
            zielEingabeGeladen = true;
        }
        ProgressBar leiste = new ProgressBar(f.anteil());
        leiste.getStyleClass().add("fortschritt-tuerkis");
        leiste.setPrefWidth(160);
        Button aendern = Formularbausteine.symbolKnopf(Symbole.BEARBEITEN, KarriereText.ZIEL_TIPP, Formularbausteine.SYMBOL_GRAU);
        aendern.setOnAction(e -> eingabeUmschalten());
        zielStand.getChildren().addAll(badge(KarriereText.zielStand(f), f.erreicht() ? "badge-erfolg" : "badge-akzent"), leiste);
        if (f.erreicht()) {
            zielStand.getChildren().add(badge(KarriereText.ZIEL_ERREICHT, "badge-erfolg"));
        }
        zielStand.getChildren().add(aendern);
    }

    private void eingabeUmschalten() {
        boolean zu = !eingabe.isVisible();
        eingabe.setVisible(zu);
        eingabe.setManaged(zu);
    }

    private static Label badge(String text, String klasse) {
        Label b = new Label(text);
        b.getStyleClass().addAll("badge", klasse);
        b.setMinWidth(Region.USE_PREF_SIZE); // Badges nie kürzen
        return b;
    }

    // ---------- Kanban

    /** Ziel und Spalten neu aus der Datenbank. */
    final void aktualisieren() {
        zielAnzeigen();
        KarriereRegeln.Stand s = service.stand(profilId);
        List<BewerbungZeile> alle = service.bewerbungen(profilId);
        spalten.getChildren().clear();
        spalte(KarriereText.status(BewerbungStatus.MERKLISTE), null, alle, BewerbungStatus.MERKLISTE);
        spalte(KarriereText.status(BewerbungStatus.BEWORBEN), null, alle, BewerbungStatus.BEWORBEN);
        spalte(KarriereText.status(BewerbungStatus.GESPRAECH), KarriereText.quoteGespraech(s.quoteGespraech()), alle, BewerbungStatus.GESPRAECH);
        spalte(KarriereText.ERGEBNIS, KarriereText.quoteZusage(s.quoteZusage()), alle, BewerbungStatus.ZUSAGE, BewerbungStatus.ABSAGE);
    }

    private void spalte(String titel, String quote, List<BewerbungZeile> alle, BewerbungStatus... stati) {
        List<BewerbungStatus> liste = List.of(stati);
        List<BewerbungZeile> treffer = alle.stream().filter(b -> liste.contains(b.status())).toList();
        Label name = new Label(titel);
        name.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(name, Priority.ALWAYS);
        Label zaehler = badge(String.valueOf(treffer.size()), "badge-gedaempft");
        if (quote != null && !quote.isEmpty()) { // Quote (z. B. „50 % der Bewerbungen“) nur als Tooltip
            Tooltip.install(zaehler, TooltipFabrik.neu(quote));
        }
        HBox kopf = new HBox(8, name, zaehler);
        kopf.setAlignment(Pos.CENTER_LEFT);
        kopf.getStyleClass().add("kanban-kopf");
        VBox spalte = new VBox(8, kopf);
        spalte.getStyleClass().add("kanban-spalte");
        spalte.setMinWidth(0);
        HBox.setHgrow(spalte, Priority.ALWAYS);
        spalte.setPrefWidth(10); // alle vier Spalten gleich breit
        VBox inhalt = new VBox(8);
        if (treffer.isEmpty()) {
            Label leer = new Label(alle.isEmpty() ? KarriereText.LEER : KarriereText.SPALTE_LEER);
            leer.setWrapText(true);
            leer.setMinHeight(Region.USE_PREF_SIZE);
            inhalt.getChildren().add(leer);
        }
        treffer.forEach(b -> inhalt.getChildren().add(karte(b)));
        ScrollPane scroll = new ScrollPane(inhalt); // jede Spalte scrollt in sich
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("kanban-scroll");
        spalte.getChildren().add(scroll);
        spalten.getChildren().add(spalte);
    }

    private Node karte(BewerbungZeile b) {
        Label name = new Label(b.firma());
        name.setWrapText(true);
        name.setMaxHeight(40); // höchstens 2 Zeilen
        name.setMinWidth(0);
        HBox.setHgrow(name, Priority.ALWAYS);
        name.setMaxWidth(Double.MAX_VALUE);
        HBox kopf = new HBox(4, name);
        kopf.setAlignment(Pos.CENTER_LEFT);
        if (KarriereRegeln.naechster(b.status()) != null) {
            Button weiter = Formularbausteine.symbolKnopf("›", KarriereText.WEITER_TIPP, Formularbausteine.SYMBOL_GRAU);
            weiter.setOnAction(e -> {
                if (verlassenErlaubt()) {
                    service.statusSetzen(b.id(), KarriereRegeln.naechster(b.status()));
                    formLeeren();
                    aktualisieren();
                }
            });
            kopf.getChildren().add(weiter);
        }
        Button bearbeiten = Formularbausteine.symbolKnopf(Symbole.BEARBEITEN, KarriereText.BEARBEITEN_TIPP, Formularbausteine.SYMBOL_GRAU);
        bearbeiten.setOnAction(e -> {
            if (verlassenErlaubt()) {
                formZeigen(b);
            }
        });
        Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, KarriereText.LOESCHEN_TIPP, Formularbausteine.SYMBOL_ROT);
        weg.setOnAction(e -> loeschen(b));
        kopf.getChildren().addAll(bearbeiten, weg);

        VBox karte = new VBox(4, kopf);
        karte.getStyleClass().add("kanban-karte");
        karte.setOnMouseClicked(e -> { // Klick auf die Karte (nicht auf einen Knopf) lädt sie ins Formular
            for (javafx.scene.Node n = (javafx.scene.Node) e.getTarget(); n != null && n != karte; n = n.getParent()) {
                if (n instanceof javafx.scene.control.ButtonBase) {
                    return;
                }
            }
            if (verlassenErlaubt()) {
                formZeigen(b);
            }
        });
        karte.setPadding(new Insets(8, 12, 8, 12));
        String badgeKlasse = switch (b.status()) {
            case MERKLISTE -> "badge-gedaempft";
            case BEWORBEN, GESPRAECH -> "badge-akzent";
            case ZUSAGE -> "badge-erfolg";
            case ABSAGE -> "badge-fehler";
        };
        FlowPane badges = new FlowPane(4, 4);
        if (b.status() == BewerbungStatus.ZUSAGE || b.status() == BewerbungStatus.ABSAGE) { // sonst steht der Status in der Spaltenüberschrift
            badges.getChildren().add(badge(KarriereText.status(b.status()), badgeKlasse));
        }
        if (b.frist() != null && b.status() == BewerbungStatus.MERKLISTE) {
            badges.getChildren().add(badge(KarriereText.FRIST + ": " + Datumsformat.datum(b.frist()), "badge-warnung"));
        }
        if (!badges.getChildren().isEmpty()) {
            karte.getChildren().add(badges);
        }
        if (b.stelle() != null) {
            Label st = new Label(b.stelle());
            st.setWrapText(true);
            karte.getChildren().add(st);
        }
        if (b.gespraechDatum() != null) {
            karte.getChildren().add(new Label(KarriereText.GESPRAECH + ": " + Datumsformat.datum(b.gespraechDatum())
                    + (b.gespraechZeit() == null ? "" : " " + Datumsformat.uhrzeit(b.gespraechZeit()))));
        }
        return karte;
    }

    private void loeschen(BewerbungZeile b) {
        if (!verlassenErlaubt() || !Formularbausteine.loeschen(KarriereText.loeschenFrage(b.firma()))) {
            return;
        }
        service.loeschen(b.id());
        formLeeren();
        aktualisieren();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, KarriereText.GELOESCHT);
    }

    // ---------- Formular

    /** Leeres Formular für eine neue Bewerbung (auch „Abbrechen“). */
    private void formLeeren() {
        formZeigen(null);
    }

    private void formZeigen(BewerbungZeile b) {
        boolean war = bereit;
        bereit = false; // beim Befüllen keine Prüfung je Feld
        bearbeiteId = b == null ? null : b.id();
        formTitel.setText(b == null ? KarriereText.NEU : KarriereText.BEARBEITEN);
        speichernKnopf.bestehend(b != null);
        firma.setText(b == null ? "" : b.firma());
        stelle.setText(b == null || b.stelle() == null ? "" : b.stelle());
        status.setValue(b == null ? BewerbungStatus.MERKLISTE : b.status());
        datumSetzen(beworbenAm, b == null ? null : b.beworbenAm());
        datumSetzen(frist, b == null ? null : b.frist());
        datumSetzen(gespraech, b == null ? null : b.gespraechDatum());
        gespraechZeit.setText(b == null || b.gespraechZeit() == null ? "" : Datumsformat.uhrzeit(b.gespraechZeit()));
        link.setText(b == null || b.link() == null ? "" : b.link());
        notiz.setText(b == null || b.notiz() == null ? "" : b.notiz());
        ausgang = formStand();
        bereit = war;
        abgleichen();
    }

    private static void datumSetzen(DatePicker feld, LocalDate datum) {
        feld.setValue(datum);
        feld.getEditor().setText(datum == null ? "" : Datumsformat.datum(datum));
    }

    /** Das Datum im Feld; null bei leer oder ungültig (ungültig meldet {@link #fehler()}). */
    private static LocalDate datum(DatePicker feld) {
        try {
            return Datumsformat.datumLesen(feld.getEditor().getText());
        } catch (IllegalArgumentException ungueltig) {
            return null;
        }
    }

    private String formStand() {
        return String.join("|", firma.getText(), stelle.getText(), String.valueOf(status.getValue()),
                beworbenAm.getEditor().getText(), frist.getEditor().getText(), gespraech.getEditor().getText(),
                gespraechZeit.getText(), link.getText(), notiz.getText());
    }

    /** Die Fehler, die das Speichern verhindern (Firma fehlt, Datum ungültig, Uhrzeit ohne Datum oder ungültig). */
    private List<Sprechblase.Ziel> fehler() {
        List<Sprechblase.Ziel> liste = new ArrayList<>();
        if (firma.getText() == null || firma.getText().isBlank()) {
            liste.add(new Sprechblase.Ziel(firma, KarriereText.FIRMA_FEHLT));
        }
        for (DatePicker d : List.of(beworbenAm, frist, gespraech)) {
            Sprechblase.Ziel ziel = FehlerKonzept.datumZiel(d);
            if (ziel != null) {
                liste.add(ziel);
            }
        }
        if (liste.stream().noneMatch(z -> z.feld() == gespraech)) {
            try {
                if (Datumsformat.uhrzeitOptional(gespraechZeit.getText()) != null && datum(gespraech) == null) {
                    liste.add(new Sprechblase.Ziel(gespraechZeit, KarriereText.UHRZEIT_OHNE_DATUM));
                }
            } catch (IllegalArgumentException ungueltig) {
                liste.add(new Sprechblase.Ziel(gespraechZeit, ungueltig.getMessage()));
            }
        }
        return liste;
    }

    private void abgleichen() {
        if (!bereit) {
            return;
        }
        List<Sprechblase.Ziel> fehler = fehler();
        FehlerKonzept.anwenden(List.of(firma, beworbenAm, frist, gespraech, gespraechZeit), fehler, speichernKnopf);
        speichernKnopf.setHinweis(fehler.isEmpty() ? null : fehler.get(0).text());
    }

    boolean hatAenderungen() {
        return !formStand().equals(ausgang);
    }

    /** Speichert die Bewerbung; false = Fehler (Blase zeigt den Grund). */
    boolean speichern() {
        if (FehlerKonzept.zeigen(fehler(), speichernKnopf)) {
            return false;
        }
        try {
            LocalTime zeit = Datumsformat.uhrzeitOptional(gespraechZeit.getText());
            service.speichern(profilId, new BewerbungZeile(bearbeiteId, firma.getText(), stelle.getText(), status.getValue(), null,
                    datum(beworbenAm), datum(frist), datum(gespraech), zeit, link.getText(), notiz.getText()));
        } catch (IllegalArgumentException zuLang) {
            FehlerKonzept.amKnopf(zuLang.getMessage(), speichernKnopf);
            return false;
        }
        formLeeren();
        aktualisieren();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, KarriereText.GESPEICHERT);
        return true;
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, this::formLeeren).weiter();
    }
}
