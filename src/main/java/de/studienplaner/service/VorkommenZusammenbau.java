package de.studienplaner.service;

import java.time.LocalTime;

/**
 * Reine Logik (ohne Datenbank, ohne JavaFX): Aus den Werten einer Serie und der Ausnahme eines Tages entstehen die Werte
 * des einzelnen Vorkommens. Ein Feld der Ausnahme mit null bedeutet "Wert der Serie"; bei Texten bedeutet der leere
 * Text "ausdrücklich leer" (z. B. der Ort fällt an diesem Tag weg). Ändert sich die Serie, bleibt die Ausnahme bestehen
 * und überschreibt weiter nur ihre gesetzten Felder.
 */
public final class VorkommenZusammenbau {

    private VorkommenZusammenbau() {
    }

    /** Die Werte eines Vorkommens (oder einer Serie); Texte dürfen null oder leer sein. */
    public record Werte(String titel, LocalTime beginn, LocalTime ende, String ort, String kommentar) {
    }

    /** Die Ausnahme eines Tages; null in einem Feld = Wert der Serie. */
    public record Abweichung(String titel, LocalTime beginn, LocalTime ende, String ort, String kommentar) {

        /** Ohne gesetztes Feld ist die Ausnahme überflüssig. */
        public boolean leer() {
            return titel == null && beginn == null && ende == null && ort == null && kommentar == null;
        }
    }

    /** Serienwerte plus Ausnahme (die Ausnahme darf null sein) ergibt die Werte des Vorkommens. */
    public static Werte zusammenbauen(Werte serie, Abweichung abweichung) {
        if (abweichung == null) {
            return serie;
        }
        return new Werte(abweichung.titel() != null ? abweichung.titel() : serie.titel(),
                abweichung.beginn() != null ? abweichung.beginn() : serie.beginn(),
                abweichung.ende() != null ? abweichung.ende() : serie.ende(),
                abweichung.ort() != null ? abweichung.ort() : serie.ort(),
                abweichung.kommentar() != null ? abweichung.kommentar() : serie.kommentar());
    }

    /**
     * Die Ausnahme, die aus den Serienwerten die gewünschten Werte macht: nur Felder, die sich von der Serie
     * unterscheiden, werden gesetzt. Sind alle gleich, ist die Ausnahme leer (der Service löscht sie dann).
     */
    public static Abweichung abweichungVon(Werte serie, Werte gewuenscht) {
        return new Abweichung(text(serie.titel(), gewuenscht.titel()), zeit(serie.beginn(), gewuenscht.beginn()),
                zeit(serie.ende(), gewuenscht.ende()), text(serie.ort(), gewuenscht.ort()),
                text(serie.kommentar(), gewuenscht.kommentar()));
    }

    /** Leerer und fehlender Text zählen gleich. */
    private static String norm(String text) {
        return text == null ? "" : text.strip();
    }

    private static String text(String serie, String gewuenscht) {
        return norm(serie).equals(norm(gewuenscht)) ? null : norm(gewuenscht);
    }

    private static LocalTime zeit(LocalTime serie, LocalTime gewuenscht) {
        return gewuenscht == null || gewuenscht.equals(serie) ? null : gewuenscht;
    }
}
