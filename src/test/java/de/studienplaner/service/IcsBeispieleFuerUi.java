package de.studienplaner.service;

import java.time.LocalDate;
import java.util.List;

/** Die erfundenen ICS-Dateien aus {@link IcsBeispiele} für die UI-Tests im Paket ui (gleicher Inhalt, öffentlich). */
public final class IcsBeispieleFuerUi {

    private IcsBeispieleFuerUi() {
    }

    public static String stineNovember() {
        return IcsBeispiele.stineNovember();
    }

    public static String moodleNovember() {
        return IcsBeispiele.moodleNovember();
    }

    /** Eine Stine-Datei mit einer Serie (Uhrzeit 08:15 bis 09:45). */
    public static String stine(int jahr, int monat, String titel, int... tage) {
        return IcsBeispiele.stine(jahr, monat, List.of(new IcsBeispiele.Serie(titel, "08:15", "09:45", "Hörsaal Süd (Musterstraße 12) - Raum 0.03", tage)),
                700_000L + monat * 100L);
    }

    /** Ein Stine-Termin von {@code stunde}:15 bis {@code stunde}:45. */
    public static String termin(String uid, String titel, LocalDate tag, int stunde) {
        return IcsBeispiele.stineTermin(uid, titel, tag, String.format("%02d:15", stunde), String.format("%02d:45", stunde), "Raum " + stunde);
    }

    public static String datei(List<String> termine) {
        return IcsBeispiele.stineDatei(termine);
    }
}
