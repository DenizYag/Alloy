package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.service.JobService.TerminZeile;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Reihenfolge der Zeilen in der Einsätze-Tabelle: Gruppen, Blöcke je Job-Profil, Trennzeilen (reine Logik). */
class ZeilenFolgeTest {

    private static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);
    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);

    private static TerminZeile monat(YearMonth m, Long jobId, String name) {
        return new TerminZeile(true, null, m.atDay(1), jobId, name, "Lohn " + name, null, null, 0, null, null,
                ArbeitStatus.GEPLANT, m, List.of(), false, false, StatusDaten.LEER);
    }

    private static TerminZeile einsatz(YearMonth m, int tag, Long jobId, String name, long id) {
        return new TerminZeile(false, id, m.atDay(tag), jobId, name, "E" + id, null, null, 0, null, null,
                ArbeitStatus.GEPLANT, m, List.of(), false, false, StatusDaten.LEER);
    }

    private static String art(TerminZeile z) {
        return z.istTrenner() ? "T" : z.istKopf() ? "K:" + z.titel() : z.monatsZeile() ? "M:" + z.jobName()
                : "E" + z.eintragId();
    }

    private static List<String> beschreibung(List<TerminZeile> zeilen) {
        return zeilen.stream().map(ZeilenFolgeTest::art).toList();
    }

    @Test
    void jedesJobProfilBildetEinenBlockMonatszeileDannEinsaetzeGetrenntDurchEineTrennzeile() {
        var inhalt = new ZeilenFolge.MonatsInhalt(OKTOBER, false,
                List.of(monat(OKTOBER, 1L, "Anna"), monat(OKTOBER, 2L, "Bert")),
                List.of(einsatz(OKTOBER, 2, 2L, "Bert", 21), einsatz(OKTOBER, 5, 1L, "Anna", 11),
                        einsatz(OKTOBER, 9, 1L, "Anna", 12)));

        List<TerminZeile> zeilen = ZeilenFolge.bauen(List.of(inhalt), OKTOBER);

        // Runde 13b: im Block neueste zuerst (E12 am 9., dann E11 am 5.)
        assertThat(beschreibung(zeilen)).containsExactly("K:Oktober 2026 · aktuell", "M:Anna", "E12", "E11", "T", "M:Bert",
                "E21");
    }

    @Test
    void derGewaehlteMonatStehtObenDieFruehherenAbsteigendDarunterJeMitEigenemKopf() {
        var august = new ZeilenFolge.MonatsInhalt(YearMonth.of(2026, 8), true, List.of(monat(YearMonth.of(2026, 8), 1L, "Anna")),
                List.of(einsatz(YearMonth.of(2026, 8), 3, 1L, "Anna", 1)));
        var september = new ZeilenFolge.MonatsInhalt(SEPTEMBER, true, List.of(monat(SEPTEMBER, 1L, "Anna")), List.of());
        var oktober = new ZeilenFolge.MonatsInhalt(OKTOBER, false, List.of(monat(OKTOBER, 1L, "Anna")),
                List.of(einsatz(OKTOBER, 2, 1L, "Anna", 3)));

        List<TerminZeile> zeilen = ZeilenFolge.bauen(List.of(august, september, oktober), OKTOBER);

        // ein früherer Monat nur mit Monatszeile (Gehalt) ist erlaubt; Trennzeilen gibt es nur zwischen Blöcken in einem Monat
        // Runde 13b: neueste zuerst (vorher August oben, Oktober unten)
        assertThat(beschreibung(zeilen)).containsExactly("K:Oktober 2026 · aktuell", "M:Anna", "E3",
                "K:September 2026 · noch offen", "M:Anna", "K:August 2026 · noch offen", "M:Anna", "E1");
    }

    @Test
    void derKopfDesGewaehltenMonatsTraegtNurImLaufendenMonatDenZusatzAktuell() {
        var november = new ZeilenFolge.MonatsInhalt(YearMonth.of(2026, 11), false,
                List.of(monat(YearMonth.of(2026, 11), 1L, "Anna")), List.of());
        TerminZeile kopf = ZeilenFolge.bauen(List.of(november), OKTOBER).get(0);
        assertThat(kopf.titel()).isEqualTo("November 2026");
        assertThat(kopf.kopfAktuell()).isFalse();
        TerminZeile aktuell = ZeilenFolge.bauen(List.of(new ZeilenFolge.MonatsInhalt(OKTOBER, false,
                List.of(monat(OKTOBER, 1L, "Anna")), List.of())), OKTOBER).get(0);
        assertThat(aktuell.kopfAktuell()).isTrue();
    }

    @Test
    void einsaetzeOhneJobProfilBildenDenLetztenBlockOhneMonatszeile() {
        var inhalt = new ZeilenFolge.MonatsInhalt(OKTOBER, false, List.of(monat(OKTOBER, 1L, "Anna")),
                List.of(einsatz(OKTOBER, 2, null, null, 90), einsatz(OKTOBER, 3, 1L, "Anna", 11),
                        einsatz(OKTOBER, 4, 7L, "Zoe", 70)));

        assertThat(beschreibung(ZeilenFolge.bauen(List.of(inhalt), OKTOBER))).containsExactly("K:Oktober 2026 · aktuell",
                "M:Anna", "E11", "T", "E70", "T", "E90");
    }

    @Test
    void einJobProfilOhneTrennzeileBeiEinemFilter() {
        var inhalt = new ZeilenFolge.MonatsInhalt(OKTOBER, false, List.of(monat(OKTOBER, 1L, "Anna")),
                List.of(einsatz(OKTOBER, 2, 1L, "Anna", 11)));
        assertThat(ZeilenFolge.bauen(List.of(inhalt), OKTOBER)).noneMatch(TerminZeile::istTrenner);
    }

    @Test
    void ohneJedeZeileIstDieListeLeerMitFruehherenGruppenStehtNurDerKopfDesMonats() {
        var leer = new ZeilenFolge.MonatsInhalt(OKTOBER, false, List.of(), List.of());
        assertThat(ZeilenFolge.bauen(List.of(leer), OKTOBER)).isEmpty();
        var september = new ZeilenFolge.MonatsInhalt(SEPTEMBER, true, List.of(monat(SEPTEMBER, 1L, "Anna")), List.of());
        // Runde 13b: der gewählte Monat steht oben
        assertThat(beschreibung(ZeilenFolge.bauen(List.of(september, leer), OKTOBER))).containsExactly(
                "K:Oktober 2026 · aktuell", "K:September 2026 · noch offen", "M:Anna");
    }

    @Test
    void kopfUndTrennzeilenSindNichtWaehlbarUndHabenEindeutigeSchluessel() {
        var inhalt = new ZeilenFolge.MonatsInhalt(OKTOBER, false, List.of(monat(OKTOBER, 1L, "Anna"), monat(OKTOBER, 2L, "Bert")),
                List.of(einsatz(OKTOBER, 2, 1L, "Anna", 11), einsatz(OKTOBER, 3, 2L, "Bert", 21)));
        List<TerminZeile> zeilen = ZeilenFolge.bauen(List.of(inhalt), OKTOBER);
        Set<String> schluessel = new HashSet<>();
        for (TerminZeile z : zeilen) {
            assertThat(schluessel.add(z.schluessel())).as(z.schluessel()).isTrue();
            if (z.istTrenner() || z.titel() != null && z.titel().startsWith("Oktober")) {
                assertThat(z.istKopf()).as("Kopf/Trenner: " + z.schluessel()).isTrue(); // nicht wählbar, ohne Aktionen
            }
        }
        assertThat(zeilen.stream().filter(TerminZeile::istTrenner)).hasSize(1);
    }
}
