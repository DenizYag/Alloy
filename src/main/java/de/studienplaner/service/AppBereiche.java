package de.studienplaner.service;

import de.studienplaner.service.AppBereich.Kachel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static de.studienplaner.service.Navigationsziel.*;

/**
 * Das Bereich-Register (rein, ohne Spring und JavaFX): die EINE Stelle, die weiß, welche Bereiche es gibt, welche Seiten, Kacheln
 * und Tipps zu welchem gehören und was sichtbar ist. Leiste, Kacheln, Tipps, Links und die Schalter in den Einstellungen fragen nur
 * hier. Ein neuer Bereich braucht nur einen Eintrag in {@link #STANDARD} und seine Seiten.
 * <p>
 * Zustand: welche Bereiche im geöffneten Profil aus sind (wie {@link Leistungseinheit}; das Fenster setzt ihn beim Öffnen eines
 * Profils). Seiten ohne Bereich (Menü, Einstellungen, Profil) sind immer sichtbar. Ein Bereich ist WIRKSAM an, wenn er an ist und
 * alle Bereiche, die er braucht, wirksam an sind; der gespeicherte Wert bleibt dabei unverändert.
 */
public final class AppBereiche {

    /** Präfix des Schlüssels in der Tabelle {@code einstellung} (eine Zeile pro ausgeschaltetem oder wieder eingeschaltetem Bereich). */
    public static final String SCHLUESSEL_PRAEFIX = "BEREICH_";

    public static final AppBereich STUDIUM = new AppBereich("STUDIUM", Sprache.t("Studium", "Studies"), MenueSymbol.MODULE, BereichText.STUDIUM, true,
            NavigationsGruppe.STUDIUM, List.of(STUDIUM_UEBERSICHT, MODULBEREICHE, MODULE, KLAUSUREN, PLANER, PROGNOSE, SEMESTERPLANER),
            List.of(new Kachel(MODULBEREICHE, Sprache.t("Modulbereiche", "Module areas"),
                            Sprache.t("Bereiche und Pflicht-{LP}", "Areas and required {LP}"), MenueSymbol.BEREICHE),
                    new Kachel(MODULE, Sprache.t("Module", "Modules"),
                            Sprache.t("Alle Module und ihre Versuche", "All modules and their attempts"), MenueSymbol.MODULE),
                    new Kachel(KLAUSUREN, Sprache.t("Klausurübersicht", "Exam overview"),
                            Sprache.t("Termine, Ergebnisse, Statistik", "Dates, results, statistics"), MenueSymbol.KLAUSUR),
                    new Kachel(PLANER, Sprache.t("Klausur-Planer", "Exam planner"),
                            Sprache.t("Prüfungen je Semester einplanen", "Plan exams per semester"), MenueSymbol.PLANER),
                    new Kachel(PROGNOSE, Sprache.t("Prognose", "Forecast"),
                            Sprache.t("Fortschritt und Ausblick", "Progress and outlook"), MenueSymbol.PROGNOSE),
                    new Kachel(SEMESTERPLANER, Sprache.t("Semester-Planer", "Semester planner"),
                            Sprache.t("Stundenplan und Gruppen wählen", "Timetable and choosing groups"), MenueSymbol.SEMESTERPLANER)),
            Set.of(KLAUSUR_IMPORT), Set.of(), Set.of());

    /** Fest: immer an, ohne Schalter. */
    public static final AppBereich KALENDER_FEST = new AppBereich("KALENDER", Sprache.t("Kalender", "Calendar"), MenueSymbol.KALENDER, BereichText.KALENDER, false,
            NavigationsGruppe.PLANUNG, List.of(PLANUNG_UEBERSICHT, KALENDER),
            List.of(new Kachel(KALENDER, Sprache.t("Kalender", "Calendar"),
                    Sprache.t("Termine, Aufgaben, Fristen", "Events, tasks, deadlines"), MenueSymbol.KALENDER)),
            Set.of(ICS_IMPORT, JAHRESRUECKBLICK), Set.of(), Set.of());

