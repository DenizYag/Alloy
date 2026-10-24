package de.studienplaner.service;

import java.util.List;

/**
 * Die kurzen Tipps in der Leiste (alle Texte an einer Stelle, rein). Jeder Tipp passt zu einer Funktion, die es wirklich gibt;
 * er hat optional eine Seite, zu der er passt, und ein Ziel, zu dem ein Klick springt. Höchstens {@value #MAX_ZEICHEN} Zeichen,
 * einfache Wörter, keine Auslassungspunkte (Test gegen Länge, verbotene Wörter und Ziele).
 */
public final class TippText {

    public static final int MAX_ZEICHEN = 80;
    public static final String VORSATZ = "Tipp: ";

    /**
     * @param seite die Seite, zu der der Tipp passt (null = passt überall)
     * @param ziel  wohin ein Klick springt (null = kein Link)
     */
    public record Tipp(String text, Navigationsziel seite, Navigationsziel ziel) {
    }

    private TippText() {
    }

    public static final List<Tipp> ALLE = List.of(
            new Tipp("Wusstest du, dass du deine Daten aus Stine importieren kannst?", null, Navigationsziel.OPTIONEN),
            new Tipp("Mit Strg + Z machst du das Einfügen im Textfeld rückgängig.", Navigationsziel.OPTIONEN, null),
            new Tipp("Fahre mit der Maus über Studium, Planung oder Arbeit und sieh alle Seiten.", null, null),
            new Tipp("Mit „Was wäre wenn“ testest du Noten, ohne etwas zu speichern.", null, Navigationsziel.PROGNOSE),
            new Tipp("Ein Klick auf Studium, Planung oder Arbeit hält die Liste offen.", null, null),
            new Tipp("Im Reiter Zielnote siehst du, welchen Schnitt du noch brauchst.", Navigationsziel.PROGNOSE, null),
            new Tipp("Im Planer verschiebst du ein eingeplantes Modul mit dem Pfeil ↔.", Navigationsziel.PLANER, null),
            new Tipp("Doppelklick auf Datum, Uhrzeit oder Ort ändert den Wert direkt.", Navigationsziel.KLAUSUREN, null),
            new Tipp("Die Liste „Anstehend“ zeigt dir die nächsten Fristen und Termine.", Navigationsziel.KALENDER, null),
            new Tipp("Unter Allgemeine Optionen wählst du, wie die Punkte heißen.", null, Navigationsziel.OPTIONEN),
            new Tipp("Das Stundenkonto zeigt, ob du bei der Arbeit im Plus oder Minus bist.", null,
                    Navigationsziel.ARBEIT_STUNDENKONTO),
            new Tipp("Beim Modul siehst du, wie viele Stunden du ungefähr lernen solltest.", Navigationsziel.MODULE, null),
            new Tipp("Jeder Modulbereich hat eine Farbe, die du im Formular ändern kannst.", Navigationsziel.MODULBEREICHE, null),
            new Tipp("Klausuren mit Datum erscheinen von selbst im Kalender.", Navigationsziel.KALENDER, null),
            new Tipp("Trage bei einem Modul Voraussetzungen ein, der Planer beachtet sie.", Navigationsziel.MODULE, null),
            new Tipp("Mit Esc schließt du eine offene Liste in der Leiste.", null, null),
            new Tipp("Am Statussymbol eines Einsatzes änderst du seinen Status.", Navigationsziel.ARBEIT_EINSAETZE, null),
            new Tipp("Jede Änderung in den Optionen wird sofort gespeichert.", Navigationsziel.OPTIONEN, null),
            new Tipp("Im Profilmenü rechts wechselst du das Profil oder öffnest die Optionen.", null, null),
            new Tipp("Die Wertung bestimmt, wie ein Bereich in deine Gesamtnote eingeht.", Navigationsziel.MODULBEREICHE, null));

    /** Der Text, wie die Leiste ihn zeigt: "Tipp: …" (Platzhalter für die Punkte ersetzt). */
    public static String anzeige(Tipp tipp) {
        return VORSATZ + Leistungseinheit.text(tipp.text());
    }
}
