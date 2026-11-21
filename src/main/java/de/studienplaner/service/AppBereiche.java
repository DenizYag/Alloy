package de.studienplaner.service;

import de.studienplaner.service.AppBereich.Kachel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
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

    public static final AppBereich STUDIUM = new AppBereich("STUDIUM", "Studium", MenueSymbol.MODULE, BereichText.STUDIUM, true,
            NavigationsGruppe.STUDIUM, List.of(STUDIENGANG, MODULBEREICHE, MODULE, KLAUSUREN, PLANER, PROGNOSE, SEMESTERPLANER),
            List.of(new Kachel(MODULBEREICHE, "Modulbereiche", "Bereiche und Pflicht-{LP}", MenueSymbol.BEREICHE),
                    new Kachel(MODULE, "Module", "Alle Module und ihre Versuche", MenueSymbol.MODULE),
                    new Kachel(KLAUSUREN, "Klausurübersicht", "Termine, Ergebnisse, Statistik", MenueSymbol.KLAUSUR),
                    new Kachel(PLANER, "Klausur-Planer", "Semester planen", MenueSymbol.PLANER),
                    new Kachel(PROGNOSE, "Prognose", "Fortschritt und Ausblick", MenueSymbol.PROGNOSE),
                    new Kachel(SEMESTERPLANER, "Semester-Planer", "Semester im Voraus planen", MenueSymbol.SEMESTERPLANER)),
            Set.of(KLAUSUR_IMPORT), Set.of(), Set.of());

    /** Fest: immer an, ohne Schalter. */
    public static final AppBereich KALENDER_FEST = new AppBereich("KALENDER", "Kalender", MenueSymbol.KALENDER, BereichText.KALENDER, false,
            NavigationsGruppe.PLANUNG, List.of(KALENDER),
            List.of(new Kachel(KALENDER, "Kalender", "Termine, Aufgaben, Fristen", MenueSymbol.KALENDER)),
            Set.of(ICS_IMPORT), Set.of(), Set.of());

    public static final AppBereich LERNEN = new AppBereich("LERNEN", "Lernen", MenueSymbol.LERNEN, BereichText.LERNEN, true,
            NavigationsGruppe.PLANUNG, List.of(LERNPLANER),
            List.of(new Kachel(LERNPLANER, "Lern-Planer", "Lernzeit planen", MenueSymbol.LERNEN)),
            Set.of(), Set.of("MODUL_MATERIAL", "MODUL_AUSFALL", "KALENDER_ABHAKEN", "ALLE_ABHAKEN"), Set.of("STUDIUM"));

    public static final AppBereich ARBEIT = new AppBereich("ARBEIT", "Arbeit", MenueSymbol.JOB, BereichText.ARBEIT, true,
            NavigationsGruppe.ARBEIT, List.of(ARBEIT_EINSAETZE, ARBEIT_JOBPROFILE, ARBEIT_STUNDENKONTO),
            List.of(new Kachel(ARBEIT_EINSAETZE, "Arbeit", "Arbeitszeiten und Honorar", MenueSymbol.JOB)),
            Set.of(), Set.of(), Set.of());

    /** Block G: To-dos, Notizen, Lern-Timer (das Widget zeigt seine Inhalte nur, wenn er an ist). */
    public static final AppBereich PRODUKTIVITAET = new AppBereich("PRODUKTIVITAET", "Produktivität", MenueSymbol.NOTIZEN, BereichText.PRODUKTIVITAET,
            true, NavigationsGruppe.PRODUKTIVITAET, List.of(NOTIZEN, LERN_TIMER),
            List.of(new Kachel(NOTIZEN, "Notizen", "To-dos und Notizen", MenueSymbol.NOTIZEN)),
            Set.of(), Set.of(), Set.of());

    /** Block H: Gewicht, Schlaf, Fitness, Kalorien und BMI, Finanzen. Gesundheits- und Finanzdaten bleiben lokal. */
    // Schlüssel LEBEN bleibt (gespeicherte Einstellungen). Die Themen sind Reiter der Seite Lifestyle und stehen auch in der Liste der Leiste
    // (Hover klappt sie auf wie bei den anderen Gruppen); jedes öffnet die Seite beim passenden Reiter.
    public static final AppBereich LEBEN = new AppBereich("LEBEN", "Lifestyle", MenueSymbol.LEBEN, BereichText.LEBEN, true, NavigationsGruppe.LEBEN,
            List.of(LIFESTYLE),
            List.of(new Kachel(LIFESTYLE, "Lifestyle", "Sport, Gewicht, Schlaf, Finanzen", MenueSymbol.LEBEN)),
            Set.of(KOERPER), Set.of(), Set.of());

    // Runde 9: die Teile von Lifestyle einzeln abschaltbar (Unterbereiche: gleiche Gruppe, brauchen LEBEN). Neue Schlüssel, keine Datenänderung.
    public static final AppBereich SPORT = new AppBereich("SPORT", "Sport", MenueSymbol.LEBEN, BereichText.SPORT, true, NavigationsGruppe.LEBEN,
            List.of(FITNESS), List.of(), Set.of(), Set.of(), Set.of("LEBEN"));
    public static final AppBereich GEWICHT_BEREICH = new AppBereich("GEWICHT", "Gewicht", MenueSymbol.LEBEN, BereichText.GEWICHT, true,
            NavigationsGruppe.LEBEN, List.of(GEWICHT, ERNAEHRUNG), List.of(), Set.of(), Set.of(), Set.of("LEBEN"));
    public static final AppBereich SCHLAF_BEREICH = new AppBereich("SCHLAF", "Schlaf", MenueSymbol.LEBEN, BereichText.SCHLAF, true,
            NavigationsGruppe.LEBEN, List.of(SCHLAF), List.of(), Set.of(), Set.of(), Set.of("LEBEN"));
    public static final AppBereich FINANZEN_BEREICH = new AppBereich("FINANZEN", "Finanzen", MenueSymbol.LEBEN, BereichText.FINANZEN, true,
            NavigationsGruppe.LEBEN, List.of(FINANZEN), List.of(), Set.of(), Set.of(), Set.of("LEBEN"));

    /**
     * Die Reihenfolge der Kacheln im Menü (drei Spalten, Zeile für Zeile; Wunsch des Nutzers). Fehlt eine (Bereich aus), rücken die anderen
     * nach; Kacheln, die hier nicht stehen, kommen ans Ende.
     */
    static final List<Navigationsziel> KACHEL_REIHENFOLGE = List.of(NOTIZEN, LIFESTYLE, KALENDER, MODULBEREICHE, MODULE, KLAUSUREN, PLANER,
            LERNPLANER, SEMESTERPLANER, PROGNOSE, ARBEIT_EINSAETZE);

    /** Das Register der App, in der Reihenfolge von Leiste, Kacheln und Schaltern. */
    public static final List<AppBereich> STANDARD = List.of(STUDIUM, KALENDER_FEST, LERNEN, ARBEIT, PRODUKTIVITAET, LEBEN, SPORT, GEWICHT_BEREICH,
            SCHLAF_BEREICH, FINANZEN_BEREICH);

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
        return ziel == null || besitzer(ziel).map(b -> wirksamAn(b, aus)).orElse(true);
    }

    /** Die Gruppe, in deren Liste die Seite steht (auch wenn ihr Bereich aus ist); null, wenn sie in keiner Liste steht. */
    public static NavigationsGruppe gruppeVon(Navigationsziel ziel) {
        return register.stream().filter(b -> b.liste().contains(ziel)).map(AppBereich::gruppe).findFirst().orElse(null);
    }

    /** Die Gruppen der Leiste: die Menügruppen der wirksam eingeschalteten Bereiche mit Seiten, in der Reihenfolge des Registers. */
    public static List<NavigationsGruppe> gruppen(Set<String> aus) {
        Set<NavigationsGruppe> gruppen = new LinkedHashSet<>();
        register.stream().filter(b -> wirksamAn(b, aus) && !b.liste().isEmpty()).forEach(b -> gruppen.add(b.gruppe()));
        return List.copyOf(gruppen);
    }

    /** Die Einträge einer Gruppe: die Listen aller wirksam eingeschalteten Bereiche dieser Gruppe, nacheinander. */
    public static List<Navigationsziel> eintraege(NavigationsGruppe gruppe, Set<String> aus) {
        List<Navigationsziel> eintraege = new ArrayList<>();
        register.stream().filter(b -> b.gruppe().equals(gruppe) && wirksamAn(b, aus)).forEach(b -> eintraege.addAll(b.liste()));
        return eintraege;
    }

    /** Die Kacheln des Menüs: die der wirksam eingeschalteten Bereiche, in der Reihenfolge des Registers. */
    public static List<Kachel> kacheln(Set<String> aus) {
        return register.stream().filter(b -> wirksamAn(b, aus)).flatMap(b -> b.kacheln().stream())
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
                .orElseThrow(() -> new IllegalArgumentException("Diesen Bereich gibt es nicht."));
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
