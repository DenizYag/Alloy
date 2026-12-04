package de.studienplaner.service;

/**
 * Runde 10 (4.2): der Ausschnitt eines Profilbilds (rein, ohne JavaFX). Das Bild liegt (gedreht) hinter einem Kreis mit dem Durchmesser
 * {@code kreis}; Zoom 1 heißt: die kürzere Seite füllt den Kreis gerade. Der Versatz (Mitte des Bildes gegenüber der Mitte des Kreises, in
 * Pixeln der Anzeige) wird so begrenzt, dass der Kreis immer ganz gefüllt ist.
 *
 * @param breite  Breite des Originals in Pixeln
 * @param hoehe   Höhe des Originals in Pixeln
 * @param drehung 0, 90, 180 oder 270 Grad im Uhrzeigersinn
 * @param zoom    ab 1 ({@link #ZOOM_MIN}) bis {@link #ZOOM_MAX}
 * @param dx      Versatz nach rechts
 * @param dy      Versatz nach unten
 */
public record BildZuschnitt(double breite, double hoehe, int drehung, double zoom, double dx, double dy) {

    public static final double ZOOM_MIN = 1;
    public static final double ZOOM_MAX = 4;

    /** Der Anfang: nicht gedreht, kleinster Zoom, mittig. */
    public static BildZuschnitt start(double breite, double hoehe) {
        if (breite <= 0 || hoehe <= 0) {
            throw new IllegalArgumentException(Sprache.t("Das Bild ist leer.", "The image is empty."));
        }
        return new BildZuschnitt(breite, hoehe, 0, ZOOM_MIN, 0, 0);
    }

    private boolean quer() {
        return drehung % 180 != 0;
    }

    /** Breite und Höhe nach der Drehung. */
    public double gedrehtBreite() {
        return quer() ? hoehe : breite;
    }

    public double gedrehtHoehe() {
        return quer() ? breite : hoehe;
    }

    /** Pixel der Anzeige je Pixel des Originals. */
    public double massstab(double kreis) {
        return kreis / Math.min(breite, hoehe) * zoom;
    }

    /** Derselbe Zustand mit begrenztem Zoom und Versatz (der Kreis bleibt gefüllt). */
    public BildZuschnitt begrenzt(double kreis) {
        double z = Math.max(ZOOM_MIN, Math.min(ZOOM_MAX, zoom));
        BildZuschnitt mitZoom = new BildZuschnitt(breite, hoehe, drehung, z, 0, 0);
        double s = mitZoom.massstab(kreis);
        double randX = Math.max(0, (gedrehtBreite() * s - kreis) / 2);
        double randY = Math.max(0, (gedrehtHoehe() * s - kreis) / 2);
        return new BildZuschnitt(breite, hoehe, drehung, z, Math.max(-randX, Math.min(randX, dx)), Math.max(-randY, Math.min(randY, dy)));
    }

    public BildZuschnitt verschoben(double umX, double umY, double kreis) {
        return new BildZuschnitt(breite, hoehe, drehung, zoom, dx + umX, dy + umY).begrenzt(kreis);
    }

    public BildZuschnitt gezoomt(double neu, double kreis) {
        return new BildZuschnitt(breite, hoehe, drehung, neu, dx, dy).begrenzt(kreis);
    }

    /** 90° weiter im Uhrzeigersinn, wieder mittig. */
    public BildZuschnitt gedreht(double kreis) {
        return new BildZuschnitt(breite, hoehe, (drehung + 90) % 360, zoom, 0, 0).begrenzt(kreis);
    }

    /** Das Quadrat im GEDREHTEN Bild (Pixel des Originals), das der Kreis zeigt: x, y, Seite. */
    public double[] ausschnitt(double kreis) {
        BildZuschnitt b = begrenzt(kreis);
        double s = b.massstab(kreis);
        double seite = kreis / s;
        double mitteX = b.gedrehtBreite() / 2 - b.dx / s;
        double mitteY = b.gedrehtHoehe() / 2 - b.dy / s;
        return new double[]{mitteX - seite / 2, mitteY - seite / 2, seite};
    }
}
