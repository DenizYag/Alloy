package de.studienplaner.ui;

import de.studienplaner.service.BereichStatistik;
import de.studienplaner.service.Statistik;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Rechter Bereich im Planer: zeigt das fertige DTO Statistik an.
 * <p>
 * Hier wird nichts berechnet. Alle Zahlen (CP, Schnitt, Prozent, "erfüllt") kommen aus dem
 * StatistikService. Die Klasse wandelt sie nur in Text und Balken um.
 * Nur Abschnitt 4 ("Eingeplant") bekommt seine Zahl von der PlanerSeite (Summe der ModulZeilen,
 * wie im Semesterbaum).
 */
class PlanerStatistik extends ScrollPane {

    private static final double BREITE = 280;

    // Abschnitte 1 bis 3: werden bei jedem anzeigen(...) neu gefüllt.
    private final VBox inhalt = new VBox(8);
    // Abschnitt 4: eigener Platz, damit ein Knotenwechsel nur ihn ändert.
    private final Label eingeplantTitel = abschnittTitel("Gewähltes Semester");
    private final Label eingeplant = new Label();
    private final VBox semesterAbschnitt = new VBox(4, eingeplantTitel, eingeplant);

    PlanerStatistik() {
        VBox rahmen = new VBox(12, ueberschrift("Statistik"), inhalt, semesterAbschnitt);
        rahmen.setPadding(new Insets(15));
        setContent(rahmen);
        // fitToWidth: Der Inhalt ist so breit wie die ScrollPane, die Balken füllen die Breite.
        setFitToWidth(true);
        setPrefWidth(BREITE);
        setMinWidth(BREITE);
        sichtbar(semesterAbschnitt, false);
    }

    /** Abschnitte 1 bis 3 aus dem DTO neu aufbauen. */
    void anzeigen(Statistik statistik) {
        inhalt.getChildren().clear();
        if (!statistik.hatDaten()) {
            inhalt.getChildren().add(new Label("Noch keine Daten."));
            return;
        }

        // 1. Gesamtfortschritt
        inhalt.getChildren().addAll(abschnittTitel("Gesamtfortschritt"),
                balken(statistik.fortschrittProzent()),
                new Label(statistik.erreichteCp() + " von " + statistik.gesamtCp() + " CP"));

        // 2. Notendurchschnitt; null heißt: noch keine Note
        // Zwei Stellen wie in der PO; der Service hat schon gekürzt, hier wird nur formatiert.
        Label schnitt = new Label(statistik.notenschnitt() == null
                ? "–" : "Ø " + Notenformat.formatierenZweiStellen(statistik.notenschnitt()));
        schnitt.setTooltip(new Tooltip("Nur Module mit Note, nach Leistungspunkten gewichtet, weitere "
                + "Stellen ohne Rundung gestrichen (PO § 15). Module mit B zählen nicht mit."));
        inhalt.getChildren().addAll(abstand(), abschnittTitel("Notendurchschnitt"), schnitt);

        // 3. Modulbereiche
        if (!statistik.bereiche().isEmpty()) {
            inhalt.getChildren().addAll(abstand(), abschnittTitel("Modulbereiche"));
            for (BereichStatistik bereich : statistik.bereiche()) {
                inhalt.getChildren().add(bereichZeile(bereich));
            }
        }
    }

    /**
     * Abschnitt 4: geplante CP des gewählten Semesters; null = ausblenden
     * (bei "Nicht eingeplant", der Wurzel oder einem leeren Profil).
     */
    void semesterAnzeigen(String semesterName, Integer geplanteCp) {
        boolean zeigen = geplanteCp != null;
        sichtbar(semesterAbschnitt, zeigen);
        if (zeigen) {
            eingeplantTitel.setText(semesterName);
            eingeplant.setText("Eingeplant: " + geplanteCp + " CP");
        }
    }

    /** Name mit ✓, Balken, "x von y CP" und ggf. "x von y Modulen". */
    private VBox bereichZeile(BereichStatistik bereich) {
        Label name = new Label(bereich.name() + (bereich.erfuellt() ? "  ✓" : ""));
        name.setWrapText(true);
        VBox zeile = new VBox(3, name, balken(bereich.fortschrittProzent()),
                new Label(bereich.erreichteCp() + " von " + bereich.mindestCp() + " CP"));
        String module = modulText(bereich);
        if (module != null) {
            zeile.getChildren().add(new Label(module));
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
            ziel = "max. " + max;
        } else {
            return null;
        }
        return bereich.bestandeneModule() + " von " + ziel + " Modulen";
    }

    /** ProgressBar erwartet 0 bis 1, der Service liefert 0 bis 100. */
    private static ProgressBar balken(double prozent) {
        ProgressBar balken = new ProgressBar(prozent / 100.0);
        balken.setMaxWidth(Double.MAX_VALUE);
        return balken;
    }

    /** Fett, normale Schriftgröße (wie die Formular-Überschriften). */
    private static Label abschnittTitel(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-weight: bold;");
        return label;
    }

    /** Etwas Luft zwischen den Abschnitten. */
    private static Region abstand() {
        Region region = new Region();
        region.setMinHeight(6);
        return region;
    }
}
