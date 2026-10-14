package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Reine Unit-Tests: kein Spring, keine Datenbank, nur normale Java-Objekte.
 * Deshalb laufen sie in Millisekunden.
 */
class StatistikServiceTest {

    // Den Service erzeugen wir einfach selbst, Spring wird nicht gebraucht.
    // null statt Repository: berechne() lädt nichts, nur statistikVon() bräuchte es.
    private final StatistikService service = new StatistikService(null);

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

        // (6 * 1,0 + 3 * 4,0) / 9 = 18 / 9 = 2,00
        // BigDecimal ist exakt: Vergleich ohne Toleranz. equals() prüft auch die Stellenzahl,
        // "2.00" belegt also gleich mit, dass der Schnitt immer zwei Nachkommastellen hat.
        assertThat(statistik.notenschnitt()).isEqualTo(new BigDecimal("2.00"));
        assertThat(statistik.erreichteCp()).isEqualTo(9);
    }

    // ---------- Notendurchschnitt nach PO § 15 Abs. 3 Satz 3: zwei Stellen, Rest gestrichen ----------

    /** Hilfsmethode: Schnitt eines Profils aus den übergebenen bestandenen Modulen. */
    private BigDecimal schnitt(Modul... module) {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        for (Modul modul : module) {
            studiengang.addModul(modul);
        }
        return service.berechne(studiengang).notenschnitt();
    }

    @Test
    void gleicheCpZweiStellen() {
        // (6 * 1,7 + 6 * 2,0) / 12 = 22,2 / 12 = 1,85 (zwei Stellen reichen, nichts gestrichen)
        assertThat(schnitt(bestanden("A", 6, 1.7), bestanden("B", 6, 2.0)))
                .isEqualTo(new BigDecimal("1.85"));
    }

    @Test
    void exakterWertWirdNichtDurchGleitkommaVerfaelscht() {
        // (5 * 1,0 + 8 * 2,3) / 13 = 23,4 / 13 = genau 1,80.
        // Mit double kommt 1,7999999999999998 heraus, gestrichen wäre das falsch 1,79.
        assertThat((5 * 1.0 + 8 * 2.3) / 13).isLessThan(1.8); // belegt den alten Fehler
        assertThat(schnitt(bestanden("A", 5, 1.0), bestanden("B", 8, 2.3)))
                .isEqualTo(new BigDecimal("1.80"));
    }

    @Test
    void ungleicheCpWerdenGewichtet() {
        // (6 * 1,3 + 9 * 2,7) / 15 = (7,8 + 24,3) / 15 = 32,1 / 15 = 2,14
        assertThat(schnitt(bestanden("A", 6, 1.3), bestanden("B", 9, 2.7)))
                .isEqualTo(new BigDecimal("2.14"));
    }

    @Test
    void weitereStellenWerdenOhneRundungGestrichen() {
        // (6 * 1,3 + 6 * 1,7 + 6 * 2,0) / 18 = 30 / 18 = 1,666… → 1,66 (gerundet wäre es 1,67)
        assertThat(schnitt(bestanden("A", 6, 1.3), bestanden("B", 6, 1.7), bestanden("C", 6, 2.0)))
                .isEqualTo(new BigDecimal("1.66"));
    }

    @Test
    void ohneBestandeneModuleKeinSchnitt() {
        Modul offen = new Modul("Offen", 6, 1); // keine Versuche: OFFEN
        assertThat(schnitt(offen)).isNull();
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

    // ---------- 3.4b: Modulbereiche und leerer Zustand ----------

    @Test
    void leeresProfilHatKeineDaten() {
        Statistik statistik = service.berechne(new Studiengang("Informatik", 180, 6));

        assertThat(statistik.hatDaten()).isFalse();
        assertThat(statistik.bereiche()).isEmpty();
        assertThat(statistik.gesamtCp()).isEqualTo(180);
    }

    @Test
    void bereichZaehltStartCpUndNeueModuleAberNachgetrageneNurBeiDerAnzahl() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Modulbereich wahl = new Modulbereich("Wahlpflicht", 20, false);
        wahl.setErreichteCp(5);
        wahl.setMindestModule(3);
        studiengang.addModulbereich(wahl);

        Modul neu = bestanden("Datenbanken", 6, 2.0);
        Modul alt = bestanden("Grundlagen", 5, 1.7);
        alt.setNachgetragen(true);               // steckt schon in den 5 Start-CP des Bereichs
        Modul offen = new Modul("Netze", 6, 2);  // OFFEN: zählt nicht
        for (Modul modul : new Modul[] {neu, alt, offen}) {
            studiengang.addModul(modul);
            wahl.addModul(modul);
        }

        BereichStatistik bereich = service.berechne(studiengang).bereiche().get(0);

        assertThat(bereich.erreichteCp()).isEqualTo(11);          // 5 Start + 6 neu
        assertThat(bereich.bestandeneModule()).isEqualTo(2);      // neu + nachgetragen
        assertThat(bereich.fortschrittProzent()).isCloseTo(55.0, within(0.0001)); // 11 von 20
        assertThat(bereich.erfuellt()).isFalse();
    }

    @Test
    void bereichIstErfuelltErstMitCpUndMindestanzahl() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Modulbereich wahl = new Modulbereich("Wahlpflicht", 6, false);
        wahl.setMindestModule(2);
        studiengang.addModulbereich(wahl);
        Modul eins = bestanden("Datenbanken", 6, 2.0);
        studiengang.addModul(eins);
        wahl.addModul(eins);

        // 6 von 6 CP, aber nur 1 von 2 Modulen.
        assertThat(service.berechne(studiengang).bereiche().get(0).erfuellt()).isFalse();

        Modul zwei = bestanden("Netze", 3, 1.0);
        studiengang.addModul(zwei);
        wahl.addModul(zwei);

        BereichStatistik bereich = service.berechne(studiengang).bereiche().get(0);
        assertThat(bereich.erfuellt()).isTrue();
        assertThat(bereich.fortschrittProzent()).isEqualTo(100.0); // 9 von 6, gedeckelt
    }

    @Test
    void bereichOhneMindestCpIstGleichVoll() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        studiengang.addModulbereich(new Modulbereich("Sonstiges", 0, false));

        Statistik statistik = service.berechne(studiengang);

        assertThat(statistik.hatDaten()).isTrue();
        assertThat(statistik.bereiche().get(0).fortschrittProzent()).isEqualTo(100.0);
        assertThat(statistik.bereiche().get(0).erfuellt()).isTrue();
    }
}
