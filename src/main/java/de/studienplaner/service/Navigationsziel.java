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
    STUDIUM_UEBERSICHT(Sprache.t("Übersicht", "Overview"), true),
    PLANUNG_UEBERSICHT(Sprache.t("Übersicht", "Overview"), true),
    ARBEIT_UEBERSICHT(Sprache.t("Übersicht", "Overview"), true),
    MODULBEREICHE(Sprache.t("Modulbereiche", "Module areas"), true),
    MODULE(Sprache.t("Module", "Modules"), true),
    KLAUSUREN(Sprache.t("Klausurübersicht", "Exam overview"), true),
    PROGNOSE(Sprache.t("Prognose", "Forecast"), true),
    PLANER(Sprache.t("Klausur-Planer", "Exam planner"), true),
    KALENDER(Sprache.t("Kalender", "Calendar"), true),
    LERNPLANER(Sprache.t("Lern-Planer", "Study planner"), true),
    SEMESTERPLANER(Sprache.t("Semester-Planer", "Semester planner"), true),
    ARBEIT_EINSAETZE(Sprache.t("Einsätze", "Shifts"), true),
    ARBEIT_JOBPROFILE(Sprache.t("Job-Profile", "Job profiles"), true),
    ARBEIT_STUNDENKONTO(Sprache.t("Stundenkonto", "Hour balance"), true),
    NOTIZEN(Sprache.t("Notizen", "Notes"), true),
    LERN_TIMER(Sprache.t("Lern-Timer", "Study timer"), true),
    LIFESTYLE(Sprache.t("Übersicht", "Overview"), true), // Runde 9: erster Punkt im Bereich Lifestyle
    GEWICHT(Sprache.t("Gewicht", "Weight"), true),
    SCHLAF(Sprache.t("Schlaf", "Sleep"), true),
    FITNESS(Sprache.t("Sport", "Sports"), true),
    KOERPER(Sprache.t("Körper", "Body"), true),
    ERNAEHRUNG(Sprache.t("Ernährung", "Nutrition"), true),
    FINANZEN(Sprache.t("Finanzen", "Finances"), true),
    // Runde 15: Bereich Karriere (Gruppe Arbeit)
    BEWERBUNGEN(Sprache.t("Bewerbungen", "Applications"), true),
    ZIELE(Sprache.t("Ziele", "Goals"), true), // Runde 15: Ziele und Gewohnheiten (Gruppe Planung)
    JAHRESRUECKBLICK(Sprache.t("Dein Jahr", "Your year"), true), // Runde 15: Rückblick, aus dem Profil erreichbar
    OPTIONEN(Sprache.t("Einstellungen", "Settings"), true),
    PROFIL_BEARBEITEN(Sprache.t("Profil ansehen", "View profile"), true), // Runde 15: Text „Profil ansehen“, Name bleibt
    KLAUSUR_IMPORT(Sprache.t("Klausur-Termin-Import", "Exam date import"), true),
    ICS_IMPORT(Sprache.t("Kalender-Import (ICS)", "Calendar import (ICS)"), true);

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
