package de.studienplaner.service;

import de.studienplaner.service.LeistungskontoErgebnis.Bereich;
import de.studienplaner.service.LeistungskontoErgebnis.Modul;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Liest den Text des Leistungskontos aus Stine (Zeilenautomat über Zellen, rein, ohne Oberfläche). Es darf die ganze Seite sein
 * (Strg + A): Alles vor der Tabellenkopfzeile ("Datum, Angerechnete Credits, Note, Status") und alles nach den Gesamtangaben wird still
 * ignoriert. Zellen dürfen tabulatorgetrennt in einer Zeile oder jede in einer eigenen Zeile stehen. Aufbau der Tabelle: Studiengang,
 * dann je Bereich die Kopfzeile, die Moduleinträge (Kürzel, Titel, ["unvollständig"], [Punkte], [Note oder "b"], Status), die
 * wiederholte Namenszeile, die Summe und "Zum Bestehen sind mindestens X ...". Am Ende die Gesamtzeilen. Ohne Kopfzeile wird die
 * Tabelle direkt gelesen. Kleine Abweichungen in der Tabelle ergeben Warnungen (nur mit Zeilennummer, nie mit dem Text der Seite),
 * nur ein ganz unlesbarer Text einen {@link ImportFehler}. Der Name der Person ("Studienergebnisse von ...") steht vor der Tabelle
 * und wird nie gelesen.
 */
public final class LeistungskontoParser {

    private static final String ZAHL = "(\\d+(?:[.,]\\d+)?)";
    private static final Pattern NUR_ZAHL = Pattern.compile("^" + ZAHL + "$");
    private static final Pattern DATUM = Pattern.compile("^\\d{1,2}\\.\\d{1,2}\\.\\d{2,4}$");
    private static final Pattern SUMME = Pattern.compile("^(?:" + ZAHL + " )?(\\p{L}[\\p{L} ]*)$");
    private static final Pattern MINDEST = Pattern.compile("^Zum Bestehen\\D*?" + ZAHL + "\\b.*", Pattern.CASE_INSENSITIVE);
    private static final Pattern ERFORDERLICH = Pattern.compile("^Erforderliche\\D*?" + ZAHL + "$", Pattern.CASE_INSENSITIVE);
    private static final Pattern ERFORDERLICH_OHNE_ZAHL = Pattern.compile("^Erforderliche\\b.*:$", Pattern.CASE_INSENSITIVE);
    private static final Pattern GESAMTNOTE = Pattern.compile("^Gleitende Gesamtnote\\s*" + ZAHL + "$", Pattern.CASE_INSENSITIVE);
    private static final Pattern GESAMTNOTE_OHNE_ZAHL = Pattern.compile("^Gleitende Gesamtnote$", Pattern.CASE_INSENSITIVE);
    private static final Pattern KLAMMER_ENDE = Pattern.compile("\\s*\\([^)]*\\)$");
    private static final Set<String> BEKANNTE_STATUS = Set.of("offen", "bestanden", "nicht bestanden", "angemeldet");
    private static final int MAX_STATUS = 25;

    private enum Zustand { BEREICH, TITEL, DETAILS, SUMME, NACH_BEREICH, ENDE }

    /** Eine Zelle des Textes mit der Zeilennummer, in der sie stand. */
    private record Zelle(String text, int zeile) {
    }

    private final List<ImportWarnung> warnungen = new ArrayList<>();
    private final List<Bereich> bereiche = new ArrayList<>();
    private Zustand zustand = Zustand.BEREICH;
    private String studiengang;
    private String bereichName;
    private int bereichZeile;
    private BigDecimal mindest;
    private BigDecimal erreicht;
    private String bereichStatus;
    private List<Modul> module = new ArrayList<>();
    private BigDecimal gesamtCp;
    private BigDecimal erforderlich;
    private BigDecimal note;
    private boolean schlussGelesen;
    private boolean erwarteNote;
    private boolean erwarteErforderlich;

    // Das Modul, das gerade gelesen wird
    private String kuerzel;
    private String titel;
    private int modulZeile;
    private boolean unvollstaendig;
    private final List<BigDecimal> zahlen = new ArrayList<>();
    private boolean ohneNote;

