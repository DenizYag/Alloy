package de.studienplaner.ui;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.EinsatzDatum;
import de.studienplaner.service.JobService;
import de.studienplaner.service.StatusDaten;
import de.studienplaner.service.StatusDatenFreigabe;
import de.studienplaner.service.StatusText;
import de.studienplaner.service.StatusRegeln;
import javafx.scene.Node;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.function.Consumer;

import static de.studienplaner.ui.KalenderFormular.feld;

/**
 * Das kleine Formular einer Gehaltszahlung ("Gehalt Oktober 2026"; ✎ an der Monatszeile): die Daten "Fertig am" und "Erhalten am"
 * und, nur zur Anzeige, der abgeleitete Status. Die Felder werden nach {@link StatusDatenFreigabe} frei: "Fertig am" bei Fertig und
 * Erhalten, "Erhalten am" bei Erhalten (den Status setzt man im Menü der Monatszeile). Vorbelegt ist "Fertig am" mit dem spätesten
 * "Fertig am" der Einsätze. Speichern schreibt in job_monat_status. Die Regeln (nicht vor dem Monatsanfang, "Erhalten am" nie vor
 * "Fertig am", nicht in der Zukunft) prüfen StatusRegeln und der JobService.
 */
final class MonatsStatusFormular extends VBox implements TrackerFormular {

    private final JobService service;
    private final Long jobId;
    private final YearMonth monat;
    private final Consumer<String> nachSpeichern;
    private final Runnable beiAbbrechen;

    private final DatePicker fertigAm = new DatePicker();
    private final DatePicker erhaltenAm = new DatePicker();
    private final VBox fertigBox;
    private final VBox erhaltenBox;
    private final Label statusZeile = new Label();
    private final MeldungBox meldung = Formularbausteine.meldung();

    private String geladenerZustand = "";

    MonatsStatusFormular(JobService service, Long jobId, String jobName, YearMonth monat,
                         Consumer<String> nachSpeichern, Runnable beiAbbrechen) {
        super(10);
        this.service = service;
        this.jobId = jobId;
        this.monat = monat;
        this.nachSpeichern = nachSpeichern;
        this.beiAbbrechen = beiAbbrechen;

        Label grau = Formularbausteine.grauerText(jobName);
        statusZeile.setWrapText(true);
        for (DatePicker picker : List.of(fertigAm, erhaltenAm)) {
            KalenderFormular.datumFeldEinrichten(picker);
            Formularbausteine.optional(picker, "Leer = noch kein Datum.");
            // Wählbar sind nur Tage ab dem Monatsanfang bis heute (ein getipptes früheres Datum setzt der Service auf den Monatsanfang).
            picker.setDayCellFactory(p -> new DateCell() {
                @Override
                public void updateItem(LocalDate tag, boolean leerZelle) {
                    super.updateItem(tag, leerZelle);
                    boolean aus = !leerZelle && tag != null && !EinsatzDatum.waehlbar(tag, monat.atDay(1),
                            StatusRegeln.erhaltenObergrenze(monat.atDay(1), service.heute()));
                    setDisable(aus);
                    setStyle(aus ? "-fx-background-color: #EEEEEE; -fx-text-fill: #9E9E9E;" : "");
                }
            });
        }
        fertigBox = feld("Fertig am", fertigAm);
        erhaltenBox = feld("Erhalten am", erhaltenAm);
        // "Fertig am" ≤ "Erhalten am": ein später gesetztes früheres Datum zieht das andere mit (Abgeschickt gibt es hier nicht)
        VonBisFelder.statusPaar(fertigAm, new DatePicker(), erhaltenAm);

        getChildren().addAll(Formularbausteine.ueberschrift("Gehalt " + ArbeitRechnung.monatText(monat)), grau, statusZeile,
                fertigBox, erhaltenBox, Formularbausteine.formularKnoepfe(this::speichern, beiAbbrechen, null, ""), meldung);
        laden();
    }

    private void laden() {
        ArbeitStatus status = service.monatsStatus(jobId, monat);
        StatusDaten d = service.monatsFormularDaten(jobId, monat);
        statusZeile.setText("Status: " + (status == null ? "–" : status.getAnzeigename()) + " (ergibt sich aus den Einsätzen und dem Menü der Monatszeile)");
        KalenderFormular.datumSetzen(fertigAm, d.fertigAm());
        KalenderFormular.datumSetzen(erhaltenAm, d.erhaltenAm());
        Formularbausteine.sperrGrund(fertigBox, fertigAm, StatusDatenFreigabe.grund(status, StatusDatenFreigabe.Feld.FERTIG));
        Formularbausteine.sperrGrund(erhaltenBox, erhaltenAm, StatusDatenFreigabe.grund(status, StatusDatenFreigabe.Feld.ERHALTEN));
        geladenerZustand = zustand();
    }

    private String zustand() {
        return fertigAm.getEditor().getText() + "|" + erhaltenAm.getEditor().getText();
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
        fertigAm.getStyleClass().remove("fehlerfeld");
        erhaltenAm.getStyleClass().remove("fehlerfeld");
        DatePicker aktuell = fertigAm;
        try {
            LocalDate fertig = fertigAm.isDisabled() ? null : Datumsformat.datumLesen(fertigAm.getEditor().getText());
            aktuell = erhaltenAm;
            LocalDate erhalten = erhaltenAm.isDisabled() ? null : Datumsformat.datumLesen(erhaltenAm.getEditor().getText());
            List<String> hinweise = hatAenderungen() ? service.monatsDatenSpeichern(jobId, monat, fertig, erhalten) : List.of();
            String text = "Gehalt " + ArbeitRechnung.monatText(monat) + " gespeichert.";
            nachSpeichern.accept(text);
            if (!hinweise.isEmpty()) {
                Statusband.zeigen(MeldungBox.Typ.HINWEIS, text + " " + String.join(" ", hinweise));
            }
            return true;
        } catch (IllegalArgumentException fehler) {
            if (Datumsformat.DATUM_UNGUELTIG.equals(fehler.getMessage())) {
                aktuell.getStyleClass().add("fehlerfeld");
            }
            meldung.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            return false;
        }
    }
}
