package de.studienplaner.service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Alle Zahlen und Sätze des rechten Felds der Modulbereiche ohne Auswahl, "Dein Studium" (rein, die Oberfläche rechnet nichts):
 * Erreicht von Gesamt mit Fortschritt, Offen (eine Rechnung, {@link OffeneLp}), abgeschlossene Bereiche, Gesamtnote und die Prüfzeile
 * "Verteilt auf Bereiche". Die Summe aller Module kommt nirgends vor.
 *
 * @param bereicheMitVorgabe Bereiche mit nötigen LP (nur sie können abgeschlossen sein)
 * @param summeNoetig        Summe der nötigen LP aller Bereiche
 * @param gesamtnote         Gesamtnote mit den Wertungen (Notenrechnung); null ohne benotete Module
 */
public record DeinStudiumDaten(int erreichteCp, int gesamtCp, double fortschrittProzent, Integer offeneCp, int bereicheAbgeschlossen,
                               int bereicheMitVorgabe, int summeNoetig, BigDecimal gesamtnote, boolean hatBereiche) {

    /** Passen die nötigen LP der Bereiche zu den Gesamt-LP des Profils? */
    public enum Verteilung { PASST, ZU_WENIG, ZU_VIEL, OHNE_BEREICHE }

    public static DeinStudiumDaten von(Statistik s) {
        List<BereichStatistik> bereiche = s.bereiche();
        int mitVorgabe = (int) bereiche.stream().filter(b -> b.mindestCp() > 0).count();
        int fertig = (int) bereiche.stream().filter(b -> b.mindestCp() > 0 && b.erreichteCp() >= b.mindestCp()).count();
        int summe = bereiche.stream().mapToInt(BereichStatistik::mindestCp).sum();
        double prozent = s.gesamtCp() <= 0 ? 0 : Math.min(100.0, s.erreichteCp() * 100.0 / s.gesamtCp());
        return new DeinStudiumDaten(s.erreichteCp(), s.gesamtCp(), prozent, OffeneLp.profil(s.gesamtCp(), s.erreichteCp()), fertig,
                mitVorgabe, summe, s.notenschnitt(), !bereiche.isEmpty());
    }

    public Verteilung verteilung() {
        if (!hatBereiche || summeNoetig == 0) {
            return Verteilung.OHNE_BEREICHE;
        }
        return summeNoetig == gesamtCp ? Verteilung.PASST : summeNoetig < gesamtCp ? Verteilung.ZU_WENIG : Verteilung.ZU_VIEL;
    }

    /** "63 von 180 LP" */
    public String erreichtText() {
        return erreichteCp + " von " + gesamtCp + " " + Leistungseinheit.name();
    }

    /** "117 LP" bzw. "–" ohne Gesamt-LP */
    public String offenText() {
        return offeneCp == null ? "–" : PanelTexte.cp(offeneCp);
    }

    /** "2 von 8" */
    public String abgeschlossenText() {
        return bereicheAbgeschlossen + " von " + bereicheMitVorgabe;
    }

    /** "3,38" bzw. "–" ohne benotete Module */
    public String gesamtnoteText() {
        return gesamtnote == null ? "–" : PrognoseText.durchschnitt(gesamtnote);
    }

    /** Die Prüfzeile als Wert ("180 von 180 LP"), nur wenn alles passt; sonst null (dann steht {@link #verteilungHinweis} da). */
    public String verteilungText() {
        return verteilung() == Verteilung.PASST ? summeNoetig + " von " + gesamtCp + " " + Leistungseinheit.name() : null;
    }

    /** Der dezente Hinweis, wenn die Summe der nötigen LP nicht zu den Gesamt-LP passt; sonst null. */
    public String verteilungHinweis() {
        String lp = Leistungseinheit.name();
        return switch (verteilung()) {
            case ZU_WENIG -> "Die Bereiche verlangen zusammen " + summeNoetig + " von " + gesamtCp + " " + lp + ". " + (gesamtCp - summeNoetig)
                    + " " + lp + " sind keinem Bereich zugeordnet.";
            case ZU_VIEL -> "Die Bereiche verlangen zusammen " + summeNoetig + " " + lp + ". Das sind " + (summeNoetig - gesamtCp)
                    + " " + lp + " mehr, als dein Studium hat (" + gesamtCp + " " + lp + ").";
            default -> null;
        };
    }
}
