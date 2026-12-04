package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.BereichStatistik;
import de.studienplaner.service.Statistik;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ScrollPane.ScrollBarPolicy;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Rechter Bereich im Planer: zeigt das fertige DTO Statistik an.
 * <p>
 * Hier wird nichts berechnet. Alle Zahlen (CP, Schnitt, Prozent, "erfüllt") kommen aus dem
 * StatistikService. Die Klasse wandelt sie nur in Text und Balken um.
 * Abschnitt 4 ("Gewähltes Semester") bekommt seine Zahlen von der PlanerSeite: aus dem Semesterknoten des
 * PlanerService, der sie aus dem StatistikService übernimmt (dieselben Zahlen wie im Semesterbaum).
 */
class PlanerStatistik extends ScrollPane {

    // Layout im Planer: Statistik ca. 220 px (min 200, max 250), die Mitte wächst.
    private static final double BREITE = 220;
    private static final double MIN_BREITE = 200;
    private static final double MAX_BREITE = 250;

    // Abschnitte 1 bis 3: werden bei jedem anzeigen(...) neu gefüllt.
    private final VBox inhalt = new VBox(8);
    // Abschnitt 4: eigener Platz, damit ein Knotenwechsel nur ihn ändert.
    private final VBox eingeplantKopf = Formularbausteine.abschnittskopf(Sprache.t("Gewähltes Semester", "Selected semester"));
    private final Label eingeplant = new Label();
    // Runde 15: „Rückblick ›“ an einem abgeschlossenen Semester (öffnet den Semester-Rückblick)
    private final javafx.scene.control.Hyperlink rueckblick = HilfeLink.aktion(de.studienplaner.service.SemesterRueckblickText.LINK, () -> { });
    private final VBox semesterAbschnitt = new VBox(4, eingeplantKopf, eingeplant, rueckblick);

