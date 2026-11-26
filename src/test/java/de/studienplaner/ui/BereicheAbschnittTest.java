package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.BereichText;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.OptionenText;
import de.studienplaner.service.StudiengangService;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Der Abschnitt „Bereiche“ am Ende der Seite „Anzeige“ der Einstellungen: gleiche Bauart wie die übrigen Abschnitte, Schalter, Sperren
 * mit Grund, Meldung, Import-Karten, kein Scrollen und nichts abgeschnitten (auch schmal); ein Test-Bereich bekommt eine Zeile.
 */
@DataJpaTest
@Import({EinstellungService.class, StudiengangService.class})
@org.junit.jupiter.api.Tag("ui")
class BereicheAbschnittTest {
    // Block G/H: Diese Prüfungen gelten dem Register von Block E (drei Gruppen); die Gruppen von G und H prüfen AppBereicheTest und
    // ProduktivLebenUiTest. Gleiche Prüfungen, nur das Register ist festgelegt.
    static final java.util.List<de.studienplaner.service.AppBereich> REGISTER_E = java.util.List.of(de.studienplaner.service.AppBereiche.STUDIUM, de.studienplaner.service.AppBereiche.KALENDER_FEST,
            de.studienplaner.service.AppBereiche.LERNEN, de.studienplaner.service.AppBereiche.ARBEIT);
    private AutoCloseable registerE;

    @org.junit.jupiter.api.BeforeEach
    void registerVonBlockE() {
        registerE = de.studienplaner.service.AppBereiche.fuerTest(REGISTER_E);
    }

    @org.junit.jupiter.api.AfterEach
    void registerZurueckE() throws Exception {
        registerE.close();
    }


    @Autowired
    private EinstellungService service;
    @Autowired
    private StudiengangService studiengangService;

    @AfterEach
    void allesAn() {
        AppBereiche.ausSetzen(Set.of());
    }

    private Long profil() {
        return studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    private static List<Label> labels(Node wurzel) {
        List<Label> liste = new ArrayList<>();
        if (wurzel instanceof Label l) {
            liste.add(l);
        }
        if (wurzel instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> liste.addAll(labels(k)));
        }
        return liste;
    }

    @Test
    void einTestBereichNurImTestBekommtEineZeileMitSchalter() throws Exception {
        List<de.studienplaner.service.AppBereich> mitTest = new ArrayList<>(AppBereiche.STANDARD);
        mitTest.add(new de.studienplaner.service.AppBereich("LEBEN", "Leben", de.studienplaner.service.MenueSymbol.KALENDER, "Nur im Test.",
                true, new de.studienplaner.service.NavigationsGruppe("Leben"), List.of(de.studienplaner.service.Navigationsziel.PROGNOSE),
                List.of(), Set.of(), Set.of(), Set.of()));
        try (AutoCloseable zurueck = AppBereiche.fuerTest(mitTest)) {
            ImportAnsichtTest.imFxThread(() -> {
                Long id = profil();
                BereicheAbschnitt abschnitt = new BereicheAbschnitt(service, id, m -> { });
                assertThat(abschnitt.schalterFuerTest("LEBEN")).isNotNull();
                assertThat(abschnitt.schalterFuerTest("LEBEN").isSelected()).isTrue();
                abschnitt.schalterFuerTest("LEBEN").fire();
                assertThat(service.bereicheAus(id)).containsExactly("LEBEN");
            });
        }
    }

