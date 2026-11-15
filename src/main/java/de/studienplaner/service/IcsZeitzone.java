package de.studienplaner.service;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Eine Zeitzone, die nur in der Datei beschrieben ist (VTIMEZONE mit eigenem Namen, zum Beispiel "CampusNetZeit" im Stine-Export; rein). Sie gilt nur dann als
 * Europe/Berlin, wenn sie genau der EU-Regel entspricht: Sommerzeit ab letztem Sonntag im März 02:00 (+0100 auf +0200), Winterzeit ab letztem Sonntag im Oktober
 * 03:00 (+0200 auf +0100). Alles andere ist unbekannt: kein Raten.
 */
final class IcsZeitzone {

    private IcsZeitzone() {
    }

    /** Ein STANDARD- oder DAYLIGHT-Block: Felder in Großbuchstaben (DTSTART, RRULE, TZOFFSETFROM, TZOFFSETTO). */
    static final class Teil {
        final boolean sommer;
        final Map<String, String> felder = new HashMap<>();

        Teil(boolean sommer) {
            this.sommer = sommer;
        }
    }

    /** Eine VTIMEZONE beim Lesen. */
    static final class Definition {
        String tzid;
        final List<Teil> teile = new ArrayList<>();
    }

    /** Europe/Berlin, wenn die Definition der EU-Regel entspricht; sonst null. */
    static ZoneId zone(Definition d) {
        if (d.teile.size() != 2) {
            return null;
        }
        Teil standard = d.teile.stream().filter(t -> !t.sommer).findFirst().orElse(null);
        Teil sommer = d.teile.stream().filter(t -> t.sommer).findFirst().orElse(null);
        if (standard == null || sommer == null) {
            return null;
        }
        boolean ok = passt(standard, "+0200", "+0100", "10", "030000") && passt(sommer, "+0100", "+0200", "3", "020000");
        return ok ? IcsParser.BERLIN : null;
    }

    private static boolean passt(Teil t, String von, String nach, String monat, String uhrzeit) {
        String start = t.felder.getOrDefault("DTSTART", "").strip();
        if (!von.equals(t.felder.getOrDefault("TZOFFSETFROM", "").strip()) || !nach.equals(t.felder.getOrDefault("TZOFFSETTO", "").strip())
                || !start.endsWith("T" + uhrzeit)) {
            return false;
        }
        Map<String, String> regel = new HashMap<>();
        for (String teil : t.felder.getOrDefault("RRULE", "").split(";")) {
            int gleich = teil.indexOf('=');
            if (gleich > 0) {
                regel.put(teil.substring(0, gleich).strip().toUpperCase(Locale.ROOT), teil.substring(gleich + 1).strip().toUpperCase(Locale.ROOT));
            }
        }
        String monatWert = regel.getOrDefault("BYMONTH", "").replaceFirst("^0+", "");
        return "YEARLY".equals(regel.get("FREQ")) && "-1SU".equals(regel.get("BYDAY")) && monat.equals(monatWert)
                && regel.keySet().stream().allMatch(k -> List.of("FREQ", "BYDAY", "BYMONTH", "INTERVAL").contains(k))
                && "1".equals(regel.getOrDefault("INTERVAL", "1"));
    }
}
