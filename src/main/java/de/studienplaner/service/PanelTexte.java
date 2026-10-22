package de.studienplaner.service;

import de.studienplaner.model.Wertung;

import java.math.BigDecimal;
import java.util.Locale;

/** Texte der rechten Felder (Modulbereiche, Module, Profile) in Klartext; rein und getestet. */
public final class PanelTexte {

    private PanelTexte() {
    }

    /** Wertung eines Bereichs: "Zählt vierfach" oder "Nicht gesetzt, zählt normal". */
    public static String wertungBereich(Wertung wertung) {
        return wertung == null ? "Nicht gesetzt, zählt normal" : wertung.getKurzname();
    }

    /**
     * Wirksame Wertung eines Moduls: "Zählt nicht (eigene)", "Zählt vierfach (vom Bereich)" oder "Nicht gesetzt, zählt normal".
     *
     * @param eigene  die Wertung am Modul selbst, null = keine
     * @param wirksam die Wertung, die gilt (Modul, sonst Bereich, sonst NORMAL)
     * @param gesetzt true, wenn Modul oder Bereich eine Wertung haben
     */
    public static String wertungModul(Wertung eigene, Wertung wirksam, boolean gesetzt) {
        if (!gesetzt) {
            return "Nicht gesetzt, zählt normal";
        }
        return wirksam.getKurzname() + (eigene != null ? " (eigene)" : " (vom Bereich)");
    }

    /** "12 CP" */
    public static String cp(int cp) {
        return cp + " CP";
    }

    /** "Ø 2,35" bzw. "–" ohne Note. */
    public static String durchschnitt(BigDecimal schnitt) {
        return schnitt == null ? "–" : "Ø " + String.format(Locale.GERMANY, "%.2f", schnitt);
    }

    /** "Ø 2,35" bzw. "–" ohne Note (Gesamtnote bisher). */
    public static String gesamtnote(BigDecimal note) {
        return durchschnitt(note);
    }

    /** "2 von 4" */
    public static String versuche(int fehlversuche, int maxVersuche) {
        return fehlversuche + " von " + maxVersuche;
    }

    /** "1 Modul" / "3 Module" */
    public static String module(int anzahl) {
        return anzahl == 1 ? "1 Modul" : anzahl + " Module";
    }
}
