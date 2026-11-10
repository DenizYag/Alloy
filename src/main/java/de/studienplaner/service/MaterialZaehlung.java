package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Wie Lernmaterial im Fortschritt zählt (reine Klasse, kein Spring, kein JavaFX). Ein <b>Stück</b> ist ein Kalendereintrag der Art Folien oder Übungsblatt
 * (Foliensatz, Skript, Sonstiges, Blatt). Es zählt genau einmal, als eine Einheit von {@code einheitMin} Minuten (das Lernzeit-Modell, wie eine Lerneinheit):
 * erledigt, wenn sein Eintrag abgehakt ist oder seine Arbeits-Einheit (Lerneinheit „&lt;Stück&gt; durcharbeiten“ bzw. „&lt;Blatt&gt; bearbeiten“,
 * {@link MaterialplanText#arbeitTitel}) abgehakt ist. Die Arbeits-Einheit zählt nie zusätzlich. Lerneinheiten ohne Stück zählen wie bisher.
 */
public final class MaterialZaehlung {

    private MaterialZaehlung() {
    }

    public static boolean istStueck(KalenderTermin t) {
        return t.art() == KalenderArt.FOLIEN || t.art() == KalenderArt.UEBUNGSBLATT;
    }

    /** Eine Lerneinheit, deren Titel nach der Arbeits-Einheit eines Stücks aussieht (ob es das Stück gibt, klärt {@link #stuecke}). */
    public static boolean istArbeit(KalenderTermin t) {
        return t.art() == KalenderArt.LERNEINHEIT && MaterialplanText.stueckTitel(t.titel()).isPresent();
    }

    /** Ein Stück mit seiner Arbeits-Einheit (null, wenn es keine gibt). */
    public record Stueck(KalenderTermin termin, KalenderTermin arbeit) {
        /** Der Tag, an dem das Stück fällig ist: die Abgabe (Ende), sonst der Beginn. */
        public LocalDate faelligTag() {
            return termin.ende() != null ? termin.ende().toLocalDate() : termin.start().toLocalDate();
        }

        public boolean erledigt() {
            return termin.aufgabeErledigt() || arbeit != null && arbeit.aufgabeErledigt();
        }
    }

    private static String id(KalenderTermin t) {
        return t.eintragId() + "|" + t.ursprung();
    }

    /** Die Stücke des Moduls mit ihrer Arbeits-Einheit (Zuordnung über Modul und Titel; jede Einheit gehört zu höchstens einem Stück). */
    public static List<Stueck> stuecke(List<KalenderTermin> termine, String modul) {
        Set<String> benutzt = new HashSet<>();
        List<Stueck> liste = new ArrayList<>();
        for (KalenderTermin t : termine) {
            if (!istStueck(t) || !modul.equals(t.modulName()) || t.titel() == null) {
                continue;
            }
            Optional<KalenderTermin> arbeit = termine.stream().filter(a -> istArbeit(a) && modul.equals(a.modulName()) && !benutzt.contains(id(a))
                    && MaterialplanText.stueckTitel(a.titel()).filter(t.titel()::equals).isPresent()).findFirst();
            arbeit.ifPresent(a -> benutzt.add(id(a)));
            liste.add(new Stueck(t, arbeit.orElse(null)));
        }
        return liste;
    }

    /** Erledigte und fällige Minuten (fällig = der Tag liegt vor {@code heute}) eines Moduls. */
    public record Minuten(int erledigt, int faellig) {
    }

    /**
     * Die Zählung eines Moduls: Stücke zählen je {@code einheitMin} (Tag = Fälligkeit, muss im Semester liegen), freie Lerneinheiten mit ihrer Dauer (Tag = Beginn,
     * muss im Semester liegen); die Arbeits-Einheiten der Stücke zählen nicht mit.
     */
    public static Minuten zaehle(List<KalenderTermin> termine, String modul, LocalDate heute, Predicate<LocalDate> imSemester, int einheitMin) {
        int erledigt = 0;
        int faellig = 0;
        Set<String> arbeiten = new HashSet<>();
        for (Stueck s : stuecke(termine, modul)) {
            if (s.arbeit() != null) {
                arbeiten.add(id(s.arbeit()));
            }
            if (!imSemester.test(s.faelligTag())) {
                continue;
            }
            erledigt += s.erledigt() ? einheitMin : 0;
            faellig += s.faelligTag().isBefore(heute) ? einheitMin : 0;
        }
        for (KalenderTermin t : termine) {
            if (t.art() != KalenderArt.LERNEINHEIT || !modul.equals(t.modulName()) || t.ende() == null || arbeiten.contains(id(t))
                    || !imSemester.test(t.start().toLocalDate())) {
                continue;
            }
            int minuten = (int) java.time.Duration.between(t.start(), t.ende()).toMinutes();
            erledigt += t.aufgabeErledigt() ? minuten : 0;
            faellig += t.start().toLocalDate().isBefore(heute) ? minuten : 0;
        }
        return new Minuten(erledigt, faellig);
    }
}
