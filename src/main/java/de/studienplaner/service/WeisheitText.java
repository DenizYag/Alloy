package de.studienplaner.service;

import java.time.LocalDate;
import java.util.List;

/**
 * Die Weisheiten des Tages (zentrale Text-Klasse, reine Logik): 60 praktische Lernsätze, jeder höchstens {@value #MAX_LAENGE} Zeichen, ohne Autor
 * und ohne Erklärung. Das Menü zeigt täglich einen: {@link #fuer(LocalDate)} wählt deterministisch aus dem Datum ({@link ZitatReihenfolge}),
 * jeden Tag einen anderen, in gemischter Reihenfolge ohne Wiederholung, bis alle einmal dran waren.
 */
public final class WeisheitText {

    public static final int ANZAHL = 60;
    public static final int MAX_LAENGE = 90;

    private static final List<String> ALLE = List.of(
            "Beginne mit der Aufgabe, vor der du dich am meisten drückst.",
            "Lege vor jeder Einheit fest, was am Ende fertig sein soll.",
            "Schreibe nach jeder Einheit einen Satz auf: Was kann ich jetzt, was vorher nicht?",
            "Erkläre den Stoff laut, als würdest du ihn jemandem beibringen.",
            "Löse zuerst die Aufgabe, dann schau in die Lösung, nicht umgekehrt.",
            "Ein Fehler in der Übung kostet nichts, in der Klausur schon.",
            "Wiederhole neuen Stoff nach einem Tag, nach einer Woche und vor der Klausur.",
            "Lerne zur gleichen Uhrzeit, dann fällt der Start leichter.",
            "Lege das Handy in einen anderen Raum, bevor du anfängst.",
            "Arbeite 45 Minuten konzentriert, dann mach 10 Minuten echte Pause.",
            "Stelle einen Timer, statt ständig auf die Uhr zu schauen.",
            "Plane den schwersten Stoff in deine wachste Tageszeit.",
            "Fange früh an: Alte Klausuren brauchen mehr Zeit als gedacht.",
            "Rechne alte Klausuren unter Zeitdruck und ohne Hilfsmittel.",
            "Markiere nicht den ganzen Text, schreibe lieber eine eigene Zusammenfassung.",
            "Fasse ein Kapitel auf einer Seite zusammen, ohne ins Skript zu schauen.",
            "Teile große Themen in Einheiten, die du an einem Tag schaffst.",
            "Hake jede erledigte Einheit sofort ab, so siehst du deinen Fortschritt.",
            "Wenn du nicht weiterkommst, schreibe die Frage genau auf und frage nach.",
            "Frage in der Übung nach, bevor die Lücke bis zur Klausur wächst.",
            "Bearbeite Übungsblätter selbst, bevor du fremde Lösungen ansiehst.",
            "Schreibe Formeln aus dem Kopf auf, dann weißt du, ob du sie kannst.",
            "Gehe jeden Abend kurz durch, was du heute gelernt hast.",
            "Lege Karteikarten nur zu dem an, was du wirklich vergisst.",
            "Mische beim Üben die Aufgabentypen, statt nur einen zu wiederholen.",
            "Lerne in der Gruppe nur, wenn du vorher allein vorbereitet bist.",
            "Schlafe vor der Klausur genug, ein wacher Kopf rechnet besser.",
            "Packe am Vorabend alles ein: Ausweis, Stifte, Taschenrechner.",
            "Lies in der Klausur zuerst alle Aufgaben und beginne mit der leichtesten.",
            "Teile die Zeit in der Klausur nach den Punkten ein.",
            "Mache nach der Klausur eine Pause, bevor das nächste Fach dran ist.",
            "Trage Lerneinheiten in den Kalender ein, sonst verschwinden sie im Alltag.",
            "Plane einen Puffertag pro Woche für alles, was liegen geblieben ist.",
            "Verschiebe eine Einheit ehrlich im Plan, statt sie nur im Kopf aufzuschieben.",
            "Beginne mit fünf Minuten, danach willst du meist weitermachen.",
            "Schreibe am Ende auf, womit du morgen anfängst.",
            "Räume den Tisch frei, nur das Nötige bleibt liegen.",
            "Trinke beim Lernen Wasser und stehe zwischendurch kurz auf.",
            "Lerne ein Modul pro Block, statt alle zwei Stunden zu wechseln.",
            "Wechsle das Fach, wenn der Stoff nicht mehr hängen bleibt.",
            "Lies die Modulbeschreibung: Sie sagt, was in der Klausur dran kommt.",
            "Prüfe vor dem Lernen, welche Voraussetzungen für das Modul noch fehlen.",
            "Trage Klausurtermine sofort ein, dann kannst du rückwärts planen.",
            "Rechne vom Klausurtag zurück und lege fest, wann jedes Thema fertig ist.",
            "Gib dem, was viele Punkte bringt, mehr Einheiten.",
            "Beginne mit den Themen, die in alten Klausuren oft vorkamen.",
            "Schreibe auf, was du nicht verstanden hast, und kläre es in der Sprechstunde.",
            "Nutze die Sprechstunde: Ein Gespräch spart oft einen ganzen Abend.",
            "Lies Aufgaben zweimal, bevor du anfängst zu rechnen.",
            "Schreibe bei Rechenaufgaben den Lösungsweg auf, nicht nur das Ergebnis.",
            "Prüfe Ergebnisse mit einer Überschlagsrechnung.",
            "Lerne Definitionen mit einem Beispiel, dann bleiben sie hängen.",
            "Zeichne Zusammenhänge als Skizze, statt sie nur zu lesen.",
            "Übe mit Stift und Papier, wenn du das auch in der Klausur tust.",
            "Lege nach jedem Modul fest, was du beim nächsten besser machst.",
            "Ein schwaches Ergebnis ist ein Grund, den Plan anzupassen.",
            "Gönne dir einen freien Tag pro Woche ohne schlechtes Gewissen.",
            "Vergleiche deinen Stand mit deinem Plan, nicht mit dem anderer.",
            "Beginne die Woche mit einem Blick auf deine Einheiten und Fristen.",
            "Lege am Abend die nächste Einheit sichtbar bereit.");

    private WeisheitText() {
    }

    /** Alle Weisheiten in fester Reihenfolge (unveränderlich). */
    public static List<String> alle() {
        return ALLE;
    }

    /** Die Weisheit des Tages: gleicher Tag, gleicher Satz; jeden Tag ein anderer, bis alle einmal dran waren. */
    public static String fuer(LocalDate tag) {
        return ALLE.get(ZitatReihenfolge.index(ALLE.size(), tag));
    }
}
