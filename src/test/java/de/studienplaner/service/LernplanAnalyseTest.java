package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Belegt;
import de.studienplaner.service.LernplanAnalyse.Eingabe;
import de.studienplaner.service.LernplanAnalyse.Ergebnis;
import de.studienplaner.service.LernplanAnalyse.ModulEingabe;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.LernplanAnalyse.Zustand;
import de.studienplaner.service.Lernstufenbewertung.Stufe;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Analyse-Logik des Lernplaners mit erfundenen Modulen und festem "heute" (Montag, 2. November 2026). */
class LernplanAnalyseTest {

    static final LocalDate HEUTE = LocalDate.of(2026, 11, 2);
    /** Die Verteilungstests rechnen mit Einheiten von einer Stunde; der echte Standard (2 h) hat eigene Tests am Ende. */
    static final LernOptionen STANDARD = LernOptionen.standard().mitEinheit(60);

    static ModulEingabe modul(long id, int lp, LocalDate pruefung, Lernstufe ziel) {
        return new ModulEingabe(id, "Modul " + id, lp, pruefung, true, null, ziel, 0, 0);
    }

    static Ergebnis analyse(LernOptionen o, List<Belegt> belegt, ModulEingabe... module) {
        return LernplanAnalyse.analysiere(new Eingabe(HEUTE, HEUTE, List.of(module), belegt, o));
    }

    // ------------------------------------------------------------------ Stufen

    @Test
    void stufenFuerSechsLpMitDenKontrollwerten() {
        // 6 LP: Rookie 40 h, Boss 56 h, Nerd 70 h (Lernrhythmen 20, 28, 35 Einheiten zu 2 h)
        Map<Integer, Stufe> erwartet = Map.of(0, Stufe.NICHT_GEPLANT, 39, Stufe.LUECKE, 40, Stufe.ROOKIE, 41, Stufe.BOSS,
                56, Stufe.BOSS, 57, Stufe.NERD, 70, Stufe.NERD, 71, Stufe.MEHR_ALS_NERD);
        erwartet.forEach((stunden, stufe) -> assertThat(Lernstufenbewertung.bewerte(stunden * 60L, 6)).as(stunden + " h").isEqualTo(stufe));
        assertThat(Lernstufenbewertung.bewerte(100, 0)).as("ohne LP").isEqualTo(Stufe.NICHT_GEPLANT);
    }

    @Test
    void ohneLpGibtEsKeinePlanungUndEinEigenerLernaufwandErsetztDieZielzeit() {
        Ergebnis ohneLp = analyse(STANDARD, List.of(), modul(1, 0, LocalDate.of(2027, 2, 10), Lernstufe.BOSS));
        assertThat(ohneLp.module().get(0).zustand()).isEqualTo(Zustand.OHNE_LP);
        assertThat(ohneLp.module().get(0).tage()).isEmpty();
        assertThat(ohneLp.module().get(0).zielMin()).isZero();

        assertThat(Lernstufenbewertung.zielMinuten(6, Lernstufe.BOSS, null)).isEqualTo(56 * 60);
        assertThat(Lernstufenbewertung.zielMinuten(6, Lernstufe.NERD, 40)).as("Eigener Wert ersetzt").isEqualTo(40 * 60);
        Ergebnis eigen = analyse(STANDARD, List.of(), new ModulEingabe(1, "M", 6, LocalDate.of(2027, 2, 10), true, 40, Lernstufe.NERD, 0, 0));
        assertThat(eigen.module().get(0).zielMin()).isEqualTo(2400);
    }

    @Test
    void ohnePruefungstermineKeineRechnung() {
        Ergebnis e = analyse(STANDARD, List.of(), modul(1, 6, null, Lernstufe.BOSS));
        assertThat(e.module().get(0).zustand()).isEqualTo(Zustand.OHNE_TERMIN);
        assertThat(e.module().get(0).warnungen()).containsExactly(LernplanText.WARN_OHNE_TERMIN);
    }

    // ------------------------------------------------------------------ Spannen und Abstand

    @Test
    void spannenFuerDieKontrollzeilen() {
        assertThat(Einheitenspanne.von(3)).isEqualTo(new Einheitenspanne(1, 2));
        assertThat(Einheitenspanne.von(4)).isEqualTo(new Einheitenspanne(1, 2));
        assertThat(Einheitenspanne.von(6)).isEqualTo(new Einheitenspanne(2, 3));
        assertThat(Einheitenspanne.von(8)).isEqualTo(new Einheitenspanne(3, 4));
        assertThat(Einheitenspanne.von(9)).isEqualTo(new Einheitenspanne(3, 4));
        assertThat(Einheitenspanne.von(12)).as("nächstliegende Zeile").isEqualTo(new Einheitenspanne(3, 4));
        assertThat(Einheitenspanne.von(5)).as("gleicher Abstand: die kleinere Zeile").isEqualTo(new Einheitenspanne(1, 2));
    }

