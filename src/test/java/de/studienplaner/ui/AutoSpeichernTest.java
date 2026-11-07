package de.studienplaner.ui;

import de.studienplaner.service.EntwurfAblauf;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.EntwurfText;
import de.studienplaner.ui.FormularAuswahl.Antwort;
import de.studienplaner.ui.FormularAuswahl.Ergebnis;
import javafx.application.Platform;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static de.studienplaner.ui.ImportAblaufTest.DIREKT;
import static de.studienplaner.ui.ImportAblaufTest.bis;
import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static de.studienplaner.ui.ImportAblaufTest.start;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * "Automatisch zwischenspeichern": die Vorgabe des Schalters, das stille Speichern mit grüner Meldung, der Fehlerfall (man bleibt),
 * die Ausnahmen, die immer fragen, und das Zusammenspiel mit den Entwürfen. Erfundene Daten, kein Fenster.
 */
@Tag("ui")
class AutoSpeichernTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    private final AtomicInteger gefragt = new AtomicInteger();
    private final AtomicInteger gespeichert = new AtomicInteger();
    private final AtomicInteger verworfen = new AtomicInteger();

    @BeforeEach
    void vorbereiten() throws Exception {
        imFx(FormularAuswahl::waechterZuruecksetzen);
    }

    @AfterEach
    void aufraeumen() throws Exception {
        AutoSpeichern.an = () -> false;
        FormularAuswahl.standardFrage = AenderungenDialog::fragen;
        EntwurfDialoge.zwischenFrage = EntwurfDialoge::zwischenspeichernFragenFuerTest;
        EntwurfDialoge.ersetzenFrage = EntwurfDialoge::ersetzenFragenFuerTest;
        imFx(FormularAuswahl::waechterZuruecksetzen);
    }

    private void frageAntwortet(Antwort antwort) {
        FormularAuswahl.standardFrage = () -> {
            gefragt.incrementAndGet();
            return antwort;
        };
    }

    private Ergebnis pruefen(boolean aenderungen, boolean speichernGelingt) {
        return FormularAuswahl.pruefen(aenderungen, () -> {
            gespeichert.incrementAndGet();
            return speichernGelingt;
        }, verworfen::incrementAndGet);
    }

    @Test
    void dieVorgabeDesSchaltersIstAusDamitTestsBeiDenRueckfragenBleiben() {
        assertThat(AutoSpeichern.an.getAsBoolean()).isFalse();
    }

    @Test
    void optionAnSpeichertStillOhneFrageUndMeldetGruenMitDemFestenText() throws Exception {
        AutoSpeichern.an = () -> true;
        frageAntwortet(Antwort.ABBRECHEN); // käme eine Frage, bliebe man (und der Test schlüge fehl)
        imFx(() -> {
            long vorher = Statusband.gezaehlt();
            assertThat(pruefen(true, true)).isEqualTo(Ergebnis.GESPEICHERT);
            assertThat(gespeichert.get()).isEqualTo(1);
            assertThat(gefragt.get()).isZero();
            assertThat(verworfen.get()).as("kein Verwerfen beim Verlassen").isZero();
            assertThat(Statusband.gezaehlt()).isEqualTo(vorher + 1);
            assertThat(Statusband.letzterTyp()).isEqualTo(MeldungBox.Typ.ERFOLG);
            assertThat(Statusband.letzterText()).isEqualTo("Automatisch zwischengespeichert").isEqualTo(EntwurfText.AUTO_GESPEICHERT);
        });
    }

    @Test
    void optionAnOhneAenderungenSpeichertNichtUndMeldetNichts() throws Exception {
        AutoSpeichern.an = () -> true;
        imFx(() -> {
            long vorher = Statusband.gezaehlt();
            assertThat(pruefen(false, true)).isEqualTo(Ergebnis.KEINE_AENDERUNG);
            assertThat(gespeichert.get()).isZero();
            assertThat(Statusband.gezaehlt()).isEqualTo(vorher);
        });
    }

    @Test
    void schlaegtDasStilleSpeichernFehlBleibtManMitRoterMeldungUndNichtsGehtVerloren() throws Exception {
        AutoSpeichern.an = () -> true;
        frageAntwortet(Antwort.VERWERFEN);
        imFx(() -> {
            assertThat(pruefen(true, false)).isEqualTo(Ergebnis.BLEIBEN);
            assertThat(Ergebnis.BLEIBEN.weiter()).isFalse();
            assertThat(verworfen.get()).isZero();
            assertThat(gefragt.get()).isZero();
            assertThat(Statusband.letzterTyp()).isEqualTo(MeldungBox.Typ.FEHLER);
            assertThat(Statusband.letzterText()).isEqualTo(EntwurfText.AUTO_FEHLER);
            // nach dem Fehler geht ein neuer Versuch (keine Freigabe)
            assertThat(pruefen(true, true)).isEqualTo(Ergebnis.GESPEICHERT);
        });
    }

    @Test
    void eineEigeneFehlermeldungDesFormularsBleibtStehen() throws Exception {
        AutoSpeichern.an = () -> true;
        imFx(() -> {
            Ergebnis e = FormularAuswahl.pruefen(true, () -> {
                Statusband.zeigen(MeldungBox.Typ.FEHLER, "Bitte einen Namen eintragen.");
                return false;
            }, verworfen::incrementAndGet);
            assertThat(e).isEqualTo(Ergebnis.BLEIBEN);
            assertThat(Statusband.letzterText()).isEqualTo("Bitte einen Namen eintragen.");
        });
    }

    @Test
    void zeigtDasSpeichernSeineErfolgsmeldungErsetztSieDieAutoMeldungUndEinHinweisBleibt() throws Exception {
        AutoSpeichern.an = () -> true;
        imFx(() -> {
            FormularAuswahl.pruefen(true, () -> {
                Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Profil gespeichert");
                return true;
            }, verworfen::incrementAndGet);
            assertThat(Statusband.letzterText()).as("nur eine Erfolgsmeldung").isEqualTo(EntwurfText.AUTO_GESPEICHERT);

            FormularAuswahl.waechterZuruecksetzen();
            FormularAuswahl.pruefen(true, () -> {
                Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Profil gespeichert");
                Statusband.zeigen(MeldungBox.Typ.HINWEIS, "Trage den Termin neu ein.");
                return true;
            }, verworfen::incrementAndGet);
            assertThat(Statusband.letzterText()).as("der Hinweis geht nicht verloren").isEqualTo("Trage den Termin neu ein.");
        });
    }

    @Test
    void optionAusFragtMitDerFrageAenderungenSpeichern() throws Exception {
        AutoSpeichern.an = () -> false;
        frageAntwortet(Antwort.VERWERFEN);
        imFx(() -> {
            long vorher = Statusband.gezaehlt();
            assertThat(pruefen(true, true)).isEqualTo(Ergebnis.VERWORFEN);
            assertThat(gefragt.get()).isEqualTo(1);
            assertThat(gespeichert.get()).isZero();
            assertThat(verworfen.get()).isEqualTo(1);
            assertThat(Statusband.gezaehlt()).as("keine Auto-Meldung").isEqualTo(vorher);
        });
    }

    // ---------- Ausnahmen: fragen IMMER ----------

    @Test
    void wasImmerFragtFragtAuchBeiOptionAn() throws Exception {
        AutoSpeichern.an = () -> true;
        frageAntwortet(Antwort.ABBRECHEN);
        imFx(() -> {
            assertThat(FormularAuswahl.pruefenImmerFragen(true, () -> {
                gespeichert.incrementAndGet();
                return true;
            }, verworfen::incrementAndGet)).isEqualTo(Ergebnis.BLEIBEN);
            assertThat(gefragt.get()).isEqualTo(1);
            assertThat(gespeichert.get()).isZero();
        });
    }

    @Test
    void dieImportVorschauFragtImmerUndStartetNieStillDenImport() throws Exception {
        AutoSpeichern.an = () -> true;
        frageAntwortet(Antwort.ABBRECHEN);
        imFx(() -> {
            List<de.studienplaner.service.ImportPaket> importiert = new ArrayList<>();
            ImportVorschauAnsicht a = ImportAnsichtTest.ansicht(ImportAnsichtTest.vorschau(), importiert);
            ImportAnsichtTest.haken(a.bereichZeilenFuerTest().get(0)).setSelected(false);
            assertThat(a.hatAenderungen()).isTrue();

            assertThat(a.verlassenErlaubt()).isFalse();
            assertThat(gefragt.get()).isEqualTo(1);
            assertThat(importiert).as("der Import startet nicht ohne Antwort").isEmpty();
        });
    }

    @Test
    void derImportOhneEntwurfFragtImmerAuchBeiOptionAn() throws Exception {
        AutoSpeichern.an = () -> true;
        frageAntwortet(Antwort.ABBRECHEN);
        ImportAblaufTest.Umgebung u = start(DIREKT);
        bis(u, 1);
        imFx(() -> {
            assertThat(u.ablauf.verlassenErlaubt()).isFalse();
            assertThat(gefragt.get()).isEqualTo(1);
        });
    }

    // ---------- Entwürfe ----------

    private static EntwurfAblauf ablauf(String schluessel) {
        return new EntwurfAblauf() {
            @Override
            public EntwurfService.Art art() {
                return EntwurfService.Art.LERNPLAN;
            }

            @Override
            public int schritt() {
                return 1;
            }

            @Override
            public int schritteGesamt() {
                return 3;
            }

            @Override
            public String beschreibung() {
                return "Lernplan Beispiel";
            }

            @Override
            public String schluessel() {
                return schluessel;
            }

            @Override
            public String entwurfAlsText() {
                return "{}";
            }

            @Override
            public void entwurfLaden(String daten, int schritt) {
            }
        };
    }

    @Test
    void einEntwurfWirdBeiOptionAnStillZwischengespeichertMitDerMeldung() throws Exception {
        AutoSpeichern.an = () -> true;
        EntwurfDialoge.zwischenFrage = () -> {
            gefragt.incrementAndGet();
            return Antwort.ABBRECHEN;
        };
        FakeEntwurfService f = new FakeEntwurfService();
        imFx(() -> {
            EntwurfSteuerung steuerung = new EntwurfSteuerung(f, 1L);
            assertThat(steuerung.verlassen(ablauf("5"), true, false, gespeichert::incrementAndGet, verworfen::incrementAndGet)).isTrue();
            assertThat(f.speicherungen).isEqualTo(1);
            assertThat(gespeichert.get()).isEqualTo(1);
            assertThat(gefragt.get()).isZero();
            assertThat(verworfen.get()).isZero();
            assertThat(Statusband.letzterText()).isEqualTo(EntwurfText.AUTO_GESPEICHERT);
        });
    }

    @Test
    void einNeuerLernplanDerNochNieZwischengespeichertWurdeFragtImmer() throws Exception {
        AutoSpeichern.an = () -> true;
        EntwurfDialoge.zwischenFrage = () -> {
            gefragt.incrementAndGet();
            return Antwort.ABBRECHEN;
        };
        FakeEntwurfService f = new FakeEntwurfService();
        imFx(() -> {
            assertThat(new EntwurfSteuerung(f, 1L).verlassen(ablauf("5"), true, true, () -> { }, () -> { })).isFalse();
            assertThat(gefragt.get()).isEqualTo(1);
            assertThat(f.speicherungen).isZero();
        });
    }

    @Test
    void ohneAenderungKommtNieEineFrageUndNieEinSpeichernAuchBeiOptionAus() throws Exception {
        EntwurfDialoge.zwischenFrage = () -> {
            gefragt.incrementAndGet();
            return Antwort.ABBRECHEN;
        };
        FakeEntwurfService f = new FakeEntwurfService();
        imFx(() -> {
            for (boolean an : new boolean[] {true, false}) {
                AutoSpeichern.an = () -> an;
                assertThat(new EntwurfSteuerung(f, 1L).verlassen(ablauf("5"), false, false, () -> { }, () -> { })).isTrue();
            }
            assertThat(gefragt.get()).isZero();
            assertThat(f.speicherungen).isZero();
        });
    }

    @Test
    void ersetzenFrageBleibtBeiOptionAnUndBehaltenSpeichertNichtUndMeldetNichts() throws Exception {
        AutoSpeichern.an = () -> true;
        FakeEntwurfService f = new FakeEntwurfService();
        boolean[] ersetzen = {false};
        EntwurfDialoge.ersetzenFrage = () -> {
            gefragt.incrementAndGet();
            return ersetzen[0];
        };
        imFx(() -> {
            new EntwurfSteuerung(f, 1L).speichern(ablauf("5")); // der vorhandene Entwurf für dasselbe Semester
            gefragt.set(0);
            long vorher = Statusband.gezaehlt();

            // Behalten: nichts wird überschrieben, keine grüne Meldung, der Ablauf darf verlassen werden
            assertThat(new EntwurfSteuerung(f, 1L).verlassen(ablauf("5"), true, false, () -> { }, () -> { })).isTrue();
            assertThat(gefragt.get()).as("kein stilles Überschreiben").isEqualTo(1);
            assertThat(f.speicherungen).isEqualTo(1);
            assertThat(Statusband.gezaehlt()).isEqualTo(vorher);

            // Ersetzen: gespeichert, jetzt mit Meldung
            ersetzen[0] = true;
            FormularAuswahl.waechterZuruecksetzen();
            assertThat(new EntwurfSteuerung(f, 1L).verlassen(ablauf("5"), true, false, () -> { }, () -> { })).isTrue();
            assertThat(f.speicherungen).isEqualTo(2);
            assertThat(Statusband.letzterText()).isEqualTo(EntwurfText.AUTO_GESPEICHERT);
        });
    }
}
