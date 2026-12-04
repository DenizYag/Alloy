package de.studienplaner.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Runde 9: Netto aus Brutto, eine Schätzung (rein, ohne JavaFX und Spring). Sätze und Grenzen nur aus {@link SteuerWerte}; die Person aus
 * {@link Stammdaten}. Lieber einfach und ehrlich als falsch genau:
 * <ul>
 *   <li>Minijob: Brutto = Netto, außer dem Rentenbeitrag (18,6 % minus 15 % des Arbeitgebers = 3,6 %), wenn keine Befreiung vorliegt.
 *   Die Lohnsteuer zahlt meist der Arbeitgeber pauschal.</li>
 *   <li>Werkstudent: nur Rentenversicherung (halber Satz) und Lohnsteuer.</li>
 *   <li>Teilzeit/Vollzeit: bis zur Minijob-Grenze wie ein Minijob, im Übergangsbereich (bis 2.000 € im Monat) ein kleinerer Arbeitnehmeranteil
 *   aus 2.000 ÷ (2.000 − G) × (Entgelt − G), darüber die vollen Arbeitnehmeranteile (bis zu den Beitragsbemessungsgrenzen).</li>
 *   <li>Lohnsteuer: Einkommensteuer auf Brutto minus Arbeitnehmer-Pauschbetrag, Sonderausgaben-Pauschbetrag und Vorsorgepauschale
 *   ({@link #vorsorgepauschale}). Steuerklasse I und IV so; II mit Entlastungsbetrag; III (Splitting), V und VI (ohne Grundfreibetrag) nur grob.</li>
 * </ul>
 */
public final class NettoRechnung {

    /** Bis zu diesem Monatsentgelt reicht der Übergangsbereich (Midijob). */
    public static final double UEBERGANG_ENDE = 2_000;

    /** Ein Jahr: Brutto, die Abzüge, Netto; {@code grob} = Steuerklasse III, V oder VI oder private Versicherung (nur grob geschätzt). */
    public record Netto(int jahr, double brutto, double rv, double kv, double pv, double av, double lohnsteuer, double soli, double kirche, double netto,
                        boolean grob, List<String> hinweise) {
        public double sozial() {
            return rund(rv + kv + pv + av);
        }

        public double steuern() {
            return rund(lohnsteuer + soli + kirche);
        }
    }

    private NettoRechnung() {
    }

    /**
     * Runde 10: die EINE Regel für „Minijob“ (Netto und Steuern): als Minijob angegeben oder im Monat höchstens die Minijob-Grenze
     * (auch als Werkstudent oder in Teilzeit). Das Monatsbrutto ist das Jahresbrutto ÷ die Monate mit Beschäftigung (P1; unbekannt: 12).
     */
    public static boolean istMinijob(Stammdaten s, double bruttoJahr, int monate, int jahr) {
        double monat = monatsBrutto(bruttoJahr, monate);
        return s.beschaeftigung() == Stammdaten.Beschaeftigung.MINIJOB
                || s.beschaeftigung() != Stammdaten.Beschaeftigung.KEINE && monat > 0 && monat <= SteuerWerte.fuer(jahr).minijobGrenze();
    }

    private static double monatsBrutto(double bruttoJahr, int monate) {
        return Math.max(0, bruttoJahr) / monate(monate);
    }

    // 1 bis 12 Monate; außerhalb (etwa 0 ohne Beschäftigung) gilt das ganze Jahr
    private static int monate(int monate) {
        return monate < 1 || monate > 12 ? 12 : monate;
    }

    /** Netto für ein Jahresbrutto (gleichmäßig über 12 Monate verteilt). */
    public static Netto jahr(double bruttoJahr, Stammdaten s, int jahr, LocalDate heute) {
        return jahr(bruttoJahr, 12, s, jahr, heute);
    }

    /** P1: Netto für ein Jahresbrutto, gleichmäßig verteilt auf die Monate mit Beschäftigung (Beiträge nur in diesen Monaten). */
    public static Netto jahr(double bruttoJahr, int monate, Stammdaten s, int jahr, LocalDate heute) {
        SteuerWerte.Werte w = SteuerWerte.fuer(jahr);
        SteuerWerte.Sozial so = SteuerWerte.sozial(jahr);
        List<String> h = new ArrayList<>();
        SteuerWerte.fehlendText(jahr).ifPresent(h::add);
        double monat = monatsBrutto(bruttoJahr, monate);
        int zahl = monate(monate);
        Stammdaten.Beschaeftigung art = s.beschaeftigung() == null ? Stammdaten.Beschaeftigung.TEILZEIT : s.beschaeftigung();
        double g = w.minijobGrenze();
        boolean minijob = istMinijob(s, bruttoJahr, monate, jahr);
        double rv = 0;
        double kv = 0;
        double pv = 0;
        double av = 0;
        boolean grob = false;
        if (art == Stammdaten.Beschaeftigung.KEINE || monat == 0) {
            return new Netto(jahr, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, h);
        }
        if (minijob) {
            if (!Boolean.FALSE.equals(s.rentenpflicht())) {
                rv = monat * (so.rv() - 15) / 100;
            }
            if (monat > g) {
                h.add(Sprache.englisch() ? "Above the Minijob limit (" + FinanzPrognose.euro(g) + " per month)."
                        : "Über der Minijob-Grenze (" + FinanzPrognose.euro(g) + " im Monat).");
            }
            h.add(Sprache.t("Minijob: Die Lohnsteuer zahlt meist der Arbeitgeber pauschal.", "Minijob: the employer usually pays income tax as a flat rate."));
            return ergebnis(jahr, bruttoJahr, rv * zahl, 0, 0, 0, 0, 0, 0, false, h);
        }
        if (art == Stammdaten.Beschaeftigung.WERKSTUDENT) {
            // Runde 10: auch für Werkstudenten gilt in der Rente der Übergangsbereich (kleinere Bemessung bis 2.000 €)
            double basis = monat <= UEBERGANG_ENDE ? UEBERGANG_ENDE / (UEBERGANG_ENDE - g) * (monat - g) : monat;
            rv = Math.min(basis, so.bbgRv()) * so.rv() / 200;
        } else {
            // Übergangsbereich: der Arbeitnehmeranteil wird aus einem kleineren Entgelt gerechnet
            double basis = monat <= UEBERGANG_ENDE ? UEBERGANG_ENDE / (UEBERGANG_ENDE - g) * (monat - g) : monat;
            double basisRv = Math.min(basis, so.bbgRv());
            double basisKv = Math.min(basis, so.bbgKv());
            rv = basisRv * so.rv() / 200;
            av = basisRv * so.av() / 200;
            boolean kinderlos = (s.kinder() == null || s.kinder() == 0) && s.alter(heute).map(a -> a >= 23).orElse(true);
            if (s.kv() == Stammdaten.Krankenversicherung.PRIVAT) {
                // shortcut: privat = Beitrag minus Zuschuss des Arbeitgebers (höchstens die Hälfte); genauer erst mit getrenntem PV-Beitrag
                kv = s.pkvBeitrag() == null ? 0 : s.pkvBeitrag() / 2;
                grob = true;
                if (s.pkvBeitrag() == null) {
                    h.add(Sprache.t("Trag den Beitrag zur privaten Versicherung in den Stammdaten ein.", "Enter the private insurance premium in your personal details."));
                }
            } else {
                double zusatz = s.zusatzbeitrag() == null ? so.zusatz() : s.zusatzbeitrag();
                kv = basisKv * (so.kv() + zusatz) / 200;
                // Runde 10: in Sachsen trägt der Arbeitnehmer 0,5 Prozentpunkte mehr (SteuerWerte.PV_SACHSEN_ZUSATZ)
                double sachsen = s.bundesland() == Stammdaten.Bundesland.SACHSEN ? so.pvSachsenZusatz() : 0;
                pv = basisKv * (so.pv() / 2 + sachsen + (kinderlos ? so.pvKinderlos() : 0)) / 100;
            }
            if (monat <= UEBERGANG_ENDE) {
                h.add(Sprache.t("Übergangsbereich (Midijob): kleinere Beiträge, volle Rente.", "Transition zone (Midijob): lower contributions, full pension."));
            }
        }
        double rvJ = rv * zahl;
        double kvJ = kv * zahl;
        double pvJ = pv * zahl;
        double avJ = av * zahl;
        // Lohnsteuer
        double vorsorge = vorsorgepauschale(rvJ, kvJ, pvJ, avJ, s, so);
        int klasse = s.steuerklasse() == null ? 1 : s.steuerklasse();
        double zvE = bruttoJahr - w.arbeitnehmerPausch() - w.sonderausgabenPausch() - vorsorge;
        double lst;
        if (klasse == 2) {
            lst = SteuerWerte.einkommensteuer(zvE - so.entlastungAlleinerziehend(), w, false);
        } else if (klasse == 3) {
            lst = SteuerWerte.einkommensteuer(zvE, w, true);
            grob = true;
        } else if (klasse == 5 || klasse == 6) {
            // shortcut: ohne Grundfreibetrag (Klasse VI auch ohne Pauschbeträge); die echte Lohnsteuertabelle ist anders gestaffelt
            double z = klasse == 6 ? bruttoJahr - vorsorge : zvE;
            lst = SteuerWerte.einkommensteuer(Math.max(0, z) + w.grundfreibetrag(), w, false);
            grob = true;
        } else {
            lst = SteuerWerte.einkommensteuer(zvE, w, false);
        }
        lst = Math.max(0, lst);
        double kirche = Boolean.TRUE.equals(s.kirchensteuer()) ? lst * SteuerWerte.kirchensteuerSatz(s.bundesland(), w) : 0;
        double soli = SteuerWerte.soli(lst, w, klasse == 3);
        if (grob) {
            h.add(Sprache.englisch() ? "Tax class " + roemisch(klasse) + " or private insurance: only a rough estimate."
                    : "Steuerklasse " + roemisch(klasse) + " oder private Versicherung: nur grob geschätzt.");
        }
        return ergebnis(jahr, bruttoJahr, rvJ, kvJ, pvJ, avJ, lst, soli, kirche, grob, h);
    }

    /**
     * Vorsorgepauschale (Lohnsteuer, Regel ab 2026): Arbeitnehmeranteil Rente, Kranken mit ermäßigtem Satz (ohne Krankengeld) und halbem
     * Zusatzbeitrag, Pflege, Arbeitslosen. Privat: der halbe Beitrag.
     */
    static double vorsorgepauschale(double rvJ, double kvJ, double pvJ, double avJ, Stammdaten s, SteuerWerte.Sozial so) {
        double kvTeil = s.kv() == Stammdaten.Krankenversicherung.PRIVAT ? kvJ : kvJ == 0 ? 0 : kvJ * (so.kvErmaessigt() + zusatz(s, so))
                / (so.kv() + zusatz(s, so));
        return rvJ + kvTeil + pvJ + avJ;
    }

    /**
     * Vorsorgeaufwand für die Steuererklärung (Sonderausgaben): Rente ganz (bis zum Höchstbetrag), Kranken ohne den Anteil für Krankengeld (4 %),
     * Pflege ganz; sonstige Vorsorge (Arbeitslosen- und weitere Versicherungen) nur, soweit Kranken und Pflege unter dem Höchstbetrag liegen.
     */
    public static double vorsorgeaufwand(Netto n, double weitereVersicherungen, SteuerWerte.Sozial so) {
        double alter = Math.min(n.rv(), so.altersvorsorgeMax());
        double basis = n.kv() * 0.96 + n.pv();
        double sonstige = Math.max(0, Math.min(n.av() + weitereVersicherungen, so.sonstigeVorsorgeMax() - basis));
        return rund(alter + basis + sonstige);
    }

    private static double zusatz(Stammdaten s, SteuerWerte.Sozial so) {
        return s.zusatzbeitrag() == null ? so.zusatz() : s.zusatzbeitrag();
    }

    private static Netto ergebnis(int jahr, double brutto, double rv, double kv, double pv, double av, double lst, double soli, double kirche, boolean grob,
                                  List<String> h) {
        double netto = brutto - rv - kv - pv - av - lst - soli - kirche;
        return new Netto(jahr, rund(brutto), rund(rv), rund(kv), rund(pv), rund(av), rund(lst), rund(soli), rund(kirche), rund(netto), grob, List.copyOf(h));
    }

    private static String roemisch(int k) {
        return switch (k) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> "VI";
        };
    }

    static double rund(double d) {
        return Math.round(d * 100) / 100.0;
    }
}
