package de.studienplaner.service;

import de.studienplaner.service.TippText.Tipp;

import java.util.List;
import java.util.Random;
import java.util.function.LongSupplier;

/**
 * Wählt den Tipp für die Leiste (rein, ohne JavaFX; Zufall und Uhr sind austauschbar). Nie derselbe Tipp zweimal hintereinander;
 * ein Tipp zur aktuellen Seite hat Vorrang, sonst kommt ein allgemeiner. Bei jedem Seitenwechsel gibt es einen neuen Tipp
 * ({@link #wechseln}), bleibt die Seite offen, nach {@value #WECHSEL_MS} ms ({@link #aktualisieren}). Ausgeschaltet gibt es keinen.
 */
public final class TippAuswahl {

    public static final long WECHSEL_MS = 60_000;

    private final List<Tipp> tipps;
    private final Random zufall;
    private final LongSupplier uhr;
    private Tipp aktuell;
    private long seit;
    private boolean aktiv = true;

    public TippAuswahl(List<Tipp> tipps, Random zufall, LongSupplier uhr) {
        this.tipps = List.copyOf(tipps);
        this.zufall = zufall;
        this.uhr = uhr;
    }

    /** Schaltet die Tipps ein oder aus; ausgeschaltet vergisst die Auswahl den gezeigten Tipp. */
    public void setAktiv(boolean aktiv) {
        this.aktiv = aktiv;
        if (!aktiv) {
            aktuell = null;
        }
    }

    public boolean istAktiv() {
        return aktiv;
    }

    /** Ein neuer Tipp für die Seite (Seitenwechsel); null, wenn ausgeschaltet. */
    public Tipp wechseln(Navigationsziel seite) {
        if (!aktiv || tipps.isEmpty()) {
            return null;
        }
        aktuell = waehlen(seite);
        seit = uhr.getAsLong();
        return aktuell;
    }

    /** Der gezeigte Tipp; nach einer Minute oder wenn noch keiner da ist ein neuer; null, wenn ausgeschaltet. */
    public Tipp aktualisieren(Navigationsziel seite) {
        if (!aktiv) {
            return null;
        }
        return aktuell == null || uhr.getAsLong() - seit >= WECHSEL_MS ? wechseln(seite) : aktuell;
    }

    private Tipp waehlen(Navigationsziel seite) {
        List<Tipp> andere = tipps.stream().filter(t -> t != aktuell).toList();
        List<Tipp> passend = seite == null ? List.of() : andere.stream().filter(t -> t.seite() == seite).toList();
        List<Tipp> allgemein = andere.stream().filter(t -> t.seite() == null).toList();
        List<Tipp> pool = !passend.isEmpty() ? passend : !allgemein.isEmpty() ? allgemein : !andere.isEmpty() ? andere : tipps;
        return pool.get(zufall.nextInt(pool.size()));
    }
}
