package de.studienplaner.model;

/** Die Form der Modulprüfung laut Modulhandbuch (Auswahl im Modul-Formular, "Sonstige" mit Freitext). */
public enum Pruefungsform {
    KLAUSUR("Klausur"),
    REFERAT_AUSARBEITUNG("Referat mit schriftlicher Ausarbeitung"),
    MUENDLICH("Mündliche Prüfung"),
    REFERAT_MUENDLICH("Referat und mündliche Prüfung"),
    PRAKTIKUMSABSCHLUSS("Praktikumsabschluss"),
    ABSCHLUSSBERICHT("Abschlussbericht"),
    AUSARBEITUNG("Schriftliche Ausarbeitung"),
    SONSTIGE("Sonstige");

    private final String anzeigename;

    Pruefungsform(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
    }
}
