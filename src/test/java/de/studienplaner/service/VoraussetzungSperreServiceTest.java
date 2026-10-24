package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuchsergebnis;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Die Sperre im Planer: Ein Modul lässt sich nicht einplanen, solange eine Zeile seiner Voraussetzungen nicht erfüllt ist. */
@DataJpaTest
@Import({ModulService.class, FehlversuchService.class, StudiengangService.class, PlanerService.class, StatistikService.class,
        ModulbereichService.class})
class VoraussetzungSperreServiceTest {

    private static final String SPERRE_IGMO = "Zuerst musst du InfB-SE1 und InfB-IKON bestehen.";
    private static final String TOOLTIP_IGMO = "Voraussetzung nicht erfüllt: InfB-SE1 und InfB-IKON.";

    @Autowired
    private ModulService service;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private TestEntityManager entityManager;

    private Long profilId;
    private Long se1;
    private Long ikon;
    private Long igmo;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        se1 = modul("Softwareentwicklung 1", "InfB-SE1", null);
        ikon = modul("Konzepte", "InfB-IKON", null);
        // IGMO setzt SE1 UND IKON voraus (zwei Zeilen)
        igmo = modul("Modellierung", "InfB-IGMO", new VoraussetzungenEingabe(List.of(List.of(se1), List.of(ikon)), null));
    }

    private Long modul(String name, String kuerzel, VoraussetzungenEingabe voraussetzungen) {
        ModulInfo info = new ModulInfo(kuerzel, null, null, null, null, null, null, null, null, null, null);
        return service.modulAnlegen(profilId, new ModulEingabe(name, 6, null, null, Semesterlage.BEIDE, false, null, null, null,
                info, null, voraussetzungen)).id();
    }

    private void neuLaden() {
        entityManager.flush();
        entityManager.clear();
    }

    private void bestehen(Long modulId, int semester) {
        service.einplanen(modulId, semester);
        entityManager.flush(); // der Versuch bekommt erst jetzt seine Id
        service.ergebnisAendern(service.versuche(modulId).get(0).id(), Versuchsergebnis.BESTANDEN, 2.0);
    }

    @Test
    void ohneErfuellteVoraussetzungLaesstSichDasModulNichtEinplanen() {
        assertThatThrownBy(() -> service.einplanen(igmo, 3)).isInstanceOf(IllegalArgumentException.class)
                .hasMessage(SPERRE_IGMO);
        assertThat(service.versuche(igmo)).isEmpty();
    }

    @Test
    void einModulOhneVoraussetzungenIstNichtBetroffen() {
        service.einplanen(se1, 1);
        assertThat(service.versuche(se1)).hasSize(1);
    }

    @Test
    void bestandeneModuleErfuellenDieZeilenInJedemSemester() {
        bestehen(se1, 1);
        // die zweite Zeile fehlt noch: der Grund nennt nur noch IKON
        assertThatThrownBy(() -> service.einplanen(igmo, 2)).hasMessage("Zuerst musst du InfB-IKON bestehen.");
        bestehen(ikon, 1);
        service.einplanen(igmo, 1);
        assertThat(service.versuche(igmo)).hasSize(1);
    }

    @Test
    void fruehEingeplanteModuleErfuellenNurInEinemSpaeterenSemester() {
        service.einplanen(se1, 2);
        service.einplanen(ikon, 1);

        assertThatThrownBy(() -> service.einplanen(igmo, 2)).hasMessage("Zuerst musst du InfB-SE1 bestehen."); // gleiches Semester
        assertThatThrownBy(() -> service.einplanen(igmo, 1)).hasMessage(SPERRE_IGMO);
        service.einplanen(igmo, 3); // SE1 in 2 und IKON in 1 liegen davor
        assertThat(service.versuche(igmo)).hasSize(1);
    }

    @Test
    void einePlanungInEinemSpaeterenSemesterErfuelltNicht() {
        service.einplanen(se1, 4);
        service.einplanen(ikon, 1);
        assertThatThrownBy(() -> service.einplanen(igmo, 3)).hasMessage("Zuerst musst du InfB-SE1 bestehen.");
    }

    @Test
    void eineZeileMitOderBrauchtNurEinsDerModule() {
        Long sem = modul("Seminar", null, null);
        Long wi5 = modul("WI 5", "BWL-BA-WI 5", null);
        Long wiBa = modul("WI-BA", "WI-BA", new VoraussetzungenEingabe(List.of(List.of(sem, wi5)), null));
        assertThatThrownBy(() -> service.einplanen(wiBa, 3)).hasMessage("Zuerst musst du Seminar oder BWL-BA-WI 5 bestehen.");
        bestehen(wi5, 1);
        service.einplanen(wiBa, 2);
        assertThat(service.versuche(wiBa)).hasSize(1);
    }

    @Test
    void dieSchwelleZaehltBestandeneUndFruehEingeplanteLp() {
        Long abschluss = modul("Abschluss", "ABS", new VoraussetzungenEingabe(List.of(), 12));
        assertThatThrownBy(() -> service.einplanen(abschluss, 2))
                .hasMessage("Dafür brauchst du mindestens 12 LP (bisher 0 LP).");
        bestehen(se1, 1); // 6 LP bestanden
        assertThatThrownBy(() -> service.einplanen(abschluss, 2))
                .hasMessage("Dafür brauchst du mindestens 12 LP (bisher 6 LP).");
        service.einplanen(ikon, 1); // 6 LP in einem früheren Semester eingeplant: 12 reichen
        service.einplanen(abschluss, 2);
        assertThat(service.versuche(abschluss)).hasSize(1);
        // im selben Semester eingeplante Module zählen nicht
        assertThatThrownBy(() -> service.einplanen(abschluss, 1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void dieAuswahlZeigtGesperrteModuleMitGrundUndDieAlteListeLaesstSieWeg() {
        List<EinplanKandidat> kandidaten = service.einplanKandidaten(profilId, 3);
        assertThat(kandidaten).extracting(k -> k.modul().id()).contains(se1, ikon, igmo);
        EinplanKandidat gesperrt = kandidaten.stream().filter(k -> k.modul().id().equals(igmo)).findFirst().orElseThrow();
        assertThat(gesperrt.gesperrt()).isTrue();
        assertThat(gesperrt.sperrgrund()).isEqualTo(TOOLTIP_IGMO);
        assertThat(kandidaten.stream().filter(k -> k.modul().id().equals(se1)).findFirst().orElseThrow().gesperrt()).isFalse();
        assertThat(service.einplanbareModule(profilId, 3)).extracting(ModulZeile::id).doesNotContain(igmo);
        assertThat(service.einplanbareSemester(igmo)).isEmpty();
        assertThat(service.einplanenSperre(igmo)).isEqualTo(TOOLTIP_IGMO);

        // Sind die Voraussetzungen früher eingeplant, ist IGMO ab Semester 3 frei (nicht mehr gesperrt).
        service.einplanen(se1, 1);
        service.einplanen(ikon, 1);
        assertThat(service.einplanKandidaten(profilId, 3).stream().filter(k -> k.modul().id().equals(igmo)).findFirst()
                .orElseThrow().gesperrt()).isFalse();
        assertThat(service.einplanbareSemester(igmo)).contains(2, 3).doesNotContain(1);
        assertThat(service.einplanenSperre(igmo)).isNull();
        // Klausurübersicht (irgendein Semester): nur ein Grund, wenn gar kein Semester frei ist
        assertThat(service.einplanKandidaten(profilId).stream().filter(k -> k.modul().id().equals(igmo)).findFirst()
                .orElseThrow().gesperrt()).isFalse();
    }

    @Test
    void ohneFreiesSemesterNenntDieKlausuruebersichtDenGrund() {
        EinplanKandidat gesperrt = service.einplanKandidaten(profilId).stream()
                .filter(k -> k.modul().id().equals(igmo)).findFirst().orElseThrow();
        assertThat(gesperrt.sperrgrund()).isEqualTo(TOOLTIP_IGMO);
    }

    @Test
    void verschiebenIstGesperrtWennImZielsemesterEineVoraussetzungFehlt() {
        service.einplanen(se1, 1);
        service.einplanen(ikon, 1);
        service.einplanen(igmo, 3);
        assertThatThrownBy(() -> service.planungVerschieben(igmo, 3, 1)).hasMessage(SPERRE_IGMO);
        service.planungVerschieben(igmo, 3, 2);
        assertThat(service.versuche(igmo).get(0).semester()).isEqualTo(2);
    }

    @Test
    void einBestehenderPlanOhneErfuellteVoraussetzungBleibtUndTraegtDenHinweis() {
        Long spaet = modul("Spaet", "SPAET", null);
        service.einplanen(spaet, 3);
        // erst jetzt bekommt das Modul eine Voraussetzung: der Versuch bleibt eingeplant, nichts geht verloren
        service.modulAendern(spaet, new ModulEingabe("Spaet", 6, null, null, Semesterlage.BEIDE, false, null, null, null, null, null,
                new VoraussetzungenEingabe(List.of(List.of(se1)), null)));
        neuLaden();

        assertThat(service.versuche(spaet)).hasSize(1);
        PlanerZeile zeile = service.versucheImSemester(profilId, 3).stream().filter(z -> z.name().equals("Spaet")).findFirst()
                .orElseThrow();
        assertThat(zeile.markierungen()).extracting(Warnung::feld).contains(WarnFeld.MODUL);
        assertThat(zeile.markierungen()).extracting(Warnung::text)
                .contains("Voraussetzung fehlt: InfB-SE1. Plane das Modul erst nach dem Bestehen.");
        // Ist SE1 früher eingeplant, verschwindet der Hinweis.
        service.einplanen(se1, 1);
        neuLaden();
        assertThat(service.versucheImSemester(profilId, 3).stream().filter(z -> z.name().equals("Spaet")).findFirst().orElseThrow()
                .markierungen()).extracting(Warnung::feld).doesNotContain(WarnFeld.MODUL);
    }
}
