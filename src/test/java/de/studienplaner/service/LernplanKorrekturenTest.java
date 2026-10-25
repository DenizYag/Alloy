package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/** Lernfreie Zeiten, Übersicht "Dein Plan" und die Texte der Empfehlung (rein, erfundene Daten). */
class LernplanKorrekturenTest {

    private static LocalDate tag(int monat, int tag) {
        return LocalDate.of(2026, monat, tag);
    }

    @Test
    void lernfreieZeitenFassenUeberschneidungenZusammenUndLassenUngueltigeAus() {
        List<LernfreieZeit.Zeitraum> z = LernfreieZeit.zusammenfassen(List.of(
                new LernfreieZeit.Zeitraum(tag(12, 10), tag(12, 20)),
                new LernfreieZeit.Zeitraum(tag(12, 1), tag(12, 10)),
                new LernfreieZeit.Zeitraum(tag(12, 21), tag(12, 24)),
                new LernfreieZeit.Zeitraum(tag(12, 30), tag(12, 28)),
                new LernfreieZeit.Zeitraum(tag(11, 1), null)));
        assertThat(z).containsExactly(new LernfreieZeit.Zeitraum(tag(12, 1), tag(12, 24)));
        assertThat(LernfreieZeit.enthaelt(z, tag(12, 24))).isTrue();
        assertThat(LernfreieZeit.enthaelt(z, tag(12, 25))).isFalse();
    }

    @Test
    void derEntwurfKenntLernfreieZeitenUndMerktSichDieAenderung() {
        LernplanEntwurf e = new LernplanEntwurf(tag(11, 1), Lernstufe.BOSS, new LernplanSemester.Wahl(3, "WiSe 2026/27"));
        LernplanEntwurf vorher = e.kopie();
        e.setLernfrei(List.of(new LernfreieZeit.Zeitraum(tag(12, 1), tag(12, 5))));
        assertThat(e.veraendert(vorher)).isTrue();
        assertThat(e.kopie().lernfrei()).hasSize(1);
        e.setLernfrei(List.of());
        assertThat(e.veraendert(vorher)).isFalse();
    }

    @Test
    void dieUebersichtZaehltEinheitenStundenUndIntensivphaseAusDenselbenEinheitenWieDerWochenplan() {
        TreeMap<LocalDate, Integer> leer = new TreeMap<>();
        ModulErgebnis mathe = new ModulErgebnis(1, "Mathe", 6, tag(12, 20), 6, 9000, 0, 0, 180, 100, Lernstufenbewertung.Stufe.BOSS,
                LernplanAnalyse.Zustand.AUF_KURS, List.of(), leer);
        ModulErgebnis ohne = new ModulErgebnis(2, "Ohne", 6, null, 0, 0, 0, 0, 0, 0, Lernstufenbewertung.Stufe.NICHT_GEPLANT,
                LernplanAnalyse.Zustand.OHNE_TERMIN, List.of(), leer);
        List<Einheit> einheiten = List.of(new Einheit(1, tag(11, 3), 9 * 60, 60), new Einheit(1, tag(12, 10), 9 * 60, 120));
        LernplanAnalyse.Ergebnis ergebnis = new LernplanAnalyse.Ergebnis(List.of(mathe, ohne),
                new LernplanAnalyse.Bericht(9000, 180, 0, 0, 0, List.of()), einheiten);
        LernOptionen optionen = new LernOptionen(4, 6, 3, 9, 20, 0, Lernstufe.BOSS, 60);

        LernplanUebersicht u = LernplanUebersicht.von(ergebnis, Map.of(1L, true), optionen, tag(11, 1));
        assertThat(u.zeilen()).hasSize(1);
        assertThat(u.einheiten()).isEqualTo(2);
        assertThat(u.minuten()).isEqualTo(180);
        assertThat(u.zeilen().get(0).intensivAb()).isEqualTo(tag(11, 22));
        assertThat(LernplanText.intensivText(tag(11, 22))).isEqualTo("Ja, ab 22.11.");
        assertThat(LernplanText.intensivText(null)).isEqualTo("Nein");
    }

    @Test
    void dieTexteDerEmpfehlungNennenDenEffektUndEineZahlFuerFehlendeStunden() {
        assertThat(LernplanText.intensivEmpfehlung(100, true)).isEqualTo("Intensivphase um 2 Wochen verlängern: danach reicht es");
        assertThat(LernplanText.intensivEmpfehlung(94, false)).isEqualTo("Intensivphase um 2 Wochen verlängern: danach reicht es zu 94 %");
        assertThat(LernplanText.zielEmpfehlung(Lernstufe.ROOKIE, 100, true)).isEqualTo("Ziel auf Rookie senken: danach reicht es");
        // möglich + fehlt = Ziel (eine Zahl, kein Widerspruch)
        long ziel = 9000;
        long gesamt = 7860;
        assertThat(LernplanText.moeglichStunden(ziel, gesamt)).isEqualTo("131 h");
        assertThat(LernplanText.fehltSatz(ziel, gesamt, Lernstufe.BOSS, false)).isEqualTo("Es fehlen 19 h bis Boss.");
        assertThat(LernplanText.fehltSatz(ziel, 4800, Lernstufe.BOSS, true)).isEqualTo("Es fehlen 70 h bis Boss. Bis zur Prüfung bleibt nicht genug Zeit.");
        assertThat(LernplanText.pruefungText(LocalDate.of(2028, 1, 21), 1, 87L)).isEqualTo("21.01.2028 (1. Versuch), in 87 Tagen");
        assertThat(LernplanText.pruefungText(null, 2, null)).isEqualTo("noch ohne Termin (2. Versuch)");
    }
}
