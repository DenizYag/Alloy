package de.studienplaner.service;

import de.studienplaner.StudienplanerApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runde 6, Bug 2: „Zuletzt importiert“ muss einen Neustart überstehen. Wie in der App: Datei-Datenbank (hier in @TempDir), Beispielprofil,
 * Importe, Spring schließen, neu starten (mit allen Reparaturen beim Start), dann lesen. Nur erfundene Werte.
 */
class ImportProtokollNeustartTest {

    /**
     * Startet Spring auf einer Datenbank NUR im @TempDir. Runde 7: Die URL muss ein Startargument sein; über {@code properties(...)} war sie
     * nur ein Standardwert, application.properties gewann, und der Test lief auf der echten Datenbank. Deshalb prüft er die echte URL
     * der Verbindung, bevor er irgendetwas tut, und bricht sonst sofort ab.
     */
    private static ConfigurableApplicationContext starten(Path ordner) throws Exception {
        String pfad = ordner.resolve("studienplaner").toAbsolutePath().toString().replace('\\', '/');
        ConfigurableApplicationContext app = new SpringApplicationBuilder(StudienplanerApplication.class).web(WebApplicationType.NONE)
                .run("--spring.datasource.url=jdbc:h2:" + pfad + ";DB_CLOSE_ON_EXIT=FALSE", "--logging.level.root=WARN");
        try (java.sql.Connection c = app.getBean(javax.sql.DataSource.class).getConnection()) {
            String url = c.getMetaData().getURL().replace('\\', '/');
            if (!url.contains(pfad)) {
                app.close();
                throw new IllegalStateException("Test nicht im TempDir: Abbruch, bevor etwas geändert wird");
            }
        }
        return app;
    }

    @Test
    void verlaufUndAuszuegeUeberstehenDenNeustart(@TempDir Path ordner) throws Exception {
        Long p;
        try (ConfigurableApplicationContext app = starten(ordner)) {
            p = app.getBean(BeispielProfil.class).anlegen().profilId();
            LebenService leben = app.getBean(LebenService.class);
            leben.kontoauszugImportieren(p, "Beispielkonto", List.of(new KontoauszugLeser.Buchung(LocalDate.of(2026, 11, 2),
                    new BigDecimal("-12.50"), "Beispielladen Einkauf")));
            leben.laufImportieren(p, List.of(new LaufImport.Gelesen(LocalDate.of(2026, 11, 3), 5.0, 1800, List.of())));
            assertThat(leben.importVerlauf(p)).hasSize(2);
        }
        try (ConfigurableApplicationContext app = starten(ordner)) {
            LebenService leben = app.getBean(LebenService.class);
            assertThat(leben.importVerlauf(p)).as("Verlauf nach dem Neustart").extracting(ImportVerlauf.Eintrag::art)
                    .containsExactlyInAnyOrder("Kontoauszug", "Laufen");
            assertThat(leben.auszuege(p, 5)).as("Auszüge nach dem Neustart").singleElement()
                    .extracting(LebenService.Auszug::konto).isEqualTo("Beispielkonto");
        }
    }
}