    /**
     * Runde 10: nicht mehr im Register, aufgegangen in {@link #PLANUNG}. Der gespeicherte Schlüssel BEREICH_LERNEN zählt noch beim Lesen
     * ({@link #FRUEHER}); Tests nutzen den Bereich als Beispiel für einen Bereich, der einen anderen braucht.
     */
    public static final AppBereich LERNEN = new AppBereich("LERNEN", Sprache.t("Lernen", "Learning"), MenueSymbol.LERNEN, BereichText.LERNEN, true,
            NavigationsGruppe.PLANUNG, List.of(LERNPLANER),
            // bleibt deutsch: der alte Bereich Lernen steht nicht im Register (nie sichtbar); UiRegelnTest prüft diesen Quelltext
            List.of(new Kachel(LERNPLANER, "Lern-Planer", "Lernzeit planen", MenueSymbol.LERNEN)),
            Set.of(), Set.of("MODUL_MATERIAL", "MODUL_AUSFALL", "KALENDER_ABHAKEN", "ALLE_ABHAKEN"), Set.of("STUDIUM"));

    public static final AppBereich ARBEIT = new AppBereich("ARBEIT", Sprache.t("Arbeit", "Work"), MenueSymbol.JOB, BereichText.ARBEIT, true,
            NavigationsGruppe.ARBEIT, List.of(ARBEIT_UEBERSICHT, ARBEIT_EINSAETZE, ARBEIT_JOBPROFILE, ARBEIT_STUNDENKONTO),
            List.of(new Kachel(ARBEIT_UEBERSICHT, Sprache.t("Arbeit", "Work"),
                    Sprache.t("Arbeitszeiten und Honorar", "Working hours and pay"), MenueSymbol.JOB)),
            Set.of(), Set.of(), Set.of());

    /**
     * Runde 10: Planung ist EIN Schalter für Lern-Planer, To-dos, Notizen und Lern-Timer (früher Lernen und Produktivität). Der Lern-Planer
     * braucht ein Studium; ohne zeigt er die Leerseite „Studium noch nicht angelegt“.
     */
    public static final AppBereich PLANUNG = new AppBereich("PLANUNG", Sprache.t("Planung", "Planning"), MenueSymbol.LERNEN, BereichText.PLANUNG, true,
            NavigationsGruppe.PLANUNG, List.of(LERNPLANER, NOTIZEN, LERN_TIMER),
            List.of(new Kachel(LERNPLANER, Sprache.t("Lern-Planer", "Study planner"), Sprache.t("Lernzeit planen", "Plan study time"), MenueSymbol.LERNEN),
                    new Kachel(NOTIZEN, Sprache.t("Notizen", "Notes"), Sprache.t("To-dos und Notizen", "To-dos and notes"), MenueSymbol.NOTIZEN),
                    new Kachel(LERN_TIMER, Sprache.t("Lern-Timer", "Study timer"), Sprache.t("Lernzeit messen", "Track study time"), MenueSymbol.TIMER)), // Runde 13 (P4): 12 Kacheln = 3, 3, 3, 3
            Set.of(), Set.of("MODUL_MATERIAL", "MODUL_AUSFALL", "KALENDER_ABHAKEN", "ALLE_ABHAKEN"), Set.of());

    /** Runde 10: ein neuer Schlüssel ohne eigene Zeile gilt als aus, wenn ALLE früheren Schlüssel gespeichert aus waren (keine Datenänderung). */
    public static final Map<String, List<String>> FRUEHER = Map.of("PLANUNG", List.of("LERNEN", "PRODUKTIVITAET"));

    /** Block H: Gewicht, Schlaf, Fitness, Kalorien und BMI, Finanzen. Gesundheits- und Finanzdaten bleiben lokal. */
    // Schlüssel LEBEN bleibt (gespeicherte Einstellungen). Die Themen sind Reiter der Seite Lifestyle und stehen auch in der Liste der Leiste
    // (Hover klappt sie auf wie bei den anderen Gruppen); jedes öffnet die Seite beim passenden Reiter.
    public static final AppBereich LEBEN = new AppBereich("LEBEN", "Lifestyle", MenueSymbol.LEBEN, BereichText.LEBEN, true, NavigationsGruppe.LEBEN,
            List.of(LIFESTYLE, FITNESS, GEWICHT, ERNAEHRUNG, SCHLAF, FINANZEN), // Runde 10: alles oder nichts, ein Schalter
            List.of(new Kachel(LIFESTYLE, "Lifestyle", Sprache.t("Sport, Gewicht, Schlaf, Finanzen", "Sport, weight, sleep, finances"), MenueSymbol.LEBEN)),
            Set.of(KOERPER), Set.of(), Set.of());

