package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.HandbuchModul.Typ;
import de.studienplaner.service.LeistungskontoErgebnis.Bereich;
import de.studienplaner.service.LeistungskontoErgebnis.Modul;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Erfundene Daten: Konto und Handbuch werden als Modelle gebaut. */
class ImportVorschauTest {

    private static Modul km(String kuerzel, String titel, String cp, String note, boolean b, String status) {
        return new Modul(kuerzel, titel, false, cp == null ? null : new BigDecimal(cp), note == null ? null : new BigDecimal(note), b,
                status, 5);
    }

    private static Bereich bereich(String name, String mindest, Modul... module) {
        return new Bereich(name, new BigDecimal(mindest), null, "Offen", List.of(module), 2);
    }

    private static HandbuchModul hm(String kuerzel, String titel, Typ typ, String cp, List<String> voraus, boolean oder, Integer mindest) {
        return new HandbuchModul(kuerzel, titel, typ, null, new BigDecimal(cp), new BigDecimal("1.5"), 56, 124,
                voraus.isEmpty() ? "Keine" : String.join(", ", voraus), voraus, oder, mindest, null, 90, true, null, null,
                Semesterlage.WINTER, false, Map.of(ModulFeld.SEMESTERLAGE, Herkunft.PDF, ModulFeld.PRAESENZ, Herkunft.PDF), 3);
    }

    static LeistungskontoErgebnis konto() {
        return new LeistungskontoErgebnis("Beispielkunde", List.of(
                bereich("Wirtschaftsinformatik Pflichtmodule", "12", km("QQ-A", "Alpha", "6", "2.0", false, "Bestanden"),
                        km("QQ-B", "Beta", null, null, false, "Offen")),
                bereich("Wahlpflichtbereich", "6", km("QQ-W1", "Wahl eins", null, null, false, "Offen")),
                bereich("Freier Wahlbereich", "3", km("FF-1", "Fremdes Fach", "3", null, true, "Bestanden"),
                        km(null, "Kurs ohne Kürzel", "3", null, false, "Offen")),
                bereich("Abschlussmodul", "6", km("QQ-ABS", "Abschluss", null, null, false, "Offen"))),
                null, new BigDecimal("27"), null, List.of());
    }

    static HandbuchErgebnis handbuch() {
        return new HandbuchErgebnis("Bachelor Beispielkunde", "01.01.2030", true, List.of(
                hm("QQ-A", "Alpha", Typ.PFLICHT, "6", List.of(), false, null),
                hm("QQ-B", "Beta", Typ.PFLICHT, "6", List.of("QQ-A"), false, null),
                hm("QQ-W1", "Wahl eins", Typ.WAHLPFLICHT, "6", List.of(), false, null),
                hm("QQ-W2", "Wahl zwei", Typ.WAHLPFLICHT, "6", List.of(), false, null),
                hm("QQ-ABS", "Abschluss", Typ.PFLICHT, "6", List.of("QQ-W1", "QQ-W2"), true, 120),
                hm("QQ-P", "Nur Pflicht", Typ.PFLICHT, "6", List.of(), false, null)), List.of());
    }

    private static ImportVorschau vorschau() {
        return ImportVorschau.erstellen(konto(), handbuch());
    }

    private static ImportVorschau.Modul modul(ImportVorschau v, String kuerzel) {
        return v.module().stream().filter(m -> kuerzel.equals(m.kuerzel())).findFirst().orElseThrow();
    }

    private static ImportPaket.Modul paketModul(ImportPaket p, String kuerzel) {
        return p.bereiche().stream().flatMap(b -> b.module().stream()).filter(m -> kuerzel.equalsIgnoreCase(m.kuerzel()))
                .findFirst().orElseThrow();
    }

