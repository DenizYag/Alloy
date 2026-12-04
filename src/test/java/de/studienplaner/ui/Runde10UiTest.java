package de.studienplaner.ui;

import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LernTimerService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LifestyleService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.ProduktivService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.WunschService;
import de.studienplaner.model.Studiengang;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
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
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** Runde 10 in der Oberfläche, mit dem Beispielprofil und erfundenen Werten (heute 21.11.2026). */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, ProduktivService.class, LernTimerService.class, LebenService.class, LifestyleService.class,
        MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, WunschService.class, de.studienplaner.service.StatistikService.class,
        de.studienplaner.service.SemesterplanService.class, Runde10UiTest.Uhr.class})
@Tag("ui")
class Runde10UiTest {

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
            return Clock.fixed(Instant.parse("2026-11-21T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private StudiengangService studiengaenge;
    @Autowired
    private EinstellungService einstellungen;

    private ProfilSeite profilSeite(Long p, AtomicReference<Studiengang> neu) {
        Studiengang g = studiengaenge.alleProfile().stream().filter(x -> x.getId().equals(p)).findFirst().orElseThrow();
        ProfilSeite s = new ProfilSeite(studiengaenge, einstellungen, g, neu::set, () -> { }, x -> false, () -> { }, m -> { });
        Scene szene = new Scene(new StackPane(s), 1280, 820);
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        s.applyCss();
        s.layout();
        return s;
    }

    /** 1.1: Ein Klick öffnet die Dateiwahl genau einmal; Abbrechen ändert nichts, ein erneutes Auslösen während des Dialogs öffnet keinen zweiten. */
    @Test
    void bildWaehlenAbbrechenOeffnetGenauEinmal() throws Exception {
        Long p = beispiel.anlegen().profilId();
        AtomicInteger aufrufe = new AtomicInteger();
        AtomicReference<ProfilSeite> seite = new AtomicReference<>();
        imFx(() -> {
            ProfilSeite s = profilSeite(p, new AtomicReference<>());
            seite.set(s);
            s.dateiWahlSetzen(() -> {
                aufrufe.incrementAndGet();
                s.bildKnopfFuerTest().fire();
                return Optional.empty();
            });
            s.bildKnopfFuerTest().fire();
        });
        ImportAblaufTest.warten();
        imFx(() -> {
            assertThat(aufrufe.get()).isEqualTo(1);
            assertThat(seite.get().hatAenderungen()).isFalse();
            assertThat(Sprechblase.anzahl()).isZero();
        });
        ImportAblaufTest.warten();
        assertThat(aufrufe.get()).as("nichts kommt wieder").isEqualTo(1);
    }

    /** Runde 16: Das Level steht links direkt unter dem Profilbild, und die Seite (mit Erfolgen) scrollt nicht als Ganzes. */
    @Test
    void profilSeiteLevelUnterBildOhneScrollen() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        imFx(() -> {
            Studiengang g = studiengaenge.alleProfile().stream().filter(x -> x.getId().equals(p)).findFirst().orElseThrow();
            ProfilSeite s = new ProfilSeite(studiengaenge, einstellungen, g, x -> { }, () -> { }, x -> false, () -> { }, m -> { },
                    new de.studienplaner.service.MotivationService.ProfilDaten(java.util.Arrays.stream(de.studienplaner.service.Erfolge.Erfolg.values())
                            .map(e -> new de.studienplaner.service.Erfolge.Abzeichen(e, e.name(), false, null, "fehlt noch", false, 0)).toList(),
                            de.studienplaner.service.AccountLevel.stand(565)));
            javafx.scene.Node seite = Formularbausteine.formularSeite(s);
            SeitenPruefung.pruefeOhneGesamtScroll("Profil mit Level", seite);
            javafx.scene.Node level = s.levelFuerTest();
            javafx.scene.Node bild = s.bildKnopfFuerTest();
            javafx.geometry.Bounds lb = level.localToScene(level.getBoundsInLocal());
            javafx.geometry.Bounds bb = bild.localToScene(bild.getBoundsInLocal());
            assertThat(lb.getMinY()).as("Level unter dem Bild").isGreaterThanOrEqualTo(bb.getMaxY());
            assertThat(lb.getMinX()).as("Level in der linken Spalte").isLessThan(bb.getMaxX() + 200);
            assertThat(lb.getMaxY() - bb.getMaxY()).as("direkt darunter").isLessThan(100);
        });
    }

    /** Runde 17: die Level-Karte zeigt Titel, breiten Balken und beide XP-Texte vollständig; die Seite scrollt nicht. */
    @Test
    void profilSeiteLevelKarteVollstaendigUndBreit() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        imFx(() -> {
            Studiengang g = studiengaenge.alleProfile().stream().filter(x -> x.getId().equals(p)).findFirst().orElseThrow();
            g.setProfilbild(de.studienplaner.service.ProfilBild.beispiel()); // mit Bild ist auch „Bild entfernen“ sichtbar
            ProfilSeite s = new ProfilSeite(studiengaenge, einstellungen, g, x -> { }, () -> { }, x -> false, () -> { }, m -> { },
                    new de.studienplaner.service.MotivationService.ProfilDaten(java.util.List.of(), de.studienplaner.service.AccountLevel.stand(565)));
            javafx.scene.Node seite = Formularbausteine.formularSeite(s);
            SeitenPruefung.pruefeOhneGesamtScroll("Profil mit Level-Karte", seite);
            javafx.scene.layout.VBox karte = s.levelFuerTest();
            java.util.List<javafx.scene.control.Label> texte = karte.lookupAll(".label").stream()
                    .map(javafx.scene.control.Label.class::cast).toList();
            assertThat(texte).extracting(javafx.scene.control.Label::getText).as("Titel, XP, Rest")
                    .contains(de.studienplaner.service.MotivationText.level(de.studienplaner.service.AccountLevel.stand(565).level()))
                    .hasSize(3);
            for (javafx.scene.control.Label l : texte) {
                javafx.scene.text.Text mass = new javafx.scene.text.Text(l.getText());
                mass.setFont(l.getFont());
                assertThat(l.getWidth()).as("nicht abgeschnitten: " + l.getText()).isGreaterThanOrEqualTo(Math.floor(mass.getLayoutBounds().getWidth()));
            }
            assertThat(SeitenPruefung.gekuerzt(karte)).isEmpty();
            javafx.scene.Node balken = karte.lookup(".progress-bar");
            assertThat(balken.getLayoutBounds().getWidth()).as("Balken breit").isGreaterThanOrEqualTo(0.8 * karte.getWidth());
        });
    }

