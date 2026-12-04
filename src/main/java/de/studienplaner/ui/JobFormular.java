package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.model.Verguetung;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.StandardDatum;
import de.studienplaner.service.JobService;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.JobZeile;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.KalenderFormular.feld;

/**
 * Das Formular "Job-Profil hinzufügen" und "Job-Profil bearbeiten" im rechten Feld des Arbeits (Beschriftung über dem
 * Feld). Felder: Name, Arbeitgeber, die Vergütung (Komponente {@link VerguetungFelder}: Lohn oder Gehalt mit der Berechnung
 * und den dazu passenden Feldern), Beschäftigt seit (mit heute vorbelegt), Beschäftigt bis (leer = laufend), der Haken "Feste Zeiten" (erst dann klappt der Bereich mit
 * Wochentagen, von, bis und Ort auf; beim Abwählen werden die Werte verworfen, mit Rückfrage, wenn welche drin standen)
 * und Kommentar (immer sichtbar). Alle Regeln prüft der JobService; hier steht nur, was angezeigt, gesperrt und gelesen
 * wird.
 */
final class JobFormular extends VBox implements TrackerFormular {

    private static final List<DayOfWeek> WOCHE = List.of(DayOfWeek.values());

    private final JobService service;
    private final Long studiengangId;
    private final Consumer<String> nachSpeichern;
    private final Runnable beiAbbrechen;
    private final Consumer<Long> loeschenAnfrage;

    private final Label kopf = Formularbausteine.ueberschrift(Sprache.t("Job-Profil hinzufügen", "Add job profile"));
    private final TextField name = new TextField();
    private final TextField arbeitgeber = new TextField();
    // Vergütung, Berechnung und die dazu passenden Felder: dieselbe Komponente wie im Block "Neues Job-Profil".
    private final VerguetungFelder verguetung = new VerguetungFelder(true, this::freigabeAktualisieren);
    private final DatePicker seit = new DatePicker();
    private final DatePicker bis = new DatePicker();
    private final SchalterZelle festeZeiten = new SchalterZelle(Sprache.t("Feste Zeiten", "Fixed times"));
    private final List<ToggleButton> tage = WOCHE.stream().map(KalenderFormular::tagesKnopf).toList();
    private final TextField von = new TextField();
    private final TextField bisUhr = new TextField();
    private final TextField ort = new TextField();
    private final ComboBox<Integer> weg = new ComboBox<>();
    private final TextArea kommentar = new TextArea();
    private final HBox knopfBereich = new HBox();

    private final VBox festeBox;
    private Formularbausteine.GrundKnopf speichernKnopf;

    // null = Modus "Neu", sonst die bearbeitete Job-Profil.
    private Long bearbeiteteId;
    private String bearbeiteterName;
    private String geladenerZustand = "";
    // true, solange das Formular selbst Felder setzt (die Rückfrage beim Abwählen soll dann nicht kommen).
    private boolean laedt;

    /**
     * @param nachSpeichern  läuft nach dem Speichern mit dem Erfolgstext (die Seite lädt neu)
     * @param beiAbbrechen   Abbrechen führt zurück zur Statistik
     * @param loeschenAnfrage ✕ im Formular: die Seite fragt nach und löscht (dieselbe Methode wie das ✕ der Tabelle)
     */
    JobFormular(JobService service, Long studiengangId, Consumer<String> nachSpeichern, Runnable beiAbbrechen,
                Consumer<Long> loeschenAnfrage) {
        super(10);
        this.service = service;
        this.studiengangId = studiengangId;
        this.nachSpeichern = nachSpeichern;
        this.beiAbbrechen = beiAbbrechen;
        this.loeschenAnfrage = loeschenAnfrage;

        // Runde 8: Hinweise aus den Stammdaten (Minijob-Grenze, Mindestlohn, 20 Stunden als Werkstudent)
        verguetung.grenzenSetzen(service.beschaeftigung(studiengangId).orElse(null), java.time.LocalDate.now().getYear());
        name.setPromptText(Sprache.t("z. B. Kellner", "e.g. Waiter"));
        arbeitgeber.setPromptText(Sprache.t("z. B. Café Sonne", "e.g. Café Sun")); // Pflicht: kein "optional"
        KalenderFormular.datumFeldEinrichten(seit);
        KalenderFormular.datumFeldEinrichten(bis);
        Formularbausteine.optional(bis, Sprache.t("Leer = das Job-Profil läuft noch.", "Empty = the job profile is still running."));
        Formularbausteine.uhrzeitFeldEinrichten(von, true);
        Formularbausteine.uhrzeitFeldEinrichten(bisUhr, true);
        Formularbausteine.optional(von); // optionale Uhrzeiten: Platzhalter "optional" statt "00:00"
        Formularbausteine.optional(bisUhr);
        Formularbausteine.optional(ort);
        weg.getItems().setAll(de.studienplaner.service.Wegzeit.auswahl());
        weg.setPromptText(Formularbausteine.OPTIONAL);
        weg.setMaxWidth(Double.MAX_VALUE);
        weg.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer minuten) {
                return minuten == null ? "" : de.studienplaner.service.Wegzeit.text(minuten);
            }

