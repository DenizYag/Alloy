package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Texte des PDFs "Notenübersicht" und seines Knopfs. */
public final class NotenPdfText {

    public static final String TITEL = "Notenübersicht";
    public static final String KEINE_NOTE = "noch keine";
    public static final String SPALTE_MODUL = "Modul";
    public static final String SPALTE_NOTE = "Note";
    public static final String KNOPF = "Als PDF speichern";
    public static final String KNOPF_TIPP = "Speichert die bestandenen Module mit Note als PDF.";
    public static final String KNOPF_GRUND = "Noch kein Modul bestanden und benotet.";
    public static final String DATEIDIALOG_TITEL = "Notenübersicht speichern";
    public static final String DATEINAME = "Notenuebersicht.pdf";
    public static final String NICHT_GESPEICHERT = "Das PDF konnte nicht gespeichert werden.";

    private NotenPdfText() {
    }

    /** Spaltenkopf der Punkte, im Wort des Profils (nie ein festes Literal). */
    public static String spaltePunkte() {
        return Leistungseinheit.name();
    }

    public static String profil(String name) {
        return "Profil: " + name;
    }

    public static String erstellt(LocalDate heute) {
        return ArbeitsstundenText.erstellt(heute);
    }

    public static String gesamtnote(BigDecimal note) {
        return "Gesamtnote: " + (note == null ? KEINE_NOTE : PrognoseText.note(note));
    }

    public static String punkte(int summe) {
        return "Summe " + Leistungseinheit.name() + ": " + summe;
    }

    public static String gespeichert(String datei) {
        return "Gespeichert: " + datei;
    }
}
