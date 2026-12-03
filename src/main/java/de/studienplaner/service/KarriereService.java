package de.studienplaner.service;

import de.studienplaner.model.Bewerbung;
import de.studienplaner.model.BewerbungStatus;
import de.studienplaner.repository.BewerbungRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Runde 15 (Bereich Karriere): Bewerbungen anlegen, ändern, verschieben und löschen, die Statistik des Seitenkopfs und das Bewerbungsziel.
 * Die Regeln stehen in {@link KarriereRegeln}.
 */
@Service
@Transactional
public class KarriereService {

    public static final int FIRMA_MAX = 100;
    public static final int STELLE_MAX = 100;
    public static final int LINK_MAX = 300;
    public static final int NOTIZ_MAX = 500;
    static final String ZIEL = "BEWERBUNGSZIEL";

    private final BewerbungRepository bewerbungen;
    private final EinstellungService einstellungen;
    private final Clock uhr;

    public KarriereService(BewerbungRepository bewerbungen, EinstellungService einstellungen, ObjectProvider<Clock> uhr) {
        this.bewerbungen = bewerbungen;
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

    // ---------- Bewerbungsziel (einstellung DATEN_BEWERBUNGSZIEL, Form „5/WOCHE“)

    @Transactional(readOnly = true)
    public Optional<KarriereRegeln.Ziel> ziel(Long profilId) {
        return einstellungen.datenLesen(profilId, ZIEL).flatMap(KarriereService::zielLesen);
    }

    /** null löscht das Ziel. */
    public void zielSetzen(Long profilId, KarriereRegeln.Ziel ziel) {
        einstellungen.datenSetzen(profilId, ZIEL, ziel == null ? null : ziel.anzahl() + "/" + ziel.zeitraum());
    }

    /** Ziel und Zählung für heute; leer ohne Ziel. */
    @Transactional(readOnly = true)
    public Optional<KarriereRegeln.Fortschritt> fortschritt(Long profilId) {
        return ziel(profilId).map(z -> new KarriereRegeln.Fortschritt(z, KarriereRegeln.gezaehlt(bewerbungen(profilId), z.zeitraum(), heute())));
    }

    private static Optional<KarriereRegeln.Ziel> zielLesen(String wert) {
        try {
            String[] teile = wert.split("/");
            int anzahl = Integer.parseInt(teile[0]);
            return anzahl < 1 ? Optional.empty() : Optional.of(new KarriereRegeln.Ziel(anzahl, KarriereRegeln.Zeitraum.valueOf(teile[1])));
        } catch (RuntimeException kaputt) {
            return Optional.empty();
        }
    }
}
