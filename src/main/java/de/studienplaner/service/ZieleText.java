package de.studienplaner.service;

import de.studienplaner.model.ZielArt;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.Set;

/** Runde 15: alle Texte des Bereichs Ziele und Gewohnheiten. Texte mit Zahlen sind Methoden. */
public final class ZieleText {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern(Sprache.englisch() ? "MM/dd/yyyy" : "dd.MM.yyyy");

    public static final String TITEL = Sprache.t("Ziele und Gewohnheiten", "Goals and habits");
    public static final String BEREICH = Sprache.t("Habits, Ziele mit klarem Fortschritt und Tagesreflexion.", "Habits, goals with clear progress and daily reflection.");
    public static final String KACHEL_ZEILE = Sprache.t("Habits, Ziele, Reflexion", "Habits, Goals, Reflection");
    public static final String REITER_GEWOHNHEITEN = "Habits";
    public static final String REITER_ZIELE = Sprache.t("Ziele", "Goals");
    public static final String REITER_REFLEXION = Sprache.t("Tagesreflexion", "Daily reflection");
    public static final String NICHT_GEFUNDEN = Sprache.t("Diesen Eintrag gibt es nicht mehr.", "This entry no longer exists.");
    public static final String HINZUFUEGEN = Sprache.t("Hinzufügen", "Add");
    public static final String SPEICHERN = Sprache.t("Speichern", "Save");
    public static final String ABBRECHEN = Sprache.t("Abbrechen", "Cancel");
    public static final String BEARBEITEN = Sprache.t("Bearbeiten", "Edit");
    public static final String NAME = "Name";
    public static final String WOCHENTAGE = Sprache.t("Wochentage", "Weekdays");
    public static final String NEUE_GEWOHNHEIT = Sprache.t("Neuer Habit", "New habit");
    public static final String GEWOHNHEIT_LOESCHEN_KNOPF = Sprache.t("Habit löschen", "Delete habit");
    public static final String GEWOHNHEIT_GESPEICHERT = Sprache.t("Habit gespeichert.", "Habit saved.");
    public static final String MODUL_KEINS = Sprache.t("Kein Modul", "No module");

    private ZieleText() {
    }

    public static String zuLang(int max) {
        return Sprache.englisch() ? "The text is too long (at most " + max + " characters)." : "Der Text ist zu lang (höchstens " + max + " Zeichen).";
    }

    // ---------- Gewohnheiten

    public static final String NAME_PROMPT = Sprache.t("Neuer Habit, etwa 20 Minuten lesen", "New habit, e.g. read for 20 minutes");
    public static final String NAME_FEHLT = Sprache.t("Gib dem Habit einen Namen.", "Give the habit a name.");
    public static final String TAGE_FEHLEN = Sprache.t("Wähle mindestens einen Wochentag.", "Choose at least one weekday.");
    public static final String PRO_WOCHE_UNGUELTIG = Sprache.t("Wähle 1 bis 7 Mal pro Woche.", "Choose 1 to 7 times per week.");
    public static final String WIEDERHOLUNG = Sprache.t("Wiederholung", "Repeat");
    public static final String ART_TAEGLICH = Sprache.t("Täglich", "Daily");
    public static final String ART_TAGE = Sprache.t("Bestimmte Tage", "Specific days");
    public static final String ART_WOCHE = Sprache.t("X-mal pro Woche", "X times per week");
    public static final String MAL_PRO_WOCHE = Sprache.t("-mal pro Woche", " times per week");
    public static final String ZUKUNFT = Sprache.t("Abhaken geht nur bis heute.", "You can only tick up to today.");
    public static final String GEWOHNHEIT_LEER = Sprache.t("Noch kein Habit. Leg rechts den ersten an.", "No habit yet. Create the first one on the right.");
    public static final String TAEGLICH = Sprache.t("täglich", "daily");
    public static final String HAKEN_AN = Sprache.t("Heute erledigt. Klick nimmt den Haken weg.", "Done today. Click to remove the tick.");
    public static final String HAKEN_AUS = Sprache.t("Heute abhaken", "Tick off today");
    public static final String HEUTE_FREI = Sprache.t("Heute frei", "Free today");
    public static final String HEATMAP = Sprache.t("Letzte 12 Wochen", "Last 12 weeks");
    public static final String HEUTE = Sprache.t("Heute", "Today");
    public static final String WENIGER = Sprache.t("weniger", "less");
    public static final String MEHR = Sprache.t("mehr", "more");
    public static final String GEWOHNHEIT_HINWEIS = Sprache.t("Kreis anklicken hakt für heute ab; Doppelklick bearbeitet.", "Click the circle to tick off today; double-click to edit.");
    public static final String TAGE_ERKLAERUNG = Sprache.t("An diesen Tagen ist der Habit fällig. Freie Tage unterbrechen die Serie nicht.",
            "The habit is due on these days. Free days do not break the streak.");
    public static final String WOCHE_ERKLAERUNG = Sprache.t("Die Tage sind frei wählbar. Die Serie zählt Wochen (Montag bis Sonntag), die ab dieser Zahl an Haken geschafft sind.",
            "You can pick any days. The streak counts weeks (Monday to Sunday) in which this number of ticks is reached.");
    public static final String TAEGLICH_ERKLAERUNG = Sprache.t("Jeden Tag fällig. Ein Tag ohne Haken beendet die Serie.",
            "Due every day. A day without a tick ends the streak.");

