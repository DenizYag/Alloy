package de.studienplaner.service;

/**
 * Auswertung eines einzelnen Modulbereichs (Teil von {@link Statistik}).
 * Nur Werte, keine Entities: Die Oberfläche kann es ohne Datenbank-Transaktion lesen.
 *
 * @param name               Name des Bereichs
 * @param erreichteCp        Startwert des Bereichs plus CP aller bestandenen Module darin (auch nachgetragene)
 * @param mindestCp          so viele CP braucht der Bereich mindestens
 * @param fortschrittProzent erreichte CP im Verhältnis zu den Mindest-CP, 0 bis 100
 * @param bestandeneModule   Anzahl bestandener Module im Bereich (auch nachgetragene)
 * @param mindestModule      Vorgabe aus dem Bereich, null = keine
 * @param maximalModule      Vorgabe aus dem Bereich, null = keine
 * @param erfuellt           Mindest-CP erreicht und (falls vorgegeben) Mindestanzahl Module erreicht
 * @param id                 Id des Modulbereichs (für Tabellen und Formulare)
 * @param modulCp            CP aus bestandenen Modulen dieses Bereichs (ohne Startwert)
 * @param pflichtbereich     true = alle Module müssen angelegt sein
 * @param angelegteCp        Summe der CP ALLER Module im Bereich (egal ob bestanden) plus Startwert
 * @param warnung            nur bei Pflichtbereich mit angelegteCp unter den Mindest-CP, sonst null
 * @param anzahlModule       Anzahl aller Module im Bereich (egal ob bestanden)
 * @param lpModule           CP aller Module im Bereich, ohne Startwert (offen = lpModule − modulCp)
 * @param notenschnitt       Ø der bestandenen Module des Bereichs (nach CP, über Notenrechnung), null ohne Note
 * @param wertung            Wertung des Bereichs; NORMAL, VIERFACH oder OHNE
 * @param farbe              Schlüssel der wirksamen Bereichsfarbe ({@link BereichsFarbe})
 * @param offeneCp           nötige CP minus erreichte CP, mindestens 0; null ohne nötige CP ({@link OffeneLp})
 */
public record BereichStatistik(
        String name,
        int erreichteCp,
        int mindestCp,
        double fortschrittProzent,
        int bestandeneModule,
        Integer mindestModule,
        Integer maximalModule,
        boolean erfuellt,
        Long id,
        int modulCp,
        boolean pflichtbereich,
        int angelegteCp,
        String warnung,
        int anzahlModule,
        int lpModule,
        java.math.BigDecimal notenschnitt,
        de.studienplaner.model.Wertung wertung,
        String farbe,
        Integer offeneCp
) {
}
