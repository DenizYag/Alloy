package de.studienplaner.service;

/** Runde 9 (B3): beendet einen Satz mit genau einem Punkt, auch wenn er auf ein Datum wie „03.11.“ endet. */
public final class Satz {

    private Satz() {
    }

    /** „… am 03.11.“ bleibt, „… 5,0 km“ bekommt einen Punkt; ein echtes „…“ oder „!“/„?“ bleibt unverändert. */
    public static String ende(String satz) {
        String s = satz.stripTrailing();
        return s.endsWith(".") || s.endsWith("…") || s.endsWith("!") || s.endsWith("?") ? s : s + ".";
    }
}