    /** Kurzname des Wochentags („Mo“). */
    public static String tagKurz(DayOfWeek tag) {
        return tag.getDisplayName(TextStyle.SHORT, Sprache.locale()).replace(".", "");
    }

    /** „täglich“ oder „Mo, Mi, Fr“. */
    public static String wochentage(Set<DayOfWeek> tage) {
        if (tage.size() == 7) {
            return TAEGLICH;
        }
        return String.join(", ", tage.stream().sorted().map(ZieleText::tagKurz).toList());
    }

    /** „3-mal pro Woche“, sonst „täglich“ oder „Mo, Mi, Fr“. */
    public static String wiederholung(Set<DayOfWeek> tage, Integer proWoche) {
        return proWoche == null ? wochentage(tage) : proWoche + MAL_PRO_WOCHE;
    }

    /** „2 von 3 diese Woche“. */
    public static String wocheStand(int erledigt, int soll) {
        return Sprache.englisch() ? erledigt + " of " + soll + " this week" : erledigt + " von " + soll + " diese Woche";
    }

    public static String serie(int tage) {
        return serie(tage, false);
    }

    /** „5 Tage“ oder bei „X-mal pro Woche“ „5 Wochen“. */
    public static String serie(int n, boolean wochen) {
        return FEUER + " " + serieZahl(n, wochen);
    }

    /** Das Flammen-Symbol der Serie; die Oberfläche färbt es als Feuerverlauf. */
    public static final String FEUER = "🔥";

    /** „5 Tage“ ohne Symbol. */
    public static String serieZahl(int n, boolean wochen) {
        return n + einheit(n, wochen);
    }

    public static String erledigtAm(LocalDate tag) {
        return Sprache.t("Erledigt am ", "Done on ") + tagKurz(tag.getDayOfWeek()) + ", " + DATUM.format(tag);
    }

    public static final String TAG_FREI = Sprache.t("frei", "free");
    public static final String TAG_KEINE_HABITS = Sprache.t("Noch kein Habit.", "No habit yet.");
    public static String serieTooltip(int serie, int rekord) {
        return serieTooltip(serie, rekord, false);
    }

    public static String serieTooltip(int serie, int rekord, boolean wochen) {
        return Sprache.englisch()
                ? "Streak: " + serie + einheit(serie, wochen) + " in a row. Record: " + rekord + einheit(rekord, wochen) + "."
                : "Serie: " + serie + einheit(serie, wochen) + " in Folge. Rekord: " + rekord + einheit(rekord, wochen) + ".";
    }

    private static String einheit(int n, boolean wochen) {
        if (Sprache.englisch()) {
            return wochen ? (n == 1 ? " week" : " weeks") : (n == 1 ? " day" : " days");
        }
        return wochen ? (n == 1 ? " Woche" : " Wochen") : (n == 1 ? " Tag" : " Tage");
    }

    public static String heuteStand(int erledigt, int faellig) {
        if (Sprache.englisch()) {
            return faellig == 0 ? "Nothing is due today." : erledigt + " of " + faellig + " done";
        }
        return faellig == 0 ? "Heute ist nichts fällig." : erledigt + " von " + faellig + " erledigt";
    }

