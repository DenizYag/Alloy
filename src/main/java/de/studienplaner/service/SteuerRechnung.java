package de.studienplaner.service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Runde 8: Was man aus den Buchungen eines Jahres steuerlich absetzen KÖNNTE und was das etwa bringt (rein, ohne JavaFX und Spring). Eine
 * Schätzung, keine Steuerberatung. Alle Zahlen kommen aus {@link SteuerWerte}; die Angaben zur Person aus {@link Stammdaten}.
 *
 * <p>Rechenweg:
 * <ol>
 *   <li>Jede Ausgabe bekommt einen Posten: gelernt (der Nutzer hat den Empfänger zugeordnet), sonst nach Stichwörtern ({@link #vorschlag}).</li>
 *   <li>Fahrten, Homeoffice, Kontoführung und (ohne Buchung) der Semesterbeitrag kommen aus den Stammdaten dazu.</li>
 *   <li>Gruppen: Werbungskosten (gegen den Arbeitnehmer-Pauschbetrag), Sonderausgaben (gegen den Sonderausgaben-Pauschbetrag; Erststudium
 *   höchstens {@code ausbildungMax}) und Steuerermäßigungen nach § 35a (20 % direkt von der Steuer).</li>
 *   <li>Erstattung etwa = Steuer (mit Kirchensteuer und Soli) nur mit Pauschbeträgen minus Steuer mit den gefundenen Beträgen, dazu § 35a.
 *   Einkommen = Bruttoeinkommen aus den Stammdaten; Vorsorgeaufwendungen fehlen (die Schätzung ist eher zu hoch).</li>
 * </ol>
 * Vereinfachung: Im Erststudium zählen Studium, Fachliteratur und Fahrten zur Uni als Ausbildungskosten (Sonderausgaben), Arbeitsmittel nur
 * ohne Job; im Zweitstudium ist alles Werbungskosten. Ein Minijob ist pauschal versteuert: Werbungskosten wirken dort nicht.
 */
public final class SteuerRechnung {

    /** Wochen mit Fahrten zur Arbeit und zur Uni (Annahme der App, keine Steuerregel; im Tooltip genannt). */
    public static final int ARBEITSWOCHEN = 46;
    public static final int VORLESUNGSWOCHEN = 28;

    public enum Gruppe {
        WERBUNGSKOSTEN("Werbungskosten"), SONDERAUSGABEN("Sonderausgaben"), ERMAESSIGUNG("Steuerermäßigung (§ 35a)"), KEINE("nicht absetzbar");
        private final String text;
        Gruppe(String text) { this.text = text; }
        @Override public String toString() { return text; }
    }

    /** Ein Posten der Steuererklärung; {@code stichwoerter} klein geschrieben, {@code anlage} für die Liste zum Übertragen. */
    public enum Posten {
        ARBEITSMITTEL("Arbeitsmittel", "Anlage N: Arbeitsmittel", List.of("laptop", "notebook", "monitor", "drucker", "tastatur", "headset", "software",
                "microsoft", "adobe", "cyberport", "mediamarkt", "media markt", "saturn", "notebooksbilliger", "schreibtisch", "bürostuhl")),
        FACHLITERATUR("Fachliteratur", "Anlage N: Fachliteratur", List.of("fachbuch", "lehrbuch", "buchhandlung", "thalia", "hugendubel", "lehmanns",
                "springer", "beck-shop", "skript")),
        BEWERBUNG("Bewerbung", "Anlage N: Bewerbungskosten", List.of("bewerbung", "bewerbungsfoto", "fotostudio", "xing", "linkedin premium")),
        STUDIUM("Studium und Weiterbildung", "Anlage N: Fortbildungskosten (Studium)", List.of("semesterbeitrag",
                "studierendenwerk", "studentenwerk", "studiengebühr", "universität", "hochschule", "kursgebühr", "weiterbildung", "sprachkurs")),
        FAHRTEN("Fahrten", "Anlage N: Wege zwischen Wohnung und erster Tätigkeitsstätte", List.of()),
        HOMEOFFICE("Homeoffice", "Anlage N: Tagespauschale Homeoffice", List.of()),
        KONTOFUEHRUNG("Kontoführung", "Anlage N: Kontoführungsgebühren (pauschal)", List.of()),
        VERSICHERUNG("Versicherungen", "Anlage Vorsorgeaufwand: weitere Versicherungen", List.of("haftpflicht", "berufsunfähig", "unfallversicherung")),
        SPENDEN("Spenden", "Anlage Sonderausgaben: Spenden", List.of("spende", "unicef", "ärzte ohne grenzen", "caritas", "diakonie", "wwf",
                "rotes kreuz", "greenpeace", "brot für die welt", "misereor")),
        KIRCHENSTEUER("Kirchensteuer (gezahlt)", "Anlage Sonderausgaben: gezahlte Kirchensteuer", List.of("kirchensteuer", "kirchgeld")),
        HAUSHALTSNAH("Haushaltsnahe Dienste", "Anlage Haushaltsnahe Aufwendungen: Dienstleistungen", List.of("reinigung", "putzhilfe", "hausmeister",
                "gartenpflege", "winterdienst", "helpling", "treppenhaus")),
        HANDWERKER("Handwerker", "Anlage Haushaltsnahe Aufwendungen: Handwerkerleistungen (nur Arbeitskosten)", List.of("handwerker", "elektriker",
                "klempner", "sanitär", "malermeister", "schornsteinfeger", "schlüsseldienst")),
        KEINE("Nicht absetzbar", "", List.of());

        private final String text;
        private final String anlage;
        private final List<String> stichwoerter;

        Posten(String text, String anlage, List<String> stichwoerter) {
            this.text = text;
            this.anlage = anlage;
            this.stichwoerter = stichwoerter;
        }

        public String anlage() {
            return anlage;
        }

        /** Posten, die man einer Buchung geben kann (Fahrten, Homeoffice und Kontoführung kommen aus den Stammdaten). */
        public boolean waehlbar() {
            return this != FAHRTEN && this != HOMEOFFICE && this != KONTOFUEHRUNG;
        }

        @Override
        public String toString() {
            return text;
        }
    }

    /** Eine Ausgabe des Jahres mit ihrem Posten; {@code gelernt} = vom Nutzer zugeordnet. */
    public record Zuordnung(LebenRechnung.Buchung buchung, Posten posten, boolean gelernt) { }

    /** Eine Zeile der Übersicht: Posten, Gruppe, Betrag, Anzahl Buchungen (0 = aus den Stammdaten) und ein kurzer Satz, woher er kommt. */
    public record Zeile(Posten posten, Gruppe gruppe, double betrag, int anzahl, String woher) { }

    /** Eine Zeile zum Übertragen in die Steuererklärung (auch das PDF). */
    public record Uebertrag(String wo, String wert) { }

    /**
     * @param werbungskosten gefunden (vor dem Pauschbetrag)
     * @param mehrAbzug      was über die Pauschbeträge hinausgeht und das Einkommen senkt
     * @param erstattung     etwa so viel bringt das; leer ohne Bruttoeinkommen
     */
    public record Ergebnis(SteuerWerte.Werte werte, List<Zeile> zeilen, double werbungskosten, double sonderausgaben, double ermaessigung,
                           double mehrAbzug, Optional<Double> erstattung, List<String> fehlt, List<String> hinweise, List<Uebertrag> liste) { }

    private SteuerRechnung() {
    }

    /** Vorschlag nach Stichwörtern in Empfänger und Zweck; leer = keiner passt. */
    public static Optional<Posten> vorschlag(String text) {
        if (text == null) {
            return Optional.empty();
        }
        String t = text.toLowerCase(Locale.GERMAN);
        for (Posten p : Posten.values()) {
            if (p.stichwoerter.stream().anyMatch(t::contains)) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    /** Der Posten einer Buchung: gelernt (Schlüssel des Empfängers, {@link FinanzMuster#schluessel}) vor Stichwort; leer = keiner. */
    public static Optional<Zuordnung> zuordnen(LebenRechnung.Buchung b, Map<String, Posten> gelernt) {
        String text = b.notiz() != null && !b.notiz().isBlank() ? b.notiz() : b.rubrik();
        Posten g = gelernt.get(FinanzMuster.schluessel(text));
        if (g != null) {
            return Optional.of(new Zuordnung(b, g, true));
        }
        return vorschlag(text + " " + b.rubrik()).map(p -> new Zuordnung(b, p, false));
    }

    /** Die Gruppe eines Postens für diese Person (Erst- oder Zweitstudium, mit oder ohne Job). */
    public static Gruppe gruppe(Posten p, Stammdaten s) {
        boolean erst = s.studienart() == Stammdaten.Studienart.ERST && s.studium() != Stammdaten.Studium.KEINES;
        boolean job = s.beschaeftigung() != null && s.beschaeftigung() != Stammdaten.Beschaeftigung.KEINE;
        return switch (p) {
            case ARBEITSMITTEL -> erst && !job ? Gruppe.SONDERAUSGABEN : Gruppe.WERBUNGSKOSTEN;
            case FACHLITERATUR, STUDIUM -> erst ? Gruppe.SONDERAUSGABEN : Gruppe.WERBUNGSKOSTEN;
            case BEWERBUNG, HOMEOFFICE, KONTOFUEHRUNG, FAHRTEN -> Gruppe.WERBUNGSKOSTEN;
            case VERSICHERUNG, SPENDEN, KIRCHENSTEUER -> Gruppe.SONDERAUSGABEN;
            case HAUSHALTSNAH, HANDWERKER -> Gruppe.ERMAESSIGUNG;
            case KEINE -> Gruppe.KEINE;
        };
    }

    /** Entfernungspauschale für einen Weg (einfache Strecke, volle Kilometer) an einem Tag. */
    public static double entfernung(double km, SteuerWerte.Werte w) {
        double voll = Math.floor(km);
        return Math.min(voll, 20) * w.entfernungBis20() + Math.max(0, voll - 20) * w.entfernungAb21();
    }

    /**
     * Die ganze Rechnung für ein Jahr.
     *
     * @param ausgaben die Ausgaben des Jahres auf dem gewählten Konto mit ihrem Posten (ohne Posten = nicht dabei)
     */
    public static Ergebnis rechnen(int jahr, Stammdaten s, List<Zuordnung> ausgaben) {
        SteuerWerte.Werte w = SteuerWerte.fuer(jahr);
        Map<Posten, double[]> summe = new EnumMap<>(Posten.class); // [Betrag, Anzahl]
        for (Zuordnung z : ausgaben) {
            if (z.posten() != Posten.KEINE && !z.buchung().einnahme()) {
                double[] a = summe.computeIfAbsent(z.posten(), p -> new double[2]);
                a[0] += z.buchung().betrag().doubleValue();
                a[1]++;
            }
        }
        List<Zeile> zeilen = new ArrayList<>();
        List<String> fehlt = new ArrayList<>();
        List<String> hinweise = new ArrayList<>();
        List<Uebertrag> liste = new ArrayList<>();
        boolean job = s.beschaeftigung() != null && s.beschaeftigung() != Stammdaten.Beschaeftigung.KEINE;
        boolean studiert = s.studium() != null && s.studium() != Stammdaten.Studium.KEINES;
        // 1. aus den Stammdaten: Fahrten zur Arbeit und zur Uni
        double fahrten = 0;
        StringBuilder woherFahrten = new StringBuilder();
        if (job && s.kmArbeit() != null && s.arbeitsTage() != null) {
            int tage = Math.max(0, s.arbeitsTage() - (s.homeofficeTage() == null ? 0 : s.homeofficeTage())) * ARBEITSWOCHEN;
            double b = entfernung(s.kmArbeit(), w) * tage;
            fahrten += b;
            woherFahrten.append("Arbeit ").append(zahl(Math.floor(s.kmArbeit()))).append(" km an ").append(tage).append(" Tagen");
            liste.add(new Uebertrag(Posten.FAHRTEN.anlage() + " (Arbeit)", zahl(Math.floor(s.kmArbeit())) + " km, " + tage + " Tage"));
        } else if (job) {
            fehlt.add("Trag in Einstellungen › Stammdaten den Weg zur Arbeit und die Arbeitstage ein: jeder Kilometer zählt.");
        }
        double fahrtenUni = 0;
        if (studiert && s.kmUni() != null && s.uniTage() != null) {
            int tage = s.uniTage() * VORLESUNGSWOCHEN;
            fahrtenUni = entfernung(s.kmUni(), w) * tage;
            liste.add(new Uebertrag((s.studienart() == Stammdaten.Studienart.ZWEIT ? Posten.FAHRTEN.anlage()
                    : "Anlage Sonderausgaben: Fahrten zur Hochschule") + " (Uni)", zahl(Math.floor(s.kmUni())) + " km, " + tage + " Tage"));
        } else if (studiert) {
            fehlt.add("Trag in Einstellungen › Stammdaten den Weg zur Uni und die Uni-Tage ein.");
        }
        if (fahrten > 0) {
            zeilen.add(new Zeile(Posten.FAHRTEN, Gruppe.WERBUNGSKOSTEN, rund(fahrten), 0, woherFahrten + " (Stammdaten)"));
        }
        if (fahrtenUni > 0) {
            Gruppe g = gruppe(Posten.STUDIUM, s);
            zeilen.add(new Zeile(Posten.FAHRTEN, g, rund(fahrtenUni), 0, "Uni " + zahl(Math.floor(s.kmUni())) + " km an " + s.uniTage() * VORLESUNGSWOCHEN
                    + " Tagen (Stammdaten)"));
        }
        // 2. Homeoffice und Kontoführung
        if (job && s.homeofficeTage() != null && s.homeofficeTage() > 0) {
            int tage = s.homeofficeTage() * ARBEITSWOCHEN;
            double b = Math.min(tage * w.homeofficeTag(), w.homeofficeMax());
            zeilen.add(new Zeile(Posten.HOMEOFFICE, Gruppe.WERBUNGSKOSTEN, b, 0, tage + " Tage × " + zahl(w.homeofficeTag()) + " € (Stammdaten)"));
            liste.add(new Uebertrag(Posten.HOMEOFFICE.anlage(), tage + " Tage"));
        } else if (job && s.homeofficeTage() == null) {
            fehlt.add("Arbeitest du zu Hause? Trag die Homeoffice-Tage ein: " + zahl(w.homeofficeTag()) + " € je Tag.");
        }
        if (job) {
            zeilen.add(new Zeile(Posten.KONTOFUEHRUNG, Gruppe.WERBUNGSKOSTEN, w.kontofuehrung(), 0, "pauschal, ohne Beleg"));
        }
        // 3. Semesterbeitrag aus den Stammdaten, wenn keine Buchung ihn enthält
        if (studiert && !summe.containsKey(Posten.STUDIUM) && s.semesterbeitrag() != null && s.semesterbeitrag() > 0) {
            zeilen.add(new Zeile(Posten.STUDIUM, gruppe(Posten.STUDIUM, s), rund(2 * s.semesterbeitrag()), 0, "2 × Semesterbeitrag (Stammdaten)"));
        }
        // 4. die Buchungen
        summe.forEach((p, a) -> zeilen.add(new Zeile(p, gruppe(p, s), rund(a[0]), (int) a[1], (int) a[1] + ((int) a[1] == 1 ? " Buchung" : " Buchungen"))));
        zeilen.sort(java.util.Comparator.comparing(Zeile::gruppe).thenComparing(Zeile::betrag, java.util.Comparator.reverseOrder()));

        double wk = zeilen.stream().filter(z -> z.gruppe() == Gruppe.WERBUNGSKOSTEN).mapToDouble(Zeile::betrag).sum();
        double saAlle = zeilen.stream().filter(z -> z.gruppe() == Gruppe.SONDERAUSGABEN && z.posten() != Posten.VERSICHERUNG).mapToDouble(Zeile::betrag).sum();
        double ausbildung = zeilen.stream().filter(z -> z.gruppe() == Gruppe.SONDERAUSGABEN && (z.posten() == Posten.STUDIUM || z.posten() == Posten.FAHRTEN
                || z.posten() == Posten.FACHLITERATUR || z.posten() == Posten.ARBEITSMITTEL)).mapToDouble(Zeile::betrag).sum();
        double sa = saAlle - Math.max(0, ausbildung - w.ausbildungMax());
        if (ausbildung > w.ausbildungMax()) {
            hinweise.add("Im Erststudium zählen höchstens " + euro(w.ausbildungMax()) + " Ausbildungskosten im Jahr.");
        }
        double haushalt = summeVon(zeilen, Posten.HAUSHALTSNAH);
        double handwerk = summeVon(zeilen, Posten.HANDWERKER);
        double ermaessigung = Math.min(haushalt * w.haushaltsnahSatz(), w.haushaltsnahMax()) + Math.min(handwerk * w.haushaltsnahSatz(), w.handwerkerMax());
        boolean minijob = s.beschaeftigung() == Stammdaten.Beschaeftigung.MINIJOB;
        double wkMehr = minijob ? 0 : Math.max(0, wk - w.arbeitnehmerPausch());
        double saPausch = s.verheiratet() ? 2 * w.sonderausgabenPausch() : w.sonderausgabenPausch();
        double saMehr = Math.max(0, sa - saPausch);
        double mehr = rund(wkMehr + saMehr);

        // 5. die Erstattung (Grenzrechnung: mit und ohne die Beträge über den Pauschbeträgen)
        Optional<Double> erstattung = Optional.empty();
        if (s.bruttoJahr() == null) {
            fehlt.add(0, "Trag dein Bruttoeinkommen in Einstellungen › Stammdaten ein, dann schätzt die App die Erstattung.");
        } else {
            double einkommen = minijob ? 0 : s.bruttoJahr();
            double basis = Math.max(0, einkommen - w.arbeitnehmerPausch() - saPausch);
            double mit = Math.max(0, einkommen - Math.max(wk, w.arbeitnehmerPausch()) - Math.max(sa, saPausch));
            if (minijob) {
                mit = basis;
            }
            double vorher = gesamtSteuer(basis, s, w);
            double nachher = gesamtSteuer(mit, s, w);
            double est = SteuerWerte.einkommensteuer(mit, w, s.verheiratet());
            erstattung = Optional.of(rund(Math.max(0, vorher - nachher) + Math.min(ermaessigung, est)));
            if (einkommen <= w.grundfreibetrag() && mehr > 0) {
                hinweise.add("Dein Einkommen liegt unter dem Grundfreibetrag (" + euro(w.grundfreibetrag()) + "): Steuer zahlst du ohnehin kaum.");
            }
        }
        if (minijob) {
            hinweise.add("Ein Minijob ist pauschal versteuert: Werbungskosten senken dort keine Steuer.");
        }
        if (s.studienart() == Stammdaten.Studienart.ZWEIT && studiert && wk > (s.bruttoJahr() == null ? 0 : s.bruttoJahr())) {
            hinweise.add("Zweitstudium: Kosten über deinem Einkommen kannst du als Verlust ins nächste Jahr tragen. Gib dafür eine"
                    + " Steuererklärung ab, auch ohne Steuer.");
        } else if (s.studienart() == Stammdaten.Studienart.ERST && studiert && ausbildung > 0) {
            hinweise.add("Erststudium: Die Kosten wirken nur in einem Jahr mit Einkommen (kein Verlustvortrag).");
        }
        if (!minijob && wk > 0 && wk < w.arbeitnehmerPausch()) {
            fehlt.add("Noch " + euro(w.arbeitnehmerPausch() - wk) + " bis über den Arbeitnehmer-Pauschbetrag (" + euro(w.arbeitnehmerPausch())
                    + "): erst darüber bringt jeder Beleg etwas.");
        }
        if (summe.isEmpty()) {
            fehlt.add("Ordne Buchungen zu (Spalte „Steuer“). Die App lernt die Empfänger.");
        }
        if (ausgaben.stream().anyMatch(z -> z.posten() == Posten.ARBEITSMITTEL && z.buchung().betrag().doubleValue() > w.gwgBrutto())) {
            hinweise.add("Arbeitsmittel über " + euro(w.gwgBrutto()) + " werden über mehrere Jahre verteilt; die App zählt den ganzen Betrag.");
        }
        if (summeVon(zeilen, Posten.VERSICHERUNG) > 0) {
            hinweise.add("Versicherungen wirken oft nicht: Kranken- und Pflegeversicherung füllen den Höchstbetrag meist schon. Die App rechnet sie nicht ein.");
        }
        if (summeVon(zeilen, Posten.SPENDEN) > 0) {
            hinweise.add("Spenden: Zuwendungsbestätigung aufheben; bei kleinen Beträgen reicht oft der Kontoauszug.");
        }
        if (handwerk > 0) {
            hinweise.add("Handwerker: nur die Arbeitskosten zählen, nicht das Material, und nur per Überweisung.");
        }
        if (w.geschaetzt()) {
            hinweise.add(0, "Für " + jahr + " sind die Steuerwerte noch nicht geprüft; die App nimmt die von " + (jahr < 2025 ? 2025 : 2026) + ".");
        }
        for (Zeile z : zeilen) {
            if (z.posten() != Posten.FAHRTEN && z.posten() != Posten.HOMEOFFICE && z.gruppe() != Gruppe.KEINE) {
                liste.add(new Uebertrag(wo(z), euro(z.betrag())));
            }
        }
        return new Ergebnis(w, List.copyOf(zeilen), rund(wk), rund(sa), rund(ermaessigung), mehr, erstattung, List.copyOf(fehlt), List.copyOf(hinweise),
                List.copyOf(liste));
    }

    /** Wo eine Zeile in der Steuererklärung steht: im Erststudium die Ausbildungskosten, im Zweitstudium die Fortbildungskosten. */
    static String wo(Zeile z) {
        if (z.gruppe() == Gruppe.SONDERAUSGABEN && (z.posten() == Posten.STUDIUM || z.posten() == Posten.FACHLITERATUR || z.posten() == Posten.ARBEITSMITTEL)) {
            return "Anlage Sonderausgaben: Kosten der Erstausbildung (" + z.posten() + ")";
        }
        if (z.posten() == Posten.STUDIUM) {
            return "Anlage N: Fortbildungskosten (Studium)";
        }
        return z.posten().anlage();
    }

    /** Einkommensteuer mit Kirchensteuer (nach den Stammdaten) und Soli auf ein zu versteuerndes Einkommen. */
    static double gesamtSteuer(double zvE, Stammdaten s, SteuerWerte.Werte w) {
        double est = SteuerWerte.einkommensteuer(zvE, w, s.verheiratet());
        double kirche = Boolean.TRUE.equals(s.kirchensteuer()) ? est * SteuerWerte.kirchensteuerSatz(s.bundesland(), w) : 0;
        return est + kirche + SteuerWerte.soli(est, w, s.verheiratet());
    }

    private static double summeVon(List<Zeile> zeilen, Posten p) {
        return zeilen.stream().filter(z -> z.posten() == p).mapToDouble(Zeile::betrag).sum();
    }

    private static double rund(double d) {
        return Math.round(d * 100) / 100.0;
    }

    private static String zahl(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : LebenRechnung.zahl(d, 2);
    }

    public static String euro(double d) {
        return FinanzPrognose.euro(d);
    }
}
