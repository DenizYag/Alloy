package de.studienplaner.service;

import java.util.List;

/**
 * Eine Gruppe der Schnellnavigation oben im Fenster (eine Pille mit Liste). Welche Gruppen es gibt und was in ihrer Liste steht,
 * bestimmt das Bereich-Register ({@link AppBereiche}): Jeder Bereich nennt seine Menügruppe; mehrere Bereiche dürfen sich eine
 * Gruppe teilen (Kalender und Lernen stehen beide in „Planung“). Zwei Gruppen mit gleichem Titel sind dieselbe.
 */
public record NavigationsGruppe(String titel) {

    public static final NavigationsGruppe STUDIUM = new NavigationsGruppe("Studium");
    public static final NavigationsGruppe PLANUNG = new NavigationsGruppe("Planung");
    public static final NavigationsGruppe ARBEIT = new NavigationsGruppe("Arbeit");

    public String getTitel() {
        return titel;
    }

    /** Die Einträge der Liste dieser Gruppe, oben nach unten (nur sichtbare Bereiche). */
    public List<Navigationsziel> eintraege() {
        return AppBereiche.eintraege(this);
    }

    /** Die sichtbaren Gruppen in der Reihenfolge der Leiste. */
    public static List<NavigationsGruppe> values() {
        return AppBereiche.gruppen();
    }
}
