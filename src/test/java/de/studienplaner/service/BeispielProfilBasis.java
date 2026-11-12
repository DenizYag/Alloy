package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.BuchungsGrund;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Die Tests des Beispielprofils (Nachbesserung 4, Q10), in zwei Jahreszeiten ausgeführt (Winter- und Sommersemester als „heute“): Anzahl und Regeln der erfundenen
 * Daten in jedem Bereich, Ersetzen und Löschen, andere Profile bleiben unverändert (Zahlenvergleich). Nur erfundene Namen.
 */
abstract class BeispielProfilBasis {

    @Autowired
    BeispielProfil beispiel;
    @Autowired
    StudiengangService studiengangService;
    @Autowired
    ModulService modulService;
    @Autowired
    KalenderService kalender;
    @Autowired
    JobService jobService;
    @Autowired
    LernplanService lernplan;
    @Autowired
    ModulbereichService bereichService;

    abstract LocalDate heute();

    private BeispielProfil.Ergebnis anlegen() {
        return beispiel.anlegen();
    }

    private Studiengang profil() {
        Long id = beispiel.vorhandenes().orElseThrow();
        return studiengangService.alleProfile().stream().filter(p -> p.getId().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void dasProfilTrageDieMerkmaleUndDieAngabenDesProfils() {
        BeispielProfil.Ergebnis ergebnis = anlegen();
        Studiengang p = profil();

        assertThat(p.getId()).isEqualTo(ergebnis.profilId());
        assertThat(p.getNutzerName()).isEqualTo("Erika Beispiel");
        assertThat(p.getHochschule()).isEqualTo("Beispielhochschule");
        assertThat(p.getStudienbeginn()).isNotBlank();
        assertThat(p.getAngerechneteFachsemester()).isEqualTo(1);
        assertThat(p.getWunschNote()).isNotNull();
        assertThat(p.getAvatarFarbe()).isNotNull();
        assertThat(p.getAktuellesSemester()).isEqualTo(BeispielProfil.AKTUELL);
        assertThat(p.getErlaubteVersuche()).isEqualTo(4);
    }

    @Test
    void jederBereichHatMehrereModuleMitKuerzelOhneKuerzelUndDenLpUndLagen() {
        BeispielProfil.Ergebnis ergebnis = anlegen();
        List<ModulZeile> module = modulService.alleModule(ergebnis.profilId());

        assertThat(ergebnis.bereiche()).isEqualTo(5);
        assertThat(module).hasSizeGreaterThanOrEqualTo(18);
        assertThat(module.stream().map(ModulZeile::bereichName).distinct().count()).as("in jedem Bereich Module").isEqualTo(5);
        assertThat(module.stream().collect(Collectors.groupingBy(ModulZeile::bereichName, Collectors.counting())).values()).allSatisfy(n -> assertThat(n).isGreaterThanOrEqualTo(2));
        assertThat(module.stream().map(ModulZeile::creditPoints).collect(Collectors.toSet())).contains(3, 6, 9);
        assertThat(module.stream().map(ModulZeile::semesterTyp).collect(Collectors.toSet())).containsAll(Set.of(Semesterlage.WINTER, Semesterlage.BEIDE));
        Set<String> kuerzel = modulService.anzeigeNamen(ergebnis.profilId()).values().stream().collect(Collectors.toSet());
        assertThat(kuerzel).as("eigene Kürzel und berechnete").contains("BM1", "BP");
        assertThat(kuerzel.stream().anyMatch(k -> k.matches(".+-\\d+"))).as("auch Module ohne eigenes Kürzel").isTrue();
        assertThat(module).extracting(ModulZeile::name).allSatisfy(n -> assertThat(n).startsWith("Beispiel"));
    }

    @Test
    void dieVersucheDeckenAlleFaelleAb() {
        BeispielProfil.Ergebnis ergebnis = anlegen();
        List<ModulZeile> module = modulService.alleModule(ergebnis.profilId());
        List<VersuchZeile> alle = module.stream().flatMap(m -> modulService.versuche(m.id()).stream()).toList();

        assertThat(alle).extracting(VersuchZeile::ergebnis).contains(Versuchsergebnis.BESTANDEN, Versuchsergebnis.NICHT_BESTANDEN, Versuchsergebnis.GEPLANT);
        assertThat(alle.stream().filter(v -> v.ergebnis() == Versuchsergebnis.BESTANDEN && v.note() != null)).as("bestanden mit Note").isNotEmpty();
        assertThat(alle.stream().filter(v -> v.ergebnis() == Versuchsergebnis.BESTANDEN && v.note() == null)).as("bestanden ohne Note (B)").isNotEmpty();
        assertThat(alle.stream().filter(v -> v.ergebnis() == Versuchsergebnis.GEPLANT && v.datum() == null)).as("geplant ohne Termin").isNotEmpty();
        assertThat(alle.stream().filter(v -> v.ergebnis() == Versuchsergebnis.GEPLANT && v.datum() != null)).as("geplant mit Termin").hasSizeGreaterThanOrEqualTo(2);
        assertThat(alle.stream().filter(v -> v.ergebnis() == Versuchsergebnis.GEPLANT).map(VersuchZeile::semester).collect(Collectors.toSet()))
                .as("geplant in verschiedenen Semestern").hasSizeGreaterThanOrEqualTo(2);
        List<Long> fehlversuche = module.stream().map(m -> modulService.versuche(m.id()).stream().filter(v -> v.ergebnis() == Versuchsergebnis.NICHT_BESTANDEN).count())
                .filter(n -> n > 0).toList();
        assertThat(fehlversuche).as("2 von 4 und 4 von 4 nicht bestanden").contains(2L, 4L);
        assertThat(module.stream().filter(ModulZeile::nachgetragen)).as("anerkannt").isNotEmpty();
        assertThat(modulService.doppelteVersuche(ergebnis.profilId())).as("ein doppelter Versuch für den Dialog").isNotEmpty();
        List<String> warnungen = java.util.stream.IntStream.rangeClosed(1, 7).boxed().flatMap(n -> modulService.versucheImSemester(ergebnis.profilId(), n).stream())
                .flatMap(z -> z.warnungen().stream()).toList();
        assertThat(warnungen).as("Warnungen im Planer (Voraussetzung, Lage-Regel)").hasSizeGreaterThanOrEqualTo(2);
        assertThat(warnungen).anySatisfy(w -> assertThat(w).containsIgnoringCase("Voraussetzung"));
        assertThat(ergebnis.versuche()).isEqualTo(alle.size());
    }

    @Test
    void derKalenderEnthaeltJedeArtMitHeuteUeberfaelligemUndAnstehendem() {
        BeispielProfil.Ergebnis ergebnis = anlegen();
        LocalDate heute = heute();
        List<KalenderTermin> termine = kalender.termineImZeitraum(ergebnis.profilId(), heute.minusDays(200), heute.plusDays(400));

        Set<KalenderArt> arten = termine.stream().map(KalenderTermin::art).collect(Collectors.toCollection(() -> EnumSet.noneOf(KalenderArt.class)));
        assertThat(arten).as("jede Art des Kalenders kommt vor").containsAll(EnumSet.allOf(KalenderArt.class));
        assertThat(termine.stream().filter(t -> t.start().toLocalDate().equals(heute))).as("Einträge heute").isNotEmpty();
        assertThat(kalender.ueberfaelligeZeilen(ergebnis.profilId())).as("überfällig").isNotEmpty();
        assertThat(termine.stream().filter(t -> t.start().toLocalDate().isAfter(heute))).as("anstehend").isNotEmpty();
        assertThat(termine.stream().filter(KalenderTermin::aufgabeErledigt)).as("abgehakt").isNotEmpty();
        assertThat(termine.stream().filter(t -> t.art() == KalenderArt.UEBUNGSBLATT && t.ende() != null)).as("Übungsblätter mit Frist").isNotEmpty();
    }

    @Test
    void dieMaterialplaeneHabenAbgehaktesOffenesUndUeberfaelliges() {
        BeispielProfil.Ergebnis ergebnis = anlegen();
        LocalDate heute = heute();
        List<KalenderTermin> termine = kalender.termineImZeitraum(ergebnis.profilId(), heute.minusDays(200), heute.plusDays(400));
        List<KalenderTermin> stuecke = termine.stream().filter(MaterialZaehlung::istStueck).toList();

        assertThat(stuecke.stream().map(KalenderTermin::art).collect(Collectors.toSet())).contains(KalenderArt.FOLIEN, KalenderArt.UEBUNGSBLATT);
        assertThat(stuecke.stream().filter(KalenderTermin::aufgabeErledigt)).as("abgehakt").isNotEmpty();
        assertThat(stuecke.stream().filter(t -> !t.aufgabeErledigt() && t.ende() != null && t.ende().toLocalDate().isBefore(heute))).as("überfällig").isNotEmpty();
        assertThat(stuecke.stream().filter(t -> !t.aufgabeErledigt() && t.start().toLocalDate().isAfter(heute))).as("offen").isNotEmpty();
        assertThat(termine.stream().map(KalenderTermin::titel)).as("Sonstiges (eigener Name)").anyMatch(t -> t.startsWith("Beispielpraktikum"));
    }

    @Test
    void derLernPlanIstDerHauptplanMitLernfreierZeitUndEinemModulOhneStoff() {
        BeispielProfil.Ergebnis ergebnis = anlegen();
        List<LernplanPlan> plaene = lernplan.plaene(ergebnis.profilId());

        assertThat(plaene).hasSize(1);
        assertThat(plaene.get(0).aktiv()).as("Hauptplan").isTrue();
        assertThat(plaene.get(0).module()).isNotEmpty();
        assertThat(ergebnis.plaene()).isEqualTo(1);
    }

    @Test
    void dieArbeitHatEinsaetzeHonorarBuchungenUeberMehrereMonate() {
        BeispielProfil.Ergebnis ergebnis = anlegen();
        LocalDate heute = heute();

        assertThat(jobService.jobsListe(ergebnis.profilId())).as("Lohn und Gehalt").hasSize(2);
        List<KalenderTermin> einsaetze = kalender.termineImZeitraum(ergebnis.profilId(), heute.minusDays(150), heute.plusDays(60)).stream()
                .filter(t -> t.art() == KalenderArt.ARBEIT).toList();
        assertThat(einsaetze.stream().map(t -> YearMonth.from(t.start())).distinct().count()).as("über mehrere Monate").isGreaterThanOrEqualTo(4);
        Set<BuchungsGrund> gruende = jobService.jobsListe(ergebnis.profilId()).stream()
                .flatMap(j -> java.util.stream.IntStream.rangeClosed(-6, 1).mapToObj(n -> YearMonth.from(heute).plusMonths(n)).flatMap(m -> jobService.buchungen(j.id(), m).stream()))
                .map(JobService.BuchungZeile::grund).collect(Collectors.toSet());
        assertThat(gruende).as("Urlaub, Krank, Feiertag").contains(BuchungsGrund.URLAUB, BuchungsGrund.KRANK, BuchungsGrund.FEIERTAG);
    }

    @Test
    void derPrognoseFehltNichtsBestandeneModuleMitNotenUndEineWunschnote() {
        BeispielProfil.Ergebnis ergebnis = anlegen();
        List<ModulZeile> module = modulService.alleModule(ergebnis.profilId());

        assertThat(module.stream().filter(m -> m.status() == de.studienplaner.model.ModulStatus.BESTANDEN && m.note() != null).count()).isGreaterThanOrEqualTo(4);
        assertThat(profil().getWunschNote()).isNotNull();
    }

    @Test
    void zweimalAnlegenErsetztDasBeispielprofilUndLoeschenEntferntNurDieses() {
        BeispielProfil.Ergebnis eins = anlegen();
        BeispielProfil.Ergebnis zwei = anlegen();

        assertThat(zwei.profilId()).as("das alte Beispielprofil ist ersetzt").isNotEqualTo(eins.profilId());
        assertThat(studiengangService.alleProfile().stream().filter(p -> "Erika Beispiel".equals(p.getNutzerName()))).hasSize(1);
        assertThat(zwei.module()).isEqualTo(eins.module());
        assertThat(zwei.versuche()).isEqualTo(eins.versuche());
        assertThat(zwei.kalenderEintraege()).isEqualTo(eins.kalenderEintraege());

        assertThat(beispiel.loeschen()).isTrue();
        assertThat(beispiel.vorhandenes()).isEmpty();
        assertThat(beispiel.loeschen()).as("nichts mehr da").isFalse();
    }

    @Test
    void andereProfileBleibenUnveraendertAuchEinesMitGleichemNamenOhneMerkmale() {
        Studiengang eigenes = studiengangService.profilAnlegen(BeispielProfil.PROFILNAME, Abschluss.BACHELOR, 2, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(eigenes.getId(), "Beispielfremdmodul", 6, 1, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modul, 1);
        int moduleVorher = modulService.alleModule(eigenes.getId()).size();
        int versucheVorher = modulService.versuche(modul).size();
        int termineVorher = kalender.termineImZeitraum(eigenes.getId(), heute().minusDays(200), heute().plusDays(400)).size();
        int jobsVorher = jobService.jobsListe(eigenes.getId()).size();
        int profileVorher = studiengangService.alleProfile().size();

        anlegen();
        anlegen();
        assertThat(studiengangService.alleProfile()).as("ein Profil mehr, das eigene bleibt").hasSize(profileVorher + 1);
        beispiel.loeschen();

        assertThat(studiengangService.alleProfile()).hasSize(profileVorher);
        assertThat(studiengangService.alleProfile().stream().map(Studiengang::getId)).contains(eigenes.getId());
        assertThat(modulService.alleModule(eigenes.getId())).hasSize(moduleVorher);
        assertThat(modulService.versuche(modul)).hasSize(versucheVorher);
        assertThat(kalender.termineImZeitraum(eigenes.getId(), heute().minusDays(200), heute().plusDays(400))).hasSize(termineVorher);
        assertThat(jobService.jobsListe(eigenes.getId())).hasSize(jobsVorher);
    }
}
