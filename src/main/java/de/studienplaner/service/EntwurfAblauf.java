package de.studienplaner.service;

/**
 * Was ein mehrstufiger Ablauf können muss, damit er zwischengespeichert und später fortgesetzt werden kann (Zustand als Text und
 * zurück). Der Text enthält nur den ausgewerteten Stand, nie den Rohtext eines Imports und nie einen Personennamen.
 */
public interface EntwurfAblauf {

    EntwurfService.Art art();

    /** Der aktuelle Schritt, ab 0. */
    int schritt();

    /** Wie viele Schritte der Ablauf hat. */
    int schritteGesamt();

    /** Kurze Beschreibung für die Rückfrage, zum Beispiel "Lernplan WiSe 2026/27" oder "Stine-Import". */
    String beschreibung();

    /** Unterscheidet mehrere Entwürfe der Art (Lernplan: die Semesternummer); null = höchstens ein Entwurf der Art. */
    default String schluessel() {
        return null;
    }

    /** Der Zustand als Text. */
    String entwurfAlsText();

    /** Stellt den Zustand wieder her und geht in den gespeicherten Schritt. @throws EntwurfUnlesbar wenn der Text nicht passt */
    void entwurfLaden(String daten, int schritt);
}
