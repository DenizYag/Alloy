package de.studienplaner.ui;

import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.JobService;
import de.studienplaner.service.JobService.KorrekturDaten;
import de.studienplaner.service.Stundenkonto;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.function.Consumer;

import static de.studienplaner.ui.KalenderFormular.feld;

/**
 * Das kleine Formular "Korrektur" eines Monats im Stundenkonto (✎ in der Zeile des Monats): "Korrektur (Stunden)" mit Vorzeichen
 * (z. B. −8 für einen Urlaubstag) und ein optionaler Kommentar. Der Wert 0 löscht die Korrektur. Die Regeln (kein künftiger
 * Monat, Grenzen) prüft der JobService. Speichern bleibt gesperrt, solange die Korrektur fehlt.
 */
final class KorrekturFormular extends VBox implements TrackerFormular {

    private final JobService service;
    private final Long jobId;
    private final YearMonth monat;
    private final Consumer<String> nachSpeichern;

    private final TextField stunden = new TextField();
    private final TextField kommentar = new TextField();
    private final MeldungBox meldung = Formularbausteine.meldung();
    private final Formularbausteine.GrundKnopf speichernKnopf;
    private String geladenerZustand = "";

    KorrekturFormular(JobService service, Long jobId, String jobName, YearMonth monat, Consumer<String> nachSpeichern,
                      Runnable beiAbbrechen) {
        super(10);
        this.service = service;
        this.jobId = jobId;
        this.monat = monat;
        this.nachSpeichern = nachSpeichern;

        stunden.setPromptText("z. B. -8 oder 2,5");
        Formularbausteine.optional(kommentar, "Höchstens 100 Zeichen.");
        Label monatAnzeige = new Label(ArbeitRechnung.monatText(monat));
        monatAnzeige.setStyle("-fx-font-weight: bold;");
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, beiAbbrechen, null, "");
        speichernKnopf = Formularbausteine.speichernKnopf(knoepfe);
        stunden.textProperty().addListener((o, alt, neu) -> freigabe());
        getChildren().addAll(Formularbausteine.ueberschrift("Korrektur"), Formularbausteine.grauerText(jobName),
                feld("Monat", monatAnzeige), feld("Korrektur (Stunden)", stunden), feld("Kommentar", kommentar),
                Formularbausteine.grauerText("z. B. Urlaub oder Krankheit. Plus erhöht, Minus senkt den Saldo des Monats; "
                        + "0 löscht die Korrektur."),
                knoepfe, meldung);
        KorrekturDaten vorhanden = service.korrektur(jobId, monat);
        if (vorhanden != null) {
            stunden.setText(zahlText(vorhanden.stunden()));
            kommentar.setText(vorhanden.kommentar() == null ? "" : vorhanden.kommentar());
        }
        freigabe();
        geladenerZustand = zustand();
    }

    private static String zahlText(BigDecimal wert) {
        BigDecimal ohneNullen = wert.stripTrailingZeros();
        return (ohneNullen.scale() < 0 ? ohneNullen.setScale(0) : ohneNullen).toPlainString().replace('.', ',');
    }

    private void freigabe() {
        speichernKnopf.setGrund(stunden.getText() == null || stunden.getText().isBlank()
                ? "Gib zuerst die Korrektur in Stunden ein." : null);
    }

    private String zustand() {
        return stunden.getText() + "|" + kommentar.getText();
    }

    @Override
    public Node knoten() {
        return this;
    }

    @Override
    public boolean hatAenderungen() {
        return !zustand().equals(geladenerZustand);
    }

    @Override
    public boolean speichern() {
        try {
            BigDecimal wert = ArbeitRechnung.zahlLesen(stunden.getText(), true,
                    "Bitte gib die Korrektur als Zahl ein, zum Beispiel -8 oder 2,5.");
            service.korrekturSetzen(jobId, monat, wert, kommentar.getText());
            nachSpeichern.accept(wert != null && wert.signum() == 0
                    ? "Korrektur für " + ArbeitRechnung.monatText(monat) + " gelöscht."
                    : "Korrektur für " + ArbeitRechnung.monatText(monat) + " gespeichert ("
                    + Stundenkonto.vorzeichenText(Stundenkonto.minuten(wert)) + ").");
            return true;
        } catch (IllegalArgumentException fehler) {
            meldung.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            return false;
        }
    }
}
