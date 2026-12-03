package de.studienplaner.service;

import de.studienplaner.model.BewerbungStatus;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Runde 15d: die Rechnung der Arbeit-Übersicht („Auf einen Blick“ und „Deine Werte“); stellt nur vorhandene Rechnungen zusammen. */
public final class BereichKennzahlen {

    static final int FRIST_TAGE = 7;
    static final int BLICK_MAX_ANZAHL = 6;
    /** Ab so vielen Minuten Plus oder Minus (10 Std.) lohnt ein Hinweis. */
    static final int SALDO_GRENZE = 600;

    private BereichKennzahlen() {
    }

    /** Alles, was die Arbeit-Übersicht rechnet; der Saldo ist null ohne Stundenkonto. */
    public record ArbeitEingabe(LocalDate heute, int minutenMonat, int minutenVormonat, Integer saldoMinuten, int jobs,
                                List<BewerbungZeile> bewerbungen, Optional<KarriereRegeln.Fortschritt> ziel, List<String> werkstudent) { }

    /** Liest die vorhandenen Rechnungen der Dienste. */
    public static ArbeitEingabe arbeitEingabe(JobService jobs, KarriereService karriere, Long profilId) {
        LocalDate heute = karriere.heute();
        YearMonth monat = YearMonth.from(heute);
        var konten = jobs.kontoGruppen(profilId, monat, JobFilter.ALLE);
        return new ArbeitEingabe(heute, minuten(jobs, profilId, monat), minuten(jobs, profilId, monat.minusMonths(1)),
                konten.isEmpty() ? null : konten.stream().mapToInt(JobService.KontoGruppe::kontostandMinuten).sum(),
                jobs.jobsListe(profilId).size(), karriere.bewerbungen(profilId), karriere.fortschritt(profilId), jobs.werkstudentHinweise(profilId));
    }

    private static int minuten(JobService jobs, Long profilId, YearMonth monat) {
        return jobs.arbeitsstundenEinsaetze(profilId, monat.atDay(1), monat.atEndOfMonth(), JobFilter.ALLE).stream()
                .mapToInt(ArbeitsstundenEinsatz::minuten).sum();
    }

    /** „Auf einen Blick“: Achtung zuerst, dann Gutes und Infos; höchstens {@link #BLICK_MAX_ANZAHL}. */
    public static List<LifestyleKennzahlen.Hinweis> arbeitBlick(ArbeitEingabe e) {
        List<LifestyleKennzahlen.Hinweis> liste = new ArrayList<>();
        List<LifestyleKennzahlen.Hinweis> sonst = new ArrayList<>();
        e.werkstudent().forEach(t -> liste.add(new LifestyleKennzahlen.Hinweis(LifestyleKennzahlen.Art.ACHTUNG, ArbeitUebersichtText.ARBEIT, t, Navigationsziel.ARBEIT_EINSAETZE)));
        e.bewerbungen().stream().filter(b -> b.status().offen() || b.status() == BewerbungStatus.MERKLISTE)
                .map(BewerbungZeile::frist).filter(f -> f != null && !f.isBefore(e.heute()) && !f.isAfter(e.heute().plusDays(FRIST_TAGE)))
                .min(Comparator.naturalOrder()).ifPresent(f -> liste.add(new LifestyleKennzahlen.Hinweis(LifestyleKennzahlen.Art.ACHTUNG,
                        ArbeitUebersichtText.BEWERBUNG, ArbeitUebersichtText.frist(ChronoUnit.DAYS.between(e.heute(), f)), Navigationsziel.BEWERBUNGEN)));
        Integer saldo = e.saldoMinuten();
        if (saldo != null && saldo <= -SALDO_GRENZE) {
            liste.add(new LifestyleKennzahlen.Hinweis(LifestyleKennzahlen.Art.ACHTUNG, ArbeitUebersichtText.STUNDENKONTO, ArbeitUebersichtText.imMinus(-saldo), Navigationsziel.ARBEIT_STUNDENKONTO));
        } else if (saldo != null && saldo >= SALDO_GRENZE) {
            sonst.add(new LifestyleKennzahlen.Hinweis(LifestyleKennzahlen.Art.INFO, ArbeitUebersichtText.STUNDENKONTO, ArbeitUebersichtText.imPlus(saldo), Navigationsziel.ARBEIT_STUNDENKONTO));
        }
        if (e.minutenMonat() > 0 && e.minutenVormonat() > 0) {
            sonst.add(new LifestyleKennzahlen.Hinweis(e.minutenMonat() >= e.minutenVormonat() ? LifestyleKennzahlen.Art.GUT : LifestyleKennzahlen.Art.INFO,
                    ArbeitUebersichtText.EINSAETZE, ArbeitUebersichtText.monatsVergleich(e.minutenMonat(), e.minutenVormonat()), Navigationsziel.ARBEIT_EINSAETZE));
        }
        e.ziel().ifPresent(f -> sonst.add(new LifestyleKennzahlen.Hinweis(f.erreicht() ? LifestyleKennzahlen.Art.GUT : LifestyleKennzahlen.Art.INFO,
                ArbeitUebersichtText.BEWERBUNGSZIEL, ArbeitUebersichtText.ziel(f.gezaehlt(), f.ziel().anzahl()), Navigationsziel.BEWERBUNGEN)));
        liste.addAll(sonst);
        return liste.size() > BLICK_MAX_ANZAHL ? List.copyOf(liste.subList(0, BLICK_MAX_ANZAHL)) : liste;
    }

    /** „Deine Werte“: Einsätze (mit ▲/▼ zum Vormonat), Stundenkonto, Jobs, offene Bewerbungen, Zusagen. */
    public static List<LifestyleKennzahlen.Karte> arbeitKarten(ArbeitEingabe e) {
        var neutral = LifestyleKennzahlen.Tendenz.NEUTRAL;
        int diff = e.minutenMonat() - e.minutenVormonat();
        List<LifestyleKennzahlen.Karte> karten = new ArrayList<>();
        karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.ARBEIT_EINSAETZE, ArbeitUebersichtText.EINSAETZE + " " + ArbeitUebersichtText.imMonat(e.heute().getMonth()),
                ArbeitUebersichtText.stunden(e.minutenMonat()), diff == 0 ? null : ArbeitUebersichtText.aenderung(diff), neutral,
                ArbeitUebersichtText.TIPP_EINSAETZE));
        if (e.saldoMinuten() != null) {
            int s = e.saldoMinuten();
            karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.ARBEIT_STUNDENKONTO, ArbeitUebersichtText.STUNDENKONTO, ArbeitUebersichtText.saldo(s), null,
                    s > 0 ? LifestyleKennzahlen.Tendenz.GUT : s < 0 ? LifestyleKennzahlen.Tendenz.SCHLECHT : neutral, ArbeitUebersichtText.TIPP_KONTO));
        }
        karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.ARBEIT_JOBPROFILE, ArbeitUebersichtText.JOBS, String.valueOf(e.jobs()), null, neutral,
                ArbeitUebersichtText.TIPP_JOBS));
        karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.BEWERBUNGEN, ArbeitUebersichtText.OFFEN,
                String.valueOf(e.bewerbungen().stream().filter(b -> b.status().offen()).count()), null, neutral, ArbeitUebersichtText.TIPP_OFFEN));
        karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.BEWERBUNGEN, ArbeitUebersichtText.ZUSAGEN,
                String.valueOf(e.bewerbungen().stream().filter(b -> b.status() == BewerbungStatus.ZUSAGE).count()), null, neutral,
                ArbeitUebersichtText.TIPP_ZUSAGEN));
        return karten;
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
