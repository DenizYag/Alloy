package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.StudiengangRepository;
import de.studienplaner.repository.VersuchRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Klausurtermine pro Versuch und die Klausurübersicht. Alle Regeln stehen hier, die UI zeigt nur an.
 */
@Service
@Transactional
public class KlausurService {

    private static final LocalDate FRUEHESTES_DATUM = LocalDate.of(2000, 1, 1);
    private static final LocalDate SPAETESTES_DATUM = LocalDate.of(2100, 12, 31);

    private final VersuchRepository versuchRepository;
    private final ModulRepository modulRepository;
    private final StudiengangRepository studiengangRepository;
    // "Heute" kommt aus einer Clock, damit Tests ein festes Datum nutzen können.
    private final Clock uhr;

    public KlausurService(VersuchRepository versuchRepository, ModulRepository modulRepository,
                          StudiengangRepository studiengangRepository, ObjectProvider<Clock> uhr) {
        this.studiengangRepository = studiengangRepository;
        this.versuchRepository = versuchRepository;
        this.modulRepository = modulRepository;
        this.uhr = uhr.getIfAvailable(Clock::systemDefaultZone);
    }

    /**
     * Speichert den Termin eines Versuchs. Alles leer = Termin entfernen. Uhrzeit oder Ort ohne
     * Datum ist ein Fehler. Ein leerer Ort wird zu null.
     */
    public void terminSetzen(Long versuchId, LocalDate datum, LocalTime uhrzeit, String ort) {
        terminSetzen(versuchId, datum, uhrzeit, ort, false);
    }

    /**
     * Wie oben mit der Regel "ein geplanter Versuch je Modul" ({@link GeplantRegel}): Wird das Datum nach den Termin eines anderen
     * geplanten Versuchs gelegt, wird dieser zum Fehlversuch, aber nur mit {@code bestaetigt} (sonst {@link GeplantRegel.Bestaetigung},
     * nichts ist geändert).
     */
    public void terminSetzen(Long versuchId, LocalDate datum, LocalTime uhrzeit, String ort, boolean bestaetigt) {
        terminSetzen(versuchId, datum, uhrzeit, ort, bestaetigt, false);
    }

    /**
     * Wie oben; {@code ergebnisLoeschen}: Der Nutzer hat die Rückfrage "Ergebnis ändern" bestätigt, das Ergebnis des Versuchs wird gelöscht
     * (er ist wieder geplant). Alles oder nichts: bei einem Fehler bleibt auch das Ergebnis.
     */
    public void terminSetzen(Long versuchId, LocalDate datum, LocalTime uhrzeit, String ort, boolean bestaetigt, boolean ergebnisLoeschen) {
        terminSetzen(versuchId, datum, uhrzeit, ort, GeplantRegel.Wahl.von(bestaetigt), ergebnisLoeschen);
    }

    /** Wie oben mit der Wahl der Rückfrage; {@code BEIDE_LASSEN} lässt den anderen geplanten Versuch geplant (zwei geplante Versuche). */
    public void terminSetzen(Long versuchId, LocalDate datum, LocalTime uhrzeit, String ort, GeplantRegel.Wahl wahl, boolean ergebnisLoeschen) {
        Versuch versuch = versuchLaden(versuchId);
        if (ergebnisLoeschen && versuch.getErgebnis() != Versuchsergebnis.GEPLANT) {
            ModulService.ergebnisLoeschen(versuch);
        }
        String bereinigterOrt = terminPruefen(datum, uhrzeit, ort);
        if (datum == null && uhrzeit == null && bereinigterOrt == null) {
            terminLoeschen(versuch);
            return;
        }
        // Das Datum muss in der Prüfungsphase des Semesters liegen; ohne Semester gibt es kein Datum. Ein unverändertes
        // Datum wird nicht neu geprüft: Alte Daten außerhalb bleiben (mit Warnung), Uhrzeit und Ort bleiben änderbar.
        if (!java.util.Objects.equals(datum, versuch.getPruefungsdatum())) {
            pruefeDatumInPhase(versuch.getSemester(), versuch.getModul().getStudiengang().getAktuellesSemester(),
                    heute(), datum);
            if (datum != null && versuch.getErgebnis() == de.studienplaner.model.Versuchsergebnis.GEPLANT) {
                GeplantRegel.Folge folge = GeplantRegel.pruefen(versuch.getModul(), versuch, versuch.getSemester(), datum);
                if (folge.aktion() == GeplantRegel.Aktion.DURCHFALLEN) {
                    GeplantRegel.anwenden(versuch.getModul(), folge.alt(), folge, wahl);
                }
            }
        }
        versuch.setPruefungsdatum(datum);
        versuch.setPruefungsuhrzeit(uhrzeit);
        versuch.setPruefungsort(bereinigterOrt);
    }