    @Test
    void derAbschnittStehtAmEndeVonAnzeigeUndSiehtAusWieDieAnderen() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            OptionenAnsicht seite = new OptionenAnsicht(service, profil());
            assertThat(seite.reiterFuerTest().knoepfeFuerTest()).extracting(javafx.scene.control.ToggleButton::getText)
                    // Runde 10 (Anforderung geändert): Reiter Stammdaten steht jetzt an zweiter Stelle (SEITEN-DETAILS, OptionenSeiteTest)
                    .containsExactly("Allgemein", "Stammdaten", "Anzeige", "Lern-Planer") /* Runde 8: Reiter Stammdaten */; // Runde 10 (Anforderung geändert, 26.11.): Widget entfernt
            seite.reiterOeffnen(OptionenText.REITER_ANZEIGE);
            SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll("Einstellungen, Anzeige mit Bereichen", seite);
            assertThat(mass.gekuerzt()).isEmpty();
            BereicheAbschnitt abschnitt = seite.bereicheFuerTest();
            assertThat(abschnitt.getScene()).as("in Anzeige sichtbar").isNotNull();
            // letzter Abschnitt der Seite Anzeige; Kopf wie die anderen (abschnittskopf), Titel wie die anderen Optionen (beschriftung)
            assertThat(abschnitt.getParent().getChildrenUnmodifiable().get(abschnitt.getParent().getChildrenUnmodifiable().size() - 1))
                    .isSameAs(abschnitt);
            List<String> kopfKlassen = new ArrayList<>();
            abschnitt.getParent().getChildrenUnmodifiable().get(0).getStyleClass().forEach(kopfKlassen::add);
            assertThat(abschnitt.getChildren().get(0).getStyleClass()).as("gleicher Abschnittskopf").containsExactlyElementsOf(kopfKlassen);
            Label studium = labels(abschnitt).stream().filter(l -> "Studium".equals(l.getText())).findFirst().orElseThrow();
            Label punkte = labels(abschnitt.getParent()).stream().filter(l -> "Punkte heißen:".equals(l.getText())).findFirst().orElseThrow();
            assertThat(studium.getStyleClass()).containsExactlyElementsOf(punkte.getStyleClass());
            assertThat(studium.getFont()).isEqualTo(punkte.getFont());
            // Erklärung wie bei den Optionen nur am "?": was dazugehört, dass die Daten bleiben, was immer an ist
            assertThat(studium.getParent().getStyleClass()).contains("erklaertes-label");
            assertThat(studium.getTooltip().getText()).contains(BereichText.STUDIUM, BereichText.INFO, "Immer an: Kalender");
            TabellenBild.speichern(seite, "einstellungen-anzeige-bereiche");
        });
    }

    @Test
    void imSchmalenFensterIstNichtsAbgeschnitten() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            OptionenAnsicht seite = new OptionenAnsicht(service, profil());
            seite.reiterOeffnen(OptionenText.REITER_ANZEIGE);
            Scene szene = TabellenBild.szene(new javafx.scene.layout.StackPane(SeitenRahmen.umhuellen(seite)), 800, 820);
            assertThat(SeitenPruefung.gekuerzt(szene.getRoot())).as("bei 800 px nichts mit „…“").isEmpty();
            TabellenBild.speichern(szene.getRoot(), "einstellungen-anzeige-bereiche-schmal");
        });
    }

    @Test
    void schalterSperrenUndMeldungenWieImPlan() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Long id = profil();
            OptionenAnsicht seite = new OptionenAnsicht(service, id);
            List<String> meldungen = new ArrayList<>();
            seite.bereicheGeaendertSetzen(meldungen::add);
            seite.reiterOeffnen(OptionenText.REITER_ANZEIGE);
            SeitenPruefung.pruefeOhneGesamtScroll("Einstellungen, Anzeige", seite);
            BereicheAbschnitt abschnitt = seite.bereicheFuerTest();

            // alles an: alle Schalter an und frei
            for (String b : List.of("STUDIUM", "LERNEN", "ARBEIT")) {
                assertThat(abschnitt.schalterFuerTest(b).isSelected()).as(b).isTrue();
                assertThat(abschnitt.schalterFuerTest(b).isDisabled()).as(b).isFalse();
            }
            // Arbeit aus: gespeichert, grüne Meldung, Studium ist jetzt der letzte (Lernen hängt daran)
            abschnitt.schalterFuerTest("ARBEIT").fire();
            assertThat(service.bereicheAus(id)).containsExactly("ARBEIT");
            assertThat(AppBereiche.aus()).containsExactly("ARBEIT");
            assertThat(meldungen).containsExactly(BereichText.geschaltet("Arbeit", false));
            assertThat(abschnitt.schalterFuerTest("STUDIUM").isDisabled()).isTrue();
            assertThat(abschnitt.tooltipFuerTest("STUDIUM")).isEqualTo(BereichText.LETZTER);
            assertThat(abschnitt.schalterFuerTest("LERNEN").isDisabled()).isFalse();

            // Arbeit wieder an, dann Studium aus: Lernen steht wirksam aus und ist gesperrt, mit Grund
            abschnitt.schalterFuerTest("ARBEIT").fire();
            abschnitt.schalterFuerTest("STUDIUM").fire();
            assertThat(abschnitt.schalterFuerTest("LERNEN").isSelected()).isFalse();
            assertThat(abschnitt.schalterFuerTest("LERNEN").isDisabled()).isTrue();
            assertThat(abschnitt.tooltipFuerTest("LERNEN")).isEqualTo("Lernen braucht Studium. Schalte zuerst Studium ein.");
            // Studium aus: die Karten Stine- und Klausur-Termin-Import fehlen in "Allgemein", der Kalender-Import bleibt
            seite.reiterOeffnen(OptionenText.REITER_ALLGEMEIN);
            SeitenPruefung.pruefeOhneGesamtScroll("Einstellungen, Allgemein ohne Studium", seite);
            assertThat(seite.importKnopf(OptionenText.STINE_TITEL).getScene()).isNull();
            assertThat(seite.importKnopf(de.studienplaner.service.IcsText.TITEL).getScene()).isNotNull();

            // Studium wieder an: Lernen kommt mit seinem gespeicherten Wert zurück
            abschnitt.schalterFuerTest("STUDIUM").fire();
            assertThat(abschnitt.schalterFuerTest("LERNEN").isSelected()).isTrue();
            assertThat(service.bereicheAus(id)).isEmpty();
            assertThat(seite.importKnopf(OptionenText.STINE_TITEL).getScene()).isNotNull();
        });
    }
}
