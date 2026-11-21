package de.studienplaner.service;

import de.studienplaner.model.Studiengang;

import java.util.List;

/**
 * Runde 9: wie ein Profil heißt (rein). Oben rechts und in „Profil wechseln“ steht der Name der Person; alte Profile ohne Namen zeigen wie bisher
 * den Studiengang. Haben zwei Profile denselben Namen, unterscheidet sie eine graue zweite Zeile (Hochschule, sonst Studiengang).
 */
public final class ProfilName {

    private ProfilName() {
    }

    /** Der Name im Kopf: die Person, ohne Namen der Studiengang. */
    public static String kopf(Studiengang s) {
        return s.getNutzerName() != null && !s.getNutzerName().isBlank() ? s.getNutzerName().strip() : s.getProfilName();
    }

    /** Die zweite Zeile, wenn ein anderes Profil gleich heißt; sonst null. */
    public static String zweiteZeile(Studiengang s, List<Studiengang> alle) {
        String name = kopf(s);
        boolean doppelt = alle.stream().anyMatch(a -> a != s && !a.getId().equals(s.getId()) && kopf(a).equalsIgnoreCase(name));
        if (!doppelt) {
            return null;
        }
        return s.getHochschule() != null && !s.getHochschule().isBlank() ? s.getHochschule() + " · " + s.getProfilName() : s.getProfilName();
    }
}
