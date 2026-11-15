package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.ImportRegelRepository;
import de.studienplaner.service.IcsVorschau.Quelle;
import de.studienplaner.service.IcsVorschau.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Rauchtests Block C2 (P2 a bis h, j, k, m) über dieselben Einstiege wie die Oberfläche: Datei lesen ({@link IcsDatei}), Liste ({@link IcsDateiListe}), Vorschau
 * und Übernehmen ({@link IcsImportService}). Erfundene Dateien in der Struktur der echten ({@link IcsBeispiele}); festes Heute Sa 14.11.2026. Ohne eigene
 * Test-Transaktion (der Rollback-Test braucht die des Services); jeder Test hat sein eigenes Profil.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({IcsImportService.class, KalenderService.class, KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, ModulbereichService.class, StatistikService.class, PlanerService.class, IcsRauchTest.FesteUhr.class})
class IcsRauchTest {

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2026-11-14T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private IcsImportService dienst;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private ImportRegelRepository regelRepository;
    @Autowired
    private JdbcTemplate jdbc;

    @TempDir
    Path ordner;

    private Long profil(String name) {
        return studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    private Path datei(String name, byte[] inhalt) throws IOException {
        Path p = ordner.resolve(name);
        Files.write(p, inhalt);
        return p;
    }

    private Path datei(String name, String inhalt) throws IOException {
        return datei(name, inhalt.getBytes(StandardCharsets.UTF_8));
    }

    /** Wie die Oberfläche: hinzufügen, lesen (im Test sofort), Ergebnis in die Liste; ein Fehler steht an der Zeile. */
    private static IcsDateiListe.Datei hinzu(IcsDateiListe liste, Path pfad) {
        IcsDateiListe.Datei d = liste.hinzufuegen(pfad);
        if (d == null || liste.ueberGrenze(d)) {
            return d;
        }
        try {
            IcsDatei.Inhalt inhalt = IcsDatei.einlesen(pfad);
            liste.gelesen(d, inhalt, IcsParser.lesen(inhalt.text(), IcsBeispiele.HEUTE));
        } catch (ImportFehler f) {
            liste.fehler(d, f.getMessage());
        }
        return d;
    }

    private static List<Integer> anzahlen(IcsVorschau.Plan p) {
        return p.zeilen().stream().map(IcsVorschau.Zeile::anzahl).toList();
    }

    // ---------- (a) (b) Stine-artige Datei in allen Codierungen ----------

    @Test
    void a_b_dieStineArtigeDateiInJederCodierung() throws IOException {
        Long profil = profil("Rauch a");
        String text = IcsBeispiele.stineNovember();
        List<byte[]> fassungen = List.of(text.getBytes(StandardCharsets.UTF_8), text.getBytes(Charset.forName("windows-1252")), IcsBeispiele.utf8MitBom(text),
                IcsBeispiele.utf16(text, true), IcsBeispiele.utf16(text, false));
        int i = 0;
        for (byte[] b : fassungen) {
            IcsDateiListe liste = new IcsDateiListe();
            IcsDateiListe.Datei d = hinzu(liste, datei("487707455860478-" + i++ + ".ics", b));
            assertThat(d.ergebnis().erkannt()).isEqualTo(33);
            assertThat(d.ergebnis().uebersprungenGesamt()).isZero();
            assertThat(d.quelle()).as("Quelle automatisch").isEqualTo(Quelle.STINE);
            assertThat(IcsDateiListe.zeitraum(d)).isEqualTo("November 2026");
            assertThat(IcsDateiListe.termine(d, IcsBeispiele.HEUTE)).isEqualTo("33 (16 vergangen)");
            IcsVorschau.Plan p = dienst.vorschau(profil, liste.teile(), false);
            assertThat(p.vergangen()).isEqualTo(16);
            assertThat(anzahlen(p)).containsExactly(2, 3, 2, 2, 2, 2, 1, 2, 1);
            assertThat(liste.kopfzeile(p.vergangen(), false)).isEqualTo("1 Datei · Stine Nov · 16 vergangene ausgeblendet");
        }
    }

    // ---------- (c) Moodle-artige Datei ----------

    @Test
    void c_dieMoodleArtigeDatei() throws IOException {
        Long profil = profil("Rauch c");
        IcsDateiListe liste = new IcsDateiListe();
        IcsDateiListe.Datei d = hinzu(liste, datei("icalexport.ics", IcsBeispiele.moodleNovember()));
        assertThat(d.ergebnis().erkannt()).isEqualTo(11);
        assertThat(d.quelle()).isEqualTo(Quelle.MOODLE);
        IcsVorschau.Plan p = dienst.vorschau(profil, liste.teile(), false);
        assertThat(p.vergangen()).isEqualTo(5);
        assertThat(p.zeilen()).hasSize(6);
        IcsVorschau.Zeile se = p.zeilen().stream().filter(z -> z.titel.contains("4.1")).findFirst().orElseThrow();
        assertThat(se.von).as("23:59 bleibt 23:59").isEqualTo(LocalTime.of(23, 59));
        dienst.uebernehmen(profil, p, Set.of());
        var eintrag = kalender.importBestand(profil).stream().filter(v -> v.titel().contains("4.1")).findFirst().orElseThrow();
        assertThat(eintrag.beginn().toLocalTime()).isEqualTo(LocalTime.of(23, 59));
        assertThat(eintrag.ende()).as("Länge 0: Frist ohne Ende").isNull();
    }

    // ---------- (d) Drei Dateien, Lücke ----------

    @Test
    void d_dreiDateienMitLueckeErzeugenNieFehlt() throws IOException {
        Long profil = profil("Rauch d");
        // vorher importiert: ein Dezember-Termin (Monat 2), künftig, mit derselben Quelle
        String dezember = IcsBeispiele.stine(2026, 12, List.of(new IcsBeispiele.Serie("Vorlesung Beispieltheorie", "08:15", "09:45", "Hörsaal Süd", 7, 14)),
                900L);
        dienst.uebernehmen(profil, dienst.vorschau(profil, Quelle.STINE, IcsParser.lesen(dezember, IcsBeispiele.HEUTE), false), Set.of());
        assertThat(kalender.importBestand(profil)).hasSize(2);
        IcsDateiListe liste = new IcsDateiListe();
        IcsDateiListe.Datei nov = hinzu(liste, datei("nov.ics", IcsBeispiele.stineNovember()));
        IcsDateiListe.Datei jan = hinzu(liste, datei("jan.ics", IcsBeispiele.stine(2027, 1, List.of(
                new IcsBeispiele.Serie("Vorlesung Beispieltheorie", "08:15", "09:45", "Hörsaal Süd", 4, 11, 18)), 5000L)));
        IcsDateiListe.Datei moodle = hinzu(liste, datei("icalexport.ics", IcsBeispiele.moodleNovember()));
        assertThat(List.of(nov.quelle(), jan.quelle(), moodle.quelle())).containsExactly(Quelle.STINE, Quelle.STINE, Quelle.MOODLE);
        assertThat(IcsDateiListe.zeitraum(jan)).isEqualTo("Januar 2027");
        assertThat(IcsDateiListe.termine(jan, IcsBeispiele.HEUTE)).isEqualTo("3");
        IcsVorschau.Plan p = dienst.vorschau(profil, liste.teile(), false);
        assertThat(p.fehlend()).as("Dezember liegt in der Lücke: nie 'Fehlt in der Datei'").isEmpty();
        assertThat(p.zeilen().stream().mapToInt(IcsVorschau.Zeile::anzahl).sum()).isEqualTo(17 + 3 + 6);
        assertThat(liste.kopfzeile(p.vergangen(), false)).isEqualTo("3 Dateien · Stine Nov, Jan · Moodle Nov · 21 vergangene ausgeblendet");
        assertThat(p.zeitraeume().get(Quelle.STINE)).hasSize(2);
    }

    // ---------- (e) Dieselbe Datei, überlappende Monate ----------

    @Test
    void e_dieselbeDateiUndUeberlappendeMonateGebenNieDoppelte() throws IOException {
        Long profil = profil("Rauch e");
        IcsDateiListe liste = new IcsDateiListe();
        Path a = datei("a.ics", IcsBeispiele.stineNovember());
        hinzu(liste, a);
        assertThat(liste.hinzufuegen(a)).as("gleicher Pfad: nicht doppelt").isNull();
        IcsDateiListe.Datei kopie = liste.hinzufuegen(datei("kopie.ics", IcsBeispiele.stineNovember()));
        IcsDatei.Inhalt inhalt = IcsDatei.einlesen(kopie.pfad);
        assertThat(liste.gelesen(kopie, inhalt, IcsParser.lesen(inhalt.text(), IcsBeispiele.HEUTE))).isEqualTo(IcsDateiListe.Hinzu.SCHON_IN_LISTE);
        assertThat(liste.dateien()).hasSize(1);
        // überlappend: erste Hälfte und zweite Hälfte mit gemeinsamen Tagen (gleiche UIDs)
        String alles = IcsBeispiele.stineNovember();
        String[] bloecke = alles.split("(?=BEGIN:VEVENT)");
        StringBuilder erste = new StringBuilder();
        StringBuilder zweite = new StringBuilder();
        for (int i = 1; i < bloecke.length; i++) {
            String b = bloecke[i].replace("END:VCALENDAR\r\n", "");
            if (i <= 22) {
                erste.append(b);
            }
            if (i >= 12) {
                zweite.append(b);
            }
        }
        String kopf = bloecke[0];
        IcsDateiListe zwei = new IcsDateiListe();
        hinzu(zwei, datei("teil1.ics", kopf + erste + "END:VCALENDAR\r\n"));
        hinzu(zwei, datei("teil2.ics", kopf + zweite + "END:VCALENDAR\r\n"));
        assertThat(zwei.dateien()).hasSize(2);
        IcsVorschau.Plan p = dienst.vorschau(profil, zwei.teile(), true);
        assertThat(p.zeilen().stream().mapToInt(IcsVorschau.Zeile::anzahl).sum()).as("33, keiner doppelt").isEqualTo(33);
        assertThat(p.extra()).doesNotContainKey(IcsParser.Grund.DOPPELT);
    }

    // ---------- (f) Re-Import, Aktualisieren, Fehlt, Modul ergänzen ----------

    @Test
    void f_reImportAktualisierenFehltUndModulErgaenzen() throws IOException {
        Long profil = profil("Rauch f");
        IcsParser.Ergebnis nov = IcsParser.lesen(IcsBeispiele.stineNovember(), IcsBeispiele.HEUTE);
        IcsVorschau.Plan erst = dienst.vorschau(profil, Quelle.STINE, nov, false);
        assertThat(erst.zeilen()).allSatisfy(z -> assertThat(z.modulId).as("noch keine Module").isNull());
        dienst.uebernehmen(profil, erst, Set.of());
        assertThat(kalender.importBestand(profil)).hasSize(17);
        // Re-Import alles: Schon eingetragen, 0 neu
        IcsVorschau.Plan wieder = dienst.vorschau(profil, Quelle.STINE, nov, false);
        assertThat(wieder.zeilen()).allSatisfy(z -> assertThat(z.status).isEqualTo(Status.SCHON));
        assertThat(dienst.uebernehmen(profil, wieder, Set.of()).neu()).isZero();
        // jetzt gibt es Module: die früher ohne Modul importierten Termine bekommen es ("Aktualisieren", nur das Modul)
        Long bt = dienst.modulAnlegen(profil, "Beispieltheorie", "BT1", 6);
        Long rk = dienst.modulAnlegen(profil, "Rechenkunde 1", "RK1", 6);
        // ein vom Nutzer gesetztes Modul bleibt unangetastet
        var rechen = kalender.importBestand(profil).stream().filter(v -> v.titel().equals("Rechenkunde I")).toList();
        Long eigen = dienst.modulAnlegen(profil, "Eigene Wahl", "EIG", 3);
        rechen.forEach(v -> kalender.importZuordnen(v.id(), eigen, false));
        IcsVorschau.Plan modul = dienst.vorschau(profil, Quelle.STINE, nov, false);
        IcsVorschau.Zeile vorlesung = modul.zeilen().stream().filter(z -> z.titel.equals("Vorlesung Beispieltheorie")).findFirst().orElseThrow();
        assertThat(vorlesung.status).isEqualTo(Status.AKTUALISIEREN);
        assertThat(vorlesung.nurModul).isTrue();
        assertThat(vorlesung.gewaehlt).isTrue();
        assertThat(IcsText.statusLang(vorlesung)).isEqualTo("Modul wird ergänzt.");
        IcsVorschau.Zeile rz = modul.zeilen().stream().filter(z -> z.titel.equals("Rechenkunde I")).findFirst().orElseThrow();
        assertThat(rz.status).as("hat schon ein Modul").isEqualTo(Status.SCHON);
        assertThat(rz.modulId).isEqualTo(eigen);
        dienst.uebernehmen(profil, modul, Set.of());
        assertThat(kalender.importBestand(profil).stream().filter(v -> v.titel().equals("Vorlesung Beispieltheorie")))
                .allSatisfy(v -> assertThat(v.modulId()).isEqualTo(bt));
        assertThat(kalender.importBestand(profil).stream().filter(v -> v.titel().equals("Rechenkunde I")))
                .as("vom Nutzer gesetzt: bleibt").allSatisfy(v -> assertThat(v.modulId()).isEqualTo(eigen)).isNotEmpty();
        assertThat(rk).isNotNull();
        // geänderte Zeit: Aktualisieren; ein fehlender Termin im Zeitraum: Fehlt in der Datei
        String geaendert = IcsBeispiele.stineNovember().replace("20261116T081500", "20261116T091500").replace("20261116T094500", "20261116T104500");
        String ohneTutorium = geaendert.replaceAll("(?s)BEGIN:VEVENT((?!END:VEVENT).)*SUMMARY:Tutorium Datenkunde((?!END:VEVENT).)*END:VEVENT\r\n", "");
        IcsVorschau.Plan neu = dienst.vorschau(profil, Quelle.STINE, IcsParser.lesen(ohneTutorium, IcsBeispiele.HEUTE), false);
        assertThat(neu.zeilen()).anySatisfy(z -> assertThat(z.status).isEqualTo(Status.AKTUALISIEREN));
        assertThat(neu.fehlend()).extracting(IcsVorschau.Fehlend::titel).containsExactly("Tutorium Datenkunde");
    }

    // ---------- (h) Lernen ----------

    @Test
    void h_lernenSpeichernAbbrechenAufraeumenZuruecksetzen() throws IOException {
        Long profil = profil("Rauch h");
        Long abc = dienst.modulAnlegen(profil, "Erfundenes Rechnungswesen", "XYZ", 6);
        IcsParser.Ergebnis moodle = IcsParser.lesen(IcsBeispiele.moodleNovember(), IcsBeispiele.HEUTE);
        // Abbrechen: wählen, aber nicht übernehmen: nichts gespeichert
        IcsVorschau.Plan p = dienst.vorschau(profil, Quelle.MOODLE, moodle, false);
        List<IcsVorschau.Zeile> blatt = p.zeilen().stream().filter(z -> z.titel.startsWith("Übungsblatt")).toList();
        assertThat(IcsVorschau.waehlen(p, blatt.get(0), abc, false)).isEqualTo(1);
        assertThat(blatt.get(1).modulId).as("sofort auch die gleiche Zeile").isEqualTo(abc);
        assertThat(dienst.regelnAnzahl(profil)).isZero();
        // Übernehmen speichert die Regel (Kurscode aus CATEGORIES, nur weil manuell gewählt)
        IcsVorschau.Zeile probe = p.zeilen().stream().filter(z -> z.titel.startsWith("Probeklausur")).findFirst().orElseThrow();
        IcsVorschau.waehlen(p, probe, null, true); // "Keinem Modul": nicht gelernt
        dienst.uebernehmen(profil, p, Set.of());
        assertThat(regelRepository.findByStudiengangId(profil)).extracting(r -> r.getArt() + "|" + r.getSchluessel())
                .containsExactly(ModulErkennung.KATEGORIE + "|" + ModulErkennung.kategorieSchluessel("ABC2627"));
        // nächster Import ordnet automatisch zu
        IcsVorschau.Plan naechster = dienst.vorschau(profil, Quelle.MOODLE, moodle, true);
        assertThat(naechster.zeilen().stream().filter(z -> z.titel.startsWith("Übungsblatt")))
                .allSatisfy(z -> assertThat(z.herkunft).isIn(ModulErkennung.Herkunft.REGEL, ModulErkennung.Herkunft.BESTAND));
        assertThat(ModulErkennung.erkennen("MOODLE", "Übungsblatt 9 endet", "ABC2627", dienst.module(profil), dienst.regeln(profil)).herkunft())
                .isEqualTo(ModulErkennung.Herkunft.REGEL);
        // Modul löschen: Regel ignoriert und aufgeräumt
        kalender.importBestand(profil).forEach(v -> kalender.eintragLoeschen(v.id()));
        modulService.modulLoeschen(abc);
        assertThat(dienst.regelnAnzahl(profil)).isZero();
        assertThat(regelRepository.findByStudiengangId(profil)).isEmpty();
        // Zurücksetzen
        Long neu = dienst.modulAnlegen(profil, "Zweites Fach", "ZWF", 6);
        IcsVorschau.Plan q = dienst.vorschau(profil, Quelle.MOODLE, moodle, false);
        IcsVorschau.waehlen(q, q.zeilen().get(0), neu, false);
        dienst.uebernehmen(profil, q, Set.of());
        assertThat(dienst.regelnAnzahl(profil)).isEqualTo(1);
        dienst.regelnZuruecksetzen(profil);
        assertThat(dienst.regelnAnzahl(profil)).isZero();
    }

    /** F7: "Zuordnung ändern" im Kalender für alle Termine dieses Typs, die Regel wird gelernt. */
    @Test
    void zuordnungFuerAlleGleichenTermineImKalender() {
        Long profil = profil("Rauch alle");
        dienst.uebernehmen(profil, dienst.vorschau(profil, Quelle.STINE, IcsParser.lesen(IcsBeispiele.stineNovember(), IcsBeispiele.HEUTE), false), Set.of());
        Long m = dienst.modulAnlegen(profil, "Ganz anderes Fach", "GAF", 6);
        var eine = kalender.importBestand(profil).stream().filter(v -> v.titel().equals("Beispieltheorie - Z2")).findFirst().orElseThrow();
        List<Long> gleiche = dienst.gleicheTermine(profil, eine.id());
        assertThat(gleiche).as("Vorlesung Beispieltheorie (2) und Beispieltheorie - Z2 (3) haben denselben Titelkern").hasSize(5);
        assertThat(dienst.alleZuordnen(profil, eine.id(), m)).isEqualTo(5);
        assertThat(kalender.importBestand(profil).stream().filter(v -> gleiche.contains(v.id()))).allSatisfy(v -> assertThat(v.modulId()).isEqualTo(m));
        assertThat(dienst.regeln(profil)).containsExactly(new ModulErkennung.Regel("STINE", ModulErkennung.TITELKERN, "beispieltheorie", m));
    }

    // ---------- (j) Fehlerfälle ----------

    @Test
    void j_kaputteDateienStehenAlsFehlerzeileDieAnderenLaufenWeiter() throws IOException {
        IcsDateiListe liste = new IcsDateiListe();
        IcsDateiListe.Datei gut = hinzu(liste, datei("gut.ics", IcsBeispiele.stineNovember()));
        IcsDateiListe.Datei kaputt = hinzu(liste, datei("kaputt.ics", "kein Kalender"));
        IcsDateiListe.Datei endung = hinzu(liste, datei("falsch.txt", IcsBeispiele.stineNovember()));
        IcsDateiListe.Datei leer = hinzu(liste, datei("leer.ics", new byte[0]));
        IcsDateiListe.Datei ohne = hinzu(liste, datei("ohne.ics", IcsBeispiele.stineDatei(List.of())));
        StringBuilder viele = new StringBuilder();
        for (int i = 0; i < 6000; i++) {
            viele.append(IcsBeispiele.stineTermin(String.valueOf(10_000 + i), "Termin", LocalDate.of(2026, 11, 16).plusDays(i % 300), "08:15", "09:45", "Raum"));
        }
        IcsDateiListe.Datei sechstausend = hinzu(liste, datei("viele.ics", IcsBeispiele.stineDatei(List.of(viele.toString()))));
        assertThat(IcsDateiListe.grund(kaputt)).isEqualTo(IcsText.KEIN_KALENDER);
        assertThat(IcsDateiListe.grund(endung)).isEqualTo(IcsText.FALSCHE_ENDUNG);
        assertThat(IcsDateiListe.grund(leer)).isEqualTo(IcsText.LEER);
        assertThat(IcsDateiListe.grund(ohne)).isEqualTo(IcsText.KEINE_TERMINE);
        assertThat(IcsDateiListe.grund(sechstausend)).isEqualTo(IcsText.ZU_VIELE);
        for (int i = 0; i < 6; i++) {
            hinzu(liste, datei("monat" + i + ".ics", IcsBeispiele.stine(2027, 2 + i % 9, List.of(new IcsBeispiele.Serie("X" + i, "08:15", "09:00", "R", 3)),
                    20_000L + i)));
        }
        IcsDateiListe.Datei dreizehn = hinzu(liste, datei("dreizehn.ics", IcsBeispiele.moodleNovember()));
        assertThat(liste.dateien()).hasSize(13);
        assertThat(dreizehn.zustand()).isEqualTo(IcsDateiListe.Zustand.FEHLER);
        assertThat(IcsDateiListe.grund(dreizehn)).isEqualTo(IcsText.zuVieleDateien(12));
        assertThat(gut.zustand()).isEqualTo(IcsDateiListe.Zustand.OK);
        assertThat(liste.weiterMoeglich()).isTrue();
        assertThat(liste.teile()).hasSize(7);
    }

    /** F2: Zusammen höchstens 5000 Termine, gezählt von oben nach unten; die Datei, die es überschreitet, steht als Fehler da. */
    @Test
    void zusammenHoechstens5000Termine() throws IOException {
        IcsDateiListe liste = new IcsDateiListe();
        List<IcsDateiListe.Datei> dateien = new ArrayList<>();
        for (int k = 0; k < 3; k++) {
            StringBuilder t = new StringBuilder();
            for (int i = 0; i < 2000; i++) {
                t.append(IcsBeispiele.stineTermin(k + "-" + i, "T", LocalDate.of(2026, 11, 16).plusDays(i % 200), "08:15", "09:45", "R"));
            }
            dateien.add(hinzu(liste, datei("g" + k + ".ics", IcsBeispiele.stineDatei(List.of(t.toString())))));
        }
        assertThat(dateien.get(0).zustand()).isEqualTo(IcsDateiListe.Zustand.OK);
        assertThat(dateien.get(1).zustand()).isEqualTo(IcsDateiListe.Zustand.OK);
        assertThat(dateien.get(2).zustand()).isEqualTo(IcsDateiListe.Zustand.FEHLER);
        assertThat(IcsDateiListe.grund(dateien.get(2))).isEqualTo(IcsText.zuVieleTermine(5000));
        liste.entfernen(dateien.get(0));
        assertThat(dateien.get(2).zustand()).as("nach dem Entfernen passt es").isEqualTo(IcsDateiListe.Zustand.OK);
    }

    // ---------- (k) Datenschutz ----------

    @Test
    void k_keinNameInZellenMeldungenOderDatenbankUndDerKurscodeNurNachEigenerWahl() throws Exception {
        Long profil = profil("Rauch k");
        String geheim = IcsBeispiele.moodleNovember().replace("CATEGORIES:ProSem CV 26/27", "CATEGORIES:Kurs von Erika Beispiel")
                .replace("CLASS:PUBLIC", "ORGANIZER;CN=Erika Beispiel:mailto:erika@example.org\r\nATTENDEE;CN=Erika Beispiel:mailto:erika@example.org\r\n"
                        + "CONTACT:Erika Beispiel\r\nCLASS:PUBLIC");
        IcsDateiListe liste = new IcsDateiListe();
        IcsDateiListe.Datei d = hinzu(liste, datei("icalexport.ics", geheim));
        IcsVorschau.Plan p = dienst.vorschau(profil, liste.teile(), true);
        List<String> texte = new ArrayList<>(List.of(IcsDateiListe.grund(d), IcsDateiListe.status(d), IcsDateiListe.zeitraum(d), liste.kopfzeile(p.vergangen(), true)));
        for (IcsVorschau.Zeile z : p.zeilen()) {
            texte.add(z.titel);
            texte.add(String.valueOf(z.ort));
            texte.add(IcsText.statusLang(z));
            texte.add(z.toString());
            z.vorkommen.forEach(v -> texte.add(v.titel));
        }
        d.ergebnis().termine().forEach(t -> texte.add(t.toString()));
        assertThat(texte).allSatisfy(t -> assertThat(t).doesNotContain("Erika").doesNotContain("erika").doesNotContain("Kurs von"));
        // ohne eigene Wahl: kein Kurscode in der Datenbank
        dienst.uebernehmen(profil, p, Set.of());
        assertThat(skriptTreffer("abc2627")).as("Kurscode ohne eigene Wahl").isZero();
        // mit eigener Wahl: nur der Kurscode in der Regel-Tabelle, nie der Name
        Long m = dienst.modulAnlegen(profil, "Erfundenes Fach", "EFA", 6);
        IcsVorschau.Plan q = dienst.vorschau(profil, liste.teile(), true);
        IcsVorschau.waehlen(q, q.zeilen().stream().filter(z -> z.titel.startsWith("Übungsblatt")).findFirst().orElseThrow(), m, false);
        IcsVorschau.waehlen(q, q.zeilen().stream().filter(z -> z.titel.startsWith("Probeklausur")).findFirst().orElseThrow(), m, false);
        dienst.uebernehmen(profil, q, Set.of());
        assertThat(skriptTreffer(ModulErkennung.kategorieSchluessel("ABC2627"))).as("Kurs nach eigener Wahl: nur als Hash").isEqualTo(1);
        assertThat(skriptTreffer(ModulErkennung.kategorieSchluessel("Kurs von Erika Beispiel"))).as("auch die Kategorie mit Namen nur als Hash").isEqualTo(1);
        assertThat(skriptTreffer("abc2627")).isZero();
        assertThat(skriptTreffer("Erika")).isZero();
        assertThat(skriptTreffer("erika")).isZero();
        assertThat(skriptTreffer("example.org")).isZero();
        java.nio.file.Files.writeString(java.nio.file.Path.of("target/ics-datenschutz-treffer.txt"), "Erika 0, erika 0, example.org 0, abc2627 0, Hash 1+1\n");
    }

    private String stellen(String wort) {
        StringBuilder alles = new StringBuilder();
        for (var zeile : jdbc.queryForList("SCRIPT")) {
            alles.append(zeile.values()).append('\n');
        }
        StringBuilder aus = new StringBuilder();
        int i = alles.indexOf(wort);
        while (i >= 0) {
            aus.append(alles, Math.max(0, i - 30), Math.min(alles.length(), i + 30)).append('\n');
            i = alles.indexOf(wort, i + 1);
        }
        return aus.toString();
    }

    /** Wie oft ein Wort im SCRIPT-Export der Test-H2 vorkommt (nur die Zahl). */
    private int skriptTreffer(String wort) {
        StringBuilder alles = new StringBuilder();
        for (var zeile : jdbc.queryForList("SCRIPT")) {
            alles.append(zeile.values()).append('\n');
        }
        return alles.toString().split(java.util.regex.Pattern.quote(wort), -1).length - 1;
    }

    // ---------- (m) Rollback mit mehreren Dateien ----------

    @Test
    void m_einFehlerInDerMitteRolltAuchMitMehrerenDateienAllesZurueck() throws IOException {
        Long profil = profil("Rauch m");
        IcsDateiListe liste = new IcsDateiListe();
        hinzu(liste, datei("nov.ics", IcsBeispiele.stineNovember()));
        hinzu(liste, datei("icalexport.ics", IcsBeispiele.moodleNovember()));
        IcsVorschau.Plan p = dienst.vorschau(profil, liste.teile(), false);
        IcsVorschau.Zeile letzte = p.zeilen().get(p.zeilen().size() - 1);
        IcsVorschau.waehlen(p, letzte, 987654L, false); // das Modul gibt es nicht: der Fehler kommt nach den ersten Einträgen
        assertThatThrownBy(() -> dienst.uebernehmen(profil, p, Set.of())).isInstanceOf(IllegalArgumentException.class);
        assertThat(kalender.importBestand(profil)).as("nichts wurde gespeichert").isEmpty();
        assertThat(regelRepository.findByStudiengangId(profil)).as("keine Regel").isEmpty();
    }
}
