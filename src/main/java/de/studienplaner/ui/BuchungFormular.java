package de.studienplaner.ui;

import de.studienplaner.model.BuchungsGrund;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.JobService;
import de.studienplaner.service.JobService.BuchungEingabe;
import de.studienplaner.service.JobService.BuchungZeile;
import de.studienplaner.service.Stundenkonto;
import de.studienplaner.service.Sprache;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.function.Consumer;

import static de.studienplaner.ui.KalenderFormular.feld;

/**
 * Das Formular "Buchung" im Stundenkonto (rechtes Feld): Datum (Standard: heute, bzw. der gewählte Monat), Grund (Urlaub, Krank,
 * Feiertag als Gutschrift, Sonstiges mit freiem Vorzeichen), Stunden (Pflicht) und Kommentar (optional). Die Regeln (Stunden
 * über 0 bei Urlaub, Krank und Feiertag, ungleich 0 bei Sonstiges, kein künftiger Monat) prüft der JobService. Speichern bleibt
 * gesperrt, bis Datum und Stunden da sind (Tooltip nennt den Grund).
 */
final class BuchungFormular extends VBox implements TrackerFormular {

    private final JobService service;
    private final Long jobId;
    private final BuchungZeile bearbeitet;
    private final Consumer<String> nachSpeichern;

    private final DatePicker datum = new DatePicker();
    private final ComboBox<BuchungsGrund> grund = new ComboBox<>();
    private final TextField stunden = new TextField();
    private final TextField kommentar = new TextField();
    private final Label grundHinweis = Formularbausteine.grauerText("");
    private final Formularbausteine.GrundKnopf speichernKnopf;
    private String geladenerZustand = "";
    private YearMonth gespeicherterMonat;

    /**
     * @param bearbeitet    die Buchung, die bearbeitet wird; null = neue Buchung
     * @param vorschlag     das vorbelegte Datum einer neuen Buchung (heute oder ein Tag des gewählten Monats)
     * @param loeschenFrage ✕ im Formular (nur beim Bearbeiten): die Seite fragt nach und löscht
     */
    BuchungFormular(JobService service, Long jobId, String jobName, BuchungZeile bearbeitet, LocalDate vorschlag,
                    Consumer<String> nachSpeichern, Runnable beiAbbrechen, Runnable loeschenFrage) {
        super(10);
        this.service = service;
        this.jobId = jobId;
        this.bearbeitet = bearbeitet;
        this.nachSpeichern = nachSpeichern;

        KalenderFormular.datumFeldEinrichten(datum);
        grund.getItems().setAll(BuchungsGrund.values());
        grund.setConverter(new StringConverter<>() {
            @Override
            public String toString(BuchungsGrund g) {
                return g == null ? "" : g.getAnzeigename();
            }

            @Override
            public BuchungsGrund fromString(String text) {
                return null;
            }
        });
        grund.setMaxWidth(Double.MAX_VALUE);
        stunden.setPromptText(Sprache.t("z. B. 8", "e.g. 8"));
        Formularbausteine.optional(kommentar, Sprache.t("Höchstens 100 Zeichen.", "At most 100 characters."));
        grundHinweis.setWrapText(true);

        HBox knoepfe = Formularbausteine.formularKnoepfe(bearbeitet == null ? Sprache.t("Speichern", "Save") : Sprache.t("Aktualisieren", "Update"),
                this::speichern, beiAbbrechen, bearbeitet == null ? null : loeschenFrage, Sprache.t("Buchung löschen", "Delete entry"), null);
        speichernKnopf = Formularbausteine.speichernKnopf(knoepfe);
        getChildren().addAll(Formularbausteine.ueberschrift(bearbeitet == null ? Sprache.t("Buchung hinzufügen", "Add entry") : Sprache.t("Buchung bearbeiten", "Edit entry")),
                Formularbausteine.grauerText(jobName), feld(Sprache.t("Datum", "Date"), datum), feld(Sprache.t("Grund", "Reason"), grund),
                feld(Sprache.t("Stunden", "Hours"), stunden), grundHinweis, feld(Sprache.t("Kommentar", "Comment"), kommentar), knoepfe);

        if (bearbeitet == null) {
            KalenderFormular.datumSetzen(datum, vorschlag);
            grund.setValue(BuchungsGrund.URLAUB);
        } else {
            KalenderFormular.datumSetzen(datum, bearbeitet.datum());
            grund.setValue(bearbeitet.grund());
            stunden.setText(Stundenkonto.zahlOhneNullen(bearbeitet.stunden()));
            kommentar.setText(bearbeitet.kommentar() == null ? "" : bearbeitet.kommentar());
        }
        grund.valueProperty().addListener((o, alt, neu) -> hinweisSetzen());
        stunden.textProperty().addListener((o, alt, neu) -> freigabe());
        datum.getEditor().textProperty().addListener((o, alt, neu) -> freigabe());
        hinweisSetzen();
        freigabe();
        geladenerZustand = zustand();
    }

