package de.studienplaner.model;

import de.studienplaner.service.Sprache;

/**
 * In welchem Semester ein Modul angeboten wird, bzw. ob ein Semester ein
 * Winter- oder Sommersemester ist.
 */
public enum Semesterlage {
    // Anzeigename (EINE zentrale Bezeichnung für Spalte, Formular, Panel und Dropdown: "Nur WiSe", "Nur SoSe", "Jedes Semester"), Langname für Meldungen,
    // Kürzel z. B. für "Semester 3 (WiSe)", Auswahlname = Anzeigename.
    // Kürzel WiSe/SoSe bleiben deutsch: feste Begriffe deutscher Hochschulen (Semesterbezeichnung).
    WINTER(Sprache.t("Nur WiSe", "Winter only"), Sprache.t("Wintersemester", "Winter semester"), "WiSe", Sprache.t("Nur WiSe", "Winter only")),
    SOMMER(Sprache.t("Nur SoSe", "Summer only"), Sprache.t("Sommersemester", "Summer semester"), "SoSe", Sprache.t("Nur SoSe", "Summer only")),
    BEIDE(Sprache.t("Jedes Semester", "Every semester"), Sprache.t("Winter- und Sommersemester", "Winter and summer semester"), "WiSe/SoSe",
            Sprache.t("Jedes Semester", "Every semester")),
    // Das Handbuch sagt nichts dazu: Im Planer gilt das wie "keine Einschränkung" (wie BEIDE).
    UNBEKANNT(Sprache.t("Unbekannt", "Unknown"), Sprache.t("unbekannt", "unknown"), "?", Sprache.t("Unbekannt", "Unknown"));

    private final String anzeigename;
    private final String langname;
    private final String kuerzel;
    private final String auswahlname;

    Semesterlage(String anzeigename, String langname, String kuerzel, String auswahlname) {
        this.anzeigename = anzeigename;
        this.langname = langname;
        this.kuerzel = kuerzel;
        this.auswahlname = auswahlname;
    }

    /** Kurzform, z. B. "WiSe". */
    public String getKuerzel() {
        return kuerzel;
    }

    public String getAnzeigename() {
        return anzeigename;
    }

    /** Ausgeschriebener Name für Meldungen, z. B. "Sommersemester". */
    public String getLangname() {
        return langname;
    }

    /** Der Eintrag im Dropdown "Angeboten": dieselbe Bezeichnung wie die Anzeige (Nur WiSe, Nur SoSe, Jedes Semester, Unbekannt). */
    public String getAuswahlname() {
        return auswahlname;
    }

    /** Schränkt das Modul das Semester nicht ein (BEIDE und UNBEKANNT)? Dann ist es in jedem Semester planbar. */
    public boolean istUneingeschraenkt() {
        return this == BEIDE || this == UNBEKANNT;
    }

    /** Die jeweils andere Lage: WINTER ↔ SOMMER. BEIDE und UNBEKANNT bleiben, wie sie sind. */
    public Semesterlage andere() {
        return switch (this) {
            case WINTER -> SOMMER;
            case SOMMER -> WINTER;
            case BEIDE, UNBEKANNT -> this;
        };
    }
}
