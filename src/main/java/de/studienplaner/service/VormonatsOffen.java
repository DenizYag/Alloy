package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Verguetung;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Reine Logik (ohne Datenbank, ohne JavaFX) für "Offenes aus Vormonaten" im Arbeit. Ein Einsatz ist offen, wenn
 * er zu einer Job-Profil mit Vergütung Lohn gehört und noch nicht bezahlt ist: Status GEPLANT mit Datum in der
 * Vergangenheit, FERTIG oder ABGESCHICKT. Nie offen sind ERHALTEN, AUSGEFALLEN, Gehalt-Job-Profile und Einsätze ohne
 * Job-Profil. Die Anzeige gruppiert nach Monaten: erst die früheren Monate (ältester zuerst), dann der gewählte Monat.
 */
public final class VormonatsOffen {

    private VormonatsOffen() {
    }

    /**
     * Ist ein Einsatz noch offen?
     *
     * @param verguetung Vergütung der Job-Profil; null = ohne Job-Profil
     * @param status     Status des Einsatzes; null bei Gehalt-Job-Profile
     */
    public static boolean offen(Verguetung verguetung, ArbeitStatus status, LocalDate datum, LocalDate heute) {
        if (verguetung != Verguetung.LOHN || status == null) {
            return false;
        }
        return switch (status) {
            case GEPLANT -> datum.isBefore(heute);
            case FERTIG, ABGESCHICKT -> true;
            case ERHALTEN, AUSGEFALLEN, KRANK -> false;
        };
    }

    /** Eine Gruppe der Anzeige: Kopfzeile plus ihre Einsätze. */
    public record Gruppe<T>(YearMonth monat, String kopfText, boolean frueher, List<T> zeilen) {
    }

    /** Kopfzeile: "September 2026 · noch offen" (früher), "Oktober 2026 · aktuell" bzw. "Oktober 2026". */
    public static String kopfText(YearMonth monat, boolean frueher, boolean aktuell) {
        String name = ArbeitRechnung.monatText(monat);
        return frueher ? name + " · noch offen" : aktuell ? name + " · aktuell" : name;
    }

    /**
     * Baut die Gruppen: je früherem Monat mit offenen Einsätzen eine Gruppe (ältester Monat zuerst, die Einsätze nach
     * Datum), danach die Gruppe des gewählten Monats mit allen seinen Zeilen. Gibt es keine offenen Einsätze aus
     * früheren Monaten, ist die Liste leer: Dann braucht die Anzeige keine Gruppen.
     *
     * @param offeneFrueher  die offenen Einsätze früherer Monate (in beliebiger Reihenfolge)
     * @param monatsZeilen   alle Zeilen des gewählten Monats (in der Reihenfolge der Anzeige)
     * @param monatVon       der Monat eines Einsatzes
     * @param datumVon       das Datum eines Einsatzes (für die Reihenfolge innerhalb eines Monats)
     */
    public static <T> List<Gruppe<T>> gruppen(YearMonth gewaehlt, YearMonth aktuell, List<T> offeneFrueher,
                                              List<T> monatsZeilen, Function<T, YearMonth> monatVon,
                                              Function<T, LocalDate> datumVon) {
        List<Gruppe<T>> gruppen = new ArrayList<>();
        if (offeneFrueher.isEmpty()) {
            return gruppen;
        }
        List<YearMonth> monate = offeneFrueher.stream().map(monatVon).distinct().sorted().toList();
        for (YearMonth m : monate) {
            if (!m.isBefore(gewaehlt)) {
                continue;
            }
            List<T> zeilen = offeneFrueher.stream().filter(z -> monatVon.apply(z).equals(m))
                    .sorted(Comparator.comparing(datumVon)).toList();
            gruppen.add(new Gruppe<>(m, kopfText(m, true, false), true, zeilen));
        }
        if (gruppen.isEmpty()) {
            return gruppen;
        }
        gruppen.add(new Gruppe<>(gewaehlt, kopfText(gewaehlt, false, gewaehlt.equals(aktuell)), false, monatsZeilen));
        return gruppen;
    }

    /** Summe der Beträge (null zählt als 0). */
    public static BigDecimal summe(List<BigDecimal> betraege) {
        BigDecimal summe = BigDecimal.ZERO.setScale(2);
        for (BigDecimal b : betraege) {
            if (b != null) {
                summe = summe.add(b);
            }
        }
        return summe;
    }
}
