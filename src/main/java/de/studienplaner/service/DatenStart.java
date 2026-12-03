package de.studienplaner.service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Properties;

/**
 * Der Einbau der Datensicherung in den Start (reine Klasse, kein Spring, kein JavaFX): setzt die Datenbank-URL für Spring und
 * sichert die Datei, BEVOR Spring die Datenbank öffnet. Läuft in {@code StudienplanerFx.init}. Nichts hier darf den Start
 * blockieren oder abbrechen: Jeder Fehler wird zu einer Warnung, die nach dem Aufbau des Statusbands gezeigt wird.
 */
public final class DatenStart {

    /** Die Eigenschaft, die Spring für die Datenbank-URL liest (Rückfall: {@code application.properties}). */
    public static final String URL_EIGENSCHAFT = "spring.datasource.url";
    public static final String LOG_EIGENSCHAFT = "logging.file.name";

    /** Nichts vorbereitet (Standard, solange {@code init} nicht lief, zum Beispiel in Tests). */
    public static final Ergebnis LEER = new Ergebnis(Optional.empty(), Optional.empty());

    /**
     * @param ort     der benutzte Datenordner; leer, wenn schon das Bestimmen scheiterte
     * @param warnung Text für das Statusband (WARNUNG); leer, wenn alles gut ging oder es nichts zu sagen gibt
     * @param winzig  die Datenbank war beim Start unter der Winzig-Grenze: dann bleibt {@code stand.txt} beim Beenden unverändert
     */
    public record Ergebnis(Optional<DatenPfad.Ort> ort, Optional<String> warnung, boolean winzig, boolean laeuftSchon) {

        public Ergebnis(Optional<DatenPfad.Ort> ort, Optional<String> warnung) {
            this(ort, warnung, false, false);
        }

        public Ergebnis(Optional<DatenPfad.Ort> ort, Optional<String> warnung, boolean winzig) {
            this(ort, warnung, winzig, false);
        }
    }

    private DatenStart() {
    }

    /** Der echte Start: Ort aus der Klasse {@code anker} und dem Schalter, Eigenschaften des laufenden Programms. Wirft nie. */
    public static Ergebnis starten(Class<?> anker, LocalDateTime jetzt) {
        try {
            DatenPfad.Ort ort = DatenPfad.bestimme(anker);
            long nummer = ProcessHandle.current().pid();
            DatenSperre.Ergebnis sperre = DatenSperre.belegen(ort.datenordner(), nummer);
            if (!sperre.erhalten()) { // schon eine App auf diesem Ordner: nichts sichern, nichts öffnen
                return new Ergebnis(Optional.empty(), Optional.of(DatenSicherungText.laeuftSchon(sperre.andereNummer())), false, true);
            }
            java.util.List<String> umzug = java.util.List.of();
            String schalter = System.getProperty(DatenPfad.SCHALTER);
            if (schalter == null || schalter.isBlank()) { // mit Schalter gilt die Einstellungsdatei nicht (Tests)
                DatenUmzug.Ergebnis u = DatenUmzug.ausfuehren(DatenPfad.einstellungsdatei(anker), ort, DatenPfad.standardDatenordner(anker));
                if (!u.ort().datenordner().equals(ort.datenordner())) {
                    DatenSperre.belegen(u.ort().datenordner(), nummer); // der neue Ordner wird ebenfalls gesperrt
                }
                ort = u.ort();
                umzug = u.hinweise();
            }
            // Eine vorgemerkte Wiederherstellung läuft zuerst, noch vor der Start-Sicherung und vor Spring.
            Optional<String> wiederhergestellt = DatenWiederherstellung.ausfuehren(ort, jetzt);
            Ergebnis ergebnis = vorbereiten(ort, jetzt, System.getProperties());
            if (umzug.isEmpty() && wiederhergestellt.isEmpty()) {
                return ergebnis;
            }
            java.util.List<String> teile = new java.util.ArrayList<>(umzug);
            wiederhergestellt.ifPresent(teile::add);
            ergebnis.warnung().ifPresent(teile::add);
            return new Ergebnis(ergebnis.ort(), Optional.of(String.join(" ", teile)), ergebnis.winzig(), false);
        } catch (RuntimeException problem) {
            return new Ergebnis(Optional.empty(), Optional.of(DatenSicherungText.KOPIERFEHLER));
        }
    }

    /**
     * Setzt die URL (nur wenn {@code eigenschaften} sie noch nicht kennt) und sichert danach. Wirft nie.
     *
     * @param eigenschaften beim Start {@code System.getProperties()}; in Tests ein eigenes Objekt
     */
    public static Ergebnis vorbereiten(DatenPfad.Ort ort, LocalDateTime jetzt, Properties eigenschaften) {
        boolean fehler = false;
        // Zuerst, vor jeder Sicherung und vor Spring: nur lesen. Die Datei ändert sich dadurch nicht.
        Optional<String> rueckfall = Optional.empty();
        try {
            if (DatenKopf.zurueckgesetzt(ort.dbDatei())) {
                rueckfall = Optional.of(DatenSicherungText.zurueckgesetzt(
                        DatenSicherung.neuesteSaubere(ort).map(p -> p.getFileName().toString())));
            }
        } catch (RuntimeException unerwartet) {
            // keine Prüfung, kein Alarm
        }
        try {
            if (eigenschaften.getProperty(URL_EIGENSCHAFT) == null) {
                eigenschaften.setProperty(URL_EIGENSCHAFT, ort.jdbcUrl());
            }
            // Log neben der Datenbank (rollierend, Größe in application.properties); nur wenn nicht schon gesetzt
            if (eigenschaften.getProperty(LOG_EIGENSCHAFT) == null) {
                eigenschaften.setProperty(LOG_EIGENSCHAFT, ort.datenordner().resolve("logs").resolve("alloy.log").toString());
            }
        } catch (RuntimeException ungueltigerPfad) {
            fehler = true; // z. B. Semikolon im Pfad: Spring nimmt dann den Rückfall aus application.properties
        }
        try {
            fehler |= DatenSicherungText.meldung(DatenSicherung.sichern(ort, jetzt)).isPresent();
        } catch (RuntimeException unerwartet) {
            fehler = true;
        }
        boolean winzig = DatenSicherung.quelleWinzig(ort);
        java.util.List<String> teile = new java.util.ArrayList<>();
        if (fehler) {
            teile.add(DatenSicherungText.KOPIERFEHLER);
        }
        rueckfall.ifPresent(teile::add);
        DatenSauberWarnung.lesen(ort).ifPresent(teile::add); // die Prüfung nach dem letzten Beenden war nicht sauber
        return new Ergebnis(Optional.of(ort), teile.isEmpty() ? Optional.empty() : Optional.of(String.join(" ", teile)), winzig);
    }
}
