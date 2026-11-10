package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Alle Texte des Materialplans (Eingabe, Fehler, Einträge, Fortschritt); Texte mit Zahlen sind Methoden. */
public final class MaterialplanText {

    private MaterialplanText() {
    }

    public static final String LINK = "Materialplan ›";
    public static final String TITEL = "Materialplan";
    /** Die Blase am grauen Link "Materialplan ›" eines bestandenen Moduls. */
    public static final String BESTANDEN = "Modul ist schon bestanden.";
    /** Die Blase am grauen Link bei einem nicht bestandenen Modul; der Link darin führt zur Versuchsseite des Moduls. */
    public static final String NICHT_BESTANDEN = "Plane zuerst einen neuen Versuch.";
    public static final String VERSUCH_PLANEN = "Versuch planen ›";
    public static final String KOPF_MATERIAL = "Material";
    public static final String KEIN_MATERIAL = "–";
    /** Hinweis im Formular: Der Plan gehört zum Modul, nicht zu einem Lernplan-Entwurf. */
    public static final String SOFORT = "Wird sofort gespeichert.";
    public static final String ERKLAERUNG = "Trage ein, wie viel Material es gibt und wann es erscheint. Eine Zeile darf leer bleiben. "
            + "Die App legt alle Termine im Kalender an und plant Lerneinheiten dazu. Vorlesungen werden nicht angelegt.";
    public static final String FOLIEN = "Folien";
    public static final String SKRIPT = "Skript";
    public static final String BLAETTER = "Übungsblätter";
    public static final String ANZAHL = "Anzahl";
    public static final String WOCHENTAG = "Wochentag";
    public static final String UHRZEIT = "Uhrzeit";
    public static final String SONSTIGES_NEU = "Sonstiges hinzufügen";
    public static final String SONSTIGES_NAME = "Name, zum Beispiel Praktikum";
    public static final String SONSTIGES_ENTFERNEN = "Zeile entfernen";
    public static final String ERSTE = "Erstes Datum";
    public static final String LETZTE = "Letztes Datum";
    public static final String RHYTHMUS = "Rhythmus";
    public static final String JEDE_WOCHE = "Jede Woche";
    public static final String ALLE_ZWEI = "Alle 2 Wochen";
    public static final String FRIST = "Abgabefrist der Übungsblätter in Tagen";
    public static final String FRIST_HINWEIS = "0 oder leer = keine Frist";
    public static final String FRIST_TIPP = "So viele Tage nach der Freigabe ist ein Übungsblatt fällig. Standard: 7 Tage. 0 oder leer: keine Frist, dann gilt ein Blatt bis zur nächsten Freigabe.";
    public static final String AUSFALL = "Ausfallwochen";
    public static final String AUSFALL_TIPP = "Zeiträume ohne Freigabe, zum Beispiel Feiertage oder vorlesungsfreie Zeit. Ein Termin darin entfällt, die Zählung geht danach weiter.";
    public static final String AUSFALL_NEU = "Zeitraum hinzufügen";
    public static final String SPEICHERN = "Speichern";
    public static final String LOESCHEN = "Plan löschen";
    public static final String SCHLIESSEN = "Schließen";
    public static final String LOESCHEN_FRAGE = "Materialplan löschen? Nicht abgehakte Folien, Blätter und Lerneinheiten dazu verschwinden aus dem Kalender, abgehakte bleiben.";
    public static final String NICHTS = "Gib bei mindestens einer Zeile eine Anzahl an.";
    public static final String DATUM_FEHLT = "Gib das erste und das letzte Datum an.";
    public static final String LETZTES_VOR_ERSTEM = "Das letzte Datum liegt vor dem ersten.";
    public static final String RHYTHMUS_FALSCH = "Wähle jede Woche oder alle 2 Wochen.";
    public static final String NAME_FEHLT = "Gib der Zeile unter Sonstiges einen Namen.";
    public static final String NAME_ZEICHEN = "Der Name enthält ein ungültiges Zeichen.";

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    /** Kurzstatus eines Plans für Listen, zum Beispiel "6 Folien, 5 Blätter"; ohne Material "–". */
    public static String kurzstatus(java.util.List<Materialtermine.Zeile> zeilen) {
        String text = zeilen.stream().filter(z -> z.anzahl() > 0).map(z -> z.anzahl() + " " + switch (z.art()) {
            case FOLIEN -> z.anzahl() == 1 ? "Folie" : "Folien";
            case SKRIPT -> "Skript";
            case BLAETTER -> z.anzahl() == 1 ? "Blatt" : "Blätter";
            case SONSTIGES -> z.name();
        }).collect(java.util.stream.Collectors.joining(", "));
        return text.isEmpty() ? KEIN_MATERIAL : text;
    }

