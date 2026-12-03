package de.studienplaner.service;

import de.studienplaner.model.ZielArt;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Set;

/** Runde 15: alle Texte des Bereichs Ziele und Gewohnheiten. Texte mit Zahlen sind Methoden. */
public final class ZieleText {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    public static final String TITEL = "Ziele und Gewohnheiten";
    public static final String BEREICH = "Habits, Ziele mit klarem Fortschritt und Tagesreflexion.";
    public static final String KACHEL_ZEILE = "Habits, Ziele, Reflexion";
    public static final String REITER_GEWOHNHEITEN = "Habits";
    public static final String REITER_ZIELE = "Ziele";
    public static final String REITER_REFLEXION = "Tagesreflexion";
    public static final String NICHT_GEFUNDEN = "Diesen Eintrag gibt es nicht mehr.";
    public static final String HINZUFUEGEN = "Hinzufügen";
    public static final String SPEICHERN = "Speichern";
    public static final String ABBRECHEN = "Abbrechen";
    public static final String BEARBEITEN = "Bearbeiten";
    public static final String NAME = "Name";
    public static final String WOCHENTAGE = "Wochentage";
    public static final String NEUE_GEWOHNHEIT = "Neuer Habit";
    public static final String GEWOHNHEIT_LOESCHEN_KNOPF = "Habit löschen";
    public static final String GEWOHNHEIT_GESPEICHERT = "Habit gespeichert.";
    public static final String MODUL_KEINS = "Kein Modul";

    private ZieleText() {
    }

    public static String zuLang(int max) {
        return "Der Text ist zu lang (höchstens " + max + " Zeichen).";
    }

    // ---------- Gewohnheiten

    public static final String NAME_PROMPT = "Neuer Habit, etwa 20 Minuten lesen";
    public static final String NAME_FEHLT = "Gib dem Habit einen Namen.";
    public static final String TAGE_FEHLEN = "Wähle mindestens einen Wochentag.";
    public static final String PRO_WOCHE_UNGUELTIG = "Wähle 1 bis 7 Mal pro Woche.";
    public static final String WIEDERHOLUNG = "Wiederholung";
    public static final String ART_TAEGLICH = "Täglich";
    public static final String ART_TAGE = "Bestimmte Tage";
    public static final String ART_WOCHE = "X-mal pro Woche";
    public static final String MAL_PRO_WOCHE = "-mal pro Woche";
    public static final String ZUKUNFT = "Abhaken geht nur bis heute.";
    public static final String GEWOHNHEIT_LEER = "Noch kein Habit. Leg rechts den ersten an.";
    public static final String TAEGLICH = "täglich";
    public static final String HAKEN_AN = "Heute erledigt. Klick nimmt den Haken weg.";
    public static final String HAKEN_AUS = "Heute abhaken";
    public static final String HEUTE_FREI = "Heute frei";
    public static final String HEATMAP = "Letzte 12 Wochen";
    public static final String HEUTE = "Heute";
    public static final String WENIGER = "weniger";
    public static final String MEHR = "mehr";
    public static final String GEWOHNHEIT_HINWEIS = "Kreis anklicken hakt für heute ab; Doppelklick bearbeitet.";
    public static final String TAGE_ERKLAERUNG = "An diesen Tagen ist der Habit fällig. Freie Tage unterbrechen die Serie nicht.";
    public static final String WOCHE_ERKLAERUNG = "Die Tage sind frei wählbar. Die Serie zählt Wochen (Montag bis Sonntag), die ab dieser Zahl an Haken geschafft sind.";
    public static final String TAEGLICH_ERKLAERUNG = "Jeden Tag fällig. Ein Tag ohne Haken beendet die Serie.";

    /** Kurzname des Wochentags („Mo“). */
    public static String tagKurz(DayOfWeek tag) {
        return tag.getDisplayName(TextStyle.SHORT, Locale.GERMAN).replace(".", "");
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
        return proWoche == null ? wochentage(tage) : proWoche + "-mal pro Woche";
    }

    /** „2 von 3 diese Woche“. */
    public static String wocheStand(int erledigt, int soll) {
        return erledigt + " von " + soll + " diese Woche";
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
        return "Erledigt am " + tagKurz(tag.getDayOfWeek()) + ", " + DATUM.format(tag);
    }

    public static final String TAG_FREI = "frei";
    public static final String TAG_KEINE_HABITS = "Noch kein Habit.";
    public static String serieTooltip(int serie, int rekord) {
        return serieTooltip(serie, rekord, false);
    }

