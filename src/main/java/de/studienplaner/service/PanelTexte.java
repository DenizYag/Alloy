package de.studienplaner.service;

import de.studienplaner.model.Wertung;

import java.math.BigDecimal;
import java.util.Locale;

/** Texte der rechten Felder (Modulbereiche, Module, Profile) in Klartext; rein und getestet. */
public final class PanelTexte {

    /** Link im Modul-Panel zur Versuchsseite (der Doppelklick in der Tabelle bearbeitet das Modul). */
    public static final String LINK_VERSUCHE = "Versuch für dieses Modul einplanen ›";

    private PanelTexte() {
    }

    /** Wertung eines Bereichs: "Zählt vierfach" (ein Bereich hat immer eine, ältere Daten ohne Wert zählen normal). */
    public static String wertungBereich(Wertung wertung) {
        return (wertung == null ? Wertung.NORMAL : wertung).getKurzname();
    }

    /**
     * Wirksame Wertung eines Moduls: "Zählt nicht (eigene)", "Zählt vierfach (vom Bereich)" oder ohne Bereich "Zählt normal".
     *
     * @param eigene     die Wertung am Modul selbst, null = keine
     * @param wirksam    die Wertung, die gilt (Modul, sonst Bereich, sonst NORMAL)
     * @param hatBereich true, wenn das Modul in einem Bereich liegt
     */
    public static String wertungModul(Wertung eigene, Wertung wirksam, boolean hatBereich) {
        if (eigene != null) {
            return wirksam.getKurzname() + " (eigene)";
        }
        return wirksam.getKurzname() + (hatBereich ? " (vom Bereich)" : "");
    }

    public static final String BEREICH_POSITION = "Steht an Stelle";
    public static final String BEREICH_POSITION_TIPP = "In dieser Reihenfolge erscheinen die Bereiche in Listen.";

    /** "12 CP" */
    public static String cp(int cp) {
        return cp + " " + Leistungseinheit.name();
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

    /** Die beiden Knöpfe im Fuß von "Meine Profile". */
    // Runde 9 (6d): „Meine Profile“ hat nur noch einen Einstieg; der Stine-Import liegt in den Einstellungen
    public static final String PROFIL_MANUELL = "Neues Profil erstellen";
}