    /** Was ein neuer Termin am {@code datum} für diesen Versuch bedeutet (Regel "ein geplanter Versuch je Modul"), für die Rückfrage. */
    @Transactional(readOnly = true)
    public GeplantRegel.Folge geplantFolge(Long versuchId, LocalDate datum) {
        Versuch versuch = versuchLaden(versuchId);
        if (versuch.getErgebnis() != de.studienplaner.model.Versuchsergebnis.GEPLANT) {
            return new GeplantRegel.Folge(GeplantRegel.Aktion.KEINE, null, 0, null, 0, 0, null);
        }
        return GeplantRegel.pruefen(versuch.getModul(), versuch, versuch.getSemester(), datum);
    }

    /**
     * Was das Löschen des Ergebnisses dieses Versuchs mit einem Termin am {@code datum} bedeutet, gerechnet "als wäre er geplant": fällt dadurch
     * ein anderer geplanter Versuch des Moduls durch? Für die Vorschau des Klausur-Termin-Imports; es wird nichts geändert. Hat der Versuch kein
     * Ergebnis oder lässt es sich nicht löschen, ist die Aktion KEINE.
     */
    @Transactional(readOnly = true)
    public GeplantRegel.Folge geplantFolgeNachLoeschen(Long versuchId, LocalDate datum) {
        Versuch versuch = versuchLaden(versuchId);
        if (versuch.getErgebnis() == de.studienplaner.model.Versuchsergebnis.GEPLANT || ModulService.zuruecksetzenSperre(versuch) != null) {
            return new GeplantRegel.Folge(GeplantRegel.Aktion.KEINE, null, 0, null, 0, 0, null);
        }
        return GeplantRegel.nachLoeschen(versuch.getModul(), versuch, datum);
    }

    /** Die Statusleisten-Warnung "<Modul> hat 2 geplante Versuche" für das Modul dieses Versuchs; null = keine. */
    @Transactional(readOnly = true)
    public String zweiGeplantText(Long versuchId) {
        return GeplantRegel.zweiGeplantText(versuchLaden(versuchId).getModul());
    }

    /** Die Art des Versuchs; ohne Eintrag gilt Klausur. */
    @Transactional(readOnly = true)
    public de.studienplaner.model.Pruefungsform art(Long versuchId) {
        return versuchLaden(versuchId).getArtOderKlausur();
    }

    /** Setzt die Art des Versuchs; Klausur wird als "leer" gespeichert (null gilt überall als Klausur). */
    public void artSetzen(Long versuchId, de.studienplaner.model.Pruefungsform art) {
        versuchLaden(versuchId).setArt(art == null || art == de.studienplaner.model.Pruefungsform.KLAUSUR ? null : art);
    }

