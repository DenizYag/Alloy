package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Wertung;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Holt die Daten für die Seite Prognose. Gerechnet wird in {@link Notenrechnung}. */
@Service
public class PrognoseService {

    private final StudiengangRepository studiengangRepository;
    // P2: "Heute" aus der Clock (Tests setzen eine feste); ohne Bean gilt die Systemuhr.
    private final java.time.Clock uhr;
    /** Runde 14 (B8): merkt die gewählte Zielnote (DATEN_ZIELNOTE); null in reinen Tests. */
    private final EinstellungService einstellungen;
    static final String ZIELNOTE = "ZIELNOTE";

    @org.springframework.beans.factory.annotation.Autowired
    public PrognoseService(StudiengangRepository studiengangRepository,
                           org.springframework.beans.factory.ObjectProvider<java.time.Clock> uhr, EinstellungService einstellungen) {
        this.studiengangRepository = studiengangRepository;
        this.uhr = uhr.getIfAvailable(java.time.Clock::systemDefaultZone);
        this.einstellungen = einstellungen;
    }

    /** Für reine Tests ohne Spring: Systemuhr. */
    PrognoseService(StudiengangRepository studiengangRepository) {
        this.studiengangRepository = studiengangRepository;
        this.uhr = java.time.Clock.systemDefaultZone();
        this.einstellungen = null;
    }

    /** Name des Profils (für den Kopf des Noten-PDFs). */
    @Transactional(readOnly = true)
    public String profilName(Long studiengangId) {
        return studiengangRepository.findById(studiengangId).map(Studiengang::getName).orElse("");
    }

    @Transactional(readOnly = true)
    public PrognoseDaten datenVon(Long studiengangId) {
        Studiengang studiengang = studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Das Profil wurde nicht gefunden.", "The profile was not found.")));
        return berechne(studiengang);
    }

    /** Ein Modul im Reiter "Wertungen": die eigene Wertung (null = wie der Bereich) und die, die gilt. */
    public record WertungsModul(Long id, String name, int cp, Wertung eigene, Wertung wirksam) {
    }

    /** Ein Modulbereich mit seinen Modulen; {@code bereichId} null = "Ohne Bereich" (dort gibt es keine Bereichs-Wertung). */
    public record WertungsGruppe(Long bereichId, String name, Wertung wertung, List<WertungsModul> module) {
        /** Was ein Modul mit "Wie der Bereich" bekommt: die Wertung des Bereichs, sonst normal. */
        public Wertung wirksamVomBereich() {
            return wertung == null ? Wertung.NORMAL : wertung;
        }
    }

