package de.studienplaner.service;

import de.studienplaner.model.Wertung;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Was der Nutzer in der Vorschau geändert hat (veränderlich, rein): abgewählte Bereiche und Module, gewählte Farbe und Wertung,
 * geänderte Kürzel. Ohne Änderung gilt der Vorschlag. Bereiche heißen nach ihrer Nummer in der Vorschau, Module nach ihrer Id.
 */
public final class ImportAuswahl {

    private final Set<Integer> abgewaehlteBereiche = new HashSet<>();
    private final Set<Integer> abgewaehlteModule = new HashSet<>();
    private final Map<Integer, BereichsFarbe> farben = new HashMap<>();
    private final Map<Integer, Wertung> wertungen = new HashMap<>();
    private final Map<Integer, String> kuerzel = new HashMap<>();
    private final Map<Integer, Integer> bereichJeModul = new HashMap<>();
    private boolean ergebnisseUebernehmen = true;

    public void bereichWaehlen(int bereich, boolean gewaehlt) {
        schalten(abgewaehlteBereiche, bereich, gewaehlt);
    }

    public void modulWaehlen(int modul, boolean gewaehlt) {
        schalten(abgewaehlteModule, modul, gewaehlt);
    }

    public boolean bereichGewaehlt(int bereich) {
        return !abgewaehlteBereiche.contains(bereich);
    }

    public boolean modulGewaehlt(int modul) {
        return !abgewaehlteModule.contains(modul);
    }

    public void farbeSetzen(int bereich, BereichsFarbe farbe) {
        farben.put(bereich, farbe);
    }

    public void wertungSetzen(int bereich, Wertung wertung) {
        wertungen.put(bereich, wertung);
    }

    /** Ein leerer Text nimmt die Änderung zurück (dann gilt wieder das Kürzel der Vorschau). */
    public void kuerzelSetzen(int modul, String text) {
        if (text == null || text.isBlank()) {
            kuerzel.remove(modul);
        } else {
            kuerzel.put(modul, text.strip());
        }
    }

    /** Das Modul gehört in diesen Bereich (zum Beispiel aus "Nicht zugeordnet" in einen echten Bereich). */
    public void modulBereichSetzen(int modul, int bereich) {
        bereichJeModul.put(modul, bereich);
    }

    /** Der gewählte Bereich des Moduls, sonst der Vorschlag. */
    public int bereich(int modul, int vorschlag) {
        return bereichJeModul.getOrDefault(modul, vorschlag);
    }

    /** Ergebnisse (bestanden, Note) übernehmen; ohne sie entstehen keine Versuche und keine nachgetragenen Module. */
    public void ergebnisseUebernehmen(boolean uebernehmen) {
        this.ergebnisseUebernehmen = uebernehmen;
    }

    public boolean ergebnisseUebernehmen() {
        return ergebnisseUebernehmen;
    }

    public BereichsFarbe farbe(int bereich, BereichsFarbe vorschlag) {
        return farben.getOrDefault(bereich, vorschlag);
    }

    public Wertung wertung(int bereich, Wertung vorschlag) {
        return wertungen.getOrDefault(bereich, vorschlag);
    }

    public String kuerzel(int modul, String vorschlag) {
        return kuerzel.getOrDefault(modul, vorschlag);
    }

    public boolean kuerzelGeaendert(int modul) {
        return kuerzel.containsKey(modul);
    }

    private static void schalten(Set<Integer> menge, int wert, boolean gewaehlt) {
        if (gewaehlt) {
            menge.remove(wert);
        } else {
            menge.add(wert);
        }
    }
}
