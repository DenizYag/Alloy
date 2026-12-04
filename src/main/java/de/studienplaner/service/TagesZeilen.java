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
 * "Heute" im Menü. Alle Arten kommen vor: feste Termine, Aufgaben und Fristen (START und ENDE als einzelne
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

        /** Dieselbe Zeile mit gesetztem oder gelöschtem Erledigt-Haken (für das Neuzeichnen nur dieser Zeile). */
        public TagesZeile mitErledigt(boolean erledigt) {
            KalenderTermin neu = termin.mitErledigt(erledigt);
            Teil neuerTeil = teil == null ? null : new Teil(teil.typ(), neu, teil.tag(), teil.zeit(), teil.zeitpunkt());
            return new TagesZeile(neu, neuerTeil, zeitpunkt, ganztaegig, zeit, zeitKurz);
        }

        /** Die Aufgabe oder Frist dieser Zeile ist abgehakt (erledigt). */
        public boolean abgehakt() {
            return termin.abgehakt();
        }

        /** Offen und das Ende liegt vor {@code jetzt}. */
        public boolean ueberfaellig(LocalDateTime jetzt) {
            FristDringlichkeit.Frist f = frist(jetzt);
            return f != null && f.ueberfaellig();
        }

        public KalenderArt art() {
            return termin.art();
        }

        public LocalDate tag() {
            return zeitpunkt.toLocalDate();
        }

        /** "Zeit · Modul · Ort" für "Heute" (fehlende Teile fallen weg). */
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
            return Sprache.t("Heute", "Today");
        }
        if (tag.equals(heute.plusDays(1))) {
            return Sprache.t("Morgen", "Tomorrow");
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
                    String bisText = Sprache.t("bis ", "until ") + UHRZEIT.format(t.ende());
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

    /** "Heute": alle Zeilen eines Tages, ganztägige zuerst, dann nach Uhrzeit, dann nach Titel. */
    public static List<TagesZeile> fuerTag(List<KalenderTermin> termine, LocalDate tag) {
        return fuerTag(termine, tag, tag.atStartOfDay());
    }

    /**
     * Wie oben; Einträge mit Dringlichkeit HEUTE oder MORGEN (gemessen an {@code jetzt}) stehen zuerst, dann ganztägige,
     * dann nach Uhrzeit, dann nach Titel.
     */
    public static List<TagesZeile> fuerTag(List<KalenderTermin> termine, LocalDate tag, LocalDateTime jetzt) {
        List<TagesZeile> liste = zeilen(termine, tag, tag);
        // Erledigte Aufgaben und Fristen bleiben sichtbar, stehen aber am Ende der Liste.
        // Die Reihenfolge hängt nie vom Erledigt-Status ab: Ein Klick auf den Kreis verschiebt nichts.
        liste.sort(Comparator.comparingInt((TagesZeile z) -> z.dringlichkeitsRang(jetzt))
                .thenComparing((TagesZeile z) -> !z.ganztaegig())
                .thenComparing(TagesZeile::zeitpunkt)
                .thenComparing(TagesZeile::titel, String.CASE_INSENSITIVE_ORDER));
        return liste;
    }

    /**
     * Die Heute-Ansicht in zwei Gruppen: oben die Lerneinheiten und das Lernmaterial (Übungsblätter, Folien), darunter alle übrigen Zeilen (Termine, Fristen,
     * Klausuren, Arbeit). Jede Zeile steht in genau einer Gruppe, die Reihenfolge innerhalb bleibt wie übergeben.
     */
    public record Gruppen(List<TagesZeile> lernen, List<TagesZeile> termine) {
    }

    public static Gruppen gruppen(List<TagesZeile> zeilen) {
        List<TagesZeile> lernen = new ArrayList<>();
        List<TagesZeile> termine = new ArrayList<>();
        for (TagesZeile z : zeilen) {
            (z.art() == KalenderArt.LERNEINHEIT || z.art() == KalenderArt.UEBUNGSBLATT || z.art() == KalenderArt.FOLIEN ? lernen : termine).add(z);
        }
        return new Gruppen(lernen, termine);
    }

    /** "Heute: x von y": y Lernzeilen mit Erledigt-Haken, x davon abgehakt. */
    public record Lernzaehlung(int geplant, int erledigt) {
    }

    /**
     * Die Zählung für "Heute: x von y" und die Box "Lernfortschritt": Lerneinheit, Übungsblatt und Folien (auch Skript und Sonstiges) sind Lernen und zählen. Gezählt wird, was
     * sich abhaken lässt; der START eines Übungsblatts ("ab 10:00", Klemmbrett ohne Haken) zählt nicht, der Haken sitzt an seinem ENDE (der Abgabe).
     * Termine, Fristen, Klausuren und Arbeit zählen nie.
     */
    public static Lernzaehlung lernzaehlung(List<TagesZeile> zeilen) {
        int geplant = 0;
        int erledigt = 0;
        for (TagesZeile z : gruppen(zeilen).lernen()) {
            if (!z.termin().hatErledigtHaken() || z.teil() != null && z.teil().typ() == AufgabenTeile.Typ.START) {
                continue;
            }
            geplant++;
            erledigt += z.abgehakt() ? 1 : 0;
        }
        return new Lernzaehlung(geplant, erledigt);
    }

    /**
     * Die überfälligen, noch offenen Lerneinheiten und Übungsblätter (Frist vorbei, nicht abgehakt) der letzten {@value #UEBERFAELLIG_RUECKBLICK_TAGE} Tage für die
     * Karte "Heute", die älteste zuerst. Andere Aufgaben erscheinen weiterhin nur im Kalender.
     */
    public static List<TagesZeile> ueberfaellige(List<KalenderTermin> termine, LocalDateTime jetzt) {
        LocalDate von = jetzt.toLocalDate().minusDays(UEBERFAELLIG_RUECKBLICK_TAGE);
        return zeilen(termine, von, jetzt.toLocalDate()).stream()
                .filter(z -> z.termin().art() == de.studienplaner.model.KalenderArt.UEBUNGSBLATT ? z.ueberfaellig(jetzt)
                        : z.termin().art() == de.studienplaner.model.KalenderArt.LERNEINHEIT && !z.termin().aufgabeErledigt() && z.termin().ende() != null
                        && z.termin().start().toLocalDate().isBefore(jetzt.toLocalDate()))
                .sorted(Comparator.comparing((TagesZeile z) -> z.termin().ende()).thenComparing(TagesZeile::titel, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** So viele Tage zurück sucht "Anstehend" nach überfälligen, noch offenen Aufgaben und Fristen. */
    public static final int UEBERFAELLIG_RUECKBLICK_TAGE = 30;

    /**
     * "Anstehend": ganz oben die überfälligen (offenen) Aufgaben und Fristen der letzten
     * {@value #UEBERFAELLIG_RUECKBLICK_TAGE} Tage, nach ihrer Frist sortiert (die älteste zuerst); danach alle Zeilen
     * ab {@code ab} (heute ab der aktuellen Uhrzeit; ganztägige Einträge von heute zählen mit), höchstens
     * {@code tage} Tage voraus, nach Datum und Uhrzeit sortiert. Insgesamt höchstens {@code limit} Einträge. Erledigte
     * Aufgaben und Fristen fehlen in dieser Liste ganz.
     */
    public static List<TagesZeile> anstehend(List<KalenderTermin> termine, LocalDateTime ab, int tage, int limit) {
        LocalDate von = ab.toLocalDate();
        LocalDate bis = von.plusDays(tage);
        List<TagesZeile> ueberfaellig = new ArrayList<>();
        List<TagesZeile> liste = new ArrayList<>();
        for (TagesZeile z : zeilen(termine, von.minusDays(UEBERFAELLIG_RUECKBLICK_TAGE), bis)) {
            // Erledigte bleiben an ihrer Stelle (gedämpft, durchgestrichen); sie fallen weg, sobald sie nicht mehr
            // anstehen (Frist vorbei). Erledigte sind nie überfällig.
            if (z.ueberfaellig(ab)) {
                ueberfaellig.add(z);
                continue;
            }
            boolean kommt = z.ganztaegig() ? !z.tag().isBefore(von) : !z.zeitpunkt().isBefore(ab);
            if (kommt && !z.tag().isAfter(bis)) {
                liste.add(z);
            }
        }
        ueberfaellig.sort(Comparator.comparing((TagesZeile z) -> z.termin().ende())
                .thenComparing(TagesZeile::titel, String.CASE_INSENSITIVE_ORDER));
        // Nach Tag; innerhalb eines Tages zuerst die Fristen von heute und morgen, dann nach Uhrzeit.
        liste.sort(Comparator.comparing(TagesZeile::tag)
                .thenComparingInt((TagesZeile z) -> z.dringlichkeitsRang(ab))
                .thenComparing(TagesZeile::zeitpunkt)
                .thenComparing(TagesZeile::titel, String.CASE_INSENSITIVE_ORDER));
        List<TagesZeile> alle = new ArrayList<>(ueberfaellig);
        alle.addAll(liste);
        return alle.size() > limit ? new ArrayList<>(alle.subList(0, limit)) : alle;
    }
}
