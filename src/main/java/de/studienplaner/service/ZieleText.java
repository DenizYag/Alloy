package de.studienplaner.service;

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
    public static final String BEREICH = "Gewohnheiten, Ziele mit Teilschritten und Tagesreflexion.";
    public static final String KACHEL_ZEILE = "Gewohnheiten, Ziele, Reflexion";
    public static final String REITER_GEWOHNHEITEN = "Gewohnheiten";
    public static final String REITER_ZIELE = "Ziele";
    public static final String REITER_REFLEXION = "Tagesreflexion";
    public static final String NICHT_GEFUNDEN = "Diesen Eintrag gibt es nicht mehr.";
    public static final String HINZUFUEGEN = "Hinzufügen";
    public static final String SPEICHERN = "Speichern";
    public static final String ABBRECHEN = "Abbrechen";
    public static final String BEARBEITEN = "Bearbeiten";
    public static final String NAME = "Name";
    public static final String WOCHENTAGE = "Wochentage";
    public static final String NEUE_GEWOHNHEIT = "Neue Gewohnheit";
    public static final String GEWOHNHEIT_LOESCHEN_KNOPF = "Gewohnheit löschen";
    public static final String GEWOHNHEIT_GESPEICHERT = "Gewohnheit gespeichert.";
    public static final String MODUL_KEINS = "Kein Modul";

    private ZieleText() {
    }

    public static String zuLang(int max) {
        return "Der Text ist zu lang (höchstens " + max + " Zeichen).";
    }

    // ---------- Gewohnheiten

    public static final String NAME_PROMPT = "Neue Gewohnheit, etwa 20 Minuten lesen";
    public static final String NAME_FEHLT = "Gib der Gewohnheit einen Namen.";
    public static final String TAGE_FEHLEN = "Wähle mindestens einen Wochentag.";
    public static final String ZUKUNFT = "Abhaken geht nur bis heute.";
    public static final String GEWOHNHEIT_LEER = "Noch keine Gewohnheit. Leg oben die erste an.";
    public static final String TAEGLICH = "täglich";
    public static final String HAKEN_AN = "Heute erledigt. Klick nimmt den Haken weg.";
    public static final String HAKEN_AUS = "Heute abhaken";
    public static final String HEUTE_FREI = "Heute frei";
    public static final String HEATMAP = "Letzte 12 Wochen";
    public static final String HEUTE = "Heute";
    public static final String WENIGER = "weniger";
    public static final String MEHR = "mehr";
    public static final String GEWOHNHEIT_HINWEIS = "Kreis anklicken hakt für heute ab; Doppelklick bearbeitet.";
    public static final String TAGE_ERKLAERUNG = "An diesen Tagen ist die Gewohnheit fällig. Freie Tage unterbrechen die Serie nicht.";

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

    public static String serie(int tage) {
        return "🔥 " + tage + (tage == 1 ? " Tag" : " Tage");
    }

    public static String serieTooltip(int serie, int rekord) {
        return "Serie: " + serie + (serie == 1 ? " Tag" : " Tage") + " in Folge. Rekord: " + rekord + (rekord == 1 ? " Tag." : " Tage.");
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
        return "Gewohnheit " + RueckfrageText.nameLoeschen(name);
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
    public static final String STIMMUNG = "Wie war dein Tag?";
    public static final String GUT = "Was lief gut?";
    public static final String MORGEN = "Was mache ich morgen?";
    public static final String STIMMUNG_FEHLT = "Wähle deine Stimmung.";
    public static final String TAG_FEHLT = "Wähle einen Tag.";
    public static final String DOPPELT = "Für diesen Tag gibt es schon einen Eintrag. Wähle ihn rechts in der Liste.";
    public static final String VERLAUF = "Stimmung der letzten 30 Tage";
    public static final String FRUEHER = "Frühere Einträge";
    public static final String REFLEXION_LEER = "Noch kein Eintrag.";
    public static final String VERLAUF_LEER = "Noch keine Stimmung in den letzten 30 Tagen.";
    public static final String REFLEXION_GESPEICHERT = "Eintrag gespeichert.";
    public static final String REFLEXION_LOESCHEN = "Eintrag löschen";
    public static final String REFLEXION_ZUKUNFT = "Ein Eintrag geht nur bis heute.";
    public static final String NUR_LOKAL = "Deine Einträge bleiben nur auf diesem Rechner.";
    public static final String NEUER_EINTRAG = "Neuer Eintrag";

    /** Name der Stimmung 1 bis 5. */
    public static String stimmung(int wert) {
        return switch (wert) {
            case 1 -> "Schlecht";
            case 2 -> "Eher schlecht";
            case 3 -> "Geht so";
            case 4 -> "Gut";
            default -> "Sehr gut";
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
