package de.studienplaner.ui;

import de.studienplaner.service.LagenText;
import de.studienplaner.service.LagenVerschiebung;
import de.studienplaner.service.LagenVerschiebung.Art;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Dialog "Beim Speichern ändert sich": eine Tabelle (Modul, Termin, Aktion, Vorher, Nachher, Datum) nach Modul sortiert, darüber eine Zeile
 * mit Zahlen; nur "Weiter" und "Abbrechen", keine Wahl; nichts abgeschnitten; bis acht Zeilen ohne Scrollen, bei mehr scrollt nur die
 * Tabelle (1280 x 820).
 */
@Tag("ui")
class LagenDialogTest {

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

    /** Lange Namen ohne Kürzel (der höchste Platzbedarf in der Modul-Spalte), lange Semesternamen, ein Datum fällt weg. */
    private static LagenVerschiebung.Eintrag eintrag(int nummer, Art art) {
        boolean rueckt = art == Art.RUECKT;
        String name = "Wirtschaftsinformatik Grundlagen und Anwendungen " + art.name().charAt(0) + nummer;
        return new LagenVerschiebung.Eintrag((long) nummer, name, name, art, 4, 1, rueckt ? 5 : null, rueckt ? 2 : 1, "S4 SoSe 2027",
                rueckt ? "S5 WiSe 2027/28" : null, rueckt && nummer % 2 == 0);
    }

    private static LagenVerschiebung.Plan plan(int rueckt, int anerkannt, int fehlt) {
        List<LagenVerschiebung.Eintrag> liste = new ArrayList<>();
        for (int i = 1; i <= rueckt; i++) {
            liste.add(eintrag(i, Art.RUECKT));
        }
        for (int i = 1; i <= anerkannt; i++) {
            liste.add(eintrag(i, Art.ANERKANNT));
        }
        for (int i = 1; i <= fehlt; i++) {
            liste.add(eintrag(i, Art.FEHLT));
        }
        return new LagenVerschiebung.Plan(liste, null, null);
    }

    /** Messwerte nach dem Aufbau im 1280 x 820 Fenster. */
    private record Mass(double hoehe, double breite, boolean scrollbalken, List<String> kopf, List<List<String>> zeilen,
                        List<String> labels, List<String> abgeschnitten, int knoepfe) { }

