package de.studienplaner;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.Clock;

/**
 * Konfigurationsklasse für Spring. Gestartet wird das Programm über {@link Launcher}.
 * <p>
 * {@code @SpringBootApplication} sorgt dafür, dass Spring alle Klassen im Paket
 * "de.studienplaner" (und darunter) findet und die Datenbank automatisch einrichtet.
 */
@SpringBootApplication
public class StudienplanerApplication {

    /** Die Uhr für "heute"; Tests ersetzen sie durch eine feste Uhr. */
    @Bean
    public Clock uhr() {
        return Clock.systemDefaultZone();
    }
}
