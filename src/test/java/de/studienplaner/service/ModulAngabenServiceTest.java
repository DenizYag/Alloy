package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.ModulRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Die weiteren Angaben eines Moduls: Kürzel, Semesterlage "Unbekannt", Herkunft, Löschen. */
@DataJpaTest
@Import({ModulService.class, FehlversuchService.class, StudiengangService.class, WinterUhr.class}) // P2: Lage folgt dem Datum
class ModulAngabenServiceTest {

    @Autowired
    private ModulService service;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulRepository modulRepository;
    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        profilId = neuesProfil("Informatik");
    }

    private Long neuesProfil(String name) {
        return studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    private static ModulInfo kuerzel(String kuerzel) {
        return new ModulInfo(kuerzel, null, null, null, null, null, null, null, null, null, null);
    }

    private ModulEingabe eingabe(String name, Semesterlage lage, ModulInfo info) {
        return new ModulEingabe(name, 6, null, null, lage, false, null, null, null, info, null);
    }

    private ModulZeile anlegen(Long profil, String name, ModulInfo info) {
        return service.modulAnlegen(profil, eingabe(name, Semesterlage.UNBEKANNT, info));
    }

    private void neuLaden() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void kuerzelIstProProfilEindeutigOhneGrossKleinUndRandLeerzeichen() {
        anlegen(profilId, "Grundlagen", kuerzel("ZZ-ABC"));

        assertThatThrownBy(() -> anlegen(profilId, "Andere", kuerzel("zz-abc")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("ZZ-ABC".toLowerCase());
        assertThatThrownBy(() -> anlegen(profilId, "Andere", kuerzel("  ZZ-ABC ")))
                .isInstanceOf(IllegalArgumentException.class).hasMessage(Kuerzel.doppeltMeldung("ZZ-ABC"));
        assertThatThrownBy(() -> anlegen(profilId, "Andere", kuerzel("ZZ-ABC")))
                .isInstanceOf(IllegalArgumentException.class);
        // Kein Kürzel mehrfach ist erlaubt; ein anderes Profil darf dasselbe Kürzel haben.
        anlegen(profilId, "Ohne 1", ModulInfo.LEER);
        anlegen(profilId, "Ohne 2", kuerzel("  "));
        Long anderes = neuesProfil("Wirtschaft");
        assertThat(anlegen(anderes, "Grundlagen", kuerzel("ZZ-ABC")).id()).isNotNull();
    }

    @Test
    void daseigeneKuerzelBleibtBeimAendernErlaubtUndEinFremdesWirdAbgelehnt() {
        ModulZeile a = anlegen(profilId, "A", kuerzel("ZME"));
        anlegen(profilId, "B", kuerzel("ZMF"));

        service.modulAendern(a.id(), eingabe("A neu", Semesterlage.UNBEKANNT, kuerzel("se 1")));
        assertThat(service.detail(a.id()).info().kuerzel()).isEqualTo("se 1");
        assertThatThrownBy(() -> service.modulAendern(a.id(), eingabe("A", Semesterlage.UNBEKANNT, kuerzel("ZMF"))))
                .isInstanceOf(IllegalArgumentException.class);
        // Löschen des Kürzels: danach darf es ein anderes Modul haben.
        service.modulAendern(a.id(), eingabe("A", Semesterlage.UNBEKANNT, ModulInfo.LEER));
        assertThat(anlegen(profilId, "C", kuerzel("ZME")).id()).isNotNull();
    }

    @Test
    void alleAngabenWerdenGespeichertUndGelesen() {
        ModulInfo info = new ModulInfo("ZZ-ABC", "Übungen bestehen", Pruefungsform.SONSTIGE, " Portfolio ", 60,
                Boolean.TRUE, "Note aus Klausur", new BigDecimal("1.5"), 56, 124, 90);
        ModulZeile modul = service.modulAnlegen(profilId, eingabe("Grundlagen", Semesterlage.WINTER, info));
        neuLaden();

        ModulDetail d = service.detail(modul.id());

        assertThat(d.semesterTyp()).isEqualTo(Semesterlage.WINTER);
        assertThat(d.info().kuerzel()).isEqualTo("ZZ-ABC");
        assertThat(d.info().studienleistung()).isEqualTo("Übungen bestehen");
        assertThat(d.info().pruefungsform()).isEqualTo(Pruefungsform.SONSTIGE);
        assertThat(d.info().pruefungsformText()).isEqualTo("Portfolio");
        assertThat(d.info().pruefungMinuten()).isEqualTo(60);
        assertThat(d.info().muendlichMoeglich()).isTrue();
        assertThat(d.info().benotung()).isEqualTo("Note aus Klausur");
        assertThat(d.info().uebungsCp()).isEqualByComparingTo("1.5");
        assertThat(d.info().praesenzStunden()).isEqualTo(56);
        assertThat(d.info().selbststudiumStunden()).isEqualTo(124);
        assertThat(d.info().eigenerLernaufwandStunden()).isEqualTo(90);
        assertThat(d.herkunft()).hasSize(11).containsValue(Herkunft.MANUELL).doesNotContainValue(Herkunft.PDF);
    }

    @Test
    void einVorhandenerVonWertGiltAlsDieDauerUndDieBisSpalteBleibtUnberuehrt() {
        ModulZeile modul = anlegen(profilId, "Alt", ModulInfo.LEER);
        try {
            entityManager.flush();
            // Zustand aus L3: "von" 90 und "bis" 120 gespeichert (die alte Spalte "bis" gibt es nur in alten Datenbanken).
            jdbc.execute("ALTER TABLE modul ADD COLUMN pruefung_bis_min INT");
            jdbc.update("UPDATE modul SET pruefung_von_min = 90, pruefung_bis_min = 120 WHERE id = ?", modul.id());
            neuLaden();
            assertThat(service.detail(modul.id()).info().pruefungMinuten()).isEqualTo(90);

            // Ein Speichern ändert die alte Spalte nicht (keine Umrechnung, nichts gelöscht).
            service.modulAendern(modul.id(), eingabe("Alt 2", Semesterlage.UNBEKANNT, null));
            entityManager.flush();
            assertThat(jdbc.queryForObject("SELECT pruefung_von_min FROM modul WHERE id = ?", Integer.class, modul.id()))
                    .isEqualTo(90);
            assertThat(jdbc.queryForObject("SELECT pruefung_bis_min FROM modul WHERE id = ?", Integer.class, modul.id()))
                    .isEqualTo(120);
            // Eine neue Dauer ersetzt nur den einen Wert.
            service.modulAendern(modul.id(), eingabe("Alt 2", Semesterlage.UNBEKANNT,
                    new ModulInfo(null, null, null, null, 75, null, null, null, null, null, null)));
            neuLaden();
            assertThat(service.detail(modul.id()).info().pruefungMinuten()).isEqualTo(75);
        } finally {
            // DDL schließt die Test-Transaktion ab: aufräumen, damit andere Tests nichts davon sehen.
            service.modulLoeschen(modul.id());
            entityManager.flush();
            jdbc.execute("ALTER TABLE modul DROP COLUMN pruefung_bis_min");
        }
    }

    @Test
    void praesenzNullIstEinEchterWert() {
        ModulZeile modul = anlegen(profilId, "Abschluss", new ModulInfo(null, null, null, null, null, null, null,
                null, 0, null, null));
        neuLaden();

        assertThat(service.detail(modul.id()).info().praesenzStunden()).isZero();
        assertThat(service.detail(modul.id()).herkunftVon(ModulFeld.PRAESENZ)).isEqualTo(Herkunft.MANUELL);
    }

    @Test
    void aendertManNurEinFeldWirdNurDessenHerkunftManuell() {
        ModulInfo info = new ModulInfo("ZME", "Studienleistung", null, null, null, null, null, null, 56, null, null);
        Map<ModulFeld, Herkunft> import_ = Map.of(ModulFeld.KUERZEL, Herkunft.PDF, ModulFeld.STUDIENLEISTUNG, Herkunft.PDF,
                ModulFeld.PRAESENZ, Herkunft.PDF);
        ModulZeile modul = service.modulAnlegen(profilId, new ModulEingabe("Modul", 6, null, null,
                Semesterlage.UNBEKANNT, false, null, null, null, info, import_));
        neuLaden();
        assertThat(service.detail(modul.id()).herkunftVon(ModulFeld.PRAESENZ)).isEqualTo(Herkunft.PDF);

        ModulInfo geaendert = new ModulInfo("ZME", "Studienleistung", null, null, null, null, null, null, 42, null, null);
        service.modulAendern(modul.id(), new ModulEingabe("Modul", 6, null, null, Semesterlage.UNBEKANNT, false, null, null,
                null, geaendert, null));
        neuLaden();

        ModulDetail d = service.detail(modul.id());
        assertThat(d.herkunftVon(ModulFeld.PRAESENZ)).isEqualTo(Herkunft.MANUELL);
        assertThat(d.herkunftVon(ModulFeld.KUERZEL)).isEqualTo(Herkunft.PDF);
        assertThat(d.herkunftVon(ModulFeld.STUDIENLEISTUNG)).isEqualTo(Herkunft.PDF);
    }

    @Test
    void einVorschlagBehaeltSeineHerkunftBisDerNutzerDenWertAendert() {
        ModulZeile modul = service.modulAnlegen(profilId, new ModulEingabe("Modul", 6, null, null, Semesterlage.SOMMER,
                false, null, null, null, null, Map.of(ModulFeld.SEMESTERLAGE, Herkunft.VORSCHLAG)));
        neuLaden();
        assertThat(service.detail(modul.id()).herkunftVon(ModulFeld.SEMESTERLAGE)).isEqualTo(Herkunft.VORSCHLAG);

        // Name ändern, Lage bleibt: Die Herkunft bleibt Vorschlag.
        service.modulAendern(modul.id(), new ModulEingabe("Modul 2", 6, null, null, Semesterlage.SOMMER, false, null, null,
                null, null, null));
        neuLaden();
        assertThat(service.detail(modul.id()).herkunftVon(ModulFeld.SEMESTERLAGE)).isEqualTo(Herkunft.VORSCHLAG);

        service.modulAendern(modul.id(), new ModulEingabe("Modul 2", 6, null, null, Semesterlage.WINTER, false, null, null,
                null, null, null));
        neuLaden();
        assertThat(service.detail(modul.id()).herkunftVon(ModulFeld.SEMESTERLAGE)).isEqualTo(Herkunft.MANUELL);
        // "Unbekannt" ist kein gesetztes Feld mehr: keine Herkunft.
        service.modulAendern(modul.id(), new ModulEingabe("Modul 2", 6, null, null, Semesterlage.UNBEKANNT, false, null, null,
                null, null, null));
        neuLaden();
        assertThat(service.detail(modul.id()).herkunftVon(ModulFeld.SEMESTERLAGE)).isNull();
    }

    @Test
    void dieAlteSignaturLaesstDieWeiterenAngabenUnveraendert() {
        ModulZeile modul = anlegen(profilId, "Modul", new ModulInfo("ZME", "Info", null, null, null, null, null, null,
                56, null, null));

        service.modulAendern(modul.id(), "Neuer Name", 6, null, null, Semesterlage.BEIDE, false);
        neuLaden();

        ModulDetail d = service.detail(modul.id());
        assertThat(d.info().kuerzel()).isEqualTo("ZME");
        assertThat(d.info().praesenzStunden()).isEqualTo(56);
        assertThat(d.herkunft()).containsKeys(ModulFeld.KUERZEL, ModulFeld.PRAESENZ);
    }

    @Test
    void alteModuleOhneAngabenBleibenUnveraendert() {
        // Angelegt mit der alten Signatur, wie alle Module vor dieser Version.
        ModulZeile alt = service.modulAnlegen(profilId, "Alt", 6, null, null, Semesterlage.BEIDE, false, null);
        // Ein Modul aus einer älteren Version hat keine Herkunftszeilen.
        modulRepository.findById(alt.id()).orElseThrow().getHerkunft().clear();
        neuLaden();

        ModulDetail d = service.detail(alt.id());

        assertThat(d.info()).isEqualTo(ModulInfo.LEER);
        assertThat(d.herkunft()).isEmpty();
        assertThat(d.semesterTyp()).isEqualTo(Semesterlage.BEIDE); // "Jedes Semester": nichts wird zu "Unbekannt"
        assertThat(d.hatWeitereAngaben()).isFalse();
    }

    @Test
    void zahlenWerdenImServiceGeprueftNichtNurImFormular() {
        ModulInfo falscheDauer = new ModulInfo(null, null, null, null, 0, null, null, null, null, null, null);
        assertThatThrownBy(() -> anlegen(profilId, "X", falscheDauer)).isInstanceOf(IllegalArgumentException.class);
        ModulInfo negativ = new ModulInfo(null, null, null, null, null, null, null, new BigDecimal("-1"), null, null, null);
        assertThatThrownBy(() -> anlegen(profilId, "X", negativ)).isInstanceOf(IllegalArgumentException.class);
        // Übungs-CP größer als die CP (hier 6 CP): unmöglich, wird nicht gespeichert; gleich viele sind erlaubt.
        ModulInfo zuViel = new ModulInfo(null, null, null, null, null, null, null, new BigDecimal("9"), null, null, null);
        assertThatThrownBy(() -> anlegen(profilId, "Y", zuViel)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nicht mehr LP haben als das ganze Modul");
        ModulInfo gleich = new ModulInfo(null, null, null, null, null, null, null, new BigDecimal("6"), null, null, null);
        assertThat(anlegen(profilId, "Y", gleich).id()).isNotNull();
    }

    @Test
    void unbekannteSemesterlageLaesstSichInJedesSemesterEinplanen() {
        ModulZeile modul = service.modulAnlegen(profilId, eingabe("Frei", Semesterlage.UNBEKANNT, null));

        // Das Profil startet im Winter: Semester 1 ist WiSe, Semester 2 SoSe.
        service.einplanen(modul.id(), 1);
        service.einplanen(modul.id(), 2);

        assertThat(service.alleModule(profilId).get(0).geplanteSemester()).containsExactly(1, 2);
        // Ein Wintermodul bleibt eingeschränkt.
        ModulZeile winter = service.modulAnlegen(profilId, eingabe("Winter", Semesterlage.WINTER, null));
        assertThatThrownBy(() -> service.einplanen(winter.id(), 2)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void dasErsteSemesterEinesProfilsKannNichtUnbekanntSein() {
        assertThatThrownBy(() -> studiengangService.profilAnlegen("X", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.UNBEKANNT)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void modulUndProfilLoeschenScheiternNichtAnDenNeuenDaten() {
        ModulInfo info = new ModulInfo("ZME", "Info", Pruefungsform.KLAUSUR, null, 60, Boolean.FALSE, "N",
                new BigDecimal("1.5"), 56, 124, 90);
        ModulZeile eins = anlegen(profilId, "Eins", info);
        anlegen(profilId, "Zwei", new ModulInfo("ZMF", null, null, null, null, null, null, null, 0, null, null));
        neuLaden();

        service.modulLoeschen(eins.id());
        neuLaden();
        assertThat(service.alleModule(profilId)).hasSize(1);

        studiengangService.profilLoeschen(profilId);
        neuLaden();
        assertThat(modulRepository.count()).isZero();
    }
}
