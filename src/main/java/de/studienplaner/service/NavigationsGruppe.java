package de.studienplaner.service;

import java.util.List;

/**
 * Eine Gruppe der Schnellnavigation oben im Fenster (eine Pille mit Liste). Welche Gruppen es gibt und was in ihrer Liste steht,
 * bestimmt das Bereich-Register ({@link AppBereiche}): Jeder Bereich nennt seine Menügruppe; mehrere Bereiche dürfen sich eine
 * Gruppe teilen (Kalender und Lernen stehen beide in „Planung“). Zwei Gruppen mit gleichem Titel sind dieselbe.
 */
public record NavigationsGruppe(String titel) {

    public static final NavigationsGruppe STUDIUM = new NavigationsGruppe(Sprache.t("Studium", "Studies"));
    public static final NavigationsGruppe PLANUNG = new NavigationsGruppe(Sprache.t("Planung", "Planning"));
    public static final NavigationsGruppe ARBEIT = new NavigationsGruppe(Sprache.t("Arbeit", "Work"));
    public static final NavigationsGruppe LEBEN = new NavigationsGruppe("Lifestyle");

    public String getTitel() {
        return titel;
    }

    /** Hat die Gruppe genau einen Eintrag, führt ein Klick auf die Pille direkt dorthin (keine Liste); sonst leer. */
    public java.util.Optional<Navigationsziel> direkt() {
        List<Navigationsziel> e = eintraege();
        return e.size() == 1 ? java.util.Optional.of(e.get(0)) : java.util.Optional.empty();
    }

    /**
     * Wohin der Klick auf die Gruppe führt (Runde 15b): ihre Bereichs-Übersicht; hat die Gruppe keine (nur ein Bereich ohne Übersicht ist
     * an), ihr erster Eintrag. Leer nur, wenn die Gruppe keinen Eintrag hat.
     */
    public java.util.Optional<Navigationsziel> uebersicht() {
        List<Navigationsziel> e = eintraege();
        return e.stream().filter(Navigationsziel::istUebersicht).findFirst().or(() -> e.stream().findFirst());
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
