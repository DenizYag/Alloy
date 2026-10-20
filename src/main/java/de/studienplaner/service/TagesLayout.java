package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.service.AufgabenTeile.Teil;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Reine Layout-Logik des Zeitrasters (ohne JavaFX): macht aus den Terminen eines Tages Blöcke (feste Termine)
 * und Marker (Teile von Aufgaben und Fristen an ihrer Uhrzeit) und verteilt überlappende nebeneinander.
 */
public final class TagesLayout {

    /** Ein Marker zählt im Layout als 30 Minuten lang. */
    public static final int MARKER_MINUTEN = 30;
    /** Standard-Mindestdauer im Layout: 20 px Mindesthöhe bei 44 px pro Stunde sind etwa 28 Minuten. */
    public static final int MINDEST_MINUTEN = 28;

    private TagesLayout() {
    }

    /**
     * Ein Block oder Marker im Zeitraster eines Tages.
     *
     * @param startMinute   Minuten seit 00:00
     * @param endMinute     Minuten seit 00:00, höchstens 1440 (nie über Mitternacht)
     * @param spalte        Position nebeneinander (0 = links)
     * @param spaltenAnzahl wie viele sich diese Breite teilen (1 = volle Breite)
     * @param termin        der Termin, aus dem er entstand (für Inhalt und Tooltip)
     * @param teil          null bei festen Terminen, sonst das Puzzle-Teil, das als Marker steht
     */
    public record Block(int startMinute, int endMinute, int spalte, int spaltenAnzahl, String text,
                        KalenderArt art, Long eintragId, KalenderTermin termin, Teil teil) {
        /** Marker = Teil einer Aufgabe oder Frist (statt eines festen Termins). */
        public boolean istMarker() {
            return teil != null;
        }
    }

    /** Block vor der Verteilung auf Spalten. */
    private record Roh(int start, int ende, KalenderTermin termin, Teil teil) {
        int layoutEnde(int mindest) {
            return Math.max(ende, start + mindest);
        }
    }

    private static int minute(LocalDateTime zeit) {
        return zeit.getHour() * 60 + zeit.getMinute();
    }

    /** Blöcke und Marker für einen Tag mit der Standard-Mindestdauer. */
    public static List<Block> tagesLayout(LocalDate datum, List<KalenderTermin> termine) {
        return tagesLayout(datum, termine, MINDEST_MINUTEN);
    }

    /**
     * Blöcke und Marker für einen Tag. Feste Termine werden Blöcke von Beginn bis Ende. Von Aufgaben und
     * Fristen stehen die Teile dieses Tages als Marker an ihrer Uhrzeit (START: "Verfügbar ab", ENDE und EINZEL: die
     * Frist); ein Marker zählt als 30 Minuten und endet spätestens um 24:00. Überlappende bilden einen Cluster
     * und teilen sich die Breite.
     *
     * @param mindest Mindestdauer in Minuten, die ein Block im Layout belegt (die Mindesthöhe von 20 px
     *                umgerechnet mit der Stundenhöhe)
     */
    public static List<Block> tagesLayout(LocalDate datum, List<KalenderTermin> termine, int mindest) {
        List<Roh> roh = new ArrayList<>();
        List<KalenderTermin> aufgaben = new ArrayList<>();
        for (KalenderTermin t : termine) {
            if (t.ganztaegig()) {
                continue; // ganztägige Klausuren stehen nur im Aufgabenbereich, nicht im Raster
            }
            if (t.typ() != KalenderTyp.FESTER_TERMIN) {
                aufgaben.add(t);
                continue;
            }
            LocalDate beginnTag = t.start().toLocalDate();
            LocalDate endeTag = t.ende().toLocalDate();
            if (!beginnTag.isAfter(datum) && !endeTag.isBefore(datum)) {
                int start = beginnTag.equals(datum) ? minute(t.start()) : 0;
                int ende = endeTag.equals(datum) ? minute(t.ende()) : 1440;
                roh.add(new Roh(start, Math.max(ende, start), t, null));
            }
        }
        for (Teil teil : AufgabenTeile.teileImZeitraum(aufgaben, datum, datum)) {
            int start = minute(teil.zeitpunkt());
            roh.add(new Roh(start, Math.min(start + MARKER_MINUTEN, 1440), teil.termin(), teil));
        }
        roh.sort(Comparator.comparingInt(Roh::start)
                .thenComparing(Comparator.comparingInt(Roh::ende).reversed())
                .thenComparing(r -> r.termin().eintragId()));

        List<Block> ergebnis = new ArrayList<>();
        List<Roh> cluster = new ArrayList<>();
        int clusterEnde = -1;
        for (Roh r : roh) {
            if (!cluster.isEmpty() && r.start() >= clusterEnde) {
                ergebnis.addAll(clusterVerteilen(cluster, mindest));
                cluster.clear();
            }
            clusterEnde = cluster.isEmpty() ? r.layoutEnde(mindest) : Math.max(clusterEnde, r.layoutEnde(mindest));
            cluster.add(r);
        }
        if (!cluster.isEmpty()) {
            ergebnis.addAll(clusterVerteilen(cluster, mindest));
        }
        return ergebnis;
    }

    /** Gierig: jeder Block bekommt die erste Spalte, in der der vorherige Block schon zu Ende ist. */
    private static List<Block> clusterVerteilen(List<Roh> cluster, int mindest) {
        List<Integer> spaltenEnde = new ArrayList<>();
        int[] zugewiesen = new int[cluster.size()];
        for (int i = 0; i < cluster.size(); i++) {
            Roh r = cluster.get(i);
            int spalte = 0;
            while (spalte < spaltenEnde.size() && spaltenEnde.get(spalte) > r.start()) {
                spalte++;
            }
            if (spalte == spaltenEnde.size()) {
                spaltenEnde.add(r.layoutEnde(mindest));
            } else {
                spaltenEnde.set(spalte, r.layoutEnde(mindest));
            }
            zugewiesen[i] = spalte;
        }
        List<Block> blocks = new ArrayList<>();
        for (int i = 0; i < cluster.size(); i++) {
            Roh r = cluster.get(i);
            blocks.add(new Block(r.start(), r.ende(), zugewiesen[i], spaltenEnde.size(), r.termin().titel(),
                    r.termin().art(), r.termin().eintragId(), r.termin(), r.teil()));
        }
        return blocks;
    }
}
