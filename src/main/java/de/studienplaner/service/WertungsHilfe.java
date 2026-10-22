package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Die Hilfe zur Wertung, EINMAL zentral: das Popover hinter dem Link "Welche Wertung gilt für meinen Studiengang? ›" (Formular des
 * Modulbereichs, Formular des Moduls, Reiter "Wertungen" der Prognose). Die App kennt die Regel der Uni nicht; der Text verweist auf
 * die Prüfungsordnung und nennt keinen Studiengang, keine Paragraphen und keine Hochschule. Die Tooltips der einzelnen Werte stehen
 * in {@code model/Wertung}.
 */
public final class WertungsHilfe {

    private WertungsHilfe() {
    }

    public static final String LINK = "Welche Wertung gilt für meinen Studiengang? ›";
    public static final String TITEL = "Welche Wertung gilt?";

    private static final List<String> ZEILEN = List.of(
            "Das legt deine Uni fest. Je nach Studiengang kann es anders sein.",
            "Nachschauen: Prüfungsordnung und Fachspezifische Bestimmungen deines Studiengangs, im Abschnitt zur Gesamtnote. "
                    + "Meist stehen sie als PDF auf der Website deiner Fakultät.",
            "Im Zweifel frage das Prüfungsamt schriftlich.",
            "Solange du es nicht nachgeschaut hast, rechnet die App mit „Zählt normal“.");

    /** Zusatzzeile nur im Modul-Formular. */
    public static final String ZEILE_MODUL = "„Wie der Bereich“ heißt: Das Modul nutzt die Wertung seines Modulbereichs.";

    /** Die Sätze des Popovers; im Modul-Formular kommt als letzte Zeile die Erklärung von „Wie der Bereich“ dazu. */
    public static List<String> zeilen(boolean imModul) {
        List<String> liste = new ArrayList<>(ZEILEN);
        if (imModul) {
            liste.add(ZEILE_MODUL);
        }
        return liste;
    }

    /** Tooltip des Eintrags „Wie der Bereich“. */
    public static final String WIE_BEREICH_TIPP = "Das Modul nutzt die Wertung seines Modulbereichs.";

    /** Ergänzung in Zeile 2 des Popovers „So wird gerechnet“. */
    public static final String POPOVER_ZUSATZ = "Welche Wertung für deine Module gilt, steht in der Prüfungsordnung deiner Uni.";
}
