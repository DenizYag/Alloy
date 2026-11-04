package de.studienplaner.ui;

import de.studienplaner.service.DatumsAnzeige;
import de.studienplaner.service.SemesterDatum;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.input.MouseEvent;

import java.time.LocalDate;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Die EINE Stelle für den Auswahlkalender der Prüfungstermine (Import, Versuch-Formular, Doppelklick-Editor): Er öffnet im Monat des ersten
 * erlaubten Tages der Prüfungsphase, auch wenn der Wert leer ist oder außerhalb liegt. Beim Öffnen steht kurz dieser Tag als Wert (der Kalender
 * zeigt dann den Monat); schließt man ohne Klick auf einen Tag, kommt der vorherige Wert (auch leer) zurück, es wird nie ein Wert gesetzt.
 */
final class PhasenWahl {

    private final DatePicker feld;
    private boolean vorlaeufig;
    private boolean tagGeklickt;
    private LocalDate vorherigerWert;

    private PhasenWahl(DatePicker feld, Supplier<SemesterDatum.Pruefungsphase> phase) {
        this.feld = feld;
        feld.showingProperty().addListener((o, vorher, jetzt) -> {
            if (jetzt) {
                tagGeklickt = false;
                SemesterDatum.Pruefungsphase p = phase.get();
                LocalDate wert = feld.getValue();
                LocalDate start = DatumsAnzeige.startTag(wert, p);
                if (p != null && !Objects.equals(start, wert)) {
                    vorherigerWert = wert;
                    vorlaeufig = true;
                    feld.setValue(start);
                }
            } else if (vorlaeufig) {
                vorlaeufig = false;
                if (!tagGeklickt) {
                    feld.setValue(vorherigerWert);
                    feld.getEditor().setText(vorherigerWert == null ? "" : Datumsformat.datum(vorherigerWert));
                }
            }
        });
    }

    static PhasenWahl einrichten(DatePicker feld, Supplier<SemesterDatum.Pruefungsphase> phase) {
        return new PhasenWahl(feld, phase);
    }

    /** Merkt den Klick auf einen Tag (damit das Schließen den Wert behält); für jede Tageszelle des Kalenders. */
    DateCell tagMerken(DateCell zelle) {
        zelle.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> tagGeklickt = true);
        return zelle;
    }

    /** Der Kalender zeigt gerade nur den Monat an (der Wert ist nicht die Wahl des Nutzers). */
    boolean vorlaeufig() {
        return vorlaeufig;
    }

    boolean tagGeklickt() {
        return tagGeklickt;
    }

    DatePicker feld() {
        return feld;
    }
}
