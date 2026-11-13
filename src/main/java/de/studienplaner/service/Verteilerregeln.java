package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Belegt;
import de.studienplaner.service.LernplanAnalyse.Einheit;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Die Verteiler-Regeln für EINE Lerneinheit (reine Klasse, kein Spring, kein JavaFX): Lernzeitfenster, lernfreie Tage, Arbeitsabstand (mindestens
 * 60 Minuten oder der Weg), Pausen (gleiches Modul 30, 2. Modul 60, 3. Modul 180 Minuten), Module pro Tag, Einheiten pro Modul und Tag, Tageslimit.
 * Zwei Fragen: {@link #verstoesse} (hält diese Einheit die Regeln? für Ziehen im Wochenplan) und {@link #ersterPlatz} (wo ist der nächste freie
 * Platz? für Materialplan und "Überfälliges nachholen"). Die Rechnung der Pausen steht in {@link LernplanAnalyse}; hier nur die Prüfung einer einzelnen Einheit.
 */
public final class Verteilerregeln {

    private Verteilerregeln() {
    }

    /** Die Belegung eines Tages durch die übrigen Lerneinheiten (in der Reihenfolge ihres Beginns). */
    private static LernplanAnalyse.Tag tagVon(List<Einheit> einheitenDesTages) {
        LernplanAnalyse.Tag tag = new LernplanAnalyse.Tag();
        for (Einheit e : einheitenDesTages.stream().sorted(Comparator.comparingInt(Einheit::startMinute)).toList()) {
            tag.gelegt.add(new LernplanAnalyse.Gelegt(e.modulId(), e.startMinute(), e.dauerMinuten()));
            tag.proModul.merge(e.modulId(), e.dauerMinuten(), Integer::sum);
            tag.minuten += e.dauerMinuten();
        }
        return tag;
    }

    private static List<Einheit> amTag(List<Einheit> andere, LocalDate datum) {
        return andere.stream().filter(e -> e.datum().equals(datum)).toList();
    }

    private static boolean lernfrei(LernOptionen o, List<Belegt> belegt, LocalDate datum) {
        return o.istFrei(datum.getDayOfWeek()) || belegt.stream().anyMatch(b -> b.datum().equals(datum) && b.von().equals(LocalTime.MIN)
                && b.bis().equals(LocalTime.of(23, 59)) && b.wegMin() == LernplanAnalyse.KEIN_ABSTAND);
    }

    /** Hängt der Platz eng an einem Arbeitseinsatz (Abstand) oder liegt er in einem Termin (Überschneidung)? */
    private static void termine(List<Belegt> belegt, Einheit neu, int start, int ende, List<String> liste) {
        boolean arbeit = false;
        boolean ueberschneidung = false;
        for (Belegt b : belegt) {
            if (!b.datum().equals(neu.datum()) || (b.von().equals(LocalTime.MIN) && b.wegMin() == LernplanAnalyse.KEIN_ABSTAND)) {
                continue;
            }
            int abstand = b.arbeit() ? Math.max(LernplanAnalyse.ARBEIT_ABSTAND, b.wegMin()) : 0;
            int von = b.von().getHour() * 60 + b.von().getMinute();
            int bis = b.bis().getHour() * 60 + b.bis().getMinute();
            if (start < bis + abstand && ende > von - abstand) {
                if (start < bis && ende > von) {
                    ueberschneidung = true;
                } else {
                    arbeit = true; // nur der Abstand zur Arbeit ist zu klein (andere Termine haben keinen)
                }
            }
        }
        if (ueberschneidung) {
            liste.add(VerteilerText.TERMIN);
        }
        if (arbeit) {
            liste.add(VerteilerText.arbeitsabstand(LernplanAnalyse.ARBEIT_ABSTAND));
        }
    }

