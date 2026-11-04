package de.studienplaner.service;

import de.studienplaner.model.Pruefungsform;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Liest den eingefügten Text aus STiNE "Meine Prüfungen" (ganze Seite oder nur die Tabelle). Eine Prüfung steht auf mehreren Zeilen:
 * <pre>
 * Nummer &lt;TAB&gt;
 * Name
 * (Kürzel Titel, kürzel Titel)          &lt;- optional
 * Art &lt;TAB&gt; Datum Uhrzeit &lt;TAB&gt;          &lt;- der Anker; statt des Datums steht "k.Terminbuchung"
 * </pre>
 * Anker ist die Zeile mit Art, Tabulator und Datum (oder "k.Terminbuchung"); von dort wird rückwärts gelesen. Alles andere (Menü,
 * Abmelden, Termin wechseln, Ausgewählt, Impressum, "Prüfungen von ...") wird still ignoriert und nie gelesen, gespeichert oder
 * ausgegeben. Reine Logik ohne JavaFX und Spring.
 */
public final class KlausurTerminParser {

    /**
     * Eine gelesene Prüfung; {@code datum == null} heißt "k.Terminbuchung" (Termin selbst beantragen).
     *
     * @param kuerzel das Kürzel aus der Klammerzeile, ohne Klammerzeile die Nummer
     */
    public record Pruefung(String nummer, String name, String kuerzel, Pruefungsform art, LocalDate datum, LocalTime uhrzeit, String ort) {
    }

    /**
     * @param beschriftung das Semester direkt nach "Semester:" ("WiSe 26/27" oder "SoSe 27"), null = keine Beschriftung oder mehrere Semester dahinter
     * @param daten        das Semester, in das die Prüfdaten fallen (Winter 01.10.-31.03., Sommer 01.04.-30.09.), null = keine Daten
     */
    public record Ergebnis(String beschriftung, String daten, List<Pruefung> zeilen) {
        /** Das Semester des Textes: die Beschriftung, sonst das der Prüfdaten, null = keins. */
        public String semester() {
            return beschriftung != null ? beschriftung : daten;
        }

        /** Beschriftung und Prüfdaten nennen verschiedene Semester (es gilt die Beschriftung). */
        public boolean widerspruch() {
            return beschriftung != null && daten != null && !beschriftung.equals(daten);
        }
    }

    private static final String MONATE = "Januar|Februar|M(?:ä|ae)rz|April|Mai|Juni|Juli|August|September|Oktober|November|Dezember|"
            + "Jan|Feb|M(?:ä|ae)r|Mrz|Apr|Jun|Jul|Aug|Sept|Sep|Okt|Nov|Dez";
    private static final Pattern DATUM_ZAHL = Pattern.compile("(\\d{1,2})\\.\\s?(\\d{1,2})\\.\\s?(\\d{4})");
    private static final Pattern DATUM_WORT = Pattern.compile("(\\d{1,2})\\.?\\s*(" + MONATE + ")\\.?\\s*(\\d{4})", Pattern.CASE_INSENSITIVE);
    private static final Pattern KEIN_TERMIN = Pattern.compile("k\\.\\s?Terminbuchung", Pattern.CASE_INSENSITIVE);
    private static final Pattern UHRZEIT = Pattern.compile("(\\d{1,2}):(\\d{2})");
    // WiSe, WS, W.S., Wintersemester / SoSe, SS, S.S., Sommersemester; jeweils mit oder ohne Punkt, Groß-/Kleinschreibung egal
    private static final String WORT = "(?<![\\p{L}\\d])(?:W\\.?\\s?S\\.?|WiSe\\.?|Wintersemester|S\\.?\\s?S\\.?|SoSe\\.?|Sommersemester)";
    private static final Pattern SEMESTER = Pattern.compile("(" + WORT + ")\\s*(\\d{2,4})(?:\\s*/\\s*(\\d{2,4}))?", Pattern.CASE_INSENSITIVE);
    private static final Pattern ZUSATZ = Pattern.compile("\\s*-\\s*Z\\d+$");

    private KlausurTerminParser() {
    }

