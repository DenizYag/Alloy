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

    /** Die sichtbaren Gruppen, in der Reihenfolge der Leiste (aus dem Bereich-Register). */
    public static List<NavigationsGruppe> gruppen() {
        return AppBereiche.gruppen();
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

    /**
     * Wechselt ein Klick auf {@code ziel} die Seite? Nicht auf die aktuelle, nicht auf eine ungebaute Seite und nicht auf eine Seite
     * eines ausgeschalteten Bereichs (Schutz für jeden Weg: Links, Tastatur, alte Rückwege).
     */
    public static boolean wechselt(Navigationsziel aktuell, Navigationsziel ziel) {
        return erreichbar(ziel) && ziel != aktuell;
    }

    /** Öffnet ein Klick die Seite NEU? Ja auf die aktuelle gebaute, sichtbare Seite (wie Neuladen, frischer Zustand). */
    public static boolean oeffnetNeu(Navigationsziel aktuell, Navigationsziel ziel) {
        return erreichbar(ziel) && ziel == aktuell;
    }

    private static boolean erreichbar(Navigationsziel ziel) {
        return ziel != null && ziel.istGebaut() && AppBereiche.sichtbar(ziel);
    }

    /**
     * Bleibt man bei einem Sprung auf derselben Seite (nur der Reiter wechselt)? Das gilt bei Arbeit: Einsätze, Job-Profile und
     * Stundenkonto sind eine Seite mit drei Reitern; die Seite lädt dann nicht neu.
     */
    public static boolean nurReiterWechsel(Navigationsziel aktuell, Navigationsziel ziel) {
        return aktuell != null && ziel != null && aktuell != ziel && aktuell.istArbeitReiter() && ziel.istArbeitReiter();
    }
}
