package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.service.AufgabenTeile.Platziert;
import de.studienplaner.service.AufgabenTeile.Teil;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reine Layout-Logik der Monatsansicht (ohne JavaFX): Monatsraster und die Zeilen der Balken (feste Termine)
 * und Chips (Teile von Aufgaben und Fristen) in einer Wochenzeile.
 */
public final class KalenderLayout {

    /** Höchstens so viele Zeilen pro Tag sind sichtbar; weitere zählen als Überlauf ("+n weitere"). */
    public static final int MAX_LANES = 3;

    private KalenderLayout() {
    }

    /**
     * Ein Balken eines festen Termins in einer Wochenzeile.
     *
     * @param spalteStart   erste Spalte (0 = Montag)
     * @param spalteEnde    letzte Spalte (6 = Sonntag), einschließlich
     * @param lane          Zeile im Stapel (0 = oben)
     * @param startetVorher der Termin beginnt vor dieser Woche ("◀")
     * @param endetNachher  der Termin endet nach dieser Woche ("▶")
     * @param termin        der Termin, aus dem der Balken entstand (für Tooltip)
     */
    public record Balken(int spalteStart, int spalteEnde, int lane, String text, KalenderArt art, Long eintragId,
                         boolean startetVorher, boolean endetNachher, KalenderTermin termin) {
    }

    /** Ein ausgeblendeter Eintrag an einem Tag (Spalte); teil ist null bei festen Terminen. */
    public record Versteckt(int spalte, KalenderTermin termin, Teil teil) {
    }

    /**
     * Die Zeilen einer Wochenzeile: sichtbare Balken, sichtbare Chips (Aufgaben-Teile, mit absoluter Zeile),
     * je Tag (Spalte 0 bis 6) die Zahl der ausgeblendeten Einträge und die ausgeblendeten Einträge selbst.
     */
    public record WochenLayout(List<Balken> balken, List<Platziert> teile, List<Integer> ueberlaufProTag,
                               List<Versteckt> versteckt) {
    }

    // ---------- Monatsraster ----------

