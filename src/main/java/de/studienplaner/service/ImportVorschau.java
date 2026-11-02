package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Die Vorschau des Stine-Imports (rein, ohne Oberfläche und Datenbank): Was würde angelegt, wenn der Nutzer nichts ändert? Das
 * Modell fasst Konto, Handbuch und Abgleich zusammen. Die Änderungen des Nutzers stehen in {@link ImportAuswahl}; daraus macht
 * {@link #paket} das endgültige {@link ImportPaket}. Zweifelhaftes wird nie geraten, sondern als Hinweis gezeigt.
 */
public final class ImportVorschau {

    /**
     * Ein Bereich mit seinem Vorschlag für Farbe und Wertung. {@code fehlt}: der Sammelbereich "Nicht zugeordnet"; {@code ergaenzt}: die
     * App hat den Bereich selbst angelegt (er steht nicht im Leistungskonto) und lässt ihn weg, wenn er leer bleibt;
     * {@code mindestAusModulen}: die Pflicht-LP ist die Summe der Module darin.
     */
    public record Bereich(int index, String name, int mindestCp, BereichsFarbe farbe, Wertung wertung, boolean fehlt,
                          boolean ergaenzt, boolean mindestAusModulen) {
    }

    /**
     * Ein Modul der Vorschau. {@code handbuch} ist null ohne Treffer. {@code art} ist null bei Modulen, die nur im Handbuch stehen
     * (Wahlpflicht). Die Herkunft des Kürzels und der Semesterlage steht dabei, damit die Seite "Vorschlag" markieren kann.
     */
    public record Modul(int id, int bereichIndex, String kuerzel, Herkunft kuerzelHerkunft, String titel, int cp,
                        ImportAbgleich.Art art, HandbuchModul handbuch, boolean bestanden, Double note, boolean ohneNote,
                        Semesterlage semesterlage, Herkunft semesterHerkunft, List<Integer> voraussetzungen,
                        Integer voraussetzungMindestCp, List<String> hinweise, List<String> fehlt) {
        public Modul {
            voraussetzungen = List.copyOf(voraussetzungen);
            hinweise = List.copyOf(hinweise);
            fehlt = List.copyOf(fehlt);
        }
    }

    private final String studiengang;
    private final String handbuchStand;
    private final Integer erforderlicheCp;
    private final Abschluss abschluss;
    private final List<Bereich> bereiche;
    private final List<Modul> module;
    private final List<ImportWarnung> warnungen;

    private ImportVorschau(String studiengang, String handbuchStand, Integer erforderlicheCp, Abschluss abschluss,
                           List<Bereich> bereiche, List<Modul> module, List<ImportWarnung> warnungen) {
        this.studiengang = studiengang;
        this.handbuchStand = handbuchStand;
        this.erforderlicheCp = erforderlicheCp;
        this.abschluss = abschluss;
        this.bereiche = List.copyOf(bereiche);
        this.module = List.copyOf(module);
        this.warnungen = List.copyOf(warnungen);
    }

    public String studiengang() { return studiengang; }
    public String handbuchStand() { return handbuchStand; }
    public Integer erforderlicheCp() { return erforderlicheCp; }
    public List<Bereich> bereiche() { return bereiche; }
    public List<Modul> module() { return module; }
    public List<ImportWarnung> warnungen() { return warnungen; }

    /** Die Module eines Bereichs in der Reihenfolge der Vorschau. */
    public List<Modul> moduleVon(int bereichIndex) {
        return module.stream().filter(m -> m.bereichIndex() == bereichIndex).toList();
    }

    /** Die Module eines Bereichs, wenn der Nutzer einzelne Module in andere Bereiche gelegt hat. */
    public List<Modul> moduleVon(int bereichIndex, ImportAuswahl auswahl) {
        return module.stream().filter(m -> auswahl.bereich(m.id(), m.bereichIndex()) == bereichIndex).toList();
    }

    /** Die Punkte der gewählten Module eines Bereichs (0, wenn der Bereich abgewählt ist); nur zur Anzeige. */
    public int punkteVon(int bereichIndex, ImportAuswahl auswahl) {
        if (!auswahl.bereichGewaehlt(bereichIndex)) {
            return 0;
        }
        return moduleVon(bereichIndex, auswahl).stream().filter(m -> auswahl.modulGewaehlt(m.id())).mapToInt(Modul::cp).sum();
    }

    /**
     * Baut die Vorschau. Das Modulhandbuch ist die Grundlage (alle seine Module), das Leistungskonto liefert den Stand (bestanden,
     * Note, offen) und die Bereiche samt Pflicht-LP; beide dürfen fehlen, aber nicht beide.
     */
    public static ImportVorschau erstellen(LeistungskontoErgebnis konto, HandbuchErgebnis handbuch) {
        ImportAbgleich.Ergebnis abgleich = ImportAbgleich.abgleichen(konto, handbuch);
        List<ImportWarnung> warnungen = new ArrayList<>();
        if (konto != null) {
            warnungen.addAll(konto.warnungen());
        }
        if (handbuch != null) {
            warnungen.addAll(handbuch.warnungen());
        }
        warnungen.addAll(abgleich.warnungen());
        boolean mitKonto = konto != null && !konto.bereiche().isEmpty();

        // Bereiche: erst die des Kontos, dann die, die die App für Module aus dem Handbuch ergänzt.
        List<String> namen = new ArrayList<>();
        List<Integer> mindest = new ArrayList<>();
        List<Boolean> fehlt = new ArrayList<>();
        List<Boolean> ergaenzt = new ArrayList<>();
        List<Boolean> ausModulen = new ArrayList<>();
        if (konto != null) {
            for (LeistungskontoErgebnis.Bereich b : konto.bereiche()) {
                namen.add(b.name());
                mindest.add(b.mindestCp() == null ? 0 : b.mindestCp().intValue());
                fehlt.add(false);
                ergaenzt.add(false);
                ausModulen.add(false);
            }
        }
        int kontoBereiche = namen.size();

        Set<String> belegt = new HashSet<>();
        abgleich.eintraege().forEach(e -> {
            String k = Kuerzel.normalisiert(e.handbuch() != null ? e.handbuch().kuerzel() : e.modul().kuerzel());
            if (k != null) {
                belegt.add(k);
            }
        });
        abgleich.nurImHandbuch().forEach(h -> belegt.add(Kuerzel.normalisiert(h.kuerzel())));

        List<ModulBau> bau = new ArrayList<>();
        int freiwahl = 0;
        int position = 0;
        if (konto != null) {
            for (int i = 0; i < konto.bereiche().size(); i++) {
                for (int j = 0; j < konto.bereiche().get(i).module().size(); j++) {
                    ImportAbgleich.Eintrag e = abgleich.eintraege().get(position++);
                    ModulBau m = new ModulBau();
                    m.bereich = i;
                    m.art = e.art();
                    m.handbuch = e.handbuch();
                    m.konto = e.modul();
                    if (e.handbuch() != null) {
                        m.kuerzel = e.handbuch().kuerzel();
                        m.kuerzelHerkunft = Herkunft.PDF;
                    } else if (Kuerzel.bereinigt(e.modul().kuerzel()) != null && e.art() != ImportAbgleich.Art.OHNE_KUERZEL) {
                        m.kuerzel = Kuerzel.bereinigt(e.modul().kuerzel());
                        m.kuerzelHerkunft = Herkunft.STINE;
                    } else if (e.art() == ImportAbgleich.Art.FREIER_WAHLBEREICH) {
                        do {
                            freiwahl++;
                        } while (belegt.contains(Kuerzel.normalisiert(ImportText.FREIWAHL_PRAEFIX + freiwahl)));
                        m.kuerzel = ImportText.FREIWAHL_PRAEFIX + freiwahl;
                        belegt.add(Kuerzel.normalisiert(m.kuerzel));
                        m.kuerzelHerkunft = Herkunft.VORSCHLAG;
                    }
                    bau.add(m);
                }
            }
        }

        // Module nur aus dem Handbuch: (a) Wahlpflicht in den Wahlpflichtbereich, (b) Pflicht in den Bereich des Kapitels,
        // (c) sonst in "Nicht zugeordnet".
        int wahlpflicht = -1;
        for (int i = 0; i < namen.size() && wahlpflicht < 0; i++) {
            if (BereichsSchluesselwort.enthaelt(namen.get(i), "wahlpflicht")) {
                wahlpflicht = i;
            }
        }
        int nichtZugeordnet = -1;
        int zugeordnetNicht = 0;
        for (HandbuchModul h : abgleich.nurImHandbuch()) {
            int ziel = -1;
            if (h.typ() == HandbuchModul.Typ.WAHLPFLICHT) {
                if (wahlpflicht < 0) {
                    wahlpflicht = neuerBereich(namen, mindest, fehlt, ergaenzt, ausModulen, ImportText.WAHLPFLICHT_BEREICH, false, false);
                }
                ziel = wahlpflicht;
            } else if (h.typ() == HandbuchModul.Typ.PFLICHT) {
                String kapitel = kapitelKurz(h.kapitel());
                if (kapitel != null && mitKonto) {
                    ziel = bereichZuKapitel(kapitel, namen, kontoBereiche);
                } else if (kapitel != null) {
                    ziel = bereichMitName(namen, ImportText.pflichtBereichName(kapitel));
                    if (ziel < 0) {
                        ziel = neuerBereich(namen, mindest, fehlt, ergaenzt, ausModulen, ImportText.pflichtBereichName(kapitel), false, true);
                    }
                }
            }
            if (ziel < 0) {
                if (nichtZugeordnet < 0) {
                    nichtZugeordnet = neuerBereich(namen, mindest, fehlt, ergaenzt, ausModulen, ImportText.NICHT_ZUGEORDNET, true, false);
                }
                ziel = nichtZugeordnet;
                zugeordnetNicht++;
            }
            ModulBau m = new ModulBau();
            m.bereich = ziel;
            m.handbuch = h;
            m.kuerzel = h.kuerzel();
            m.kuerzelHerkunft = Herkunft.PDF;
            bau.add(m);
        }
        if (zugeordnetNicht > 0) {
            warnungen.add(new ImportWarnung(0, ImportText.nichtZugeordnet(zugeordnetNicht)));
        }
        if (mitKonto && wahlpflicht >= kontoBereiche) {
            warnungen.add(ImportWarnung.info(0, ImportText.wahlpflichtErgaenzt()));
        }

        // Pflicht-LP ohne Konto: die Summe der Module des Bereichs (wird erst mit den Modulen gerechnet, siehe paket)
        List<BereichsFarbe> farben = BereichsFarbVorschlag.fuer(namen);
        List<Bereich> bereiche = new ArrayList<>();
        for (int i = 0; i < namen.size(); i++) {
            bereiche.add(new Bereich(i, namen.get(i), mindest.get(i), farben.get(i), WertungsVorschlag.fuerBereich(namen.get(i)),
                    fehlt.get(i), ergaenzt.get(i), ausModulen.get(i)));
        }

        bau.sort(java.util.Comparator.comparingInt(m -> m.bereich));
        List<Modul> module = new ArrayList<>();
        Map<String, Integer> idNachSchluessel = new HashMap<>();
        for (int id = 0; id < bau.size(); id++) {
            ModulBau m = bau.get(id);
            if (m.handbuch != null) {
                idNachSchluessel.putIfAbsent(ImportAbgleich.schluessel(m.handbuch.kuerzel()), id);
            }
        }
        for (int id = 0; id < bau.size(); id++) {
            module.add(bau.get(id).fertig(id, idNachSchluessel, warnungen));
        }
        String studiengang = konto != null && konto.studiengang() != null ? konto.studiengang()
                : handbuch == null ? null : handbuch.studiengang();
        return new ImportVorschau(studiengang, handbuch == null ? null : handbuch.stand(),
                konto == null || konto.erforderlicheCp() == null ? null : konto.erforderlicheCp().intValue(),
                istMaster(studiengang, handbuch) ? Abschluss.MASTER : Abschluss.BACHELOR, bereiche, module, warnungen);
    }

    private static int neuerBereich(List<String> namen, List<Integer> mindest, List<Boolean> fehlt, List<Boolean> ergaenzt,
                                    List<Boolean> ausModulen, String name, boolean istFehlt, boolean mindestAusModulen) {
        namen.add(name);
        mindest.add(0);
        fehlt.add(istFehlt);
        ergaenzt.add(true);
        ausModulen.add(mindestAusModulen);
        return namen.size() - 1;
    }

    private static int bereichMitName(List<String> namen, String name) {
        for (int i = 0; i < namen.size(); i++) {
            if (namen.get(i).equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }

    /** Das Kapitel kurz: "Lehreinheit Informatik" wird "Informatik", "BWL und fachübergreifende Module ..." wird "BWL". */
    static String kapitelKurz(String kapitel) {
        if (kapitel == null || kapitel.isBlank()) {
            return null;
        }
        String k = kapitel.strip();
        if (k.toLowerCase(Locale.ROOT).startsWith("lehreinheit ")) {
            k = k.substring("lehreinheit ".length()).strip();
        }
        for (String trenner : new String[] {" und ", " des "}) {
            int i = k.indexOf(trenner);
            if (i > 0) {
                k = k.substring(0, i);
            }
        }
        return k.isBlank() ? null : k;
    }

    /**
     * Der Pflichtbereich des Kontos, dessen Name das Kapitel als ganzes Wort enthält ("Informatik" passt zu "Informatik
     * Pflichtmodule", aber nicht zu "Wirtschaftsinformatik Pflichtmodule"); -1, wenn keiner passt.
     */
    private static int bereichZuKapitel(String kapitel, List<String> namen, int kontoBereiche) {
        String gesucht = kapitel.toLowerCase(Locale.ROOT);
        for (int i = 0; i < kontoBereiche; i++) {
            String name = namen.get(i).toLowerCase(Locale.ROOT);
            if (name.contains("wahl") || !name.contains("pflicht")) {
                continue;
            }
            for (String wort : name.split("[^\\p{L}\\p{N}]+")) {
                if (wort.equals(gesucht)) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static boolean istMaster(String studiengang, HandbuchErgebnis handbuch) {
        return BereichsSchluesselwort.enthaelt(studiengang, "master")
                || handbuch != null && BereichsSchluesselwort.enthaelt(handbuch.studiengang(), "master");
    }

    /** Zwischenstand beim Aufbau eines Moduls. */
    private static final class ModulBau {
        int bereich;
        ImportAbgleich.Art art;
        HandbuchModul handbuch;
        LeistungskontoErgebnis.Modul konto;
        String kuerzel;
        Herkunft kuerzelHerkunft;

        /** Angaben, die das Handbuch nicht geliefert hat (Module des freien Wahlbereichs stehen nie darin: kein Fehlen, sondern Normalfall). */
        private List<String> fehlendeAngaben(Semesterlage lage) {
            if (art == ImportAbgleich.Art.FREIER_WAHLBEREICH) {
                return List.of();
            }
            List<String> fehlt = new ArrayList<>();
            HandbuchModul h = handbuch;
            if (h == null || h.pruefungsform() == null) {
                fehlt.add(ImportText.FELD_PRUEFUNGSFORM);
            }
            if (h == null || h.pruefungMinuten() == null && (h.pruefungsform() == null
                    || h.pruefungsform() == de.studienplaner.model.Pruefungsform.KLAUSUR)) {
                fehlt.add(ImportText.FELD_PRUEFUNGSDAUER);
            }
            if (h == null || h.praesenzStunden() == null) {
                fehlt.add(ImportText.FELD_PRAESENZ);
            }
            if (h == null || h.selbststudiumStunden() == null) {
                fehlt.add(ImportText.FELD_SELBSTSTUDIUM);
            }
            if (lage == Semesterlage.UNBEKANNT) {
                fehlt.add(ImportText.FELD_SEMESTERLAGE);
            }
            return fehlt;
        }

        private static void nicht(List<String> hinweise, Set<String> wichtig, String text) {
            hinweise.add(text);
            wichtig.add(text);
        }

        Modul fertig(int id, Map<String, Integer> idNachSchluessel, List<ImportWarnung> warnungen) {
            List<String> hinweise = new ArrayList<>();
            Set<String> wichtig = new HashSet<>(); // Hinweise, bei denen etwas nicht übernommen wurde
            String titel = handbuch != null ? handbuch.titel() : konto.titel();
            if (titel == null || titel.isBlank()) {
                titel = kuerzel == null ? "Modul" : kuerzel;
            }
            BigDecimal punkte = handbuch != null && handbuch.cp() != null ? handbuch.cp()
                    : konto != null && konto.cp() != null ? konto.cp() : null;
            int cp = 0;
            if (punkte == null) {
                nicht(hinweise, wichtig, ImportText.punkteFehlen());
            } else {
                cp = punkte.setScale(0, RoundingMode.HALF_UP).intValue();
                if (punkte.stripTrailingZeros().scale() > 0) {
                    hinweise.add(ImportText.punkteGerundet());
                }
            }
            boolean bestanden = false;
            Double note = null;
            boolean ohneNote = false;
            if (konto != null) {
                bestanden = konto.istBestanden() || "anerkannt".equalsIgnoreCase(konto.status());
                if ("anerkannt".equalsIgnoreCase(konto.status())) {
                    hinweise.add(ImportText.anerkanntAlsBestanden());
                }
                note = konto.note() == null ? null : konto.note().doubleValue();
                ohneNote = konto.ohneNote() || bestanden && note == null;
            }
            Semesterlage lage = Semesterlage.UNBEKANNT;
            Herkunft lageHerkunft = null;
            if (handbuch != null) {
                lage = handbuch.semesterlage();
                lageHerkunft = handbuch.herkunft().get(ModulFeld.SEMESTERLAGE);
            } else if (art == ImportAbgleich.Art.FREIER_WAHLBEREICH) {
                lage = Semesterlage.BEIDE;
                lageHerkunft = Herkunft.VORSCHLAG;
            }

            // Verbindliche Voraussetzungen: nur eindeutig erkannte Kürzel; "oder" und Unklares bleiben ein Hinweis.
            List<Integer> voraussetzungen = new ArrayList<>();
            Integer mindest = null;
            if (handbuch != null) {
                mindest = handbuch.voraussetzungMindestCp();
                String text = handbuch.voraussetzungText();
                if (handbuch.voraussetzungOder()) {
                    nicht(hinweise, wichtig, ImportText.voraussetzungOder(text));
                } else {
                    for (String k : handbuch.voraussetzungKuerzel()) {
                        Integer ziel = idNachSchluessel.get(ImportAbgleich.schluessel(k));
                        if (ziel == null) {
                            nicht(hinweise, wichtig, ImportText.voraussetzungOhneModul(k));
                        } else if (ziel != id && !voraussetzungen.contains(ziel)) {
                            voraussetzungen.add(ziel);
                        }
                    }
                    if (handbuch.voraussetzungKuerzel().isEmpty() && mindest == null && text != null
                            && !text.equalsIgnoreCase("Keine")) {
                        nicht(hinweise, wichtig, ImportText.voraussetzungUnklar(text));
                    }
                }
            }
            for (String hinweis : hinweise) {
                String text = ImportText.beiModul(kuerzel, titel, hinweis);
                warnungen.add(wichtig.contains(hinweis) ? ImportWarnung.nichtUebernommen(0, text) : ImportWarnung.info(0, text));
            }
            return new Modul(id, bereich, kuerzel, kuerzelHerkunft, titel, cp, art, handbuch, bestanden, note, ohneNote, lage,
                    lageHerkunft, voraussetzungen, mindest, hinweise, fehlendeAngaben(lage));
        }
    }

    // ---------------------------------------------------------------- Importpaket

    /** Wendet die Auswahl an und liefert, was der Import anlegt. Abgewählte Bereiche nehmen ihre Module mit. */
    public ImportPaket paket(ImportAuswahl auswahl) {
        List<ImportWarnung> hinweise = new ArrayList<>(warnungen);
        Set<Integer> dabei = new HashSet<>();
        for (Modul m : module) {
            if (auswahl.bereichGewaehlt(auswahl.bereich(m.id(), m.bereichIndex())) && auswahl.modulGewaehlt(m.id()) && m.cp() > 0) {
                dabei.add(m.id());
            }
            // Ein Modul braucht mindestens 1 Punkt; ohne bekannte Punkte kann es nicht angelegt werden (Hinweis steht schon in der Vorschau).
        }
        Map<Integer, Modul> nachId = new HashMap<>();
        module.forEach(m -> nachId.put(m.id(), m));

        // Eindeutige Kürzel und Namen im neuen Profil.
        Map<Integer, String> kuerzelFinal = new HashMap<>();
        Set<String> kuerzelBelegt = new HashSet<>();
        Set<String> namenBelegt = new HashSet<>();
        Map<Integer, String> nameFinal = new HashMap<>();
        for (Modul m : module) {
            if (!dabei.contains(m.id())) {
                continue;
            }
            String kuerzel = Kuerzel.bereinigt(auswahl.kuerzel(m.id(), m.kuerzel()));
            if (kuerzel != null) {
                String basis = kuerzel;
                for (int n = 2; !kuerzelBelegt.add(Kuerzel.normalisiert(kuerzel)); n++) {
                    kuerzel = basis + "-" + n;
                }
                if (!kuerzel.equals(basis)) {
                    hinweise.add(ImportWarnung.info(0, ImportText.kuerzelDoppelt(basis, kuerzel)));
                }
                kuerzelFinal.put(m.id(), kuerzel);
            }
            String name = m.titel();
            String basisName = name;
            for (int n = 2; !namenBelegt.add(name.toLowerCase(Locale.ROOT)); n++) {
                name = basisName + " (" + n + ")";
            }
            nameFinal.put(m.id(), name);
        }

        List<ImportPaket.Bereich> bereicheFertig = new ArrayList<>();
        Set<String> bereichsNamen = new HashSet<>();
        int summeMindest = 0;
        // Die Reihenfolge der Bereiche im Paket ist die gespeicherte Reihenfolge: erst die des Kontos (in dessen Reihenfolge), dann die
        // von der App ergänzten (Kapitel des Handbuchs), dann der Wahlpflichtbereich, "Nicht zugeordnet" immer zuletzt.
        List<Bereich> inReihenfolge = bereiche.stream().sorted(java.util.Comparator.comparingInt(this::reihenfolgeRang)).toList();
        for (Bereich b : inReihenfolge) {
            if (!auswahl.bereichGewaehlt(b.index())) {
                continue;
            }
            String bereichName = b.name();
            for (int n = 2; !bereichsNamen.add(bereichName.toLowerCase(Locale.ROOT)); n++) {
                bereichName = b.name() + " (" + n + ")";
            }
            List<ImportPaket.Modul> fertig = new ArrayList<>();
            int summeCp = 0;
            for (Modul m : moduleVon(b.index(), auswahl)) {
                if (!dabei.contains(m.id())) {
                    continue;
                }
                summeCp += m.cp();
                fertig.add(paketModul(m, auswahl, kuerzelFinal.get(m.id()), nameFinal.get(m.id()), dabei, nachId, hinweise));
            }
            if (b.ergaenzt() && fertig.isEmpty()) {
                continue; // ein von der App ergänzter Bereich ohne Module wird nicht angelegt
            }
            int mindestCp = b.mindestAusModulen() ? summeCp : b.mindestCp();
            boolean pflicht = mindestCp > 0 && summeCp == mindestCp && !BereichsSchluesselwort.enthaelt(b.name(), "wahl");
            bereicheFertig.add(new ImportPaket.Bereich(bereichName, mindestCp, pflicht,
                    auswahl.farbe(b.index(), b.farbe()).name(), auswahl.wertung(b.index(), b.wertung()), fertig));
            summeMindest += mindestCp;
        }
        int gesamt = erforderlicheCp == null ? summeMindest : erforderlicheCp;
        if (gesamt < summeMindest) {
            hinweise.add(new ImportWarnung(0, ImportText.gesamtAngehoben(gesamt, summeMindest)));
            gesamt = summeMindest;
        }
        gesamt = Math.max(gesamt, 1);
        return new ImportPaket(studiengang, abschluss, gesamt, Math.max(1, (int) Math.ceil(gesamt / 30.0)), bereicheFertig, hinweise);
    }

    /** 0 = Bereich des Kontos oder Kapitel, 1 = ergänzter Wahlpflichtbereich, 2 = "Nicht zugeordnet" (sortiert stabil, also Reihenfolge bleibt). */
    private int reihenfolgeRang(Bereich b) {
        if (b.fehlt()) {
            return 3;
        }
        if (BereichsReihenfolge.istAbschluss(b.name())) {
            return 2;
        }
        return b.ergaenzt() && ImportText.WAHLPFLICHT_BEREICH.equals(b.name()) ? 1 : 0;
    }

    private ImportPaket.Modul paketModul(Modul m, ImportAuswahl auswahl, String kuerzel, String name, Set<Integer> dabei,
                                         Map<Integer, Modul> nachId, List<ImportWarnung> hinweise) {
        List<Integer> voraussetzungen = new ArrayList<>();
        for (int ziel : m.voraussetzungen()) {
            if (dabei.contains(ziel)) {
                voraussetzungen.add(ziel);
            } else {
                hinweise.add(ImportWarnung.nichtUebernommen(0, ImportText.voraussetzungEntfaellt(m.titel(), nachId.get(ziel).titel())));
            }
        }
        Map<ModulFeld, Herkunft> herkunft = new EnumMap<>(ModulFeld.class);
        HandbuchModul h = m.handbuch();
        if (h != null) {
            herkunft.putAll(h.herkunft());
        }
        herkunft.remove(ModulFeld.KUERZEL);
        if (kuerzel != null) {
            herkunft.put(ModulFeld.KUERZEL, auswahl.kuerzelGeaendert(m.id()) ? Herkunft.MANUELL
                    : m.kuerzelHerkunft() == null ? Herkunft.STINE : m.kuerzelHerkunft());
        }
        if (m.semesterlage() != Semesterlage.UNBEKANNT && m.semesterHerkunft() != null) {
            herkunft.put(ModulFeld.SEMESTERLAGE, m.semesterHerkunft());
        } else {
            herkunft.remove(ModulFeld.SEMESTERLAGE);
        }
        ModulInfo info = h == null ? new ModulInfo(kuerzel, null, null, null, null, null, null, null, null, null, null)
                : new ModulInfo(kuerzel, h.studienleistung(), h.pruefungsform(), null, h.pruefungMinuten(), h.muendlichMoeglich(),
                h.benotung(), h.uebungsCp(), h.praesenzStunden(), h.selbststudiumStunden(), null);
        boolean bestanden = m.bestanden() && auswahl.ergebnisseUebernehmen();
        Double note = bestanden && !m.ohneNote() ? m.note() : null;
        return new ImportPaket.Modul(m.id(), kuerzel, name, m.cp(), m.semesterlage(), info, herkunft, bestanden, note,
                voraussetzungen, m.voraussetzungMindestCp(), h == null ? null : h.empfohlenesSemester());
    }
}
