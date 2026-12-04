package de.studienplaner.service;

/**
 * Die EINZIGE Rechnung für "offene Punkte" (rein): Offen im Profil = Gesamt-LP des Profils (Profilangabe) minus erreichte LP,
 * mindestens 0. Offen in einem Bereich = nötige LP des Bereichs (Pflicht-LP) minus dort erreichte LP, mindestens 0; ohne Angabe der
 * nötigen LP gibt es keine Zahl (die Anzeige zeigt "–"). Die Summe der Module zählt nie, denn Wahlpflichtmodule würden sie weit
 * über die Gesamt-LP treiben. Die erreichten LP werden anderswo definiert und hier nur übernommen.
 */
public final class OffeneLp {

    private OffeneLp() {
    }

    /** Offene LP des Profils als Zahl (0, wenn die Gesamt-LP fehlen); dieselbe Rechnung wie {@link #profil}. */
    public static int profilZahl(int gesamtCp, int erreichteCp) {
        Integer offen = profil(gesamtCp, erreichteCp);
        return offen == null ? 0 : offen;
    }

    /** Offene LP des Profils; null, wenn die Gesamt-LP fehlen (null oder kleiner als 1). */
    public static Integer profil(Integer gesamtCp, int erreichteCp) {
        return gesamtCp == null || gesamtCp < 1 ? null : Math.max(0, gesamtCp - erreichteCp);
    }

    /** Offene LP eines Bereichs; null, wenn der Bereich keine nötigen LP hat (0 oder weniger). */
    public static Integer bereich(int noetigeCp, int erreichteCp) {
        return noetigeCp <= 0 ? null : Math.max(0, noetigeCp - erreichteCp);
    }

    /** "117 von 180 LP" (mit der gewählten Bezeichnung) bzw. "–" ohne Zahl. */
    public static String text(Integer offen, int von) {
        return offen == null ? "–" : offen + Sprache.t(" von ", " of ") + von + " " + Leistungseinheit.name();
    }
}
