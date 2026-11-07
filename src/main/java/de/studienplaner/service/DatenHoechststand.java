package de.studienplaner.service;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Die Regeln für den Höchststand in {@code stand.txt} (rein, ohne Spring und JavaFX): Beim Beenden ersetzt der aktuelle Stand den
 * gespeicherten nur, wenn er in KEINEM Wert niedriger ist (Profile, Module, Versuche, Profil-Nummern). So überschreibt ein Verlust
 * nie den guten Stand, und die Warnung beim Start kommt bei jedem Start wieder, bis der Nutzer den Stand übernimmt.
 */
public final class DatenHoechststand {

    private DatenHoechststand() {
    }

    /** Darf {@code aktuell} den gespeicherten Höchststand ersetzen? Ja ohne gespeicherten Stand oder wenn nichts niedriger ist. */
    public static boolean ersetzt(Optional<DatenStand> hoechst, DatenStand aktuell) {
        if (hoechst.isEmpty()) {
            return true;
        }
        DatenStand h = hoechst.get();
        return aktuell.profile() >= h.profile() && aktuell.module() >= h.module() && aktuell.versuche() >= h.versuche()
                && aktuell.profilIds().containsAll(h.profilIds());
    }

    /**
     * Der Höchststand nach einem bewussten Löschen von Profilen: Es verschwindet genau, was zwischen {@code vorher} und {@code nachher}
     * gelöscht wurde (Profile, ihre Module und Versuche); ein schon vorhandener Verlust bleibt dabei sichtbar.
     */
    public static DatenStand nachLoeschen(DatenStand hoechst, DatenStand vorher, DatenStand nachher) {
        Set<Long> weg = new HashSet<>(vorher.profilIds());
        weg.removeAll(nachher.profilIds());
        Set<Long> ids = new HashSet<>(hoechst.profilIds());
        ids.removeAll(weg);
        int profile = Math.max(0, hoechst.profile() - (hoechst.profilIds().size() - ids.size()));
        return new DatenStand(profile, Math.max(0, hoechst.module() - Math.max(0, vorher.module() - nachher.module())),
                Math.max(0, hoechst.versuche() - Math.max(0, vorher.versuche() - nachher.versuche())), ids);
    }

    /**
     * Der Höchststand nach einem bewussten Löschen EINZELNER Module oder Versuche: Bleiben danach noch mindestens {@value DatenStandPruefung#GRENZE_PROZENT} % des Stands VOR
     * dem Löschen übrig (Module und Versuche je für sich), verschwindet genau das Gelöschte auch aus dem Höchststand ({@link #nachLoeschen}).
     * Sonst (viel auf einmal weg) bleibt der Höchststand und die Warnung beim Start; ein schon vorhandener Verlust bleibt immer sichtbar.
     *
     * @return der neue Höchststand; leer = unverändert lassen
     */
    public static Optional<DatenStand> nachEinzelnemLoeschen(DatenStand hoechst, DatenStand vorher, DatenStand nachher) {
        boolean wenigWeg = nachher.module() * 100L >= vorher.module() * (long) DatenStandPruefung.GRENZE_PROZENT
                && nachher.versuche() * 100L >= vorher.versuche() * (long) DatenStandPruefung.GRENZE_PROZENT;
        if (!wenigWeg || (nachher.module() == vorher.module() && nachher.versuche() == vorher.versuche())) {
            return Optional.empty();
        }
        return Optional.of(nachLoeschen(hoechst, vorher, nachher));
    }
}
