package de.studienplaner.ui;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.service.MaterialplanSperre;
import de.studienplaner.service.MaterialplanText;
import javafx.scene.control.Hyperlink;

/**
 * Der Link "Materialplan ›" eines Moduls, überall gleich (Modul-Panel, Lern-Planer Schritt 1): bei einem offenen Modul öffnet er den Plan,
 * sonst ist er grau und klickbar und zeigt eine Blase ({@link MaterialplanSperre}); bei einem nicht bestandenen Modul steht darin der Link
 * "Versuch planen ›" (Versuchsseite des Moduls, wenn {@code versuchPlanen} gesetzt ist).
 */
final class MaterialplanLink {

    private MaterialplanLink() {
    }

    static Hyperlink neu(ModulStatus status, Runnable oeffnen, Runnable versuchPlanen) {
        MaterialplanSperre.Zustand zustand = MaterialplanSperre.von(status);
        return switch (zustand) {
            case ERLAUBT -> HilfeLink.aktion(MaterialplanText.LINK, oeffnen);
            case BESTANDEN -> HilfeLink.gesperrt(MaterialplanText.LINK, MaterialplanSperre.grund(zustand));
            case NICHT_BESTANDEN -> HilfeLink.gesperrt(MaterialplanText.LINK, MaterialplanSperre.grund(zustand),
                    MaterialplanText.VERSUCH_PLANEN, versuchPlanen);
        };
    }
}
