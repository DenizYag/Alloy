package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Der ganze Stand eines Semesterplans (rein): Einstellungen aus Schritt 1, die Module aus Schritt 2 mit Gruppen und Anwesend-Haken, die Wahl
 * aus Schritt 3 mit Schlössern und Gruppenstatus. Er wird als JSON in der Tabelle {@code entwurf} gespeichert (Art SEMESTERPLAN, {@link EntwurfJson}).
 * Aus eingefügten Stine-Texten stehen hier nur Gruppenname, Nummer, Tag, Uhrzeit und Zeitraum; nie Rohtext, Personen oder Links.
 * Öffentliche Felder, damit JSON sie ohne weiteren Code liest und schreibt; Datum und Uhrzeit als Text (wie bei den übrigen Entwürfen).
 */
public final class SemesterplanDaten {

    /** Gewicht eines Wunsches: links Egal, Mitte Nett, rechts Wichtig. */
    public static final int EGAL = 0;
    public static final int NETT = 1;
    public static final int WICHTIG = 2;

    /** Status einer gewählten Gruppe nach der Anmeldung. */
    public static final String GEWAEHLT = "GEWAEHLT";
    public static final String ANGENOMMEN = "ANGENOMMEN";
    public static final String ABGELEHNT = "ABGELEHNT";

    public String name = "";
    public int semester;
    public int mindestLp = 30;
    public int hoechstensModule = 6;
    /** Module mit mehr Punkten kommen nicht in Frage; 0 = keine Grenze. */
    public int hoechsteLp;
    public boolean pflichtImmer = true;
    public Wuensche wuensche = new Wuensche();
    public List<ModulPlan> module = new ArrayList<>();
    /** Startwert des letzten Würfelns (0 = erster Vorschlag). */
    public long startwert;
    /** true, sobald Schritt 3 einen Plan berechnet hat. */
    public boolean geplant;

    public static final class Wuensche {
        public int wenigTage = NETT;
        public int tageNah = EGAL;
        public List<String> wunschtage = new ArrayList<>();
        public int wunschtagePrio = EGAL;
        public List<String> ausgeschlossen = new ArrayList<>();
        public int ausgeschlossenPrio = EGAL;
        public String frueheste = "08:00";
        public int fruehestePrio = EGAL;
        public String spaeteste = "18:00";
        public int spaetestePrio = EGAL;
        public int pauseMinuten = 15;
        public int pausePrio = EGAL;
    }

    public static final class ModulPlan {
        public long modulId;
        /** Spalte „Im Plan“ in Schritt 2. */
        public boolean imPlan = true;
        public boolean anwesendUebung;
        public boolean anwesendVorlesung;
        public List<GruppeDaten> gruppen = new ArrayList<>();
        public List<ZeitDaten> vorlesung = new ArrayList<>();
        /** Schritt 3: im Plan gewählt. */
        public boolean gewaehlt;
        /** Nummer der gewählten Gruppe; null = keine (Modul ohne Gruppen oder nicht gewählt). */
        public Integer gruppe;
        public boolean modulFixiert;
        public boolean gruppeFixiert;

        public Optional<GruppeDaten> gruppeMitNummer(Integer nummer) {
            return nummer == null ? Optional.empty() : gruppen.stream().filter(g -> g.nummer == nummer).findFirst();
        }

        /**
         * Ergänzt eingelesene Gruppen: Eine Gruppe mit gleichem Namen wird ersetzt (Haken und Status bleiben), neue kommen dazu. Die Nummer
         * ist eindeutig: Ist sie schon an eine andere Gruppe vergeben (z. B. „Z1 - 1“ und „Z2 - 1“), bekommt die neue die nächste freie.
         */
        public void gruppenErgaenzen(List<GruppeDaten> neu) {
            for (GruppeDaten g : neu) {
                Optional<GruppeDaten> gleich = gruppen.stream().filter(a -> a.name.equals(g.name)).findFirst();
                if (gleich.isPresent()) {
                    gleich.get().zeiten = new ArrayList<>(g.zeiten);
                    continue;
                }
                if (gruppeMitNummer(g.nummer).isPresent()) {
                    g.nummer = gruppen.stream().mapToInt(a -> a.nummer).max().orElse(0) + 1;
                }
                gruppen.add(g);
            }
        }

