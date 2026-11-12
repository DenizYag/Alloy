package de.studienplaner.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Das Kürzel eines Moduls für Tabellen, Listen und Kalender (berechnet, nie gespeichert; reine Logik ohne JavaFX und Spring).
 * <ul>
 *   <li>Ein eigenes Kürzel (Modul-Formular) hat immer Vorrang.</li>
 *   <li>Ist der Name ohne Leerzeichen höchstens 5 Zeichen lang, ist der Name selbst das Kürzel ("DM", "Se1", "Bach").</li>
 *   <li>Sonst: ein Hauptwort im Namen gibt dessen ersten 3 Buchstaben ("Physik" wird "Phy-1"), mehrere Hauptwörter geben ihre
 *       Anfangsbuchstaben in Großbuchstaben, höchstens 4 ("Einführung in die Beispieltheorie Informatik" wird "EBI-1"). Füllwörter,
 *       Zahlen und Zeichen ohne Buchstaben zählen nicht.</li>
 *   <li>Die Zahl hinter dem Bindestrich: die erste arabische Zahl im Namen, sonst eine römische Ziffer (I bis V) am Namensende, sonst 1.</li>
 *   <li>Gleiche Kürzel: Das erste (nach Name sortiert) bleibt, die weiteren bekommen b, c, d ("Rin-1", "Rin-1b"); eigene Kürzel zählen mit.</li>
 *   <li>Lässt sich keines bilden (leerer Name, nur Zeichen ohne Buchstaben), steht der Name selbst da.</li>
 * </ul>
 */
public final class ModulKuerzel {

    /** Diese Wörter zählen nicht als Hauptwort. */
    static final Set<String> FUELLWOERTER = Set.of("in", "im", "die", "der", "das", "des", "und", "zu", "zur", "zum", "von", "für", "mit",
            "an", "auf", "bei", "über", "ein", "eine");

    private static final Pattern TEIL = Pattern.compile("\\p{L}+|[0-9]+");
    private static final Map<String, String> ROEMISCH = Map.of("I", "1", "II", "2", "III", "3", "IV", "4", "V", "5");
    private static final int MAX_BUCHSTABEN_EINES = 3;
    private static final int MAX_ANFANGSBUCHSTABEN = 4;

    private ModulKuerzel() {
    }

    /** Ein Modul: Id, voller Name und das eigene Kürzel (null oder leer = keines). */
    public record Modul(Long id, String name, String eigenes) {
    }

    /**
     * Der Anzeigename je Modul (Reihenfolge der Eingabe): das eigene Kürzel, sonst das berechnete, sonst der Name. Berechnete Kürzel sind
     * untereinander und gegenüber den eigenen eindeutig.
     */
    public static Map<Long, String> anzeigeNamen(List<Modul> module) {
        Set<String> belegt = new HashSet<>();
        Map<Long, String> ergebnis = new LinkedHashMap<>();
        List<Modul> ohneEigenes = new ArrayList<>();
        for (Modul m : module) {
            String eigenes = m.eigenes() == null ? "" : m.eigenes().strip();
            if (eigenes.isEmpty()) {
                ohneEigenes.add(m);
            } else {
                ergebnis.put(m.id(), eigenes);
                belegt.add(schluessel(eigenes));
            }
        }
        Comparator<Modul> nachName = Comparator.comparing((Modul m) -> m.name() == null ? "" : m.name().toLowerCase(Locale.ROOT))
                .thenComparing(m -> m.name() == null ? "" : m.name()).thenComparing(Modul::id, Comparator.nullsFirst(Comparator.naturalOrder()));
        Map<Long, String> berechnet = new LinkedHashMap<>();
        for (Modul m : ohneEigenes.stream().sorted(nachName).toList()) {
            String basis = kurzerName(m.name()) ? m.name().strip() : vorschlag(m.name());
            if (basis == null) {
                berechnet.put(m.id(), m.name());
                continue;
            }
            String kuerzel = basis;
            for (int nummer = 2; !belegt.add(schluessel(kuerzel)); nummer++) {
                kuerzel = basis + zusatz(nummer);
            }
            berechnet.put(m.id(), kuerzel);
        }
        Map<Long, String> inReihenfolge = new LinkedHashMap<>();
        for (Modul m : module) {
            inReihenfolge.put(m.id(), ergebnis.containsKey(m.id()) ? ergebnis.get(m.id()) : berechnet.get(m.id()));
        }
        return inReihenfolge;
    }

