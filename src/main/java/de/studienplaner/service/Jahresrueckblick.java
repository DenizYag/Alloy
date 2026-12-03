package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/**
 * „Dein Jahr“: die Bilanz eines Kalenderjahrs (rein, ohne Datenbank und Uhr). Punkte und Ø Note kommen aus {@link SemesterRueckblick}
 * (also {@link Notenrechnung}), die Finanzen aus {@link LebenRechnung#monat} (Umbuchung und Sparen zählen nie, {@link FinanzKategorien#zaehlt}),
 * die Erfolge aus den schon ausgewerteten Abzeichen.
 *
 * @param lp          bestandene Punkte der Prüfungen mit Datum im Jahr
 * @param schnitt     Ø Note dieser Module; null ohne benotetes Modul
 * @param ersparnis   Einnahmen minus Ausgaben der gezählten Buchungen (kann negativ sein)
 * @param erfolge     Titel der Erfolge, die im Jahr zum ersten Mal erreicht wurden
 */
public record Jahresrueckblick(int jahr, int lp, int bestandene, BigDecimal schnitt, int lernMinuten, int arbeitMinuten,
                               BigDecimal einnahmen, BigDecimal ausgaben, BigDecimal ersparnis, List<String> erfolge,
                               List<Erfolge.Abzeichen> abzeichen, int lernTage, Monatsbest lernMonat, Monatsbest arbeitMonat) {

    /** Ohne die Höhepunkte (Achievements ohne Stufen, keine Lerntage, keine Monate). */
    public Jahresrueckblick(int jahr, int lp, int bestandene, BigDecimal schnitt, int lernMinuten, int arbeitMinuten,
                            BigDecimal einnahmen, BigDecimal ausgaben, BigDecimal ersparnis, List<String> erfolge) {
        this(jahr, lp, bestandene, schnitt, lernMinuten, arbeitMinuten, einnahmen, ausgaben, ersparnis, erfolge, List.of(), 0, null, null);
    }

    /** Der stärkste Monat einer Größe (Minuten); null, wenn es keinen gab. */
    public record Monatsbest(YearMonth monat, int minuten) {
    }

    /** Der Monat mit den meisten Minuten (bei Gleichstand der frühere); null ohne positive Minuten. */
    static Monatsbest bester(Map<YearMonth, Integer> minutenJeMonat) {
        return minutenJeMonat.entrySet().stream().filter(e -> e.getValue() > 0)
                .min(Map.Entry.<YearMonth, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .map(e -> new Monatsbest(e.getKey(), e.getValue())).orElse(null);
    }

    public static Jahresrueckblick von(int jahr, YearMonth bisMonat, List<SemesterRueckblick.Ergebnis> versuche, int lernMinuten,
                                       int arbeitMinuten, List<LebenRechnung.Buchung> buchungen, List<Erfolge.Abzeichen> abzeichen) {
        return von(jahr, bisMonat, versuche, lernMinuten, arbeitMinuten, buchungen, abzeichen, 0, Map.of(), Map.of());
    }


    /**
     * @param versuche  die Versuche mit Prüfungsdatum im Jahr (der Aufrufer filtert)
     * @param bisMonat  letzter Monat, der zählt (im laufenden Jahr der aktuelle, sonst Dezember)
     */
    public static Jahresrueckblick von(int jahr, YearMonth bisMonat, List<SemesterRueckblick.Ergebnis> versuche, int lernMinuten,
                                       int arbeitMinuten, List<LebenRechnung.Buchung> buchungen, List<Erfolge.Abzeichen> abzeichen,
                                       int lernTage, Map<YearMonth, Integer> lernJeMonat, Map<YearMonth, Integer> arbeitJeMonat) {
        SemesterRueckblick module = SemesterRueckblick.von(0, versuche, 0);
        BigDecimal ein = BigDecimal.ZERO;
        BigDecimal aus = BigDecimal.ZERO;
        for (int m = 1; m <= bisMonat.getMonthValue(); m++) {
            LebenRechnung.Monat monat = LebenRechnung.monat(buchungen, YearMonth.of(jahr, m));
            ein = ein.add(monat.einnahmen());
            aus = aus.add(monat.ausgaben());
        }
        List<Erfolge.Abzeichen> imJahr = abzeichen.stream()
                .filter(a -> a.erreicht() && a.datum() != null && a.datum().getYear() == jahr).toList();
        List<String> titel = imJahr.stream().map(Erfolge.Abzeichen::titel).toList();
        return new Jahresrueckblick(jahr, module.lp(), module.bestandene(), module.schnitt(), Math.max(0, lernMinuten), Math.max(0, arbeitMinuten),
                ein, aus, ein.subtract(aus), titel,
                imJahr, Math.max(0, lernTage), bester(lernJeMonat), bester(arbeitJeMonat));
    }
}
