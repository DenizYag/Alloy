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
 * Job-Profil. Die Reihenfolge der Anzeige steht in {@link ZeilenFolge}.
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
        // Die einzige Definition von "offen" steht in StatusRegeln; hier nur für Einsätze (nicht für Gehalt-Monate).
        return verguetung == Verguetung.LOHN && StatusRegeln.offen(StatusRegeln.Ebene.EINSATZ_LOHN, status, datum, heute);
    }

    /** Der Zusatz im Gruppenkopf eines früheren Monats. */
    public static final String NOCH_OFFEN = Sprache.t("noch offen", "still open");

    /** Kopfzeile: "September 2026 · noch offen" (früher), "Oktober 2026 · aktuell" bzw. "Oktober 2026". */
    public static String kopfText(YearMonth monat, boolean frueher, boolean aktuell) {
        String name = ArbeitRechnung.monatText(monat);
        return frueher ? name + " · " + NOCH_OFFEN : aktuell ? name + Sprache.t(" · aktuell", " · current") : name;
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
