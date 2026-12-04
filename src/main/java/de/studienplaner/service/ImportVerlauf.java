package de.studienplaner.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Die letzten Importe im Lifestyle (rein): wann, was und wie viel, je Gruppe der Übersicht. Gespeichert in der Tabelle import_protokoll
 * (LebenService); nie Dateinamen oder Inhalte, nur Art und Zahlen.
 */
public final class ImportVerlauf {

    /**
     * @param text     die Zahlen („12 neu, 3 schon vorhanden“), nur für den Tooltip
     * @param titel    was angezeigt wird: bei Kontoauszügen das Konto, sonst die Art
     * @param zeitraum erster bis letzter Tag der Daten („Okt–Nov 2026“); null, wenn unbekannt
     */
    public record Eintrag(LocalDateTime zeit, String art, String text, String titel, String zeitraum) {
        public Eintrag(LocalDateTime zeit, String art, String text) {
            this(zeit, art, text, art, null);
        }
    }

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter UHR = DateTimeFormatter.ofPattern("HH:mm");

    private ImportVerlauf() {
    }

    /**
     * Für die Übersicht: je Gruppe (z. B. „Strava“ = Laufen) die neuesten {@code jeGruppe} Importe; {@code gruppen} ordnet jede Art einer Gruppe
     * zu, unbekannte Arten fallen in „Weitere“. Die Gruppen aus {@code reihenfolge} stehen immer da (auch leer), in dieser Reihenfolge.
     */
    public static java.util.Map<String, List<Eintrag>> jeGruppe(List<Eintrag> neuesteZuerst, java.util.Map<String, String> gruppen,
                                                                 List<String> reihenfolge, int jeGruppe) {
        java.util.Map<String, List<Eintrag>> ergebnis = new java.util.LinkedHashMap<>();
        reihenfolge.forEach(g -> ergebnis.put(g, new ArrayList<>()));
        for (Eintrag e : neuesteZuerst) {
            String g = gruppen.getOrDefault(e.art(), WEITERE);
            List<Eintrag> liste = ergebnis.computeIfAbsent(g, k -> new ArrayList<>());
            if (liste.size() < jeGruppe) {
                liste.add(e);
            }
        }
        return ergebnis;
    }

    public static final String WEITERE = Sprache.t("Weitere", "More");

    /** „12 neu, 3 schon vorhanden“; ohne Neues „nichts Neues (3 schon vorhanden)“. */
    public static String zahlenText(int neu, int doppelt) {
        if (neu == 0) {
            return doppelt == 0 ? Sprache.t("nichts gefunden", "nothing found")
                    : Sprache.t("nichts Neues (" + doppelt + " schon vorhanden)", "nothing new (" + doppelt + " already there)");
        }
        return neu + Sprache.t(" neu", " new") + (doppelt > 0 ? ", " + doppelt + Sprache.t(" schon vorhanden", " already there") : "");
    }

    /** „heute, 14:05“, „gestern, 09:10“, „vor 3 Tagen“, ab 14 Tagen „am 02.10.2026“. */
    public static String wann(LocalDateTime zeit, LocalDateTime jetzt) {
        long tage = ChronoUnit.DAYS.between(zeit.toLocalDate(), jetzt.toLocalDate());
        if (tage <= 0) {
            return Sprache.t("heute, ", "today, ") + UHR.format(zeit);
        }
        if (tage == 1) {
            return Sprache.t("gestern, ", "yesterday, ") + UHR.format(zeit);
        }
        return tage < 14 ? Sprache.t("vor " + tage + " Tagen", tage + " days ago") : Sprache.t("am ", "on ") + TAG.format(zeit);
    }
}
