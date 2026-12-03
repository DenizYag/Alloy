package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Runde 15: die Regeln des Bereichs Ziele und Gewohnheiten (rein, ohne JavaFX und Spring; „heute“ als Parameter): wann eine Gewohnheit
 * fällig ist, Serie und Rekord, die Heatmap der letzten {@value #WOCHEN} Wochen, der Fortschritt eines Ziels und der Stimmungsverlauf.
 * <p>
 * Serie: Tage in Folge mit Haken, rückwärts ab heute; ein fälliger Tag ohne Haken beendet sie, freie Tage (nicht fällig) überspringt sie.
 * Heute ohne Haken zählt noch nicht als verpasst (der Tag läuft noch).
 */
public final class ZieleRechnung {

    public static final int WOCHEN = 12;
    public static final int STIMMUNG_TAGE = 30;
    /** Alle Wochentage (Ziffern wie {@link DayOfWeek#getValue()}). */
    public static final String TAEGLICH = "1234567";

    /** Eine Gewohnheit für die Heatmap: Wochentage, ab wann es sie gibt (null = immer), die Tage mit Haken. */
    public record Plan(String wochentage, LocalDate angelegt, Set<LocalDate> haken) { }

    /**
     * Ein Feld der Heatmap.
     *
     * @param stufe  0 (nichts erledigt) bis 4 (alles Fällige erledigt)
     * @param zukunft nach heute (leer gezeichnet)
     */
    public record Feld(LocalDate tag, int erledigt, int faellig, int stufe, boolean zukunft) { }

    /** Ein Tag der Stimmungskurve; Stimmung null = kein Eintrag. */
    public record Punkt(LocalDate tag, Integer stimmung) { }

    private ZieleRechnung() {
    }

    // ---------- Wochentage

    /** Die gewählten Tage als Ziffernfolge ("135" = Mo, Mi, Fr); leer bei keinem Tag. */
    public static String wochentage(Collection<DayOfWeek> tage) {
        Set<DayOfWeek> sortiert = EnumSet.noneOf(DayOfWeek.class);
        sortiert.addAll(tage);
        StringBuilder text = new StringBuilder();
        sortiert.forEach(t -> text.append(t.getValue()));
        return text.toString();
    }

    /** Die Tage einer Ziffernfolge; null oder leer = täglich. */
    public static Set<DayOfWeek> tage(String wochentage) {
        Set<DayOfWeek> tage = EnumSet.noneOf(DayOfWeek.class);
        if (wochentage == null || wochentage.isBlank()) {
            return EnumSet.allOf(DayOfWeek.class);
        }
        for (char c : wochentage.toCharArray()) {
            if (c >= '1' && c <= '7') {
                tage.add(DayOfWeek.of(c - '0'));
            }
        }
        return tage.isEmpty() ? EnumSet.allOf(DayOfWeek.class) : tage;
    }

    public static boolean faellig(String wochentage, LocalDate tag) {
        return tage(wochentage).contains(tag.getDayOfWeek());
    }

    // ---------- Serie und Rekord

    public static int serie(String wochentage, Set<LocalDate> haken, LocalDate heute) {
        LocalDate frueheste = haken.stream().min(LocalDate::compareTo).orElse(null);
        if (frueheste == null) {
            return 0;
        }
        int serie = 0;
        for (LocalDate tag = haken.contains(heute) ? heute : heute.minusDays(1); !tag.isBefore(frueheste); tag = tag.minusDays(1)) {
            if (haken.contains(tag)) {
                serie++;
            } else if (faellig(wochentage, tag)) {
                break;
            }
        }
        return serie;
    }

    /** Die längste Serie überhaupt (bis zum letzten Haken). */
    public static int rekord(String wochentage, Set<LocalDate> haken) {
        LocalDate erste = haken.stream().min(LocalDate::compareTo).orElse(null);
        if (erste == null) {
            return 0;
        }
        LocalDate letzte = haken.stream().max(LocalDate::compareTo).orElseThrow();
        int rekord = 0;
        int lauf = 0;
        for (LocalDate tag = erste; !tag.isAfter(letzte); tag = tag.plusDays(1)) {
            if (haken.contains(tag)) {
                rekord = Math.max(rekord, ++lauf);
            } else if (faellig(wochentage, tag)) {
                lauf = 0;
            }
        }
        return rekord;
    }

    /** Tage bis heute, an denen mindestens eine Gewohnheit abgehakt ist (für die XP). */
    public static int tageMitHaken(Collection<Plan> plaene, LocalDate heute) {
        Set<LocalDate> tage = new HashSet<>();
        plaene.forEach(p -> p.haken().stream().filter(t -> !t.isAfter(heute)).forEach(tage::add));
        return tage.size();
    }

    // ---------- Heatmap

    /** {@value #WOCHEN} Wochen (Montag bis Sonntag), die letzte ist die aktuelle; je Woche 7 Felder. */
    public static List<List<Feld>> heatmap(Collection<Plan> plaene, LocalDate heute) {
        LocalDate montag = heute.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(WOCHEN - 1);
        List<List<Feld>> wochen = new ArrayList<>();
        for (int w = 0; w < WOCHEN; w++) {
            List<Feld> woche = new ArrayList<>();
            for (int d = 0; d < 7; d++) {
                LocalDate tag = montag.plusDays(7L * w + d);
                if (tag.isAfter(heute)) {
                    woche.add(new Feld(tag, 0, 0, 0, true));
                    continue;
                }
                int erledigt = (int) plaene.stream().filter(p -> p.haken().contains(tag)).count();
                int faellig = (int) plaene.stream().filter(p -> (p.angelegt() == null || !tag.isBefore(p.angelegt())) && faellig(p.wochentage(), tag)).count();
                woche.add(new Feld(tag, erledigt, faellig, stufe(erledigt, faellig), false));
            }
            wochen.add(woche);
        }
        return wochen;
    }

    /** 0 = nichts, 1 = unter einem Drittel, 2 = bis zwei Drittel, 3 = mehr, 4 = alles Fällige erledigt. */
    public static int stufe(int erledigt, int faellig) {
        if (erledigt <= 0) {
            return 0;
        }
        double anteil = (double) erledigt / Math.max(faellig, erledigt);
        return anteil >= 1 ? 4 : anteil > 2.0 / 3 ? 3 : anteil >= 1.0 / 3 ? 2 : 1;
    }

    // ---------- Ziele

    /**
     * Fortschritt eines Ziels in Prozent (abgerundet): 100, wenn es von Hand erreicht ist oder das verknüpfte Modul bestanden ist;
     * sonst der Anteil erledigter Teilschritte; ohne Teilschritte 0.
     */
    public static int prozent(boolean erreicht, boolean modulBestanden, int erledigt, int schritte) {
        return prozent(erreicht, modulBestanden, null, erledigt, schritte);
    }

    /** Wie oben; mit verknüpftem Sparziel ({@code sparAnteil} 0 bis 1, null = keins) kommt der Fortschritt von dort (abgerundet). */
    public static int prozent(boolean erreicht, boolean modulBestanden, Double sparAnteil, int erledigt, int schritte) {
        if (erreicht || modulBestanden) {
            return 100;
        }
        if (sparAnteil != null) {
            return (int) Math.min(100, Math.max(0, Math.floor(sparAnteil * 100)));
        }
        return schritte <= 0 ? 0 : Math.min(100, Math.max(0, erledigt) * 100 / schritte);
    }

    // ---------- Stimmung

    /** Die letzten {@value #STIMMUNG_TAGE} Tage bis heute, ältester zuerst; Tage ohne Eintrag mit Stimmung null. */
    public static List<Punkt> stimmungsverlauf(Map<LocalDate, Integer> stimmungen, LocalDate heute) {
        List<Punkt> punkte = new ArrayList<>();
        for (int i = STIMMUNG_TAGE - 1; i >= 0; i--) {
            LocalDate tag = heute.minusDays(i);
            punkte.add(new Punkt(tag, stimmungen.get(tag)));
        }
        return punkte;
    }
}
