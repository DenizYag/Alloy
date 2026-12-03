package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.BewerbungStatus;
import de.studienplaner.model.BuchungsGrund;
import de.studienplaner.model.Gehaltsart;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Modul;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Verguetung;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.ZielArt;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.model.Wertung;
import de.studienplaner.repository.ModulRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Das Beispielprofil: ein NEUES Profil „Erika Beispiel“ mit ausschließlich erfundenen Daten in jedem Bereich der App (Profil, Module, Versuche, Kalender,
 * Materialpläne, Lern-Plan, Arbeit, Prognose), damit sich alles ausprobieren lässt. Alle Datumsangaben sind relativ zu heute. Das Profil trägt zwei Merkmale
 * (Nutzername und Hochschule); nur ein Profil mit beiden gilt als Beispielprofil. Anlegen ersetzt höchstens dieses eine Profil, kein anderes wird je berührt.
 * Alles geschieht in einer Transaktion: Scheitert etwas, bleibt nichts zurück. Die Sicherung vorher ist Sache des Aufrufers.
 */
@Service
public class BeispielProfil {

    public static final String NUTZER = "Erika Beispiel";
    public static final String HOCHSCHULE = "Beispielhochschule";
    public static final String PROFILNAME = "Beispielstudium Informatik";

    /** Das aktuelle Fachsemester des Beispielprofils. */
    static final int AKTUELL = 4;

    /** Was angelegt wurde (für Meldung und Tests). */
    public record Ergebnis(Long profilId, int bereiche, int module, int versuche, int kalenderEintraege, int plaene, int jobs) {
    }

    private final StudiengangService studiengangService;
    private final ModulbereichService bereichService;
    private final ModulService modulService;
    private final KalenderService kalender;
    private final MaterialplanService material;
    private final LernplanService lernplan;
    private final JobService jobService;
    private final EinstellungService einstellung;
    private final ModulRepository modulRepository;
    private final de.studienplaner.repository.FinanzEintragRepository finanzen;
    private final de.studienplaner.repository.FinanzMerkerRepository merker;
    private final de.studienplaner.repository.WunschRepository wuensche;
    private final de.studienplaner.repository.WunschPreisRepository wunschPreise;
    // Runde 11: erst bei Bedarf (nur anlegenMitFinanzen); viele Tests laden das Beispielprofil ohne LebenService
    private final org.springframework.beans.factory.ObjectProvider<LebenService> leben;
    // Runde 15: ebenfalls erst bei Bedarf; fehlt ein Dienst, entfällt sein Bereich
    private final org.springframework.beans.factory.ObjectProvider<KarriereService> karriere;
    private final org.springframework.beans.factory.ObjectProvider<ZieleService> ziele;
    private final org.springframework.beans.factory.ObjectProvider<KarteikartenService> karteikarten;
    private final org.springframework.beans.factory.ObjectProvider<LernTimerService> lernTimer;
    private final org.springframework.beans.factory.ObjectProvider<ProduktivService> produktiv;

    /** Runde 9: die zwei Konten des Beispielprofils mit erfundenen IBAN-Teilen (Umbuchungen zwischen ihnen zählen nirgends mit). */
    public static final String GIROKONTO = "Beispiel Girokonto";
    public static final String GEMEINSAM = "Beispiel Gemeinsames Konto";
    /** Runde 15: das Sparkonto (eine Umbuchung im Vormonat). */
    public static final String SPARKONTO = "Beispiel Sparkonto";
    /** Runde 15: Text des Gehalts der Werkstudenten-Stelle (erfunden), dem Job-Profil „Beispielhilfskraft“ zugeordnet. */
    public static final String GEHALT_TEXT = "Gehalt Beispielinstitut";

    public BeispielProfil(StudiengangService studiengangService, ModulbereichService bereichService, ModulService modulService, KalenderService kalender,
                          MaterialplanService material, LernplanService lernplan, JobService jobService, EinstellungService einstellung,
                          ModulRepository modulRepository, de.studienplaner.repository.FinanzEintragRepository finanzen,
                          de.studienplaner.repository.FinanzMerkerRepository merker, de.studienplaner.repository.WunschRepository wuensche,
                          de.studienplaner.repository.WunschPreisRepository wunschPreise,
                          org.springframework.beans.factory.ObjectProvider<LebenService> leben,
                          org.springframework.beans.factory.ObjectProvider<KarriereService> karriere,
                          org.springframework.beans.factory.ObjectProvider<ZieleService> ziele,
                          org.springframework.beans.factory.ObjectProvider<KarteikartenService> karteikarten,
                          org.springframework.beans.factory.ObjectProvider<LernTimerService> lernTimer,
                          org.springframework.beans.factory.ObjectProvider<ProduktivService> produktiv) {
        this.leben = leben;
        this.karriere = karriere;
        this.ziele = ziele;
        this.karteikarten = karteikarten;
        this.lernTimer = lernTimer;
        this.produktiv = produktiv;
        this.wuensche = wuensche;
        this.wunschPreise = wunschPreise;
        this.finanzen = finanzen;
        this.merker = merker;
        this.studiengangService = studiengangService;
        this.bereichService = bereichService;
        this.modulService = modulService;
        this.kalender = kalender;
        this.material = material;
        this.lernplan = lernplan;
        this.jobService = jobService;
        this.einstellung = einstellung;
        this.modulRepository = modulRepository;
    }

    /** Ist dieses Profil das Beispielprofil (beide Merkmale)? */
    static boolean istBeispiel(Studiengang s) {
        return NUTZER.equals(s.getNutzerName()) && HOCHSCHULE.equals(s.getHochschule());
    }

    /** Die Nummer des Beispielprofils, wenn es eines gibt. */
    @Transactional(readOnly = true)
    public Optional<Long> vorhandenes() {
        return studiengangService.alleProfile().stream().filter(BeispielProfil::istBeispiel).map(Studiengang::getId).findFirst();
    }

    /** Löscht das Beispielprofil (nur dieses); false, wenn es keines gibt. */
    @Transactional
    public boolean loeschen() {
        Optional<Long> id = vorhandenes();
        id.ifPresent(studiengangService::profilLoeschen);
        return id.isPresent();
    }

    // ---------------------------------------------------------------- Aufbau

    private LocalDate heute;
    private int bestandenZaehler;
    private Long pid;

    /**
     * Runde 9: das Beispielprofil, wie die App es anlegt: {@link #anlegen()} und dazu die Lifestyle-Finanzen (zwei Konten mit IBAN-Teil,
     * Umbuchungen, Sparen). Die Tests bauen weiter auf {@link #anlegen()} ohne Finanzen auf und legen ihre eigenen Buchungen an.
     */
    @Transactional
    public synchronized Ergebnis anlegenMitFinanzen() {
        Ergebnis e = anlegen();
        finanzen();
        lohnAbgleich();
        profilUndStammdaten();
        training();
        runde15Daten();
        return e;
    }