    /** Warnungen des Verteilers beginnen so, damit die Tabelle des Lern-Planers sie von anderen Hinweisen unterscheidet. */
    public static final String WARN_PREFIX = "Material: ";
    public static final String OPTION = "Lernmaterial als Einheiten verwenden";
    public static final String OPTION_TIPP = "An: Folien, Skript, Sonstiges und Übungsblätter deiner Module zählen als Lerneinheiten auf dein Lernziel. "
            + "Der Plan setzt jedes Stück zeitlich passend (nicht vor der Freigabe, bei Blättern vor der Abgabe, nie nach der Prüfung) und nur den Rest als freie "
            + "Lerneinheiten. Aus: der Plan ignoriert das Material.";

    public static String keinPlatz(String modul, String titel) {
        return WARN_PREFIX + "Für „" + titel + "“ (" + modul + ") ist bis zur Frist kein Platz.";
    }

    public static String vorFreigabe(String titel, LocalDate freigabe) {
        return "„" + titel + "“ erscheint erst am " + freigabe.format(TAG) + ".";
    }

    public static String nachAbgabe(String titel, LocalDate abgabe) {
        return "„" + titel + "“ ist ab dem " + abgabe.format(TAG) + " abzugeben.";
    }

    public static String nachFrist(String titel, LocalDate faellig) {
        return "Nach dem " + faellig.format(TAG) + " kommt schon das nächste Material zu „" + titel + "“.";
    }

    public static String nachPruefung(String titel) {
        return "„" + titel + "“ liegt nicht mehr vor der Prüfung.";
    }

    private static final String[] ARBEIT = {" durcharbeiten", " bearbeiten"};

    /** Titel der Arbeits-Einheit zu einem Stück: "Folien 3" wird "Folien 3 durcharbeiten", ein Übungsblatt "Blatt 4" wird "Blatt 4 bearbeiten". */
    public static String arbeitTitel(String stueckTitel, boolean blatt) {
        return stueckTitel + ARBEIT[blatt ? 1 : 0];
    }

    /** Der Titel des Stücks, zu dem ein Lerneinheit-Titel gehört ("Blatt 4 bearbeiten" gibt "Blatt 4"); leer, wenn er nicht so aussieht. */
    public static java.util.Optional<String> stueckTitel(String lernTitel) {
        if (lernTitel == null) {
            return java.util.Optional.empty();
        }
        for (String ende : ARBEIT) {
            if (lernTitel.endsWith(ende) && lernTitel.length() > ende.length()) {
                return java.util.Optional.of(lernTitel.substring(0, lernTitel.length() - ende.length()));
            }
        }
        return java.util.Optional.empty();
    }

    public static String anzahlFalsch(int max) {
        return "Die Anzahl muss zwischen 0 und " + max + " liegen.";
    }

    public static String fristFalsch(int max) {
        return "Die Frist liegt zwischen 1 und " + max + " Tagen. 0 oder leer heißt keine Frist.";
    }

    public static String nameZuLang(int max) {
        return "Der Name darf höchstens " + max + " Zeichen haben.";
    }

    public static String nameDoppelt(String name) {
        return "Den Namen „" + name + "“ gibt es schon. Wähle einen anderen.";
    }

    public static String zuVieleZeilen(int max) {
        return "Es sind höchstens " + max + " Zeilen unter Sonstiges möglich.";
    }

    public static String wochentagFehlt(String zeile) {
        return zeile + ": Wähle Wochentag und Uhrzeit der Freigabe.";
    }

    public static String zuWenigeTermine(String zeile, int moeglich, int noetig) {
        return zeile + ": Nur " + moeglich + " Freigabetermine möglich, gebraucht werden " + noetig
                + ". Wähle ein späteres letztes Datum, weniger Ausfallwochen oder jede Woche.";
    }

    /** Meldung nach dem Speichern: was entstanden ist und was nicht gelegt werden konnte. */
    public static String gespeichert(int material, int einheiten, int ohnePlatz) {
        String text = "Materialplan gespeichert: " + material + " Termine, " + einheiten + " Lerneinheiten.";
        return ohnePlatz == 0 ? text : text + " Für " + ohnePlatz + " Lerneinheiten gab es keinen freien Platz, sie fehlen.";
    }

    /** Eine Fortschrittszeile: "Blätter 2 von 10". */
    public static String fortschrittTeil(String name, int geschafft, int gesamt) {
        return name + " " + geschafft + " von " + gesamt;
    }

    public static String tag(LocalDate datum) {
        return datum.format(TAG);
    }
}
