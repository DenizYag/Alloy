package de.studienplaner.service;

import de.studienplaner.model.Modulbereich;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Die EINE Reihenfolge der Modulbereiche (rein): nach gespeicherter Position aufsteigend; Bereiche ohne Position kommen nach denen
 * mit Position, untereinander alphabetisch (deutscher Collator); bei gleicher Position entscheidet der Name, zuletzt die Id.
 * Der {@code ModulbereichService} liefert die Bereiche in dieser Reihenfolge; Tabellen, Dropdowns, Modulliste und Statistik nutzen sie.
 */
public final class BereichsReihenfolge {

    private BereichsReihenfolge() {
    }

    public static Comparator<Modulbereich> komparator() {
        Collator collator = Collator.getInstance(Locale.GERMAN);
        collator.setStrength(Collator.SECONDARY);
        return Comparator
                .comparingInt((Modulbereich b) -> b.getPosition() == null ? Integer.MAX_VALUE : b.getPosition())
                .thenComparing(Modulbereich::getName, collator)
                .thenComparing(Modulbereich::getName)
                .thenComparing(b -> b.getId() == null ? 0L : b.getId());
    }

    public static List<Modulbereich> sortiert(Collection<Modulbereich> bereiche) {
        List<Modulbereich> liste = new ArrayList<>(bereiche);
        liste.sort(komparator());
        return liste;
    }
}