    @Test
    void dieVorschauFasstBereicheModuleUndVorschlaegeZusammen() {
        ImportVorschau v = vorschau();

        assertThat(v.bereiche()).extracting(ImportVorschau.Bereich::name).containsExactly("Wirtschaftsinformatik Pflichtmodule",
                "Wahlpflichtbereich", "Freier Wahlbereich", "Abschlussmodul", "Nicht zugeordnet");
        assertThat(v.bereiche()).extracting(ImportVorschau.Bereich::farbe).containsExactly(BereichsFarbe.LILA, BereichsFarbe.TUERKIS,
                BereichsFarbe.ROSA, BereichsFarbe.ORANGE, BereichsFarbe.BLAU);
        assertThat(v.bereiche()).extracting(ImportVorschau.Bereich::wertung).containsExactly(Wertung.NORMAL, Wertung.NORMAL,
                Wertung.OHNE, Wertung.VIERFACH, Wertung.NORMAL);
        assertThat(v.bereiche().get(4).fehlt()).isTrue();
        // sechs Module des Kontos, dazu das Wahlpflichtmodul und das Pflichtmodul, die nur im Handbuch stehen
        assertThat(v.module()).hasSize(8);
        ImportVorschau.Modul nurHandbuch = modul(v, "QQ-W2");
        assertThat(nurHandbuch.art()).isNull();
        assertThat(nurHandbuch.bereichIndex()).isEqualTo(1);
        // Das Pflichtmodul nur im Handbuch wird angelegt; ohne Kapitel hat es keinen Bereich und steht in "Nicht zugeordnet".
        assertThat(modul(v, "QQ-P").bereichIndex()).isEqualTo(4);
        assertThat(v.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.contains("1 Modul gehört zu keinem Bereich"));
        assertThat(v.handbuchStand()).isEqualTo("01.01.2030");
    }

    @Test
    void modulMitHandbuchHatDessenFelderUndHerkunft() {
        ImportVorschau.Modul a = modul(vorschau(), "QQ-A");

        assertThat(a.kuerzelHerkunft()).isEqualTo(Herkunft.PDF);
        assertThat(a.cp()).isEqualTo(6);
        assertThat(a.semesterlage()).isEqualTo(Semesterlage.WINTER);
        assertThat(a.bestanden()).isTrue();
        assertThat(a.note()).isEqualTo(2.0);
        assertThat(modul(vorschau(), "QQ-B").bestanden()).isFalse();
    }

    @Test
    void freierWahlbereichHatKeineWarnungUndEigeneKuerzel() {
        ImportVorschau v = vorschau();

        ImportVorschau.Modul eigenes = modul(v, "FF-1");
        assertThat(eigenes.kuerzelHerkunft()).isEqualTo(Herkunft.STINE);
        assertThat(eigenes.bestanden()).isTrue();
        assertThat(eigenes.ohneNote()).isTrue();
        assertThat(eigenes.handbuch()).isNull();
        assertThat(eigenes.semesterlage()).isEqualTo(Semesterlage.BEIDE);
        assertThat(eigenes.semesterHerkunft()).isEqualTo(Herkunft.VORSCHLAG);

        ImportVorschau.Modul ohne = modul(v, "FW-1");
        assertThat(ohne.titel()).isEqualTo("Kurs ohne Kürzel");
        assertThat(ohne.kuerzelHerkunft()).isEqualTo(Herkunft.VORSCHLAG);
        assertThat(v.warnungen()).extracting(ImportWarnung::text).noneMatch(t -> t.contains("FF-1") || t.contains("Kurs ohne"));
    }

    @Test
    void dieFreiwahlKuerzelSindLaufendEindeutigUndUmgehenVorhandene() {
        var k = new LeistungskontoErgebnis("Beispielkunde", List.of(bereich("Freier Wahlbereich", "9",
                km("fw-1", "Eigenes", "3", null, true, "Bestanden"), km(null, "Erstes", "3", null, false, "Offen"),
                km(null, "Zweites", "3", null, false, "Offen"))), null, null, null, List.of());

        ImportVorschau v = ImportVorschau.erstellen(k, null);

        assertThat(v.module()).extracting(ImportVorschau.Modul::kuerzel).containsExactly("fw-1", "FW-2", "FW-3");
        assertThat(ImportVorschau.erstellen(k, null).module()).extracting(ImportVorschau.Modul::kuerzel)
                .containsExactly("fw-1", "FW-2", "FW-3");
    }

