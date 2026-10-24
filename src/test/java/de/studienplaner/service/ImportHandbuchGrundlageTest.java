package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.HandbuchModul.Typ;
import de.studienplaner.service.LeistungskontoErgebnis.Bereich;
import de.studienplaner.service.LeistungskontoErgebnis.Modul;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Das Handbuch ist die Grundlage, das Leistungskonto liefert nur den Stand. Alle Daten sind erfunden. */
class ImportHandbuchGrundlageTest {

    private static final String INFORMATIK = "Lehreinheit Informatik";
    private static final String BWL = "Lehreinheit BWL und fachübergreifende Module des Bachelor Beispielkunde";

    private static HandbuchModul hm(String kuerzel, String titel, Typ typ, String kapitel, String cp, boolean vollstaendig) {
        return new HandbuchModul(kuerzel, titel, typ, null, new BigDecimal(cp), null, vollstaendig ? 56 : null,
                vollstaendig ? 124 : null, "Keine", List.of(), false, null, vollstaendig ? Pruefungsform.KLAUSUR : null,
                vollstaendig ? 90 : null, null, null, null, vollstaendig ? Semesterlage.WINTER : Semesterlage.UNBEKANNT, !vollstaendig,
                Map.of(ModulFeld.KUERZEL, Herkunft.PDF), 3, kapitel);
    }

    private static Modul km(String kuerzel, String titel, String cp, String note, boolean b, String status) {
        return new Modul(kuerzel, titel, false, cp == null ? null : new BigDecimal(cp), note == null ? null : new BigDecimal(note), b,
                status, 5);
    }

    private static Bereich bereich(String name, String mindest, Modul... module) {
        return new Bereich(name, new BigDecimal(mindest), null, "Offen", List.of(module), 2);
    }

    private static HandbuchErgebnis handbuch() {
        return new HandbuchErgebnis("Bachelor Beispielkunde", "01.01.2030", false, List.of(
                hm("QQ-A1", "Alpha eins", Typ.PFLICHT, INFORMATIK, "6", true),
                hm("QQ-A2", "Alpha zwei", Typ.PFLICHT, INFORMATIK, "3", true),
                hm("QQ-B1", "Beta eins", Typ.PFLICHT, BWL, "6", false),
                hm("QQ-W1", "Wahl eins", Typ.WAHLPFLICHT, INFORMATIK, "6", true),
                hm("QQ-W2", "Wahl zwei", Typ.WAHLPFLICHT, BWL, "6", true),
                hm("QQ-U1", "Ohne Kapitel", Typ.PFLICHT, null, "3", true)), List.of());
    }

    private static ImportVorschau.Modul modul(ImportVorschau v, String kuerzel) {
        return v.module().stream().filter(m -> kuerzel.equals(m.kuerzel())).findFirst().orElseThrow();
    }

    private static String bereichVon(ImportVorschau v, String kuerzel) {
        return v.bereiche().get(modul(v, kuerzel).bereichIndex()).name();
    }

    @Test
    void ohneKontoOrdnetDasHandbuchDieModuleNachKapitelUndTyp() {
        ImportVorschau v = ImportVorschau.erstellen(null, handbuch());

        assertThat(v.module()).hasSize(6);
        assertThat(bereichVon(v, "QQ-A1")).isEqualTo("Informatik Pflichtmodule");
        assertThat(bereichVon(v, "QQ-A2")).isEqualTo("Informatik Pflichtmodule");
        assertThat(bereichVon(v, "QQ-B1")).isEqualTo("BWL Pflichtmodule");
        assertThat(bereichVon(v, "QQ-W1")).isEqualTo("Wahlpflichtbereich");
        assertThat(bereichVon(v, "QQ-W2")).isEqualTo("Wahlpflichtbereich");
        assertThat(bereichVon(v, "QQ-U1")).isEqualTo("Nicht zugeordnet");
        assertThat(v.module()).noneMatch(ImportVorschau.Modul::bestanden);
        assertThat(v.bereiche()).extracting(ImportVorschau.Bereich::farbe).containsExactly(BereichsFarbe.BLAU, BereichsFarbe.GRUEN,
                BereichsFarbe.TUERKIS, BereichsFarbe.LILA);
        // Die Pflicht-LP der Pflichtbereiche ist die Summe ihrer Module (Vorschlag), der Wahlpflichtbereich bleibt bei 0.
        ImportPaket p = v.paket(new ImportAuswahl());
        assertThat(p.bereiche()).extracting(ImportPaket.Bereich::mindestCp).containsExactly(9, 6, 0, 0);
        assertThat(p.bereiche().get(0).pflichtbereich()).isTrue();
        assertThat(p.bereiche().get(2).pflichtbereich()).isFalse();
        assertThat(p.anzahlBestanden()).isZero();
        assertThat(p.gesamtCp()).isEqualTo(15);
    }

