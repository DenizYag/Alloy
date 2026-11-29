package de.studienplaner.ui;

import de.studienplaner.service.DoppelteVersucheText;
import de.studienplaner.service.DoppelteVersucheZeile;
import de.studienplaner.service.ModulService;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Das Fenster "Doppelte Versuche" in der Klausurübersicht: eine Vorschau (Tabelle) der Versuche, die mit gleichem Modul, gleichem Tag und gleichem
 * Termin in zwei Semestern stehen. "Doppelte löschen" löscht nur die löschbaren Doppelten, erst nach Klick und Bestätigung und erst nach einer
 * Sicherung; nie automatisch. Die Erkennung steht in {@code DoppelteVersuche}, das Löschen im {@code ModulService}; hier ist nur die Oberfläche.
 */
final class DoppelteVersucheDialog {

    private final ModulService service;
    private final Long profilId;
    private final Supplier<Optional<String>> sicherung;
    private final Runnable nachLoeschen;
    private final TableView<DoppelteVersucheZeile> tabelle = new TableView<>();
    private final Button loeschen = new Button(DoppelteVersucheText.LOESCHEN);
    private final Formularbausteine.GrundKnopf loeschenGrund = new Formularbausteine.GrundKnopf(loeschen);
    private final Stage fenster = new Stage();

    private DoppelteVersucheDialog(ModulService service, Long profilId, Supplier<Optional<String>> sicherung, Runnable nachLoeschen) {
        this.service = service;
        this.profilId = profilId;
        this.sicherung = sicherung;
        this.nachLoeschen = nachLoeschen;
    }

    /**
     * Öffnet das Fenster.
     *
     * @param sicherung schreibt die Sicherung vor dem Löschen und gibt ihren Namen zurück; leer = gescheitert (dann wird nichts gelöscht)
     * @param nachLoeschen läuft nach dem Löschen (die Klausurübersicht lädt neu)
     */
    static DoppelteVersucheDialog zeigen(Window besitzer, ModulService service, Long profilId, Supplier<Optional<String>> sicherung,
                                         Runnable nachLoeschen) {
        DoppelteVersucheDialog dialog = new DoppelteVersucheDialog(service, profilId, sicherung, nachLoeschen);
        dialog.aufbauen(besitzer);
        fensterZeigen(dialog);
        return dialog;
    }

    private static void fensterZeigen(DoppelteVersucheDialog dialog) {
        dialog.fenster.show();
    }

    private void aufbauen(Window besitzer) {
        Label erklaerung = new Label(DoppelteVersucheText.ERKLAERUNG);
        erklaerung.setWrapText(true);
        erklaerung.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE); // sonst kürzt der Umbruch den Satz auf eine Zeile mit "..."
        tabelle.getColumns().add(spalte(DoppelteVersucheText.SPALTE_MODUL, 260, DoppelteVersucheZeile::modul));
        tabelle.getColumns().add(spalte(DoppelteVersucheText.SPALTE_TAG, 95, DoppelteVersucheZeile::tag));
        tabelle.getColumns().add(spalte(DoppelteVersucheText.SPALTE_BEHALTEN, 190, DoppelteVersucheZeile::behalten));
        tabelle.getColumns().add(spalte(DoppelteVersucheText.SPALTE_DOPPELT, 190, DoppelteVersucheZeile::doppelt));
        TableColumn<DoppelteVersucheZeile, String> hinweis = spalte(DoppelteVersucheText.SPALTE_HINWEIS, 190, DoppelteVersucheZeile::hinweis);
        hinweis.setCellFactory(spalte -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                DoppelteVersucheZeile zeile = leer || getTableRow() == null ? null : getTableRow().getItem();
                pseudoClassStateChanged(Formularbausteine.WARNFELD, zeile != null && !zeile.loeschbar()); // orange: bitte selbst prüfen
            }
        });
        tabelle.getColumns().add(hinweis);
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.setPlaceholder(new Label(DoppelteVersucheText.NICHTS_MARKIERT));
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        loeschenGrund.setHinweis(DoppelteVersucheText.LOESCHEN_TIPP);
        loeschen.setOnAction(event -> loeschenFragen());
        Button schliessen = new Button(DoppelteVersucheText.SCHLIESSEN);
        schliessen.setOnAction(event -> fenster.close());
        HBox knoepfe = new HBox(10, loeschenGrund, schliessen);
        knoepfe.setAlignment(Pos.CENTER_LEFT);

        VBox wurzel = new VBox(10, erklaerung, tabelle, knoepfe);
        wurzel.setPadding(new Insets(15));
        // eigene Blasenebene: Der Fehler "keine Sicherung" steht als Blase am Knopf, nie im Statusband des Hauptfensters
        Scene szene = new Scene(new javafx.scene.layout.StackPane(wurzel, Sprechblase.installieren()), 1000, 420);
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        fenster.setTitle(DoppelteVersucheText.TITEL);
        fenster.initOwner(besitzer);
        fenster.initModality(Modality.WINDOW_MODAL);
        neuLaden();
    }

    private static TableColumn<DoppelteVersucheZeile, String> spalte(String titel, double breite,
                                                                    java.util.function.Function<DoppelteVersucheZeile, String> wert) {
        TableColumn<DoppelteVersucheZeile, String> s = new TableColumn<>(titel);
        s.setCellValueFactory(z -> new ReadOnlyStringWrapper(wert.apply(z.getValue())));
        s.setMinWidth(breite);
        s.setPrefWidth(breite);
        s.setSortable(false);
        s.setReorderable(false);
        return s;
    }

    /** Lädt die Vorschau neu; der Löschen-Knopf ist nur aktiv, wenn es löschbare Doppelte gibt. */
    private void neuLaden() {
        List<DoppelteVersucheZeile> zeilen = service.doppelteVersuche(profilId);
        tabelle.getItems().setAll(zeilen);
        long loeschbar = zeilen.stream().filter(DoppelteVersucheZeile::loeschbar).count();
        loeschenGrund.setGrund(loeschbar == 0 ? DoppelteVersucheText.NICHTS_MARKIERT : null);
    }

    /** Frage, dann Sicherung, dann Löschen. Scheitert die Sicherung, wird nichts gelöscht. */
    private void loeschenFragen() {
        List<Long> ids = tabelle.getItems().stream().filter(DoppelteVersucheZeile::loeschbar).map(DoppelteVersucheZeile::versuchId).toList();
        if (ids.isEmpty() || !Formularbausteine.bestaetigen(DoppelteVersucheText.frage(ids.size()),
                DoppelteVersucheText.LOESCHEN, "Abbrechen", true)) {
            return;
        }
        Optional<String> gesichert = sicherung.get();
        if (gesichert.isEmpty()) {
            FehlerKonzept.amKnopf(DoppelteVersucheText.SICHERUNG_FEHLT, loeschen);
            return;
        }
        int[] weg = new int[1];
        LoeschSchutz.ausfuehren(() -> weg[0] = service.doppelteVersucheLoeschen(profilId, ids));
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, DoppelteVersucheText.ergebnis(weg[0], gesichert.get()));
        neuLaden();
        nachLoeschen.run();
    }

    // ---------- für Tests ----------

    List<DoppelteVersucheZeile> zeilenFuerTest() {
        return List.copyOf(tabelle.getItems());
    }

    boolean loeschenGesperrtFuerTest() {
        return loeschen.isDisabled();
    }

    Stage fensterFuerTest() {
        return fenster;
    }
}
