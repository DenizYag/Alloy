package de.studienplaner.ui;

import de.studienplaner.service.NaechsterSchritt;
import de.studienplaner.service.NavigationsGruppe;
import de.studienplaner.service.Navigationsziel;
import javafx.application.Platform;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15b: die Bereichs-Übersicht zeigt die Seiten der Gruppe als Kacheln und die Frist nur in der Gruppe, zu der sie gehört. */
@Tag("ui")
class BereichsUebersichtTest {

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

    @Test
    void arbeitZeigtDieFristAlsKarteUndAlleSeitenAlsKacheln() throws Exception {
        List<Navigationsziel> geoeffnet = new ArrayList<>();
        NaechsterSchritt.Schritt frist = new NaechsterSchritt.Schritt("Bewerbung bei Muster GmbH: Frist morgen", Navigationsziel.BEWERBUNGEN);
        BereichsUebersicht seite = fx(() -> new BereichsUebersicht(NavigationsGruppe.ARBEIT, frist, geoeffnet::add));
        assertThat(seite.karteFuerTest()).isEqualTo(frist.text());
        assertThat(seite.seitenFuerTest()).containsExactly(Navigationsziel.ARBEIT_EINSAETZE, Navigationsziel.ARBEIT_JOBPROFILE,
                Navigationsziel.ARBEIT_STUNDENKONTO, Navigationsziel.BEWERBUNGEN);
        fx(() -> {
            seite.lookupAll(".uebersicht-kachel").stream().findFirst().orElseThrow().getOnMouseClicked().handle(null);
            return null;
        });
        assertThat(geoeffnet).containsExactly(Navigationsziel.ARBEIT_EINSAETZE);
    }

    @Test
    void arbeitMitWertenZeigtHinweiseUndWerteKarten() throws Exception {
        List<Navigationsziel> geoeffnet = new ArrayList<>();
        var hinweis = new de.studienplaner.service.LifestyleKennzahlen.Hinweis(de.studienplaner.service.LifestyleKennzahlen.Art.ACHTUNG,
                "Bewerbung", "Bewerbungsfrist morgen.", Navigationsziel.BEWERBUNGEN);
        var karte = new de.studienplaner.service.LifestyleKennzahlen.Karte(Navigationsziel.ARBEIT_EINSAETZE, "Einsätze im Dezember", "10 Std.",
                "▲ 5 Std. zum Vormonat", de.studienplaner.service.LifestyleKennzahlen.Tendenz.NEUTRAL, "Erklärung");
        BereichsUebersicht seite = fx(() -> new BereichsUebersicht(NavigationsGruppe.ARBEIT, null, geoeffnet::add, List.of(hinweis), List.of(karte)));
        assertThat(seite.lookupAll(".blick-karte")).hasSize(1);
        assertThat(seite.lookupAll(".lifestyle-karte")).hasSize(1);
        assertThat(seite.lookupAll(".uebersicht-kachel")).isEmpty();
        fx(() -> {
            seite.lookupAll(".lifestyle-karte").stream().findFirst().orElseThrow().getOnMouseClicked().handle(null);
            return null;
        });
        assertThat(geoeffnet).containsExactly(Navigationsziel.ARBEIT_EINSAETZE);
    }

    @Test
    void arbeitMitVerlaufZeigtSechsSpalten() throws Exception {
        var balken = new java.util.ArrayList<de.studienplaner.service.BereichKennzahlen.VerlaufBalken>();
        for (int i = 0; i < 6; i++) {
            balken.add(new de.studienplaner.service.BereichKennzahlen.VerlaufBalken("Dez", "10 Std.", "200 €", i / 5.0, i == 5));
        }
        BereichsUebersicht seite = fx(() -> new BereichsUebersicht(NavigationsGruppe.ARBEIT, null, z -> { }, List.of(), List.of(), balken));
        assertThat(seite.lookupAll(".arbeit-balken")).hasSize(6);
        assertThat(seite.lookupAll(".arbeit-balken-aktuell")).hasSize(1);
    }

    @Test
    void eineFristAusEinerAnderenGruppeStehtNichtDa() throws Exception {
        NaechsterSchritt.Schritt frist = new NaechsterSchritt.Schritt("Bewerbung bei Muster GmbH: Frist morgen", Navigationsziel.BEWERBUNGEN);
        BereichsUebersicht studium = fx(() -> new BereichsUebersicht(NavigationsGruppe.STUDIUM, frist, z -> { }));
        assertThat(studium.karteFuerTest()).isNull();
        assertThat(studium.seitenFuerTest()).doesNotContain(Navigationsziel.STUDIUM_UEBERSICHT).contains(Navigationsziel.MODULE);
    }
}
