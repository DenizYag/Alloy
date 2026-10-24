package de.studienplaner.service;

import java.util.Locale;

/** Schlüsselwörter in Bereichsnamen (Groß-/Kleinschreibung egal): eine Stelle für Farbvorschlag, Wertungsvorschlag und Abgleich. */
public final class BereichsSchluesselwort {

    private BereichsSchluesselwort() {
    }

    /** Enthält der Name das Wort (ohne Beachtung der Groß-/Kleinschreibung)? */
    public static boolean enthaelt(String name, String wort) {
        return name != null && name.toLowerCase(Locale.ROOT).contains(wort.toLowerCase(Locale.ROOT));
    }

    /**
     * Ein freier Wahlbereich ("Freier Wahlbereich", "Wahlbereich ..."): seine Module stehen nicht im Modulhandbuch. Ein
     * "Wahlpflichtbereich" ist keiner.
     */
    public static boolean istFreierWahlbereich(String name) {
        return enthaelt(name, "wahlbereich") && !enthaelt(name, "wahlpflicht");
    }
}
