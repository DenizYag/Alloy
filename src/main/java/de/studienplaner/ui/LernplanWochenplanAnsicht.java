package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.service.BlockTitel;
import de.studienplaner.service.KalenderText;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.LernplanText;
import de.studienplaner.service.LernplanWochenplan;
import de.studienplaner.service.MaterialPlatzierung;
import de.studienplaner.service.MaterialplanText;
import de.studienplaner.service.TagesLayout;
import de.studienplaner.service.TagesLayout.Block;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Schritt 2 "Wochenplan": der berechnete Vorschlag als Wochenansicht im Stil des Kalenders (dieselben Bausteine: Stundenspalte, Tagesspalte,
 * Blöcke mit Symbol und Zeit, gleiche Zeitachse). Lerneinheiten stehen in der Farbe der Art Lerneinheit, bestehende Termine und
 * Arbeitseinsätze als graue Blöcke (belegte Zeit, nicht änderbar), Prüfungstage sind im Kopf markiert. Rechts steht je Modul ein Balken
 * "geplant x von y h" und die Summe der Woche. Lerneinheiten lassen sich mit der Maus auf einen anderen Tag oder eine andere Uhrzeit ziehen (15-Minuten-Raster, Esc bricht ab); die Regeln des
 * Verteilers prüft der Aufrufer und meldet Verstöße nur als orange Warnung. Termine und Arbeit bleiben fest; Tooltips nennen Modul, Uhrzeit und Dauer.
 * Die Seite rechnet nichts: Einheiten und Texte kommen aus der Analyse, {@link LernplanWochenplan} und {@link LernplanText}.
 */
final class LernplanWochenplanAnsicht extends HBox {

    static final double RECHTS_BREITE = 280;
    private static final double RASTER_HOEHE = 24 * 20.0;

    private final LernplanAnalyse.Ergebnis ergebnis;
    private final Map<Long, String> namen;
    private final List<KalenderTermin> belegt;
    private final List<de.studienplaner.service.LernfreieZeit.Zeitraum> lernfrei;
    private final LocalDate heute;
    private final LocalDate erste;
    private final LocalDate letzte;
    private final VBox links = new VBox(6);
    private final VBox rechts = new VBox(8);
    private final Label titel = new Label();
    private final Button zurueck = new Button("‹");
    private final Button weiter = new Button("›");
    private LocalDate montag;

    /**
     * @param belegt   bestehende Termine und Arbeitseinsätze (nur feste Termine mit Uhrzeit)
     * @param planStart der Tag, an dem der Plan beginnt (die erste Woche ist seine Woche)
     * @param neuBerechnen "Neu berechnen" wurde geklickt
     */
    LernplanWochenplanAnsicht(LernplanAnalyse.Ergebnis ergebnis, Map<Long, String> namen, List<KalenderTermin> belegt,
                              List<de.studienplaner.service.LernfreieZeit.Zeitraum> lernfrei, LocalDate heute, LocalDate planStart, Runnable neuBerechnen) {
        super(12);
        this.ergebnis = ergebnis;
        this.namen = namen;
        this.belegt = belegt;
        this.lernfrei = lernfrei;
        this.heute = heute;
        this.erste = LernplanWochenplan.ersteWoche(planStart, heute);
        this.letzte = LernplanWochenplan.letzteWoche(erste, ergebnis.einheiten(), ergebnis.module());
        this.montag = erste;
        getStyleClass().add("wochenplan");

        HBox kopf = kopf();
        VBox.setVgrow(links, Priority.ALWAYS);
        HBox.setHgrow(links, Priority.ALWAYS);
        links.getChildren().add(kopf);
        links.setMinWidth(0);

        rechts.setMinWidth(RECHTS_BREITE);
        rechts.setPrefWidth(RECHTS_BREITE);
        rechts.setMaxWidth(RECHTS_BREITE);
        rechts.setPadding(new Insets(0, 0, 0, 4));
        getChildren().addAll(links, rechts);
        this.neuBerechnen = neuBerechnen;
        zeigeWoche();
    }

