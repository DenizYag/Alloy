package de.studienplaner.service;

import de.studienplaner.model.AufgabeErledigt;
import de.studienplaner.model.EinsatzAbweichung;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.ArbeitStatusEintrag;
import de.studienplaner.model.Job;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Verguetung;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.AufgabeErledigtRepository;
import de.studienplaner.repository.ArbeitStatusRepository;
import de.studienplaner.repository.EinsatzAbweichungRepository;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
    private final AufgabeErledigtRepository erledigtRepository;
    private final ArbeitStatusRepository arbeitStatusRepository;
    private final de.studienplaner.repository.MonatFertigSicherungRepository sicherungRepository;
    private final EinsatzAbweichungRepository abweichungRepository;
    // "Heute" kommt aus einer Clock (Tests setzen eine feste); nur für semesterOptionen.
    private final Clock uhr;

    private final de.studienplaner.repository.LernplanModulRepository lernplanModulRepository;
    private final de.studienplaner.repository.LernplanRepository lernplanRepository;

    /** Der Name des Lernplans, in dem das Modul steht (Hinweis im Formular einer Lerneinheit); leer ohne Plan. */
    public java.util.Optional<String> lernplanNameFuerModul(Long modulId) {
        return modulId == null ? java.util.Optional.empty() : lernplanModulRepository.findByModulId(modulId).stream().findFirst()
                .flatMap(lm -> lernplanRepository.findById(lm.getLernplanId())).map(de.studienplaner.model.Lernplan::getName);
    }

    public KalenderService(KalendereintragRepository repository, StudiengangRepository studiengangRepository,
                           ModulRepository modulRepository, AufgabeErledigtRepository erledigtRepository,
                           ArbeitStatusRepository arbeitStatusRepository,
                           EinsatzAbweichungRepository abweichungRepository,
                           de.studienplaner.repository.MonatFertigSicherungRepository sicherungRepository,
                           de.studienplaner.repository.LernplanModulRepository lernplanModulRepository,
                           de.studienplaner.repository.LernplanRepository lernplanRepository,
                           ObjectProvider<Clock> uhr) {
        this.lernplanModulRepository = lernplanModulRepository;
        this.lernplanRepository = lernplanRepository;
        this.repository = repository;
        this.studiengangRepository = studiengangRepository;
        this.modulRepository = modulRepository;
        this.erledigtRepository = erledigtRepository;
        this.arbeitStatusRepository = arbeitStatusRepository;
        this.abweichungRepository = abweichungRepository;
        this.sicherungRepository = sicherungRepository;
        this.uhr = uhr.getIfAvailable(Clock::systemDefaultZone);
    }

    /**
     * Was beim Berechnen der Termine zusätzlich bekannt sein muss: welche Vorkommen abgehakt sind (Schlüssel
     * {@link KalenderTermin#schluessel}) und welchen Status Arbeitstermine haben (Schlüssel "eintragId|datum"); dazu
     * die Ausnahmen einzelner Tage einer Serie (derselbe Schlüssel).
     */
    private record Zusatz(Set<String> erledigt, Map<String, ArbeitStatusEintrag> status,
                          Map<String, EinsatzAbweichung> abweichungen,
                          Map<Long, List<EinsatzAbweichung>> verschoben) {
        static final Zusatz LEER = new Zusatz(Set.of(), Map.of(), Map.of(), Map.of());

        /** Die verschobenen Vorkommen und die mit eigener Abgabe-Frist je Eintrag aus den Ausnahmen. */
        static Map<Long, List<EinsatzAbweichung>> verschobeneVon(java.util.Collection<EinsatzAbweichung> alle) {
            Map<Long, List<EinsatzAbweichung>> karte = new HashMap<>();
            for (EinsatzAbweichung a : alle) {
                if (a.istVerschoben() || a.getFristDatum() != null) {
                    karte.computeIfAbsent(a.getEintragId(), id -> new ArrayList<>()).add(a);
                }
            }
            return karte;
        }
    }

    /** Fehlertext, wenn ein Arbeits-Eintrag ohne Job-Profil angelegt werden soll. */
    public static final String TAETIGKEIT_FEHLT = Sprache.t("Wähle ein Job-Profil aus oder lege ein neues an.", "Choose a job profile or create a new one.");

    // ---------- Anlegen, Ändern, Löschen ----------

    /** Prüft die Eingabe und legt einen Eintrag an. */
    public EintragZeile eintragAnlegen(Long studiengangId, KalenderEingabe eingabe) {
        return eintragAnlegen(studiengangId, eingabe, false);
    }

    /**
     * Wie oben; mit {@code titelOptional} darf der Titel leer sein (nur Arbeitseinsätze: dann zeigen Kalender und
     * Listen den Namen der Job-Profil).
     */
    public EintragZeile eintragAnlegen(Long studiengangId, KalenderEingabe eingabe, boolean titelOptional) {
        return eintragAnlegen(studiengangId, eingabe, titelOptional, null);
    }

    /**
     * Wie oben mit der Job-Profil eines Arbeits-Eintrags. Ein neuer Eintrag der Art Arbeit braucht eine Job-Profil
     * (TAETIGKEIT_FEHLT); bei anderen Arten wird sie ignoriert.
     */
    public EintragZeile eintragAnlegen(Long studiengangId, KalenderEingabe eingabe, boolean titelOptional, Job job) {
        Studiengang studiengang = studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Das Profil wurde nicht gefunden.", "The profile was not found.")));
        eingabe = mitStandardTitel(eingabe);
        pruefen(studiengangId, eingabe, titelOptional, null);
        if (eingabe.art() == KalenderArt.ARBEIT && job == null) {
            throw new IllegalArgumentException(TAETIGKEIT_FEHLT);
        }
        Kalendereintrag eintrag = new Kalendereintrag(studiengang, eingabe.art(),
                eingabe.titel() == null ? "" : eingabe.titel().strip());
        uebernehmen(eintrag, eingabe);
        eintrag.setJob(eingabe.art() == KalenderArt.ARBEIT ? job : null);
        return zeile(repository.save(eintrag));
    }

    /**
     * Die Fensterregel des Materials ({@link MaterialPlatzierung#fensterSperre}) für Kalender-Formular, „Nur dieser Tag“ und Nachholen: Die Arbeits-Einheit eines
     * Stücks („Blatt 1 bearbeiten“) bleibt in [Freigabe, Abgabe], bis die Frist vorbei ist. Sonst ein Fehler mit dem Grund (Blase am Knopf); nichts wird geändert.
     */
    private void materialSperre(Kalendereintrag eintrag, LocalDate tag, LocalTime beginn, LocalTime ende) {
        if (eintrag.getArt() != KalenderArt.LERNEINHEIT || eintrag.getModul() == null || tag == null || eintrag.getStartdatum() == null
                || MaterialplanText.stueckTitel(eintrag.getTitel()).isEmpty()) {
            return;
        }
        LocalDate alt = eintrag.getStartdatum();
        List<KalenderTermin> termine = termineImZeitraum(eintrag.getStudiengang().getId(), (alt.isBefore(tag) ? alt : tag).minusDays(MATERIAL_UMKREIS_TAGE),
                (alt.isAfter(tag) ? alt : tag).plusDays(MATERIAL_UMKREIS_TAGE));
        int dauer = beginn == null || ende == null ? 0 : (int) java.time.Duration.between(beginn, ende).toMinutes();
        MaterialZaehlung.stuecke(termine, eintrag.getModul().getName()).stream()
                .filter(s -> s.arbeit() != null && eintrag.getId().equals(s.arbeit().eintragId())).findFirst()
                .flatMap(s -> MaterialPlatzierung.fensterSperre(MaterialPlatzierung.Stueck.aus(s, eintrag.getModul().getId(), null), tag, beginn, dauer, jetzt()))
                .ifPresent(grund -> {
                    throw new IllegalArgumentException(grund);
                });
    }

    /**
     * Verschiebt ein Vorkommen mit der Maus (Wochen- und Tagesansicht) auf ein anderes Datum und einen anderen Beginn; die Dauer bleibt. Nicht jede Art ist
     * verschiebbar ({@link KalenderZiehen}), die Fenster-Sperre des Materials gilt wie im Formular ({@link #materialSperre}). Überlappung und Abstand prüft vorher
     * {@link LernplanService#kalenderVerschieben} mit {@link Verteilerregeln#abstandsverstoss}.
     *
     * @throws IllegalArgumentException mit dem Grund, wenn der Zug nicht erlaubt ist; dann ändert sich nichts
     */
    public void zeitVerschieben(Long eintragId, LocalDate ursprung, LocalDate neuesDatum, LocalTime neuerBeginn, int dauerMinuten) {
        Kalendereintrag e = laden(eintragId);
        KalenderZiehen.grundNichtVerschiebbar(e.getArt()).ifPresent(grund -> {
            throw new IllegalArgumentException(grund);
        });
        if (neuerBeginn.toSecondOfDay() / 60 + dauerMinuten > 24 * 60 - 1) {
            throw new IllegalArgumentException(KalenderZiehen.GRUND_TAGESENDE);
        }
        LocalTime neuesEnde = neuerBeginn.plusMinutes(dauerMinuten);
        if (!istSerie(eintragId)) {
            KalenderEingabe alt = zeile(e).eingabe();
            eintragAendern(eintragId, new KalenderEingabe(alt.art(), alt.titel(), alt.modulId(), alt.kommentar(), alt.ort(), Set.of(neuesDatum.getDayOfWeek()),
                    neuerBeginn, neuesEnde, neuesDatum, neuesDatum, alt.verfuegbarWochentag(), alt.verfuegbarUhrzeit(), alt.fristWochentag(), alt.fristUhrzeit(),
                    alt.faelligDatum(), alt.faelligUhrzeit(), alt.verfuegbarDatum(), alt.dauerMinuten()));
            return;
        }
        vorkommenVerschieben(eintragId, ursprung, neuesDatum); // auch zurück auf den Ursprungstag: dann entfällt die gemerkte Verschiebung
        VorkommenZusammenbau.Werte serie = serienWerte(e);
        abweichungSetzen(eintragId, ursprung, new VorkommenZusammenbau.Werte(serie.titel(), neuerBeginn, neuesEnde, serie.ort(), serie.kommentar()));
    }

    /** Wie weit um die Einheit herum nach ihrem Material-Stück gesucht wird. */
    private static final int MATERIAL_UMKREIS_TAGE = 180;

    /** Ändert einen Eintrag (auch die Art); Felder, die die neue Art nicht hat, werden null. */
    public EintragZeile eintragAendern(Long id, KalenderEingabe eingabe) {
        return eintragAendern(id, eingabe, false);
    }

    /** Wie oben; mit {@code titelOptional} darf der Titel leer sein (nur Arbeitseinsätze). */
    public EintragZeile eintragAendern(Long id, KalenderEingabe eingabe, boolean titelOptional) {
        return eintragAendern(id, eingabe, titelOptional, false);
    }

    /**
     * Die EINE Regel für importierte Einträge (Kalender-Import ICS): Titel, Zeit und Ort ändert nur der Import ({@code vomImport}); sonst bleiben
     * nur Modul und Kommentar änderbar, jede andere Änderung wird abgelehnt.
     */
    private EintragZeile eintragAendern(Long id, KalenderEingabe eingabe, boolean titelOptional, boolean vomImport) {
        Kalendereintrag eintrag = laden(id);
        if (eintrag.istImportiert() && !vomImport && !ImportSchutz.gleich(zeile(eintrag).eingabe(), eingabe)) {
            throw new IllegalArgumentException(IcsText.IMPORT_GRUND_AENDERN);
        }
        eingabe = mitStandardTitel(eingabe);
        pruefen(eintrag.getStudiengang().getId(), eingabe, titelOptional,
                eintrag.getModul() == null ? null : eintrag.getModul().getId());
        // Wer zur Art Arbeit wechselt, braucht eine Job-Profil; bestehende Arbeits-Einträge ohne Job-Profil bleiben änderbar.
        if (eingabe.art() == KalenderArt.ARBEIT && eintrag.getArt() != KalenderArt.ARBEIT) {
            throw new IllegalArgumentException(TAETIGKEIT_FEHLT);
        }
        if (eingabe.art() == KalenderArt.LERNEINHEIT) {
            materialSperre(eintrag, eingabe.startdatum(), eingabe.beginn(), eingabe.ende());
        }
        // Die Art darf wechseln, auch über Typen hinweg; uebernehmen() überschreibt alle Felder.
        eintrag.setArt(eingabe.art());
        eintrag.setTitel(eingabe.titel() == null ? "" : eingabe.titel().strip());
        LocalDate abgabeVorher = eintrag.abgabeDatum();
        uebernehmen(eintrag, eingabe);
        // Lauf Material-Wochen: Ändert man die Abgabe eines Blatts aus dem Materialplan, gilt das nur für dieses Blatt (die Spalte merkt es sich).
        if (eintrag.getMaterialplanId() != null && eingabe.art() == KalenderArt.UEBUNGSBLATT && eintrag.getFaelligDatum() != null
                && !eintrag.getFaelligDatum().equals(abgabeVorher)) {
            eintrag.setFristAbweichung(eintrag.getFaelligDatum());
        }
        // Nur Arbeitstermine haben einen Job; wechselt die Art, fällt der Job weg.
        if (eingabe.art() != KalenderArt.ARBEIT) {
            eintrag.setJob(null);
        }
        // Ohne Übungsblatt gibt es keine Bearbeitungszeit mehr, auch nicht als Ausnahme einzelner Tage.
        if (eingabe.art() != KalenderArt.UEBUNGSBLATT) {
            for (EinsatzAbweichung a : abweichungRepository.findByEintragId(id)) {
                if (a.getDauerMinuten() != null) {
                    a.setDauerMinuten(null);
                    if (a.istLeer()) {
                        abweichungRepository.delete(a);
                    }
                }
            }
        }
        markierungenBereinigen(eintrag);
        return zeile(eintrag);
    }

    /**
     * Eine Lerneinheit ohne Titel heißt „Lerneinheit <Kürzel>“, ohne Kürzel „Lerneinheit <Modulname>“ ({@link LernplanText}).
     * Ohne Modul bleibt der Titel leer (die Prüfung lehnt die Eingabe dann ab).
     */
    private KalenderEingabe mitStandardTitel(KalenderEingabe e) {
        if (e.art() != KalenderArt.LERNEINHEIT || e.modulId() == null || (e.titel() != null && !e.titel().isBlank())) {
            return e;
        }
        return modulRepository.findById(e.modulId())
                .map(m -> e.mitTitel(LernplanText.standardName(m.getKuerzel(), m.getName()))).orElse(e);
    }

    // ---------- Kalender-Import (ICS) ----------

    /** Alle Einträge des Imports eines Profils (für den Abgleich der Vorschau). */
    @Transactional(readOnly = true)
    public List<IcsVorschau.Vorhanden> importBestand(Long studiengangId) {
        List<Kalendereintrag> liste = repository.findByStudiengangIdAndImportQuelleIsNotNull(studiengangId);
        Set<Long> erledigt = liste.isEmpty() ? Set.of() : erledigtRepository.findByEintragIdIn(liste.stream().map(Kalendereintrag::getId).toList()).stream()
                .map(AufgabeErledigt::getEintragId).collect(Collectors.toSet());
        List<IcsVorschau.Vorhanden> aus = new ArrayList<>();
        for (Kalendereintrag e : liste) {
            boolean frist = e.getTyp() == KalenderTyp.EINMALIGE_FRIST;
            LocalDateTime beginn = frist ? LocalDateTime.of(e.getFaelligDatum(), e.getFaelligUhrzeit()) : LocalDateTime.of(e.getStartdatum(), e.getBeginn());
            LocalDateTime ende = frist ? null : LocalDateTime.of(e.getStartdatum(), e.getEnde());
            aus.add(new IcsVorschau.Vorhanden(e.getId(), e.getImportQuelle(), e.getImportUid(), e.getImportVorkommen(), e.getTitel(), beginn, ende, e.getOrt(),
                    erledigt.contains(e.getId()), e.getModul() == null ? null : e.getModul().getId(), e.isBlockiertLernzeit()));
        }
        return aus;
    }

    /** Legt einen Eintrag des Imports an (Art, Titel, Zeit, Ort, Modul) und markiert ihn mit Quelle, UID und Vorkommen. */
    public Long importAnlegen(Long studiengangId, KalenderEingabe eingabe, String quelle, String uid, LocalDate vorkommen, boolean blockiert) {
        EintragZeile zeile = eintragAnlegen(studiengangId, eingabe);
        Kalendereintrag e = laden(zeile.id());
        e.importMarkieren(quelle, uid, vorkommen);
        e.setBlockiertLernzeit(blockiert);
        return e.getId();
    }

    // ---------- Lern-Timer: Stand an einem Eintrag ("Bis Seite 12")

    /** Höchstlänge des Stands. */
    public static final int LERN_STAND_MAX = 100;

    /** Speichert den erreichten Stand an einem Eintrag (leer löscht ihn). */
    public void lernStandSetzen(Long eintragId, String stand) {
        String text = stand == null ? null : stand.strip();
        if (text != null && text.length() > LERN_STAND_MAX) {
            throw new IllegalArgumentException(Sprache.t("Der Stand ist zu lang (höchstens " + LERN_STAND_MAX + " Zeichen).",
                    "The status is too long (at most " + LERN_STAND_MAX + " characters)."));
        }
        laden(eintragId).setLernStand(text == null || text.isEmpty() ? null : text);
    }

    /** Das Modul eines Eintrags; leer ohne Modul. */
    @Transactional(readOnly = true)
    public java.util.Optional<Long> modulVon(Long eintragId) {
        return repository.findById(eintragId).map(Kalendereintrag::getModul).map(de.studienplaner.model.Modul::getId);
    }

    @Transactional(readOnly = true)
    public java.util.Optional<String> lernStand(Long eintragId) {
        return repository.findById(eintragId).map(Kalendereintrag::getLernStand);
    }

    // ---------- Semester-Planer: Serien des aktiven Plans (Quelle SEMESTERPLAN, UID "SP<Plan>-<Modul>-<U|V><n>")

    /** Quelle der Kalenderserien eines aktiven Semesterplans. */
    public static final String QUELLE_SEMESTERPLAN = "SEMESTERPLAN";

    /** Ein Termin des Semesterplans im Kalender. */
    public record PlanSerie(Long id, String uid, LocalDate start, LocalDate ende, java.time.DayOfWeek tag, LocalTime beginn, LocalTime endeZeit, Long modulId) { }

    /**
     * Legt eine Serie des Semesterplans an (Art Lehrveranstaltung, wöchentlich von {@code start} bis {@code ende}); Tage ohne Lehre (Feiertage, Pause,
     * bei 14-täglich jede zweite Woche) entfallen. {@code anwesend} = "Anwesenheitspflicht" (der Lern-Planer meidet die Zeit).
     */
    public Long semesterplanSerieAnlegen(Long studiengangId, String titel, Long modulId, Lehrzeit zeit, String uid, boolean anwesend) {
        KalenderEingabe eingabe = new KalenderEingabe(KalenderArt.LEHRVERANSTALTUNG, titel, modulId, null, null, Set.of(zeit.wochentag()), zeit.von(),
                zeit.bis(), zeit.start(), zeit.ende(), null, null, null, null, null, null);
        Long id = importAnlegen(studiengangId, eingabe, QUELLE_SEMESTERPLAN, uid, zeit.start(), anwesend);
        java.util.Set<LocalDate> termine = new java.util.HashSet<>(zeit.termine());
        LocalDate tag = zeit.start();
        while (tag.getDayOfWeek() != zeit.wochentag()) {
            tag = tag.plusDays(1);
        }
        for (; !tag.isAfter(zeit.ende()); tag = tag.plusWeeks(1)) {
            if (!termine.contains(tag)) {
                entfaelltSetzen(id, tag, true);
            }
        }
        return id;
    }

    /** Alle Serien von Semesterplänen des Profils. */
    @Transactional(readOnly = true)
    public List<PlanSerie> semesterplanSerien(Long studiengangId) {
        return repository.findByStudiengangIdAndImportQuelleIsNotNull(studiengangId).stream()
                .filter(e -> QUELLE_SEMESTERPLAN.equals(e.getImportQuelle()))
                .map(e -> new PlanSerie(e.getId(), e.getImportUid(), e.getStartdatum(), e.getEnddatum(),
                        e.getWochentage().isEmpty() ? null : e.getWochentage().iterator().next(), e.getBeginn(), e.getEnde(),
                        e.getModul() == null ? null : e.getModul().getId()))
                .toList();
    }

    /** Beendet eine Serie des Semesterplans am Tag {@code letzterTag} (vergangene Termine bleiben). */
    public void semesterplanSerieBeenden(Long id, LocalDate letzterTag) {
        Kalendereintrag e = laden(id);
        if (!QUELLE_SEMESTERPLAN.equals(e.getImportQuelle())) {
            throw new IllegalArgumentException(Sprache.t("Der Eintrag gehört zu keinem Semesterplan.", "The entry does not belong to any semester plan."));
        }
        e.setEnddatum(letzterTag);
    }

    /** Aktualisiert einen Eintrag des Imports mit neuen Werten aus der Datei (der einzige Weg, Titel, Zeit und Ort zu ändern). */
    public void importAktualisieren(Long id, KalenderEingabe eingabe, boolean blockiert) {
        // der Kommentar gehört dem Nutzer, nicht der Datei
        String kommentar = zeile(laden(id)).eingabe().kommentar();
        eintragAendern(id, new KalenderEingabe(eingabe.art(), eingabe.titel(), eingabe.modulId(), kommentar, eingabe.ort(), eingabe.wochentage(), eingabe.beginn(),
                eingabe.ende(), eingabe.startdatum(), eingabe.enddatum(), eingabe.verfuegbarWochentag(), eingabe.verfuegbarUhrzeit(), eingabe.fristWochentag(),
                eingabe.fristUhrzeit(), eingabe.faelligDatum(), eingabe.faelligUhrzeit(), eingabe.verfuegbarDatum(), eingabe.dauerMinuten()), false, true);
        laden(id).setBlockiertLernzeit(blockiert);
    }

    /** Ändert nur Modul und "Anwesenheitspflicht" eines importierten Eintrags. */
    public void importZuordnen(Long id, Long modulId, boolean blockiert) {
        Kalendereintrag e = laden(id);
        if (!e.istImportiert()) {
            throw new IllegalArgumentException(Sprache.t("Der Eintrag stammt nicht aus dem Kalender-Import.", "The entry does not come from the calendar import."));
        }
        KalenderEingabe alt = zeile(e).eingabe();
        eintragAendern(id, new KalenderEingabe(alt.art(), alt.titel(), modulId, alt.kommentar(), alt.ort(), alt.wochentage(), alt.beginn(), alt.ende(),
                alt.startdatum(), alt.enddatum(), alt.verfuegbarWochentag(), alt.verfuegbarUhrzeit(), alt.fristWochentag(), alt.fristUhrzeit(), alt.faelligDatum(),
                alt.faelligUhrzeit(), alt.verfuegbarDatum(), alt.dauerMinuten()), false, true);
        e.setBlockiertLernzeit(blockiert);
    }

    /** Die Quelle eines importierten Eintrags (STINE oder MOODLE); leer bei einem Eintrag von Hand. */
    @Transactional(readOnly = true)
    public java.util.Optional<String> importQuelle(Long id) {
        return id == null || id < 0 ? java.util.Optional.empty() : repository.findById(id).map(Kalendereintrag::getImportQuelle);
    }

    /** Die Einträge (Ids), die der Lern-Planer NICHT als belegt zählt: importierte Einträge ohne "Anwesenheitspflicht". */
    @Transactional(readOnly = true)
    public Set<Long> nichtBlockierendeIds(Long studiengangId) {
        return repository.findByStudiengangIdAndImportQuelleIsNotNull(studiengangId).stream().filter(e -> !e.isBlockiertLernzeit())
                .map(Kalendereintrag::getId).collect(Collectors.toSet());
    }

    /** Hat der importierte Eintrag "Anwesenheitspflicht"? */
    @Transactional(readOnly = true)
    public boolean blockiertLernzeit(Long id) {
        return repository.findById(id).map(Kalendereintrag::isBlockiertLernzeit).orElse(false);
    }

    /** Löscht den Eintrag mit allen Wiederholungen, seinen Erledigt-Markierungen, seinem Arbeitsstatus und seinen Ausnahmen. */
    public void eintragLoeschen(Long id) {
        Kalendereintrag eintrag = laden(id);
        erledigtRepository.deleteByEintragId(id);
        arbeitStatusRepository.deleteByEintragId(id);
        sicherungRepository.deleteByEintragId(id); // Sicherung der Sammelaktion eines Gehalt-Monats
        abweichungRepository.deleteByEintragId(id);
        repository.delete(eintrag);
    }

    // ---------- Ausnahmen einzelner Tage ----------

    /** Die Werte der Serie (ohne Ausnahmen) als Grundlage für {@link VorkommenZusammenbau}. */
    private static VorkommenZusammenbau.Werte serienWerte(Kalendereintrag e) {
        // Feste Termine: Beginn und Ende. Wöchentliche Aufgaben: "Verfügbar ab"-Uhrzeit und Frist-Uhrzeit (null ohne Frist).
        if (e.getTyp() == KalenderTyp.WOECHENTLICHE_AUFGABE) {
            return new VorkommenZusammenbau.Werte(e.getTitel(), e.getVerfuegbarUhrzeit(),
                    e.getFristWochentag() == null ? null : e.getFristUhrzeit(), e.getOrt(), e.getKommentar());
        }
        return new VorkommenZusammenbau.Werte(e.getTitel(), e.getBeginn(), e.getEnde(), e.getOrt(), e.getKommentar());
    }

    private static VorkommenZusammenbau.Abweichung abweichungVon(EinsatzAbweichung a) {
        return a == null ? null : new VorkommenZusammenbau.Abweichung(a.getTitel(), a.getBeginn(), a.getEnde(),
                a.getOrt(), a.getKommentar());
    }

    /** Die Werte der Serie eines festen Termins (Titel, Beginn, Ende, Ort, Kommentar) ohne Ausnahmen. */
    @Transactional(readOnly = true)
    public VorkommenZusammenbau.Werte serieWerte(Long eintragId) {
        return serienWerte(laden(eintragId));
    }

    /** Die Werte eines einzelnen Tages: Serie plus Ausnahme (falls es eine gibt). */
    @Transactional(readOnly = true)
    public VorkommenZusammenbau.Werte vorkommenWerte(Long eintragId, LocalDate datum) {
        Kalendereintrag e = laden(eintragId);
        return VorkommenZusammenbau.zusammenbauen(serienWerte(e), abweichungVon(
                abweichungRepository.findByEintragIdAndDatum(eintragId, datum).orElse(null)));
    }

    /** Gibt es für diesen Tag eine Ausnahme? */
    @Transactional(readOnly = true)
    public boolean hatAbweichung(Long eintragId, LocalDate datum) {
        return abweichungRepository.findByEintragIdAndDatum(eintragId, datum).isPresent();
    }

    /**
     * Ändert nur einen Tag einer Serie (fester Termin): Gespeichert wird eine Ausnahme mit genau den Feldern, die vom
     * Wert der Serie abweichen; die anderen Tage bleiben unberührt. Unterscheidet sich nichts mehr von der Serie, fällt
     * die Ausnahme weg.
     */
    public void abweichungSetzen(Long eintragId, LocalDate datum, VorkommenZusammenbau.Werte gewuenscht) {
        Kalendereintrag eintrag = laden(eintragId);
        if (eintrag.getTyp() == KalenderTyp.EINMALIGE_FRIST) {
            throw new IllegalArgumentException(Sprache.t("Nur bei wiederholenden Einträgen lässt sich ein einzelner Tag ändern.",
                    "A single day can only be changed for repeating entries."));
        }
        vorkommenPruefen(eintrag, datum);
        if (eintrag.getTyp() == KalenderTyp.FESTER_TERMIN) {
            if (gewuenscht.beginn() == null || gewuenscht.ende() == null) {
                throw new IllegalArgumentException(Sprache.t("Gib Beginn und Ende an.", "Enter the start and end."));
            }
            zeitenPruefen(eintrag.getArt(), gewuenscht.beginn(), gewuenscht.ende());
            LocalDate tag = abweichungRepository.findByEintragIdAndDatum(eintragId, datum).filter(EinsatzAbweichung::istVerschoben)
                    .map(EinsatzAbweichung::getNeuesDatum).orElse(datum);
            materialSperre(eintrag, tag, gewuenscht.beginn(), gewuenscht.ende());
        } else {
            // Aufgabe: Uhrzeit von "Verfügbar ab" und (falls es eine Frist gibt) der Frist.
            if (gewuenscht.beginn() == null) {
                throw new IllegalArgumentException(Sprache.t("Gib die Uhrzeit für 'Verfügbar ab' an.", "Enter the time for 'Available from'."));
            }
            if (eintrag.getFristWochentag() == null && gewuenscht.ende() != null) {
                throw new IllegalArgumentException(Sprache.t("Diese Aufgabe hat keine Frist.", "This task has no deadline."));
            }
        }
        if (gewuenscht.titel() != null && gewuenscht.titel().strip().length() > Kalendereintrag.MAX_TITEL_LAENGE) {
            throw new IllegalArgumentException(Sprache.t("Der Titel darf höchstens 80 Zeichen haben.", "The title may have at most 80 characters."));
        }
        if (gewuenscht.ort() != null && gewuenscht.ort().strip().length() > Kalendereintrag.MAX_ORT_LAENGE) {
            throw new IllegalArgumentException(Sprache.t("Der Ort darf höchstens 100 Zeichen haben.", "The location may have at most 100 characters."));
        }
        if (gewuenscht.kommentar() != null
                && gewuenscht.kommentar().strip().length() > Kalendereintrag.MAX_KOMMENTAR_LAENGE) {
            throw new IllegalArgumentException(Sprache.t("Der Kommentar darf höchstens 300 Zeichen haben.", "The comment may have at most 300 characters."));
        }
        VorkommenZusammenbau.Abweichung neu = VorkommenZusammenbau.abweichungVon(serienWerte(eintrag), gewuenscht);
        var vorhanden = abweichungRepository.findByEintragIdAndDatum(eintragId, datum);
        EinsatzAbweichung zeile = vorhanden.orElseGet(() -> new EinsatzAbweichung(eintragId, datum));
        zeile.setWerte(neu.titel(), neu.beginn(), neu.ende(), neu.ort(), neu.kommentar());
        if (zeile.istLeer()) {
            // Unterscheidet sich nichts mehr von der Serie (und das Vorkommen entfällt nicht), ist die Ausnahme überflüssig.
            vorhanden.ifPresent(abweichungRepository::delete);
        } else if (vorhanden.isEmpty()) {
            abweichungRepository.save(zeile);
        }
        markierungenBereinigen(eintrag);
    }

    /**
     * Lässt ein einzelnes Vorkommen einer Serie entfallen (oder holt es zurück): Es ist dann nicht mehr im Kalender
     * sichtbar. Die Serie und alle anderen Tage bleiben. Gilt für feste Termine und wöchentliche Aufgaben außer Arbeit
     * (dort setzt man den Status "Ausgefallen"); die übrigen Felder der Ausnahme bleiben erhalten.
     */
    public void entfaelltSetzen(Long eintragId, LocalDate datum, boolean entfaellt) {
        Kalendereintrag eintrag = laden(eintragId);
        if (eintrag.getArt() == KalenderArt.ARBEIT) {
            throw new IllegalArgumentException(Sprache.t("Einen Einsatz sagt man mit dem Status 'Ausgefallen' ab.", "A shift is cancelled with the status 'Cancelled'."));
        }
        if (eintrag.getTyp() == KalenderTyp.EINMALIGE_FRIST) {
            throw new IllegalArgumentException(Sprache.t("Nur bei wiederholenden Einträgen kann ein einzelner Tag entfallen.",
                    "A single day can only be skipped for repeating entries."));
        }
        vorkommenPruefen(eintrag, datum);
        var vorhanden = abweichungRepository.findByEintragIdAndDatum(eintragId, datum);
        EinsatzAbweichung zeile = vorhanden.orElseGet(() -> new EinsatzAbweichung(eintragId, datum));
        zeile.setEntfaellt(entfaellt);
        if (zeile.istLeer()) {
            vorhanden.ifPresent(abweichungRepository::delete);
        } else if (vorhanden.isEmpty()) {
            abweichungRepository.save(zeile);
        }
        markierungenBereinigen(eintrag);
    }

    /** Das Datum, an dem das Vorkommen heute steht: das neue Datum, wenn es verschoben ist, sonst sein ursprünglicher Tag. */
    @Transactional(readOnly = true)
    public LocalDate vorkommenDatum(Long eintragId, LocalDate ursprung) {
        return abweichungRepository.findByEintragIdAndDatum(eintragId, ursprung)
                .filter(EinsatzAbweichung::istVerschoben).map(EinsatzAbweichung::getNeuesDatum).orElse(ursprung);
    }

    /** Gibt es dieses Vorkommen (am ursprünglichen Tag) in der Serie? Auch ein verschobenes. */
    @Transactional(readOnly = true)
    public boolean istVorkommen(Long eintragId, LocalDate ursprung) {
        Kalendereintrag e = laden(eintragId);
        return vorkommen(e, ursprung, ursprung, false).stream().anyMatch(t -> t.start().toLocalDate().equals(ursprung));
    }

    /**
     * Verschiebt ein einzelnes Vorkommen einer Serie auf ein anderes Datum (feste Termine und wöchentliche Aufgaben, auch
     * Arbeit); die Serie und alle anderen Tage bleiben. Das Vorkommen bleibt dasselbe: Seine Identität ist das ursprüngliche
     * Datum, daran hängen Status, Erledigt-Markierung und Ausnahmen. Mehrtägige Aufgaben verschieben den ganzen Zeitraum um
     * dieselbe Zahl von Tagen. Ist das neue Datum gleich dem ursprünglichen, entfällt die Verschiebung. An dem neuen Tag darf
     * die Serie nicht schon ein Vorkommen haben. Das neue Datum darf auch außerhalb des Zeitraums der Serie liegen.
     */
    public void vorkommenVerschieben(Long eintragId, LocalDate ursprung, LocalDate neuesDatum) {
        Kalendereintrag eintrag = laden(eintragId);
        if (eintrag.getTyp() == KalenderTyp.EINMALIGE_FRIST) {
            throw new IllegalArgumentException(Sprache.t("Nur bei wiederholenden Einträgen lässt sich ein einzelnes Vorkommen verschieben.",
                    "A single occurrence can only be moved for repeating entries."));
        }
        vorkommenPruefen(eintrag, ursprung);
        LocalDate ziel = neuesDatum == null ? ursprung : neuesDatum;
        var vorhanden = abweichungRepository.findByEintragIdAndDatum(eintragId, ursprung);
        LocalDate aktuell = vorhanden.filter(EinsatzAbweichung::istVerschoben).map(EinsatzAbweichung::getNeuesDatum)
                .orElse(ursprung);
        if (ziel.equals(aktuell)) {
            return;
        }
        pruefenDatum(ziel);
        materialSperre(eintrag, ziel, eintrag.getBeginn(), eintrag.getEnde());
        if (!ziel.equals(ursprung)) {
            List<KalenderTermin> amZiel = new ArrayList<>();
            zeitraumTermine(eintrag, ziel, ziel, amZiel, zusatzFuer(List.of(eintrag)), true);
            if (amZiel.stream().anyMatch(t -> t.start().toLocalDate().equals(ziel) && !t.ursprung().equals(ursprung))) {
                throw new IllegalArgumentException(SerienBegriffe.kollision(eintrag.getArt()));
            }
        }
        EinsatzAbweichung zeile = vorhanden.orElseGet(() -> new EinsatzAbweichung(eintragId, ursprung));
        zeile.setNeuesDatum(ziel.equals(ursprung) ? null : ziel);
        if (zeile.istLeer()) {
            vorhanden.ifPresent(abweichungRepository::delete);
        } else if (vorhanden.isEmpty()) {
            abweichungRepository.save(zeile);
        }
    }

    /**
     * Setzt die geplante Bearbeitungszeit nur für dieses eine Vorkommen eines Übungsblatts (null löscht die Ausnahme, dann gilt
     * die Zeit der Serie). Die Serie und die anderen Tage bleiben; eine spätere Änderung der Serie lässt die Ausnahme stehen.
     */
    public void dauerAusnahmeSetzen(Long eintragId, LocalDate datum, Integer minuten) {
        Kalendereintrag eintrag = laden(eintragId);
        if (eintrag.getArt() != KalenderArt.UEBUNGSBLATT) {
            throw new IllegalArgumentException(Sprache.t("Die Bearbeitungszeit gibt es nur beim Übungsblatt.", "The working time exists only for an assignment sheet."));
        }
        if (eintrag.getTyp() == KalenderTyp.EINMALIGE_FRIST) {
            throw new IllegalArgumentException(Sprache.t("Nur bei wiederholenden Einträgen lässt sich ein einzelner Tag ändern.",
                    "A single day can only be changed for repeating entries."));
        }
        if (!Bearbeitungszeit.gueltig(minuten)) {
            throw new IllegalArgumentException(Bearbeitungszeit.FEHLER);
        }
        vorkommenPruefen(eintrag, datum);
        var vorhanden = abweichungRepository.findByEintragIdAndDatum(eintragId, datum);
        EinsatzAbweichung zeile = vorhanden.orElseGet(() -> new EinsatzAbweichung(eintragId, datum));
        zeile.setDauerMinuten(minuten);
        if (zeile.istLeer()) {
            vorhanden.ifPresent(abweichungRepository::delete);
        } else if (vorhanden.isEmpty()) {
            abweichungRepository.save(zeile);
        }
    }

    /** Die Ausnahme-Bearbeitungszeit dieses Vorkommens; null, wenn es keine gibt (dann gilt die der Serie). */
    @Transactional(readOnly = true)
    public Integer dauerAusnahme(Long eintragId, LocalDate datum) {
        return abweichungRepository.findByEintragIdAndDatum(eintragId, datum)
                .map(EinsatzAbweichung::getDauerMinuten).orElse(null);
    }

    /** Die wirksame Bearbeitungszeit des Vorkommens: Ausnahme, sonst Serie, sonst null (nicht festgelegt). */
    @Transactional(readOnly = true)
    public Integer wirksameDauer(Long eintragId, LocalDate datum) {
        return Bearbeitungszeit.wirksam(dauerAusnahme(eintragId, datum), laden(eintragId).getDauerMinuten());
    }

    /**
     * "Nur diesen Termin" einer wöchentlichen Aufgabe: setzt das Datum von "Verfügbar ab" und von "Abgabe bis" dieses einen
     * Vorkommens (die Uhrzeiten setzt {@link #abweichungSetzen}). Die Frist wandert mit "Verfügbar ab" mit, solange sie nicht eigens
     * gesetzt ist (Datum gleich dem der Serie, verschoben um dieselben Tage); eine eigene Frist bleibt stehen und wird nur
     * angehoben, wenn sie sonst vor "Verfügbar ab" läge. Die Namen der angepassten Felder stehen im Ergebnis (für den HINWEIS).
     *
     * @param fristDatum das gewünschte Datum von "Abgabe bis"; null = der Wert der Serie (bei einer Aufgabe ohne Frist immer null)
     */
    public List<String> aufgabeTerminSetzen(Long eintragId, LocalDate ursprung, LocalDate verfuegbarDatum,
                                            LocalDate fristDatum) {
        Kalendereintrag e = laden(eintragId);
        if (e.getTyp() != KalenderTyp.WOECHENTLICHE_AUFGABE) {
            throw new IllegalArgumentException(Sprache.t("Nur bei wiederholenden Aufgaben lässt sich ein einzelner Termin ändern.",
                    "A single event can only be changed for repeating tasks."));
        }
        if (verfuegbarDatum == null) {
            throw new IllegalArgumentException(Sprache.t("Gib das Datum für 'Verfügbar ab' an.", "Enter the date for 'Available from'."));
        }
        boolean mitFrist = e.getFristWochentag() != null;
        if (!mitFrist && fristDatum != null) {
            throw new IllegalArgumentException(Sprache.t("Diese Aufgabe hat keine Frist.", "This task has no deadline."));
        }
        pruefenDatum(verfuegbarDatum);
        if (fristDatum != null) {
            pruefenDatum(fristDatum);
        }
        vorkommenPruefen(e, ursprung);
        vorkommenVerschieben(eintragId, ursprung, verfuegbarDatum);
        List<String> hinweise = new ArrayList<>();
        var vorhanden = abweichungRepository.findByEintragIdAndDatum(eintragId, ursprung);
        EinsatzAbweichung zeile = vorhanden.orElseGet(() -> new EinsatzAbweichung(eintragId, ursprung));
        if (mitFrist) {
            VorkommenZusammenbau.Werte w = VorkommenZusammenbau.zusammenbauen(serienWerte(e),
                    abweichungVon(vorhanden.orElse(null)));
            LocalDate serienFrist = AufgabenTerminRegeln.serienFrist(e.getVerfuegbarWochentag(), e.getFristWochentag(),
                    ursprung, w.beginn(), w.ende()).toLocalDate()
                    .plusDays(java.time.temporal.ChronoUnit.DAYS.between(ursprung, verfuegbarDatum));
            LocalDate wunsch = fristDatum != null ? fristDatum : serienFrist;
            LocalDate gueltig = AufgabenTerminRegeln.fristAngehoben(verfuegbarDatum.atTime(w.beginn()), wunsch, w.ende());
            if (!gueltig.equals(wunsch)) {
                hinweise.add(AufgabenBegriffe.fristName(e.getArt()));
            }
            zeile.setFristDatum(gueltig.equals(serienFrist) ? null : gueltig);
        }
        if (zeile.istLeer()) {
            vorhanden.ifPresent(abweichungRepository::delete);
        } else if (vorhanden.isEmpty()) {
            abweichungRepository.save(zeile);
        }
        return hinweise;
    }

    /** Ist der Eintrag ein Übungsblatt aus einem Materialplan (dann gilt eine geänderte Frist nur für dieses Blatt)? */
    @Transactional(readOnly = true)
    public boolean istMaterialBlatt(Long eintragId) {
        Kalendereintrag e = laden(eintragId);
        return e.getMaterialplanId() != null && e.getArt() == KalenderArt.UEBUNGSBLATT;
    }

    /** Das Datum von "Abgabe bis" dieses Vorkommens (Ausnahme, sonst Serie, mit Verschiebung); null ohne Frist. */
    @Transactional(readOnly = true)
    public LocalDate fristDatum(Long eintragId, LocalDate ursprung) {
        Kalendereintrag e = laden(eintragId);
        if (e.getTyp() != KalenderTyp.WOECHENTLICHE_AUFGABE || e.getFristWochentag() == null) {
            return null;
        }
        EinsatzAbweichung a = abweichungRepository.findByEintragIdAndDatum(eintragId, ursprung).orElse(null);
        if (a != null && a.getFristDatum() != null) {
            return a.getFristDatum();
        }
        VorkommenZusammenbau.Werte w = VorkommenZusammenbau.zusammenbauen(serienWerte(e), abweichungVon(a));
        long verschiebung = a != null && a.istVerschoben()
                ? java.time.temporal.ChronoUnit.DAYS.between(ursprung, a.getNeuesDatum()) : 0;
        return AufgabenTerminRegeln.serienFrist(e.getVerfuegbarWochentag(), e.getFristWochentag(), ursprung, w.beginn(),
                w.ende()).toLocalDate().plusDays(verschiebung);
    }

    /** Hat dieses Vorkommen ein eigens gesetztes Datum von "Abgabe bis" (es wandert dann nicht mit "Verfügbar ab")? */
    @Transactional(readOnly = true)
    public boolean fristEigens(Long eintragId, LocalDate ursprung) {
        return abweichungRepository.findByEintragIdAndDatum(eintragId, ursprung)
                .map(a -> a.getFristDatum() != null).orElse(false);
    }

    /** Entfällt dieses Vorkommen? */
    @Transactional(readOnly = true)
    public boolean entfaellt(Long eintragId, LocalDate datum) {
        return abweichungRepository.findByEintragIdAndDatum(eintragId, datum)
                .map(EinsatzAbweichung::istEntfallen).orElse(false);
    }

    /**
     * Gehört der Eintrag zu einer Serie (feste Termine und wöchentliche Aufgaben mit mehr als einem Datum)? Nur dann
     * gibt es "Nur dieser Tag / Alle Tage der Serie"; einmalige Fristen und einzelne Termine sind keine Serie.
     */
    @Transactional(readOnly = true)
    public boolean istSerie(Long eintragId) {
        Kalendereintrag e = laden(eintragId);
        return e.getTyp() != KalenderTyp.EINMALIGE_FRIST
                && (e.getEnddatum() == null || !e.getEnddatum().equals(e.getStartdatum()));
    }

    /** Das Vorkommen muss es in der Serie (ohne Ausnahmen) geben. */
    private void vorkommenPruefen(Kalendereintrag eintrag, LocalDate datum) {
        if (vorkommen(eintrag, datum, datum, false).stream().noneMatch(t -> t.start().toLocalDate().equals(datum))) {
            throw new IllegalArgumentException(Sprache.t("Dieses Vorkommen gibt es nicht.", "This occurrence does not exist."));
        }
    }

    // ---------- Erledigt ----------

    /**
     * Hakt ein einzelnes Vorkommen einer Aufgabe oder Frist ab oder öffnet es wieder (idempotent: Wer schon erledigt
     * ist, bleibt erledigt, wer schon offen ist, bleibt offen). Der Schlüssel des Vorkommens ist Eintrag plus Beginn,
     * bei einer wöchentlichen Aufgabe wird also nur dieses eine Vorkommen abgehakt.
     */
    public void erledigtSetzen(Long eintragId, LocalDateTime beginn, boolean erledigt) {
        Kalendereintrag eintrag = laden(eintragId);
        if (!eintrag.getArt().hatErledigtHaken()) {
            throw new IllegalArgumentException(Sprache.t("Nur Aufgaben, Fristen und Lerneinheiten lassen sich abhaken.", "Only tasks, deadlines and study sessions can be ticked off."));
        }
        if (vorkommen(eintrag, beginn.toLocalDate(), beginn.toLocalDate(), true).stream()
                .noneMatch(t -> t.start().equals(beginn))) {
            throw new IllegalArgumentException(Sprache.t("Dieses Vorkommen gibt es nicht.", "This occurrence does not exist."));
        }
        var vorhanden = erledigtRepository.findByEintragIdAndVorkommenBeginn(eintragId, beginn);
        if (erledigt && vorhanden.isEmpty()) {
            erledigtRepository.save(new AufgabeErledigt(eintragId, beginn, jetzt()));
        } else if (!erledigt && vorhanden.isPresent()) {
            erledigtRepository.delete(vorhanden.get());
        }
    }

    /** Die abgehakten Vorkommen eines Eintrags (Beginn), z. B. für Tests und Auswertungen. */
    @Transactional(readOnly = true)
    public Set<LocalDateTime> erledigteVorkommen(Long eintragId) {
        return erledigtRepository.findByEintragId(eintragId).stream().map(AufgabeErledigt::getVorkommenBeginn)
                .collect(Collectors.toSet());
    }

    /** P5: Welche dieser Einträge mindestens ein abgehaktes Vorkommen haben (eine Abfrage statt {@link #erledigteVorkommen} je Eintrag). */
    @Transactional(readOnly = true)
    public Set<Long> eintraegeMitErledigten(java.util.Collection<Long> eintragIds) {
        return eintragIds.isEmpty() ? Set.of() : erledigtRepository.findByEintragIdIn(eintragIds).stream().map(AufgabeErledigt::getEintragId)
                .collect(Collectors.toSet());
    }

    /**
     * Nach dem Ändern eines Eintrags: Markierungen, deren Vorkommen es nicht mehr gibt, werden verworfen. Ein
     * Vorkommen, das sich verschoben hat (anderer Beginn, anderer Tag), gilt als neues Vorkommen und ist wieder offen;
     * die Markierung wird nie mitgenommen. Markierungen von Vorkommen, die gleich bleiben, bleiben erhalten (z. B. wenn
     * nur der Titel oder das Enddatum der Serie geändert wird).
     */
    private void markierungenBereinigen(Kalendereintrag eintrag) {
        List<AufgabeErledigt> erledigte = erledigtRepository.findByEintragId(eintrag.getId());
        if (!erledigte.isEmpty()) {
            if (!eintrag.getArt().hatErledigtHaken()) {
                erledigtRepository.deleteAll(erledigte);
            } else {
                LocalDate erster = erledigte.stream().map(r -> r.getVorkommenBeginn().toLocalDate())
                        .min(LocalDate::compareTo).orElseThrow();
                LocalDate letzter = erledigte.stream().map(r -> r.getVorkommenBeginn().toLocalDate())
                        .max(LocalDate::compareTo).orElseThrow();
                Set<LocalDateTime> gueltig = vorkommen(eintrag, erster, letzter, true).stream().map(KalenderTermin::start)
                        .collect(Collectors.toSet());
                erledigtRepository.deleteAll(erledigte.stream()
                        .filter(r -> !gueltig.contains(r.getVorkommenBeginn())).toList());
            }
        }
        // Ausnahmen bleiben bei einer Änderung der Serie erhalten, solange es den Tag noch gibt.
        List<EinsatzAbweichung> abweichungen = abweichungRepository.findByEintragId(eintrag.getId());
        if (!abweichungen.isEmpty()) {
            if (eintrag.getTyp() == KalenderTyp.EINMALIGE_FRIST) {
                abweichungRepository.deleteAll(abweichungen);
            } else {
                LocalDate erster = abweichungen.stream().map(EinsatzAbweichung::getDatum)
                        .min(LocalDate::compareTo).orElseThrow();
                LocalDate letzter = abweichungen.stream().map(EinsatzAbweichung::getDatum)
                        .max(LocalDate::compareTo).orElseThrow();
                Set<LocalDate> gueltig = vorkommen(eintrag, erster, letzter).stream()
                        .map(t -> t.start().toLocalDate()).collect(Collectors.toSet());
                abweichungRepository.deleteAll(abweichungen.stream()
                        .filter(a -> !gueltig.contains(a.getDatum())).toList());
            }
        }
        List<ArbeitStatusEintrag> status = arbeitStatusRepository.findByEintragId(eintrag.getId());
        if (!status.isEmpty()) {
            if (eintrag.getArt() != KalenderArt.ARBEIT) {
                arbeitStatusRepository.deleteAll(status);
            } else {
                LocalDate erster = status.stream().map(ArbeitStatusEintrag::getVorkommenDatum)
                        .min(LocalDate::compareTo).orElseThrow();
                LocalDate letzter = status.stream().map(ArbeitStatusEintrag::getVorkommenDatum)
                        .max(LocalDate::compareTo).orElseThrow();
                Set<LocalDate> gueltig = vorkommen(eintrag, erster, letzter).stream()
                        .map(t -> t.start().toLocalDate()).collect(Collectors.toSet());
                arbeitStatusRepository.deleteAll(status.stream()
                        .filter(s -> !gueltig.contains(s.getVorkommenDatum())).toList());
            }
        }
    }

    /** Die Vorkommen eines einzelnen Eintrags im Zeitraum (ohne Erledigt- und Statusangaben). */
    private List<KalenderTermin> vorkommen(Kalendereintrag eintrag, LocalDate von, LocalDate bis) {
        return vorkommen(eintrag, von, bis, false);
    }

    /** Wie oben; {@code mitAbweichungen} wendet die Ausnahmen an (verschobene Zeiten, entfallene Tage). */
    private List<KalenderTermin> vorkommen(Kalendereintrag eintrag, LocalDate von, LocalDate bis,
                                           boolean mitAbweichungen) {
        List<KalenderTermin> termine = new ArrayList<>();
        Zusatz zusatz = Zusatz.LEER;
        if (mitAbweichungen) {
            Map<String, EinsatzAbweichung> karte = new HashMap<>();
            for (EinsatzAbweichung a : abweichungRepository.findByEintragId(eintrag.getId())) {
                karte.put(a.getEintragId() + "|" + a.getDatum(), a);
            }
            zusatz = new Zusatz(Set.of(), Map.of(), karte, Map.of());
        }
        // Immer die Vorkommen an ihrem ursprünglichen Tag (ohne Verschiebung): Das ist ihre Identität.
        zeitraumTermine(eintrag, von, bis, termine, zusatz, false);
        return termine;
    }

    /** Alle Einträge eines Profils, sortiert nach Art, dann Titel. */
    @Transactional(readOnly = true)
    public List<EintragZeile> alleEintraege(Long studiengangId) {
        return zeilen(repository.findByStudiengangId(studiengangId));
    }

    /** Ein Eintrag als Zeile (P5: Bearbeiten lädt nur ihn); leer, wenn es ihn nicht mehr gibt. */
    @Transactional(readOnly = true)
    public java.util.Optional<EintragZeile> eintragZeile(Long id) {
        return repository.findById(id).map(this::zeile);
    }

    private List<EintragZeile> zeilen(List<Kalendereintrag> eintraege) {
        return eintraege.stream()
                .sorted(Comparator.comparing((Kalendereintrag e) -> e.getTyp())
                        .thenComparing(Kalendereintrag::getArt)
                        .thenComparing(Kalendereintrag::getTitel, String.CASE_INSENSITIVE_ORDER))
                .map(this::zeile)
                .toList();
    }

    private Kalendereintrag laden(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Der Eintrag wurde nicht gefunden.", "The entry was not found.")));
    }

    // ---------- Prüfung ----------

    /**
     * @param bisherModulId das Modul, das der Eintrag schon hatte (beim Ändern); ein bestandenes Modul bleibt dann erlaubt,
     *                      nur ein Wechsel auf ein bestandenes Modul wird abgelehnt
     */
    private void pruefen(Long studiengangId, KalenderEingabe e, boolean titelOptional, Long bisherModulId) {
        if (e.art() == null) {
            throw new IllegalArgumentException(Sprache.t("Wähle eine Art.", "Choose a type."));
        }
        if (e.art() == KalenderArt.LERNEINHEIT && e.modulId() == null) {
            throw new IllegalArgumentException(LernplanText.MODUL_FEHLT);
        }
        boolean titelLeer = e.titel() == null || e.titel().isBlank();
        if (titelLeer && !(titelOptional && e.art() == KalenderArt.ARBEIT)) {
            throw new IllegalArgumentException(Sprache.t("Gib einen Titel ein.", "Enter a title."));
        }
        if (!titelLeer && e.titel().strip().length() > Kalendereintrag.MAX_TITEL_LAENGE) {
            throw new IllegalArgumentException(Sprache.t("Der Titel darf höchstens 80 Zeichen haben.", "The title may have at most 80 characters."));
        }
        if (e.kommentar() != null && e.kommentar().strip().length() > Kalendereintrag.MAX_KOMMENTAR_LAENGE) {
            throw new IllegalArgumentException(Sprache.t("Der Kommentar darf höchstens 300 Zeichen haben.", "The comment may have at most 300 characters."));
        }
        if (e.modulId() != null && !e.art().isModulErlaubt()) {
            throw new IllegalArgumentException(Sprache.t("Dieser Eintrag kann keinem Modul zugeordnet werden.", "This entry cannot be assigned to a module."));
        }
        if (e.ort() != null && !e.ort().isBlank()) {
            if (!e.art().isOrtErlaubt()) {
                throw new IllegalArgumentException(Sprache.t("Bei dieser Art gibt es keinen Ort.", "This type has no location."));
            }
            if (e.ort().strip().length() > Kalendereintrag.MAX_ORT_LAENGE) {
                throw new IllegalArgumentException(Sprache.t("Der Ort darf höchstens 100 Zeichen haben.", "The location may have at most 100 characters."));
            }
        }
        // Die geplante Bearbeitungszeit gibt es nur beim Übungsblatt (30 bis 480 Minuten oder leer).
        if (e.dauerMinuten() != null && e.art() != KalenderArt.UEBUNGSBLATT) {
            throw new IllegalArgumentException(Sprache.t("Die Angaben passen nicht zur Art '" + e.art().getAnzeigename() + "'.",
                    "The details do not match the type '" + e.art().getAnzeigename() + "'."));
        }
        if (!Bearbeitungszeit.gueltig(e.dauerMinuten())) {
            throw new IllegalArgumentException(Bearbeitungszeit.FEHLER);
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
            throw new IllegalArgumentException(Sprache.t("Die Angaben passen nicht zur Art '"
                    + e.art().getAnzeigename() + "'.", "The details do not match the type '" + e.art().getAnzeigename() + "'."));
        }
        switch (typ) {
            case FESTER_TERMIN -> {
                pruefenFesterTermin(e);
                if (e.art().isEinzeltermin()) {
                    pruefenEinzeltermin(e);
                }
            }
            case WOECHENTLICHE_AUFGABE -> pruefenAufgabe(e);
            case EINMALIGE_FRIST -> pruefenFrist(e);
        }
        if (e.modulId() != null) {
            Modul modul = modulRepository.findById(e.modulId())
                    .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Das Modul wurde nicht gefunden.", "The module was not found.")));
            if (!modul.getStudiengang().getId().equals(studiengangId)) {
                throw new IllegalArgumentException(Sprache.t("Das Modul gehört nicht zu diesem Profil.", "The module does not belong to this profile."));
            }
            // Zu einem bestandenen (abgeschlossenen) Modul gibt es keine neuen Einträge; vorhandene bleiben änderbar.
            if (modul.getStatus() == ModulStatus.BESTANDEN && !e.modulId().equals(bisherModulId)) {
                throw new IllegalArgumentException(ModulAuswahl.BEREITS_BESTANDEN);
            }
        }
    }

    private static boolean hatWochentage(KalenderEingabe e) {
        return e.wochentage() != null && !e.wochentage().isEmpty();
    }

    private void pruefenFesterTermin(KalenderEingabe e) {
        if (!hatWochentage(e)) {
            throw new IllegalArgumentException(Sprache.t("Wähle mindestens einen Wochentag.", "Choose at least one weekday."));
        }
        if (e.beginn() == null || e.ende() == null) {
            throw new IllegalArgumentException(Sprache.t("Gib Beginn und Ende an.", "Enter the start and end."));
        }
        zeitenPruefen(e.art(), e.beginn(), e.ende());
        pruefenZeitraum(e);
    }

    /**
     * P7: Das Ende eines festen Termins liegt nach dem Beginn; nur bei der Arbeit darf es davor liegen (Nachtschicht, endet am Folgetag,
     * {@link ArbeitRechnung#endeAmFolgetag}). Ende gleich Beginn ist immer ungültig.
     */
    private static void zeitenPruefen(KalenderArt art, LocalTime beginn, LocalTime ende) {
        if (art == KalenderArt.ARBEIT && ende.equals(beginn)) {
            throw new IllegalArgumentException(ArbeitRechnung.ENDE_GLEICH_BEGINN);
        }
        if (art != KalenderArt.ARBEIT && !ende.isAfter(beginn)) {
            throw new IllegalArgumentException(Sprache.t("Das Ende muss nach dem Beginn liegen.", "The end must be after the start."));
        }
    }

    /** Eine Lerneinheit liegt an genau einem Tag: ein Wochentag, Start- und Enddatum sind derselbe Tag. */
    private static void pruefenEinzeltermin(KalenderEingabe e) {
        if (e.wochentage().size() != 1 || !e.startdatum().equals(e.enddatum())
                || !e.wochentage().contains(e.startdatum().getDayOfWeek())) {
            throw new IllegalArgumentException(LernplanText.EIN_TAG);
        }
    }

    private void pruefenAufgabe(KalenderEingabe e) {
        if (e.verfuegbarWochentag() == null || e.verfuegbarUhrzeit() == null) {
            throw new IllegalArgumentException(Sprache.t("Gib Wochentag und Uhrzeit für 'Verfügbar ab' an.", "Enter the weekday and time for 'Available from'."));
        }
        boolean fristTeil = e.fristWochentag() != null || e.fristUhrzeit() != null;
        if (e.art() == KalenderArt.FOLIEN && fristTeil) {
            throw new IllegalArgumentException(Sprache.t("Folien haben keine Frist.", "Slides have no deadline."));
        }
        if (fristTeil && (e.fristWochentag() == null || e.fristUhrzeit() == null)) {
            throw new IllegalArgumentException(Sprache.t("Eine Frist braucht Wochentag und Uhrzeit.", "A deadline needs a weekday and a time."));
        }
        pruefenZeitraum(e);
    }

    private void pruefenZeitraum(KalenderEingabe e) {
        if (e.startdatum() == null) {
            throw new IllegalArgumentException(Sprache.t("Gib ein Startdatum an.", "Enter a start date."));
        }
        pruefenDatum(e.startdatum());
        if (e.enddatum() != null) {
            pruefenDatum(e.enddatum());
            if (e.enddatum().isBefore(e.startdatum())) {
                throw new IllegalArgumentException(Sprache.t("Das Enddatum darf nicht vor dem Startdatum liegen.", "The end date must not be before the start date."));
            }
        }
    }

    /**
     * Einmalige Aufgabe oder Frist: Frist (Datum und Uhrzeit) ist Pflicht; "Verfügbar ab" (Datum und Uhrzeit) ist
     * optional, darf aber nicht nach der Frist liegen. Eine Aufgabe kann beliebig viele Tage oder Wochen dauern.
     */
    private void pruefenFrist(KalenderEingabe e) {
        if (e.faelligDatum() == null || e.faelligUhrzeit() == null) {
            throw new IllegalArgumentException(Sprache.t("Gib Datum und Uhrzeit für die Frist an.", "Enter the date and time for the deadline."));
        }
        pruefenDatum(e.faelligDatum());
        if (e.verfuegbarDatum() == null) {
            if (e.verfuegbarUhrzeit() != null) {
                throw new IllegalArgumentException(Sprache.t("Gib das Datum für 'Verfügbar ab' an.", "Enter the date for 'Available from'."));
            }
            return;
        }
        if (e.verfuegbarUhrzeit() == null) {
            throw new IllegalArgumentException(Sprache.t("Gib die Uhrzeit für 'Verfügbar ab' an.", "Enter the time for 'Available from'."));
        }
        pruefenDatum(e.verfuegbarDatum());
        if (LocalDateTime.of(e.faelligDatum(), e.faelligUhrzeit())
                .isBefore(LocalDateTime.of(e.verfuegbarDatum(), e.verfuegbarUhrzeit()))) {
            throw new IllegalArgumentException(Sprache.t("Die Frist darf nicht vor 'Verfügbar ab' liegen.", "The deadline must not be before 'Available from'."));
        }
    }

    private static void pruefenDatum(LocalDate datum) {
        if (datum.isBefore(FRUEHESTES_DATUM) || datum.isAfter(SPAETESTES_DATUM)) {
            throw new IllegalArgumentException(Sprache.t("Das Datum ist ungültig.", "The date is invalid."));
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
        eintrag.setDauerMinuten(e.dauerMinuten());
    }

    // ---------- Termine im Zeitraum ----------

    /** Eine Klausur (frisch aus dem Versuch gelesen) für das Infofeld im Kalender; leer, wenn es sie nicht gibt. */
    @Transactional(readOnly = true)
    public java.util.Optional<KalenderTermin> klausurTermin(Long studiengangId, Long versuchId) {
        List<KalenderTermin> alle = new ArrayList<>();
        klausurTermine(modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId), FRUEHESTES_DATUM, SPAETESTES_DATUM, alle);
        return alle.stream().filter(t -> versuchId.equals(t.klausur().versuchId())).findFirst();
    }

    /**
     * Die Termine eines Tages für die Tagesliste: Fristen und Klausuren mit Dringlichkeit HEUTE oder MORGEN stehen
     * zuerst, dann nach Beginn.
     */
    @Transactional(readOnly = true)
    public List<KalenderTermin> termineAmTagSortiert(Long studiengangId, LocalDate tag) {
        return sortiertFuerTagesliste(termineAmTag(studiengangId, tag), jetzt());
    }

    private static List<KalenderTermin> sortiertFuerTagesliste(List<KalenderTermin> termine, LocalDateTime jetzt) {
        List<KalenderTermin> liste = new ArrayList<>(termine);
        // Unabhängig vom Erledigt-Status: Ein Klick auf den Kreis verschiebt den Eintrag nicht.
        liste.sort(Comparator.comparingInt((KalenderTermin t) -> {
                    FristDringlichkeit.Frist f = FristDringlichkeit.von(t, jetzt);
                    return f != null && f.dringend() ? 0 : 1;
                }).thenComparing(KalenderTermin::start));
        return liste;
    }

    /** Jetzt (Datum und Uhrzeit) laut Clock, für "Anstehend". */
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.SUPPORTS) // nur die Uhr lesen: keine Transaktion nötig
    public LocalDateTime jetzt() {
        return LocalDateTime.now(uhr);
    }

    /** "Heute": alle Einträge eines Tages (feste Termine, Aufgaben und Fristen, Klausuren), ganztägige zuerst. */
    @Transactional(readOnly = true)
    public List<TagesZeilen.TagesZeile> tagesZeilen(Long studiengangId, LocalDate tag) {
        return TagesZeilen.fuerTag(termineImZeitraum(studiengangId, tag, tag), tag, jetzt());
    }

    /** Die überfälligen Lerneinheiten und Übungsblätter für die Karte "Heute" ({@link TagesZeilen#ueberfaellige}). */
    @Transactional(readOnly = true)
    public List<TagesZeilen.TagesZeile> ueberfaelligeZeilen(Long studiengangId) {
        LocalDateTime jetzt = jetzt();
        return TagesZeilen.ueberfaellige(termineImZeitraum(studiengangId, jetzt.toLocalDate().minusDays(TagesZeilen.UEBERFAELLIG_RUECKBLICK_TAGE),
                jetzt.toLocalDate()), jetzt);
    }

    /**
     * "Anstehend": die kommenden Einträge ab {@code ab} (heute ab der Uhrzeit, ganztägige von heute zählen mit),
     * höchstens {@code tage} Tage voraus und {@code limit} Einträge, nach Datum und Uhrzeit sortiert.
     */
    @Transactional(readOnly = true)
    public List<TagesZeilen.TagesZeile> anstehend(Long studiengangId, LocalDateTime ab, int tage, int limit) {
        LocalDate von = ab.toLocalDate();
        // Ein Stück in die Vergangenheit, damit überfällige (offene) Aufgaben und Fristen ganz oben stehen können.
        return TagesZeilen.anstehend(termineImZeitraum(studiengangId,
                von.minusDays(TagesZeilen.UEBERFAELLIG_RUECKBLICK_TAGE), von.plusDays(tage)), ab, tage, limit);
    }

    /** Das heutige Datum laut Clock (Startmonat und markierter Tag im Kalender). */
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.SUPPORTS) // nur die Uhr lesen: keine Transaktion nötig
    public LocalDate heute() {
        return LocalDate.now(uhr);
    }

    /** Alle Termine, die den Tag berühren (auch mehrtägige). */
    @Transactional(readOnly = true)
    public List<KalenderTermin> termineAmTag(Long studiengangId, LocalDate tag) {
        return termineImZeitraum(studiengangId, tag, tag);
    }

    /** Termine von heute −30 bis +365 Tage als .ics-Text; Zeitraum und Uhr kommen aus dem Service. */
    @Transactional(readOnly = true)
    public String icsText(Long studiengangId) {
        LocalDate heute = heute();
        return IcsExport.text(termineImZeitraum(studiengangId, heute.minusDays(30), heute.plusDays(365)), jetzt());
    }

    /**
     * Berechnet alle konkreten Termine, die den Zeitraum von..bisEinschliesslich berühren
     * (Datumsvergleich inklusive), sortiert nach Beginn, dann Titel.
     */
    @Transactional(readOnly = true)
    public List<KalenderTermin> termineImZeitraum(Long studiengangId, LocalDate von, LocalDate bisEinschliesslich) {
        return termineImZeitraum(quelle(studiengangId), von, bisEinschliesslich);
    }

    /** P5: die gelesenen Einträge, ihr Zusatz und die Module (für Klausuren) eines Profils; mehrere Zeiträume rechnen aus einem Lesen. */
    private record Quelle(List<Kalendereintrag> eintraege, Zusatz zusatz, List<Modul> module, List<BewerbungZeile> bewerbungen) { }

    /** Runde 15 (Karriere): Bewerbungsfristen und Gespräche, als Feld, damit der Konstruktor gleich bleibt (kein Test baut den Dienst selbst). */
    @org.springframework.beans.factory.annotation.Autowired
    private de.studienplaner.repository.BewerbungRepository bewerbungRepository;

    private Quelle quelle(Long studiengangId) {
        List<Kalendereintrag> eintraege = repository.findByStudiengangId(studiengangId);
        // Querverbindung nur bei sichtbarem Bereich Karriere (Block E)
        List<BewerbungZeile> bewerbungen = AppBereiche.sichtbar(Navigationsziel.BEWERBUNGEN)
                ? bewerbungRepository.findByStudiengangId(studiengangId).stream().map(KarriereService::zeile).toList() : List.of();
        return new Quelle(eintraege, zusatzFuer(eintraege), modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId),
                bewerbungen);
    }

    private List<KalenderTermin> termineImZeitraum(Quelle quelle, LocalDate von, LocalDate bisEinschliesslich) {
        List<KalenderTermin> termine = new ArrayList<>();
        for (Kalendereintrag eintrag : quelle.eintraege()) {
            zeitraumTermine(eintrag, von, bisEinschliesslich, termine, quelle.zusatz());
        }
        klausurTermine(quelle.module(), von, bisEinschliesslich, termine);
        termine.addAll(KarriereRegeln.termine(quelle.bewerbungen(), von, bisEinschliesslich));
        termine.sort(Comparator.comparing(KalenderTermin::start)
                .thenComparing(KalenderTermin::titel, String.CASE_INSENSITIVE_ORDER));
        return termine;
    }

    /**
     * P5: Was die Monatsansicht beim Blättern braucht, aus EINEM Lesen der Einträge: die Termine des Rasters ({@code von} bis {@code bis}), die
     * Einträge (Kachelinhalt), die Tagesliste des gewählten Tags ({@link #termineAmTagSortiert}) und "Anstehend" ({@link #anstehend}, ab jetzt).
     */
    public record MonatsDaten(List<KalenderTermin> raster, List<EintragZeile> eintraege, List<KalenderTermin> amTag,
                              List<TagesZeilen.TagesZeile> anstehend) { }

    @Transactional(readOnly = true)
    public MonatsDaten monatsDaten(Long studiengangId, LocalDate von, LocalDate bis, LocalDate tag, int anstehendTage, int anstehendAnzahl) {
        Quelle quelle = quelle(studiengangId);
        LocalDateTime jetzt = jetzt();
        LocalDate ab = jetzt.toLocalDate();
        return new MonatsDaten(termineImZeitraum(quelle, von, bis), zeilen(quelle.eintraege()),
                sortiertFuerTagesliste(termineImZeitraum(quelle, tag, tag), jetzt),
                TagesZeilen.anstehend(termineImZeitraum(quelle, ab.minusDays(TagesZeilen.UEBERFAELLIG_RUECKBLICK_TAGE), ab.plusDays(anstehendTage)),
                        jetzt, anstehendTage, anstehendAnzahl));
    }

    /**
     * Nur die Arbeitstermine (Art ARBEIT) im Zeitraum, mit Job und Status des Vorkommens (KalenderTermin.arbeit).
     * Der Arbeit und der Kalender lesen damit dieselben Daten. P7: Ein Einsatz zählt nur an seinem Starttag (eine Nachtschicht vom
     * Vortag gehört nicht in den Zeitraum).
     */
    @Transactional(readOnly = true)
    public List<KalenderTermin> arbeitTermine(Long studiengangId, LocalDate von, LocalDate bisEinschliesslich) {
        List<KalenderTermin> termine = new ArrayList<>();
        List<Kalendereintrag> eintraege = repository.findByStudiengangIdAndArt(studiengangId, KalenderArt.ARBEIT);
        Zusatz zusatz = zusatzFuer(eintraege);
        for (Kalendereintrag eintrag : eintraege) {
            zeitraumTermine(eintrag, von, bisEinschliesslich, termine, zusatz);
        }
        termine.removeIf(t -> t.start().toLocalDate().isBefore(von));
        termine.sort(Comparator.comparing(KalenderTermin::start)
                .thenComparing(KalenderTermin::titel, String.CASE_INSENSITIVE_ORDER));
        return termine;
    }

    /** Lädt für diese Einträge, welche Vorkommen abgehakt sind, welchen Status die Arbeitstermine haben und welche Ausnahmen es gibt. */
    private Zusatz zusatzFuer(List<Kalendereintrag> eintraege) {
        if (eintraege.isEmpty()) {
            return Zusatz.LEER;
        }
        List<Long> ids = eintraege.stream().map(Kalendereintrag::getId).toList();
        Set<String> erledigt = erledigtRepository.findByEintragIdIn(ids).stream()
                .map(r -> KalenderTermin.schluessel(r.getEintragId(), r.getVorkommenBeginn()))
                .collect(Collectors.toSet());
        Map<String, ArbeitStatusEintrag> status = new HashMap<>();
        for (ArbeitStatusEintrag s : arbeitStatusRepository.findByEintragIdIn(ids)) {
            status.put(s.getEintragId() + "|" + s.getVorkommenDatum(), s);
        }
        Map<String, EinsatzAbweichung> abweichungen = new HashMap<>();
        for (EinsatzAbweichung a : abweichungRepository.findByEintragIdIn(ids)) {
            abweichungen.put(a.getEintragId() + "|" + a.getDatum(), a);
        }
        return new Zusatz(erledigt, status, abweichungen, Zusatz.verschobeneVon(abweichungen.values()));
    }

    private void zeitraumTermine(Kalendereintrag eintrag, LocalDate von, LocalDate bis, List<KalenderTermin> termine,
                                 Zusatz zusatz) {
        zeitraumTermine(eintrag, von, bis, termine, zusatz, true);
    }

    /**
     * Die Vorkommen eines Eintrags im Zeitraum. Mit {@code verschiebungen} stehen verschobene Vorkommen an ihrem neuen Tag (auch
     * wenn ihr ursprünglicher Tag außerhalb des Zeitraums liegt) und nicht mehr am ursprünglichen; ohne stehen alle an ihrem
     * ursprünglichen Tag.
     */
    private void zeitraumTermine(Kalendereintrag eintrag, LocalDate von, LocalDate bis, List<KalenderTermin> termine,
                                 Zusatz zusatz, boolean verschiebungen) {
        switch (eintrag.getTyp()) {
            case FESTER_TERMIN -> festeTermine(eintrag, von, bis, termine, zusatz, verschiebungen);
            case WOECHENTLICHE_AUFGABE -> aufgabenTermine(eintrag, von, bis, termine, zusatz, verschiebungen);
            case EINMALIGE_FRIST -> fristTermin(eintrag, von, bis, termine, zusatz);
        }
        if (verschiebungen && eintrag.getTyp() != KalenderTyp.EINMALIGE_FRIST) {
            // Verschobene Vorkommen: am neuen Tag, mit demselben Abstand für den ganzen Zeitraum (mehrtägige Aufgaben).
            for (EinsatzAbweichung a : zusatz.verschoben().getOrDefault(eintrag.getId(), List.of())) {
                KalenderTermin original = eintrag.getTyp() == KalenderTyp.FESTER_TERMIN
                        ? festesVorkommen(eintrag, a.getDatum(), zusatz) : aufgabenVorkommen(eintrag, a.getDatum(), zusatz);
                if (original == null) {
                    continue; // den ursprünglichen Tag gibt es in der Serie nicht (mehr) oder er entfällt
                }
                KalenderTermin verschoben = a.istVerschoben() ? original.verschobenUm(
                        java.time.temporal.ChronoUnit.DAYS.between(a.getDatum(), a.getNeuesDatum())) : original;
                if (eintrag.getTyp() == KalenderTyp.WOECHENTLICHE_AUFGABE && verschoben.ende() != null) {
                    // Die Frist wandert mit "Verfügbar ab" mit, außer sie ist eigens gesetzt (absolutes Datum).
                    LocalDateTime ende = a.getFristDatum() == null ? verschoben.ende()
                            : LocalDateTime.of(a.getFristDatum(), verschoben.ende().toLocalTime());
                    verschoben = verschoben.mitEnde(ende, aufgabenZeitText(verschoben.start(), ende));
                }
                LocalDate letzterTag = (verschoben.ende() == null ? verschoben.start() : verschoben.ende()).toLocalDate();
                if (!verschoben.start().toLocalDate().isAfter(bis) && !letzterTag.isBefore(von)) {
                    termine.add(verschoben);
                }
            }
        }
    }

    /**
     * Klausuren werden bei jedem Aufruf aus den Versuchen gelesen (keine Kopie): jeder Versuch mit Datum, egal
     * mit welchem Ergebnis. Mit Uhrzeit ein fester Termin von 120 Minuten, ohne Uhrzeit ganztägig.
     */
    private void klausurTermine(List<Modul> module, LocalDate von, LocalDate bis, List<KalenderTermin> ergebnis) {
        for (Modul modul : module) {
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
                KalenderTermin.KlausurInfo info = new KalenderTermin.KlausurInfo(v.getId(), Sprache.englisch() ? "Exam date " + v.getTermin() : v.getTermin() + ". Termin",
                        FehlversuchService.versuchNummer(modul, v), modul.getMaxVersuche(), v.getErgebnis(), ganztaegig);
                String zeit = ganztaegig ? Sprache.t("ganztägig", "all day") : UHRZEIT.format(start) + "–" + UHRZEIT.format(ende);
                ergebnis.add(new KalenderTermin(-v.getId(), symbol + modul.getName(), KalenderArt.KLAUSUR,
                        KalenderArt.KLAUSUR.getAnzeigename(), ganztaegig ? KalenderTyp.EINMALIGE_FRIST
                        : KalenderTyp.FESTER_TERMIN, modul.getName(), v.getPruefungsort(), start, ende, false,
                        -v.getId(), zeit, info));
            }
        }
    }

    private void festeTermine(Kalendereintrag e, LocalDate von, LocalDate bis, List<KalenderTermin> ergebnis,
                              Zusatz zusatz, boolean verschiebungen) {
        // P7: Eine Nachtschicht vom Vortag ragt in den Zeitraum hinein; Termine, die vor "von" enden, fallen unten heraus.
        LocalDate ab = e.getArt() == KalenderArt.ARBEIT ? von.minusDays(1) : von;
        LocalDate erster = ab.isAfter(e.getStartdatum()) ? ab : e.getStartdatum();
        LocalDate letzter = e.getEnddatum() != null && e.getEnddatum().isBefore(bis) ? e.getEnddatum() : bis;
        for (LocalDate tag = erster; !tag.isAfter(letzter); tag = tag.plusDays(1)) {
            EinsatzAbweichung a = zusatz.abweichungen().get(e.getId() + "|" + tag);
            if (verschiebungen && a != null && a.istVerschoben()) {
                continue; // steht an seinem neuen Tag
            }
            KalenderTermin t = festesVorkommen(e, tag, zusatz);
            if (t != null && !t.ende().toLocalDate().isBefore(von)) {
                ergebnis.add(t);
            }
        }
    }

    /** Das Vorkommen eines festen Termins an seinem ursprünglichen Tag; null, wenn es den Tag nicht gibt oder er entfällt. */
    private KalenderTermin festesVorkommen(Kalendereintrag e, LocalDate tag, Zusatz zusatz) {
        if (tag.isBefore(e.getStartdatum()) || e.getEnddatum() != null && tag.isAfter(e.getEnddatum())
                || !e.getWochentage().contains(tag.getDayOfWeek())) {
            return null;
        }
        // Die Ausnahme dieses Tages (falls es eine gibt) überschreibt nur ihre gesetzten Felder.
        EinsatzAbweichung a = zusatz.abweichungen().get(e.getId() + "|" + tag);
        if (a != null && a.istEntfallen()) {
            return null; // dieses Vorkommen entfällt
        }
        VorkommenZusammenbau.Werte w = VorkommenZusammenbau.zusammenbauen(serienWerte(e), abweichungVon(a));
        boolean arbeit = e.getArt() == KalenderArt.ARBEIT;
        String zeit = arbeit ? ArbeitRechnung.zeitText(w.beginn(), w.ende()) : UHRZEIT.format(w.beginn()) + "–" + UHRZEIT.format(w.ende());
        // Ein ausdrücklich leerer Ort (Ausnahme "") ist kein Ort.
        String ort = w.ort() == null || w.ort().isBlank() ? null : w.ort();
        // P7: Eine Nachtschicht endet am Folgetag; der Kalender zeigt sie am Starttag bis 24:00 und am Folgetag ab 0:00.
        LocalDate endeTag = arbeit && ArbeitRechnung.endeAmFolgetag(w.beginn(), w.ende()) ? tag.plusDays(1) : tag;
        return termin(e, w.titel(), ort, LocalDateTime.of(tag, w.beginn()), LocalDateTime.of(endeTag, w.ende()), false, zeit,
                zusatz);
    }

    private void aufgabenTermine(Kalendereintrag e, LocalDate von, LocalDate bis, List<KalenderTermin> ergebnis,
                                 Zusatz zusatz, boolean verschiebungen) {
        // Ein Termin dauert höchstens 7 Tage; Wochen ab 8 Tage vor "von" können also noch hineinragen.
        LocalDate montag = KalenderNavigation.wochenStart(von.minusDays(8));
        for (; !montag.isAfter(bis); montag = montag.plusWeeks(1)) {
            LocalDate verfuegbar = montag.plusDays(e.getVerfuegbarWochentag().getValue() - 1L);
            EinsatzAbweichung a = zusatz.abweichungen().get(e.getId() + "|" + verfuegbar);
            if (verschiebungen && a != null && (a.istVerschoben() || a.getFristDatum() != null)) {
                continue; // steht an seinem neuen Tag bzw. mit eigener Frist (siehe zeitraumTermine)
            }
            KalenderTermin t = aufgabenVorkommen(e, verfuegbar, zusatz);
            if (t == null) {
                continue;
            }
            LocalDate letzterTag = (t.ende() == null ? t.start() : t.ende()).toLocalDate();
            if (!t.start().toLocalDate().isAfter(bis) && !letzterTag.isBefore(von)) {
                ergebnis.add(t);
            }
        }
    }

    /**
     * Das Vorkommen einer wöchentlichen Aufgabe an seinem ursprünglichen Tag ("Verfügbar ab"); null, wenn es den Tag nicht
     * gibt oder er entfällt. Die Ausnahme dieses Vorkommens (Schlüssel: Tag von "Verfügbar ab") bringt andere Uhrzeiten, einen
     * anderen Titel oder lässt es entfallen.
     */
    private KalenderTermin aufgabenVorkommen(Kalendereintrag e, LocalDate verfuegbar, Zusatz zusatz) {
        boolean mitFrist = e.getFristWochentag() != null;
        if (verfuegbar.getDayOfWeek() != e.getVerfuegbarWochentag() || verfuegbar.isBefore(e.getStartdatum())
                || e.getEnddatum() != null && verfuegbar.isAfter(e.getEnddatum())) {
            return null;
        }
        EinsatzAbweichung a = zusatz.abweichungen().get(e.getId() + "|" + verfuegbar);
        if (a != null && a.istEntfallen()) {
            return null;
        }
        VorkommenZusammenbau.Werte w = VorkommenZusammenbau.zusammenbauen(serienWerte(e), abweichungVon(a));
        LocalDateTime start = LocalDateTime.of(verfuegbar, w.beginn());
        LocalDateTime ende = null;
        if (mitFrist) {
            ende = AufgabenTerminRegeln.serienFrist(e.getVerfuegbarWochentag(), e.getFristWochentag(), verfuegbar,
                    w.beginn(), w.ende());
        }
        return termin(e, w.titel(), e.getOrt(), start, ende, mitFrist, aufgabenZeitText(start, ende), zusatz);
    }

    /** "ab 08:00" bzw. "ab 08:00, Frist So 23:59" (der Wochentag der Frist folgt dem tatsächlichen Datum). */
    private static String aufgabenZeitText(LocalDateTime start, LocalDateTime ende) {
        return Sprache.t("ab ", "from ") + UHRZEIT.format(start)
                + (ende == null ? "" : Sprache.t(", Frist ", ", due ") + kurz(ende.getDayOfWeek()) + " " + UHRZEIT.format(ende));
    }

    private void fristTermin(Kalendereintrag e, LocalDate von, LocalDate bis, List<KalenderTermin> ergebnis,
                             Zusatz zusatz) {
        LocalDateTime frist = LocalDateTime.of(e.abgabeDatum(), e.getFaelligUhrzeit());
        // Mit "Verfügbar ab" dauert die Aufgabe vom Start bis zur Frist, sonst ist nur die Frist ein Zeitpunkt.
        LocalDateTime start = e.getVerfuegbarDatum() == null ? frist
                : LocalDateTime.of(e.getVerfuegbarDatum(), e.getVerfuegbarUhrzeit());
        if (frist.toLocalDate().isBefore(von) || start.toLocalDate().isAfter(bis)) {
            return;
        }
        ergebnis.add(termin(e, e.getTitel(), e.getOrt(), start, frist, true, Sprache.t("Frist ", "Due ") + UHRZEIT.format(frist),
                zusatz));
    }

    /**
     * Der Titel, den Kalender und Listen zeigen: Bei Arbeit ohne eigenen Titel der Name des Job-Profils (ohne Job-Profil
     * "Arbeit"); sonst der Titel des Eintrags.
     */
    private static String anzeigeTitel(Kalendereintrag e) {
        return anzeigeTitel(e, e.getTitel());
    }

    /** Wie oben mit dem Titel des Vorkommens (kann durch eine Ausnahme vom Titel der Serie abweichen). */
    private static String anzeigeTitel(Kalendereintrag e, String titel) {
        boolean leer = titel == null || titel.isBlank();
        if (e.getArt() == KalenderArt.ARBEIT && leer) {
            return e.getJob() == null ? Sprache.t("Arbeit", "Work") : e.getJob().getName();
        }
        return titel;
    }

    private KalenderTermin termin(Kalendereintrag e, String titel, String ort, LocalDateTime start,
                                  LocalDateTime ende, boolean hatFrist, String zeitText, Zusatz zusatz) {
        // Erledigt gilt nur für Aufgaben und Fristen, und nur für genau dieses Vorkommen (Eintrag plus Beginn).
        boolean erledigt = e.getArt().hatErledigtHaken()
                && zusatz.erledigt().contains(KalenderTermin.schluessel(e.getId(), start));
        ArbeitInfo arbeit = null;
        if (e.getArt() == KalenderArt.ARBEIT) {
            Job job = e.getJob();
            boolean gehalt = job != null && job.getVerguetung() == Verguetung.GEHALT;
            // Auch Gehalt-Einsätze haben einen Status (Geplant, Fertig, Krank, Ausgefallen); "kein Eintrag = Geplant".
            ArbeitStatusEintrag gespeichert = zusatz.status().get(e.getId() + "|" + start.toLocalDate());
            ArbeitStatus status = gespeichert == null ? ArbeitStatus.GEPLANT : gespeichert.getStatus();
            StatusDaten daten = gespeichert == null ? StatusDaten.LEER : new StatusDaten(gespeichert.getFertigAm(),
                    gespeichert.getAbgeschicktAm(), gespeichert.getErhaltenAm());
            arbeit = new ArbeitInfo(job == null ? null : job.getId(), job == null ? null : job.getName(), gehalt,
                    status, daten, titel == null ? "" : titel, job == null ? null : job.getWegMinuten());
        }
        return new KalenderTermin(e.getId(), anzeigeTitel(e, titel), e.getArt(), e.getArt().getAnzeigename(),
                e.getTyp(), e.getModul() == null ? null : e.getModul().getName(), ort, start, ende, hatFrist, e.getId(),
                zeitText, null, erledigt, arbeit);
    }

    // ---------- Anzeige ----------

    private EintragZeile zeile(Kalendereintrag e) {
        Set<DayOfWeek> tage = e.getWochentage().isEmpty() ? null : EnumSet.copyOf(e.getWochentage());
        KalenderEingabe eingabe = new KalenderEingabe(e.getArt(), e.getTitel(),
                e.getModul() == null ? null : e.getModul().getId(), e.getKommentar(), e.getOrt(), tage,
                e.getBeginn(), e.getEnde(), e.getStartdatum(), e.getEnddatum(), e.getVerfuegbarWochentag(),
                e.getVerfuegbarUhrzeit(), e.getFristWochentag(), e.getFristUhrzeit(), e.abgabeDatum(),
                e.getFaelligUhrzeit(), e.getVerfuegbarDatum(), e.getDauerMinuten());
        return new EintragZeile(e.getId(), anzeigeTitel(e), e.getArt(), e.getArt().getAnzeigename(),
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
                    + UHRZEIT.format(e.getEnde()) + Sprache.t(", wöchentlich ", ", weekly ") + zeitraumText(e);
            case WOECHENTLICHE_AUFGABE -> Sprache.t("Verfügbar ab ", "Available from ") + kurz(e.getVerfuegbarWochentag())
                    + " " + UHRZEIT.format(e.getVerfuegbarUhrzeit())
                    + (e.getFristWochentag() == null ? "" : Sprache.t(", Frist ", ", due ") + kurz(e.getFristWochentag()) + " "
                    + UHRZEIT.format(e.getFristUhrzeit()))
                    + Sprache.t(", wöchentlich ", ", weekly ") + zeitraumText(e);
            case EINMALIGE_FRIST -> e.getVerfuegbarDatum() == null
                    ? Sprache.t("Fällig ", "Due ") + DATUM.format(e.abgabeDatum()) + " " + UHRZEIT.format(e.getFaelligUhrzeit())
                    : Sprache.t("Verfügbar ab ", "Available from ") + DATUM.format(e.getVerfuegbarDatum()) + " "
                    + UHRZEIT.format(e.getVerfuegbarUhrzeit()) + Sprache.t(", Frist ", ", due ") + DATUM.format(e.abgabeDatum())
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
            case WOECHENTLICHE_AUFGABE -> Sprache.t("ab ", "from ") + UHRZEIT.format(e.getVerfuegbarUhrzeit());
            case EINMALIGE_FRIST -> UHRZEIT.format(e.getFaelligUhrzeit());
        };
    }

    /** Spalte "Frist": "So 23:59" (Übungsblatt), das Fälligkeitsdatum (einmalige Frist), sonst "–". */
    private static String fristText(Kalendereintrag e) {
        return switch (e.getTyp()) {
            case FESTER_TERMIN -> "–";
            case WOECHENTLICHE_AUFGABE -> e.getFristWochentag() == null ? "–"
                    : kurz(e.getFristWochentag()) + " " + UHRZEIT.format(e.getFristUhrzeit());
            case EINMALIGE_FRIST -> DATUM.format(e.abgabeDatum());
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
                .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Das Profil wurde nicht gefunden.", "The profile was not found.")));
        int aktuell = Math.max(1, studiengang.getAktuellesSemester());
        // P2: Obergrenze wie überall Studienverlauf.MAX_SEMESTER (vorher fest 12)
        int bis = Math.min(Studienverlauf.MAX_SEMESTER, Math.max(studiengang.getRegelstudienzeit(), aktuell + 1) + 2);
        bis = Math.max(bis, aktuell);

        // P2: Halbjahr und Zeitraum nur aus SemesterDatum (keine eigene Halbjahr-Rechnung)
        LocalDate heute = LocalDate.now(uhr);
        List<SemesterDatum> ergebnis = new ArrayList<>();
        for (int nummer = 1; nummer <= bis; nummer++) {
            SemesterDatum.Halbjahr h = SemesterDatum.halbjahr(nummer, aktuell, heute);
            SemesterDatum.Zeitraum z = SemesterDatum.zeitraum(nummer, aktuell, heute);
            ergebnis.add(new SemesterDatum(nummer, SemesterName.name(nummer, h), h.winter(), z.von(), z.bis(), nummer == aktuell));
        }
        return ergebnis;
    }

    private static String zeitraumText(Kalendereintrag e) {
        return Sprache.t("ab ", "from ") + DATUM.format(e.getStartdatum())
                + (e.getEnddatum() == null ? Sprache.t(" ohne Ende", " with no end") : Sprache.t(" bis ", " until ") + DATUM.format(e.getEnddatum()));
    }

    /** "Mo", "Di", ... */
    private static String kurz(DayOfWeek tag) {
        return KalenderText.kurz(tag);
    }
}
