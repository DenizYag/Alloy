package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Belegt;
import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.LernplanAnalyse.Eingabe;
import de.studienplaner.service.LernplanAnalyse.Ergebnis;
import de.studienplaner.service.LernplanAnalyse.ModulEingabe;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Uhrzeiten des Vorschlags: Einheiten liegen im Lernzeitfenster, ohne Überschneidung mit Terminen und untereinander. */
class LernplanEinheitenTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 1, 18);
    private static final LocalDate PRUEFUNG_A = LocalDate.of(2027, 2, 10);
    private static final LocalDate PRUEFUNG_B = LocalDate.of(2027, 2, 12);

    private static List<ModulEingabe> module() {
        return List.of(new ModulEingabe(1, "A", 6, PRUEFUNG_A, true, null, Lernstufe.BOSS, 0, 0),
                new ModulEingabe(2, "B", 6, PRUEFUNG_B, true, null, Lernstufe.BOSS, 0, 0));
    }

    /** Termine mit Lücken: jeden Tag 10:30 bis 12:15 und montags eine Arbeit von 14:00 bis 18:30. */
    private static List<Belegt> belegt() {
        List<Belegt> liste = new ArrayList<>();
        for (LocalDate tag = HEUTE; tag.isBefore(PRUEFUNG_B); tag = tag.plusDays(1)) {
            liste.add(new Belegt(tag, LocalTime.of(10, 30), LocalTime.of(12, 15)));
            if (tag.getDayOfWeek() == java.time.DayOfWeek.MONDAY) {
                liste.add(new Belegt(tag, LocalTime.of(14, 0), LocalTime.of(18, 30)));
            }
        }
        return liste;
    }

    private static Ergebnis rechne(LernOptionen o, List<Belegt> belegt) {
        return LernplanAnalyse.analysiere(new Eingabe(HEUTE, HEUTE, module(), belegt, o));
    }

    private static int von(Einheit e) {
        return e.startMinute();
    }

    private static int bis(Einheit e) {
        return e.startMinute() + e.dauerMinuten();
    }

    @Test
    void keineEinheitUeberschneidetEinenTerminOderEineAndereEinheitUndAlleLiegenImLernzeitfenster() {
        LernOptionen o = LernOptionen.standard();
        Ergebnis e = rechne(o, belegt());
        assertThat(e.einheiten()).isNotEmpty();
        for (Einheit a : e.einheiten()) {
            assertThat(von(a)).as("Fenster Beginn").isGreaterThanOrEqualTo(o.fensterBeginn() * 60);
            assertThat(bis(a)).as("Fenster Ende").isLessThanOrEqualTo(o.fensterEnde() * 60);
            assertThat(a.dauerMinuten()).isEqualTo(o.einheitMinuten());
            for (Belegt b : belegt()) {
                if (b.datum().equals(a.datum())) {
                    boolean ueberschneidet = von(a) < b.bis().getHour() * 60 + b.bis().getMinute()
                            && bis(a) > b.von().getHour() * 60 + b.von().getMinute();
                    assertThat(ueberschneidet).as(a + " gegen " + b).isFalse();
                }
            }
            for (Einheit b : e.einheiten()) {
                if (a != b && a.datum().equals(b.datum())) {
                    assertThat(von(a) < bis(b) && bis(a) > von(b)).as(a + " gegen " + b).isFalse();
                }
            }
        }
    }

    @Test
    void dasTageslimitDieModulZahlProTagUndDerPruefungstagWerdenEingehalten() {
        LernOptionen o = LernOptionen.standard();
        Ergebnis e = rechne(o, belegt());
        Map<LocalDate, Integer> proTag = e.einheiten().stream()
                .collect(Collectors.groupingBy(Einheit::datum, Collectors.summingInt(Einheit::dauerMinuten)));
        proTag.values().forEach(min -> assertThat(min).isLessThanOrEqualTo(o.tageslimitMinuten()));
        Map<LocalDate, Long> module = e.einheiten().stream().collect(Collectors.groupingBy(Einheit::datum,
                Collectors.mapping(Einheit::modulId, Collectors.collectingAndThen(Collectors.toSet(), java.util.Set::size))))
                .entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, x -> (long) x.getValue()));
        module.values().forEach(n -> assertThat(n).isLessThanOrEqualTo(o.maxModuleProTag()));
        assertThat(e.einheiten().stream().filter(x -> x.modulId() == 1 && !x.datum().isBefore(PRUEFUNG_A))).as("Prüfungstag A").isEmpty();
        assertThat(e.einheiten().stream().filter(x -> x.modulId() == 2 && !x.datum().isBefore(PRUEFUNG_B))).as("Prüfungstag B").isEmpty();
    }

    @Test
    void dieSummeJeModulEntsprichtDenGeplantenStundenDerAnalyseUndGleicheEingabeGleichenPlan() {
        LernOptionen o = LernOptionen.standard();
        Ergebnis e = rechne(o, belegt());
        for (var m : e.module()) {
            int summe = e.einheiten().stream().filter(x -> x.modulId() == m.id()).mapToInt(Einheit::dauerMinuten).sum();
            assertThat(summe).as(m.name()).isEqualTo(m.planbarMin());
            assertThat(m.tage().values().stream().mapToInt(Integer::intValue).sum()).isEqualTo(m.planbarMin());
        }
        assertThat(rechne(o, belegt())).isEqualTo(e);
        assertThat(e.einheiten()).isSortedAccordingTo(java.util.Comparator.comparing(Einheit::datum).thenComparingInt(Einheit::startMinute));
    }

    @Test
    void eineEinheitPasstNurInEineZusammenhaengendeLueckeNichtInDieSummeVieler() {
        // Fenster 9 bis 12, belegt 9:50 bis 10:10 und 10:50 bis 11:10: frei sind drei Lücken unter 60 Minuten (zusammen 100 Minuten)
        LernOptionen o = new LernOptionen(4, 6, 3, 9, 12, 0, Lernstufe.BOSS, 60);
        LocalDate tag = HEUTE.plusDays(2);
        List<Belegt> belegt = List.of(new Belegt(tag, LocalTime.of(9, 50), LocalTime.of(10, 10)),
                new Belegt(tag, LocalTime.of(10, 50), LocalTime.of(11, 10)));
        assertThat(LernplanAnalyse.slot(tag, o, belegt, null, 60)).as("keine Lücke von 60 Minuten").isEqualTo(-1);
        assertThat(LernplanAnalyse.slot(tag, o, belegt, null, 30)).as("frühester freier Platz").isEqualTo(9 * 60);
        assertThat(LernplanAnalyse.slot(tag, o, List.of(), null, 60)).isEqualTo(9 * 60);
        assertThat(LernplanAnalyse.slot(tag, o, List.of(new Belegt(tag, LocalTime.of(8, 0), LocalTime.of(10, 30))), null, 60))
                .as("nach dem Termin").isEqualTo(10 * 60 + 30);
        assertThat(LernplanAnalyse.slot(tag, o, List.of(new Belegt(tag, LocalTime.of(8, 0), LocalTime.of(11, 30))), null, 60)).isEqualTo(-1);
    }

    @Test
    void dieZeitDerEinheitFolgtDerEinheitsdauerUndDenLernfreienTagenOhneEinheit() {
        LernOptionen o = new LernOptionen(4, 6, 3, 9, 20, (1 << 5) | (1 << 6), Lernstufe.BOSS, 90);
        Ergebnis e = rechne(o, List.of());
        assertThat(e.einheiten()).isNotEmpty().allSatisfy(x -> {
            assertThat(x.dauerMinuten()).isEqualTo(90);
            assertThat(x.datum().getDayOfWeek()).isNotIn(java.time.DayOfWeek.SATURDAY, java.time.DayOfWeek.SUNDAY);
            assertThat(x.ende()).isAfter(x.beginn());
        });
        assertThat(e.einheiten().get(0).beginn()).isEqualTo(LocalTime.of(9, 0));
    }
}
