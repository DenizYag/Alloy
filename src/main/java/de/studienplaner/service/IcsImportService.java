package de.studienplaner.service;

import de.studienplaner.model.ImportRegel;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.repository.ImportRegelRepository;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.service.IcsVorschau.Quelle;
import de.studienplaner.service.IcsVorschau.Status;
import de.studienplaner.service.KlausurTerminImportService.ModulWahl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Der Kalender-Import (ICS): Vorschau aus gelesenen Dateien und Bestand, Übernehmen alles oder nichts (Anlegen, Aktualisieren, Modul ergänzen, Löschen der
 * Fehlenden, gelernte Zuordnungen speichern), Modul anlegen, gelernte Zuordnungen zählen und zurücksetzen. Die Regeln für Termine stehen im
 * {@link KalenderService} (eine Prüfung, ein Ort); die Vorschau rechnet {@link IcsVorschau}, die Modul-Erkennung {@link ModulErkennung}.
 */
@Service
@Transactional
public class IcsImportService {

    /** @param uebersprungen Vorkommen, die nicht geändert wurden (nicht gewählt oder schon eingetragen) */
    public record Zusammenfassung(int neu, int aktualisiert, int geloescht, int uebersprungen) {
    }

    private final KalenderService kalender;
    private final ModulRepository modulRepository;
    private final KlausurTerminImportService klausurImport;
    private final ImportRegelRepository regelRepository;

    public IcsImportService(KalenderService kalender, ModulRepository modulRepository, KlausurTerminImportService klausurImport,
                            ImportRegelRepository regelRepository) {
        this.kalender = kalender;
        this.modulRepository = modulRepository;
        this.klausurImport = klausurImport;
        this.regelRepository = regelRepository;
    }

    /** Die Module zur Auswahl: alle, die nicht bestanden sind (zu bestandenen Modulen gibt es keine neuen Einträge). */
    @Transactional(readOnly = true)
    public List<ModulWahl> module(Long profilId) {
        List<ModulWahl> liste = new ArrayList<>();
        for (Modul m : modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(profilId)) {
            if (m.getStatus() != ModulStatus.BESTANDEN) {
                liste.add(new ModulWahl(m.getId(), m.getName(), m.getKuerzel(), m.getPruefungsform()));
            }
        }
        return liste;
    }

    public Long modulAnlegen(Long profilId, String name, String kuerzel, int punkte) {
        return klausurImport.modulAnlegen(profilId, name, kuerzel, punkte);
    }

    public LocalDate heute() {
        return kalender.heute();
    }

    // ---------- Gelernte Zuordnungen ----------

    /** Die gelernten Regeln des Profils; Regeln auf ein gelöschtes Modul werden dabei gelöscht (aufgeräumt). */
    public List<ModulErkennung.Regel> regeln(Long profilId) {
        Set<Long> module = new HashSet<>();
        modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(profilId).forEach(m -> module.add(m.getId()));
        List<ModulErkennung.Regel> aus = new ArrayList<>();
        for (ImportRegel r : regelRepository.findByStudiengangId(profilId)) {
            if (module.contains(r.getModulId())) {
                aus.add(new ModulErkennung.Regel(r.getQuelle(), r.getArt(), r.getSchluessel(), r.getModulId()));
            } else {
                regelRepository.delete(r);
            }
        }
        return aus;
    }

    /** Wie viele gelernte Zuordnungen gelten (nach dem Aufräumen). */
    public int regelnAnzahl(Long profilId) {
        return regeln(profilId).size();
    }

    public void regelnZuruecksetzen(Long profilId) {
        regelRepository.deleteByStudiengangId(profilId);
    }

    /** Speichert eine Regel; eine ältere mit gleichem Schlüssel wird ersetzt (die neuere Wahl gewinnt). Schlüssel über 80 Zeichen werden nie gespeichert. */
    private void regelSpeichern(Long profilId, ModulErkennung.Regel r) {
        if (r.modulId() == null || r.schluessel() == null || r.schluessel().length() > ImportRegel.MAX_SCHLUESSEL) {
            return;
        }
        ImportRegel alt = regelRepository.findByStudiengangIdAndQuelleAndArtAndSchluessel(profilId, r.quelle(), r.art(), r.schluessel()).orElse(null);
        if (alt == null) {
            regelRepository.save(new ImportRegel(profilId, r.quelle(), r.art(), r.schluessel(), r.modulId()));
        } else {
            alt.setModulId(r.modulId());
        }
    }

    // ---------- Vorschau und Übernehmen ----------

    /** Eine Datei (wie bisher). */
    public IcsVorschau.Plan vorschau(Long profilId, Quelle quelle, IcsParser.Ergebnis gelesen, boolean mitVergangenen) {
        return vorschau(profilId, List.of(new IcsVorschau.Teil(quelle, gelesen)), mitVergangenen);
    }

    /** Die Vorschau über alle gelesenen Dateien (in der Reihenfolge der Liste) mit den gelernten Zuordnungen. */
    public IcsVorschau.Plan vorschau(Long profilId, List<IcsVorschau.Teil> teile, boolean mitVergangenen) {
        IcsVorschau.Plan plan = IcsVorschau.bauen(teile, kalender.importBestand(profilId), module(profilId), regeln(profilId), kalender.heute(),
                mitVergangenen);
        // Termine des aktiven Semesterplans stehen schon im Kalender: erkennen statt doppelt anlegen (F12)
        IcsVorschau.semesterplanAbgleichen(plan, kalender.semesterplanSerien(profilId).stream()
                .map(s -> new IcsVorschau.PlanSerie(s.modulId(), s.tag(), s.beginn(), s.endeZeit(), s.start(), s.ende())).toList());
        return plan;
    }

