package de.studienplaner.ui;

import de.studienplaner.service.ImportVerlauf;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LifestyleKennzahlen;
import de.studienplaner.service.LifestyleService;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.Sprache;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Reiter „Übersicht“ der Seite Lifestyle (Aufbau nach der Skizze des Nutzers):
 * <pre>
 *  AUF EINEN BLICK: bis zu acht Hinweis-Karten (✓ gut, ! Achtung, i Info), vier je Zeile
 *  DATEN IMPORTIEREN                                   | ZULETZT IMPORTIERT (so hoch wie die linke Spalte)
 *  [Strava]   [Apple Health]   [Kontoauszüge]          |  Strava (3 letzte)
 *  ─ DEINE WERTE ─────────────────────────────         |  Apple Health (3 letzte)
 *  [Karte][Karte][Karte][Karte]                        |  Kontoauszüge (3 letzte)
 *  [Karte][Karte][Karte][Karte]                        |
 * </pre>
 * Rechnen tut {@link LifestyleKennzahlen}, importieren {@link LifestyleImporte}; die Seite zeigt nur an.
 */
final class LifestyleUebersicht extends BorderPane {

    static final int JE_GRUPPE = 3;
    static final String STRAVA = "Strava";
    static final String APPLE = "Apple Health";
    static final String KONTO = "Kontoauszüge";
    /** Welche Art eines Imports zu welchem Feld gehört (Training, Ernährung aus CSV: „Weitere“). */
    static final Map<String, String> GRUPPEN = Map.of("Laufen", STRAVA, "Apple Health", APPLE, "Schritte", APPLE, "Kontoauszug", KONTO, "Depot", KONTO);
    private static final int SPALTEN = 4;
    private final GridPane karten = new GridPane();
    /** Runde 8: Zeilen mit gleich breiten Karten, die Karten füllen jede Zeile (keine leeren Plätze). */
    private final VBox hinweise = new VBox(8);
    private final VBox verlauf = new VBox(8);
    private final LebenService leben;
    private final LifestyleService lifestyle;
    private final Long profilId;
    private final Consumer<Navigationsziel> oeffnen;

    LifestyleUebersicht(LebenService leben, LifestyleService lifestyle, Long profilId, Consumer<Navigationsziel> oeffnen) {
        this.leben = leben;
        this.lifestyle = lifestyle;
        this.profilId = profilId;
        this.oeffnen = oeffnen;
        setPadding(new Insets(15));
        setTop(LebenBausteine.kopf(Sprache.t("Übersicht", "Overview"),LebenBausteine.keineBeratung())); // Runde 9: der Bereich heißt Lifestyle, die Seite Übersicht
        karten.setHgap(12);
        karten.setVgap(12);
        for (int i = 0; i < SPALTEN; i++) {
            karten.getColumnConstraints().add(anteil(100.0 / SPALTEN));
        }
        VBox links = new VBox(8, Formularbausteine.abschnittskopf(Sprache.t("Daten importieren", "Import data")), importe(),
                Formularbausteine.abschnittskopf(Sprache.t("Deine Werte", "Your figures")), karten);
        VBox.setMargin(links.getChildren().get(2), new Insets(8, 0, 0, 0));
        HBox.setHgrow(links, Priority.ALWAYS);
        verlauf.setPrefWidth(320);
        verlauf.setMinWidth(320);
        verlauf.setMaxWidth(320);
        // so hoch wie die linke Spalte (Anfang Importfelder bis Ende Karten), nie höher: die Gruppen teilen sich die Höhe
        verlauf.setMinHeight(0);
        verlauf.setPrefHeight(0);
        HBox unten = new HBox(20, links, verlauf);
        // Runde 8: rechts im Kopf das Zahnrad: Was ist für dich gut? (Grenzen für Karten und Sätze)
        // Runde 10 (2.2): ein normaler Knopf mit Text statt eines kleinen Zahnrads
        javafx.scene.control.Button zahnrad = new javafx.scene.control.Button(Symbole.EINSTELLUNGEN + Sprache.t(" Ziele", " Goals"));
        zahnrad.setTooltip(TooltipFabrik.neu(Sprache.t("Festlegen, was für dich gut ist", "Set what is good for you")));
        zahnrad.setOnAction(e -> grenzenOeffnen());
        this.zahnrad = zahnrad;
        javafx.scene.layout.StackPane blickKopf = new javafx.scene.layout.StackPane(Formularbausteine.abschnittskopf(Sprache.t("Auf einen Blick", "At a glance")), zahnrad);
        javafx.scene.layout.StackPane.setAlignment(zahnrad, javafx.geometry.Pos.TOP_RIGHT);
        javafx.scene.layout.StackPane.setMargin(zahnrad, new Insets(8, 0, 0, 0));
        VBox hinweisBlock = new VBox(8, blickKopf, hinweise);
        setCenter(new VBox(16, hinweisBlock, unten));
        neuLaden();
    }

