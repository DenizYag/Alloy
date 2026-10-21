package de.studienplaner.ui;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.JobFilter;
import de.studienplaner.service.JobService.JobZeile;
import de.studienplaner.service.JobService.KontoGruppe;
import de.studienplaner.service.JobStatistik;
import de.studienplaner.service.MonatsStatistik;
import de.studienplaner.service.Stundenkonto;
import de.studienplaner.service.StatusText;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.YearMonth;
import java.util.List;
import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.abschnittskopf;

/**
 * Die Inhalte der Statistik im rechten Feld des Arbeits (Aufbau wie die Klausur-Statistik: Abschnittsköpfe in
 * Großbuchstaben, darunter die Werte). Hier wird nichts berechnet: alle Zahlen kommen fertig vom JobService. Die Farben
 * der Werte stehen in studienplaner.css (wert-geplant, wert-fertig, wert-abgeschickt, wert-erhalten, wert-offen).
 */
final class TrackerStatistikFelder {

    private TrackerStatistikFelder() {
    }

    /** Ohne Auswahl in der Tabelle der Job-Profile: Hinweis und der Knopf "Job-Profil hinzufügen". */
    static VBox keinJobGewaehlt(Runnable jobHinzufuegen) {
        VBox box = TrackerRechts.rahmen();
        box.getChildren().add(TrackerRechts.hinweis("Wähle ein Job-Profil aus, um die Statistik zu sehen."));
        Button neu = new Button("Job-Profil hinzufügen");
        neu.setOnAction(event -> jobHinzufuegen.run());
        box.getChildren().add(neu);
        return box;
    }

    /**
     * Mit gewählter Job-Profil: die JobStatistik (TÄTIGKEIT, ZEIT, VERDIENST) und darunter der Knopf "Einsatz
     * hinzufügen" für diese Job-Profil. Hat sie ein Stundenkonto, steht davor der Block STUNDENKONTO.
     *
     * @param kontoTeil die Zusammenfassung des Stundenkontos bzw. der Hinweis "Jetzt einrichten"; null ohne beides
     */
    static VBox job(JobZeile job, JobStatistik s, Node kontoTeil, Runnable terminHinzufuegen) {
        VBox box = TrackerRechts.rahmen();
        // Kein Titel: Das Feld beginnt direkt mit dem ersten Abschnittskopf (ohne den 14-px-Abstand darüber).
        VBox erster = abschnittskopf("Job-Profil");
        erster.setPadding(new Insets(0, 0, 6, 0));
        box.getChildren().add(erster);
        box.getChildren().add(TrackerRechts.zeile("Name", job.name()));
        // Lohn (direkt) oder Gehalt (monatlich): kurz, die lange Beschreibung steht bei "Vergütung" im Tooltip
        box.getChildren().add(TrackerRechts.zeile("Art", job.verguetung().getAnzeigename()));
        // Kurzform ("500,00 € / Monat"); die lange Beschreibung steht im Tooltip.
        box.getChildren().add(TrackerRechts.zeile("Vergütung", job.verguetungText(), job.verguetungVoll()));
        // Ohne "Beschäftigt seit" gilt der erste Einsatz als Beginn.
        if (s.seit() == null) {
            box.getChildren().add(TrackerRechts.zeile("Erster Einsatz", "noch keiner"));
        } else {
            box.getChildren().add(TrackerRechts.zeile(s.abgeleitet() ? "Erster Einsatz" : "Seit", Datumsformat.datum(s.seit())));
            // "seit 7 Monaten" bzw. "noch nicht begonnen" als kurzer grauer Text darunter
            box.getChildren().add(TrackerRechts.hinweis(s.seitText()));
        }
        if (job.bis() != null) {
            box.getChildren().add(TrackerRechts.zeile("Bis", Datumsformat.datum(job.bis())));
        }
        box.getChildren().add(abschnittskopf("Zeit"));
        box.getChildren().add(TrackerRechts.zeile("Einsätze", String.valueOf(s.termine())));
        box.getChildren().add(TrackerRechts.zeile("Stunden gesamt", ArbeitRechnung.stundenText(s.minutenGesamt())));
        box.getChildren().add(TrackerRechts.zeile("Ø Stunden pro Monat", ArbeitRechnung.stundenText(s.stundenProMonat())));
        box.getChildren().add(abschnittskopf("Verdienst"));
        box.getChildren().add(TrackerRechts.zeile("Ø Verdienst pro Monat", ArbeitRechnung.geld(s.verdienstProMonat())));
        box.getChildren().add(TrackerRechts.zeile("Gesamtverdienst", ArbeitRechnung.geld(s.gesamtVerdienst())));
        box.getChildren().add(TrackerRechts.zeile("davon erhalten", ArbeitRechnung.geld(s.erhalten())));
        box.getChildren().add(TrackerRechts.zeile("davon offen", ArbeitRechnung.geld(s.offen())));
        box.getChildren().add(TrackerRechts.hinweis("Bis heute gerechnet, der laufende Monat zählt voll."));
        if (kontoTeil != null) {
            box.getChildren().add(kontoTeil);
        }
        Button termin = new Button("Einsatz hinzufügen");
        termin.setOnAction(event -> terminHinzufuegen.run());
        VBox.setMargin(termin, new Insets(10, 0, 0, 0));
        box.getChildren().add(termin);
        return box;
    }

