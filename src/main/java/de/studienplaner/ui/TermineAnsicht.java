package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.JobFilter;
import de.studienplaner.service.JobService;
import de.studienplaner.service.JobService.JobZeile;
import de.studienplaner.service.JobService.EinsatzDetail;
import de.studienplaner.service.JobService.TerminEingabe;
import de.studienplaner.service.JobService.TerminZeile;
import de.studienplaner.service.JobService.Umfang;
import de.studienplaner.service.GruppenKopfKlick;
import de.studienplaner.service.KalenderNavigation;
import de.studienplaner.service.LohnAbgleich;
import de.studienplaner.service.StatusDaten;
import de.studienplaner.service.StandardDatum;
import de.studienplaner.service.TitelZusatz;
import de.studienplaner.service.ZeilenFolge;
import de.studienplaner.service.Stundenkonto;
import de.studienplaner.service.VormonatsOffen;
import de.studienplaner.service.StatusRegeln;
import de.studienplaner.service.StatusText;
import de.studienplaner.service.WarnFeld;
import de.studienplaner.service.Warnung;
import de.studienplaner.ui.Formularbausteine.TabellenAktion;
import javafx.application.Platform;
import javafx.scene.Cursor;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static de.studienplaner.ui.Formularbausteine.spalte;

/**
 * Die Ansicht "Einsätze" des Arbeits: die Vorkommen eines Monats als Tabelle (⚠, Status, Titel, Job-Profil, Datum, Zeit,
 * Stunden, Verdienst, Ort, Aktionen) und rechts das feste Feld (320 px) mit der Monatsstatistik oder dem Einsatz-Formular.
 * Gibt es noch offene Lohn-Einsätze aus früheren Monaten, stehen sie oberhalb des gewählten Monats in Gruppen mit Kopfzeilen
 * ("September 2026 · noch offen"); die Kopfzeilen haben keine Aktionen und sind nicht wählbar.
 * Bei Gehalt-Jobs steht oberhalb der Termine pro Monat eine hervorgehobene Zeile "Gehalt <Monat Jahr>" mit Betrag und
 * Statussymbol. Die Seite gehört zur Familie "Formular teilt Platz mit Statistik" (wie die Klausurübersicht): Das
 * Bearbeiten hängt an der Auswahl, bei ungespeicherten Änderungen kommt die Rückfrage "Änderungen speichern?".
 * <p>
 * Die Ansicht kennt nur Datenzeilen und ruft nur den JobService auf; Stunden, Verdienst, Warnungen und Statistik
 * kommen vom Service.
 */
final class TermineAnsicht extends HBox {

    /** Eintrag der Filterauswahl "Job". */
    private record FilterWahl(JobFilter filter, String text) {
    }

    private final JobService service;
    private final Long studiengangId;

    private final TableView<TerminZeile> tabelle = new TableView<>();
    private final KalenderKopf kopf;
    private final ComboBox<FilterWahl> filterAuswahl = new ComboBox<>();
    private final TrackerRechts rechts = new TrackerRechts();

    private YearMonth monat;
    private FilterWahl filter = new FilterWahl(JobFilter.ALLE, Sprache.t("Alle", "All"));
    private List<JobZeile> jobs = List.of();
    // Das offene Formular (Bearbeiten oder Neu), sonst null; bearbeitetSchluessel ist null im Neu-Modus.
    private TrackerFormular formular;
    private String bearbeitetSchluessel;
    private final Runnable zuTaetigkeiten;
    // Spalten, die der Nutzer sortieren darf; mit Monatsgruppen ist das Sortieren aus (es würde die Gruppen zerreißen).
    private final List<TableColumn<TerminZeile, ?>> sortierbar = new ArrayList<>();
    // true, solange das Programm selbst die Auswahl der Tabelle oder des Filters ändert (die Listener tun dann nichts).
    private boolean ignoriere;

