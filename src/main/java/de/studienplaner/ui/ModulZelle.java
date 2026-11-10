package de.studienplaner.ui;

import de.studienplaner.service.ModulAnzeige;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;

import java.util.Map;
import java.util.function.Function;

/**
 * Die Zelle der Spalte "Modul": das Kürzel (das eigene aus dem Modul-Formular, sonst das berechnete, {@link de.studienplaner.service.ModulKuerzel}),
 * sonst der Name; der Tooltip nennt den vollen Namen.
 */
final class ModulZelle<S> extends TableCell<S, ModulAnzeige> {

    /** Eine fertige Spalte "Modul" (Titel aus {@code kopf}); {@code anzeige} liest Kürzel und Name der Zeile. */
    static <S> TableColumn<S, ModulAnzeige> spalte(String kopf, Function<S, ModulAnzeige> anzeige) {
        TableColumn<S, ModulAnzeige> spalte = new TableColumn<>(kopf);
        spalte.setSortable(false);
        spalte.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(anzeige.apply(z.getValue())));
        spalte.setCellFactory(s -> new ModulZelle<>());
        return spalte;
    }

    /** Wie oben; {@code namen} ist {@code ModulService#anzeigeNamen} (Kürzel, sonst Name), die Zeile liefert Id und vollen Namen. */
    static <S> TableColumn<S, ModulAnzeige> spalte(String kopf, Map<Long, String> namen, Function<S, Long> id, Function<S, String> name) {
        return spalte(kopf, z -> ModulAnzeige.von(name.apply(z), namen.get(id.apply(z))));
    }

    @Override
    protected void updateItem(ModulAnzeige anzeige, boolean leer) {
        super.updateItem(anzeige, leer);
        setText(leer || anzeige == null ? null : anzeige.text());
        // Der Tooltip nennt den vollen Namen, aber nur, wenn die Zelle ihn nicht schon zeigt (kein Tooltip bei "–" oder gleichem Text).
        boolean tipp = !leer && anzeige != null && anzeige.name() != null && !anzeige.name().isBlank()
                && !anzeige.name().equals(anzeige.text()) && !"–".equals(anzeige.name());
        setTooltip(tipp ? TooltipFabrik.geteilt(anzeige.name()) : null);
    }
}
