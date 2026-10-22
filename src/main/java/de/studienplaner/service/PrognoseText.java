package de.studienplaner.service;

import de.studienplaner.model.Wertung;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Alle Texte der Seite Prognose in Klartext (rein, getestet). Begriffe: "Note" ist die Notenstufe (1,7), "Durchschnitt" die Zahl
 * mit zwei Nachkommastellen (1,76), "CP" wie im Rest der App. Fachwörter (Faktor) stehen nur im Popover "So wird gerechnet".
 */
public final class PrognoseText {

    private PrognoseText() {
    }

    // Farbklassen (siehe studienplaner.css): Farbe und Zeichen (✓ ✕ ▲ ▼) gehören immer zusammen.
    public static final String KLASSE_GUT = "prognose-gut";
    public static final String KLASSE_SCHLECHT = "prognose-schlecht";
    public static final String KLASSE_NEUTRAL = "prognose-neutral";

    // ---------- Zahlen ----------

    /** "1,76": der Durchschnitt mit zwei Stellen und Komma. */
    public static String durchschnitt(BigDecimal zahl) {
        return String.format(Locale.GERMANY, "%.2f", zahl);
    }

    /** "1,7": eine Stelle mit Komma (Note, Notenstufe). */
    public static String stufe(BigDecimal stufe) {
        return String.format(Locale.GERMANY, "%.1f", stufe);
    }

    /** "1,7" für einen Durchschnitt: die Note, die zählt. */
    public static String note(BigDecimal durchschnitt) {
        return stufe(Notenrechnung.stufe(durchschnitt));
    }

    /** "gut"; leer bei einem Durchschnitt über 4,00 (kein Prädikat). */
    public static String praedikat(BigDecimal durchschnitt) {
        String wort = Notenrechnung.praedikat(durchschnitt);
        return wort == null ? "" : wort;
    }

    public static String cp(int cp) {
        return cp + " CP";
    }

    // ---------- Notenkarte ----------

    /** Kleine graue Zeile unter der Note: "Durchschnitt 1,76 · aus 2 benoteten Modulen (12 CP)". */
    public static String kartenzeile(BigDecimal durchschnitt, int module, int cp) {
        String aus = module == 1 ? "aus 1 benotetem Modul" : "aus " + module + " benoteten Modulen";
        return "Durchschnitt " + durchschnitt(durchschnitt) + " · " + aus + " (" + cp + " CP)";
    }

    /** Leerzustand der Notenkarte. */
    public static final String KEINE_NOTE = "Sobald ein Modul bestanden und benotet ist, erscheint hier deine Gesamtnote.";

    /** Kleine graue Zeile in der Karte (ohne ⓘ), wenn Module fehlen. */
    public static String fehlendeCp(int cp) {
        return "Noch nicht angelegt: " + cp + " CP. Sie sind in der Rechnung nicht enthalten.";
    }

    public static String startwert(int cp) {
        return cp + " CP ohne Modul in der App haben keine Note und zählen hier nicht.";
    }

    public static final String MASTER_HINWEIS = "Die Regeln gelten für den B.Sc. Wirtschaftsinformatik.";

    /** Σ(CP mal Faktor) aller angelegten Module; der Faktor kommt aus {@link Wertung}. */
    public static int gewichtssumme(PrognoseDaten d) {
        return d.lpNormal() * Wertung.NORMAL.getFaktor() + d.lpVierfach() * Wertung.VIERFACH.getFaktor();
    }

    // Das Popover "So wird gerechnet ›": höchstens vier kurze Sätze, die Technik nur hier.
    public static final String RECHNEN_LINK = "So wird gerechnet ›";
    public static final List<String> RECHNEN_ZEILEN = List.of(
            "Jedes Modul zählt mit seinen CP.",
            "Module mit Wertung „vierfach“ zählen vierfach, mit „zählt nicht“ gar nicht (siehe Reiter Wertungen).",
            "Vom Durchschnitt zählen nur zwei Nachkommastellen, der Rest wird abgeschnitten (1,1599 wird 1,15).",
            "Danach gilt die Notenstufe (bis 1,15 → 1,0; bis 1,50 → 1,3 …).");

    /** Die eine graue Zeile unten im Popover: CP je Wertung, Gewichtssumme und die Hinweise (Startwert, Master). */
    public static String rechnenZahlen(PrognoseDaten d) {
        StringBuilder text = new StringBuilder("Deine Module: " + Wertung.NORMAL.getKurzname() + " " + d.lpNormal() + " CP, "
                + Wertung.VIERFACH.getKurzname() + " " + d.lpVierfach() + " CP, " + Wertung.OHNE.getKurzname() + " "
                + d.lpOhne() + " CP. Summe aus CP mal Faktor: " + gewichtssumme(d) + ".");
        d.hinweise().forEach(hinweis -> text.append(" ").append(hinweis));
        return text.toString();
    }

    // ---------- Reiter Zielnote ----------

    public static final String ZIEL_FRAGE = "Welche Gesamtnote möchtest du am Ende erreichen?";
    public static final String ZIEL_PLATZHALTER = "Wähle eine Zielnote";
    public static final String ZIEL_TIPP = "Die Rechnung gilt für die angelegten Module.";