    public static String serieTooltip(int serie, int rekord, boolean wochen) {
        return "Serie: " + serie + einheit(serie, wochen) + " in Folge. Rekord: " + rekord + einheit(rekord, wochen) + ".";
    }

    private static String einheit(int n, boolean wochen) {
        return wochen ? (n == 1 ? " Woche" : " Wochen") : (n == 1 ? " Tag" : " Tage");
    }

    public static String heuteStand(int erledigt, int faellig) {
        return faellig == 0 ? "Heute ist nichts fällig." : erledigt + " von " + faellig + " erledigt";
    }

    /** Tooltip eines Felds der Heatmap: „Mo, 03.11.2026: 2 von 3 erledigt“. */
    public static String feldTooltip(LocalDate tag, int erledigt, int faellig) {
        return tagKurz(tag.getDayOfWeek()) + ", " + DATUM.format(tag) + ": "
                + (faellig == 0 && erledigt == 0 ? "nichts fällig" : erledigt + " von " + Math.max(faellig, erledigt) + " erledigt");
    }

    public static String gewohnheitLoeschen(String name) {
        return "Habit " + RueckfrageText.nameLoeschen(name);
    }

    // ---------- Ziele

    public static final String NEUES_ZIEL = "Neues Ziel";
    public static final String ZIEL_TITEL = "Titel";
    public static final String ZIEL_TITEL_PROMPT = "Titel, etwa Statistik bestehen";
    public static final String TITEL_FEHLT = "Gib dem Ziel einen Titel.";
    public static final String DATUM_FEHLT = "Wähle ein Zieldatum.";
    public static final String ZIELDATUM = "Zieldatum";
    public static final String MODUL_PROMPT = "Modul (optional)";
    public static final String MODUL_ERKLAERUNG = "Mit Modul: Ist es bestanden, gilt das Ziel als erreicht.";
    public static final String ERREICHT = "Ziel erreicht";
    public static final String TEILSCHRITTE = "Teilschritte";
    public static final String SCHRITT_PROMPT = "Neuer Teilschritt, Enter fügt ihn hinzu";
    public static final String SCHRITT_LEER = "Gib dem Teilschritt einen Text.";
    public static final String ZIEL_LEER = "Noch kein Ziel. Leg rechts das erste an.";
    public static final String ZIEL_GESPEICHERT = "Ziel gespeichert.";
    public static final String ZIEL_LOESCHEN = "Ziel löschen";
    public static final String SCHRITT_ENTFERNEN = "Teilschritt entfernen";
    public static final String SPARZIEL_PROMPT = "Sparziel (optional)";
    public static final String SPARZIEL_ERKLAERUNG = "Mit Sparziel kommt der Fortschritt aus dem Sparziel. Ein Ziel hat Modul oder Sparziel, nicht beides.";
    public static final String SPARZIEL_FORTSCHRITT = "Fortschritt aus dem Sparziel";
    public static final String NUR_EINES = "Ein Ziel kann Modul oder Sparziel haben, nicht beides.";
    public static final String MODUL_BESTANDEN = "Modul bestanden";

