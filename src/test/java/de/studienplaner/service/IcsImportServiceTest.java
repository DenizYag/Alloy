package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.IcsVorschau.Quelle;
import de.studienplaner.service.IcsVorschau.Status;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Der Kalender-Import über denselben Einstieg wie die Oberfläche (Vorschau, dann Übernehmen). Ohne eigene Test-Transaktion: Nur so zeigt der Rollback-Test, dass die
 * Transaktion des Services wirklich zurückrollt. Jeder Test hat sein eigenes Profil. Heute ist Fr 13.11.2026.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({IcsImportService.class, KalenderService.class, KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, ModulbereichService.class, StatistikService.class, PlanerService.class, IcsImportServiceTest.FesteUhr.class})
class IcsImportServiceTest {

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2026-11-13T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private IcsImportService dienst;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private JdbcTemplate jdbc;

    private Long profil(String name) {
        return studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    private static String ereignis(String... zeilen) {
        return "BEGIN:VEVENT\r\n" + String.join("\r\n", zeilen) + "\r\nEND:VEVENT\r\n";
    }

    private static IcsParser.Ergebnis lesen(String... ereignisse) {
        return IcsParser.lesen("BEGIN:VCALENDAR\r\n" + String.join("", ereignisse) + "END:VCALENDAR\r\n", LocalDate.of(2026, 11, 13));
    }

    private static final String SERIE = ereignis("UID:s1", "SUMMARY:Programmieren Vorlesung", "DTSTART;TZID=Europe/Berlin:20261116T100000",
            "DTEND;TZID=Europe/Berlin:20261116T113000", "LOCATION:Raum 1", "RRULE:FREQ=WEEKLY;COUNT=14");
    private static final String EINZEL = ereignis("UID:e1", "SUMMARY:Einzeltermin", "DTSTART;TZID=Europe/Berlin:20261120T140000", "DTEND;TZID=Europe/Berlin:20261120T153000");

    private IcsVorschau.Plan vorschau(Long profil, Quelle q, IcsParser.Ergebnis e) {
        return dienst.vorschau(profil, q, e, false);
    }

    @Test
    void eineSerieWirdZu14EintraegenMitQuelleUndUid() {
        Long profil = profil("Ics1");
        dienst.modulAnlegen(profil, "Programmieren", "PRG", 6);
        var plan = vorschau(profil, Quelle.STINE, lesen(SERIE, EINZEL));
        assertThat(plan.zeilen()).hasSize(2);
        var z = plan.zeilen().stream().filter(x -> x.anzahl() == 14).findFirst().orElseThrow();
        assertThat(z.modulId).isNotNull();
        var ergebnis = dienst.uebernehmen(profil, plan, Set.of());
        assertThat(ergebnis).isEqualTo(new IcsImportService.Zusammenfassung(15, 0, 0, 0));
        var bestand = kalender.importBestand(profil);
        assertThat(bestand).hasSize(15).allMatch(v -> v.quelle().equals("STINE"));
        assertThat(bestand).filteredOn(v -> "s1".equals(v.uid())).hasSize(14).extracting(IcsVorschau.Vorhanden::vorkommen).doesNotHaveDuplicates();
        var termine = kalender.termineImZeitraum(profil, LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 16));
        assertThat(termine).hasSize(1);
        assertThat(termine.get(0).art()).isEqualTo(KalenderArt.LEHRVERANSTALTUNG);
        assertThat(termine.get(0).ort()).isEqualTo("Raum 1");
        assertThat(termine.get(0).modulName()).isEqualTo("Programmieren");
    }

    @Test
    void einReImportLegtNieDoppelteAn() {
        Long profil = profil("Ics2");
        var datei = lesen(SERIE, EINZEL);
        dienst.uebernehmen(profil, vorschau(profil, Quelle.STINE, datei), Set.of());
        var zweite = vorschau(profil, Quelle.STINE, datei);
        assertThat(zweite.zeilen()).allMatch(z -> z.status == Status.SCHON && !z.gewaehlt);
        // auch wenn jemand alle Haken setzt: SCHON ohne Änderung bleibt übersprungen
        zweite.zeilen().forEach(z -> z.gewaehlt = true);
        var ergebnis = dienst.uebernehmen(profil, zweite, Set.of());
        assertThat(ergebnis).isEqualTo(new IcsImportService.Zusammenfassung(0, 0, 0, 15));
        assertThat(kalender.importBestand(profil)).hasSize(15);
    }

