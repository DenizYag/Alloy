package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.JobFilter;
import de.studienplaner.service.JobService.JobZeile;
import de.studienplaner.service.JobService.KontoGruppe;
import de.studienplaner.service.Kuerzung;
import de.studienplaner.service.LohnAbgleich;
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
        box.getChildren().add(TrackerRechts.hinweis(Sprache.t("Wähle ein Job-Profil aus, um die Statistik zu sehen.", "Choose a job profile to see the statistics.")));
        PanelFuss.setzen(box, PanelFuss.knopf(Sprache.t("Job-Profil hinzufügen", "Add job profile"), jobHinzufuegen));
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
        VBox erster = abschnittskopf(Sprache.t("Job-Profil", "Job profile"));
        erster.setPadding(new Insets(0, 0, 6, 0));
        box.getChildren().add(erster);
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Name", "Name"), job.name()));
        // Lohn (direkt) oder Gehalt (monatlich): kurz, die lange Beschreibung steht bei "Vergütung" im Tooltip
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Auszahlungsart", "Payout type"), job.verguetung().getAnzeigename()));
        // Kurzform ("500,00 € / Monat"); die lange Beschreibung steht im Tooltip.
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Vergütung", "Pay"), job.verguetungText(), job.verguetungVoll()));
        // Ohne "Beschäftigt seit" gilt der erste Einsatz als Beginn.
        if (s.seit() == null) {
            box.getChildren().add(TrackerRechts.zeile(Sprache.t("Erster Einsatz", "First shift"), Sprache.t("noch keiner", "none yet")));
        } else {
            box.getChildren().add(TrackerRechts.zeile(s.abgeleitet() ? Sprache.t("Erster Einsatz", "First shift") : Sprache.t("Seit", "Since"),
                    Datumsformat.datum(s.seit())));
            // "seit 7 Monaten" bzw. "noch nicht begonnen" als kurzer grauer Text darunter
            box.getChildren().add(TrackerRechts.hinweis(s.seitText()));
        }
        if (job.bis() != null) {
            box.getChildren().add(TrackerRechts.zeile(Sprache.t("Bis", "Until"), Datumsformat.datum(job.bis())));
        }
        box.getChildren().add(abschnittskopf(Sprache.t("Zeit", "Time")));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Einsätze", "Shifts"), String.valueOf(s.termine())));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Stunden gesamt", "Total hours"), ArbeitRechnung.stundenText(s.minutenGesamt())));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Ø Stunden pro Monat", "Ø hours per month"), ArbeitRechnung.stundenText(s.stundenProMonat())));
        box.getChildren().add(abschnittskopf(Sprache.t("Verdienst", "Earnings")));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Ø Verdienst pro Monat", "Ø earnings per month"), ArbeitRechnung.geld(s.verdienstProMonat())));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Gesamtverdienst", "Total earnings"), ArbeitRechnung.geld(s.gesamtVerdienst())));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("davon erhalten", "of which received"), ArbeitRechnung.geld(s.erhalten())));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("davon offen", "of which open"), ArbeitRechnung.geld(s.offen())));
        box.getChildren().add(TrackerRechts.hinweis(Sprache.t("Bis heute gerechnet, der laufende Monat zählt voll.", "Calculated up to today, the current month counts in full.")));
        if (kontoTeil != null) {
            box.getChildren().add(kontoTeil);
        }
        PanelFuss.setzen(box, PanelFuss.knopf(Sprache.t("Einsatz hinzufügen", "Add shift"), terminHinzufuegen));
        return box;
    }

    /**
     * Die MonatsStatistik. Aufbau: der Monat als Titel, "Einsätze", Ø Arbeitszeit pro Woche je Job-Profil; dann STUNDEN
     * (Gesamt, Geleistet) und VERDIENST mit dem Symbol des jeweiligen Status vor dem Text (Geplant, Fertig, Abgeschickt,
     * Offen, Erhalten), dann SUMME mit "Gesamt für <Monat>". Bei einem Filter nur die Werte dieser Job-Profil.
     *
     * @param filterName Name der gefilterten Job-Profil bzw. "Ohne Job-Profil"; null bei "Alle"
     */
    /** So viele Zeilen hat die Liste "Ø Arbeitszeit pro Woche" höchstens; der Rest steht als "+ n weitere". */
    static final int MAX_WOCHENZEILEN = 3;

    static VBox monat(MonatsStatistik s, JobFilter filter, String filterName, List<KontoGruppe> konten) {
        return monat(s, filter, filterName, konten, List.of(), e -> { });
    }

    /**
     * Wie oben; unter „Erhalten“ je gefundenem Lohneingang „Eingang laut Konto …“ und die Abweichung zum Soll (+/−), bei einem Gehalt, das noch
     * nicht Erhalten ist, der Link „Als erhalten markieren“ ({@code markieren}). Ohne sichtbare Finanzen ist {@code eingaenge} leer.
     */
    static VBox monat(MonatsStatistik s, JobFilter filter, String filterName, List<KontoGruppe> konten,
                      List<LohnAbgleich.Eingang> eingaenge, Consumer<LohnAbgleich.Eingang> markieren) {
        VBox box = TrackerRechts.rahmen();
        box.setSpacing(2); // kompakt: Die Statistik soll bei 1280 x 820 nie scrollen müssen
        Label titel = new Label(ArbeitRechnung.monatText(s.monat()));
        titel.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");
        box.getChildren().add(titel);
        if (filter.art() != JobFilter.Art.ALLE && filterName != null) {
            box.getChildren().add(TrackerRechts.hinweis(Sprache.t("Gefiltert nach Job-Profil: ", "Filtered by job profile: ") + filterName));
        }
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Einsätze", "Shifts"), String.valueOf(s.einsaetze())));
        if (!s.wochenstunden().isEmpty()) {
            box.getChildren().add(new Label(AnsichtText.OE_ARBEITSZEIT_PRO_WOCHE));
            Kuerzung.Ergebnis<MonatsStatistik.WochenStunden> gekuerzt = Kuerzung.kuerzen(s.wochenstunden(), MAX_WOCHENZEILEN);
            for (MonatsStatistik.WochenStunden w : gekuerzt.sichtbar()) {
                box.getChildren().add(wochenZeile(w.name() + ": " + ArbeitRechnung.stundenText(w.stunden()), null));
            }
            if (gekuerzt.weitere() > 0) {
                String alle = s.wochenstunden().stream().map(w -> w.name() + ": " + ArbeitRechnung.stundenText(w.stunden()))
                        .collect(java.util.stream.Collectors.joining("\n"));
                box.getChildren().add(wochenZeile(gekuerzt.weitereText(), alle));
            }
        }
        box.getChildren().add(abschnittskopf(Sprache.t("Stunden", "Hours")));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Gesamt", "Total"), ArbeitRechnung.stundenText(s.minutenGesamt())));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Geleistet", "Worked"),ArbeitRechnung.stundenText(s.minutenGeleistet())));
        // Stundenkonto je Job-Profil mit Soll-Stunden (bei einem Filter nur dieses), zwei Zeilen je Konto.
        for (KontoGruppe gruppe : konten) {
            box.getChildren().add(StundenkontoBlock.gruppe(gruppe));
        }
        box.getChildren().add(abschnittskopf(Sprache.t("Verdienst", "Earnings")));
        box.getChildren().add(statusZeile(new Node[] {StatusSymbol.iconMitHinweis(ArbeitStatus.GEPLANT, 14)}, Sprache.t("Geplant", "Planned"),
                ArbeitRechnung.geld(s.geplant()), "wert-geplant"));
        box.getChildren().add(statusZeile(new Node[] {StatusSymbol.iconMitHinweis(ArbeitStatus.FERTIG, 14)},
                Sprache.t("Fertig (nicht abgeschickt)", "Done (not submitted)"), ArbeitRechnung.geld(s.fertig()), "wert-fertig"));
        box.getChildren().add(statusZeile(new Node[] {StatusSymbol.iconMitHinweis(ArbeitStatus.ABGESCHICKT, 14)}, Sprache.t("Abgeschickt", "Submitted"),
                ArbeitRechnung.geld(s.abgeschickt()), "wert-abgeschickt"));
        // Offen = Fertig + Abgeschickt (Symbol, Pluszeichen, Symbol); dazu das Gehalt eines vergangenen, nicht erhaltenen Monats.
        Label plus = new Label("+");
        plus.setStyle("-fx-font-weight: bold; -fx-text-fill: -token-text-grau;");
        box.getChildren().add(statusZeile(new Node[] {StatusSymbol.iconMitHinweis(ArbeitStatus.FERTIG, 14), plus,
                StatusSymbol.iconMitHinweis(ArbeitStatus.ABGESCHICKT, 14)}, Sprache.t("Offen", "Open"), ArbeitRechnung.geld(s.offen()),
                "wert-offen", StatusText.OFFEN_HINWEIS));
        box.getChildren().add(statusZeile(new Node[] {StatusSymbol.iconMitHinweis(ArbeitStatus.ERHALTEN, 14)}, Sprache.t("Erhalten", "Received"),
                ArbeitRechnung.geld(s.erhalten()), "wert-erhalten"));
        for (LohnAbgleich.Eingang e : eingaenge) {
            box.getChildren().addAll(eingangZeilen(e, filter.art() == JobFilter.Art.ALLE, markieren));
        }
        // Einsätze ohne Job-Profil (Altbestand): Ihr Verdienst lässt sich nicht berechnen.
        if (s.einsaetzeOhneTaetigkeit() > 0) {
            Label ohne = new Label(AnsichtText.OHNE_JOB_PROFIL_VERDIENST_NICHT);
            ohne.setWrapText(true);
            ohne.setMinHeight(Region.USE_PREF_SIZE);
            ohne.getStyleClass().add("wert-ohne-taetigkeit");
            box.getChildren().add(ohne);
        }
        box.getChildren().add(abschnittskopf(Sprache.t("Summe", "Sum")));
        box.getChildren().add(TrackerRechts.zeile(Sprache.t("Gesamt für ", "Total for ") +ArbeitRechnung.monatName(s.monat().getMonth()),
                ArbeitRechnung.geld(s.gesamt()), null, null, true));
        return box;
    }

    /** Zwei Zeilen je Lohneingang: Datum und Betrag, darunter die Abweichung (Vorzeichen und Farbe) und gegebenenfalls der Link. */
    private static List<Node> eingangZeilen(LohnAbgleich.Eingang e, boolean mitName, Consumer<LohnAbgleich.Eingang> markieren) {
        Label eingang = new Label(de.studienplaner.service.LohnBudgetText.eingangText(mitName ? e.jobName() : null, e.datum(), e.betrag()));
        eingang.setWrapText(true);
        eingang.setMinHeight(Region.USE_PREF_SIZE);
        Label abweichung = new Label(de.studienplaner.service.LohnBudgetText.abweichungText(e.abweichung()));
        abweichung.setMinWidth(Region.USE_PREF_SIZE);
        if (e.abweichung().signum() != 0) {
            abweichung.getStyleClass().add(e.abweichung().signum() > 0 ? "leben-plus" : "leben-minus");
        }
        Region platz = new Region();
        HBox.setHgrow(platz, Priority.ALWAYS);
        HBox zweite = new HBox(6, abweichung, platz);
        zweite.setAlignment(Pos.CENTER_LEFT);
        if (e.markierbar()) {
            javafx.scene.control.Hyperlink link = HilfeLink.aktion(de.studienplaner.service.LohnBudgetText.ALS_ERHALTEN, () -> markieren.accept(e));
            link.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.LohnBudgetText.ALS_ERHALTEN_TIPP));
            link.setMinWidth(Region.USE_PREF_SIZE);
            zweite.getChildren().add(link);
        }
        return List.of(eingang, zweite);
    }

    /** Eine Zeile der Liste "Ø Arbeitszeit pro Woche" (eingerückt, bricht nie ab; {@code tooltip} null = keiner). */
    private static Label wochenZeile(String text, String tooltip) {
        Label zeile = new Label(text);
        zeile.setPadding(new Insets(0, 0, 0, 12));
        zeile.setWrapText(true);
        zeile.setMinHeight(Region.USE_PREF_SIZE);
        if (tooltip != null) {
            zeile.setTooltip(TooltipFabrik.geteilt(tooltip));
        }
        return zeile;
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