    private void hinweisSetzen() {
        BuchungsGrund g = grund.getValue();
        grundHinweis.setText(g == null ? "" : g.istNurGutschrift()
                ? g.getAnzeigename() + Sprache.t(": Gib positive Stunden ein, der Tag zählt wie gearbeitet.", ": Enter positive hours, the day counts as worked.")
                : Sprache.t("Sonstiges: Plus erhöht, Minus senkt den Saldo des Monats (z. B. −2 für einen Abzug).",
                        "Other: plus raises, minus lowers the month's balance (e.g. −2 for a deduction)."));
    }

    /** Was fehlt oder kein Datum ist, in der Reihenfolge des Formulars (Feld und Satz für die Blase). */
    private List<Sprechblase.Ziel> fehler() {
        List<Sprechblase.Ziel> ziele = new java.util.ArrayList<>(Pflichtfelder.ziele(
                Pflichtfelder.Pflichtfeld.eingabe(Sprache.t("Datum", "Date"), datum.getEditor().getText(), datum),
                Pflichtfelder.Pflichtfeld.eingabe(Sprache.t("Stunden", "Hours"), stunden.getText(), stunden)));
        Sprechblase.Ziel ungueltig = FehlerKonzept.datumZiel(datum);
        if (ungueltig != null) {
            ziele.add(0, ungueltig);
        }
        return ziele;
    }

    private void freigabe() {
        FehlerKonzept.anwenden(List.of(datum, stunden), fehler(), speichernKnopf);
    }

    private String zustand() {
        return datum.getEditor().getText() + "|" + grund.getValue() + "|" + stunden.getText() + "|" + kommentar.getText();
    }

    /** Der Monat der zuletzt gespeicherten Buchung (die Seite wählt ihn danach aus). */
    YearMonth gespeicherterMonat() {
        return gespeicherterMonat;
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
    public Long bearbeiteteEintragId() {
        return bearbeitet == null ? null : bearbeitet.id();
    }

    @Override
    public boolean speichern() {
        freigabe();
        if (FehlerKonzept.zeigen(fehler(), speichernKnopf)) {
            return false;
        }
        try {
            LocalDate tag = Datumsformat.datumLesen(datum.getEditor().getText());
            BigDecimal wert = ArbeitRechnung.zahlLesen(stunden.getText(), true,
                    Sprache.t("Bitte gib die Stunden als Zahl ein, zum Beispiel 8 oder -2,5.", "Please enter the hours as a number, for example 8 or -2.5."));
            BuchungEingabe eingabe = new BuchungEingabe(tag, grund.getValue(), wert, kommentar.getText());
            if (bearbeitet == null) {
                service.buchungAnlegen(jobId, eingabe);
            } else {
                service.buchungAendern(bearbeitet.id(), eingabe);
            }
            gespeicherterMonat = YearMonth.from(tag);
            String vz = Stundenkonto.vorzeichenText(Stundenkonto.minuten(wert));
            nachSpeichern.accept(Sprache.englisch()
                    ? "Entry " + grund.getValue().getAnzeigename() + " " + vz + " on " + Datumsformat.datum(tag)
                            + (bearbeitet == null ? " saved." : " changed.")
                    : "Buchung " + grund.getValue().getAnzeigename() + " " + vz + " am " + Datumsformat.datum(tag)
                            + (bearbeitet == null ? " gespeichert." : " geändert."));
            return true;
        } catch (IllegalArgumentException fehler) {
            FehlerKonzept.amKnopf(fehler.getMessage(), speichernKnopf);
            return false;
        }
    }
}
