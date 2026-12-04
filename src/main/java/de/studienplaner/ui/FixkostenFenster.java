package de.studienplaner.ui;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.FinanzFix;
import de.studienplaner.service.FinanzMuster;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.Sprache;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DragEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Das Fenster „Fixkosten“ (Finanzen › Auswertung), Runde 9 neu (D2): feste Größe, die Bereiche teilen sich den Platz fest. Oben Vorschläge,
 * dann die Bündel, unten die Tabelle „Weitere Fixkosten“ (immer mindestens {@link #ZEILEN_MIN} Zeilen hoch, kein Formular darunter).
 * <ul>
 *   <li>Bündeln, Weg 1: Zeilen (eine oder alle markierten) auf den Bereich „Bündel“ ziehen. Ohne Bündel ist der ganze Bereich die Ablagefläche;
 *   sonst ist jedes Bündel eine und darunter „Neues Bündel“. Darüber hebt sich die Fläche hervor und sagt, was das Ablegen tut.</li>
 *   <li>Weg 2: Klick markiert eine Zeile (ohne Strg), ein zweiter Klick nimmt die Markierung weg; „Zusammenführen“ ab zwei Zeilen.</li>
 *   <li>Ein neues Bündel heißt vorläufig „Bündel (1)“ und ist monatlich; Name per Klick ({@link UmbenennEtikett}), Rhythmus per Auswahl am
 *   Bündel, ▸ zeigt die Posten (je Posten ✕ = aus dem Bündel nehmen), ✕ am Bündel löst es mit Rückfrage auf. Hovern zeigt Posten und Summe.</li>
 * </ul>
 * Jede Änderung ist sofort gespeichert; die Regeln stehen in {@link FinanzFix} und {@link LebenService}.
 */
final class FixkostenFenster {

    /** So viele Zeilen zeigt die Tabelle mindestens. */
    static final int ZEILEN_MIN = 6;
    private static final double BREITE = 720;
    private static final double HOEHE = 780;
    private static final javafx.css.PseudoClass ZIEL = javafx.css.PseudoClass.getPseudoClass("ziel");
    static final String NEU_ABLEGEN = Sprache.t("Ablegen, um ein Bündel zu erstellen", "Drop to create a bundle");
    static final String DAZU_ABLEGEN = Sprache.t("Ablegen, um es zum Bündel hinzuzufügen", "Drop to add it to the bundle");

    /** Die Rückfrage vor dem Auflösen (Tests ersetzen sie). */
    static Predicate<String> rueckfrage = name -> Formularbausteine.bestaetigen(de.studienplaner.service.RueckfrageText.buendelAufloesen(name),
            Sprache.t("Auflösen", "Dissolve"), Sprache.t("Abbrechen", "Cancel"), false);

    private final Stage fenster = new Stage();
    private final LebenService dienst;
    private final Long profilId;
    private final Runnable geaendert;
    private final VBox empfohlen = new VBox(6);
    private final VBox buendelListe = new VBox(6);
    private final TableView<FinanzFix.Posten> tabelle = new TableView<>();
    private final Formularbausteine.GrundKnopf zusammen;
    /** Bündel, deren Posten gerade aufgeklappt sind (Name klein geschrieben). */
    private final Set<String> offen = new HashSet<>();

    private FixkostenFenster(LebenService dienst, Long profilId, Runnable geaendert) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.geaendert = geaendert;
        Button knopf = new Button(AnsichtText.ZUSAMMENFUEHREN);
        knopf.setOnAction(e -> zusammenfuehren());
        zusammen = new Formularbausteine.GrundKnopf(knopf);
    }

    /** Öffnet das Fenster; mit {@code buendel} ist dieses Bündel gleich aufgeklappt. {@code geaendert} läuft nach jeder Änderung. */
    static FixkostenFenster zeigen(Window besitzer, LebenService dienst, Long profilId, String buendel, Runnable geaendert) {
        FixkostenFenster f = new FixkostenFenster(dienst, profilId, geaendert);
        if (buendel != null) {
            f.offen.add(buendel.toLowerCase(java.util.Locale.GERMAN));
        }
        f.aufbauen(besitzer);
        f.fenster.show();
        return f;
    }

    private void aufbauen(Window besitzer) {
        TableColumn<FinanzFix.Posten, String> wer = Formularbausteine.spalte(Sprache.t("Name", "Name"), FinanzFix.Posten::name);
        TableColumn<FinanzFix.Posten, String> betrag = Formularbausteine.spalte(Sprache.t("Betrag (Ø)", "Amount (avg)"), FixkostenFenster::euro);
        TableColumn<FinanzFix.Posten, String> tag = Formularbausteine.spalte(Sprache.t("Tag", "Day"), p -> p.tag() + ".");
        TableColumn<FinanzFix.Posten, String> anzahl = Formularbausteine.spalte(Sprache.t("Buchungen", "Entries"), p -> String.valueOf(p.anzahl()));
        tabelle.getColumns().add(wer);
        tabelle.getColumns().add(betrag);
        tabelle.getColumns().add(tag);
        tabelle.getColumns().add(anzahl);
        Formularbausteine.spaltenBreiten(tabelle);
        Formularbausteine.rechts(betrag);
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.getStyleClass().addAll("fix-frei", "fix-tabelle");
        tabelle.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        tabelle.getSelectionModel().getSelectedItems().addListener((javafx.collections.ListChangeListener<FinanzFix.Posten>) c -> markiert());
        tabelle.setPlaceholder(Formularbausteine.grauerText(Sprache.t("Keine weiteren Fixkosten. Setz den Haken „Fix“ unter Einnahmen und Ausgaben.",
                "No more fixed costs. Tick “Fixed” under Income and expenses.")));
        tabelle.setRowFactory(t -> zeile());
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        markiert();

        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox tabellenKopf = new HBox(8, Formularbausteine.abschnittskopf(Sprache.t("Weitere Fixkosten", "Other fixed costs")), luecke, zusammen);
        HBox.setHgrow(tabellenKopf.getChildren().get(0), Priority.ALWAYS);
        tabellenKopf.setAlignment(Pos.BOTTOM_LEFT);
        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift(Sprache.t("Fixkosten", "Fixed costs")),
                Formularbausteine.grauerText(Sprache.t("Klick markiert Zeilen. Zieh sie auf „Bündel“ oder markiere zwei und klick „Zusammenführen“.",
                        "Click selects rows. Drag them onto “Bundle” or select two and click “Merge”.")),
                Formularbausteine.abschnittskopf(Sprache.t("Empfohlen", "Recommended")), rollend(empfohlen, "fix-empfohlen"),
                Formularbausteine.abschnittskopf(Sprache.t("Bündel", "Bundles")), rollend(buendelListe, "fix-buendel"), tabellenKopf, tabelle);
        inhalt.setPadding(new Insets(16));
        Scene szene = new Scene(new StackPane(inhalt, Sprechblase.installieren()), BREITE, HOEHE);
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        fenster.setResizable(false);
        fenster.setTitle(Sprache.t("Fixkosten", "Fixed costs"));
        if (besitzer != null) {
            fenster.initOwner(besitzer);
            fenster.initModality(Modality.WINDOW_MODAL);
        }
        anzeigen();
    }

    /** Ein Bereich mit fester Höhe (CSS-Klasse), der bei Bedarf in sich scrollt. */
    private static ScrollPane rollend(VBox inhalt, String klasse) {
        ScrollPane s = new ScrollPane(inhalt);
        s.setFitToWidth(true);
        s.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        s.getStyleClass().addAll("fix-bereich", klasse);
        return s;
    }

    /**
     * Eine Zeile der Tabelle: Klick markiert sie zusätzlich (ohne Strg), ein zweiter Klick nimmt die Markierung weg. Ziehen nimmt alle
     * markierten mit, wenn die Zeile markiert ist, sonst nur sie. Auf eine andere Zeile gezogen: ein neues Bündel aus beiden.
     */
    private TableRow<FinanzFix.Posten> zeile() {
        TableRow<FinanzFix.Posten> r = new TableRow<>();
        r.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (!r.isEmpty()) {
                e.consume(); // die Tabelle wählt sonst nur diese Zeile
            }
        });
        r.addEventFilter(MouseEvent.MOUSE_CLICKED, e -> {
            if (!r.isEmpty() && e.isStillSincePress()) {
                umschalten(r.getIndex());
                e.consume();
            }
        });
        r.setOnDragDetected(e -> {
            if (!r.isEmpty()) {
                List<Integer> mit = r.isSelected() ? List.copyOf(tabelle.getSelectionModel().getSelectedIndices()) : List.of(r.getIndex());
                ClipboardContent inhalt = new ClipboardContent();
                inhalt.putString(String.join(",", mit.stream().map(String::valueOf).toList()));
                r.startDragAndDrop(TransferMode.MOVE).setContent(inhalt);
                e.consume();
            }
        });
        r.setOnDragOver(e -> {
            if (!r.isEmpty() && e.getDragboard().hasString() && !gezogen(e.getDragboard().getString()).contains(r.getItem())) {
                e.acceptTransferModes(TransferMode.MOVE);
            }
        });
        r.setOnDragDropped(e -> {
            ziehen(gezogen(e.getDragboard().getString()), r.getItem());
            e.setDropCompleted(true);
        });
        return r;
    }

    /** Markierung einer Zeile an oder aus (Klick). */
    void umschalten(int index) {
        if (tabelle.getSelectionModel().isSelected(index)) {
            tabelle.getSelectionModel().clearSelection(index);
        } else {
            tabelle.getSelectionModel().select(index);
        }
    }

    private void markiert() {
        int n = tabelle.getSelectionModel().getSelectedItems().size();
        zusammen.setGrund(n >= 2 ? null : n == 1 ? Sprache.t("Markiere noch eine Zeile (Klick).", "Select one more row (click).")
                : Sprache.t("Markiere mindestens zwei Zeilen (Klick).", "Select at least two rows (click)."));
    }

    private void zusammenfuehren() {
        List<FinanzFix.Posten> wahl = new ArrayList<>(tabelle.getSelectionModel().getSelectedItems());
        if (wahl.size() >= 2) {
            neuesBuendel(wahl);
        }
    }

    /** Die gezogenen Posten aus dem Text des Ziehens („0,3,4“). */
    private List<FinanzFix.Posten> gezogen(String text) {
        List<FinanzFix.Posten> liste = new ArrayList<>();
        for (String t : text.split(",")) {
            try {
                int i = Integer.parseInt(t.strip());
                if (i >= 0 && i < tabelle.getItems().size()) {
                    liste.add(tabelle.getItems().get(i));
                }
            } catch (NumberFormatException keineZahl) {
                // fremder Text: nichts
            }
        }
        return liste;
    }

    /** Eine Zeile auf eine andere gezogen: ein neues Bündel aus beiden. */
    void ziehen(FinanzFix.Posten von, FinanzFix.Posten auf) {
        ziehen(List.of(von), auf);
    }

    /** Mehrere Zeilen auf eine andere gezogen: ein neues Bündel aus allen. */
    void ziehen(List<FinanzFix.Posten> von, FinanzFix.Posten auf) {
        List<FinanzFix.Posten> alle = new ArrayList<>(List.of(auf));
        von.stream().filter(p -> p != auf).forEach(alle::add);
        neuesBuendel(alle);
    }

    /** Auf eine freie Fläche gezogen (oder „Zusammenführen“): ein neues Bündel „Bündel (n)“. @return sein Name */
    String neuesBuendel(List<FinanzFix.Posten> posten) {
        if (posten.isEmpty()) {
            return null;
        }
        String name = dienst.buendelNeu(profilId, ids(posten));
        fertig();
        return name;
    }

    /** Posten auf ein bestehendes Bündel gezogen: sie kommen hinein (Name und Rhythmus des Bündels). */
    void inBuendel(List<FinanzFix.Posten> posten, FinanzFix.Buendel b) {
        if (posten.isEmpty()) {
            return;
        }
        dienst.buendeln(profilId, ids(posten), b.name(), b.rhythmus());
        fertig();
    }

    private static List<Long> ids(List<FinanzFix.Posten> posten) {
        return posten.stream().flatMap(p -> p.ids().stream()).toList();
    }

    private List<LebenRechnung.Buchung> buchungen() {
        return dienst.buchungen(profilId);
    }

    private void anzeigen() {
        List<LebenRechnung.Buchung> alle = buchungen();
        List<FinanzFix.Posten> frei = FinanzFix.posten(alle.stream().filter(b -> b.fix() && b.buendel() == null).toList());
        tabelle.setItems(FXCollections.observableArrayList(frei));
        markiert();
        // 1. Vorschläge: erkannte Zahlungen ohne Haken, dann Posten, die zusammenpassen könnten
        empfohlen.getChildren().clear();
        List<FinanzFix.Posten> ohneHaken = FinanzFix.posten(alle.stream().filter(b -> !b.fix()).toList());
        for (FinanzMuster.Wiederkehrend w : FinanzMuster.wiederkehrend(alle, dienst.heute())) {
            ohneHaken.stream().filter(p -> p.einnahme() == w.einnahme() && p.name().equalsIgnoreCase(w.name()) && p.anzahl() > 1).findFirst()
                    .filter(p -> empfohlen.getChildren().size() < 3)
                    .ifPresent(p -> empfohlen.getChildren().add(vorschlagZeile(p.name() + " " + euro(p) + " · " + w.rhythmus().text() + Sprache.t(" erkannt", " detected"),
                            Sprache.t("Fix", "Fixed"), () -> {
                                p.ids().forEach(id -> dienst.fixSetzen(profilId, id, true));
                                fertig();
                            })));
        }
        for (FinanzFix.Vorschlag v : FinanzFix.vorschlaege(frei, 3)) {
            String text = String.join(" + ", v.posten().stream().map(p -> p.name() + " " + euro(p)).toList()) + " · " + v.grund();
            empfohlen.getChildren().add(vorschlagZeile(text, Sprache.t("Bündeln", "Bundle"), () -> neuesBuendel(v.posten())));
        }
        if (empfohlen.getChildren().isEmpty()) {
            empfohlen.getChildren().add(Formularbausteine.grauerText(Sprache.t("Gerade nichts.", "Nothing right now.")));
        }
        // 2. die Bündel, jedes eine Ablagefläche; darunter (oder allein) die Fläche für ein neues Bündel
        buendelListe.getChildren().clear();
        List<FinanzFix.Buendel> buendel = FinanzFix.buendel(alle);
        for (FinanzFix.Buendel b : buendel) {
            buendelListe.getChildren().add(buendelZeile(b, alle));
        }
        buendelListe.getChildren().add(neuFlaeche(buendel.isEmpty()));
    }

    /** Eine Zeile je Bündel: ▸, Zeichen, Name (Klick = umbenennen), Marke, Rhythmus, Summe, ✕; darunter aufgeklappt die Posten. */
    private VBox buendelZeile(FinanzFix.Buendel b, List<LebenRechnung.Buchung> alle) {
        String schluessel = b.name().toLowerCase(java.util.Locale.GERMAN);
        boolean auf = offen.contains(schluessel);
        Button klappen = Formularbausteine.symbolKnopf(auf ? "▾" : "▸", auf ? Sprache.t("Posten zuklappen", "Collapse items") : Sprache.t("Posten zeigen", "Show items"), "symbol-knopf");
        klappen.setOnAction(e -> {
            if (!offen.remove(schluessel)) {
                offen.add(schluessel);
            }
            anzeigen();
        });
        UmbenennEtikett name = new UmbenennEtikett(b.name(), null, neu -> umbenennen(b, neu));
        name.getStyleClass().add("buendel-name");
        Label marke = new Label(b.marke());
        marke.getStyleClass().add("buendel-marke");
        marke.setMinWidth(Region.USE_PREF_SIZE);
        ComboBox<FinanzMuster.Rhythmus> rhythmus = new ComboBox<>(FXCollections.observableArrayList(FinanzMuster.Rhythmus.values()));
        rhythmus.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(FinanzMuster.Rhythmus r) {
                return r == null ? "" : r.text();
            }

            @Override
            public FinanzMuster.Rhythmus fromString(String s) {
                return null;
            }
        });
        rhythmus.setValue(b.rhythmus());
        rhythmus.valueProperty().addListener((o, a, r) -> {
            if (r != null && r != b.rhythmus()) {
                dienst.buendelAendern(profilId, b.name(), b.name(), r);
                fertig();
            }
        });
        Label summe = new Label(LebenRechnung.euro(b.betrag(), false));
        summe.getStyleClass().add("leben-wert");
        summe.setMinWidth(Region.USE_PREF_SIZE);
        Label ablage = new Label(DAZU_ABLEGEN);
        ablage.getStyleClass().add("ablage-text");
        Formularbausteine.sichtbar(ablage, false);
        Region l = new Region();
        HBox.setHgrow(l, Priority.ALWAYS);
        Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, Sprache.t("Bündel auflösen (die Buchungen bleiben Fix)", "Dissolve bundle (the entries stay fixed)"), "symbol-knopf");
        weg.getStyleClass().add(Formularbausteine.SYMBOL_ROT);
        weg.setOnAction(e -> aufloesen(b));
        HBox kopf = new HBox(6, klappen, name, marke, ablage, l, rhythmus, summe, weg);
        kopf.setAlignment(Pos.CENTER_LEFT);
        javafx.scene.control.Tooltip.install(kopf, TooltipFabrik.neu(FinanzFix.hover(b, alle)));
        VBox box = new VBox(4, kopf);
        box.getStyleClass().add("buendel-ziel");
        box.getProperties().put(FinanzFix.Buendel.class, b);
        if (auf) {
            Set<Long> drin = new HashSet<>(b.ids());
            for (FinanzFix.Posten p : FinanzFix.posten(alle.stream().filter(x -> drin.contains(x.id())).toList())) {
                Label pn = new Label(p.name());
                Label pb = new Label(euro(p));
                pb.setMinWidth(Region.USE_PREF_SIZE);
                Region pl = new Region();
                HBox.setHgrow(pl, Priority.ALWAYS);
                Button raus = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, Sprache.t("Aus dem Bündel nehmen (bleibt Fix)", "Remove from bundle (stays fixed)"), "symbol-knopf");
                raus.setOnAction(e -> {
                    dienst.ausBuendel(profilId, p.ids());
                    fertig();
                });
                HBox pz = new HBox(8, pn, pl, pb, raus);
                pz.setAlignment(Pos.CENTER_LEFT);
                pz.getStyleClass().add("buendel-posten");
                box.getChildren().add(pz);
            }
        }
        ablageflaeche(box, ablage, gezogene -> inBuendel(gezogene, b));
        return box;
    }

    /** Die freie Fläche: ohne Bündel der ganze Bereich, sonst „Neues Bündel“ unter den Bündeln. */
    private VBox neuFlaeche(boolean allein) {
        Label text = new Label(allein ? Sprache.t("Noch keine Bündel. Zieh Zeilen aus der Tabelle hierher.", "No bundles yet. Drag rows from the table here.")
                : Sprache.t("Neues Bündel", "New bundle"));
        text.getStyleClass().add("ablage-ruhe");
        text.setWrapText(true);
        VBox flaeche = new VBox(text);
        flaeche.setAlignment(Pos.CENTER);
        flaeche.getStyleClass().addAll("buendel-ablage", allein ? "buendel-ablage-gross" : "buendel-ablage-neu");
        String ruhe = text.getText();
        flaeche.addEventHandler(DragEvent.DRAG_ENTERED, e -> text.setText(NEU_ABLEGEN));
        flaeche.addEventHandler(DragEvent.DRAG_EXITED, e -> text.setText(ruhe));
        ablageflaeche(flaeche, null, this::neuesBuendel);
        return flaeche;
    }

    /** Macht {@code ziel} zur Ablagefläche: hervorgehoben, solange eine Zeile darüber ist; {@code satz} wird dann sichtbar. */
    private void ablageflaeche(Node ziel, Label satz, java.util.function.Consumer<List<FinanzFix.Posten>> ablegen) {
        ziel.setOnDragOver(e -> {
            if (e.getDragboard().hasString()) {
                e.acceptTransferModes(TransferMode.MOVE);
            }
        });
        ziel.setOnDragEntered(e -> {
            ziel.pseudoClassStateChanged(ZIEL, true);
            if (satz != null) {
                Formularbausteine.sichtbar(satz, true);
            }
        });
        ziel.setOnDragExited(e -> {
            ziel.pseudoClassStateChanged(ZIEL, false);
            if (satz != null) {
                Formularbausteine.sichtbar(satz, false);
            }
        });
        ziel.setOnDragDropped(e -> {
            ablegen.accept(gezogen(e.getDragboard().getString()));
            e.setDropCompleted(true);
        });
    }

    private void umbenennen(FinanzFix.Buendel b, String neu) {
        String name = neu == null || neu.isBlank() ? b.name() : neu; // leer = bleibt wie es war
        try {
            dienst.buendelAendern(profilId, b.name(), name, null);
            offen.remove(b.name().toLowerCase(java.util.Locale.GERMAN));
        } catch (IllegalArgumentException grund) {
            Statusband.zeigen(MeldungBox.Typ.WARNUNG, grund.getMessage());
        }
        fertig();
    }

    private void aufloesen(FinanzFix.Buendel b) {
        if (rueckfrage.test(b.name())) {
            dienst.buendelAufloesen(profilId, b.name());
            fertig();
        }
    }

    private static HBox vorschlagZeile(String text, String knopfText, Runnable aktion) {
        Label l = new Label(text);
        l.setWrapText(true);
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        Button k = new Button(knopfText);
        k.setOnAction(e -> aktion.run());
        HBox zeile = new HBox(8, l, luecke, k);
        zeile.setAlignment(Pos.CENTER_LEFT);
        return zeile;
    }

    private static String euro(FinanzFix.Posten p) {
        return LebenRechnung.euro(p.einnahme() ? p.betrag() : p.betrag().negate(), true);
    }

    private void fertig() {
        anzeigen();
        geaendert.run();
    }

    /** Jede Änderung ist sofort gespeichert; offen ist höchstens ein Name, der gerade getippt wird. */
    boolean hatAenderungen() {
        return buendelListe.lookupAll(".text-field").stream().anyMatch(Node::isVisible);
    }

    // ---------- für Tests

    TableView<FinanzFix.Posten> tabelleFuerTest() {
        return tabelle;
    }

    VBox empfohlenFuerTest() {
        return empfohlen;
    }

    VBox buendelFuerTest() {
        return buendelListe;
    }

    Formularbausteine.GrundKnopf zusammenFuerTest() {
        return zusammen;
    }

    /** Der Name eines Bündels als Baustein (zum Umbenennen im Test). */
    UmbenennEtikett nameFuerTest(String buendel) {
        return buendelListe.lookupAll(".umbenennbar").stream().map(Node::getParent).filter(p -> p instanceof UmbenennEtikett)
                .map(p -> (UmbenennEtikett) p).filter(u -> u.text().equalsIgnoreCase(buendel)).findFirst().orElseThrow();
    }

    void aufklappenFuerTest(String buendel) {
        offen.add(buendel.toLowerCase(java.util.Locale.GERMAN));
        anzeigen();
    }

    Scene szeneFuerTest() {
        return fenster.getScene();
    }

    void schliessenFuerTest() {
        fenster.close();
    }
}
