package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Lauf „Wiederkehr“: die gemeldeten Fehler A bis E mit dem Beispielprofil (erfundene Daten), Uhr Do 12.11.2026 17:00, über die Dienst-Methoden, die die
 * Oberfläche aufruft (Materialplan speichern, Wochenplan-Sperre, Kalender-Formular, Nachholen). Jeder Test war vor dem Fix rot.
 */
@DataJpaTest
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class, WiederkehrTest.Uhr.class})
class WiederkehrTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-12T17:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 12);
    private static final LocalDate MO = LocalDate.of(2026, 11, 16);
    private static final LocalDate DI = MO.plusDays(1);
    private static final LocalDate MI = MO.plusDays(2);
    private static final LocalTime ZEHN = LocalTime.of(10, 0);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private MaterialplanService material;
    @Autowired
    private LernplanService lernplan;
    @Autowired
    private NachholenService nachholen;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;
    @Autowired
    private EinstellungService einstellung;

    private Long profil;
    private Long duplikat;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
        duplikat = modulService.alleModule(profil).stream().filter(m -> "Beispielduplikat".equals(m.name())).findFirst().orElseThrow().id();
        einstellung.setzen(profil, Option.LERN_FENSTER_ENDE, 23);
        einstellung.setzen(profil, Option.LERN_TAGESLIMIT, 10);
        // Das Beispielprofil belegt Mo 16.11. ab 10:00 und Di 17.11. ab 8:00 (Vorlesung, Lerneinheiten, Arbeit mit Abstand); ab 5:00 bleibt Di früh Platz.
        einstellung.setzen(profil, Option.LERN_FENSTER_BEGINN, 5);
    }

    /** Die Eingabe der Meldung: Übungsblätter 1, Montag 10:00, 12.11.2026 bis 18.02.2027, jede Woche, Frist 1 Tag. */
    private static Materialtermine.Eingabe szenario() {
        return new Materialtermine.Eingabe(HEUTE, LocalDate.of(2027, 2, 18), 1, 1,
                List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 0, DayOfWeek.MONDAY, ZEHN),
                        Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 0, DayOfWeek.MONDAY, ZEHN),
                        Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 1, DayOfWeek.MONDAY, ZEHN)), List.of());
    }

    /** Der Beispiel-Lernplan (er enthält das Modul) im Lern-Planer bearbeitet, „Stoff einplanen“ für das Modul An: das ist Schritt 2 der Meldung. */
    private LernplanEntwurf entwurf() {
        LernplanEntwurf e = lernplan.entwurfVon(lernplan.plaene(profil).stream().filter(LernplanPlan::aktiv).findFirst().orElseThrow().id());
        e.setMaterialModul(duplikat, true);
        return e;
    }

    private List<KalenderTermin> einheitenAndererModule() {
        return kalender.termineImZeitraum(profil, HEUTE.minusDays(200), HEUTE.plusDays(200)).stream()
                .filter(t -> t.art() == KalenderArt.LERNEINHEIT && !"Beispielduplikat".equals(t.modulName())).toList();
    }

    // ---------------------------------------------------------------- A

    @Test
    void a_schritt2HatPlatzDannMeldetSpeichernNieKeinPlatzUndAendertNurDiesesModul() {
        material.speichern(profil, duplikat, szenario());
        Map<LernplanAnalyse.Einheit, MaterialPlatzierung.Stueck> schritt2 = lernplan.materialStuecke(profil, entwurf());
        assertThat(schritt2.values()).as("Schritt 2 zeigt einen Platz für Blatt 1").anyMatch(s -> "Blatt 1".equals(s.titel()) && s.modulId() == duplikat);
        List<KalenderTermin> andereVorher = einheitenAndererModule();

        MaterialplanService.Ergebnis erneut = material.speichern(profil, duplikat, szenario());

        assertThat(erneut.meldung()).doesNotContain("kein").doesNotContain("Platz");
        assertThat(erneut.einheiten()).as("Blatt 1 bekommt seine Einheit").isEqualTo(1);
        assertThat(erneut.ohnePlatz()).isZero();
        KalenderTermin einheit = kalender.termineImZeitraum(profil, MO, DI).stream().filter(t -> "Blatt 1 bearbeiten".equals(t.titel())).findFirst().orElseThrow();
        assertThat(einheit.start()).as("im Fenster Mo 10:00 bis Di 10:00").isAfterOrEqualTo(MO.atTime(ZEHN));
        assertThat(einheit.ende()).isBeforeOrEqualTo(DI.atTime(ZEHN));
        assertThat(einheitenAndererModule()).as("Einheiten anderer Module bleiben").isEqualTo(andereVorher);
    }

    @Test
    void a_ohnePlatzNenntDieMeldungDenKonkretenGrund() {
        einstellung.setzen(profil, Option.LERN_FREIE_TAGE, (1 << 0) | (1 << 1)); // Montag und Dienstag lernfrei

        MaterialplanService.Ergebnis ergebnis = material.speichern(profil, duplikat, szenario());

        assertThat(ergebnis.ohnePlatz()).isEqualTo(1);
        assertThat(ergebnis.meldung()).contains("Blatt 1").contains(VerteilerText.GRUND_LERNFREI);
    }

    // ---------------------------------------------------------------- B: alle drei Einstiege

    @Test
    void b_schritt2SperrtAusserhalbUndWarntImFensterNichtUeberDieAbgabe() {
        material.speichern(profil, duplikat, szenario());
        LernplanEntwurf e = entwurf();
        LernplanAnalyse.Einheit gezeigt = lernplan.materialStuecke(profil, e).entrySet().stream()
                .filter(x -> "Blatt 1".equals(x.getValue().titel())).findFirst().orElseThrow().getKey();

        assertThat(lernplan.verschiebenSperre(profil, e, gezeigt, new LernplanAnalyse.Einheit(duplikat, MI, 14 * 60, gezeigt.dauerMinuten()))).isPresent();
        assertThat(lernplan.verschiebenSperre(profil, e, gezeigt, new LernplanAnalyse.Einheit(duplikat, MO, 8 * 60, gezeigt.dauerMinuten()))).isPresent();
        LernplanAnalyse.Einheit amAbgabetag = new LernplanAnalyse.Einheit(duplikat, DI, 8 * 60, gezeigt.dauerMinuten());
        // Lauf Regeln-Anzeigen: Die Abgabe sperrt nicht (endet um 10:00); der Termin, der dort ab 8:00 liegt, sperrt jetzt hart (eine Prüfung für alle Wege).
        assertThat(lernplan.verschiebenSperre(profil, e, gezeigt, amAbgabetag)).as("endet um 10:00: die Abgabe sperrt nicht").contains(VerteilerText.TERMIN);
        assertThat(lernplan.verschiebenPruefen(profil, e, gezeigt, amAbgabetag)).as("keine falsche Warnung zur Abgabe").noneMatch(w -> w.contains("abzugeben"));
    }

    /** Ein Blatt (Mo 10:00 bis Di 10:00) mit seiner Einheit „Blatt 7 bearbeiten“ Mo 14:00 bis 16:00, beide im Kalender. */
    private Long blattMitEinheit(String titel, LocalDate freigabe, LocalDate abgabe, LocalDate einheitTag) {
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.UEBUNGSBLATT, titel, duplikat, null, null, null, null, null, null, null, null,
                ZEHN, null, null, abgabe, ZEHN, freigabe));
        return kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.LERNEINHEIT, titel + " bearbeiten", duplikat, null, null, Set.of(einheitTag.getDayOfWeek()),
                LocalTime.of(14, 0), LocalTime.of(16, 0), einheitTag, einheitTag, null, null, null, null, null, null), true).id();
    }

    private static KalenderEingabe einheitAm(String titel, Long modul, LocalDate tag, LocalTime von, LocalTime bis) {
        return new KalenderEingabe(KalenderArt.LERNEINHEIT, titel, modul, null, null, Set.of(tag.getDayOfWeek()), von, bis, tag, tag, null, null, null, null, null, null);
    }

    @Test
    void b_kalenderFormularSperrtAusserhalbDesFensters() {
        Long id = blattMitEinheit("Blatt 7", MO, DI, MO);

        assertThatThrownBy(() -> kalender.eintragAendern(id, einheitAm("Blatt 7 bearbeiten", duplikat, MI, LocalTime.of(14, 0), LocalTime.of(16, 0)), true))
                .isInstanceOf(IllegalArgumentException.class).hasMessage(MaterialplanText.sperreNachAbgabe("Blatt 7", DI, ZEHN));
        assertThatThrownBy(() -> kalender.vorkommenVerschieben(id, MO, LocalDate.of(2026, 11, 13)))
                .isInstanceOf(IllegalArgumentException.class).hasMessage(MaterialplanText.sperreVorFreigabe("Blatt 7", MO, ZEHN));
        kalender.eintragAendern(id, einheitAm("Blatt 7 bearbeiten", duplikat, DI, LocalTime.of(8, 0), ZEHN), true); // im Fenster: erlaubt
        assertThat(kalender.termineImZeitraum(profil, DI, DI).stream().filter(t -> t.eintragId().equals(id))).hasSize(1);
    }

    @Test
    void b_lernPlanerHeuteNachholenSperrtAusserhalbUndErlaubtNachVorbeigegangenerFrist() {
        Long id = blattMitEinheit("Blatt 7", MO, DI, MO);
        NachholenService.Ueberfaellig u = new NachholenService.Ueberfaellig(id, duplikat, "Beispielduplikat", "Blatt 7 bearbeiten", MO.atTime(14, 0), 120, null);

        assertThatThrownBy(() -> nachholen.verschieben(profil, List.of(new NachholenService.Vorschlag(u, new LernplanAnalyse.Einheit(duplikat, MI, 14 * 60, 120)))))
                .isInstanceOf(IllegalArgumentException.class).hasMessage(MaterialplanText.sperreNachAbgabe("Blatt 7", DI, ZEHN));

        // Frist schon vorbei (Blatt 8, Abgabe Di 10.11.): Die überfällige Einheit wird über die Frist hinaus nachgeholt.
        blattMitEinheit("Blatt 8", LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 9));
        List<NachholenService.Vorschlag> vorschau = nachholen.vorschau(profil).stream().filter(v -> v.einheit().titel().startsWith("Blatt 8")).toList();
        assertThat(vorschau).hasSize(1);
        assertThat(nachholen.verschieben(profil, vorschau)).isEqualTo(1);
    }

    // ---------------------------------------------------------------- C

    /** Die Zeilen der Karte (Blätter als „Blatt n nachholen“) gegen die Zeilen des Dialogs und die Zahl der Box. */
    private void karteGleichDialog() {
        List<String> karte = nachholen.ueberfaelligeZeilen(profil).stream()
                .map(z -> z.termin().art() == KalenderArt.UEBUNGSBLATT ? MaterialplanText.nachholTitel(z.titel()) : z.titel()).sorted().toList();
        List<String> dialog = nachholen.vorschau(profil, NachholenService.Ab.HEUTE, false).vorschlaege().stream().map(v -> v.einheit().titel()).sorted().toList();
        assertThat(dialog).as("Dialog-Zeilen = Karte").isEqualTo(karte);
        assertThat(nachholen.fortschritt(profil).ueberfaellig()).as("Box").isEqualTo(karte.size());
        assertThat(nachholen.ueberfaellige(profil)).as("Knopf der Karte").hasSize(karte.size());
    }

    @Test
    void c_karteUeberfaelligGleichDialogZeilenUndBlattBekommtNachholZeileMitPlatz() {
        // „Blatt 2 · bis 10:00“: Abgabe heute 10:00, seine Einheit lag heute davor und ist nicht abgehakt
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.UEBUNGSBLATT, "Blatt 2", duplikat, null, null, null, null, null, null, null, null,
                ZEHN, null, null, HEUTE, ZEHN, HEUTE.minusDays(1)));
        kalender.eintragAnlegen(profil, einheitAm("Blatt 2 bearbeiten", duplikat, HEUTE, LocalTime.of(8, 0), ZEHN), true);

        karteGleichDialog();
        NachholenService.Vorschlag blatt2 = nachholen.vorschau(profil, NachholenService.Ab.HEUTE, false).vorschlaege().stream()
                .filter(v -> "Blatt 2 nachholen".equals(v.einheit().titel())).findFirst().orElseThrow();
        assertThat(blatt2.neu()).as("neuer Platz").isNotNull();
        assertThat(blatt2.neuBeginn()).isAfterOrEqualTo(LocalDateTime.of(HEUTE, LocalTime.of(17, 0)));

        nachholen.verschieben(profil, List.of(blatt2));
        karteGleichDialog();
    }

    // ---------------------------------------------------------------- D und E: Texte

    @Test
    void d_nachholenTexteSindKurz() {
        assertThat(LernHeuteText.NACHHOLEN_ERKLAERUNG).isEqualTo("Überfällige Einheiten bekommen neue Termine. Es wird nichts gelöscht.");
        for (String warnung : List.of(LernHeuteText.keinPlatzWarnung(1), LernHeuteText.keinPlatzWarnung(3), LernHeuteText.limitWarnung(2),
                LernHeuteText.heuteKeinPlatz(VerteilerText.GRUND_TAGESLIMIT), LernHeuteText.verschobenTeilweise(1, 1))) {
            assertThat(warnung.split("\\. ")).as(warnung).hasSizeLessThanOrEqualTo(warnung.startsWith("Eine Einheit verschoben") ? 2 : 1);
            assertThat(warnung).doesNotContain("…").hasSizeLessThanOrEqualTo(80);
        }
        assertThat(LernHeuteText.verschobenTeilweise(1, 1)).isEqualTo("Eine Einheit verschoben. 1 Einheit hat keinen Platz.");
    }

    @Test
    void e_semesterTexteKommenNurAusSemesterlage() throws Exception {
        Path main = Path.of("src/main/java/de/studienplaner");
        Set<String> erlaubt = Set.of("Semesterlage.java", "KlausurTerminParser.java"); // Parser liest und schreibt den Importtext „WiSe 26/27“
        try (Stream<Path> dateien = Files.walk(main)) {
            List<String> treffer = dateien.filter(p -> p.toString().endsWith(".java") && !erlaubt.contains(p.getFileName().toString())).filter(p -> {
                try {
                    return Files.readAllLines(p).stream().map(z -> z.replaceAll("\\s//\\s.*$", "").strip()).filter(z -> !z.startsWith("*") && !z.startsWith("/")).anyMatch(z -> z.matches(".*\"[^\"]*(WiSe|SoSe|Jedes Semester)[^\"]*\".*"));
                } catch (java.io.IOException ex) {
                    throw new IllegalStateException(ex);
                }
            }).map(p -> p.getFileName().toString()).collect(Collectors.toList());
            assertThat(treffer).as("harte Semester-Texte außerhalb von Semesterlage").isEmpty();
        }
        // Befund, kein Fehler: Die Spalte „Angeboten“ der Beispielmodule mit BEIDE zeigt „Jedes Semester“
        assertThat(modulService.alleModule(profil).stream().filter(m -> "Beispielduplikat".equals(m.name())).findFirst().orElseThrow().semesterTyp().getAnzeigename())
                .isEqualTo("Jedes Semester");
    }
}
