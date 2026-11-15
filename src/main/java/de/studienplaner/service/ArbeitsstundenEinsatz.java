package de.studienplaner.service;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Ein Einsatz als Zeile des Arbeitsstunden-PDFs (rein, ohne Datenbank). {@code minuten} kommt aus
 * {@link ArbeitRechnung#minuten}, {@code wegMinuten} ist der Weg zur Arbeit aus dem Job-Profil (0 = nicht angegeben).
 * Ausgefallene Einsätze gibt es hier nicht: sie zählen nirgends.
 */
public record ArbeitsstundenEinsatz(LocalDate datum, LocalTime beginn, LocalTime ende, int minuten, String job, int wegMinuten) {

    /** Der Name, unter dem Einsätze ohne Job-Profil stehen (derselbe wie in der Monatsstatistik). */
    public static final String OHNE_JOB = MonatsStatistik.OHNE_TAETIGKEIT;

    public ArbeitsstundenEinsatz {
        job = job == null || job.isBlank() ? OHNE_JOB : job;
    }

    /** Ohne gültige Uhrzeit (fehlt oder Ende nicht nach Beginn): zählt 0 Stunden, wie auf der Arbeitsseite. */
    public boolean ohneUhrzeit() {
        return minuten <= 0;
    }
}
