package de.studienplaner.ui;

import de.studienplaner.ui.Pflichtfelder.Pflichtfeld;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Pflichtfelder (Grund für den gesperrten Speichern-Knopf) und Ausgangszustand eines Formulars (reine Logik). */
class PflichtfelderUndZustandTest {

    @Test
    void nichtsFehltGibtKeinenGrund() {
        assertThat(Pflichtfelder.grund(Pflichtfeld.eingabe("Name", "Mathe"), Pflichtfeld.auswahl("einen Bereich", true)))
                .isNull();
        assertThat(Pflichtfelder.grund()).isNull();
    }

    @Test
    void einFehlendesEingabefeld() {
        assertThat(Pflichtfelder.grund(Pflichtfeld.eingabe("Name", ""), Pflichtfeld.eingabe("CP", "6")))
                .isEqualTo("Gib zuerst Name ein.");
        assertThat(Pflichtfelder.grund(Pflichtfeld.eingabe("Name", "   "))).isEqualTo("Gib zuerst Name ein.");
        assertThat(Pflichtfelder.grund(Pflichtfeld.eingabe("Name", null))).isEqualTo("Gib zuerst Name ein.");
    }

    @Test
    void mehrereFehlendeKommenInDerReihenfolgeDesFormulars() {
        assertThat(Pflichtfelder.grund(Pflichtfeld.eingabe("Name", ""), Pflichtfeld.eingabe("CP", ""),
                Pflichtfeld.eingabe("Arbeitgeber", ""))).isEqualTo("Gib zuerst Name, CP und Arbeitgeber ein.");
        assertThat(Pflichtfelder.grund(Pflichtfeld.eingabe("Name", ""), Pflichtfeld.eingabe("CP", "")))
                .isEqualTo("Gib zuerst Name und CP ein.");
    }

    @Test
    void eineFehlendeAuswahl() {
        assertThat(Pflichtfelder.grund(Pflichtfeld.eingabe("Name", "x"), Pflichtfeld.auswahl("einen Bereich", false)))
                .isEqualTo("Wähle zuerst einen Bereich.");
        assertThat(Pflichtfelder.grund(Pflichtfeld.auswahl("eine Art", false), Pflichtfeld.auswahl("ein Semester", false)))
                .isEqualTo("Wähle zuerst eine Art und ein Semester.");
    }

    @Test
    void eingabeUndAuswahlFehlenZusammen() {
        assertThat(Pflichtfelder.grund(Pflichtfeld.eingabe("Name", ""), Pflichtfeld.auswahl("einen Bereich", false)))
                .isEqualTo("Gib zuerst Name ein und wähle einen Bereich.");
    }

    // ---------- Ausgangszustand ----------

    /** Ein Formular im Kleinen: lädt, setzt dabei (wie Listener) noch Felder und merkt sich erst am Ende. */
    private static final class Probe {
        final FormularZustand zustand = new FormularZustand();
        final List<String> felder = new ArrayList<>();

        String stand() {
            return String.join("|", felder);
        }

        void ladenMitSpaeterVorbelegung(boolean richtigeReihenfolge) {
            felder.clear();
            felder.add("Name");
            if (!richtigeReihenfolge) {
                zustand.merken(stand());
            }
            felder.add("vorbelegt durch Listener"); // wird nach dem ersten Feld gesetzt
            if (richtigeReihenfolge) {
                zustand.merken(stand());
            }
        }
    }

    @Test
    void einFormularDasNachDemLadenFelderSetztMeldetNichtSofortGeaendert() {
        Probe formular = new Probe();

        formular.ladenMitSpaeterVorbelegung(true);

        assertThat(formular.zustand.geaendert(formular.stand())).isFalse();
    }

    @Test
    void wirdZuFruehGemerktMeldetDasFormularFaelschlichGeaendert() {
        // Das beschreibt den Fehler, den das richtige Muster (merken am Ende des Ladens) verhindert.
        Probe formular = new Probe();

        formular.ladenMitSpaeterVorbelegung(false);

        assertThat(formular.zustand.geaendert(formular.stand())).isTrue();
    }

    @Test
    void vorDemMerkenGiltNichtsAlsGeaendert() {
        assertThat(new FormularZustand().geaendert("irgendwas")).isFalse();
    }

    @Test
    void eineEingabeNachDemLadenIstEineAenderungUndDieRueckkehrNicht() {
        FormularZustand zustand = new FormularZustand();
        zustand.merken("a|b");

        assertThat(zustand.geaendert("a|c")).isTrue();
        assertThat(zustand.geaendert("a|b")).isFalse();
        zustand.merken("a|c"); // z. B. nach dem Speichern
        assertThat(zustand.geaendert("a|c")).isFalse();
    }
}
