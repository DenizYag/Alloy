package de.studienplaner.service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Der Entwurf eines Lernplans im Speicher (rein, nichts wird gespeichert): Name, Semester, Planstart, Standard-Ziel-Stufe, eine
 * optionale Pause (Tage ohne Lernzeit), die Ziel-Stufe je Modul und die Gegenmaßnahmen, die nur für diesen Entwurf gelten (die Optionen
 * des Profils bleiben unverändert).
 */
public final class LernplanEntwurf {

    private String name = "";
    private LernplanSemester.Wahl semester;
    private LocalDate planStart;
    private Lernstufe zielStufe;
    private java.util.List<LernfreieZeit.Zeitraum> lernfrei = java.util.List.of();
    private final Map<Long, Lernstufe> zielJeModul = new HashMap<>();
    private int zusatzWochen;
    private int zusatzLimitStunden;
    private boolean langeEinheit;
    private Long planId;
    /** Option "Lernmaterial als Einheiten verwenden": null = Standard (An, wenn ein Modul des Entwurfs Material hat), sonst die Wahl des Nutzers. */
    private Boolean materialAlsEinheiten;
    /** "Stoff einplanen" je Modul (Schalter in Schritt 1); ein Modul ohne Eintrag folgt der Wahl des Plans, sonst gilt An. */
    private final Map<Long, Boolean> materialJeModul = new HashMap<>();
    /** Startwert des Zufalls von "Neu mischen"; null = Standard-Verteilung. */
    private Long mischStart;
    /** Module, deren Haken entfernt ist: Sie zählen im Plan nirgends mit. Leer = alle angehakt. */
    private final java.util.Set<Long> abgewaehlt = new java.util.HashSet<>();

    public LernplanEntwurf(LocalDate planStart, Lernstufe zielStufe, LernplanSemester.Wahl semester) {
        this.planStart = planStart;
        this.zielStufe = zielStufe;
        this.semester = semester;
    }

    public String name() { return name; }
    public LernplanSemester.Wahl semester() { return semester; }
    public LocalDate planStart() { return planStart; }
    public Lernstufe zielStufe() { return zielStufe; }

    /** Die lernfreien Zeiten, zusammengefasst und nur gültige. */
    public java.util.List<LernfreieZeit.Zeitraum> lernfrei() { return lernfrei; }

    public void setName(String name) { this.name = name == null ? "" : name; }

    /** Ein anderes Semester: Die Ziel-Stufen je Modul und die Gegenmaßnahmen gelten nur für das alte, sie werden zurückgesetzt. */
    public void setSemester(LernplanSemester.Wahl semester) {
        if (!Objects.equals(this.semester, semester)) {
            this.semester = semester;
            zielJeModul.clear();
            abgewaehlt.clear();
            materialJeModul.clear();
            mischStart = null;
            zusatzWochen = 0;
            zusatzLimitStunden = 0;
            langeEinheit = false;
        }
    }

    /**
     * Eine von Hand verschobene Einheit des Vorschlags: {@code original} ist der Platz, den die Analyse vorschlug, {@code neu} der gewählte. Nur im
     * Speicher des Entwurfs (die Analyse legt sie danach über den Vorschlag, {@code LernplanService.analyse}); ein Neuberechnen mit anderen Zielen
     * lässt Verschiebungen, deren Original es nicht mehr gibt, einfach liegen.
     */
    public record Verschiebung(LernplanAnalyse.Einheit original, LernplanAnalyse.Einheit neu) { }

    private final java.util.List<Verschiebung> verschiebungen = new java.util.ArrayList<>();

    public java.util.List<Verschiebung> verschiebungen() { return java.util.List.copyOf(verschiebungen); }

    /**
     * Merkt, dass die gezeigte Einheit {@code gezeigt} jetzt an {@code neu} liegt. Wurde sie schon einmal verschoben, bleibt das Original, nur das
     * Ziel ändert sich; liegt sie wieder am Original, entfällt die Verschiebung.
     */
    public void verschiebungSetzen(LernplanAnalyse.Einheit gezeigt, LernplanAnalyse.Einheit neu) {
        for (int i = 0; i < verschiebungen.size(); i++) {
            Verschiebung v = verschiebungen.get(i);
            if (v.neu().equals(gezeigt)) {
                if (v.original().equals(neu)) {
                    verschiebungen.remove(i);
                } else {
                    verschiebungen.set(i, new Verschiebung(v.original(), neu));
                }
                return;
            }
        }
        verschiebungen.add(new Verschiebung(gezeigt, neu));
    }