    /** Runde 15: Bewerbungen (mit Statistik und Fristen im Kopf); eigener Schalter, Seiten in der Gruppe Arbeit, eine Kachel. */
    public static final AppBereich KARRIERE = new AppBereich("KARRIERE", Sprache.t("Karriere", "Career"), MenueSymbol.JOB, KarriereText.BEREICH, true,
            NavigationsGruppe.ARBEIT, List.of(BEWERBUNGEN),
            List.of(new Kachel(BEWERBUNGEN, Sprache.t("Karriere", "Career"),
                    Sprache.t("Bewerbungen und Fristen", "Applications and deadlines"), MenueSymbol.JOB)),
            Set.of(), Set.of(), Set.of());

    /** Runde 15: Gewohnheiten, Ziele und Tagesreflexion; eigener Schalter, die Seite steht in der Gruppe Planung (keine neuen Knöpfe in der Leiste). */
    public static final AppBereich ZIELE_BEREICH = new AppBereich("ZIELE", Sprache.t("Ziele", "Goals"), MenueSymbol.ZIELE, ZieleText.BEREICH, true,
            NavigationsGruppe.PLANUNG, List.of(ZIELE),
            List.of(new Kachel(ZIELE, Sprache.t("Ziele", "Goals"), ZieleText.KACHEL_ZEILE, MenueSymbol.ZIELE)),
            Set.of(), Set.of(), Set.of());

    /**
     * Die Reihenfolge der Kacheln im Menü (drei Spalten, Zeile für Zeile; Wunsch des Nutzers). Fehlt eine (Bereich aus), rücken die anderen
     * nach; Kacheln, die hier nicht stehen, kommen ans Ende.
     */
    static final List<Navigationsziel> KACHEL_REIHENFOLGE = List.of(NOTIZEN, LIFESTYLE, KALENDER, MODULBEREICHE, MODULE, KLAUSUREN, PLANER,
            LERNPLANER, SEMESTERPLANER, PROGNOSE, ARBEIT_UEBERSICHT, LERN_TIMER); // Runde 15c: die Kachel Arbeit führt zur Übersicht

    /** Das Register der App, in der Reihenfolge von Leiste, Kacheln und Schaltern. */
    public static final List<AppBereich> STANDARD = List.of(STUDIUM, KALENDER_FEST, PLANUNG, ARBEIT, LEBEN, KARRIERE, ZIELE_BEREICH); // Runde 15

    private static List<AppBereich> register = STANDARD;
    private static Set<String> aus = Set.of();

    private AppBereiche() {
    }

    // ---------- Register und Zustand

    /** Alle Bereiche des Registers (auch die festen), in ihrer Reihenfolge. */
    public static List<AppBereich> alle() {
        return register;
    }

    /** Die Bereiche mit Schalter (ohne Unterbereiche; die stehen unter ihrem Bereich, {@link #unterbereiche}). */
    public static List<AppBereich> abschaltbare() {
        return register.stream().filter(AppBereich::abschaltbar).filter(b -> oberbereich(b).isEmpty()).toList();
    }

    /** Runde 9: alle Schalter, Haupt- und Unterbereiche (zum Lesen und Speichern des Zustands). */
    public static List<AppBereich> alleSchalter() {
        return register.stream().filter(AppBereich::abschaltbar).toList();
    }

    /** Runde 9: die Unterbereiche eines Bereichs (gleiche Gruppe, brauchen ihn), z. B. Sport, Gewicht, Schlaf, Finanzen unter Lifestyle. */
    public static List<AppBereich> unterbereiche(AppBereich bereich) {
        return register.stream().filter(b -> b != bereich && b.gruppe() == bereich.gruppe() && b.braucht().contains(bereich.schluessel())).toList();
    }

