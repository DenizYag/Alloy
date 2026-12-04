package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Alle Texte des Materialplans (Eingabe, Fehler, Einträge, Fortschritt); Texte mit Zahlen sind Methoden. */
public final class MaterialplanText {

    private MaterialplanText() {
    }

    public static final String LINK = Sprache.t("Materialplan ›", "Material plan ›");
    public static final String TITEL = Sprache.t("Materialplan", "Material plan");
    /** Die Blase am grauen Link "Materialplan ›" eines bestandenen Moduls. */
    public static final String BESTANDEN = Sprache.t("Modul ist schon bestanden.", "Module is already passed.");
    /** Die Blase am grauen Link bei einem nicht bestandenen Modul; der Link darin führt zur Versuchsseite des Moduls. */
    public static final String NICHT_BESTANDEN = Sprache.t("Plane zuerst einen neuen Versuch.", "Plan a new attempt first.");
    public static final String VERSUCH_PLANEN = Sprache.t("Versuch planen ›", "Plan attempt ›");
    public static final String KOPF_MATERIAL = Sprache.t("Material", "Material");
    public static final String KEIN_MATERIAL = "–"; // bleibt deutsch: Gedankenstrich ohne Sprache
    /** Hinweis im Formular: Der Plan gehört zum Modul, nicht zu einem Lernplan-Entwurf. */
    public static final String SOFORT = Sprache.t("Wird sofort gespeichert.", "Saved right away.");
    public static final String ERKLAERUNG = Sprache.t("Trage ein, wie viel Material es gibt und wann es erscheint. Eine Zeile darf leer bleiben. "
            + "Die App legt alle Termine im Kalender an und plant Lerneinheiten dazu. Vorlesungen werden nicht angelegt.",
            "Enter how much material there is and when it is released. A row may stay empty. "
            + "The app adds all dates to the calendar and plans study sessions for them. Lectures are not added.");
    /** Die Zeile unter der Anzahl der Übungsblätter: die Gesamtzahl aus Anzahl je Runde, Zeitraum, Rhythmus und Ausfall; leer bei 0. */
    public static String insgesamtBlaetter(int gesamt) {
        if (gesamt <= 0) {
            return "";
        }
        return Sprache.englisch() ? "Total: " + gesamt + (gesamt == 1 ? " exercise sheet." : " exercise sheets.")
                : "Insgesamt " + gesamt + (gesamt == 1 ? " Übungsblatt." : " Übungsblätter.");
    }

    /** Tipp an der Spalte Anzahl: Sie gilt je Termin-Runde. */
    public static final String ANZAHL_TIPP = Sprache.t("So viele erscheinen an jedem Termin (jede Woche bzw. alle 2 Wochen). 0 = keine.",
            "This many appear at each date (every week or every 2 weeks). 0 = none.");

    /** Hinweis im Kalender-Formular bei einem Blatt aus dem Materialplan. */
    public static final String BLATT_FRIST_NUR_DIESES = Sprache.t("Gilt nur für dieses Blatt.", "Applies to this sheet only.");

    public static final String FOLIEN = Sprache.t("Folien", "Slides");
    public static final String SKRIPT = Sprache.t("Skript", "Script");
    public static final String BLAETTER = Sprache.t("Übungsblätter", "Exercise sheets");
    public static final String ANZAHL = Sprache.t("Anzahl", "Count");
    public static final String WOCHENTAG = Sprache.t("Wochentag", "Weekday");
    public static final String UHRZEIT = Sprache.t("Uhrzeit", "Time");
    public static final String SONSTIGES_NEU = Sprache.t("Sonstiges hinzufügen", "Add other");
    public static final String SONSTIGES_NAME = Sprache.t("Name, zum Beispiel Praktikum", "Name, e.g. lab course");
    public static final String SONSTIGES_ENTFERNEN = Sprache.t("Zeile entfernen", "Remove row");
    public static final String ERSTE = Sprache.t("Erstes Datum", "First date");
    public static final String LETZTE = Sprache.t("Letztes Datum", "Last date");
    public static final String RHYTHMUS = Sprache.t("Rhythmus", "Rhythm");
    public static final String JEDE_WOCHE = Sprache.t("Jede Woche", "Every week");
    public static final String ALLE_ZWEI = Sprache.t("Alle 2 Wochen", "Every 2 weeks");
    public static final String FRIST = Sprache.t("Abgabefrist der Übungsblätter in Tagen", "Exercise sheet deadline in days");
    public static final String FRIST_HINWEIS = Sprache.t("0 oder leer = keine Frist", "0 or empty = no deadline");
    /** Grauer Platzhalter im leeren Feld der Frist (die Zahl 90 ist {@link Materialtermine#MAX_FRIST_TAGE}). */
    public static String fristPlatzhalter() {
        return Sprache.t("Tage, 0–", "Days, 0–") + Materialtermine.MAX_FRIST_TAGE;
    }