    private javafx.scene.control.Button zahnrad;

    private void grenzenOeffnen() {
        GrenzenFenster.zeigen(getScene() == null ? null : getScene().getWindow(), lifestyle, profilId, this::neuLaden);
    }

    /**
     * Runde 8: höchstens zwei Zeilen zu höchstens {@link #SPALTEN} Karten; die Karten verteilen sich gleichmäßig auf die Zeilen (6 = 3 + 3,
     * 5 = 3 + 2) und füllen jede Zeile ganz aus.
     */
    static List<Integer> zeilen(int karten) {
        int n = Math.min(karten, 2 * SPALTEN);
        if (n == 0) {
            return List.of();
        }
        int anzahl = (n + SPALTEN - 1) / SPALTEN;
        List<Integer> je = new java.util.ArrayList<>();
        for (int i = 0; i < anzahl; i++) {
            je.add(n / anzahl + (i < n % anzahl ? 1 : 0));
        }
        return je;
    }

    private static ColumnConstraints anteil(double prozent) {
        ColumnConstraints c = new ColumnConstraints();
        c.setPercentWidth(prozent);
        return c;
    }

    private GridPane importe() {
        Ablagefeld strava = feld("STRAVA", LifestyleImporte.LAUF_FORMATE, LifestyleImporte.LAUF_HILFE, LifestyleImporte.LAUF_ENDUNGEN);
        Ablagefeld apple = feld("APPLE HEALTH", LifestyleImporte.APPLE_FORMATE, LifestyleImporte.APPLE_HILFE, LifestyleImporte.APPLE_ENDUNGEN);
        Ablagefeld konto = feld(Sprache.t("KONTOAUSZÜGE", "BANK STATEMENTS"), LifestyleImporte.KONTO_FORMATE,
                Sprache.t("PDF oder CSV aus dem Online-Banking, auch mehrere auf einmal. Schon importierte Buchungen legt die App nicht doppelt an.",
                        "PDF or CSV from online banking, several at once. The app does not create entries it has already imported."),
                LifestyleImporte.KONTO_ENDUNGEN);
        GridPane zeile = new GridPane();
        zeile.setHgap(12);
        zeile.getColumnConstraints().addAll(anteil(100.0 / 3), anteil(100.0 / 3), anteil(100.0 / 3));
        zeile.addRow(0, strava, apple, konto);
        for (Ablagefeld f : List.of(strava, apple, konto)) {
            f.setMaxHeight(Double.MAX_VALUE);
            GridPane.setFillHeight(f, true);
        }
        return zeile;
    }

