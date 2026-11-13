package de.studienplaner.service;

import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.LernplanAnalyse.Belegt;
import de.studienplaner.service.LernplanAnalyse.Einheit;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** Nachbesserung 5, reine Regeln ohne Spring und JavaFX: N1 Fenster mit Uhrzeit, Texte des Materialabschnitts, N2 Tageslimit und Grund, N3 Bezeichnungen, N5 Summe. */
class Nachbesserung5RegelnTest {

    private static final LocalDate MO = LocalDate.of(2026, 11, 16);
    private static final LocalDate DI = LocalDate.of(2026, 11, 17);
    private static final LocalDate PRUEFUNG = LocalDate.of(2027, 2, 24);
    private static final LernOptionen OPTIONEN = new LernOptionen(4, 6, 2, 9, 20, 0, Lernstufe.BOSS, 60);

    /** Ein Blatt: Freigabe Mo 10:00, Abgabe Di 10:00 (Frist 1 Tag, gleiche Uhrzeit). */
    private static MaterialPlatzierung.Stueck blatt() {
        return new MaterialPlatzierung.Stueck(1, "Beispielmodul", "Blatt 1", true, MO, DI, PRUEFUNG, LocalTime.of(10, 0), LocalTime.of(10, 0));
    }

    // ---------------------------------------------------------------- N1: Fenster [Freigabe-Zeitpunkt, Abgabe-Zeitpunkt]

    @Test
    void n1_dasFensterReichtBisZurAbgabeUhrzeitAmAbgabetag() {
        MaterialPlatzierung.Stueck blatt = blatt();

        assertThat(blatt.bis()).as("der Abgabetag gehört zum Fenster").isEqualTo(DI);
        assertThat(MaterialPlatzierung.fensterSperre(blatt, MO, LocalTime.of(10, 0), 60)).as("Freigabe-Zeitpunkt selbst ist erlaubt").isEmpty();
        assertThat(MaterialPlatzierung.fensterSperre(blatt, MO, LocalTime.of(9, 0), 60)).as("vor der Freigabe").isPresent();
        assertThat(MaterialPlatzierung.fensterSperre(blatt, DI, LocalTime.of(8, 30), 90)).as("am Abgabetag, Ende 10:00: erlaubt").isEmpty();
        assertThat(MaterialPlatzierung.fensterSperre(blatt, DI, LocalTime.of(9, 0), 90)).as("Ende 10:30 nach der Abgabe").contains("Blatt 1 muss bis Di 17.11. 10:00 abgegeben sein.");
        assertThat(MaterialPlatzierung.fensterSperre(blatt, DI.plusDays(1), LocalTime.of(9, 0), 60)).isPresent();
    }

    @Test
    void n1_ohneUhrzeitDerAbgabeBleibtDerAbgabetagGanzGesperrt() {
        MaterialPlatzierung.Stueck ohneZeit = new MaterialPlatzierung.Stueck(1, "Beispielmodul", "Blatt 1", true, MO, DI, PRUEFUNG, LocalTime.of(10, 0));

        assertThat(ohneZeit.bis()).isEqualTo(MO);
        assertThat(MaterialPlatzierung.fensterSperre(ohneZeit, DI, LocalTime.of(8, 0), 60)).contains("Blatt 1 muss bis Di 17.11. abgegeben sein.");
    }

    @Test
    void n1_derVerteilerLegtEineEinheitAmAbgabetagVorDerUhrzeitWennMontagVollIst() {
        // Montag ist lernfrei belegt: Die Einheit kann nur am Dienstag vor 10:00 liegen (Fenster ab 9:00, Abgabe 10:00)
        List<Belegt> belegt = List.of(Belegt.ganzerTag(MO));

        MaterialPlatzierung.Ergebnis eine = MaterialPlatzierung.platziere(OPTIONEN, belegt, List.of(), List.of(blatt()), MO, MO);

        assertThat(eine.gesetzt()).as("60 Minuten passen von 9:00 bis 10:00").hasSize(1);
        Einheit einheit = eine.gesetzt().get(0).einheit();
        assertThat(einheit.datum()).isEqualTo(DI);
        assertThat(einheit.startMinute() + einheit.dauerMinuten()).as("endet spätestens zur Abgabe").isLessThanOrEqualTo(10 * 60);

        LernOptionen lang = new LernOptionen(4, 6, 2, 9, 20, 0, Lernstufe.BOSS, 90);
        assertThat(MaterialPlatzierung.platziere(lang, belegt, List.of(), List.of(blatt()), MO, MO).ohnePlatz()).as("90 Minuten würden nach 10:00 enden").hasSize(1);
    }

