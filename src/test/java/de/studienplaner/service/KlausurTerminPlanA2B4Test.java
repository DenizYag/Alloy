package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Versuch;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A2-B4 (reine Logik, erfundene Daten): Versuchsnummer bei vorhandenen Einträgen nur als Anzeige, Warnliste beim Löschen des Ergebnisses
 * (andere Versuche fallen durch) und die Warnung "Voraussetzung fehlt" im Klausur-Termin-Import.
 */
class KlausurTerminPlanA2B4Test {

    private static final LocalDate V_DATUM = LocalDate.of(2027, 2, 15);
    private static final LocalDate G_DATUM = LocalDate.of(2027, 2, 17);
    private static final LocalDate NEU = LocalDate.of(2027, 2, 24);

    private static Zeile zeile(LocalDate datum) {
        return new Zeile(new KlausurTerminParser.Pruefung("1", "Statistik", "Stat", Pruefungsform.KLAUSUR, datum, LocalTime.of(9, 0), "A"), 1L);
    }

    private static ModulStand stand(VersuchStand... imSemester) {
        return new ModulStand(1L, "Statistik", "Stat", Pruefungsform.KLAUSUR, false, imSemester.length, 4, List.of(imSemester));
    }

    /** Regeln mit festen Antworten für die drei neuen Fragen; das Datum ist immer in Ordnung. */
    private static KlausurTerminPlan.Regeln regeln(GeplantRegel.Folge nachLoeschen, String voraussetzung) {
        return new KlausurTerminPlan.Regeln() {
            public String einplanFehler(Long modulId, int termin) {
                return null;
            }

            public String datumFehler(LocalDate datum) {
                return null;
            }

            @Override
            public GeplantRegel.Folge geplantNachLoeschen(Long versuchId, LocalDate datum) {
                return nachLoeschen;
            }

            @Override
            public String voraussetzungsWarnung(Long modulId) {
                return voraussetzung;
            }
        };
    }

    private static GeplantRegel.Folge durchfallen(int verbraucht, int max) {
        return new GeplantRegel.Folge(GeplantRegel.Aktion.DURCHFALLEN, 8L, 2, G_DATUM, verbraucht, max, null);
    }

    private static final GeplantRegel.Folge KEINE = new GeplantRegel.Folge(GeplantRegel.Aktion.KEINE, null, 0, null, 0, 0, null);

    // ---------- 2. Versuchsnummer nur anzeigen ----------

    @Test
    void dieVersuchsnummerEinesVorhandenenEintragsKommtAusDemStandUndWirdNieGeaendert() {
        VersuchStand vorhanden = new VersuchStand(7L, Versuchsergebnis.NICHT_BESTANDEN, 1, V_DATUM, null, null, 3, null);
        ModulStand m = stand(vorhanden);
        Zeile z = zeile(V_DATUM);
        var ohne = KlausurTerminPlan.pruefen(List.of(z), Map.of(1L, m), regeln(KEINE, null)).get(0);
        assertThat(ohne.vorhanden()).isTrue();
        assertThat(ohne.versuchNr()).as("berechnet aus Semester und Id, hier die 3. im Modul").isEqualTo(3);
        for (int stale : new int[] {1, 5}) { // eine alte Eingabe (die Spalte zeigt nur noch an) ändert weder Nummer noch Fehler noch Aktion
            z.versuchNr = stale;
            var e = KlausurTerminPlan.pruefen(List.of(z), Map.of(1L, m), regeln(KEINE, null)).get(0);
            assertThat(e.versuchNr()).isEqualTo(3);
            assertThat(e.versuchFehler()).isNull();
            assertThat(e.aktion()).as("nichts zu tun: die Nummer ist keine Änderung").isEqualTo(Aktion.KEINE);
        }
        assertThat(z.geaendertOhneVersuchNr()).isFalse();
        assertThat(z.geaendert()).isTrue();
    }

