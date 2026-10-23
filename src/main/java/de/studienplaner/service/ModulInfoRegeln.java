package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Pruefungsform;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Reine Regeln für die weiteren Angaben eines Moduls: bereinigen, prüfen (FEHLER mit Ausweg) und warnen (nie ein Fehler).
 * Die Eindeutigkeit des Kürzels prüft der ModulService, weil sie die anderen Module des Profils braucht.
 */
public final class ModulInfoRegeln {

    public static final int MAX_STUDIENLEISTUNG = 500;
    public static final int MAX_BENOTUNG = 300;
    public static final int MAX_PRUEFUNGSFORM_TEXT = 200;
    public static final int MAX_PRUEFUNG_MINUTEN = 600;
    public static final int MAX_STUNDEN = 1000;

    private ModulInfoRegeln() {
    }

    /** Leere Texte werden null, Ränder abgeschnitten; der Freitext der Prüfungsform gilt nur bei "Sonstige". */
    public static ModulInfo bereinigt(ModulInfo e) {
        Pruefungsform form = e.pruefungsform();
        String text = form == Pruefungsform.SONSTIGE ? leerAlsNull(e.pruefungsformText()) : null;
        return new ModulInfo(Kuerzel.bereinigt(e.kuerzel()), leerAlsNull(e.studienleistung()), form, text,
                e.pruefungVonMin(), e.pruefungBisMin(), e.muendlichMoeglich(), leerAlsNull(e.benotung()),
                e.uebungsCp(), e.praesenzStunden(), e.selbststudiumStunden(), e.eigenerLernaufwandStunden());
    }

    private static String leerAlsNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    /**
     * Prüft die (bereinigten) Angaben.
     *
     * @throws IllegalArgumentException mit deutscher Meldung und Ausweg
     */
    public static void pruefen(ModulInfo e) {
        if (e.kuerzel() != null && e.kuerzel().length() > Modul.MAX_KUERZEL_LAENGE) {
            throw new IllegalArgumentException("Das Kürzel darf höchstens " + Modul.MAX_KUERZEL_LAENGE + " Zeichen haben.");
        }
        laenge(e.studienleistung(), MAX_STUDIENLEISTUNG, "Die Studienleistung");
        laenge(e.benotung(), MAX_BENOTUNG, "Die Benotung");
        laenge(e.pruefungsformText(), MAX_PRUEFUNGSFORM_TEXT, "Die Beschreibung der Prüfungsform");
        Integer von = e.pruefungVonMin();
        Integer bis = e.pruefungBisMin();
        if (von == null && bis != null) {
            throw new IllegalArgumentException("Trage die Prüfungsdauer bei 'von' ein. 'bis' ist nur zusätzlich möglich.");
        }
        if (von != null && (von < 1 || von > MAX_PRUEFUNG_MINUTEN) || bis != null && (bis < 1 || bis > MAX_PRUEFUNG_MINUTEN)) {
            throw new IllegalArgumentException("Die Prüfungsdauer muss zwischen 1 und " + MAX_PRUEFUNG_MINUTEN
                    + " Minuten liegen.");
        }
        if (von != null && bis != null && von > bis) {
            throw new IllegalArgumentException("Die Prüfungsdauer 'von' darf nicht größer sein als 'bis'. "
                    + "Tausche die Werte oder lass 'bis' leer.");
        }
        BigDecimal uebung = e.uebungsCp();
        if (uebung != null && uebung.signum() < 0) {
            throw new IllegalArgumentException("Die Übungs-CP dürfen nicht negativ sein.");
        }
        if (uebung != null && uebung.scale() > 2) {
            throw new IllegalArgumentException("Die Übungs-CP dürfen höchstens zwei Nachkommastellen haben.");
        }
        stunden(e.praesenzStunden(), "Die Präsenz");
        stunden(e.selbststudiumStunden(), "Das Selbststudium");
        stunden(e.eigenerLernaufwandStunden(), "Der eigene Lernaufwand");
    }

    /** Hinweise, die nie das Speichern sperren: Die Übungs-CP sind größer als die CP des Moduls. */
    public static List<String> warnungen(ModulInfo e, int creditPoints) {
        List<String> liste = new ArrayList<>();
        if (e.uebungsCp() != null && e.uebungsCp().compareTo(BigDecimal.valueOf(creditPoints)) > 0) {
            liste.add("Die Übungs-CP sind größer als die CP des Moduls. Prüfe den Wert.");
        }
        return liste;
    }

    private static void laenge(String text, int max, String name) {
        if (text != null && text.length() > max) {
            throw new IllegalArgumentException(name + " darf höchstens " + max + " Zeichen haben.");
        }
    }

    private static void stunden(Integer wert, String name) {
        if (wert != null && (wert < 0 || wert > MAX_STUNDEN)) {
            throw new IllegalArgumentException(name + " muss zwischen 0 und " + MAX_STUNDEN + " Stunden liegen.");
        }
    }
}
