package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.ModulRepository;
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
import java.util.List;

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
    // "Heute" kommt aus einer Clock, damit Tests ein festes Datum nutzen können.
    private final Clock uhr;

    public KlausurService(VersuchRepository versuchRepository, ModulRepository modulRepository,
                          ObjectProvider<Clock> uhr) {
        this.versuchRepository = versuchRepository;
        this.modulRepository = modulRepository;
        this.uhr = uhr.getIfAvailable(Clock::systemDefaultZone);
    }

    /**
     * Speichert den Termin eines Versuchs. Alles leer = Termin entfernen. Uhrzeit oder Ort ohne
     * Datum ist ein Fehler. Ein leerer Ort wird zu null.
     */
    public void terminSetzen(Long versuchId, LocalDate datum, LocalTime uhrzeit, String ort) {
        Versuch versuch = versuchLaden(versuchId);
        String bereinigterOrt = ort == null || ort.isBlank() ? null : ort.strip();
        if (datum == null && uhrzeit == null && bereinigterOrt == null) {
            terminLoeschen(versuch);
            return;
        }
        if (datum == null) {
            throw new IllegalArgumentException("Gib zuerst ein Datum an.");
        }
        if (datum.isBefore(FRUEHESTES_DATUM) || datum.isAfter(SPAETESTES_DATUM)) {
            throw new IllegalArgumentException("Das Datum ist ungültig.");
        }
        if (bereinigterOrt != null && bereinigterOrt.length() > Versuch.MAX_ORT_LAENGE) {
            throw new IllegalArgumentException("Der Ort darf höchstens 100 Zeichen haben.");
        }
        versuch.setPruefungsdatum(datum);
        versuch.setPruefungsuhrzeit(uhrzeit);
        versuch.setPruefungsort(bereinigterOrt);
    }

    /** Das heutige Datum laut Clock (Vorauswahl im Formular). */
    public LocalDate heute() {
        return LocalDate.now(uhr);
    }

    /** Setzt Datum, Uhrzeit und Ort des Versuchs auf null. */
    public void terminEntfernen(Long versuchId) {
        terminLoeschen(versuchLaden(versuchId));
    }

    /**
     * Pro Modul höchstens EINE Zeile für geplante Versuche: der GEPLANTE Versuch mit dem kleinsten
     * Semester ab dem aktuellen Semester; gibt es keinen, der GEPLANTE mit dem größten Semester davor
     * (überfällig). Weitere geplante Versuche des Moduls erscheinen als Hinweise in den Warnungen.
     * Reihenfolge: Zeilen mit Datum (Datum, Uhrzeit), Zeilen ohne Datum (Semester, Modulname), dann
     * - nur bei auchMitErgebnis - Versuche mit Ergebnis und Datum (Datum absteigend).
     */
    @Transactional(readOnly = true)
    public List<KlausurZeile> klausurUebersicht(Long studiengangId, boolean auchMitErgebnis) {
        LocalDate heute = LocalDate.now(uhr);
        List<KlausurZeile> geplant = new ArrayList<>();
        List<KlausurZeile> vergangen = new ArrayList<>();
        for (Modul modul : modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId)) {
            List<Versuch> reihenfolge = modul.getVersuche().stream()
                    .sorted(ModulService.VERSUCH_REIHENFOLGE).toList();
            int aktuell = Math.max(1, modul.getStudiengang().getAktuellesSemester());
            List<Versuch> offene = reihenfolge.stream()
                    .filter(v -> v.getErgebnis() == Versuchsergebnis.GEPLANT && v.getSemester() != null)
                    .toList();
            // offene ist nach (Semester, Termin) sortiert: der erste ab dem aktuellen Semester ist der kleinste
            // solche, sonst der letzte davor (überfällig).
            Versuch relevant = offene.stream().filter(v -> v.getSemester() >= aktuell).findFirst()
                    .orElse(offene.isEmpty() ? null : offene.get(offene.size() - 1));
            if (relevant != null) {
                List<String> warnungen = new ArrayList<>(ModulService.warnungen(modul, relevant, heute));
                for (Versuch anderer : offene) {
                    if (anderer == relevant) {
                        continue;
                    }
                    String semester = anderer.getSemester() + " ("
                            + modul.getStudiengang().semesterlage(anderer.getSemester()).getKuerzel() + ")"
                            + (anderer.getTermin() == 2 ? ", 2. Termin" : "");
                    warnungen.add(ModulService.vorher(relevant, anderer)
                            ? "Das Modul ist auch für Semester " + semester + " eingeplant."
                            : "Für Semester " + semester + " ist noch ein Versuch ohne Ergebnis offen.");
                }
                geplant.add(zeile(modul, relevant, reihenfolge.indexOf(relevant) + 1, heute, warnungen));
            }
            if (auchMitErgebnis) {
                for (int i = 0; i < reihenfolge.size(); i++) {
                    Versuch v = reihenfolge.get(i);
                    if (v.getErgebnis() != Versuchsergebnis.GEPLANT && v.getPruefungsdatum() != null) {
                        vergangen.add(zeile(modul, v, i + 1, heute, List.of()));
                    }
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
        vergangen.sort(Comparator.comparing(KlausurZeile::datum).reversed()
                .thenComparing(KlausurZeile::modulName));
        List<KlausurZeile> alle = new ArrayList<>(geplant);
        alle.addAll(vergangen);
        return alle;
    }

    private static KlausurZeile zeile(Modul modul, Versuch v, int nummer, LocalDate heute,
                                      List<String> warnungen) {
        Long resttage = v.getPruefungsdatum() == null ? null
                : ChronoUnit.DAYS.between(heute, v.getPruefungsdatum());
        return new KlausurZeile(v.getId(), modul.getId(), modul.getName(), v.getSemester(),
                v.getSemester() == null ? null : modul.getStudiengang().semesterlage(v.getSemester()),
                v.getSemester() == null ? null : v.getTermin(), nummer, modul.getMaxVersuche(), v.getErgebnis(), v.getPruefungsdatum(),
                v.getPruefungsuhrzeit(), v.getPruefungsort(), resttage, resttageText(resttage), warnungen);
    }

    static String resttageText(Long tage) {
        if (tage == null) {
            return "kein Termin";
        }
        if (tage == 0) {
            return "heute";
        }
        if (tage == 1) {
            return "morgen";
        }
        if (tage == -1) {
            return "gestern";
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
            throw new IllegalArgumentException("Bitte zuerst einen Versuch auswählen.");
        }
        return versuchRepository.findById(versuchId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Der Versuch mit der Id " + versuchId + " wurde nicht gefunden."));
    }
}
