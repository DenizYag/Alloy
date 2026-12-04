package de.studienplaner.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Depot-Export als CSV (rein, ohne JavaFX und Spring), zum Beispiel der „Transaktionsexport“ von Trade Republic (Profil › Kontoauszüge ›
 * Transaktionsexport) oder ein ähnlicher Export anderer Broker. Die genauen Spalten sind nicht festgelegt, deshalb wird erkannt statt erwartet:
 * <ul>
 *   <li>Datum: Spalte „date“/„datum“, sonst die erste Spalte, in der ein Datum (JJJJ-MM-TT oder TT.MM.JJJJ) steht.</li>
 *   <li>Betrag: Spalte „amount“/„betrag“/„total“ (nicht „original_amount“, das ist die Fremdwährung).</li>
 *   <li>Art: aus dem Text der ganzen Zeile (BUY/KAUF/SAVINGS/SPARPLAN = Kauf, SELL/VERKAUF = Verkauf, DIVIDEND/INTEREST/ZINS = Ertrag);
 *       stornierte Zeilen (CANCEL) zählen nicht. Kartenzahlungen und Überweisungen sind keine Anlage und fallen weg.</li>
 * </ul>
 * Ergebnis ist kein Depotwert (Kurse fehlen im Export), sondern was eingezahlt wurde und wie viel im Schnitt je Monat gekauft wird: Daraus wird
 * ein Sparplan. Der Dateiinhalt wird nie gespeichert.
 */
public final class DepotImport {

    /**
     * @param netto        Käufe minus Verkäufe (in Euro, nicht negativ)
     * @param jeMonat      Schnitt der Käufe je Monat über die letzten bis zu sechs Monate mit Käufen
     * @param ertraege     Dividenden und Zinsen zusammen
     * @param kaeufe       Zahl der erkannten Käufe
     */
    public record Ergebnis(double netto, double jeMonat, double ertraege, int kaeufe, LocalDate von, LocalDate bis, int uebersprungen) { }

    private static final Pattern ISO = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}");
    /** Ein Kauf: BUY, KAUF als ganzes Wort (nicht „Einkauf“ einer Kartenzahlung), Sparplan, TRADING (Kategorie einer Order). */
    private static final Pattern KAUF = Pattern.compile("\\bBUY\\b|\\bKAUF\\b|SAVINGS|SPARPLAN|\\bTRADING\\b");
    private static final Pattern DEUTSCH = Pattern.compile("^\\d{1,2}\\.\\d{1,2}\\.\\d{4}");

    private DepotImport() {
    }

    /** @throws IllegalArgumentException wenn Datum oder Betrag nicht zu finden sind oder kein Kauf darin steht */
    public static Ergebnis lesen(String text) {
        List<String> zeilen = LaufImport.csvZeilen(text == null ? "" : text.startsWith("﻿") ? text.substring(1) : text);
        if (zeilen.size() < 2) {
            throw new IllegalArgumentException(Sprache.t("Die Datei ist leer.", "The file is empty."));
        }
        char trenner = KontoauszugLeser.trenner(zeilen.get(0));
        List<String> kopf = KontoauszugLeser.felder(zeilen.get(0), trenner).stream().map(k -> k.strip().toLowerCase(Locale.ROOT)).toList();
        List<List<String>> daten = new ArrayList<>();
        for (int i = 1; i < zeilen.size(); i++) {
            daten.add(KontoauszugLeser.felder(zeilen.get(i), trenner));
        }
        int betrag = spalte(kopf, "amount", "betrag", "total", "wert", "value", "cash_amount");
        int datum = spalte(kopf, "date", "datum", "buchungstag", "valuta");
        if (datum < 0) {
            datum = datumsSpalte(daten);
        }
        if (datum < 0 || betrag < 0) {
            throw new IllegalArgumentException(Sprache.t("In der Datei fehlen Spalten für Datum und Betrag. Ist das der Transaktionsexport deines Depots?",
                    "The file is missing columns for date and amount. Is this the transaction export of your brokerage account?"));
        }
        double kauf = 0;
        double verkauf = 0;
        double ertrag = 0;
        int kaeufe = 0;
        int uebersprungen = 0;
        LocalDate von = null;
        LocalDate bis = null;
        Map<YearMonth, Double> jeMonat = new TreeMap<>();
        for (List<String> z : daten) {
            String alles = String.join(" ", z).toUpperCase(Locale.ROOT);
            LocalDate tag = KontoauszugLeser.datum(feld(z, datum).length() >= 10 ? feld(z, datum).substring(0, 10) : feld(z, datum));
            Double wert = zahl(feld(z, betrag));
            if (tag == null || wert == null || alles.contains("CANCEL") || alles.contains("STORNO")) {
                uebersprungen++;
                continue;
            }
            von = von == null || tag.isBefore(von) ? tag : von;
            bis = bis == null || tag.isAfter(bis) ? tag : bis;
            if (alles.contains("DIVIDEND") || alles.contains("INTEREST") || alles.contains("ZINS") || alles.contains("AUSSCHÜTTUNG")) {
                ertrag += Math.abs(wert);
            } else if (alles.contains("SELL") || alles.contains("VERKAUF")) {
                verkauf += Math.abs(wert);
            } else if (KAUF.matcher(alles).find()) {
                kauf += Math.abs(wert);
                kaeufe++;
                jeMonat.merge(YearMonth.from(tag), Math.abs(wert), Double::sum);
            }
        }
        if (kaeufe == 0) {
            throw new IllegalArgumentException(Sprache.t("In der Datei steht kein Kauf (Sparplan oder Order).", "The file contains no purchase (savings plan or order)."));
        }
        List<Double> monate = new ArrayList<>(jeMonat.values());
        double schnitt = monate.subList(Math.max(0, monate.size() - 6), monate.size()).stream().mapToDouble(Double::doubleValue).average().orElse(0);
        return new Ergebnis(LebenRechnung.runden(Math.max(0, kauf - verkauf), 2), LebenRechnung.runden(schnitt, 2), LebenRechnung.runden(ertrag, 2),
                kaeufe, von, bis, uebersprungen);
    }

    private static int spalte(List<String> kopf, String... namen) {
        for (String n : namen) {
            int i = kopf.indexOf(n);
            if (i >= 0) {
                return i;
            }
        }
        return -1;
    }

    /** Die erste Spalte, in der in den ersten Zeilen ein Datum ohne Uhrzeit steht (JJJJ-MM-TT oder TT.MM.JJJJ). */
    private static int datumsSpalte(List<List<String>> daten) {
        for (List<String> z : daten.subList(0, Math.min(5, daten.size()))) {
            for (int i = 0; i < z.size(); i++) {
                String f = z.get(i).strip();
                if ((ISO.matcher(f).find() && f.length() == 10) || DEUTSCH.matcher(f).find()) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static String feld(List<String> z, int i) {
        return i >= 0 && i < z.size() ? z.get(i).strip() : "";
    }

    /** „-53.06“ (Punkt, Export) oder „-53,06“/„1.234,50“ (deutsch). */
    static Double zahl(String t) {
        if (t == null || t.isBlank()) {
            return null;
        }
        String s = t.replace("€", "").replace("EUR", "").strip();
        if (s.contains(",") && s.lastIndexOf(',') > s.lastIndexOf('.')) {
            s = s.replace(".", "").replace(',', '.');
        } else {
            s = s.replace(",", "");
        }
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException keineZahl) {
            return null;
        }
    }
}
