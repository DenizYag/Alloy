package de.studienplaner.ui;

/**
 * Achsen der Lifestyle-Diagramme (rein, ohne JavaFX): runde Schritte, wenige Beschriftungen und immer etwas Luft am Rand, damit der erste und
 * der letzte Punkt nie halb abgeschnitten sind.
 */
final class DiagrammSkala {

    /** Untere und obere Grenze und der Abstand der Striche. */
    record Bereich(double unten, double oben, double schritt) { }

    /** So viele Beschriftungen auf der Werte-Achse, etwa. */
    static final int BESCHRIFTUNGEN = 5;
    /** Mindestens so viel Luft (Anteil eines Schritts) zwischen einem Wert und dem Rand. */
    private static final double LUFT = 0.25;

    private DiagrammSkala() {
    }

    /** Werte-Achse: ein runder Schritt (1, 2, 2,5 oder 5 mal 10 hoch n), Grenzen auf Vielfachen davon, Luft am Rand. */
    static Bereich werte(double min, double max) {
        // kleine Schwankungen nicht aufblasen: die Achse umfasst mindestens 10 % des größten Werts (7,5 bis 7,8 h sieht sonst wie ein Absturz aus)
        double spanne = Math.max(max - min, Math.abs(max) * 0.1);
        if (spanne <= 0) {
            spanne = 1;
        }
        if (max - min < spanne) {
            double mehr = (spanne - (max - min)) / 2; // gleichmäßig nach oben und unten aufweiten
            min = min - mehr < 0 && min >= 0 ? 0 : min - mehr;
            max = max + mehr;
        }
        double schritt = rund(spanne / (BESCHRIFTUNGEN - 1));
        double unten = Math.floor(min / schritt) * schritt;
        if (min - unten < LUFT * schritt) {
            unten -= schritt;
        }
        double oben = Math.ceil(max / schritt) * schritt;
        if (oben - max < LUFT * schritt) {
            oben += schritt;
        }
        if (min >= 0 && unten < 0) {
            unten = 0; // keine negativen Stunden, Kilo oder Euro, wenn es keine gibt
        }
        return new Bereich(unten + 0.0, oben + 0.0, schritt); // + 0,0 macht aus −0 eine 0 (sonst steht „-0“ an der Achse)
    }

    /** Zeit-Achse in Tagen (Epochentag): Striche im Abstand von {@link #tagSchritt}, links und rechts ganze Tage Luft. */
    static Bereich tage(long von, long bis) {
        if (bis <= von) {
            return new Bereich(von - 1, von + 1, 1);
        }
        long spanne = bis - von;
        long luft = Math.max(1, Math.round(spanne * 0.03));
        return new Bereich(von - luft, bis + luft, tagSchritt(spanne + 2 * luft));
    }

    /**
     * Runde 7: die Zeitachse aller Lifestyle-Diagramme. Bis {@link #TAGE_HOECHSTENS} Tage zählt x in Tagen (Striche „14.11.“); darüber in
     * Monaten: x = laufender Monat (Jahr · 12 + Monat − 1) plus Anteil des Tages, die Striche stehen genau am Monatsanfang (alle 1, 2, 3, 6
     * oder 12 Monate, höchstens zwölf Beschriftungen). Vorher standen die Striche an beliebigen Tagen („28.03., 26.09.“).
     */
    record Zeitachse(boolean monate, Bereich bereich) {

        /** Die x-Zahl eines Tages. */
        double x(java.time.LocalDate tag) {
            if (!monate) {
                return tag.toEpochDay();
            }
            return tag.getYear() * 12L + tag.getMonthValue() - 1 + (tag.getDayOfMonth() - 1) / (double) tag.lengthOfMonth();
        }

        /** Der Tag zu einer x-Zahl (Umkehrung von {@link #x}). */
        java.time.LocalDate tag(double x) {
            if (!monate) {
                return java.time.LocalDate.ofEpochDay(Math.round(x));
            }
            long m = (long) Math.floor(x + 1e-9);
            java.time.YearMonth monat = java.time.YearMonth.of((int) Math.floorDiv(m, 12), (int) Math.floorMod(m, 12) + 1);
            int tag = (int) Math.round((x - m) * monat.lengthOfMonth()) + 1;
            return monat.atDay(Math.max(1, Math.min(monat.lengthOfMonth(), tag)));
        }

        /** Beschriftung eines Strichs: „14.11.“, „Nov 26“ oder bei Jahresstrichen „2027“. */
        String strich(double x) {
            if (!monate) {
                return java.time.format.DateTimeFormatter.ofPattern("dd.MM.").format(tag(x));
            }
            java.time.LocalDate t = tag(x);
            return bereich.schritt() >= 12 ? String.valueOf(t.getYear())
                    : java.time.format.DateTimeFormatter.ofPattern("MMM yy", de.studienplaner.service.Sprache.locale()).format(t).replace(".", "");
        }
    }

    static final int TAGE_HOECHSTENS = 62;

    static Zeitachse zeitachse(java.time.LocalDate von, java.time.LocalDate bis) {
        if (bis.toEpochDay() - von.toEpochDay() <= TAGE_HOECHSTENS) {
            return new Zeitachse(false, tage(von.toEpochDay(), bis.toEpochDay()));
        }
        long erster = von.getYear() * 12L + von.getMonthValue() - 1;
        long letzter = bis.getYear() * 12L + bis.getMonthValue(); // Anfang des Monats nach dem letzten Tag
        int schritt = 12;
        for (int s : new int[] {1, 2, 3, 6, 12}) {
            if ((letzter - erster) / (double) s <= 12) {
                schritt = s;
                break;
            }
        }
        while ((letzter - erster) / (double) schritt > 12) {
            schritt += 12;
        }
        long unten = Math.floorDiv(erster, schritt) * (long) schritt;
        long oben = -Math.floorDiv(-letzter, schritt) * (long) schritt;
        return new Zeitachse(true, new Bereich(unten, oben, schritt));
    }

    /** Die Beschriftung der rechten Grenze weglassen, wenn sie zu nah am letzten regulären Strich steht (sonst kleben zwei Daten aneinander). */
    static boolean grenzeZuNah(Bereich b) {
        double rest = (b.oben() - b.unten()) % b.schritt();
        return rest > 1e-9 && rest < 0.6 * b.schritt();
    }

    /** Ein runder Abstand der Striche in Tagen, so dass höchstens etwa acht Beschriftungen entstehen. */
    static double tagSchritt(long spanneTage) {
        for (int s : new int[] {1, 2, 7, 14, 28, 61, 91, 182, 365, 730}) {
            if (spanneTage / s <= 8) {
                return s;
            }
        }
        return Math.ceil(spanneTage / 8.0 / 365) * 365;
    }

    /** 0,37 → 0,5; 3 → 5; 120 → 200 (1, 2, 2,5, 5 je Zehnerpotenz). */
    static double rund(double roh) {
        double potenz = Math.pow(10, Math.floor(Math.log10(roh)));
        for (double f : new double[] {1, 2, 2.5, 5, 10}) {
            if (f * potenz >= roh) {
                return f * potenz;
            }
        }
        return 10 * potenz;
    }
}
