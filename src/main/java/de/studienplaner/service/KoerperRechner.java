package de.studienplaner.service;

import java.util.Optional;

/**
 * Körperzusammensetzung und Energiebedarf mit mehr als dem BMI (rein, ohne JavaFX und Spring). Keine medizinische Beratung.
 * <ul>
 * <li>Körperfett: eingegeben (z. B. Waage, Caliper) oder nach der US-Navy-Formel aus Bauch, Hals (Frauen: Hüfte) und Größe.</li>
 * <li>Fettfreie Masse und FFMI (Muskelmasse je Größe, normiert auf 1,80 m): zeigt, ob ein hoher BMI von Muskeln kommt.</li>
 * <li>Grundumsatz nach Katch-McArdle (370 + 21,6 × fettfreie Masse), wenn das Körperfett bekannt ist; sonst Mifflin-St Jeor.</li>
 * <li>Gesamtumsatz aus Bausteinen statt eines groben Faktors: Alltag (Beruf) als Faktor auf den Grundumsatz (enthält die Verdauung),
 * dazu Schritte über 3000 am Tag, Kraft- und Ausdauertraining je Woche (MET-Werte).</li>
 * </ul>
 */
public final class KoerperRechner {

    /** Der Alltag ohne Training: Faktor auf den Grundumsatz (enthält die Energie für Verdauung, etwa 10 %). */
    public enum Alltag {
        SITZEND(1.2, Sprache.t("Sitzend (Büro, Lernen)", "Sitting (office, studying)")),
        GEMISCHT(1.3, Sprache.t("Gemischt (sitzen und gehen)", "Mixed (sitting and walking)")),
        STEHEND(1.4, Sprache.t("Viel stehen und gehen", "Lots of standing and walking")),
        KOERPERLICH(1.55, Sprache.t("Körperlich schwer (Bau, Pflege, Lager)", "Physically heavy (construction, care, warehouse)"));

        private final double faktor;
        private final String text;

        Alltag(double faktor, String text) {
            this.faktor = faktor;
            this.text = text;
        }

        public double faktor() {
            return faktor;
        }

        public String text() {
            return text;
        }
    }

    /** Schritte, die im Alltags-Faktor schon stecken (Wohnung, Wege). */
    public static final int SCHRITTE_GRUND = 3000;
    /** Energie je Schritt und kg Körpergewicht (etwa 0,04 kcal je Schritt bei 80 kg). */
    public static final double KCAL_JE_SCHRITT_UND_KG = 0.0005;
    /** MET-Werte: Krafttraining (mittlere Intensität mit Pausen) und Ausdauer (Laufen, Rad, zügig). */
    public static final double MET_KRAFT = 5.0;
    public static final double MET_CARDIO = 8.0;

    /** Die Angaben; null = unbekannt. */
    public record Angaben(double kg, double groesseCm, int alter, LebenRechnung.Geschlecht geschlecht, Double koerperfettProzent,
                          Double bauchCm, Double halsCm, Double huefteCm) { }

    /** Die Bewegung je Woche bzw. Tag (aus den Daten vorgeschlagen, vom Nutzer änderbar). */
    public record Bewegung(Alltag alltag, int schritteJeTag, int kraftMinutenJeWoche, int cardioMinutenJeWoche) { }

    /** Das Ergebnis; Werte, die nicht berechenbar sind, sind null. */
    public record Ergebnis(double bmi, Double koerperfett, String koerperfettQuelle, Double fettfrei, Double ffmi, String einstufung,
                           String bmiHinweis, int grundumsatz, String grundumsatzFormel, int alltag, int schritte, int training, int gesamt) { }

    private KoerperRechner() {
    }

    /** Körperfett in Prozent nach der US-Navy-Formel (Maßband); leer, wenn Maße fehlen oder unmöglich sind. */
    public static Optional<Double> navy(LebenRechnung.Geschlecht g, double groesseCm, Double bauchCm, Double halsCm, Double huefteCm) {
        if (bauchCm == null || halsCm == null || groesseCm <= 0) {
            return Optional.empty();
        }
        double h = groesseCm / 2.54;
        double bauch = bauchCm / 2.54;
        double hals = halsCm / 2.54;
        double kf;
        if (g == LebenRechnung.Geschlecht.WEIBLICH) {
            if (huefteCm == null || bauch + huefteCm / 2.54 - hals <= 0) {
                return Optional.empty();
            }
            kf = 163.205 * Math.log10(bauch + huefteCm / 2.54 - hals) - 97.684 * Math.log10(h) - 78.387;
        } else {
            if (bauch - hals <= 0) {
                return Optional.empty();
            }
            kf = 86.010 * Math.log10(bauch - hals) - 70.041 * Math.log10(h) + 36.76;
        }
        return kf < 2 || kf > 60 ? Optional.empty() : Optional.of(LebenRechnung.runden(kf, 1));
    }

    /** Einstufung nach Körperfett (übliche Bereiche des American Council on Exercise). */
    public static String einstufungKoerperfett(double kf, LebenRechnung.Geschlecht g) {
        boolean frau = g == LebenRechnung.Geschlecht.WEIBLICH;
        if (kf < (frau ? 14 : 6)) {
            return Sprache.t("Sehr niedrig (Wettkampf)", "Very low (competition)");
        }
        if (kf < (frau ? 21 : 14)) {
            return Sprache.t("Athletisch", "Athletic");
        }
        if (kf < (frau ? 25 : 18)) {
            return Sprache.t("Fit", "Fit");
        }
        if (kf < (frau ? 32 : 25)) {
            return Sprache.t("Durchschnitt", "Average");
        }
        return Sprache.t("Erhöht", "Elevated");
    }

