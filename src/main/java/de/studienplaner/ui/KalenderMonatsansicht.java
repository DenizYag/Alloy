package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.service.AufgabenTeile.Platziert;
import de.studienplaner.service.EintragZeile;
import de.studienplaner.service.KalenderLayout;
import de.studienplaner.service.KalenderLayout.Balken;
import de.studienplaner.service.KalenderLayout.WochenLayout;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.KalenderText;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Monatsansicht: ein Raster mit 4 bis 6 Wochenzeilen (die Kopfzeile mit Titel und Auswahl steht in
 * KalenderKopf). Feste Termine sind Balken (auch über mehrere Tage, berechnet von KalenderLayout), Aufgaben
 * und Fristen sind Puzzle-Teile als kleine Chips (berechnet von AufgabenTeile). Ein Klick auf eine Kachel wählt
 * den Tag, ein Doppelklick öffnet die Tagesansicht, ein Doppelklick auf Balken oder Chip bearbeitet den Eintrag.
 */
class KalenderMonatsansicht extends VBox {

    private static final double BALKEN_HOEHE = 18;
    /** Feste Kopfzeile: 4 px Rand + Zahlenbox 22 px, danach 4 px Abstand bis zur ersten Chip-Zeile. */
    private static final double KOPF_HOEHE = 26;
    private static final double ZAHL_ABSTAND = 4;
    private static final double ZAHL_HOEHE = KOPF_HOEHE + ZAHL_ABSTAND;
    private static final double LANE_HOEHE = 19;
    private static final double WEITERE_HOEHE = 14;
    private static final String BOX_STIL = "-fx-font-size: 12px; -fx-alignment: center; -fx-min-width: 22;"
            + " -fx-pref-width: 22; -fx-max-width: 22; -fx-min-height: 22; -fx-pref-height: 22; -fx-max-height: 22;";
    private static final double WOCHE_MIN_HOEHE = ZAHL_HOEHE + KalenderLayout.MAX_LANES * LANE_HOEHE + WEITERE_HOEHE;

    private final KalenderService service;
    private final Long studiengangId;
    private final Consumer<LocalDate> tagGewaehlt;
    private final Consumer<Long> eintragBearbeiten;
    private final Consumer<LocalDate> tagOeffnen;
    private final VorkommenAuswahl auswahl;
    private final KachelSymbole symbole;
    private final VBox raster = new VBox();

    private YearMonth monat;
    private LocalDate gewaehlterTag;
    private LocalDate hoverTag;
    private LocalDate heute;
    private final Map<LocalDate, StackPane> kacheln = new HashMap<>();

    KalenderMonatsansicht(KalenderService service, Long studiengangId, Consumer<LocalDate> tagGewaehlt,
                          Consumer<Long> eintragBearbeiten, Consumer<LocalDate> tagOeffnen,
                          VorkommenAuswahl auswahl, KachelSymbole symbole) {
        getStyleClass().add(Leerklick.KALENDERBEREICH);
        this.service = service;
        this.auswahl = auswahl;
        this.symbole = symbole;
        this.studiengangId = studiengangId;
        this.tagGewaehlt = tagGewaehlt;
        this.eintragBearbeiten = eintragBearbeiten;
        this.tagOeffnen = tagOeffnen;

        ScrollPane bildlauf = new ScrollPane(raster);
        bildlauf.setFitToWidth(true);
        bildlauf.setFitToHeight(true);
        bildlauf.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        bildlauf.setStyle("-fx-background-color: transparent;");
        VBox.setVgrow(bildlauf, Priority.ALWAYS);
        getChildren().add(bildlauf);
    }

    /** Zeigt den Monat mit dem gewählten Tag und lädt die Termine neu. */
    void zeigen(YearMonth monat, LocalDate gewaehlterTag) {
        this.monat = monat;
        this.gewaehlterTag = gewaehlterTag;
        this.hoverTag = null;
        this.heute = service.heute();
        auswahl.leeren();

        LocalDate start = KalenderLayout.rasterStart(monat);
        List<KalenderTermin> termine = service.termineImZeitraum(studiengangId, start, KalenderLayout.rasterEnde(monat));
        Map<Long, EintragZeile> eintraege = service.alleEintraege(studiengangId).stream()
                .collect(Collectors.toMap(EintragZeile::id, z -> z));

        kacheln.clear();
        raster.getChildren().clear();
        raster.getChildren().add(kopfzeile());
        for (int woche = 0; woche < KalenderLayout.wochenAnzahl(monat); woche++) {
            Node zeile = wochenZeile(start.plusWeeks(woche), termine, eintraege);
            VBox.setVgrow(zeile, Priority.ALWAYS);
            raster.getChildren().add(zeile);
        }
    }

