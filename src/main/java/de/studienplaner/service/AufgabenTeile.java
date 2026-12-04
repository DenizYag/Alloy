package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Reine Logik (ohne JavaFX) für Aufgaben und Fristen im Kalender: Sie erscheinen nie als Balken über mehrere
 * Tage, sondern als zusammengehörige Teile ("Puzzle"): START am Tag "verfügbar ab", ENDE am Tag der Frist,
 * EINZEL, wenn beides am selben Tag liegt oder es nur eine Frist gibt. Das gilt für wöchentliche und für
 * einmalige Aufgaben (einmalig mit "Verfügbar ab" bekommt START und ENDE, ohne nur EINZEL an der Frist).
 * Feste Termine gehören nicht hierher.
 */
public final class AufgabenTeile {

    /** Art eines Teils: START (Pfeil nach rechts), ENDE (Kerbe links), EINZEL (abgerundeter Balken). */
    public enum Typ { START, ENDE, EINZEL }

    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");

    private AufgabenTeile() {
    }

    /**
     * Ein Teil an einem Tag.
     *
     * @param zeit      "ab 08:00", "bis 23:59" oder bei EINZEL mit beidem "ab 08:00 · bis 23:59"
     * @param zeitpunkt der Zeitpunkt, an dem das Teil steht (START: Beginn, sonst die Frist; bei EINZEL mit
     *                  beidem der Beginn); danach wird sortiert und im Zeitraster positioniert
     */
    public record Teil(Typ typ, KalenderTermin termin, LocalDate tag, String zeit, LocalDateTime zeitpunkt) {
    }

    /** Ein Teil in einer Spalte (0 = erster Tag) und Zeile (Lane) des Aufgabenbereichs. */
    public record Platziert(Teil teil, int spalte, int lane) {
    }

    /** Gestrichelte Linie zwischen START und ENDE derselben Aufgabe (nur wenn beide sichtbar sind). */
    public record Linie(int spalteVon, int spalteBis, int lane, Long eintragId, KalenderArt art,
                        KalenderTermin termin) {
    }

    /** Sichtbare Teile, Linien und je Spalte die Zahl der wegen Platzmangels ausgeblendeten Teile. */
    public record Layout(List<Platziert> teile, List<Linie> linien, List<Integer> ueberlaufProTag) {
    }

    /** Alle Teile eines Termins, unabhängig vom angezeigten Zeitraum. Feste Termine haben keine. */
    public static List<Teil> teile(KalenderTermin t) {
        List<Teil> ergebnis = new ArrayList<>();
        if (t.typ() == KalenderTyp.FESTER_TERMIN) {
            return ergebnis;
        }
        if (t.ganztaegig()) {
            // Ganztägige Klausur: ein Einzel-Teil ohne Uhrzeit.
            ergebnis.add(new Teil(Typ.EINZEL, t, t.start().toLocalDate(), "ganztägig", t.start()));
            return ergebnis;
        }
        String ab = "ab " + UHRZEIT.format(t.start());
        if (t.ende() == null) {
            // Aufgabe ohne Frist (Folien): nur der Start.
            ergebnis.add(new Teil(Typ.START, t, t.start().toLocalDate(), ab, t.start()));
            return ergebnis;
        }
        String bis = Sprache.t("bis ", "until ") + UHRZEIT.format(t.ende());
        if (t.start().equals(t.ende())) {
            // Nur eine Frist, kein "Verfügbar ab".
            ergebnis.add(new Teil(Typ.EINZEL, t, t.ende().toLocalDate(), bis, t.ende()));
        } else if (t.start().toLocalDate().equals(t.ende().toLocalDate())) {
            ergebnis.add(new Teil(Typ.EINZEL, t, t.start().toLocalDate(), ab + " · " + bis, t.start()));
        } else {
            ergebnis.add(new Teil(Typ.START, t, t.start().toLocalDate(), ab, t.start()));
            ergebnis.add(new Teil(Typ.ENDE, t, t.ende().toLocalDate(), bis, t.ende()));
        }
        return ergebnis;
    }

    /** Reihenfolge der Teile: nach Tag, Uhrzeit, Titel (nie nach Erledigt-Status). */
    public static final Comparator<Teil> REIHENFOLGE = Comparator.comparing(Teil::tag)
            .thenComparing(teil -> teil.zeitpunkt().toLocalTime())
            .thenComparing(teil -> teil.termin().titel(), String.CASE_INSENSITIVE_ORDER);

