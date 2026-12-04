package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Liest Kontoauszüge als CSV, wie Banken sie exportieren (rein, ohne JavaFX und Spring). Erkannt wird die Kopfzeile an ihren Spalten
 * (Datum, Betrag bzw. Soll/Haben, Verwendungszweck, Name); Zeilen davor (Kontonummer, Zeitraum, Saldo) werden übersprungen. Trenner ; , oder Tab,
 * Anführungszeichen, deutsche und englische Zahlen, Datum TT.MM.JJJJ, TT.MM.JJ oder JJJJ-MM-TT, Zeichensatz UTF-8 oder Windows-1252.
 * Der Text der Buchungen bleibt lokal und wird nie geloggt.
 */
public final class KontoauszugLeser {

    /**
     * Eine Buchung: Betrag mit Vorzeichen (negativ = Ausgabe), Text = Name und Verwendungszweck. Runde 9: {@code ibanTeil} = erste und letzte 4
     * Zeichen der IBAN der Gegenseite ({@link Umbuchungen#teil}), nur zum Vergleich beim Import, nie gespeichert; null = keine.
     */
    public record Buchung(LocalDate datum, BigDecimal betrag, String text, String ibanTeil) {
        public Buchung(LocalDate datum, BigDecimal betrag, String text) {
            this(datum, betrag, text, Umbuchungen.teilImText(text).orElse(null));
        }

        /** Schlüssel gegen doppelten Import (Datum, Betrag, Text). */
        public String schluessel() {
            return datum + "|" + betrag.stripTrailingZeros().toPlainString() + "|" + Integer.toHexString(text.strip().toLowerCase(Locale.GERMAN).hashCode());
        }
    }

    /**
     * Runde 12 (R10-8): {@code eigenerIbanTeil} = die 8 Zeichen der IBAN des eigenen Kontos aus dem Vorspann (vor den Buchungen); null = keine.
     */
    public record Ergebnis(List<Buchung> buchungen, int uebersprungen, String eigenerIbanTeil) {
        public Ergebnis(List<Buchung> buchungen, int uebersprungen) {
            this(buchungen, uebersprungen, null);
        }
    }

    // bleibt deutsch: Spaltenköpfe und Stichwörter, mit denen Kontoauszüge gelesen und Buchungen vorsortiert werden (gespeicherte Kategorien)
    private static final List<String> DATUM =List.of("buchungstag", "buchungsdatum", "datum", "date", "wertstellung", "valuta");
    private static final List<String> BETRAG = List.of("betrag (eur)", "betrag", "umsatz", "amount", "betrag (€)");
    private static final List<String> SOLL = List.of("soll", "ausgang", "belastung");
    private static final List<String> HABEN = List.of("haben", "eingang", "gutschrift");
    private static final List<String> ZWECK = List.of("verwendungszweck", "buchungstext", "beschreibung", "vorgang", "description", "reference");
    private static final List<String> NAME = List.of("beguenstigter/zahlungspflichtiger", "begünstigter/zahlungspflichtiger", "name zahlungsbeteiligter",
            "zahlungsempfänger", "empfänger", "auftraggeber", "name", "payee", "gegenkonto name", "auftraggeber / begünstigter");
    // Runde 9: die IBAN der Gegenseite (nur verglichen, nie gespeichert)
    private static final List<String> IBAN = List.of("iban", "kontonummer/iban", "iban zahlungsbeteiligter", "iban auftraggeber/empfänger",
            "gegenkonto iban", "gegenkonto");
    private static final Pattern ZAHL = Pattern.compile("^[+-]?[0-9.,' ]+$");

