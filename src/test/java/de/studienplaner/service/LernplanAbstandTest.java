package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Belegt;
import de.studienplaner.service.LernplanAnalyse.Eingabe;
import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.LernplanAnalyse.ModulEingabe;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Mindestabstand zu Terminen, Wegzeit bei der Arbeit und Abstand zwischen Lerneinheiten (rein, erfundene Daten). */
class LernplanAbstandTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 1, 25);
    private static final LocalDate TAG = LocalDate.of(2027, 2, 3);

    /** Fenster 8 bis 20 Uhr, Einheiten von einer Stunde, Mindestabstand 30 Minuten. */
    private static LernOptionen optionen() {
        return new LernOptionen(4, 6, 3, 8, 20, 0, Lernstufe.BOSS, 60, 30);
    }

    private static int erster(List<Belegt> belegt, LernOptionen o) {
        return LernplanAnalyse.slot(TAG, o, belegt, null, o.einheitMinuten());
    }

    @Test
    void nachEinemTerminLiegtDerMindestabstandDavorBleibtPlatzBisZumAbstand() {
        // Termin 10:00 bis 11:00: davor passt 8:00 bis 9:00 (endet vor 9:30), danach die erste Einheit ab 11:30
        List<Belegt> belegt = List.of(new Belegt(TAG, LocalTime.of(10, 0), LocalTime.of(11, 0)));
        assertThat(erster(belegt, optionen())).as("früheste Einheit: vor dem Termin").isEqualTo(8 * 60);
        // Beginnt der Tag erst um 9 Uhr, passt vor dem Termin nichts mehr (9:00 bis 10:00 würde den Abstand verletzen)
        LernOptionen ab9 = new LernOptionen(4, 6, 3, 9, 20, 0, Lernstufe.BOSS, 60, 30);
        assertThat(erster(belegt, ab9)).as("nach dem Termin ab 11:30").isEqualTo(11 * 60 + 30);
    }

    @Test
    void beiDerArbeitGiltDerWegWennErLaengerIstAlsDerMindestabstand() {
        // Arbeit 10:00 bis 11:00 mit 45 Minuten Weg: gesperrt 9:15 bis 11:45
        List<Belegt> arbeit = List.of(new Belegt(TAG, LocalTime.of(10, 0), LocalTime.of(11, 0), 45));
        LernOptionen o = new LernOptionen(4, 6, 3, 8, 20, 0, Lernstufe.BOSS, 60, 30);
        int vorher = erster(arbeit, o);
        assertThat(vorher).isEqualTo(8 * 60);
        assertThat(vorher + 60).as("die vorherige Einheit endet spätestens 9:15").isLessThanOrEqualTo(9 * 60 + 15);
        assertThat(erster(arbeit, new LernOptionen(4, 6, 3, 9, 20, 0, Lernstufe.BOSS, 60, 30))).as("danach ab 11:45").isEqualTo(11 * 60 + 45);
        // ein kürzerer Weg als der Mindestabstand ändert nichts
        assertThat(erster(List.of(new Belegt(TAG, LocalTime.of(10, 0), LocalTime.of(11, 0), 10)),
                new LernOptionen(4, 6, 3, 9, 20, 0, Lernstufe.BOSS, 60, 30))).isEqualTo(11 * 60 + 30);
    }

    @Test
    void zwischenZweiLerneinheitenLiegtDerMindestabstandUndMitNullSchliessenSieAn() {
        for (int abstand : new int[] {0, 15, 30, 60}) {
            LernOptionen o = new LernOptionen(4, 12, 3, 8, 20, 0, Lernstufe.NERD, 60, abstand);
            // Prüfung am nächsten Tag: viele Einheiten an einem Tag
            ModulEingabe m = new ModulEingabe(1, "M", 12, TAG.plusDays(1), true, null, Lernstufe.NERD, 0, 0);
            List<Einheit> an = LernplanAnalyse.analysiere(new Eingabe(TAG.minusDays(1), TAG.minusDays(1), List.of(m), List.of(), o)).einheiten()
                    .stream().filter(e -> e.datum().equals(TAG)).sorted(Comparator.comparingInt(Einheit::startMinute)).toList();
            assertThat(an.size()).as("Abstand " + abstand).isGreaterThan(1);
            for (int i = 1; i < an.size(); i++) {
                int luecke = an.get(i).startMinute() - (an.get(i - 1).startMinute() + an.get(i - 1).dauerMinuten());
                assertThat(luecke).as("Abstand " + abstand).isGreaterThanOrEqualTo(abstand);
                if (abstand == 0) {
                    assertThat(luecke).as("ohne Abstand direkt anschließend").isZero();
                }
            }
        }
    }

    @Test
    void dasLernzeitfensterBleibtHartUndNachDerLetztenEinheitIstKeinAbstandNoetig() {
        // Fenster 8 bis 11: zwei Stunden-Einheiten mit 30 Minuten Abstand passen (8:00-9:00, 9:30-10:30); eine dritte nicht
        LernOptionen o = new LernOptionen(4, 12, 3, 8, 11, 0, Lernstufe.NERD, 60, 30);
        ModulEingabe m = new ModulEingabe(1, "M", 12, TAG.plusDays(1), true, null, Lernstufe.NERD, 0, 0);
        List<Einheit> an = LernplanAnalyse.analysiere(new Eingabe(TAG.minusDays(1), TAG.minusDays(1), List.of(m), List.of(), o)).einheiten()
                .stream().filter(e -> e.datum().equals(TAG)).toList();
        assertThat(an).hasSize(2);
        assertThat(an).allSatisfy(e -> assertThat(e.startMinute() + e.dauerMinuten()).isLessThanOrEqualTo(11 * 60));
        // die zweite endet 10:30 - nach ihr ist bis 11:00 kein weiterer Abstand nötig, die Grenze selbst gilt: 10:30 + 60 > 11:00
        // ein Einzelner Termin am Fensterende lässt Platz bis zum Abstand
        assertThat(LernplanAnalyse.slot(TAG, new LernOptionen(4, 6, 3, 8, 12, 0, Lernstufe.BOSS, 60, 30), List.of(new Belegt(TAG,
                LocalTime.of(10, 0), LocalTime.of(10, 30))), null, 60)).as("8:00 bis 9:00 passt vor dem Termin").isEqualTo(8 * 60);
    }

    @Test
    void lernfreieTageBrauchenKeinenAbstandUndAbstaendeZaehlenNichtInsTageslimit() {
        List<Belegt> frei = List.of(Belegt.ganzerTag(TAG));
        assertThat(erster(frei, optionen())).as("ganzer Tag gesperrt").isEqualTo(-1);
        // Tageslimit 2 h: genau zwei Einheiten zu je 1 h passen trotz 30 Minuten Abstand dazwischen
        LernOptionen o = new LernOptionen(4, 2, 3, 8, 20, 0, Lernstufe.NERD, 60, 30);
        ModulEingabe m = new ModulEingabe(1, "M", 12, TAG.plusDays(1), true, null, Lernstufe.NERD, 0, 0);
        long anTag = LernplanAnalyse.analysiere(new Eingabe(TAG.minusDays(1), TAG.minusDays(1), List.of(m), List.of(), o)).einheiten()
                .stream().filter(e -> e.datum().equals(TAG)).count();
        assertThat(anTag).isEqualTo(2);
    }

    @Test
    void dieVerteilungIstDeterministischUndKeineEinheitBeruehrtEinenTermin() {
        List<Belegt> belegt = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            belegt.add(new Belegt(HEUTE.plusDays(i), LocalTime.of(10, 0), LocalTime.of(12, 0), i % 2 == 0 ? 45 : 0));
        }
        List<ModulEingabe> module = List.of(new ModulEingabe(1, "A", 6, HEUTE.plusDays(30), true, null, Lernstufe.BOSS, 0, 0),
                new ModulEingabe(2, "B", 6, HEUTE.plusDays(33), true, null, Lernstufe.BOSS, 0, 0));
        LernOptionen o = LernOptionen.standard();
        var a = LernplanAnalyse.analysiere(new Eingabe(HEUTE, HEUTE, module, belegt, o)).einheiten();
        var b = LernplanAnalyse.analysiere(new Eingabe(HEUTE, HEUTE, module, belegt, o)).einheiten();
        assertThat(a).isEqualTo(b);
        for (Einheit e : a) {
            for (Belegt t : belegt) {
                if (!t.datum().equals(e.datum())) {
                    continue;
                }
                int abstand = Math.max(o.mindestabstand(), t.wegMin());
                int von = t.von().getHour() * 60 + t.von().getMinute();
                int bis = t.bis().getHour() * 60 + t.bis().getMinute();
                boolean davor = e.startMinute() + e.dauerMinuten() + abstand <= von;
                boolean danach = e.startMinute() >= bis + abstand;
                assertThat(davor || danach).as("Einheit " + e + " zu nah an " + t).isTrue();
            }
        }
    }

    @Test
    void dieKontrolleEinSechsLpModulMitZielNerdWirdBeiStandardoptionenZuHundertProzentAbgedeckt() {
        ModulEingabe m = new ModulEingabe(1, "M", 6, HEUTE.plusWeeks(15), true, null, Lernstufe.NERD, 0, 0);
        var e = LernplanAnalyse.analysiere(new Eingabe(HEUTE, HEUTE, List.of(m), List.of(), LernOptionen.standard()));
        assertThat(e.module().get(0).zielMin()).isEqualTo(70 * 60);
        assertThat(e.module().get(0).abdeckungProzent()).isEqualTo(100);
    }

    @Test
    void dieWegzeitHatKlareGrenzen() {
        assertThat(Wegzeit.pruefe(null)).isEqualTo(Wegzeit.Art.OK);
        assertThat(Wegzeit.pruefe(0)).isEqualTo(Wegzeit.Art.OK);
        assertThat(Wegzeit.pruefe(120)).isEqualTo(Wegzeit.Art.OK);
        assertThat(Wegzeit.pruefe(121)).isEqualTo(Wegzeit.Art.UNGEWOEHNLICH);
        assertThat(Wegzeit.pruefe(240)).isEqualTo(Wegzeit.Art.UNGEWOEHNLICH);
        assertThat(Wegzeit.pruefe(241)).isEqualTo(Wegzeit.Art.UNMOEGLICH);
        assertThat(Wegzeit.pruefe(-5)).isEqualTo(Wegzeit.Art.UNMOEGLICH);
        assertThat(Wegzeit.auswahl()).startsWith(0, 5, 10).endsWith(115, 120).hasSize(25);
    }

    @Test
    void beispielrechnungDerKapazitaet() {
        // Ausgabe für die Beschreibung (erfundene Daten): drei Module 6/6/3 LP mit Ziel Rookie, Boss, Nerd und fünf Module in zwei Wochen
        LocalDate p1 = HEUTE.plusWeeks(10);
        LocalDate p2 = HEUTE.plusWeeks(11);
        LocalDate p3 = HEUTE.plusWeeks(13);
        StringBuilder ausgabe = new StringBuilder("\nBEISPIEL Ziel | Modul | Ziel h | Abdeckung\n");
        LernOptionen o = LernOptionen.standard();
        for (Lernstufe ziel : Lernstufe.values()) {
            var e = LernplanAnalyse.analysiere(new Eingabe(HEUTE, HEUTE, List.of(
                    new ModulEingabe(1, "6 LP", 6, p1, true, null, ziel, 0, 0), new ModulEingabe(2, "6 LP", 6, p2, true, null, ziel, 0, 0),
                    new ModulEingabe(3, "3 LP", 3, p3, true, null, ziel, 0, 0)), List.of(), o));
            e.module().forEach(m -> ausgabe.append("BEISPIEL ").append(ziel.getAnzeigename()).append(" | ").append(m.lp()).append(" LP | ")
                    .append(m.zielMin() / 60).append(" h | ").append(m.abdeckungProzent()).append(" %\n"));
        }
        var fuenf = LernplanAnalyse.analysiere(new Eingabe(HEUTE, HEUTE, List.of(
                new ModulEingabe(1, "a", 6, HEUTE.plusDays(14), true, null, Lernstufe.BOSS, 0, 0),
                new ModulEingabe(2, "b", 6, HEUTE.plusDays(14), true, null, Lernstufe.BOSS, 0, 0),
                new ModulEingabe(3, "c", 6, HEUTE.plusDays(15), true, null, Lernstufe.BOSS, 0, 0),
                new ModulEingabe(4, "d", 6, HEUTE.plusDays(16), true, null, Lernstufe.BOSS, 0, 0),
                new ModulEingabe(5, "e", 6, HEUTE.plusDays(17), true, null, Lernstufe.BOSS, 0, 0)), List.of(), o));
        ausgabe.append("BEISPIEL 5 x 6 LP in 2 Wochen: Abdeckung ").append(fuenf.bericht().abdeckungProzent()).append(" %, fehlt ")
                .append(fuenf.bericht().fehltMin() / 60).append(" h\n");
        System.out.println(ausgabe);
        assertThat(fuenf.module()).hasSize(5);
    }
}
