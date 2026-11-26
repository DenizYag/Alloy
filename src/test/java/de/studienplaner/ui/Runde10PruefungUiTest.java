package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.ProfilText;
import javafx.scene.control.Labeled;
import javafx.scene.layout.Region;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 10 (Prüfung 26.11.): Befunde der Handprüfung, die nur die Oberfläche betreffen. Erfundene Daten. */
@Tag("ui")
class Runde10PruefungUiTest {

    @AfterEach
    void bereicheZurueck() {
        AppBereiche.ausSetzen(Set.of());
    }

    private static Studiengang ohneStudium() {
        Studiengang p = new Studiengang("", 1, 1);
        p.setStudiumAngelegt(false);
        p.setNutzerName("Max Muster");
        return p;
    }

    private static boolean zeigtStudiumFehlt(ProfilMenue menue) {
        return ImportAblaufTest.texte(menue).stream().map(Labeled::getText).anyMatch(ProfilText.STUDIUM_FEHLT::equals);
    }

    /** Befund 5: Mit Bereich Studium aus (nur Lifestyle) sagt das Menü nichts über ein fehlendes Studium; mit Studium an schon. */
    @Test
    void dasMenueNenntDasFehlendeStudiumNurWennDerBereichStudiumAnIst() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            AppBereiche.ausSetzen(Set.of("STUDIUM"));
            assertThat(zeigtStudiumFehlt(new ProfilMenue(ohneStudium(), 0, ziel -> () -> { }, null, new Region()))).isFalse();
            AppBereiche.ausSetzen(Set.of());
            assertThat(zeigtStudiumFehlt(new ProfilMenue(ohneStudium(), 0, ziel -> () -> { }, null, new Region()))).isTrue();
        });
    }
}