    public void verschiebungenLeeren() { verschiebungen.clear(); }

    public Boolean materialAlsEinheiten() { return materialAlsEinheiten; }

    public void setMaterialAlsEinheiten(Boolean wahl) { this.materialAlsEinheiten = wahl; }

    /** Die eigene Wahl "Stoff einplanen" dieses Moduls; null = keine. */
    public Boolean materialModul(long modulId) { return materialJeModul.get(modulId); }

    public Map<Long, Boolean> materialModule() { return Map.copyOf(materialJeModul); }


    /** Der gespeicherte Startwert von "Neu mischen"; null = die Standard-Verteilung. */
    public Long mischStart() { return mischStart; }

    public void setMischStart(Long startwert) { this.mischStart = startwert; }
    public void setMaterialModul(long modulId, boolean an) { materialJeModul.put(modulId, an); }

    /**
     * Wird der Stoff dieses Moduls eingeplant (nur sinnvoll bei einem Modul mit Material)? Eigene Wahl des Moduls, sonst die Wahl des Plans
     * (Pläne aus der Zeit vor dem Schalter je Modul), sonst An.
     */
    public boolean materialFuer(long modulId) {
        Boolean eigen = materialJeModul.get(modulId);
        return eigen != null ? eigen : materialAlsEinheiten == null || materialAlsEinheiten;
    }

    public boolean angehakt(long modulId) { return !abgewaehlt.contains(modulId); }

    public java.util.Set<Long> abgewaehlt() { return java.util.Set.copyOf(abgewaehlt); }

    public void setAngehakt(long modulId, boolean angehakt) {
        if (angehakt) {
            abgewaehlt.remove(modulId);
        } else {
            abgewaehlt.add(modulId);
        }
    }
    public void setPlanStart(LocalDate planStart) { this.planStart = planStart; }

    /** Ändert die Standard-Ziel-Stufe; Module mit eigener Wahl behalten sie nicht (die Standardwahl gilt für alle). */
    public void setZielStufe(Lernstufe zielStufe) {
        this.zielStufe = zielStufe;
        zielJeModul.clear();
    }

    /** Setzt die lernfreien Zeiten; Überschneidungen werden zusammengefasst, ungültige (bis vor von) nicht übernommen. */
    public void setLernfrei(java.util.List<LernfreieZeit.Zeitraum> zeiten) {
        this.lernfrei = LernfreieZeit.zusammenfassen(zeiten);
    }

    public Lernstufe ziel(Long modulId) {
        return zielJeModul.getOrDefault(modulId, zielStufe);
    }

    public void setZiel(Long modulId, Lernstufe stufe) {
        if (stufe == zielStufe) {
            zielJeModul.remove(modulId);
        } else {
            zielJeModul.put(modulId, stufe);
        }
    }

    /** Gegenmaßnahme "Ziel-Stufe senken": alle Module eine Stufe tiefer (Rookie bleibt). */
    public void zieleSenken(Iterable<Long> modulIds) {
        for (Long id : modulIds) {
            Lernstufe jetzt = ziel(id);
            setZielOhneStandard(id, jetzt == Lernstufe.NERD ? Lernstufe.BOSS : Lernstufe.ROOKIE);
        }
    }

    private void setZielOhneStandard(Long id, Lernstufe stufe) {
        zielJeModul.put(id, stufe);
    }