    /** @param zuTaetigkeiten wechselt in den Tab "Job-Profile" (Link im Einsatz-Formular) */
    TermineAnsicht(JobService service, Long studiengangId, Runnable zuTaetigkeiten) {
        super(10);
        this.service = service;
        this.studiengangId = studiengangId;
        this.zuTaetigkeiten = zuTaetigkeiten;
        this.monat = YearMonth.from(service.heute());

        kopf = new KalenderKopf(this::zuHeute, this::schritt, this::springen);
        tabelleEinrichten();
        filterEinrichten();
        Button neu = new Button(AnsichtText.EINSATZ_HINZUFUEGEN);
        neu.setOnAction(event -> neuerTermin(null));
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        Button pdf = new Button(de.studienplaner.service.ArbeitsstundenText.KNOPF);
        pdf.setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.ArbeitsstundenText.KNOPF_TIPP));
        pdf.setOnAction(event -> ArbeitsstundenDialog.zeigen(pdf, service, studiengangId));
        HBox filterZeile = new HBox(8, new Label(AnsichtText.JOB_PROFIL), filterAuswahl, abstand, pdf, neu);
        filterZeile.setAlignment(Pos.CENTER_LEFT);

        VBox.setVgrow(tabelle, Priority.ALWAYS);
        HBox tipp = InfoHinweis.tippZeile(Sprache.t("Tipp: Doppelklick auf Titel, Datum, Zeit oder Ort ändert den Wert direkt. "
                + "Ein Klick auf das Status-Symbol ändert den Status. Klick auf eine Monatsüberschrift wechselt zu diesem Monat.",
                "Tip: double-click a title, date, time or place to change the value directly. "
                + "Clicking the status symbol changes the status. Clicking a month heading switches to that month."));
        // Zweiter Tipp direkt darunter (gleiche Komponente, kleiner Abstand): wie der Status der Monatszeile entsteht
        HBox tippMonat = InfoHinweis.tippZeile(Sprache.t("Monatszeile: Bei Lohn ergibt sich der Status aus den einzelnen Einsätzen. "
                + "Bei Gehalt setzt du ihn selbst, weil das Geld einmal im Monat kommt.",
                "Month row: for wages the status follows from the individual shifts. "
                + "For a salary you set it yourself, because the money arrives once a month."));
        VBox tipps = new VBox(2, tipp, tippMonat);
        VBox links = new VBox(10, kopf, filterZeile, tabelle, tipps);
        HBox.setHgrow(links, Priority.ALWAYS);
        getChildren().addAll(links, rechts);

        tabelle.getSelectionModel().selectedItemProperty().addListener((o, alt, gewaehlt) -> auswahlGeaendert(gewaehlt));
        aktualisieren();
    }

    /**
     * Die Auswahl der Tabelle hat sich geändert (Klick, Tastatur, Leerklick). Das Formular im Bearbeiten-Modus gehört
     * zur Auswahl (FormularAuswahl): eine andere Zeile oder eine aufgehobene Auswahl beendet es, bei ungespeicherten
     * Änderungen erst nach der Frage "Änderungen speichern?". Der Neu-Modus bleibt bei einem Leerklick offen.
     */
    private void auswahlGeaendert(TerminZeile neu) {
        if (ignoriere || neu != null && neu.istKopf()) {
            return;
        }
        FormularAuswahl.Folge folge = FormularAuswahl.folgeMitLaden(formular != null, bearbeitetSchluessel,
                neu == null ? null : neu.schluessel(), formular != null && formular.hatAenderungen());
        switch (folge) {
            case NICHTS -> {
            }
            // Runde 13c (Master-Detail): ein einfacher Klick lädt den anderen Einsatz ins offene Formular
            case LADEN, FRAGEN_UND_LADEN -> FormularAuswahl.ladenOderZurueck(() -> bearbeitetSchluessel, () -> formularOeffnen(neu),
                    this::auswahlSetzen);
            case ZURUECKSETZEN -> formularSchliessen();
            case FRAGEN -> {
                if (FormularAuswahl.speichernOderBleiben(formular::speichern)) {
                    // Gespeichert: Die Liste wurde neu geladen, die gewünschte Zeile wird wieder gewählt.
                    formularSchliessen();
                    if (neu != null) {
                        auswahlSetzen(neu.schluessel());
                    }
                } else {
                    // Abbrechen: Auswahl und Formular bleiben, wie sie waren.
                    String zurueck = bearbeitetSchluessel;
                    Platform.runLater(() -> auswahlSetzen(zurueck));
                }
            }
        }
    }

    // ---------- Daten ----------

    /** Lädt Jobs (für Filter und Formular) und Tabelle neu; wird auch beim Wechsel auf diese Ansicht gerufen. */
    void aktualisieren() {
        jobs = service.jobsListe(studiengangId);
        filterFuellen();
        kopf.setzen(KalenderNavigation.Ansicht.MONAT, monat.atDay(1));
        datenGeaendert(null, null);
        if (formular != null) {
            formular.jobsSetzen(jobs);
        }
    }

    /**
     * DER Aktualisierungsweg nach jeder Änderung (Status, Datum, Zelle, Formular, Löschen, Monats- und Filterwechsel): lädt
     * Zeilen, Vormonatsgruppen und - wenn kein Formular offen ist - die Statistik rechts einmal neu. Danach ist die Zeile gewählt, die zur Auswahl gehört (nach Schlüssel, sonst nach
     * Eintrag), solange es sie noch gibt.
     */
    private void datenGeaendert(String schluessel, Long eintragId) {
        String vorher = schluessel != null ? schluessel : gewaehlterSchluessel();
        List<TerminZeile> zeilen = zeilenLaden();
        ignoriere = true;
        try {
            tabelle.getItems().setAll(zeilen);
            tabelle.getSelectionModel().clearSelection();
            zeilen.stream().filter(z -> !z.monatsZeile() && z.schluessel().equals(vorher)).findFirst()
                    .or(() -> eintragId == null ? java.util.Optional.empty() : zeilen.stream()
                            .filter(z -> !z.monatsZeile() && eintragId.equals(z.eintragId())).findFirst())
                    .ifPresent(tabelle.getSelectionModel()::select);
        } finally {
            ignoriere = false;
        }
        if (formular == null) {
            statistikZeigen();
        }
    }

    /**
     * Die Zeilen der Tabelle in der Reihenfolge von {@link de.studienplaner.service.ZeilenFolge}: Gruppenkopf je Monat (frühere
     * Monate nur mit Offenem, der gewählte zuletzt), darin je Job-Profil ein Block aus Monatszeile und Einsätzen, getrennt durch
     * niedrige Trennzeilen. Solange Gruppen angezeigt werden (immer), ist das Sortieren der Spalten aus.
     */
    private List<TerminZeile> zeilenLaden() {
        tabelle.getSortOrder().clear();
        sortierbar.forEach(spalte -> spalte.setSortable(false));
        return service.einsatzZeilen(studiengangId, monat, filter.filter());
    }

    private String gewaehlterSchluessel() {
        TerminZeile z = tabelle.getSelectionModel().getSelectedItem();
        return z == null ? null : z.schluessel();
    }

    private void statistikZeigen() {
        rechts.zeige(TrackerStatistikFelder.monat(service.monatsStatistik(studiengangId, monat, filter.filter()),
                filter.filter(), filter.filter().art() == JobFilter.Art.ALLE ? null : filter.text(),
                service.kontoGruppen(studiengangId, monat, filter.filter()), eingaenge.apply(monat, filter.filter()), this::alsErhaltenMarkieren));
    }

    // Lohneingänge laut Konto (LebenService.lohnEingaenge); ohne sichtbare Finanzen bleibt es bei „keine“ (StudienplanerFx)
    private java.util.function.BiFunction<YearMonth, JobFilter, List<LohnAbgleich.Eingang>> eingaenge = (m, f) -> List.of();

    void eingaengeSetzen(java.util.function.BiFunction<YearMonth, JobFilter, List<LohnAbgleich.Eingang>> quelle) {
        eingaenge = quelle;
        datenGeaendert(null, null); // der eine Aktualisierungsweg (zeigt die Statistik neu, wenn kein Formular offen ist)
    }

    /** „Als erhalten markieren“: derselbe Weg wie Menü und Monatsformular, mit dem Buchungsdatum als „Erhalten am“. */
    private void alsErhaltenMarkieren(LohnAbgleich.Eingang e) {
        List<String> hinweise;
        try {
            hinweise = service.monatsStatusMitDatenSetzen(e.jobId(), e.monat(), ArbeitStatus.ERHALTEN, new StatusDaten(null, null, e.datum()));
        } catch (IllegalArgumentException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            return;
        }
        datenGeaendert(gewaehlterSchluessel(), null);
        String text = Sprache.englisch() ? "Salary " + ArbeitRechnung.monatText(e.monat()) + " has been received." : "Gehalt " + ArbeitRechnung.monatText(e.monat()) + " ist erhalten.";
        Statusband.zeigen(hinweise.isEmpty() ? MeldungBox.Typ.ERFOLG : MeldungBox.Typ.HINWEIS,
                hinweise.isEmpty() ? text : text + " " + String.join(" ", hinweise));
    }

    // ---------- Kopf: Navigation und Filter ----------

    /** Vor jeder Navigation: bei ungespeicherten Änderungen fragen; true = weitermachen (das Formular schließt dann). */
    private boolean navigationOk() {
        if (formular != null && formular.hatAenderungen() && !FormularAuswahl.speichernOderBleiben(formular::speichern)) {
            return false;
        }
        formular = null;
        bearbeitetSchluessel = null;
        return true;
    }

    private void monatWechseln(YearMonth neu) {
        if (!navigationOk()) {
            kopf.setzen(KalenderNavigation.Ansicht.MONAT, monat.atDay(1));
            return;
        }
        monat = neu;
        kopf.setzen(KalenderNavigation.Ansicht.MONAT, monat.atDay(1));
        datenGeaendert(null, null);
    }

    private void zuHeute() {
        monatWechseln(YearMonth.from(service.heute()));
    }

    private void schritt(int richtung) {
        monatWechseln(YearMonth.from(KalenderNavigation.begrenzen(monat.plusMonths(richtung).atDay(1))));
    }

    private void springen(LocalDate ziel) {
        monatWechseln(YearMonth.from(KalenderNavigation.begrenzen(ziel)));
    }

    private void filterEinrichten() {
        filterAuswahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(FilterWahl wahl) {
                return wahl == null ? "" : wahl.text();
            }

            @Override
            public FilterWahl fromString(String text) {
                return null;
            }
        });
        filterAuswahl.setPrefWidth(200); // Runde 10: der Name des Job-Profils bleibt ganz sichtbar
        filterAuswahl.valueProperty().addListener((o, alt, neu) -> {
            if (ignoriere || neu == null) {
                return;
            }
            if (!navigationOk()) {
                ignoriere = true;
                filterAuswahl.setValue(alt);
                ignoriere = false;
                return;
            }
            filter = neu;
            datenGeaendert(null, null);
        });
    }

    /** Füllt die Filterauswahl: Alle, jeder Job, Ohne Job; die bisherige Wahl bleibt, solange es sie gibt. */
    private void filterFuellen() {
        ignoriere = true;
        try {
            filterAuswahl.getItems().clear();
            filterAuswahl.getItems().add(new FilterWahl(JobFilter.ALLE, Sprache.t("Alle", "All")));
            jobs.forEach(j -> filterAuswahl.getItems().add(new FilterWahl(JobFilter.job(j.id()), j.name())));
            filterAuswahl.getItems().add(new FilterWahl(JobFilter.OHNE_JOB, Sprache.t("Ohne Job-Profil", "No job profile")));
            FilterWahl bleibt = filterAuswahl.getItems().stream().filter(w -> w.filter().equals(filter.filter()))
                    .findFirst().orElse(filterAuswahl.getItems().get(0));
            filter = bleibt;
            filterAuswahl.setValue(bleibt);
        } finally {
            ignoriere = false;
        }
    }

    // ---------- Tabelle ----------

    private static <T> void fest(TableColumn<TerminZeile, T> spalte, double breite) {
        spalte.setMinWidth(breite);
        spalte.setPrefWidth(breite);
        spalte.setMaxWidth(breite);
    }

    private void tabelleEinrichten() {
        // ⚠ steht in jeder Tabelle ganz links (TabellenAufbau).
        tabelle.getColumns().add(warnSpalte());
        tabelle.getColumns().add(statusSpalte());
        TableColumn<TerminZeile, String> datum = spalte(Sprache.t("Datum", "Date"),
                z -> z.monatsZeile() ? (z.erhaltenAm() == null ? "–" : Datumsformat.datumMitWochentag(z.erhaltenAm()))
                        : Datumsformat.datumMitWochentag(z.datum()) + (z.verschoben() ? " ↷" : ""));
        fest(datum, 125);
        TableColumn<TerminZeile, TerminZeile> job = spalte(Sprache.t("Job-Profil", "Job profile"), z -> z);
        job.setMinWidth(90);
        job.setPrefWidth(120);
        job.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(TerminZeile z, boolean leer) {
                super.updateItem(z, leer);
                getStyleClass().remove("ohne-job-profil");
                if (leer || z == null || z.istKopf()) {
                    setText(null);
                    setTooltip(null);
                    return;
                }
                // Einträge ohne Job-Profil (aus dem Kalender): kursiv und grau (CSS-Klasse).
                boolean ohne = z.jobName() == null;
                setText(ohne ? Sprache.t("(aus Kalender)", "(from calendar)") : z.jobName());
                if (ohne) {
                    getStyleClass().add("ohne-job-profil");
                }
                setTooltip(ohne ? TooltipFabrik.geteilt(Sprache.t("Diesem Einsatz ist noch kein Job-Profil zugeordnet.", "No job profile is assigned to this shift yet."))
                        : TooltipFabrik.geteilt(z.jobName()));
            }
        });
        // Titel ist optional: leer ergibt "–" (Kalender und Listen zeigen dann den Namen der Job-Profil).
        TableColumn<TerminZeile, String> titel = spalte(Sprache.t("Titel", "Title"), z -> z.istKopf() ? "" : z.titel());
        titel.setMinWidth(110);
        titel.setPrefWidth(150);
        // Gruppenköpfe stehen in der Warnspalte (über alle Spalten gespannt). Die Monatszeile zeigt ihren Titel fett; bei einem
        // Einsatz steht nur der Zusatz zum Job-Profil-Namen (ist der Titel gleich dem Namen, "–"), der Tooltip zeigt alles.
        titel.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                int index = getIndex();
                TerminZeile hier = !leer && index >= 0 && index < getTableView().getItems().size()
                        ? getTableView().getItems().get(index) : null;
                getStyleClass().remove("monats-titel");
                setTooltip(null);
                if (hier == null || hier.istKopf()) {
                    setText(null);
                    return;
                }
                if (hier.monatsZeile()) {
                    setText(text);
                    getStyleClass().add("monats-titel");
                    setTooltip(TooltipFabrik.geteilt(erklaerung(hier)));
                    return;
                }
                setText(Formularbausteine.leerAlsStrich(TitelZusatz.zusatz(hier.titel(), hier.jobName())));
                if (hier.titel() != null && !hier.titel().isBlank()) {
                    setTooltip(TooltipFabrik.geteilt(hier.titel() + (hier.jobName() == null ? "" : "\nJob-Profil: " + hier.jobName())));
                }
            }
        });
        TableColumn<TerminZeile, String> zeit = spalte(Sprache.t("Zeit", "Time"), TerminZeile::zeitText);
        fest(zeit, 100);
        TableColumn<TerminZeile, String> stunden = spalte(Sprache.t("Stunden", "Hours"), TerminZeile::stundenText);
        fest(stunden, 72);
        // Bei der Monatszeile eines abgeschlossenen Monats mit Stundenkonto steht der Saldo im Tooltip ("Saldo +2,50 h").
        stunden.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                int index = getIndex();
                TerminZeile z = !leer && index >= 0 && index < getTableView().getItems().size()
                        ? getTableView().getItems().get(index) : null;
                boolean saldo = z != null && z.monatsZeile() && z.saldoMinuten() != null;
                setTooltip(saldo ? TooltipFabrik.geteilt(z.saldoText() + Sprache.t(" (Ist minus Soll, plus Gutschriften)", " (actual minus target, plus credits)")) : z != null
                        && z.monatsZeile() ? TooltipFabrik.geteilt(Sprache.t("Ist-Stunden dieses Monats bis heute, ohne Krank und Ausgefallen", "Actual hours this month up to today, excluding sick and cancelled")) : null);
            }
        });
        TableColumn<TerminZeile, String> verdienst = spalte(Sprache.t("Verdienst", "Earnings"), TerminZeile::verdienstText);
        fest(verdienst, 95);
        verdienst.getProperties().put("ausrichtung", "rechts");
        stunden.getProperties().put("ausrichtung", "rechts");
        // Bei der Monatszeile erklärt der Tooltip der Zelle, wie sich der Betrag zusammensetzt (nach Soll- bzw. Ist-Stunden).
        verdienst.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                int index = getIndex();
                TerminZeile z = !leer && index >= 0 && index < getTableView().getItems().size()
                        ? getTableView().getItems().get(index) : null;
                String tipp = z == null ? null : z.berechnungTooltip();
                setTooltip(tipp == null ? null : TooltipFabrik.geteilt(tipp));
            }
        });
        // Bei der Monatszeile eines abgeschlossenen Monats mit Stundenkonto steht hier "Saldo +2,50 h" (mit Vorzeichen und Farbe).
        TableColumn<TerminZeile, String> ort = spalte(Sprache.t("Ort", "Place"), z -> Formularbausteine.leerAlsStrich(z.ort()));
        fest(ort, 100);
        ort.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                setTooltip(null);
                int index = getIndex();
                TerminZeile z = !leer && index >= 0 && index < getTableView().getItems().size()
                        ? getTableView().getItems().get(index) : null;
                if (z != null && z.ort() != null) {
                    setTooltip(TooltipFabrik.geteilt(z.ort()));
                }
            }
        });
        // Reihenfolge: ⚠ | Status | Titel | Job-Profil | Datum | Zeit | Stunden | Verdienst | Ort | Aktionen
        tabelle.getColumns().addAll(List.of(titel, job, datum, zeit, stunden, verdienst, ort));
        tabelle.getColumns().add(Formularbausteine.aktionsSpalte(List.of(
                new TabellenAktion<TerminZeile>(Symbole.BEARBEITEN, Sprache.t("Einsatz bearbeiten", "Edit shift"), Formularbausteine.SYMBOL_GRAU,
                        this::formularOeffnen, z -> !z.istKopf() && StatusRegeln.bedienbar(z.ebene())),
                new TabellenAktion<TerminZeile>(Symbole.ENTFERNEN, Sprache.t("Einsatz löschen", "Delete shift"), Formularbausteine.SYMBOL_ROT,
                        this::terminLoeschen, z -> !z.monatsZeile() && !z.istKopf()))));
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.ausrichten(tabelle);
        Formularbausteine.warnFelder(tabelle, TerminZeile::warnungen);
        tabelle.getStyleClass().add("einsaetze-tabelle");
        tabelle.setPlaceholder(new Label(AnsichtText.IN_DIESEM_MONAT_GIBT_ES));
        TerminZellBearbeitung.installieren(tabelle, zellAktionen());
        // Datum der Monatszeile ("Erhalten am"): der Tooltip vergleicht "Fertig am" und "Erhalten am"
        var datumFabrik = datum.getCellFactory();
        datum.setCellFactory(s -> {
            TableCell<TerminZeile, String> zelle = datumFabrik.call(s);
            Runnable vergleich = () -> {
                int index = zelle.getIndex();
                TerminZeile z = !zelle.isEmpty() && index >= 0 && index < tabelle.getItems().size()
                        ? tabelle.getItems().get(index) : null;
                String text = z == null || !z.monatsZeile() || z.daten() == null ? null
                        : StatusText.vergleich(z.daten().fertigAm(), z.daten().erhaltenAm(), service.heute());
                if (z != null && z.monatsZeile()) {
                    zelle.setTooltip(text == null ? null : TooltipFabrik.geteilt(text));
                }
            };
            zelle.indexProperty().addListener((o, x, y) -> vergleich.run());
            zelle.itemProperty().addListener((o, x, y) -> vergleich.run());
            zelle.emptyProperty().addListener((o, x, y) -> vergleich.run());
            return zelle;
        });
        for (TableColumn<TerminZeile, ?> spalte : tabelle.getColumns()) {
            if (spalte.isSortable()) {
                sortierbar.add(spalte);
            }
        }

        tabelle.setRowFactory(t -> {
            TableRow<TerminZeile> zeile = new TableRow<>() {
                // Der Text eines Gruppenkopfs gehört der ganzen Zeile, nicht einer Zelle: Er beginnt in der Spalte nach ⚠ und läuft
                // über die folgenden Spalten (die Zellen des Gruppenkopfs sind leer und durchsichtig), wird also nie abgeschnitten.
                private final Label kopfText = new Label();

                {
                    kopfText.getStyleClass().add("kopf-text");
                    kopfText.setManaged(false);
                    kopfText.setMouseTransparent(true);
                    kopfText.setVisible(false);
                }

                @Override
                protected void layoutChildren() {
                    super.layoutChildren();
                    if (!kopfText.isVisible() || getTableView() == null || getTableView().getColumns().isEmpty()) {
                        return;
                    }
                    if (!getChildren().contains(kopfText)) {
                        getChildren().add(kopfText);
                    }
                    double x = getTableView().getColumns().get(0).getWidth() + KOPF_TEXT_RAND;
                    kopfText.resizeRelocate(x, 0, kopfText.prefWidth(-1), getHeight());
                }

                @Override
                protected void updateItem(TerminZeile z, boolean leer) {
                    super.updateItem(z, leer);
                    boolean kopf = !leer && z != null && z.istKopf() && !z.istTrenner();
                    kopfText.setVisible(kopf);
                    kopfText.setText(kopf ? z.titel() : null);
                    if (kopf) {
                        requestLayout();
                    }
                    getStyleClass().removeAll("monats-zeile", "ausgefallen-zeile",
                            "kopf-zeile", "trenn-zeile", "daten-zeile", "gruppe-frueher", "gruppe-aktuell", "gruppe-gewaehlt");
                    if (!leer && z != null && !z.istKopf() && !z.monatsZeile()) {
                        getStyleClass().add("daten-zeile");
                    }
                    if (!leer && z != null && (z.monatsZeile() || z.istKopf() && !z.istTrenner())) {
                        // Farbe der Gruppe (früher offen = orange, aktuell = blau, sonst grau) für Gruppenkopf und Monatszeile
                        getStyleClass().add(ZeilenFolge.gruppenart(getTableView().getItems(), getIndex()).stilklasse());
                    }
                    if (!leer && z != null && z.monatsZeile()) {
                        getStyleClass().add("monats-zeile");
                    }
                    String wechsel = leer ? null : GruppenKopfKlick.tooltip(z, monat);
                    setTooltip(!leer && z != null && z.monatsZeile() ? TooltipFabrik.geteilt(erklaerung(z))
                            : wechsel != null ? TooltipFabrik.geteilt(wechsel) : null);
                    setCursor(wechsel != null ? Cursor.HAND : Cursor.DEFAULT);
                    if (!leer && z != null && z.istTrenner()) {
                        getStyleClass().add("trenn-zeile");
                    } else if (!leer && z != null && z.istKopf()) {
                        getStyleClass().add("kopf-zeile");
                    }
                    // Ausgefallen: alle Spalten gedämpft und durchgestrichen (Status und Aktionen bleiben).
                    if (!leer && z != null && z.ausgefallen()) {
                        getStyleClass().add("ausgefallen-zeile");
                    }
                }
            };
            // Die Monatszeilen "Gehalt …" sind nicht wählbar; nur das Statussymbol darin bleibt klickbar.
            // Die Kopfzeilen der Monatsgruppen sind gar nicht wählbar und haben keine Aktionen.
            zeile.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
                if (!zeile.isEmpty() && zeile.getItem() != null && zeile.getItem().istKopf()) {
                    // Die Überschrift ist nicht wählbar; ein einfacher Klick wechselt zu ihrem Monat (derselbe Weg wie die Pfeile ‹ ›)
                    YearMonth ziel = GruppenKopfKlick.ziel(zeile.getItem(), monat);
                    if (ziel != null && event.getClickCount() == 1 && event.getButton() == MouseButton.PRIMARY) {
                        Platform.runLater(() -> springen(ziel.atDay(1)));
                    }
                    event.consume();
                } else if (!zeile.isEmpty() && zeile.getItem() != null && zeile.getItem().monatsZeile()
                        && !(event.getTarget() instanceof Node ziel && imStatusSymbol(ziel))) {
                    // Ein Doppelklick auf die Monatszeile öffnet ihr Formular (nur bei Gehalt).
                    if (event.getClickCount() == 2) {
                        formularOeffnen(zeile.getItem());
                    }
                    event.consume();
                }
            });
            zeile.selectedProperty().addListener((o, alt, gewaehlt) -> {
                if (gewaehlt && !zeile.isEmpty() && zeile.getItem() != null && zeile.getItem().istKopf()) {
                    int index = zeile.getIndex();
                    Platform.runLater(() -> tabelle.getSelectionModel().clearSelection(index));
                }
            });
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty() && !zeile.getItem().monatsZeile()
                        && !zeile.getItem().istKopf()) {
                    formularOeffnen(zeile.getItem());
                }
            });
            Formularbausteine.warnZeile(zeile,
                    z -> z.warnungen().stream().map(Warnung::text).toList());
            return zeile;
        });
    }

    /** Abstand des Gruppenkopf-Textes vom linken Rand der Spalte nach ⚠ (Raster aus 4 und 8 px). */
    private static final double KOPF_TEXT_RAND = 8;

    /** Die Warnspalte; ein Klick auf das ⚠ öffnet das Einsatz-Formular zu diesem Einsatz. */
    private TableColumn<TerminZeile, List<String>> warnSpalte() {
        TableColumn<TerminZeile, List<String>> spalte = Formularbausteine.warnSpalteMitFeld(TerminZeile::warnungen);
        var alt = spalte.getCellFactory();
        spalte.setCellFactory(s -> {
            TableCell<TerminZeile, List<String>> zelle = alt.call(s);
            zelle.itemProperty().addListener((o, a, neu) -> zelle.setCursor(
                    neu == null || neu.isEmpty() ? Cursor.DEFAULT : Cursor.HAND));
            zelle.setOnMouseClicked(event -> {
                int index = zelle.getIndex();
                if (event.getClickCount() == 1 && !zelle.isEmpty() && index >= 0 && index < tabelle.getItems().size()) {
                    formularOeffnen(tabelle.getItems().get(index));
                }
            });
            return zelle;
        });
        return spalte;
    }

    // (Tooltip für die Job-Profil-Spalte kommt aus javafx.scene.control)
    private static boolean imStatusSymbol(Node knoten) {
        for (Node n = knoten; n != null; n = n.getParent()) {
            if (n.getProperties().containsKey("statusSymbol")) {
                return true;
            }
        }
        return false;
    }

    /** Spalte "Status": Symbol mit Menü (Tooltip mit Bedeutung); bei Einsätzen von Gehalt-Job-Profilen "–". */
    private TableColumn<TerminZeile, TerminZeile> statusSpalte() {
        TableColumn<TerminZeile, TerminZeile> spalte = spalte(Sprache.t("Status", "Status"), z -> z);
        fest(spalte, 60);
        spalte.setSortable(false);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(TerminZeile z, boolean leer) {
                super.updateItem(z, leer);
                if (leer || z == null || z.istKopf()) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                if (z.status() == null) {
                    setGraphic(null);
                    setText("–");
                    return;
                }
                setText(null);
                // Die Monatszeile bei Lohn ergibt sich aus den Einsätzen: Symbol ohne Menü (StatusRegeln.bedienbar).
                if (!StatusRegeln.bedienbar(z.ebene())) {
                    setGraphic(StatusSymbol.anzeige(z.status(), 18, StatusRegeln.LOHN_MONAT_GRUND));
                    return;
                }
                // Die Werte des Menüs hängen an der Zeile: Lohn, Gehalt-Einsatz (mit Krank) oder Monatszeile.
                String erinnerung = z.warnungen().stream().filter(w -> w.feld() == WarnFeld.STATUS).map(Warnung::text)
                        .findFirst().orElse(null);
                setGraphic(StatusSymbol.symbol(z.status(), z.daten(), service.heute(), 18, false, z.statusWerte(service.heute()),
                        neu -> statusSetzen(z, neu), erinnerung));
            }
        });
        return spalte;
    }

    /** Wahl im Statusmenü: Termin (Lohn, ohne Job) oder Monatszeile (Gehalt); ein Fehler erscheint als FEHLER. */
    private void statusSetzen(TerminZeile zeile, ArbeitStatus neu) {
        List<String> hinweise = List.of();
        try {
            if (zeile.monatsZeile()) {
                hinweise = service.monatsStatusSetzen(zeile.jobId(), zeile.monat(), neu);
            } else {
                service.statusSetzen(zeile.eintragId(), zeile.ursprung(), neu);
            }
        } catch (IllegalArgumentException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
        }
        // Die Auswahl und ein offenes Formular bleiben, wie sie sind.
        String vorher = gewaehlterSchluessel();
        datenGeaendert(vorher, null);
        if (!hinweise.isEmpty()) {
            Statusband.zeigen(MeldungBox.Typ.HINWEIS, String.join(" ", hinweise));
        }
    }

    // ---------- Bearbeiten in der Zelle ----------

    /** Tooltip der Monatszeile: Sie ist keine Einsatz-Zeile, sondern die Zusammenfassung des Monats. */
    static final String GEHALT_ERKLAERUNG =
            "Gehalt für diesen Monat. Hier trägst du ein, ob es schon abgerechnet und bezahlt wurde.";
    static final String LOHN_ERKLAERUNG = Sprache.t("Lohn für diesen Monat. Der Status ergibt sich aus den Einsätzen.", "Wages for this month. The status follows from the shifts.");

    private static String erklaerung(TerminZeile z) {
        // Der Titel der Monatszeile hat kein Jahr (der Gruppenkopf zeigt es): der Tooltip nennt den vollen Namen
        return z.monatsName() + "\n" + (z.gehaltJob() ? GEHALT_ERKLAERUNG : LOHN_ERKLAERUNG);
    }

    private TerminZellBearbeitung.Aktionen zellAktionen() {
        return new TerminZellBearbeitung.Aktionen() {
            @Override
            public String sperrGrund(TerminZeile zeile, String spalte) {
                return null; // Alle Einsätze sind bearbeitbar; bei einer Serie gilt die Zelle nur für diesen Einsatz.
            }

            @Override
            public LocalDate[] grenzen(TerminZeile zeile) {
                return jobs.stream().filter(j -> j.id().equals(zeile.jobId())).findFirst()
                        .map(j -> new LocalDate[] {j.seit(), j.bis()}).orElse(null);
            }

            @Override
            public String aktuellerWert(TerminZeile zeile, String spalte) {
                return switch (spalte) {
                    case "Zeit" -> "–".equals(zeile.zeitText()) ? "" : zeile.zeitText();
                    case "Ort" -> zeile.ort() == null ? "" : zeile.ort();
                    case "Titel" -> zeile.titel() == null ? "" : zeile.titel();
                    default -> "";
                };
            }

            @Override
            public List<String> speichern(TerminZeile zeile, String spalte, String eingabe) {
                EinsatzDetail d = service.einsatzDetail(zeile.eintragId(), zeile.ursprung());
                LocalDate tag = d.datum();
                LocalTime beginn = d.beginn();
                LocalTime ende = d.ende();
                String ort = d.ort();
                String titel = d.titel();
                switch (spalte) {
                    case "Datum" -> {
                        tag = Datumsformat.datumLesen(eingabe);
                        if (tag == null) {
                            throw new IllegalArgumentException(Sprache.t("Gib das Datum ein.", "Enter the date."));
                        }
                    }
                    case "Zeit" -> {
                        LocalTime[] zeiten = ArbeitRechnung.zeitBereichLesen(eingabe);
                        beginn = zeiten[0];
                        ende = zeiten[1];
                    }
                    case "Ort" -> ort = ZellBearbeitung.ortLesen(eingabe);
                    case "Titel" -> titel = eingabe == null ? "" : eingabe.strip();
                    default -> throw new IllegalArgumentException(Sprache.t("Diese Spalte lässt sich nicht in der Tabelle bearbeiten.", "This column cannot be edited in the table."));
                }
                boolean gleich = Objects.equals(tag, d.datum()) && Objects.equals(beginn, d.beginn())
                        && Objects.equals(ende, d.ende()) && Objects.equals(ort, d.ort())
                        && Objects.equals(titel == null ? "" : titel, d.titel() == null ? "" : d.titel());
                if (gleich) {
                    return List.of();
                }
                // Eine Zeile ist ein Einsatz: Bei einer Serie ändert die Zelle nur diesen einen Tag (Ausnahme); ein anderes
                // Datum verschiebt nur diesen Einsatz (das Vorkommen ist durch seinen ursprünglichen Tag bestimmt).
                return service.einsatzAendern(zeile.eintragId(), d.ursprung(), d.serie() ? Umfang.NUR_DIESER : Umfang.SERIE,
                        new TerminEingabe(d.jobId(), titel, tag, beginn, ende, ort, d.serie(), d.wochentage(),
                                d.wiederholtVon(), d.wiederholtBis(), d.kommentar()), null);
            }

            @Override
            public void nachSpeichern(TerminZeile zeile) {
                // Die Zeile bleibt gewählt (auch wenn sich ihr Datum geändert hat: dann über den Eintrag).
                datenGeaendert(zeile.schluessel(), zeile.eintragId());
                // Eine Warnung (z. B. "Einsatz liegt außerhalb der Beschäftigung.") blockiert nie: Der Wert ist gespeichert,
                // die Warnung steht in der ⚠-Spalte und als WARNUNG im Statusband.
                tabelle.getItems().stream().filter(z -> !z.monatsZeile() && z.schluessel().equals(zeile.schluessel()))
                        .findFirst().filter(z -> !z.warnungen().isEmpty())
                        .ifPresent(z -> Statusband.zeigen(MeldungBox.Typ.WARNUNG, z.warnungen().get(0).text()));
            }
        };
    }

    // ---------- Formular im rechten Feld ----------

    private EinsatzFormular neuesFormular() {
        return new EinsatzFormular(service, studiengangId, jobs, true, this::nachSpeichern, this::abbrechen,
                zuTaetigkeiten);
    }

    /** Fragt bei ungespeicherten Änderungen "Änderungen speichern?"; true = weitermachen. */
    private boolean aenderungenOk() {
        if (formular == null || !formular.hatAenderungen()) {
            return true;
        }
        return FormularAuswahl.speichernOderBleiben(formular::speichern);
    }

    /** ✎ und Doppelklick: das Formular im rechten Feld zum Bearbeiten (die Zeile bleibt gewählt). */
    private void formularOeffnen(TerminZeile zeile) {
        if (zeile == null || zeile.istKopf()) {
            return;
        }
        // Die Monatszeile "Gehalt …": kleines Formular mit "Erhalten am" (job_monat_status); bei Lohn gibt es keins.
        if (zeile.monatsZeile()) {
            if (StatusRegeln.bedienbar(zeile.ebene())) {
                monatsFormularOeffnen(zeile);
            }
            return;
        }
        // Derselbe Termin, der schon bearbeitet wird: nichts wird neu geladen, die Eingaben bleiben.
        if (formular != null && Objects.equals(bearbeitetSchluessel, zeile.schluessel())) {
            return;
        }
        if (formular != null && !aenderungenOk()) {
            return;
        }
        try {
            EinsatzDetail detail = service.einsatzDetail(zeile.eintragId(), zeile.ursprung());
            EinsatzFormular neu = neuesFormular();
            neu.bearbeiten(detail);
            formular = neu;
            bearbeitetSchluessel = zeile.schluessel();
            auswahlSetzen(zeile.schluessel());
            rechts.zeige(neu);
            neu.setPadding(new Insets(10));
        } catch (IllegalArgumentException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
        }
    }

    /** ✎ an der Monatszeile eines Gehalt-Job-Profils: Status und Daten der Gehaltszahlung im rechten Feld. */
    private void monatsFormularOeffnen(TerminZeile zeile) {
        if (formular != null && Objects.equals(bearbeitetSchluessel, zeile.schluessel())) {
            return;
        }
        if (formular != null && !aenderungenOk()) {
            return;
        }
        MonatsStatusFormular neu = new MonatsStatusFormular(service, zeile.jobId(), zeile.jobName(), zeile.monat(),
                this::nachSpeichern, this::abbrechen);
        neu.setPadding(new Insets(10));
        formular = neu;
        bearbeitetSchluessel = zeile.schluessel();
        auswahlSetzen(null);
        rechts.zeige(neu);
    }

    /**
     * "Einsatz hinzufügen": das Formular im Neu-Modus; {@code jobId} wählt eine Job-Profil vor. Ohne Angabe gilt die
     * Job-Profil des Filters, falls einer gewählt ist.
     */
    void neuerTermin(Long jobId) {
        if (formular != null && !aenderungenOk()) {
            return;
        }
        LocalDate heute = service.heute();
        EinsatzFormular neu = neuesFormular();
        Long vorwahl = jobId != null ? jobId : filter.filter().art() == JobFilter.Art.JOB ? filter.filter().jobId() : null;
        neu.neu(vorwahl, StandardDatum.einsatzImMonat(monat, heute));
        neu.setPadding(new Insets(10));
        formular = neu;
        bearbeitetSchluessel = null;
        auswahlSetzen(null);
        rechts.zeige(neu);
    }

    /** Setzt die Auswahl der Tabelle selbst (null = nichts), ohne die Regeln der Auswahl auszulösen. */
    private void auswahlSetzen(String schluessel) {
        ignoriere = true;
        try {
            tabelle.getSelectionModel().clearSelection();
            if (schluessel != null) {
                tabelle.getItems().stream().filter(z -> !z.monatsZeile() && z.schluessel().equals(schluessel))
                        .findFirst().ifPresent(tabelle.getSelectionModel()::select);
            }
        } finally {
            ignoriere = false;
        }
    }

    /** Zurück in den Ausgangszustand: kein Formular, rechts die Monatsstatistik. */
    private void formularSchliessen() {
        formular = null;
        bearbeitetSchluessel = null;
        statistikZeigen();
    }

    private void abbrechen() {
        formularSchliessen();
        auswahlSetzen(null);
    }

    /** Das Formular hat gespeichert: Ausgangszustand, die Liste lädt neu, nichts ist mehr markiert. */
    private void nachSpeichern(String text) {
        formular = null;
        bearbeitetSchluessel = null;
        datenGeaendert("", null);
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, text);
    }

    // ---------- Löschen ----------

    /**
     * ✕: Rückfrage (Standard "Abbrechen"). Bei einem einzelnen Einsatz wie bisher; bei einem Einsatz einer Serie mit der
     * Wahl "Nur diesen Einsatz" (Ausgefallen, rückgängig machbar), "Ganze Serie" oder "Abbrechen".
     */
    private void terminLoeschen(TerminZeile zeile) {
        String text;
        try {
            text = EinsatzLoeschen.fragenUndLoeschen(service, zeile.eintragId(), zeile.ursprung(), zeile.anzeigeTitel(),
                    zeile.serie());
        } catch (IllegalArgumentException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            return;
        }
        if (text == null) {
            return;
        }
        // Das Formular schließt, wenn es den gelöschten Einsatz bearbeitet hat; sonst bleibt es wie es ist.
        if (formular != null && Objects.equals(formular.bearbeiteteEintragId(), zeile.eintragId())) {
            formular = null;
            bearbeitetSchluessel = null;
        }
        datenGeaendert(formular == null ? "" : null, null);
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, text);
    }

    /** Darf die Ansicht verlassen werden? Bei ungespeicherten Änderungen fragt sie "Änderungen speichern?". */
    boolean verlassenOk() {
        if (!navigationOk()) {
            return false;
        }
        return true;
    }
}
