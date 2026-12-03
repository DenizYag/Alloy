package de.studienplaner.service;

/**
 * Runde 15d: die wählbaren Akzentfarben (Türkis = Standard). Reine Logik: Speicherwert ↔ Farbe und Name der Style-Klasse;
 * die Farbwerte stehen nur in studienplaner.css (.root.akzent-&lt;name&gt;).
 */
public enum AkzentFarbe {
    TUERKIS, PINK, ROT, GELB, GRUEN, VIOLETT, ORANGE, BLAU;

    /** Einstellung DATEN_AKZENT. */
    public static final String EINSTELLUNG = "AKZENT";

    /** Die Style-Klasse am Wurzelknoten, zum Beispiel {@code akzent-pink}. */
    public String klasse() {
        return "akzent-" + name().toLowerCase();
    }

    /** Die Klasse der Auswahlkreise im Profil. */
    public String wahlKlasse() {
        return "akzent-wahl-" + name().toLowerCase();
    }

    /** Gespeicherter Wert → Farbe; leer, unbekannt oder kaputt = Türkis. */
    public static AkzentFarbe von(String wert) {
        for (AkzentFarbe f : values()) {
            if (f.name().equals(wert)) {
                return f;
            }
        }
        return TUERKIS;
    }
}
