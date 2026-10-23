package de.studienplaner.service;

/** Die Einträge der Profil-Liste in der Leiste, von oben nach unten (alle immer klickbar). */
public enum ProfilAktion {
    BEARBEITEN("Profil bearbeiten"),
    OPTIONEN("Allgemeine Optionen"),
    WECHSELN("Profil wechseln");

    private final String titel;

    ProfilAktion(String titel) {
        this.titel = titel;
    }

    public String getTitel() {
        return titel;
    }
}
