package de.studienplaner.service;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Set;

/**
 * Tage ohne Lehrveranstaltung (rein): die gesetzlichen Feiertage in Hamburg und die Weihnachtspause (24.12. bis 06.01.). Die vorlesungsfreie Zeit
 * zwischen den Semestern liegt außerhalb der Zeiträume aus Stine und braucht keine eigene Regel. Ostern nach der Gaußschen Osterformel
 * (gregorianisch).
 */
public final class Vorlesungsfrei {

    private static final Set<MonthDay> FESTE = Set.of(MonthDay.of(1, 1), MonthDay.of(5, 1), MonthDay.of(10, 3), MonthDay.of(10, 31),
            MonthDay.of(12, 25), MonthDay.of(12, 26));

    private Vorlesungsfrei() {
    }

    /** Fällt an diesem Tag die Lehre aus? */
    public static boolean istFrei(LocalDate tag) {
        return istFeiertag(tag) || inWeihnachtspause(tag);
    }

    public static boolean istFeiertag(LocalDate tag) {
        if (FESTE.contains(MonthDay.from(tag))) {
            return true;
        }
        LocalDate ostern = ostersonntag(tag.getYear());
        return tag.equals(ostern.minusDays(2)) || tag.equals(ostern.plusDays(1)) || tag.equals(ostern.plusDays(39)) || tag.equals(ostern.plusDays(50));
    }

    /** 24.12. bis 06.01. (beide Grenzen gehören dazu). */
    public static boolean inWeihnachtspause(LocalDate tag) {
        int monat = tag.getMonthValue();
        int t = tag.getDayOfMonth();
        return (monat == 12 && t >= 24) || (monat == 1 && t <= 6);
    }

    /** Ostersonntag (anonymer gregorianischer Algorithmus). */
    public static LocalDate ostersonntag(int jahr) {
        int a = jahr % 19;
        int b = jahr / 100;
        int c = jahr % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int monat = (h + l - 7 * m + 114) / 31;
        int tag = ((h + l - 7 * m + 114) % 31) + 1;
        return LocalDate.of(jahr, monat, tag);
    }
}
