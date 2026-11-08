package de.studienplaner.service;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Führt beim Start einen vorgemerkten Wechsel von Datenordner oder Sicherungsordner aus (reine Klasse, kein Spring, kein JavaFX). Die
 * Optionen merken den Wunsch nur in der Einstellungsdatei vor ({@link DatenOrtDatei}); hier läuft er, BEVOR Spring die Datenbank öffnet,
 * damit nie eine Datei im laufenden Betrieb kopiert wird.
 * <ul>
 *   <li>Es wird NIE verschoben oder gelöscht: Die Datenbank wird höchstens kopiert (über {@code .tmp}, Größe geprüft, dann umbenannt), der
 *       bisherige Ordner bleibt unverändert liegen. Eine Datenbank im neuen Ordner wird nie überschrieben, sondern verwendet.</li>
 *   <li>Scheitert etwas, gilt weiter der bisherige Ordner, der Wunsch bleibt vorgemerkt (nächster Versuch), und es gibt einen Hinweis.</li>
 *   <li>Wird die Datenbank kopiert und liegt der Sicherungsordner im Standard, wandern die Stand-Dateien
 *       ({@value DatenStandDatei#NAME}, {@value DatenStandDatei#LETZTER}) mit, damit die Verlust-Warnung weiter schützt.</li>
 * </ul>
 * Wirft nie.
 */
public final class DatenUmzug {

    private DatenUmzug() {
    }

    /** Der Ort, mit dem das Programm startet, und die Hinweise für das Statusband (leer = nichts zu sagen). */
    public record Ergebnis(DatenPfad.Ort ort, List<String> hinweise) {
    }

    /**
     * @param einstellungsdatei die Datei neben dem Programm
     * @param ort               der Ort, den {@link DatenPfad#bestimme} geliefert hat
     * @param standardDatenordner der Standard-Datenordner (Ziel von "Auf Standard zurück")
     */
    public static Ergebnis ausfuehren(Path einstellungsdatei, DatenPfad.Ort ort, Path standardDatenordner) {
        List<String> hinweise = new ArrayList<>();
        DatenPfad.Ort aktuell = ort;
        try {
            DatenOrtDatei.Einstellung e = DatenOrtDatei.lesen(einstellungsdatei);
            if (e.datenordnerNeu().vorhanden()) {
                aktuell = datenordnerWechseln(einstellungsdatei, e, aktuell, standardDatenordner, hinweise);
            }
            if (e.sicherungsordnerNeu().vorhanden()) {
                aktuell = sicherungsordnerWechseln(einstellungsdatei, e, aktuell, hinweise);
            }
        } catch (RuntimeException unerwartet) {
            // Der Start darf nie am Umzug scheitern: weiter mit dem bisherigen Ort.
        }
        return new Ergebnis(aktuell, List.copyOf(hinweise));
    }

    private static DatenPfad.Ort datenordnerWechseln(Path datei, DatenOrtDatei.Einstellung e, DatenPfad.Ort aktuell, Path standard,
                                                      List<String> hinweise) {
        boolean zumStandard = e.datenordnerNeu().standard();
        Path ziel = (zumStandard ? standard : e.datenordnerNeu().ordner().orElse(standard)).toAbsolutePath().normalize();
        if (ziel.equals(aktuell.datenordner())) {
            DatenOrtDatei.setzen(datei, loeschen(DatenOrtDatei.DATENORDNER_NEU, DatenOrtDatei.KOPIEREN));
            return aktuell;
        }
        try {
            if (zumStandard) {
                Files.createDirectories(ziel); // der Standardordner kann noch fehlen; ein leerer Ordner schadet nie
            }
        } catch (IOException | RuntimeException nichtAngelegt) {
            hinweise.add(DatenOrtText.umzugGescheitert(ziel, DatenOrtText.NICHT_BESCHREIBBAR));
            return aktuell;
        }
        DatenOrdnerPruefung.Befund befund = DatenOrdnerPruefung.pruefen(ziel, aktuell.datenordner());
        if (!befund.brauchbar()) {
            hinweise.add(DatenOrtText.umzugGescheitert(ziel, befund.problem().orElse("")));
            return aktuell;
        }
        boolean kopiert = false;
        Path zielDb = ziel.resolve(DatenPfad.DB_NAME + ".mv.db");
        if (e.kopieren() && !befund.datenbankVorhanden() && Files.isRegularFile(aktuell.dbDatei())) {
            String fehler = kopieren(aktuell.dbDatei(), zielDb);
            if (fehler != null) {
                hinweise.add(DatenOrtText.umzugGescheitert(ziel, fehler));
                return aktuell;
            }
            kopiert = true;
        }
        DatenPfad.Ort neu = new DatenPfad.Ort(ziel, aktuell.sicherungStandard() ? null : aktuell.sicherungsordner());
        if (kopiert && aktuell.sicherungStandard()) {
            standDateienMitnehmen(aktuell.sicherungsordner(), neu.sicherungsordner());
        }
        Map<String, String> aenderungen = loeschen(DatenOrtDatei.DATENORDNER_NEU, DatenOrtDatei.KOPIEREN);
        aenderungen.put(DatenOrtDatei.DATENORDNER, zumStandard ? null : ziel.toString());
        if (!DatenOrtDatei.setzen(datei, aenderungen)) {
            hinweise.add(DatenOrtText.umzugGescheitert(ziel, DatenOrtText.NICHT_BESCHREIBBAR));
            return aktuell; // Die Einstellung ließ sich nicht speichern: weiter der bisherige Ordner (die Kopie bleibt liegen)
        }
        hinweise.add(DatenOrtText.umgezogen(aktuell.datenordner(), ziel, kopiert));
        return neu;
    }

    private static DatenPfad.Ort sicherungsordnerWechseln(Path datei, DatenOrtDatei.Einstellung e, DatenPfad.Ort aktuell,
                                                           List<String> hinweise) {
        boolean zumStandard = e.sicherungsordnerNeu().standard();
        Path ziel = (zumStandard ? aktuell.datenordner().resolve("sicherung") : e.sicherungsordnerNeu().ordner().orElse(aktuell.sicherungsordner()))
                .toAbsolutePath().normalize();
        if (ziel.equals(aktuell.sicherungsordner())) {
            DatenOrtDatei.setzen(datei, loeschen(DatenOrtDatei.SICHERUNGSORDNER_NEU));
            return aktuell;
        }
        try {
            Files.createDirectories(ziel); // der Sicherungsordner darf neu entstehen (auch der Standard unter den Daten)
        } catch (IOException | RuntimeException nichtAngelegt) {
            hinweise.add(DatenOrtText.umzugGescheitert(ziel, DatenOrtText.NICHT_BESCHREIBBAR));
            return aktuell;
        }
        DatenOrdnerPruefung.Befund befund = DatenOrdnerPruefung.pruefen(ziel, null);
        if (!befund.brauchbar()) {
            hinweise.add(DatenOrtText.umzugGescheitert(ziel, befund.problem().orElse("")));
            return aktuell;
        }
        standDateienMitnehmen(aktuell.sicherungsordner(), ziel);
        Map<String, String> aenderungen = loeschen(DatenOrtDatei.SICHERUNGSORDNER_NEU);
        aenderungen.put(DatenOrtDatei.SICHERUNGSORDNER, zumStandard ? null : ziel.toString());
        if (!DatenOrtDatei.setzen(datei, aenderungen)) {
            hinweise.add(DatenOrtText.umzugGescheitert(ziel, DatenOrtText.NICHT_BESCHREIBBAR));
            return aktuell;
        }
        hinweise.add(DatenOrtText.sicherungUmgezogen(ziel));
        return new DatenPfad.Ort(aktuell.datenordner(), ziel);
    }

    private static Map<String, String> loeschen(String... schluessel) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String s : schluessel) {
            m.put(s, null);
        }
        return m;
    }

    /** Kopiert die Datenbank über {@code .tmp}; null = gelungen, sonst der Grund. Das Ziel wird nie überschrieben. */
    private static String kopieren(Path quelle, Path ziel) {
        Path tmp = ziel.resolveSibling(ziel.getFileName() + ".tmp");
        try {
            if (Files.exists(ziel)) {
                return DatenOrtText.KOPIE_UNVOLLSTAENDIG;
            }
            Files.copy(quelle, tmp, StandardCopyOption.REPLACE_EXISTING);
            if (Files.size(tmp) != Files.size(quelle)) {
                Files.deleteIfExists(tmp); // nur die eigene halbe Kopie
                return DatenOrtText.KOPIE_UNVOLLSTAENDIG;
            }
            try {
                Files.move(tmp, ziel, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException nichtAtomar) {
                Files.move(tmp, ziel);
            }
            return null;
        } catch (IOException | RuntimeException problem) {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException | RuntimeException ignorieren) {
                // bleibt liegen, zählt nie als Datenbank (Endung .tmp)
            }
            return DatenOrtText.KOPIE_UNVOLLSTAENDIG;
        }
    }

    /** Kopiert die beiden Stand-Dateien (ohne etwas zu überschreiben); Fehler sind hier nie schlimm. */
    private static void standDateienMitnehmen(Path vonOrdner, Path nachOrdner) {
        for (String name : List.of(DatenStandDatei.NAME, DatenStandDatei.LETZTER)) {
            Path quelle = vonOrdner.resolve(name);
            Path ziel = nachOrdner.resolve(name);
            try {
                if (Files.isRegularFile(quelle) && !Files.exists(ziel)) {
                    Files.createDirectories(nachOrdner);
                    Files.copy(quelle, ziel);
                }
            } catch (IOException | RuntimeException ignorieren) {
                // ohne Stand-Datei gibt es dort keinen Alarm, aber nie einen Schaden
            }
        }
    }
}
