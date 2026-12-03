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

        CompletableFuture<List<Node>> felder = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ZieleSeite seite = new ZieleSeite(dienst, profil, List.of(), () -> { });
                List<Node> treffer = new ArrayList<>();
                sammeln(seite, "heatmap-feld", treffer);
                for (int i = 1; i < 3; i++) {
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
}
