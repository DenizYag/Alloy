package de.studienplaner.service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Reine Regeln (ohne JavaFX, getestet) für jedes Paar "Von … Bis" der App, damit der Nutzer nie einen ungültigen Zeitraum
 * speichern muss: Ändert er ein Feld so, dass das Paar nicht mehr stimmt, zieht das andere Feld mit. Leere Felder (null) und
 * Paare, die schon stimmen, bleiben unverändert; es gibt nie eine Fehlermeldung.
 * <ul>
 *   <li><b>Datum:</b> Liegt "Bis" vor "Von", wird nach einer Änderung von "Von" das "Bis" auf "Von" gesetzt, nach einer Änderung
 *       von "Bis" das "Von" auf "Bis". Ein späteres "Bis" bleibt.</li>
 *   <li><b>Uhrzeit (ein Tag):</b> Ist das Ende nicht nach dem Beginn, wird nach einer Änderung des Beginns das Ende auf Beginn
 *       plus die bisherige Dauer gesetzt (ohne Dauer 60 Minuten), höchstens 23:59; nach einer Änderung des Endes wird der
 *       Beginn auf Ende minus Dauer gesetzt, mindestens 00:00.</li>
 *   <li><b>Datum und Uhrzeit (mehrtägig):</b> dieselbe Regel für den Gesamtzeitpunkt, ohne Grenze um Mitternacht.</li>
 *   <li><b>Status-Daten:</b> Fertig am ≤ Abgeschickt am ≤ Erhalten am; nur gesetzte Felder werden angepasst.</li>
 * </ul>
 */
public final class VonBisAbgleich {

    /** Dauer, wenn es keine bisherige gibt. */
    public static final Duration STANDARD_DAUER = Duration.ofMinutes(60);

    private static final int LETZTE_MINUTE = 23 * 60 + 59;

    private VonBisAbgleich() {
    }

    // ---------- Datum ----------

    /** Ein Datumspaar. */
    public record DatumPaar(LocalDate von, LocalDate bis) {
    }

    /** Der Nutzer hat "Von" geändert: liegt "Bis" davor, wird "Bis" auf "Von" gesetzt. */
    public static DatumPaar datumNachVon(LocalDate von, LocalDate bis) {
        if (von != null && bis != null && bis.isBefore(von)) {
            return new DatumPaar(von, von);
        }
        return new DatumPaar(von, bis);
    }

    /** Der Nutzer hat "Bis" geändert: liegt es vor "Von", wird "Von" auf "Bis" gesetzt. */
    public static DatumPaar datumNachBis(LocalDate von, LocalDate bis) {
        if (von != null && bis != null && bis.isBefore(von)) {
            return new DatumPaar(bis, bis);
        }
        return new DatumPaar(von, bis);
    }

    // ---------- Uhrzeit an einem Tag ----------

    /** Ein Uhrzeitpaar (Beginn, Ende). */
    public record ZeitPaar(LocalTime beginn, LocalTime ende) {
    }

    /**
     * Der Nutzer hat den Beginn geändert.
     *
     * @param dauer die bisherige Dauer (null oder nicht positiv = 60 Minuten)
     */
    public static ZeitPaar zeitNachBeginn(LocalTime beginn, LocalTime ende, Duration dauer) {
        if (beginn == null || ende == null || ende.isAfter(beginn)) {
            return new ZeitPaar(beginn, ende);
        }
        int minute = Math.min(minuten(beginn) + dauerMinuten(dauer), LETZTE_MINUTE);
        return new ZeitPaar(beginn, LocalTime.of(minute / 60, minute % 60));
    }

    /** Der Nutzer hat das Ende geändert: Liegt es nicht nach dem Beginn, wird der Beginn auf Ende minus Dauer gesetzt. */
    public static ZeitPaar zeitNachEnde(LocalTime beginn, LocalTime ende, Duration dauer) {
        if (beginn == null || ende == null || ende.isAfter(beginn)) {
            return new ZeitPaar(beginn, ende);
        }
        int minute = Math.max(minuten(ende) - dauerMinuten(dauer), 0);
        return new ZeitPaar(LocalTime.of(minute / 60, minute % 60), ende);
    }

    /**
     * P7: Der Nutzer hat den Beginn eines Paars geändert, das über Mitternacht gehen darf (Arbeit, {@link ArbeitRechnung#endeAmFolgetag}): Die
     * bisherige Dauer bleibt, das Ende wandert mit, auch über 24:00 hinaus (09–17 mit Beginn 18:00 wird 18–02 am Folgetag). Ohne bisherige Dauer
     * bleibt das Ende, außer es ist gleich dem Beginn (dann 60 Minuten). Eine Nachtschicht entsteht sonst nur über das Ende.
     */
    public static ZeitPaar zeitNachBeginnUeberNacht(LocalTime beginn, LocalTime ende, Duration dauer) {
        boolean ohneDauer = dauer == null || dauer.isZero() || dauer.isNegative();
        if (beginn == null || ende == null || ohneDauer && !ende.equals(beginn)) {
            return new ZeitPaar(beginn, ende);
        }
        return new ZeitPaar(beginn, beginn.plusMinutes(dauerMinuten(dauer)));
    }

