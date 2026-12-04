package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.EinsatzDatum;
import de.studienplaner.service.JobService;
import de.studienplaner.service.StatusDaten;
import de.studienplaner.service.StatusDatenFreigabe;
import de.studienplaner.service.StatusText;
import de.studienplaner.service.StatusRegeln;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.function.Consumer;

import static de.studienplaner.ui.KalenderFormular.feld;

/**
 * Das Formular einer Gehaltszahlung ("Gehalt Oktober 2026"; ✎ an der Monatszeile), aufgebaut wie das Einsatz-Formular: ein Dropdown
 * "Status" (Geplant, Fertig, Erhalten) und die Daten "Fertig am" und "Erhalten am". Die Felder richten sich live nach dem GEWÄHLTEN
 * Status ({@link StatusDatenFreigabe}): Geplant sperrt beide, Fertig gibt "Fertig am" frei, Erhalten beide. Beim Wechsel bekommt das
 * Datum das Standarddatum (heute, nicht vor dem Monatsanfang; {@link StatusRegeln#monatsDatenNachWechsel}). Speichern geht denselben
 * Weg wie das Menü der Monatszeile ({@code JobService.monatsStatusMitDatenSetzen}).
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
    private final ComboBox<ArbeitStatus> status = new ComboBox<>();
    private final VBox statusBox;
    // true, solange das Programm selbst Felder setzt (laden, Wechsel des Status)
    private boolean ignoriere;
    private final javafx.scene.layout.HBox knopfZeile;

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
        status.getItems().setAll(StatusRegeln.erlaubt(StatusRegeln.Ebene.MONAT_GEHALT, monat.atDay(1), service.heute()));
        status.setConverter(new StringConverter<>() {
            @Override
            public String toString(ArbeitStatus wert) {
                return wert == null ? "" : wert.getAnzeigename();
            }

            @Override
            public ArbeitStatus fromString(String text) {
                return null;
            }
        });
        statusBox = feld(Sprache.t("Status", "Status"), status);
        status.valueProperty().addListener((o, alt, neu) -> statusGewechselt(neu));
        for (DatePicker picker : List.of(fertigAm, erhaltenAm)) {
            KalenderFormular.datumFeldEinrichten(picker);
            Formularbausteine.optional(picker, Sprache.t("Leer = noch kein Datum.", "Empty = no date yet."));
            // Wählbar sind nur Tage ab dem Monatsanfang bis heute (ein getipptes früheres Datum setzt der Service auf den Monatsanfang).
            picker.setDayCellFactory(p -> new DateCell() {
                @Override
                public void updateItem(LocalDate tag, boolean leerZelle) {
                    super.updateItem(tag, leerZelle);
                    boolean aus = !leerZelle && tag != null && !EinsatzDatum.waehlbar(tag, monat.atDay(1),
                            StatusRegeln.erhaltenObergrenze(monat.atDay(1), service.heute()));
                    setDisable(aus);
                    setStyle(aus ? "-fx-background-color: -token-hover; -fx-text-fill: -token-text-grau;" : "");
                }
            });
        }
        fertigBox = feld(Sprache.t("Fertig am", "Done on"), fertigAm);
        erhaltenBox = feld(Sprache.t("Erhalten am", "Received on"), erhaltenAm);
        // "Fertig am" ≤ "Erhalten am": ein später gesetztes früheres Datum zieht das andere mit (Abgeschickt gibt es hier nicht)
        VonBisFelder.statusPaar(fertigAm, new DatePicker(), erhaltenAm);

        knopfZeile = Formularbausteine.formularKnoepfe(this::speichern, beiAbbrechen, null, "");
        getChildren().addAll(Formularbausteine.ueberschrift(Sprache.t("Gehalt ", "Salary ") + ArbeitRechnung.monatText(monat)), grau, statusBox,
                fertigBox, erhaltenBox, knopfZeile);
        laden();
    }

    private void laden() {
        ignoriere = true;
        try {
            ArbeitStatus aktuell = service.monatsStatus(jobId, monat);
            status.setValue(aktuell == null ? ArbeitStatus.GEPLANT : aktuell);
            StatusDaten d = service.monatsFormularDaten(jobId, monat);
            KalenderFormular.datumSetzen(fertigAm, d.fertigAm());
            KalenderFormular.datumSetzen(erhaltenAm, d.erhaltenAm());
            freigabe();
        } finally {
            ignoriere = false;
        }
        geladenerZustand = zustand();
    }

    /** Die Felder richten sich nach dem im Formular gewählten Status (nicht nach dem gespeicherten). */
    private void freigabe() {
        Formularbausteine.sperrGrund(fertigBox, fertigAm, StatusDatenFreigabe.grund(status.getValue(), StatusDatenFreigabe.Feld.FERTIG));
        Formularbausteine.sperrGrund(erhaltenBox, erhaltenAm, StatusDatenFreigabe.grund(status.getValue(), StatusDatenFreigabe.Feld.ERHALTEN));
    }

    private void statusGewechselt(ArbeitStatus neu) {
        if (ignoriere || neu == null) {
            return;
        }
        StatusDaten jetzt = new StatusDaten(VonBisFelder.datum(fertigAm), null, VonBisFelder.datum(erhaltenAm));
        StatusRegeln.Ergebnis r = StatusRegeln.monatsDatenNachWechsel(jetzt, neu, monat, service.heute());
        ignoriere = true;
        try {
            KalenderFormular.datumSetzen(fertigAm, r.daten().fertigAm());
            KalenderFormular.datumSetzen(erhaltenAm, r.daten().erhaltenAm());
            freigabe();
        } finally {
            ignoriere = false;
        }
        if (r.hinweis() != null) {
            Statusband.zeigen(MeldungBox.Typ.HINWEIS, r.hinweis());
        }
    }

    private String zustand() {
        return status.getValue() + "|" + fertigAm.getEditor().getText() + "|" + erhaltenAm.getEditor().getText();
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
        FehlerZelle.setzen(fertigAm, false);
        FehlerZelle.setzen(erhaltenAm, false);
        DatePicker aktuell = fertigAm;
        try {
            LocalDate fertig = fertigAm.isDisabled() ? null : Datumsformat.datumLesen(fertigAm.getEditor().getText());
            aktuell = erhaltenAm;
            LocalDate erhalten = erhaltenAm.isDisabled() ? null : Datumsformat.datumLesen(erhaltenAm.getEditor().getText());
            List<String> hinweise = hatAenderungen() ? service.monatsStatusMitDatenSetzen(jobId, monat, status.getValue(),
                    new StatusDaten(fertig, null, erhalten)) : List.of();
            String text = Sprache.t("Gehalt ", "Salary ") + ArbeitRechnung.monatText(monat) + Sprache.t(" gespeichert.", " saved.");
            nachSpeichern.accept(text);
            if (!hinweise.isEmpty()) {
                Statusband.zeigen(MeldungBox.Typ.HINWEIS, text + " " + String.join(" ", hinweise));
            }
            return true;
        } catch (IllegalArgumentException fehler) {
            if (Datumsformat.DATUM_UNGUELTIG.equals(fehler.getMessage())) {
                FehlerZelle.setzen(aktuell, true);
                FehlerKonzept.datumFehler(List.of(fertigAm, erhaltenAm), fehler.getMessage(), knopfZeile);
            } else {
                FehlerKonzept.amKnopf(fehler.getMessage(), knopfZeile);
            }
            return false;
        }
    }
}
