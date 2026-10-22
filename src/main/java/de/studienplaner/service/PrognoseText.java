package de.studienplaner.service;

import de.studienplaner.model.Wertung;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;

/**
 * Alle Texte der Seite Prognose in Klartext (rein, getestet). Begriffe: "Note" ist die Notenstufe (1,7), "Durchschnitt" die Zahl
 * mit zwei Nachkommastellen (1,76), "CP" wie im Rest der App. Fachwörter (Faktor) stehen nur in {@link #soWirdGerechnet}.
 */
public final class PrognoseText {

    private PrognoseText() {
    }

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

    /** Kleine Zeile mit ⓘ in der Karte, wenn Module fehlen. */
    public static String fehlendeCp(int cp) {
        return "Es fehlen noch " + cp + " CP als Module.";
    }

    public static final String FEHLENDE_CP_TIPP = "Berücksichtigt nur die angelegten Module.";

    public static String startwert(int cp) {
        return cp + " CP ohne Modul in der App haben keine Note und zählen hier nicht.";
    }

    public static final String MASTER_HINWEIS = "Die Regeln gelten für den B.Sc. Wirtschaftsinformatik.";

    /** Σ(CP mal Faktor) aller angelegten Module; der Faktor kommt aus {@link Wertung}. */
    public static int gewichtssumme(PrognoseDaten d) {
        return d.lpNormal() * Wertung.NORMAL.getFaktor() + d.lpVierfach() * Wertung.VIERFACH.getFaktor();
    }

    private static String klein(Wertung w) {
        return w.getKurzname().toLowerCase(Locale.GERMANY);
    }

    /** Tooltip "So wird gerechnet": die Technik in Klartext, nur hier. */
    public static String soWirdGerechnet(PrognoseDaten d) {
        StringBuilder text = new StringBuilder("So wird gerechnet: Jedes Modul zählt mit seinen CP mal seinem Faktor ("
                + klein(Wertung.NORMAL) + " " + Wertung.NORMAL.getFaktor() + ", " + klein(Wertung.VIERFACH) + " "
                + Wertung.VIERFACH.getFaktor() + ", " + klein(Wertung.OHNE) + " " + Wertung.OHNE.getFaktor() + "). "
                + "Der Durchschnitt ist die Summe aus Note mal CP mal Faktor, geteilt durch die Summe aus CP mal Faktor. "
                + "Von dem Ergebnis zählen nur die ersten zwei Nachkommastellen, der Rest wird ohne Runden abgeschnitten "
                + "(1,1599 wird 1,15). Erst danach wird die Note bestimmt (bis 1,15 ist es eine 1,0, bis 1,50 eine 1,3 "
                + "und so weiter).\nDeine Module: " + Wertung.NORMAL.getKurzname() + " " + d.lpNormal() + " CP, "
                + Wertung.VIERFACH.getKurzname() + " " + d.lpVierfach() + " CP, " + Wertung.OHNE.getKurzname() + " "
                + d.lpOhne() + " CP. Die Summe aus CP mal Faktor ist " + gewichtssumme(d) + ".");
        for (String hinweis : d.hinweise()) {
            if (!hinweis.startsWith("Es fehlen noch")) {
                text.append("\n").append(hinweis);
            }
        }
        return text.toString();
    }

    // ---------- Fehlende Wertungen ----------

    /** Ein Satz mit Knopf: Bei einem oder mehreren Modulen ist keine Wertung festgelegt. */
    public static String ohneWertung(int anzahl) {
        return anzahl == 1
                ? "Bei 1 Modul ist noch keine Wertung festgelegt, es zählt normal."
                : "Bei " + anzahl + " Modulen ist noch keine Wertung festgelegt, sie zählen normal.";
    }

    public static final String WERTUNGEN_FESTLEGEN = "Wertungen festlegen";

    // ---------- Reiter Zielnote ----------

    public static final String ZIEL_FRAGE = "Welche Gesamtnote möchtest du am Ende erreichen?";
    public static final String ZIEL_PLATZHALTER = "Wähle eine Zielnote";
    public static final String ZIEL_OHNE_WAHL = "Wähle oben eine Zielnote, dann rechne ich aus, was du dafür brauchst.";

