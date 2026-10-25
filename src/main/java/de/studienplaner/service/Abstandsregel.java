package de.studienplaner.service;

import java.time.DayOfWeek;
import java.util.Set;

/**
 * Die Abstandsregel der Semesterphase (rein): Die Lerntage eines Moduls in einer Woche liegen nie direkt hintereinander, die Woche ist
 * ein Kreis (Sonntag und Montag sind Nachbarn), und es sind höchstens drei Lerntage. Mo+Mi+Fr ist erlaubt, Mo+Mi+Fr+So nicht (So und Mo).
 */
public final class Abstandsregel {

    public static final int MAX_LERNTAGE = 3;

    private Abstandsregel() {
    }

    public static boolean erlaubt(Set<DayOfWeek> tage) {
        if (tage.size() > MAX_LERNTAGE) {
            return false;
        }
        for (DayOfWeek tag : tage) {
            if (tage.contains(tag.plus(1))) {
                return false;
            }
        }
        return true;
    }
}
