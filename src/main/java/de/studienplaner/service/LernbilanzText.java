package de.studienplaner.service;

/** Die Texte der Lernbilanz (Spalte in der Klausurübersicht); Texte mit Zahlen sind Methoden. */
public final class LernbilanzText {

    private LernbilanzText() {
    }

    /** Kurz, weil die Spalte schmal ist (die Klausurübersicht hat bei 1280 px keinen Platz für mehr); der Tooltip der Zelle sagt es in Worten. */
    // bleibt deutsch: wird in KlausurAnsicht als switch-case-Label genutzt (braucht Konstante); UI-Gruppe stellt um, dann Sprache.t("Bilanz", "Balance")
    public static final String SPALTE = Sprache.t("Bilanz", "Balance");
    /** Das Modul steht in keinem Lernplan des Semesters der Zeile. */
    public static final String KEIN_PLAN = "–";
    public static final String KEIN_PLAN_TIPP = Sprache.t("Das Modul steht in keinem Lernplan dieses Semesters, darum gibt es keine Lernbilanz.",
            "The module is in no study plan this semester, so there is no study balance.");

    // ---------- Seitenpanel der Klausurübersicht (Lauf Kalender-Bilanz) ----------

    public static final String PANEL_KEIN_PLAN = Sprache.t("Noch kein Lern-Plan für dieses Modul.", "No study plan for this module yet.");
    public static final String PANEL_LINK = Sprache.t("Zum Lern-Planer", "Go to study planner");
    /** Orange Warnung in Lern-Planer und Klausur-Planer (eine Stelle für beide), dazu der Knopf {@link #AUS_PLAN_NEHMEN}. */
    public static final String PANEL_BESTANDEN = Sprache.t("Modul ist schon bestanden.", "Module is already passed.");
    public static final String AUS_PLAN_NEHMEN = Sprache.t("Aus Lern-Plan nehmen", "Remove from study plan");
    public static final String AUS_PLAN_GENOMMEN = Sprache.t("Das Modul ist aus dem Lern-Plan genommen.", "The module was removed from the study plan.");

    // ---------- Runde 14 (B5): Klausur-Bereitschaft

    public static final String BEREITSCHAFT = Sprache.t("Bereit", "Ready");

    /** "✓ 85 %" (Zeichen und Zahl, nie nur Farbe). */
    public static String bereitschaft(KlausurBereitschaft b) {
        return b.stufe().zeichen() + " " + b.prozent() + " %";
    }

    /** Tooltip (Runde 15 kürzer): "Bereit: 13 % – 7,5 von 56 h gelernt. ✓ ab 80 %, ⚠ unter 40 %." */
    public static String bereitschaftTipp(KlausurBereitschaft b) {
        String erledigt = stunden(b.erledigtMin());
        String zahlen = erledigt.substring(0, erledigt.length() - 2);
        if (Sprache.englisch()) {
            return "Ready: " + b.prozent() + " % – " + zahlen + " of " + stunden(b.zielMin()) + " studied. ✓ from "
                    + KlausurBereitschaft.BEREIT_AB + " %, ⚠ below " + KlausurBereitschaft.MITTEL_AB + " %.";
        }
        return "Bereit: " + b.prozent() + " % – " + zahlen + " von " + stunden(b.zielMin())
                + " gelernt. ✓ ab " + KlausurBereitschaft.BEREIT_AB + " %, ⚠ unter " + KlausurBereitschaft.MITTEL_AB + " %.";
    }

    /** Stunden kurz: "12 h", bei Bruchteilen mit einer Stelle ("12,5 h"). */
    public static String stunden(long minuten) {
        double h = minuten / 60.0;
        return Math.abs(h - Math.rint(h)) < 0.05 ? Math.round(h) + " h" : String.format(Sprache.locale(), "%.1f h", h);
    }

    /** Erledigt gegen das Ziel einer Stufe in ganzen Prozent (0 ohne Ziel). */
    public static int prozent(Lernbilanz b, Lernstufe stufe) {
        long ziel = Aufwandsrechnung.lernminuten(b.lp(), stufe);
        return ziel <= 0 ? 0 : (int) Math.round(b.erledigtMin() * 100.0 / ziel);
    }

    /** Zeile 1: erledigte Stunden gegen das Ziel der Zielstufe des Plans (Standard Boss). */
    public static String zeile1(Lernbilanz b) {
        return Sprache.englisch() ? "You studied " + stunden(b.erledigtMin()) + " of " + stunden(b.sollMin()) + ". That is " + prozent(b, b.stufe()) + " % of the expected amount."
                : "Du hast " + stunden(b.erledigtMin()) + " von " + stunden(b.sollMin()) + " gelernt. Das sind " + prozent(b, b.stufe()) + " % des erwarteten Werts.";
    }