    // ---------------------------------------------------------------- Runde 15: Karriere, Ziele, Lernen, Notizen, Sparziel

    /** Nur diese Dienste kennt das Beispielprofil erst bei Bedarf; fehlt einer (kleine Tests), entfällt sein Bereich. */
    private void runde15Daten() {
        Long a = modulNummer("Beispielsysteme");
        Long b = modulNummer("Beispieldatenbanken");
        Long sparplan = sparziel();
        KarriereService k = karriere.getIfAvailable();
        if (k != null) {
            bewerbungen(k);
        }
        ZieleService z = ziele.getIfAvailable();
        if (z != null) {
            zieleUndGewohnheiten(z, a, sparplan);
        }
        KarteikartenService karten = karteikarten.getIfAvailable();
        if (karten != null) {
            karteikarten(karten, a, b);
        }
        LernTimerService timer = lernTimer.getIfAvailable();
        if (timer != null) {
            lernzeiten(timer, a, b);
        }
        ProduktivService p = produktiv.getIfAvailable();
        if (p != null) {
            p.notizSpeichern(pid, null, BeispielProfilText.NOTIZEN[0][0], BeispielProfilText.NOTIZEN[0][1], a);
            p.notizSpeichern(pid, null, BeispielProfilText.NOTIZEN[1][0], BeispielProfilText.NOTIZEN[1][1], b);
            p.notizSpeichern(pid, null, BeispielProfilText.NOTIZEN[2][0], BeispielProfilText.NOTIZEN[2][1], null);
        }
    }

    private Long modulNummer(String name) {
        return modulService.alleModule(pid).stream().filter(m -> m.name().equals(name)).findFirst().orElseThrow().id();
    }

    /** Ein Sparplan mit Zielbetrag und Zieldatum; die Umbuchungen „Sparen“ ab heute zählen zum Fortschritt (der Beginn ist der Tag des Zieldatums). */
    private Long sparziel() {
        LebenService l = leben.getObject();
        Long plan = l.planSpeichern(pid, null, LebenService.SPARPLAN, BeispielProfilText.SPARZIEL, 2400.0, 600.0, 1.5, 150.0);
        l.planZielDatumSetzen(plan, heute.plusMonths(9));
        buchung(GIROKONTO, heute, "150.00", false, FinanzKategorien.SPAREN, "Sparziel Beispielreise");
        buchung(GIROKONTO, heute, "100.00", false, FinanzKategorien.SPAREN, "Sparziel Beispielreise");
        return plan;
    }

    /** Ein Tag vor {@code zurueck} Tagen, aber nie vor dem Montag der laufenden Woche (zählt zum Wochenziel). */
    private LocalDate dieseWoche(int zurueck) {
        LocalDate montag = heute.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate tag = heute.minusDays(zurueck);
        return tag.isBefore(montag) ? montag : tag;
    }

    private void bewerbungen(KarriereService k) {
        k.zielSetzen(pid, new KarriereRegeln.Ziel(5, KarriereRegeln.Zeitraum.WOCHE));
        String s = BeispielProfilText.BEWERBUNG_NOTIZ;
        // Merkliste: Frist in 2 Tagen („Nächster Schritt“), eine zweite später
        k.speichern(pid, new BewerbungZeile(null, BeispielProfilText.FIRMA_MERKLISTE, BeispielProfilText.STELLE_WERKSTUDENT, BewerbungStatus.MERKLISTE, null,
                null, heute.plusDays(2), null, null, null, s));
        k.speichern(pid, new BewerbungZeile(null, BeispielProfilText.FIRMA_MERKLISTE_SPAETER, BeispielProfilText.STELLE_ASSISTENZ, BewerbungStatus.MERKLISTE,
                null, null, heute.plusDays(25), null, null, null, null));
        k.speichern(pid, new BewerbungZeile(null, BeispielProfilText.FIRMA_BEWORBEN, BeispielProfilText.STELLE_PRAKTIKUM, BewerbungStatus.BEWORBEN, null,
                dieseWoche(1), null, null, null, null, null));
        k.speichern(pid, new BewerbungZeile(null, BeispielProfilText.FIRMA_GESPRAECH, BeispielProfilText.STELLE_WERKSTUDENT, BewerbungStatus.GESPRAECH, null,
                dieseWoche(3), null, heute.plusDays(6), LocalTime.of(14, 30), null, null));
        k.speichern(pid, new BewerbungZeile(null, BeispielProfilText.FIRMA_ZUSAGE, BeispielProfilText.STELLE_ASSISTENZ, BewerbungStatus.ZUSAGE, null,
                heute.minusDays(40), null, null, null, null, null));
        k.speichern(pid, new BewerbungZeile(null, BeispielProfilText.FIRMA_ABSAGE, BeispielProfilText.STELLE_PRAKTIKUM, BewerbungStatus.ABSAGE, null,
                heute.minusDays(30), null, null, null, null, null));
    }

