package de.studienplaner.service;

/**
 * Wie die App die Punkte für Module nennt (rein, ohne JavaFX und Datenbank): Standard "LP", einstellbar pro Profil als "CP", "ECTS"
 * oder "Credits" (Option {@link Option#EINHEIT_BEZEICHNUNG}). Die EINZIGE Stelle, an der das Wort steht: Alle sichtbaren Texte der App
 * nutzen {@link #name()} oder eine Vorlage mit dem Platzhalter {@value #PLATZHALTER} ({@link #text}); ein Textliteral mit "CP" gibt es
 * sonst nirgends in {@code src/main} ({@code UiRegelnTest}). Bezeichner, Datenbankspalten und Kommentare behalten ihre Namen.
 * <p>
 * Die Bezeichnung des GERADE geöffneten Profils steht hier (ein Profil nach dem anderen); die Oberfläche setzt sie beim Öffnen eines
 * Profils und nach einer Änderung der Option. Ohne geöffnetes Profil gilt der Standard LP.
 */
public final class Leistungseinheit {

    /** Der Platzhalter in Textvorlagen, z. B. {@code "Mindest-{LP}"}. */
    public static final String PLATZHALTER = "{LP}";

    /** Die vier Bezeichnungen; die Reihenfolge ist der gespeicherte Wert der Option (0 bis 3, Standard 0 = LP). */
    public enum Bezeichnung {
        LP("LP", Sprache.t("LP (Leistungspunkte)", "LP (credit points)")),
        CP("CP", "CP (Credit Points)"),
        ECTS("ECTS", "ECTS"),
        CREDITS("Credits", "Credits");

        private final String kurz;
        private final String auswahl;

        Bezeichnung(String kurz, String auswahl) {
            this.kurz = kurz;
            this.auswahl = auswahl;
        }

        /** Das Wort in den Texten der App: "LP", "CP", "ECTS", "Credits". */
        public String kurz() {
            return kurz;
        }

        /** Der Text in der Auswahl der Optionen: "LP (Leistungspunkte)" usw. */
        public String auswahl() {
            return auswahl;
        }

        /** Der gespeicherte Wert der Option. */
        public int wert() {
            return ordinal();
        }

        /** Die Bezeichnung zu einem gespeicherten Wert; ein unbekannter Wert ergibt den Standard LP. */
        public static Bezeichnung von(int wert) {
            Bezeichnung[] alle = values();
            return wert >= 0 && wert < alle.length ? alle[wert] : LP;
        }
    }

    private static volatile Bezeichnung aktuell = Bezeichnung.LP;

    private Leistungseinheit() {
    }

    /** Das Wort für die Punkte im aktuellen Profil: "LP", "CP", "ECTS" oder "Credits". */
    public static String name() {
        return aktuell.kurz();
    }

    /** Die gerade geltende Bezeichnung. */
    public static Bezeichnung aktuell() {
        return aktuell;
    }

    /** Legt die Bezeichnung des geöffneten Profils fest (null = Standard). */
    public static void setzen(Bezeichnung bezeichnung) {
        aktuell = bezeichnung == null ? Bezeichnung.LP : bezeichnung;
    }

    /** Zurück zum Standard (kein Profil geöffnet). */
    public static void zuruecksetzen() {
        aktuell = Bezeichnung.LP;
    }

    /** Setzt in einer Vorlage jeden Platzhalter {@value #PLATZHALTER} durch die Bezeichnung des Profils. */
    public static String text(String vorlage) {
        return vorlage == null ? null : vorlage.replace(PLATZHALTER, name());
    }

    /** Wie {@link #text}, aber für eine ausdrücklich genannte Bezeichnung (ohne die gerade geltende zu ändern). */
    public static String text(String vorlage, Bezeichnung bezeichnung) {
        return vorlage == null ? null : vorlage.replace(PLATZHALTER, bezeichnung.kurz());
    }
}
