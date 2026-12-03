package de.studienplaner.service;

import de.studienplaner.model.Bewerbung;
import de.studienplaner.model.BewerbungStatus;
import de.studienplaner.model.Job;
import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.repository.BewerbungRepository;
import de.studienplaner.repository.JobRepository;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Runde 15 (Bereich Karriere): Bewerbungen anlegen, ändern, verschieben und löschen, die Statistik des Seitenkopfs und der Lebenslauf als PDF.
 * Die Regeln stehen in {@link KarriereRegeln}; Kenntnisse und Sprachen unter {@code einstellung} DATEN_LEBENSLAUF_….
 */
@Service
@Transactional
public class KarriereService {

    public static final int FIRMA_MAX = 100;
    public static final int STELLE_MAX = 100;
    public static final int LINK_MAX = 300;
    public static final int NOTIZ_MAX = 500;
    /** Höchstlänge von Kenntnissen und Sprachen (Spalte einstellung.wert). */
    public static final int ABSCHNITT_MAX = EinstellungService.DATEN_MAX;
    static final String KENNTNISSE = "LEBENSLAUF_KENNTNISSE";
    static final String SPRACHEN = "LEBENSLAUF_SPRACHEN";

    private static final DateTimeFormatter MONAT = DateTimeFormatter.ofPattern("MM.yyyy");

    private final BewerbungRepository bewerbungen;
    private final StudiengangRepository profile;
    private final JobRepository jobs;
    private final StatistikService statistik;
    private final EinstellungService einstellungen;
    private final Clock uhr;

    public KarriereService(BewerbungRepository bewerbungen, StudiengangRepository profile, JobRepository jobs, StatistikService statistik,
                           EinstellungService einstellungen, ObjectProvider<Clock> uhr) {
        this.bewerbungen = bewerbungen;
        this.profile = profile;
        this.jobs = jobs;
        this.statistik = statistik;
        this.einstellungen = einstellungen;
        this.uhr = uhr.getIfAvailable(Clock::systemDefaultZone);
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.SUPPORTS)
    public LocalDate heute() {
        return LocalDate.now(uhr);
    }

    /** Auch der Kalender liest Bewerbungen so (abgeleitete Termine). */
    public static BewerbungZeile zeile(Bewerbung b) {
        return new BewerbungZeile(b.getId(), b.getFirma(), b.getStelle(), b.getStatus(), b.getStatusSeit(), b.getBeworbenAm(), b.getFrist(),
                b.getGespraechDatum(), b.getGespraechZeit(), b.getLink(), b.getNotiz());
    }

    // ---------- Bewerbungen

