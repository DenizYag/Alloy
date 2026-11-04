package de.studienplaner.service;

import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.KlausurTerminPlan.Aktion;
import de.studienplaner.service.KlausurTerminPlan.ModulStand;
import de.studienplaner.service.KlausurTerminPlan.VersuchStand;
import de.studienplaner.service.KlausurTerminPlan.Zeile;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Die Regeln des Klausur-Termin-Imports mit erfundenen Modulen. */
class KlausurTerminPlanTest {

    private static final LocalDate TAG = LocalDate.of(2027, 2, 3);
    private static final KlausurTerminPlan.Regeln OK = new KlausurTerminPlan.Regeln() {
        public String einplanFehler(Long modulId, int termin) {
            return null;
        }

        public String datumFehler(LocalDate datum) {
            return datum.getYear() == 2027 ? null : "Das Datum liegt nicht in der Prüfungsphase.";
        }
    };

    private static ModulStand modul(Pruefungsform art, boolean bestanden, int versuche, VersuchStand... imSemester) {
        return new ModulStand(1L, "Statistik", "Stat", art, bestanden, versuche, 4, List.of(imSemester));
    }

    private static Zeile zeile(Long modulId, LocalDate datum, Pruefungsform art) {
        var p = new KlausurTerminParser.Pruefung("1", "Statistik", "Stat", art, datum, null, null);
        return new Zeile(p, modulId);
    }

    private static KlausurTerminPlan.Ergebnis eins(Zeile z, ModulStand m) {
        return KlausurTerminPlan.pruefen(List.of(z), m == null ? Map.of() : Map.of(1L, m), OK).get(0);
    }

    @Test
    void unbekanntesModulIstEinFehlerUndSperrtDasUebernehmen() {
        Zeile z = zeile(null, TAG, Pruefungsform.KLAUSUR);
        var e = eins(z, null);
        assertEquals(KlausurTerminPlan.keinModul("Stat"), e.modulFehler());
        assertFalse(KlausurTerminPlan.uebernehmbar(List.of(z), List.of(e)));
        z.gewaehlt = false; // abgewählt: kein Fehler mehr, aber auch nichts zu tun
        assertFalse(KlausurTerminPlan.uebernehmbar(List.of(z), List.of(e)));
    }

    @Test
    void zeileOhneDatumWirdAlsTerminOhneDatumGewaehltUndMitHinweisUebernommen() {
        Zeile z = zeile(1L, null, Pruefungsform.REFERAT_AUSARBEITUNG);
        assertTrue(z.gewaehlt);
        var e = eins(z, modul(null, false, 0));
        assertNull(e.sperre());
        assertEquals(Aktion.NEU, e.aktion());
        assertEquals(KlausurTerminPlan.OHNE_TERMIN, e.hinweis());
        assertTrue(KlausurTerminPlan.uebernehmbar(List.of(z), List.of(e)));
        // ohne Modul bleibt es ein Fehler, bestanden sperrt nicht mehr
        assertEquals(KlausurTerminPlan.keinModul("Stat"), eins(zeile(null, null, Pruefungsform.REFERAT_AUSARBEITUNG), null).modulFehler());
        assertNull(eins(z, modul(null, true, 1)).sperre());
    }

    @Test
    void artUnterschiedSperrtNichtLoestAberDieWarnungAus() {
        Zeile z = zeile(1L, TAG, Pruefungsform.KLAUSUR);
        var e = eins(z, modul(Pruefungsform.MUENDLICH, false, 0));
        assertTrue(e.artAbweichung());
        assertNull(e.sperre());
        assertTrue(KlausurTerminPlan.uebernehmbar(List.of(z), List.of(e)));
        assertEquals(1, KlausurTerminPlan.artAbweichungen(List.of(z), List.of(e)).size());
        assertFalse(eins(zeile(1L, TAG, Pruefungsform.KLAUSUR), modul(null, false, 0)).artAbweichung());
    }

