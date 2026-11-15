package de.studienplaner.service;

/**
 * Alle Orte der App, zu denen man mit der Schnellnavigation (und den Kacheln des Menüs) springt. Die Reihenfolge der Konstanten
 * ist die Reihenfolge in den Listen. Orte ohne Gruppe (Menü, Optionen, Profil bearbeiten) stehen nicht in einer Liste; sie
 * gibt es, damit die App immer weiß, wo der Nutzer ist. Die Versuchsseite fehlt absichtlich: Sie braucht ein gewähltes Modul
 * und ist über den Link im Modul-Panel erreichbar.
 */
public enum Navigationsziel {
    MENUE(NavigationText.MENUE, null, true),
    MODULBEREICHE("Modulbereiche", NavigationsGruppe.STUDIUM, true),
    MODULE("Module", NavigationsGruppe.STUDIUM, true),
    KLAUSUREN("Klausurübersicht", NavigationsGruppe.STUDIUM, true),
    PROGNOSE("Prognose", NavigationsGruppe.STUDIUM, true),
    PLANER("Klausur-Planer", NavigationsGruppe.PLANUNG, true),
    KALENDER("Kalender", NavigationsGruppe.PLANUNG, true),
    LERNPLANER("Lern-Planer", NavigationsGruppe.PLANUNG, true),
    SEMESTERPLANER("Semester-Planer", NavigationsGruppe.PLANUNG, false),
    ARBEIT_EINSAETZE("Einsätze", NavigationsGruppe.ARBEIT, true),
    ARBEIT_JOBPROFILE("Job-Profile", NavigationsGruppe.ARBEIT, true),
    ARBEIT_STUNDENKONTO("Stundenkonto", NavigationsGruppe.ARBEIT, true),
    OPTIONEN("Allgemeine Optionen", null, true),
    PROFIL_BEARBEITEN("Profil bearbeiten", null, true),
    KLAUSUR_IMPORT("Klausur-Termin-Import", null, true),
    ICS_IMPORT("Kalender-Import (ICS)", null, true);

    private final String titel;
    private final NavigationsGruppe gruppe;
    private final boolean gebaut;

    Navigationsziel(String titel, NavigationsGruppe gruppe, boolean gebaut) {
        this.titel = titel;
        this.gruppe = gruppe;
        this.gebaut = gebaut;
    }

    public String getTitel() {
        return titel;
    }

    /** Die Gruppe, in deren Liste das Ziel steht; null bei Menü, Optionen und Profil bearbeiten. */
    public NavigationsGruppe getGruppe() {
        return gruppe;
    }

    /** Gibt es die Seite schon? Sonst steht sie grau mit "Bald verfügbar" in der Liste. */
    public boolean istGebaut() {
        return gebaut;
    }

    /** Ein Reiter der Seite Arbeit (Einsätze, Job-Profile, Stundenkonto)? */
    public boolean istArbeitReiter() {
        return gruppe == NavigationsGruppe.ARBEIT;
    }
}
