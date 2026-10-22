package de.studienplaner.service;

/**
 * Die Hilfe zur Wertung, EINMAL zentral: Tipp-Zeilen und Tooltip im Formular des Modulbereichs, im Formular des Moduls und im
 * Reiter "Wertungen" der Prognose. Der Text nennt keinen Studiengang, keine Paragraphen und keine Hochschule, damit er überall
 * stimmt: Welche Wertung gilt, steht in der Prüfungsordnung des jeweiligen Studiengangs.
 */
public final class WertungsHilfe {

    private WertungsHilfe() {
    }

    public static final String TIPP_BEREICH =
            "Welche Wertung gilt, hängt von deinem Studiengang ab. Fahre mit der Maus darüber für Details.";
    public static final String TIPP_MODUL = "Meist gilt „Wie der Bereich“. Fahre mit der Maus darüber für Details.";
    /** Zusatz hinter dem Satz "Änderungen werden sofort gespeichert." im Reiter "Wertungen". */
    public static final String TIPP_SEITE_ZUSATZ = "Welche Wertung gilt, hängt von deinem Studiengang ab. Fahre mit der Maus darüber für Details.";

    public static final String TOOLTIP =
            "Die Wertung bestimmt, wie stark ein Bereich in die Gesamtnote eingeht.\n"
                    + "• Zählt normal: Note mal CP (Standard).\n"
                    + "• Zählt vierfach: zum Beispiel die Bachelorarbeit.\n"
                    + "• Zählt nicht: zum Beispiel Proseminar oder Freier Wahlbereich.\n"
                    + "Das ist von Studiengang zu Studiengang verschieden. So findest du es heraus: Öffne die Prüfungsordnung und "
                    + "die Fachspezifischen Bestimmungen deines Studiengangs (meist als PDF auf der Website deiner Fakultät) und "
                    + "suche den Abschnitt zur Bildung der Gesamtnote. Dort steht, welche Module mit welchem Gewicht zählen. "
                    + "Im Zweifel frage das Prüfungsamt schriftlich.";

    /** Die Tipp-Zeile im Reiter "Wertungen": der Speicher-Hinweis plus der Zusatz. */
    public static String tippSeite() {
        return PrognoseText.WERTUNGEN_TIPP + " " + TIPP_SEITE_ZUSATZ;
    }
}
