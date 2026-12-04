package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Runde 15: Die Kategorie „Job“ in der Finanz-Auswahl (rein, ohne JavaFX und Spring). „Job“ ist keine eigene Wahl mehr, sondern der ausklappbare
 * Eintrag „Job ›“ mit den Job-Profilen darunter; eine Wahl ergibt Kategorie „Job“ plus Job-Profil. Gibt es den Bereich Arbeit nicht
 * ({@code mitJobs} false), bleibt „Job“ eine Kategorie wie jede andere.
 */
public final class JobKategorieAuswahl {

    /** Der ausklappbare Eintrag in der Auswahl. */
    public static final String GRUPPE = LohnAbgleich.KATEGORIE + " ›";
    /** Altbestand: Kategorie „Job“ ohne Job-Profil. */
    public static final String OHNE_PROFIL = LohnAbgleich.KATEGORIE + Sprache.t(" (ohne Profil)", " (no profile)");
    /** Filter-Eintrag je Profil: „Job › Beispielcafé“. */
    private static final String FILTER_PRAEFIX = GRUPPE + " ";

    /** Ein Untereintrag von „Job ›“; {@code jobId} null = Hinweis ohne Wahl (es gibt kein Profil, oder die Buchung kann keins haben). */
    public record Unter(Long jobId, String text) {
        public boolean waehlbar() {
            return jobId != null;
        }
    }

    private JobKategorieAuswahl() {
    }

    public static boolean istJob(String kategorie) {
        return kategorie != null && LohnAbgleich.KATEGORIE.equalsIgnoreCase(kategorie.strip());
    }

    /** Die Einträge der Kategorie-Auswahl: „Job“ wird zu „Job ›“ (nur mit Arbeit). */
    public static List<String> eintraege(List<String> kategorien, boolean mitJobs) {
        return kategorien.stream().map(k -> mitJobs && istJob(k) ? GRUPPE : k).toList();
    }

    /** Öffnet diese Wahl oder Eingabe die Job-Profile? („Job ›“ oder „Job“ eingetippt; ohne Arbeit nie.) */
    public static boolean zeigtProfile(String eingabe, boolean mitJobs) {
        return mitJobs && eingabe != null && (GRUPPE.equals(eingabe.strip()) || istJob(eingabe));
    }

    /**
     * Die Untereinträge von „Job ›“: je Job-Profil einer; ohne Profil der Hinweis „Noch kein Job-Profil“. Kann die Buchung kein Profil haben
     * (Ausgabe oder monatlich wiederholt, {@link LohnAbgleich#kandidat}), nur ein Hinweis.
     */
    public static List<Unter> unter(List<JobService.JobName> jobs, boolean lohnEinnahme) {
        if (jobs.isEmpty()) {
            return List.of(new Unter(null, LohnBudgetText.KEIN_JOB_PROFIL));
        }
        if (!lohnEinnahme) {
            return List.of(new Unter(null, LohnBudgetText.NUR_EINMALIGE_EINNAHME));
        }
        return jobs.stream().map(j -> new Unter(j.id(), j.name())).toList();
    }

    /** Der Text der Kategorie einer Buchung: der Name des Job-Profils, ohne Profil „Job (ohne Profil)“, sonst die Kategorie. */
    public static String anzeige(String kategorie, Long jobId, Map<Long, String> jobNamen, boolean mitJobs) {
        if (!mitJobs || !istJob(kategorie)) {
            return kategorie;
        }
        String name = jobId == null ? null : jobNamen.get(jobId);
        return name != null ? name : OHNE_PROFIL;
    }

    /** Die Filter-Einträge (ohne „Alle Kategorien“): „Job“ als Gruppe und gleich danach „Job › Name“ je Profil. */
    public static List<String> filter(List<String> kategorien, List<JobService.JobName> jobs, boolean mitJobs) {
        List<String> liste = new ArrayList<>();
        for (String k : kategorien) {
            liste.add(k);
            if (mitJobs && istJob(k)) {
                jobs.forEach(j -> liste.add(FILTER_PRAEFIX + j.name()));
            }
        }
        return liste;
    }

    /** Passt eine Buchung zum Filter? null = alle; „Job“ = alle Job-Buchungen; „Job › Name“ = nur die dieses Profils. */
    public static boolean passt(String filter, String kategorie, Long jobId, Map<Long, String> jobNamen) {
        if (filter == null) {
            return true;
        }
        if (filter.startsWith(FILTER_PRAEFIX)) {
            return istJob(kategorie) && jobId != null && filter.equals(FILTER_PRAEFIX + jobNamen.get(jobId));
        }
        return filter.equals(kategorie);
    }

    /** Die Kategorie hinter einem Eintrag (für die Farbe): „Job ›“, „Job › Name“ und „Job (ohne Profil)“ sind „Job“. */
    public static String kategorie(String eintrag) {
        return eintrag != null && (eintrag.equals(GRUPPE) || eintrag.startsWith(FILTER_PRAEFIX) || eintrag.equals(OHNE_PROFIL))
                ? LohnAbgleich.KATEGORIE : eintrag;
    }
}