    private LeistungskontoParser() {
    }

    /** Liest den Text; wirft {@link ImportFehler} bei leerem oder unlesbarem Text. */
    public static LeistungskontoErgebnis lesen(String text) {
        if (text == null || text.isBlank()) {
            throw new ImportFehler(ImportText.KONTO_LEER);
        }
        return new LeistungskontoParser().verarbeiten(text);
    }

    private LeistungskontoErgebnis verarbeiten(String text) {
        List<Zelle> zellen = zellen(text);
        int i = nachTabellenkopf(zellen);
        if (i >= zellen.size()) {
            throw new ImportFehler(ImportText.KONTO_UNLESBAR);
        }
        studiengang = ohneKlammer(zellen.get(i++).text());
        // Steht der Studiengang zweimal (Titel der Seite und Überschrift der Tabelle), zählt er einmal.
        if (i < zellen.size() && ohneKlammer(zellen.get(i).text()).equalsIgnoreCase(studiengang)) {
            i++;
        }
        for (; i < zellen.size(); i++) {
            zelleVerarbeiten(zellen.get(i));
        }
        abschliessen();
        return new LeistungskontoErgebnis(studiengang, bereiche, gesamtCp, erforderlich, note, warnungen);
    }

    /** Alle nicht leeren Zellen: Tabulatoren trennen Zellen, jede Zeile beginnt neue Zellen. */
    private static List<Zelle> zellen(String text) {
        String[] zeilen = text.replace(' ', ' ').replace(' ', ' ').replace(' ', ' ')
                .replace("​", "").replace("﻿", "").split("\\r\\n|\\r|\\n", -1);
        List<Zelle> zellen = new ArrayList<>();
        for (int n = 0; n < zeilen.length; n++) {
            for (String roh : zeilen[n].split("\t", -1)) {
                String zelle = roh.replaceAll(" +", " ").strip();
                if (!zelle.isEmpty()) {
                    zellen.add(new Zelle(zelle, n + 1));
                }
            }
        }
        return zellen;
    }

    /**
     * Der Index der ersten Zelle nach der Tabellenkopfzeile ("Datum", "Angerechnete Credits", "Note", "Status"); ohne Kopfzeile 0,
     * dann beginnt die Tabelle am Anfang des Textes.
     */
    private static int nachTabellenkopf(List<Zelle> zellen) {
        for (int i = 0; i < zellen.size(); i++) {
            if (!zellen.get(i).text().equalsIgnoreCase("Datum")) {
                continue;
            }
            boolean punkte = false;
            boolean notenspalte = false;
            for (int j = i + 1; j < Math.min(zellen.size(), i + 7); j++) {
                String z = zellen.get(j).text();
                punkte |= z.toLowerCase(Locale.ROOT).contains("credits");
                notenspalte |= z.equalsIgnoreCase("Note");
                if (z.equalsIgnoreCase("Status") && punkte && notenspalte) {
                    return j + 1;
                }
            }
        }
        return 0;
    }

    private static String ohneKlammer(String name) {
        return KLAMMER_ENDE.matcher(name).replaceFirst("");
    }

    private void zelleVerarbeiten(Zelle zelle) {
        String text = zelle.text();
        int zeile = zelle.zeile();
        if (zustand == Zustand.ENDE) {
            endeZelle(text);
            return;
        }
        // Die Schlusszeilen gelten in jedem Zustand; ein offenes Modul davor war dann kein echtes.
        if (schlussZelle(text)) {
            kuerzel = null;
            return;
        }
        switch (zustand) {
            case BEREICH -> bereichZelle(text, zeile);
            case TITEL -> {
                titel = text;
                zustand = Zustand.DETAILS;
            }
            case DETAILS -> detailZelle(text, zeile);
            case SUMME -> summeZelle(text, zeile);
            case NACH_BEREICH -> nachBereichZelle(text, zeile);
            default -> { }
        }
    }

