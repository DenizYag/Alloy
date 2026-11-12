package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.LernplanAnalyse.Zustand;

/**
 * Das eine Wort je Modul in der Tabelle (rein): "Reicht" (Abdeckung 100 % oder mehr), "Knapp" (85 bis unter 100 %), "Reicht nicht" (unter
 * 85 %). Gerechnet wird mit den genauen Minuten, nicht mit der gerundeten Prozentzahl. Module ohne Prüfungstermin oder ohne Punkte haben
 * keinen Status (sie sind vom Plan ausgenommen).
 */
public enum LernplanStatus {
    REICHT, KNAPP, REICHT_NICHT;

    /** Unter diesem Anteil des Ziels (in Prozent) reicht die Zeit nicht. */
    public static final int KNAPP_AB_PROZENT = Lernstufenbewertung.DANGER_SCHWELLE_PROZENT;

    /** Hat der Verteiler für mindestens ein Material-Stück des Moduls keinen Platz gefunden (Warnung mit {@link MaterialplanText#WARN_PREFIX})? */
    public static boolean materialFehlt(ModulErgebnis m) {
        return m.warnungen().stream().anyMatch(w -> w.startsWith(MaterialplanText.WARN_PREFIX));
    }

    /** @return null, wenn das Modul nicht im Plan steht (kein Termin oder keine Punkte) */
    public static LernplanStatus von(ModulErgebnis m) {
        if (m.zustand() == Zustand.OHNE_TERMIN || m.zustand() == Zustand.OHNE_LP || m.zielMin() <= 0) {
            return null;
        }
        long gesamt = m.gesamtMin() * 100;
        if (gesamt >= m.zielMin() * 100) {
            return materialFehlt(m) ? KNAPP : REICHT; // fehlt für ein Material-Stück der Platz, steht nie "Reicht"
        }
        return gesamt >= m.zielMin() * KNAPP_AB_PROZENT ? KNAPP : REICHT_NICHT;
    }
}