    /** Runde 9: der Bereich, unter dem ein Unterbereich steht; leer bei Hauptbereichen. */
    public static Optional<AppBereich> oberbereich(AppBereich bereich) {
        return register.stream().filter(b -> b != bereich && b.gruppe() == bereich.gruppe() && bereich.braucht().contains(b.schluessel())).findFirst();
    }

    /**
     * Runde 10: ist ein Bereich gespeichert aus? Eigene Zeile gewinnt; ohne eigene Zeile aus, wenn alle früheren Schlüssel ({@link #FRUEHER})
     * eine Zeile „0“ haben; sonst an. @param gespeichert Schlüssel ohne Präfix → gespeicherter Wert
     */
    public static boolean gespeichertAus(String schluessel, java.util.function.Function<String, Optional<String>> gespeichert) {
        Optional<String> eigen = gespeichert.apply(schluessel);
        if (eigen.isPresent()) {
            return "0".equals(eigen.get());
        }
        List<String> alt = FRUEHER.getOrDefault(schluessel, List.of());
        return !alt.isEmpty() && alt.stream().allMatch(k -> gespeichert.apply(k).map("0"::equals).orElse(false));
    }

    /** Die Namen der festen Bereiche (immer an). */
    public static List<String> festeNamen() {
        return register.stream().filter(b -> !b.abschaltbar()).map(AppBereich::name).toList();
    }

    public static Optional<AppBereich> nachSchluessel(String schluessel) {
        return register.stream().filter(b -> b.schluessel().equals(schluessel)).findFirst();
    }

    /** Für Tests: ein eigenes Register; {@code close()} stellt das Standard-Register her und schaltet alles an. */
    public static AutoCloseable fuerTest(List<AppBereich> testRegister) {
        register = List.copyOf(testRegister);
        aus = Set.of();
        return () -> {
            register = STANDARD;
            aus = Set.of();
        };
    }

    /** Welche Bereiche im geöffneten Profil aus sind (gespeicherte Werte); leer = alle an (auch ohne Profil). */
    public static void ausSetzen(Set<String> schluessel) {
        aus = Set.copyOf(schluessel);
    }

    public static Set<String> aus() {
        return aus;
    }

    // ---------- Regeln (mit dem Zustand des geöffneten Profils)

    public static boolean an(AppBereich bereich) {
        return wirksamAn(bereich, aus);
    }

    public static boolean sichtbar(Navigationsziel ziel) {
        return sichtbar(ziel, aus);
    }

    public static List<NavigationsGruppe> gruppen() {
        return gruppen(aus);
    }

    public static List<Navigationsziel> eintraege(NavigationsGruppe gruppe) {
        return eintraege(gruppe, aus);
    }

    public static List<Kachel> kacheln() {
        return kacheln(aus);
    }

    public static boolean tippSichtbar(TippText.Tipp tipp) {
        return tippSichtbar(tipp, aus);
    }

    // ---------- Regeln (rein, mit den ausgeschalteten Schlüsseln als Parameter)

    /** An und alles, was er braucht, ebenfalls wirksam an; feste Bereiche sind immer an. */
    public static boolean wirksamAn(AppBereich bereich, Set<String> aus) {
        return wirksamAn(bereich, aus, new HashSet<>());
    }

    private static boolean wirksamAn(AppBereich bereich, Set<String> aus, Set<String> unterwegs) {
        if (!bereich.abschaltbar()) {
            return true;
        }
        if (aus.contains(bereich.schluessel()) || !unterwegs.add(bereich.schluessel())) {
            return false; // aus, oder ein Kreis in "braucht"
        }
        for (String noetig : bereich.braucht()) {
            Optional<AppBereich> anderer = nachSchluessel(noetig);
            if (anderer.isPresent() && !wirksamAn(anderer.get(), aus, unterwegs)) {
                return false;
            }
        }
        return true;
    }

