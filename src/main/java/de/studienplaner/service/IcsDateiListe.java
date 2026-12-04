package de.studienplaner.service;

import de.studienplaner.service.IcsVorschau.Quelle;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/**
 * Die Dateiliste des Kalender-Imports (rein, ohne JavaFX und Spring; Block C2, F2/F3): bis 12 Dateien, je Datei Zustand, Quelle (erkannt oder gewählt),
 * Zeitraum und Termine; dieselbe Datei (gleicher Pfad oder gleicher Inhalt) kommt nur einmal hinein; zusammen höchstens 5000 Termine (in der Reihenfolge der
 * Liste). Eine fehlerhafte Datei blockiert die anderen nie. Der Inhalt bleibt nur als gelesenes Ergebnis im Speicher, der Hash nur zum Vergleich.
 */
public final class IcsDateiListe {

    public static final int MAX_DATEIEN = 12;
    public static final int MAX_TERMINE_GESAMT = IcsParser.MAX_TERMINE;

    public enum Zustand { LIEST, OK, HINWEIS, QUELLE_WAEHLEN, FEHLER }

    /** Was beim Hinzufügen geschah. */
    public enum Hinzu { NEU, SCHON_IN_LISTE }

    /** Eine Datei der Liste. */
    public static final class Datei {
        public final Path pfad;
        private Zustand zustand = Zustand.LIEST;
        private IcsParser.Ergebnis ergebnis;
        private Quelle erkannt;
        private Quelle gewaehlt;
        private String fehler;
        private String hash;
        private long groesse;
        private long geaendert;
        private IcsCodierung.Art codierung;
        private String hinweis;
        private boolean zuViele;

        Datei(Path pfad) {
            this.pfad = pfad;
        }

        public Zustand zustand() {
            return zustand;
        }

        public IcsParser.Ergebnis ergebnis() {
            return ergebnis;
        }

        /** Die Quelle: erkannt, sonst in der Zeile gewählt; null = noch keine. */
        public Quelle quelle() {
            return erkannt != null ? erkannt : gewaehlt;
        }

        /** Muss die Quelle in der Zeile gewählt werden (nicht erkannt)? */
        public boolean quelleWaehlbar() {
            return ergebnis != null && erkannt == null;
        }

        public Quelle gewaehlt() {
            return gewaehlt;
        }

        public String fehler() {
            return fehler;
        }

        public long groesse() {
            return groesse;
        }

        public long geaendert() {
            return geaendert;
        }

        public String name() {
            return pfad.getFileName() == null ? pfad.toString() : pfad.getFileName().toString();
        }

        /** Kann die Datei übernommen werden (OK oder Hinweis)? */
        public boolean brauchbar() {
            return zustand == Zustand.OK || zustand == Zustand.HINWEIS;
        }
    }

    private final List<Datei> dateien = new ArrayList<>();

    public List<Datei> dateien() {
        return List.copyOf(dateien);
    }

    private static String vergleich(Path p) {
        return p.toAbsolutePath().normalize().toString().toLowerCase(Locale.ROOT);
    }

    /**
     * Nimmt eine Datei auf (Zustand "wird gelesen"). Derselbe Pfad wird nicht doppelt aufgenommen. Die 13. Datei kommt als Zeile mit Fehler hinein, die
     * anderen bleiben, wie sie sind.
     *
     * @return die neue Zeile, oder null, wenn der Pfad schon in der Liste steht
     */
    public Datei hinzufuegen(Path pfad) {
        for (Datei d : dateien) {
            if (vergleich(d.pfad).equals(vergleich(pfad))) {
                return null;
            }
        }
        Datei d = new Datei(pfad);
        dateien.add(d);
        if (dateien.size() > MAX_DATEIEN) {
            d.fehler = IcsText.zuVieleDateien(MAX_DATEIEN);
        }
        rechnen();
        return d;
    }

    /** Die 13. Datei und weitere: nicht lesen. */
    public boolean ueberGrenze(Datei d) {
        return dateien.indexOf(d) >= MAX_DATEIEN;
    }

