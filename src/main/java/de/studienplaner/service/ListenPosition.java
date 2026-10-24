package de.studienplaner.service;

/**
 * Die zentrale Klemm-Regel für Listen und Popups (rein, ohne JavaFX): Sie bleiben immer innerhalb des Fensters, mit mindestens
 * {@link #RAND} Abstand zu jedem Rand. Eine Liste, die rechts überstünde, rutscht nach links; was passt, bleibt unverändert; ist die
 * Liste breiter als das Fenster, steht sie am linken Rand.
 */
public final class ListenPosition {

    /** Mindestabstand zu jedem Fensterrand in Pixeln. */
    public static final double RAND = 8;

    private ListenPosition() {
    }

    /** Hält {@code wunsch} so, dass eine Strecke der Länge {@code laenge} mit {@code rand} Abstand in {@code gesamt} liegt. */
    public static double klemmen(double wunsch, double laenge, double gesamt, double rand) {
        double hoechstens = gesamt - laenge - rand;
        if (hoechstens < rand) {
            return rand; // breiter als das Fenster: am Rand beginnen
        }
        return Math.max(rand, Math.min(wunsch, hoechstens));
    }

    /**
     * Die linke Kante der Liste: linksbündig zum Knopf (Gruppen) oder rechtsbündig zu dessen rechter Kante (Profil), danach
     * gegen die Szene begrenzt.
     */
    public static double links(double knopfLinks, double knopfRechts, double listeBreite, double szeneBreite,
                               boolean rechtsbuendig) {
        double wunsch = rechtsbuendig ? knopfRechts - listeBreite : knopfLinks;
        return klemmen(wunsch, listeBreite, szeneBreite, RAND);
    }
}
