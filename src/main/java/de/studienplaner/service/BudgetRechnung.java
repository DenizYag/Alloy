package de.studienplaner.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Monatsbudget je Ausgaben-Kategorie (rein, ohne JavaFX und Spring): „ausgegeben x von y“ für jede Kategorie mit Budget. Ab 90 % ein ruhiger
 * Hinweis, über dem Budget ⚠ (Warnungen blockieren nie). Kategorien werden ohne Groß- und Kleinschreibung verglichen.
 */
public final class BudgetRechnung {

    /** Ab diesem Anteil heißt es „fast erreicht“. */
    static final BigDecimal FAST_AB = new BigDecimal("0.9");

    public enum Stufe { IM_RAHMEN, FAST, UEBER }

    public record Stand(String kategorie, BigDecimal ausgegeben, BigDecimal budget, Stufe stufe) { }

    private BudgetRechnung() {
    }

    /**
     * @param budgets  Kategorie → Monatsbudget (null oder 0 = keins), in der Reihenfolge der Anzeige
     * @param ausgaben Ausgaben des Monats je Kategorie ({@link LebenRechnung.Monat#ausgabenJeRubrik}, ohne Umbuchung und Sparen)
     */
    public static List<Stand> stand(Map<String, BigDecimal> budgets, Map<String, BigDecimal> ausgaben) {
        List<Stand> liste = new ArrayList<>();
        budgets.forEach((kategorie, budget) -> {
            if (budget == null || budget.signum() <= 0) {
                return;
            }
            BigDecimal aus = ausgaben.entrySet().stream().filter(e -> schluessel(e.getKey()).equals(schluessel(kategorie)))
                    .map(Map.Entry::getValue).reduce(BigDecimal.ZERO, BigDecimal::add);
            Stufe stufe = aus.compareTo(budget) > 0 ? Stufe.UEBER : aus.compareTo(budget.multiply(FAST_AB)) >= 0 ? Stufe.FAST : Stufe.IM_RAHMEN;
            liste.add(new Stand(kategorie, aus, budget, stufe));
        });
        return liste;
    }

    public static boolean ueberschritten(List<Stand> liste) {
        return liste.stream().anyMatch(s -> s.stufe() == Stufe.UEBER);
    }

    /** Der Schlüssel einer Kategorie (für den gespeicherten Wert und den Vergleich). */
    public static String schluessel(String kategorie) {
        return kategorie == null ? "" : kategorie.strip().toLowerCase(Locale.GERMAN);
    }

    /** Leer = gültig; null (kein Budget) ist gültig. */
    public static Optional<String> fehler(BigDecimal budget) {
        if (budget == null) {
            return Optional.empty();
        }
        if (budget.signum() <= 0) {
            return Optional.of(LohnBudgetText.BUDGET_NICHT_POSITIV);
        }
        return budget.compareTo(LebenService.BETRAG_MAX) > 0 ? Optional.of(LohnBudgetText.BUDGET_ZU_HOCH) : Optional.empty();
    }

    /** Ein kurzer Satz für „Auf einen Blick“ (die Karte trägt schon das „!“), nur wenn ein Budget überschritten ist. */
    public static Optional<String> uebersichtSatz(List<Stand> liste) {
        List<String> drueber = liste.stream().filter(s -> s.stufe() == Stufe.UEBER).map(Stand::kategorie).toList();
        return drueber.isEmpty() ? Optional.empty() : Optional.of(LohnBudgetText.budgetUeberschritten(drueber));
    }
}