    /**
     * Die MonatsStatistik. Aufbau: der Monat als Titel, "Einsätze", Ø Arbeitszeit pro Woche je Job-Profil; dann STUNDEN
     * (Gesamt, Geleistet) und VERDIENST mit dem Symbol des jeweiligen Status vor dem Text (Geplant, Fertig, Abgeschickt,
     * Offen, Erhalten), dann SUMME mit "Gesamt für <Monat>". Bei einem Filter nur die Werte dieser Job-Profil.
     *
     * @param filterName Name der gefilterten Job-Profil bzw. "Ohne Job-Profil"; null bei "Alle"
     */
    static VBox monat(MonatsStatistik s, JobFilter filter, String filterName, List<KontoGruppe> konten) {
        VBox box = TrackerRechts.rahmen();
        Label titel = new Label(ArbeitRechnung.monatText(s.monat()));
        titel.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");
        box.getChildren().add(titel);
        if (filter.art() != JobFilter.Art.ALLE && filterName != null) {
            box.getChildren().add(TrackerRechts.hinweis("Gefiltert nach Job-Profil: " + filterName));
        }
        box.getChildren().add(TrackerRechts.zeile("Einsätze", String.valueOf(s.einsaetze())));
        if (!s.wochenstunden().isEmpty()) {
            box.getChildren().add(new Label("Ø Arbeitszeit pro Woche"));
            for (MonatsStatistik.WochenStunden w : s.wochenstunden()) {
                Label zeile = new Label(w.name() + ": " + ArbeitRechnung.stundenText(w.stunden()));
                zeile.setPadding(new Insets(0, 0, 0, 12));
                zeile.setWrapText(true);
                box.getChildren().add(zeile);
            }
        }
        box.getChildren().add(abschnittskopf("Stunden"));
        box.getChildren().add(TrackerRechts.zeile("Gesamt", ArbeitRechnung.stundenText(s.minutenGesamt())));
        box.getChildren().add(TrackerRechts.zeile("Geleistet", ArbeitRechnung.stundenText(s.minutenGeleistet())));
        // Stundenkonto je Job-Profil mit Soll-Stunden (bei einem Filter nur dieses).
        for (KontoGruppe gruppe : konten) {
            box.getChildren().add(StundenkontoBlock.gruppe(gruppe));
        }
        box.getChildren().add(abschnittskopf("Verdienst"));
        box.getChildren().add(statusZeile(new Node[] {StatusSymbol.iconMitHinweis(ArbeitStatus.GEPLANT, 14)}, "Geplant",
                ArbeitRechnung.geld(s.geplant()), "wert-geplant"));
        box.getChildren().add(abstand(4));
        box.getChildren().add(statusZeile(new Node[] {StatusSymbol.iconMitHinweis(ArbeitStatus.FERTIG, 14)},
                "Fertig (nicht abgeschickt)", ArbeitRechnung.geld(s.fertig()), "wert-fertig"));
        box.getChildren().add(abstand(4));
        box.getChildren().add(statusZeile(new Node[] {StatusSymbol.iconMitHinweis(ArbeitStatus.ABGESCHICKT, 14)}, "Abgeschickt",
                ArbeitRechnung.geld(s.abgeschickt()), "wert-abgeschickt"));
        box.getChildren().add(abstand(4));
        // Offen = Fertig + Abgeschickt; darunter gedämpft, was aus früheren Monaten noch offen ist (nicht in "Gesamt").
        box.getChildren().add(statusZeile(new Node[] {StatusSymbol.iconMitHinweis(ArbeitStatus.FERTIG, 14),
                StatusSymbol.iconMitHinweis(ArbeitStatus.ABGESCHICKT, 14)}, "Offen", ArbeitRechnung.geld(s.offen()),
                "wert-offen", StatusText.OFFEN_HINWEIS));
        box.getChildren().add(abstand(4));
        box.getChildren().add(statusZeile(new Node[] {StatusSymbol.iconMitHinweis(ArbeitStatus.ERHALTEN, 14)}, "Erhalten",
                ArbeitRechnung.geld(s.erhalten()), "wert-erhalten"));
        // Aus früheren Monaten (gedämpft; zählt nicht zu "Gesamt"): jeder Statuswechsel ändert hier sofort eine Zahl.
        if (!s.fruehere().leer()) {
            box.getChildren().add(abstand(6));
            box.getChildren().add(abschnittskopf("Aus früheren Monaten"));
            MonatsStatistik.Fruehere f = s.fruehere();
            box.getChildren().add(TrackerRechts.zeile("Noch nicht fertig", ArbeitRechnung.geld(f.nichtFertig()),
                    "Einsätze aus früheren Monaten, die vorbei sind, aber noch nicht als fertig markiert wurden.", null, false));
            box.getChildren().add(TrackerRechts.zeile("Fertig (nicht abgeschickt)", ArbeitRechnung.geld(f.fertig()), null,
                    null, false));
            box.getChildren().add(TrackerRechts.zeile("Abgeschickt", ArbeitRechnung.geld(f.abgeschickt()), null, null, false));
            if (f.gehaltOffen().signum() > 0) {
                box.getChildren().add(TrackerRechts.zeile("Gehalt offen", ArbeitRechnung.geld(f.gehaltOffen()),
                        "Gehalt vergangener Monate, das noch nicht als erhalten eingetragen ist.", null, false));
            }
            box.getChildren().add(TrackerRechts.zeile("Offen", ArbeitRechnung.geld(f.offen()), StatusText.OFFEN_HINWEIS,
                    "wert-offen-frueher", false));
            box.getChildren().add(TrackerRechts.zeile("Erhalten in diesem Monat", ArbeitRechnung.geld(f.erhalten()),
                    "Aus früheren Monaten eingegangen: \"Erhalten am\" liegt in diesem Monat.", null, false));
        }
        // Einsätze ohne Job-Profil (Altbestand): Ihr Verdienst lässt sich nicht berechnen.
        if (s.einsaetzeOhneTaetigkeit() > 0) {
            Label ohne = new Label("Ohne Job-Profil: Verdienst nicht berechenbar");
            ohne.setWrapText(true);
            ohne.getStyleClass().add("wert-ohne-taetigkeit");
            VBox.setMargin(ohne, new Insets(6, 0, 0, 0));
            box.getChildren().add(ohne);
        }
        box.getChildren().add(abstand(10));
        box.getChildren().add(abschnittskopf("Summe"));
        HBox gesamt = TrackerRechts.zeile("Gesamt für " + ArbeitRechnung.monatName(s.monat().getMonth()),
                ArbeitRechnung.geld(s.gesamt()), null, null, true);
        box.getChildren().add(gesamt);
        box.getChildren().add(TrackerRechts.hinweis("Doppelklick auf einen Einsatz oder ✎ öffnet ihn zum Bearbeiten."));
        return box;
    }

