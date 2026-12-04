package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.IsoFields;
import java.util.Comparator;
import java.util.List;

/**
 * Rechnen und Texte für die Wochenansicht des Lernplans (rein): Montag einer Woche, Titel "KW 46, 09.–15.11.", die Einheiten eines
 * Tages, die Minuten einer Woche und die Grenzen, bis zu denen man blättern kann.
 */
public final class LernplanWochenplan {

    private static final DateTimeFormatter TAG_MONAT = DateTimeFormatter.ofPattern("dd.MM.");
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.");

    private LernplanWochenplan() {
    }

    public static LocalDate montag(LocalDate tag) {
        return KalenderNavigation.wochenStart(tag); // P6: ein Helfer für den Wochenstart
    }

    /** "KW 46, 09.–15.11." bzw. über einen Monatswechsel "KW 49, 30.11.–06.12.". */
    public static String titel(LocalDate montag) {
        LocalDate sonntag = montag.plusDays(6);
        String von = montag.getMonth() == sonntag.getMonth() ? montag.format(TAG) : montag.format(TAG_MONAT);
        return Sprache.t("KW ", "Wk ") + montag.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) + ", " + von + "–" + sonntag.format(TAG_MONAT);
    }

    public static List<Einheit> einheitenAm(List<Einheit> einheiten, LocalDate tag) {
        return einheiten.stream().filter(e -> e.datum().equals(tag)).sorted(Comparator.comparingInt(Einheit::startMinute)).toList();
    }

    /** P6: Balken rechts: geplante und erledigte Minuten im Verhältnis zum Ziel, 0 bis 100 (ohne Ziel 0). */
    public static int prozent(ModulErgebnis m) {
        return m.zielMin() <= 0 ? 0 : (int) Math.min(100, Math.round(m.gesamtMin() * 100.0 / m.zielMin()));
    }

    /** Alle Minuten der Einheiten in der Woche ab {@code montag}. */
    public static int minutenInWoche(List<Einheit> einheiten, LocalDate montag) {
        LocalDate ende = montag.plusDays(6);
        return einheiten.stream().filter(e -> !e.datum().isBefore(montag) && !e.datum().isAfter(ende))
                .mapToInt(Einheit::dauerMinuten).sum();
    }

    /** Die erste Woche: die Woche des Planstarts (nie vor heute). */
    public static LocalDate ersteWoche(LocalDate planStart, LocalDate heute) {
        return montag(planStart.isBefore(heute) ? heute : planStart);
    }

    /** Die letzte Woche, in die man blättern kann: die mit der letzten Einheit oder Prüfung (mindestens die erste). */
    public static LocalDate letzteWoche(LocalDate erste, List<Einheit> einheiten, List<ModulErgebnis> module) {
        LocalDate letzter = erste;
        for (Einheit e : einheiten) {
            letzter = e.datum().isAfter(letzter) ? e.datum() : letzter;
        }
        for (ModulErgebnis m : module) {
            if (m.pruefung() != null && m.pruefung().isAfter(letzter)) {
                letzter = m.pruefung();
            }
        }
        return montag(letzter);
    }

    /** Stunden als Zahl: ganz, sonst mit einer Nachkommastelle ("12", "1,5"). */
    public static String stundenZahl(long minuten) {
        double stunden = minuten / 60.0;
        return stunden == Math.rint(stunden) ? String.valueOf((long) stunden) : String.format(java.util.Locale.GERMAN, "%.1f", stunden);
    }

    /** "12 h", "1,5 h" */
    public static String stundenText(int minuten) {
        return stundenZahl(minuten) + " h";
    }

    /** Raster beim Ziehen einer Einheit: 15 Minuten. */
    public static final int ZIEH_SCHRITT = 15;

    /**
     * Der Beginn (Minuten seit Mitternacht) einer gezogenen Einheit: {@code y} ist die Mausposition im Tagesraster (0 = Mitternacht, {@code hoehe} = 24 Uhr),
     * {@code griffMinuten} der Abstand des Griffs zum Beginn des Blocks (beim Anfassen). Gerundet auf {@value #ZIEH_SCHRITT} Minuten und so begrenzt,
     * dass die Einheit am selben Tag endet.
     */
    public static int zielStart(double y, double hoehe, int griffMinuten, int dauerMinuten) {
        double minute = hoehe <= 0 ? 0 : y / hoehe * 24 * 60 - griffMinuten;
        int gerundet = (int) Math.round(minute / ZIEH_SCHRITT) * ZIEH_SCHRITT;
        int letzter = Math.max(0, 24 * 60 - 1 - dauerMinuten) / ZIEH_SCHRITT * ZIEH_SCHRITT;
        return Math.max(0, Math.min(gerundet, letzter));
    }

    /** Eine Zeile der Liste „Material“ im Wochenplan: das Stück und seine Einheit (null = kein Platz). */
    public record MaterialZeile(MaterialPlatzierung.Stueck stueck, LernplanAnalyse.Einheit einheit) { }

    /**
     * Die Liste „Material“ (Lauf Regeln-Anzeigen): alle Stücke chronologisch nach ihrer Freigabe (dann Abgabe und Titel), ein Stück ohne Platz steht an seiner Stelle,
     * nicht unten.
     */
    public static java.util.List<MaterialZeile> materialZeilen(java.util.Map<LernplanAnalyse.Einheit, MaterialPlatzierung.Stueck> stuecke,
                                                                java.util.List<MaterialPlatzierung.Stueck> ohnePlatz) {
        java.util.List<MaterialZeile> zeilen = new java.util.ArrayList<>();
        stuecke.forEach((einheit, stueck) -> zeilen.add(new MaterialZeile(stueck, einheit)));
        ohnePlatz.forEach(stueck -> zeilen.add(new MaterialZeile(stueck, null)));
        zeilen.sort(java.util.Comparator.comparing((MaterialZeile z) -> z.stueck().freigabe()).thenComparing(z -> z.stueck().faellig())
                .thenComparing(z -> z.stueck().titel(), java.util.Comparator.comparingInt(String::length).thenComparing(java.util.Comparator.naturalOrder())));
        return zeilen;
    }
}
