package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.service.AufgabenTeile.Teil;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Reine Logik (ohne JavaFX) für Listen von Kalendereinträgen nach Tag und Uhrzeit: "Anstehend" im Kalender und
 * "Mein Tag" im Menü. Alle Arten kommen vor: feste Termine, Aufgaben und Fristen (START und ENDE als einzelne
 * Einträge) und Klausuren (aus den Versuchen, wie im Kalender). Es gibt keine neue Datenquelle.
 */
public final class TagesZeilen {

    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter TAG_MONAT = DateTimeFormatter.ofPattern("dd.MM.");

    /**
     * Eine Zeile der Liste.
     *
     * @param zeitpunkt  wann der Eintrag steht (ganztägige: 00:00 ihres Tages)
     * @param ganztaegig ohne Uhrzeit
     * @param zeit       volle Zeitangabe: "12:30–14:30", "ab 08:00", "bis 23:59" oder "ganztägig"
     * @param zeitKurz   kurze Angabe für "Anstehend": "12:30" (fester Termin) bzw. wie zeit
     * @param teil       das Puzzle-Teil bei Aufgaben und Fristen, sonst null
     */
    public record TagesZeile(KalenderTermin termin, Teil teil, LocalDateTime zeitpunkt, boolean ganztaegig,
                             String zeit, String zeitKurz) {

        public String titel() {
            return termin.titel();
        }

        /**
         * Die Dringlichkeit dieser Zeile (nur Fristen und geplante Klausuren; bei Aufgaben nie der Start); null =
         * keine.
         */
        public FristDringlichkeit.Frist frist(LocalDateTime jetzt) {
            if (teil != null && teil.typ() == AufgabenTeile.Typ.START) {
                return null;
            }
            return FristDringlichkeit.von(termin, jetzt);
        }

        private int dringlichkeitsRang(LocalDateTime jetzt) {
            FristDringlichkeit.Frist f = frist(jetzt);
            return f != null && f.dringend() ? 0 : 1;
        }

        public KalenderArt art() {
            return termin.art();
        }

        public LocalDate tag() {
            return zeitpunkt.toLocalDate();
        }

        /** "Zeit · Modul · Ort" für "Mein Tag" (fehlende Teile fallen weg). */
        public String detailText() {
            return verbinden(zeit, termin.modulName(), termin.ort());
        }

        /** "Fr 16.10. · 12:30 · Ort" bzw. "Heute · bis 23:59" bzw. "Morgen · ganztägig" für "Anstehend". */
        public String anstehendText(LocalDate heute) {
            return verbinden(tagText(tag(), heute), zeitKurz, termin.ort());
        }
    }

    private TagesZeilen() {
    }

    /** "Heute", "Morgen" oder "Fr 16.10.". */
    public static String tagText(LocalDate tag, LocalDate heute) {
        if (tag.equals(heute)) {
            return "Heute";
        }
        if (tag.equals(heute.plusDays(1))) {
            return "Morgen";
        }
        return KalenderText.kurz(tag.getDayOfWeek()) + " " + TAG_MONAT.format(tag);
    }

    static String verbinden(String... teile) {
        List<String> liste = new ArrayList<>();
        for (String teil : teile) {
            if (teil != null && !teil.isBlank()) {
                liste.add(teil);
            }
        }
        return String.join(" · ", liste);
    }

    /** Alle Zeilen der Termine, die zwischen von und bis (einschließlich) liegen, unsortiert. */
    public static List<TagesZeile> zeilen(List<KalenderTermin> termine, LocalDate von, LocalDate bis) {
        List<TagesZeile> ergebnis = new ArrayList<>();
        for (KalenderTermin t : termine) {
            if (t.typ() == KalenderTyp.FESTER_TERMIN) {
                LocalDate startTag = t.start().toLocalDate();
                if (startTag.isAfter(bis) || t.ende().toLocalDate().isBefore(von)) {
                    continue;
                }
                if (startTag.isBefore(von)) {
                    // Läuft schon (z. B. über Mitternacht): steht am ersten angezeigten Tag.
                    String bisText = "bis " + UHRZEIT.format(t.ende());
                    ergebnis.add(new TagesZeile(t, null, von.atStartOfDay(), false, bisText, bisText));
                } else {
                    ergebnis.add(new TagesZeile(t, null, t.start(), false, KalenderText.blockZeit(t),
                            UHRZEIT.format(t.start())));
                }
                continue;
            }
            for (Teil teil : AufgabenTeile.teile(t)) {
                if (teil.tag().isBefore(von) || teil.tag().isAfter(bis)) {
                    continue;
                }
                boolean ganztags = t.ganztaegig();
                LocalDateTime wann = ganztags ? teil.tag().atStartOfDay() : teil.zeitpunkt();
                ergebnis.add(new TagesZeile(t, teil, wann, ganztags, teil.zeit(), teil.zeit()));
            }
        }
        return ergebnis;
    }

    /** "Mein Tag": alle Zeilen eines Tages, ganztägige zuerst, dann nach Uhrzeit, dann nach Titel. */
    public static List<TagesZeile> fuerTag(List<KalenderTermin> termine, LocalDate tag) {
        return fuerTag(termine, tag, tag.atStartOfDay());
    }

    /**
     * Wie oben; Einträge mit Dringlichkeit HEUTE oder MORGEN (gemessen an {@code jetzt}) stehen zuerst, dann ganztägige,
     * dann nach Uhrzeit, dann nach Titel.
     */
    public static List<TagesZeile> fuerTag(List<KalenderTermin> termine, LocalDate tag, LocalDateTime jetzt) {
        List<TagesZeile> liste = zeilen(termine, tag, tag);
        liste.sort(Comparator.comparingInt((TagesZeile z) -> z.dringlichkeitsRang(jetzt))
                .thenComparing((TagesZeile z) -> !z.ganztaegig())
                .thenComparing(TagesZeile::zeitpunkt)
                .thenComparing(TagesZeile::titel, String.CASE_INSENSITIVE_ORDER));
        return liste;
    }

    /**
     * "Anstehend": alle Zeilen ab {@code ab} (heute ab der aktuellen Uhrzeit; ganztägige Einträge von heute zählen
     * mit), höchstens {@code tage} Tage voraus und {@code limit} Einträge, nach Datum und Uhrzeit sortiert.
     */
    public static List<TagesZeile> anstehend(List<KalenderTermin> termine, LocalDateTime ab, int tage, int limit) {
        LocalDate von = ab.toLocalDate();
        LocalDate bis = von.plusDays(tage);
        List<TagesZeile> liste = new ArrayList<>();
        for (TagesZeile z : zeilen(termine, von, bis)) {
            boolean kommt = z.ganztaegig() ? !z.tag().isBefore(von) : !z.zeitpunkt().isBefore(ab);
            if (kommt && !z.tag().isAfter(bis)) {
                liste.add(z);
            }
        }
        // Nach Tag; innerhalb eines Tages zuerst die Fristen von heute und morgen, dann nach Uhrzeit.
        liste.sort(Comparator.comparing(TagesZeile::tag)
                .thenComparingInt((TagesZeile z) -> z.dringlichkeitsRang(ab))
                .thenComparing(TagesZeile::zeitpunkt)
                .thenComparing(TagesZeile::titel, String.CASE_INSENSITIVE_ORDER));
        return liste.size() > limit ? new ArrayList<>(liste.subList(0, limit)) : liste;
    }
}
