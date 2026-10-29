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

    /** Gibt es überhaupt eine Änderung des Nutzers? */
    public boolean istGeaendert() {
        return !abgewaehlteBereiche.isEmpty() || !abgewaehlteModule.isEmpty() || !farben.isEmpty() || !wertungen.isEmpty()
                || !kuerzel.isEmpty() || !bereichJeModul.isEmpty() || !ergebnisseUebernehmen;
    }

    /** Der Zustand für den Entwurf (nur Zahlen und Namen). */
    public record Daten(java.util.List<Integer> abgewaehlteBereiche, java.util.List<Integer> abgewaehlteModule, Map<Integer, String> farben,
                        Map<Integer, String> wertungen, Map<Integer, String> kuerzel, Map<Integer, Integer> bereichJeModul,
                        boolean ergebnisseUebernehmen) { }

    public Daten alsDaten() {
        Map<Integer, String> f = new HashMap<>();
        farben.forEach((k, v) -> f.put(k, v.name()));
        Map<Integer, String> w = new HashMap<>();
        wertungen.forEach((k, v) -> w.put(k, v.name()));
        return new Daten(abgewaehlteBereiche.stream().sorted().toList(), abgewaehlteModule.stream().sorted().toList(), f, w,
                new HashMap<>(kuerzel), new HashMap<>(bereichJeModul), ergebnisseUebernehmen);
    }

    /** @throws EntwurfUnlesbar bei unbekannten Farben oder Wertungen */
    public static ImportAuswahl aus(Daten d) {
        try {
            ImportAuswahl a = new ImportAuswahl();
            if (d.abgewaehlteBereiche() != null) {
                a.abgewaehlteBereiche.addAll(d.abgewaehlteBereiche());
            }
            if (d.abgewaehlteModule() != null) {
                a.abgewaehlteModule.addAll(d.abgewaehlteModule());
            }
            if (d.farben() != null) {
                d.farben().forEach((k, v) -> a.farben.put(k, BereichsFarbe.valueOf(v)));
            }
            if (d.wertungen() != null) {
                d.wertungen().forEach((k, v) -> a.wertungen.put(k, Wertung.valueOf(v)));
            }
            if (d.kuerzel() != null) {
                a.kuerzel.putAll(d.kuerzel());
            }
            if (d.bereichJeModul() != null) {
                a.bereichJeModul.putAll(d.bereichJeModul());
            }
            a.ergebnisseUebernehmen = d.ergebnisseUebernehmen();
            return a;
        } catch (RuntimeException fehler) {
            throw new EntwurfUnlesbar(fehler);
        }
    }

    private static String bereichsSchluessel(String name) {
        return name == null ? "" : name.replaceAll("\s+", "").toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * Überträgt die Änderungen auf eine neu berechnete Vorschau (nach einer Änderung in einem früheren Schritt). Ein Bereich wird an
     * seinem Namen erkannt (ohne Leerzeichen, Groß-/Kleinschreibung egal), ein Modul an seinem normalisierten Kürzel; gibt es den
     * Schlüssel nicht mehr, verfällt der Eintrag still.
     */
    public ImportAuswahl uebertragen(ImportVorschau alt, ImportVorschau neu) {
        ImportAuswahl ergebnis = new ImportAuswahl();
        ergebnis.ergebnisseUebernehmen = ergebnisseUebernehmen;
        Map<String, Integer> neueBereiche = new HashMap<>();
        neu.bereiche().forEach(b -> neueBereiche.putIfAbsent(bereichsSchluessel(b.name()), b.index()));
        Map<String, Integer> neueModule = new HashMap<>();
        for (ImportVorschau.Modul m : neu.module()) {
            String schluessel = ImportAbgleich.schluessel(m.kuerzel());
            if (schluessel != null) {
                neueModule.putIfAbsent(schluessel, m.id());
            }
        }
        Map<Integer, Integer> bereichAltNeu = new HashMap<>();
        for (ImportVorschau.Bereich b : alt.bereiche()) {
            Integer ziel = neueBereiche.get(bereichsSchluessel(b.name()));
            if (ziel == null) {
                continue;
            }
            bereichAltNeu.put(b.index(), ziel);
            if (abgewaehlteBereiche.contains(b.index())) {
                ergebnis.abgewaehlteBereiche.add(ziel);
            }
            if (farben.containsKey(b.index())) {
                ergebnis.farben.put(ziel, farben.get(b.index()));
            }
            if (wertungen.containsKey(b.index())) {
                ergebnis.wertungen.put(ziel, wertungen.get(b.index()));
            }
        }
        for (ImportVorschau.Modul m : alt.module()) {
            String schluessel = ImportAbgleich.schluessel(m.kuerzel());
            Integer ziel = schluessel == null ? null : neueModule.get(schluessel);
            if (ziel == null) {
                continue;
            }
            if (abgewaehlteModule.contains(m.id())) {
                ergebnis.abgewaehlteModule.add(ziel);
            }
            if (kuerzel.containsKey(m.id())) {
                ergebnis.kuerzel.put(ziel, kuerzel.get(m.id()));
            }
            Integer bereich = bereichJeModul.get(m.id()) == null ? null : bereichAltNeu.get(bereichJeModul.get(m.id()));
            if (bereich != null) {
                ergebnis.bereichJeModul.put(ziel, bereich);
            }
        }
        return ergebnis;
    }

    private static void schalten(Set<Integer> menge, int wert, boolean gewaehlt) {
        if (gewaehlt) {
            menge.remove(wert);
        } else {
            menge.add(wert);
        }
    }
}