    private static KalenderEingabe eingabe(Quelle q, Long modulId, IcsVorschau.Vorkommen v) {
        if (q == Quelle.MOODLE) {
            return new KalenderEingabe(KalenderArt.MOODLE_FRIST, v.titel, modulId, null, null, null, null, null, null, null, null, null, null, null,
                    v.beginn.toLocalDate(), v.beginn.toLocalTime());
        }
        LocalDate tag = v.beginn.toLocalDate();
        return new KalenderEingabe(KalenderArt.LEHRVERANSTALTUNG, v.titel, modulId, null, v.ort, Set.of(tag.getDayOfWeek()), v.beginn.toLocalTime(),
                v.ende.toLocalTime(), tag, tag, null, null, null, null, null, null);
    }

    /**
     * Übernimmt alle gewählten Zeilen, löscht die gewählten fehlenden Termine und speichert die gelernten Zuordnungen, alles oder nichts: Scheitert ein Schritt,
     * bleibt der Kalender unverändert. Eine nicht gewählte Zeile und eine Regel-Zeile werden nie angefasst; gelöscht wird nur, was in {@code plan.fehlend()}
     * steht. Ein vorhandenes Modul bleibt, außer der Nutzer hat es in der Vorschau selbst bestimmt.
     */
    public Zusammenfassung uebernehmen(Long profilId, IcsVorschau.Plan plan, Set<Long> loeschIds) {
        Map<Long, IcsVorschau.Vorhanden> bestand = new HashMap<>();
        kalender.importBestand(profilId).forEach(v -> bestand.put(v.id(), v));
        int neu = 0;
        int aktualisiert = 0;
        int uebersprungen = 0;
        for (IcsVorschau.Zeile z : plan.zeilen()) {
            if (!z.gewaehlt || !z.waehlbar()) {
                uebersprungen += z.anzahl();
                continue;
            }
            Quelle q = z.quelle;
            boolean blockiert = q == Quelle.STINE && z.blockiert;
            for (IcsVorschau.Vorkommen v : z.vorkommen) {
                Long modul = IcsVorschau.modulFuer(z, v);
                if (v.status == Status.NEU || v.status == Status.PRUEFUNG) {
                    kalender.importAnlegen(profilId, eingabe(q, modul, v), q.name(), v.uid, v.datumUrspruenglich, blockiert);
                    neu++;
                } else if (v.status == Status.AKTUALISIEREN) {
                    kalender.importAktualisieren(v.vorhandenId, eingabe(q, modul, v), blockiert);
                    aktualisiert++;
                } else {
                    IcsVorschau.Vorhanden alt = bestand.get(v.vorhandenId);
                    if (alt != null && (!Objects.equals(alt.modulId(), modul) || alt.blockiert() != blockiert)) {
                        kalender.importZuordnen(v.vorhandenId, modul, blockiert);
                        aktualisiert++;
                    } else {
                        uebersprungen++;
                    }
                }
            }
        }
        int geloescht = 0;
        Set<Long> erlaubt = new HashSet<>();
        plan.fehlend().forEach(f -> erlaubt.add(f.id()));
        for (Long id : loeschIds) {
            if (erlaubt.contains(id) && bestand.containsKey(id)) {
                kalender.eintragLoeschen(id);
                geloescht++;
            }
        }
        IcsVorschau.neueRegeln(plan).forEach(r -> regelSpeichern(profilId, r));
        return new Zusammenfassung(neu, aktualisiert, geloescht, uebersprungen);
    }

    // ---------- Kalender: Zuordnung ändern für alle gleichen Termine ----------

    /** Die importierten Termine "dieses Typs": gleiche Quelle und gleicher Titelkern wie der Eintrag (der Eintrag selbst gehört dazu). */
    @Transactional(readOnly = true)
    public List<Long> gleicheTermine(Long profilId, Long eintragId) {
        List<IcsVorschau.Vorhanden> alle = kalender.importBestand(profilId);
        IcsVorschau.Vorhanden dieser = alle.stream().filter(v -> v.id().equals(eintragId)).findFirst().orElse(null);
        if (dieser == null) {
            return List.of();
        }
        String kern = ModulErkennung.titelSchluessel(dieser.titel());
        if (kern == null) {
            return List.of(eintragId);
        }
        return alle.stream().filter(v -> v.quelle().equals(dieser.quelle()) && kern.equals(ModulErkennung.titelSchluessel(v.titel()))).map(IcsVorschau.Vorhanden::id)
                .toList();
    }

    /**
     * Ordnet alle Termine dieses Typs dem Modul zu ("Anwesenheitspflicht" bleibt je Termin) und lernt die Regel (Titelkern; nie bei "Keinem Modul").
     *
     * @return wie viele Termine geändert wurden
     */
    public int alleZuordnen(Long profilId, Long eintragId, Long modulId) {
        Map<Long, IcsVorschau.Vorhanden> bestand = new HashMap<>();
        kalender.importBestand(profilId).forEach(v -> bestand.put(v.id(), v));
        IcsVorschau.Vorhanden dieser = bestand.get(eintragId);
        if (dieser == null) {
            return 0;
        }
        int n = 0;
        for (Long id : gleicheTermine(profilId, eintragId)) {
            IcsVorschau.Vorhanden v = bestand.get(id);
            if (!Objects.equals(v.modulId(), modulId)) {
                kalender.importZuordnen(id, modulId, v.blockiert());
                n++;
            }
        }
        String kern = ModulErkennung.titelSchluessel(dieser.titel());
        if (modulId != null && kern != null) {
            regelSpeichern(profilId, new ModulErkennung.Regel(dieser.quelle(), ModulErkennung.TITELKERN, kern, modulId));
        }
        return n;
    }
}
