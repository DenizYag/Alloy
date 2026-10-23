package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Alle Texte und Umrechnungen der weiteren Modulangaben an einer Stelle (Formular und Detailansicht): Beschriftungen,
 * Tooltips, Marken, SWS ↔ Stunden und die Zeilen der Detailansicht (nur Felder mit Wert).
 */
public final class ModulFeldText {

    /** 1 SWS (Semesterwochenstunde) sind 14 Stunden im Semester. */
    public static final int STUNDEN_PRO_SWS = 14;

    public static final String BLOCK = "Weitere Angaben";
    public static final String KUERZEL = "Kürzel";
    public static final String ANGEBOTEN = "Angeboten";
    public static final String STUDIENLEISTUNG = "Studienleistung";
    public static final String PRUEFUNGSFORM = "Prüfungsform";
    public static final String PRUEFUNGSFORM_TEXT = "Beschreibung der Prüfungsform";
    public static final String DAUER_VON = "Prüfungsdauer von (Minuten)";
    public static final String DAUER_BIS = "bis (Minuten)";
    public static final String MUENDLICH = "Mündlich möglich";
    public static final String BENOTUNG = "Benotung";
    public static final String UEBUNGS_CP = "Übungs-CP";
    public static final String PRAESENZ = "Präsenz (SWS)";
    public static final String SELBSTSTUDIUM = "Selbststudium laut Handbuch (Stunden)";
    public static final String EIGENER_LERNAUFWAND = "Eigener Lernaufwand (Stunden)";

    public static final String JA = "Ja";
    public static final String NEIN = "Nein";
    public static final String UNBEKANNT = "Unbekannt";
    public static final String PLATZHALTER_FORM = "Nicht angegeben";

    public static final String MARKE_VORSCHLAG = "Vorschlag";
    public static final String MARKE_GESCHAETZT = "geschätzt";

    public static final String TIPP_KUERZEL = "Das Kürzel ist pro Profil eindeutig, zum Beispiel InfB-GDB.";
    public static final String TIPP_ANGEBOTEN =
            "Wann das Modul angeboten wird. Bei \"Unbekannt\" lässt es sich in jedes Semester einplanen.";
    public static final String TIPP_PRUEFUNGSDAUER = "Nur \"von\" ausgefüllt: genau diese Dauer. Mit \"bis\": von bis bis.";
    public static final String TIPP_PRAESENZ = "1 SWS entspricht 14 Stunden. Gespeichert werden Stunden, zum Beispiel 4 SWS = 56 h.";
    public static final String TIPP_SELBSTSTUDIUM = "Die Stunden laut Modulhandbuch. Sie dienen nur zum Vergleich.";
    public static final String TIPP_EIGENER_LERNAUFWAND = "Dein eigener Wert in Stunden. Er ersetzt später die Rechnung der App.";
    public static final String TIPP_UEBUNGS_CP = "Wie viele CP auf die Übungen entfallen, zum Beispiel 1,5.";

    private ModulFeldText() {
    }

    /** Der Tooltip einer Marke: "Quelle: Modulhandbuch". */
    public static String markeTooltip(Herkunft herkunft) {
        return "Quelle: " + herkunft.getQuelle();
    }

    // ---------- SWS ↔ Stunden ----------

    /** Stunden aus SWS (Dezimalwerte erlaubt), auf ganze Stunden gerundet (HALF_UP): 4 SWS = 56 h, 3,5 SWS = 49 h. */
    public static int swsInStunden(BigDecimal sws) {
        return sws.multiply(BigDecimal.valueOf(STUNDEN_PRO_SWS)).setScale(0, RoundingMode.HALF_UP).intValueExact();
    }

    /** SWS aus Stunden mit höchstens zwei Nachkommastellen und Komma: 56 → "4", 49 → "3,5", 45 → "3,21". */
    public static String stundenInSws(int stunden) {
        BigDecimal sws = BigDecimal.valueOf(stunden).divide(BigDecimal.valueOf(STUNDEN_PRO_SWS), 2, RoundingMode.HALF_UP);
        return zahl(sws);
    }

    /** "56 h (4 SWS)". */
    public static String praesenzText(int stunden) {
        return stunden + " h (" + stundenInSws(stunden) + " SWS)";
    }

    /** Eine Dezimalzahl mit Komma ohne überflüssige Nullen: 1,50 → "1,5", 3 → "3". */
    public static String zahl(BigDecimal wert) {
        BigDecimal ohneNullen = wert.stripTrailingZeros();
        String text = (ohneNullen.scale() < 0 ? ohneNullen.setScale(0) : ohneNullen).toPlainString();
        return text.replace('.', ',');
    }

