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
import de.studienplaner.service.LifestyleKennzahlen;
import de.studienplaner.service.LifestyleService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.ProduktivService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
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
import java.util.concurrent.atomic.AtomicInteger;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** Runde 9 in der Oberfläche, mit dem Beispielprofil und erfundenen Werten (heute 21.11.2026). */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, ProduktivService.class, LernTimerService.class, LebenService.class, LifestyleService.class,
        MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, de.studienplaner.service.WunschService.class, Runde9UiTest.Uhr.class})
@Tag("ui")
class Runde9UiTest {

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
    private LifestyleService lifestyle;

    /** Tippt wie ein Mensch: alles markieren, dann Zeichen für Zeichen (KEY_TYPED), so wie die Tastatur es schickt. */
    static void tippen(TextField feld, String text) {
        feld.requestFocus();
        feld.selectAll();
        for (char c : text.toCharArray()) {
            String z = String.valueOf(c);
            Event.fireEvent(feld, new KeyEvent(KeyEvent.KEY_TYPED, z, z, KeyCode.UNDEFINED, false, false, false, false));
        }
    }

    /** B1: Das Zahnrad-Fenster speicherte die getesteten Werte nicht („Trag in jedes Feld eine Zahl ein.“). */
    @Test
    void grenzenFensterSpeichertGetippteWerte() throws Exception {
        Long p = beispiel.anlegen().profilId();
        AtomicInteger neuGeladen = new AtomicInteger();
        imFx(() -> {
            GrenzenFenster g = GrenzenFenster.fuerTest(lifestyle, p, neuGeladen::incrementAndGet);
            g.schlafAb.getScene().getRoot().applyCss();
            g.standardFuerTest().fire();
            tippen(g.schlafAb, "8");
            tippen(g.schlafBis, "9");
            tippen(g.schritte, "7000");
            g.gewicht.setValue(LifestyleKennzahlen.Richtung.ABNEHMEN);
            tippen(g.training, "3");
            tippen(g.sparquote, "10");
            assertThat(g.schlafAb.getText()).isEqualTo("8");
            assertThat(g.speichern()).as("die getippten Werte werden gespeichert").isTrue();
        });
        assertThat(neuGeladen.get()).as("die Übersicht lädt neu").isEqualTo(1);
        LifestyleKennzahlen.Grenzen g = lifestyle.grenzen(p);
        assertThat(g.schlafAb()).isEqualTo(8);
        assertThat(g.schritteZiel()).isEqualTo(7000);
        assertThat(g.gewicht()).isEqualTo(LifestyleKennzahlen.Richtung.ABNEHMEN);
        assertThat(g.trainingstage()).isEqualTo(3);
        assertThat(g.sparquote()).isEqualTo(10);
    }

    /** B1: Was ein Mensch in ein Zahlfeld tippt oder einfügt, wird gelesen (geschütztes Leerzeichen, Tausenderpunkt, „8,0“, „10 %“). */
    @Test
    void grenzenFensterLiestMenschlicheZahlen() throws Exception {
        Long p = beispiel.anlegen().profilId();
        imFx(() -> {
            GrenzenFenster g = GrenzenFenster.fuerTest(lifestyle, p, () -> { });
            g.schlafAb.setText("7,5 h");
            g.schlafBis.setText("9,0");
            g.schritte.setText("7 000");
            g.training.setText(" 3 ");
            g.sparquote.setText("10 %");
            assertThat(g.gelesen()).isPresent();
            g.schritte.setText("8.000");
            assertThat(g.gelesen().orElseThrow().schritteZiel()).isEqualTo(8000);
            g.schritte.setText("8 000");
            assertThat(g.speichern()).isTrue();
        });
        assertThat(lifestyle.grenzen(p).schritteZiel()).isEqualTo(8000);
        assertThat(lifestyle.grenzen(p).schlafAb()).isEqualTo(7.5);
    }

    @Autowired
    private LebenService leben;

