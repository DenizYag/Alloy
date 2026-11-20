package de.studienplaner.service;

import java.util.List;

/**
 * Runde 8: ALLE Steuerwerte (Pauschbeträge, Grenzen, Sätze, Tarif) je Steuerjahr an genau dieser einen Stelle, jeder mit Quelle (rein, ohne
 * JavaFX und Spring). Geprüft per Web-Recherche am 20.11.2026; was dabei nicht bestätigt werden konnte, steht als „nicht bestätigt“ in der
 * Quelle. Für ein anderes Jahr gelten die Werte des nächsten bekannten Jahres ({@link #fuer}, {@link Werte#geschaetzt}).
 *
 * <p>Quellen (Stand 20.11.2026):
 * <ul>
 *   <li>Tarif 2025 § 32a EStG: BMF, Amtliches Einkommensteuer-Handbuch 2025, esth.bundesfinanzministerium.de/esth/2025/…/Paragraf-32a</li>
 *   <li>Tarif 2026 § 32a EStG: BMF, Amtliches Lohnsteuer-Handbuch 2026, esth.bundesfinanzministerium.de/lsth/2026/…/Paragraf-32a; dejure.org</li>
 *   <li>Entfernungspauschale 2026 (0,38 € ab dem 1. km, Steueränderungsgesetz 2025, § 9 Abs. 1 Satz 3 Nr. 4 EStG): sbk.org, lohn-news.de;
 *       2025 noch 0,30 € bis 20 km, 0,38 € ab dem 21. km</li>
 *   <li>Minijob-Grenze 603 € / Mindestlohn 13,90 € (2026): minijob-zentrale.de, deutsche-rentenversicherung.de; 2025: 556 € / 12,82 €</li>
 *   <li>Arbeitnehmer-Pauschbetrag 1.230 €, Sparer-Pauschbetrag 1.000 €, Homeoffice 6 € je Tag bis 1.260 €: steuerschroeder.de, konto.org</li>
 *   <li>Sonderausgaben-Pauschbetrag 36 €, Erststudium bis 6.000 € (§ 10 Abs. 1 Nr. 7 EStG): finanzamt24.de, finanztip.de</li>
 *   <li>§ 35a EStG haushaltsnah 20 % bis 4.000 €, Handwerker 20 % bis 1.200 €: BMF, Lohnsteuer-Handbuch 2026 § 35a</li>
 *   <li>Soli-Freigrenze 19.950 € (2025), 20.350 € (2026): steuerzahler.de, steuerschroeder.de</li>
 *   <li>Kontoführung 16 € pauschal (Verwaltungspraxis): lohnsteuer-kompakt.de; GWG 800 € netto / 952 € brutto (§ 6 Abs. 2 EStG): finanztip.de</li>
 *   <li>Kirchensteuer 8 % (Bayern, Baden-Württemberg), sonst 9 %: finanztip.de, etl.de</li>
 *   <li>Spenden bis 300 € mit Kontoauszug (§ 50 EStDV): nicht bestätigt, nur als Hinweis genutzt</li>
 * </ul>
 */
public final class SteuerWerte {

    /** Die Werte eines Steuerjahres. Beträge in Euro, Sätze als Anteil (0,2 = 20 %). */
    public record Werte(int jahr, boolean geschaetzt,
                        // § 32a EStG: Grenzen der Zonen und Formeln
                        double grundfreibetrag, double zone2Ende, double zone3Ende, double zone4Ende,
                        double y1, double z1, double z0, double abzug42, double abzug45,
                        // Werbungskosten
                        double arbeitnehmerPausch, double entfernungBis20, double entfernungAb21, double homeofficeTag, double homeofficeMax,
                        double kontofuehrung, double gwgBrutto,
                        // Sonderausgaben und Abgeltung
                        double sonderausgabenPausch, double ausbildungMax, double sparerPausch,
                        // § 35a EStG
                        double haushaltsnahSatz, double haushaltsnahMax, double handwerkerMax,
                        // Solidaritätszuschlag, Kirchensteuer, Minijob
                        double soliFreigrenze, double soliSatz, double kirchensteuer8, double kirchensteuer9,
                        double minijobGrenze, double mindestlohn, double spendenVereinfacht,
                        String quelle) { }

    private static final Werte W2025 = new Werte(2025, false,
            12_096, 17_443, 68_480, 277_825, 932.30, 176.64, 1_015.13, 10_911.92, 19_246.67,
            1_230, 0.30, 0.38, 6, 1_260, 16, 952,
            36, 6_000, 1_000,
            0.20, 4_000, 1_200,
            19_950, 0.055, 0.08, 0.09,
            556, 12.82, 300,
            "Tarif: BMF Einkommensteuer-Handbuch 2025 (§ 32a EStG). Weitere Werte siehe SteuerWerte (Stand 20.11.2026).");

