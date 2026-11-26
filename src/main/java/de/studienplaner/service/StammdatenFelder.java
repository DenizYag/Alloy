package de.studienplaner.service;

import java.util.List;
import java.util.Set;

/**
 * Runde 9 (6b): welches Stammdaten-Feld für welche Bereiche zählt, an EINER Stelle (rein). Onboarding (Schritt 2) und der Reiter
 * „Stammdaten“ lesen beide hier. Ist kein passender Bereich an, ist das Feld ausgeblendet; sein Wert bleibt gespeichert.
 * Die Abschnitte sind zugleich die Seiten des Reiters (je eine ohne Scrollen).
 */
public final class StammdatenFelder {

    /** Ein Abschnitt des Reiters; {@code bereiche} leer = immer sichtbar, sonst sichtbar, wenn einer davon wirksam an ist. */
    public enum Abschnitt {
        PERSON("Person", Set.of()),
        STUDIUM("Studium", Set.of("STUDIUM")),
        ARBEIT("Arbeit", Set.of("ARBEIT")),
        FINANZEN("Finanzen", Set.of("LEBEN")), // Runde 10: Lifestyle ist ein Schalter (alles oder nichts)
        KOERPER("Körper", Set.of("LEBEN"));

        private final String titel;
        private final Set<String> bereiche;

        Abschnitt(String titel, Set<String> bereiche) {
            this.titel = titel;
            this.bereiche = bereiche;
        }

        public String titel() {
            return titel;
        }

        /** Sichtbar bei diesen ausgeschalteten Bereichen (gespeicherte Werte, {@link AppBereiche#wirksamAn}). */
        public boolean sichtbar(Set<String> aus) {
            return bereiche.isEmpty() || bereiche.stream().anyMatch(k -> AppBereiche.nachSchluessel(k).map(b -> AppBereiche.wirksamAn(b, aus))
                    .orElse(false));
        }

        /** Sichtbar, wenn genau diese Bereiche gewählt sind (Onboarding, noch nichts gespeichert). */
        public boolean sichtbarBei(Set<String> gewaehlt) {
            return bereiche.isEmpty() || bereiche.stream().anyMatch(gewaehlt::contains);
        }
    }

    /** Die Felder je Abschnitt (Schlüssel wie in {@link Stammdaten#alsTexte}, dazu die Studien-Angaben des Studiengangs). */
    public enum Feld {
        // Runde 10: Wohnort und Bundesland stehen bei der Person (Feiertage, Kirchensteuer, Steuern); die Daten bleiben, wo sie gespeichert sind
        NAME(Abschnitt.PERSON), GEBURTSDATUM(Abschnitt.PERSON), WOHNORT(Abschnitt.PERSON), BUNDESLAND(Abschnitt.PERSON), WOHNSITUATION(Abschnitt.PERSON),
        STUDIENGANG(Abschnitt.STUDIUM), ABSCHLUSS(Abschnitt.STUDIUM), HOCHSCHULE(Abschnitt.STUDIUM), STUDIENBEGINN(Abschnitt.STUDIUM),
        ANGERECHNETE_FACHSEMESTER(Abschnitt.STUDIUM), GESAMT_LP(Abschnitt.STUDIUM), REGELSTUDIENZEIT(Abschnitt.STUDIUM),
        START_LP(Abschnitt.STUDIUM), VERSUCHE(Abschnitt.STUDIUM), STUDIUM(Abschnitt.STUDIUM), STUDIENART(Abschnitt.STUDIUM), KM_UNI(Abschnitt.STUDIUM),
        UNI_TAGE(Abschnitt.STUDIUM), SEMESTERBEITRAG(Abschnitt.STUDIUM), BAFOEG(Abschnitt.STUDIUM), BAFOEG_BIS(Abschnitt.STUDIUM),
        BAFOEG_DARLEHEN(Abschnitt.STUDIUM), BAFOEG_HOECHSTDAUER(Abschnitt.STUDIUM),
        BESCHAEFTIGUNG(Abschnitt.ARBEIT), STEUERKLASSE(Abschnitt.ARBEIT), KIRCHENSTEUER(Abschnitt.ARBEIT),
        KV(Abschnitt.ARBEIT), KASSE(Abschnitt.ARBEIT), ZUSATZBEITRAG(Abschnitt.ARBEIT), PKV_BEITRAG(Abschnitt.ARBEIT), RENTENPFLICHT(Abschnitt.ARBEIT),
        KM_ARBEIT(Abschnitt.ARBEIT), ARBEITS_TAGE(Abschnitt.ARBEIT), HOMEOFFICE_TAGE(Abschnitt.ARBEIT), VERKEHRSMITTEL(Abschnitt.ARBEIT),
        BRUTTO_JAHR(Abschnitt.ARBEIT), LOHNSTEUER_EINBEHALTEN(Abschnitt.ARBEIT),
        FAMILIENSTAND(Abschnitt.FINANZEN), KINDER(Abschnitt.FINANZEN), KINDERGELD(Abschnitt.FINANZEN), UNTERHALT(Abschnitt.FINANZEN),
        NOTGROSCHEN(Abschnitt.FINANZEN), KONTEN(Abschnitt.FINANZEN),
        GROESSE(Abschnitt.KOERPER), GESCHLECHT(Abschnitt.KOERPER), ZIELGEWICHT(Abschnitt.KOERPER), SCHLAFZIEL(Abschnitt.KOERPER),
        ERNAEHRUNG(Abschnitt.KOERPER), UNVERTRAEGLICH(Abschnitt.KOERPER);

        private final Abschnitt abschnitt;

        Feld(Abschnitt abschnitt) {
            this.abschnitt = abschnitt;
        }

        public Abschnitt abschnitt() {
            return abschnitt;
        }
    }

    private StammdatenFelder() {
    }

    /** Die sichtbaren Abschnitte bei diesen ausgeschalteten Bereichen, in fester Reihenfolge. */
    public static List<Abschnitt> sichtbar(Set<String> aus) {
        return java.util.Arrays.stream(Abschnitt.values()).filter(a -> a.sichtbar(aus)).toList();
    }

    /** Die Felder eines Abschnitts. */
    public static List<Feld> felder(Abschnitt a) {
        return java.util.Arrays.stream(Feld.values()).filter(f -> f.abschnitt() == a).toList();
    }
}
