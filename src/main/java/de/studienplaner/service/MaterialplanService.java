package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Materialplan;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.MaterialplanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Der Materialplan eines Moduls: speichern (berechnet alle Termine, legt Foliensätze, Übungsblätter und die Lerneinheiten dazu im Kalender an,
 * alles in einer Transaktion), laden, löschen und der Fortschritt "x von n". Die Rechnung steht in {@link Materialtermine}, die Platzsuche der
 * Lerneinheiten in {@link Verteilerregeln}. Ein erneutes Speichern ersetzt nur Nicht-Abgehaktes; Abgehaktes bleibt stehen.
 */
@Service
@Transactional
public class MaterialplanService {

    private final MaterialplanRepository repository;
    private final KalendereintragRepository kalenderRepository;
    private final KalenderService kalenderService;
    private final LernplanService lernplanService;

    public MaterialplanService(MaterialplanRepository repository, KalendereintragRepository kalenderRepository, KalenderService kalenderService,
                               LernplanService lernplanService) {
        this.repository = repository;
        this.kalenderRepository = kalenderRepository;
        this.kalenderService = kalenderService;
        this.lernplanService = lernplanService;
    }

    /** Der Materialplan als Eingabe; leer, wenn das Modul keinen hat. */
    @Transactional(readOnly = true)
    public Optional<Materialtermine.Eingabe> laden(Long modulId) {
        return repository.findByModulId(modulId).map(p -> new Materialtermine.Eingabe(p.getFolien(), p.getBlaetter(), p.getErstesDatum(),
                p.getLetztesDatum(), DayOfWeek.of(p.getWochentag()), p.getUhrzeit(), p.getRhythmusWochen(),
                p.getFristTage() == null ? Materialtermine.STANDARD_FRIST_TAGE : p.getFristTage(), ausfallLesen(p.getAusfall())));
    }

    /**
     * Was das Speichern angelegt hat.
     *
     * @param ohnePlatz Lerneinheiten, für die es keinen freien Platz gab (sie fehlen; kein Fehler)
     */
    public record Ergebnis(int folien, int blaetter, int einheiten, int ohnePlatz, String meldung) { }

    /**
     * Speichert den Plan und legt alle Einträge an. Bei falscher Eingabe wird nichts gespeichert (Satz in der Ausnahme).
     *
     * @throws IllegalArgumentException wenn die Eingabe nicht passt (zu wenige Termine und Ähnliches)
     */
    public Ergebnis speichern(Long profilId, Long modulId, Materialtermine.Eingabe eingabe) {
        List<Materialtermine.Termin> termine = Materialtermine.berechne(eingabe);
        Materialplan plan = repository.findByModulId(modulId).orElseGet(() -> new Materialplan(profilId, modulId));
        plan.setFolien(eingabe.folien());
        plan.setBlaetter(eingabe.blaetter());
        plan.setErstesDatum(eingabe.erstes());
        plan.setLetztesDatum(eingabe.letztes());
        plan.setWochentag(eingabe.wochentag().getValue());
        plan.setUhrzeit(eingabe.uhrzeit());
        plan.setRhythmusWochen(eingabe.rhythmWochen());
        plan.setFristTage(eingabe.fristTage());
        plan.setAusfall(ausfallText(eingabe.ausfall()));
        plan = repository.saveAndFlush(plan);
        Set<String> behalten = offeneEntfernen(plan.getId());

        LocalDate heute = lernplanService.heute();
        LocalDate von = termine.get(0).freigabe();
        LocalDate bis = termine.get(termine.size() - 1).freigabe().plusWeeks(eingabe.rhythmWochen() + 1L);
        LernplanService.Platzkontext kontext = lernplanService.platzkontext(profilId, von.isBefore(heute) ? heute : von, bis);
        List<LernplanAnalyse.Einheit> einheiten = new ArrayList<>(kontext.einheiten());
        int dauer = kontext.optionen().einheitMinuten();
        int folien = 0;
        int blaetter = 0;
        int eingetragen = 0;
        int ohnePlatz = 0;
        for (Materialtermine.Termin t : termine) {
            LocalDate naechste = t.freigabe().plusWeeks(eingabe.rhythmWochen());
            if (t.folie()) {
                folien += anlegen(profilId, modulId, plan.getId(), KalenderArt.FOLIEN, MaterialplanText.folie(t.nummer()), t.freigabe(), eingabe.uhrzeit(),
                        naechste, behalten);
                Optional<LernplanAnalyse.Einheit> platz = platz(kontext, einheiten, modulId, dauer, heute, t.freigabe().plusDays(1), naechste, false);
                if (platz.isPresent()) {
                    eintragen(profilId, plan.getId(), MaterialplanText.folieLernen(t.nummer()), platz.get());
                    einheiten.add(platz.get());
                    eingetragen++;
                } else if (!naechste.isBefore(heute)) {
                    ohnePlatz++;
                }
            }
            if (t.blatt()) {
                blaetter += anlegen(profilId, modulId, plan.getId(), KalenderArt.UEBUNGSBLATT, MaterialplanText.blatt(t.nummer()), t.freigabe(),
                        eingabe.uhrzeit(), t.abgabe(), behalten);
                Optional<LernplanAnalyse.Einheit> platz = platz(kontext, einheiten, modulId, dauer, heute, t.freigabe().plusDays(1),
                        t.abgabe().minusDays(1), false);
                if (platz.isPresent()) {
                    eintragen(profilId, plan.getId(), MaterialplanText.blattLernen(t.nummer()), platz.get());
                    einheiten.add(platz.get());
                    eingetragen++;
                } else if (!t.abgabe().isBefore(heute)) {
                    ohnePlatz++;
                }
            }
        }
        kalenderRepository.flush();
        return new Ergebnis(eingabe.folien(), eingabe.blaetter(), eingetragen, ohnePlatz,
                MaterialplanText.gespeichert(eingabe.folien(), eingabe.blaetter(), eingetragen, ohnePlatz));
    }