    @Test
    void abstandsregelIstZyklischUndBegrenztDieLerntage() {
        assertThat(Abstandsregel.erlaubt(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))).isTrue();
        assertThat(Abstandsregel.erlaubt(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY, DayOfWeek.SUNDAY))).isFalse();
        assertThat(Abstandsregel.erlaubt(EnumSet.of(DayOfWeek.SUNDAY, DayOfWeek.MONDAY))).as("So und Mo sind Nachbarn").isFalse();
        assertThat(Abstandsregel.erlaubt(EnumSet.of(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY))).isFalse();
        assertThat(Abstandsregel.erlaubt(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))).isTrue();
    }

    @Test
    void inDerSemesterphaseLiegenDieLerntageEinerWocheNieDirektHintereinander() {
        Ergebnis e = analyse(STANDARD, List.of(), modul(1, 6, LocalDate.of(2027, 3, 31), Lernstufe.BOSS));
        ModulErgebnis m = e.module().get(0);
        LocalDate intensivStart = LocalDate.of(2027, 3, 31).minusWeeks(4);
        Map<LocalDate, java.util.Set<DayOfWeek>> proWoche = m.tage().keySet().stream().filter(d -> d.isBefore(intensivStart))
                .collect(Collectors.groupingBy(d -> d.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                        Collectors.mapping(LocalDate::getDayOfWeek, Collectors.toCollection(() -> EnumSet.noneOf(DayOfWeek.class)))));
        assertThat(proWoche).isNotEmpty();
        proWoche.values().forEach(tage -> assertThat(Abstandsregel.erlaubt(tage)).as(tage.toString()).isTrue());
        // 6 LP: 2 bis 3 Einheiten pro Woche in der Semesterphase
        Map<LocalDate, Integer> einheiten = m.tage().entrySet().stream().filter(x -> x.getKey().isBefore(intensivStart))
                .collect(Collectors.groupingBy(x -> x.getKey().with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                        Collectors.summingInt(x -> x.getValue() / 60)));
        einheiten.values().forEach(n -> assertThat(n).isBetween(2, 3));
    }

    // ------------------------------------------------------------------ Verteilung

    @Test
    void gleicheEingabeGleicherPlan() {
        ModulEingabe a = modul(1, 6, LocalDate.of(2027, 2, 10), Lernstufe.BOSS);
        ModulEingabe b = modul(2, 6, LocalDate.of(2027, 2, 20), Lernstufe.NERD);
        assertThat(analyse(STANDARD, List.of(), a, b)).isEqualTo(analyse(STANDARD, List.of(), b, a));
    }

    @Test
    void dasTageslimitWirdNieUeberschrittenUndNichtUeberDasZielHinausGeplant() {
        Ergebnis e = analyse(STANDARD, List.of(),
                modul(1, 6, LocalDate.of(2027, 1, 20), Lernstufe.NERD), modul(2, 6, LocalDate.of(2027, 1, 22), Lernstufe.NERD),
                modul(3, 9, LocalDate.of(2027, 1, 25), Lernstufe.NERD), modul(4, 6, LocalDate.of(2027, 1, 27), Lernstufe.NERD));
        Map<LocalDate, Integer> proTag = e.module().stream().flatMap(m -> m.tage().entrySet().stream())
                .collect(Collectors.groupingBy(Map.Entry::getKey, Collectors.summingInt(Map.Entry::getValue)));
        proTag.values().forEach(min -> assertThat(min).isLessThanOrEqualTo(STANDARD.tageslimitMinuten()));
        e.module().forEach(m -> {
            assertThat(m.gesamtMin()).as(m.name()).isLessThanOrEqualTo(m.zielMin() + STANDARD.einheitMinuten() - 1);
            assertThat(m.tage().values().stream().mapToInt(Integer::intValue).sum()).isEqualTo(m.planbarMin());
        });
        // höchstens 3 Module pro Tag
        proTag.keySet().forEach(tag -> assertThat(e.module().stream().filter(m -> m.tage().containsKey(tag)).count()).isLessThanOrEqualTo(3));
    }

    @Test
    void amPruefungstagGibtEsKeineEinheitDesModulsUndKeineAmLernfreienTag() {
        LocalDate pruefung = LocalDate.of(2027, 2, 10);
        int maskeSamstagSonntag = (1 << 5) | (1 << 6);
        LernOptionen frei = new LernOptionen(4, 6, 3, 9, 20, maskeSamstagSonntag, Lernstufe.BOSS, 60);
        Ergebnis e = analyse(frei, List.of(), modul(1, 6, pruefung, Lernstufe.NERD));
        assertThat(e.module().get(0).tage()).doesNotContainKey(pruefung);
        e.module().get(0).tage().keySet().forEach(d -> assertThat(d.getDayOfWeek()).isNotIn(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY));
    }

    @Test
    void beiZweiPruefungenBekommtDiefruehereDieGemeinsamenTage() {
        // Beide Module brauchen in den letzten Tagen mehr, als das Limit hergibt: Die frühere Prüfung wird zuerst verteilt.
        LernOptionen eng = new LernOptionen(4, 2, 3, 9, 20, 0, Lernstufe.BOSS, 60);
        LocalDate frueh = LocalDate.of(2027, 2, 10);
        LocalDate spaet = LocalDate.of(2027, 2, 20);
        Ergebnis e = analyse(eng, List.of(), modul(1, 6, frueh, Lernstufe.NERD), modul(2, 6, spaet, Lernstufe.NERD));
        ModulErgebnis a = e.module().get(0);
        ModulErgebnis b = e.module().get(1);
        for (LocalDate tag = frueh.minusDays(1); tag.isAfter(frueh.minusDays(8)); tag = tag.minusDays(1)) {
            if (b.tage().containsKey(tag)) {
                assertThat(a.tage().getOrDefault(tag, 0)).as("gemeinsamer Tag " + tag).isGreaterThan(0);
            }
        }
        assertThat(a.gesamtMin()).isGreaterThanOrEqualTo(b.gesamtMin() - 1);
    }

    @Test
    void belegteZeitenUndArbeitseinsaetzeVerkleinernDasFenster() {
        LocalDate tag = LocalDate.of(2027, 1, 12);
        assertThat(LernplanAnalyse.freieMinuten(tag, STANDARD, List.of())).isEqualTo(11 * 60);
        List<Belegt> belegt = List.of(new Belegt(tag, LocalTime.of(8, 0), LocalTime.of(10, 30)),
                new Belegt(tag, LocalTime.of(10, 0), LocalTime.of(12, 0)), new Belegt(tag, LocalTime.of(18, 0), LocalTime.of(22, 0)),
                new Belegt(tag.plusDays(1), LocalTime.of(9, 0), LocalTime.of(10, 0)));
        // 9:00-12:00 (überlappend, nur einmal) und 18:00-20:00 sind belegt
        assertThat(LernplanAnalyse.freieMinuten(tag, STANDARD, belegt)).isEqualTo(11 * 60 - 180 - 120);

        // ganzer Tag belegt: keine Einheit an diesem Tag
        List<Belegt> voll = List.of(new Belegt(LocalDate.of(2027, 2, 9), LocalTime.of(8, 0), LocalTime.of(22, 0)));
        Ergebnis e = analyse(STANDARD, voll, modul(1, 6, LocalDate.of(2027, 2, 10), Lernstufe.NERD));
        assertThat(e.module().get(0).tage()).doesNotContainKey(LocalDate.of(2027, 2, 9));
    }

    @Test
    void moduleOhneKlausurWerdenGleichmaessigBisZurAbgabeVerteiltOhneIntensivphase() {
        LocalDate abgabe = LocalDate.of(2027, 1, 29);
        ModulEingabe referat = new ModulEingabe(1, "Referat", 6, abgabe, false, null, Lernstufe.ROOKIE, 0, 0);
        ModulErgebnis m = analyse(STANDARD, List.of(), referat).module().get(0);
        assertThat(m.tage()).isNotEmpty();
        assertThat(m.tage().values()).allMatch(min -> min <= 60 * 2);
        assertThat(m.warnungen()).contains(LernplanText.OHNE_KLAUSUR_HINWEIS);
        // gleichmäßig: in jeder Woche mit freien Tagen höchstens die Obergrenze der Spanne
        Map<LocalDate, Integer> proWoche = m.tage().entrySet().stream().collect(Collectors.groupingBy(
                x -> x.getKey().with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                Collectors.summingInt(x -> x.getValue() / 60)));
        proWoche.values().forEach(n -> assertThat(n).isLessThanOrEqualTo(3));
    }

    @Test
    void eineDoppeleinheitEntstehtBeiVierEinheitenAufDreiLerntagen() {
        LernOptionen o = STANDARD;
        // 9 LP bis zum Nerd-Ziel bei kurzer Semesterphase: pro Woche 4 Einheiten auf höchstens 3 Tagen
        Ergebnis e = analyse(o.mitIntensivWochen(2), List.of(), modul(1, 9, LocalDate.of(2026, 12, 21), Lernstufe.NERD));
        ModulErgebnis m = e.module().get(0);
        LocalDate intensivStart = LocalDate.of(2026, 12, 21).minusWeeks(2);
        assertThat(m.tage().entrySet().stream().filter(x -> x.getKey().isBefore(intensivStart)).anyMatch(x -> x.getValue() >= 120)).isTrue();
    }

    @Test
    void rueckstandIstGeplantVorHeuteMinusErledigt() {
        List<Rueckstand.Einheit> einheiten = List.of(new Rueckstand.Einheit(HEUTE.minusDays(3), 60, true),
                new Rueckstand.Einheit(HEUTE.minusDays(2), 90, false), new Rueckstand.Einheit(HEUTE.minusDays(1), 60, false),
                new Rueckstand.Einheit(HEUTE, 60, false), new Rueckstand.Einheit(HEUTE.plusDays(2), 60, false));
        assertThat(Rueckstand.minuten(einheiten, HEUTE)).isEqualTo(150);
        assertThat(Rueckstand.minuten(List.of(), HEUTE)).isZero();
    }

    // ------------------------------------------------------------------ Danger-Zone, Bericht

    @Test
    void dangerZoneWennDiePlanungNichtBisRookieReichtOderDiePruefungNaheIst() {
        // 6 LP, Prüfung übermorgen: kaum Zeit, Rookie sind 40 h
        ModulErgebnis nah = analyse(STANDARD, List.of(), modul(1, 6, HEUTE.plusDays(2), Lernstufe.BOSS)).module().get(0);
        assertThat(nah.zustand()).isEqualTo(Zustand.DANGER);
        assertThat(nah.warnungen().get(0)).isEqualTo("Bis zur Prüfung bleibt nicht genug Zeit.");
        // genug Zeit: auf Kurs
        ModulErgebnis gut = analyse(STANDARD.mitEinheit(90), List.of(), modul(1, 6, HEUTE.plusWeeks(16), Lernstufe.BOSS)).module().get(0);
        assertThat(gut.zustand()).isEqualTo(Zustand.AUF_KURS);
        assertThat(gut.abdeckungProzent()).isEqualTo(100);
        // Prüfung in 5 Tagen, fast alles schon erledigt: nicht rot
        ModulEingabe fast = new ModulEingabe(1, "M", 6, HEUTE.plusDays(5), true, null, Lernstufe.BOSS, 50 * 60, 0);
        assertThat(analyse(STANDARD, List.of(), fast).module().get(0).zustand()).isNotEqualTo(Zustand.DANGER);
        // Prüfung in 5 Tagen und weniger als die halbe Rookie-Zeit vorhanden, aber Planung möglich: rot wegen der Nähe
        ModulEingabe wenig = new ModulEingabe(1, "M", 6, HEUTE.plusDays(5), true, null, Lernstufe.ROOKIE, 15 * 60, 0);
        assertThat(analyse(STANDARD.mitTageslimit(12).mitEinheit(90), List.of(), wenig).module().get(0).zustand()).isEqualTo(Zustand.DANGER);
    }

    @Test
    void mehrAlsNerdIstNurEinHinweis() {
        ModulEingabe viel = new ModulEingabe(1, "M", 6, HEUTE.plusWeeks(16), true, null, Lernstufe.NERD, 75 * 60, 0);
        ModulErgebnis m = analyse(STANDARD, List.of(), viel).module().get(0);
        assertThat(m.istStufe()).isEqualTo(Stufe.MEHR_ALS_NERD);
        assertThat(m.zustand()).isEqualTo(Zustand.AUF_KURS);
        assertThat(m.warnungen()).containsExactly(LernplanText.MEHR_ALS_NERD);
    }

    @Test
    void dieMassnahmenHabenEineBerechneteWirkungDieGroessteZuerst() {
        Ergebnis e = fuenfModule();
        assertThat(e.bericht().abdeckungProzent()).isLessThan(100);
        assertThat(e.bericht().massnahmen()).isNotEmpty();
        assertThat(e.bericht().massnahmen()).isSortedAccordingTo((x, y) -> Integer.compare(y.gewinn(), x.gewinn()));
        e.bericht().massnahmen().forEach(m -> {
            assertThat(m.vorher()).isEqualTo(e.bericht().abdeckungProzent());
            assertThat(m.gewinn()).isPositive();
        });
    }

    private static Ergebnis fuenfModule() {
        LocalDate ersteWoche = LocalDate.of(2027, 2, 8);
        return LernplanAnalyse.analysiere(new Eingabe(LocalDate.of(2027, 1, 25), LocalDate.of(2027, 1, 25), Stream.of(0, 2, 3, 4, 5)
                .map(i -> modul(i + 1, 6, ersteWoche.plusDays(i), Lernstufe.BOSS)).toList(), List.of(), STANDARD));
    }

    @Test
    void beispielrechnungDreiModuleUndFuenfModuleInZweiWochen() {
        // Ausgabe für die Beschreibung der Rechnung (erfundene Daten)
        LocalDate p1 = LocalDate.of(2027, 2, 10);
        LocalDate p2 = LocalDate.of(2027, 2, 20);
        LocalDate p3 = LocalDate.of(2027, 3, 5);
        StringBuilder ausgabe = new StringBuilder("\nZiel | Modul | Abdeckung | Ist-Stufe | Warnungen\n");
        for (Lernstufe ziel : Lernstufe.values()) {
            Ergebnis e = analyse(STANDARD, List.of(), modul(1, 6, p1, ziel), modul(2, 6, p2, ziel), modul(3, 3, p3, ziel));
            e.module().forEach(m -> ausgabe.append(ziel.getAnzeigename()).append(" | ").append(m.lp()).append(" LP, ").append(m.pruefung())
                    .append(" | ").append(m.abdeckungProzent()).append(" % | ").append(m.istStufe()).append(" | ").append(m.warnungen())
                    .append('\n'));
            ausgabe.append(ziel.getAnzeigename()).append(" gesamt: ").append(e.bericht().abdeckungProzent()).append(" %\n");
        }
        Ergebnis f = fuenfModule();
        ausgabe.append("5x6 LP: Abdeckung ").append(f.bericht().abdeckungProzent()).append(" %, Tageslimit-Auslastung ")
                .append(f.bericht().limitAuslastungProzent()).append(" %, Tage am Limit ").append(f.bericht().tageAmLimit())
                .append(", fehlt ").append(f.bericht().fehltMin() / 60).append(" h\n");
        f.bericht().massnahmen().forEach(m -> ausgabe.append("  ").append(m.art()).append(": ").append(m.vorher()).append(" -> ")
                .append(m.nachher()).append('\n'));
        f.module().forEach(m -> ausgabe.append("  ").append(m.name()).append(" ").append(m.abdeckungProzent()).append(" % ")
                .append(m.zustand()).append('\n'));
        System.out.println(ausgabe);
        assertThat(f.module()).hasSize(5);
    }

    @Test
    void dieDangerSchwelleLiegtBeiFuenfundachtzigProzentDerRookieZeit() {
        long rookie = 120 * 60L;
        LocalDate heute = HEUTE;
        LocalDate fern = HEUTE.plusWeeks(10);
        assertThat(Lernstufenbewertung.DANGER_SCHWELLE_PROZENT).isEqualTo(85);
        // 84 % (100,8 h) rot, 85 % (102 h) kein Rot, 100 % nichts
        assertThat(Lernstufenbewertung.dangerZone(6048, 6048, rookie, heute, fern)).as("84 %").isTrue();
        assertThat(Lernstufenbewertung.dangerZone(6119, 6119, rookie, heute, fern)).as("gerade unter 85 %").isTrue();
        assertThat(Lernstufenbewertung.dangerZone(6120, 6120, rookie, heute, fern)).as("85 %").isFalse();
        assertThat(Lernstufenbewertung.dangerZone(rookie, rookie, rookie, heute, fern)).as("100 %").isFalse();
        // Prüfung in genau 7 Tagen und weniger als die halbe Rookie-Zeit vorhanden: rot, bei der Hälfte nicht
        assertThat(Lernstufenbewertung.dangerZone(rookie, rookie / 2 - 1, rookie, heute, heute.plusDays(7))).isTrue();
        assertThat(Lernstufenbewertung.dangerZone(rookie, rookie / 2, rookie, heute, heute.plusDays(7))).isFalse();
        assertThat(Lernstufenbewertung.dangerZone(rookie, rookie / 2 - 1, rookie, heute, heute.plusDays(8))).isFalse();
    }

    @Test
    void zwischenFuenfundachtzigUndHundertProzentGibtEsNurEinenHinweisOhneDenDangerSatz() {
        // erledigt 33 h, dazu 3 h planbar (Prüfung in 3 Tagen, Limit 1 h): 90 % der Rookie-Zeit, also Hinweis statt Rot
        ModulEingabe m = new ModulEingabe(1, "M", 6, HEUTE.plusDays(3), true, null, Lernstufe.ROOKIE, 33 * 60, 0);
        ModulErgebnis e = analyse(STANDARD.mitTageslimit(1), List.of(), m).module().get(0);
        // 3 Tage mal 1 h Limit = 3 h planbar: 36 h = 90 % von 40 h
        assertThat(e.gesamtMin()).isEqualTo(36 * 60);
        assertThat(e.zustand()).isEqualTo(Zustand.LUECKE);
        assertThat(e.warnungen()).containsExactly("Es fehlen 4 h bis Rookie.");
        assertThat(String.join(" ", e.warnungen())).doesNotContain("unrealistisch");
        assertThat(LernplanText.fehltBis(3 * 60, Lernstufe.ROOKIE)).isEqualTo("Es fehlen 3 h bis Rookie.");
        assertThat(LernplanText.fehltBis(61, null)).isEqualTo("Es fehlen 2 h bis zu deinem eigenen Wert.");
    }

    @Test
    void einEinzelnesModulBeiFreiemKalenderErreichtRookieUndBossUndMeldetNerdInProzent() {
        LocalDate pruefung = HEUTE.plusWeeks(15);
        for (Lernstufe ziel : List.of(Lernstufe.ROOKIE, Lernstufe.BOSS)) {
            ModulErgebnis m = analyse(STANDARD, List.of(), modul(1, 6, pruefung, ziel)).module().get(0);
            assertThat(m.abdeckungProzent()).as(ziel.getAnzeigename()).isEqualTo(100);
            assertThat(m.zustand()).isEqualTo(Zustand.AUF_KURS);
        }
        ModulErgebnis nerd = analyse(STANDARD, List.of(), modul(1, 6, pruefung, Lernstufe.NERD)).module().get(0);
        assertThat(nerd.abdeckungProzent()).isBetween(90, 100);
        assertThat(nerd.zustand()).isNotEqualTo(Zustand.DANGER);
        // pro Modul und Tag nie mehr als die eingestellten Einheiten (Standard 2), alle Module zusammen nie über dem Tageslimit
        assertThat(nerd.tage().values()).allMatch(min -> min <= STANDARD.einheitenProModulTag() * STANDARD.einheitMinuten());
    }

    @Test
    void mitDemEchtenStandardVonZweiStundenGeltenDieLernrhythmen() {
        LernOptionen echt = LernOptionen.standard();
        assertThat(echt.einheitMinuten()).isEqualTo(120);
        // 9 LP Nerd = 105 h = 53 Einheiten zu 2 h; 6 LP Boss in 15 Wochen bei freiem Kalender: 28 Einheiten, 100 %
        ModulErgebnis boss = LernplanAnalyse.analysiere(new Eingabe(HEUTE, HEUTE, List.of(modul(1, 6, HEUTE.plusWeeks(15), Lernstufe.BOSS)),
                List.of(), echt)).module().get(0);
        assertThat(boss.zielMin()).isEqualTo(56 * 60);
        assertThat(boss.planbarMin()).isEqualTo(56 * 60);
        assertThat(boss.tage().values()).allMatch(min -> min % 120 == 0);
        // Kontrolle: ein 6-LP-Modul mit Ziel Nerd (70 h) in 15 Wochen wird bei freiem Kalender zu 100 % abgedeckt
        ModulErgebnis nerd = LernplanAnalyse.analysiere(new Eingabe(HEUTE, HEUTE, List.of(modul(1, 6, HEUTE.plusWeeks(15), Lernstufe.NERD)),
                List.of(), echt)).module().get(0);
        assertThat(nerd.abdeckungProzent()).isEqualTo(100);
        assertThat(Aufwandsrechnung.einheiten(Aufwandsrechnung.lernminuten(9, Lernstufe.NERD), 120)).isEqualTo(53);
    }
}
