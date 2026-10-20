package de.studienplaner.ui;

import de.studienplaner.model.Gehaltsart;
import de.studienplaner.model.Verguetung;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.JobProfilPflicht;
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
 * Feld). Felder: Name, Arbeitgeber, Vergütung ("Lohn (direkt)" oder "Gehalt (monatlich)"), bei Lohn "Betrag (€)" und
 * "je (Minuten)" (Platzhalter 60, leer = eine Stunde; Beispiel: Honorar 25 € je 45 Minuten), bei Gehalt "Monatsgehalt (€)",
 * Beschäftigt seit, Beschäftigt bis (leer = laufend), der Haken "Feste Zeiten" (erst dann klappt der Bereich mit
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

    private final Label kopf = Formularbausteine.ueberschrift("Job-Profil hinzufügen");
    private final TextField name = new TextField();
    private final TextField arbeitgeber = new TextField();
    private final ComboBox<Verguetung> verguetung = new ComboBox<>();
    private final TextField betrag = new TextField();
    private final TextField einheit = Formularbausteine.optionalesZahlenfeld();
    private final TextField monatsgehalt = new TextField();
    private final ComboBox<Gehaltsart> gehaltsart = new ComboBox<>(); // Standard: festes Monatsgehalt
    // Stundenkonto (nur bei Gehalt): Soll-Stunden schalten es ein; Wochen pro Monat und Startsaldo erscheinen erst dann.
    private final TextField sollStunden = new TextField();
    private final TextField wochenProMonat = new TextField();
    private final TextField startsaldo = new TextField();
    private final DatePicker seit = new DatePicker();
    private final DatePicker bis = new DatePicker();
    private final CheckBox festeZeiten = new CheckBox("Feste Zeiten");
    private final List<ToggleButton> tage = WOCHE.stream().map(KalenderFormular::tagesKnopf).toList();
    private final TextField von = new TextField();
    private final TextField bisUhr = new TextField();
    private final TextField ort = new TextField();
    private final TextArea kommentar = new TextArea();
    private final MeldungBox meldung = Formularbausteine.meldung();
    private final HBox knopfBereich = new HBox();

    private final VBox lohnBox;
    private final VBox gehaltBox;
    private final HBox kontoBox;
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

        name.setPromptText("z. B. Kellner");
        arbeitgeber.setPromptText("z. B. Café Sonne"); // Pflicht: kein "optional"
        verguetung.getItems().setAll(Verguetung.LOHN, Verguetung.GEHALT);
        verguetung.setConverter(new StringConverter<>() {
            @Override
            public String toString(Verguetung v) {
                return v == null ? "" : v.getAnzeigename();
            }

            @Override
            public Verguetung fromString(String text) {
                return null;
            }
        });
        verguetung.setMaxWidth(Double.MAX_VALUE);
        betrag.setPromptText("z. B. 25,00");
        Formularbausteine.optional(einheit); // der Tooltip unten erklärt "leer = 60 Minuten"
        einheit.setTooltip(new javafx.scene.control.Tooltip("Für wie viele Minuten gilt der Betrag? Leer = 60 Minuten "
                + "(eine Stunde). Beispiel: Honorar 25 € je 45 Minuten."));
        monatsgehalt.setPromptText("z. B. 520,00");
        gehaltsart.setConverter(new StringConverter<>() {
            @Override
            public String toString(Gehaltsart a) {
                return a == null ? "" : a.getAnzeigename();
            }

            @Override
            public Gehaltsart fromString(String text) {
                return null;
            }
        });
        gehaltsart.setMaxWidth(Double.MAX_VALUE);
        gehaltsart.getItems().setAll(Gehaltsart.values());
        KalenderFormular.datumFeldEinrichten(seit);
        KalenderFormular.datumFeldEinrichten(bis);
        Formularbausteine.optional(bis, "Leer = das Job-Profil läuft noch.");
        Formularbausteine.uhrzeitFeldEinrichten(von, true);
        Formularbausteine.uhrzeitFeldEinrichten(bisUhr, true);
        Formularbausteine.optional(von); // optionale Uhrzeiten: Platzhalter "optional" statt "00:00"
        Formularbausteine.optional(bisUhr);
        Formularbausteine.optional(ort);
        Formularbausteine.optional(kommentar, "Höchstens 300 Zeichen.");
        kommentar.setPrefRowCount(3);
        kommentar.setWrapText(true);

        lohnBox = new VBox(8, new HBox(10, feld("Betrag (€)", betrag), feld("je (Minuten)", einheit)));
        Formularbausteine.optional(sollStunden, "Mit Soll-Stunden führt dieses Job-Profil ein Stundenkonto: Du siehst "
                + "pro Monat Plus oder Minus. Das Gehalt wird dadurch nie gekürzt.");
        wochenProMonat.setPromptText("4,33");
        startsaldo.setPromptText("0");
        wochenProMonat.setTooltip(new javafx.scene.control.Tooltip("Wie viele Wochen ein Monat zählt. Leer = 4,33."));
        startsaldo.setTooltip(new javafx.scene.control.Tooltip("Plus- oder Minusstunden aus der Zeit vor dem ersten "
                + "Monat im Programm. Darf negativ sein. Leer = 0."));
        kontoBox = new HBox(10, feld("Wochen pro Monat", wochenProMonat), feld("Startsaldo (Stunden)", startsaldo));
        gehaltBox = new VBox(8, feld("Berechnung", gehaltsart), feld("Monatsgehalt (€)", monatsgehalt),
                feld("Soll-Stunden pro Woche", sollStunden), kontoBox);
        HBox tageZeile = new HBox(3);
        tageZeile.getChildren().addAll(tage);
        festeBox = new VBox(8, feld("Wochentage", tageZeile), new HBox(10, feld("von", von), feld("bis", bisUhr)),
                feld("Ort", ort));

        verguetung.valueProperty().addListener((o, alt, neu) -> vergueungAnpassen());
        gehaltsart.valueProperty().addListener((o, alt, neu) -> vergueungAnpassen());
        for (ToggleButton knopf : tage) {
            knopf.selectedProperty().addListener((o, alt, neu) -> freigabeAktualisieren());
        }
        name.textProperty().addListener((o, alt, neu) -> freigabeAktualisieren());
        arbeitgeber.textProperty().addListener((o, alt, neu) -> freigabeAktualisieren());
        betrag.textProperty().addListener((o, alt, neu) -> freigabeAktualisieren());
        monatsgehalt.textProperty().addListener((o, alt, neu) -> freigabeAktualisieren());
        sollStunden.textProperty().addListener((o, alt, neu) -> vergueungAnpassen());
        Formularbausteine.optional(seit, "Leer = Datum des ersten Einsatzes.");
        festeZeiten.selectedProperty().addListener((o, alt, neu) -> festeZeitenGeaendert(alt, neu));
        // Von-Bis-Paare (VonBisFelder): Beschäftigt seit/bis und die festen Zeiten von/bis.
        VonBisFelder.datumsPaar(seit, bis, "Beschäftigt seit", "Beschäftigt bis", () -> true);
        VonBisFelder.zeitPaar(von, bisUhr, "Von", "Bis", () -> true);

        getChildren().addAll(kopf, feld("Name", name), feld("Arbeitgeber", arbeitgeber),
                feld("Vergütung", verguetung), lohnBox, gehaltBox, feld("Beschäftigt seit", seit),
                feld("Beschäftigt bis", bis), festeZeiten, festeBox, feld("Kommentar", kommentar), knopfBereich,
                meldung);
        neu();
    }

    // ---------- Modi ----------

    /** Modus "Neu" mit den Vorgaben (Lohn, Beschäftigt seit heute, keine festen Zeiten). */
    void neu() {
        laedt = true;
        bearbeiteteId = null;
        bearbeiteterName = null;
        kopf.setText("Job-Profil hinzufügen");
        name.setText("");
        arbeitgeber.setText("");
        verguetung.setValue(Verguetung.LOHN);
        gehaltsart.setValue(Gehaltsart.FEST);
        betrag.setText("");
        einheit.setText("");
        monatsgehalt.setText("");
        sollStunden.setText("");
        wochenProMonat.setText("");
        startsaldo.setText("");
        KalenderFormular.datumSetzen(seit, null); // freiwillig: leer = das Datum des ersten Einsatzes
        KalenderFormular.datumSetzen(bis, null);
        festeZeiten.setSelected(false);
        tage.forEach(k -> k.setSelected(false));
        von.setText("");
        bisUhr.setText("");
        ort.setText("");
        kommentar.setText("");
        meldung.setText("");
        laedt = false;
        vergueungAnpassen();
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
        kopf.setText("Job-Profil bearbeiten");
        name.setText(e.name());
        arbeitgeber.setText(e.arbeitgeber() == null ? "" : e.arbeitgeber());
        verguetung.setValue(e.verguetung());
        gehaltsart.setValue(e.gehaltsart() == null ? Gehaltsart.FEST : e.gehaltsart());
        betrag.setText(e.stundenlohn() == null ? "" : betragText(e.stundenlohn()));
        einheit.setText(e.einheitMinuten() == null ? "" : String.valueOf(e.einheitMinuten()));
        monatsgehalt.setText(e.monatsgehalt() == null ? "" : betragText(e.monatsgehalt()));
        sollStunden.setText(zahlText(e.sollStundenProWoche()));
        wochenProMonat.setText(zahlText(e.wochenProMonat()));
        startsaldo.setText(zahlText(e.startsaldoStunden()));
        KalenderFormular.datumSetzen(seit, e.seit());
        KalenderFormular.datumSetzen(bis, e.bis());
        Set<DayOfWeek> gewaehlt = e.festeTage() == null ? Set.of() : e.festeTage();
        festeZeiten.setSelected(!gewaehlt.isEmpty());
        tage.forEach(k -> k.setSelected(gewaehlt.contains((DayOfWeek) k.getUserData())));
        von.setText(e.zeitVon() == null ? "" : Datumsformat.uhrzeit(e.zeitVon()));
        bisUhr.setText(e.zeitBis() == null ? "" : Datumsformat.uhrzeit(e.zeitBis()));
        ort.setText(e.ort() == null ? "" : e.ort());
        kommentar.setText(e.kommentar() == null ? "" : e.kommentar());
        meldung.setText("");
        laedt = false;
        vergueungAnpassen();
        festeZeitenAnzeigen();
        knoepfeSetzen();
        freigabeAktualisieren();
        zustandMerken();
    }

    /** Betrag im Eingabefeld: mit Komma, z. B. "12,50". */
    private static String betragText(BigDecimal wert) {
        return wert.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    /** Eine Zahl ohne überflüssige Nullen mit Komma ("16", "12,5", "-3"); null ergibt ein leeres Feld. */
    private static String zahlText(BigDecimal wert) {
        if (wert == null) {
            return "";
        }
        BigDecimal ohneNullen = wert.stripTrailingZeros();
        return (ohneNullen.scale() < 0 ? ohneNullen.setScale(0) : ohneNullen).toPlainString().replace('.', ',');
    }

    @Override
    public javafx.scene.Node knoten() {
        return this;
    }

    /** Id der bearbeiteten Job-Profil; null im Modus "Neu". */
    Long bearbeiteteId() {
        return bearbeiteteId;
    }

    private void vergueungAnpassen() {
        boolean lohn = verguetung.getValue() != Verguetung.GEHALT;
        sichtbar(lohnBox, lohn);
        sichtbar(gehaltBox, !lohn);
        Gehaltsart art = gehaltsart.getValue();
        boolean stundenlohn = art != null && art.hatStundenlohn();
        ((Label) ((VBox) monatsgehalt.getParent()).getChildren().get(0))
                .setText(stundenlohn ? "Stundenlohn (€ pro Stunde)" : "Monatsgehalt (€)");
        monatsgehalt.setPromptText(stundenlohn ? "z. B. 13,50" : "z. B. 520,00");
        // Bei "Stundenlohn × Soll-Stunden" sind die Soll-Stunden Pflicht (dann kein Platzhalter "optional").
        sollStunden.setPromptText(art == Gehaltsart.NACH_SOLL_STUNDEN ? "z. B. 16" : "optional");
        sichtbar(kontoBox, !lohn && !leer(sollStunden));
        freigabeAktualisieren();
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
                && !Formularbausteine.bestaetigen("Feste Zeiten verwerfen?",
                "Die eingetragenen festen Zeiten (Wochentage, Zeiten, Ort) gehen verloren.", "Verwerfen")) {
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
        HBox knoepfe = Formularbausteine.formularKnoepfe(bearbeiteteId == null ? "Speichern" : "Aktualisieren",
                this::speichern, beiAbbrechen, bearbeiteteId == null ? null : () -> loeschenAnfrage.accept(bearbeiteteId),
                "Job-Profil löschen", null);
        speichernKnopf = (Formularbausteine.GrundKnopf) knoepfe.getChildren().get(0);
        knopfBereich.getChildren().setAll(knoepfe);
    }

    /**
     * Speichern erst mit den Pflichtfeldern Name, Arbeitgeber, Vergütung und Betrag (alles andere ist freiwillig);
     * der Grund steht als Tooltip am Knopf.
     */
    private void freigabeAktualisieren() {
        if (speichernKnopf != null) {
            boolean gehalt = verguetung.getValue() == Verguetung.GEHALT;
            speichernKnopf.setGrund(JobProfilPflicht.grund(name.getText(), arbeitgeber.getText(),
                    verguetung.getValue() != null, gehalt ? monatsgehalt.getText() : betrag.getText(),
                    gehalt && gehaltsart.getValue() == Gehaltsart.NACH_SOLL_STUNDEN, sollStunden.getText()));
        }
    }

    // ---------- Änderungen ----------

    private String zustand() {
        StringBuilder sb = new StringBuilder();
        sb.append(name.getText()).append('|').append(arbeitgeber.getText()).append('|').append(verguetung.getValue())
                .append('|').append(betrag.getText()).append('|').append(einheit.getText()).append('|')
                .append(monatsgehalt.getText()).append('|').append(gehaltsart.getValue()).append('|')
                .append(sollStunden.getText()).append('|').append(wochenProMonat.getText()).append('|')
                .append(startsaldo.getText()).append('|').append(seit.getEditor().getText()).append('|')
                .append(bis.getEditor().getText()).append('|').append(festeZeiten.isSelected()).append('|');
        tage.forEach(k -> sb.append(k.isSelected() ? '1' : '0'));
        sb.append('|').append(von.getText()).append('|').append(bisUhr.getText()).append('|').append(ort.getText())
                .append('|').append(kommentar.getText());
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
        Verguetung art = verguetung.getValue();
        BigDecimal lohn = art == Verguetung.LOHN ? ArbeitRechnung.betragLesen(betrag.getText()) : null;
        BigDecimal gehalt = art == Verguetung.GEHALT ? ArbeitRechnung.betragLesen(monatsgehalt.getText()) : null;
        Integer minuten = art == Verguetung.LOHN ? Formularbausteine.optionaleZahl(einheit) : null;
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
        boolean gehaltArt = art == Verguetung.GEHALT;
        BigDecimal soll = gehaltArt ? ArbeitRechnung.zahlLesen(sollStunden.getText(), false,
                "Bitte gib die Soll-Stunden als Zahl ein, zum Beispiel 16.") : null;
        BigDecimal wochen = gehaltArt ? ArbeitRechnung.zahlLesen(wochenProMonat.getText(), false,
                "Bitte gib die Wochen pro Monat als Zahl ein, zum Beispiel 4,33.") : null;
        BigDecimal start = gehaltArt ? ArbeitRechnung.zahlLesen(startsaldo.getText(), true,
                "Bitte gib den Startsaldo als Zahl ein, zum Beispiel 12,5 oder -3.") : null;
        return new JobEingabe(name.getText(), arbeitgeber.getText(), art, lohn, gehalt, seitDatum, bisDatum, gewaehlt,
                vonZeit, bisZeit, fest ? ort.getText() : null, kommentar.getText(), minuten,
                gehaltArt ? gehaltsart.getValue() : null, soll, soll == null ? null : wochen,
                soll == null ? null : start);
    }

    private void datenMarkieren(boolean setzen) {
        for (DatePicker feld : List.of(seit, bis)) {
            feld.getStyleClass().remove("fehlerfeld");
            if (setzen) {
                try {
                    Datumsformat.datumLesen(feld.getEditor().getText());
                } catch (IllegalArgumentException fehler) {
                    feld.getStyleClass().add("fehlerfeld");
                }
            }
        }
    }

    /** Speichert wie der Knopf; true = gelungen (bei einem Fehler steht die rote Meldung im Formular). */
    @Override
    public boolean speichern() {
        datenMarkieren(false);
        try {
            JobEingabe eingabe = eingabeLesen();
            JobZeile gespeichert = bearbeiteteId == null ? service.jobAnlegen(studiengangId, eingabe)
                    : service.jobAendern(bearbeiteteId, eingabe);
            nachSpeichern.accept("Job-Profil '" + gespeichert.name() + "' "
                    + (bearbeiteteId == null ? "angelegt." : "geändert."));
            return true;
        } catch (IllegalArgumentException fehler) {
            if (Datumsformat.DATUM_UNGUELTIG.equals(fehler.getMessage())) {
                datenMarkieren(true);
            }
            meldung.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            return false;
        }
    }

    /** Name des Job-Profils beim Laden (für Rückfrage und Meldung, falls das Namensfeld schon geändert ist). */
    String bearbeiteterName() {
        return bearbeiteterName;
    }
}
