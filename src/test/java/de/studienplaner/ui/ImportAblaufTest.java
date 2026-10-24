package de.studienplaner.ui;

import de.studienplaner.service.ImportErgebnis;
import de.studienplaner.service.ImportPaket;
import de.studienplaner.service.ImportText;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/** Der Ablauf "Aus Stine importieren" mit erfundenen Daten: Schritte, Fehler in Klartext, Hintergrund-Task, Import und Profil öffnen. */
class ImportAblaufTest {

    private static final Executor DIREKT = Runnable::run;

    private static final String KONTO = String.join("\n",
            "Beispielwissenschaft\t\t\t",
            "Grundlagen Pflicht\t\t\t",
            "XA-ONE", "Alpha Einführung", "6,0", "2,3", "Bestanden",
            "XA-TWO", "Beta Werkstatt", "6,0", "b", "Bestanden",
            "XA 3(J)", "Gamma Praxis", "unvollständig", "Offen",
            "Grundlagen Pflicht\t\t\t", " \t12,0\t \tOffen",
            "Zum Bestehen sind mindestens 12,0 Credits zu erbringen.",
            "Beispielwissenschaft", " \t12,0\t \tOffen", "Erforderliche Credits für Abschluss: 12,0",
            "Gleitende Gesamtnote\t2,30") + "\n";

    /** Dialoge, die nichts öffnen und ihre Aufrufe merken. */
    private static final class Fake implements ImportAblauf.Dialoge {
        boolean bestaetigenAntwort = true;
        boolean oeffnenAntwort = true;
        String zwischenablage = KONTO;
        File pdf;
        final List<String> bestaetigt = new ArrayList<>();
        final List<String> geoeffnet = new ArrayList<>();

        @Override
        public boolean bestaetigen(String titel, String text, String ja) {
            bestaetigt.add(titel + "|" + text + "|" + ja);
            return bestaetigenAntwort;
        }

        @Override
        public boolean oeffnen(String titel, String frage) {
            geoeffnet.add(titel + "|" + frage);
            return oeffnenAntwort;
        }

        @Override
        public File pdfWaehlen(javafx.stage.Window fenster) {
            return pdf;
        }

        @Override
        public String zwischenablage() {
            return zwischenablage;
        }
    }

    private static final class Umgebung {
        final Fake dialoge = new Fake();
        final List<ImportPaket> importiert = new ArrayList<>();
        final List<Long> geoeffnet = new ArrayList<>();
        final AtomicBoolean zurueck = new AtomicBoolean();
        Function<ImportPaket, ImportErgebnis> importieren = paket -> {
            importiert.add(paket);
            return new ImportErgebnis(7L, "Stine-Import", paket.bereiche().size(), paket.anzahlModule(), 1, 1, 0, null, List.of());
        };
        String hinweis;
        ImportAblauf ablauf;

        ImportAblauf bauen(Executor executor) {
            ablauf = new ImportAblauf(paket -> importieren.apply(paket), () -> hinweis, geoeffnet::add, () -> zurueck.set(true), executor,
                    dialoge);
            Scene szene = new Scene(ablauf, 1200, 700);
            szene.getStylesheets().add(ImportAblaufTest.class.getResource("/studienplaner.css").toExternalForm());
            ablauf.applyCss();
            ablauf.layout();
            return ablauf;
        }
    }

    private static void imFx(Runnable aktion) throws Exception {
        ImportAnsichtTest.imFxThread(aktion);
    }

    /** Der Task meldet sein Ergebnis über runLater: Ein paar leere Läufe im FX-Thread lassen alles Ausstehende fertig werden. */
    private static void warten() throws Exception {
        for (int i = 0; i < 3; i++) {
            imFx(() -> { });
        }
    }

    private static Umgebung start(Executor executor) throws Exception {
        Umgebung u = new Umgebung();
        imFx(() -> u.bauen(executor));
        return u;
    }

    /** Text einfügen und "Weiter" (Schritt 1); bei {@code schritt >= 2} auch "Weiter" im Handbuch-Schritt (ohne PDF). */
    private static void bis(Umgebung u, int schritt) throws Exception {
        imFx(() -> {
            u.ablauf.kontoTextFuerTest().setText(KONTO);
            u.ablauf.kontoWeiterFuerTest().knopf().fire();
        });
        warten();
        if (schritt >= 2) {
            imFx(() -> u.ablauf.handbuchWeiterFuerTest().fire());
            warten();
        }
    }

    private static List<Labeled> texte(Node wurzel) {
        List<Labeled> liste = new ArrayList<>();
        sammeln(wurzel, liste);
        return liste;
    }

