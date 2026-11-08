package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;

import java.math.BigDecimal;

/**
 * Die Angaben für ein neues Profil, wie das Profilformular sie sammelt (unveränderlich). Der Import-Ablauf lässt den Nutzer sie im
 * selben Formular bestätigen und legt das Profil damit an; geprüft wird alles im {@link StudiengangService}.
 *
 * @param nutzerName            nur für die Begrüßung im Menü (nie ein Name aus einem Import); Pflicht, wenn {@code nameErforderlich} gesetzt ist
 * @param hochschule            optional, Freitext; kommt nie in einen Import-Entwurf
 * @param studienbeginn         optional, "2024W" oder "2025S"
 * @param angerechneteFachsemester optional, null = 0
 * @param wunschNote            optional, eine der zehn Notenstufen
 * @param avatarFarbe           optional, 0 bis 5; null = Standardgrau
 * @param nameErforderlich      das Profilformular (neu und bearbeiten) verlangt den Namen; der Import und alle anderen Wege nicht
 */
public record ProfilEingabe(String name, Abschluss abschluss, int aktuellesSemester, int gesamtCp, int regelstudienzeit,
                            int erreichteCp, int erlaubteVersuche, Semesterlage ersteSemesterLage, String nutzerName,
                            String hochschule, String studienbeginn, Integer angerechneteFachsemester, BigDecimal wunschNote,
                            Integer avatarFarbe, boolean nameErforderlich) {

    /** Wie oben ohne Pflicht-Name (Import, Entwürfe, Tests). */
    public ProfilEingabe(String name, Abschluss abschluss, int aktuellesSemester, int gesamtCp, int regelstudienzeit,
                         int erreichteCp, int erlaubteVersuche, Semesterlage ersteSemesterLage, String nutzerName,
                         String hochschule, String studienbeginn, Integer angerechneteFachsemester, BigDecimal wunschNote,
                         Integer avatarFarbe) {
        this(name, abschluss, aktuellesSemester, gesamtCp, regelstudienzeit, erreichteCp, erlaubteVersuche, ersteSemesterLage,
                nutzerName, hochschule, studienbeginn, angerechneteFachsemester, wunschNote, avatarFarbe, false);
    }

    /** Die bisherigen Angaben; die neuen Felder bleiben leer. */
    public ProfilEingabe(String name, Abschluss abschluss, int aktuellesSemester, int gesamtCp, int regelstudienzeit,
                         int erreichteCp, int erlaubteVersuche, Semesterlage ersteSemesterLage, String nutzerName) {
        this(name, abschluss, aktuellesSemester, gesamtCp, regelstudienzeit, erreichteCp, erlaubteVersuche, ersteSemesterLage,
                nutzerName, null, null, null, null, null, false);
    }

    /** Hat die Eingabe eines der neuen Felder gefüllt? */
    boolean hatDetails() {
        return hochschule != null || studienbeginn != null || angerechneteFachsemester != null || wunschNote != null
                || avatarFarbe != null;
    }
}
