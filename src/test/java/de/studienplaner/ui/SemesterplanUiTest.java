package de.studienplaner.ui;

import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.SemesterplanDaten;
import de.studienplaner.service.SemesterplanKandidat;
import de.studienplaner.service.SemesterplanService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Semester-Planer in der Oberfläche mit dem Beispielprofil (erfundene Daten, Heute 13.11.2026): Gruppen-Fenster mit erfundenem Personennamen
 * (erscheint nirgends), die drei Schritte bei 1280 x 820 ohne „…“ und ohne Scrollen der ganzen Seite (Bilder in target/bilder), Würfeln,
 * Aktivieren und der Übergang zum Lern-Planer.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, SemesterplanService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class,
        KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class,
        EinstellungService.class, ModulbereichService.class, SemesterplanUiTest.Uhr.class})
@Tag("ui")
class SemesterplanUiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon
        }
    }

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-13T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final String GRUPPEN = String.join("\n", "Kleingruppe(n)",
            "Die Veranstaltung ist in die folgenden Kleingruppen aufgeteilt: Beispiel",
            "* Übung zu Beispielmodul - 1", "Erika Beispiel", "Mo, 19. Okt. 2026 [14:00]-Mo, 25. Jan. 2027 [16:00]", "Kleingruppe anzeigen",
            "* Übung zu Beispielmodul - 2", "Erika Beispiel", "Di, 20. Okt. 2026 [10:00]-Di, 26. Jan. 2027 [12:00]",
            "Diese Kleingruppe wird aktuell angezeigt.");

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private SemesterplanService service;
    @Autowired
    private EntwurfService entwuerfe;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService module;
    @Autowired
    private LernplanService lernplanDienst;

    @AfterEach
    void zurueck() {
        SemesterplanAssistent.aktivierenFrage = SemesterplanAssistent.AktivierenDialog::fragen;
        SemesterplanAssistent.lernplanFrage = (t, x) -> Formularbausteine.bestaetigen(t, x, "Lernplan erstellen", "Nein");
    }

    private static List<String> texte(Node wurzel) {
        List<String> liste = new ArrayList<>();
        for (Node n : wurzel.lookupAll("*")) {
            if (n instanceof javafx.scene.control.Labeled l && l.getText() != null) {
                liste.add(l.getText());
            }
            if (n instanceof javafx.scene.control.TextInputControl t && t.getText() != null) {
                liste.add(t.getText());
            }
        }
        return liste;
    }

    @Test
    void gruppenTextOhneNamenDreiSchritteWuerfelnAktivierenUndLernplan() throws Exception {
        Long profil = beispiel.anlegen().profilId();
        List<Long> lernplan = new ArrayList<>();
        int[] lernplanSemester = new int[1];
        SemesterplanAssistent[] a = new SemesterplanAssistent[1];
        imFx(() -> a[0] = new SemesterplanAssistent(service, profil, module.anzeigeNamen(profil), new EntwurfSteuerung(entwuerfe, profil),
                () -> { }, (semester, liste) -> {
                    lernplanSemester[0] = semester;
                    lernplan.addAll(liste);
                }, () -> null));
        imFx(() -> {
            SeitenPruefung.Mass m = SeitenPruefung.pruefeOhneGesamtScroll("Semesterplan Schritt 1", a[0]);
            assertThat(m.gekuerzt()).as("Schritt 1 ohne …").isEmpty();
            TabellenBild.speichern(a[0], "semesterplan-schritt1");
        });

        // Gruppen-Fenster: Text einfügen, einlesen; der Name wird nie gelesen oder angezeigt
        SemesterplanDaten d = a[0].datenFuerTest();
        List<SemesterplanKandidat> kandidaten = service.kandidaten(profil, d.semester).stream().filter(k -> !k.gesperrt()).toList();
        assertThat(kandidaten).isNotEmpty();
        SemesterplanDaten.ModulPlan[] neu = new SemesterplanDaten.ModulPlan[1];
        imFx(() -> {
            GruppenFenster f = GruppenFenster.zeigen(null, "Beispielmodul", d.modulOderNeu(kandidaten.get(0).modulId()), plan -> neu[0] = plan);
            f.eingabeFuerTest().setText(GRUPPEN);
            f.gruppenLesen();
            assertThat(f.eingabeFuerTest().getText()).as("der eingefügte Text bleibt nicht stehen").isEmpty();
            assertThat(f.arbeitFuerTest().gruppen).hasSize(2);
            f.wurzelFuerTest().applyCss();
            assertThat(texte(f.wurzelFuerTest())).noneMatch(t -> t.contains("Erika"));
            TabellenBild.speichern(f.wurzelFuerTest(), "semesterplan-gruppenfenster");
            assertThat(f.hatAenderungen()).isTrue();
            f.wurzelFuerTest().getScene().getWindow().hide();
            d.module.set(d.module.indexOf(d.modulOderNeu(kandidaten.get(0).modulId())), f.arbeitFuerTest());
        });
        assertThat(d.alsText()).doesNotContain("Erika");

        imFx(() -> {
            a[0].geheZu(1);
            assertThat(a[0].aktuellFuerTest()).isEqualTo(1);
            SeitenPruefung.Mass m = SeitenPruefung.pruefeOhneGesamtScroll("Semesterplan Schritt 2", a[0]);
            assertThat(m.gekuerzt()).as("Schritt 2 ohne …").isEmpty();
            TabellenBild.speichern(a[0], "semesterplan-schritt2");
            a[0].geheZu(2);
            assertThat(a[0].aktuellFuerTest()).isEqualTo(2);
            SeitenPruefung.Mass m3 = SeitenPruefung.pruefeOhneGesamtScroll("Semesterplan Schritt 3", a[0]);
            assertThat(m3.gekuerzt()).as("Schritt 3 ohne …").isEmpty();
            TabellenBild.speichern(a[0], "semesterplan-schritt3");
            assertThat(texte(a[0])).noneMatch(t -> t.contains("Erika"));
        });
        assertThat(SemesterplanService.wahl(d)).isNotEmpty();
        String vorher = de.studienplaner.service.SemesterplanVerteiler.signatur(SemesterplanService.wahl(d));
        imFx(() -> a[0].neuWuerfeln());
        String nachher = de.studienplaner.service.SemesterplanVerteiler.signatur(SemesterplanService.wahl(a[0].datenFuerTest()));
        assertThat(nachher).as("Neu würfeln wählt einen anderen Plan (es gibt mehrere Module)").isNotEqualTo(vorher);

        SemesterplanAssistent.aktivierenFrage = semester -> true;
        SemesterplanAssistent.lernplanFrage = (t, x) -> true;
        imFx(() -> a[0].aktivieren());
        assertThat(kalender.semesterplanSerien(profil)).isNotEmpty();
        assertThat(lernplan).as("der Lern-Planer bekommt die Module des Plans").containsExactlyInAnyOrderElementsOf(
                SemesterplanService.wahl(a[0].datenFuerTest()).stream().map(de.studienplaner.service.SemesterplanVerteiler.Wahl::modulId).toList());
        assertThat(a[0].verlassenErlaubt()).as("nach dem Übergang fragt nichts mehr").isTrue();
        // der Lern-Planer öffnet im Semester des Plans (nicht im aktuellen) und hakt genau dessen Module an
        int planSemester = a[0].datenFuerTest().semester;
        assertThat(lernplanSemester[0]).isEqualTo(planSemester);
        int standard = lernplanDienst.neuerEntwurf(profil).semester().nummer();
        int anderes = lernplanDienst.semesterOptionen(profil).stream().mapToInt(w -> w.nummer()).filter(n -> n != standard).findFirst().orElseThrow();
        imFx(() -> {
            LernplanAssistent l = new LernplanAssistent(lernplanDienst, profil, () -> { }, z -> { });
            l.ausSemesterplan(anderes, List.of());
            assertThat(l.entwurfFuerTest().semester().nummer()).as("das Semester des Plans, nicht das vorgewählte").isEqualTo(anderes);
        });
        imFx(() -> {
            LernplanAssistent l = new LernplanAssistent(lernplanDienst, profil, () -> { }, z -> { });
            l.ausSemesterplan(planSemester, lernplan);
            assertThat(l.entwurfFuerTest().semester().nummer()).isEqualTo(planSemester);
            assertThat(l.tabelleFuerTest().getItems()).extracting(LernplanAssistent.ModulZeile::id).containsAll(lernplan);
            assertThat(lernplan).allMatch(id -> l.entwurfFuerTest().angehakt(id));
        });

        // die Listen-Seite zeigt den aktiven Plan
        imFx(() -> {
            SemesterplanSeite seite = new SemesterplanSeite(() -> service.plaene(profil), n -> service.semesterName(profil, n), () -> { },
                    p -> { }, p -> { }, p -> { });
            assertThat(seite.tabelleFuerTest().getItems()).anyMatch(SemesterplanService.PlanZeile::aktiv);
            SeitenPruefung.Mass m = SeitenPruefung.pruefeOhneGesamtScroll("Semesterplan Liste", seite);
            assertThat(m.gekuerzt()).isEmpty();
            TabellenBild.speichern(seite, "semesterplan-liste");
        });
    }
}
