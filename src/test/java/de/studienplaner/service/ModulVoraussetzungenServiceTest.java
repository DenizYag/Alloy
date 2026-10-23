package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.ModulRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verbindliche Voraussetzungen im ModulService: speichern, ändern, Ziel löschen, Profil löschen. */
@DataJpaTest
@Import({ModulService.class, FehlversuchService.class, StudiengangService.class})
class ModulVoraussetzungenServiceTest {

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
    private Long se1;
    private Long ikon;
    private Long sem;
    private Long wi5;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        se1 = modul(profilId, "Softwareentwicklung 1", "InfB-SE1");
        ikon = modul(profilId, "Konzepte", "InfB-IKON");
        sem = modul(profilId, "Seminar", null);
        wi5 = modul(profilId, "WI 5", "BWL-BA-WI 5");
    }

    private Long modul(Long profil, String name, String kuerzel) {
        ModulInfo info = new ModulInfo(kuerzel, null, null, null, null, null, null, null, null, null, null);
        return service.modulAnlegen(profil, new ModulEingabe(name, 6, null, null, Semesterlage.UNBEKANNT, false, null, null, null,
                info, null)).id();
    }

    private ModulEingabe eingabe(String name, VoraussetzungenEingabe voraussetzungen) {
        return new ModulEingabe(name, 6, null, null, Semesterlage.UNBEKANNT, false, null, null, null, null, null, voraussetzungen);
    }

    private void neuLaden() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void igmoBekommtZweiGruppenUndSpeichertSieBeimAnlegen() {
        Long igmo = service.modulAnlegen(profilId, eingabe("IGMO", new VoraussetzungenEingabe(
                List.of(List.of(se1), List.of(ikon)), null))).id();
        neuLaden();

        VoraussetzungenDetail d = service.detail(igmo).voraussetzungen();
        assertThat(d.gruppen()).hasSize(2);
        assertThat(d.gruppen().get(0)).extracting(VoraussetzungenDetail.Ziel::id).containsExactly(se1);
        assertThat(d.gruppen().get(1)).extracting(VoraussetzungenDetail.Ziel::id).containsExactly(ikon);
        assertThat(d.mindestCp()).isNull();
        assertThat(d.anzeige()).isEqualTo("InfB-SE1 und InfB-IKON");
    }

    @Test
    void eineGruppeMitZweiModulenUndEineCpSchwelle() {
        Long wiBa = service.modulAnlegen(profilId, eingabe("WI-BA", new VoraussetzungenEingabe(
                List.of(List.of(sem, wi5)), 120))).id();
        neuLaden();

        VoraussetzungenDetail d = service.detail(wiBa).voraussetzungen();
        assertThat(d.gruppen()).hasSize(1);
        assertThat(d.gruppen().get(0)).extracting(VoraussetzungenDetail.Ziel::id).containsExactlyInAnyOrder(sem, wi5);
        assertThat(d.mindestCp()).isEqualTo(120);
        assertThat(d.anzeige()).contains(" oder ").endsWith("und mind. 120 LP").startsWith("(");
    }

    @Test
    void aendernErsetztOderLaesstUnveraendertUndLoeschtGruppen() {
        Long igmo = service.modulAnlegen(profilId, eingabe("IGMO", new VoraussetzungenEingabe(
                List.of(List.of(se1), List.of(ikon)), null))).id();
        neuLaden();

        // null = unverändert
        service.modulAendern(igmo, eingabe("IGMO neu", null));
        neuLaden();
        assertThat(service.detail(igmo).voraussetzungen().gruppen()).hasSize(2);

        // Gruppe löschen (eine Gruppe weniger) und Schwelle setzen
        service.modulAendern(igmo, eingabe("IGMO neu", new VoraussetzungenEingabe(List.of(List.of(se1)), 60)));
        neuLaden();
        VoraussetzungenDetail d = service.detail(igmo).voraussetzungen();
        assertThat(d.gruppen()).hasSize(1);
        assertThat(d.mindestCp()).isEqualTo(60);

        // alles entfernen
        service.modulAendern(igmo, eingabe("IGMO neu", VoraussetzungenEingabe.KEINE));
        neuLaden();
        assertThat(service.detail(igmo).voraussetzungen().istLeer()).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from voraussetzung_ziel", Integer.class)).isZero();
    }

    @Test
    void altmoduleOhneVoraussetzungenBleibenUnveraendert() {
        assertThat(service.detail(se1).voraussetzungen().istLeer()).isTrue();
        service.modulAendern(se1, eingabe("Softwareentwicklung 1", null));
        neuLaden();
        assertThat(service.detail(se1).voraussetzungen()).isEqualTo(VoraussetzungenDetail.LEER);
    }

    @Test
    void selbstverweisDoppeltFremdesProfilUndSchwelleWerdenNichtGespeichert() {
        Long igmo = service.modulAnlegen(profilId, eingabe("IGMO", null)).id();
        assertThatThrownBy(() -> service.modulAendern(igmo, eingabe("IGMO", new VoraussetzungenEingabe(
                List.of(List.of(igmo)), null)))).hasMessage("Ein Modul kann nicht sich selbst voraussetzen.");
        assertThatThrownBy(() -> service.modulAendern(igmo, eingabe("IGMO", new VoraussetzungenEingabe(
                List.of(List.of(se1), List.of(se1)), null)))).hasMessage("Ein Modul steht nur einmal in den Voraussetzungen.");
        assertThatThrownBy(() -> service.modulAendern(igmo, eingabe("IGMO", new VoraussetzungenEingabe(
                List.of(List.of(se1)), 0)))).hasMessageContaining("zwischen 1 und");
        Long anderesProfil = studiengangService.profilAnlegen("Mathe", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER)
                .getId();
        Long fremd = modul(anderesProfil, "Analysis", null);
        assertThatThrownBy(() -> service.modulAendern(igmo, eingabe("IGMO", new VoraussetzungenEingabe(
                List.of(List.of(fremd)), null)))).hasMessage("Voraussetzungen können nur Module dieses Profils sein.");
        neuLaden();
        assertThat(service.detail(igmo).voraussetzungen().istLeer()).isTrue();
    }

    @Test
    void einKreisWirdGemeldetAberGespeichert() {
        Long a = service.modulAnlegen(profilId, eingabe("A", null)).id();
        Long b = service.modulAnlegen(profilId, eingabe("B", new VoraussetzungenEingabe(List.of(List.of(a)), null))).id();
        assertThat(service.voraussetzungsKreis(profilId, a, List.of(List.of(b)))).isTrue();
        assertThat(service.voraussetzungsKreis(profilId, null, List.of(List.of(b)))).isFalse();
        service.modulAendern(a, eingabe("A", new VoraussetzungenEingabe(List.of(List.of(b)), null))); // erlaubt
        neuLaden();
        assertThat(service.detail(a).voraussetzungen().gruppen()).hasSize(1);
    }

    @Test
    void wirdEinZielmodulGeloeschenVerschwindetDieVoraussetzungUndLeereGruppenFallenWeg() {
        Long igmo = service.modulAnlegen(profilId, eingabe("IGMO", new VoraussetzungenEingabe(
                List.of(List.of(se1), List.of(sem, wi5)), null))).id();
        neuLaden();
        assertThat(service.voraussetzungFuer(se1)).containsExactly("IGMO");
        assertThat(service.voraussetzungFuer(igmo)).isEmpty();

        service.modulLoeschen(se1); // Gruppe 1 wird leer und fällt weg
        neuLaden();
        VoraussetzungenDetail d = service.detail(igmo).voraussetzungen();
        assertThat(d.gruppen()).hasSize(1);
        assertThat(d.gruppen().get(0)).hasSize(2);

        service.modulLoeschen(sem); // aus der Gruppe entfernt, WI 5 bleibt
        neuLaden();
        assertThat(service.detail(igmo).voraussetzungen().gruppen().get(0)).extracting(VoraussetzungenDetail.Ziel::id)
                .containsExactly(wi5);
        assertThat(modulRepository.findById(igmo)).isPresent();
    }

    @Test
    void einModulMitVoraussetzungenLaesstSichLoeschenUndDasProfilAuch() {
        Long igmo = service.modulAnlegen(profilId, eingabe("IGMO", new VoraussetzungenEingabe(
                List.of(List.of(se1), List.of(ikon)), 120))).id();
        neuLaden();
        service.modulLoeschen(igmo);
        neuLaden();
        assertThat(jdbc.queryForObject("select count(*) from voraussetzungsgruppe", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from voraussetzung_ziel", Integer.class)).isZero();

        service.modulAnlegen(profilId, eingabe("IGMO", new VoraussetzungenEingabe(List.of(List.of(se1), List.of(sem, wi5)), 120)));
        neuLaden();
        assertThat(jdbc.queryForObject("select count(*) from voraussetzung_ziel", Integer.class)).isEqualTo(3);
        studiengangService.profilLoeschen(profilId); // Fremdschlüssel der Join-Tabelle: Modul und Profil gehen mit
        neuLaden();
        assertThat(jdbc.queryForObject("select count(*) from voraussetzungsgruppe", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from voraussetzung_ziel", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from modul", Integer.class)).isZero();
    }

    @Test
    void dieKandidatenSindAlleModuleDesProfils() {
        assertThat(service.voraussetzungsKandidaten(profilId)).extracting(VoraussetzungenDetail.Ziel::id)
                .containsExactlyInAnyOrder(se1, ikon, sem, wi5);
    }
}
