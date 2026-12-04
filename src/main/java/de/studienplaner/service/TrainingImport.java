package de.studienplaner.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fitness-Import (rein): liest eine Trainings-Datei als Tabelle (CSV mit ; , oder Tab, oder JSON als Liste von Objekten), schlägt eine
 * Spaltenzuordnung vor (deutsche und englische Namen, zum Beispiel aus einem Liftosaur- oder anderem Export) und macht daraus Sätze. Jede Zeile ohne
 * Spalte „Sätze“ zählt als ein Satz; gleiche Zeilen eines Tages (Übung, Gewicht, Wiederholungen) werden zusammengezählt. Der Dateiinhalt wird nie
 * gespeichert; gespeichert werden nur die Sätze und die Spaltennamen der Zuordnung.
 */
public final class TrainingImport {

    public record Tabelle(List<String> kopf, List<List<String>> zeilen) { }

    /** Spaltennummern; -1 = nicht zugeordnet (Sätze darf fehlen). */
    public record Zuordnung(int datum, int uebung, int gewicht, int wiederholungen, int saetze) {
        public boolean vollstaendig() {
            return datum >= 0 && uebung >= 0 && gewicht >= 0 && wiederholungen >= 0;
        }
    }

    /** Ein Satz-Eintrag mit Schlüssel zum Erkennen Doppelter. */
    public record Eintrag(LocalDate datum, String uebung, double kg, int wiederholungen, int saetze) {
        public String schluessel() {
            return datum + "|" + uebung.toLowerCase(Locale.GERMAN) + "|" + LebenRechnung.zahl(kg, 2) + "|" + wiederholungen;
        }
    }

    /** Ergebnis: die Einträge und wie viele Zeilen nicht lesbar waren (nur die Zahl). */
    public record Ergebnis(List<Eintrag> eintraege, int uebersprungen, int aufwaermen) {
        public Ergebnis(List<Eintrag> eintraege, int uebersprungen) {
            this(eintraege, uebersprungen, 0);
        }
    }

    /** Spalten, die einen Aufwärmsatz markieren (Liftosaur: „Is Warmup Set?“); solche Zeilen zählen nicht als Training. */
    private static final List<String> AUFWAERM_SPALTEN = List.of("is warmup set?", "warmup", "warm-up", "aufwärmsatz", "aufwärmen");

    public static final String[] FELDER = {Sprache.t("Datum", "Date"), Sprache.t("Übung", "Exercise"), Sprache.t("Gewicht", "Weight"),
            Sprache.t("Wiederholungen", "Repetitions"), Sprache.t("Sätze", "Sets")};
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final List<DateTimeFormatter> DATUMSFORMATE = List.of(DateTimeFormatter.ISO_LOCAL_DATE, DateTimeFormatter.ofPattern("d.M.uuuu"),
            DateTimeFormatter.ofPattern("d.M.uu"));
    private static final Pattern ISO_ANFANG = Pattern.compile("^(\\d{4}-\\d{2}-\\d{2})");
    private static final Pattern ZAHL = Pattern.compile("-?\\d+(?:[.,]\\d+)?");

    private TrainingImport() {
    }

