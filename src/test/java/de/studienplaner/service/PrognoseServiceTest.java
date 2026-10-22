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

/** Reine Unit-Tests ohne Datenbank: die Wertung eines Moduls und die Daten der Prognose. */
class PrognoseServiceTest {

    private final PrognoseService service = new PrognoseService(null);

    private static Modul bestanden(String name, int cp, Double note) {
        Modul modul = new Modul(name, cp, 1);
        Versuch versuch = new Versuch(1);
        versuch.setErgebnis(Versuchsergebnis.BESTANDEN);
        versuch.setNote(note);
        modul.addVersuch(versuch);
        return modul;
    }

    private static Studiengang profil() {
        return new Studiengang("Wirtschaftsinformatik", 180, 6);
    }

    @Test
    void modulUeberschreibtDenBereich() {
        Modulbereich bereich = new Modulbereich("Pflicht", 12);
        bereich.setWertung(Wertung.OHNE);
        Modul erbt = new Modul("Erbt", 3, 1);
        Modul eigen = new Modul("Eigen", 12, 1);
        eigen.setWertung(Wertung.VIERFACH);
        bereich.addModul(erbt);
        bereich.addModul(eigen);

        assertThat(erbt.getWirksameWertung()).isEqualTo(Wertung.OHNE);
        assertThat(eigen.getWirksameWertung()).isEqualTo(Wertung.VIERFACH);
        assertThat(erbt.isWertungGesetzt()).isTrue();
    }

    @Test
    void nichtGesetztZaehltNormalUndWirdGemeldet() {
        Studiengang profil = profil();
        profil.addModul(bestanden("Ohne Angabe", 6, 2.0));

        Modul modul = profil.getModule().get(0);
        assertThat(modul.getWirksameWertung()).isEqualTo(Wertung.NORMAL);
        assertThat(modul.isWertungGesetzt()).isFalse();

        PrognoseDaten daten = service.berechne(profil);
        assertThat(daten.bestanden().get(0).faktor()).isEqualTo(1);
        assertThat(daten.ohneWertungNamen()).containsExactly("Ohne Angabe");
    }

    @Test
    void gesetzteWertungWirdNichtGemeldet() {
        Modulbereich bereich = new Modulbereich("Pflicht", 6);
        bereich.setWertung(Wertung.NORMAL);
        Studiengang profil = profil();
        Modul modul = bestanden("A", 6, 2.0);
        profil.addModulbereich(bereich);
        profil.addModul(modul);
        bereich.addModul(modul);

        assertThat(service.berechne(profil).ohneWertungNamen()).isEmpty();
    }

    @Test
    void offeneModuleOhneWertungImRestFehlenUndLpWerdenSummiert() {
        Modulbereich ohne = new Modulbereich("Proseminar", 3);
        ohne.setWertung(Wertung.OHNE);
        Studiengang profil = profil();
        profil.addModulbereich(ohne);
        Modul proseminar = new Modul("Proseminar", 3, 1);
        Modul offen = new Modul("Offen", 6, 2);
        offen.setWertung(Wertung.NORMAL);
        Modul arbeit = bestanden("Arbeit", 12, 1.3);
        arbeit.setWertung(Wertung.VIERFACH);
        profil.addModul(proseminar);
        profil.addModul(offen);
        profil.addModul(arbeit);
        ohne.addModul(proseminar);

        PrognoseDaten daten = service.berechne(profil);
        assertThat(daten.offen()).extracting(PrognoseDaten.OffenesModul::name).containsExactly("Offen");
        assertThat(daten.lpOhne()).isEqualTo(3);
        assertThat(daten.lpNormal()).isEqualTo(6);
        assertThat(daten.lpVierfach()).isEqualTo(12);
        assertThat(Notenrechnung.gewichtssumme(daten.bestanden())).isEqualTo(48);
    }

