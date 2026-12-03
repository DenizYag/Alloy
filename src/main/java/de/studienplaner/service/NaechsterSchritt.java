package de.studienplaner.service;

/**
 * Phase 2 (A4): die wichtigste offene Aktion im Menü (rein, ohne JavaFX und Spring), nach fester Reihenfolge: Überfälliges, Klausur in
 * höchstens {@link #KLAUSUR_TAGE} Tagen ohne Lernplan, Einsätze von gestern ohne Status, Lohn oder Gehalt offen; sonst „Alles erledigt“.
 * Der Dienst setzt die Zahlen unsichtbarer Bereiche auf 0.
 */
public final class NaechsterSchritt {

    public static final int KLAUSUR_TAGE = 7;

    /** @param klausurModul Modul der nächsten Klausur ohne Lernplan (null = keine), {@code klausurInTagen} ab heute */
    /** Runde 15 (12): {@code vertrag} = der Vertrag mit der nächsten Kündigungsfrist in höchstens 30 Tagen (null = keiner). */
    /** {@code frist} = die Bewerbung mit einer Frist in höchstens 3 Tagen (null = keine), {@code fristInTagen} ab heute. */
    public record Lage(int ueberfaellig, String klausurModul, int klausurInTagen, int einsaetzeOhneStatus, int lohnOffen,
                       VertragsFrist.Stand vertrag, String fristFirma, int fristInTagen, String bewerbungsZiel) {
        /** {@code bewerbungsZiel} = Text „Noch n Bewerbungen …“, solange das Bewerbungsziel offen ist (null = keins oder erreicht). */
        public Lage(int ueberfaellig, String klausurModul, int klausurInTagen, int einsaetzeOhneStatus, int lohnOffen,
                    VertragsFrist.Stand vertrag, String fristFirma, int fristInTagen) {
            this(ueberfaellig, klausurModul, klausurInTagen, einsaetzeOhneStatus, lohnOffen, vertrag, fristFirma, fristInTagen, null);
        }

        public Lage(int ueberfaellig, String klausurModul, int klausurInTagen, int einsaetzeOhneStatus, int lohnOffen,
                    VertragsFrist.Stand vertrag) {
            this(ueberfaellig, klausurModul, klausurInTagen, einsaetzeOhneStatus, lohnOffen, vertrag, null, -1);
        }

        public Lage(int ueberfaellig, String klausurModul, int klausurInTagen, int einsaetzeOhneStatus, int lohnOffen) {
            this(ueberfaellig, klausurModul, klausurInTagen, einsaetzeOhneStatus, lohnOffen, null);
        }
    }

    /** @param ziel wohin ein Klick führt; null = nichts zu tun */
    public record Schritt(String text, Navigationsziel ziel) {
        /** Runde 15b: gehört der Schritt in die Übersicht dieser Gruppe (sein Ziel steht in ihrer Liste)? */
        public boolean gehoertZu(NavigationsGruppe gruppe) {
            return ziel != null && gruppe.equals(ziel.getGruppe());
        }
    }

    private NaechsterSchritt() {
    }

    public static Schritt waehlen(Lage l) {
        if (l.ueberfaellig() > 0) {
            return new Schritt(MotivationText.ueberfaellig(l.ueberfaellig()), Navigationsziel.LERNPLANER);
        }
        if (l.klausurModul() != null && l.klausurInTagen() >= 0 && l.klausurInTagen() <= KLAUSUR_TAGE) {
            return new Schritt(MotivationText.klausurOhnePlan(l.klausurModul(), l.klausurInTagen()), Navigationsziel.LERNPLANER);
        }
        if (l.fristFirma() != null) {
            return new Schritt(KarriereText.fristBald(l.fristFirma(), l.fristInTagen()), Navigationsziel.BEWERBUNGEN);
        }
        if (l.vertrag() != null) {
            VertragsFrist.Stand v = l.vertrag();
            return new Schritt(VertragText.naechsterSchritt(v.vertrag().name(), v.kuendbarBis(), v.tage()), Navigationsziel.FINANZEN);
        }
        // Das Bewerbungsziel steht hinter Fristen mit Datum (Klausur, Bewerbung, Kündigung), aber vor Einsätzen und Lohn: es ist
        // selbst gesetzt und lässt sich bis Zeitraumende nachholen, während offene Einsätze und Lohn nur Pflege sind.
        if (l.bewerbungsZiel() != null) {
            return new Schritt(l.bewerbungsZiel(), Navigationsziel.BEWERBUNGEN);
        }
        if (l.einsaetzeOhneStatus() > 0) {
            return new Schritt(MotivationText.einsaetzeOhneStatus(l.einsaetzeOhneStatus()), Navigationsziel.ARBEIT_EINSAETZE);
        }
        if (l.lohnOffen() > 0) {
            return new Schritt(MotivationText.lohnOffen(l.lohnOffen()), Navigationsziel.ARBEIT_EINSAETZE);
        }
        return new Schritt(MotivationText.ALLES_ERLEDIGT, null);
    }
}
