package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.model.Versuchsergebnis;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Reine Textbausteine für Balken, Blöcke, Tagesliste und Tooltips im Kalender (ohne JavaFX, gut testbar). */
public final class KalenderText {

    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter TAG_MONAT = DateTimeFormatter.ofPattern("dd.MM.");

    /** Tooltip der Warnung an einer ganztägigen Klausur. */
    public static final String KEINE_UHRZEIT_KALENDER =
            "Keine Uhrzeit eingetragen. Klausuren dauern nicht den ganzen Tag.";

    private KalenderText() {
    }

    /** Das Suchfeld oben im Kalender. */
    public static final String SUCHE_PLATZHALTER = "Suchen";
    public static final String SUCHE_TIPP = "Sucht in Titel, Modul, Ort und Art aller Einträge. Esc leert das Feld.";
    public static final String SUCHE_LEEREN_TIPP = "Suche leeren";
    public static final String SUCHE_KEIN_TREFFER = "Keine Einträge gefunden.";

    /** Der Hinweis, wenn es mehr als die erlaubten Treffer gibt. */
    public static String sucheGekuerzt(int hoechstens) {
        return "Es werden nur die ersten " + hoechstens + " Treffer gezeigt. Suche genauer, um weniger zu finden.";
    }

    /** Die Überschrift eines Tages in der Trefferliste: "Fr 16.10.2026". */
    public static String sucheTag(java.time.LocalDate tag) {
        return kurz(tag.getDayOfWeek()) + " " + tag.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }

    /** "Mo", "Di", ... */
    public static String kurz(DayOfWeek tag) {
        return switch (tag) {
            case MONDAY -> "Mo";
            case TUESDAY -> "Di";
            case WEDNESDAY -> "Mi";
            case THURSDAY -> "Do";
            case FRIDAY -> "Fr";
            case SATURDAY -> "Sa";
            case SUNDAY -> "So";
        };
    }

    private static String uhr(LocalDateTime zeit) {
        return UHRZEIT.format(zeit);
    }

    /** Text eines Balkens in Monatsansicht und Aufgabenband: nur der Titel (Zeiten stehen im Tooltip). */
    public static String balkenText(KalenderTermin t) {
        return t.titel();
    }

    /** Zeit eines Blocks im Zeitraster: "15:00–17:00". */
    public static String blockZeit(KalenderTermin t) {
        return uhr(t.start()) + "–" + uhr(t.ende());
    }

    /** Zweizeiliger Text eines Aufgaben-Teils: Titel oben, Zeit darunter (nie nebeneinander). */
    public static String teilText(String titel, String zeit) {
        return titel + "\n" + zeit;
    }

    /**
     * Beide Zeitpunkte einer Aufgabe oder Frist, z. B. "Verfügbar ab Mo 12.10. 08:00 · Frist So 18.10. 23:59",
     * "Verfügbar ab Mo 12.10. 11:30" (Folien) oder "Frist Mo 12.10. 23:59" (einmalige Frist).
     */
    public static String zeitpunkte(KalenderTermin t) {
        if (t.typ() == KalenderTyp.EINMALIGE_FRIST && t.start().equals(t.ende())) {
            return "Frist " + zeitpunkt(t.ende());
        }
        String start = "Verfügbar ab " + zeitpunkt(t.start());
        return t.ende() == null ? start : start + " · Frist " + zeitpunkt(t.ende());
    }

    private static String zeitpunkt(LocalDateTime zeit) {
        return kurz(zeit.getDayOfWeek()) + " " + TAG_MONAT.format(zeit) + " " + uhr(zeit);
    }

