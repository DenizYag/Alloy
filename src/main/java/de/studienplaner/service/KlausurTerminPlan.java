package de.studienplaner.service;

import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Versuchsergebnis;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Die Regeln des Klausur-Termin-Imports: aus den gelesenen und vom Nutzer geänderten Zeilen wird je Zeile ein {@link Ergebnis}
 * (gesperrt, Fehler je Zelle, Aktion, Termin, Versuchsnummer). Reine Logik: der Stand der
 * Module und die Regeln des Services kommen als Parameter.
 */
public final class KlausurTerminPlan {

    /** Eine Zeile der Vorschau; die Felder ändert der Nutzer (Termin null = automatisch). */
    public static final class Zeile {
        public final KlausurTerminParser.Pruefung quelle;
        public Long modulId;
        public Pruefungsform art;
        public LocalDate datum;
        public LocalTime uhrzeit;
        public String ort;
        public Integer termin;
        /** Nummer des Versuchs; null = die nächste nach den vorhandenen. */
        public Integer versuchNr;
        public boolean gewaehlt;
        public boolean ersetzen;

        /** Das Kürzel der Zeile, sonst die Nummer (so nennen sie Tabelle und Fehlertexte). */
        public String name() {
            return quelle.kuerzel() != null ? quelle.kuerzel() : quelle.nummer();
        }

        /** Das Modul beim Einlesen (für "Zeile zurücksetzen"). */
        private final Long ursprungModulId;

        public Zeile(KlausurTerminParser.Pruefung quelle, Long modulId) {
            this.quelle = quelle;
            this.modulId = modulId;
            this.ursprungModulId = modulId;
            this.art = quelle.art();
            this.datum = quelle.datum();
            this.uhrzeit = quelle.uhrzeit();
            this.ort = quelle.ort();
            this.gewaehlt = true;
        }

        /** Hat der Nutzer etwas an der Zeile geändert (gegenüber dem gelesenen Text und der ersten Zuordnung)? */
        public boolean geaendert() {
            return geaendertOhneVersuchNr() || versuchNr != null;
        }

        /** Wie {@link #geaendert}, aber die Versuchsnummer zählt nicht: Bei einem vorhandenen Eintrag wird sie nur angezeigt, nie gespeichert. */
        public boolean geaendertOhneVersuchNr() {
            return !java.util.Objects.equals(datum, quelle.datum()) || !java.util.Objects.equals(uhrzeit, quelle.uhrzeit())
                    || !java.util.Objects.equals(ort == null || ort.isBlank() ? null : ort.strip(),
                    quelle.ort() == null || quelle.ort().isBlank() ? null : quelle.ort().strip())
                    || art != quelle.art() || termin != null || !java.util.Objects.equals(modulId, ursprungModulId);
        }

        /** Gibt der Zeile ihre Ausgangswerte zurück (Text aus Stine, Modul der Zuordnung); die Wahl bleibt. */
        public void zuruecksetzen() {
            modulId = ursprungModulId;
            art = quelle.art();
            datum = quelle.datum();
            uhrzeit = quelle.uhrzeit();
            ort = quelle.ort();
            termin = null;
            versuchNr = null;
            ersetzen = false;
        }
    }

    /** @param nr die Nummer des Versuchs im Modul (0 = unbekannt) */
    public record VersuchStand(Long id, Versuchsergebnis ergebnis, int termin, LocalDate datum, LocalTime uhrzeit, String ort, int nr,
                               Double note) {
        public VersuchStand(Long id, Versuchsergebnis ergebnis, int termin, LocalDate datum, LocalTime uhrzeit, String ort, int nr) {
            this(id, ergebnis, termin, datum, uhrzeit, ort, nr, null);
        }

        public VersuchStand(Long id, Versuchsergebnis ergebnis, int termin, LocalDate datum) {
            this(id, ergebnis, termin, datum, null, null, 0, null);
        }
    }

    /**
     * @param imSemester  die Versuche des Moduls im gewählten Semester
     * @param fehlversuche Zahl der Versuche mit Nicht bestanden (für den Text "x von y verbraucht")
     */
    public record ModulStand(Long id, String name, String kuerzel, Pruefungsform art, boolean bestanden, int versuche, int maxVersuche,
                             List<VersuchStand> imSemester, int fehlversuche) {
        public ModulStand(Long id, String name, String kuerzel, Pruefungsform art, boolean bestanden, int versuche, int maxVersuche,
                          List<VersuchStand> imSemester) {
            this(id, name, kuerzel, art, bestanden, versuche, maxVersuche, imSemester,
                    (int) imSemester.stream().filter(v -> v.ergebnis() == Versuchsergebnis.NICHT_BESTANDEN).count());
        }

        /** Der Name für Texte: Kürzel, sonst Name. */
        public String anzeige() {
            return kuerzel == null || kuerzel.isBlank() ? name : kuerzel;
        }
    }

    /** Die Regeln des Services, die vom Stand der Datenbank abhängen. */
    public interface Regeln {
        /** Meldung, wenn der Termin im Semester nicht angelegt werden darf (Voraussetzungen, Versuche ...), sonst null. */
        String einplanFehler(Long modulId, int termin);

