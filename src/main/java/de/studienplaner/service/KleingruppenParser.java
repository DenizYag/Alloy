package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Liest Termine, die aus Stine kopiert wurden (rein, ohne JavaFX und Spring). Alles andere im Text wird ignoriert, egal ob davor, danach
 * oder dazwischen. Erkannt werden drei Formen, auch gemischt:
 * <pre>
 * Übersicht der Kleingruppen (mit oder ohne „*“, „•“ davor):
 *   Übung zu Beispielmodul - Z2 - 1                      &lt;- Kopf: Name, endet mit „- Nummer“
 *   (Lehrende)                                            &lt;- nie gelesen
 *   Mo, 19. Okt. 2026 [14:00]-Mo, 25. Jan. 2027 [16:00]  &lt;- Zeitraum
 * Termine-Tabelle (Nr., Datum, Von, Bis, Raum, Lehrende; je Spalte eine Zeile oder mit Tabs in einer):
 *   Mo, 12. Okt. 2026 / 08:15 / 09:45                     &lt;- ein Termin; „*“ hinter dem Datum = Termin der ganzen Veranstaltung
 * Seite einer Kleingruppe: Kopf wie oben, darunter ihre Termine-Tabelle.
 * </pre>
 * Ein Kopf zählt nur, wenn höchstens drei Zeilen später ein Zeitraum steht. Termine der Tabelle gehören zur letzten Gruppe davor (ohne Gruppe
 * zur Vorlesung); mit „*“ immer zur Vorlesung (Plenum). Aus den einzelnen Terminen werden Wochentermine je Tag und Uhrzeit, 14-täglich, wenn
 * zwei Termine nie nur eine Woche auseinander liegen. Hat eine Gruppe eine Tabelle, gilt die Tabelle statt des Zeitraums. Personen, Räume und
 * Links werden nie gespeichert oder ausgegeben; unbekannte Zeilen vor dem ersten Treffer zählen als „übersprungen“ (nur die Zahl).
 */
public final class KleingruppenParser {

    /** Eine Kleingruppe: Name (wie in Stine, ohne Personen), Nummer und ihre regelmäßigen Termine. */
    public record Gruppe(String name, int nummer, List<Lehrzeit> zeiten) {
        public Gruppe {
            zeiten = List.copyOf(zeiten);
        }
    }

    /**
     * @param gruppen      die Kleingruppen in der Reihenfolge des Textes
     * @param plenum       Termine der Vorlesung bzw. der ganzen Veranstaltung
     * @param uebersprungen unbekannte Zeilen vor dem ersten Treffer (nur die Zahl)
     */
    public record Ergebnis(List<Gruppe> gruppen, List<Lehrzeit> plenum, int uebersprungen) {
        public boolean leer() {
            return gruppen.isEmpty() && plenum.isEmpty();
        }
    }

