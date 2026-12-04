package de.studienplaner.service;

import de.studienplaner.model.Wertung;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Alle Texte der Seite Prognose in Klartext (rein, getestet). Begriffe: "Note" ist die Notenstufe (1,7), "Durchschnitt" die Zahl
 * mit zwei Nachkommastellen (1,76), "CP" wie im Rest der App. Fachwörter (Faktor) stehen nur im Popover "So wird gerechnet".
 */
public final class PrognoseText {

    private PrognoseText() {
    }

    // Farbklassen (siehe studienplaner.css): Farbe und Zeichen (✓ ✕ ▲ ▼) gehören immer zusammen.
    public static final String KLASSE_GUT = "prognose-gut"; // bleibt deutsch: CSS-Klasse
    public static final String KLASSE_SCHLECHT = "prognose-schlecht"; // bleibt deutsch: CSS-Klasse
    public static final String KLASSE_NEUTRAL = "prognose-neutral"; // bleibt deutsch: CSS-Klasse

    // ---------- Zahlen ----------

    /** "1,76": der Durchschnitt mit zwei Stellen und Komma. */
    public static String durchschnitt(BigDecimal zahl) {
        return String.format(Sprache.locale(), "%.2f", zahl);
    }

    /** "1,7": eine Stelle mit Komma (Note, Notenstufe). */
    public static String stufe(BigDecimal stufe) {
        return String.format(Sprache.locale(), "%.1f", stufe);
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
        return cp + " " + Leistungseinheit.name();
    }

    // ---------- Notenkarte ----------

    /** Kleine graue Zeile unter der Note: "Durchschnitt 1,76 · aus 2 benoteten Modulen (12 CP)". */
    public static String kartenzeile(BigDecimal durchschnitt, int module, int cp) {
        if (Sprache.englisch()) {
            String from = module == 1 ? "from 1 graded module" : "from " + module + " graded modules";
            return "Average " + durchschnitt(durchschnitt) + " · " + from + " (" + cp + " " + Leistungseinheit.name() + ")";
        }
        String aus = module == 1 ? "aus 1 benotetem Modul" : "aus " + module + " benoteten Modulen";
        return "Durchschnitt " + durchschnitt(durchschnitt) + " · " + aus + " (" + cp + " " + Leistungseinheit.name() + ")";
    }

    /** Leerzustand der Notenkarte. */
    public static final String KEINE_NOTE = Sprache.t("Sobald ein Modul bestanden und benotet ist, erscheint hier deine Gesamtnote.",
            "Once a module is passed and graded, your overall grade appears here.");

    /** Kleine graue Zeile in der Karte (ohne ⓘ), wenn Module fehlen. */
    public static String fehlendeCp(int cp) {
        return Sprache.englisch() ? "Not set up yet: " + cp + " " + Leistungseinheit.name() + ". They are not included in the calculation."
                : "Noch nicht angelegt: " + cp + " " + Leistungseinheit.name() + ". Sie sind in der Rechnung nicht enthalten.";
    }

    public static String startwert(int cp) {
        return Sprache.englisch() ? cp + " " + Leistungseinheit.name() + " without a module in the app have no grade and do not count here."
                : cp + " " + Leistungseinheit.name() + " ohne Modul in der App haben keine Note und zählen hier nicht.";
    }

    public static final String MASTER_HINWEIS = Sprache.t("Die Regeln gelten für den B.Sc. Wirtschaftsinformatik.",
            "The rules apply to the B.Sc. in Business Information Systems.");

    /** Σ(CP mal Faktor) aller angelegten Module; der Faktor kommt aus {@link Wertung}. */
    public static int gewichtssumme(PrognoseDaten d) {
        return d.lpNormal() * Wertung.NORMAL.getFaktor() + d.lpVierfach() * Wertung.VIERFACH.getFaktor();
    }

    // Das Popover "So wird gerechnet ›": vier kurze Sätze (der letzte leitet die Stufen-Tabelle ein), die Technik nur hier.
    public static final String RECHNEN_LINK = Sprache.t("So wird gerechnet ›", "How it is calculated ›");
    public static List<String> rechnenZeilen() {
        if (Sprache.englisch()) {
            return List.of(
                    "Each module counts with its " + Leistungseinheit.name() + ".",
                    "Modules with the weighting “fourfold” count four times, modules with the weighting “does not count” do not count at all. "
                            + WertungsHilfe.POPOVER_ZUSATZ,
                    "Only two decimal places of the average count, the rest is cut off (1.1599 becomes 1.15).",
                    "Then the grade step applies:");
        }
        return List.of(
                "Jedes Modul zählt mit seinen " + Leistungseinheit.name() + ".",
                "Module mit der Wertung „vierfach“ zählen vierfach, Module mit der Wertung „zählt nicht“ zählen gar nicht. "
                        + WertungsHilfe.POPOVER_ZUSATZ,
                "Vom Durchschnitt zählen nur zwei Nachkommastellen, der Rest wird abgeschnitten (1,1599 wird 1,15).",
                "Danach gilt die Notenstufe:");
    }