    /** Fettfreie Masse in kg. */
    public static double fettfrei(double kg, double koerperfett) {
        return LebenRechnung.runden(kg * (1 - koerperfett / 100.0), 1);
    }

    /** FFMI, normiert auf 1,80 m: fettfreie Masse ÷ m² + 6,1 × (1,8 − m). Ab etwa 20 (Männer) bzw. 17 (Frauen) überdurchschnittlich muskulös. */
    public static double ffmi(double fettfrei, double groesseCm) {
        double m = groesseCm / 100.0;
        return LebenRechnung.runden(fettfrei / (m * m) + 6.1 * (1.8 - m), 1);
    }

    /** kcal je Minute für einen MET-Wert: MET × 3,5 × kg ÷ 200. */
    static double kcalJeMinute(double met, double kg) {
        return met * 3.5 * kg / 200.0;
    }

    public static Ergebnis rechnen(Angaben a, Bewegung b) {
        double bmi = LebenRechnung.bmi(a.kg(), a.groesseCm());
        Double kf = a.koerperfettProzent();
        String quelle = kf != null ? Sprache.t("eingegeben", "entered") : null;
        if (kf == null) {
            Optional<Double> navy = navy(a.geschlecht(), a.groesseCm(), a.bauchCm(), a.halsCm(), a.huefteCm());
            if (navy.isPresent()) {
                kf = navy.get();
                quelle = Sprache.t("aus Maßband (US-Navy)", "from tape measure (US Navy)");
            }
        }
        Double fettfrei = kf == null ? null : fettfrei(a.kg(), kf);
        Double ffmi = fettfrei == null ? null : ffmi(fettfrei, a.groesseCm());
        String einstufung;
        String bmiHinweis;
        if (kf != null) {
            einstufung = einstufungKoerperfett(kf, a.geschlecht());
            bmiHinweis = bmi >= 25 && ffmi != null && ffmi >= (a.geschlecht() == LebenRechnung.Geschlecht.WEIBLICH ? 17 : 20)
                    ? Sprache.t("Der BMI ist hoch, weil du viel Muskelmasse hast; er trennt Muskeln nicht von Fett. Maßgeblich ist hier das Körperfett.",
                            "The BMI is high because you have a lot of muscle mass; it does not separate muscle from fat. Body fat is what counts here.")
                    : Sprache.t("Der BMI trennt Muskeln nicht von Fett; das Körperfett sagt mehr.",
                            "The BMI does not separate muscle from fat; body fat says more.");
        } else {
            einstufung = LebenRechnung.whoEinstufung(bmi) + Sprache.t(" (nur BMI)", " (BMI only)");
            bmiHinweis = Sprache.t("Der BMI trennt Muskeln nicht von Fett. Miss Bauch und Hals (Frauen auch Hüfte), dann rechnet die App mit dem Körperfett.",
                    "The BMI does not separate muscle from fat. Measure waist and neck (women also hips), then the app calculates with body fat.");
        }
        int grund;
        String formel;
        if (fettfrei != null) {
            grund = (int) Math.round(370 + 21.6 * fettfrei);
            formel = Sprache.t("Katch-McArdle (mit fettfreier Masse)", "Katch-McArdle (with lean body mass)");
        } else {
            grund = LebenRechnung.grundumsatz(a.kg(), a.groesseCm(), a.alter(), a.geschlecht());
            formel = Sprache.t("Mifflin-St Jeor (ohne Körperfett)", "Mifflin-St Jeor (without body fat)");
        }
        int alltag = (int) Math.round(grund * b.alltag().faktor()) - grund;
        int schritte = (int) Math.round(Math.max(0, b.schritteJeTag() - SCHRITTE_GRUND) * KCAL_JE_SCHRITT_UND_KG * a.kg());
        int training = (int) Math.round((b.kraftMinutenJeWoche() * kcalJeMinute(MET_KRAFT, a.kg())
                + b.cardioMinutenJeWoche() * kcalJeMinute(MET_CARDIO, a.kg())) / 7.0);
        return new Ergebnis(bmi, kf, quelle, fettfrei, ffmi, einstufung, bmiHinweis, grund, formel, alltag, schritte, training,
                grund + alltag + schritte + training);
    }

    /** Vorschlag der Bewegung aus den Daten der letzten 28 Tage: Kraft-Tage × 60 Minuten, Lauf-Minuten, Schritte im Schnitt. */
    public static Bewegung vorschlag(Alltag alltag, java.util.List<LebenRechnung.Satz> saetze, java.util.List<LaufRechnung.Lauf> laeufe,
                                     java.util.List<Schritte.Tag> schritte, java.time.LocalDate heute) {
        java.time.LocalDate ab = heute.minusDays(28);
        long krafttage = saetze.stream().map(LebenRechnung.Satz::datum).filter(d -> d.isAfter(ab) && !d.isAfter(heute)).distinct().count();
        int laufSekunden = laeufe.stream().filter(l -> l.datum().isAfter(ab) && !l.datum().isAfter(heute)).mapToInt(LaufRechnung.Lauf::sekunden).sum();
        return new Bewegung(alltag, Schritte.schnitt(schritte, heute, 14), (int) Math.round(krafttage * 60 / 4.0),
                (int) Math.round(laufSekunden / 60.0 / 4.0));
    }
}
