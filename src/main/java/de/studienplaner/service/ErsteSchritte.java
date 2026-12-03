package de.studienplaner.service;

import de.studienplaner.repository.JobRepository;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.LernplanRepository;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.ModulbereichRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * „Erste Schritte“ für neue Profile: eine kurze Checkliste, welche Grundlagen schon angelegt sind. Nichts wird gespeichert; erledigt heißt
 * „es gibt Daten dazu“, die Liste verschwindet also von selbst, wenn alles da ist. Gezeigt werden nur Punkte, deren Seite sichtbar ist
 * ({@link AppBereiche#sichtbar}).
 */
@Service
public class ErsteSchritte {

    /** Ein Punkt der Liste; {@code ziel} ist die Seite, auf der man ihn erledigt. */
    public enum Punkt {
        MODULBEREICHE(Navigationsziel.MODULBEREICHE),
        MODULE(Navigationsziel.MODULE),
        PRUEFUNG(Navigationsziel.KLAUSUREN),
        KALENDER(Navigationsziel.KALENDER),
        LERNPLAN(Navigationsziel.LERNPLANER),
        JOB(Navigationsziel.ARBEIT_JOBPROFILE);

        private final Navigationsziel ziel;

        Punkt(Navigationsziel ziel) {
            this.ziel = ziel;
        }

        public Navigationsziel ziel() {
            return ziel;
        }
    }

    /** Eine Zeile der Checkliste. */
    public record Zeile(Punkt punkt, boolean erledigt) { }

    private final ModulbereichRepository bereiche;
    private final ModulRepository module;
    private final KlausurService klausuren;
    private final KalendereintragRepository eintraege;
    private final LernplanRepository lernplaene;
    private final JobRepository jobs;

    public ErsteSchritte(ModulbereichRepository bereiche, ModulRepository module, KlausurService klausuren,
                         KalendereintragRepository eintraege, LernplanRepository lernplaene, JobRepository jobs) {
        this.bereiche = bereiche;
        this.module = module;
        this.klausuren = klausuren;
        this.eintraege = eintraege;
        this.lernplaene = lernplaene;
        this.jobs = jobs;
    }

    /** Die Zeilen der sichtbaren Punkte in fester Reihenfolge, mit dem Stand aus den Daten des Profils. */
    @Transactional(readOnly = true)
    public List<Zeile> zeilen(Long profilId) {
        Set<Punkt> da = EnumSet.noneOf(Punkt.class);
        if (!bereiche.findByStudiengangId(profilId).isEmpty()) {
            da.add(Punkt.MODULBEREICHE);
        }
        if (!module.findByStudiengangIdOrderByRegelsemesterAscNameAsc(profilId).isEmpty()) {
            da.add(Punkt.MODULE);
        }
        if (!klausuren.klausurUebersicht(profilId, true).isEmpty()) {
            da.add(Punkt.PRUEFUNG);
        }
        if (!eintraege.findByStudiengangId(profilId).isEmpty()) {
            da.add(Punkt.KALENDER);
        }
        if (!lernplaene.findByStudiengangIdOrderByIdAsc(profilId).isEmpty()) {
            da.add(Punkt.LERNPLAN);
        }
        if (!jobs.findByStudiengangId(profilId).isEmpty()) {
            da.add(Punkt.JOB);
        }
        return auswerten(da, AppBereiche::sichtbar);
    }

    /** Ist alles Sichtbare erledigt (oder gibt es nichts zu tun)? Die Anbindung für die XP macht ein späterer Teil. */
    @Transactional(readOnly = true)
    public boolean vollstaendig(Long profilId) {
        return zeilen(profilId).stream().allMatch(Zeile::erledigt);
    }

    /** Runde 15b: so viele offene Schritte zeigt das Menü höchstens (der Rest folgt, wenn diese erledigt sind). */
    public static final int ANGEZEIGT = 3;

    /** Rein: die ersten {@code max} offenen Zeilen in der Reihenfolge der Liste; Erledigtes fällt weg. */
    public static List<Zeile> naechste(List<Zeile> zeilen, int max) {
        return zeilen.stream().filter(z -> !z.erledigt()).limit(max).toList();
    }

    /** Rein: aus den vorhandenen Daten und der Sichtbarkeit die Zeilen. */
    public static List<Zeile> auswerten(Set<Punkt> vorhanden, Predicate<Navigationsziel> sichtbar) {
        List<Zeile> zeilen = new ArrayList<>();
        for (Punkt p : Punkt.values()) {
            if (sichtbar.test(p.ziel())) {
                zeilen.add(new Zeile(p, vorhanden.contains(p)));
            }
        }
        return zeilen;
    }
}
