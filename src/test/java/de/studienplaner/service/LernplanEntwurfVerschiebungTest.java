package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Gezogene Einheiten gehen beim Zwischenspeichern des Lern-Plan-Entwurfs nicht verloren (erfundene Einheiten). */
class LernplanEntwurfVerschiebungTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 1, 25);

    private static LernplanEntwurf entwurf() {
        return new LernplanEntwurf(HEUTE, Lernstufe.BOSS, new LernplanSemester.Wahl(1, "WiSe 2026/27"));
    }

    private static LernplanAnalyse.Einheit einheit(long modul, int tag, int start) {
        return new LernplanAnalyse.Einheit(modul, HEUTE.plusDays(tag), start, 120);
    }

    @Test
    void dieVerschiebungenGehenDurchDenEntwurfAlsTextUndZurueck() {
        LernplanEntwurf e = entwurf();
        e.verschiebungSetzen(einheit(1, 2, 9 * 60), einheit(1, 3, 14 * 60 + 15));
        e.verschiebungSetzen(einheit(2, 5, 8 * 60), einheit(2, 5, 16 * 60));

        String text = EntwurfJson.schreiben(e.alsDaten());
        LernplanEntwurf geladen = LernplanEntwurf.aus(EntwurfJson.lesen(text, LernplanEntwurf.Daten.class));

        assertThat(geladen.verschiebungen()).as("beide Verschiebungen samt Original").isEqualTo(e.verschiebungen()).hasSize(2);
        assertThat(geladen.verschiebungen().get(0).neu()).isEqualTo(einheit(1, 3, 14 * 60 + 15));
        assertThat(geladen.verschiebungen().get(0).original()).isEqualTo(einheit(1, 2, 9 * 60));
        assertThat(EntwurfJson.schreiben(geladen.alsDaten())).as("gleicher Stand, gleicher Text").isEqualTo(text);
    }

    @Test
    void eineVerschiebungAendertDenGespeichertenTextUndZaehltAlsAenderung() {
        LernplanEntwurf e = entwurf();
        LernplanEntwurf ausgang = e.kopie();
        String vorher = EntwurfJson.schreiben(e.alsDaten());

        e.verschiebungSetzen(einheit(1, 2, 9 * 60), einheit(1, 3, 10 * 60));

        assertThat(EntwurfJson.schreiben(e.alsDaten())).isNotEqualTo(vorher);
        assertThat(e.veraendert(ausgang)).as("gezogen heißt geändert: das Verlassen fragt").isTrue();
        assertThat(e.veraendert(e.kopie())).as("die Kopie behält die Verschiebung").isFalse();
        e.verschiebungSetzen(einheit(1, 3, 10 * 60), einheit(1, 2, 9 * 60));
        assertThat(e.verschiebungen()).as("zurückgezogen: keine Verschiebung").isEmpty();
        assertThat(e.veraendert(ausgang)).isFalse();
    }

    @Test
    void uebernehmenVonKopiertDieVerschiebungenUndAlteEntwuerfeKennenSieNicht() {
        LernplanEntwurf e = entwurf();
        e.verschiebungSetzen(einheit(1, 2, 9 * 60), einheit(1, 4, 9 * 60));
        LernplanEntwurf anderer = entwurf();
        anderer.uebernehmenVon(e);
        assertThat(anderer.verschiebungen()).isEqualTo(e.verschiebungen());

        LernplanEntwurf.Daten alt = new LernplanEntwurf.Daten("Plan", 1, "WiSe 2026/27", HEUTE.toString(), "BOSS", java.util.Map.of(),
                List.of(), 0, 0, false, null);
        assertThat(LernplanEntwurf.aus(alt).verschiebungen()).isEmpty();
        anderer.uebernehmenVon(LernplanEntwurf.aus(alt));
        assertThat(anderer.verschiebungen()).as("der Entwurf ohne Feld ersetzt die alten Verschiebungen").isEmpty();
    }
}