    /**
     * Die Regeln für Datum, Uhrzeit und Ort an einer Stelle (auch für ModulService.einplanen).
     *
     * @return der bereinigte Ort (leer = null)
     */
    public static String terminPruefen(LocalDate datum, LocalTime uhrzeit, String ort) {
        String bereinigterOrt = ort == null || ort.isBlank() ? null : ort.strip();
        if (datum == null && uhrzeit == null && bereinigterOrt == null) {
            return null;
        }
        if (datum == null) {
            throw new IllegalArgumentException(Sprache.t("Trage zuerst ein Datum ein.", "Enter a date first."));
        }
        if (datum.isBefore(FRUEHESTES_DATUM) || datum.isAfter(SPAETESTES_DATUM)) {
            throw new IllegalArgumentException(Sprache.t("Das Datum ist ungültig.", "The date is invalid."));
        }
        if (bereinigterOrt != null && bereinigterOrt.length() > Versuch.MAX_ORT_LAENGE) {
            throw new IllegalArgumentException(Sprache.t("Der Ort darf höchstens 100 Zeichen haben.", "The location may have at most 100 characters."));
        }
        return bereinigterOrt;
    }

    /**
     * Das Datum muss in der Prüfungsphase des Semesters liegen (beide Grenzen gehören dazu). Ohne Semester gibt es
     * kein Datum. Ein leeres Datum (null) ist immer erlaubt. Auch für ModulService.einplanen.
     */
    public static void pruefeDatumInPhase(Integer semester, int aktuellesSemester, LocalDate heute, LocalDate datum) {
        if (datum == null) {
            return;
        }
        if (semester == null) {
            throw new IllegalArgumentException(Sprache.t("Ohne Semester gibt es kein Datum. Wähle zuerst ein Semester.", "Without a semester there is no date. Choose a semester first."));
        }
        SemesterDatum.Pruefungsphase phase = SemesterDatum.pruefungsphase(semester, aktuellesSemester, heute);
        if (!phase.enthaelt(datum)) {
            throw new IllegalArgumentException(Sprache.t("Das Datum liegt nicht in der Prüfungsphase ("
                    + phase.text() + "). Wähle ein anderes Datum.", "The date is not within the exam period ("
                    + phase.text() + "). Choose another date."));
        }
    }

    /** Wie oben mit der Uhr dieses Services (für das Formular: Tage außerhalb sind dort nicht wählbar). */
    public void datumPruefen(Integer semester, int aktuellesSemester, LocalDate datum) {
        pruefeDatumInPhase(semester, aktuellesSemester, heute(), datum);
    }

    /** Die Prüfungsphase eines Fachsemesters (für den Auswahlkalender im Formular). */
    public SemesterDatum.Pruefungsphase pruefungsphase(int semester, int aktuellesSemester) {
        return SemesterDatum.pruefungsphase(semester, aktuellesSemester, heute());
    }

    /**
     * Speichert den Notenspiegel eines Versuchs (nur bei Ergebnis BESTANDEN oder NICHT_BESTANDEN).
     * Fehlende Stufen und null zählen als 0 und werden nicht gespeichert; sind alle leer, wird er gelöscht.
     */
    public void notenspiegelSetzen(Long versuchId, Map<String, Integer> werte) {
        Versuch versuch = versuchLaden(versuchId);
        if (versuch.getErgebnis() == Versuchsergebnis.GEPLANT) {
            throw new IllegalArgumentException(Sprache.t("Den Notenspiegel kannst du erst nach dem Ergebnis eintragen.", "You can enter the grade distribution only after the result."));
        }
        Map<String, Integer> neu = new LinkedHashMap<>();
        for (String note : Notenspiegel.NOTEN) {
            Integer n = werte == null ? null : werte.get(note);
            if (n == null) {
                continue;
            }
            if (n < 0 || n > 99999) {
                throw new IllegalArgumentException(Sprache.t("Im Notenspiegel sind nur Zahlen von 0 bis 99999 erlaubt.", "Only numbers from 0 to 99999 are allowed in the grade distribution."));
            }
            neu.put(note, n);
        }
        for (String schluessel : werte == null ? java.util.Set.<String>of() : werte.keySet()) {
            if (!Notenspiegel.NOTEN.contains(schluessel)) {
                throw new IllegalArgumentException(Sprache.t("Unbekannte Note im Notenspiegel: ", "Unknown grade in the grade distribution: ") + schluessel);
            }
        }
        versuch.getNotenspiegel().clear();
        versuch.getNotenspiegel().putAll(neu);
    }

