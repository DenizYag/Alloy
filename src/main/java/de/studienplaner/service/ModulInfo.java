package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

/**
 * Die weiteren Angaben eines Moduls (alle optional, null = nicht angegeben). Der Service prüft sie; die Herkunft je Feld
 * ({@link ModulHerkunft}) hängt an den Werten.
 *
 * @param pruefungVonMin Minuten; nur "von" bedeutet genau diese Dauer
 * @param praesenzStunden in Stunden (das Formular rechnet SWS × 14; 0 ist ein echter Wert)
 */
public record ModulInfo(
        String kuerzel,
        String studienleistung,
        Pruefungsform pruefungsform,
        String pruefungsformText,
        Integer pruefungVonMin,
        Integer pruefungBisMin,
        Boolean muendlichMoeglich,
        String benotung,
        BigDecimal uebungsCp,
        Integer praesenzStunden,
        Integer selbststudiumStunden,
        Integer eigenerLernaufwandStunden) {

    /** Nichts angegeben. */
    public static final ModulInfo LEER = new ModulInfo(null, null, null, null, null, null, null, null, null, null, null, null);

    /** Die Angaben des Moduls (innerhalb der Transaktion lesen). */
    public static ModulInfo von(Modul m) {
        return new ModulInfo(m.getKuerzel(), m.getStudienleistung(), m.getPruefungsform(), m.getPruefungsformText(),
                m.getPruefungVonMin(), m.getPruefungBisMin(), m.getMuendlichMoeglich(), m.getBenotung(), m.getUebungsCp(),
                m.getPraesenzStunden(), m.getSelbststudiumStunden(), m.getEigenerLernaufwandStunden());
    }

    /**
     * Die gesetzten Werte je Feld (leere Felder fehlen) für die Herkunft: Zwei Werte, die nur zusammen ein Feld ergeben
     * (Prüfungsform und Freitext, von und bis), stehen als ein Text.
     */
    public Map<ModulFeld, Object> werte(Semesterlage lage) {
        Map<ModulFeld, Object> werte = new EnumMap<>(ModulFeld.class);
        setzen(werte, ModulFeld.KUERZEL, kuerzel);
        if (lage != null && lage != Semesterlage.UNBEKANNT) {
            werte.put(ModulFeld.SEMESTERLAGE, lage);
        }
        setzen(werte, ModulFeld.STUDIENLEISTUNG, studienleistung);
        if (pruefungsform != null) {
            werte.put(ModulFeld.PRUEFUNGSFORM, pruefungsform + "|" + (pruefungsformText == null ? "" : pruefungsformText));
        }
        if (pruefungVonMin != null || pruefungBisMin != null) {
            werte.put(ModulFeld.PRUEFUNGSDAUER, pruefungVonMin + "-" + pruefungBisMin);
        }
        setzen(werte, ModulFeld.MUENDLICH_MOEGLICH, muendlichMoeglich);
        setzen(werte, ModulFeld.BENOTUNG, benotung);
        setzen(werte, ModulFeld.UEBUNGS_CP, uebungsCp);
        setzen(werte, ModulFeld.PRAESENZ, praesenzStunden);
        setzen(werte, ModulFeld.SELBSTSTUDIUM, selbststudiumStunden);
        setzen(werte, ModulFeld.EIGENER_LERNAUFWAND, eigenerLernaufwandStunden);
        return werte;
    }

    private static void setzen(Map<ModulFeld, Object> werte, ModulFeld feld, Object wert) {
        if (wert != null) {
            werte.put(feld, wert);
        }
    }
}
