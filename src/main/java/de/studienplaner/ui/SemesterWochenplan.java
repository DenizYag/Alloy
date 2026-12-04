package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.SemesterplanBewertung;
import de.studienplaner.service.SemesterplanText;
import de.studienplaner.service.TagesLayout;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Schritt 3 des Semester-Planers: eine typische Woche (Mo bis Fr) im Stil des Lern-Planer-Wochenplans (dieselben Bausteine des Kalenders:
 * Stundenspalte, Tagesspalte, Blöcke). Übungsgruppen stehen in der Farbe der Übung, Vorlesungen in der der Vorlesung, Arbeit grau. Ein Block
 * ohne Anwesend-Haken trägt „(nicht anwesend)“ im Tooltip. Die Ansicht rechnet nichts; die Termine kommen aus dem Verteiler.
 */
final class SemesterWochenplan extends VBox {

    private static final int TAGE = 5;
    private static final double RASTER_HOEHE = 24 * 20.0;

    /**
     * @param teile  Termine des Plans
     * @param job    Arbeitseinsätze (grau)
     * @param namen  Anzeigenamen der Module
     * @param gruppen Gruppenname je Modul (für den Titel der Übung)
     */
    SemesterWochenplan(List<SemesterplanBewertung.Teil> teile, List<de.studienplaner.service.Lehrzeit> job, Map<Long, String> namen,
                       Map<Long, String> gruppen) {
        super(4);
        LocalDate montag = LocalDate.of(2000, 1, 3); // nur für die Lage im Raster (ein Montag); die Woche ist eine typische Woche
        GridPane koepfe = gitter();
        for (int i = 0; i < TAGE; i++) {
            Label name = new Label(SemesterplanText.tag(DayOfWeek.of(i + 1)));
            name.getStyleClass().add("wochenplan-kopf");
            name.setMaxWidth(Double.MAX_VALUE);
            name.setAlignment(Pos.CENTER);
            koepfe.add(name, i, 0);
        }
        Region ecke = new Region();
        breite(ecke);
        HBox kopfZeile = new HBox(ecke, koepfe);

        KalenderZeitansicht.StundenSpalte stunden = new KalenderZeitansicht.StundenSpalte();
        breite(stunden);
        GridPane tage = gitter();
        tage.getRowConstraints().add(new RowConstraints(0, RASTER_HOEHE, Double.MAX_VALUE, Priority.ALWAYS, null, true));
        for (int i = 0; i < TAGE; i++) {
            DayOfWeek tag = DayOfWeek.of(i + 1);
            LocalDate datum = montag.plusDays(i);
            List<KalenderTermin> termine = new ArrayList<>();
            Map<Long, String> kurz = new java.util.HashMap<>();
            long nummer = -1;
            for (SemesterplanBewertung.Teil t : teile) {
                if (t.zeit().wochentag() != tag) {
                    continue;
                }
                String modul = namen.getOrDefault(t.modulId(), "");
                boolean uebung = t.gruppe() != null;
                KalenderArt art = uebung ? KalenderArt.UEBUNG : KalenderArt.VORLESUNG;
                String titel = uebung ? modul + " " + gruppen.getOrDefault(t.modulId(), "") : modul + " " + SemesterplanText.VORLESUNG;
                kurz.put(nummer, SemesterplanText.blockKurz(modul, t.gruppe()));
                termine.add(new KalenderTermin(nummer--, titel, art, art.getAnzeigename(), art.getTyp(), modul, null,
                        LocalDateTime.of(datum, t.zeit().von()), LocalDateTime.of(datum, t.zeit().bis()), false, nummer, ""));
            }
            java.util.Set<String> gezeigt = new java.util.HashSet<>();
            for (de.studienplaner.service.Lehrzeit j : job) {
                // jede Woche derselbe Einsatz: in der typischen Woche nur einmal
                if (j.wochentag() == tag && gezeigt.add(j.von() + "-" + j.bis())) {
                    termine.add(new KalenderTermin(nummer--, KalenderArt.ARBEIT.getAnzeigename(), KalenderArt.ARBEIT, KalenderArt.ARBEIT.getAnzeigename(),
                            KalenderArt.ARBEIT.getTyp(), null, null, LocalDateTime.of(datum, j.von()), LocalDateTime.of(datum, j.bis()), false, nummer, ""));
                }
            }
            KalenderZeitansicht.TagesSpalte spalte = new KalenderZeitansicht.TagesSpalte();
            spalte.getStyleClass().add("wochenplan-tag");
            for (int stunde = 0; stunde < 24; stunde++) {
                Region linie = new Region();
                linie.getStyleClass().add("wochenplan-linie");
                linie.setUserData(stunde);
                linie.setMouseTransparent(true);
                spalte.getChildren().add(linie);
            }
            VorkommenAuswahl ohneAuswahl = new VorkommenAuswahl();
            for (TagesLayout.Block block : TagesLayout.tagesLayout(datum, termine, KalenderZeitansicht.MINDEST_MINUTEN)) {
                Node knoten;
                if (block.termin().art() == KalenderArt.ARBEIT) {
                    Label grau = new Label(block.text());
                    grau.getStyleClass().add("wochenplan-belegt");
                    grau.setUserData(block);
                    grau.setMinWidth(0);
                    grau.setMaxWidth(Double.MAX_VALUE);
                    grau.setAlignment(Pos.TOP_LEFT);
                    javafx.scene.control.Tooltip.install(grau, TooltipFabrik.geteilt(block.text() + " · " + de.studienplaner.service.KalenderText.blockZeit(block.termin())));
                    knoten = grau;
                } else {
                    KalenderZeitansicht.BlockKnoten b = new KalenderZeitansicht.BlockKnoten(block, ohneAuswahl,
                            VorkommenAuswahl.schluessel(block.termin()), null,
                            kurz.getOrDefault(block.eintragId(), block.text()));
                    javafx.scene.control.Tooltip.install(b, TooltipFabrik.geteilt(block.termin().titel() + " · " + de.studienplaner.service.KalenderText.blockZeit(block.termin()) + anwesend(teile, block.termin())));
                    knoten = b;
                }
                spalte.getChildren().add(knoten);
            }
            tage.add(spalte, i, 0);
        }
        HBox raster = new HBox(stunden, tage);
        raster.setMinHeight(24 * KalenderZeitansicht.MIN_STUNDE);
        raster.setPrefHeight(RASTER_HOEHE);
        raster.getStyleClass().add("wochenplan-raster");
        ScrollPane scroll = new ScrollPane(raster);
        scroll.setFitToWidth(true);
        javafx.application.Platform.runLater(() -> scroll.setVvalue(8.0 / 24)); // ab etwa 8 Uhr (erst nach dem Layout wirksam)
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().addAll(kopfZeile, scroll);
    }

    private static String anwesend(List<SemesterplanBewertung.Teil> teile, KalenderTermin termin) {
        boolean da = teile.stream().anyMatch(t -> t.anwesend() && t.zeit().wochentag() == termin.start().getDayOfWeek()
                && t.zeit().von().equals(termin.start().toLocalTime()));
        return da ? Sprache.t(" · anwesend", " · present") : Sprache.t(" · nicht anwesend", " · absent");
    }

    private static void breite(Region region) {
        region.setMinWidth(KalenderZeitansicht.STUNDEN_BREITE);
        region.setPrefWidth(KalenderZeitansicht.STUNDEN_BREITE);
        region.setMaxWidth(KalenderZeitansicht.STUNDEN_BREITE);
    }

    private static GridPane gitter() {
        GridPane gitter = new GridPane();
        for (int i = 0; i < TAGE; i++) {
            ColumnConstraints spalte = new ColumnConstraints();
            spalte.setPercentWidth(100.0 / TAGE);
            spalte.setMinWidth(0);
            gitter.getColumnConstraints().add(spalte);
        }
        HBox.setHgrow(gitter, Priority.ALWAYS);
        return gitter;
    }
}
