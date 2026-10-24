package de.studienplaner.service;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Die Standardreihenfolge der Modulliste (rein): nach Bereich in der Reihenfolge der Modulbereiche (wie die Seite Modulbereiche sie
 * zeigt; Module ohne Bereich zuletzt), innerhalb eines Bereichs nach empfohlenem Semester aufsteigend (ohne Angabe zuletzt), dann nach
 * Name mit den deutschen Regeln des Collators (Umlaute wie ihre Grundbuchstaben, Groß- und Kleinschreibung ohne Vorrang), zuletzt nach Id.
 */
public final class ModulReihenfolge {

    private ModulReihenfolge() {
    }

    /** @param bereichReihenfolge die Ids der Modulbereiche in der Reihenfolge, in der die Seite Modulbereiche sie zeigt */
    public static Comparator<ModulZeile> komparator(List<Long> bereichReihenfolge) {
        Collator collator = Collator.getInstance(Locale.GERMAN);
        collator.setStrength(Collator.SECONDARY);
        return Comparator
                .comparingInt((ModulZeile z) -> rang(bereichReihenfolge, z.bereichId()))
                .thenComparing(z -> z.regelsemester() == null ? Integer.MAX_VALUE : z.regelsemester())
                .thenComparing(ModulZeile::name, collator)
                .thenComparing(ModulZeile::name)
                .thenComparing(z -> z.id() == null ? 0L : z.id());
    }

    private static int rang(List<Long> reihenfolge, Long bereichId) {
        if (bereichId == null) {
            return Integer.MAX_VALUE;
        }
        int index = reihenfolge.indexOf(bereichId);
        return index < 0 ? Integer.MAX_VALUE - 1 : index;
    }
}