    /** Die Nummer des gespeicherten Plans, der bearbeitet wird; null bei einem neuen Plan. */
    public Long planId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }

    public int zusatzWochen() { return zusatzWochen; }
    public int zusatzLimitStunden() { return zusatzLimitStunden; }
    public boolean langeEinheit() { return langeEinheit; }

    public void intensivVerlaengern() { zusatzWochen += 2; }
    public void limitErhoehen() { zusatzLimitStunden += 2; }
    public void einheitVerlaengern() { langeEinheit = true; }

    /** Die Optionen des Profils mit den Gegenmaßnahmen dieses Entwurfs (Intensivphase höchstens 6 Wochen, Limit höchstens 12 Stunden). */
    public LernOptionen angewendet(LernOptionen basis) {
        LernOptionen o = basis.mitIntensivWochen(Math.min(6, basis.intensivWochen() + zusatzWochen))
                .mitTageslimit(Math.min(12, basis.tageslimitStunden() + zusatzLimitStunden));
        return langeEinheit ? o.mitEinheit(Math.max(o.einheitMinuten(), 90)) : o;
    }

    /** Hat der Nutzer etwas eingegeben oder geändert? (für die Rückfrage beim Verlassen) */
    public boolean veraendert(LernplanEntwurf ausgang) {
        return !Objects.equals(name, ausgang.name) || !Objects.equals(semester, ausgang.semester)
                || !Objects.equals(planStart, ausgang.planStart) || zielStufe != ausgang.zielStufe
                || !lernfrei.equals(ausgang.lernfrei)
                || !zielJeModul.equals(ausgang.zielJeModul) || !abgewaehlt.equals(ausgang.abgewaehlt) || zusatzWochen != ausgang.zusatzWochen
                || zusatzLimitStunden != ausgang.zusatzLimitStunden || langeEinheit != ausgang.langeEinheit
                || !verschiebungen.equals(ausgang.verschiebungen) || !Objects.equals(materialAlsEinheiten, ausgang.materialAlsEinheiten)
                || !materialJeModul.equals(ausgang.materialJeModul)
                || !Objects.equals(mischStart, ausgang.mischStart);
    }

    /** Der Zustand für den Entwurf (nur Zahlen, Texte und Daten als Text). */
    public record Daten(String name, int semesterNummer, String semesterText, String planStart, String zielStufe,
                        Map<Long, String> ziele, java.util.List<Zeit> lernfrei, int zusatzWochen, int zusatzLimitStunden,
                        boolean langeEinheit, java.util.List<Long> abgewaehlt, java.util.List<Versch> verschiebungen,
                        Boolean materialAlsEinheiten, Map<Long, Boolean> materialModule, Long mischStart) {
        /** Entwürfe aus der Zeit vor den Verschiebungen und der Material-Option kennen die Felder nicht (null). */
        public Daten(String name, int semesterNummer, String semesterText, String planStart, String zielStufe, Map<Long, String> ziele,
                     java.util.List<Zeit> lernfrei, int zusatzWochen, int zusatzLimitStunden, boolean langeEinheit,
                     java.util.List<Long> abgewaehlt) {
            this(name, semesterNummer, semesterText, planStart, zielStufe, ziele, lernfrei, zusatzWochen, zusatzLimitStunden, langeEinheit,
                    abgewaehlt, null, null, null, null);
        }

        /** Entwürfe aus der Zeit vor dem Schalter je Modul kennen {@code materialModule} nicht (null). */
        public Daten(String name, int semesterNummer, String semesterText, String planStart, String zielStufe, Map<Long, String> ziele,
                     java.util.List<Zeit> lernfrei, int zusatzWochen, int zusatzLimitStunden, boolean langeEinheit,
                     java.util.List<Long> abgewaehlt, java.util.List<Versch> verschiebungen, Boolean materialAlsEinheiten) {
            this(name, semesterNummer, semesterText, planStart, zielStufe, ziele, lernfrei, zusatzWochen, zusatzLimitStunden, langeEinheit,
                    abgewaehlt, verschiebungen, materialAlsEinheiten, null, null);
        }

        /** Entwürfe aus der Zeit vor "Neu mischen" kennen {@code mischStart} nicht (null). */
        public Daten(String name, int semesterNummer, String semesterText, String planStart, String zielStufe, Map<Long, String> ziele,
                     java.util.List<Zeit> lernfrei, int zusatzWochen, int zusatzLimitStunden, boolean langeEinheit,
                     java.util.List<Long> abgewaehlt, java.util.List<Versch> verschiebungen, Boolean materialAlsEinheiten,
                     Map<Long, Boolean> materialModule) {
            this(name, semesterNummer, semesterText, planStart, zielStufe, ziele, lernfrei, zusatzWochen, zusatzLimitStunden, langeEinheit,
                    abgewaehlt, verschiebungen, materialAlsEinheiten, materialModule, null);
        }

        /** Ein lernfreier Zeitraum als Text (ISO-Daten). */
        public record Zeit(String von, String bis) { }

        /** Eine von Hand verschobene Einheit: der Platz im Vorschlag der Analyse und der gewählte (Daten als ISO-Text, Zeiten in Minuten). */
        public record Versch(long modulId, String vonDatum, int vonStart, int vonDauer, String nachDatum, int nachStart, int nachDauer) { }
    }

    public Daten alsDaten() {
        Map<Long, String> ziele = new HashMap<>();
        zielJeModul.forEach((id, stufe) -> ziele.put(id, stufe.name()));
        return new Daten(name, semester.nummer(), semester.text(), planStart.toString(), zielStufe.name(), ziele,
                lernfrei.stream().map(z -> new Daten.Zeit(z.von().toString(), z.bis().toString())).toList(), zusatzWochen,
                zusatzLimitStunden, langeEinheit, abgewaehlt.stream().sorted().toList(),
                verschiebungen.stream().map(v -> new Daten.Versch(v.original().modulId(), v.original().datum().toString(),
                        v.original().startMinute(), v.original().dauerMinuten(), v.neu().datum().toString(), v.neu().startMinute(),
                        v.neu().dauerMinuten())).toList(), materialAlsEinheiten, new HashMap<>(materialJeModul), mischStart);
    }

    /** Baut den Entwurf aus gespeicherten Daten; @throws EntwurfUnlesbar bei fehlenden oder falschen Werten */
    public static LernplanEntwurf aus(Daten d) {
        try {
            LernplanEntwurf e = new LernplanEntwurf(LocalDate.parse(d.planStart()), Lernstufe.valueOf(d.zielStufe()),
                    new LernplanSemester.Wahl(d.semesterNummer(), d.semesterText()));
            e.setName(d.name());
            if (d.ziele() != null) {
                d.ziele().forEach((id, stufe) -> e.zielJeModul.put(id, Lernstufe.valueOf(stufe)));
            }
            if (d.lernfrei() != null) {
                e.setLernfrei(d.lernfrei().stream().map(z -> new LernfreieZeit.Zeitraum(LocalDate.parse(z.von()), LocalDate.parse(z.bis()))).toList());
            }
            if (d.abgewaehlt() != null) { // alte Entwürfe kennen das Feld nicht: alle angehakt
                e.abgewaehlt.addAll(d.abgewaehlt());
            }
            if (d.verschiebungen() != null) { // alte Entwürfe kennen das Feld nicht: nichts verschoben
                d.verschiebungen().forEach(v -> e.verschiebungen.add(new Verschiebung(
                        new LernplanAnalyse.Einheit(v.modulId(), LocalDate.parse(v.vonDatum()), v.vonStart(), v.vonDauer()),
                        new LernplanAnalyse.Einheit(v.modulId(), LocalDate.parse(v.nachDatum()), v.nachStart(), v.nachDauer()))));
            }
            e.materialAlsEinheiten = d.materialAlsEinheiten();
            e.mischStart = d.mischStart();
            if (d.materialModule() != null) { // alte Entwürfe kennen den Schalter je Modul nicht
                e.materialJeModul.putAll(d.materialModule());
            }
            e.zusatzWochen = Math.max(0, d.zusatzWochen());
            e.zusatzLimitStunden = Math.max(0, d.zusatzLimitStunden());
            e.langeEinheit = d.langeEinheit();
            return e;
        } catch (RuntimeException fehler) {
            throw new EntwurfUnlesbar(fehler);
        }
    }

    /** Übernimmt alle Werte eines anderen Entwurfs (der Ablauf behält sein Objekt und seine Bindungen). */
    public void uebernehmenVon(LernplanEntwurf anderer) {
        name = anderer.name;
        semester = anderer.semester;
        planStart = anderer.planStart;
        zielStufe = anderer.zielStufe;
        lernfrei = anderer.lernfrei;
        zielJeModul.clear();
        zielJeModul.putAll(anderer.zielJeModul);
        abgewaehlt.clear();
        abgewaehlt.addAll(anderer.abgewaehlt);
        zusatzWochen = anderer.zusatzWochen;
        zusatzLimitStunden = anderer.zusatzLimitStunden;
        langeEinheit = anderer.langeEinheit;
        verschiebungen.clear();
        verschiebungen.addAll(anderer.verschiebungen);
        materialAlsEinheiten = anderer.materialAlsEinheiten;
        materialJeModul.clear();
        materialJeModul.putAll(anderer.materialJeModul);
        mischStart = anderer.mischStart;
    }

    /** Eine unabhängige Kopie (Ausgangszustand für {@link #veraendert}). */
    public LernplanEntwurf kopie() {
        LernplanEntwurf k = new LernplanEntwurf(planStart, zielStufe, semester);
        k.name = name;
        k.lernfrei = lernfrei;
        k.zielJeModul.putAll(zielJeModul);
        k.abgewaehlt.addAll(abgewaehlt);
        k.zusatzWochen = zusatzWochen;
        k.zusatzLimitStunden = zusatzLimitStunden;
        k.langeEinheit = langeEinheit;
        k.verschiebungen.addAll(verschiebungen);
        k.materialAlsEinheiten = materialAlsEinheiten;
        k.materialJeModul.putAll(materialJeModul);
        k.mischStart = mischStart;
        k.planId = planId;
        return k;
    }
}
