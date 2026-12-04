package de.studienplaner.service;

import de.studienplaner.model.VertragDanach;
import de.studienplaner.model.VertragKuendigung;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Runde 15 (12): Verträge und Kündigungsfristen, rein (ohne JavaFX und Spring; heute als Parameter). Ein Vertrag ist eine monatliche Buchung mit
 * Beginn, Mindestlaufzeit bis (Runde 17 als Datum; Altdaten: Monate), Kündigungsfrist und Verlängerung. Kündbar ist bis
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

    /** Runde 17: die Auswahl „Rhythmus“ im Vertragsfenster. */
    public static final List<FinanzMuster.Rhythmus> RHYTHMEN = List.of(FinanzMuster.Rhythmus.MONATLICH, FinanzMuster.Rhythmus.VIERTELJAEHRLICH,
            FinanzMuster.Rhythmus.JAEHRLICH);

    /**
     * @param mindestBis    letzter Tag der Mindestlaufzeit; null = jederzeit kündbar (es gilt gleich „danach“)
     * @param frist         Kündigungsfrist (0 = jederzeit)
     * @param verlaengerung Monate, um die er sich ohne Kündigung verlängert (0 = wie 1)
     * @param gekuendigt    „Läuft bis“ der Buchung (null = läuft weiter)
     */
    public record Vertrag(Long id, String name, LocalDate beginn, LocalDate mindestBis, Period frist, int verlaengerung, LocalDate gekuendigt) {
        /** Altdaten (Runde 15): Laufzeit und Frist in Monaten; Mindestlaufzeit bis = Tag vor „Beginn + Laufzeit“. */
        public Vertrag(Long id, String name, LocalDate beginn, int laufzeit, int frist, int verlaengerung, LocalDate gekuendigt) {
            this(id, name, beginn, beginn.plusMonths(laufzeit).minusDays(1), Period.ofMonths(frist), verlaengerung, gekuendigt);
        }
    }

    /** Runde 17: die Werte des Vertragsfensters; {@code betrag} je Zahlung im {@code rhythmus}. */
    public record Daten(String name, BigDecimal betrag, FinanzMuster.Rhythmus rhythmus, String kategorie, LocalDate beginn, LocalDate mindestBis,
                        VertragKuendigung kuendigung, VertragDanach danach) { }

    /** @param tage bis zur Frist (0 = heute letzter Tag); {@code bald} = höchstens {@link #WARN_TAGE} und nicht gekündigt */
    public record Stand(Vertrag vertrag, LocalDate laufzeitEnde, LocalDate kuendbarBis, long tage, boolean bald) {
        /** „kündbar bis 30.11.“ oder „gekündigt“. */
        public String text() {
            return vertrag.gekuendigt() != null ? Sprache.t("gekündigt", "cancelled")
                    : Sprache.t("kündbar bis ", "cancellable until ") + TT_MM.format(kuendbarBis);
        }

        /** Runde 17: der Tag, ab dem sich der Vertrag ohne Kündigung verlängert. */
        public LocalDate naechsteVerlaengerung() {
            return laufzeitEnde.plusDays(1);
        }
    }

    /** Wirft bei unmöglichen Werten (der Dienst speichert sie dann nicht). */
    public static void pruefen(int laufzeit, int frist, int verlaengerung) {
        if (laufzeit < 1 || laufzeit > LAUFZEIT_MAX) {
            throw new IllegalArgumentException(Sprache.englisch() ? "The minimum term is between 1 and " + LAUFZEIT_MAX + " months."
                    : "Die Mindestlaufzeit liegt zwischen 1 und " + LAUFZEIT_MAX + " Monaten.");
        }
        if (frist < 0 || frist > FRIST_MAX || frist >= laufzeit) {
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "The notice period is between 0 and " + FRIST_MAX + " months and shorter than the term."
                    : "Die Kündigungsfrist liegt zwischen 0 und " + FRIST_MAX + " Monaten und unter der Laufzeit.");
        }
        if (verlaengerung < 0 || verlaengerung > LAUFZEIT_MAX) {
            throw new IllegalArgumentException(Sprache.englisch() ? "The renewal is between 0 and " + LAUFZEIT_MAX + " months."
                    : "Die Verlängerung liegt zwischen 0 und " + LAUFZEIT_MAX + " Monaten.");
        }
    }

    /** Die nächste Frist ab heute (heute zählt noch). Ohne Mindestlaufzeit beginnt der erste Abschnitt „danach“ mit dem Beginn. */
    public static Stand stand(Vertrag v, LocalDate heute) {
        int weiter = Math.max(1, v.verlaengerung());
        LocalDate ende = v.mindestBis() != null ? v.mindestBis() : v.beginn().minusDays(1);
        while (bis(ende, v.frist()).isBefore(heute)) {
            ende = ende.plusDays(1).plusMonths(weiter).minusDays(1);
        }
        LocalDate kuendbar = bis(ende, v.frist());
        long tage = ChronoUnit.DAYS.between(heute, kuendbar);
        return new Stand(v, ende, kuendbar, tage, v.gekuendigt() == null && tage <= WARN_TAGE);
    }

    /** Ende minus Frist: das Ende ist der letzte Tag eines Laufzeit-Monats, die Kündigung muss eine volle Frist vorher da sein. */
    private static LocalDate bis(LocalDate ende, Period frist) {
        return ende.plusDays(1).minus(frist).minusDays(1);
    }

    // ---------- Runde 17: Vertragsfenster (Auswahl ↔ Dauer, Altdaten, Rhythmus, Prüfung)

    public static Period dauer(VertragKuendigung k) {
        return switch (k) {
            case JEDERZEIT -> Period.ZERO;
            case ZWEI_WOCHEN -> Period.ofWeeks(2);
            case EIN_MONAT -> Period.ofMonths(1);
            case DREI_MONATE -> Period.ofMonths(3);
        };
    }

    public static int monate(VertragDanach d) {
        return d == VertragDanach.ZWOELF_MONATE ? 12 : 1;
    }

    /** Altdaten: Frist in Monaten → nächstliegende Auswahl (2 Monate werden 3, damit die Erinnerung nicht zu spät kommt). */
    public static VertragKuendigung kuendigungAus(Integer monate) {
        return monate == null || monate <= 0 ? VertragKuendigung.JEDERZEIT : monate == 1 ? VertragKuendigung.EIN_MONAT : VertragKuendigung.DREI_MONATE;
    }

    /** Altdaten: Verlängerung in Monaten → Auswahl (bis 1 Monat: monatlich kündbar, sonst 12 Monate). */
    public static VertragDanach danachAus(Integer monate) {
        return monate == null || monate <= 1 ? VertragDanach.MONATLICH : VertragDanach.ZWOELF_MONATE;
    }

    /** Der gespeicherte Name eines Rhythmus; null oder unbekannt = monatlich. */
    public static FinanzMuster.Rhythmus rhythmus(String name) {
        return RHYTHMEN.stream().filter(r -> r.name().equals(name)).findFirst().orElse(FinanzMuster.Rhythmus.MONATLICH);
    }

    public static int monate(FinanzMuster.Rhythmus r) {
        return switch (r) {
            case VIERTELJAEHRLICH -> 3;
            case HALBJAEHRLICH -> 6;
            case JAEHRLICH -> 12;
            default -> 1;
        };
    }

    /** Was die monatliche Buchung trägt: Betrag je Zahlung geteilt durch die Monate des Rhythmus (Finanzen rechnen nur monatlich). */
    public static BigDecimal monatsanteil(BigDecimal zahlung, FinanzMuster.Rhythmus r) {
        return zahlung.divide(BigDecimal.valueOf(monate(r)), 2, RoundingMode.HALF_UP);
    }

    /** Der Betrag je Zahlung: der gemerkte, solange die Buchung noch seinen Monatsanteil trägt (sonst wurde sie in den Finanzen geändert). */
    public static BigDecimal zahlung(BigDecimal monatsbetrag, BigDecimal gemerkt, FinanzMuster.Rhythmus r) {
        if (gemerkt != null && monatsanteil(gemerkt, r).compareTo(monatsbetrag) == 0) {
            return gemerkt;
        }
        return monatsbetrag.multiply(BigDecimal.valueOf(monate(r)));
    }

    /** Die Mindestlaufzeit endet nicht vor dem Beginn (leer ist erlaubt). */
    public static Optional<String> mindestFehler(LocalDate beginn, LocalDate mindestBis) {
        return beginn != null && mindestBis != null && mindestBis.isBefore(beginn) ? Optional.of(VertragText.MINDEST_VOR_BEGINN) : Optional.empty();
    }

    /** Der erste Grund, warum sich die Werte nicht speichern lassen; leer = in Ordnung. */
    public static Optional<String> fehler(Daten d) {
        if (d.name() == null || d.name().isBlank()) {
            return Optional.of(VertragText.NAME_FEHLT);
        }
        if (d.betrag() == null || d.rhythmus() == null || !RHYTHMEN.contains(d.rhythmus()) || monatsanteil(d.betrag(), d.rhythmus()).signum() <= 0) {
            return Optional.of(VertragText.BETRAG_FEHLT);
        }
        if (d.kategorie() == null || d.kategorie().isBlank()) {
            return Optional.of(VertragText.KATEGORIE_FEHLT);
        }
        if (d.beginn() == null) {
            return Optional.of(VertragText.BEGINN_FEHLT);
        }
        if (d.kuendigung() == null || d.danach() == null) {
            return Optional.of(VertragText.AUSWAHL_FEHLT);
        }
        return mindestFehler(d.beginn(), d.mindestBis());
    }

    /** Der Vertrag zu den Werten des Fensters (für „Kündigen bis“ und „Nächste Verlängerung“, bevor gespeichert ist). */
    public static Vertrag vertrag(Long id, Daten d, LocalDate gekuendigt) {
        return new Vertrag(id, d.name(), d.beginn(), d.mindestBis(), dauer(d.kuendigung()), monate(d.danach()), gekuendigt);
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
