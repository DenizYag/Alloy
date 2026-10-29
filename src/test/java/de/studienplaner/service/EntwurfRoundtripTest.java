package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Zustand der Abläufe als Text und zurück (rein, erfundene Daten): Lernplan mit allen Feldern, Import ohne Rohtext und ohne Namen. */
class EntwurfRoundtripTest {

    @Test
    void derLernplanEntwurfKommtMitAllenFeldernZurueck() {
        LernplanEntwurf e = new LernplanEntwurf(LocalDate.of(2027, 1, 25), Lernstufe.BOSS, new LernplanSemester.Wahl(3, "WiSe 2026/27"));
        e.setName("Mein Plan");
        e.setZielStufe(Lernstufe.NERD);
        e.setZiel(1L, Lernstufe.ROOKIE);
        e.setLernfrei(List.of(new LernfreieZeit.Zeitraum(LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 5)),
                new LernfreieZeit.Zeitraum(LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 1))));
        e.intensivVerlaengern();
        e.limitErhoehen();
        e.einheitVerlaengern();

        String text = EntwurfJson.schreiben(e.alsDaten());
        LernplanEntwurf zurueck = LernplanEntwurf.aus(EntwurfJson.lesen(text, LernplanEntwurf.Daten.class));

        assertThat(zurueck.veraendert(e)).isFalse();
        assertThat(zurueck.name()).isEqualTo("Mein Plan");
        assertThat(zurueck.semester()).isEqualTo(new LernplanSemester.Wahl(3, "WiSe 2026/27"));
        assertThat(zurueck.ziel(1L)).isEqualTo(Lernstufe.ROOKIE);
        assertThat(zurueck.ziel(2L)).isEqualTo(Lernstufe.NERD);
        assertThat(zurueck.lernfrei()).hasSize(2);
        assertThat(zurueck.zusatzWochen()).isEqualTo(2);
        assertThat(zurueck.zusatzLimitStunden()).isEqualTo(2);
        assertThat(zurueck.langeEinheit()).isTrue();
        assertThat(EntwurfJson.schreiben(zurueck.alsDaten())).as("gleicher Stand = gleicher Text").isEqualTo(text);
    }

    @Test
    void kaputteOderFalscheDatenSindUnlesbarUndKeinAbsturz() {
        assertThatThrownBy(() -> EntwurfJson.lesen("{kaputt", LernplanEntwurf.Daten.class)).isInstanceOf(EntwurfUnlesbar.class)
                .hasMessageContaining(EntwurfText.UNLESBAR);
        assertThatThrownBy(() -> EntwurfJson.lesen("null", LernplanEntwurf.Daten.class)).isInstanceOf(EntwurfUnlesbar.class);
        String falscheStufe = "{\"name\":\"x\",\"semesterNummer\":1,\"semesterText\":\"WiSe\",\"planStart\":\"2027-01-25\",\"zielStufe\":\"GIBT_ES_NICHT\"}";
        assertThatThrownBy(() -> LernplanEntwurf.aus(EntwurfJson.lesen(falscheStufe, LernplanEntwurf.Daten.class)))
                .isInstanceOf(EntwurfUnlesbar.class);
        String keinDatum = "{\"name\":\"x\",\"semesterNummer\":1,\"semesterText\":\"WiSe\",\"planStart\":\"gestern\",\"zielStufe\":\"BOSS\"}";
        assertThatThrownBy(() -> LernplanEntwurf.aus(EntwurfJson.lesen(keinDatum, LernplanEntwurf.Daten.class))).isInstanceOf(EntwurfUnlesbar.class);
    }

    private static ImportSitzung sitzung() {
        HandbuchErgebnis handbuch = HandbuchParser.lesen(List.of(HandbuchParserTest.TITELSEITE, HandbuchParserTest.seite(
                HandbuchParserTest.voll("XA-ONE", "Alpha Einführung", "Pflicht", "Keine", HandbuchParserTest.KLAUSUR, HandbuchParserTest.AUFWAND,
                        HandbuchParserTest.WINTER))));
        LeistungskontoErgebnis konto = LeistungskontoParser.lesen(LeistungskontoGanzeSeiteTest.seite(true, true, false));
        ImportSitzung s = new ImportSitzung();
        s.handbuch(true, ImportSitzung.Stand.FERTIG, handbuch);
        s.konto(true, ImportSitzung.Stand.FERTIG, konto);
        s.profil(new ProfilEingabe("Beispielkunde", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER, "Hans Muster"));
        s.zielWahl(ImportZiel.Art.NEUES_PROFIL, null, ImportZiel.Modus.ERGAENZEN);
        s.auswahl().bereichWaehlen(1, false);
        s.auswahl().wertungSetzen(0, Wertung.VIERFACH);
        s.auswahl().farbeSetzen(0, BereichsFarbe.ROSA);
        s.auswahl().kuerzelSetzen(2, "NEU-1");
        s.auswahl().ergebnisseUebernehmen(false);
        return s;
    }

    @Test
    void derImportEntwurfHatKeinenNamenKeinenRohtextUndKeineKopfzeile() {
        String text = EntwurfJson.schreiben(sitzung().entwurfDaten());

        // erfundener Personenname aus der Kopfzeile, Nutzername des Profils, Navigation, Kopf- und Fußzeilen der Seite: nichts davon steht drin
        assertThat(text).doesNotContain(LeistungskontoGanzeSeiteTest.PERSON).doesNotContain("Erika").doesNotContain("Hans Muster")
                .doesNotContain("Studienergebnisse").doesNotContain("Startseite").doesNotContain("SURFMAIL")
                .doesNotContain("Angerechnete Credits").doesNotContain("Moving average grade").doesNotContain("Zum Seitenanfang");
        // der ausgewertete Stand ist dagegen da
        assertThat(text).contains("Alpha Einführung").contains("Grundlagen Pflicht").contains("NEU-1").contains("VIERFACH");
    }

    @Test
    void derImportEntwurfKommtMitAllemZurueckUndStelltDieSitzungWiederHer() {
        ImportSitzung vorher = sitzung();
        String text = EntwurfJson.schreiben(vorher.entwurfDaten());

        ImportSitzung nachher = new ImportSitzung();
        nachher.wiederherstellen(EntwurfJson.lesen(text, ImportEntwurfDaten.class));

        assertThat(EntwurfJson.schreiben(nachher.entwurfDaten())).as("gleicher Stand = gleicher Text").isEqualTo(text);
        assertThat(nachher.handbuchStand()).isEqualTo(ImportSitzung.Stand.FERTIG);
        assertThat(nachher.kontoStand()).isEqualTo(ImportSitzung.Stand.FERTIG);
        assertThat(nachher.profil().nutzerName()).as("kein Nutzername im Entwurf").isNull();
        assertThat(nachher.profil().name()).isEqualTo("Beispielkunde");
        assertThat(nachher.auswahl().bereichGewaehlt(1)).isFalse();
        assertThat(nachher.auswahl().kuerzel(2, "x")).isEqualTo("NEU-1");
        assertThat(nachher.auswahl().ergebnisseUebernehmen()).isFalse();
        assertThat(nachher.auswahl().wertung(0, Wertung.NORMAL)).isEqualTo(Wertung.VIERFACH);
        assertThat(nachher.ziel()).isNotNull();
        assertThat(nachher.erreichbar(ImportSitzung.Schritt.ZIEL)).isTrue();
    }

    @Test
    void ohneGelesenesHandbuchGibtEsNichtsZuSpeichernUndKaputtesIstUnlesbar() {
        assertThat(new ImportSitzung().entwurfDaten()).isNull();
        assertThatThrownBy(() -> new ImportSitzung().wiederherstellen(new ImportEntwurfDaten(null, null, null, "NEUES_PROFIL", null, "ERGAENZEN", false,
                new ImportAuswahl().alsDaten()))).isInstanceOf(EntwurfUnlesbar.class);
        ImportEntwurfDaten falsch = new ImportEntwurfDaten(sitzung().handbuch(), null, null, "GIBT_ES_NICHT", null, "ERGAENZEN", false,
                new ImportAuswahl().alsDaten());
        assertThatThrownBy(() -> new ImportSitzung().wiederherstellen(falsch)).isInstanceOf(EntwurfUnlesbar.class);
    }

    @Test
    void dieZeitangabeSagtHeuteGesternOderVorTagen() {
        LocalDate heute = LocalDate.of(2027, 1, 25);
        assertThat(EntwurfText.zeit(heute, heute)).isEqualTo("heute");
        assertThat(EntwurfText.zeit(heute.minusDays(1), heute)).isEqualTo("gestern");
        assertThat(EntwurfText.zeit(heute.minusDays(3), heute)).isEqualTo("vor 3 Tagen");
        assertThat(EntwurfText.fortsetzenText("Lernplan WiSe 2026/27", 1, 3, heute.minusDays(1), heute))
                .isEqualTo("Lernplan WiSe 2026/27, Schritt 2 von 3, zuletzt bearbeitet gestern.");
    }
}