    /** Erkennt "Erforderliche ..." und die Gesamtnote; true, wenn die Zelle eine war. */
    private boolean schlussZelle(String text) {
        Matcher m = GESAMTNOTE.matcher(text);
        if (m.matches()) {
            note = zahl(m.group(1));
        } else if ((m = ERFORDERLICH.matcher(text)).matches()) {
            erforderlich = zahl(m.group(1));
        } else if (GESAMTNOTE_OHNE_ZAHL.matcher(text).matches()) {
            erwarteNote = true;
        } else if (ERFORDERLICH_OHNE_ZAHL.matcher(text).matches()) {
            erwarteErforderlich = true;
        } else {
            return false;
        }
        schlussGelesen = true;
        zustand = Zustand.ENDE;
        return true;
    }

    /** Nach den Gesamtangaben wird nur noch Zahl und Gesamtnote gelesen; alles andere (Fußzeilen, englische Texte) ist egal. */
    private void endeZelle(String text) {
        if (schlussZelle(text)) {
            return;
        }
        if (NUR_ZAHL.matcher(text).matches()) {
            if (erwarteNote && note == null) {
                note = zahl(text);
            } else if (erwarteErforderlich && erforderlich == null) {
                erforderlich = zahl(text);
            } else if (gesamtCp == null && !erwarteNote) {
                gesamtCp = zahl(text);
            }
        }
    }

    private void bereichZelle(String text, int zeile) {
        if (bereichName == null) {
            if (statusWort(text) || NUR_ZAHL.matcher(text).matches()) {
                unbekannt(zeile);
            } else {
                bereichName = text;
                bereichZeile = zeile;
            }
        } else if (text.equalsIgnoreCase(bereichName)) {
            zustand = Zustand.SUMME;
        } else if (MINDEST.matcher(text).matches()) {
            // Die wiederholte Namenszeile fehlt: den Bereich trotzdem abschließen.
            zustand = Zustand.SUMME;
            summeZelle(text, zeile);
        } else if (statusWort(text)) {
            unbekannt(zeile);
        } else {
            // Ein Kürzel; es darf Leerzeichen, Schrägstrich, Punkt enthalten oder rein numerisch sein.
            kuerzel = text;
            modulZeile = zeile;
            titel = null;
            unvollstaendig = false;
            ohneNote = false;
            zahlen.clear();
            zustand = Zustand.TITEL;
        }
    }

    private void detailZelle(String text, int zeile) {
        if (text.equalsIgnoreCase("unvollständig") || text.equalsIgnoreCase("unvollstaendig")) {
            unvollstaendig = true;
        } else if (text.equalsIgnoreCase("b")) {
            ohneNote = true;
        } else if (NUR_ZAHL.matcher(text).matches()) {
            zahlen.add(zahl(text));
        } else if (DATUM.matcher(text).matches()) {
            // Die Spalte "Datum" ist für den Import ohne Bedeutung.
        } else if (statusWort(text) || text.matches("\\p{L}[\\p{L} ]*") && text.length() <= MAX_STATUS) {
            modulAbschliessen(text, zeile);
        } else {
            unbekannt(zeile);
        }
    }

    private void modulAbschliessen(String status, int zeile) {
        if (!statusWort(status)) {
            warnungen.add(new ImportWarnung(zeile, ImportText.unbekannterStatus(status)));
        }
        BigDecimal cp = zahlen.isEmpty() ? null : zahlen.get(0);
        BigDecimal modulNote = zahlen.size() > 1 ? zahlen.get(1) : null;
        if (zahlen.size() > 2) {
            warnungen.add(new ImportWarnung(modulZeile, ImportText.zuvielZahlen(kuerzel)));
        }
        if (modulNote != null && (modulNote.compareTo(BigDecimal.ONE) < 0 || modulNote.compareTo(new BigDecimal("5")) > 0)) {
            warnungen.add(new ImportWarnung(zeile, ImportText.unleserlicheNote(modulNote.toPlainString())));
            modulNote = null;
        }
        module.add(new Modul(kuerzel, titel, unvollstaendig, cp, modulNote, ohneNote, status, modulZeile));
        kuerzel = null;
        zustand = Zustand.BEREICH;
    }

