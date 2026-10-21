package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Statistik eines Monats (für eine Job-Profil oder alle; reine Rechnung, ohne JavaFX). Beträge sind BigDecimal (HALF_UP,
 * zwei Stellen), Stunden werden als Minuten gerechnet.
 * <p>
 * <b>Definitionen</b> (AUSGEFALLENE Einsätze zählen nirgends mit):
 * <ul>
 *   <li>Einsätze: Anzahl der Einsätze im Monat ohne AUSGEFALLEN.</li>
 *   <li>Stunden gesamt: alle Einsätze des Monats ohne AUSGEFALLEN, auch geplante und künftige.</li>
 *   <li>Stunden geleistet: Einsätze mit Status FERTIG, ABGESCHICKT oder ERHALTEN. Bei Gehalt-Job-Profilen, die keinen
 *       Status pro Einsatz haben: Einsätze mit Datum bis heute (heute zählt mit). Ein Einsatz, der nur GEPLANT ist,
 *       gilt also nie als geleistet, auch wenn sein Datum vorbei ist.</li>
 *   <li>Verdienst nach Status getrennt (Geplant, Fertig = noch abzurechnen, Abgeschickt = erwartet, Erhalten): Lohn-Einsätze
 *       einzeln mit ihrem Status, Gehalts-Monate mit ihrem Monatsstatus. Einsätze ohne Job-Profil und Einsätze von
 *       Gehalt-Job-Profile bringen keinen eigenen Verdienst.</li>
 *   <li>Gesamt = Summe aller vier; Offen = Fertig + Abgeschickt.</li>
 *   <li>Einsätze ohne Job-Profil: Anzahl im Monat (ohne AUSGEFALLEN); ihr Verdienst ist nicht berechenbar.</li>
 *   <li>Offen aus früheren Monaten: Betrag der noch offenen Lohn-Einsätze früherer Monate (siehe VormonatsOffen); er
 *       gehört nicht zu Gesamt und nicht zu Offen des Monats.</li>
 *   <li>Ø Arbeitszeit pro Woche je Job-Profil: Stunden gesamt der Job-Profil im Monat ÷ (Tage des Monats ÷ 7), zwei Stellen,
 *       HALF_UP. Einsätze ohne Job-Profil stehen zusammen als "Ohne Job-Profil" (zuletzt).</li>
 * </ul>
 */
