package de.studienplaner.service;

import de.studienplaner.model.Pruefungsform;

/** Vergleicht die Art eines Versuchs mit der Prüfungsform des Moduls (null gilt beim Versuch als Klausur). */
public final class ArtVergleich {

    private ArtVergleich() {
    }

    /** null und KLAUSUR sind gleich; hat das Modul keine Prüfungsform, gibt es keinen Unterschied. */
    public static boolean unterschied(Pruefungsform modulArt, Pruefungsform versuchArt) {
        if (modulArt == null) {
            return false;
        }
        return modulArt != (versuchArt == null ? Pruefungsform.KLAUSUR : versuchArt);
    }
}
