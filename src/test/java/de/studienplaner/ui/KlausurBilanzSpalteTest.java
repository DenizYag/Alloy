package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.KlausurGruppen;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.Lernbilanz;
import de.studienplaner.service.LernbilanzText;
import de.studienplaner.service.Lernstufe;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * B4: Die Spalte "Bilanz" der Klausurübersicht bei 1280 x 820: erledigte/Soll-Einheiten, orange mit ⚠ nur bei Rückstand und offener Prüfung,
 * "–" ohne Lernplan, Tooltip mit der Rechnung, nichts gekürzt und keine Seite, die scrollt. Fester Tag 10.02.2027, erfundene Daten.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ModulService.class, de.studienplaner.service.FehlversuchService.class, StudiengangService.class, KlausurService.class,
        de.studienplaner.service.PlanerService.class, de.studienplaner.service.StatistikService.class,
        de.studienplaner.service.ModulbereichService.class, de.studienplaner.service.EinstellungService.class,
        KlausurBilanzSpalteTest.FesteUhr.class})
@Tag("ui")
class KlausurBilanzSpalteTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-02-10T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;

    @AfterEach
    void aufraeumen() {
        studiengangService.alleProfile().forEach(p -> studiengangService.profilLoeschen(p.getId()));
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

    @Test
    void zelleZeigtErledigtVonSollOrangeNurBeiRueckstandUndStrichOhnePlan() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Eta", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long mathe = modulService.modulAnlegen(p.getId(), "Mathe", 6, null, null, Semesterlage.BEIDE, false, null).id();
        Long info = modulService.modulAnlegen(p.getId(), "Info", 6, null, null, Semesterlage.BEIDE, false, null).id();
        Long ohne = modulService.modulAnlegen(p.getId(), "Physik", 6, null, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(mathe, 3, 1);
        modulService.einplanen(info, 3, 1);
        modulService.einplanen(ohne, 3, 1);

        fx(() -> {
            KlausurAnsicht ansicht = new KlausurAnsicht(klausurService, modulService, p);
            ansicht.lernbilanzSetzen(nr -> nr == 3 ? Map.of(
                    mathe, new Lernbilanz(6, Lernstufe.BOSS, 7 * 120, 12 * 120), // Rückstand
                    info, new Lernbilanz(6, Lernstufe.BOSS, 12 * 120, 12 * 120)) // im Plan
                    : Map.of());
            SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll("Klausurübersicht mit Bilanz-Spalte", ansicht);
            assertThat(mass.gekuerzt()).as("nichts mit … gekürzt").isEmpty();

            TableView<?> tabelle = ansicht.tabelleFuerTest();
            TableColumn<?, ?> spalte = tabelle.getColumns().stream().filter(s -> LernbilanzText.SPALTE.equals(s.getText())).findFirst().orElseThrow();
            List<String> zeilen = new ArrayList<>();
            for (var n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> z && z.getTableColumn() == spalte && !z.isEmpty()
                        && z.getTableRow().getItem() instanceof KlausurGruppen.Eintrag e && !e.istKopf()) {
                    boolean orange = z.getPseudoClassStates().contains(Formularbausteine.WARNFELD);
                    zeilen.add(e.zeile().modulName() + ": " + z.getText() + (orange ? " [orange]" : "") + " | " + z.getTooltip().getText());
                }
            }
            assertThat(zeilen).hasSize(3);
            assertThat(zeilen).anySatisfy(t -> assertThat(t).startsWith("Mathe: ⚠ 7/28 [orange] | Rückstand: Bis heute waren 12 Einheiten des Plans fällig, erledigt sind 7."));
            assertThat(zeilen).anySatisfy(t -> assertThat(t).startsWith("Info: 12/28 | 12 von 28 Lerneinheiten erledigt.").doesNotContain("[orange]"));
            assertThat(zeilen).anySatisfy(t -> assertThat(t).startsWith("Physik: – | " + LernbilanzText.KEIN_PLAN_TIPP));
            return null;
        });
    }

    @Test
    void keinOrangeWennDiePruefungSchonVorbeiIst() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Theta", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long mathe = modulService.modulAnlegen(p.getId(), "Mathe", 6, null, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(mathe, 2, 1);
        modulService.ergebnisAendern(modulService.versuche(mathe).get(0).id(), de.studienplaner.model.Versuchsergebnis.NICHT_BESTANDEN, null);

        fx(() -> {
            KlausurAnsicht ansicht = new KlausurAnsicht(klausurService, modulService, p);
            ansicht.lernbilanzSetzen(nr -> Map.of(mathe, new Lernbilanz(6, Lernstufe.BOSS, 0, 12 * 120)));
            SeitenPruefung.pruefe("Klausurübersicht", ansicht);
            TableView<?> tabelle = ansicht.tabelleFuerTest();
            TableColumn<?, ?> spalte = tabelle.getColumns().stream().filter(s -> LernbilanzText.SPALTE.equals(s.getText())).findFirst().orElseThrow();
            boolean irgendwoOrange = false;
            for (var n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> z && z.getTableColumn() == spalte && !z.isEmpty()) {
                    irgendwoOrange |= z.getPseudoClassStates().contains(Formularbausteine.WARNFELD);
                }
            }
            assertThat(irgendwoOrange).as("Ergebnis steht fest: kein Rückstandshinweis mehr").isFalse();
            return null;
        });
    }
}
