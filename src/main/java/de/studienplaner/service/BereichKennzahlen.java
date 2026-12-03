package de.studienplaner.service;

import de.studienplaner.model.BewerbungStatus;
import de.studienplaner.model.Verguetung;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Runde 15d/16: die Rechnung der Arbeit-Übersicht („Auf einen Blick“, „Deine Werte“, Verlauf); stellt nur vorhandene Rechnungen zusammen. */
public final class BereichKennzahlen {

    static final int FRIST_TAGE = 7;
    static final int BLICK_MAX_ANZAHL = 6;
    /** „Deine Werte“: höchstens zwei Zeilen zu vier Kacheln. */
    static final int KARTEN_MAX = 8;
    /** Ab so vielen Minuten Plus oder Minus (10 Std.) lohnt ein Hinweis. */
    static final int SALDO_GRENZE = 600;
    static final int VERLAUF_MONATE = 6;
    static final int WOCHEN_SCHNITT = 4;

    private BereichKennzahlen() {
    }

    /** Alles, was die Arbeit-Übersicht rechnet; der Saldo ist null ohne Stundenkonto, {@code zusatz} null ohne Verdienst und Verlauf. */
    public record ArbeitEingabe(LocalDate heute, int minutenMonat, int minutenVormonat, Integer saldoMinuten, int jobs,
                                List<BewerbungZeile> bewerbungen, Optional<KarriereRegeln.Fortschritt> ziel, List<String> werkstudent,
                                Zusatz zusatz) {

        /** Ohne Zusatz: nur die Werte der Runde 15d. */
        public ArbeitEingabe(LocalDate heute, int minutenMonat, int minutenVormonat, Integer saldoMinuten, int jobs,
                             List<BewerbungZeile> bewerbungen, Optional<KarriereRegeln.Fortschritt> ziel, List<String> werkstudent) {
            this(heute, minutenMonat, minutenVormonat, saldoMinuten, jobs, bewerbungen, ziel, werkstudent, null);
        }
    }

    /** Ein Monat des Verlaufs (Minuten und Brutto, auch Geplantes). */
    public record Monat(YearMonth monat, int minuten, double brutto) { }

    /**
     * Runde 16: Verdienst, Wochenstunden, offene Lohnzahlungen, nächster Einsatz und Verlauf. Brutto ist eine Rechnung aus den Einsätzen
     * (auch geplante); {@code minutenProWoche} ist der Schnitt der letzten 4 Wochen, {@code minijobMonat} die Monatsgrenze aus {@link SteuerWerte}.
     */
    public record Zusatz(Stammdaten.Beschaeftigung art, double bruttoMonat, double bruttoVormonat, Double bruttoJahr, double minijobMonat,
                         int minutenProWoche, Double stundenlohn, double offen, ArbeitsstundenEinsatz naechster, List<Monat> verlauf) { }

    /** Ein Balken des Verlaufs: Monatsname, Stunden, Brutto (leer ohne Verdienst), Höhe als Anteil 0 bis 1 (größter Monat = 1). */
    public record VerlaufBalken(String monat, String stunden, String brutto, double anteil, boolean aktuell) { }

