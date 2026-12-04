package de.studienplaner.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Der Kalorien-Tracker (rein, ohne JavaFX und Spring): Einträge je Tag, Summen, Tagesziel aus Gesamtumsatz und Ziel, Vorlagen aus häufigen
 * Einträgen. 1 kg Körpergewicht entspricht etwa 7700 kcal; mehr als 1 % des Gewichts je Woche abzunehmen gilt als zu schnell (Hinweis).
 */
public final class Ernaehrung {

    public static final int KCAL_JE_KG = 7700;
    public static final int KCAL_MAX = 10_000;
    /** Unter diesem Tagesziel gibt es einen Hinweis (zu wenig für die meisten Erwachsenen ohne ärztliche Begleitung). */
    public static final int KCAL_UNTERGRENZE = 1500;

    public enum Ziel {
        ABNEHMEN(Sprache.t("Abnehmen", "Lose weight")), HALTEN(Sprache.t("Halten", "Maintain")), ZUNEHMEN(Sprache.t("Zunehmen", "Gain weight"));

        private final String text;

        Ziel(String text) {
            this.text = text;
        }

        public String text() {
            return text;
        }
    }

    /** Ein gegessener Eintrag; Makros optional (null = nicht angegeben). */
    public record Eintrag(Long id, LocalDate datum, String name, int kcal, Double eiweiss, Double kohlenhydrate, Double fett) { }

    /** Summen eines Tages. */
    public record Tag(LocalDate datum, int kcal, double eiweiss, double kohlenhydrate, double fett) { }

    /** Eine Vorlage aus früheren Einträgen (zuletzt verwendete Werte). */
    public record Vorlage(String name, int kcal, Double eiweiss, Double kohlenhydrate, Double fett, int anzahl) { }

    private Ernaehrung() {
    }

    public static Optional<String> fehler(String name, Integer kcal) {
        if (name == null || name.isBlank()) {
            return Optional.of(Sprache.t("Gib an, was du gegessen hast.", "Enter what you ate."));
        }
        if (kcal == null) {
            return Optional.of(Sprache.t("Gib die Kalorien an.", "Enter the calories."));
        }
        if (kcal < 0 || kcal > KCAL_MAX) {
            return Optional.of(Sprache.t("Die Kalorien liegen zwischen 0 und " + KCAL_MAX + ".", "The calories are between 0 and " + KCAL_MAX + "."));
        }
        return Optional.empty();
    }

    /** Summen je Tag, aufsteigend. */
    public static List<Tag> tage(List<Eintrag> eintraege) {
        Map<LocalDate, double[]> summe = new TreeMap<>();
        for (Eintrag e : eintraege) {
            double[] s = summe.computeIfAbsent(e.datum(), d -> new double[4]);
            s[0] += e.kcal();
            s[1] += e.eiweiss() == null ? 0 : e.eiweiss();
            s[2] += e.kohlenhydrate() == null ? 0 : e.kohlenhydrate();
            s[3] += e.fett() == null ? 0 : e.fett();
        }
        List<Tag> tage = new ArrayList<>();
        summe.forEach((d, s) -> tage.add(new Tag(d, (int) Math.round(s[0]), s[1], s[2], s[3])));
        return tage;
    }

    /**
     * Das Tagesziel: Gesamtumsatz minus (oder plus) dem Defizit für {@code kgJeWoche}. Halten = Gesamtumsatz.
     */
    public static int tagesziel(int gesamtumsatz, Ziel ziel, double kgJeWoche) {
        int differenz = (int) Math.round(Math.abs(kgJeWoche) * KCAL_JE_KG / 7);
        return switch (ziel) {
            case ABNEHMEN -> gesamtumsatz - differenz;
            case ZUNEHMEN -> gesamtumsatz + differenz;
            case HALTEN -> gesamtumsatz;
        };
    }

    /** Hinweis zum Ziel (zu schnell, zu wenig); leer, wenn alles im üblichen Bereich liegt. */
    public static Optional<String> zielHinweis(Ziel ziel, double kgJeWoche, double kg, int tagesziel) {
        if (ziel == Ziel.ABNEHMEN && kg > 0 && kgJeWoche > kg * 0.01) {
            return Optional.of(Sprache.t("Mehr als 1 % des Körpergewichts je Woche ist schnell; Muskeln gehen dabei leichter verloren.",
                    "More than 1 % of body weight per week is fast; muscle is lost more easily."));
        }
        if (ziel == Ziel.ZUNEHMEN && kgJeWoche > 0.5) {
            return Optional.of(Sprache.t("Mehr als 0,5 kg je Woche zuzunehmen bringt vor allem Fett.", "Gaining more than 0.5 kg per week mostly adds fat."));
        }
        if (tagesziel < KCAL_UNTERGRENZE) {
            return Optional.of(Sprache.t("Unter " + KCAL_UNTERGRENZE + " kcal am Tag ist sehr wenig; nimm dir ein langsameres Ziel.",
                    "Below " + KCAL_UNTERGRENZE + " kcal a day is very little; choose a slower goal."));
        }
        return Optional.empty();
    }

    /** Die häufigsten Einträge als Vorlagen (Name ohne Groß/Klein), mit den zuletzt verwendeten Werten; höchstens {@code anzahl}. */
    public static List<Vorlage> vorlagen(List<Eintrag> eintraege, int anzahl) {
        Map<String, List<Eintrag>> je = new LinkedHashMap<>();
        eintraege.stream().sorted(Comparator.comparing(Eintrag::datum).thenComparing(e -> e.id() == null ? 0 : e.id()))
                .forEach(e -> je.computeIfAbsent(e.name().strip().toLowerCase(Locale.GERMAN), k -> new ArrayList<>()).add(e));
        return je.values().stream().map(l -> {
            Eintrag letzter = l.get(l.size() - 1);
            return new Vorlage(letzter.name().strip(), letzter.kcal(), letzter.eiweiss(), letzter.kohlenhydrate(), letzter.fett(), l.size());
        }).sorted(Comparator.comparingInt(Vorlage::anzahl).reversed().thenComparing(Vorlage::name)).limit(anzahl).toList();
    }

    /** P6: Schnitt der kcal über die Tage mit Einträgen in den sieben Tagen bis {@code tag} (gerundet); 0 = keine Einträge. */
    public static int schnitt7(List<Tag> tage, LocalDate tag) {
        return (int) Math.round(tage.stream().filter(t -> t.datum().isAfter(tag.minusDays(7)) && !t.datum().isAfter(tag))
                .mapToInt(Tag::kcal).average().orElse(0));
    }

    /** Die Bilanz eines Tages gegen das Ziel: positiv = mehr gegessen als geplant. */
    public static int bilanz(Tag tag, int tagesziel) {
        return tag.kcal() - tagesziel;
    }

    /** Ziel als Text für die Einstellung („ABNEHMEN|0.5“) und zurück. */
    public static String alsText(Ziel ziel, double kgJeWoche) {
        return ziel.name() + "|" + kgJeWoche;
    }

    public static Optional<Map.Entry<Ziel, Double>> ausText(String text) {
        try {
            String[] t = text.split("\\|");
            return Optional.of(Map.entry(Ziel.valueOf(t[0]), Double.parseDouble(t[1])));
        } catch (RuntimeException kaputt) {
            return Optional.empty();
        }
    }
}
