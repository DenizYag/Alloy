package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Reine Rechnung des Prozentrangs, ohne Spring. */
class NotenspiegelTest {

    private static Map<String, Integer> werte(Object... paare) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < paare.length; i += 2) {
            m.put((String) paare[i], (Integer) paare[i + 1]);
        }
        return m;
    }

    @Test
    void beispielAusDerAufgabe() {
        // 10 mit 1,0 und 20 mit 1,3 von 200 Teilnehmern, eigene Note 1,3 -> 30/200 = 15 %
        Map<String, Integer> spiegel = werte("1,0", 10, "1,3", 20, "2,0", 170);
        Notenspiegel.Prozentrang rang = Notenspiegel.berechnen(spiegel, 1.3);
        assertThat(rang.prozent()).isEqualTo(15);
        assertThat(rang.teilnehmer()).isEqualTo(200);
        assertThat(rang.warnung()).isNull();
        assertThat(rang.satz()).isEqualTo("Unter den Bestandenen: Top 15 %\n"
                + "Von allen Teilnehmern warst du besser als 85 %");
    }

    @Test
    void rundetAuf() {
        // 1 von 3 = 33,33 % -> 34 %
        assertThat(Notenspiegel.berechnen(werte("1,0", 1, "2,0", 1, "3,0", 1), 1.0).prozent()).isEqualTo(34);
    }

    @Test
    void besteNoteErgibtKleinstenWert() {
        Map<String, Integer> spiegel = werte("1,0", 5, "1,3", 20, "2,0", 75);
        int beste = Notenspiegel.berechnen(spiegel, 1.0).prozent();
        int schlechtere = Notenspiegel.berechnen(spiegel, 2.0).prozent();
        assertThat(beste).isEqualTo(5);
        assertThat(beste).isLessThan(schlechtere);
        assertThat(schlechtere).isEqualTo(100);
    }

    @Test
    void gleichOderBesserZaehltMit() {
        // Eigene Note 2,0: 1,0 + 1,3 + 2,0 zählen, 3,0 nicht.
        Map<String, Integer> spiegel = werte("1,0", 1, "1,3", 1, "2,0", 2, "3,0", 6);
        assertThat(Notenspiegel.berechnen(spiegel, 2.0).prozent()).isEqualTo(40);
    }

    @Test
    void note5UndBergebenKeinenProzentrang() {
        Map<String, Integer> spiegel = werte("1,0", 10, "5,0", 10);
        assertThat(Notenspiegel.berechnen(spiegel, 5.0).prozent()).isNull();
        Notenspiegel.Prozentrang b = Notenspiegel.berechnen(spiegel, null);
        assertThat(b.prozent()).isNull();
        assertThat(b.hinweis()).isEqualTo("Kein Prozentrang für diese Note");
        assertThat(b.satz()).isEqualTo("Kein Prozentrang für diese Note");
        assertThat(b.teilnehmer()).isEqualTo(20);
    }

    @Test
    void summeNullKeinProzentrang() {
        Notenspiegel.Prozentrang rang = Notenspiegel.berechnen(werte(), 2.0);
        assertThat(rang.prozent()).isNull();
        assertThat(rang.teilnehmer()).isZero();
        assertThat(rang.hinweis()).isNotNull();
    }

    @Test
    void eigeneNoteOhneEintraegeWarnt() {
        Notenspiegel.Prozentrang rang = Notenspiegel.berechnen(werte("1,0", 4, "3,0", 6), 2.0);
        assertThat(rang.warnung()).isEqualTo("In deinem Notenspiegel hat deine Note keine Einträge.");
        // Der Prozentrang wird trotzdem berechnet (4 von 10 sind besser).
        assertThat(rang.prozent()).isEqualTo(40);
    }

    @Test
    void leereWerteZaehlenAlsNull() {
        Map<String, Integer> spiegel = werte("1,0", 2, "1,3", null, "2,0", 2);
        assertThat(Notenspiegel.teilnehmer(spiegel)).isEqualTo(4);
        assertThat(Notenspiegel.zahl("")).isZero();
        assertThat(Notenspiegel.zahl(null)).isZero();
        assertThat(Notenspiegel.zahl(" 12 ")).isEqualTo(12);
        assertThat(Notenspiegel.berechnen(spiegel, 2.0).prozent()).isEqualTo(100);
    }

    @Test
    void bestehensquoteRundetHalfUp() {
        // 1 von 3 durchgefallen: 2/3 = 66,67 % -> 67 %
        assertThat(Notenspiegel.bestehensquote(werte("2,0", 2, "5,0", 1))).isEqualTo(67);
        // 1 von 8 durchgefallen: 87,5 % -> 88 % (HALF_UP)
        assertThat(Notenspiegel.bestehensquote(werte("2,0", 7, "5,0", 1))).isEqualTo(88);
        assertThat(Notenspiegel.bestehensquote(werte("2,0", 10))).isEqualTo(100);
    }

    @Test
    void durchschnittSchneidetAbUndLaesstDieFuenfWeg() {
        // (1,0 + 1,7 + 1,7) / 3 = 1,4666... -> 1,46 (abgeschnitten, nicht gerundet)
        assertThat(Notenspiegel.durchschnitt(werte("1,0", 1, "1,7", 2))).isEqualByComparingTo("1.46");
        // Die 5,0 zählt nicht mit.
        assertThat(Notenspiegel.durchschnitt(werte("2,0", 2, "5,0", 100))).isEqualByComparingTo("2.00");
    }

    @Test
    void quoteDerDurchgefallenenWirdAufgerundet() {
        // 1 von 3 = 33,33 % -> 34 %
        assertThat(Notenspiegel.prozentrangNichtBestanden(werte("2,0", 2, "5,0", 1))).isEqualTo(34);
        assertThat(Notenspiegel.prozentrangNichtBestanden(werte("2,0", 10))).isEqualTo(0);
    }

    @Test
    void nurFuenfImSpiegel() {
        Map<String, Integer> nurFuenf = werte("5,0", 10);
        assertThat(Notenspiegel.durchschnitt(nurFuenf)).isNull();
        assertThat(Notenspiegel.bestehensquote(nurFuenf)).isEqualTo(0);
        assertThat(Notenspiegel.prozentrangNichtBestanden(nurFuenf)).isEqualTo(100);
        assertThat(Notenspiegel.teilnehmer(nurFuenf)).isEqualTo(10);
    }

    @Test
    void durchschnittAlleEnthaeltDieFuenf() {
        // (1,0 + 2,0 + 5,0) / 3 = 2,666... -> 2,66 (abgeschnitten)
        assertThat(Notenspiegel.durchschnittAlle(werte("1,0", 1, "2,0", 1, "5,0", 1))).isEqualByComparingTo("2.66");
        // Nur bestandene Noten: (1,0 + 2,0) / 2 = 1,50
        assertThat(Notenspiegel.durchschnitt(werte("1,0", 1, "2,0", 1, "5,0", 1))).isEqualByComparingTo("1.50");
        assertThat(Notenspiegel.durchschnittAlle(werte("5,0", 4))).isEqualByComparingTo("5.00");
        assertThat(Notenspiegel.durchschnittAlle(werte())).isNull();
    }

    @Test
    void besserAlsProzentWirdAbgerundet() {
        // Schlechter als 2,0: 3,0 (3) und 5,0 (1) = 4 von 7 -> 57,14 % -> 57
        Map<String, Integer> spiegel = werte("1,0", 1, "2,0", 2, "3,0", 3, "5,0", 1);
        assertThat(Notenspiegel.besserAlsProzent(spiegel, 2.0)).isEqualTo(57);
        assertThat(Notenspiegel.besserAlsProzent(spiegel, 1.0)).isEqualTo(85); // 6 von 7 = 85,7 -> 85
        assertThat(Notenspiegel.besserAlsProzent(spiegel, 5.0)).isEqualTo(0);
        assertThat(Notenspiegel.besserAlsProzent(spiegel, null)).isNull();
    }

    @Test
    void topProzentBeziehtSichNurAufBestandene() {
        // 40 Bestandene, 12 davon mit 2,0 oder besser -> 30 %. Die 10 Durchgefallenen (5,0) zählen nicht mit.
        Map<String, Integer> spiegel = werte("1,0", 2, "1,7", 4, "2,0", 6, "3,0", 28, "5,0", 10);
        Notenspiegel.Prozentrang rang = Notenspiegel.berechnen(spiegel, 2.0);
        assertThat(rang.prozent()).isEqualTo(30);
        // Besser als: schlechter sind 28 + 10 (inklusive 5,0) von 50 Teilnehmern = 76 %
        assertThat(rang.besserAlsProzent()).isEqualTo(76);
        assertThat(rang.topZeile()).isEqualTo("Unter den Bestandenen: Top 30 %");
        assertThat(rang.besserZeile()).isEqualTo("Von allen Teilnehmern warst du besser als 76 %");
    }

    @Test
    void formelpruefungMitBeispiel37Teilnehmer() {
        // 37 Teilnehmer, 26 bestanden, eigene Note 2,7: 14 Bestandene mit 2,7 oder besser, 12 Bestandene mit
        // schlechterer Note, 11 Durchgefallene.
        Map<String, Integer> spiegel = werte("1,0", 4, "2,0", 5, "2,7", 5, "3,0", 7, "3,7", 5, "5,0", 11);
        assertThat(Notenspiegel.teilnehmer(spiegel)).isEqualTo(37);
        assertThat(Notenspiegel.bestanden(spiegel)).isEqualTo(26);
        Notenspiegel.Prozentrang rang = Notenspiegel.berechnen(spiegel, 2.7);
        // Top: 14 von 26 Bestandenen = 53,85 % -> aufgerundet 54
        assertThat(rang.prozent()).isEqualTo(54);
        // Besser als: (12 schlechtere Bestandene + 11 Durchgefallene) von 37 = 62,16 % -> abgerundet 62
        assertThat(rang.besserAlsProzent()).isEqualTo(62);
        // Die beiden Werte zählen verschiedene Mengen und sind deshalb im Normalfall verschieden.
        assertThat(rang.prozent()).isNotEqualTo(rang.besserAlsProzent());
    }

    @Test
    void keineBestandenenKeineTopAngabe() {
        Notenspiegel.Prozentrang rang = Notenspiegel.berechnen(werte("5,0", 12), 2.0);
        assertThat(rang.prozent()).isNull();
        assertThat(rang.besserAlsProzent()).isNull();
        assertThat(rang.hinweis()).contains("keine Bestandenen");
    }

    @Test
    void anteileBestandenUndDurchgefallenHalfUp() {
        // 1 von 8 durchgefallen: 12,5 % -> 13 %, bestanden 87,5 % -> 88 %
        Map<String, Integer> spiegel = werte("2,0", 7, "5,0", 1);
        assertThat(Notenspiegel.bestandenProzent(spiegel)).isEqualTo(88);
        assertThat(Notenspiegel.durchgefallenProzent(spiegel)).isEqualTo(13);
        assertThat(Notenspiegel.bestanden(spiegel)).isEqualTo(7);
        assertThat(Notenspiegel.durchgefallen(spiegel)).isEqualTo(1);
        assertThat(Notenspiegel.durchgefallenProzent(werte())).isNull();
    }

    @Test
    void leererSpiegelZaehltNicht() {
        Map<String, Integer> leer = werte("1,0", null, "2,0", null);
        assertThat(Notenspiegel.teilnehmer(leer)).isZero();
        Notenspiegel.Prozentrang rang = Notenspiegel.berechnen(leer, 2.0);
        assertThat(rang.prozent()).isNull();
        assertThat(rang.warnung()).isNull();
        assertThat(rang.teilnehmer()).isZero();
    }

    @Test
    void summeNullHatKeineStatistik() {
        assertThat(Notenspiegel.bestehensquote(werte())).isNull();
        assertThat(Notenspiegel.prozentrangNichtBestanden(werte())).isNull();
        assertThat(Notenspiegel.durchschnitt(werte())).isNull();
        assertThat(Notenspiegel.teilnehmer(werte())).isZero();
    }

    @Test
    void negativeZahlUndZeichenWerdenAbgelehnt() {
        assertThatThrownBy(() -> Notenspiegel.zahl("-3")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Notenspiegel.zahl("12a")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Notenspiegel.zahl("1,5")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Notenspiegel.zahl("123456")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("5 Stellen");
        assertThat(Notenspiegel.zahl("99999")).isEqualTo(99999);
    }
}
