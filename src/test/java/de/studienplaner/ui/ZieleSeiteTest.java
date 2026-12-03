package de.studienplaner.ui;

import de.studienplaner.service.ZieleService;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15: die Seite „Ziele und Gewohnheiten“ baut sich mit allen drei Reitern auf, die Heatmap hat 12 Wochen mal 7 Tage (erfundene Daten). */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ZieleService.class, ZieleSeiteTest.Uhr.class})
@Tag("ui")
class ZieleSeiteTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-13T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @Autowired
    private ZieleService dienst;

    private static void sammeln(Node knoten, String klasse, List<Node> treffer) {
        if (knoten.getStyleClass().contains(klasse)) {
            treffer.add(knoten);
        }
        if (knoten instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, klasse, treffer));
        }
    }

    @Test
    void seiteZeigtAlleReiterUndDieHeatmap() throws Exception {
        Long profil = 4712L;
        Long gewohnheit = dienst.gewohnheitSpeichern(profil, null, "Lesen", List.of(DayOfWeek.values()));
        dienst.abhaken(gewohnheit, LocalDate.of(2026, 11, 13), true);
        dienst.zielSpeichern(profil, null, "Statistik", LocalDate.of(2026, 12, 31), null, false);
        dienst.reflexionSpeichern(profil, null, LocalDate.of(2026, 11, 12), 4, "gut", "mehr");
        // Reiter-Beschriftung geändert in Runde 15c: Ziele heißt „Goals“, neu „Dein Jahr“

        CompletableFuture<List<Node>> felder = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ZieleSeite seite = new ZieleSeite(dienst, jahr(), profil, List.of(), () -> { });
                List<Node> treffer = new ArrayList<>();
                sammeln(seite, "heatmap-feld", treffer);
                for (int i = 1; i < 4; i++) { // Runde 15c: vier Reiter (Habits, Goals, Tagesreflexion, Dein Jahr)
                    seite.reiterFuerTest().waehlen(i);
                }
                assertThat(seite.verlassenErlaubt()).isTrue();
                felder.complete(treffer);
            } catch (Throwable t) {
                felder.completeExceptionally(t);
            }
        });
        // 12 Wochen * 7 Tage plus 5 Felder der Legende
        assertThat(felder.get(20, TimeUnit.SECONDS)).hasSize(12 * 7 + 5);
    }

    /** Runde 15d: Habits-Heatmap zeigt Tageszahlen, genau ein Heute-Feld und Monatsanfänge. */
    @Test
    void heatmapZeigtTageszahlHeuteUndMonatsanfang() throws Exception {
        Long profil = 4713L;
        dienst.gewohnheitSpeichern(profil, null, "Lesen", List.of(DayOfWeek.values()));
        CompletableFuture<List<Node>[]> ergebnis = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ZieleSeite seite = new ZieleSeite(dienst, jahr(), profil, List.of(), () -> { });
                List<Node> zahl = new ArrayList<>();
                List<Node> heute = new ArrayList<>();
                List<Node> monat = new ArrayList<>();
                sammeln(seite, "heatmap-zahl", zahl);
                sammeln(seite, "heatmap-heute", heute);
                sammeln(seite, "heatmap-monatsanfang", monat);
                @SuppressWarnings("unchecked") List<Node>[] r = new List[] {zahl, heute, monat};
                ergebnis.complete(r);
            } catch (Throwable x) {
                ergebnis.completeExceptionally(x);
            }
        });
        List<Node>[] r = ergebnis.get(20, TimeUnit.SECONDS);
        assertThat(r[0]).isNotEmpty().allMatch(n -> !((javafx.scene.control.Label) n).getText().isBlank());
        assertThat(r[1]).hasSize(1);
        assertThat(r[2]).isNotEmpty();
    }

    private static de.studienplaner.service.JahresrueckblickService jahr() {
        var dienstMock = org.mockito.Mockito.mock(de.studienplaner.service.JahresrueckblickService.class);
        org.mockito.Mockito.when(dienstMock.dieses(org.mockito.ArgumentMatchers.any())).thenReturn(new de.studienplaner.service.Jahresrueckblick(
                2026, 0, 0, null, 0, 0, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, List.of()));
        return dienstMock;
    }

    private <T> T imFx(java.util.concurrent.Callable<T> aufgabe) throws Exception {
        CompletableFuture<T> f = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                f.complete(aufgabe.call());
            } catch (Throwable t) {
                f.completeExceptionally(t);
            }
        });
        return f.get(20, TimeUnit.SECONDS);
    }

    @Test
    void reiterHeissenHabitsGoalsReflexionJahr() throws Exception {
        List<String> namen = imFx(() -> {
            ZieleSeite seite = new ZieleSeite(dienst, jahr(), 4713L, List.of(), () -> { });
            List<String> n = new ArrayList<>();
            sammelnTexte(seite, n);
            return n;
        });
        assertThat(namen).contains("Habits", "Goals", "Tagesreflexion", "Dein Jahr");
    }

    private static void sammelnTexte(Node knoten, List<String> aus) {
        if (knoten instanceof javafx.scene.control.Labeled l && l.getText() != null) {
            aus.add(l.getText());
        }
        if (knoten instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammelnTexte(k, aus));
        }
    }

    @Test
    void abbrechenLeertDasFormular() throws Exception {
        Long profil = 4714L;
        dienst.reflexionSpeichern(profil, null, LocalDate.of(2026, 11, 10), 4, "gut", "mehr", "morgen");
        dienst.reflexionSpeichern(profil, null, LocalDate.of(2026, 11, 12), 2, "x", "y", "z");
        LocalDate danach = imFx(() -> {
            ReflexionAnsicht a = new ReflexionAnsicht(dienst, profil, () -> { });
            a.listeFuerTest().getSelectionModel().select(1);
            a.abbrechen();
            assertThat(a.listeFuerTest().getSelectionModel().getSelectedItem()).isNull();
            return a.tagFuerTest().getValue();
        });
        assertThat(danach).isEqualTo(LocalDate.of(2026, 11, 13)); // heute der festen Uhr: leerer neuer Eintrag
    }

    @Test
    void formularFolgtDerGewaehltenZeileAuchNachNeuLaden() throws Exception {
        Long profil = 4715L;
        dienst.reflexionSpeichern(profil, null, LocalDate.of(2026, 11, 3), 4, "gut", "mehr", "morgen");
        dienst.reflexionSpeichern(profil, null, LocalDate.of(2026, 11, 12), 2, "x", "y", "z");
        List<LocalDate> tage = imFx(() -> {
            ReflexionAnsicht a = new ReflexionAnsicht(dienst, profil, () -> { });
            a.listeFuerTest().getSelectionModel().select(1);
            a.laden();
            a.listeFuerTest().getSelectionModel().select(0);
            a.laden();
            return List.of(a.tagFuerTest().getValue(), a.listeFuerTest().getSelectionModel().getSelectedItem().tag());
        });
        assertThat(tage.get(0)).isEqualTo(tage.get(1));
    }

    @Test
    void reflexionPasstOhneScrollenInsFenster() throws Exception {
        Long profil = 4716L;
        for (int i = 1; i <= 8; i++) {
            dienst.reflexionSpeichern(profil, null, LocalDate.of(2026, 11, i), 3, "g", "s", "m");
        }
        double hoehe = imFx(() -> {
            ReflexionAnsicht a = new ReflexionAnsicht(dienst, profil, () -> { });
            new javafx.scene.Scene(a, 1280, 820);
            a.applyCss();
            a.layout();
            return a.prefHeight(1280);
        });
        // Fenster 820 minus Titelzeile, Menü, Reiter und Statusband
        assertThat(hoehe).isLessThanOrEqualTo(660);
    }
}
