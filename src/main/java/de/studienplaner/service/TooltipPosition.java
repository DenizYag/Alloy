package de.studienplaner.service;

/**
 * Runde 15: wo ein Tooltip steht (rein, ohne JavaFX). Er ragt nie aus dem Fenster: an der rechten Kante rutscht er nach links (Regel
 * {@link ListenPosition#klemmen}), an der unteren Kante steht er ganz ÜBER dem Mauszeiger. Nie unter dem Zeiger: Sonst verlöre der
 * Knoten die Maus, der Tooltip verschwände und käme wieder (Flackern).
 */
public final class TooltipPosition {

    /** Abstand zwischen Zeiger und Tooltip, wenn er über dem Zeiger steht. */
    public static final double ABSTAND = 8;

    private TooltipPosition() {
    }

    /** Die linke Kante (Bildschirm): {@code wunsch} von JavaFX, höchstens so weit rechts, dass rechts {@link ListenPosition#RAND} bleibt. */
    public static double links(double wunsch, double breite, double fensterLinks, double fensterBreite) {
        return fensterLinks + ListenPosition.klemmen(wunsch - fensterLinks, breite, fensterBreite, ListenPosition.RAND);
    }

    /** Die obere Kante (Bildschirm): unter dem Zeiger, wenn es passt; sonst über dem Zeiger, aber nie über den oberen Rand hinaus. */
    public static double oben(double wunsch, double hoehe, double zeigerY, double fensterOben, double fensterHoehe) {
        if (wunsch + hoehe <= fensterOben + fensterHoehe - ListenPosition.RAND) {
            return wunsch;
        }
        return Math.max(fensterOben + ListenPosition.RAND, zeigerY - ABSTAND - hoehe);
    }
}
