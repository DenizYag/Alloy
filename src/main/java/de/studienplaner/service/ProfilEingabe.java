package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;

/**
 * Die Angaben für ein neues Profil, wie das Profilformular sie sammelt (unveränderlich). Der Import-Ablauf lässt den Nutzer sie im
 * selben Formular bestätigen und legt das Profil damit an; geprüft wird alles im {@link StudiengangService}.
 *
 * @param nutzerName optional, nur für die Begrüßung im Menü (nie ein Name aus einem Import)
 */
public record ProfilEingabe(String name, Abschluss abschluss, int aktuellesSemester, int gesamtCp, int regelstudienzeit,
                            int erreichteCp, int erlaubteVersuche, Semesterlage ersteSemesterLage, String nutzerName) {
}
