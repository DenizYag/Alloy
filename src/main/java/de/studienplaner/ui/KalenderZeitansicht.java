package de.studienplaner.ui;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.Sprache;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.service.AufgabenAnzeige;
import de.studienplaner.service.AufgabenAnzeige.Anzeige;
import de.studienplaner.service.AufgabenTeile;
import de.studienplaner.service.AufgabenTeile.Linie;
import de.studienplaner.service.AufgabenTeile.Platziert;
import de.studienplaner.service.AufgabenTeile.Teil;
import de.studienplaner.service.EintragZeile;
import de.studienplaner.service.KalenderNavigation;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KalenderZiehen;
import de.studienplaner.service.BlockTitel;
import de.studienplaner.service.LernplanWochenplan;
import de.studienplaner.service.VerteilerText;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.FristDringlichkeit;
import de.studienplaner.service.KalenderText;
import de.studienplaner.service.TagesLayout;
import de.studienplaner.service.TagesLayout.Block;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Tages- und Wochenansicht (eine Klasse, {@code tage} = 1 oder 7). Zwei klar getrennte Bereiche mit je einer
 * Titelleiste: "AUFGABEN & FRISTEN" (Puzzle-Teile; im Tag als Karten) und "TAGESABLAUF" (Zeitraster mit festen
 * Terminen als Blöcken und den Teilen der Aufgaben als Markern). Das Zeitraster zeigt immer volle 24 Stunden ohne
 * Scrollen: Die Stundenhöhe ergibt sich aus der verfügbaren Höhe (mindestens 18 px). Berechnet wird in
 * AufgabenTeile, AufgabenAnzeige und TagesLayout; diese Klasse zeichnet nur.
 */
class KalenderZeitansicht extends VBox {

    /** Kleinste Stundenhöhe; darunter würde das Raster scrollen. */
    static final double MIN_STUNDE = 18;
    /** Ab dieser Stundenhöhe trägt jede Stunde eine Beschriftung, darunter nur jede zweite. */
    private static final double BESCHRIFTUNG_ALLE = 22;
    private static final double BLOCK_MIN_HOEHE = 20;
    /** Mindestdauer eines Blocks im Layout bei der kleinsten Stundenhöhe (20 px = 67 Minuten bei 18 px/h). */
    static final int MINDEST_MINUTEN = (int) Math.ceil(BLOCK_MIN_HOEHE / MIN_STUNDE * 60);
    static final double STUNDEN_BREITE = 48;
    private static final double TITELLEISTE = 16;
    private static final double TEIL_ZEILE = 44;
    private static final double CHIP_ZEILE = 14;
    private static final double KARTEN_HOEHE = 44;
    private static final String AUFGABEN_STIL = "-fx-background-color: -token-hover; -fx-border-color: -tabelle-linie;"
            + " -fx-border-width: 1;";
    private static final String ABLAUF_STIL = "-fx-background-color: -token-flaeche; -fx-border-color: -tabelle-linie;"
            + " -fx-border-width: 1;";

    private final int tage;
    private final KalenderService service;
    private final Long studiengangId;
    private final Consumer<LocalDate> tagGewaehlt;
    private final Consumer<LocalDate> tagOeffnen;
    private final Consumer<Long> eintragBearbeiten;
    private final VorkommenAuswahl auswahl;
    private final KachelSymbole symbole;
    private final ScrollPane bildlauf = new ScrollPane();
    // Die Chips "+n" je Tag und die ausgeblendeten Teile: Hover auf einem Marker lässt den passenden Chip leuchten.
    private final Map<LocalDate, Label> chipsJeTag = new HashMap<>();
    private final Set<Teil> versteckteTeile = new HashSet<>();
    // Ziehen (Lauf Kalender-Bilanz): Tagesspalten der gezeigten Woche bzw. des Tages, der laufende Zug und der Rückruf, der die Verschiebung speichert.
    private final Map<LocalDate, TagesSpalte> spaltenJeTag = new java.util.LinkedHashMap<>();
    private LocalDate gezeigterTag;
    private Zug zug;
    private Verschieber verschieber;
    private final javafx.event.EventHandler<javafx.scene.input.KeyEvent> escapeFilter = event -> {
        if (zug != null && event.getCode() == javafx.scene.input.KeyCode.ESCAPE) {
            zugAbbrechen();
            event.consume();
        }
    };

    /** Speichert die Verschiebung und liefert die weichen Regeln, die sie verletzt (nur Warnung); wirft {@link IllegalArgumentException} mit dem Grund, wenn sie gesperrt ist. */
    @FunctionalInterface
    interface Verschieber {
        java.util.List<String> verschiebe(KalenderTermin termin, LocalDate datum, java.time.LocalTime beginn);
    }

    void verschiebenSetzen(Verschieber verschieber) {
        this.verschieber = verschieber;
    }

    /** Der laufende Zug: Block, Spalte, Termin, Griff (Minuten ab Blockbeginn) und Startposition der Maus. */
    private static final class Zug {
        final Node knoten;
        final TagesSpalte spalte;
        final KalenderTermin termin;
        final int griffMinuten;
        final double startX;
        final double startY;
        boolean bewegt;

        Zug(Node knoten, TagesSpalte spalte, KalenderTermin termin, int griffMinuten, double startX, double startY) {
            this.knoten = knoten;
            this.spalte = spalte;
            this.termin = termin;
            this.griffMinuten = griffMinuten;
            this.startX = startX;
            this.startY = startY;
        }
    }

    boolean zugLaeuftFuerTest() {
        return zug != null;
    }

