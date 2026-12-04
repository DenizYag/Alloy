package de.studienplaner.service;

/** Runde 15d: Texte der Akzentfarbe (Profil › Akzentfarbe). */
public final class AkzentText {

    public static final String TITEL = Sprache.t("Akzentfarbe", "Accent color");

    private AkzentText() {
    }

    public static String name(AkzentFarbe farbe) {
        return switch (farbe) {
            case TUERKIS -> Sprache.t("Türkis", "Turquoise");
            case PINK -> Sprache.t("Pink", "Pink");
            case ROT -> Sprache.t("Rot", "Red");
            case GELB -> Sprache.t("Gelb", "Yellow");
            case GRUEN -> Sprache.t("Grün", "Green");
            case VIOLETT -> Sprache.t("Violett", "Purple");
            case ORANGE -> Sprache.t("Orange", "Orange");
            case BLAU -> Sprache.t("Blau", "Blue");
        };
    }
}
