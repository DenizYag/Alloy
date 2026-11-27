package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.ModulRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Jedes Feld, das der Handbuch-Parser liefert, kommt im importierten Modul an; was fehlt, bleibt leer (erfundene Daten, H2). */
@DataJpaTest
@Import({ImportService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class,
        StatistikService.class, PrognoseService.class, EinstellungService.class, KlausurService.class, PlanerService.class})
class ImportFeldTest {

    @Autowired
    private ImportService importService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private ModulRepository modulRepository;

    private static HandbuchModul modul(String kuerzel, String titel, boolean voll) {
        Map<ModulFeld, Herkunft> h = new EnumMap<>(ModulFeld.class);
        if (voll) {
            for (ModulFeld f : ModulFeld.values()) {
                if (f != ModulFeld.EIGENER_LERNAUFWAND) {
                    h.put(f, Herkunft.PDF);
                }
            }
        }
        return voll
                ? new HandbuchModul(kuerzel, titel, HandbuchModul.Typ.PFLICHT, 3, new BigDecimal("6"), new BigDecimal("1.5"), 56, 124,
                "Keine", List.of(), false, null, Pruefungsform.KLAUSUR, 90, Boolean.TRUE, "Übungsblätter", "benotet",
                Semesterlage.WINTER, false, h, 1, "Lehreinheit Beispiel")
                : new HandbuchModul(kuerzel, titel, HandbuchModul.Typ.PFLICHT, null, new BigDecimal("6"), null, null, null, null,
                List.of(), false, null, null, null, null, null, null, Semesterlage.UNBEKANNT, true, h, 2, "Lehreinheit Beispiel");
    }

    @Test
    void jedesGelieferteFeldKommtAnUndFehlendeBleibenLeer() {
        HandbuchErgebnis handbuch = new HandbuchErgebnis("Bachelor Beispiel", null, false,
                List.of(modul("QQ-V", "Voll", true), modul("QQ-L", "Leer", false)), List.of());
        ImportErgebnis e = ImportServiceTest.importPaket(importService, ImportVorschau.erstellen(null, handbuch).paket(new ImportAuswahl()));

        Long vollId = modulService.alleModule(e.profilId()).stream().filter(m -> m.name().equals("Voll")).findFirst().orElseThrow().id();
        ModulDetail voll = modulService.detail(vollId);
        ModulInfo i = voll.info();
        assertThat(i.kuerzel()).isEqualTo("QQ-V");
        assertThat(i.studienleistung()).isEqualTo("Übungsblätter");
        assertThat(i.pruefungsform()).isEqualTo(Pruefungsform.KLAUSUR);
        assertThat(i.pruefungMinuten()).isEqualTo(90);
        assertThat(i.muendlichMoeglich()).isTrue();
        assertThat(i.benotung()).isEqualTo("benotet");
        assertThat(i.uebungsCp()).isEqualByComparingTo("1.5");
        assertThat(i.praesenzStunden()).isEqualTo(56);
        assertThat(i.selbststudiumStunden()).isEqualTo(124);
        assertThat(voll.semesterTyp()).isEqualTo(Semesterlage.WINTER);
        assertThat(modulRepository.findById(vollId).map(Modul::getRegelsemester)).contains(3);
        assertThat(voll.herkunft().keySet()).contains(ModulFeld.KUERZEL, ModulFeld.SEMESTERLAGE, ModulFeld.STUDIENLEISTUNG,
                ModulFeld.PRUEFUNGSFORM, ModulFeld.PRUEFUNGSDAUER, ModulFeld.MUENDLICH_MOEGLICH, ModulFeld.BENOTUNG,
                ModulFeld.UEBUNGS_CP, ModulFeld.PRAESENZ, ModulFeld.SELBSTSTUDIUM);

        Long leerId = modulService.alleModule(e.profilId()).stream().filter(m -> m.name().equals("Leer")).findFirst().orElseThrow().id();
        ModulInfo leer = modulService.detail(leerId).info();
        assertThat(leer.studienleistung()).isNull();
        assertThat(leer.pruefungsform()).isNull();
        assertThat(leer.pruefungMinuten()).isNull();
        assertThat(leer.muendlichMoeglich()).isNull();
        assertThat(leer.praesenzStunden()).isNull();
        assertThat(leer.selbststudiumStunden()).isNull();
        assertThat(modulRepository.findById(leerId).map(Modul::getRegelsemester)).isEmpty();
    }
}
