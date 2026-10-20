package de.studienplaner.ui;

import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Die EINE Regel für die Spaltenreihenfolge aller Tabellen: Die Warnspalte (⚠) steht immer ganz links, die
 * Aktionsspalte (✎ ✕) immer ganz rechts, dazwischen bleibt die Reihenfolge der Inhaltsspalten. Die reine Regel steht in
 * {@link #reihenfolge} (getestet); {@link #ordnen} wendet sie auf eine Tabelle an. Spalten melden ihre Rolle über
 * {@link #rolleSetzen}; {@code Formularbausteine.warnSpalte} und {@code aktionsSpalte} tun das selbst.
 */
final class TabellenAufbau {

    /** Wofür eine Spalte da ist. */
    enum Rolle { WARNUNG, INHALT, AKTION }

    private static final String ROLLE = "spaltenRolle";

    private TabellenAufbau() {
    }

    /**
     * Die Spalten in der richtigen Reihenfolge: erst alle Warnspalten, dann die Inhalte, dann die Aktionen; innerhalb
     * einer Rolle bleibt die bisherige Reihenfolge.
     */
    static <T> List<T> reihenfolge(List<T> spalten, Function<T, Rolle> rolle) {
        List<T> neu = new ArrayList<>(spalten);
        neu.sort(Comparator.comparingInt(spalte -> rolle.apply(spalte).ordinal()));
        return neu;
    }

    /** Merkt sich die Rolle einer Spalte. */
    static void rolleSetzen(TableColumn<?, ?> spalte, Rolle rolle) {
        spalte.getProperties().put(ROLLE, rolle);
    }

    static Rolle rolle(TableColumn<?, ?> spalte) {
        return spalte.getProperties().get(ROLLE) instanceof Rolle r ? r : Rolle.INHALT;
    }

    /** Stellt ⚠ ganz links und die Aktionen ganz rechts; tut nichts, wenn die Tabelle schon stimmt. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void ordnen(TableView<?> tabelle) {
        List<TableColumn> aktuell = new ArrayList<>((List) tabelle.getColumns());
        List<TableColumn> neu = reihenfolge(aktuell, TabellenAufbau::rolle);
        if (!neu.equals(aktuell)) {
            ((TableView) tabelle).getColumns().setAll(neu);
        }
    }
}
