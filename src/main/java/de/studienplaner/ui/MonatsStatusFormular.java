package de.studienplaner.ui;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.JobService;
import de.studienplaner.service.StatusDaten;
import de.studienplaner.service.StatusDatenFreigabe;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.YearMonth;
import java.util.List;
import java.util.function.Consumer;

import static de.studienplaner.ui.KalenderFormular.feld;

/**
 * Das kleine Formular einer Gehaltszahlung ("Gehalt Oktober 2026"; ✎ an der Monatszeile): Status und die Daten
 * "Fertig am", "Abgeschickt am", "Erhalten am". Speichern schreibt in job_monat_status. Die Regeln (kein Datum in der
 * Zukunft, Reihenfolge, Fertig nicht vor dem Monat) prüft der JobService.
 */
final class MonatsStatusFormular extends VBox implements TrackerFormular {

    private final JobService service;
    private final Long jobId;
    private final YearMonth monat;
    private final Consumer<String> nachSpeichern;
    private final Runnable beiAbbrechen;

    private final ComboBox<ArbeitStatus> status = new ComboBox<>();
    private final DatePicker fertigAm = new DatePicker();
    private final DatePicker abgeschicktAm = new DatePicker();
    private final DatePicker erhaltenAm = new DatePicker();
    private final VBox fertigBox;
    private final VBox abgeschicktBox;
    private final VBox erhaltenBox;
    private final MeldungBox meldung = Formularbausteine.meldung();

    private boolean laedt;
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
        status.setConverter(new StringConverter<>() {
            @Override
            public String toString(ArbeitStatus s) {
                return s == null ? "" : s.getAnzeigename();
            }

            @Override
            public ArbeitStatus fromString(String text) {
                return null;
            }
        });
        status.setMaxWidth(Double.MAX_VALUE);
        // Gehalt-Monate kennen kein "Ausgefallen"; ein Monat, der noch nicht begonnen hat, nur "Geplant".
        status.getItems().setAll(monat.atDay(1).isAfter(service.heute()) ? List.of(ArbeitStatus.GEPLANT)
                : List.of(ArbeitStatus.GEPLANT, ArbeitStatus.FERTIG, ArbeitStatus.ABGESCHICKT, ArbeitStatus.ERHALTEN));
        for (DatePicker feld : List.of(fertigAm, abgeschicktAm, erhaltenAm)) {
            KalenderFormular.datumFeldEinrichten(feld);
        }
        fertigBox = feld("Fertig am", fertigAm);
        abgeschicktBox = feld("Abgeschickt am", abgeschicktAm);
        erhaltenBox = feld("Erhalten am", erhaltenAm);
        status.valueProperty().addListener((o, alt, neu) -> statusGewaehlt(neu));
        VonBisFelder.statusPaar(fertigAm, abgeschicktAm, erhaltenAm); // Fertig am ≤ Abgeschickt am ≤ Erhalten am

        getChildren().addAll(Formularbausteine.ueberschrift("Gehalt " + ArbeitRechnung.monatText(monat)), grau,
                feld("Status", status), new HBox(10, fertigBox, abgeschicktBox), erhaltenBox,
                Formularbausteine.formularKnoepfe(this::speichern, beiAbbrechen, null, ""), meldung);
        laden();
    }

    private void laden() {
        laedt = true;
        ArbeitStatus aktuell = service.monatsStatus(jobId, monat);
        status.setValue(status.getItems().contains(aktuell) ? aktuell : ArbeitStatus.GEPLANT);
        datenSetzen(service.monatsDaten(jobId, monat));
        laedt = false;
        anzeigen();
        geladenerZustand = zustand();
    }

    private void datenSetzen(StatusDaten d) {
        KalenderFormular.datumSetzen(fertigAm, d.fertigAm());
        KalenderFormular.datumSetzen(abgeschicktAm, d.abgeschicktAm());
        KalenderFormular.datumSetzen(erhaltenAm, d.erhaltenAm());
    }

    private StatusDaten datenLesen() {
        return new StatusDaten(Datumsformat.datumLesen(fertigAm.getEditor().getText()),
                Datumsformat.datumLesen(abgeschicktAm.getEditor().getText()),
                Datumsformat.datumLesen(erhaltenAm.getEditor().getText()));
    }

    /**
     * Die drei Datumsfelder stehen immer da; frei sind nur die des erreichten Status (StatusDatenFreigabe, dieselbe Regel wie
     * im Einsatz-Formular). Gesperrte sind ausgegraut mit dem Grund als Tooltip am Wrapper.
     */
    private void anzeigen() {
        ArbeitStatus s = status.getValue();
        Formularbausteine.sperrGrund(fertigBox, fertigAm, StatusDatenFreigabe.grund(s, StatusDatenFreigabe.Feld.FERTIG));
        Formularbausteine.sperrGrund(abgeschicktBox, abgeschicktAm,
                StatusDatenFreigabe.grund(s, StatusDatenFreigabe.Feld.ABGESCHICKT));
        Formularbausteine.sperrGrund(erhaltenBox, erhaltenAm, StatusDatenFreigabe.grund(s, StatusDatenFreigabe.Feld.ERHALTEN));
    }

    /** Neuer Status: sein Datum wird heute (wenn leer), die Daten späterer Status werden geleert. */
    private void statusGewaehlt(ArbeitStatus neu) {
        if (laedt || neu == null) {
            return;
        }
        StatusDaten aktuell;
        try {
            aktuell = datenLesen();
        } catch (IllegalArgumentException ungueltig) {
            aktuell = StatusDaten.LEER;
        }
        datenSetzen(StatusDaten.nachWechsel(aktuell, neu, service.heute()));
        anzeigen();
    }

    private String zustand() {
        return status.getValue() + "|" + fertigAm.getEditor().getText() + "|" + abgeschicktAm.getEditor().getText()
                + "|" + erhaltenAm.getEditor().getText();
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
        for (DatePicker feld : List.of(fertigAm, abgeschicktAm, erhaltenAm)) {
            feld.getStyleClass().remove("fehlerfeld");
        }
        try {
            service.monatsStatusMitDatenSetzen(jobId, monat, status.getValue(), datenLesen());
            nachSpeichern.accept("Gehalt " + ArbeitRechnung.monatText(monat) + " gespeichert.");
            return true;
        } catch (IllegalArgumentException fehler) {
            if (Datumsformat.DATUM_UNGUELTIG.equals(fehler.getMessage())) {
                for (DatePicker feld : List.of(fertigAm, abgeschicktAm, erhaltenAm)) {
                    try {
                        Datumsformat.datumLesen(feld.getEditor().getText());
                    } catch (IllegalArgumentException ungueltig) {
                        feld.getStyleClass().add("fehlerfeld");
                    }
                }
            }
            meldung.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            return false;
        }
    }
}
