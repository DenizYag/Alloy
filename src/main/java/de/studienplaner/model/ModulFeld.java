package de.studienplaner.model;

/** Die Felder eines Moduls, deren Herkunft gespeichert wird (Tabelle modul_herkunft, Schlüssel = Name der Konstante). */
public enum ModulFeld {
    KUERZEL("Kürzel"),
    SEMESTERLAGE("Angeboten"),
    STUDIENLEISTUNG("Studienleistung"),
    PRUEFUNGSFORM("Prüfungsform"),
    PRUEFUNGSDAUER("Prüfungsdauer"),
    MUENDLICH_MOEGLICH("Mündlich möglich"),
    BENOTUNG("Benotung"),
    UEBUNGS_CP("Übungs-{LP}"),
    PRAESENZ("Präsenz"),
    SELBSTSTUDIUM("Selbststudium laut Handbuch"),
    EIGENER_LERNAUFWAND("Eigener Lernaufwand");

    private final String bezeichnung;

    ModulFeld(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    /** Die Bezeichnung als Vorlage; der Platzhalter {LP} wird mit der Leistungseinheit des Profils ersetzt (Leistungseinheit.text). */
    public String getBezeichnung() {
        return bezeichnung;
    }
}
