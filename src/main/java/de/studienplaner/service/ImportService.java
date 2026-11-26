package de.studienplaner.service;

import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Schreibt ein {@link ImportPaket} an sein {@link ImportZiel} (eine Transaktion: alles oder nichts, bei einem Fehler bleibt der alte
 * Stand): in ein NEUES Profil (ein vorhandenes wird dabei nie verändert, ein erneuter Import erzeugt ein weiteres), in ein bestehendes
 * Profil ERGÄNZEND (Plan: {@link ImportErgaenzen}, überschreibt nie Gefülltes) oder ERSETZEND (löscht zuerst die Studiumsdaten nach den
 * bestehenden Löschregeln von {@link ModulService} und {@link ModulbereichService}, legt dann alles neu an; Arbeit, Job-Profile,
 * Einstellungen und Profildaten bleiben). Der Service nutzt nur die vorhandenen Services und ihre Regeln (Bereiche, Module,
 * Plausibilität, Voraussetzungen); es gibt keine zweite Logik. Der Importtext und das PDF werden nicht gespeichert.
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

    /** Was das Profil schon hat (für den Plan zum Ergänzen und für die Vorschau). */
    @Transactional(readOnly = true)
    public ImportErgaenzen.Bestand bestand(Long profilId) {
        List<ImportErgaenzen.BereichBestand> bereiche = modulbereichService.modulbereicheVon(profilId).stream()
                .map(b -> new ImportErgaenzen.BereichBestand(b.getId(), b.getName(), b.getMindestCp())).toList();
        int gesamtCp = studiengangService.alleProfile().stream().filter(p -> p.getId().equals(profilId)).findFirst()
                .map(Studiengang::getGesamtCp).orElse(0);
        return new ImportErgaenzen.Bestand(gesamtCp, bereiche, modulService.bestandVon(profilId));
    }

    /** Was "Mit den Daten ergänzen" mit diesem Paket in diesem Profil tun würde (ändert nichts). */
    @Transactional(readOnly = true)
    public ImportErgaenzen.Plan ergaenzenPlan(ImportPaket paket, Long profilId) {
        return ImportErgaenzen.planen(paket, bestand(profilId));
    }

    /** Was "Bisherige Studiumsdaten ersetzen" in diesem Profil löscht oder löst (ändert nichts). */
    @Transactional(readOnly = true)
    public ErsetzenFolgen ersetzenFolgen(Long profilId) {
        return ErsetzenFolgen.aus(modulbereichService.modulbereicheVon(profilId).size(), modulService.bestandVon(profilId),
                modulService.kalenderMitModulbezug(profilId));
    }

    /** Die Profile, in die man importieren kann (Id und Name). */
    @Transactional(readOnly = true)
    public List<ProfilKurz> profile() {
        List<Studiengang> alle = studiengangService.alleProfile();
        return alle.stream().map(p -> {
            String zweite = ProfilName.zweiteZeile(p, alle);
            return new ProfilKurz(p.getId(), anzeigeName(p) + (zweite == null ? "" : " (" + zweite + ")"));
        }).toList();
    }

    /** Runde 10 (Prüfung 26.11.): wie das Profil heißt – die Person, ohne Namen der Studiengang (wie oben rechts). */
    private static String anzeigeName(Studiengang p) {
        return p.getNutzerName() != null && !p.getNutzerName().isBlank() ? p.getNutzerName().strip() : p.getName();
    }

    /**
     * Runde 10 (Prüfung 26.11.): Ein Profil ohne Studium (Onboarding) bekommt Bezeichnung, Abschluss, Gesamt-Punkte und Regelstudienzeit aus
     * dem Paket, bevor die Bereiche geplant werden (sonst rechneten sie mit dem Platzhalter 1 Gesamt-Punkt). Semester, Lage, Versuche und
     * der Name der Person bleiben, wie sie im Profil stehen.
     */
    private Studiengang studiumAusPaket(Studiengang profil, ProfilEingabe vorschlag) {
        String name = profil.getName() != null && !profil.getName().isBlank() ? profil.getName()
                : vorschlag.name() != null && !vorschlag.name().isBlank() ? vorschlag.name() : ImportText.STUDIUM_OHNE_NAME;
        return studiengangService.profilAendern(profil.getId(), name, vorschlag.abschluss() != null ? vorschlag.abschluss() : profil.getAbschluss(),
                profil.getAktuellesSemester(), vorschlag.gesamtCp(), vorschlag.regelstudienzeit(), profil.getErreichteCp(),
                profil.getErlaubteVersuche(), profil.getErsteSemesterLage(), profil.getNutzerName());
    }

    /** Legt ein neues Profil mit den bestätigten Angaben an (wie bisher). */
    public ImportErgebnis importieren(ImportPaket paket, ProfilEingabe profilEingabe) {
        return importieren(paket, ImportZiel.neuesProfil(profilEingabe));
    }

    /** Schreibt das Paket an das Ziel; bei einem Fehler bleibt nichts zurück (Rollback der ganzen Transaktion). */
    public ImportErgebnis importieren(ImportPaket paket, ImportZiel ziel) {
        List<ImportWarnung> warnungen = new ArrayList<>(paket.warnungen());
        Studiengang profil;
        ImportErgaenzen.Plan plan = null;
        if (ziel.istNeu()) {
            profil = studiengangService.profilAnlegen(ziel.neuesProfil());
        } else {
            profil = studiengangService.alleProfile().stream().filter(p -> p.getId().equals(ziel.profilId())).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(ImportText.PROFIL_NICHT_GEFUNDEN));
            if (!profil.isStudiumAngelegt()) {
                profil = studiumAusPaket(profil, paket.profilVorschlag());
            }
            if (ziel.ersetzt()) {
                ersetzen(profil.getId());
            } else {
                plan = ImportErgaenzen.planen(paket, bestand(profil.getId()));
                warnungen.addAll(plan.hinweise());
            }
        }
        String name = anzeigeName(profil);
        Map<Long, ModulBestand> bestandNachId = new HashMap<>();
        if (plan != null) {
            modulService.bestandVon(profil.getId()).forEach(b -> bestandNachId.put(b.id(), b));
        }

        Map<Integer, Long> modulIds = new HashMap<>();
        Map<Integer, ImportPaket.Modul> nachNr = new HashMap<>();
        Map<Integer, Long> bereichIds = new HashMap<>();
        int bestandenMitNote = 0;
        int bestandenOhneNote = 0;
        int neu = 0;
        int ergaenzt = 0;
        int vorhanden = 0;
        int bereichNr = 0;
        int neueBereiche = 0;
        for (ImportPaket.Bereich b : paket.bereiche()) {
            ImportErgaenzen.BereichPlan bereichPlan = plan == null ? null : plan.bereiche().get(bereichNr);
            bereichNr++;
            Long bereichId;
            if (bereichPlan != null && bereichPlan.bereichId() != null) {
                bereichId = bereichPlan.bereichId();
            } else {
                int mindestCp = bereichPlan == null ? b.mindestCp() : bereichPlan.mindestCp();
                boolean pflicht = bereichPlan == null ? b.pflichtbereich() : bereichPlan.pflichtbereich();
                Modulbereich bereich = modulbereichService.modulbereichAnlegen(profil.getId(), b.name(), mindestCp,
                        pflicht, null, null, 0, b.wertung(), b.farbe());
                bereichId = bereich.getId();
                neueBereiche++;
            }
            for (ImportPaket.Modul m : b.module()) {
                ImportErgaenzen.ModulPlan modulPlan = plan == null ? null : plan.modul(m.nr());
                nachNr.put(m.nr(), m);
                bereichIds.put(m.nr(), bereichId);
                if (modulPlan != null && modulPlan.status() != ImportErgaenzen.Status.NEU) {
                    // Ein vorhandenes Modul: nur Leeres wird ergänzt, der Stand aus dem Konto nur nachgetragen, wenn es noch keinen Versuch hat.
                    modulIds.put(m.nr(), modulPlan.modulId());
                    ModulBestand b0 = bestandNachId.get(modulPlan.modulId());
                    bereichIds.put(m.nr(), b0.bereichId());
                    if (modulPlan.status() == ImportErgaenzen.Status.ERGAENZT) {
                        ergaenzt++;
                        if (!modulPlan.felder().isEmpty()) {
                            modulService.modulAendern(modulPlan.modulId(), new ModulEingabe(b0.name(), b0.cp(), modulPlan.regelsemester(),
                                    b0.bereichId(), modulPlan.lage(), b0.nachgetragen(), null, null, b0.wertung(), modulPlan.neueInfo(),
                                    modulPlan.herkunft()));
                        }
                        if (modulPlan.versuch() == ImportErgaenzen.Versuch.NACHTRAGEN) {
                            Double note = pruefeNote(m, warnungen);
                            modulService.versuchNachtragen(modulPlan.modulId(), note);
                            if (note != null) {
                                bestandenMitNote++;
                            } else {
                                bestandenOhneNote++;
                            }
                        }
                    } else {
                        vorhanden++;
                    }
                    continue;
                }
                neu++;
                ModulInfo info = m.info();
                // Unmögliche Werte werden nicht gespeichert (Plausibilität); hier vorab prüfen, damit der Import nicht an einer
                // einzelnen Angabe scheitert. Die Prüfung ist rein und markiert keine Transaktion als fehlgeschlagen.
                try {
                    ModulInfoRegeln.pruefen(ModulInfoRegeln.bereinigt(info), m.cp());
                } catch (IllegalArgumentException unmoeglich) {
                    warnungen.add(ImportWarnung.nichtUebernommen(0, ImportText.angabenVerworfen(m.name(), unmoeglich.getMessage())));
                    info = new ModulInfo(info.kuerzel(), null, null, null, null, null, null, null, null, null, null);
                }
                Double note = pruefeNote(m, warnungen);
                String modulName = modulPlan == null ? m.name() : modulPlan.name();
                Long id = modulService.modulAnlegen(profil.getId(), new ModulEingabe(modulName, m.cp(), regelsemester(m), bereichId,
                        m.semesterlage(), m.bestanden(), note, null, null, info, m.herkunft())).id();
                modulIds.put(m.nr(), id);
                if (m.bestanden()) {
                    if (note != null) {
                        bestandenMitNote++;
                    } else {
                        bestandenOhneNote++;
                    }
                }
            }
        }

        // Neue Bereiche stehen am Ende der Reihenfolge, aber ein schon vorhandenes "Nicht zugeordnet" bleibt ganz hinten.
        if (plan != null && neueBereiche > 0) {
            modulbereichService.modulbereicheVon(profil.getId()).stream()
                    .filter(b -> ImportText.NICHT_ZUGEORDNET.equals(b.getName())).findFirst()
                    .ifPresent(b -> modulbereichService.positionSetzen(b.getId(), Integer.MAX_VALUE));
        }

        // Voraussetzungen erst, wenn alle Module da sind: jede ein eigener Eintrag, alle müssen erfüllt sein.
        int voraussetzungen = 0;
        for (ImportPaket.Modul m : nachNr.values()) {
            if (m.voraussetzungen().isEmpty() && m.voraussetzungMindestCp() == null) {
                continue;
            }
            ImportErgaenzen.ModulPlan modulPlan = plan == null ? null : plan.modul(m.nr());
            boolean vorhandenes = modulPlan != null && modulPlan.status() != ImportErgaenzen.Status.NEU;
            if (vorhandenes && !modulPlan.voraussetzungenSetzen()) {
                continue; // das vorhandene Modul hat schon Voraussetzungen: sie bleiben
            }
            List<List<Long>> gruppen = new ArrayList<>();
            for (int ziel2 : m.voraussetzungen()) {
                gruppen.add(List.of(modulIds.get(ziel2)));
            }
            VoraussetzungenEingabe eingabe = new VoraussetzungenEingabe(gruppen, m.voraussetzungMindestCp());
            if (vorhandenes) {
                ModulBestand b0 = bestandNachId.get(modulPlan.modulId());
                boolean nachgetragen = b0.nachgetragen() || modulPlan.versuch() == ImportErgaenzen.Versuch.NACHTRAGEN;
                modulService.modulAendern(modulPlan.modulId(), new ModulEingabe(b0.name(), b0.cp(), modulPlan.regelsemester(),
                        b0.bereichId(), modulPlan.lage(), nachgetragen, null, null, b0.wertung(), null, null, eingabe));
            } else {
                modulService.modulAendern(modulIds.get(m.nr()), new ModulEingabe(
                        modulPlan == null ? m.name() : modulPlan.name(), m.cp(), regelsemester(m), bereichIds.get(m.nr()),
                        m.semesterlage(), m.bestanden(), null, null, null, null, null, eingabe));
            }
            voraussetzungen += gruppen.size() + (m.voraussetzungMindestCp() == null ? 0 : 1);
        }
        return new ImportErgebnis(profil.getId(), name, paket.bereiche().size(), neu, bestandenMitNote, bestandenOhneNote,
                voraussetzungen, warnungen, ergaenzt, vorhanden);
    }

    /** Löscht alle Studiumsdaten des Profils nach den bestehenden Löschregeln (Module mit ihren Versuchen, dann die Bereiche). */
    private void ersetzen(Long profilId) {
        for (ModulBestand modul : modulService.bestandVon(profilId)) {
            modulService.modulLoeschen(modul.id());
        }
        for (Modulbereich bereich : new ArrayList<>(modulbereichService.modulbereicheVon(profilId))) {
            modulbereichService.modulbereichLoeschen(bereich.getId());
        }
    }

    /** Eine unmögliche Note wird weggelassen (Hinweis, kein Abbruch). */
    private static Double pruefeNote(ImportPaket.Modul m, List<ImportWarnung> warnungen) {
        Double note = m.note();
        if (note != null) {
            try {
                FehlversuchService.pruefeOptionaleNote(note);
            } catch (IllegalArgumentException ungueltig) {
                warnungen.add(new ImportWarnung(0, ImportText.noteVerworfen(m.name())));
                return null;
            }
        }
        return note;
    }

    /** Das empfohlene Semester nur, wenn es im erlaubten Bereich liegt (sonst bliebe es leer, nie ein Abbruch). */
    private static Integer regelsemester(ImportPaket.Modul m) {
        Integer s = m.regelsemester();
        return s != null && s >= 1 && s <= 20 ? s : null;
    }
}