    // ---------- Detailansicht ----------

    /** Eine Zeile der Detailansicht. {@code herkunft} ist null, wenn keine Marke erscheint. */
    public record Zeile(ModulFeld feld, String name, String wert, Herkunft herkunft) {

        /** Hinter diesem Feld steht die Marke "Vorschlag" (nur bei der Herkunft VORSCHLAG). */
        public boolean mitMarke() {
            return herkunft == Herkunft.VORSCHLAG;
        }
    }

    /** "Prüfungsdauer": "90 Minuten" bzw. "60 bis 90 Minuten". */
    public static String dauerText(Integer von, Integer bis) {
        if (von == null) {
            return null;
        }
        return bis == null || bis.equals(von) ? von + " Minuten" : von + " bis " + bis + " Minuten";
    }

    /** "Klausur" bzw. "Sonstige: Portfolio". */
    public static String pruefungsformText(Pruefungsform form, String freitext) {
        if (form == null) {
            return null;
        }
        return form == Pruefungsform.SONSTIGE && freitext != null ? form.getAnzeigename() + ": " + freitext
                : form.getAnzeigename();
    }

    /**
     * Die Zeilen des Blocks "Weitere Angaben" in der Detailansicht: nur Felder mit Wert, nie eine leere Zeile.
     * Das Kürzel steht nicht hier, sondern beim Modul ({@link #kuerzelZeile}).
     */
    public static List<Zeile> zeilen(ModulDetail d) {
        ModulInfo i = d.info();
        List<Zeile> liste = new ArrayList<>();
        if (d.semesterTyp() != null && d.semesterTyp() != Semesterlage.UNBEKANNT) {
            liste.add(zeile(d, ModulFeld.SEMESTERLAGE, ANGEBOTEN, d.semesterTyp().getAuswahlname()));
        }
        zeileWennGesetzt(liste, d, ModulFeld.STUDIENLEISTUNG, STUDIENLEISTUNG, i.studienleistung());
        zeileWennGesetzt(liste, d, ModulFeld.PRUEFUNGSFORM, PRUEFUNGSFORM,
                pruefungsformText(i.pruefungsform(), i.pruefungsformText()));
        zeileWennGesetzt(liste, d, ModulFeld.PRUEFUNGSDAUER, "Prüfungsdauer", dauerText(i.pruefungVonMin(), i.pruefungBisMin()));
        zeileWennGesetzt(liste, d, ModulFeld.MUENDLICH_MOEGLICH, MUENDLICH,
                i.muendlichMoeglich() == null ? null : i.muendlichMoeglich() ? JA : NEIN);
        zeileWennGesetzt(liste, d, ModulFeld.BENOTUNG, BENOTUNG, i.benotung());
        zeileWennGesetzt(liste, d, ModulFeld.UEBUNGS_CP, UEBUNGS_CP,
                i.uebungsCp() == null ? null : zahl(i.uebungsCp()) + " CP");
        zeileWennGesetzt(liste, d, ModulFeld.PRAESENZ, "Präsenz",
                i.praesenzStunden() == null ? null : praesenzText(i.praesenzStunden()));
        zeileWennGesetzt(liste, d, ModulFeld.SELBSTSTUDIUM, "Selbststudium laut Handbuch",
                i.selbststudiumStunden() == null ? null : i.selbststudiumStunden() + " h");
        zeileWennGesetzt(liste, d, ModulFeld.EIGENER_LERNAUFWAND, "Eigener Lernaufwand",
                i.eigenerLernaufwandStunden() == null ? null : i.eigenerLernaufwandStunden() + " h");
        return liste;
    }

    /** Die Zeile "Kürzel" beim Modul; null, wenn es keines gibt. */
    public static Zeile kuerzelZeile(ModulDetail d) {
        return d.info().kuerzel() == null ? null : zeile(d, ModulFeld.KUERZEL, KUERZEL, d.info().kuerzel());
    }

    private static void zeileWennGesetzt(List<Zeile> liste, ModulDetail d, ModulFeld feld, String name, String wert) {
        if (wert != null) {
            liste.add(zeile(d, feld, name, wert));
        }
    }

    private static Zeile zeile(ModulDetail d, ModulFeld feld, String name, String wert) {
        return new Zeile(feld, name, wert, d.herkunftVon(feld));
    }
}