    public static final String ART = "Art des Ziels";
    public static final String ART_TEILSCHRITTE = "Teilschritte";
    public static final String ART_ZAEHLER = "Zähler";
    public static final String ART_MANUELL = "Manuell";
    public static final String ART_MODUL = "Modul";
    public static final String ART_SPARZIEL = "Sparziel";
    public static final String IST = "Stand";
    public static final String SOLL = "Ziel";
    public static final String PLUS_EINS = "+1";
    public static final String PLUS_EINS_TIPP = "Zähler um 1 erhöhen";
    public static final String MANUELL_PROZENT = "Fortschritt";
    public static final String ZAEHLER_FEHLT = "Gib beim Zähler eine Zielzahl über 0 an.";
    public static final String MODUL_FEHLT = "Wähle ein Modul.";
    public static final String SPARZIEL_FEHLT = "Wähle ein Sparziel.";
    public static final String ART_ERKLAERUNG = "Teilschritte: erledigt ÷ alle. Zähler: Stand ÷ Ziel. Manuell: du stellst den Wert ein. "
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
        return ist + " von " + soll;
    }

    /** Die Zeile „So rechnet sich das: …“ unter jedem Ziel: Quelle und Formel. */
    public static String rechnung(ZielArt art, boolean erreicht, ZieleRechnung.Stand s, String modulName) {
        String teilschritte = s.schritte() == 0 ? "ohne Teilschritte 0 %" : s.erledigt() + " von " + s.schritte() + " Teilschritten erledigt";
        String modul = modulName == null ? "Das Modul" : "Modul " + modulName;
        String text = switch (art) {
            case TEILSCHRITTE -> teilschritte;
            case ZAEHLER -> zaehler(s.ist(), s.soll()) + " (Stand ÷ Ziel)";
            case MANUELL -> "von dir auf " + s.manuell() + " % gesetzt";
            case MODUL -> s.modulBestanden() ? modul + " ist bestanden"
                    : s.lernGeplant() != null && s.lernGeplant() > 0
                    ? modul + ": " + Math.max(0, s.lernErledigt() == null ? 0 : s.lernErledigt()) + " von " + s.lernGeplant() + " Lerneinheiten im Lernplan erledigt"
                    : modul + " steht in keinem aktiven Lernplan, es zählen die Teilschritte: " + teilschritte;
            case SPARZIEL -> s.sparAnteil() != null ? "Anteil des Sparziels: " + (int) Math.floor(s.sparAnteil() * 100) + " % gespart"
                    : "Das Sparziel hat noch keinen Stand, es zählen die Teilschritte: " + teilschritte;
        };
        return "So rechnet sich das: " + (erreicht ? "von dir als erreicht gesetzt, 100 %" : text) + ".";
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
        String rest = tage == 0 ? "heute" : tage > 0 ? "noch " + tage + (tage == 1 ? " Tag" : " Tage")
                : "seit " + -tage + (tage == -1 ? " Tag" : " Tagen") + " vorbei";
        return "bis " + DATUM.format(zieldatum) + " · " + rest;
    }

    public static String schritte(int erledigt, int alle) {
        return alle == 0 ? "ohne Teilschritte" : erledigt + " von " + alle + (alle == 1 ? " Teilschritt" : " Teilschritten");
    }

    public static String zielLoeschen(String titel) {
        return "Ziel " + RueckfrageText.nameLoeschen(titel);
    }

    // ---------- Tagesreflexion

    public static final String TAG = "Tag";
    public static final String STIMMUNG = "Leistung heute (1–5)";
    public static final String GUT = "Was lief gut?";
    public static final String SCHWACH = "Was war objektiv schwach?";
    public static final String MORGEN = "Konkrete Maßnahme für morgen";
    public static final String STIMMUNG_FEHLT = "Wähle die Leistung von 1 bis 5.";
    public static final String TAG_FEHLT = "Wähle einen Tag.";
    public static final String DOPPELT = "Für diesen Tag gibt es schon einen Eintrag. Wähle ihn rechts in der Liste.";
    public static final String VERLAUF = "Leistung der letzten 30 Tage";
    public static final String FRUEHER = "Frühere Einträge";
    public static final String REFLEXION_LEER = "Noch kein Eintrag.";
    public static final String VERLAUF_LEER = "Noch keine Leistung in den letzten 30 Tagen.";
    public static final String REFLEXION_GESPEICHERT = "Eintrag gespeichert.";
    public static final String REFLEXION_LOESCHEN = "Eintrag löschen";
    public static final String REFLEXION_ZUKUNFT = "Ein Eintrag geht nur bis heute.";
    public static final String NUR_LOKAL = "Deine Einträge bleiben nur auf diesem Rechner.";
    public static final String NEUER_EINTRAG = "Neuer Eintrag";
    public static final String ACHSE_LEISTUNG = "Leistung";
    public static final String ACHSE_DATUM = "Datum";
    /** Runde 15c: Reiter-Text der Ziele-Seite (der Bereich heißt weiter „Ziele“). */
    public static final String REITER_GOALS = "Goals";
    public static final String REITER_JAHR = "Dein Jahr";

    /** Name der Leistung 1 bis 5. */
    public static String stimmung(int wert) {
        return switch (wert) {
            case 1 -> "Unzureichend";
            case 2 -> "Schwach";
            case 3 -> "Solide";
            case 4 -> "Stark";
            default -> "Sehr stark";
        };
    }

    public static String punktTooltip(LocalDate tag, int stimmung) {
        return tagKurz(tag.getDayOfWeek()) + ", " + DATUM.format(tag) + ": " + stimmung(stimmung);
    }

    public static String datum(LocalDate tag) {
        return tagKurz(tag.getDayOfWeek()) + ", " + DATUM.format(tag);
    }

    public static String reflexionLoeschen(LocalDate tag) {
        return "Den Eintrag vom " + DATUM.format(tag) + " löschen?";
    }
}