        /** Meldung, wenn das Datum nicht in der Prüfungsphase liegt, sonst null. */
        String datumFehler(LocalDate datum);

        /** Was ein neuer Termin am Datum mit dem geplanten Versuch des Moduls macht (Regel "ein geplanter Versuch je Modul"). */
        default GeplantRegel.Folge geplantFolge(Long modulId, LocalDate datum) {
            return new GeplantRegel.Folge(GeplantRegel.Aktion.KEINE, null, 0, null, 0, 0, null);
        }

        /** Wie oben mit dem Termin des neuen Versuchs (ein früherer Termin mit kleinerer Nummer neben einem späteren geplanten ist erlaubt). */
        default GeplantRegel.Folge geplantFolge(Long modulId, LocalDate datum, int termin) {
            return geplantFolge(modulId, datum);
        }

        /** Was die Änderung des Datums eines vorhandenen geplanten Versuchs mit einem anderen geplanten Termin macht (nur Durchfallen zählt). */
        default GeplantRegel.Folge geplantAendern(Long versuchId, LocalDate datum) {
            return new GeplantRegel.Folge(GeplantRegel.Aktion.KEINE, null, 0, null, 0, 0, null);
        }

        /** Was das Löschen des Ergebnisses dieses Versuchs mit einem Termin am Datum macht, gerechnet "als wäre er geplant" (fällt ein anderer durch?). */
        default GeplantRegel.Folge geplantNachLoeschen(Long versuchId, LocalDate datum) {
            return new GeplantRegel.Folge(GeplantRegel.Aktion.KEINE, null, 0, null, 0, 0, null);
        }

        /** Der Hinweis, dass derselbe Termin (Datum, Uhrzeit) schon in einem anderen Semester des Moduls steht (nur Warnung, sperrt nie); sonst null. */
        default String gleicherTermin(Long modulId, LocalDate datum, LocalTime uhrzeit) {
            return null;
        }

        /** Der Hinweis "Voraussetzung fehlt: ...", wenn das Modul im gewählten Semester eingeplant würde und seine angelegten Voraussetzungen fehlen; sonst null. */
        default String voraussetzungsWarnung(Long modulId) {
            return null;
        }
    }

    public enum Aktion { NEU, ERSETZEN, KEINE }

