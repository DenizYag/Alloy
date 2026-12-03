package de.studienplaner.service;

import de.studienplaner.model.BewerbungStatus;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Runde 15 (Karriere): die Regeln der Bewerbungen (rein, ohne JavaFX und Spring, „heute“ als Parameter): Statistik im Seitenkopf,
 * nächster Status, dringende Frist für den nächsten Schritt und die Termine, die der Kalender aus den Bewerbungen ableitet.
 */
public final class KarriereRegeln {

    /** Eine Frist in höchstens so vielen Tagen ist der nächste Schritt im Menü. */
    public static final int FRIST_TAGE = 3;
    /** So lange steht ein Gespräch mit Uhrzeit im Kalender. */
    public static final int GESPRAECH_MINUTEN = 60;

    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");

    /**
     * @param quoteGespraech Gespräche je Bewerbung in Prozent (null = noch keine Bewerbung)
     * @param quoteZusage    Zusagen je Gespräch in Prozent (null = noch kein Gespräch)
     * @param tageSeitAntwort Tage seit der letzten Antwort (Gespräch, Zusage, Absage); null = noch keine
     */
    public record Stand(int offen, int beworben, int gespraech, int zusage, Integer quoteGespraech, Integer quoteZusage, Integer tageSeitAntwort) { }

    private KarriereRegeln() {
    }

    public static Stand stand(List<BewerbungZeile> bewerbungen, LocalDate heute) {
        int offen = 0;
        int beworben = 0;
        int gespraech = 0;
        int zusage = 0;
        Integer tage = null;
        for (BewerbungZeile b : bewerbungen) {
            if (b.status().offen()) {
                offen++;
            }
            if (b.status() != BewerbungStatus.MERKLISTE) {
                beworben++;
            }
            // Eine Absage nach einem Gespräch zählt als Gespräch (Termin eingetragen).
            if (b.status() == BewerbungStatus.GESPRAECH || b.status() == BewerbungStatus.ZUSAGE
                    || (b.status() == BewerbungStatus.ABSAGE && b.gespraechDatum() != null)) {
                gespraech++;
            }
            if (b.status() == BewerbungStatus.ZUSAGE) {
                zusage++;
            }
            if (b.status().antwort() && b.statusSeit() != null) {
                int t = (int) Math.max(0, ChronoUnit.DAYS.between(b.statusSeit(), heute));
                tage = tage == null ? t : Math.min(tage, t);
            }
        }
        return new Stand(offen, beworben, gespraech, zusage, prozent(gespraech, beworben), prozent(zusage, gespraech), tage);
    }

    /** Der Zeitraum eines Bewerbungsziels: laufender Tag, laufende Woche (Mo bis So) oder laufender Monat. */
    public enum Zeitraum { TAG, WOCHE, MONAT }

    /** Bewerbungsziel: {@code anzahl} Bewerbungen je {@code zeitraum}. */
    public record Ziel(int anzahl, Zeitraum zeitraum) { }

    /** Wie weit das Ziel ist: {@code gezaehlt} von {@code ziel.anzahl()}. */
    public record Fortschritt(Ziel ziel, int gezaehlt) {
        public boolean erreicht() {
            return gezaehlt >= ziel.anzahl();
        }

        /** Wie viele Bewerbungen im laufenden Zeitraum noch fehlen (0, sobald erreicht). */
        public int rest() {
            return Math.max(0, ziel.anzahl() - gezaehlt);
        }

        /** 0 bis 1 für die Fortschrittsleiste. */
        public double anteil() {
            return Math.min(1.0, (double) gezaehlt / ziel.anzahl());
        }
    }

    /** Gezählt wird das Bewerbungsdatum im laufenden Zeitraum von {@code heute}; die Merkliste hat keins. */
    public static int gezaehlt(List<BewerbungZeile> bewerbungen, Zeitraum zeitraum, LocalDate heute) {
        LocalDate start = switch (zeitraum) {
            case TAG -> heute;
            case WOCHE -> heute.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
            case MONAT -> heute.withDayOfMonth(1);
        };
        LocalDate ende = switch (zeitraum) {
            case TAG -> heute;
            case WOCHE -> start.plusDays(6);
            case MONAT -> start.plusMonths(1).minusDays(1);
        };
        return (int) bewerbungen.stream().map(BewerbungZeile::beworbenAm)
                .filter(d -> d != null && !d.isBefore(start) && !d.isAfter(ende)).count();
    }