    @Test
    void proseminarOhneWirkungAufDieGesamtnote() {
        Studiengang profil = profil();
        Modul normal = bestanden("A", 6, 2.0);
        Modul proseminar = bestanden("Proseminar", 3, 4.0);
        proseminar.setWertung(Wertung.OHNE);
        profil.addModul(normal);
        profil.addModul(proseminar);

        BigDecimal note = Notenrechnung.gesamtnote(service.berechne(profil).bestanden()).orElseThrow();
        assertThat(note).isEqualTo(new BigDecimal("2.00"));
    }

    @Test
    void hinweiseFuerFehlendeCpUndStartwert() {
        Studiengang profil = profil();
        profil.setErreichteCp(30);
        profil.addModul(bestanden("A", 6, 2.0));

        PrognoseDaten daten = service.berechne(profil);
        assertThat(daten.hinweise()).contains(PrognoseText.fehlendeCp(144), PrognoseText.startwert(30));
    }

    @Test
    void statistikUndPrognoseZeigenDieselbeGesamtnote() {
        Studiengang profil = profil();
        profil.addModul(bestanden("A", 6, 1.1599999999995));
        Modul arbeit = bestanden("Arbeit", 12, 4.0);
        arbeit.setWertung(Wertung.OHNE);
        profil.addModul(arbeit);

        BigDecimal statistik = new StatistikService(null).berechne(profil).notenschnitt();
        BigDecimal prognose = Notenrechnung.gesamtnote(service.berechne(profil).bestanden()).orElseThrow();
        assertThat(statistik).isEqualTo(new BigDecimal("1.15")).isEqualTo(prognose);
        assertThat(Notenrechnung.stufe(statistik)).isEqualTo(new BigDecimal("1.0"));
    }

    // ---------- Zielrechner und Was-wäre-wenn ----------

    private static PrognoseDaten.OffenesModul offen(long id, int cp, int faktor) {
        return new PrognoseDaten.OffenesModul(id, "M" + id, cp, faktor, 1, true, faktor == 4 ? Wertung.VIERFACH : Wertung.NORMAL);
    }

    private static PrognoseDaten daten(java.util.List<Notenrechnung.Eintrag> bestanden, PrognoseDaten.OffenesModul... offen) {
        return new PrognoseDaten(bestanden, java.util.List.of(offen), 0, 0, 0, java.util.List.of(), java.util.List.of());
    }

    private static BigDecimal bd(String text) {
        return new BigDecimal(text);
    }

    @Test
    void zielrechnerUeberDenService() {
        PrognoseDaten d = daten(java.util.List.of(new Notenrechnung.Eintrag(bd("2.0"), 100, 1)), offen(1, 100, 1));
        Notenrechnung.Ziel ziel = service.ziel(d, bd("2.0"));
        assertThat(ziel.art()).isEqualTo(Notenrechnung.Art.ERREICHBAR);
        assertThat(ziel.maxRestSchnitt()).isEqualTo(bd("2.31"));
    }

    @Test
    void wasWaereWennOhneAnnahmenIstDieAktuelleNote() {
        PrognoseDaten d = daten(java.util.List.of(new Notenrechnung.Eintrag(bd("2.0"), 6, 1)), offen(1, 6, 1));
        PrognoseService.WasWaereWenn e = service.wasWaereWenn(d, java.util.Map.of());
        assertThat(e.annahmen()).isZero();
        assertThat(e.neu()).isEqualTo(e.aktuell()).contains(bd("2.00"));
    }

