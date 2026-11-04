package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Die kurzen Tipps in der Leiste (alle Texte an einer Stelle, rein). Jeder Tipp passt zu einer Funktion, die es wirklich gibt;
 * er hat optional eine Seite, zu der er passt. Einzelne Wörter darin sind Links mit eigenem Ziel: Im Text steht {@code [Wort|ZIEL]},
 * das ZIEL ist der Name eines {@link Navigationsziel} oder {@code PROFILMENUE}. Höchstens {@value #MAX_ZEICHEN} Zeichen, einfache
 * Wörter, keine Auslassungspunkte, keine Tipps zu Funktionen, die es noch nicht gibt (Test gegen Länge, verbotene Wörter, Ziele).
 */
public final class TippText {

    public static final int MAX_ZEICHEN = 80;
    public static final String VORSATZ = "Tipp: ";
    private static final String PROFILMENUE = "PROFILMENUE";

    /**
     * Ein Abschnitt des Tipps. Ohne Ziel und ohne Profilmenü ist er einfacher Text, sonst ein Link.
     *
     * @param ziel        wohin der Klick springt (null = kein Seitenlink)
     * @param profilmenue true: der Klick öffnet die Profil-Liste der Leiste
     */
    public record Teil(String text, Navigationsziel ziel, boolean profilmenue) {
        public boolean istLink() {
            return ziel != null || profilmenue;
        }
    }

    /**
     * @param text  der ganze Text ohne Link-Zeichen
     * @param teile die Abschnitte in der Reihenfolge des Textes
     * @param seite die Seite, zu der der Tipp passt (null = passt überall)
     */
    public record Tipp(String text, List<Teil> teile, Navigationsziel seite) {

        /** Baut einen Tipp aus dem Text mit {@code [Wort|ZIEL]}-Links. */
        public static Tipp aus(String markup, Navigationsziel seite) {
            List<Teil> teile = new ArrayList<>();
            StringBuilder ganz = new StringBuilder();
            int pos = 0;
            while (pos < markup.length()) {
                int auf = markup.indexOf('[', pos);
                if (auf < 0) {
                    teile.add(new Teil(markup.substring(pos), null, false));
                    ganz.append(markup, pos, markup.length());
                    break;
                }
                int strich = markup.indexOf('|', auf);
                int zu = markup.indexOf(']', auf);
                if (auf > pos) {
                    teile.add(new Teil(markup.substring(pos, auf), null, false));
                    ganz.append(markup, pos, auf);
                }
                String wort = markup.substring(auf + 1, strich);
                String ziel = markup.substring(strich + 1, zu);
                boolean menue = PROFILMENUE.equals(ziel);
                teile.add(new Teil(wort, menue ? null : Navigationsziel.valueOf(ziel), menue));
                ganz.append(wort);
                pos = zu + 1;
            }
            return new Tipp(ganz.toString(), List.copyOf(teile), seite);
        }

        public boolean hatLink() {
            return teile.stream().anyMatch(Teil::istLink);
        }
    }

    private TippText() {
    }

    private static Tipp t(String markup, Navigationsziel seite) {
        return Tipp.aus(markup, seite);
    }

    public static final List<Tipp> ALLE = List.of(
            // Menü
            t("Auf dem Menü zeigt „Heute“, was ansteht; ein Doppelklick öffnet den [Kalender|KALENDER].", Navigationsziel.MENUE),
            t("Die Weisheit des Tages wechselt täglich, das ⓘ darunter erklärt sie.", Navigationsziel.MENUE),
            t("Im Block „Heute“ blätterst du Tag für Tag vor und zurück.", Navigationsziel.MENUE),
            t("Auf dem Menü öffnest du jede Seite mit einem Klick auf ihre Kachel.", Navigationsziel.MENUE),
            // Modulbereiche
            t("Jeder Bereich hat eine Farbe, die du im Formular ändern kannst.", Navigationsziel.MODULBEREICHE),
            t("Die Wertung bestimmt, wie ein Bereich in deine Gesamtnote eingeht.", Navigationsziel.MODULBEREICHE),
            t("Ein Doppelklick auf einen Bereich öffnet ihn zum Bearbeiten.", Navigationsziel.MODULBEREICHE),
            t("Wähle einen Bereich, dann zeigt das rechte Feld seine Zahlen.", Navigationsziel.MODULBEREICHE),
            t("Die Module eines Bereichs findest du auf der Seite [Module|MODULE].", Navigationsziel.MODULBEREICHE),
            // Module
            t("Beim Modul siehst du, wie viele Stunden du ungefähr lernen solltest.", Navigationsziel.MODULE),
            t("Trage bei einem Modul Voraussetzungen ein, der [Klausur-Planer|PLANER] beachtet sie.", Navigationsziel.MODULE),
            t("Unter „Weitere Angaben“ stehen Prüfungsform, Prüfungsdauer und mehr.", Navigationsziel.MODULE),
            t("Der Link unter dem Modul führt dich zum Einplanen eines Versuchs.", Navigationsziel.MODULE),
            t("Ein Kürzel darfst du pro Profil nur einmal vergeben.", Navigationsziel.MODULE),
            t("Dein eigener Lernaufwand ersetzt die empfohlene Lernzeit eines Moduls.", Navigationsziel.MODULE),
            t("Rookie, Boss und Nerd sind drei Lernrhythmen für dasselbe Modul.", Navigationsziel.MODULE),
            t("Hat ein Modul mehrere Voraussetzungen, müssen alle erfüllt sein.", Navigationsziel.MODULE),
            // Klausurübersicht
            t("Doppelklick auf Datum, Uhrzeit oder Ort ändert den Wert direkt.", Navigationsziel.KLAUSUREN),
            t("„Weiteren Versuch eintragen“ füllt das Formular schon für dich vor.", Navigationsziel.KLAUSUREN),
            t("Mit dem Haken oben blendest du vergangene Klausuren mit Ergebnis aus.", Navigationsziel.KLAUSUREN),
            t("Klausuren mit Datum erscheinen von selbst im [Kalender|KALENDER].", Navigationsziel.KLAUSUREN),
            t("Hast du ein Ergebnis, zeigt der Notenspiegel, wie du im Vergleich stehst.", Navigationsziel.KLAUSUREN),
            t("Bei einem bestandenen Modul ist „Weiteren Versuch eintragen“ gesperrt.", Navigationsziel.KLAUSUREN),
            // Prognose
            t("Mit „Was wäre wenn“ testest du Noten, ohne etwas zu speichern.", Navigationsziel.PROGNOSE),
            t("Im Reiter Zielnote siehst du, welchen Schnitt du noch brauchst.", Navigationsziel.PROGNOSE),
            t("Im Reiter Wertungen wird sofort gespeichert und neu gerechnet.", Navigationsziel.PROGNOSE),
            t("Hinter „So wird gerechnet“ steht die Rechnung mit deinen Zahlen.", Navigationsziel.PROGNOSE),
            t("Die große Note ist die Stufe, der genaue Schnitt steht klein darunter.", Navigationsziel.PROGNOSE),
            // Planer
            t("Im Klausur-Planer verschiebst du ein eingeplantes Modul mit dem Pfeil ↔.", Navigationsziel.PLANER),
            t("Unter dem Klausur-Planer zeigt die Legende die Farbe jedes Bereichs.", Navigationsziel.PLANER),
            t("Graue Module lassen sich nicht einplanen: Eine Voraussetzung fehlt noch.", Navigationsziel.PLANER),
            t("Im Baum links wählst du ein Semester, in der Mitte stehen seine Module.", Navigationsziel.PLANER),
            t("Die Termine deiner Klausuren findest du in der [Klausurübersicht|KLAUSUREN].", Navigationsziel.PLANER),
            // Kalender
            t("Die Liste „Anstehend“ zeigt dir die nächsten Fristen und Termine.", Navigationsziel.KALENDER),
            t("Bei einem Übungsblatt planst du die Bearbeitungszeit gleich mit.", Navigationsziel.KALENDER),
            t("Bei einer Serie änderst du nur einen Termin oder die ganze Serie.", Navigationsziel.KALENDER),
            t("Mit einem Klick auf den Kreis markierst du eine Aufgabe als erledigt.", Navigationsziel.KALENDER),
            t("Ein Doppelklick auf einen Eintrag öffnet ihn zum Bearbeiten.", Navigationsziel.KALENDER),
            t("Deine Arbeitseinsätze ändern sich unter [Einsätze|ARBEIT_EINSAETZE] genauso.", Navigationsziel.KALENDER),
            t("Die Zeit für neue Übungsblätter stellst du in den [Allgemeinen Optionen|OPTIONEN] ein.", Navigationsziel.KALENDER),
            // Lernplaner
            t("Im Lern-Planer siehst du, ob deine Zeit bis zur Klausur reicht.", Navigationsziel.LERNPLANER),
            t("Die Ziel-Stufe Rookie, Boss oder Nerd stellst du je Modul ein.", Navigationsziel.LERNPLANER),
            t("Jede Gegenmaßnahme zeigt vorher, wie viel mehr Abdeckung sie bringt.", Navigationsziel.LERNPLANER),
            t("Lerneinheiten legst du im [Kalender|KALENDER] an und hakst sie mit dem Kreis ab.", Navigationsziel.LERNPLANER),
            t("Tageslimit und Lernzeitfenster stellst du in den [Allgemeinen Optionen|OPTIONEN] ein.", Navigationsziel.LERNPLANER),
            // Einsätze
            t("Am Statussymbol eines Einsatzes änderst du seinen Status.", Navigationsziel.ARBEIT_EINSAETZE),
            t("Ein Klick auf eine Monatsüberschrift wechselt zu diesem Monat.", Navigationsziel.ARBEIT_EINSAETZE),
            t("Doppelklick auf Titel, Datum, Zeit oder Ort ändert den Einsatz direkt.", Navigationsziel.ARBEIT_EINSAETZE),
            t("Ein ausgefallener Einsatz zählt in keiner Statistik.", Navigationsziel.ARBEIT_EINSAETZE),
            t("Lohn und Gehalt legst du in den [Job-Profilen|ARBEIT_JOBPROFILE] fest.", Navigationsziel.ARBEIT_EINSAETZE),
            // Job-Profile
            t("Im Job-Profil wählst du Lohn oder Gehalt und den Betrag.", Navigationsziel.ARBEIT_JOBPROFILE),
            t("Mit vereinbarten Stunden pro Woche bekommst du ein [Stundenkonto|ARBEIT_STUNDENKONTO].", Navigationsziel.ARBEIT_JOBPROFILE),
            t("Beim Gehalt rechnest du mit Soll-Stunden oder mit Ist-Stunden.", Navigationsziel.ARBEIT_JOBPROFILE),
            t("Mit „Beschäftigt bis“ beendest du ein Job-Profil, die Einsätze bleiben.", Navigationsziel.ARBEIT_JOBPROFILE),
            // Stundenkonto
            t("Das Konto zeigt, ob du mehr oder weniger gearbeitet hast als vereinbart.", Navigationsziel.ARBEIT_STUNDENKONTO),
            t("Urlaub, Krank und Feiertag schreibst du als Buchung gut.", Navigationsziel.ARBEIT_STUNDENKONTO),
            t("Minusstunden kürzen dein Gehalt nicht, das Konto zeigt sie nur an.", Navigationsziel.ARBEIT_STUNDENKONTO),
            t("Die Balken zeigen die letzten Monate, der gestrichelte ist der laufende.", Navigationsziel.ARBEIT_STUNDENKONTO),
            // Allgemeine Optionen
            t("Jede Änderung in den Optionen wird sofort gespeichert.", Navigationsziel.OPTIONEN),
            t("Hier wählst du, wie die Punkte für Module heißen.", Navigationsziel.OPTIONEN),
            t("Mit „Auf Standard zurücksetzen“ gilt wieder alles wie am Anfang.", Navigationsziel.OPTIONEN),
            t("Hier schaltest du diese Tipps aus und wieder ein.", Navigationsziel.OPTIONEN),
            t("Mit „Module-Import (Stine)“ liest du Module und Stand ein.", Navigationsziel.OPTIONEN),
            // Profil bearbeiten
            t("Im Profil stehen die Gesamtpunkte, die Regelstudienzeit und die Versuche.", Navigationsziel.PROFIL_BEARBEITEN),
            t("Die Punkte, die du schon hast, trägst du im Profil als Startwert ein.", Navigationsziel.PROFIL_BEARBEITEN),
            t("Für jedes Studium kannst du ein eigenes Profil anlegen.", Navigationsziel.PROFIL_BEARBEITEN),
            // Klausur-Termin-Import
            t("Kopiere in Stine die ganze Seite Meine Prüfungen, mehr brauchst du nicht.", Navigationsziel.KLAUSUR_IMPORT),
            t("Eine rot umrandete Zelle hat einen Fehler, der Grund steht beim ⚠.", Navigationsziel.KLAUSUR_IMPORT),
            t("Alle Termine kommen ins aktuelle Semester, für andere importierst du erneut.", Navigationsziel.KLAUSUR_IMPORT),
            t("Prüfungstermine aus Stine übernimmst du im [Klausur-Termin-Import (Stine)|KLAUSUR_IMPORT].", Navigationsziel.KLAUSUREN),
            // Überall
            t("Aus Stine importierst du Module in den [Allgemeinen Optionen|OPTIONEN].", null),
            t("Mit Strg + Z machst du das Einfügen im Textfeld rückgängig.", null),
            t("Fahre mit der Maus über Studium, Planung oder Arbeit, die Liste öffnet sich.", null),
            t("Ein Klick auf Studium, Planung oder Arbeit hält die Liste offen.", null),
            t("Mit Esc schließt du eine offene Liste in der Leiste.", null),
            t("Mit den Pfeiltasten wechselst du in der Leiste zwischen den Listen.", null),
            t("Im [Profilmenü|PROFILMENUE] wechselst du das Profil oder öffnest die Optionen.", null),
            t("Ein zweites Studium? Lege es über das [Profilmenü|PROFILMENUE] als Profil an.", null),
            t("Mit „Menü“ links oben kommst du jederzeit zurück zur Startseite.", null),
            t("Bevor etwas verloren geht, fragt dich die App, ob sie speichern soll.", null),
            t("Das ⚠ in der ersten Spalte sagt dir, was an der Zeile nicht stimmt.", null),
            t("Mit ✕ löschst du einen Eintrag, vorher fragt die App noch einmal nach.", null),
            t("Zahlen und Noten kannst du mit Komma oder Punkt eintippen.", null),
            t("Das Leistungskonto darfst du im Import ganz kopieren: Strg + A, Strg + C.", null),
            t("Beim Import wählst du zuerst das Modulhandbuch als PDF.", null),
            t("In der Import-Vorschau wählst du Bereiche und Module ab, die du nicht willst.", null),
            t("Der Import legt ein neues Profil an, dein altes bleibt unverändert.", null),
            t("Bereichsfarben sehen in Modulliste, Klausur-Planer und Statistik gleich aus.", null),
            t("Mit der Maus über Zeichen und Knöpfe erscheint eine kurze Erklärung.", null));

    /** Der Text, wie die Leiste ihn zeigt: "Tipp: …" (Platzhalter für die Punkte ersetzt). */
    public static String anzeige(Tipp tipp) {
        return VORSATZ + Leistungseinheit.text(tipp.text());
    }

    /** Die Abschnitte, wie die Leiste sie zeigt: erst "Tipp: ", dann der Text (Platzhalter für die Punkte ersetzt). */
    public static List<Teil> anzeigeTeile(Tipp tipp) {
        List<Teil> teile = new ArrayList<>();
        teile.add(new Teil(VORSATZ, null, false));
        for (Teil teil : tipp.teile()) {
            teile.add(new Teil(Leistungseinheit.text(teil.text()), teil.ziel(), teil.profilmenue()));
        }
        return teile;
    }
}
