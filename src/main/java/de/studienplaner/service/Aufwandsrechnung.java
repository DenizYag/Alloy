package de.studienplaner.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Die EINZIGE Stelle für den Lernaufwand eines Moduls (reine Rechnung, ohne JavaFX):
 * <ul>
 *   <li>Gesamtaufwand = CP × Stunden pro CP der Stufe (Rookie 20, Boss 25, Nerd 30).</li>
 *   <li>Präsenz = der gespeicherte Wert des Moduls (auch 0); ohne Wert geschätzt als CP × 28 ÷ 3, EXAKT gerechnet (nie vorher
 *       gerundet; nur die Anzeige rundet auf ganze Stunden, HALF_UP) und als "geschätzt" gekennzeichnet.</li>
 *   <li>Lernaufwand = Gesamtaufwand − Präsenz, nie unter 0. Ein "Eigener Lernaufwand" ersetzt die Rechnung.</li>
 *   <li>Übungsanteil = Übungs-CP × Stunden pro CP: reine Anzeige, nie zum Lernaufwand addiert (Übungen und Selbststudium
 *       überschneiden sich).</li>
 *   <li>"Selbststudium laut Handbuch" ist nur Anzeige und Kontrolle: Gleicht der Nerd-Lernaufwand ihm (Toleranz 1 h), gilt
 *       "entspricht Nerd".</li>
 * </ul>
 */
public final class Aufwandsrechnung {

    private static final int GENAUIGKEIT = 12;
    private static final BigDecimal TOLERANZ_STUNDEN = BigDecimal.ONE;

    private Aufwandsrechnung() {
    }

    /** Eine Zeile der Tabelle: die Stufe mit Gesamtaufwand und Lernaufwand (null bei Eigenem Lernaufwand). */
    public record Stufenzeile(Lernstufe stufe, BigDecimal gesamt, BigDecimal lernaufwand) { }

    /**
     * Alles, was das Modul-Panel zeigt.
     *
     * @param stufen                die drei Stufen; {@code lernaufwand} ist null, wenn ein Eigener Lernaufwand gilt
     * @param praesenz              Stunden (exakt; die Anzeige rundet)
     * @param eigenerLernaufwand    der eigene Wert in Stunden; null = die Rechnung gilt
     * @param uebungsCp             null = keine Angabe
     * @param uebungsStunden        Übungs-CP × Stunden der Standard-Stufe (reine Anzeige); null ohne Übungs-CP
     * @param handbuchStunden       Selbststudium laut Handbuch; null = keine Angabe
     * @param entsprichtNerd        der Handbuchwert passt zum Nerd-Lernaufwand (Toleranz 1 h)
     * @param creditPoints          die CP des Moduls (für die Rechenerklärung im Popover)
     */
    public record Aufwand(List<Stufenzeile> stufen, BigDecimal praesenz, boolean praesenzGeschaetzt,
                          Integer eigenerLernaufwand, BigDecimal uebungsCp, BigDecimal uebungsStunden,
                          Integer handbuchStunden, boolean entsprichtNerd, int creditPoints) { }

    /** Gesamtaufwand in Stunden: CP × Stunden pro CP. */
    public static BigDecimal gesamt(int creditPoints, Lernstufe stufe) {
        return BigDecimal.valueOf((long) creditPoints * stufe.getStundenProCp());
    }

    /** Die Präsenz in Stunden: der gespeicherte Wert, sonst die exakte Schätzung CP × 28 ÷ 3. */
    public static BigDecimal praesenz(int creditPoints, Integer praesenzStunden) {
        if (praesenzStunden != null) {
            return BigDecimal.valueOf(praesenzStunden);
        }
        return BigDecimal.valueOf((long) creditPoints * 28).divide(BigDecimal.valueOf(3), GENAUIGKEIT, RoundingMode.HALF_UP);
    }

    /** Ist die Präsenz geschätzt (kein Wert gespeichert)? Ein gespeicherter Wert 0 ist keine Schätzung. */
    public static boolean istGeschaetzt(Integer praesenzStunden) {
        return praesenzStunden == null;
    }

    /** Lernaufwand der Rechnung: Gesamtaufwand − Präsenz, nie unter 0 (der Eigene Lernaufwand ersetzt sie in {@link #berechne}). */
    public static BigDecimal lernaufwand(int creditPoints, Integer praesenzStunden, Lernstufe stufe) {
        BigDecimal rest = gesamt(creditPoints, stufe).subtract(praesenz(creditPoints, praesenzStunden));
        return rest.signum() < 0 ? BigDecimal.ZERO : rest;
    }

    /** Übungsanteil in Stunden (reine Anzeige, nie Teil des Lernaufwands). */
    public static BigDecimal uebungsanteil(BigDecimal uebungsCp, Lernstufe stufe) {
        return uebungsCp.multiply(BigDecimal.valueOf(stufe.getStundenProCp()));
    }

    /** Die Anzeige rundet auf ganze Stunden (HALF_UP); gerechnet wird vorher nie gerundet. */
    public static int ganzeStunden(BigDecimal stunden) {
        return stunden.setScale(0, RoundingMode.HALF_UP).intValueExact();
    }

    /** Alle Werte für ein Modul mit seinen weiteren Angaben (nur CP, Präsenz, Eigener Lernaufwand, Übungs-CP, Selbststudium zählen). */
    public static Aufwand berechne(int creditPoints, ModulInfo info) {
        Integer eigener = info.eigenerLernaufwandStunden();
        List<Stufenzeile> stufen = new ArrayList<>();
        for (Lernstufe stufe : Lernstufe.values()) {
            stufen.add(new Stufenzeile(stufe, gesamt(creditPoints, stufe),
                    eigener != null ? null : lernaufwand(creditPoints, info.praesenzStunden(), stufe)));
        }
        BigDecimal uebung = info.uebungsCp();
        BigDecimal uebungsStunden = uebung == null ? null : uebungsanteil(uebung, Lernstufe.STANDARD);
        Integer handbuch = info.selbststudiumStunden();
        boolean nerd = handbuch != null && lernaufwand(creditPoints, info.praesenzStunden(), Lernstufe.NERD)
                .subtract(BigDecimal.valueOf(handbuch)).abs().compareTo(TOLERANZ_STUNDEN) <= 0;
        return new Aufwand(stufen, praesenz(creditPoints, info.praesenzStunden()), istGeschaetzt(info.praesenzStunden()),
                eigener, uebung, uebungsStunden, handbuch, nerd, creditPoints);
    }
}
