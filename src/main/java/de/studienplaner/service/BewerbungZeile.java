package de.studienplaner.service;

import de.studienplaner.model.BewerbungStatus;

import java.time.LocalDate;
import java.time.LocalTime;

/** Runde 15: eine Bewerbung für Seite, Kalender und Statistik (auch die Eingabe des Formulars; {@code id} null = neu). */
public record BewerbungZeile(Long id, String firma, String stelle, BewerbungStatus status, LocalDate statusSeit, LocalDate beworbenAm,
                             LocalDate frist, LocalDate gespraechDatum, LocalTime gespraechZeit, String link, String notiz) {
}
