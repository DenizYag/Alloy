package de.studienplaner.service;

import de.studienplaner.service.KlausurTerminImportService.ModulWahl;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ordnet einem importierten Kalendertermin ein Modul zu (rein, ohne JavaFX und Spring; Block C2, F7). Reihenfolge, der erste EINDEUTIGE Treffer gewinnt; passen
 * auf einer Stufe mehrere Module, wird nie geraten (mehrdeutig, keine Vorauswahl):
 * <ol>
 *   <li>eine gelernte Regel (Kategorie vor Titelkern);</li>
 *   <li>ein Kürzel als ganzes Wort in Titel oder Kategorie (eigenes Kürzel, sein letzter Teil nach "-" wie "SE1" aus "InfB-SE1", oder der Name bis 5 Zeichen,
 *       der nach {@link ModulKuerzel} das Kürzel ist);</li>
 *   <li>der normalisierte Modulname als ganze Wörter im Titelkern oder in der Kategorie, oder umgekehrt;</li>
 *   <li>das Buchstabenpräfix eines Kurscodes ("ABC2627" gibt "abc") gegen das Kürzel.</li>
 * </ol>
 * Die Kategorie kommt aus CATEGORIES und wird nur hier benutzt, nie angezeigt und nie geloggt.
 */
public final class ModulErkennung {

    private ModulErkennung() {
    }

    /** Woher die Zuordnung einer Zeile stammt (Tooltip "Automatisch zugeordnet (…)"). */
    public enum Herkunft { KEINE, BESTAND, REGEL, KUERZEL, NAME, KURSCODE, GEWAEHLT, GELERNT }

    public record Treffer(Long modulId, boolean mehrdeutig, Herkunft herkunft) {
        static final Treffer KEINER = new Treffer(null, false, Herkunft.KEINE);
    }

    /** Eine gelernte Regel: Quelle (STINE/MOODLE), Art (KATEGORIE/TITELKERN), Schlüssel, Modul. */
    public record Regel(String quelle, String art, String schluessel, Long modulId) {
    }

    public static final String KATEGORIE = "KATEGORIE";
    public static final String TITELKERN = "TITELKERN";
    public static final int MAX_KATEGORIE = 40;
    private static final int MAX_KERN = 80;

    /** Füllwörter (nach der Umlaut-Umschrift): Art der Veranstaltung und Moodle-Wörter; zählen nie zum Kern. */
    private static final Set<String> FUELLWOERTER = Set.of("vorlesung", "uebung", "ubung", "seminar", "tutorium", "mit", "integrierter", "integrierte",
            "beginnt", "endet", "closes", "opens", "schliesst", "oeffnet", "abgabe", "due", "faellig");
    private static final Map<String, String> ROEMISCH = Map.of("i", "1", "ii", "2", "iii", "3", "iv", "4");
    private static final Pattern KLAMMER = Pattern.compile("\\([^)]*\\)");
    private static final Pattern ZUSATZ = Pattern.compile("\\s+-\\s+\\S{1,4}\\s*$");
    private static final Pattern SEMESTER = Pattern.compile("\\b(ws|wise|ss|sose|wintersemester|sommersemester)\\s*\\d{2,4}(\\s*/\\s*\\d{2,4})?\\b");
    private static final Pattern PUNKTNUMMER = Pattern.compile("\\b\\d+(\\.\\d+)+\\b");
    private static final Pattern KURSCODE = Pattern.compile("^([a-z]{2,})\\d{2,}$");

    // ---------- Normalisierung ----------

    private static String umschrift(String text) {
        return text.toLowerCase(Locale.GERMAN).replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss");
    }

    /** Wörter ohne Satzzeichen (Umlaute umgeschrieben, klein); nichts entfernt. */
    static List<String> woerter(String text) {
        List<String> w = new ArrayList<>();
        if (text != null) {
            for (String t : umschrift(text).split("[^\\p{L}\\p{N}]+")) {
                if (!t.isEmpty()) {
                    w.add(t);
                }
            }
        }
        return w;
    }

