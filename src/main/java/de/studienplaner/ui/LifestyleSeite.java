package de.studienplaner.ui;

import de.studienplaner.service.LebenService;
import de.studienplaner.service.LifestyleService;
import de.studienplaner.service.Navigationsziel;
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
                new ReiterSeite.Reiter("Gym", Navigationsziel.FITNESS, () -> new FitnessAnsicht(leben, profilId, fenster)),
                new ReiterSeite.Reiter("Laufen", Navigationsziel.FITNESS, () -> new LaufAnsicht(leben, profilId)),
                new ReiterSeite.Reiter("Schritte", Navigationsziel.FITNESS, () -> new SchritteAnsicht(lifestyle, profilId, fenster))),
                start(unten, s.oben() == 1), tipps, true);
        Supplier<ReiterSeite> gewicht = () -> new ReiterSeite(List.of(
                new ReiterSeite.Reiter("Verlauf", Navigationsziel.GEWICHT, () -> new GewichtAnsicht(leben, lifestyle, profilId)),
                new ReiterSeite.Reiter("Körper", Navigationsziel.KOERPER, () -> new KoerperAnsicht(leben, lifestyle, profilId,
                        () -> geheZu.accept(Navigationsziel.GEWICHT))),
                new ReiterSeite.Reiter("Ernährung", Navigationsziel.ERNAEHRUNG, () -> new ErnaehrungAnsicht(lifestyle, profilId,
                        () -> geheZu.accept(Navigationsziel.KOERPER)))),
                start(unten, s.oben() == 2), tipps, true);
        List<ReiterSeite.Reiter> finanzReiter = new java.util.ArrayList<>(List.of(
                new ReiterSeite.Reiter("Einnahmen und Ausgaben", Navigationsziel.FINANZEN, () -> new FinanzAnsicht(leben, profilId)),
                new ReiterSeite.Reiter("Auswertung", Navigationsziel.FINANZEN, () -> new FinanzAuswertung(leben, profilId)),
                new ReiterSeite.Reiter("Steuern", Navigationsziel.FINANZEN, () -> new FinanzSteuern(leben, profilId)), // Runde 8
                new ReiterSeite.Reiter("Kredite", Navigationsziel.FINANZEN, () -> new FinanzPrognoseAnsicht(leben, profilId, true)),
                new ReiterSeite.Reiter("Vermögensaufbau", Navigationsziel.FINANZEN, () -> new FinanzPrognoseAnsicht(leben, profilId, false))));
        if (wuensche != null) {
            // Runde 9: nach Vermögensaufbau, weil die Wishlist mit dem rechnet, was nach Fixkosten, Krediten und Sparplänen frei ist
            finanzReiter.add(new ReiterSeite.Reiter("Wishlist", Navigationsziel.FINANZEN, () -> new WishlistAnsicht(wuensche, profilId)));
        }
        Supplier<ReiterSeite> finanzen = () -> new ReiterSeite(finanzReiter, start(unten, s.oben() == 4), tipps, true);
        List<ReiterSeite.Reiter> alle = List.of(
                new ReiterSeite.Reiter("Übersicht", Navigationsziel.LIFESTYLE, () -> new LifestyleUebersicht(leben, lifestyle, profilId, geheZu)),
                new ReiterSeite.Reiter("Sport", Navigationsziel.FITNESS, sport::get),
                new ReiterSeite.Reiter("Gewicht", Navigationsziel.GEWICHT, gewicht::get),
                new ReiterSeite.Reiter("Schlaf", Navigationsziel.SCHLAF, () -> new SchlafAnsicht(leben, lifestyle, profilId)),
                new ReiterSeite.Reiter("Finanzen", Navigationsziel.FINANZEN, finanzen::get));
        // Runde 9: Reiter ausgeschalteter Teile (Sport, Gewicht, Schlaf, Finanzen) fehlen; der gewünschte Reiter bleibt gewählt
        List<ReiterSeite.Reiter> sichtbar = alle.stream().filter(r -> de.studienplaner.service.AppBereiche.sichtbar(r.ziel())).toList();
        return new ReiterSeite(sichtbar, Math.max(0, sichtbar.indexOf(alle.get(s.oben()))), tipps);
    }

    private static int start(int[] unten, boolean gemeint) {
        int wert = gemeint ? unten[0] : 0;
        unten[0] = 0;
        return wert;
    }
}