    /**
     * Zeit in der Tagesliste: "15:00–17:00", "ab 08:00", "bis 23:59" oder bei mehrtägigen Terminen
     * "ab Mo 08:00 bis So 23:59".
     */
    public static String tagesZeit(KalenderTermin t) {
        if (t.ganztaegig()) {
            return "ganztägig";
        }
        if (t.ende() == null) {
            return "ab " + uhr(t.start());
        }
        // Einmalige Frist ohne "Verfügbar ab": nur der Frist-Zeitpunkt.
        if (t.typ() == KalenderTyp.EINMALIGE_FRIST && t.start().equals(t.ende())) {
            return "bis " + uhr(t.ende());
        }
        return t.start().toLocalDate().equals(t.ende().toLocalDate())
                ? uhr(t.start()) + "–" + uhr(t.ende())
                : "ab " + kurz(t.start().getDayOfWeek()) + " " + uhr(t.start()) + " bis "
                + kurz(t.ende().getDayOfWeek()) + " " + uhr(t.ende());
    }

    /** "Art · Modul · Ort": nur vorhandene Teile, die Art steht immer. */
    public static String infoZeile(KalenderArt art, String modulName, String ort) {
        List<String> teile = new ArrayList<>();
        teile.add(art.getAnzeigename());
        if (modulName != null && !modulName.isBlank()) {
            teile.add(modulName);
        }
        if (ort != null && !ort.isBlank()) {
            teile.add(ort);
        }
        return String.join(" · ", teile);
    }

    /**
     * Tooltip eines Balkens, Blocks oder Teils: Titel, "Art · Modul · Ort", bei Aufgaben und Fristen beide
     * Zeitpunkte, dazu der Zeitplan (falls bekannt).
     */
    public static String tooltip(KalenderTermin t, String zeitplanText) {
        if (t.istKlausur()) {
            return klausurTooltip(t);
        }
        String text = t.titel() + "\n" + infoZeile(t.art(), t.modulName(), t.ort());
        if (t.typ() != KalenderTyp.FESTER_TERMIN) {
            text += "\n" + zeitpunkte(t);
        }
        // Arbeit: "Job: Kellner · Fertig"; abgehakte Aufgaben: "Erledigt".
        if (t.arbeit() != null) {
            text += "\n" + t.arbeit().tooltipZeile();
        }
        if (t.abgehakt()) {
            text += "\nErledigt";
        }
        // Importierte Termine nennen ihre Quelle (Lehrveranstaltung = Stine, Moodle-Frist = Moodle).
        if (t.art() != null && t.art().istImportArt()) {
            text += "\n" + IcsText.quelleImTooltip(t.art() == KalenderArt.MOODLE_FRIST ? "Moodle" : "Stine");
        }
        // Ein verschobenes Vorkommen sagt, wo es ursprünglich stand.
        if (t.verschoben()) {
            text += "\n" + t.verschobenText();
        }
        return zeitplanText == null ? text : text + "\n" + zeitplanText;
    }

    /** Tooltip einer Klausur: Modul, Termin, Versuch, Datum, Uhrzeit, Ort und Ergebnis (falls vorhanden). */
    public static String klausurTooltip(KalenderTermin t) {
        KalenderTermin.KlausurInfo k = t.klausur();
        List<String> zeilen = new ArrayList<>();
        zeilen.add(t.modulName());
        zeilen.add("Klausur · " + k.terminText() + " · Versuch " + k.versuchNr() + " von " + k.maxVersuche());
        zeilen.add("Datum: " + kurz(t.start().getDayOfWeek()) + " "
                + DateTimeFormatter.ofPattern("dd.MM.yyyy").format(t.start()));
        zeilen.add("Uhrzeit: " + (k.ganztaegig() ? "–" : t.zeitText()));
        zeilen.add("Ort: " + (t.ort() == null || t.ort().isBlank() ? "–" : t.ort()));
        if (k.ergebnis() != Versuchsergebnis.GEPLANT) {
            zeilen.add("Ergebnis: " + k.ergebnis().getAnzeigename());
        } else if (k.ganztaegig()) {
            zeilen.add("⚠ " + KEINE_UHRZEIT_KALENDER);
        }
        return String.join("\n", zeilen);
    }
}
