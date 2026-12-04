package de.studienplaner.ui;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Verguetung;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.EinsatzDatum;
import de.studienplaner.service.FehlerText;
import de.studienplaner.service.JobService;
import de.studienplaner.service.Sprache;
import de.studienplaner.service.StatusRegeln;
import de.studienplaner.service.JobService.EinsatzDetail;
import de.studienplaner.service.JobService.JobZeile;
import de.studienplaner.service.JobService.NeueTaetigkeit;
import de.studienplaner.service.JobService.TerminEingabe;
import de.studienplaner.service.JobService.Umfang;
import de.studienplaner.service.StatusDaten;
import de.studienplaner.service.StatusDatenFreigabe;
import javafx.geometry.Insets;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.KalenderFormular.feld;

/**
 * Das gemeinsame Formular für Arbeitseinsätze: Der Arbeit (rechtes Feld) und der Kalender (Art "Arbeit", linkes
 * Formular) benutzen dieselbe Klasse, damit es nur eine Logik gibt. Alle Regeln prüft der JobService; hier steht nur,
 * was angezeigt, gesperrt und gelesen wird.
 * <p>
 * Felder: Job-Profil (Pflicht: auswählen oder "＋ Neues Job-Profil anlegen" mit kompaktem Block), Titel (optional), Datum, Beginn,
 * Ende, Ort, Status (nur beim Bearbeiten, nur erlaubte Werte), Kommentar und der einklappbare Bereich "Wiederholung"
 * (Haken "Wiederholt sich wöchentlich": erst dann erscheinen Wochentage und "wiederholt von … bis …").
 * <p>
 * Gehört der bearbeitete Einsatz zu einer Serie, wählt man oben "Nur diesen Einsatz" (Standard; Titel, Beginn, Ende, Ort
 * und Kommentar gelten dann nur für diesen Tag, die übrigen Felder sind gesperrt) oder "Alle Einsätze der Serie" (alle
 * Felder gelten für die Serie, die Wiederholung klappt auf; Ausnahmen einzelner Tage bleiben erhalten). Der Status gilt
 * immer nur für diesen einen Einsatz.
 * <p>
 * Einsätze ohne Job-Profil (Altbestand aus dem Kalender) zeigen oben eine WARNUNG mit den Links "Job-Profil zuordnen" und
 * "Zu den Job-Profilen ›"; die Zuordnung gilt für die ganze Serie.
 */
final class EinsatzFormular extends VBox implements TrackerFormular {

    /** Eintrag der Job-Profil-Auswahl; {@code neu} = "＋ Neues Job-Profil anlegen". */
    private record Wahl(Long id, String name, JobZeile job, boolean neu) {
    }

    private static final Wahl NEUE_TAETIGKEIT = new Wahl(null, Sprache.t("＋ Neues Job-Profil anlegen", "＋ Add new job profile"), null, true);
    private static final List<DayOfWeek> WOCHE = List.of(DayOfWeek.values());
    private static final String SERIEN_GRUND = de.studienplaner.service.SerienBegriffe.gesperrtGrund(de.studienplaner.model.KalenderArt.ARBEIT);
    private static final String WIEDERHOLUNG_GRUND =
            Sprache.t("Bei einer Wiederholung bestimmen die Wochentage und der Zeitraum die Einsätze.",
                    "With a repeat, the weekdays and the period set the shifts.");

    private final JobService service;
    private final Long studiengangId;
    private final Consumer<String> nachSpeichern;
    private final Runnable beiAbbrechen;
    private final Runnable zuTaetigkeiten;

    private final Label kopf = Formularbausteine.ueberschrift(Sprache.t("Einsatz hinzufügen", "Add shift"));
    // Altbestand ohne Job-Profil
    private final MeldungBox warnung = Formularbausteine.meldung();
    private final Hyperlink zuordnen = new Hyperlink(AnsichtText.JOB_PROFIL_ZUORDNEN);
    private final Hyperlink zuDenTaetigkeiten = new Hyperlink(AnsichtText.ZU_DEN_JOB_PROFILEN);
    private final HBox warnLinks = new HBox(12, zuordnen, zuDenTaetigkeiten);
    // Serie: Umfang der Änderung
    private final ToggleGroup umfangGruppe = new ToggleGroup();
    private final RadioButton nurDieser = new RadioButton(Sprache.t("Nur diesen Einsatz", "This shift only"));
    private final RadioButton alleSerie = new RadioButton(Sprache.t("Alle Einsätze der Serie", "All shifts in the series"));
    private final Label umfangHinweis = Formularbausteine.grauerText("");
    // Felder
    private final ComboBox<Wahl> taetigkeit = new ComboBox<>();
    private final TextField nName = new TextField();
    // Vergütung und Berechnung des neuen Job-Profils: dieselbe Komponente wie im Job-Profil-Formular (ohne Startsaldo).
    private final VerguetungFelder nVerguetung = new VerguetungFelder(false, this::verguetungGeaendert);
    private final DatePicker nSeit = new DatePicker();
    private boolean nSeitFolgt;
    private boolean nSeitSynchron;
    private final TextField nArbeitgeber = new TextField();
    private final TextField titel = new TextField();
    private final DatePicker datum = new DatePicker();
    private final TextField beginn = new TextField();
    private final TextField ende = new TextField();
    private final TextField ort = new TextField();
    private final ComboBox<ArbeitStatus> status = new ComboBox<>();
    private final TextArea kommentar = new TextArea();
    private final SchalterZelle woechentlich = new SchalterZelle(Sprache.t("Wiederholt sich wöchentlich", "Repeats weekly"));
    private final List<ToggleButton> tage = WOCHE.stream().map(KalenderFormular::tagesKnopf).toList();
    private final DatePicker wiederholtVon = new DatePicker();
    private final DatePicker wiederholtBis = new DatePicker();
    private HBox tageZeile;
    private final HBox knopfBereich = new HBox();

    private final VBox umfangBox;
    private final VBox taetigkeitBox;
    private final VBox neueBox;
    private final VBox datumBox;
    private final VBox beginnBox;
    private final VBox endeBox;
    private final VBox ortBox;
    private final VBox statusBox;
    private final DatePicker fertigAm = new DatePicker();
    private final DatePicker abgeschicktAm = new DatePicker();
    private final DatePicker erhaltenAm = new DatePicker();
    private final VBox fertigBox;
    private final VBox abgeschicktBox;
    private final VBox erhaltenBox;
    private final VBox statusDatenBox;
    // true, solange das Formular selbst die Statusauswahl neu füllt (der Listener soll dann nichts vorbelegen).
    private boolean statusIntern;
    private final VBox wiederholKopf;
    private final VBox wiederholBox;
    private Formularbausteine.GrundKnopf speichernKnopf;