    /** Höchstens so viele Zeichen (ohne Leerzeichen) hat ein Name, der selbst das Kürzel ist ("DM", "Se1", "Bach"). */
    static final int KURZER_NAME = 5;

    /** Ist der Name ohne Leerzeichen höchstens {@value #KURZER_NAME} Zeichen lang (und nicht leer)? Dann ist er selbst das Kürzel. */
    static boolean kurzerName(String name) {
        if (name == null) {
            return false;
        }
        int laenge = name.replaceAll("\\s", "").length();
        return laenge <= KURZER_NAME && name.codePoints().anyMatch(Character::isLetter); // ohne Buchstaben ("2026", "(--)") gibt es kein Kürzel
    }

    /** Das berechnete Kürzel eines Namens ohne Prüfung auf Gleiche ("Phy-1"; ein kurzer Name ist selbst das Kürzel); null, wenn sich keines bilden lässt. */
    public static String vorschlag(String name) {
        if (name == null) {
            return null;
        }
        if (kurzerName(name)) {
            return name.strip();
        }
        List<String> teile = new ArrayList<>();
        Matcher treffer = TEIL.matcher(name);
        while (treffer.find()) {
            teile.add(treffer.group());
        }
        String zahl = teile.stream().filter(t -> Character.isDigit(t.charAt(0))).findFirst().orElse(null);
        // Eine römische Ziffer am Namensende ist eine Zahl, kein Hauptwort.
        if (!teile.isEmpty() && ROEMISCH.containsKey(teile.get(teile.size() - 1))) {
            if (zahl == null) {
                zahl = ROEMISCH.get(teile.get(teile.size() - 1));
            }
            teile.remove(teile.size() - 1);
        }
        List<String> woerter = teile.stream().filter(t -> !Character.isDigit(t.charAt(0)))
                .filter(t -> !FUELLWOERTER.contains(t.toLowerCase(Locale.GERMAN))).toList();
        if (woerter.isEmpty()) {
            return null;
        }
        String vorne = woerter.size() == 1 ? ersteBuchstaben(woerter.get(0)) : anfangsbuchstaben(woerter);
        return vorne + "-" + (zahl == null ? "1" : zahl);
    }

    /** Erster Buchstabe groß, die nächsten klein, höchstens 3. */
    private static String ersteBuchstaben(String wort) {
        int[] zeichen = wort.codePoints().limit(MAX_BUCHSTABEN_EINES).toArray();
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < zeichen.length; i++) {
            text.appendCodePoint(i == 0 ? Character.toUpperCase(zeichen[i]) : Character.toLowerCase(zeichen[i]));
        }
        return text.toString();
    }

    private static String anfangsbuchstaben(List<String> woerter) {
        StringBuilder text = new StringBuilder();
        woerter.stream().limit(MAX_ANFANGSBUCHSTABEN).forEach(w -> text.appendCodePoint(Character.toUpperCase(w.codePointAt(0))));
        return text.toString();
    }

    /** Das Zeichen für das n-te gleiche Kürzel: 2 = b, 3 = c, ... 26 = z, danach z2, z3. */
    private static String zusatz(int nummer) {
        return nummer <= 26 ? String.valueOf((char) ('a' + nummer - 1)) : "z" + (nummer - 25);
    }

    private static String schluessel(String kuerzel) {
        return kuerzel.toLowerCase(Locale.ROOT);
    }
}
