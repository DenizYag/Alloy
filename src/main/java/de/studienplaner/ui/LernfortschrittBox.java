package de.studienplaner.ui;

import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.NachholenService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Die Menü-Box "Lernfortschritt" unter der Box "Heute" in der rechten Spalte des Menüs: ein Satz zum aktiven Plan (Prozent, Stunden), die Lage von
 * heute und, wenn es welche gibt, die Zahl überfälliger Einheiten in Orange mit ⚠ (nie nur Farbe) und dem Link "Nachholen ›", der dieselbe Vorschau
 * öffnet wie der Knopf in der Karte "Heute". Der Link zum Lern-Planer steht darunter. Nur Anzeige. Sie rechnet sich selbst neu
 * ({@link #aktualisieren}), sobald sich etwas ändert ({@link Fortschrittsmelder}); die Höhe richtet sich nach dem Inhalt (höchstens etwa 160 px).
 */
final class LernfortschrittBox extends VBox {

    private final NachholenService service;
    private final Long profilId;
    private final Runnable lernplaner;
    private final Runnable nachholen;

    /**
     * @param lernplaner öffnet den Lern-Planer
     * @param nachholen  öffnet die Vorschau "Überfälliges nachholen" (dieselbe wie der Knopf in der Karte "Heute")
     */
    LernfortschrittBox(NachholenService service, Long profilId, Runnable lernplaner, Runnable nachholen) {
        super(4);
        this.service = service;
        this.profilId = profilId;
        this.lernplaner = lernplaner;
        this.nachholen = nachholen;
        getStyleClass().add("lern-box");
        setPadding(new Insets(10, 14, 10, 14));
        setMinWidth(TagesBox.BREITE);
        setPrefWidth(TagesBox.BREITE);
        setMaxWidth(TagesBox.BREITE);
        aktualisieren();
        Fortschrittsmelder.binden(this, this::aktualisieren);
    }

    /** Rechnet alles neu: Prozent und Stunden, "Heute: x von y", "⚠ n überfällig" mit dem Link "Nachholen ›". */
    void aktualisieren() {
        getChildren().clear();
        Label titel = new Label(LernHeuteText.BOX_TITEL);
        titel.getStyleClass().add("ueberschrift");
        NachholenService.Fortschritt f = service.fortschritt(profilId);
        Label plan = new Label(f.text());
        plan.setWrapText(true);
        plan.setMinHeight(Region.USE_PREF_SIZE);
        getChildren().addAll(titel, plan);
        if (f.aktiverPlan()) {
            Label heute = new Label(LernHeuteText.heuteZeile(f.heuteGeplant(), f.heuteErledigt()));
            heute.setMinHeight(Region.USE_PREF_SIZE);
            getChildren().add(heute);
        }
        if (f.ueberfaellig() > 0) {
            Label ueberfaellig = new Label("⚠ " + LernHeuteText.ueberfaelligZeile(f.ueberfaellig()));
            ueberfaellig.getStyleClass().add("lern-ueberfaellig");
            ueberfaellig.setMinWidth(Region.USE_PREF_SIZE);
            HBox zeile = new HBox(8, ueberfaellig, HilfeLink.aktion(LernHeuteText.NACHHOLEN_LINK, nachholen));
            zeile.setAlignment(Pos.CENTER_LEFT);
            getChildren().add(zeile);
        }
        getChildren().add(HilfeLink.aktion(LernHeuteText.BOX_OEFFNEN, lernplaner));
    }

    // ---------- für Tests ----------

    /** Der Link "Nachholen ›" (null, wenn nichts überfällig ist). */
    Hyperlink nachholenLinkFuerTest() {
        return lookupAll(".hyperlink").stream().filter(n -> n instanceof Hyperlink h && LernHeuteText.NACHHOLEN_LINK.equals(h.getText()))
                .map(n -> (Hyperlink) n).findFirst().orElse(null);
    }

    /** Alle Texte der Box, zeilenweise (Labels und Links), für Tests. */
    java.util.List<String> texteFuerTest() {
        java.util.List<String> texte = new java.util.ArrayList<>();
        for (javafx.scene.Node n : lookupAll(".label")) {
            if (n instanceof Label l && l.getText() != null && !l.getText().isEmpty()) {
                texte.add(l.getText());
            }
        }
        return texte;
    }
}
