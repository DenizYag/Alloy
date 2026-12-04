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

    /** Deutsches Zitat samt englischer Fassung; Autor einheitlich über {@link #a}. */
    private static Zitat z(String de, String en, String autor) {
        return new Zitat(Sprache.t(de, en), autor);
    }

    /** Der Name des Philosophen in der Sprache der App (die meisten Namen sind in beiden gleich). */
    private static String a(String de, String en) {
        return Sprache.t(de, en);
    }

    private static final List<Zitat> ALLE = List.of(
            z("Der Anfang ist die Hälfte des Ganzen.", "Well begun is half done.", a("Platon", "Plato")),
            z("Staunen ist der Anfang der Philosophie.", "Wonder is the beginning of philosophy.", a("Platon", "Plato")),
            z("Ein Leben ohne Prüfung ist nicht lebenswert.", "The unexamined life is not worth living.", a("Sokrates", "Socrates")),
            z("Ich weiß, dass ich nichts weiß.", "I know that I know nothing.", a("Sokrates", "Socrates")),
            z("Alle Menschen streben von Natur nach Wissen.", "All people by nature desire to know.", a("Aristoteles", "Aristotle")),
            z("Was man können muss, lernt man, indem man es tut.", "What we must learn to do, we learn by doing.", a("Aristoteles", "Aristotle")),
            z("Eine Schwalbe macht noch keinen Frühling.", "One swallow does not make a spring.", a("Aristoteles", "Aristotle")),
            z("Der Mensch ist von Natur ein Gemeinschaftswesen.", "Man is by nature a social animal.", a("Aristoteles", "Aristotle")),
            z("Wer in denselben Fluss steigt, dem strömt stets neues Wasser zu.", "No one steps into the same river twice.", a("Heraklit", "Heraclitus")),
            z("Nicht weil es schwer ist, wagen wir es nicht; weil wir es nicht wagen, ist es schwer.",
                    "It is not because things are difficult that we do not dare; it is because we do not dare that they are difficult.", "Seneca"),
            z("Wir haben nicht wenig Zeit, wir vergeuden nur viel davon.", "We have little time not because we lack it, but because we waste much of it.", "Seneca"),
            z("Wer seinen Hafen nicht kennt, dem ist kein Wind günstig.", "If one does not know to which port one is sailing, no wind is favorable.", "Seneca"),
            z("Das Hindernis auf dem Weg wird selbst zum Weg.", "The obstacle in the path becomes the path.", a("Marc Aurel", "Marcus Aurelius")),
            z("Nicht die Dinge beunruhigen die Menschen, sondern ihre Urteile über die Dinge.", "People are disturbed not by things, but by their views of things.", a("Epiktet", "Epictetus")),
            z("Wer einen Garten und eine Bibliothek hat, dem fehlt nichts.", "If you have a garden and a library, you have everything you need.", "Cicero"),
            z("Was ist Zeit? Fragt mich keiner, weiß ich es; soll ich es erklären, weiß ich es nicht.",
                    "What is time? If no one asks me, I know; if I wish to explain it, I do not.", a("Augustinus", "Augustine")),
            z("Lernen ohne Nachdenken ist vergeblich, Nachdenken ohne Lernen ist gefährlich.", "Learning without thought is labor lost; thought without learning is perilous.", a("Konfuzius", "Confucius")),
            z("Auch die Reise von tausend Meilen beginnt mit dem ersten Schritt.", "A journey of a thousand miles begins with a single step.", a("Laozi", "Laozi")),
            z("Wissen ist Macht.", "Knowledge is power.", "Francis Bacon"),
            z("Ich denke, also bin ich.", "I think, therefore I am.", "René Descartes"),
            z("Es genügt nicht, einen guten Geist zu haben; man muss ihn gut anwenden.", "It is not enough to have a good mind; the main thing is to use it well.", "René Descartes"),
            z("Das Herz hat Gründe, die der Verstand nicht kennt.", "The heart has its reasons which reason knows nothing of.", "Blaise Pascal"),
            z("Alles Unglück der Menschen kommt daher, dass sie nicht ruhig in einem Zimmer bleiben können.",
                    "All of humanity's problems stem from our inability to sit quietly in a room alone.", "Blaise Pascal"),
            z("Nicht verlachen, nicht beklagen, nicht verabscheuen, sondern verstehen.", "Not to laugh, not to lament, not to curse, but to understand.", "Baruch de Spinoza"),
            z("Die Gewohnheit ist der große Führer des menschlichen Lebens.", "Custom is the great guide of human life.", "David Hume"),
            z("Der Mensch wird frei geboren, und überall liegt er in Ketten.", "Man is born free, and everywhere he is in chains.", "Jean-Jacques Rousseau"),
            z("Habe Mut, dich deines eigenen Verstandes zu bedienen.", "Dare to know: have the courage to use your own reason.", "Immanuel Kant"),
            z("Gedanken ohne Inhalt sind leer, Anschauungen ohne Begriffe sind blind.", "Thoughts without content are empty, intuitions without concepts are blind.", "Immanuel Kant"),
            z("Der Mensch kann nur durch Erziehung Mensch werden.", "Man can only become man through education.", "Immanuel Kant"),
            z("Der bestirnte Himmel über mir und das moralische Gesetz in mir.", "The starry heavens above me and the moral law within me.", "Immanuel Kant"),
            z("Nichts Großes in der Welt ist ohne Leidenschaft vollbracht worden.", "Nothing great in the world has been accomplished without passion.", "G. W. F. Hegel"),
            z("Die Eule der Minerva beginnt erst mit der einbrechenden Dämmerung ihren Flug.", "The owl of Minerva spreads its wings only with the falling of the dusk.", "G. W. F. Hegel"),
            z("Das Leben schwingt wie ein Pendel zwischen Schmerz und Langeweile.", "Life swings like a pendulum between pain and boredom.", "Arthur Schopenhauer"),
            z("Das Leben wird vorwärts gelebt, aber nur rückwärts verstanden.", "Life is lived forwards but understood backwards.", "Søren Kierkegaard"),
            z("Wer ein Warum zum Leben hat, erträgt fast jedes Wie.", "He who has a why to live can bear almost any how.", "Friedrich Nietzsche"),
            z("Man muss noch Chaos in sich haben, um einen tanzenden Stern gebären zu können.", "One must still have chaos in oneself to give birth to a dancing star.", "Friedrich Nietzsche"),
            z("Werde, der du bist.", "Become who you are.", "Friedrich Nietzsche"),
            z("Besser ein unzufriedener Sokrates als ein zufriedener Narr.", "Better to be Socrates dissatisfied than a fool satisfied.", "John Stuart Mill"),
            z("Die Philosophen haben die Welt nur verschieden gedeutet; es kommt darauf an, sie zu verändern.", "Philosophers have only interpreted the world; the point is to change it.", "Karl Marx"),
            z("Die Grenzen meiner Sprache bedeuten die Grenzen meiner Welt.", "The limits of my language mean the limits of my world.", "Ludwig Wittgenstein"));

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
