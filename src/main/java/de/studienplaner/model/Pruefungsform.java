package de.studienplaner.model;

/** Die Form der Modulprüfung laut Modulhandbuch (Auswahl im Modul-Formular, "Sonstige" mit Freitext). */
public enum Pruefungsform {
    KLAUSUR("Klausur", "Klausur"),
    REFERAT_AUSARBEITUNG("Referat mit schriftlicher Ausarbeitung", "Referat"),
    MUENDLICH("Mündliche Prüfung", "Mündlich"),
    REFERAT_MUENDLICH("Referat und mündliche Prüfung", "Referat mündl."),
    PRAKTIKUMSABSCHLUSS("Praktikumsabschluss", "Praktikum"),
    ABSCHLUSSBERICHT("Abschlussbericht", "Bericht"),
    AUSARBEITUNG("Schriftliche Ausarbeitung", "Hausarbeit"),
    SONSTIGE("Sonstige", "Sonstige");

    private final String anzeigename;
    private final String kurzname;

    Pruefungsform(String anzeigename, String kurzname) {
        this.anzeigename = anzeigename;
        this.kurzname = kurzname;
    }

    /** Kurz für Tabellen und Auswahlen (nie abgeschnitten); der volle Name steht im Tooltip und im Modul-Formular. */
    public String getKurzname() {
        return kurzname;
    }

    public String getAnzeigename() {
        return anzeigename;
    }
}