    /** Montag der Woche des Ersten. */
    public static LocalDate rasterStart(YearMonth monat) {
        return monat.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /** Sonntag der Woche des Monatsletzten. */
    public static LocalDate rasterEnde(YearMonth monat) {
        return monat.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
    }

    /** Zahl der Wochenzeilen (4 bis 6). */
    public static int wochenAnzahl(YearMonth monat) {
        return (int) (ChronoUnit.DAYS.between(rasterStart(monat), rasterEnde(monat)) + 1) / 7;
    }

    // ---------- Zeilen je Wochenzeile ----------

    /** Ein Element der Wochenzeile, das eine Zeile braucht: ein Balken (fester Termin) oder ein Chip (Teil). */
    private record Element(int von, int bis, KalenderTermin termin, Teil teil, boolean vorher, boolean nachher,
                           Map<Integer, KalenderTermin> proSpalte) {
        boolean mehrtaegig() {
            return bis > von;
        }

        LocalTime uhrzeit() {
            return teil != null ? teil.zeitpunkt().toLocalTime() : termin.start().toLocalTime();
        }
    }

    /**
     * Berechnet die Zeilen einer Wochenzeile.
     * <ol>
     *   <li>Feste Termine desselben Eintrags mit gleicher Uhrzeit an aufeinanderfolgenden Tagen bilden einen
     *       Balken; Aufgaben und Fristen bilden Chips (ein Chip je Teil, siehe AufgabenTeile).</li>
     *   <li>Reihenfolge: zuerst mehrtägige Balken (nach Startspalte, längere zuerst), dann Einträge eines Tages
     *       (nach Startspalte, Uhrzeit, Titel).</li>
     *   <li>Jedes Element bekommt die niedrigste Zeile von 0 bis {@value #MAX_LANES} - 1, die in allen seinen Spalten
     *       frei ist. Gibt es keine, zählt es an jedem seiner Tage zu "+n weitere".</li>
     * </ol>
     */
    public static WochenLayout wochenLayout(LocalDate montag, List<KalenderTermin> termine) {
        LocalDate sonntag = montag.plusDays(6);
        List<Element> elemente = new ArrayList<>();
        List<KalenderTermin> aufgaben = new ArrayList<>();
        // Eintägige feste Termine, gruppiert nach Eintrag und Uhrzeiten, damit Nachbartage zusammenfallen.
        Map<String, List<KalenderTermin>> eintaegige = new LinkedHashMap<>();
        for (KalenderTermin t : termine) {
            if (t.typ() != KalenderTyp.FESTER_TERMIN) {
                aufgaben.add(t);
                continue;
            }
            LocalDate beginn = t.start().toLocalDate();
            LocalDate ende = t.ende() == null ? beginn : t.ende().toLocalDate();
            if (ende.isBefore(montag) || beginn.isAfter(sonntag)) {
                continue;
            }
            if (beginn.equals(ende)) {
                LocalTime endeUhr = t.ende() == null ? null : t.ende().toLocalTime();
                eintaegige.computeIfAbsent(t.eintragId() + "|" + t.start().toLocalTime() + "|" + endeUhr,
                        k -> new ArrayList<>()).add(t);
            } else {
                int von = beginn.isBefore(montag) ? 0 : (int) ChronoUnit.DAYS.between(montag, beginn);
                int bis = ende.isAfter(sonntag) ? 6 : (int) ChronoUnit.DAYS.between(montag, ende);
                elemente.add(new Element(von, bis, t, null, beginn.isBefore(montag), ende.isAfter(sonntag),
                        alleSpalten(von, bis, t)));
            }
        }
        for (List<KalenderTermin> gruppe : eintaegige.values()) {
            gruppe.sort(Comparator.comparing(KalenderTermin::start));
            int von = -1;
            int bis = -1;
            KalenderTermin erster = null;
            Map<Integer, KalenderTermin> spalten = new LinkedHashMap<>();
            for (KalenderTermin t : gruppe) {
                int spalte = (int) ChronoUnit.DAYS.between(montag, t.start().toLocalDate());
                if (erster != null && spalte == bis + 1) {
                    bis = spalte;
                    spalten.put(spalte, t);
                    continue;
                }
                if (erster != null) {
                    elemente.add(new Element(von, bis, erster, null, false, false, spalten));
                }
                erster = t;
                von = spalte;
                bis = spalte;
                spalten = new LinkedHashMap<>();
                spalten.put(spalte, t);
            }
            if (erster != null) {
                elemente.add(new Element(von, bis, erster, null, false, false, spalten));
            }
        }
        for (Teil teil : AufgabenTeile.teileImZeitraum(aufgaben, montag, sonntag)) {
            int spalte = (int) ChronoUnit.DAYS.between(montag, teil.tag());
            elemente.add(new Element(spalte, spalte, teil.termin(), teil, false, false,
                    Map.of(spalte, teil.termin())));
        }

        elemente.sort(Comparator.comparing((Element e) -> !e.mehrtaegig())
                .thenComparingInt(Element::von)
                .thenComparingInt((Element e) -> e.mehrtaegig() ? e.von() - e.bis() : 0)
                .thenComparing(Element::uhrzeit)
                .thenComparing(e -> e.termin().titel(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(e -> e.termin().eintragId()));

        boolean[][] belegt = new boolean[MAX_LANES][7];
        int[] ueberlauf = new int[7];
        List<Balken> balken = new ArrayList<>();
        List<Platziert> chips = new ArrayList<>();
        List<Versteckt> versteckt = new ArrayList<>();
        for (Element e : elemente) {
            int lane = 0;
            while (lane < MAX_LANES && frei(belegt[lane], e) == false) {
                lane++;
            }
            if (lane == MAX_LANES) {
                for (int spalte = e.von(); spalte <= e.bis(); spalte++) {
                    ueberlauf[spalte]++;
                    versteckt.add(new Versteckt(spalte, e.proSpalte().getOrDefault(spalte, e.termin()), e.teil()));
                }
                continue;
            }
            for (int spalte = e.von(); spalte <= e.bis(); spalte++) {
                belegt[lane][spalte] = true;
            }
            if (e.teil() != null) {
                chips.add(new Platziert(e.teil(), e.von(), lane));
            } else {
                balken.add(new Balken(e.von(), e.bis(), lane, KalenderText.balkenText(e.termin()),
                        e.termin().art(), e.termin().eintragId(), e.vorher(), e.nachher(), e.termin()));
            }
        }
        List<Integer> ueberlaufListe = new ArrayList<>();
        for (int n : ueberlauf) {
            ueberlaufListe.add(n);
        }
        return new WochenLayout(balken, chips, ueberlaufListe, versteckt);
    }

    private static Map<Integer, KalenderTermin> alleSpalten(int von, int bis, KalenderTermin t) {
        Map<Integer, KalenderTermin> spalten = new LinkedHashMap<>();
        for (int s = von; s <= bis; s++) {
            spalten.put(s, t);
        }
        return spalten;
    }

    private static boolean frei(boolean[] lane, Element e) {
        for (int spalte = e.von(); spalte <= e.bis(); spalte++) {
            if (lane[spalte]) {
                return false;
            }
        }
        return true;
    }
}