    @Test
    void gleichesDatumGeplantFragtErsetzen() {
        var geplant = new VersuchStand(7L, Versuchsergebnis.GEPLANT, 1, TAG, LocalTime.of(14, 0), "Alter Raum", 1); // Uhrzeit und Ort sind anders
        Zeile z = zeile(1L, TAG, Pruefungsform.KLAUSUR);
        var e = eins(z, modul(null, false, 0, geplant));
        assertTrue(e.frageErsetzen());
        assertEquals(Aktion.KEINE, e.aktion());
        z.ersetzen = true;
        e = eins(z, modul(null, false, 0, geplant));
        assertEquals(Aktion.ERSETZEN, e.aktion());
        assertEquals(7L, e.ersetzeVersuchId());
    }

    @Test
    void gleichesDatumMitErgebnisIstNichtGesperrtUndOhneAenderungKeineAktion() {
        var fehl = new VersuchStand(7L, Versuchsergebnis.NICHT_BESTANDEN, 1, TAG);
        var e = eins(zeile(1L, TAG, Pruefungsform.KLAUSUR), modul(null, false, 1, fehl));
        assertNull(e.sperre());
        assertEquals(Aktion.KEINE, e.aktion());
        assertFalse(e.ergebnisWirdGeloescht());
    }

    @Test
    void aenderungAnEinemEintragMitErgebnisLoeschtDasErgebnisBeimUebernehmen() {
        var fehl = new VersuchStand(7L, Versuchsergebnis.BESTANDEN, 1, TAG, null, null, 1, 2.0);
        var z = zeile(1L, TAG, Pruefungsform.KLAUSUR);
        z.ort = "Neuer Raum";
        var e = eins(z, modul(null, false, 1, fehl));
        assertEquals(Aktion.ERSETZEN, e.aktion());
        assertEquals("Bestanden, 2,0", e.loeschtErgebnis());
        assertEquals(7L, e.ersetzeVersuchId());
        assertEquals("Bestanden, 2,0", KlausurTerminPlan.vorhandenesErgebnis(zeile(1L, TAG, Pruefungsform.KLAUSUR), modul(null, false, 1, fehl)));
    }

    @Test
    void anderesDatumEinerZeileMitErgebnisAendertDenEintragStattEinenNeuenAnzulegen() {
        var fehl = new VersuchStand(7L, Versuchsergebnis.NICHT_BESTANDEN, 1, TAG);
        var z = zeile(1L, TAG, Pruefungsform.KLAUSUR);
        z.datum = TAG.plusDays(3);
        var e = eins(z, modul(null, false, 1, fehl));
        assertEquals(Aktion.ERSETZEN, e.aktion());
        assertEquals(7L, e.ersetzeVersuchId());
        assertTrue(e.ergebnisWirdGeloescht());
    }

    @Test
    void anderesDatumNachFehlversuchIstEinNeuerVersuchMitFreiemTermin() {
        var fehl = new VersuchStand(7L, Versuchsergebnis.NICHT_BESTANDEN, 1, TAG.minusDays(20));
        var e = eins(zeile(1L, TAG, Pruefungsform.KLAUSUR), modul(null, false, 1, fehl));
        assertEquals(Aktion.NEU, e.aktion());
        assertEquals(2, e.termin());
        assertEquals(2, e.versuchNr());
    }

    @Test
    void einGeplanterVersuchGibtDenVorschlagFruehOderSpaet() {
        var geplant = new VersuchStand(7L, Versuchsergebnis.GEPLANT, 1, TAG);
        assertEquals(2, eins(zeile(1L, TAG.plusDays(7), Pruefungsform.KLAUSUR), modul(null, false, 0, geplant)).termin());
        var geplant2 = new VersuchStand(7L, Versuchsergebnis.GEPLANT, 2, TAG);
        assertEquals(1, eins(zeile(1L, TAG.minusDays(7), Pruefungsform.KLAUSUR), modul(null, false, 0, geplant2)).termin());
    }

