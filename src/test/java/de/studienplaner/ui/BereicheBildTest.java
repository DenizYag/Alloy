package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.AppBereich;
import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.LeistenListe;
import de.studienplaner.service.MenueSymbol;
import de.studienplaner.service.NavigationsGruppe;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.WeisheitText;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Render-Tests Block E bei 1280 x 820 mit echtem CSS (Bilder in target/bilder): die Leiste mit den heutigen Bereichen und mit drei
 * Zusatzgruppen (nur im Test registriert) ohne „…“, ohne Scroller und mit Kontrast ab 4,5 : 1; das Menü mit 1, 2 und 3 Bereichen ohne
 * Lücke im Kachelraster.
 */
@org.junit.jupiter.api.Tag("ui")
class BereicheBildTest {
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


    /** Drei künftige Gruppen (Produktivität, Leben, Reserve), nur hier registriert; Seiten aus dem Bestand. */
    private static AppBereich zusatz(String schluessel, String name) {
        return new AppBereich(schluessel, name, MenueSymbol.KALENDER, "Nur im Test.", true, new NavigationsGruppe(name),
                List.of(Navigationsziel.PROGNOSE), List.of(), Set.of(), Set.of(), Set.of());
    }

    @AfterEach
    void zurueck() throws Exception {
        AppBereiche.fuerTest(AppBereiche.STANDARD).close();
    }

    private static Studiengang profil(String name) {
        Studiengang p = new Studiengang(name, 180, 6);
        p.setNutzerName("Erika Beispiel");
        return p;
    }

    /** Rendert die Leiste bei 1280 und prüft: jede Pille ganz (Breite = Textbreite, kein „…“), alles im Fenster, Kontrast. */
    private static Map<String, Double> leistePruefen(String bild, String profilName, int gruppen) {
        Navigationsleiste leiste = new Navigationsleiste(z -> { }, () -> { }, () -> { }, () -> { });
        BorderPane wurzel = new BorderPane();
        wurzel.setTop(leiste);
        Scene szene = TabellenBild.szene(new StackPane(wurzel, leiste.overlay()), 1280, 820);
        leiste.anzeigen(profil(profilName), Navigationsziel.MODULE);
        for (int i = 0; i < 3; i++) {
            szene.getRoot().applyCss();
            szene.getRoot().layout();
        }
        Map<String, Double> breiten = new LinkedHashMap<>();
        List<Button> pillen = new ArrayList<>();
        for (LeistenListe l : LeistenListe.values()) {
            pillen.add(leiste.knopf(l));
        }
        assertThat(pillen).hasSize(gruppen + 1);
        for (Button b : pillen) {
            breiten.put(b.getText(), b.getWidth());
            assertThat(b.getWidth()).as(bild + ": " + b.getText() + " ganz breit").isGreaterThanOrEqualTo(b.prefWidth(-1) - 0.5);
            double rechts = b.localToScene(b.getBoundsInLocal()).getMaxX();
            assertThat(rechts).as(bild + ": " + b.getText() + " im Fenster").isLessThanOrEqualTo(1280);
            assertThat(kontrast((Color) b.getTextFill(), hintergrund(leiste))).as(bild + ": Kontrast " + b.getText()).isGreaterThanOrEqualTo(4.5);
        }
        assertThat(SeitenPruefung.gekuerzt(leiste)).as(bild + ": nichts mit „…“").isEmpty();
        assertThat(leiste.lookupAll(".scroll-bar")).as(bild + ": kein Scroller").isEmpty();
        // die Tipp-Zeile liegt zwischen den Gruppen und dem Profil und überlappt nichts
        Node tipp = leiste.tippFuerTest();
        double tippLinks = tipp.localToScene(tipp.getBoundsInLocal()).getMinX();
        double tippRechts = tipp.localToScene(tipp.getBoundsInLocal()).getMaxX();
        double profilLinks = leiste.knopf(LeistenListe.PROFIL).localToScene(leiste.knopf(LeistenListe.PROFIL).getBoundsInLocal()).getMinX();
        assertThat(tippRechts).isLessThanOrEqualTo(profilLinks + 0.5);
        breiten.put("Tipp", tippRechts - tippLinks);
        TabellenBild.speichern(leiste, bild);
        System.out.println("MESSUNG " + bild + " " + breiten);
        return breiten;
    }

    private static Color hintergrund(Region r) {
        return (Color) r.getBackground().getFills().get(0).getFill();
    }