    /**
     * Welche Regeln verletzt die Einheit {@code neu}, wenn sie so liegt, bei den übrigen Einheiten {@code andere} (ohne sie selbst)?
     *
     * @return die verletzten Regeln als kurze Sätze; leer = alles in Ordnung (nur eine Warnung, sie sperrt nie)
     */
    public static List<String> verstoesse(LernOptionen o, List<Belegt> belegt, List<Einheit> andere, Einheit neu) {
        List<String> liste = new ArrayList<>();
        int start = neu.startMinute();
        int ende = start + neu.dauerMinuten();
        if (start < o.fensterBeginn() * 60 || ende > o.fensterEnde() * 60) {
            liste.add(VerteilerText.fenster(o.fensterBeginn(), o.fensterEnde()));
        }
        if (lernfrei(o, belegt, neu.datum())) {
            liste.add(VerteilerText.LERNFREI);
        }
        liste.addAll(abstandsverstoesse(belegt, andere, neu, null));
        List<Einheit> heute = amTag(andere, neu.datum());
        Set<Long> module = new HashSet<>();
        heute.forEach(e -> module.add(e.modulId()));
        module.add(neu.modulId());
        if (module.size() > o.maxModuleProTag()) {
            liste.add(VerteilerText.moduleProTag(o.maxModuleProTag()));
        }
        if (heute.stream().filter(e -> e.modulId() == neu.modulId()).count() + 1 > o.einheitenProModulTag()) {
            liste.add(VerteilerText.einheitenProModul(o.einheitenProModulTag()));
        }
        if (heute.stream().mapToInt(Einheit::dauerMinuten).sum() + neu.dauerMinuten() > o.tageslimitMinuten()) {
            liste.add(VerteilerText.tageslimit(o.tageslimitStunden()));
        }
        return liste;
    }

    /**
     * Die EINE Prüfung von Überlappung und Abstand für alle Wege (Verteiler, Neu mischen, Neu berechnen, Nachholen, Material-Platzierung, Ziehen im Wochenplan und
     * im Kalender): Überschneidung mit einem Termin, Überlappung mit einer Lerneinheit, Arbeitsabstand und Pausen (gleiches Modul 30, 2. Modul 60, 3. Modul
     * 180 Minuten). Die Rechnung der Pausen ist {@link LernplanAnalyse#frei}, dieselbe wie bei der Platzsuche. Der erste Verstoß als kurzer Satz; leer = eingehalten.
     */
    public static Optional<String> abstandsverstoss(List<Belegt> belegt, List<Einheit> andere, Einheit neu) {
        return abstandsverstoesse(belegt, andere, neu, null).stream().findFirst();
    }

    /**
     * Wie oben, der Satz nennt aber die Lerneinheit, die ihn auslöst (Kürzel aus {@code name}, Beginn), z. B. "Zu nah an Lerneinheit Bei-1k um 10:00 (...)."; für
     * den Hinweis beim Ziehen im Kalender. Dieselbe Prüfung, nur der Text ist konkret.
     */
    public static Optional<String> abstandsverstoss(List<Belegt> belegt, List<Einheit> andere, Einheit neu, java.util.function.LongFunction<String> name) {
        return abstandsverstoesse(belegt, andere, neu, name).stream().findFirst();
    }

    /** Die Lerneinheit am Tag von {@code neu}, die ihr am nächsten liegt (Abstand zwischen Ende und Beginn): sie verursacht eine zu kurze Pause. */
    private static Optional<Einheit> naechste(List<Einheit> andere, Einheit neu) {
        int ende = neu.startMinute() + neu.dauerMinuten();
        return amTag(andere, neu.datum()).stream()
                .min(Comparator.comparingInt(e -> Math.max(e.startMinute() - ende, neu.startMinute() - (e.startMinute() + e.dauerMinuten()))));
    }

    /** Die Lerneinheiten, die ein Termin ({@code start} bis {@code ende} in Minuten am {@code datum}) überschneidet, früheste zuerst. */
    public static List<Einheit> ueberschnitten(List<Einheit> andere, LocalDate datum, int start, int ende) {
        return amTag(andere, datum).stream().filter(e -> start < e.startMinute() + e.dauerMinuten() && ende > e.startMinute())
                .sorted(Comparator.comparingInt(Einheit::startMinute)).toList();
    }

    /** @param name Kürzel je Modul-ID für den konkreten Satz; null = der allgemeine Satz */
    private static List<String> abstandsverstoesse(List<Belegt> belegt, List<Einheit> andere, Einheit neu, java.util.function.LongFunction<String> name) {
        List<String> liste = new ArrayList<>();
        int start = neu.startMinute();
        int ende = start + neu.dauerMinuten();
        termine(belegt, neu, start, ende, liste);
        List<Einheit> heute = amTag(andere, neu.datum());
        List<Einheit> ueberlappt = ueberschnitten(andere, neu.datum(), start, ende);
        if (!ueberlappt.isEmpty()) {
            Einheit e = ueberlappt.get(0);
            liste.add(name == null ? VerteilerText.EINHEIT : VerteilerText.ueberschneidetEinheit(name.apply(e.modulId()), e.beginn()));
        } else if (!heute.isEmpty()) {
            LernplanAnalyse.Tag tag = tagVon(heute);
            if (!LernplanAnalyse.frei(start, neu.dauerMinuten(), neu.modulId(), LernplanAnalyse.rang(tag, neu.modulId()), List.of(), tag)) {
                Optional<Einheit> nah = name == null ? Optional.empty() : naechste(andere, neu);
                liste.add(nah.isPresent() ? VerteilerText.zuNahAnEinheit(name.apply(nah.get().modulId()), nah.get().beginn())
                        : VerteilerText.pausen(LernplanAnalyse.PAUSE_GLEICHES_MODUL, LernplanAnalyse.PAUSE_ZWEITES_MODUL, LernplanAnalyse.PAUSE_DRITTES_MODUL));
            }
        }
        return liste;
    }