    /**
     * @param sperre         Grund, warum die Zeile nicht gewählt werden kann (Haken gesperrt), sonst null
     * @param modulFehler    Zelle Modul rot
     * @param datumFehler    Zelle Datum rot
     * @param terminFehler   Zelle Termin rot
     * @param artAbweichung  Zelle Art rot (sperrt nicht, löst die Warnung beim Übernehmen aus)
     * @param frageErsetzen  gleiches Datum wie ein geplanter Versuch
     * @param hinweis        neutraler Hinweis für die Spalte Status
     * @param neuFehlversuch Regel X: der neue Termin liegt vor einem späteren Termin mit Ergebnis und wird als Nicht bestanden gespeichert
     * @param hinweisText    Regel X: der spätere Termin ist noch geplant (nur ein Hinweis, nichts wird geändert)
     * @param datumAendert   der vorhandene Eintrag bekommt ein anderes Datum (Regel Y, ersetzen)
     * @param voraussetzung  Warnung "Voraussetzung fehlt: ..." (orange, sperrt nie), null = keine oder nicht angelegt
     * @param gleicherTermin Warnung "Dieser Termin steht schon in ..." (Zelle Datum orange, sperrt nie), null = keine
     */
    public record Ergebnis(Aktion aktion, String sperre, String modulFehler, String datumFehler, String terminFehler, boolean artAbweichung,
                           boolean frageErsetzen, String hinweis, int termin, int versuchNr, Long ersetzeVersuchId, String versuchFehler,
                           boolean terminAendern, boolean verschiebt, String warnText, String loeschtErgebnis, boolean neuFehlversuch,
                           String hinweisText, boolean datumAendert, String voraussetzung, String gleicherTermin) {

        public Ergebnis(Aktion aktion, String sperre, String modulFehler, String datumFehler, String terminFehler, boolean artAbweichung,
                        boolean frageErsetzen, String hinweis, int termin, int versuchNr, Long ersetzeVersuchId, String versuchFehler,
                        boolean terminAendern, boolean verschiebt, String warnText, String loeschtErgebnis, boolean neuFehlversuch,
                        String hinweisText, boolean datumAendert, String voraussetzung) {
            this(aktion, sperre, modulFehler, datumFehler, terminFehler, artAbweichung, frageErsetzen, hinweis, termin, versuchNr,
                    ersetzeVersuchId, versuchFehler, terminAendern, verschiebt, warnText, loeschtErgebnis, neuFehlversuch, hinweisText,
                    datumAendert, voraussetzung, null);
        }

        public Ergebnis(Aktion aktion, String sperre, String modulFehler, String datumFehler, String terminFehler, boolean artAbweichung,
                        boolean frageErsetzen, String hinweis, int termin, int versuchNr, Long ersetzeVersuchId, String versuchFehler,
                        boolean terminAendern, boolean verschiebt, String warnText, String loeschtErgebnis, boolean neuFehlversuch,
                        String hinweisText, boolean datumAendert) {
            this(aktion, sperre, modulFehler, datumFehler, terminFehler, artAbweichung, frageErsetzen, hinweis, termin, versuchNr,
                    ersetzeVersuchId, versuchFehler, terminAendern, verschiebt, warnText, loeschtErgebnis, neuFehlversuch, hinweisText,
                    datumAendert, null, null);
        }

        public Ergebnis(Aktion aktion, String sperre, String modulFehler, String datumFehler, String terminFehler, boolean artAbweichung,
                        boolean frageErsetzen, String hinweis, int termin, int versuchNr, Long ersetzeVersuchId, String versuchFehler,
                        boolean terminAendern, boolean verschiebt, String warnText, String loeschtErgebnis) {
            this(aktion, sperre, modulFehler, datumFehler, terminFehler, artAbweichung, frageErsetzen, hinweis, termin, versuchNr,
                    ersetzeVersuchId, versuchFehler, terminAendern, verschiebt, warnText, loeschtErgebnis, false, null, false);
        }

        public Ergebnis(Aktion aktion, String sperre, String modulFehler, String datumFehler, String terminFehler, boolean artAbweichung,
                        boolean frageErsetzen, String hinweis, int termin, int versuchNr, Long ersetzeVersuchId, String versuchFehler,
                        boolean terminAendern, boolean verschiebt, String warnText) {
            this(aktion, sperre, modulFehler, datumFehler, terminFehler, artAbweichung, frageErsetzen, hinweis, termin, versuchNr,
                    ersetzeVersuchId, versuchFehler, terminAendern, verschiebt, warnText, null);
        }

        public Ergebnis(Aktion aktion, String sperre, String modulFehler, String datumFehler, String terminFehler, boolean artAbweichung,
                        boolean frageErsetzen, String hinweis, int termin, int versuchNr, Long ersetzeVersuchId, String versuchFehler,
                        boolean terminAendern) {
            this(aktion, sperre, modulFehler, datumFehler, terminFehler, artAbweichung, frageErsetzen, hinweis, termin, versuchNr,
                    ersetzeVersuchId, versuchFehler, terminAendern, false, null);
        }

        public Ergebnis(Aktion aktion, String sperre, String modulFehler, String datumFehler, String terminFehler, boolean artAbweichung,
                        boolean frageErsetzen, String hinweis, int termin, int versuchNr, Long ersetzeVersuchId, String versuchFehler) {
            this(aktion, sperre, modulFehler, datumFehler, terminFehler, artAbweichung, frageErsetzen, hinweis, termin, versuchNr,
                    ersetzeVersuchId, versuchFehler, false, false, null);
        }

        public Ergebnis(Aktion aktion, String sperre, String modulFehler, String datumFehler, String terminFehler, boolean artAbweichung,
                        boolean frageErsetzen, String hinweis, int termin, int versuchNr, Long ersetzeVersuchId) {
            this(aktion, sperre, modulFehler, datumFehler, terminFehler, artAbweichung, frageErsetzen, hinweis, termin, versuchNr,
                    ersetzeVersuchId, null, false, false, null);
        }

        /** Die Zeile gehört zu einem Eintrag, der schon in der App steht. */
        public boolean vorhanden() {
            return ersetzeVersuchId != null;
        }

        /** Beim Übernehmen wird das Ergebnis des vorhandenen Eintrags gelöscht (Regel "Ergebnis ändern"). */
        public boolean ergebnisWirdGeloescht() {
            return loeschtErgebnis != null;
        }

        public boolean hatFehler() {
            return modulFehler != null || datumFehler != null || terminFehler != null || versuchFehler != null;
        }

        /** Fehler der Zeile in einem Satz für die ⚠-Spalte, sonst null. */
        public String fehlerText(String artText) {
            List<String> teile = new ArrayList<>();
            for (String s : new String[] {modulFehler, datumFehler, terminFehler, versuchFehler}) {
                if (s != null) {
                    teile.add(s);
                }
            }
            if (artAbweichung) {
                teile.add(artText);
            }
            return teile.isEmpty() ? null : String.join("\n", teile);
        }

        /**
         * Die orangen Hinweise der Zeile (sie sperren nie) mit der Zelle, die sie verursacht: die fehlende Voraussetzung (Zelle Modul) und,
         * wenn mit dem gelöschten Ergebnis ein anderer Termin durchfällt, dieser Hinweis (Zelle Status, dort steht "Ergebnis wird gelöscht").
         */
        public List<Warnung> warnungen() {
            List<Warnung> liste = new ArrayList<>();
            if (voraussetzung != null) {
                liste.add(new Warnung(WarnFeld.MODUL, voraussetzung));
            }
            if (gleicherTermin != null) {
                liste.add(new Warnung(WarnFeld.DATUM, gleicherTermin));
            }
            if (ergebnisWirdGeloescht() && warnText != null) {
                liste.add(new Warnung(WarnFeld.STATUS, ErgebnisAendernText.wirdGeloescht(loeschtErgebnis) + " " + warnText));
            }
            return liste;
        }
    }

