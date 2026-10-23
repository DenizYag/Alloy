package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;

/** Alle Texte der verbindlichen Voraussetzungen (Formular, Fehler, Anzeige im Modul-Panel) an einer Stelle. */
public final class VoraussetzungText {

    public static final String ABSCHNITT = "Verbindliche Voraussetzungen";
    public static final String SETZT_VORAUS = "Setzt voraus:";
    public static final String TIPP_SETZT_VORAUS = "Diese Module musst du vorher bestehen.";
    public static final String TIPP_GRUPPEN = "Innerhalb einer Gruppe genügt ein Modul (oder). Alle Gruppen zusammen müssen erfüllt sein (und).";
    public static final String KEINE = "Keine Voraussetzungen.";
    public static final String MODUL_HINZUFUEGEN = "Modul hinzufügen";
    public static final String KEINE_MODULE = "keine weiteren Module";
    public static final String GRUPPE_HINZUFUEGEN = "Gruppe hinzufügen";
    public static final String GRUPPE_ENTFERNEN = "Gruppe entfernen";
    public static final String MODUL_ENTFERNEN = "Modul entfernen";
    public static final String UND = "und";
    public static final String ODER = "oder";
    public static final String MINDEST_CP = "Mindestens bestandene CP";
    public static final String TIPP_MINDEST_CP = "Zum Beispiel 120: Du brauchst mindestens so viele erreichte CP.";
    public static final String PANEL_ABSCHNITT = "Voraussetzungen";
    public static final String PANEL_ZEILE = "Setzt voraus";

    public static final String SELBSTVERWEIS = "Ein Modul kann nicht sich selbst voraussetzen.";
    public static final String DOPPELT = "Ein Modul steht nur einmal in den Voraussetzungen.";
    public static final String FREMDES_PROFIL = "Voraussetzungen können nur Module dieses Profils sein.";
    public static final String SCHWELLE_BEREICH = "Die Mindest-CP müssen zwischen 1 und " + Voraussetzungen.MAX_CP + " liegen.";
    public static final String KREIS = "Diese Module setzen sich gegenseitig voraus. Prüfe die Auswahl.";

    private VoraussetzungText() {
    }

    /** Eine Gruppe als Text: "InfB-SE1 oder InfB-Sem". */
    public static String gruppe(List<String> namen) {
        return String.join(" " + ODER + " ", namen);
    }

    /** Alle Gruppen und die Schwelle als ein Satzteil: "Seminar oder WI 5 und mindestens 120 CP bestanden"; ohne Angaben null. */
    public static String anzeige(List<List<String>> gruppen, Integer mindestCp) {
        List<String> teile = new ArrayList<>();
        for (List<String> namen : gruppen) {
            if (!namen.isEmpty()) {
                teile.add(gruppe(namen));
            }
        }
        if (mindestCp != null) {
            teile.add("mindestens " + mindestCp + " CP bestanden");
        }
        return teile.isEmpty() ? null : String.join(" " + UND + " ", teile);
    }

    /** Rückfrage-Zusatz beim Löschen eines Moduls, das Voraussetzung anderer Module ist; ohne solche Module null. */
    public static String loeschenHinweis(List<String> abhaengige) {
        if (abhaengige.isEmpty()) {
            return null;
        }
        return "Dieses Modul ist Voraussetzung für " + String.join(", ", abhaengige) + ". Die Voraussetzung wird entfernt.";
    }
}