    private static final Werte W2026 = new Werte(2026, false,
            12_348, 17_799, 69_878, 277_825, 914.51, 173.10, 1_034.87, 11_135.63, 19_470.38,
            1_230, 0.38, 0.38, 6, 1_260, 16, 952,
            36, 6_000, 1_000,
            0.20, 4_000, 1_200,
            20_350, 0.055, 0.08, 0.09,
            603, 13.90, 300,
            "Tarif: BMF Lohnsteuer-Handbuch 2026 (§ 32a EStG); Entfernungspauschale 0,38 € ab dem 1. km (Steueränderungsgesetz 2025).");

    /** Die Jahre mit geprüften Werten. */
    public static final List<Integer> JAHRE = List.of(2025, 2026);

    private SteuerWerte() {
    }

    /** Die Werte eines Jahres; vor 2025 die von 2025, nach 2026 die von 2026, dann mit {@code geschaetzt} = true. */
    public static Werte fuer(int jahr) {
        Werte w = jahr <= 2025 ? W2025 : W2026;
        if (jahr == w.jahr()) {
            return w;
        }
        return new Werte(jahr, true, w.grundfreibetrag(), w.zone2Ende(), w.zone3Ende(), w.zone4Ende(), w.y1(), w.z1(), w.z0(), w.abzug42(),
                w.abzug45(), w.arbeitnehmerPausch(), w.entfernungBis20(), w.entfernungAb21(), w.homeofficeTag(), w.homeofficeMax(), w.kontofuehrung(),
                w.gwgBrutto(), w.sonderausgabenPausch(), w.ausbildungMax(), w.sparerPausch(), w.haushaltsnahSatz(), w.haushaltsnahMax(),
                w.handwerkerMax(), w.soliFreigrenze(), w.soliSatz(), w.kirchensteuer8(), w.kirchensteuer9(), w.minijobGrenze(), w.mindestlohn(),
                w.spendenVereinfacht(), "Werte von " + w.jahr() + " (für " + jahr + " nicht geprüft). " + w.quelle());
    }

    /**
     * Einkommensteuer nach § 32a EStG (Grundtarif) auf ein zu versteuerndes Einkommen, auf volle Euro abgerundet; mit {@code splitting} das
     * Doppelte der Steuer auf die Hälfte (Zusammenveranlagung).
     */
    public static double einkommensteuer(double zvE, Werte w, boolean splitting) {
        if (splitting) {
            return 2 * einkommensteuer(Math.floor(zvE / 2), w, false);
        }
        double x = Math.floor(Math.max(0, zvE));
        double st;
        if (x <= w.grundfreibetrag()) {
            st = 0;
        } else if (x <= w.zone2Ende()) {
            double y = (x - w.grundfreibetrag()) / 10_000;
            st = (w.y1() * y + 1_400) * y;
        } else if (x <= w.zone3Ende()) {
            double z = (x - w.zone2Ende()) / 10_000;
            st = (w.z1() * z + 2_397) * z + w.z0();
        } else if (x <= w.zone4Ende()) {
            st = 0.42 * x - w.abzug42();
        } else {
            st = 0.45 * x - w.abzug45();
        }
        return Math.floor(st);
    }

    /** Kirchensteuersatz des Landes (8 % in Bayern und Baden-Württemberg, sonst 9 %); ohne Land 9 %. */
    public static double kirchensteuerSatz(Stammdaten.Bundesland land, Werte w) {
        return land == Stammdaten.Bundesland.BAYERN || land == Stammdaten.Bundesland.BADEN_WUERTTEMBERG ? w.kirchensteuer8() : w.kirchensteuer9();
    }

    /** Solidaritätszuschlag: 5,5 % der Steuer, erst über der Freigrenze (die Milderungszone rechnet die App nicht genau, sie nimmt 0 bis zur Grenze). */
    public static double soli(double steuer, Werte w, boolean splitting) {
        double grenze = splitting ? 2 * w.soliFreigrenze() : w.soliFreigrenze();
        // shortcut: Milderungszone (11,9 % des Betrags über der Freigrenze) als Obergrenze; genauer erst, wenn jemand dort liegt
        return steuer <= grenze ? 0 : Math.min(steuer * w.soliSatz(), (steuer - grenze) * 0.119);
    }
}
