package de.studienplaner.ui;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.JobFilter;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LifestyleService;
import de.studienplaner.service.LohnAbgleich;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.StatusDaten;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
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
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** Lohneingang in der Arbeit-Statistik und Budgets in den Finanzen, mit dem Beispielprofil (heute 21.11.2026) und erfundenen Werten. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, LebenService.class, LifestyleService.class, MaterialplanService.class, LernplanService.class,
        KalenderService.class, JobService.class, ModulService.class, StudiengangService.class, EinstellungService.class,
        ModulbereichService.class, de.studienplaner.service.WunschService.class, de.studienplaner.service.KlausurService.class,
        de.studienplaner.service.FehlversuchService.class, de.studienplaner.service.NachholenService.class,
        de.studienplaner.service.EntwurfService.class, de.studienplaner.service.StatistikService.class,
        de.studienplaner.service.SemesterplanService.class, LohnBudgetUiTest.Uhr.class})
@Tag("ui")
class LohnBudgetUiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    private static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);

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
    private LebenService leben;
    @Autowired
    private LifestyleService lifestyle;
    @Autowired
    private JobService jobs;

    private static List<Node> alle(Parent p) {
        List<Node> liste = new ArrayList<>();
        for (Node n : p.getChildrenUnmodifiable()) {
            liste.add(n);
            if (n instanceof Parent kind) {
                liste.addAll(alle(kind));
            }
        }
        return liste;
    }

    private static List<String> texte(Parent p) {
        return alle(p).stream().filter(n -> n instanceof Label).map(n -> ((Label) n).getText()).toList();
    }

    @Test
    void statistikZeigtDenEingangLautKontoUndDerLinkMarkiertAlsErhalten() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        Long gehalt = jobs.jobsListe(p).stream().filter(j -> j.name().equals("Beispielhilfskraft")).findFirst().orElseThrow().id();
        // Runde 15: das Beispielprofil ordnet das Gehalt schon zu (September Erhalten); für den Link wieder ohne Zuordnung und Fertig
        Long oktober = leben.buchungen(p).stream().filter(b -> b.einnahme() && b.datum().equals(LocalDate.of(2026, 10, 1))).findFirst()
                .orElseThrow().id();
        leben.jobZuordnen(p, oktober, null);
        jobs.monatsStatusMitDatenSetzen(gehalt, SEPTEMBER, ArbeitStatus.FERTIG, new StatusDaten(LocalDate.of(2026, 9, 30), null, null));
        List<LohnAbgleich.Eingang> eingaenge = leben.lohnEingaenge(p, SEPTEMBER, JobFilter.ALLE);
        List<LohnAbgleich.Eingang> geklickt = new ArrayList<>();
        imFx(() -> {
            VBox box = TrackerStatistikFelder.monat(jobs.monatsStatistik(p, SEPTEMBER, JobFilter.ALLE), JobFilter.ALLE, null,
                    jobs.kontoGruppen(p, SEPTEMBER, JobFilter.ALLE), eingaenge, geklickt::add);
            assertThat(texte(box)).contains("Eingang laut Konto (Beispielhilfskraft): 01.10. · 1.200,00 €", "Abweichung zum Soll: −185,60 €");
            Label abweichung = (Label) alle(box).stream().filter(n -> n instanceof Label l && l.getText().startsWith("Abweichung")).findFirst()
                    .orElseThrow();
            assertThat(abweichung.getStyleClass()).as("Minus: gedämpftes Rot, dazu das Zeichen").contains("leben-minus");
            Hyperlink link = (Hyperlink) alle(box).stream().filter(n -> n instanceof Hyperlink h && h.getText().equals(de.studienplaner.service.LohnBudgetText.ALS_ERHALTEN))
                    .findFirst().orElseThrow();
            link.fire();
            assertThat(geklickt).singleElement().satisfies(e -> assertThat(e.jobId()).isEqualTo(gehalt));
            // ohne Finanzen (leere Liste) steht nichts davon da: dieselbe Statistik wie bisher
            VBox ohne = TrackerStatistikFelder.monat(jobs.monatsStatistik(p, SEPTEMBER, JobFilter.ALLE), JobFilter.ALLE, null,
                    jobs.kontoGruppen(p, SEPTEMBER, JobFilter.ALLE));
            assertThat(texte(ohne)).noneMatch(t -> t != null && t.startsWith("Eingang laut Konto"));
            javafx.scene.Scene szene = new javafx.scene.Scene(box, 318, 2000);
            szene.getStylesheets().add(LohnBudgetUiTest.class.getResource("/studienplaner.css").toExternalForm());
            box.applyCss();
            box.layout();
            assertThat(box.prefHeight(318)).as("Statistik bleibt ohne Bildlauf (wie UiAufbauTest)").isLessThanOrEqualTo(620);
        });
        // der Link der Ansicht nimmt den Weg des Menüs: danach ist September erhalten, mit dem Buchungsdatum
        jobs.monatsStatusMitDatenSetzen(gehalt, SEPTEMBER, ArbeitStatus.ERHALTEN, new StatusDaten(null, null, eingaenge.get(0).datum()));
        assertThat(jobs.monatsDaten(gehalt, SEPTEMBER).erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 1));
        imFx(() -> {
            VBox box = TrackerStatistikFelder.monat(jobs.monatsStatistik(p, SEPTEMBER, JobFilter.ALLE), JobFilter.ALLE, null,
                    jobs.kontoGruppen(p, SEPTEMBER, JobFilter.ALLE), leben.lohnEingaenge(p, SEPTEMBER, JobFilter.ALLE), e -> { });
            assertThat(alle(box)).as("schon erhalten: kein Link mehr").noneMatch(n -> n instanceof Hyperlink h
                    && h.getText().equals(de.studienplaner.service.LohnBudgetText.ALS_ERHALTEN));
            new TermineAnsicht(jobs, p, () -> { }).eingaengeSetzen((m, f) -> leben.lohnEingaenge(p, m, f));
        });
    }

    /** Runde 13b: Die Text-Füllfarbe der gerenderten Betragszellen (nicht nur die CSS-Klasse): Plus grün, Minus rot. */
    private static void betragFarbenPruefen(javafx.scene.layout.Region seite, javafx.scene.control.TableView<?> tabelle, String spalte) {
        Label plus = new Label("+1");
        plus.getStyleClass().add("leben-plus");
        Label minus = new Label("−1");
        minus.getStyleClass().add("leben-minus");
        javafx.scene.layout.StackPane wurzel = new javafx.scene.layout.StackPane(seite, new VBox(plus, minus));
        javafx.scene.Scene szene = new javafx.scene.Scene(wurzel, 1280, 820);
        szene.getStylesheets().add(LohnBudgetUiTest.class.getResource("/studienplaner.css").toExternalForm());
        wurzel.applyCss();
        wurzel.layout();
        List<javafx.scene.control.TableCell<?, ?>> zellen = tabelle.lookupAll(".table-cell").stream()
                .filter(n -> n instanceof javafx.scene.control.TableCell<?, ?> z && !z.isEmpty() && z.getTableColumn() != null
                        && spalte.equals(Formularbausteine.spaltenTitel(z.getTableColumn())))
                .<javafx.scene.control.TableCell<?, ?>>map(n -> (javafx.scene.control.TableCell<?, ?>) n).toList();
        assertThat(zellen).as("gerenderte Betragszellen").isNotEmpty();
        assertThat(plus.getTextFill()).isNotEqualTo(minus.getTextFill());
        boolean minusGesehen = false;
        for (var z : zellen) {
            boolean istPlus = z.getText().startsWith("+");
            assertThat(z.getTextFill()).as(z.getText()).isEqualTo(istPlus ? plus.getTextFill() : minus.getTextFill());
            minusGesehen |= !istPlus;
        }
        assertThat(minusGesehen).as("mindestens eine Ausgabe sichtbar").isTrue();
    }

    @Test
    void betragsspaltenZeigenPlusGruenUndMinusRot() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        // erfundene wiederkehrende Zahlungen für die Auswertung: ein Abo (Minus) und eine Einnahme (Plus)
        for (int m = 7; m <= 11; m++) {
            leben.buchungSpeichern(p, null, LocalDate.of(2026, m, 3), new java.math.BigDecimal("9.99"), false, "Abos", "Beispielabo", false);
            leben.buchungSpeichern(p, null, LocalDate.of(2026, m, 5), new java.math.BigDecimal("50.00"), true, "Sonstiges", "Beispielzuschuss", false);
        }
        imFx(() -> {
            FinanzAnsicht seite = new FinanzAnsicht(leben, p);
            betragFarbenPruefen(seite, seite.tabelleFuerTest(), "Betrag");
            FinanzAuswertung auswertung = new FinanzAuswertung(leben, p);
            betragFarbenPruefen(auswertung, auswertung.wiederkehrendFuerTest(), "Betrag (Ø)");
        });
    }

    /** Runde 13b: Feld „Job-Profil“ nur bei Einnahme der Kategorie „Job“; der Abgleich-Dialog wählt vor, rechnet mit und übernimmt. */
    @Test
    void jobProfilFeldUndAbgleichDialog() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        Long cafe = jobs.jobsListe(p).stream().filter(j -> j.name().equals("Beispielcafé")).findFirst().orElseThrow().id();
        LocalDate tag = LocalDate.of(2026, 11, 10);
        // Runde 13c: nur Fertig und Abgeschickt sind offene Posten; drei Oktober-Einsätze als Fertig markieren
        jobs.termineImMonat(p, YearMonth.of(2026, 10), JobFilter.job(cafe)).stream().filter(z -> !z.monatsZeile()).limit(3)
                .forEach(z -> jobs.statusMitDatenSetzen(z.eintragId(), z.ursprung(), ArbeitStatus.FERTIG, new StatusDaten(z.datum(), null, null)));
        Long id = leben.buchungSpeichern(p, null, tag, new java.math.BigDecimal("108.00"), true, LohnAbgleich.KATEGORIE, "Café Beispiel Lohn", false);
        leben.jobZuordnen(p, id, cafe);
        de.studienplaner.service.LohnTeilsumme.Vorschlag v = leben.lohnVorschlag(p, id).orElseThrow();
        List<de.studienplaner.service.LohnTeilsumme.Posten> uebernommen = new ArrayList<>();
        imFx(() -> {
            // Runde 15: kein eigenes Feld mehr; „Job ›“ klappt die Job-Profile aus, für Ausgaben nur ein Hinweis
            FinanzAnsicht seite = new FinanzAnsicht(leben, p);
            assertThat(seite.kategorieFuerTest().getItems()).contains("Job ›").doesNotContain(LohnAbgleich.KATEGORIE);
            assertThat(seite.formJobMenueFuerTest().getItems()).singleElement().matches(javafx.scene.control.MenuItem::isDisable);
            seite.einnahmeFuerTest().setSelected(true);
            assertThat(seite.formJobMenueFuerTest().getItems()).extracting(javafx.scene.control.MenuItem::getText)
                    .containsExactlyInAnyOrder("Beispielcafé", "Beispielhilfskraft");

            LohnAbgleichDialog d = new LohnAbgleichDialog(v);
            assertThat(d.zeilenFuerTest()).hasSize(v.offen().size());
            assertThat(d.zeilenFuerTest().stream().filter(z -> z.gewaehlt)).as("Vorschlag 54 € + 54 € vorgewählt").hasSize(2);
            assertThat(d.summeFuerTest().getText()).isEqualTo("Gewählt: 108,00 € von 108,00 €");
            // Runde 13c: neueste oben; vorgewählt sind die zwei ältesten (unten)
            assertThat(d.zeilenFuerTest()).extracting(z -> z.posten.datum()).isSortedAccordingTo(java.util.Comparator.reverseOrder());
            assertThat(d.zeilenFuerTest().get(0).gewaehlt).isFalse();
            assertThat(d.alleFuerTest().isSelected()).isFalse();
            d.alleFuerTest().fire();
            assertThat(d.zeilenFuerTest()).allMatch(z -> z.gewaehlt);
            assertThat(d.summeFuerTest().getText()).isEqualTo(de.studienplaner.service.LohnBudgetText.summe(
                    new java.math.BigDecimal("54.00").multiply(java.math.BigDecimal.valueOf(d.zeilenFuerTest().size())), new java.math.BigDecimal("108.00")));
            d.alleFuerTest().fire();
            assertThat(d.uebernehmenFuerTest().isDisabled()).as("ohne Wahl kein Übernehmen").isTrue();
            int n = d.zeilenFuerTest().size(); // die vorgewählten sind die zwei ältesten, ganz unten
            d.hakenSetzenFuerTest(n - 1, true);
            assertThat(d.summeFuerTest().getText()).isEqualTo("Gewählt: 54,00 € von 108,00 €");
            d.hakenSetzenFuerTest(n - 2, true);
            assertThat(d.alleFuerTest().isSelected()).isFalse();
            assertThat(d.antwortFuerTest(LohnAbgleichDialog.Art.NICHT_JETZT).gewaehlt()).isEmpty();
            LohnAbgleichDialog.Antwort a = d.antwortFuerTest(LohnAbgleichDialog.Art.UEBERNEHMEN);
            uebernommen.addAll(a.gewaehlt());
            LohnAbgleichDialog.anwenden(leben, p, id, a);
        });
        assertThat(uebernommen).containsExactlyInAnyOrderElementsOf(v.gewaehlt());
        for (var posten : uebernommen) {
            assertThat(jobs.statusDatenAm(posten.eintragId(), posten.vorkommen()).erhaltenAm()).isEqualTo(tag);
        }
        assertThat(leben.lohnOffen(p)).isEmpty();
    }

    /** Runde 13c: Master-Detail in Finanzen (ein Klick lädt die nächste Zeile, wenn schon eine im Formular ist), Job-Profil im Formular und an der Zelle. */
    @Test
    void finanzenLaedtZeilenInsFormularUndOrdnetJobProfileZu() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        Long gehalt = jobs.jobsListe(p).stream().filter(j -> j.name().equals("Beispielhilfskraft")).findFirst().orElseThrow().id();
        List<de.studienplaner.service.LebenRechnung.Buchung> eingaenge = leben.buchungen(p).stream()
                .filter(b -> b.einnahme() && LohnAbgleich.KATEGORIE.equals(b.rubrik()) && b.notiz().startsWith("Gehalt")).toList();
        de.studienplaner.service.LebenRechnung.Buchung miete = leben.buchungen(p).stream().filter(b -> "Miete".equals(b.rubrik())).findFirst().orElseThrow();
        assertThat(eingaenge).as("Runde 15: August bis November").hasSize(4);
        // Runde 15: das Beispielprofil ordnet die Gehälter zu; zwei wieder ohne Profil (Altbestand), um die Wahl zu prüfen
        leben.jobZuordnen(p, eingaenge.get(0).id(), null);
        leben.jobZuordnen(p, eingaenge.get(1).id(), null);
        imFx(() -> {
            FinanzAnsicht seite = new FinanzAnsicht(leben, p);
            seite.zeileGeklickt(miete, 1);
            assertThat(seite.bearbeitetFuerTest()).as("ohne Eintrag im Formular lädt ein Klick nichts").isNull();
            seite.zeileGeklickt(miete, 2);
            assertThat(seite.bearbeitetFuerTest()).isEqualTo(miete.id());
            seite.zeileGeklickt(eingaenge.get(0), 1);
            assertThat(seite.bearbeitetFuerTest()).as("Master-Detail: ein Klick lädt die andere Zeile").isEqualTo(eingaenge.get(0).id());
            // Runde 15: Altbestand ohne Profil heißt „Job (ohne Profil)“; die Wahl unter „Job ›“ zeigt den Profilnamen
            assertThat(seite.kategorieFuerTest().getEditor().getText()).isEqualTo("Job (ohne Profil)");
            seite.formJobMenueFuerTest().getItems().stream().filter(i -> i.getText().equals("Beispielhilfskraft")).findFirst().orElseThrow().fire();
            assertThat(seite.kategorieFuerTest().getEditor().getText()).isEqualTo("Beispielhilfskraft");
            assertThat(seite.hatAenderungen()).isTrue();
            assertThat(seite.speichern()).isTrue();
        });
        assertThat(leben.jobVon(p, eingaenge.get(0).id())).as("Job-Profil eines bestehenden Eintrags gespeichert").isEqualTo(gehalt);
        assertThat(leben.buchungen(p).stream().filter(b -> b.id().equals(eingaenge.get(0).id())).findFirst().orElseThrow().rubrik())
                .isEqualTo(LohnAbgleich.KATEGORIE);
        de.studienplaner.service.LebenRechnung.Buchung miete2 = miete;
        imFx(() -> {
            FinanzAnsicht seite = new FinanzAnsicht(leben, p);
            javafx.scene.control.ContextMenu menue = seite.jobMenue(eingaenge.get(1));
            assertThat(menue.getItems()).extracting(javafx.scene.control.MenuItem::getText).containsExactlyInAnyOrder("Beispielcafé", "Beispielhilfskraft");
            menue.getItems().stream().filter(i -> i.getText().equals("Beispielhilfskraft")).findFirst().orElseThrow().fire();
            assertThat(seite.jobMenue(miete2).getItems()).as("Ausgabe: nur ein Hinweis").singleElement().matches(javafx.scene.control.MenuItem::isDisable);
        });
        assertThat(leben.jobVon(p, eingaenge.get(1).id())).as("Wahl an der Zelle ordnet zu").isEqualTo(gehalt);
    }

    /** Runde 15: Filter mit „Job“ als Gruppe und je Profil; die Zelle zeigt den Namen des Profils. */
    @Test
    void finanzFilterJeJobProfil() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        Long gehalt = jobs.jobsListe(p).stream().filter(j -> j.name().equals("Beispielhilfskraft")).findFirst().orElseThrow().id();
        de.studienplaner.service.LebenRechnung.Buchung eingang = leben.buchungen(p).stream()
                .filter(b -> b.einnahme() && LohnAbgleich.KATEGORIE.equals(b.rubrik()) && b.notiz().startsWith("Gehalt")).findFirst().orElseThrow();
        leben.jobZuordnen(p, eingang.id(), gehalt);
        imFx(() -> {
            FinanzAnsicht seite = new FinanzAnsicht(leben, p);
            seite.spanneFuerTest().setValue(de.studienplaner.service.FinanzMuster.Spanne.ALLES);
            seite.neuLaden();
            assertThat(seite.filterFuerTest().getItems()).containsSubsequence("Job", "Job › Beispielcafé", "Job › Beispielhilfskraft");
            int alle = seite.tabelleFuerTest().getItems().size();
            seite.filterFuerTest().setValue("Job › Beispielhilfskraft");
            seite.neuLaden();
            // gelernt für den Absender: alle Gehaltseingänge gehören dazu, sonst nichts
            assertThat(seite.tabelleFuerTest().getItems()).extracting(de.studienplaner.service.LebenRechnung.Buchung::id).contains(eingang.id());
            assertThat(seite.tabelleFuerTest().getItems()).allMatch(b -> b.notiz().startsWith("Gehalt"));
            seite.filterFuerTest().setValue("Job");
            seite.neuLaden();
            assertThat(seite.tabelleFuerTest().getItems().size()).isBetween(2, alle - 1);
        });
    }

    @Test
    void budgetFensterSpeichertUndDieFinanzseiteZeigtDenStandMitWarnzeichen() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        imFx(() -> {
            BudgetFenster f = BudgetFenster.fuerTest(leben, p, () -> { });
            assertThat(f.hatAenderungen()).isFalse();
            assertThat(f.fehlerFuerTest()).isNull();
            f.feldFuerTest("Essen").setText("viel");
            assertThat(f.fehlerFuerTest()).as("Speichern gesperrt, solange ein Betrag unlesbar ist").isNotNull();
            f.feldFuerTest("Essen").setText("0");
            assertThat(f.fehlerFuerTest()).isNotNull();
            f.feldFuerTest("Essen").setText("60");
            f.feldFuerTest("Miete").setText("600,00");
            assertThat(f.fehlerFuerTest()).isNull();
            assertThat(f.hatAenderungen()).isTrue();
            assertThat(f.speichern()).isTrue();
        });
        assertThat(leben.budgets(p)).containsEntry("Essen", new java.math.BigDecimal("60.00"));
        imFx(() -> {
            FinanzAnsicht seite = new FinanzAnsicht(leben, p);
            // Runde 15: die Seite öffnet beim laufenden Monat (November bis zum 21.)
            assertThat(texte(seite.budgetZeileFuerTest())).contains("⚠ Essen: 136,90 € von 60,00 € (76,90 € drüber)", "Miete: 520,00 € von 600,00 €");
            Label essen = (Label) seite.budgetZeileFuerTest().getChildren().stream()
                    .filter(n -> n instanceof Label l && l.getText().contains("Essen")).findFirst().orElseThrow();
            assertThat(essen.getStyleClass()).contains("leben-minus");
            assertThat(BudgetFenster.fuerTest(leben, p, () -> { }).feldFuerTest("Essen").getText()).isEqualTo("60,00");
        });
        // Runde 15: November (laufender Monat): Essen und Mobilität sind drüber, ein Satz in der Übersicht
        assertThat(lifestyle.budgetHinweise(p)).hasSize(1);
    }
}
