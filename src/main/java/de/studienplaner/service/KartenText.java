package de.studienplaner.service;

/** Texte der Streckenkarte. */
public final class KartenText {

    public static final String NICHT_GELADEN = Sprache.t("Karte nicht geladen (kein Internet?). Die Linie stimmt trotzdem.",
            "Map not loaded (no internet?). The route line is still correct.");
    public static final String QUELLE = "© OpenStreetMap-Mitwirkende"; // bleibt deutsch: Quellenangabe der Kartendaten, in beiden Sprachen gleich

    private KartenText() {
    }
}
