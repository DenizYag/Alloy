package de.studienplaner.service;

import de.studienplaner.service.TippText.Tipp;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * Die Diashow der Tipps (rein, ohne JavaFX; Zufall und Uhr sind austauschbar). Die Tipps kommen gemischt und ohne Wiederholung, bis
 * alle gezeigt wurden; danach wird neu gemischt, der erste des neuen Durchgangs ist nie der letzte des alten. Auf einer Seite mit
 * eigenen Tipps kommen nur diese (kein Tipp zu einer anderen Seite); eine Seite ohne eigene Tipps zeigt alle. Ein Tipp wechselt nach {@value #ANZEIGE_MS} ms; solange
 * pausiert ist (Maus über dem Tipp), läuft die Zeit nicht, danach beginnt die volle Anzeigedauer von vorn. Passt ein Tipp nicht in
 * die freie Breite (der Aufrufer sagt es mit einem Prüfer), wird er übersprungen; passt keiner, gibt es keinen Tipp.
 * Ausgeschaltet gibt es nie einen.
 */
public final class TippAuswahl {

    /** Wie lange ein Tipp steht (fest, nicht einstellbar). */
    public static final long ANZEIGE_MS = 6_000;

    private final List<Tipp> tipps;
    private final Random zufall;
    private final LongSupplier uhr;
    private final Deque<Tipp> warteschlange = new ArrayDeque<>();
    /** Die Tipps der gezeigten Seite (ohne eigene: alle). */
    private List<Tipp> vorrat;
    private Tipp aktuell;
    private long seit;
    private boolean aktiv = true;
    private boolean pause;

    public TippAuswahl(List<Tipp> tipps, Random zufall, LongSupplier uhr) {
        this.tipps = List.copyOf(tipps);
        this.vorrat = this.tipps;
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

    public Tipp aktuell() {
        return aktuell;
    }

    /**
     * Pausiert die Diashow (Maus über dem Tipp) oder lässt sie weiterlaufen; nach der Pause beginnt die volle Anzeigedauer von vorn.
     */
    public void pausieren(boolean pausiert) {
        if (this.pause && !pausiert) {
            seit = uhr.getAsLong();
        }
        this.pause = pausiert;
    }

    /**
     * Seitenwechsel: Hat die Seite eigene Tipps, kommen nur diese (gemischt); sonst alle.
     *
     * @param passt sagt, ob ein Tipp in die freie Breite passt; null = alle
     * @return der neue Tipp; null, wenn ausgeschaltet oder keiner passt
     */
    public Tipp seitenwechsel(Navigationsziel seite, Predicate<Tipp> passt) {
        warteschlange.clear();
        List<Tipp> eigene = seite == null ? List.of() : tipps.stream().filter(t -> t.seite() == seite).toList();
        vorrat = eigene.isEmpty() ? tipps : eigene;
        warteschlange.addAll(gemischt(vorrat));
        return weiter(passt);
    }

    /** Der nächste Tipp der Diashow (sofort, ohne auf die Zeit zu achten); null, wenn ausgeschaltet oder keiner passt. */
    public Tipp weiter(Predicate<Tipp> passt) {
        if (!aktiv || tipps.isEmpty()) {
            aktuell = null;
            return null;
        }
        Tipp davor = aktuell;
        // Passt keiner (z. B. vor dem ersten Layout), bleibt die Reihenfolge unberührt: Die Seitentipps gehen nicht verloren.
        List<Tipp> vorher = new ArrayList<>(warteschlange);
        for (int versuch = 0; versuch < 2 * vorrat.size(); versuch++) {
            Tipp kandidat = naechster(davor);
            if (kandidat == davor && vorrat.size() > 1 && versuch < vorrat.size()) {
                continue; // nie derselbe Tipp zweimal hintereinander (außer er ist der einzige, der passt)
            }
            if (passt == null || passt.test(kandidat)) {
                aktuell = kandidat;
                seit = uhr.getAsLong();
                return aktuell;
            }
        }
        warteschlange.clear();
        warteschlange.addAll(vorher);
        aktuell = null;
        seit = uhr.getAsLong();
        return null;
    }

    /**
     * Der Takt: wechselt, wenn die Anzeigedauer um ist und nicht pausiert wird, oder wenn noch keiner da ist.
     *
     * @return der gezeigte Tipp (nach einem möglichen Wechsel)
     */
    public Tipp aktualisieren(Predicate<Tipp> passt) {
        if (!aktiv) {
            return null;
        }
        if (aktuell == null || !pause && uhr.getAsLong() - seit >= ANZEIGE_MS) {
            return weiter(passt);
        }
        return aktuell;
    }

    /** Wie lange es noch bis zum nächsten Wechsel dauert (bei Pause volle Dauer). */
    public long restMs() {
        return pause ? ANZEIGE_MS : Math.max(0, ANZEIGE_MS - (uhr.getAsLong() - seit));
    }

    private Tipp naechster(Tipp letzter) {
        if (warteschlange.isEmpty()) {
            List<Tipp> runde = gemischt(vorrat);
            // Der erste Tipp des neuen Durchgangs ist nie der letzte des alten (wenn es mehr als einen gibt).
            if (runde.size() > 1 && runde.get(0) == letzter) {
                Collections.swap(runde, 0, 1 + zufall.nextInt(runde.size() - 1));
            }
            warteschlange.addAll(runde);
        }
        return warteschlange.poll();
    }

    /** Ein Durchgang: jeder Tipp so oft wie sein Gewicht ({@link TippText#gewicht}), gemischt, nie zweimal derselbe direkt hintereinander. */
    private List<Tipp> gemischt(List<Tipp> liste) {
        List<Tipp> kopie = new ArrayList<>();
        for (Tipp tipp : liste) {
            kopie.addAll(Collections.nCopies(TippText.gewicht(tipp), tipp));
        }
        Collections.shuffle(kopie, zufall);
        for (int i = 1; i < kopie.size(); i++) {
            for (int j = i + 1; j < kopie.size() && kopie.get(i) == kopie.get(i - 1); j++) {
                if (kopie.get(j) != kopie.get(i - 1)) {
                    Collections.swap(kopie, i, j); // eine spätere Nachbarschaft prüft die Schleife, wenn sie dort ankommt
                }
            }
        }
        return kopie;
    }
}
