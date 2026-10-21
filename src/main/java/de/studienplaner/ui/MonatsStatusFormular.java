package de.studienplaner.ui;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.EinsatzDatum;
import de.studienplaner.service.JobService;
import de.studienplaner.service.StatusDaten;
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
 * Das kleine Formular einer Gehaltszahlung ("Gehalt Oktober 2026"; ✎ an der Monatszeile): nur das Datum "Erhalten am".
 * Leer heißt Geplant (noch nicht erhalten), ein Datum heißt Erhalten. Speichern schreibt in job_monat_status. Die Regeln (nicht
 * vor dem Monatsanfang, nicht in der Zukunft, ein Monat ab seinem Beginn) prüfen StatusRegeln und der JobService.
 */
final class MonatsStatusFormular extends VBox implements TrackerFormular {

    private final JobService service;
    private final Long jobId;
    private final YearMonth monat;
    private final Consumer<String> nachSpeichern;
    private final Runnable beiAbbrechen;

    private final DatePicker erhaltenAm = new DatePicker();
    private final VBox erhaltenBox;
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
        KalenderFormular.datumFeldEinrichten(erhaltenAm);
        Formularbausteine.optional(erhaltenAm, "Leer = das Gehalt ist noch nicht eingegangen (Geplant).");
        // Wählbar sind nur Tage ab dem Monatsanfang (ein getipptes früheres Datum setzt der Service auf den Monatsanfang).
        LocalDate heute = service.heute();
        erhaltenAm.setDayCellFactory(p -> new DateCell() {
            @Override
            public void updateItem(LocalDate tag, boolean leerZelle) {
                super.updateItem(tag, leerZelle);
                boolean aus = !leerZelle && tag != null && !EinsatzDatum.waehlbar(tag, monat.atDay(1),
                        StatusRegeln.erhaltenObergrenze(monat.atDay(1), heute));
                setDisable(aus);
                setStyle(aus ? "-fx-background-color: #EEEEEE; -fx-text-fill: #9E9E9E;" : "");
            }
        });
        erhaltenBox = feld("Erhalten am", erhaltenAm);

        getChildren().addAll(Formularbausteine.ueberschrift("Gehalt " + ArbeitRechnung.monatText(monat)), grau, erhaltenBox,
                Formularbausteine.formularKnoepfe(this::speichern, beiAbbrechen, null, ""), meldung);
        laden();
    }

    private void laden() {
        StatusDaten d = service.monatsDaten(jobId, monat);
        KalenderFormular.datumSetzen(erhaltenAm, service.monatsStatus(jobId, monat) == ArbeitStatus.ERHALTEN
                ? d.erhaltenAm() : null);
        geladenerZustand = zustand();
    }

    private String zustand() {
        return String.valueOf(erhaltenAm.getEditor().getText());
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
        erhaltenAm.getStyleClass().remove("fehlerfeld");
        try {
            LocalDate datum = Datumsformat.datumLesen(erhaltenAm.getEditor().getText());
            List<String> hinweise = service.monatsStatusMitDatenSetzen(jobId, monat,
                    datum == null ? ArbeitStatus.GEPLANT : ArbeitStatus.ERHALTEN, new StatusDaten(null, null, datum));
            String text = "Gehalt " + ArbeitRechnung.monatText(monat) + " gespeichert.";
            nachSpeichern.accept(text);
            if (!hinweise.isEmpty()) {
                Statusband.zeigen(MeldungBox.Typ.HINWEIS, text + " " + String.join(" ", hinweise));
            }
            return true;
        } catch (IllegalArgumentException fehler) {
            if (Datumsformat.DATUM_UNGUELTIG.equals(fehler.getMessage())) {
                erhaltenAm.getStyleClass().add("fehlerfeld");
            }
            meldung.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            return false;
        }
    }
}
