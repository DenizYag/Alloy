package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Korrektheit der Maßnahmen gegen den langsamen Menüwechsel: geteilte Tooltips (gleicher Text, gleiche Instanz, Text ändert sich nie), der Chip in
 * der Tabellenzelle (bleibt bei gleichem Inhalt, zeigt Änderungen SOFORT), die Verlassen-Prüfung ohne Datenbankzugriff, das Aufwärmen. Ohne Datenbank.
 */
@Tag("ui")
class LeistungsMassnahmenTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    private static <T> T fx(Callable<T> aufgabe) throws Exception {
        CompletableFuture<T> ergebnis = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ergebnis.complete(aufgabe.call());
            } catch (Throwable fehler) {
                ergebnis.completeExceptionally(fehler);
            }
        });
        return ergebnis.get(60, TimeUnit.SECONDS);
    }

    // ---------- geteilte Tooltips ----------

    @Test
    void gleicherTextGibtDenselbenTooltipAndererTextEinenAnderenUndNeuBleibtEigen() throws Exception {
        fx(() -> {
            Tooltip a = TooltipFabrik.geteilt("Bearbeiten");
            assertThat(TooltipFabrik.geteilt("Bearbeiten")).as("gleicher Text, gleiche Instanz").isSameAs(a);
            assertThat(TooltipFabrik.geteilt("Löschen")).isNotSameAs(a);
            assertThat(a.getText()).isEqualTo("Bearbeiten");
            assertThat(a.getShowDelay().toMillis()).as("wie jeder Tooltip: 0,5 s").isEqualTo(500);
            assertThat(TooltipFabrik.neu("Bearbeiten")).as("neu() bleibt ein eigener, änderbarer Tooltip").isNotSameAs(a);
            return null;
        });
    }

    @Test
    void zweiKnopfeMitDemselbenTextTeilenSichDenTooltipUndBehaltenIhnBeimWechsel() throws Exception {
        fx(() -> {
            javafx.scene.control.Button eins = Formularbausteine.symbolKnopf("✎", "Eintrag bearbeiten", "aktion-bearbeiten");
            javafx.scene.control.Button zwei = Formularbausteine.symbolKnopf("✎", "Eintrag bearbeiten", "aktion-bearbeiten");
            assertThat(eins.getTooltip()).isSameAs(zwei.getTooltip());
            assertThat(eins.getTooltip().getText()).isEqualTo("Eintrag bearbeiten");
            zwei.setTooltip(TooltipFabrik.geteilt("Anderer Text")); // ein Wechsel an einem Knoten ändert den anderen nicht
            assertThat(eins.getTooltip().getText()).isEqualTo("Eintrag bearbeiten");
            assertThat(zwei.getTooltip().getText()).isEqualTo("Anderer Text");
            return null;
        });
    }

    @Test
    void dieAblageIstBegrenztUndErzeugtNichtMehrAlsNoetig() throws Exception {
        fx(() -> {
            int vorher = TooltipFabrik.erzeugt;
            for (int i = 0; i < 50; i++) {
                TooltipFabrik.geteilt("Immer derselbe Text");
            }
            assertThat(TooltipFabrik.erzeugt - vorher).as("50 Aufrufe, höchstens ein neuer Tooltip").isLessThanOrEqualTo(1);
            for (int i = 0; i < TooltipFabrik.GETEILT_MAX + 50; i++) {
                TooltipFabrik.geteilt("Text " + i);
            }
            int nachher = TooltipFabrik.erzeugt;
            TooltipFabrik.geteilt("Text " + (TooltipFabrik.GETEILT_MAX + 49)); // der jüngste ist noch da
            assertThat(TooltipFabrik.erzeugt).isEqualTo(nachher);
            return null;
        });
    }

    @Test
    void keinCodeAendertEinenTooltipNachDemSetzenAmKnoten() throws IOException {
        // Ein geteilter Tooltip darf nie am Knoten verändert werden (sonst ändert er sich überall): kein getTooltip().setXyz(...) im Hauptcode,
        // außer KalenderFormular (dort hat die Bearbeitungszeit ihren eigenen, mit neu() erzeugten Tooltip).
        try (Stream<Path> dateien = Files.walk(Path.of("src/main/java/de/studienplaner/ui"))) {
            var treffer = dateien.filter(p -> p.toString().endsWith(".java")).filter(p -> !p.getFileName().toString().equals("KalenderFormular.java"))
                    .filter(p -> {
                        try {
                            return Files.readString(p).matches("(?s).*getTooltip\\(\\)\\.set\\w+\\(.*");
                        } catch (IOException e) {
                            throw new IllegalStateException(e);
                        }
                    }).map(p -> p.getFileName().toString()).collect(Collectors.toList());
            assertThat(treffer).isEmpty();
        }
        assertThat(Files.readString(Path.of("src/main/java/de/studienplaner/ui/KalenderFormular.java")))
                .contains("dauerAuswahl.setTooltip(TooltipFabrik.neu(Bearbeitungszeit.HILFE))");
    }

    // ---------- Chip in der Tabellenzelle ----------

    private record Zeile(String name, String farbe) {
    }

    @Test
    @SuppressWarnings("unchecked")
    void derChipBleibtBeiGleichemInhaltUndZeigtAenderungenSofort() throws Exception {
        fx(() -> {
            TableView<Zeile> tabelle = new TableView<>();
            TableColumn<Zeile, Zeile> spalte = BereichsChip.spalte("Bereich", Zeile::name, Zeile::farbe);
            tabelle.getColumns().add(spalte);
            tabelle.getItems().add(new Zeile("Pflicht", "BLAU"));
            // eine Zelle wie die Tabelle sie baut, an Tabelle und Spalte gehängt
            TableCell<Zeile, Zeile> zelle = (TableCell<Zeile, Zeile>) spalte.getCellFactory().call(spalte);
            zelle.updateTableView(tabelle);
            zelle.updateTableColumn(spalte);
            java.lang.reflect.Method aktualisieren = zelle.getClass().getDeclaredMethod("updateItem", Object.class, boolean.class);
            aktualisieren.setAccessible(true); // die Tabelle ruft updateItem bei jeder Änderung der Zeile; hier von Hand
            aktualisieren.invoke(zelle, new Zeile("Pflicht", "BLAU"), false);
            Label chip = (Label) zelle.getGraphic();
            assertThat(chip.getText()).isEqualTo("Pflicht");

            aktualisieren.invoke(zelle, new Zeile("Pflicht", "BLAU"), false); // anderes Objekt, gleicher Inhalt: derselbe Chip bleibt (kein neuer Knoten)
            assertThat(zelle.getGraphic()).isSameAs(chip);

            aktualisieren.invoke(zelle, new Zeile("Wahl", "BLAU"), false); // anderer Name: sofort der neue Chip
            Label wahl = (Label) zelle.getGraphic();
            assertThat(wahl.getText()).isEqualTo("Wahl");
            assertThat(wahl).isNotSameAs(chip);

            aktualisieren.invoke(zelle, new Zeile("Wahl", "GRUEN"), false); // andere Farbe: sofort die neue Klasse
            assertThat(zelle.getGraphic()).isNotSameAs(wahl);
            assertThat(((Label) zelle.getGraphic()).getStyleClass()).isNotEqualTo(wahl.getStyleClass());

            aktualisieren.invoke(zelle, null, true); // leer: kein Chip
            assertThat(zelle.getGraphic()).isNull();
            aktualisieren.invoke(zelle, new Zeile("Wahl", "GRUEN"), false); // wieder gefüllt: wieder ein Chip
            assertThat(((Label) zelle.getGraphic()).getText()).isEqualTo("Wahl");
            return null;
        });
    }
    // ---------- Verlassen ohne Datenbankzugriff ----------

    @Test
    void ohneAenderungWirdDieOptionAutomatischSpeichernNieGelesen() throws Exception {
        AtomicInteger gelesen = new AtomicInteger();
        AutoSpeichern.an = () -> {
            gelesen.incrementAndGet();
            return true;
        };
        try {
            fx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                assertThat(FormularAuswahl.pruefen(false, () -> true, () -> { }).weiter()).isTrue();
                assertThat(gelesen.get()).as("ohne Änderung kein Lesen der Option (kein Datenbankzugriff)").isZero();
                // mit Änderung gilt weiter die Option: still speichern
                FormularAuswahl.waechterZuruecksetzen();
                assertThat(FormularAuswahl.pruefen(true, () -> true, () -> { })).isEqualTo(FormularAuswahl.Ergebnis.GESPEICHERT);
                assertThat(gelesen.get()).isEqualTo(1);
                return null;
            });
        } finally {
            AutoSpeichern.an = () -> false;
            fx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                return null;
            });
        }
    }

    // ---------- Aufwärmen ----------

    @Test
    void dasAufwaermenLaeuftOhneFehlerUndZeigtNichts() throws Exception {
        fx(() -> {
            long fenster = javafx.stage.Window.getWindows().size();
            for (Runnable schritt : Vorwaermen.schritte()) {
                schritt.run();
            }
            assertThat((long) javafx.stage.Window.getWindows().size()).as("es entsteht kein Fenster").isEqualTo(fenster);
            return null;
        });
    }
}
