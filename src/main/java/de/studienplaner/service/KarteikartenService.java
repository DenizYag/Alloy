package de.studienplaner.service;

import de.studienplaner.model.Karteikarte;
import de.studienplaner.repository.KarteikarteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Runde 15 (9): Karteikarten je Modul mit dem {@link Leitner}-System. Die Lernzeit im Lernmodus trägt der {@link LernTimerService} ein (wie
 * die Zeit des Lern-Timers): mit Modul als abgehakte Lerneinheit, ohne als freie Lernzeit.
 */
@Service
@Transactional
public class KarteikartenService {

    /** Eine Karte für die Seite; {@code modulId} ist null, wenn das Modul fehlt oder gelöscht ist. */
    public record KarteZeile(Long id, Long modulId, String vorderseite, String rueckseite, int fach, LocalDate faellig, boolean istFaellig) { }

    private final KarteikarteRepository karten;
    private final LernTimerService timer;
    private final ModulService module;

    public KarteikartenService(KarteikarteRepository karten, LernTimerService timer, ModulService module) {
        this.karten = karten;
        this.timer = timer;
        this.module = module;
    }

    private LocalDate heute() {
        return timer.jetzt().toLocalDate();
    }

    /** Alle Karten des Profils (Modul null = alle), fällige zuerst, dann nach Fälligkeit. */
    @Transactional(readOnly = true)
    public List<KarteZeile> karten(Long profilId, Long modulId) {
        LocalDate heute = heute();
        Set<Long> vorhanden = module.alleModule(profilId).stream().map(ModulZeile::id).collect(Collectors.toSet());
        return karten.findByStudiengangId(profilId).stream()
                .map(k -> {
                    int fach = k.getFach() == null ? 1 : k.getFach();
                    LocalDate faellig = k.getFaellig() == null ? heute : k.getFaellig();
                    return new KarteZeile(k.getId(), vorhanden.contains(k.getModulId()) ? k.getModulId() : null, k.getVorderseite(),
                            k.getRueckseite(), fach, faellig, Leitner.faellig(faellig, heute));
                })
                .filter(k -> modulId == null || modulId.equals(k.modulId()))
                .sorted(Comparator.comparing(KarteZeile::faellig).thenComparing(KarteZeile::id)).toList();
    }

    /** Die heute fälligen Karten (Modul null = alle). */
    @Transactional(readOnly = true)
    public List<KarteZeile> faellige(Long profilId, Long modulId) {
        return karten(profilId, modulId).stream().filter(KarteZeile::istFaellig).toList();
    }

    /** Anzahl der heute fälligen Karten (Hinweis im Lern-Planer). */
    @Transactional(readOnly = true)
    public int anzahlFaellig(Long profilId) {
        return faellige(profilId, null).size();
    }

    /** Legt eine Karte an (id null: Fach 1, heute fällig) oder ändert Modul und Text; Fach und Fälligkeit bleiben. */
    public Long speichern(Long profilId, Long id, Long modulId, String vorderseite, String rueckseite) {
        if (modulId == null) {
            throw new IllegalArgumentException(KarteikartenText.MODUL_FEHLT);
        }
        String vorne = pruefen(vorderseite, KarteikartenText.VORNE_FEHLT, KarteikartenText.VORNE_MAX);
        String hinten = pruefen(rueckseite, KarteikartenText.HINTEN_FEHLT, KarteikartenText.HINTEN_MAX);
        Karteikarte k;
        if (id == null) {
            k = new Karteikarte(profilId);
            Leitner.Stand neu = Leitner.neu(heute());
            k.setFach(neu.fach());
            k.setFaellig(neu.faellig());
        } else {
            k = karten.findById(id).orElseThrow(() -> new IllegalArgumentException(KarteikartenText.NICHT_GEFUNDEN));
        }
        k.setModulId(modulId);
        k.setVorderseite(vorne);
        k.setRueckseite(hinten);
        return karten.save(k).getId();
    }

    private static String pruefen(String text, String fehlt, int max) {
        String t = text == null ? "" : text.strip();
        if (t.isEmpty()) {
            throw new IllegalArgumentException(fehlt);
        }
        if (t.length() > max) {
            throw new IllegalArgumentException(KarteikartenText.zuLang(max));
        }
        return t;
    }

    /** Ergebnis eines Imports: neue Karten und übersprungene (Duplikat, zu lang). */
    public record ImportErgebnis(int importiert, int uebersprungen) { }

    /**
     * Legt die Karten aus dem Text eines Anki-Exports oder einer CSV im Modul an (Fach 1, heute fällig). Dieselbe Vorderseite im Modul
     * (oder zweimal in der Datei) und zu lange Texte werden übersprungen. Der Inhalt wird nur als Karten gespeichert.
     */
    public ImportErgebnis importieren(Long profilId, Long modulId, String inhalt) {
        Set<String> vorhanden = karten.findByStudiengangId(profilId).stream().filter(k -> modulId != null && modulId.equals(k.getModulId()))
                .map(k -> k.getVorderseite().strip()).collect(Collectors.toCollection(java.util.HashSet::new));
        int neu = 0;
        int uebersprungen = 0;
        for (AnkiImport.Paar p : AnkiImport.lesen(inhalt)) {
            if (vorhanden.contains(p.vorderseite())) {
                uebersprungen++;
                continue;
            }
            try {
                speichern(profilId, null, modulId, p.vorderseite(), p.rueckseite());
                vorhanden.add(p.vorderseite());
                neu++;
            } catch (IllegalArgumentException zuLang) {
                uebersprungen++;
            }
        }
        return new ImportErgebnis(neu, uebersprungen);
    }

    public void loeschen(Long id) {
        karten.deleteById(id);
    }

    /** Die Antwort im Lernmodus: das nächste Fach und die nächste Fälligkeit nach Leitner. */
    public void antworten(Long id, boolean gewusst) {
        Karteikarte k = karten.findById(id).orElseThrow(() -> new IllegalArgumentException(KarteikartenText.NICHT_GEFUNDEN));
        Leitner.Stand neu = Leitner.nachAntwort(k.getFach(), gewusst, heute());
        k.setFach(neu.fach());
        k.setFaellig(neu.faellig());
    }

    /** Beste Lernzeiten des laufenden Semesters (Reiter „Lernzeit“ im Lern-Planer). */
    @Transactional(readOnly = true)
    public Lernzeitauswertung.Ergebnis lernzeitAuswertung(Long profilId) {
        return timer.semesterAuswertung(profilId);
    }

    /** Millisekunden jetzt (Beginn des Lernmodus). */
    public long jetztMillis() {
        return timer.jetztMillis();
    }

    /**
     * Speichert die Zeit des Lernmodus seit {@code beginnMillis} (volle Minuten) als Lernzeit: mit offenem Modul als Lerneinheit, sonst als
     * freie Lernzeit; unter einer Minute nichts.
     *
     * @return die gespeicherten Minuten
     */
    public int lernzeitSpeichern(Long profilId, Long modulId, long beginnMillis) {
        int minuten = (int) Math.max(0, (timer.jetztMillis() - beginnMillis) / 60_000);
        if (minuten > 0) {
            LocalDateTime ende = timer.jetzt();
            // nur offene Module bekommen eine Lerneinheit (wie im Lern-Timer), sonst zählt es als freie Lernzeit
            boolean offen = modulId != null && timer.lernModule(profilId).stream().anyMatch(m -> m.id().equals(modulId));
            timer.lernzeitEintragen(profilId, offen ? modulId : null, ende, minuten);
        }
        return minuten;
    }
}
