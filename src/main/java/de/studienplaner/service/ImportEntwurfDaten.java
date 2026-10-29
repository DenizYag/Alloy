package de.studienplaner.service;

/**
 * Der zwischengespeicherte Stand des Stine-Imports: nur AUSGEWERTETE Ergebnisse (gelesenes Handbuch und Konto als Module und Bereiche),
 * das bestätigte Ziel und die Auswahl in der Vorschau. Nie der Rohtext des Leistungskontos, nie das PDF, nie ein Personenname (das Konto
 * liest den Namen aus "Studienergebnisse von ..." gar nicht erst) und kein Nutzername des Profils.
 *
 * @param handbuch das gelesene Handbuch (Pflicht, sonst gibt es nichts zu speichern)
 * @param konto    das gelesene Leistungskonto; null = übersprungen
 * @param profil   die bestätigten Profilangaben (ohne Nutzernamen); null = noch nicht bestätigt
 */
public record ImportEntwurfDaten(HandbuchErgebnis handbuch, LeistungskontoErgebnis konto, ProfilEingabe profil, String zielArt,
                                 Long zielProfilId, String modus, boolean bestehendBestaetigt, ImportAuswahl.Daten auswahl) {
}
