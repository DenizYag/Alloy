package de.studienplaner.service;

/**
 * Die Hilfe zur Wertung, EINMAL zentral: sichtbare Tipp-Zeilen im Formular des Modulbereichs, im Formular des Moduls und im Reiter
 * "Wertungen" der Prognose. Die App kennt die Regel der Uni nicht; der Text verweist auf die Prüfungsordnung und nennt keinen
 * Studiengang, keine Paragraphen und keine Hochschule. Die Tooltips der einzelnen Werte stehen in {@code model/Wertung}.
 */
public final class WertungsHilfe {

    private WertungsHilfe() {
    }

    /** Tipp-Zeile beim Modulbereich und im Reiter "Wertungen". */
    public static final String TIPP_BEREICH =
            "Welche Wertung gilt, legt deine Uni fest, und sie kann je Studiengang anders sein. Du findest sie in der "
                    + "Prüfungsordnung und den Fachspezifischen Bestimmungen deines Studiengangs, im Abschnitt zur Gesamtnote. "
                    + "Solange du es nicht nachgeschaut hast, rechnet die App mit „Zählt normal“.";

    /** Tipp-Zeile im Modul-Formular (dort gilt meist „Wie der Bereich“). */
    public static final String TIPP_MODUL =
            "Meist gilt „Wie der Bereich“. Weicht deine Prüfungsordnung davon ab (zum Beispiel bei einer Abschlussarbeit), "
                    + "wähle hier die Wertung des Moduls. Nachschauen: Prüfungsordnung und Fachspezifische Bestimmungen, Abschnitt "
                    + "zur Gesamtnote.";

    /** Tooltip des Eintrags „Wie der Bereich“. */
    public static final String WIE_BEREICH_TIPP = "Das Modul nutzt die Wertung seines Modulbereichs.";

    /** Ergänzung in Zeile 2 des Popovers „So wird gerechnet“. */
    public static final String POPOVER_ZUSATZ = "Welche Wertung für deine Module gilt, steht in der Prüfungsordnung deiner Uni.";
}