    /** Der erste Bereich des Registers, zu dem die Seite gehört; leer bei Menü, Einstellungen und Profil. */
    public static Optional<AppBereich> besitzer(Navigationsziel ziel) {
        return register.stream().filter(b -> b.enthaelt(ziel)).findFirst();
    }

    /** Sichtbar ist eine Seite ohne Bereich oder eine Seite eines wirksam eingeschalteten Bereichs. */
    public static boolean sichtbar(Navigationsziel ziel, Set<String> aus) {
        return ziel == null || besitzer(ziel).map(b -> wirksamAn(b, aus)).orElse(true) && seiteFrei(ziel, aus);
    }

    /** Runde 10: Seiten, die zusätzlich einen anderen Bereich brauchen (der Lern-Planer plant die Module des Studiums). */
    static final Map<Navigationsziel, String> SEITE_BRAUCHT = Map.of(LERNPLANER, "STUDIUM");

    private static boolean seiteFrei(Navigationsziel ziel, Set<String> aus) {
        String braucht = SEITE_BRAUCHT.get(ziel);
        return braucht == null || nachSchluessel(braucht).map(b -> wirksamAn(b, aus)).orElse(true);
    }

    /**
     * Runde 13 (P4): Seiten, die in der Leiste in einer anderen Gruppe stehen als ihr Bereich. Ein/Aus bleibt beim Bereich: Klausur- und
     * Semester-Planer gehören zu Studium, stehen aber unter „Planung“.
     */
    static final Map<Navigationsziel, NavigationsGruppe> GRUPPE_ABWEICHEND = Map.of(PLANER, NavigationsGruppe.PLANUNG,
            SEMESTERPLANER, NavigationsGruppe.PLANUNG);

    /** Runde 13 (P4): Reihenfolge in einer Gruppe mit Seiten mehrerer Bereiche; Seiten, die hier nicht stehen, behalten ihre Reihenfolge am Ende. */
    static final List<Navigationsziel> LISTEN_REIHENFOLGE = List.of(STUDIUM_UEBERSICHT, PLANUNG_UEBERSICHT, ARBEIT_UEBERSICHT, KALENDER, SEMESTERPLANER, PLANER, LERNPLANER, NOTIZEN, LERN_TIMER, ZIELE);

    private static NavigationsGruppe gruppe(AppBereich bereich, Navigationsziel ziel) {
        return GRUPPE_ABWEICHEND.getOrDefault(ziel, bereich.gruppe());
    }

    /** Die Gruppe, in deren Liste die Seite steht (auch wenn ihr Bereich aus ist); null, wenn sie in keiner Liste steht. */
    public static NavigationsGruppe gruppeVon(Navigationsziel ziel) {
        return register.stream().filter(b -> b.liste().contains(ziel)).map(b -> gruppe(b, ziel)).findFirst().orElse(null);
    }

    /** Die Gruppen der Leiste: die Gruppen der Seiten aller wirksam eingeschalteten Bereiche, in der Reihenfolge des Registers. */
    public static List<NavigationsGruppe> gruppen(Set<String> aus) {
        Set<NavigationsGruppe> gruppen = new LinkedHashSet<>();
        register.stream().filter(b -> wirksamAn(b, aus)).forEach(b -> b.liste().forEach(z -> gruppen.add(gruppe(b, z))));
        return List.copyOf(gruppen);
    }

    /** Die Einträge einer Gruppe: die Seiten aller wirksam eingeschalteten Bereiche in dieser Gruppe, geordnet nach {@link #LISTEN_REIHENFOLGE}. */
    public static List<Navigationsziel> eintraege(NavigationsGruppe gruppe, Set<String> aus) {
        List<Navigationsziel> eintraege = new ArrayList<>();
        register.stream().filter(b -> wirksamAn(b, aus))
                .forEach(b -> b.liste().stream().filter(z -> gruppe(b, z).equals(gruppe)).forEach(eintraege::add));
        eintraege.removeIf(z -> !seiteFrei(z, aus));
        eintraege.sort(java.util.Comparator.comparingInt(z -> LISTEN_REIHENFOLGE.contains(z) ? LISTEN_REIHENFOLGE.indexOf(z) : LISTEN_REIHENFOLGE.size()));
        if (eintraege.stream().filter(z -> !z.istUebersicht()).count() <= 1) { // eine Übersicht über nur eine Seite ist überflüssig
            eintraege.removeIf(Navigationsziel::istUebersicht);
        }
        return eintraege;
    }

