package de.studienplaner.service;

/** Die Einträge der Profil-Liste in der Leiste, von oben nach unten (alle immer klickbar). */
public enum ProfilAktion {
    BEARBEITEN("Profil ansehen"), // Runde 15: die Seite zeigt vor allem Level und Erfolge; bearbeiten geht dort weiter
    OPTIONEN("Einstellungen"),
    WECHSELN("Profil wechseln");

    private final String titel;

    ProfilAktion(String titel) {
        this.titel = titel;
    }

    public String getTitel() {
        return titel;
    }
}