    /** Tooltip eines Felds der Heatmap: „Mo, 03.11.2026: 2 von 3 erledigt“. */
    public static String feldTooltip(LocalDate tag, int erledigt, int faellig) {
        String rest;
        if (faellig == 0 && erledigt == 0) {
            rest = Sprache.t("nichts fällig", "nothing due");
        } else {
            int alle = Math.max(faellig, erledigt);
            rest = Sprache.englisch() ? erledigt + " of " + alle + " done" : erledigt + " von " + alle + " erledigt";
        }
        return tagKurz(tag.getDayOfWeek()) + ", " + DATUM.format(tag) + ": " + rest;
    }

    public static String gewohnheitLoeschen(String name) {
        return Sprache.t("Habit ", "Habit ") + RueckfrageText.nameLoeschen(name);
    }

    // ---------- Ziele

    public static final String NEUES_ZIEL = Sprache.t("Neues Ziel", "New goal");
    public static final String ZIEL_TITEL = Sprache.t("Titel", "Title");
    public static final String ZIEL_TITEL_PROMPT = Sprache.t("Titel, etwa Statistik bestehen", "Title, e.g. pass Statistics");
    public static final String TITEL_FEHLT = Sprache.t("Gib dem Ziel einen Titel.", "Give the goal a title.");
    public static final String DATUM_FEHLT = Sprache.t("Wähle ein Zieldatum.", "Choose a target date.");
    public static final String ZIELDATUM = Sprache.t("Zieldatum", "Target date");
    public static final String MODUL_PROMPT = Sprache.t("Modul (optional)", "Module (optional)");
    public static final String MODUL_ERKLAERUNG = Sprache.t("Mit Modul: Ist es bestanden, gilt das Ziel als erreicht.",
            "With a module: once it is passed, the goal counts as reached.");
    public static final String ERREICHT = Sprache.t("Ziel erreicht", "Goal reached");
    public static final String TEILSCHRITTE = Sprache.t("Teilschritte", "Steps");
    public static final String SCHRITT_PROMPT = Sprache.t("Neuer Teilschritt, Enter fügt ihn hinzu", "New step, Enter adds it");
    public static final String SCHRITT_LEER = Sprache.t("Gib dem Teilschritt einen Text.", "Give the step a text.");
    public static final String ZIEL_LEER = Sprache.t("Noch kein Ziel. Leg rechts das erste an.", "No goal yet. Create the first one on the right.");
    public static final String ZIEL_GESPEICHERT = Sprache.t("Ziel gespeichert.", "Goal saved.");
    public static final String ZIEL_LOESCHEN = Sprache.t("Ziel löschen", "Delete goal");
    public static final String SCHRITT_ENTFERNEN = Sprache.t("Teilschritt entfernen", "Remove step");
    public static final String SPARZIEL_PROMPT = Sprache.t("Sparziel (optional)", "Savings goal (optional)");
    public static final String SPARZIEL_ERKLAERUNG = Sprache.t("Mit Sparziel kommt der Fortschritt aus dem Sparziel. Ein Ziel hat Modul oder Sparziel, nicht beides.",
            "With a savings goal, progress comes from the savings goal. A goal has a module or a savings goal, not both.");
    public static final String SPARZIEL_FORTSCHRITT = Sprache.t("Fortschritt aus dem Sparziel", "Progress from the savings goal");
    public static final String NUR_EINES = Sprache.t("Ein Ziel kann Modul oder Sparziel haben, nicht beides.", "A goal can have a module or a savings goal, not both.");
    public static final String MODUL_BESTANDEN = Sprache.t("Modul bestanden", "Module passed");

    public static final String ART = Sprache.t("Art des Ziels", "Type of goal");
    public static final String ART_TEILSCHRITTE = Sprache.t("Teilschritte", "Steps");
    public static final String ART_ZAEHLER = Sprache.t("Zähler", "Counter");
    public static final String ART_MANUELL = Sprache.t("Manuell", "Manual");
    public static final String ART_MODUL = Sprache.t("Modul", "Module");
    public static final String ART_SPARZIEL = Sprache.t("Sparziel", "Savings goal");
    public static final String IST = Sprache.t("Stand", "Current");
    public static final String SOLL = Sprache.t("Ziel", "Target");
    public static final String PLUS_EINS = "+1";
    public static final String PLUS_EINS_TIPP = Sprache.t("Zähler um 1 erhöhen", "Increase the counter by 1");
    public static final String MANUELL_PROZENT = Sprache.t("Fortschritt", "Progress");
    public static final String ZAEHLER_FEHLT = Sprache.t("Gib beim Zähler eine Zielzahl über 0 an.", "Enter a target number above 0 for the counter.");
    public static final String MODUL_FEHLT = Sprache.t("Wähle ein Modul.", "Choose a module.");
    public static final String SPARZIEL_FEHLT = Sprache.t("Wähle ein Sparziel.", "Choose a savings goal.");
    public static final String ART_ERKLAERUNG = Sprache.englisch()
            ? "Steps: done ÷ all. Counter: current ÷ target. Manual: you set the value. "
            + "Module: 100 % once passed, otherwise the study sessions done in the active study plan. Savings goal: share from the savings goal."
            : "Teilschritte: erledigt ÷ alle. Zähler: Stand ÷ Ziel. Manuell: du stellst den Wert ein. "
            + "Modul: 100 %, wenn bestanden, sonst die erledigten Lerneinheiten im aktiven Lernplan. Sparziel: Anteil aus dem Sparziel.";