    /** Ein Ablagefeld der Übersicht; Fehler stehen am Feld, nach dem Import lädt die Übersicht neu. */
    private Ablagefeld feld(String was, String formate, String hilfe, List<String> endungen) {
        Ablagefeld[] feld = new Ablagefeld[1];
        Consumer<List<File>> ausfuehren = dateien -> {
            try {
                switch (was) {
                    case "STRAVA" -> {
                        LifestyleImporte.laeufeStarten(leben, profilId, dateien, feld[0], this::neuLaden);
                        return; // läuft im Hintergrund und lädt danach selbst neu
                    }
                    case "APPLE HEALTH" -> {
                        LifestyleImporte.appleHealthStarten(lifestyle, profilId, dateien.get(0), feld[0], this::neuLaden);
                        return; // läuft im Hintergrund und lädt danach selbst neu
                    }
                    default -> LifestyleImporte.kontoauszug(leben, profilId, dateien, frage -> LifestyleImporte.kontoFragen(leben, profilId, null, frage))
                            .ifPresent(k -> Statusband.zeigen(MeldungBox.Typ.ERFOLG, k.meldung()));
                }
                neuLaden();
            } catch (IllegalArgumentException falsch) {
                FehlerKonzept.amKnopf(falsch.getMessage(), feld[0]);
            }
        };
        feld[0] = new Ablagefeld(was, formate, endungen, () -> {
            String name = was.charAt(0) + was.substring(1).toLowerCase(Sprache.locale());
            List<File> dateien = LifestyleImporte.waehlen(this, Sprache.englisch() ? "Import " + name : name + " importieren", formate, endungen);
            if (!dateien.isEmpty()) {
                ausfuehren.accept(dateien);
            }
        }, ausfuehren).breit();
        javafx.scene.control.Tooltip.install(feld[0], TooltipFabrik.neu(hilfe));
        return feld[0];
    }

