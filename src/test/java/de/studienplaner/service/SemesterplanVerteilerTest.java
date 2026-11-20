package de.studienplaner.service;

import de.studienplaner.service.SemesterplanDaten.GruppeDaten;
import de.studienplaner.service.SemesterplanDaten.ModulPlan;
import de.studienplaner.service.SemesterplanDaten.ZeitDaten;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Erfundene Module A bis F; Semester 3, Zeitraum Oktober bis Januar. */
class SemesterplanVerteilerTest {

    private static final SemesterplanVerteiler.Zeitraum ZEITRAUM = new SemesterplanVerteiler.Zeitraum(LocalDate.of(2026, 10, 19), LocalDate.of(2027, 1, 29));

    private static SemesterplanKandidat k(long id, int lp, boolean pflicht, boolean wahlFrei, Integer regel, String sperre) {
        return new SemesterplanKandidat(id, "Modul " + id, lp, regel, "Bereich", null, pflicht, wahlFrei, 1, sperre);
    }

    private static ZeitDaten zeit(DayOfWeek tag, int von, int bis) {
        return ZeitDaten.aus(new Lehrzeit(tag, LocalTime.of(von, 0), LocalTime.of(bis, 0), ZEITRAUM.von(), ZEITRAUM.bis(), 1));
    }

    private static GruppeDaten gruppe(int nummer, DayOfWeek tag, int von, int bis) {
        GruppeDaten g = new GruppeDaten();
        g.name = "Übung - " + nummer;
        g.nummer = nummer;
        g.zeiten.add(zeit(tag, von, bis));
        return g;
    }

    private static SemesterplanDaten daten(int mindest) {
        SemesterplanDaten d = new SemesterplanDaten();
        d.semester = 3;
        d.mindestLp = mindest;
        d.hoechstensModule = 6;
        return d;
    }

    @Test
    void pflichtmoduleKommenZuerstWahlFreiZuletzt() {
        SemesterplanDaten d = daten(12);
        List<SemesterplanKandidat> k = List.of(k(1, 6, false, true, 1, null), k(2, 6, false, false, 1, null), k(3, 6, true, false, 3, null));
        SemesterplanVerteiler.Ergebnis e = SemesterplanVerteiler.planen(k, d, List.of(), ZEITRAUM, 0, Set.of(), () -> 0);
        assertThat(e.gefunden()).isTrue();
        assertThat(e.wahl()).extracting(SemesterplanVerteiler.Wahl::modulId).containsExactly(3L, 2L);
        assertThat(e.lp()).isEqualTo(12);
    }

    @Test
    void gesperrteAbgewaehlteUndZuGrosseModuleKommenNichtInFrage() {
        SemesterplanDaten d = daten(30);
        d.hoechsteLp = 9;
        d.modulOderNeu(2).imPlan = false;
        List<SemesterplanKandidat> k = List.of(k(1, 6, false, false, 1, "Voraussetzung C fehlt"), k(2, 6, false, false, 1, null),
                k(3, 12, false, false, 1, null), k(4, 6, false, false, 1, null));
        SemesterplanVerteiler.Ergebnis e = SemesterplanVerteiler.planen(k, d, List.of(), ZEITRAUM, 0, Set.of(), () -> 0);
        assertThat(e.wahl()).extracting(SemesterplanVerteiler.Wahl::modulId).containsExactly(4L);
        assertThat(e.lp()).isEqualTo(6);
    }