    /**
     * Die Datei ist gelesen. Hat eine andere, schon gelesene Datei denselben Inhalt, wird diese Zeile entfernt.
     *
     * @return SCHON_IN_LISTE, wenn derselbe Inhalt schon in der Liste steht (die Zeile ist dann weg)
     */
    public Hinzu gelesen(Datei d, IcsDatei.Inhalt inhalt, IcsParser.Ergebnis ergebnis) {
        if (!dateien.contains(d)) {
            return Hinzu.NEU; // inzwischen entfernt: das Ergebnis verfällt
        }
        for (Datei andere : dateien) {
            if (andere != d && inhalt.hash().equals(andere.hash)) {
                dateien.remove(d);
                rechnen();
                return Hinzu.SCHON_IN_LISTE;
            }
        }
        d.ergebnis = ergebnis;
        d.hash = inhalt.hash();
        d.groesse = inhalt.groesse();
        d.geaendert = inhalt.geaendert();
        d.codierung = inhalt.codierung();
        d.erkannt = IcsVorschau.erkennen(ergebnis.merkmale());
        d.fehler = ergebnis.termine().isEmpty() ? IcsText.KEINE_TERMINE : null;
        rechnen();
        return Hinzu.NEU;
    }

    public void fehler(Datei d, String grund) {
        d.fehler = grund;
        rechnen();
    }

    /** Ein Hinweis an genau dieser Zeile (zum Beispiel: die Datei hat sich seit dem Entwurf geändert). */
    public void hinweis(Datei d, String text) {
        d.hinweis = text;
        rechnen();
    }

    public void quelleWaehlen(Datei d, Quelle q) {
        d.gewaehlt = q;
        rechnen();
    }

    public void entfernen(Datei d) {
        dateien.remove(d);
        rechnen();
    }

    /** Die Zustände in der Reihenfolge der Liste; die Grenze von 5000 Terminen zählt über alle brauchbaren Dateien von oben nach unten. */
    private void rechnen() {
        int summe = 0;
        for (int i = 0; i < dateien.size(); i++) {
            Datei d = dateien.get(i);
            d.zuViele = false;
            if (d.fehler != null || i >= MAX_DATEIEN) {
                d.zustand = Zustand.FEHLER;
            } else if (d.ergebnis == null) {
                d.zustand = Zustand.LIEST;
            } else if (d.quelle() == null) {
                d.zustand = Zustand.QUELLE_WAEHLEN;
            } else if (summe + d.ergebnis.erkannt() > MAX_TERMINE_GESAMT) {
                d.zustand = Zustand.FEHLER;
                d.zuViele = true;
            } else {
                summe += d.ergebnis.erkannt();
                // nur Windows-1252 ist ein Hinweis (Umlaute evtl. falsch); UTF-8, UTF-16 und UTF-32 sind sicher erkannt
                boolean hinweis = d.ergebnis.uebersprungenGesamt() > 0 || d.hinweis != null || d.codierung == IcsCodierung.Art.WINDOWS_1252;
                d.zustand = hinweis ? Zustand.HINWEIS : Zustand.OK;
            }
        }
    }

    /** Liest noch eine Datei? */
    public boolean liestNoch() {
        return dateien.stream().anyMatch(d -> d.zustand == Zustand.LIEST);
    }

    /** Weiter geht es, sobald mindestens eine Datei brauchbar ist. */
    public boolean weiterMoeglich() {
        return dateien.stream().anyMatch(Datei::brauchbar);
    }

    /** Die brauchbaren Dateien für die Vorschau (Reihenfolge der Liste). */
    public List<IcsVorschau.Teil> teile() {
        List<IcsVorschau.Teil> t = new ArrayList<>();
        dateien.stream().filter(Datei::brauchbar).forEach(d -> t.add(new IcsVorschau.Teil(d.quelle(), d.ergebnis)));
        return t;
    }

    // ---------- Texte je Zeile (nur Zahlen, nie ein Titel) ----------

