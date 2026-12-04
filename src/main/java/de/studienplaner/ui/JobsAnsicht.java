package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.JobService;
import de.studienplaner.service.JobService.JobZeile;
import de.studienplaner.service.Stundenkonto;
import de.studienplaner.service.Warnung;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.aktionsSpalte;
import static de.studienplaner.ui.Formularbausteine.spalte;

/**
 * Die Ansicht "Jobs" des Arbeits, aufgebaut wie die Modulbereiche: links die Liste (⚠, Job-Profil, Arbeitgeber, Vergütung,
 * Seit, Bis, Feste Zeiten, ✎ und ✕), rechts das feste Feld (320 px). Rechts steht ohne Auswahl der Hinweis mit dem
 * Knopf "Job hinzufügen", mit Auswahl die Statistik des Jobs (mit dem Knopf "Termin hinzufügen"), beim Hinzufügen und
 * Bearbeiten das Formular. Beendete Jobs (Bis in der Vergangenheit) sind gedämpft; aktive stehen zuerst.
 * <p>
 * Die Seite gehört zur Familie "Formular teilt Platz mit Statistik": Das Bearbeiten hängt an der Auswahl, bei
 * ungespeicherten Änderungen kommt die Rückfrage "Änderungen speichern?".
 */
final class JobsAnsicht extends HBox {

    private final JobService service;
    private final Long studiengangId;
    private final Consumer<Long> terminHinzufuegen;
    private final Consumer<Long> zumStundenkonto;

    private final TableView<JobZeile> tabelle = new TableView<>();
    private final TrackerRechts rechts = new TrackerRechts();

    // Das offene Formular (Bearbeiten oder Neu), sonst null; bearbeiteteId ist null im Neu-Modus.
    private TrackerFormular formular;
    private Long bearbeiteteId;
    // true, solange das Programm selbst die Auswahl der Tabelle ändert (der Listener soll dann nichts tun).
    private boolean ignoriere;

    /**
     * @param terminHinzufuegen "Einsatz hinzufügen" in der Statistik eines Job-Profils: wechselt zu den Einsätzen
     * @param zumStundenkonto   "Zum Stundenkonto ›": wechselt in den Tab "Stundenkonto" mit diesem Job-Profil
     */
    JobsAnsicht(JobService service, Long studiengangId, Consumer<Long> terminHinzufuegen,
                Consumer<Long> zumStundenkonto) {
        super(10);
        this.service = service;
        this.studiengangId = studiengangId;
        this.terminHinzufuegen = terminHinzufuegen;
        this.zumStundenkonto = zumStundenkonto;

        tabelleEinrichten();
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        VBox links = new VBox(10, tabelle);
        HBox.setHgrow(links, Priority.ALWAYS);
        getChildren().addAll(links, rechts);
        aktualisieren();
    }

    // ---------- Tabelle ----------

    private static void fest(TableColumn<JobZeile, ?> spalte, double breite) {
        spalte.setMinWidth(breite);
        spalte.setPrefWidth(breite);
        spalte.setMaxWidth(breite);
    }

    private void tabelleEinrichten() {
        TableColumn<JobZeile, String> job = spalte(Sprache.t("Job-Profil", "Job profile"), JobZeile::name);
        job.setMinWidth(90);
        job.setPrefWidth(140);
        TableColumn<JobZeile, String> arbeitgeber = spalte(Sprache.t("Arbeitgeber", "Employer"),
                z -> Formularbausteine.leerAlsStrich(z.arbeitgeber()));
        fest(arbeitgeber, 120);
        // Kurz ("23,00 € / 45 Min.", "520,00 € / Monat"); der volle Text steht im Tooltip der Zelle.
        TableColumn<JobZeile, JobZeile> verguetung = spalte(Sprache.t("Vergütung", "Pay"), z -> z);
        fest(verguetung, 130);
        verguetung.setCellFactory(s -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(JobZeile z, boolean leer) {
                super.updateItem(z, leer);
                setText(leer || z == null ? null : z.verguetungText());
                setTooltip(leer || z == null ? null : TooltipFabrik.geteilt(z.verguetungVoll()));
            }
        });
        TableColumn<JobZeile, String> seit = spalte(Sprache.t("Seit", "Since"), z -> z.seit() == null ? "–" : Datumsformat.datum(z.seit()));
        fest(seit, 90);
        TableColumn<JobZeile, String> bis = spalte(Sprache.t("Bis", "Until"),
                z -> z.bis() == null ? "–" : Datumsformat.datum(z.bis()));
        fest(bis, 90);
        TableColumn<JobZeile, String> zeiten = spalte(Sprache.t("Feste Zeiten", "Fixed times"),
                z -> Formularbausteine.leerAlsStrich(z.festeZeitenText()));
        fest(zeiten, 165);
        // ⚠ steht in jeder Tabelle ganz links (TabellenAufbau).
        tabelle.getColumns().add(Formularbausteine.warnSpalteMitFeld(JobZeile::warnungen));
        tabelle.getColumns().addAll(List.of(job, arbeitgeber, verguetung, seit, bis, zeiten));
        tabelle.getColumns().add(aktionsSpalte(this::formularOeffnen, this::jobLoeschen));
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.ausrichten(tabelle);
        Formularbausteine.warnFelder(tabelle, JobZeile::warnungen);
        tabelle.setPlaceholder(new Label(AnsichtText.NOCH_KEINE_JOB_PROFILE_ANGELEGT));

