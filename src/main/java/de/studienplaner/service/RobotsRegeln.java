package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Runde 10 (Teil 5): darf die Wishlist eine Seite lesen? Nach der robots.txt des Shops (rein, ohne Netz; RFC 9309 vereinfacht): es zählen die
 * Gruppe mit dem eigenen Namen, sonst die Gruppe {@code *}; die längste passende Regel gewinnt, bei Gleichstand Allow. {@code *} und {@code $}
 * in Pfaden werden beachtet.
 */
public final class RobotsRegeln {

    private RobotsRegeln() {
    }

    public static boolean erlaubt(String robots, String pfad, String name) {
        if (robots == null || robots.isBlank()) {
            return true;
        }
        List<String[]> eigene = new ArrayList<>();
        List<String[]> alle = new ArrayList<>();
        List<String> agenten = new ArrayList<>();
        boolean regelnGelesen = false;
        String n = name.toLowerCase(Locale.ROOT);
        for (String zeile : robots.split("\\R")) {
            String z = zeile.replaceAll("#.*", "").strip();
            int dp = z.indexOf(':');
            if (dp < 0) {
                continue;
            }
            String feld = z.substring(0, dp).strip().toLowerCase(Locale.ROOT);
            String wert = z.substring(dp + 1).strip();
            if (feld.equals("user-agent")) {
                if (regelnGelesen) {
                    agenten.clear();
                    regelnGelesen = false;
                }
                agenten.add(wert.toLowerCase(Locale.ROOT));
            } else if (feld.equals("allow") || feld.equals("disallow")) {
                regelnGelesen = true;
                if (wert.isEmpty()) {
                    continue;
                }
                String[] regel = {feld, wert};
                if (agenten.stream().anyMatch(a -> !a.equals("*") && n.startsWith(a))) {
                    eigene.add(regel);
                }
                if (agenten.contains("*")) {
                    alle.add(regel);
                }
            }
        }
        List<String[]> regeln = eigene.isEmpty() ? alle : eigene;
        String bester = null;
        int laenge = -1;
        for (String[] r : regeln) {
            if (passt(r[1], pfad) && (r[1].length() > laenge || r[1].length() == laenge && r[0].equals("allow"))) {
                bester = r[0];
                laenge = r[1].length();
            }
        }
        return bester == null || bester.equals("allow");
    }

    private static boolean passt(String muster, String pfad) {
        boolean ende = muster.endsWith("$");
        String m = ende ? muster.substring(0, muster.length() - 1) : muster;
        StringBuilder regex = new StringBuilder();
        for (char c : m.toCharArray()) {
            regex.append(c == '*' ? ".*" : java.util.regex.Pattern.quote(String.valueOf(c)));
        }
        return pfad.matches(regex + (ende ? "" : ".*"));
    }
}