    /**
     * Der Kern eines Titels oder Namens: klein, Umlaute umgeschrieben, ohne Klammerzusatz ("(… BSc)"), ohne kurzen Zusatz nach " - " ("- Z2"), ohne Semester
     * ("WS 26/27"), ohne Nummern mit Punkt ("4.1"), ohne Satzzeichen, römische Ziffern I bis IV als Zahl, ohne Füllwörter. Wörter durch ein Leerzeichen getrennt.
     */
    public static String kern(String text) {
        if (text == null) {
            return "";
        }
        String t = umschrift(text);
        t = KLAMMER.matcher(t).replaceAll(" ");
        t = ZUSATZ.matcher(t).replaceAll(" ");
        t = SEMESTER.matcher(t).replaceAll(" ");
        t = PUNKTNUMMER.matcher(t).replaceAll(" ");
        List<String> aus = new ArrayList<>();
        for (String w : woerter(t)) {
            String z = ROEMISCH.getOrDefault(w, w);
            if (!FUELLWOERTER.contains(z)) {
                aus.add(z);
            }
        }
        return String.join(" ", aus);
    }

    /** Der Titelkern als Schlüssel einer Regel; null, wenn er weniger als 3 Buchstaben hat (zu allgemein zum Lernen). */
    public static String titelSchluessel(String titel) {
        String k = kern(titel);
        if (k.replaceAll("[^\\p{L}]", "").length() < 3) {
            return null;
        }
        return k.length() <= MAX_KERN ? k : k.substring(0, MAX_KERN).strip();
    }

    /** Die Kategorie zum Vergleich (klein, Leerzeichen zusammengefasst); null, wenn leer oder länger als 40 Zeichen. */
    static String kategorieNormal(String kategorie) {
        if (kategorie == null) {
            return null;
        }
        String k = kategorie.strip().replaceAll("\\s+", " ").toLowerCase(Locale.GERMAN);
        return k.isEmpty() || k.length() > MAX_KATEGORIE ? null : k;
    }

    /**
     * Die Kategorie als Schlüssel einer Regel: nur ihr Hash ("k:" und 16 Zeichen), nie der Text. So steht selbst dann kein Name in der Datenbank, wenn eine
     * Kategorie einen enthält; der Abgleich braucht nur Gleichheit. null, wenn leer oder länger als 40 Zeichen (dann nie eine Regel).
     */
    public static String kategorieSchluessel(String kategorie) {
        String k = kategorieNormal(kategorie);
        return k == null ? null : "k:" + IcsVorschau.hash(k);
    }

    /** Der Schlüssel, unter dem eine Wahl gelernt wird: Kategorie zuerst, sonst Titelkern; null = nicht lernbar. */
    public static Regel lernSchluessel(String quelle, String titel, String kategorie) {
        String k = kategorieSchluessel(kategorie);
        if (k != null) {
            return new Regel(quelle, KATEGORIE, k, null);
        }
        String t = titelSchluessel(titel);
        return t == null ? null : new Regel(quelle, TITELKERN, t, null);
    }

    // ---------- Abgleich ----------

    /** Die Kürzel eines Moduls als kompakte Wörter (klein, ohne Zeichen): eigenes Kürzel, sein letzter Teil nach "-", der Name bis 5 Zeichen. */
    static Set<String> kuerzel(ModulWahl m) {
        Set<String> k = new LinkedHashSet<>();
        if (m.kuerzel() != null && !m.kuerzel().isBlank()) {
            String eigenes = String.join("", woerter(m.kuerzel()));
            k.add(eigenes);
            String[] teile = m.kuerzel().strip().split("-");
            if (teile.length > 1) {
                k.add(String.join("", woerter(teile[teile.length - 1])));
            }
        }
        if (m.name() != null && m.name().replaceAll("\\s", "").length() <= 5) {
            k.add(String.join("", woerter(m.name())));
        }
        k.removeIf(x -> x.length() < 3 || !x.matches(".*\\p{L}.*")); // zwei Zeichen sind zu kurz zum Raten
        return k;
    }