    /** Eine Zeile der Stufen-Tabelle im Popover, z. B. "bis 1,15" und "1,0". */
    public record StufenZeile(String bis, String note) {
    }

    /** Alle Stufen für das Popover: aus {@link Notenrechnung} (dieselben Werte wie die Rechnung), zuletzt "darüber → 5,0". */
    public static List<StufenZeile> stufenTabelle() {
        List<StufenZeile> zeilen = new java.util.ArrayList<>();
        for (Notenrechnung.StufenGrenze g : Notenrechnung.stufenGrenzen()) {
            zeilen.add(new StufenZeile(Sprache.t("bis ", "up to ") + durchschnitt(g.bis()), stufe(g.stufe())));
        }
        zeilen.add(new StufenZeile(Sprache.t("darüber", "above"), stufe(Notenrechnung.nichtBestanden())));
        return zeilen;
    }

    public static final String PROFIL_UEBERSCHRIFT = Sprache.t("Deine Wertungen", "Your weightings");
    public static final String PROFIL_UNTERTITEL = Sprache.t("aus deinem Profil", "from your profile");

    /** Eine Zeile des Profil-Blocks im Popover; {@code leer} (0 CP) wird gedimmt. */
    public record ProfilZeile(String beschriftung, String wert, boolean leer) {
    }

    /** Der Block "Deine Wertungen": je Wertung die CP, zuletzt das Gesamtgewicht (Σ CP mal Faktor). */
    public static List<ProfilZeile> rechnenProfil(PrognoseDaten d) {
        return List.of(
                new ProfilZeile(Wertung.NORMAL.getKurzname(), cp(d.lpNormal()), d.lpNormal() == 0),
                new ProfilZeile(Wertung.VIERFACH.getKurzname(), cp(d.lpVierfach()), d.lpVierfach() == 0),
                new ProfilZeile(Wertung.OHNE.getKurzname(), cp(d.lpOhne()), d.lpOhne() == 0),
                new ProfilZeile(Sprache.t("Gesamtgewicht", "Total weight"), String.valueOf(gewichtssumme(d)), false));
    }

    /** Graue Zeile unter dem Block: Startwert- und Master-Hinweis; leer, wenn es keine gibt. */
    public static String rechnenHinweise(PrognoseDaten d) {
        return String.join(" ", d.hinweise());
    }
    // ---------- Reiter Zielnote ----------

    public static final String ZIEL_FRAGE = Sprache.t("Welche Gesamtnote möchtest du am Ende erreichen?", "Which overall grade do you want to end up with?");
    public static final String ZIEL_PLATZHALTER = Sprache.t("Wähle eine Zielnote", "Choose a target grade");
    public static final String ZIEL_TIPP = Sprache.t("Die Rechnung gilt für die angelegten Module.", "The calculation covers the modules you have set up.");
    /** Runde 15: Hinweis im Reiter Zielnote, wo der Bedarf je Modul steht. */
    public static final String ZIEL_JE_MODUL = Sprache.t("Was du je Modul brauchst, steht bei Module rechts.", "What you need per module is shown under Modules on the right.");

    /** Die Antwort des Zielrechners: ein Satz, die Antwort zuerst, mit Zeichen (✓ sicher, ✕ nicht erreichbar). */
    public static String antwort(Notenrechnung.Ziel ziel, BigDecimal zielStufe) {
        if (Sprache.englisch()) {
            return switch (ziel.art()) {
                case SICHER -> "✓ You are already sure to reach this, even if the remaining modules are only passed with 4.0.";
                case ERREICHBAR -> "In the remaining modules you need an average of " + durchschnitt(ziel.maxRestSchnitt())
                        + " or better.";
                case UNERREICHBAR -> "✕ This is no longer reachable. The best possible overall grade is "
                        + note(ziel.besteGesamtnote()) + ".";
                case KEIN_REST -> ziel.aktuell().isEmpty()
                        ? "No modules are open any more and there is no grade yet."
                        : (ziel.erreicht() ? "✓" : "✕") + " No modules are open any more. Your grade is final: "
                        + note(ziel.aktuell().get()) + (ziel.erreicht() ? " (goal reached)." : " (goal not reached).");
            };
        }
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
        if (ziel.art() != Notenrechnung.Art.ERREICHBAR || ziel.naechsteStufe() == null) {
            return "";
        }
        return Sprache.englisch() ? "Example: With a " + stufe(ziel.naechsteStufe()) + " in all remaining modules you make it."
                : "Beispiel: Mit einer " + stufe(ziel.naechsteStufe()) + " in allen restlichen Modulen schaffst du das.";
    }

