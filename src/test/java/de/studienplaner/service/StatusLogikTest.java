package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Verguetung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Status-Daten, Tooltip-Texte, Farbstufen, Honorar-Einheit und die neuen Statistik-Definitionen (reine Logik).
 * Heute ist der 15.10.2026.
 */
class StatusLogikTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);
    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);

    // ---------- Datumsangaben der Status ----------

    @Test
    void statusSetzenTraegtDasDatumDesNeuenStatusEin() {
        StatusDaten fertig = StatusDaten.setzen(StatusDaten.LEER, ArbeitStatus.FERTIG, HEUTE);
        assertThat(fertig).isEqualTo(new StatusDaten(HEUTE, null, null));
        StatusDaten abgeschickt = StatusDaten.setzen(fertig, ArbeitStatus.ABGESCHICKT, HEUTE.plusDays(2));
        assertThat(abgeschickt).isEqualTo(new StatusDaten(HEUTE, HEUTE.plusDays(2), null));
        StatusDaten erhalten = StatusDaten.setzen(abgeschickt, ArbeitStatus.ERHALTEN, HEUTE.plusDays(9));
        assertThat(erhalten).isEqualTo(new StatusDaten(HEUTE, HEUTE.plusDays(2), HEUTE.plusDays(9)));
    }

    @Test
    void zuruecksetzenLoeschtDieDatenSpaeterStatus() {
        StatusDaten alles = new StatusDaten(HEUTE.minusDays(9), HEUTE.minusDays(5), HEUTE.minusDays(1));
        StatusDaten zurueckAufAbgeschickt = StatusDaten.setzen(alles, ArbeitStatus.ABGESCHICKT, HEUTE);
        assertThat(zurueckAufAbgeschickt.erhaltenAm()).isNull();
        assertThat(zurueckAufAbgeschickt.abgeschicktAm()).isEqualTo(HEUTE);
        StatusDaten zurueckAufFertig = StatusDaten.setzen(alles, ArbeitStatus.FERTIG, HEUTE);
        assertThat(zurueckAufFertig).isEqualTo(new StatusDaten(HEUTE, null, null));
        assertThat(StatusDaten.setzen(alles, ArbeitStatus.GEPLANT, HEUTE)).isEqualTo(StatusDaten.LEER);
        assertThat(StatusDaten.setzen(alles, ArbeitStatus.AUSGEFALLEN, HEUTE)).isEqualTo(StatusDaten.LEER);
    }

    @Test
    void ueberspringenLaesstDieUebersprungenenDatenLeer() {
        StatusDaten direkt = StatusDaten.setzen(StatusDaten.LEER, ArbeitStatus.ERHALTEN, HEUTE);
        assertThat(direkt).isEqualTo(new StatusDaten(null, null, HEUTE));
    }

    // ---------- Tooltips ----------

    @Test
    void tooltipFertig() {
        assertThat(StatusText.tooltip(ArbeitStatus.FERTIG, new StatusDaten(HEUTE.minusDays(3), null, null), HEUTE))
                .isEqualTo("Fertig seit 12.10. · vor 3 Tagen");
        assertThat(StatusText.tooltip(ArbeitStatus.FERTIG, new StatusDaten(HEUTE, null, null), HEUTE))
                .isEqualTo("Heute fertig");
        assertThat(StatusText.tooltip(ArbeitStatus.FERTIG, new StatusDaten(HEUTE.minusDays(1), null, null), HEUTE))
                .isEqualTo("Fertig seit 14.10. · vor 1 Tag");
        assertThat(StatusText.tooltip(ArbeitStatus.FERTIG, StatusDaten.LEER, HEUTE)).isEqualTo("Fertig");
    }

    @Test
    void tooltipAbgeschickt() {
        assertThat(StatusText.tooltip(ArbeitStatus.ABGESCHICKT, new StatusDaten(null, HEUTE.minusDays(3), null), HEUTE))
                .isEqualTo("Vor 3 Tagen · am 12.10. abgeschickt");
        assertThat(StatusText.tooltip(ArbeitStatus.ABGESCHICKT, new StatusDaten(null, HEUTE, null), HEUTE))
                .isEqualTo("Heute abgeschickt");
    }

    @Test
    void tooltipErhalten() {
        LocalDate ab = LocalDate.of(2026, 10, 1);
        assertThat(StatusText.tooltip(ArbeitStatus.ERHALTEN, new StatusDaten(null, ab, ab.plusDays(14)), HEUTE))
                .isEqualTo("Erhalten am 15.10. · 2 Wochen nach dem Abschicken");
        assertThat(StatusText.tooltip(ArbeitStatus.ERHALTEN, new StatusDaten(null, ab, ab.plusDays(5)), HEUTE))
                .isEqualTo("Erhalten am 06.10. · 5 Tage nach dem Abschicken");
        assertThat(StatusText.tooltip(ArbeitStatus.ERHALTEN, new StatusDaten(null, ab, ab), HEUTE))
                .isEqualTo("Erhalten am 01.10. · am selben Tag");
        assertThat(StatusText.tooltip(ArbeitStatus.ERHALTEN, new StatusDaten(null, null, ab.plusDays(2)), HEUTE))
                .isEqualTo("Erhalten am 03.10.");
    }

    @Test
    void tooltipGeplantUndAusgefallenUndJahr() {
        assertThat(StatusText.tooltip(ArbeitStatus.GEPLANT, StatusDaten.LEER, HEUTE)).isEqualTo("Geplant");
        assertThat(StatusText.tooltip(ArbeitStatus.AUSGEFALLEN, StatusDaten.LEER, HEUTE)).isEqualTo("Ausgefallen");
        // Anderes Jahr: Das Datum steht mit Jahr.
        assertThat(StatusText.tooltip(ArbeitStatus.FERTIG, new StatusDaten(LocalDate.of(2025, 12, 30), null, null),
                HEUTE)).startsWith("Fertig seit 30.12.2025 ·");
    }

    // ---------- Farbstufen ----------

    @Test
    void abgeschicktFaerbtSichMitDenTagen() {
        assertThat(AbgeschicktStufe.nachTagen(0)).isEqualTo(AbgeschicktStufe.NEUTRAL);
        assertThat(AbgeschicktStufe.nachTagen(6)).isEqualTo(AbgeschicktStufe.NEUTRAL);
        assertThat(AbgeschicktStufe.nachTagen(7)).isEqualTo(AbgeschicktStufe.GELB);
        assertThat(AbgeschicktStufe.nachTagen(13)).isEqualTo(AbgeschicktStufe.GELB);
        assertThat(AbgeschicktStufe.nachTagen(14)).isEqualTo(AbgeschicktStufe.ORANGE);
        assertThat(AbgeschicktStufe.nachTagen(20)).isEqualTo(AbgeschicktStufe.ORANGE);
        assertThat(AbgeschicktStufe.nachTagen(21)).isEqualTo(AbgeschicktStufe.ROT);
        assertThat(AbgeschicktStufe.von(HEUTE.minusDays(8), HEUTE)).isEqualTo(AbgeschicktStufe.GELB);
        assertThat(AbgeschicktStufe.von(null, HEUTE)).isEqualTo(AbgeschicktStufe.NEUTRAL);
        assertThat(AbgeschicktStufe.NEUTRAL.cssKlasse()).isNull();
        assertThat(AbgeschicktStufe.ROT.cssKlasse()).isEqualTo("status-stufe-rot");
    }

    // ---------- Honorar mit Einheit ----------

    @Test
    void honorarJeFuenfundvierzigMinuten() {
        BigDecimal fuenfundzwanzig = new BigDecimal("25.00");
        assertThat(ArbeitRechnung.lohn(90, fuenfundzwanzig, 45)).isEqualByComparingTo("50.00");
        assertThat(ArbeitRechnung.lohn(30, fuenfundzwanzig, 45)).isEqualByComparingTo("16.67");
    }

    @Test
    void leereEinheitBedeutetSechzigMinuten() {
        BigDecimal vierzehn = new BigDecimal("14.00");
        assertThat(ArbeitRechnung.lohn(90, vierzehn, null)).isEqualByComparingTo("21.00");
        assertThat(ArbeitRechnung.lohn(90, vierzehn, 60)).isEqualByComparingTo("21.00");
        assertThat(ArbeitRechnung.lohn(90, vierzehn)).isEqualByComparingTo("21.00");
    }

    @Test
    void statistikRechnetEchteStundenNichtEinheiten() {
        // 90 Minuten Honorar je 45 Minuten: 50,00 €, aber 1,5 Stunden.
        ArbeitVorkommen honorar = new ArbeitVorkommen(1L, LocalDate.of(2026, 10, 5), 7L, Verguetung.LOHN,
                new BigDecimal("25.00"), 45, 90, ArbeitStatus.FERTIG);
        MonatsStatistik s = MonatsStatistik.berechnen(OKTOBER, List.of(honorar), List.of(), HEUTE, Map.of(7L, "Nachhilfe"));
        assertThat(ArbeitRechnung.stundenText(s.minutenGesamt())).isEqualTo("1,50 h");
        assertThat(s.fertig()).isEqualByComparingTo("50.00");
    }

    // ---------- Statistik: Definitionen ----------

    private static ArbeitVorkommen lohn(int tag, int minuten, ArbeitStatus status) {
        return new ArbeitVorkommen(1L, LocalDate.of(2026, 10, tag), 7L, Verguetung.LOHN, new BigDecimal("12.00"),
                minuten, status);
    }

    @Test
    void geplanteEinsaetzeSindGesamtAberNichtGeleistet() {
        // Alles im Oktober geplant (auch mit Datum in der Vergangenheit): Stunden gesamt, aber nichts geleistet.
        MonatsStatistik s = MonatsStatistik.berechnen(OKTOBER, List.of(lohn(1, 240, ArbeitStatus.GEPLANT),
                lohn(2, 270, ArbeitStatus.GEPLANT)), List.of(), HEUTE, Map.of(7L, "Kellner"));
        assertThat(s.einsaetze()).isEqualTo(2);
        assertThat(s.minutenGesamt()).isEqualTo(510);
        assertThat(s.minutenGeleistet()).isZero();
    }

    @Test
    void geplantZuFertigVeraendertGeleistetUndVerdienst() {
        MonatsStatistik vorher = MonatsStatistik.berechnen(OKTOBER, List.of(lohn(1, 60, ArbeitStatus.GEPLANT)),
                List.of(), HEUTE, Map.of());
        MonatsStatistik nachher = MonatsStatistik.berechnen(OKTOBER, List.of(lohn(1, 60, ArbeitStatus.FERTIG)),
                List.of(), HEUTE, Map.of());
        assertThat(vorher.minutenGeleistet()).isZero();
        assertThat(vorher.geplant()).isEqualByComparingTo("12.00");
        assertThat(nachher.minutenGeleistet()).isEqualTo(60);
        assertThat(nachher.geplant()).isEqualByComparingTo("0.00");
        assertThat(nachher.fertig()).isEqualByComparingTo("12.00");
    }

    @Test
    void ausgefalleneZaehlenNirgends() {
        MonatsStatistik s = MonatsStatistik.berechnen(OKTOBER, List.of(lohn(1, 60, ArbeitStatus.ERHALTEN),
                lohn(2, 600, ArbeitStatus.AUSGEFALLEN)), List.of(), HEUTE, Map.of(7L, "Kellner"));
        assertThat(s.einsaetze()).isEqualTo(1);
        assertThat(s.minutenGesamt()).isEqualTo(60);
        assertThat(s.minutenGeleistet()).isEqualTo(60);
        assertThat(s.gesamt()).isEqualByComparingTo("12.00");
        assertThat(s.wochenstunden()).hasSize(1);
    }

    @Test
    void gehaltTaetigkeitZaehltGeleistetNachDatum() {
        ArbeitVorkommen vergangen = new ArbeitVorkommen(2L, LocalDate.of(2026, 10, 5), 8L, Verguetung.GEHALT, null,
                240, ArbeitStatus.GEPLANT);
        ArbeitVorkommen kuenftig = new ArbeitVorkommen(2L, LocalDate.of(2026, 10, 20), 8L, Verguetung.GEHALT, null,
                120, ArbeitStatus.GEPLANT);
        MonatsStatistik s = MonatsStatistik.berechnen(OKTOBER, List.of(vergangen, kuenftig), List.of(), HEUTE,
                Map.of(8L, "Werkstudent"));
        assertThat(s.minutenGesamt()).isEqualTo(360);
        assertThat(s.minutenGeleistet()).isEqualTo(240);
    }

    @Test
    void wochenstundenJeTaetigkeitMitOhneTaetigkeitZuletzt() {
        // Oktober hat 31 Tage = 4,43 Wochen. 31 h bei Kellner = 7,00 h pro Woche; 3,1 h ohne Job-Profil = 0,70 h.
        ArbeitVorkommen kellner = new ArbeitVorkommen(1L, LocalDate.of(2026, 10, 5), 7L, Verguetung.LOHN,
                new BigDecimal("10.00"), 31 * 60, ArbeitStatus.GEPLANT);
        ArbeitVorkommen ohne = new ArbeitVorkommen(3L, LocalDate.of(2026, 10, 6), null, null, null, 186,
                ArbeitStatus.GEPLANT);
        MonatsStatistik s = MonatsStatistik.berechnen(OKTOBER, List.of(ohne, kellner), List.of(), HEUTE,
                Map.of(7L, "Kellner"));
        assertThat(s.wochenstunden()).extracting(MonatsStatistik.WochenStunden::name)
                .containsExactly("Kellner", "Ohne Job-Profil");
        assertThat(s.wochenstunden().get(0).stunden()).isEqualByComparingTo("7.00");
        assertThat(s.wochenstunden().get(1).stunden()).isEqualByComparingTo("0.70");
    }

    @Test
    void bereinigenLeertDieDatenSpaeterer() {
        StatusDaten alle = new StatusDaten(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 2),
                LocalDate.of(2026, 10, 3));
        assertThat(StatusDaten.bereinigen(alle, ArbeitStatus.ERHALTEN)).isEqualTo(alle);
        assertThat(StatusDaten.bereinigen(alle, ArbeitStatus.ABGESCHICKT))
                .isEqualTo(new StatusDaten(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 2), null));
        assertThat(StatusDaten.bereinigen(alle, ArbeitStatus.FERTIG))
                .isEqualTo(new StatusDaten(LocalDate.of(2026, 10, 1), null, null));
        assertThat(StatusDaten.bereinigen(alle, ArbeitStatus.GEPLANT)).isEqualTo(StatusDaten.LEER);
        assertThat(StatusDaten.bereinigen(alle, ArbeitStatus.AUSGEFALLEN)).isEqualTo(StatusDaten.LEER);
    }

    @Test
    void pruefenKenntZukunftUndReihenfolge() {
        LocalDate heute = LocalDate.of(2026, 10, 15);
        LocalDate einsatz = LocalDate.of(2026, 10, 5);
        assertThat(StatusDaten.pruefen(StatusDaten.LEER, einsatz, heute)).isNull();
        assertThat(StatusDaten.pruefen(new StatusDaten(heute, null, null), einsatz, heute)).isNull();
        assertThat(StatusDaten.pruefen(new StatusDaten(null, null, heute.plusDays(1)), einsatz, heute))
                .isEqualTo("Ein Datum darf nicht in der Zukunft liegen.");
        assertThat(StatusDaten.pruefen(new StatusDaten(einsatz.minusDays(1), null, null), einsatz, heute))
                .isEqualTo("Fertig am darf nicht vor dem Einsatz liegen.");
        assertThat(StatusDaten.pruefen(new StatusDaten(einsatz.plusDays(3), einsatz.plusDays(2), null), einsatz, heute))
                .isEqualTo("Fertig am darf nicht nach Abgeschickt am liegen.");
        assertThat(StatusDaten.pruefen(new StatusDaten(null, einsatz.plusDays(3), einsatz.plusDays(2)), einsatz, heute))
                .isEqualTo("Abgeschickt am darf nicht nach Erhalten am liegen.");
        assertThat(StatusDaten.pruefen(new StatusDaten(einsatz.plusDays(3), null, einsatz.plusDays(2)), einsatz, heute))
                .isEqualTo("Fertig am darf nicht nach Erhalten am liegen.");
        // gleiche Tage sind erlaubt
        assertThat(StatusDaten.pruefen(new StatusDaten(heute, heute, heute), einsatz, heute)).isNull();
    }

    @Test
    void nachWechselBekommtDerNeueStatusHeuteUndSpaetereWerdenGeleert() {
        LocalDate heute = LocalDate.of(2026, 10, 15);
        LocalDate fruehr = LocalDate.of(2026, 10, 6);
        StatusDaten fertig = new StatusDaten(fruehr, null, null);

        assertThat(StatusDaten.nachWechsel(StatusDaten.LEER, ArbeitStatus.FERTIG, heute))
                .isEqualTo(new StatusDaten(heute, null, null));
        // vorhandenes Datum bleibt, das neue wird heute
        assertThat(StatusDaten.nachWechsel(fertig, ArbeitStatus.ABGESCHICKT, heute))
                .isEqualTo(new StatusDaten(fruehr, heute, null));
        assertThat(StatusDaten.nachWechsel(fertig, ArbeitStatus.FERTIG, heute)).isEqualTo(fertig);
        // zurück auf Fertig leert spätere Daten, Geplant leert alles
        StatusDaten alle = new StatusDaten(fruehr, fruehr, heute);
        assertThat(StatusDaten.nachWechsel(alle, ArbeitStatus.FERTIG, heute)).isEqualTo(fertig);
        assertThat(StatusDaten.nachWechsel(alle, ArbeitStatus.GEPLANT, heute)).isEqualTo(StatusDaten.LEER);
        // Erhalten ohne Zwischenschritte: Fertig und Abgeschickt bleiben leer
        assertThat(StatusDaten.nachWechsel(StatusDaten.LEER, ArbeitStatus.ERHALTEN, heute))
                .isEqualTo(new StatusDaten(null, null, heute));
    }
}
