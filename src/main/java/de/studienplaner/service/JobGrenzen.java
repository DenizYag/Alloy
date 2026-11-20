package de.studienplaner.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Runde 8: Hinweise im Job-Formular aus den Stammdaten (Art der Beschäftigung) und den Werten des Jahres ({@link SteuerWerte}): Minijob-Grenze,
 * Mindestlohn, 20 Stunden je Woche als Werkstudent (rein). Warnungen blockieren nie.
 */
public final class JobGrenzen {

    /** In der Vorlesungszeit höchstens so viele Stunden je Woche (Werkstudentenprivileg, Quelle: Runde-8-Recherche, z. B. finanzklug.de). */
    public static final int WERKSTUDENT_STUNDEN = 20;

    private JobGrenzen() {
    }

    /**
     * @param monat       Verdienst im Monat (null = unbekannt)
     * @param stundenlohn Lohn je Stunde (null = unbekannt)
     * @param stunden     vereinbarte Stunden je Woche (null = unbekannt)
     */
    public static List<String> hinweise(Stammdaten.Beschaeftigung art, int jahr, BigDecimal monat, BigDecimal stundenlohn, BigDecimal stunden) {
        SteuerWerte.Werte w = SteuerWerte.fuer(jahr);
        List<String> h = new ArrayList<>();
        if (stundenlohn != null && stundenlohn.signum() > 0 && stundenlohn.doubleValue() < w.mindestlohn()) {
            h.add("Unter dem Mindestlohn (" + FinanzPrognose.euro(w.mindestlohn()) + " je Stunde, " + jahr + ").");
        }
        if (art == Stammdaten.Beschaeftigung.MINIJOB && monat != null && monat.doubleValue() > w.minijobGrenze()) {
            h.add("Über der Minijob-Grenze (" + FinanzPrognose.euro(w.minijobGrenze()) + " im Monat, " + jahr + ").");
        }
        if (art == Stammdaten.Beschaeftigung.WERKSTUDENT && stunden != null && stunden.doubleValue() > WERKSTUDENT_STUNDEN) {
            h.add("Werkstudent: in der Vorlesungszeit höchstens " + WERKSTUDENT_STUNDEN + " Stunden je Woche.");
        }
        return h;
    }
}