    @Test
    void annahmenVeraendernDieNoteUndZuruecksetzenGibtDieAusgangswerte() {
        PrognoseDaten d = daten(java.util.List.of(new Notenrechnung.Eintrag(bd("2.0"), 6, 1)), offen(1, 6, 1), offen(2, 12, 4));
        java.util.Map<Long, BigDecimal> annahmen = new java.util.HashMap<>();
        annahmen.put(1L, bd("1.0"));
        PrognoseService.WasWaereWenn mit = service.wasWaereWenn(d, annahmen);
        assertThat(mit.annahmen()).isEqualTo(1);
        assertThat(mit.neu()).contains(bd("1.50"));   // (2,0 * 6 + 1,0 * 6) / 12
        annahmen.put(2L, bd("4.0"));
        assertThat(service.wasWaereWenn(d, annahmen).neu()).contains(bd("3.50")); // (12 + 6 + 4,0 * 48) / 60
        annahmen.clear();                              // Zurücksetzen
        assertThat(service.wasWaereWenn(d, annahmen).neu()).isEqualTo(service.wasWaereWenn(d, annahmen).aktuell());
    }

    @Test
    void eineAnnahmeErsetztNieEineEchteNote() {
        PrognoseDaten d = daten(java.util.List.of(new Notenrechnung.Eintrag(bd("2.0"), 6, 1)), offen(1, 6, 1));
        // Id 99 ist kein offenes Modul (z. B. ein bestandenes): Die Annahme zählt nicht.
        PrognoseService.WasWaereWenn e = service.wasWaereWenn(d, java.util.Map.of(99L, bd("4.0")));
        assertThat(e.annahmen()).isZero();
        assertThat(e.neu()).contains(bd("2.00"));
    }

    @Test
    void annahmeAusserhalbVonEinsBisVierWirdAbgelehnt() {
        PrognoseDaten d = daten(java.util.List.of(), offen(1, 6, 1));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.wasWaereWenn(d, java.util.Map.of(1L, bd("5.0"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void wasWaereWennOhneBisherigeNote() {
        PrognoseDaten d = daten(java.util.List.of(), offen(1, 6, 1));
        PrognoseService.WasWaereWenn e = service.wasWaereWenn(d, java.util.Map.of(1L, bd("1.7")));
        assertThat(e.aktuell()).isEmpty();
        assertThat(e.neu()).contains(bd("1.70"));
    }

    @Test
    void wertungenGruppiertNachBereichMitWirksamemWert() {
        Studiengang profil = profil();
        Modulbereich bereich = new Modulbereich("Pflicht", 12);
        bereich.setWertung(Wertung.VIERFACH);
        profil.addModulbereich(bereich);
        Modul erbt = new Modul("Erbt", 6, 1);
        Modul eigen = new Modul("Eigen", 6, 1);
        eigen.setWertung(Wertung.OHNE);
        Modul lose = new Modul("Lose", 3, 1);
        profil.addModul(erbt);
        profil.addModul(eigen);
        profil.addModul(lose);
        bereich.addModul(erbt);
        bereich.addModul(eigen);

        java.util.List<PrognoseService.WertungsGruppe> gruppen = service.wertungen(profil);
        assertThat(gruppen).extracting(PrognoseService.WertungsGruppe::name)
                .containsExactly("Pflicht", PrognoseText.OHNE_BEREICH);
        PrognoseService.WertungsGruppe pflicht = gruppen.get(0);
        assertThat(pflicht.wirksamVomBereich()).isEqualTo(Wertung.VIERFACH);
        assertThat(pflicht.module()).extracting(PrognoseService.WertungsModul::name).containsExactly("Eigen", "Erbt");
        assertThat(pflicht.module().get(0).eigene()).isEqualTo(Wertung.OHNE);
        assertThat(pflicht.module().get(1).eigene()).isNull();                      // "Wie der Bereich"
        assertThat(pflicht.module().get(1).wirksam()).isEqualTo(Wertung.VIERFACH);  // geerbt
        assertThat(gruppen.get(1).bereichId()).isNull();
        assertThat(gruppen.get(1).wirksamVomBereich()).isEqualTo(Wertung.NORMAL);
    }

    @Test
    void ohneModuleOhneBereichGibtEsKeineGruppeOhneBereich() {
        Studiengang profil = profil();
        profil.addModulbereich(new Modulbereich("Leer", 6));
        assertThat(service.wertungen(profil)).hasSize(1);
    }
}