        tabelle.setRowFactory(t -> {
            TableRow<JobZeile> zeile = new TableRow<>() {
                @Override
                protected void updateItem(JobZeile z, boolean leer) {
                    super.updateItem(z, leer);
                    getStyleClass().remove("job-beendet");
                    if (!leer && z != null && !z.aktiv()) {
                        getStyleClass().add("job-beendet");
                    }
                }
            };
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    formularOeffnen(zeile.getItem());
                }
            });
            Formularbausteine.warnZeile(zeile, z -> z.warnungen().stream().map(Warnung::text).toList());
            return zeile;
        });
        tabelle.getSelectionModel().selectedItemProperty().addListener((o, alt, neu) -> auswahlGeaendert(neu));
    }

    /** Lädt die Jobs neu; die Auswahl bleibt, solange es den Job noch gibt. */
    void aktualisieren() {
        JobZeile vorher = tabelle.getSelectionModel().getSelectedItem();
        List<JobZeile> zeilen = service.jobsListe(studiengangId);
        ignoriere = true;
        try {
            tabelle.getItems().setAll(zeilen);
            tabelle.getSelectionModel().clearSelection();
            if (vorher != null && formular == null) {
                zeilen.stream().filter(z -> z.id().equals(vorher.id())).findFirst()
                        .ifPresent(tabelle.getSelectionModel()::select);
            }
        } finally {
            ignoriere = false;
        }
        if (formular == null) {
            rechtsAktualisieren();
        }
    }

    // ---------- Rechtes Feld ----------

    /** Ohne Formular: ohne Auswahl der Hinweis mit "Job hinzufügen", mit Auswahl die Statistik des Jobs. */
    private void rechtsAktualisieren() {
        JobZeile gewaehlt = tabelle.getSelectionModel().getSelectedItem();
        if (gewaehlt == null) {
            rechts.zeige(TrackerStatistikFelder.keinJobGewaehlt(this::neuerJob));
        } else {
            Stundenkonto.Ergebnis konto = service.stundenkonto(gewaehlt.id());
            // Mit vereinbarten Stunden: Zusammenfassung und Link ins Stundenkonto. Ein Gehalt mit festem Betrag und ohne
            // vereinbarte Stunden bekommt den Hinweis "Jetzt einrichten" (öffnet dieses Job-Profil zum Bearbeiten).
            javafx.scene.Node kontoTeil = konto != null
                    ? StundenkontoBlock.zusammenfassung(konto, () -> zumStundenkonto.accept(gewaehlt.id()))
                    : gewaehlt.verguetung() == de.studienplaner.model.Verguetung.GEHALT
                    && gewaehlt.eingabe().gehaltsart() == de.studienplaner.model.Gehaltsart.FEST
                    ? StundenkontoBlock.einrichten(() -> formularOeffnen(gewaehlt)) : null;
            rechts.zeige(TrackerStatistikFelder.job(gewaehlt, service.jobStatistik(gewaehlt.id()), kontoTeil,
                    () -> terminHinzufuegen.accept(gewaehlt.id())));
        }
    }

    /**
     * Die Auswahl der Tabelle hat sich geändert. Das Formular im Bearbeiten-Modus gehört zur Auswahl (FormularAuswahl):
     * eine andere Zeile oder eine aufgehobene Auswahl beendet es, bei ungespeicherten Änderungen erst nach der Frage
     * "Änderungen speichern?". Der Neu-Modus bleibt bei einem Leerklick offen.
     */
    private void auswahlGeaendert(JobZeile neu) {
        if (ignoriere) {
            return;
        }
        FormularAuswahl.Folge folge = FormularAuswahl.folgeMitLaden(formular != null, bearbeiteteId,
                neu == null ? null : neu.id(), formular != null && formular.hatAenderungen());
        switch (folge) {
            // Runde 13c (Master-Detail): ein einfacher Klick lädt die andere Zeile ins offene Formular
            case LADEN, FRAGEN_UND_LADEN -> FormularAuswahl.ladenOderZurueck(() -> bearbeiteteId, () -> formularOeffnen(neu), this::auswahlSetzen);
            case NICHTS -> {
                if (formular == null) {
                    rechtsAktualisieren();
                }
            }
            case ZURUECKSETZEN -> formularSchliessen();
            case FRAGEN -> {
                if (FormularAuswahl.speichernOderBleiben(formular::speichern)) {
                    formularSchliessen();
                    if (neu != null) {
                        auswahlSetzen(neu.id());
                        rechtsAktualisieren();
                    }
                } else {
                    Long zurueck = bearbeiteteId;
                    Platform.runLater(() -> auswahlSetzen(zurueck));
                }
            }
        }
    }

    private void auswahlSetzen(Long id) {
        ignoriere = true;
        try {
            tabelle.getSelectionModel().clearSelection();
            if (id != null) {
                tabelle.getItems().stream().filter(z -> z.id().equals(id)).findFirst()
                        .ifPresent(tabelle.getSelectionModel()::select);
            }
        } finally {
            ignoriere = false;
        }
    }

    // ---------- Formular ----------

    private JobFormular neuesFormular() {
        JobFormular neu = new JobFormular(service, studiengangId, this::nachSpeichern, this::abbrechen,
                id -> jobLoeschen(tabelle.getItems().stream().filter(z -> z.id().equals(id)).findFirst().orElse(null)));
        neu.setPadding(new Insets(10));
        return neu;
    }

    private boolean aenderungenOk() {
        if (formular == null || !formular.hatAenderungen()) {
            return true;
        }
        return FormularAuswahl.speichernOderBleiben(formular::speichern);
    }

    /** "Job hinzufügen": das Formular im Neu-Modus im rechten Feld. */
    private void neuerJob() {
        if (formular != null && !aenderungenOk()) {
            return;
        }
        JobFormular neu = neuesFormular();
        formular = neu;
        bearbeiteteId = null;
        auswahlSetzen(null);
        rechts.zeige(neu);
    }

    /** ✎ und Doppelklick: das Formular zum Bearbeiten (die Zeile bleibt gewählt). */
    private void formularOeffnen(JobZeile zeile) {
        if (zeile == null) {
            return;
        }
        // Derselbe Job, der schon bearbeitet wird: nichts wird neu geladen, die Eingaben bleiben.
        if (formular instanceof JobFormular && Objects.equals(bearbeiteteId, zeile.id())) {
            return;
        }
        if (formular != null && !aenderungenOk()) {
            return;
        }
        JobFormular neu = neuesFormular();
        neu.bearbeiten(zeile);
        formular = neu;
        bearbeiteteId = zeile.id();
        auswahlSetzen(zeile.id());
        rechts.zeige(neu);
    }

    /**
     * "Job-Profil einrichten" (aus dem leeren Stundenkonto): ein vorhandenes Gehalt-Profil mit festem Betrag und ohne vereinbarte
     * Stunden wird zum Bearbeiten geöffnet, sonst das Formular zum Hinzufügen.
     */
    void einrichtenOeffnen() {
        aktualisieren();
        tabelle.getItems().stream().filter(z -> z.verguetung() == de.studienplaner.model.Verguetung.GEHALT
                && z.eingabe().gehaltsart() == de.studienplaner.model.Gehaltsart.FEST && !z.hatStundenkonto())
                .findFirst().ifPresentOrElse(this::formularOeffnen, this::neuerJob);
    }

    private void formularSchliessen() {
        formular = null;
        bearbeiteteId = null;
        rechtsAktualisieren();
    }

    /** Abbrechen führt immer zurück; danach ist nichts markiert. */
    private void abbrechen() {
        formular = null;
        bearbeiteteId = null;
        auswahlSetzen(null);
        rechtsAktualisieren();
    }

    /** Das Formular hat gespeichert: Ausgangszustand, die Liste lädt neu, nichts ist mehr markiert. */
    private void nachSpeichern(String text) {
        formular = null;
        bearbeiteteId = null;
        tabelle.getSelectionModel().clearSelection();
        aktualisieren();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, text);
    }

    /**
     * ✕ in der Tabelle und "Job löschen" im Formular: nach Rückfrage (Standard "Abbrechen") löschen. Verweigert der
     * Service (es gibt noch Termine), erscheint die rote Meldung und alles bleibt, wie es ist.
     */
    private void jobLoeschen(JobZeile zeile) {
        if (zeile == null) {
            return;
        }
        if (!Formularbausteine.loeschen(de.studienplaner.service.RueckfrageText.jobLoeschen(zeile.name()))) {
            return;
        }
        try {
            service.jobLoeschen(zeile.id());
        } catch (IllegalArgumentException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            return;
        }
        formular = null;
        bearbeiteteId = null;
        tabelle.getSelectionModel().clearSelection();
        aktualisieren();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.englisch() ? "Job profile '" + zeile.name() + "' deleted." : "Job-Profil '" + zeile.name() + "' gelöscht.");
    }

    /** Darf die Ansicht verlassen werden? Bei ungespeicherten Änderungen fragt sie "Änderungen speichern?". */
    boolean verlassenOk() {
        if (!aenderungenOk()) {
            return false;
        }
        formular = null;
        bearbeiteteId = null;
        return true;
    }
}
