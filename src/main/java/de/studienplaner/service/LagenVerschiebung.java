package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Plant, was beim Ändern der Lage des 1. Fachsemesters mit den Versuchen passiert (reine Rechnung, ändert nichts). Ein Modul mit fester
 * Lage (nur WiSe oder nur SoSe) darf nur in Semestern der passenden Lage einen Versuch haben. Passt ein Versuch nicht mehr:
 * <ul>
 *   <li><b>Geplant</b>: rückt ins nächste Semester mit passender Lage und behält seinen Termin. Sein Datum bleibt, wenn es in der
 *       Prüfungsphase des neuen Semesters liegt (Uhrzeit und Ort bleiben), sonst fällt es mit der Uhrzeit weg. Ist dieser Platz belegt, rückt der
 *       Versuch dort mit nach vorn (Kette): Die Versuche eines Moduls behalten ihre Reihenfolge (Semester, Termin), je Semester gibt es
 *       zwei Termine. Alle Versuche der Kette müssen geplant sein; liegt ein Versuch mit Ergebnis im Weg oder läge das Ziel über
 *       {@link Studienverlauf#MAX_SEMESTER}, gibt es einen Fehler statt eines Plans.</li>
 *   <li><b>Bestanden</b>: rückt ins nächste passende Semester, wenn dafür nichts anderes rücken muss und das Ziel nicht über
 *       {@link Studienverlauf#MAX_SEMESTER} liegt. Sonst verliert er sein Semester ({@link Art#ANERKANNT}); er bleibt bestanden.</li>
 *   <li><b>Nicht bestanden</b>: rückt nie. Er verliert sein Semester ({@link Art#FEHLT}); er bleibt nicht bestanden und zählt weiter
 *       als Versuch.</li>
 * </ul>
 * Anwenden: {@link StudiengangService#profilAendernMitVerschieben}.
 */
public final class LagenVerschiebung {

    private LagenVerschiebung() {
    }

    /** Was mit dem Versuch passiert. */
    public enum Art {
        RUECKT, ANERKANNT, FEHLT
    }

    /**
     * Ein Versuch, der sich ändert; die Namen zeigt der Dialog.
     *
     * @param anzeige        das Kürzel des Moduls, sonst sein Name
     * @param nach           neues Semester; null bei {@link Art#ANERKANNT} und {@link Art#FEHLT}
     * @param termin         neuer Termin bei {@link Art#RUECKT}
     * @param datumFaelltWeg der geplante Versuch rückt in ein anderes Semester, hat Datum oder Uhrzeit, und das Datum liegt nicht in der
     *                       Prüfungsphase des neuen Semesters: Datum und Uhrzeit werden gelöscht
     */
    public record Eintrag(Long versuchId, String modul, String anzeige, Art art, int von, int terminAlt, Integer nach, int termin,
                          String vonName, String nachName, boolean datumFaelltWeg) {
        /** Die Texte der Dialog-Tabelle (Spalten Aktion, Termin, Nachher, Datum). */
        public String aktionText() {
            return switch (art) {
                case RUECKT -> LagenText.AKTION_RUECKT;
                case ANERKANNT -> LagenText.AKTION_ANERKANNT;
                case FEHLT -> LagenText.AKTION_FEHLT;
            };
        }

        public String terminText() {
            return LagenText.termin(terminAlt, art == Art.RUECKT ? termin : terminAlt);
        }

        public String nachherText() {
            return nachName == null ? LagenText.KEIN_SEMESTER : nachName;
        }

        public String datumText() {
            return datumFaelltWeg ? LagenText.DATUM_ENTFAELLT : LagenText.DATUM_BLEIBT;
        }
    }

    /**
     * Entweder eine Liste von Änderungen (kann leer sein) oder ein Fehler: {@code fehler} ist die eine kurze Zeile unter dem Formular,
     * {@code detail} der längere Text mit den Modulnamen (Tooltip).
     */
    public record Plan(List<Eintrag> eintraege, String fehler, String detail) {
        public static final Plan LEER = new Plan(List.of(), null, null);

        public boolean leer() {
            return eintraege.isEmpty();
        }

        /** Die Einträge einer Art in der Reihenfolge der Liste. */
        public List<Eintrag> gruppe(Art art) {
            return eintraege.stream().filter(e -> e.art() == art).toList();
        }

        /** Die Zeilen der Dialog-Tabelle: nach Modul (Kürzel, sonst Name), dann Semester und Termin. */
        public List<Eintrag> sortiert() {
            return eintraege.stream().sorted(Comparator.comparing((Eintrag e) -> e.anzeige().toLowerCase(java.util.Locale.GERMAN))
                    .thenComparingInt(Eintrag::von).thenComparingInt(Eintrag::terminAlt)).toList();
        }
    }

    /**
     * @param module       die Module des Profils (Versuche müssen lesbar sein)
     * @param neueLage     Lage des 1. Fachsemesters nach dem Speichern
     * @param altAktuell   aktuelles Semester vor dem Speichern (für den alten Semesternamen)
     * @param neuAktuell   aktuelles Semester nach dem Speichern (für den neuen Semesternamen)
     */
    public static Plan planen(List<Modul> module, Semesterlage neueLage, int altAktuell, int neuAktuell, LocalDate heute) {
        List<Eintrag> eintraege = new ArrayList<>();
        List<String> fehler = new ArrayList<>();
        for (Modul modul : module) {
            Semesterlage lage = modul.getSemesterTyp();
            if (lage == null || lage.istUneingeschraenkt()) {
                continue; // passt in jedes Semester
            }
            List<Versuch> versuche = modul.getVersuche().stream().filter(v -> v.getSemester() != null)
                    .sorted(Comparator.comparingInt(Versuch::getSemester).thenComparingInt(Versuch::getTermin)).toList();
            if (versuche.stream().allMatch(v -> passt(v, lage, neueLage))) {
                continue;
            }
            String fehlerModul = planeModul(modul, lage, neueLage, versuche, altAktuell, neuAktuell, heute, eintraege);
            if (fehlerModul != null) {
                fehler.add(fehlerModul);
            }
        }
        if (!fehler.isEmpty()) {
            return new Plan(List.of(), LagenText.fehlerZeile(fehler.size()), LagenText.fehler(fehler));
        }
        return eintraege.isEmpty() ? Plan.LEER : new Plan(List.copyOf(eintraege), null, null);
    }

    /** Plant ein Modul; null = Einträge stehen in {@code aus}, sonst der Fehlertext (dann bleibt {@code aus} unberührt). */
    private static String planeModul(Modul modul, Semesterlage lage, Semesterlage neueLage, List<Versuch> versuche, int altAktuell,
                                     int neuAktuell, LocalDate heute, List<Eintrag> aus) {
        List<Versuch> reihe = new ArrayList<>(versuche);
        Map<Versuch, Art> ohneSemester = new LinkedHashMap<>();
        for (Versuch v : versuche) {
            if (v.getErgebnis() == Versuchsergebnis.NICHT_BESTANDEN && !passt(v, lage, neueLage)) {
                ohneSemester.put(v, Art.FEHLT);
                reihe.remove(v);
            }
        }
        Map<Versuch, int[]> plaetze;
        while (true) {
            plaetze = new LinkedHashMap<>();
            Scheitern scheitert = platzieren(reihe, lage, neueLage, plaetze);
            if (scheitert == null) {
                break;
            }
            if (scheitert.versuch().getErgebnis() == Versuchsergebnis.BESTANDEN) {
                ohneSemester.put(scheitert.versuch(), Art.ANERKANNT); // bleibt bestanden, verliert nur das Semester
                reihe.remove(scheitert.versuch());
            } else {
                int semester = scheitert.versuch().getSemester();
                return scheitert.zuSpaet() ? LagenText.zuSpaet(modul.getName(), semester, Studienverlauf.MAX_SEMESTER)
                        : LagenText.imWeg(modul.getName(), semester);
            }
        }
        String anzeige = modul.getKuerzel() == null || modul.getKuerzel().isBlank() ? modul.getName() : modul.getKuerzel();
        for (Versuch v : versuche) {
            int von = v.getSemester();
            String vonName = SemesterName.name(von, altAktuell, heute);
            Art art = ohneSemester.get(v);
            if (art != null) {
                aus.add(new Eintrag(v.getId(), modul.getName(), anzeige, art, von, v.getTermin(), null, 1, vonName, null, false));
                continue;
            }
            int[] platz = plaetze.get(v);
            if (platz[0] == von && platz[1] == v.getTermin()) {
                continue;
            }
            boolean datum = platz[0] != von && v.getErgebnis() == Versuchsergebnis.GEPLANT
                    && datumFaelltWeg(v, platz[0], neuAktuell, heute);
            aus.add(new Eintrag(v.getId(), modul.getName(), anzeige, Art.RUECKT, von, v.getTermin(), platz[0], platz[1], vonName,
                    SemesterName.name(platz[0], neuAktuell, heute), datum));
        }
        return null;
    }

    /**
     * Das Datum bleibt (mit Uhrzeit und Ort), wenn es in der Prüfungsphase des neuen Semesters liegt; sonst fällt es mit der Uhrzeit weg.
     * Ein Versuch ohne Datum und Uhrzeit hat nichts zu verlieren; eine Uhrzeit ohne Datum gibt es nicht und fällt weg.
     */
    private static boolean datumFaelltWeg(Versuch v, int nach, int neuAktuell, LocalDate heute) {
        if (v.getPruefungsdatum() == null) {
            return v.getPruefungsuhrzeit() != null;
        }
        return !SemesterDatum.pruefungsphase(nach, neuAktuell, heute).enthaelt(v.getPruefungsdatum());
    }

    /** Der Versuch, dessen Weg scheitert (er oder der Versuch, der die Kette auslöst), und ob das Ziel über der Obergrenze läge. */
    private record Scheitern(Versuch versuch, boolean zuSpaet) {
    }

    /**
     * Gibt jedem Versuch in der Reihenfolge einen Platz (Semester, Termin) und legt ihn in {@code plaetze} ab. Ein Versuch, der passt,
     * bleibt; einer, der nicht passt, will ins nächste passende Semester (gleicher Termin). Ist der Platz nicht nach dem Platz des
     * Vorgängers, rückt er auf den Platz danach (Termin 2, sonst nächstes passendes Semester). Geschoben werden darf nur ein
     * geplanter Versuch, und nie von einem bestandenen Versuch, der selbst rückt. Null = alles platziert.
     */
    private static Scheitern platzieren(List<Versuch> reihe, Semesterlage lage, Semesterlage neueLage, Map<Versuch, int[]> plaetze) {
        int[] letzter = null;
        Versuch wurzel = null; // der rückende Versuch, der die laufende Kette ausgelöst hat
        for (Versuch v : reihe) {
            boolean passt = passt(v, lage, neueLage);
            int[] wunsch = {passt ? v.getSemester() : naechstes(v.getSemester(), lage, neueLage), v.getTermin()};
            boolean geschoben = letzter != null && vergleich(wunsch, letzter) <= 0;
            int[] ziel = geschoben ? folge(letzter, lage, neueLage) : wunsch;
            boolean geplant = v.getErgebnis() == Versuchsergebnis.GEPLANT;
            boolean zuSpaet = ziel[0] > Studienverlauf.MAX_SEMESTER;
            boolean erlaubt = !zuSpaet && (!geschoben || geplant && (wurzel == null || wurzel.getErgebnis() != Versuchsergebnis.BESTANDEN));
            if (!erlaubt) {
                boolean kette = geschoben && (passt || geplant) && wurzel != null;
                return new Scheitern(kette ? wurzel : v, zuSpaet);
            }
            plaetze.put(v, ziel);
            wurzel = geschoben ? wurzel : passt ? null : v;
            letzter = ziel;
        }
        return null;
    }

    /**
     * Beim Laden eines Profils: Welche Module mit fester Lage (nur WiSe oder nur SoSe) haben einen Versuch in einem Semester, das nicht
     * zur Lage des 1. Fachsemesters passt? Nur ein Befund, es wird nichts geändert oder verschoben (Befund Profile laden).
     */
    public static List<Modul> unpassendeModule(List<Modul> module, Semesterlage ersteLage) {
        List<Modul> treffer = new java.util.ArrayList<>();
        for (Modul modul : module) {
            Semesterlage lage = modul.getSemesterTyp();
            if (lage == null || lage.istUneingeschraenkt()) {
                continue;
            }
            if (modul.getVersuche().stream().anyMatch(v -> v.getSemester() != null && !passt(v, lage, ersteLage))) {
                treffer.add(modul);
            }
        }
        return treffer;
    }

    /** Wie {@link #unpassendeModule}, nur die Anzahl. */
    public static int unpassende(List<Modul> module, Semesterlage ersteLage) {
        return unpassendeModule(module, ersteLage).size();
    }

    private static boolean passt(Versuch v, Semesterlage lage, Semesterlage neueLage) {
        return Studiengang.semesterlage(neueLage, v.getSemester()) == lage;
    }

    /** Das nächste Semester nach {@code semester} mit passender Lage; über der Obergrenze: {@code MAX_SEMESTER + 1}. */
    private static int naechstes(int semester, Semesterlage lage, Semesterlage neueLage) {
        int ziel = semester + 1;
        while (ziel <= Studienverlauf.MAX_SEMESTER && Studiengang.semesterlage(neueLage, ziel) != lage) {
            ziel++;
        }
        return ziel;
    }

    /** Der Platz direkt nach {@code platz}: Termin 2 im selben Semester, sonst Termin 1 im nächsten passenden Semester. */
    private static int[] folge(int[] platz, Semesterlage lage, Semesterlage neueLage) {
        return platz[1] == 1 ? new int[] {platz[0], 2} : new int[] {naechstes(platz[0], lage, neueLage), 1};
    }

    private static int vergleich(int[] a, int[] b) {
        return a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]);
    }
}