    /** Die Kacheln des Menüs: die der wirksam eingeschalteten Bereiche, in der Reihenfolge des Registers. */
    public static List<Kachel> kacheln(Set<String> aus) {
        return register.stream().filter(b -> wirksamAn(b, aus)).flatMap(b -> b.kacheln().stream()).filter(k -> seiteFrei(k.ziel(), aus))
                .sorted(java.util.Comparator.comparingInt(k -> KACHEL_REIHENFOLGE.contains(k.ziel()) ? KACHEL_REIHENFOLGE.indexOf(k.ziel())
                        : KACHEL_REIHENFOLGE.size())).toList();
    }

    /** Ein Tipp ist sichtbar, wenn seine Seite und alle seine Link-Ziele sichtbar sind und kein ausgeschalteter Bereich ihn führt. */
    public static boolean tippSichtbar(TippText.Tipp tipp, Set<String> aus) {
        if (!sichtbar(tipp.seite(), aus)) {
            return false;
        }
        if (tipp.teile().stream().anyMatch(t -> t.ziel() != null && !sichtbar(t.ziel(), aus))) {
            return false;
        }
        return register.stream().noneMatch(b -> b.tipps().contains(tipp.id()) && !wirksamAn(b, aus));
    }

    /**
     * Warum der Schalter des Bereichs gesperrt ist; leer = er darf umgeschaltet werden. Gesperrt ist er, wenn ein Bereich fehlt, den er
     * braucht (dann steht er wirksam auf aus), oder wenn er an ist und danach kein Bereich mehr an wäre.
     */
    public static Optional<String> sperrgrund(AppBereich bereich, Set<String> aus) {
        if (!bereich.abschaltbar()) {
            return Optional.empty();
        }
        Optional<String> fehlt = fehlt(bereich, aus);
        if (fehlt.isPresent()) {
            return fehlt;
        }
        if (wirksamAn(bereich, aus)) {
            Set<String> danach = new HashSet<>(aus);
            danach.add(bereich.schluessel());
            if (abschaltbare().stream().noneMatch(b -> wirksamAn(b, danach))) {
                return Optional.of(BereichText.LETZTER);
            }
        }
        return Optional.empty();
    }

    /** Fehlt ein Bereich, den dieser braucht? Dann der Grund für die Sperre. */
    private static Optional<String> fehlt(AppBereich bereich, Set<String> aus) {
        List<String> fehlt = bereich.braucht().stream().map(AppBereiche::nachSchluessel).flatMap(Optional::stream)
                .filter(b -> !wirksamAn(b, aus)).map(AppBereich::name).toList();
        return fehlt.isEmpty() ? Optional.empty() : Optional.of(BereichText.braucht(bereich.name(), fehlt));
    }

    /**
     * Die neuen ausgeschalteten Schlüssel nach dem Umschalten.
     *
     * @throws IllegalArgumentException wenn der Bereich unbekannt, fest oder gesperrt ist (Text = Grund)
     */
    public static Set<String> umschalten(String schluessel, boolean an, Set<String> aus) {
        AppBereich bereich = nachSchluessel(schluessel).filter(AppBereich::abschaltbar)
                .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Diesen Bereich gibt es nicht.", "This area does not exist.")));
        // Einschalten scheitert nur an einem fehlenden Bereich; Ausschalten auch daran, dass sonst keiner mehr an wäre.
        Optional<String> grund = an ? fehlt(bereich, aus) : sperrgrund(bereich, aus);
        if (grund.isPresent()) {
            throw new IllegalArgumentException(grund.get());
        }
        Set<String> neu = new HashSet<>(aus);
        if (an) {
            neu.remove(schluessel);
        } else {
            neu.add(schluessel);
        }
        return neu;
    }
}
