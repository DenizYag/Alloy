package de.studienplaner.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Phase 2 (9): die Suche der Schnellsuche (Strg + K), rein (ohne Spring und JavaFX). Normalisiert Anfrage und Text gleich (klein,
 * Umlaute als ae/oe/ue, ß als ss, Akzente weg, Leerraum zusammengefasst) und ordnet: Text beginnt mit der Anfrage vor Wortanfang vor
 * irgendwo in der Mitte; bei Gleichstand die Art (Reihenfolge von {@link Art}) und der kürzere Titel. Höchstens {@link #HOECHSTENS}
 * Treffer, danach nach Art gruppiert (die beste Gruppe zuerst).
 */
public final class Schnellsuche {

    /** Mehr Treffer zeigt die Liste nicht. */
    public static final int HOECHSTENS = 12;

    private Schnellsuche() {
    }

    /** Was ein Treffer ist; die Reihenfolge ist die der Gruppen bei gleichem Rang. Das Symbol ist ein Bild-Pfad aus {@link MenueSymbol}. */
    public enum Art {
        SEITE("Seiten", MenueSymbol.BEREICHE),
        MODUL("Module", MenueSymbol.MODULE),
        TERMIN("Kalender", MenueSymbol.KALENDER),
        TODO("To-dos", MenueSymbol.NOTIZEN),
        NOTIZ("Notizen", MenueSymbol.NOTIZEN),
        JOB("Job-Profile", MenueSymbol.JOB),
        BUCHUNG("Finanzen", MenueSymbol.LEBEN),
        KARTE("Karteikarten", MenueSymbol.LERNEN),
        ZIEL("Ziele", MenueSymbol.ZIELE),
        BEWERBUNG("Bewerbungen", MenueSymbol.JOB),
        WUNSCH("Wunschliste", MenueSymbol.LEBEN),
        VERTRAG("Verträge", MenueSymbol.LEBEN);

        private final String gruppe;
        private final MenueSymbol symbol;

        Art(String gruppe, MenueSymbol symbol) {
            this.gruppe = gruppe;
            this.symbol = symbol;
        }

        public String gruppe() {
            return gruppe;
        }

        public MenueSymbol symbol() {
            return symbol;
        }
    }

    /**
     * Ein durchsuchbarer Eintrag.
     *
     * @param titel   was die Liste zeigt und worin gesucht wird
     * @param zusatz  grauer Zusatz in der Liste (Kürzel, Datum); wird mit durchsucht; kann leer sein
     * @param ziel    wohin die Wahl führt
     * @param kontext was die Seite dazu bekommt (Modul-Nummer, Tag); kann null sein
     */
    public record Eintrag(Art art, String titel, String zusatz, Navigationsziel ziel, Object kontext) {
    }

    /** Die Treffer in der Reihenfolge der Anzeige (gruppiert); leer bei leerer Anfrage. */
    public static List<Eintrag> suche(List<Eintrag> alle, String anfrage) {
        String gesucht = normal(anfrage);
        if (gesucht.isEmpty()) {
            return List.of();
        }
        record Treffer(Eintrag eintrag, int rang) { }
        List<Treffer> treffer = new ArrayList<>();
        for (Eintrag e : alle) {
            int rang = Math.min(rang(normal(e.titel()), gesucht), rang(normal(e.zusatz()), gesucht) + 1); // Zusatz zählt etwas weniger
            if (rang < KEIN) {
                treffer.add(new Treffer(e, rang));
            }
        }
        treffer.sort(Comparator.comparingInt(Treffer::rang).thenComparing(t -> t.eintrag().art())
                .thenComparingInt(t -> t.eintrag().titel() == null ? 0 : t.eintrag().titel().length())
                .thenComparing(t -> normal(t.eintrag().titel())));
        List<Treffer> beste = treffer.subList(0, Math.min(HOECHSTENS, treffer.size()));
        // gruppieren: die Gruppen in der Reihenfolge ihres besten Treffers, innen nach Rang
        List<Art> folge = beste.stream().map(t -> t.eintrag().art()).distinct().toList();
        return beste.stream().sorted(Comparator.comparingInt(t -> folge.indexOf(t.eintrag().art()))).map(Treffer::eintrag).toList();
    }

    private static final int KEIN = 10;

    /** 0 = beginnt mit, 2 = ein Wort beginnt mit, 4 = irgendwo; {@link #KEIN} = kein Treffer. */
    static int rang(String text, String gesucht) {
        if (text.isEmpty()) {
            return KEIN;
        }
        if (text.startsWith(gesucht)) {
            return 0;
        }
        if (text.contains(" " + gesucht) || text.contains("-" + gesucht)) {
            return 2;
        }
        return text.contains(gesucht) ? 4 : KEIN;
    }

    /** Klein, ä → ae, ö → oe, ü → ue, ß → ss, ohne Akzente, Leerraum zusammengefasst; null wird leer. */
    public static String normal(String text) {
        if (text == null) {
            return "";
        }
        String klein = text.toLowerCase(Locale.GERMAN).replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss");
        String ohneAkzent = Normalizer.normalize(klein, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return ohneAkzent.strip().replaceAll("\\s+", " ");
    }
}
