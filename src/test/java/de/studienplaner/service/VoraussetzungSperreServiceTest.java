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

    private static final String SPERRE_ZMA = "Zuerst musst du ZZ-ONE und ZZ-TWO bestehen.";
    private static final String TOOLTIP_ZMA = "Voraussetzung nicht erfüllt: ZZ-ONE und ZZ-TWO.";

    @Autowired
    private ModulService service;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private TestEntityManager entityManager;

    private Long profilId;
    private Long se1;
    private Long ikon;
    private Long zma;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        se1 = modul("Softwareentwicklung 1", "ZZ-ONE", null);
        ikon = modul("Konzepte", "ZZ-TWO", null);
        // ZMA setzt ZME UND ZMC voraus (zwei Zeilen)
        zma = modul("Modellierung", "ZZ-XYZ", new VoraussetzungenEingabe(List.of(List.of(se1), List.of(ikon)), null));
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
        assertThatThrownBy(() -> service.einplanen(zma, 3)).isInstanceOf(IllegalArgumentException.class)
                .hasMessage(SPERRE_ZMA);
        assertThat(service.versuche(zma)).isEmpty();
    }

    @Test
    void einModulOhneVoraussetzungenIstNichtBetroffen() {
        service.einplanen(se1, 1);
        assertThat(service.versuche(se1)).hasSize(1);
    }

    @Test
    void bestandeneModuleErfuellenDieZeilenInJedemSemester() {
        bestehen(se1, 1);
        // die zweite Zeile fehlt noch: der Grund nennt nur noch ZMC
        assertThatThrownBy(() -> service.einplanen(zma, 2)).hasMessage("Zuerst musst du ZZ-TWO bestehen.");
        bestehen(ikon, 1);
        service.einplanen(zma, 1);
        assertThat(service.versuche(zma)).hasSize(1);
    }

    @Test
    void fruehEingeplanteModuleErfuellenNurInEinemSpaeterenSemester() {
        service.einplanen(se1, 2);
        service.einplanen(ikon, 1);

        assertThatThrownBy(() -> service.einplanen(zma, 2)).hasMessage("Zuerst musst du ZZ-ONE bestehen."); // gleiches Semester
        assertThatThrownBy(() -> service.einplanen(zma, 1)).hasMessage(SPERRE_ZMA);
        service.einplanen(zma, 3); // ZME in 2 und ZMC in 1 liegen davor
        assertThat(service.versuche(zma)).hasSize(1);
    }

    @Test
    void einePlanungInEinemSpaeterenSemesterErfuelltNicht() {
        service.einplanen(se1, 4);
        service.einplanen(ikon, 1);
        assertThatThrownBy(() -> service.einplanen(zma, 3)).hasMessage("Zuerst musst du ZZ-ONE bestehen.");
    }

    @Test
    void eineZeileMitOderBrauchtNurEinsDerModule() {
        Long sem = modul("Seminar", null, null);
        Long wi5 = modul("WI 5", "ZZ-W 5", null);
        Long wiBa = modul("ZM-ABS", "ZM-ABS", new VoraussetzungenEingabe(List.of(List.of(sem, wi5)), null));
        assertThatThrownBy(() -> service.einplanen(wiBa, 3)).hasMessage("Zuerst musst du Seminar oder ZZ-W 5 bestehen.");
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
        assertThat(kandidaten).extracting(k -> k.modul().id()).contains(se1, ikon, zma);
        EinplanKandidat gesperrt = kandidaten.stream().filter(k -> k.modul().id().equals(zma)).findFirst().orElseThrow();
        assertThat(gesperrt.gesperrt()).isTrue();
        assertThat(gesperrt.sperrgrund()).isEqualTo(TOOLTIP_ZMA);
        assertThat(kandidaten.stream().filter(k -> k.modul().id().equals(se1)).findFirst().orElseThrow().gesperrt()).isFalse();
        assertThat(service.einplanbareModule(profilId, 3)).extracting(ModulZeile::id).doesNotContain(zma);
        assertThat(service.einplanbareSemester(zma)).isEmpty();
        assertThat(service.einplanenSperre(zma)).isEqualTo(TOOLTIP_ZMA);

        // Sind die Voraussetzungen früher eingeplant, ist ZMA ab Semester 3 frei (nicht mehr gesperrt).
        service.einplanen(se1, 1);
        service.einplanen(ikon, 1);
        assertThat(service.einplanKandidaten(profilId, 3).stream().filter(k -> k.modul().id().equals(zma)).findFirst()
                .orElseThrow().gesperrt()).isFalse();
        assertThat(service.einplanbareSemester(zma)).contains(2, 3).doesNotContain(1);
        assertThat(service.einplanenSperre(zma)).isNull();
        // Klausurübersicht (irgendein Semester): nur ein Grund, wenn gar kein Semester frei ist
        assertThat(service.einplanKandidaten(profilId).stream().filter(k -> k.modul().id().equals(zma)).findFirst()
                .orElseThrow().gesperrt()).isFalse();
    }

    @Test
    void ohneFreiesSemesterNenntDieKlausuruebersichtDenGrund() {
        EinplanKandidat gesperrt = service.einplanKandidaten(profilId).stream()
                .filter(k -> k.modul().id().equals(zma)).findFirst().orElseThrow();
        assertThat(gesperrt.sperrgrund()).isEqualTo(TOOLTIP_ZMA);
    }

    @Test
    void verschiebenIstGesperrtWennImZielsemesterEineVoraussetzungFehlt() {
        service.einplanen(se1, 1);
        service.einplanen(ikon, 1);
        service.einplanen(zma, 3);
        assertThatThrownBy(() -> service.planungVerschieben(zma, 3, 1)).hasMessage(SPERRE_ZMA);
        service.planungVerschieben(zma, 3, 2);
        assertThat(service.versuche(zma).get(0).semester()).isEqualTo(2);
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
                .contains("Voraussetzung fehlt: ZZ-ONE. Plane das Modul erst nach dem Bestehen.");
        // Ist ZME früher eingeplant, verschwindet der Hinweis.
        service.einplanen(se1, 1);
        neuLaden();
        assertThat(service.versucheImSemester(profilId, 3).stream().filter(z -> z.name().equals("Spaet")).findFirst().orElseThrow()
                .markierungen()).extracting(Warnung::feld).doesNotContain(WarnFeld.MODUL);
    }
}
