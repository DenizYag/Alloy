package de.studienplaner.service;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Gegessenes aus Dateien (rein): Apple Health (export.xml: Energie, Eiweiß, Kohlenhydrate, Fett je Tag; je Tag die Quelle mit der meisten Energie,
 * damit nichts doppelt zählt) und CSV-Exporte von Kalorien-Apps (z. B. MyFitnessPal): Spalten werden am Namen erkannt (Datum, Mahlzeit, Kalorien,
 * Eiweiß, Kohlenhydrate, Fett, deutsch oder englisch). Die Datei wird nur gelesen.
 */
public final class ErnaehrungImport {

    public static final String APPLE_NAME = "Apple Health";

    private ErnaehrungImport() {
    }

    /** Ein Eintrag je Tag („Apple Health“) mit den Summen der Quelle, die an dem Tag die meiste Energie hat. */
    public static List<Ernaehrung.Eintrag> appleHealth(InputStream xml) {
        return AppleHealthImport.lesen(xml, java.time.ZoneId.systemDefault()).essen();
    }

    /** CSV einer Kalorien-App: je Zeile ein Eintrag (Name = Mahlzeit, sonst „Import“); Zeilen ohne Datum oder Kalorien fallen weg. */
    public static List<Ernaehrung.Eintrag> csv(String text) {
        String[] zeilen = text == null ? new String[0] : text.split("\\R");
        for (int i = 0; i < zeilen.length; i++) {
            char trenner = KontoauszugLeser.trenner(zeilen[i]);
            List<String> kopf = KontoauszugLeser.felder(zeilen[i], trenner).stream().map(s -> s.strip().toLowerCase(Locale.GERMAN)).toList();
            int datum = spalte(kopf, "date", "datum", "tag");
            int kcal = spalte(kopf, "calories", "kalorien", "kcal", "energie", "energy");
            if (datum < 0 || kcal < 0) {
                continue;
            }
            double kj = kopf.get(kcal).contains("kj") ? 4.184 : 1; // P1: „Energie (kJ)“ sind Kilojoule, 1 kcal = 4,184 kJ
            int name = spalte(kopf, "meal", "mahlzeit", "food", "lebensmittel", "name");
            int eiweiss = spalte(kopf, "protein", "eiweiß", "eiweiss");
            int kh = spalte(kopf, "carbohydrates", "kohlenhydrate", "carbs");
            int fett = spalte(kopf, "fat", "fett");
            List<Ernaehrung.Eintrag> liste = new ArrayList<>();
            for (int j = i + 1; j < zeilen.length; j++) {
                List<String> f = KontoauszugLeser.felder(zeilen[j], trenner);
                LocalDate d = KontoauszugLeser.datum(feld(f, datum));
                Double k = zahl(feld(f, kcal));
                k = k == null ? null : k / kj;
                if (d == null || k == null || k < 0 || k > Ernaehrung.KCAL_MAX) {
                    continue;
                }
                String n = feld(f, name).isBlank() ? "Import" : feld(f, name);
                liste.add(new Ernaehrung.Eintrag(null, d, n.length() > 200 ? n.substring(0, 200) : n, (int) Math.round(k), zahl(feld(f, eiweiss)),
                        zahl(feld(f, kh)), zahl(feld(f, fett))));
            }
            return liste;
        }
        throw new IllegalArgumentException(Sprache.t("In der Datei stehen keine Spalten für Datum und Kalorien.", "The file contains no columns for date and calories."));
    }

    private static int spalte(List<String> kopf, String... namen) {
        for (String n : namen) {
            for (int i = 0; i < kopf.size(); i++) {
                if (kopf.get(i).equals(n) || kopf.get(i).startsWith(n + " ") || kopf.get(i).startsWith(n + "(")) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static String feld(List<String> f, int i) {
        return i < 0 || i >= f.size() ? "" : f.get(i).strip();
    }

    private static Double zahl(String t) {
        if (t == null || t.isBlank()) {
            return null;
        }
        String s = t.strip();
        if (s.matches("\\d{1,3}(,\\d{3})+(\\.\\d+)?")) {
            s = s.replace(",", ""); // englische Tausender: „1,050“ kcal sind 1050, nicht 1,05
        }
        java.math.BigDecimal b = KontoauszugLeser.zahl(s);
        return b == null ? null : b.doubleValue();
    }

}
