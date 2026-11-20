package de.studienplaner.ui;

import de.studienplaner.service.SemesterplanDaten;
import de.studienplaner.service.SemesterplanText;
import javafx.scene.control.Slider;
import javafx.util.StringConverter;

import java.util.function.IntConsumer;

/** Schieberegler für die Wichtigkeit eines Zeitwunsches: links Egal, Mitte Nett, rechts Wichtig (rastet ein). */
final class PrioRegler extends Slider {

    static final double BREITE = 160;

    PrioRegler(int wert, IntConsumer geaendert) {
        super(SemesterplanDaten.EGAL, SemesterplanDaten.WICHTIG, wert);
        setMajorTickUnit(1);
        setMinorTickCount(0);
        setSnapToTicks(true);
        setShowTickMarks(true);
        setShowTickLabels(true);
        setBlockIncrement(1);
        setLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Double d) {
                return SemesterplanText.prio((int) Math.round(d));
            }

            @Override
            public Double fromString(String s) {
                return 0.0;
            }
        });
        setPrefWidth(BREITE);
        setMinWidth(BREITE);
        valueProperty().addListener((o, alt, neu) -> {
            long gerundet = Math.round(neu.doubleValue());
            if (gerundet != neu.doubleValue()) {
                setValue(gerundet); // beim Ziehen auf die Stufe springen
                return;
            }
            geaendert.accept((int) gerundet);
        });
    }

    int prio() {
        return (int) Math.round(getValue());
    }
}