    private static Integer prozent(int teil, int ganz) {
        return ganz == 0 ? null : (int) Math.round(100.0 * teil / ganz);
    }

    /** Der Status nach einem Klick auf „›“; null in der letzten Spalte. */
    public static BewerbungStatus naechster(BewerbungStatus s) {
        return switch (s) {
            case MERKLISTE -> BewerbungStatus.BEWORBEN;
            case BEWORBEN -> BewerbungStatus.GESPRAECH;
            case GESPRAECH -> BewerbungStatus.ZUSAGE;
            case ZUSAGE, ABSAGE -> null;
        };
    }

    /** Die nächste Frist einer Bewerbung auf der Merkliste in 0 bis {@link #FRIST_TAGE} Tagen; leer, wenn keine drängt. */
    public static Optional<BewerbungZeile> dringendeFrist(List<BewerbungZeile> bewerbungen, LocalDate heute) {
        return bewerbungen.stream().filter(b -> b.status() == BewerbungStatus.MERKLISTE && b.frist() != null)
                .filter(b -> !b.frist().isBefore(heute) && ChronoUnit.DAYS.between(heute, b.frist()) <= FRIST_TAGE)
                .min(Comparator.comparing(BewerbungZeile::frist));
    }

    /**
     * Die Kalendertermine der Bewerbungen im Zeitraum (abgeleitet, nie gespeichert): die Frist, solange die Bewerbung auf der Merkliste steht
     * (Art „Sonstige Frist“), und das Gespräch außer nach einer Absage (Art „Sonstiger Termin“, ohne Uhrzeit ganztägig). Die Nummern liegen
     * unter {@link KalenderTermin#BEWERBUNG_BASIS} und fallen nie mit einem Eintrag oder einer Klausur zusammen.
     */
    public static List<KalenderTermin> termine(List<BewerbungZeile> bewerbungen, LocalDate von, LocalDate bis) {
        List<KalenderTermin> termine = new ArrayList<>();
        for (BewerbungZeile b : bewerbungen) {
            LocalDate frist = b.frist();
            if (b.status() == BewerbungStatus.MERKLISTE && frist != null && !frist.isBefore(von) && !frist.isAfter(bis)) {
                LocalDateTime ende = LocalDateTime.of(frist, LocalTime.of(23, 59));
                long id = KalenderTermin.BEWERBUNG_BASIS - 2 * b.id();
                termine.add(new KalenderTermin(id, KarriereText.kalenderFrist(b.firma()), KalenderArt.SONSTIGE_FRIST,
                        KalenderArt.SONSTIGE_FRIST.getAnzeigename(), KalenderTyp.EINMALIGE_FRIST, null, null, ende, ende, true, id,
                        "Frist " + UHRZEIT.format(ende)));
            }
            LocalDate tag = b.gespraechDatum();
            if (b.status() != BewerbungStatus.ABSAGE && tag != null && !tag.isBefore(von) && !tag.isAfter(bis)) {
                boolean ganztaegig = b.gespraechZeit() == null;
                LocalDateTime start = ganztaegig ? tag.atStartOfDay() : LocalDateTime.of(tag, b.gespraechZeit());
                LocalDateTime ende = ganztaegig ? start : start.plusMinutes(GESPRAECH_MINUTEN);
                long id = KalenderTermin.BEWERBUNG_BASIS - 2 * b.id() - 1;
                termine.add(new KalenderTermin(id, KarriereText.kalenderGespraech(b.firma()), KalenderArt.SONSTIGES_TERMIN,
                        KalenderArt.SONSTIGES_TERMIN.getAnzeigename(), ganztaegig ? KalenderTyp.EINMALIGE_FRIST : KalenderTyp.FESTER_TERMIN,
                        null, null, start, ende, false, id, ganztaegig ? "ganztägig" : UHRZEIT.format(start) + "–" + UHRZEIT.format(ende)));
            }
        }
        return termine;
    }
}
