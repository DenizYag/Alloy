package de.studienplaner.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

/**
 * Die EINZIGE Stelle für Gesamtnote, Rundung, Notenstufen, Prädikat und Zielrechner (PO § 15, FSB WI).
 * Rein (ohne JavaFX, Spring und Datenbank), alles mit BigDecimal und ohne Zwischenrunden.
 * <p>
 * Gesamtnote = Σ(Note × LP × Faktor) / Σ(LP × Faktor). Die Gewichtssumme kommt immer aus den Modulen.
 */
public final class Notenrechnung {

    private Notenrechnung() {
    }

    // ---------- Notenstufen und Prädikat ----------

    /** Obergrenzen (einschließlich) der Notenstufen; darüber 5,0. Gleich lang wie STUFEN. */
    private static final BigDecimal[] OBERGRENZEN = {
            bd("1.15"), bd("1.50"), bd("1.85"), bd("2.15"), bd("2.50"),
            bd("2.85"), bd("3.15"), bd("3.50"), bd("3.85"), bd("4.00")};
    private static final BigDecimal[] STUFEN = {
            bd("1.0"), bd("1.3"), bd("1.7"), bd("2.0"), bd("2.3"),
            bd("2.7"), bd("3.0"), bd("3.3"), bd("3.7"), bd("4.0")};
    private static final BigDecimal NICHT_BESTANDEN = bd("5.0");

    /** Die zehn wählbaren Notenstufen von 1,0 bis 4,0 (für das Dropdown der Zielnote). */
    public static List<BigDecimal> stufen() {
        return List.of(STUFEN);
    }

    /** Eine Zeile der Notenstufen-Tabelle: bis zu dieser Gesamtnote (einschließlich) gilt die Stufe. */
    public record StufenGrenze(BigDecimal bis, BigDecimal stufe) {
    }

    /** Alle zehn Stufen mit ihren Obergrenzen, aus denselben Werten wie die Rechnung (für das Popover). */
    public static List<StufenGrenze> stufenGrenzen() {
        List<StufenGrenze> liste = new java.util.ArrayList<>();
        for (int i = 0; i < STUFEN.length; i++) {
            liste.add(new StufenGrenze(OBERGRENZEN[i], STUFEN[i]));
        }
        return liste;
    }

    /** Die Note über der letzten Obergrenze: 5,0. */
    public static BigDecimal nichtBestanden() {
        return NICHT_BESTANDEN;
    }

    // ---------- AUSLEGUNG DER RUNDUNG (hier ändern, wenn der Wortlaut anders gelesen wird) ----------
    // Auslegung A: Die Gesamtnote wird auf zwei Nachkommastellen ABGESCHNITTEN (1,1599 wird 1,15), erst
    // danach der Notenstufe zugeordnet. Das Abschneiden geschieht direkt aus dem exakten Quotienten.
    // Der Zielrechner (unten) hängt an derselben Auslegung: "abgeschnitten ≤ s" heißt "exakt < s + 0,01".

    /** Schneidet die exakte Gesamtnote ab (Auslegung A). */
    static BigDecimal kuerzen(BigDecimal zaehler, BigDecimal nenner) {
        return zaehler.divide(nenner, 2, RoundingMode.DOWN);
    }

    /** Wert, der der Stufe zugeordnet wird: bei Auslegung A die abgeschnittene Gesamtnote. */
    static BigDecimal grenzeFuerStufe(BigDecimal abgeschnitten) {
        return abgeschnitten;
    }

    /** Hundertstel, um das die exakte Note über der Stufengrenze liegen darf (Auslegung A: 0,01). */
    private static final BigDecimal ZIEL_SPIELRAUM = bd("0.01");

    // ---------- Ende der Auslegung ----------

