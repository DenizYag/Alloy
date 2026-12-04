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
 *
 * <p>Runde 9 (Recherche 21.11.2026):
 * <ul>
 *   <li>Mindestlohn 12,82 € (2025), 13,90 € (2026), 14,60 € (2027, Fünfte Mindestlohnanpassungsverordnung nach dem Beschluss der
 *       Mindestlohnkommission vom 27.06.2025): bundesregierung.de, aerzteblatt.de, etl.de. Die Minijob-Grenze steht NICHT als Zahl hier: sie folgt
 *       seit Oktober 2022 aus dem Mindestlohn (Mindestlohn × 130 ÷ 3, auf volle Euro aufgerundet, § 8 Abs. 1a SGB IV) → 556, 603, 633 €.</li>
 *   <li>Sozialversicherung 2025/2026: RV 18,6 %, KV 14,6 % (ermäßigt 14,0 %), durchschnittlicher Zusatzbeitrag 2,5 % (2025) bzw. 2,9 % (2026),
 *       PV 3,6 % (Kinderlosenzuschlag 0,6 % ab 23 Jahren, trägt der Arbeitnehmer allein), AV 2,6 %; Beitragsbemessungsgrenzen KV 5.512,50 €
 *       (2025) / 5.812,50 € (2026), RV 8.050 € / 8.450 € im Monat: haufe.de, tk.de, aok.de, finanzverwaltung.nrw.de.</li>
 *   <li>2027: Zusatzbeitrag 2,9 % (BMG, 30.10.2026), RV 18,6 % (Rentenversicherungsbericht 2026; der Schätzerkreis nannte 18,8 %, nicht
 *       beschlossen), PV-Zuschlag 0,6 % (0,7 % nur vorgeschlagen). Beitragsbemessungsgrenzen 2027 noch Entwurf: die App nimmt die von 2026.</li>
 *   <li>Übergangsbereich (Midijob) bis 2.000 €; Arbeitnehmeranteil aus 2.000 ÷ (2.000 − G) × (Entgelt − G), G = Minijob-Grenze:
 *       haufe.de, aok.de, mobil-krankenkasse.de (2026: 1,431639 × Entgelt − 863,28).</li>
 *   <li>Werkstudent: nur Rentenversicherung (9,3 % Arbeitnehmeranteil); 20 Stunden je Woche in der Vorlesungszeit, mehr als 20 Stunden
 *       höchstens 26 Wochen im Zeitjahr: tk.de, aok.de, studierendenwerke.de.</li>
 *   <li>Vorsorgepauschale ab 2026 ohne Mindestvorsorgepauschale, mit Teilbetrag Arbeitslosenversicherung (BMF-Schreiben 14.08.2025): haufe.de.
 *       Die App rechnet 2025 vereinfacht genauso.</li>
 *   <li>Höchstbetrag Altersvorsorge 29.344 € (2025), 30.826 € (2026); sonstige Vorsorge (Arbeitslosen-, Haftpflicht-, Berufsunfähigkeits-
 *       versicherung) bis 1.900 € für Arbeitnehmer, wirkt nur, wenn Kranken- und Pflegeversicherung darunter liegen: steuerschroeder.de, haufe.de.</li>
 *   <li>Handy und Internet: 20 % der Rechnung, höchstens 20 € im Monat (Verwaltungspraxis R 9.1 LStR): buhl.de, finanztip.de.</li>
 *   <li>Bus und Bahn: tatsächliche Kosten, soweit sie die Entfernungspauschale übersteigen (§ 9 Abs. 2 Satz 2 EStG, Gesetzestext); per Suche
 *       nicht eigens bestätigt. Dienstreisen 0,30 €/km: nicht bestätigt, daher nicht gerechnet.</li>
 *   <li>Entlastungsbetrag Alleinerziehende 4.260 € (Steuerklasse II, § 24b EStG): nicht neu bestätigt.</li>
 * </ul>
 *
 * <p>Ein neues Jahr nachtragen: docs/REGELN-DETAIL.md, Abschnitt „Runde 9“.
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
            minijobGrenze(12.82), 12.82, 300,
            Sprache.t("Tarif: BMF Einkommensteuer-Handbuch 2025 (§ 32a EStG). Weitere Werte siehe SteuerWerte (Stand 20.11.2026).",
                    "Tariff: BMF income tax handbook 2025 (§ 32a EStG). More values: see SteuerWerte (as of 20.11.2026)."));

    private static final Werte W2026 = new Werte(2026, false,
            12_348, 17_799, 69_878, 277_825, 914.51, 173.10, 1_034.87, 11_135.63, 19_470.38,
            1_230, 0.38, 0.38, 6, 1_260, 16, 952,
            36, 6_000, 1_000,
            0.20, 4_000, 1_200,
            20_350, 0.055, 0.08, 0.09,
            minijobGrenze(13.90), 13.90, 300,
            Sprache.t("Tarif: BMF Lohnsteuer-Handbuch 2026 (§ 32a EStG); Entfernungspauschale 0,38 € ab dem 1. km (Steueränderungsgesetz 2025).",
                    "Tariff: BMF payroll tax handbook 2026 (§ 32a EStG); commuting allowance €0.38 from the 1st km (Steueränderungsgesetz 2025)."));

    /** Die Jahre mit geprüften Werten. */
    public static final List<Integer> JAHRE = List.of(2025, 2026);

    /** Runde 9: Mindestlohn je Jahr (€ je Stunde). Die Minijob-Grenze folgt daraus ({@link #minijobGrenze(double)}). */
    private static final java.util.Map<Integer, Double> MINDESTLOHN = java.util.Map.of(2025, 12.82, 2026, 13.90, 2027, 14.60);

    /**
     * Runde 9: Sozialversicherung eines Jahres. Sätze in Prozent des Bruttos (gesamt, Arbeitnehmer trägt die Hälfte, den PV-Zuschlag allein);
     * Beitragsbemessungsgrenzen je Monat; Höchstbeträge der Vorsorge je Jahr.
     */
    public record Sozial(int jahr, boolean geschaetzt, double rv, double kv, double kvErmaessigt, double zusatz, double pv, double pvKinderlos,
                         double av, double bbgKv, double bbgRv, double altersvorsorgeMax, double sonstigeVorsorgeMax, double entlastungAlleinerziehend,
                         String quelle, double pvSachsenZusatz) {

        /** Ohne Sachsen-Zuschlag (Tests und ältere Aufrufe): Sachsen 0,5 Prozentpunkte. */
        public Sozial(int jahr, boolean geschaetzt, double rv, double kv, double kvErmaessigt, double zusatz, double pv, double pvKinderlos,
                      double av, double bbgKv, double bbgRv, double altersvorsorgeMax, double sonstigeVorsorgeMax, double entlastungAlleinerziehend,
                      String quelle) {
            this(jahr, geschaetzt, rv, kv, kvErmaessigt, zusatz, pv, pvKinderlos, av, bbgKv, bbgRv, altersvorsorgeMax, sonstigeVorsorgeMax,
                    entlastungAlleinerziehend, quelle, PV_SACHSEN_ZUSATZ);
        }
    }

    /**
     * Runde 10: In Sachsen trägt der Arbeitnehmer in der Pflegeversicherung 0,5 Prozentpunkte mehr (Arbeitgeber 1,3 statt 1,8 %, wegen des
     * Buß- und Bettags). Quelle: aok.de, Beitrag zur Pflegeversicherung 2026 (Recherche 21.11.2026).
     */
    public static final double PV_SACHSEN_ZUSATZ = 0.5;

    /**
     * Runde 10: Förderung und Familie je Jahr (BAföG, Kindergeld, Familienversicherung). Quellen (Recherche 21.11.2026):
     * BAföG WS 2026/27 bis mindestens 31.03.2027 unverändert: Grundbedarf 475 €, Wohnpauschale auswärts 380 €, bei den Eltern 59 €,
     * Höchstsatz 992 € (unter 30, auswärts), Rückzahlung höchstens 10.010 € (studierenplus.de 19.10.2026, sparkasse.de; das 30. BAföGÄndG,
     * Drucksache 21/8405, ist noch nicht beschlossen). Kindergeld 259 € je Monat seit 01.01.2026, bis zum 25. Geburtstag in Ausbildung
     * (finanztip.de, § 32 Abs. 4 EStG). Familienversicherung 2026: Gesamteinkommen höchstens 565 € im Monat, bei Minijob 603 € (tk.de, barmer.de).
     */
    public record Foerderung(int jahr, boolean geschaetzt, double bafoegHoechst, double wohnenAuswaerts, double wohnenEltern,
                             double bafoegDeckel, double kindergeld, int kindergeldBisAlter, double famVersGrenze, double famVersMinijob, String quelle) { }

    private static final Foerderung F2026 = new Foerderung(2026, false, 992, 380, 59, 10_010, 259, 25, 565, 603,
            Sprache.t("BAföG WS 2026/27, Kindergeld 2026, Familienversicherung 2026 (Recherche 21.11.2026)",
                    "BAföG winter term 2026/27, child benefit 2026, family insurance 2026 (researched 21.11.2026)"));

    /** Runde 10: Förderung und Familie eines Jahres; ohne geprüfte Werte die von 2026 mit {@code geschaetzt}. */
    public static Foerderung foerderung(int jahr) {
        if (jahr == F2026.jahr()) {
            return F2026;
        }
        Foerderung f = F2026;
        return new Foerderung(jahr, true, f.bafoegHoechst(), f.wohnenAuswaerts(), f.wohnenEltern(), f.bafoegDeckel(), f.kindergeld(),
                f.kindergeldBisAlter(), f.famVersGrenze(), f.famVersMinijob(), Sprache.t("Werte von 2026. ", "Values from 2026. ") + f.quelle());
    }

    private static final Sozial S2025 = new Sozial(2025, false, 18.6, 14.6, 14.0, 2.5, 3.6, 0.6, 2.6, 5_512.50, 8_050, 29_344, 1_900, 4_260,
            Sprache.t("Sozialversicherung 2025: haufe.de, tk.de, aok.de (Recherche 21.11.2026)",
                    "Social insurance 2025: haufe.de, tk.de, aok.de (researched 21.11.2026)"));
    private static final Sozial S2026 = new Sozial(2026, false, 18.6, 14.6, 14.0, 2.9, 3.6, 0.6, 2.6, 5_812.50, 8_450, 30_826, 1_900, 4_260,
            Sprache.t("Sozialversicherung 2026: haufe.de, tk.de, aok.de, finanzverwaltung.nrw.de (Recherche 21.11.2026)",
                    "Social insurance 2026: haufe.de, tk.de, aok.de, finanzverwaltung.nrw.de (researched 21.11.2026)"));
    private static final Sozial S2027 = new Sozial(2027, false, 18.6, 14.6, 14.0, 2.9, 3.6, 0.6, 2.6, 5_812.50, 8_450, 30_826, 1_900, 4_260,
            Sprache.t("2027: Zusatzbeitrag 2,9 % (BMG 30.10.2026), RV 18,6 % (Rentenversicherungsbericht 2026); Grenzen und Höchstbeträge von 2026",
                    "2027: additional contribution 2.9 % (BMG 30.10.2026), pension 18.6 % (Rentenversicherungsbericht 2026); limits and maximum amounts from 2026"));

    /** Runde 9: die Sozialversicherung eines Jahres; ohne geprüfte Werte die des nächsten bekannten Jahres mit {@code geschaetzt}. */
    public static Sozial sozial(int jahr) {
        Sozial s = jahr <= 2025 ? S2025 : jahr == 2026 ? S2026 : S2027;
        if (s.jahr() == jahr) {
            return s;
        }
        return new Sozial(jahr, true, s.rv(), s.kv(), s.kvErmaessigt(), s.zusatz(), s.pv(), s.pvKinderlos(), s.av(), s.bbgKv(), s.bbgRv(),
                s.altersvorsorgeMax(), s.sonstigeVorsorgeMax(), s.entlastungAlleinerziehend(), Sprache.t("Werte von ", "Values from ") + s.jahr() + ". " + s.quelle(),
                s.pvSachsenZusatz());
    }

    /** Runde 9: Minijob-Grenze aus dem Mindestlohn: × 130 ÷ 3, auf volle Euro aufgerundet (§ 8 Abs. 1a SGB IV). */
    public static double minijobGrenze(double mindestlohn) {
        return java.math.BigDecimal.valueOf(mindestlohn).multiply(java.math.BigDecimal.valueOf(130))
                .divide(java.math.BigDecimal.valueOf(3), 0, java.math.RoundingMode.CEILING).doubleValue();
    }

    /** Runde 9: der sichtbare Satz im Job-Formular, wenn der Mindestlohn eines Jahres fehlt; leer, wenn er bekannt ist. */
    public static java.util.Optional<String> mindestlohnFehltText(int jahr) {
        if (MINDESTLOHN.containsKey(jahr)) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(Sprache.englisch() ? "Values for " + jahr + " are missing, calculated with " + mindestlohnJahr(jahr) + "."
                : "Werte für " + jahr + " fehlen, gerechnet mit " + mindestlohnJahr(jahr) + ".");
    }

    /** P1: das Jahr, dessen Mindestlohn gilt (das Jahr selbst oder das nächste bekannte); Satz und Wert nehmen beide dieses Jahr. */
    private static int mindestlohnJahr(int jahr) {
        return MINDESTLOHN.keySet().stream().min(java.util.Comparator.comparingInt(j -> Math.abs(j - jahr))).orElse(2026);
    }

    /** Runde 9: das Jahr, dessen Werte die App nimmt (das Jahr selbst oder das nächste bekannte). */
    public static int bekanntesJahr(int jahr) {
        return jahr < 2025 ? 2025 : Math.min(jahr, 2026);
    }

    /** Runde 9: der sichtbare Satz, wenn für ein Jahr Werte fehlen; leer, wenn sie geprüft sind. */
    public static java.util.Optional<String> fehlendText(int jahr) {
        return JAHRE.contains(jahr) ? java.util.Optional.empty()
                : java.util.Optional.of(Sprache.englisch() ? "Values for " + jahr + " are missing, calculated with " + bekanntesJahr(jahr) + "."
                        : "Werte für " + jahr + " fehlen, gerechnet mit " + bekanntesJahr(jahr) + ".");
    }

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
                w.handwerkerMax(), w.soliFreigrenze(), w.soliSatz(), w.kirchensteuer8(), w.kirchensteuer9(),
                // Runde 9: der Mindestlohn ist für mehr Jahre bekannt als der Tarif; die Minijob-Grenze folgt ihm
                minijobGrenze(MINDESTLOHN.get(mindestlohnJahr(jahr))), MINDESTLOHN.get(mindestlohnJahr(jahr)),
                w.spendenVereinfacht(), Sprache.englisch() ? "Values from " + w.jahr() + " (not verified for " + jahr + "). " + w.quelle()
                        : "Werte von " + w.jahr() + " (für " + jahr + " nicht geprüft). " + w.quelle());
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