    private static double kontrast(Color a, Color b) {
        double la = luminanz(a);
        double lb = luminanz(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminanz(Color c) {
        return 0.2126 * kanal(c.getRed()) + 0.7152 * kanal(c.getGreen()) + 0.0722 * kanal(c.getBlue());
    }

    private static double kanal(double v) {
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    @Test
    void dieLeistePasstHeuteUndMitDreiZusatzgruppenOhneKuerzung() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Map<String, Double> heute = leistePruefen("leiste-heute", "Informatik", 3);
            assertThat(heute.keySet()).contains("Studium", "Planung", "Arbeit");
            List<AppBereich> mehr = new ArrayList<>(REGISTER_E);
            mehr.add(zusatz("PRODUKTIVITAET", "Produktivität"));
            mehr.add(zusatz("LEBEN", "Leben"));
            mehr.add(zusatz("RESERVE", "Reserve"));
            try (AutoCloseable z = AppBereiche.fuerTest(mehr)) {
                Map<String, Double> sechs = leistePruefen("leiste-drei-zusatzgruppen", "Wirtschaftsinformatik und Data Science", 6);
                assertThat(sechs.keySet()).contains("Produktivität", "Leben", "Reserve");
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /** Baut das Menü mit den ausgeschalteten Bereichen und gibt die Kacheln je Zeile zurück; jede Zeile ist ohne Lücke gefüllt. */
    private static List<Integer> menue(String bild, Set<String> aus) {
        AppBereiche.ausSetzen(aus);
        Region heute = new Region();
        heute.setMinWidth(380);
        heute.setPrefWidth(380);
        ProfilMenue menue = new ProfilMenue(profil("Informatik"), 63, ziel -> () -> { },
                new WeisheitText.Zitat("Ein erfundener Satz.", "Erfundener Name"), heute);
        TabellenBild.szene(menue, 1280, 760);
        Map<Node, List<Node>> zeilen = new LinkedHashMap<>();
        for (Node k : menue.lookupAll(".karte")) {
            if (k.getStyleClass().contains("kachel") || k.getStyleClass().contains("kachel-gesperrt")) {
                zeilen.computeIfAbsent(k.getParent(), p -> new ArrayList<>()).add(k);
            }
        }
        List<Integer> anzahl = new ArrayList<>();
        for (Map.Entry<Node, List<Node>> zeile : zeilen.entrySet()) {
            HBox reihe = (HBox) zeile.getKey();
            double belegt = zeile.getValue().stream().mapToDouble(n -> n.getLayoutBounds().getWidth()).sum()
                    + reihe.getSpacing() * (zeile.getValue().size() - 1);
            assertThat(belegt).as(bild + ": Zeile ohne Lücke").isCloseTo(reihe.getWidth(), org.assertj.core.data.Offset.offset(2.0));
            double erste = zeile.getValue().get(0).getLayoutBounds().getWidth();
            assertThat(zeile.getValue()).as(bild + ": Kacheln einer Zeile gleich breit")
                    .allMatch(n -> Math.abs(n.getLayoutBounds().getWidth() - erste) <= 1.5);
            anzahl.add(zeile.getValue().size());
        }
        assertThat(SeitenPruefung.gekuerzt(menue)).as(bild + ": nichts mit „…“").isEmpty();
        TabellenBild.speichern(menue, bild);
        return anzahl;
    }

    @Test
    void dasMenueZeigtNurKachelnEingeschalteterBereicheOhneLuecke() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            assertThat(menue("menue-drei-bereiche", Set.of())).containsExactly(3, 3, 3);
            assertThat(menue("menue-zwei-bereiche", Set.of("LERNEN"))).containsExactly(3, 3, 2);
            assertThat(menue("menue-ein-bereich-arbeit", Set.of("STUDIUM"))).containsExactly(2); // Kalender und Arbeit
            assertThat(menue("menue-ein-bereich-studium", Set.of("LERNEN", "ARBEIT"))).containsExactly(3, 2, 2);
            AppBereiche.ausSetzen(Set.of("ARBEIT"));
            Region heute = new Region();
            ProfilMenue menue = new ProfilMenue(profil("Informatik"), 63, ziel -> () -> { }, null, heute);
            TabellenBild.szene(menue, 1280, 760);
            assertThat(menue.lookupAll(".karte").stream().filter(n -> n.lookupAll(".label").stream()
                    .anyMatch(l -> l instanceof Label t && "Arbeit".equals(t.getText())))).as("keine Kachel Arbeit").isEmpty();
        });
    }
}