    PlanerStatistik() {
        VBox rahmen = new VBox(8, ueberschrift(Sprache.t("Statistik", "Statistics")), inhalt, semesterAbschnitt);
        rahmen.setPadding(new Insets(10));
        rahmen.setStyle("-fx-font-size: 12px;");
        getStyleClass().add(Leerklick.INHALTSFELD);
        setContent(rahmen);
        // fitToWidth: Der Inhalt ist so breit wie die ScrollPane, die Balken füllen die Breite.
        setFitToWidth(true);
        setPrefWidth(BREITE);
        setMinWidth(MIN_BREITE);
        setMaxWidth(MAX_BREITE);
        // Kein waagerechtes Scrollen: Alles passt in die Breite, Texte brechen um.
        setHbarPolicy(ScrollBarPolicy.NEVER);
        eingeplant.setWrapText(true);
        sichtbar(semesterAbschnitt, false);
        rueckblick.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.SemesterRueckblickText.LINK_TIPP));
        sichtbar(rueckblick, false);
    }

    /** Runde 15: der Link „Rückblick ›“ unter „Gewähltes Semester“; null = keiner (aktuelles oder künftiges Semester). */
    void rueckblickSetzen(Runnable oeffnen) {
        rueckblick.setOnAction(e -> {
            if (oeffnen != null) {
                oeffnen.run();
            }
        });
        sichtbar(rueckblick, oeffnen != null);
    }

    /** Abschnitte 1 bis 3 aus dem DTO neu aufbauen. */
    void anzeigen(Statistik statistik) {
        inhalt.getChildren().clear();
        if (!statistik.hatDaten()) {
            inhalt.getChildren().add(umbruch(Sprache.t("Noch keine Daten.", "No data yet.")));
            return;
        }

        // 1. Gesamtfortschritt
        inhalt.getChildren().addAll(Formularbausteine.abschnittskopf(Sprache.t("Gesamtfortschritt", "Overall progress")),
                balken(statistik.fortschrittProzent()),
                umbruch(statistik.erreichteCp() + Sprache.t(" von ", " of ") + statistik.gesamtCp() + " " + Leistungseinheit.name()));

        // 2. Notendurchschnitt; null heißt: noch keine Note
        // Zwei Stellen wie in der PO; der Service hat schon gekürzt, hier wird nur formatiert.
        Label schnitt = umbruch(statistik.notenschnitt() == null
                ? "–" : "Ø " + Notenformat.formatierenZweiStellen(statistik.notenschnitt()));
        schnitt.setTooltip(TooltipFabrik.geteilt(Sprache.t("Nur Module mit Note, nach Leistungspunkten gewichtet, weitere "
                + "Stellen ohne Rundung gestrichen (PO § 15). Module mit B zählen nicht mit.",
                "Only modules with a grade, weighted by credit points, further "
                + "decimals cut off without rounding (exam regulations § 15). Modules marked P are not counted.")));
        inhalt.getChildren().addAll(Formularbausteine.abschnittskopf(Sprache.t("Notendurchschnitt", "Grade average")), schnitt);

        // 3. Modulbereiche
        if (!statistik.bereiche().isEmpty()) {
            inhalt.getChildren().addAll(Formularbausteine.abschnittskopf(Sprache.t("Modulbereiche", "Module areas")));
            for (BereichStatistik bereich : statistik.bereiche()) {
                inhalt.getChildren().add(bereichZeile(bereich));
            }
        }
    }

    /**
     * Abschnitt 4: geplante CP des gewählten Semesters; null = ausblenden
     * (bei "Nicht eingeplant", der Wurzel oder einem leeren Profil).
     */
    void semesterAnzeigen(String semesterName, Integer geplanteCp, Integer bestandeneCp) {
        boolean zeigen = geplanteCp != null;
        sichtbar(semesterAbschnitt, zeigen);
        if (zeigen) {
            Formularbausteine.abschnittskopfText(eingeplantKopf, semesterName);
            // Beide Summen rechnet der StatistikService (über den Semesterknoten des PlanerService); hier nur Text.
            eingeplant.setText(Sprache.t("Eingeplant: ", "Planned: ") + geplanteCp + " " + Leistungseinheit.name()
                    + Sprache.t(" · Bestanden: ", " · Passed: ") + bestandeneCp + " " + Leistungseinheit.name());
        }
    }

    /** Name als Bereichs-Chip (mit ✓), Balken, "x von y CP" und ggf. "x von y Modulen". */
    private VBox bereichZeile(BereichStatistik bereich) {
        HBox name = new HBox(6, BereichsChip.neu(bereich.name(), bereich.farbe()));
        name.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        if (bereich.erfuellt()) {
            name.getChildren().add(new Label(Symbole.ERLEDIGT));
        }
        // Pflichtbereich mit fehlenden Modulen: großes ⚠ vor dem Namen, Tooltip mit dem Text vom Service.
        if (bereich.warnung() != null) {
            Label warn = new Label(Symbole.WARNUNG);
            warn.setStyle(Formularbausteine.WARN_STIL);
            warn.setTooltip(Formularbausteine.warnTooltip(bereich.warnung()));
            name.getChildren().add(0, warn);
        }
        VBox zeile = new VBox(3, name, balken(bereich.fortschrittProzent()),
                umbruch(bereich.erreichteCp() + Sprache.t(" von ", " of ") + bereich.mindestCp() + " " + Leistungseinheit.name()));
        String module = modulText(bereich);
        if (module != null) {
            zeile.getChildren().add(umbruch(module));
        }
        return zeile;
    }

    /** "2 von 3 Modulen", "2 von 3–5 Modulen", "2 von max. 5 Modulen"; null ohne Vorgabe. */
    private static String modulText(BereichStatistik bereich) {
        Integer min = bereich.mindestModule();
        Integer max = bereich.maximalModule();
        String ziel;
        if (min != null && max != null) {
            ziel = min + "–" + max;
        } else if (min != null) {
            ziel = String.valueOf(min);
        } else if (max != null) {
            ziel = Sprache.t("max. ", "max. ") + max;
        } else {
            return null;
        }
        return bereich.bestandeneModule() + Sprache.t(" von ", " of ") + ziel + Sprache.t(" Modulen", " modules");
    }

    /** Label, dessen Text umbricht, statt über den Rand zu laufen. */
    private static Label umbruch(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        return label;
    }

    /** ProgressBar erwartet 0 bis 1, der Service liefert 0 bis 100. */
    private static ProgressBar balken(double prozent) {
        ProgressBar balken = new ProgressBar(prozent / 100.0);
        balken.setMaxWidth(Double.MAX_VALUE);
        return balken;
    }

    /** Etwas Luft zwischen den Abschnitten. */
    private static Region abstand() {
        Region region = new Region();
        region.setMinHeight(6);
        return region;
    }
}
