package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.LagenVerschiebung;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.Notenrechnung;
import de.studienplaner.service.ProfilEingabe;
import de.studienplaner.service.VersuchZeile;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.Studienverlauf;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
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

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Profil-Formular (A2-B1): Breite und kein Scrollen bei 1280 x 820 (beide Zustände), Studienbeginn-Liste mit "Ältere anzeigen" (echte Auswahlliste im Fenster),
 * Ein- und Ausblenden der alten Felder, Hinweis, Speichern der neuen Felder, altes Profil unverändert, kein Import-Entwurf.
 * Fester Tag: 15.10.2026 (Wintersemester 2026/27); erfundene Daten, Speicher-Datenbank.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({StudiengangService.class, StatistikService.class, ModulService.class, ProfilFormularTest.FesteUhr.class,
        de.studienplaner.service.KlausurService.class, de.studienplaner.service.FehlversuchService.class})
@Tag("ui")
class ProfilFormularTest {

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

    private ProfilFormular neuesFormular(boolean breit) {
        return new ProfilFormular(service, statistikService, p -> { }, () -> { }, p -> true, () -> { }, breit);
    }

    private Studiengang profil(String name) {
        // Mit Namen: "Dein Name" ist im Profilformular Pflicht, sonst ließe sich ein geöffnetes Profil nicht speichern.
        return service.profilAnlegen(name, Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER, "Beispielname");
    }

    @SuppressWarnings("unchecked")
    private static <T extends Node> T finde(Node wurzel, String id) {
        Node knoten = wurzel.lookup("#" + id);
        assertThat(knoten).as("Feld " + id).isNotNull();
        return (T) knoten;
    }

    private static ComboBox<Studienverlauf.Eintrag> beginnBox(Node wurzel) {
        return finde(wurzel, "studienbeginn");
    }

    private static void waehleBeginn(ProfilFormular f, String wert) {
        ComboBox<Studienverlauf.Eintrag> box = beginnBox(f);
        box.setValue(box.getItems().stream().filter(e -> wert.equals(e.wert())).findFirst().orElseThrow());
    }

    // ---------- Breite und kein Scrollen ----------

    @Test
    void dasBreiteFormularIstEineMittigeSpalteUndScrolltNichtInBeidenZustaenden() throws Exception {
        Studiengang ohne = profil("Breite ohne Beginn");
        Studiengang mit = profil("Breite mit Beginn");
        service.profilDetailsSetzen(mit.getId(), "Hochschule Beispiel", "2024W", 2, new BigDecimal("2.0"), null, HEUTE);
        Studiengang geladen = service.alleProfile().stream().filter(p -> p.getId().equals(mit.getId())).findFirst().orElseThrow();

        for (Studiengang p : new Studiengang[] {ohne, geladen}) {
            String zustand = p == ohne ? "ohne Studienbeginn" : "mit Studienbeginn";
            double[] messwerte = fx(() -> {
                ProfilFormular formular = neuesFormular(true);
                formular.bearbeiten(p);
                var seite = Formularbausteine.formularSeite(formular);
                SeitenPruefung.Mass mass = SeitenPruefung.pruefe("Profil bearbeiten " + zustand, seite);
                double mitteFormular = formular.localToScene(formular.getLayoutBounds()).getCenterX();
                Scene szene = seite.getScene();
                return new double[] {formular.getWidth(), mitteFormular, szene.getWidth() / 2, mass.inhaltMin(), mass.sichtbar()};
            });
            assertThat(messwerte[0]).as(zustand + ": Breite der Spalte").isBetween(559.0, 560.5);
            assertThat(messwerte[1]).as(zustand + ": mittig").isCloseTo(messwerte[2], org.assertj.core.data.Offset.offset(1.5));
            assertThat(messwerte[3]).as(zustand + ": Inhalt " + messwerte[3] + " passt in die sichtbare Höhe " + messwerte[4])
                    .isLessThanOrEqualTo(messwerte[4] + 1);
        }
    }

    @Test
    void imSchmalenFeldFuelltDasFormularDenPlatzUndRagtNichtHinaus() throws Exception {
        double[] breiten = fx(() -> {
            ProfilFormular formular = neuesFormular(false);
            formular.neu();
            StackPane huelle = new StackPane(formular);
            Scene szene = new Scene(huelle, TrackerRechts.BREITE, 820);
            szene.getStylesheets().add(ProfilFormularTest.class.getResource("/studienplaner.css").toExternalForm());
            for (int i = 0; i < 3; i++) {
                huelle.applyCss();
                huelle.layout();
            }
            double rechtsterRand = 0;
            for (Node feld : formular.lookupAll(".text-field")) {
                rechtsterRand = Math.max(rechtsterRand, feld.localToScene(feld.getLayoutBounds()).getMaxX());
            }
            return new double[] {formular.getWidth(), rechtsterRand};
        });
        assertThat(breiten[0]).isLessThanOrEqualTo(TrackerRechts.BREITE);
        assertThat(breiten[1]).as("kein Feld ragt über das Panel").isLessThanOrEqualTo(TrackerRechts.BREITE + 0.5);
    }

    // ---------- Studienbeginn-Liste ----------

