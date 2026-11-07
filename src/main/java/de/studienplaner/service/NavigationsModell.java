package de.studienplaner.service;

import java.util.List;

/**
 * Reine Regeln der Schnellnavigation (ohne JavaFX): welche Gruppe gerade aktiv ist, wie ein Eintrag der Liste aussieht und ob
 * ein Klick die Seite wechselt.
 */
public final class NavigationsModell {

    /** Wie ein Eintrag der Liste dargestellt wird. */
    public enum Eintragszustand {
        /** Die Seite, auf der man gerade ist: markiert, ein Klick öffnet sie neu. */
        AKTUELL,
        /** Ein Klick wechselt die Seite. */
        KLICKBAR,
        /** Die Seite gibt es noch nicht: grau mit "Bald verfügbar", nicht klickbar. */
        GESPERRT
    }

    private NavigationsModell() {
    }

    /** Die Gruppen, in der Reihenfolge der Leiste. */
    public static List<NavigationsGruppe> gruppen() {
        return List.of(NavigationsGruppe.values());
    }

    /** Die Gruppe, die in der Leiste unterstrichen ist; null auf Menü, Optionen und Profil bearbeiten. */
    public static NavigationsGruppe aktiveGruppe(Navigationsziel aktuell) {
        return aktuell == null ? null : aktuell.getGruppe();
    }

    /** Zeigt die Leiste die Gruppen und "Menü"? Nicht auf dem Menü selbst (dort bleibt nur das Profilmenü). */
    public static boolean zeigtGruppen(Navigationsziel aktuell) {
        return aktuell != Navigationsziel.MENUE;
    }

    /** Der Zustand eines Eintrags der Liste, wenn man auf {@code aktuell} ist. */
    public static Eintragszustand zustand(Navigationsziel eintrag, Navigationsziel aktuell) {
        if (!eintrag.istGebaut()) {
            return Eintragszustand.GESPERRT;
        }
        return eintrag == aktuell ? Eintragszustand.AKTUELL : Eintragszustand.KLICKBAR;
    }

    /** Wechselt ein Klick auf {@code ziel} die Seite? Nicht auf die aktuelle und nicht auf eine ungebaute Seite. */
    public static boolean wechselt(Navigationsziel aktuell, Navigationsziel ziel) {
        return ziel != null && ziel.istGebaut() && ziel != aktuell;
    }

    /** Öffnet ein Klick die Seite NEU? Ja auf die aktuelle gebaute Seite (wie Neuladen, frischer Zustand). */
    public static boolean oeffnetNeu(Navigationsziel aktuell, Navigationsziel ziel) {
        return ziel != null && ziel.istGebaut() && ziel == aktuell;
    }

    /**
     * Bleibt man bei einem Sprung auf derselben Seite (nur der Reiter wechselt)? Das gilt bei Arbeit: Einsätze, Job-Profile und
     * Stundenkonto sind eine Seite mit drei Reitern; die Seite lädt dann nicht neu.
     */
    public static boolean nurReiterWechsel(Navigationsziel aktuell, Navigationsziel ziel) {
        return aktuell != null && ziel != null && aktuell != ziel && aktuell.istArbeitReiter() && ziel.istArbeitReiter();
    }
}
