package de.studienplaner.ui;

import de.studienplaner.service.EinleseZustand;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.ImportText;
import de.studienplaner.ui.ImportAblaufTest.Umgebung;
import org.junit.jupiter.api.Test;

import static de.studienplaner.ui.ImportAblaufTest.DIREKT;
import static de.studienplaner.ui.ImportAblaufTest.bis;
import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static de.studienplaner.ui.ImportAblaufTest.start;
import static de.studienplaner.ui.ImportAblaufTest.warten;
import static org.assertj.core.api.Assertions.assertThat;

/** Zwischenspeichern und Weitermachen im Stine-Import: nur der ausgewertete Stand, im richtigen Schritt, mit den drei Antworten. */
class ImportEntwurfTest {

    private static final Long PROFIL = 1L;

    private static Umgebung ablaufMit(FakeEntwurfService f) throws Exception {
        Umgebung u = start(DIREKT);
        imFx(() -> u.ablauf.entwurfSteuerungSetzen(new EntwurfSteuerung(f, PROFIL)));
        return u;
    }

    private static void konto(Umgebung u) throws Exception {
        imFx(() -> {
            u.ablauf.kontoSchrittFuerTest();
            u.ablauf.einfuegenFuerTest().fire();
        });
        warten();
        imFx(() -> assertThat(u.ablauf.kontoKarteFuerTest().angezeigtFuerTest()).isEqualTo(EinleseZustand.Art.FERTIG));
    }

