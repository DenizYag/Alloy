package de.studienplaner.service;

/** Runde 15d: Texte der Akzentfarbe (Profil › Akzentfarbe). */
public final class AkzentText {

    public static final String TITEL = "Akzentfarbe";

    private AkzentText() {
    }

    public static String name(AkzentFarbe farbe) {
        return switch (farbe) {
            case TUERKIS -> "Türkis";
            case PINK -> "Pink";
            case ROT -> "Rot";
            case GELB -> "Gelb";
            case GRUEN -> "Grün";
            case VIOLETT -> "Violett";
            case ORANGE -> "Orange";
            case BLAU -> "Blau";
        };
    }
}
