package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Der Farbvorschlag für Bereiche beim Import (rein): Schlüsselwörter im Bereichsnamen, Groß-/Kleinschreibung egal, die
 * spezifischeren zuerst. Alles andere bekommt die nächste freie Farbe nach der Palettenreihenfolge. Zwei Bereiche dürfen dieselbe
 * Farbe tragen, wenn die Schlüsselwörter es so ergeben. Nur ein Vorschlag: In der Vorschau ist die Farbe änderbar.
 */
public final class BereichsFarbVorschlag {

    // Reihenfolge = Rangfolge: "Wirtschaftsinformatik" vor "Informatik", "Wahlpflicht" vor "Wahlbereich".
    private static final List<Map.Entry<String, BereichsFarbe>> WOERTER = List.of(
            Map.entry("Wirtschaftsinformatik", BereichsFarbe.LILA),
            Map.entry("Informatik", BereichsFarbe.BLAU),
            Map.entry("Wirtschaftswissenschaft", BereichsFarbe.GRUEN),
            Map.entry("BWL", BereichsFarbe.GRUEN),
            Map.entry("Betriebswirtschaft", BereichsFarbe.GRUEN),
            Map.entry("Mathe", BereichsFarbe.GRAU),
            Map.entry("Recht", BereichsFarbe.ROT),
            Map.entry("Proseminar", BereichsFarbe.GELB),
            Map.entry("Praktikum", BereichsFarbe.ORANGE),
            Map.entry("Projekt", BereichsFarbe.ORANGE),
            Map.entry("Abschluss", BereichsFarbe.ORANGE),
            Map.entry("Wahlpflicht", BereichsFarbe.TUERKIS),
            Map.entry("Freier Wahlbereich", BereichsFarbe.ROSA),
            Map.entry("Wahlbereich", BereichsFarbe.ROSA));

    private BereichsFarbVorschlag() {
    }

    /** Die Farbe, die ein Schlüsselwort im Namen vorgibt; null, wenn keines passt. */
    public static BereichsFarbe ausSchluesselwort(String name) {
        for (Map.Entry<String, BereichsFarbe> eintrag : WOERTER) {
            if (BereichsSchluesselwort.enthaelt(name, eintrag.getKey())) {
                return eintrag.getValue();
            }
        }
        return null;
    }

    /**
     * Die Farben für alle Bereiche in der Reihenfolge der Namen: erst die Schlüsselwörter, dann bekommen die übrigen nacheinander
     * die nächste Palettenfarbe, die noch kein Bereich trägt.
     */
    public static List<BereichsFarbe> fuer(List<String> namen) {
        List<BereichsFarbe> farben = new ArrayList<>();
        List<BereichsFarbe> belegt = new ArrayList<>();
        for (String name : namen) {
            BereichsFarbe farbe = ausSchluesselwort(name);
            farben.add(farbe);
            if (farbe != null) {
                belegt.add(farbe);
            }
        }
        for (int i = 0; i < farben.size(); i++) {
            if (farben.get(i) == null) {
                BereichsFarbe frei = BereichsFarbe.naechsteFreie(belegt);
                farben.set(i, frei);
                belegt.add(frei);
            }
        }
        return farben;
    }
}
