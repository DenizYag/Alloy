package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Die Regel "ein geplanter Versuch je Modul" für Versuche mit Datum, an EINER Stelle (Import, Versuch-Formular, Klausurübersicht,
 * Klausur-Planer): Kommt ein neuer Termin NACH dem geplanten, wird der geplante zum Fehlversuch (nur nach Bestätigung); liegt er VOR dem
 * geplanten im selben Semester, wird der geplante Eintrag auf das neue Datum verschoben und bleibt derselbe Versuch. Versuche ohne Datum
 * sind nicht betroffen (so lassen sich spätere Semester weiter ohne Datum vorplanen). Reine Logik auf den Entitäten, keine Datenbank.
 */
public final class GeplantRegel {

    public enum Aktion { KEINE, DURCHFALLEN, VERSCHIEBEN }

    /** Die Antwort auf die Rückfrage: nicht gefragt, den alten auf Nicht bestanden setzen oder beide geplant lassen (zwei geplante Versuche). */
    public enum Wahl {
        FRAGEN, ALTEN_ABSCHLIESSEN, BEIDE_LASSEN;

        public static Wahl von(boolean bestaetigt) {
            return bestaetigt ? ALTEN_ABSCHLIESSEN : FRAGEN;
        }
    }

    /**
     * @param altId     der geplante Versuch, der durchfällt bzw. verschoben wird
     * @param altTermin dessen Termin im Semester (1 oder 2)
     * @param verbraucht Fehlversuche nach dem Durchfallen
     */
    public record Folge(Aktion aktion, Long altId, int altTermin, LocalDate altDatum, int verbraucht, int max, Versuch alt) {
        static final Folge KEINE = new Folge(Aktion.KEINE, null, 0, null, 0, 0, null);

        /** Die Warnung vor dem Durchfallen (überall gleich). */
        public String text() {
            return GeplantText.durchfallen(altTermin, altDatum, verbraucht, max);
        }
    }

    /** Der Dienst braucht eine Bestätigung: Der geplante Versuch würde zum Fehlversuch. Es wurde nichts geändert. */
    public static class Bestaetigung extends IllegalArgumentException {
        private final transient Folge folge;

        public Bestaetigung(Folge folge) {
            super(folge.text());
            this.folge = folge;
        }

        public Folge folge() {
            return folge;
        }
    }

    private GeplantRegel() {
    }

    /**
     * Was ein Termin am {@code datum} im {@code semester} mit dem geplanten Versuch des Moduls macht.
     *
     * @param ausgenommen der Versuch, dessen Datum geändert wird (null = es entsteht ein neuer Versuch); beim Ändern wird nie verschoben
     */
    static Folge pruefen(Modul modul, Versuch ausgenommen, Integer semester, LocalDate datum) {
        return pruefen(modul, ausgenommen, semester, datum, null);
    }

    /**
     * Wie oben mit der Nummer des neuen Termins: Ausnahme von VERSCHIEBEN: Ist der neue Termin der 1. und der spätere geplante der 2. im selben
     * Semester, passt die Reihenfolge der Daten zur Terminnummer, und beide bleiben geplant (nichts wird verschoben).
     */
    static Folge pruefen(Modul modul, Versuch ausgenommen, Integer semester, LocalDate datum, Integer terminNr) {
        if (datum == null || modul.getStatus() == ModulStatus.BESTANDEN) {
            return Folge.KEINE;
        }
        List<Versuch> andere = modul.getVersuche().stream()
                .filter(v -> v != ausgenommen && v.getErgebnis() == Versuchsergebnis.GEPLANT && v.getPruefungsdatum() != null).toList();
        Versuch davor = andere.stream().filter(v -> v.getPruefungsdatum().isBefore(datum))
                .max(Comparator.comparing(Versuch::getPruefungsdatum)).orElse(null);
        if (davor != null) {
            return new Folge(Aktion.DURCHFALLEN, davor.getId(), davor.getTermin(), davor.getPruefungsdatum(), modul.getFehlversuche() + 1,
                    modul.getMaxVersuche(), davor);
        }
        if (ausgenommen == null && semester != null) {
            Versuch danach = andere.stream().filter(v -> v.getPruefungsdatum().isAfter(datum) && Objects.equals(v.getSemester(), semester))
                    .min(Comparator.comparing(Versuch::getPruefungsdatum)).orElse(null);
            if (danach != null && terminNr != null && terminNr < danach.getTermin()) {
                return Folge.KEINE;
            }
            if (danach != null) {
                return new Folge(Aktion.VERSCHIEBEN, danach.getId(), danach.getTermin(), danach.getPruefungsdatum(), 0, modul.getMaxVersuche(), danach);
            }
        }
        return Folge.KEINE;
    }