    public static String artName(ZielArt art) {
        return switch (art) {
            case TEILSCHRITTE -> ART_TEILSCHRITTE;
            case ZAEHLER -> ART_ZAEHLER;
            case MANUELL -> ART_MANUELL;
            case MODUL -> ART_MODUL;
            case SPARZIEL -> ART_SPARZIEL;
        };
    }

    /** „Stand 3 von 10“ am Zähler. */
    public static String zaehler(int ist, int soll) {
        return ist + Sprache.t(" von ", " of ") + soll;
    }

    /** Die Zeile „So rechnet sich das: …“ unter jedem Ziel: Quelle und Formel. */
    public static String rechnung(ZielArt art, boolean erreicht, ZieleRechnung.Stand s, String modulName) {
        boolean en = Sprache.englisch();
        String teilschritte = s.schritte() == 0 ? Sprache.t("ohne Teilschritte 0 %", "no steps, 0 %")
                : en ? s.erledigt() + " of " + s.schritte() + " steps done" : s.erledigt() + " von " + s.schritte() + " Teilschritten erledigt";
        String modul = modulName == null ? Sprache.t("Das Modul", "The module") : Sprache.t("Modul ", "Module ") + modulName;
        int lernErledigt = Math.max(0, s.lernErledigt() == null ? 0 : s.lernErledigt());
        String text = switch (art) {
            case TEILSCHRITTE -> teilschritte;
            case ZAEHLER -> zaehler(s.ist(), s.soll()) + Sprache.t(" (Stand ÷ Ziel)", " (current ÷ target)");
            case MANUELL -> Sprache.t("von dir auf ", "set by you to ") + s.manuell() + " %" + Sprache.t(" gesetzt", "");
            case MODUL -> s.modulBestanden() ? modul + Sprache.t(" ist bestanden", " is passed")
                    : s.lernGeplant() != null && s.lernGeplant() > 0
                    ? modul + ": " + (en ? lernErledigt + " of " + s.lernGeplant() + " study sessions in the study plan done"
                            : lernErledigt + " von " + s.lernGeplant() + " Lerneinheiten im Lernplan erledigt")
                    : modul + (en ? " is in no active study plan, so the steps count: " : " steht in keinem aktiven Lernplan, es zählen die Teilschritte: ") + teilschritte;
            case SPARZIEL -> s.sparAnteil() != null
                    ? Sprache.t("Anteil des Sparziels: ", "Share of the savings goal: ") + (int) Math.floor(s.sparAnteil() * 100) + Sprache.t(" % gespart", " % saved")
                    : Sprache.t("Das Sparziel hat noch keinen Stand, es zählen die Teilschritte: ", "The savings goal has no value yet, so the steps count: ") + teilschritte;
        };
        return Sprache.t("So rechnet sich das: ", "How this is calculated: ")
                + (erreicht ? Sprache.t("von dir als erreicht gesetzt, 100 %", "marked as reached by you, 100 %") : text) + ".";
    }

    public static String prozent(int prozent) {
        return prozent + " %";
    }

    /** „bis 12.03.2027 · noch 40 Tage“, „bis heute“ oder „seit 3 Tagen vorbei“. */
    public static String bis(LocalDate zieldatum, LocalDate heute) {
        if (zieldatum == null) {
            return "";
        }
        long tage = ChronoUnit.DAYS.between(heute, zieldatum);
        String rest;
        if (Sprache.englisch()) {
            rest = tage == 0 ? "today" : tage > 0 ? tage + (tage == 1 ? " day left" : " days left")
                    : -tage + (tage == -1 ? " day" : " days") + " overdue";
        } else {
            rest = tage == 0 ? "heute" : tage > 0 ? "noch " + tage + (tage == 1 ? " Tag" : " Tage")
                    : "seit " + -tage + (tage == -1 ? " Tag" : " Tagen") + " vorbei";
        }
        return Sprache.t("bis ", "until ") + DATUM.format(zieldatum) + " · " + rest;
    }