    @Test
    void mitKontoZaehlenBereichUndPflichtLpAusDemKontoUndDerStandKommtDazu() {
        var konto = new LeistungskontoErgebnis("Beispielkunde", List.of(
                bereich("Informatik Pflichtmodule", "12", km("QQ-A1", "Alpha eins", "6", "1.7", false, "Bestanden"),
                        km("QQ-A2", "Alpha zwei", null, null, false, "Offen")),
                bereich("Wahlpflichtbereich", "6", km("QQ-W1", "Wahl eins", "6", null, true, "Bestanden")),
                bereich("Freier Wahlbereich", "3", km("FF-9", "Fremdes Fach", "3", null, true, "Bestanden"),
                        km(null, "Kurs ohne Kürzel", "3", "2.0", false, "Bestanden"))), null, new BigDecimal("24"), null, List.of());

        ImportVorschau v = ImportVorschau.erstellen(konto, handbuch());

        // Konto-Module liegen in ihrem Kontobereich; die Pflicht-LP kommt aus dem Konto
        assertThat(bereichVon(v, "QQ-A1")).isEqualTo("Informatik Pflichtmodule");
        assertThat(v.bereiche().get(0).mindestCp()).isEqualTo(12);
        assertThat(modul(v, "QQ-A1").bestanden()).isTrue();
        assertThat(modul(v, "QQ-A1").note()).isEqualTo(1.7);
        assertThat(modul(v, "QQ-A2").bestanden()).isFalse();
        assertThat(modul(v, "QQ-W1").ohneNote()).isTrue();
        // Pflichtmodul nur im Handbuch: der Kapitelname passt als ganzes Wort zum Kontobereich
        assertThat(bereichVon(v, "QQ-U1")).isEqualTo("Nicht zugeordnet");
        assertThat(bereichVon(v, "QQ-B1")).isEqualTo("Nicht zugeordnet");
        // Wahlpflicht ohne Konto-Eintrag kommt in den Wahlpflichtbereich des Kontos, es wird kein zweiter angelegt
        assertThat(bereichVon(v, "QQ-W2")).isEqualTo("Wahlpflichtbereich");
        assertThat(v.bereiche()).extracting(ImportVorschau.Bereich::name).containsExactly("Informatik Pflichtmodule", "Wahlpflichtbereich",
                "Freier Wahlbereich", "Nicht zugeordnet");
        // Freiwahl: Kürzel aus dem Konto oder FW-1, keine Warnung
        assertThat(modul(v, "FF-9").art()).isEqualTo(ImportAbgleich.Art.FREIER_WAHLBEREICH);
        assertThat(modul(v, "FW-1").titel()).isEqualTo("Kurs ohne Kürzel");
        assertThat(v.warnungen()).extracting(ImportWarnung::text).noneMatch(t -> t.contains("FF-9") || t.contains("Kurs ohne Kürzel"));

        ImportPaket p = v.paket(new ImportAuswahl());
        assertThat(p.bereiche().get(0).mindestCp()).isEqualTo(12);
        assertThat(p.anzahlBestanden()).isEqualTo(4);
        assertThat(p.gesamtCp()).isEqualTo(24);
    }

    @Test
    void einKapitelnameOhneKontoTrefferWirdZuNichtZugeordnetUndMitDemDropdownVerschoben() {
        var konto = new LeistungskontoErgebnis("Beispielkunde", List.of(
                bereich("Informatik Pflichtmodule", "12", km("QQ-A1", "Alpha eins", "6", "1.7", false, "Bestanden"))), null,
                new BigDecimal("12"), null, List.of());
        // Informatik passt als Wort zum Kontobereich, "Wirtschaftsinformatik" würde es nicht tun
        var h = new HandbuchErgebnis("Bachelor Beispielkunde", null, false, List.of(
                hm("QQ-A1", "Alpha eins", Typ.PFLICHT, INFORMATIK, "6", true),
                hm("QQ-I2", "Informatik zwei", Typ.PFLICHT, INFORMATIK, "3", true),
                hm("QQ-B1", "Beta eins", Typ.PFLICHT, BWL, "6", true)), List.of());

        ImportVorschau v = ImportVorschau.erstellen(konto, h);

        assertThat(bereichVon(v, "QQ-I2")).isEqualTo("Informatik Pflichtmodule");
        assertThat(bereichVon(v, "QQ-B1")).isEqualTo("Nicht zugeordnet");

        ImportAuswahl auswahl = new ImportAuswahl();
        auswahl.modulBereichSetzen(modul(v, "QQ-B1").id(), 0);
        ImportPaket p = v.paket(auswahl);
        assertThat(p.bereiche()).extracting(ImportPaket.Bereich::name).containsExactly("Informatik Pflichtmodule");
        assertThat(p.bereiche().get(0).module()).extracting(ImportPaket.Modul::kuerzel).containsExactlyInAnyOrder("QQ-A1", "QQ-I2", "QQ-B1");
        // ohne Verschieben legt die App den Sammelbereich an
        assertThat(v.paket(new ImportAuswahl()).bereiche()).extracting(ImportPaket.Bereich::name)
                .containsExactly("Informatik Pflichtmodule", "Nicht zugeordnet");
    }

