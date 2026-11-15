package de.studienplaner.service;

import java.util.List;

/**
 * Der Zwischenstand des Kalender-Imports (Vorschau): die Dateien (Pfad mit Größe und Zeitstempel, um eine Änderung zu merken, und eine selbst gewählte Quelle),
 * die Optionen, die Auswahl und Zuordnungen je Zeile und die Auswahl der fehlenden Termine. NIE der Inhalt einer Datei: Eine Zeile steht nur als Hash ihres
 * Schlüssels (kein Titel, keine UID). Beim Fortsetzen wird jede Datei neu gelesen. Die Felder {@code pfad}, {@code groesse}, {@code geaendert} und {@code quelle}
 * stammen aus Entwürfen mit nur einer Datei (Block C) und werden noch gelesen.
 */
public record IcsEntwurf(String pfad, long groesse, long geaendert, String quelle, boolean mitVergangenen, List<ZeileDaten> zeilen, List<Long> loeschen,
                         List<DateiDaten> dateien) {

    /** @param modulGewaehlt der Nutzer hat das Modul selbst gewählt (dann wird es beim Übernehmen gelernt) */
    public record ZeileDaten(String schluessel, boolean gewaehlt, Long modulId, boolean keinModul, boolean blockiert, boolean modulGewaehlt) {
    }

    /** @param quelle nur eine in der Zeile selbst gewählte Quelle (STINE/MOODLE), sonst null */
    public record DateiDaten(String pfad, long groesse, long geaendert, String quelle) {
    }

    /** Die Dateien, auch aus einem alten Entwurf mit nur einer Datei. */
    public List<DateiDaten> alleDateien() {
        if (dateien != null && !dateien.isEmpty()) {
            return dateien;
        }
        return pfad == null || pfad.isBlank() ? List.of() : List.of(new DateiDaten(pfad, groesse, geaendert, quelle));
    }
}