    /** Wörter im Text → Kategorie, in dieser Reihenfolge (die erste passende gewinnt: „Nettolohn“ ist Job, nicht der Supermarkt). */
    public static final List<Map.Entry<String, String>> REGELN = List.of(
            // Runde 9: zuerst Sparen und Umbuchung (zählen nirgends mit), sonst landet „Sparplan … Gehalt“ bei Job
            Map.entry("sparplan", FinanzKategorien.SPAREN), Map.entry("wertpapier", FinanzKategorien.SPAREN), Map.entry("depot", FinanzKategorien.SPAREN),
            Map.entry("umbuchung", FinanzKategorien.UMBUCHUNG), Map.entry("übertrag", FinanzKategorien.UMBUCHUNG),
            Map.entry("gehalt", "Job"), Map.entry("lohn", "Job"), Map.entry("miete", "Miete"), Map.entry("wohnung", "Miete"),
            Map.entry("rewe", "Essen"), Map.entry("edeka", "Essen"), Map.entry("aldi", "Essen"), Map.entry("lidl", "Essen"),
            Map.entry("netto", "Essen"), Map.entry("penny", "Essen"), Map.entry("kaufland", "Essen"), Map.entry("mensa", "Essen"),
            Map.entry("lieferando", "Essen"), Map.entry("bahn", "Mobilität"), Map.entry("hvv", "Mobilität"), Map.entry("tankstelle", "Mobilität"),
            Map.entry("aral", "Mobilität"), Map.entry("shell", "Mobilität"), Map.entry("netflix", "Freizeit"), Map.entry("spotify", "Freizeit"),
            Map.entry("kino", "Freizeit"), Map.entry("thalia", "Lernmaterial"), Map.entry("versicherung", "Versicherung"),
            Map.entry("allianz", "Versicherung"), Map.entry("huk", "Versicherung"), Map.entry("krankenkasse", "Versicherung"),
            Map.entry("vodafone", "Handy und Internet"), Map.entry("telekom", "Handy und Internet"), Map.entry("congstar", "Handy und Internet"),
            Map.entry("o2 ", "Handy und Internet"), Map.entry("1&1", "Handy und Internet"), Map.entry("rundfunk", "Rundfunk"),
            Map.entry("dm-drogerie", "Drogerie"), Map.entry("dm drogerie", "Drogerie"), Map.entry("rossmann", "Drogerie"),
            Map.entry("apotheke", "Gesundheit"), Map.entry("amazon", "Einkaufen"), Map.entry("zalando", "Einkaufen"), Map.entry("ikea", "Einkaufen"),
            Map.entry("mcfit", "Sport"), Map.entry("fitness", "Sport"), Map.entry("urban sports", "Sport"), Map.entry("restaurant", "Essen"),
            Map.entry("baecker", "Essen"), Map.entry("bäcker", "Essen"), Map.entry("backstube", "Essen"), Map.entry("mcdonald", "Essen"),
            Map.entry("burger king", "Essen"), Map.entry("deutschlandticket", "Mobilität"), Map.entry("uber", "Mobilität"),
            Map.entry("strom", "Wohnen"), Map.entry("stadtwerke", "Wohnen"), Map.entry("vattenfall", "Wohnen"), Map.entry("e.on", "Wohnen"));

    private KontoauszugLeser() {
    }

    /** Eine Datei nach ihrer Endung: PDF über {@link KontoauszugPdf}, sonst CSV. */
    public static Ergebnis lesen(String dateiname, byte[] inhalt) {
        return dateiname.toLowerCase(Locale.ROOT).endsWith(".pdf") ? KontoauszugPdf.lesen(inhalt) : lesen(inhalt);
    }

    /** Mehrere Ergebnisse zu einem (mehrere Auszüge auf einmal). */
    public static Ergebnis zusammen(List<Ergebnis> teile) {
        List<Buchung> alle = new ArrayList<>();
        int uebersprungen = 0;
        java.util.Set<String> eigene = new java.util.HashSet<>();
        for (Ergebnis e : teile) {
            alle.addAll(e.buchungen());
            uebersprungen += e.uebersprungen();
            if (e.eigenerIbanTeil() != null) {
                eigene.add(e.eigenerIbanTeil());
            }
        }
        // nur eindeutig: Auszüge verschiedener Konten auf einmal geben keinen Teil
        return new Ergebnis(alle, uebersprungen, eigene.size() == 1 ? eigene.iterator().next() : null);
    }

    public static Ergebnis lesen(byte[] datei) {
        return lesen(NotizDatei.text(datei));
    }

    public static Ergebnis lesen(String text) {
        List<String> zeilen = text == null ? List.of() : List.of(text.split("\\R"));
        for (int i = 0; i < zeilen.size(); i++) {
            String zeile = zeilen.get(i);
            char trenner = trenner(zeile);
            List<String> kopf = felder(zeile, trenner).stream().map(f -> f.strip().toLowerCase(Locale.GERMAN)).toList();
            int datum = spalte(kopf, DATUM);
            int betrag = spalte(kopf, BETRAG);
            int soll = spalte(kopf, SOLL);
            int haben = spalte(kopf, HABEN);
            if (datum < 0 || betrag < 0 && (soll < 0 || haben < 0)) {
                continue; // keine Kopfzeile: Vorspann der Bank
            }
            Ergebnis e = daten(zeilen.subList(i + 1, zeilen.size()), trenner, datum, betrag, soll, haben, spalte(kopf, ZWECK), spalte(kopf, NAME),
                    spalte(kopf, IBAN));
            return new Ergebnis(e.buchungen(), e.uebersprungen(), Umbuchungen.teilImText(String.join(" ", zeilen.subList(0, i))).orElse(null));
        }
        return new Ergebnis(List.of(), 0);
    }

