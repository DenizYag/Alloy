package de.studienplaner.service;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Läufe aus Dateien (rein, ohne JavaFX und Spring): GPX und TCX (Uhren, Strava „Original exportieren“) und der Strava-Datenexport
 * (activities.csv, nur Läufe). Aus den Punkten werden Strecke (Haversine), Dauer und die Linie der Strecke (höchstens {@value #MAX_PUNKTE}
 * Punkte, ohne Karte). Orte bleiben lokal und werden nie geloggt.
 */
public final class LaufImport {

    public static final int MAX_PUNKTE = 300;
    private static final double ERDRADIUS_KM = 6371.0;

    /** Ein gelesener Lauf; {@code punkte} = Breite/Länge (leer, wenn die Datei keine hat). */
    public record Gelesen(LocalDate datum, double km, int sekunden, List<double[]> punkte) { }

    private LaufImport() {
    }

    /** GPX oder TCX: ein Lauf je Datei; leer, wenn die Datei keine Spur mit Zeit hat. */
    public static Optional<Gelesen> spur(InputStream xml, ZoneId zone) {
        List<double[]> punkte = new ArrayList<>();
        Instant erste = null;
        Instant letzte = null;
        Double tcxMeter = null;
        try {
            XMLInputFactory f = XMLInputFactory.newFactory();
            f.setProperty(XMLInputFactory.SUPPORT_DTD, false);
            f.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
            XMLStreamReader r = f.createXMLStreamReader(xml);
            Double breite = null;
            Double laenge = null;
            String element = "";
            int tiefeLap = 0;
            while (r.hasNext()) {
                int e = r.next();
                if (e == XMLStreamConstants.START_ELEMENT) {
                    element = r.getLocalName();
                    if ("trkpt".equals(element)) {
                        breite = zahl(r.getAttributeValue(null, "lat"));
                        laenge = zahl(r.getAttributeValue(null, "lon"));
                        if (breite != null && laenge != null) {
                            punkte.add(new double[] {breite, laenge});
                        }
                    } else if ("Lap".equals(element)) {
                        tiefeLap++;
                    }
                } else if (e == XMLStreamConstants.CHARACTERS && !r.isWhiteSpace()) {
                    String t = r.getText().strip();
                    switch (element) {
                        case "time", "Time" -> {
                            Instant i = zeit(t);
                            if (i != null) {
                                erste = erste == null ? i : erste;
                                letzte = i;
                            }
                        }
                        case "LatitudeDegrees" -> breite = zahl(t);
                        case "LongitudeDegrees" -> {
                            laenge = zahl(t);
                            if (breite != null && laenge != null) {
                                punkte.add(new double[] {breite, laenge});
                            }
                        }
                        case "DistanceMeters" -> {
                            Double m = zahl(t);
                            if (m != null && tiefeLap > 0) {
                                tcxMeter = m; // der letzte Wert ist die Gesamtstrecke
                            }
                        }
                        default -> { }
                    }
                } else if (e == XMLStreamConstants.END_ELEMENT) {
                    element = "";
                }
            }
        } catch (XMLStreamException kaputt) {
            throw new IllegalArgumentException("Die Datei ist keine GPX- oder TCX-Datei.");
        }
        if (erste == null || letzte == null || !letzte.isAfter(erste)) {
            return Optional.empty();
        }
        double km = tcxMeter != null ? tcxMeter / 1000.0 : strecke(punkte);
        if (km <= 0) {
            return Optional.empty();
        }
        return Optional.of(new Gelesen(erste.atZone(zone).toLocalDate(), LebenRechnung.runden(km, 2), (int) (letzte.getEpochSecond() - erste.getEpochSecond()),
                ausduennen(punkte)));
    }

    /** Wie {@link #stravaCsv(String, java.util.function.Function, java.time.ZoneId)} mit dem Datum so, wie es in der Datei steht (UTC). */
    public static List<Gelesen> stravaCsv(String csv, java.util.function.Function<String, Optional<Gelesen>> datei) {
        return stravaCsv(csv, datei, java.time.ZoneOffset.UTC);
    }

    /**
     * Der Strava-Datenexport: activities.csv mit „Activity Date“, „Activity Type“, „Elapsed Time“ (Sekunden), „Distance“ (km) und „Filename“.
     * Nur Läufe (Run, Lauf, Trail Run); die Strecke liefert {@code datei} für den Dateinamen (GPX), sonst bleibt sie leer.
     * Runde 8 (robust, kein Lauf geht verloren): Strava schreibt das Datum in UTC, es zählt der Tag in {@code zone}; mit lesbarer Spur
     * gelten ihr Tag und, wo die CSV nichts hat, ihre Strecke und Zeit. Zahlen mit Komma oder Tausenderpunkt, Monatsnamen mit oder ohne
     * Punkt, schmale Leerzeichen vor AM/PM. Eine unmögliche Bewegungszeit (schneller als 2:00 min/km) weicht der Gesamtzeit.
     */
    public static List<Gelesen> stravaCsv(String csv, java.util.function.Function<String, Optional<Gelesen>> datei, java.time.ZoneId zone) {
        List<Gelesen> laeufe = new ArrayList<>();
        List<String> zeilen = csvZeilen(csv.startsWith("﻿") ? csv.substring(1) : csv);
        if (zeilen.size() < 2) {
            return laeufe;
        }
        List<String> kopf = KontoauszugLeser.felder(zeilen.get(0), ',').stream().map(s -> s.strip().toLowerCase(Locale.ROOT)).toList();
        // englischer oder deutscher Export; Zeit und Distanz stehen später noch einmal (Sekunden/Meter), es zählt die erste Spalte
        int datum = spalte(kopf, "activity date", "aktivitätsdatum");
        int typ = spalte(kopf, "activity type", "aktivitätsart");
        int zeit = spalte(kopf, "elapsed time", "verstrichene zeit");
        // die Bewegungszeit (ohne Pausen an der Ampel) gibt das ehrliche Tempo; ohne sie die Gesamtzeit
        int bewegt = spalte(kopf, "moving time", "bewegungszeit");
        int weg = spalte(kopf, "distance", "distanz", "entfernung");
        int name = spalte(kopf, "filename", "dateiname");
        if (datum < 0 || typ < 0 || zeit < 0 || weg < 0) {
            throw new IllegalArgumentException("Das ist keine activities.csv aus dem Strava-Export.");
        }
        for (int i = 1; i < zeilen.size(); i++) {
            List<String> f = KontoauszugLeser.felder(zeilen.get(i), ',');
            try {
                if (!LAUF_ARTEN.contains(feld(f, typ).toLowerCase(Locale.ROOT))) {
                    continue;
                }
                Optional<Gelesen> spur = Optional.empty();
                if (!feld(f, name).isEmpty()) {
                    try {
                        spur = datei.apply(feld(f, name));
                    } catch (RuntimeException spurKaputt) {
                        // eine unlesbare Spur kostet nur die Karte, nie den Lauf
                    }
                }
                java.time.LocalDateTime utc = stravaZeit(feld(f, datum));
                LocalDate tag = spur.map(Gelesen::datum)
                        .orElse(utc == null ? null : utc.atZone(java.time.ZoneOffset.UTC).withZoneSameInstant(zone).toLocalDate());
                double km = zahlOderNull(feld(f, weg));
                if (km <= 0) {
                    km = spur.map(Gelesen::km).orElse(0.0);
                }
                int sekunden = (int) Math.round(zahlOderNull(feld(f, zeit)));
                if (sekunden <= 0) {
                    sekunden = spur.map(Gelesen::sekunden).orElse(0);
                }
                int ohnePausen = (int) Math.round(zahlOderNull(feld(f, bewegt)));
                if (ohnePausen > 0 && km > 0 && LaufRechnung.fehler(km, ohnePausen).isEmpty()) {
                    sekunden = ohnePausen;
                }
                if (tag != null && km > 0 && sekunden > 0) {
                    laeufe.add(new Gelesen(tag, LebenRechnung.runden(km, 2), sekunden, spur.map(Gelesen::punkte).orElse(List.of())));
                }
            } catch (RuntimeException unlesbar) {
                // eine kaputte Zeile hält den Rest nicht auf
            }
        }
        return laeufe;
    }

    private static String feld(List<String> f, int i) {
        return i >= 0 && i < f.size() ? f.get(i).strip() : "";
    }

    /** „5.02“, „1,234.5“ (englisch), „5,02“, „1.834,0“ (deutsch); leer oder unlesbar = 0. */
    static double zahlOderNull(String w) {
        String t = w.replace(" ", "").replace(" ", "");
        if (t.isEmpty()) {
            return 0;
        }
        if (t.contains(",") && t.contains(".")) {
            t = t.lastIndexOf(',') > t.lastIndexOf('.') ? t.replace(".", "").replace(',', '.') : t.replace(",", "");
        } else {
            t = t.replace(',', '.');
        }
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException keineZahl) {
            return 0;
        }
    }

    private static final List<String> LAUF_ARTEN = List.of("run", "trail run", "virtual run", "lauf", "trailrun", "trail-lauf", "virtueller lauf");

    private static int spalte(List<String> kopf, String... namen) {
        for (String n : namen) {
            if (kopf.contains(n)) {
                return kopf.indexOf(n);
            }
        }
        return -1;
    }

    /** Zeilen einer CSV-Datei; ein Zeilenumbruch in Anführungszeichen (Beschreibung, Notiz) beendet die Zeile nicht. */
    public static List<String> csvZeilen(String text) {
        List<String> zeilen = new ArrayList<>();
        StringBuilder zeile = new StringBuilder();
        boolean inAnf = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                inAnf = !inAnf;
            }
            if ((c == '\n' || c == '\r') && !inAnf) {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                if (!zeile.toString().isBlank()) {
                    zeilen.add(zeile.toString());
                }
                zeile.setLength(0);
            } else {
                zeile.append(c == '\n' || c == '\r' ? ' ' : c);
            }
        }
        if (!zeile.toString().isBlank()) {
            zeilen.add(zeile.toString());
        }
        return zeilen;
    }

    /** Strecke in km über alle Punkte (Haversine). */
    public static double strecke(List<double[]> punkte) {
        double km = 0;
        for (int i = 1; i < punkte.size(); i++) {
            double[] a = punkte.get(i - 1);
            double[] b = punkte.get(i);
            double dLat = Math.toRadians(b[0] - a[0]);
            double dLon = Math.toRadians(b[1] - a[1]);
            double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                    + Math.cos(Math.toRadians(a[0])) * Math.cos(Math.toRadians(b[0])) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
            km += 2 * ERDRADIUS_KM * Math.asin(Math.min(1, Math.sqrt(h)));
        }
        return km;
    }

    /** Höchstens {@value #MAX_PUNKTE} Punkte, gleichmäßig verteilt (der letzte bleibt). */
    public static List<double[]> ausduennen(List<double[]> punkte) {
        if (punkte.size() <= MAX_PUNKTE) {
            return List.copyOf(punkte);
        }
        List<double[]> weniger = new ArrayList<>();
        double schritt = (punkte.size() - 1) / (double) (MAX_PUNKTE - 1);
        for (int i = 0; i < MAX_PUNKTE; i++) {
            weniger.add(punkte.get((int) Math.round(i * schritt)));
        }
        return weniger;
    }

    /** Die Linie als Text für die Datenbank („53.55,9.99;53.56,9.98“) und zurück. */
    public static String alsText(List<double[]> punkte) {
        StringBuilder b = new StringBuilder();
        for (double[] p : punkte) {
            if (!b.isEmpty()) {
                b.append(';');
            }
            b.append(String.format(Locale.ROOT, "%.5f,%.5f", p[0], p[1]));
        }
        return b.toString();
    }

    public static List<double[]> ausText(String text) {
        List<double[]> punkte = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return punkte;
        }
        for (String teil : text.split(";")) {
            String[] z = teil.split(",");
            try {
                punkte.add(new double[] {Double.parseDouble(z[0]), Double.parseDouble(z[1])});
            } catch (RuntimeException kaputt) {
                // ein kaputter Punkt fällt weg
            }
        }
        return punkte;
    }

    private static Double zahl(String t) {
        try {
            return t == null ? null : Double.valueOf(t.strip());
        } catch (NumberFormatException keineZahl) {
            return null;
        }
    }

    private static Instant zeit(String t) {
        try {
            return Instant.parse(t);
        } catch (RuntimeException keineZeit) {
            try {
                return java.time.OffsetDateTime.parse(t).toInstant();
            } catch (RuntimeException auchNicht) {
                return null;
            }
        }
    }

    private static final java.util.regex.Pattern ENGLISCH = java.util.regex.Pattern.compile(
            "([A-Za-z]+)\\.? (\\d{1,2}), (\\d{4}),? (\\d{1,2}):(\\d{2})(?::(\\d{2}))? ?([AaPp][Mm])?");
    private static final java.util.regex.Pattern DEUTSCH_NAME = java.util.regex.Pattern.compile(
            "(\\d{1,2})\\.? ?([A-Za-zÄäÖöÜü]+)\\.? (\\d{4}),? (\\d{1,2}):(\\d{2})(?::(\\d{2}))?");
    private static final java.util.regex.Pattern ZAHLEN = java.util.regex.Pattern.compile(
            "(\\d{1,4})[./-](\\d{1,2})[./-](\\d{1,4}),?[ T](\\d{1,2}):(\\d{2})(?::(\\d{2}))?");

    /** Tag von „Nov 13, 2026, 6:30:00 PM“ oder „13.11.2026, 18:30:00“ (wie in der Datei, ohne Umrechnung); null = unlesbar. */
    static LocalDate stravaDatum(String t) {
        java.time.LocalDateTime z = stravaZeit(t);
        return z == null ? null : z.toLocalDate();
    }

    /**
     * Zeitpunkt aus „Nov 13, 2026, 6:30:00 PM“, „13. Nov. 2026, 18:30:00“, „13.11.2026, 18:30:00“ oder „2026-11-13 18:30:00“; Monatsnamen
     * deutsch oder englisch, mit oder ohne Punkt (auch „Sept.“), schmale Leerzeichen erlaubt. null = unlesbar.
     */
    static java.time.LocalDateTime stravaZeit(String roh) {
        String t = roh.replace(' ', ' ').replace(' ', ' ').strip().replaceAll(" +", " ");
        try {
            java.util.regex.Matcher m = ENGLISCH.matcher(t);
            if (m.matches() && monat(m.group(1)) > 0) {
                int stunde = Integer.parseInt(m.group(4));
                if (m.group(7) != null) {
                    stunde = stunde % 12 + (m.group(7).equalsIgnoreCase("pm") ? 12 : 0);
                }
                return java.time.LocalDateTime.of(Integer.parseInt(m.group(3)), monat(m.group(1)), Integer.parseInt(m.group(2)), stunde,
                        Integer.parseInt(m.group(5)), m.group(6) == null ? 0 : Integer.parseInt(m.group(6)));
            }
            m = DEUTSCH_NAME.matcher(t);
            if (m.matches() && monat(m.group(2)) > 0) {
                return java.time.LocalDateTime.of(Integer.parseInt(m.group(3)), monat(m.group(2)), Integer.parseInt(m.group(1)),
                        Integer.parseInt(m.group(4)), Integer.parseInt(m.group(5)), m.group(6) == null ? 0 : Integer.parseInt(m.group(6)));
            }
            m = ZAHLEN.matcher(t);
            if (m.matches()) {
                int a = Integer.parseInt(m.group(1));
                int c = Integer.parseInt(m.group(3));
                return java.time.LocalDateTime.of(a > 31 ? a : c, Integer.parseInt(m.group(2)), a > 31 ? c : a, Integer.parseInt(m.group(4)),
                        Integer.parseInt(m.group(5)), m.group(6) == null ? 0 : Integer.parseInt(m.group(6)));
            }
        } catch (java.time.DateTimeException unmoeglich) {
            return null;
        }
        return null;
    }

    /** 1 bis 12 aus „Nov“, „Nov.“, „November“, „März“, „Mar“, „Mai“, „May“, „Okt“, „Oct“, „Dez“, „Dec“; 0 = kein Monat. */
    private static int monat(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.length() < 3 ? 0 : switch (n.substring(0, 3)) {
            case "jan" -> 1;
            case "feb" -> 2;
            case "mär", "mar", "mrz" -> 3;
            case "apr" -> 4;
            case "mai", "may" -> 5;
            case "jun" -> 6;
            case "jul" -> 7;
            case "aug" -> 8;
            case "sep" -> 9;
            case "okt", "oct" -> 10;
            case "nov" -> 11;
            case "dez", "dec" -> 12;
            default -> 0;
        };
    }

}