    private void tagWaehlen(LocalDate tag) {
        LocalDate alt = gewaehlterTag;
        gewaehlterTag = tag;
        kachelStylen(alt);
        kachelStylen(tag);
        tagGewaehlt.accept(tag);
    }

    private void hoverSetzen(LocalDate tag) {
        if (java.util.Objects.equals(tag, hoverTag)) {
            return;
        }
        LocalDate alt = hoverTag;
        hoverTag = tag;
        kachelStylen(alt);
        kachelStylen(tag);
    }

    // ---------- Aufbau ----------

    static GridPane siebenSpalten() {
        GridPane gitter = new GridPane();
        for (int i = 0; i < 7; i++) {
            ColumnConstraints spalte = new ColumnConstraints();
            spalte.setPercentWidth(100.0 / 7);
            gitter.getColumnConstraints().add(spalte);
        }
        return gitter;
    }

    private static Node kopfzeile() {
        GridPane kopf = siebenSpalten();
        for (int i = 0; i < 7; i++) {
            Label tag = new Label(DayOfWeek.of(i + 1).getDisplayName(TextStyle.SHORT_STANDALONE, Locale.GERMAN)
                    .replace(".", ""));
            tag.setStyle("-fx-font-weight: bold; -fx-text-fill: #555555;");
            tag.setMaxWidth(Double.MAX_VALUE);
            tag.setAlignment(Pos.CENTER);
            kopf.add(tag, i, 0);
        }
        return kopf;
    }