    private static Ergebnis daten(List<String> zeilen, char trenner, int datum, int betrag, int soll, int haben, int zweck, int name, int iban) {
        List<Buchung> liste = new ArrayList<>();
        int uebersprungen = 0;
        for (String zeile : zeilen) {
            if (zeile.isBlank()) {
                continue;
            }
            List<String> f = felder(zeile, trenner);
            try {
                LocalDate d = datum(feld(f, datum));
                BigDecimal b;
                if (betrag >= 0) {
                    b = zahl(feld(f, betrag));
                } else {
                    BigDecimal s = feld(f, soll).isBlank() ? BigDecimal.ZERO : zahl(feld(f, soll)).abs();
                    BigDecimal h = feld(f, haben).isBlank() ? BigDecimal.ZERO : zahl(feld(f, haben)).abs();
                    b = h.subtract(s);
                }
                if (d == null || b == null || b.signum() == 0) {
                    uebersprungen++;
                    continue;
                }
                String t = (feld(f, name) + " " + feld(f, zweck)).replaceAll("\\s+", " ").strip();
                String teil = Umbuchungen.teil(feld(f, iban)).orElse(Umbuchungen.teilImText(t).orElse(null));
                liste.add(new Buchung(d, b, t.isEmpty() ? "Buchung" : t, teil));
            } catch (RuntimeException unlesbar) {
                uebersprungen++;
            }
        }
        return new Ergebnis(liste, uebersprungen);
    }

    /** Die Kategorie nach den Regeln (Teilwort im Text, ohne Groß/Klein); ohne passende Regel „Sonstiges“. */
    public static String rubrik(String text) {
        String t = text == null ? "" : text.toLowerCase(Locale.GERMAN);
        return REGELN.stream().filter(e -> t.contains(e.getKey())).map(Map.Entry::getValue).findFirst().orElse("Sonstiges");
    }

    static char trenner(String zeile) {
        int semi = zeile.length() - zeile.replace(";", "").length();
        int tab = zeile.length() - zeile.replace("\t", "").length();
        int komma = zeile.length() - zeile.replace(",", "").length();
        return semi >= tab && semi >= komma && semi > 0 ? ';' : tab >= komma && tab > 0 ? '\t' : ',';
    }

    /** Teilt eine Zeile am Trenner; Anführungszeichen schützen Trenner im Feld, "" steht für ein Anführungszeichen. */
    static List<String> felder(String zeile, char trenner) {
        List<String> f = new ArrayList<>();
        StringBuilder jetzt = new StringBuilder();
        boolean inAnf = false;
        for (int i = 0; i < zeile.length(); i++) {
            char c = zeile.charAt(i);
            if (c == '"') {
                if (inAnf && i + 1 < zeile.length() && zeile.charAt(i + 1) == '"') {
                    jetzt.append('"');
                    i++;
                } else {
                    inAnf = !inAnf;
                }
            } else if (c == trenner && !inAnf) {
                f.add(jetzt.toString());
                jetzt.setLength(0);
            } else {
                jetzt.append(c);
            }
        }
        f.add(jetzt.toString());
        return f;
    }

    private static int spalte(List<String> kopf, List<String> namen) {
        for (String n : namen) {
            int i = kopf.indexOf(n);
            if (i >= 0) {
                return i;
            }
        }
        for (String n : namen) {
            for (int i = 0; i < kopf.size(); i++) {
                if (kopf.get(i).startsWith(n)) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static String feld(List<String> f, int i) {
        return i < 0 || i >= f.size() ? "" : f.get(i).strip();
    }

    static LocalDate datum(String t) {
        String s = t.strip();
        for (String muster : List.of("dd.MM.yyyy", "d.M.yyyy", "dd.MM.yy", "yyyy-MM-dd", "dd/MM/yyyy")) {
            try {
                return LocalDate.parse(s, DateTimeFormatter.ofPattern(muster));
            } catch (RuntimeException passtNicht) {
                // nächstes Muster
            }
        }
        return null;
    }

    /** „-1.234,56“, „1234.56“, „-12,5 €“ → Zahl; null, wenn es keine ist. */
    static BigDecimal zahl(String t) {
        String s = t.replace("€", "").replace("EUR", "").replace(" ", "").replace(" ", "").replace("'", "").strip();
        if (s.isEmpty() || !ZAHL.matcher(s).matches()) {
            return null;
        }
        int komma = s.lastIndexOf(',');
        int punkt = s.lastIndexOf('.');
        if (komma > punkt) {
            s = s.replace(".", "").replace(',', '.'); // deutsch: 1.234,56
        } else {
            s = s.replace(",", ""); // englisch: 1,234.56
        }
        return new BigDecimal(s);
    }

    /** Der übliche Text, wenn nichts erkannt wurde. */
    public static Optional<String> fehler(Ergebnis e) {
        return e.buchungen().isEmpty() ? Optional.of(Sprache.t("In der Datei stehen keine Buchungen mit Datum und Betrag. Nimm den Kontoauszug als PDF oder CSV.",
                "The file contains no entries with a date and an amount. Use the account statement as PDF or CSV."))
                : Optional.empty();
    }
}