    @Test
    void ohneGelesenesHandbuchUndOhneAenderungWirdStillVerlassen() throws Exception {
        FakeEntwurfService f = new FakeEntwurfService();
        Umgebung u = ablaufMit(f);
        int[] gefragt = {0};
        EntwurfDialoge.zwischenFrage = () -> {
            gefragt[0]++;
            return FormularAuswahl.Antwort.ABBRECHEN;
        };
        try {
            imFx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                assertThat(u.ablauf.verlassenErlaubt()).isTrue();
                assertThat(gefragt[0]).isZero();
            });
        } finally {
            EntwurfDialoge.zwischenFrage = EntwurfDialoge::zwischenspeichernFragenFuerTest;
        }
    }

    @Test
    void mitGelesenemHandbuchFragtDerDialogUndAlleDreiAntwortenWirken() throws Exception {
        FormularAuswahl.Antwort[] antwort = {FormularAuswahl.Antwort.ABBRECHEN};
        int[] gefragt = {0};
        EntwurfDialoge.zwischenFrage = () -> {
            gefragt[0]++;
            return antwort[0];
        };
        try {
            // Zurück: bleibt, nichts gespeichert
            FakeEntwurfService f = new FakeEntwurfService();
            Umgebung u = ablaufMit(f);
            bis(u, 1);
            imFx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                assertThat(u.ablauf.verlassenErlaubt()).isFalse();
                assertThat(gefragt[0]).isEqualTo(1);
                assertThat(f.speicherungen).isZero();
            });
            // Nicht speichern: verlässt, nichts gespeichert, die Sitzung beginnt leer
            antwort[0] = FormularAuswahl.Antwort.VERWERFEN;
            imFx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                assertThat(u.ablauf.verlassenErlaubt()).isTrue();
                assertThat(f.speicherungen).isZero();
            });
            // Zwischenspeichern: speichert den ausgewerteten Stand und verlässt
            FakeEntwurfService g = new FakeEntwurfService();
            Umgebung v = ablaufMit(g);
            bis(v, 1);
            antwort[0] = FormularAuswahl.Antwort.SPEICHERN;
            imFx(() -> {
                FormularAuswahl.waechterZuruecksetzen();
                assertThat(v.ablauf.verlassenErlaubt()).isTrue();
                assertThat(g.speicherungen).isEqualTo(1);
                var gespeichert = g.laden(PROFIL, EntwurfService.Art.IMPORT).orElseThrow();
                assertThat(gespeichert.schritt()).isEqualTo(1);
                assertThat(gespeichert.beschreibung()).isEqualTo("Module-Import (Stine)");
                assertThat(gespeichert.daten()).contains("Alpha Einführung");
                FormularAuswahl.waechterZuruecksetzen();
            });
        } finally {
            EntwurfDialoge.zwischenFrage = EntwurfDialoge::zwischenspeichernFragenFuerTest;
            imFx(FormularAuswahl::waechterZuruecksetzen);
        }
    }

    @Test
    void imEntwurfStehtKeinRohtextKeineKopfzeileUndKeinNameDesKontos() throws Exception {
        FakeEntwurfService f = new FakeEntwurfService();
        Umgebung u = ablaufMit(f);
        bis(u, 1);
        konto(u);
        imFx(() -> {
            String text = u.ablauf.entwurfAlsText();
            assertThat(text).contains("Alpha Einführung").contains("Grundlagen Pflicht");
            // der Rohtext des Kontos (Zeilen wie die Tabellenzeile mit Tabulatoren, die Summenzeile, der Satz zum Bestehen) fehlt
            assertThat(text).doesNotContain("Zum Bestehen sind mindestens").doesNotContain("Gleitende Gesamtnote")
                    .doesNotContain("Erforderliche Credits für Abschluss").doesNotContain("\\t").doesNotContain("Studienergebnisse");
            assertThat(text).doesNotContain(ImportAblaufTest.KONTO);
        });
    }

    @Test
    void beimOeffnenStelltDerEntwurfAllesImRichtigenSchrittWiederHerOhneRohtext() throws Exception {
        FakeEntwurfService f = new FakeEntwurfService();
        Umgebung erster = ablaufMit(f);
        bis(erster, 1);
        konto(erster);
        imFx(() -> {
            erster.ablauf.fussFuerTest().weiter().knopf().fire(); // Konto -> Ziel
        });
        warten();
        imFx(() -> {
            assertThat(erster.ablauf.schrittFuerTest()).isEqualTo(2);
            new EntwurfSteuerung(f, PROFIL).speichern(erster.ablauf);
        });

        String[] frage = {null};
        EntwurfDialoge.fortsetzenFrage = text -> {
            frage[0] = text;
            return EntwurfDialoge.Fortsetzen.WEITERMACHEN;
        };
        try {
            Umgebung zweiter = ablaufMit(f);
            imFx(() -> assertThat(new EntwurfSteuerung(f, PROFIL).beimOeffnen(zweiter.ablauf)).isEqualTo(EntwurfSteuerung.Start.FORTGESETZT));
            warten();
            imFx(() -> {
                assertThat(frage[0]).isEqualTo("Module-Import (Stine), Schritt 3 von 4, zuletzt bearbeitet gestern.");
                assertThat(zweiter.ablauf.schrittFuerTest()).as("im gespeicherten Schritt").isEqualTo(2);
                assertThat(zweiter.ablauf.handbuchKarteFuerTest().angezeigtFuerTest()).isEqualTo(EinleseZustand.Art.FERTIG);
                assertThat(zweiter.ablauf.kontoKarteFuerTest().angezeigtFuerTest()).isEqualTo(EinleseZustand.Art.FERTIG);
                assertThat(zweiter.ablauf.dateiNameFuerTest().getText()).isEqualTo(ImportText.AUS_ENTWURF);
                assertThat(zweiter.ablauf.kontoTextFuerTest().getText()).as("kein Rohtext wiederhergestellt").isEmpty();
                assertThat(zweiter.ablauf.kontoTextFuerTest().getPromptText()).isEqualTo(ImportText.KONTO_AUS_ENTWURF);
                assertThat(zweiter.ablauf.entwurfAlsText()).isEqualTo(erster.ablauf.entwurfAlsText());
                // Weiter vom Ziel-Schritt aus geht (Vorschau wurde neu berechnet)
                assertThat(zweiter.ablauf.sitzungFuerTest().erreichbar(de.studienplaner.service.ImportSitzung.Schritt.ZIEL)).isTrue();
            });
        } finally {
            EntwurfDialoge.fortsetzenFrage = EntwurfDialoge::fortsetzenFragenFuerTest;
        }
    }

    @Test
    void nachDemImportIstDerEntwurfGeloescht() throws Exception {
        FakeEntwurfService f = new FakeEntwurfService();
        f.speichern(PROFIL, EntwurfService.Art.IMPORT, 3, "Module-Import (Stine)", "{}");
        Umgebung u = ablaufMit(f);
        bis(u, 3);
        imFx(() -> u.ablauf.fussFuerTest().weiter().knopf().fire()); // Ziel -> Vorschau
        warten();
        imFx(() -> u.ablauf.vorschauFuerTest().importierenFuerTest().knopf().fire());
        warten();
        imFx(() -> assertThat(f.vorhanden(PROFIL, EntwurfService.Art.IMPORT)).as("nach dem Import gelöscht").isFalse());
    }
}