    /** Eine Zeile der kleinen Tabelle: Stufe, Zielstunden, Prozent. */
    public record Stufenzeile(String name, String ziel, String prozent) { }

    /** Die drei Stufen mit Zielstunden und Prozent (Rookie, Boss · Standard, Nerd). */
    public static java.util.List<Stufenzeile> tabelle(Lernbilanz b) {
        java.util.List<Stufenzeile> zeilen = new java.util.ArrayList<>();
        for (Lernstufe s : Lernstufe.values()) {
            zeilen.add(new Stufenzeile(s.getAnzeigename() + (s == Lernstufe.STANDARD ? Sprache.t(" · Standard", " · Default") : ""),
                    stunden(Aufwandsrechnung.lernminuten(b.lp(), s)), prozent(b, s) + " %"));
        }
        return zeilen;
    }

    /** Die weiteren Zeilen; nur, was Daten hat. */
    public static java.util.List<String> weitereZeilen(LernbilanzPanel p) {
        boolean en = Sprache.englisch();
        java.util.List<String> zeilen = new java.util.ArrayList<>();
        Lernbilanz b = p.bilanz();
        zeilen.add((en ? "Sessions checked off: " : "Einheiten abgehakt: ") + b.erledigtEinheiten() + (en ? " of " : " von ") + b.sollEinheiten() + ".");
        if (p.blaetterGesamt() != null && p.blaetterGesamt() > 0) {
            zeilen.add((en ? "Exercise sheets handed in: " : "Übungsblätter abgegeben: ") + p.blaetterErledigt() + (en ? " of " : " von ") + p.blaetterGesamt() + ".");
        }
        if (p.lerntage() > 0) {
            zeilen.add((en ? "Study days so far: " : "Lerntage bisher: ") + p.lerntage() + ".");
        }
        if (p.tageBisKlausur() != null) {
            zeilen.add((en ? "Days until the exam: " : "Tage bis zur Klausur: ") + p.tageBisKlausur() + ".");
        }
        if (b.sollMin() > b.erledigtMin()) {
            zeilen.add(en ? "Still open: " + stunden(b.sollMin() - b.erledigtMin()) + " to the goal."
                    : "Noch offen: " + stunden(b.sollMin() - b.erledigtMin()) + " bis zum Ziel.");
        }
        return zeilen;
    }

    /** Die Zelle: "7/28" (erledigte / Soll-Einheiten). */
    public static String zelle(Lernbilanz b) {
        return b.erledigtEinheiten() + "/" + b.sollEinheiten();
    }

    /**
     * Der Tooltip: erst die Aussage, dann die Rechnung; bei Rückstand zuerst der Hinweis.
     *
     * @param rueckstandZeigen die Prüfung steht noch aus und es gibt einen Rückstand: Der Tooltip nennt ihn zuerst
     */
    public static String tipp(Lernbilanz b, boolean rueckstandZeigen) {
        boolean en = Sprache.englisch();
        String rechnung = en
                ? b.erledigtEinheiten() + " of " + b.sollEinheiten() + " study sessions done. Target: " + b.lp() + " " + Leistungseinheit.name()
                + " ÷ 6 × " + b.stufe().getEinheitenJeBasis() + " sessions (" + b.stufe().getAnzeigename() + ", one session = 2 hours). "
                + "Counted are the module's checked-off study sessions in this semester."
                : b.erledigtEinheiten() + " von " + b.sollEinheiten() + " Lerneinheiten erledigt. Soll: " + b.lp() + " " + Leistungseinheit.name()
                + " ÷ 6 × " + b.stufe().getEinheitenJeBasis() + " Einheiten (" + b.stufe().getAnzeigename() + ", eine Einheit = 2 Stunden). "
                + "Gezählt werden die abgehakten Lerneinheiten des Moduls in diesem Semester.";
        if (!rueckstandZeigen) {
            return rechnung;
        }
        return (en ? "Behind schedule: " + b.faelligEinheiten() + " sessions of the plan were due by today, " + b.erledigtEinheiten() + " are done. "
                : "Rückstand: Bis heute waren " + b.faelligEinheiten() + " Einheiten des Plans fällig, erledigt sind " + b.erledigtEinheiten() + ". ") + rechnung;
    }
}