    /** Liest die vorhandenen Rechnungen der Dienste. */
    public static ArbeitEingabe arbeitEingabe(JobService jobs, KarriereService karriere, Long profilId) {
        LocalDate heute = karriere.heute();
        YearMonth monat = YearMonth.from(heute);
        var konten = jobs.kontoGruppen(profilId, monat, JobFilter.ALLE);
        List<Monat> verlauf = new ArrayList<>();
        double offen = 0;
        for (int i = VERLAUF_MONATE - 1; i >= 0; i--) {
            YearMonth m = monat.minusMonths(i);
            MonatsStatistik st = jobs.monatsStatistik(profilId, m, JobFilter.ALLE);
            verlauf.add(new Monat(m, minuten(jobs, profilId, m), st.gesamt().doubleValue()));
            offen += st.offen().doubleValue();
        }
        var jobListe = jobs.jobsListe(profilId);
        double lohn = jobListe.stream().filter(j -> j.aktiv() && j.verguetung() == Verguetung.LOHN && j.eingabe().stundenlohn() != null)
                .mapToDouble(j -> j.eingabe().stundenlohn().doubleValue()).average().orElse(0);
        int vierWochen = jobs.arbeitsstundenEinsaetze(profilId, heute.minusDays(WOCHEN_SCHNITT * 7L - 1), heute, JobFilter.ALLE).stream()
                .mapToInt(ArbeitsstundenEinsatz::minuten).sum();
        ArbeitsstundenEinsatz naechster = jobs.arbeitsstundenEinsaetze(profilId, heute, heute.plusDays(60), JobFilter.ALLE).stream()
                .min(Comparator.comparing(ArbeitsstundenEinsatz::datum).thenComparing(ArbeitsstundenEinsatz::beginn)).orElse(null);
        Zusatz zusatz = new Zusatz(jobs.beschaeftigung(profilId).orElse(null), verlauf.get(VERLAUF_MONATE - 1).brutto(),
                verlauf.get(VERLAUF_MONATE - 2).brutto(), jobs.bruttoJahr(profilId, heute.getYear()).orElse(null),
                SteuerWerte.fuer(heute.getYear()).minijobGrenze(), vierWochen / WOCHEN_SCHNITT, lohn > 0 ? lohn : null, offen, naechster, verlauf);
        return new ArbeitEingabe(heute, minuten(jobs, profilId, monat), minuten(jobs, profilId, monat.minusMonths(1)),
                konten.isEmpty() ? null : konten.stream().mapToInt(JobService.KontoGruppe::kontostandMinuten).sum(),
                jobListe.size(), karriere.bewerbungen(profilId), karriere.fortschritt(profilId), jobs.werkstudentHinweise(profilId), zusatz);
    }

    private static int minuten(JobService jobs, Long profilId, YearMonth monat) {
        return jobs.arbeitsstundenEinsaetze(profilId, monat.atDay(1), monat.atEndOfMonth(), JobFilter.ALLE).stream()
                .mapToInt(ArbeitsstundenEinsatz::minuten).sum();
    }

    /** Antwortquote in Prozent (Antworten ÷ abgeschickte Bewerbungen); null ohne abgeschickte. */
    static Integer antwortQuote(List<BewerbungZeile> b) {
        long abgeschickt = b.stream().filter(x -> x.status() != BewerbungStatus.MERKLISTE).count();
        return abgeschickt == 0 ? null : (int) Math.round(100.0 * b.stream().filter(x -> x.status().antwort()).count() / abgeschickt);
    }