        /** Ergänzt Vorlesungszeiten; eine Zeit mit gleichem Tag, Beginn und Ende wird ersetzt (genauere Daten gewinnen). */
        public void vorlesungErgaenzen(List<ZeitDaten> neu) {
            for (ZeitDaten z : neu) {
                vorlesung.removeIf(a -> java.util.Objects.equals(a.tag, z.tag) && java.util.Objects.equals(a.von, z.von)
                        && java.util.Objects.equals(a.bis, z.bis));
                vorlesung.add(z);
            }
        }
    }

    public static final class GruppeDaten {
        public String name = "";
        public int nummer;
        public List<ZeitDaten> zeiten = new ArrayList<>();
        /** Haken „Möglich“ im Gruppen-Fenster. */
        public boolean moeglich = true;
        /** GEWAEHLT, ANGENOMMEN, ABGELEHNT oder null (noch nicht gewählt). */
        public String status;

        public static GruppeDaten aus(KleingruppenParser.Gruppe gruppe) {
            GruppeDaten g = new GruppeDaten();
            g.name = gruppe.name();
            g.nummer = gruppe.nummer();
            gruppe.zeiten().forEach(z -> g.zeiten.add(ZeitDaten.aus(z)));
            return g;
        }

        public boolean abgelehnt() {
            return ABGELEHNT.equals(status);
        }
    }

    public static final class ZeitDaten {
        public String tag;
        public String von;
        public String bis;
        /** null = ohne Zeitraum (Vorlesung von Hand). */
        public String start;
        public String ende;
        public int intervall = 1;

        public static ZeitDaten aus(Lehrzeit z) {
            ZeitDaten d = new ZeitDaten();
            d.tag = z.wochentag().name();
            d.von = z.von().toString();
            d.bis = z.bis().toString();
            d.start = z.start() == null ? null : z.start().toString();
            d.ende = z.ende() == null ? null : z.ende().toString();
            d.intervall = z.intervallWochen();
            return d;
        }

        /** Die Zeit als Termin; ohne eigenen Zeitraum gilt {@code ersatzStart} bis {@code ersatzEnde}. Null bei unlesbaren Werten. */
        public Lehrzeit lehrzeit(LocalDate ersatzStart, LocalDate ersatzEnde) {
            try {
                return new Lehrzeit(DayOfWeek.valueOf(tag), LocalTime.parse(von), LocalTime.parse(bis),
                        start == null ? ersatzStart : LocalDate.parse(start), ende == null ? ersatzEnde : LocalDate.parse(ende), intervall);
            } catch (RuntimeException unlesbar) {
                return null;
            }
        }
    }

    public Optional<ModulPlan> modul(long modulId) {
        return module.stream().filter(m -> m.modulId == modulId).findFirst();
    }

    /** Der Plan-Eintrag eines Moduls; fehlt er, wird er angelegt (neues Modul in Schritt 2). */
    public ModulPlan modulOderNeu(long modulId) {
        return modul(modulId).orElseGet(() -> {
            ModulPlan neu = new ModulPlan();
            neu.modulId = modulId;
            module.add(neu);
            return neu;
        });
    }

    /** Der Plan-Eintrag eines Moduls oder ein neuer mit Standardwerten, ohne ihn anzulegen (Lesen ändert nichts). */
    public ModulPlan modulOderNeuOhneAnlegen(long modulId) {
        return modul(modulId).orElseGet(() -> {
            ModulPlan neu = new ModulPlan();
            neu.modulId = modulId;
            return neu;
        });
    }

    public String alsText() {
        return EntwurfJson.schreiben(this);
    }

    public static SemesterplanDaten aus(String text) {
        return EntwurfJson.lesen(text, SemesterplanDaten.class);
    }

    public SemesterplanDaten kopie() {
        return aus(alsText());
    }
}