    void neuLaden() {
        LifestyleKennzahlen.Eingabe daten = lifestyle.uebersicht(profilId);
        karten.getChildren().clear();
        List<LifestyleKennzahlen.Karte> liste = LifestyleKennzahlen.karten(daten);
        for (int i = 0; i < liste.size(); i++) {
            karten.add(karte(liste.get(i), oeffnen), i % SPALTEN, i / SPALTEN);
        }
        hinweise.getChildren().clear();
        List<LifestyleKennzahlen.Hinweis> blick = new java.util.ArrayList<>(LifestyleKennzahlen.blick(daten));
        blick.addAll(0, lifestyle.budgetHinweise(profilId)); // nur bei überschrittenem Budget, sonst nichts
        if (de.studienplaner.service.AppBereiche.sichtbar(Navigationsziel.ARBEIT_EINSAETZE)) {
            blick.addAll(0, lifestyle.arbeitHinweise(profilId)); // Runde 9 (F2): wichtig, daher zuerst
        }
        if (blick.isEmpty()) {
            hinweise.getChildren().add(Formularbausteine.grauerText(Sprache.t("Noch nichts Besonderes. Je mehr du einträgst, desto mehr sagt die Übersicht.",
                    "Nothing special yet. The more you enter, the more the overview tells you.")));
        }
        int naechste = 0;
        for (int anzahl : zeilen(blick.size())) {
            HBox zeile = new HBox(12);
            for (int i = 0; i < anzahl; i++) {
                VBox karte = blickKarte(blick.get(naechste++), oeffnen);
                karte.setPrefWidth(0); // gleich breit, egal wie lang der Satz ist
                HBox.setHgrow(karte, Priority.ALWAYS);
                zeile.getChildren().add(karte);
            }
            hinweise.getChildren().add(zeile);
        }
        verlauf.getChildren().setAll(Formularbausteine.abschnittskopf(Sprache.t("Zuletzt importiert", "Recently imported")));
        Map<String, List<ImportVerlauf.Eintrag>> gruppen = ImportVerlauf.jeGruppe(leben.importVerlauf(profilId), GRUPPEN,
                List.of(STRAVA, APPLE, KONTO), JE_GRUPPE);
        gruppen.forEach((name, eintraege) -> {
            if (ImportVerlauf.WEITERE.equals(name)) {
                return; // Training und Ernährung aus CSV stehen auf ihren Seiten; hier nur die drei Felder links
            }
            VBox box = new VBox(4);
            VBox.setVgrow(box, Priority.ALWAYS);
            box.setMinHeight(0);
            box.getStyleClass().add("import-gruppe");
            Label titel = new Label((KONTO.equals(name) ? Sprache.t(name, "Bank statements") : name).toUpperCase(Sprache.locale()));
            titel.getStyleClass().add("import-gruppe-titel");
            box.getChildren().add(titel);
            if (eintraege.isEmpty()) {
                box.getChildren().add(Formularbausteine.grauerText(Sprache.t("Noch nichts importiert.", "Nothing imported yet.")));
            }
            for (ImportVerlauf.Eintrag e : eintraege) {
                box.getChildren().add(LebenBausteine.importZeile(e.titel(), e.zeitraum(), ImportVerlauf.wann(e.zeit(), leben.jetzt()),
                        e.text() + Sprache.t("\nHinzugefügt am ", "\nAdded on ") + e.zeit().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm"))));
            }
            verlauf.getChildren().add(box);
        });
    }

    /** Eine Hinweis-Karte: Symbol und Thema oben (Farbe nach Art, nie nur Farbe), darunter der Satz; Klick führt zum Thema. */
    static VBox blickKarte(LifestyleKennzahlen.Hinweis h, Consumer<Navigationsziel> oeffnen) {
        String art = h.art().name().toLowerCase(java.util.Locale.ROOT);
        Label symbol = new Label(switch (h.art()) {
            case GUT -> Symbole.ERLEDIGT;
            case ACHTUNG -> "!";
            case INFO -> "i";
        });
        symbol.getStyleClass().addAll("blick-symbol", "blick-symbol-" + art);
        Label titel = new Label(h.titel().toUpperCase(java.util.Locale.GERMAN));
        titel.getStyleClass().add("lifestyle-karte-titel");
        HBox kopf = new HBox(8, symbol, titel);
        kopf.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        Label text = new Label(h.text());
        text.setWrapText(true);
        text.setMinHeight(Region.USE_PREF_SIZE); // nie „…“: die Sätze sind kurz (LifestyleKennzahlen.BLICK_MAX)
        text.getStyleClass().add("blick-text");
        VBox box = new VBox(4, kopf, text);
        box.getStyleClass().addAll("blick-karte", "blick-" + art);
        box.setMaxWidth(Double.MAX_VALUE);
        box.setMaxHeight(Double.MAX_VALUE);
        box.setFocusTraversable(true);
        GridPane.setFillHeight(box, true);
        box.setOnMouseClicked(e -> oeffnen.accept(h.ziel()));
        box.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                oeffnen.accept(h.ziel());
            }
        });
        javafx.scene.control.Tooltip.install(box, TooltipFabrik.geteilt(h.titel() + Sprache.t(" öffnen", " – open")));
        return box;
    }

    static VBox karte(LifestyleKennzahlen.Karte k, Consumer<Navigationsziel> oeffnen) {
        Label titel = new Label(k.titel().toUpperCase(java.util.Locale.GERMAN));
        titel.getStyleClass().add("lifestyle-karte-titel");
        Label wert = new Label(k.wert());
        wert.getStyleClass().add("lifestyle-karte-wert");
        wert.setMinWidth(Region.USE_PREF_SIZE);
        Label zeile = new Label(k.aenderung() == null ? " " : k.aenderung());
        zeile.getStyleClass().add("lifestyle-karte-aenderung");
        String klasse = LebenBausteine.tendenzKlasse(k.tendenz());
        if (klasse != null) {
            zeile.getStyleClass().add(klasse);
        }
        VBox box = new VBox(2, titel, wert, zeile);
        box.getStyleClass().add("lifestyle-karte");
        box.setMaxWidth(Double.MAX_VALUE);
        box.setMaxHeight(Double.MAX_VALUE);
        box.setFocusTraversable(true);
        GridPane.setHgrow(box, Priority.ALWAYS);
        GridPane.setFillHeight(box, true);
        box.setOnMouseClicked(e -> oeffnen.accept(k.ziel()));
        box.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                oeffnen.accept(k.ziel());
            }
        });
        javafx.scene.control.Tooltip.install(box, TooltipFabrik.geteilt(k.erklaerung() + Sprache.t(" Klick öffnet ", " Click to open ") + k.titel() + "."));
        return box;
    }

    GridPane kartenFuerTest() {
        return karten;
    }

    VBox hinweiseFuerTest() {
        return hinweise;
    }

    javafx.scene.control.Button zahnradFuerTest() {
        return zahnrad;
    }

    VBox verlaufFuerTest() {
        return verlauf;
    }
}
