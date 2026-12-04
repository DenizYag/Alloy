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
            Sprache.t("Keine Uhrzeit eingetragen. Klausuren dauern nicht den ganzen Tag.",
                    "No time entered. Exams don't last all day.");

    private KalenderText() {
    }

    /** Das Suchfeld oben im Kalender. */
    public static final String SUCHE_PLATZHALTER = Sprache.t("Suchen", "Search");
    public static final String SUCHE_TIPP = Sprache.t("Sucht in Titel, Modul, Ort und Art aller Einträge. Esc leert das Feld.",
            "Searches title, module, place and type of all entries. Esc clears the field.");
    public static final String SUCHE_LEEREN_TIPP = Sprache.t("Suche leeren", "Clear search");
    public static final String SUCHE_KEIN_TREFFER = Sprache.t("Keine Einträge gefunden.", "No entries found.");

    /** Der Hinweis, wenn es mehr als die erlaubten Treffer gibt. */
    public static String sucheGekuerzt(int hoechstens) {
        return Sprache.englisch()
                ? "Only the first " + hoechstens + " results are shown. Search more precisely to narrow them down."
                : "Es werden nur die ersten " + hoechstens + " Treffer gezeigt. Suche genauer, um weniger zu finden.";
    }

    /** Die Überschrift eines Tages in der Trefferliste: "Fr 16.10.2026". */
    public static String sucheTag(java.time.LocalDate tag) {
        return kurz(tag.getDayOfWeek()) + " " + tag.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }

    /** "Mo", "Di", ... */
    public static String kurz(DayOfWeek tag) {
        return switch (tag) {
            case MONDAY -> Sprache.t("Mo", "Mon");
            case TUESDAY -> Sprache.t("Di", "Tue");
            case WEDNESDAY -> Sprache.t("Mi", "Wed");
            case THURSDAY -> Sprache.t("Do", "Thu");
            case FRIDAY -> Sprache.t("Fr", "Fri");
            case SATURDAY -> Sprache.t("Sa", "Sat");
            case SUNDAY -> Sprache.t("So", "Sun");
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
            return Sprache.t("Frist ", "Deadline ") + zeitpunkt(t.ende());
        }
        String start = Sprache.t("Verfügbar ab ", "Available from ") + zeitpunkt(t.start());
        return t.ende() == null ? start : start + Sprache.t(" · Frist ", " · Deadline ") + zeitpunkt(t.ende());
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
            return Sprache.t("ganztägig", "all day");
        }
        if (t.ende() == null) {
            return Sprache.t("ab ", "from ") + uhr(t.start());
        }
        // Einmalige Frist ohne "Verfügbar ab": nur der Frist-Zeitpunkt.
        if (t.typ() == KalenderTyp.EINMALIGE_FRIST && t.start().equals(t.ende())) {
            return Sprache.t("bis ", "until ") + uhr(t.ende());
        }
        return t.start().toLocalDate().equals(t.ende().toLocalDate())
                ? uhr(t.start()) + "–" + uhr(t.ende())
                : Sprache.t("ab ", "from ") + kurz(t.start().getDayOfWeek()) + " " + uhr(t.start()) + Sprache.t(" bis ", " until ")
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
            text += "\n" + Sprache.t("Erledigt", "Done");
        }
        // Importierte Termine nennen ihre Quelle (Lehrveranstaltung = Stine, Moodle-Frist = Moodle).
        if (t.art() != null && t.art().istImportArt()) {
            text += "\n" + IcsText.quelleImTooltip(t.art() == KalenderArt.MOODLE_FRIST ? "Moodle" : "Stine"); // Quellennamen sind Eigennamen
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
        zeilen.add(Sprache.englisch()
                ? "Exam · " + k.terminText() + " · Attempt " + k.versuchNr() + " of " + k.maxVersuche()
                : "Klausur · " + k.terminText() + " · Versuch " + k.versuchNr() + " von " + k.maxVersuche());
        zeilen.add(Sprache.t("Datum: ", "Date: ") + kurz(t.start().getDayOfWeek()) + " "
                + DateTimeFormatter.ofPattern("dd.MM.yyyy").format(t.start()));
        zeilen.add(Sprache.t("Uhrzeit: ", "Time: ") + (k.ganztaegig() ? "–" : t.zeitText()));
        zeilen.add(Sprache.t("Ort: ", "Place: ") + (t.ort() == null || t.ort().isBlank() ? "–" : t.ort()));
        if (k.ergebnis() != Versuchsergebnis.GEPLANT) {
            zeilen.add(Sprache.t("Ergebnis: ", "Result: ") + k.ergebnis().getAnzeigename());
        } else if (k.ganztaegig()) {
            zeilen.add("⚠ " + KEINE_UHRZEIT_KALENDER);
        }
        return String.join("\n", zeilen);
    }
}
