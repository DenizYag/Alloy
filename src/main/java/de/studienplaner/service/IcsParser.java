package de.studienplaner.service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Liest eine ICS-Datei (RFC 5545) für den Kalender-Import (rein, ohne JavaFX und Spring). Nur das Nötige wird gelesen: Titel (SUMMARY), Beginn, Ende,
 * Ort (LOCATION), UID und die Wiederholung (RRULE, EXDATE). ORGANIZER, ATTENDEE, CONTACT, DESCRIPTION, URL, ATTACH, COMMENT und alle X-Felder werden schon beim
 * Entfalten der Zeilen weggeworfen, sie kommen nie in eine Datenstruktur (auch eine sehr lange DESCRIPTION wird nie zusammengesetzt). CATEGORIES (Ausnahme
 * von E12, Block C2) dient nur dem Erkennen einer Prüfung und dem Zuordnen eines Moduls; es wird nie angezeigt und nie geloggt. Nichts wird geloggt. Alle Zeiten
 * werden nach Europe/Berlin umgerechnet; eine Zeitzone, die nur in der Datei beschrieben ist (VTIMEZONE), gilt nur bei der EU-Regel ({@link IcsZeitzone}).
 * Serien (WEEKLY, DAILY) werden aufgefaltet.
 */
public final class IcsParser {

    public static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    public static final int MAX_TERMINE = 5000;
    public static final int MONATE_OHNE_ENDE = 24;
    private static final int JAHR_VON = 2000;
    private static final int JAHR_BIS = 2100;

    private IcsParser() {
    }

    /** Warum ein Termin nicht in der Vorschau steht (oder dort nicht übernehmbar ist). */
    public enum Grund { ZEITZONE, OHNE_BEGINN, UNGUELTIG, ABGESAGT, REGEL, DOPPELT, MEHRTAEGIG }

    /**
     * Ein Termin (oder ein Vorkommen einer Serie).
     *
     * @param uid        die UID der Quelle (null = keine); nie angezeigt und nie geloggt
     * @param ende       null = kein Ende in der Datei (oder gleich dem Beginn)
     * @param ganztaegig der Termin hat nur ein Datum (Ende ist dann der Beginn des Folgetags, wie im Standard)
     * @param vorkommen  das ursprüngliche Datum in Europe/Berlin
     * @param regel      die Wiederholungsregel (oder eine Überschreibung mit RECURRENCE-ID) wird nicht unterstützt: eine Zeile ohne Haken
     * @param begrenzt   die Serie hatte kein Ende: sie ist nur bis 24 Monate nach heute aufgefaltet
     * @param kategorie  der erste Wert aus CATEGORIES (Kurs bei Moodle), nur zum Zuordnen eines Moduls; nie angezeigt, nie geloggt (null = keiner)
     */
    public record Termin(String uid, String titel, LocalDateTime beginn, LocalDateTime ende, boolean ganztaegig, String ort, boolean pruefung,
                         LocalDate vorkommen, boolean regel, boolean begrenzt, String kategorie) {
        @Override
        public String toString() {
            return "Termin[" + beginn + "]"; // nie Titel, UID oder Kategorie in einer Ausgabe
        }
    }

    /**
     * @param prodidMoodle, prodidStine Merkmale der Quelle im PRODID
     * @param uidMoodle, uidStine       eine UID verrät die Quelle (nur zum Erkennen, die UID selbst wird nicht aufbewahrt)
     */
    public record Merkmale(boolean prodidMoodle, boolean prodidStine, boolean uidMoodle, boolean uidStine) {
    }

    public record Ergebnis(List<Termin> termine, Map<Grund, Integer> uebersprungen, Merkmale merkmale) {
        public int erkannt() {
            return termine.size();
        }

        /** Alles, was nicht übernommen werden kann: nicht in der Liste (Zeitzone, Beginn, ...) oder als Zeile ohne Haken (Regel). */
        public int uebersprungenGesamt() {
            return uebersprungen.values().stream().mapToInt(Integer::intValue).sum();
        }

        public LocalDate fruehestes() {
            return termine.stream().map(t -> t.beginn().toLocalDate()).min(LocalDate::compareTo).orElse(null);
        }

        public LocalDate spaetestes() {
            return termine.stream().map(t -> t.beginn().toLocalDate()).max(LocalDate::compareTo).orElse(null);
        }
    }