    @Transactional(readOnly = true)
    public List<WertungsGruppe> wertungenVon(Long studiengangId) {
        return wertungen(studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Das Profil wurde nicht gefunden.", "The profile was not found."))));
    }

    /** Ohne Datenbank: die Bereiche (in ihrer Reihenfolge) mit ihren Modulen, zuletzt "Ohne Bereich" (nur wenn es solche Module gibt). */
    public List<WertungsGruppe> wertungen(Studiengang studiengang) {
        List<WertungsGruppe> gruppen = new ArrayList<>();
        for (de.studienplaner.model.Modulbereich bereich : BereichsReihenfolge.sortiert(studiengang.getModulbereiche())) {
            gruppen.add(new WertungsGruppe(bereich.getId(), bereich.getName(),
                    bereich.getWertung() == null ? Wertung.NORMAL : bereich.getWertung(),
                    wertungsModule(studiengang, bereich)));
        }
        List<WertungsModul> ohne = wertungsModule(studiengang, null);
        if (!ohne.isEmpty()) {
            gruppen.add(new WertungsGruppe(null, PrognoseText.OHNE_BEREICH, null, ohne));
        }
        return gruppen;
    }

    private static List<WertungsModul> wertungsModule(Studiengang studiengang, de.studienplaner.model.Modulbereich bereich) {
        return studiengang.getModule().stream()
                .filter(m -> m.getModulbereich() == bereich)
                .sorted(Comparator.comparing(Modul::getName, String.CASE_INSENSITIVE_ORDER))
                .map(m -> new WertungsModul(m.getId(), m.getName(), m.getCreditPoints(), m.getWertung(), m.getWirksameWertung()))
                .toList();
    }

    /** Die Gesamtnote der bestandenen, benoteten Module; leer ohne Note. */
    public Optional<BigDecimal> aktuelleGesamtnote(PrognoseDaten daten) {
        return Notenrechnung.gesamtnote(daten.bestanden());
    }

    /** Zielrechner: welcher Schnitt in den offenen Modulen für die Zielstufe nötig ist. */
    public Notenrechnung.Ziel ziel(PrognoseDaten daten, BigDecimal zielStufe) {
        return Notenrechnung.ziel(daten.bestanden(), daten.offeneEintraege(), zielStufe);
    }

    // ---------- Runde 14 (B8): gemerkte Zielnote und Notenbedarf je Modul

    /** Die in der Prognose gewählte Zielnote (eine Notenstufe); leer, wenn nie gewählt oder unlesbar. */
    @Transactional(readOnly = true)
    public Optional<BigDecimal> gemerkteZielnote(Long studiengangId) {
        return einstellungen.datenLesen(studiengangId, ZIELNOTE).flatMap(text -> {
            try {
                BigDecimal stufe = new BigDecimal(text);
                return Notenrechnung.stufen().stream().filter(st -> st.compareTo(stufe) == 0).findFirst();
            } catch (NumberFormatException kaputt) {
                return Optional.empty();
            }
        });
    }

    /**
     * Runde 15 (eine Regel für Prognose › Zielnote und den Notenbedarf je Modul): die zuletzt gewählte Zielnote, sonst die Wunschnote des Profils
     * (nur auf einer Notenstufe). Vorher galt die Wunschnote nur als Startwert der Prognose, der Notenbedarf blieb dann leer.
     */
    public Optional<BigDecimal> zielnote(Long studiengangId, PrognoseDaten daten) {
        return gemerkteZielnote(studiengangId).or(() -> Optional.ofNullable(daten.wunschNote()));
    }

    /** Merkt die Zielnote, die der Nutzer in der Prognose wählt (null = vergessen). */
    @Transactional
    public void zielnoteMerken(Long studiengangId, BigDecimal stufe) {
        einstellungen.datenSetzen(studiengangId, ZIELNOTE, stufe == null ? null : stufe.toPlainString());
    }

    /**
     * Notenbedarf für ein offenes, benotetes Modul (Faktor größer 0) mit der gemerkten Zielnote: der Satz aus {@link PrognoseText#notenbedarf}; leer ohne
     * gewählte Zielnote, für bestandene und nicht zählende Module. Gerechnet nur im Zielrechner ({@link Notenrechnung#ziel}).
     */
    @Transactional(readOnly = true)
    public Optional<String> notenbedarf(Long studiengangId, Long modulId) {
        PrognoseDaten daten = datenVon(studiengangId);
        Optional<BigDecimal> ziel = zielnote(studiengangId, daten);
        if (ziel.isEmpty()) {
            return Optional.empty();
        }
        if (daten.offen().stream().noneMatch(m -> m.id().equals(modulId))) {
            return Optional.empty();
        }
        return Optional.ofNullable(PrognoseText.notenbedarf(ziel(daten, ziel.get()), ziel.get()));
    }

    /** Ergebnis des Was-wäre-wenn: die Gesamtnote heute und mit den Annahmen. */
    public record WasWaereWenn(Optional<BigDecimal> aktuell, Optional<BigDecimal> neu, int annahmen) {
    }

    /**
     * Was-wäre-wenn, nur im Speicher: Die Annahme-Note gilt für ein OFFENES Modul (Schlüssel = Modul-Id). Eine echte Note wird nie
     * ersetzt (bestandene Module stehen nicht in "offen"); Annahmen für unbekannte Module und leere Werte zählen nicht.
     *
     * @throws IllegalArgumentException wenn eine Annahme nicht zwischen 1,0 und 4,0 liegt
     */
    public WasWaereWenn wasWaereWenn(PrognoseDaten daten, Map<Long, BigDecimal> annahmen) {
        List<Notenrechnung.Eintrag> alle = new ArrayList<>(daten.bestanden());
        int gezaehlt = 0;
        for (PrognoseDaten.OffenesModul modul : daten.offen()) {
            BigDecimal note = annahmen.get(modul.id());
            if (note == null) {
                continue;
            }
            if (note.compareTo(new BigDecimal("1.0")) < 0 || note.compareTo(new BigDecimal("4.0")) > 0) {
                throw new IllegalArgumentException(Sprache.t("Eine Note liegt zwischen 1,0 und 4,0.", "A grade is between 1.0 and 4.0."));
            }
            alle.add(new Notenrechnung.Eintrag(note, modul.cp(), modul.faktor()));
            gezaehlt++;
        }
        return new WasWaereWenn(aktuelleGesamtnote(daten), Notenrechnung.gesamtnote(alle), gezaehlt);
    }

    // ---------- Modulfilter in "Was wäre wenn" (rein, ohne Datenbank) ----------

    /** Welche offenen Module die Tabelle zeigt. */
    public enum Filter { OFFEN, SEMESTER }

    /** Die Module, die der Filter zeigt: alle offenen oder die offenen Module des aktuellen Semesters aus dem Planer. */
    public static List<PrognoseDaten.OffenesModul> sichtbar(PrognoseDaten daten, Filter filter) {
        if (filter == Filter.OFFEN) {
            return daten.offen();
        }
        return daten.offen().stream().filter(m -> m.semester().contains(daten.aktuellesSemester())).toList();
    }

    /** "Aktuelles Semester" gibt es nur mit mindestens einem offenen Modul darin. */
    public static boolean semesterFilterMoeglich(PrognoseDaten daten) {
        return !sichtbar(daten, Filter.SEMESTER).isEmpty();
    }

    /** Der Filter, der wirklich gilt: Ohne Module im aktuellen Semester fällt die Anzeige auf "Offene Module" zurück. */
    public static Filter wirksam(PrognoseDaten daten, Filter gewaehlt) {
        return gewaehlt == Filter.SEMESTER && semesterFilterMoeglich(daten) ? Filter.SEMESTER : Filter.OFFEN;
    }

    /** Wie viele Annahmen zu Modulen gehören, die der Filter gerade ausblendet (sie zählen in der Rechnung trotzdem). */
    public static int davonImAnderenFilter(PrognoseDaten daten, Filter filter, Map<Long, BigDecimal> annahmen) {
        List<Long> sichtbareIds = sichtbar(daten, filter).stream().map(PrognoseDaten.OffenesModul::id).toList();
        return (int) daten.offen().stream()
                .filter(m -> annahmen.get(m.id()) != null && !sichtbareIds.contains(m.id())).count();
    }

    /** Ohne Datenbank, deshalb als Unit-Test prüfbar. */
    public PrognoseDaten berechne(Studiengang studiengang) {
        List<Notenrechnung.Eintrag> bestanden = new ArrayList<>();
        List<PrognoseDaten.OffenesModul> offen = new ArrayList<>();
        int lpNormal = 0;
        int lpVierfach = 0;
        int lpOhne = 0;
        int offenAngelegt = 0;
        int aktuell = Math.max(1, studiengang.getAktuellesSemester());

        for (Modul modul : studiengang.getModule()) {
            Wertung wertung = modul.getWirksameWertung();
            int cp = modul.getCreditPoints();
            switch (wertung) {
                case NORMAL -> lpNormal += cp;
                case VIERFACH -> lpVierfach += cp;
                case OHNE -> lpOhne += cp;
            }
            if (modul.getStatus() == ModulStatus.BESTANDEN) {
                bestanden.add(Notenrechnung.Eintrag.von(modul.getNote(), cp, wertung.getFaktor()));
                continue;
            }
            if (modul.isVersucheAufgebraucht()) {
                continue; // P2: endgültig nicht bestanden: zählt weder zum Rest noch als angelegt
            }
            offenAngelegt += cp;
            if (wertung.getFaktor() > 0) {
                offen.add(new PrognoseDaten.OffenesModul(modul.getId(), modul.getName(), cp, wertung.getFaktor(),
                        modul.getRegelsemester(), wertung,
                        modul.getVersuche().stream().map(v -> v.getSemester()).filter(java.util.Objects::nonNull).distinct().toList()));
            }
        }
        offen.sort(Comparator.comparing((PrognoseDaten.OffenesModul m) -> m.regelsemester() == null ? 99 : m.regelsemester())
                .thenComparing(PrognoseDaten.OffenesModul::name));

        List<String> hinweise = new ArrayList<>();
        // P2: offene LP aus der einen Rechnung (OffeneLp, erreichte LP wie in der Statistik); "noch nicht angelegt" ist der Teil davon,
        // den kein offenes Modul abdeckt (endgültig nicht bestandene decken nichts ab)
        Integer offeneLp = OffeneLp.profil(studiengang.getGesamtCp(), StatistikService.erreichteLp(studiengang));
        int fehlend = (offeneLp == null ? 0 : offeneLp) - offenAngelegt;
        if (studiengang.getErreichteCp() > 0) {
            hinweise.add(PrognoseText.startwert(studiengang.getErreichteCp()));
        }
        if (studiengang.getAbschluss() == Abschluss.MASTER) {
            hinweise.add(PrognoseText.MASTER_HINWEIS);
        }
        return new PrognoseDaten(bestanden, offen, lpNormal, lpVierfach, lpOhne, hinweise, Math.max(fehlend, 0),
                aktuell, SemesterName.name(aktuell, aktuell, java.time.LocalDate.now(uhr)),
                studiengang.getWunschNote() == null ? null : StudiengangService.stufeOderNull(studiengang.getWunschNote()), offeneLp);
    }
}
