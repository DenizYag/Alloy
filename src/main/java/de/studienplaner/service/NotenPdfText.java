package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Texte des PDFs "Notenübersicht" und seines Knopfs. */
public final class NotenPdfText {

    public static final String TITEL = Sprache.t("Notenübersicht", "Grade overview");
    public static final String KEINE_NOTE = Sprache.t("noch keine", "none yet");
    public static final String SPALTE_MODUL = Sprache.t("Modul", "Module");
    public static final String SPALTE_NOTE = Sprache.t("Note", "Grade");
    public static final String KNOPF = Sprache.t("Als PDF speichern", "Save as PDF");
    public static final String KNOPF_TIPP = Sprache.t("Speichert die bestandenen Module mit Note als PDF.", "Saves the passed modules with a grade as a PDF.");
    public static final String KNOPF_GRUND = Sprache.t("Noch kein Modul bestanden und benotet.", "No module passed and graded yet.");
    public static final String DATEIDIALOG_TITEL = Sprache.t("Notenübersicht speichern", "Save grade overview");
    public static final String DATEINAME = Sprache.t("Notenuebersicht.pdf", "Grade-overview.pdf");
    public static final String NICHT_GESPEICHERT = Sprache.t("Das PDF konnte nicht gespeichert werden.", "The PDF could not be saved.");

    private NotenPdfText() {
    }

    /** Spaltenkopf der Punkte, im Wort des Profils (nie ein festes Literal). */
    public static String spaltePunkte() {
        return Leistungseinheit.name();
    }

    public static String profil(String name) {
        return Sprache.t("Profil: ", "Profile: ") + name;
    }

    public static String erstellt(LocalDate heute) {
        return ArbeitsstundenText.erstellt(heute);
    }

    public static String gesamtnote(BigDecimal note) {
        return Sprache.t("Gesamtnote: ", "Overall grade: ") + (note == null ? KEINE_NOTE : PrognoseText.note(note));
    }

    public static String punkte(int summe) {
        return Sprache.t("Summe ", "Total ") + Leistungseinheit.name() + ": " + summe;
    }

    public static String gespeichert(String datei) {
        return Sprache.t("Gespeichert: ", "Saved: ") + datei;
    }
}