    private Optional<LernplanAnalyse.Einheit> platz(LernplanService.Platzkontext kontext, List<LernplanAnalyse.Einheit> einheiten, long modulId, int dauer,
                                                    LocalDate heute, LocalDate ab, LocalDate bis, boolean spaetZuerst) {
        LocalDate start = ab.isBefore(heute) ? heute : ab; // vergangene Tage bekommen keine neuen Lerneinheiten
        if (bis.isBefore(start)) {
            return Optional.empty();
        }
        return Verteilerregeln.ersterPlatz(kontext.optionen(), kontext.belegt(), einheiten, modulId, dauer, start, bis, spaetZuerst);
    }

    /** Legt Foliensatz oder Blatt an, außer ein abgehakter mit demselben Titel bleibt aus dem früheren Speichern stehen. @return 1 oder 0 */
    private int anlegen(Long profilId, Long modulId, Long planId, KalenderArt art, String titel, LocalDate freigabe, LocalTime uhrzeit, LocalDate faellig,
                        Set<String> behalten) {
        if (behalten.contains(art + "|" + titel)) {
            return 1;
        }
        var zeile = kalenderService.eintragAnlegen(profilId, new KalenderEingabe(art, titel, modulId, null, null, null, null, null, null, null, null,
                uhrzeit, null, null, faellig, uhrzeit, freigabe));
        kalenderRepository.findById(zeile.id()).orElseThrow().setMaterialplanId(planId);
        return 1;
    }

    private void eintragen(Long profilId, Long planId, String titel, LernplanAnalyse.Einheit einheit) {
        var zeile = kalenderService.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.LERNEINHEIT, titel, einheit.modulId(), null, null,
                Set.of(einheit.datum().getDayOfWeek()), einheit.beginn(), einheit.ende(), einheit.datum(), einheit.datum(), null, null, null, null,
                null, null), true);
        kalenderRepository.findById(zeile.id()).orElseThrow().setMaterialplanId(planId);
    }

    /** Löscht die erzeugten Einträge ohne Haken; die mit Haken bleiben. @return Schlüssel "Art|Titel" der bleibenden Folien und Blätter */
    private Set<String> offeneEntfernen(Long planId) {
        Set<String> behalten = new java.util.HashSet<>();
        for (Kalendereintrag e : kalenderRepository.findByMaterialplanId(planId)) {
            if (kalenderService.erledigteVorkommen(e.getId()).isEmpty()) {
                kalenderService.eintragLoeschen(e.getId());
            } else if (e.getArt() == KalenderArt.FOLIEN || e.getArt() == KalenderArt.UEBUNGSBLATT) {
                behalten.add(e.getArt() + "|" + e.getTitel());
            }
        }
        kalenderRepository.flush();
        return behalten;
    }

    /** Löscht den Plan und seine nicht abgehakten Einträge; abgehakte bleiben als Einträge ohne Plan. */
    public void loeschen(Long modulId) {
        repository.findByModulId(modulId).ifPresent(plan -> {
            offeneEntfernen(plan.getId());
            kalenderRepository.findByMaterialplanId(plan.getId()).forEach(e -> e.setMaterialplanId(null));
            repository.delete(plan);
        });
    }

    /** Fortschritt eines Plans: abgehakte von allen Foliensätzen und Übungsblättern. */
    public record Fortschritt(int foliengeschafft, int folien, int blaetterGeschafft, int blaetter) {
        public String text() {
            return MaterialplanText.fortschritt(foliengeschafft, folien, blaetterGeschafft, blaetter);
        }
    }

    @Transactional(readOnly = true)
    public Optional<Fortschritt> fortschritt(Long modulId) {
        return repository.findByModulId(modulId).map(plan -> {
            int fg = 0;
            int bg = 0;
            for (Kalendereintrag e : kalenderRepository.findByMaterialplanId(plan.getId())) {
                boolean erledigt = !kalenderService.erledigteVorkommen(e.getId()).isEmpty();
                if (e.getArt() == KalenderArt.FOLIEN && erledigt) {
                    fg++;
                } else if (e.getArt() == KalenderArt.UEBUNGSBLATT && erledigt) {
                    bg++;
                }
            }
            return new Fortschritt(fg, plan.getFolien(), bg, plan.getBlaetter());
        });
    }

    // ---------- Ausfallzeiträume als Text "von/bis;von/bis" ----------

    static String ausfallText(List<LernfreieZeit.Zeitraum> zeitraeume) {
        return LernfreieZeit.zusammenfassen(zeitraeume).stream().map(z -> z.von() + "/" + z.bis()).collect(Collectors.joining(";"));
    }

    static List<LernfreieZeit.Zeitraum> ausfallLesen(String text) {
        List<LernfreieZeit.Zeitraum> liste = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return liste;
        }
        for (String teil : text.split(";")) {
            try {
                String[] p = teil.split("/");
                liste.add(new LernfreieZeit.Zeitraum(LocalDate.parse(p[0]), LocalDate.parse(p[1])));
            } catch (RuntimeException unlesbar) {
                // ein beschädigter Eintrag wird übersprungen
            }
        }
        return liste;
    }
}