    /** Der Rat, wenn für Lernmaterial vor der Frist kein Platz frei ist (steht an der orangen Zeile im Wochenplan und an der Warnung im Panel). */
    public static final String RAT_KEIN_PLATZ = Sprache.t("Verlängere die Frist oder ändere die lernfreie Zeit.",
            "Extend the deadline or change your study-free time.");
    public static final String FRIST_TIPP = Sprache.t("So viele Tage nach der Freigabe ist ein Übungsblatt fällig. Standard: 7 Tage. 0 oder leer: keine Frist, dann gilt ein Blatt bis zur nächsten Freigabe.",
            "An exercise sheet is due this many days after release. Default: 7 days. 0 or empty: no deadline, so a sheet counts until the next release.");
    public static final String AUSFALL = Sprache.t("Ausfallwochen", "Weeks off");
    public static final String AUSFALL_TIPP = Sprache.t("Zeiträume ohne Freigabe, zum Beispiel Feiertage oder vorlesungsfreie Zeit. Ein Termin darin entfällt, die Zählung geht danach weiter.",
            "Periods without release, e.g. holidays or the break between terms. A date in it is skipped, counting continues afterwards.");
    public static final String AUSFALL_NEU = Sprache.t("Zeitraum hinzufügen", "Add period");
    public static final String SPEICHERN = Sprache.t("Speichern", "Save");
    public static final String LOESCHEN = Sprache.t("Plan löschen", "Delete plan");
    public static final String SCHLIESSEN = Sprache.t("Schließen", "Close");
    public static final String LOESCHEN_FRAGE = Sprache.t("Materialplan löschen?", "Delete material plan?"); // Runde 13c: die Frage ist der Titel
    public static final String LOESCHEN_FOLGE = Sprache.t("Offene Folien, Blätter und Lerneinheiten verlassen den Kalender. Abgehakte bleiben.",
            "Open slides, sheets and study sessions leave the calendar. Checked ones stay.");
    public static final String NICHTS = Sprache.t("Gib bei mindestens einer Zeile eine Anzahl an.", "Enter a count in at least one row.");
    public static final String DATUM_FEHLT = Sprache.t("Gib das erste und das letzte Datum an.", "Enter the first and the last date.");
    public static final String LETZTES_VOR_ERSTEM = Sprache.t("Das letzte Datum liegt vor dem ersten.", "The last date is before the first.");
    public static final String RHYTHMUS_FALSCH = Sprache.t("Wähle jede Woche oder alle 2 Wochen.", "Choose every week or every 2 weeks.");
    public static final String NAME_FEHLT = Sprache.t("Gib der Zeile unter Sonstiges einen Namen.", "Give the row under Other a name.");
    public static final String NAME_ZEICHEN = Sprache.t("Der Name enthält ein ungültiges Zeichen.", "The name contains an invalid character.");

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern(Sprache.t("dd.MM.yyyy", "dd/MM/yyyy"));

