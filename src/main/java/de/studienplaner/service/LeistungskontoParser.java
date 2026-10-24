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
 * Liest den Text des Leistungskontos aus Stine (Zeilenautomat, rein, ohne Oberfläche). Aufbau: Studiengang, dann je Bereich
 * die Kopfzeile, die Moduleinträge (Kürzel, Titel, ["unvollständig"], [Punkte], [Note oder "b"], Status), die wiederholte
 * Namenszeile, die Summenzeile und "Zum Bestehen ...". Am Ende die Gesamtzeilen. Kleine Abweichungen ergeben Warnungen,
 * nur ein ganz unlesbarer Text einen {@link ImportFehler}.
 */
public final class LeistungskontoParser {

    private static final String ZAHL = "(\\d+(?:[.,]\\d+)?)";
    private static final Pattern NUR_ZAHL = Pattern.compile("^" + ZAHL + "$");
    private static final Pattern SUMME = Pattern.compile("^(?:" + ZAHL + " )?(\\p{L}[\\p{L} ]*)$");
    private static final Pattern MINDEST = Pattern.compile("^Zum Bestehen\\D*?" + ZAHL + "\\b.*", Pattern.CASE_INSENSITIVE);
    private static final Pattern ERFORDERLICH = Pattern.compile("^Erforderliche\\D*?" + ZAHL + "$", Pattern.CASE_INSENSITIVE);
    private static final Pattern GESAMTNOTE = Pattern.compile("^Gleitende Gesamtnote\\s*" + ZAHL + "$", Pattern.CASE_INSENSITIVE);
    private static final Set<String> BEKANNTE_STATUS = Set.of("offen", "bestanden", "nicht bestanden", "angemeldet");

