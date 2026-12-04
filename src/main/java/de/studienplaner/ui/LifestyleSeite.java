package de.studienplaner.ui;

import de.studienplaner.service.LebenService;
import de.studienplaner.service.LifestyleService;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.Sprache;
import javafx.stage.Window;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Die Seite Lifestyle: Reiter Übersicht, Sport (Kraft, Laufen, Schritte), Gewicht (Verlauf, Körper, Ernährung), Schlaf und Finanzen (Einnahmen
 * und Ausgaben, Auswertung, Steuern, Kredite, Vermögensaufbau). Jedes Lifestyle-Ziel öffnet die Seite beim passenden Reiter ({@link #reiter(Navigationsziel)}).
 */
final class LifestyleSeite {

    /** Oberreiter und Unterreiter eines Ziels. */
    record Stelle(int oben, int unten) { }

    private LifestyleSeite() {
    }

    /** Wo ein Ziel steht; unbekannte Ziele zeigen die Übersicht. */
    static Stelle reiter(Navigationsziel ziel) {
        return switch (ziel) {
            case FITNESS -> new Stelle(1, 0);
            case GEWICHT -> new Stelle(2, 0);
            case KOERPER -> new Stelle(2, 1);
            case ERNAEHRUNG -> new Stelle(2, 2);
            case SCHLAF -> new Stelle(3, 0);
            case FINANZEN -> new Stelle(4, 0);
            default -> new Stelle(0, 0);
        };
    }

    /**
     * @param geheZu  wechselt zu einem Ziel (Karten der Übersicht, Links)
     * @param tipps   bekommt die Seite des gezeigten Reiters
     */
    static ReiterSeite bauen(LebenService leben, LifestyleService lifestyle, Long profilId, Navigationsziel ziel, Supplier<Window> fenster,
                             Consumer<Navigationsziel> geheZu, Consumer<Navigationsziel> tipps) {
        return bauen(leben, lifestyle, null, profilId, ziel, fenster, geheZu, tipps);
    }

    /** Runde 9: mit der Wishlist (letzter Reiter von Finanzen); {@code wuensche} null = ohne Wishlist (schmale Tests). */
    static ReiterSeite bauen(LebenService leben, LifestyleService lifestyle, de.studienplaner.service.WunschService wuensche, Long profilId,
                             Navigationsziel ziel, Supplier<Window> fenster, Consumer<Navigationsziel> geheZu, Consumer<Navigationsziel> tipps) {
        Stelle s = reiter(ziel);
        int[] unten = {s.unten()}; // der Unterreiter des Ziels gilt nur beim ersten Aufbau; später beginnt ein Reiter vorn
        Supplier<ReiterSeite> sport = () -> new ReiterSeite(List.of(
                new ReiterSeite.Reiter(Sprache.t("Gym", "Gym"),Navigationsziel.FITNESS, () -> new FitnessAnsicht(leben, profilId, fenster)),
                new ReiterSeite.Reiter(Sprache.t("Laufen", "Running"),Navigationsziel.FITNESS, () -> new LaufAnsicht(leben, profilId)),
                new ReiterSeite.Reiter(Sprache.t("Schritte", "Steps"),Navigationsziel.FITNESS, () -> new SchritteAnsicht(lifestyle, profilId, fenster))),
                start(unten, s.oben() == 1), tipps, true);
        Supplier<ReiterSeite> gewicht = () -> new ReiterSeite(List.of(
                new ReiterSeite.Reiter(Sprache.t("Verlauf", "Trend"),Navigationsziel.GEWICHT, () -> new GewichtAnsicht(leben, lifestyle, profilId)),
                new ReiterSeite.Reiter(Sprache.t("Körper", "Body"),Navigationsziel.KOERPER, () -> new KoerperAnsicht(leben, lifestyle, profilId,
                        () -> geheZu.accept(Navigationsziel.GEWICHT))),
                new ReiterSeite.Reiter(Sprache.t("Ernährung", "Nutrition"),Navigationsziel.ERNAEHRUNG, () -> new ErnaehrungAnsicht(lifestyle, profilId,
                        () -> geheZu.accept(Navigationsziel.KOERPER)))),
                start(unten, s.oben() == 2), tipps, true);
        leben.finanzenGeoeffnet(profilId); // Runde 10 (1.3): Altbestand einmal abgleichen, bevor Zahlen gezeigt werden
        List<ReiterSeite.Reiter> finanzReiter = new java.util.ArrayList<>(List.of(
                new ReiterSeite.Reiter(Sprache.t("Einnahmen und Ausgaben", "Income and expenses"),Navigationsziel.FINANZEN, () -> new FinanzAnsicht(leben, profilId,
                        () -> geheZu.accept(Navigationsziel.ARBEIT_JOBPROFILE))),
                new ReiterSeite.Reiter(Sprache.t("Auswertung", "Analysis"),Navigationsziel.FINANZEN, () -> new FinanzAuswertung(leben, profilId)),
                new ReiterSeite.Reiter(Sprache.t("Steuern", "Taxes"),Navigationsziel.FINANZEN, () -> new FinanzSteuern(leben, profilId)), // Runde 8
                new ReiterSeite.Reiter(Sprache.t("Kredite", "Loans"),Navigationsziel.FINANZEN, () -> new FinanzPrognoseAnsicht(leben, profilId, true)),
                new ReiterSeite.Reiter(Sprache.t("Vermögensaufbau", "Wealth building"),Navigationsziel.FINANZEN, () -> new FinanzPrognoseAnsicht(leben, profilId, false))));
        if (wuensche != null) {
            // Runde 9: nach Vermögensaufbau, weil die Wishlist mit dem rechnet, was nach Fixkosten, Krediten und Sparplänen frei ist
            finanzReiter.add(new ReiterSeite.Reiter(Sprache.t("Wishlist", "Wishlist"),Navigationsziel.FINANZEN, () -> new WishlistAnsicht(wuensche, profilId)));
        }
        finanzReiter.add(new ReiterSeite.Reiter(de.studienplaner.service.VertragText.REITER, Navigationsziel.FINANZEN,
                () -> new VertragAnsicht(leben, profilId)));
        Supplier<ReiterSeite> finanzen = () -> new ReiterSeite(finanzReiter, start(unten, s.oben() == 4), tipps, true);
        List<ReiterSeite.Reiter> alle = List.of(
                new ReiterSeite.Reiter(Sprache.t("Übersicht", "Overview"),Navigationsziel.LIFESTYLE, () -> new LifestyleUebersicht(leben, lifestyle, profilId, geheZu)),
                new ReiterSeite.Reiter(Sprache.t("Sport", "Sport"),Navigationsziel.FITNESS, sport::get),
                new ReiterSeite.Reiter(Sprache.t("Gewicht", "Weight"),Navigationsziel.GEWICHT, gewicht::get),
                new ReiterSeite.Reiter(Sprache.t("Schlaf", "Sleep"),Navigationsziel.SCHLAF, () -> new SchlafAnsicht(leben, lifestyle, profilId)),
                new ReiterSeite.Reiter(Sprache.t("Finanzen", "Finances"),Navigationsziel.FINANZEN, finanzen::get));
        // Runde 10: Lifestyle ist alles oder nichts, alle Reiter gehören dazu
        return new ReiterSeite(alle, s.oben(), tipps);
    }

    private static int start(int[] unten, boolean gemeint) {
        int wert = gemeint ? unten[0] : 0;
        unten[0] = 0;
        return wert;
    }
}