    /** Eine Wochenzeile: unten die sieben Kacheln, darüber eine durchsichtige Ebene mit Balken und Chips. */
    private Node wochenZeile(LocalDate montag, List<KalenderTermin> termine, Map<Long, EintragZeile> eintraege) {
        GridPane tage = siebenSpalten();
        tage.setMinHeight(WOCHE_MIN_HOEHE);
        RowConstraints zeilenHoehe = new RowConstraints();
        zeilenHoehe.setVgrow(Priority.ALWAYS);
        tage.getRowConstraints().add(zeilenHoehe);
        for (int i = 0; i < 7; i++) {
            LocalDate tag = montag.plusDays(i);
            StackPane kachel = new StackPane();
            kachel.setMaxHeight(Double.MAX_VALUE);
            Label zahl = new Label(String.valueOf(tag.getDayOfMonth()));
            StackPane.setAlignment(zahl, Pos.TOP_LEFT);
            // Feste Box 22x22, 4 px vom oberen und linken Rand: Alle Zahlen stehen gleich.
            StackPane.setMargin(zahl, new Insets(ZAHL_ABSTAND, 0, 0, ZAHL_ABSTAND));
            zahl.setStyle(zahlStil(tag));
            kachel.getChildren().add(zahl);
            // Einzelklick wählt den Tag, Doppelklick öffnet die Tagesansicht (der Tag bleibt gewählt).
            kachel.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2) {
                    tagOeffnen.accept(tag);
                } else {
                    // Die Kachel ist leere Fläche: Sie wählt den Tag und hebt die Auswahl eines Vorkommens auf.
                    auswahl.aufheben();
                    tagWaehlen(tag);
                }
            });
            kacheln.put(tag, kachel);
            kachelStylen(tag);
            tage.add(kachel, i, 0);
        }

        // Balken (feste Termine) und Chips (Teile von Aufgaben und Fristen) teilen sich die Zeilen 0 bis 2:
        // Jedes Element bekommt die oberste Zeile, die in allen seinen Spalten frei ist (KalenderLayout).
        WochenLayout balkenLayout = KalenderLayout.wochenLayout(montag, termine);

        GridPane ebene = siebenSpalten();
        ebene.setPickOnBounds(false);
        ebene.getRowConstraints().add(feste(ZAHL_HOEHE));
        for (int lane = 0; lane < KalenderLayout.MAX_LANES; lane++) {
            ebene.getRowConstraints().add(feste(LANE_HOEHE));
        }
        ebene.getRowConstraints().add(feste(WEITERE_HOEHE));
        for (Balken balken : balkenLayout.balken()) {
            // Arbeit: Das Statussymbol steht ganz rechts im Balken (nicht bei Gehalt-Jobs) und macht ihn nicht größer.
            Node symbol = symbole.fuer(balken.termin(), textFarbe(balken.art()), 14);
            ebene.add(balkenLabel(balken, ebene, montag, eintraege.get(balken.eintragId()), symbol != null),
                    balken.spalteStart(), balken.lane() + 1, balken.spalteEnde() - balken.spalteStart() + 1, 1);
            if (symbol != null) {
                GridPane.setHalignment(symbol, javafx.geometry.HPos.RIGHT);
                GridPane.setValignment(symbol, javafx.geometry.VPos.CENTER);
                GridPane.setMargin(symbol, new Insets(0, 5, 1, 0));
                ebene.add(symbol, balken.spalteEnde(), balken.lane() + 1);
            }
        }
        List<AufgabenTeil> chips = new ArrayList<>();
        java.time.LocalDateTime jetzt = service.jetzt();
        for (Platziert p : balkenLayout.teile()) {
            AufgabenTeil chip = new AufgabenTeil(p.teil(), AufgabenTeil.Zeile2.KEINE, null);
            chip.setMinHeight(BALKEN_HOEHE);
            chip.setPrefHeight(BALKEN_HOEHE);
            chip.setMaxHeight(BALKEN_HOEHE);
            GridPane.setMargin(chip, new Insets(0, 2, 1, 2));
            // Ganz rechts im Chip: der Erledigt-Kreis (nicht am START), davor die rote Marke bei "überfällig".
            chip.symbolSetzen(symbole.fuer(p.teil(), textFarbe(p.teil().termin().art()), 12));
            if (KachelSymbole.ueberfaellig(p.teil(), jetzt)) {
                chip.ueberfaelligMarkieren(10);
            }
            EintragZeile eintrag = eintraege.get(p.teil().termin().eintragId());
            Tooltip.install(chip, TooltipFabrik.geteilt(KalenderText.tooltip(p.teil().termin(),
                    eintrag == null ? null : eintrag.zeitplanText())
                    + (KachelSymbole.ueberfaellig(p.teil(), jetzt) ? " – überfällig" : "")));
            // Einfacher Klick wählt das Vorkommen (unabhängig vom gewählten Tag), Doppelklick bearbeitet.
            String key = VorkommenAuswahl.schluessel(p.teil().termin());
            auswahl.anmelden(chip, key, chip::gewaehlt, chip::hervorgehoben);
            // Einfacher Klick wählt zusätzlich den Tag des Chips (Tagesliste rechts zeigt ihn).
            LocalDate chipTag = montag.plusDays(p.spalte());
            auswahl.klick(chip, key, () -> eintragBearbeiten.accept(p.teil().termin().eintragId()),
                    event -> tagWaehlen(chipTag));
            chips.add(chip);
            ebene.add(chip, p.spalte(), p.lane() + 1);
        }
        for (int i = 0; i < 7; i++) {
            int mehr = balkenLayout.ueberlaufProTag().get(i);
            if (mehr > 0) {
                int spalte = i;
                Label weitere = new Label("+" + mehr + " weitere");
                weitere.setStyle("-fx-font-size: 10px; -fx-text-fill: #555555; -fx-cursor: hand;");
                GridPane.setMargin(weitere, new Insets(0, 0, 0, 4));
                // Hover oder Klick: Popup mit allen ausgeblendeten Einträgen dieses Tages (Balken- und Teilkarten).
                AufgabenPopup.anbinden(weitere, () -> balkenLayout.versteckt().stream()
                        .filter(v -> v.spalte() == spalte)
                        .map(v -> new AufgabenPopup.Zeile(v.termin(), v.teil() != null ? v.teil().zeit()
                                : KalenderText.blockZeit(v.termin()), v.teil()))
                        .toList(), auswahl, eintragBearbeiten, symbole);
                ebene.add(weitere, i, KalenderLayout.MAX_LANES + 1);
            }
        }

        StackPane woche = new StackPane(tage, ebene);
        // Hover wird für die ganze Wochenzeile berechnet (auch über Balken und Chips), damit er nicht flackert.
        woche.setOnMouseMoved(event -> {
            int spalte = (int) Math.max(0, Math.min(6, event.getX() / (woche.getWidth() / 7)));
            hoverSetzen(montag.plusDays(spalte));
        });
        woche.setOnMouseExited(event -> hoverSetzen(null));
        return woche;
    }

    private static RowConstraints feste(double hoehe) {
        RowConstraints zeile = new RowConstraints(hoehe);
        zeile.setMinHeight(hoehe);
        zeile.setMaxHeight(hoehe);
        return zeile;
    }

    private Label balkenLabel(Balken balken, GridPane ebene, LocalDate montag, EintragZeile eintrag,
                              boolean mitSymbol) {
        // Nur der Titel; ◀ und ▶ zeigen, dass der Eintrag in der Nachbarwoche weitergeht.
        Label label = new Label((balken.startetVorher() ? "◀ " : "") + balken.text()
                + (balken.endetNachher() ? " ▶" : ""));
        // Das Symbol der Art steht links vom Titel; bei Platzmangel kürzt sich der Text, nicht das Symbol.
        label.setGraphic(KalenderSymbole.symbol(balken.art(), textFarbe(balken.art())));
        label.setGraphicTextGap(3);
        balkenGroesse(label);
        String key = VorkommenAuswahl.schluessel(balken.termin());
        // Erledigte Klausuren (Ergebnis eingetragen) sind blasser. Vor dem Anmelden, damit der Fokus-Effekt die
        // ursprüngliche Deckkraft kennt.
        label.setOpacity(balken.termin().ausgefallen() ? AufgabenTeil.DAEMPFUNG : balken.termin().erledigt() ? 0.6 : 1);
        if (balken.termin().ausgefallen()) {
            label.getStyleClass().add("erledigt-titel"); // ausgefallen: durchgestrichen
        }
        // Mit Symbol bleibt rechts Platz frei (Text kürzt sich mit "…"), der Balken wird nicht größer.
        flaecheAnmelden(auswahl, label, balken.art(), key,
                " -fx-text-fill: " + textFarbe(balken.art()) + "; -fx-font-size: 11px; -fx-padding: 0 "
                        + (mitSymbol ? 22 : 4) + " 0 4;");
        GridPane.setMargin(label, new Insets(0, 2, 1, 2));
        label.setTooltip(TooltipFabrik.geteilt(KalenderText.tooltip(balken.termin(), eintrag == null ? null
                : eintrag.zeitplanText())));
        // Einfacher Klick wählt das Vorkommen (unabhängig vom gewählten Tag), Doppelklick bearbeitet den Eintrag.
        // Bei Balken über mehrere Tage zählt die angeklickte Spalte.
        int spalten = balken.spalteEnde() - balken.spalteStart() + 1;
        auswahl.klick(label, key, () -> eintragBearbeiten.accept(balken.eintragId()), event -> {
            int offset = (int) Math.floor(event.getX() / Math.max(1, label.getWidth() / spalten));
            tagWaehlen(montag.plusDays(balken.spalteStart() + Math.max(0, Math.min(spalten - 1, offset))));
        });
        return label;
    }

    /** Größe eines Balkens für feste Termine. */
    static void balkenGroesse(Label label) {
        label.setMaxWidth(Double.MAX_VALUE);
        label.setMinHeight(BALKEN_HOEHE);
        label.setPrefHeight(BALKEN_HOEHE);
        label.setMaxHeight(BALKEN_HOEHE);
        label.setMinWidth(0);
    }

    /** Ein dunklerer Farbton zu "#RRGGBB" (Hover). */
    static String dunkler(String hex) {
        javafx.scene.paint.Color c = javafx.scene.paint.Color.web(hex).darker();
        return String.format("#%02X%02X%02X", (int) Math.round(c.getRed() * 255), (int) Math.round(c.getGreen() * 255),
                (int) Math.round(c.getBlue() * 255));
    }

    /**
     * Meldet eine farbige Fläche (Balken, Block) beim Auswahlsystem an. Hover: dunklerer Farbton mit 1 px weißem
     * Innenrand; gewählt: 2 px Rand in #1976D2. {@code zusatz} ist der Rest des Stils (Textfarbe, Schrift, Abstand).
     */
    static void flaecheAnmelden(VorkommenAuswahl auswahl, javafx.scene.layout.Region flaeche, KalenderArt art,
                                String key, String zusatz) {
        // Balken und Blöcke sind groß genug für das ✎-Abzeichen der Kennzeichnung (Chips nicht).
        BearbeitetAbzeichen.erlauben(flaeche);
        boolean[] zustand = new boolean[2]; // [0] gewählt, [1] hervorgehoben
        Runnable darstellen = () -> {
            String fuellung = zustand[1] ? dunkler(farbe(art)) : farbe(art);
            if (zustand[0]) {
                // Auswahl: 2 px #1976D2 AUSSEN (negative border-insets) mit 1 px weißem Abstand; Füllung, Text und
                // Innenmaße bleiben unverändert, der Text bleibt lesbar.
                flaeche.setStyle("-fx-background-color: white, " + fuellung + "; -fx-background-insets: -1, 0;"
                        + " -fx-background-radius: 4, 3; -fx-border-color: #1976D2; -fx-border-width: 2;"
                        + " -fx-border-insets: -3; -fx-border-radius: 5;" + zusatz);
                return;
            }
            String rand = zustand[1] ? " -fx-border-color: white; -fx-border-width: 1; -fx-border-radius: 3;" : "";
            flaeche.setStyle("-fx-background-color: " + fuellung + "; -fx-background-radius: 3;" + rand + zusatz);
        };
        darstellen.run();
        auswahl.anmelden(flaeche, key, gewaehlt -> {
            zustand[0] = gewaehlt;
            darstellen.run();
        }, hervorgehoben -> {
            zustand[1] = hervorgehoben;
            darstellen.run();
        });
    }

    // ---------- Farben ----------

    static String farbe(KalenderArt art) {
        return switch (art) {
            case VORLESUNG -> "#1976D2";
            case UEBUNG -> "#00796B";
            case ARBEIT -> ARBEIT_FARBE;
            case SONSTIGES_TERMIN -> "#7E57C2";
            // Die Lerneinheit hat dieselbe Farbe wie das Übungsblatt (Entscheidung e), aber ein eigenes Symbol.
            case UEBUNGSBLATT, LERNEINHEIT -> "#43A047";
            // Magenta; #AD1457 hob sich nur mit 1,77 : 1 vom Indigo-Rand des bearbeiteten Eintrags ab (Test verlangt 1,8)
            case ONLINE_TEST -> "#C2185B";
            case FOLIEN -> "#7CB342";
            case HAUSARBEIT -> "#FB8C00";
            case PRAESENTATION -> "#F4511E";
            case SONSTIGE_FRIST -> "#FDD835";
            case KLAUSUR -> "#D32F2F";
        };
    }

    /**
     * Die Farbe der Art Arbeit: ein warmes Braun, das kein anderer Eintragstyp nutzt (das frühere Schiefergrau ließ die
     * Kennzeichnung untergehen). Weiße Schrift darauf hat einen Kontrast von mindestens 4,5 : 1 (siehe Test).
     */
    static final String ARBEIT_FARBE = "#8D6E63";
    /** Dunklere Variante für die Farbstreifen in Listen. */
    static final String ARBEIT_STREIFEN = "#6D4C41";

    /** Farbe des Streifens links in Listen (bei Arbeit die dunklere Variante, sonst die Kachelfarbe). */
    static String streifenFarbe(KalenderArt art) {
        return art == KalenderArt.ARBEIT ? ARBEIT_STREIFEN : farbe(art);
    }

    /**
     * Weißer Text auf dunklen Farben, dunkler Text auf den helleren (Übungsblatt, Folien, Hausarbeit, Präsentation,
     * Sonstige Frist). Mindestens 4,5 : 1 für jede Art (siehe KalenderArtVollstaendigTest).
     */
    static String textFarbe(KalenderArt art) {
        return switch (art) {
            case UEBUNGSBLATT, LERNEINHEIT, FOLIEN, HAUSARBEIT, PRAESENTATION, SONSTIGE_FRIST -> "#212121";
            default -> "white";
        };
    }

    // ---------- Kacheln ----------

    private String zahlStil(LocalDate tag) {
        boolean anderer = !YearMonth.from(tag).equals(monat);
        if (tag.equals(heute)) {
            return BOX_STIL + "-fx-background-color: #1976D2; -fx-background-radius: 11; -fx-text-fill: white;"
                    + " -fx-font-weight: bold;";
        }
        return BOX_STIL + "-fx-text-fill: " + (anderer ? "#9E9E9E" : "#212121") + ";";
    }

    /**
     * Hintergrund und Rahmen einer Kachel: heute hellblau, anderer Monat grau, Hover leicht bläulich
     * (#F5F9FF), gewählter Tag mit 2 px Rahmen in #1976D2.
     */
    private void kachelStylen(LocalDate tag) {
        StackPane kachel = tag == null ? null : kacheln.get(tag);
        if (kachel == null) {
            return;
        }
        boolean anderer = !YearMonth.from(tag).equals(monat);
        boolean hover = tag.equals(hoverTag);
        String hintergrund = tag.equals(heute) ? (hover ? "#D6EAFB" : "#E3F2FD")
                : hover ? "#F5F9FF" : anderer ? "#F5F5F5" : "white";
        boolean gewaehlt = tag.equals(gewaehlterTag);
        kachel.setStyle("-fx-background-color: " + hintergrund + "; -fx-border-color: "
                + (gewaehlt ? "#1976D2" : "#E0E0E0") + "; -fx-border-width: " + (gewaehlt ? 2 : 0.5) + ";");
    }
}
