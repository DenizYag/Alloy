package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;

import java.util.List;
import java.util.Map;

/**
 * Das endgültige Importpaket (unveränderlich): genau das, was der {@code ImportService} anlegt, nachdem die Auswahl der Vorschau
 * angewendet wurde. Voraussetzungen verweisen über {@link Modul#nr()} auf andere Module des Pakets.
 *
 * @param studiengangText der Studiengang laut Leistungskonto oder Handbuch (Vorschlag für den Profilnamen)
 * @param gesamtCp        Gesamtpunkte des neuen Profils
 */
public record ImportPaket(String studiengangText, Abschluss abschluss, int gesamtCp, int regelstudienzeit,
                          List<Bereich> bereiche, List<ImportWarnung> warnungen) {

    public ImportPaket {
        bereiche = List.copyOf(bereiche);
        warnungen = List.copyOf(warnungen);
    }

    /** Ein Bereich mit seinen Modulen; die Farbe ist ein Palettenschlüssel. */
    public record Bereich(String name, int mindestCp, boolean pflichtbereich, String farbe, Wertung wertung, List<Modul> module) {
        public Bereich {
            module = List.copyOf(module);
        }
    }

    /**
     * Ein Modul. {@code bestanden} legt ein nachgetragenes Modul mit einem Versuch ohne Semester an (Note null = "B");
     * {@code voraussetzungen} sind die Nummern der Module, die alle bestanden sein müssen; {@code regelsemester} ist das empfohlene Semester
     * laut Handbuch (null = unbekannt).
     */
    public record Modul(int nr, String kuerzel, String name, int cp, Semesterlage semesterlage, ModulInfo info,
                        Map<ModulFeld, Herkunft> herkunft, boolean bestanden, Double note, List<Integer> voraussetzungen,
                        Integer voraussetzungMindestCp, Integer regelsemester) {
        public Modul {
            voraussetzungen = List.copyOf(voraussetzungen);
            herkunft = Map.copyOf(herkunft);
        }
    }

    /**
     * Der Vorschlag für das Profilformular: Name aus dem Studiengang (leer, wenn keiner gelesen wurde), Gesamtpunkte und
     * Regelstudienzeit aus dem Paket, alles Übrige wie beim manuellen Anlegen.
     */
    public ProfilEingabe profilVorschlag() {
        return new ProfilEingabe(studiengangText == null ? "" : studiengangText.strip(), abschluss, 1, gesamtCp, regelstudienzeit, 0, 4,
                Semesterlage.WINTER, null);
    }

    public int anzahlModule() {
        return bereiche.stream().mapToInt(b -> b.module().size()).sum();
    }

    public long anzahlBestanden() {
        return bereiche.stream().flatMap(b -> b.module().stream()).filter(Modul::bestanden).count();
    }

    public long anzahlVoraussetzungen() {
        return bereiche.stream().flatMap(b -> b.module().stream())
                .mapToLong(m -> m.voraussetzungen().size() + (m.voraussetzungMindestCp() == null ? 0 : 1)).sum();
    }
}
