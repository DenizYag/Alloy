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

    /**
     * So viele Module zeigt die Box; der Rest steht als „+n weitere“ da, damit die Box bei 1280 × 820 ins Menü passt und „Heute“ darüber
     * mindestens vier Einträge zeigt (Runde 13c: drei statt sechs).
     */
    public static final int HOECHSTENS = 3;
    /** Runde 13c: Bis zu so vielen Tagen vor der Prüfung ist der Termin hervorgehoben (Akzent und fett, nie nur Farbe). */
    public static final int BALD_TAGE = 7;

    /**
     * Ein Modul der Box.
     *
     * @param kuerzel      Runde 13c: das Kürzel wie überall ({@link ModulKuerzel#anzeigeNamen}); der volle Name steht im Tooltip
     * @param bereichFarbe Schlüssel der Bereichsfarbe (für den Chip); null ohne Bereich
     * @param tag          „10.02.“; null ohne Prüfungstermin
     * @param rest         „in 76 Tagen“; null ohne Prüfungstermin
     * @param bald         höchstens {@link #BALD_TAGE} Tage bis zur Prüfung
     */
    public record ModulTermin(Long modulId, String name, String kuerzel, String bereichName, String bereichFarbe, String tag, String rest,
                              boolean bald) {
    }

    /** Ist ein Prüfungstermin in so vielen Tagen bald? */
    public static boolean bald(long tage) {
        return tage <= BALD_TAGE;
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
