package de.studienplaner.service;

import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Der Datenstand beim Beenden der App: wie viele Profile, Module und Versuche es gibt und welche Profile (Nummern). Reine Zahlen,
 * nie Namen oder Inhalte. Wird als {@code stand.txt} geschrieben und beim nächsten Start mit dem dann echten Stand verglichen.
 */
public record DatenStand(int profile, int module, int versuche, Set<Long> profilIds) {

    public DatenStand {
        profilIds = Set.copyOf(profilIds);
    }

    /** Der Dateitext: vier Zeilen {@code schluessel=wert}. */
    public String alsText() {
        return "profile=" + profile + "\nmodule=" + module + "\nversuche=" + versuche + "\nids="
                + new TreeSet<>(profilIds).stream().map(String::valueOf).collect(Collectors.joining(",")) + "\n";
    }

    /** Liest den Dateitext; leer bei allem, was nicht genau dem Format entspricht (kaputte Datei = kein Vergleich, keine Ausnahme). */
    public static Optional<DatenStand> lesen(String text) {
        try {
            Integer profile = null;
            Integer module = null;
            Integer versuche = null;
            Set<Long> ids = null;
            for (String zeile : text.split("\\R")) {
                if (zeile.isBlank()) {
                    continue;
                }
                int gleich = zeile.indexOf('=');
                String schluessel = zeile.substring(0, gleich).trim();
                String wert = zeile.substring(gleich + 1).trim();
                switch (schluessel) {
                    case "profile" -> profile = zahl(wert);
                    case "module" -> module = zahl(wert);
                    case "versuche" -> versuche = zahl(wert);
                    case "ids" -> ids = wert.isEmpty() ? Set.of()
                            : java.util.Arrays.stream(wert.split(",")).map(String::trim).map(Long::valueOf).collect(Collectors.toSet());
                    default -> { // fremde Zeile: ignorieren
                    }
                }
            }
            if (profile == null || module == null || versuche == null || ids == null) {
                return Optional.empty();
            }
            return Optional.of(new DatenStand(profile, module, versuche, ids));
        } catch (RuntimeException kaputt) { // NumberFormatException, fehlendes "=" (StringIndexOutOfBounds)
            return Optional.empty();
        }
    }

    private static int zahl(String wert) {
        int n = Integer.parseInt(wert);
        if (n < 0) {
            throw new NumberFormatException(wert);
        }
        return n;
    }
}