    public static Ergebnis lesen(String text) {
        List<Pruefung> ergebnis = new ArrayList<>();
        if (text == null) {
            return new Ergebnis(null, null, ergebnis);
        }
        List<String> zeilen = new ArrayList<>();
        for (String roh : text.split("\\R", -1)) {
            String zeile = roh.replace(' ', ' ').stripTrailing();
            zeilen.add(zeile.toLowerCase().contains("prüfungen von") ? "" : zeile.stripLeading()); // der Name im Kopf wird nie gelesen
        }
        for (int a = 0; a < zeilen.size(); a++) {
            List<String> zellen = zellen(zeilen.get(a));
            if (!istAnker(zellen)) {
                continue;
            }
            Pruefung p = rueckwaerts(zeilen, a, zellen);
            if (p != null) {
                ergebnis.add(p);
            }
        }
        return new Ergebnis(beschriftungLesen(zeilen), datenSemester(ergebnis), ergebnis);
    }

    private static List<String> zellen(String zeile) {
        List<String> liste = new ArrayList<>();
        for (String z : zeile.split("\t")) {
            if (!z.isBlank()) {
                liste.add(z.strip());
            }
        }
        return liste;
    }

    private static boolean istAnker(List<String> zellen) {
        return zellen.size() >= 2 && (KEIN_TERMIN.matcher(zellen.get(1)).find() || datumSuchen(zellen.get(1)) != null);
    }

    private static Pruefung rueckwaerts(List<String> zeilen, int anker, List<String> zellen) {
        int j = vorher(zeilen, anker - 1);
        String klammer = null;
        if (j >= 0 && zeilen.get(j).startsWith("(")) {
            klammer = zeilen.get(j);
            j = vorher(zeilen, j - 1);
        }
        if (j < 0 || istAnker(zellen(zeilen.get(j)))) {
            return null;
        }
        String name = ZUSATZ.matcher(zeilen.get(j).strip()).replaceFirst("");
        int k = vorher(zeilen, j - 1);
        if (k < 0) {
            return null;
        }
        List<String> nummernZellen = zellen(zeilen.get(k));
        if (nummernZellen.isEmpty() || istAnker(nummernZellen)) {
            return null;
        }
        String nummer = nummernZellen.get(0);
        String kuerzel = klammer == null ? nummer : ersterTeil(klammer);
        LocalDate datum = null;
        LocalTime uhrzeit = null;
        if (!KEIN_TERMIN.matcher(zellen.get(1)).find()) {
            Matcher d = datumSuchen(zellen.get(1));
            datum = datumAus(d);
            if (datum == null) {
                return null;
            }
            Matcher u = UHRZEIT.matcher(zellen.get(1).substring(d.end()));
            if (u.find()) {
                uhrzeit = uhrzeitAus(u);
            }
        }
        if (name.isBlank()) {
            return null;
        }
        return new Pruefung(nummer, name, kuerzel, artLesen(zellen.get(0)), datum, uhrzeit, null);
    }

    /** Das Kürzel: das erste Wort in der Klammer "(KÜRZEL Titel, kürzel Titel (Zusatz))". */
    private static String ersterTeil(String klammer) {
        int von = klammer.indexOf('(') + 1;
        String innen = klammer.substring(von).strip();
        int ende = 0;
        while (ende < innen.length() && !Character.isWhitespace(innen.charAt(ende)) && innen.charAt(ende) != ',' && innen.charAt(ende) != ')') {
            ende++;
        }
        return innen.substring(0, ende);
    }

    private static int vorher(List<String> zeilen, int von) {
        for (int i = von; i >= 0; i--) {
            if (!zeilen.get(i).isBlank()) {
                return i;
            }
        }
        return -1;
    }

    private static Matcher datumSuchen(String text) {
        Matcher zahl = DATUM_ZAHL.matcher(text);
        if (zahl.find()) {
            return zahl;
        }
        Matcher wort = DATUM_WORT.matcher(text);
        return wort.find() && datumAus(wort) != null ? wort : null;
    }

    private static LocalDate datumAus(Matcher m) {
        try {
            int tag = Integer.parseInt(m.group(1));
            int jahr = Integer.parseInt(m.group(3));
            String monat = m.group(2);
            int nr = monat.chars().allMatch(Character::isDigit) ? Integer.parseInt(monat) : monatNr(monat);
            return LocalDate.of(jahr, nr, tag);
        } catch (RuntimeException ungueltig) {
            return null;
        }
    }

    private static int monatNr(String name) {
        String n = name.toLowerCase().replace("ä", "ae");
        String[] monate = {"jan", "feb", "mae", "apr", "mai", "jun", "jul", "aug", "sep", "okt", "nov", "dez"};
        for (int i = 0; i < monate.length; i++) {
            if (n.startsWith(monate[i]) || i == 2 && n.startsWith("mrz")) {
                return i + 1;
            }
        }
        throw new IllegalArgumentException("Monat");
    }

