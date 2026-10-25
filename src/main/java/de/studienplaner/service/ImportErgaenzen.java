package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Semesterlage;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Der Plan für "Mit den Daten ergänzen" (rein, ohne Datenbank): Er vergleicht das Importpaket mit dem, was das Profil schon hat, und
 * sagt je Bereich und Modul, was passiert. Er überschreibt nie etwas Gefülltes.
 * <ul>
 *   <li>Bereich: gleicher Name (ohne Leerzeichen, Groß-/Kleinschreibung egal) = vorhanden; Farbe, Wertung und Pflicht-Punkte bleiben,
 *       weicht der Pflicht-Wert ab, gibt es nur einen Hinweis. Sonst neu.</li>
 *   <li>Modul: gleiches normalisiertes Kürzel im Profil = vorhanden (ohne Kürzel im Paket: gleicher Name bei einem Modul ohne Kürzel).
 *       Nur LEERE Felder werden aus dem Handbuch ergänzt (mit Herkunft), die Bereichszuordnung bleibt, Voraussetzungen kommen nur,
 *       wenn das Modul noch keine hat. Sonst neu.</li>
 *   <li>Stand aus dem Konto: Hat das vorhandene Modul noch keinen Versuch, wird er als nachgetragener Versuch eingetragen. Ein
 *       schon bestandener Versuch bleibt. Andere Versuche (nicht bestanden, geplant): nichts wird geändert, es gibt einen Hinweis
 *       "Bitte prüfen".</li>
 * </ul>
 */
public final class ImportErgaenzen {

    private ImportErgaenzen() {
    }

    /** Ein vorhandener Bereich. */
    public record BereichBestand(Long id, String name, int mindestCp) {
    }

    /**
     * Was das Profil schon hat.
     *
     * @param gesamtCp die Gesamtpunkte des Profils (die Mindestpunkte aller Bereiche dürfen sie nicht übersteigen)
     */
    public record Bestand(int gesamtCp, List<BereichBestand> bereiche, List<ModulBestand> module) {
        public Bestand {
            bereiche = List.copyOf(bereiche);
            module = List.copyOf(module);
        }
    }

    public enum Status { NEU, ERGAENZT, VORHANDEN }

    /** Was mit dem Stand (bestanden) aus dem Konto passiert. */
    public enum Versuch { KEINER, NACHTRAGEN, PRUEFEN }

    /**
     * @param bereichId   der vorhandene Bereich (null = wird neu angelegt)
     * @param mindestCp   bei einem neuen Bereich: die Mindestpunkte, mit denen er angelegt wird (höchstens so viele, wie im Profil noch
     *                    frei sind)
     * @param pflichtbereich bei einem neuen Bereich: ob er als Pflichtbereich angelegt wird
     */
    public record BereichPlan(String name, Status status, Long bereichId, int mindestCp, boolean pflichtbereich) {
    }

    /**
     * @param nr           Nummer des Moduls im Paket
     * @param modulId      das vorhandene Modul (null = wird neu angelegt)
     * @param felder       Bezeichnungen der Felder, die ergänzt werden (für die Anzeige)
     * @param neueInfo     bei ERGAENZT: die Angaben, wie sie danach im Modul stehen (Altes unverändert, Leeres gefüllt)
     * @param herkunft     Herkunft der ergänzten Felder
     * @param regelsemester bei ERGAENZT: das Regelsemester danach
     * @param lage         bei ERGAENZT: die Semesterlage danach
     * @param titelAbweicht das Kürzel passt, der Titel im Profil aber nicht zu dem im Handbuch (nichts wird überschrieben, es gibt einen Hinweis)
     * @param name         bei NEU: der Name, unter dem das Modul angelegt wird (eindeutig im Profil)
     */
    public record ModulPlan(int nr, Status status, Long modulId, String name, List<String> felder, ModulInfo neueInfo,
                            Map<ModulFeld, Herkunft> herkunft, Integer regelsemester, Semesterlage lage,
                            boolean voraussetzungenSetzen, Versuch versuch, boolean titelAbweicht) {
        public ModulPlan {
            felder = List.copyOf(felder);
            herkunft = Map.copyOf(herkunft);
        }

        /** Alles, was bei einem vorhandenen Modul ergänzt wird, für die Anzeige (Felder, Voraussetzungen, Stand aus dem Konto). */
        public List<String> anzeigeFelder() {
            List<String> liste = new ArrayList<>(felder);
            if (status != Status.NEU && voraussetzungenSetzen) {
                liste.add(ImportText.FELD_VORAUSSETZUNGEN);
            }
            if (versuch == Versuch.NACHTRAGEN) {
                liste.add(ImportText.STATUS_VERSUCH);
            }
            return liste;
        }
    }