    private static final Map<String, DayOfWeek> TAGE = Map.of("mo", DayOfWeek.MONDAY, "di", DayOfWeek.TUESDAY, "mi", DayOfWeek.WEDNESDAY,
            "do", DayOfWeek.THURSDAY, "fr", DayOfWeek.FRIDAY, "sa", DayOfWeek.SATURDAY, "so", DayOfWeek.SUNDAY);
    private static final String TAG = "(Mo|Di|Mi|Do|Fr|Sa|So)\\.?";
    private static final String DATUM = "(\\d{1,2})\\.\\s*([A-Za-zäÄ]{3,9})\\.?\\s*(\\d{4})";
    private static final String UHR = "\\[\\s*(\\d{1,2}):(\\d{2})\\s*]";
    private static final Pattern ZEITRAUM = Pattern.compile(TAG + ",?\\s*" + DATUM + "\\s*" + UHR + "\\s*[-–]\\s*" + TAG + ",?\\s*" + DATUM + "\\s*" + UHR,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern KOPF = Pattern.compile("^(.*\\p{L}.*?)\\s*-\\s*(\\d{1,3})$");
    /** Ein Tabellen-Datum, optional mit „*“ und (bei Tabs) Von und Bis in derselben Zeile. */
    private static final Pattern TABELLEN_DATUM = Pattern.compile("^(?:\\d{1,3}\\s+)?" + TAG + ",?\\s*" + DATUM + "\\s*(\\*)?"
            + "(?:\\s+(\\d{1,2}):(\\d{2})\\s+(\\d{1,2}):(\\d{2}))?(?:\\s.*)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern UHRZEIT = Pattern.compile("^(\\d{1,2}):(\\d{2})$");
    private static final Pattern LINK = Pattern.compile("\\[([^]]*)]\\([^)]*\\)");
    private static final Pattern AUFZAEHLUNG = Pattern.compile("^[*•◦·▪–-]+\\s*");
    private static final Pattern VIERZEHN = Pattern.compile("14-?\\s*t(ä|ae)glich|zweiw(ö|oe)chentlich|alle\\s*14\\s*tage|alle\\s*2\\s*wochen|jede\\s*2\\.\\s*woche",
            Pattern.CASE_INSENSITIVE);
    private static final Map<String, Integer> MONATE = Map.ofEntries(Map.entry("jan", 1), Map.entry("feb", 2), Map.entry("mär", 3),
            Map.entry("mae", 3), Map.entry("mar", 3), Map.entry("mrz", 3), Map.entry("apr", 4), Map.entry("mai", 5), Map.entry("jun", 6),
            Map.entry("jul", 7), Map.entry("aug", 8), Map.entry("sep", 9), Map.entry("okt", 10), Map.entry("nov", 11), Map.entry("dez", 12));

    /** Ein einzelner Termin aus einer Tabelle. */
    private record Einzeln(LocalDate tag, LocalTime von, LocalTime bis) {
    }

    /** Eine Gruppe während des Lesens. */
    private static final class Entwurf {
        final String name;
        final int nummer;
        final List<Lehrzeit> zeitraeume = new ArrayList<>();
        final List<Einzeln> tabelle = new ArrayList<>();
        boolean vierzehn;

        Entwurf(String name, int nummer) {
            this.name = name;
            this.nummer = nummer;
        }

        Gruppe fertig() {
            List<Lehrzeit> z = tabelle.isEmpty() ? zeitraeume : wochentermine(tabelle);
            return new Gruppe(name, nummer, vierzehn && tabelle.isEmpty() ? vierzehntaeglich(z) : z);
        }
    }

    private KleingruppenParser() {
    }

    public static Ergebnis lesen(String text) {
        if (text == null) {
            return new Ergebnis(List.of(), List.of(), 0);
        }
        List<String> zeilen = new ArrayList<>();
        for (String roh : text.split("\\R")) {
            String zeile = LINK.matcher(roh.replace(' ', ' ').replace('\t', ' ')).replaceAll("$1").strip();
            zeile = AUFZAEHLUNG.matcher(zeile).replaceFirst("").strip();
            if (!zeile.isEmpty()) {
                zeilen.add(zeile);
            }
        }
        List<Entwurf> gruppen = new ArrayList<>();
        List<Lehrzeit> plenumZeitraeume = new ArrayList<>();
        List<Einzeln> plenumTabelle = new ArrayList<>();
        Entwurf aktuell = null;
        int uebersprungen = 0;
        boolean getroffen = false;
        for (int i = 0; i < zeilen.size(); i++) {
            String zeile = zeilen.get(i);
            Matcher kopf = KOPF.matcher(zeile);
            if (kopf.matches() && zeitraum(zeile) == null && zeitraumFolgt(zeilen, i)) {
                int nummer = Integer.parseInt(kopf.group(2));
                aktuell = new Entwurf(kopf.group(1) + " - " + nummer, nummer);
                gruppen.add(aktuell);
                getroffen = true;
                continue;
            }
            Lehrzeit zeit = zeitraum(zeile);
            if (zeit != null) {
                (aktuell == null ? plenumZeitraeume : aktuell.zeitraeume).add(zeit);
                getroffen = true;
                continue;
            }
            Matcher datum = TABELLEN_DATUM.matcher(zeile);
            if (datum.matches()) {
                Einzeln termin = tabellenTermin(datum, zeilen, i);
                if (termin != null) {
                    boolean stern = datum.group(5) != null;
                    (stern || aktuell == null ? plenumTabelle : aktuell.tabelle).add(termin);
                    getroffen = true;
                    continue;
                }
            }
            if (aktuell != null) {
                // Personen-, Raum- und Link-Zeilen: nur geprüft, ob sie 14-täglich sagen; nichts davon wird gespeichert oder ausgegeben
                aktuell.vierzehn |= VIERZEHN.matcher(zeile).find();
            } else if (!getroffen && !bekannt(zeile)) {
                uebersprungen++;
            }
        }
        List<Lehrzeit> plenum = new ArrayList<>(plenumZeitraeume);
        plenum.addAll(wochentermine(plenumTabelle));
        return new Ergebnis(gruppen.stream().map(Entwurf::fertig).filter(g -> !g.zeiten().isEmpty()).toList(), plenum, uebersprungen);
    }

    /** Steht höchstens drei Zeilen nach {@code i} ein Zeitraum? Nur dann ist die Zeile ein Gruppen-Kopf (nie ein Raum oder eine Person). */
    private static boolean zeitraumFolgt(List<String> zeilen, int i) {
        for (int j = i + 1; j <= i + 3 && j < zeilen.size(); j++) {
            if (zeitraum(zeilen.get(j)) != null) {
                return true;
            }
        }
        return false;
    }

    /** Ein Termin der Tabelle: Von und Bis in derselben Zeile oder in den zwei Zeilen danach; null, wenn unmöglich. */
    private static Einzeln tabellenTermin(Matcher datum, List<String> zeilen, int i) {
        try {
            LocalDate tag = datum(datum.group(2), datum.group(3), datum.group(4));
            if (tag == null || tag.getDayOfWeek() != TAGE.get(datum.group(1).toLowerCase(Locale.GERMAN))) {
                return null;
            }
            LocalTime von;
            LocalTime bis;
            if (datum.group(6) != null) {
                von = LocalTime.of(Integer.parseInt(datum.group(6)), Integer.parseInt(datum.group(7)));
                bis = LocalTime.of(Integer.parseInt(datum.group(8)), Integer.parseInt(datum.group(9)));
            } else {
                if (i + 2 >= zeilen.size()) {
                    return null;
                }
                Matcher a = UHRZEIT.matcher(zeilen.get(i + 1));
                Matcher b = UHRZEIT.matcher(zeilen.get(i + 2));
                if (!a.matches() || !b.matches()) {
                    return null;
                }
                von = LocalTime.of(Integer.parseInt(a.group(1)), Integer.parseInt(a.group(2)));
                bis = LocalTime.of(Integer.parseInt(b.group(1)), Integer.parseInt(b.group(2)));
            }
            return bis.isAfter(von) ? new Einzeln(tag, von, bis) : null;
        } catch (RuntimeException unmoeglich) {
            return null; // 31. Feb., 25:00 usw.
        }
    }

    /** Fasst einzelne Termine zu Wochenterminen je Tag und Uhrzeit zusammen (in der Reihenfolge des ersten Auftretens). */
    private static List<Lehrzeit> wochentermine(List<Einzeln> termine) {
        Map<String, List<LocalDate>> je = new LinkedHashMap<>();
        Map<String, Einzeln> muster = new LinkedHashMap<>();
        for (Einzeln t : termine) {
            String schluessel = t.tag().getDayOfWeek() + " " + t.von() + " " + t.bis();
            je.computeIfAbsent(schluessel, k -> new ArrayList<>()).add(t.tag());
            muster.putIfAbsent(schluessel, t);
        }
        List<Lehrzeit> zeiten = new ArrayList<>();
        je.forEach((schluessel, tage) -> {
            List<LocalDate> sortiert = tage.stream().distinct().sorted().toList();
            long kleinsterAbstand = Long.MAX_VALUE;
            for (int k = 1; k < sortiert.size(); k++) {
                kleinsterAbstand = Math.min(kleinsterAbstand, ChronoUnit.DAYS.between(sortiert.get(k - 1), sortiert.get(k)));
            }
            Einzeln m = muster.get(schluessel);
            int intervall = kleinsterAbstand != Long.MAX_VALUE && kleinsterAbstand >= 14 ? 2 : 1;
            zeiten.add(new Lehrzeit(m.tag().getDayOfWeek(), m.von(), m.bis(), sortiert.get(0), sortiert.get(sortiert.size() - 1), intervall));
        });
        return zeiten;
    }

    /** Kopfzeilen des Abschnitts in Stine (kein Inhalt). */
    private static boolean bekannt(String zeile) {
        String klein = zeile.toLowerCase(Locale.GERMAN);
        return klein.startsWith("kleingruppe") || klein.startsWith("die veranstaltung ist in")
                || klein.startsWith("diese kleingruppe wird") || klein.startsWith("plenum") || klein.startsWith("vorlesung")
                || klein.startsWith("termine") || klein.startsWith("datum");
    }

    private static List<Lehrzeit> vierzehntaeglich(List<Lehrzeit> zeiten) {
        return zeiten.stream().map(z -> new Lehrzeit(z.wochentag(), z.von(), z.bis(), z.start(), z.ende(), 2)).toList();
    }

    /** Eine Zeile „Mo, 19. Okt. 2026 [14:00]-Mo, 25. Jan. 2027 [16:00]“; null, wenn sie nicht passt oder unmöglich ist. */
    static Lehrzeit zeitraum(String zeile) {
        Matcher m = ZEITRAUM.matcher(zeile);
        if (!m.find()) {
            return null;
        }
        try {
            LocalDate start = datum(m.group(2), m.group(3), m.group(4));
            LocalDate ende = datum(m.group(8), m.group(9), m.group(10));
            LocalTime von = LocalTime.of(Integer.parseInt(m.group(5)), Integer.parseInt(m.group(6)));
            LocalTime bis = LocalTime.of(Integer.parseInt(m.group(11)), Integer.parseInt(m.group(12)));
            DayOfWeek tag = TAGE.get(m.group(1).toLowerCase(Locale.GERMAN));
            if (start == null || ende == null || ende.isBefore(start) || !bis.isAfter(von) || start.getDayOfWeek() != tag) {
                return null;
            }
            return new Lehrzeit(tag, von, bis, start, ende, 1);
        } catch (RuntimeException unmoeglich) {
            return null; // 31. Feb., 25:00 usw.
        }
    }

    private static LocalDate datum(String tag, String monat, String jahr) {
        String m = monat.toLowerCase(Locale.GERMAN);
        Integer nummer = MONATE.get(m.length() >= 3 ? m.substring(0, 3) : m);
        return nummer == null ? null : LocalDate.of(Integer.parseInt(jahr), nummer, Integer.parseInt(tag));
    }
}
