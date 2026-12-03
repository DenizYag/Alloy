package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Runde 15 (12): Verträge und Kündigungsfristen, rein (ohne JavaFX und Spring; heute als Parameter). Ein Vertrag ist eine monatliche Buchung mit
 * Beginn, Mindestlaufzeit, Kündigungsfrist und Verlängerung (alles in Monaten). Die Laufzeit endet am Tag vor „Beginn + Laufzeit“; kündbar ist bis
 * „Ende − Frist“. Ist das vorbei, verlängert sich der Vertrag um die Verlängerung, bis die nächste Frist in der Zukunft liegt. Ein Vertrag mit
 * „Läuft bis“ gilt als gekündigt (keine Warnung, keine Erinnerung).
 */
public final class VertragsFrist {

    /** Ab so vielen Tagen vor der Frist warnt die App (⚠, Nächster Schritt, Erinnerung). */
    public static final int WARN_TAGE = 30;
    public static final int LAUFZEIT_MAX = 120;
    public static final int FRIST_MAX = 24;
    private static final DateTimeFormatter TT_MM = DateTimeFormatter.ofPattern("dd.MM.");
    private static final DateTimeFormatter SCHLUESSEL = DateTimeFormatter.BASIC_ISO_DATE;

    private VertragsFrist() {
    }

    /**
     * @param beginn        null = Datum der Buchung
     * @param verlaengerung Monate, um die er sich ohne Kündigung verlängert (0 = wie 1)
     * @param gekuendigt    „Läuft bis“ der Buchung (null = läuft weiter)
     */
    public record Vertrag(Long id, String name, LocalDate beginn, int laufzeit, int frist, int verlaengerung, LocalDate gekuendigt) { }

    /** @param tage bis zur Frist (0 = heute letzter Tag); {@code bald} = höchstens {@link #WARN_TAGE} und nicht gekündigt */
    public record Stand(Vertrag vertrag, LocalDate laufzeitEnde, LocalDate kuendbarBis, long tage, boolean bald) {
        /** „kündbar bis 30.11.“ oder „gekündigt“. */
        public String text() {
            return vertrag.gekuendigt() != null ? "gekündigt" : "kündbar bis " + TT_MM.format(kuendbarBis);
        }
    }

    /** Wirft bei unmöglichen Werten (der Dienst speichert sie dann nicht). */
    public static void pruefen(int laufzeit, int frist, int verlaengerung) {
        if (laufzeit < 1 || laufzeit > LAUFZEIT_MAX) {
            throw new IllegalArgumentException("Die Mindestlaufzeit liegt zwischen 1 und " + LAUFZEIT_MAX + " Monaten.");
        }
        if (frist < 0 || frist > FRIST_MAX || frist >= laufzeit) {
            throw new IllegalArgumentException("Die Kündigungsfrist liegt zwischen 0 und " + FRIST_MAX + " Monaten und unter der Laufzeit.");
        }
        if (verlaengerung < 0 || verlaengerung > LAUFZEIT_MAX) {
            throw new IllegalArgumentException("Die Verlängerung liegt zwischen 0 und " + LAUFZEIT_MAX + " Monaten.");
        }
    }

    /** Die nächste Frist ab heute (heute zählt noch). */
    public static Stand stand(Vertrag v, LocalDate heute) {
        int weiter = Math.max(1, v.verlaengerung());
        LocalDate ende = v.beginn().plusMonths(v.laufzeit()).minusDays(1);
        while (bis(ende, v.frist()).isBefore(heute)) {
            ende = ende.plusDays(1).plusMonths(weiter).minusDays(1);
        }
        LocalDate kuendbar = bis(ende, v.frist());
        long tage = ChronoUnit.DAYS.between(heute, kuendbar);
        return new Stand(v, ende, kuendbar, tage, v.gekuendigt() == null && tage <= WARN_TAGE);
    }

    /** Ende minus Frist: das Ende ist der letzte Tag eines Laufzeit-Monats, die Kündigung muss eine volle Frist vorher da sein. */
    private static LocalDate bis(LocalDate ende, int frist) {
        return ende.plusDays(1).minusMonths(frist).minusDays(1);
    }

    /** Alle Verträge mit ihrer Frist, die nächste zuerst. */
    public static List<Stand> staende(List<Vertrag> vertraege, LocalDate heute) {
        List<Stand> liste = new ArrayList<>(vertraege.stream().map(v -> stand(v, heute)).toList());
        liste.sort(Comparator.comparing((Stand s) -> s.vertrag().gekuendigt() != null).thenComparing(Stand::kuendbarBis));
        return liste;
    }

    /** Der Vertrag mit der nächsten Frist in höchstens {@link #WARN_TAGE} Tagen (für „Nächster Schritt“). */
    public static Optional<Stand> naechsterBald(List<Vertrag> vertraege, LocalDate heute) {
        return staende(vertraege, heute).stream().filter(Stand::bald).findFirst();
    }

    /**
     * Die Erinnerungen im Tray: je Vertrag und Frist einmal, sobald sie höchstens {@link #WARN_TAGE} Tage entfernt ist. Der Schlüssel trägt den
     * Tag der Frist ({@link Erinnerungen#merken} behält ihn bis dahin). Nie Beträge.
     */
    public static List<Erinnerungen.Erinnerung> erinnerungen(List<Vertrag> vertraege, LocalDate heute, Set<String> gemeldet) {
        return staende(vertraege, heute).stream().filter(Stand::bald)
                .map(s -> new Erinnerungen.Erinnerung("V" + s.vertrag().id() + "-" + SCHLUESSEL.format(s.kuendbarBis()), VertragText.ERINNERUNG_TITEL,
                        VertragText.erinnerung(s.vertrag().name(), s.kuendbarBis(), s.tage())))
                .filter(e -> !gemeldet.contains(e.schluessel())).toList();
    }
}