    /** Notenstufe zu einer (abgeschnittenen) Gesamtnote: 1,0 bis 4,0, darüber 5,0. */
    public static BigDecimal stufe(BigDecimal gesamtnote) {
        BigDecimal wert = grenzeFuerStufe(gesamtnote);
        for (int i = 0; i < OBERGRENZEN.length; i++) {
            if (wert.compareTo(OBERGRENZEN[i]) <= 0) {
                return STUFEN[i];
            }
        }
        return NICHT_BESTANDEN;
    }

    /** "sehr gut", "gut", "befriedigend", "ausreichend"; null bei über 4,00 (kein Prädikat). */
    public static String praedikat(BigDecimal gesamtnote) {
        if (gesamtnote.compareTo(bd("1.50")) <= 0) {
            return Sprache.t("sehr gut", "very good");
        }
        if (gesamtnote.compareTo(bd("2.50")) <= 0) {
            return Sprache.t("gut", "good");
        }
        if (gesamtnote.compareTo(bd("3.50")) <= 0) {
            return Sprache.t("befriedigend", "satisfactory");
        }
        return gesamtnote.compareTo(bd("4.00")) <= 0 ? Sprache.t("ausreichend", "sufficient") : null;
    }

    // ---------- Gesamtnote ----------

    /**
     * Ein Modul für die Rechnung. {@code note} null = bestanden ohne Note ("B") oder noch keine Note.
     * Faktor 0 = zählt nicht.
     */
    public record Eintrag(BigDecimal note, int lp, int faktor) {
        public static Eintrag von(Double note, int lp, int faktor) {
            return new Eintrag(note == null ? null : BigDecimal.valueOf(note), lp, faktor);
        }

        public int gewicht() {
            return lp * faktor;
        }

        /** Geht in die Gesamtnote ein: hat eine Note und ein Gewicht. */
        boolean zaehlt() {
            return note != null && gewicht() > 0;
        }
    }

    /** Σ(LP × Faktor) der Einträge, die zählen. */
    public static int gewichtssumme(List<Eintrag> eintraege) {
        return eintraege.stream().filter(Eintrag::zaehlt).mapToInt(Eintrag::gewicht).sum();
    }

    private static BigDecimal summeNoteMalGewicht(List<Eintrag> eintraege) {
        BigDecimal summe = BigDecimal.ZERO;
        for (Eintrag e : eintraege) {
            if (e.zaehlt()) {
                summe = summe.add(e.note().multiply(BigDecimal.valueOf(e.gewicht())));
            }
        }
        return summe;
    }

    /** Die Gesamtnote (abgeschnitten auf zwei Stellen); leer, wenn kein Eintrag zählt. */
    public static Optional<BigDecimal> gesamtnote(List<Eintrag> eintraege) {
        int gewicht = gewichtssumme(eintraege);
        if (gewicht == 0) {
            return Optional.empty();
        }
        return Optional.of(kuerzen(summeNoteMalGewicht(eintraege), BigDecimal.valueOf(gewicht)));
    }

    // ---------- Zielrechner ----------

    public enum Art {
        /** Auch mit lauter 4,0 im Rest bleibt die Zielstufe erreicht. */
        SICHER,
        /** Der Rest-Schnitt muss höchstens {@code maxRestSchnitt} sein. */
        ERREICHBAR,
        /** Auch mit lauter 1,0 im Rest wird die Zielstufe verfehlt. */
        UNERREICHBAR,
        /** Es gibt keine offenen Module mehr; die Note steht fest. */
        KEIN_REST
    }

    /**
     * @param maxRestSchnitt  höchster Schnitt der offenen Module (zwei Stellen, nie zu optimistisch);
     *                        null bei KEIN_REST
     * @param naechsteStufe   höchste Notenstufe, mit der der Rest reicht (lauter dieser Note); nur bei ERREICHBAR
     * @param besteGesamtnote bei UNERREICHBAR: die beste noch mögliche Gesamtnote (Rest lauter 1,0)
     * @param aktuell         die Gesamtnote der bestandenen Module, leer ohne Note
     * @param erreicht        nur bei KEIN_REST: ob die feststehende Note die Zielstufe erreicht
     */
    public record Ziel(Art art, BigDecimal maxRestSchnitt, BigDecimal naechsteStufe, BigDecimal besteGesamtnote,
                       Optional<BigDecimal> aktuell, boolean erreicht) {
    }

