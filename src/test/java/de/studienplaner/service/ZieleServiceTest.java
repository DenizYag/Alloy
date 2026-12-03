package de.studienplaner.service;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;
import de.studienplaner.model.ZielArt;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runde 15: Dienst-Methoden von Gewohnheiten, Zielen und Tagesreflexion (dieselben wie die Oberfläche), Heute Fr 13.11.2026. Die Profil-Nummer
 * ist keine Verknüpfung, die Zeilen sind erfunden.
 */
@DataJpaTest
@Import({ZieleService.class, ProduktivServiceTest.Uhr.class})
class ZieleServiceTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 13);
    private static final Long PROFIL = 4711L;

    @Autowired
    private ZieleService dienst;

    @MockitoBean
    private LernplanService lernplan;

    @Test
    void gewohnheitenAmTagZeigtFaelligUndErledigtUndNachtragenRechnetSerieNeu() {
        Long taeglich = dienst.gewohnheitSpeichern(PROFIL, null, "Lesen", List.of(DayOfWeek.values()));
        Long montags = dienst.gewohnheitSpeichern(PROFIL, null, "Sport", List.of(DayOfWeek.MONDAY));
        LocalDate gestern = HEUTE.minusDays(1);
        LocalDate montag = LocalDate.of(2026, 11, 9);

        assertThat(dienst.gewohnheitenAm(PROFIL, gestern)).extracting(ZieleService.TagesZeile::faellig).containsExactly(true, false);
        assertThat(dienst.gewohnheitenAm(PROFIL, montag)).extracting(ZieleService.TagesZeile::faellig).containsExactly(true, true);

        dienst.abhaken(taeglich, HEUTE, true);
        dienst.abhaken(taeglich, gestern, true); // nachtragen
        assertThat(dienst.gewohnheitenAm(PROFIL, gestern)).extracting(ZieleService.TagesZeile::erledigt).containsExactly(true, false);
        assertThat(dienst.gewohnheiten(PROFIL).get(0).serie()).isEqualTo(2);

        dienst.abhaken(taeglich, gestern, false); // entfernen
        assertThat(dienst.gewohnheitenAm(PROFIL, gestern).get(0).erledigt()).isFalse();
        assertThat(dienst.gewohnheiten(PROFIL).get(0).serie()).isEqualTo(1);
        assertThat(montags).isNotNull();
    }

    @Test
    void gewohnheitAbhakenZaehltSerieUndKennzahlen() {
        Long id = dienst.gewohnheitSpeichern(PROFIL, null, " Lesen ", List.of(DayOfWeek.values()));
        dienst.abhaken(id, HEUTE, true);
        dienst.abhaken(id, HEUTE.minusDays(1), true);
        dienst.abhaken(id, HEUTE, true); // doppelt: bleibt ein Haken

        ZieleService.GewohnheitZeile z = dienst.gewohnheiten(PROFIL).get(0);
        assertThat(z.name()).isEqualTo("Lesen");
        assertThat(z.heuteErledigt()).isTrue();
        assertThat(z.serie()).isEqualTo(2);
        assertThat(dienst.tageMitHaken(PROFIL)).isEqualTo(2);
        assertThat(dienst.laengsteSerie(PROFIL)).isEqualTo(2);

        dienst.abhaken(id, HEUTE, false);
        assertThat(dienst.gewohnheiten(PROFIL).get(0).heuteErledigt()).isFalse();
        assertThatThrownBy(() -> dienst.abhaken(id, HEUTE.plusDays(1), true)).hasMessage(ZieleText.ZUKUNFT);
        assertThatThrownBy(() -> dienst.gewohnheitSpeichern(PROFIL, null, " ", List.of(DayOfWeek.MONDAY))).hasMessage(ZieleText.NAME_FEHLT);
        assertThatThrownBy(() -> dienst.gewohnheitSpeichern(PROFIL, null, "A", List.of())).hasMessage(ZieleText.TAGE_FEHLEN);

        dienst.gewohnheitLoeschen(id);
        assertThat(dienst.gewohnheiten(PROFIL)).isEmpty();
        assertThat(dienst.tageMitHaken(PROFIL)).isZero();
    }

    @Test
    void zielHatFortschrittAusTeilschrittenUndLaesstSichAbschliessenUndLoeschen() {
        Long id = dienst.zielSpeichern(PROFIL, null, " Statistik bestehen ", HEUTE.plusDays(30), null, false);
        Long a = dienst.schrittHinzufuegen(id, "Skript lesen");
        dienst.schrittHinzufuegen(id, "Altklausur");
        dienst.schrittAbhaken(a, true);

        ZieleService.ZielZeile z = dienst.ziele(PROFIL, List.of()).get(0);
        assertThat(z.titel()).isEqualTo("Statistik bestehen");
        assertThat(z.prozent()).isEqualTo(50);
        assertThat(z.schritte()).extracting(ZieleService.SchrittZeile::text).containsExactly("Skript lesen", "Altklausur");
        assertThat(dienst.erreichteZiele(PROFIL, List.of())).isZero();

        dienst.zielSpeichern(PROFIL, id, "Statistik bestehen", HEUTE.plusDays(30), null, true);
        assertThat(dienst.ziele(PROFIL, List.of()).get(0).prozent()).isEqualTo(100);
        assertThat(dienst.erreichteZiele(PROFIL, List.of())).isEqualTo(1);

        dienst.schrittEntfernen(a);
        assertThat(dienst.ziele(PROFIL, List.of()).get(0).schritte()).hasSize(1);
        assertThatThrownBy(() -> dienst.zielSpeichern(PROFIL, null, "", HEUTE, null, false)).hasMessage(ZieleText.TITEL_FEHLT);
        assertThatThrownBy(() -> dienst.zielSpeichern(PROFIL, null, "A", null, null, false)).hasMessage(ZieleText.DATUM_FEHLT);
        assertThatThrownBy(() -> dienst.schrittHinzufuegen(id, " ")).hasMessage(ZieleText.SCHRITT_LEER);

        dienst.zielLoeschen(id);
        assertThat(dienst.ziele(PROFIL, List.of())).isEmpty();
    }

    @Test
    void offeneZieleStehenVorErreichtenNachDatum() {
        Long spaet = dienst.zielSpeichern(PROFIL, null, "Spät", HEUTE.plusDays(90), null, false);
        Long frueh = dienst.zielSpeichern(PROFIL, null, "Früh", HEUTE.plusDays(10), null, false);
        Long fertig = dienst.zielSpeichern(PROFIL, null, "Fertig", HEUTE.minusDays(5), null, true);
        assertThat(dienst.ziele(PROFIL, List.of())).extracting(ZieleService.ZielZeile::id).containsExactly(frueh, spaet, fertig);
    }

    @Test
    void reflexionEinEintragJeTagMitVerlaufUndPruefungen() {
        Long id = dienst.reflexionSpeichern(PROFIL, null, HEUTE, 4, " gut gelaufen ", "früh anfangen");
        dienst.reflexionSpeichern(PROFIL, null, HEUTE.minusDays(2), 2, "", "");

        assertThat(dienst.reflexionen(PROFIL)).extracting(ZieleService.ReflexionZeile::tag).containsExactly(HEUTE, HEUTE.minusDays(2));
        assertThat(dienst.reflexionen(PROFIL).get(0).gut()).isEqualTo("gut gelaufen");
        List<ZieleRechnung.Punkt> verlauf = dienst.stimmungsverlauf(PROFIL);
        assertThat(verlauf).hasSize(ZieleRechnung.STIMMUNG_TAGE);
        assertThat(verlauf.get(verlauf.size() - 1)).isEqualTo(new ZieleRechnung.Punkt(HEUTE, 4));
        assertThat(verlauf.get(verlauf.size() - 2).stimmung()).isNull();
        assertThat(dienst.reflexionTage(PROFIL)).isEqualTo(2);

        assertThatThrownBy(() -> dienst.reflexionSpeichern(PROFIL, null, HEUTE, 3, "", "")).hasMessage(ZieleText.DOPPELT);
        assertThatThrownBy(() -> dienst.reflexionSpeichern(PROFIL, id, HEUTE, 6, "", "")).hasMessage(ZieleText.STIMMUNG_FEHLT);
        assertThatThrownBy(() -> dienst.reflexionSpeichern(PROFIL, null, HEUTE.plusDays(1), 3, "", "")).hasMessage(ZieleText.REFLEXION_ZUKUNFT);
        assertThatThrownBy(() -> dienst.reflexionSpeichern(PROFIL, id, HEUTE, 3, "x".repeat(501), "")).hasMessage(ZieleText.zuLang(500));

        dienst.reflexionSpeichern(PROFIL, id, HEUTE, 5, "neu", "");
        assertThat(dienst.reflexionen(PROFIL).get(0).stimmung()).isEqualTo(5);
        dienst.reflexionLoeschen(id);
        assertThat(dienst.reflexionen(PROFIL)).hasSize(1);
    }

    @Test
    void habitXMalProWocheZaehltWochenUndAlteDatenBleibenGueltig() {
        Long id = dienst.gewohnheitSpeichern(PROFIL, null, "Sport", List.of(), 2); // Tage egal bei X-mal pro Woche
        dienst.abhaken(id, HEUTE, true); // Fr 13.11.
        dienst.abhaken(id, HEUTE.minusDays(2), true); // Mi 11.11.: zwei Haken in der Woche ab Mo 9.11.
        dienst.abhaken(id, HEUTE.minusDays(7), true);
        dienst.abhaken(id, HEUTE.minusDays(8), true); // Vorwoche ab Mo 2.11.: zwei Haken

        ZieleService.GewohnheitZeile z = dienst.gewohnheiten(PROFIL).get(0);
        assertThat(z.proWoche()).isEqualTo(2);
        assertThat(z.inWochen()).isTrue();
        assertThat(z.serie()).isEqualTo(2);
        assertThat(z.rekord()).isEqualTo(2);
        assertThat(z.wocheErledigt()).isEqualTo(2);
        assertThat(z.heuteErledigt()).isTrue();
        assertThat(z.heuteFaellig()).isTrue(); // der zweite Haken der Woche steht noch heute an
        assertThat(dienst.laengsteSerie(PROFIL)).isZero(); // Wochen-Serien zählen nicht in der Tage-Kennzahl
        assertThatThrownBy(() -> dienst.gewohnheitSpeichern(PROFIL, null, "A", List.of(), 8)).hasMessage(ZieleText.PRO_WOCHE_UNGUELTIG);
        assertThatThrownBy(() -> dienst.gewohnheitSpeichern(PROFIL, null, "A", List.of(), 0)).hasMessage(ZieleText.PRO_WOCHE_UNGUELTIG);

        // zurück auf feste Tage (Mo, Mi): proWoche ist weg, Serie wieder in Tagen
        dienst.gewohnheitSpeichern(PROFIL, id, "Sport", List.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY));
        z = dienst.gewohnheiten(PROFIL).get(0);
        assertThat(z.proWoche()).isNull();
        assertThat(z.tage()).containsExactlyInAnyOrder(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY);
    }

    @Test
    void zielArtenRechnenJeNachArt() {
        // Zähler mit +1-Knopf
        Long zaehler = dienst.zielSpeichern(PROFIL, null, "Bücher", HEUTE.plusDays(30), ZielArt.ZAEHLER, null, null, 3, 10, null, false);
        assertThat(dienst.ziele(PROFIL, List.of()).get(0).prozent()).isEqualTo(30);
        dienst.zaehlerErhoehen(zaehler);
        ZieleService.ZielZeile z = dienst.ziele(PROFIL, List.of()).get(0);
        assertThat(z.prozent()).isEqualTo(40);
        assertThat(z.ist()).isEqualTo(4);
        assertThat(z.rechnung()).contains("4 von 10");
        assertThatThrownBy(() -> dienst.zielSpeichern(PROFIL, zaehler, "Bücher", HEUTE, ZielArt.ZAEHLER, null, null, 0, 0, null, false))
                .hasMessage(ZieleText.ZAEHLER_FEHLT);
        dienst.zielLoeschen(zaehler);

        // Manuell
        Long manuell = dienst.zielSpeichern(PROFIL, null, "Portfolio", HEUTE.plusDays(30), ZielArt.MANUELL, null, null, null, null, 65, false);
        assertThat(dienst.ziele(PROFIL, List.of()).get(0).prozent()).isEqualTo(65);
        dienst.zielSpeichern(PROFIL, manuell, "Portfolio", HEUTE.plusDays(30), ZielArt.MANUELL, null, null, null, null, 65, true);
        assertThat(dienst.ziele(PROFIL, List.of()).get(0).prozent()).isEqualTo(100); // von Hand erreicht
        dienst.zielLoeschen(manuell);

        // Teilschritte
        Long schritte = dienst.zielSpeichern(PROFIL, null, "Abgabe", HEUTE.plusDays(30), ZielArt.TEILSCHRITTE, null, null, null, null, null, false);
        dienst.schrittAbhaken(dienst.schrittHinzufuegen(schritte, "a"), true);
        dienst.schrittHinzufuegen(schritte, "b");
        assertThat(dienst.ziele(PROFIL, List.of()).get(0).prozent()).isEqualTo(50);
        assertThatThrownBy(() -> dienst.zielSpeichern(PROFIL, null, "X", HEUTE, ZielArt.MODUL, null, null, null, null, null, false)).hasMessage(ZieleText.MODUL_FEHLT);
        assertThatThrownBy(() -> dienst.zielSpeichern(PROFIL, null, "X", HEUTE, ZielArt.SPARZIEL, null, null, null, null, null, false)).hasMessage(ZieleText.SPARZIEL_FEHLT);
    }

    @Test
    void modulZielNimmtLerneinheitenAusDemAktivenLernplan() {
        ModulZeile bsy = modul(9L, "BSY", ModulStatus.OFFEN);
        Long id = dienst.zielSpeichern(PROFIL, null, "BSY bestehen", HEUTE.plusDays(30), ZielArt.MODUL, 9L, null, null, null, null, false);
        dienst.schrittAbhaken(dienst.schrittHinzufuegen(id, "Skript"), true);
        dienst.schrittHinzufuegen(id, "Altklausur");

        // ohne aktiven Plan zählen die Teilschritte
        assertThat(dienst.ziele(PROFIL, List.of(bsy)).get(0).prozent()).isEqualTo(50);
        assertThat(dienst.ziele(PROFIL, List.of(bsy)).get(0).rechnung()).contains("keinem aktiven Lernplan");

        // aktiver Plan: 6 von 10 Einheiten (zu 120 Minuten); ein inaktiver Plan zählt nicht
        LernplanPlan.ModulFortschritt fortschritt = new LernplanPlan.ModulFortschritt("BSY", Lernstufe.BOSS, Lernstufenbewertung.Stufe.BOSS, 720, 1200);
        Mockito.when(lernplan.plaene(PROFIL)).thenReturn(List.of(
                new LernplanPlan(1L, "Alt", "WS", false, 0, List.of(new LernplanPlan.ModulFortschritt("BSY", Lernstufe.BOSS, Lernstufenbewertung.Stufe.BOSS, 1200, 1200))),
                new LernplanPlan(2L, "Jetzt", "SS", true, 4, List.of(fortschritt))));
        ZieleService.ZielZeile z = dienst.ziele(PROFIL, List.of(bsy)).get(0);
        assertThat(z.prozent()).isEqualTo(60);
        assertThat(z.rechnung()).isEqualTo("So rechnet sich das: Modul BSY: 6 von 10 Lerneinheiten im Lernplan erledigt.");

        // bestanden = 100
        z = dienst.ziele(PROFIL, List.of(modul(9L, "BSY", ModulStatus.BESTANDEN))).get(0);
        assertThat(z.prozent()).isEqualTo(100);
        assertThat(z.erreicht()).isTrue();
    }

    private static ModulZeile modul(Long id, String name, ModulStatus status) {
        return new ModulZeile(id, name, 6, 1, List.of(), Semesterlage.UNBEKANNT, null, null,
                null, status, null, 0, 4, false, 1, Warnstufe.KEINE, "", false, null, 0, null, Wertung.NORMAL, null);
    }

    @Test
    void reflexionSpeichertLeistungUndObjektivSchwach() {
        Long id = dienst.reflexionSpeichern(PROFIL, null, HEUTE, 4, "Plan eingehalten", " Zu spät angefangen ", "Um 8 Uhr starten");
        ZieleService.ReflexionZeile r = dienst.reflexionen(PROFIL).get(0);
        assertThat(r.stimmung()).isEqualTo(4);
        assertThat(r.schwach()).isEqualTo("Zu spät angefangen");
        assertThat(r.morgen()).isEqualTo("Um 8 Uhr starten");
        assertThatThrownBy(() -> dienst.reflexionSpeichern(PROFIL, id, HEUTE, 3, "", "x".repeat(501), "")).hasMessage(ZieleText.zuLang(500));
        dienst.reflexionSpeichern(PROFIL, id, HEUTE, 3, "", "", ""); // ohne schwach geht weiter
        assertThat(dienst.reflexionen(PROFIL).get(0).schwach()).isEmpty();
    }

    @Test
    void zielMerktSparzielUndLehntModulPlusSparzielAb() {
        Long id = dienst.zielSpeichern(PROFIL, null, "Rücklage", HEUTE.plusDays(60), null, 77L, false);
        assertThat(dienst.ziele(PROFIL, List.of()).get(0).sparplanId()).isEqualTo(77L);
        assertThat(dienst.ziele(PROFIL, List.of()).get(0).prozent()).isZero(); // ohne Stand des Sparziels kein Fortschritt
        assertThatThrownBy(() -> dienst.zielSpeichern(PROFIL, id, "Rücklage", HEUTE, 5L, 77L, false)).hasMessage(ZieleText.NUR_EINES);
    }
}