    public static String schritte(int erledigt, int alle) {
        if (Sprache.englisch()) {
            return alle == 0 ? "no steps" : erledigt + " of " + alle + (alle == 1 ? " step" : " steps");
        }
        return alle == 0 ? "ohne Teilschritte" : erledigt + " von " + alle + (alle == 1 ? " Teilschritt" : " Teilschritten");
    }

    public static String zielLoeschen(String titel) {
        return Sprache.t("Ziel ", "Goal ") + RueckfrageText.nameLoeschen(titel);
    }

    // ---------- Tagesreflexion

    public static final String TAG = Sprache.t("Tag", "Day");
    public static final String STIMMUNG = Sprache.t("Leistung heute (1–5)", "Performance today (1–5)");
    public static final String GUT = Sprache.t("Was lief gut?", "What went well?");
    public static final String SCHWACH = Sprache.t("Was war objektiv schwach?", "What was objectively weak?");
    public static final String MORGEN = Sprache.t("Konkrete Maßnahme für morgen", "One concrete action for tomorrow");
    public static final String STIMMUNG_FEHLT = Sprache.t("Wähle die Leistung von 1 bis 5.", "Choose the performance from 1 to 5.");
    public static final String TAG_FEHLT = Sprache.t("Wähle einen Tag.", "Choose a day.");
    public static final String DOPPELT = Sprache.t("Für diesen Tag gibt es schon einen Eintrag. Wähle ihn rechts in der Liste.",
            "This day already has an entry. Choose it in the list on the right.");
    public static final String VERLAUF = Sprache.t("Leistung der letzten 30 Tage", "Performance over the last 30 days");
    public static final String FRUEHER = Sprache.t("Frühere Einträge", "Earlier entries");
    public static final String REFLEXION_LEER = Sprache.t("Noch kein Eintrag.", "No entry yet.");
    public static final String VERLAUF_LEER = Sprache.t("Noch keine Leistung in den letzten 30 Tagen.", "No performance in the last 30 days yet.");
    public static final String REFLEXION_GESPEICHERT = Sprache.t("Eintrag gespeichert.", "Entry saved.");
    public static final String REFLEXION_LOESCHEN = Sprache.t("Eintrag löschen", "Delete entry");
    public static final String REFLEXION_ZUKUNFT = Sprache.t("Ein Eintrag geht nur bis heute.", "An entry is only possible up to today.");
    public static final String NUR_LOKAL = Sprache.t("Deine Einträge bleiben nur auf diesem Rechner.", "Your entries stay on this computer only.");
    public static final String NEUER_EINTRAG = Sprache.t("Neuer Eintrag", "New entry");
    public static final String ACHSE_LEISTUNG = Sprache.t("Leistung", "Performance");
    public static final String ACHSE_DATUM = Sprache.t("Datum", "Date");
    /** Runde 15c: Reiter-Text der Ziele-Seite (der Bereich heißt weiter „Ziele“). */
    public static final String REITER_GOALS = "Goals";
    public static final String REITER_JAHR = Sprache.t("Dein Jahr", "Your year");

    /** Name der Leistung 1 bis 5. */
    public static String stimmung(int wert) {
        return switch (wert) {
            case 1 -> Sprache.t("Unzureichend", "Insufficient");
            case 2 -> Sprache.t("Schwach", "Weak");
            case 3 -> Sprache.t("Solide", "Solid");
            case 4 -> Sprache.t("Stark", "Strong");
            default -> Sprache.t("Sehr stark", "Very strong");
        };
    }

    public static String punktTooltip(LocalDate tag, int stimmung) {
        return tagKurz(tag.getDayOfWeek()) + ", " + DATUM.format(tag) + ": " + stimmung(stimmung);
    }

    public static String datum(LocalDate tag) {
        return tagKurz(tag.getDayOfWeek()) + ", " + DATUM.format(tag);
    }

    public static String reflexionLoeschen(LocalDate tag) {
        return Sprache.englisch() ? "Delete the entry from " + DATUM.format(tag) + "?" : "Den Eintrag vom " + DATUM.format(tag) + " löschen?";
    }
}