    /** P7: Wie {@link #zeitNachEnde} über Mitternacht: Nur bei Ende gleich Beginn wird der Beginn auf Ende minus Dauer gesetzt. */
    public static ZeitPaar zeitNachEndeUeberNacht(LocalTime beginn, LocalTime ende, Duration dauer) {
        if (beginn == null || ende == null || !ende.equals(beginn)) {
            return new ZeitPaar(beginn, ende);
        }
        return new ZeitPaar(ende.minusMinutes(dauerMinuten(dauer)), ende);
    }

    // ---------- Datum und Uhrzeit ----------

    /** Ein Paar aus Zeitpunkten (Datum plus Uhrzeit). */
    public record ZeitpunktPaar(LocalDateTime von, LocalDateTime bis) {
    }

    /** Der Nutzer hat den Beginn geändert: Ist das Ende nicht danach, wird es auf Beginn plus Dauer gesetzt. */
    public static ZeitpunktPaar zeitpunktNachVon(LocalDateTime von, LocalDateTime bis, Duration dauer) {
        if (von == null || bis == null || bis.isAfter(von)) {
            return new ZeitpunktPaar(von, bis);
        }
        return new ZeitpunktPaar(von, von.plus(dauerOderStandard(dauer)));
    }

    /** Der Nutzer hat das Ende geändert: Ist es nicht nach dem Beginn, wird der Beginn auf Ende minus Dauer gesetzt. */
    public static ZeitpunktPaar zeitpunktNachBis(LocalDateTime von, LocalDateTime bis, Duration dauer) {
        if (von == null || bis == null || bis.isAfter(von)) {
            return new ZeitpunktPaar(von, bis);
        }
        return new ZeitpunktPaar(bis.minus(dauerOderStandard(dauer)), bis);
    }

    // ---------- Status-Daten ----------

    /**
     * Der Nutzer hat ein Datum der Status geändert: Spätere gesetzte Daten, die davor liegen, ziehen mit (werden gleich dem
     * geänderten); frühere gesetzte Daten, die danach liegen, ebenso. Leere Felder bleiben leer.
     */
    public static StatusDaten statusNachAenderung(StatusDaten daten, StatusDatenFreigabe.Feld geaendert) {
        LocalDate[] tage = {daten.fertigAm(), daten.abgeschicktAm(), daten.erhaltenAm()};
        int stelle = geaendert.ordinal();
        LocalDate neu = tage[stelle];
        if (neu == null) {
            return daten;
        }
        for (int i = 0; i < tage.length; i++) {
            if (tage[i] == null || i == stelle) {
                continue;
            }
            boolean spaeter = i > stelle;
            if (spaeter && tage[i].isBefore(neu) || !spaeter && tage[i].isAfter(neu)) {
                tage[i] = neu;
            }
        }
        return new StatusDaten(tage[0], tage[1], tage[2]);
    }

    // ---------- Hilfen ----------

    /** Der Hinweis, was angepasst wurde: "Bis wurde angepasst." bzw. "Abgeschickt am und Erhalten am wurden angepasst." */
    public static String hinweis(java.util.List<String> namen) {
        if (namen.size() == 1) {
            return namen.get(0) + Sprache.t(" wurde angepasst.", " was adjusted.");
        }
        return String.join(", ", namen.subList(0, namen.size() - 1)) + Sprache.t(" und ", " and ") + namen.get(namen.size() - 1)
                + Sprache.t(" wurden angepasst.", " were adjusted.");
    }

    /** Die Dauer zwischen zwei Uhrzeiten; null, wenn eine fehlt oder das Ende nicht nach dem Beginn liegt. */
    public static Duration dauer(LocalTime beginn, LocalTime ende) {
        if (beginn == null || ende == null || !ende.isAfter(beginn)) {
            return null;
        }
        return Duration.ofMinutes(minuten(ende) - minuten(beginn));
    }

    /** Die Dauer zwischen zwei Zeitpunkten; null, wenn einer fehlt oder das Ende nicht danach liegt. */
    public static Duration dauer(LocalDateTime von, LocalDateTime bis) {
        if (von == null || bis == null || !bis.isAfter(von)) {
            return null;
        }
        return Duration.between(von, bis);
    }

    private static int minuten(LocalTime zeit) {
        return zeit.getHour() * 60 + zeit.getMinute();
    }

    private static int dauerMinuten(Duration dauer) {
        return (int) Math.min(dauerOderStandard(dauer).toMinutes(), 24 * 60);
    }

    private static Duration dauerOderStandard(Duration dauer) {
        return dauer == null || dauer.isZero() || dauer.isNegative() ? STANDARD_DAUER : dauer;
    }
}
