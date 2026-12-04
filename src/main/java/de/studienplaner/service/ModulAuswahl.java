package de.studienplaner.service;

import java.util.List;

/**
 * Reine Logik (ohne Datenbank, ohne JavaFX): Welche Module darf das Kalender-Formular zur Auswahl anbieten? Bestandene
 * (abgeschlossene) Module sind nicht mehr wählbar; es erscheinen nur Module, die noch nicht bestanden sind (offene
 * Versuche oder noch kein Versuch). Gibt es keins, steht im Feld "Keine offenen Module.". Ein vorhandener Eintrag zu einem
 * inzwischen bestandenen Modul bleibt bestehen und bearbeitbar: Sein Modul bleibt sichtbar, ist aber nicht änderbar
 * (Tooltip "Dieses Modul ist bestanden."). Der Service lehnt neue oder geänderte Einträge zu einem bestandenen Modul ab
 * (KalenderService, "Dieses Modul ist bereits bestanden.").
 */
public final class ModulAuswahl {

    public static final String KEINE_OFFENEN = Sprache.t("Keine offenen Module.", "No open modules.");
    public static final String BESTANDEN_GRUND = Sprache.t("Dieses Modul ist bestanden.", "This module is passed.");
    public static final String BEREITS_BESTANDEN = Sprache.t("Dieses Modul ist bereits bestanden.", "This module is already passed.");

    private ModulAuswahl() {
    }

    /** Ein Modul der Auswahl. */
    public record Modul(Long id, String name, boolean bestanden) {
    }

    /**
     * @param module   die anzubietenden Module in der Reihenfolge der Eingabe
     * @param gesperrt das Modul des bearbeiteten Eintrags ist bestanden: Das Feld zeigt es, ist aber nicht änderbar
     * @param hinweis  "Keine offenen Module.", wenn nichts wählbar ist; sonst null
     */
    public record Ergebnis(List<Modul> module, boolean gesperrt, String hinweis) {
    }

    /**
     * @param alle    alle Module des Profils
     * @param aktuell Modul des bearbeiteten Eintrags; null beim Anlegen oder ohne Modul
     */
    public static Ergebnis fuer(List<Modul> alle, Long aktuell) {
        List<Modul> offene = alle.stream().filter(m -> !m.bestanden()).toList();
        Modul eigenes = aktuell == null ? null : alle.stream().filter(m -> aktuell.equals(m.id())).findFirst().orElse(null);
        if (eigenes != null && eigenes.bestanden()) {
            // Das bestandene Modul des Eintrags bleibt sichtbar (und nur das), das Feld ist gesperrt.
            return new Ergebnis(List.of(eigenes), true, null);
        }
        return new Ergebnis(offene, false, offene.isEmpty() ? KEINE_OFFENEN : null);
    }
}
