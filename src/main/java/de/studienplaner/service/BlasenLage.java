package de.studienplaner.service;

/**
 * Wo eine Sprechblase steht (reine Rechnung ohne JavaFX, getestet): über dem Feld, in der Mitte; ist oben kein Platz, unter dem Feld;
 * sie verlässt die Szene nie (Rand rundum). Alle Maße in Pixeln der Szene; die Höhe der Blase enthält den Pfeil.
 */
public final class BlasenLage {

    /** Abstand zum Rand der Szene. */
    public static final double RAND = 8;
    /** Luft zwischen Pfeilspitze und Feld. */
    public static final double ABSTAND = 2;
    /** Der Pfeil steht nie näher als so am Rand der Blase (er soll auf der Blase sitzen). */
    public static final double PFEIL_RAND = 12;

    /** {@code x}, {@code y}: obere linke Ecke der Blase; {@code unten}: die Blase steht UNTER dem Feld (Pfeil oben); {@code pfeilX}: Mitte des Pfeils, von der linken Kante der Blase. */
    public record Lage(double x, double y, boolean unten, double pfeilX) {
    }

    private BlasenLage() {
    }

    public static Lage berechne(double feldX, double feldY, double feldBreite, double feldHoehe,
                                double blasenBreite, double blasenHoehe, double szeneBreite, double szeneHoehe) {
        double mitte = feldX + feldBreite / 2;
        double x = begrenzen(mitte - blasenBreite / 2, RAND, szeneBreite - RAND - blasenBreite);
        double y = feldY - blasenHoehe - ABSTAND;
        boolean unten = y < RAND;
        if (unten) {
            y = feldY + feldHoehe + ABSTAND;
        }
        y = begrenzen(y, RAND, szeneHoehe - RAND - blasenHoehe);
        double pfeilX = blasenBreite <= 2 * PFEIL_RAND ? blasenBreite / 2 : begrenzen(mitte - x, PFEIL_RAND, blasenBreite - PFEIL_RAND);
        return new Lage(x, y, unten, pfeilX);
    }

    /** Wie Math.clamp, aber ohne Fehler, wenn der Platz kleiner ist als die Blase (dann gilt die obere Grenze nicht, der linke/obere Rand schon). */
    private static double begrenzen(double wert, double von, double bis) {
        return Math.max(von, Math.min(wert, bis));
    }
}
