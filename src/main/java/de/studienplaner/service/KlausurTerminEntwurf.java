package de.studienplaner.service;

import de.studienplaner.model.Pruefungsform;
import de.studienplaner.service.KlausurTerminPlan.Zeile;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Der Zwischenstand des Klausur-Termin-Imports (Vorschau): die gelesenen Zeilen mit Auswahl und Zuordnungen. Nie der eingefügte Text
 * und nie der Name aus der Überschrift (der Parser liest ihn nicht). Datum und Uhrzeit stehen als Text, damit der Entwurf unabhängig
 * von Zeitformaten bleibt.
 */
public record KlausurTerminEntwurf(String semester, List<ZeileDaten> zeilen, Integer zielSemester) {

    public record ZeileDaten(String nummer, String name, String kuerzel, String quelleArt, String quelleDatum, String quelleUhrzeit,
                             String quelleOrt, Long modulId, String art, String datum, String uhrzeit, String ort, Integer termin,
                             boolean gewaehlt, boolean ersetzen, Integer versuchNr) {
    }

    public static KlausurTerminEntwurf von(String semester, List<Zeile> zeilen) {
        return von(semester, null, zeilen);
    }

    /** @param zielSemester das gewählte Semester, in das alles kommt (null in älteren Entwürfen = das aktuelle) */
    public static KlausurTerminEntwurf von(String semester, Integer zielSemester, List<Zeile> zeilen) {
        return new KlausurTerminEntwurf(semester, zeilen.stream().map(z -> {
            var q = z.quelle;
            return new ZeileDaten(q.nummer(), q.name(), q.kuerzel(), name(q.art()), text(q.datum()), text(q.uhrzeit()), q.ort(), z.modulId,
                    name(z.art), text(z.datum), text(z.uhrzeit), z.ort, z.termin, z.gewaehlt, z.ersetzen, z.versuchNr);
        }).toList(), zielSemester);
    }

    /** Die Zeilen der Vorschau; @throws EntwurfUnlesbar wenn ein Wert nicht passt */
    public List<Zeile> zeilenBauen() {
        try {
            return zeilen.stream().map(d -> {
                var quelle = new KlausurTerminParser.Pruefung(d.nummer(), d.name(), d.kuerzel(), art(d.quelleArt()), datum(d.quelleDatum()),
                        uhrzeit(d.quelleUhrzeit()), d.quelleOrt());
                Zeile z = new Zeile(quelle, d.modulId());
                z.art = art(d.art());
                z.datum = datum(d.datum());
                z.uhrzeit = uhrzeit(d.uhrzeit());
                z.ort = d.ort();
                z.termin = d.termin();
                z.gewaehlt = d.gewaehlt();
                z.ersetzen = d.ersetzen();
                z.versuchNr = d.versuchNr();
                return z;
            }).toList();
        } catch (RuntimeException fehler) {
            throw new EntwurfUnlesbar(fehler);
        }
    }

    private static String name(Pruefungsform form) {
        return form == null ? null : form.name();
    }

    private static String text(Object wert) {
        return wert == null ? null : wert.toString();
    }

    private static Pruefungsform art(String text) {
        return text == null ? null : Pruefungsform.valueOf(text);
    }

    private static LocalDate datum(String text) {
        return text == null ? null : LocalDate.parse(text);
    }

    private static LocalTime uhrzeit(String text) {
        return text == null ? null : LocalTime.parse(text);
    }
}
