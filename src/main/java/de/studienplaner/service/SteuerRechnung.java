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
 *   Einkommen = Bruttoeinkommen aus den Stammdaten minus Vorsorgeaufwand ({@link NettoRechnung#vorsorgeaufwand}, Runde 9). Mit der
 *   einbehaltenen Lohnsteuer aus den Stammdaten: Erstattung = einbehalten − berechnete Steuer (genauer).</li>
 * </ol>
 * Vereinfachung: Im Erststudium zählen Studium, Fachliteratur und Fahrten zur Uni als Ausbildungskosten (Sonderausgaben), Arbeitsmittel nur
 * ohne Job; im Zweitstudium ist alles Werbungskosten. Ein Minijob ist pauschal versteuert: Werbungskosten wirken dort nicht.
 */
public final class SteuerRechnung {

    /** Wochen mit Fahrten zur Arbeit und zur Uni (Annahme der App, keine Steuerregel; im Tooltip genannt). */
    public static final int ARBEITSWOCHEN = 46;
    public static final int VORLESUNGSWOCHEN = 28;
    /** Handy und Internet ohne Nachweis (Verwaltungspraxis, Quelle in {@link SteuerWerte}). */
    static final double TELEFON_ANTEIL = 0.20;
    static final double TELEFON_MAX_MONAT = 20;

    public enum Gruppe {
        WERBUNGSKOSTEN(Sprache.t("Werbungskosten", "Work-related expenses")), SONDERAUSGABEN(Sprache.t("Sonderausgaben", "Special expenses")),
        ERMAESSIGUNG(Sprache.t("Steuerermäßigung (§ 35a)", "Tax reduction (§ 35a)")), KEINE(Sprache.t("nicht absetzbar", "not deductible"));
        private final String text;
        Gruppe(String text) { this.text = text; }
        @Override public String toString() { return text; }
    }

    /** " Buchung" bzw. " Buchungen" (Einzahl nur bei 1). */
    private static String buchungenText(int anzahl) {
        return Sprache.englisch() ? (anzahl == 1 ? " entry" : " entries") : anzahl == 1 ? " Buchung" : " Buchungen";
    }

    /** Ein Posten der Steuererklärung; {@code stichwoerter} klein geschrieben, {@code anlage} für die Liste zum Übertragen. */
    public enum Posten {
        ARBEITSMITTEL(Sprache.t("Arbeitsmittel", "Work equipment"), Sprache.t("Anlage N: Arbeitsmittel", "Anlage N: Work equipment"),
                Sprache.t("Laptop, Software, Schreibtisch: was du für Job oder Studium brauchst. Über 952 €"
                + " über mehrere Jahre verteilt.", "Laptop, software, desk: what you need for work or studies. Above €952"
                + " spread over several years."), List.of("laptop", "notebook", "monitor", "drucker", "tastatur", "headset", "software", "microsoft",
                "adobe", "cyberport", "mediamarkt", "media markt", "saturn", "notebooksbilliger", "schreibtisch", "bürostuhl")),
        FACHLITERATUR(Sprache.t("Fachliteratur", "Professional literature"), Sprache.t("Anlage N: Fachliteratur", "Anlage N: Professional literature"),
                Sprache.t("Fachbücher und Skripte für Job oder Studium.", "Textbooks and lecture notes for work or studies."), List.of("fachbuch", "lehrbuch",
                "buchhandlung", "thalia", "hugendubel", "lehmanns", "springer", "beck-shop", "skript")),
        BEWERBUNG(Sprache.t("Bewerbung", "Applications"), Sprache.t("Anlage N: Bewerbungskosten", "Anlage N: Application costs"),
                Sprache.t("Fotos, Mappen, Portale: auch ohne Erfolg absetzbar.", "Photos, folders, portals: deductible even without success."), List.of("bewerbung",
                "bewerbungsfoto", "fotostudio", "xing", "linkedin premium")),
        STUDIUM(Sprache.t("Studium und Weiterbildung", "Studies and training"), Sprache.t("Anlage N: Fortbildungskosten (Studium)", "Anlage N: Training costs (studies)"),
                Sprache.t("Semesterbeitrag, Kurse, Weiterbildung.", "Semester fee, courses, further training."), List.of(
                "semesterbeitrag", "studierendenwerk", "studentenwerk", "studiengebühr", "universität", "hochschule", "kursgebühr", "weiterbildung",
                "sprachkurs", "fortbildung", "seminar")),
        OEPNV(Sprache.t("Bus und Bahn", "Bus and train"), Sprache.t("Anlage N: Aufwendungen für öffentliche Verkehrsmittel", "Anlage N: Public transport expenses"),
                Sprache.t("Tickets zur Arbeit zählen, soweit sie mehr kosten als die"
                + " Entfernungspauschale (§ 9 Abs. 2 EStG).", "Tickets to work count insofar as they cost more than the"
                + " commuting allowance (§ 9 Abs. 2 EStG)."), List.of("deutschlandticket", "deutschland-ticket", "monatskarte", "jobticket", "semesterticket")),
        TELEFON(Sprache.t("Handy und Internet", "Phone and internet"), Sprache.t("Anlage N: Telekommunikation", "Anlage N: Telecommunications"),
                Sprache.t("Ohne Nachweis 20 % der Rechnung, höchstens 20 € im Monat.", "Without proof 20 % of the bill, at most €20 per month."), List.of("vodafone",
                "telekom", "congstar", "o2 ", "1&1", "fraenk", "drillisch")),
        GEWERKSCHAFT(Sprache.t("Gewerkschaft und Berufsverband", "Union and professional association"),
                Sprache.t("Anlage N: Beiträge zu Berufsverbänden", "Anlage N: Professional association fees"),
                Sprache.t("Beiträge zu Gewerkschaft oder Berufsverband.", "Fees for a union or professional association."),
                List.of("gewerkschaft", "ver.di", "verdi", "ig metall", "berufsverband")),
        ARBEITSKLEIDUNG(Sprache.t("Arbeitskleidung", "Work clothing"), Sprache.t("Anlage N: Typische Berufskleidung", "Anlage N: Typical work clothing"),
                Sprache.t("Nur typische Berufskleidung (Kittel, Sicherheitsschuhe), keine"
                + " Alltagskleidung.", "Only typical work clothing (lab coat, safety shoes), no"
                + " everyday clothing."), List.of("berufskleidung", "arbeitskleidung", "sicherheitsschuh", "arbeitsschuh", "kittel")),
        UMZUG(Sprache.t("Umzug für den Job", "Move for the job"), Sprache.t("Anlage N: Umzugskosten", "Anlage N: Moving costs"),
                Sprache.t("Nur wenn du wegen des Jobs umziehst.", "Only if you move because of the job."), List.of("umzugsunternehmen", "umzugskosten",
                "umzugshelfer")),
        FAHRTEN(Sprache.t("Fahrten", "Trips"), Sprache.t("Anlage N: Wege zwischen Wohnung und erster Tätigkeitsstätte", "Anlage N: Commute between home and first workplace"),
                Sprache.t("Entfernungspauschale je Arbeits- oder Uni-Tag.", "Commuting allowance per work or university day."), List.of()),
        HOMEOFFICE(Sprache.t("Homeoffice", "Home office"), Sprache.t("Anlage N: Tagespauschale Homeoffice", "Anlage N: Daily flat rate home office"),
                Sprache.t("6 € je Tag zu Hause, höchstens 1.260 € im Jahr.", "€6 per day at home, at most €1,260 per year."), List.of()),
        KONTOFUEHRUNG(Sprache.t("Kontoführung", "Account fees"), Sprache.t("Anlage N: Kontoführungsgebühren (pauschal)", "Anlage N: Account fees (flat rate)"),
                Sprache.t("16 € pauschal ohne Beleg, wenn du einen Job hast.", "€16 flat rate without receipt if you have a job."), List.of()),
        VERSICHERUNG(Sprache.t("Versicherungen", "Insurance"), Sprache.t("Anlage Vorsorgeaufwand: weitere Versicherungen", "Anlage Vorsorgeaufwand: other insurance"),
                Sprache.t("Haftpflicht, Berufsunfähigkeit, Unfall: zählen nur, soweit"
                + " Kranken- und Pflegeversicherung den Höchstbetrag nicht schon füllen.", "Liability, disability, accident: count only insofar as"
                + " health and care insurance do not already fill the maximum amount."), List.of("haftpflicht", "berufsunfähig", "unfallversicherung")),
        SPENDEN(Sprache.t("Spenden", "Donations"), Sprache.t("Anlage Sonderausgaben: Spenden", "Anlage Sonderausgaben: Donations"),
                Sprache.t("Spenden an anerkannte Organisationen; Bestätigung aufheben.", "Donations to recognized organizations; keep the confirmation."), List.of("spende", "unicef",
                "ärzte ohne grenzen", "caritas", "diakonie", "wwf", "rotes kreuz", "greenpeace", "brot für die welt", "misereor")),
        KIRCHENSTEUER(Sprache.t("Kirchensteuer (gezahlt)", "Church tax (paid)"), Sprache.t("Anlage Sonderausgaben: gezahlte Kirchensteuer", "Anlage Sonderausgaben: church tax paid"),
                Sprache.t("Gezahlte Kirchensteuer zählt als Sonderausgabe.", "Church tax paid counts as a special expense."),
                List.of("kirchensteuer", "kirchgeld")),
        HAUSHALTSNAH(Sprache.t("Haushaltsnahe Dienste", "Household services"),
                Sprache.t("Anlage Haushaltsnahe Aufwendungen: Dienstleistungen", "Anlage Haushaltsnahe Aufwendungen: services"),
                Sprache.t("20 % der Arbeitskosten direkt von der Steuer;"
                + " auch Hausmeister, Treppenhaus und Garten aus der Nebenkostenabrechnung.", "20 % of the labor costs directly off the tax;"
                + " also caretaker, stairwell and garden from the utility bill."), List.of("reinigung", "putzhilfe", "hausmeister",
                "gartenpflege", "winterdienst", "helpling", "treppenhaus")),
        HANDWERKER(Sprache.t("Handwerker", "Tradespeople"),
                Sprache.t("Anlage Haushaltsnahe Aufwendungen: Handwerkerleistungen (nur Arbeitskosten)", "Anlage Haushaltsnahe Aufwendungen: tradesperson services (labor costs only)"),
                Sprache.t("20 % der Arbeitskosten, nur per"
                + " Überweisung.", "20 % of the labor costs, only by"
                + " bank transfer."), List.of("handwerker", "elektriker", "klempner", "sanitär", "malermeister", "schornsteinfeger", "schlüsseldienst")),
        KEINE(Sprache.t("Nicht absetzbar", "Not deductible"), "", "", List.of());

        private final String text;
        private final String anlage;
        private final String grund;
        private final List<String> stichwoerter;

        Posten(String text, String anlage, String grund, List<String> stichwoerter) {
            this.text = text;
            this.anlage = anlage;
            this.grund = grund;
            this.stichwoerter = stichwoerter;
        }

        public String anlage() {
            return anlage;
        }

        /** Runde 9: kurze Begründung für den Tooltip (warum und wie viel zählt). */
        public String grund() {
            return grund;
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

    /**
     * Eine Zeile zum Übertragen in die Steuererklärung (auch das PDF). Runde 9: {@code kurz} = kurzer Name für die Seite; die amtliche
     * Bezeichnung mit Anlage ({@code wo}) steht im Tooltip und im PDF.
     */
    public record Uebertrag(String kurz, String wo, String wert) { }

    /**
     * Runde 9 (G2): Buchungen zum Zuordnen, je Empfänger und Posten eine Zeile („Fachbücher · 4 Buchungen · 112 €“); {@code gelernt} = von dir
     * bestätigt (grün), sonst ein Vorschlag (orange, ein Klick bestätigt) oder keiner.
     */
    public record Empfaengergruppe(String schluessel, String wer, Posten posten, boolean gelernt, List<Zuordnung> buchungen, double summe) {
        public String text() {
            return wer + " · " + buchungen.size() + buchungenText(buchungen.size()) + " · " + euro(summe);
        }
    }

    /** Runde 9: die Buchungen gruppiert nach Empfänger und Posten, größte Summe zuerst. */
    public static List<Empfaengergruppe> gruppen(List<Zuordnung> zuordnungen) {
        Map<String, List<Zuordnung>> je = new java.util.LinkedHashMap<>();
        for (Zuordnung z : zuordnungen) {
            String text = z.buchung().notiz() != null && !z.buchung().notiz().isBlank() ? z.buchung().notiz() : z.buchung().rubrik();
            je.computeIfAbsent(FinanzMuster.schluessel(text) + "|" + z.posten() + "|" + z.gelernt(), k -> new ArrayList<>()).add(z);
        }
        List<Empfaengergruppe> g = new ArrayList<>();
        je.forEach((k, liste) -> {
            Zuordnung erste = liste.get(0);
            String text = erste.buchung().notiz() != null && !erste.buchung().notiz().isBlank() ? erste.buchung().notiz() : erste.buchung().rubrik();
            double summe = liste.stream().mapToDouble(z -> z.buchung().betrag().doubleValue()).sum();
            g.add(new Empfaengergruppe(k.substring(0, k.indexOf('|')), FinanzMuster.wer(text), erste.posten(), erste.gelernt(), List.copyOf(liste), rund(summe)));
        });
        g.sort(java.util.Comparator.comparing(Empfaengergruppe::summe).reversed());
        return g;
    }

    /** Runde 9: Kategorie → Posten (zweite Stufe der Vorschläge, nach dem gelernten Empfänger, vor den Stichwörtern). */
    static final Map<String, Posten> KATEGORIE = Map.of("lernmaterial", Posten.FACHLITERATUR, "handy und internet", Posten.TELEFON,
            "versicherung", Posten.VERSICHERUNG, "spenden", Posten.SPENDEN, "spende", Posten.SPENDEN);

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
        if (!FinanzKategorien.zaehlt(b)) {
            return Optional.empty(); // Runde 9: Umbuchung und Sparen sind nie absetzbar
        }
        String text = b.notiz() != null && !b.notiz().isBlank() ? b.notiz() : b.rubrik();
        Posten g = gelernt.get(FinanzMuster.schluessel(text));
        if (g != null) {
            return Optional.of(new Zuordnung(b, g, true));
        }
        // Runde 9: gelernter Empfänger, dann Kategorie, dann Stichwörter im Verwendungszweck
        Posten k = b.rubrik() == null ? null : KATEGORIE.get(b.rubrik().toLowerCase(Locale.GERMAN));
        if (k != null) {
            return Optional.of(new Zuordnung(b, k, false));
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
            case BEWERBUNG, HOMEOFFICE, KONTOFUEHRUNG, FAHRTEN, OEPNV, TELEFON, GEWERKSCHAFT, ARBEITSKLEIDUNG, UMZUG -> Gruppe.WERBUNGSKOSTEN;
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
        return rechnen(jahr, s, 12, ausgaben);
    }

    /** P1: wie oben; {@code monate} = Monate mit Beschäftigung, auf die sich das Brutto verteilt (Minijob-Regel, Beiträge). */
    public static Ergebnis rechnen(int jahr, Stammdaten s, int monate, List<Zuordnung> ausgaben) {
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
        int tageArbeit = job && s.arbeitsTage() != null ? Math.max(0, s.arbeitsTage() - (s.homeofficeTage() == null ? 0 : s.homeofficeTage())) * ARBEITSWOCHEN : 0;
        if (job && s.kmArbeit() != null && s.arbeitsTage() != null && tageArbeit > 0 && s.kmArbeit() >= 1) {
            double b = entfernung(s.kmArbeit(), w) * tageArbeit;
            fahrten += b;
            woherFahrten.append(Sprache.t("Arbeit ", "Work ")).append(zahl(Math.floor(s.kmArbeit()))).append(Sprache.t(" km an ", " km on ")).append(tageArbeit)
                    .append(Sprache.t(" Tagen", " days"));
            liste.add(new Uebertrag(Sprache.t("Weg zur Arbeit", "Commute to work"), Posten.FAHRTEN.anlage() + Sprache.t(" (Arbeit)", " (work)"),
                    zahl(Math.floor(s.kmArbeit())) + " km, " + tageArbeit + Sprache.t(" Tage", " days")));
        } else if (job && (s.kmArbeit() == null || s.arbeitsTage() == null)) {
            fehlt.add(Sprache.t("Trag in Einstellungen › Stammdaten den Weg zur Arbeit und die Arbeitstage ein: jeder Kilometer zählt.",
                    "Enter the commute to work and the working days in Settings › Personal details: every kilometer counts."));
        }
        double fahrtenUni = 0;
        if (studiert && s.kmUni() != null && s.uniTage() != null && s.uniTage() > 0 && s.kmUni() >= 1) {
            int tage = s.uniTage() * VORLESUNGSWOCHEN;
            fahrtenUni = entfernung(s.kmUni(), w) * tage;
            liste.add(new Uebertrag(Sprache.t("Weg zur Uni", "Commute to university"), (s.studienart() == Stammdaten.Studienart.ZWEIT ? Posten.FAHRTEN.anlage()
                    : Sprache.t("Anlage Sonderausgaben: Fahrten zur Hochschule", "Anlage Sonderausgaben: trips to the university")) + Sprache.t(" (Uni)", " (university)"),
                    zahl(Math.floor(s.kmUni())) + " km, " + tage + Sprache.t(" Tage", " days")));
        } else if (studiert && (s.kmUni() == null || s.uniTage() == null)) {
            fehlt.add(Sprache.t("Trag in Einstellungen › Stammdaten den Weg zur Uni und die Uni-Tage ein.",
                    "Enter the commute to university and the university days in Settings › Personal details."));
        }
        if (fahrten > 0) {
            zeilen.add(new Zeile(Posten.FAHRTEN, Gruppe.WERBUNGSKOSTEN, rund(fahrten), 0, woherFahrten + Sprache.t(" (Stammdaten)", " (personal details)")));
        }
        if (fahrtenUni > 0) {
            Gruppe g = gruppe(Posten.STUDIUM, s);
            zeilen.add(new Zeile(Posten.FAHRTEN, g, rund(fahrtenUni), 0, Sprache.englisch()
                    ? "University " + zahl(Math.floor(s.kmUni())) + " km on " + s.uniTage() * VORLESUNGSWOCHEN + " days (personal details)"
                    : "Uni " + zahl(Math.floor(s.kmUni())) + " km an " + s.uniTage() * VORLESUNGSWOCHEN + " Tagen (Stammdaten)"));
        }
        // 2. Homeoffice und Kontoführung
        if (job && s.homeofficeTage() != null && s.homeofficeTage() > 0) {
            int tage = s.homeofficeTage() * ARBEITSWOCHEN;
            double b = Math.min(tage * w.homeofficeTag(), w.homeofficeMax());
            zeilen.add(new Zeile(Posten.HOMEOFFICE, Gruppe.WERBUNGSKOSTEN, b, 0, tage + Sprache.t(" Tage × ", " days × ") + zahl(w.homeofficeTag())
                    + Sprache.t(" € (Stammdaten)", " € (personal details)")));
            liste.add(new Uebertrag(Posten.HOMEOFFICE.toString(), Posten.HOMEOFFICE.anlage(), tage + Sprache.t(" Tage", " days")));
        } else if (job && s.homeofficeTage() == null) {
            fehlt.add(Sprache.englisch() ? "Do you work from home? Enter the home office days: " + zahl(w.homeofficeTag()) + " € per day."
                    : "Arbeitest du zu Hause? Trag die Homeoffice-Tage ein: " + zahl(w.homeofficeTag()) + " € je Tag.");
        }
        if (job) {
            zeilen.add(new Zeile(Posten.KONTOFUEHRUNG, Gruppe.WERBUNGSKOSTEN, w.kontofuehrung(), 0, Sprache.t("pauschal, ohne Beleg", "flat rate, no receipt")));
        }
        // 3. Semesterbeitrag aus den Stammdaten, wenn keine Buchung ihn enthält
        if (studiert && !summe.containsKey(Posten.STUDIUM) && s.semesterbeitrag() != null && s.semesterbeitrag() > 0) {
            zeilen.add(new Zeile(Posten.STUDIUM, gruppe(Posten.STUDIUM, s), rund(2 * s.semesterbeitrag()), 0,
                    Sprache.t("2 × Semesterbeitrag (Stammdaten)", "2 × semester fee (personal details)")));
        }
        // 4. die Buchungen; Runde 9: Handy und Internet 20 % (höchstens 20 € im Monat), Bus und Bahn nur, soweit über der Pauschale
        double[] telefon = summe.get(Posten.TELEFON);
        if (telefon != null) {
            telefon[0] = Math.min(telefon[0] * TELEFON_ANTEIL, TELEFON_MAX_MONAT * 12);
        }
        double[] oepnv = summe.get(Posten.OEPNV);
        if (oepnv != null) {
            oepnv[0] = Math.max(0, oepnv[0] - fahrten);
            if (oepnv[0] == 0) {
                summe.remove(Posten.OEPNV);
            }
        }
        summe.forEach((p, a) -> zeilen.add(new Zeile(p, gruppe(p, s), rund(a[0]), (int) a[1], (int) a[1] + buchungenText((int) a[1]))));
        zeilen.sort(java.util.Comparator.comparing(Zeile::gruppe).thenComparing(Zeile::betrag, java.util.Comparator.reverseOrder()));

        double wk = zeilen.stream().filter(z -> z.gruppe() == Gruppe.WERBUNGSKOSTEN).mapToDouble(Zeile::betrag).sum();
        double saAlle = zeilen.stream().filter(z -> z.gruppe() == Gruppe.SONDERAUSGABEN && z.posten() != Posten.VERSICHERUNG).mapToDouble(Zeile::betrag).sum();
        double ausbildung = zeilen.stream().filter(z -> z.gruppe() == Gruppe.SONDERAUSGABEN && (z.posten() == Posten.STUDIUM || z.posten() == Posten.FAHRTEN
                || z.posten() == Posten.FACHLITERATUR || z.posten() == Posten.ARBEITSMITTEL)).mapToDouble(Zeile::betrag).sum();
        double sa = saAlle - Math.max(0, ausbildung - w.ausbildungMax());
        if (ausbildung > w.ausbildungMax()) {
            hinweise.add(Sprache.englisch() ? "For a first degree, at most " + euro(w.ausbildungMax()) + " of training costs count per year."
                    : "Im Erststudium zählen höchstens " + euro(w.ausbildungMax()) + " Ausbildungskosten im Jahr.");
        }
        double haushalt = summeVon(zeilen, Posten.HAUSHALTSNAH);
        double handwerk = summeVon(zeilen, Posten.HANDWERKER);
        double ermaessigung = Math.min(haushalt * w.haushaltsnahSatz(), w.haushaltsnahMax()) + Math.min(handwerk * w.haushaltsnahSatz(), w.handwerkerMax());
        boolean minijob = NettoRechnung.istMinijob(s, s.bruttoJahr() == null ? 0 : s.bruttoJahr(), monate, jahr);
        double wkMehr = minijob ? 0 : Math.max(0, wk - w.arbeitnehmerPausch());
        // Runde 10: ohne das Einkommen des Partners rechnet die App wie bei der Einzelveranlagung (kein Splitting, einfache Pauschbeträge)
        double saPausch = w.sonderausgabenPausch();
        if (s.verheiratet()) {
            hinweise.add(Sprache.t("Verheiratet: Das Einkommen deines Partners fehlt der App. Gerechnet ist wie bei der Einzelveranlagung; gemeinsam"
                    + " (Splitting) kann es anders aussehen.", "Married: the app does not know your partner's income. It calculates as for separate assessment; joint"
                    + " assessment (splitting) may look different."));
        }
        double saMehr = Math.max(0, sa - saPausch);
        double mehr = rund(wkMehr + saMehr);

        // 5. die Erstattung. Runde 9: mit dem Vorsorgeaufwand (Rente, Kranken, Pflege, Arbeitslosen, weitere Versicherungen im Höchstbetrag);
        // mit der einbehaltenen Lohnsteuer (Lohnsteuerbescheinigung) genau = einbehalten − Steuer, sonst Grenzrechnung über den Pauschbeträgen
        Optional<Double> erstattung = Optional.empty();
        if (s.bruttoJahr() == null) {
            fehlt.add(0, Sprache.t("Trag dein Bruttoeinkommen in Einstellungen › Stammdaten ein, dann schätzt die App die Erstattung.",
                    "Enter your gross income in Settings › Personal details and the app estimates the refund."));
        } else {
            double einkommen = minijob ? 0 : s.bruttoJahr();
            double vorsorge = minijob ? 0 : NettoRechnung.vorsorgeaufwand(NettoRechnung.jahr(einkommen, monate, s, jahr, java.time.LocalDate.of(jahr, 12, 31)),
                    summeVon(zeilen, Posten.VERSICHERUNG), SteuerWerte.sozial(jahr));
            double basis = Math.max(0, einkommen - w.arbeitnehmerPausch() - saPausch - vorsorge);
            double mit = Math.max(0, einkommen - Math.max(wk, w.arbeitnehmerPausch()) - Math.max(sa, saPausch) - vorsorge);
            if (minijob) {
                mit = basis;
            }
            double est = SteuerWerte.einkommensteuer(mit, w, false);
            double minderung = Math.min(ermaessigung, est);
            if (s.lohnsteuerEinbehalten() != null && !minijob) {
                erstattung = Optional.of(rund(Math.max(0, s.lohnsteuerEinbehalten() - (est - minderung))));
            } else {
                erstattung = Optional.of(rund(Math.max(0, gesamtSteuer(basis, s, w) - gesamtSteuer(mit, s, w)) + minderung));
                if (!minijob) {
                    hinweise.add(Sprache.t("Die App schätzt die Lohnsteuer. Trag die einbehaltene Lohnsteuer aus der Lohnsteuerbescheinigung in den Stammdaten"
                            + " ein, dann wird es genauer.", "The app estimates the income tax. Enter the tax withheld from your payroll tax certificate in your personal details"
                            + " to make it more accurate."));
                }
            }
            boolean erst = s.studienart() == Stammdaten.Studienart.ERST && studiert;
            if (mit <= w.grundfreibetrag() && erst && ausbildung > 0) {
                hinweise.add(0, Sprache.englisch()
                        ? "After all deductions your income is below the basic allowance (" + euro(w.grundfreibetrag()) + "): the"
                                + " study costs bring nothing this year (for a first degree there is no loss carryforward)."
                        : "Dein Einkommen liegt nach allen Abzügen unter dem Grundfreibetrag (" + euro(w.grundfreibetrag()) + "): Die"
                        + " Studienkosten bringen dieses Jahr nichts (im Erststudium gibt es keinen Verlustvortrag).");
            } else if (mit <= w.grundfreibetrag() && mehr > 0 && !(s.studienart() == Stammdaten.Studienart.ZWEIT && studiert)) {
                hinweise.add(Sprache.englisch()
                        ? "After all deductions your income is below the basic allowance (" + euro(w.grundfreibetrag()) + "): you hardly pay"
                                + " any tax anyway."
                        : "Dein Einkommen liegt nach allen Abzügen unter dem Grundfreibetrag (" + euro(w.grundfreibetrag()) + "): Steuer zahlst"
                        + " du ohnehin kaum.");
            }
        }
        if (minijob) {
            hinweise.add(Sprache.t("Ein Minijob ist pauschal versteuert: Werbungskosten senken dort keine Steuer.",
                    "A Minijob is taxed at a flat rate: work-related expenses do not lower tax there."));
        }
        if (s.studienart() == Stammdaten.Studienart.ZWEIT && studiert && wk > (s.bruttoJahr() == null ? 0 : s.bruttoJahr())) {
            hinweise.add(Sprache.t("Zweitstudium: Kosten über deinem Einkommen kannst du als Verlust ins nächste Jahr tragen. Gib dafür eine"
                    + " Steuererklärung ab, auch ohne Steuer.", "Second degree: costs above your income can be carried forward as a loss to the next year. File a"
                    + " tax return for that, even without tax."));
        } else if (s.studienart() == Stammdaten.Studienart.ERST && studiert && ausbildung > 0
                && hinweise.stream().noneMatch(x -> x.contains("Studienkosten") || x.contains("study costs"))) {
            hinweise.add(Sprache.t("Erststudium: Die Kosten wirken nur in einem Jahr mit Einkommen (kein Verlustvortrag).",
                    "First degree: the costs only count in a year with income (no loss carryforward)."));
        }
        if (!minijob && wk > 0 && wk < w.arbeitnehmerPausch()) {
            fehlt.add(Sprache.englisch()
                    ? euro(w.arbeitnehmerPausch() - wk) + " more to exceed the employee flat-rate allowance (" + euro(w.arbeitnehmerPausch())
                            + "): only above it does every receipt help."
                    : "Noch " + euro(w.arbeitnehmerPausch() - wk) + " bis über den Arbeitnehmer-Pauschbetrag (" + euro(w.arbeitnehmerPausch())
                    + "): erst darüber bringt jeder Beleg etwas.");
        }
        if (summe.isEmpty()) {
            fehlt.add(Sprache.t("Ordne Buchungen zu (Spalte „Steuer“). Die App lernt die Empfänger.",
                    "Assign entries (column “Tax”). The app learns the payees."));
        }
        if (ausgaben.stream().anyMatch(z -> z.posten() == Posten.ARBEITSMITTEL && z.buchung().betrag().doubleValue() > w.gwgBrutto())) {
            hinweise.add(Sprache.englisch() ? "Work equipment above " + euro(w.gwgBrutto()) + " is spread over several years; the app counts the full amount."
                    : "Arbeitsmittel über " + euro(w.gwgBrutto()) + " werden über mehrere Jahre verteilt; die App zählt den ganzen Betrag.");
        }
        if (summeVon(zeilen, Posten.VERSICHERUNG) > 0) {
            hinweise.add(Sprache.t("Versicherungen wirken oft nicht: Kranken- und Pflegeversicherung füllen den Höchstbetrag meist schon. Die App rechnet nur"
                    + " den Rest bis zum Höchstbetrag.", "Insurance often has no effect: health and care insurance usually already fill the maximum amount. The app only counts"
                    + " the remainder up to the maximum."));
        }
        if (summeVon(zeilen, Posten.SPENDEN) > 0) {
            hinweise.add(Sprache.t("Spenden: Zuwendungsbestätigung aufheben; bei kleinen Beträgen reicht oft der Kontoauszug.",
                    "Donations: keep the donation receipt; for small amounts the bank statement is often enough."));
        }
        if (handwerk > 0) {
            hinweise.add(Sprache.t("Handwerker: nur die Arbeitskosten zählen, nicht das Material, und nur per Überweisung.",
                    "Tradespeople: only labor costs count, not materials, and only by bank transfer."));
        }
        SteuerWerte.fehlendText(jahr).ifPresent(t -> hinweise.add(0, t)); // Runde 9: sichtbar, wenn für das Jahr Werte fehlen
        for (Zeile z : zeilen) {
            if (z.posten() != Posten.FAHRTEN && z.posten() != Posten.HOMEOFFICE && z.gruppe() != Gruppe.KEINE && z.betrag() > 0) {
                liste.add(new Uebertrag(z.posten().toString(), wo(z), euro(z.betrag())));
            }
        }
        return new Ergebnis(w, List.copyOf(zeilen), rund(wk), rund(sa), rund(ermaessigung), mehr, erstattung, List.copyOf(fehlt), List.copyOf(hinweise),
                List.copyOf(liste));
    }

    /** Wo eine Zeile in der Steuererklärung steht: im Erststudium die Ausbildungskosten, im Zweitstudium die Fortbildungskosten. */
    static String wo(Zeile z) {
        if (z.gruppe() == Gruppe.SONDERAUSGABEN && (z.posten() == Posten.STUDIUM || z.posten() == Posten.FACHLITERATUR || z.posten() == Posten.ARBEITSMITTEL)) {
            return Sprache.t("Anlage Sonderausgaben: Kosten der Erstausbildung (", "Anlage Sonderausgaben: costs of initial training (") + z.posten() + ")";
        }
        if (z.posten() == Posten.STUDIUM) {
            return Sprache.t("Anlage N: Fortbildungskosten (Studium)", "Anlage N: Training costs (studies)");
        }
        return z.posten().anlage();
    }

    /** Einkommensteuer mit Kirchensteuer (nach den Stammdaten) und Soli auf ein zu versteuerndes Einkommen. */
    static double gesamtSteuer(double zvE, Stammdaten s, SteuerWerte.Werte w) {
        double est = SteuerWerte.einkommensteuer(zvE, w, false);
        double kirche = Boolean.TRUE.equals(s.kirchensteuer()) ? est * SteuerWerte.kirchensteuerSatz(s.bundesland(), w) : 0;
        return est + kirche + SteuerWerte.soli(est, w, false);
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
