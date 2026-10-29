package de.studienplaner.service;

import java.util.List;

/**
 * Ein gespeicherter Lernplan, wie die Seite Lernplaner ihn zeigt (rein). Gespeichert werden Pläne erst ab dem nächsten Ausbau; die
 * Seite zeigt alles, was ihr der Service gibt.
 *
 * @param semester Text wie "WiSe 2026/27"
 * @param aktiv    der Plan, der im Menü und in Heute gilt (höchstens einer)
 */
public record LernplanPlan(Long id, String name, String semester, boolean aktiv, int offeneEinheiten, List<ModulFortschritt> module,
                           EntwurfInfo entwurf) {

    /**
     * Ein unvollständiger Plan (Entwurf) in der Liste: noch nicht gespeichert, ohne Module im Plan.
     *
     * @param entwurfId Nummer des Entwurfs
     * @param module    Anzahl der Module, falls bekannt (sonst null)
     * @param status    "Unvollständig, Schritt 2 von 3, zuletzt bearbeitet gestern."
     */
    public record EntwurfInfo(Long entwurfId, int schritt, int schritteGesamt, Integer module, String status) { }

    /** Ein gespeicherter Plan. */
    public LernplanPlan(Long id, String name, String semester, boolean aktiv, int offeneEinheiten, List<ModulFortschritt> module) {
        this(id, name, semester, aktiv, offeneEinheiten, module, null);
    }

    /** Ein Plan ohne Nummer (Anzeige-Tests). */
    public LernplanPlan(String name, String semester, boolean aktiv, List<ModulFortschritt> module) {
        this(null, name, semester, aktiv, 0, module, null);
    }

    public boolean istEntwurf() {
        return entwurf != null;
    }

    /** Die Modulzahl für die Liste: bei einem Entwurf ohne bekannte Zahl "–". */
    public String modulText() {
        return entwurf == null ? String.valueOf(module.size()) : entwurf.module() == null ? "–" : String.valueOf(entwurf.module());
    }

    /**
     * Der Fortschritt eines Moduls im Plan.
     *
     * @param geplantMin  alle geplanten Minuten des Moduls im Plan
     * @param erledigtMin davon erledigt (abgehakt), nie mehr als geplant
     * @param bonusMin    zusätzlich erledigt über das Ziel hinaus (auch von Hand angelegte Lerneinheiten, siehe {@link LernFortschritt})
     */
    public record ModulFortschritt(String modul, Lernstufe ziel, Lernstufenbewertung.Stufe ist, int erledigtMin, int geplantMin,
                                   int bonusMin) {

        /** Ohne Bonus (Anzeige-Tests). */
        public ModulFortschritt(String modul, Lernstufe ziel, Lernstufenbewertung.Stufe ist, int erledigtMin, int geplantMin) {
            this(modul, ziel, ist, erledigtMin, geplantMin, 0);
        }

        /** Erledigt ÷ geplant in ganzen Prozent (0 ohne Planung, höchstens 100). */
        public int prozent() {
            return geplantMin <= 0 ? 0 : (int) Math.min(100, Math.round(erledigtMin * 100.0 / geplantMin));
        }
    }

    public LernplanPlan {
        module = List.copyOf(module);
    }

    public int anzahlModule() {
        return module.size();
    }

    /** Der Bonus des ganzen Plans: alles, was über die Ziele hinaus erledigt wurde. */
    public int bonusMin() {
        return module.stream().mapToInt(ModulFortschritt::bonusMin).sum();
    }

    /** Fortschritt des ganzen Plans: alle erledigten durch alle geplanten Minuten. */
    public int prozent() {
        long geplant = module.stream().mapToLong(ModulFortschritt::geplantMin).sum();
        long erledigt = module.stream().mapToLong(ModulFortschritt::erledigtMin).sum();
        return geplant <= 0 ? 0 : (int) Math.min(100, Math.round(erledigt * 100.0 / geplant));
    }
}