    @Test
    void voraussetzungenNurEindeutigeKuerzelUndOderBleibtEinHinweis() {
        ImportVorschau v = vorschau();

        assertThat(modul(v, "QQ-B").voraussetzungen()).containsExactly(modul(v, "QQ-A").id());
        ImportVorschau.Modul abschluss = modul(v, "QQ-ABS");
        assertThat(abschluss.voraussetzungen()).isEmpty();
        assertThat(abschluss.voraussetzungMindestCp()).isEqualTo(120);
        assertThat(abschluss.hinweise()).anyMatch(t -> t.contains("Oder"));
        assertThat(v.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.startsWith("QQ-ABS Abschluss:") && t.contains("Oder"));
    }

    @Test
    void ohneAenderungEntstehtDasVollePaket() {
        ImportPaket p = vorschau().paket(new ImportAuswahl());

        assertThat(p.abschluss()).isEqualTo(Abschluss.BACHELOR);
        assertThat(p.gesamtCp()).isEqualTo(27);
        assertThat(p.regelstudienzeit()).isEqualTo(1);
        assertThat(p.anzahlModule()).isEqualTo(8);
        assertThat(p.anzahlBestanden()).isEqualTo(2);
        assertThat(p.anzahlVoraussetzungen()).isEqualTo(2); // QQ-B braucht QQ-A, QQ-ABS braucht 120 Punkte
        assertThat(p.bereiche()).extracting(ImportPaket.Bereich::farbe).containsExactly("LILA", "TUERKIS", "ROSA", "ORANGE", "BLAU");
        assertThat(p.bereiche().get(0).pflichtbereich()).isTrue();
        assertThat(p.bereiche().get(1).pflichtbereich()).isFalse();
        ImportPaket.Modul a = paketModul(p, "QQ-A");
        assertThat(a.note()).isEqualTo(2.0);
        assertThat(a.info().praesenzStunden()).isEqualTo(56);
        assertThat(a.info().kuerzel()).isEqualTo("QQ-A");
        assertThat(a.herkunft()).containsEntry(ModulFeld.KUERZEL, Herkunft.PDF).containsEntry(ModulFeld.PRAESENZ, Herkunft.PDF);
        ImportPaket.Modul frei = paketModul(p, "FF-1");
        assertThat(frei.bestanden()).isTrue();
        assertThat(frei.note()).isNull();
        assertThat(frei.info().praesenzStunden()).isNull();
        assertThat(frei.info().pruefungMinuten()).isNull();
        assertThat(paketModul(p, "FW-1").herkunft()).containsEntry(ModulFeld.KUERZEL, Herkunft.VORSCHLAG);
    }

    @Test
    void eineAbgewaehltesModulNimmtSeineVoraussetzungMitHinweis() {
        ImportVorschau v = vorschau();
        ImportAuswahl auswahl = new ImportAuswahl();
        auswahl.modulWaehlen(modul(v, "QQ-A").id(), false);

        ImportPaket p = v.paket(auswahl);

        assertThat(p.anzahlModule()).isEqualTo(7);
        assertThat(paketModul(p, "QQ-B").voraussetzungen()).isEmpty();
        assertThat(p.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.contains("entfällt") && t.contains("Alpha"));
    }

    @Test
    void eineAbgewaehlterBereichNimmtSeineModuleMitUndDieVoraussetzungenDarauf() {
        ImportVorschau v = vorschau();
        ImportAuswahl auswahl = new ImportAuswahl();
        auswahl.bereichWaehlen(0, false);

        ImportPaket p = v.paket(auswahl);

        assertThat(p.bereiche()).extracting(ImportPaket.Bereich::name).doesNotContain("Wirtschaftsinformatik Pflichtmodule");
        assertThat(p.anzahlModule()).isEqualTo(6);
        assertThat(p.anzahlBestanden()).isEqualTo(1);
        assertThat(p.gesamtCp()).isEqualTo(27);
    }

