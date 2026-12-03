package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Runde 15b (9): liest den Text eines Anki-Exports („Notizen als Klartext“, Tabulator) oder eine CSV (Komma oder Semikolon, Anführungszeichen)
 * und liefert je Zeile Vorder- und Rückseite (Spalte 1 und 2). Zeilen mit {@code #} am Anfang sind Kopfzeilen ({@code #separator:tab} legt
 * das Trennzeichen fest). HTML-Tags fallen weg, {@code <br>} wird zum Zeilenumbruch, Zeichen wie {@code &nbsp;} werden dekodiert. Rein, ohne
 * JavaFX und Spring; der Inhalt wird nirgends gespeichert oder protokolliert.
 * shortcut: nur Text und CSV, keine .apkg (bräuchte eine SQLite-Bibliothek); Spalten ab 3 (Tags, Notiztyp) werden ignoriert.
 */
public final class AnkiImport {

    /** Eine gelesene Karte. */
    public record Paar(String vorderseite, String rueckseite) { }

    private static final Pattern UMBRUCH = Pattern.compile("(?i)<br\\s*/?>|</div>|</p>");
    private static final Pattern TAG = Pattern.compile("<[^>]*>");

    private AnkiImport() {
    }

    /** Die Paare der Datei in ihrer Reihenfolge; Zeilen mit weniger als zwei gefüllten Spalten fehlen. */
    public static List<Paar> lesen(String inhalt) {
        String text = inhalt == null ? "" : inhalt.startsWith("﻿") ? inhalt.substring(1) : inhalt;
        Character trenner = null;
        java.util.Set<Integer> ueberspringen = new java.util.HashSet<>();
        // Kopfzeilen vorab: Trennzeichen und Spalten, die keine Kartenseite sind
        for (String zeile : text.split("\\R")) {
            if (zeile.isBlank()) {
                continue;
            }
            if (!zeile.startsWith("#")) {
                if (trenner == null) {
                    trenner = zeile.contains("\t") ? Character.valueOf('\t') : zeile.contains(";") ? Character.valueOf(';') : Character.valueOf(',');
                }
                break;
            }
            if (zeile.startsWith("#separator:")) {
                trenner = trenner(zeile.substring("#separator:".length()).strip());
            }
            // Anki legt Kennung, Notiztyp und Stapel als eigene Spalten vorn ab („#guid column:1“): diese Spalten überspringen
            var m = Pattern.compile("^#(guid|notetype|deck) column:(\\d+)").matcher(zeile);
            if (m.find()) {
                ueberspringen.add(Integer.parseInt(m.group(2)) - 1);
            }
        }
        List<Paar> paare = new ArrayList<>();
        for (List<String> alle : zeilen(text, trenner == null ? ',' : trenner)) {
            List<String> spalten = new ArrayList<>();
            for (int i = 0; i < alle.size(); i++) {
                if (!ueberspringen.contains(i)) {
                    spalten.add(alle.get(i));
                }
            }
            if (spalten.size() < 2) {
                continue;
            }
            String vorne = bereinigen(spalten.get(0));
            String hinten = bereinigen(spalten.get(1));
            if (!vorne.isEmpty() && !hinten.isEmpty()) {
                paare.add(new Paar(vorne, hinten));
            }
        }
        return paare;
    }

    private static Character trenner(String name) {
        return switch (name.toLowerCase()) {
            case "tab" -> '\t';
            case "comma" -> ',';
            case "semicolon" -> ';';
            case "pipe" -> '|';
            case "space" -> ' ';
            default -> name.length() == 1 ? name.charAt(0) : null;
        };
    }

    /** Zerlegt den Text in Zeilen und Spalten; ein Wert in Anführungszeichen darf Trennzeichen und Zeilenumbrüche enthalten. */
    private static List<List<String>> zeilen(String text, char trenner) {
        List<List<String>> zeilen = new ArrayList<>();
        List<String> zeile = new ArrayList<>();
        StringBuilder wert = new StringBuilder();
        boolean zitat = false;
        boolean anfang = true; // am Anfang einer Zeile: # = Kopfzeile
        boolean kopf = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (anfang) {
                kopf = c == '#';
                anfang = false;
            }
            if (kopf && c != '\n' && c != '\r') {
                continue;
            }
            if (zitat) {
                if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    wert.append('"');
                    i++;
                } else if (c == '"') {
                    zitat = false;
                } else {
                    wert.append(c);
                }
            } else if (c == '"' && wert.isEmpty()) {
                zitat = true;
            } else if (c == trenner) {
                zeile.add(wert.toString());
                wert.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                if (!kopf) {
                    zeile.add(wert.toString());
                    zeilen.add(zeile);
                }
                zeile = new ArrayList<>();
                wert.setLength(0);
                anfang = true;
                kopf = false;
            } else {
                wert.append(c);
            }
        }
        if (!kopf && (!wert.isEmpty() || !zeile.isEmpty())) {
            zeile.add(wert.toString());
            zeilen.add(zeile);
        }
        return zeilen;
    }

    /** HTML zu schlichtem Text: Umbrüche, Tags weg, Zeichen dekodiert, Ränder weg. */
    static String bereinigen(String html) {
        String t = TAG.matcher(UMBRUCH.matcher(html).replaceAll("\n")).replaceAll("");
        t = t.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
                .replace("&apos;", "'").replace("&amp;", "&");
        return t.strip();
    }
}