    @Test
    void n1_ohneFristGiltBisZurNaechstenFreigabeNieNachDerPruefung() {
        MaterialPlatzierung.Stueck folien = new MaterialPlatzierung.Stueck(1, "Beispielmodul", "Folien 2", false, MO, MO.plusDays(7), MO.plusDays(3), LocalTime.of(10, 0),
                LocalTime.of(10, 0));

        assertThat(folien.bis()).as("nie ab dem Prüfungstag").isEqualTo(MO.plusDays(2));
        assertThat(MaterialPlatzierung.fensterSperre(folien, MO.plusDays(3), LocalTime.of(9, 0), 60)).contains("Folien 2 muss vor der Prüfung liegen.");
    }

    // ---------------------------------------------------------------- Materialabschnitt (Texte)

    @Test
    void n1_dieZeilenDesMaterialabschnittsStehenZentralOhneAuslassungspunkte() {
        assertThat(MaterialplanText.materialZeile(blatt(), MO, LocalTime.of(10, 30))).isEqualTo("Blatt 1 · Mo 16.11. 10:30 · Abgabe Di 17.11. 10:00");
        assertThat(MaterialplanText.materialOhnePlatz("Blatt 2")).isEqualTo("Blatt 2 · kein Platz");
        assertThat(MaterialplanText.materialAbKw(47)).isEqualTo("Material liegt ab KW 47.");
        assertThat(MaterialplanText.MATERIAL_ZEILEN).isEqualTo(8);
        assertThat(MaterialplanText.MATERIAL_TITEL).doesNotContain("…");
    }

    // ---------------------------------------------------------------- N2: Tageslimit und Grund

    private static List<Einheit> vollerTag() {
        // 5,5 Stunden anderes Modul: 9:00 bis 12:00 und 13:30 bis 16:00 (330 Minuten)
        return List.of(new Einheit(2, MO, 9 * 60, 180), new Einheit(2, MO, 13 * 60 + 30, 150));
    }

    @Test
    void n2_dasTageslimitSperrtDenTagUndNurMitFreigabeDarfDieEinheitDrueberLiegen() {
        LernOptionen o = new LernOptionen(4, 6, 2, 9, 20, 0, Lernstufe.BOSS, 90); // Limit 6 Stunden = 360 Minuten; 330 + 90 > 360

        Optional<Einheit> ohne = Verteilerregeln.ersterPlatz(o, List.of(), vollerTag(), 3, 90, MO, MO, false);
        Optional<Einheit> mit = Verteilerregeln.ersterPlatz(o, List.of(), vollerTag(), 3, 90, MO, MO, false, MO);

        assertThat(ohne).as("Tageslimit erreicht: heute kein Platz").isEmpty();
        assertThat(mit).as("mit Freigabe für diesen Tag liegt die Einheit heute").isPresent();
        assertThat(mit.get().datum()).isEqualTo(MO);
        assertThat(Verteilerregeln.ersterPlatz(o, List.of(), vollerTag(), 3, 90, MO, MO.plusDays(1), false, MO.plusDays(5)).get().datum())
                .as("die Freigabe gilt nur für den genannten Tag").isEqualTo(MO.plusDays(1));
    }

    @Test
    void n2_arbeitsabstandUndPausenGeltenAuchMitLimitFreigabe() {
        LernOptionen o = new LernOptionen(4, 6, 2, 9, 20, 0, Lernstufe.BOSS, 90);
        // Arbeit von 8:00 bis 21:00: kein Platz im Lernfenster, auch nicht über dem Limit
        List<Belegt> arbeit = List.of(new Belegt(MO, LocalTime.of(8, 0), LocalTime.of(21, 0), 60));

        assertThat(Verteilerregeln.ersterPlatz(o, arbeit, vollerTag(), 3, 90, MO, MO, false, MO)).isEmpty();
    }

