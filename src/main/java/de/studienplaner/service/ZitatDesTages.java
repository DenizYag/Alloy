package de.studienplaner.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Reine Logik (ohne JavaFX, ohne Internet): Das Zitat des Tages kommt aus der mitgelieferten Datei zitate.txt
 * (UTF-8, pro Zeile "Text | Autor | Werk | Erklärung"; die Erklärung ist freiwillig). Es wird deterministisch aus dem Datum gewählt ({@link ZitatReihenfolge}): jeden Tag ein
 * anderes, in gemischter Reihenfolge ohne Wiederholung, bis alle einmal dran waren. So bleibt es über den ganzen Tag
 * gleich und wechselt um Mitternacht.
 */
public final class ZitatDesTages {

    /** Name der Datei im Klassenpfad (src/main/resources). */
    public static final String DATEI = "/zitate.txt";

    private ZitatDesTages() {
    }

    /**
     * Wählt das Zitat für einen Tag. Gibt es keine Zitate, ist das Ergebnis leer (der Bereich im Menü bleibt dann
     * leer, es ist kein Fehler).
     */
    public static Optional<Zitat> fuer(List<Zitat> zitate, LocalDate tag) {
        if (zitate == null || zitate.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(zitate.get(ZitatReihenfolge.index(zitate.size(), tag)));
    }

    /**
     * Liest Zitate aus einem Reader. Leere Zeilen und Zeilen mit "#" am Anfang werden ignoriert; defekte Zeilen
     * (weniger als drei oder mehr als vier Teile oder ein leerer Text, Autor oder Werk) werden übersprungen. Das vierte
     * Teil (Erklärung) darf fehlen oder leer sein: Das Zitat gilt dann als Zitat ohne Erklärung.
     */
    public static List<Zitat> laden(Reader quelle) throws IOException {
        List<Zitat> ergebnis = new ArrayList<>();
        BufferedReader leser = quelle instanceof BufferedReader b ? b : new BufferedReader(quelle);
        String zeile;
        while ((zeile = leser.readLine()) != null) {
            zeile = zeile.strip();
            // Ein BOM am Dateianfang stört nicht.
            if (!zeile.isEmpty() && zeile.charAt(0) == '﻿') {
                zeile = zeile.substring(1).strip();
            }
            if (zeile.isEmpty() || zeile.startsWith("#")) {
                continue;
            }
            String[] teile = zeile.split("\\|", -1);
            if (teile.length < 3 || teile.length > 4) {
                continue;
            }
            String text = teile[0].strip();
            String autor = teile[1].strip();
            String werk = teile[2].strip();
            if (text.isEmpty() || autor.isEmpty() || werk.isEmpty()) {
                continue;
            }
            String erklaerung = teile.length == 4 ? teile[3].strip() : "";
            ergebnis.add(new Zitat(text, autor, werk, erklaerung.isEmpty() ? null : erklaerung));
        }
        return ergebnis;
    }

    /** Die mitgelieferte Datei; fehlt sie oder ist sie nicht lesbar, ist die Liste leer. */
    public static List<Zitat> ausDatei() {
        try (InputStream strom = ZitatDesTages.class.getResourceAsStream(DATEI)) {
            if (strom == null) {
                return List.of();
            }
            return laden(new InputStreamReader(strom, StandardCharsets.UTF_8));
        } catch (IOException fehler) {
            return List.of();
        }
    }
}