    @Test
    void ueberschneidungMitAnwesendIstGesperrtOhneAnwesendErlaubt() {
        SemesterplanDaten d = daten(12);
        ModulPlan a = d.modulOderNeu(1);
        a.anwesendUebung = true;
        a.gruppen.add(gruppe(1, DayOfWeek.MONDAY, 10, 12));
        ModulPlan b = d.modulOderNeu(2);
        b.anwesendUebung = true;
        b.gruppen.add(gruppe(1, DayOfWeek.MONDAY, 11, 13));
        List<SemesterplanKandidat> k = List.of(k(1, 6, false, false, 1, null), k(2, 6, false, false, 1, null));

        SemesterplanVerteiler.Ergebnis gesperrt = SemesterplanVerteiler.planen(k, d, List.of(), ZEITRAUM, 0, Set.of(), () -> 0);
        assertThat(gesperrt.wahl()).hasSize(1);
        assertThat(gesperrt.draussen()).singleElement().asString().contains("Modul 2");

        b.anwesendUebung = false;
        SemesterplanVerteiler.Ergebnis erlaubt = SemesterplanVerteiler.planen(k, d, List.of(), ZEITRAUM, 0, Set.of(), () -> 0);
        assertThat(erlaubt.wahl()).hasSize(2);
    }

    @Test
    void modulOhneGruppenZaehltMitUndOhneHakenWirdTrotzdemEineGruppeGewaehlt() {
        SemesterplanDaten d = daten(12);
        d.modulOderNeu(1).gruppen.add(gruppe(4, DayOfWeek.TUESDAY, 8, 10));
        List<SemesterplanKandidat> k = List.of(k(1, 6, false, false, 1, null), k(2, 6, false, false, 1, null));
        SemesterplanVerteiler.Ergebnis e = SemesterplanVerteiler.planen(k, d, List.of(), ZEITRAUM, 0, Set.of(), () -> 0);
        assertThat(e.wahl()).containsExactly(new SemesterplanVerteiler.Wahl(1, 4), new SemesterplanVerteiler.Wahl(2, null));
    }

    @Test
    void wuerfelnFindetEinenAnderenPlanUndFixiertesBleibt() {
        SemesterplanDaten d = daten(12);
        List<SemesterplanKandidat> k = new ArrayList<>();
        for (long id = 1; id <= 5; id++) {
            ModulPlan mp = d.modulOderNeu(id);
            mp.gruppen.add(gruppe(1, DayOfWeek.of((int) id), 10, 12));
            mp.gruppen.add(gruppe(2, DayOfWeek.of((int) id), 14, 16));
            k.add(k(id, 6, false, false, 1, null));
        }
        SemesterplanVerteiler.Ergebnis erst = SemesterplanVerteiler.planen(k, d, List.of(), ZEITRAUM, 0, Set.of(), () -> 0);
        // Modul aus dem ersten Plan fixieren
        long fix = erst.wahl().get(0).modulId();
        ModulPlan f = d.modulOderNeu(fix);
        f.gewaehlt = true;
        f.modulFixiert = true;
        Set<String> gesehen = new HashSet<>(Set.of(erst.signatur()));
        SemesterplanVerteiler.Ergebnis neu = SemesterplanVerteiler.planen(k, d, List.of(), ZEITRAUM, 7, gesehen, () -> 0);
        assertThat(neu.andererGefunden()).isTrue();
        assertThat(neu.signatur()).isNotEqualTo(erst.signatur());
        assertThat(neu.wahl()).extracting(SemesterplanVerteiler.Wahl::modulId).contains(fix);
    }

    @Test
    void ohneModuleGibtEsEinenGrundUndKeineSchleife() {
        SemesterplanVerteiler.Ergebnis e = SemesterplanVerteiler.planen(List.of(), daten(30), List.of(), ZEITRAUM, 3, Set.of(), () -> 0);
        assertThat(e.gefunden()).isFalse();
        assertThat(e.grund()).isEqualTo(SemesterplanText.KEINE_MODULE);
    }

    @Test
    void dasZeitlimitBeendetDasWuerfeln() {
        SemesterplanDaten d = daten(6);
        long[] jetzt = {0};
        SemesterplanVerteiler.Ergebnis e = SemesterplanVerteiler.planen(List.of(k(1, 6, false, false, 1, null)), d, List.of(), ZEITRAUM, 5,
                Set.of("1:null"), () -> jetzt[0] += 1000);
        assertThat(e.andererGefunden()).isFalse(); // es gibt nur diesen einen Plan
        assertThat(e.wahl()).hasSize(1);
    }