    /** Kurzstatus eines Plans für Listen, zum Beispiel "6 Folien, 5 Blätter"; ohne Material "–". */
    public static String kurzstatus(java.util.List<Materialtermine.Zeile> zeilen) {
        String text = zeilen.stream().filter(z -> z.anzahl() > 0).map(z -> z.anzahl() + " " + switch (z.art()) {
            case FOLIEN -> z.anzahl() == 1 ? Sprache.t("Folie", "slide") : Sprache.t("Folien", "slides");
            case SKRIPT -> Sprache.t("Skript", "script");
            case BLAETTER -> z.anzahl() == 1 ? Sprache.t("Blatt", "sheet") : Sprache.t("Blätter", "sheets");
            case SONSTIGES -> z.name();
        }).collect(java.util.stream.Collectors.joining(", "));
        return text.isEmpty() ? KEIN_MATERIAL : text;
    }

    /** Die Summe für die Spalte "Material" im Lern-Planer: "14 Stück"; ohne Material "–" (die Aufschlüsselung steht im Tooltip, siehe {@link #kurzstatus}). */
    public static String summe(java.util.List<Materialtermine.Zeile> zeilen) {
        int anzahl = zeilen.stream().mapToInt(Materialtermine.Zeile::anzahl).sum();
        return anzahl <= 0 ? KEIN_MATERIAL : anzahl + Sprache.t(" Stück", anzahl == 1 ? " item" : " items");
    }

    /** Warnungen des Verteilers beginnen so, damit die Tabelle des Lern-Planers sie von anderen Hinweisen unterscheidet. */
    public static final String WARN_PREFIX = Sprache.t("Material: ", "Material: ");
    /** Der Schalter je Modul in der Spalte "Material" des Lern-Planers (Knopf rechts = An). */
    public static final String STOFF = Sprache.t("Stoff einplanen", "Plan material");
    public static final String STOFF_TIPP = Sprache.t("Folien, Skripte und Blätter aus dem Materialplan werden eingeplant und zählen zum Lernfortschritt.",
            "Slides, scripts and sheets from the material plan are scheduled and count towards study progress.");
    /** Die Blase am grauen Schalter eines Moduls ohne Materialplan. */
    public static final String STOFF_OHNE_MATERIAL = Sprache.t("Dieses Modul hat noch keinen Materialplan.", "This module has no material plan yet.");

    /** Wie viele Material-Stücke in den Warnungen der Module ohne Platz geblieben sind (Warnungen mit {@link #WARN_PREFIX}). */
    public static int keinPlatzAnzahl(java.util.List<LernplanAnalyse.ModulErgebnis> module) {
        return (int) module.stream().flatMap(m -> m.warnungen().stream()).filter(w -> w.startsWith(WARN_PREFIX)).count();
    }

    /** Die orange Zeile im Wochenplan und im Planer: Zahl der Stücke ohne Platz und der Rat; ohne fehlende Stücke {@code null}. */
    public static String keinPlatzHinweis(int stuecke) {
        if (stuecke <= 0) {
            return null;
        }
        return Sprache.englisch() ? "No room before the deadline for " + stuecke(stuecke) + " of study material. " + RAT_KEIN_PLATZ
                : "Für " + stuecke(stuecke) + " Lernmaterial ist vor der Frist kein Platz frei. " + RAT_KEIN_PLATZ;
    }

    public static String keinPlatz(String modul, String titel) {
        return Sprache.englisch() ? WARN_PREFIX + "No room for “" + titel + "” (" + modul + ") before the deadline. " + RAT_KEIN_PLATZ
                : WARN_PREFIX + "Für „" + titel + "“ (" + modul + ") ist bis zur Frist kein Platz. " + RAT_KEIN_PLATZ;
    }

    public static String vorFreigabe(String titel, LocalDate freigabe) {
        return Sprache.englisch() ? "“" + titel + "” is released on " + freigabe.format(TAG) + "."
                : "„" + titel + "“ erscheint erst am " + freigabe.format(TAG) + ".";
    }

    public static String nachAbgabe(String titel, LocalDate abgabe) {
        return Sprache.englisch() ? "“" + titel + "” is due from " + abgabe.format(TAG) + "."
                : "„" + titel + "“ ist ab dem " + abgabe.format(TAG) + " abzugeben.";
    }