    /** Nach Status (Spalten), darin nach Frist, Gespräch und Firma. */
    @Transactional(readOnly = true)
    public List<BewerbungZeile> bewerbungen(Long profilId) {
        return bewerbungen.findByStudiengangId(profilId).stream().map(KarriereService::zeile)
                .sorted(Comparator.comparing(BewerbungZeile::status)
                        .thenComparing(BewerbungZeile::frist, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(BewerbungZeile::gespraechDatum, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(BewerbungZeile::firma, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    /**
     * Legt an ({@code e.id()} null) oder ändert. Ein neuer Status gilt ab heute; wer nicht mehr auf der Merkliste steht, hat sich (ohne eigenes
     * Datum) heute beworben. @throws IllegalArgumentException mit dem Satz für die Blase (Firma fehlt, zu lang, Uhrzeit ohne Datum)
     * @return die Nummer der Bewerbung
     */
    public Long speichern(Long profilId, BewerbungZeile e) {
        String firma = text(e.firma(), FIRMA_MAX);
        if (firma == null) {
            throw new IllegalArgumentException(KarriereText.FIRMA_FEHLT);
        }
        if (e.gespraechZeit() != null && e.gespraechDatum() == null) {
            throw new IllegalArgumentException(KarriereText.UHRZEIT_OHNE_DATUM);
        }
        Bewerbung b = e.id() == null ? new Bewerbung(profilId) : bewerbungen.findById(e.id()).orElseThrow();
        b.setFirma(firma);
        b.setStelle(text(e.stelle(), STELLE_MAX));
        b.setLink(text(e.link(), LINK_MAX));
        b.setNotiz(text(e.notiz(), NOTIZ_MAX));
        b.setFrist(e.frist());
        b.setGespraechDatum(e.gespraechDatum());
        b.setGespraechZeit(e.gespraechZeit());
        b.setBeworbenAm(e.beworbenAm());
        status(b, e.status() == null ? BewerbungStatus.MERKLISTE : e.status());
        return bewerbungen.save(b).getId();
    }

    /** Status per Dropdown oder „›“. */
    public void statusSetzen(Long id, BewerbungStatus status) {
        bewerbungen.findById(id).ifPresent(b -> status(b, status));
    }

    public void loeschen(Long id) {
        bewerbungen.deleteById(id);
    }

    private void status(Bewerbung b, BewerbungStatus neu) {
        if (b.getStatus() != neu) {
            b.setStatus(neu);
            b.setStatusSeit(heute());
        }
        if (neu != BewerbungStatus.MERKLISTE && b.getBeworbenAm() == null) {
            b.setBeworbenAm(heute());
        }
    }

    /** Getrimmt; leer = null. @throws IllegalArgumentException wenn zu lang */
    private static String text(String t, int max) {
        if (t == null || t.isBlank()) {
            return null;
        }
        String s = t.strip();
        if (s.length() > max) {
            throw new IllegalArgumentException(KarriereText.hoechstens(max));
        }
        return s;
    }

    @Transactional(readOnly = true)
    public KarriereRegeln.Stand stand(Long profilId) {
        return KarriereRegeln.stand(bewerbungen(profilId), heute());
    }

    /** Für den nächsten Schritt im Menü. */
    @Transactional(readOnly = true)
    public Optional<BewerbungZeile> dringendeFrist(Long profilId) {
        return KarriereRegeln.dringendeFrist(bewerbungen(profilId), heute());
    }

    // ---------- Lebenslauf

    @Transactional(readOnly = true)
    public String kenntnisse(Long profilId) {
        return einstellungen.datenLesen(profilId, KENNTNISSE).orElse("");
    }

    @Transactional(readOnly = true)
    public String sprachen(Long profilId) {
        return einstellungen.datenLesen(profilId, SPRACHEN).orElse("");
    }

    /** @throws IllegalArgumentException wenn ein Text zu lang ist */
    public void abschnitteSetzen(Long profilId, String kenntnisse, String sprachen) {
        String k = kenntnisse == null ? null : kenntnisse.strip();
        String s = sprachen == null ? null : sprachen.strip();
        if ((k != null && k.length() > ABSCHNITT_MAX) || (s != null && s.length() > ABSCHNITT_MAX)) {
            throw new IllegalArgumentException(KarriereText.hoechstens(ABSCHNITT_MAX));
        }
        einstellungen.datenSetzen(profilId, KENNTNISSE, k);
        einstellungen.datenSetzen(profilId, SPRACHEN, s);
    }

    /** Was ins PDF kommt (Profil, Ø Note aus der Statistik, bestandene Module, Job-Profile, eigene Abschnitte). */
    @Transactional(readOnly = true)
    public LebenslaufPdf.Inhalt lebenslauf(Long profilId) {
        Studiengang p = profile.findById(profilId).orElseThrow();
        BigDecimal schnitt = p.isStudiumAngelegt() ? statistik.berechne(p).notenschnitt() : null;
        List<LebenslaufPdf.Zeile> module = p.getModule().stream().filter(m -> m.getStatus() == ModulStatus.BESTANDEN)
                .sorted(Comparator.comparing(Modul::getName, String.CASE_INSENSITIVE_ORDER))
                .map(m -> new LebenslaufPdf.Zeile(m.getName(), m.getNote() == null ? KarriereText.OHNE_NOTE
                        : String.format(Locale.GERMANY, "%.1f", m.getNote()))).toList();
        List<LebenslaufPdf.Zeile> stationen = jobs.findByStudiengangId(profilId).stream()
                .sorted(Comparator.comparing(Job::getBeschaeftigtSeit, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(j -> new LebenslaufPdf.Zeile(j.getArbeitgeber() == null || j.getArbeitgeber().isBlank() ? j.getName()
                        : j.getName() + ", " + j.getArbeitgeber(), zeitraum(j.getBeschaeftigtSeit(), j.getBeschaeftigtBis()))).toList();
        String studium = p.getAbschluss() == null ? p.getName() : p.getName() + " (" + p.getAbschluss().getKuerzel() + ")";
        return new LebenslaufPdf.Inhalt(p.getNutzerName(), p.getHochschule(), studium, p.getAktuellesSemester(),
                schnitt == null ? null : PrognoseText.note(schnitt), module, stationen, kenntnisse(profilId), sprachen(profilId));
    }

    private static String zeitraum(LocalDate seit, LocalDate bis) {
        if (seit == null) {
            return "";
        }
        return MONAT.format(seit) + " – " + (bis == null ? KarriereText.HEUTE : MONAT.format(bis));
    }

    @Transactional(readOnly = true)
    public byte[] lebenslaufPdf(Long profilId) throws IOException {
        return LebenslaufPdf.erzeugen(lebenslauf(profilId));
    }
}