    private enum Zustand { BEREICH, TITEL, DETAILS, SUMME, NACH_BEREICH, ENDE }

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
        String[] zeilen = text.replace(' ', ' ').replace(' ', ' ').replace(' ', ' ')
                .replace("​", "").replace("﻿", "").split("\\r\\n|\\r|\\n", -1);
        int nummer = 0;
        for (String roh : zeilen) {
            nummer++;
            String zeile = roh.replaceAll("[\\t ]+", " ").strip();
            if (zeile.isEmpty()) {
                continue;
            }
            if (studiengang == null) {
                studiengang = zeile;
                continue;
            }
            zeileVerarbeiten(zeile, nummer);
        }
        abschliessen();
        return new LeistungskontoErgebnis(studiengang, bereiche, gesamtCp, erforderlich, note, warnungen);
    }

    private void zeileVerarbeiten(String zeile, int nummer) {
        // Die Schlusszeilen werden in jedem Zustand erkannt (auch wenn die Studiengang-Zeile beim Kopieren fehlt).
        if (zustand != Zustand.TITEL && zustand != Zustand.DETAILS && schlussZeile(zeile)) {
            return;
        }
        switch (zustand) {
            case BEREICH -> bereichZeile(zeile, nummer);
            case TITEL -> {
                titel = zeile;
                zustand = Zustand.DETAILS;
            }
            case DETAILS -> detailZeile(zeile, nummer);
            case SUMME -> summeZeile(zeile, nummer);
            case NACH_BEREICH -> nachBereichZeile(zeile, nummer);
            case ENDE -> endeZeile(zeile, nummer);
        }
    }

    /** Erkennt "Erforderliche ..." und die Gesamtnote; true, wenn die Zeile eine war. */
    private boolean schlussZeile(String zeile) {
        Matcher m = GESAMTNOTE.matcher(zeile);
        if (m.matches()) {
            note = zahl(m.group(1));
        } else if ((m = ERFORDERLICH.matcher(zeile)).matches()) {
            erforderlich = zahl(m.group(1));
        } else {
            return false;
        }
        schlussGelesen = true;
        zustand = Zustand.ENDE;
        return true;
    }

    private void bereichZeile(String zeile, int nummer) {
        if (bereichName == null) {
            bereichName = zeile;
            bereichZeile = nummer;
        } else if (zeile.equalsIgnoreCase(bereichName)) {
            zustand = Zustand.SUMME;
        } else if (MINDEST.matcher(zeile).matches()) {
            // Die wiederholte Namenszeile fehlt: den Bereich trotzdem abschließen.
            zustand = Zustand.SUMME;
            summeZeile(zeile, nummer);
        } else if (NUR_ZAHL.matcher(zeile).matches() || statusWort(zeile)) {
            unbekannt(zeile, nummer);
        } else {
            kuerzel = zeile;
            modulZeile = nummer;
            titel = null;
            unvollstaendig = false;
            ohneNote = false;
            zahlen.clear();
            zustand = Zustand.TITEL;
        }
    }

    private void detailZeile(String zeile, int nummer) {
        if (zeile.equalsIgnoreCase("unvollständig") || zeile.equalsIgnoreCase("unvollstaendig")) {
            unvollstaendig = true;
        } else if (zeile.equalsIgnoreCase("b")) {
            ohneNote = true;
        } else if (NUR_ZAHL.matcher(zeile).matches()) {
            zahlen.add(zahl(zeile));
        } else {
            modulAbschliessen(zeile, nummer);
        }
    }

    private void modulAbschliessen(String status, int nummer) {
        if (!statusWort(status)) {
            warnungen.add(new ImportWarnung(nummer, ImportText.unbekannterStatus(status)));
        }
        BigDecimal cp = zahlen.isEmpty() ? null : zahlen.get(0);
        BigDecimal modulNote = zahlen.size() > 1 ? zahlen.get(1) : null;
        if (zahlen.size() > 2) {
            warnungen.add(new ImportWarnung(modulZeile, ImportText.zuvielZahlen(kuerzel)));
        }
        if (modulNote != null && (modulNote.compareTo(BigDecimal.ONE) < 0 || modulNote.compareTo(new BigDecimal("5")) > 0)) {
            warnungen.add(new ImportWarnung(nummer, ImportText.unleserlicheNote(modulNote.toPlainString())));
            modulNote = null;
        }
        module.add(new Modul(kuerzel, titel, unvollstaendig, cp, modulNote, ohneNote, status, modulZeile));
        zustand = Zustand.BEREICH;
    }

    private void summeZeile(String zeile, int nummer) {
        Matcher mindestTreffer = MINDEST.matcher(zeile);
        Matcher summe = SUMME.matcher(zeile);
        if (mindestTreffer.matches()) {
            mindest = zahl(mindestTreffer.group(1));
            bereichAbschliessen();
        } else if (summe.matches() && bereichStatus == null) {
            erreicht = summe.group(1) == null ? null : zahl(summe.group(1));
            bereichStatus = summe.group(2);
        } else {
            unbekannt(zeile, nummer);
        }
    }

    private void nachBereichZeile(String zeile, int nummer) {
        if (zeile.equalsIgnoreCase(studiengang)) {
            zustand = Zustand.ENDE;
            return;
        }
        zustand = Zustand.BEREICH;
        bereichName = null;
        bereichZeile(zeile, nummer);
    }

    /** Nach der Studiengang-Zeile folgt die Gesamtsumme ("63,0 Offen"); alles andere ist unbekannt. */
    private void endeZeile(String zeile, int nummer) {
        Matcher summe = SUMME.matcher(zeile);
        if (summe.matches() && statusWort(summe.group(2))) {
            gesamtCp = summe.group(1) == null ? gesamtCp : zahl(summe.group(1));
        } else {
            unbekannt(zeile, nummer);
        }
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
            warnungen.add(ImportWarnung.nichtUebernommen(modulZeile, ImportText.modulOhneAbschluss(kuerzel)));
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

    private void unbekannt(String zeile, int nummer) {
        warnungen.add(new ImportWarnung(nummer, ImportText.unbekannteZeile(zeile)));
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
