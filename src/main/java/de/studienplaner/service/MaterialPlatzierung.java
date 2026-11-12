package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Belegt;
import de.studienplaner.service.LernplanAnalyse.Einheit;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Der Verteiler für Material-Stücke (reine Klasse, kein Spring, kein JavaFX): Jedes offene Stück eines Moduls bekommt eine Einheit zeitlich passend, nach allen
 * Regeln der {@link Verteilerregeln}. Das Fenster eines Stücks: [Freigabe-Zeitpunkt, Abgabe-Zeitpunkt] (nicht vor heute und dem Planstart), nie am oder nach dem
 * Prüfungstag. Passt etwas nicht hinein, steht es mit Grund in {@link Ergebnis#ohnePlatz()} (Warnung, nichts wird erzwungen). Einzige Stelle für Platzsuche und
 * Fensterregel des Materials: Lern-Planer und Materialplan setzen hier, Wochenplan, Kalender und Nachholen sperren über {@link #fensterSperre}.
 */
public final class MaterialPlatzierung {

    private MaterialPlatzierung() {
    }

    /**
     * Ein Stück, das eine Einheit braucht.
     *
     * @param faellig die Abgabe (Blatt) bzw. die nächste Freigabe (Ende des Kalendereintrags)
     * @param pruefung der Prüfungstag des Moduls (null = unbekannt)
     * @param freigabeZeit die Uhrzeit der Freigabe: Am Freigabetag liegt die Einheit nicht davor (null = ohne Uhrzeit)
     * @param faelligZeit die Uhrzeit der Abgabe bzw. Fälligkeit: Am Fälligkeitstag endet die Einheit nicht danach (null = ohne Uhrzeit)
     */
    public record Stueck(long modulId, String modul, String titel, boolean blatt, LocalDate freigabe, LocalDate faellig, LocalDate pruefung,
                         LocalTime freigabeZeit, LocalTime faelligZeit) {

        public Stueck(long modulId, String modul, String titel, boolean blatt, LocalDate freigabe, LocalDate faellig, LocalDate pruefung) {
            this(modulId, modul, titel, blatt, freigabe, faellig, pruefung, null, null);
        }

        public Stueck(long modulId, String modul, String titel, boolean blatt, LocalDate freigabe, LocalDate faellig, LocalDate pruefung, LocalTime freigabeZeit) {
            this(modulId, modul, titel, blatt, freigabe, faellig, pruefung, freigabeZeit, null);
        }

        /**
         * Das Stück eines Kalendereintrags (Folien oder Übungsblatt): Freigabe = Beginn, Abgabe bzw. Fälligkeit = Ende, beide mit Uhrzeit. Die einzige Stelle,
         * die aus dem Kalender ein Stück baut (Lern-Planer, Nachholen, Kalender-Sperre).
         */
        public static Stueck aus(MaterialZaehlung.Stueck s, long modulId, LocalDate pruefung) {
            KalenderTermin t = s.termin();
            return new Stueck(modulId, t.modulName(), t.titel(), t.art() == de.studienplaner.model.KalenderArt.UEBUNGSBLATT, t.start().toLocalDate(),
                    s.faelligTag(), pruefung, t.start().toLocalTime(), t.ende() == null ? null : t.ende().toLocalTime());
        }

        /** Hat die Abgabe bzw. Fälligkeit eine Uhrzeit (nach 0:00)? Dann liegt das Fenster bis zu diesem Zeitpunkt, sonst bis zum Vortag (Blatt) bzw. Tagesende. */
        public boolean mitFaelligZeit() {
            return faelligZeit != null && faelligZeit.isAfter(LocalTime.MIN);
        }

        /**
         * Die belegten Zeiten samt dem Rest des Fensters: vor der Freigabe-Uhrzeit am Freigabetag und ab der Abgabe-Uhrzeit am Abgabetag darf die Einheit dieses Stücks
         * nicht liegen. So ist das Fenster [Freigabe-Zeitpunkt, Abgabe-Zeitpunkt].
         */
        public List<Belegt> mitFreigabeSperre(List<Belegt> belegt) {
            boolean vorn = freigabeZeit != null && freigabeZeit.isAfter(LocalTime.MIN);
            if (!vorn && !mitFaelligZeit()) {
                return belegt;
            }
            List<Belegt> liste = new ArrayList<>(belegt);
            if (vorn) {
                liste.add(new Belegt(freigabe, LocalTime.MIN, freigabeZeit));
            }
            if (mitFaelligZeit()) {
                liste.add(new Belegt(faellig, faelligZeit, LocalTime.of(23, 59)));
            }
            return liste;
        }

        /** Der letzte Tag, an dem die Einheit liegen darf (der Abgabetag selbst nur, wenn die Abgabe eine Uhrzeit hat: dann bis zu ihr). */
        public LocalDate bis() {
            LocalDate bis = blatt && !mitFaelligZeit() ? faellig.minusDays(1) : faellig;
            return pruefung != null && !bis.isBefore(pruefung) ? pruefung.minusDays(1) : bis;
        }

        /** Der erste Tag: die Freigabe, nie vor heute und nie vor dem Planstart. */
        public LocalDate ab(LocalDate heute, LocalDate planStart) {
            LocalDate ab = freigabe.isBefore(heute) ? heute : freigabe;
            return planStart != null && ab.isBefore(planStart) ? planStart : ab;
        }

        /** Ist die Abgabe bzw. Fälligkeit vorbei? Dann gilt Nachholen: Das Fenster sperrt nicht mehr, nur der Prüfungstag. */
        public boolean fristVorbei(LocalDateTime jetzt) {
            LocalDateTime ende = mitFaelligZeit() ? faellig.atTime(faelligZeit) : blatt ? faellig.atStartOfDay() : faellig.plusDays(1).atStartOfDay();
            return jetzt != null && !ende.isAfter(jetzt);
        }

        /** Der Titel der Einheit im Kalender ({@link MaterialplanText#arbeitTitel}); über ihn gehören Stück und Einheit zusammen. */
        public String lernTitel() {
            return MaterialplanText.arbeitTitel(titel, blatt);
        }
    }

    public record Gesetzt(Stueck stueck, Einheit einheit) {
    }

    /** Ein Stück ohne Platz: die Warnung im Lern-Planer und der Grund als kurzer Satz (für die Meldung beim Speichern des Materialplans). */
    public record Ohne(Stueck stueck, String warnung, String grund) {
    }

    public record Ergebnis(List<Gesetzt> gesetzt, List<Ohne> ohnePlatz) {
    }

    /**
     * Setzt die Stücke (früheste Fälligkeit zuerst); jeder gesetzte Platz zählt für die nächsten als belegt.
     *
     * @param belegt      Termine, Arbeit und lernfreie Tage ({@code Eingabe#belegt})
     * @param vorhandene  die schon gesetzten Einheiten des Plans (Pausen, Module pro Tag, Einheiten pro Modul und Tag)
     */
    public static Ergebnis platziere(LernOptionen optionen, List<Belegt> belegt, List<Einheit> vorhandene, List<Stueck> stuecke, LocalDate heute,
                                     LocalDate planStart) {
        List<Einheit> andere = new ArrayList<>(vorhandene);
        List<Gesetzt> gesetzt = new ArrayList<>();
        List<Ohne> ohne = new ArrayList<>();
        List<Stueck> geordnet = stuecke.stream().sorted(Comparator.comparing(Stueck::faellig).thenComparing(Stueck::freigabe)
                .thenComparingLong(Stueck::modulId).thenComparing(Stueck::titel)).toList();
        for (Stueck s : geordnet) {
            LocalDate ab = s.ab(heute, planStart);
            LocalDate bis = s.bis();
            Optional<Einheit> platz = bis.isBefore(ab) ? Optional.empty()
                    : Verteilerregeln.ersterPlatz(optionen, s.mitFreigabeSperre(belegt), andere, s.modulId(), optionen.einheitMinuten(), ab, bis, false);
            if (platz.isPresent()) {
                andere.add(platz.get());
                gesetzt.add(new Gesetzt(s, platz.get()));
            } else {
                String grund = bis.isBefore(ab) ? MaterialplanText.GRUND_FENSTER_LEER
                        : Verteilerregeln.grundKeinPlatz(optionen, s.mitFreigabeSperre(belegt), andere, s.modulId(), optionen.einheitMinuten(), ab).orElse(VerteilerText.GRUND_ZEIT);
                ohne.add(new Ohne(s, MaterialplanText.keinPlatz(s.modul(), s.titel()), grund));
            }
        }
        return new Ergebnis(gesetzt, ohne);
    }

    /**
     * Die harte Sperre beim Ziehen im Wochenplan: der Grund (ein Satz), warum eine Einheit des Stücks nicht an diesem Tag und Beginn liegen darf; leer, wenn es geht.
     * Gesperrt sind: vor der Freigabe (am Freigabetag vor ihrer Uhrzeit), ab dem Abgabetag (Blatt) bzw. nach der Fälligkeit (übriges Material) und ab dem
     * Prüfungstag. Alle anderen Regeln des Verteilers bleiben Warnungen ({@link Verteilerregeln}).
     */
    public static Optional<String> fensterSperre(Stueck s, LocalDate tag, LocalTime beginn) {
        return fensterSperre(s, tag, beginn, 0);
    }

    /**
     * Wie oben mit der Dauer: Hat die Abgabe bzw. Fälligkeit eine Uhrzeit, darf die Einheit am Abgabetag nur liegen, wenn sie davor endet; ohne Uhrzeit ist der
     * Abgabetag eines Blatts ganz gesperrt.
     */
    public static Optional<String> fensterSperre(Stueck s, LocalDate tag, LocalTime beginn, int dauerMinuten) {
        return fensterSperre(s, tag, beginn, dauerMinuten, null);
    }

    /**
     * Die EINE Fensterregel für alle Einstiege (Wochenplan, Kalender, Nachholen): wie oben; ist die Frist zu {@code jetzt} schon vorbei, wird nachgeholt und nur
     * noch der Prüfungstag sperrt (null = nie vorbei).
     */
    public static Optional<String> fensterSperre(Stueck s, LocalDate tag, LocalTime beginn, int dauerMinuten, LocalDateTime jetzt) {
        if (s.fristVorbei(jetzt)) {
            return s.pruefung() != null && !tag.isBefore(s.pruefung()) ? Optional.of(MaterialplanText.sperreNachPruefung(s.titel())) : Optional.empty();
        }
        if (tag.isBefore(s.freigabe()) || tag.equals(s.freigabe()) && s.freigabeZeit() != null && beginn != null && beginn.isBefore(s.freigabeZeit())) {
            return Optional.of(MaterialplanText.sperreVorFreigabe(s.titel(), s.freigabe(), s.freigabeZeit()));
        }
        boolean amTag = tag.equals(s.faellig());
        boolean zuSpaet = tag.isAfter(s.faellig()) || amTag
                && (s.mitFaelligZeit() ? beginn != null && beginn.toSecondOfDay() / 60 + dauerMinuten > s.faelligZeit().toSecondOfDay() / 60 : s.blatt());
        if (zuSpaet) {
            return Optional.of(s.blatt() ? MaterialplanText.sperreNachAbgabe(s.titel(), s.faellig(), s.faelligZeit()) : MaterialplanText.sperreNachFrist(s.titel(), s.faellig(), s.faelligZeit()));
        }
        if (s.pruefung() != null && !tag.isBefore(s.pruefung())) {
            return Optional.of(MaterialplanText.sperreNachPruefung(s.titel()));
        }
        return Optional.empty();
    }
}
