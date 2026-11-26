package de.studienplaner.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Hinweise zum Vermögensaufbau aus deinen eigenen Zahlen (rein, ohne JavaFX und Spring): Kontoauszüge (Schnitt der letzten vollen Monate,
 * feste Zahlungen), Sparpläne und Kredite. Keine allgemeinen Weisheiten: Jeder Satz nennt eine Zahl von dir. Eine Rechnung, keine Anlageberatung.
 */
public final class VermoegenTipps {

    /**
     * Ein Hinweis, Runde 7 einheitlich: ein kurzer Satz, ein Stil; je wichtiger, desto mehr Zeichen. Runde 8: dieselben runden Zeichen wie in
     * „Auf einen Blick“ ({@code stufe} 0 = Info „i“ blau, 1 = Achtung „!“, 2 = wichtig „!!“). Die Liste ist nach Wichtigkeit sortiert.
     */
    public record Tipp(String text, int stufe) {
        public String zeichen() {
            return stufe >= 2 ? "!!" : stufe == 1 ? "!" : "i";
        }

        public boolean warnung() {
            return stufe > 0;
        }
    }

    public static final int NOTGROSCHEN_MONATE = Stammdaten.Mehr.NOTGROSCHEN_STANDARD;
    private static final Set<FinanzPrognose.Anlageart> SICHER = Set.of(FinanzPrognose.Anlageart.SPAREN, FinanzPrognose.Anlageart.TAGESGELD,
            FinanzPrognose.Anlageart.FESTGELD);

    private VermoegenTipps() {
    }

    private static String uebrig(double frei) {
        return "Pro Monat bleiben dir im Schnitt " + FinanzPrognose.euro(frei) + " übrig.";
    }

    /**
     * @param schnitt Schnitt je Monat aus den Buchungen ({@link FinanzMuster#schnitt}); {@code monate} 0 = keine Kontoauszüge
     * @param fix     erkannte wiederkehrende Zahlungen
     */
    public static List<Tipp> tipps(FinanzMuster.Schnitt schnitt, List<FinanzMuster.Wiederkehrend> fix, List<LebenService.PlanZeile> plaene,
                                   List<FinanzPrognose.Kredit> kredite) {
        return tipps(schnitt, fix, plaene, kredite, Stammdaten.LEER, java.time.LocalDate.now().getYear());
    }

    /** Runde 8: mit den Stammdaten (Familienstand für den Sparer-Pauschbetrag aus {@link SteuerWerte}). */
    public static List<Tipp> tipps(FinanzMuster.Schnitt schnitt, List<FinanzMuster.Wiederkehrend> fix, List<LebenService.PlanZeile> plaene,
                                   List<FinanzPrognose.Kredit> kredite, Stammdaten s, int jahr) {
        return tipps(schnitt, BigDecimal.ZERO, fix, plaene, kredite, s, jahr);
    }

