package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Wertung;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Voraussetzungsgruppe;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.ModulbereichRepository;
import de.studienplaner.repository.StudiengangRepository;
import de.studienplaner.repository.VersuchRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Anlegen, Ändern, Löschen und Abrufen der Module eines Studiengangs,
 * dazu Einplanen, Ausplanen, Ergebnisse, Korrektur und Löschen einzelner Prüfungsversuche.
 * <p>
 * {@code @Transactional} an der Klasse gilt für alle öffentlichen Methoden: Jede läuft
 * in einer eigenen Transaktion. Darin dürfen wir LAZY-Beziehungen lesen (z. B. den
 * Namen des Modulbereichs) und geben der UI nur fertige ModulZeilen zurück.
 */
@Service
@Transactional
public class ModulService {

    private static final java.time.format.DateTimeFormatter DATUM =
            java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy");

    // Reihenfolge der Versuche: ohne Semester zuerst, dann nach Semester, dann nach Id.
    // Gleiche Regel wie @OrderBy in Modul.versuche; hier als Comparator für Listen im Speicher.
    static final Comparator<Versuch> VERSUCH_REIHENFOLGE =
            Comparator.comparing(Versuch::getSemester, Comparator.nullsFirst(Comparator.<Integer>naturalOrder()))
                    .thenComparing(Versuch::getTermin)
                    .thenComparing(Versuch::getId, Comparator.nullsLast(Comparator.<Long>naturalOrder()));

    private final StudiengangRepository studiengangRepository;
    private final ModulbereichRepository modulbereichRepository;
    private final ModulRepository modulRepository;
    private final VersuchRepository versuchRepository;
    private final KalendereintragRepository kalenderRepository;
    // Wiederverwendet: erstelleModul() übernimmt maxVersuche aus Studiengang.erlaubteVersuche.
    private final FehlversuchService fehlversuchService;
    // "Heute" kommt aus einer Clock (Tests setzen eine feste); ohne Bean gilt die Systemuhr.
    private final Clock uhr;
    // P3: Aufräumen beim Löschen (offene Lerneinheiten, Lern-Plan, To-dos)
    private final de.studienplaner.repository.AufgabeErledigtRepository erledigtRepository;
    private final de.studienplaner.repository.EinsatzAbweichungRepository abweichungRepository;
    private final de.studienplaner.repository.LernplanModulRepository lernplanModulRepository;
    private final de.studienplaner.repository.ToDoRepository toDoRepository;
    private final de.studienplaner.repository.NotizRepository notizRepository; // P6: auch Notizen verlieren den Verweis
    // Runde 16: Materialplan und Import-Regeln gehen mit, Karteikarten und Ziele verlieren den Verweis
    private final ObjectProvider<MaterialplanService> materialplan; // Provider, weil MaterialplanService über LernplanService ModulService braucht
    private final de.studienplaner.repository.KarteikarteRepository karteikarteRepository;
    private final de.studienplaner.repository.ZielRepository zielRepository;
    private final de.studienplaner.repository.ImportRegelRepository importRegelRepository;

    public ModulService(StudiengangRepository studiengangRepository,
                        ModulbereichRepository modulbereichRepository,
                        ModulRepository modulRepository,
                        VersuchRepository versuchRepository,
                        KalendereintragRepository kalenderRepository,
                        FehlversuchService fehlversuchService,
                        ObjectProvider<Clock> uhr,
                        de.studienplaner.repository.AufgabeErledigtRepository erledigtRepository,
                        de.studienplaner.repository.EinsatzAbweichungRepository abweichungRepository,
                        de.studienplaner.repository.LernplanModulRepository lernplanModulRepository,
                        de.studienplaner.repository.ToDoRepository toDoRepository,
                        de.studienplaner.repository.NotizRepository notizRepository,
                        ObjectProvider<MaterialplanService> materialplan,
                        de.studienplaner.repository.KarteikarteRepository karteikarteRepository,
                        de.studienplaner.repository.ZielRepository zielRepository,
                        de.studienplaner.repository.ImportRegelRepository importRegelRepository) {
        this.notizRepository = notizRepository;
        this.materialplan = materialplan;
        this.karteikarteRepository = karteikarteRepository;
        this.zielRepository = zielRepository;
        this.importRegelRepository = importRegelRepository;
        this.erledigtRepository = erledigtRepository;
        this.abweichungRepository = abweichungRepository;
        this.lernplanModulRepository = lernplanModulRepository;
        this.toDoRepository = toDoRepository;
        this.studiengangRepository = studiengangRepository;
        this.modulbereichRepository = modulbereichRepository;
        this.modulRepository = modulRepository;
        this.versuchRepository = versuchRepository;
        this.kalenderRepository = kalenderRepository;
        this.fehlversuchService = fehlversuchService;
        this.uhr = uhr.getIfAvailable(Clock::systemDefaultZone);
    }

    /** Der Name eines Fachsemesters des Moduls in Meldungen ("S3 WiSe 26/27"), aus dem aktuellen Semester des Profils und der Uhr. */
    private static final String SCHON_EINGEPLANT = Sprache.t("Das Modul ist in diesem Semester schon eingeplant.", "The module is already scheduled in this semester.");

    private String semName(Modul modul, int semester) {
        return SemesterName.name(semester, modul.getStudiengang().getAktuellesSemester(), heute());
    }

    /** Das heutige Datum laut Clock. */
    LocalDate heute() {
        return LocalDate.now(uhr);
    }