    @Test
    void geaenderteZeitWirdAktualisiertUndDerKommentarBleibt() {
        Long profil = profil("Ics3");
        dienst.uebernehmen(profil, vorschau(profil, Quelle.STINE, lesen(EINZEL)), Set.of());
        Long id = kalender.importBestand(profil).get(0).id();
        var alt = kalender.alleEintraege(profil).get(0).eingabe();
        kalender.eintragAendern(id, new KalenderEingabe(alt.art(), alt.titel(), null, "Meine Notiz", alt.ort(), alt.wochentage(), alt.beginn(), alt.ende(), alt.startdatum(),
                alt.enddatum(), null, null, null, null, null, null));
        var neu = lesen(ereignis("UID:e1", "SUMMARY:Einzeltermin", "DTSTART;TZID=Europe/Berlin:20261120T150000", "DTEND;TZID=Europe/Berlin:20261120T163000"));
        var plan = vorschau(profil, Quelle.STINE, neu);
        assertThat(plan.zeilen().get(0).status).isEqualTo(Status.AKTUALISIEREN);
        assertThat(dienst.uebernehmen(profil, plan, Set.of())).isEqualTo(new IcsImportService.Zusammenfassung(0, 1, 0, 0));
        var jetzt = kalender.alleEintraege(profil);
        assertThat(jetzt).hasSize(1);
        assertThat(jetzt.get(0).eingabe().beginn()).isEqualTo(LocalTime.of(15, 0));
        assertThat(jetzt.get(0).kommentar()).isEqualTo("Meine Notiz");
    }