    /** Grund für die rote Zelle "Modul" und unter "Übernehmen"; {@code kuerzel} ist das Kürzel (sonst die Nummer) aus dem Text. */
    public static String keinModul(String kuerzel) {
        return Sprache.t("Modul " + kuerzel + " existiert nicht. Lege es mit '" + KlausurTerminText.NEUES_MODUL + "' an oder wähle ein anderes Modul.",
                "Module " + kuerzel + " does not exist. Create it with '" + KlausurTerminText.NEUES_MODUL + "' or choose another module.");
    }
    public static final String OHNE_TERMIN = Sprache.t("Termin selbst beantragen", "Register for the exam yourself");
    public static final String KEINE_ZEILE = Sprache.t("Keine der Zeilen ändert bestehende Daten. Falsche Daten eingetragen? Passe sie an.",
            "None of the rows changes existing data. Entered wrong data? Adjust it.");
    public static final String SCHON_EINGETRAGEN = Sprache.t("Schon eingetragen", "Already entered");
    public static final String WIRD_ERSETZT = Sprache.t("Wird ersetzt", "Will be replaced");
    public static final String WIRD_ERSETZT_LANG = Sprache.t("Der vorhandene Eintrag wird durch diese Zeile ersetzt. Beim Übernehmen zeigt eine Liste, was überschrieben wird.",
            "The existing entry is replaced by this row. When you apply, a list shows what is overwritten.");
    public static final String KEIN_DATUM = Sprache.t("Trage ein gültiges Datum ein.", "Enter a valid date.");
    public static final String VERSUCH_DOPPELT = Sprache.t("Diese Versuchsnummer gibt es schon.", "This attempt number already exists.");
    public static final String VERSUCH_LUECKE = Sprache.t("Trage zuerst die früheren Versuche ein.", "Enter the earlier attempts first.");
    public static final String BESTANDEN = Sprache.t("Modul bestanden", "Module passed");
    public static final String KEINE_VERSUCHE = Sprache.t("Keine Versuche mehr", "No attempts left");
    public static final String ZU_VIELE_TERMINE = Sprache.t("Höchstens 2 Termine je Semester und Modul.", "At most 2 dates per semester and module.");
    public static final String TERMIN_BELEGT = Sprache.t("Dieser Termin ist im Semester schon belegt.", "This date is already taken in the semester.");
    public static final String ERSETZEN_FRAGE = Sprache.t("Termin schon eingetragen. Ersetzen? (Uhrzeit und Ort werden aktualisiert)",
            "Date already entered. Replace? (Time and place are updated)");

    public static final String STATUS_NEU = "Neu";
    public static final String STATUS_GESPERRT = Sprache.t("Gesperrt", "Locked");

    private KlausurTerminPlan() {
    }

    /** Das kurze Stichwort der Spalte Status (nie abgeschnitten); null = nichts. Der volle Text steht in {@link #statusLang}. */
    public static String statusKurz(Ergebnis e) {
        if (e == null) {
            return null;
        }
        if (e.sperre() != null) {
            return STATUS_GESPERRT;
        }
        if (e.hinweis() != null) {
            return e.hinweis();
        }
        return e.aktion() == Aktion.NEU ? STATUS_NEU : null;
    }

    /** Der volle Text für den Tooltip der Spalte Status. */
    public static String statusLang(Ergebnis e) {
        if (e == null) {
            return null;
        }
        if (e.sperre() != null) {
            return e.sperre();
        }
        if (e.ergebnisWirdGeloescht()) {
            String text = ErgebnisAendernText.wirdGeloescht(e.loeschtErgebnis());
            return e.warnText() == null ? text : text + " " + e.warnText();
        }
        if (e.warnText() != null) {
            return e.warnText();
        }
        if (e.hinweisText() != null) {
            return e.hinweisText();
        }
        if (e.datumAendert()) {
            return WIRD_ERSETZT_LANG;
        }
        return e.frageErsetzen() ? ERSETZEN_FRAGE : statusKurz(e);
    }

    /** Prüft alle Zeilen der Reihe nach (spätere Zeilen desselben Moduls sehen die früheren). */
    public static List<Ergebnis> pruefen(List<Zeile> zeilen, Map<Long, ModulStand> stand, Regeln regeln) {
        Map<Long, List<VersuchStand>> neu = new HashMap<>(); // neue Versuche dieses Imports je Modul
        List<Ergebnis> ergebnisse = new ArrayList<>();
        for (Zeile z : zeilen) {
            ergebnisse.add(pruefen(z, z.modulId == null ? null : stand.get(z.modulId), neu, regeln));
        }
        return ergebnisse;
    }

