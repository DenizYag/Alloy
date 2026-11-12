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
    /** Hinweis unter der Anzahl der Übungsblätter (Lauf Material-Wochen): Anzahl leer = alle Termine, die bis zum letzten Datum passen. */
    public static final String ANZAHL_LEER_TIPP = "Anzahl leer: so viele Termine, wie bis zum letzten Datum passen.";

    /** Die Zeile unter der Anzahl: {@code anzahl} {@link Materialtermine#ALLE} (leer) oder die Zahl; leer, wenn die Zeile keine Termine hat. */
    public static String anzahlHinweis(int anzahl, int moeglich) {
        if (anzahl == 0) {
            return "";
        }
        if (anzahl == Materialtermine.ALLE || anzahl == moeglich) {
            return moeglich + (moeglich == 1 ? " Termin möglich." : " Termine möglich.");
        }
        return anzahl < moeglich ? "Nur die ersten " + anzahl + " von " + moeglich + "." : "Nur " + moeglich + (moeglich == 1 ? " Termin" : " Termine") + " möglich.";
    }

    /** Hinweis im Kalender-Formular bei einem Blatt aus dem Materialplan. */
    public static final String BLATT_FRIST_NUR_DIESES = "Gilt nur für dieses Blatt.";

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
    /** Grauer Platzhalter im leeren Feld der Frist (die Zahl 90 ist {@link Materialtermine#MAX_FRIST_TAGE}). */
    public static String fristPlatzhalter() {
        return "Tage, 0–" + Materialtermine.MAX_FRIST_TAGE;
    }

    /** Der Rat, wenn für Lernmaterial vor der Frist kein Platz frei ist (steht an der orangen Zeile im Wochenplan und an der Warnung im Panel). */
    public static final String RAT_KEIN_PLATZ = "Verlängere die Frist oder ändere die lernfreie Zeit.";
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

    /** Die Summe für die Spalte "Material" im Lern-Planer: "14 Stück"; ohne Material "–" (die Aufschlüsselung steht im Tooltip, siehe {@link #kurzstatus}). */
    public static String summe(java.util.List<Materialtermine.Zeile> zeilen) {
        int anzahl = zeilen.stream().mapToInt(Materialtermine.Zeile::anzahl).sum();
        return anzahl <= 0 ? KEIN_MATERIAL : anzahl + " Stück";
    }

    /** Warnungen des Verteilers beginnen so, damit die Tabelle des Lern-Planers sie von anderen Hinweisen unterscheidet. */
    public static final String WARN_PREFIX = "Material: ";
    /** Der Schalter je Modul in der Spalte "Material" des Lern-Planers (Knopf links = An). */
    public static final String STOFF = "Stoff einplanen";
    public static final String STOFF_TIPP = "Folien, Skripte und Blätter aus dem Materialplan werden eingeplant und zählen zum Lernfortschritt.";
    /** Die Blase am grauen Schalter eines Moduls ohne Materialplan. */
    public static final String STOFF_OHNE_MATERIAL = "Dieses Modul hat noch keinen Materialplan.";

    /** Wie viele Material-Stücke in den Warnungen der Module ohne Platz geblieben sind (Warnungen mit {@link #WARN_PREFIX}). */
    public static int keinPlatzAnzahl(java.util.List<LernplanAnalyse.ModulErgebnis> module) {
        return (int) module.stream().flatMap(m -> m.warnungen().stream()).filter(w -> w.startsWith(WARN_PREFIX)).count();
    }

    /** Die orange Zeile im Wochenplan und im Planer: Zahl der Stücke ohne Platz und der Rat; ohne fehlende Stücke {@code null}. */
    public static String keinPlatzHinweis(int stuecke) {
        return stuecke <= 0 ? null : "Für " + stuecke(stuecke) + " Lernmaterial ist vor der Frist kein Platz frei. " + RAT_KEIN_PLATZ;
    }

    public static String keinPlatz(String modul, String titel) {
        return WARN_PREFIX + "Für „" + titel + "“ (" + modul + ") ist bis zur Frist kein Platz. " + RAT_KEIN_PLATZ;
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

    /** Der Tag kurz mit Wochentag, zum Beispiel "Do 19.11.". */
    public static String tagKurz(LocalDate tag) {
        return tag.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.GERMAN).replace(".", "") + " "
                + String.format("%02d.%02d.", tag.getDayOfMonth(), tag.getMonthValue());
    }

    // Gründe, warum eine Einheit eines Stücks im Wochenplan nicht dorthin gezogen werden kann (der Zug wird blockiert, die Einheit springt zurück).

    /** Tooltip einer Einheit zu einem Stück im Wochenplan: Stück, Modul, Zeit, Dauer, ab wann es verfügbar ist und bis wann es abgegeben bzw. durchgearbeitet sein muss. */
    public static String einheitTooltip(MaterialPlatzierung.Stueck s, String modul, String zeit, int dauerMinuten) {
        return s.titel() + " · " + modul + " · " + zeit + " · " + LernplanWochenplan.stundenText(dauerMinuten) + ". Verfügbar ab " + tagKurz(s.freigabe()) + " · "
                + (s.blatt() ? "Abgabe bis " : "Fällig bis ") + tagKurz(s.faellig()) + ".";
    }

    // Der Abschnitt "Material" im Panel des Wochenplans (Schritt 2): eine Zeile je Stück.

    public static final String MATERIAL_TITEL = "Material";
    /** So viele Zeilen sind sichtbar, dann scrollt nur die Liste. */
    public static final int MATERIAL_ZEILEN = 8;

    /** "Blatt 1 · Mo 16.11. 10:30 · Abgabe Di 17.11. 10:00" (übriges Material: "Fällig"). */
    public static String materialZeile(MaterialPlatzierung.Stueck s, LocalDate tag, java.time.LocalTime beginn) {
        return s.titel() + " · " + tagKurz(tag) + " " + beginn + " · " + (s.blatt() ? "Abgabe " : "Fällig ") + tagKurz(s.faellig()) + zeitAnhang(s.faelligZeit());
    }

    public static String materialOhnePlatz(String titel) {
        return titel + " · kein Platz";
    }

    /** Hinweis, wenn die gezeigte Woche kein Material hat: das nächste liegt in dieser Kalenderwoche. */
    public static String materialAbKw(int kalenderwoche) {
        return "Material liegt ab KW " + kalenderwoche + ".";
    }

    public static String sperreVorFreigabe(String titel, LocalDate freigabe, java.time.LocalTime zeit) {
        boolean mitZeit = zeit != null && zeit.isAfter(java.time.LocalTime.MIN);
        return titel + " ist erst ab " + tagKurz(freigabe) + (mitZeit ? " um " + zeit + " Uhr" : "") + " verfügbar.";
    }

    public static String sperreNachAbgabe(String titel, LocalDate abgabe) {
        return sperreNachAbgabe(titel, abgabe, null);
    }

    /** Mit Uhrzeit der Abgabe: "Blatt 3 muss bis Mi 25.11. 10:00 abgegeben sein." */
    public static String sperreNachAbgabe(String titel, LocalDate abgabe, java.time.LocalTime zeit) {
        return titel + " muss bis " + tagKurz(abgabe) + zeitAnhang(zeit) + " abgegeben sein.";
    }

    public static String sperreNachFrist(String titel, LocalDate faellig) {
        return sperreNachFrist(titel, faellig, null);
    }

    public static String sperreNachFrist(String titel, LocalDate faellig, java.time.LocalTime zeit) {
        return titel + " muss bis " + tagKurz(faellig) + zeitAnhang(zeit) + " durchgearbeitet sein.";
    }

    private static String zeitAnhang(java.time.LocalTime zeit) {
        return zeit != null && zeit.isAfter(java.time.LocalTime.MIN) ? " " + zeit : "";
    }

    public static String sperreNachPruefung(String titel) {
        return titel + " muss vor der Prüfung liegen.";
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
        for (String ende : new String[] {ARBEIT[0], ARBEIT[1], NACHHOLEN}) {
            if (lernTitel.endsWith(ende) && lernTitel.length() > ende.length()) {
                return java.util.Optional.of(lernTitel.substring(0, lernTitel.length() - ende.length()));
            }
        }
        return java.util.Optional.empty();
    }

    private static final String NACHHOLEN = " nachholen";

    /** Titel der Einheit, die ein überfälliges Stück nachholt: "Blatt 4" wird "Blatt 4 nachholen" (gehört wie die Arbeits-Einheit zum Stück und zählt nie zusätzlich). */
    public static String nachholTitel(String stueckTitel) {
        return stueckTitel + NACHHOLEN;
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

    /** "1 Termin", "7 Termine", "0 Termine". */
    public static String termine(int anzahl) {
        return anzahl + (anzahl == 1 ? " Termin" : " Termine");
    }

    /** "1 Lerneinheit", "5 Lerneinheiten". */
    public static String lerneinheiten(int anzahl) {
        return anzahl + (anzahl == 1 ? " Lerneinheit" : " Lerneinheiten");
    }

    /** "1 Blatt", "3 Blätter". */
    public static String blaetter(int anzahl) {
        return anzahl + (anzahl == 1 ? " Blatt" : " Blätter");
    }

    /** "1 Stück", "2 Stücke". */
    public static String stuecke(int anzahl) {
        return anzahl + (anzahl == 1 ? " Stück" : " Stücke");
    }

    /** Der Grund, wenn zwischen Freigabe und Abgabe (bzw. nächstem Termin) gar keine Zeit liegt. */
    public static final String GRUND_FENSTER_LEER = "Zwischen Freigabe und Abgabe bleibt keine Zeit.";
    /** Erklärung zu „0 Lerneinheiten“, wenn alle Termine schon vorbei oder abgehakt sind. */
    public static final String ALLES_VORBEI = "Alle Termine sind vorbei oder abgehakt.";

    /**
     * Meldung nach dem Speichern: Termine, neu gesetzte Lerneinheiten und, wenn etwas keinen Platz fand, der Grund in einem kurzen Satz
     * („Kein Platz für Blatt 1: Der Tag ist lernfrei.“). „0 Lerneinheiten“ steht nie ohne Erklärung.
     *
     * @param ersterTitel das erste Stück ohne Platz, {@code grund} sein Grund (beide nur bei {@code ohnePlatz > 0})
     */
    public static String gespeichert(int material, int einheiten, int ohnePlatz, String ersterTitel, String grund) {
        String text = "Materialplan gespeichert: " + termine(material) + ", " + lerneinheiten(einheiten) + ".";
        if (ohnePlatz > 0) {
            return text + " Kein Platz für " + (ohnePlatz == 1 ? ersterTitel : stuecke(ohnePlatz) + ", zuerst " + ersterTitel) + ": " + grund;
        }
        return einheiten == 0 && material > 0 ? text + " " + ALLES_VORBEI : text;
    }

    /** Eine Fortschrittszeile: "Blätter 2 von 10". */
    public static String fortschrittTeil(String name, int geschafft, int gesamt) {
        return name + " " + geschafft + " von " + gesamt;
    }

    public static String tag(LocalDate datum) {
        return datum.format(TAG);
    }
}
