package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.FristDringlichkeit;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.KalenderText;
import de.studienplaner.service.LernplanText;
import de.studienplaner.service.TagesZeilen;
import de.studienplaner.service.TagesZeilen.TagesZeile;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Info-Box "Heute" im Menü (Kartenoptik): Was ist an einem Tag im Kalender geplant (feste Termine, Aufgaben und
 * Fristen, Klausuren)? Mit ‹ und › blättert man einen Tag zurück oder vor, "Heute" springt zurück; beim Öffnen steht
 * immer heute. Fristen und Klausuren tragen Etiketten (FRIST, KLAUSUR) mit Dringlichkeit (HEUTE rot); ein eigenes
 * Warnband "Heute fällig" gibt es nicht mehr, das Etikett sagt es schon. Ein einfacher Klick wählt eine Zeile (hellblau wie in
 * den Kalenderlisten; ein Klick auf eine andere Zeile oder ins Leere wechselt bzw. hebt die Auswahl auf), ein Doppelklick
 * öffnet den Eintrag im Kalender. Die Daten liefert der KalenderService (keine neue Datenquelle), die Box zeigt nur an.
 * <p>
 * Die Box ist als eigene Klasse gebaut, damit hier später weitere Hinweise Platz finden (Lernplaner, Honorarrechnungen,
 * Bewerbungen); jetzt zeigt sie nur den Tag.
 */
class TagesBox extends VBox {

    static final double BREITE = 380;
    /** Runde 13c: so hoch ist die Liste mindestens: ein Gruppenkopf und vier Einträge (je 56 px), auch wenn darunter „Dieses Semester“ steht. */
    static final double LISTE_MIN = 256;
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final KalenderService service;
    private final Long studiengangId;
    /** Runde 13c: der Tag („HEUTE · DO 26.11.2026“) steht in der Titelzeile statt in einer eigenen Kopfzeile (Platz für „Dieses Semester“). */
    private final Label kopf = new Label();
    private final VBox eintraege = new VBox(0);
    private LocalDate heute; // P3: bei jedem Anzeigen neu aus der Uhr (über Mitternacht)
    private final KachelSymbole symbole;
    private final Consumer<KalenderTermin> eintragOeffnen;
    private LocalDate tag;
    // Schlüssel der gewählten Zeile (HeuteAuswahl.schluessel); null = keine. Überlebt das Neuzeichnen der Zeilen.
    private String gewaehlt;
    // Die gezeigten Zeilen (in der Reihenfolge der Knoten in "eintraege"), damit einzelne neu gezeichnet werden können.
    private final List<TagesZeile> angezeigt = new ArrayList<>();
    private final List<Node> zeilenKnoten = new ArrayList<>();

    /**
     * @param imKalenderOeffnen öffnet den Kalender in der Tagesansicht auf dem angezeigten Tag
     * @param eintragOeffnen    Doppelklick auf eine Zeile: öffnet den Kalender im Monat des Eintrags, der Eintrag ist im
     *                          Bearbeiten-Modus (bei Klausuren das Versuch-Formular)
     * @param symbole           die Symbole (Erledigt-Kreis); nach einem Klick lädt die Box neu
     */
    TagesBox(KalenderService service, Long studiengangId, Consumer<LocalDate> imKalenderOeffnen,
             Consumer<KalenderTermin> eintragOeffnen, KachelSymbole symbole) {
        this(service, studiengangId, imKalenderOeffnen, eintragOeffnen, symbole, Quellen.KEINE);
    }

    /**
     * P5: Was die Karte im Menü zusätzlich zeigt, schon beim Aufbau (die Karte rechnet dann EINMAL); null = dieser Teil fehlt.
     *
     * @param ueberfaellig     der Abschnitt "Überfällig"; der Knopf "Überfälliges nachholen" zählt dieselbe Liste (kein zweites Rechnen)
     * @param nachholenOeffnen öffnet die Vorschau "Überfälliges nachholen" (nur mit {@code ueberfaellig})
     */
    record Quellen(java.util.function.Supplier<List<de.studienplaner.service.ProduktivService.ToDoZeile>> todos, Consumer<Long> todoErledigt,
                   java.util.function.Supplier<List<TagesZeile>> ueberfaellig, Runnable nachholenOeffnen) {
        static final Quellen KEINE = new Quellen(null, null, null, null);
    }

