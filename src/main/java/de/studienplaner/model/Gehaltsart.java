package de.studienplaner.model;

import java.util.List;

/**
 * Wie ein Gehalt (monatlich) berechnet wird. Die Namen und die Erklärungssätze stehen nur hier und werden überall benutzt
 * (Auswahlmenü, Tooltips, Monatszeile, Tabelle, Statistik). Die Enum-Namen und die Berechnung sind unverändert.
 * <ul>
 *   <li>FEST: Jeden Monat derselbe Betrag, den man selbst einträgt.</li>
 *   <li>NACH_STUNDEN: Stundenlohn mal die wirklich gearbeiteten Stunden des Monats (Ist).</li>
 *   <li>NACH_SOLL_STUNDEN: Stundenlohn mal vereinbarte Wochenstunden mal Wochen pro Monat, jeden Monat gleich.</li>
 * </ul>
 */
public enum Gehaltsart {
    FEST("Festes Monatsgehalt", "Fester Betrag",
            "Jeden Monat derselbe Betrag, den du selbst einträgst."),
    NACH_STUNDEN("Stundenlohn × Ist-Stunden", "× Ist-Stunden",
            "Du wirst für die Stunden bezahlt, die du wirklich arbeitest."),
    NACH_SOLL_STUNDEN("Stundenlohn × Soll-Stunden", "× Soll-Stunden",
            "Jeden Monat gleich viel: Stundenlohn × vereinbarte Wochenstunden × Wochen pro Monat.");

    private final String anzeigename;
    private final String kurzname;
    private final String erklaerung;

    Gehaltsart(String anzeigename, String kurzname, String erklaerung) {
        this.anzeigename = anzeigename;
        this.kurzname = kurzname;
        this.erklaerung = erklaerung;
    }

    /** Der Name im Auswahlmenü und in allen Texten. */
    public String getAnzeigename() {
        return anzeigename;
    }

    /** Kurzform für enge Zellen (Monatszeile); der volle Name steht im Tooltip. */
    public String getKurzname() {
        return kurzname;
    }

    /** Eine Mini-Erklärung in genau einem Satz (Hover-Hinweis). */
    public String getErklaerung() {
        return erklaerung;
    }

    /** Bei dieser Berechnung ist der Betrag ein Stundenlohn (sonst das Monatsgehalt). */
    public boolean hatStundenlohn() {
        return this != FEST;
    }

    /** Die Einträge des Auswahlmenüs in dieser Reihenfolge: Soll-Stunden, Ist-Stunden, Festes Monatsgehalt. */
    public static List<Gehaltsart> auswahl() {
        return List.of(NACH_SOLL_STUNDEN, NACH_STUNDEN, FEST);
    }
}
