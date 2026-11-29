package de.studienplaner.service;

import java.util.List;

/**
 * Die zentrale Liste aller Einstellungen mit Schlüssel, Standardwert und erlaubten Werten. Rein (ohne
 * Datenbank). Neue Optionen werden NUR hier ergänzt; Bezeichnungen und Erklärungen stehen in {@link OptionenText}.
 * Alle Werte sind ganze Zahlen aus einer festen Liste. Ein fehlender oder unbrauchbarer gespeicherter Wert ergibt den
 * Standardwert, nie einen Fehler.
 */
public enum Option {

    /** Dauer einer Einheit in Minuten (1 h oder 1,5 h). Wirkt in Lauf L2 auf neue Übungsblätter. */
    EINHEITSDAUER("einheitsdauer_minuten", Gruppe.LERNPLANER, 120, List.of(60, 90, 120)),
    /** Wie die App die Punkte für Module nennt: 0 = LP (Standard), 1 = CP, 2 = ECTS, 3 = Credits ({@link Leistungseinheit}). */
    EINHEIT_BEZEICHNUNG("einheit_bezeichnung", Gruppe.ANZEIGE, 0, List.of(0, 1, 2, 3)),
    /** Wie viele Tage die Liste "Anstehend" im Kalender vorausschaut. */
    ANSTEHEND_TAGE("anstehend_tage", Gruppe.ANZEIGE, 30, List.of(14, 30, 60, 90)),
    /** Wie viele Einträge die Liste "Anstehend" höchstens zeigt. */
    ANSTEHEND_ANZAHL("anstehend_anzahl", Gruppe.ANZEIGE, 20, List.of(10, 20, 30, 50)),
    /** Zeigt die kurzen Tipps in der Leiste: 1 = ein (Standard), 0 = aus. */
    TIPPS_ANZEIGEN("tipps_anzeigen", Gruppe.ANZEIGE, 1, List.of(1, 0)),
    /** Animationen an oder aus (Startanimation, Sternenhimmel, Übergänge).
     *  Runde 10: global (die Startanimation läuft, bevor ein Profil geladen ist). */
    ANIMATION("animation", Gruppe.ALLGEMEIN, 1, List.of(1, 0)),
    /** Lernplaner: Länge der Intensivphase vor der Klausur in Wochen. */
    LERN_INTENSIV_WOCHEN("lern_intensiv_wochen", Gruppe.LERNPLANER, 4, List.of(2, 3, 4, 5, 6)),
    /** Lernplaner: höchstens so viele Lernstunden pro Tag (alle Module zusammen). */
    LERN_TAGESLIMIT("lern_tageslimit_stunden", Gruppe.LERNPLANER, 6, List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12)),
    /** Lernplaner: höchstens so viele Module pro Tag. */
    LERN_MAX_MODULE("lern_max_module_pro_tag", Gruppe.LERNPLANER, 2, List.of(1, 2, 3)),
    /** Lernplaner: höchstens so viele Lerneinheiten eines Moduls an einem Tag. */
    LERN_EINHEITEN_MODUL_TAG("lern_einheiten_modul_tag", Gruppe.LERNPLANER, 2, List.of(1, 2, 3, 4, 5)),
    /** Lernplaner: Beginn des Lernzeitfensters (volle Stunde). */
    LERN_FENSTER_BEGINN("lern_fenster_beginn", Gruppe.LERNPLANER, 9, List.of(5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22)),
    /** Lernplaner: Ende des Lernzeitfensters (volle Stunde). */
    LERN_FENSTER_ENDE("lern_fenster_ende", Gruppe.LERNPLANER, 20, List.of(8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23)),
    /** Lernplaner: lernfreie Wochentage als Maske (Bit 0 = Montag bis Bit 6 = Sonntag; 0 = keine). */
    LERN_FREIE_TAGE("lern_freie_tage", Gruppe.LERNPLANER, 0, java.util.stream.IntStream.range(0, 128).boxed().toList()),
    /** Lernplaner: Standard-Ziel-Stufe (0 Rookie, 1 Boss, 2 Nerd). */
    LERN_ZIEL_STUFE("lern_ziel_stufe", Gruppe.LERNPLANER, 1, List.of(0, 1, 2)),
    // ---------- Runde 14 (B6): Pomodoro und Tagesziel im Lern-Timer ({@link Pomodoro})
    /** Fokuszeit einer Pomodoro-Runde in Minuten. */
    POMODORO_FOKUS("pomodoro_fokus", Gruppe.LERNPLANER, 25, List.of(15, 20, 25, 30, 45, 50)),
    /** Kurze Pause nach einer Runde in Minuten. */
    POMODORO_PAUSE("pomodoro_pause", Gruppe.LERNPLANER, 5, List.of(3, 5, 10, 15)),
    /** Lange Pause nach vier Runden in Minuten. */
    POMODORO_LANGE_PAUSE("pomodoro_lange_pause", Gruppe.LERNPLANER, 15, List.of(10, 15, 20, 30)),
    /** Runde 15: so viele Fokusrunden bis zur langen Pause. */
    POMODORO_RUNDEN("pomodoro_runden", Gruppe.LERNPLANER, 4, List.of(2, 3, 4, 5, 6)),
    /** Tagesziel des Lern-Timers in Minuten (0 = aus). */
    LERN_TAGESZIEL("lern_tagesziel", Gruppe.LERNPLANER, 120, List.of(0, 30, 60, 90, 120, 180, 240, 300)),
    /** Automatisch zwischenspeichern: 1 = ein (Standard), 0 = aus. Gilt für die ganze App, nicht je Profil. */
    AUTO_SPEICHERN("auto_speichern", Gruppe.ALLGEMEIN, 1, List.of(1, 0)),
    /** Runde 9 (6W): Preise der Wishlist von der Shop-Seite lesen; seit Runde 10 Standard an (aus: die App geht nie ins Netz). */
    PREISE_ABRUFEN("preise_abrufen", Gruppe.ALLGEMEIN, 1, List.of(1, 0)),
    /**
     * Phase 2 (12): Erinnerungen im Tray (Klausur, Frist, Einsätze ohne Status) für das offene Profil: 1 = an, 0 = aus (Standard; Runde 14:
     * das Tray-Symbol ist seit Runde 10 entfernt und erscheint nur nach aktivem Einschalten).
     */
    ERINNERUNGEN("erinnerungen", Gruppe.ANZEIGE, 0, List.of(1, 0));
    // Runde 10 (26.11.): das Widget ist entfernt; ein gespeicherter Wert „widget_beim_minimieren“ bleibt in der Datenbank und wird nicht gelesen.

    /** Abschnitt der Seite, in der die Option steht (die Reihenfolge ist die der Seite). ALLGEMEIN gilt für alle Profile. */
    public enum Gruppe { ANZEIGE, LERNPLANER, ALLGEMEIN }

    private final String schluessel;
    private final Gruppe gruppe;
    private final int standard;
    private final List<Integer> erlaubt;

    Option(String schluessel, Gruppe gruppe, int standard, List<Integer> erlaubt) {
        this.schluessel = schluessel;
        this.gruppe = gruppe;
        this.standard = standard;
        this.erlaubt = erlaubt;
    }

    public String getSchluessel() { return schluessel; }
    public Gruppe getGruppe() { return gruppe; }
    public int getStandard() { return standard; }
    public List<Integer> getErlaubt() { return erlaubt; }

    /** Gilt die Option für die ganze App (gespeichert unter {@link EinstellungService#GLOBAL_ID}) statt je Profil? */
    public boolean istGlobal() {
        return gruppe == Gruppe.ALLGEMEIN;
    }

    /** Eine reine Ein/Aus-Einstellung (erlaubt sind nur 1 = an und 0 = aus): Die Seite zeigt sie als Schalter statt als Auswahl. */
    public boolean istSchalter() {
        return erlaubt.equals(List.of(1, 0));
    }

    public boolean istErlaubt(int wert) {
        return erlaubt.contains(wert);
    }

    /** Liest einen gespeicherten Text; null, Müll oder ein nicht erlaubter Wert ergibt den Standard. */
    public int lesen(String roh) {
        if (roh == null) {
            return standard;
        }
        try {
            int wert = Integer.parseInt(roh.strip());
            return istErlaubt(wert) ? wert : standard;
        } catch (NumberFormatException kaputt) {
            return standard;
        }
    }
}
