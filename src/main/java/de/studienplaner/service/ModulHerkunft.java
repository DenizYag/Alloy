package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Reine Regel (ohne Datenbank): Woher stammt der Wert eines Modulfelds? Beim Anlegen sind alle gesetzten Felder MANUELL (oder
 * die vorgeschlagene Herkunft). Beim Ändern wird nur ein Feld, dessen Wert sich ändert, zu MANUELL (bzw. zur Herkunft des
 * Vorschlags); unveränderte Felder behalten ihre Herkunft; ein geleertes Feld hat keine Herkunft mehr.
 */
public final class ModulHerkunft {

    private ModulHerkunft() {
    }

    /**
     * @param alteWerte    die gesetzten Werte vor der Änderung (leer beim Anlegen)
     * @param neueWerte    die gesetzten Werte nach der Änderung
     * @param alteHerkunft die bisherige Herkunft
     * @param vorschlaege  Herkunft, die für geänderte Felder statt MANUELL gilt (darf null sein)
     */
    public static Map<ModulFeld, Herkunft> aktualisieren(Map<ModulFeld, Object> alteWerte, Map<ModulFeld, Object> neueWerte,
                                                         Map<ModulFeld, Herkunft> alteHerkunft,
                                                         Map<ModulFeld, Herkunft> vorschlaege) {
        Map<ModulFeld, Herkunft> neu = new EnumMap<>(ModulFeld.class);
        for (Map.Entry<ModulFeld, Object> eintrag : neueWerte.entrySet()) {
            ModulFeld feld = eintrag.getKey();
            if (gleich(alteWerte.get(feld), eintrag.getValue())) {
                neu.put(feld, alteHerkunft.getOrDefault(feld, Herkunft.MANUELL));
            } else {
                neu.put(feld, vorschlaege != null && vorschlaege.containsKey(feld) ? vorschlaege.get(feld) : Herkunft.MANUELL);
            }
        }
        return neu;
    }

    private static boolean gleich(Object a, Object b) {
        if (a instanceof BigDecimal x && b instanceof BigDecimal y) {
            return x.compareTo(y) == 0;
        }
        return Objects.equals(a, b);
    }
}