    /** 4.1/4.2: „Profil bearbeiten“ zweispaltig ohne Scrollen; „Bild anpassen“ schneidet zu und gibt das Bild nur mit „Übernehmen“ zurück. */
    @Test
    void profilSeiteZweispaltigUndBildAnpassen() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        AtomicReference<byte[]> neu = new AtomicReference<>();
        imFx(() -> {
            Studiengang g = studiengaenge.alleProfile().stream().filter(x -> x.getId().equals(p)).findFirst().orElseThrow();
            ProfilSeite s = new ProfilSeite(studiengaenge, einstellungen, g, x -> { }, () -> { }, x -> false, () -> { }, m -> { });
            javafx.scene.Node seite = Formularbausteine.formularSeite(s);
            SeitenPruefung.pruefeOhneGesamtScroll("Profil bearbeiten", seite);
            TabellenBild.speichern(seite.getScene().getRoot(), "profil-bearbeiten");
            assertThat(s.kreisFuerTest().getWidth()).as("großer Kreis").isEqualTo(128);
            BildZuschnittFenster f = BildZuschnittFenster.fuerTest(de.studienplaner.service.ProfilBild.beispiel(), neu::set);
            f.zoomFuerTest().setValue(2);
            assertThat(f.wahlFuerTest().zoom()).isEqualTo(2);
            TabellenBild.speichern(f.fensterFuerTest().getScene().getRoot(), "bild-anpassen");
            assertThat(neu.get()).as("erst Übernehmen").isNull();
            f.uebernehmen();
        });
        assertThat(neu.get()).isNotEmpty();
    }

    @Autowired
    private LebenService leben;

    /** 4.4–4.9: jeder Abschnitt passt ohne Scrollen (mit Platz für Kopf und Reiter), kein Feld ist maximal breit; Warnungen blockieren nie. */
    @Test
    void stammdatenOhneScrollenMitFeldbreitenUndWarnungen() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        imFx(() -> {
            StammdatenAnsicht s = new StammdatenAnsicht(leben, studiengaenge, p);
            for (de.studienplaner.service.StammdatenFelder.Abschnitt a : s.abschnitteFuerTest()) {
                s.zeigen(a);
                SeitenPruefung.Mass m = SeitenPruefung.pruefeOhneGesamtScroll(a.titel(), s);
                assertThat(m.inhaltMin() + 110).as(a.titel() + ": Platz für Kopf und Reiter der Einstellungen").isLessThanOrEqualTo(m.sichtbar());
                assertThat(m.gekuerzt()).as(a.titel() + " nichts abgeschnitten").isEmpty();
                TabellenBild.speichern(s.getScene().getRoot(), "stammdaten-" + a.name().toLowerCase());
                for (javafx.scene.Node n : s.seiteFuerTest().lookupAll(".text-input, .combo-box-base")) {
                    if (n.getParent() instanceof javafx.scene.control.ComboBoxBase || n.getParent() instanceof javafx.scene.control.DatePicker) {
                        continue; // das Textfeld in einer Auswahl
                    }
                    assertThat(n.getStyleClass()).as(a.titel() + ": Feldbreite " + n).containsAnyOf("feld-kurz", "feld-mittel", "feld-lang");
                    assertThat(((javafx.scene.layout.Region) n).getWidth()).as(a.titel()).isLessThanOrEqualTo(320);
                }
            }
            s.steuerklasse.setValue(3);
            s.familienstand.setValue(de.studienplaner.service.Stammdaten.Familienstand.LEDIG);
            assertThat(s.warnungenFuerTest()).anyMatch(w -> w.contains("nur für Verheiratete"));
            assertThat(s.speichernFuerTest().fehler()).as("Warnung blockiert nicht").isNull();
            s.kv.setValue(de.studienplaner.service.Stammdaten.Krankenversicherung.PRIVAT);
            assertThat(s.kasse.isDisabled()).isTrue();
            assertThat(s.pkvBeitrag.isDisabled()).isFalse();
            s.kv.setValue(de.studienplaner.service.Stammdaten.Krankenversicherung.GESETZLICH);
            s.kasse.setValue("Techniker Krankenkasse (TK)");
            assertThat(s.zusatzbeitrag.getText()).isEqualTo("2,69");
            assertThat(s.speichern()).isTrue();
        });
    }

    @Autowired
    private ProduktivService produktiv;
    @Autowired
    private LernTimerService timerDienst;

    // Runde 10 (Anforderung geändert, 26.11.): das Widget ist entfernt (Test des Widget-Panels entfällt)

    @Autowired
    private LifestyleService lifestyle;
    @Autowired
    private WunschService wuensche;

    /** Teil 9: auch Lifestyle, Finanzen, Wishlist, Profil und Stammdaten sind im dunklen Design lesbar (Kontrast zur Fläche darunter). */
    @Test
    void lifestyleFinanzenProfilImDunklenDesignLesbar() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        java.util.List<String> probleme = new java.util.ArrayList<>();
        imFx(() -> {
            Studiengang g = studiengaenge.alleProfile().stream().filter(x -> x.getId().equals(p)).findFirst().orElseThrow();
            java.util.Map<String, java.util.function.Supplier<javafx.scene.Node>> seiten = new java.util.LinkedHashMap<>();
            seiten.put("Übersicht", () -> new LifestyleUebersicht(leben, lifestyle, p, z -> { }));
            seiten.put("Gewicht", () -> new GewichtAnsicht(leben, lifestyle, p));
            seiten.put("Körper", () -> new KoerperAnsicht(leben, lifestyle, p, () -> { }));
            seiten.put("Schlaf", () -> new SchlafAnsicht(leben, lifestyle, p));
            seiten.put("Finanzen", () -> new FinanzAnsicht(leben, p));
            seiten.put("Auswertung", () -> new FinanzAuswertung(leben, p));
            seiten.put("Steuern", () -> new FinanzSteuern(leben, p));
            seiten.put("Kredite", () -> new FinanzPrognoseAnsicht(leben, p, true));
            seiten.put("Vermögen", () -> new FinanzPrognoseAnsicht(leben, p, false));
            seiten.put("Wishlist", () -> new WishlistAnsicht(wuensche, p));
            seiten.put("Profil", () -> Formularbausteine.formularSeite(new ProfilSeite(studiengaenge, einstellungen, g, x -> { }, () -> { }, x -> false,
                    () -> { }, m -> { })));
            for (de.studienplaner.service.StammdatenFelder.Abschnitt a : de.studienplaner.service.StammdatenFelder.Abschnitt.values()) {
                seiten.put("Stammdaten " + a.titel(), () -> {
                    StammdatenAnsicht s = new StammdatenAnsicht(leben, studiengaenge, p);
                    s.zeigen(a);
                    return s;
                });
            }
            seiten.forEach((name, seite) -> probleme.addAll(LesbarkeitPruefung.pruefe(name, seite.get())));
        });
        java.nio.file.Files.write(java.nio.file.Path.of("target/lesbarkeit-runde10.txt"), probleme);
        assertThat(probleme).as("unlesbare Texte (target/lesbarkeit-runde10.txt)").isEmpty();
    }

    @Autowired
    private de.studienplaner.service.ModulService module;

    /** Runde 10 (Prüfung 26.11.): Mit Bereich Studium fragt das Onboarding die Pflichtangaben des Studiums ab und legt es gleich an. */
    @Test
    void onboardingMitStudiumLegtDasStudiumAn() throws Exception {
        java.util.concurrent.atomic.AtomicReference<Studiengang> neu = new java.util.concurrent.atomic.AtomicReference<>();
        imFx(() -> {
            OnboardingFenster f = OnboardingFenster.fuerTest(studiengaenge, leben, einstellungen, entwuerfe, neu::set);
            f.weiterFuerTest().knopf().fire();
            f.name.setText("Max Muster");
            f.studiengang.setText("Beispielfach");
            assertThat(f.weiterFuerTest().fehler()).as("ohne Gesamt-Punkte und Regelstudienzeit kein Weiter").isNotNull();
            assertThat(f.pflichtFehlerFuerTest()).containsExactly(f.gesamtLp, f.regelstudienzeit);
            f.weiterFuerTest().knopf().fire();
            assertThat(f.schrittFuerTest()).isEqualTo(1);
            f.gesamtLp.setText("180");
            f.regelstudienzeit.setText("6");
            assertThat(f.weiterFuerTest().fehler()).isNull();
            f.weiterFuerTest().knopf().fire();
            f.weiterFuerTest().knopf().fire();
        });
        assertThat(neu.get()).isNotNull();
        assertThat(neu.get().isStudiumAngelegt()).isTrue();
        assertThat(neu.get().getGesamtCp()).isEqualTo(180);
        assertThat(neu.get().getRegelstudienzeit()).isEqualTo(6);
    }

    /**
     * Runde 10 (Prüfung 26.11.): Profil ohne Studium, Bereich Studium an. Nur Uni-Angaben eintragen speicherte still ohne Studium (Studium
     * blieb gesperrt). Jetzt sind Bezeichnung, Gesamt-Punkte und Regelstudienzeit Pflicht mit rotem Rand und Blase, der Klick springt in den
     * Abschnitt Studium; nach dem Speichern bekommt das Hauptfenster das Profil (Studium angelegt).
     */
    @Test
    void studiumInStammdatenHatPflichtfelderUndMeldetDasProfil() throws Exception {
        Long p = studiengaenge.profilOhneStudium("Max Muster", null).getId();
        java.util.List<Studiengang> gemeldet = new java.util.ArrayList<>();
        imFx(() -> {
            StammdatenAnsicht s = new StammdatenAnsicht(leben, studiengaenge, p);
            s.gespeichertSetzen(gemeldet::add);
            javafx.scene.layout.StackPane wurzel = new javafx.scene.layout.StackPane(s, Sprechblase.installieren());
            new javafx.scene.Scene(wurzel, 1280, 820).getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
            s.zeigen(de.studienplaner.service.StammdatenFelder.Abschnitt.PERSON);
            s.hochschule.setText("Beispiel-Uni");
            wurzel.applyCss();
            wurzel.layout();
            assertThat(s.speichern()).as("ohne Pflichtangaben wird nicht gespeichert").isFalse();
            assertThat(s.pflichtFehlerFuerTest()).containsExactly(s.bezeichnung, s.gesamtLp, s.regelstudienzeit);
            assertThat(s.abschnittFuerTest()).isEqualTo(de.studienplaner.service.StammdatenFelder.Abschnitt.STUDIUM);
            assertThat(wurzel.lookupAll(".sprechblase")).as("Blase je fehlendem Feld").hasSize(3);
            assertThat(studiengaenge.studiumAngelegt(p)).isFalse();

            s.bezeichnung.setText("Beispielfach");
            s.gesamtLp.setText("180");
            s.regelstudienzeit.setText("6");
            assertThat(s.speichern()).isTrue();
        });
        assertThat(studiengaenge.studiumAngelegt(p)).isTrue();
        assertThat(gemeldet).isNotEmpty();
        assertThat(gemeldet.get(gemeldet.size() - 1).isStudiumAngelegt()).as("das Hauptfenster bekommt das Profil mit Studium").isTrue();
    }
    @Autowired
    private de.studienplaner.service.StatistikService statistik;
    @Autowired
    private de.studienplaner.service.SemesterplanService semesterplaene;
    @Autowired
    private de.studienplaner.service.EntwurfService entwuerfe;

    @Autowired
    private de.studienplaner.service.KalenderService kalenderDienst;
    @Autowired
    private de.studienplaner.service.JobService jobDienst;
    @Autowired
    private de.studienplaner.service.KlausurService klausurDienst;

    /** Runde 10 (Rückmeldung): „Animationen“ aus blendet die Sterne aus, an zeigt sie wieder. */
    @Test
    void animationenAusBlendetDieSterneAus() throws Exception {
        java.util.function.BooleanSupplier vorher = Bewegung.an;
        try {
            imFx(() -> {
                SternenHimmel h = new SternenHimmel(200, 100);
                Bewegung.an = () -> false;
                h.laufen();
                assertThat(h.sterneSichtbarFuerTest()).isFalse();
                Bewegung.an = () -> true;
                h.laufen();
                assertThat(h.sterneSichtbarFuerTest()).isTrue();
            });
        } finally {
            Bewegung.an = vorher;
        }
    }

    /** Runde 10 (Rückmeldung): Im Kalender tragen alle Kacheln (auch Material-Pfeile und erledigte) die dunkle Schrift auf Pastell. */
    @Test
    void kalenderKachelnHabenDunkleSchrift() throws Exception {
        Long p = beispiel.anlegen().profilId();
        java.util.List<String> hell = new java.util.ArrayList<>();
        imFx(() -> {
            Studiengang g = studiengaenge.alleProfile().stream().filter(x -> x.getId().equals(p)).findFirst().orElseThrow();
            KalenderAnsicht k = new KalenderAnsicht(kalenderDienst, jobDienst, module, klausurDienst, einstellungen, g, () -> { });
            LesbarkeitPruefung.pruefe("Kalender", k);
            javafx.scene.paint.Color dunkel = Tokenfarbe.von("-token-text-auf-hell");
            k.lookupAll(".label").forEach(n -> {
                javafx.scene.control.Label l = (javafx.scene.control.Label) n;
                if (l.getParent() instanceof javafx.scene.layout.VBox && l.getParent().getParent() instanceof AufgabenTeil && !dunkel.equals(l.getTextFill())) {
                    hell.add(l.getText() + " " + l.getTextFill());
                }
            });
        });
        assertThat(hell).as("Kachel-Titel mit heller Schrift").isEmpty();
    }

    /** Runde 10 (Teil 9): auch Planung, Profilauswahl, Semester-Planer und das Onboarding-Fenster sind im dunklen Design lesbar. */
    @Test
    void restlicheSeitenUndOnboardingImDunklenDesignLesbar() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        java.util.List<String> probleme = new java.util.ArrayList<>();
        imFx(() -> {
            java.util.Map<String, java.util.function.Supplier<javafx.scene.Node>> seiten = new java.util.LinkedHashMap<>();
            seiten.put("Notizen", () -> new NotizenAnsicht(produktiv, p, module.alleModule(p), module.anzeigeNamen(p)));
            seiten.put("Lern-Timer", () -> new LernTimerSeite(new TimerSteuerung(timerDienst), () -> p));
            seiten.put("Semester-Planer", () -> new SemesterplanSeite(() -> semesterplaene.plaene(p), n -> semesterplaene.semesterName(p, n),
                    () -> { }, x -> { }, x -> { }, x -> { }));
            seiten.put("Meine Profile", () -> new ProfilAuswahl(studiengaenge, statistik, () -> { }, x -> { }));
            seiten.forEach((name, seite) -> probleme.addAll(LesbarkeitPruefung.pruefe(name, seite.get())));
            OnboardingFenster f = OnboardingFenster.fuerTest(studiengaenge, leben, einstellungen, entwuerfe, x -> { });
            probleme.addAll(LesbarkeitPruefung.pruefeFenster("Onboarding", f.inhaltFuerTest().getScene()));
            probleme.addAll(LesbarkeitPruefung.pruefeFenster("Konten", KontenFenster.fuerTest(leben, p, () -> { }).fensterFuerTest().getScene()));
            probleme.addAll(LesbarkeitPruefung.pruefeFenster("Ziele", GrenzenFenster.fuerTest(lifestyle, p, () -> { }).fensterFuerTest().getScene()));
            probleme.addAll(LesbarkeitPruefung.pruefeFenster("Zuschnitt",
                    BildZuschnittFenster.fuerTest(de.studienplaner.service.ProfilBild.beispiel(), x -> { }).fensterFuerTest().getScene()));
            javafx.scene.control.Alert frage = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION, "Wirklich löschen?");
            Formularbausteine.stylen(frage.getDialogPane());
            probleme.addAll(LesbarkeitPruefung.pruefeFenster("Rückfrage", frage.getDialogPane().getScene()));
        });
        java.nio.file.Files.write(java.nio.file.Path.of("target/lesbarkeit-rest.txt"), probleme);
        assertThat(probleme).as("unlesbare Texte (target/lesbarkeit-rest.txt)").isEmpty();
    }

    /** 1.2: Mit Profilbild bleibt die Profilfarbe als Ring sichtbar, das Bild liegt innerhalb des Kreises. */
    @Test
    void profilfarbeIstMitBildAlsRingSichtbar() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        imFx(() -> {
            ProfilSeite s = profilSeite(p, new AtomicReference<>());
            s.farbe.punktVon(3).fire();
            s.applyCss();
            s.layout();
            AvatarKreis k = s.kreisFuerTest();
            assertThat(k.getStyleClass()).contains("avatar-3", "avatar-mit-bild");
            assertThat(k.getBorder()).as("Ring").isNotNull();
            javafx.scene.paint.Paint ring = k.getBorder().getStrokes().get(0).getTopStroke();
            javafx.scene.paint.Paint grund = k.getBackground().getFills().get(0).getFill();
            assertThat(ring).as("Ring in der Profilfarbe").isEqualTo(grund);
            javafx.scene.image.ImageView bild = (javafx.scene.image.ImageView) k.getGraphic();
            assertThat(bild.getFitWidth()).as("Bild im Kreis, Ring frei").isLessThan(k.getWidth());
        });
    }
}
