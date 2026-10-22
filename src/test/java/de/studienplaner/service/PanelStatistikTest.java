package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Zahlen und Texte der rechten Felder (Modulbereiche, Module): rein, ohne Datenbank. */
class PanelStatistikTest {

    private final StatistikService service = new StatistikService(null);

    private static Modul modul(String name, int cp, Double note) {
        Modul modul = new Modul(name, cp, 1);
        if (note != null) {
            Versuch versuch = new Versuch(1);
            versuch.setErgebnis(Versuchsergebnis.BESTANDEN);
            versuch.setNote(note);
            modul.addVersuch(versuch);
        }
        return modul;
    }

    private static void zuordnen(Studiengang profil, Modulbereich bereich, Modul... module) {
        for (Modul modul : module) {
            profil.addModul(modul);
            bereich.addModul(modul);
        }
    }

    private BereichStatistik bereich(Studiengang profil) {
        return service.berechne(profil).bereiche().get(0);
    }

    @Test
    void bereichMitModulenZaehltAnzahlUndCp() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        Modulbereich bereich = new Modulbereich("Pflicht", 30);
        profil.addModulbereich(bereich);
        zuordnen(profil, bereich, modul("A", 6, 1.0), modul("B", 3, 4.0), modul("C", 9, null));

        BereichStatistik s = bereich(profil);
        assertThat(s.anzahlModule()).isEqualTo(3);
        assertThat(s.lpModule()).isEqualTo(18);
        assertThat(s.modulCp()).isEqualTo(9);                  // bestanden
        assertThat(s.lpModule() - s.modulCp()).isEqualTo(9);   // offen
        assertThat(s.notenschnitt()).isEqualTo(new BigDecimal("2.00")); // (6 * 1,0 + 3 * 4,0) / 9
    }

    @Test
    void leererBereichHatNullUndKeinenSchnitt() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        profil.addModulbereich(new Modulbereich("Leer", 12));

        BereichStatistik s = bereich(profil);
        assertThat(s.anzahlModule()).isZero();
        assertThat(s.lpModule()).isZero();
        assertThat(s.notenschnitt()).isNull();
        assertThat(s.wertung()).isNull();
    }

    @Test
    void bereichsSchnittBrauchtEineNote() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        Modulbereich bereich = new Modulbereich("Pflicht", 30);
        profil.addModulbereich(bereich);
        zuordnen(profil, bereich, modul("Offen", 6, null), modul("B", 6, null));
        // Bestanden ohne Note ("B") zählt zu den CP, nicht zum Schnitt.
        Versuch b = new Versuch(1);
        b.setErgebnis(Versuchsergebnis.BESTANDEN);
        bereich.getModule().get(1).addVersuch(b);

        BereichStatistik s = bereich(profil);
        assertThat(s.modulCp()).isEqualTo(6);
        assertThat(s.notenschnitt()).isNull();
    }

    @Test
    void bereichZeigtSeineWertung() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        Modulbereich bereich = new Modulbereich("Proseminar", 3);
        bereich.setWertung(Wertung.OHNE);
        profil.addModulbereich(bereich);
        assertThat(bereich(profil).wertung()).isEqualTo(Wertung.OHNE);
    }

    @Test
    void modulUebersichtMitGesamtnoteAusDerNotenrechnung() {
        Studiengang profil = new Studiengang("WI", 180, 6);
        profil.addModul(modul("A", 6, 1.0));
        Modul proseminar = modul("Proseminar", 3, 4.0);
        proseminar.setWertung(Wertung.OHNE);
        profil.addModul(proseminar);
        profil.addModul(modul("Offen", 9, null));

        ModulUebersicht u = service.modulUebersicht(profil);
        assertThat(u.anzahl()).isEqualTo(3);
        assertThat(u.lpBestanden()).isEqualTo(9);
        assertThat(u.lpOffen()).isEqualTo(9);
        assertThat(u.gesamtnote()).isEqualTo(new BigDecimal("1.00")); // Proseminar zählt nicht
    }

    @Test
    void modulUebersichtOhneModule() {
        ModulUebersicht u = service.modulUebersicht(new Studiengang("WI", 180, 6));
        assertThat(u.anzahl()).isZero();
        assertThat(u.gesamtnote()).isNull();
    }

    @Test
    void wertungTexteGeerbtEigeneUndNichtGesetzt() {
        assertThat(PanelTexte.wertungBereich(null)).isEqualTo("Nicht gesetzt, zählt normal");
        assertThat(PanelTexte.wertungBereich(Wertung.VIERFACH)).isEqualTo("Zählt vierfach");
        assertThat(PanelTexte.wertungModul(null, Wertung.OHNE, true)).isEqualTo("Zählt nicht (vom Bereich)");
        assertThat(PanelTexte.wertungModul(Wertung.VIERFACH, Wertung.VIERFACH, true)).isEqualTo("Zählt vierfach (eigene)");
        assertThat(PanelTexte.wertungModul(null, Wertung.NORMAL, false)).isEqualTo("Nicht gesetzt, zählt normal");
    }

    @Test
    void zahlenTexte() {
        assertThat(PanelTexte.cp(6)).isEqualTo("6 CP");
        assertThat(PanelTexte.durchschnitt(new BigDecimal("2.1"))).isEqualTo("Ø 2,10");
        assertThat(PanelTexte.durchschnitt(null)).isEqualTo("–");
        assertThat(PanelTexte.versuche(1, 4)).isEqualTo("1 von 4");
        assertThat(PanelTexte.module(1)).isEqualTo("1 Modul");
        assertThat(PanelTexte.module(3)).isEqualTo("3 Module");
    }
}
