package de.studienplaner.service;

import java.time.LocalDate;
import java.time.Period;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Runde 8: Was der Nutzer als Person angibt (Einstellungen › Stammdaten), an einer Stelle für Jobs, Finanzen, Steuern und Lifestyle (rein,
 * ohne JavaFX und Spring). Größe und Geschlecht stehen weiter bei den Körperdaten (eine Quelle, {@link LebenService#koerper}); das Alter kommt aus
 * dem Geburtsdatum. Keine Steuer-ID, keine IBAN, keine Sozialversicherungsnummer. Die Werte bleiben lokal und kommen nie in Logs.
 * Gespeichert je Feld unter DATEN_STAMM_… ({@link #alsTexte}, {@link #ausTexten}); leere Felder sind null.
 */
public record Stammdaten(LocalDate geburtsdatum, Familienstand familienstand, Integer kinder, Bundesland bundesland, Boolean kirchensteuer,
                         Integer steuerklasse, Krankenversicherung kv, String kasse, Double zusatzbeitrag, Double pkvBeitrag, Boolean rentenpflicht,
                         Studium studium, Studienart studienart, Beschaeftigung beschaeftigung, Double bruttoJahr, String wohnort, Double kmUni,
                         Double kmArbeit, Verkehrsmittel verkehrsmittel, Integer uniTage, Integer arbeitsTage, Integer homeofficeTage,
                         Double semesterbeitrag, Boolean bafoeg, Double lohnsteuerEinbehalten, Boolean bruttoVonHand, Mehr mehr) {

    /** Runde 10: nie null (ohne Angaben {@link Mehr#LEER}). */
    public Stammdaten {
        mehr = mehr == null ? Mehr.LEER : mehr;
    }

    /** Ohne die Angaben aus Runde 10 ({@link Mehr}). */
    public Stammdaten(LocalDate geburtsdatum, Familienstand familienstand, Integer kinder, Bundesland bundesland, Boolean kirchensteuer,
                      Integer steuerklasse, Krankenversicherung kv, String kasse, Double zusatzbeitrag, Double pkvBeitrag, Boolean rentenpflicht,
                      Studium studium, Studienart studienart, Beschaeftigung beschaeftigung, Double bruttoJahr, String wohnort, Double kmUni,
                      Double kmArbeit, Verkehrsmittel verkehrsmittel, Integer uniTage, Integer arbeitsTage, Integer homeofficeTage,
                      Double semesterbeitrag, Boolean bafoeg, Double lohnsteuerEinbehalten, Boolean bruttoVonHand) {
        this(geburtsdatum, familienstand, kinder, bundesland, kirchensteuer, steuerklasse, kv, kasse, zusatzbeitrag, pkvBeitrag, rentenpflicht, studium,
                studienart, beschaeftigung, bruttoJahr, wohnort, kmUni, kmArbeit, verkehrsmittel, uniTage, arbeitsTage, homeofficeTage, semesterbeitrag,
                bafoeg, lohnsteuerEinbehalten, bruttoVonHand, Mehr.LEER);
    }

    /**
     * Runde 10: Angaben, die etwas speisen (nichts doppelt): Wohnsituation (BAföG-Wohnpauschale, Tipps), BAföG mit Betrag, Ende der
     * Bewilligung, Darlehensanteil und Förderungshöchstdauer (Einnahme, Warnungen, Kredite), Notgroschen in Monaten (Vermögensaufbau),
     * Kindergeld und Unterhalt (Einnahmen, wenn nicht im Kontoauszug), Ernährungsform und Unverträglichkeiten (Anzeige bei Ernährung),
     * Schlafziel (Schlafschuld). Gesundheitsangaben bleiben lokal und kommen nie in Logs.
     */
    public record Mehr(Wohnsituation wohnsituation, Double bafoegBetrag, LocalDate bafoegBis, Integer bafoegDarlehen, Integer bafoegHoechstdauer,
                       Integer notgroschenMonate, Boolean kindergeld, Double unterhalt, Ernaehrung ernaehrung, String unvertraeglich,
                       Double schlafziel) {

        public static final Mehr LEER = new Mehr(null, null, null, null, null, null, null, null, null, null, null);
        /** Standard, wenn nichts angegeben ist (Tooltip): die Hälfte ist Darlehen; Notgroschen drei Monate; Schlaf acht Stunden. */
        public static final int DARLEHEN_STANDARD = 50;
        public static final int NOTGROSCHEN_STANDARD = 3;
        public static final double SCHLAF_STANDARD = 8;

        public int darlehenProzent() {
            return bafoegDarlehen == null ? DARLEHEN_STANDARD : bafoegDarlehen;
        }

        public int notgroschen() {
            return notgroschenMonate == null ? NOTGROSCHEN_STANDARD : notgroschenMonate;
        }

        public double schlafStunden() {
            return schlafziel == null ? SCHLAF_STANDARD : schlafziel;
        }

        Optional<String> fehler() {
            if (bafoegBetrag != null && (bafoegBetrag < 0 || bafoegBetrag > 2000)) {
                return Optional.of(Sprache.t("BAföG liegt zwischen 0 und 2.000 € im Monat.", "BAföG is between €0 and €2,000 per month."));
            }
            if (bafoegDarlehen != null && (bafoegDarlehen < 0 || bafoegDarlehen > 100)) {
                return Optional.of(Sprache.t("Der Darlehensanteil liegt zwischen 0 und 100 %.", "The loan share is between 0 and 100 %."));
            }
            if (bafoegHoechstdauer != null && (bafoegHoechstdauer < 1 || bafoegHoechstdauer > 20)) {
                return Optional.of(Sprache.t("Die Förderungshöchstdauer liegt zwischen 1 und 20 Semestern.", "The maximum funding period is between 1 and 20 semesters."));
            }
            if (notgroschenMonate != null && (notgroschenMonate < 0 || notgroschenMonate > 24)) {
                return Optional.of(Sprache.t("Notgroschen: 0 bis 24 Monate.", "Emergency fund: 0 to 24 months."));
            }
            if (unterhalt != null && (unterhalt < 0 || unterhalt > 10_000)) {
                return Optional.of(Sprache.t("Der Unterhalt liegt zwischen 0 und 10.000 € im Monat.", "Maintenance is between €0 and €10,000 per month."));
            }
            if (schlafziel != null && (schlafziel < 4 || schlafziel > 12)) {
                return Optional.of(Sprache.t("Das Schlafziel liegt zwischen 4 und 12 Stunden.", "The sleep goal is between 4 and 12 hours."));
            }
            if (unvertraeglich != null && unvertraeglich.strip().length() > 120) {
                return Optional.of(Sprache.t("Unverträglichkeiten: höchstens 120 Zeichen.", "Intolerances: at most 120 characters."));
            }
            return Optional.empty();
        }

        void inTexte(Map<String, String> m) {
            m.put("WOHNSITUATION", t(wohnsituation));
            m.put("BAFOEG_BETRAG", t(bafoegBetrag));
            m.put("BAFOEG_BIS", t(bafoegBis));
            m.put("BAFOEG_DARLEHEN", t(bafoegDarlehen));
            m.put("BAFOEG_HOECHSTDAUER", t(bafoegHoechstdauer));
            m.put("NOTGROSCHEN", t(notgroschenMonate));
            m.put("KINDERGELD", t(kindergeld));
            m.put("UNTERHALT", t(unterhalt));
            m.put("ERNAEHRUNG", t(ernaehrung));
            m.put("UNVERTRAEGLICH", unvertraeglich == null ? "" : unvertraeglich.strip());
            m.put("SCHLAFZIEL", t(schlafziel));
        }

        static Mehr ausTexten(Map<String, String> m) {
            return new Mehr(aufz(Wohnsituation.class, m.get("WOHNSITUATION")), zahl(m.get("BAFOEG_BETRAG")), datum(m.get("BAFOEG_BIS")),
                    ganz(m.get("BAFOEG_DARLEHEN")), ganz(m.get("BAFOEG_HOECHSTDAUER")), ganz(m.get("NOTGROSCHEN")), jaNein(m.get("KINDERGELD")),
                    zahl(m.get("UNTERHALT")), aufz(Ernaehrung.class, m.get("ERNAEHRUNG")), text(m.get("UNVERTRAEGLICH")), zahl(m.get("SCHLAFZIEL")));
        }
    }

    public enum Wohnsituation {
        ALLEIN(Sprache.t("allein", "alone")), WG(Sprache.t("in einer WG", "in a shared flat")), ELTERN(Sprache.t("bei den Eltern", "with parents")),
        PARTNER(Sprache.t("mit Partner oder Partnerin", "with partner"));
        private final String text;
        Wohnsituation(String text) { this.text = text; }
        @Override public String toString() { return text; }
    }

    public enum Ernaehrung {
        ALLES(Sprache.t("isst alles", "eats everything")), VEGETARISCH(Sprache.t("vegetarisch", "vegetarian")), VEGAN("vegan"),
        PESCETARISCH(Sprache.t("pescetarisch", "pescatarian"));
        private final String text;
        Ernaehrung(String text) { this.text = text; }
        @Override public String toString() { return text; }
    }

    /** Runde 10: dieselben Angaben mit anderen {@link Mehr}-Angaben. */
    public Stammdaten mitMehr(Mehr neu) {
        return new Stammdaten(geburtsdatum, familienstand, kinder, bundesland, kirchensteuer, steuerklasse, kv, kasse, zusatzbeitrag, pkvBeitrag,
                rentenpflicht, studium, studienart, beschaeftigung, bruttoJahr, wohnort, kmUni, kmArbeit, verkehrsmittel, uniTage, arbeitsTage,
                homeofficeTage, semesterbeitrag, bafoeg, lohnsteuerEinbehalten, bruttoVonHand, neu);
    }

    /**
     * Ohne die Felder aus Runde 9 ({@code lohnsteuerEinbehalten}: aus der Lohnsteuerbescheinigung, dann ist die Erstattung genauer;
     * {@code bruttoVonHand}: das Brutto ist überschrieben, sonst kommt es aus den Job-Profilen).
     */
    public Stammdaten(LocalDate geburtsdatum, Familienstand familienstand, Integer kinder, Bundesland bundesland, Boolean kirchensteuer,
                      Integer steuerklasse, Krankenversicherung kv, String kasse, Double zusatzbeitrag, Double pkvBeitrag, Boolean rentenpflicht,
                      Studium studium, Studienart studienart, Beschaeftigung beschaeftigung, Double bruttoJahr, String wohnort, Double kmUni,
                      Double kmArbeit, Verkehrsmittel verkehrsmittel, Integer uniTage, Integer arbeitsTage, Integer homeofficeTage,
                      Double semesterbeitrag, Boolean bafoeg) {
        this(geburtsdatum, familienstand, kinder, bundesland, kirchensteuer, steuerklasse, kv, kasse, zusatzbeitrag, pkvBeitrag, rentenpflicht, studium,
                studienart, beschaeftigung, bruttoJahr, wohnort, kmUni, kmArbeit, verkehrsmittel, uniTage, arbeitsTage, homeofficeTage, semesterbeitrag,
                bafoeg, null, null, Mehr.LEER);
    }

    /** Runde 9: dieselben Angaben mit einem anderen Brutto im Jahr (aus den Job-Profilen berechnet). */
    public Stammdaten mitBrutto(Double brutto) {
        return new Stammdaten(geburtsdatum, familienstand, kinder, bundesland, kirchensteuer, steuerklasse, kv, kasse, zusatzbeitrag, pkvBeitrag,
                rentenpflicht, studium, studienart, beschaeftigung, brutto, wohnort, kmUni, kmArbeit, verkehrsmittel, uniTage, arbeitsTage,
                homeofficeTage, semesterbeitrag, bafoeg, lohnsteuerEinbehalten, bruttoVonHand, mehr);
    }

    public enum Familienstand {
        LEDIG(Sprache.t("ledig", "single")), VERHEIRATET(Sprache.t("verheiratet oder eingetragene Partnerschaft", "married or civil partnership")),
        GESCHIEDEN(Sprache.t("geschieden", "divorced")), VERWITWET(Sprache.t("verwitwet", "widowed"));
        private final String text;
        Familienstand(String text) { this.text = text; }
        @Override public String toString() { return text; }
    }

    /** Die 16 Länder; Kirchensteuer 8 % in Bayern und Baden-Württemberg, sonst 9 % ({@link SteuerWerte}). */
    public enum Bundesland {
        BADEN_WUERTTEMBERG("Baden-Württemberg"), BAYERN(Sprache.t("Bayern", "Bavaria")), BERLIN("Berlin"), BRANDENBURG("Brandenburg"), BREMEN("Bremen"),
        HAMBURG("Hamburg"), HESSEN(Sprache.t("Hessen", "Hesse")), MECKLENBURG_VORPOMMERN(Sprache.t("Mecklenburg-Vorpommern", "Mecklenburg-Western Pomerania")),
        NIEDERSACHSEN(Sprache.t("Niedersachsen", "Lower Saxony")), NORDRHEIN_WESTFALEN(Sprache.t("Nordrhein-Westfalen", "North Rhine-Westphalia")),
        RHEINLAND_PFALZ(Sprache.t("Rheinland-Pfalz", "Rhineland-Palatinate")), SAARLAND("Saarland"), SACHSEN(Sprache.t("Sachsen", "Saxony")),
        SACHSEN_ANHALT(Sprache.t("Sachsen-Anhalt", "Saxony-Anhalt")), SCHLESWIG_HOLSTEIN("Schleswig-Holstein"), THUERINGEN(Sprache.t("Thüringen", "Thuringia"));
        private final String text;
        Bundesland(String text) { this.text = text; }
        @Override public String toString() { return text; }
    }

    public enum Krankenversicherung {
        GESETZLICH(Sprache.t("gesetzlich", "statutory")), FAMILIE(Sprache.t("gesetzlich, familienversichert", "statutory, family insurance")),
        STUDENTISCH(Sprache.t("gesetzlich, studentisch", "statutory, student")), PRIVAT(Sprache.t("privat", "private"));
        private final String text;
        Krankenversicherung(String text) { this.text = text; }
        @Override public String toString() { return text; }
    }

    public enum Studium {
        VOLLZEIT(Sprache.t("Vollzeitstudium", "Full-time studies")), TEILZEIT(Sprache.t("Teilzeitstudium", "Part-time studies")),
        KEINES(Sprache.t("kein Studium", "no studies"));
        private final String text;
        Studium(String text) { this.text = text; }
        @Override public String toString() { return text; }
    }

    /** Erststudium: Kosten sind Sonderausgaben (höchstens {@link SteuerWerte.Werte#ausbildungMax}); Zweitstudium: Werbungskosten, Verlustvortrag. */
    public enum Studienart {
        ERST(Sprache.t("Erststudium", "First degree")),
        ZWEIT(Sprache.t("Zweitstudium (nach Ausbildung oder Abschluss)", "Second degree (after training or a degree)"));
        private final String text;
        Studienart(String text) { this.text = text; }
        @Override public String toString() { return text; }
    }

    public enum Beschaeftigung {
        KEINE(Sprache.t("keine", "none")), MINIJOB("Minijob"), WERKSTUDENT(Sprache.t("Werkstudent", "Working student")),
        TEILZEIT(Sprache.t("Teilzeit", "Part-time")), VOLLZEIT(Sprache.t("Vollzeit", "Full-time"));
        private final String text;
        Beschaeftigung(String text) { this.text = text; }
        @Override public String toString() { return text; }
    }

    public enum Verkehrsmittel {
        AUTO(Sprache.t("Auto", "Car")), OEPNV(Sprache.t("Bus und Bahn", "Bus and train")), FAHRRAD(Sprache.t("Fahrrad", "Bicycle")),
        FUSS(Sprache.t("zu Fuß", "On foot")), MOTORRAD(Sprache.t("Motorrad oder Roller", "Motorbike or scooter"));
        private final String text;
        Verkehrsmittel(String text) { this.text = text; }
        @Override public String toString() { return text; }
    }

    /** Vor jedem Feld im Speicher (DATEN_STAMM_…); die eine Stelle für alle Dienste, die Stammdaten lesen. */
    public static final String PRAEFIX = "STAMM_";

    /** Nichts angegeben. */
    public static final Stammdaten LEER = new Stammdaten(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
            null, null, null, null, null, null, null, null, null, null, null);

    /** Alter in ganzen Jahren am Tag {@code heute}; leer ohne Geburtsdatum. */
    public Optional<Integer> alter(LocalDate heute) {
        return geburtsdatum == null ? Optional.empty() : Optional.of(Period.between(geburtsdatum, heute).getYears());
    }

    public boolean verheiratet() {
        return familienstand == Familienstand.VERHEIRATET;
    }

    /** Der erste Fehler (unmögliche Werte werden nicht gespeichert); leer = in Ordnung. */
    public Optional<String> fehler(LocalDate heute) {
        if (geburtsdatum != null && (geburtsdatum.isAfter(heute.minusYears(14)) || geburtsdatum.isBefore(heute.minusYears(120)))) {
            return Optional.of(Sprache.t("Das Geburtsdatum passt nicht (14 bis 120 Jahre).", "The date of birth does not fit (14 to 120 years)."));
        }
        if (kinder != null && (kinder < 0 || kinder > 15)) {
            return Optional.of(Sprache.t("Kinder: 0 bis 15.", "Children: 0 to 15."));
        }
        if (steuerklasse != null && (steuerklasse < 1 || steuerklasse > 6)) {
            return Optional.of(Sprache.t("Die Steuerklasse ist 1 bis 6.", "The tax class is 1 to 6."));
        }
        if (zusatzbeitrag != null && (zusatzbeitrag < 0 || zusatzbeitrag > 6)) {
            return Optional.of(Sprache.t("Der Zusatzbeitrag liegt zwischen 0 und 6 %.", "The additional contribution is between 0 and 6 %."));
        }
        if (pkvBeitrag != null && (pkvBeitrag < 0 || pkvBeitrag > 3000)) {
            return Optional.of(Sprache.t("Der Beitrag zur privaten Versicherung liegt zwischen 0 und 3.000 € im Monat.",
                    "The private insurance premium is between €0 and €3,000 per month."));
        }
        if (bruttoJahr != null && (bruttoJahr < 0 || bruttoJahr > 1_000_000)) {
            return Optional.of(Sprache.t("Das Bruttoeinkommen liegt zwischen 0 und 1.000.000 € im Jahr.", "Gross income is between €0 and €1,000,000 per year."));
        }
        for (Double km : new Double[] {kmUni, kmArbeit}) {
            if (km != null && (km < 0 || km > 500)) {
                return Optional.of(Sprache.t("Der Weg liegt zwischen 0 und 500 km.", "The distance is between 0 and 500 km."));
            }
        }
        for (Integer t : new Integer[] {uniTage, arbeitsTage, homeofficeTage}) {
            if (t != null && (t < 0 || t > 7)) {
                return Optional.of(Sprache.t("Tage je Woche: 0 bis 7.", "Days per week: 0 to 7."));
            }
        }
        if (homeofficeTage != null && arbeitsTage != null && homeofficeTage > arbeitsTage) {
            return Optional.of(Sprache.t("Homeoffice-Tage sind ein Teil der Arbeitstage.", "Home office days are part of the working days."));
        }
        if (kasse != null && kasse.strip().length() > 60 || wohnort != null && wohnort.strip().length() > 60) {
            return Optional.of(Sprache.t("Kasse und Wohnort: höchstens 60 Zeichen.", "Insurer and place of residence: at most 60 characters."));
        }
        if (lohnsteuerEinbehalten != null && (lohnsteuerEinbehalten < 0 || lohnsteuerEinbehalten > 500_000)) {
            return Optional.of(Sprache.t("Die einbehaltene Lohnsteuer liegt zwischen 0 und 500.000 €.", "The income tax withheld is between €0 and €500,000."));
        }
        if (semesterbeitrag != null && (semesterbeitrag < 0 || semesterbeitrag > 5000)) {
            return Optional.of(Sprache.t("Der Semesterbeitrag liegt zwischen 0 und 5.000 €.", "The semester fee is between €0 and €5,000."));
        }
        return mehr.fehler();
    }

    // ---------------------------------------------------------------- Speichern als Texte (je Feld ein Schlüssel)

    /** Feld → Text (leer = nicht angegeben). Die Schlüssel sind fest; neue Felder kommen nur dazu. */
    public Map<String, String> alsTexte() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("GEBURTSDATUM", t(geburtsdatum));
        m.put("FAMILIENSTAND", t(familienstand));
        m.put("KINDER", t(kinder));
        m.put("BUNDESLAND", t(bundesland));
        m.put("KIRCHENSTEUER", t(kirchensteuer));
        m.put("STEUERKLASSE", t(steuerklasse));
        m.put("KV", t(kv));
        m.put("KASSE", kasse == null ? "" : kasse.strip());
        m.put("ZUSATZBEITRAG", t(zusatzbeitrag));
        m.put("PKV_BEITRAG", t(pkvBeitrag));
        m.put("RENTENPFLICHT", t(rentenpflicht));
        m.put("STUDIUM", t(studium));
        m.put("STUDIENART", t(studienart));
        m.put("BESCHAEFTIGUNG", t(beschaeftigung));
        m.put("BRUTTO_JAHR", t(bruttoJahr));
        m.put("WOHNORT", wohnort == null ? "" : wohnort.strip());
        m.put("KM_UNI", t(kmUni));
        m.put("KM_ARBEIT", t(kmArbeit));
        m.put("VERKEHRSMITTEL", t(verkehrsmittel));
        m.put("UNI_TAGE", t(uniTage));
        m.put("ARBEITS_TAGE", t(arbeitsTage));
        m.put("HOMEOFFICE_TAGE", t(homeofficeTage));
        m.put("SEMESTERBEITRAG", t(semesterbeitrag));
        m.put("BAFOEG", t(bafoeg));
        m.put("LOHNSTEUER_EINBEHALTEN", t(lohnsteuerEinbehalten));
        m.put("BRUTTO_VON_HAND", t(bruttoVonHand));
        mehr.inTexte(m);
        return m;
    }

    private static String t(Object o) {
        return o == null ? "" : o instanceof Enum<?> e ? e.name() : o.toString();
    }

    /** Umkehrung von {@link #alsTexte}; Unlesbares wird zu null (nie ein Fehler beim Laden). */
    public static Stammdaten ausTexten(Map<String, String> m) {
        return new Stammdaten(datum(m.get("GEBURTSDATUM")), aufz(Familienstand.class, m.get("FAMILIENSTAND")), ganz(m.get("KINDER")),
                aufz(Bundesland.class, m.get("BUNDESLAND")), jaNein(m.get("KIRCHENSTEUER")), ganz(m.get("STEUERKLASSE")),
                aufz(Krankenversicherung.class, m.get("KV")), text(m.get("KASSE")), zahl(m.get("ZUSATZBEITRAG")), zahl(m.get("PKV_BEITRAG")),
                jaNein(m.get("RENTENPFLICHT")), aufz(Studium.class, m.get("STUDIUM")), aufz(Studienart.class, m.get("STUDIENART")),
                aufz(Beschaeftigung.class, m.get("BESCHAEFTIGUNG")), zahl(m.get("BRUTTO_JAHR")), text(m.get("WOHNORT")), zahl(m.get("KM_UNI")),
                zahl(m.get("KM_ARBEIT")), aufz(Verkehrsmittel.class, m.get("VERKEHRSMITTEL")), ganz(m.get("UNI_TAGE")), ganz(m.get("ARBEITS_TAGE")),
                ganz(m.get("HOMEOFFICE_TAGE")), zahl(m.get("SEMESTERBEITRAG")), jaNein(m.get("BAFOEG")), zahl(m.get("LOHNSTEUER_EINBEHALTEN")),
                jaNein(m.get("BRUTTO_VON_HAND")), Mehr.ausTexten(m));
    }

    private static String text(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static LocalDate datum(String s) {
        try {
            return s == null || s.isBlank() ? null : LocalDate.parse(s);
        } catch (RuntimeException unlesbar) {
            return null;
        }
    }

    private static Integer ganz(String s) {
        try {
            return s == null || s.isBlank() ? null : Integer.valueOf(s);
        } catch (NumberFormatException unlesbar) {
            return null;
        }
    }

    private static Double zahl(String s) {
        try {
            return s == null || s.isBlank() ? null : Double.valueOf(s);
        } catch (NumberFormatException unlesbar) {
            return null;
        }
    }

    private static Boolean jaNein(String s) {
        return s == null || s.isBlank() ? null : Boolean.valueOf(s);
    }

    private static <E extends Enum<E>> E aufz(Class<E> art, String s) {
        try {
            return s == null || s.isBlank() ? null : Enum.valueOf(art, s);
        } catch (IllegalArgumentException unlesbar) {
            return null;
        }
    }
}
