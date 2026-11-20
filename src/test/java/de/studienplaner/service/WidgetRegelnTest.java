package de.studienplaner.service;

import de.studienplaner.service.WidgetRegeln.Eintrag;
import de.studienplaner.service.WidgetRegeln.Inhalt;
import de.studienplaner.service.WidgetRegeln.Rechteck;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WidgetRegelnTest {

    @Test
    void minimierenGehtNurMitTrayUndOptionInDenTray() {
        assertThat(WidgetRegeln.minimieren(true, true)).isEqualTo(WidgetRegeln.Minimieren.TRAY);
        assertThat(WidgetRegeln.minimieren(false, true)).as("kein Tray: normal").isEqualTo(WidgetRegeln.Minimieren.NORMAL);
        assertThat(WidgetRegeln.minimieren(true, false)).as("Option aus: normal").isEqualTo(WidgetRegeln.Minimieren.NORMAL);
    }

    @Test
    void inhalteLesenSchreibenUndVerschieben() {
        // „KLAUSUR“ gibt es seit 18.11.2026 nicht mehr: ein alter gespeicherter Wert fällt weg wie jeder unbekannte
        List<Eintrag> liste = WidgetRegeln.lesen("TODOS,-HEUTE,UNBEKANNT,KLAUSUR,TODOS");
        assertThat(liste).extracting(Eintrag::inhalt).containsExactly(Inhalt.TODOS, Inhalt.HEUTE, Inhalt.TIMER, Inhalt.FORTSCHRITT);
        assertThat(liste.get(1).an()).isFalse();
        assertThat(WidgetRegeln.lesen(WidgetRegeln.schreiben(liste))).isEqualTo(liste);
        assertThat(WidgetRegeln.verschieben(liste, 1, -1)).extracting(Eintrag::inhalt).startsWith(Inhalt.HEUTE, Inhalt.TODOS);
        assertThat(WidgetRegeln.verschieben(liste, 0, -1)).isEqualTo(liste);
        assertThat(WidgetRegeln.lesen(null)).hasSize(Inhalt.values().length).allMatch(Eintrag::an);
    }

    @Test
    void ausgeschalteteBereicheVerschwindenAusDemWidget() {
        List<Eintrag> liste = WidgetRegeln.lesen(null);
        assertThat(WidgetRegeln.sichtbar(liste, z -> z != Navigationsziel.LERN_TIMER && z != Navigationsziel.NOTIZEN))
                .containsExactly(Inhalt.HEUTE, Inhalt.FORTSCHRITT);
    }

    @Test
    void einWidgetAusserhalbKommtObenRechtsZurueck() {
        List<Rechteck> bildschirme = List.of(new Rechteck(0, 0, 1920, 1040));
        Rechteck drin = new Rechteck(100, 100, 260, 300);
        assertThat(WidgetRegeln.zurueckholen(drin, bildschirme)).isEqualTo(drin);
        Rechteck weg = new Rechteck(2500, 100, 260, 300); // zweiter Monitor abgesteckt
        assertThat(WidgetRegeln.zurueckholen(weg, bildschirme)).isEqualTo(new Rechteck(1920 - 260 - 16, 16, 260, 300));
        Rechteck knapp = new Rechteck(1900, 100, 260, 300); // nur 20 px sichtbar
        assertThat(WidgetRegeln.zurueckholen(knapp, bildschirme).x()).isEqualTo(1644);
        assertThat(WidgetRegeln.position(WidgetRegeln.position(12.4, 30))).containsExactly(12, 30);
        assertThat(WidgetRegeln.position("x")).isNull();
    }

    @Test
    void ziehenLegtVorDenZielinhaltUndEinstellbarZeigtNurSichtbareBereiche() {
        List<WidgetRegeln.Eintrag> l = WidgetRegeln.lesen("TIMER,HEUTE,-TODOS,FORTSCHRITT");
        List<WidgetRegeln.Eintrag> neu = WidgetRegeln.verschieben(l, WidgetRegeln.Inhalt.FORTSCHRITT, WidgetRegeln.Inhalt.HEUTE);
        assertThat(WidgetRegeln.schreiben(neu)).isEqualTo("TIMER,FORTSCHRITT,HEUTE,-TODOS");
        assertThat(WidgetRegeln.schreiben(WidgetRegeln.verschieben(l, WidgetRegeln.Inhalt.TIMER, null))).isEqualTo("HEUTE,-TODOS,FORTSCHRITT,TIMER");
        assertThat(WidgetRegeln.verschieben(l, WidgetRegeln.Inhalt.HEUTE, WidgetRegeln.Inhalt.HEUTE)).isEqualTo(l);
        // Produktivität aus: Timer und To-dos stehen nicht in den Einstellungen, behalten aber ihren Platz in der gespeicherten Liste
        List<WidgetRegeln.Eintrag> einstellbar = WidgetRegeln.einstellbar(l, z -> z != Navigationsziel.NOTIZEN && z != Navigationsziel.LERN_TIMER);
        assertThat(einstellbar).extracting(WidgetRegeln.Eintrag::inhalt).containsExactly(WidgetRegeln.Inhalt.HEUTE,
                WidgetRegeln.Inhalt.FORTSCHRITT);
    }
}
