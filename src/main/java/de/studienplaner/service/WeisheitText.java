package de.studienplaner.service;

import java.time.LocalDate;
import java.util.List;

/**
 * Die Weisheiten des Tages (zentrale Text-Klasse, reine Logik): 40 Zitate berühmter Philosophen, jedes mit dem Namen des Philosophen (nur der Name,
 * kein Werk), Zitat und Name zusammen höchstens {@value #MAX_LAENGE} Zeichen, ohne Erklärzeile. Der Wortlaut ist eine eigene deutsche Fassung nach den
 * alten, gemeinfreien Werken; Werk und Stelle jedes Zitats stehen nur in {@code docs/intern/ZITATE-QUELLEN.md}, nie in der App und nie im Quellcode.
 * Das Menü zeigt täglich eines: {@link #fuer(LocalDate)} wählt deterministisch aus dem Datum ({@link ZitatReihenfolge}), jeden Tag ein anderes, in
 * gemischter Reihenfolge ohne Wiederholung, bis alle einmal dran waren.
 */
public final class WeisheitText {

    public static final int ANZAHL = 40;
    public static final int MAX_LAENGE = 110;

    /** Ein Zitat mit dem Namen seines Philosophen. */
    public record Zitat(String text, String autor) {
        /** Länge von Zitat und Name zusammen (so viel Platz braucht der Block im Menü). */
        public int laenge() {
            return text.length() + autor.length();
        }
    }

    private static final List<Zitat> ALLE = List.of(
            new Zitat("Der Anfang ist die Hälfte des Ganzen.", "Platon"),
            new Zitat("Staunen ist der Anfang der Philosophie.", "Platon"),
            new Zitat("Ein Leben ohne Prüfung ist nicht lebenswert.", "Sokrates"),
            new Zitat("Ich weiß, dass ich nichts weiß.", "Sokrates"),
            new Zitat("Alle Menschen streben von Natur nach Wissen.", "Aristoteles"),
            new Zitat("Was man können muss, lernt man, indem man es tut.", "Aristoteles"),
            new Zitat("Eine Schwalbe macht noch keinen Frühling.", "Aristoteles"),
            new Zitat("Der Mensch ist von Natur ein Gemeinschaftswesen.", "Aristoteles"),
            new Zitat("Wer in denselben Fluss steigt, dem strömt stets neues Wasser zu.", "Heraklit"),
            new Zitat("Nicht weil es schwer ist, wagen wir es nicht; weil wir es nicht wagen, ist es schwer.", "Seneca"),
            new Zitat("Wir haben nicht wenig Zeit, wir vergeuden nur viel davon.", "Seneca"),
            new Zitat("Wer seinen Hafen nicht kennt, dem ist kein Wind günstig.", "Seneca"),
            new Zitat("Das Hindernis auf dem Weg wird selbst zum Weg.", "Marc Aurel"),
            new Zitat("Nicht die Dinge beunruhigen die Menschen, sondern ihre Urteile über die Dinge.", "Epiktet"),
            new Zitat("Wer einen Garten und eine Bibliothek hat, dem fehlt nichts.", "Cicero"),
            new Zitat("Was ist Zeit? Fragt mich keiner, weiß ich es; soll ich es erklären, weiß ich es nicht.", "Augustinus"),
            new Zitat("Lernen ohne Nachdenken ist vergeblich, Nachdenken ohne Lernen ist gefährlich.", "Konfuzius"),
            new Zitat("Auch die Reise von tausend Meilen beginnt mit dem ersten Schritt.", "Laozi"),
            new Zitat("Wissen ist Macht.", "Francis Bacon"),
            new Zitat("Ich denke, also bin ich.", "René Descartes"),
            new Zitat("Es genügt nicht, einen guten Geist zu haben; man muss ihn gut anwenden.", "René Descartes"),
            new Zitat("Das Herz hat Gründe, die der Verstand nicht kennt.", "Blaise Pascal"),
            new Zitat("Alles Unglück der Menschen kommt daher, dass sie nicht ruhig in einem Zimmer bleiben können.", "Blaise Pascal"),
            new Zitat("Nicht verlachen, nicht beklagen, nicht verabscheuen, sondern verstehen.", "Baruch de Spinoza"),
            new Zitat("Die Gewohnheit ist der große Führer des menschlichen Lebens.", "David Hume"),
            new Zitat("Der Mensch wird frei geboren, und überall liegt er in Ketten.", "Jean-Jacques Rousseau"),
            new Zitat("Habe Mut, dich deines eigenen Verstandes zu bedienen.", "Immanuel Kant"),
            new Zitat("Gedanken ohne Inhalt sind leer, Anschauungen ohne Begriffe sind blind.", "Immanuel Kant"),
            new Zitat("Der Mensch kann nur durch Erziehung Mensch werden.", "Immanuel Kant"),
            new Zitat("Der bestirnte Himmel über mir und das moralische Gesetz in mir.", "Immanuel Kant"),
            new Zitat("Nichts Großes in der Welt ist ohne Leidenschaft vollbracht worden.", "G. W. F. Hegel"),
            new Zitat("Die Eule der Minerva beginnt erst mit der einbrechenden Dämmerung ihren Flug.", "G. W. F. Hegel"),
            new Zitat("Das Leben schwingt wie ein Pendel zwischen Schmerz und Langeweile.", "Arthur Schopenhauer"),
            new Zitat("Das Leben wird vorwärts gelebt, aber nur rückwärts verstanden.", "Søren Kierkegaard"),
            new Zitat("Wer ein Warum zum Leben hat, erträgt fast jedes Wie.", "Friedrich Nietzsche"),
            new Zitat("Man muss noch Chaos in sich haben, um einen tanzenden Stern gebären zu können.", "Friedrich Nietzsche"),
            new Zitat("Werde, der du bist.", "Friedrich Nietzsche"),
            new Zitat("Besser ein unzufriedener Sokrates als ein zufriedener Narr.", "John Stuart Mill"),
            new Zitat("Die Philosophen haben die Welt nur verschieden gedeutet; es kommt darauf an, sie zu verändern.", "Karl Marx"),
            new Zitat("Die Grenzen meiner Sprache bedeuten die Grenzen meiner Welt.", "Ludwig Wittgenstein"));

    private WeisheitText() {
    }

    /** Alle Zitate in fester Reihenfolge (unveränderlich). */
    public static List<Zitat> alle() {
        return ALLE;
    }

    /** Das Zitat des Tages: gleicher Tag, gleiches Zitat; jeden Tag ein anderes, bis alle einmal dran waren. */
    public static Zitat fuer(LocalDate tag) {
        return ALLE.get(ZitatReihenfolge.index(ALLE.size(), tag));
    }
}
