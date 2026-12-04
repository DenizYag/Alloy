package de.studienplaner.service;

/** Die Einträge der Profil-Liste in der Leiste, von oben nach unten (alle immer klickbar). */
public enum ProfilAktion {
    BEARBEITEN(Sprache.t("Profil ansehen", "View profile")), // Runde 15: die Seite zeigt vor allem Level und Erfolge; bearbeiten geht dort weiter
    OPTIONEN(Sprache.t("Einstellungen", "Settings")),
    WECHSELN(Sprache.t("Profil wechseln", "Switch profile"));

    private final String titel;

    ProfilAktion(String titel) {
        this.titel = titel;
    }

    public String getTitel() {
        return titel;
    }
}
