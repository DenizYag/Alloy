package de.studienplaner.ui;

import de.studienplaner.service.Navigationsziel;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Jedes gebaute Ziel der Navigation muss in {@code StudienplanerFx.navigationen()} registriert sein. Sonst gibt
 * {@code NavigationsSteuerung.geheZu} still false zurück und der Menüpunkt tut nichts (so war die Prognose einmal tot).
 */
class NavigationsRegistrierungTest {

    @Test
    void jedesGebauteZielIstRegistriert() throws IOException {
        String quelle = Files.readString(Path.of("src", "main", "java", "de", "studienplaner", "ui", "StudienplanerFx.java"));
        int von = quelle.indexOf("private void navigationen()");
        int bis = quelle.indexOf("private void zeigeLernplaner", von);
        assertThat(von).isPositive();
        String block = quelle.substring(von, bis > von ? bis : quelle.length());
        for (Navigationsziel ziel : Navigationsziel.values()) {
            if (ziel.istGebaut()) {
                assertThat(block).as("Ziel " + ziel + " ist in navigationen() registriert").contains("Navigationsziel." + ziel.name());
            }
        }
    }
}
