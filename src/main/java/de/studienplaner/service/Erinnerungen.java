package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Phase 2 (12): welche Erinnerungen im Tray jetzt fällig sind, rein (ohne Spring und JavaFX). Klausur in 3 Tagen und morgen, Aufgabe oder
 * Frist morgen (beides nach {@link FristDringlichkeit}: nur offene Fristen und geplante Klausuren), Einsätze von gestern noch „Geplant“.
 * Jedes Ereignis hat einen Schlüssel mit seinem Tag; was schon gemeldet ist, kommt nie wieder. Gemerkt wird unter
 * {@code DATEN_ERINNERT} als Liste der Schlüssel; vergangene fallen beim Merken weg.
 */
public final class Erinnerungen {

    /** Schlüssel des Merkers (ohne DATEN_). */
    public static final String MERKER = "ERINNERT";

    private static final DateTimeFormatter TAG = DateTimeFormatter.BASIC_ISO_DATE;

    private Erinnerungen() {
    }

    /** Eine Meldung im Tray. Die Texte nennen nie Beträge oder Gesundheitswerte. */
    public record Erinnerung(String schluessel, String titel, String text) {
    }

    /**
     * @param termine  die Termine von gestern bis in 3 Tagen ({@code KalenderService.termineImZeitraum})
     * @param gemeldet die Schlüssel, die schon gemeldet sind
     */
    public static List<Erinnerung> faellige(List<KalenderTermin> termine, LocalDateTime jetzt, Set<String> gemeldet) {
        List<Erinnerung> liste = new ArrayList<>();
        LocalDate gestern = jetzt.toLocalDate().minusDays(1);
        int ohneStatus = 0;
        for (KalenderTermin t : termine) {
            if (t.arbeit() != null && t.arbeit().status() == ArbeitStatus.GEPLANT && t.start().toLocalDate().equals(gestern)) {
                ohneStatus++;
                continue;
            }
            FristDringlichkeit.Frist f = FristDringlichkeit.von(t, jetzt);
            if (f == null) {
                continue;
            }
            String name = name(t);
            if (f.klausur() && (f.tage() == 3 || f.tage() == 1)) {
                Long id = t.klausur().versuchId() != null ? t.klausur().versuchId() : t.eintragId();
                liste.add(new Erinnerung("K" + id + "-" + TAG.format(t.start()) + "-" + f.tage(), EffizienzText.klausurIn(f.tage()),
                        EffizienzText.wasWann(name, t.start())));
            } else if (!f.klausur() && f.tage() == 1) {
                liste.add(new Erinnerung("F" + t.eintragId() + "-" + TAG.format(t.ende()), EffizienzText.FRIST_MORGEN,
                        EffizienzText.wasWann(name, t.ende())));
            }
        }
        if (ohneStatus > 0) {
            liste.add(new Erinnerung("E-" + TAG.format(gestern), EffizienzText.EINSAETZE_GESTERN, EffizienzText.einsaetzeGestern(ohneStatus)));
        }
        return liste.stream().filter(e -> !gemeldet.contains(e.schluessel())).toList();
    }

    private static String name(KalenderTermin t) {
        String titel = t.titel() == null || t.titel().isBlank() ? null : t.titel().strip();
        if (t.istKlausur() || titel == null) {
            return t.modulName() != null ? t.modulName() : titel != null ? titel : t.artName();
        }
        return titel;
    }

    /** Die gemerkten Schlüssel (mit ; getrennt). */
    public static Set<String> lesen(String merker) {
        Set<String> s = new LinkedHashSet<>();
        if (merker != null) {
            for (String teil : merker.split(";")) {
                if (!teil.isBlank()) {
                    s.add(teil.strip());
                }
            }
        }
        return s;
    }

    /**
     * Der neue Merker: alte und neue Schlüssel, ohne Ereignisse vor gestern; passt das nicht in {@code max} Zeichen, fallen die ältesten weg.
     * shortcut: sehr viele Ereignisse an einem Tag (über etwa 12) könnten ein zweites Mal kommen; dann einen Merker je Tag anlegen.
     */
    public static String merken(Set<String> alt, List<Erinnerung> neu, LocalDate heute, int max) {
        String grenze = TAG.format(heute.minusDays(1));
        List<String> alle = new ArrayList<>();
        for (String s : alt) {
            if (tag(s).compareTo(grenze) >= 0) {
                alle.add(s);
            }
        }
        neu.forEach(e -> alle.add(e.schluessel()));
        String text = String.join(";", alle);
        while (text.length() > max && !alle.isEmpty()) {
            alle.remove(0);
            text = String.join(";", alle);
        }
        return text;
    }

    /** Der Tag im Schlüssel (JJJJMMTT); unlesbar = sehr alt. */
    private static String tag(String schluessel) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("-(\\d{8})").matcher(schluessel);
        return m.find() ? m.group(1) : "00000000";
    }
}