    public static String nachFrist(String titel, LocalDate faellig) {
        return Sprache.englisch() ? "After " + faellig.format(TAG) + " the next material for “" + titel + "” is already out."
                : "Nach dem " + faellig.format(TAG) + " kommt schon das nächste Material zu „" + titel + "“.";
    }

    /** Der Tag kurz mit Wochentag, zum Beispiel "Do 19.11.". */
    public static String tagKurz(LocalDate tag) {
        String name = tag.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, Sprache.locale()).replace(".", "");
        return Sprache.englisch() ? name + " " + String.format("%02d/%02d", tag.getDayOfMonth(), tag.getMonthValue())
                : name + " " + String.format("%02d.%02d.", tag.getDayOfMonth(), tag.getMonthValue());
    }

    // Gründe, warum eine Einheit eines Stücks im Wochenplan nicht dorthin gezogen werden kann (der Zug wird blockiert, die Einheit springt zurück).

    /** Tooltip einer Einheit zu einem Stück im Wochenplan: Stück, Modul, Zeit, Dauer, ab wann es verfügbar ist und bis wann es abgegeben bzw. durchgearbeitet sein muss. */
    public static String einheitTooltip(MaterialPlatzierung.Stueck s, String modul, String zeit, int dauerMinuten) {
        return s.titel() + " · " + modul + " · " + zeit + " · " + LernplanWochenplan.stundenText(dauerMinuten) + Sprache.t(". Verfügbar ab ", ". Available from ")
                + tagKurz(s.freigabe()) + " · "
                + (s.blatt() ? Sprache.t("Abgabe bis ", "Submit by ") : Sprache.t("Fällig bis ", "Due by ")) + tagKurz(s.faellig()) + ".";
    }

    // Der Abschnitt "Material" im Panel des Wochenplans (Schritt 2): eine Zeile je Stück.

    public static final String MATERIAL_TITEL = Sprache.t("Material", "Material");
    /** So viele Zeilen sind sichtbar, dann scrollt nur die Liste. */
    public static final int MATERIAL_ZEILEN = 8;

    /** "Blatt 1 · Mo 16.11. 10:30 · Abgabe Di 17.11. 10:00" (übriges Material: "Fällig"). */
    public static String materialZeile(MaterialPlatzierung.Stueck s, LocalDate tag, java.time.LocalTime beginn) {
        return s.titel() + " · " + tagKurz(tag) + " " + beginn + " · "
                + (s.blatt() ? Sprache.t("Abgabe ", "Submit ") : Sprache.t("Fällig ", "Due ")) + tagKurz(s.faellig()) + zeitAnhang(s.faelligZeit());
    }

    public static String materialOhnePlatz(String titel) {
        return titel + Sprache.t(" · kein Platz", " · no room");
    }

    /** Hinweis, wenn die gezeigte Woche kein Material hat: das nächste liegt in dieser Kalenderwoche. */
    public static String materialAbKw(int kalenderwoche) {
        return Sprache.englisch() ? "Material starts in week " + kalenderwoche + "." : "Material liegt ab KW " + kalenderwoche + ".";
    }

    public static String sperreVorFreigabe(String titel, LocalDate freigabe, java.time.LocalTime zeit) {
        boolean mitZeit = zeit != null && zeit.isAfter(java.time.LocalTime.MIN);
        return Sprache.englisch() ? titel + " is only available from " + tagKurz(freigabe) + (mitZeit ? " at " + zeit : "") + "."
                : titel + " ist erst ab " + tagKurz(freigabe) + (mitZeit ? " um " + zeit + " Uhr" : "") + " verfügbar.";
    }

    public static String sperreNachAbgabe(String titel, LocalDate abgabe) {
        return sperreNachAbgabe(titel, abgabe, null);
    }

    /** Mit Uhrzeit der Abgabe: "Blatt 3 muss bis Mi 25.11. 10:00 abgegeben sein." */
    public static String sperreNachAbgabe(String titel, LocalDate abgabe, java.time.LocalTime zeit) {
        return Sprache.englisch() ? titel + " must be submitted by " + tagKurz(abgabe) + zeitAnhang(zeit) + "."
                : titel + " muss bis " + tagKurz(abgabe) + zeitAnhang(zeit) + " abgegeben sein.";
    }

    public static String sperreNachFrist(String titel, LocalDate faellig) {
        return sperreNachFrist(titel, faellig, null);
    }

    public static String sperreNachFrist(String titel, LocalDate faellig, java.time.LocalTime zeit) {
        return Sprache.englisch() ? titel + " must be worked through by " + tagKurz(faellig) + zeitAnhang(zeit) + "."
                : titel + " muss bis " + tagKurz(faellig) + zeitAnhang(zeit) + " durchgearbeitet sein.";
    }

    private static String zeitAnhang(java.time.LocalTime zeit) {
        return zeit != null && zeit.isAfter(java.time.LocalTime.MIN) ? " " + zeit : "";
    }

    public static String sperreNachPruefung(String titel) {
        return titel + Sprache.t(" muss vor der Prüfung liegen.", " must be before the exam.");
    }

    // Die Endungen werden beim Wiedererkennen gespeicherter Titel gebraucht; deshalb zählen beide Sprachen (alte Titel bleiben, wie gespeichert).
    private static final String[] ARBEIT = {Sprache.t(" durcharbeiten", " work through"), Sprache.t(" bearbeiten", " complete")};
    private static final String[] ARBEIT_DE = {" durcharbeiten", " bearbeiten"}; // bleibt deutsch: gespeicherte Titel erkennen
    private static final String[] ARBEIT_EN = {" work through", " complete"};

    /** Titel der Arbeits-Einheit zu einem Stück: "Folien 3" wird "Folien 3 durcharbeiten", ein Übungsblatt "Blatt 4" wird "Blatt 4 bearbeiten". */
    public static String arbeitTitel(String stueckTitel, boolean blatt) {
        return stueckTitel + ARBEIT[blatt ? 1 : 0];
    }

    /** Der Titel des Stücks, zu dem ein Lerneinheit-Titel gehört ("Blatt 4 bearbeiten" gibt "Blatt 4"); leer, wenn er nicht so aussieht. */
    public static java.util.Optional<String> stueckTitel(String lernTitel) {
        if (lernTitel == null) {
            return java.util.Optional.empty();
        }
        for (String ende : new String[] {ARBEIT_DE[0], ARBEIT_DE[1], NACHHOLEN_DE, ARBEIT_EN[0], ARBEIT_EN[1], NACHHOLEN_EN}) {
            if (lernTitel.endsWith(ende) && lernTitel.length() > ende.length()) {
                return java.util.Optional.of(lernTitel.substring(0, lernTitel.length() - ende.length()));
            }
        }
        return java.util.Optional.empty();
    }

    private static final String NACHHOLEN = Sprache.t(" nachholen", " catch up");
    private static final String NACHHOLEN_DE = " nachholen"; // bleibt deutsch: gespeicherte Titel erkennen
    private static final String NACHHOLEN_EN = " catch up";

    /** Titel der Einheit, die ein überfälliges Stück nachholt: "Blatt 4" wird "Blatt 4 nachholen" (gehört wie die Arbeits-Einheit zum Stück und zählt nie zusätzlich). */
    public static String nachholTitel(String stueckTitel) {
        return stueckTitel + NACHHOLEN;
    }

    public static String anzahlFalsch(int max) {
        return Sprache.englisch() ? "The count must be between 0 and " + max + "." : "Die Anzahl muss zwischen 0 und " + max + " liegen.";
    }

    public static String fristFalsch(int max) {
        return Sprache.englisch() ? "The deadline is between 1 and " + max + " days. 0 or empty means no deadline."
                : "Die Frist liegt zwischen 1 und " + max + " Tagen. 0 oder leer heißt keine Frist.";
    }

    public static String nameZuLang(int max) {
        return Sprache.englisch() ? "The name may have at most " + max + " characters." : "Der Name darf höchstens " + max + " Zeichen haben.";
    }

    public static String nameDoppelt(String name) {
        return Sprache.englisch() ? "The name “" + name + "” already exists. Choose another."
                : "Den Namen „" + name + "“ gibt es schon. Wähle einen anderen.";
    }

    public static String zuVieleZeilen(int max) {
        return Sprache.englisch() ? "At most " + max + " rows are possible under Other." : "Es sind höchstens " + max + " Zeilen unter Sonstiges möglich.";
    }

    public static String wochentagFehlt(String zeile) {
        return zeile + Sprache.t(": Wähle Wochentag und Uhrzeit der Freigabe.", ": Choose weekday and time of release.");
    }

    public static String zuWenigeTermine(String zeile, int moeglich, int noetig) {
        return Sprache.englisch() ? zeile + ": Only " + moeglich + " release dates possible, " + noetig
                + " needed. Choose a later last date, fewer weeks off or every week."
                : zeile + ": Nur " + moeglich + " Freigabetermine möglich, gebraucht werden " + noetig
                + ". Wähle ein späteres letztes Datum, weniger Ausfallwochen oder jede Woche.";
    }

    /** "1 Termin", "7 Termine", "0 Termine". */
    public static String termine(int anzahl) {
        return Sprache.englisch() ? anzahl + (anzahl == 1 ? " date" : " dates") : anzahl + (anzahl == 1 ? " Termin" : " Termine");
    }

    /** "1 Lerneinheit", "5 Lerneinheiten". */
    public static String lerneinheiten(int anzahl) {
        return Sprache.englisch() ? anzahl + (anzahl == 1 ? " study session" : " study sessions")
                : anzahl + (anzahl == 1 ? " Lerneinheit" : " Lerneinheiten");
    }

    /** "1 Blatt", "3 Blätter". */
    public static String blaetter(int anzahl) {
        return Sprache.englisch() ? anzahl + (anzahl == 1 ? " sheet" : " sheets") : anzahl + (anzahl == 1 ? " Blatt" : " Blätter");
    }

    /** "1 Stück", "2 Stücke". */
    public static String stuecke(int anzahl) {
        return Sprache.englisch() ? anzahl + (anzahl == 1 ? " item" : " items") : anzahl + (anzahl == 1 ? " Stück" : " Stücke");
    }

    /** Der Grund, wenn zwischen Freigabe und Abgabe (bzw. nächstem Termin) gar keine Zeit liegt. */
    public static final String GRUND_FENSTER_LEER = Sprache.t("Zwischen Freigabe und Abgabe bleibt keine Zeit.", "There is no time between release and submission.");
    /** Erklärung zu „0 Lerneinheiten“, wenn alle Termine schon vorbei oder abgehakt sind. */
    public static final String ALLES_VORBEI = Sprache.t("Alle Termine sind vorbei oder abgehakt.", "All dates are past or checked off.");

    /**
     * Meldung nach dem Speichern: Termine, neu gesetzte Lerneinheiten und, wenn etwas keinen Platz fand, der Grund in einem kurzen Satz
     * („Kein Platz für Blatt 1: Der Tag ist lernfrei.“). „0 Lerneinheiten“ steht nie ohne Erklärung.
     *
     * @param ersterTitel das erste Stück ohne Platz, {@code grund} sein Grund (beide nur bei {@code ohnePlatz > 0})
     */
    public static String gespeichert(int material, int einheiten, int ohnePlatz, String ersterTitel, String grund) {
        String text = Sprache.t("Materialplan gespeichert: ", "Material plan saved: ") + termine(material) + ", " + lerneinheiten(einheiten) + ".";
        if (ohnePlatz > 0) {
            return text + Sprache.t(" Kein Platz für ", " No room for ")
                    + (ohnePlatz == 1 ? ersterTitel : stuecke(ohnePlatz) + Sprache.t(", zuerst ", ", first ") + ersterTitel) + ": " + grund;
        }
        return einheiten == 0 && material > 0 ? text + " " + ALLES_VORBEI : text;
    }

    /** Eine Fortschrittszeile: "Blätter 2 von 10". */
    public static String fortschrittTeil(String name, int geschafft, int gesamt) {
        return name + " " + geschafft + Sprache.t(" von ", " of ") + gesamt;
    }

    public static String tag(LocalDate datum) {
        return datum.format(TAG);
    }
}
