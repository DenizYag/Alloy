package de.studienplaner.service;

/**
 * Runde 14 (B6): Pomodoro im Lern-Timer (rein, Zeit als Parameter). Fokus und Pause wechseln sich ab, nach {@value #RUNDEN} Runden kommt die
 * lange Pause. Gezählt wird nur die Fokuszeit: In der Pause ist der {@link LernTimer} pausiert, darum folgen die Runden allein aus seiner
 * gezählten Zeit, und nach einem Absturz bleibt nur gezählte Fokuszeit übrig.
 *
 * @param fokusMin      Fokuszeit in Minuten ({@link Option#POMODORO_FOKUS})
 * @param pauseMin      kurze Pause in Minuten ({@link Option#POMODORO_PAUSE})
 * @param langePauseMin lange Pause nach {@code runden} Runden ({@link Option#POMODORO_LANGE_PAUSE})
 * @param runden        Runde 15: so viele Runden bis zur langen Pause ({@link Option#POMODORO_RUNDEN}, Standard {@value #RUNDEN})
 */
public record Pomodoro(int fokusMin, int pauseMin, int langePauseMin, int runden) {

    public static final int RUNDEN = 4;

    public Pomodoro {
        runden = Math.max(1, runden);
    }

    public Pomodoro(int fokusMin, int pauseMin, int langePauseMin) {
        this(fokusMin, pauseMin, langePauseMin, RUNDEN);
    }

    private long fokusMillis() {
        return Math.max(1, fokusMin) * 60_000L;
    }

    /** Wie viele Fokusrunden in der gezählten Zeit ganz fertig sind. */
    public int fertigeRunden(long gezaehltMillis) {
        return (int) (Math.max(0, gezaehltMillis) / fokusMillis());
    }

    /** Die laufende Runde im Block von {@code runden} (1 bis runden). */
    public int runde(long gezaehltMillis) {
        return fertigeRunden(gezaehltMillis) % runden + 1;
    }

    /** Ist seit der letzten Pause eine Fokusrunde fertig geworden ({@code pausenGemacht} = Runden, nach denen schon Pause war)? */
    public boolean pauseFaellig(long gezaehltMillis, int pausenGemacht) {
        return fertigeRunden(gezaehltMillis) > pausenGemacht;
    }

    /** Länge der Pause nach so vielen fertigen Runden: nach jeder vierten die lange. */
    public long pauseMillis(int fertigeRunden) {
        return (fertigeRunden > 0 && fertigeRunden % runden == 0 ? langePauseMin : pauseMin) * 60_000L;
    }

    /** Restzeit der laufenden Fokusrunde. */
    public long fokusRestMillis(long gezaehltMillis) {
        return fokusMillis() - Math.max(0, gezaehltMillis) % fokusMillis();
    }

    /**
     * Das Tagesziel des Lern-Timers: heute gelernte Minuten gegen das Ziel ({@link Option#LERN_TAGESZIEL}; 0 = aus).
     *
     * @param minuten gespeicherte Lernzeit von heute plus die laufende des Timers
     */
    public record Tagesziel(int minuten, int ziel) {

        public boolean an() {
            return ziel > 0;
        }

        /** Anteil für den Balken, 0 bis 1. */
        public double anteil() {
            return ziel <= 0 ? 0 : Math.min(1.0, Math.max(0, minuten) / (double) ziel);
        }

        public boolean erreicht() {
            return an() && minuten >= ziel;
        }
    }
}
