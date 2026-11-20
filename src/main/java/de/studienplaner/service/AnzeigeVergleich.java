package de.studienplaner.service;

import java.util.Comparator;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sortierreihenfolge für Tabellenspalten, deren Zellen fertige Texte sind (Runde 7: „Datum“ sortierte „10.10.“ vor „30.09.“). Erkennt ein
 * Datum (TT.MM.JJJJ), eine Uhrzeit oder Dauer (1:05:00, 25:30) und eine Zahl im deutschen Format mit Vorzeichen (−1.234,50 €, 5,02 km,
 * ▼ 1,0 kg). Was nichts davon ist, sortiert als Text ohne Groß/klein. Leere Zellen und „–“ kommen ans Ende.
 */
public final class AnzeigeVergleich {

    private AnzeigeVergleich() {
    }

    private static final Pattern DATUM = Pattern.compile("(\\d{1,2})\\.(\\d{1,2})\\.(\\d{4})");
    private static final Pattern ZEIT = Pattern.compile("^[^\\d−-]*?(\\d+):(\\d{2})(?::(\\d{2}))?");
    private static final Pattern ZAHL = Pattern.compile("^[^\\d−+-]*([−+-])?\\s*(\\d{1,3}(?:\\.\\d{3})+|\\d+)(?:,(\\d+))?");

    public static final Comparator<String> TEXTE = AnzeigeVergleich::vergleichen;

    public static int vergleichen(String a, String b) {
        boolean leerA = leer(a);
        boolean leerB = leer(b);
        if (leerA || leerB) {
            return Boolean.compare(leerA, leerB);
        }
        Double x = schluessel(a);
        Double y = schluessel(b);
        if (x != null && y != null) {
            return Double.compare(x, y);
        }
        return String.CASE_INSENSITIVE_ORDER.compare(a.strip(), b.strip());
    }

    private static boolean leer(String s) {
        return s == null || s.isBlank() || s.strip().equals("–") || s.strip().equals("-");
    }

    /** Datum als Tageszahl, Zeit in Sekunden, sonst die Zahl; null, wenn der Text mit keinem davon beginnt. */
    static Double schluessel(String s) {
        String t = s.strip();
        Matcher d = DATUM.matcher(t);
        if (d.lookingAt()) {
            return (double) java.time.LocalDate.of(Integer.parseInt(d.group(3)), Integer.parseInt(d.group(2)), Integer.parseInt(d.group(1))).toEpochDay();
        }
        Matcher z = ZEIT.matcher(t);
        if (z.lookingAt()) {
            int a = Integer.parseInt(z.group(1));
            int b = Integer.parseInt(z.group(2));
            return z.group(3) == null ? a * 60.0 + b : a * 3600.0 + b * 60 + Integer.parseInt(z.group(3));
        }
        Matcher n = ZAHL.matcher(t.toLowerCase(Locale.GERMAN));
        if (n.lookingAt()) {
            double wert = Double.parseDouble(n.group(2).replace(".", "") + (n.group(3) == null ? "" : "." + n.group(3)));
            boolean minus = "−".equals(n.group(1)) || "-".equals(n.group(1)) || t.startsWith("▼");
            return minus ? -wert : wert;
        }
        return null;
    }
}
