package de.studienplaner.service;

/**
 * Auswertung eines einzelnen Modulbereichs (Teil von {@link Statistik}).
 * Nur Werte, keine Entities: Die Oberfläche kann es ohne Datenbank-Transaktion lesen.
 *
 * @param name               Name des Bereichs
 * @param erreichteCp        Start-CP des Bereichs plus bestandene, nicht nachgetragene Module darin
 * @param mindestCp          so viele CP braucht der Bereich mindestens
 * @param fortschrittProzent erreichte CP im Verhältnis zu den Mindest-CP, 0 bis 100
 * @param bestandeneModule   Anzahl bestandener Module im Bereich (auch nachgetragene)
 * @param mindestModule      Vorgabe aus dem Bereich, null = keine
 * @param maximalModule      Vorgabe aus dem Bereich, null = keine
 * @param erfuellt           Mindest-CP erreicht und (falls vorgegeben) Mindestanzahl Module erreicht
 */
public record BereichStatistik(
        String name,
        int erreichteCp,
        int mindestCp,
        double fortschrittProzent,
        int bestandeneModule,
        Integer mindestModule,
        Integer maximalModule,
        boolean erfuellt
) {
}
