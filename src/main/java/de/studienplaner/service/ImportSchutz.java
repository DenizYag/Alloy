package de.studienplaner.service;

import java.util.Objects;

/** Die Regel für importierte Einträge (rein): Art, Titel, Ort, Datum und Zeit sind unveränderlich; Modul und Kommentar dürfen sich ändern. */
final class ImportSchutz {

    private ImportSchutz() {
    }

    private static String leer(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    /** Sind alle Felder gleich, die nur der Import ändern darf? */
    static boolean gleich(KalenderEingabe alt, KalenderEingabe neu) {
        return alt.art() == neu.art() && Objects.equals(leer(alt.titel()), leer(neu.titel())) && Objects.equals(leer(alt.ort()), leer(neu.ort()))
                && Objects.equals(alt.wochentage(), neu.wochentage()) && Objects.equals(alt.beginn(), neu.beginn()) && Objects.equals(alt.ende(), neu.ende())
                && Objects.equals(alt.startdatum(), neu.startdatum()) && Objects.equals(alt.enddatum(), neu.enddatum())
                && Objects.equals(alt.faelligDatum(), neu.faelligDatum()) && Objects.equals(alt.faelligUhrzeit(), neu.faelligUhrzeit());
    }
}