    @Test
    void einNeuerEintragBehaeltDieEingabeDerVersuchsnummer() {
        ModulStand m = new ModulStand(1L, "Statistik", "Stat", Pruefungsform.KLAUSUR, false, 1, 4, List.of());
        Zeile z = zeile(V_DATUM);
        z.versuchNr = 1; // gibt es schon (Versuche: 1)
        assertThat(KlausurTerminPlan.pruefen(List.of(z), Map.of(1L, m), regeln(KEINE, null)).get(0).versuchFehler())
                .isEqualTo(KlausurTerminPlan.VERSUCH_DOPPELT);
    }

    // ---------- 3. Warnliste beim Löschen des Ergebnisses ----------

    private static ModulStand mitErgebnisUndGeplant() {
        return stand(new VersuchStand(7L, Versuchsergebnis.NICHT_BESTANDEN, 1, V_DATUM, null, null, 1, null),
                new VersuchStand(8L, Versuchsergebnis.GEPLANT, 2, G_DATUM, null, null, 2, null));
    }

    @Test
    void faelltBeimLoeschenEinAndererVersuchDurchStehtDasVorherInDerWarnlisteMitModulUndGrund() {
        ModulStand m = mitErgebnisUndGeplant();
        Zeile z = zeile(V_DATUM);
        z.datum = NEU; // das Ergebnis wird gelöscht, der Versuch ist danach am neuen Datum wieder geplant
        var ergebnisse = KlausurTerminPlan.pruefen(List.of(z), Map.of(1L, m), regeln(durchfallen(1, 4), null));
        var e = ergebnisse.get(0);
        String text = GeplantText.loeschenFaelltDurch(2, G_DATUM, 1, 4);
        assertThat(e.ergebnisWirdGeloescht()).isTrue();
        assertThat(e.warnText()).isEqualTo(text);
        assertThat(e.hatFehler()).as("nur eine Warnung, sie sperrt nicht").isFalse();
        assertThat(KlausurTerminPlan.uebernehmbar(List.of(z), ergebnisse)).isTrue();
        assertThat(e.warnungen()).extracting(Warnung::feld).containsExactly(WarnFeld.STATUS);
        assertThat(e.warnungen().get(0).text()).contains(text);
        assertThat(KlausurTerminPlan.statusLang(e)).contains(text);
        List<String> liste = KlausurTerminPlan.warnliste(List.of(z), ergebnisse, Map.of(1L, m));
        assertThat(liste).as("das Überschreiben und das Durchfallen stehen vorher in der Liste, beides mit dem Modul")
                .anyMatch(s -> s.startsWith("Stat: ") && s.contains("Das Ergebnis wird gelöscht"))
                .contains("Stat: " + text);
        assertThat(text).contains("2. Termin").contains("17.02.2027").contains("Fehlversuch").contains("1 von 4");
    }

    @Test
    void ohneDurchfallenKeineWarnungUndBeiVerbrauchtenVersuchenEinGrundDerDieZeileSperrt() {
        ModulStand m = mitErgebnisUndGeplant();
        Zeile z = zeile(V_DATUM);
        z.datum = NEU;
        var ruhig = KlausurTerminPlan.pruefen(List.of(z), Map.of(1L, m), regeln(KEINE, null)).get(0);
        assertThat(ruhig.warnText()).isNull();
        assertThat(ruhig.warnungen()).isEmpty();
        // Alle Versuche wären verbraucht (5 von 4): der Termin kann nicht durchfallen, das Speichern bliebe blockiert, jetzt mit sichtbarem Grund
        var ergebnisse = KlausurTerminPlan.pruefen(List.of(z), Map.of(1L, m), regeln(durchfallen(5, 4), null));
        var blockiert = ergebnisse.get(0);
        assertThat(blockiert.versuchFehler()).isEqualTo(GeplantText.loeschenBlockiert(2, G_DATUM, 4));
        assertThat(blockiert.hatFehler()).isTrue();
        assertThat(KlausurTerminPlan.uebernehmbar(List.of(z), ergebnisse)).isFalse();
        assertThat(KlausurTerminPlan.sperrGruende(List.of(z), ergebnisse)).containsExactly("Zeile Stat: " + blockiert.versuchFehler());
    }