    /** Liest CSV oder JSON. @throws IllegalArgumentException wenn nichts Lesbares darin steht */
    public static Tabelle lesen(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(Sprache.t("Die Datei ist leer.", "The file is empty."));
        }
        String t = text.strip();
        if (t.startsWith("﻿")) {
            t = t.substring(1);
        }
        return t.startsWith("[") || t.startsWith("{") ? json(t) : csv(t);
    }

    private static Tabelle csv(String text) {
        List<String> zeilen = LaufImport.csvZeilen(text);
        String kopfZeile = zeilen.get(0);
        char trenner = trenner(kopfZeile);
        List<String> kopf = felder(kopfZeile, trenner);
        List<List<String>> daten = new ArrayList<>();
        for (int i = 1; i < zeilen.size(); i++) {
            daten.add(felder(zeilen.get(i), trenner));
        }
        if (kopf.size() < 2) {
            throw new IllegalArgumentException(Sprache.t("Die Datei hat keine erkennbaren Spalten.", "The file has no recognizable columns."));
        }
        return new Tabelle(kopf, daten);
    }

    private static char trenner(String kopf) {
        int semikolon = kopf.length() - kopf.replace(";", "").length();
        int komma = kopf.length() - kopf.replace(",", "").length();
        int tab = kopf.length() - kopf.replace("\t", "").length();
        return tab >= semikolon && tab >= komma && tab > 0 ? '\t' : semikolon >= komma && semikolon > 0 ? ';' : ',';
    }

    /** Ein CSV-Feld darf in Anführungszeichen stehen (dann mit Trennzeichen und doppelten Anführungszeichen). */
    static List<String> felder(String zeile, char trenner) {
        List<String> liste = new ArrayList<>();
        StringBuilder feld = new StringBuilder();
        boolean inAnf = false;
        for (int i = 0; i < zeile.length(); i++) {
            char c = zeile.charAt(i);
            if (c == '"') {
                if (inAnf && i + 1 < zeile.length() && zeile.charAt(i + 1) == '"') {
                    feld.append('"');
                    i++;
                } else {
                    inAnf = !inAnf;
                }
            } else if (c == trenner && !inAnf) {
                liste.add(feld.toString().strip());
                feld.setLength(0);
            } else {
                feld.append(c);
            }
        }
        liste.add(feld.toString().strip());
        return liste;
    }

    private static Tabelle json(String text) {
        JsonNode wurzel;
        try {
            wurzel = JSON.readTree(text);
        } catch (Exception unlesbar) {
            throw new IllegalArgumentException(Sprache.t("Die JSON-Datei ist nicht lesbar.", "The JSON file cannot be read."));
        }
        JsonNode liste = ersteListe(wurzel);
        if (liste == null) {
            throw new IllegalArgumentException(Sprache.t("In der JSON-Datei steht keine Liste von Trainings.", "The JSON file contains no list of workouts."));
        }
        List<Map<String, String>> objekte = new ArrayList<>();
        for (JsonNode n : liste) {
            Map<String, String> flach = new LinkedHashMap<>();
            flach("", n, flach);
            objekte.add(flach);
        }
        Set<String> kopf = new LinkedHashSet<>();
        objekte.forEach(o -> kopf.addAll(o.keySet()));
        List<String> spalten = new ArrayList<>(kopf);
        List<List<String>> zeilen = new ArrayList<>();
        for (Map<String, String> o : objekte) {
            List<String> z = new ArrayList<>();
            spalten.forEach(s -> z.add(o.getOrDefault(s, "")));
            zeilen.add(z);
        }
        return new Tabelle(spalten, zeilen);
    }

    /** Die erste Liste von Objekten (die Wurzel selbst oder ein Feld, in die Tiefe). */
    private static JsonNode ersteListe(JsonNode n) {
        if (n.isArray() && n.size() > 0 && n.get(0).isObject()) {
            return n;
        }
        if (n.isObject() || n.isArray()) {
            for (JsonNode kind : n) {
                JsonNode gefunden = ersteListe(kind);
                if (gefunden != null) {
                    return gefunden;
                }
            }
        }
        return null;
    }

    private static void flach(String praefix, JsonNode n, Map<String, String> ziel) {
        if (n.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> felder = n.fields();
            while (felder.hasNext()) {
                Map.Entry<String, JsonNode> f = felder.next();
                if (!f.getValue().isArray()) {
                    flach(praefix.isEmpty() ? f.getKey() : praefix + "." + f.getKey(), f.getValue(), ziel);
                }
            }
        } else if (!n.isNull()) {
            ziel.put(praefix, n.asText());
        }
    }

    // ---------------------------------------------------------------- Zuordnung

    private static final List<List<String>> NAMEN = List.of(
            List.of("datum", "date", "workout datetime", "datetime", "day", "tag", "start"),
            List.of("übung", "uebung", "exercise", "exercise name", "name", "übungsname"),
            List.of("gewicht", "weight", "completed weight value", "weight value", "kg", "last"),
            List.of("wiederholungen", "wdh", "reps", "completed reps", "repetitions"),
            List.of("sätze", "saetze", "sets", "set count"));

    /** Vorschlag nach Spaltennamen (erst genau, dann enthält). */
    public static Zuordnung vorschlag(List<String> kopf) {
        int[] wahl = new int[5];
        for (int f = 0; f < 5; f++) {
            wahl[f] = finden(kopf, NAMEN.get(f));
        }
        return new Zuordnung(wahl[0], wahl[1], wahl[2], wahl[3], wahl[4]);
    }

    private static int finden(List<String> kopf, List<String> namen) {
        for (String n : namen) {
            for (int i = 0; i < kopf.size(); i++) {
                if (kopf.get(i).strip().toLowerCase(Locale.GERMAN).equals(n)) {
                    return i;
                }
            }
        }
        for (String n : namen) {
            for (int i = 0; i < kopf.size(); i++) {
                if (n.length() > 3 && kopf.get(i).toLowerCase(Locale.GERMAN).contains(n)) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** Die gespeicherte Zuordnung (Spaltennamen, durch | getrennt) auf diese Datei anwenden; fehlende Namen fallen auf den Vorschlag zurück. */
    public static Zuordnung gespeichert(List<String> kopf, String text) {
        Zuordnung v = vorschlag(kopf);
        if (text == null) {
            return v;
        }
        String[] namen = text.split("\\|", -1);
        int[] w = {v.datum(), v.uebung(), v.gewicht(), v.wiederholungen(), v.saetze()};
        for (int f = 0; f < Math.min(5, namen.length); f++) {
            int i = kopf.indexOf(namen[f]);
            if (i >= 0) {
                w[f] = i;
            }
        }
        return new Zuordnung(w[0], w[1], w[2], w[3], w[4]);
    }

    public static String alsText(List<String> kopf, Zuordnung z) {
        int[] w = {z.datum(), z.uebung(), z.gewicht(), z.wiederholungen(), z.saetze()};
        List<String> namen = new ArrayList<>();
        for (int i : w) {
            namen.add(i >= 0 && i < kopf.size() ? kopf.get(i).replace("|", "") : "");
        }
        return String.join("|", namen);
    }

    // ---------------------------------------------------------------- Umsetzen

    public static Ergebnis umsetzen(Tabelle t, Zuordnung z) {
        Map<String, Eintrag> zusammen = new LinkedHashMap<>();
        int uebersprungen = 0;
        int aufwaermen = 0;
        int aufwaermSpalte = -1;
        for (int i = 0; i < t.kopf().size() && aufwaermSpalte < 0; i++) {
            if (AUFWAERM_SPALTEN.contains(t.kopf().get(i).strip().toLowerCase(Locale.GERMAN))) {
                aufwaermSpalte = i;
            }
        }
        for (List<String> zeile : t.zeilen()) {
            String aufwaerm = feld(zeile, aufwaermSpalte).strip().toLowerCase(Locale.ROOT);
            if (aufwaerm.equals("1") || aufwaerm.equals("true") || aufwaerm.equals("ja") || aufwaerm.equals("yes")) {
                aufwaermen++;
                continue;
            }
            Optional<Eintrag> e = zeile(zeile, z);
            if (e.isEmpty()) {
                uebersprungen++;
                continue;
            }
            Eintrag neu = e.get();
            zusammen.merge(neu.schluessel(), neu, (a, b) -> new Eintrag(a.datum(), a.uebung(), a.kg(), a.wiederholungen(), a.saetze() + b.saetze()));
        }
        return new Ergebnis(new ArrayList<>(zusammen.values()), uebersprungen, aufwaermen);
    }

    private static Optional<Eintrag> zeile(List<String> zeile, Zuordnung z) {
        try {
            LocalDate datum = datum(feld(zeile, z.datum()));
            String uebung = feld(zeile, z.uebung()).strip();
            Double kg = gewicht(feld(zeile, z.gewicht()));
            Integer wdh = ganz(feld(zeile, z.wiederholungen()));
            Integer saetze = z.saetze() < 0 ? Integer.valueOf(1) : ganz(feld(zeile, z.saetze()));
            if (datum == null || uebung.isEmpty() || kg == null || kg < 0 || kg > 1000 || wdh == null || wdh <= 0 || saetze == null || saetze <= 0) {
                return Optional.empty();
            }
            return Optional.of(new Eintrag(datum, uebung.length() > 120 ? uebung.substring(0, 120) : uebung, kg, wdh, saetze));
        } catch (RuntimeException unlesbar) {
            return Optional.empty();
        }
    }

    private static String feld(List<String> zeile, int i) {
        return i >= 0 && i < zeile.size() ? zeile.get(i) : "";
    }

    static LocalDate datum(String text) {
        String t = text.strip();
        // Zeitstempel in UTC (Liftosaur: „2026-11-18T23:30:00.000Z“): der Tag zählt in der Zeitzone des Rechners, sonst landet ein Abendtraining am Vortag
        if (t.length() > 10 && (t.endsWith("Z") || t.matches(".*T.*[+-]\\d{2}:?\\d{2}$"))) {
            try {
                return java.time.OffsetDateTime.parse(t).atZoneSameInstant(java.time.ZoneId.systemDefault()).toLocalDate();
            } catch (RuntimeException keinZeitstempel) {
                // weiter mit dem Datum am Anfang
            }
        }
        Matcher iso = ISO_ANFANG.matcher(t);
        if (iso.find()) {
            return LocalDate.parse(iso.group(1));
        }
        String nurDatum = t.split("[ T]")[0];
        for (DateTimeFormatter f : DATUMSFORMATE) {
            try {
                return LocalDate.parse(nurDatum, f);
            } catch (RuntimeException naechstes) {
                // nächstes Format
            }
        }
        return null;
    }

    /** "80,5", "80.5 kg", "176 lb" (in kg umgerechnet, eine Nachkommastelle). */
    static Double gewicht(String text) {
        Matcher m = ZAHL.matcher(text);
        if (!m.find()) {
            return null;
        }
        double wert = Double.parseDouble(m.group().replace(',', '.'));
        if (text.toLowerCase(Locale.ROOT).contains("lb")) {
            wert = LebenRechnung.runden(wert * 0.45359237, 1);
        }
        return wert;
    }

    private static Integer ganz(String text) {
        Matcher m = ZAHL.matcher(text);
        return m.find() ? (int) Math.round(Double.parseDouble(m.group().replace(',', '.'))) : null;
    }
}
