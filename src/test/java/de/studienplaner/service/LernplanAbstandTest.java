package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Belegt;
import de.studienplaner.service.LernplanAnalyse.Eingabe;
import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.LernplanAnalyse.Gelegt;
import de.studienplaner.service.LernplanAnalyse.ModulEingabe;
import de.studienplaner.service.LernplanAnalyse.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Arbeitsabstand, Pausen zwischen den Modulen eines Tages und Grenzen je Modul und Tag (rein, erfundene Daten). */
class LernplanAbstandTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 1, 25);
    private static final LocalDate TAG = LocalDate.of(2027, 2, 3);

    /** Fenster 8 bis 20 Uhr, Einheiten von 45 Minuten, höchstens 3 Module, 2 Einheiten pro Modul und Tag. */
    private static LernOptionen optionen() {
        return new LernOptionen(4, 6, 3, 8, 20, 0, Lernstufe.BOSS, 45, 2);
    }

    private static LernOptionen ab9() {
        return new LernOptionen(4, 6, 3, 9, 20, 0, Lernstufe.BOSS, 45, 2);
    }

    private static Belegt arbeit(int vonH, int bisH, int weg) {
        return new Belegt(TAG, LocalTime.of(vonH, 0), LocalTime.of(bisH, 0), weg, true, false);
    }

    /** Ein Tag mit schon gelegten Einheiten (Modul-Nummer, Beginn in Minuten), je 45 Minuten, in der Reihenfolge der Angabe. */
    private static Tag tag(int[]... einheiten) {
        Tag t = new Tag();
        for (int[] e : einheiten) {
            t.gelegt.add(new Gelegt(e[0], e[1], 45));
            t.proModul.merge((long) e[0], 45, Integer::sum);
        }
        return t;
    }

    private static int slot(List<Belegt> belegt, Tag tag, long modul, LernOptionen o) {
        return LernplanAnalyse.slot(TAG, o, belegt, tag, o.einheitMinuten(), modul);
    }

    @Test
    void beiDerArbeitGiltMindestens60MinutenAbstandVorUndNachDemEinsatz() {
        // Arbeit 10:00 bis 11:00: vor dem Einsatz passt 8:00 bis 8:45 (endet vor 9:00), nach dem Einsatz ab 12:00
        List<Belegt> a = List.of(arbeit(10, 11, 0));
        assertThat(slot(a, null, 1, optionen())).isEqualTo(8 * 60);
        assertThat(slot(a, null, 1, ab9())).as("ab 9 Uhr passt davor nichts mehr").isEqualTo(12 * 60);
    }

    @Test
    void beiDerArbeitGiltDerWegWennErLaengerIstAls60Minuten() {
        assertThat(slot(List.of(arbeit(10, 11, 90)), null, 1, ab9())).as("11:00 + 90 Minuten Weg").isEqualTo(12 * 60 + 30);
        assertThat(slot(List.of(arbeit(10, 11, 30)), null, 1, ab9())).as("kürzerer Weg: es bleiben 60 Minuten").isEqualTo(12 * 60);
        // Weg 90: gesperrt ab 8:30, 8:00 bis 8:45 passt nicht mehr
        assertThat(slot(List.of(arbeit(10, 11, 90)), null, 1, optionen())).isEqualTo(12 * 60 + 30);
    }

    @Test
    void einAndererTerminBrauchtKeinenAbstandUndEinLernfreierTagSperrtAlles() {
        List<Belegt> termin = List.of(new Belegt(TAG, LocalTime.of(9, 0), LocalTime.of(10, 0)));
        assertThat(slot(termin, null, 1, ab9())).as("direkt nach dem Termin").isEqualTo(10 * 60);
        assertThat(slot(List.of(Belegt.ganzerTag(TAG)), null, 1, optionen())).isEqualTo(-1);
    }

    @Test
    void zwischenZweiEinheitenDesselbenModulsLiegen30Minuten() {
        assertThat(slot(List.of(), tag(new int[]{1, 480}), 1, optionen())).isEqualTo(8 * 60 + 45 + 30);
    }

    @Test
    void dasZweiteModulBraucht60MinutenAbstand() {
        assertThat(slot(List.of(), tag(new int[]{1, 480}), 2, optionen())).isEqualTo(8 * 60 + 45 + 60);
    }

    @Test
    void dasDritteModulBraucht180MinutenAbstand() {
        // Modul 1 um 8:00 bis 8:45, Modul 2 um 9:45 bis 10:30: Modul 3 frühestens 10:30 + 3 Stunden
        Tag t = tag(new int[]{1, 480}, new int[]{2, 585});
        assertThat(slot(List.of(), t, 3, optionen())).isEqualTo(10 * 60 + 30 + 180);
        // das zweite Modul schließt mit 30 Minuten an sich selbst an
        assertThat(slot(List.of(), t, 2, optionen())).isEqualTo(10 * 60 + 30 + 30);
    }

    @Test
    void einTerminMitPausenFlagSenktDenAbstandZumNaechstenModulAuf60Minuten() {
        Tag t = tag(new int[]{1, 480}, new int[]{2, 600});
        int ohne = slot(List.of(), t, 3, optionen());
        assertThat(ohne).isEqualTo(10 * 60 + 45 + 180);
        List<Belegt> flag = List.of(new Belegt(TAG, LocalTime.of(11, 0), LocalTime.of(11, 15), 0, false, true));
        assertThat(slot(flag, t, 3, optionen())).as("Flag-Termin 11:00 bis 11:15 liegt zwischen den Modulen").isEqualTo(10 * 60 + 45 + 60);
        List<Belegt> normal = List.of(new Belegt(TAG, LocalTime.of(11, 0), LocalTime.of(11, 15)));
        assertThat(slot(normal, t, 3, optionen())).as("ohne Flag bleibt es bei 180 Minuten").isEqualTo(ohne);
    }

    @Test
    void dieArtenSetzenDasPausenFlagJetztNoch() {
        for (de.studienplaner.model.KalenderArt art : de.studienplaner.model.KalenderArt.values()) {
            // Block H: Sport ist die erste Art, die als Pause zählt
            assertThat(art.zaehltAlsPause()).as(art.name()).isEqualTo(art == de.studienplaner.model.KalenderArt.SPORT);
        }
    }

    private static List<Einheit> amTag(LernOptionen o, List<ModulEingabe> module) {
        return LernplanAnalyse.analysiere(new Eingabe(TAG.minusDays(1), TAG.minusDays(1), module, List.of(), o)).einheiten()
                .stream().filter(e -> e.datum().equals(TAG)).sorted(Comparator.comparingInt(Einheit::startMinute)).toList();
    }

    private static ModulEingabe modul(long id) {
        return new ModulEingabe(id, "M" + id, 12, TAG.plusDays(1), true, null, Lernstufe.NERD, 0, 0);
    }

    private static Map<LocalDate, Long> moduleProTag(LernplanAnalyse.Ergebnis e) {
        return e.einheiten().stream().collect(Collectors.groupingBy(Einheit::datum,
                Collectors.collectingAndThen(Collectors.mapping(Einheit::modulId, Collectors.toSet()), s -> (long) s.size())));
    }

    @Test
    void jeModulUndTagLiegenHoechstensSoVieleEinheitenWieEingestellt() {
        for (int n = 1; n <= 5; n++) {
            LernOptionen o = new LernOptionen(4, 12, 3, 8, 20, 0, Lernstufe.NERD, 45, n);
            List<Einheit> an = amTag(o, List.of(modul(1)));
            assertThat(an).as("Einheiten pro Modul und Tag " + n).hasSize(n);
            for (int i = 1; i < an.size(); i++) {
                assertThat(an.get(i).startMinute() - (an.get(i - 1).startMinute() + an.get(i - 1).dauerMinuten()))
                        .as("30 Minuten Pause im gleichen Modul").isGreaterThanOrEqualTo(30);
            }
        }
    }

    @Test
    void einDrittesModulKommtNurBeiOptionDreiUndVerfehltemZiel() {
        List<ModulEingabe> drei = List.of(modul(1), modul(2), modul(3));
        LernOptionen zwei = new LernOptionen(4, 12, 2, 8, 20, 0, Lernstufe.NERD, 45, 2);
        var ohneDrittes = LernplanAnalyse.analysiere(new Eingabe(TAG.minusDays(1), TAG.minusDays(1), drei, List.of(), zwei));
        assertThat(moduleProTag(ohneDrittes).values()).allMatch(n -> n <= 2);
        var mitDrittem = LernplanAnalyse.analysiere(new Eingabe(TAG.minusDays(1), TAG.minusDays(1), drei, List.of(), zwei.mitMaxModule(3)));
        assertThat(moduleProTag(mitDrittem).values()).as("Ziel verfehlt: ein drittes Modul kommt dazu").contains(3L);
        // reicht das Ziel mit zwei Modulen, bleibt es bei zwei
        var klein = LernplanAnalyse.analysiere(new Eingabe(TAG.minusDays(1), TAG.minusDays(1), List.of(
                new ModulEingabe(1, "a", 1, TAG.plusDays(1), true, 1, Lernstufe.ROOKIE, 0, 0),
                new ModulEingabe(2, "b", 1, TAG.plusDays(1), true, 1, Lernstufe.ROOKIE, 0, 0),
                new ModulEingabe(3, "c", 1, TAG.plusDays(1), true, 1, Lernstufe.ROOKIE, 0, 0)), List.of(),
                zwei.mitMaxModule(3).mitEinheitenProModulTag(5)));
        assertThat(klein.bericht().abdeckungProzent()).isEqualTo(100);
        assertThat(moduleProTag(klein).values()).allMatch(n -> n <= 2);
    }

    @Test
    void dasLernzeitfensterBleibtHart() {
        // Fenster 8 bis 11, Einheiten von 60 Minuten: 8:00 bis 9:00 und 9:30 bis 10:30 passen, eine dritte nicht
        LernOptionen o = new LernOptionen(4, 12, 3, 8, 11, 0, Lernstufe.NERD, 60, 5);
        List<Einheit> an = amTag(o, List.of(modul(1)));
        assertThat(an).hasSize(2);
        assertThat(an).allSatisfy(e -> assertThat(e.startMinute() + e.dauerMinuten()).isLessThanOrEqualTo(11 * 60));
    }

    @Test
    void abstaendeZaehlenNichtInsTageslimit() {
        // Tageslimit 2 h: genau zwei Einheiten zu je 1 h passen trotz 30 Minuten Pause dazwischen
        LernOptionen o = new LernOptionen(4, 2, 3, 8, 20, 0, Lernstufe.NERD, 60, 5);
        assertThat(amTag(o, List.of(modul(1)))).hasSize(2);
    }

    @Test
    void dieVerteilungIstDeterministischUndKeineEinheitBeruehrtEinenEinsatz() {
        List<Belegt> belegt = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            belegt.add(new Belegt(HEUTE.plusDays(i), LocalTime.of(10, 0), LocalTime.of(12, 0), i % 2 == 0 ? 90 : 0, true, false));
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
                int abstand = Math.max(60, t.wegMin());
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