    private void zieleUndGewohnheiten(ZieleService z, Long modul, Long sparplan) {
        // Gewohnheiten: täglich (Serie läuft seit gestern, Lücken davor), Mo/Mi/Fr, dreimal pro Woche (Di/Do/Sa gehakt); je zwölf Wochen mit Lücken
        Set<DayOfWeek> alle = Set.of(DayOfWeek.values());
        Set<DayOfWeek> sport = Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
        Set<DayOfWeek> karten = Set.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.SATURDAY);
        List<Set<DayOfWeek>> tage = List.of(alle, sport, karten);
        for (int g = 0; g < 3; g++) {
            Long id = z.gewohnheitSpeichern(pid, null, BeispielProfilText.GEWOHNHEITEN[g], tage.get(g), g == 2 ? 3 : null);
            for (int zurueck = 84; zurueck >= 1; zurueck--) { // heute bleibt offen
                LocalDate tag = heute.minusDays(zurueck);
                boolean luecke = zurueck > 9 && (zurueck * (g + 3)) % 5 < 2; // die letzten Tage lückenlos: eine laufende Serie
                if (tage.get(g).contains(tag.getDayOfWeek()) && !luecke) {
                    z.abhaken(id, tag, true);
                }
            }
        }
        // Ziele: je eine Art (Modul, Teilschritte, Zähler, Manuell, Sparziel) und eines von Hand erreicht
        z.zielSpeichern(pid, null, BeispielProfilText.ZIEL_MODUL, heute.plusDays(45), ZielArt.MODUL, modul, null, null, null, null, false);
        Long ziel2 = z.zielSpeichern(pid, null, BeispielProfilText.ZIEL_PRAKTIKUM, heute.plusDays(90), ZielArt.TEILSCHRITTE, null, null, null, null, null, false);
        schritte(z, ziel2, BeispielProfilText.ZIEL_PRAKTIKUM_SCHRITTE, 2);
        z.zielSpeichern(pid, null, BeispielProfilText.ZIEL_ZAEHLER, heute.plusDays(60), ZielArt.ZAEHLER, null, null, 3, 10, null, false);
        z.zielSpeichern(pid, null, BeispielProfilText.ZIEL_MANUELL, heute.plusDays(120), ZielArt.MANUELL, null, null, null, null, 40, false);
        z.zielSpeichern(pid, null, BeispielProfilText.SPARZIEL, heute.plusMonths(9), ZielArt.SPARZIEL, null, sparplan, null, null, null, false);
        z.zielSpeichern(pid, null, BeispielProfilText.ZIEL_ERLEDIGT, heute.minusDays(20), ZielArt.MANUELL, null, null, null, null, 100, true);
        // Tagesreflexionen der letzten drei Wochen (jeder dritte Tag fehlt)
        int[] stimmung = {3, 4, 4, 2, 3, 5, 4, 3, 4, 2, 3, 4, 5, 4};
        int n = 0;
        for (int zurueck = 21; zurueck >= 1; zurueck--) {
            if (zurueck % 3 != 0) {
                z.reflexionSpeichern(pid, null, heute.minusDays(zurueck), stimmung[n % stimmung.length],
                        BeispielProfilText.REFLEXION_GUT[n % BeispielProfilText.REFLEXION_GUT.length],
                        BeispielProfilText.REFLEXION_SCHWACH[n % BeispielProfilText.REFLEXION_SCHWACH.length],
                        BeispielProfilText.REFLEXION_MORGEN[n % BeispielProfilText.REFLEXION_MORGEN.length]);
                n++;
            }
        }
    }

    private void schritte(ZieleService z, Long ziel, String[] texte, int erledigt) {
        for (int i = 0; i < texte.length; i++) {
            Long id = z.schrittHinzufuegen(ziel, texte[i]);
            if (i < erledigt) {
                z.schrittAbhaken(id, true);
            }
        }
    }

    /** Karteikarten für zwei Module: verschiedene Leitner-Fächer (je Karte mehr richtige Antworten), die letzten je Modul heute fällig. */
    private void karteikarten(KarteikartenService k, Long a, Long b) {
        String[][][] karten = {BeispielProfilText.KARTEN_SYSTEME, BeispielProfilText.KARTEN_DATENBANKEN};
        Long[] module = {a, b};
        for (int m = 0; m < 2; m++) {
            String[][] inhalt = karten[m];
            for (int i = 0; i < inhalt.length; i++) {
                Long id = k.speichern(pid, null, module[m], inhalt[i][0], inhalt[i][1]);
                for (int richtig = 0; richtig < inhalt.length - 1 - i; richtig++) {
                    k.antworten(id, true);
                }
            }
        }
    }

    /** Lernzeit der letzten gut drei Monate an rund 40 % der Tage (Mo bis Fr dichter), Minuten und Startzeiten gemischt: Heatmap und „Beste Lernzeiten“. */
    private void lernzeiten(LernTimerService t, Long a, Long b) {
        int[] minuten = {15, 30, 45, 60, 90, 120, 150};
        LocalTime[] start = {LocalTime.of(8, 30), LocalTime.of(13, 0), LocalTime.of(19, 0)};
        for (int zurueck = 110; zurueck >= 1; zurueck--) {
            LocalDate tag = heute.minusDays(zurueck);
            boolean wochenende = tag.getDayOfWeek().getValue() >= 6;
            int wuerfel = (zurueck * 37 + 11) % 100; // fester Zufall: gleiche Daten bei jedem Anlegen
            if (wuerfel < (wochenende ? 20 : 48)) {
                int min = minuten[(zurueck * 7) % minuten.length];
                t.lernzeitEintragen(pid, zurueck % 2 == 0 ? a : b, tag.atTime(start[(zurueck * 5) % start.length]).plusMinutes(min), min);
            }
        }
    }

    /** Legt das Beispielprofil an (ein vorhandenes wird vorher gelöscht). */
    @Transactional
    public synchronized Ergebnis anlegen() {
        loeschen();
        heute = kalender.heute();
        bestandenZaehler = 0;
        Studiengang profil = profilAnlegen();
        pid = profil.getId();
        einstellung.setzen(pid, Option.EINHEITSDAUER, 90);

        Long grund = bereich("Beispiel Grundlagen", 27, true, Wertung.NORMAL);
        Long vertiefung = bereich("Beispiel Vertiefung", 33, true, Wertung.NORMAL);
        Long wahl = bereich("Beispiel Wahlbereich", 12, false, Wertung.OHNE);
        Long schluessel = bereich("Beispiel Schlüsselkompetenzen", 12, false, Wertung.NORMAL);
        Long arbeit = bereich("Beispiel Abschluss", 12, true, Wertung.VIERFACH);

        // ---- Module und Versuche: bestanden (mit Note und ohne), anerkannt
        Long m1 = modul("Beispielmathematik Eins", 9, grund, Semesterlage.BEIDE, "BM1", 1);
        Long m2 = modul("Beispielmathematik Zwei", 9, grund, semesterlageVon(2), null, 2);
        Long m3 = modul("Beispielprogrammierung", 9, grund, Semesterlage.BEIDE, "BP", 1);
        Long m4 = modul("Beispiellogik", 6, grund, semesterlageVon(1), null, 1);
        bestanden(m1, 1, 1.7);
        bestanden(m2, 2, 2.3);
        bestanden(m3, 2, null); // „B“: bestanden ohne Note
        bestanden(m4, 1, 3.0);

        Long w1 = modulNachgetragen("Beispielethik", 3, wahl, 2.0); // anerkannt
        Long w2 = modul("Beispielkunst", 3, wahl, Semesterlage.BEIDE, null, 3);
        Long s1 = modul("Beispielschreiben", 3, schluessel, Semesterlage.BEIDE, "BS", 3);
        bestanden(w2, 3, 1.3);
        bestanden(s1, 3, 2.0);

        // ---- nicht bestanden: 2 von 4 und 4 von 4
        Long v1 = modul("Beispielalgorithmen", 9, vertiefung, Semesterlage.BEIDE, null, 3);
        durchgefallen(v1, 2);
        durchgefallen(v1, 3);
        Long v2 = modul("Beispielnetze", 6, vertiefung, Semesterlage.BEIDE, "BN", 2);
        for (int semester = 1; semester <= 4; semester++) {
            durchgefallen(v2, semester);
        }

        // ---- geplant: ohne Termin, mit Termin in 10 Tagen bzw. in Monaten, ein Lage-Regel-Fall, ein doppelter Versuch, eine Voraussetzung
        Long a = modul("Beispielsysteme", 6, vertiefung, Semesterlage.BEIDE, "BSY", 4);   // Stoff An
        Long b = modul("Beispieldatenbanken", 9, vertiefung, Semesterlage.BEIDE, null, 4);  // Stoff Aus
        Long c = modul("Beispielrobotik", 6, vertiefung, Semesterlage.BEIDE, "BR", 5);
        Long d = modul("Beispielgrafik", 3, wahl, Semesterlage.BEIDE, null, 4);             // offen
        Long e = modul("Beispielwinterkurs", 6, wahl, Semesterlage.WINTER, null, 5);        // Lage-Regel-Fall
        Long f = modul("Beispielduplikat", 6, wahl, Semesterlage.BEIDE, null, 4);           // doppelter Versuch
        Long g = modul("Beispielrhetorik", 6, schluessel, Semesterlage.BEIDE, null, 4);     // Voraussetzung fehlt
        Long h = modul("Beispielabschlussarbeit", 12, arbeit, Semesterlage.BEIDE, "BA", 6);
        Long h2 = modul("Beispielkolloquium", 3, arbeit, Semesterlage.BEIDE, null, 6);
        Long i = modul("Beispielpraktikum", 6, vertiefung, Semesterlage.BEIDE, null, 4);

        LocalDate imSemester = termin(AKTUELL, 10);
        einplanen(a, AKTUELL, imSemester, LocalTime.of(9, 0), "Raum B1");
        einplanen(b, AKTUELL, termin(AKTUELL, 40), LocalTime.of(14, 0), "Raum B2");
        einplanen(c, AKTUELL + 2, termin(AKTUELL + 2, 0), LocalTime.of(10, 0), "Raum B3");
        einplanen(i, AKTUELL, null, null, null); // ohne Termin
        // Lage-Regel-Fall: Das Modul ist im Winter eingeplant und wird dann als Sommer-Modul angeboten: Der Planer warnt (eine Warnung sperrt nie).
        einplanen(e, semesterMit(Semesterlage.WINTER, AKTUELL), null, null, null);
        modulService.modulAendern(e, new ModulEingabe("Beispielwinterkurs", 6, 5, wahl, Semesterlage.SOMMER, false, null, null, null, null, null));
        LocalDate doppelt = termin(AKTUELL, 20);
        einplanen(f, AKTUELL, doppelt, LocalTime.of(11, 0), "Raum B4");
        modulService.einplanen(f, AKTUELL + 1, 1, null, null, null, GeplantRegel.Wahl.BEIDE_LASSEN);
        doppelterVersuch(f, AKTUELL + 1, doppelt);
        einplanen(g, AKTUELL, null, null, null);
        modulService.modulAendern(g, new ModulEingabe("Beispielrhetorik", 6, 4, schluessel, Semesterlage.BEIDE, false, null, null, null, null, null,
                new VoraussetzungenEingabe(List.of(List.of(d)), null))); // Voraussetzung (Beispielgrafik) ist noch offen: Warnung
        einplanen(h, AKTUELL + 2, null, null, null);
        einplanen(h2, AKTUELL + 2, null, null, null);

        kalenderAnlegen(a, b, c, d);
        materialplaene(a, b, imSemester);
        arbeit();
        planAnlegen(a, b);

        int versuche = modulService.alleModule(pid).stream().mapToInt(z -> modulService.versuche(z.id()).size()).sum();
        return new Ergebnis(pid, 5, modulService.alleModule(pid).size(), versuche, kalender.termineImZeitraum(pid, heute.minusDays(200), heute.plusDays(400)).size(),
                lernplan.plaene(pid).size(), 2);
    }

    // ---------------------------------------------------------------- Profil, Bereiche, Module

    private Studiengang profilAnlegen() {
        // Studienbeginn: Das Halbjahr von Fachsemester 2, mit einem angerechneten Fachsemester ergibt das aktuelle Fachsemester 4.
        String beginn = Studienverlauf.beginnText(SemesterDatum.halbjahr(2, AKTUELL, heute));
        Semesterlage erste = winter(1) ? Semesterlage.WINTER : Semesterlage.SOMMER;
        return studiengangService.profilAnlegen(new ProfilEingabe(PROFILNAME, Abschluss.BACHELOR, AKTUELL, 180, 6, 0, 4, erste, NUTZER, HOCHSCHULE, beginn, 1,
                new BigDecimal("2.0"), 3, false));
    }

    private Long bereich(String name, int mindestCp, boolean pflicht, Wertung wertung) {
        return bereichService.modulbereichAnlegen(pid, name, mindestCp, pflicht, null, null, 0, wertung).getId();
    }

    private Long modul(String name, int lp, Long bereich, Semesterlage lage, String kuerzel, int regelsemester) {
        ModulInfo info = kuerzel == null ? null : new ModulInfo(kuerzel, null, null, null, null, null, null, null, null, null, null);
        return modulService.modulAnlegen(pid, new ModulEingabe(name, lp, regelsemester, bereich, lage, false, null, null, null, info, null)).id();
    }

    private Long modulNachgetragen(String name, int lp, Long bereich, double note) {
        return modulService.modulAnlegen(pid, name, lp, null, bereich, Semesterlage.BEIDE, true, note).id();
    }

    // ---------------------------------------------------------------- Semester relativ zu heute

    /** Ist dieses Fachsemester ein Wintersemester? (Das aktuelle richtet sich nach heute, die anderen wechseln ab.) */
    boolean winter(int semester) {
        boolean heuteWinter = Studienverlauf.lageHeute(heute) == Semesterlage.WINTER;
        return (Math.abs(AKTUELL - semester) % 2 == 0) == heuteWinter;
    }

    private Semesterlage semesterlageVon(int semester) {
        return winter(semester) ? Semesterlage.WINTER : Semesterlage.SOMMER;
    }

    /** Das erste Semester ab {@code ab} mit dieser Lage. */
    private int semesterMit(Semesterlage lage, int ab) {
        int semester = ab;
        while (semesterlageVon(semester) != lage) {
            semester++;
        }
        return semester;
    }

    /** Ein Prüfungstag im Semester: frühestens in {@code tageAb} Tagen, immer in der Prüfungsphase des Semesters. */
    LocalDate termin(int semester, int tageAb) {
        SemesterDatum.Pruefungsphase phase = SemesterDatum.pruefungsphase(semester, AKTUELL, heute);
        LocalDate tag = heute.plusDays(tageAb).isBefore(phase.von()) ? phase.von() : heute.plusDays(tageAb);
        return tag.isAfter(phase.bis()) ? phase.bis() : tag;
    }

    // ---------------------------------------------------------------- Versuche

    private Long letzterVersuch(Long modul) {
        modulRepository.flush(); // ein neuer Versuch bekommt seine Nummer erst beim Schreiben
        return modulService.versuche(modul).stream().mapToLong(VersuchZeile::id).max().orElseThrow();
    }

    private void einplanen(Long modul, int semester, LocalDate tag, LocalTime uhrzeit, String ort) {
        modulService.einplanen(modul, semester, 1, tag, uhrzeit, ort);
    }

    private void bestanden(Long modul, int semester, Double note) {
        modulService.einplanen(modul, semester, 1);
        Long versuch = letzterVersuch(modul);
        modulService.ergebnisAendern(versuch, Versuchsergebnis.BESTANDEN, note);
        // Prüfungstag im laufenden Kalenderjahr (Februar bis Juli), sonst fehlen die Ergebnisse im „Dein Jahr“ (zählt nur Versuche mit Datum im Jahr)
        LocalDate tag = heute.withDayOfYear(1).plusDays(40 + 25L * bestandenZaehler++);
        for (Versuch v : modulRepository.findById(modul).orElseThrow().getVersuche()) {
            if (versuch.equals(v.getId())) {
                v.setPruefungsdatum(tag.isBefore(heute) ? tag : heute.minusDays(1));
            }
        }
    }

    private void durchgefallen(Long modul, int semester) {
        modulService.einplanen(modul, semester, 1);
        modulService.ergebnisAendern(letzterVersuch(modul), Versuchsergebnis.NICHT_BESTANDEN, null);
    }

    /** Gibt dem Versuch im Semester dasselbe Datum wie dem ersten (gleicher Tag und Termin in zwei Semestern: der Fall für den Dialog „Doppelte Versuche“). */
    private void doppelterVersuch(Long modulId, int semester, LocalDate tag) {
        Modul modul = modulRepository.findById(modulId).orElseThrow();
        for (Versuch v : modul.getVersuche()) {
            if (v.getSemester() != null && v.getSemester() == semester) {
                v.setPruefungsdatum(tag);
            }
        }
    }

    // ---------------------------------------------------------------- Kalender

    private void termine(KalenderArt art, String titel, Long modul, DayOfWeek tag, LocalTime von, LocalTime bis, LocalDate ab, LocalDate bisDatum, String ort) {
        kalender.eintragAnlegen(pid, new KalenderEingabe(art, titel, modul, null, ort, Set.of(tag), von, bis, ab, bisDatum, null, null, null, null, null, null), true);
    }

    private void einmalig(KalenderArt art, String titel, Long modul, LocalDate tag, LocalTime von, LocalTime bis, String ort) {
        kalender.eintragAnlegen(pid, new KalenderEingabe(art, titel, modul, null, ort, Set.of(tag.getDayOfWeek()), von, bis, tag, tag, null, null, null, null, null, null), true);
    }

    private void aufgabe(KalenderArt art, String titel, Long modul, LocalDate verfuegbar, LocalDate faellig) {
        kalender.eintragAnlegen(pid, new KalenderEingabe(art, titel, modul, null, null, null, null, null, null, null, null, LocalTime.of(10, 0), null, null, faellig,
                LocalTime.of(18, 0), verfuegbar), false);
    }

    private void frist(KalenderArt art, String titel, Long modul, LocalDate faellig) {
        kalender.eintragAnlegen(pid, new KalenderEingabe(art, titel, modul, null, null, null, null, null, null, null, null, null, null, null, faellig,
                LocalTime.of(12, 0), null), false);
    }

    /** Ein Eintrag wie aus dem Kalender-Import (ICS): Quelle gesetzt, ohne UID, "Anwesenheitspflicht" aus. */
    private void importiert(KalenderArt art, String titel, Long modul, LocalDate tag, LocalTime von, LocalTime bis, IcsVorschau.Quelle quelle) {
        KalenderEingabe eingabe = art == KalenderArt.MOODLE_FRIST
                ? new KalenderEingabe(art, titel, modul, null, null, null, null, null, null, null, null, null, null, null, tag, von)
                : new KalenderEingabe(art, titel, modul, null, "Raum 7", Set.of(tag.getDayOfWeek()), von, bis, tag, tag, null, null, null, null, null, null);
        kalender.importAnlegen(pid, eingabe, quelle.name(), null, tag, false);
    }

    private void abhaken(String titel) {
        kalender.termineImZeitraum(pid, heute.minusDays(120), heute.plusDays(120)).stream().filter(t -> titel.equals(t.titel())).findFirst()
                .ifPresent(t -> kalender.erledigtSetzen(t.eintragId(), t.ursprungStart(), true));
    }

    private void kalenderAnlegen(Long a, Long b, Long c, Long d) {
        LocalDate montag = heute.minusDays(heute.getDayOfWeek().getValue() - 1L);
        // Serien und Einzeltermine (Vorlesung, Übung, Sonstiger Termin)
        termine(KalenderArt.VORLESUNG, "Beispielvorlesung Systeme", a, DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(12, 0), montag.minusWeeks(4), montag.plusWeeks(10),
                "Hörsaal A");
        termine(KalenderArt.UEBUNG, "Beispielübung Systeme", a, DayOfWeek.TUESDAY, LocalTime.of(14, 0), LocalTime.of(16, 0), montag.minusWeeks(4), montag.plusWeeks(10),
                "Raum Ü1");
        termine(KalenderArt.VORLESUNG, "Beispielvorlesung Datenbanken", b, DayOfWeek.THURSDAY, LocalTime.of(8, 30), LocalTime.of(10, 0), montag.minusWeeks(4),
                montag.plusWeeks(10), "Hörsaal B");
        einmalig(KalenderArt.SONSTIGES_TERMIN, "Beispielsprechstunde", null, heute, LocalTime.of(15, 0), LocalTime.of(16, 0), "Büro 12");
        einmalig(KalenderArt.SONSTIGES_TERMIN, "Beispieltreffen Lerngruppe", null, heute.plusDays(3), LocalTime.of(17, 0), LocalTime.of(18, 30), "Bibliothek");
        einmalig(KalenderArt.SPORT, "Beispieltraining", null, heute.plusDays(1), LocalTime.of(18, 0), LocalTime.of(19, 0), "Sporthalle"); // Block H
        // Aufgaben mit Frist: abgehakt, überfällig, heute, anstehend
        aufgabe(KalenderArt.ONLINE_TEST, "Beispieltest Eins", a, heute.minusDays(20), heute.minusDays(12));
        aufgabe(KalenderArt.ONLINE_TEST, "Beispieltest Zwei", b, heute.minusDays(6), heute.minusDays(1));
        aufgabe(KalenderArt.ONLINE_TEST, "Beispieltest Drei", b, heute.minusDays(1), heute.plusDays(6));
        aufgabe(KalenderArt.UEBUNGSBLATT, "Beispielblatt Heute", c, heute.minusDays(6), heute);
        frist(KalenderArt.HAUSARBEIT, "Beispielhausarbeit", d, heute.plusDays(30));
        frist(KalenderArt.PRAESENTATION, "Beispielpräsentation", d, heute.plusDays(14));
        frist(KalenderArt.SONSTIGE_FRIST, "Beispielanmeldung", null, heute.plusDays(5));
        abhaken("Beispieltest Eins");
        // Lerneinheiten: heute, überfällig, abgehakt
        importiert(KalenderArt.LEHRVERANSTALTUNG, "Beispielimport Vorlesung", a, heute.plusDays(2), LocalTime.of(9, 0), LocalTime.of(10, 30), IcsVorschau.Quelle.STINE);
        importiert(KalenderArt.MOODLE_FRIST, "Beispielimport Abgabe", b, heute.plusDays(4), LocalTime.of(23, 59), null, IcsVorschau.Quelle.MOODLE);
        einmalig(KalenderArt.LERNEINHEIT, "Beispielwiederholung Heute", a, heute, LocalTime.of(19, 0), LocalTime.of(20, 30), null);
        einmalig(KalenderArt.LERNEINHEIT, "Beispielwiederholung Gestern", b, heute.minusDays(1), LocalTime.of(19, 0), LocalTime.of(20, 30), null);
        einmalig(KalenderArt.LERNEINHEIT, "Beispielwiederholung Vorgestern", a, heute.minusDays(2), LocalTime.of(19, 0), LocalTime.of(20, 30), null);
        einmalig(KalenderArt.LERNEINHEIT, "Beispielwiederholung Erledigt", b, heute.minusDays(4), LocalTime.of(19, 0), LocalTime.of(20, 30), null);
        abhaken("Beispielwiederholung Erledigt");
    }

    // ---------------------------------------------------------------- Materialpläne

    private void materialplaene(Long a, Long b, LocalDate pruefungA) {
        LocalDate montag = heute.minusDays(heute.getDayOfWeek().getValue() - 1L);
        LocalDate erstes = montag.minusWeeks(3);
        // Modul A (Stoff An): Folien, Skript, Blätter, Sonstiges; einige Stücke abgehakt, einige überfällig, einige offen
        material.speichern(pid, a, new Materialtermine.Eingabe(erstes, pruefungA.minusDays(3), 1, 7,
                List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 4, DayOfWeek.MONDAY, LocalTime.of(8, 0)),
                        Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 2, DayOfWeek.MONDAY, LocalTime.of(8, 0)),
                        Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 6, DayOfWeek.WEDNESDAY, LocalTime.of(10, 0)),
                        Materialtermine.Zeile.sonstiges("Beispielpraktikum", 2, DayOfWeek.FRIDAY, LocalTime.of(10, 0))), List.of()));
        abhaken("Folien 1");
        abhaken("Skript 1");
        abhaken("Blatt 1");
        // Modul B (Stoff Aus): nur Folien
        material.speichern(pid, b, new Materialtermine.Eingabe(erstes, heute.plusDays(60), 1, 7,
                List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 5, DayOfWeek.THURSDAY, LocalTime.of(8, 0)),
                        Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 0, DayOfWeek.THURSDAY, LocalTime.of(8, 0)),
                        Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 0, DayOfWeek.THURSDAY, LocalTime.of(8, 0))), List.of()));
    }

    // ---------------------------------------------------------------- Arbeit

    /**
     * Runde 9: zwei Konten mit erfundenen IBAN-Teilen, je Monat Gehalt, Miete, eine Umbuchung vom Girokonto aufs gemeinsame Konto (beide Seiten
     * „Umbuchung“, grau mit ⇄) und eine Sparplan-Rate (Sparen).
     * Runde 15: die letzten drei vollen Monate und der laufende bis heute, wie bei einer Werkstudentin: das Gehalt am Monatsanfang ist dem
     * Job-Profil „Beispielhilfskraft“ zugeordnet (der Abgleich setzt den Vormonat jeweils auf Erhalten), dazu Lebensmittel, Deutschlandticket,
     * zwei Abos (eines gekündigt, mit „Läuft bis“), eine Umbuchung aufs Sparkonto und Budgets für drei Kategorien (Mobilität ist jeden Monat
     * überschritten: das Ticket kostet mehr als geplant). Die Finanzseite öffnet beim laufenden Monat. Alles erfunden.
     */
    private void finanzen() {
        LebenService leben = this.leben.getObject();
        merker.save(new de.studienplaner.model.FinanzMerker(pid, de.studienplaner.model.FinanzMerker.KONTO_IBAN, GIROKONTO, "DE000001"));
        merker.save(new de.studienplaner.model.FinanzMerker(pid, de.studienplaner.model.FinanzMerker.KONTO_IBAN, GEMEINSAM, "DE000002"));
        merker.save(new de.studienplaner.model.FinanzMerker(pid, de.studienplaner.model.FinanzMerker.KONTO_IBAN, SPARKONTO, "DE000003"));
        Long werkstudent = jobNummer("Beispielhilfskraft");
        java.time.YearMonth vormonat = java.time.YearMonth.from(heute).minusMonths(1);
        for (int m = 0; m <= 3; m++) {
            java.time.YearMonth monat = java.time.YearMonth.from(heute).minusMonths(m);
            leben.jobZuordnen(pid, buchung(GIROKONTO, monat.atDay(1), "1200.00", true, LohnAbgleich.KATEGORIE, GEHALT_TEXT).getId(), werkstudent);
            bisHeute(GIROKONTO, monat.atDay(2), "300.00", false, FinanzKategorien.UMBUCHUNG, "Max Muster Haushaltskasse");
            bisHeute(GIROKONTO, monat.atDay(2), "58.00", false, "Mobilität", "Beispielverkehr Deutschlandticket");
            bisHeute(GEMEINSAM, monat.atDay(3), "300.00", true, FinanzKategorien.UMBUCHUNG, "Max Muster Haushaltskasse");
            bisHeute(GEMEINSAM, monat.atDay(4), "520.00", false, "Miete", "Miete Beispielhaus");
            bisHeute(GIROKONTO, monat.atDay(5), "50.00", false, FinanzKategorien.SPAREN, "Sparplan Beispielbroker");
            bisHeute(GIROKONTO, monat.atDay(7), "48.75", false, "Essen", "Beispielsupermarkt");
            bisHeute(GIROKONTO, monat.atDay(12), "64.30", false, "Essen", "Beispielmarkt");
            bisHeute(GIROKONTO, monat.atDay(18), "23.85", false, "Essen", "Beispielbäckerei");
            bisHeute(GIROKONTO, monat.atDay(25), "41.60", false, "Essen", "Beispielsupermarkt");
        }
        buchung(GIROKONTO, vormonat.atDay(20), "150.00", false, FinanzKategorien.UMBUCHUNG, "Übertrag Beispiel Sparkonto");
        buchung(SPARKONTO, vormonat.atDay(20), "150.00", true, FinanzKategorien.UMBUCHUNG, "Übertrag Beispiel Sparkonto");
        java.time.YearMonth start = java.time.YearMonth.from(heute).minusMonths(3);
        Long stream = abo(start.atDay(15), "13.99", "Beispielstream Abo", null);
        // Runde 15 (12): das Abo ist ein Vertrag (12 Monate, 1 Monat Frist), kündbar in drei Wochen: ⚠ in der Liste „Verträge“
        leben.vertragSetzen(stream, heute.plusDays(21).minusMonths(11), 12, 1, 1);
        abo(start.atDay(16), "10.99", "Beispielmusik Abo", java.time.YearMonth.from(heute).plusMonths(1).atDay(1)); // gekündigt
        Long cloud = abo(start.atDay(17), "4.99", "Beispiel-Cloud Abo", null); // zweiter Vertrag: 24 Monate, Frist 3 Monate, noch lange gebunden
        leben.vertragSetzen(cloud, heute.minusMonths(6), 24, 3, 12);
        leben.budgetsSetzen(pid, java.util.Map.of("Essen", new BigDecimal("200.00"), "Mobilität", new BigDecimal("50.00"), ABOS,
                new BigDecimal("30.00")));
        leben.gehaltAbgleichen(pid);
    }

    /** Runde 15: Buchungen im laufenden Monat nur bis heute (nichts in der Zukunft). */
    private void bisHeute(String konto, LocalDate tag, String betrag, boolean einnahme, String kategorie, String text) {
        if (!tag.isAfter(heute)) {
            buchung(konto, tag, betrag, einnahme, kategorie, text);
        }
    }

    /** Runde 15: die Kategorie der Abos (eine eigene, keine Standard-Kategorie). */
    public static final String ABOS = "Abos";

    private Long abo(LocalDate ab, String betrag, String text, LocalDate laeuftBis) {
        de.studienplaner.model.FinanzEintrag f = buchung(GIROKONTO, ab, betrag, false, ABOS, text);
        f.setMonatlich(true);
        f.setMonatlichBis(laeuftBis);
        return finanzen.save(f).getId();
    }

    private Long jobNummer(String name) {
        return jobService.jobsListe(pid).stream().filter(j -> j.name().equals(name)).findFirst().orElseThrow().id();
    }

    /**
     * Runde 11: erfundene Trainingsdaten, damit die Diagramme (Laufen, Kraft, Gewicht) im Beispielprofil etwas zeigen: acht Wochen je ein Lauf,
     * zwei Kraftübungen mit langsam steigendem Gewicht und ein sinkendes Körpergewicht.
     */
    private void training() {
        LebenService leben = this.leben.getObject();
        for (int w = 8; w >= 1; w--) {
            LocalDate tag = heute.minusWeeks(w);
            int fortschritt = 8 - w;
            leben.laufSpeichern(pid, null, tag.minusDays(2), 5.0 + fortschritt * 0.25, 1800 + fortschritt * 45);
            leben.satzSpeichern(pid, tag, "Beispiel-Kniebeuge", 60 + fortschritt * 2.5, 8, 3, 45);
            leben.satzSpeichern(pid, tag, "Beispiel-Bankdrücken", 45 + fortschritt * 1.25, 8, 3, 45);
            leben.gewichtSpeichern(pid, null, tag, 78.0 - fortschritt * 0.3);
        }
        // Runde 12 (R11-6): die letzte Woche täglich, damit der Standard-Zeitraum „Woche“ einen Verlauf zeigt (75,8 bis 75,2 kg)
        for (int d = 6; d >= 0; d--) {
            leben.gewichtSpeichern(pid, null, heute.minusDays(d), 75.2 + d * 0.1);
        }
    }

    /** Runde 9 (6e): ein gezeichnetes Profilbild (kein Foto) und erfundene Stammdaten, passend zu allen Bereichen (alle an). */
    private void profilUndStammdaten() {
        Studiengang p = studiengangService.alleProfile().stream().filter(x -> x.getId().equals(pid)).findFirst().orElseThrow();
        studiengangService.profilSetzen(pid, p.getNutzerName(), p.getAvatarFarbe(), ProfilBild.beispiel());
        Stammdaten s = new Stammdaten(heute.minusYears(23).withDayOfYear(100), Stammdaten.Familienstand.LEDIG, 0, Stammdaten.Bundesland.HAMBURG,
                false, 1, Stammdaten.Krankenversicherung.STUDENTISCH, "Beispielkasse", null, null, true, Stammdaten.Studium.VOLLZEIT,
                Stammdaten.Studienart.ERST, Stammdaten.Beschaeftigung.WERKSTUDENT, null, "Beispielstadt", 6.0, 9.0, Stammdaten.Verkehrsmittel.OEPNV,
                3, 2, 0, 330.0, false, null, false);
        s.alsTexte().forEach((feld, wert) -> einstellung.datenSetzen(pid, Stammdaten.PRAEFIX + feld, wert));
        // Wishlist (Runde 10): zwei erfundene Artikel, ohne Link (kein Netz), der Verlauf wie aus dem täglichen Abruf
        wunsch("Beispiel-Kopfhörer", "249.00", null, null, new int[] {289, 279, 279, 269, 259, 249});
        wunsch("Beispiel-Rucksack", "89.00", null, null, new int[] {89});
    }

    private void wunsch(String name, String preis, String wunschpreis, LocalDate kaufdatum, int[] verlauf) {
        de.studienplaner.model.Wunsch w = new de.studienplaner.model.Wunsch(pid);
        w.setName(name);
        w.setPreis(new java.math.BigDecimal(preis));
        w.setWunschpreis(wunschpreis == null ? null : new java.math.BigDecimal(wunschpreis));
        w.setKaufdatum(kaufdatum);
        w.setReihenfolge(wuensche.findByStudiengangId(pid).size());
        Long id = wuensche.save(w).getId();
        for (int i = 0; i < verlauf.length; i++) {
            wunschPreise.save(new de.studienplaner.model.WunschPreis(pid, id, heute.minusDays(14L * (verlauf.length - 1 - i)),
                    java.math.BigDecimal.valueOf(verlauf[i]), de.studienplaner.model.WunschPreis.ABRUF));
        }
        w.setAbrufTag(heute);
        w.setAbrufZeit(heute.atTime(8, 0));
        w.setAbrufStatus("OK");
        wuensche.save(w);
    }

    /** Runde 13c: Text der Café-Einnahme (erfunden); der Absender „Café Beispiel“ ist der, den die App für das Job-Profil lernt. */
    public static final String CAFE_LOHN_TEXT = "Café Beispiel Lohnabrechnung";

    /**
     * Runde 13c: Den Lohn-Abgleich ausprobieren. Die letzten drei Café-Einsätze des vorletzten Monats sind gearbeitet, aber noch nicht bezahlt (die
     * zwei älteren Abgeschickt, der jüngste Fertig); am 10. des Vormonats kam eine Einnahme „Job“ vom Café über genau zwei davon (2 × 54 € =
     * 108 €), noch ohne Job-Profil. Wer ihr das Job-Profil „Beispielcafé“ gibt, bekommt die zwei Abgeschickten vorgeschlagen. Die Finanzseite öffnet
     * beim laufenden Monat; der Eingang steht einen Monat davor (‹).
     * Runde 15: Der Lohn für die Einsätze drei Monate zurück kam am 10. des Monats danach, ist „Beispielcafé“ zugeordnet und abgeglichen (die
     * Einsätze sind Erhalten).
     */
    private void lohnAbgleich() {
        Long cafe = jobNummer("Beispielcafé");
        java.time.YearMonth vormonat = java.time.YearMonth.from(heute).minusMonths(1);
        LocalDate bezahlt = vormonat.minusMonths(1).atDay(10);
        BigDecimal frueher = BigDecimal.ZERO;
        for (JobService.TerminZeile z : jobService.termineImMonat(pid, vormonat.minusMonths(2), JobFilter.job(cafe))) {
            if (!z.monatsZeile()) {
                jobService.statusMitDatenSetzen(z.eintragId(), z.ursprung(), de.studienplaner.model.ArbeitStatus.ERHALTEN,
                        new StatusDaten(z.datum(), z.datum().plusDays(1), bezahlt));
                frueher = frueher.add(z.verdienst());
            }
        }
        de.studienplaner.model.FinanzEintrag abgeglichen = buchung(GIROKONTO, bezahlt, frueher.toPlainString(), true, LohnAbgleich.KATEGORIE,
                CAFE_LOHN_TEXT);
        abgeglichen.setJobId(cafe);
        abgeglichen.setLohnAbgeglichen(true);
        finanzen.save(abgeglichen);
        LocalDate eingang = vormonat.atDay(10);
        List<JobService.TerminZeile> einsaetze = jobService.termineImMonat(pid, vormonat.minusMonths(1), JobFilter.job(cafe)).stream()
                .filter(z -> !z.monatsZeile()).sorted(java.util.Comparator.comparing(JobService.TerminZeile::datum)).toList();
        List<JobService.TerminZeile> letzte = einsaetze.subList(Math.max(0, einsaetze.size() - 3), einsaetze.size());
        BigDecimal summe = BigDecimal.ZERO;
        for (int i = 0; i < letzte.size(); i++) {
            JobService.TerminZeile z = letzte.get(i);
            boolean abgeschickt = i < 2;
            jobService.statusMitDatenSetzen(z.eintragId(), z.ursprung(), abgeschickt ? de.studienplaner.model.ArbeitStatus.ABGESCHICKT
                    : de.studienplaner.model.ArbeitStatus.FERTIG, new StatusDaten(z.datum(), abgeschickt ? z.datum().plusDays(1) : null, null));
            if (abgeschickt) {
                summe = summe.add(z.verdienst());
            }
        }
        buchung(GIROKONTO, eingang, summe.toPlainString(), true, LohnAbgleich.KATEGORIE, CAFE_LOHN_TEXT);
    }

    private de.studienplaner.model.FinanzEintrag buchung(String konto, LocalDate tag, String betrag, boolean einnahme, String kategorie, String text) {
        de.studienplaner.model.FinanzEintrag f = new de.studienplaner.model.FinanzEintrag(pid);
        f.setDatum(tag);
        f.setBetrag(new java.math.BigDecimal(betrag));
        f.setEinnahme(einnahme);
        f.setRubrik(kategorie);
        f.setNotiz(text);
        f.setKonto(konto);
        return finanzen.save(f);
    }

    private void arbeit() {
        LocalDate seit = heute.minusDays(150);
        LocalDate bis = heute.plusDays(60);
        Long lohn = jobService.jobAnlegen(pid, new JobService.JobEingabe("Beispielcafé", "Café Beispiel", Verguetung.LOHN, new BigDecimal("13.50"), null, seit, null,
                Set.of(), null, null, null, null)).id();
        jobService.terminAnlegen(pid, new JobService.TerminEingabe(lohn, null, seit.plusDays(2), LocalTime.of(17, 0), LocalTime.of(21, 0), "Café Beispiel", true,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), seit.plusDays(2), bis, null));
        Long gehalt = jobService.jobAnlegen(pid, new JobService.JobEingabe("Beispielhilfskraft", "Beispielinstitut", Verguetung.GEHALT, null, new BigDecimal("20"), seit,
                null, Set.of(), null, null, null, null, null, Gehaltsart.NACH_SOLL_STUNDEN, new BigDecimal("16"), null, null)).id();
        jobService.terminAnlegen(pid, new JobService.TerminEingabe(gehalt, null, seit.plusDays(3), LocalTime.of(9, 0), LocalTime.of(13, 0), "Institut", true,
                Set.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY), seit.plusDays(3), bis, null));
        jobService.buchungAnlegen(gehalt, new JobService.BuchungEingabe(heute.minusDays(40), BuchungsGrund.URLAUB, new BigDecimal("8"), "Beispielurlaub"));
        jobService.buchungAnlegen(gehalt, new JobService.BuchungEingabe(heute.minusDays(20), BuchungsGrund.KRANK, new BigDecimal("4"), "Beispielkrankheit"));
        jobService.buchungAnlegen(gehalt, new JobService.BuchungEingabe(heute.minusDays(60), BuchungsGrund.FEIERTAG, new BigDecimal("8"), "Beispielfeiertag"));
    }

    // ---------------------------------------------------------------- Lern-Plan

    private void planAnlegen(Long a, Long b) {
        LernplanEntwurf entwurf = lernplan.neuerEntwurf(pid);
        entwurf.setName("Beispiel-Lernplan");
        entwurf.setLernfrei(List.of(new LernfreieZeit.Zeitraum(heute.plusDays(10), heute.plusDays(13))));
        entwurf.setMaterialModul(a, true);  // Stoff einplanen: An
        entwurf.setMaterialModul(b, false); // Stoff einplanen: Aus
        LernplanPlan plan = lernplan.speichern(pid, entwurf, null);
        lernplan.aktivSetzen(plan.id());
    }
}
