package de.studienplaner.service;

import java.math.BigDecimal;

/**
 * Alle Zahlen und Sätze des rechten Felds der Modulbereiche mit gewähltem Bereich (rein): Fortschritt (Erreicht von Nötig, Offen,
 * Status) und Module (Bestanden von Anzahl, "Zur Auswahl", Ø-Note). Die Summe der Modul-LP kommt nirgends als Zahl vor.
 *
 * @param noetigeCp   nötige LP des Bereichs (0 = keine Angabe)
 * @param zurAuswahl  Anzahl der Module, aus denen man wählen kann (nur wenn die Modul-LP des Bereichs die nötigen LP übersteigen), sonst null
 */
public record BereichFortschritt(String name, String farbe, int erreichteCp, int noetigeCp, double fortschrittProzent, Integer offeneCp,
                                 boolean abgeschlossen, int bestandeneModule, int anzahlModule, Integer zurAuswahl,
                                 BigDecimal notenschnitt, de.studienplaner.model.Wertung wertung) {

    public static BereichFortschritt von(BereichStatistik s) {
        boolean auswahl = s.mindestCp() > 0 && s.lpModule() > s.mindestCp();
        return new BereichFortschritt(s.name(), s.farbe(), s.erreichteCp(), s.mindestCp(), s.fortschrittProzent(),
                OffeneLp.bereich(s.mindestCp(), s.erreichteCp()), s.mindestCp() > 0 && s.erreichteCp() >= s.mindestCp(),
                s.bestandeneModule(), s.anzahlModule(), auswahl ? s.anzahlModule() : null, s.notenschnitt(), s.wertung());
    }

    public boolean hatVorgabe() {
        return noetigeCp > 0;
    }

    /** "15 von 36 LP"; ohne nötige LP nur "15 LP". */
    public String erreichtText() {
        return hatVorgabe() ? erreichteCp + Sprache.t(" von ", " of ") + noetigeCp + " " + Leistungseinheit.name() : PanelTexte.cp(erreichteCp);
    }

    /** "21 LP" bzw. "–" ohne nötige LP */
    public String offenText() {
        return offeneCp == null ? "–" : PanelTexte.cp(offeneCp);
    }

    /** "Abgeschlossen" bzw. "Noch nicht abgeschlossen"; null ohne nötige LP (dann gibt es keinen Status). */
    public String statusText() {
        return !hatVorgabe() ? null : abgeschlossen ? Sprache.t("Abgeschlossen", "Completed") : Sprache.t("Noch nicht abgeschlossen", "Not completed yet");
    }

    /** "2 von 23" */
    public String bestandenText() {
        return bestandeneModule + Sprache.t(" von ", " of ") + anzahlModule;
    }

    /** "21 Module"; null, wenn es keine Auswahl gibt. */
    public String zurAuswahlText() {
        return zurAuswahl == null ? null : PanelTexte.module(zurAuswahl);
    }
}