    /** Kommt das Kürzel als ganzes Wort vor (auch über zwei Wörter: "SE 1" = "se1")? */
    private static boolean alsWort(List<String> woerter, String kuerzel) {
        for (int i = 0; i < woerter.size(); i++) {
            if (woerter.get(i).equals(kuerzel) || i + 1 < woerter.size() && (woerter.get(i) + woerter.get(i + 1)).equals(kuerzel)) {
                return true;
            }
        }
        return false;
    }

    /** Steht {@code teil} als ganze Wörter in {@code ganz}? */
    private static boolean enthaeltWoerter(String ganz, String teil) {
        return !teil.isEmpty() && (" " + ganz + " ").contains(" " + teil + " ");
    }

    /**
     * Das Modul zu einem Termin.
     *
     * @param quelle    STINE oder MOODLE (gelernte Regeln gelten je Quelle)
     * @param kategorie aus CATEGORIES, darf null sein
     * @param module    die wählbaren Module; Regeln auf ein anderes Modul (gelöscht, bestanden) werden ignoriert
     */
    public static Treffer erkennen(String quelle, String titel, String kategorie, List<ModulWahl> module, List<Regel> regeln) {
        Set<Long> ids = new LinkedHashSet<>();
        module.forEach(m -> ids.add(m.id()));
        // 1 gelernte Regel: Kategorie vor Titelkern
        String kat = kategorieSchluessel(kategorie);
        String kern = titelSchluessel(titel);
        for (String art : List.of(KATEGORIE, TITELKERN)) {
            String schluessel = KATEGORIE.equals(art) ? kat : kern;
            if (schluessel == null) {
                continue;
            }
            for (Regel r : regeln) {
                if (r.quelle().equals(quelle) && r.art().equals(art) && r.schluessel().equals(schluessel) && ids.contains(r.modulId())) {
                    return new Treffer(r.modulId(), false, Herkunft.REGEL);
                }
            }
        }
        // 2 Kürzel als ganzes Wort
        List<String> titelWoerter = woerter(titel);
        List<String> katWoerter = woerter(kategorie);
        Set<Long> treffer = new LinkedHashSet<>();
        for (ModulWahl m : module) {
            for (String k : kuerzel(m)) {
                if (alsWort(titelWoerter, k) || alsWort(katWoerter, k)) {
                    treffer.add(m.id());
                }
            }
        }
        Treffer t = auswerten(treffer, Herkunft.KUERZEL);
        if (t != null) {
            return t;
        }
        // 3 Name im Titelkern oder in der Kategorie, oder umgekehrt (ganze Wörter, mindestens 4 Zeichen)
        String titelKern = kern(titel);
        String katKern = kern(kategorie);
        for (ModulWahl m : module) {
            String name = kern(m.name());
            if (name.replace(" ", "").length() < 4) {
                continue;
            }
            boolean passt = enthaeltWoerter(titelKern, name) || enthaeltWoerter(katKern, name)
                    || titelKern.replace(" ", "").length() >= 4 && enthaeltWoerter(name, titelKern);
            if (passt) {
                treffer.add(m.id());
            }
        }
        t = auswerten(treffer, Herkunft.NAME);
        if (t != null) {
            return t;
        }
        // 4 Buchstabenpräfix eines Kurscodes gegen das Kürzel
        String code = kategorie == null ? "" : String.join("", woerter(kategorie));
        Matcher c = KURSCODE.matcher(code);
        if (c.matches()) {
            for (ModulWahl m : module) {
                if (kuerzel(m).contains(c.group(1))) {
                    treffer.add(m.id());
                }
            }
        }
        t = auswerten(treffer, Herkunft.KURSCODE);
        return t != null ? t : Treffer.KEINER;
    }

    /** Ein Treffer = eindeutig; mehrere = mehrdeutig (Ende, nie raten); keiner = null (nächste Stufe). */
    private static Treffer auswerten(Set<Long> treffer, Herkunft herkunft) {
        if (treffer.size() == 1) {
            return new Treffer(treffer.iterator().next(), false, herkunft);
        }
        return treffer.size() > 1 ? new Treffer(null, true, herkunft) : null;
    }
}
