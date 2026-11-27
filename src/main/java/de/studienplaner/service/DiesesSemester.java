package de.studienplaner.service;

import java.util.List;
import java.util.Optional;

/**
 * Runde 13 (P4): der Inhalt der Box „Dieses Semester“ im Menü ({@link StudiengangService#diesesSemester}).
 *
 * @param semester das aktuelle Fachsemester
 * @param name     „S3 WiSe 26/27“ ({@link SemesterName})
 * @param module   die Module mit Versuch im aktuellen Semester, ohne bestandene; nach Prüfungstermin, ohne Termin zuletzt, dann Name
 * @param hinweis  „Ein neues Semester hat begonnen …“ ({@link StudiengangService#semesterHinweis}); leer, wenn das Semester passt
 */
public record DiesesSemester(int semester, String name, List<ModulTermin> module, Optional<String> hinweis) {

    /** So viele Module zeigt die Box; der Rest steht als „+n weitere“ da, damit die Box bei 1280 × 820 ins Menü passt. */
    public static final int HOECHSTENS = 6;

    /**
     * Ein Modul der Box.
     *
     * @param bereichFarbe Schlüssel der Bereichsfarbe (für den Chip); null ohne Bereich
     * @param termin       „10.02. · in 76 Tagen“ oder „noch kein Termin“ ({@link SemesterBoxText#termin})
     */
    public record ModulTermin(Long modulId, String name, String bereichName, String bereichFarbe, String termin) {
    }

    /** Die Module, die die Box zeigt (höchstens {@link #HOECHSTENS}). */
    public List<ModulTermin> ersteModule() {
        return module.subList(0, Math.min(HOECHSTENS, module.size()));
    }

    /** Wie viele Module nicht mehr in die Box passen. */
    public int weitere() {
        return Math.max(0, module.size() - HOECHSTENS);
    }
}