    // ---------- Runde 14 (B8): Notenbedarf im Modul-Panel ----------

    public static final String NOTENBEDARF_TIPP = Sprache.t("Aus dem Zielrechner der Prognose: Angenommen, alle offenen Module bekommen dieselbe Note. "
            + "Die Zielnote wählst du in der Prognose.",
            "From the forecast's goal calculator: assuming all open modules get the same grade. "
            + "You choose the target grade in the forecast.");

    /** "Für deine Zielnote 2,0 brauchst du hier höchstens 2,7."; null, wenn kein Modul mehr offen ist. */
    public static String notenbedarf(Notenrechnung.Ziel ziel, BigDecimal zielStufe) {
        String z = stufe(zielStufe);
        if (Sprache.englisch()) {
            return switch (ziel.art()) {
                case ERREICHBAR -> "For your target grade " + z + " you need at most " + stufe(ziel.naechsteStufe()) + " here.";
                case SICHER -> "✓ Your target grade " + z + " is safe, a 4.0 is enough here.";
                case UNERREICHBAR -> "✕ Your target grade " + z + " is no longer reachable.";
                case KEIN_REST -> null;
            };
        }
        return switch (ziel.art()) {
            case ERREICHBAR -> "Für deine Zielnote " + z + " brauchst du hier höchstens " + stufe(ziel.naechsteStufe()) + ".";
            case SICHER -> "✓ Deine Zielnote " + z + " ist sicher, hier reicht eine 4,0.";
            case UNERREICHBAR -> "✕ Deine Zielnote " + z + " ist nicht mehr erreichbar.";
            case KEIN_REST -> null;
        };
    }

    // ---------- Reiter Was wäre wenn ----------

    public static final String WENN_AUFFORDERUNG = Sprache.t("Wähle für offene Module eine Note, die du bekommen könntest.",
            "Choose a grade you might get for open modules.");
    public static final String WENN_TIPP = Sprache.t("Hier wird nichts gespeichert, deine Annahmen sind beim Verlassen der Seite weg.",
            "Nothing is saved here, your assumptions are gone when you leave the page.");
    public static final String ANNAHME_SPALTE = Sprache.t("Annahme (nur zum Ausprobieren)", "Assumption (just to try out)");
    public static final String ANZEIGEN = Sprache.t("Anzeigen:", "Show:");
    public static final String FILTER_OFFEN = Sprache.t("Offene Module", "Open modules");
    public static final String FILTER_SEMESTER_TIPP = Sprache.t("Im Klausur-Planer ist kein aktuelles Semester mit offenen Modulen eingetragen.",
            "No current semester with open modules is set in the exam planner.");
    public static final String KEINE_OFFENEN = Sprache.t("Keine offenen Module.", "No open modules.");
    public static final String KEINE_OFFENEN_SEMESTER = Sprache.t("Keine offenen Module im aktuellen Semester.", "No open modules in the current semester.");

    /** Eintrag des Filters: "Aktuelles Semester (S3 WiSe 26/27)". */
    public static String filterSemester(String semesterName) {
        return Sprache.t("Aktuelles Semester (", "Current semester (") + semesterName + ")";
    }

    public static final String WENN_JETZT = Sprache.t("Jetzt", "Now");
    public static final String WENN_MIT_ANNAHMEN = Sprache.t("Mit deinen Annahmen", "With your assumptions");
    public static final String WENN_NOCH_KEINE_NOTE = Sprache.t("noch keine Note", "no grade yet");

    private static int stufenVergleich(Optional<BigDecimal> alt, BigDecimal neu) {
        return alt.isEmpty() ? 0 : Notenrechnung.stufe(neu).compareTo(Notenrechnung.stufe(alt.get()));
    }