    /** B3: Kein Hinweistext (Übersicht, Karten, Vermögen) endet mit „..“; ein Lauf am 03.11. stand am Satzende. */
    @Test
    void hinweistexteOhneDoppeltenPunkt() {
        Long p = beispiel.anlegen().profilId();
        leben.laufSpeichern(p, null, java.time.LocalDate.of(2026, 11, 3), 5.0, 1800);
        LifestyleKennzahlen.Eingabe e = lifestyle.uebersicht(p);
        java.util.List<String> texte = new java.util.ArrayList<>(LifestyleKennzahlen.hinweise(e));
        LifestyleKennzahlen.karten(e).forEach(k -> texte.add(k.erklaerung()));
        leben.vermoegenTipps(p, null, leben.plaene(p, LebenService.SPARPLAN)).forEach(t -> texte.add(t.text()));
        assertThat(texte).anyMatch(t -> t.contains("Letzter Lauf"));
        assertThat(texte).allSatisfy(t -> assertThat(t.replace("…", "")).as(t).doesNotContain(".."));
    }

    private static java.util.List<String> texte(javafx.scene.Node wurzel) {
        return wurzel.lookupAll(".label").stream().filter(n -> n instanceof javafx.scene.control.Labeled && n.isVisible())
                .map(n -> ((javafx.scene.control.Labeled) n).getText()).filter(java.util.Objects::nonNull).toList();
    }

    /** D2: Tabelle mindestens 6 Zeilen, Klick markiert ohne Strg, „Zusammenführen“ ab zwei, Ablageflächen, Umbenennen per Klick, ✕ am Posten. */
    @Test
    void fixkostenFensterMarkierenZusammenfuehrenAblegen() throws Exception {
        Long p = beispiel.anlegen().profilId();
        for (String n : java.util.List.of("Alpha", "Beta", "Gamma", "Delta", "Epsilon", "Zeta", "Eta", "Theta")) {
            leben.buchungSpeichern(p, null, java.time.LocalDate.of(2026, 11, 10), new java.math.BigDecimal("10"), false, "Fixkosten", "Beispiel" + n + " GmbH", false);
        }
        FixkostenFenster.rueckfrage = name -> true;
        imFx(() -> {
            FinanzAuswertung a = new FinanzAuswertung(leben, p);
            new javafx.scene.Scene(a, 1280, 820);
            FixkostenFenster f = a.fixkostenFuerTest(null);
            javafx.scene.Parent wurzel = f.szeneFuerTest().getRoot();
            wurzel.applyCss();
            wurzel.layout();
            assertThat(f.tabelleFuerTest().getHeight()).as("mindestens 6 Zeilen + Kopf").isGreaterThanOrEqualTo(7 * 32 - 6);
            assertThat(texte(f.buendelFuerTest())).as("ohne Bündel ist der Bereich die Ablagefläche")
                    .contains("Noch keine Bündel. Zieh Zeilen aus der Tabelle hierher.");
            int vorher = f.tabelleFuerTest().getItems().size();
            assertThat(f.zusammenFuerTest().grund()).isNotNull();
            f.umschalten(0);
            assertThat(f.zusammenFuerTest().grund()).as("eine Zeile reicht nicht").isEqualTo("Markiere noch eine Zeile (Klick).");
            f.umschalten(2);
            assertThat(f.tabelleFuerTest().getSelectionModel().getSelectedIndices()).as("ohne Strg: beide markiert").containsExactly(0, 2);
            f.umschalten(2);
            assertThat(f.tabelleFuerTest().getSelectionModel().getSelectedIndices()).as("zweiter Klick nimmt die Markierung weg").containsExactly(0);
            f.umschalten(1);
            assertThat(f.zusammenFuerTest().grund()).isNull();
            f.zusammenFuerTest().knopf().fire();
            assertThat(f.tabelleFuerTest().getItems()).hasSize(vorher - 2);
            wurzel.applyCss();
            wurzel.layout();
            assertThat(f.tabelleFuerTest().getHeight()).as("ohne Formular darunter bleibt die Tabelle groß").isGreaterThanOrEqualTo(7 * 32 - 6);
            assertThat(texte(f.buendelFuerTest())).contains("Bündel (1)", "Bündel · 2 Posten", "Neues Bündel");
            // auf ein Bündel ziehen = hinein; auf „Neues Bündel“ = neues Bündel (2)
            de.studienplaner.service.FinanzFix.Buendel eins = de.studienplaner.service.FinanzFix.buendel(leben.buchungen(p)).getFirst();
            f.inBuendel(java.util.List.of(f.tabelleFuerTest().getItems().get(0)), eins);
            assertThat(texte(f.buendelFuerTest())).contains("Bündel · 3 Posten");
            assertThat(f.neuesBuendel(java.util.List.of(f.tabelleFuerTest().getItems().get(0)))).isEqualTo("Bündel (2)");
            // umbenennen per Klick, Enter
            UmbenennEtikett name = f.nameFuerTest("Bündel (1)");
            name.beginnen();
            name.feldFuerTest().setText("Abos");
            name.feldFuerTest().fireEvent(new javafx.event.ActionEvent());
            assertThat(texte(f.buendelFuerTest())).contains("Abos");
            // ✕ am Posten nimmt ihn heraus
            f.aufklappenFuerTest("Abos");
            javafx.scene.control.Button raus = (javafx.scene.control.Button) f.buendelFuerTest().lookupAll(".buendel-posten .symbol-knopf").iterator().next();
            raus.fire();
            assertThat(texte(f.buendelFuerTest())).contains("Bündel · 2 Posten");
            f.schliessenFuerTest();
        });
    }