    @SuppressWarnings("unchecked")
    private static Mass messe(LagenVerschiebung.Plan plan) throws Exception {
        return fx(() -> {
            Node inhalt = LagenDialog.inhalt(plan);
            StackPane huelle = new StackPane(inhalt);
            Scene szene = new Scene(huelle, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
            szene.getStylesheets().add(LagenDialogTest.class.getResource("/studienplaner.css").toExternalForm());
            for (int i = 0; i < 3; i++) {
                huelle.applyCss();
                huelle.layout();
            }
            TableView<LagenVerschiebung.Eintrag> tabelle = (TableView<LagenVerschiebung.Eintrag>) inhalt.lookup(".lagen-tabelle");
            List<String> kopf = new ArrayList<>();
            tabelle.getColumns().forEach(s -> kopf.add(s.getText()));
            List<List<String>> zeilen = new ArrayList<>();
            List<String> abgeschnitten = new ArrayList<>();
            for (int z = 0; z < Math.min(plan.eintraege().size(), LagenDialog.OHNE_SCROLLER); z++) {
                List<String> werte = new ArrayList<>();
                for (int s = 0; s < tabelle.getColumns().size(); s++) {
                    String text = String.valueOf(tabelle.getColumns().get(s).getCellData(z));
                    werte.add(text);
                }
                zeilen.add(werte);
            }
            // Was die Zellen wirklich zeigen: gekürzter Text endet auf "..." oder "…".
            for (Node n : tabelle.lookupAll(".table-cell")) {
                TableCell<?, ?> zelle = (TableCell<?, ?>) n;
                if (zelle.getText() == null || zelle.getText().isEmpty()) {
                    continue;
                }
                javafx.scene.text.Text anzeige = (javafx.scene.text.Text) zelle.lookup(".text");
                if (anzeige != null && !anzeige.getText().equals(zelle.getText())) {
                    abgeschnitten.add(zelle.getText() + " -> " + anzeige.getText());
                }
            }
            boolean balken = tabelle.lookupAll(".scroll-bar").stream().anyMatch(b -> b.isVisible() && ((javafx.scene.control.ScrollBar) b)
                    .getOrientation() == javafx.geometry.Orientation.VERTICAL);
            List<String> labels = new ArrayList<>();
            inhalt.lookupAll(".label").stream().filter(n -> n.getParent() == inhalt).forEach(n -> labels.add(((Label) n).getText()));
            int knoepfe = inhalt.lookupAll(".radio-button").size() + inhalt.lookupAll(".check-box").size();
            return new Mass(((Region) inhalt).prefHeight(-1), ((Region) inhalt).prefWidth(-1), balken, kopf, zeilen, labels, abgeschnitten,
                    knoepfe);
        });
    }

    @Test
    void dieTabelleHatDieSechsSpaltenUndDieZeileMitZahlen() throws Exception {
        Mass m = messe(plan(2, 1, 1));
        assertThat(m.kopf()).containsExactly("Modul", "Termin", "Aktion", "Vorher", "Nachher", "Datum");
        assertThat(m.labels()).containsExactly(LagenText.EINLEITUNG, "4 Versuche: 2 rücken, 1 Anerkannt, 1 Semester fehlt.");
        assertThat(m.zeilen()).hasSize(4);
        // nach Modul sortiert (Name enthält den Anfangsbuchstaben der Art: A, F, R)
        assertThat(m.zeilen().get(0)).containsExactly("Wirtschaftsinformatik Grundlagen und Anwendungen A1", "1.", "Anerkannt", "S4 SoSe 2027",
                "–", "bleibt");
        assertThat(m.zeilen().get(1).get(2)).isEqualTo("Semester fehlt");
        assertThat(m.zeilen().get(2)).containsExactly("Wirtschaftsinformatik Grundlagen und Anwendungen R1", "1. → 2.", "Rückt",
                "S4 SoSe 2027", "S5 WiSe 2027/28", "bleibt");
        assertThat(m.zeilen().get(3).get(5)).isEqualTo("entfällt");
    }

    @Test
    void bisAchtZeilenKeinScrollenImFensterUndNichtsIstAbgeschnitten() throws Exception {
        for (int anzahl : new int[] {1, 3, 8}) {
            Mass m = messe(plan(anzahl, 0, 0));
            assertThat(m.scrollbalken()).as(anzahl + " Zeilen: kein Scrollbalken").isFalse();
            assertThat(m.abgeschnitten()).as(anzahl + " Zeilen: nichts abgeschnitten").isEmpty();
            // Der Dialog braucht über dem Inhalt noch Titel, Rand und Knöpfe (rund 150 px).
            assertThat(m.hoehe()).as(anzahl + " Zeilen: passt mit Rahmen in 820").isLessThan(SeitenPruefung.HOEHE - 150);
            assertThat(m.breite()).as(anzahl + " Zeilen: passt in 1280").isLessThan(SeitenPruefung.BREITE - 80);
        }
    }

    @Test
    void abNeunZeilenScrolltNurDieTabelleUndDieHoeheWaechstNichtMit() throws Exception {
        Mass neun = messe(plan(5, 2, 2));
        assertThat(neun.scrollbalken()).isTrue();
        assertThat(neun.hoehe()).isLessThan(SeitenPruefung.HOEHE - 150);
        assertThat(neun.abgeschnitten()).isEmpty();
        Mass viele = messe(plan(30, 10, 10));
        assertThat(viele.hoehe()).as("50 Zeilen: Höhe wächst nicht mit").isEqualTo(neun.hoehe());
        assertThat(viele.abgeschnitten()).isEmpty();
        assertThat(messe(plan(8, 0, 0)).hoehe()).as("8 Zeilen sind genauso hoch wie 9 und mehr").isEqualTo(neun.hoehe());
    }

    @Test
    void esGibtKeineWahlUndKeineAuslassungspunkte() throws Exception {
        Mass m = messe(plan(3, 2, 1));
        assertThat(m.knoepfe()).isZero();
        assertThat(m.zeilen().stream().flatMap(List::stream)).noneMatch(t -> t.contains("…") || t.contains("..."));
        assertThat(LagenText.TITEL).isEqualTo("Beim Speichern ändert sich");
        assertThat(LagenText.EINLEITUNG).isEqualTo("Beim Speichern ändert sich:");
        assertThat(LagenText.WEITER).isEqualTo("Weiter");
        assertThat(LagenText.ABBRECHEN).isEqualTo("Abbrechen");
    }
}