    Map<LocalDate, TagesSpalte> spaltenFuerTest() {
        return spaltenJeTag;
    }

    private void ziehenEinrichten(Node knoten, KalenderTermin termin, TagesSpalte spalte) {
        int beginn = termin.start().getHour() * 60 + termin.start().getMinute();
        int dauer = termin.ende() == null ? 0 : (int) java.time.Duration.between(termin.start(), termin.ende()).toMinutes();
        knoten.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> {
            if (verschieber == null || e.getButton() != javafx.scene.input.MouseButton.PRIMARY || termin.ende() == null) {
                return;
            }
            javafx.geometry.Point2D punkt = spalte.sceneToLocal(e.getSceneX(), e.getSceneY());
            int griff = (int) Math.round(punkt.getY() / spalte.getHeight() * 24 * 60) - beginn;
            zug = new Zug(knoten, spalte, termin, griff, e.getSceneX(), e.getSceneY());
            if (knoten.getScene() != null) {
                knoten.getScene().addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, escapeFilter);
            }
        });
        knoten.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_DRAGGED, e -> {
            if (zug == null || zug.knoten != knoten) {
                return;
            }
            zug.bewegt = true;
            if (KalenderZiehen.grundNichtVerschiebbar(termin.art()).isEmpty()) {
                knoten.setViewOrder(-1);
                spalte.setViewOrder(-1);
                knoten.getStyleClass().remove("wochenplan-zieht");
                knoten.getStyleClass().add("wochenplan-zieht");
                knoten.setTranslateX(e.getSceneX() - zug.startX);
                knoten.setTranslateY(e.getSceneY() - zug.startY);
            }
            e.consume();
        });
        knoten.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_RELEASED, e -> {
            if (zug == null || zug.knoten != knoten) {
                return;
            }
            Zug dieser = zug;
            zugAbbrechen(); // räumt auf; die Verschiebung gilt nur, wenn der Zug nicht vorher abgebrochen wurde
            if (dieser.bewegt) {
                zielAnwenden(dieser, e.getSceneX(), e.getSceneY(), dauer);
                e.consume();
            }
        });
    }

    /** Beendet den Zug ohne Wirkung (Esc oder nach dem Loslassen): Darstellung zurück, Esc-Filter weg. */
    private void zugAbbrechen() {
        if (zug == null) {
            return;
        }
        zug.knoten.setTranslateX(0);
        zug.knoten.setTranslateY(0);
        zug.knoten.setViewOrder(0);
        zug.spalte.setViewOrder(0);
        zug.knoten.getStyleClass().remove("wochenplan-zieht");
        if (zug.knoten.getScene() != null) {
            zug.knoten.getScene().removeEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, escapeFilter);
        }
        zug = null;
    }

    /** Der Tag unter der Maus und der Beginn dort (Raster wie im Wochenplan); die Sperre sagt eine Blase am Block. */
    private void zielAnwenden(Zug z, double sceneX, double sceneY, int dauer) {
        java.util.Optional<String> nicht = KalenderZiehen.grundNichtVerschiebbar(z.termin.art());
        if (nicht.isPresent()) {
            gesperrt(z, nicht.get());
            return;
        }
        for (Map.Entry<LocalDate, TagesSpalte> eintrag : spaltenJeTag.entrySet()) {
            javafx.geometry.Bounds b = eintrag.getValue().localToScene(eintrag.getValue().getLayoutBounds());
            if (sceneX >= b.getMinX() && sceneX < b.getMaxX() && sceneY >= b.getMinY() && sceneY <= b.getMaxY()) {
                int start = LernplanWochenplan.zielStart(sceneY - b.getMinY(), b.getHeight(), z.griffMinuten, dauer);
                LocalDate datum = eintrag.getKey();
                if (datum.equals(z.termin.start().toLocalDate()) && start == z.termin.start().getHour() * 60 + z.termin.start().getMinute()) {
                    return;
                }
                try {
                    java.util.List<String> warnungen = verschieber.verschiebe(z.termin, datum, java.time.LocalTime.of(start / 60, start % 60));
                    zeigen(gezeigterTag);
                    if (!warnungen.isEmpty()) {
                        Statusband.zeigen(MeldungBox.Typ.WARNUNG, z.termin.art() == de.studienplaner.model.KalenderArt.LERNEINHEIT
                                ? VerteilerText.verschobenMitWarnung(warnungen) : VerteilerText.terminVerschobenMitWarnung(warnungen));
                    }
                } catch (IllegalArgumentException grund) {
                    gesperrt(z, grund.getMessage());
                }
                return;
            }
        }
    }

    /**
     * Ein gesperrter Zug: die Blase am Block und derselbe Grund unten im Hinweisbalken (Nachbesserung 6: jeder Sperrgrund steht unten, als Hinweis, nicht als
     * Fehler; nichts hat sich geändert).
     */
    private static void gesperrt(Zug z, String grund) {
        FehlerKonzept.amFeld(z.knoten, grund, z.knoten);
        Statusband.zeigen(MeldungBox.Typ.HINWEIS, VerteilerText.nichtVerschoben(grund));
    }

    /**
     * @param tage        1 (Tagesansicht) oder 7 (Wochenansicht)
     * @param tagGewaehlt Klick auf einen Tageskopf der Woche
     * @param tagOeffnen  Doppelklick auf einen Tageskopf der Woche
     */
    KalenderZeitansicht(int tage, KalenderService service, Long studiengangId, Consumer<LocalDate> tagGewaehlt,
                        Consumer<LocalDate> tagOeffnen, Consumer<Long> eintragBearbeiten,
                        VorkommenAuswahl auswahl, KachelSymbole symbole) {
        getStyleClass().add(Leerklick.KALENDERBEREICH);
        this.symbole = symbole;
        this.tage = tage;
        this.service = service;
        this.studiengangId = studiengangId;
        this.tagGewaehlt = tagGewaehlt;
        this.tagOeffnen = tagOeffnen;
        this.eintragBearbeiten = eintragBearbeiten;
        this.auswahl = auswahl;

        // Der Inhalt füllt die Höhe; nur wenn sie unter 24 x 18 px fällt, erscheint ein Bildlauf.
        bildlauf.setFitToWidth(true);
        bildlauf.setFitToHeight(true);
        bildlauf.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        bildlauf.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        bildlauf.setStyle("-fx-background-color: -token-flaeche; -fx-padding: 0; -fx-background-insets: 0;");
        VBox.setVgrow(bildlauf, Priority.ALWAYS);
    }

    /** Raster aus {@code tage} gleich breiten Spalten (Prozent der Breite des Containers, ohne Zeitspalte). */
    private GridPane tageGitter() {
        GridPane gitter = new GridPane();
        for (int i = 0; i < tage; i++) {
            ColumnConstraints spalte = new ColumnConstraints();
            spalte.setPercentWidth(100.0 / tage);
            spalte.setMinWidth(0);
            gitter.getColumnConstraints().add(spalte);
        }
        HBox.setHgrow(gitter, Priority.ALWAYS);
        return gitter;
    }

    /** Linke Spalte (Zeitspalte) in Kopf, Aufgabenbereich und Raster: gleich breit, damit alles fluchtet. */
    private static void zeitspalte(Region region) {
        region.setMinWidth(STUNDEN_BREITE);
        region.setPrefWidth(STUNDEN_BREITE);
        region.setMaxWidth(STUNDEN_BREITE);
    }

    /** Zeigt die Woche bzw. den Tag; {@code tag} ist der gewählte Tag. */
    void zeigen(LocalDate tag) {
        gezeigterTag = tag;
        spaltenJeTag.clear();
        auswahl.leeren();
        chipsJeTag.clear();
        versteckteTeile.clear();
        LocalDate erster = tage == 7 ? KalenderNavigation.wochenStart(tag) : tag;
        LocalDate heute = service.heute();
        List<KalenderTermin> termine = service.termineImZeitraum(studiengangId, erster, erster.plusDays(tage - 1L));
        Map<Long, EintragZeile> eintraege = service.alleEintraege(studiengangId).stream()
                .collect(Collectors.toMap(EintragZeile::id, z -> z));
        List<KalenderTermin> aufgaben = termine.stream().filter(t -> t.typ() != KalenderTyp.FESTER_TERMIN).toList();

        getChildren().clear();
        if (tage == 7) {
            Node kopf = tageskoepfe(erster, tag, heute);
            VBox.setMargin(kopf, new Insets(0, 0, 2, 0));
            getChildren().add(kopf);
        }
        Node aufgabenBereich = tage == 7 ? aufgabenBereichWoche(erster, aufgaben, eintraege)
                : aufgabenBereichTag(erster, aufgaben, eintraege);
        VBox.setMargin(aufgabenBereich, new Insets(0, 0, 6, 0));
        getChildren().add(aufgabenBereich);

        HBox raster = new HBox();
        raster.setMinHeight(24 * MIN_STUNDE);
        StundenSpalte stunden = new StundenSpalte();
        zeitspalte(stunden);
        GridPane tageRaster = tageGitter();
        tageRaster.getRowConstraints().add(new RowConstraints(0, 24 * MIN_STUNDE, Double.MAX_VALUE,
                Priority.ALWAYS, null, true));
        for (int i = 0; i < tage; i++) {
            LocalDate datum = erster.plusDays(i);
            tageRaster.add(tagesSpalte(datum, heute, termine, eintraege), i, 0);
        }
        raster.getChildren().addAll(stunden, tageRaster);
        bildlauf.setContent(raster);

        VBox ablauf = new VBox(titelleiste(Sprache.t("TAGESABLAUF", "DAILY SCHEDULE"), null, "-token-hover"), bildlauf);
        ablauf.setStyle(ABLAUF_STIL);
        VBox.setVgrow(ablauf, Priority.ALWAYS);
        getChildren().add(ablauf);
    }

    // ---------- Titelleiste ----------

    /** Titelleiste über die volle Breite eines Bereichs: 16 px hoch, 11 px fett, Großbuchstaben. */
    private static HBox titelleiste(String text, Node rechts, String hintergrund) {
        Label titel = new Label(text);
        titel.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: -token-aktiv-text;");
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox leiste = new HBox(6, titel, abstand);
        if (rechts != null) {
            leiste.getChildren().add(rechts);
        }
        leiste.setAlignment(Pos.CENTER_LEFT);
        leiste.setPadding(new Insets(0, 6, 0, 6));
        leiste.setMinHeight(TITELLEISTE);
        leiste.setPrefHeight(TITELLEISTE);
        leiste.setMaxHeight(TITELLEISTE);
        leiste.setStyle("-fx-background-color: " + hintergrund + ";");
        return leiste;
    }

    // ---------- Kopf (Woche) ----------

    private static String kopfStil(boolean heute, boolean gewaehlt, boolean hover) {
        String hintergrund = heute ? (hover ? "-gruppe-aktuell-grund" : "-gruppe-aktuell-grund") : hover ? "-token-hover" : "transparent";
        return "-fx-font-weight: bold; -fx-padding: 2 0 2 0; -fx-text-fill: " + (heute ? "-token-aktiv-text" : "-token-text-grau")
                + "; -fx-background-color: " + hintergrund + "; -fx-border-color: "
                + (gewaehlt ? "-token-akzent" : "transparent") + "; -fx-border-width: 2;";
    }

    private Node tageskoepfe(LocalDate erster, LocalDate gewaehlt, LocalDate heute) {
        GridPane gitter = tageGitter();
        for (int i = 0; i < tage; i++) {
            LocalDate datum = erster.plusDays(i);
            Label tag = new Label(datum.getDayOfWeek().getDisplayName(TextStyle.SHORT_STANDALONE, de.studienplaner.service.Sprache.locale())
                    .replace(".", "") + " " + datum.getDayOfMonth());
            tag.setMaxWidth(Double.MAX_VALUE);
            tag.setAlignment(Pos.CENTER);
            boolean istHeute = datum.equals(heute);
            boolean istGewaehlt = datum.equals(gewaehlt);
            tag.setStyle(kopfStil(istHeute, istGewaehlt, false));
            // Hover leicht hervorgehoben, gewählter Tag umrandet; Klick wählt, Doppelklick öffnet den Tag.
            tag.setOnMouseEntered(event -> tag.setStyle(kopfStil(istHeute, istGewaehlt, true)));
            tag.setOnMouseExited(event -> tag.setStyle(kopfStil(istHeute, istGewaehlt, false)));
            tag.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2) {
                    tagOeffnen.accept(datum);
                } else {
                    tagGewaehlt.accept(datum);
                }
            });
            gitter.add(tag, i, 0);
        }
        Region zeit = new Region();
        zeitspalte(zeit);
        return new HBox(zeit, gitter);
    }

    // ---------- Aufgaben & Fristen ----------

    /**
     * Woche: Titelleiste, 2 Zeilen mit Puzzle-Teilen (höchstens 2 Teile je Tag), darunter eine reservierte schmale
     * Zeile für den Chip "+n" mit Hover-Popup. Die Höhe ist immer gleich, damit das Raster nicht springt.
     */
    private Node aufgabenBereichWoche(LocalDate erster, List<KalenderTermin> aufgaben,
                                      Map<Long, EintragZeile> eintraege) {
        AufgabenTeile.Layout layout = AufgabenTeile.wochenLayout(erster, 7, aufgaben, 0, AufgabenAnzeige.LIMIT_WOCHE);
        GridPane gitter = tageGitter();
        gitter.setVgap(4);
        for (int i = 0; i < AufgabenAnzeige.LIMIT_WOCHE; i++) {
            gitter.getRowConstraints().add(new RowConstraints(TEIL_ZEILE));
        }
        gitter.getRowConstraints().add(new RowConstraints(CHIP_ZEILE));
        if (layout.teile().isEmpty()) {
            Label leer = new Label(AnsichtText.KEINE_AUFGABEN);
            leer.setStyle("-fx-font-size: 11px; -fx-font-style: italic; -fx-text-fill: -token-text-grau;");
            gitter.add(leer, 0, 0, 7, 1);
            GridPane.setHalignment(leer, javafx.geometry.HPos.CENTER);
            GridPane.setValignment(leer, VPos.CENTER);
        }
        // Zuerst die gestrichelten Linien (liegen hinter den Teilen), dann die Teile.
        for (Linie linie : layout.linien()) {
            Region strich = new Region();
            strich.setMaxHeight(1);
            strich.setMouseTransparent(true);
            String farbe = KalenderMonatsansicht.farbe(linie.art());
            boolean[] zustand = new boolean[2];
            Runnable darstellen = () -> strich.setStyle("-fx-border-color: "
                    + (zustand[0] ? "-token-akzent" : zustand[1] ? KalenderMonatsansicht.dunkler(farbe) : farbe)
                    + "; -fx-border-style: dashed; -fx-border-width: " + (zustand[0] || zustand[1] ? 2 : 1)
                    + " 0 0 0;");
            darstellen.run();
            auswahl.anmelden(VorkommenAuswahl.schluessel(linie.termin()), g -> {
                zustand[0] = g;
                darstellen.run();
            }, h -> {
                zustand[1] = h;
                darstellen.run();
            });
            GridPane.setValignment(strich, VPos.CENTER);
            gitter.add(strich, linie.spalteVon(), linie.lane(), linie.spalteBis() - linie.spalteVon() + 1, 1);
        }
        for (Platziert p : layout.teile()) {
            Node teil = teilKnoten(p.teil(), AufgabenTeil.Zeile2.MODUL_ZEIT, eintraege);
            GridPane.setMargin(teil, new Insets(0, 2, 0, 2));
            gitter.add(teil, p.spalte(), p.lane());
        }

        List<Teil> alle = AufgabenTeile.teileImZeitraum(aufgaben, erster, erster.plusDays(6));
        Map<LocalDate, List<Teil>> versteckt = AufgabenAnzeige.versteckteJeTag(alle, layout.teile());
        for (int i = 0; i < 7; i++) {
            List<Teil> dieses = versteckt.get(erster.plusDays(i));
            if (dieses == null || dieses.isEmpty()) {
                continue;
            }
            Label chip = pluschip("+" + dieses.size());
            AufgabenPopup.anbinden(chip, () -> zeilen(dieses), auswahl, eintragBearbeiten, symbole);
            chipsJeTag.put(erster.plusDays(i), chip);
            versteckteTeile.addAll(dieses);
            GridPane.setHalignment(chip, javafx.geometry.HPos.CENTER);
            gitter.add(chip, i, AufgabenAnzeige.LIMIT_WOCHE);
        }

        Region zeit = new Region();
        zeitspalte(zeit);
        HBox inhalt = new HBox(zeit, gitter);
        VBox bereich = new VBox(titelleiste(Sprache.t("AUFGABEN & FRISTEN", "TASKS & DEADLINES"), null, "-token-hover"), inhalt);
        bereich.setStyle(AUFGABEN_STIL);
        // Klick auf die leere Fläche hebt die Auswahl auf (Teile verbrauchen ihre eigenen Klicks).
        bereich.setOnMouseClicked(event -> auswahl.aufheben());
        return bereich;
    }

    /** Tag: höchstens 8 Karten (4 pro Zeile); der Rest steht im Popup des Chips "+n weitere" in der Titelleiste. */
    private Node aufgabenBereichTag(LocalDate tag, List<KalenderTermin> aufgaben, Map<Long, EintragZeile> eintraege) {
        List<Teil> teile = AufgabenTeile.teileImZeitraum(aufgaben, tag, tag);
        Anzeige anzeige = AufgabenAnzeige.begrenzen(teile, AufgabenAnzeige.LIMIT_TAG);

        GridPane karten = new GridPane();
        karten.setHgap(6);
        karten.setVgap(4);
        karten.setPadding(new Insets(4));
        for (int i = 0; i < 4; i++) {
            ColumnConstraints spalte = new ColumnConstraints();
            spalte.setPercentWidth(25);
            spalte.setMinWidth(0);
            karten.getColumnConstraints().add(spalte);
        }
        if (anzeige.sichtbar().isEmpty()) {
            Label leer = new Label(AnsichtText.KEINE_AUFGABEN);
            leer.setStyle("-fx-font-size: 11px; -fx-font-style: italic; -fx-text-fill: -token-text-grau;");
            karten.add(leer, 0, 0, 4, 1);
            GridPane.setHalignment(leer, javafx.geometry.HPos.CENTER);
            karten.getRowConstraints().add(new RowConstraints(KARTEN_HOEHE));
        }
        for (int i = 0; i < anzeige.sichtbar().size(); i++) {
            Node karte = karte(anzeige.sichtbar().get(i), eintraege);
            karten.add(karte, i % 4, i / 4);
        }

        Label weitere = null;
        if (anzeige.anzahlVersteckt() > 0) {
            weitere = pluschip("+" + anzeige.anzahlVersteckt() + Sprache.t(" weitere", " more"));
            AufgabenPopup.anbinden(weitere, () -> zeilen(anzeige.versteckt()), auswahl, eintragBearbeiten, symbole);
            chipsJeTag.put(tag, weitere);
            versteckteTeile.addAll(anzeige.versteckt());
        }
        VBox bereich = new VBox(titelleiste(Sprache.t("AUFGABEN & FRISTEN", "TASKS & DEADLINES"), weitere, "-token-hover"), karten);
        bereich.setStyle(AUFGABEN_STIL);
        bereich.setOnMouseClicked(event -> auswahl.aufheben());
        return bereich;
    }

    private static String chipStil(boolean leuchtet) {
        return "-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: " + (leuchtet ? "-token-auf-farbe" : "-token-aktiv-text")
                + "; -fx-background-color: " + (leuchtet ? "-token-akzent" : "-gruppe-aktuell-grund")
                + "; -fx-background-radius: 7; -fx-padding: 0 6 0 6; -fx-cursor: hand;";
    }

    private static Label pluschip(String text) {
        Label chip = new Label(text);
        chip.setStyle(chipStil(false));
        return chip;
    }

    /** Karten fürs Popup: Termin und Zeittext je Teil. */
    private static List<AufgabenPopup.Zeile> zeilen(List<Teil> teile) {
        return teile.stream().map(t -> new AufgabenPopup.Zeile(t.termin(), t.zeit(), t)).toList();
    }

    /** Lässt die Chips "+n" leuchten, hinter denen Teile dieses Vorkommens versteckt sind (Hover auf dem Marker). */
    private void chipsLeuchten(KalenderTermin termin, boolean an) {
        for (Teil teil : AufgabenTeile.teile(termin)) {
            Label chip = chipsJeTag.get(tage == 7 ? teil.tag() : teil.tag());
            if (chip != null && versteckteTeile.contains(teil)) {
                chip.setStyle(chipStil(an));
            }
        }
    }

    /** Ein Puzzle-Teil mit Tooltip, Auswahl, Hover und Doppelklick. */
    private Node teilKnoten(Teil teil, AufgabenTeil.Zeile2 art, Map<Long, EintragZeile> eintraege) {
        AufgabenTeil knoten = new AufgabenTeil(teil, art, teil.termin().modulName());
        BearbeitetAbzeichen.erlauben(knoten);
        if (fristVon(teil) != null && fristVon(teil).stufe() == FristDringlichkeit.Stufe.HEUTE) {
            knoten.fristHeute();
        }
        knoten.setMinHeight(TEIL_ZEILE);
        knoten.setPrefHeight(TEIL_ZEILE);
        knoten.setMaxHeight(TEIL_ZEILE);
        symboleSetzen(knoten, teil, 16);
        verdrahten(knoten, teil, eintraege, knoten::gewaehlt, knoten::hervorgehoben);
        GridPane.setValignment(knoten, VPos.CENTER);
        return knoten;
    }

    /**
     * Erledigt-Kreis ganz rechts im Teil (nicht am START) und rote Marke "überfällig" davor; die Größe des Teils
     * ändert sich dadurch nie.
     */
    private void symboleSetzen(AufgabenTeil knoten, Teil teil, double groesse) {
        knoten.symbolSetzen(symbole.fuer(teil, KalenderMonatsansicht.textFarbe(teil.termin().art()), groesse));
        if (KachelSymbole.ueberfaellig(teil, service.jetzt())) {
            knoten.ueberfaelligMarkieren(groesse - 4);
        }
    }

    /** Tooltip, Anmeldung bei der Auswahl und Klicks (einfach = wählen, doppelt = im Formular bearbeiten). */
    private void verdrahten(Node knoten, Teil teil, Map<Long, EintragZeile> eintraege,
                            Consumer<Boolean> gewaehlt, Consumer<Boolean> hervorgehoben) {
        EintragZeile eintrag = eintraege.get(teil.termin().eintragId());
        FristDringlichkeit.Frist dringend = fristVon(teil);
        Tooltip.install(knoten, TooltipFabrik.geteilt(KalenderText.tooltip(teil.termin(),
                eintrag == null ? null : eintrag.zeitplanText())
                + (dringend != null && dringend.stufe() == FristDringlichkeit.Stufe.HEUTE ? Sprache.t(" – Frist heute", " – due today") : "")
                + (dringend != null && dringend.ueberfaellig() ? Sprache.t(" – überfällig", " – overdue") : "")));
        String key = VorkommenAuswahl.schluessel(teil.termin());
        auswahl.anmelden(knoten, key, gewaehlt, hervorgehoben);
        auswahl.klick(knoten, key, () -> eintragBearbeiten.accept(teil.termin().eintragId()));
    }

    /** Die Dringlichkeit eines Teils (nie beim Start einer Aufgabe); null = keine. */
    private FristDringlichkeit.Frist fristVon(Teil teil) {
        return teil.typ() == AufgabenTeile.Typ.START ? null : FristDringlichkeit.von(teil.termin(), service.jetzt());
    }

    /** Karte der Tagesansicht: Farbstreifen links, Titel, darunter "Modul · Zeit"; Fristen mit Etikett. */
    private Node karte(Teil teil, Map<Long, EintragZeile> eintraege) {
        String farbe = KalenderMonatsansicht.farbe(teil.termin().art());
        Region streifen = new Region();
        streifen.setMinWidth(5);
        streifen.setPrefWidth(5);
        Label titel = new Label(teil.termin().titel());
        titel.setFont(Font.font(null, FontWeight.BOLD, 11));
        titel.setEllipsisString("…");
        titel.setMinWidth(0);
        titel.setMaxWidth(Double.MAX_VALUE);
        titel.setAlignment(Pos.CENTER);
        String modul = teil.termin().modulName();
        Label zeit = new Label(modul != null && !modul.isBlank() ? modul + " · " + teil.zeit() : teil.zeit());
        zeit.setStyle("-fx-font-size: 10px; -fx-text-fill: -token-text-grau;");
        zeit.setEllipsisString("…");
        zeit.setMinWidth(0);
        zeit.setMaxWidth(Double.MAX_VALUE);
        zeit.setAlignment(Pos.CENTER);
        // Inhalt horizontal und vertikal zentriert, 6 px oben und unten, 12 px links und rechts.
        // Fristen und geplante Klausuren: kleines Etikett vor der zweiten Zeile (FRIST / KLAUSUR, mit Dringlichkeit).
        FristDringlichkeit.Frist frist = fristVon(teil);
        Label pille = FristEtikett.neu();
        FristEtikett.anwenden(pille, frist);
        HBox zweiteZeile = new HBox(6, pille, zeit);
        zweiteZeile.setAlignment(Pos.CENTER);
        VBox texte = new VBox(2, titel, zweiteZeile);
        texte.setAlignment(Pos.CENTER);
        texte.setPadding(new Insets(6, 12, 6, 12));
        texte.setMouseTransparent(true);
        HBox.setHgrow(texte, Priority.ALWAYS);
        HBox karte = new HBox(streifen, texte);
        // Ganz rechts: rote Marke "überfällig" und der Erledigt-Kreis (nicht am START); die Karte bleibt gleich groß.
        karte.setAlignment(Pos.CENTER_LEFT);
        if (KachelSymbole.ueberfaellig(teil, service.jetzt())) {
            Node marke = KachelSymbole.ueberfaelligMarke(12);
            HBox.setMargin(marke, new Insets(0, 4, 0, 0));
            karte.getChildren().add(marke);
        }
        Node symbol = symbole.fuer(teil, Tokenfarbe.hex("-token-text-grau"), 16);
        if (symbol != null) {
            HBox.setMargin(symbol, new Insets(0, 8, 0, 0));
            karte.getChildren().add(symbol);
        }
        if (teil.termin().abgehakt()) {
            texte.setOpacity(AufgabenTeil.DAEMPFUNG);
            titel.getStyleClass().add("erledigt-titel");
        }
        karte.setMinHeight(KARTEN_HOEHE);
        karte.setPrefHeight(KARTEN_HOEHE);
        karte.setMaxHeight(KARTEN_HOEHE);
        karte.setMaxWidth(Double.MAX_VALUE);
        karte.setOpacity(teil.termin().erledigt() ? 0.6 : 1);

        boolean[] zustand = new boolean[2];
        Runnable darstellen = () -> {
            streifen.setStyle("-fx-background-color: " + (zustand[1] ? KalenderMonatsansicht.dunkler(farbe) : farbe) + ";");
            // Immer 2 px Rand (unausgewählt durchsichtig): Die Auswahl ändert die Größe nie.
            karte.setStyle("-fx-background-color: " + (zustand[1] ? "-token-hover"
                    : frist != null && frist.stufe() == FristDringlichkeit.Stufe.HEUTE ? FristEtikett.HEUTE_HINTERGRUND
                    : "-token-flaeche") + "; -fx-border-color: "
                    + (zustand[0] ? "-token-akzent" : "transparent") + "; -fx-border-width: 2;");
        };
        darstellen.run();
        verdrahten(karte, teil, eintraege, g -> {
            zustand[0] = g;
            darstellen.run();
        }, h -> {
            zustand[1] = h;
            darstellen.run();
        });
        return karte;
    }

    // ---------- Zeitraster ----------

    static double stundenHoehe(double hoehe) {
        return Math.max(MIN_STUNDE, hoehe / 24);
    }

    private Node tagesSpalte(LocalDate datum, LocalDate heute, List<KalenderTermin> termine,
                             Map<Long, EintragZeile> eintraege) {
        TagesSpalte spalte = new TagesSpalte();
        spaltenJeTag.put(datum, spalte);
        spalte.setStyle("-fx-background-color: " + (datum.equals(heute) ? "-token-hover" : "-token-flaeche")
                + "; -fx-border-color: -token-hover; -fx-border-width: 0 0 0 1;");
        for (int stunde = 0; stunde < 24; stunde++) {
            Pane linie = new Pane();
            linie.setStyle("-fx-background-color: -token-hover;");
            linie.setUserData(stunde);
            linie.setMouseTransparent(true);
            spalte.getChildren().add(linie);
        }
        for (Block block : TagesLayout.tagesLayout(datum, termine, MINDEST_MINUTEN)) {
            EintragZeile eintrag = eintraege.get(block.eintragId());
            String key = VorkommenAuswahl.schluessel(block.termin());
            Node knoten;
            if (block.istMarker()) {
                AufgabenTeil marker = new AufgabenTeil(block.teil(), AufgabenTeil.Zeile2.ZEIT, null);
                marker.setUserData(block);
                symboleSetzen(marker, block.teil(), 14);
                auswahl.anmelden(marker, key, marker::gewaehlt, marker::hervorgehoben);
                // Hover (nach etwa 150 ms): die Karten dieses Vorkommens neben dem Marker; ein Chip "+n" leuchtet.
                AufgabenPopup.anbindenAnMarker(marker, () -> zeilen(AufgabenTeile.teile(block.termin())), auswahl,
                        eintragBearbeiten, symbole, an -> chipsLeuchten(block.termin(), an));
                knoten = marker;
            } else {
                // Arbeit: Das Statussymbol steht ganz rechts in der Titelzeile des Blocks (nicht bei Gehalt-Jobs).
                // Woche: schmale Spalten, darum der kurze Titel (voll im Tooltip); Tag: voller Titel
                BlockKnoten feste = new BlockKnoten(block, auswahl, key,
                        symbole.fuer(block.termin(), KalenderMonatsansicht.textFarbe(block.art()), 14),
                        tage == 7 ? BlockTitel.kurz(block.art(), block.text(), null) : block.text());
                knoten = feste;
                if (block.termin().ende() != null) {
                    ziehenEinrichten(knoten, block.termin(), spalte);
                }
            }
            Tooltip.install(knoten, TooltipFabrik.geteilt(KalenderText.tooltip(block.termin(),
                    eintrag == null ? null : eintrag.zeitplanText())));
            // Einfacher Klick wählt das Vorkommen, Doppelklick lädt den Eintrag ins Formular.
            auswahl.klick(knoten, key, () -> eintragBearbeiten.accept(block.eintragId()));
            spalte.getChildren().add(knoten);
        }
        // Klick auf die leere Fläche hebt die Auswahl auf (Blöcke und Marker verbrauchen ihre eigenen Klicks).
        spalte.setOnMouseClicked(event -> auswahl.aufheben());
        return spalte;
    }

    private static double blockHoehe(Block block, double stunde) {
        return Math.max(BLOCK_MIN_HOEHE, (block.endMinute() - block.startMinute()) / 60.0 * stunde);
    }

    /** Fester Termin als Block: Titel, bei genug Höhe Uhrzeit von–bis und Ort untereinander. */
    static final class BlockKnoten extends VBox {
        private final Block block;
        private final Label zeit;
        private final Label zeitOrt;
        private final Label ort;

        BlockKnoten(Block block, VorkommenAuswahl auswahl, String key, Node symbol) {
            this(block, auswahl, key, symbol, block.text());
        }

        /** {@code titelText}: der Text der Titelzeile (in den Wochenansichten der kurze aus {@link BlockTitel}). */
        BlockKnoten(Block block, VorkommenAuswahl auswahl, String key, Node symbol, String titelText) {
            super(0);
            this.block = block;
            String farbe = KalenderMonatsansicht.textFarbe(block.art());
            Label titel = new Label(titelText);
            titel.setFont(Font.font(null, FontWeight.BOLD, 11));
            titel.setStyle("-fx-text-fill: " + farbe + ";"); // Runde 10: Inline-Stil, sonst überstimmt das Stylesheet
            titel.setEllipsisString("…");
            titel.setMinWidth(0);
            titel.setMaxWidth(Double.MAX_VALUE);
            zeit = new Label(KalenderText.blockZeit(block.termin()));
            zeit.setStyle("-fx-font-size: 10px; -fx-text-fill: " + farbe + ";");
            String ortText = block.termin().ort();
            ort = ortText == null || ortText.isBlank() ? null : new Label(ortText);
            if (ort != null) {
                ort.setStyle("-fx-font-size: 10px; -fx-text-fill: " + farbe + ";");
            }
            zeitOrt = new Label(ort == null ? KalenderText.blockZeit(block.termin())
                    : KalenderText.blockZeit(block.termin()) + " · " + ortText);
            zeitOrt.setStyle("-fx-font-size: 10px; -fx-text-fill: " + farbe + ";");
            for (Label l : new Label[] {titel, zeit, zeitOrt}) {
                l.setMinWidth(0);
                l.setMaxWidth(Double.MAX_VALUE);
                l.setEllipsisString("…");
            }
            // Titelzeile: Titel (kürzt sich mit "…") und ganz rechts das Symbol, falls es eins gibt.
            HBox titelZeile = new HBox(3, KalenderSymbole.symbol(block.art(), farbe), titel);
            titelZeile.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(titel, Priority.ALWAYS);
            if (symbol != null) {
                titelZeile.getChildren().add(symbol);
            }
            getChildren().addAll(titelZeile, zeit, zeitOrt);
            if (ort != null) {
                ort.setMinWidth(0);
                ort.setMaxWidth(Double.MAX_VALUE);
                ort.setEllipsisString("…");
                getChildren().add(ort);
            }
            // Kein Clip am Block: Die Auswahl wird außen gezeichnet. Texte werden über die Höhe gesteuert
            // (anpassen) und kürzen sich selbst mit "…".
            // Deckkraft vor dem Anmelden setzen, damit der Fokus-Effekt die ursprüngliche kennt.
            setOpacity(block.termin().ausgefallen() ? AufgabenTeil.DAEMPFUNG : block.termin().erledigt() ? 0.6 : 1);
            if (block.termin().ausgefallen()) {
                titel.getStyleClass().add("erledigt-titel"); // ausgefallen: durchgestrichen
            }
            KalenderMonatsansicht.flaecheAnmelden(auswahl, this, block.art(), key, " -fx-padding: 1 4 1 4;");
        }

        Block block() {
            return block;
        }

        /**
         * Unter 38 px nur der Titel; ab 38 px Titel und darunter "Zeit · Ort" (ohne Ort nur die Zeit);
         * ab 50 px Titel, Zeit und Ort untereinander.
         */
        void anpassen(double hoehe) {
            boolean getrennt = hoehe >= 50;
            Formularbausteine.sichtbar(zeitOrt, hoehe >= 38 && !getrennt);
            Formularbausteine.sichtbar(zeit, getrennt);
            if (ort != null) {
                Formularbausteine.sichtbar(ort, getrennt);
            }
        }
    }

    /** Spalte mit den Stundenmarken: rechtsbündig, 10 px grau, auf der Stundenlinie; bei kleiner Höhe jede zweite. */
    static final class StundenSpalte extends Pane {
        StundenSpalte() {
            for (int stunde = 0; stunde < 24; stunde++) {
                Label marke = new Label(String.format("%02d:00", stunde));
                marke.setStyle("-fx-font-size: 10px; -fx-text-fill: -token-text-grau;");
                marke.setAlignment(Pos.CENTER_RIGHT);
                marke.setUserData(stunde);
                getChildren().add(marke);
            }
        }

        @Override
        protected void layoutChildren() {
            // Wichtig: Ein Pane mit eigenem layoutChildren() ändert die Größe der Kinder nicht selbst.
            // Ohne resizeRelocate hätten die Marken die Größe 0 und wären unsichtbar.
            double stunde = stundenHoehe(getHeight());
            for (Node knoten : getChildren()) {
                int h = (Integer) knoten.getUserData();
                knoten.setVisible(stunde >= BESCHRIFTUNG_ALLE || h % 2 == 0);
                double y = h == 0 ? 0 : h * stunde - 6;
                knoten.resizeRelocate(0, y, STUNDEN_BREITE - 6, 12);
            }
        }
    }

    /** Eine Tagesspalte: ordnet Stundenlinien, Blöcke und Marker nach Minuten an (Höhe pro Stunde aus der Spaltenhöhe). */
    static final class TagesSpalte extends Pane {
        @Override
        protected void layoutChildren() {
            double breite = getWidth();
            double stunde = stundenHoehe(getHeight());
            for (Node knoten : getChildren()) {
                if (knoten.getUserData() instanceof Integer h) {
                    knoten.resizeRelocate(0, h * stunde, breite, 1);
                } else if (knoten.getUserData() instanceof Block block) {
                    positionieren(knoten, block, breite, stunde);
                } else if (knoten instanceof BlockKnoten bk) {
                    positionieren(bk, bk.block(), breite, stunde);
                }
            }
        }

        private static void positionieren(Node knoten, Block block, double breite, double stunde) {
            double teil = breite / block.spaltenAnzahl();
            double hoehe = blockHoehe(block, stunde);
            // Ein Marker um 23:59 endet bei 24:00 und wird nicht abgeschnitten.
            double y = Math.min(block.startMinute() / 60.0 * stunde, 24 * stunde - hoehe);
            if (knoten instanceof BlockKnoten bk) {
                bk.anpassen(hoehe - 1);
            } else if (knoten instanceof AufgabenTeil marker) {
                marker.zeile2Sichtbar(hoehe - 1 >= 30);
            }
            knoten.resizeRelocate(block.spalte() * teil + 1, y, teil - 2, hoehe - 1);
        }
    }
}