    private static final Set<String> VERWORFEN = Set.of("ORGANIZER", "ATTENDEE", "CONTACT", "DESCRIPTION", "URL", "ATTACH", "COMMENT", "RESOURCES",
            "RELATED-TO", "CONFERENCE", "IMAGE");

    /** Eine Zeile mit Namen, Parametern und Wert. */
    private record Zeile(String name, Map<String, String> parameter, String wert) {
    }

    /** Ein VEVENT beim Lesen. */
    private static final class Ereignis {
        String uid;
        String titel;
        Zeile beginn;
        Zeile ende;
        String ort;
        String regel;
        boolean ueberschreibung;
        boolean abgesagt;
        final List<Zeile> ausnahmen = new ArrayList<>();
        final StringBuilder kategorien = new StringBuilder();
        String kategorie;
    }

    /**
     * @param heute Anker für Serien ohne Ende (24 Monate ab heute)
     * @throws ImportFehler wenn es nach dem Auffalten der Serien mehr als {@value #MAX_TERMINE} Termine wären
     */
    public static Ergebnis lesen(String text, LocalDate heute) {
        List<Termin> termine = new ArrayList<>();
        Map<Grund, Integer> uebersprungen = new EnumMap<>(Grund.class);
        boolean[] merk = new boolean[4];
        Ereignis aktuell = null;
        int tiefe = 0; // geöffnete Komponenten; VEVENT liegt auf Tiefe 2 (in VCALENDAR), VALARM darin auf Tiefe 3
        boolean imEreignis = false;
        List<String> zeilen = entfalten(text);
        Map<String, ZoneId> zonen = zeitzonen(zeilen);
        for (String roh : zeilen) {
            Zeile zeile = zeile(roh);
            if (zeile == null) {
                continue;
            }
            switch (zeile.name()) {
                case "BEGIN" -> {
                    tiefe++;
                    if (tiefe == 2 && "VEVENT".equalsIgnoreCase(zeile.wert().strip())) {
                        aktuell = new Ereignis();
                        imEreignis = true;
                    }
                    continue;
                }
                case "END" -> {
                    if (tiefe == 2 && imEreignis && "VEVENT".equalsIgnoreCase(zeile.wert().strip())) {
                        verarbeiten(aktuell, heute, zonen, termine, uebersprungen, merk);
                        aktuell = null;
                        imEreignis = false;
                    }
                    tiefe = Math.max(0, tiefe - 1);
                    continue;
                }
                case "PRODID" -> {
                    if (tiefe == 1) {
                        String p = zeile.wert().toLowerCase(Locale.ROOT);
                        merk[0] |= p.contains("moodle");
                        merk[1] |= p.contains("stine") || p.contains("campusnet") || p.contains("datenlotsen");
                    }
                    continue;
                }
                default -> {
                }
            }
            if (!imEreignis || tiefe != 2) {
                continue;
            }
            switch (zeile.name()) {
                case "UID" -> aktuell.uid = zeile.wert().strip();
                case "SUMMARY" -> aktuell.titel = auspacken(zeile.wert());
                case "DTSTART" -> aktuell.beginn = zeile;
                case "DTEND" -> aktuell.ende = zeile;
                case "LOCATION" -> aktuell.ort = auspacken(zeile.wert());
                case "RRULE" -> aktuell.regel = zeile.wert().strip();
                case "EXDATE" -> aktuell.ausnahmen.add(zeile);
                case "RECURRENCE-ID" -> aktuell.ueberschreibung = true;
                case "STATUS" -> aktuell.abgesagt = "CANCELLED".equalsIgnoreCase(zeile.wert().strip());
                case "CATEGORIES" -> {
                    aktuell.kategorien.append(' ').append(zeile.wert());
                    if (aktuell.kategorie == null) {
                        String erste = auspacken(zeile.wert().split("(?<!\\\\),", -1)[0]);
                        aktuell.kategorie = erste.isEmpty() ? null : erste;
                    }
                }
                default -> {
                }
            }
        }
        return new Ergebnis(termine, uebersprungen, new Merkmale(merk[0], merk[1], merk[2], merk[3]));
    }