    /** Zeile 1 der Ergebniskarte, einzeilig: die Aussage mit Zeichen (▲ besser, ● gleich, ▼ schlechter). */
    public static String wennAussage(Optional<BigDecimal> alt, BigDecimal neu) {
        if (alt.isEmpty()) {
            String wort = praedikat(neu);
            return Sprache.t("Deine Gesamtnote wäre dann ", "Your overall grade would then be ") + note(neu) + (wort.isEmpty() ? "" : " (" + wort + ")") + ".";
        }
        int vergleich = stufenVergleich(alt, neu);
        return vergleich < 0 ? Sprache.t("▲ Deine Note würde sich verbessern.", "▲ Your grade would improve.")
                : vergleich > 0 ? Sprache.t("▼ Deine Note würde sich verschlechtern.", "▼ Your grade would get worse.")
                : Sprache.t("● Deine Note bliebe gleich.", "● Your grade would stay the same.");
    }

    /** Farbklasse der Aussage und des rechten Blocks: besser grün, schlechter gedämpftes Rot, gleich oder ohne Vergleich neutral. */
    public static String wennKlasse(Optional<BigDecimal> alt, BigDecimal neu) {
        int vergleich = stufenVergleich(alt, neu);
        return vergleich < 0 ? KLASSE_GUT : vergleich > 0 ? KLASSE_SCHLECHT : KLASSE_NEUTRAL;
    }

    /** Linker Block, große Note: "1,7" oder "–" ohne bisherige Note. */
    public static String wennJetztNote(Optional<BigDecimal> alt) {
        return alt.isEmpty() ? "–" : note(alt.get()); // bleibt deutsch: Gedankenstrich ohne Sprache
    }

    /** Linker Block, kleines Wort neben der Note: das Prädikat oder "noch keine Note". */
    public static String wennJetztWort(Optional<BigDecimal> alt) {
        return alt.isEmpty() ? WENN_NOCH_KEINE_NOTE : praedikat(alt.get());
    }

    /** Rechter Block: dieselbe Note, die die Aussage nennt, aber nur hier als Zahl. */
    public static String wennNeuNote(BigDecimal neu) {
        return note(neu);
    }

    public static String wennNeuWort(BigDecimal neu) {
        return praedikat(neu);
    }

    /** Zeile 3 (klein, grau, eine Zeile, ohne Zeichen): "Durchschnitt 1,76 → 1,37 · berechnet mit 4 angenommenen Noten". */
    public static String wennDetail(Optional<BigDecimal> alt, BigDecimal neu, int annahmen, int imAnderenFilter) {
        String schnitt = alt.isPresent() && alt.get().compareTo(neu) != 0
                ? durchschnitt(alt.get()) + " → " + durchschnitt(neu) : durchschnitt(neu);
        if (Sprache.englisch()) {
            return "Average " + schnitt + " · calculated with "
                    + (annahmen == 1 ? "1 assumed grade" : annahmen + " assumed grades")
                    + (imAnderenFilter > 0 ? " (" + imAnderenFilter + " of them in the other filter)" : "");
        }
        return "Durchschnitt " + schnitt + " · berechnet mit "
                + (annahmen == 1 ? "1 angenommenen Note" : annahmen + " angenommenen Noten")
                + (imAnderenFilter > 0 ? " (davon " + imAnderenFilter + " im anderen Filter)" : "");
    }

    // ---------- Reiter Wertungen ----------

    public static final String WERTUNGEN_TIPP = Sprache.t("Änderungen werden sofort gespeichert.", "Changes are saved right away.");
    public static final String WERTUNG_GESPEICHERT = Sprache.t("Die Wertung wurde gespeichert.", "The weighting was saved.");
    public static final String OHNE_BEREICH = Sprache.t("Ohne Bereich", "No area");

    /** Eintrag des Modul-Dropdowns: "Wie der Bereich (zählt normal)" oder der Name der Wertung. */
    public static String modulWertung(Wertung gewaehlt, Wertung wirksamVomBereich) {
        if (gewaehlt != null) {
            return gewaehlt.getKurzname();
        }
        String wirksam = wirksamVomBereich.getKurzname();
        return Sprache.t("Wie der Bereich (", "Same as area (") + Character.toLowerCase(wirksam.charAt(0)) + wirksam.substring(1) + ")";
    }

    /** Wertung eines offenen Moduls in Klartext (nur zur Anzeige). */
    public static String wertung(PrognoseDaten.OffenesModul m) {
        return m.wertung().getKurzname();
    }
}