    private static LocalTime uhrzeitAus(Matcher m) {
        try {
            return LocalTime.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)));
        } catch (RuntimeException ungueltig) {
            return null;
        }
    }

    private static Pruefungsform artLesen(String text) {
        String t = text.toLowerCase();
        if (t.contains("referat")) {
            return t.contains("mündlich") ? Pruefungsform.REFERAT_MUENDLICH : Pruefungsform.REFERAT_AUSARBEITUNG;
        }
        if (t.contains("mündlich")) {
            return Pruefungsform.MUENDLICH;
        }
        if (t.contains("abschlussbericht")) {
            return Pruefungsform.ABSCHLUSSBERICHT;
        }
        if (t.contains("praktikum")) {
            return Pruefungsform.PRAKTIKUMSABSCHLUSS;
        }
        if (t.contains("hausarbeit") || t.contains("ausarbeitung")) {
            return Pruefungsform.AUSARBEITUNG;
        }
        return t.contains("klausur") ? Pruefungsform.KLAUSUR : Pruefungsform.SONSTIGE; // unbekannte Arten ("Online tests") sind "Sonstige"
    }

    private static final Pattern BESCHRIFTUNG = Pattern.compile("^Semester\s*:(.*)$", Pattern.CASE_INSENSITIVE);

    /**
     * Maßgeblich ist das Semester direkt nach der Beschriftung "Semester:" (in derselben Zeile oder allein in der nächsten nicht leeren Zeile).
     * Alle anderen Semesterzeilen (Menü, Vorlesungsverzeichnis, Listen mit mehreren Semestern) werden nie gelesen. Bei mehreren Beschriftungen
     * zählt die, die der ersten Prüfungszeile am nächsten liegt (bei gleichem Abstand die davor).
     */
    private static String beschriftungLesen(List<String> zeilen) {
        int erste = 0;
        while (erste < zeilen.size() && !istAnker(zellen(zeilen.get(erste)))) {
            erste++;
        }
        String bestes = null;
        int abstand = Integer.MAX_VALUE;
        for (int i = 0; i < zeilen.size(); i++) {
            Matcher label = BESCHRIFTUNG.matcher(zeilen.get(i).strip());
            if (!label.matches()) {
                continue;
            }
            String wert = einzigesSemester(label.group(1).strip().isEmpty() ? naechsteZeile(zeilen, i) : label.group(1));
            int d = erste >= zeilen.size() ? i : Math.abs(erste - i) * 2 + (i > erste ? 1 : 0);
            if (wert != null && d < abstand) {
                abstand = d;
                bestes = wert;
            }
        }
        return bestes;
    }

    private static String naechsteZeile(List<String> zeilen, int von) {
        for (int i = von + 1; i < zeilen.size(); i++) {
            if (!zeilen.get(i).isBlank()) {
                return zeilen.get(i);
            }
        }
        return "";
    }

    /** Das Semester, wenn der Text genau eines nennt (ein Wert, keine Liste); sonst null. */
    private static String einzigesSemester(String text) {
        Matcher m = SEMESTER.matcher(text);
        if (!m.find()) {
            return null;
        }
        String erstes = semesterAus(m.group());
        return m.find() ? null : erstes;
    }

    /** Das Semester, in das die meisten Prüfdaten fallen (bei Gleichstand das früheste). */
    private static String datenSemester(List<Pruefung> zeilen) {
        java.util.Map<String, Integer> anzahl = new java.util.LinkedHashMap<>();
        zeilen.stream().map(Pruefung::datum).filter(java.util.Objects::nonNull).sorted().forEach(d -> {
            boolean winter = d.getMonthValue() >= 10 || d.getMonthValue() <= 3;
            int jahr = d.getMonthValue() <= 3 ? d.getYear() - 1 : d.getYear();
            anzahl.merge(halbjahrText(jahr, winter), 1, Integer::sum);
        });
        return anzahl.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).map(java.util.Map.Entry::getKey).orElse(null);
    }

    private static String semesterAus(String text) {
        Matcher m = SEMESTER.matcher(text);
        m.find();
        return halbjahrText(Integer.parseInt(m.group(2)), m.group(1).toLowerCase().startsWith("w"));
    }

    /** "WiSe 26/27" bzw. "SoSe 27" für das Jahr (beim Winter das Startjahr, vier- oder zweistellig). */
    public static String halbjahrText(int jahr, boolean winter) {
        int j = jahr % 100;
        return winter ? String.format("WiSe %02d/%02d", j, (j + 1) % 100) : String.format("SoSe %02d", j);
    }
}
