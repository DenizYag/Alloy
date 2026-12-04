package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.FensterText;
import de.studienplaner.service.EntwurfText;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.SemesterplanService;
import de.studienplaner.service.SemesterplanText;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;

/**
 * Die Seite Semester-Planer: alle Semesterpläne des Profils (mehrere je Semester, einer davon aktiv). „Neuer Semesterplan“ öffnet den Ablauf,
 * Doppelklick oder ✎ öffnet einen Plan, ✕ löscht ihn mit Rückfrage. Unter der Tabelle: aktivieren bzw. „Nicht mehr aktiv“.
 */
final class SemesterplanSeite extends BorderPane {

    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final Supplier<List<SemesterplanService.PlanZeile>> plaene;
    private final Consumer<SemesterplanService.PlanZeile> loeschen;
    private final Consumer<SemesterplanService.PlanZeile> deaktivieren;
    private final TableView<SemesterplanService.PlanZeile> tabelle = new TableView<>();
    private final Formularbausteine.GrundKnopf oeffnenKnopf;
    private final Formularbausteine.GrundKnopf deaktivierenKnopf;
    private final Consumer<SemesterplanService.PlanZeile> oeffnen;
    static Function<String, Boolean> loeschenFrage = name -> Formularbausteine.loeschen(de.studienplaner.service.DialogFrage.kurz(
            EntwurfText.semesterplanLoeschenTitel(name), EntwurfText.SEMESTERPLAN_LOESCHEN_TEXT));

    SemesterplanSeite(Supplier<List<SemesterplanService.PlanZeile>> plaene, IntFunction<String> semesterName, Runnable neu,
                      Consumer<SemesterplanService.PlanZeile> oeffnen, Consumer<SemesterplanService.PlanZeile> loeschen,
                      Consumer<SemesterplanService.PlanZeile> deaktivieren) {
        this.plaene = plaene;
        this.oeffnen = oeffnen;
        this.loeschen = loeschen;
        this.deaktivieren = deaktivieren;
        setPadding(new Insets(15));

        TableColumn<SemesterplanService.PlanZeile, String> name = Formularbausteine.spalte(Sprache.t("Name", "Name"), SemesterplanService.PlanZeile::name);
        TableColumn<SemesterplanService.PlanZeile, String> semester = Formularbausteine.spalte(Sprache.t("Semester", "Semester"), p -> semesterName.apply(p.semester()));
        TableColumn<SemesterplanService.PlanZeile, String> module = Formularbausteine.spalte(Sprache.t("Module", "Modules"),p -> String.valueOf(p.module()));
        TableColumn<SemesterplanService.PlanZeile, String> lp = Formularbausteine.spalte(Leistungseinheit.name(), p -> String.valueOf(p.lp()));
        TableColumn<SemesterplanService.PlanZeile, String> status = Formularbausteine.spalte(Sprache.t("Status", "Status"),
                p -> p.aktiv() ? SemesterplanText.AKTIV : SemesterplanText.ENTWURF);
        TableColumn<SemesterplanService.PlanZeile, String> zuletzt = Formularbausteine.spalte(Sprache.t("Zuletzt", "Last"),p -> p.zuletzt() == null ? "–" : ZEIT.format(p.zuletzt()));
        tabelle.getColumns().add(name);
        tabelle.getColumns().add(semester);
        tabelle.getColumns().add(module);
        tabelle.getColumns().add(lp);
        tabelle.getColumns().add(status);
        tabelle.getColumns().add(zuletzt);
        tabelle.getColumns().add(Formularbausteine.<SemesterplanService.PlanZeile>aktionsSpalte(oeffnen, this::planLoeschen));
        Formularbausteine.spaltenBreiten(tabelle);
        double[] breiten = {160, 80, 60, 110, 140};
        List<TableColumn<SemesterplanService.PlanZeile, String>> feste = List.of(semester, module, lp, status, zuletzt);
        for (int i = 0; i < feste.size(); i++) {
            feste.get(i).setMinWidth(breiten[i]);
            feste.get(i).setPrefWidth(breiten[i]);
            feste.get(i).setMaxWidth(breiten[i]);
        }
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.setRowFactory(t -> {
            TableRow<SemesterplanService.PlanZeile> zeile = new TableRow<>();
            zeile.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !zeile.isEmpty()) {
                    oeffnen.accept(zeile.getItem());
                }
            });
            return zeile;
        });
        Button leerNeu = new Button(SemesterplanText.NEU);
        leerNeu.getStyleClass().add("hauptknopf");
        leerNeu.setOnAction(e -> neu.run());
        VBox leer = new VBox(8, Formularbausteine.beschriftung(SemesterplanText.LEER), leerNeu);
        leer.setAlignment(Pos.CENTER);
        tabelle.setPlaceholder(leer);

        Button neuKnopf = new Button(SemesterplanText.NEU);
        neuKnopf.getStyleClass().add("hauptknopf");
        neuKnopf.setOnAction(e -> neu.run());
        Button oeffnenButton = new Button(FensterText.OEFFNEN);
        oeffnenButton.setOnAction(e -> {
            SemesterplanService.PlanZeile p = tabelle.getSelectionModel().getSelectedItem();
            if (p != null) {
                oeffnen.accept(p);
            }
        });
        oeffnenKnopf = new Formularbausteine.GrundKnopf(oeffnenButton);
        Button deaktivierenButton = new Button(SemesterplanText.DEAKTIVIEREN);
        deaktivierenButton.setOnAction(e -> {
            SemesterplanService.PlanZeile p = tabelle.getSelectionModel().getSelectedItem();
            if (p != null && p.aktiv()) {
                deaktivieren.accept(p);
                neuLaden();
            }
        });
        deaktivierenKnopf = new Formularbausteine.GrundKnopf(deaktivierenButton);
        HBox knoepfe = new HBox(8, neuKnopf, oeffnenKnopf, deaktivierenKnopf);
        VBox mitte = new VBox(8, Formularbausteine.ueberschrift(SemesterplanText.TITEL), tabelle, knoepfe);
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        setCenter(mitte);
        tabelle.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> knoepfeAbgleichen());
        neuLaden();
    }

    void neuLaden() {
        tabelle.setItems(FXCollections.observableArrayList(plaene.get()));
        knoepfeAbgleichen();
    }

    private void knoepfeAbgleichen() {
        SemesterplanService.PlanZeile p = tabelle.getSelectionModel().getSelectedItem();
        oeffnenKnopf.setGrund(p == null ? Sprache.t("Wähle einen Plan.", "Choose a plan.") : null);
        deaktivierenKnopf.setGrund(p == null ? Sprache.t("Wähle einen Plan.", "Choose a plan.")
                : !p.aktiv() ? Sprache.t("Der Plan ist nicht aktiv.", "The plan is not active.") : null);
    }

    private void planLoeschen(SemesterplanService.PlanZeile p) {
        if (Boolean.TRUE.equals(loeschenFrage.apply(p.name()))) {
            loeschen.accept(p);
            neuLaden();
        }
    }

    TableView<SemesterplanService.PlanZeile> tabelleFuerTest() {
        return tabelle;
    }
}
