package de.studienplaner.model;

import de.studienplaner.service.Sprache;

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
    FEST(Sprache.t("Festes Monatsgehalt", "Fixed monthly salary"), Sprache.t("Fester Betrag", "Fixed amount"),
            Sprache.t("Du bekommst jeden Monat denselben Betrag.", "You get the same amount every month.")),
    NACH_STUNDEN(Sprache.t("Stundenlohn × Ist-Stunden", "Hourly wage × actual hours"), Sprache.t("× Ist-Stunden", "× actual hours"),
            Sprache.t("Du bekommst Geld für die Stunden, die du wirklich arbeitest.", "You get paid for the hours you actually work.")),
    NACH_SOLL_STUNDEN(Sprache.t("Stundenlohn × Soll-Stunden", "Hourly wage × agreed hours"), Sprache.t("× Soll-Stunden", "× agreed hours"),
            Sprache.t("Du sollst auf deine vereinbarten Stunden kommen. Dafür gibt es jeden Monat gleich viel Gehalt.",
                    "You are meant to reach your agreed hours. In return, the salary is the same every month."));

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

    /** Der Name im Auswahlmenü: Das alte "Festes Monatsgehalt" trägt den Zusatz "(alt)". */
    public String getAuswahlname() {
        return this == FEST ? anzeigename + Sprache.t(" (alt)", " (legacy)") : anzeigename;
    }

    /**
     * Die Einträge des Auswahlmenüs für neue Profile in dieser Reihenfolge: Soll-Stunden, Ist-Stunden. "Festes Monatsgehalt"
     * wird nicht mehr angeboten; ein bestehendes Profil mit diesem Wert behält ihn (der Eintrag kommt dann dazu).
     */
    public static List<Gehaltsart> auswahl() {
        return List.of(NACH_SOLL_STUNDEN, NACH_STUNDEN);
    }
}