    /** Runde 9: dazu, was laut Kontoauszug je Monat gespart wird ({@link FinanzMuster#gespart}, Kategorie Sparen). */
    public static List<Tipp> tipps(FinanzMuster.Schnitt schnitt, BigDecimal gespart, List<FinanzMuster.Wiederkehrend> fix,
                                   List<LebenService.PlanZeile> plaene, List<FinanzPrognose.Kredit> kredite, Stammdaten s, int jahr) {
        List<Tipp> liste = new ArrayList<>();
        double sparraten = plaene.stream().mapToDouble(LebenService.PlanZeile::monatlich).sum();
        if (schnitt.monate() == 0) {
            liste.add(new Tipp("Importiere Kontoauszüge, dann prüft die App, wie viel du im Monat sparen kannst.", 0));
        } else {
            double frei = schnitt.saldo().doubleValue();
            if (frei <= 0) {
                liste.add(new Tipp("Du gibst im Schnitt " + FinanzPrognose.euro(-frei) + " im Monat mehr aus, als du einnimmst.", 2));
            } else if (sparraten > frei * 1.05) {
                // Runde 9 (E5): Ergebnis zuerst, die Zahlen erklärt; frei ist VOR dem Sparen (Sparen ist keine Ausgabe, FinanzKategorien.zaehlt)
                liste.add(new Tipp(uebrig(frei) + " Deine Sparpläne brauchen " + FinanzPrognose.euro(sparraten) + ", also "
                        + FinanzPrognose.euro(sparraten - frei) + " mehr, als übrig ist.", 2));
            } else if (sparraten > 0) {
                liste.add(new Tipp(uebrig(frei) + " Deine Sparpläne nehmen davon " + FinanzPrognose.euro(sparraten) + ", es bleiben "
                        + FinanzPrognose.euro(frei - sparraten) + " frei.", 0));
            } else {
                liste.add(new Tipp(uebrig(frei) + " Mit einem Sparplan legst du davon regelmäßig etwas zurück.", 0));
            }
            Double quote = schnitt.sparquote();
            if (quote != null && quote > 0) {
                // Runde 9: „übrig“, nicht „zurückgelegt“ (das Übrige ist vor dem Sparen); gespart steht im eigenen Satz
                liste.add(new Tipp("Übrig bleiben " + LebenRechnung.zahl(quote, 0) + " % deiner Einnahmen (" + FinanzPrognose.euro(frei) + " von "
                        + FinanzPrognose.euro(schnitt.einnahmen().doubleValue()) + " im Monat).", 0));
            }
            if (gespart.signum() > 0) {
                liste.add(new Tipp("Laut Kontoauszug gehen im Schnitt " + LebenRechnung.euro(gespart, false) + " im Monat in dein Depot oder aufs"
                        + " Sparkonto.", 0));
            }
            int monate = s.mehr().notgroschen(); // Runde 10: aus den Stammdaten (Standard 3)
            double notgroschen = schnitt.ausgaben().doubleValue() * monate;
            double sicher = plaene.stream().filter(p -> p.anlageart() != null && SICHER.contains(p.anlageart()))
                    .mapToDouble(LebenService.PlanZeile::startkapital).sum();
            if (notgroschen > 0 && sicher < notgroschen) {
                liste.add(new Tipp("Für Notfälle liegen " + FinanzPrognose.euro(sicher) + " sicher (Tagesgeld, Sparbuch); gut wären "
                        + FinanzPrognose.euro(notgroschen) + " (" + monate + " Monate Ausgaben).", sicher < notgroschen / 2 ? 2 : 1));
            }
            BigDecimal fest = FinanzMuster.jeMonat(fix, false);
            if (fest.signum() > 0 && schnitt.einnahmen().signum() > 0) {
                liste.add(new Tipp("Feste Kosten wie Miete und Abos: " + LebenRechnung.euro(fest, false) + " im Monat, das sind "
                        + LebenRechnung.zahl(fest.doubleValue() * 100 / schnitt.einnahmen().doubleValue(), 0) + " % deiner Einnahmen.", 0));
            }
        }
        double besteRendite = plaene.stream().mapToDouble(LebenService.PlanZeile::zinsProzent).max().orElse(0);
        kredite.stream().filter(k -> k.zinsProzent() > besteRendite && !plaene.isEmpty()).max(java.util.Comparator.comparingDouble(FinanzPrognose.Kredit::zinsProzent))
                .ifPresent(k -> liste.add(new Tipp("Kredit „" + k.name() + "“ kostet " + LebenRechnung.zahl(k.zinsProzent(), 2)
                        + " % Zinsen, mehr als deine Anlagen bringen: erst tilgen lohnt sich.", 1)));
        if (plaene.stream().anyMatch(p -> p.zinsProzent() > 0)) {
            double frei = SteuerWerte.fuer(jahr).sparerPausch() * (s.verheiratet() ? 2 : 1);
            liste.add(new Tipp("Erträge bis " + FinanzPrognose.euro(frei) + " im Jahr bleiben steuerfrei: Stell bei deiner Bank einen"
                    + " Freistellungsauftrag.", 0));
        }
        liste.sort(java.util.Comparator.comparingInt(Tipp::stufe).reversed()); // Wichtiges zuerst (stabil: sonst bleibt die Reihenfolge)
        return liste;
    }
}