    private static void sammeln(Node knoten, List<Labeled> liste) {
        if (knoten instanceof Labeled l && l.getText() != null && !l.getText().isBlank()) {
            liste.add(l);
        }
        if (knoten instanceof javafx.scene.Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, liste));
        }
        if (knoten instanceof javafx.scene.control.TitledPane t && t.getContent() != null) {
            sammeln(t.getContent(), liste);
        }
        if (knoten instanceof javafx.scene.control.ScrollPane sp && sp.getContent() != null) {
            sammeln(sp.getContent(), liste);
        }
    }

    private static File pdfDatei() throws IOException {
        File datei = Files.createTempFile("handbuch-test", ".pdf").toFile();
        datei.deleteOnExit();
        try (PDDocument dokument = new PDDocument()) {
            for (List<String> zeilen : List.of(List.of("Studiengang", "Beispielwissenschaft"),
                    List.of("Modultyp Pflicht, empfohlenes Semester: 1", "Titel Alpha Einführung", "Sigle XA-ONE",
                            "Voraussetzungen für die Teilnahme Verbindlich: Keine", "Gesamtarbeitsaufwand des Moduls 6 LP"))) {
                PDPage seite = new PDPage();
                dokument.addPage(seite);
                try (PDPageContentStream inhalt = new PDPageContentStream(dokument, seite)) {
                    inhalt.beginText();
                    inhalt.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                    inhalt.newLineAtOffset(50, 750);
                    inhalt.setLeading(14);
                    for (String zeile : zeilen) {
                        inhalt.showText(zeile);
                        inhalt.newLine();
                    }
                    inhalt.endText();
                }
            }
            dokument.save(datei);
        }
        return datei;
    }

    // ---------- Schritt 1 ----------

    @Test
    void schrittEinsHatSchrittanzeigeGesperrtesWeiterUndVollstaendigeTexte() throws Exception {
        imFx(() -> {
            ImportAblauf ablauf = new Umgebung().bauen(DIREKT);

            assertThat(ablauf.schrittFuerTest()).isZero();
            assertThat(ablauf.schrittLabelsFuerTest()).extracting(Labeled::getText)
                    .containsExactly("1 Leistungskonto", "2 Modulhandbuch", "3 Vorschau", "4 Importieren");
            assertThat(ablauf.schrittLabelsFuerTest().get(0).getStyleClass()).contains("import-schritt-aktiv");
            assertThat(ablauf.kontoWeiterFuerTest().grund()).isEqualTo(ImportText.KONTO_WEITER_GRUND);
            assertThat(ablauf.kontoWeiterFuerTest().knopf().isDisabled()).isTrue();
            for (Labeled l : texte(ablauf)) {
                assertThat(l.getText()).doesNotContain("…").doesNotContain("...");
            }
            String alle = texte(ablauf).stream().map(Labeled::getText).reduce("", (x, y) -> x + "|" + y);
            assertThat(alle).contains(ImportText.KONTO_ANLEITUNG).contains(ImportText.DATENSCHUTZ).contains(ImportText.ZWISCHENABLAGE);

            ablauf.kontoTextFuerTest().setText("irgendetwas");
            assertThat(ablauf.kontoWeiterFuerTest().grund()).isNull();
        });
    }

    @Test
    void ausDerZwischenablageEinfuegenUndLeereZwischenablage() throws Exception {
        imFx(() -> {
            Umgebung u = new Umgebung();
            ImportAblauf ablauf = u.bauen(DIREKT);

            ablauf.einfuegenFuerTest().fire();
            assertThat(ablauf.kontoTextFuerTest().getText()).isEqualTo(KONTO);

            ablauf.kontoTextFuerTest().clear();
            u.dialoge.zwischenablage = "  ";
            ablauf.einfuegenFuerTest().fire();
            assertThat(ablauf.kontoTextFuerTest().getText()).isEmpty();
            assertThat(ablauf.kontoStatusFuerTest().getText()).isEqualTo(ImportText.ZWISCHENABLAGE_LEER);
        });
    }

    @Test
    void einUnlesbarerTextZeigtKlartextUndBleibtImSchritt() throws Exception {
        Umgebung u = start(DIREKT);
        imFx(() -> {
            u.ablauf.kontoTextFuerTest().setText("Das ist ein Satz.\nNoch ein Satz.\nUnd ein dritter Satz");
            u.ablauf.kontoWeiterFuerTest().knopf().fire();
        });
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isZero();
            assertThat(u.ablauf.kontoStatusFuerTest().getText()).isEqualTo(ImportText.KONTO_UNLESBAR)
                    .doesNotContain("Exception").doesNotContain("at de.");
            assertThat(u.ablauf.kontoTextFuerTest().getText()).isNotEmpty();
            assertThat(u.ablauf.kontoWeiterFuerTest().getParent().isDisabled()).isFalse();
        });
    }

    // ---------- Schritt 2 ----------

    @Test
    void schrittZweiIstOptionalUndFuehrtZurVorschau() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 1);
        imFx(() -> {
            ImportAblauf ablauf = u.ablauf;
            assertThat(ablauf.schrittFuerTest()).isEqualTo(1);
            assertThat(ablauf.schrittLabelsFuerTest().get(0).getText()).isEqualTo("✓ Leistungskonto");
            assertThat(ablauf.schrittLabelsFuerTest().get(1).getStyleClass()).contains("import-schritt-aktiv");
            assertThat(ablauf.dateiNameFuerTest().getText()).isEqualTo(ImportText.KEINE_DATEI);
            String alle = texte(ablauf).stream().map(Labeled::getText).reduce("", (x, y) -> x + "|" + y);
            assertThat(alle).contains(ImportText.HANDBUCH_ANLEITUNG).contains(ImportText.PDF_WAEHLEN);
            ablauf.handbuchWeiterFuerTest().fire(); // ohne Handbuch
        });
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(2);
            assertThat(u.ablauf.vorschauFuerTest()).isNotNull();
            assertThat(u.ablauf.vorschauFuerTest().zusammenfassungFuerTest().getText())
                    .isEqualTo("1 Bereich · 2 Module · 2 bestandene werden eingetragen");
        });
    }

    @Test
    void einePdfWirdGewaehltGelesenUndEinKaputtesPdfZeigtKlartext() throws Exception {
        File gut = pdfDatei();
        File kaputt = Files.createTempFile("kaputt", ".pdf").toFile();
        kaputt.deleteOnExit();
        Files.writeString(kaputt.toPath(), "kein pdf");
        Umgebung u = start(DIREKT);
        bis(u, 1);
        imFx(() -> {
            u.dialoge.pdf = kaputt;
            u.ablauf.pdfWaehlenFuerTest().fire();
            assertThat(u.ablauf.dateiNameFuerTest().getText()).isEqualTo(kaputt.getName());
            u.ablauf.handbuchWeiterFuerTest().fire();
        });
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(1);
            assertThat(u.ablauf.handbuchStatusFuerTest().getText()).isEqualTo(ImportText.HANDBUCH_DATEI);
            u.dialoge.pdf = gut;
            u.ablauf.pdfWaehlenFuerTest().fire();
            u.ablauf.handbuchWeiterFuerTest().fire();
        });
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(2);
            // Alpha steht im Handbuch: Die Quelle heißt "aus Handbuch".
            String alle = texte(u.ablauf.vorschauFuerTest()).stream().map(Labeled::getText).reduce("", (x, y) -> x + "|" + y);
            assertThat(alle).contains("aus Handbuch");
        });
    }

    // ---------- Hintergrund ----------

    @Test
    void waehrendDesLesensSindDieKnoepfeGesperrtUndDasVerlassenNichtMoeglich() throws Exception {
        List<Runnable> wartend = new ArrayList<>();
        Umgebung u = start(wartend::add);
        imFx(() -> {
            u.ablauf.kontoTextFuerTest().setText(KONTO);
            u.ablauf.kontoWeiterFuerTest().knopf().fire();

            assertThat(wartend).hasSize(1);
            assertThat(u.ablauf.schrittFuerTest()).isZero();
            assertThat(u.ablauf.kontoStatusFuerTest().getText()).isEqualTo(ImportText.WIRD_GELESEN);
            assertThat(u.ablauf.kontoWeiterFuerTest().getParent().isDisabled()).isTrue();
            assertThat(u.ablauf.verlassenErlaubt()).isFalse();
            wartend.get(0).run();
        });
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(1);
            assertThat(u.ablauf.kontoStatusFuerTest().getText()).isEmpty();
        });
    }

    @Test
    void dieArbeitLaeuftAusserhalbUndDasErgebnisKommtAufDemFxThread() throws Exception {
        imFx(() -> { }); // Toolkit sicherstellen
        CountDownLatch fertig = new CountDownLatch(1);
        AtomicReference<Boolean> arbeitImFx = new AtomicReference<>();
        AtomicReference<Boolean> ergebnisImFx = new AtomicReference<>();
        AtomicReference<String> ergebnis = new AtomicReference<>();
        Platform.runLater(() -> HintergrundArbeit.starten(HintergrundArbeit.THREAD, () -> {
            arbeitImFx.set(Platform.isFxApplicationThread());
            return "fertig";
        }, wert -> {
            ergebnisImFx.set(Platform.isFxApplicationThread());
            ergebnis.set(wert);
            fertig.countDown();
        }, fehler -> fertig.countDown()));
        assertThat(fertig.await(30, TimeUnit.SECONDS)).isTrue();
        assertThat(arbeitImFx.get()).isFalse();
        assertThat(ergebnisImFx.get()).isTrue();
        assertThat(ergebnis.get()).isEqualTo("fertig");
    }

    // ---------- Import ----------

    @Test
    void importBestaetigtLegtDasPaketAnUndDasNeueProfilWirdGeoeffnet() throws Exception {
        Umgebung u = start(DIREKT);
        u.hinweis = "Es gibt schon ein Profil.";
        bis(u, 2);
        imFx(() -> u.ablauf.vorschauFuerTest().importierenFuerTest().knopf().fire());
        warten();
        imFx(() -> {
            assertThat(u.dialoge.bestaetigt).hasSize(1);
            assertThat(u.dialoge.bestaetigt.get(0)).contains(ImportText.BESTAETIGEN_TITEL).contains("neues Profil")
                    .contains("unverändert").contains("Es gibt schon ein Profil.").endsWith("|" + ImportText.IMPORTIEREN);
            assertThat(u.importiert).hasSize(1);
            assertThat(u.dialoge.geoeffnet).hasSize(1);
            assertThat(u.dialoge.geoeffnet.get(0)).contains("Neues Profil jetzt öffnen?");
            assertThat(u.geoeffnet).containsExactly(7L);
            assertThat(u.ablauf.verlassenErlaubt()).isTrue(); // nach dem Import fragt nichts mehr
        });
    }

    @Test
    void spaeterFuehrtZurueckZuDenOptionen() throws Exception {
        Umgebung u = start(DIREKT);
        u.dialoge.oeffnenAntwort = false;
        bis(u, 2);
        imFx(() -> u.ablauf.vorschauFuerTest().importierenFuerTest().knopf().fire());
        warten();
        imFx(() -> {
            assertThat(u.importiert).hasSize(1);
            assertThat(u.geoeffnet).isEmpty();
            assertThat(u.zurueck.get()).isTrue();
        });
    }

    @Test
    void ohneBestaetigungWirdNichtImportiert() throws Exception {
        Umgebung u = start(DIREKT);
        u.dialoge.bestaetigenAntwort = false;
        bis(u, 2);
        imFx(() -> u.ablauf.vorschauFuerTest().importierenFuerTest().knopf().fire());
        warten();
        imFx(() -> {
            assertThat(u.importiert).isEmpty();
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(2);
        });
    }

    @Test
    void scheitertDerImportBleibtManInDerVorschauOhneStacktrace() throws Exception {
        Umgebung u = start(DIREKT);
        u.importieren = paket -> {
            throw new IllegalStateException("interner Fehler mit Technik");
        };
        bis(u, 2);
        imFx(() -> u.ablauf.vorschauFuerTest().importierenFuerTest().knopf().fire());
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(2);
            assertThat(u.geoeffnet).isEmpty();
            assertThat(u.dialoge.geoeffnet).isEmpty();
            assertThat(ImportText.importFehler(new IllegalStateException("interner Fehler mit Technik")))
                    .isEqualTo(ImportText.FEHLER_ALLGEMEIN).doesNotContain("Technik");
            assertThat(ImportText.importFehler(new IllegalArgumentException("Ein Modul gibt es schon.")))
                    .contains(ImportText.FEHLER_ALLGEMEIN).contains("Ein Modul gibt es schon.");
        });
    }

    // ---------- Verlassen ----------

    @Test
    void ohneEingabenDarfManSofortGehen() throws Exception {
        imFx(() -> assertThat(new Umgebung().bauen(DIREKT).verlassenErlaubt()).isTrue());
    }

    @Test
    void abbrechenFuehrtZurueckOhneDenImportAnzustossen() throws Exception {
        imFx(() -> {
            Umgebung u = new Umgebung();
            ImportAblauf ablauf = u.bauen(DIREKT);
            Button abbrechen = (Button) texte(ablauf).stream().filter(l -> l instanceof Button b && b.getText().equals(ImportText.ABBRECHEN))
                    .findFirst().orElseThrow();

            abbrechen.fire();

            assertThat(u.zurueck.get()).isTrue();
            assertThat(u.importiert).isEmpty();
        });
    }
}
