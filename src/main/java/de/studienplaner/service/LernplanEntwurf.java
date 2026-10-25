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
    private LocalDate pauseVon;
    private LocalDate pauseBis;
    private final Map<Long, Lernstufe> zielJeModul = new HashMap<>();
    private int zusatzWochen;
    private int zusatzLimitStunden;
    private boolean langeEinheit;
    private Long planId;

    public LernplanEntwurf(LocalDate planStart, Lernstufe zielStufe, LernplanSemester.Wahl semester) {
        this.planStart = planStart;
        this.zielStufe = zielStufe;
        this.semester = semester;
    }

    public String name() { return name; }
    public LernplanSemester.Wahl semester() { return semester; }
    public LocalDate planStart() { return planStart; }
    public Lernstufe zielStufe() { return zielStufe; }
    public LocalDate pauseVon() { return pauseVon; }
    public LocalDate pauseBis() { return pauseBis; }

    public void setName(String name) { this.name = name == null ? "" : name; }

    /** Ein anderes Semester: Die Ziel-Stufen je Modul und die Gegenmaßnahmen gelten nur für das alte, sie werden zurückgesetzt. */
    public void setSemester(LernplanSemester.Wahl semester) {
        if (!Objects.equals(this.semester, semester)) {
            this.semester = semester;
            zielJeModul.clear();
            zusatzWochen = 0;
            zusatzLimitStunden = 0;
            langeEinheit = false;
        }
    }
    public void setPlanStart(LocalDate planStart) { this.planStart = planStart; }

    /** Ändert die Standard-Ziel-Stufe; Module mit eigener Wahl behalten sie nicht (die Standardwahl gilt für alle). */
    public void setZielStufe(Lernstufe zielStufe) {
        this.zielStufe = zielStufe;
        zielJeModul.clear();
    }

    public void setPause(LocalDate von, LocalDate bis) {
        this.pauseVon = von;
        this.pauseBis = bis;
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
        return langeEinheit ? o.mitEinheit(90) : o;
    }

    /** Hat der Nutzer etwas eingegeben oder geändert? (für die Rückfrage beim Verlassen) */
    public boolean veraendert(LernplanEntwurf ausgang) {
        return !Objects.equals(name, ausgang.name) || !Objects.equals(semester, ausgang.semester)
                || !Objects.equals(planStart, ausgang.planStart) || zielStufe != ausgang.zielStufe
                || !Objects.equals(pauseVon, ausgang.pauseVon) || !Objects.equals(pauseBis, ausgang.pauseBis)
                || !zielJeModul.equals(ausgang.zielJeModul) || zusatzWochen != ausgang.zusatzWochen
                || zusatzLimitStunden != ausgang.zusatzLimitStunden || langeEinheit != ausgang.langeEinheit;
    }

    /** Eine unabhängige Kopie (Ausgangszustand für {@link #veraendert}). */
    public LernplanEntwurf kopie() {
        LernplanEntwurf k = new LernplanEntwurf(planStart, zielStufe, semester);
        k.name = name;
        k.pauseVon = pauseVon;
        k.pauseBis = pauseBis;
        k.zielJeModul.putAll(zielJeModul);
        k.zusatzWochen = zusatzWochen;
        k.zusatzLimitStunden = zusatzLimitStunden;
        k.langeEinheit = langeEinheit;
        k.planId = planId;
        return k;
    }
}