    /** Der gespeicherte Notenspiegel (leer = keiner). */
    @Transactional(readOnly = true)
    public Map<String, Integer> notenspiegel(Long versuchId) {
        return new LinkedHashMap<>(versuchLaden(versuchId).getNotenspiegel());
    }

    /** Das heutige Datum laut Clock (Vorauswahl im Formular). */
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.SUPPORTS) // nur die Uhr lesen: keine Transaktion nötig
    public LocalDate heute() {
        return LocalDate.now(uhr);
    }

    /** Setzt Datum, Uhrzeit und Ort des Versuchs auf null. */
    public void terminEntfernen(Long versuchId) {
        terminLoeschen(versuchLaden(versuchId));
    }

    /** Der geplante Versuch des Moduls ohne Prüfungstermin ({@link PlanerEinstiegWahl}); leer, wenn es keinen gibt. */
    @Transactional(readOnly = true)
    public java.util.Optional<KlausurZeile> geplanterVersuchOhneTermin(Long studiengangId, long modulId) {
        return PlanerEinstiegWahl.offenerVersuch(klausurUebersicht(studiengangId, false), modulId);
    }

    /**
     * JEDER Versuch ist eine eigene Zeile, auch ohne Datum: alle GEPLANTEN Versuche (auch mehrere desselben Moduls,
     * auch zwei Termine im selben Semester) und - nur bei auchMitErgebnis - ALLE Versuche mit Ergebnis (bestanden und
     * nicht bestanden), unabhängig vom Datum. Der Haken blendet also nur Ergebnisse aus. Versuche ohne Semester
     * (z. B. anerkannte Module) landen in KlausurGruppen unter "Ohne Semester". Die Sortierung nach Semestern
     * übernimmt KlausurGruppen.
     */
    @Transactional(readOnly = true)
    public List<KlausurZeile> klausurUebersicht(Long studiengangId, boolean auchMitErgebnis) {
        LocalDate heute = LocalDate.now(uhr);
        List<KlausurZeile> geplant = new ArrayList<>();
        List<KlausurZeile> vergangen = new ArrayList<>();
        for (Modul modul : modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId)) {
            List<Versuch> reihenfolge = modul.getVersuche().stream()
                    .sorted(ModulService.VERSUCH_REIHENFOLGE).toList();
            for (int i = 0; i < reihenfolge.size(); i++) {
                Versuch v = reihenfolge.get(i);
                if (v.getErgebnis() == Versuchsergebnis.GEPLANT) {
                    // Die Prüfungsphasen-Warnung steckt in der zentralen Warnliste (Fall 8).
                    List<Warnung> warnungen = new ArrayList<>(ModulService.warnungenMitFeld(modul, v, heute));
                    geplant.add(zeile(modul, v, FehlversuchService.versuchNummer(modul, v), heute, warnungen));
                } else if (auchMitErgebnis) {
                    List<Warnung> warnungen = new ArrayList<>();
                    String phase = ModulService.pruefungsphaseWarnung(modul, v, heute);
                    if (phase != null) {
                        warnungen.add(new Warnung(WarnFeld.DATUM, phase));
                    }
                    Versuch gleich = GeplantRegel.gleicherTermin(modul, v, v.getSemester(), v.getPruefungsdatum(), v.getPruefungsuhrzeit());
                    if (gleich != null) {
                        warnungen.add(new Warnung(WarnFeld.DATUM, GeplantText.gleicherTermin(ModulService.semesterMitTermin(gleich,
                                modul.getStudiengang().getAktuellesSemester(), heute()))));
                    }
                    vergangen.add(zeile(modul, v, FehlversuchService.versuchNummer(modul, v), heute, warnungen));
                }
            }
        }
        geplant.sort(Comparator
                .comparing((KlausurZeile z) -> z.datum() == null)
                .thenComparing(KlausurZeile::datum, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
                .thenComparing(KlausurZeile::uhrzeit, Comparator.nullsLast(Comparator.<LocalTime>naturalOrder()))
                .thenComparing(KlausurZeile::semester, Comparator.nullsLast(Comparator.<Integer>naturalOrder()))
                .thenComparing(KlausurZeile::terminNr, Comparator.nullsLast(Comparator.<Integer>naturalOrder()))
                .thenComparing(KlausurZeile::modulName));
        vergangen.sort(Comparator.comparing(KlausurZeile::datum, Comparator.nullsLast(Comparator.<LocalDate>reverseOrder()))
                .thenComparing(KlausurZeile::modulName));
        List<KlausurZeile> alle = new ArrayList<>(geplant);
        alle.addAll(vergangen);
        return alle;
    }

    private static KlausurZeile zeile(Modul modul, Versuch v, int nummer, LocalDate heute,
                                      List<Warnung> markierungen) {
        Long resttage = v.getPruefungsdatum() == null ? null
                : ChronoUnit.DAYS.between(heute, v.getPruefungsdatum());
        return new KlausurZeile(v.getId(), modul.getId(), modul.getName(), v.getSemester(),
                v.getSemester() == null ? null : SemesterDatum.lage(v.getSemester(), modul.getStudiengang().getAktuellesSemester(), heute),
                v.getSemester() == null ? null : v.getTermin(), nummer, modul.getMaxVersuche(), v.getErgebnis(),
                v.getPruefungsdatum(), v.getPruefungsuhrzeit(), v.getPruefungsort(), resttage, resttageText(resttage),
                markierungen.stream().map(Warnung::text).toList(),
                v.getErgebnis() == Versuchsergebnis.BESTANDEN ? v.getNote() : null, markierungen);
    }

    /** Wo ein Versuch hingehört: Profil, Modul, Semester und Prüfungstag (für die Lernbilanz im Seitenpanel). */
    public record VersuchKopf(Long profilId, Long modulId, Integer semester, LocalDate datum) { }

    @Transactional(readOnly = true)
    public VersuchKopf versuchKopf(Long versuchId) {
        Versuch v = versuchLaden(versuchId);
        return new VersuchKopf(v.getModul().getStudiengang().getId(), v.getModul().getId(), v.getSemester(), v.getPruefungsdatum());
    }

    /** Werte für das Statistik-Feld rechts in der Klausurübersicht (rechnet der Service, die UI zeigt nur an). */
    @Transactional(readOnly = true)
    public KlausurStatistik klausurStatistik(Long versuchId) {
        Versuch v = versuchLaden(versuchId);
        Modul modul = v.getModul();
        String semesterTermin = v.getSemester() == null ? Sprache.t("Ohne Semester", "No semester")
                : SemesterName.name(v.getSemester(), modul.getStudiengang().getAktuellesSemester(), heute()) + " · "
                + (Sprache.englisch() ? "date " + v.getTermin() : v.getTermin() + ". Termin");
        String versuchText = Sprache.t("Versuch " + FehlversuchService.versuchNummer(modul, v) + " von " + modul.getMaxVersuche(),
                "Attempt " + FehlversuchService.versuchNummer(modul, v) + " of " + modul.getMaxVersuche());
        Map<String, Integer> spiegel = new LinkedHashMap<>(v.getNotenspiegel());
        boolean hat = v.getErgebnis() != Versuchsergebnis.GEPLANT && Notenspiegel.teilnehmer(spiegel) > 0;
        if (!hat) {
            return new KlausurStatistik(modul.getName(), v.getPruefungsdatum(), semesterTermin, versuchText,
                    v.getErgebnis(), false, 0, 0, null, 0, null, null, null, null, null, null, Map.of(), null);
        }
        String eigeneNote = null;
        Integer top = null;
        Integer besser = null;
        Double stufe = null;
        if (v.getErgebnis() == Versuchsergebnis.BESTANDEN) {
            if (v.getNote() == null) {
                eigeneNote = "B";
            } else {
                stufe = v.getNote();
                eigeneNote = Notenspiegel.schluessel(stufe) != null ? Notenspiegel.schluessel(stufe)
                        : String.format(java.util.Locale.GERMANY, "%.1f", stufe);
                Notenspiegel.Prozentrang rang = Notenspiegel.berechnen(spiegel, stufe);
                top = rang.prozent();
                besser = rang.besserAlsProzent();
            }
        } else {
            eigeneNote = "5,0";
            stufe = 5.0;
        }
        return new KlausurStatistik(modul.getName(), v.getPruefungsdatum(), semesterTermin, versuchText,
                v.getErgebnis(), true, Notenspiegel.teilnehmer(spiegel), Notenspiegel.bestanden(spiegel),
                Notenspiegel.bestandenProzent(spiegel), Notenspiegel.durchgefallen(spiegel),
                Notenspiegel.durchgefallenProzent(spiegel), Notenspiegel.durchschnittAlle(spiegel),
                Notenspiegel.durchschnitt(spiegel), eigeneNote, top, besser, spiegel, Notenspiegel.schluessel(stufe));
    }

    /**
     * Die geplanten Klausuren des aktuellen Semesters (Ergebnis GEPLANT), nach Datum aufsteigend (dann Uhrzeit,
     * Modulname), Versuche ohne Datum zuletzt. Für das rechte Feld der Klausurübersicht, wenn nichts gewählt ist.
     */
    @Transactional(readOnly = true)
    public List<KlausurZeile> aktuelleKlausuren(Long studiengangId) {
        int aktuell = Math.max(1, studiengangRepository.findById(studiengangId)
                .map(st -> st.getAktuellesSemester()).orElse(1));
        return klausurUebersicht(studiengangId, false).stream()
                .filter(z -> z.ergebnis() == Versuchsergebnis.GEPLANT && z.semester() != null && z.semester() == aktuell)
                .sorted(Comparator
                        .comparing((KlausurZeile z) -> z.datum() == null)
                        .thenComparing(KlausurZeile::datum, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
                        .thenComparing(KlausurZeile::uhrzeit, Comparator.nullsLast(Comparator.<LocalTime>naturalOrder()))
                        .thenComparing(KlausurZeile::modulName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Das aktuelle Semester des Profils (für den Titel "Aktuelle Klausuren · Semester 3"). */
    @Transactional(readOnly = true)
    public int aktuellesSemester(Long studiengangId) {
        return Math.max(1, studiengangRepository.findById(studiengangId).map(st -> st.getAktuellesSemester()).orElse(1));
    }

    /** Die Klausurübersicht gruppiert: Semester absteigend mit Kopfzeilen (siehe KlausurGruppen). */
    @Transactional(readOnly = true)
    public List<KlausurGruppen.Eintrag> klausurGruppen(Long studiengangId, boolean auchMitErgebnis) {
        int aktuell = studiengangRepository.findById(studiengangId)
                .map(s -> s.getAktuellesSemester()).orElse(1);
        return KlausurGruppen.gruppieren(klausurUebersicht(studiengangId, auchMitErgebnis), aktuell, heute());
    }

    static String resttageText(Long tage) {
        if (tage == null) {
            return Sprache.t("kein Termin", "no date");
        }
        if (tage == 0) {
            return Sprache.t("heute", "today");
        }
        if (tage == 1) {
            return Sprache.t("morgen", "tomorrow");
        }
        if (tage == -1) {
            return Sprache.t("gestern", "yesterday");
        }
        if (Sprache.englisch()) {
            return tage > 0 ? "in " + tage + " days" : (-tage) + " days ago";
        }
        return tage > 0 ? "in " + tage + " Tagen" : "vor " + (-tage) + " Tagen";
    }

    private static void terminLoeschen(Versuch versuch) {
        versuch.setPruefungsdatum(null);
        versuch.setPruefungsuhrzeit(null);
        versuch.setPruefungsort(null);
    }

    private Versuch versuchLaden(Long versuchId) {
        if (versuchId == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte zuerst einen Versuch auswählen.", "Please choose an attempt first."));
        }
        return versuchRepository.findById(versuchId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Der Versuch wurde nicht gefunden."));
    }
}
