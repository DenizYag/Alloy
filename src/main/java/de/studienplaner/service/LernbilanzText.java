package de.studienplaner.service;

/** Die Texte der Lernbilanz (Spalte in der Klausurübersicht); Texte mit Zahlen sind Methoden. */
public final class LernbilanzText {

    private LernbilanzText() {
    }

    /** Kurz, weil die Spalte schmal ist (die Klausurübersicht hat bei 1280 px keinen Platz für mehr); der Tooltip der Zelle sagt es in Worten. */
    public static final String SPALTE = "Bilanz";
    /** Das Modul steht in keinem Lernplan des Semesters der Zeile. */
    public static final String KEIN_PLAN = "–";
    public static final String KEIN_PLAN_TIPP = "Das Modul steht in keinem Lernplan dieses Semesters, darum gibt es keine Lernbilanz.";

    // ---------- Seitenpanel der Klausurübersicht (Lauf Kalender-Bilanz) ----------

    public static final String PANEL_KEIN_PLAN = "Noch kein Lern-Plan für dieses Modul.";
    public static final String PANEL_LINK = "Zum Lern-Planer";
    /** Orange Warnung in Lern-Planer und Klausur-Planer (eine Stelle für beide), dazu der Knopf {@link #AUS_PLAN_NEHMEN}. */
    public static final String PANEL_BESTANDEN = "Modul ist schon bestanden.";
    public static final String AUS_PLAN_NEHMEN = "Aus Lern-Plan nehmen";
    public static final String AUS_PLAN_GENOMMEN = "Das Modul ist aus dem Lern-Plan genommen.";

    // ---------- Runde 14 (B5): Klausur-Bereitschaft

    public static final String BEREITSCHAFT = "Bereit";

    /** "✓ 85 %" (Zeichen und Zahl, nie nur Farbe). */
    public static String bereitschaft(KlausurBereitschaft b) {
        return b.stufe().zeichen() + " " + b.prozent() + " %";
    }

    /** Tooltip (Runde 15 kürzer): "Bereit: 13 % – 7,5 von 56 h gelernt. ✓ ab 80 %, ⚠ unter 40 %." */
    public static String bereitschaftTipp(KlausurBereitschaft b) {
        String erledigt = stunden(b.erledigtMin());
        return "Bereit: " + b.prozent() + " % – " + erledigt.substring(0, erledigt.length() - 2) + " von " + stunden(b.zielMin())
                + " gelernt. ✓ ab " + KlausurBereitschaft.BEREIT_AB + " %, ⚠ unter " + KlausurBereitschaft.MITTEL_AB + " %.";
    }

    /** Stunden kurz: "12 h", bei Bruchteilen mit einer Stelle ("12,5 h"). */
    public static String stunden(long minuten) {
        double h = minuten / 60.0;
        return Math.abs(h - Math.rint(h)) < 0.05 ? Math.round(h) + " h" : String.format(java.util.Locale.GERMANY, "%.1f h", h);
    }

    /** Erledigt gegen das Ziel einer Stufe in ganzen Prozent (0 ohne Ziel). */
    public static int prozent(Lernbilanz b, Lernstufe stufe) {
        long ziel = Aufwandsrechnung.lernminuten(b.lp(), stufe);
        return ziel <= 0 ? 0 : (int) Math.round(b.erledigtMin() * 100.0 / ziel);
    }

    /** Zeile 1: erledigte Stunden gegen das Ziel der Zielstufe des Plans (Standard Boss). */
    public static String zeile1(Lernbilanz b) {
        return "Du hast " + stunden(b.erledigtMin()) + " von " + stunden(b.sollMin()) + " gelernt. Das sind " + prozent(b, b.stufe()) + " % des erwarteten Werts.";
    }

    /** Eine Zeile der kleinen Tabelle: Stufe, Zielstunden, Prozent. */
    public record Stufenzeile(String name, String ziel, String prozent) { }

    /** Die drei Stufen mit Zielstunden und Prozent (Rookie, Boss · Standard, Nerd). */
    public static java.util.List<Stufenzeile> tabelle(Lernbilanz b) {
        java.util.List<Stufenzeile> zeilen = new java.util.ArrayList<>();
        for (Lernstufe s : Lernstufe.values()) {
            zeilen.add(new Stufenzeile(s.getAnzeigename() + (s == Lernstufe.STANDARD ? " · Standard" : ""), stunden(Aufwandsrechnung.lernminuten(b.lp(), s)),
                    prozent(b, s) + " %"));
        }
        return zeilen;
    }

    /** Die weiteren Zeilen; nur, was Daten hat. */
    public static java.util.List<String> weitereZeilen(LernbilanzPanel p) {
        java.util.List<String> zeilen = new java.util.ArrayList<>();
        Lernbilanz b = p.bilanz();
        zeilen.add("Einheiten abgehakt: " + b.erledigtEinheiten() + " von " + b.sollEinheiten() + ".");
        if (p.blaetterGesamt() != null && p.blaetterGesamt() > 0) {
            zeilen.add("Übungsblätter abgegeben: " + p.blaetterErledigt() + " von " + p.blaetterGesamt() + ".");
        }
        if (p.lerntage() > 0) {
            zeilen.add("Lerntage bisher: " + p.lerntage() + ".");
        }
        if (p.tageBisKlausur() != null) {
            zeilen.add("Tage bis zur Klausur: " + p.tageBisKlausur() + ".");
        }
        if (b.sollMin() > b.erledigtMin()) {
            zeilen.add("Noch offen: " + stunden(b.sollMin() - b.erledigtMin()) + " bis zum Ziel.");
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
        String rechnung = b.erledigtEinheiten() + " von " + b.sollEinheiten() + " Lerneinheiten erledigt. Soll: " + b.lp() + " " + Leistungseinheit.name()
                + " ÷ 6 × " + b.stufe().getEinheitenJeBasis() + " Einheiten (" + b.stufe().getAnzeigename() + ", eine Einheit = 2 Stunden). "
                + "Gezählt werden die abgehakten Lerneinheiten des Moduls in diesem Semester.";
        if (!rueckstandZeigen) {
            return rechnung;
        }
        return "Rückstand: Bis heute waren " + b.faelligEinheiten() + " Einheiten des Plans fällig, erledigt sind " + b.erledigtEinheiten() + ". " + rechnung;
    }
}