    /**
     * Die Zeitzonen, die in der Datei beschrieben sind (VTIMEZONE): TZID auf Europe/Berlin (EU-Regel) oder null (unbekannt). STANDARD und DAYLIGHT samt ihrem
     * DTSTART 1601 und ihrer RRULE gehören zur Zeitzone, nie zu einem Termin.
     */
    static Map<String, ZoneId> zeitzonen(List<String> zeilen) {
        Map<String, ZoneId> zonen = new HashMap<>();
        IcsZeitzone.Definition d = null;
        IcsZeitzone.Teil teil = null;
        for (String roh : zeilen) {
            Zeile z = zeile(roh);
            if (z == null) {
                continue;
            }
            String wert = z.wert().strip().toUpperCase(Locale.ROOT);
            boolean block = "STANDARD".equals(wert) || "DAYLIGHT".equals(wert);
            if ("BEGIN".equals(z.name()) && "VTIMEZONE".equals(wert)) {
                d = new IcsZeitzone.Definition();
            } else if (d != null && "BEGIN".equals(z.name()) && block) {
                teil = new IcsZeitzone.Teil("DAYLIGHT".equals(wert));
                d.teile.add(teil);
            } else if (d != null && "END".equals(z.name()) && block) {
                teil = null;
            } else if (d != null && "END".equals(z.name()) && "VTIMEZONE".equals(wert)) {
                if (d.tzid != null) {
                    zonen.put(d.tzid, IcsZeitzone.zone(d));
                }
                d = null;
            } else if (d != null && teil != null) {
                teil.felder.put(z.name(), z.wert());
            } else if (d != null && "TZID".equals(z.name())) {
                d.tzid = z.wert().strip();
            }
        }
        return zonen;
    }

    // ---------- Zeilen ----------

    /** Entfaltet die Zeilen (Fortsetzung mit Leerzeichen oder Tab) und wirft verworfene Felder samt ihrer Fortsetzungen sofort weg. */
    static List<String> entfalten(String text) {
        List<String> aus = new ArrayList<>();
        StringBuilder aktuell = null;
        for (String roh : text.split("\r\n|\n|\r", -1)) {
            if (roh.isEmpty()) {
                continue;
            }
            char erstes = roh.charAt(0);
            if (erstes == ' ' || erstes == '\t') {
                if (aktuell != null) {
                    aktuell.append(roh, 1, roh.length());
                }
                continue;
            }
            if (aktuell != null) {
                aus.add(aktuell.toString());
            }
            aktuell = verworfen(roh) ? null : new StringBuilder(roh);
        }
        if (aktuell != null) {
            aus.add(aktuell.toString());
        }
        return aus;
    }

    private static boolean verworfen(String zeile) {
        int ende = 0;
        while (ende < zeile.length() && zeile.charAt(ende) != ':' && zeile.charAt(ende) != ';') {
            ende++;
        }
        String name = zeile.substring(0, ende).toUpperCase(Locale.ROOT);
        return VERWORFEN.contains(name) || name.startsWith("X-");
    }

    /** Teilt "NAME;PARAM=WERT:Wert" (Anführungszeichen schützen ':' und ';'); null bei einer Zeile ohne Doppelpunkt. */
    private static Zeile zeile(String roh) {
        boolean zitat = false;
        int doppelpunkt = -1;
        for (int i = 0; i < roh.length(); i++) {
            char c = roh.charAt(i);
            if (c == '"') {
                zitat = !zitat;
            } else if (c == ':' && !zitat) {
                doppelpunkt = i;
                break;
            }
        }
        if (doppelpunkt < 1) {
            return null;
        }
        String kopf = roh.substring(0, doppelpunkt);
        List<String> teile = new ArrayList<>();
        StringBuilder teil = new StringBuilder();
        zitat = false;
        for (int i = 0; i < kopf.length(); i++) {
            char c = kopf.charAt(i);
            if (c == '"') {
                zitat = !zitat;
            } else if (c == ';' && !zitat) {
                teile.add(teil.toString());
                teil.setLength(0);
            } else {
                teil.append(c);
            }
        }
        teile.add(teil.toString());
        Map<String, String> parameter = new HashMap<>();
        for (int i = 1; i < teile.size(); i++) {
            int gleich = teile.get(i).indexOf('=');
            if (gleich > 0) {
                parameter.put(teile.get(i).substring(0, gleich).toUpperCase(Locale.ROOT), teile.get(i).substring(gleich + 1));
            }
        }
        return new Zeile(teile.get(0).strip().toUpperCase(Locale.ROOT), parameter, roh.substring(doppelpunkt + 1));
    }