    /** Die Antwort des Zielrechners: ein Satz, die Antwort zuerst. */
    public static String antwort(Notenrechnung.Ziel ziel, BigDecimal zielStufe) {
        return switch (ziel.art()) {
            case SICHER -> "Das erreichst du schon sicher, auch wenn die restlichen Module nur mit 4,0 bestanden werden.";
            case ERREICHBAR -> "In den restlichen Modulen brauchst du im Schnitt " + durchschnitt(ziel.maxRestSchnitt())
                    + " oder besser.";
            case UNERREICHBAR -> "Das ist nicht mehr erreichbar. Die beste mögliche Gesamtnote ist "
                    + note(ziel.besteGesamtnote()) + ".";
            case KEIN_REST -> ziel.aktuell().isEmpty()
                    ? "Es sind keine Module mehr offen und es gibt noch keine Note."
                    : "Es sind keine Module mehr offen. Deine Note steht fest: " + note(ziel.aktuell().get())
                    + (ziel.erreicht() ? " (Ziel erreicht)." : " (Ziel nicht erreicht).");
        };
    }

    /** Graue Beispielzeile unter der Antwort; leer, wenn es keine gibt. */
    public static String beispiel(Notenrechnung.Ziel ziel) {
        return ziel.art() == Notenrechnung.Art.ERREICHBAR ? "Zum Beispiel mit lauter " + stufe(ziel.naechsteStufe()) + "." : "";
    }

    // ---------- Reiter Was wäre wenn ----------

    public static final String WENN_ERKLAERUNG = "Wähle für offene Module eine Note, die du bekommen könntest. "
            + "Die Gesamtnote rechnet sofort mit. Nichts davon wird gespeichert.";
    public static final String WENN_OHNE_ANNAHME = "Wähle unten eine Note, um zu sehen, was sich ändert.";
    public static final String ANNAHME_SPALTE = "Annahme (nur zum Ausprobieren)";
    public static final String WERTUNG_OHNE_TIPP = "Wertung nicht festgelegt, zählt normal";

    /** Zeile 1 der Ergebniskarte: die Note und ob sie sich ändert. */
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
        return satz + (vergleich < 0 ? " Sie wird besser" : " Sie wird schlechter") + ": von " + stufe(vorher) + " auf "
                + stufe(nachher) + ".";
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

    /** -1 besser (▲), 0 gleich, 1 schlechter (▼) beim Durchschnitt. */
    public static int richtung(Optional<BigDecimal> alt, BigDecimal neu) {
        return alt.isEmpty() ? 0 : Integer.signum(neu.compareTo(alt.get()));
    }

    public static String basis(int annahmen) {
        return annahmen == 1 ? "Mit 1 angenommenen Note." : "Mit " + annahmen + " angenommenen Noten.";
    }

    // ---------- Reiter Wertungen ----------

    public static final String WERTUNGEN_ERKLAERUNG = "Die Wertung bestimmt, wie stark ein Modul in die Gesamtnote eingeht. "
            + "Änderungen werden sofort gespeichert.";
    public static final String WERTUNG_GESPEICHERT = "Wertung gespeichert";
    public static final String OHNE_BEREICH = "Ohne Bereich";
    public static final String BEREICH_NICHT_FESTGELEGT = "Nicht festgelegt (zählt normal)";
    public static final String BEREICH_NICHT_FESTGELEGT_TIPP =
            "Für diesen Bereich ist noch keine Wertung festgelegt, seine Module zählen normal.";
    public static final String MODUL_UEBERNIMMT = "Das Modul übernimmt die Wertung seines Bereichs.";

    /** Eintrag des Modul-Dropdowns: "Wie der Bereich (zählt normal)" oder der Name der Wertung. */
    public static String modulWertung(Wertung gewaehlt, Wertung wirksamVomBereich) {
        if (gewaehlt != null) {
            return gewaehlt.getKurzname();
        }
        String wirksam = wirksamVomBereich.getKurzname();
        return "Wie der Bereich (" + Character.toLowerCase(wirksam.charAt(0)) + wirksam.substring(1) + ")";
    }

    /** Wertung eines offenen Moduls in Klartext (nicht gesetzte zählen normal). */
    public static String wertung(PrognoseDaten.OffenesModul m) {
        return m.wertungGesetzt() ? m.wertung().getKurzname() : Wertung.NORMAL.getKurzname();
    }
}