    @Test
    void abgelehntSchlaegtDieBesteAndereGruppeVor() {
        SemesterplanDaten d = daten(6);
        d.wuensche.fruehestePrio = SemesterplanDaten.WICHTIG;
        d.wuensche.frueheste = "10:00";
        ModulPlan mp = d.modulOderNeu(1);
        mp.gruppen.add(gruppe(1, DayOfWeek.MONDAY, 12, 14));
        mp.gruppen.add(gruppe(2, DayOfWeek.MONDAY, 8, 10));
        mp.gruppen.add(gruppe(3, DayOfWeek.TUESDAY, 10, 12));
        mp.gruppe = 1;
        mp.gruppen.get(0).status = SemesterplanDaten.ABGELEHNT;
        assertThat(SemesterplanVerteiler.besteAndereGruppe(d, 1, List.of(new SemesterplanVerteiler.Wahl(1, 1)), List.of(), ZEITRAUM)).contains(3);
    }

    @Test
    void bewertungGewichtetNachPrioUndWarntBeiLp() {
        SemesterplanDaten d = daten(30);
        d.wuensche.wenigTage = SemesterplanDaten.WICHTIG;
        List<SemesterplanBewertung.Teil> teile = List.of(
                new SemesterplanBewertung.Teil(1, 1, new Lehrzeit(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(10, 0), null, null, 1), false),
                new SemesterplanBewertung.Teil(2, 1, new Lehrzeit(DayOfWeek.MONDAY, LocalTime.of(14, 0), LocalTime.of(16, 0), null, null, 1), false));
        SemesterplanBewertung.Ergebnis e = SemesterplanBewertung.bewerten(teile, d, 12, List.of(), List.of());
        assertThat(e.tage()).isEqualTo(1);
        assertThat(e.gesamtProzent()).isEqualTo(100);
        assertThat(e.warnungen()).extracting(SemesterplanBewertung.Warnung::text)
                .anySatisfy(t -> assertThat(t).contains("mindestens 30"))
                .anySatisfy(t -> assertThat(t).contains("4 Stunden Lücke"));
    }

    @Test
    void reihenfolgeInSchritt2WaehlbarObenNachBereich() {
        List<SemesterplanKandidat> k = List.of(
                new SemesterplanKandidat(1, "Zeta", 6, 1, "B", null, false, false, 2, null),
                new SemesterplanKandidat(2, "Alpha", 6, 1, "B", null, false, false, 2, "fehlt"),
                new SemesterplanKandidat(3, "Beta", 6, 2, "A", null, false, false, 1, null));
        assertThat(SemesterplanVerteiler.schritt2Reihenfolge(k)).extracting(SemesterplanKandidat::modulId).containsExactly(3L, 1L, 2L);
    }

    @Test
    void datenUeberlebenDenTextOhneRohtext() {
        SemesterplanDaten d = daten(30);
        d.modulOderNeu(9).gruppen.add(GruppeDaten.aus(KleingruppenParser.lesen(
                "* Übung zu Beispielmodul - 2\nErika Beispiel\nMo, 19. Okt. 2026 [14:00]-Mo, 25. Jan. 2027 [16:00]\n").gruppen().get(0)));
        String text = d.alsText();
        assertThat(text).doesNotContain("Erika");
        SemesterplanDaten zurueck = SemesterplanDaten.aus(text);
        assertThat(zurueck.modul(9).orElseThrow().gruppen.get(0).zeiten.get(0).lehrzeit(null, null).von()).isEqualTo(LocalTime.of(14, 0));
        assertThat(zurueck.alsText()).isEqualTo(text);
    }
}
