package de.studienplaner.service;

import java.util.List;
import java.util.Optional;

/**
 * Runde 6: Wie viel könntest du nach Lage deiner Kontodaten im Monat zusätzlich tilgen, und was bringt das (rein, ohne JavaFX und Spring)?
 * <ol>
 *   <li>Grundlage ist der Schnitt der letzten bis zu drei vollen Monate mit Buchungen ({@link FinanzMuster#schnitt}): Einnahmen minus Ausgaben.
 *   Die jetzigen Kreditraten stecken darin schon (sie gehen vom Konto ab).</li>
 *   <li>Davon bleibt ein Puffer für Unerwartetes stehen: {@link #PUFFER_ANTEIL} der Einnahmen, mindestens {@link #PUFFER_MIN} €.</li>
 *   <li>Der Rest, auf 10 € abgerundet, ist der Vorschlag. Was er bringt, rechnet {@link FinanzPrognose#tilgen} (früher schuldenfrei, weniger Zinsen).</li>
 * </ol>
 * Eine Rechnung, keine Anlage- oder Finanzberatung.
 */
public final class KreditEmpfehlung {

    public static final double PUFFER_ANTEIL = 0.10;
    public static final double PUFFER_MIN = 50;

    /**
     * @param betrag      vorgeschlagener Zusatzbetrag im Monat (0 = nichts frei)
     * @param frei        Saldo im Schnitt (vor Puffer)
     * @param puffer      der Puffer, der stehen bleibt
     * @param monate      Monate, auf die sich der Schnitt stützt
     * @param ohne        Tilgung ohne Zusatz
     * @param mit         Tilgung mit dem Zusatz (null, wenn nichts frei ist)
     */
    public record Ergebnis(double betrag, double frei, double puffer, int monate, FinanzPrognose.Gesamt ohne, FinanzPrognose.Gesamt mit) {
        /** Wie viele Monate früher schuldenfrei (0 ohne Zusatz). */
        public int monateFrueher() {
            return mit == null || mit.monate() >= FinanzPrognose.MAX_MONATE ? 0 : Math.max(0, ohne.monate() - mit.monate());
        }

        /** Wie viel Zinsen weniger (0 ohne Zusatz). */
        public double zinsenGespart() {
            return mit == null ? 0 : Math.max(0, ohne.zinsen() - mit.zinsen());
        }
    }

    private KreditEmpfehlung() {
    }

    /** Leer ohne Kredite oder ohne einen vollen Monat mit Buchungen. */
    public static Optional<Ergebnis> rechnen(FinanzMuster.Schnitt schnitt, List<FinanzPrognose.Kredit> kredite) {
        if (kredite.isEmpty() || schnitt.monate() == 0) {
            return Optional.empty();
        }
        double frei = schnitt.saldo().doubleValue();
        double puffer = Math.max(PUFFER_MIN, schnitt.einnahmen().doubleValue() * PUFFER_ANTEIL);
        double betrag = Math.max(0, Math.floor((frei - puffer) / 10) * 10);
        FinanzPrognose.Gesamt ohne = FinanzPrognose.tilgen(kredite, 0);
        FinanzPrognose.Gesamt mit = betrag > 0 ? FinanzPrognose.tilgen(kredite, betrag) : null;
        return Optional.of(new Ergebnis(betrag, frei, puffer, schnitt.monate(), ohne, mit));
    }

    /**
     * Der Satz für die rechte Spalte: Antwort zuerst, kurz (Runde 7: die Zahlen des Rechenwegs nur im Tooltip). {@code kredit} ist der Name,
     * wenn oben ein einzelner Kredit gewählt ist (dann steht er vorn), sonst null.
     */
    public static String satz(Ergebnis e, java.time.LocalDate heute, String kredit) {
        String fuer = kredit == null ? "" : "„" + kredit + "“: ";
        if (e.betrag() <= 0) {
            return fuer + "Nach deinen Kontodaten bleibt im Monat nichts übrig, das du zusätzlich tilgen könntest.";
        }
        String wann = e.mit() == null || e.mit().monate() >= FinanzPrognose.MAX_MONATE ? ""
                : " Schuldenfrei im " + FinanzPrognose.monatText(heute, e.mit().monate()) + (e.monateFrueher() > 0 ? ", "
                + FinanzPrognose.dauer(e.monateFrueher()) + " früher" : "") + ", " + FinanzPrognose.euro(e.zinsenGespart()) + " weniger Zinsen.";
        return fuer + "Du könntest etwa " + FinanzPrognose.euro(e.betrag()) + " im Monat zusätzlich tilgen." + wann;
    }

    /** Wie die Zahl zustande kommt (Tooltip, kurz). */
    public static String rechenweg(Ergebnis e) {
        return "Übrig im Schnitt (" + e.monate() + (e.monate() == 1 ? " Monat" : " Monate") + "): " + FinanzPrognose.euro(e.frei())
                + "\nPuffer (10 % der Einnahmen, mind. " + FinanzPrognose.euro(PUFFER_MIN) + "): " + FinanzPrognose.euro(e.puffer())
                + "\nRest, auf 10 € abgerundet: " + FinanzPrognose.euro(e.betrag());
    }
}
