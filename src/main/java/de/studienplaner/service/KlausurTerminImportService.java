package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Der Klausur-Termin-Import: liest den Stand der Module für die Vorschau und übernimmt die gewählten Zeilen alles oder nichts.
 * Gespeichert wird über {@link ModulService#einplanen} (neuer Versuch) und {@link KlausurService#terminSetzen} (Ersetzen); der
 * importierte Text und der Name im Kopf der Seite kommen hier nie an.
 */
@Service
@Transactional
public class KlausurTerminImportService {

    /** @param semesterName z. B. "WiSe 26/27" (das gewählte Semester) */
    public record Kontext(int semester, String semesterName) {
    }

    /** Ein Semester der Auswahl; {@code text} z. B. "S3 WiSe 26/27". */
    public record SemesterWahl(int nr, String text, boolean aktuell) {
    }

    /** Ein Modul zur Auswahl in der Vorschau. */
    public record ModulWahl(Long id, String name, String kuerzel, Pruefungsform art) {
        /** Das Kürzel, sonst der Name (Tabelle und Auswahl; der volle Name steht im Tooltip). */
        public String kurz() {
            return kuerzel == null || kuerzel.isBlank() ? name : kuerzel;
        }

        public String anzeige() {
            return kuerzel == null || kuerzel.isBlank() ? name : kuerzel + " – " + name;
        }
    }

    /** @param uebernommen neue Versuche und ersetzte Termine */
    public record Zusammenfassung(int uebernommen, int uebersprungen, int gesperrt) {
    }

    private final ModulRepository modulRepository;
    private final StudiengangRepository studiengangRepository;
    private final ModulService modulService;
    private final KlausurService klausurService;

    public KlausurTerminImportService(ModulRepository modulRepository, StudiengangRepository studiengangRepository, ModulService modulService,
                                      KlausurService klausurService) {
        this.modulRepository = modulRepository;
        this.studiengangRepository = studiengangRepository;
        this.modulService = modulService;
        this.klausurService = klausurService;
    }

    @Transactional(readOnly = true)
    public Kontext kontext(Long profilId) {
        return kontext(profilId, klausurService.aktuellesSemester(profilId));
    }

    /** Das gewählte Semester mit seinem Halbjahr (zum Vergleich mit dem Text aus Stine). */
    @Transactional(readOnly = true)
    public Kontext kontext(Long profilId, int semester) {
        SemesterDatum.Halbjahr h = SemesterDatum.halbjahr(semester, klausurService.aktuellesSemester(profilId), klausurService.heute());
        return new Kontext(semester, KlausurTerminParser.halbjahrText(h.jahr(), h.winter()));
    }

    /** Die Semester des Studienverlaufs wie im Klausur-Planer (mindestens Regelstudienzeit, aktuelles und höchstes eingeplantes Semester). */
    @Transactional(readOnly = true)
    public List<SemesterWahl> semester(Long profilId) {
        List<Modul> alle = modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(profilId);
        var profil = studiengangRepository.findById(profilId).orElse(null);
        int aktuell = klausurService.aktuellesSemester(profilId);
        int hoechstes = alle.stream().flatMap(m -> m.getVersuche().stream()).map(Versuch::getSemester).filter(java.util.Objects::nonNull)
                .mapToInt(Integer::intValue).max().orElse(0);
        int anzahl = Math.min(Studienverlauf.MAX_SEMESTER, Math.max(hoechstes, Math.max(profil == null ? 0 : profil.getRegelstudienzeit(), aktuell)));
        List<SemesterWahl> liste = new ArrayList<>();
        for (int n = 1; n <= anzahl; n++) {
            liste.add(new SemesterWahl(n, SemesterName.name(n, aktuell, klausurService.heute()), n == aktuell));
        }
        return liste;
    }

    /** Das Semester des Studienverlaufs, das zum Semester aus dem Text ("WiSe 26/27") passt; null = keins oder kein Semester im Text. */
    @Transactional(readOnly = true)
    public Integer semesterAusText(Long profilId, String textSemester) {
        if (textSemester == null) {
            return null;
        }
        return semester(profilId).stream().filter(w -> textSemester.equals(kontext(profilId, w.nr()).semesterName()))
                .map(SemesterWahl::nr).findFirst().orElse(null);
    }

    @Transactional(readOnly = true)
    public List<ModulWahl> module(Long profilId) {
        List<ModulWahl> liste = new ArrayList<>();
        for (Modul m : modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(profilId)) {
            liste.add(new ModulWahl(m.getId(), m.getName(), m.getKuerzel(), m.getPruefungsform()));
        }
        return liste;
    }

    /** Der Stand aller Module des Profils im aktuellen Semester (für {@link KlausurTerminPlan}). */
    @Transactional(readOnly = true)
    public Map<Long, KlausurTerminPlan.ModulStand> stand(Long profilId) {
        return stand(profilId, klausurService.aktuellesSemester(profilId));
    }

    /** Der Stand aller Module des Profils im gewählten Semester. */
    @Transactional(readOnly = true)
    public Map<Long, KlausurTerminPlan.ModulStand> stand(Long profilId, int aktuell) {
        Map<Long, KlausurTerminPlan.ModulStand> stand = new LinkedHashMap<>();
        for (Modul m : modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(profilId)) {
            List<KlausurTerminPlan.VersuchStand> imSemester = new ArrayList<>();
            // Die Nummer wie in der Versuchstabelle: ohne Semester zuerst, dann nach Semester, dann nach Id
            List<Versuch> reihenfolge = m.getVersuche().stream().sorted(java.util.Comparator
                    .comparing((Versuch v) -> v.getSemester() == null ? -1 : v.getSemester())
                    .thenComparing(Versuch::getId, java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()))).toList();
            for (Versuch v : reihenfolge) {
                if (v.getSemester() != null && v.getSemester() == aktuell) {
                    imSemester.add(new KlausurTerminPlan.VersuchStand(v.getId(), v.getErgebnis(), v.getTermin(), v.getPruefungsdatum(),
                            v.getPruefungsuhrzeit(), v.getPruefungsort(), reihenfolge.indexOf(v) + 1, v.getNote()));
                }
            }
            stand.put(m.getId(), new KlausurTerminPlan.ModulStand(m.getId(), m.getName(), m.getKuerzel(), m.getPruefungsform(),
                    m.getStatus() == de.studienplaner.model.ModulStatus.BESTANDEN, m.getVersuche().size(), m.getMaxVersuche(), imSemester,
                    m.getFehlversuche()));
        }
        return stand;
    }

    /** Die Prüfungsphase des aktuellen Semesters (nur für den Auswahlkalender; welche Tage gelten, entscheidet {@link #regeln}). */
    @Transactional(readOnly = true)
    public SemesterDatum.Pruefungsphase pruefungsphase(Long profilId) {
        return pruefungsphase(profilId, klausurService.aktuellesSemester(profilId));
    }

    /** Die Prüfungsphase des gewählten Semesters. */
    @Transactional(readOnly = true)
    public SemesterDatum.Pruefungsphase pruefungsphase(Long profilId, int semester) {
        return klausurService.pruefungsphase(semester, klausurService.aktuellesSemester(profilId));
    }

    /** Die Regeln für die Vorschau: Datum in der Prüfungsphase, alle Regeln von "einplanen". */
    public KlausurTerminPlan.Regeln regeln(Long profilId) {
        return regeln(profilId, klausurService.aktuellesSemester(profilId));
    }

    /** Die Regeln für das gewählte Semester. Hart gelten nur Datum, Versuchszahl und Modul (die prüft der Plan selbst). */
    public KlausurTerminPlan.Regeln regeln(Long profilId, int semester) {
        int aktuell = klausurService.aktuellesSemester(profilId);
        return new KlausurTerminPlan.Regeln() {
            @Override
            public String einplanFehler(Long modulId, int termin) {
                return null;
            }

            @Override
            public GeplantRegel.Folge geplantFolge(Long modulId, LocalDate datum) {
                return modulService.geplantFolge(modulId, semester, datum);
            }

            @Override
            public GeplantRegel.Folge geplantFolge(Long modulId, LocalDate datum, int termin) {
                return modulService.geplantFolge(modulId, semester, datum, termin);
            }

            @Override
            public GeplantRegel.Folge geplantAendern(Long versuchId, LocalDate datum) {
                return klausurService.geplantFolge(versuchId, datum);
            }

            @Override
            public GeplantRegel.Folge geplantNachLoeschen(Long versuchId, LocalDate datum) {
                return klausurService.geplantFolgeNachLoeschen(versuchId, datum);
            }

            @Override
            public String voraussetzungsWarnung(Long modulId) {
                return modulService.voraussetzungsWarnung(modulId, semester);
            }

            @Override
            public String gleicherTermin(Long modulId, LocalDate datum, java.time.LocalTime uhrzeit) {
                return modulService.gleicherTerminWarnung(modulId, semester, datum, uhrzeit);
            }

            @Override
            public String datumFehler(LocalDate datum) {
                try {
                    klausurService.datumPruefen(semester, aktuell, datum);
                    return null;
                } catch (IllegalArgumentException fehler) {
                    return fehler.getMessage();
                }
            }
        };
    }

    /** Das Modul über das Kürzel aus der Klammer, dann über die Nummer, dann über den Namen (Vergleich wie im Import); null = kein Treffer. */
    public static Long modulFinden(List<ModulWahl> module, KlausurTerminParser.Pruefung p) {
        for (String kuerzel : new String[] {p.kuerzel(), p.nummer()}) {
            String key = ImportAbgleich.schluessel(kuerzel);
            for (ModulWahl m : module) {
                if (key != null && key.equals(ImportAbgleich.schluessel(m.kuerzel()))) {
                    return m.id();
                }
            }
        }
        String name = titel(p.name());
        for (ModulWahl m : module) {
            if (!name.isEmpty() && name.equals(titel(m.name()))) {
                return m.id();
            }
        }
        return null;
    }

    private static String titel(String text) {
        return text == null ? "" : text.toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    /** Neues Modul aus der Vorschau (Name, Kürzel, Punkte); die Eingabeprüfung ist die des Modul-Formulars. */
    public Long modulAnlegen(Long profilId, String name, String kuerzel, int punkte) {
        ModulInfo info = new ModulInfo(kuerzel == null || kuerzel.isBlank() ? null : kuerzel.strip(), null, null, null, null, null, null,
                null, null, null, null);
        ModulEingabe eingabe = new ModulEingabe(name, punkte, null, null, Semesterlage.UNBEKANNT, false, null, null, null, info, null);
        return modulService.modulAnlegen(profilId, eingabe).id();
    }

    /**
     * Übernimmt alle gewählten Zeilen alles oder nichts. Bei {@code artAnpassen} bekommt ein Modul mit anderer Art die Art der
     * Prüfung als Prüfungsform.
     */
    public Zusammenfassung uebernehmen(Long profilId, List<KlausurTerminPlan.Zeile> zeilen, List<KlausurTerminPlan.Ergebnis> ergebnisse,
                                       boolean artAnpassen) {
        return uebernehmen(profilId, zeilen, ergebnisse, artAnpassen, false);
    }

    /** Wie oben; {@code bestaetigt}: Der Nutzer hat gewusst, dass ein geplanter Termin zum Fehlversuch wird (Regel "ein geplanter Versuch je Modul"). */
    public Zusammenfassung uebernehmen(Long profilId, List<KlausurTerminPlan.Zeile> zeilen, List<KlausurTerminPlan.Ergebnis> ergebnisse,
                                       boolean artAnpassen, boolean bestaetigt) {
        return uebernehmen(profilId, klausurService.aktuellesSemester(profilId), zeilen, ergebnisse, artAnpassen, bestaetigt);
    }

    /** Wie oben für das gewählte Semester. */
    public Zusammenfassung uebernehmen(Long profilId, int semester, List<KlausurTerminPlan.Zeile> zeilen,
                                       List<KlausurTerminPlan.Ergebnis> ergebnisse, boolean artAnpassen, boolean bestaetigt) {
        return uebernehmen(profilId, semester, zeilen, ergebnisse, artAnpassen, GeplantRegel.Wahl.von(bestaetigt));
    }

    /**
     * Wie oben mit der Wahl der Rückfrage. Mehrere neue Zeilen desselben Moduls sind erlaubt (zwei geplante Versuche): Ab der zweiten gilt
     * immer "beide geplant lassen", die Regel "ein geplanter Versuch" prüft nur gegen den Bestand.
     */
    public Zusammenfassung uebernehmen(Long profilId, int semester, List<KlausurTerminPlan.Zeile> zeilen,
                                       List<KlausurTerminPlan.Ergebnis> ergebnisse, boolean artAnpassen, GeplantRegel.Wahl wahl) {
        java.util.Set<Long> neuAngelegt = new java.util.HashSet<>();
        Kontext kontext = kontext(profilId, semester);
        int uebernommen = 0;
        int uebersprungen = 0;
        int gesperrt = 0;
        for (int i = 0; i < zeilen.size(); i++) {
            KlausurTerminPlan.Zeile z = zeilen.get(i);
            KlausurTerminPlan.Ergebnis e = ergebnisse.get(i);
            if (e.sperre() != null) {
                gesperrt++;
                continue;
            }
            if (!z.gewaehlt || e.aktion() == KlausurTerminPlan.Aktion.KEINE) {
                uebersprungen++;
                continue;
            }
            Modul modul = modulRepository.findById(z.modulId).orElseThrow();
            if (e.aktion() == KlausurTerminPlan.Aktion.ERSETZEN) {
                // Der vorhandene Eintrag wird aktualisiert, nie ein zweiter angelegt: Uhrzeit und Ort nur bei "Ersetzen?", der Termin wenn er sich ändert
                // Mit Ergebnis (Regel "Ergebnis ändern"): alle Werte der Zeile, das Ergebnis wird im selben Schritt gelöscht
                if (e.ergebnisWirdGeloescht() || e.verschiebt() || e.datumAendert() || z.ersetzen && e.frageErsetzen()) {
                    klausurService.terminSetzen(e.ersetzeVersuchId(), z.datum, z.uhrzeit, z.ort, wahl, e.ergebnisWirdGeloescht());
                }
                if (e.terminAendern()) {
                    modulService.versuchTerminAendern(e.ersetzeVersuchId(), e.termin());
                }
                modul.getVersuche().stream().filter(v -> e.ersetzeVersuchId().equals(v.getId())).findFirst()
                        .ifPresent(v -> v.setArt(z.art == Pruefungsform.KLAUSUR ? null : z.art));
                modulArtAnpassen(modul, z, artAnpassen && e.artAbweichung());
            } else {
                modulService.importVersuchAnlegen(z.modulId, kontext.semester(), e.termin(), z.datum, z.uhrzeit, z.ort, e.neuFehlversuch(),
                        neuAngelegt.add(z.modulId) ? wahl : GeplantRegel.Wahl.BEIDE_LASSEN);
                artSetzen(modul, z, e.termin(), kontext.semester(), artAnpassen && e.artAbweichung());
            }
            uebernommen++;
        }
        return new Zusammenfassung(uebernommen, uebersprungen, gesperrt);
    }

    /** Die Warnungen "<Modul> hat 2 geplante Versuche" für die Module der übernommenen Zeilen (für die Statusleiste). */
    @Transactional(readOnly = true)
    public List<String> zweiGeplant(List<KlausurTerminPlan.Zeile> zeilen, List<KlausurTerminPlan.Ergebnis> ergebnisse) {
        java.util.Set<Long> ids = new java.util.LinkedHashSet<>();
        for (int i = 0; i < zeilen.size(); i++) {
            if (zeilen.get(i).gewaehlt && zeilen.get(i).modulId != null && ergebnisse.get(i).sperre() == null
                    && ergebnisse.get(i).aktion() != KlausurTerminPlan.Aktion.KEINE) {
                ids.add(zeilen.get(i).modulId);
            }
        }
        return ids.stream().map(id -> GeplantRegel.zweiGeplantText(modulRepository.findById(id).orElseThrow()))
                .filter(java.util.Objects::nonNull).toList();
    }

    private static void artSetzen(Modul modul, KlausurTerminPlan.Zeile z, int termin, int semester, boolean modulAnpassen) {
        for (Versuch v : modul.getVersuche()) {
            if (v.getSemester() != null && v.getSemester() == semester
                    && v.getTermin() == termin && java.util.Objects.equals(z.datum, v.getPruefungsdatum())) {
                v.setArt(z.art == Pruefungsform.KLAUSUR ? null : z.art);
                if (z.datum == null && (v.getKommentar() == null || v.getKommentar().isBlank())) {
                    v.setKommentar(KlausurTerminPlan.OHNE_TERMIN); // der Hinweis steht auch am Eintrag
                }
            }
        }
        modulArtAnpassen(modul, z, modulAnpassen);
    }

    private static void modulArtAnpassen(Modul modul, KlausurTerminPlan.Zeile z, boolean anpassen) {
        if (anpassen) {
            modul.setPruefungsform(z.art);
        }
    }
}