    @Test
    void nurUhrzeitOderOrtAendernLoeschtDasErgebnisAberRechnetKeinDurchfallen() {
        ModulStand m = mitErgebnisUndGeplant();
        Zeile z = zeile(V_DATUM);
        z.ort = "Anderer Raum"; // Datum bleibt: beim Speichern wird nichts geprüft, also auch hier keine Warnung
        var e = KlausurTerminPlan.pruefen(List.of(z), Map.of(1L, m), regeln(durchfallen(1, 4), null)).get(0);
        assertThat(e.ergebnisWirdGeloescht()).isTrue();
        assertThat(e.warnText()).isNull();
    }

    // ---------- 4. Voraussetzung ----------

    @Test
    void fehlendeVoraussetzungIstEineOrangeWarnungDieNieSperrt() {
        ModulStand m = new ModulStand(1L, "Statistik", "Stat", Pruefungsform.KLAUSUR, false, 0, 4, List.of());
        Zeile z = zeile(V_DATUM);
        String text = "Voraussetzung fehlt: Basis.";
        var ergebnisse = KlausurTerminPlan.pruefen(List.of(z), Map.of(1L, m), regeln(KEINE, text));
        var e = ergebnisse.get(0);
        assertThat(e.aktion()).isEqualTo(Aktion.NEU);
        assertThat(e.voraussetzung()).isEqualTo(text);
        assertThat(e.warnungen()).containsExactly(new Warnung(WarnFeld.MODUL, text));
        assertThat(e.hatFehler()).isFalse();
        assertThat(e.sperre()).isNull();
        assertThat(KlausurTerminPlan.uebernehmbar(List.of(z), ergebnisse)).isTrue();
        // Ohne angelegte Voraussetzung liefert die Regel nichts: keine Warnung
        assertThat(KlausurTerminPlan.pruefen(List.of(z), Map.of(1L, m), regeln(KEINE, null)).get(0).voraussetzung()).isNull();
    }

    @Test
    void keineVoraussetzungsWarnungBeiFehlerOderUnbekanntemModulOderWennNichtsGeschieht() {
        ModulStand m = new ModulStand(1L, "Statistik", "Stat", Pruefungsform.KLAUSUR, false, 0, 4, List.of());
        String text = "Voraussetzung fehlt: Basis.";
        // unbekanntes Modul: nur der Modul-Fehler
        Zeile ohneModul = zeile(V_DATUM);
        ohneModul.modulId = null;
        var unbekannt = KlausurTerminPlan.pruefen(List.of(ohneModul), Map.of(1L, m), regeln(KEINE, text)).get(0);
        assertThat(unbekannt.voraussetzung()).isNull();
        assertThat(unbekannt.modulFehler()).isNotNull();
        // Datum nicht in der Prüfungsphase: Fehler, keine Warnung daneben
        var datumFalsch = KlausurTerminPlan.pruefen(List.of(zeile(V_DATUM)), Map.of(1L, m), new KlausurTerminPlan.Regeln() {
            public String einplanFehler(Long modulId, int termin) {
                return null;
            }

            public String datumFehler(LocalDate datum) {
                return "Nicht in der Prüfungsphase.";
            }

            @Override
            public String voraussetzungsWarnung(Long modulId) {
                return text;
            }
        }).get(0);
        assertThat(datumFalsch.datumFehler()).isNotNull();
        assertThat(datumFalsch.voraussetzung()).isNull();
        // schon eingetragen (Aktion KEINE): nichts wird geplant, also keine Warnung
        ModulStand vorhanden = stand(new VersuchStand(7L, Versuchsergebnis.GEPLANT, 1, V_DATUM, LocalTime.of(9, 0), "A", 1, null));
        var schon = KlausurTerminPlan.pruefen(List.of(zeile(V_DATUM)), Map.of(1L, vorhanden), regeln(KEINE, text)).get(0);
        assertThat(schon.aktion()).isEqualTo(Aktion.KEINE);
        assertThat(schon.voraussetzung()).isNull();
    }