    private static Ergebnis pruefen(Zeile z, ModulStand m, Map<Long, List<VersuchStand>> neu, Regeln regeln) {
        boolean ohneTermin = z.quelle.datum() == null && z.datum == null; // Referat: Termin selbst beantragen
        if (m == null) {
            return new Ergebnis(Aktion.KEINE, null, keinModul(z.name()), z.datum == null && !ohneTermin ? KEIN_DATUM : null, null, false, false, null, 0, 0,
                    null);
        }
        if (z.datum == null && !ohneTermin) {
            return new Ergebnis(Aktion.KEINE, null, null, KEIN_DATUM, null, false, false, null, 0, 0, null);
        }
        boolean art = ArtVergleich.unterschied(m.art(), z.art);
        String datumFehler = z.datum == null ? null : regeln.datumFehler(z.datum);
        // Keine Sperre außer Datum, mehr als die erlaubten Versuche und fehlendes Modul. Ein Eintrag mit Ergebnis ist änderbar (Regel "Ergebnis
        // ändern", das Ergebnis wird beim Übernehmen gelöscht), und Regel Y: bei belegtem Termin ersetzt die Zeile den Eintrag dieser Nummer.
        VersuchStand vorhanden = ziel(z, m);
        if (vorhanden != null) {
            return vorhandenPruefen(z, m, vorhanden, art, datumFehler, neu, regeln);
        }
        List<VersuchStand> belegt = new ArrayList<>(m.imSemester());
        List<VersuchStand> frueher = neu.computeIfAbsent(m.id(), k -> new ArrayList<>());
        belegt.addAll(frueher);
        long neueFehlversuche = frueher.stream().filter(v -> v.ergebnis() == Versuchsergebnis.NICHT_BESTANDEN).count();
        int bisher = m.versuche() + frueher.size();
        int versuchNr = bisher + 1;
        String versuchFehler = null;
        if (versuchNr > m.maxVersuche()) {
            versuchFehler = KEINE_VERSUCHE;
        } else if (z.versuchNr != null && z.versuchNr != versuchNr) {
            versuchFehler = z.versuchNr > m.maxVersuche() ? Sprache.t("Höchstens " + m.maxVersuche() + " Versuche.", "At most " + m.maxVersuche() + " attempts.") : z.versuchNr <= bisher ? VERSUCH_DOPPELT
                    : VERSUCH_LUECKE;
            versuchNr = z.versuchNr;
        }
        List<Integer> frei = new ArrayList<>(List.of(1, 2));
        belegt.forEach(v -> frei.remove(Integer.valueOf(v.termin())));
        String terminFehler = null;
        int termin;
        if (frei.isEmpty()) {
            terminFehler = ZU_VIELE_TERMINE;
            termin = z.termin == null ? 1 : z.termin;
        } else if (z.termin != null) {
            termin = z.termin;
            if (!frei.contains(termin)) {
                terminFehler = TERMIN_BELEGT;
            }
        } else {
            termin = vorschlag(frei, belegt, z.datum);
        }
        // Regel X: ein neuer früherer Termin neben einem späteren Termin des Semesters. Hat der spätere ein Ergebnis, ist der neue ein Fehlversuch;
        // ist er noch geplant, bleibt alles geplant (nur ein Hinweis).
        VersuchStand spaeter = m.imSemester().stream().filter(v -> v.termin() > termin).findFirst().orElse(null);
        boolean neuFehlversuch = spaeter != null && spaeter.ergebnis() != Versuchsergebnis.GEPLANT;
        String hinweisText = spaeter != null && !neuFehlversuch ? GeplantText.spaeterGeplant(spaeter.termin(), spaeter.datum()) : null;
        // Regel "ein geplanter Versuch je Modul": früher im selben Semester = der geplante Eintrag wird verschoben, später = er fällt durch
        GeplantRegel.Folge folge = neuFehlversuch || z.datum == null || datumFehler != null ? null : regeln.geplantFolge(m.id(), z.datum, termin);
        if (folge != null && folge.aktion() == GeplantRegel.Aktion.VERSCHIEBEN) {
            int nr = m.imSemester().stream().filter(v -> java.util.Objects.equals(v.id(), folge.altId())).mapToInt(VersuchStand::nr).findFirst()
                    .orElse(0);
            return new Ergebnis(Aktion.ERSETZEN, null, null, null, null, art, false, GeplantText.VERSCHIEBT, folge.altTermin(), nr, folge.altId(),
                    null, false, true, null);
        }
        String warnText = folge != null && folge.aktion() == GeplantRegel.Aktion.DURCHFALLEN ? folge.text() : null;
        if (neuFehlversuch && z.datum != null) {
            warnText = GeplantText.neuerFehlversuch(termin, z.datum, m.fehlversuche() + (int) neueFehlversuche + 1, m.maxVersuche());
        }
        // Zwei neue Zeilen desselben Moduls sind erlaubt (zwei geplante Versuche, nur ein Hinweis in der Statusleiste nach dem Übernehmen)
        if (terminFehler == null && datumFehler == null && frueher.isEmpty()) {
            // Die Regeln des Services kennen nur die Datenbank (hier nur Fehler, die der Plan nicht selbst kennt).
            terminFehler = regeln.einplanFehler(m.id(), termin);
        }
        if (z.gewaehlt && terminFehler == null && datumFehler == null) {
            frueher.add(new VersuchStand(null, neuFehlversuch ? Versuchsergebnis.NICHT_BESTANDEN : Versuchsergebnis.GEPLANT, termin, z.datum));
        }
        String status = neuFehlversuch ? GeplantText.NEUER_FEHLVERSUCH : warnText != null ? GeplantText.WIRD_FEHLVERSUCH
                : hinweisText != null ? GeplantText.SPAETER_GEPLANT : z.datum == null ? OHNE_TERMIN : null;
        // Nur eine Warnung (sperrt nie) und nur, wenn die Voraussetzungen des Moduls in den Modulen angelegt sind (sonst liefert die Regel nichts)
        String voraussetzung = terminFehler == null && datumFehler == null && versuchFehler == null ? regeln.voraussetzungsWarnung(m.id()) : null;
        String gleich = datumFehler == null && z.datum != null ? regeln.gleicherTermin(m.id(), z.datum, z.uhrzeit) : null;
        return new Ergebnis(Aktion.NEU, null, null, datumFehler, terminFehler, art, false, status, termin, versuchNr, null, versuchFehler,
                false, false, warnText, null, neuFehlversuch, hinweisText, false, voraussetzung, gleich);
    }