    public record Plan(List<BereichPlan> bereiche, Map<Integer, ModulPlan> module, List<ImportWarnung> hinweise) {
        public Plan {
            bereiche = List.copyOf(bereiche);
            module = Map.copyOf(module);
            hinweise = List.copyOf(hinweise);
        }

        public long anzahl(Status status) {
            return module.values().stream().filter(m -> m.status() == status).count();
        }

        /** Hinweise zusätzlich zu denen des Pakets. */
        public ModulPlan modul(int nr) {
            return module.get(nr);
        }
    }

    private static String bereichsSchluessel(String name) {
        return name == null ? "" : name.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    /** Vergleichswert eines Titels: nur Buchstaben und Ziffern, klein. */
    private static String titelSchluessel(String titel) {
        return titel == null ? "" : titel.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private static String nameSchluessel(String name) {
        return name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
    }

    public static Plan planen(ImportPaket paket, Bestand bestand) {
        List<ImportWarnung> hinweise = new ArrayList<>();
        Map<String, BereichBestand> vorhandeneBereiche = new HashMap<>();
        bestand.bereiche().forEach(b -> vorhandeneBereiche.putIfAbsent(bereichsSchluessel(b.name()), b));
        Map<String, ModulBestand> nachKuerzel = new HashMap<>();
        Map<String, ModulBestand> nachNameOhneKuerzel = new HashMap<>();
        Set<String> belegteNamen = new HashSet<>();
        for (ModulBestand m : bestand.module()) {
            String k = Kuerzel.normalisiert(m.kuerzel());
            if (k != null) {
                nachKuerzel.putIfAbsent(k, m);
            } else {
                nachNameOhneKuerzel.putIfAbsent(nameSchluessel(m.name()), m);
            }
            belegteNamen.add(nameSchluessel(m.name()));
        }

        int frei = bestand.gesamtCp() - bestand.bereiche().stream().mapToInt(BereichBestand::mindestCp).sum();
        List<BereichPlan> bereichPlaene = new ArrayList<>();
        Map<Integer, ModulPlan> modulPlaene = new HashMap<>();
        Set<Long> schonZugeordnet = new HashSet<>();
        for (ImportPaket.Bereich b : paket.bereiche()) {
            BereichBestand da = vorhandeneBereiche.get(bereichsSchluessel(b.name()));
            if (da == null) {
                // Die Mindestpunkte aller Bereiche dürfen die Gesamtpunkte des Profils nicht übersteigen (Regel des Bereichsservices).
                int mindest = Math.max(0, Math.min(b.mindestCp(), frei));
                frei -= mindest;
                if (mindest < b.mindestCp()) {
                    hinweise.add(new ImportWarnung(0, ImportText.bereichPunkteGekuerzt(b.name(), mindest, b.mindestCp(), bestand.gesamtCp())));
                }
                bereichPlaene.add(new BereichPlan(b.name(), Status.NEU, null, mindest, b.pflichtbereich() && mindest == b.mindestCp()));
            } else {
                bereichPlaene.add(new BereichPlan(b.name(), Status.VORHANDEN, da.id(), da.mindestCp(), false));
                if (da.mindestCp() != b.mindestCp()) {
                    hinweise.add(ImportWarnung.info(0, ImportText.bereichPunkteAbweichung(da.name(), da.mindestCp(), b.mindestCp())));
                }
            }
            for (ImportPaket.Modul m : b.module()) {
                ModulBestand treffer = null;
                String k = Kuerzel.normalisiert(m.kuerzel());
                if (k != null) {
                    treffer = nachKuerzel.get(k);
                }
                if (treffer == null) {
                    treffer = nachNameOhneKuerzel.get(nameSchluessel(m.name()));
                }
                if (treffer != null && !schonZugeordnet.add(treffer.id())) {
                    treffer = null; // dasselbe vorhandene Modul passt nur zu einem Modul des Pakets
                }
                modulPlaene.put(m.nr(), treffer == null ? neu(m, belegteNamen, hinweise) : vorhanden(m, treffer, hinweise));
            }
        }
        return new Plan(bereichPlaene, modulPlaene, hinweise);
    }

    private static ModulPlan neu(ImportPaket.Modul m, Set<String> belegteNamen, List<ImportWarnung> hinweise) {
        String name = m.name();
        String basis = name;
        for (int n = 2; !belegteNamen.add(nameSchluessel(name)); n++) {
            name = basis + " (" + n + ")";
        }
        if (!name.equals(basis)) {
            hinweise.add(ImportWarnung.info(0, ImportText.nameDoppeltImProfil(basis, name)));
        }
        return new ModulPlan(m.nr(), Status.NEU, null, name, List.of(), m.info(), Map.of(), m.regelsemester(), m.semesterlage(),
                !m.voraussetzungen().isEmpty() || m.voraussetzungMindestCp() != null, Versuch.KEINER, false);
    }

    private static ModulPlan vorhanden(ImportPaket.Modul m, ModulBestand b, List<ImportWarnung> hinweise) {
        ModulInfo alt = b.info();
        ModulInfo neu = m.info();
        List<String> felder = new ArrayList<>();
        Map<ModulFeld, Herkunft> herkunft = new EnumMap<>(ModulFeld.class);

        String kuerzel = alt.kuerzel();
        if (leer(kuerzel) && !leer(neu.kuerzel())) {
            kuerzel = neu.kuerzel();
            merke(ModulFeld.KUERZEL, m, felder, herkunft);
        }
        String studienleistung = alt.studienleistung();
        if (leer(studienleistung) && !leer(neu.studienleistung())) {
            studienleistung = neu.studienleistung();
            merke(ModulFeld.STUDIENLEISTUNG, m, felder, herkunft);
        }
        var form = alt.pruefungsform();
        String formText = alt.pruefungsformText();
        if (form == null && neu.pruefungsform() != null) {
            form = neu.pruefungsform();
            formText = neu.pruefungsformText();
            merke(ModulFeld.PRUEFUNGSFORM, m, felder, herkunft);
        }
        Integer dauer = alt.pruefungMinuten();
        if (dauer == null && neu.pruefungMinuten() != null) {
            dauer = neu.pruefungMinuten();
            merke(ModulFeld.PRUEFUNGSDAUER, m, felder, herkunft);
        }
        Boolean muendlich = alt.muendlichMoeglich();
        if (muendlich == null && neu.muendlichMoeglich() != null) {
            muendlich = neu.muendlichMoeglich();
            merke(ModulFeld.MUENDLICH_MOEGLICH, m, felder, herkunft);
        }
        String benotung = alt.benotung();
        if (leer(benotung) && !leer(neu.benotung())) {
            benotung = neu.benotung();
            merke(ModulFeld.BENOTUNG, m, felder, herkunft);
        }
        var uebungsCp = alt.uebungsCp();
        if (uebungsCp == null && neu.uebungsCp() != null) {
            uebungsCp = neu.uebungsCp();
            merke(ModulFeld.UEBUNGS_CP, m, felder, herkunft);
        }
        Integer praesenz = alt.praesenzStunden();
        if (praesenz == null && neu.praesenzStunden() != null) {
            praesenz = neu.praesenzStunden();
            merke(ModulFeld.PRAESENZ, m, felder, herkunft);
        }
        Integer selbststudium = alt.selbststudiumStunden();
        if (selbststudium == null && neu.selbststudiumStunden() != null) {
            selbststudium = neu.selbststudiumStunden();
            merke(ModulFeld.SELBSTSTUDIUM, m, felder, herkunft);
        }
        ModulInfo gemischt = new ModulInfo(kuerzel, studienleistung, form, formText, dauer, muendlich, benotung, uebungsCp, praesenz,
                selbststudium, alt.eigenerLernaufwandStunden());
        Semesterlage lage = b.lage();
        if ((lage == null || lage == Semesterlage.UNBEKANNT) && m.semesterlage() != null && m.semesterlage() != Semesterlage.UNBEKANNT) {
            lage = m.semesterlage();
            merke(ModulFeld.SEMESTERLAGE, m, felder, herkunft);
        }
        Integer regelsemester = b.regelsemester();
        if (regelsemester == null && m.regelsemester() != null && m.regelsemester() >= 1 && m.regelsemester() <= 20) {
            regelsemester = m.regelsemester();
            felder.add(ImportText.FELD_EMPFOHLENES_SEMESTER);
        }
        // Die ergänzten Werte müssen dieselben Regeln erfüllen wie jede andere Eingabe (mit den Punkten des vorhandenen Moduls).
        if (!felder.isEmpty()) {
            try {
                ModulInfoRegeln.pruefen(ModulInfoRegeln.bereinigt(gemischt), b.cp());
            } catch (IllegalArgumentException unmoeglich) {
                hinweise.add(ImportWarnung.nichtUebernommen(0, ImportText.angabenVerworfen(b.name(), unmoeglich.getMessage())));
                gemischt = alt;
                lage = b.lage();
                regelsemester = b.regelsemester();
                felder.clear();
                herkunft.clear();
            }
        }

        boolean voraussetzungen = !b.hatVoraussetzungen() && (!m.voraussetzungen().isEmpty() || m.voraussetzungMindestCp() != null);
        Versuch versuch = Versuch.KEINER;
        if (m.bestanden()) {
            if (b.versuche() == 0) {
                versuch = Versuch.NACHTRAGEN;
            } else if (b.bestandene() == 0) {
                versuch = Versuch.PRUEFEN;
                hinweise.add(new ImportWarnung(0, ImportText.versuchPruefen(b.kuerzel(), b.name())));
            }
        }
        boolean aenderung = !felder.isEmpty() || voraussetzungen || versuch == Versuch.NACHTRAGEN;
        boolean titelAbweicht = Kuerzel.gleich(m.kuerzel(), b.kuerzel())
                && !titelSchluessel(m.name()).equals(titelSchluessel(b.name()));
        if (titelAbweicht) {
            hinweise.add(new ImportWarnung(0, ImportText.titelImProfilWeichtAb(b.kuerzel(), b.name(), m.name())));
        }
        return new ModulPlan(m.nr(), aenderung ? Status.ERGAENZT : Status.VORHANDEN, b.id(), b.name(), felder, gemischt, herkunft,
                regelsemester, lage, voraussetzungen, versuch, titelAbweicht);
    }

    private static void merke(ModulFeld feld, ImportPaket.Modul m, List<String> felder, Map<ModulFeld, Herkunft> herkunft) {
        felder.add(Leistungseinheit.text(feld.getBezeichnung()));
        Herkunft h = m.herkunft().get(feld);
        herkunft.put(feld, h == null ? Herkunft.STINE : h);
    }

    private static boolean leer(String text) {
        return text == null || text.isBlank();
    }
}
