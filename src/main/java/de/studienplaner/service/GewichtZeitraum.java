package de.studienplaner.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Runde 12 (R11-6): der Zeitraum des Gewicht-Diagramms (rein). Gezeigt wird von {@link #ab} bis heute, jeweils einschließlich; Woche ist der
 * Standard (über Jahre war der Verlauf nutzlos). {@link #mittel} ist das Mittel der Einträge im gezeigten Abschnitt.
 */
public enum GewichtZeitraum {
    WOCHE("Woche"),
    MONAT("Monat"),
    DREI_MONATE("3 Monate"),
    SECHS_MONATE("6 Monate"),
    JAHR("1 Jahr");

    public static final GewichtZeitraum STANDARD = WOCHE;

    private final String titel;

    GewichtZeitraum(String titel) {
        this.titel = titel;
    }

    public String titel() {
        return titel;
    }

    public LocalDate ab(LocalDate heute) {
        return switch (this) {
            case WOCHE -> heute.minusWeeks(1);
            case MONAT -> heute.minusMonths(1);
            case DREI_MONATE -> heute.minusMonths(3);
            case SECHS_MONATE -> heute.minusMonths(6);
            case JAHR -> heute.minusYears(1);
        };
    }

    public List<LebenRechnung.Gewicht> im(List<LebenRechnung.Gewicht> liste, LocalDate heute) {
        LocalDate ab = ab(heute);
        return liste.stream().filter(g -> !g.datum().isBefore(ab) && !g.datum().isAfter(heute)).toList();
    }

    public Optional<Double> mittel(List<LebenRechnung.Gewicht> liste, LocalDate heute) {
        return im(liste, heute).stream().mapToDouble(LebenRechnung.Gewicht::kg).average().stream().boxed().findFirst()
                .map(m -> LebenRechnung.runden(m, 1));
    }

    public String mittelZeile(double kg) {
        return "Mittel (" + titel + "): " + LebenRechnung.zahl(kg, 1) + " kg";
    }
}
