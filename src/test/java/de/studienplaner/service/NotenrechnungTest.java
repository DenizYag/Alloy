package de.studienplaner.service;

import de.studienplaner.service.Notenrechnung.Art;
import de.studienplaner.service.Notenrechnung.Eintrag;
import de.studienplaner.service.Notenrechnung.Ziel;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Reine Rechenregeln der Gesamtnote (kein Spring, keine Datenbank). */
class NotenrechnungTest {

    private static BigDecimal bd(String text) {
        return new BigDecimal(text);
    }

    private static Eintrag e(String note, int lp, int faktor) {
        return new Eintrag(note == null ? null : bd(note), lp, faktor);
    }

    private static BigDecimal gesamt(Eintrag... eintraege) {
        return Notenrechnung.gesamtnote(List.of(eintraege)).orElseThrow();
    }

    // ---------- Abschneiden und Notenstufen ----------

    @Test
    void abschneidenOhneRundung() {
        assertThat(gesamt(e("1.1599", 1, 1))).isEqualTo(bd("1.15"));
        assertThat(Notenrechnung.stufe(gesamt(e("1.1599", 1, 1)))).isEqualTo(bd("1.0"));
    }

    @Test
    void derQuotientWirdExaktAbgeschnittenAuchBeiVielenNeunen() {
        BigDecimal note = gesamt(e("1.1599999999995", 6, 1));
        assertThat(note).isEqualTo(bd("1.15"));
        assertThat(Notenrechnung.stufe(note)).isEqualTo(bd("1.0"));
    }

    @Test
    void grenzeVonEinsKommaFuenfzehn() {
        assertThat(Notenrechnung.stufe(bd("1.15"))).isEqualTo(bd("1.0"));
        assertThat(Notenrechnung.stufe(bd("1.16"))).isEqualTo(bd("1.3"));
        assertThat(Notenrechnung.stufe(gesamt(e("1.16", 1, 1)))).isEqualTo(bd("1.3"));
    }

    @Test
    void alleStufenGrenzen() {
        String[][] faelle = {
                {"1.50", "1.3"}, {"1.51", "1.7"}, {"1.85", "1.7"}, {"1.86", "2.0"}, {"2.15", "2.0"}, {"2.16", "2.3"},
                {"2.50", "2.3"}, {"2.51", "2.7"}, {"2.85", "2.7"}, {"2.86", "3.0"}, {"3.15", "3.0"}, {"3.16", "3.3"},
                {"3.50", "3.3"}, {"3.51", "3.7"}, {"3.85", "3.7"}, {"3.86", "4.0"}, {"4.00", "4.0"}, {"4.01", "5.0"}};
        for (String[] fall : faelle) {
            assertThat(Notenrechnung.stufe(bd(fall[0]))).as(fall[0]).isEqualTo(bd(fall[1]));
        }
    }

    @Test
    void zehnWaehlbareStufen() {
        assertThat(Notenrechnung.stufen()).hasSize(10).first().isEqualTo(bd("1.0"));
        assertThat(Notenrechnung.stufen()).last().isEqualTo(bd("4.0"));
    }

    @Test
    void praedikatGrenzen() {
        assertThat(Notenrechnung.praedikat(bd("1.50"))).isEqualTo("sehr gut");
        assertThat(Notenrechnung.praedikat(bd("1.51"))).isEqualTo("gut");
        assertThat(Notenrechnung.praedikat(bd("2.50"))).isEqualTo("gut");
        assertThat(Notenrechnung.praedikat(bd("2.51"))).isEqualTo("befriedigend");
        assertThat(Notenrechnung.praedikat(bd("3.50"))).isEqualTo("befriedigend");
        assertThat(Notenrechnung.praedikat(bd("3.51"))).isEqualTo("ausreichend");
        assertThat(Notenrechnung.praedikat(bd("4.00"))).isEqualTo("ausreichend");
        assertThat(Notenrechnung.praedikat(bd("4.01"))).isNull();
    }

    // ---------- Faktor-Regeln ----------

    @Test
    void normaleModuleSindNachLpGewichtet() {
        // (6 * 1,0 + 3 * 4,0) / 9 = 2,00
        assertThat(gesamt(e("1.0", 6, 1), e("4.0", 3, 1))).isEqualTo(bd("2.00"));
    }

    @Test
    void proseminarUndFreierWahlbereichHabenKeineWirkung() {
        BigDecimal ohne = gesamt(e("2.0", 6, 1));
        assertThat(gesamt(e("2.0", 6, 1), e("4.0", 3, 0), e("1.0", 9, 0))).isEqualTo(ohne);
    }

    @Test
    void bachelorarbeitZaehltVierfach() {
        // (1,0 * 12 * 4 + 4,0 * 6) / (48 + 6) = 72 / 54 = 1,33
        assertThat(gesamt(e("1.0", 12, 4), e("4.0", 6, 1))).isEqualTo(bd("1.33"));
    }

    @Test
    void gewichtssummeKommtAusDenModulen() {
        // 120 Pflicht + 36 Wahlpflicht + 12 Abschluss vierfach = 204; Proseminar und Freier Wahlbereich zählen nicht.
        List<Eintrag> module = List.of(e("2.0", 120, 1), e("2.0", 36, 1), e("2.0", 12, 4),
                e("2.0", 3, 0), e("2.0", 9, 0));
        assertThat(Notenrechnung.gewichtssumme(module)).isEqualTo(204);
    }

    @Test
    void bestandenOhneNoteZaehltNicht() {
        assertThat(gesamt(e("2.0", 6, 1), e(null, 30, 1))).isEqualTo(bd("2.00"));
        assertThat(Notenrechnung.gewichtssumme(List.of(e(null, 30, 1)))).isZero();
    }