    /**
     * Der Eintrag im Semester, den die Zeile ändert; null = die Zeile legt einen neuen an. Regel Y: Hat der Nutzer einen Termin gewählt und es gibt
     * schon einen Eintrag mit dieser Nummer, ist es dieser. Sonst der Eintrag mit gleichem Datum, bei bestandenem Modul der bestandene Versuch,
     * und bei zwei belegten Terminen der nach dem Datum passende (vor dem 2. Termin der 1., sonst der 2.).
     */
    private static VersuchStand ziel(Zeile z, ModulStand m) {
        if (z.termin != null) {
            for (VersuchStand v : m.imSemester()) {
                if (v.termin() == z.termin) {
                    return v;
                }
            }
        }
        VersuchStand nachDatum = vorhandener(z, m);
        if (nachDatum != null || z.termin != null) {
            return nachDatum;
        }
        if (m.bestanden()) { // bestanden im 1. Termin: die Zeile ändert diesen Eintrag; bestanden im 2. Termin: der freie 1. ist Regel X
            for (VersuchStand v : m.imSemester()) {
                if (v.ergebnis() == Versuchsergebnis.BESTANDEN && v.termin() == 1) {
                    return v;
                }
            }
        }
        if (m.imSemester().size() >= 2) {
            VersuchStand zweiter = m.imSemester().stream().filter(v -> v.termin() == 2).findFirst().orElse(null);
            boolean erster = z.datum != null && zweiter != null && zweiter.datum() != null && z.datum.isBefore(zweiter.datum());
            int ziel = erster ? 1 : 2;
            return m.imSemester().stream().filter(v -> v.termin() == ziel).findFirst().orElse(null);
        }
        return null;
    }

    /** Ein belegter Termin: früher = 1., später = 2., wenn frei; sonst der freie. */
    private static int vorschlag(List<Integer> frei, List<VersuchStand> belegt, LocalDate datum) {
        if (frei.size() == 2 || belegt.isEmpty()) {
            return frei.get(0);
        }
        LocalDate andere = belegt.get(0).datum();
        int wunsch = datum == null || andere == null || datum.isAfter(andere) ? 2 : 1;
        return frei.contains(wunsch) ? wunsch : frei.get(0);
    }

    /** Der Eintrag in der App, zu dem die Zeile gehört: gleiches Datum, bei einer Zeile ohne Termin ein geplanter Versuch ohne Datum. */
    private static VersuchStand vorhandener(Zeile z, ModulStand m) {
        for (VersuchStand v : m.imSemester()) {
            if (z.datum != null ? z.datum.equals(v.datum()) : v.datum() == null && v.ergebnis() == Versuchsergebnis.GEPLANT) {
                return v;
            }
        }
        // Ein Eintrag mit Ergebnis bleibt dieselbe Zeile, auch wenn der Nutzer sein Datum ändert (er wird geändert, kein zweiter angelegt)
        for (VersuchStand v : m.imSemester()) {
            if (v.ergebnis() != Versuchsergebnis.GEPLANT && z.quelle.datum() != null && z.quelle.datum().equals(v.datum())) {
                return v;
            }
        }
        return null;
    }

    /** Das Ergebnis ("Bestanden, 2,0") des vorhandenen Eintrags der Zeile; null = die Zeile hat keinen Eintrag mit Ergebnis. */
    public static String vorhandenesErgebnis(Zeile z, ModulStand m) {
        VersuchStand v = m == null ? null : vorhandener(z, m);
        return v == null ? null : ErgebnisAendernText.ergebnis(v.ergebnis(), v.note());
    }