    @Test
    void fehlendeWerdenNurAufWunschUndNurAusDerListeGeloescht() {
        Long profil = profil("Ics4");
        var voll = lesen(ereignis("UID:a", "SUMMARY:Erster", "DTSTART;TZID=Europe/Berlin:20261118T100000", "DTEND;TZID=Europe/Berlin:20261118T110000"),
                EINZEL, ereignis("UID:c", "SUMMARY:Letzter", "DTSTART;TZID=Europe/Berlin:20261130T100000", "DTEND;TZID=Europe/Berlin:20261130T110000"));
        dienst.uebernehmen(profil, vorschau(profil, Quelle.STINE, voll), Set.of());
        // von Hand angelegter Termin: nie angefasst
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.SONSTIGES_TERMIN, "Von Hand", null, null, null, Set.of(java.time.DayOfWeek.FRIDAY),
                LocalTime.of(14, 0), LocalTime.of(15, 0), LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 20), null, null, null, null, null, null));
        var ohneMitte = lesen(ereignis("UID:a", "SUMMARY:Erster", "DTSTART;TZID=Europe/Berlin:20261118T100000", "DTEND;TZID=Europe/Berlin:20261118T110000"),
                ereignis("UID:c", "SUMMARY:Letzter", "DTSTART;TZID=Europe/Berlin:20261130T100000", "DTEND;TZID=Europe/Berlin:20261130T110000"));
        var plan = vorschau(profil, Quelle.STINE, ohneMitte);
        assertThat(plan.fehlend()).hasSize(1);
        Long fehlt = plan.fehlend().get(0).id();
        // ohne Haken passiert nichts
        assertThat(dienst.uebernehmen(profil, plan, Set.of())).isEqualTo(new IcsImportService.Zusammenfassung(0, 0, 0, 2));
        assertThat(kalender.importBestand(profil)).hasSize(3);
        // eine fremde Id wird nie gelöscht, die fehlende schon
        Long handId = kalender.alleEintraege(profil).stream().filter(z -> z.art() == KalenderArt.SONSTIGES_TERMIN).findFirst().orElseThrow().id();
        var ergebnis = dienst.uebernehmen(profil, plan, Set.of(fehlt, handId));
        assertThat(ergebnis.geloescht()).isEqualTo(1);
        assertThat(kalender.importBestand(profil)).hasSize(2);
        assertThat(kalender.alleEintraege(profil)).as("der Termin von Hand bleibt").hasSize(3);
    }

    @Test
    void einFehlerInDerMitteRolltAllesZurueck() {
        Long profil = profil("Ics5");
        var plan = vorschau(profil, Quelle.STINE, lesen(SERIE, EINZEL));
        assertThat(plan.zeilen()).hasSize(2);
        plan.zeilen().get(0).gewaehlt = true;
        plan.zeilen().get(1).gewaehlt = true;
        plan.zeilen().get(1).modulId = 987654L; // das Modul gibt es nicht: der Fehler kommt nach den ersten Einträgen
        assertThatThrownBy(() -> dienst.uebernehmen(profil, plan, Set.of())).isInstanceOf(IllegalArgumentException.class);
        assertThat(kalender.importBestand(profil)).as("nichts wurde gespeichert").isEmpty();
        assertThat(kalender.alleEintraege(profil)).isEmpty();
    }

    @Test
    void importierteEintraegeSindGeschuetztNurModulUndBlockiertAenderbar() {
        Long profil = profil("Ics6");
        Long modul = dienst.modulAnlegen(profil, "Statistik", "STA", 6);
        dienst.uebernehmen(profil, vorschau(profil, Quelle.STINE, lesen(EINZEL)), Set.of());
        Long id = kalender.importBestand(profil).get(0).id();
        var alt = kalender.alleEintraege(profil).get(0).eingabe();
        assertThatThrownBy(() -> kalender.eintragAendern(id, alt.mitTitel("Anderer Titel"))).hasMessage(IcsText.IMPORT_GRUND_AENDERN);
        assertThatThrownBy(() -> kalender.eintragAendern(id, new KalenderEingabe(alt.art(), alt.titel(), null, null, "Neuer Ort", alt.wochentage(), alt.beginn(), alt.ende(),
                alt.startdatum(), alt.enddatum(), null, null, null, null, null, null))).hasMessage(IcsText.IMPORT_GRUND_AENDERN);
        assertThatThrownBy(() -> kalender.zeitVerschieben(id, LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 21), LocalTime.of(9, 0), 60))
                .hasMessage(IcsText.IMPORT_GRUND_VERSCHIEBEN);
        kalender.importZuordnen(id, modul, true);
        var danach = kalender.importBestand(profil).get(0);
        assertThat(danach.modulId()).isEqualTo(modul);
        assertThat(danach.blockiert()).isTrue();
        assertThat(kalender.nichtBlockierendeIds(profil)).doesNotContain(id);
        kalender.eintragLoeschen(id);
        assertThat(kalender.importBestand(profil)).isEmpty();
    }

    @Test
    void moodleFristenWerdenEinmaligeFristenMitErledigtHaken() {
        Long profil = profil("Ics7");
        var datei = lesen(ereignis("UID:m1", "SUMMARY:Abgabe 1", "DTSTART:20261120T225900Z"), ereignis("UID:m2", "SUMMARY:Abgabe 2", "DTSTART:20261127T225900Z"),
                ereignis("UID:m3", "SUMMARY:Test", "DTSTART;VALUE=DATE:20261204"));
        assertThat(dienst.uebernehmen(profil, vorschau(profil, Quelle.MOODLE, datei), Set.of()).neu()).isEqualTo(3);
        var termine = kalender.termineImZeitraum(profil, LocalDate.of(2026, 11, 20), LocalDate.of(2026, 12, 4));
        assertThat(termine).hasSize(3).allMatch(t -> t.art() == KalenderArt.MOODLE_FRIST && t.hatErledigtHaken());
        assertThat(termine).extracting(t -> t.start().toLocalTime()).containsExactly(LocalTime.of(23, 59), LocalTime.of(23, 59), LocalTime.of(23, 59));
        var wieder = vorschau(profil, Quelle.MOODLE, datei);
        assertThat(wieder.zeilen()).allMatch(z -> z.status == Status.SCHON);
    }

    @Test
    void keinNameKeineUidKeinTitelInLogsMeldungenUndDatenbank() throws Exception {
        Long profil = profil("Ics8");
        dienst.modulAnlegen(profil, "Programmieren", "PRG", 6);
        String text = "BEGIN:VCALENDAR\r\nPRODID:-//STiNE//DE\r\n"
                + ereignis("UID:UID-GEHEIM-9001", "SUMMARY:Geheimtitel Programmieren", "DTSTART;TZID=Europe/Berlin:20261116T100000", "DTEND;TZID=Europe/Berlin:20261116T113000",
                "ORGANIZER;CN=Erika Beispiel:mailto:erika@example.org", "ATTENDEE;CN=Erika Beispiel:mailto:erika@example.org", "CONTACT:Erika Beispiel",
                "DESCRIPTION:Erika Beispiel", "URL:http://example.org/erika", "RRULE:FREQ=WEEKLY;COUNT=3")
                + "END:VCALENDAR\r\n";
        java.nio.file.Path datei = java.nio.file.Files.createTempFile("ics-datenschutz", ".ics");
        java.nio.file.Files.writeString(datei, text);
        Logger wurzel = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        ch.qos.logback.classic.Level alt = wurzel.getLevel();
        wurzel.setLevel(ch.qos.logback.classic.Level.INFO); // wie in der App; Hibernate selbst loggt erst ab DEBUG Entitäten (nie eingeschaltet)
        Logger eigene = (Logger) LoggerFactory.getLogger("de.studienplaner");
        ch.qos.logback.classic.Level eigeneAlt = eigene.getLevel();
        eigene.setLevel(ch.qos.logback.classic.Level.ALL); // unser eigener Code: alles
        ListAppender<ILoggingEvent> protokoll = new ListAppender<>();
        protokoll.start();
        wurzel.addAppender(protokoll);
        String meldung;
        try {
            var gelesen = IcsParser.lesen(IcsDatei.lesen(datei), LocalDate.of(2026, 11, 13));
            meldung = IcsText.gelesen(gelesen.erkannt(), gelesen.uebersprungen());
            dienst.uebernehmen(profil, vorschau(profil, Quelle.STINE, gelesen), Set.of());
        } finally {
            wurzel.detachAppender(protokoll);
            wurzel.setLevel(alt);
            eigene.setLevel(eigeneAlt);
            java.nio.file.Files.deleteIfExists(datei);
        }
        assertThat(meldung).isEqualTo("3 Termine erkannt, 0 übersprungen.");
        for (ILoggingEvent e : protokoll.list) {
            assertThat(e.getFormattedMessage()).as("Log: " + e.getLoggerName()).doesNotContain("Erika").doesNotContain("erika").doesNotContain("UID-GEHEIM")
                    .doesNotContain("Geheimtitel");
        }
        // Die Datenbank (H2-Skript des gesamten Inhalts, auch komprimierte Seiten): nur gespeicherte Felder, kein Name, keine Beschreibung
        java.nio.file.Path skript = java.nio.file.Path.of("target", "ics-skript.sql");
        jdbc.execute("SCRIPT TO '" + skript.toString().replace(java.io.File.separatorChar, '/') + "'");
        String alles = java.nio.file.Files.readString(skript);
        java.nio.file.Files.delete(skript);
        assertThat(alles.split("Erika", -1).length - 1).as("Treffer für den Namen im Skript").isZero();
        assertThat(alles.split("erika", -1).length - 1).as("Treffer für die Adresse").isZero();
        assertThat(alles.split("example.org", -1).length - 1).as("Treffer für die URL").isZero();
        assertThat(alles.split("Geheimtitel", -1).length - 1).as("der Titel IST ein gespeichertes Feld (3 Vorkommen)").isEqualTo(3);
    }

    @Test
    void dieFehlerfaelleDerDateiHabenMeldungenMitGrund() throws Exception {
        java.nio.file.Path ordner = java.nio.file.Files.createTempDirectory("ics-fehler");
        try {
            assertThatThrownBy(() -> IcsDatei.lesen(java.nio.file.Files.writeString(ordner.resolve("a.txt"), "BEGIN:VCALENDAR"))).hasMessage(IcsText.FALSCHE_ENDUNG);
            assertThatThrownBy(() -> IcsDatei.lesen(java.nio.file.Files.writeString(ordner.resolve("b.ics"), "kaputt"))).hasMessage(IcsText.KEIN_KALENDER);
            var leer = IcsParser.lesen(IcsDatei.lesen(java.nio.file.Files.writeString(ordner.resolve("c.ics"), "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n")), LocalDate.of(2026, 11, 13));
            assertThat(leer.termine()).isEmpty();
            String viele = "BEGIN:VCALENDAR\r\n" + ereignis("UID:v", "SUMMARY:V", "DTSTART:20261116T100000Z", "RRULE:FREQ=DAILY;COUNT=6000") + "END:VCALENDAR\r\n";
            assertThatThrownBy(() -> IcsParser.lesen(viele, LocalDate.of(2026, 11, 13))).hasMessage(IcsText.ZU_VIELE);
            String offen = "BEGIN:VCALENDAR\r\n" + ereignis("UID:o", "SUMMARY:O", "DTSTART:20261116T100000Z", "RRULE:FREQ=DAILY") + "END:VCALENDAR\r\n";
            assertThat(IcsParser.lesen(offen, LocalDate.of(2026, 11, 13)).termine()).hasSizeBetween(700, 740).allMatch(IcsParser.Termin::begrenzt);
        } finally {
            try (var liste = java.nio.file.Files.list(ordner)) {
                liste.forEach(d -> d.toFile().delete());
            }
            ordner.toFile().delete();
        }
    }

    // ---------- Block C4: "Anwesenheitspflicht" (intern blockiert); nur die Beschriftung ist neu, das Verhalten bleibt ----------

    @Test
    void anwesenheitspflichtIstStandardAusUndWirdBeimUebernehmenGespeichert() {
        Long profil = profil("C4 Speichern");
        var plan = vorschau(profil, Quelle.STINE, lesen(SERIE, EINZEL));
        assertThat(plan.zeilen()).allMatch(z -> !z.blockiert);
        plan.zeilen().stream().filter(z -> z.anzahl() == 14).findFirst().orElseThrow().blockiert = true;
        dienst.uebernehmen(profil, plan, Set.of());
        var bestand = kalender.importBestand(profil);
        assertThat(bestand).filteredOn(v -> "s1".equals(v.uid())).hasSize(14).allMatch(IcsVorschau.Vorhanden::blockiert);
        assertThat(bestand).filteredOn(v -> "e1".equals(v.uid())).hasSize(1).noneMatch(IcsVorschau.Vorhanden::blockiert);
    }

    @Test
    void aktualisierenUeberschreibtDenGesetztenHakenNie() {
        Long profil = profil("C4 Aktualisieren");
        dienst.uebernehmen(profil, vorschau(profil, Quelle.STINE, lesen(EINZEL)), Set.of());
        Long id = kalender.importBestand(profil).get(0).id();
        kalender.importZuordnen(id, null, true); // im Kalender angehakt
        String verschoben = ereignis("UID:e1", "SUMMARY:Einzeltermin", "DTSTART;TZID=Europe/Berlin:20261120T150000", "DTEND;TZID=Europe/Berlin:20261120T163000");
        var zweite = vorschau(profil, Quelle.STINE, lesen(verschoben));
        var z = zweite.zeilen().get(0);
        assertThat(z.status).isEqualTo(Status.AKTUALISIEREN);
        assertThat(z.blockiert).as("der Haken kommt aus dem Bestand").isTrue();
        z.gewaehlt = true;
        dienst.uebernehmen(profil, zweite, Set.of());
        assertThat(kalender.importBestand(profil)).hasSize(1).allMatch(IcsVorschau.Vorhanden::blockiert);
        // dieselbe Datei noch einmal (Schon eingetragen): bleibt an
        dienst.uebernehmen(profil, vorschau(profil, Quelle.STINE, lesen(verschoben)), Set.of());
        assertThat(kalender.importBestand(profil)).hasSize(1).allMatch(IcsVorschau.Vorhanden::blockiert);
    }

    @Test
    void derHakenWirdNieAlsRegelGelerntUndFristenHabenIhnNie() {
        Long profil = profil("C4 Regel");
        Long modul = dienst.modulAnlegen(profil, "Statistik", "STA", 6);
        var plan = vorschau(profil, Quelle.STINE, lesen(EINZEL));
        IcsVorschau.waehlen(plan, plan.zeilen().get(0), modul, false);
        plan.zeilen().get(0).blockiert = true;
        dienst.uebernehmen(profil, plan, Set.of());
        // ein neuer Termin desselben Typs (gleicher Titel, andere UID): das Modul ist gelernt, der Haken nicht
        var neu = vorschau(profil, Quelle.STINE, lesen(ereignis("UID:e2", "SUMMARY:Einzeltermin", "DTSTART;TZID=Europe/Berlin:20261127T140000",
                "DTEND;TZID=Europe/Berlin:20261127T153000")));
        var z = neu.zeilen().stream().filter(x -> x.status == Status.NEU).findFirst().orElseThrow();
        assertThat(z.modulId).isEqualTo(modul);
        assertThat(z.blockiert).isFalse();
        // Moodle: auch ein gesetzter Haken wird nie gespeichert (eine Frist hat keine Dauer)
        var frist = vorschau(profil, Quelle.MOODLE, lesen(ereignis("UID:m9", "SUMMARY:Abgabe 9", "DTSTART:20261120T225900Z")));
        frist.zeilen().get(0).blockiert = true;
        dienst.uebernehmen(profil, frist, Set.of());
        assertThat(kalender.importBestand(profil)).filteredOn(v -> "m9".equals(v.uid())).hasSize(1).noneMatch(IcsVorschau.Vorhanden::blockiert);
    }
}