    @Test
    void dieZweiteZeileDesselbenModulsIstErlaubtDieDritteHatKeinenFreienTermin() {
        List<Zeile> zeilen = List.of(zeile(1L, TAG, Pruefungsform.KLAUSUR), zeile(1L, TAG.plusDays(3), Pruefungsform.KLAUSUR),
                zeile(1L, TAG.plusDays(6), Pruefungsform.KLAUSUR));
        var e = KlausurTerminPlan.pruefen(zeilen, Map.of(1L, modul(null, false, 0)), OK);
        assertEquals(1, e.get(0).termin());
        assertNull(e.get(0).terminFehler());
        assertNull(e.get(1).terminFehler());
        assertEquals(2, e.get(1).termin());
        assertEquals(KlausurTerminPlan.ZU_VIELE_TERMINE, e.get(2).terminFehler());
        assertFalse(KlausurTerminPlan.uebernehmbar(zeilen, e));
    }

    @Test
    void nurVierVersucheSindEinFehlerBestandenesModulIstNichtGesperrt() {
        assertNull(eins(zeile(1L, TAG, Pruefungsform.KLAUSUR), modul(null, true, 1)).sperre());
        var voll = eins(zeile(1L, TAG, Pruefungsform.KLAUSUR), modul(null, false, 4));
        assertNull(voll.sperre());
        assertEquals(KlausurTerminPlan.KEINE_VERSUCHE, voll.versuchFehler()); // Fehler (rote Zelle), keine Sperre
    }

    @Test
    void datumAusserhalbUndRegelnDesServicesSindFehler() {
        var e = eins(zeile(1L, LocalDate.of(2030, 1, 1), Pruefungsform.KLAUSUR), modul(null, false, 0));
        assertNotNull(e.datumFehler());
        var streng = new KlausurTerminPlan.Regeln() {
            public String einplanFehler(Long modulId, int termin) {
                return "Zuerst musst du Analysis bestehen.";
            }

            public String datumFehler(LocalDate datum) {
                return null;
            }
        };
        var z = zeile(1L, TAG, Pruefungsform.KLAUSUR);
        assertEquals("Zuerst musst du Analysis bestehen.",
                KlausurTerminPlan.pruefen(List.of(z), Map.of(1L, modul(null, false, 0)), streng).get(0).terminFehler());
    }

    @Test
    void versuchsnummerPrueftHoechstensVierKeineDoppelteUndKeineLuecke() {
        var fehl = new VersuchStand(7L, Versuchsergebnis.NICHT_BESTANDEN, 1, TAG.minusDays(20));
        ModulStand m = modul(null, false, 1, fehl);
        Zeile z = zeile(1L, TAG, Pruefungsform.KLAUSUR);
        assertEquals(2, eins(z, m).versuchNr()); // Standard: nach den vorhandenen
        assertNull(eins(z, m).versuchFehler());
        z.versuchNr = 1;
        assertEquals(KlausurTerminPlan.VERSUCH_DOPPELT, eins(z, m).versuchFehler());
        z.versuchNr = 4;
        assertEquals(KlausurTerminPlan.VERSUCH_LUECKE, eins(z, m).versuchFehler());
        assertFalse(KlausurTerminPlan.uebernehmbar(List.of(z), List.of(eins(z, m))));
        z.versuchNr = 5;
        assertTrue(eins(z, m).versuchFehler().contains("Höchstens"));
        z.versuchNr = 2;
        assertNull(eins(z, m).versuchFehler());
        assertNull(eins(z, modul(null, true, 1)).sperre()); // bestanden: nicht gesperrt
    }

    @Test
    void artVergleichBehandeltNullAlsKlausur() {
        assertFalse(ArtVergleich.unterschied(null, Pruefungsform.MUENDLICH));
        assertFalse(ArtVergleich.unterschied(Pruefungsform.KLAUSUR, null));
        assertTrue(ArtVergleich.unterschied(Pruefungsform.MUENDLICH, null));
    }
}