    // null = Modus "Neu", sonst der bearbeitete Einsatz.
    private EinsatzDetail bearbeitet;
    // true, solange das Formular selbst Felder setzt (die Listener sollen dann nichts vorbelegen).
    private boolean laedt;
    private String geladenerZustand = "";
    // Stand der fünf Felder, die zwischen "Nur diesen Einsatz" und "Alle Einsätze" wechseln (Titel bis Kommentar).
    private String felderBasis = "";

    /**
     * @param mitKopf        mit eigener Überschrift (im Kalender steht sie schon im Formular darüber)
     * @param nachSpeichern  läuft nach Speichern und Löschen mit dem Erfolgstext (die Seite lädt neu)
     * @param beiAbbrechen   Abbrechen führt zurück (Statistik bzw. leeres Formular)
     * @param zuTaetigkeiten Link "Zu den Job-Profilen ›": wechselt in den Tab "Job-Profile"
     */
    EinsatzFormular(JobService service, Long studiengangId, List<JobZeile> jobs, boolean mitKopf,
                    Consumer<String> nachSpeichern, Runnable beiAbbrechen, Runnable zuTaetigkeiten) {
        super(10);
        this.service = service;
        this.studiengangId = studiengangId;
        this.nachSpeichern = nachSpeichern;
        this.beiAbbrechen = beiAbbrechen;
        this.zuTaetigkeiten = zuTaetigkeiten;

        // ----- Auswahlen und Felder einrichten -----
        taetigkeitenSetzenOhneWahl(jobs);
        taetigkeit.setMaxWidth(Double.MAX_VALUE);
        taetigkeit.setConverter(new StringConverter<>() {
            @Override
            public String toString(Wahl w) {
                return w == null ? "" : w.name();
            }

            @Override
            public Wahl fromString(String text) {
                return null;
            }
        });
        taetigkeit.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(Wahl w, boolean leer) {
                super.updateItem(w, leer);
                setText(leer || w == null ? null : w.name());
                // Beendete Job-Profile stehen gedämpft am Ende.
                boolean beendet = !leer && w != null && w.job() != null && !w.job().aktiv();
                setStyle(beendet ? "-fx-text-fill: -token-text-grau;" : "");
            }
        });
        taetigkeit.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Wahl w, boolean leer) {
                super.updateItem(w, leer);
                boolean ohne = leer || w == null;
                setText(ohne ? Sprache.t("Bitte auswählen", "Please select") : w.name());
                setStyle(ohne ? "-fx-font-style: italic; -fx-text-fill: -token-text-grau;" : "");
            }
        });
        nName.setPromptText(Sprache.t("z. B. Nachhilfe", "e.g. Tutoring"));
        nArbeitgeber.setPromptText(Sprache.t("z. B. Praxis Müller", "e.g. Miller Clinic")); // Pflicht: kein "optional"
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
        KalenderFormular.datumFeldEinrichten(datum);
        KalenderFormular.datumFeldEinrichten(nSeit);
        KalenderFormular.datumFeldEinrichten(wiederholtVon);
        KalenderFormular.datumFeldEinrichten(wiederholtBis);
        Formularbausteine.optional(wiederholtBis, Sprache.t("Leer = ohne Ende.", "Empty = no end."));
        Formularbausteine.uhrzeitFeldEinrichten(beginn, true);
        Formularbausteine.uhrzeitFeldEinrichten(ende, true);
        Formularbausteine.optional(titel, Sprache.t("Leer = Name des Job-Profils.", "Empty = name of the job profile."));
        Formularbausteine.optional(ort);
        Formularbausteine.optional(kommentar, Sprache.t("Höchstens 300 Zeichen.", "At most 300 characters."));
        kommentar.setPrefRowCount(2);
        kommentar.setWrapText(true);

        // ----- Aufbau -----
        warnung.zeigen(MeldungBox.Typ.WARNUNG, Sprache.t("Keinem Job-Profil zugeordnet.", "Not assigned to a job profile."));
        VBox warnBox = new VBox(2, warnung, warnLinks);
        sichtbar(warnBox, false);
        nurDieser.setToggleGroup(umfangGruppe);
        alleSerie.setToggleGroup(umfangGruppe);
        umfangBox = new VBox(4, nurDieser, alleSerie, umfangHinweis);
        taetigkeitBox = feld(Sprache.t("Job-Profil", "Job profile"), taetigkeit);
        neueBox = new VBox(8, feld(Sprache.t("Name", "Name"), nName), feld(Sprache.t("Arbeitgeber", "Employer"), nArbeitgeber),
                nVerguetung, feld(Sprache.t("Beschäftigt seit", "Employed since"), nSeit),
                Formularbausteine.grauerText(Sprache.t("Feste Zeiten und weitere Angaben ergänzt du später im Tab "
                        + "\"Job-Profile\".", "You can add fixed times and more details later in the tab "
                        + "“Job profiles”.")));
        neueBox.setPadding(new Insets(6, 0, 6, 8));
        neueBox.setStyle("-fx-border-color: -gruppe-aktuell-grund; -fx-border-width: 0 0 0 3;");
        datumBox = feld(Sprache.t("Datum", "Date"), datum);
        beginnBox = feld(Sprache.t("Beginn", "Start"), beginn);
        endeBox = feld(Sprache.t("Ende", "End"), ende);
        ortBox = feld(Sprache.t("Ort", "Location"), ort);
        statusBox = feld(Sprache.t("Status", "Status"), status);
        KalenderFormular.datumFeldEinrichten(fertigAm);
        KalenderFormular.datumFeldEinrichten(abgeschicktAm);
        KalenderFormular.datumFeldEinrichten(erhaltenAm);
        // Status-Daten liegen nie vor dem Tag des Einsatzes: frühere Tage sind grau; ein getipptes früheres Datum setzt der
        // Service beim Speichern auf den Einsatztag (mit HINWEIS).
        for (DatePicker feld : List.of(fertigAm, abgeschicktAm, erhaltenAm)) {
            feld.setDayCellFactory(p -> new javafx.scene.control.DateCell() {
                @Override
                public void updateItem(LocalDate tag, boolean leerZelle) {
                    super.updateItem(tag, leerZelle);
                    LocalDate einsatz = einsatzTag();
                    boolean aus = !leerZelle && tag != null && einsatz != null && tag.isBefore(einsatz);
                    setDisable(aus);
                    setStyle(aus ? "-fx-background-color: -token-hover; -fx-text-fill: -token-text-grau;" : "");
                    setTooltip(aus ? TooltipFabrik.geteilt(Sprache.t("Vor dem Tag des Einsatzes", "Before the day of the shift")) : null);
                }
            });
        }
        fertigBox = feld(Sprache.t("Fertig am", "Done on"), fertigAm);
        abgeschicktBox = feld(Sprache.t("Abgeschickt am", "Sent on"), abgeschicktAm);
        erhaltenBox = feld(Sprache.t("Erhalten am", "Received on"), erhaltenAm);
        statusDatenBox = new VBox(8, new HBox(10, fertigBox, abgeschicktBox), erhaltenBox);
        tageZeile = KalenderFormular.tageZeile(tage);
        wiederholKopf = new VBox(woechentlich);
        wiederholBox = new VBox(8, feld(Sprache.t("Wochentage", "Weekdays"), tageZeile),
                new HBox(10, feld(Sprache.t("Wiederholt von", "Repeats from"), wiederholtVon), feld(Sprache.t("bis", "to"), wiederholtBis)));
        wiederholBox.setPadding(new Insets(0, 0, 0, 8));

        // ----- Verhalten -----
        taetigkeit.valueProperty().addListener((o, alt, neu) -> taetigkeitGeaendert(neu));
        status.valueProperty().addListener((o, alt, neu) -> statusGewaehlt(neu));
        nName.textProperty().addListener((o, alt, neu) -> freigabeAktualisieren());
        nArbeitgeber.textProperty().addListener((o, alt, neu) -> freigabeAktualisieren());
        // "Beschäftigt seit" folgt dem Datum des Einsatzes, solange der Nutzer es nicht selbst ändert.
        datum.getEditor().textProperty().addListener((o, alt, neu) -> nSeitNachfuehren());
        nSeit.getEditor().textProperty().addListener((o, alt, neu) -> {
            if (!nSeitSynchron && !laedt) {
                nSeitFolgt = false;
            }
        });
        Formularbausteine.optional(nSeit, Sprache.t("Leer = Datum des ersten Einsatzes.", "Empty = date of the first shift."));
        umfangGruppe.selectedToggleProperty().addListener((o, alt, neu) -> umfangGeaendert(neu));
        woechentlich.selectedProperty().addListener((o, alt, neu) -> wiederholungUmgeschaltet(neu));
        datum.getEditor().textProperty().addListener((o, alt, neu) -> datumGeaendert());
        tageBegrenzen(datum);
        tageBegrenzen(wiederholtVon);
        tageBegrenzen(wiederholtBis);
        beginn.textProperty().addListener((o, alt, neu) -> freigabeAktualisieren());
        ende.textProperty().addListener((o, alt, neu) -> freigabeAktualisieren());
        for (ToggleButton knopf : tage) {
            knopf.selectedProperty().addListener((o, alt, neu) -> freigabeAktualisieren());
        }
        zuordnen.setOnAction(event -> zuordnenOeffnen());
        zuDenTaetigkeiten.setOnAction(event -> this.zuTaetigkeiten.run());
        Formularbausteine.sichtbar(zuDenTaetigkeiten, zuTaetigkeiten != null); // ohne Ziel (Bereich Arbeit aus) kein toter Link

        List<javafx.scene.Node> inhalt = new ArrayList<>();
        if (mitKopf) {
            inhalt.add(kopf);
        }
        inhalt.addAll(List.of(warnBox, umfangBox, taetigkeitBox, neueBox, feld(Sprache.t("Titel", "Title"), titel), datumBox,
                new HBox(10, beginnBox, endeBox), ortBox, statusBox, statusDatenBox, feld(Sprache.t("Kommentar", "Comment"), kommentar), wiederholKopf,
                wiederholBox, knopfBereich));
        getChildren().addAll(inhalt);
        // Das Warn-Band gehört zu einem Knoten, den sektionenAktualisieren() ein- und ausblendet.
        getProperties().put("warnBox", warnBox);
        // Von-Bis-Paare (VonBisFelder): Beginn/Ende, "Wiederholt von/bis" und die drei Daten der Status.
        VonBisFelder.zeitPaar(beginn, ende, Sprache.t("Beginn", "Start"), Sprache.t("Ende", "End"), () -> true, true); // P7: Nachtschicht erlaubt
        VonBisFelder.datumsPaar(wiederholtVon, wiederholtBis, Sprache.t("Wiederholt von", "Repeats from"), Sprache.t("Wiederholt bis", "Repeats until"), () -> true);
        VonBisFelder.statusPaar(fertigAm, abgeschicktAm, erhaltenAm);
        neu(null, service.heute());
    }

    // ---------- Modi ----------

    /**
     * Modus "Neu". {@code jobId} wählt eine Job-Profil vor (null = keine; gibt es noch keine Job-Profil, ist "Neue
     * Job-Profil" vorgewählt), {@code tag} ist das vorgeschlagene Datum.
     */
    void neu(Long jobId, LocalDate tag) {
        laedt = true;
        bearbeitet = null;
        kopf.setText(Sprache.t("Einsatz hinzufügen", "Add shift"));
        Wahl vorwahl = jobId == null ? (taetigkeit.getItems().size() <= 1 ? NEUE_TAETIGKEIT : null) : wahlFuer(jobId);
        taetigkeit.setValue(vorwahl);
        nName.setText("");
        nVerguetung.leeren();
        nArbeitgeber.setText("");
        KalenderFormular.datumSetzen(nSeit, tag); // vorbelegt mit dem Datum des Einsatzes (änderbar und löschbar)
        nSeitFolgt = true;
        titel.setText(""); // Der Titel ist optional und wird nicht mit dem Namen der Job-Profil vorbelegt.
        KalenderFormular.datumSetzen(datum, tag);
        beginn.setText("");
        ende.setText("");
        ort.setText("");
        kommentar.setText("");
        woechentlich.setSelected(false);
        tage.forEach(k -> k.setSelected(false));
        KalenderFormular.datumSetzen(wiederholtVon, tag);
        KalenderFormular.datumSetzen(wiederholtBis, null);
        umfangGruppe.selectToggle(nurDieser);
        laedt = false;
        zeitenVonTaetigkeitVorbelegen(taetigkeit.getValue());
        statusAktualisieren();
        statusFuellen(ArbeitStatus.GEPLANT);
        statusDatenSetzen(StatusDaten.LEER);
        knoepfeSetzen();
        sektionenAktualisieren();
        felderMerken();
        zustandMerken();
    }

    /** Lädt einen Einsatz zum Bearbeiten (die Werte des gewählten Tages, bei einer Serie "Nur diesen Einsatz"). */
    void bearbeiten(EinsatzDetail d) {
        laedt = true;
        bearbeitet = d;
        kopf.setText(Sprache.t("Einsatz bearbeiten", "Edit shift"));
        taetigkeit.setValue(d.jobId() == null ? null : wahlFuer(d.jobId()));
        nName.setText("");
        nVerguetung.leeren();
        nArbeitgeber.setText("");
        nSeitFolgt = false;
        KalenderFormular.datumSetzen(nSeit, null);
        KalenderFormular.datumSetzen(datum, d.datum());
        woechentlich.setSelected(d.serie());
        Set<DayOfWeek> gewaehlt = d.wochentage() == null ? Set.of() : d.wochentage();
        tage.forEach(k -> k.setSelected(gewaehlt.contains((DayOfWeek) k.getUserData())));
        KalenderFormular.datumSetzen(wiederholtVon, d.wiederholtVon());
        KalenderFormular.datumSetzen(wiederholtBis, d.wiederholtBis());
        umfangGruppe.selectToggle(nurDieser);
        felderLaden(false);
        statusFuellenNachTag(d.status() == null ? ArbeitStatus.GEPLANT : d.status());
        statusDatenSetzen(d.statusDaten() == null ? StatusDaten.LEER : d.statusDaten());
        laedt = false;
        knoepfeSetzen();
        sektionenAktualisieren();
        felderMerken();
        zustandMerken();
    }

    /** Titel bis Kommentar: die Werte des Tages ({@code serie} false) oder der Serie ({@code serie} true). */
    private void felderLaden(boolean serie) {
        EinsatzDetail d = bearbeitet;
        titel.setText(text(serie ? d.serieTitel() : d.titel()));
        beginn.setText(zeit(serie ? d.serieBeginn() : d.beginn()));
        ende.setText(zeit(serie ? d.serieEnde() : d.ende()));
        ort.setText(text(serie ? d.serieOrt() : d.ort()));
        kommentar.setText(text(serie ? d.serieKommentar() : d.kommentar()));
    }

    private static String text(String wert) {
        return wert == null ? "" : wert;
    }

    private static String zeit(LocalTime wert) {
        return wert == null ? "" : Datumsformat.uhrzeit(wert);
    }

    /** Id des bearbeiteten Eintrags; null im Modus "Neu". */
    @Override
    public Long bearbeiteteEintragId() {
        return bearbeitet == null ? null : bearbeitet.eintragId();
    }

    private Wahl wahlFuer(Long jobId) {
        return taetigkeit.getItems().stream().filter(w -> !w.neu() && Objects.equals(w.id(), jobId)).findFirst()
                .orElse(null);
    }

    /** Alle Job-Profile der Auswahl neu setzen (nach Änderungen auf der Seite "Job-Profile"); die Wahl bleibt. */
    @Override
    public void jobsSetzen(List<JobZeile> jobs) {
        Wahl alt = taetigkeit.getValue();
        Long id = alt == null || alt.neu() ? null : alt.id();
        laedt = true;
        taetigkeitenSetzenOhneWahl(jobs);
        taetigkeit.setValue(alt != null && alt.neu() ? NEUE_TAETIGKEIT : id == null ? null : wahlFuer(id));
        laedt = false;
        sektionenAktualisieren();
    }

    /** Füllt die Auswahl: "Neues Job-Profil" zuerst, dann die Job-Profile (aktive zuerst, beendete am Ende). */
    private void taetigkeitenSetzenOhneWahl(List<JobZeile> jobs) {
        List<Wahl> liste = new ArrayList<>();
        liste.add(NEUE_TAETIGKEIT);
        jobs.stream().filter(JobZeile::aktiv).forEach(j -> liste.add(new Wahl(j.id(), j.name(), j, false)));
        jobs.stream().filter(j -> !j.aktiv()).forEach(j -> liste.add(new Wahl(j.id(), j.name(), j, false)));
        taetigkeit.getItems().setAll(liste);
    }

    private void knoepfeSetzen() {
        HBox knoepfe = Formularbausteine.formularKnoepfe(bearbeitet == null ? Sprache.t("Speichern", "Save") : Sprache.t("Aktualisieren", "Update"),
                this::speichern, beiAbbrechen, bearbeitet == null ? null : this::loeschen, Sprache.t("Einsatz löschen", "Delete shift"), null);
        speichernKnopf = (Formularbausteine.GrundKnopf) knoepfe.getChildren().get(0);
        knopfBereich.getChildren().setAll(knoepfe);
        freigabeAktualisieren();
    }

    // ---------- Verhalten der Felder ----------

    @Override
    public javafx.scene.Node knoten() {
        return this;
    }

    private boolean serieBearbeiten() {
        return bearbeitet != null && bearbeitet.serie();
    }

    /** "Nur diesen Einsatz" gewählt (Standard) bei einem Einsatz einer Serie? */
    private boolean nurDieserTag() {
        return serieBearbeiten() && umfangGruppe.getSelectedToggle() != alleSerie;
    }

    private Umfang umfang() {
        return nurDieserTag() ? Umfang.NUR_DIESER : Umfang.SERIE;
    }

    private boolean neueTaetigkeitGewaehlt() {
        Wahl w = taetigkeit.getValue();
        return w != null && w.neu();
    }

    /** Beim Wechsel der Job-Profil: feste Zeiten vorbelegen (nur leere Felder), Statusauswahl anpassen. */
    private void taetigkeitGeaendert(Wahl neu) {
        if (laedt) {
            return;
        }
        zeitenVonTaetigkeitVorbelegen(neu);
        sektionenAktualisieren();
        statusAktualisieren();
    }

    /** Wochentage, Beginn, Ende und Ort der Job-Profil, aber nur in Felder, die noch leer sind. */
    private void zeitenVonTaetigkeitVorbelegen(Wahl wahl) {
        if (wahl == null || wahl.job() == null) {
            return;
        }
        var e = wahl.job().eingabe();
        boolean keineTage = tage.stream().noneMatch(ToggleButton::isSelected);
        if (keineTage && e.festeTage() != null && !e.festeTage().isEmpty()) {
            tage.forEach(k -> k.setSelected(e.festeTage().contains((DayOfWeek) k.getUserData())));
        }
        if (leer(beginn) && e.zeitVon() != null) {
            beginn.setText(Datumsformat.uhrzeit(e.zeitVon()));
        }
        if (leer(ende) && e.zeitBis() != null) {
            ende.setText(Datumsformat.uhrzeit(e.zeitBis()));
        }
        if (leer(ort) && e.ort() != null) {
            ort.setText(e.ort());
        }
    }

    private static boolean leer(TextField feld) {
        return feld.getText() == null || feld.getText().isBlank();
    }

    /** Link "Job-Profil zuordnen": öffnet die Auswahl bzw. klappt "Neues Job-Profil" auf, wenn es noch keine gibt. */
    private void zuordnenOeffnen() {
        if (taetigkeit.getItems().size() <= 1) {
            taetigkeit.setValue(NEUE_TAETIGKEIT);
            nName.requestFocus();
        } else {
            taetigkeit.requestFocus();
            taetigkeit.show();
        }
    }

    /** Wechsel zwischen "Nur diesen Einsatz" und "Alle Einsätze der Serie". */
    private void umfangGeaendert(Toggle neu) {
        if (neu == null) {
            // Eine Wahl bleibt immer gewählt.
            laedt = true;
            umfangGruppe.selectToggle(nurDieser);
            laedt = false;
            return;
        }
        if (laedt || !serieBearbeiten()) {
            return;
        }
        // Hat der Nutzer die fünf Felder noch nicht angefasst, zeigen sie die Werte der neuen Wahl; sonst bleiben seine
        // Eingaben stehen (nichts geht verloren). Das bloße Umschalten zählt nicht als Änderung.
        boolean sauber = !hatAenderungen();
        if (felderStand().equals(felderBasis)) {
            laedt = true;
            felderLaden(neu == alleSerie);
            laedt = false;
            felderMerken();
        }
        // Eine Serie bleibt eine Serie; bei "Alle Einsätze" klappt die Wiederholung automatisch auf.
        laedt = true;
        woechentlich.setSelected(true);
        laedt = false;
        sektionenAktualisieren();
        if (sauber) {
            zustandMerken();
        }
    }

    private void wiederholungUmgeschaltet(boolean serie) {
        if (!laedt && serie) {
            // Neue Wiederholung: den Wochentag des Datums vorwählen, wenn noch keiner gewählt ist.
            try {
                LocalDate tag = Datumsformat.datumLesen(datum.getEditor().getText());
                if (tag != null && tage.stream().noneMatch(ToggleButton::isSelected)) {
                    tage.get(tag.getDayOfWeek().getValue() - 1).setSelected(true);
                }
                if (tag != null && wiederholtVon.getEditor().getText().isBlank()) {
                    KalenderFormular.datumSetzen(wiederholtVon, tag);
                }
            } catch (IllegalArgumentException ignoriert) {
                // ungültiges Datum: beim Speichern meldet es der Service
            }
        }
        sektionenAktualisieren();
        statusAktualisieren();
    }

    /** Beim Hinzufügen: Ist noch kein Job-Profil gewählt? (Ein bestehender Einsatz hat sein Datum schon.) */
    private boolean ohneJobProfil() {
        return bearbeitet == null && taetigkeit.getValue() == null;
    }

    /** Die Vergütung des gewählten oder neuen Job-Profils; null ohne Job-Profil. */
    private Verguetung gewaehlteVerguetung() {
        Wahl w = taetigkeit.getValue();
        if (w == null) {
            return null;
        }
        return w.neu() ? nVerguetung.verguetung() : w.job() == null ? null : w.job().verguetung();
    }

    /** Die Vergütung des neuen Job-Profils hat sich geändert: Pflichtfelder prüfen und das Statusmenü anpassen. */
    private void verguetungGeaendert() {
        freigabeAktualisieren();
        if (statusBox != null && !laedt) {
            statusAktualisieren();
        }
    }

    /** Grenzen des Datumspickers: Beschäftigt seit / bis des gewählten Job-Profils (null = keine Einschränkung). */
    private LocalDate grenzeSeit() {
        Wahl w = taetigkeit.getValue();
        return w == null || w.job() == null ? null : w.job().seit();
    }

    private LocalDate grenzeBis() {
        Wahl w = taetigkeit.getValue();
        return w == null || w.job() == null ? null : w.job().bis();
    }

    /** Tage vor "Beschäftigt seit" und nach "Beschäftigt bis" sind im Picker grau und nicht wählbar. */
    private void tageBegrenzen(DatePicker picker) {
        picker.setDayCellFactory(p -> new javafx.scene.control.DateCell() {
            @Override
            public void updateItem(LocalDate tag, boolean leerZelle) {
                super.updateItem(tag, leerZelle);
                boolean aus = !leerZelle && tag != null && !EinsatzDatum.waehlbar(tag, grenzeSeit(), grenzeBis());
                setDisable(aus);
                setStyle(aus ? "-fx-background-color: -token-hover; -fx-text-fill: -token-text-grau;" : "");
                setTooltip(aus ? TooltipFabrik.neu(
                        EinsatzDatum.graueTagHinweis(tag, grenzeSeit(), grenzeBis())) : null);
            }
        });
    }

    private void datumGeaendert() {
        if (!laedt) {
            statusAktualisieren();
        }
        freigabeAktualisieren();
    }

    /** Blendet Bereiche ein und aus und sperrt Felder mit Grund (Tooltip am Wrapper). */
    private void sektionenAktualisieren() {
        boolean nur = nurDieserTag();
        sichtbar((VBox) getProperties().get("warnBox"), bearbeitet != null && bearbeitet.jobId() == null);
        sichtbar(umfangBox, serieBearbeiten());
        umfangHinweis.setText(nur
                ? (Sprache.englisch() ? "Applies to this day only (" + Datumsformat.datum(bearbeitet.datum()) + "). The series stays."
                        : "Gilt nur für diesen Tag (" + Datumsformat.datum(bearbeitet.datum()) + "). Die Serie bleibt.")
                : Sprache.t("Gilt für alle Einsätze der Serie. Ausnahmen einzelner Tage bleiben erhalten.",
                        "Applies to all shifts in the series. Exceptions for single days are kept."));
        sichtbar(neueBox, neueTaetigkeitGewaehlt());
        sichtbar(statusBox, bearbeitet != null);
        statusDatenAnzeigen();
        // Wiederholung: eingeklappt, bis der Haken gesetzt ist; bei "Nur diesen Einsatz" bleibt sie zu.
        sichtbar(wiederholBox, woechentlich.isSelected() && !nur);
        Formularbausteine.sperrGrund(wiederholKopf, woechentlich, nur ? SERIEN_GRUND : null);
        // Job-Profil: bei "Nur diesen Einsatz" gesperrt; ein Altbestand ohne Job-Profil darf sie bekommen.
        boolean ohneTaetigkeit = bearbeitet != null && bearbeitet.jobId() == null;
        Formularbausteine.sperrGrund(taetigkeitBox, taetigkeit, nur && !ohneTaetigkeit ? SERIEN_GRUND : null);
        // Bei "Nur diesen Einsatz" ist das Datum frei: Ein anderes Datum verschiebt nur diesen Einsatz, die Serie bleibt.
        // Neue Einsätze: erst das Job-Profil, dann Datum, dann Beginn, Ende und Ort (wie im Versuch-Formular).
        String datumGrund = ohneJobProfil() ? EinsatzDatum.gesperrtGrund(false)
                : !nur && woechentlich.isSelected() ? WIEDERHOLUNG_GRUND : null;
        Formularbausteine.sperrGrund(datumBox, datum, datumGrund);
        datum.setTooltip(nur ? TooltipFabrik.neu(
                de.studienplaner.service.SerienBegriffe.verschiebenHinweis(de.studienplaner.model.KalenderArt.ARBEIT)) : null);
        freigabeAktualisieren();
    }

    private void statusFuellen(ArbeitStatus wert) {
        statusAktualisieren();
        statusIntern = true;
        status.setValue(status.getItems().contains(wert) ? wert : ArbeitStatus.GEPLANT);
        statusIntern = false;
    }

    private void statusFuellenNachTag(ArbeitStatus wert) {
        LocalDate tag = bearbeitet == null ? null : bearbeitet.datum();
        List<ArbeitStatus> erlaubt = tag == null ? werteOhneTag() : service.erlaubteStatus(gewaehlteVerguetung(), tag);
        statusIntern = true;
        status.getItems().setAll(erlaubt);
        status.setValue(erlaubt.contains(wert) ? wert : ArbeitStatus.GEPLANT);
        statusIntern = false;
        statusSperren();
    }

    // ---------- Datumsangaben der Status ----------

    private void statusDatenSetzen(StatusDaten daten) {
        KalenderFormular.datumSetzen(fertigAm, daten.fertigAm());
        KalenderFormular.datumSetzen(abgeschicktAm, daten.abgeschicktAm());
        KalenderFormular.datumSetzen(erhaltenAm, daten.erhaltenAm());
        statusDatenAnzeigen();
    }

    /** "Fertig am" ab Fertig, "Abgeschickt am" ab Abgeschickt, "Erhalten am" bei Erhalten (nicht bei Gehalt-Monaten). */
    private void statusDatenAnzeigen() {
        // Die drei Felder stehen immer da, solange der Status gezeigt wird (nur beim Bearbeiten). Welche frei sind, sagt
        // StatusDatenFreigabe; gesperrte sind ausgegraut, nicht anklickbar und tragen den Grund als Tooltip am Wrapper.
        // Bei Gehalt gibt es für Einsätze nur Fertig ohne Daten (Abgeschickt und Erhalten gehören zur Monatszeile).
        sichtbar(statusDatenBox, bearbeitet != null && gewaehlteVerguetung() != Verguetung.GEHALT);
        ArbeitStatus s = status.getValue();
        boolean statusGesperrt = status.isDisable(); // Gehalt-Job-Profil: der Status gilt für den ganzen Monat
        datumSperren(fertigBox, fertigAm, s, StatusDatenFreigabe.Feld.FERTIG, statusGesperrt);
        datumSperren(abgeschicktBox, abgeschicktAm, s, StatusDatenFreigabe.Feld.ABGESCHICKT, statusGesperrt);
        datumSperren(erhaltenBox, erhaltenAm, s, StatusDatenFreigabe.Feld.ERHALTEN, statusGesperrt);
    }

    private static void datumSperren(javafx.scene.Node wrapper, DatePicker feld, ArbeitStatus s,
                                     StatusDatenFreigabe.Feld art, boolean statusGesperrt) {
        String grund = statusGesperrt ? StatusDatenFreigabe.GEHALT_GRUND : StatusDatenFreigabe.grund(s, art);
        Formularbausteine.sperrGrund(wrapper, feld, grund);
    }

    /**
     * Wechsel des Status durch den Nutzer: Der neue Status bekommt heute als Datum (wenn noch keins da ist), die Daten
     * späterer Status werden geleert (wie beim Zurücksetzen im Service).
     */
    private void statusGewaehlt(ArbeitStatus neu) {
        if (laedt || statusIntern || neu == null) {
            return;
        }
        StatusDaten aktuell;
        try {
            aktuell = statusDatenLesen();
        } catch (IllegalArgumentException ungueltig) {
            aktuell = StatusDaten.LEER;
        }
        statusDatenSetzen(StatusDaten.nachWechsel(aktuell, neu, service.heute()));
    }

    /** Liest die drei Daten streng (ein Datum, das es nicht gibt, ist ein FEHLER); der Service prüft die Regeln. */
    private StatusDaten statusDatenLesen() {
        return new StatusDaten(Datumsformat.datumLesen(fertigAm.getEditor().getText()),
                Datumsformat.datumLesen(abgeschicktAm.getEditor().getText()),
                Datumsformat.datumLesen(erhaltenAm.getEditor().getText()));
    }

    /**
     * Die Auswahl "Status" zeigt nur erlaubte Werte (Zukunft nur "Geplant" und "Ausgefallen"). Sie gilt immer nur für
     * einen einzelnen Einsatz; bei Gehalt-Job-Profile liegt der Status am Monat (gesperrt).
     */
    private void statusAktualisieren() {
        ArbeitStatus alt = status.getValue();
        LocalDate tag = einsatzTag();
        List<ArbeitStatus> erlaubt = tag == null ? werteOhneTag() : service.erlaubteStatus(gewaehlteVerguetung(), tag);
        statusIntern = true;
        status.getItems().setAll(erlaubt);
        status.setValue(alt != null && erlaubt.contains(alt) ? alt : ArbeitStatus.GEPLANT);
        statusIntern = false;
        statusSperren();
    }

    /** Die Werte des Statusmenüs ohne bekannten Tag: je nach Vergütung (Gehalt: Geplant, Fertig, Krank, Ausgefallen). */
    private List<ArbeitStatus> werteOhneTag() {
        return StatusRegeln.alle(StatusRegeln.Ebene.einsatz(gewaehlteVerguetung()));
    }

    private void statusSperren() {
        statusDatenAnzeigen();
    }

    /**
     * Der Tag des Einsatzes, auf den sich Status und Status-Daten beziehen: bei "Nur diesen Einsatz" das Datum im Feld (verschoben
     * in die Zukunft: nur Geplant und Ausgefallen), bei einer ganzen Serie der gewählte Tag, sonst das Datum im Feld.
     */
    private LocalDate einsatzTag() {
        LocalDate gewaehlt = nurDieserTag() ? tagOderNull() : null;
        return gewaehlt != null ? gewaehlt : bearbeitet != null && serieBearbeiten() ? bearbeitet.datum() : tagOderNull();
    }

    private LocalDate tagOderNull() {
        try {
            return Datumsformat.datumLesen(datum.getEditor().getText());
        } catch (IllegalArgumentException fehler) {
            return null;
        }
    }

    /** Beginn, Ende und Ort sind erst frei, wenn der Einsatz einen Tag hat; Speichern nennt sonst den Grund. */
    private void freigabeAktualisieren() {
        // Beim Bauen des Formulars können Rückrufe von Teilbausteinen kommen, bevor alle Felder da sind: dann nichts tun.
        if (woechentlich == null || tage == null || beginnBox == null || endeBox == null || ortBox == null
                || taetigkeit == null) {
            return;
        }
        boolean hatTag = nurDieserTag() || (woechentlich.isSelected() ? tage.stream().anyMatch(ToggleButton::isSelected)
                : tagOderNull() != null);
        String grund = ohneJobProfil() ? EinsatzDatum.gesperrtGrund(false)
                : hatTag ? null : woechentlich.isSelected()
                ? Sprache.t("Wähle zuerst mindestens einen Wochentag.", "First choose at least one weekday.")
                : Sprache.t("Wähle zuerst ein Datum.", "First choose a date.");
        Formularbausteine.sperrGrund(beginnBox, beginn, grund);
        Formularbausteine.sperrGrund(endeBox, ende, grund);
        Formularbausteine.sperrGrund(ortBox, ort, grund);
        if (speichernKnopf == null) {
            return;
        }
        FehlerKonzept.anwenden(fehlerFelder(), fehler(), speichernKnopf);
    }

    /**
     * Was zum Speichern fehlt, in der Reihenfolge des Formulars (Feld und Satz für die Blase): Job-Profil (oder die Pflichtfelder des neuen),
     * Tag, Beginn und Ende. Beginn und Ende sind erst frei, wenn der Einsatz einen Tag hat, und stehen vorher nicht in der Liste.
     */
    private List<Sprechblase.Ziel> fehler() {
        List<Sprechblase.Ziel> ziele = new java.util.ArrayList<>();
        boolean altbestandOhne = bearbeitet != null && bearbeitet.jobId() == null;
        if (taetigkeit.getValue() == null && !altbestandOhne) {
            ziele.add(new Sprechblase.Ziel(taetigkeit, FehlerText.JOB_WAEHLEN));
        } else if (neueTaetigkeitGewaehlt()) {
            ziele.addAll(nVerguetung.fehlerZiele(nName, nArbeitgeber));
        }
        boolean hatTag = nurDieserTag() || (woechentlich.isSelected() ? tage.stream().anyMatch(ToggleButton::isSelected)
                : tagOderNull() != null);
        if (!hatTag) {
            if (woechentlich.isSelected()) {
                ziele.add(new Sprechblase.Ziel(tageZeile, FehlerText.EINSATZ_WOCHENTAG));
            } else {
                ziele.add(new Sprechblase.Ziel(datum, FehlerText.EINSATZ_DATUM));
            }
        } else {
            if (leer(beginn)) {
                ziele.add(new Sprechblase.Ziel(beginn, FehlerText.EINSATZ_BEGINN));
            }
            if (leer(ende)) {
                ziele.add(new Sprechblase.Ziel(ende, FehlerText.EINSATZ_ENDE));
            }
        }
        return ziele;
    }

    private List<javafx.scene.Node> fehlerFelder() {
        List<javafx.scene.Node> felder = new java.util.ArrayList<>(List.of(taetigkeit, tageZeile, datum, beginn, ende));
        felder.addAll(nVerguetung.fehlerFelder(nName, nArbeitgeber));
        return felder;
    }

    // ---------- Änderungen ----------

    private String felderStand() {
        return titel.getText() + "|" + beginn.getText() + "|" + ende.getText() + "|" + ort.getText() + "|"
                + kommentar.getText();
    }

    private void felderMerken() {
        felderBasis = felderStand();
    }

    private String zustand() {
        Wahl w = taetigkeit.getValue();
        StringBuilder sb = new StringBuilder();
        sb.append(w == null ? "" : w.neu() ? "neu" : w.id()).append('|').append(felderStand()).append('|')
                .append(datum.getEditor().getText()).append('|').append(woechentlich.isSelected()).append('|');
        tage.forEach(k -> sb.append(k.isSelected() ? '1' : '0'));
        sb.append('|').append(wiederholtVon.getEditor().getText()).append('|')
                .append(wiederholtBis.getEditor().getText()).append('|').append(status.getValue()).append('|')
                .append(fertigAm.getEditor().getText()).append('|').append(abgeschicktAm.getEditor().getText())
                .append('|').append(erhaltenAm.getEditor().getText());
        if (neueTaetigkeitGewaehlt()) {
            sb.append('|').append(nName.getText()).append('|').append(nVerguetung.zustand()).append('|')
                    .append(nSeit.getEditor().getText()).append('|').append(nArbeitgeber.getText());
        }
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

    // ---------- Speichern und Löschen ----------

    private TerminEingabe eingabeLesen() {
        Wahl wahl = taetigkeit.getValue();
        Long jobId = wahl == null || wahl.neu() ? null : wahl.id();
        LocalTime von = Datumsformat.uhrzeitOptional(beginn.getText());
        LocalTime bis = Datumsformat.uhrzeitOptional(ende.getText());
        if (nurDieserTag()) {
            // Nur diese Felder gelten für den Tag; das Datum verschiebt nur diesen Einsatz, die Wiederholung bleibt, wie sie ist.
            return new TerminEingabe(jobId, titel.getText(), Datumsformat.datumLesen(datum.getEditor().getText()), von, bis,
                    ort.getText(), true,
                    bearbeitet.wochentage(), bearbeitet.wiederholtVon(), bearbeitet.wiederholtBis(),
                    kommentar.getText());
        }
        Set<DayOfWeek> gewaehlt = EnumSet.noneOf(DayOfWeek.class);
        tage.stream().filter(ToggleButton::isSelected).forEach(k -> gewaehlt.add((DayOfWeek) k.getUserData()));
        return new TerminEingabe(jobId, titel.getText(), Datumsformat.datumLesen(datum.getEditor().getText()), von, bis,
                ort.getText(), woechentlich.isSelected(), gewaehlt,
                Datumsformat.datumLesen(wiederholtVon.getEditor().getText()),
                Datumsformat.datumLesen(wiederholtBis.getEditor().getText()), kommentar.getText());
    }

    /** Das Datum des Einsatzes wird (bis der Nutzer es ändert) auch als "Beschäftigt seit" des neuen Job-Profils vorbelegt. */
    private void nSeitNachfuehren() {
        if (nSeitFolgt && !laedt) {
            nSeitSynchron = true;
            try {
                KalenderFormular.datumSetzen(nSeit, VonBisFelder.datum(datum));
            } finally {
                nSeitSynchron = false;
            }
        }
    }

    private NeueTaetigkeit neueTaetigkeitLesen() {
        if (!neueTaetigkeitGewaehlt()) {
            return null;
        }
        boolean gehalt = nVerguetung.verguetung() == Verguetung.GEHALT;
        return new NeueTaetigkeit(nName.getText(), nVerguetung.verguetung(),
                gehalt ? nVerguetung.gehalt() : nVerguetung.lohn(), nVerguetung.einheitMinuten(),
                Datumsformat.datumLesen(nSeit.getEditor().getText()), nArbeitgeber.getText(), nVerguetung.gehaltsart(),
                nVerguetung.vereinbarteStunden());
    }

    private void datenMarkieren(boolean setzen) {
        for (DatePicker feld : List.of(datum, wiederholtVon, wiederholtBis, nSeit, fertigAm, abgeschicktAm,
                erhaltenAm)) {
            FehlerZelle.setzen(feld, false);
            if (setzen && feld.isVisible()) {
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
        if (FehlerKonzept.zeigen(fehler(), speichernKnopf)) {
            return false;
        }
        try {
            TerminEingabe eingabe = eingabeLesen();
            NeueTaetigkeit neueTaetigkeit = neueTaetigkeitLesen();
            String name = eingabe.titel() != null && !eingabe.titel().isBlank() ? eingabe.titel().strip()
                    : wahlName(neueTaetigkeit);
            if (bearbeitet == null) {
                service.einsatzAnlegen(studiengangId, eingabe, neueTaetigkeit);
                nachSpeichern.accept(neueTaetigkeit != null ? Sprache.t("Job-Profil und Einsatz gespeichert.", "Job profile and shift saved.")
                        : Sprache.englisch() ? "Shift '" + name + "' added." : "Einsatz '" + name + "' angelegt.");
                return true;
            }
            ArbeitStatus gewaehlt = status.getValue();
            boolean statusAenderbar = !status.isDisable();
            // Bei einer Serie bleibt das Vorkommen das gewählte; bei einem einzelnen Einsatz gilt das (neue) Datum.
            LocalDate vorkommen = woechentlich.isSelected() ? bearbeitet.ursprung() : eingabe.datum();
            // Der Status gilt für genau dieses Vorkommen und wird nur gesetzt, wenn der Nutzer ihn geändert hat. Eintrag und
            // Status werden in EINER Transaktion gespeichert; ändert sich nur das Datum, passt der Service den Status an.
            ArbeitStatus vorher = bearbeitet.status();
            StatusDaten vorherDaten = bearbeitet.statusDaten() == null ? StatusDaten.LEER : bearbeitet.statusDaten();
            StatusDaten gewDaten = statusDatenAnzeigenGelesen(gewaehlt);
            boolean statusGeaendert = statusAenderbar && vorkommen != null && gewaehlt != null
                    && (gewaehlt != vorher || !gewDaten.equals(StatusDaten.bereinigen(vorherDaten, vorher)));
            List<String> hinweise = service.einsatzSpeichern(bearbeitet.eintragId(), bearbeitet.ursprung(), umfang(),
                    eingabe, neueTaetigkeit, statusGeaendert ? vorkommen : null, statusGeaendert ? gewaehlt : null, gewDaten);
            String text = Sprache.englisch() ? "Shift '" + name + "' changed." : "Einsatz '" + name + "' geändert.";
            nachSpeichern.accept(text);
            if (!hinweise.isEmpty()) {
                Statusband.zeigen(MeldungBox.Typ.HINWEIS, text + " " + String.join(" ", hinweise));
            }
            return true;
        } catch (IllegalArgumentException fehler) {
            if (Datumsformat.DATUM_UNGUELTIG.equals(fehler.getMessage())) {
                datenMarkieren(true);
                FehlerKonzept.datumFehler(List.of(datum, wiederholtVon, wiederholtBis, nSeit, fertigAm, abgeschicktAm, erhaltenAm),
                        fehler.getMessage(), knopfBereich);
            } else {
                FehlerKonzept.amKnopf(fehler.getMessage(), knopfBereich);
            }
            return false;
        }
    }

    /** Die Daten des gewählten Status (sichtbare Felder); bei Geplant und Ausgefallen keine. */
    private StatusDaten statusDatenAnzeigenGelesen(ArbeitStatus gewaehlt) {
        if (gewaehlt == null) {
            return StatusDaten.LEER;
        }
        return StatusDaten.bereinigen(statusDatenLesen(), gewaehlt);
    }

    /** Name für Meldungen, wenn kein eigener Titel da ist: die gewählte oder neue Job-Profil. */
    private String wahlName(NeueTaetigkeit neue) {
        Wahl w = taetigkeit.getValue();
        if (neue != null) {
            return neue.name() == null ? Sprache.t("Einsatz", "Shift") : neue.name().strip();
        }
        return w == null || w.job() == null ? Sprache.t("Arbeit", "Work") : w.name();
    }

    /** ✕ im Formular: wie das ✕ der Tabelle (bei einer Serie mit der Wahl "Nur diesen Einsatz" / "Ganze Serie"). */
    private void loeschen() {
        if (bearbeitet == null) {
            return;
        }
        String name = !text(bearbeitet.titel()).isBlank() ? bearbeitet.titel() : wahlName(null);
        try {
            String text = EinsatzLoeschen.fragenUndLoeschen(service, bearbeitet.eintragId(), bearbeitet.ursprung(), name,
                    bearbeitet.serie());
            if (text != null) {
                nachSpeichern.accept(text);
            }
        } catch (IllegalArgumentException fehler) {
            FehlerKonzept.amKnopf(fehler.getMessage(), knopfBereich);
        }
    }
}