    @Test
    void dieListeStartetMitDerRegelstudienzeitUndHatAelterAnzeigenAlsLetztenEintragOhnePlatzhalterEintrag() throws Exception {
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.neu();
            ComboBox<Studienverlauf.Eintrag> box = beginnBox(f);
            assertThat(box.getValue()).isNull();
            assertThat(box.getPromptText()).isEqualTo("Wähle deinen Studienbeginn");
            // Regelstudienzeit 6: das kommende Halbjahr, das heutige (WiSe 26/27) und fünf davor, dann "Ältere anzeigen"
            assertThat(box.getItems()).hasSize(8);
            assertThat(box.getItems().get(0).wert()).isEqualTo("2027S");
            assertThat(box.getItems().get(1).text()).isEqualTo("WiSe 26/27");
            assertThat(box.getItems().get(6).wert()).isEqualTo("2024S");
            assertThat(box.getItems().subList(0, 7)).allMatch(e -> Studienverlauf.beginn(e.wert()) != null);
            assertThat(box.getItems().get(7).text()).isEqualTo("Ältere anzeigen");
            assertThat(box.getItems().get(7).waehlbar()).isFalse();
            // eine andere Regelstudienzeit ändert die Länge
            ((TextField) finde(f, "regelstudienzeit")).setText("4");
            assertThat(box.getItems()).hasSize(6);
            return null;
        });
    }

    @Test
    void einGespeicherterAeltererBeginnBleibtBeimOeffnenGewaehlt() throws Exception {
        Studiengang p = profil("Alter Beginn");
        service.profilDetailsSetzen(p.getId(), null, "2019W", null, null, null, HEUTE);
        Studiengang geladen = service.alleProfile().stream().filter(s -> s.getId().equals(p.getId())).findFirst().orElseThrow();
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.bearbeiten(geladen);
            assertThat(beginnBox(f).getValue()).isNotNull();
            assertThat(beginnBox(f).getValue().wert()).isEqualTo("2019W");
            assertThat(beginnBox(f).getItems()).as("der ältere Beginn steht als eigener Eintrag vor \"Ältere anzeigen\"").hasSize(9)
                    .contains(beginnBox(f).getValue());
            assertThat(beginnBox(f).getItems().get(7).wert()).isEqualTo("2019W");
            return null;
        });
    }

    // ---------- "Ältere anzeigen": echte Auswahlliste in einem Fenster ----------



    private static void warteBis(BooleanSupplier bedingung, String was) throws Exception {
        long ende = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!fx(bedingung::getAsBoolean)) {
            assertThat(System.nanoTime()).as("Zeitlimit: " + was).isLessThan(ende);
            Thread.sleep(25);
        }
    }

    private static ListView<?> popupListe(ComboBox<?> box) {
        return (ListView<?>) ((ComboBoxListViewSkin<?>) box.getSkin()).getPopupContent();
    }

    /** Die Zelle der Liste, die {@code treffer} entspricht (die Liste baut nur sichtbare Zeilen; vorher ans Ende scrollen). */
    @SuppressWarnings("unchecked")
    private static ListCell<Studienverlauf.Eintrag> zelle(ComboBox<Studienverlauf.Eintrag> box,
                                                          java.util.function.Predicate<Studienverlauf.Eintrag> treffer) {
        ListView<?> liste = popupListe(box);
        for (Node n : liste.lookupAll(".list-cell")) {
            ListCell<Studienverlauf.Eintrag> z = (ListCell<Studienverlauf.Eintrag>) n;
            if (z.getItem() != null && treffer.test(z.getItem())) {
                return z;
            }
        }
        return null;
    }

    /** Ein Klick in die Mitte des Knotens (Koordinaten im Popup-Fenster, wie bei der Maus): Drücken, Loslassen, Klick. */
    /** Wahr nur, solange {@link #klick} feuert: Alles andere, was im Testfenster ankommt, ist echte Mauseingabe des Rechners. */
    private static boolean eigenerKlick;

    /**
     * Ursache des gelegentlichen Fehlschlags: Das Testfenster liegt auf dem echten Bildschirm. Ein echtes Loslassen der Maus
     * (Aufrufkette WinApplication.runLoop, View.notifyMouse) schloss die Liste ({@code ComboBoxListViewSkin} blendet beim Loslassen
     * über einer Zelle aus), mitten im Test. Der Test klickt nur synthetisch; echte Mausereignisse werden hier verworfen.
     */
    private static void fremdeMausSperren(Node wurzel) {
        wurzel.addEventFilter(MouseEvent.ANY, e -> {
            if (!eigenerKlick && e.getEventType() != MouseEvent.MOUSE_MOVED && e.getEventType() != MouseEvent.MOUSE_ENTERED
                    && e.getEventType() != MouseEvent.MOUSE_EXITED && e.getEventType() != MouseEvent.MOUSE_ENTERED_TARGET
                    && e.getEventType() != MouseEvent.MOUSE_EXITED_TARGET) {
                e.consume();
            }
        });
    }

    private static void klick(Node knoten) {
        eigenerKlick = true;
        try {
            klickFeuern(knoten);
        } finally {
            eigenerKlick = false;
        }
    }

    private static void klickFeuern(Node knoten) {
        javafx.geometry.Point2D mitte = knoten.localToScene(knoten.getLayoutBounds().getWidth() / 2, knoten.getLayoutBounds().getHeight() / 2);
        for (EventType<MouseEvent> typ : List.of(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED)) {
            Event.fireEvent(knoten, new MouseEvent(typ, mitte.getX(), mitte.getY(), mitte.getX(), mitte.getY(), MouseButton.PRIMARY, 1,
                    false, false, false, false, typ == MouseEvent.MOUSE_PRESSED, false, false, false, false, true, null));
        }
    }

    /** Öffnet die Liste des Studienbeginns im echten Fenster; {@code fenster[0]} zum Schließen. */
    private ComboBox<Studienverlauf.Eintrag> oeffne(Stage[] fenster) throws Exception {
        return oeffne(fenster, "studienbeginn");
    }

    /** Öffnet die Liste des Felds mit dieser Id im echten Fenster. */
    private ComboBox<Studienverlauf.Eintrag> oeffne(Stage[] fenster, String id) throws Exception {
        ComboBox<Studienverlauf.Eintrag> box = fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.neu();
            fenster[0] = new Stage();
            Scene szene = new Scene(new StackPane(Formularbausteine.formularSeite(f)), 800, 820);
            szene.getStylesheets().add(ProfilFormularTest.class.getResource("/studienplaner.css").toExternalForm());
            fenster[0].setScene(szene);
            fenster[0].show();
            ComboBox<Studienverlauf.Eintrag> b = finde(f, id);
            b.show();
            return b;
        });
        // Bedingungs-Warten: Die Liste steht da UND der Klick-Filter von "Ältere anzeigen" ist eingebaut (sonst klickt der Test zu früh)
        warteBis(() -> box.isShowing() && box.getSkin() instanceof ComboBoxListViewSkin<?> skin && skin.getPopupContent() != null
                && skin.getPopupContent().getScene() != null
                && Boolean.TRUE.equals(skin.getPopupContent().getScene().getRoot().getProperties().get("mehr-filter"))
                && zelle(box, e -> true) != null, "Liste sichtbar");
        fx(() -> {
            fremdeMausSperren(fenster[0].getScene().getRoot());
            fremdeMausSperren(popupListe(box).getScene().getRoot());
            // Kein Ausblenden von selbst (Fokus- oder Mauseingriff von außen): Der Test schließt die Liste ausdrücklich (hide, Esc).
            if (popupListe(box).getScene().getWindow() instanceof javafx.stage.PopupWindow popup) {
                popup.setAutoHide(false);
            }
            return null;
        });
        return box;
    }

    private static void schliesse(Stage[] fenster) throws Exception {
        fx(() -> {
            fenster[0].close();
            return null;
        });
    }

    /** Klickt auf "Ältere anzeigen" (die Zelle steht nach dem Scrollen ans Ende da) und prüft, dass die Liste gewachsen ist. */
    private void klickeAelterAnzeigen(ComboBox<Studienverlauf.Eintrag> box) throws Exception {
        int vorher = fx(() -> box.getItems().size());
        fx(() -> {
            popupListe(box).scrollTo(box.getItems().size() - 1);
            return null;
        });
        // Bei längeren Listen bleibt scrollTo knapp vor dem Ende stehen (JavaFX rechnet mit geschätzten Zellhöhen): ans Ende ziehen.
        warteBis(() -> {
            popupListe(box).scrollTo(box.getItems().size() - 1);
            if (popupListe(box).lookup(".virtual-flow") instanceof javafx.scene.control.skin.VirtualFlow<?> fluss) {
                fluss.setPosition(1.0); // wie das Ziehen der Bildlaufleiste ans Ende
            }
            return zelle(box, e -> !e.waehlbar()) != null;
        }, "Zelle Ältere anzeigen (offen=" + fx(box::isShowing) + ", Einträge=" + fx(() -> box.getItems().size()) + ")");
        fx(() -> {
            klick(zelle(box, e -> !e.waehlbar()));
            return null;
        });
        assertThat(fx(() -> box.getItems().size())).as("die Liste ist gewachsen").isGreaterThan(vorher);
    }

    @Test
    void zweiKlicksAufAelterAnzeigenHaengenVierHalbjahreAnUndDieListeBleibtOffen() throws Exception {
        Stage[] fenster = new Stage[1];
        ComboBox<Studienverlauf.Eintrag> box = oeffne(fenster);
        try {
            klickeAelterAnzeigen(box);
            assertThat(fx(box::isShowing)).as("nach dem 1. Klick bleibt die Liste offen").isTrue();
            assertThat(fx(() -> box.getItems().size())).isEqualTo(7 + 2 + 1);
            klickeAelterAnzeigen(box);
            assertThat(fx(box::isShowing)).as("nach dem 2. Klick bleibt die Liste offen").isTrue();
            List<Studienverlauf.Eintrag> items = fx(() -> List.copyOf(box.getItems()));
            assertThat(items).hasSize(7 + 4 + 1);
            assertThat(items.get(0).wert()).isEqualTo("2027S");
            assertThat(items.get(10).wert()).isEqualTo("2022S"); // vier Halbjahre unter 2024S
            assertThat(items.get(11).waehlbar()).isFalse();
            assertThat(fx(box::getValue)).as("Ältere anzeigen ist nie eine Auswahl").isNull();
        } finally {
            schliesse(fenster);
        }
    }

    @Test
    void wegklickenOderEscapeOhneAuswahlSetztDieListeAufDieRegelstudienzeitZurueck() throws Exception {
        Stage[] fenster = new Stage[1];
        ComboBox<Studienverlauf.Eintrag> box = oeffne(fenster);
        try {
            klickeAelterAnzeigen(box);
            assertThat(fx(() -> box.getItems().size())).isEqualTo(10);
            fx(() -> {
                Event.fireEvent(popupListe(box), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false));
                return null;
            });
            warteBis(() -> !box.isShowing(), "Liste schließt mit Escape");
            assertThat(fx(() -> box.getItems().size())).as("Escape ohne Auswahl: wieder die Regelstudienzeit").isEqualTo(8);
            assertThat(fx(box::getValue)).isNull();

            fx(() -> {
                box.show();
                return null;
            });
            warteBis(() -> box.isShowing() && zelle(box, e -> true) != null, "Liste wieder offen");
            klickeAelterAnzeigen(box);
            fx(() -> {
                box.hide(); // Wegklicken
                return null;
            });
            warteBis(() -> !box.isShowing(), "Liste schließt beim Wegklicken");
            assertThat(fx(() -> box.getItems().size())).as("Wegklicken ohne Auswahl").isEqualTo(8);
        } finally {
            schliesse(fenster);
        }
    }

    @Test
    void eineGewaehlteAuswahlAusDerErweitertenListeBleibtAlsEintragErhalten() throws Exception {
        Stage[] fenster = new Stage[1];
        ComboBox<Studienverlauf.Eintrag> box = oeffne(fenster);
        try {
            klickeAelterAnzeigen(box);
            klickeAelterAnzeigen(box);
            fx(() -> {
                popupListe(box).scrollTo(box.getItems().size() - 1);
                return null;
            });
            warteBis(() -> zelle(box, e -> "2023W".equals(e.wert())) != null, "Zelle 2023W");
            fx(() -> {
                klick(zelle(box, e -> "2023W".equals(e.wert())));
                return null;
            });
            warteBis(() -> !box.isShowing(), "Liste schließt nach der Auswahl");
            assertThat(fx(() -> box.getValue().wert())).isEqualTo("2023W");
            List<Studienverlauf.Eintrag> items = fx(() -> List.copyOf(box.getItems()));
            assertThat(items).as("Regelstudienzeit-Liste, der gewählte Beginn als eigener Eintrag, dann Ältere anzeigen").hasSize(9);
            assertThat(items.get(7).wert()).isEqualTo("2023W");
            assertThat(items.get(8).waehlbar()).isFalse();
        } finally {
            schliesse(fenster);
        }
    }

    @Test
    void dieObergrenzeIstSemesterZwanzigDannVerschwindetDerEintrag() throws Exception {
        Stage[] fenster = new Stage[1];
        ComboBox<Studienverlauf.Eintrag> box = oeffne(fenster);
        try {
            // 7 Einträge + je Klick 2 = 21 (das kommende Halbjahr plus 20 Fachsemester): nach 7 Klicks ist Schluss.
            for (int i = 0; i < 7; i++) {
                assertThat(fx(() -> box.getItems().stream().anyMatch(e -> !e.waehlbar()))).as("vor Klick " + (i + 1)).isTrue();
                klickeAelterAnzeigen(box);
            }
            List<Studienverlauf.Eintrag> items = fx(() -> List.copyOf(box.getItems()));
            assertThat(items).hasSize(21).allMatch(Studienverlauf.Eintrag::waehlbar);
            assertThat(fx(box::isShowing)).isTrue();
        } finally {
            schliesse(fenster);
        }
    }

    @Test
    void wirdAelterAnzeigenPerTastaturGewaehltBleibtDerAlteWertUndDieListeWaechst() throws Exception {
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.neu();
            ComboBox<Studienverlauf.Eintrag> box = beginnBox(f);
            waehleBeginn(f, "2025W");
            Studienverlauf.Eintrag mehr = box.getItems().get(box.getItems().size() - 1);
            assertThat(mehr.waehlbar()).isFalse();
            box.setValue(mehr);
            assertThat(box.getValue().wert()).isEqualTo("2025W");
            assertThat(box.getItems()).hasSize(10);
            return null;
        });
    }

    // ---------- Aktuelles Semester als Dropdown (ohne Studienbeginn) ----------

    private static ComboBox<Studienverlauf.Eintrag> semesterBox(Node wurzel) {
        return finde(wurzel, "aktuelles-semester");
    }

    @Test
    void ohneStudienbeginnStehtEinDropdownMitDenSemesternStattDesZahlenfelds() throws Exception {
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.neu();
            ComboBox<Studienverlauf.Eintrag> box = semesterBox(f);
            assertThat(box.getPromptText()).isEqualTo("Wähle dein aktuelles Semester");
            assertThat(box.getValue().wert()).as("Startwert wie bisher: Semester 1").isEqualTo("1");
            assertThat(box.getItems()).as("S1 bis Regelstudienzeit plus 4, dann Weitere anzeigen").hasSize(11);
            assertThat(box.getItems().get(0).text()).isEqualTo("S1 WiSe 26/27 (aktuell)");
            assertThat(box.getItems().get(1).text()).isEqualTo("S2 SoSe 27");
            assertThat(box.getItems().get(10).text()).isEqualTo("Weitere anzeigen");
            assertThat(((Node) finde(f, "alte-semester")).isVisible()).isTrue();
            assertThat(f.lookupAll(".text-field").stream().map(Node::getId)).doesNotContain("aktuelles-semester");
            ((TextField) finde(f, "regelstudienzeit")).setText("4");
            assertThat(box.getItems()).as("Regelstudienzeit 4: S1 bis S8").hasSize(9);
            assertThat(box.getValue().wert()).isEqualTo("1");
            return null;
        });
    }

    @Test
    void einLagenwechselBautDieNamenSofortNeuUndDieAuswahlBleibt() throws Exception {
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.neu();
            ComboBox<Studienverlauf.Eintrag> box = semesterBox(f);
            box.setValue(box.getItems().get(2));
            assertThat(box.getValue().text()).isEqualTo("S3 WiSe 27/28");
            ((RadioButton) finde(f, "erste-lage-sommer")).setSelected(true);
            assertThat(box.getValue().wert()).as("die Nummer bleibt").isEqualTo("3");
            assertThat(box.getValue().text()).isEqualTo("S3 SoSe 27");
            assertThat(box.getItems().get(0).text()).isEqualTo("S1 SoSe 26");
            assertThat(box.getItems().get(1).text()).isEqualTo("S2 WiSe 26/27 (aktuell)");
            ((RadioButton) finde(f, "erste-lage-winter")).setSelected(true);
            assertThat(box.getValue().text()).isEqualTo("S3 WiSe 27/28");
            return null;
        });
    }

    @Test
    @SuppressWarnings("unchecked")
    void dieAuswahlWirdAlsNummerGespeichert() throws Exception {
        Studiengang[] angelegt = new Studiengang[1];
        fx(() -> {
            ProfilFormular f = new ProfilFormular(service, statistikService, p -> angelegt[0] = p, () -> { }, p -> true, () -> { }, true);
            f.neu();
            ((TextField) finde(f, "nutzer-name")).setText("Beispielname"); // Pflichtfeld
            ((TextField) finde(f, "studiengang-name")).setText("Dropdown speichern");
            ((ComboBox<Abschluss>) finde(f, "abschluss")).setValue(Abschluss.BACHELOR);
            ComboBox<Studienverlauf.Eintrag> box = semesterBox(f);
            box.setValue(box.getItems().get(3));
            assertThat(f.speichernOk()).isTrue();
            return null;
        });
        assertThat(angelegt[0].getAktuellesSemester()).isEqualTo(4);
    }

    @Test
    void einGespeicherterWertAusserhalbDerListeBleibtAlsEintragErhalten() throws Exception {
        Studiengang p = service.profilAnlegen("Semester weit", Abschluss.BACHELOR, 15, 180, 6, 0, 4, Semesterlage.WINTER);
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.bearbeiten(p);
            ComboBox<Studienverlauf.Eintrag> box = semesterBox(f);
            assertThat(box.getValue().wert()).isEqualTo("15");
            assertThat(box.getItems()).hasSize(12).contains(box.getValue());
            assertThat(box.getItems().get(10).wert()).isEqualTo("15");
            assertThat(box.getItems().get(11).waehlbar()).isFalse();
            assertThat(f.hatAenderungen()).as("Laden ist keine Änderung").isFalse();
            return null;
        });
    }

    @Test
    @SuppressWarnings("unchecked")
    void ohneAuswahlIstDasPflichtfeldRotUndSpeichernGesperrt() throws Exception {
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.neu();
            ((TextField) finde(f, "studiengang-name")).setText("Beispielfach Kappa");
            ((ComboBox<Abschluss>) finde(f, "abschluss")).setValue(Abschluss.BACHELOR);
            ComboBox<Studienverlauf.Eintrag> box = semesterBox(f);
            assertThat(f.importGrund()).isNull();
            box.setValue(null);
            assertThat(f.importGrund()).isEqualTo("Wähle zuerst ein aktuelles Semester.");
            assertThat(f.speichernOk()).isFalse();
            assertThat(FehlerZelle.hat(box)).isTrue();
            box.setValue(box.getItems().get(0));
            assertThat(FehlerZelle.hat(box)).isFalse();
            assertThat(f.importGrund()).isNull();
            return null;
        });
    }

    @Test
    void imImportGiltDasDropdownAuchUndGibtDieNummerWeiter() throws Exception {
        fx(() -> {
            ProfilEingabe vorbelegung = new ProfilEingabe("Import", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER, null);
            ProfilFormular f = new ProfilFormular(e -> { }, vorbelegung, e -> { }, () -> { });
            assertThat(semesterBox(f).getValue().wert()).isEqualTo("3");
            assertThat(f.entwurf().aktuellesSemester()).isEqualTo(3);
            return null;
        });
    }

    @Test
    void zweiKlicksAufWeitereAnzeigenHaengenVierSemesterAnUndDieListeBleibtOffen() throws Exception {
        Stage[] fenster = new Stage[1];
        ComboBox<Studienverlauf.Eintrag> box = oeffne(fenster, "aktuelles-semester");
        try {
            assertThat(fx(() -> box.getItems().size())).isEqualTo(11);
            klickeAelterAnzeigen(box);
            assertThat(fx(box::isShowing)).as("nach dem 1. Klick bleibt die Liste offen").isTrue();
            assertThat(fx(() -> box.getItems().size())).isEqualTo(10 + 2 + 1);
            klickeAelterAnzeigen(box);
            assertThat(fx(box::isShowing)).as("nach dem 2. Klick bleibt die Liste offen").isTrue();
            List<Studienverlauf.Eintrag> items = fx(() -> List.copyOf(box.getItems()));
            assertThat(items).hasSize(10 + 4 + 1);
            assertThat(items.get(13).wert()).isEqualTo("14");
            assertThat(items.get(13).text()).isEqualTo("S14 SoSe 33");
            assertThat(items.get(14).text()).isEqualTo("Weitere anzeigen");
            assertThat(fx(() -> box.getValue().wert())).as("Weitere anzeigen ist nie eine Auswahl, S1 bleibt").isEqualTo("1");
        } finally {
            schliesse(fenster);
        }
    }

    @Test
    void wegklickenOderEscapeOhneAuswahlSetztDieSemesterListeZurueck() throws Exception {
        Stage[] fenster = new Stage[1];
        ComboBox<Studienverlauf.Eintrag> box = oeffne(fenster, "aktuelles-semester");
        try {
            klickeAelterAnzeigen(box);
            assertThat(fx(() -> box.getItems().size())).isEqualTo(13);
            fx(() -> {
                Event.fireEvent(popupListe(box), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false));
                return null;
            });
            warteBis(() -> !box.isShowing(), "Liste schließt mit Escape");
            assertThat(fx(() -> box.getItems().size())).as("Escape ohne Auswahl: wieder die Grundliste").isEqualTo(11);
            fx(() -> {
                box.show();
                return null;
            });
            warteBis(() -> box.isShowing() && zelle(box, e -> true) != null, "Liste wieder offen");
            klickeAelterAnzeigen(box);
            fx(() -> {
                box.hide(); // Wegklicken
                return null;
            });
            warteBis(() -> !box.isShowing(), "Liste schließt beim Wegklicken");
            assertThat(fx(() -> box.getItems().size())).as("Wegklicken ohne Auswahl").isEqualTo(11);
            assertThat(fx(() -> box.getValue().wert())).isEqualTo("1");
        } finally {
            schliesse(fenster);
        }
    }

    @Test
    void eineAuswahlAusDerErweitertenSemesterListeBleibtAlsEintragErhalten() throws Exception {
        Stage[] fenster = new Stage[1];
        ComboBox<Studienverlauf.Eintrag> box = oeffne(fenster, "aktuelles-semester");
        try {
            klickeAelterAnzeigen(box);
            klickeAelterAnzeigen(box);
            fx(() -> {
                popupListe(box).scrollTo(box.getItems().size() - 1);
                return null;
            });
            warteBis(() -> zelle(box, e -> "14".equals(e.wert())) != null, "Zelle S14");
            fx(() -> {
                klick(zelle(box, e -> "14".equals(e.wert())));
                return null;
            });
            warteBis(() -> !box.isShowing(), "Liste schließt nach der Auswahl");
            assertThat(fx(() -> box.getValue().wert())).isEqualTo("14");
            List<Studienverlauf.Eintrag> items = fx(() -> List.copyOf(box.getItems()));
            assertThat(items).as("Grundliste, S14 als eigener Eintrag, dann Weitere anzeigen").hasSize(12);
            assertThat(items.get(10).wert()).isEqualTo("14");
            assertThat(items.get(11).waehlbar()).isFalse();
        } finally {
            schliesse(fenster);
        }
    }

    @Test
    void beiSemesterZwanzigVerschwindetWeitereAnzeigen() throws Exception {
        Stage[] fenster = new Stage[1];
        ComboBox<Studienverlauf.Eintrag> box = oeffne(fenster, "aktuelles-semester");
        try {
            // 10 Semester + je Klick 2 = 20: nach 5 Klicks ist Schluss.
            for (int i = 0; i < 5; i++) {
                assertThat(fx(() -> box.getItems().stream().anyMatch(e -> !e.waehlbar()))).as("vor Klick " + (i + 1)).isTrue();
                klickeAelterAnzeigen(box);
            }
            List<Studienverlauf.Eintrag> items = fx(() -> List.copyOf(box.getItems()));
            assertThat(items).hasSize(Studienverlauf.MAX_SEMESTER).allMatch(Studienverlauf.Eintrag::waehlbar);
            assertThat(fx(box::isShowing)).isTrue();
        } finally {
            schliesse(fenster);
        }
    }

    @Test
    void wirdWeitereAnzeigenPerTastaturGewaehltBleibtDieAuswahlUndDieListeWaechst() throws Exception {
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.neu();
            ComboBox<Studienverlauf.Eintrag> box = semesterBox(f);
            box.setValue(box.getItems().get(4)); // S5
            Studienverlauf.Eintrag mehr = box.getItems().get(box.getItems().size() - 1);
            assertThat(mehr.waehlbar()).isFalse();
            box.setValue(mehr);
            assertThat(box.getValue().wert()).isEqualTo("5");
            assertThat(box.getItems()).hasSize(13);
            return null;
        });
    }

    @Test
    void dasDropdownPasstBei1280x820OhneScrollenUndOhneAbgeschnittenenText() throws Exception {
        Studiengang ohne = profil("Beispielfach Beta");
        double[] werte = fx(() -> {
            ProfilFormular formular = neuesFormular(true);
            formular.bearbeiten(ohne);
            var seite = Formularbausteine.formularSeite(formular);
            SeitenPruefung.Mass mass = SeitenPruefung.pruefe("Profil bearbeiten Dropdown", seite);
            ComboBox<Studienverlauf.Eintrag> box = semesterBox(formular);
            double breitester = 0;
            for (Studienverlauf.Eintrag e : List.copyOf(box.getItems())) {
                if (e.waehlbar()) {
                    javafx.scene.text.Text text = new javafx.scene.text.Text(e.text());
                    text.setFont(box.getButtonCell().getFont());
                    breitester = Math.max(breitester, text.getLayoutBounds().getWidth());
                }
            }
            return new double[] {mass.inhaltMin(), mass.sichtbar(), breitester, box.getWidth()};
        });
        assertThat(werte[0]).as("Inhalt passt in die sichtbare Höhe").isLessThanOrEqualTo(werte[1] + 1);
        assertThat(werte[2] + 40).as("der breiteste Eintrag passt in die Box (Pfeil und Rand eingerechnet)").isLessThanOrEqualTo(werte[3]);
    }

    // ---------- Ein- und Ausblenden, Hinweis ----------

    @Test
    void mitStudienbeginnStehtNurDieGraueFachsemesterZeileOhneBeginnDieAltenFelder() throws Exception {
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.neu();
            Node alte = finde(f, "alte-semester");
            Node zeile = finde(f, "fachsemester-zeile");
            assertThat(alte.isVisible() && alte.isManaged()).as("ohne Beginn: alte Felder").isTrue();
            assertThat(zeile.isVisible() || zeile.isManaged()).as("ohne Beginn: keine graue Zeile").isFalse();

            waehleBeginn(f, "2024W"); // Wintersemester 2024/25 bis Wintersemester 2026/27 = Fachsemester 5
            assertThat(alte.isVisible() || alte.isManaged()).as("mit Beginn: alte Felder weg").isFalse();
            assertThat(zeile.isVisible() && zeile.isManaged()).isTrue();
            assertThat(((javafx.scene.control.Label) zeile).getText()).isEqualTo("Aktuelles Fachsemester: 5");

            TextField angerechnet = finde(f, "angerechnete-fachsemester");
            angerechnet.setText("2");
            assertThat(((javafx.scene.control.Label) zeile).getText()).isEqualTo("Aktuelles Fachsemester: 7");
            return null;
        });
    }

    @Test
    void einBeginnInDerZukunftBehandeltDasFormularWieLeer() throws Exception {
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.neu();
            waehleBeginn(f, "2027S"); // das nächste Halbjahr: noch nicht erreicht
            Node alte = finde(f, "alte-semester");
            assertThat(alte.isVisible() && alte.isManaged()).isTrue();
            return null;
        });
    }

    @Test
    void ueberDerRegelstudienzeitStehtEinGrauerHinweisOhneWarnzeichen() throws Exception {
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.neu();
            javafx.scene.control.Label hinweis = finde(f, "regelstudienzeit-hinweis");
            assertThat(hinweis.isVisible()).as("Semester 3 von 6: kein Hinweis").isFalse();

            waehleBeginn(f, "2024W");
            TextField angerechnet = finde(f, "angerechnete-fachsemester");
            angerechnet.setText("2"); // Fachsemester 7 von 6
            assertThat(hinweis.isVisible() && hinweis.isManaged()).isTrue();
            assertThat(hinweis.getText()).isEqualTo("Regelstudienzeit überschritten (Semester 7 von 6)").doesNotContain("⚠");
            assertThat(hinweis.getStyleClass()).contains("zusatz");

            angerechnet.setText("");
            assertThat(hinweis.isVisible()).as("Fachsemester 5 von 6").isFalse();
            return null;
        });
    }

    @Test
    void dieWunschnoteHatNurDieZehnStufenUndEinenGrauenPlatzhalter() throws Exception {
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.neu();
            ComboBox<BigDecimal> box = finde(f, "wunschnote");
            assertThat(box.getItems()).containsExactlyElementsOf(Notenrechnung.stufen()).hasSize(10);
            assertThat(box.getValue()).isNull();
            assertThat(box.getPromptText()).isEqualTo("Wähle deine Wunschnote");
            return null;
        });
    }

    // ---------- Speichern ----------

    @Test
    void speichernUebernimmtDieNeuenFelderUndRechnetFachsemesterUndLage() throws Exception {
        Studiengang p = profil("Neue Felder");
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.bearbeiten(p);
            ((TextField) finde(f, "hochschule")).setText("Hochschule Beispiel");
            waehleBeginn(f, "2024W");
            ((TextField) finde(f, "angerechnete-fachsemester")).setText("2");
            ComboBox<BigDecimal> wunsch = finde(f, "wunschnote");
            wunsch.setValue(wunsch.getItems().get(2)); // 1,7
            assertThat(f.speichernOk()).isTrue();
            return null;
        });
        Studiengang fertig = service.alleProfile().stream().filter(s -> s.getId().equals(p.getId())).findFirst().orElseThrow();
        assertThat(fertig.getHochschule()).isEqualTo("Hochschule Beispiel");
        assertThat(fertig.getStudienbeginn()).isEqualTo("2024W");
        assertThat(fertig.getAngerechneteFachsemester()).isEqualTo(2);
        assertThat(fertig.getWunschNote()).isEqualByComparingTo("1.7");
        // Fachsemester 5 + 2 angerechnete = 7; heute ist Wintersemester, ungerade Fachsemester haben die Lage des Beginns.
        assertThat(fertig.getAktuellesSemester()).isEqualTo(7);
        assertThat(fertig.getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER);
    }

    @Test
    void speichernBehaeltDieAkzentfarbe() throws Exception {
        Studiengang p = profil("Farbe bleibt");
        service.profilDetailsSetzen(p.getId(), "Alt", null, null, null, 3, HEUTE);
        Studiengang geladen = service.alleProfile().stream().filter(s -> s.getId().equals(p.getId())).findFirst().orElseThrow();
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.bearbeiten(geladen);
            ((TextField) finde(f, "hochschule")).setText("Neu");
            assertThat(f.speichernOk()).isTrue();
            return null;
        });
        Studiengang danach = service.alleProfile().stream().filter(s -> s.getId().equals(p.getId())).findFirst().orElseThrow();
        assertThat(danach.getAvatarFarbe()).isEqualTo(3);
        assertThat(danach.getHochschule()).isEqualTo("Neu");
    }

    @Test
    void einAltesProfilBleibtBeimSpeichernOhneAenderungUnveraendert() throws Exception {
        Studiengang p = profil("Altes Profil");
        Studiengang geladen = service.alleProfile().stream().filter(s -> s.getId().equals(p.getId())).findFirst().orElseThrow();
        assertThat(fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.bearbeiten(geladen);
            assertThat(f.hatAenderungen()).isFalse();
            assertThat(((Node) finde(f, "alte-semester")).isVisible()).isTrue();
            return f.speichernOk();
        })).isTrue();
        Studiengang danach = service.alleProfile().stream().filter(s -> s.getId().equals(p.getId())).findFirst().orElseThrow();
        assertThat(danach.getAktuellesSemester()).isEqualTo(3);
        assertThat(danach.getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER);
        assertThat(danach.getGesamtCp()).isEqualTo(180);
        assertThat(danach.getRegelstudienzeit()).isEqualTo(6);
        assertThat(danach.getErlaubteVersuche()).isEqualTo(4);
        assertThat(danach.getHochschule()).isNull();
        assertThat(danach.getStudienbeginn()).isNull();
        assertThat(danach.getAngerechneteFachsemester()).isNull();
        assertThat(danach.getWunschNote()).isNull();
        assertThat(danach.getAvatarFarbe()).isNull();
    }

    @Test
    void einUngueltigesProfilAendertWederProfilNochAngaben() throws Exception {
        Studiengang p = profil("Alles oder nichts");
        Studiengang geladen = service.alleProfile().stream().filter(s -> s.getId().equals(p.getId())).findFirst().orElseThrow();
        assertThat(fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.bearbeiten(geladen);
            ((TextField) finde(f, "hochschule")).setText("Soll nicht bleiben");
            ((TextField) finde(f, "regelstudienzeit")).setText("0"); // der Service lehnt ab
            return f.speichernOk();
        })).isFalse();
        Studiengang danach = service.alleProfile().stream().filter(s -> s.getId().equals(p.getId())).findFirst().orElseThrow();
        assertThat(danach.getHochschule()).isNull();
        assertThat(danach.getRegelstudienzeit()).isEqualTo(6);
    }

    @Test
    @SuppressWarnings("unchecked")
    void neuAnlegenMitStudienbeginnSpeichertAlleAngaben() throws Exception {
        Studiengang[] angelegt = new Studiengang[1];
        fx(() -> {
            ProfilFormular f = new ProfilFormular(service, statistikService, p -> angelegt[0] = p, () -> { }, p -> true, () -> { }, true);
            f.neu();
            ((TextField) finde(f, "nutzer-name")).setText("Beispielname"); // Pflichtfeld
            ((TextField) finde(f, "studiengang-name")).setText("Neu mit Beginn");
            ((ComboBox<Abschluss>) finde(f, "abschluss")).setValue(Abschluss.BACHELOR);
            ((TextField) finde(f, "hochschule")).setText("Uni Beispiel");
            waehleBeginn(f, "2025S"); // Sommersemester 2025, heute Wintersemester 2026/27: Fachsemester 4
            assertThat(f.speichernOk()).isTrue();
            return null;
        });
        Studiengang neu = angelegt[0];
        assertThat(neu).isNotNull();
        assertThat(neu.getHochschule()).isEqualTo("Uni Beispiel");
        assertThat(neu.getStudienbeginn()).isEqualTo("2025S");
        assertThat(neu.getAktuellesSemester()).isEqualTo(4);
        // SoSe 25, WiSe 25/26, SoSe 26, WiSe 26/27 = Fachsemester 4; das 1. Fachsemester war ein Sommersemester.
        assertThat(neu.getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
    }

    // ---------- Versuche passend verschieben (Lage des 1. Fachsemesters ändert sich) ----------

    /** Nur-SoSe-Modul in {@code semester} (bei Start im Winter ist jedes gerade Semester ein Sommer). */
    private Long soSeModul(Studiengang p, int semester) {
        Long modulId = modulService.modulAnlegen(p.getId(), "Statistik " + p.getId() + "-" + semester, 6, null, null,
                Semesterlage.SOMMER, false, null).id();
        modulService.einplanen(modulId, semester);
        return modulId;
    }

    private Studiengang geladen(Studiengang p) {
        return service.alleProfile().stream().filter(s -> s.getId().equals(p.getId())).findFirst().orElseThrow();
    }

    /** Öffnet das Profil, wählt "Sommersemester" und speichert; {@code weiter} ist die Antwort des Dialogs (falsch = Abbrechen). */
    private boolean speichereMitSommer(Studiengang p, boolean weiter, List<LagenVerschiebung.Plan> gefragt, List<String> meldungen)
            throws Exception {
        return fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.bearbeiten(geladen(p));
            f.lagenFrage(plan -> {
                gefragt.add(plan);
                return weiter;
            });
            ((RadioButton) finde(f, "erste-lage-sommer")).setSelected(true);
            long vorher = Statusband.gezaehlt();
            boolean ok = f.speichernOk();
            // Der Fehler steht als Blase am Knopf (Fehlerkonzept); ohne Blasenebene im Statusband: erste Zeile = der Satz, danach die Modulnamen
            if (Statusband.gezaehlt() > vorher && Statusband.letzterTyp() == MeldungBox.Typ.FEHLER) {
                meldungen.add(Statusband.letzterText().lines().findFirst().orElse(""));
            }
            return ok;
        });
    }

    @Test
    void einLagenwechselFragtUndSchiebtDenGeplantenVersuchInEinerTransaktion() throws Exception {
        Studiengang p = profil("Lage mit Dialog");
        Long modulId = soSeModul(p, 4);
        List<LagenVerschiebung.Plan> gefragt = new ArrayList<>();

        assertThat(speichereMitSommer(p, true, gefragt, new ArrayList<>())).isTrue();

        assertThat(gefragt).hasSize(1);
        assertThat(gefragt.get(0).eintraege()).extracting(LagenVerschiebung.Eintrag::von, LagenVerschiebung.Eintrag::nach)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(4, 5));
        assertThat(geladen(p).getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
        assertThat(modulService.versuche(modulId).get(0).semester()).isEqualTo(5);
    }

    @Test
    void abbrechenImDialogAendertNichts() throws Exception {
        Studiengang p = profil("Lage abbrechen");
        Long modulId = soSeModul(p, 4);
        List<LagenVerschiebung.Plan> gefragt = new ArrayList<>();

        assertThat(speichereMitSommer(p, false, gefragt, new ArrayList<>())).isFalse();

        assertThat(gefragt).hasSize(1);
        assertThat(geladen(p).getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER);
        assertThat(modulService.versuche(modulId).get(0).semester()).isEqualTo(4);
    }

    @Test
    void bestandenUndNichtBestandenFragenUndWerdenAnerkanntBzwSemesterFehlt() throws Exception {
        Studiengang p = profil("Lage mit Ergebnis");
        Long bestanden = soSeModul(p, 4);
        modulService.ergebnisAendern(modulService.versuche(bestanden).get(0).id(), Versuchsergebnis.BESTANDEN, 2.0);
        Long spaet = soSeModul(p, 20); // das Ziel läge hinter Semester 20: Anerkannt
        modulService.ergebnisAendern(modulService.versuche(spaet).get(0).id(), Versuchsergebnis.BESTANDEN, 1.3);
        Long nicht = soSeModul(p, 2);
        modulService.ergebnisAendern(modulService.versuche(nicht).get(0).id(), Versuchsergebnis.NICHT_BESTANDEN, null);
        List<LagenVerschiebung.Plan> gefragt = new ArrayList<>();

        assertThat(speichereMitSommer(p, true, gefragt, new ArrayList<>())).isTrue();

        assertThat(gefragt).hasSize(1);
        assertThat(gefragt.get(0).gruppe(LagenVerschiebung.Art.RUECKT)).hasSize(1);
        assertThat(gefragt.get(0).gruppe(LagenVerschiebung.Art.ANERKANNT)).hasSize(1);
        assertThat(gefragt.get(0).gruppe(LagenVerschiebung.Art.FEHLT)).hasSize(1);
        assertThat(geladen(p).getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
        VersuchZeile v = modulService.versuche(bestanden).get(0);
        assertThat(v.semester()).isEqualTo(5);
        assertThat(v.ergebnis()).isEqualTo(Versuchsergebnis.BESTANDEN);
        assertThat(modulService.versuche(spaet).get(0).semester()).isNull();
        assertThat(modulService.versuche(spaet).get(0).ergebnis()).isEqualTo(Versuchsergebnis.BESTANDEN);
        assertThat(modulService.versuche(nicht).get(0).semester()).isNull();
        assertThat(modulService.versuche(nicht).get(0).ergebnis()).isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);
    }

    @Test
    void abbrechenImDialogAendertAuchBestandeneUndNichtBestandeneNicht() throws Exception {
        Studiengang p = profil("Lage abbrechen gemischt");
        Long nicht = soSeModul(p, 2);
        modulService.ergebnisAendern(modulService.versuche(nicht).get(0).id(), Versuchsergebnis.NICHT_BESTANDEN, null);

        assertThat(speichereMitSommer(p, false, new ArrayList<>(), new ArrayList<>())).isFalse();

        assertThat(modulService.versuche(nicht).get(0).semester()).isEqualTo(2);
        assertThat(geladen(p).getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER);
    }

    @Test
    void einNichtLoesbarerGeplanterVersuchGibtKeinenDialogNurEineKurzeZeileUndAendertNichts() throws Exception {
        Studiengang p = profil("Lage unmoeglich");
        Long modulId = soSeModul(p, 20); // das Ziel läge hinter Semester 20
        List<LagenVerschiebung.Plan> gefragt = new ArrayList<>();
        List<String> meldungen = new ArrayList<>();

        assertThat(speichereMitSommer(p, true, gefragt, meldungen)).isFalse();

        assertThat(gefragt).as("kein Dialog").isEmpty();
        assertThat(meldungen).containsExactly("1 Modul passt nicht zur neuen Lage.");
        assertThat(meldungen.get(0)).doesNotContain("Statistik").doesNotContain("Semester");
        assertThat(geladen(p).getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER);
        assertThat(modulService.versuche(modulId).get(0).semester()).isEqualTo(20);
    }

    @Test
    void ohneBetroffeneVersucheSpeichertEinLagenwechselOhneDialog() throws Exception {
        Studiengang p = profil("Lage ohne Versuche");
        Long frei = modulService.modulAnlegen(p.getId(), "Frei " + p.getId(), 6, null, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(frei, 4);
        List<LagenVerschiebung.Plan> gefragt = new ArrayList<>();

        assertThat(speichereMitSommer(p, true, gefragt, new ArrayList<>())).isTrue();

        assertThat(gefragt).as("kein Dialog, nichts zu verschieben").isEmpty();
        assertThat(geladen(p).getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
        assertThat(modulService.versuche(frei).get(0).semester()).isEqualTo(4);
    }

    @Test
    void einProfilOhneModuleSpeichertEinenLagenwechselOhneDialog() throws Exception {
        Studiengang p = profil("Lage ohne Module");
        List<LagenVerschiebung.Plan> gefragt = new ArrayList<>();

        assertThat(speichereMitSommer(p, true, gefragt, new ArrayList<>())).isTrue();

        assertThat(gefragt).isEmpty();
        assertThat(geladen(p).getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
    }

    // ---------- Import ----------

    @Test
    void imImportGibtEsDiePersoenlichenAngabenNichtUndKeineInDenEntwurf() throws Exception {
        fx(() -> {
            ProfilEingabe vorbelegung = new ProfilEingabe("Import", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, null);
            ProfilFormular f = new ProfilFormular(e -> { }, vorbelegung, e -> { }, () -> { });
            assertThat(f.lookup("#hochschule")).isNull();
            assertThat(f.lookup("#studienbeginn")).isNull();
            assertThat(f.lookup("#wunschnote")).isNull();
            ProfilEingabe entwurf = f.entwurf();
            assertThat(entwurf.hochschule()).isNull();
            assertThat(entwurf.studienbeginn()).isNull();
            assertThat(entwurf.angerechneteFachsemester()).isNull();
            assertThat(entwurf.wunschNote()).isNull();
            assertThat(entwurf.avatarFarbe()).isNull();
            return null;
        });
    }

    @Test
    void auchDerNutzerNameKommtNieInDenImportEntwurf() throws Exception {
        fx(() -> {
            ProfilEingabe vorbelegung = new ProfilEingabe("Import", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER,
                    "Beispielname Test");
            ProfilFormular f = new ProfilFormular(e -> { }, vorbelegung, e -> { }, () -> { });
            ProfilEingabe entwurf = f.entwurf();
            assertThat(entwurf.nutzerName()).as("nur für die Begrüßung, nie in einem Import-Entwurf").isNullOrEmpty();
            assertThat(entwurf.hochschule()).isNull();
            return null;
        });
    }

    // ---------- Automatisch zwischenspeichern: Auto-Speichern geht nur über speichernOk (mit Lagen-Dialog) ----------

    private ProfilFormular formularMitMeldung() {
        return new ProfilFormular(service, statistikService, pr -> Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Profil gespeichert"),
                () -> { }, p -> true, () -> { }, true);
    }

    @Test
    void beiAutoSpeichernErscheintDerLagenDialogAbbrechenBleibtUndZustimmenSpeichertMitNurEinerMeldung() throws Exception {
        Studiengang p = profil("Lage auto");
        Long modulId = soSeModul(p, 4);
        List<LagenVerschiebung.Plan> gefragt = new ArrayList<>();
        boolean[] weiter = {false};
        ProfilFormular[] formular = new ProfilFormular[1];
        AutoSpeichern.an = () -> true;
        FormularAuswahl.standardFrage = () -> {
            throw new AssertionError("Bei Auto-Speichern kommt keine Frage Änderungen speichern");
        };
        try {
            boolean erster = fx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                formular[0] = formularMitMeldung();
                formular[0].bearbeiten(geladen(p));
                formular[0].lagenFrage(plan -> {
                    gefragt.add(plan);
                    return weiter[0];
                });
                ((RadioButton) finde(formular[0], "erste-lage-sommer")).setSelected(true);
                return formular[0].verlassenErlaubt();
            });

            assertThat(erster).as("Abbrechen im Dialog: man bleibt").isFalse();
            assertThat(gefragt).as("der Dialog wurde trotz Auto-Speichern gezeigt").hasSize(1);
            assertThat(geladen(p).getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER);
            assertThat(modulService.versuche(modulId).get(0).semester()).isEqualTo(4);

            weiter[0] = true;
            boolean zweiter = fx(() -> formular[0].verlassenErlaubt());

            assertThat(zweiter).isTrue();
            assertThat(gefragt).hasSize(2);
            assertThat(geladen(p).getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
            assertThat(modulService.versuche(modulId).get(0).semester()).isEqualTo(5);
            assertThat(Statusband.letzterTyp()).isEqualTo(MeldungBox.Typ.ERFOLG);
            assertThat(Statusband.letzterText()).as("nur EINE Erfolgsmeldung, nicht auch Profil gespeichert")
                    .isEqualTo(de.studienplaner.service.EntwurfText.AUTO_GESPEICHERT);
        } finally {
            AutoSpeichern.an = () -> false;
            FormularAuswahl.standardFrage = AenderungenDialog::fragen;
            fx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                return null;
            });
        }
    }

    @Test
    void beiAutoSpeichernOhnePflichtfeldFragtManVerwerfenOhneRoteMeldungUndNichtsGehtVerloren() throws Exception {
        Studiengang p = profil("Pflicht auto");
        AutoSpeichern.an = () -> true;
        FormularAuswahl.verwerfenFrage = () -> false; // Zurück
        long vorherGezaehlt = fx(() -> Statusband.gezaehlt());
        try {
            boolean weiter = fx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                ProfilFormular f = formularMitMeldung();
                f.bearbeiten(geladen(p));
                ((javafx.scene.control.TextField) finde(f, "studiengang-name")).setText("");
                boolean ergebnis = f.verlassenErlaubt();
                assertThat(f.hatAenderungen()).as("die Eingabe bleibt stehen").isTrue();
                return ergebnis;
            });

            assertThat(weiter).isFalse();
            assertThat(fx(() -> Statusband.gezaehlt())).as("keine rote Meldung: der Grund steht als Blase am Feld").isEqualTo(vorherGezaehlt);
            assertThat(geladen(p).getName()).isEqualTo("Pflicht auto");
        } finally {
            AutoSpeichern.an = () -> false;
            FormularAuswahl.verwerfenFrage = AenderungenDialog::verwerfenFragen;
            fx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                return null;
            });
        }
    }

    // ---------- Pflicht-Name: "Dein Name" ist im Profilformular Pflicht (roter Rand, kein Text, kein Dialog) ----------

    @SuppressWarnings("unchecked")
    private static ProfilFormular mitEingaben(ProfilFormular f, String studiengang, String nutzer) {
        ((TextField) finde(f, "studiengang-name")).setText(studiengang);
        ((TextField) finde(f, "nutzer-name")).setText(nutzer);
        ((ComboBox<Abschluss>) finde(f, "abschluss")).setValue(Abschluss.BACHELOR);
        return f;
    }

    private static Formularbausteine.GrundKnopf speichernKnopf(ProfilFormular f) {
        return f.lookupAll(".button").stream().filter(n -> n instanceof javafx.scene.control.Button b && "Speichern".equals(b.getText()))
                .map(n -> (Formularbausteine.GrundKnopf) n.getParent()).findFirst().orElseThrow();
    }

    private static boolean irgendeinTextNenntDenNamen(Node wurzel) {
        return wurzel.lookupAll("*").stream().anyMatch(n -> n instanceof javafx.scene.control.Label l && l.getText() != null
                && l.getText().toLowerCase().contains("namen"));
    }

    @Test
    void einLeererOderNurAusLeerzeichenBestehenderNameMachtSpeichernGrauMitRotemRandOhneTextUndDialog() throws Exception {
        for (String leer : new String[] {"", "   "}) {
            long vorher = fx(() -> Statusband.gezaehlt());
            String studiengang = "Pflicht Neu " + leer.length();
            fx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                ProfilFormular f = formularMitMeldung();
                f.neu();
                mitEingaben(f, studiengang, leer);
                assertThat(FehlerZelle.hat(finde(f, "nutzer-name"))).as("Namen eingegeben ohne Dein Name: noch neutral").isFalse();
                assertThat(speichernKnopf(f).grund()).as("der Knopf ist nie gesperrt").isNull();
                assertThat(speichernKnopf(f).knopf().getStyleClass()).as("grau, aber klickbar").contains("knopf-unvollstaendig")
                        .doesNotContain("hauptknopf");
                assertThat(speichernKnopf(f).knopf().isDisabled()).isFalse();
                assertThat(f.speichernOk()).as("man bleibt im Formular").isFalse();
                assertThat(FehlerZelle.hat(finde(f, "nutzer-name"))).as("nach dem Klick: roter Rand").isTrue();
                assertThat(irgendeinTextNenntDenNamen(f)).as("kein Meldungstext").isFalse();
                return null;
            });
            assertThat(fx(() -> Statusband.gezaehlt())).as("keine Meldung im Statusband").isEqualTo(vorher);
            assertThat(service.alleProfile()).extracting(Studiengang::getName).doesNotContain(studiengang);
        }
    }

    @Test
    void mitEinemNamenSpeichertDasFormularUndDerRandVerschwindet() throws Exception {
        fx(() -> {
            FormularAuswahl.waechterZuruecksetzen();
            ProfilFormular f = formularMitMeldung();
            f.neu();
            mitEingaben(f, "Pflicht Gueltig", "  Beispielname  ");
            assertThat(FehlerZelle.hat(finde(f, "nutzer-name"))).isFalse();
            assertThat(speichernKnopf(f).grund()).isNull();
            assertThat(f.speichernOk()).isTrue();
            return null;
        });
        Studiengang gespeichert = service.alleProfile().stream().filter(s -> s.getName().equals("Pflicht Gueltig")).findFirst().orElseThrow();
        assertThat(gespeichert.getNutzerName()).isEqualTo("Beispielname");
    }

    @Test
    void beimAutomatischSpeichernBleibtManMitLeeremNamenImFormularOhneMeldungUndNichtsGehtVerloren() throws Exception {
        Studiengang bestehend = service.profilAnlegen("Ohne Namen", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER); // ohne Namen
        AutoSpeichern.an = () -> true;
        FormularAuswahl.verwerfenFrage = () -> false; // Zurück: Das Formular ist ungültig, der Nutzer entscheidet
        try {
            long vorher = fx(() -> Statusband.gezaehlt());
            fx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                ProfilFormular f = formularMitMeldung();
                f.bearbeiten(geladen(bestehend));
                assertThat(FehlerZelle.hat(finde(f, "nutzer-name"))).as("das Profil wird beim Öffnen nur markiert").isTrue();
                assertThat(f.verlassenErlaubt()).as("ohne Änderung darf man gehen, nichts wird gespeichert").isTrue();
                ((TextField) finde(f, "studiengang-name")).setText("Anderer Studiengang");
                assertThat(f.verlassenErlaubt()).as("Auto-Speichern ist blockiert: man bleibt").isFalse();
                assertThat(f.hatAenderungen()).as("die Eingabe bleibt stehen").isTrue();
                assertThat(FehlerZelle.hat(finde(f, "nutzer-name"))).isTrue();
                assertThat(irgendeinTextNenntDenNamen(f)).isFalse();
                return null;
            });
            assertThat(fx(() -> Statusband.gezaehlt())).as("auch keine rote Meldung im Statusband").isEqualTo(vorher);
            assertThat(geladen(bestehend).getName()).isEqualTo("Ohne Namen");
            assertThat(geladen(bestehend).getNutzerName()).isNull();
        } finally {
            AutoSpeichern.an = () -> false;
            FormularAuswahl.verwerfenFrage = AenderungenDialog::verwerfenFragen;
            fx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                return null;
            });
        }
    }

    @Test
    void derInitialenKreisZeigtOhneNamenWeiterEinFragezeichen() throws Exception {
        fx(() -> {
            ProfilFormular f = neuesFormular(true);
            f.neu();
            assertThat(((javafx.scene.control.Label) finde(f, "profil-kreis")).getText()).isEqualTo("?");
            return null;
        });
    }

    @Test
    void imImportBleibtDerNameOptionalUndDerEntwurfUnveraendert() throws Exception {
        fx(() -> {
            ProfilEingabe vorbelegung = new ProfilEingabe("Import", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, null);
            ProfilFormular f = new ProfilFormular(e -> { }, vorbelegung, e -> { }, () -> { });
            assertThat(FehlerZelle.hat(finde(f, "nutzer-name"))).as("im Import kein roter Rand").isFalse();
            assertThat(f.importGrund()).as("Weiter ist frei ohne Namen").isNull();
            ProfilEingabe entwurf = f.entwurf();
            assertThat(entwurf.nutzerName()).isNullOrEmpty();
            assertThat(entwurf.nameErforderlich()).isFalse();
            return null;
        });
    }
}
