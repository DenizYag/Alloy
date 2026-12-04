package de.studienplaner.model;

/**
 * Woher der Wert eines Modulfelds stammt. Gespeichert wird der Name als Text (Tabelle modul_herkunft), keine Enum-Spalte.
 * Bearbeitet der Nutzer ein Feld, wird seine Herkunft MANUELL.
 */
public enum Herkunft {
    PDF(de.studienplaner.service.Sprache.t("Modulhandbuch", "Module handbook")),
    STINE("Stine"),
    VORSCHLAG(de.studienplaner.service.Sprache.t("Vorschlag der App", "App suggestion")),
    MANUELL(de.studienplaner.service.Sprache.t("Manuell eingetragen", "Entered manually"));

    private final String quelle;

    Herkunft(String quelle) {
        this.quelle = quelle;
    }

    /** Der Text für den Tooltip der Marke: "Quelle: Modulhandbuch". */
    public String getQuelle() {
        return quelle;
    }
}
