package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Erfundener Apple-Health-Export ohne Ernährung: Schritte, Gewicht und Schlaf kommen trotzdem an. */
class AppleHealthImportTest {

    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

    private static String record(String typ, String quelle, String start, String ende, String wert, String einheit) {
        return "<Record type=\"" + typ + "\" sourceName=\"" + quelle + "\" unit=\"" + einheit + "\" startDate=\"" + start + "\" endDate=\"" + ende
                + "\" value=\"" + wert + "\"/>\n";
    }

    @Test
    void ohneErnaehrungKommenSchritteGewichtUndSchlafJeQuelleOhneDoppelzaehlung() {
        String xml = "<?xml version=\"1.0\"?>\n<!DOCTYPE HealthData [<!ELEMENT HealthData ANY>]>\n<HealthData>\n"
                + record("HKQuantityTypeIdentifierStepCount", "Telefon", "2026-11-16 08:00:00 +0100", "2026-11-16 09:00:00 +0100", "4000", "count")
                + record("HKQuantityTypeIdentifierStepCount", "Uhr", "2026-11-16 08:00:00 +0100", "2026-11-16 09:00:00 +0100", "4200", "count")
                + record("HKQuantityTypeIdentifierBodyMass", "Waage", "2026-11-16 07:00:00 +0100", "2026-11-16 07:00:00 +0100", "75.0", "kg")
                + record("HKQuantityTypeIdentifierBodyMass", "Waage", "2026-11-16 20:00:00 +0100", "2026-11-16 20:00:00 +0100", "165", "lb")
                // Nacht vom 16. auf den 17.: zwei Abschnitte nach Mitternacht und einer davor, dazu „im Bett“ (zählt nicht)
                + record("HKCategoryTypeIdentifierSleepAnalysis", "Uhr", "2026-11-16 23:10:00 +0100", "2026-11-17 02:00:00 +0100",
                        "HKCategoryValueSleepAnalysisAsleepCore", "")
                + record("HKCategoryTypeIdentifierSleepAnalysis", "Uhr", "2026-11-17 02:05:00 +0100", "2026-11-17 06:40:00 +0100",
                        "HKCategoryValueSleepAnalysisAsleepDeep", "")
                + record("HKCategoryTypeIdentifierSleepAnalysis", "Uhr", "2026-11-16 22:30:00 +0100", "2026-11-17 07:00:00 +0100",
                        "HKCategoryValueSleepAnalysisInBed", "")
                // kurzes Nickerchen am Nachmittag: keine Nacht
                + record("HKCategoryTypeIdentifierSleepAnalysis", "Uhr", "2026-11-17 15:00:00 +0100", "2026-11-17 15:20:00 +0100",
                        "HKCategoryValueSleepAnalysisAsleepUnspecified", "")
                + "</HealthData>";
        AppleHealthImport.Gesamt g = AppleHealthImport.lesen(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)), BERLIN);
        assertThat(g.essen()).isEmpty();
        assertThat(g.leer()).isFalse();
        assertThat(g.schritte()).containsExactly(new Schritte.Tag(LocalDate.of(2026, 11, 16), 4200));
        assertThat(g.gewichte()).containsExactly(new AppleHealthImport.Gewicht(LocalDate.of(2026, 11, 16), 74.8));
        assertThat(g.naechte()).containsExactly(new AppleHealthImport.Nacht(LocalDate.of(2026, 11, 16), LocalTime.of(23, 10), LocalTime.of(6, 40)));
        assertThatThrownBy(() -> AppleHealthImport.lesen(new ByteArrayInputStream("kein xml <".getBytes(StandardCharsets.UTF_8)), BERLIN))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
