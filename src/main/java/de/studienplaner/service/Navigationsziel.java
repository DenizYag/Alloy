package de.studienplaner.service;

/**
 * Alle Orte der App, zu denen man mit der Schnellnavigation (und den Kacheln des Menüs) springt. Zu welchem Bereich und welcher
 * Gruppe ein Ort gehört und wo er in der Liste steht, sagt das Bereich-Register ({@link AppBereiche}). Orte ohne Gruppe (Menü,
 * Optionen, Profil bearbeiten, Importe) stehen nicht in einer Liste; sie gibt es, damit die App immer weiß, wo der Nutzer ist. Die
 * Versuchsseite fehlt absichtlich: Sie braucht ein gewähltes Modul und ist über den Link im Modul-Panel erreichbar.
 */
public enum Navigationsziel {
    MENUE(NavigationText.MENUE, true),
    // Runde 15b: jede Gruppe der Leiste öffnet ihre Bereichs-Übersicht (Lifestyle: LIFESTYLE)
    STUDIUM_UEBERSICHT("Übersicht", true),
    PLANUNG_UEBERSICHT("Übersicht", true),
    ARBEIT_UEBERSICHT("Übersicht", true),
    MODULBEREICHE("Modulbereiche", true),
    MODULE("Module", true),
    KLAUSUREN("Klausurübersicht", true),
    PROGNOSE("Prognose", true),
    PLANER("Klausur-Planer", true),
    KALENDER("Kalender", true),
    LERNPLANER("Lern-Planer", true),
    SEMESTERPLANER("Semester-Planer", true),
    ARBEIT_EINSAETZE("Einsätze", true),
    ARBEIT_JOBPROFILE("Job-Profile", true),
    ARBEIT_STUNDENKONTO("Stundenkonto", true),
    NOTIZEN("Notizen", true),
    LERN_TIMER("Lern-Timer", true),
    LIFESTYLE("Übersicht", true), // Runde 9: erster Punkt im Bereich Lifestyle
    GEWICHT("Gewicht", true),
    SCHLAF("Schlaf", true),
    FITNESS("Sport", true),
    KOERPER("Körper", true),
    ERNAEHRUNG("Ernährung", true),
    FINANZEN("Finanzen", true),
    // Runde 15: Bereich Karriere (Gruppe Arbeit)
    BEWERBUNGEN("Bewerbungen", true),
    ZIELE("Ziele", true), // Runde 15: Ziele und Gewohnheiten (Gruppe Planung)
    JAHRESRUECKBLICK("Dein Jahr", true), // Runde 15: Rückblick, aus dem Profil erreichbar
    OPTIONEN("Einstellungen", true),
    PROFIL_BEARBEITEN("Profil ansehen", true), // Runde 15: Text „Profil ansehen“, Name bleibt
    KLAUSUR_IMPORT("Klausur-Termin-Import", true),
    ICS_IMPORT("Kalender-Import (ICS)", true);

    private final String titel;
    private final boolean gebaut;

    Navigationsziel(String titel, boolean gebaut) {
        this.titel = titel;
        this.gebaut = gebaut;
    }

    public String getTitel() {
        return titel;
    }

    /** Die Gruppe, in deren Liste das Ziel steht (aus dem Bereich-Register); null bei Menü, Optionen, Profil und Importen. */
    public NavigationsGruppe getGruppe() {
        return AppBereiche.gruppeVon(this);
    }

    /** Gibt es die Seite schon? Sonst steht sie grau mit "Bald verfügbar" in der Liste. */
    public boolean istGebaut() {
        return gebaut;
    }

    /** Die Bereichs-Übersicht einer Gruppe (der erste Punkt ihrer Liste, dorthin führt der Klick auf die Gruppe in der Leiste)? */
    public boolean istUebersicht() {
        return this == STUDIUM_UEBERSICHT || this == PLANUNG_UEBERSICHT || this == ARBEIT_UEBERSICHT || this == LIFESTYLE;
    }

    /** Ein Reiter der Seite Arbeit (Einsätze, Job-Profile, Stundenkonto)? */
    public boolean istArbeitReiter() {
        return this == ARBEIT_EINSAETZE || this == ARBEIT_JOBPROFILE || this == ARBEIT_STUNDENKONTO;
    }
}
