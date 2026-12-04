package de.studienplaner.service;

import java.time.LocalDate;

/**
 * Reine Regeln für das Datum eines Einsatzes (ohne JavaFX):
 * <ul>
 *   <li>Das Datum wird erst frei, wenn ein Job-Profil gewählt ist (wie im Versuch-Formular: eins nach dem anderen); danach
 *       Beginn, Ende und Ort.</li>
 *   <li>Im Datumspicker sind Tage vor "Beschäftigt seit" und nach "Beschäftigt bis" des gewählten Job-Profils nicht wählbar
 *       (grau). Fehlt eine Grenze, gibt es dort keine Einschränkung.</li>
 *   <li>Das ist nur eine Hilfe beim Wählen: Ein getipptes Datum außerhalb oder ein bestehender Einsatz außerhalb wird nie
 *       abgelehnt, er trägt die WARNUNG "Einsatz liegt außerhalb der Beschäftigung." (siehe ArbeitRechnung.warnungen).</li>
 * </ul>
 */
public final class EinsatzDatum {

    /** Tooltip am gesperrten Datum, solange kein Job-Profil gewählt ist. */
    public static final String ZUERST_JOB_PROFIL = Sprache.t("Wähle zuerst ein Job-Profil.", "Choose a job profile first.");

    private EinsatzDatum() {
    }

    /** Der Grund, warum das Datum gesperrt ist; null, wenn ein Job-Profil gewählt ist. */
    public static String gesperrtGrund(boolean jobProfilGewaehlt) {
        return jobProfilGewaehlt ? null : ZUERST_JOB_PROFIL;
    }

    /** Ist der Tag im Picker wählbar? (Grenzen dürfen null sein = keine Einschränkung.) */
    public static boolean waehlbar(LocalDate tag, LocalDate seit, LocalDate bis) {
        return tag != null && (seit == null || !tag.isBefore(seit)) && (bis == null || !tag.isAfter(bis));
    }

    /** Tooltip eines grauen Tages: "Vor dem Beginn der Beschäftigung (01.03.2026)" bzw. "Nach dem Ende … (…)". */
    public static String graueTagHinweis(LocalDate tag, LocalDate seit, LocalDate bis) {
        if (seit != null && tag.isBefore(seit)) {
            return Sprache.t("Vor dem Beginn der Beschäftigung (", "Before the start of employment (") + format(seit) + ")";
        }
        if (bis != null && tag.isAfter(bis)) {
            return Sprache.t("Nach dem Ende der Beschäftigung (", "After the end of employment (") + format(bis) + ")";
        }
        return null;
    }

    private static String format(LocalDate datum) {
        return String.format("%02d.%02d.%d", datum.getDayOfMonth(), datum.getMonthValue(), datum.getYear());
    }
}