    @Test
    void ohneZaehlendeEintraegeGibtEsKeineNote() {
        assertThat(Notenrechnung.gesamtnote(List.of())).isEmpty();
        assertThat(Notenrechnung.gesamtnote(List.of(e("2.0", 3, 0), e(null, 6, 1)))).isEmpty();
    }

    // ---------- Zielrechner ----------

    private static Ziel ziel(List<Eintrag> bestanden, List<Eintrag> offen, String stufe) {
        return Notenrechnung.ziel(bestanden, offen, bd(stufe));
    }

    @Test
    void zielErreichbarMitGegenprobe() {
        List<Eintrag> bestanden = List.of(e("2.0", 100, 1));
        List<Eintrag> offen = List.of(e(null, 100, 1));
        Ziel ziel = ziel(bestanden, offen, "2.0");

        assertThat(ziel.art()).isEqualTo(Art.ERREICHBAR);
        // Grenze genau 2,32: streng darunter, also 2,31.
        assertThat(ziel.maxRestSchnitt()).isEqualTo(bd("2.31"));
        assertThat(ziel.naechsteStufe()).isEqualTo(bd("2.3"));
        // Gegenprobe: mit lauter 2,3 bleibt es bei Stufe 2,0; mit 2,32 nicht mehr.
        assertThat(Notenrechnung.stufe(gesamt(e("2.0", 100, 1), e("2.3", 100, 1)))).isEqualTo(bd("2.0"));
        assertThat(Notenrechnung.stufe(gesamt(e("2.0", 100, 1), e("2.32", 100, 1)))).isEqualTo(bd("2.3"));
        assertThat(Notenrechnung.stufe(gesamt(e("2.0", 100, 1), e("2.31", 100, 1)))).isEqualTo(bd("2.0"));
    }

    @Test
    void zielSchonSicher() {
        Ziel ziel = ziel(List.of(e("1.0", 100, 1)), List.of(e(null, 10, 1)), "2.0");
        assertThat(ziel.art()).isEqualTo(Art.SICHER);
        // Auch mit lauter 4,0 im Rest: (100 + 40) / 110 = 1,27
        assertThat(Notenrechnung.stufe(gesamt(e("1.0", 100, 1), e("4.0", 10, 1)))).isEqualTo(bd("1.3"));
    }

    @Test
    void zielNichtMehrErreichbar() {
        Ziel ziel = ziel(List.of(e("4.0", 100, 1)), List.of(e(null, 10, 1)), "1.0");
        assertThat(ziel.art()).isEqualTo(Art.UNERREICHBAR);
        // Bestenfalls (400 + 10) / 110 = 3,72
        assertThat(ziel.besteGesamtnote()).isEqualTo(bd("3.72"));
    }

    @Test
    void zielOhneOffeneModule() {
        List<Eintrag> bestanden = List.of(e("2.0", 10, 1));
        Ziel erreicht = ziel(bestanden, List.of(), "2.0");
        assertThat(erreicht.art()).isEqualTo(Art.KEIN_REST);
        assertThat(erreicht.erreicht()).isTrue();
        assertThat(ziel(bestanden, List.of(), "1.7").erreicht()).isFalse();
    }

    @Test
    void nurOffeneModuleOhneWertungSindKeinRest() {
        Ziel ziel = ziel(List.of(e("2.0", 10, 1)), List.of(e(null, 3, 0)), "2.0");
        assertThat(ziel.art()).isEqualTo(Art.KEIN_REST);
    }

    @Test
    void zielOhneJedeNote() {
        Ziel ziel = ziel(List.of(), List.of(e(null, 100, 1)), "2.0");
        assertThat(ziel.art()).isEqualTo(Art.ERREICHBAR);
        assertThat(ziel.maxRestSchnitt()).isEqualTo(bd("2.15"));
        assertThat(ziel.aktuell()).isEmpty();
    }

    @Test
    void zielStufenAnDenRaendern() {
        assertThat(ziel(List.of(), List.of(e(null, 10, 1)), "4.0").art()).isEqualTo(Art.SICHER);
        Ziel eins = ziel(List.of(), List.of(e(null, 10, 1)), "1.0");
        assertThat(eins.art()).isEqualTo(Art.ERREICHBAR);
        assertThat(eins.maxRestSchnitt()).isEqualTo(bd("1.15"));
        assertThat(eins.naechsteStufe()).isEqualTo(bd("1.0"));
    }

    @Test
    void offeneBachelorarbeitZaehltVierfachImRest() {
        // Bestanden: 2,0 mit Gewicht 50. Offen: Arbeit 12 LP vierfach = 48. Ziel 2,0.
        // N = 2,16 * 98 - 100 = 111,68; 100N / 48 = 232,67 -> k = 233 - 1 = 232
        Ziel ziel = ziel(List.of(e("2.0", 50, 1)), List.of(e(null, 12, 4)), "2.0");
        assertThat(ziel.maxRestSchnitt()).isEqualTo(bd("2.32"));
    }

    @Test
    void keineNotenstufeAlsZielIstEinFehler() {
        assertThatThrownBy(() -> ziel(List.of(), List.of(e(null, 3, 1)), "2.1"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- Was wäre wenn ----------

    @Test
    void ergaenzteNotenVeraendernDieGesamtnote() {
        Eintrag heute = e("2.0", 6, 1);
        BigDecimal alt = gesamt(heute);
        BigDecimal neu = gesamt(heute, e("1.0", 6, 1));
        assertThat(alt).isEqualTo(bd("2.00"));
        assertThat(neu).isEqualTo(bd("1.50"));
    }
}
