package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.repository.StudiengangRepository;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.PrognoseService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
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

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A2-B2: Initialen-Kreis (Formular und Leiste), Farbauswahl speichern, Begrüßung, Wunschnote als Startwert der Zielnote und die
 * Rückfrage im Planer. Erfundene Daten, Speicher-Datenbank, fester Tag 15.10.2026.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({StudiengangService.class, StatistikService.class, ModulService.class, KlausurService.class, FehlversuchService.class,
        PlanerService.class, PrognoseService.class, ModulbereichService.class, EinstellungService.class, ProfilKreisTest.FesteUhr.class})
@Tag("ui")
class ProfilKreisTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private StudiengangService service;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private PlanerService planerService;
    @Autowired
    private PrognoseService prognoseService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private StudiengangRepository repository;

    private static <T> T fx(Callable<T> aufgabe) throws Exception {
        CompletableFuture<T> ergebnis = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ergebnis.complete(aufgabe.call());
            } catch (Throwable fehler) {
                ergebnis.completeExceptionally(fehler);
            }
        });
        return ergebnis.get(60, TimeUnit.SECONDS);
    }

    private Studiengang profil(String name) {
        return service.profilAnlegen(name, Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
    }

    private Studiengang laden(Long id) {
        return service.alleProfile().stream().filter(p -> p.getId().equals(id)).findFirst().orElseThrow();
    }

    private ProfilFormular formular(boolean breit) {
        return new ProfilFormular(service, statistikService, p -> { }, () -> { }, p -> true, () -> { }, breit);
    }

    @SuppressWarnings("unchecked")
    private static <T extends Node> T finde(Node wurzel, String selektor) {
        Node knoten = wurzel.lookup(selektor);
        assertThat(knoten).as(selektor).isNotNull();
        return (T) knoten;
    }

    private static String text(Node wurzel, String selektor) {
        return ((Label) finde(wurzel, selektor)).getText();
    }

    private static boolean sichtbar(Node wurzel, String selektor) {
        Node knoten = finde(wurzel, selektor);
        return knoten.isVisible() && knoten.isManaged();
    }

    // ---------- Kreis und Farbwahl ----------

    @Test
    void derKreisFolgtDemNamenUndDerFarbeUndZeigtOhneNamenEinFragezeichen() throws Exception {
        fx(() -> {
            ProfilFormular f = formular(true);
            f.neu();
            assertThat(text(f, "#profil-kreis")).isEqualTo("?");
            assertThat(finde(f, "#profil-kreis").getStyleClass()).contains("avatar", "avatar-gross", "avatar-standard");
            TextField name = finde(f, "#nutzer-name");
            name.setText("Anna");
            assertThat(text(f, "#profil-kreis")).isEqualTo("A");
            name.setText("anna maria berg");
            assertThat(text(f, "#profil-kreis")).isEqualTo("AM");
            AvatarFarbWahl wahl = finde(f, "#avatar-farbwahl");
            wahl.punktVon(3).setSelected(true);
            assertThat(finde(f, "#profil-kreis").getStyleClass()).contains("avatar-3").doesNotContain("avatar-standard");
            name.clear();
            assertThat(text(f, "#profil-kreis")).isEqualTo("?");
            return null;
        });
    }

    @Test
    void dieGewaehltenPunkteTragenEinenHakenUndEinTooltip() throws Exception {
        fx(() -> {
            ProfilFormular f = formular(true);
            f.neu();
            AvatarFarbWahl wahl = finde(f, "#avatar-farbwahl");
            assertThat(wahl.getChildren()).hasSize(7);
            assertThat(wahl.punktVon(null).getText()).isEqualTo("✓");
            wahl.punktVon(2).setSelected(true);
            assertThat(wahl.punktVon(2).getText()).isEqualTo("✓");
            assertThat(wahl.punktVon(null).getText()).isEmpty();
            assertThat(wahl.gewaehlt()).isEqualTo(2);
            assertThat(wahl.punktVon(2).getTooltip().getText()).isEqualTo("Sand");
            // Ein zweiter Klick auf den gewählten Punkt wählt ihn nicht ab.
            wahl.punktVon(2).setSelected(false);
            assertThat(wahl.gewaehlt()).isEqualTo(2);
            return null;
        });
    }

    @Test
    void dieAuswahlWirdBeimNeuAnlegenUndBearbeitenGespeichert() throws Exception {
        boolean angelegt = fx(() -> {
            ProfilFormular f = formular(true);
            f.neu();
            ((TextField) finde(f, "#studiengang-name")).setText("Kreis Neu");
            ((TextField) finde(f, "#nutzer-name")).setText("Berta");
            ((ComboBox<Abschluss>) finde(f, "#abschluss")).setValue(Abschluss.MASTER);
            ((AvatarFarbWahl) finde(f, "#avatar-farbwahl")).punktVon(4).setSelected(true);
            assertThat(f.hatAenderungen()).isTrue();
            return f.speichernOk();
        });
        assertThat(angelegt).isTrue();
        Studiengang neu = service.alleProfile().stream().filter(p -> "Kreis Neu".equals(p.getName())).findFirst().orElseThrow();
        assertThat(neu.getAvatarFarbe()).isEqualTo(4);

        // Bearbeiten: andere Farbe, dann zurück auf Standardgrau (null).
        for (Integer farbe : new Integer[] {1, null}) {
            fx(() -> {
                ProfilFormular f = formular(true);
                f.bearbeiten(laden(neu.getId()));
                AvatarFarbWahl wahl = finde(f, "#avatar-farbwahl");
                assertThat(f.hatAenderungen()).isFalse();
                wahl.punktVon(farbe).setSelected(true);
                assertThat(f.hatAenderungen()).isTrue();
                assertThat(f.speichernOk()).isTrue();
                return null;
            });
            assertThat(laden(neu.getId()).getAvatarFarbe()).isEqualTo(farbe);
        }
        // Wieder geöffnet: die gespeicherte Farbe ist gewählt.
        service.profilDetailsSetzen(neu.getId(), null, null, null, null, 5, HEUTE);
        fx(() -> {
            ProfilFormular f = formular(true);
            f.bearbeiten(laden(neu.getId()));
            assertThat(((AvatarFarbWahl) finde(f, "#avatar-farbwahl")).gewaehlt()).isEqualTo(5);
            assertThat(finde(f, "#profil-kreis").getStyleClass()).contains("avatar-5");
            return null;
        });
    }

    @Test
    void auchDasSchmaleFormularHatKreisUndPunkte() throws Exception {
        fx(() -> {
            ProfilFormular f = formular(false);
            f.neu();
            assertThat(text(f, "#profil-kreis")).isEqualTo("?");
            assertThat(((AvatarFarbWahl) finde(f, "#avatar-farbwahl")).getChildren()).hasSize(7);
            return null;
        });
    }

    // ---------- Begrüßung ----------

    @Test
    void dieBegruessungZeigtSeitUndHochschuleNurWennGesetzt() throws Exception {
        Studiengang ohne = profil("Gruss ohne");
        service.profilAendernMitVerschieben(ohne.getId(), new de.studienplaner.service.ProfilEingabe("Gruss ohne", Abschluss.BACHELOR, 3, 180,
                6, 0, 4, Semesterlage.WINTER, "Carla Dorn"));
        Studiengang mit = profil("Gruss mit");
        service.profilDetailsSetzen(mit.getId(), "Hochschule Beispiel", "2024W", 0, null, null, HEUTE);
        Studiengang nurBeginn = profil("Gruss Beginn");
        service.profilDetailsSetzen(nurBeginn.getId(), null, "2025S", null, null, null, HEUTE);

        fx(() -> {
            ProfilFormular f = formular(true);
            f.bearbeiten(laden(ohne.getId()));
            assertThat(text(f, ".profil-kopf-hallo")).isEqualTo("Hallo, Carla Dorn");
            assertThat(text(f, "#profil-kreis")).isEqualTo("CD");
            assertThat(f.lookupAll(".profil-kopf-zeile")).allMatch(z -> !z.isVisible() && !z.isManaged());

            f.bearbeiten(laden(mit.getId()));
            assertThat(text(f, ".profil-kopf-hallo")).isEqualTo("Hallo");
            assertThat(text(f, "#profil-kreis")).isEqualTo("?");
            assertThat(f.lookupAll(".profil-kopf-zeile").stream().map(n -> ((Label) n).getText()))
                    .containsExactly("Studium seit WiSe 24/25", "Hochschule Beispiel");
            assertThat(f.lookupAll(".profil-kopf-zeile")).allMatch(z -> z.isVisible() && z.isManaged());

            f.bearbeiten(laden(nurBeginn.getId()));
            java.util.List<Node> zeilen = f.lookupAll(".profil-kopf-zeile").stream().toList();
            assertThat(((Label) zeilen.get(0)).getText()).isEqualTo("Studium seit SoSe 25");
            assertThat(zeilen.get(0).isVisible()).isTrue();
            assertThat(zeilen.get(1).isVisible()).isFalse();

            // Der Kopf folgt den Eingaben sofort.
            ((TextField) finde(f, "#hochschule")).setText("Universität Muster");
            assertThat(zeilen.get(1).isVisible()).isTrue();
            assertThat(((Label) zeilen.get(1)).getText()).isEqualTo("Universität Muster");
            ((TextField) finde(f, "#hochschule")).clear();
            assertThat(zeilen.get(1).isVisible()).isFalse();
            return null;
        });
    }

    @Test
    void dieNavigationsleisteZeigtDenKreisNebenDemProfilnamen() throws Exception {
        Studiengang p = profil("Leiste");
        service.profilAendernMitVerschieben(p.getId(), new de.studienplaner.service.ProfilEingabe("Leiste", Abschluss.BACHELOR, 3, 180,
                6, 0, 4, Semesterlage.WINTER, "Emil Falk"));
        service.profilDetailsSetzen(p.getId(), null, null, null, null, 2, HEUTE);
        fx(() -> {
            Navigationsleiste leiste = new Navigationsleiste(z -> { }, () -> { }, () -> { }, () -> { });
            leiste.anzeigen(laden(p.getId()), Navigationsziel.MENUE);
            Label kreis = profilKreis(leiste);
            assertThat(kreis.getText()).isEqualTo("EF");
            assertThat(kreis.getStyleClass()).contains("avatar", "avatar-klein", "avatar-2");
            leiste.anzeigen(profil("Leiste ohne Namen"), Navigationsziel.MENUE);
            assertThat(profilKreis(leiste).getText()).isEqualTo("?");
            return null;
        });
    }

    /** Der Kreis in der Profil-Pille (die Pille trägt ihn als Grafik; ohne Fenster gibt es noch keinen Skin, darum nicht über lookup). */
    private static Label profilKreis(Navigationsleiste leiste) {
        return leiste.lookupAll(".nav-knopf").stream().map(n -> ((javafx.scene.control.Button) n).getGraphic())
                .filter(g -> g instanceof AvatarKreis).map(g -> (Label) g).findFirst().orElseThrow();
    }

    // ---------- Prognose: Wunschnote als Startwert ----------

    @SuppressWarnings("unchecked")
    private PrognoseAnsicht.ZielEintrag zielWert(PrognoseAnsicht ansicht) {
        ansicht.reiterWaehlen(0);
        return ((ComboBox<PrognoseAnsicht.ZielEintrag>) finde(ansicht, "#ziel-auswahl")).getValue();
    }

    @Test
    void dieWunschnoteIstStartwertDerZielnoteUndEineAenderungBleibtInDerPrognose() throws Exception {
        Studiengang p = profil("Beispielfach Sigma");
        service.profilDetailsSetzen(p.getId(), null, null, null, new BigDecimal("2.3"), null, HEUTE);
        fx(() -> {
            PrognoseAnsicht ansicht = new PrognoseAnsicht(prognoseService, modulService, modulbereichService, p.getId());
            PrognoseAnsicht.ZielEintrag start = zielWert(ansicht);
            assertThat(start.waehlbar()).isTrue();
            assertThat(start.stufe()).isEqualByComparingTo("2.3");
            // Eine andere Stufe wählen: gilt nur hier.
            ComboBox<PrognoseAnsicht.ZielEintrag> box = finde(ansicht, "#ziel-auswahl");
            box.setValue(box.getItems().stream().filter(e -> e.waehlbar() && e.stufe().compareTo(new BigDecimal("1.7")) == 0)
                    .findFirst().orElseThrow());
            return null;
        });
        assertThat(service.wunschNote(p.getId())).isEqualByComparingTo("2.3");
        assertThat(laden(p.getId()).getWunschNote()).isEqualByComparingTo("2.3");
        // Runde 14 (B8): Eine neu geöffnete Prognose startet mit der zuletzt gewählten Zielnote (DATEN_ZIELNOTE); die Wunschnote des
        // Profils bleibt unverändert (oben geprüft).
        fx(() -> {
            PrognoseAnsicht neu = new PrognoseAnsicht(prognoseService, modulService, modulbereichService, p.getId());
            assertThat(zielWert(neu).stufe()).isEqualByComparingTo("1.7");
            return null;
        });
    }

    @Test
    void ohneWunschnoteOderAufKeinerStufeBleibtDerPlatzhalter() throws Exception {
        Studiengang leer = profil("Prognose leer");
        Studiengang schief = profil("Prognose schief");
        Studiengang entity = repository.findById(schief.getId()).orElseThrow();
        entity.setWunschNote(new BigDecimal("2.5")); // liegt zwischen 2,3 und 2,7, also auf keiner Stufe
        repository.save(entity);
        assertThat(service.wunschNote(schief.getId())).isNull();
        fx(() -> {
            assertThat(zielWert(new PrognoseAnsicht(prognoseService, modulService, modulbereichService, leer.getId())))
                    .isSameAs(PrognoseAnsicht.PLATZHALTER);
            assertThat(zielWert(new PrognoseAnsicht(prognoseService, modulService, modulbereichService, schief.getId())))
                    .isSameAs(PrognoseAnsicht.PLATZHALTER);
            return null;
        });
    }

    // ---------- Planer: Rückfrage vor dem Zurücksetzen des Studienbeginns ----------

    private PlanerSeite planer(Studiengang p) {
        return new PlanerSeite(modulService, klausurService, statistikService, service, planerService, p, x -> { });
    }

    @SuppressWarnings("unchecked")
    private static ComboBox<Integer> semesterAuswahl(PlanerSeite seite) {
        return (ComboBox<Integer>) finde(seite, ".semester-auswahl");
    }

    @Test
    void mitStudienbeginnFragtDerPlanerUndWeiterSetztDenBeginnZurueck() throws Exception {
        Studiengang p = profil("Planer Weiter");
        service.profilDetailsSetzen(p.getId(), null, "2024W", 0, null, null, HEUTE);
        Studiengang geladen = laden(p.getId());
        int vorher = geladen.getAktuellesSemester();
        int neuesSemester = vorher == 2 ? 3 : 2;
        AtomicInteger fragen = new AtomicInteger();
        fx(() -> {
            PlanerSeite seite = planer(geladen);
            seite.beginnFrage(() -> {
                fragen.incrementAndGet();
                return true;
            });
            semesterAuswahl(seite).setValue(neuesSemester);
            return null;
        });
        assertThat(fragen).hasValue(1);
        Studiengang danach = laden(p.getId());
        assertThat(danach.getStudienbeginn()).isNull();
        assertThat(danach.getAktuellesSemester()).isEqualTo(neuesSemester);
    }

    @Test
    void abbrechenAendertNichtsUndDieAuswahlSpringtZurueck() throws Exception {
        Studiengang p = profil("Beispielfach Lambda");
        service.profilDetailsSetzen(p.getId(), null, "2024W", 0, null, null, HEUTE);
        Studiengang geladen = laden(p.getId());
        int vorher = geladen.getAktuellesSemester();
        int neuesSemester = vorher == 2 ? 3 : 2;
        AtomicInteger fragen = new AtomicInteger();
        Integer angezeigt = fx(() -> {
            PlanerSeite seite = planer(geladen);
            seite.beginnFrage(() -> {
                fragen.incrementAndGet();
                return false;
            });
            semesterAuswahl(seite).setValue(neuesSemester);
            return semesterAuswahl(seite).getValue();
        });
        assertThat(fragen).hasValue(1);
        assertThat(angezeigt).isEqualTo(vorher);
        Studiengang danach = laden(p.getId());
        assertThat(danach.getStudienbeginn()).isEqualTo("2024W");
        assertThat(danach.getAktuellesSemester()).isEqualTo(vorher);
    }

    @Test
    void ohneStudienbeginnKommtKeineRueckfrage() throws Exception {
        Studiengang p = profil("Planer ohne Beginn");
        AtomicInteger fragen = new AtomicInteger();
        fx(() -> {
            PlanerSeite seite = planer(p);
            seite.beginnFrage(() -> {
                fragen.incrementAndGet();
                return false;
            });
            semesterAuswahl(seite).setValue(2);
            return null;
        });
        assertThat(fragen).hasValue(0);
        assertThat(laden(p.getId()).getAktuellesSemester()).isEqualTo(2);
    }
}