    @Test
    void fehlendeAngabenStehenJeModulStattAlsHinweis() {
        var konto = new LeistungskontoErgebnis("Beispielkunde", List.of(
                bereich("Grundlagen Pflicht", "6", km("QQ-X", "Nur im Konto", "3", null, true, "Bestanden")),
                bereich("Freier Wahlbereich", "3", km("FF-1", "Fremdes Fach", "3", null, true, "Bestanden"))), null, null, null, List.of());

        ImportVorschau v = ImportVorschau.erstellen(konto, handbuch());

        assertThat(modul(v, "QQ-A1").fehlt()).isEmpty();
        assertThat(modul(v, "QQ-B1").fehlt()).containsExactly("Prüfungsform", "Prüfungsdauer", "Präsenz", "Selbststudium", "Semesterlage");
        assertThat(modul(v, "QQ-X").fehlt()).containsExactly("Prüfungsform", "Prüfungsdauer", "Präsenz", "Selbststudium", "Semesterlage");
        assertThat(modul(v, "FF-1").fehlt()).isEmpty(); // Freiwahl steht nie im Handbuch: Normalfall
        assertThat(ImportText.fehlt(modul(v, "QQ-B1").fehlt())).isEqualTo("Fehlt: Prüfungsform, Prüfungsdauer, Präsenz, Selbststudium, Semesterlage");
        assertThat(v.warnungen()).extracting(ImportWarnung::text).noneMatch(t -> t.startsWith("Fehlt"));
    }

    @Test
    void alleHinweiseSindVollstaendigeSaetzeMitWasPassiertUndWasManTunKann() {
        var konto = new LeistungskontoErgebnis("Beispielkunde", List.of(
                bereich("Grundlagen Pflicht", "6", km("QQ-X", "Nur im Konto", null, null, false, "Offen"))), null, null, null, List.of());

        ImportVorschau v = ImportVorschau.erstellen(konto, handbuch());

        assertThat(v.warnungen()).isNotEmpty();
        for (ImportWarnung w : v.warnungen()) {
            assertThat(w.text()).endsWith(".").doesNotContain("…").doesNotContain("als Text übernommen");
        }
        assertThat(v.warnungen()).extracting(ImportWarnung::text)
                .anyMatch(t -> t.contains("Nicht zugeordnet") && t.contains("Wähle in der Vorschau"))
                .anyMatch(t -> t.contains("sind nicht bekannt") && t.contains("selbst an"));
    }

    @Test
    void nullPunkteWerdenNichtAngelegtMitHinweis() {
        var h = new HandbuchErgebnis("Bachelor Beispielkunde", null, false, List.of(
                new HandbuchModul("QQ-N", "Ohne Punkte", Typ.PFLICHT, null, null, null, null, null, "Keine", List.of(), false, null, null,
                        null, null, null, null, Semesterlage.UNBEKANNT, false, Map.of(), 3, INFORMATIK)), List.of());

        ImportVorschau v = ImportVorschau.erstellen(null, h);

        assertThat(v.paket(new ImportAuswahl()).anzahlModule()).isZero();
        assertThat(v.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.startsWith("QQ-N Ohne Punkte:") && t.contains("nicht importiert"));
    }

    @Test
    void kapitelkurzformen() {
        assertThat(ImportVorschau.kapitelKurz(INFORMATIK)).isEqualTo("Informatik");
        assertThat(ImportVorschau.kapitelKurz(BWL)).isEqualTo("BWL");
        assertThat(ImportVorschau.kapitelKurz("WiSo")).isEqualTo("WiSo");
        assertThat(ImportVorschau.kapitelKurz(null)).isNull();
        assertThat(ImportVorschau.kapitelKurz("  ")).isNull();
    }
}