    /** Alle Module eines Studiengangs, sortiert nach Regelsemester (ohne Angabe am Ende), dann Name. */
    public List<ModulZeile> alleModule(Long studiengangId) {
        return zeilen(modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId));
    }

    /** P5: die Zeilen schon geladener Module (der Klausur-Planer liest die Module einmal). */
    List<ModulZeile> zeilen(List<Modul> module) {
        return module.stream().map(this::zeile).toList();
    }

    /**
     * Die Modulliste in der Standardreihenfolge ({@link ModulReihenfolge}): nach Bereich (Reihenfolge der Modulbereiche), dann nach
     * empfohlenem Semester, dann nach Name.
     */
    @Transactional(readOnly = true)
    public List<ModulZeile> modulListe(Long studiengangId) {
        List<Long> bereiche = BereichsReihenfolge.sortiert(modulbereichRepository.findByStudiengangId(studiengangId))
                .stream().map(Modulbereich::getId).toList();
        return alleModule(studiengangId).stream().sorted(ModulReihenfolge.komparator(bereiche)).toList();
    }

    /** Runde 13 (P4): Filter „Dieses Semester“ der Modulseite: nur Module mit einem Versuch im aktuellen Semester ({@link #imSemester}). */
    @Transactional(readOnly = true)
    public List<ModulZeile> modulListe(Long studiengangId, boolean nurDiesesSemester) {
        List<ModulZeile> alle = modulListe(studiengangId);
        if (!nurDiesesSemester) {
            return alle;
        }
        int aktuell = Math.max(1, studiengangRepository.findById(studiengangId).map(Studiengang::getAktuellesSemester).orElse(1));
        java.util.Set<Long> ids = modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId).stream()
                .filter(m -> imSemester(m, aktuell)).map(Modul::getId).collect(java.util.stream.Collectors.toSet());
        return alle.stream().filter(z -> ids.contains(z.id())).toList();
    }

    /** Runde 13 (P4): Die eine Regel für „Dieses Semester“ (Filter der Modulseite, Box im Menü): das Modul hat einen Versuch in diesem Semester. */
    static boolean imSemester(Modul modul, int semester) {
        return modul.getVersuche().stream().anyMatch(v -> v.getSemester() != null && v.getSemester() == semester);
    }

    /**
     * Prüft die Eingaben und legt ein Modul an.
     * Ein nachgetragenes Modul (vor der App bestanden) bekommt sofort einen BESTANDEN-Versuch
     * ohne Semester mit der angegebenen Note.
     *
     * @param regelsemester  Semester laut Studienplan, darf null sein
     * @param modulbereichId darf null sein (Modul ohne Bereich)
     * @param note           nur bei nachgetragen = true, optional (null = "B"); sonst muss sie null sein
     * @param kommentar      nur bei nachgetragen: optionaler Kommentar am BESTANDEN-Versuch
     *                       (höchstens 500 Zeichen), darf null sein
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    public ModulZeile modulAnlegen(Long studiengangId, String name, int creditPoints, Integer regelsemester,
                                   Long modulbereichId, Semesterlage semesterTyp, boolean nachgetragen,
                                   Double note, String kommentar) {
        return modulAnlegen(studiengangId, name, creditPoints, regelsemester, modulbereichId, semesterTyp,
                nachgetragen, note, kommentar, null);
    }

    /** Wie oben, mit der Wertung in der Gesamtnote (null = wie der Bereich). */
    public ModulZeile modulAnlegen(Long studiengangId, String name, int creditPoints, Integer regelsemester,
                                   Long modulbereichId, Semesterlage semesterTyp, boolean nachgetragen,
                                   Double note, String kommentar, Wertung wertung) {
        return modulAnlegen(studiengangId, new ModulEingabe(name, creditPoints, regelsemester, modulbereichId,
                semesterTyp, nachgetragen, note, kommentar, wertung, null, null));
    }

    /**
     * Wie oben mit allen Eingaben in einem Record (auch den weiteren Angaben samt Herkunft). Alle anderen
     * {@code modulAnlegen}-Methoden rufen diese.
     */
    public ModulZeile modulAnlegen(Long studiengangId, ModulEingabe eingabe) {
        String name = eingabe.name();
        int creditPoints = eingabe.creditPoints();
        Integer regelsemester = eingabe.regelsemester();
        Semesterlage semesterTyp = eingabe.semesterTyp();
        boolean nachgetragen = eingabe.nachgetragen();
        Double note = eingabe.note();
        Studiengang studiengang = studiengangLaden(studiengangId);
        // null = es gibt noch kein Modul, das bei der Namensprüfung ausgenommen werden müsste.
        String bereinigterName = pruefen(studiengang, null, name, creditPoints, regelsemester, semesterTyp);
        ModulInfo info = infoPruefen(studiengang, null, creditPoints, eingabe.info() == null ? ModulInfo.LEER : eingabe.info());
        Modulbereich bereich = bereichLaden(eingabe.modulbereichId(), studiengang);
        pruefeNoteZumNachtragen(nachgetragen, note);
        String text = bereinigterKommentar(eingabe.kommentar());
        if (text != null && !nachgetragen) {
            throw new IllegalArgumentException(Sprache.t("Einen Kommentar beim Anlegen gibt es nur bei nachgetragenen Modulen.", "A comment on creation exists only for modules added retroactively."));
        }

        // Vorhandene Logik nutzen: setzt maxVersuche und beide Seiten der Beziehungen.
        Modul modul = fehlversuchService.erstelleModul(studiengang, bereinigterName, creditPoints,
                regelsemester, bereich);
        modul.setSemesterTyp(semesterTyp);
        modul.setNachgetragen(nachgetragen);
        modul.setWertung(eingabe.wertung());
        infoUebernehmen(modul, info, eingabe.herkunft());
        voraussetzungenUebernehmen(studiengang, modul, eingabe.voraussetzungen());
        if (nachgetragen) {
            // Bestanden vor der App: ein Versuch ohne Semester. Status BESTANDEN ergibt sich daraus.
            Versuch bestanden = new Versuch(null);
            bestanden.setErgebnis(Versuchsergebnis.BESTANDEN);
            bestanden.setNote(note);
            bestanden.setKommentar(text);
            modul.addVersuch(bestanden);
        }

        // save() schreibt sofort in die DB, danach hat das Modul seine id.
        return zeile(modulRepository.save(modul));
    }

    /** Wie oben, ohne Kommentar (für alle Aufrufe, die keinen brauchen). */
    public ModulZeile modulAnlegen(Long studiengangId, String name, int creditPoints, Integer regelsemester,
                                   Long modulbereichId, Semesterlage semesterTyp, boolean nachgetragen,
                                   Double note) {
        return modulAnlegen(studiengangId, name, creditPoints, regelsemester, modulbereichId, semesterTyp,
                nachgetragen, note, null);
    }

    /**
     * Prüft die Eingaben und ändert Stammdaten eines Moduls.
     * Versuche (Status, Note, Fehlversuche) und maxVersuche bleiben unverändert.
     * Der Haken "nachgetragen" kann nicht geändert werden.
     *
     * @param regelsemester  Semester laut Studienplan, darf null sein
     * @param modulbereichId darf null sein (Zuordnung zum Bereich entfernen)
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    public ModulZeile modulAendern(Long modulId, String name, int creditPoints, Integer regelsemester,
                                   Long modulbereichId, Semesterlage semesterTyp, boolean nachgetragen) {
        return modulAendern(modulId, name, creditPoints, regelsemester, modulbereichId, semesterTyp, nachgetragen,
                modulLaden(modulId).getWertung());
    }

    /** Wie oben, mit der Wertung in der Gesamtnote (null = wie der Bereich). */
    public ModulZeile modulAendern(Long modulId, String name, int creditPoints, Integer regelsemester,
                                   Long modulbereichId, Semesterlage semesterTyp, boolean nachgetragen,
                                   Wertung wertung) {
        // Ohne Angaben (info null): Die weiteren Angaben bleiben unverändert.
        return modulAendern(modulId, new ModulEingabe(name, creditPoints, regelsemester, modulbereichId, semesterTyp,
                nachgetragen, null, null, wertung, null, null));
    }

    /**
     * Wie oben mit allen Eingaben in einem Record; {@code eingabe.info()} null lässt die weiteren Angaben unverändert.
     * Note und Kommentar der Eingabe gelten nur beim Anlegen.
     */
    public ModulZeile modulAendern(Long modulId, ModulEingabe eingabe) {
        String name = eingabe.name();
        int creditPoints = eingabe.creditPoints();
        Integer regelsemester = eingabe.regelsemester();
        Semesterlage semesterTyp = eingabe.semesterTyp();
        boolean nachgetragen = eingabe.nachgetragen();
        Modul modul = modulLaden(modulId);
        // Ein nachgetragenes Modul hat einen BESTANDEN-Versuch ohne Semester. Den Haken
        // umzuschalten würde die Versuche widersprüchlich machen, deshalb ist er fest.
        if (nachgetragen != modul.isNachgetragen()) {
            throw new IllegalArgumentException(Sprache.t("Der Haken 'nachgetragen' kann nicht geändert werden. "
                    + "Bitte das Modul löschen und neu anlegen.", "The 'added retroactively' checkbox cannot be changed. "
                    + "Please delete the module and create it again."));
        }
        Studiengang studiengang = modul.getStudiengang();
        // Das Modul selbst ausnehmen, sonst wäre sein eigener Name "schon vergeben".
        String bereinigterName = pruefen(studiengang, modul, name, creditPoints, regelsemester, semesterTyp);
        Modulbereich neuerBereich = bereichLaden(eingabe.modulbereichId(), studiengang);
        ModulInfo alteInfo = ModulInfo.von(modul);
        ModulInfo neueInfo = infoPruefen(studiengang, modul, creditPoints, eingabe.info() == null ? alteInfo : eingabe.info());
        Semesterlage alteLage = modul.getSemesterTyp();

        modul.setName(bereinigterName);
        modul.setCreditPoints(creditPoints);
        modul.setRegelsemester(regelsemester);
        modul.setSemesterTyp(semesterTyp);
        modul.setWertung(eingabe.wertung());
        bereichWechseln(modul, neuerBereich);
        infoUebernehmen(modul, neueInfo, alteInfo, alteLage, eingabe.herkunft());
        voraussetzungenUebernehmen(studiengang, modul, eingabe.voraussetzungen());

        return zeile(modulRepository.save(modul));
    }

    /** Alle Module eines Profils, wie der Import sie braucht (Felder, Versuche, Voraussetzungen), im Service gelesen. */
    @Transactional(readOnly = true)
    public List<ModulBestand> bestandVon(Long studiengangId) {
        List<ModulBestand> liste = new java.util.ArrayList<>();
        for (Modul modul : modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId)) {
            Map<ModulFeld, Herkunft> herkunft = new EnumMap<>(ModulFeld.class);
            modul.getHerkunft().forEach((feld, quelle) -> {
                try {
                    herkunft.put(ModulFeld.valueOf(feld), Herkunft.valueOf(quelle));
                } catch (IllegalArgumentException unbekannt) {
                    // ignorieren
                }
            });
            int bestandene = (int) modul.getVersuche().stream().filter(v -> v.getErgebnis() == Versuchsergebnis.BESTANDEN).count();
            int geplant = (int) modul.getVersuche().stream().filter(v -> v.getSemester() != null).count();
            liste.add(new ModulBestand(modul.getId(), modul.getKuerzel(), modul.getName(), modul.getCreditPoints(),
                    modul.getRegelsemester(), modul.getModulbereich() == null ? null : modul.getModulbereich().getId(),
                    modul.getSemesterTyp(), modul.isNachgetragen(), modul.getVersuche().size(), bestandene, geplant,
                    !modul.getVoraussetzungen().isEmpty() || modul.getVoraussetzungMindestCp() != null, ModulInfo.von(modul), herkunft,
                    modul.getWertung()));
        }
        return liste;
    }

    /** Wie viele Kalendereinträge des Profils einen Modulbezug haben (sie verlieren ihn, wenn das Modul gelöscht wird). */
    @Transactional(readOnly = true)
    public int kalenderMitModulbezug(Long studiengangId) {
        return (int) kalenderRepository.findByStudiengangId(studiengangId).stream().filter(e -> e.getModul() != null).count();
    }

    /** Trägt ein Modul ohne Versuch als bestanden nach (Versuch ohne Semester, Note null = "B"), wie beim Anlegen eines nachgetragenen Moduls. */
    public void versuchNachtragen(Long modulId, Double note) {
        Modul modul = modulLaden(modulId);
        if (!modul.getVersuche().isEmpty()) {
            throw new IllegalArgumentException(Sprache.t("Das Modul hat schon Versuche.", "The module already has attempts."));
        }
        pruefeNoteZumNachtragen(true, note);
        Versuch bestanden = new Versuch(null);
        bestanden.setErgebnis(Versuchsergebnis.BESTANDEN);
        bestanden.setNote(note);
        modul.addVersuch(bestanden);
        modul.setNachgetragen(true);
    }

    /** Alle weiteren Angaben eines Moduls samt Herkunft je Feld (im Service gelesen, kein LAZY in der Oberfläche). */
    @Transactional(readOnly = true)
    public ModulDetail detail(Long modulId) {
        Modul modul = modulLaden(modulId);
        Map<ModulFeld, Herkunft> herkunft = new EnumMap<>(ModulFeld.class);
        modul.getHerkunft().forEach((feld, quelle) -> {
            try {
                herkunft.put(ModulFeld.valueOf(feld), Herkunft.valueOf(quelle));
            } catch (IllegalArgumentException unbekannt) {
                // ein unbekannter Eintrag (z. B. aus einer neueren Version) wird ignoriert
            }
        });
        return new ModulDetail(modul.getId(), modul.getSemesterTyp(), ModulInfo.von(modul), herkunft,
                voraussetzungenDetail(modul));
    }

    // ---------- Verbindliche Voraussetzungen ----------

    /** Ersetzt die Voraussetzungen des Moduls (null = unverändert). Die Regeln stehen in {@link Voraussetzungen}. */
    private void voraussetzungenUebernehmen(Studiengang studiengang, Modul modul, VoraussetzungenEingabe eingabe) {
        if (eingabe == null) {
            return;
        }
        List<List<Long>> gruppen = Voraussetzungen.bereinigt(eingabe.gruppen());
        Map<Long, Modul> profilModule = new java.util.HashMap<>();
        for (Modul m : studiengang.getModule()) {
            if (m.getId() != null) {
                profilModule.put(m.getId(), m);
            }
        }
        Voraussetzungen.pruefen(modul.getId(), gruppen, eingabe.mindestCp(), profilModule.keySet());
        modul.getVoraussetzungen().clear();
        int nummer = 1;
        for (List<Long> ids : gruppen) {
            modul.getVoraussetzungen().add(new Voraussetzungsgruppe(modul, nummer++,
                    ids.stream().map(profilModule::get).toList()));
        }
        modul.setVoraussetzungMindestCp(eingabe.mindestCp());
    }

    private static VoraussetzungenDetail voraussetzungenDetail(Modul modul) {
        List<List<VoraussetzungenDetail.Ziel>> gruppen = modul.getVoraussetzungen().stream()
                .map(g -> g.getZiele().stream()
                        .map(z -> new VoraussetzungenDetail.Ziel(z.getId(), z.getName(), z.getKuerzel())).toList())
                .filter(liste -> !liste.isEmpty()).toList();
        return new VoraussetzungenDetail(gruppen, modul.getVoraussetzungMindestCp());
    }

    /** Alle Module des Profils als mögliche Voraussetzung (Auswahl im Formular; das Modul selbst filtert die Oberfläche). */
    @Transactional(readOnly = true)
    public List<VoraussetzungenDetail.Ziel> voraussetzungsKandidaten(Long studiengangId) {
        return modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId).stream()
                .map(m -> new VoraussetzungenDetail.Ziel(m.getId(), m.getName(), m.getKuerzel())).toList();
    }

    /** Die Namen der Module, die dieses Modul als Voraussetzung haben (für die Rückfrage beim Löschen). */
    @Transactional(readOnly = true)
    public List<String> voraussetzungFuer(Long modulId) {
        Modul modul = modulLaden(modulId);
        return modul.getStudiengang().getModule().stream()
                .filter(m -> m != modul && m.getVoraussetzungen().stream()
                        .anyMatch(g -> g.getZiele().stream().anyMatch(z -> modulId.equals(z.getId()))))
                .map(Modul::getName).sorted().toList();
    }

    /**
     * Würden diese Voraussetzungen einen Kreis bilden (A braucht B, B braucht A)? Nur zur Meldung im Formular; Kreise
     * werden nie abgelehnt.
     *
     * @param modulId das bearbeitete Modul; null = ein neues (kann keinen Kreis bilden)
     */
    @Transactional(readOnly = true)
    public boolean voraussetzungsKreis(Long studiengangId, Long modulId, List<List<Long>> gruppen) {
        Map<Long, java.util.Set<Long>> graph = new java.util.HashMap<>();
        for (Modul m : modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId)) {
            java.util.Set<Long> ziele = new java.util.HashSet<>();
            m.getVoraussetzungen().forEach(g -> g.getZiele().forEach(z -> ziele.add(z.getId())));
            graph.put(m.getId(), ziele);
        }
        return Voraussetzungen.bildetKreis(modulId, Voraussetzungen.bereinigt(gruppen).stream().flatMap(List::stream).toList(),
                graph);
    }

    /** Bereinigt und prüft die weiteren Angaben, auch die Eindeutigkeit des Kürzels im Profil. */
    private ModulInfo infoPruefen(Studiengang studiengang, Modul ausgenommen, int creditPoints, ModulInfo roh) {
        ModulInfo info = ModulInfoRegeln.bereinigt(roh);
        ModulInfoRegeln.pruefen(info, creditPoints); // unmögliche Zahlen werden nicht gespeichert (ModulPlausibilitaet)
        if (info.kuerzel() != null) {
            for (Modul vorhanden : studiengang.getModule()) {
                if (ausgenommen != null && Objects.equals(vorhanden.getId(), ausgenommen.getId())) {
                    continue;
                }
                if (Kuerzel.gleich(vorhanden.getKuerzel(), info.kuerzel())) {
                    throw new IllegalArgumentException(Kuerzel.doppeltMeldung(info.kuerzel()));
                }
            }
        }
        return info;
    }

    /** Beim Anlegen: Alle gesetzten Felder bekommen ihre Herkunft (MANUELL oder die vorgeschlagene). */
    private void infoUebernehmen(Modul modul, ModulInfo info, Map<ModulFeld, Herkunft> vorschlaege) {
        infoUebernehmen(modul, info, ModulInfo.LEER, Semesterlage.UNBEKANNT, vorschlaege);
    }

    /** Schreibt die Angaben ins Modul und führt die Herkunft nach (nur geänderte Felder werden MANUELL). */
    private void infoUebernehmen(Modul modul, ModulInfo neu, ModulInfo alt, Semesterlage alteLage,
                                 Map<ModulFeld, Herkunft> vorschlaege) {
        Map<ModulFeld, Herkunft> alteHerkunft = new EnumMap<>(ModulFeld.class);
        modul.getHerkunft().forEach((feld, quelle) -> {
            try {
                alteHerkunft.put(ModulFeld.valueOf(feld), Herkunft.valueOf(quelle));
            } catch (IllegalArgumentException unbekannt) {
                // ignorieren
            }
        });
        Map<ModulFeld, Herkunft> neueHerkunft = ModulHerkunft.aktualisieren(alt.werte(alteLage),
                neu.werte(modul.getSemesterTyp()), alteHerkunft, vorschlaege);
        modul.setKuerzel(neu.kuerzel());
        modul.setStudienleistung(neu.studienleistung());
        modul.setPruefungsform(neu.pruefungsform());
        modul.setPruefungsformText(neu.pruefungsformText());
        modul.setPruefungMinuten(neu.pruefungMinuten());
        modul.setMuendlichMoeglich(neu.muendlichMoeglich());
        modul.setBenotung(neu.benotung());
        modul.setUebungsCp(neu.uebungsCp());
        modul.setPraesenzStunden(neu.praesenzStunden());
        modul.setSelbststudiumStunden(neu.selbststudiumStunden());
        modul.setEigenerLernaufwandStunden(neu.eigenerLernaufwandStunden());
        modul.getHerkunft().clear();
        neueHerkunft.forEach((feld, quelle) -> modul.getHerkunft().put(feld.name(), quelle.name()));
    }

    /** Setzt nur die Wertung in der Gesamtnote (null = wie der Bereich); alles andere bleibt. */
    public void wertungSetzen(Long modulId, Wertung wertung) {
        modulLaden(modulId).setWertung(wertung);
    }

    /**
     * P3: Die offenen Lerneinheiten des Moduls (einzige Stelle der Regel): ab heute und kein Vorkommen abgehakt. Abgehakte und
     * vergangene sind Verlauf.
     */
    List<de.studienplaner.model.Kalendereintrag> offeneLerneinheiten(Long modulId) {
        LocalDate heute = heute();
        List<de.studienplaner.model.Kalendereintrag> ab = kalenderRepository.findByModulId(modulId).stream()
                .filter(e -> e.getArt() == de.studienplaner.model.KalenderArt.LERNEINHEIT && e.getStartdatum() != null
                        && !e.getStartdatum().isBefore(heute)).toList();
        // P5: die Markierungen aller Kandidaten mit einer Abfrage
        java.util.Set<Long> erledigt = ab.isEmpty() ? java.util.Set.of() : erledigtRepository.findByEintragIdIn(
                ab.stream().map(de.studienplaner.model.Kalendereintrag::getId).toList()).stream()
                .map(de.studienplaner.model.AufgabeErledigt::getEintragId).collect(java.util.stream.Collectors.toSet());
        return ab.stream().filter(e -> !erledigt.contains(e.getId())).toList();
    }

    /** P3: Anzahl für die Lösch-Rückfrage. */
    public int offeneLerneinheitenAnzahl(Long modulId) {
        return offeneLerneinheiten(modulId).size();
    }

    /**
     * Löscht ein Modul endgültig.
     *
     * @throws IllegalArgumentException wenn die Id fehlt oder unbekannt ist
     */
    public void modulLoeschen(Long modulId) {
        Modul modul = modulLaden(modulId);
        Long profilId = modul.getStudiengang().getId();
        // Zuerst der Materialplan (mit seinen offenen Terminen), solange Lerneinheiten und Modulbezug noch stehen; ohne die Bean (schlanke Tests) entfällt der Schritt.
        materialplan.ifAvailable(s -> s.loeschen(modulId));
        // Import-Regeln sind nur eine gelernte Zuordnung und gehen mit; Karteikarten und Ziele sind Inhalte und verlieren nur den Verweis.
        importRegelRepository.deleteAll(importRegelRepository.findByStudiengangId(profilId).stream().filter(r -> modulId.equals(r.getModulId())).toList());
        karteikarteRepository.findByStudiengangId(profilId).stream().filter(k -> modulId.equals(k.getModulId())).forEach(k -> k.setModulId(null));
        zielRepository.findByStudiengangId(profilId).stream().filter(z -> modulId.equals(z.getModulId())).forEach(z -> z.setModulId(null));
        // P3: Offene Lerneinheiten gehen mit (wie KalenderService.eintragLoeschen; Arbeits-Tabellen betreffen Lerneinheiten nicht,
        // abgehakte Vorkommen gibt es bei offenen nicht). Der Lern-Plan vergisst das Modul, To-dos und Notizen verlieren den Verweis.
        for (de.studienplaner.model.Kalendereintrag offen : offeneLerneinheiten(modulId)) {
            abweichungRepository.deleteByEintragId(offen.getId());
            kalenderRepository.delete(offen);
        }
        lernplanModulRepository.deleteAll(lernplanModulRepository.findByModulId(modulId));
        toDoRepository.findByStudiengangId(modul.getStudiengang().getId()).stream().filter(t -> modulId.equals(t.getModulId()))
                .forEach(t -> t.setModulId(null));
        notizRepository.findByStudiengangId(modul.getStudiengang().getId()).stream().filter(n -> modulId.equals(n.getModulId()))
                .forEach(n -> n.setModulId(null));
        // Übrige Kalendereinträge (auch erledigte Lerneinheiten) bleiben bestehen, verlieren aber den Modulbezug.
        kalenderRepository.findByModulId(modulId).forEach(eintrag -> eintrag.setModul(null));
        // Ist das Modul Voraussetzung anderer Module, verschwindet es aus deren Gruppen (leere Gruppen fallen weg).
        for (Modul anderes : modul.getStudiengang().getModule()) {
            if (anderes != modul) {
                anderes.getVoraussetzungen().forEach(g -> g.getZiele().removeIf(z -> modulId.equals(z.getId())));
                anderes.getVoraussetzungen().removeIf(g -> g.getZiele().isEmpty());
            }
        }
        // Erst aus dem Bereich lösen, dann aus dem Studiengang entfernen:
        // orphanRemoval im Studiengang löscht das Modul danach in der DB.
        bereichWechseln(modul, null);
        modul.getStudiengang().removeModul(modul);
    }

    // ---------- Versuche: einplanen, verschieben, ausplanen ----------

    /**
     * Plant einen weiteren Versuch im angegebenen Semester ein (Ergebnis GEPLANT).
     * Ein Modul darf in mehreren VERSCHIEDENEN Semestern eingeplant sein (R1), aber nur so oft,
     * wie noch Versuche übrig sind (R2).
     *
     * @throws IllegalArgumentException wenn das Modul bestanden ist, die Versuche aufgebraucht sind,
     *                                  es in diesem Semester schon eingeplant ist (R1), keine Versuche
     *                                  mehr frei sind (R2) oder das Semester nicht passt
     */
    public ModulZeile einplanen(Long modulId, int semester) {
        return einplanen(modulId, semester, 1);
    }

    /** Wie oben, mit 1. oder 2. Termin im Semester (siehe freieTermine). */
    public ModulZeile einplanen(Long modulId, int semester, int terminNr) {
        Modul modul = modulLaden(modulId);
        pruefeEinplanen(modul, semester, terminNr);
        modul.addVersuch(neuerVersuch(semester, terminNr));
        return zeile(modul);
    }

    /** Neuer Versuch; Termin 1 wird als null gespeichert (null gilt überall als 1). */
    private static Versuch neuerVersuch(Integer semester, int terminNr) {
        Versuch versuch = new Versuch(semester);
        if (semester != null && terminNr == 2) {
            versuch.setTerminNr(2);
        }
        return versuch;
    }

    /**
     * Alle Regeln für "einplanen" an einer Stelle. Genutzt von einplanen() (wirft die Meldung) und
     * von den Auswahllisten (einplanbareModule, einplanbareSemester), die nur passende Einträge zeigen.
     */
    private void pruefeEinplanen(Modul modul, int semester, int terminNr) {
        pruefeEinplanenOhneVoraussetzung(modul, semester, terminNr);
        // Verbindliche Voraussetzungen: Eine unerfüllte Zeile sperrt das Einplanen (L6).
        pruefeVoraussetzungen(modul, semester);
    }

    /** Alle Regeln von pruefeEinplanen außer den verbindlichen Voraussetzungen (die Auswahl zeigt solche Module ausgegraut). */
    private void pruefeEinplanenOhneVoraussetzung(Modul modul, int semester, int terminNr) {
        // Gleiche Regel wie beim Eintragen eines Fehlversuchs, deshalb aus dem FehlversuchService.
        fehlversuchService.pruefeWeitererVersuchMoeglich(modul);
        // R1: Termin im Semester frei? (1. und 2. Termin, siehe freieTermine)
        pruefeTermin(modul, null, semester, terminNr, SCHON_EINGEPLANT, true);
        // R2: Fehlversuche + schon eingeplante + der neue dürfen die erlaubten Versuche nicht überschreiten.
        int moeglich = modul.getMaxVersuche() - modul.getFehlversuche();
        int eingeplant = modul.getGeplanteVersuche().size();
        if (eingeplant + 1 > moeglich) {
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "Only " + moeglich + " attempts are still possible, of which " + eingeplant + " are already scheduled."
                    : "Es sind nur noch " + moeglich + " Versuche möglich, davon sind "
                    + eingeplant + " schon eingeplant.");
        }
        pruefeSemester(modul, semester, terminNr);
    }

    /**
     * Versuchsseite und Planer: die Termine, mit denen sich das Modul in dieses Semester einplanen lässt
     * (alle Regeln von einplanen: freie Termine, Versuche übrig, Paarregel, Semesterlage).
     */
    @Transactional(readOnly = true)
    public List<Integer> einplanbareTermine(Long modulId, int semester) {
        Modul modul = modulLaden(modulId);
        return List.of(1, 2).stream().filter(t -> erlaubt(() -> pruefeEinplanen(modul, semester, t))).toList();
    }

    /** Die Meldung, warum sich das Modul mit diesem Termin nicht in das Semester einplanen lässt (alle Regeln von einplanen), sonst null. */
    @Transactional(readOnly = true)
    public String einplanenFehler(Long modulId, int semester, int terminNr) {
        Modul modul = modulLaden(modulId);
        try {
            pruefeEinplanen(modul, semester, terminNr);
            return null;
        } catch (IllegalArgumentException fehler) {
            return fehler.getMessage();
        }
    }

    /** true, wenn sich in diesem Semester mit irgendeinem Termin einplanen lässt. */
    private boolean einplanbar(Modul modul, int semester) {
        return erlaubt(() -> pruefeEinplanen(modul, semester, 1))
                || erlaubt(() -> pruefeEinplanen(modul, semester, 2));
    }

    /** Wie einplanbar, aber ohne die verbindlichen Voraussetzungen. */
    private boolean einplanbarOhneVoraussetzung(Modul modul, int semester) {
        return erlaubt(() -> pruefeEinplanenOhneVoraussetzung(modul, semester, 1))
                || erlaubt(() -> pruefeEinplanenOhneVoraussetzung(modul, semester, 2));
    }

    // ---------- Verbindliche Voraussetzungen im Planer (L6): unerfüllt = Sperre ----------

    /**
     * Die unerfüllten Teile der Voraussetzungen, wenn das Modul in {@code semester} eingeplant wird (leer = erfüllt). Der Stand
     * des Planers: bestanden zählt immer, eingeplant nur in einem STRENG früheren Semester ({@link Voraussetzungen}).
     */
    static List<Voraussetzungen.Teil> fehlendeVoraussetzungen(Modul modul, int semester) {
        if (modul.getVoraussetzungen().isEmpty() && modul.getVoraussetzungMindestCp() == null) {
            return List.of(); // schneller Weg: die meisten Module haben keine
        }
        List<Voraussetzungen.Gruppe> gruppen = modul.getVoraussetzungen().stream()
                .map(g -> new Voraussetzungen.Gruppe(g.getZiele().stream().map(Modul::getId).toList())).toList();
        return Voraussetzungen.fehlend(gruppen, modul.getVoraussetzungMindestCp(), planerstand(modul.getStudiengang()),
                semester);
    }

    /** Der Stand des Planers für die Voraussetzungen (bestanden, früheste Einplanung, CP, erreichte CP wie in der Statistik). */
    static Voraussetzungen.Planerstand planerstand(Studiengang studiengang) {
        java.util.Set<Long> bestanden = new java.util.HashSet<>();
        Map<Long, Integer> frueh = new java.util.HashMap<>();
        Map<Long, Integer> cp = new java.util.HashMap<>();
        int erreicht = StatistikService.erreichteLp(studiengang); // P2: eine Rechnung für erreichte LP
        for (Modul m : studiengang.getModule()) {
            cp.put(m.getId(), m.getCreditPoints());
            if (m.getStatus() == ModulStatus.BESTANDEN) {
                bestanden.add(m.getId());
            } else {
                m.getGeplanteVersuche().stream().map(Versuch::getSemester).min(Integer::compare)
                        .ifPresent(s -> frueh.put(m.getId(), s));
            }
        }
        return new Voraussetzungen.Planerstand(bestanden, frueh, cp, erreicht);
    }

    /**
     * Anzeigename je Modul in Tabellen, Listen und Kalender: das eigene Kürzel, sonst das berechnete ({@link ModulKuerzel}), sonst der Name.
     * Auswahlen und Dialogtexte nehmen weiter den vollen Namen.
     */
    public Map<Long, String> anzeigeNamen(Long profilId) {
        return ModulKuerzel.anzeigeNamen(bestandVon(profilId).stream().map(m -> kuerzelQuelle(m.id(), m.name(), m.kuerzel(), m.info())).toList());
    }

    /** Runde 13c: was {@link ModulKuerzel} von einem Modul braucht; das eigene Kürzel aus den Modulangaben, sonst das Feld (eine Regel für alle). */
    static ModulKuerzel.Modul kuerzelQuelle(Long id, String name, String feld, ModulInfo info) {
        return new ModulKuerzel.Modul(id, name, info == null || info.kuerzel() == null ? feld : info.kuerzel());
    }

    /** Die Namen für die Texte: Kürzel, sonst Name. */
    private static java.util.function.Function<Long, String> voraussetzungsNamen(Studiengang studiengang) {
        Map<Long, String> namen = new java.util.HashMap<>();
        for (Modul m : studiengang.getModule()) {
            namen.put(m.getId(), m.getKuerzel() == null || m.getKuerzel().isBlank() ? m.getName() : m.getKuerzel());
        }
        return id -> namen.getOrDefault(id, "?");
    }

    /** Wirft die Sperre ("Zuerst musst du A und (B oder C) bestehen."), wenn eine Voraussetzung in diesem Semester fehlt. */
    private static void pruefeVoraussetzungen(Modul modul, int semester) {
        String grund = voraussetzungsSperre(modul, semester);
        if (grund != null) {
            throw new IllegalArgumentException(grund);
        }
    }

    /** Der Grund der Sperre in einfachen Worten oder null. */
    private static String voraussetzungsSperre(Modul modul, int semester) {
        List<Voraussetzungen.Teil> fehlt = fehlendeVoraussetzungen(modul, semester);
        return fehlt.isEmpty() ? null : VoraussetzungText.sperrGrund(fehlt, voraussetzungsNamen(modul.getStudiengang()));
    }

    /** Der Tooltip-Text für ein gesperrtes Modul ("Voraussetzung nicht erfüllt: A und B.") oder null. */
    private static String voraussetzungsTooltip(Modul modul, int semester) {
        List<Voraussetzungen.Teil> fehlt = fehlendeVoraussetzungen(modul, semester);
        return fehlt.isEmpty() ? null : VoraussetzungText.tooltip(fehlt, voraussetzungsNamen(modul.getStudiengang()));
    }

    /**
     * Planer, "Versuch einplanen" in diesem Semester: alle Module, die sich bis auf die verbindlichen Voraussetzungen einplanen
     * lassen. Fehlt eine Voraussetzung, trägt der Eintrag den Grund (die Oberfläche zeigt ihn ausgegraut mit Tooltip).
     */
    @Transactional(readOnly = true)
    public List<EinplanKandidat> einplanKandidaten(Long studiengangId, int semester) {
        return modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId).stream()
                .filter(m -> einplanbarOhneVoraussetzung(m, semester))
                .map(m -> new EinplanKandidat(zeile(m), voraussetzungsTooltip(m, semester)))
                .toList();
    }

    /**
     * Semester-Planer, Schritt 2: alle Module des Profils, die noch nicht bestanden sind, noch Versuche haben und deren Lage zum Semester passt
     * (WiSe/SoSe; "Jedes Semester" und "Unbekannt" passen immer). Fehlt eine verbindliche Voraussetzung, trägt der Eintrag den Grund.
     */
    @Transactional(readOnly = true)
    public List<SemesterplanKandidat> semesterplanKandidaten(Long studiengangId, int semester) {
        List<SemesterplanKandidat> liste = new ArrayList<>();
        for (Modul m : modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId)) {
            if (m.getStatus() == ModulStatus.BESTANDEN || m.isVersucheAufgebraucht()) {
                continue;
            }
            Semesterlage lage = m.getSemesterTyp();
            if (!lage.istUneingeschraenkt() && semesterlage(m, semester) != lage) {
                continue;
            }
            Modulbereich b = m.getModulbereich();
            liste.add(new SemesterplanKandidat(m.getId(), m.getName(), m.getCreditPoints(), m.getRegelsemester(), b == null ? null : b.getName(),
                    b == null ? null : zeile(m).bereichFarbe(), b != null && b.isPflichtbereich(), b != null && b.isWahlFrei(),
                    b == null || b.getPosition() == null ? Integer.MAX_VALUE : b.getPosition(), voraussetzungsTooltip(m, semester)));
        }
        return liste;
    }

    /**
     * Klausurübersicht, "Versuch eintragen": die Module, die sich in irgendeinem Semester (bis auf die Voraussetzungen)
     * einplanen lassen. Ist keines dieser Semester erlaubt, trägt der Eintrag den Grund für das früheste.
     */
    @Transactional(readOnly = true)
    public List<EinplanKandidat> einplanKandidaten(Long studiengangId) {
        List<EinplanKandidat> liste = new ArrayList<>();
        for (Modul m : modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId)) {
            List<Integer> moegliche = semesterZurAuswahl(m).stream().filter(n -> einplanbarOhneVoraussetzung(m, n)).toList();
            if (!moegliche.isEmpty()) {
                boolean frei = moegliche.stream().anyMatch(n -> voraussetzungsSperre(m, n) == null);
                liste.add(new EinplanKandidat(zeile(m), frei ? null : voraussetzungsTooltip(m, moegliche.get(0))));
            }
        }
        return liste;
    }

    /**
     * Welche Termine sind für ein Modul in diesem Semester wählbar (neuer Versuch)?
     * <ul>
     *   <li>Kein Versuch im Semester: 1. und 2. Termin.</li>
     *   <li>Nur ein 1. Termin mit GEPLANT oder NICHT_BESTANDEN: nur der 2. Termin (er darf im Voraus
     *       eingeplant werden).</li>
     *   <li>Nur ein 2. Termin: ist er GEPLANT, ist der 1. Termin wählbar (z. B. nach dem Löschen); hat er
     *       ein Ergebnis, ist nichts mehr wählbar.</li>
     *   <li>Nur ein 1. Termin mit BESTANDEN, oder beide Termine: nichts.</li>
     * </ul>
     */
    @Transactional(readOnly = true)
    public List<Integer> freieTermine(Long modulId, int semester) {
        return freieTermine(modulLaden(modulId), null, semester);
    }

    /** Wie oben; der Versuch "ausgenommen" (beim Ändern) zählt nicht mit. */
    static List<Integer> freieTermine(Modul modul, Versuch ausgenommen, int semester) {
        List<Versuch> andere = versucheImSemester(modul, ausgenommen, semester);
        if (andere.isEmpty()) {
            return List.of(1, 2);
        }
        if (andere.size() == 1) {
            Versuch vorhanden = andere.get(0);
            if (vorhanden.getTermin() == 1 && vorhanden.getErgebnis() != Versuchsergebnis.BESTANDEN) {
                return List.of(2);
            }
            if (vorhanden.getTermin() == 2 && vorhanden.getErgebnis() == Versuchsergebnis.GEPLANT) {
                return List.of(1);
            }
        }
        return List.of();
    }

    private static List<Versuch> versucheImSemester(Modul modul, Versuch ausgenommen, int semester) {
        return modul.getVersuche().stream()
                .filter(v -> v != ausgenommen && v.getSemester() != null && v.getSemester() == semester)
                .toList();
    }

    /**
     * Prüft, ob in diesem Semester der gewünschte Termin für einen neuen (bzw. verschobenen) Versuch
     * frei ist, und wirft sonst die passende Meldung.
     *
     * @param ausgenommen   der Versuch selbst beim Verschieben, sonst null
     * @param bereitsText   Meldung, wenn der gewünschte 1. Termin schon belegt ist
     */
    private void pruefeTermin(Modul modul, Versuch ausgenommen, int semester, int terminNr,
                                     String bereitsText) {
        pruefeTermin(modul, ausgenommen, semester, terminNr, bereitsText, false);
    }

    /**
     * @param ergebnisPrueftSemester true bei Einplanen und Verschieben: Hat der vorhandene 1. Termin schon
     *                               ein Ergebnis, meldet pruefeSemester ("Das Semester muss nach ... liegen")
     */
    private void pruefeTermin(Modul modul, Versuch ausgenommen, int semester, int terminNr,
                                     String bereitsText, boolean ergebnisPrueftSemester) {
        if (terminNr != 1 && terminNr != 2) {
            throw new IllegalArgumentException(Sprache.t("Der Termin muss 1 oder 2 sein.", "The date slot must be 1 or 2."));
        }
        if (freieTermine(modul, ausgenommen, semester).contains(terminNr)) {
            return;
        }
        List<Versuch> andere = versucheImSemester(modul, ausgenommen, semester);
        if (andere.size() >= 2) {
            throw new IllegalArgumentException(Sprache.englisch() ? "Both date slots are taken for " + semName(modul, semester) + "."
                    : "Für " + semName(modul, semester) + " sind beide Termine belegt.");
        }
        Versuch vorhanden = andere.get(0);
        if (vorhanden.getTermin() == 2) {
            if (terminNr == 2) {
                throw new IllegalArgumentException(Sprache.englisch()
                        ? "The 2nd date slot is already entered for " + semName(modul, semester) + ". No further attempt can be added."
                        : "Für " + semName(modul, semester)
                        + " ist schon der 2. Termin eingetragen. Es kann kein weiterer Versuch hinzukommen.");
            }
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "The 2nd date slot is already completed for " + semName(modul, semester) + ". A 1st date slot can no longer be added."
                    : "Für " + semName(modul, semester)
                    + " ist der 2. Termin schon abgeschlossen. Ein 1. Termin kann nicht mehr hinzukommen.");
        }
        if (terminNr == 1) {
            if (ergebnisPrueftSemester && vorhanden.getErgebnis() != Versuchsergebnis.GEPLANT) {
                return;
            }
            throw new IllegalArgumentException(bereitsText);
        }
        throw new IllegalArgumentException(Sprache.englisch()
                ? "The 1st date slot is already passed for " + semName(modul, semester) + ". A 2nd date slot is not needed."
                : "Für " + semName(modul, semester)
                + " ist der 1. Termin schon bestanden. Ein 2. Termin ist nicht nötig.");
    }

    /**
     * Verschiebt den eingeplanten Versuch aus einem bestimmten Semester in ein anderes (R5).
     *
     * @throws IllegalArgumentException wenn im Ausgangssemester nichts eingeplant ist, das Zielsemester
     *                                  schon belegt ist (R1) oder das Semester nicht passt
     */
    public ModulZeile planungVerschieben(Long modulId, int vonSemester, int nachSemester) {
        return planungVerschieben(modulId, vonSemester, nachSemester, 1);
    }

    /** Wie oben; terminNr ist der Termin im Zielsemester (siehe freieTermine). */
    public ModulZeile planungVerschieben(Long modulId, int vonSemester, int nachSemester, int terminNr) {
        Modul modul = modulLaden(modulId);
        Versuch geplant = geplanterVersuchInOderFehler(modul, vonSemester);
        geplantVerschieben(modul, geplant, nachSemester, terminNr);
        return zeile(modul);
    }

    /**
     * Gemeinsamer Kern von planungVerschieben und versuchSemesterAendern für EINGEPLANTE Versuche:
     * anderes Semester bzw. anderer Termin, Termin im Zielsemester frei, nach dem letzten Versuch mit
     * Ergebnis und passend zur Semesterlage (pruefeSemester).
     */
    private void geplantVerschieben(Modul modul, Versuch geplant, int nachSemester, int terminNr) {
        pruefeVerschieben(modul, geplant, nachSemester, terminNr);
        geplant.setSemester(nachSemester);
        geplant.setTerminNr(terminNr == 2 ? 2 : null);
    }

    /** Die Regeln von geplantVerschieben ohne Änderung (auch für die Auswahllisten). */
    private void pruefeVerschieben(Modul modul, Versuch geplant, int nachSemester, int terminNr) {
        if (geplant.getSemester() == nachSemester && geplant.getTermin() == terminNr) {
            throw new IllegalArgumentException(terminNr == 1 ? Sprache.t("Bitte ein anderes Semester wählen.", "Please choose a different semester.")
                    : Sprache.t("Bitte ein anderes Semester oder einen anderen Termin wählen.", "Please choose a different semester or date slot."));
        }
        pruefeTermin(modul, geplant, nachSemester, terminNr, SCHON_EINGEPLANT, true);
        pruefeSemester(modul, nachSemester, terminNr);
        // Auch das Verschieben eines eingeplanten Versuchs achtet auf die verbindlichen Voraussetzungen im Zielsemester.
        pruefeVoraussetzungen(modul, nachSemester);
    }

    /**
     * Ändert das Semester eines Versuchs (Versuchsformular). Setzt den Änderungsvermerk
     * "Semester von 3 auf 4 geändert." (unbekannt = null).
     * <ul>
     *   <li>Eingeplant: Semester Pflicht, gleiche Regeln wie planungVerschieben.</li>
     *   <li>Mit Ergebnis: Semester optional (null = unbekannt); Bereich 1 bis 20, Semesterlage
     *       muss passen, nicht schon von einem anderen Versuch des Moduls belegt.</li>
     * </ul>
     *
     * @throws IllegalArgumentException wenn eine dieser Regeln verletzt ist
     */
    public ModulZeile versuchSemesterAendern(Long versuchId, Integer semester) {
        return versuchSemesterAendern(versuchId, semester, 1);
    }

    /**
     * Wie oben, mit dem Termin im neuen Semester. Bleibt das Semester gleich und ändert sich nur der
     * Termin, gilt versuchTerminAendern. Ohne Semester (unbekannt) gibt es keinen Termin.
     */
    public ModulZeile versuchSemesterAendern(Long versuchId, Integer semester, int terminNr) {
        Versuch versuch = versuchLaden(versuchId);
        Modul modul = versuch.getModul();
        Integer alt = versuch.getSemester();
        if (semester == null) {
            terminNr = 1;
        }
        if (Objects.equals(alt, semester)) {
            if (semester != null && versuch.getTermin() != terminNr) {
                return versuchTerminAendern(versuchId, terminNr);
            }
            throw new IllegalArgumentException(Sprache.t("Das Semester ist unverändert.", "The semester is unchanged."));
        }
        if (versuch.getErgebnis() == Versuchsergebnis.GEPLANT) {
            if (semester == null) {
                throw new IllegalArgumentException(Sprache.t("Ein eingeplanter Versuch braucht ein Semester.", "A scheduled attempt needs a semester."));
            }
            geplantVerschieben(modul, versuch, semester, terminNr);
        } else {
            if (semester != null) {
                pruefeFreiesSemester(modul, versuch, semester, terminNr);
            }
            versuch.setSemester(semester);
            versuch.setTerminNr(semester != null && terminNr == 2 ? 2 : null);
        }
        boolean zweiter = terminNr == 2 && semester != null;
        versuch.setAenderungsvermerk(Sprache.englisch()
                ? "Semester changed from " + semesterAlsText(modul, alt) + " to " + semesterAlsText(modul, semester) + (zweiter ? " (2nd date slot)" : "") + "."
                : "Semester von " + semesterAlsText(modul, alt) + " auf " + semesterAlsText(modul, semester)
                + (zweiter ? " (2. Termin)" : "") + " geändert.");
        return zeile(modul);
    }

    /**
     * Ändert den Termin eines Versuchs im selben Semester (1. <-> 2.), nur wenn der Zieltermin in diesem
     * Semester für das Modul frei ist.
     *
     * @throws IllegalArgumentException ohne Semester, bei unverändertem Termin oder belegtem Zieltermin
     */
    public ModulZeile versuchTerminAendern(Long versuchId, int terminNr) {
        Versuch versuch = versuchLaden(versuchId);
        Modul modul = versuch.getModul();
        if (terminNr != 1 && terminNr != 2) {
            throw new IllegalArgumentException(Sprache.t("Der Termin muss 1 oder 2 sein.", "The date slot must be 1 or 2."));
        }
        if (versuch.getSemester() == null) {
            throw new IllegalArgumentException(Sprache.t("Ohne Semester gibt es keinen Termin.", "Without a semester there is no date slot."));
        }
        if (versuch.getTermin() == terminNr) {
            throw new IllegalArgumentException(Sprache.t("Der Termin ist unverändert.", "The date slot is unchanged."));
        }
        boolean belegt = versucheImSemester(modul, versuch, versuch.getSemester()).stream()
                .anyMatch(v -> v.getTermin() == terminNr);
        if (belegt) {
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "In " + semName(modul, versuch.getSemester()) + " this module already has a date slot " + terminNr + "."
                    : "In " + semName(modul, versuch.getSemester())
                    + " gibt es für dieses Modul schon einen " + terminNr + ". Termin.");
        }
        int alt = versuch.getTermin();
        versuch.setTerminNr(terminNr == 2 ? 2 : null);
        versuch.setAenderungsvermerk(LagenText.vermerkTermin(alt, terminNr));
        return zeile(modul);
    }

    /**
     * Semester für einen Versuch MIT Ergebnis (oder einen nachgetragenen): 1 bis 20, Semesterlage passt,
     * Termin im Semester frei.
     *
     * @param ausgenommen der Versuch selbst (beim Ändern), beim Nachtragen null
     */
    private void pruefeFreiesSemester(Modul modul, Versuch ausgenommen, int semester, int terminNr) {
        pruefeSemesterBereich(semester);
        pruefeSemesterlage(modul, semester);
        pruefeTermin(modul, ausgenommen, semester, terminNr, Sprache.t("In diesem Semester liegt schon ein Versuch des Moduls.", "This semester already has an attempt of the module."));
    }

    private String semesterAlsText(Modul modul, Integer semester) {
        return semester == null ? Sprache.t("unbekannt", "unknown") : semName(modul, semester);
    }

    /**
     * Nimmt das Modul aus einem bestimmten Semester heraus (R5): Entfernt NUR den eingeplanten
     * Versuch in diesem Semester. Andere Einplanungen und die Historie bleiben erhalten.
     *
     * @throws IllegalArgumentException wenn das Modul in diesem Semester nicht eingeplant ist
     */
    public ModulZeile ausplanen(Long modulId, int semester) {
        Modul modul = modulLaden(modulId);
        Versuch geplant = geplanterVersuchInOderFehler(modul, semester);
        return versuchEntfernen(modul, geplant);
    }

    /**
     * Gemeinsamer Kern von ausplanen() und versuchLoeschen(): Versuch aus dem Modul entfernen.
     * Über den Helper im Modul (setzt beide Seiten); orphanRemoval löscht ihn in der DB.
     * Status, Note, Fehlversuche und "geplant" ergeben sich danach aus den übrigen Versuchen.
     */
    private ModulZeile versuchEntfernen(Modul modul, Versuch versuch) {
        modul.removeVersuch(versuch);
        return zeile(modul);
    }

    // ---------- Versuche: Ergebnisse ----------

    /*
     * Regel "Ergebnis gilt für den gewählten Versuch" (ersetzt R3/R4): Das Ergebnis wird an einem
     * bestimmten EINGEPLANTEN Versuch (Semester S) eingetragen oder an einem Versuch mit Ergebnis
     * geändert (ergebnisAendern). In beiden Fällen:
     * - Alle eingeplanten Versuche mit Semester kleiner S werden automatisch NICHT_BESTANDEN.
     * - Bei "Bestanden" werden ALLE Versuche mit Semester größer S gelöscht (auch mit Ergebnis);
     *   Versuche ohne Semester bleiben.
     * - Bei "Fehlversuch" bleiben spätere Versuche stehen.
     */

    /**
     * Trägt am gewählten eingeplanten Versuch "nicht bestanden" ein.
     *
     * @param versuchId der gewählte, eingeplante Versuch
     * @param kommentar optional (null oder leer = kein Kommentar), höchstens 500 Zeichen
     * @return die Folgen (frühere Einplanungen auf "Nicht bestanden") und das Modul danach
     */
    public ErgebnisFolgen fehlversuchEintragen(Long versuchId, String kommentar) {
        return ergebnisEintragen(versuchId, false, null, kommentar);
    }

    /**
     * Trägt am gewählten eingeplanten Versuch "bestanden" ein.
     *
     * @param note      optional; null = "B" (bestanden ohne Note: zählt zu den CP, nicht zum Schnitt)
     * @param kommentar optional (null oder leer = kein Kommentar), höchstens 500 Zeichen
     * @return die Folgen (frühere auf "Nicht bestanden", spätere gelöscht) und das Modul danach
     */
    public ErgebnisFolgen bestandenEintragen(Long versuchId, Double note, String kommentar) {
        return ergebnisEintragen(versuchId, true, note, kommentar);
    }

    /**
     * Vorschau: Was würde ein Ergebnis für diesen Versuch zusätzlich ändern? Gilt für einen
     * eingeplanten Versuch (Ergebnis eintragen) und für einen mit Ergebnis (Ergebnis ändern).
     * Ändert nichts (readOnly).
     */
    @Transactional(readOnly = true)
    public ErgebnisFolgen ergebnisFolgen(Long versuchId, boolean bestanden) {
        Versuch versuch = versuchLaden(versuchId);
        Modul modul = versuch.getModul();
        return folgen(modul, versuch, bestanden, zeile(modul));
    }

    /** Gemeinsamer Kern von fehlversuchEintragen und bestandenEintragen. */
    private ErgebnisFolgen ergebnisEintragen(Long versuchId, boolean bestanden, Double note, String kommentar) {
        Versuch versuch = eingeplanterVersuchLaden(versuchId);
        Modul modul = versuch.getModul();
        // Erst alles prüfen, dann ändern: Kommentar, Note und ob noch ein Versuch möglich ist.
        String text = bereinigterKommentar(kommentar);
        if (bestanden) {
            FehlversuchService.pruefeOptionaleNote(note);
        }
        ErgebnisFolgen vorschau = folgen(modul, versuch, bestanden, null);

        fruehereAufNichtBestanden(modul, versuch);
        // Regeln für das Eintragen selbst (nicht bestanden, Versuche frei, Note 1,0–4,0) im FehlversuchService.
        if (bestanden) {
            fehlversuchService.markiereBestanden(modul, versuch, note);
            // Spätere Versuche werden nicht mehr gebraucht.
            spaetereLoeschen(modul, versuch);
        } else {
            fehlversuchService.registriereFehlversuch(modul, versuch);
        }
        kommentarSetzen(versuch, text);
        return new ErgebnisFolgen(vorschau.semesterAufNichtBestanden(), vorschau.geloeschteVersuche(),
                vorschau.letzterVersuch(), zeile(modul));
    }

    /**
     * Berechnet die Folgen eines Ergebnisses für diesen Versuch (ohne etwas zu ändern):
     * frühere eingeplante Versuche, die "Nicht bestanden" werden, und bei Bestanden die späteren
     * Versuche, die gelöscht werden.
     */
    private ErgebnisFolgen folgen(Modul modul, Versuch versuch, boolean bestanden, ModulZeile zeile) {
        List<Integer> frueher = fruehereGeplante(modul, versuch).stream().map(Versuch::getSemester).toList();
        List<VersuchZeile> spaeter = bestanden
                ? spaetereVersuche(modul, versuch).stream().map(v -> versuchZeile(modul, v)).toList()
                : List.of();
        // Nach "nicht bestanden" hier wären alle Versuche verbraucht? Ein schon nicht bestandener
        // Versuch zählt nicht doppelt.
        int fehlversucheOhneDiesen = modul.getFehlversuche()
                - (versuch.getErgebnis() == Versuchsergebnis.NICHT_BESTANDEN ? 1 : 0);
        boolean letzter = fehlversucheOhneDiesen + frueher.size() + 1 >= modul.getMaxVersuche();
        return new ErgebnisFolgen(frueher, spaeter, letzter, zeile);
    }

    /**
     * true, wenn a vor b liegt: kleineres Semester, bei gleichem Semester kleinerer Termin.
     * Beide Versuche müssen ein Semester haben.
     */
    static boolean vorher(Versuch a, Versuch b) {
        if (!a.getSemester().equals(b.getSemester())) {
            return a.getSemester() < b.getSemester();
        }
        return a.getTermin() < b.getTermin();
    }

    /** Text für Hinweise und Warnungen: "S3 WiSe 26/27" bzw. "S3 WiSe 26/27, 2. Termin" (Name über SemesterName). */
    static String semesterMitTermin(Versuch v, int aktuell, LocalDate heute) {
        return SemesterName.name(v.getSemester(), aktuell, heute) + (v.getTermin() == 2 ? Sprache.t(", 2. Termin", ", 2nd date slot") : "");
    }

    /** Eingeplante Versuche mit kleinerem Semester (bzw. Termin) als dieser (ohne Semester: keine), sortiert. */
    private static List<Versuch> fruehereGeplante(Modul modul, Versuch versuch) {
        Integer s = versuch.getSemester();
        if (s == null) {
            return List.of();
        }
        return modul.getGeplanteVersuche().stream()
                .filter(v -> v != versuch && vorher(v, versuch))
                .sorted(VERSUCH_REIHENFOLGE)
                .toList();
    }

    /**
     * Versuche mit größerem Semester als dieser, egal mit welchem Ergebnis. Versuche ohne Semester
     * zählen nie dazu. Hat dieser Versuch kein Semester, sind alle Versuche mit Semester "später"
     * (gleiche Reihenfolge wie in der Versuchstabelle: ohne Semester zuerst).
     */
    private static List<Versuch> spaetereVersuche(Modul modul, Versuch versuch) {
        Integer s = versuch.getSemester();
        return modul.getVersuche().stream()
                .filter(v -> v != versuch && v.getSemester() != null && (s == null || vorher(versuch, v)))
                .sorted(VERSUCH_REIHENFOLGE)
                .toList();
    }

    /** Frühere eingeplante Versuche werden "nicht bestanden" (mit Vermerk). */
    private void fruehereAufNichtBestanden(Modul modul, Versuch versuch) {
        for (Versuch frueher : fruehereGeplante(modul, versuch)) {
            frueher.setErgebnis(Versuchsergebnis.NICHT_BESTANDEN);
            boolean zweiter = versuch.getTermin() == 2;
            frueher.setAenderungsvermerk(Sprache.englisch()
                    ? "Automatically set to 'Failed' because a result was entered for " + semName(modul, versuch.getSemester())
                    + (zweiter ? " (2nd date slot)" : "") + "."
                    : "Automatisch auf 'Nicht bestanden' gesetzt, weil für "
                    + semName(modul, versuch.getSemester()) + (zweiter ? " (2. Termin)" : "")
                    + " ein Ergebnis eingetragen wurde.");
        }
    }

    /** Bei Bestanden: alle späteren Versuche löschen (siehe spaetereVersuche). */
    private static void spaetereLoeschen(Modul modul, Versuch versuch) {
        for (Versuch spaeter : spaetereVersuche(modul, versuch)) {
            modul.removeVersuch(spaeter);
        }
    }

    /** Lädt einen Versuch und prüft, dass er eingeplant ist (nur der kann ein Ergebnis bekommen). */
    private Versuch eingeplanterVersuchLaden(Long versuchId) {
        Versuch versuch = versuchLaden(versuchId);
        if (versuch.getErgebnis() != Versuchsergebnis.GEPLANT) {
            throw new IllegalArgumentException(Sprache.t("Nur ein eingeplanter Versuch kann ein Ergebnis bekommen.", "Only a scheduled attempt can get a result."));
        }
        return versuch;
    }

    /**
     * Ändert die Note eines bestandenen Moduls. Der Änderungsvermerk des bestandenen Versuchs
     * wird auf "Note von 2,0 auf 1,7 geändert" gesetzt (ersetzt einen älteren Vermerk).
     * Der Kommentar bekommt KEINE automatische Zeile; er bleibt der Text des Nutzers.
     * Die neue Note darf null sein: Dann wird der Versuch zu "B" (bestanden ohne Note).
     *
     * @param neueNote  neue Note oder null für "B"
     * @param kommentar optional; ein neuer Kommentartext des Nutzers ersetzt den alten,
     *                  null oder leer lässt den alten Kommentar stehen
     * @throws IllegalArgumentException wenn das Modul nicht bestanden ist, die Note ungültig
     *                                  oder unverändert ist oder der Kommentar zu lang ist
     */
    public ModulZeile noteKorrigieren(Long modulId, Double neueNote, String kommentar) {
        Modul modul = modulLaden(modulId);
        Versuch bestanden = modul.getBestandenerVersuch();
        if (bestanden == null) {
            throw new IllegalArgumentException(Sprache.t("Nur bei bestandenen Modulen kann die Note korrigiert werden.", "The grade can only be corrected for passed modules."));
        }
        // Gleiche Prüfung wie beim Bestehen, aus dem FehlversuchService (nur wenn eine Note angegeben ist).
        FehlversuchService.pruefeOptionaleNote(neueNote);
        Double alteNote = bestanden.getNote();
        // Objects.equals vergleicht auch null richtig: B auf B ist ebenfalls unverändert.
        if (Objects.equals(alteNote, neueNote)) {
            throw new IllegalArgumentException(Sprache.t("Die Note ist unverändert.", "The grade is unchanged."));
        }

        String text = bereinigterKommentar(kommentar);

        bestanden.setNote(neueNote);
        // Immer nur der neueste Vermerk: Ein älterer wird einfach überschrieben.
        bestanden.setAenderungsvermerk(Sprache.englisch()
                ? "Grade changed from " + noteAlsText(alteNote) + " to " + noteAlsText(neueNote)
                : "Note von " + noteAlsText(alteNote) + " auf " + noteAlsText(neueNote) + " geändert");
        kommentarSetzen(bestanden, text);
        return zeile(modul);
    }

    /**
     * Ändert den Kommentar eines Versuchs. Ein leerer Text löscht den Kommentar.
     *
     * @throws IllegalArgumentException wenn der Versuch nicht zu diesem Modul gehört
     */
    public ModulZeile kommentarAendern(Long modulId, Long versuchId, String text) {
        Modul modul = modulLaden(modulId);
        if (versuchId == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte zuerst einen Versuch auswählen.", "Please select an attempt first."));
        }
        // Nur in den Versuchen DIESES Moduls suchen: So kann man keinen fremden Versuch ändern.
        Versuch versuch = modul.getVersuche().stream()
                .filter(v -> versuchId.equals(v.getId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        Sprache.englisch() ? "The attempt with id " + versuchId + " does not belong to this module."
                                : "Der Versuch mit der Id " + versuchId + " gehört nicht zu diesem Modul."));

        versuch.setKommentar(bereinigterKommentar(text));
        return zeile(modul);
    }

    /** Alle Versuche eines Moduls: ohne Semester zuerst, dann nach Semester, dann nach Id. */
    public List<VersuchZeile> versuche(Long modulId) {
        Modul modul = modulLaden(modulId);
        // Zusätzlich hier sortieren: Neu angelegte Versuche hängen sonst am Ende der Liste,
        // bis sie das nächste Mal aus der DB geladen werden.
        return modul.getVersuche().stream()
                .sorted(VERSUCH_REIHENFOLGE)
                .map(v -> versuchZeile(modul, v))
                .toList();
    }

    /** Wandelt einen Versuch in eine VersuchZeile um (innerhalb der Transaktion). */
    private VersuchZeile versuchZeile(Modul modul, Versuch v) {
        return new VersuchZeile(v.getId(), v.getSemester(), v.getErgebnis(), v.getNote(),
                v.getKommentar(), istErgebnisAenderbar(modul, v), v.getAenderungsvermerk(),
                warnungen(modul, v, heute()), zuruecksetzenSperre(v),
                v.getSemester() == null ? null : v.getTermin(),
                v.getPruefungsdatum(), v.getPruefungsuhrzeit(), v.getPruefungsort(),
                new java.util.LinkedHashMap<>(v.getNotenspiegel()), warnungenMitFeld(modul, v, heute()));
    }

    /** Ein Versuch mit Modul und Nummer für das gemeinsame Versuch-Formular (Klausurübersicht, Modul, Kalender). */
    public VersuchDetail versuchDetail(Long versuchId) {
        Versuch versuch = versuchLaden(versuchId);
        Modul modul = versuch.getModul();
        List<Versuch> reihenfolge = modul.getVersuche().stream().sorted(VERSUCH_REIHENFOLGE).toList();
        return new VersuchDetail(zeile(modul), versuchZeile(modul, versuch), reihenfolge.indexOf(versuch) + 1);
    }

    /** Wie einplanen(), aber mit Klausurdatum, Uhrzeit und Ort (alle optional; Uhrzeit oder Ort brauchen ein Datum). */
    public ModulZeile einplanen(Long modulId, int semester, int terminNr, LocalDate datum, java.time.LocalTime uhrzeit,
                                String ort) {
        return einplanen(modulId, semester, terminNr, datum, uhrzeit, ort, false);
    }

    /**
     * Wie oben mit der Regel "ein geplanter Versuch je Modul" ({@link GeplantRegel}): Liegt der Termin nach dem geplanten Termin,
     * wird dieser zum Fehlversuch, aber nur mit {@code bestaetigt} (sonst {@link GeplantRegel.Bestaetigung}, nichts ist geändert);
     * liegt er davor im selben Semester, wird der geplante Eintrag auf das neue Datum verschoben und es entsteht kein neuer Versuch.
     */
    public ModulZeile einplanen(Long modulId, int semester, int terminNr, LocalDate datum, java.time.LocalTime uhrzeit,
                                String ort, boolean bestaetigt) {
        return einplanen(modulId, semester, terminNr, datum, uhrzeit, ort, GeplantRegel.Wahl.von(bestaetigt));
    }

    /** Wie oben mit der Wahl der Rückfrage; {@code BEIDE_LASSEN} lässt den alten geplanten Versuch geplant (zwei geplante Versuche). */
    public ModulZeile einplanen(Long modulId, int semester, int terminNr, LocalDate datum, java.time.LocalTime uhrzeit,
                                String ort, GeplantRegel.Wahl wahl) {
        // Zuerst prüfen, damit bei einem Fehler nichts gespeichert wird.
        String bereinigterOrt = KlausurService.terminPruefen(datum, uhrzeit, ort);
        Modul modul = modulLaden(modulId);
        // Das Datum muss in der Prüfungsphase des Semesters liegen.
        KlausurService.pruefeDatumInPhase(semester, modul.getStudiengang().getAktuellesSemester(), heute(), datum);
        GeplantRegel.Folge folge = wahl == GeplantRegel.Wahl.BEIDE_LASSEN ? GeplantRegel.Folge.KEINE
                : GeplantRegel.pruefen(modul, null, semester, datum);
        if (folge.aktion() == GeplantRegel.Aktion.VERSCHIEBEN) {
            Versuch geplant = folge.alt();
            KlausurService.pruefeDatumInPhase(geplant.getSemester(), modul.getStudiengang().getAktuellesSemester(), heute(), datum);
            geplant.setPruefungsdatum(datum);
            geplant.setPruefungsuhrzeit(uhrzeit);
            geplant.setPruefungsort(bereinigterOrt);
            return zeile(modul);
        }
        if (folge.aktion() == GeplantRegel.Aktion.DURCHFALLEN) {
            GeplantRegel.anwenden(modul, folge.alt(), folge, wahl);
        }
        pruefeEinplanen(modul, semester, terminNr);
        Versuch versuch = neuerVersuch(semester, terminNr);
        versuch.setPruefungsdatum(datum);
        versuch.setPruefungsuhrzeit(datum == null ? null : uhrzeit);
        versuch.setPruefungsort(bereinigterOrt);
        modul.addVersuch(versuch);
        return zeile(modul);
    }

    /** Doppelte Versuche des Profils (Vorschau): gleiches Modul, gleicher Tag und Termin, anderes Semester. Ändert nichts. */
    @Transactional(readOnly = true)
    public List<DoppelteVersucheZeile> doppelteVersuche(Long studiengangId) {
        List<DoppelteVersuche.Paar> paare = doppelteVersuchePaare(studiengangId);
        if (paare.isEmpty()) {
            return List.of();
        }
        int aktuell = studiengangRepository.findById(studiengangId).map(Studiengang::getAktuellesSemester).orElse(1);
        LocalDate heute = heute();
        return paare.stream().map(p -> new DoppelteVersucheZeile(p.doppelt().id(), p.behalten().modul(), DoppelteVersucheText.tag(p.behalten().datum()),
                DoppelteVersucheText.versuch(SemesterName.name(p.behalten().semester(), aktuell, heute), p.behalten().termin(), p.behalten().ergebnis(), p.behalten().note()),
                DoppelteVersucheText.versuch(SemesterName.name(p.doppelt().semester(), aktuell, heute), p.doppelt().termin(), p.doppelt().ergebnis(), p.doppelt().note()),
                p.loeschbar(), p.loeschbar() ? DoppelteVersucheText.HINWEIS_LOESCHBAR : DoppelteVersucheText.HINWEIS_PRUEFEN)).toList();
    }

    /**
     * Löscht die gewählten doppelten Versuche (nur Nummern, die jetzt noch als löschbarer Doppelter erkannt werden; alles andere bleibt).
     * Die Sicherung vorher ist Sache des Aufrufers. @return wie viele gelöscht wurden
     */
    public int doppelteVersucheLoeschen(Long studiengangId, java.util.Collection<Long> versuchIds) {
        int weg = 0;
        for (DoppelteVersuche.Paar paar : doppelteVersuchePaare(studiengangId)) {
            if (paar.loeschbar() && versuchIds.contains(paar.doppelt().id())) {
                Versuch versuch = versuchLaden(paar.doppelt().id());
                versuchEntfernen(versuch.getModul(), versuch);
                weg++;
            }
        }
        return weg;
    }

    private List<DoppelteVersuche.Paar> doppelteVersuchePaare(Long studiengangId) {
        int aktuell = studiengangRepository.findById(studiengangId).map(Studiengang::getAktuellesSemester).orElse(1);
        LocalDate heute = heute();
        List<DoppelteVersuche.Eintrag> eintraege = new java.util.ArrayList<>();
        for (Modul modul : modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId)) {
            String name = modul.getKuerzel() == null || modul.getKuerzel().isBlank() ? modul.getName() : modul.getKuerzel();
            for (Versuch v : modul.getVersuche()) {
                eintraege.add(new DoppelteVersuche.Eintrag(v.getId(), modul.getId(), name, v.getSemester(), v.getPruefungsdatum(),
                        v.getPruefungsuhrzeit(), v.getTermin(), v.getErgebnis(), v.getNote(),
                        v.getPruefungsdatum() == null ? null : SemesterDatum.nummerZuDatum(v.getPruefungsdatum(), aktuell, heute)));
            }
        }
        return DoppelteVersuche.finden(eintraege);
    }

    /** Die Statusleisten-Warnung "<Modul> hat 2 geplante Versuche"; null = höchstens ein geplanter Versuch. */
    @Transactional(readOnly = true)
    public String zweiGeplantText(Long modulId) {
        return GeplantRegel.zweiGeplantText(modulLaden(modulId));
    }

    /**
     * Klausur-Termin-Import (Vorschau): Der Hinweis "Voraussetzung fehlt: A und (B oder C)." für das Modul, wenn es in {@code semester}
     * eingeplant wird und seine verbindlichen Voraussetzungen dort nicht erfüllt sind; sonst null. Nur eine Warnung, sie sperrt nie. Ein
     * Modul ohne angelegte Voraussetzungen hat nie eine (dieselbe Regel und derselbe Text wie die Warnung in den Tabellen).
     */
    @Transactional(readOnly = true)
    public String voraussetzungsWarnung(Long modulId, int semester) {
        Modul modul = modulLaden(modulId);
        List<Voraussetzungen.Teil> fehlt = fehlendeVoraussetzungen(modul, semester);
        return fehlt.isEmpty() ? null : VoraussetzungText.warnung(fehlt, voraussetzungsNamen(modul.getStudiengang()));
    }

    /**
     * Klausur-Termin-Import (Vorschau): Der Hinweis, dass derselbe Termin (Datum, Uhrzeit) schon in einem ANDEREN Semester des Moduls steht
     * ({@link GeplantRegel#gleicherTermin}); sonst null. Nur eine Warnung, sie sperrt nie.
     */
    @Transactional(readOnly = true)
    public String gleicherTerminWarnung(Long modulId, int semester, LocalDate datum, java.time.LocalTime uhrzeit) {
        Modul modul = modulLaden(modulId);
        Versuch gleich = GeplantRegel.gleicherTermin(modul, null, semester, datum, uhrzeit);
        return gleich == null ? null
                : GeplantText.gleicherTermin(semesterMitTermin(gleich, modul.getStudiengang().getAktuellesSemester(), heute()));
    }

    /** Was ein neuer Termin am {@code datum} im {@code semester} mit dem geplanten Versuch des Moduls machen würde (für die Vorschau). */
    @Transactional(readOnly = true)
    public GeplantRegel.Folge geplantFolge(Long modulId, int semester, LocalDate datum) {
        return GeplantRegel.pruefen(modulLaden(modulId), null, semester, datum);
    }

    /** Wie oben mit der Nummer des neuen Termins (ein früherer Termin mit kleinerer Nummer neben einem späteren geplanten ist erlaubt). */
    @Transactional(readOnly = true)
    public GeplantRegel.Folge geplantFolge(Long modulId, int semester, LocalDate datum, int termin) {
        return GeplantRegel.pruefen(modulLaden(modulId), null, semester, datum, termin);
    }

    /**
     * Der Klausur-Termin-Import legt einen neuen Versuch an. Hart gelten nur: Datum in der Prüfungsphase, Termin 1 oder 2 frei und noch ein
     * Versuch übrig; Voraussetzungen, bestandenes Modul und die Paarregel sperren nicht (Warnungen der Tabellen zeigen sie weiter).
     *
     * @param fehlversuch Regel X: der Versuch wird als Nicht bestanden gespeichert (ein späterer Termin des Semesters hat schon ein Ergebnis)
     * @param bestaetigt  der Nutzer hat gewusst, dass ein geplanter Termin zum Fehlversuch wird ({@link GeplantRegel})
     */
    public ModulZeile importVersuchAnlegen(Long modulId, int semester, int terminNr, LocalDate datum, java.time.LocalTime uhrzeit, String ort,
                                           boolean fehlversuch, boolean bestaetigt) {
        return importVersuchAnlegen(modulId, semester, terminNr, datum, uhrzeit, ort, fehlversuch, GeplantRegel.Wahl.von(bestaetigt));
    }

    /** Wie oben mit der Wahl der Rückfrage; {@code BEIDE_LASSEN} prüft die Regel "ein geplanter Versuch" gar nicht (zwei geplante Versuche). */
    public ModulZeile importVersuchAnlegen(Long modulId, int semester, int terminNr, LocalDate datum, java.time.LocalTime uhrzeit, String ort,
                                           boolean fehlversuch, GeplantRegel.Wahl wahl) {
        String bereinigterOrt = KlausurService.terminPruefen(datum, uhrzeit, ort);
        Modul modul = modulLaden(modulId);
        KlausurService.pruefeDatumInPhase(semester, modul.getStudiengang().getAktuellesSemester(), heute(), datum);
        if (terminNr != 1 && terminNr != 2) {
            throw new IllegalArgumentException(Sprache.t("Der Termin muss 1 oder 2 sein.", "The date slot must be 1 or 2."));
        }
        if (versucheImSemester(modul, null, semester).stream().anyMatch(v -> v.getTermin() == terminNr)) {
            throw new IllegalArgumentException(Sprache.t("Dieser Termin ist im Semester schon belegt.", "This date slot is already taken in the semester."));
        }
        if (modul.getVersuche().size() >= modul.getMaxVersuche()) {
            throw new IllegalArgumentException(Sprache.englisch() ? "All " + modul.getMaxVersuche() + " attempts are already entered."
                    : "Es sind schon alle " + modul.getMaxVersuche() + " Versuche eingetragen.");
        }
        if (!fehlversuch && wahl != GeplantRegel.Wahl.BEIDE_LASSEN) {
            GeplantRegel.Folge folge = GeplantRegel.pruefen(modul, null, semester, datum, terminNr);
            if (folge.aktion() == GeplantRegel.Aktion.VERSCHIEBEN) {
                Versuch geplant = folge.alt();
                geplant.setPruefungsdatum(datum);
                geplant.setPruefungsuhrzeit(uhrzeit);
                geplant.setPruefungsort(bereinigterOrt);
                return zeile(modul);
            }
            if (folge.aktion() == GeplantRegel.Aktion.DURCHFALLEN) {
                GeplantRegel.anwenden(modul, folge.alt(), folge, wahl);
            }
        }
        Versuch versuch = neuerVersuch(semester, terminNr);
        versuch.setPruefungsdatum(datum);
        versuch.setPruefungsuhrzeit(datum == null ? null : uhrzeit);
        versuch.setPruefungsort(bereinigterOrt);
        if (fehlversuch) {
            versuch.setErgebnis(Versuchsergebnis.NICHT_BESTANDEN);
            versuch.setAenderungsvermerk(GeplantText.VERMERK_IMPORT);
        }
        modul.addVersuch(versuch);
        return zeile(modul);
    }

    /**
     * Steht für diesen geplanten Versuch noch ein späterer geplanter Termin da? Dann liefert die Folge den Warntext (⚠ und Knopf
     * "Früheren Termin auf Nicht bestanden setzen"), sonst Aktion KEINE. Beim Start der App wird nichts automatisch geändert.
     */
    @Transactional(readOnly = true)
    public GeplantRegel.Folge fruehererTermin(Long versuchId) {
        Versuch versuch = versuchLaden(versuchId);
        return GeplantRegel.fruehererTermin(versuch.getModul(), versuch);
    }

    /** Setzt den früheren geplanten Termin auf Nicht bestanden (nach der Rückfrage). */
    public ModulZeile fruehereAbschliessen(Long versuchId) {
        Versuch versuch = versuchLaden(versuchId);
        GeplantRegel.Folge folge = GeplantRegel.fruehererTermin(versuch.getModul(), versuch);
        if (folge.aktion() == GeplantRegel.Aktion.KEINE) {
            throw new IllegalArgumentException(Sprache.t("Es gibt keinen späteren geplanten Termin.", "There is no later scheduled date slot."));
        }
        GeplantRegel.durchfallen(versuch.getModul(), versuch, folge, true);
        return zeile(versuch.getModul());
    }

    /**
     * Setzt das Ergebnis eines Versuchs auf "Bestanden" oder "Nicht bestanden". Das geht bei JEDEM
     * Versuch (seit 3.4k): Ist er noch eingeplant, ist es das normale Eintragen; hat er schon ein
     * Ergebnis, ist es eine Korrektur, z. B. "Nicht bestanden" war falsch.
     * Folgen wie beim Eintragen: frühere eingeplante Versuche werden "Nicht bestanden"; bei
     * "Bestanden" werden alle späteren Versuche gelöscht (Vorschau: ergebnisFolgen).
     * Fehlversuche, Status und Note des Moduls ergeben sich danach wie immer aus den Versuchen.
     *
     * @param note bei BESTANDEN optional (null = "B", sonst 1,0 bis 4,0); bei NICHT_BESTANDEN wird sie entfernt
     * @throws IllegalArgumentException wenn eine der Regeln verletzt ist
     */
    public ModulZeile ergebnisAendern(Long versuchId, Versuchsergebnis neuesErgebnis, Double note) {
        Versuch versuch = versuchLaden(versuchId);
        Modul modul = versuch.getModul();
        // Gleiche Regeln wie istErgebnisAenderbar(), hier mit genauer Meldung.
        if (neuesErgebnis != Versuchsergebnis.BESTANDEN && neuesErgebnis != Versuchsergebnis.NICHT_BESTANDEN) {
            throw new IllegalArgumentException(Sprache.t("Als neues Ergebnis sind nur 'Bestanden' und 'Nicht bestanden' "
                    + "möglich. Für 'Geplant' gibt es ergebnisZuruecksetzen.", "Only 'Passed' and 'Failed' are possible as a new result. "
                    + "Use ergebnisZuruecksetzen for 'Planned'."));
        }
        if (versuch.getErgebnis() == Versuchsergebnis.GEPLANT && !modul.isNachgetragen()) {
            // Eingeplanter Versuch: normales Eintragen mit allen Folgen.
            return ergebnisEintragen(versuchId, neuesErgebnis == Versuchsergebnis.BESTANDEN, note, null).modul();
        }
        if (modul.isNachgetragen()) {
            throw new IllegalArgumentException(Sprache.t("Das Modul ist nachgetragen. Die Note lässt sich ändern, "
                    + "das Ergebnis nicht. Wenn das Modul falsch ist, bitte löschen und neu anlegen.", "The module was added retroactively. The grade can be changed, "
                    + "the result cannot. If the module is wrong, please delete it and create it again."));
        }
        if (neuesErgebnis == versuch.getErgebnis()) {
            throw new IllegalArgumentException(Sprache.t("Das Ergebnis ist unverändert.", "The result is unchanged."));
        }
        if (neuesErgebnis == Versuchsergebnis.BESTANDEN) {
            // Note optional (null = "B"); eine angegebene Note muss zwischen 1,0 und 4,0 liegen.
            FehlversuchService.pruefeOptionaleNote(note);
            // Ein anderer bestandener Versuch, der NICHT gelöscht würde: Dann wäre das Modul doppelt bestanden.
            List<Versuch> spaeter = spaetereVersuche(modul, versuch);
            boolean andererBestanden = modul.getVersuche().stream()
                    .anyMatch(v -> v != versuch && !spaeter.contains(v)
                            && v.getErgebnis() == Versuchsergebnis.BESTANDEN);
            if (andererBestanden) {
                throw new IllegalArgumentException(Sprache.t("Das Modul ist schon in einem früheren Versuch bestanden.", "The module was already passed in an earlier attempt."));
            }
        }

        // Vermerk z. B. "Ergebnis von Nicht bestanden auf Bestanden (Note 1,7) geändert"
        // bzw. "... auf Bestanden (B) geändert"; ersetzt einen älteren Vermerk, Kommentar bleibt.
        String neu = neuesErgebnis.getAnzeigename();
        if (neuesErgebnis == Versuchsergebnis.BESTANDEN) {
            neu += note == null ? " (B)" : Sprache.t(" (Note ", " (grade ") + noteAlsText(note) + ")";
        }
        versuch.setAenderungsvermerk(Sprache.englisch()
                ? "Result changed from " + versuch.getErgebnis().getAnzeigename() + " to " + neu
                : "Ergebnis von " + versuch.getErgebnis().getAnzeigename()
                + " auf " + neu + " geändert");

        versuch.setErgebnis(neuesErgebnis);
        // Eine Note gibt es nur bei BESTANDEN.
        versuch.setNote(neuesErgebnis == Versuchsergebnis.BESTANDEN ? note : null);
        // Gleiche Folgen wie beim Eintragen.
        fruehereAufNichtBestanden(modul, versuch);
        if (neuesErgebnis == Versuchsergebnis.BESTANDEN) {
            spaetereLoeschen(modul, versuch);
        }
        return zeile(modul);
    }

    /**
     * Setzt das Ergebnis eines Versuchs zurück auf GEPLANT (Note weg, Vermerk "Ergebnis auf 'Geplant'
     * zurückgesetzt."). Das geht für JEDEN Versuch mit Ergebnis, auch wenn spätere Versuche Ergebnisse
     * haben; daraus entstehen höchstens Warnungen (siehe warnungen), kein Fehler.
     * Hat der Versuch kein Semester, wird das übergebene Semester gesetzt (Lage passt, frei);
     * hat er eins, bleibt es und der Parameter wird ignoriert.
     *
     * @param semester nur nötig, wenn der Versuch noch kein Semester hat
     * @throws IllegalArgumentException wenn der Versuch schon eingeplant ist, das Modul nachgetragen ist
     *                                  oder das nötige Semester fehlt bzw. nicht passt
     */
    public ModulZeile ergebnisZuruecksetzen(Long versuchId, Integer semester) {
        Versuch versuch = versuchLaden(versuchId);
        Modul modul = versuch.getModul();
        String sperre = zuruecksetzenSperre(versuch);
        if (sperre != null) {
            throw new IllegalArgumentException(sperre);
        }
        if (versuch.getSemester() == null) {
            if (semester == null) {
                throw new IllegalArgumentException(Sprache.t("Bitte ein Semester wählen, in dem der Versuch eingeplant wird.", "Please choose a semester in which the attempt is scheduled."));
            }
            pruefeFreiesSemester(modul, versuch, semester, 1);
            versuch.setSemester(semester);
        }
        ergebnisLoeschen(versuch);
        return zeile(modul);
    }

    /**
     * Regel "Ergebnis ändern": Der Versuch hat wieder den Zustand GEPLANT (Note weg, der Versuch bleibt und zählt weiter als Versuch).
     * Die EINE Stelle für Formular, Tabellen und Import; Status, Fortschritt und Durchschnitt rechnen sich aus den Versuchen neu.
     */
    static void ergebnisLoeschen(Versuch versuch) {
        String sperre = zuruecksetzenSperre(versuch);
        if (sperre != null) {
            throw new IllegalArgumentException(sperre);
        }
        versuch.setErgebnis(Versuchsergebnis.GEPLANT);
        versuch.setNote(null);
        versuch.setAenderungsvermerk(Sprache.t("Ergebnis auf 'Geplant' zurückgesetzt.", "Result reset to 'Planned'."));
    }

    /**
     * Warum sich das Ergebnis dieses Versuchs NICHT auf "Geplant" zurücksetzen lässt, oder null, wenn
     * es geht. Die UI sperrt damit den Knopf und zeigt den Grund als Tooltip; ergebnisZuruecksetzen
     * wirft dieselbe Meldung. Spätere Ergebnisse sind kein Grund (sie erzeugen nur Warnungen).
     */
    static String zuruecksetzenSperre(Versuch versuch) {
        if (versuch.getErgebnis() == Versuchsergebnis.GEPLANT) {
            return Sprache.t("Der Versuch ist schon eingeplant.", "The attempt is already scheduled.");
        }
        if (versuch.getModul().isNachgetragen()) {
            return Sprache.t("Das Modul ist nachgetragen. Wenn es falsch ist, bitte löschen und neu anlegen.", "The module was added retroactively. If it is wrong, please delete it and create it again.");
        }
        return null;
    }

    /**
     * Warum sich für dieses Modul kein weiterer Versuch einplanen lässt, oder null. Für den Tooltip
     * des gesperrten Knopfs "Versuch einplanen".
     */
    @Transactional(readOnly = true)
    public String einplanenSperre(Long modulId) {
        Modul modul = modulLaden(modulId);
        String grund = keinVersuchFreiGrund(modul);
        if (grund == null && einplanbareSemester(modulId).isEmpty()) {
            // Gibt es Semester, die nur an den verbindlichen Voraussetzungen scheitern, nennt der Tooltip sie.
            List<Integer> nurVoraussetzung = semesterZurAuswahl(modul).stream()
                    .filter(n -> einplanbarOhneVoraussetzung(modul, n)).toList();
            if (!nurVoraussetzung.isEmpty()) {
                return voraussetzungsTooltip(modul, nurVoraussetzung.get(0));
            }
            return Sprache.t("Alle passenden Semester sind belegt.", "All suitable semesters are taken.");
        }
        return grund;
    }

    /** Warum sich kein früherer Fehlversuch eintragen lässt (bestanden, verbraucht, alles belegt), oder null. */
    @Transactional(readOnly = true)
    public String nachtragenSperre(Long modulId) {
        return keinVersuchFreiGrund(modulLaden(modulId));
    }

    private static String keinVersuchFreiGrund(Modul modul) {
        if (modul.getStatus() == ModulStatus.BESTANDEN) {
            return Sprache.t("Das Modul ist schon bestanden.", "The module is already passed.");
        }
        if (modul.isVersucheAufgebraucht()) {
            return Sprache.englisch() ? "All " + modul.getMaxVersuche() + " attempts are used up."
                    : "Alle " + modul.getMaxVersuche() + " Versuche sind verbraucht.";
        }
        if (nachtragbareFehlversuche(modul) < 1) {
            return Sprache.englisch() ? "All " + modul.getMaxVersuche() + " attempts are already taken (failed attempts and scheduled ones)."
                    : "Alle " + modul.getMaxVersuche() + " Versuche sind schon belegt (Fehlversuche und Einplanungen).";
        }
        return null;
    }

    /**
     * Löscht einen einzelnen Versuch. Status, Note und Fehlversuche des Moduls werden
     * danach aus den übrigen Versuchen neu berechnet.
     * Ein GEPLANTER Versuch darf auch gelöscht werden: Das ist dasselbe wie "Rausnehmen" im
     * Planer (gleicher Kern versuchEntfernen), das Modul ist danach wieder nicht eingeplant.
     *
     * @throws IllegalArgumentException nur beim Bestanden-Versuch eines nachgetragenen Moduls
     */
    public ModulZeile versuchLoeschen(Long versuchId) {
        Versuch versuch = versuchLaden(versuchId);
        Modul modul = versuch.getModul();
        if (versuch.getErgebnis() == Versuchsergebnis.BESTANDEN && modul.isNachgetragen()) {
            throw new IllegalArgumentException(Sprache.t(
                    "Das Modul ist nachgetragen. Wenn es falsch ist, bitte das Modul löschen und neu anlegen.",
                    "The module was added retroactively. If it is wrong, please delete the module and create it again."));
        }
        return versuchEntfernen(modul, versuch);
    }

    /**
     * Trägt EINEN früheren Fehlversuch nach (Ergebnis NICHT_BESTANDEN), z. B. aus einem vorherigen
     * Studiengang. Mehrere = mehrfach aufrufen. Mit Semester erscheint er sofort im Planer.
     * Regeln: Modul nicht bestanden, noch ein Versuch frei (erlaubte Versuche des Profils, auch
     * eingeplante zählen), und mit Semester: 1 bis 20, Semesterlage passt, Semester nicht schon
     * von einem anderen Versuch des Moduls belegt.
     *
     * @param semester  null = unbekannt / vorheriger Studiengang
     * @param kommentar optional, höchstens 500 Zeichen
     * @throws IllegalArgumentException wenn eine dieser Regeln verletzt ist
     */
    public ModulZeile fehlversuchNachtragen(Long modulId, Integer semester, String kommentar) {
        return fehlversuchNachtragen(modulId, semester, 1, kommentar);
    }

    /** Wie oben, mit dem Termin im Semester (ohne Semester immer 1, siehe freieTermine). */
    public ModulZeile fehlversuchNachtragen(Long modulId, Integer semester, int terminNr, String kommentar) {
        Modul modul = modulLaden(modulId);
        String text = bereinigterKommentar(kommentar);
        fehlversuchService.pruefeWeitererVersuchMoeglich(modul);
        if (nachtragbareFehlversuche(modul) < 1) {
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "No further attempt is possible (" + modul.getMaxVersuche() + " attempts are allowed, all are already taken)."
                    : "Es ist kein weiterer Versuch möglich (erlaubt sind "
                    + modul.getMaxVersuche() + " Versuche, alle sind schon belegt).");
        }
        if (semester != null) {
            pruefeFreiesSemester(modul, null, semester, terminNr);
        }

        Versuch versuch = neuerVersuch(semester, terminNr);
        versuch.setErgebnis(Versuchsergebnis.NICHT_BESTANDEN);
        versuch.setKommentar(text);
        modul.addVersuch(versuch);
        return zeile(modul);
    }

    // ---------- Auswahllisten: nur, was passt (die Aktionen prüfen trotzdem selbst) ----------

    /**
     * Planer, "Modul einplanen": Module, die sich in DIESES Semester einplanen lassen. Gleiche Regeln
     * wie einplanen() (u. a. Semesterlage, frei, Versuche übrig), damit die Auswahl nichts anbietet,
     * was danach abgelehnt würde.
     */
    @Transactional(readOnly = true)
    public List<ModulZeile> einplanbareModule(Long studiengangId, int semester) {
        return modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId).stream()
                .filter(m -> einplanbar(m, semester))
                .map(this::zeile)
                .toList();
    }

    /** Versuchsseite, "Versuch einplanen": Semester, in die sich ein weiterer Versuch einplanen lässt. */
    @Transactional(readOnly = true)
    public List<Integer> einplanbareSemester(Long modulId) {
        Modul modul = modulLaden(modulId);
        return semesterZurAuswahl(modul).stream()
                .filter(n -> einplanbar(modul, n))
                .toList();
    }

    /**
     * Versuchsformular und ↔ im Planer: das jetzige Semester des Versuchs und alle Semester, in die er
     * wechseln darf (eingeplant: Regeln von planungVerschieben; mit Ergebnis: Lage passt und frei).
     * "unbekannt" (ohne Semester) gehört nicht dazu, das bietet die UI bei Versuchen mit Ergebnis an.
     */
    @Transactional(readOnly = true)
    public List<Integer> semesterFuerVersuch(Long versuchId) {
        Versuch versuch = versuchLaden(versuchId);
        Modul modul = versuch.getModul();
        boolean geplant = versuch.getErgebnis() == Versuchsergebnis.GEPLANT;
        return semesterZurAuswahl(modul).stream()
                .filter(n -> Objects.equals(n, versuch.getSemester()) || !termineFuerVersuch(modul, versuch, n, geplant).isEmpty())
                .toList();
    }

    /**
     * Versuchsformular und ↔ im Planer: welche Termine sind für diesen Versuch im Semester wählbar?
     * Im eigenen Semester: der eigene Termin und ein freier anderer. In einem anderen Semester:
     * die Termine, die die Regeln von planungVerschieben (eingeplant) bzw. Versuchsformular erlauben.
     * Ohne Semester (unbekannt) gibt es keinen Termin (leere Liste).
     */
    @Transactional(readOnly = true)
    public List<Integer> termineFuerVersuch(Long versuchId, Integer semester) {
        Versuch versuch = versuchLaden(versuchId);
        if (semester == null) {
            return List.of();
        }
        return termineFuerVersuch(versuch.getModul(), versuch, semester,
                versuch.getErgebnis() == Versuchsergebnis.GEPLANT);
    }

    private List<Integer> termineFuerVersuch(Modul modul, Versuch versuch, int semester, boolean geplant) {
        List<Integer> termine = new ArrayList<>();
        for (int t = 1; t <= 2; t++) {
            int termin = t;
            if (Objects.equals(versuch.getSemester(), semester)) {
                boolean belegt = versucheImSemester(modul, versuch, semester).stream()
                        .anyMatch(v -> v.getTermin() == termin);
                if (!belegt) {
                    termine.add(t);
                }
            } else if (erlaubt(() -> {
                if (geplant) {
                    pruefeVerschieben(modul, versuch, semester, termin);
                } else {
                    pruefeFreiesSemester(modul, versuch, semester, termin);
                }
            })) {
                termine.add(t);
            }
        }
        return termine;
    }

    /** Früheren Fehlversuch nachtragen: Semester, die zur Lage passen und frei sind. */
    @Transactional(readOnly = true)
    public List<Integer> nachtragbareSemester(Long modulId) {
        Modul modul = modulLaden(modulId);
        return semesterZurAuswahl(modul).stream()
                .filter(n -> erlaubt(() -> pruefeFreiesSemester(modul, null, n, 1))
                        || erlaubt(() -> pruefeFreiesSemester(modul, null, n, 2)))
                .toList();
    }

    /**
     * Die Semester, die eine Auswahl überhaupt zeigt: 1 bis N, wie im Planer mindestens bis zur
     * Regelstudienzeit, zum aktuellen Semester und zum höchsten Semester eines Versuchs im Profil.
     */
    private static List<Integer> semesterZurAuswahl(Modul modul) {
        Studiengang studiengang = modul.getStudiengang();
        int hoechstes = studiengang.getModule().stream()
                .flatMap(m -> m.getVersuche().stream())
                .map(Versuch::getSemester)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .max().orElse(0);
        int bis = SemesterListeText.letztes(studiengang.getRegelstudienzeit(), studiengang.getAktuellesSemester(), hoechstes); // P2
        List<Integer> semester = new ArrayList<>();
        for (int n = 1; n <= bis; n++) {
            semester.add(n);
        }
        return semester;
    }

    /** true, wenn die Prüfung keine Ausnahme wirft. So nutzen die Auswahllisten dieselben Regeln. */
    private static boolean erlaubt(Runnable pruefung) {
        try {
            pruefung.run();
            return true;
        } catch (IllegalArgumentException abgelehnt) {
            return false;
        }
    }

    // ---------- Hilfsmethoden ----------

    /**
     * Wie viele Fehlversuche sich noch nachtragen lassen: erlaubte Versuche minus vorhandene
     * Fehlversuche minus alle eingeplanten Versuche (jeder zählt schon als Versuch, R2). 0 bei bestanden
     * oder aufgebraucht. Die einzige Stelle für diese Regel; auch das Formular nutzt sie (ModulZeile).
     */
    static int nachtragbareFehlversuche(Modul modul) {
        if (modul.getStatus() == ModulStatus.BESTANDEN || modul.isVersucheAufgebraucht()) {
            return 0;
        }
        int belegt = modul.getFehlversuche() + modul.getGeplanteVersuche().size();
        return Math.max(0, modul.getMaxVersuche() - belegt);
    }

    /**
     * Nachgetragen: Note ist optional (null = "B", bestanden ohne Note); eine angegebene Note muss
     * gültig sein (gleiche Prüfung wie beim Bestehen).
     * Nicht nachgetragen: Es darf keine Note angegeben sein (Noten kommen über die Versuche).
     */
    private static void pruefeNoteZumNachtragen(boolean nachgetragen, Double note) {
        if (nachgetragen) {
            FehlversuchService.pruefeOptionaleNote(note);
        } else if (note != null) {
            throw new IllegalArgumentException(Sprache.t("Eine Note gibt es nur bei nachgetragenen Modulen.", "A grade exists only for modules added retroactively."));
        }
    }

    /** strip() und leer = null; wirft eine Ausnahme bei mehr als 500 Zeichen. */
    private static String bereinigterKommentar(String kommentar) {
        if (kommentar == null || kommentar.isBlank()) {
            return null;
        }
        String text = kommentar.strip();
        pruefeKommentarLaenge(text);
        return text;
    }

    private static void pruefeKommentarLaenge(String text) {
        if (text.length() > Versuch.MAX_KOMMENTAR_LAENGE) {
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "The comment may be at most " + Versuch.MAX_KOMMENTAR_LAENGE + " characters long, but has " + text.length() + "."
                    : "Der Kommentar darf höchstens "
                    + Versuch.MAX_KOMMENTAR_LAENGE + " Zeichen lang sein, hat aber " + text.length() + ".");
        }
    }

    /** Setzt den Kommentar nur, wenn einer angegeben wurde (null überschreibt nichts). */
    private static void kommentarSetzen(Versuch versuch, String text) {
        if (text != null) {
            versuch.setKommentar(text);
        }
    }

    /** Deutsches Zahlenformat mit einer Nachkommastelle, z. B. 1.7 -> "1,7"; ohne Note "B". */
    private static String noteAlsText(Double note) {
        // Locale.GERMANY sorgt für das Komma statt des Punkts. null = bestanden ohne Note = "B".
        return note == null ? "B" : String.format(Locale.GERMANY, "%.1f", note);
    }

    /** Prüft den erlaubten Bereich 1 bis 20. Gemeinsam für Modul und Versuch. */
    private static void pruefeSemesterBereich(int semester) {
        if (semester < 1 || semester > Studienverlauf.MAX_SEMESTER) {
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "The semester must be between 1 and " + Studienverlauf.MAX_SEMESTER + ", but was " + semester + "."
                    : "Das Semester muss zwischen 1 und " + Studienverlauf.MAX_SEMESTER + " liegen, war aber " + semester + ".");
        }
    }

    /**
     * Prüft das Semester für einen geplanten Versuch: im Bereich 1 bis 20,
     * nach dem letzten Versuch MIT ERGEBNIS und passend zur Semesterlage.
     * Andere eingeplante Versuche zählen hier nicht: Mehrere Einplanungen dürfen in beliebiger
     * Reihenfolge entstehen (R1). Gilt für Einplanen und Verschieben.
     */
    private void pruefeSemester(Modul modul, int semester, int terminNr) {
        pruefeSemesterBereich(semester);
        // Versuche ohne Semester (nachgetragen) und eingeplante Versuche werden ignoriert.
        Versuch letztes = null;
        for (Versuch versuch : modul.getVersuche()) {
            if (versuch.getErgebnis() == Versuchsergebnis.GEPLANT || versuch.getSemester() == null) {
                continue;
            }
            if (letztes == null || vorher(letztes, versuch)) {
                letztes = versuch;
            }
        }
        // Verglichen wird das Paar (Semester, Termin): Termin 2 darf auf einen nicht bestandenen 1. folgen.
        if (letztes != null && (semester < letztes.getSemester()
                || (semester == letztes.getSemester() && terminNr <= letztes.getTermin()))) {
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "The semester must be after " + semName(modul, letztes.getSemester()) + ", where a result is already entered."
                    : "Das Semester muss nach " + semName(modul, letztes.getSemester())
                    + " liegen, dort ist schon ein Ergebnis eingetragen.");
        }
        pruefeSemesterlage(modul, semester);
    }

    /** P2: Lage eines Fachsemesters im Profil des Moduls, aus {@link SemesterDatum#lage} (wie der Semestername). */
    private Semesterlage semesterlage(Modul modul, int semester) {
        return SemesterDatum.lage(semester, modul.getStudiengang().getAktuellesSemester(), heute());
    }

    /**
     * Ein Nur-SoSe- bzw. Nur-WiSe-Modul darf nur in ein passendes Semester.
     * Die Lage des Ziel-Semesters kommt aus {@link SemesterDatum#lage} (P2: dieselbe Quelle wie der Semestername).
     */
    private void pruefeSemesterlage(Modul modul, int semester) {
        Semesterlage modulLage = modul.getSemesterTyp();
        if (modulLage.istUneingeschraenkt()) {
            return; // in jedem Semester erlaubt (auch "Unbekannt")
        }
        // Innerhalb der Transaktion dürfen wir den (LAZY geladenen) Studiengang lesen.
        Semesterlage zielLage = semesterlage(modul, semester);
        if (zielLage != modulLage) {
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "The module is only offered in the " + modulLage.getLangname() + ", " + semName(modul, semester) + " is a " + zielLage.getLangname() + "."
                    : "Das Modul wird nur im " + modulLage.getLangname()
                    + " angeboten, " + semName(modul, semester) + " ist ein " + zielLage.getLangname() + ".");
        }
    }

    /** Der eingeplante Versuch in genau diesem Semester, oder null. */
    private static Versuch geplanterVersuchIn(Modul modul, int semester) {
        return modul.getGeplanteVersuche().stream()
                .filter(v -> v.getSemester() == semester)
                .min(VERSUCH_REIHENFOLGE)
                .orElse(null);
    }

    private Versuch geplanterVersuchInOderFehler(Modul modul, int semester) {
        Versuch geplant = geplanterVersuchIn(modul, semester);
        if (geplant == null) {
            throw new IllegalArgumentException(Sprache.englisch() ? "The module is not scheduled in " + semName(modul, semester) + "."
                    : "Das Modul ist in " + semName(modul, semester) + " nicht eingeplant.");
        }
        return geplant;
    }

    /**
     * Gemeinsame Prüfung für Anlegen und Ändern. Gibt den bereinigten Namen zurück.
     *
     * @param ausgenommen Modul, das bei der Namensprüfung übersprungen wird (beim Anlegen null)
     */
    private String pruefen(Studiengang studiengang, Modul ausgenommen, String name,
                           int creditPoints, Integer regelsemester, Semesterlage semesterTyp) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(Sprache.t("Bitte einen Namen für das Modul angeben.", "Please enter a name for the module."));
        }
        String bereinigterName = name.strip();
        if (creditPoints <= 0) {
            throw new IllegalArgumentException(Leistungseinheit.text(Sprache.t("Ein Modul muss mindestens 1 {LP} haben.", "A module must have at least 1 {LP}.")));
        }
        // Das Regelsemester ist optional: nur prüfen, wenn ein Wert angegeben ist.
        if (regelsemester != null) {
            pruefeSemesterBereich(regelsemester);
        }
        if (semesterTyp == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte eine Semesterlage wählen.", "Please choose a semester type."));
        }
        // Innerhalb der Transaktion dürfen wir die LAZY-Liste der Module lesen.
        for (Modul vorhanden : studiengang.getModule()) {
            if (ausgenommen != null && Objects.equals(vorhanden.getId(), ausgenommen.getId())) {
                continue;
            }
            // equalsIgnoreCase: "Mathe 1" und "mathe 1" gelten als gleicher Name.
            if (vorhanden.getName().equalsIgnoreCase(bereinigterName)) {
                throw new IllegalArgumentException(
                        Sprache.englisch() ? "A module \"" + vorhanden.getName() + "\" already exists in this profile."
                                : "Ein Modul \"" + vorhanden.getName() + "\" gibt es in diesem Profil schon.");
            }
        }
        return bereinigterName;
    }

    /**
     * Ordnet das Modul einem anderen Bereich zu (oder keinem, bei null).
     * Nutzt addModul/removeModul des Bereichs, die beide Seiten der Beziehung setzen.
     */
    private static void bereichWechseln(Modul modul, Modulbereich neuerBereich) {
        Modulbereich alterBereich = modul.getModulbereich();
        Long alteId = alterBereich == null ? null : alterBereich.getId();
        Long neueId = neuerBereich == null ? null : neuerBereich.getId();
        if (Objects.equals(alteId, neueId)) {
            return; // nichts zu tun
        }
        if (alterBereich != null) {
            alterBereich.removeModul(modul);
        }
        if (neuerBereich != null) {
            neuerBereich.addModul(modul);
        }
    }

    /**
     * Wandelt eine Entity in eine ModulZeile um. Muss innerhalb der Transaktion laufen (LAZY).
     * Versuchstext und -nummer gelten für den NÄCHSTEN Versuch (den frühesten eingeplanten,
     * sonst den nächsten möglichen).
     */
    private ModulZeile zeile(Modul modul) {
        // Die Versuchsregeln stehen schon im FehlversuchService, wir nutzen sie nur.
        return zeile(modul, fehlversuchService.versuchsInfo(modul));
    }

    /** Wie oben, aber mit einer vorgegebenen Versuchsinfo (z. B. für den Versuch in einem Semester). */
    private ModulZeile zeile(Modul modul, Versuchsinfo info) {
        Modulbereich bereich = modul.getModulbereich();
        List<Integer> geplanteSemester = modul.getGeplanteVersuche().stream()
                .map(Versuch::getSemester)
                .toList();
        return new ModulZeile(
                modul.getId(),
                modul.getName(),
                modul.getCreditPoints(),
                modul.getRegelsemester(),
                geplanteSemester,
                modul.getSemesterTyp(),
                bereich == null ? null : bereich.getId(),
                bereich == null ? null : bereich.getName(),
                bereich == null ? null : BereichsFarbe.wirksam(bereich).name(),
                modul.getStatus(),
                modul.getNote(),
                modul.getFehlversuche(),
                modul.getMaxVersuche(),
                modul.isNachgetragen(),
                info.versuchNummer(),
                info.warnung(),
                versuchText(modul.getStatus(), info),
                modul.getVersuche().stream()
                        .anyMatch(v -> v.getKommentar() != null && !v.getKommentar().isBlank()),
                haertefallHinweis(modul),
                nachtragbareFehlversuche(modul),
                modul.getWertung(),
                modul.getWirksameWertung(),
                modul.getBestandenerVersuch() == null ? null : modul.getBestandenerVersuch().getSemester());
    }

    /**
     * Planer, Semestertabelle (R6): ALLE Versuche, die in diesem Semester liegen (eingeplant, nicht
     * bestanden, bestanden), eine Zeile pro Modul (R1). Text und Warnstufe gelten für genau diesen
     * Versuch; die Nummer ergibt sich aus der Position in der Versuchsliste (wie in der Versuchstabelle).
     */
    @Transactional(readOnly = true)
    public List<PlanerZeile> versucheImSemester(Long studiengangId, int semester) {
        List<PlanerZeile> zeilen = new ArrayList<>();
        for (Modul modul : modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId)) {
            List<Versuch> reihenfolge = modul.getVersuche().stream().sorted(VERSUCH_REIHENFOLGE).toList();
            for (int i = 0; i < reihenfolge.size(); i++) {
                Versuch versuch = reihenfolge.get(i);
                if (versuch.getSemester() == null || versuch.getSemester() != semester) {
                    continue;
                }
                int nummer = FehlversuchService.versuchNummer(modul, versuch); // P2: eine Nummer
                // Nur ein eingeplanter Versuch kann "der letzte mögliche" sein (Warnfarbe im Planer).
                boolean letzter = versuch.getErgebnis() == Versuchsergebnis.GEPLANT
                        && nummer >= modul.getMaxVersuche();
                // Kurz wie überall: "2 von 4" (der Termin steht in einer eigenen Spalte; der letzte Versuch wird
                // von der UI orange hervorgehoben, siehe Warnstufe).
                String text = nummer + Sprache.t(" von ", " of ") + modul.getMaxVersuche();
                Modulbereich bereich = modul.getModulbereich();
                zeilen.add(new PlanerZeile(modul.getId(), modul.getName(), modul.getCreditPoints(),
                        bereich == null ? null : bereich.getName(),
                        bereich == null ? null : BereichsFarbe.wirksam(bereich).name(), versuch.getId(), versuch.getErgebnis(),
                        versuch.getNote(), text, letzter ? Warnstufe.LETZTER_VERSUCH : Warnstufe.KEINE,
                        warnungen(modul, versuch, heute()), versuch.getPruefungsdatum(),
                        versuch.getTermin(), warnungenMitFeld(modul, versuch, heute()),
                        versuch.getPruefungsuhrzeit(), versuch.getPruefungsort()));
            }
        }
        return zeilen;
    }

    /**
     * ALLE Warnungen für einen Versuch (nur eine Anzeige mit ⚠, nie ein Fehler), leer = keine:
     * <ol>
     *   <li>GEPLANT, Semester liegt vor dem aktuellen Semester des Profils.</li>
     *   <li>Mit Ergebnis, Semester liegt nach dem aktuellen Semester.</li>
     *   <li>(entfällt, ersetzt durch 6)</li>
     *   <li>Alle Versuche verbraucht, nicht bestanden (am letzten Versuch des Moduls).</li>
     *   <li>GEPLANT, aber ein Versuch mit späterem Semester hat schon ein Ergebnis.</li>
     *   <li>Ein Versuch in einem früheren Semester ist schon BESTANDEN; dieser Versuch ist unnötig.</li>
     *   <li>GEPLANT mit Prüfungsdatum vor heute, aber ohne Ergebnis.</li>
     * </ol>
     * Muss in einer Transaktion laufen (liest das Profil des Moduls).
     */
    static List<String> warnungen(Modul modul, Versuch versuch, LocalDate heute) {
        return warnungenMitFeld(modul, versuch, heute).stream().map(Warnung::text).toList();
    }

    /** Wie warnungen(), aber mit dem Feld (der Spalte), das die Warnung verursacht (siehe WarnFeld). */
    static List<Warnung> warnungenMitFeld(Modul modul, Versuch versuch, LocalDate heute) {
        List<Warnung> liste = new ArrayList<>();
        int aktuell = modul.getStudiengang().getAktuellesSemester();
        Integer semester = versuch.getSemester();
        boolean geplant = versuch.getErgebnis() == Versuchsergebnis.GEPLANT;
        if (geplant && semester != null && semester < aktuell) {
            liste.add(new Warnung(WarnFeld.ERGEBNIS, Sprache.englisch()
                    ? SemesterName.name(semester, aktuell, heute) + " is over, but the result is missing. Enter it or move the date slot."
                    : SemesterName.name(semester, aktuell, heute) + " ist vorbei, aber es fehlt das Ergebnis. "
                    + "Trage es ein oder verschiebe den Termin."));
        }
        if (!geplant && semester != null && semester > aktuell) {
            liste.add(new Warnung(WarnFeld.SEMESTER, Sprache.englisch()
                    ? "There is already a result for " + SemesterName.name(semester, aktuell, heute) + ", but the semester has not started yet. Check the semester."
                    : "Für " + SemesterName.name(semester, aktuell, heute) + " gibt es schon ein Ergebnis, "
                    + "aber das Semester hat noch nicht begonnen. Prüfe das Semester."));
        }
        if (geplant && semester != null) {
            // Verbindliche Voraussetzung nicht erfüllt: Der Versuch bleibt eingeplant (nichts geht verloren), das Modul ist markiert.
            List<Voraussetzungen.Teil> fehlt = fehlendeVoraussetzungen(modul, semester);
            if (!fehlt.isEmpty()) {
                liste.add(new Warnung(WarnFeld.MODUL, VoraussetzungText.warnung(fehlt,
                        voraussetzungsNamen(modul.getStudiengang()))));
            }
        }
        if (geplant && semester != null) {
            // Das früheste spätere Ergebnis nennen.
            modul.getVersuche().stream()
                    .filter(v -> v != versuch && v.getErgebnis() != Versuchsergebnis.GEPLANT
                            && v.getSemester() != null && vorher(versuch, v))
                    .min(VERSUCH_REIHENFOLGE)
                    .ifPresent(spaeter -> liste.add(new Warnung(WarnFeld.ERGEBNIS, Sprache.englisch()
                            ? "This attempt is still planned, but there is already a result for "
                            + semesterMitTermin(spaeter, aktuell, heute) + ". Set it to 'Failed' or delete it."
                            : "Dieser Versuch ist noch geplant, aber für "
                            + semesterMitTermin(spaeter, aktuell, heute) + " gibt es schon ein Ergebnis. "
                            + "Setze ihn auf 'Nicht bestanden' oder lösche ihn.")));
        }
        if (semester != null) {
            modul.getVersuche().stream()
                    .filter(v -> v != versuch && v.getErgebnis() == Versuchsergebnis.BESTANDEN
                            && v.getSemester() != null && vorher(v, versuch))
                    .min(VERSUCH_REIHENFOLGE)
                    .ifPresent(bestanden -> liste.add(new Warnung(WarnFeld.VERSUCH, Sprache.englisch()
                            ? "The module was already passed in " + semesterMitTermin(bestanden, aktuell, heute) + ". You no longer need this attempt."
                            : "Das Modul ist schon in "
                            + semesterMitTermin(bestanden, aktuell, heute) + " bestanden. Du brauchst diesen Versuch nicht mehr.")));
        }
        if (modul.isVersucheAufgebraucht() && versuch == letzterVersuch(modul)) {
            liste.add(new Warnung(WarnFeld.VERSUCH, Sprache.englisch()
                    ? "All " + modul.getMaxVersuche() + " exam attempts are used up. Only a hardship application is still possible."
                    : "Alle " + modul.getMaxVersuche()
                    + " Prüfungsversuche sind aufgebraucht. Möglich ist nur noch ein Härtefallantrag."));
        }
        if (geplant && versuch.getPruefungsdatum() != null && versuch.getPruefungsdatum().isBefore(heute)) {
            liste.add(new Warnung(WarnFeld.ERGEBNIS, Sprache.t("Der Termin ist vorbei. "
                    + "Trage das Ergebnis ein oder verschiebe den Termin.", "The date slot is over. "
                    + "Enter the result or move the date slot.")));
        }
        // Derselbe Termin steht in einem anderen Semester desselben Moduls (nur Warnung, nichts wird geändert)
        Versuch gleich = GeplantRegel.gleicherTermin(modul, versuch, semester, versuch.getPruefungsdatum(), versuch.getPruefungsuhrzeit());
        if (gleich != null) {
            liste.add(new Warnung(WarnFeld.DATUM, GeplantText.gleicherTermin(semesterMitTermin(gleich, aktuell, heute))));
        }
        // 10. Ein späterer Termin ist schon eingetragen, dieser steht noch auf Geplant (Regel "ein geplanter Versuch je Modul").
        if (GeplantRegel.fruehererTermin(modul, versuch).aktion() != GeplantRegel.Aktion.KEINE) {
            liste.add(new Warnung(WarnFeld.TERMIN, GeplantText.nochGeplant(versuch.getTermin())));
        }
        // 9. Termin ohne Datum aus dem Klausur-Termin-Import (der Hinweis steht als Kommentar am Eintrag): Das Datum fehlt noch.
        if (geplant && versuch.getPruefungsdatum() == null && KlausurTerminPlan.OHNE_TERMIN.equals(versuch.getKommentar())) {
            liste.add(new Warnung(WarnFeld.DATUM, Sprache.t("Der Termin ist noch nicht eingetragen. Beantrage ihn selbst und trage das Datum ein.", "The date slot is not entered yet. Apply for it yourself and enter the date.")));
        }
        // 8. Das Datum liegt nicht in der Prüfungsphase des Semesters (alte Daten bleiben unverändert erhalten).
        String phase = pruefungsphaseWarnung(modul, versuch, heute);
        if (phase != null) {
            liste.add(new Warnung(WarnFeld.DATUM, phase));
        }
        return liste;
    }

    /**
     * Warnfall 8: Das Datum liegt nicht in der Prüfungsphase (WiSe 15.01.-31.03., SoSe 15.07.-30.09.) des Semesters
     * des Versuchs. Null, wenn alles passt, es kein Datum oder kein Semester gibt.
     */
    static String pruefungsphaseWarnung(Modul modul, Versuch versuch, LocalDate heute) {
        if (versuch.getPruefungsdatum() == null || versuch.getSemester() == null) {
            return null;
        }
        SemesterDatum.Pruefungsphase phase = SemesterDatum.pruefungsphase(versuch.getSemester(),
                modul.getStudiengang().getAktuellesSemester(), heute);
        return phase.enthaelt(versuch.getPruefungsdatum()) ? null
                : Sprache.englisch() ? "The date is not in the exam period (" + phase.kurz() + "). Choose a different date."
                : "Das Datum liegt nicht in der Prüfungsphase (" + phase.kurz() + "). Wähle ein anderes Datum.";
    }

    /**
     * Klausurübersicht, "Versuch eintragen": Module, die noch einen Versuch aufnehmen können (in irgendeinem
     * Semester, mit denselben Regeln wie im Planer: Semesterlage, freier Termin, Versuche übrig).
     */
    @Transactional(readOnly = true)
    public List<ModulZeile> einplanbareModule(Long studiengangId) {
        return modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId).stream()
                .filter(m -> semesterZurAuswahl(m).stream().anyMatch(n -> einplanbar(m, n)))
                .map(this::zeile)
                .toList();
    }

    /**
     * Klausurübersicht, "Weiteren Versuch eintragen": Grund, warum für dieses Modul kein weiterer Versuch möglich ist
     * (bestanden, Höchstzahl erreicht; Regel in {@link VersuchVorschlag#sperrgrund}), sonst null.
     */
    @Transactional(readOnly = true)
    public String weitererVersuchSperre(Long modulId) {
        Modul modul = modulLaden(modulId);
        return VersuchVorschlag.sperrgrund(modul.getStatus() == ModulStatus.BESTANDEN, modul.getFehlversuche(),
                modul.getGeplanteVersuche().size(), modul.getMaxVersuche());
    }

    /**
     * Klausurübersicht: was "Weiteren Versuch eintragen" vorbelegt. Hat die Zeile kein Semester, aber ein Datum, wird das
     * Semester aus dem Datum abgeleitet (gleiche Zuordnung wie im Planer).
     */
    @Transactional(readOnly = true)
    public VersuchVorschlag.Vorschlag versuchVorschlag(KlausurZeile zeile) {
        if (zeile == null) {
            return VersuchVorschlag.LEER;
        }
        Integer ausDatum = null;
        if (zeile.semester() == null && zeile.datum() != null) {
            ausDatum = SemesterDatum.nummerZuDatum(zeile.datum(),
                    modulLaden(zeile.modulId()).getStudiengang().getAktuellesSemester(), heute());
        }
        return VersuchVorschlag.fuer(zeile, ausDatum);
    }

    /**
     * Planer, Knoten "Nicht eingeplant": nicht bestandene Module ohne eingeplanten Versuch, auch mit
     * Fehlversuchen. Module mit aufgebrauchten Versuchen fehlen (nicht mehr einplanbar); sie stehen
     * in den Semestern ihrer Versuche.
     */
    @Transactional(readOnly = true)
    public List<ModulZeile> nichtEingeplant(Long studiengangId) {
        return nichtEingeplant(modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId));
    }

    /** P5: wie oben aus schon geladenen Modulen. */
    List<ModulZeile> nichtEingeplant(List<Modul> module) {
        return module.stream()
                .filter(m -> m.getStatus() != ModulStatus.BESTANDEN
                        && m.getGeplanteVersuche().isEmpty()
                        && !m.isVersucheAufgebraucht())
                .map(this::zeile)
                .toList();
    }

    /**
     * Text für endgültig nicht bestandene Module (alle Versuche aufgebraucht), sonst null.
     * Die Bedingung kommt aus dem Modul (isVersucheAufgebraucht), die UI zeigt den Text nur an.
     */
    static String haertefallHinweis(Modul modul) {
        if (!modul.isVersucheAufgebraucht()) {
            return null;
        }
        return Sprache.englisch() ? "All " + modul.getMaxVersuche() + " attempts are used up. "
                + "Only a hardship application is still possible (see examination regulations)."
                : "Alle " + modul.getMaxVersuche() + " Versuche sind aufgebraucht. "
                + "Möglich ist nur noch ein Härtefallantrag (siehe Prüfungsordnung).";
    }

    /**
     * Baut den Anzeigetext zu den Versuchen. Steht hier im Service, damit die UI
     * keine Regeln kennen muss, sondern nur Text anzeigt.
     */
    private static String versuchText(ModulStatus status, Versuchsinfo info) {
        if (status == ModulStatus.BESTANDEN) {
            // Nur die Nummer des Versuchs, der zum Bestehen geführt hat, z. B. "3".
            // versuchNummer = Fehlversuche + 1: Nach dem Bestehen gibt es keinen weiteren Versuch,
            // also ist der bestandene immer der letzte (gleiche Nr. wie in der Versuchstabelle).
            return String.valueOf(info.versuchNummer());
        }
        String text = info.versuchNummer() + Sprache.t(" von ", " of ") + info.maxVersuche();
        // switch-Ausdruck: liefert je nach Warnstufe einen Wert zurück.
        return switch (info.warnung()) {
            case AUFGEBRAUCHT -> ModulFeldText.ENDGUELTIG; // kurz und rot; der Tooltip zeigt den vollen Text
            case LETZTER_VERSUCH -> text + Sprache.t(" (letzter)", " (last)");
            case KEINE -> text;
        };
    }

    private Studiengang studiengangLaden(Long studiengangId) {
        if (studiengangId == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte zuerst ein Profil auswählen.", "Please select a profile first."));
        }
        return studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException(
                        Sprache.t("Das Profil wurde nicht gefunden.", "The profile was not found.")));
    }

    private Modul modulLaden(Long modulId) {
        if (modulId == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte zuerst ein Modul auswählen.", "Please select a module first."));
        }
        return modulRepository.findById(modulId)
                .orElseThrow(() -> new IllegalArgumentException(
                        Sprache.t("Das Modul wurde nicht gefunden.", "The module was not found.")));
    }

    private Versuch versuchLaden(Long versuchId) {
        if (versuchId == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte zuerst einen Versuch auswählen.", "Please select an attempt first."));
        }
        return versuchRepository.findById(versuchId)
                .orElseThrow(() -> new IllegalArgumentException(
                        Sprache.t("Der Versuch wurde nicht gefunden.", "The attempt was not found.")));
    }

    /** Der letzte Versuch in der üblichen Reihenfolge, oder null, wenn es keinen gibt. */
    private static Versuch letzterVersuch(Modul modul) {
        return modul.getVersuche().stream().max(VERSUCH_REIHENFOLGE).orElse(null);
    }

    /**
     * Darf das Ergebnis dieses Versuchs geändert werden? Bei jedem Versuch (auch eingeplant) in einem
     * Modul, das nicht nachgetragen ist. Dieselben Regeln prüft
     * ergebnisAendern() mit genauen Meldungen.
     */
    private static boolean istErgebnisAenderbar(Modul modul, Versuch versuch) {
        return !modul.isNachgetragen();
    }

    /**
     * Lädt den Modulbereich, falls eine Id angegeben ist, und prüft, dass er zum
     * selben Studiengang gehört. Ohne Id gibt es keinen Bereich (null).
     */
    private Modulbereich bereichLaden(Long modulbereichId, Studiengang studiengang) {
        if (modulbereichId == null) {
            return null;
        }
        Modulbereich bereich = modulbereichRepository.findById(modulbereichId)
                .orElseThrow(() -> new IllegalArgumentException(
                        Sprache.t("Der Modulbereich wurde nicht gefunden.", "The module area was not found.")));
        if (!Objects.equals(bereich.getStudiengang().getId(), studiengang.getId())) {
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "The module area \"" + bereich.getName() + "\" belongs to a different profile."
                    : "Der Modulbereich \"" + bereich.getName() + "\" gehört zu einem anderen Profil.");
        }
        return bereich;
    }
}
