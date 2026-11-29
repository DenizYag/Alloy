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
        return cp + " " + Leistungseinheit.name();
    }

    // ---------- Notenkarte ----------

    /** Kleine graue Zeile unter der Note: "Durchschnitt 1,76 · aus 2 benoteten Modulen (12 CP)". */
    public static String kartenzeile(BigDecimal durchschnitt, int module, int cp) {
        String aus = module == 1 ? "aus 1 benotetem Modul" : "aus " + module + " benoteten Modulen";
        return "Durchschnitt " + durchschnitt(durchschnitt) + " · " + aus + " (" + cp + " " + Leistungseinheit.name() + ")";
    }

    /** Leerzustand der Notenkarte. */
    public static final String KEINE_NOTE = "Sobald ein Modul bestanden und benotet ist, erscheint hier deine Gesamtnote.";

    /** Kleine graue Zeile in der Karte (ohne ⓘ), wenn Module fehlen. */
    public static String fehlendeCp(int cp) {
        return "Noch nicht angelegt: " + cp + " " + Leistungseinheit.name() + ". Sie sind in der Rechnung nicht enthalten.";
    }

    public static String startwert(int cp) {
        return cp + " " + Leistungseinheit.name() + " ohne Modul in der App haben keine Note und zählen hier nicht.";
    }

    public static final String MASTER_HINWEIS = "Die Regeln gelten für den B.Sc. Wirtschaftsinformatik.";

    /** Σ(CP mal Faktor) aller angelegten Module; der Faktor kommt aus {@link Wertung}. */
    public static int gewichtssumme(PrognoseDaten d) {
        return d.lpNormal() * Wertung.NORMAL.getFaktor() + d.lpVierfach() * Wertung.VIERFACH.getFaktor();
    }

    // Das Popover "So wird gerechnet ›": vier kurze Sätze (der letzte leitet die Stufen-Tabelle ein), die Technik nur hier.
    public static final String RECHNEN_LINK = "So wird gerechnet ›";
    public static List<String> rechnenZeilen() {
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
            zeilen.add(new StufenZeile("bis " + durchschnitt(g.bis()), stufe(g.stufe())));
        }
        zeilen.add(new StufenZeile("darüber", stufe(Notenrechnung.nichtBestanden())));
        return zeilen;
    }

    public static final String PROFIL_UEBERSCHRIFT = "Deine Wertungen";
    public static final String PROFIL_UNTERTITEL = "aus deinem Profil";

    /** Eine Zeile des Profil-Blocks im Popover; {@code leer} (0 CP) wird gedimmt. */
    public record ProfilZeile(String beschriftung, String wert, boolean leer) {
    }

    /** Der Block "Deine Wertungen": je Wertung die CP, zuletzt das Gesamtgewicht (Σ CP mal Faktor). */
    public static List<ProfilZeile> rechnenProfil(PrognoseDaten d) {
        return List.of(
                new ProfilZeile(Wertung.NORMAL.getKurzname(), cp(d.lpNormal()), d.lpNormal() == 0),
                new ProfilZeile(Wertung.VIERFACH.getKurzname(), cp(d.lpVierfach()), d.lpVierfach() == 0),
                new ProfilZeile(Wertung.OHNE.getKurzname(), cp(d.lpOhne()), d.lpOhne() == 0),
                new ProfilZeile("Gesamtgewicht", String.valueOf(gewichtssumme(d)), false));
    }

    /** Graue Zeile unter dem Block: Startwert- und Master-Hinweis; leer, wenn es keine gibt. */
    public static String rechnenHinweise(PrognoseDaten d) {
        return String.join(" ", d.hinweise());
    }
    // ---------- Reiter Zielnote ----------

    public static final String ZIEL_FRAGE = "Welche Gesamtnote möchtest du am Ende erreichen?";
    public static final String ZIEL_PLATZHALTER = "Wähle eine Zielnote";
    public static final String ZIEL_TIPP = "Die Rechnung gilt für die angelegten Module.";
    /** Runde 15: Hinweis im Reiter Zielnote, wo der Bedarf je Modul steht. */
    public static final String ZIEL_JE_MODUL = "Was du je Modul brauchst, steht bei Module rechts.";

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

    // ---------- Runde 14 (B8): Notenbedarf im Modul-Panel ----------

    public static final String NOTENBEDARF_TIPP = "Aus dem Zielrechner der Prognose: Angenommen, alle offenen Module bekommen dieselbe Note. "
            + "Die Zielnote wählst du in der Prognose.";

    /** "Für deine Zielnote 2,0 brauchst du hier höchstens 2,7."; null, wenn kein Modul mehr offen ist. */
    public static String notenbedarf(Notenrechnung.Ziel ziel, BigDecimal zielStufe) {
        String z = stufe(zielStufe);
        return switch (ziel.art()) {
            case ERREICHBAR -> "Für deine Zielnote " + z + " brauchst du hier höchstens " + stufe(ziel.naechsteStufe()) + ".";
            case SICHER -> "✓ Deine Zielnote " + z + " ist sicher, hier reicht eine 4,0.";
            case UNERREICHBAR -> "✕ Deine Zielnote " + z + " ist nicht mehr erreichbar.";
            case KEIN_REST -> null;
        };
    }

    // ---------- Reiter Was wäre wenn ----------

    public static final String WENN_AUFFORDERUNG = "Wähle für offene Module eine Note, die du bekommen könntest.";
    public static final String WENN_TIPP = "Hier wird nichts gespeichert, deine Annahmen sind beim Verlassen der Seite weg.";
    public static final String ANNAHME_SPALTE = "Annahme (nur zum Ausprobieren)";
    public static final String ANZEIGEN = "Anzeigen:";
    public static final String FILTER_OFFEN = "Offene Module";
    public static final String FILTER_SEMESTER_TIPP = "Im Klausur-Planer ist kein aktuelles Semester mit offenen Modulen eingetragen.";
    public static final String KEINE_OFFENEN = "Keine offenen Module.";
    public static final String KEINE_OFFENEN_SEMESTER = "Keine offenen Module im aktuellen Semester.";

    /** Eintrag des Filters: "Aktuelles Semester (S3 WiSe 26/27)". */
    public static String filterSemester(String semesterName) {
        return "Aktuelles Semester (" + semesterName + ")";
    }

    public static final String WENN_JETZT = "Jetzt";
    public static final String WENN_MIT_ANNAHMEN = "Mit deinen Annahmen";
    public static final String WENN_NOCH_KEINE_NOTE = "noch keine Note";

    private static int stufenVergleich(Optional<BigDecimal> alt, BigDecimal neu) {
        return alt.isEmpty() ? 0 : Notenrechnung.stufe(neu).compareTo(Notenrechnung.stufe(alt.get()));
    }

    /** Zeile 1 der Ergebniskarte, einzeilig: die Aussage mit Zeichen (▲ besser, ● gleich, ▼ schlechter). */
    public static String wennAussage(Optional<BigDecimal> alt, BigDecimal neu) {
        if (alt.isEmpty()) {
            String wort = praedikat(neu);
            return "Deine Gesamtnote wäre dann " + note(neu) + (wort.isEmpty() ? "" : " (" + wort + ")") + ".";
        }
        int vergleich = stufenVergleich(alt, neu);
        return vergleich < 0 ? "▲ Deine Note würde sich verbessern." : vergleich > 0 ? "▼ Deine Note würde sich verschlechtern."
                : "● Deine Note bliebe gleich.";
    }

    /** Farbklasse der Aussage und des rechten Blocks: besser grün, schlechter gedämpftes Rot, gleich oder ohne Vergleich neutral. */
    public static String wennKlasse(Optional<BigDecimal> alt, BigDecimal neu) {
        int vergleich = stufenVergleich(alt, neu);
        return vergleich < 0 ? KLASSE_GUT : vergleich > 0 ? KLASSE_SCHLECHT : KLASSE_NEUTRAL;
    }

    /** Linker Block, große Note: "1,7" oder "–" ohne bisherige Note. */
    public static String wennJetztNote(Optional<BigDecimal> alt) {
        return alt.isEmpty() ? "–" : note(alt.get());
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
        return "Durchschnitt " + schnitt + " · berechnet mit "
                + (annahmen == 1 ? "1 angenommenen Note" : annahmen + " angenommenen Noten")
                + (imAnderenFilter > 0 ? " (davon " + imAnderenFilter + " im anderen Filter)" : "");
    }

    // ---------- Reiter Wertungen ----------

    public static final String WERTUNGEN_TIPP = "Änderungen werden sofort gespeichert.";
    public static final String WERTUNG_GESPEICHERT = "Die Wertung wurde gespeichert.";
    public static final String OHNE_BEREICH = "Ohne Bereich";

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