    /** Der Verlauf der letzten 6 Monate als Balken; leer ohne Zusatz. */
    public static List<VerlaufBalken> arbeitVerlauf(ArbeitEingabe e) {
        if (e.zusatz() == null) {
            return List.of();
        }
        int max = e.zusatz().verlauf().stream().mapToInt(Monat::minuten).max().orElse(0);
        return e.zusatz().verlauf().stream().map(m -> new VerlaufBalken(ArbeitUebersichtText.monatKurz(m.monat().getMonth()),
                ArbeitUebersichtText.stunden(m.minuten()), m.brutto() >= 0.5 ? FinanzPrognose.euro(m.brutto()) : "",
                max == 0 ? 0 : (double) m.minuten() / max, m.monat().equals(YearMonth.from(e.heute())))).toList();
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
        if (e.zusatz() != null) {
            grenzHinweise(e.zusatz(), liste, sonst);
        }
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

    /** Minijob-Grenzen (Monat, Jahr), 20-Stunden-Regel, nächster Einsatz, offene Auszahlung; Achtung in {@code achtung}, Infos in {@code sonst}. */
    private static void grenzHinweise(Zusatz z, List<LifestyleKennzahlen.Hinweis> achtung, List<LifestyleKennzahlen.Hinweis> sonst) {
        var ziel = Navigationsziel.ARBEIT_EINSAETZE;
        if (z.art() == Stammdaten.Beschaeftigung.MINIJOB) {
            double jahresGrenze = 12 * z.minijobMonat();
            if (z.bruttoMonat() > z.minijobMonat()) {
                achtung.add(new LifestyleKennzahlen.Hinweis(LifestyleKennzahlen.Art.ACHTUNG, ArbeitUebersichtText.MINIJOB,
                        ArbeitUebersichtText.ueberMonatsgrenze(z.bruttoMonat(), z.minijobMonat()), ziel));
            } else if (z.bruttoJahr() != null && z.bruttoJahr() > jahresGrenze) {
                achtung.add(new LifestyleKennzahlen.Hinweis(LifestyleKennzahlen.Art.ACHTUNG, ArbeitUebersichtText.MINIJOB,
                        ArbeitUebersichtText.ueberJahresgrenze(z.bruttoJahr(), jahresGrenze), ziel));
            } else if (z.bruttoJahr() != null) {
                sonst.add(new LifestyleKennzahlen.Hinweis(LifestyleKennzahlen.Art.INFO, ArbeitUebersichtText.MINIJOB,
                        ArbeitUebersichtText.bisJahresgrenze(jahresGrenze - z.bruttoJahr()), ziel));
            }
        }
        if (z.art() == Stammdaten.Beschaeftigung.WERKSTUDENT && z.minutenProWoche() > 0) {
            boolean zuViel = z.minutenProWoche() > JobGrenzen.WERKSTUDENT_STUNDEN * 60;
            (zuViel ? achtung : sonst).add(new LifestyleKennzahlen.Hinweis(zuViel ? LifestyleKennzahlen.Art.ACHTUNG : LifestyleKennzahlen.Art.INFO,
                    ArbeitUebersichtText.WOCHENSTUNDEN, ArbeitUebersichtText.wochenSchnitt(z.minutenProWoche(), JobGrenzen.WERKSTUDENT_STUNDEN), ziel));
        }
        if (z.naechster() != null) {
            sonst.add(new LifestyleKennzahlen.Hinweis(LifestyleKennzahlen.Art.INFO, ArbeitUebersichtText.NAECHSTER,
                    ArbeitUebersichtText.naechster(z.naechster().datum(), z.naechster().job()), ziel));
        }
        if (z.offen() >= 0.5) {
            sonst.add(new LifestyleKennzahlen.Hinweis(LifestyleKennzahlen.Art.INFO, ArbeitUebersichtText.AUSZAHLUNG,
                    ArbeitUebersichtText.offenesGeld(z.offen()), ziel));
        }
    }

    /** „Deine Werte“: Einsätze (mit ▲/▼ zum Vormonat), mit Zusatz Verdienst, Jahr, Wochenstunden, Stundenlohn, offene Auszahlung, dann Konto, Jobs, Bewerbungen. */
    public static List<LifestyleKennzahlen.Karte> arbeitKarten(ArbeitEingabe e) {
        var neutral = LifestyleKennzahlen.Tendenz.NEUTRAL;
        int diff = e.minutenMonat() - e.minutenVormonat();
        List<LifestyleKennzahlen.Karte> karten = new ArrayList<>();
        karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.ARBEIT_EINSAETZE, ArbeitUebersichtText.EINSAETZE + " " + ArbeitUebersichtText.imMonat(e.heute().getMonth()),
                ArbeitUebersichtText.stunden(e.minutenMonat()), diff == 0 ? null : ArbeitUebersichtText.aenderung(diff), neutral,
                ArbeitUebersichtText.TIPP_EINSAETZE));
        if (e.zusatz() != null) {
            zusatzKarten(e, karten);
        }
        if (e.saldoMinuten() != null) {
            int s = e.saldoMinuten();
            karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.ARBEIT_STUNDENKONTO, ArbeitUebersichtText.STUNDENKONTO, ArbeitUebersichtText.saldo(s), null,
                    s > 0 ? LifestyleKennzahlen.Tendenz.GUT : s < 0 ? LifestyleKennzahlen.Tendenz.SCHLECHT : neutral, ArbeitUebersichtText.TIPP_KONTO));
        }
        karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.ARBEIT_JOBPROFILE, ArbeitUebersichtText.JOBS, String.valueOf(e.jobs()), null, neutral,
                ArbeitUebersichtText.TIPP_JOBS));
        karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.BEWERBUNGEN, ArbeitUebersichtText.OFFEN,
                String.valueOf(e.bewerbungen().stream().filter(b -> b.status().offen()).count()), null, neutral, ArbeitUebersichtText.TIPP_OFFEN));
        Integer quote = e.zusatz() == null ? null : antwortQuote(e.bewerbungen());
        if (quote != null) {
            karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.BEWERBUNGEN, ArbeitUebersichtText.ANTWORTQUOTE, quote + " %", null, neutral,
                    ArbeitUebersichtText.TIPP_ANTWORTQUOTE));
        }
        karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.BEWERBUNGEN, ArbeitUebersichtText.ZUSAGEN,
                String.valueOf(e.bewerbungen().stream().filter(b -> b.status() == BewerbungStatus.ZUSAGE).count()), null, neutral,
                ArbeitUebersichtText.TIPP_ZUSAGEN));
        return karten.size() > KARTEN_MAX ? List.copyOf(karten.subList(0, KARTEN_MAX)) : karten;
    }

    /** Verdienst (▲/▼ zum Vormonat), Jahr, Wochenstunden, Stundenlohn, offene Auszahlung. */
    private static void zusatzKarten(ArbeitEingabe e, List<LifestyleKennzahlen.Karte> karten) {
        Zusatz z = e.zusatz();
        var neutral = LifestyleKennzahlen.Tendenz.NEUTRAL;
        double diff = z.bruttoMonat() - z.bruttoVormonat();
        boolean gleich = Math.abs(diff) < 0.5;
        karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.ARBEIT_EINSAETZE, ArbeitUebersichtText.VERDIENST + " " + ArbeitUebersichtText.imMonat(e.heute().getMonth()),
                FinanzPrognose.euro(z.bruttoMonat()), gleich ? null : ArbeitUebersichtText.verdienstAenderung(diff),
                gleich ? neutral : diff > 0 ? LifestyleKennzahlen.Tendenz.GUT : LifestyleKennzahlen.Tendenz.SCHLECHT, ArbeitUebersichtText.TIPP_VERDIENST));
        if (z.bruttoJahr() != null) {
            karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.ARBEIT_EINSAETZE, ArbeitUebersichtText.VERDIENST + " " + e.heute().getYear(),
                    FinanzPrognose.euro(z.bruttoJahr()), null, neutral, ArbeitUebersichtText.TIPP_VERDIENST_JAHR));
        }
        karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.ARBEIT_EINSAETZE, ArbeitUebersichtText.WOCHENSTUNDEN,
                ArbeitUebersichtText.stunden(z.minutenProWoche()), null, neutral, ArbeitUebersichtText.TIPP_WOCHENSTUNDEN));
        if (z.stundenlohn() != null) {
            karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.ARBEIT_JOBPROFILE, ArbeitUebersichtText.STUNDENLOHN,
                    FinanzPrognose.euro(z.stundenlohn()), null, neutral, ArbeitUebersichtText.TIPP_STUNDENLOHN));
        }
        if (z.offen() >= 0.5) {
            karten.add(new LifestyleKennzahlen.Karte(Navigationsziel.ARBEIT_EINSAETZE, ArbeitUebersichtText.AUSZAHLUNG,
                    FinanzPrognose.euro(z.offen()), null, neutral, ArbeitUebersichtText.TIPP_AUSZAHLUNG));
        }
    }
}