    @Test
    void n2_derGrundNenntDenErstenVerletztenGrundInDerReihenfolgeDesVerteilers() {
        LernOptionen o = new LernOptionen(4, 6, 2, 9, 20, 0, Lernstufe.BOSS, 90);

        assertThat(Verteilerregeln.grundKeinPlatz(o, List.of(), vollerTag(), 3, 90, MO)).contains(VerteilerText.GRUND_TAGESLIMIT);
        assertThat(Verteilerregeln.grundKeinPlatz(o, List.of(Belegt.ganzerTag(MO)), vollerTag(), 3, 90, MO)).as("lernfrei zuerst").contains(VerteilerText.GRUND_LERNFREI);
        List<Einheit> zweiModule = List.of(new Einheit(4, MO, 9 * 60, 60), new Einheit(5, MO, 11 * 60, 60));
        assertThat(Verteilerregeln.grundKeinPlatz(o, List.of(), zweiModule, 3, 60, MO)).contains(VerteilerText.GRUND_MODULE);
        List<Einheit> zweiGleiche = List.of(new Einheit(3, MO, 9 * 60, 60), new Einheit(3, MO, 11 * 60, 60));
        assertThat(Verteilerregeln.grundKeinPlatz(o, List.of(), zweiGleiche, 3, 60, MO)).contains(VerteilerText.GRUND_EINHEITEN_MODUL);
        assertThat(Verteilerregeln.grundKeinPlatz(o, List.of(), List.of(), 3, 60, MO)).as("frei: kein Grund").isEmpty();
        assertThat(LernHeuteText.heuteKeinPlatz(VerteilerText.GRUND_TAGESLIMIT)).isEqualTo("Heute ist kein Platz mehr: Tageslimit erreicht.");
    }

    @Test
    void n2_dieAuswahlNachholenAbHatVierStufenMitStandardHeute() {
        assertThat(NachholenService.Ab.values()).extracting(NachholenService.Ab::tage).containsExactly(0, 1, 3, 7);
        assertThat(java.util.Arrays.stream(NachholenService.Ab.values()).map(LernHeuteText::abText)).containsExactly("Heute", "Morgen", "In 3 Tagen", "In 1 Woche");
        assertThat(LernHeuteText.AB_TITEL).isEqualTo("Nachholen ab");
        assertThat(LernHeuteText.LIMIT_SCHALTER).isEqualTo("Tageslimit überschreiten"); // Lauf Regeln-Anzeigen: gilt für jede Wahl, nicht nur Heute
        assertThat(LernHeuteText.limitWarnung(1)).doesNotContain("…");
    }

    // ---------------------------------------------------------------- N3 und N5

    @Test
    void n3_dieBezeichnungDesAngebotsIstUeberallDieselbe() {
        for (Semesterlage lage : Semesterlage.values()) {
            assertThat(lage.getAuswahlname()).as("Dropdown = Anzeige: " + lage).isEqualTo(lage.getAnzeigename());
        }
        assertThat(java.util.Arrays.stream(Semesterlage.values()).map(Semesterlage::getAnzeigename)).containsExactly("Nur WiSe", "Nur SoSe", "Jedes Semester", "Unbekannt");
        assertThat(SemesterListeText.ALLE).as("im Plan heißt es anders als das Angebot").isEqualTo("Alle Semester").isNotEqualTo(Semesterlage.BEIDE.getAnzeigename());
    }

    @Test
    void n5_dieSummeDerMaterialSpalteIstKurzDieAufschluesselungDerTooltip() {
        List<Materialtermine.Zeile> zeilen = List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 4, java.time.DayOfWeek.MONDAY, LocalTime.of(8, 0)),
                Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 2, java.time.DayOfWeek.MONDAY, LocalTime.of(8, 0)),
                Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 6, java.time.DayOfWeek.MONDAY, LocalTime.of(8, 0)),
                Materialtermine.Zeile.sonstiges("Beispielpraktikum", 2, java.time.DayOfWeek.FRIDAY, LocalTime.of(8, 0)));

        assertThat(MaterialplanText.summe(zeilen)).isEqualTo("14 Stück");
        assertThat(MaterialplanText.kurzstatus(zeilen)).isEqualTo("4 Folien, 2 Skript, 6 Blätter, 2 Beispielpraktikum");
        assertThat(MaterialplanText.summe(List.of(Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 0, java.time.DayOfWeek.MONDAY, LocalTime.of(8, 0))))).isEqualTo("–");
        assertThat(MaterialplanText.summe(List.of(Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 1, java.time.DayOfWeek.MONDAY, LocalTime.of(8, 0))))).isEqualTo("1 Stück");
    }
}