    private static Region abstand(double hoehe) {
        Region r = new Region();
        r.setMinHeight(hoehe);
        r.setPrefHeight(hoehe);
        r.setMaxHeight(hoehe);
        return r;
    }

    /** Eine Verdienstzeile: Status-Symbol(e), Text, rechts der Wert in der Farbe des Status. */
    private static HBox statusZeile(Node[] symbole, String name, String wert, String wertKlasse) {
        return statusZeile(symbole, name, wert, wertKlasse, null);
    }

    /** Wie oben; {@code zeilenHinweis} ist der Tooltip der Beschriftung (null = keiner; die Symbole haben ihren eigenen). */
    private static HBox statusZeile(Node[] symbole, String name, String wert, String wertKlasse, String zeilenHinweis) {
        Label links = new Label(name);
        if (zeilenHinweis != null) {
            StatusSymbol.hinweisAn(links, zeilenHinweis);
        }
        Label rechts = new Label(wert);
        rechts.getStyleClass().add(wertKlasse);
        Region platz = new Region();
        HBox.setHgrow(platz, Priority.ALWAYS);
        HBox zeile = new HBox(6);
        zeile.setAlignment(Pos.CENTER_LEFT);
        zeile.getChildren().addAll(symbole);
        zeile.getChildren().addAll(links, platz, rechts);
        return zeile;
    }
}