    /**
     * Was das Löschen des Ergebnisses von {@code versuch} (er ist danach wieder geplant) mit einem Termin am {@code datum} mit einem anderen
     * geplanten Versuch des Moduls macht, gerechnet "als wäre er schon geplant": Das Modul gilt nur als bestanden, wenn ein ANDERER Versuch
     * bestanden ist, und ein Fehlversuch dieses Versuchs entfällt. Wie beim Speichern ({@code KlausurService#terminSetzen}) wird nur bei einem
     * geänderten Datum geprüft. Es wird nichts geändert.
     */
    static Folge nachLoeschen(Modul modul, Versuch versuch, LocalDate datum) {
        if (datum == null || Objects.equals(datum, versuch.getPruefungsdatum())
                || modul.getVersuche().stream().anyMatch(v -> v != versuch && v.getErgebnis() == Versuchsergebnis.BESTANDEN)) {
            return Folge.KEINE;
        }
        Versuch davor = modul.getVersuche().stream().filter(v -> v != versuch && v.getErgebnis() == Versuchsergebnis.GEPLANT
                        && v.getPruefungsdatum() != null && v.getPruefungsdatum().isBefore(datum))
                .max(Comparator.comparing(Versuch::getPruefungsdatum)).orElse(null);
        if (davor == null) {
            return Folge.KEINE;
        }
        int fehlversuche = modul.getFehlversuche() - (versuch.getErgebnis() == Versuchsergebnis.NICHT_BESTANDEN ? 1 : 0);
        return new Folge(Aktion.DURCHFALLEN, davor.getId(), davor.getTermin(), davor.getPruefungsdatum(), fehlversuche + 1,
                modul.getMaxVersuche(), davor);
    }

    /** Bestandene Daten: Der Versuch hat ein Datum und ein späterer geplanter Termin steht schon da (⚠ und Knopf). */
    static Folge fruehererTermin(Modul modul, Versuch versuch) {
        if (versuch.getErgebnis() != Versuchsergebnis.GEPLANT || versuch.getPruefungsdatum() == null
                || modul.getStatus() == ModulStatus.BESTANDEN) {
            return Folge.KEINE;
        }
        // Ausnahme: der frühere Termin hat im selben Semester die kleinere Terminnummer, die Reihenfolge der Daten passt zu den Nummern
        boolean spaeter = modul.getVersuche().stream().anyMatch(v -> v != versuch && v.getErgebnis() == Versuchsergebnis.GEPLANT
                && v.getPruefungsdatum() != null && v.getPruefungsdatum().isAfter(versuch.getPruefungsdatum())
                && !(Objects.equals(v.getSemester(), versuch.getSemester()) && versuch.getSemester() != null
                && versuch.getTermin() < v.getTermin()));
        return spaeter ? new Folge(Aktion.DURCHFALLEN, versuch.getId(), versuch.getTermin(), versuch.getPruefungsdatum(),
                modul.getFehlversuche() + 1, modul.getMaxVersuche(), versuch) : Folge.KEINE;
    }

    /**
     * Derselbe Termin (gleiches Datum, gleiche Uhrzeit oder eine davon unbekannt) steht bei einem ANDEREN Versuch des Moduls in einem
     * anderen Semester: sehr wahrscheinlich ein doppelter Eintrag. Nur eine Warnung (sperrt und ändert nie etwas). Ein zweiter Termin
     * im selben Semester gehört nicht hierher (dafür gelten Terminnummer und "ein geplanter Versuch je Modul").
     *
     * @param semester das Semester des Versuchs (null = ohne Semester: nie eine Warnung)
     * @return der andere Versuch, sonst null
     */
    static Versuch gleicherTermin(Modul modul, Versuch ausgenommen, Integer semester, LocalDate datum, java.time.LocalTime uhrzeit) {
        if (datum == null || semester == null) {
            return null;
        }
        return modul.getVersuche().stream()
                .filter(v -> v != ausgenommen && v.getSemester() != null && !v.getSemester().equals(semester)
                        && datum.equals(v.getPruefungsdatum())
                        && (uhrzeit == null || v.getPruefungsuhrzeit() == null || uhrzeit.equals(v.getPruefungsuhrzeit())))
                .min(ModulService.VERSUCH_REIHENFOLGE).orElse(null);
    }

    /** Wendet die Wahl an: beide lassen = nichts ändern, sonst wie {@link #durchfallen}. */
    static void anwenden(Modul modul, Versuch alt, Folge folge, Wahl wahl) {
        if (wahl != Wahl.BEIDE_LASSEN) {
            durchfallen(modul, alt, folge, wahl == Wahl.ALTEN_ABSCHLIESSEN);
        }
    }

    /** Wie viele Versuche des Moduls stehen auf Geplant (ab zwei zeigt die App die Warnung "hat 2 geplante Versuche")? */
    public static int geplante(Modul modul) {
        return (int) modul.getVersuche().stream().filter(v -> v.getErgebnis() == Versuchsergebnis.GEPLANT).count();
    }

    /** Die Warnung "<Modul> hat 2 geplante Versuche" (Kürzel, sonst Name); null = höchstens ein geplanter Versuch. */
    public static String zweiGeplantText(Modul modul) {
        String kuerzel = modul.getKuerzel();
        return geplante(modul) < 2 ? null : GeplantText.zweiGeplant(kuerzel == null || kuerzel.isBlank() ? modul.getName() : kuerzel);
    }

    /** Setzt den Versuch auf Nicht bestanden (Fehlversuch); ohne Bestätigung wird nichts geändert. */
    static void durchfallen(Modul modul, Versuch alt, Folge folge, boolean bestaetigt) {
        if (!bestaetigt) {
            throw new Bestaetigung(folge);
        }
        if (modul.isVersucheAufgebraucht()) {
            throw new IllegalArgumentException(Sprache.t("Alle " + modul.getMaxVersuche()
                    + " Versuche sind aufgebraucht. Das Modul ist endgültig nicht bestanden.", "All " + modul.getMaxVersuche()
                    + " attempts are used up. The module is finally failed."));
        }
        alt.setErgebnis(Versuchsergebnis.NICHT_BESTANDEN);
        alt.setNote(null);
        alt.setAenderungsvermerk(GeplantText.VERMERK);
    }
}