    /** Alle Teile, die auf einen Tag zwischen von und bis (einschließlich) fallen, in REIHENFOLGE. */
    public static List<Teil> teileImZeitraum(List<KalenderTermin> termine, LocalDate von, LocalDate bis) {
        List<Teil> ergebnis = new ArrayList<>();
        for (KalenderTermin t : termine) {
            for (Teil teil : teile(t)) {
                if (!teil.tag().isBefore(von) && !teil.tag().isAfter(bis)) {
                    ergebnis.add(teil);
                }
            }
        }
        ergebnis.sort(REIHENFOLGE);
        return ergebnis;
    }

    /**
     * Ordnet die Teile einer Woche (oder eines Tages) in Zeilen an. Beide Teile einer Aufgabe liegen in
     * derselben Zeile (dazwischen steht die gestrichelte Linie, sie zählt nicht als Belegung). Früher stehende
     * Teile (Tag, Uhrzeit, Titel) zuerst. Zeilen ab maxLanes (gezählt mit laneOffset) fallen in den Überlauf.
     *
     * @param erster     erster angezeigter Tag (Montag oder der Tag der Tagesansicht)
     * @param tage       Zahl der Spalten (7 oder 1)
     * @param laneOffset schon belegte Zeilen oben (z. B. durch feste Balken im Monat), sonst 0
     * @param maxLanes   Zeilen insgesamt, die sichtbar sind
     */
    public static Layout wochenLayout(LocalDate erster, int tage, List<KalenderTermin> termine, int laneOffset,
                                      int maxLanes) {
        LocalDate letzter = erster.plusDays(tage - 1L);
        record Eintrag(KalenderTermin termin, List<Teil> teile, int von, int bis) {
        }
        List<Eintrag> eintraege = new ArrayList<>();
        for (KalenderTermin t : termine) {
            List<Teil> sichtbar = teile(t).stream()
                    .filter(teil -> !teil.tag().isBefore(erster) && !teil.tag().isAfter(letzter)).toList();
            if (sichtbar.isEmpty()) {
                continue;
            }
            int von = spalte(erster, sichtbar.get(0).tag());
            int bis = spalte(erster, sichtbar.get(sichtbar.size() - 1).tag());
            eintraege.add(new Eintrag(t, sichtbar, von, bis));
        }
        // Wer zuerst steht (erstes sichtbares Teil nach REIHENFOLGE), wird zuerst platziert.
        eintraege.sort(Comparator.comparing((Eintrag e) -> e.teile().get(0), REIHENFOLGE)
                .thenComparing(e -> e.termin().eintragId()));

        List<boolean[]> lanes = new ArrayList<>();
        int[] ueberlauf = new int[tage];
        List<Platziert> platziert = new ArrayList<>();
        List<Linie> linien = new ArrayList<>();
        for (Eintrag e : eintraege) {
            int lane = 0;
            while (lane < lanes.size() && belegt(lanes.get(lane), erster, e.teile())) {
                lane++;
            }
            if (laneOffset + lane >= maxLanes) {
                for (Teil teil : e.teile()) {
                    ueberlauf[spalte(erster, teil.tag())]++;
                }
                continue;
            }
            if (lane == lanes.size()) {
                lanes.add(new boolean[tage]);
            }
            for (Teil teil : e.teile()) {
                lanes.get(lane)[spalte(erster, teil.tag())] = true;
            }
            for (Teil teil : e.teile()) {
                platziert.add(new Platziert(teil, spalte(erster, teil.tag()), laneOffset + lane));
            }
            if (e.teile().size() == 2 && e.bis() > e.von()) {
                linien.add(new Linie(e.von(), e.bis(), laneOffset + lane, e.termin().eintragId(),
                        e.termin().art(), e.termin()));
            }
        }
        List<Integer> ueberlaufListe = new ArrayList<>();
        for (int n : ueberlauf) {
            ueberlaufListe.add(n);
        }
        return new Layout(platziert, linien, ueberlaufListe);
    }

    private static int spalte(LocalDate erster, LocalDate tag) {
        return (int) ChronoUnit.DAYS.between(erster, tag);
    }

    /** Ist in dieser Zeile eine der Spalten der Teile schon belegt? Die Linie zwischen den Teilen zählt nicht. */
    private static boolean belegt(boolean[] lane, LocalDate erster, List<Teil> teile) {
        for (Teil teil : teile) {
            if (lane[spalte(erster, teil.tag())]) {
                return true;
            }
        }
        return false;
    }
}
