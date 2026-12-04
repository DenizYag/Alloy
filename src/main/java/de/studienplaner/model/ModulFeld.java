package de.studienplaner.model;

/** Die Felder eines Moduls, deren Herkunft gespeichert wird (Tabelle modul_herkunft, Schlüssel = Name der Konstante). */
public enum ModulFeld {
    KUERZEL(de.studienplaner.service.Sprache.t("Kürzel", "Abbreviation")),
    SEMESTERLAGE(de.studienplaner.service.Sprache.t("Angeboten", "Offered")),
    STUDIENLEISTUNG(de.studienplaner.service.Sprache.t("Studienleistung", "Coursework")),
    PRUEFUNGSFORM(de.studienplaner.service.Sprache.t("Prüfungsform", "Exam type")),
    PRUEFUNGSDAUER(de.studienplaner.service.Sprache.t("Prüfungsdauer", "Exam duration")),
    MUENDLICH_MOEGLICH(de.studienplaner.service.Sprache.t("Mündlich möglich", "Oral exam possible")),
    BENOTUNG(de.studienplaner.service.Sprache.t("Benotung", "Grading")),
    UEBUNGS_CP(de.studienplaner.service.Sprache.t("Übungs-{LP}", "Tutorial {LP}")),
    PRAESENZ(de.studienplaner.service.Sprache.t("Präsenz", "In-person hours")),
    SELBSTSTUDIUM(de.studienplaner.service.Sprache.t("Selbststudium laut Handbuch", "Self-study per handbook")),
    EIGENER_LERNAUFWAND(de.studienplaner.service.Sprache.t("Eigener Lernaufwand", "Own study effort"));

    private final String bezeichnung;

    ModulFeld(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    /** Die Bezeichnung als Vorlage; der Platzhalter {LP} wird mit der Leistungseinheit des Profils ersetzt (Leistungseinheit.text). */
    public String getBezeichnung() {
        return bezeichnung;
    }
}
