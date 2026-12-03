package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IcsExportTest {

    private static KalenderTermin termin(long id, String titel, LocalDateTime start, LocalDateTime ende, KalenderTermin.KlausurInfo k) {
        return new KalenderTermin(id, titel, KalenderArt.SONSTIGE_FRIST, "Frist", null, "Mathe", "Raum 1", start, ende, false, null, "", k, false, null);
    }

    @Test
    void rundlaufMitDreiTerminen() {
        String lang = "Übung, Teil; A\\B " + "x".repeat(90);
        LocalDate tag = LocalDate.of(2026, 12, 10);
        List<KalenderTermin> termine = List.of(
                termin(1, "Vorlesung", tag.atTime(10, 0), tag.atTime(11, 30), null),
                termin(2, "Klausur", tag.atStartOfDay(), null, new KalenderTermin.KlausurInfo(5L, "", 1, 3, null, true)),
                termin(3, lang, tag.atTime(8, 0), null, null));
        String text = IcsExport.text(termine, LocalDateTime.of(2026, 12, 3, 12, 0));

        assertEquals(3, text.split("BEGIN:VEVENT", -1).length - 1);
        assertTrue(text.contains("VALUE=DATE:20261210"));
        for (String z : text.split("\r\n")) {
            assertTrue(z.getBytes(StandardCharsets.UTF_8).length <= 75, z);
        }
        IcsParser.Ergebnis e = IcsParser.lesen(text, tag);
        assertEquals(3, e.erkannt());
        assertEquals(List.of("Vorlesung", "Klausur", lang), e.termine().stream().map(IcsParser.Termin::titel).toList());
    }
}
