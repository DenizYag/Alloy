package de.studienplaner.ui;

import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.JobService.KontoGruppe;
import de.studienplaner.service.Stundenkonto;
import de.studienplaner.service.Stundenkonto.Monat;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.YearMonth;
import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.abschnittskopf;

/**
 * Der Block "STUNDENKONTO" (rechtes Feld der Job-Profile) und die kleinen Konto-Gruppen in der Statistik der Einsätze.
 * Hier wird nichts berechnet: Alle Zahlen kommen fertig aus {@link Stundenkonto}. Plus steht mit "+" und grünem Wert,
 * Minus mit dem echten Minuszeichen "−" und gedämpftem Rot, Null neutral: Das Vorzeichen steht immer auch als Zeichen da
 * (nie nur Farbe). Die Klassen konto-plus, konto-minus und konto-null stehen in studienplaner.css.
 */
final class StundenkontoBlock {

    /** Spaltenbreiten der Liste: Monat | Soll | Ist | Saldo | Konto | ✎ (zusammen so breit, dass nichts scrollt). */
    private static final double[] SPALTEN = {56, 44, 44, 54, 56, 20};

    static final String HINWEIS = "Das Stundenkonto zeigt nur Plus und Minus; dein Gehalt wird nie durch Minusstunden gekürzt.";

    private StundenkontoBlock() {
    }

    /** Ein Wert mit Vorzeichen in der passenden Farbe, z. B. "+2,50 h" (grün) oder "−3,00 h" (gedämpftes Rot). */
    static Label wert(int minuten, boolean mitEinheit, String vorsatz) {
        Label label = new Label(vorsatz + (mitEinheit ? Stundenkonto.vorzeichenText(minuten)
                : Stundenkonto.vorzeichenZahl(minuten)));
        label.getStyleClass().add(switch (Stundenkonto.vorzeichen(minuten)) {
            case PLUS -> "konto-plus";
            case MINUS -> "konto-minus";
            case NULL -> "konto-null";
        });
        return label;
    }

    private static HBox zeile(String name, Node wert) {
        Label links = new Label(name);
        links.setWrapText(true);
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox zeile = new HBox(6, links, abstand, wert);
        zeile.setAlignment(Pos.CENTER_LEFT);
        return zeile;
    }

    private static Label fett(Label label) {
        label.setStyle("-fx-font-weight: bold;");
        return label;
    }

    private static String kurz(YearMonth monat) {
        return ArbeitRechnung.monatName(monat.getMonth()).substring(0, 3) + " " + monat.getYear();
    }

    // ---------- Block der Job-Profile ----------

    /**
     * Der Block mit Kontostand, Soll pro Monat, dem laufenden Monat und der Liste der Monate (neueste zuerst). Nur die Liste
     * scrollt, wenn es viele Monate gibt; sie nimmt den freien Platz des rechten Feldes.
     *
     * @param korrektur ✎ in der Zeile eines Monats: öffnet das Korrektur-Formular
     */
    static VBox block(Stundenkonto.Ergebnis konto, Consumer<YearMonth> korrektur) {
        VBox box = new VBox(4);
        box.getChildren().add(abschnittskopf("Stundenkonto"));
        Label stand = wert(konto.kontostandMinuten(), true, "");
        stand.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");
        StatusSymbol.hinweisAn(stand, "Startsaldo plus die Salden aller abgeschlossenen Monate.");
        box.getChildren().add(zeile("Kontostand", stand));
        box.getChildren().add(TrackerRechts.zeile("Soll pro Monat", Stundenkonto.stundenText(konto.sollProMonatMinuten())));
        Monat laufend = konto.laufend();
        if (laufend != null) {
            box.getChildren().add(TrackerRechts.zeile("Ist bisher (" + kurz(laufend.monat()) + ")",
                    Stundenkonto.stundenText(laufend.istMinuten())));
            box.getChildren().add(zeile("Voraussichtlich", wert(laufend.voraussichtlichMinuten(), true, "")));
            box.getChildren().add(zeile("Kontostand voraussichtlich zum Monatsende",
                    wert(konto.kontoVoraussichtlichMinuten(), true, "")));
        }
        box.getChildren().add(kopfzeile());
        VBox liste = new VBox(2);
        if (konto.monate().isEmpty()) {
            liste.getChildren().add(TrackerRechts.hinweis("Noch kein Monat seit dem Beginn."));
        }
        for (Monat m : konto.monate()) {
            liste.getChildren().add(monatsZeile(m, korrektur));
        }
        ScrollPane scroll = new ScrollPane(liste);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setMinHeight(60);
        scroll.setPrefHeight(150);
        scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        box.getChildren().add(scroll);
        box.getChildren().add(Formularbausteine.infoZeile(HINWEIS));
        VBox.setVgrow(box, Priority.ALWAYS);
        return box;
    }

    private static GridPane raster() {
        GridPane raster = new GridPane();
        raster.setHgap(2);
        for (double breite : SPALTEN) {
            ColumnConstraints spalte = new ColumnConstraints(breite, breite, breite);
            raster.getColumnConstraints().add(spalte);
        }
        return raster;
    }