    TagesBox(KalenderService service, Long studiengangId, Consumer<LocalDate> imKalenderOeffnen,
             Consumer<KalenderTermin> eintragOeffnen, KachelSymbole symbole, Quellen quellen) {
        super(4);
        this.service = service;
        this.studiengangId = studiengangId;
        this.heute = service.heute();
        // ohne Quelle kein Abschnitt "Überfällig" (StudienplanerFx setzt sie)
        this.ueberfaelligQuelle = quellen.ueberfaellig() != null ? quellen.ueberfaellig() : () -> List.of();
        if (quellen.todos() != null) {
            this.todoQuelle = quellen.todos();
            this.todoErledigt = quellen.todoErledigt();
        }
        this.symbole = symbole;
        this.eintragOeffnen = eintragOeffnen;
        this.symbole.nachAenderung(this::anzeigen);
        this.symbole.beiErledigt(this::erledigtErsetzen);
        this.tag = heute;
        getStyleClass().addAll("karte", Leerklick.INHALTSFELD);
        setPadding(new Insets(12)); // Runde 13c: 12 statt 18, damit unter „Heute“ die Box „Dieses Semester“ Platz hat
        setMinWidth(BREITE);
        setPrefWidth(BREITE);
        setMaxWidth(BREITE);

        // Ein anderer Tag hat andere Zeilen: Die Auswahl endet.
        Button zurueck = flach("‹");
        zurueck.setTooltip(TooltipFabrik.geteilt(Sprache.t("Vorheriger Tag", "Previous day")));
        zurueck.setOnAction(event -> {
            tag = tag.minusDays(1);
            gewaehlt = null;
            anzeigen();
        });
        Button vor = flach("›");
        vor.setTooltip(TooltipFabrik.geteilt(Sprache.t("Nächster Tag", "Next day")));
        vor.setOnAction(event -> {
            tag = tag.plusDays(1);
            gewaehlt = null;
            anzeigen();
        });
        Button heuteKnopf = flach(Sprache.t("Heute", "Today"));
        heuteKnopf.setOnAction(event -> {
            tag = service.heute();
            gewaehlt = null;
            anzeigen();
        });
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        kopf.getStyleClass().add("abschnittskopf-text");
        kopf.setMinWidth(Region.USE_PREF_SIZE);
        HBox titelZeile = new HBox(2, ueberschrift(Sprache.t("Heute", "Today")), kopf, abstand, zurueck, heuteKnopf, vor);
        HBox.setMargin(kopf, new Insets(0, 0, 0, 8));
        titelZeile.setAlignment(Pos.CENTER_LEFT);

        ScrollPane bildlauf = new ScrollPane(eintraege);
        bildlauf.setFitToWidth(true);
        bildlauf.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        bildlauf.getStyleClass().add("tagesbox-bildlauf"); // P6: Farben nur in der CSS
        VBox.setVgrow(bildlauf, Priority.ALWAYS);
        bildlauf.setMinHeight(LISTE_MIN);

        Button oeffnen = flach(Sprache.t("Im Kalender öffnen ›", "Open in calendar ›"));
        oeffnen.getStyleClass().add("tagesbox-oeffnen");
        oeffnen.setOnAction(event -> imKalenderOeffnen.accept(tag));
        Region platz = new Region(); // schiebt "Im Kalender öffnen" nach rechts; links steht "Überfälliges nachholen"
        HBox.setHgrow(platz, Priority.ALWAYS);
        unten = new HBox(8, platz, oeffnen);
        unten.setAlignment(Pos.CENTER_LEFT);
        unten.getStyleClass().add("tagesbox-fuss"); // Runde 15: Luft über „Überfälliges nachholen“ (nur CSS)
        if (quellen.ueberfaellig() != null && quellen.nachholenOeffnen() != null) {
            nachholenKnopfAnlegen(quellen.nachholenOeffnen()); // sichtbar je nach der Liste, die anzeigen() holt
        }
        getChildren().addAll(titelZeile, bildlauf, unten);
        // Klick ins Leere: außerhalb der Box über die zentrale Leerklick-Regel, innerhalb über diesen Filter
        // (die Box zählt sonst als Inhaltsfeld). Zeilen und Knöpfe zählen nie als leer.
        getProperties().put(Leerklick.AKTION, (Runnable) this::auswahlAufheben);
        addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (!(event.getTarget() instanceof Node ziel) || !aufZeileOderKnopf(ziel)) {
                auswahlAufheben();
            }
        });
        anzeigen();
        Fortschrittsmelder.binden(this, this::meldung); // ein Haken in Kalender oder Lern-Planer und das Nachholen ändern auch den Abschnitt "Überfällig"
    }

    /** Eine Meldung: neu zeichnen; an einem anderen Tag holt sie die Überfällig-Liste trotzdem neu (für den Knopf). */
    private void meldung() {
        if (!tag.equals(service.heute())) {
            ueberfaelligLaden();
        }
        anzeigen();
    }

    /** Kleiner, flacher Knopf ohne grauen Standardhintergrund. */
    private static Button flach(String text) {
        Button knopf = new Button(text);
        knopf.getStyleClass().add("tagesbox-knopf"); // P6: Grund und Hover nur in der CSS
        return knopf;
    }

    /** "Heute · Fr 16.10.2026", sonst "Mo 19.10.2026". */
    static String kopfText(LocalDate tag, LocalDate heute) {
        String text = KalenderText.kurz(tag.getDayOfWeek()) + " " + DATUM.format(tag);
        return tag.equals(heute) ? Sprache.t("Heute · ", "Today · ") + text : text;
    }

    private HBox unten;
    // Woher der Abschnitt "Überfällig" seine Zeilen holt; Standard: keine (StudienplanerFx setzt die überfälligen Lerneinheiten und Blätter)
    private java.util.function.Supplier<List<TagesZeile>> ueberfaelligQuelle;
    private Button nachholenKnopf;
    // null: der Knopf zählt die zuletzt geholte Überfällig-Liste (P5, kein zweites Rechnen); sonst eine eigene Zahl (nachholenSetzen)
    private java.util.function.IntSupplier ueberfaellige;
    private List<TagesZeile> ueberfaelligZuletzt = List.of();

    /**
     * Der Knopf "Überfälliges nachholen" über der Fußzeile der Karte: nur sichtbar, solange es überfällige Lerneinheiten gibt; er öffnet dieselbe
     * Vorschau wie der Knopf im Lern-Planer (der Aufrufer baut sie einmal). Rechnet sich neu, sobald sich
     * etwas ändert ({@link Fortschrittsmelder}).
     */
    void nachholenSetzen(java.util.function.IntSupplier ueberfaellig, Runnable oeffnen) {
        this.ueberfaellige = ueberfaellig;
        nachholenKnopfAnlegen(oeffnen);
        nachholenAktualisieren();
        Fortschrittsmelder.binden(this, this::nachholenAktualisieren);
    }

    private void nachholenKnopfAnlegen(Runnable oeffnen) {
        nachholenKnopf = new Button(de.studienplaner.service.LernHeuteText.NACHHOLEN);
        nachholenKnopf.getStyleClass().add("nachholen-knopf");
        nachholenKnopf.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.LernHeuteText.NACHHOLEN_TIPP));
        nachholenKnopf.setOnAction(event -> oeffnen.run());
        unten.getChildren().add(0, nachholenKnopf); // in der Zeile von "Im Kalender öffnen", links
    }

    /** Holt die Überfällig-Liste (einmal je Anzeige oder Meldung) und stellt den Knopf danach. */
    private void ueberfaelligLaden() {
        ueberfaelligZuletzt = ueberfaelligQuelle.get();
        if (ueberfaellige == null) {
            nachholenAktualisieren();
        }
    }

    /** Die Quelle des Abschnitts "Überfällig" (überfällige Lerneinheiten und Blätter, abhakbar); die Karte zeigt sie sofort. */
    void ueberfaelligSetzen(java.util.function.Supplier<List<TagesZeile>> quelle) {
        this.ueberfaelligQuelle = quelle;
        anzeigen();
    }

    private void nachholenAktualisieren() {
        if (nachholenKnopf != null) {
            Formularbausteine.sichtbar(nachholenKnopf, (ueberfaellige == null ? ueberfaelligZuletzt.size() : ueberfaellige.getAsInt()) > 0);
        }
    }

    /** Der Knopf "Überfälliges nachholen" (null, solange er nicht eingerichtet ist), für Tests. */
    Button nachholenKnopfFuerTest() {
        return nachholenKnopf;
    }
    private void anzeigen() {
        LocalDate neuHeute = service.heute();
        if (tag.equals(heute)) {
            tag = neuHeute; // wer „Heute“ sah, sieht nach Mitternacht den neuen Tag
        }
        heute = neuHeute;
        kopf.setText(kopfText(tag, heute).toUpperCase(java.util.Locale.GERMAN));
        LocalDateTime jetzt = service.jetzt();
        List<TagesZeile> zeilen = service.tagesZeilen(studiengangId, tag);
        eintraege.getChildren().clear();
        angezeigt.clear();
        zeilenKnoten.clear();
        // Überfällig (nur am heutigen Tag): Lerneinheiten und Übungsblätter mit vorbeigegangener Frist, abhakbar; steht über allem anderen.
        if (tag.equals(heute)) {
            ueberfaelligLaden();
            gruppeZeigen(de.studienplaner.service.LernHeuteText.UEBERFAELLIG_TITEL, ueberfaelligZuletzt, jetzt);
            todosZeigen();
        }
        if (zeilen.isEmpty()) {
            Label leer = new Label(AnsichtText.FUER_DIESEN_TAG_IST_NICHTS);
            leer.setStyle(Formularbausteine.GRAUER_TEXT);
            leer.setPadding(new Insets(8, 0, 0, 0));
            eintraege.getChildren().add(leer);
            return;
        }
        zeilenKnoten.clear();
        // Zwei Überschriften: oben "Lerneinheiten / Übungsblätter", darunter "Termine"; jeder Eintrag steht genau einmal.
        TagesZeilen.Gruppen gruppen = TagesZeilen.gruppen(zeilen);
        gruppeZeigen(LernplanText.GRUPPE_LERNEN, gruppen.lernen(), jetzt);
        gruppeZeigen(LernplanText.GRUPPE_TERMINE, gruppen.termine(), jetzt);
    }

    // Block G: fällige und überfällige To-dos (nur am heutigen Tag, nur bei eingeschaltetem Bereich Produktivität; StudienplanerFx setzt die Quelle)
    private java.util.function.Supplier<List<de.studienplaner.service.ProduktivService.ToDoZeile>> todoQuelle = List::of;
    private java.util.function.Consumer<Long> todoErledigt = id -> { };

    void todosSetzen(java.util.function.Supplier<List<de.studienplaner.service.ProduktivService.ToDoZeile>> quelle,
                     java.util.function.Consumer<Long> erledigt) {
        this.todoQuelle = quelle;
        this.todoErledigt = erledigt;
        anzeigen();
    }

    private void todosZeigen() {
        List<de.studienplaner.service.ProduktivService.ToDoZeile> todos = todoQuelle.get();
        if (todos.isEmpty()) {
            return;
        }
        Label kopfZeile = new Label(de.studienplaner.service.ProduktivText.HEUTE_TITEL);
        kopfZeile.getStyleClass().add("heute-gruppe");
        eintraege.getChildren().add(kopfZeile);
        for (de.studienplaner.service.ProduktivService.ToDoZeile t : todos) {
            Button fertig = Formularbausteine.symbolKnopf(Symbole.ERLEDIGT, Sprache.t("Erledigt", "Done"), "aktion-bearbeiten");
            fertig.setOnAction(e -> {
                todoErledigt.accept(t.id());
                anzeigen();
            });
            Label text = new Label(t.text() + (t.ueberfaellig() ? Sprache.t(" (überfällig)", " (overdue)") : ""));
            text.setWrapText(true);
            if (t.ueberfaellig()) {
                text.getStyleClass().add("todo-ueberfaellig");
            }
            HBox zeile = new HBox(6, fertig, text);
            zeile.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            eintraege.getChildren().add(zeile);
        }
    }

    private void gruppeZeigen(String ueberschrift, List<TagesZeile> zeilen, LocalDateTime jetzt) {
        if (zeilen.isEmpty()) {
            return;
        }
        Label kopfZeile = new Label(ueberschrift);
        kopfZeile.getStyleClass().add("heute-gruppe");
        eintraege.getChildren().add(kopfZeile);
        for (TagesZeile z : zeilen) {
            Node knoten = zeile(z, jetzt);
            angezeigt.add(z);
            zeilenKnoten.add(knoten);
            eintraege.getChildren().add(knoten);
        }
    }

    /** Die Knoten der Liste (Überschriften und Zeilen) in der Reihenfolge der Anzeige, für Tests. */
    VBox eintraegeFuerTest() {
        return eintraege;
    }

    private static final String ZEILE = "heuteZeile";
    private static final String FRIST = "heuteFrist";
    private static final Object KEINE_FRIST = new Object();

    /** Setzt den Hintergrund einer Zeile: gewählt blau, sonst nach Dringlichkeit (HeuteAuswahl.hintergrund). */
    private void zeileStylen(HBox inhalt) {
        Object frist = inhalt.getProperties().get(FRIST);
        inhalt.setStyle(HeuteAuswahl.hintergrund(inhalt.getProperties().get(ZEILE).equals(gewaehlt),
                frist instanceof FristDringlichkeit.Frist f ? f : null));
    }

    private void waehlen(String schluessel) {
        gewaehlt = schluessel;
        for (Node knoten : eintraege.getChildren()) {
            if (knoten instanceof VBox zeile && zeile.getChildren().get(0) instanceof HBox inhalt) {
                zeileStylen(inhalt);
            }
        }
    }

    private void auswahlAufheben() {
        if (gewaehlt != null) {
            waehlen(null);
        }
    }

    /** Liegt das Ziel in einer Eintragszeile oder in einem Knopf? Dann ist es kein Klick ins Leere. */
    private static boolean aufZeileOderKnopf(Node ziel) {
        for (Node n = ziel; n != null; n = n.getParent()) {
            if (n instanceof Button || n instanceof javafx.scene.control.ScrollBar || n.getProperties().containsKey(ZEILE)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Erledigt-Kreis: Nur die betroffenen Zeilen werden an ihrer Stelle neu gezeichnet (Reihenfolge und Scrollposition
     * bleiben); das Band "Heute fällig" wird neu berechnet.
     */
    private void erledigtErsetzen(KalenderTermin neu) {
        LocalDateTime jetzt = service.jetzt();
        for (int i = 0; i < angezeigt.size(); i++) {
            TagesZeile alt = angezeigt.get(i);
            if (alt.termin().schluessel().equals(neu.schluessel())) {
                TagesZeile ersetzt = alt.mitErledigt(neu.abgehakt());
                angezeigt.set(i, ersetzt);
                Node knoten = zeile(ersetzt, jetzt);
                eintraege.getChildren().set(eintraege.getChildren().indexOf(zeilenKnoten.get(i)), knoten);
                zeilenKnoten.set(i, knoten);
            }
        }
    }

    /**
     * Eine Zeile auf weißem Grund: 4 px Farbstreifen, Titel 14 px fett, darunter Etikett und Zeit · Modul · Ort.
     * Rechts steht das Symbol (Erledigt-Kreis bei Aufgaben und Fristen, Statussymbol bei Arbeit); erledigte
     * Aufgaben sind durchgestrichen und gedämpft, der Farbstreifen bleibt.
     */
    private VBox zeile(TagesZeile z, LocalDateTime jetzt) {
        Region streifen = new Region();
        streifen.setMinWidth(4);
        streifen.setPrefWidth(4);
        streifen.setStyle("-fx-background-color: " + KalenderMonatsansicht.streifenFarbe(z.art()) + ";");
        Label titel = new Label(z.titel());
        titel.setGraphic(KalenderSymbole.symbol(z.art(), ListenFarben.TITEL, 14));
        titel.setGraphicTextGap(5);
        titel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: " + ListenFarben.TITEL + ";");
        titel.setWrapText(true);
        titel.setMaxWidth(Double.MAX_VALUE);
        Label detail = new Label(z.detailText());
        detail.setStyle("-fx-text-fill: " + ListenFarben.NEBEN_HEUTE + "; -fx-font-size: 12px;");
        detail.setWrapText(true);
        FristDringlichkeit.Frist frist = z.frist(jetzt);
        Label pille = FristEtikett.neu();
        FristEtikett.anwenden(pille, frist);
        KalenderTagesliste.listenTextDaempfen(z.abgehakt() || z.termin().ausgefallen(), titel, detail, pille);
        HBox unten = new HBox(6, pille, detail);
        unten.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(titel, Priority.ALWAYS);
        HBox titelZeile = new HBox(6, titel);
        titelZeile.setAlignment(Pos.CENTER_LEFT);
        Node symbol = z.teil() != null ? symbole.fuer(z.teil(), Tokenfarbe.hex("-token-text-grau"), 16) : symbole.fuer(z.termin(), Tokenfarbe.hex("-token-text-grau"), 16);
        if (symbol != null) {
            titelZeile.getChildren().add(symbol);
        }
        VBox text = new VBox(2, titelZeile, unten);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox inhalt = new HBox(8, streifen, text);
        inhalt.setPadding(new Insets(8, 4, 8, 0));
        // Die Zeile merkt sich Schlüssel und Frist; Auswahl und Hintergrund setzt zeileStylen (am vorhandenen Knoten,
        // ohne Neuaufbau, damit der zweite Klick eines Doppelklicks dieselbe Zeile trifft).
        String schluessel = HeuteAuswahl.schluessel(z);
        inhalt.getProperties().put(ZEILE, schluessel);
        inhalt.getProperties().put(FRIST, frist == null ? KEINE_FRIST : frist);
        zeileStylen(inhalt);
        // Einfacher Klick wählt die Zeile (blau), Doppelklick öffnet den Eintrag im Kalender.
        inhalt.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                eintragOeffnen.accept(z.termin());
            } else {
                waehlen(schluessel);
            }
        });
        Region linie = new Region();
        linie.setMinHeight(1);
        linie.setPrefHeight(1);
        linie.setMaxHeight(1);
        linie.getStyleClass().add("tagesbox-linie");
        return new VBox(inhalt, linie);
    }
}
