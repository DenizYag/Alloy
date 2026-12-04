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

    public static final String LINK = Sprache.t("Welche Wertung gilt für meinen Studiengang? ›", "Which weighting applies to my degree program? ›");
    public static final String TITEL = Sprache.t("Welche Wertung gilt?", "Which weighting applies?");

    private static final List<String> ZEILEN = List.of(
            Sprache.t("Das legt deine Uni fest. Je nach Studiengang kann es anders sein.",
                    "Your university decides this. It can differ between degree programs."),
            Sprache.t("Nachschauen: Prüfungsordnung und Fachspezifische Bestimmungen deines Studiengangs, im Abschnitt zur Gesamtnote. "
                    + "Meist stehen sie als PDF auf der Website deiner Fakultät.",
                    "Look it up in your exam regulations and subject-specific rules, in the section on the overall grade. "
                    + "They are usually a PDF on your faculty's website."),
            Sprache.t("Im Zweifel frage das Prüfungsamt schriftlich.", "If in doubt, ask the exam office in writing."),
            Sprache.t("Solange du es nicht nachgeschaut hast, rechnet die App mit „Zählt normal“.",
                    "Until you have checked, the app uses “Counts normally”."));

    /** Zusatzzeile nur im Modul-Formular. */
    public static final String ZEILE_MODUL = Sprache.t("„Wie der Bereich“ heißt: Das Modul nutzt die Wertung seines Modulbereichs.",
            "“Same as area” means: the module uses the weighting of its module area.");

    /** Die Sätze des Popovers; im Modul-Formular kommt als letzte Zeile die Erklärung von „Wie der Bereich“ dazu. */
    public static List<String> zeilen(boolean imModul) {
        List<String> liste = new ArrayList<>(ZEILEN);
        if (imModul) {
            liste.add(ZEILE_MODUL);
        }
        return liste;
    }

    /** Tooltip des Eintrags „Wie der Bereich“. */
    public static final String WIE_BEREICH_TIPP = Sprache.t("Das Modul nutzt die Wertung seines Modulbereichs.",
            "The module uses the weighting of its module area.");

    /** Ergänzung in Zeile 2 des Popovers „So wird gerechnet“. */
    public static final String POPOVER_ZUSATZ = Sprache.t("Welche Wertung für deine Module gilt, steht in der Prüfungsordnung deiner Uni.",
            "Which weighting applies to your modules is set in your university's exam regulations.");
}