    /** Die Standardwahl: Zeilen, die schon in der App stehen, sind nicht gewählt (zweiter Import derselben Daten). */
    public static void standardAuswahl(List<Zeile> zeilen, Map<Long, ModulStand> stand) {
        for (Zeile z : zeilen) {
            ModulStand m = z.modulId == null ? null : stand.get(z.modulId);
            VersuchStand v = m == null ? null : ziel(z, m);
            // gleiches Datum = schon eingetragen; ein Ziel mit Ergebnis wird nie ungefragt überschrieben
            if (v != null && (v == vorhandener(z, m) || v.ergebnis() != Versuchsergebnis.GEPLANT)) {
                z.gewaehlt = false;
            }
        }
    }

    /** Ein Eintrag steht schon da: alle Werte bleiben änderbar, geändert wird der vorhandene Eintrag (nie ein zweiter angelegt). */
    private static Ergebnis vorhandenPruefen(Zeile z, ModulStand m, VersuchStand v, boolean art, String datumFehlerNeu,
                                             Map<Long, List<VersuchStand>> neu, Regeln regeln) {
        boolean mitErgebnis = v.ergebnis() != Versuchsergebnis.GEPLANT;
        boolean datumAnders = z.datum != null && !z.datum.equals(v.datum());
        boolean unterschied = !java.util.Objects.equals(v.uhrzeit(), z.uhrzeit) || !java.util.Objects.equals(leer(v.ort()), leer(z.ort));
        int termin = z.termin != null ? z.termin : v.termin();
        boolean terminAendern = termin != v.termin();
        String terminFehler = null;
        if (terminAendern) {
            boolean belegt = m.imSemester().stream().anyMatch(o -> !java.util.Objects.equals(o.id(), v.id()) && o.termin() == termin)
                    || neu.getOrDefault(m.id(), List.of()).stream().anyMatch(o -> o.termin() == termin);
            terminFehler = belegt ? TERMIN_BELEGT : null;
        }
        // Die Nummer eines vorhandenen Eintrags wird nur angezeigt (aus Semester und Id berechnet, siehe KlausurTerminImportService#stand): nie
        // eingegeben, nie gespeichert, also auch kein Fehler und keine Änderung.
        int nr = v.nr() > 0 ? v.nr() : 1;
        String versuchFehler = null;
        String datumFehler = datumAnders ? datumFehlerNeu : null;
        // Mit Ergebnis gilt jede Änderung als gewollt (Rückfrage "Ergebnis ändern"); ein geplanter Eintrag ändert sich nur bei "Ersetzen?"
        // (ohne eigene Änderung bleibt ein Eintrag mit Ergebnis unberührt, auch wenn der Text andere Uhrzeit oder Ort nennt)
        boolean aendert = mitErgebnis ? z.geaendertOhneVersuchNr() || datumAnders : datumAnders || z.ersetzen && unterschied || terminAendern;
        Aktion aktion = aendert ? Aktion.ERSETZEN : Aktion.KEINE;
        String loescht = mitErgebnis && aendert ? ErgebnisAendernText.ergebnis(v.ergebnis(), v.note()) : null;
        // Ändert sich das Datum eines geplanten Eintrags, kann ein anderer geplanter Termin durchfallen (Regel "ein geplanter Versuch je Modul")
        GeplantRegel.Folge folge = !mitErgebnis && datumAnders && datumFehler == null && v.id() != null
                ? regeln.geplantAendern(v.id(), z.datum) : null;
        String warnText = folge != null && folge.aktion() == GeplantRegel.Aktion.DURCHFALLEN ? folge.text() : null;
        // Mit gelöschtem Ergebnis ist der Versuch danach wieder geplant: Fällt dadurch ein anderer geplanter Termin durch, steht das VORHER in
        // der Warnliste (orange). Sind alle Versuche verbraucht, kann der Termin nicht durchfallen: Das ist ein Grund, die Zeile nicht zu übernehmen.
        if (loescht != null && datumAnders && datumFehler == null && z.datum != null && v.id() != null) {
            GeplantRegel.Folge nachLoeschen = regeln.geplantNachLoeschen(v.id(), z.datum);
            if (nachLoeschen.aktion() == GeplantRegel.Aktion.DURCHFALLEN) {
                if (nachLoeschen.verbraucht() > nachLoeschen.max()) {
                    versuchFehler = GeplantText.loeschenBlockiert(nachLoeschen.altTermin(), nachLoeschen.altDatum(), nachLoeschen.max());
                } else {
                    warnText = GeplantText.loeschenFaelltDurch(nachLoeschen.altTermin(), nachLoeschen.altDatum(), nachLoeschen.verbraucht(),
                            nachLoeschen.max());
                }
            }
        }
        boolean datumAendert = aendert && datumAnders;
        String status = loescht != null ? ErgebnisAendernText.STATUS_KURZ : datumAendert ? WIRD_ERSETZT : SCHON_EINGETRAGEN;
        // Die Voraussetzung nur bei einer Zeile, die etwas tut und keinen Fehler hat (nur eine Warnung, sperrt nie)
        String voraussetzung = aktion != Aktion.KEINE && datumFehler == null && terminFehler == null && versuchFehler == null
                ? regeln.voraussetzungsWarnung(m.id()) : null;
        String gleich = datumFehler == null && z.datum != null ? regeln.gleicherTermin(m.id(), z.datum, z.uhrzeit) : null;
        return new Ergebnis(aktion, null, null, datumFehler, terminFehler, art, unterschied && !mitErgebnis && !datumAnders, status, termin, nr,
                v.id(), versuchFehler, terminAendern, false, warnText, loescht, false, null, datumAendert, voraussetzung, gleich);
    }

