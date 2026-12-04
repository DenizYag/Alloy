package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Runde 10 (4.7): Warnungen zu den Stammdaten (rein, ohne JavaFX und Spring). Unmögliches ist ein FEHLER und steht in
 * {@link Stammdaten#fehler} (blockiert das Speichern); alles hier ist eine WARNUNG (⚠, blockiert nie). Grenzen nur aus {@link SteuerWerte}.
 */
public final class StammdatenPlausibilitaet {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private StammdatenPlausibilitaet() {
    }

    /**
     * @param fachsemester     aktuelles Fachsemester (null = unbekannt)
     * @param regelstudienzeit in Semestern (Standard der Förderungshöchstdauer; null = unbekannt)
     */
    public static List<String> warnungen(Stammdaten s, LocalDate heute, Integer fachsemester, Integer regelstudienzeit) {
        List<String> w = new ArrayList<>();
        Integer klasse = s.steuerklasse();
        boolean verheiratet = s.verheiratet();
        if (klasse != null && s.familienstand() != null) {
            if (!verheiratet && klasse >= 3 && klasse <= 5) {
                w.add(Sprache.t("Steuerklasse III, IV und V gibt es nur für Verheiratete.", "Tax classes III, IV and V exist only for married people."));
            } else if (verheiratet && (klasse == 1 || klasse == 2)) {
                w.add(Sprache.t("Verheiratet: meist Steuerklasse IV, sonst III oder V.", "Married: usually tax class IV, otherwise III or V."));
            }
        }
        if (klasse != null && klasse == 2 && (s.kinder() == null || s.kinder() == 0)) {
            w.add(Sprache.t("Steuerklasse II gibt es nur mit Kind.", "Tax class II exists only with a child."));
        }
        if (s.beschaeftigung() == Stammdaten.Beschaeftigung.WERKSTUDENT && Boolean.FALSE.equals(s.rentenpflicht())) {
            w.add(Sprache.t("Als Werkstudent bist du rentenversicherungspflichtig.", "As a working student you pay into pension insurance."));
        }
        SteuerWerte.Foerderung f = SteuerWerte.foerderung(heute.getYear());
        if (s.kv() == Stammdaten.Krankenversicherung.FAMILIE && s.bruttoJahr() != null) {
            double grenze = s.beschaeftigung() == Stammdaten.Beschaeftigung.MINIJOB ? f.famVersMinijob() : f.famVersGrenze();
            if (s.bruttoJahr() / 12 > grenze) {
                w.add(Sprache.englisch() ? "Family insurance works only up to " + FinanzPrognose.euro(grenze) + " per month. Above that you need your own insurance."
                        : "Familienversichert geht nur bis " + FinanzPrognose.euro(grenze) + " im Monat. Darüber brauchst du eine eigene Versicherung.");
            }
        }
        Stammdaten.Mehr m = s.mehr();
        boolean bafoeg = m.bafoegBetrag() != null && m.bafoegBetrag() > 0;
        if (bafoeg && m.bafoegBis() != null && !m.bafoegBis().isBefore(heute) && m.bafoegBis().isBefore(heute.plusMonths(2))) {
            w.add(Sprache.englisch() ? "Your BAföG ends on " + TAG.format(m.bafoegBis()) + ": apply for the next period."
                    : "Dein BAföG endet am " + TAG.format(m.bafoegBis()) + ": Folgeantrag stellen.");
        }
        if (bafoeg && m.bafoegBetrag() > f.bafoegHoechst()) {
            w.add(Sprache.englisch() ? "That is more than the maximum BAföG rate (" + FinanzPrognose.euro(f.bafoegHoechst()) + ")."
                    : "Das ist mehr als der BAföG-Höchstsatz (" + FinanzPrognose.euro(f.bafoegHoechst()) + ").");
        }
        Integer hoechst = m.bafoegHoechstdauer() != null ? m.bafoegHoechstdauer() : regelstudienzeit;
        if (bafoeg && hoechst != null && fachsemester != null && fachsemester >= hoechst) {
            w.add(Sprache.englisch() ? "The maximum funding period (" + hoechst + " semesters) ends with this semester. After that there is no BAföG."
                    : "Die Förderungshöchstdauer (" + hoechst + " Semester) endet mit diesem Semester. Danach gibt es kein BAföG mehr.");
        }
        if (Boolean.TRUE.equals(m.kindergeld())) {
            s.alter(heute).filter(a -> a >= f.kindergeldBisAlter()).ifPresent(a ->
                    w.add(Sprache.englisch() ? "Child benefit during studies is paid only until age " + f.kindergeldBisAlter() + "."
                            : "Kindergeld gibt es im Studium nur bis zum " + f.kindergeldBisAlter() + ". Geburtstag."));
        }
        return w;
    }
}
