package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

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
                               BigDecimal einnahmen, BigDecimal ausgaben, BigDecimal ersparnis, List<String> erfolge) {

    /**
     * @param versuche  die Versuche mit Prüfungsdatum im Jahr (der Aufrufer filtert)
     * @param bisMonat  letzter Monat, der zählt (im laufenden Jahr der aktuelle, sonst Dezember)
     */
    public static Jahresrueckblick von(int jahr, YearMonth bisMonat, List<SemesterRueckblick.Ergebnis> versuche, int lernMinuten,
                                       int arbeitMinuten, List<LebenRechnung.Buchung> buchungen, List<Erfolge.Abzeichen> abzeichen) {
        SemesterRueckblick module = SemesterRueckblick.von(0, versuche, 0);
        BigDecimal ein = BigDecimal.ZERO;
        BigDecimal aus = BigDecimal.ZERO;
        for (int m = 1; m <= bisMonat.getMonthValue(); m++) {
            LebenRechnung.Monat monat = LebenRechnung.monat(buchungen, YearMonth.of(jahr, m));
            ein = ein.add(monat.einnahmen());
            aus = aus.add(monat.ausgaben());
        }
        List<String> titel = abzeichen.stream()
                .filter(a -> a.erreicht() && a.datum() != null && a.datum().getYear() == jahr)
                .map(Erfolge.Abzeichen::titel).toList();
        return new Jahresrueckblick(jahr, module.lp(), module.bestandene(), module.schnitt(), Math.max(0, lernMinuten), Math.max(0, arbeitMinuten),
                ein, aus, ein.subtract(aus), titel);
    }
}
