package de.studienplaner.service;

import de.studienplaner.service.JobService.TerminZeile;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reine Logik (ohne Datenbank und JavaFX): die Reihenfolge der Zeilen in der Einsätze-Tabelle. Neueste zuerst: der gewählte
 * Monat oben, darunter die früheren Monate absteigend:
 * <ol>
 *   <li>Pro Monat eine Gruppenkopfzeile ("September 2026 · noch offen" für frühere Monate, "Oktober 2026 · aktuell" bzw.
 *       "Oktober 2026" für den gewählten).</li>
 *   <li>Darunter je Job-Profil ein Block: erst seine Monatszeile, direkt danach seine Einsätze. Zwischen zwei Blöcken steht
 *       eine niedrige Trennzeile. Blöcke stehen nach dem Namen des Job-Profils; Einsätze ohne Job-Profil bilden den letzten
 *       Block (ohne Monatszeile). Im Block stehen die Einsätze absteigend (der jüngste oben).</li>
 * </ol>
 * Welche früheren Monate, Monatszeilen und Einsätze es gibt, entscheidet der Aufrufer (nur Offenes in früheren Monaten).
 */
public final class ZeilenFolge {

    /**
     * Der Inhalt eines Monats.
     *
     * @param frueher     ein früherer Monat mit Offenem ("noch offen"); der gewählte Monat ist {@code false}
     * @param monatsZeilen die Monatszeilen der Job-Profile (in der Reihenfolge der Anzeige)
     * @param einsaetze   die Einsatz-Zeilen (aller Job-Profile, in der Reihenfolge der Anzeige)
     */
    public record MonatsInhalt(YearMonth monat, boolean frueher, List<TerminZeile> monatsZeilen,
                               List<TerminZeile> einsaetze) {
    }

    /** Welche Farbe eine Monatsgruppe hat: früher und noch offen (orange), der laufende Monat (blau) oder ein anderer gewählter. */
    public enum Gruppenart {
        FRUEHER("gruppe-frueher"), AKTUELL("gruppe-aktuell"), GEWAEHLT("gruppe-gewaehlt");

        private final String stilklasse;

        Gruppenart(String stilklasse) {
            this.stilklasse = stilklasse;
        }

        /** Die CSS-Klasse der Gruppe. */
        public String stilklasse() {
            return stilklasse;
        }
    }

    /** Einsätze im Block: der jüngste Tag oben, am selben Tag der spätere Beginn oben. */
    private static final Comparator<TerminZeile> NEUESTE_ZUERST = Comparator.comparing(TerminZeile::datum)
            .thenComparing(TerminZeile::von, Comparator.nullsFirst(Comparator.naturalOrder())).reversed();

    private ZeilenFolge() {
    }

    /** Die Art der Gruppe, zu der die Zeile mit dem Index gehört: bestimmt vom nächsten Gruppenkopf davor (oder ihr selbst). */
    public static Gruppenart gruppenart(List<TerminZeile> zeilen, int index) {
        for (int i = Math.min(index, zeilen.size() - 1); i >= 0; i--) {
            TerminZeile z = zeilen.get(i);
            if (z.istKopf() && !z.istTrenner()) {
                return z.kopfAktuell() ? Gruppenart.AKTUELL
                        : z.titel() != null && z.titel().endsWith(VormonatsOffen.NOCH_OFFEN) ? Gruppenart.FRUEHER
                        : Gruppenart.GEWAEHLT;
            }
        }
        return Gruppenart.GEWAEHLT;
    }

    public static List<TerminZeile> bauen(List<MonatsInhalt> monate, YearMonth aktuell) {
        List<TerminZeile> ergebnis = new ArrayList<>();
        boolean fruehere = monate.stream().anyMatch(MonatsInhalt::frueher);
        List<MonatsInhalt> absteigend = monate.stream().sorted(Comparator.comparing(MonatsInhalt::monat).reversed()).toList();
        for (MonatsInhalt inhalt : absteigend) {
            List<TerminZeile> bloecke = bloecke(inhalt);
            // Der gewählte Monat ohne jede Zeile und ohne frühere Gruppen: leere Liste (die Tabelle zeigt ihren Hinweis).
            if (bloecke.isEmpty() && !inhalt.frueher() && !fruehere) {
                continue;
            }
            ergebnis.add(TerminZeile.kopf(inhalt.monat(), VormonatsOffen.kopfText(inhalt.monat(), inhalt.frueher(),
                    !inhalt.frueher() && inhalt.monat().equals(aktuell))));
            ergebnis.addAll(bloecke);
        }
        return ergebnis;
    }

    /** Die Blöcke eines Monats (Monatszeile, Einsätze, Trennzeile, nächster Block ...). */
    private static List<TerminZeile> bloecke(MonatsInhalt inhalt) {
        // Reihenfolge der Job-Profile: erst die mit Monatszeile (wie geliefert), dann die übrigen nach Namen, ohne Job-Profil zuletzt
        Map<Long, List<TerminZeile>> zeilenJeJob = new LinkedHashMap<>();
        for (TerminZeile z : inhalt.monatsZeilen()) {
            zeilenJeJob.computeIfAbsent(z.jobId(), k -> new ArrayList<>()).add(z);
        }
        Map<Long, List<TerminZeile>> einsaetzeJeJob = new TreeMap<>(Comparator.nullsLast(Comparator.naturalOrder()));
        List<Long> uebrige = new ArrayList<>();
        Map<Long, String> namen = new LinkedHashMap<>();
        for (TerminZeile z : inhalt.einsaetze()) {
            einsaetzeJeJob.computeIfAbsent(z.jobId(), k -> new ArrayList<>()).add(z);
            namen.putIfAbsent(z.jobId(), z.jobName());
            if (!zeilenJeJob.containsKey(z.jobId()) && !uebrige.contains(z.jobId())) {
                uebrige.add(z.jobId());
            }
        }
        uebrige.sort(Comparator.comparing((Long id) -> namen.get(id) == null)
                .thenComparing(id -> namen.get(id) == null ? "" : namen.get(id), String.CASE_INSENSITIVE_ORDER));
        List<Long> reihenfolge = new ArrayList<>(zeilenJeJob.keySet());
        reihenfolge.addAll(uebrige);

        List<TerminZeile> zeilen = new ArrayList<>();
        for (Long jobId : reihenfolge) {
            if (!zeilen.isEmpty()) {
                zeilen.add(TerminZeile.trenner(inhalt.monat(), jobId));
            }
            zeilen.addAll(zeilenJeJob.getOrDefault(jobId, List.of()));
            zeilen.addAll(einsaetzeJeJob.getOrDefault(jobId, List.of()).stream().sorted(NEUESTE_ZUERST).toList());
        }
        return zeilen;
    }
}