    /** Hebt die Maskierung von Text auf (\n, \, \; \\) und macht aus Zeilenumbrüchen Leerzeichen. */
    static String auspacken(String wert) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < wert.length(); i++) {
            char c = wert.charAt(i);
            if (c == '\\' && i + 1 < wert.length()) {
                char n = wert.charAt(++i);
                s.append(n == 'n' || n == 'N' ? ' ' : n);
            } else {
                s.append(c);
            }
        }
        return s.toString().replaceAll("\\s+", " ").strip();
    }

    // ---------- Zeiten ----------

    /** Ein gelesener Zeitpunkt: mit Zone, oder nur ein Datum (ganztägig); {@code grund} gesetzt = nicht lesbar. */
    private record Zeit(ZonedDateTime zeit, LocalDate datum, Grund grund) {
        boolean datumNur() {
            return datum != null;
        }

        static Zeit fehler(Grund grund) {
            return new Zeit(null, null, grund);
        }
    }

    private static Zeit zeit(Zeile z, ZoneId standard) {
        return zeit(z, standard, Map.of());
    }

    /** @param zonen die Zeitzonen aus der Datei (VTIMEZONE); null als Wert = beschrieben, aber nicht die EU-Regel */
    private static Zeit zeit(Zeile z, ZoneId standard, Map<String, ZoneId> zonen) {
        String wert = z.wert().strip();
        try {
            if ("DATE".equalsIgnoreCase(z.parameter().get("VALUE")) || wert.length() == 8) {
                return new Zeit(null, LocalDate.parse(wert, java.time.format.DateTimeFormatter.BASIC_ISO_DATE), null);
            }
            java.time.format.DateTimeFormatter format = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
            if (wert.endsWith("Z") || wert.endsWith("z")) {
                return new Zeit(LocalDateTime.parse(wert.substring(0, wert.length() - 1), format).atZone(ZoneOffset.UTC), null, null);
            }
            ZoneId zone = standard;
            String tzid = z.parameter().get("TZID");
            if (tzid != null) {
                String name = tzid.strip();
                try {
                    zone = ZoneId.of(name.startsWith("/") ? name.substring(1) : name);
                } catch (java.time.DateTimeException unbekannt) {
                    zone = zonen.get(name);
                    if (zone == null) {
                        return Zeit.fehler(Grund.ZEITZONE); // nie raten
                    }
                }
            }
            return new Zeit(LocalDateTime.parse(wert, format).atZone(zone), null, null);
        } catch (DateTimeParseException ungueltig) {
            return Zeit.fehler(Grund.OHNE_BEGINN);
        }
    }

    private static void zaehlen(Map<Grund, Integer> uebersprungen, Grund grund) {
        uebersprungen.merge(grund, 1, Integer::sum);
    }

    // ---------- Ein Ereignis ----------

    private static void verarbeiten(Ereignis e, LocalDate heute, Map<String, ZoneId> zonen, List<Termin> termine, Map<Grund, Integer> uebersprungen,
                                    boolean[] merk) {
        if (e.uid != null && !e.uid.isEmpty()) {
            String u = e.uid.toLowerCase(Locale.ROOT);
            merk[2] |= u.contains("moodle");
            merk[3] |= u.contains("stine");
        }
        if (e.abgesagt) {
            zaehlen(uebersprungen, Grund.ABGESAGT);
            return;
        }
        if (e.beginn == null) {
            zaehlen(uebersprungen, Grund.OHNE_BEGINN);
            return;
        }
        Zeit start = zeit(e.beginn, BERLIN, zonen);
        if (start.grund() != null) {
            zaehlen(uebersprungen, start.grund());
            return;
        }
        Zeit ende = e.ende == null ? null : zeit(e.ende, start.zeit() == null ? BERLIN : start.zeit().getZone(), zonen);
        if (ende != null && (ende.grund() != null || ende.datumNur() != start.datumNur())) {
            zaehlen(uebersprungen, ende.grund() != null ? ende.grund() : Grund.UNGUELTIG);
            return;
        }
        String uid = e.uid == null || e.uid.isEmpty() ? null : uidKurz(e.uid);
        String titel = e.titel == null || e.titel.isEmpty() ? IcsText.OHNE_TITEL : e.titel;
        boolean pruefung = IcsPruefung.istPruefung(titel, e.kategorien.toString());
        String ort = e.ort == null || e.ort.isEmpty() ? null : e.ort;
        boolean ganz = start.datumNur();
        if (!ganz && ende != null && ende.zeit().isBefore(start.zeit())) {
            zaehlen(uebersprungen, Grund.UNGUELTIG);
            return;
        }
        long ganzTage = 1;
        if (ganz && ende != null) {
            ganzTage = java.time.temporal.ChronoUnit.DAYS.between(start.datum(), ende.datum());
            if (ganzTage < 1) {
                zaehlen(uebersprungen, Grund.UNGUELTIG);
                return;
            }
        }
        java.time.DayOfWeek tag = ganz ? start.datum().getDayOfWeek() : start.zeit().getDayOfWeek();
        boolean serie = e.regel != null && !e.ueberschreibung && unterstuetzt(e.regel, tag);
        if (serie) {
            aufklappen(e, start, ende == null ? null : ende.zeit(), ganzTage, heute, new String[] {uid, titel, ort, e.kategorie}, pruefung, termine, uebersprungen);
            return;
        }
        boolean regel = e.regel != null || e.ueberschreibung; // eine Regel, die wir nicht auffalten (oder eine Überschreibung)
        if (ganz) {
            einzeln(new Termin(uid, titel, start.datum().atStartOfDay(), start.datum().plusDays(ganzTage).atStartOfDay(), true, ort, pruefung,
                    start.datum(), regel, false, e.kategorie), termine, uebersprungen);
        } else {
            LocalDateTime b = start.zeit().withZoneSameInstant(BERLIN).toLocalDateTime();
            LocalDateTime en = ende == null || ende.zeit().equals(start.zeit()) ? null : ende.zeit().withZoneSameInstant(BERLIN).toLocalDateTime();
            einzeln(new Termin(uid, titel, b, en, false, ort, pruefung, b.toLocalDate(), regel, false, e.kategorie), termine, uebersprungen);
        }
    }

    private static void einzeln(Termin t, List<Termin> termine, Map<Grund, Integer> uebersprungen) {
        if (t.beginn().getYear() < JAHR_VON || t.beginn().getYear() > JAHR_BIS) {
            zaehlen(uebersprungen, Grund.UNGUELTIG);
            return;
        }
        if (t.regel()) {
            zaehlen(uebersprungen, Grund.REGEL);
        }
        termine.add(t);
        if (termine.size() > MAX_TERMINE) {
            throw new ImportFehler(IcsText.ZU_VIELE);
        }
    }

    /** Die Regel nach E10: FREQ WEEKLY oder DAILY, INTERVAL, UNTIL, COUNT; BYDAY nur mit dem Wochentag des Starts. */
    private static Map<String, String> regelTeile(String regel) {
        Map<String, String> m = new HashMap<>();
        for (String teil : regel.split(";")) {
            int gleich = teil.indexOf('=');
            if (gleich > 0) {
                m.put(teil.substring(0, gleich).strip().toUpperCase(Locale.ROOT), teil.substring(gleich + 1).strip().toUpperCase(Locale.ROOT));
            }
        }
        return m;
    }

    private static boolean unterstuetzt(String regel, java.time.DayOfWeek startTag) {
        Map<String, String> r = regelTeile(regel);
        String freq = r.get("FREQ");
        if (!"WEEKLY".equals(freq) && !"DAILY".equals(freq)) {
            return false;
        }
        for (String schluessel : r.keySet()) {
            if (!Set.of("FREQ", "INTERVAL", "UNTIL", "COUNT", "BYDAY", "WKST").contains(schluessel)) {
                return false;
            }
        }
        if (r.containsKey("BYDAY") && (!"WEEKLY".equals(freq) || !r.get("BYDAY").equals(kurzTag(startTag)))) {
            return false;
        }
        try {
            if (r.containsKey("INTERVAL") && Integer.parseInt(r.get("INTERVAL")) < 1) {
                return false;
            }
            if (r.containsKey("COUNT") && Integer.parseInt(r.get("COUNT")) < 1) {
                return false;
            }
        } catch (NumberFormatException e) {
            return false;
        }
        return true;
    }

    private static String kurzTag(java.time.DayOfWeek tag) {
        return switch (tag) {
            case MONDAY -> "MO";
            case TUESDAY -> "TU";
            case WEDNESDAY -> "WE";
            case THURSDAY -> "TH";
            case FRIDAY -> "FR";
            case SATURDAY -> "SA";
            case SUNDAY -> "SU";
        };
    }

    /** @param kopf uid, titel, ort, kategorie */
    private static void aufklappen(Ereignis e, Zeit start, ZonedDateTime ende, long ganzTage, LocalDate heute, String[] kopf, boolean pruefung,
                                   List<Termin> termine, Map<Grund, Integer> uebersprungen) {
        String uid = kopf[0];
        String titel = kopf[1];
        String ort = kopf[2];
        String kategorie = kopf[3];
        int erster = termine.size();
        Map<String, String> r = regelTeile(e.regel);
        boolean woechentlich = "WEEKLY".equals(r.get("FREQ"));
        int intervall = r.containsKey("INTERVAL") ? Integer.parseInt(r.get("INTERVAL")) : 1;
        Integer anzahl = r.containsKey("COUNT") ? Integer.valueOf(r.get("COUNT")) : null;
        boolean ganz = start.datumNur();
        ZonedDateTime s = ganz ? start.datum().atStartOfDay(BERLIN) : start.zeit();
        Duration dauer = ganz || ende == null ? null : Duration.between(s, ende);
        Instant bis = null;
        LocalDate bisDatum = null;
        if (r.containsKey("UNTIL")) {
            Zeit u = zeit(new Zeile("UNTIL", Map.of(), r.get("UNTIL")), s.getZone());
            if (u.grund() != null) {
                zaehlen(uebersprungen, Grund.UNGUELTIG);
                return;
            }
            if (u.datumNur()) {
                bisDatum = u.datum();
            } else {
                bis = u.zeit().toInstant();
            }
        }
        Set<Instant> ohne = new HashSet<>();
        Set<LocalDate> ohneTage = new HashSet<>();
        for (Zeile z : e.ausnahmen) {
            for (String wert : z.wert().split(",")) {
                Zeit x = zeit(new Zeile("EXDATE", z.parameter(), wert), s.getZone());
                if (x.grund() != null) {
                    continue; // eine unlesbare Ausnahme verwirft nur sich selbst
                }
                if (x.datumNur()) {
                    ohneTage.add(x.datum());
                } else {
                    ohne.add(x.zeit().toInstant());
                    ohneTage.add(x.zeit().toLocalDate());
                }
            }
        }
        boolean offen = anzahl == null && bis == null && bisDatum == null;
        LocalDate grenze = heute.plusMonths(MONATE_OHNE_ENDE);
        boolean begrenzt = false;
        for (long k = 0; ; k++) {
            if (anzahl != null && k >= anzahl) {
                break;
            }
            ZonedDateTime o = woechentlich ? s.plusWeeks(k * intervall) : s.plusDays(k * intervall);
            if (bis != null && o.toInstant().isAfter(bis) || bisDatum != null && o.toLocalDate().isAfter(bisDatum)) {
                break;
            }
            if (offen && o.toLocalDate().isAfter(grenze)) {
                begrenzt = true;
                break;
            }
            if (termine.size() >= MAX_TERMINE) {
                throw new ImportFehler(IcsText.ZU_VIELE);
            }
            boolean weg = ganz ? ohneTage.contains(o.toLocalDate()) : ohne.contains(o.toInstant());
            if (weg) {
                continue;
            }
            LocalDate tag;
            LocalDateTime b;
            LocalDateTime en;
            if (ganz) {
                tag = o.toLocalDate();
                b = tag.atStartOfDay();
                en = tag.plusDays(ganzTage).atStartOfDay();
            } else {
                ZonedDateTime ob = o.withZoneSameInstant(BERLIN);
                b = ob.toLocalDateTime();
                tag = b.toLocalDate();
                en = dauer == null || dauer.isZero() ? null : o.plus(dauer).withZoneSameInstant(BERLIN).toLocalDateTime();
            }
            if (b.getYear() < JAHR_VON || b.getYear() > JAHR_BIS) {
                zaehlen(uebersprungen, Grund.UNGUELTIG);
                break;
            }
            termine.add(new Termin(uid, titel, b, en, ganz, ort, pruefung, tag, false, begrenzt, kategorie));
        }
        if (begrenzt) { // das Kennzeichen gehört zu allen Vorkommen dieser Serie
            for (int i = erster; i < termine.size(); i++) {
                Termin t = termine.get(i);
                termine.set(i, new Termin(t.uid(), t.titel(), t.beginn(), t.ende(), t.ganztaegig(), t.ort(), t.pruefung(), t.vorkommen(), t.regel(), true,
                        t.kategorie()));
            }
        }
    }

    /** Eine UID über 255 Zeichen wird zu ihrem SHA-256 (Hex), sonst bleibt sie wie sie ist. */
    static String uidKurz(String uid) {
        if (uid.length() <= 255) {
            return uid;
        }
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(uid.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder s = new StringBuilder("sha256:");
            for (byte b : h) {
                s.append(String.format("%02x", b));
            }
            return s.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