    /** Die Antwort des Zielrechners: ein Satz, die Antwort zuerst, mit Zeichen (✓ sicher, ✕ nicht erreichbar). */
    public static String antwort(Notenrechnung.Ziel ziel, BigDecimal zielStufe) {
        return switch (ziel.art()) {
            case SICHER -> "✓ Das erreichst du schon sicher, auch wenn die restlichen Module nur mit 4,0 bestanden werden.";
            case ERREICHBAR -> "In den restlichen Modulen brauchst du im Schnitt " + durchschnitt(ziel.maxRestSchnitt())
                    + " oder besser.";
            case UNERREICHBAR -> "✕ Das ist nicht mehr erreichbar. Die beste mögliche Gesamtnote ist "
                    + note(ziel.besteGesamtnote()) + ".";
            case KEIN_REST -> ziel.aktuell().isEmpty()
                    ? "Es sind keine Module mehr offen und es gibt noch keine Note."
                    : (ziel.erreicht() ? "✓" : "✕") + " Es sind keine Module mehr offen. Deine Note steht fest: "
                    + note(ziel.aktuell().get()) + (ziel.erreicht() ? " (Ziel erreicht)." : " (Ziel nicht erreicht).");
        };
    }

    /** Farbklasse der Antwort: sicher grün, nicht erreichbar gedämpftes Rot, der normale Fall neutral. */
    public static String antwortKlasse(Notenrechnung.Ziel ziel) {
        return switch (ziel.art()) {
            case SICHER -> KLASSE_GUT;
            case UNERREICHBAR -> KLASSE_SCHLECHT;
            case KEIN_REST -> ziel.aktuell().isEmpty() ? KLASSE_NEUTRAL : ziel.erreicht() ? KLASSE_GUT : KLASSE_SCHLECHT;
            case ERREICHBAR -> KLASSE_NEUTRAL;
        };
    }

    /**
     * Graue Beispielzeile unter der Antwort: die schlechteste Notenstufe, mit der der Rest allein reicht (die größte Stufe
     * höchstens gleich dem nötigen Schnitt); leer, wenn es keine gibt.
     */
    public static String beispiel(Notenrechnung.Ziel ziel) {
        return ziel.art() == Notenrechnung.Art.ERREICHBAR && ziel.naechsteStufe() != null
                ? "Beispiel: Mit einer " + stufe(ziel.naechsteStufe()) + " in allen restlichen Modulen schaffst du das."
                : "";
    }

    // ---------- Reiter Was wäre wenn ----------

    public static final String WENN_AUFFORDERUNG = "Wähle für offene Module eine Note, die du bekommen könntest.";
    public static final String WENN_TIPP = "Hier wird nichts gespeichert, deine Annahmen sind beim Verlassen der Seite weg.";
    public static final String ANNAHME_SPALTE = "Annahme (nur zum Ausprobieren)";

    /** Zeile 1 der Ergebniskarte: die Note und ob sie sich ändert (▲ besser, ▼ schlechter). */
    public static String wennNote(Optional<BigDecimal> alt, BigDecimal neu) {
        String wort = praedikat(neu);
        String satz = "Deine Note wäre dann " + note(neu) + (wort.isEmpty() ? "" : " (" + wort + ")") + ".";
        if (alt.isEmpty()) {
            return satz;
        }
        BigDecimal vorher = Notenrechnung.stufe(alt.get());
        BigDecimal nachher = Notenrechnung.stufe(neu);
        int vergleich = nachher.compareTo(vorher);
        if (vergleich == 0) {
            return satz + " Sie bleibt gleich.";
        }
        return satz + (vergleich < 0 ? " ▲ Sie wird besser" : " ▼ Sie wird schlechter") + ": von " + stufe(vorher) + " auf "
                + stufe(nachher) + ".";
    }

    /** Farbklasse der Zeile 1: Note besser grün (▲), schlechter gedämpftes Rot (▼), gleich oder ohne Vergleich neutral. */
    public static String wennKlasse(Optional<BigDecimal> alt, BigDecimal neu) {
        if (alt.isEmpty()) {
            return KLASSE_NEUTRAL;
        }
        int vergleich = Notenrechnung.stufe(neu).compareTo(Notenrechnung.stufe(alt.get()));
        return vergleich < 0 ? KLASSE_GUT : vergleich > 0 ? KLASSE_SCHLECHT : KLASSE_NEUTRAL;
    }

    /** Zeile 2 (klein, grau): "Durchschnitt 1,76 → 1,52 ▲". */
    public static String wennDurchschnitt(Optional<BigDecimal> alt, BigDecimal neu) {
        if (alt.isEmpty()) {
            return "Durchschnitt " + durchschnitt(neu);
        }
        int vergleich = neu.compareTo(alt.get());
        String zeichen = vergleich < 0 ? " ▲" : vergleich > 0 ? " ▼" : "";
        return "Durchschnitt " + durchschnitt(alt.get()) + " → " + durchschnitt(neu) + zeichen;
    }

    public static String basis(int annahmen) {
        return annahmen == 1 ? "Mit 1 angenommenen Note." : "Mit " + annahmen + " angenommenen Noten.";
    }

    // ---------- Reiter Wertungen ----------

    public static final String WERTUNGEN_TIPP = "Änderungen werden sofort gespeichert.";
    public static final String WERTUNG_GESPEICHERT = "Wertung gespeichert";
    public static final String OHNE_BEREICH = "Ohne Bereich";
    public static final String MODUL_UEBERNIMMT = "Das Modul übernimmt die Wertung seines Bereichs.";

    /** Eintrag des Modul-Dropdowns: "Wie der Bereich (zählt normal)" oder der Name der Wertung. */
    public static String modulWertung(Wertung gewaehlt, Wertung wirksamVomBereich) {
        if (gewaehlt != null) {
            return gewaehlt.getKurzname();
        }
        String wirksam = wirksamVomBereich.getKurzname();
        return "Wie der Bereich (" + Character.toLowerCase(wirksam.charAt(0)) + wirksam.substring(1) + ")";
    }

    /** Wertung eines offenen Moduls in Klartext (nur zur Anzeige). */
    public static String wertung(PrognoseDaten.OffenesModul m) {
        return m.wertung().getKurzname();
    }
}
