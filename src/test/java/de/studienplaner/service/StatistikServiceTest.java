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

    // ---------- B = bestanden ohne Note ----------

    @Test
    void eingeplanteCpZaehlenInJedemSemesterErreichteCpBleibenUnberuehrt() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Modul mehrfach = new Modul("Mathe 1", 6, 1);
        // Eingeplant in 3 und 4 (R1): zwei GEPLANTE Versuche.
        mehrfach.addVersuch(new Versuch(3));
        mehrfach.addVersuch(new Versuch(4));
        Modul einfach = new Modul("Netze", 5, 1);
        einfach.addVersuch(new Versuch(4));
        studiengang.addModul(mehrfach);
        studiengang.addModul(einfach);

        Statistik statistik = service.berechne(studiengang);

        assertThat(statistik.eingeplanteCpJeSemester()).containsEntry(3, 6).containsEntry(4, 11);
        assertThat(statistik.eingeplanteCpJeSemester()).doesNotContainKey(5);
        assertThat(statistik.erreichteCp()).isZero(); // Einplanen bringt keine CP
    }

    @Test
    void bestandeneCpJeSemester() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Modul inZwei = new Modul("Mathe 1", 6, 1);
        Versuch bestanden = new Versuch(2);
        bestanden.setErgebnis(Versuchsergebnis.BESTANDEN);
        inZwei.addVersuch(bestanden);
        Modul ohneSemester = bestanden("Alt", 5, 2.0); // Hilfsmethode: Versuch in Semester 1
        Modul nichtBestanden = new Modul("Netze", 4, 1);
        Versuch fehl = new Versuch(2);
        fehl.setErgebnis(Versuchsergebnis.NICHT_BESTANDEN);
        nichtBestanden.addVersuch(fehl);
        studiengang.addModul(inZwei);
        studiengang.addModul(ohneSemester);
        studiengang.addModul(nichtBestanden);

        Statistik statistik = service.berechne(studiengang);

        assertThat(statistik.bestandeneCpJeSemester()).containsEntry(2, 6).containsEntry(1, 5);
        assertThat(statistik.eingeplanteCpJeSemester()).isEmpty(); // nichts eingeplant
    }

    @Test
    void bModulZaehltZuDenCpAberNichtZumSchnitt() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        studiengang.addModul(bestanden("Mit Note", 6, 1.7));
        studiengang.addModul(bestanden("Ohne Note", 6, null)); // B

        Statistik statistik = service.berechne(studiengang);

        // Nur das benotete Modul zählt zum Schnitt: 6 * 1,7 / 6 = 1,70 (nicht 0,85 oder ähnlich).
        assertThat(statistik.notenschnitt()).isEqualTo(new BigDecimal("1.70"));
        assertThat(statistik.erreichteCp()).isEqualTo(12); // beide Module zählen zu den CP
    }

    @Test
    void nurBModuleErgebenKeinenSchnitt() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Modulbereich pflicht = new Modulbereich("Pflicht", 12);
        studiengang.addModulbereich(pflicht);
        Modul b = bestanden("Ohne Note", 6, null);
        studiengang.addModul(b);
        pflicht.addModul(b);

        Statistik statistik = service.berechne(studiengang);

        assertThat(statistik.notenschnitt()).isNull(); // Anzeige "–"
        assertThat(statistik.erreichteCp()).isEqualTo(6);
        assertThat(statistik.bereiche().get(0).erreichteCp()).isEqualTo(6);
        assertThat(statistik.bereiche().get(0).bestandeneModule()).isEqualTo(1);
    }

    @Test
    void ohneBestandeneModuleKeinSchnitt() {
        Modul offen = new Modul("Offen", 6, 1); // keine Versuche: OFFEN
        assertThat(schnitt(offen)).isNull();
    }

    // ---------- CP-Regel: Startwert + ALLE bestandenen Module ----------

    @Test
    void nachgetragenesModulZaehltImGesamtUndImBereich() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Modulbereich pflicht = new Modulbereich("Pflicht", 12);
        studiengang.addModulbereich(pflicht);
        Modul a = bestanden("A", 6, 1.7);
        a.setNachgetragen(true);
        Modul b = bestanden("B", 6, 2.0);
        b.setNachgetragen(true);
        for (Modul modul : new Modul[] {a, b}) {
            studiengang.addModul(modul);
            pflicht.addModul(modul);
        }

        Statistik statistik = service.berechne(studiengang);

        // Der Fall aus dem Test des Besitzers: früher "0 von 180" und "0 von 12".
        assertThat(statistik.erreichteCp()).isEqualTo(12);
        assertThat(statistik.bereiche().get(0).erreichteCp()).isEqualTo(12);
        assertThat(statistik.bereiche().get(0).bestandeneModule()).isEqualTo(2);
        assertThat(statistik.notenschnitt()).isEqualTo(new BigDecimal("1.85"));
    }

    @Test
    void startwertPlusZweiBestandeneModule() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        studiengang.setErreichteCp(20); // CP, die nicht als Modul in der App stehen
        studiengang.addModul(bestanden("A", 6, 2.0));
        Modul b = bestanden("B", 6, 1.0);
        b.setNachgetragen(true);
        studiengang.addModul(b);

        Statistik statistik = service.berechne(studiengang);

        assertThat(statistik.erreichteCp()).isEqualTo(32); // 20 + 6 + 6
        assertThat(statistik.modulCp()).isEqualTo(12);     // "Aus Modulen: 12 CP"
        assertThat(statistik.gesamtCp()).isEqualTo(180);
        assertThat(statistik.verbleibendeCp()).isEqualTo(148);
    }

    @Test
    void modulOhneBereichZaehltNurImGesamt() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Modulbereich pflicht = new Modulbereich("Pflicht", 12);
        studiengang.addModulbereich(pflicht);
        studiengang.addModul(bestanden("Ohne Bereich", 6, 2.0)); // kein pflicht.addModul

        Statistik statistik = service.berechne(studiengang);

        assertThat(statistik.erreichteCp()).isEqualTo(6);
        assertThat(statistik.bereiche().get(0).erreichteCp()).isZero();
        assertThat(statistik.bereiche().get(0).bestandeneModule()).isZero();
    }

    @Test
    void offeneModuleZaehlenWederImGesamtNochImBereich() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Modulbereich pflicht = new Modulbereich("Pflicht", 12);
        studiengang.addModulbereich(pflicht);
        Modul offen = new Modul("Offen", 6, 1);
        studiengang.addModul(offen);
        pflicht.addModul(offen);

        Statistik statistik = service.berechne(studiengang);

        assertThat(statistik.erreichteCp()).isZero();
        assertThat(statistik.bereiche().get(0).erreichteCp()).isZero();
    }

    @Test
    void bereichErfuelltGenauAbMindestCp() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Modulbereich pflicht = new Modulbereich("Pflicht", 12);
        pflicht.setErreichteCp(5);
        studiengang.addModulbereich(pflicht);
        Modul a = bestanden("A", 6, 2.0);
        studiengang.addModul(a);
        pflicht.addModul(a);

        // 5 + 6 = 11 von 12: noch nicht erfüllt
        assertThat(service.berechne(studiengang).bereiche().get(0).erfuellt()).isFalse();

        pflicht.setErreichteCp(6);
        // 6 + 6 = 12 von 12: genau erfüllt
        assertThat(service.berechne(studiengang).bereiche().get(0).erfuellt()).isTrue();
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
    void bereichZaehltStartCpUndAlleBestandenenModule() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Modulbereich wahl = new Modulbereich("Wahlpflicht", 20);
        wahl.setErreichteCp(5);
        wahl.setMindestModule(3);
        studiengang.addModulbereich(wahl);

        Modul neu = bestanden("Datenbanken", 6, 2.0);
        Modul alt = bestanden("Grundlagen", 5, 1.7);
        alt.setNachgetragen(true);               // zählt seit der neuen Regel ebenfalls mit
        Modul offen = new Modul("Netze", 6, 2);  // OFFEN: zählt nicht
        for (Modul modul : new Modul[] {neu, alt, offen}) {
            studiengang.addModul(modul);
            wahl.addModul(modul);
        }

        BereichStatistik bereich = service.berechne(studiengang).bereiche().get(0);

        assertThat(bereich.erreichteCp()).isEqualTo(16);          // 5 Start + 6 neu + 5 nachgetragen
        assertThat(bereich.bestandeneModule()).isEqualTo(2);      // neu + nachgetragen
        assertThat(bereich.fortschrittProzent()).isCloseTo(80.0, within(0.0001)); // 16 von 20
        assertThat(bereich.erfuellt()).isFalse();
    }

    @Test
    void bereichIstErfuelltErstMitCpUndMindestanzahl() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Modulbereich wahl = new Modulbereich("Wahlpflicht", 6);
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
        studiengang.addModulbereich(new Modulbereich("Sonstiges", 0));

        Statistik statistik = service.berechne(studiengang);

        assertThat(statistik.hatDaten()).isTrue();
        assertThat(statistik.bereiche().get(0).fortschrittProzent()).isEqualTo(100.0);
        assertThat(statistik.bereiche().get(0).erfuellt()).isTrue();
    }

    // ---------- Pflichtbereich: Module müssen ANGELEGT sein ----------

    /** Hilfsmethode: Studiengang mit einem Bereich; die Module sind angelegt, aber nicht abgeschlossen. */
    private BereichStatistik bereichMitModulen(boolean pflicht, int mindestCp, int startwert, int... modulCps) {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Modulbereich bereich = new Modulbereich("Grundlagen", mindestCp, pflicht);
        bereich.setErreichteCp(startwert);
        studiengang.addModulbereich(bereich);
        for (int i = 0; i < modulCps.length; i++) {
            Modul modul = new Modul("Modul " + i, modulCps[i], 1); // OFFEN: nur angelegt
            studiengang.addModul(modul);
            bereich.addModul(modul);
        }
        return service.berechne(studiengang).bereiche().get(0);
    }

    @Test
    void pflichtbereichMitFehlendenModulenHatEineWarnung() {
        // 10 + 8 CP als Module angelegt, 5 CP Startwert: angelegt = 23 von 30 CP.
        BereichStatistik bereich = bereichMitModulen(true, 30, 5, 10, 8);

        assertThat(bereich.angelegteCp()).isEqualTo(23);
        assertThat(bereich.pflichtbereich()).isTrue();
        assertThat(bereich.warnung()).isEqualTo("Pflichtbereich 'Grundlagen': Es sind erst 23 von 30 CP als "
                + "Module angelegt. Lege die fehlenden Module an (7 CP).");
    }

    @Test
    void pflichtbereichMitGenugAngelegtenCpHatKeineWarnung() {
        // Angelegt reicht, die Module müssen nicht bestanden sein.
        assertThat(bereichMitModulen(true, 30, 10, 10, 10).warnung()).isNull();
        // Startwert allein kann den Bereich füllen.
        assertThat(bereichMitModulen(true, 30, 30).warnung()).isNull();
    }

    @Test
    void wahlpflichtbereichHatNieEineWarnung() {
        BereichStatistik bereich = bereichMitModulen(false, 30, 0, 6);
        assertThat(bereich.angelegteCp()).isEqualTo(6);
        assertThat(bereich.warnung()).isNull();
    }
}