    /**
     * Die Liste für die Warnung beim Übernehmen: jeder gewählte Eintrag, der überschrieben, ersetzt oder auf Nicht bestanden gesetzt wird
     * (Modul, Termin, altes Datum, Ergebnis, neue Folge). Leer = nichts Besonderes.
     */
    public static List<String> warnliste(List<Zeile> zeilen, List<Ergebnis> ergebnisse, Map<Long, ModulStand> stand) {
        List<String> liste = new ArrayList<>();
        for (int i = 0; i < zeilen.size(); i++) {
            Zeile z = zeilen.get(i);
            Ergebnis e = ergebnisse.get(i);
            ModulStand m = z.modulId == null ? null : stand.get(z.modulId);
            if (m == null || !z.gewaehlt || e.sperre() != null || e.hatFehler() || e.aktion() == Aktion.KEINE) {
                continue;
            }
            VersuchStand v = e.vorhanden() ? m.imSemester().stream().filter(o -> e.ersetzeVersuchId().equals(o.id())).findFirst().orElse(null) : null;
            if (v != null && (e.ergebnisWirdGeloescht() || e.datumAendert() || e.terminAendern() || e.verschiebt())) {
                liste.add(KlausurTerminText.ueberschreibt(m.anzeige(), v.termin(), v.datum(), e.ergebnisWirdGeloescht() ? e.loeschtErgebnis() : null,
                        e.verschiebt() ? v.termin() : e.termin(), z.datum, e.verschiebt(), e.terminAendern()));
            }
            if (e.warnText() != null) {
                liste.add(m.anzeige() + ": " + e.warnText());
            }
        }
        return liste;
    }

    private static String leer(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    /** Übernehmen geht, wenn keine gewählte Zeile einen Fehler hat und mindestens eine etwas tut. */
    public static boolean uebernehmbar(List<Zeile> zeilen, List<Ergebnis> ergebnisse) {
        boolean etwas = false;
        for (int i = 0; i < zeilen.size(); i++) {
            Ergebnis e = ergebnisse.get(i);
            if (!zeilen.get(i).gewaehlt || e.sperre() != null) {
                continue;
            }
            if (e.hatFehler()) {
                return false;
            }
            etwas |= e.aktion() != Aktion.KEINE;
        }
        return etwas;
    }

    /**
     * Warum "Übernehmen" gesperrt ist, mit der Zeile und der Ursache ("Zeile InfB-SE1: Datum fehlt"); leer = nicht gesperrt. Bei mehr als
     * drei Gründen die ersten drei plus "und n weitere". Nie ein gesperrter Knopf ohne Grund.
     */
    public static List<String> sperrGruende(List<Zeile> zeilen, List<Ergebnis> ergebnisse) {
        List<String> gruende = new ArrayList<>();
        for (int i = 0; i < zeilen.size(); i++) {
            Ergebnis e = ergebnisse.get(i);
            if (!zeilen.get(i).gewaehlt || e.sperre() != null || !e.hatFehler()) {
                continue;
            }
            String name = zeilen.get(i).quelle.kuerzel() != null ? zeilen.get(i).quelle.kuerzel() : zeilen.get(i).quelle.nummer();
            if (e.modulFehler() != null) { // der Grund nennt Zeile und Kürzel schon
                gruende.add(e.modulFehler());
                continue;
            }
            String ursache = e.datumFehler() != null
                    ? (KEIN_DATUM.equals(e.datumFehler()) ? Sprache.t("Datum fehlt", "Date missing") : e.datumFehler()) : e.terminFehler() != null ? e.terminFehler()
                    : e.versuchFehler();
            gruende.add(Sprache.t("Zeile ", "Row ") + name + ": " + ursache);
        }
        if (gruende.isEmpty() && !uebernehmbar(zeilen, ergebnisse)) {
            gruende.add(KEINE_ZEILE);
        }
        if (gruende.size() > 3) {
            int rest = gruende.size() - 3;
            List<String> kurz = new ArrayList<>(gruende.subList(0, 3));
            kurz.add(Sprache.englisch() ? "and " + rest + " more" : "und " + rest + (rest == 1 ? " weiterer" : " weitere"));
            return kurz;
        }
        return gruende;
    }

    /** Die Module, bei denen eine gewählte Zeile eine andere Art hat als das Modul. */
    public static List<Zeile> artAbweichungen(List<Zeile> zeilen, List<Ergebnis> ergebnisse) {
        List<Zeile> liste = new ArrayList<>();
        for (int i = 0; i < zeilen.size(); i++) {
            Ergebnis e = ergebnisse.get(i);
            if (zeilen.get(i).gewaehlt && e.sperre() == null && e.aktion() != Aktion.KEINE && e.artAbweichung() && !e.hatFehler()) {
                liste.add(zeilen.get(i));
            }
        }
        return liste;
    }
}
