package de.studienplaner.service;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Gelernte Kategorien (rein, ohne JavaFX und Spring): Gibt man einer Buchung eine Kategorie, merkt sich die App eine Regel mit dieser Kategorie.
 * Seit Runde 6 gibt es Regeln in vier Stufen; die genauere schlägt immer die allgemeinere:
 * <ol>
 *   <li>ähnlicher Empfänger: gleiches erstes Wort mit mindestens vier Buchstaben („rewe city“ zu „rewe markt“) oder ein gemerkter Empfänger
 *   steht als ganze Wörter im Text („… paypal netflix international …“ zu „netflix international“),</li>
 *   <li>gleicher Empfänger ({@link FinanzMuster#schluessel}, Schlüssel ohne Zeichen davor),</li>
 *   <li>gleicher Empfänger und gleicher Zweck (Schlüssel „#empfänger|zweck“),</li>
 *   <li>genau dieser Buchungstext ohne Nummern (Schlüssel „=text“).</li>
 * </ol>
 * Innerhalb einer Stufe gewinnt der längste Schlüssel. Ändert man eine Kategorie, die die App von einer Regel hatte, entsteht eine neue Regel eine
 * Stufe genauer als die, die gegriffen hat ({@link #neueStufe}); so wird es mit jeder Korrektur genauer, und die übrigen Buchungen bleiben.
 */
public final class FinanzKategorien {

    /** So lang darf ein erstes Wort mindestens sein, damit es allein als Ähnlichkeit zählt (sonst passt „db“ zu allem). */
    static final int WORT_MIN = 4;
    /** Die Regel-Schlüssel sind höchstens so lang (Spalte finanz_regel.schluessel). */
    static final int SCHLUESSEL_MAX = 120;

    public static final int AEHNLICH = 1;
    public static final int EMPFAENGER = 2;
    public static final int MIT_ZWECK = 3;
    public static final int GENAU = 4;

    /** Runde 9: Geld zwischen eigenen Konten (Girokonto, gemeinsames Konto, Konto einer Person aus dem Haushalt in der App). */
    public static final String UMBUCHUNG = "Umbuchung";
    /** Runde 9: Sparplan-Raten und Überweisungen ins eigene Depot oder Tagesgeld; im Vermögensaufbau „gespart“. */
    public static final String SPAREN = "Sparen";

    /**
     * Runde 9, die eine Regel „zählt diese Buchung?“: Umbuchungen und Sparen sind kein Einkommen und keine Ausgabe. Sie bleiben in der Liste
     * sichtbar, zählen aber nirgends mit (Einnahmen, Ausgaben, Saldo, Sparquote, Auswertung, Diagramme, Fixkosten, größte Ausgaben, Steuern,
     * Vermögens-Hinweise). Jede Rechnung ruft diese Methode auf.
     */
    public static boolean zaehlt(String kategorie) {
        return !(UMBUCHUNG.equalsIgnoreCase(kategorie) || SPAREN.equalsIgnoreCase(kategorie));
    }

    public static boolean zaehlt(LebenRechnung.Buchung b) {
        return zaehlt(b.rubrik());
    }

    /** Welche Regel greift: ihr Schlüssel, ihre Kategorie und die Stufe (1 bis 4). */
    public record Treffer(String schluessel, String kategorie, int stufe) { }

    private FinanzKategorien() {
    }

    /** Die gelernte Kategorie für einen Buchungstext; leer, wenn nichts passt. {@code regeln}: Regel-Schlüssel → Kategorie. */
    public static Optional<String> vorschlag(String text, Map<String, String> regeln) {
        return treffer(text, regeln).map(Treffer::kategorie);
    }

    /** Die genaueste Regel, die für den Text greift. */
    public static Optional<Treffer> treffer(String text, Map<String, String> regeln) {
        String schluessel = FinanzMuster.schluessel(text);
        if (schluessel.isEmpty() || regeln.isEmpty()) {
            return Optional.empty();
        }
        for (int stufe = GENAU; stufe >= EMPFAENGER; stufe--) {
            Optional<String> k = regelSchluessel(text, stufe);
            if (k.isPresent() && regeln.containsKey(k.get())) {
                return Optional.of(new Treffer(k.get(), regeln.get(k.get()), stufe));
            }
        }
        String erstes = schluessel.split(" ")[0];
        String woerter = " " + String.join(" ", (text == null ? "" : text).toLowerCase(Locale.GERMAN).split("[^\\p{L}0-9]+")) + " ";
        String bester = null;
        for (String r : regeln.keySet()) {
            if (r.startsWith("#") || r.startsWith("=")) {
                continue; // genauere Regeln gelten nur genau
            }
            boolean gleichesWort = erstes.length() >= WORT_MIN && r.split(" ")[0].equals(erstes);
            boolean imText = r.length() >= WORT_MIN && woerter.contains(" " + r + " ");
            if ((gleichesWort || imText) && (bester == null || r.length() > bester.length())) {
                bester = r;
            }
        }
        return Optional.ofNullable(bester).map(r -> new Treffer(r, regeln.get(r), AEHNLICH));
    }

    /**
     * Der Schlüssel einer Regel der Stufe {@code stufe} für diesen Text; leer, wenn die Stufe für den Text nichts Eigenes hat (ohne Zweck gibt es
     * keine Stufe 3) oder der Text keinen Empfänger hat.
     */
    public static Optional<String> regelSchluessel(String text, int stufe) {
        String empfaenger = FinanzMuster.schluessel(text);
        if (empfaenger.isEmpty()) {
            return Optional.empty();
        }
        return switch (stufe) {
            case EMPFAENGER -> Optional.of(empfaenger);
            case MIT_ZWECK -> {
                String zweck = FinanzMuster.zweck(text).toLowerCase(Locale.GERMAN);
                yield zweck.isEmpty() ? Optional.empty() : Optional.of(kuerzen("#" + empfaenger + "|" + zweck));
            }
            case GENAU -> Optional.of(kuerzen("=" + String.join(" ", text.toLowerCase(Locale.GERMAN).replaceAll("[0-9]", " ")
                    .split("[^\\p{L}]+")).strip()));
            default -> Optional.empty();
        };
    }

    /**
     * Die Stufe der neuen Regel, wenn man einer Buchung eine Kategorie gibt: ohne passende Regel oder bei einer nur ähnlichen die Stufe
     * „gleicher Empfänger“; hat eine Regel mit einer anderen Kategorie gegriffen, eine Stufe genauer (höchstens „genau dieser Text“); hat eine
     * Regel mit derselben Kategorie gegriffen, ihre Stufe (sie wird bestätigt). Gibt es die Stufe für den Text nicht, die nächste genauere.
     */
    public static int neueStufe(String text, Map<String, String> regeln, String kategorie) {
        Optional<Treffer> t = treffer(text, regeln);
        int stufe = t.isEmpty() || t.get().stufe() == AEHNLICH ? EMPFAENGER
                : t.get().kategorie().equals(kategorie) ? t.get().stufe() : Math.min(GENAU, t.get().stufe() + 1);
        while (stufe < GENAU && regelSchluessel(text, stufe).isEmpty()) {
            stufe++;
        }
        return stufe;
    }

    private static String kuerzen(String s) {
        return s.length() > SCHLUESSEL_MAX ? s.substring(0, SCHLUESSEL_MAX) : s;
    }

    /** Leerer oder zu langer Name: Fehlertext; sonst leer. */
    public static Optional<String> fehler(String kategorie) {
        String k = kategorie == null ? "" : kategorie.strip();
        if (k.isEmpty()) {
            return Optional.of(Sprache.t("Gib der Kategorie einen Namen.", "Give the category a name."));
        }
        return k.length() > 60 ? Optional.of(Sprache.t("Der Name der Kategorie ist zu lang (höchstens 60 Zeichen).",
                "The category name is too long (at most 60 characters).")) : Optional.empty();
    }

    /** Runde 7: so viele verschiedene ruhige Farben gibt es (CSS {@code kategorie-farbe-0} bis {@code -29}). */
    public static final int FARBEN = 30;

    /**
     * Runde 7: Jede Kategorie bekommt eine eigene Farbe, keine zwei dieselbe (bis {@link #FARBEN} Kategorien; vorher acht Farben nach dem Namen,
     * da teilten sich Kategorien eine Farbe). Reihenfolge: erst die Standard-Kategorien, dann die eigenen in der Reihenfolge ihrer ersten
     * Benutzung. Eine neue Kategorie nimmt die nächste freie Farbe; die der anderen bleibt. Schlüssel: Name klein geschrieben.
     */
    public static java.util.Map<String, Integer> farben(java.util.List<String> standard, java.util.List<String> eigeneNachErsterBenutzung) {
        java.util.Map<String, Integer> farben = new java.util.LinkedHashMap<>();
        java.util.stream.Stream.concat(standard.stream(), eigeneNachErsterBenutzung.stream())
                .filter(k -> k != null && !k.isBlank())
                .forEach(k -> farben.putIfAbsent(k.strip().toLowerCase(Locale.GERMAN), farben.size() % FARBEN));
        return farben;
    }

    /** Die Farbe einer Kategorie aus {@link #farben}; eine noch unbekannte (wird gerade getippt) bekommt die nächste freie. */
    public static int farbe(java.util.Map<String, Integer> farben, String kategorie) {
        String k = kategorie == null ? "" : kategorie.strip().toLowerCase(Locale.GERMAN);
        return farben.getOrDefault(k, farben.size() % FARBEN);
    }
}
