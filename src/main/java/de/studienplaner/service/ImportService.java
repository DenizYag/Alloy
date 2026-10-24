package de.studienplaner.service;

import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Legt aus einem {@link ImportPaket} ein NEUES Profil an (eine Transaktion: alles oder nichts). Ein vorhandenes Profil wird nie
 * verändert; ein erneuter Import erzeugt ein weiteres Profil. Der Service nutzt nur die vorhandenen Services und ihre Regeln
 * (Bereiche, Module, Plausibilität, Voraussetzungen); es gibt keine zweite Logik. Der Importtext und das PDF werden nicht gespeichert.
 */
@Service
@Transactional
public class ImportService {

    private final StudiengangService studiengangService;
    private final ModulbereichService modulbereichService;
    private final ModulService modulService;

    public ImportService(StudiengangService studiengangService, ModulbereichService modulbereichService, ModulService modulService) {
        this.studiengangService = studiengangService;
        this.modulbereichService = modulbereichService;
        this.modulService = modulService;
    }

    /** Der Name, den ein neues Importprofil bekäme: "Stine-Import", bei Kollision "Stine-Import 2" usw. */
    @Transactional(readOnly = true)
    public String freierProfilName() {
        List<String> vorhanden = studiengangService.alleProfile().stream().map(Studiengang::getName).toList();
        String name = ImportText.PROFIL_NAME;
        for (int n = 2; enthaelt(vorhanden, name); n++) {
            name = ImportText.PROFIL_NAME + " " + n;
        }
        return name;
    }

    /** Gibt es schon ein Profil aus einem früheren Import? Dann liefert die Anzeige den Hinweis vor dem Import. */
    @Transactional(readOnly = true)
    public String dublettenHinweis() {
        for (Studiengang profil : studiengangService.alleProfile()) {
            if (profil.getName().equals(ImportText.PROFIL_NAME) || profil.getName().matches(ImportText.PROFIL_NAME + " \\d+")) {
                return ImportText.bereitsImportiert(profil.getName());
            }
        }
        return null;
    }

    /** Legt Profil, Bereiche, Module, Ergebnisse und Voraussetzungen an; bei einem Fehler bleibt nichts zurück. */
    public ImportErgebnis importieren(ImportPaket paket) {
        String hinweis = dublettenHinweis();
        List<ImportWarnung> warnungen = new ArrayList<>(paket.warnungen());
        String name = freierProfilName();
        Studiengang profil = studiengangService.profilAnlegen(name, paket.abschluss(), 1, paket.gesamtCp(),
                paket.regelstudienzeit(), 0, 4, Semesterlage.WINTER);

        Map<Integer, Long> modulIds = new HashMap<>();
        Map<Integer, ImportPaket.Modul> nachNr = new HashMap<>();
        Map<Integer, Long> bereichIds = new HashMap<>();
        int bestandenMitNote = 0;
        int bestandenOhneNote = 0;
        for (ImportPaket.Bereich b : paket.bereiche()) {
            Modulbereich bereich = modulbereichService.modulbereichAnlegen(profil.getId(), b.name(), b.mindestCp(), b.pflichtbereich(),
                    null, null, 0, b.wertung(), b.farbe());
            for (ImportPaket.Modul m : b.module()) {
                ModulInfo info = m.info();
                boolean bestanden = m.bestanden();
                Double note = m.note();
                // Unmögliche Werte werden nicht gespeichert (Plausibilität); hier vorab prüfen, damit der Import nicht an einer
                // einzelnen Angabe scheitert. Die Prüfung ist rein und markiert keine Transaktion als fehlgeschlagen.
                try {
                    ModulInfoRegeln.pruefen(ModulInfoRegeln.bereinigt(info), m.cp());
                } catch (IllegalArgumentException unmoeglich) {
                    warnungen.add(ImportWarnung.nichtUebernommen(0, ImportText.angabenVerworfen(m.name(), unmoeglich.getMessage())));
                    info = new ModulInfo(info.kuerzel(), null, null, null, null, null, null, null, null, null, null);
                }
                if (note != null) {
                    try {
                        FehlversuchService.pruefeOptionaleNote(note);
                    } catch (IllegalArgumentException ungueltig) {
                        warnungen.add(new ImportWarnung(0, ImportText.noteVerworfen(m.name())));
                        note = null;
                    }
                }
                Long id = modulService.modulAnlegen(profil.getId(), new ModulEingabe(m.name(), m.cp(), regelsemester(m), bereich.getId(),
                        m.semesterlage(), bestanden, note, null, null, info, m.herkunft())).id();
                modulIds.put(m.nr(), id);
                nachNr.put(m.nr(), m);
                bereichIds.put(m.nr(), bereich.getId());
                if (bestanden) {
                    if (note != null) {
                        bestandenMitNote++;
                    } else {
                        bestandenOhneNote++;
                    }
                }
            }
        }

        // Voraussetzungen erst, wenn alle Module da sind: jede ein eigener Eintrag, alle müssen erfüllt sein.
        int voraussetzungen = 0;
        for (ImportPaket.Modul m : nachNr.values()) {
            if (m.voraussetzungen().isEmpty() && m.voraussetzungMindestCp() == null) {
                continue;
            }
            List<List<Long>> gruppen = new ArrayList<>();
            for (int ziel : m.voraussetzungen()) {
                gruppen.add(List.of(modulIds.get(ziel)));
            }
            modulService.modulAendern(modulIds.get(m.nr()), new ModulEingabe(m.name(), m.cp(), regelsemester(m), bereichIds.get(m.nr()),
                    m.semesterlage(), m.bestanden(), null, null, null, null, null,
                    new VoraussetzungenEingabe(gruppen, m.voraussetzungMindestCp())));
            voraussetzungen += gruppen.size() + (m.voraussetzungMindestCp() == null ? 0 : 1);
        }
        return new ImportErgebnis(profil.getId(), name, paket.bereiche().size(), modulIds.size(), bestandenMitNote,
                bestandenOhneNote, voraussetzungen, hinweis, warnungen);
    }

    /** Das empfohlene Semester nur, wenn es im erlaubten Bereich liegt (sonst bliebe es leer, nie ein Abbruch). */
    private static Integer regelsemester(ImportPaket.Modul m) {
        Integer s = m.regelsemester();
        return s != null && s >= 1 && s <= 20 ? s : null;
    }

    private static boolean enthaelt(List<String> namen, String name) {
        return namen.stream().anyMatch(n -> n.equalsIgnoreCase(name));
    }
}
