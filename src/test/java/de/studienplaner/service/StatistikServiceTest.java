package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Reine Unit-Tests: kein Spring, keine Datenbank, nur normale Java-Objekte.
 * Deshalb laufen sie in Millisekunden.
 */
class StatistikServiceTest {

    // Den Service erzeugen wir einfach selbst, Spring wird nicht gebraucht.
    private final StatistikService service = new StatistikService();

    /** Hilfsmethode: hängt einen Versuch mit Ergebnis (und optional Note) an ein Modul. */
    private static void versuch(Modul modul, Versuchsergebnis ergebnis, Double note) {
        Versuch versuch = new Versuch(1);
        versuch.setErgebnis(ergebnis);
        versuch.setNote(note);
        modul.addVersuch(versuch);
    }

    /** Hilfsmethode: legt ein bestandenes Modul mit Note an (ein BESTANDEN-Versuch). */
    private Modul bestanden(String name, int cp, Double note) {
        Modul modul = new Modul(name, cp, 1);
        versuch(modul, Versuchsergebnis.BESTANDEN, note);
        return modul;
    }

    @Test
    void ohneModuleKeinSchnittUndFortschrittAusStartCp() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        studiengang.setErreichteCp(45);

        Statistik statistik = service.berechne(studiengang);

        assertThat(statistik.erreichteCp()).isEqualTo(45);
        assertThat(statistik.verbleibendeCp()).isEqualTo(135);
        assertThat(statistik.notenschnitt()).isNull();
        assertThat(statistik.fortschrittProzent()).isEqualTo(25.0); // 45 von 180
    }

    @Test
    void nichtBestandeneUndOffeneModuleZaehlenNicht() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);

        Modul offen = new Modul("Mathe 2", 8, 2);  // ohne Versuche: OFFEN
        Modul durchgefallen = new Modul("Mathe 1", 8, 1);
        versuch(durchgefallen, Versuchsergebnis.NICHT_BESTANDEN, null);
        studiengang.addModul(offen);
        studiengang.addModul(durchgefallen);

        Statistik statistik = service.berechne(studiengang);

        assertThat(statistik.erreichteCp()).isZero();
        assertThat(statistik.notenschnitt()).isNull();
        assertThat(statistik.fortschrittProzent()).isZero();
    }

    @Test
    void notenschnittIstNachCpGewichtet() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        studiengang.addModul(bestanden("Programmierung", 6, 1.0));
        studiengang.addModul(bestanden("Statistik", 3, 4.0));

        Statistik statistik = service.berechne(studiengang);

        // (6 * 1,0 + 3 * 4,0) / 9 = 18 / 9 = 2,0
        // within(): Kommazahlen vergleicht man mit kleiner Toleranz (Rundungsfehler).
        assertThat(statistik.notenschnitt()).isCloseTo(2.0, within(0.0001));
        assertThat(statistik.erreichteCp()).isEqualTo(9);
    }

    @Test
    void nachgetrageneModuleVerringernNurNochEinzutragendeCp() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        studiengang.setErreichteCp(30);

        Modul alt = bestanden("Grundlagen", 10, 2.0);
        alt.setNachgetragen(true);
        studiengang.addModul(alt);

        Statistik statistik = service.berechne(studiengang);

        // Die 10 CP stecken schon in den 30 Start-CP und zählen nicht doppelt.
        assertThat(statistik.erreichteCp()).isEqualTo(30);
        // Von den 30 Start-CP sind 10 jetzt einem Modul zugeordnet.
        assertThat(statistik.nochEinzutragendeCp()).isEqualTo(20);
    }
}
