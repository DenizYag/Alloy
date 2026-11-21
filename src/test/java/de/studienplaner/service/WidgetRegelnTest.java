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

    // Runde 9 (7b, Anforderung geändert): das Widget zeigt nur noch den Timer; alte gespeicherte Werte (Heute, To-dos, Lernfortschritt,
    // Klausur) fallen beim Lesen weg wie jeder unbekannte, nichts in der Datenbank wird gelöscht
    @Test
    void inhalteLesenSchreibenUndVerschieben() {
        List<Eintrag> liste = WidgetRegeln.lesen("TODOS,-HEUTE,UNBEKANNT,KLAUSUR,FORTSCHRITT");
        assertThat(liste).extracting(Eintrag::inhalt).containsExactly(Inhalt.TIMER);
        assertThat(WidgetRegeln.lesen("-TIMER,HEUTE").get(0).an()).isFalse();
        assertThat(WidgetRegeln.lesen(WidgetRegeln.schreiben(liste))).isEqualTo(liste);
        assertThat(WidgetRegeln.lesen(null)).hasSize(Inhalt.values().length).allMatch(Eintrag::an);
    }

    @Test
    void ausgeschalteteBereicheVerschwindenAusDemWidget() {
        List<Eintrag> liste = WidgetRegeln.lesen(null);
        assertThat(WidgetRegeln.sichtbar(liste, z -> z != Navigationsziel.LERN_TIMER)).isEmpty();
        assertThat(WidgetRegeln.sichtbar(liste, z -> true)).containsExactly(Inhalt.TIMER);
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
        List<WidgetRegeln.Eintrag> l = WidgetRegeln.lesen("TIMER");
        assertThat(WidgetRegeln.verschieben(l, WidgetRegeln.Inhalt.TIMER, WidgetRegeln.Inhalt.TIMER)).isEqualTo(l);
        // Produktivität aus: der Timer steht nicht in den Einstellungen, behält aber seinen Platz in der gespeicherten Liste
        assertThat(WidgetRegeln.einstellbar(l, z -> z != Navigationsziel.LERN_TIMER)).isEmpty();
    }
}
