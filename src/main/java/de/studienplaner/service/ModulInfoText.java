package de.studienplaner.service;

import de.studienplaner.model.ModulFeld;

/**
 * Die einfachen Erklärungen hinter dem "?" in "Weitere Angaben" (alle Texte an einer Stelle, rein). Sie sind allgemein formuliert und
 * behaupten nichts, was nur an einer Uni gilt; was genau gilt, steht im Modulhandbuch. Die Benotung erklärt {@link BenotungAnzeige}.
 */
public final class ModulInfoText {

    public static final String ANGEBOTEN = "In welchem Semester das Modul angeboten wird: im Wintersemester, im Sommersemester oder "
            + "in jedem Semester. Danach richtet sich, in welches Semester du es einplanen kannst.";
    public static final String STUDIENLEISTUNG = "Eine Leistung, die du zusätzlich zur Prüfung erbringen musst, zum Beispiel "
            + "Übungsblätter oder ein Referat. Sie ist oft Voraussetzung für die Prüfung. Was genau gilt, steht im Modulhandbuch.";
    public static final String PRUEFUNGSFORM = "Wie du in diesem Modul geprüft wirst, zum Beispiel mit einer Klausur, einer "
            + "mündlichen Prüfung oder einer schriftlichen Arbeit.";
    public static final String PRUEFUNGSDAUER = "Wie lange die Prüfung dauert, in Minuten.";
    public static final String MUENDLICH = "Ob die Prüfung auch mündlich abgelegt werden kann. Wann das gilt, steht im Modulhandbuch.";
    public static final String UEBUNGS_CP = "Wie viele {LP} des Moduls zu den Übungen gehören. Das ist nur eine Angabe aus dem "
            + "Modulhandbuch.";
    public static final String PRAESENZ = "Die Zeit, die an der Uni stattfindet, zum Beispiel in Vorlesung und Übung. Eine SWS "
            + "(Semesterwochenstunde) ist eine Stunde pro Woche im Semester. Das ist nur eine Angabe, die App rechnet damit nicht.";
    public static final String SELBSTSTUDIUM = "Die Zeit zum Lernen allein, die das Modulhandbuch für dieses Modul nennt, in Stunden. "
            + "Das ist nur eine Angabe. Deine empfohlene Lernzeit steht oben unter Aufwand.";
    public static final String EIGENER_LERNAUFWAND = "Dein eigener Wert in Stunden. Er ersetzt die Rechnung der App für dieses Modul.";
    public static final String EMPFOHLENES_SEMESTER = "In welchem Semester das Modul laut Studienplan am besten liegt. Das ist nur "
            + "ein Vorschlag.";

    private ModulInfoText() {
    }

    /** Die Erklärung eines Felds (Platzhalter für die Punkte ersetzt); null, wenn es keine gibt (zum Beispiel das Kürzel). */
    public static String erklaerung(ModulFeld feld) {
        String text = switch (feld) {
            case SEMESTERLAGE -> ANGEBOTEN;
            case STUDIENLEISTUNG -> STUDIENLEISTUNG;
            case PRUEFUNGSFORM -> PRUEFUNGSFORM;
            case PRUEFUNGSDAUER -> PRUEFUNGSDAUER;
            case MUENDLICH_MOEGLICH -> MUENDLICH;
            case BENOTUNG -> BenotungAnzeige.ERKLAERUNG_UNBEKANNT;
            case UEBUNGS_CP -> UEBUNGS_CP;
            case PRAESENZ -> PRAESENZ;
            case SELBSTSTUDIUM -> SELBSTSTUDIUM;
            case EIGENER_LERNAUFWAND -> EIGENER_LERNAUFWAND;
            case KUERZEL -> null;
        };
        return text == null ? null : Leistungseinheit.text(text);
    }
}