    // ---------- GeplantRegel.nachLoeschen (ohne Datenbank) ----------

    private static Versuch versuch(int termin, Versuchsergebnis ergebnis, LocalDate datum) {
        Versuch v = new Versuch(1);
        v.setTerminNr(termin);
        v.setErgebnis(ergebnis);
        v.setPruefungsdatum(datum);
        return v;
    }

    @Test
    void nachLoeschenRechnetAlsWaereDerVersuchGeplant() {
        Modul modul = new Modul("Statistik", 6, 1);
        Versuch mitErgebnis = versuch(1, Versuchsergebnis.NICHT_BESTANDEN, V_DATUM);
        Versuch geplant = versuch(2, Versuchsergebnis.GEPLANT, G_DATUM);
        modul.addVersuch(mitErgebnis);
        modul.addVersuch(geplant);
        // Ein Fehlversuch (der mit Ergebnis) fällt weg, der geplante würde einer: 1 von 4 verbraucht
        var folge = GeplantRegel.nachLoeschen(modul, mitErgebnis, NEU);
        assertThat(folge.aktion()).isEqualTo(GeplantRegel.Aktion.DURCHFALLEN);
        assertThat(folge.altTermin()).isEqualTo(2);
        assertThat(folge.altDatum()).isEqualTo(G_DATUM);
        assertThat(folge.verbraucht()).isEqualTo(1);
        assertThat(folge.max()).isEqualTo(modul.getMaxVersuche());
        // Datum unverändert: beim Speichern wird nichts geprüft; neues Datum VOR dem geplanten: nichts fällt durch; kein Datum: nichts
        assertThat(GeplantRegel.nachLoeschen(modul, mitErgebnis, V_DATUM).aktion()).isEqualTo(GeplantRegel.Aktion.KEINE);
        assertThat(GeplantRegel.nachLoeschen(modul, mitErgebnis, LocalDate.of(2027, 2, 16)).aktion()).isEqualTo(GeplantRegel.Aktion.KEINE);
        assertThat(GeplantRegel.nachLoeschen(modul, mitErgebnis, null).aktion()).isEqualTo(GeplantRegel.Aktion.KEINE);
    }

    @Test
    void nachLoeschenKenntNurEinenAnderenBestandenenVersuchAlsBestanden() {
        Modul modul = new Modul("Statistik", 6, 1);
        Versuch bestanden = versuch(1, Versuchsergebnis.BESTANDEN, V_DATUM);
        Versuch geplant = versuch(2, Versuchsergebnis.GEPLANT, G_DATUM);
        modul.addVersuch(bestanden);
        modul.addVersuch(geplant);
        // Der bestandene Versuch selbst verliert sein Ergebnis: das Modul gilt danach nicht mehr als bestanden, der geplante fällt durch
        var selbst = GeplantRegel.nachLoeschen(modul, bestanden, NEU);
        assertThat(selbst.aktion()).isEqualTo(GeplantRegel.Aktion.DURCHFALLEN);
        assertThat(selbst.verbraucht()).isEqualTo(1);
        // Ist ein ANDERER Versuch bestanden, bleibt das Modul bestanden: nichts fällt durch
        Versuch dritter = versuch(1, Versuchsergebnis.NICHT_BESTANDEN, LocalDate.of(2027, 2, 12));
        modul.addVersuch(dritter);
        assertThat(GeplantRegel.nachLoeschen(modul, dritter, NEU).aktion()).isEqualTo(GeplantRegel.Aktion.KEINE);
    }
}
