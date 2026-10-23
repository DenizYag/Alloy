package de.studienplaner.service;

import java.util.List;

/**
 * Die verbindlichen Voraussetzungen eines Moduls zum Anzeigen (im Service gelesen, kein LAZY in der Oberfläche).
 *
 * @param gruppen   je Gruppe die Zielmodule (ODER); zwischen den Gruppen gilt UND
 * @param mindestCp "mindestens X CP bestanden"; null = keine Schwelle
 */
public record VoraussetzungenDetail(List<List<Ziel>> gruppen, Integer mindestCp) {

    /** Ein Zielmodul; die Bezeichnung ist das Kürzel, sonst der Name. */
    public record Ziel(Long id, String name, String kuerzel) {
        public String bezeichnung() {
            return kuerzel == null || kuerzel.isBlank() ? name : kuerzel;
        }

        /** Text in der Auswahl: "Softwareentwicklung 1 (InfB-SE1)" bzw. nur der Name. */
        public String auswahlText() {
            return kuerzel == null || kuerzel.isBlank() ? name : name + " (" + kuerzel + ")";
        }
    }

    public static final VoraussetzungenDetail LEER = new VoraussetzungenDetail(List.of(), null);

    public boolean istLeer() {
        return gruppen.isEmpty() && mindestCp == null;
    }

    /** Als Eingabe (Ids), zum Vorbelegen des Formulars. */
    public VoraussetzungenEingabe alsEingabe() {
        return new VoraussetzungenEingabe(gruppen.stream().map(g -> g.stream().map(Ziel::id).toList()).toList(), mindestCp);
    }

    /** Der Satzteil für die Anzeige im Modul-Panel ("InfB-SE1 und InfB-IKON"); ohne Angaben null. */
    public String anzeige() {
        return VoraussetzungText.anzeige(gruppen.stream().map(g -> g.stream().map(Ziel::bezeichnung).toList()).toList(), mindestCp);
    }
}