    /**
     * Der erste freie Platz für eine Einheit des Moduls zwischen zwei Tagen (einschließlich), der alle Regeln hält.
     *
     * @param spaetZuerst true = vom letzten Tag rückwärts suchen (zum Beispiel für "vor der Frist")
     * @param andere      die übrigen Lerneinheiten (alle Module); sie bestimmen Pausen, Module pro Tag und Einheiten pro Modul
     */
    public static Optional<Einheit> ersterPlatz(LernOptionen o, List<Belegt> belegt, List<Einheit> andere, long modulId, int dauer,
                                                LocalDate ab, LocalDate bis, boolean spaetZuerst) {
        return ersterPlatz(o, belegt, andere, modulId, dauer, ab, bis, spaetZuerst, null);
    }

    /**
     * Wie oben; ab dem Tag {@code limitFreiAb} gilt das Tageslimit nicht (null = nie): Die Einheit darf dort darüber hinaus liegen, die freien Zeiten des ersten Tages
     * werden zuerst genutzt. Alle anderen Regeln gelten.
     */
    public static Optional<Einheit> ersterPlatz(LernOptionen o, List<Belegt> belegt, List<Einheit> andere, long modulId, int dauer,
                                                LocalDate ab, LocalDate bis, boolean spaetZuerst, LocalDate limitFreiAb) {
        List<LocalDate> tage = new ArrayList<>(ab.datesUntil(bis.plusDays(1)).toList());
        if (spaetZuerst) {
            java.util.Collections.reverse(tage);
        }
        for (LocalDate datum : tage) {
            if (lernfrei(o, belegt, datum)) {
                continue;
            }
            List<Einheit> heute = amTag(andere, datum);
            Set<Long> module = new HashSet<>();
            heute.forEach(e -> module.add(e.modulId()));
            module.add(modulId);
            if (module.size() > o.maxModuleProTag()
                    || heute.stream().filter(e -> e.modulId() == modulId).count() + 1 > o.einheitenProModulTag()
                    || (limitFreiAb == null || datum.isBefore(limitFreiAb)) && heute.stream().mapToInt(Einheit::dauerMinuten).sum() + dauer > o.tageslimitMinuten()) {
                continue;
            }
            int slot = LernplanAnalyse.slot(datum, o, belegt, tagVon(heute), dauer, modulId);
            // dieselbe Prüfung wie überall (abstandsverstoss): ein Platz, der sie nicht hält, wird nie vorgeschlagen
            if (slot >= 0 && abstandsverstoss(belegt, andere, new Einheit(modulId, datum, slot, dauer)).isEmpty()) {
                return Optional.of(new Einheit(modulId, datum, slot, dauer));
            }
        }
        return Optional.empty();
    }

    /**
     * Warum liegt an diesem Tag kein Platz für eine Einheit des Moduls? Der erste Grund in der Reihenfolge des Verteilers als kurzer Satz (leer, wenn doch einer da ist).
     */
    public static Optional<String> grundKeinPlatz(LernOptionen o, List<Belegt> belegt, List<Einheit> andere, long modulId, int dauer, LocalDate datum) {
        if (lernfrei(o, belegt, datum)) {
            return Optional.of(VerteilerText.GRUND_LERNFREI);
        }
        List<Einheit> heute = amTag(andere, datum);
        Set<Long> module = new HashSet<>();
        heute.forEach(e -> module.add(e.modulId()));
        module.add(modulId);
        if (module.size() > o.maxModuleProTag()) {
            return Optional.of(VerteilerText.GRUND_MODULE);
        }
        if (heute.stream().filter(e -> e.modulId() == modulId).count() + 1 > o.einheitenProModulTag()) {
            return Optional.of(VerteilerText.GRUND_EINHEITEN_MODUL);
        }
        if (heute.stream().mapToInt(Einheit::dauerMinuten).sum() + dauer > o.tageslimitMinuten()) {
            return Optional.of(VerteilerText.GRUND_TAGESLIMIT);
        }
        return LernplanAnalyse.slot(datum, o, belegt, tagVon(heute), dauer, modulId) >= 0 ? Optional.empty() : Optional.of(VerteilerText.GRUND_ZEIT);
    }
}