            @Override
            public Integer fromString(String text) {
                return null;
            }
        });
        Formularbausteine.optional(kommentar, Sprache.t("Höchstens 300 Zeichen.", "At most 300 characters."));
        kommentar.setPrefRowCount(3);
        kommentar.setWrapText(true);

        HBox tageZeile = KalenderFormular.tageZeile(tage);
        festeBox = new VBox(8, feld(Sprache.t("Wochentage", "Weekdays"), tageZeile), new HBox(10, feld(Sprache.t("von", "from"), von), feld(Sprache.t("bis", "to"), bisUhr)),
                feld(Sprache.t("Ort", "Place"), ort));

        for (ToggleButton knopf : tage) {
            knopf.selectedProperty().addListener((o, alt, neu) -> freigabeAktualisieren());
        }
        name.textProperty().addListener((o, alt, neu) -> freigabeAktualisieren());
        arbeitgeber.textProperty().addListener((o, alt, neu) -> freigabeAktualisieren());
        Formularbausteine.optional(seit, Sprache.t("Leer = Datum des ersten Einsatzes.", "Empty = date of the first shift."));
        festeZeiten.selectedProperty().addListener((o, alt, neu) -> festeZeitenGeaendert(alt, neu));
        // Von-Bis-Paare (VonBisFelder): Beschäftigt seit/bis und die festen Zeiten von/bis.
        VonBisFelder.datumsPaar(seit, bis, Sprache.t("Beschäftigt seit", "Employed since"), Sprache.t("Beschäftigt bis", "Employed until"), () -> true);
        VonBisFelder.zeitPaar(von, bisUhr, Sprache.t("Von", "From"), Sprache.t("Bis", "To"), () -> true, true); // P7: Nachtschicht erlaubt

        getChildren().addAll(kopf, feld(Sprache.t("Name", "Name"), name), feld(Sprache.t("Arbeitgeber", "Employer"), arbeitgeber),
                verguetung, feld(Sprache.t("Beschäftigt seit", "Employed since"), seit),
                feld(Sprache.t("Beschäftigt bis", "Employed until"), bis), wegFeld(), festeZeiten, festeBox, feld(Sprache.t("Kommentar", "Comment"), kommentar), knopfBereich);
        neu();
    }

    // ---------- Modi ----------

    /** Modus "Neu" mit den Vorgaben (Lohn, Beschäftigt seit heute, keine festen Zeiten). */
    void neu() {
        laedt = true;
        bearbeiteteId = null;
        bearbeiteterName = null;
        kopf.setText(Sprache.t("Job-Profil hinzufügen", "Add job profile"));
        name.setText("");
        arbeitgeber.setText("");
        verguetung.leeren();
        // "Beschäftigt seit" ist mit heute vorbelegt (änderbar und löschbar: leer = Datum des ersten Einsatzes).
        KalenderFormular.datumSetzen(seit, StandardDatum.beschaeftigtSeit(service.heute()));
        KalenderFormular.datumSetzen(bis, null);
        festeZeiten.setSelected(false);
        tage.forEach(k -> k.setSelected(false));
        von.setText("");
        bisUhr.setText("");
        ort.setText("");
        weg.setValue(null);
        kommentar.setText("");
        laedt = false;
        festeZeitenAnzeigen();
        knoepfeSetzen();
        freigabeAktualisieren();
        zustandMerken();
    }

    /** Lädt eine Job-Profil zum Bearbeiten. */
    void bearbeiten(JobZeile zeile) {
        neu();
        laedt = true;
        JobEingabe e = zeile.eingabe();
        bearbeiteteId = zeile.id();
        bearbeiteterName = zeile.name();
        kopf.setText(Sprache.t("Job-Profil bearbeiten", "Edit job profile"));
        name.setText(e.name());
        arbeitgeber.setText(e.arbeitgeber() == null ? "" : e.arbeitgeber());
        verguetung.setzen(e.verguetung(), e.gehaltsart(), e.stundenlohn(), e.einheitMinuten(), e.monatsgehalt(),
                e.sollStundenProWoche(), e.wochenProMonat(), e.startsaldoStunden());
        KalenderFormular.datumSetzen(seit, e.seit());
        KalenderFormular.datumSetzen(bis, e.bis());
        Set<DayOfWeek> gewaehlt = e.festeTage() == null ? Set.of() : e.festeTage();
        festeZeiten.setSelected(!gewaehlt.isEmpty());
        tage.forEach(k -> k.setSelected(gewaehlt.contains((DayOfWeek) k.getUserData())));
        von.setText(e.zeitVon() == null ? "" : Datumsformat.uhrzeit(e.zeitVon()));
        bisUhr.setText(e.zeitBis() == null ? "" : Datumsformat.uhrzeit(e.zeitBis()));
        ort.setText(e.ort() == null ? "" : e.ort());
        kommentar.setText(e.kommentar() == null ? "" : e.kommentar());
        weg.setValue(e.wegMinuten());
        laedt = false;
        festeZeitenAnzeigen();
        knoepfeSetzen();
        freigabeAktualisieren();
        zustandMerken();
    }

    @Override
    public javafx.scene.Node knoten() {
        return this;
    }

    /** Id der bearbeiteten Job-Profil; null im Modus "Neu". */
    Long bearbeiteteId() {
        return bearbeiteteId;
    }

    /** Der Bereich "Feste Zeiten" ist nur mit Haken sichtbar (spart Platz). */
    private void festeZeitenAnzeigen() {
        sichtbar(festeBox, festeZeiten.isSelected());
    }

    private boolean festeWerteVorhanden() {
        return tage.stream().anyMatch(ToggleButton::isSelected) || !leer(von) || !leer(bisUhr) || !leer(ort);
    }

    private static boolean leer(TextField feld) {
        return feld.getText() == null || feld.getText().isBlank();
    }

    /**
     * Haken "Feste Zeiten": Mit Haken klappt der Bereich auf; beim Abwählen werden die Werte verworfen, mit Rückfrage,
     * wenn welche drin standen (bei "Abbrechen" bleibt der Haken).
     */
    private void festeZeitenGeaendert(boolean alt, boolean jetzt) {
        if (laedt) {
            festeZeitenAnzeigen();
            return;
        }
        if (!jetzt && alt && festeWerteVorhanden()
                && !Formularbausteine.bestaetigen(de.studienplaner.service.RueckfrageText.FESTE_ZEITEN_VERWERFEN, Sprache.t("Verwerfen", "Discard"), Sprache.t("Abbrechen", "Cancel"), true)) {
            laedt = true;
            festeZeiten.setSelected(true);
            laedt = false;
            return;
        }
        if (!jetzt) {
            laedt = true;
            tage.forEach(k -> k.setSelected(false));
            von.setText("");
            bisUhr.setText("");
            ort.setText("");
            laedt = false;
        }
        festeZeitenAnzeigen();
        freigabeAktualisieren();
    }

    private void knoepfeSetzen() {
        HBox knoepfe = Formularbausteine.formularKnoepfe(bearbeiteteId == null ? Sprache.t("Speichern", "Save") : Sprache.t("Aktualisieren", "Update"),
                this::speichern, beiAbbrechen, bearbeiteteId == null ? null : () -> loeschenAnfrage.accept(bearbeiteteId),
                Sprache.t("Job-Profil löschen", "Delete job profile"), null);
        speichernKnopf = (Formularbausteine.GrundKnopf) knoepfe.getChildren().get(0);
        knopfBereich.getChildren().setAll(knoepfe);
        freigabeAktualisieren();
    }

    /**
     * Pflichtfelder sind Name, Arbeitgeber, Vergütung und Betrag (alles andere ist freiwillig): Fehlt etwas, hat das Feld den roten Rand und
     * der Knopf ist grau; der Klick zeigt die Blasen (Fehlerkonzept).
     */
    private void freigabeAktualisieren() {
        FehlerKonzept.anwenden(verguetung.fehlerFelder(name, arbeitgeber), verguetung.fehlerZiele(name, arbeitgeber), speichernKnopf);
    }

    /** Das Feld "Weg zur Arbeit" mit ?-Symbol; die Erklärung steht nur im Tooltip. */
    private VBox wegFeld() {
        VBox box = new VBox(4, Formularbausteine.erklaertesLabel(de.studienplaner.service.Wegzeit.BESCHRIFTUNG,
                de.studienplaner.service.Wegzeit.ERKLAERUNG), weg);
        return box;
    }

    // ---------- Änderungen ----------

    private String zustand() {
        StringBuilder sb = new StringBuilder();
        sb.append(name.getText()).append('|').append(arbeitgeber.getText()).append('|').append(verguetung.zustand())
                .append('|').append(seit.getEditor().getText()).append('|')
                .append(bis.getEditor().getText()).append('|').append(festeZeiten.isSelected()).append('|');
        tage.forEach(k -> sb.append(k.isSelected() ? '1' : '0'));
        sb.append('|').append(von.getText()).append('|').append(bisUhr.getText()).append('|').append(ort.getText())
                .append('|').append(kommentar.getText()).append('|').append(weg.getValue());
        return sb.toString();
    }

    private void zustandMerken() {
        geladenerZustand = zustand();
    }

    /** Hat der Nutzer seit dem Öffnen etwas geändert? */
    @Override
    public boolean hatAenderungen() {
        return !zustand().equals(geladenerZustand);
    }

    // ---------- Speichern ----------

    private JobEingabe eingabeLesen() {
        Verguetung art = verguetung.verguetung();
        // Ohne Haken gibt es keine festen Zeiten (auch keinen Ort).
        boolean fest = festeZeiten.isSelected();
        Set<DayOfWeek> gewaehlt = EnumSet.noneOf(DayOfWeek.class);
        if (fest) {
            tage.stream().filter(ToggleButton::isSelected).forEach(k -> gewaehlt.add((DayOfWeek) k.getUserData()));
        }
        LocalDate seitDatum = Datumsformat.datumLesen(seit.getEditor().getText());
        LocalDate bisDatum = Datumsformat.datumLesen(bis.getEditor().getText());
        LocalTime vonZeit = fest ? Datumsformat.uhrzeitOptional(von.getText()) : null;
        LocalTime bisZeit = fest ? Datumsformat.uhrzeitOptional(bisUhr.getText()) : null;
        // Es wird nur gelesen, was zur Wahl passt; alles andere bleibt im Formular stehen, wird aber nie gespeichert.
        BigDecimal soll = verguetung.vereinbarteStunden();
        return new JobEingabe(name.getText(), arbeitgeber.getText(), art, verguetung.lohn(), verguetung.gehalt(),
                seitDatum, bisDatum, gewaehlt, vonZeit, bisZeit, fest ? ort.getText() : null, kommentar.getText(),
                verguetung.einheitMinuten(), verguetung.gehaltsart(), soll, soll == null ? null : verguetung.wochenProMonat(),
                soll == null ? null : verguetung.startsaldo(), weg.getValue());
    }

    private void datenMarkieren(boolean setzen) {
        for (DatePicker feld : List.of(seit, bis)) {
            FehlerZelle.setzen(feld, false);
            if (setzen) {
                try {
                    Datumsformat.datumLesen(feld.getEditor().getText());
                } catch (IllegalArgumentException fehler) {
                    FehlerZelle.setzen(feld, true);
                }
            }
        }
    }

    /** Speichert wie der Knopf; true = gelungen (bei einem Fehler steht die rote Meldung im Formular). */
    @Override
    public boolean speichern() {
        datenMarkieren(false);
        freigabeAktualisieren();
        if (FehlerKonzept.zeigen(verguetung.fehlerZiele(name, arbeitgeber), speichernKnopf)) {
            return false;
        }
        try {
            JobEingabe eingabe = eingabeLesen();
            JobZeile gespeichert = bearbeiteteId == null ? service.jobAnlegen(studiengangId, eingabe)
                    : service.jobAendern(bearbeiteteId, eingabe);
            nachSpeichern.accept(Sprache.englisch()
                    ? "Job profile '" + gespeichert.name() + "' " + (bearbeiteteId == null ? "created." : "changed.")
                    : "Job-Profil '" + gespeichert.name() + "' " + (bearbeiteteId == null ? "angelegt." : "geändert."));
            return true;
        } catch (IllegalArgumentException fehler) {
            if (Datumsformat.DATUM_UNGUELTIG.equals(fehler.getMessage())) {
                datenMarkieren(true);
                FehlerKonzept.datumFehler(List.of(seit, bis), fehler.getMessage(), knopfBereich);
            } else {
                FehlerKonzept.amKnopf(fehler.getMessage(), knopfBereich);
            }
            return false;
        }
    }

    /** Name des Job-Profils beim Laden (für Rückfrage und Meldung, falls das Namensfeld schon geändert ist). */
    String bearbeiteterName() {
        return bearbeiteterName;
    }
}
