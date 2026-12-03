package de.studienplaner.service;

import de.studienplaner.model.BewerbungStatus;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;

/** Runde 15c: die kurze Kennzahl je Kachel der Arbeit-Übersicht; null = die Kachel zeigt keine. Stellt nur vorhandene Rechnungen zusammen. */
public final class BereichKennzahlen {

    private BereichKennzahlen() {
    }

    public static String arbeit(Navigationsziel ziel, JobService jobs, KarriereService karriere, Long profilId) {
        YearMonth monat = YearMonth.from(karriere.heute());
        return switch (ziel) {
            case ARBEIT_EINSAETZE -> ArbeitUebersichtText.einsaetze(jobs.arbeitsstundenEinsaetze(profilId, monat.atDay(1), monat.atEndOfMonth(),
                    JobFilter.ALLE).stream().mapToInt(ArbeitsstundenEinsatz::minuten).sum(), monat.getMonth());
            case ARBEIT_JOBPROFILE -> ArbeitUebersichtText.jobs(jobs.jobsListe(profilId).size());
            case ARBEIT_STUNDENKONTO -> {
                var konten = jobs.kontoGruppen(profilId, monat, JobFilter.ALLE);
                yield konten.isEmpty() ? ArbeitUebersichtText.KEIN_KONTO
                        : ArbeitUebersichtText.saldo(konten.stream().mapToInt(JobService.KontoGruppe::kontostandMinuten).sum());
            }
            case BEWERBUNGEN -> bewerbungen(karriere.bewerbungen(profilId), karriere.heute());
            default -> null;
        };
    }

    static String bewerbungen(List<BewerbungZeile> liste, LocalDate heute) {
        List<BewerbungZeile> offen = liste.stream().filter(b -> b.status().offen()).toList();
        // Frist: Merkliste (noch zu bewerben) und offene Bewerbungen
        LocalDate frist = liste.stream().filter(b -> b.status().offen() || b.status() == BewerbungStatus.MERKLISTE)
                .map(BewerbungZeile::frist).filter(f -> f != null && !f.isBefore(heute))
                .min(Comparator.naturalOrder()).orElse(null);
        return ArbeitUebersichtText.bewerbungen(liste.size(), offen.size(), frist);
    }
}
