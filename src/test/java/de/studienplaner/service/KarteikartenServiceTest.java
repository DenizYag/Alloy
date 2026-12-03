package de.studienplaner.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runde 15 (9, 10, 11) über dieselben Dienst-Methoden wie die Oberfläche, mit dem Beispielprofil (erfundene Daten), Heute Fr 13.11.2026 10:00:
 * Karteikarten anlegen, lernen nach Leitner, Lernzeit des Lernmodus zählt heute und in der Semester-Auswertung; Profil löschen nimmt Karten mit.
 */
@DataJpaTest
@Import({BeispielProfil.class, KarteikartenService.class, ProduktivService.class, LernTimerService.class, MaterialplanService.class,
        NachholenService.class, LernplanService.class, KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class, ProduktivServiceTest.Uhr.class})
class KarteikartenServiceTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 13);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private KarteikartenService karten;
    @Autowired
    private LernTimerService timer;
    @Autowired
    private StudiengangService profile;

    private Long profil;
    private Long modul;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
        modul = timer.lernModule(profil).get(0).id();
    }

    @Test
    void neueKartenSindFaelligUndGewusstRueckenWeiter() {
        int vorher = karten.anzahlFaellig(profil);
        Long a = karten.speichern(profil, null, modul, " Was ist ein Beispiel? ", "Ein Beispiel.");
        Long b = karten.speichern(profil, null, modul, "Frage zwei", "Antwort zwei");
        assertThat(karten.anzahlFaellig(profil)).isEqualTo(vorher + 2);
        assertThat(karten.faellige(profil, modul)).extracting(KarteikartenService.KarteZeile::id).contains(a, b);

        karten.antworten(a, true);
        karten.antworten(b, false);
        KarteikartenService.KarteZeile ka = karten.karten(profil, modul).stream().filter(k -> k.id().equals(a)).findFirst().orElseThrow();
        assertThat(ka.fach()).isEqualTo(2);
        assertThat(ka.faellig()).isEqualTo(HEUTE.plusDays(2));
        assertThat(ka.vorderseite()).isEqualTo("Was ist ein Beispiel?");
        assertThat(karten.anzahlFaellig(profil)).isEqualTo(vorher);

        karten.speichern(profil, a, modul, "Neu", "Neu hinten");
        assertThat(karten.karten(profil, modul).stream().filter(k -> k.id().equals(a)).findFirst().orElseThrow().fach()).as("Fach bleibt").isEqualTo(2);
        karten.loeschen(b);
        assertThat(karten.karten(profil, null)).noneMatch(k -> k.id().equals(b));
    }

    @Test
    void ohnePflichtfelderWirdNichtsGespeichert() {
        assertThatThrownBy(() -> karten.speichern(profil, null, null, "a", "b")).hasMessage(KarteikartenText.MODUL_FEHLT);
        assertThatThrownBy(() -> karten.speichern(profil, null, modul, " ", "b")).hasMessage(KarteikartenText.VORNE_FEHLT);
        assertThatThrownBy(() -> karten.speichern(profil, null, modul, "a", "")).hasMessage(KarteikartenText.HINTEN_FEHLT);
        assertThatThrownBy(() -> karten.speichern(profil, null, modul, "x".repeat(501), "b")).hasMessage(KarteikartenText.zuLang(500));
    }

    @Test
    void lernzeitDesLernmodusZaehltHeuteUndImSemester() {
        int heuteVorher = timer.heuteGelerntMinuten(profil);
        int semesterVorher = timer.semesterAuswertung(profil).summeMinuten();
        long beginn = karten.jetztMillis() - 12 * 60_000;
        assertThat(karten.lernzeitSpeichern(profil, modul, beginn)).isEqualTo(12);
        assertThat(karten.lernzeitSpeichern(profil, null, karten.jetztMillis() - 5 * 60_000)).as("ohne Modul: freie Lernzeit").isEqualTo(5);
        assertThat(karten.lernzeitSpeichern(profil, modul, karten.jetztMillis() - 30_000)).as("unter einer Minute nichts").isZero();
        assertThat(timer.heuteGelerntMinuten(profil)).isEqualTo(heuteVorher + 17);
        Lernzeitauswertung.Ergebnis e = timer.semesterAuswertung(profil);
        assertThat(e.summeMinuten()).isEqualTo(semesterVorher + 17);
        assertThat(e.tage()).anyMatch(t -> t.datum().equals(HEUTE) && t.minuten() >= 17);
        assertThat(e.besterTag()).isNotNull();
    }

    @Test
    void ankiImportLegtKartenAnUndUeberspringtDuplikate() {
        karten.speichern(profil, null, modul, "Schon da", "alt");
        String text = "#separator:tab\n#html:true\nNeu eins\tHinten <b>eins</b>\nSchon da\tandere Antwort\nNeu eins\tDoppelt in Datei\n"
                + "Neu zwei\tHinten zwei\nZu lang\t" + "x".repeat(1001) + "\n";
        KarteikartenService.ImportErgebnis e = karten.importieren(profil, modul, text);
        assertThat(e.importiert()).isEqualTo(2);
        assertThat(e.uebersprungen()).isEqualTo(3);
        KarteikartenService.KarteZeile k = karten.karten(profil, modul).stream().filter(z -> z.vorderseite().equals("Neu eins")).findFirst().orElseThrow();
        assertThat(k.rueckseite()).isEqualTo("Hinten eins");
        assertThat(k.fach()).isEqualTo(1);
        assertThat(k.istFaellig()).isTrue();
        assertThat(karten.importieren(profil, modul, text).importiert()).as("zweiter Lauf: alles Duplikate").isZero();
    }

    @Test
    void profilLoeschenNimmtKartenMit() {
        karten.speichern(profil, null, modul, "Weg", "Weg");
        profile.profilLoeschen(profil);
        assertThat(karten.karten(profil, null)).isEmpty();
    }
}
