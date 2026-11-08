package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.ui.FormularAuswahl.Antwort;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Seitenwechsel bei einem offenen Formular mit ungültigen Pflichtfeldern (alle Formular-Typen, "Automatisch zwischenspeichern" an und
 * aus): Es erscheinen NIE Blasen und NIE rote Meldungen, und der Wechsel ist nie ohne Ausweg blockiert. Gültig und geändert wird
 * gespeichert (Option an) bzw. gefragt (Option aus); ungültig und geändert fragt "Änderungen verwerfen?" (Verwerfen oder Zurück);
 * ungültig und unverändert wechselt still. Blasen gibt es erst nach dem Klick auf den Knopf. Erfundene Daten, Speicher-Datenbank.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KlausurService.class, StatistikService.class, ModulbereichService.class})
@Tag("ui")
class SeitenwechselFehlerTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private JobService jobService;
    @Autowired
    private StatistikService statistikService;

    private final AtomicInteger speichernFrage = new AtomicInteger();
    private final AtomicInteger verwerfenFrage = new AtomicInteger();
    private final AtomicInteger verworfen = new AtomicInteger();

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

    @AfterEach
    void aufraeumen() throws Exception {
        AutoSpeichern.an = () -> false;
        FormularAuswahl.standardFrage = AenderungenDialog::fragen;
        FormularAuswahl.verwerfenFrage = AenderungenDialog::verwerfenFragen;
        fx(() -> {
            Sprechblase.schliessen();
            FormularAuswahl.waechterZuruecksetzen();
            return null;
        });
    }

    /** Ein Formular im Fenster mit Blasenebene und wie der Seitenwechsel es fragt. */
    private record Fall(String name, Parent formular, StackPane huelle, Supplier<Boolean> hatAenderungen, Supplier<Boolean> verlassen) {

        Button speichern() {
            return formular.lookupAll(".button").stream().filter(n -> sichtbar(n) && n instanceof Button b
                            && Set.of("Speichern", "Aktualisieren", "Einplanen").contains(b.getText()))
                    .map(n -> (Button) n).findFirst().orElseThrow(() -> new AssertionError(name + ": kein Speichern-Knopf"));
        }

        List<String> blasen() {
            return FehlerkonzeptHilfe.blasen(huelle);
        }

        /** Die sichtbaren Felder mit rotem Rand. */
        List<Node> randen() {
            return formular.lookupAll("." + FehlerZelle.KLASSE).stream().filter(SeitenwechselFehlerTest::sichtbar).toList();
        }

        /** Eine Eingabe, die das Formular ändert, aber nicht gültig macht (letztes freies Textfeld: ein optionales). */
        void aendern() {
            if (name.equals("Modulbereich")) { // der Name ist das einzige freie Feld: ihn zu füllen machte das Formular gültig
                TextField mindest = formular.lookupAll(".text-field").stream().filter(n -> n instanceof TextField t && "0".equals(t.getText()))
                        .map(n -> (TextField) n).findFirst().orElseThrow();
                mindest.setText("5");
                return;
            }
            List<TextField> frei = formular.lookupAll(".text-field").stream().filter(n -> sichtbar(n) && n instanceof TextField t && t.isEditable()
                            && !imComboOderDatum(t) && (t.getText() == null || t.getText().isBlank()))
                    .map(n -> (TextField) n).toList();
            assertThat(frei).as(name + ": freies Textfeld").isNotEmpty();
            for (int i = frei.size() - 1; i >= 0 && !hatAenderungen.get(); i--) { // Zahlenfelder nehmen den Text nicht an
                frei.get(i).setText("Beispiel");
            }
        }
    }

    private static boolean imComboOderDatum(Node knoten) {
        for (Node n = knoten.getParent(); n != null; n = n.getParent()) {
            if (n instanceof ComboBoxBase<?>) {
                return true;
            }
        }
        return false;
    }

    private static boolean sichtbar(Node knoten) {
        for (Node n = knoten; n != null; n = n.getParent()) {
            if (!n.isVisible()) {
                return false;
            }
        }
        return true;
    }

    private Fall fall(String name, Parent formular, Supplier<Boolean> hatAenderungen, Supplier<Boolean> verlassen) {
        return fall(name, formular, hatAenderungen, verlassen, () -> { });
    }

    /** @param oeffnen öffnet das Formular im Fenster (erst wenn es in einer Szene steht, wie in der App) */
    private Fall fall(String name, Parent formular, Supplier<Boolean> hatAenderungen, Supplier<Boolean> verlassen, Runnable oeffnen) {
        StackPane huelle = new StackPane(formular, Sprechblase.installieren());
        Scene szene = new Scene(huelle, 1280, 820);
        szene.getStylesheets().add(Sprechblase.class.getResource("/studienplaner.css").toExternalForm());
        oeffnen.run();
        huelle.applyCss();
        huelle.layout();
        return new Fall(name, formular, huelle, hatAenderungen, verlassen);
    }

    private Fall tracker(String name, TrackerFormular formular) {
        return fall(name, (Parent) formular.knoten(), formular::hatAenderungen,
                () -> FormularAuswahl.pruefen(formular::hatAenderungen, formular::speichern, verworfen::incrementAndGet).weiter());
    }

    private Studiengang profil(String name) {
        return studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
    }

    /** Alle Formular-Typen, jeweils frisch und ungültig. */
    private List<Fall> alleFormulare() {
        return alleFormulare(true);
    }

    /**
     * @param kalenderMitArt die Art zu wählen zählt im Kalender-Formular schon als Änderung; ohne Art ist es unverändert (und hat keinen
     *                       Speichern-Knopf)
     */
    private List<Fall> alleFormulare(boolean kalenderMitArt) {
        Studiengang p = profil("Wechsel Alle");
        Long bereich = modulbereichService.modulbereichAnlegen(p.getId(), "Pflicht", 12, true, null, null, 0).getId();
        modulService.modulAnlegen(p.getId(), "Beispielmodul", 6, 1, bereich, Semesterlage.BEIDE, false, null);

        ModulAnsicht modul = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p);
        ModulbereichAnsicht bereichAnsicht = new ModulbereichAnsicht(modulbereichService, statistikService, p);
        KalenderFormular kal = new KalenderFormular(kalender, jobService, p.getId(), List.of(), kalender.semesterOptionen(p.getId()),
                () -> { }, () -> { }, () -> 90);
        EinsatzFormular einsatz = new EinsatzFormular(jobService, p.getId(), List.of(), false, text -> { }, () -> { }, () -> { });
        VersuchFormular versuch = new VersuchFormular(modulService, klausurService, p, VersuchFormular.Layout.SEITENPANEL,
                text -> { }, () -> { }, null);
        ProfilFormular profilFormular = new ProfilFormular(studiengangService, statistikService, x -> { }, () -> { }, x -> true,
                () -> { }, true);

        List<Fall> faelle = new java.util.ArrayList<>();
        faelle.add(tracker("Job-Profil", new JobFormular(jobService, p.getId(), text -> { }, () -> { }, id -> { })));
        faelle.add(tracker("Buchung", new BuchungFormular(jobService, 1L, "Beispieljob", null, LocalDate.of(2026, 10, 15), text -> { },
                () -> { }, () -> { })));
        faelle.add(fall("Einsatz", einsatz, einsatz::hatAenderungen,
                () -> FormularAuswahl.pruefen(einsatz::hatAenderungen, einsatz::speichern, verworfen::incrementAndGet).weiter(),
                () -> einsatz.neu(null, LocalDate.of(2026, 10, 15))));
        faelle.add(fall("Kalender", kal, kal::hatAenderungen,
                () -> FormularAuswahl.pruefen(kal::hatAenderungen, kal::speichern, verworfen::incrementAndGet).weiter(),
                () -> {
                    if (kalenderMitArt) {
                        kal.artWaehlenFuerTest(de.studienplaner.model.KalenderArt.VORLESUNG);
                    }
                }));
        faelle.add(fall("Versuch", versuch, versuch::hatAenderungen,
                () -> FormularAuswahl.pruefen(versuch::hatAenderungen, versuch::speichern, verworfen::incrementAndGet).weiter(),
                () -> versuch.neuMitKandidaten(modulService.einplanKandidaten(p.getId()), (Integer) null)));
        faelle.add(fall("Modul", modul, modul::hatAenderungen, modul::verlassenErlaubt, modul::neuesModul));
        faelle.add(fall("Modulbereich", bereichAnsicht, bereichAnsicht::hatAenderungen, bereichAnsicht::verlassenErlaubt,
                bereichAnsicht::neuerBereichFuerTest));
        faelle.add(fall("Profil", profilFormular, profilFormular::hatAenderungen, profilFormular::verlassenErlaubt, profilFormular::neu));
        return faelle;
    }

    private void fragenZaehlen(boolean verwerfenAntwort) {
        FormularAuswahl.standardFrage = () -> {
            speichernFrage.incrementAndGet();
            return Antwort.SPEICHERN;
        };
        FormularAuswahl.verwerfenFrage = () -> {
            verwerfenFrage.incrementAndGet();
            return verwerfenAntwort;
        };
    }

    private void zuruecksetzenFuerNaechstenWechsel() {
        FormularAuswahl.waechterZuruecksetzen();
        Sprechblase.schliessen();
    }

    // ---------- ungültig und geändert: fragt "verwerfen?", nie Blasen, nie Gefängnis ----------

    @Test
    void ungueltigUndGeaendertFragtVerwerfenOhneBlasenBeiOptionAnUndAus() throws Exception {
        for (boolean auto : new boolean[] {true, false}) {
            AutoSpeichern.an = () -> auto;
            fx(() -> {
                for (Fall f : alleFormulare()) {
                    String wer = f.name() + (auto ? " (Auto an)" : " (Auto aus)");
                    f.aendern();
                    assertThat(f.hatAenderungen().get()).as(wer + ": geändert").isTrue();
                    assertThat(FehlerkonzeptHilfe.grau(f.speichern())).as(wer + ": ungültig, Knopf grau").isTrue();

                    // Zurück: man bleibt, aber nichts wird gezeigt
                    speichernFrage.set(0);
                    verwerfenFrage.set(0);
                    verworfen.set(0);
                    fragenZaehlen(false);
                    long vorher = Statusband.gezaehlt();
                    assertThat(f.verlassen().get()).as(wer + ": Zurück bleibt").isFalse();
                    assertThat(verwerfenFrage.get()).as(wer + ": eine Frage 'verwerfen?'").isEqualTo(1);
                    assertThat(speichernFrage.get()).as(wer + ": nie 'speichern?' bei einem ungültigen Formular").isZero();
                    assertThat(f.blasen()).as(wer + ": keine Blase beim Wechsel").isEmpty();
                    assertThat(Sprechblase.anzahl()).as(wer + ": keine Blase").isZero();
                    assertThat(Statusband.gezaehlt()).as(wer + ": keine Fehlermeldung").isEqualTo(vorher);
                    assertThat(f.hatAenderungen().get()).as(wer + ": Eingaben bleiben stehen").isTrue();

                    // Verwerfen: Der Ausweg ist immer da
                    zuruecksetzenFuerNaechstenWechsel();
                    fragenZaehlen(true);
                    assertThat(f.verlassen().get()).as(wer + ": Verwerfen lässt den Wechsel zu").isTrue();
                    assertThat(f.blasen()).as(wer + ": auch beim Verwerfen keine Blase").isEmpty();
                    assertThat(Statusband.gezaehlt()).as(wer + ": auch beim Verwerfen keine Meldung").isEqualTo(vorher);
                    zuruecksetzenFuerNaechstenWechsel();
                }
                return null;
            });
        }
    }

    // ---------- ungültig und unverändert: stilles Wechseln ----------

    @Test
    void ungueltigUndUnveraendertWechseltStillBeiOptionAnUndAus() throws Exception {
        for (boolean auto : new boolean[] {true, false}) {
            AutoSpeichern.an = () -> auto;
            fx(() -> {
                for (Fall f : alleFormulare(false)) {
                    String wer = f.name() + (auto ? " (Auto an)" : " (Auto aus)");
                    assertThat(f.hatAenderungen().get()).as(wer + ": nichts geändert").isFalse();
                    if (!f.name().equals("Kalender")) { // ohne Art gibt es im Kalender-Formular noch keinen Knopf
                        assertThat(FehlerkonzeptHilfe.grau(f.speichern())).as(wer + ": ungültig").isTrue();
                    }
                    fragenZaehlen(false);
                    speichernFrage.set(0);
                    verwerfenFrage.set(0);
                    long vorher = Statusband.gezaehlt();
                    assertThat(f.verlassen().get()).as(wer + ": stilles Wechseln").isTrue();
                    assertThat(speichernFrage.get() + verwerfenFrage.get()).as(wer + ": keine Frage").isZero();
                    assertThat(f.blasen()).as(wer + ": keine Blase").isEmpty();
                    assertThat(Statusband.gezaehlt()).as(wer + ": keine Meldung").isEqualTo(vorher);
                    zuruecksetzenFuerNaechstenWechsel();
                }
                return null;
            });
        }
    }

    // ---------- gültig und geändert: speichert (Auto an) bzw. fragt "speichern?" (Auto aus) ----------

    @Test
    void gueltigUndGeaendertSpeichertBeiOptionAnUndFragtBeiOptionAus() throws Exception {
        Studiengang p = profil("Wechsel gueltig");
        for (boolean auto : new boolean[] {true, false}) {
            AutoSpeichern.an = () -> auto;
            fx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                int[] gespeichert = new int[1];
                ProfilFormular formular = new ProfilFormular(studiengangService, statistikService, x -> gespeichert[0]++, () -> { },
                        x -> true, () -> { }, true);
                Fall f = fall("Profil gültig", formular, formular::hatAenderungen, formular::verlassenErlaubt);
                formular.neu();
                f.speichern().fire(); // Blasen zeigen (der Klick), dann alle Pflichtfelder füllen
                for (Node feld : f.formular().lookupAll("." + FehlerZelle.KLASSE).stream().toList()) {
                    if (feld instanceof TextField text && (text.getText() == null || text.getText().isBlank())) {
                        text.setText("Beispiel " + (auto ? "A" : "B"));
                    } else if (feld instanceof javafx.scene.control.ComboBox<?> box && box.getValue() == null && !box.getItems().isEmpty()) {
                        box.getSelectionModel().select(0);
                    }
                }
                Sprechblase.schliessen();
                assertThat(FehlerkonzeptHilfe.grau(f.speichern())).as("jetzt gültig").isFalse();
                assertThat(f.hatAenderungen().get()).isTrue();

                fragenZaehlen(false);
                speichernFrage.set(0);
                verwerfenFrage.set(0);
                boolean weiter = f.verlassen().get();
                assertThat(verwerfenFrage.get()).as("gültig: nie 'verwerfen?'").isZero();
                if (auto) {
                    assertThat(weiter).isTrue();
                    assertThat(speichernFrage.get()).as("Option an: still gespeichert, keine Frage").isZero();
                    assertThat(gespeichert[0]).as("gespeichert").isEqualTo(1);
                } else {
                    assertThat(weiter).isTrue(); // die Testantwort ist "Speichern"
                    assertThat(speichernFrage.get()).as("Option aus: 'Änderungen speichern?'").isEqualTo(1);
                    assertThat(gespeichert[0]).as("gespeichert").isEqualTo(1);
                }
                return null;
            });
        }
        assertThat(p).isNotNull();
    }

    // ---------- Blasen erst nach dem Klick ----------

    @Test
    void blasenErscheinenNurNachDemKlickAufDenKnopf() throws Exception {
        AutoSpeichern.an = () -> true;
        fx(() -> {
            for (Fall f : alleFormulare()) {
                f.aendern();
                fragenZaehlen(false);
                f.verlassen().get();
                assertThat(f.blasen()).as(f.name() + ": beim Wechsel keine Blase").isEmpty();
                zuruecksetzenFuerNaechstenWechsel();
                f.speichern().fire();
                assertThat(f.blasen()).as(f.name() + ": nach dem Klick Blasen").isNotEmpty();
                zuruecksetzenFuerNaechstenWechsel();
            }
            return null;
        });
    }

    // ---------- Unberührt = neutral ----------

    @Test
    void neueFormulareSindUnberuehrtNeutralOhneRoterRand() throws Exception {
        fx(() -> {
            for (Fall f : alleFormulare()) {
                assertThat(f.randen()).as(f.name() + ": beim Öffnen kein roter Rand").isEmpty();
                assertThat(FehlerkonzeptHilfe.grau(f.speichern())).as(f.name() + ": Knopf trotzdem grau und klickbar").isTrue();
                assertThat(f.blasen()).as(f.name() + ": keine Blase").isEmpty();
            }
            return null;
        });
    }

    @Test
    void derRandErscheintErstNachBeruehrungOderKlickUndAmAnfangEinesNeuenFormularsIstErWeg() throws Exception {
        Studiengang p = profil("Neutral Beruehrung");
        fx(() -> {
            ProfilFormular formular = new ProfilFormular(studiengangService, statistikService, x -> { }, () -> { }, x -> true, () -> { }, true);
            Fall f = fall("Profil", formular, formular::hatAenderungen, formular::verlassenErlaubt, formular::neu);
            Node name = formular.lookup("#studiengang-name");
            Node nutzer = formular.lookup("#nutzer-name");
            assertThat(f.randen()).isEmpty();

            // berührt und leer gelassen: nur dieses Feld bekommt den Rand
            FehlerKonzept.beruehren(name);
            assertThat(f.randen()).containsExactly(name);

            // der Klick: alle Felder mit Fehler
            f.speichern().fire();
            assertThat(f.randen()).contains(name, nutzer).hasSizeGreaterThan(1);

            // ein neues Formular beginnt wieder neutral
            Sprechblase.schliessen();
            formular.neu();
            f.formular().applyCss();
            assertThat(f.randen()).as("nach dem Neuöffnen wieder neutral").isEmpty();
            return null;
        });
        assertThat(p).isNotNull();
    }

    /** Ein Feld, das das Formular selbst fokussiert, zählt nicht; erst wenn der Nutzer hineinklickt und es leer verlässt. */
    @Test
    void dasVerlassenEinesBedientenFeldesBerueht() throws Exception {
        fx(() -> {
            ProfilFormular formular = new ProfilFormular(studiengangService, statistikService, x -> { }, () -> { }, x -> true, () -> { }, true);
            Fall f = fall("Profil", formular, formular::hatAenderungen, formular::verlassenErlaubt, formular::neu);
            Node name = formular.lookup("#studiengang-name");
            Node nutzer = formular.lookup("#nutzer-name");

            nutzer.requestFocus(); // Fokus vom Formular gesetzt
            name.requestFocus();
            assertThat(f.randen()).as("ohne Bedienung kein Rand").isEmpty();

            javafx.event.Event.fireEvent(name, new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0,
                    javafx.scene.input.MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, true, false, false, null));
            nutzer.requestFocus(); // der Nutzer hat in "name" geklickt und es leer verlassen
            assertThat(f.randen()).as("bedient und leer verlassen: Rand").containsExactly(name);
            return null;
        });
    }

    /** Ein Dropdown aufklappen und ohne Auswahl wieder schließen ist keine Berührung; erst eine Auswahl, die danach geleert wird, oder der Klick. */
    @Test
    @SuppressWarnings("unchecked")
    void einDropdownAufklappenUndSchliessenOhneAuswahlBeruehrtNichtErstEineGeleerteAuswahlOderDerKlick() throws Exception {
        fx(() -> {
            ProfilFormular formular = new ProfilFormular(studiengangService, statistikService, x -> { }, () -> { }, x -> true, () -> { }, true);
            Fall f = fall("Profil", formular, formular::hatAenderungen, formular::verlassenErlaubt, formular::neu);
            ComboBox<Abschluss> abschluss = (ComboBox<Abschluss>) formular.lookup("#abschluss");
            Node nutzer = formular.lookup("#nutzer-name");

            abschluss.requestFocus();
            javafx.event.Event.fireEvent(abschluss, new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0,
                    javafx.scene.input.MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, true, false, false, null));
            abschluss.show();
            abschluss.hide();
            nutzer.requestFocus(); // aufgeklappt, nichts gewählt, wieder verlassen
            assertThat(f.randen()).as("Dropdown nur aufgeklappt: kein Rand").doesNotContain(abschluss);

            abschluss.requestFocus();
            abschluss.setValue(Abschluss.BACHELOR); // eine Auswahl
            abschluss.setValue(null); // und wieder geleert
            assertThat(f.randen()).as("gewählt und geleert: Rand").contains(abschluss);

            // ein neues Formular: nur der Klick auf Speichern zeigt den Rand
            formular.neu();
            f.formular().applyCss();
            assertThat(f.randen()).doesNotContain(abschluss);
            f.speichern().fire();
            assertThat(f.randen()).as("nach dem Klick: Rand").contains(abschluss);
            return null;
        });
    }

    /** Die sieben Knöpfe teilen sich die ganze Breite der Zeile, der Fehlerrahmen schließt genau mit dem letzten Knopf ab, nichts scrollt bei 1280 x 820. */
    @Test
    void dieWochentageZeileFuelltDieBreiteGleichmaessigUndDerRahmenSchliesstExaktAb() throws Exception {
        Studiengang p = profil("Wochentage");
        fx(() -> {
            KalenderFormular kal = new KalenderFormular(kalender, jobService, p.getId(), List.of(), kalender.semesterOptionen(p.getId()),
                    () -> { }, () -> { }, () -> 90);
            kal.artWaehlenFuerTest(de.studienplaner.model.KalenderArt.VORLESUNG);
            Fall f = fall("Kalender", kal, kal::hatAenderungen, () -> true);
            f.speichern().fire(); // ohne Wochentag: Fehlerrand an der Zeile
            Sprechblase.schliessen();
            f.formular().applyCss();
            ((Parent) f.formular()).layout();

            List<Node> knoepfe = f.formular().lookupAll(".tages-knopf").stream().filter(SeitenwechselFehlerTest::sichtbar).toList();
            assertThat(knoepfe).as("sieben Wochentage").hasSize(7);
            javafx.scene.layout.HBox zeile = (javafx.scene.layout.HBox) knoepfe.get(0).getParent();
            assertThat(f.randen()).as("die Zeile trägt den Fehlerrand").contains(zeile);
            double erste = ((javafx.scene.control.ButtonBase) knoepfe.get(0)).getWidth();
            for (Node k : knoepfe) {
                assertThat(((javafx.scene.control.ButtonBase) k).getWidth()).as("gleich breit").isCloseTo(erste, org.assertj.core.data.Offset.offset(1.0));
            }
            assertThat(erste).as("breiter als vorher (36 px), die Zeile ist gefüllt").isGreaterThan(36);
            Node letzter = knoepfe.get(6);
            double rechts = letzter.getBoundsInParent().getMaxX() + zeile.getInsets().getRight();
            assertThat(rechts).as("der Rahmen schließt exakt mit dem letzten Knopf ab").isCloseTo(zeile.getWidth(), org.assertj.core.data.Offset.offset(1.0));
            double links = knoepfe.get(0).getBoundsInParent().getMinX() - zeile.getInsets().getLeft();
            assertThat(links).as("links schließt der Rahmen auch exakt ab").isCloseTo(0.0, org.assertj.core.data.Offset.offset(1.0));
            SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll("Kalender-Formular mit Wochentage-Fehlerrand", kal);
            assertThat(mass.gekuerzt()).as("nichts gekürzt, kein Scrollen bei 1280 x 820").isEmpty();
            return null;
        });
    }

    @Test
    void einGespeicherterDatensatzMitLeeremPflichtfeldHatSofortDenRand() throws Exception {
        Studiengang ohneName = studiengangService.profilAnlegen("Ohne Dein Name", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        fx(() -> {
            ProfilFormular formular = new ProfilFormular(studiengangService, statistikService, x -> { }, () -> { }, x -> true, () -> { }, true);
            Fall f = fall("Profil bearbeiten", formular, formular::hatAenderungen, formular::verlassenErlaubt,
                    () -> formular.bearbeiten(studiengangService.alleProfile().stream().filter(s -> s.getId().equals(ohneName.getId()))
                            .findFirst().orElseThrow()));
            assertThat(f.randen()).as("bestehend: Rand sofort").containsExactly(formular.lookup("#nutzer-name"));
            assertThat(f.blasen()).as("aber keine Blase vor dem Klick").isEmpty();
            return null;
        });
    }

    // ---------- die reine Entscheidung (ohne Formular) ----------

    @Test
    void dieReineEntscheidungKenntDenAusweg() throws Exception {
        fx(() -> {
            // ungültig und geändert, Option an: Das Speichern weist ab (still), dann kommt die Frage
            AutoSpeichern.an = () -> true;
            Statusband.gezaehlt();
            fragenZaehlen(false);
            FormularAuswahl.Ergebnis bleiben = FormularAuswahl.pruefen(true, () -> {
                FehlerKonzept.amKnopf("Es fehlt etwas.", null);
                return false;
            }, verworfen::incrementAndGet);
            assertThat(bleiben).isEqualTo(FormularAuswahl.Ergebnis.BLEIBEN);
            assertThat(verwerfenFrage.get()).isEqualTo(1);
            assertThat(verworfen.get()).isZero();

            zuruecksetzenFuerNaechstenWechsel();
            fragenZaehlen(true);
            FormularAuswahl.Ergebnis weg = FormularAuswahl.pruefen(true, () -> {
                FehlerKonzept.amKnopf("Es fehlt etwas.", null);
                return false;
            }, verworfen::incrementAndGet);
            assertThat(weg).isEqualTo(FormularAuswahl.Ergebnis.VERWORFEN);
            assertThat(weg.weiter()).isTrue();
            assertThat(verworfen.get()).isEqualTo(1);
            return null;
        });
    }
}