    @Test
    void ohneErgebnisseGibtEsKeineBestandenenModule() {
        ImportAuswahl auswahl = new ImportAuswahl();
        auswahl.ergebnisseUebernehmen(false);

        ImportPaket p = vorschau().paket(auswahl);

        assertThat(p.anzahlBestanden()).isZero();
        assertThat(paketModul(p, "QQ-A").note()).isNull();
    }

    @Test
    void farbeWertungUndKuerzelDerAuswahlGelten() {
        ImportVorschau v = vorschau();
        ImportAuswahl auswahl = new ImportAuswahl();
        auswahl.farbeSetzen(0, BereichsFarbe.SAND);
        auswahl.wertungSetzen(2, Wertung.NORMAL);
        auswahl.kuerzelSetzen(modul(v, "QQ-B").id(), "qq-a"); // gleich wie ein anderes Kürzel, nur klein
        auswahl.kuerzelSetzen(modul(v, "FW-1").id(), "MEIN-1");

        ImportPaket p = v.paket(auswahl);

        assertThat(p.bereiche().get(0).farbe()).isEqualTo("SAND");
        assertThat(p.bereiche().get(2).wertung()).isEqualTo(Wertung.NORMAL);
        assertThat(paketModul(p, "qq-a-2").herkunft()).containsEntry(ModulFeld.KUERZEL, Herkunft.MANUELL);
        assertThat(paketModul(p, "MEIN-1").herkunft()).containsEntry(ModulFeld.KUERZEL, Herkunft.MANUELL);
        assertThat(p.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.contains("schon vergeben"));
        // Ein leerer Text nimmt die Änderung zurück.
        auswahl.kuerzelSetzen(modul(v, "QQ-B").id(), " ");
        assertThat(paketModul(v.paket(auswahl), "QQ-B")).isNotNull();
    }

    @Test
    void gleicheTitelWerdenUnterscheidbar() {
        var k = new LeistungskontoErgebnis("Beispielkunde", List.of(bereich("Grundlagen", "6", km("QQ-1", "Gleich", "3", null, false, "Offen"),
                km("QQ-2", "gleich", "3", null, false, "Offen"))), null, new BigDecimal("6"), null, List.of());

        ImportPaket p = ImportVorschau.erstellen(k, null).paket(new ImportAuswahl());

        assertThat(p.bereiche().get(0).module()).extracting(ImportPaket.Modul::name).containsExactly("Gleich", "gleich (2)");
    }

    @Test
    void ohneHandbuchUndMitLeerenDatenGehtEsAuch() {
        ImportVorschau ohneHandbuch = ImportVorschau.erstellen(konto(), null);
        assertThat(ohneHandbuch.module()).hasSize(6);
        assertThat(ohneHandbuch.paket(new ImportAuswahl()).anzahlVoraussetzungen()).isZero();

        var leer = new LeistungskontoErgebnis("Leer", List.of(), null, null, null, List.of());
        ImportPaket p = ImportVorschau.erstellen(leer, null).paket(new ImportAuswahl());
        assertThat(p.anzahlModule()).isZero();
        assertThat(p.gesamtCp()).isEqualTo(1);
    }

    @Test
    void einMasterStudiengangWirdErkanntUndZuHoheBereichssummenHebenDieGesamtpunkteAn() {
        var k = new LeistungskontoErgebnis("Master Beispiel", List.of(bereich("Grundlagen", "30")), null, new BigDecimal("20"), null,
                List.of());

        ImportPaket p = ImportVorschau.erstellen(k, null).paket(new ImportAuswahl());

        assertThat(p.abschluss()).isEqualTo(Abschluss.MASTER);
        assertThat(p.gesamtCp()).isEqualTo(30);
        assertThat(p.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.contains("auf 30"));
    }
}
