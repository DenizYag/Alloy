package de.studienplaner.service;

import java.util.List;

/**
 * Was "Bisherige Studiumsdaten ersetzen" in einem Profil löscht oder löst (rein, wird VOR dem Löschen gezählt). Die Zahlen
 * folgen den bestehenden Löschregeln: Ein gelöschtes Modul nimmt seine Versuche (und damit seine Einträge im Semesterplan und
 * seine Klausur im Kalender) mit; Kalendereinträge mit Modulbezug (Aufgaben, Termine) bleiben bestehen und verlieren nur den
 * Modulbezug; Voraussetzungen anderer Module verschwinden mit.
 *
 * @param semesterplanEintraege Versuche, die in einem Semester eingeplant sind (Teil von {@code versuche})
 * @param kalenderOhneModulbezug Kalendereinträge, die den Modulbezug verlieren
 */
public record ErsetzenFolgen(int bereiche, int module, int versuche, int semesterplanEintraege, int kalenderOhneModulbezug) {

    public static ErsetzenFolgen aus(int bereiche, List<ModulBestand> module, int kalenderMitModulbezug) {
        return new ErsetzenFolgen(bereiche, module.size(), module.stream().mapToInt(ModulBestand::versuche).sum(),
                module.stream().mapToInt(ModulBestand::geplanteVersuche).sum(), kalenderMitModulbezug);
    }

    /** Gibt es überhaupt etwas, das verloren geht? */
    public boolean leer() {
        return bereiche == 0 && module == 0 && versuche == 0 && kalenderOhneModulbezug == 0;
    }
}
