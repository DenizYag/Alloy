package de.studienplaner.service;

/**
 * Reine Regel (ohne JavaFX): Was das Formular "Weiteren Versuch eintragen" aus der gewählten Zeile der Klausurübersicht vorbelegt.
 * Modell: Ein Modul hat mehrere Versuche, jeder Versuch hat ein Semester und einen Termin (1. oder 2. Termin im Semester,
 * nicht gespeichert = 1. Termin); pro Semester gibt es je Termin höchstens einen Versuch. Der Vorschlag ist der nächste
 * mögliche Versuch: Nach dem 1. Termin kommt der 2. Termin im selben Semester, nach dem 2. Termin der 1. Termin im nächsten
 * Semester. Die Versuchsnummer ergibt sich danach von selbst aus der Reihenfolge der Versuche. Ob das Semester zum Modul passt
 * (Semesterlage) und der Termin frei ist, entscheidet wie immer das Formular mit den Listen des Service; ist der Vorschlag dort
 * nicht möglich, gilt dessen normale Vorbelegung.
 */
public final class VersuchVorschlag {

    public static final String KNOPF_NEU = Sprache.t("Versuch eintragen", "Add attempt");
    public static final String KNOPF_WEITERER = Sprache.t("Weiteren Versuch eintragen", "Add another attempt");

    /** Der Vorschlag; {@code null} in einem Feld = keine Vorgabe. */
    public record Vorschlag(Long modulId, Integer semester, Integer terminNr) {

        /** Ohne Modul gibt es nichts vorzubelegen. */
        public boolean leer() {
            return modulId == null;
        }
    }

    public static final Vorschlag LEER = new Vorschlag(null, null, null);

    private VersuchVorschlag() {
    }

    /** Die Beschriftung des Knopfs: mit gewählter Zeile "Weiteren Versuch eintragen", sonst "Versuch eintragen". */
    public static String knopfText(boolean zeileGewaehlt) {
        return zeileGewaehlt ? KNOPF_WEITERER : KNOPF_NEU;
    }

    public static final String GRUND_BESTANDEN = Sprache.t("Dieses Modul ist bereits bestanden.", "This module is already passed.");

    /** Grund der Sperre bei erreichter Höchstzahl, z. B. "Für dieses Modul sind schon alle 4 Versuche eingetragen." */
    public static String grundHoechstzahl(int maxVersuche) {
        return Sprache.englisch() ? "All " + maxVersuche + " attempts are already entered for this module."
                : "Für dieses Modul sind schon alle " + maxVersuche + " Versuche eingetragen.";
    }

    /**
     * Reine Sperrregel für "Weiteren Versuch eintragen": bestanden → gesperrt; Höchstzahl erreicht (nicht bestandene plus
     * eingeplante Versuche) → gesperrt; sonst (offen, geplant, nicht bestanden mit Versuchen übrig) frei.
     *
     * @return der Grund (Tooltip) oder {@code null} = der Knopf ist frei
     */
    public static String sperrgrund(boolean bestanden, int fehlversuche, int geplanteVersuche, int maxVersuche) {
        if (bestanden) {
            return GRUND_BESTANDEN;
        }
        return fehlversuche + geplanteVersuche >= maxVersuche ? grundHoechstzahl(maxVersuche) : null;
    }

    /** Der Vorschlag zur gewählten Zeile; ohne Zeile leer. Ohne Semester der Zeile bleibt nur das Modul vorbelegt. */
    public static Vorschlag fuer(KlausurZeile zeile) {
        return fuer(zeile, null);
    }

    /**
     * Wie oben; fehlt das Semester der Zeile, wird es aus dem Datum abgeleitet ({@code semesterAusDatum}, null = kein Datum
     * oder nicht ableitbar).
     */
    public static Vorschlag fuer(KlausurZeile zeile, Integer semesterAusDatum) {
        if (zeile == null) {
            return LEER;
        }
        return fuer(zeile.modulId(), zeile.semester() != null ? zeile.semester() : semesterAusDatum, zeile.terminNr());
    }

    /**
     * @param semester null = der Versuch hat kein Semester (nachgetragen): Es wird nur das Modul vorbelegt
     * @param terminNr null = 1. Termin
     */
    public static Vorschlag fuer(Long modulId, Integer semester, Integer terminNr) {
        if (modulId == null) {
            return LEER;
        }
        if (semester == null) {
            return new Vorschlag(modulId, null, null);
        }
        int termin = terminNr == null ? 1 : terminNr;
        return termin <= 1 ? new Vorschlag(modulId, semester, 2) : new Vorschlag(modulId, semester + 1, 1);
    }
}