    private static Node kopfzeile() {
        GridPane raster = raster();
        String[][] koepfe = {{"Monat", null}, {"Soll", "Stunden, die du in diesem Monat arbeiten sollst"},
                {"Ist", "Gearbeitete Stunden (ohne Ausgefallen)"}, {"Saldo", "Ist minus Soll"},
                {"Konto", "Summe aller Salden bis einschließlich dieses Monats"}};
        for (int i = 0; i < koepfe.length; i++) {
            Label kopf = new Label(koepfe[i][0]);
            kopf.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #546E7A;");
            kopf.setMaxWidth(Double.MAX_VALUE);
            kopf.setAlignment(i == 0 ? Pos.CENTER_LEFT : Pos.CENTER_RIGHT);
            if (koepfe[i][1] != null) {
                StatusSymbol.hinweisAn(kopf, koepfe[i][1]);
            }
            raster.add(kopf, i, 0);
        }
        return raster;
    }

    private static Node monatsZeile(Monat m, Consumer<YearMonth> korrektur) {
        GridPane raster = raster();
        raster.setPadding(new Insets(1, 0, 1, 0));
        VBox monat = new VBox(0, zelleText(kurz(m.monat()), false));
        if (m.laufend()) {
            Label laufend = new Label("laufend");
            laufend.setStyle("-fx-font-size: 10px; -fx-text-fill: #1976D2;");
            monat.getChildren().add(laufend);
            raster.setStyle("-fx-background-color: #E3F2FD; -fx-background-radius: 3;");
        }
        raster.add(monat, 0, 0);
        raster.add(rechts(zelleText(Stundenkonto.zahl(m.sollMinuten()), false)), 1, 0);
        raster.add(rechts(zelleText(Stundenkonto.zahl(m.istMinuten()), false)), 2, 0);
        // Im laufenden Monat stehen Saldo und Konto voraussichtlich zum Monatsende ("≈").
        int saldo = m.laufend() ? m.voraussichtlichMinuten() : m.saldoMinuten();
        Label saldoLabel = wert(saldo, false, m.laufend() ? "≈ " : "");
        Label kontoLabel = wert(m.kontoMinuten(), false, m.laufend() ? "≈ " : "");
        String zusatz = m.korrekturMinuten() == 0 ? "" : "\nKorrektur " + Stundenkonto.vorzeichenText(m.korrekturMinuten());
        StatusSymbol.hinweisAn(saldoLabel, (m.laufend() ? "Voraussichtlich zum Monatsende (Ist bisher plus geplante Einsätze)"
                : "Ist minus Soll plus Korrektur") + zusatz);
        if (m.laufend()) {
            StatusSymbol.hinweisAn(kontoLabel, "Kontostand voraussichtlich zum Monatsende");
        }
        raster.add(rechts(zelleSchrift(saldoLabel)), 3, 0);
        raster.add(rechts(zelleSchrift(kontoLabel)), 4, 0);
        Label stift = new Label("✎");
        stift.setStyle("-fx-text-fill: " + Formularbausteine.SYMBOL_GRAU + "; -fx-cursor: hand;");
        StatusSymbol.hinweisAn(stift, "Korrektur für " + ArbeitRechnung.monatText(m.monat())
                + " (z. B. Urlaub oder Krankheit)");
        stift.setOnMouseClicked(event -> {
            korrektur.accept(m.monat());
            event.consume();
        });
        raster.add(stift, 5, 0);
        return raster;
    }

    private static Label zelleText(String text, boolean fett) {
        Label label = new Label(text);
        label.setStyle("-fx-font-size: 11px;" + (fett ? " -fx-font-weight: bold;" : ""));
        return label;
    }

    private static Label zelleSchrift(Label label) {
        label.setStyle("-fx-font-size: 11px;");
        return label;
    }

    private static Node rechts(Label label) {
        label.setMaxWidth(Double.MAX_VALUE);
        label.setAlignment(Pos.CENTER_RIGHT);
        return label;
    }

    // ---------- Gruppen in der Statistik der Einsätze ----------

    /**
     * Eine kleine Gruppe je Job-Profil unter STUNDEN: Soll und Ist des gewählten Monats, bei einem abgeschlossenen Monat sein
     * Saldo, beim laufenden "Voraussichtlich", bei einem künftigen nur das Soll, dazu der Kontostand (abgeschlossene Monate).
     */
    static VBox gruppe(KontoGruppe g) {
        VBox box = new VBox(2);
        Label name = new Label("Stundenkonto · " + g.jobName());
        name.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #546E7A;");
        name.setWrapText(true);
        VBox.setMargin(name, new Insets(6, 0, 0, 0));
        box.getChildren().add(name);
        box.getChildren().add(TrackerRechts.zeile("Soll", Stundenkonto.stundenText(g.sollMinuten())));
        switch (g.art()) {
            case ABGESCHLOSSEN -> {
                box.getChildren().add(TrackerRechts.zeile("Ist", Stundenkonto.stundenText(g.istMinuten())));
                box.getChildren().add(zeile("Saldo", wert(g.saldoMinuten(), true, "")));
            }
            case LAUFEND -> {
                box.getChildren().add(TrackerRechts.zeile("Ist bisher", Stundenkonto.stundenText(g.istMinuten())));
                box.getChildren().add(zeile("Voraussichtlich", wert(g.saldoMinuten(), true, "")));
            }
            case ZUKUNFT -> {
                // Ein künftiger Monat hat noch kein Ist und keinen Saldo.
            }
        }
        box.getChildren().add(zeile("Kontostand", fett(wert(g.kontostandMinuten(), true, ""))));
        return box;
    }
}