public record MonatsStatistik(YearMonth monat, int einsaetze, int minutenGesamt, int minutenGeleistet,
                              BigDecimal geplant, BigDecimal fertig, BigDecimal abgeschickt, BigDecimal erhalten,
                              List<WochenStunden> wochenstunden, int einsaetzeOhneTaetigkeit,
                              BigDecimal offenFrueher) {

    /** Ohne Angaben zu Einsätzen ohne Job-Profil und zu früheren Monaten. */
    public MonatsStatistik(YearMonth monat, int einsaetze, int minutenGesamt, int minutenGeleistet,
                           BigDecimal geplant, BigDecimal fertig, BigDecimal abgeschickt, BigDecimal erhalten,
                           List<WochenStunden> wochenstunden) {
        this(monat, einsaetze, minutenGesamt, minutenGeleistet, geplant, fertig, abgeschickt, erhalten, wochenstunden,
                0, BigDecimal.ZERO.setScale(2));
    }

    /** Dieselbe Statistik mit dem Betrag, der aus früheren Monaten noch offen ist (fließt nicht in "Gesamt" ein). */
    public MonatsStatistik mitOffenFrueher(BigDecimal betrag) {
        return new MonatsStatistik(monat, einsaetze, minutenGesamt, minutenGeleistet, geplant, fertig, abgeschickt,
                erhalten, wochenstunden, einsaetzeOhneTaetigkeit, betrag);
    }

    /** Der Name, unter dem Einsätze ohne Job-Profil zusammen aufgeführt werden. */
    public static final String OHNE_TAETIGKEIT = "Ohne Job-Profil";

    /** Ø Arbeitszeit pro Woche einer Job-Profil. */
    public record WochenStunden(String name, BigDecimal stunden) {
    }

    /** Verdienst gesamt. */
    public BigDecimal gesamt() {
        return geplant.add(fertig).add(abgeschickt).add(erhalten);
    }

    /** Noch nicht eingegangen: Fertig + Abgeschickt. */
    public BigDecimal offen() {
        return fertig.add(abgeschickt);
    }

    /**
     * @param vorkommen die Einsätze des Monats (schon nach Job-Profil gefiltert, falls gewünscht)
     * @param gehalt    die Gehalts-Monate dieses Monats (schon gefiltert)
     * @param heute     für "geleistet" bei Gehalt-Job-Profile
     * @param namen     Name je Job-Profil-Id (für die Wochenstunden)
     */
    public static MonatsStatistik berechnen(YearMonth monat, List<ArbeitVorkommen> vorkommen,
                                            List<GehaltsMonat> gehalt, LocalDate heute, Map<Long, String> namen) {
        int anzahl = 0;
        int ohneTaetigkeit = 0;
        int gesamt = 0;
        int geleistet = 0;
        BigDecimal[] summe = new BigDecimal[ArbeitStatus.values().length];
        java.util.Arrays.fill(summe, BigDecimal.ZERO.setScale(2));
        Map<String, Integer> minutenJeName = new HashMap<>();
        for (ArbeitVorkommen v : vorkommen) {
            if (v.ausgefallen()) {
                continue;
            }
            anzahl++;
            if (v.jobId() == null) {
                ohneTaetigkeit++;
            }
            gesamt += v.minuten();
            // Gehalt: bis heute gearbeitet (auch ohne Fertig), außer Krank; Lohn: nur mit Status Fertig, Abgeschickt, Erhalten.
            boolean geleistetEinsatz = v.verguetung() == de.studienplaner.model.Verguetung.GEHALT
                    ? !v.datum().isAfter(heute) && !v.krank()
                    : v.status() == ArbeitStatus.FERTIG || v.status() == ArbeitStatus.ABGESCHICKT
                    || v.status() == ArbeitStatus.ERHALTEN;
            if (geleistetEinsatz) {
                geleistet += v.minuten();
            }
            BigDecimal verdienst = v.verdienst();
            if (verdienst != null && v.status() != null) {
                summe[v.status().ordinal()] = summe[v.status().ordinal()].add(verdienst);
            }
            String name = v.jobId() == null ? OHNE_TAETIGKEIT : namen.getOrDefault(v.jobId(), OHNE_TAETIGKEIT);
            minutenJeName.merge(name, v.minuten(), Integer::sum);
        }
        for (GehaltsMonat g : gehalt) {
            if (g.betrag() != null && g.status() != null && g.status() != ArbeitStatus.AUSGEFALLEN) {
                summe[g.status().ordinal()] = summe[g.status().ordinal()].add(g.betrag());
            }
        }
        long tage = monat.lengthOfMonth();
        List<WochenStunden> woche = new ArrayList<>();
        minutenJeName.entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<String, Integer> e) -> OHNE_TAETIGKEIT.equals(e.getKey()))
                        .thenComparing(Map.Entry::getKey, String.CASE_INSENSITIVE_ORDER))
                .forEach(e -> woche.add(new WochenStunden(e.getKey(), BigDecimal.valueOf(e.getValue() * 7L)
                        .divide(BigDecimal.valueOf(60L * tage), 2, RoundingMode.HALF_UP))));
        return new MonatsStatistik(monat, anzahl, gesamt, geleistet, summe[ArbeitStatus.GEPLANT.ordinal()],
                summe[ArbeitStatus.FERTIG.ordinal()], summe[ArbeitStatus.ABGESCHICKT.ordinal()],
                summe[ArbeitStatus.ERHALTEN.ordinal()], woche, ohneTaetigkeit, BigDecimal.ZERO.setScale(2));
    }
}
