package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Modul;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Kalendereinträge (feste Termine, wöchentliche Aufgaben, einmalige Fristen) und die Berechnung der
 * konkreten Termine in einem Zeitraum. Alle Regeln stehen hier, die UI zeigt nur an.
 */
@Service
@Transactional
public class KalenderService {

    /** Dauer einer Klausur im Kalender, wenn eine Uhrzeit eingetragen ist. */
    public static final int KLAUSUR_DAUER_MINUTEN = 120;

    private static final LocalDate FRUEHESTES_DATUM = LocalDate.of(2000, 1, 1);
    private static final LocalDate SPAETESTES_DATUM = LocalDate.of(2100, 12, 31);
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");

    private final KalendereintragRepository repository;
    private final StudiengangRepository studiengangRepository;
    private final ModulRepository modulRepository;
    // "Heute" kommt aus einer Clock (Tests setzen eine feste); nur für semesterOptionen.
    private final Clock uhr;

    public KalenderService(KalendereintragRepository repository, StudiengangRepository studiengangRepository,
                           ModulRepository modulRepository, ObjectProvider<Clock> uhr) {
        this.repository = repository;
        this.studiengangRepository = studiengangRepository;
        this.modulRepository = modulRepository;
        this.uhr = uhr.getIfAvailable(Clock::systemDefaultZone);
    }

    // ---------- Anlegen, Ändern, Löschen ----------

