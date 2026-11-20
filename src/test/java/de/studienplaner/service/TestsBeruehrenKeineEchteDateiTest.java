package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Keine Datei in src/test darf die echte Datenbank unter data benutzen: kein H2-Datei-URL, kein "./data", und {@code DatenPfad}
 * nur mit Schalter (sonst wäre der Pfad der echte). Tests laufen auf der Speicher-DB (@DataJpaTest) oder mit @TempDir.
 */
class TestsBeruehrenKeineEchteDateiTest {

    private static final Path TEST = Path.of("src", "test", "java");
    // Der Quelltext dieser Datei enthält die Muster selbst; die Teile sind getrennt geschrieben.
    private static final List<String> VERBOTEN = List.of("jdbc:h2:" + "file", "./" + "data", "data/" + "studienplaner",
            "data\\\\" + "studienplaner", "DatenStart." + "starten(",  // starten(Klasse, Uhr) benutzt den echten Pfad
            // Runde 7: SpringApplicationBuilder.properties(...) sind nur Standardwerte, application.properties gewinnt (also ./data)
            ".properties(\"spring." + "datasource");
    // DatenPfad.bestimme(Klasse.class) ohne Schalter gäbe den echten Pfad
    private static final Pattern OHNE_SCHALTER = Pattern.compile("DatenPfad\\.bestimme\\(\\s*[A-Za-z_.]+\\.class\\s*\\)");

    @Test
    void keinTestBenutztDieEchteDatei() throws IOException {
        List<String> verstoesse = new ArrayList<>();
        try (Stream<Path> dateien = Files.walk(TEST)) {
            for (Path datei : (Iterable<Path>) dateien.filter(p -> p.toString().endsWith(".java"))::iterator) {
                if (datei.getFileName().toString().equals("TestsBeruehrenKeineEchteDateiTest.java")) {
                    continue;
                }
                String text = Files.readString(datei);
                for (String muster : VERBOTEN) {
                    if (text.contains(muster)) {
                        verstoesse.add(datei.getFileName() + " enthält " + muster);
                    }
                }
                if (OHNE_SCHALTER.matcher(text).find() && !text.contains("DatenPfad.SCHALTER")) {
                    verstoesse.add(datei.getFileName() + " ruft DatenPfad.bestimme(Klasse) ohne den Schalter zu setzen");
                }
            }
        }
        assertThat(verstoesse).isEmpty();
    }
}
