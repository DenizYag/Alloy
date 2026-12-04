package de.studienplaner.ui;

import de.studienplaner.service.Sprache;
import de.studienplaner.service.FensterText;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.BudgetRechnung;
import de.studienplaner.service.LebenService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Monatsbudget je Ausgaben-Kategorie (Finanzen › Einnahmen und Ausgaben, Knopf „Budgets“), gebaut wie {@link KontenFenster}: ein Feld je
 * Kategorie, leer = kein Budget. Speichern gesperrt, solange ein Betrag unlesbar oder unmöglich ist; prüfen und speichern tut {@link LebenService}.
 */
final class BudgetFenster {

    /** So viele Kategorien stehen in einer Spalte, danach beginnt die zweite (das Fenster bleibt ohne Scrollen). */
    static final int JE_SPALTE = 12;

    private final Stage fenster = new Stage();
    private final LebenService dienst;
    private final Long profilId;
    private final Runnable gespeichert;
    private final Map<String, TextField> felder = new LinkedHashMap<>();
    private final Formularbausteine.GrundKnopf speichern;
    private String ausgang;

    private BudgetFenster(LebenService dienst, Long profilId, Runnable gespeichert) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.gespeichert = gespeichert;
        Button knopf = new Button(FensterText.SPEICHERN);
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> speichern());
        speichern = new Formularbausteine.GrundKnopf(knopf);
    }

    static BudgetFenster zeigen(Window besitzer, LebenService dienst, Long profilId, Runnable gespeichert) {
        BudgetFenster f = new BudgetFenster(dienst, profilId, gespeichert);
        f.aufbauen(besitzer);
        f.fenster.show();
        return f;
    }

    static BudgetFenster fuerTest(LebenService dienst, Long profilId, Runnable gespeichert) {
        BudgetFenster f = new BudgetFenster(dienst, profilId, gespeichert);
        f.aufbauen(null);
        return f;
    }

    private void aufbauen(Window besitzer) {
        GridPane raster = new GridPane();
        raster.setHgap(8);
        raster.setVgap(8);
        int i = 0;
        for (Map.Entry<String, BigDecimal> e : dienst.budgets(profilId).entrySet()) {
            TextField f = new TextField(e.getValue() == null ? "" : Formularbausteine.geldText(e.getValue().toPlainString()).orElse(""));
            f.setPromptText(Sprache.t("kein Budget", "no budget"));
            Formularbausteine.geldFeld(f);
            Formularbausteine.feldBreite(f, Formularbausteine.Feldbreite.MITTEL);
            f.textProperty().addListener((o, a, n) -> pruefen());
            felder.put(e.getKey(), f);
            Label name = new Label(e.getKey());
            name.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            raster.add(name, i / JE_SPALTE * 2, i % JE_SPALTE);
            raster.add(f, i / JE_SPALTE * 2 + 1, i % JE_SPALTE);
            i++;
        }
        Button abbrechen = new Button(FensterText.ABBRECHEN);
        abbrechen.setOnAction(e -> schliessenFragen());
        HBox knoepfe = new HBox(8, speichern, abbrechen);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        VBox inhalt = new VBox(12, Formularbausteine.ueberschrift(Sprache.t("Budget je Monat", "Budget per month")),
                Formularbausteine.grauerText(Sprache.t("Wie viel willst du je Monat höchstens ausgeben (€)? Leer heißt: kein Budget. Ab 90 % zeigt die Seite "
                        + "einen Hinweis, darüber ein Warnzeichen.", "How much do you want to spend at most per month (€)? Empty means: no budget. From 90 % the page shows "
                        + "a notice, above that a warning sign.")), raster, knoepfe);
        inhalt.setPadding(new Insets(16));
        inhalt.setPrefWidth(felder.size() > JE_SPALTE ? 640 : 420);
        Scene szene = new Scene(new StackPane(inhalt, Sprechblase.installieren()));
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        fenster.setTitle(Sprache.t("Budgets", "Budgets"));
        fenster.setResizable(false);
        fenster.setOnCloseRequest(e -> {
            e.consume();
            schliessenFragen();
        });
        if (besitzer != null) {
            fenster.initOwner(besitzer);
            fenster.initModality(Modality.WINDOW_MODAL);
        }
        ausgang = stand();
        pruefen();
    }

    /** Die Budgets aus den Feldern; leer, wenn ein Feld unlesbar ist. */
    private Optional<Map<String, BigDecimal>> gelesen() {
        Map<String, BigDecimal> budgets = new LinkedHashMap<>();
        try {
            felder.forEach((k, f) -> budgets.put(k, ArbeitRechnung.betragLesen(f.getText())));
        } catch (IllegalArgumentException unlesbar) {
            return Optional.empty();
        }
        return Optional.of(budgets);
    }

    private void pruefen() {
        Optional<Map<String, BigDecimal>> b = gelesen();
        speichern.setFehler(b.isEmpty() ? Sprache.t("Gib jedes Budget als Betrag ein, zum Beispiel 250,00, oder lass das Feld leer.", "Enter each budget as an amount, for example 250.00, or leave the field empty.")
                : b.get().values().stream().map(BudgetRechnung::fehler).flatMap(Optional::stream).findFirst().orElse(null));
    }

    private String stand() {
        StringBuilder s = new StringBuilder();
        felder.forEach((k, f) -> s.append(k).append('=').append(f.getText()).append('|'));
        return s.toString();
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang);
    }

    boolean speichern() {
        String fehler = speichern.fehler();
        if (fehler != null) {
            FehlerKonzept.amKnopf(fehler, speichern);
            return false;
        }
        dienst.budgetsSetzen(profilId, gelesen().orElseThrow());
        ausgang = stand();
        fenster.close();
        gespeichert.run();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.t("Budgets gespeichert.", "Budgets saved."));
        return true;
    }

    private void schliessenFragen() {
        if (FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, () -> ausgang = stand()).weiter()) {
            fenster.close();
        }
    }

    Stage fensterFuerTest() {
        return fenster;
    }

    TextField feldFuerTest(String kategorie) {
        return felder.get(kategorie);
    }

    String fehlerFuerTest() {
        return speichern.fehler();
    }
}
