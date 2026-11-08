package de.studienplaner.ui;

import de.studienplaner.service.ImportErgebnis;
import de.studienplaner.service.ImportPaket;
import de.studienplaner.service.ImportText;
import de.studienplaner.service.ProfilEingabe;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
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
@org.junit.jupiter.api.Tag("ui")
class ImportAblaufTest {

    static final Executor DIREKT = Runnable::run;

    static final String KONTO = String.join("\n",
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
    static final class Fake implements ImportAblauf.Dialoge {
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

    static final class Umgebung {
        final Fake dialoge = new Fake();
        final List<ImportPaket> importiert = new ArrayList<>();
        final List<Long> geoeffnet = new ArrayList<>();
        final AtomicBoolean zurueck = new AtomicBoolean();
        final List<ProfilEingabe> profile = new ArrayList<>();
        Function<ImportPaket, ImportErgebnis> importieren = paket -> {
            importiert.add(paket);
            return new ImportErgebnis(7L, "Mein Studium", paket.bereiche().size(), paket.anzahlModule(), 1, 1, 0, List.of());
        };
        /** Prüft die Angaben wie der Profilservice: ein leerer Name ist ein Fehler. */
        final java.util.function.Consumer<ProfilEingabe> pruefer = e -> {
            if (e.name() == null || e.name().isBlank()) {
                throw new IllegalArgumentException("Bitte einen Namen für den Studiengang angeben.");
            }
        };
        /** Die Uhr des Ablaufs: Standard springt bei jedem Lesen um 1 s (die Mindestdauer ist sofort um), sonst manuell. */
        long zeit;
        boolean schnell = true;
        ImportAblauf ablauf;
        final File pdf = pdfDateiOhneFehler();

        ImportAblauf bauen(Executor executor) {
            ablauf = new ImportAblauf((paket, profil) -> {
                profile.add(profil);
                return importieren.apply(paket);
            }, geoeffnet::add, () -> zurueck.set(true), executor, dialoge, pruefer, () -> schnell ? (zeit += 1000) : zeit, 0, Long.MAX_VALUE / 4);
            Scene szene = new Scene(ablauf, 1200, 700);
            szene.getStylesheets().add(ImportAblaufTest.class.getResource("/studienplaner.css").toExternalForm());
            ablauf.applyCss();
            ablauf.layout();
            return ablauf;
        }
    }

    static void imFx(Runnable aktion) throws Exception {
        ImportAnsichtTest.imFxThread(aktion);
    }

    /** Der Task meldet sein Ergebnis über runLater: Ein paar leere Läufe im FX-Thread lassen alles Ausstehende fertig werden. */
    static void warten() throws Exception {
        for (int i = 0; i < 3; i++) {
            imFx(() -> { });
        }
    }

    /** Wartet (mit echten Pulsen), bis die Karte die Art zeigt: Das Lesen nach dem Tippen beginnt über einen Zeitgeber. */
    private static void bisArt(StatusKarte karte, de.studienplaner.service.EinleseZustand.Art art) throws Exception {
        for (int i = 0; i < 200 && karte.angezeigtFuerTest() != art; i++) {
            Thread.sleep(20);
            imFx(() -> karte.aktualisieren());
        }
        assertThat(karte.angezeigtFuerTest()).isEqualTo(art);
    }

    static Umgebung start(Executor executor) throws Exception {
        Umgebung u = new Umgebung();
        imFx(() -> u.bauen(executor));
        return u;
    }

    /** Schritt 1: PDF wählen und "Weiter"; bei {@code schritt >= 2} auch "Weiter" im Konto-Schritt (ohne Leistungskonto). */
    static void bis(Umgebung u, int schritt) throws Exception {
        imFx(() -> {
            u.dialoge.pdf = u.pdf;
            u.ablauf.pdfWaehlenFuerTest().fire();
        });
        warten();
        imFx(() -> u.ablauf.handbuchWeiterFuerTest().knopf().fire());
        if (schritt >= 2) {
            imFx(() -> u.ablauf.kontoWeiterFuerTest().knopf().fire());
            warten();
        }
        if (schritt >= 3) {
            imFx(() -> u.ablauf.fussFuerTest().weiter().knopf().fire());
            warten();
        }
    }

    static List<Labeled> texte(Node wurzel) {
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

    private static File pdfDateiOhneFehler() {
        try {
            return pdfDatei();
        } catch (IOException e) {
            throw new IllegalStateException(e);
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

    // ---------- Schritt 1: Modulhandbuch ----------

    @Test
    void schrittEinsIstDasHandbuchMitSchrittanzeigeGesperrtemWeiterUndVollstaendigenTexten() throws Exception {
        imFx(() -> {
            ImportAblauf ablauf = new Umgebung().bauen(DIREKT);

            assertThat(ablauf.schrittFuerTest()).isZero();
            assertThat(ablauf.schrittKnoepfeFuerTest()).extracting(Labeled::getText)
                    .containsExactly("1 Modulhandbuch", "2 Leistungskonto", "3 Ziel", "4 Vorschau");
            assertThat(ablauf.schrittKnoepfeFuerTest().get(0).getStyleClass()).contains("import-schritt-aktiv");
            assertThat(ablauf.handbuchWeiterFuerTest().grund()).isEqualTo(ImportText.HANDBUCH_WEITER_GRUND);
            assertThat(FehlerkonzeptHilfe.grau(ablauf.handbuchWeiterFuerTest().knopf())).isTrue();
            for (Labeled l : texte(ablauf)) {
                assertThat(l.getText()).doesNotContain("…").doesNotContain("...");
            }
            String alle = texte(ablauf).stream().map(Labeled::getText).reduce("", (x, y) -> x + "|" + y);
            assertThat(alle).contains(ImportText.HANDBUCH_ANLEITUNG).contains(ImportText.DATENSCHUTZ).contains(ImportText.PDF_WAEHLEN)
                    .contains(ImportText.HILFE_LINK).contains(ImportText.KEINE_DATEI);
        });
    }

    @Test
    void einKaputtesPdfZeigtDenFehlerInKlartextUndSperrtWeiter() throws Exception {
        File kaputt = Files.createTempFile("kaputt", ".pdf").toFile();
        kaputt.deleteOnExit();
        Files.writeString(kaputt.toPath(), "kein pdf");
        Umgebung u = start(DIREKT);
        imFx(() -> {
            u.dialoge.pdf = kaputt;
            u.ablauf.pdfWaehlenFuerTest().fire();
            assertThat(u.ablauf.dateiNameFuerTest().getText()).isEqualTo(kaputt.getName());
        });
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isZero();
            assertThat(u.ablauf.handbuchKarteFuerTest().angezeigtFuerTest()).isEqualTo(de.studienplaner.service.EinleseZustand.Art.FEHLER);
            String alle = texte(u.ablauf.handbuchKarteFuerTest()).stream().map(Labeled::getText).reduce("", (x, y) -> x + "|" + y);
            assertThat(alle).contains(ImportText.HANDBUCH_DATEI).contains(ImportText.HANDBUCH_FEHLER_TIPP).doesNotContain("Exception");
            assertThat(u.ablauf.handbuchKarteFuerTest().getStyleClass()).contains("status-fehler");
            assertThat(u.ablauf.handbuchWeiterFuerTest().grund()).isEqualTo(ImportText.HANDBUCH_FEHLER_GRUND);
        });
    }

    @Test
    void dasLesenDesHandbuchsBeginntSofortDieKarteZeigtLadenDannHakenUndWeiterWirdZurHauptaktion() throws Exception {
        Umgebung u = start(DIREKT);
        imFx(() -> {
            u.schnell = false; // manuelle Uhr: das Ergebnis wird erst nach 600 ms gezeigt
            u.dialoge.pdf = u.pdf;
            u.ablauf.pdfWaehlenFuerTest().fire();
        });
        warten();
        imFx(() -> {
            StatusKarte karte = u.ablauf.handbuchKarteFuerTest();
            assertThat(karte.angezeigtFuerTest()).isEqualTo(de.studienplaner.service.EinleseZustand.Art.LAEDT);
            assertThat(karte.lookup(".status-lade")).isNotNull();
            assertThat(texte(karte).stream().map(Labeled::getText)).contains(ImportText.WIRD_GELESEN);
            assertThat(u.ablauf.handbuchWeiterFuerTest().grund()).isEqualTo(ImportText.HANDBUCH_LIEST_GRUND);
            assertThat(u.ablauf.handbuchWeiterFuerTest().knopf().getStyleClass()).doesNotContain("hauptknopf");
            u.zeit = 700;
            karte.aktualisieren();
            assertThat(karte.angezeigtFuerTest()).isEqualTo(de.studienplaner.service.EinleseZustand.Art.FERTIG);
            assertThat(karte.getStyleClass()).contains("status-ok");
            List<String> zeilen = texte(karte).stream().map(Labeled::getText).toList();
            assertThat(zeilen).contains("✓", ImportText.ERFOLG, ImportText.WEITER_HINWEIS, "Modulhandbuch gelesen: 1 Modul.");
            assertThat(zeilen).allSatisfy(t -> assertThat(t).doesNotContain("…").doesNotContain("..."));
            assertThat(u.ablauf.handbuchWeiterFuerTest().grund()).isNull();
            assertThat(u.ablauf.handbuchWeiterFuerTest().knopf().getStyleClass()).contains("hauptknopf");
        });
    }

    @Test
    void weiterLaesstSichMitEnterAusloesenUndHatDabeiNichtAutomatischDenFokus() throws Exception {
        Umgebung u = start(DIREKT);
        imFx(() -> {
            u.dialoge.pdf = u.pdf;
            u.ablauf.pdfWaehlenFuerTest().fire();
        });
        warten();
        imFx(() -> {
            javafx.scene.control.Button weiter = u.ablauf.handbuchWeiterFuerTest().knopf();
            assertThat(weiter.isFocused()).as("der Fokus springt nicht von selbst auf Weiter").isFalse();
            weiter.requestFocus();
            javafx.event.Event.fireEvent(weiter, new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
                    javafx.scene.input.KeyCode.ENTER, false, false, false, false));
            javafx.event.Event.fireEvent(weiter, new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_RELEASED, "", "",
                    javafx.scene.input.KeyCode.ENTER, false, false, false, false));
            assertThat(u.ablauf.schrittFuerTest()).as("Enter löst Weiter genau einmal aus").isEqualTo(1);
        });
    }

    // ---------- Schritt 2: Leistungskonto ----------

    @Test
    void schrittZweiIstDasOptionaleLeistungskontoMitWegbeschreibung() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 1);
        imFx(() -> {
            ImportAblauf ablauf = u.ablauf;
            assertThat(ablauf.schrittFuerTest()).isEqualTo(1);
            assertThat(ablauf.schrittKnoepfeFuerTest().get(0).getText()).isEqualTo("✓ Modulhandbuch");
            assertThat(ablauf.schrittKnoepfeFuerTest().get(1).getStyleClass()).contains("import-schritt-aktiv");
            assertThat(FehlerkonzeptHilfe.grau(ablauf.kontoWeiterFuerTest().knopf())).isFalse(); // freiwillig: es geht auch ohne Text
            assertThat(ablauf.kontoWeiterFuerTest().knopf().getText()).isEqualTo(ImportText.UEBERSPRINGEN);
            for (Labeled l : texte(ablauf)) {
                assertThat(l.getText()).doesNotContain("…").doesNotContain("...");
            }
            String alle = texte(ablauf).stream().map(Labeled::getText).reduce("", (x, y) -> x + "|" + y);
            assertThat(alle).contains(ImportText.KONTO_OPTIONAL).contains(ImportText.KONTO_ANLEITUNG).contains(ImportText.ZWISCHENABLAGE)
                    .contains(ImportText.ZURUECKSETZEN).contains(ImportText.HILFE_LINK);
            assertThat(ImportText.KONTO_ANLEITUNG).contains("Studium").contains("Prüfungen").contains("Leistungskonto")
                    .contains("Strg + A").contains("Strg + C").contains("Fahre in Stine oben mit der Maus über „Studium“");
        });
    }

    @Test
    void einfuegenUndZuruecksetzenSindMitStrgZRueckgaengigZuMachen() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 1);
        imFx(() -> {
            TextArea feld = u.ablauf.kontoTextFuerTest();
            feld.requestFocus();

            u.ablauf.einfuegenFuerTest().fire();
            assertThat(feld.getText()).isEqualTo(KONTO);
            assertThat(feld.isUndoable()).isTrue();
            feld.undo();
            assertThat(feld.getText()).isEmpty();

            u.ablauf.einfuegenFuerTest().fire();
            u.ablauf.zuruecksetzenFuerTest().fire();
            assertThat(feld.getText()).isEmpty();
            assertThat(feld.isUndoable()).isTrue();
            feld.undo();
            assertThat(feld.getText()).isEqualTo(KONTO);
            assertThat(u.ablauf.zuruecksetzenFuerTest().getTooltip().getText()).isEqualTo(ImportText.ZURUECKSETZEN_TIPP);
        });
    }

    @Test
    void leereZwischenablageZeigtEineKurzeZeile() throws Exception {
        Umgebung u = start(DIREKT);
        u.dialoge.zwischenablage = "  ";
        bis(u, 1);
        imFx(() -> {
            u.ablauf.einfuegenFuerTest().fire();
            assertThat(u.ablauf.kontoTextFuerTest().getText()).isEmpty();
            assertThat(u.ablauf.kontoStatusFuerTest().getText()).isEqualTo(ImportText.ZWISCHENABLAGE_LEER);
        });
    }

    @Test
    void einUnlesbarerTextZeigtDasRoteKreuzMitKlartextUndSperrtWeiter() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 1);
        imFx(() -> u.ablauf.kontoTextFuerTest().setText("Das ist ein Satz.\nNoch ein Satz.\nUnd ein dritter Satz"));
        bisArt(u.ablauf.kontoKarteFuerTest(), de.studienplaner.service.EinleseZustand.Art.FEHLER);
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(1);
            String alle = texte(u.ablauf.kontoKarteFuerTest()).stream().map(Labeled::getText).reduce("", (x, y) -> x + "|" + y);
            assertThat(alle).contains("✕").contains(ImportText.KONTO_UNLESBAR).contains(ImportText.KONTO_FEHLER_TIPP)
                    .doesNotContain("Exception").doesNotContain("at de.");
            assertThat(u.ablauf.kontoWeiterFuerTest().grund()).isEqualTo(ImportText.KONTO_FEHLER_GRUND);
            assertThat(u.ablauf.kontoTextFuerTest().getText()).isNotEmpty();
            u.ablauf.kontoTextFuerTest().clear();
            assertThat(u.ablauf.kontoKarteFuerTest().angezeigtFuerTest()).isEqualTo(de.studienplaner.service.EinleseZustand.Art.LEER);
            assertThat(u.ablauf.kontoWeiterFuerTest().knopf().getText()).isEqualTo(ImportText.UEBERSPRINGEN);
            assertThat(u.ablauf.kontoWeiterFuerTest().grund()).isNull();
        });
    }

    @Test
    void dasKontoWirdNachDemEinfuegenAutomatischGelesenUndNenntDieZahlen() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 1);
        imFx(() -> {
            u.ablauf.kontoTextFuerTest().setText(KONTO);
            // sofort nach dem Einfügen: Laden, Weiter gesperrt mit Grund
            assertThat(u.ablauf.kontoKarteFuerTest().angezeigtFuerTest()).isEqualTo(de.studienplaner.service.EinleseZustand.Art.LAEDT);
            assertThat(u.ablauf.kontoWeiterFuerTest().grund()).isEqualTo(ImportText.KONTO_LIEST_GRUND);
            assertThat(u.ablauf.kontoWeiterFuerTest().knopf().getText()).isEqualTo(ImportText.WEITER);
        });
        bisArt(u.ablauf.kontoKarteFuerTest(), de.studienplaner.service.EinleseZustand.Art.FERTIG);
        imFx(() -> {
            List<String> zeilen = texte(u.ablauf.kontoKarteFuerTest()).stream().map(Labeled::getText).toList();
            assertThat(zeilen).contains(ImportText.ERFOLG, ImportText.WEITER_HINWEIS, "Leistungskonto gelesen: 3 Module, 2 bestanden.");
            assertThat(u.ablauf.kontoWeiterFuerTest().grund()).isNull();
            assertThat(u.ablauf.kontoWeiterFuerTest().knopf().getStyleClass()).contains("hauptknopf");
        });
    }

    @Test
    void ohneKontoGehtEsZurVorschauMitAllenModulenOffen() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 3);
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(3);
            assertThat(u.ablauf.schrittKnoepfeFuerTest().get(3).getStyleClass()).contains("import-schritt-aktiv");
            assertThat(u.ablauf.vorschauFuerTest().zusammenfassungFuerTest().getText())
                    .isEqualTo("1 Bereich · 1 Modul · keine bestandenen Module");
        });
    }

    @Test
    void mitKontoKommtDerStandDazu() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 1);
        imFx(() -> {
            u.ablauf.kontoTextFuerTest().setText(KONTO);
        });
        bisArt(u.ablauf.kontoKarteFuerTest(), de.studienplaner.service.EinleseZustand.Art.FERTIG);
        imFx(() -> u.ablauf.kontoWeiterFuerTest().knopf().fire());
        warten();
        imFx(() -> u.ablauf.fussFuerTest().weiter().knopf().fire());
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(3);
            assertThat(u.ablauf.vorschauFuerTest().zusammenfassungFuerTest().getText())
                    .isEqualTo("1 Bereich · 2 Module · 2 bestandene werden eingetragen");
            // XA-ONE steht im Handbuch: Die Quelle heißt "aus Handbuch"
            String alle = texte(u.ablauf.vorschauFuerTest()).stream().map(Labeled::getText).reduce("", (x, y) -> x + "|" + y);
            assertThat(alle).contains("aus Handbuch");
        });
    }

    // ---------- Hintergrund ----------

    @Test
    void waehrendDesLesensIstWeiterGesperrtUndDasErgebnisKommtErstNachDemLesen() throws Exception {
        List<Runnable> wartend = new ArrayList<>();
        Umgebung u = start(wartend::add);
        imFx(() -> {
            u.dialoge.pdf = u.pdf;
            u.ablauf.pdfWaehlenFuerTest().fire();

            assertThat(wartend).hasSize(1);
            assertThat(u.ablauf.schrittFuerTest()).isZero();
            assertThat(u.ablauf.handbuchKarteFuerTest().angezeigtFuerTest()).isEqualTo(de.studienplaner.service.EinleseZustand.Art.LAEDT);
            assertThat(u.ablauf.handbuchWeiterFuerTest().grund()).isEqualTo(ImportText.HANDBUCH_LIEST_GRUND);
            wartend.get(0).run();
        });
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isZero();
            assertThat(u.ablauf.handbuchKarteFuerTest().angezeigtFuerTest()).isEqualTo(de.studienplaner.service.EinleseZustand.Art.FERTIG);
            assertThat(u.ablauf.handbuchWeiterFuerTest().grund()).isNull();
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

    // ---------- Profil-Schritt und Import ----------

    private static javafx.scene.control.TextField profilName(Umgebung u) {
        u.ablauf.applyCss();
        u.ablauf.layout();
        return (javafx.scene.control.TextField) u.ablauf.profilSeiteFuerTest().lookupAll(".text-field").stream()
                .filter(n -> "z. B. Wirtschaftsinformatik".equals(((javafx.scene.control.TextField) n).getPromptText()))
                .findFirst().orElseThrow();
    }

    private static javafx.scene.control.Button knopf(Node wurzel, String text) {
        return (javafx.scene.control.Button) wurzel.lookupAll(".button").stream()
                .filter(n -> n instanceof javafx.scene.control.Button b && text.equals(b.getText())).findFirst().orElseThrow();
    }

    /** Im Schritt Ziel: Name eintragen (falls angegeben), Weiter zur Vorschau und dort Importieren. */
    private static void profilBestaetigen(Umgebung u, String name) {
        if (name != null) {
            profilName(u).setText(name);
        }
        u.ablauf.fussFuerTest().weiter().knopf().fire();
        if (u.ablauf.schrittFuerTest() == 3) {
            u.ablauf.vorschauFuerTest().importierenFuerTest().knopf().fire();
        }
    }

    @Test
    void nachDemKontoKommtDerZielSchrittMitDemFormularDerProfileUndVorbelegung() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 2);
        imFx(() -> {
            assertThat(u.ablauf.schrittKnoepfeFuerTest()).extracting(Labeled::getText)
                    .containsExactly("✓ Modulhandbuch", "2 Leistungskonto", "3 Ziel", "4 Vorschau");
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(2);
            assertThat(u.ablauf.schrittKnoepfeFuerTest().get(2).getStyleClass()).contains("import-schritt-aktiv");
            assertThat(u.dialoge.bestaetigt).isEmpty(); // erst "Importieren" in der Vorschau bestätigt
            u.ablauf.applyCss();
            u.ablauf.layout();
            javafx.scene.Parent seite = u.ablauf.profilSeiteFuerTest();
            List<String> alle = texte(seite).stream().map(Labeled::getText).toList();
            // dasselbe Formular wie beim manuellen Anlegen: gleiche Felder
            assertThat(alle).contains(ImportText.ZIEL_TITEL, ImportText.ZIEL_NEU, "Studiengang", "Abschluss", "1. Fachsemester",
                    "Aktuelles Semester", "Gesamt-LP", "Regelstudienzeit (Semester)", "Bereits erreichte LP",
                    "Erlaubte Prüfungsversuche pro Modul", ImportText.WEITER, ImportText.ZURUECK, ImportText.ABBRECHEN);
            assertThat(alle).allSatisfy(t -> assertThat(t).doesNotContain("…").doesNotContain("..."));
            assertThat(profilName(u).getText()).isNotBlank().isNotEqualTo("Stine-Import");
            // Gesamt-LP und Regelstudienzeit sind aus dem Import vorbelegt
            List<String> felder = seite.lookupAll(".text-field").stream().map(n -> ((javafx.scene.control.TextField) n).getText())
                    .toList();
            assertThat(felder).contains(String.valueOf(u.ablauf.sitzungFuerTest().vorschau().paket(u.ablauf.sitzungFuerTest().auswahl()).gesamtCp()));
        });
    }

    @Test
    void einLeererProfilnameZeigtEinenFehlerAmFormularUndImportiertNichts() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 2);
        imFx(() -> profilBestaetigen(u, ""));
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(2);
            assertThat(u.importiert).isEmpty();
            assertThat(u.dialoge.bestaetigt).isEmpty();
            // Weiter ist gesperrt, bis der Name da ist (Pflichtfeld); der Grund steht als Tooltip am Knopf
            javafx.scene.control.Button importieren = u.ablauf.fussFuerTest().weiter().knopf();
            assertThat(FehlerkonzeptHilfe.grau(importieren)).isTrue();
            profilName(u).setText("Mein Studium");
            assertThat(FehlerkonzeptHilfe.grau(importieren)).isFalse();
        });
    }

    @Test
    void zurueckImZielSchrittFuehrtZumKonto() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 2);
        imFx(() -> {
            u.ablauf.fussFuerTest().zurueck().knopf().fire();
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(1);
            assertThat(u.zurueck.get()).isFalse();
        });
    }

    @Test
    void dasProfilWirdMitDenBestaetigtenAngabenAngelegt() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 2);
        imFx(() -> profilBestaetigen(u, "Mein Studium"));
        warten();
        imFx(() -> {
            assertThat(u.profile).hasSize(1);
            assertThat(u.profile.get(0).name()).isEqualTo("Mein Studium");
            assertThat(u.profile.get(0).gesamtCp()).isEqualTo(u.importiert.get(0).gesamtCp());
            assertThat(u.profile.get(0).aktuellesSemester()).isEqualTo(1);
            assertThat(u.profile.get(0).erreichteCp()).isZero();
            assertThat(u.profile.get(0).erlaubteVersuche()).isEqualTo(4);
        });
    }

    // ---------- Import ----------

    @Test
    void importBestaetigtLegtDasPaketAnUndDasNeueProfilWirdGeoeffnet() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 2);
        imFx(() -> profilBestaetigen(u, "Mein Studium"));
        warten();
        imFx(() -> {
            assertThat(u.dialoge.bestaetigt).hasSize(1);
            assertThat(u.dialoge.bestaetigt.get(0)).startsWith("Importieren?|Es wird ein neues Profil angelegt. Dein bisheriges Profil bleibt unverändert.")
                    .doesNotContain("ersetzen").doesNotContain("ergänz").endsWith("|" + ImportText.IMPORTIEREN);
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
        imFx(() -> profilBestaetigen(u, "Mein Studium"));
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
        imFx(() -> profilBestaetigen(u, "Mein Studium"));
        warten();
        imFx(() -> {
            assertThat(u.importiert).isEmpty();
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(3);
        });
    }

    @Test
    void scheitertDerImportBleibtManImProfilSchrittOhneStacktrace() throws Exception {
        Umgebung u = start(DIREKT);
        u.importieren = paket -> {
            throw new IllegalStateException("interner Fehler mit Technik");
        };
        bis(u, 2);
        imFx(() -> profilBestaetigen(u, "Mein Studium"));
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(3);
            assertThat(u.geoeffnet).isEmpty();
            assertThat(u.dialoge.geoeffnet).isEmpty();
            assertThat(ImportText.importFehler(new IllegalStateException("interner Fehler mit Technik")))
                    .isEqualTo(ImportText.FEHLER_ALLGEMEIN).doesNotContain("Technik");
            assertThat(ImportText.importFehler(new IllegalArgumentException("Ein Modul gibt es schon.")))
                    .contains(ImportText.FEHLER_ALLGEMEIN).contains("Ein Modul gibt es schon.");
        });
    }

    // ---------- Hilfe mit Animation ----------

    private static final byte[] KLEINES_GIF = {0x47, 0x49, 0x46, 0x38, 0x39, 0x61, 0x01, 0x00, 0x01, 0x00, (byte) 0x80, 0x00, 0x00, 0x00,
            0x00, 0x00, (byte) 0xff, (byte) 0xff, (byte) 0xff, 0x21, (byte) 0xf9, 0x04, 0x01, 0x00, 0x00, 0x00, 0x00, 0x2c, 0x00, 0x00,
            0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00, 0x02, 0x02, 0x44, 0x01, 0x00, 0x3b};

    @Test
    void dieHilfeZeigtDasGifDarueberUndOhneDateiNurDenText() throws Exception {
        imFx(() -> {
            List<Node> mit = StineHilfe.inhalt(ImportText.HILFE_KONTO_SCHRITTE, () -> new ByteArrayInputStream(KLEINES_GIF));
            assertThat(mit).hasSize(ImportText.HILFE_KONTO_SCHRITTE.size() + 1);
            assertThat(mit.get(0)).isInstanceOf(javafx.scene.image.ImageView.class);
            assertThat(((javafx.scene.image.ImageView) mit.get(0)).getImage().getWidth()).isEqualTo(1);
            assertThat(mit.subList(1, mit.size())).allMatch(StineHilfe::istSchritt);

            List<Node> ohne = StineHilfe.inhalt(ImportText.HILFE_HANDBUCH_SCHRITTE, () -> null);
            assertThat(ohne).hasSize(ImportText.HILFE_HANDBUCH_SCHRITTE.size()).allMatch(StineHilfe::istSchritt);
            assertThat(((Labeled) ohne.get(0)).getText()).startsWith("1. ");

            // eine kaputte Datei ist kein Fehler, sondern nur kein Bild
            assertThat(StineHilfe.inhalt(List.of("Ein Schritt."), () -> new ByteArrayInputStream(new byte[] {1, 2, 3}))).hasSize(1);

            HBox link = StineHilfe.link("/gibt/es/nicht.gif", ImportText.HILFE_KONTO_SCHRITTE);
            assertThat(link.getChildren()).hasSize(2);
            assertThat(((Labeled) link.getChildren().get(1)).getText()).isEqualTo(ImportText.HILFE_LINK);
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

    // ---------- Einstieg aus "Meine Profile" ----------

    @Test
    void meineProfileHatZweiKnoepfeImFussMitVollstaendigemText() throws Exception {
        imFx(() -> {
            int[] aufrufe = {0, 0};
            javafx.scene.layout.VBox panel = PanelInhalte.profilUebersicht(2, () -> aufrufe[0]++, () -> aufrufe[1]++);
            Node fuss = PanelFuss.fussVon(panel);
            Scene szene = new Scene(new javafx.scene.layout.StackPane(fuss), 320, 200);
            szene.getStylesheets().add(ImportAblaufTest.class.getResource("/studienplaner.css").toExternalForm());
            szene.getRoot().applyCss();
            ((javafx.scene.Parent) szene.getRoot()).layout();
            List<javafx.scene.control.Button> knoepfe = fuss.lookupAll(".button").stream()
                    .map(n -> (javafx.scene.control.Button) n).toList();
            assertThat(knoepfe).extracting(javafx.scene.control.Button::getText)
                    .containsExactly(de.studienplaner.service.PanelTexte.PROFIL_MANUELL, de.studienplaner.service.PanelTexte.PROFIL_STINE);
            assertThat(knoepfe).extracting(javafx.scene.control.Button::getText).containsExactly("Manuelles Profil anlegen",
                    "Stine-Daten importieren");
            for (javafx.scene.control.Button k : knoepfe) {
                // der angezeigte Text ist ganz da (kein "…") und der Knopf ist breit genug dafür
                String angezeigt = k.lookupAll(".text").stream().map(n -> ((javafx.scene.text.Text) n).getText()).findFirst().orElseThrow();
                assertThat(angezeigt).isEqualTo(k.getText()).doesNotContain("…");
                assertThat(k.getWidth()).isGreaterThanOrEqualTo(k.prefWidth(-1) - 1);
                assertThat(k.getWidth()).isLessThanOrEqualTo(320);
            }
            knoepfe.get(0).fire();
            knoepfe.get(1).fire();
            assertThat(aufrufe).containsExactly(1, 1);
        });
    }

    @Test
    void abbrechenFuehrtZurueckDorthinWoDerAblaufGestartetWurde() throws Exception {
        Umgebung u = start(DIREKT);
        imFx(() -> {
            // "Abbrechen" im ersten Schritt ruft den übergebenen Rücksprung (Meine Profile oder Optionen)
            knopf(u.ablauf, ImportText.ABBRECHEN).fire();
            assertThat(u.zurueck.get()).isTrue();
        });
    }

    // ---------- Schritte klickbar, Zurück und Weiter, Zwischenspeicher ----------

    private static String tooltipText(javafx.scene.control.Button knopf) {
        return knopf.getTooltip() == null ? null : knopf.getTooltip().getText();
    }

    @Test
    void nichtErreichteSchritteSindGrauMitGrundUndTunBeimKlickNichts() throws Exception {
        Umgebung u = start(DIREKT);
        imFx(() -> {
            List<javafx.scene.control.Button> schritte = u.ablauf.schrittKnoepfeFuerTest();
            for (int i = 1; i < 4; i++) {
                assertThat(schritte.get(i).getStyleClass()).contains("import-schritt-gesperrt");
                assertThat(tooltipText(schritte.get(i))).isEqualTo("Zuerst das Modulhandbuch einlesen.");
                schritte.get(i).fire();
                assertThat(u.ablauf.schrittFuerTest()).isZero();
            }
            assertThat(tooltipText(schritte.get(0))).isNull();
        });
    }

    @Test
    void erreichteSchritteLassenSichAnklickenUndDieHaekchenBleibenSichtbar() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 3);
        imFx(() -> {
            List<javafx.scene.control.Button> schritte = u.ablauf.schrittKnoepfeFuerTest();
            assertThat(schritte).extracting(Labeled::getText).containsExactly("✓ Modulhandbuch", "2 Leistungskonto", "✓ Ziel", "4 Vorschau");
            for (int i = 0; i < 3; i++) {
                assertThat(schritte.get(i).getStyleClass()).doesNotContain("import-schritt-gesperrt");
            }
            schritte.get(0).fire();
            assertThat(u.ablauf.schrittFuerTest()).isZero();
            schritte.get(3).fire();
        });
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(3);
            // vom Ziel springt man auch über das freiwillige Konto direkt zur Vorschau und zurück
            u.ablauf.schrittKnoepfeFuerTest().get(1).fire();
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(1);
            u.ablauf.schrittKnoepfeFuerTest().get(2).fire();
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(2);
        });
    }

    @Test
    void imFussStehenAlleKnoepfeZusammenLinksZurueckWeiterAbbrechenImErstenSchrittIstZurueckGesperrtMitGrund() throws Exception {
        Umgebung u = start(DIREKT);
        imFx(() -> {
            ImportFuss.Knoepfe fuss = u.ablauf.fussFuerTest();
            assertThat(fuss.zurueck().knopf().getText()).isEqualTo("Zurück");
            assertThat(fuss.zurueck().knopf().isDisabled()).isTrue();
            assertThat(fuss.zurueck().grund()).isEqualTo(ImportText.ZURUECK_GRUND);
            u.ablauf.applyCss();
            u.ablauf.layout();
            double z = fuss.zurueck().localToScene(fuss.zurueck().getBoundsInLocal()).getMinX();
            double wMin = fuss.weiter().localToScene(fuss.weiter().getBoundsInLocal()).getMinX();
            double wMax = fuss.weiter().localToScene(fuss.weiter().getBoundsInLocal()).getMaxX();
            double a = fuss.abbrechen().localToScene(fuss.abbrechen().getBoundsInLocal()).getMinX();
            double zMax = fuss.zurueck().localToScene(fuss.zurueck().getBoundsInLocal()).getMaxX();
            double aMax = fuss.abbrechen().localToScene(fuss.abbrechen().getBoundsInLocal()).getMaxX();
            // Reihenfolge Zurück, Weiter, Abbrechen; eine Gruppe links (kleine Lücken, alles nah am linken Rand)
            assertThat(z).isLessThan(wMin);
            assertThat(wMax).isLessThan(a + 1);
            assertThat(wMin - zMax).isLessThanOrEqualTo(12);
            assertThat(a - wMax).isLessThanOrEqualTo(12);
            assertThat(z).isLessThan(30);
            assertThat(aMax).isLessThan(400);
        });
        bis(u, 1);
        imFx(() -> {
            assertThat(u.ablauf.fussFuerTest().zurueck().knopf().isDisabled()).isFalse();
            u.ablauf.fussFuerTest().zurueck().knopf().fire();
            assertThat(u.ablauf.schrittFuerTest()).isZero();
            // Zurück ändert nichts: Das Handbuch ist noch gelesen, Weiter ist sofort wieder frei
            assertThat(u.ablauf.handbuchWeiterFuerTest().grund()).isNull();
            assertThat(u.ablauf.sitzungFuerTest().handbuch()).isNotNull();
        });
    }

    @Test
    void dasKontoNachtraeglichAendernBerechnetDieVorschauNeuUndBehaeltAbwahlUndFarbe() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 1);
        imFx(() -> u.ablauf.kontoTextFuerTest().setText(KONTO));
        bisArt(u.ablauf.kontoKarteFuerTest(), de.studienplaner.service.EinleseZustand.Art.FERTIG);
        imFx(() -> u.ablauf.kontoWeiterFuerTest().knopf().fire());
        warten();
        imFx(() -> u.ablauf.fussFuerTest().weiter().knopf().fire());
        warten();
        int[] abgewaehlt = new int[1];
        de.studienplaner.service.ImportVorschau[] erste = new de.studienplaner.service.ImportVorschau[1];
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(3);
            erste[0] = u.ablauf.sitzungFuerTest().vorschau();
            abgewaehlt[0] = erste[0].module().get(0).id();
            u.ablauf.vorschauFuerTest().auswahlFuerTest().modulWaehlen(abgewaehlt[0], false);
            u.ablauf.vorschauFuerTest().auswahlFuerTest().farbeSetzen(0, de.studienplaner.service.BereichsFarbe.ROSA);
            // zurück zum Konto und den Text ändern (hier: ein Leerzeichen am Ende, das Ergebnis ist ein neues Objekt)
            u.ablauf.schrittKnoepfeFuerTest().get(1).fire();
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(1);
            assertThat(u.ablauf.sitzungFuerTest().vorschau()).as("noch gültig, solange nichts geändert ist").isNotNull();
            u.ablauf.kontoTextFuerTest().appendText(" ");
            assertThat(u.ablauf.sitzungFuerTest().vorschau()).as("Konto geändert: Vorschau ungültig").isNull();
            assertThat(u.ablauf.schrittKnoepfeFuerTest().get(3).getStyleClass()).contains("import-schritt-gesperrt");
        });
        bisArt(u.ablauf.kontoKarteFuerTest(), de.studienplaner.service.EinleseZustand.Art.FERTIG);
        imFx(() -> u.ablauf.schrittKnoepfeFuerTest().get(3).fire());
        warten();
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(3);
            assertThat(u.ablauf.sitzungFuerTest().vorschau()).isNotSameAs(erste[0]);
            var auswahl = u.ablauf.vorschauFuerTest().auswahlFuerTest();
            var neu = u.ablauf.sitzungFuerTest().vorschau();
            String kuerzel = erste[0].module().get(0).kuerzel();
            int neueId = neu.module().stream().filter(m -> kuerzel.equals(m.kuerzel())).findFirst().orElseThrow().id();
            assertThat(auswahl.modulGewaehlt(neueId)).as("die Abwahl bleibt").isFalse();
            assertThat(auswahl.farbe(0, de.studienplaner.service.BereichsFarbe.BLAU)).isEqualTo(de.studienplaner.service.BereichsFarbe.ROSA);
            // die Ansicht zeigt den Stand: das Häkchen des Moduls ist aus
            assertThat(u.ablauf.vorschauFuerTest().hatAenderungen()).isTrue();
        });
    }

    @Test
    void ohneErreichbarkeitGeaendertWirdNichtGespeichertSolangeNichtImportiertWurde() throws Exception {
        Umgebung u = start(DIREKT);
        bis(u, 3);
        imFx(() -> {
            // bis hierher wurde nichts importiert und nichts bestätigt
            assertThat(u.importiert).isEmpty();
            assertThat(u.profile).isEmpty();
            assertThat(u.dialoge.bestaetigt).isEmpty();
            assertThat(u.ablauf.sitzungFuerTest().hatEingaben()).isTrue();
        });
    }
}
