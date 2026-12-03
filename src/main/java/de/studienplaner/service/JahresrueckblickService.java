package de.studienplaner.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Sammelt für „Dein Jahr“ die Daten aus den Fachquellen (nur lesend) und gibt sie an {@link Jahresrueckblick#von}. */
@Service
public class JahresrueckblickService {

    private final KlausurService klausuren;
    private final ModulService module;
    private final LernTimerService lernTimer;
    private final JobService jobs;
    private final LebenService leben;
    private final MotivationService motivation;
    private final KalenderService kalender;

    public JahresrueckblickService(KlausurService klausuren, ModulService module, LernTimerService lernTimer, JobService jobs,
                                   LebenService leben, MotivationService motivation, KalenderService kalender) {
        this.klausuren = klausuren;
        this.module = module;
        this.lernTimer = lernTimer;
        this.jobs = jobs;
        this.leben = leben;
        this.motivation = motivation;
        this.kalender = kalender;
    }

    /** Das laufende Kalenderjahr (Uhr aus dem {@link KalenderService}). */
    @Transactional(readOnly = true)
    public Jahresrueckblick dieses(Long profilId) {
        return fuer(profilId, kalender.heute());
    }

    /** Das Jahr von {@code heute}; im laufenden Jahr zählen die Finanzen bis zum aktuellen Monat. */
    @Transactional(readOnly = true)
    public Jahresrueckblick fuer(Long profilId, LocalDate heute) {
        int jahr = heute.getYear();
        LocalDate von = LocalDate.of(jahr, 1, 1);
        LocalDate bis = LocalDate.of(jahr, 12, 31);
        Map<Long, ModulZeile> zeilen = module.alleModule(profilId).stream().collect(Collectors.toMap(ModulZeile::id, Function.identity(), (a, b) -> a));
        List<SemesterRueckblick.Ergebnis> versuche = klausuren.klausurUebersicht(profilId, true).stream()
                .filter(z -> z.datum() != null && z.datum().getYear() == jahr && zeilen.containsKey(z.modulId()))
                .map(z -> {
                    ModulZeile m = zeilen.get(z.modulId());
                    return new SemesterRueckblick.Ergebnis(z.modulId(), z.ergebnis(), z.note(), m.creditPoints(),
                            m.wirksameWertung() == null ? 1 : m.wirksameWertung().getFaktor());
                }).toList();
        List<Lernzeitauswertung.Lernzeit> lernzeiten = lernTimer.lernzeiten(profilId, von, bis);
        List<ArbeitsstundenEinsatz> einsaetze = jobs.arbeitsstundenEinsaetze(profilId, von, bis, JobFilter.ALLE);
        int lernen = lernzeiten.stream().mapToInt(Lernzeitauswertung.Lernzeit::minuten).sum();
        int arbeit = einsaetze.stream().mapToInt(ArbeitsstundenEinsatz::minuten).sum();
        int lernTage = (int) lernzeiten.stream().filter(l -> l.minuten() > 0).map(l -> l.beginn().toLocalDate()).distinct().count();
        Map<YearMonth, Integer> lernJeMonat = lernzeiten.stream()
                .collect(Collectors.groupingBy(l -> YearMonth.from(l.beginn()), Collectors.summingInt(Lernzeitauswertung.Lernzeit::minuten)));
        Map<YearMonth, Integer> arbeitJeMonat = einsaetze.stream()
                .collect(Collectors.groupingBy(e -> YearMonth.from(e.datum()), Collectors.summingInt(ArbeitsstundenEinsatz::minuten)));
        return Jahresrueckblick.von(jahr, YearMonth.from(heute),
                versuche, lernen, arbeit, leben.buchungen(profilId), motivation.profil(profilId).erfolge(),
                lernTage, lernJeMonat, arbeitJeMonat);
    }
}
