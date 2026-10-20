package de.studienplaner.service;

/**
 * Filter "Job" im Arbeit: alle Termine, die eines bestimmten Jobs oder die ohne Job.
 */
public record JobFilter(Art art, Long jobId) {

    /** Was der Filter zeigt. */
    public enum Art { ALLE, OHNE_JOB, JOB }

    public static final JobFilter ALLE = new JobFilter(Art.ALLE, null);
    public static final JobFilter OHNE_JOB = new JobFilter(Art.OHNE_JOB, null);

    public static JobFilter job(Long jobId) {
        return new JobFilter(Art.JOB, jobId);
    }

    /** Passt ein Termin (mit dieser Job-Id, null = ohne Job) zum Filter? */
    public boolean passt(Long terminJobId) {
        return switch (art) {
            case ALLE -> true;
            case OHNE_JOB -> terminJobId == null;
            case JOB -> jobId != null && jobId.equals(terminJobId);
        };
    }

    /** Passt ein Job (Gehalt-Zeilen gibt es nur für Jobs) zum Filter? */
    public boolean passtJob(Long id) {
        return switch (art) {
            case ALLE -> true;
            case OHNE_JOB -> false;
            case JOB -> jobId != null && jobId.equals(id);
        };
    }
}
