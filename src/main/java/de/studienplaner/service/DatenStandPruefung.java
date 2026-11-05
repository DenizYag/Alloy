package de.studienplaner.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Vergleicht den gespeicherten mit dem aktuellen Datenstand (reine Klasse, kein Spring, kein JavaFX). Warnung, wenn ein Profil
 * fehlt oder Profile, Module oder Versuche unter {@value #GRENZE_PROZENT} % des gespeicherten Werts liegen. Mehr Daten, gleich viele
 * oder kein gespeicherter Stand (erste Installation, kaputte Datei) sind kein Grund.
 */
public final class DatenStandPruefung {

    public static final int GRENZE_PROZENT = 80;

    private DatenStandPruefung() {
    }

    /** @return der Warntext; leer, wenn alles in Ordnung ist oder es nichts zu vergleichen gibt */
    public static Optional<String> pruefen(Optional<DatenStand> gespeichert, DatenStand aktuell) {
        if (gespeichert.isEmpty()) {
            return Optional.empty();
        }
        DatenStand alt = gespeichert.get();
        Set<Long> fehlend = new HashSet<>(alt.profilIds());
        fehlend.removeAll(aktuell.profilIds());

        List<String> teile = new ArrayList<>();
        boolean profileWenig = zuWenig(aktuell.profile(), alt.profile());
        if (profileWenig || (!fehlend.isEmpty() && aktuell.profile() < alt.profile())) {
            teile.add(DatenSicherungText.teilStatt("Profile", aktuell.profile(), alt.profile()));
        } else if (!fehlend.isEmpty()) { // ein Profil wurde ersetzt: die Zahl stimmt, die Nummer nicht
            teile.add(DatenSicherungText.profileFehlen(fehlend.size()));
        }
        if (zuWenig(aktuell.module(), alt.module())) {
            teile.add(DatenSicherungText.teilStatt("Module", aktuell.module(), alt.module()));
        }
        if (zuWenig(aktuell.versuche(), alt.versuche())) {
            teile.add(DatenSicherungText.teilStatt("Versuche", aktuell.versuche(), alt.versuche()));
        }
        return teile.isEmpty() ? Optional.empty() : Optional.of(DatenSicherungText.datenFehlen(teile));
    }

    /** Unter der Grenze: 79 von 100 ja, 80 von 100 nein (ganzzahlig gerechnet, keine Rundung). */
    private static boolean zuWenig(int ist, int war) {
        return ist * 100L < war * (long) GRENZE_PROZENT;
    }
}
