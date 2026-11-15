package de.studienplaner.service;

import java.util.List;
import java.util.Set;

/**
 * Ein Eintrag im Bereich-Register ({@link AppBereiche}): ein großer Teil der App, den man pro Profil ein- und ausschalten kann
 * (Studium, Lernen, Arbeit), oder ein fester Teil, der immer an ist (Kalender). Nicht zu verwechseln mit einem Modulbereich.
 *
 * @param schluessel   feste Kennung (Speicherung pro Profil, Abhängigkeiten)
 * @param name         wie der Bereich in den Einstellungen heißt
 * @param symbol       das Piktogramm der Zeile in den Einstellungen
 * @param beschreibung ein kurzer Satz in den Einstellungen
 * @param abschaltbar  false = immer an, ohne Schalter
 * @param gruppe       die Menügruppe der Leiste, in der {@code liste} steht (mehrere Bereiche dürfen sich eine teilen)
 * @param liste        die Seiten in der Liste der Gruppe, oben nach unten
 * @param kacheln      die Kacheln im Menü, in dieser Reihenfolge
 * @param weitere      Seiten des Bereichs ohne Listeneintrag (zum Beispiel ein Import)
 * @param tipps        IDs von Tipps, die zu diesem Bereich gehören, ohne auf eine seiner Seiten zu verlinken
 * @param braucht      Schlüssel der Bereiche, ohne die dieser nicht arbeitet (Lernen braucht Studium)
 */
public record AppBereich(String schluessel, String name, MenueSymbol symbol, String beschreibung, boolean abschaltbar,
                         NavigationsGruppe gruppe, List<Navigationsziel> liste, List<Kachel> kacheln,
                         Set<Navigationsziel> weitere, Set<String> tipps, Set<String> braucht) {

    /**
     * Eine Kachel im Menü.
     *
     * @param zeile die graue Zeile unter dem Titel ({LP} wird durch die Bezeichnung der Punkte ersetzt)
     */
    public record Kachel(Navigationsziel ziel, String titel, String zeile, MenueSymbol symbol) {
    }

    /** Gehört die Seite zu diesem Bereich (Liste, Kachel oder weitere Seite)? */
    public boolean enthaelt(Navigationsziel ziel) {
        return liste.contains(ziel) || weitere.contains(ziel) || kacheln.stream().anyMatch(k -> k.ziel() == ziel);
    }
}
