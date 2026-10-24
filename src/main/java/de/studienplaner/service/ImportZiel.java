package de.studienplaner.service;

/**
 * Wohin der Import schreibt: in ein NEUES Profil (mit den bestätigten Profilangaben) oder in ein BESTEHENDES Profil, dort entweder
 * ergänzend (behält alles, fügt nur Neues hinzu) oder ersetzend (löscht die Studiumsdaten und legt sie neu an).
 *
 * @param neuesProfil die Profilangaben (nur bei {@link Art#NEUES_PROFIL})
 * @param profilId    das Profil (nur bei {@link Art#BESTEHENDES_PROFIL})
 * @param modus       ergänzen oder ersetzen (nur bei einem bestehenden Profil)
 */
public record ImportZiel(Art art, ProfilEingabe neuesProfil, Long profilId, Modus modus) {

    public enum Art { NEUES_PROFIL, BESTEHENDES_PROFIL }

    public enum Modus { ERGAENZEN, ERSETZEN }

    public static ImportZiel neuesProfil(ProfilEingabe eingabe) {
        return new ImportZiel(Art.NEUES_PROFIL, eingabe, null, null);
    }

    public static ImportZiel bestehend(Long profilId, Modus modus) {
        return new ImportZiel(Art.BESTEHENDES_PROFIL, null, profilId, modus);
    }

    public boolean istNeu() {
        return art == Art.NEUES_PROFIL;
    }

    public boolean ergaenzt() {
        return art == Art.BESTEHENDES_PROFIL && modus == Modus.ERGAENZEN;
    }

    public boolean ersetzt() {
        return art == Art.BESTEHENDES_PROFIL && modus == Modus.ERSETZEN;
    }
}
