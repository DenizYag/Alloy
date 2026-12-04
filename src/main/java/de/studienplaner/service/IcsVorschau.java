package de.studienplaner.service;

import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.service.IcsParser.Grund;
import de.studienplaner.service.IcsParser.Termin;
import de.studienplaner.service.KlausurTerminImportService.ModulWahl;
import de.studienplaner.service.ModulErkennung.Herkunft;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Die Vorschau des Kalender-Imports (rein, ohne JavaFX und Spring; "heute" ist ein Parameter): aus den gelesenen Dateien (Teilen) und dem Bestand im Kalender
 * entstehen Zeilen (eine Zeile je Serie), der Status je Zeile, die vergangenen (ausgeblendeten) Termine und die Gruppe "Fehlt in der Datei".
 * <ul>
 *   <li>Schlüssel eines Vorkommens: Quelle + UID + ursprüngliches Datum (ohne UID: Quelle, Titel, Beginn, Ende). Er gilt über ALLE Dateien: Es entsteht nie ein
 *       Doppelter. Steht derselbe Termin in zwei Dateien, gewinnt die Datei mit dem späteren Zeitraumende, sonst die spätere in der Liste.</li>
 *   <li>"Fehlt in der Datei" je Quelle nur in der Vereinigung der Zeiträume der Dateien dieser Quelle (eine Lücke zwischen zwei Monaten zählt nie).</li>
 *   <li>Ein eingetragener Termin ohne Modul bekommt das jetzt erkannte oder gewählte Modul ("Aktualisieren", nur das Modul); ein vorhandenes Modul wird nie
 *       automatisch überschrieben, nur durch eine Wahl in der Vorschau.</li>
 *   <li>Wählt der Nutzer ein Modul, bekommen alle Zeilen mit gleichem Schlüssel (Kategorie, sonst Titelkern) sofort dasselbe Modul ({@link #waehlen}).</li>
 * </ul>
 */
public final class IcsVorschau {

    private IcsVorschau() {
    }

    public enum Quelle {
        STINE("Stine", KalenderArt.LEHRVERANSTALTUNG), MOODLE("Moodle", KalenderArt.MOODLE_FRIST);

        private final String anzeige;
        private final KalenderArt art;

        Quelle(String anzeige, KalenderArt art) {
            this.anzeige = anzeige;
            this.art = art;
        }

        public String anzeige() {
            return anzeige;
        }

        public KalenderArt art() {
            return art;
        }

        /** Der Anzeigename einer gespeicherten Quelle; auch für Serien des Semester-Planers (keine Datei-Quelle). */
        public static String anzeige(String name) {
            Quelle q = von(name);
            return q != null ? q.anzeige() : KalenderService.QUELLE_SEMESTERPLAN.equals(name)
                    ? Sprache.t("Semesterplan", "Semester plan") : Sprache.t("Import", "Import");
        }

        public static Quelle von(String name) {
            for (Quelle q : values()) {
                if (q.name().equals(name)) {
                    return q;
                }
            }
            return null;
        }
    }

    public enum Status { NEU, SCHON, AKTUALISIEREN, PRUEFUNG, REGEL, AUS_SEMESTERPLAN }

    /** Eine gelesene Datei mit ihrer Quelle (in der Reihenfolge der Liste). */
    public record Teil(Quelle quelle, IcsParser.Ergebnis ergebnis) {
    }

    /** Was im Kalender steht (aus einem Eintrag des Imports): der Bestand für den Abgleich. Beginn und Ende sind Datum und Zeit des Termins; bei einer Frist ist Ende null. */
    public record Vorhanden(Long id, String quelle, String uid, LocalDate vorkommen, String titel, LocalDateTime beginn, LocalDateTime ende, String ort,
                            boolean erledigt, Long modulId, boolean blockiert) {
        String schluessel() {
            return quelle + "|" + IcsVorschau.schluessel(uid, vorkommen, titel, beginn, ende);
        }
    }

    /** Ein Vorkommen einer Zeile (so wie es gespeichert würde). {@code status} ist der Stand der Daten (ohne Modul). */
    public static final class Vorkommen {
        public final String uid;
        public final LocalDate datumUrspruenglich;
        public final String titel;
        public final LocalDateTime beginn;
        public final LocalDateTime ende;
        public final String ort;
        public final Status status;
        public final Long vorhandenId;
        /** Das Modul des eingetragenen Termins (null = keins oder nicht eingetragen). */
        public final Long vorhandenModulId;

        Vorkommen(String uid, LocalDate datumUrspruenglich, String titel, LocalDateTime beginn, LocalDateTime ende, String ort, Status status, Long vorhandenId,
                  Long vorhandenModulId) {
            this.uid = uid;
            this.datumUrspruenglich = datumUrspruenglich;
            this.titel = titel;
            this.beginn = beginn;
            this.ende = ende;
            this.ort = ort;
            this.status = status;
            this.vorhandenId = vorhandenId;
            this.vorhandenModulId = vorhandenModulId;
        }

        /** Eingetragen, Daten gleich, aber ohne Modul: bekommt das Modul der Zeile (F4). */
        boolean modulFehlt(Zeile z) {
            return status == Status.SCHON && vorhandenId != null && vorhandenModulId == null && z.modulId != null;
        }
    }

    /** Eine Zeile der Vorschau: eine Serie (oder ein Einzeltermin) mit Auswahl, Modul und "Anwesenheitspflicht". */
    public static final class Zeile {
        public final Quelle quelle;
        public final String titel;
        public final DayOfWeek wochentag;
        public final LocalTime von;
        public final LocalTime bis;
        public final String ort;
        public final boolean ganztaegig;
        public final boolean pruefung;
        public final List<Vorkommen> vorkommen = new ArrayList<>();
        public Status status = Status.NEU;
        /** Status "Aktualisieren", weil nur das Modul ergänzt wird (Tooltip "Modul wird ergänzt"). */
        public boolean nurModul;
        public boolean gewaehlt;
        public Long modulId;
        public boolean modulMehrdeutig;
        /** Der Nutzer hat ausdrücklich "Keinem Modul zuordnen" gewählt. */
        public boolean keinModul;
        public boolean blockiert;
        public boolean begrenzt;
        public Herkunft herkunft = Herkunft.KEINE;
        /** Reihenfolge der Wahl in dieser Vorschau (die neuere Wahl gewinnt beim Lernen). */
        int wahl;
        /** Aus CATEGORIES, nur zum Zuordnen; bewusst nicht öffentlich (nie in der Oberfläche). */
        String kategorie;

        Zeile(Quelle quelle, String titel, DayOfWeek wochentag, LocalTime von, LocalTime bis, String ort, boolean ganztaegig, boolean pruefung) {
            this.quelle = quelle;
            this.titel = titel;
            this.wochentag = wochentag;
            this.von = von;
            this.bis = bis;
            this.ort = ort;
            this.ganztaegig = ganztaegig;
            this.pruefung = pruefung;
        }

        public KalenderArt art() {
            return quelle.art();
        }

        public int anzahl() {
            return vorkommen.size();
        }

        public LocalDate ersterTag() {
            return vorkommen.stream().map(v -> v.beginn.toLocalDate()).min(LocalDate::compareTo).orElse(null);
        }

        public LocalDate letzterTag() {
            return vorkommen.stream().map(v -> v.beginn.toLocalDate()).max(LocalDate::compareTo).orElse(null);
        }

        /** Kann die Zeile übernommen werden (gewählt werden)? Nur die Regel-Zeile nicht. */
        public boolean waehlbar() {
            return status != Status.REGEL && status != Status.AUS_SEMESTERPLAN;
        }

        /** Hat der Nutzer das Modul in dieser Vorschau selbst bestimmt (gewählt oder "Keinem Modul")? Nur dann darf es ein vorhandenes ersetzen. */
        public boolean modulBestimmt() {
            return herkunft == Herkunft.GEWAEHLT || keinModul;
        }

        /** Ein kurzer Schlüssel der Zeile für den Entwurf (Hash, nie der Titel). */
        public String schluessel() {
            return hash(quelle + "|" + titel + "|" + wochentag + "|" + von + "|" + bis + "|" + ort + "|" + ganztaegig + "|" + pruefung + "|"
                    + vorkommen.stream().anyMatch(v -> v.status == Status.REGEL));
        }
    }

    /** Ein früher importierter, künftiger Termin, der in der neuen Datei fehlt. */
    public record Fehlend(Long id, String titel, LocalDate datum, LocalTime beginn, boolean ganztaegig) {
    }

    /** Ein Zeitraum (erster bis letzter Termin) einer Datei. */
    public record Zeitraum(LocalDate von, LocalDate bis) {
        boolean enthaelt(LocalDate tag) {
            return !tag.isBefore(von) && !tag.isAfter(bis);
        }
    }

    /**
     * @param quelle     die Quelle der ersten Datei (für eine einzelne Datei wie bisher)
     * @param vergangen  ausgeblendete Vorkommen vor heute
     * @param extra      was die Vorschau zusätzlich zu den Gründen des Parsers übersprungen hat (mehrtägig, doppelt in einer Datei)
     * @param zeitraeume je Quelle die Zeiträume der Dateien (Vereinigung, nie die Hülle)
     */
    public record Plan(Quelle quelle, List<Zeile> zeilen, List<Fehlend> fehlend, int vergangen, Map<Grund, Integer> extra, LocalDate von, LocalDate bis,
                       Map<Quelle, List<Zeitraum>> zeitraeume) {
    }

    static String hash(String text) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                s.append(String.format("%02x", h[i]));
            }
            return s.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static String schluessel(String uid, LocalDate vorkommen, String titel, LocalDateTime beginn, LocalDateTime ende) {
        return uid != null ? "u|" + uid + "|" + vorkommen : "n|" + titel + "|" + beginn + "|" + ende;
    }

    /** So wird ein Termin gespeichert (Titel auf 80, Ort auf 100 Zeichen gekürzt). */
    record Normal(String titel, LocalDateTime beginn, LocalDateTime ende, String ort) {
    }

    private static String kuerzen(String text, int max) {
        return text == null ? null : text.length() <= max ? text : text.substring(0, max).strip();
    }

    /**
     * Lehrveranstaltung: ohne Ende (auch Länge 0) 60 Minuten, ganztägig 00:00 bis 23:59; mehrtägig oder über Mitternacht ergibt null (übersprungen).
     * Moodle-Frist: Zeitpunkt ist der Beginn, ganztägig 23:59, kein Ende.
     */
    static Normal normal(Quelle q, Termin t) {
        String titel = kuerzen(t.titel(), Kalendereintrag.MAX_TITEL_LAENGE);
        if (q == Quelle.MOODLE) {
            LocalDateTime zeit = t.ganztaegig() ? t.beginn().toLocalDate().atTime(23, 59) : t.beginn();
            return new Normal(titel, zeit, null, null);
        }
        String ort = kuerzen(t.ort(), Kalendereintrag.MAX_ORT_LAENGE);
        LocalDate tag = t.beginn().toLocalDate();
        if (t.ganztaegig()) {
            if (t.ende() != null && t.ende().toLocalDate().isAfter(tag.plusDays(1))) {
                return null;
            }
            return new Normal(titel, tag.atStartOfDay(), tag.atTime(23, 59), ort);
        }
        LocalDateTime ende = t.ende() == null ? t.beginn().plusMinutes(60) : t.ende();
        if (!ende.toLocalDate().equals(tag) || !ende.isAfter(t.beginn())) {
            return null;
        }
        return new Normal(titel, t.beginn(), ende, ort);
    }

    private static boolean gleich(Vorhanden v, Normal n) {
        return Objects.equals(v.titel(), n.titel()) && Objects.equals(v.beginn(), n.beginn()) && Objects.equals(v.ende(), n.ende())
                && Objects.equals(v.ort() == null ? "" : v.ort(), n.ort() == null ? "" : n.ort());
    }

    // ---------- Plan ----------

    /** Eine Datei (wie bisher, ohne gelernte Regeln). */
    public static Plan bauen(Quelle q, IcsParser.Ergebnis e, List<Vorhanden> bestand, List<ModulWahl> module, LocalDate heute, boolean mitVergangenen) {
        return bauen(List.of(new Teil(q, e)), bestand, module, List.of(), heute, mitVergangenen);
    }

    /** Ein Termin mit seiner Quelle und seiner Datei (Index in der Liste). */
    private record Gelesen(Quelle quelle, Termin termin, Normal normal, int datei) {
    }

    public static Plan bauen(List<Teil> teile, List<Vorhanden> bestand, List<ModulWahl> module, List<ModulErkennung.Regel> regeln, LocalDate heute,
                             boolean mitVergangenen) {
        Map<String, Vorhanden> nachSchluessel = new LinkedHashMap<>();
        for (Vorhanden v : bestand) {
            nachSchluessel.put(v.schluessel(), v);
        }
        Map<Grund, Integer> extra = new EnumMap<>(Grund.class);
        // Reihenfolge des Überschreibens: früheres Zeitraumende zuerst, bei gleichem Ende die frühere Datei der Liste; der letzte gewinnt
        List<Integer> reihenfolge = new ArrayList<>();
        for (int i = 0; i < teile.size(); i++) {
            reihenfolge.add(i);
        }
        reihenfolge.sort(Comparator.comparing((Integer i) -> teile.get(i).ergebnis().spaetestes(), Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(i -> i));
        Map<String, Gelesen> nachTermin = new LinkedHashMap<>();
        Map<Quelle, List<Zeitraum>> zeitraeume = new EnumMap<>(Quelle.class);
        for (int i : reihenfolge) {
            Teil teil = teile.get(i);
            Set<String> inDieserDatei = new HashSet<>();
            if (teil.ergebnis().fruehestes() != null) {
                zeitraeume.computeIfAbsent(teil.quelle(), k -> new ArrayList<>()).add(new Zeitraum(teil.ergebnis().fruehestes(), teil.ergebnis().spaetestes()));
            }
            for (Termin t : teil.ergebnis().termine()) {
                Normal n = normal(teil.quelle(), t);
                if (n == null) {
                    extra.merge(Grund.MEHRTAEGIG, 1, Integer::sum);
                    continue;
                }
                String s = teil.quelle() + "|" + schluessel(t.uid(), t.vorkommen(), n.titel(), n.beginn(), n.ende());
                if (!inDieserDatei.add(s)) {
                    extra.merge(Grund.DOPPELT, 1, Integer::sum);
                    continue;
                }
                nachTermin.remove(s); // in einer späteren Datei: dieser gewinnt und rückt ans Ende
                nachTermin.put(s, new Gelesen(teil.quelle(), t, n, i));
            }
        }
        Map<String, Zeile> gruppen = new LinkedHashMap<>();
        int vergangen = 0;
        for (Map.Entry<String, Gelesen> eintrag : nachTermin.entrySet()) {
            Gelesen g = eintrag.getValue();
            Quelle q = g.quelle();
            Termin t = g.termin();
            Normal n = g.normal();
            Vorhanden v = nachSchluessel.get(eintrag.getKey());
            boolean pruefung = q == Quelle.STINE && t.pruefung();
            Status status = t.regel() ? Status.REGEL : v == null ? (pruefung ? Status.PRUEFUNG : Status.NEU) : gleich(v, n) ? Status.SCHON : Status.AKTUALISIEREN;
            if (!mitVergangenen && n.beginn().toLocalDate().isBefore(heute)) {
                vergangen++;
                continue;
            }
            LocalTime von = t.ganztaegig() && q == Quelle.STINE ? null : n.beginn().toLocalTime();
            LocalTime bis = n.ende() == null || t.ganztaegig() ? null : n.ende().toLocalTime();
            String gruppe = q + "|" + n.titel() + "|" + n.beginn().getDayOfWeek() + "|" + von + "|" + bis + "|" + n.ort() + "|" + t.ganztaegig() + "|" + pruefung
                    + "|" + (status == Status.REGEL);
            Zeile z = gruppen.computeIfAbsent(gruppe, k -> new Zeile(q, n.titel(), n.beginn().getDayOfWeek(), von, bis, n.ort(), t.ganztaegig(), pruefung));
            z.vorkommen.add(new Vorkommen(t.uid(), t.vorkommen(), n.titel(), n.beginn(), n.ende(), n.ort(), status, v == null ? null : v.id(),
                    v == null ? null : v.modulId()));
            z.begrenzt |= t.begrenzt();
            if (z.kategorie == null) {
                z.kategorie = t.kategorie();
            }
        }
        List<Zeile> zeilen = new ArrayList<>(gruppen.values());
        Map<Long, Vorhanden> nachId = new HashMap<>();
        bestand.forEach(v -> nachId.put(v.id(), v));
        for (Zeile z : zeilen) {
            z.vorkommen.sort(Comparator.comparing(v -> v.beginn));
            Set<Long> vorhandeneModule = new HashSet<>();
            boolean ohneModul = false;
            boolean blockiert = false;
            for (Vorkommen vo : z.vorkommen) {
                Vorhanden v = vo.vorhandenId == null ? null : nachId.get(vo.vorhandenId);
                if (v != null) {
                    blockiert |= v.blockiert();
                    if (v.modulId() == null) {
                        ohneModul = true;
                    } else {
                        vorhandeneModule.add(v.modulId());
                    }
                }
            }
            if (vorhandeneModule.size() == 1 && !ohneModul) {
                z.modulId = vorhandeneModule.iterator().next();
                z.herkunft = Herkunft.BESTAND;
            } else {
                ModulErkennung.Treffer treffer = ModulErkennung.erkennen(z.quelle.name(), z.titel, z.kategorie, module, regeln);
                z.modulId = treffer.modulId();
                z.modulMehrdeutig = treffer.mehrdeutig();
                z.herkunft = treffer.modulId() == null ? Herkunft.KEINE : treffer.herkunft();
            }
            z.blockiert = z.quelle == Quelle.STINE && blockiert;
            statusRechnen(z);
            z.gewaehlt = z.status == Status.NEU || z.status == Status.AKTUALISIEREN;
        }
        zeilen.sort(Comparator.comparing(Zeile::ersterTag).thenComparing(z -> z.von == null ? LocalTime.MIN : z.von).thenComparing(z -> z.titel));
        List<Fehlend> fehlend = new ArrayList<>();
        Set<String> dateiSchluessel = nachTermin.keySet();
        for (Vorhanden v : bestand) {
            Quelle q = Quelle.von(v.quelle());
            LocalDate tag = v.beginn().toLocalDate();
            boolean imZeitraum = q != null && zeitraeume.getOrDefault(q, List.of()).stream().anyMatch(r -> r.enthaelt(tag));
            if (imZeitraum && !tag.isBefore(heute) && !v.erledigt() && !dateiSchluessel.contains(v.schluessel())) {
                fehlend.add(new Fehlend(v.id(), v.titel(), tag, v.beginn().toLocalTime(), v.ende() != null && v.beginn().toLocalTime().equals(LocalTime.MIN)));
            }
        }
        fehlend.sort(Comparator.comparing(Fehlend::datum).thenComparing(Fehlend::beginn));
        LocalDate von = teile.stream().map(t -> t.ergebnis().fruehestes()).filter(Objects::nonNull).min(LocalDate::compareTo).orElse(null);
        LocalDate bis = teile.stream().map(t -> t.ergebnis().spaetestes()).filter(Objects::nonNull).max(LocalDate::compareTo).orElse(null);
        return new Plan(teile.isEmpty() ? null : teile.get(0).quelle(), zeilen, fehlend, vergangen, extra, von, bis, zeitraeume);
    }

    /** Eine Serie des aktiven Semesterplans im Kalender (für den Abgleich, F12). */
    public record PlanSerie(Long modulId, DayOfWeek tag, LocalTime von, LocalTime bis, LocalDate start, LocalDate ende) {
        boolean deckt(Zeile z, LocalDate datum) {
            return modulId != null && modulId.equals(z.modulId) && tag == z.wochentag && von != null && von.equals(z.von) && bis != null
                    && bis.equals(z.bis) && start != null && ende != null && !datum.isBefore(start) && !datum.isAfter(ende);
        }
    }

    /**
     * Semester-Planer (F12): Eine neue Stine-Zeile, deren Termine alle zu einer Serie des aktiven Semesterplans passen (gleiches Modul, Wochentag,
     * Uhrzeit, im Zeitraum der Serie), steht schon im Kalender: Status „Im Semester-Planer“, nicht gewählt und nicht wählbar (kein Doppel).
     */
    public static void semesterplanAbgleichen(Plan plan, List<PlanSerie> serien) {
        if (serien.isEmpty()) {
            return;
        }
        for (Zeile z : plan.zeilen()) {
            if (z.quelle != Quelle.STINE || z.status != Status.NEU || z.modulId == null || z.vorkommen.isEmpty()) {
                continue;
            }
            boolean alle = z.vorkommen.stream().allMatch(v -> serien.stream().anyMatch(s -> s.deckt(z, v.beginn.toLocalDate())));
            if (alle) {
                z.status = Status.AUS_SEMESTERPLAN;
                z.gewaehlt = false;
            }
        }
    }

    /** Rechnet den Status der Zeile aus ihren Vorkommen und ihrem Modul (F4: ein eingetragener Termin ohne Modul wird "Aktualisieren", nur das Modul). */
    public static void statusRechnen(Zeile z) {
        Set<Status> s = new HashSet<>();
        z.vorkommen.forEach(v -> s.add(v.status));
        boolean modul = z.vorkommen.stream().anyMatch(v -> v.modulFehlt(z));
        z.nurModul = false;
        if (s.contains(Status.REGEL)) {
            z.status = Status.REGEL;
        } else if (s.contains(Status.PRUEFUNG)) {
            z.status = Status.PRUEFUNG;
        } else if (s.contains(Status.NEU)) {
            z.status = Status.NEU;
        } else if (s.contains(Status.AKTUALISIEREN)) {
            z.status = Status.AKTUALISIEREN;
        } else if (modul) {
            z.status = Status.AKTUALISIEREN;
            z.nurModul = true;
        } else {
            z.status = Status.SCHON;
        }
    }

    // ---------- Wahl in der Vorschau und Lernen ----------

    /**
     * Der Nutzer wählt für eine Zeile ein Modul (oder "Keinem Modul", {@code modulId} null und {@code keinem} true). Alle anderen Zeilen mit gleichem Schlüssel
     * (gleiche Quelle; Kategorie, sonst Titelkern), in denen der Nutzer nicht selbst gewählt hat, bekommen sofort dasselbe Modul. "Keinem Modul" gilt nur für
     * diese Zeile und wird nie weitergegeben. Eine geänderte, wählbare Zeile wird gewählt.
     *
     * @return wie viele andere Zeilen dasselbe Modul bekommen haben
     */
    public static int waehlen(Plan plan, Zeile z, Long modulId, boolean keinem) {
        int naechste = plan.zeilen().stream().mapToInt(x -> x.wahl).max().orElse(0) + 1;
        z.modulId = keinem ? null : modulId;
        z.keinModul = keinem;
        z.herkunft = keinem ? Herkunft.KEINE : Herkunft.GEWAEHLT;
        z.wahl = naechste;
        z.modulMehrdeutig = false;
        statusRechnen(z);
        if (z.waehlbar()) {
            z.gewaehlt = true;
        }
        if (keinem || modulId == null) {
            return 0;
        }
        ModulErkennung.Regel schluessel = ModulErkennung.lernSchluessel(z.quelle.name(), z.titel, z.kategorie);
        if (schluessel == null) {
            return 0;
        }
        int geaendert = 0;
        for (Zeile andere : plan.zeilen()) {
            if (andere == z || andere.modulBestimmt() || !schluessel.equals(ModulErkennung.lernSchluessel(andere.quelle.name(), andere.titel, andere.kategorie))) {
                continue;
            }
            andere.modulId = modulId;
            andere.herkunft = Herkunft.GELERNT;
            andere.modulMehrdeutig = false;
            Status vorher = andere.status;
            statusRechnen(andere);
            if (andere.waehlbar() && (andere.status == Status.NEU || andere.status == Status.AKTUALISIEREN || vorher != andere.status)) {
                andere.gewaehlt = true;
            }
            geaendert++;
        }
        return geaendert;
    }

    /** Die Regeln, die beim Übernehmen gespeichert werden: je Schlüssel die neueste Wahl des Nutzers (nur gewählte Module, nie "Keinem Modul"). */
    public static List<ModulErkennung.Regel> neueRegeln(Plan plan) {
        Map<ModulErkennung.Regel, Zeile> neueste = new LinkedHashMap<>();
        for (Zeile z : plan.zeilen()) {
            if (z.herkunft != Herkunft.GEWAEHLT || z.modulId == null) {
                continue;
            }
            ModulErkennung.Regel s = ModulErkennung.lernSchluessel(z.quelle.name(), z.titel, z.kategorie);
            if (s != null && (!neueste.containsKey(s) || neueste.get(s).wahl < z.wahl)) {
                neueste.put(s, z);
            }
        }
        List<ModulErkennung.Regel> aus = new ArrayList<>();
        neueste.forEach((s, z) -> aus.add(new ModulErkennung.Regel(s.quelle(), s.art(), s.schluessel(), z.modulId)));
        return aus;
    }

    /** Das Modul, das ein Vorkommen beim Übernehmen bekommt: ein vorhandenes Modul bleibt, außer der Nutzer hat in der Vorschau selbst bestimmt. */
    public static Long modulFuer(Zeile z, Vorkommen v) {
        return z.modulBestimmt() || v.vorhandenModulId == null ? z.modulId : v.vorhandenModulId;
    }

    /** Das Modul zu einem Titel ohne Kategorie und ohne Regeln (Kürzel, dann Name; nie raten). */
    static ModulErkennung.Treffer modulZu(String titel, List<ModulWahl> module) {
        return ModulErkennung.erkennen("", titel, null, module, List.of());
    }

    /** Die erkannte Quelle der Datei; null = unklar (Wahl in der Zeile): kein oder beide Merkmale, oder die UIDs widersprechen dem PRODID. */
    public static Quelle erkennen(IcsParser.Merkmale m) {
        boolean moodle = m.prodidMoodle();
        boolean stine = m.prodidStine();
        if (moodle == stine) {
            return null;
        }
        if (moodle && m.uidStine() || stine && m.uidMoodle()) {
            return null;
        }
        return moodle ? Quelle.MOODLE : Quelle.STINE;
    }
}