    /** Prüft die Eingabe und legt einen Eintrag an. */
    public EintragZeile eintragAnlegen(Long studiengangId, KalenderEingabe eingabe) {
        Studiengang studiengang = studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException("Das Profil wurde nicht gefunden."));
        pruefen(studiengangId, eingabe);
        Kalendereintrag eintrag = new Kalendereintrag(studiengang, eingabe.art(), eingabe.titel().strip());
        uebernehmen(eintrag, eingabe);
        return zeile(repository.save(eintrag));
    }

    /** Ändert einen Eintrag (auch die Art); Felder, die die neue Art nicht hat, werden null. */
    public EintragZeile eintragAendern(Long id, KalenderEingabe eingabe) {
        Kalendereintrag eintrag = laden(id);
        pruefen(eintrag.getStudiengang().getId(), eingabe);
        // Die Art darf wechseln, auch über Typen hinweg; uebernehmen() überschreibt alle Felder.
        eintrag.setArt(eingabe.art());
        eintrag.setTitel(eingabe.titel().strip());
        uebernehmen(eintrag, eingabe);
        return zeile(eintrag);
    }

    public void eintragLoeschen(Long id) {
        repository.delete(laden(id));
    }

    /** Alle Einträge eines Profils, sortiert nach Art, dann Titel. */
    @Transactional(readOnly = true)
    public List<EintragZeile> alleEintraege(Long studiengangId) {
        return repository.findByStudiengangId(studiengangId).stream()
                .sorted(Comparator.comparing((Kalendereintrag e) -> e.getTyp())
                        .thenComparing(Kalendereintrag::getArt)
                        .thenComparing(Kalendereintrag::getTitel, String.CASE_INSENSITIVE_ORDER))
                .map(this::zeile)
                .toList();
    }

    private Kalendereintrag laden(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Der Eintrag wurde nicht gefunden."));
    }

    // ---------- Prüfung ----------

    private void pruefen(Long studiengangId, KalenderEingabe e) {
        if (e.art() == null) {
            throw new IllegalArgumentException("Wähle eine Art.");
        }
        if (e.titel() == null || e.titel().isBlank()) {
            throw new IllegalArgumentException("Gib einen Titel ein.");
        }
        if (e.titel().strip().length() > Kalendereintrag.MAX_TITEL_LAENGE) {
            throw new IllegalArgumentException("Der Titel darf höchstens 80 Zeichen haben.");
        }
        if (e.kommentar() != null && e.kommentar().strip().length() > Kalendereintrag.MAX_KOMMENTAR_LAENGE) {
            throw new IllegalArgumentException("Der Kommentar darf höchstens 300 Zeichen haben.");
        }
        if (e.modulId() != null && !e.art().isModulErlaubt()) {
            throw new IllegalArgumentException("Dieser Eintrag kann keinem Modul zugeordnet werden.");
        }
        if (e.ort() != null && !e.ort().isBlank()) {
            if (!e.art().isOrtErlaubt()) {
                throw new IllegalArgumentException("Bei dieser Art gibt es keinen Ort.");
            }
            if (e.ort().strip().length() > Kalendereintrag.MAX_ORT_LAENGE) {
                throw new IllegalArgumentException("Der Ort darf höchstens 100 Zeichen haben.");
            }
        }
        // Mischfelder: Felder anderer Typen müssen leer sein.
        KalenderTyp typ = e.typ();
        boolean fremd = switch (typ) {
            case FESTER_TERMIN -> e.verfuegbarWochentag() != null || e.verfuegbarUhrzeit() != null
                    || e.fristWochentag() != null || e.fristUhrzeit() != null
                    || e.faelligDatum() != null || e.faelligUhrzeit() != null || e.verfuegbarDatum() != null;
            case WOECHENTLICHE_AUFGABE -> hatWochentage(e) || e.beginn() != null || e.ende() != null
                    || e.faelligDatum() != null || e.faelligUhrzeit() != null || e.verfuegbarDatum() != null;
            case EINMALIGE_FRIST -> hatWochentage(e) || e.beginn() != null || e.ende() != null
                    || e.startdatum() != null || e.enddatum() != null
                    || e.verfuegbarWochentag() != null
                    || e.fristWochentag() != null || e.fristUhrzeit() != null;
        };
        if (fremd) {
            throw new IllegalArgumentException("Die Angaben passen nicht zur Art '"
                    + e.art().getAnzeigename() + "'.");
        }
        switch (typ) {
            case FESTER_TERMIN -> pruefenFesterTermin(e);
            case WOECHENTLICHE_AUFGABE -> pruefenAufgabe(e);
            case EINMALIGE_FRIST -> pruefenFrist(e);
        }
        if (e.modulId() != null) {
            Modul modul = modulRepository.findById(e.modulId())
                    .orElseThrow(() -> new IllegalArgumentException("Das Modul wurde nicht gefunden."));
            if (!modul.getStudiengang().getId().equals(studiengangId)) {
                throw new IllegalArgumentException("Das Modul gehört nicht zu diesem Profil.");
            }
        }
    }

    private static boolean hatWochentage(KalenderEingabe e) {
        return e.wochentage() != null && !e.wochentage().isEmpty();
    }

    private void pruefenFesterTermin(KalenderEingabe e) {
        if (!hatWochentage(e)) {
            throw new IllegalArgumentException("Wähle mindestens einen Wochentag.");
        }
        if (e.beginn() == null || e.ende() == null) {
            throw new IllegalArgumentException("Gib Beginn und Ende an.");
        }
        if (!e.ende().isAfter(e.beginn())) {
            throw new IllegalArgumentException("Das Ende muss nach dem Beginn liegen.");
        }
        pruefenZeitraum(e);
    }

    private void pruefenAufgabe(KalenderEingabe e) {
        if (e.verfuegbarWochentag() == null || e.verfuegbarUhrzeit() == null) {
            throw new IllegalArgumentException("Gib Wochentag und Uhrzeit für 'Verfügbar ab' an.");
        }
        boolean fristTeil = e.fristWochentag() != null || e.fristUhrzeit() != null;
        if (e.art() == KalenderArt.FOLIEN && fristTeil) {
            throw new IllegalArgumentException("Folien haben keine Frist.");
        }
        if (fristTeil && (e.fristWochentag() == null || e.fristUhrzeit() == null)) {
            throw new IllegalArgumentException("Eine Frist braucht Wochentag und Uhrzeit.");
        }
        pruefenZeitraum(e);
    }

    private void pruefenZeitraum(KalenderEingabe e) {
        if (e.startdatum() == null) {
            throw new IllegalArgumentException("Gib ein Startdatum an.");
        }
        pruefenDatum(e.startdatum());
        if (e.enddatum() != null) {
            pruefenDatum(e.enddatum());
            if (e.enddatum().isBefore(e.startdatum())) {
                throw new IllegalArgumentException("Das Enddatum darf nicht vor dem Startdatum liegen.");
            }
        }
    }

    /**
     * Einmalige Aufgabe oder Frist: Frist (Datum und Uhrzeit) ist Pflicht; "Verfügbar ab" (Datum und Uhrzeit) ist
     * optional, darf aber nicht nach der Frist liegen. Eine Aufgabe kann beliebig viele Tage oder Wochen dauern.
     */
    private void pruefenFrist(KalenderEingabe e) {
        if (e.faelligDatum() == null || e.faelligUhrzeit() == null) {
            throw new IllegalArgumentException("Gib Datum und Uhrzeit für die Frist an.");
        }
        pruefenDatum(e.faelligDatum());
        if (e.verfuegbarDatum() == null) {
            if (e.verfuegbarUhrzeit() != null) {
                throw new IllegalArgumentException("Gib das Datum für 'Verfügbar ab' an.");
            }
            return;
        }
        if (e.verfuegbarUhrzeit() == null) {
            throw new IllegalArgumentException("Gib die Uhrzeit für 'Verfügbar ab' an.");
        }
        pruefenDatum(e.verfuegbarDatum());
        if (LocalDateTime.of(e.faelligDatum(), e.faelligUhrzeit())
                .isBefore(LocalDateTime.of(e.verfuegbarDatum(), e.verfuegbarUhrzeit()))) {
            throw new IllegalArgumentException("Die Frist darf nicht vor 'Verfügbar ab' liegen.");
        }
    }

    private static void pruefenDatum(LocalDate datum) {
        if (datum.isBefore(FRUEHESTES_DATUM) || datum.isAfter(SPAETESTES_DATUM)) {
            throw new IllegalArgumentException("Das Datum ist ungültig.");
        }
    }

    /** Schreibt die (geprüften) Felder in den Eintrag; nicht benötigte Felder bleiben null. */
    private void uebernehmen(Kalendereintrag eintrag, KalenderEingabe e) {
        eintrag.setModul(e.modulId() == null ? null : modulRepository.getReferenceById(e.modulId()));
        eintrag.setKommentar(e.kommentar() == null || e.kommentar().isBlank() ? null : e.kommentar().strip());
        eintrag.setOrt(e.ort() == null || e.ort().isBlank() ? null : e.ort().strip());
        eintrag.setWochentage(e.wochentage());
        eintrag.setBeginn(e.beginn());
        eintrag.setEnde(e.ende());
        eintrag.setStartdatum(e.startdatum());
        eintrag.setEnddatum(e.enddatum());
        eintrag.setVerfuegbarWochentag(e.verfuegbarWochentag());
        eintrag.setVerfuegbarUhrzeit(e.verfuegbarUhrzeit());
        eintrag.setFristWochentag(e.fristWochentag());
        eintrag.setFristUhrzeit(e.fristUhrzeit());
        eintrag.setFaelligDatum(e.faelligDatum());
        eintrag.setFaelligUhrzeit(e.faelligUhrzeit());
        eintrag.setVerfuegbarDatum(e.verfuegbarDatum());
    }

    // ---------- Termine im Zeitraum ----------

    /** Eine Klausur (frisch aus dem Versuch gelesen) für das Infofeld im Kalender; leer, wenn es sie nicht gibt. */
    @Transactional(readOnly = true)
    public java.util.Optional<KalenderTermin> klausurTermin(Long studiengangId, Long versuchId) {
        List<KalenderTermin> alle = new ArrayList<>();
        klausurTermine(studiengangId, FRUEHESTES_DATUM, SPAETESTES_DATUM, alle);
        return alle.stream().filter(t -> versuchId.equals(t.klausur().versuchId())).findFirst();
    }

    /**
     * Die Termine eines Tages für die Tagesliste: Fristen und Klausuren mit Dringlichkeit HEUTE oder MORGEN stehen
     * zuerst, dann nach Beginn.
     */
    @Transactional(readOnly = true)
    public List<KalenderTermin> termineAmTagSortiert(Long studiengangId, LocalDate tag) {
        LocalDateTime jetzt = jetzt();
        List<KalenderTermin> liste = new ArrayList<>(termineAmTag(studiengangId, tag));
        liste.sort(Comparator.comparingInt((KalenderTermin t) -> {
            FristDringlichkeit.Frist f = FristDringlichkeit.von(t, jetzt);
            return f != null && f.dringend() ? 0 : 1;
        }).thenComparing(KalenderTermin::start));
        return liste;
    }

    /** Jetzt (Datum und Uhrzeit) laut Clock, für "Anstehend". */
    public LocalDateTime jetzt() {
        return LocalDateTime.now(uhr);
    }

    /** "Mein Tag": alle Einträge eines Tages (feste Termine, Aufgaben und Fristen, Klausuren), ganztägige zuerst. */
    @Transactional(readOnly = true)
    public List<TagesZeilen.TagesZeile> tagesZeilen(Long studiengangId, LocalDate tag) {
        return TagesZeilen.fuerTag(termineImZeitraum(studiengangId, tag, tag), tag, jetzt());
    }

    /**
     * "Anstehend": die kommenden Einträge ab {@code ab} (heute ab der Uhrzeit, ganztägige von heute zählen mit),
     * höchstens {@code tage} Tage voraus und {@code limit} Einträge, nach Datum und Uhrzeit sortiert.
     */
    @Transactional(readOnly = true)
    public List<TagesZeilen.TagesZeile> anstehend(Long studiengangId, LocalDateTime ab, int tage, int limit) {
        LocalDate von = ab.toLocalDate();
        return TagesZeilen.anstehend(termineImZeitraum(studiengangId, von, von.plusDays(tage)), ab, tage, limit);
    }

    /** Das heutige Datum laut Clock (Startmonat und markierter Tag im Kalender). */
    public LocalDate heute() {
        return LocalDate.now(uhr);
    }

    /** Alle Termine, die den Tag berühren (auch mehrtägige). */
    @Transactional(readOnly = true)
    public List<KalenderTermin> termineAmTag(Long studiengangId, LocalDate tag) {
        return termineImZeitraum(studiengangId, tag, tag);
    }

    /**
     * Berechnet alle konkreten Termine, die den Zeitraum von..bisEinschliesslich berühren
     * (Datumsvergleich inklusive), sortiert nach Beginn, dann Titel.
     */
    @Transactional(readOnly = true)
    public List<KalenderTermin> termineImZeitraum(Long studiengangId, LocalDate von, LocalDate bisEinschliesslich) {
        List<KalenderTermin> termine = new ArrayList<>();
        for (Kalendereintrag eintrag : repository.findByStudiengangId(studiengangId)) {
            switch (eintrag.getTyp()) {
                case FESTER_TERMIN -> festeTermine(eintrag, von, bisEinschliesslich, termine);
                case WOECHENTLICHE_AUFGABE -> aufgabenTermine(eintrag, von, bisEinschliesslich, termine);
                case EINMALIGE_FRIST -> fristTermin(eintrag, von, bisEinschliesslich, termine);
            }
        }
        klausurTermine(studiengangId, von, bisEinschliesslich, termine);
        termine.sort(Comparator.comparing(KalenderTermin::start)
                .thenComparing(KalenderTermin::titel, String.CASE_INSENSITIVE_ORDER));
        return termine;
    }

    /**
     * Klausuren werden bei jedem Aufruf aus den Versuchen gelesen (keine Kopie): jeder Versuch mit Datum, egal
     * mit welchem Ergebnis. Mit Uhrzeit ein fester Termin von 120 Minuten, ohne Uhrzeit ganztägig.
     */
    private void klausurTermine(Long studiengangId, LocalDate von, LocalDate bis, List<KalenderTermin> ergebnis) {
        for (Modul modul : modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId)) {
            List<Versuch> reihenfolge = modul.getVersuche().stream().sorted(ModulService.VERSUCH_REIHENFOLGE).toList();
            for (int i = 0; i < reihenfolge.size(); i++) {
                Versuch v = reihenfolge.get(i);
                LocalDate datum = v.getPruefungsdatum();
                if (datum == null || datum.isBefore(von) || datum.isAfter(bis)) {
                    continue;
                }
                boolean ganztaegig = v.getPruefungsuhrzeit() == null;
                LocalDateTime start = ganztaegig ? datum.atStartOfDay() : LocalDateTime.of(datum, v.getPruefungsuhrzeit());
                LocalDateTime ende = ganztaegig ? start : start.plusMinutes(KLAUSUR_DAUER_MINUTEN);
                // ✓ bestanden, ✗ nicht bestanden, ⚠ geplant ohne Uhrzeit (ganztägig, aber Klausuren dauern nicht den ganzen Tag).
                String symbol = v.getErgebnis() == Versuchsergebnis.BESTANDEN ? "✓ "
                        : v.getErgebnis() == Versuchsergebnis.NICHT_BESTANDEN ? "✗ "
                        : ganztaegig ? "⚠ " : "";
                KalenderTermin.KlausurInfo info = new KalenderTermin.KlausurInfo(v.getId(), v.getTermin() + ". Termin",
                        i + 1, modul.getMaxVersuche(), v.getErgebnis(), ganztaegig);
                String zeit = ganztaegig ? "ganztägig" : UHRZEIT.format(start) + "–" + UHRZEIT.format(ende);
                ergebnis.add(new KalenderTermin(-v.getId(), symbol + modul.getName(), KalenderArt.KLAUSUR,
                        KalenderArt.KLAUSUR.getAnzeigename(), ganztaegig ? KalenderTyp.EINMALIGE_FRIST
                        : KalenderTyp.FESTER_TERMIN, modul.getName(), v.getPruefungsort(), start, ende, false,
                        -v.getId(), zeit, info));
            }
        }
    }

    private void festeTermine(Kalendereintrag e, LocalDate von, LocalDate bis, List<KalenderTermin> ergebnis) {
        LocalDate erster = von.isAfter(e.getStartdatum()) ? von : e.getStartdatum();
        LocalDate letzter = e.getEnddatum() != null && e.getEnddatum().isBefore(bis) ? e.getEnddatum() : bis;
        for (LocalDate tag = erster; !tag.isAfter(letzter); tag = tag.plusDays(1)) {
            if (e.getWochentage().contains(tag.getDayOfWeek())) {
                String zeit = UHRZEIT.format(e.getBeginn()) + "–" + UHRZEIT.format(e.getEnde());
                ergebnis.add(termin(e, LocalDateTime.of(tag, e.getBeginn()), LocalDateTime.of(tag, e.getEnde()),
                        false, zeit));
            }
        }
    }

    private void aufgabenTermine(Kalendereintrag e, LocalDate von, LocalDate bis, List<KalenderTermin> ergebnis) {
        boolean mitFrist = e.getFristWochentag() != null;
        // Ein Termin dauert höchstens 7 Tage; Wochen ab 8 Tage vor "von" können also noch hineinragen.
        LocalDate montag = von.minusDays(8).with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        for (; !montag.isAfter(bis); montag = montag.plusWeeks(1)) {
            LocalDate verfuegbar = montag.plusDays(e.getVerfuegbarWochentag().getValue() - 1L);
            if (verfuegbar.isBefore(e.getStartdatum())
                    || e.getEnddatum() != null && verfuegbar.isAfter(e.getEnddatum())) {
                continue;
            }
            LocalDateTime start = LocalDateTime.of(verfuegbar, e.getVerfuegbarUhrzeit());
            LocalDateTime ende = null;
            if (mitFrist) {
                long tage = Math.floorMod(e.getFristWochentag().getValue() - e.getVerfuegbarWochentag().getValue(), 7);
                LocalDateTime frist = LocalDateTime.of(verfuegbar.plusDays(tage), e.getFristUhrzeit());
                // Gleicher Wochentag, aber nicht später: erst die Folgewoche.
                ende = frist.isAfter(start) ? frist : frist.plusWeeks(1);
            }
            LocalDate letzterTag = (ende == null ? start : ende).toLocalDate();
            if (start.toLocalDate().isAfter(bis) || letzterTag.isBefore(von)) {
                continue;
            }
            String zeit = mitFrist ? "ab " + UHRZEIT.format(start) + ", Frist " + kurz(e.getFristWochentag())
                    + " " + UHRZEIT.format(e.getFristUhrzeit()) : "ab " + UHRZEIT.format(start);
            ergebnis.add(termin(e, start, ende, mitFrist, zeit));
        }
    }

    private void fristTermin(Kalendereintrag e, LocalDate von, LocalDate bis, List<KalenderTermin> ergebnis) {
        LocalDateTime frist = LocalDateTime.of(e.getFaelligDatum(), e.getFaelligUhrzeit());
        // Mit "Verfügbar ab" dauert die Aufgabe vom Start bis zur Frist, sonst ist nur die Frist ein Zeitpunkt.
        LocalDateTime start = e.getVerfuegbarDatum() == null ? frist
                : LocalDateTime.of(e.getVerfuegbarDatum(), e.getVerfuegbarUhrzeit());
        if (frist.toLocalDate().isBefore(von) || start.toLocalDate().isAfter(bis)) {
            return;
        }
        ergebnis.add(termin(e, start, frist, true, "Frist " + UHRZEIT.format(frist)));
    }

    private KalenderTermin termin(Kalendereintrag e, LocalDateTime start, LocalDateTime ende, boolean hatFrist,
                                  String zeitText) {
        return new KalenderTermin(e.getId(), e.getTitel(), e.getArt(), e.getArt().getAnzeigename(), e.getTyp(),
                e.getModul() == null ? null : e.getModul().getName(), e.getOrt(), start, ende, hatFrist, e.getId(),
                zeitText);
    }

    // ---------- Anzeige ----------

    private EintragZeile zeile(Kalendereintrag e) {
        Set<DayOfWeek> tage = e.getWochentage().isEmpty() ? null : EnumSet.copyOf(e.getWochentage());
        KalenderEingabe eingabe = new KalenderEingabe(e.getArt(), e.getTitel(),
                e.getModul() == null ? null : e.getModul().getId(), e.getKommentar(), e.getOrt(), tage,
                e.getBeginn(), e.getEnde(), e.getStartdatum(), e.getEnddatum(), e.getVerfuegbarWochentag(),
                e.getVerfuegbarUhrzeit(), e.getFristWochentag(), e.getFristUhrzeit(), e.getFaelligDatum(),
                e.getFaelligUhrzeit(), e.getVerfuegbarDatum());
        return new EintragZeile(e.getId(), e.getTitel(), e.getArt(), e.getArt().getAnzeigename(),
                e.getTyp().getAnzeigename(), eingabe.modulId(), e.getModul() == null ? null : e.getModul().getName(),
                zeitplanText(e), e.getOrt(), wochentageText(e),
                e.getTyp() == KalenderTyp.EINMALIGE_FRIST ? "–" : "✓", uhrzeitText(e), fristText(e),
                e.getStartdatum() != null ? DATUM.format(e.getStartdatum())
                        : e.getVerfuegbarDatum() != null ? DATUM.format(e.getVerfuegbarDatum()) : "–",
                e.getEnddatum() == null ? "–" : DATUM.format(e.getEnddatum()), e.getKommentar(), eingabe);
    }

    /** Beschreibung des Zeitplans in einem Satz (ohne Art-Name und ohne Ort). */
    private String zeitplanText(Kalendereintrag e) {
        return switch (e.getTyp()) {
            case FESTER_TERMIN -> tageText(e) + " " + UHRZEIT.format(e.getBeginn()) + "–"
                    + UHRZEIT.format(e.getEnde()) + ", wöchentlich " + zeitraumText(e);
            case WOECHENTLICHE_AUFGABE -> "Verfügbar ab " + kurz(e.getVerfuegbarWochentag())
                    + " " + UHRZEIT.format(e.getVerfuegbarUhrzeit())
                    + (e.getFristWochentag() == null ? "" : ", Frist " + kurz(e.getFristWochentag()) + " "
                    + UHRZEIT.format(e.getFristUhrzeit()))
                    + ", wöchentlich " + zeitraumText(e);
            case EINMALIGE_FRIST -> e.getVerfuegbarDatum() == null
                    ? "Fällig " + DATUM.format(e.getFaelligDatum()) + " " + UHRZEIT.format(e.getFaelligUhrzeit())
                    : "Verfügbar ab " + DATUM.format(e.getVerfuegbarDatum()) + " "
                    + UHRZEIT.format(e.getVerfuegbarUhrzeit()) + ", Frist " + DATUM.format(e.getFaelligDatum())
                    + " " + UHRZEIT.format(e.getFaelligUhrzeit());
        };
    }

    private static String tageText(Kalendereintrag e) {
        return e.getWochentage().stream().sorted().map(KalenderService::kurz).collect(Collectors.joining(", "));
    }

    /** Spalte "Wochentage": "Di, Mi, Fr"; bei Aufgaben der Verfügbar-Wochentag; bei Fristen "–". */
    private static String wochentageText(Kalendereintrag e) {
        return switch (e.getTyp()) {
            case FESTER_TERMIN -> tageText(e);
            case WOECHENTLICHE_AUFGABE -> kurz(e.getVerfuegbarWochentag());
            case EINMALIGE_FRIST -> "–";
        };
    }

    /** Spalte "Uhrzeit": "12:00–16:00", bei Aufgaben "ab 08:00" (Verfügbar-Zeitpunkt), bei Fristen "23:59". */
    private static String uhrzeitText(Kalendereintrag e) {
        return switch (e.getTyp()) {
            case FESTER_TERMIN -> UHRZEIT.format(e.getBeginn()) + "–" + UHRZEIT.format(e.getEnde());
            case WOECHENTLICHE_AUFGABE -> "ab " + UHRZEIT.format(e.getVerfuegbarUhrzeit());
            case EINMALIGE_FRIST -> UHRZEIT.format(e.getFaelligUhrzeit());
        };
    }

    /** Spalte "Frist": "So 23:59" (Übungsblatt), das Fälligkeitsdatum (einmalige Frist), sonst "–". */
    private static String fristText(Kalendereintrag e) {
        return switch (e.getTyp()) {
            case FESTER_TERMIN -> "–";
            case WOECHENTLICHE_AUFGABE -> e.getFristWochentag() == null ? "–"
                    : kurz(e.getFristWochentag()) + " " + UHRZEIT.format(e.getFristUhrzeit());
            case EINMALIGE_FRIST -> DATUM.format(e.getFaelligDatum());
        };
    }

    // ---------- Semester ----------

    /**
     * Semester mit Kalenderdaten, von Semester 1 bis max(Regelstudienzeit, aktuell + 1) + 2 (höchstens 12,
     * mindestens das aktuelle). Das aktuelle Semester des Profils entspricht dem Kalendersemester, in dem
     * "heute" liegt (Okt bis März = WiSe ab 01.10., April bis September = SoSe ab 01.04.).
     */
    @Transactional(readOnly = true)
    public List<SemesterDatum> semesterOptionen(Long studiengangId) {
        Studiengang studiengang = studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException("Das Profil wurde nicht gefunden."));
        int aktuell = Math.max(1, studiengang.getAktuellesSemester());
        int bis = Math.min(12, Math.max(studiengang.getRegelstudienzeit(), aktuell + 1) + 2);
        bis = Math.max(bis, aktuell);

        // Halbjahre zählen: SoSe des Jahres y hat den Index 2y, WiSe ab Oktober y den Index 2y+1.
        LocalDate heute = LocalDate.now(uhr);
        int heuteIndex = heute.getMonthValue() >= 10 ? heute.getYear() * 2 + 1
                : heute.getMonthValue() <= 3 ? (heute.getYear() - 1) * 2 + 1 : heute.getYear() * 2;
        List<SemesterDatum> ergebnis = new ArrayList<>();
        for (int nummer = 1; nummer <= bis; nummer++) {
            int index = heuteIndex + (nummer - aktuell);
            int jahr = Math.floorDiv(index, 2);
            boolean winter = Math.floorMod(index, 2) == 1;
            LocalDate start = winter ? LocalDate.of(jahr, 10, 1) : LocalDate.of(jahr, 4, 1);
            LocalDate ende = winter ? LocalDate.of(jahr + 1, 3, 31) : LocalDate.of(jahr, 9, 30);
            ergebnis.add(new SemesterDatum(nummer, "Semester " + nummer + " (" + (winter ? "WiSe" : "SoSe") + ")",
                    winter, start, ende, nummer == aktuell));
        }
        return ergebnis;
    }

    private static String zeitraumText(Kalendereintrag e) {
        return "ab " + DATUM.format(e.getStartdatum())
                + (e.getEnddatum() == null ? " ohne Ende" : " bis " + DATUM.format(e.getEnddatum()));
    }

    /** "Mo", "Di", ... */
    private static String kurz(DayOfWeek tag) {
        return KalenderText.kurz(tag);
    }
}
