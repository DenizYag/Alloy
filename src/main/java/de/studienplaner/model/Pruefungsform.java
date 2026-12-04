package de.studienplaner.model;

import de.studienplaner.service.Sprache;

/** Die Form der Modulprüfung laut Modulhandbuch (Auswahl im Modul-Formular, "Sonstige" mit Freitext). */
public enum Pruefungsform {
    KLAUSUR(Sprache.t("Klausur", "Exam"), Sprache.t("Klausur", "Exam")),
    REFERAT_AUSARBEITUNG(Sprache.t("Referat mit schriftlicher Ausarbeitung", "Presentation with written paper"), Sprache.t("Referat", "Presentation")),
    MUENDLICH(Sprache.t("Mündliche Prüfung", "Oral exam"), Sprache.t("Mündlich", "Oral")),
    REFERAT_MUENDLICH(Sprache.t("Referat und mündliche Prüfung", "Presentation and oral exam"), Sprache.t("Referat mündl.", "Pres. + oral")),
    PRAKTIKUMSABSCHLUSS(Sprache.t("Praktikumsabschluss", "Internship completion"), Sprache.t("Praktikum", "Internship")),
    ABSCHLUSSBERICHT(Sprache.t("Abschlussbericht", "Final report"), Sprache.t("Bericht", "Report")),
    AUSARBEITUNG(Sprache.t("Schriftliche Ausarbeitung", "Written paper"), Sprache.t("Hausarbeit", "Paper")),
    SONSTIGE(Sprache.t("Sonstige", "Other"), Sprache.t("Sonstige", "Other"));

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
