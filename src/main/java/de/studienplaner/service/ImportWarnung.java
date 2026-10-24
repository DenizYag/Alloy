package de.studienplaner.service;

/**
 * Eine Abweichung beim Auslesen, die den Import nicht stoppt.
 *
 * @param zeile Zeilennummer im eingefügten Text (ab 1) bzw. Seite im Handbuch; 0 = gilt allgemein
 * @param text  der Hinweis in einfachen Worten
 * @param stufe wie wichtig er ist (die Vorschau gruppiert danach)
 */
public record ImportWarnung(int zeile, String text, Stufe stufe) {

    /** NICHT_UEBERNOMMEN: etwas fehlt im neuen Profil; PRUEFEN: bitte ansehen; INFO: nur zur Kenntnis. */
    public enum Stufe { NICHT_UEBERNOMMEN, PRUEFEN, INFO }

    /** Ein Hinweis der Stufe PRUEFEN. */
    public ImportWarnung(int zeile, String text) {
        this(zeile, text, Stufe.PRUEFEN);
    }

    public static ImportWarnung nichtUebernommen(int zeile, String text) {
        return new ImportWarnung(zeile, text, Stufe.NICHT_UEBERNOMMEN);
    }

    public static ImportWarnung info(int zeile, String text) {
        return new ImportWarnung(zeile, text, Stufe.INFO);
    }
}
