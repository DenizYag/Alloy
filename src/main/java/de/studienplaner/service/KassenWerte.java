package de.studienplaner.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Runde 10 (4.7): die gängigen gesetzlichen Krankenkassen mit ihrem Zusatzbeitrag je Jahr (rein, ohne JavaFX und Spring), aufgebaut wie
 * {@link SteuerWerte}. Fehlt ein Jahr, gilt das letzte bekannte mit Hinweis.
 *
 * <p>Quellen (Recherche 21.11.2026): Zusatzbeiträge 2026 je Kasse: krankenkasseninfo.de/krankenkassen/zusatzbeitrag (Stand 11/2026,
 * Drittquelle, abzugleichen mit der Liste des GKV-Spitzenverbands). Durchschnittlicher Zusatzbeitrag 2026 und 2027: 2,9 % (BMG,
 * Pressemitteilung 30.10.2026). Die Kassen beschließen ihre Sätze für 2027 erst im Dezember 2026; bis dahin gelten die von 2026.
 */
public final class KassenWerte {

    /** Zusatzbeitrag in Prozent je Kasse (2026). */
    private static final Map<String, Double> K2026 = new LinkedHashMap<>();

    static {
        K2026.put("Techniker Krankenkasse (TK)", 2.69);
        K2026.put("BARMER", 3.29);
        K2026.put("DAK-Gesundheit", 3.20);
        K2026.put("AOK Bayern", 2.69);
        K2026.put("AOK Baden-Württemberg", 2.99);
        K2026.put("AOK Niedersachsen", 2.98);
        K2026.put("AOK Nordost", 3.50);
        K2026.put("AOK NordWest", 2.99);
        K2026.put("AOK PLUS", 3.10);
        K2026.put("AOK Hessen", 2.98);
        K2026.put("AOK Rheinland/Hamburg", 3.29);
        K2026.put("AOK Rheinland-Pfalz/Saarland", 2.47);
        K2026.put("AOK Bremen/Bremerhaven", 3.29);
        K2026.put("AOK Sachsen-Anhalt", 2.89);
        K2026.put("IKK classic", 3.85);
        K2026.put("IKK - Die Innovationskasse", 4.30);
        K2026.put("KKH Kaufmännische Krankenkasse", 3.78);
        K2026.put("hkk Krankenkasse", 2.59);
        K2026.put("HEK - Hanseatische Krankenkasse", 2.89);
        K2026.put("KNAPPSCHAFT", 4.30);
        K2026.put("SBK Siemens-Betriebskrankenkasse", 3.80);
        K2026.put("BKK firmus", 2.18);
        K2026.put("Audi BKK", 2.60);
        K2026.put("Mobil Krankenkasse", 3.89);
        K2026.put("BIG direkt gesund", 3.69);
        K2026.put("Debeka BKK", 3.25);
        K2026.put("pronova BKK", 3.70);
        K2026.put("VIACTIV Krankenkasse", 4.19);
        K2026.put("Bosch BKK", 3.18);
        K2026.put("BKK24", 4.39);
    }

    /** Durchschnittlicher Zusatzbeitrag je Jahr (BMG). */
    private static final Map<Integer, Double> DURCHSCHNITT = Map.of(2026, 2.9, 2027, 2.9);

    private KassenWerte() {
    }

    /** Das Jahr, dessen Liste gilt (bekannt ist nur 2026). */
    private static int listenJahr(int jahr) {
        return 2026;
    }

    /** Die Namen der Kassen in fester Reihenfolge. */
    public static List<String> namen(int jahr) {
        return List.copyOf(K2026.keySet());
    }

    /** Der Zusatzbeitrag einer Kasse (Name wie in {@link #namen}); leer, wenn die Kasse nicht in der Liste steht. */
    public static Optional<Double> zusatzbeitrag(String kasse, int jahr) {
        return kasse == null ? Optional.empty() : Optional.ofNullable(K2026.get(kasse.strip()));
    }

    /** Der durchschnittliche Zusatzbeitrag (Vorschlag für Kassen, die nicht in der Liste stehen). */
    public static double durchschnitt(int jahr) {
        return DURCHSCHNITT.getOrDefault(jahr, DURCHSCHNITT.get(2027));
    }

    /** Der sichtbare Hinweis, wenn die Liste eines Jahres fehlt; leer, wenn es sie gibt. */
    public static Optional<String> fehlendText(int jahr) {
        int liste = listenJahr(jahr);
        return liste == jahr ? Optional.empty() : Optional.of(Sprache.t("Zusatzbeiträge für " + jahr + " fehlen, gezeigt werden die von " + liste + ".",
                "Additional contributions for " + jahr + " are missing; the ones for " + liste + " are shown."));
    }
}
