package de.studienplaner.service;

/** Alle Texte des Stine-Imports an einer Stelle (Fehler und Warnungen in einfachen Worten, ohne Auslassungspunkte). */
public final class ImportText {

    private ImportText() {
    }

    // Leistungskonto
    public static final String KONTO_LEER = "Es wurde kein Text eingefügt. Kopiere den Text aus Stine und füge ihn hier ein.";
    public static final String KONTO_UNLESBAR =
            "Das sieht nicht nach einem Leistungskonto aus. Kopiere den Text aus Stine noch einmal vollständig.";
    public static final String KONTO_ENDE =
            "Der Text endet früher als erwartet. Kopiere den Text aus Stine noch einmal vollständig.";
    public static final String KONTO_SCHLUSS_FEHLT = "Die Schlusszeilen mit den Gesamtangaben fehlen.";

    public static String unbekannteZeile(String zeile) {
        return "Diese Zeile wurde nicht verstanden und übersprungen: \"" + kurz(zeile) + "\".";
    }

    public static String unbekannterStatus(String status) {
        return "Der Status \"" + kurz(status) + "\" ist neu. Er wurde als Text übernommen.";
    }

    public static String unleserlicheNote(String note) {
        return "Die Note \"" + kurz(note) + "\" ist nicht plausibel und wurde ignoriert.";
    }

    public static String modulOhneAbschluss(String kuerzel) {
        return "Das Modul " + kuerzel + " ist unvollständig kopiert und wurde nicht gelesen.";
    }

    public static String zuvielZahlen(String kuerzel) {
        return "Beim Modul " + kuerzel + " stehen mehr Zahlen als erwartet. Die überzähligen wurden ignoriert.";
    }

    public static String bereichSumme(String bereich, String gezaehlt, String angegeben) {
        return Leistungseinheit.text("Im Bereich \"" + kurz(bereich) + "\" ergeben die bestandenen Module " + gezaehlt
                + " {LP}, angegeben sind " + angegeben + " {LP}.");
    }

    public static String gesamtSumme(String gezaehlt, String angegeben) {
        return Leistungseinheit.text("Alle bestandenen Module ergeben " + gezaehlt + " {LP}, angegeben sind " + angegeben
                + " {LP}.");
    }

    public static String mindestSumme(String summe, String erforderlich) {
        return Leistungseinheit.text("Die Bereiche verlangen zusammen " + summe + " {LP}, für den Abschluss sind "
                + erforderlich + " {LP} erforderlich.");
    }

    // Modulhandbuch
    public static final String HANDBUCH_LEER = "Das PDF enthält keinen lesbaren Text. Ist es ein eingescanntes Dokument?";
    public static final String HANDBUCH_UNLESBAR =
            "Das sieht nicht nach einem Modulhandbuch aus. Wähle das PDF mit den Modulbeschreibungen deines Studiengangs.";
    public static final String HANDBUCH_DATEI = "Die Datei konnte nicht als PDF gelesen werden. Wähle eine andere Datei.";

    public static String feldUnlesbar(String kuerzel, String feld) {
        return "Beim Modul " + kuerzel + " konnte \"" + feld + "\" nicht gelesen werden. Das Feld bleibt leer.";
    }

    public static String kuerzelFehlt(int seite) {
        return "Auf Seite " + seite + " beginnt ein Modul ohne Kürzel. Es wurde übersprungen.";
    }

    public static String doppeltesModul(String kuerzel) {
        return "Das Kürzel " + kuerzel + " steht mehrfach im Handbuch. Das erste Modul gilt.";
    }

    public static String kurzform(String kuerzel) {
        return "Das Modul " + kuerzel + " ist im Handbuch nur kurz beschrieben. Die Semesterlage ist ein Vorschlag.";
    }

    private static String kurz(String text) {
        String t = text == null ? "" : text.strip();
        return t.length() > 40 ? t.substring(0, 40) : t;
    }
}