    private static final String[] MONATE = Sprache.englisch()
            ? new String[] {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"}
            : new String[] {"Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember"};
    private static final String[] MONATE_KURZ = Sprache.englisch()
            ? new String[] {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"}
            : new String[] {"Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez"};

    /** "November 2026", wenn alles in einem Monat liegt, sonst "02.11.–29.11.2026" (über den Jahreswechsel mit beiden Jahren). */
    public static String zeitraum(LocalDate von, LocalDate bis) {
        if (von == null || bis == null) {
            return "";
        }
        if (YearMonth.from(von).equals(YearMonth.from(bis))) {
            return MONATE[von.getMonthValue() - 1] + " " + von.getYear();
        }
        String a = String.format("%02d.%02d.", von.getDayOfMonth(), von.getMonthValue());
        String b = String.format("%02d.%02d.%04d", bis.getDayOfMonth(), bis.getMonthValue(), bis.getYear());
        return (von.getYear() == bis.getYear() ? a : a + von.getYear()) + "–" + b;
    }

    public static String zeitraum(Datei d) {
        return d.ergebnis == null ? "" : zeitraum(d.ergebnis.fruehestes(), d.ergebnis.spaetestes());
    }

    /** "33 (16 vergangen)" oder "33". */
    public static String termine(Datei d, LocalDate heute) {
        if (d.ergebnis == null) {
            return "";
        }
        long vergangen = d.ergebnis.termine().stream().filter(t -> t.beginn().toLocalDate().isBefore(heute)).count();
        return d.ergebnis.erkannt() + (vergangen > 0 ? " (" + vergangen + Sprache.t(" vergangen)", " past)") : "");
    }

    public static String status(Datei d) {
        return switch (d.zustand) {
            case LIEST -> IcsText.DATEI_LIEST;
            case OK -> IcsText.DATEI_OK;
            case HINWEIS -> IcsText.DATEI_HINWEIS;
            case QUELLE_WAEHLEN -> IcsText.QUELLE_PLATZHALTER;
            case FEHLER -> IcsText.DATEI_FEHLER;
        };
    }

    /** Der Grund in der Blase (Fehler) oder im Tooltip (OK, Hinweis): Zahlen, Gründe, Codierung; nie ein Titel. */
    public static String grund(Datei d) {
        if (d.zustand == Zustand.FEHLER) {
            return d.zuViele ? IcsText.zuVieleTermine(MAX_TERMINE_GESAMT) : d.fehler;
        }
        if (d.zustand == Zustand.QUELLE_WAEHLEN) {
            return IcsText.QUELLE_UNKLAR;
        }
        if (d.ergebnis == null) {
            return IcsText.GRUND_LIEST;
        }
        List<String> teile = new ArrayList<>();
        teile.add(IcsText.gelesen(d.ergebnis.erkannt(), d.ergebnis.uebersprungen()));
        teile.add(IcsText.codierung(d.codierung == null ? "" : d.codierung.anzeige()));
        if (d.hinweis != null) {
            teile.add(d.hinweis);
        }
        return String.join("\n", teile);
    }

    /** Die Kopfzeile der Vorschau: "3 Dateien · Stine Jun, Jul · Moodle Jun · 12 vergangene ausgeblendet". */
    public String kopfzeile(int vergangen, boolean mitVergangenen) {
        List<Datei> brauchbar = dateien.stream().filter(Datei::brauchbar).toList();
        List<String> teile = new ArrayList<>();
        teile.add(IcsText.dateienAnzahl(brauchbar.size()));
        Map<Quelle, TreeSet<YearMonth>> monate = new EnumMap<>(Quelle.class);
        for (Datei d : brauchbar) {
            LocalDate von = d.ergebnis.fruehestes();
            LocalDate bis = d.ergebnis.spaetestes();
            if (von == null) {
                continue;
            }
            for (YearMonth m = YearMonth.from(von); !m.isAfter(YearMonth.from(bis)); m = m.plusMonths(1)) {
                monate.computeIfAbsent(d.quelle(), k -> new TreeSet<>()).add(m);
            }
        }
        monate.forEach((q, liste) -> teile.add(q.anzeige() + " " + String.join(", ", liste.stream().map(m -> MONATE_KURZ[m.getMonthValue() - 1]).toList())));
        if (!mitVergangenen && vergangen > 0) {
            teile.add(IcsText.vergangenAusgeblendet(vergangen));
        }
        return String.join(" · ", teile);
    }

    /** Für den Entwurf: Pfad, Größe, Zeitstempel und eine selbst gewählte Quelle je Datei (nie der Inhalt, nie der Hash). */
    public List<IcsEntwurf.DateiDaten> entwurf() {
        List<IcsEntwurf.DateiDaten> aus = new ArrayList<>();
        for (Datei d : dateien) {
            aus.add(new IcsEntwurf.DateiDaten(d.pfad.toString(), d.groesse, d.geaendert, d.gewaehlt == null ? null : d.gewaehlt.name()));
        }
        return aus;
    }

    /** Stimmt die Datei noch mit dem Entwurf überein (Größe und Zeitstempel)? */
    public static boolean unveraendert(Datei d, IcsEntwurf.DateiDaten e) {
        return d.groesse == e.groesse() && d.geaendert == e.geaendert() && Objects.equals(d.pfad.toString(), e.pfad());
    }
}