    private final Runnable neuBerechnen;
    private Runnable neuMischen;
    private Button neuMischenKnopf;
    private static final double KNOPF_BERECHNEN = 120;
    private static final double KNOPF_MISCHEN = 108;

    /** Verdrahtet "Neu mischen" (rechts neben "Neu berechnen"); ohne Aktion tut der Knopf nichts. */
    void neuMischenSetzen(Runnable neuMischen) {
        this.neuMischen = neuMischen;
    }

    Button neuMischenKnopf() { return neuMischenKnopf; }

    /** Der Montag der gezeigten Woche. */
    LocalDate montag() { return montag; }

    /** Zeigt die Woche mit diesem Montag (begrenzt auf die erste und letzte Woche des Plans). */
    void wocheOeffnen(LocalDate woche) {
        wechsle(LernplanWochenplan.montag(woche));
    }

    /** Wie nach dem Loslassen eines Blocks: meldet die Verschiebung dem Verschieber (für Tests ohne Mausereignisse). */
    java.util.List<String> verschiebeFuerTest(Einheit gezeigt, LocalDate datum, int startMinute) {
        return verschieber.verschiebe(gezeigt, datum, startMinute);
    }

    // ---------------------------------------------------------------- Ziehen (Drag and Drop mit der Maus, Esc bricht ab)

    /** Wird nach dem Loslassen gefragt: Die Einheit {@code gezeigt} soll an {@code datum} und {@code startMinute} liegen; liefert die verletzten Regeln. */
    @FunctionalInterface
    interface Verschieber {
        java.util.List<String> verschiebe(Einheit gezeigt, LocalDate datum, int startMinute);
    }

    private Verschieber verschieber;

    /** Fragt beim Loslassen, ob die Einheit dort liegen darf: der Grund, wenn nicht (der Zug wird dann blockiert). */
    @FunctionalInterface
    interface Sperre {
        java.util.Optional<String> grund(Einheit gezeigt, LocalDate datum, int startMinute);
    }

    private Sperre sperre;
    private Map<Einheit, MaterialPlatzierung.Stueck> stuecke = Map.of();
    private List<MaterialPlatzierung.Stueck> ohnePlatz = List.of();

    /** Die Material-Stücke je Einheit (Titel und Tooltip der Blöcke) und die harte Sperre des Fensters; die Woche wird neu gezeichnet. */
    void materialSetzen(Map<Einheit, MaterialPlatzierung.Stueck> stuecke, Sperre sperre) {
        materialSetzen(stuecke, sperre, List.of());
    }

    /** Wie oben; {@code ohnePlatz} sind die Stücke ohne gefundenen Platz (Zeile „kein Platz“ im Abschnitt Material). */
    void materialSetzen(Map<Einheit, MaterialPlatzierung.Stueck> stuecke, Sperre sperre, List<MaterialPlatzierung.Stueck> ohnePlatz) {
        this.stuecke = stuecke;
        this.sperre = sperre;
        this.ohnePlatz = ohnePlatz;
        zeigeWoche();
    }

    // Die Tagesspalten der gezeigten Woche (Tag -> Knoten), damit beim Loslassen der Tag unter der Maus gefunden wird.
    private final Map<LocalDate, Node> spalten = new java.util.LinkedHashMap<>();
    private Zug zug;
    private final javafx.event.EventHandler<javafx.scene.input.KeyEvent> escapeFilter = event -> {
        if (zug != null && event.getCode() == javafx.scene.input.KeyCode.ESCAPE) {
            abbrechen();
            event.consume();
        }
    };