    private void summeZelle(String text, int zeile) {
        Matcher mindestTreffer = MINDEST.matcher(text);
        Matcher summe = SUMME.matcher(text);
        if (mindestTreffer.matches()) {
            mindest = zahl(mindestTreffer.group(1));
            bereichAbschliessen();
        } else if (NUR_ZAHL.matcher(text).matches() && erreicht == null) {
            erreicht = zahl(text);
        } else if (summe.matches() && bereichStatus == null) {
            if (summe.group(1) != null) {
                erreicht = zahl(summe.group(1));
            }
            bereichStatus = summe.group(2);
        } else {
            unbekannt(zeile);
        }
    }

    private void nachBereichZelle(String text, int zeile) {
        if (ohneKlammer(text).equalsIgnoreCase(studiengang)) {
            zustand = Zustand.ENDE;
            return;
        }
        zustand = Zustand.BEREICH;
        bereichName = null;
        bereichZelle(text, zeile);
    }

    private void bereichAbschliessen() {
        bereiche.add(new Bereich(bereichName, mindest, erreicht, bereichStatus, module, bereichZeile));
        module = new ArrayList<>();
        bereichName = null;
        mindest = null;
        erreicht = null;
        bereichStatus = null;
        zustand = Zustand.NACH_BEREICH;
    }

    private void abschliessen() {
        if (zustand == Zustand.SUMME && bereichName != null) {
            // "Zum Bestehen" fehlt (Text abgeschnitten): der Bereich zählt trotzdem.
            warnungen.add(new ImportWarnung(0, ImportText.KONTO_ENDE));
            bereichAbschliessen();
        } else if (zustand == Zustand.TITEL || zustand == Zustand.DETAILS) {
            warnungen.add(new ImportWarnung(modulZeile, ImportText.modulOhneAbschluss(kuerzel)));
            warnungen.add(new ImportWarnung(0, ImportText.KONTO_ENDE));
        }
        if (bereiche.isEmpty() && !schlussGelesen) {
            throw new ImportFehler(ImportText.KONTO_UNLESBAR);
        }
        if (!schlussGelesen) {
            warnungen.add(new ImportWarnung(0, ImportText.KONTO_SCHLUSS_FEHLT));
        }
        summenPruefen();
    }

    private void summenPruefen() {
        BigDecimal alle = BigDecimal.ZERO;
        BigDecimal mindestSumme = BigDecimal.ZERO;
        boolean alleMindest = !bereiche.isEmpty();
        for (Bereich b : bereiche) {
            BigDecimal gezaehlt = BigDecimal.ZERO;
            for (Modul m : b.module()) {
                if (m.istBestanden() && m.cp() != null) {
                    gezaehlt = gezaehlt.add(m.cp());
                }
            }
            alle = alle.add(gezaehlt);
            if (b.erreichtCp() != null && gezaehlt.compareTo(b.erreichtCp()) != 0) {
                warnungen.add(new ImportWarnung(b.zeile(), ImportText.bereichSumme(b.name(), anzeige(gezaehlt),
                        anzeige(b.erreichtCp()))));
            }
            if (b.mindestCp() == null) {
                alleMindest = false;
            } else {
                mindestSumme = mindestSumme.add(b.mindestCp());
            }
        }
        if (gesamtCp != null && alle.compareTo(gesamtCp) != 0) {
            warnungen.add(new ImportWarnung(0, ImportText.gesamtSumme(anzeige(alle), anzeige(gesamtCp))));
        }
        if (alleMindest && erforderlich != null && mindestSumme.compareTo(erforderlich) != 0) {
            warnungen.add(new ImportWarnung(0, ImportText.mindestSumme(anzeige(mindestSumme), anzeige(erforderlich))));
        }
    }

    private void unbekannt(int zeile) {
        warnungen.add(new ImportWarnung(zeile, ImportText.unbekannteZeile(zeile)));
    }

    private static boolean statusWort(String text) {
        return BEKANNTE_STATUS.contains(text.toLowerCase(Locale.ROOT));
    }

    private static BigDecimal zahl(String text) {
        return new BigDecimal(text.replace(',', '.'));
    }

    private static String anzeige(BigDecimal wert) {
        return wert.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