    /** D4: Größte Ausgaben: Klick auf den Namen = Eingabefeld, Klick woanders speichert, Esc bricht ab, leer = ursprünglicher Name. */
    @Test
    void groessteAusgabenUmbenennenPerKlick() throws Exception {
        Long p = beispiel.anlegen().profilId();
        leben.buchungSpeichern(p, null, java.time.LocalDate.of(2026, 11, 19), new java.math.BigDecimal("950"), false, "Freizeit", "Beispielreise GmbH", false);
        imFx(() -> {
            FinanzAuswertung a = new FinanzAuswertung(leben, p);
            javafx.scene.Scene szene = new javafx.scene.Scene(a, 1280, 820);
            a.applyCss();
            a.layout();
            UmbenennEtikett e = a.lookupAll(".umbenennbar").stream().map(javafx.scene.Node::getParent).filter(x -> x instanceof UmbenennEtikett)
                    .map(x -> (UmbenennEtikett) x).filter(x -> x.text().contains("Beispielreise")).findFirst().orElseThrow();
            assertThat(a.lookupAll(".symbol-knopf").stream().filter(n -> n instanceof javafx.scene.control.Button b && "✎".equals(b.getText())))
                    .as("kein ✎ mehr").isEmpty();
            e.beginnen();
            e.feldFuerTest().setText("Urlaub");
            javafx.event.Event.fireEvent(a, new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_PRESSED, 1, 1, 1, 1,
                    javafx.scene.input.MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, false, false, false, null));
            a.applyCss();
            a.layout();
            assertThat(texte(a)).as("Klick woanders speichert").contains("Urlaub");
            UmbenennEtikett u = a.lookupAll(".umbenennbar").stream().map(javafx.scene.Node::getParent).filter(x -> x instanceof UmbenennEtikett)
                    .map(x -> (UmbenennEtikett) x).filter(x -> x.text().equals("Urlaub")).findFirst().orElseThrow();
            u.beginnen();
            u.feldFuerTest().setText("Etwas anderes");
            u.fertig(false); // Esc
            assertThat(u.text()).isEqualTo("Urlaub");
            u.beginnen();
            u.feldFuerTest().setText("");
            u.fertig(true);
            a.applyCss();
            a.layout();
            assertThat(texte(a)).as("leer = ursprünglicher Name").anyMatch(t -> t.contains("Beispielreise")).doesNotContain("Urlaub");
        });
    }

    /** Teil 3: Umbuchungen stehen grau mit ⇄ in der Liste; das Konten-Fenster speichert nur den IBAN-Teil. */
    @Test
    void umbuchungenInDerListeUndKontenFenster() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        imFx(() -> {
            FinanzAnsicht f = new FinanzAnsicht(leben, p);
            new javafx.scene.Scene(f, 1280, 820);
            f.applyCss();
            f.layout();
            javafx.scene.control.TableColumn<de.studienplaner.service.LebenRechnung.Buchung, ?> wer = f.tabelleFuerTest().getColumns().stream()
                    .filter(c -> "Wer".equals(Formularbausteine.spaltenTitel(c))).findFirst().orElseThrow();
            assertThat(f.tabelleFuerTest().getItems()).anySatisfy(b -> {
                assertThat(b.rubrik()).isEqualTo(de.studienplaner.service.FinanzKategorien.UMBUCHUNG);
                assertThat(String.valueOf(wer.getCellData(b))).startsWith(Symbole.UMBUCHUNG + " ");
            });
            assertThat(f.lookupAll(".table-row-cell").stream().anyMatch(r -> r.getPseudoClassStates().stream()
                    .anyMatch(c -> c.getPseudoClassName().equals("zaehlt-nicht")))).as("grau").isTrue();
            KontenFenster k = KontenFenster.fuerTest(leben, p, () -> { });
            assertThat(k.feldFuerTest(de.studienplaner.service.BeispielProfil.GIROKONTO).getText()).isEqualTo("DE00…0001");
            k.feldFuerTest(de.studienplaner.service.BeispielProfil.GIROKONTO).setText("12");
            assertThat(k.speichern()).isFalse();
            k.feldFuerTest(de.studienplaner.service.BeispielProfil.GIROKONTO).setText("DE00 1234 5678 9000 0003");
            k.neuName.setText("Tagesgeld Max Muster");
            k.neuIban.setText("DE00…0009");
            assertThat(k.speichern()).isTrue();
        });
        assertThat(leben.kontoIbanTeile(p)).containsEntry(de.studienplaner.service.BeispielProfil.GIROKONTO, "DE000003")
                .containsEntry("Tagesgeld Max Muster", "DE000009");
    }

    /** G1/G2: Ergebnis zuerst, Buchungen je Empfänger gruppiert, Leermeldung mit „Alle zeigen“, Liste kurz (Anlage im Tooltip), kein rotes „!“. */
    @Test
    void steuernEntschlackt() throws Exception {
        Long p = beispiel.anlegen().profilId();
        for (int i = 1; i <= 4; i++) {
            leben.buchungSpeichern(p, null, java.time.LocalDate.of(2026, i, 10), new java.math.BigDecimal("28"), false, "Bildung",
                    "Beispiel Buchhandlung Lehrbuch", false);
        }
        leben.buchungSpeichern(p, null, java.time.LocalDate.of(2026, 5, 10), new java.math.BigDecimal("40"), false, "Freizeit", "Kino Beispiel", false);
        imFx(() -> {
            FinanzSteuern s = new FinanzSteuern(leben, p);
            javafx.scene.Scene szene = new javafx.scene.Scene(s, 1280, 820);
            szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
            s.applyCss();
            s.layout();
            assertThat(texte(s.gruppenFuerTest())).anyMatch(t -> t.contains("4 Buchungen") && t.contains("112,00 €"));
            java.util.List<String> klein = texte(s).stream().map(t -> t.toLowerCase(java.util.Locale.GERMAN)).toList();
            assertThat(klein).contains("erstattung etwa", "mehr als pauschal").doesNotContain("über die pauschbeträge", "!");
            assertThat(s.lookupAll(".blick-symbol-achtung")).isEmpty();
            assertThat(s.ergebnisFuerTest().liste()).allSatisfy(u -> {
                assertThat(u.kurz().length()).isLessThan(u.wo().length() + 1);
                assertThat(u.wert()).doesNotContain(" 0 Tage");
            });
            assertThat(s.postenFuerTest().getPrefHeight()).as("alle Zeilen sichtbar")
                    .isGreaterThanOrEqualTo((s.postenFuerTest().getItems().size() + 1) * 32.0);
            // nichts zugeordnet: andere Meldung als „keine Ausgaben“, mit Knopf
            leben.steuerZuordnen(p, leben.steuerBuchungen(p, 2026, null).stream().filter(z -> z.posten() != de.studienplaner.service.SteuerRechnung.Posten.KEINE)
                    .findFirst().orElseThrow().buchung().id(), de.studienplaner.service.SteuerRechnung.Posten.KEINE);
            s.neuLaden();
            assertThat(texte(s.gruppenFuerTest())).anyMatch(t -> t.startsWith("Nichts zugeordnet"));
        });
    }

    @Autowired
    private StudiengangService studiengaenge;

    /** 6b: Stammdaten nach Bereichen; jeder Abschnitt passt ohne Scrollen; Name und Uni-Angaben gehen in den Studiengang. */
    @Test
    void stammdatenNachBereichenOhneScrollen() throws Exception {
        Long p = beispiel.anlegen().profilId();
        imFx(() -> {
            StammdatenAnsicht s = new StammdatenAnsicht(leben, studiengaenge, p);
            javafx.scene.Scene szene = new javafx.scene.Scene(new javafx.scene.layout.StackPane(s), 1280, 820);
            szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
            assertThat(s.abschnitteFuerTest()).containsExactly(de.studienplaner.service.StammdatenFelder.Abschnitt.values());
            for (de.studienplaner.service.StammdatenFelder.Abschnitt a : s.abschnitteFuerTest()) {
                s.zeigen(a);
                s.applyCss();
                s.layout();
                // Platz unter Leiste, Titel und Reitern der Einstellungen: etwa 600 px
                assertThat(s.seiteFuerTest().prefHeight(-1)).as(a.titel() + " ohne Scrollen").isLessThan(600);
                TabellenBild.speichern(s, "runde9-stammdaten-" + a.name().toLowerCase(java.util.Locale.ROOT));
            }
            s.hochschule.setText("Beispielhochschule Nord");
            s.bezeichnung.setText("Beispielstudium Mathematik");
            assertThat(s.speichern()).isTrue();
        });
        de.studienplaner.model.Studiengang g = studiengaenge.alleProfile().stream().filter(x -> x.getId().equals(p)).findFirst().orElseThrow();
        assertThat(g.getHochschule()).isEqualTo("Beispielhochschule Nord");
        assertThat(g.getName()).isEqualTo("Beispielstudium Mathematik");
    }

    @Autowired
    private EinstellungService einstellungen;
    @Autowired
    private EntwurfService entwuerfe;

    /** 6a: Onboarding: Karten aus dem Register (mit den Teilen von Lifestyle), Schritt 2 nur passende Felder, Profil ohne Studium entsteht. */
    @Test
    void onboardingLegtProfilOhneStudiumAn() throws Exception {
        java.util.concurrent.atomic.AtomicReference<de.studienplaner.model.Studiengang> neu = new java.util.concurrent.atomic.AtomicReference<>();
        imFx(() -> {
            OnboardingFenster f = OnboardingFenster.fuerTest(studiengaenge, leben, einstellungen, entwuerfe, neu::set);
            BereichKarten k = f.kartenFuerTest();
            // Runde 10 (Anforderung geändert): Planung und Lifestyle je ein Schalter, ohne Teile
            assertThat(k.gewaehlt()).containsExactlyInAnyOrder("STUDIUM", "PLANUNG", "ARBEIT", "LEBEN", "KARRIERE", "ZIELE"); // Runde 15: neue Bereiche Karriere und Ziele
            k.umschalten("ARBEIT");
            assertThat(f.hatAenderungen()).isTrue();
            assertThat(f.weiterFuerTest().fehler()).isNull();
            f.weiterFuerTest().knopf().fire();
            assertThat(f.schrittFuerTest()).isEqualTo(1);
            assertThat(texte(f.inhaltFuerTest())).contains("Studiengang", "Größe (cm)").doesNotContain("Job");
            assertThat(f.weiterFuerTest().fehler()).isEqualTo("Gib deinen Namen ein.");
            f.name.setText("Max Muster");
            f.studiengang.setText("Beispielstudium");
            // Runde 10 (Anforderung geändert, 26.11.): mit Bereich Studium sind Gesamt-Punkte und Regelstudienzeit Pflicht
            f.gesamtLp.setText("180");
            f.regelstudienzeit.setText("6");
            f.groesse.setText("180");
            f.weiterFuerTest().knopf().fire();
            assertThat(f.schrittFuerTest()).isEqualTo(2);
            assertThat(f.entwurfAlsText()).as("nie der Name der Person").doesNotContain("Max Muster");
            f.weiterFuerTest().knopf().fire();
        });
        de.studienplaner.model.Studiengang p = neu.get();
        assertThat(p).isNotNull();
        assertThat(p.isStudiumAngelegt()).isTrue(); // Runde 10 (Anforderung geändert): das Onboarding legt das Studium gleich an
        assertThat(p.getNutzerName()).isEqualTo("Max Muster");
        assertThat(p.getName()).isEqualTo("Beispielstudium");
        assertThat(einstellungen.bereicheAus(p.getId())).contains("ARBEIT").doesNotContain("STUDIUM", "LEBEN");
        assertThat(leben.koerper(p.getId()).groesseCm()).isEqualTo(180);
    }

    /** 6c: Profil bearbeiten: Name, Bild (verkleinert), Farbe speichern; Bereiche sofort; Rückfrage bei Änderungen. */
    @Test
    void profilBearbeitenMitBildUndBereichen() throws Exception {
        Long p = beispiel.anlegen().profilId();
        de.studienplaner.model.Studiengang g = studiengaenge.alleProfile().stream().filter(x -> x.getId().equals(p)).findFirst().orElseThrow();
        java.util.concurrent.atomic.AtomicReference<de.studienplaner.model.Studiengang> neu = new java.util.concurrent.atomic.AtomicReference<>();
        imFx(() -> {
            ProfilSeite s = new ProfilSeite(studiengaenge, einstellungen, g, neu::set, () -> { }, x -> false, () -> { }, m -> { });
            new javafx.scene.Scene(new javafx.scene.layout.StackPane(s), 1280, 820);
            s.name.setText("");
            assertThat(s.speichern()).as("ohne Namen nicht").isFalse();
            s.name.setText("Max Muster");
            s.bildSetzen(de.studienplaner.service.ProfilBild.beispiel());
            assertThat(s.hatAenderungen()).isTrue();
            assertThat(s.speichern()).isTrue();
            assertThat(s.hatAenderungen()).isFalse();
        });
        assertThat(neu.get().getNutzerName()).isEqualTo("Max Muster");
        assertThat(neu.get().getProfilbild()).isNotEmpty();
    }

    @Autowired
    private de.studienplaner.service.WunschService wuensche;

    /** 6W: Wishlist: Artikel anlegen, Satz zur Sparrate, Preisverlauf mit Prognose, ohne Option kein Abruf. */
    @Test
    void wishlistMitSparrateUndPreisverlauf() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        einstellungen.setzen(null, de.studienplaner.service.Option.PREISE_ABRUFEN, 0); // nie Netz im Test
        assertThat(wuensche.liste(p)).extracting(de.studienplaner.service.WunschService.Zeile::name).contains("Beispiel-Kopfhörer");
        imFx(() -> {
            WishlistAnsicht w = new WishlistAnsicht(wuensche, p);
            javafx.scene.Scene szene = new javafx.scene.Scene(w, 1280, 820);
            szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
            w.applyCss();
            w.layout();
            // Runde 10 (Anforderung geändert): ohne Wunschpreis nennt die Prognose auch eine bekannte Rabattzeit
            assertThat(texte(w.rechtsFuerTest())).anyMatch(t -> t.startsWith("Lohnt sich etwa ab") || t.startsWith("Jetzt ein guter Preis")
                    || t.startsWith("Der Preis fällt") || t.startsWith("Guter Zeitpunkt etwa"));
            assertThat(w.rechtsFuerTest().lookupAll(".chart")).isNotEmpty();
            assertThat(texte(w.rechtsFuerTest())).noneMatch(t -> t.equals("Preis jetzt abrufen"));
            // Runde 10 (Anforderung geändert): man fügt nur einen Link ein; Name und Preis liest die App (hier ohne Netz: Abruf aus)
            w.link.setText("https://example.com/beispiel-lampe");
            assertThat(w.hinzufuegen()).isTrue();
            assertThat(texte(w.listeFuerTest())).anyMatch(t -> t.contains("example.com"));
            assertThat(texte(w.rechtsFuerTest())).anyMatch(t -> t.contains("Noch kein Preis") || t.contains("Wird bald gelesen"));
            TabellenBild.speichern(w, "runde10-wishlist");
        });
        einstellungen.setzen(null, de.studienplaner.service.Option.PREISE_ABRUFEN, 1);
    }

    /** Wishlist: geht ein Link nicht automatisch (z. B. Roboter-Prüfung), trägt man den Preis von Hand ein, auch kopiert („47,99 €“). */
    @Test
    void wishlistPreisVonHand() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        einstellungen.setzen(null, de.studienplaner.service.Option.PREISE_ABRUFEN, 0); // nie Netz im Test
        imFx(() -> {
            WishlistAnsicht w = new WishlistAnsicht(wuensche, p);
            Long id = wuensche.liste(p).get(0).id();
            w.handPreisFeld.setText("47,99 €");
            w.handPreisFeld.fireEvent(new javafx.event.ActionEvent());
            assertThat(wuensche.liste(p).stream().filter(z -> z.id().equals(id)).findFirst().orElseThrow().preis())
                    .isEqualByComparingTo("47.99");
        });
        einstellungen.setzen(null, de.studienplaner.service.Option.PREISE_ABRUFEN, 1);
    }
}
