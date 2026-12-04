package de.studienplaner.service;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Tägliche Schritte (rein): eintragen und aus Apple Health lesen. Der Export („Alle Gesundheitsdaten exportieren“ in der Health-App) enthält
 * export.xml mit Einträgen {@code HKQuantityTypeIdentifierStepCount}. iPhone und Watch zählen dieselben Schritte doppelt; wie die Health-App
 * nimmt die App je Tag nur die Quelle mit den meisten Schritten (keine Summe über Quellen). Die Datei wird nur gelesen, nie gespeichert.
 */
public final class Schritte {

    public static final int MAX = 150_000;
    private static final String TYP = "HKQuantityTypeIdentifierStepCount";

    public record Tag(LocalDate datum, int schritte) { }

    private Schritte() {
    }

    public static Optional<String> fehler(Integer schritte) {
        if (schritte == null) {
            return Optional.of(Sprache.t("Gib die Schritte an.", "Enter the steps."));
        }
        return schritte < 0 || schritte > MAX
                ? Optional.of(Sprache.englisch() ? "Steps must be between 0 and " + MAX + "." : "Die Schritte liegen zwischen 0 und " + MAX + ".")
                : Optional.empty();
    }

    /** Durchschnitt der letzten {@code tage} Tage (nur Tage mit Eintrag); 0 ohne Eintrag. */
    public static int schnitt(List<Tag> liste, LocalDate heute, int tage) {
        return (int) Math.round(liste.stream().filter(t -> t.datum().isAfter(heute.minusDays(tage)) && !t.datum().isAfter(heute))
                .mapToInt(Tag::schritte).average().orElse(0));
    }

    /**
     * Liest die Schritte je Tag aus Apple Health (export.xml, auch sehr groß: gelesen wird Element für Element). Datum aus {@code startDate}
     * („2026-11-16 08:00:00 +0100“, die ersten 10 Zeichen). Je Tag zählt die Quelle mit den meisten Schritten.
     */
    public static List<Tag> appleHealth(InputStream xml) {
        return AppleHealthImport.lesen(xml, java.time.ZoneId.systemDefault()).schritte();
    }
}
