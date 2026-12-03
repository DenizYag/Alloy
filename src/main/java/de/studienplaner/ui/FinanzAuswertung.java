package de.studienplaner.ui;

import de.studienplaner.service.FinanzMuster;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Reiter „Auswertung“ (Lifestyle › Finanzen), seit Runde 6 in fünf Blöcken, Antwort zuerst: Kacheln (Bilanz, Schnitt, Prognose), das Diagramm der
 * Bilanz über Monate mit Prognose, rechts die wiederkehrenden Zahlungen (Empfänger | Rhythmus | Betrag Ø) und die größten Ausgaben. Erkannt wird
 * nach Empfänger und Verwendungszweck ({@link FinanzMuster}); die Seite rechnet nichts selbst.
 */
final class FinanzAuswertung extends BorderPane {

    /** Runde 10 (2.1): Bündel-Zeilen hellen beim Hovern auf (Token -buendel-hover). */
    private static final javafx.css.PseudoClass BUENDEL_ZEILE = javafx.css.PseudoClass.getPseudoClass("buendel");

    static final int MONATE = 12;
    static final int PROGNOSE = 6;
    static final int TAGE_EMPFAENGER = 90;
    static final String LETZTE_12 = "Letzte 12 Monate";
    private static final DateTimeFormatter MONAT_KURZ = DateTimeFormatter.ofPattern("MMM yyyy", Locale.GERMAN);
    private static final DateTimeFormatter MONAT_LANG = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN);
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final LebenService dienst;
    private final Long profilId;
    private final TableView<FinanzMuster.Wiederkehrend> wiederkehrend = new TableView<>();
    /** Runde 8: Zeitraum der ganzen Seite: letzte 3/6/12 Monate, ein Jahr oder ein Monat (nur mit Buchungen); alle Werte folgen ihm. */
    private final ComboBox<String> zeitraum = new ComboBox<>();
    /** Zeilen der Tabelle, die Bündel sind, mit ihrem Inhalt (Runde 8: Blase beim Hovern statt Fenster beim Klick). */
    private final Map<FinanzMuster.Wiederkehrend, de.studienplaner.service.FinanzFix.Buendel> buendel = new java.util.HashMap<>();
    private final Map<FinanzMuster.Wiederkehrend, String> buendelHover = new java.util.HashMap<>();
    private String zeitraumText = LETZTE_12;
    private boolean laedt;
    private javafx.scene.chart.LineChart<Number, Number> diagramm;

    FinanzAuswertung(LebenService dienst, Long profilId) {
        this.dienst = dienst;
        this.profilId = profilId;
        setPadding(new Insets(15));
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox kopf = new HBox(12, LebenBausteine.kopf("Auswertung", Formularbausteine.grauerText("Erkannt aus Empfänger und Verwendungszweck. Eine"
                + " Rechnung, keine Beratung.")), luecke, new VBox(4, Formularbausteine.beschriftung("Zeitraum"), zeitraum));
        kopf.setAlignment(Pos.TOP_LEFT);
        setTop(kopf);
        spaltenAnlegen();
        zeitraum.setOnAction(e -> {
            if (!laedt) {
                neuLaden();
            }
        });
        neuLaden();
        // Runde 13b: beim ersten Zeigen im Fenster die zugeordneten Lohneingänge abgleichen (Gehalt still, Lohn mit Dialog nacheinander)
        sceneProperty().addListener((o, alt, neu) -> {
            if (neu != null && neu.getWindow() != null && !lohnGefragt
                    && de.studienplaner.service.AppBereiche.sichtbar(de.studienplaner.service.Navigationsziel.ARBEIT_EINSAETZE)) {
                lohnGefragt = true;
                javafx.application.Platform.runLater(() -> {
                    LohnAbgleichDialog.alleAbgleichen(dienst, profilId);
                    neuLaden();
                });
            }
        });
    }

    private boolean lohnGefragt;

    void neuLaden() {
        List<LebenRechnung.Buchung> alle = dienst.buchungen(profilId);
        if (alle.isEmpty()) {
            Label leer = new Label("Noch keine Buchungen. Importiere Kontoauszüge (Reiter Einnahmen und Ausgaben oder Übersicht), dann zeigt diese"
                    + " Seite deine Bilanz über zwölf Monate, eine Prognose und die wiederkehrenden Zahlungen.");
            leer.setWrapText(true);
            leer.setMaxWidth(560);
            Formularbausteine.sichtbar(zeitraum, false);
            setCenter(leer);
            setRight(null);
            return;
        }
        Formularbausteine.sichtbar(zeitraum, true);
        // Stand der Daten: heute, oder die letzte Buchung, wenn sie älter ist (alte Kontoauszüge zeigen sonst eine leere Bilanz)
        LocalDate stand = FinanzMuster.stand(alle, dienst.heute());
        laedt = true;
        String vorher = zeitraum.getValue();
        List<de.studienplaner.service.Zeitraeume.Zeitraum> wahl = FinanzMuster.auswertungZeitraeume(alle, stand);
        List<String> texte = wahl.stream().map(de.studienplaner.service.Zeitraeume.Zeitraum::text).toList();
        zeitraum.getItems().setAll(texte);
        zeitraum.setValue(texte.contains(vorher) ? vorher : texte.contains(LETZTE_12) ? LETZTE_12 : texte.get(0));
        laedt = false;
        // Runde 8: EIN Zeitraum für alles (Kacheln, Diagramm, Tabelle, größte Ausgaben)
        de.studienplaner.service.Zeitraeume.Zeitraum z = wahl.get(texte.indexOf(zeitraum.getValue()));
        zeitraumText = z.text();
        FinanzMuster.Ausschnitt a = FinanzMuster.ausschnitt(alle, z, stand); // P6: die Rechnung steht im Dienst
        LocalDate ende = a.ende();
        boolean aktuell = a.aktuell();
        FinanzMuster.Bilanz bilanz = FinanzMuster.bilanz(alle, a.bis(), a.monate(), aktuell ? PROGNOSE : 0);
        List<LebenRechnung.Buchung> drin = a.drin();
        List<LebenRechnung.Buchung> bisEnde = a.bisEnde();
        // Runde 7: oben die Bündel aus dem Fenster „Fixkosten“ („Katzenfutter (2)“), dann die erkannten Zahlungen
        buendel.clear();
        buendelHover.clear();
        List<FinanzMuster.Wiederkehrend> fix = new ArrayList<>();
        for (de.studienplaner.service.FinanzFix.Buendel b : de.studienplaner.service.FinanzFix.buendel(drin)) {
            FinanzMuster.Wiederkehrend zeile = b.zeile();
            buendel.put(zeile, b);
            buendelHover.put(zeile, de.studienplaner.service.FinanzFix.hover(b, alle));
            fix.add(zeile);
        }
        fix.addAll(FinanzMuster.wiederkehrend(bisEnde, ende));
        // ohne laufenden Monat: der Schnitt über die vollen Monate des Zeitraums
        setCenter(links(bilanz, stand, a.schnitt(), aktuell));
        setRight(rechts(fix, FinanzMuster.groessteAusgaben(alle, ende, a.tage(), 5, dienst.ausgabenOhne(profilId))));
        BorderPane.setMargin(getRight(), new Insets(0, 0, 0, 16));
    }

    private static String klasse(BigDecimal wert) {
        return wert.signum() > 0 ? "leben-plus" : wert.signum() < 0 ? "leben-minus" : null;
    }

    private VBox links(FinanzMuster.Bilanz bilanz, LocalDate stand, FinanzMuster.Schnitt schnitt, boolean aktuell) {
        if (bilanz.verlauf().isEmpty()) {
            return new VBox(12, Formularbausteine.grauerText("In diesem Zeitraum gibt es bis heute keine Buchungen."));
        }
        FinanzMuster.Bilanzpunkt letzter = bilanz.verlauf().get(bilanz.verlauf().size() - 1);
        // 1. Antwort zuerst: drei Kacheln
        List<VBox> kacheln = new ArrayList<>();
        kacheln.add(LebenBausteine.kachel("Bilanz", LebenRechnung.euro(letzter.summe(), true), MONAT_KURZ.format(bilanz.verlauf().get(0).monat())
                + " bis " + MONAT_KURZ.format(letzter.monat()), null, klasse(letzter.summe())));
        if (schnitt.monate() > 0) {
            kacheln.add(LebenBausteine.kachel("Schnitt je Monat", LebenRechnung.euro(schnitt.saldo(), true), schnitt.monate()
                    + (schnitt.monate() == 1 ? " voller Monat" : " volle Monate"), null, klasse(schnitt.saldo())));
        }
        if (aktuell && !bilanz.prognose().isEmpty()) {
            FinanzMuster.Bilanzpunkt ende = bilanz.prognose().get(bilanz.prognose().size() - 1);
            // Runde 7: wie genau sie bisher war (nachgerechnet), kurz in der Zeile; der Rechenweg im Tooltip
            java.util.Optional<FinanzMuster.Genauigkeit> genau = FinanzMuster.genauigkeit(dienst.buchungen(profilId), YearMonth.from(stand), 6);
            VBox prognose = LebenBausteine.kachel("Prognose", LebenRechnung.euro(ende.summe(), true), "im " + MONAT_KURZ.format(ende.monat())
                    + genau.map(g -> " · meist ± " + LebenRechnung.euro(g.abweichung(), false) + "/Monat").orElse(""), null, klasse(ende.summe()));
            javafx.scene.control.Tooltip.install(prognose, TooltipFabrik.neu("Feste Zahlungen in ihrem Monat + Schnitt der übrigen Buchungen."
                    + genau.map(g -> "\nNachgerechnet (" + g.monate() + " Monate): im Schnitt " + LebenRechnung.euro(g.abweichung(), false)
                    + " daneben.").orElse("\nGenauigkeit ab drei Monaten Daten.")));
            kacheln.add(prognose);
        }
        VBox box = new VBox(12, LebenBausteine.kachelReihe(kacheln));
        // 2. nur wenn nötig: die Daten sind alt
        if (FinanzMuster.veraltet(stand, dienst.heute())) {
            Label alt = new Label("Deine neueste Buchung ist vom " + TAG.format(stand) + ". Alles hier zählt bis dahin; für aktuelle Zahlen importiere"
                    + " neuere Kontoauszüge.");
            alt.setWrapText(true);
            alt.getStyleClass().add("lifestyle-warnung");
            box.getChildren().add(alt);
        }
        // 3. das Diagramm: Monate auf der x-Achse, Striche genau unter den Punkten
        Map<YearMonth, Double> linie = new LinkedHashMap<>();
        bilanz.verlauf().forEach(p -> linie.put(p.monat(), p.summe().doubleValue()));
        Map<YearMonth, Double> vorschau = new LinkedHashMap<>();
        if (!bilanz.prognose().isEmpty()) {
            vorschau.put(letzter.monat(), letzter.summe().doubleValue()); // die Prognose beginnt am letzten echten Punkt
            bilanz.prognose().forEach(p -> vorschau.put(p.monat(), p.summe().doubleValue()));
        }
        Map<String, Map<YearMonth, Double>> linien = new LinkedHashMap<>();
        linien.put("Bilanz", linie);
        if (!vorschau.isEmpty()) {
            linien.put("Prognose", vorschau);
        }
        diagramm = LebenBausteine.monatsLinien("€", linien);
        diagramm.getStyleClass().add("mit-prognose");
        diagramm.setLegendVisible(true);
        Map<YearMonth, FinanzMuster.Bilanzpunkt> echt = new LinkedHashMap<>();
        bilanz.verlauf().forEach(p -> echt.put(p.monat(), p));
        Map<YearMonth, FinanzMuster.Prognosemonat> weg = new LinkedHashMap<>();
        bilanz.rechenweg().forEach(p -> weg.put(p.monat(), p));
        LebenBausteine.monatsTexte(diagramm, 0, m -> echt.containsKey(m) ? punktSatz(m, echt.get(m).summe(), "Bilanz") : null);
        LebenBausteine.monatsTexte(diagramm, 1, m -> weg.containsKey(m) ? punktSatz(m, weg.get(m).summe(), "Prognose") + "\n" + rechenweg(weg.get(m))
                : null); // der erste Punkt der Prognose ist der letzte echte: kein zweiter Text
        JetztMarke.monat(diagramm, YearMonth.from(dienst.heute()));
        VBox.setVgrow(diagramm, Priority.ALWAYS);
        box.getChildren().addAll(Formularbausteine.erklaert(Formularbausteine.beschriftung("Bilanz je Monat"), "Summe aller Monate bis dahin. Steigt die Linie, bleibt Geld übrig. Gestrichelt: Prognose."), diagramm);
        return box;
    }

    /** „November 2026: −847,80 € Bilanz“ */
    static String punktSatz(YearMonth monat, BigDecimal summe, String was) {
        String m = MONAT_LANG.format(monat);
        return Character.toUpperCase(m.charAt(0)) + m.substring(1) + ": " + LebenRechnung.euro(summe, true) + " " + was;
    }

    /** Die Teile eines Prognosemonats in einer Zeile. */
    private static String rechenweg(FinanzMuster.Prognosemonat p) {
        return "fest +" + LebenRechnung.euro(p.festEin(), false) + " und −" + LebenRechnung.euro(p.festAus(), false) + ", sonst "
                + LebenRechnung.euro(p.variabel(), true) + " (Schnitt) = " + LebenRechnung.euro(p.saldo(), true) + " im Monat";
    }

    /** Die Spalten entstehen einmal; neuLaden setzt nur die Zeilen (sonst kämen bei jedem Zeitraumwechsel Spalten dazu). */
    private void spaltenAnlegen() {
        TableColumn<FinanzMuster.Wiederkehrend, String> name = Formularbausteine.spalte("Name", FinanzMuster.Wiederkehrend::name);
        TableColumn<FinanzMuster.Wiederkehrend, String> rhythmus = Formularbausteine.spalte("Rhythmus", w -> w.rhythmus().text());
        TableColumn<FinanzMuster.Wiederkehrend, String> betrag = Formularbausteine.spalte("Betrag (Ø)",
                w -> LebenRechnung.euro(w.einnahme() ? w.betrag() : w.betrag().negate(), true));
        LebenBausteine.betragFarbe(betrag, FinanzMuster.Wiederkehrend::einnahme);
        wiederkehrend.getColumns().add(name);
        wiederkehrend.getColumns().add(rhythmus);
        wiederkehrend.getColumns().add(betrag);
        Formularbausteine.spaltenBreiten(wiederkehrend);
        Formularbausteine.rechts(betrag);
        rhythmus.setPrefWidth(110);
        betrag.setPrefWidth(110);
        // Runde 9: der Name (mit Bündel-Marke) bekommt den freien Platz, damit er nie abgeschnitten wird
        name.setPrefWidth(260);
        wiederkehrend.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        wiederkehrend.setPlaceholder(Formularbausteine.grauerText("Noch nichts erkannt. Monatlich ab drei Zahlungen, seltener ab zwei."));
        // Runde 9: ein Bündel zeigt Zeichen, Name und Marke „Bündel · 2 Posten“; das Hovern über die Zeile zeigt, was drin steckt (kein Fenster)
        name.setCellFactory(s -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                FinanzMuster.Wiederkehrend w = leer || getTableRow() == null ? null : getTableRow().getItem();
                boolean istBuendel = w != null && buendel.containsKey(w);
                setText(leer || istBuendel ? null : text);
                setGraphic(istBuendel ? LebenBausteine.buendelEtikett(buendel.get(w)) : null);
            }
        });
        wiederkehrend.setRowFactory(t -> {
            javafx.scene.control.TableRow<FinanzMuster.Wiederkehrend> r = new javafx.scene.control.TableRow<>();
            r.itemProperty().addListener((o, a, w) -> r.pseudoClassStateChanged(BUENDEL_ZEILE, w != null && buendel.containsKey(w)));
            r.itemProperty().addListener((o, a, w) -> javafx.scene.control.Tooltip.install(r, w == null ? null
                    : TooltipFabrik.neu(buendel.containsKey(w) ? buendelHover.get(w)
                    : "Nächste etwa am " + TAG.format(w.naechste()))));
            return r;
        });
        wiederkehrend.setPrefHeight(240); // feste Höhe: die größten Ausgaben darunter bleiben ganz zu sehen
        wiederkehrend.setMinHeight(150);
    }

    private VBox rechts(List<FinanzMuster.Wiederkehrend> fix, List<FinanzMuster.Empfaenger> groesste) {
        wiederkehrend.setItems(FXCollections.observableArrayList(fix));
        // 4. zusammen im Monat, verständlich in einem Satz
        Label zusammen = Formularbausteine.grauerText(fix.isEmpty() ? "" : "Zusammen im Monat: +" + LebenRechnung.euro(FinanzMuster.jeMonat(fix, true),
                false) + " rein, −" + LebenRechnung.euro(FinanzMuster.jeMonat(fix, false), false) + " raus.");
        zusammen.setWrapText(true);
        // 5. wohin im Zeitraum das meiste Geld ging (Namen wie „Wer“ in der Liste); Runde 8: umbenennen ✎ und entfernen ✕ direkt hier
        VBox liste = new VBox(4);
        Map<String, String> namen = dienst.ausgabenNamen(profilId);
        for (FinanzMuster.Empfaenger e : groesste) {
            liste.getChildren().add(ausgabeZeile(e, namen.get(e.name())));
        }
        if (groesste.isEmpty()) {
            liste.getChildren().add(Formularbausteine.grauerText("Keine einzelnen Ausgaben in diesem Zeitraum."));
        }
        int entfernt = dienst.ausgabenOhne(profilId).size();
        if (entfernt > 0) {
            javafx.scene.control.Hyperlink zurueck = HilfeLink.aktion(entfernt + (entfernt == 1 ? " entfernt" : " entfernte") + " zurückholen", () -> {
                dienst.ausgabenZurueckholen(profilId);
                neuLaden();
            });
            liste.getChildren().add(zurueck);
        }
        javafx.scene.control.Button fixkosten = new javafx.scene.control.Button("Fixkosten");
        fixkosten.setOnAction(e -> fixkostenOeffnen(null));
        javafx.scene.control.Tooltip.install(fixkosten, TooltipFabrik.neu("Fixkosten ansehen und bündeln"));
        HBox kopfZeile = new HBox(8, Formularbausteine.abschnittskopf("Wiederkehrende Zahlungen"), fixkosten);
        HBox.setHgrow(kopfZeile.getChildren().get(0), Priority.ALWAYS);
        kopfZeile.setAlignment(Pos.BOTTOM_LEFT);
        VBox box = new VBox(8, kopfZeile, wiederkehrend, zusammen);
        box.getChildren().addAll(vertraege()); // Runde 15 (12)
        box.getChildren().addAll(Formularbausteine.abschnittskopf("Größte Ausgaben (" + zeitraumText + ")"), liste);
        box.setPrefWidth(400);
        box.setMinWidth(400);
        return box;
    }

    /**
     * Runde 15 (12): die Verträge (monatliche Buchungen mit Laufzeit, im Formular unter Einnahmen und Ausgaben markiert): Name, „kündbar bis
     * TT.MM.“ und ⚠, wenn die Frist in höchstens 30 Tagen endet. Ohne Verträge nichts.
     */
    List<Node> vertraege() {
        List<de.studienplaner.service.VertragsFrist.Stand> staende = de.studienplaner.service.VertragsFrist.staende(dienst.vertraege(profilId),
                dienst.heute());
        if (staende.isEmpty()) {
            return List.of();
        }
        VBox liste = new VBox(4);
        for (de.studienplaner.service.VertragsFrist.Stand s : staende) {
            Label name = new Label(s.vertrag().name());
            Region luecke = new Region();
            HBox.setHgrow(luecke, Priority.ALWAYS);
            Label frist = new Label((s.bald() ? Symbole.WARNUNG + " " : "") + s.text());
            frist.setMinWidth(Region.USE_PREF_SIZE);
            if (s.bald()) {
                frist.getStyleClass().add("vertrag-bald");
            }
            HBox zeile = new HBox(8, name, luecke, frist);
            zeile.setAlignment(Pos.CENTER_LEFT);
            javafx.scene.control.Tooltip.install(zeile, TooltipFabrik.neu((s.bald() ? de.studienplaner.service.VertragText.baldTooltip() + "\n" : "")
                    + de.studienplaner.service.VertragText.zeile(s.laufzeitEnde(), s.vertrag().verlaengerung())));
            liste.getChildren().add(zeile);
        }
        return List.of(Formularbausteine.abschnittskopf(de.studienplaner.service.VertragText.ABSCHNITT), liste);
    }

    /**
     * Eine Zeile der größten Ausgaben: Name, Betrag und ✕ (entfernen, der nächstgrößte rückt nach). Runde 9 (D4): ein Klick auf den Namen
     * benennt um ({@link UmbenennEtikett}: Enter oder Klick woanders speichert, Esc bricht ab, leer = ursprünglicher Name). Beides bleibt gespeichert.
     */
    private HBox ausgabeZeile(FinanzMuster.Empfaenger e, String neuerName) {
        UmbenennEtikett name = new UmbenennEtikett(neuerName == null ? e.name() : neuerName, neuerName == null ? null : e.name(), neu -> {
            try {
                dienst.ausgabeUmbenennen(profilId, e.name(), neu);
            } catch (IllegalArgumentException grund) {
                Statusband.zeigen(MeldungBox.Typ.WARNUNG, grund.getMessage());
            }
            neuLaden();
        });
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        Label summe = new Label(LebenRechnung.euro(e.summe().negate(), true));
        summe.getStyleClass().add("leben-minus");
        summe.setMinWidth(Region.USE_PREF_SIZE);
        javafx.scene.control.Tooltip.install(summe, TooltipFabrik.neu(e.anzahl() + (e.anzahl() == 1 ? " Buchung" : " Buchungen") + " im Zeitraum"));
        javafx.scene.control.Button weg = new javafx.scene.control.Button(Symbole.ENTFERNEN);
        weg.getStyleClass().addAll("symbol-knopf", Formularbausteine.SYMBOL_ROT);
        weg.setTooltip(TooltipFabrik.neu("Aus der Liste nehmen (die Buchungen bleiben)"));
        HBox zeile = new HBox(8, name, luecke, summe, weg);
        zeile.setAlignment(Pos.CENTER_LEFT);
        weg.setOnAction(a -> {
            dienst.ausgabeEntfernen(profilId, e.name());
            neuLaden();
        });
        return zeile;
    }

    /** Öffnet das Fenster „Fixkosten“; mit Namen gleich beim Bearbeiten dieses Bündels. Danach lädt die Seite neu. */
    private void fixkostenOeffnen(String buendelName) {
        fixkostenFenster = FixkostenFenster.zeigen(getScene() == null ? null : getScene().getWindow(), dienst, profilId, buendelName, this::neuLaden);
    }

    private FixkostenFenster fixkostenFenster;

    FixkostenFenster fixkostenFuerTest(String buendelName) {
        fixkostenOeffnen(buendelName);
        return fixkostenFenster;
    }

    TableView<FinanzMuster.Wiederkehrend> wiederkehrendFuerTest() {
        return wiederkehrend;
    }

    ComboBox<String> zeitraumFuerTest() {
        return zeitraum;
    }

    javafx.scene.chart.LineChart<Number, Number> diagrammFuerTest() {
        return diagramm;
    }
}