    /** Der laufende Zug: der Block, die Einheit, der Griff (Minuten ab Blockbeginn) und die Startposition der Maus in der Szene. */
    private static final class Zug {
        final Node knoten;
        final Node spalte;
        final Einheit einheit;
        final int griffMinuten;
        final double startX;
        final double startY;
        boolean bewegt;

        Zug(Node knoten, Node spalte, Einheit einheit, int griffMinuten, double startX, double startY) {
            this.knoten = knoten;
            this.spalte = spalte;
            this.einheit = einheit;
            this.griffMinuten = griffMinuten;
            this.startX = startX;
            this.startY = startY;
        }
    }

    /** Schaltet das Ziehen ein: Der Verschieber speichert die Verschiebung und meldet, welche Regeln sie verletzt (nur Warnung). */
    void verschiebenSetzen(Verschieber verschieber) {
        this.verschieber = verschieber;
    }

    private void ziehenEinrichten(Node knoten, Einheit einheit, Node spalte) {
        knoten.setOnMousePressed(e -> {
            if (verschieber == null || e.getButton() != javafx.scene.input.MouseButton.PRIMARY) {
                return;
            }
            javafx.geometry.Point2D punkt = spalte.sceneToLocal(e.getSceneX(), e.getSceneY());
            double hoehe = ((javafx.scene.layout.Region) spalte).getHeight();
            int griff = (int) Math.round(punkt.getY() / hoehe * 24 * 60) - einheit.startMinute();
            zug = new Zug(knoten, spalte, einheit, griff, e.getSceneX(), e.getSceneY());
            // Gemessen (Render-Test): Der Block wurde nur in seiner eigenen Spalte nach vorn gestellt; die Spalten rechts daneben und der rechte Bereich
            // der Seite sind spätere Geschwister und werden darüber gemalt (beschnitten wird nichts). Darum kommen auch seine Spalte und die linke Seite nach vorn.
            knoten.setViewOrder(-1);
            spalte.setViewOrder(-1);
            links.setViewOrder(-1);
            if (knoten.getScene() != null) {
                knoten.getScene().addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, escapeFilter);
            }
            e.consume();
        });
        knoten.setOnMouseDragged(e -> {
            if (zug != null && zug.knoten == knoten) {
                zug.bewegt = true;
                knoten.getStyleClass().remove("wochenplan-zieht");
                knoten.getStyleClass().add("wochenplan-zieht");
                knoten.setTranslateX(e.getSceneX() - zug.startX);
                knoten.setTranslateY(e.getSceneY() - zug.startY);
                e.consume();
            }
        });
        knoten.setOnMouseReleased(e -> {
            if (zug == null || zug.knoten != knoten) {
                return;
            }
            Zug dieser = zug;
            abbrechen(); // räumt Zustand und Darstellung auf; die Verschiebung unten gilt nur, wenn der Zug nicht vorher abgebrochen wurde
            if (dieser.bewegt) {
                zielAnwenden(dieser, e.getSceneX(), e.getSceneY());
            }
            e.consume();
        });
    }

    /** Beendet den Zug ohne Wirkung (Esc, oder nach dem Loslassen): Darstellung zurück, Esc-Filter weg. */
    private void abbrechen() {
        if (zug == null) {
            return;
        }
        Node knoten = zug.knoten;
        knoten.setTranslateX(0);
        knoten.setTranslateY(0);
        knoten.setViewOrder(0);
        zug.spalte.setViewOrder(0);
        links.setViewOrder(0);
        knoten.getStyleClass().remove("wochenplan-zieht");
        if (knoten.getScene() != null) {
            knoten.getScene().removeEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, escapeFilter);
        }
        zug = null;
    }

    /** Der Tag unter der Maus und die Uhrzeit dort; liegt die Maus über keiner Tagesspalte, passiert nichts. */
    private void zielAnwenden(Zug z, double sceneX, double sceneY) {
        for (Map.Entry<LocalDate, Node> eintrag : spalten.entrySet()) {
            javafx.geometry.Bounds b = eintrag.getValue().localToScene(eintrag.getValue().getLayoutBounds());
            if (sceneX >= b.getMinX() && sceneX < b.getMaxX() && sceneY >= b.getMinY() && sceneY <= b.getMaxY()) {
                int start = LernplanWochenplan.zielStart(sceneY - b.getMinY(), b.getHeight(), z.griffMinuten, z.einheit.dauerMinuten());
                if (!eintrag.getKey().equals(z.einheit.datum()) || start != z.einheit.startMinute()) {
                    // Material-Einheiten: außerhalb ihres Fensters (Freigabe, Abgabe, Prüfung) geht es nicht; der Block ist schon zurückgesprungen, die Blase sagt warum.
                    java.util.Optional<String> grund = sperre == null ? java.util.Optional.empty() : sperre.grund(z.einheit, eintrag.getKey(), start);
                    if (grund.isPresent()) {
                        FehlerKonzept.amFeld(z.knoten, grund.get(), z.knoten);
                        return;
                    }
                    verschieber.verschiebe(z.einheit, eintrag.getKey(), start);
                }
                return;
            }
        }
    }

    // ---------------------------------------------------------------- Kopf

    private HBox kopf() {
        Button heuteKnopf = new Button(LernplanText.WOCHE_HEUTE);
        heuteKnopf.setOnAction(event -> wechsle(LernplanWochenplan.montag(heute.isBefore(erste) ? erste : heute)));
        zurueck.setTooltip(TooltipFabrik.geteilt(LernplanText.WOCHE_ZURUECK));
        weiter.setTooltip(TooltipFabrik.geteilt(LernplanText.WOCHE_VOR));
        zurueck.setOnAction(event -> wechsle(montag.minusWeeks(1)));
        weiter.setOnAction(event -> wechsle(montag.plusWeeks(1)));
        titel.getStyleClass().add("wochenplan-titel");
        HBox box = new HBox(6, heuteKnopf, zurueck, weiter, titel);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private void wechsle(LocalDate neu) {
        LocalDate begrenzt = neu.isBefore(erste) ? erste : neu.isAfter(letzte) ? letzte : neu;
        if (!begrenzt.equals(montag)) {
            montag = begrenzt;
            zeigeWoche();
        }
    }

    // ---------------------------------------------------------------- Woche

    private void zeigeWoche() {
        titel.setText(LernplanWochenplan.titel(montag));
        zurueck.setDisable(!montag.isAfter(erste));
        weiter.setDisable(!montag.isBefore(letzte));
        zug = null;
        spalten.clear();
        // alles unter dem Kopf neu aufbauen
        while (links.getChildren().size() > 1) {
            links.getChildren().remove(links.getChildren().size() - 1);
        }
        links.getChildren().addAll(tagesKoepfe(), raster());
        rechtsAufbauen();
    }

    private static void zeitspalte(Region region) {
        region.setMinWidth(KalenderZeitansicht.STUNDEN_BREITE);
        region.setPrefWidth(KalenderZeitansicht.STUNDEN_BREITE);
        region.setMaxWidth(KalenderZeitansicht.STUNDEN_BREITE);
    }

    private static GridPane tageGitter() {
        GridPane gitter = new GridPane();
        for (int i = 0; i < 7; i++) {
            ColumnConstraints spalte = new ColumnConstraints();
            spalte.setPercentWidth(100.0 / 7);
            spalte.setMinWidth(0);
            gitter.getColumnConstraints().add(spalte);
        }
        HBox.setHgrow(gitter, Priority.ALWAYS);
        return gitter;
    }

    /** Mo 9 ... So 15; heute hervorgehoben, Prüfungstage mit "Prüfung <Modul>". */
    private Node tagesKoepfe() {
        GridPane gitter = tageGitter();
        for (int i = 0; i < 7; i++) {
            LocalDate tag = montag.plusDays(i);
            Label name = new Label(tag.getDayOfWeek().getDisplayName(TextStyle.SHORT_STANDALONE, Locale.GERMAN).replace(".", "") + " "
                    + tag.getDayOfMonth());
            name.getStyleClass().add("wochenplan-kopf");
            if (tag.equals(heute)) {
                name.getStyleClass().add("wochenplan-kopf-heute");
            }
            name.setMaxWidth(Double.MAX_VALUE);
            name.setAlignment(Pos.CENTER);
            VBox zelle = new VBox(2, name);
            for (ModulErgebnis m : ergebnis.module()) {
                if (tag.equals(m.pruefung())) {
                    Label pruefung = new Label(LernplanText.pruefungKopf(namen.getOrDefault(m.id(), m.name())));
                    pruefung.getStyleClass().add("wochenplan-pruefung");
                    pruefung.setMaxWidth(Double.MAX_VALUE);
                    pruefung.setAlignment(Pos.CENTER);
                    pruefung.setTooltip(TooltipFabrik.geteilt(m.name()));
                    zelle.getChildren().add(pruefung);
                }
            }
            gitter.add(zelle, i, 0);
        }
        Region zeit = new Region();
        zeitspalte(zeit);
        return new HBox(zeit, gitter);
    }

    private Node raster() {
        KalenderZeitansicht.StundenSpalte stunden = new KalenderZeitansicht.StundenSpalte();
        zeitspalte(stunden);
        GridPane tage = tageGitter();
        tage.getRowConstraints().add(new RowConstraints(0, RASTER_HOEHE, Double.MAX_VALUE, Priority.ALWAYS, null, true));
        for (int i = 0; i < 7; i++) {
            tage.add(tagesSpalte(montag.plusDays(i)), i, 0);
        }
        HBox raster = new HBox(stunden, tage);
        raster.setMinHeight(24 * KalenderZeitansicht.MIN_STUNDE);
        raster.setPrefHeight(RASTER_HOEHE);
        raster.getStyleClass().add("wochenplan-raster");
        return raster;
    }

    /** Die Termine eines Tages: bestehende (grau) und die Lerneinheiten des Vorschlags (mit negativer Nummer, damit sie nie mit einem Eintrag verwechselt werden). */
    private Node tagesSpalte(LocalDate tag) {
        KalenderZeitansicht.TagesSpalte spalte = new KalenderZeitansicht.TagesSpalte();
        spalte.getStyleClass().add("wochenplan-tag");
        if (tag.equals(heute)) {
            spalte.getStyleClass().add("wochenplan-tag-heute");
        }
        if (ergebnis.module().stream().anyMatch(m -> tag.equals(m.pruefung()))) {
            spalte.getStyleClass().add("wochenplan-tag-pruefung");
        }
        for (int stunde = 0; stunde < 24; stunde++) {
            Region linie = new Region();
            linie.getStyleClass().add("wochenplan-linie");
            linie.setUserData(stunde);
            linie.setMouseTransparent(true);
            spalte.getChildren().add(linie);
        }
        List<KalenderTermin> termine = new ArrayList<>();
        for (KalenderTermin t : belegt) {
            if (!t.start().toLocalDate().isAfter(tag) && !t.ende().toLocalDate().isBefore(tag)) {
                termine.add(t);
            }
        }
        if (de.studienplaner.service.LernfreieZeit.enthaelt(lernfrei, tag)) {
            termine.add(new KalenderTermin(-1000L, LernplanText.LERNFREI_BELEGT, KalenderArt.SONSTIGES_TERMIN,
                    KalenderArt.SONSTIGES_TERMIN.getAnzeigename(), KalenderArt.SONSTIGES_TERMIN.getTyp(), LernplanText.LERNFREI_BELEGT, null,
                    LocalDateTime.of(tag, java.time.LocalTime.MIN), LocalDateTime.of(tag, java.time.LocalTime.of(23, 59)), false, -1000L, ""));
        }
        Map<Long, Einheit> bekannt = new java.util.HashMap<>();
        for (Einheit e : LernplanWochenplan.einheitenAm(ergebnis.einheiten(), tag)) {
            long nummer = -(bekannt.size() + 1L);
            bekannt.put(nummer, e);
            String name = namen.getOrDefault(e.modulId(), "");
            // Eine Einheit eines Material-Stücks trägt den Titel des Stücks ("Blatt 3"), damit man sie erkennt; die anderen den Namen des Moduls.
            MaterialPlatzierung.Stueck stueck = stuecke.get(e);
            String titel = stueck == null ? name : stueck.titel();
            termine.add(new KalenderTermin(nummer, titel, KalenderArt.LERNEINHEIT, KalenderArt.LERNEINHEIT.getAnzeigename(),
                    KalenderArt.LERNEINHEIT.getTyp(), name, null, LocalDateTime.of(tag, e.beginn()), LocalDateTime.of(tag, e.ende()), false,
                    nummer, ""));
        }
        VorkommenAuswahl ohneAuswahl = new VorkommenAuswahl();
        for (Block block : TagesLayout.tagesLayout(tag, termine, KalenderZeitansicht.MINDEST_MINUTEN)) {
            Einheit einheit = block.eintragId() != null ? bekannt.get(block.eintragId()) : null;
            Node knoten;
            if (einheit != null) {
                MaterialPlatzierung.Stueck stueck = stuecke.get(einheit);
                // schmale Spalte: "LE <Kürzel>", "B3" (BlockTitel); der volle Titel steht im Tooltip
                String voll = stueck == null ? LernplanText.NAME_VORSATZ + " " + block.text() : stueck.titel();
                KalenderZeitansicht.BlockKnoten lern = new KalenderZeitansicht.BlockKnoten(block, ohneAuswahl,
                        VorkommenAuswahl.schluessel(block.termin()), null, BlockTitel.kurz(voll, namen.getOrDefault(einheit.modulId(), "")));
                Tooltips.setzen(lern, stueck == null
                        ? voll + " · " + LernplanText.einheitTooltip(modulName(einheit.modulId()), KalenderText.blockZeit(block.termin()), einheit.dauerMinuten())
                        : MaterialplanText.einheitTooltip(stueck, modulName(einheit.modulId()), KalenderText.blockZeit(block.termin()), einheit.dauerMinuten()));
                knoten = lern;
            } else {
                Label grau = new Label(block.text());
                grau.getStyleClass().add("wochenplan-belegt");
                grau.setUserData(block);
                grau.setMinWidth(0);
                grau.setMaxWidth(Double.MAX_VALUE);
                grau.setAlignment(Pos.TOP_LEFT);
                Tooltips.setzen(grau, block.text() + " · " + KalenderText.blockZeit(block.termin()) + ". " + LernplanText.BELEGT_TIPP);
                knoten = grau;
            }
            spalte.getChildren().add(knoten);
            if (einheit != null) {
                ziehenEinrichten(knoten, einheit, spalte);
            }
        }
        spalten.put(tag, spalte);
        return spalte;
    }

    private String modulName(long id) {
        return ergebnis.module().stream().filter(m -> m.id() == id).map(ModulErgebnis::name).findFirst().orElse(namen.getOrDefault(id, ""));
    }

    // ---------------------------------------------------------------- rechts

    private void rechtsAufbauen() {
        rechts.getChildren().clear();
        rechts.getChildren().add(Formularbausteine.ueberschrift(LernplanText.RECHTS_TITEL));
        rechts.getChildren().add(TrackerRechts.hinweis(LernplanText.RECHTS_ERKLAERUNG));
        for (ModulErgebnis m : ergebnis.module()) {
            if (m.zielMin() <= 0) {
                continue;
            }
            int prozent = (int) Math.min(100, Math.round(m.gesamtMin() * 100.0 / m.zielMin()));
            rechts.getChildren().add(TrackerRechts.zeile(namen.getOrDefault(m.id(), m.name()),
                    LernplanText.stundenVon((int) m.gesamtMin(), (int) m.zielMin()), m.name()));
            rechts.getChildren().add(TrackerRechts.balken(prozent));
        }
        Node material = materialAbschnitt();
        if (material != null) {
            rechts.getChildren().add(material);
        }
        Region abstand = new Region();
        VBox.setVgrow(abstand, Priority.ALWAYS);
        int minuten = LernplanWochenplan.minutenInWoche(ergebnis.einheiten(), montag);
        Label woche = new Label(minuten == 0 ? LernplanText.KEINE_EINHEITEN
                : LernplanText.inDieserWoche(LernplanWochenplan.stundenText(minuten)));
        woche.getStyleClass().add("wochenplan-summe");
        woche.setWrapText(true);
        woche.setMinHeight(Region.USE_PREF_SIZE);
        Button neu = new Button(LernplanText.NEU_BERECHNEN);
        neu.setTooltip(TooltipFabrik.geteilt(LernplanText.NEU_BERECHNEN_TIPP));
        neu.setOnAction(event -> neuBerechnen.run());
        // feste Breiten: Nichts springt, wenn sich Texte ändern
        neu.setMinWidth(KNOPF_BERECHNEN);
        neu.setPrefWidth(KNOPF_BERECHNEN);
        neu.setMaxWidth(KNOPF_BERECHNEN);
        neuMischenKnopf = new Button(LernplanText.NEU_MISCHEN);
        neuMischenKnopf.setTooltip(TooltipFabrik.geteilt(LernplanText.NEU_MISCHEN_TIPP));
        neuMischenKnopf.setOnAction(event -> {
            if (neuMischen != null) {
                neuMischen.run();
            }
        });
        // Beim Darüberfahren steht "Gefällt dir nicht?" statt "Neu mischen"; die Breite bleibt fest (der breitere der beiden Texte).
        neuMischenKnopf.hoverProperty().addListener((o, alt, jetzt) -> neuMischenKnopf.setText(jetzt ? LernplanText.NEU_MISCHEN_HOVER : LernplanText.NEU_MISCHEN));
        double mischenBreite = Math.max(KNOPF_MISCHEN, Math.ceil(Math.max(new javafx.scene.text.Text(LernplanText.NEU_MISCHEN_HOVER).getLayoutBounds().getWidth(),
                new javafx.scene.text.Text(LernplanText.NEU_MISCHEN).getLayoutBounds().getWidth())) + 40);
        neuMischenKnopf.setMinWidth(mischenBreite);
        neuMischenKnopf.setPrefWidth(mischenBreite);
        neuMischenKnopf.setMaxWidth(mischenBreite);
        HBox knoepfe = new HBox(8, neu, neuMischenKnopf);
        rechts.getChildren().addAll(abstand, woche, knoepfe);
    }

    /** Höhe einer Zeile der Materialliste (CSS: lern-material-zeile); die Liste zeigt höchstens {@link MaterialplanText#MATERIAL_ZEILEN} Zeilen, dann scrollt sie. */
    static final double MATERIAL_ZEILE_HOEHE = 38;

    /**
     * Der Abschnitt "Material": eine Zeile je Stück (Titel, geplanter Termin, Abgabe); ein Klick springt in die Woche des Termins. Ein Stück ohne Platz steht mit
     * "kein Platz" da. Hat die gezeigte Woche kein Material, nennt ein Hinweis die Woche, ab der es welches gibt. Null, wenn der Plan kein Material hat.
     */
    private Node materialAbschnitt() {
        if (stuecke.isEmpty() && ohnePlatz.isEmpty()) {
            return null;
        }
        List<Map.Entry<Einheit, MaterialPlatzierung.Stueck>> geordnet = stuecke.entrySet().stream()
                .sorted(java.util.Comparator.comparing((Map.Entry<Einheit, MaterialPlatzierung.Stueck> e) -> e.getKey().datum()).thenComparingInt(e -> e.getKey().startMinute())).toList();
        VBox liste = new VBox();
        liste.getStyleClass().add("lern-material-inhalt");
        int zeilen = 0;
        // chronologisch; ein Stück ohne Platz steht an seiner Stelle (LernplanWochenplan.materialZeilen)
        for (LernplanWochenplan.MaterialZeile z : LernplanWochenplan.materialZeilen(stuecke, ohnePlatz)) {
            if (z.einheit() == null) {
                Label zeile = new Label(MaterialplanText.materialOhnePlatz(z.stueck().titel()));
                zeile.getStyleClass().addAll("lern-material-zeile", "lern-material-ohne");
                zeile.setMaxWidth(Double.MAX_VALUE);
                liste.getChildren().add(zeile);
            } else {
                Button zeile = new Button(MaterialplanText.materialZeile(z.stueck(), z.einheit().datum(), z.einheit().beginn()));
                zeile.getStyleClass().add("lern-material-zeile");
                zeile.setWrapText(true);
                zeile.setMaxWidth(Double.MAX_VALUE);
                LocalDate tag = z.einheit().datum();
                zeile.setOnAction(event -> wechsle(LernplanWochenplan.montag(tag)));
                liste.getChildren().add(zeile);
            }
            zeilen++;
        }
        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(liste);
        scroll.getStyleClass().add("lern-material-liste");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefViewportHeight(Math.min(zeilen, MaterialplanText.MATERIAL_ZEILEN) * MATERIAL_ZEILE_HOEHE);
        scroll.setMinViewportHeight(scroll.getPrefViewportHeight());
        scroll.setMaxHeight(scroll.getPrefViewportHeight() + 4);
        VBox abschnitt = new VBox(4, Formularbausteine.ueberschrift(MaterialplanText.MATERIAL_TITEL));
        LocalDate sonntag = montag.plusDays(6);
        boolean inWoche = geordnet.stream().anyMatch(e -> !e.getKey().datum().isBefore(montag) && !e.getKey().datum().isAfter(sonntag));
        if (!inWoche) {
            geordnet.stream().map(e -> e.getKey().datum()).filter(d -> d.isAfter(sonntag)).min(LocalDate::compareTo)
                    .ifPresent(d -> abschnitt.getChildren().add(TrackerRechts.hinweis(MaterialplanText.materialAbKw(d.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR)))));
        }
        abschnitt.getChildren().add(scroll);
        return abschnitt;
    }

    // ---------------------------------------------------------------- für Tests

    Map<LocalDate, Node> spaltenFuerTest() { return spalten; }
    boolean zugLaeuftFuerTest() { return zug != null; }
    LocalDate montagFuerTest() { return montag; }
    LocalDate ersteFuerTest() { return erste; }
    LocalDate letzteFuerTest() { return letzte; }
    Button zurueckFuerTest() { return zurueck; }
    Button weiterFuerTest() { return weiter; }
    Label titelFuerTest() { return titel; }
    VBox rechtsFuerTest() { return rechts; }
    List<Node> materialZeilenFuerTest() {
        List<Node> zeilen = new ArrayList<>();
        rechts.lookupAll(".lern-material-zeile").forEach(zeilen::add);
        return zeilen;
    }
    VBox linksFuerTest() { return links; }

    /** Kleine Hilfe: Tooltip über die Fabrik an einem Knoten (kein Label-Tooltip, Blöcke sind keine Titel). */
    private static final class Tooltips {
        static void setzen(Node knoten, String text) {
            javafx.scene.control.Tooltip.install(knoten, TooltipFabrik.geteilt(text));
        }
    }
}
