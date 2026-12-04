package de.studienplaner.service;

import de.studienplaner.model.ModulFeld;

/**
 * Die einfachen Erklärungen hinter dem "?" in "Weitere Angaben" (alle Texte an einer Stelle, rein). Das "?" gibt es nur bei den drei
 * Zeilen, die ohne Erklärung unklar bleiben (Studienleistung, Präsenz, Selbststudium laut Handbuch). Die Texte sind allgemein
 * formuliert und behaupten nichts, was nur an einer Uni gilt; was genau gilt, steht im Modulhandbuch.
 */
public final class ModulInfoText {

    public static final String STUDIENLEISTUNG = Sprache.t("Eine Leistung, die du zusätzlich zur Prüfung erbringen musst, zum Beispiel "
            + "Übungsblätter oder ein Referat. Sie ist oft Voraussetzung für die Prüfung. Was genau gilt, steht im Modulhandbuch.",
            "Work you must do in addition to the exam, for example exercise sheets or a presentation. "
            + "It is often a requirement for the exam. What exactly applies is in the module handbook.");
    public static final String PRAESENZ = Sprache.t("Die Zeit, die an der Uni stattfindet, zum Beispiel in Vorlesung und Übung. Eine SWS "
            + "(Semesterwochenstunde) ist eine Stunde pro Woche im Semester. Das ist nur eine Angabe, die App rechnet damit nicht.",
            "The time spent on campus, for example in lectures and tutorials. One SWS "
            + "(weekly semester hour) is one hour per week during the semester. This is just information, the app does not use it for calculations.");
    public static final String SELBSTSTUDIUM = Sprache.t("Die Zeit zum Lernen allein, die das Modulhandbuch für dieses Modul nennt, in Stunden. "
            + "Das ist nur eine Angabe. Deine empfohlene Lernzeit steht oben unter Aufwand.",
            "The time for studying alone that the module handbook gives for this module, in hours. "
            + "This is just information. Your recommended study time is shown above under Effort.");

    private ModulInfoText() {
    }

    /** Die Erklärung hinter dem "?"; nur Studienleistung, Präsenz und Selbststudium haben eine, alle anderen Zeilen null. */
    public static String erklaerung(ModulFeld feld) {
        String text = switch (feld) {
            case STUDIENLEISTUNG -> STUDIENLEISTUNG;
            case PRAESENZ -> PRAESENZ;
            case SELBSTSTUDIUM -> SELBSTSTUDIUM;
            default -> null;
        };
        return text == null ? null : Leistungseinheit.text(text);
    }
}