    /**
     * Welchen Schnitt brauche ich in den offenen Modulen für die Zielstufe?
     * <p>
     * Herleitung: A = Σ(Note × Gewicht) der bestandenen, Gb = deren Gewicht, Gr = Gewicht der offenen
     * (Faktor > 0). Ziel erreicht, wenn exakt (A + r × Gr) / (Gb + Gr) &lt; s + 0,01 (s = Obergrenze der
     * Stufe). Also r &lt; ((s + 0,01) × (Gb + Gr) − A) / Gr. Angezeigt wird das größte Hundertstel
     * STRENG darunter: k = ceil(100 × N / Gr) − 1.
     *
     * @param bestanden die bestandenen Module mit Note
     * @param offen     die noch nicht bestandenen Module (ihre Note wird ignoriert)
     * @param zielStufe eine der zehn Notenstufen
     */
    public static Ziel ziel(List<Eintrag> bestanden, List<Eintrag> offen, BigDecimal zielStufe) {
        int index = indexDerStufe(zielStufe);
        BigDecimal s = OBERGRENZEN[index];
        Optional<BigDecimal> aktuell = gesamtnote(bestanden);

        int gb = gewichtssumme(bestanden);
        int gr = offen.stream().filter(e -> e.faktor() > 0).mapToInt(Eintrag::gewicht).sum();
        if (gr == 0) {
            boolean erreicht = aktuell.isPresent() && stufe(aktuell.get()).compareTo(zielStufe) <= 0;
            return new Ziel(Art.KEIN_REST, null, null, null, aktuell, erreicht);
        }

        BigDecimal a = summeNoteMalGewicht(bestanden);
        BigDecimal n = s.add(ZIEL_SPIELRAUM).multiply(BigDecimal.valueOf(gb + (long) gr)).subtract(a);
        BigDecimal k = n.multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(gr), 0, RoundingMode.CEILING)
                .subtract(BigDecimal.ONE);
        BigDecimal x = k.movePointLeft(2).setScale(2, RoundingMode.UNNECESSARY);

        if (x.compareTo(bd("4.00")) >= 0) {
            return new Ziel(Art.SICHER, bd("4.00"), null, null, aktuell, true);
        }
        if (x.compareTo(bd("1.00")) < 0) {
            return new Ziel(Art.UNERREICHBAR, null, null, besteGesamtnote(bestanden, offen), aktuell, false);
        }
        BigDecimal stufe = STUFEN[0];
        for (BigDecimal kandidat : STUFEN) {
            if (kandidat.compareTo(x) <= 0) {
                stufe = kandidat;
            }
        }
        return new Ziel(Art.ERREICHBAR, x, stufe, null, aktuell, false);
    }

    /** Gesamtnote, wenn alle offenen Module (Faktor > 0) eine 1,0 bekämen. */
    private static BigDecimal besteGesamtnote(List<Eintrag> bestanden, List<Eintrag> offen) {
        java.util.ArrayList<Eintrag> alle = new java.util.ArrayList<>(bestanden);
        for (Eintrag e : offen) {
            alle.add(new Eintrag(bd("1.0"), e.lp(), e.faktor()));
        }
        return gesamtnote(alle).orElseThrow();
    }

    private static int indexDerStufe(BigDecimal stufe) {
        for (int i = 0; i < STUFEN.length; i++) {
            if (STUFEN[i].compareTo(stufe) == 0) {
                return i;
            }
        }
        throw new IllegalArgumentException(Sprache.t("Das ist keine Notenstufe: ", "This is not a grade step: ") + stufe);
    }

    private static BigDecimal bd(String text) {
        return new BigDecimal(text);
    }
}
