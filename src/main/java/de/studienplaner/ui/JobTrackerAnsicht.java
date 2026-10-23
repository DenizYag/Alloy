package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.JobService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Die Seite "Arbeit" (Kachel im Menü): oben die Überschrift und der Umschalter "Termine | Jobs" (gleicher Stil wie
 * Tag, Woche und Monat im Kalender), darunter die gewählte Ansicht. Rechts steht in beiden Ansichten das feste Feld
 * (320 px) mit Statistik oder Formular. Ein Arbeitstermin ist ein Kalendereintrag der Art Arbeit plus Job und Status;
 * der Tracker zeigt dieselben Daten wie der Kalender. Die Seite ruft nur den JobService.
 */
public class JobTrackerAnsicht extends VBox implements Verlassbar {

    private final TermineAnsicht termine;
    private final JobsAnsicht jobs;
    private final StundenkontoAnsicht konto;
    private final VBox inhalt = new VBox();
    private final ToggleButton termineKnopf = new ToggleButton("Einsätze");
    private final ToggleButton jobsKnopf = new ToggleButton("Job-Profile");
    private final ToggleButton kontoKnopf = new ToggleButton("Stundenkonto");
    private final ToggleGroup gruppe = new ToggleGroup();
    // true, solange die Seite selbst den Umschalter setzt (der Listener soll dann nichts tun).
    private boolean ignoriere;
    private HBox aktuelle;

    public JobTrackerAnsicht(JobService service, Studiengang studiengang) {
        super(10);
        // Der Link "Zu den Job-Profilen ›" im Einsatz-Formular wechselt in den Tab "Job-Profile".
        termine = new TermineAnsicht(service, studiengang.getId(), () -> wechseln(jobsKnopf));
        // "Termin hinzufügen" in der Statistik eines Jobs: wechselt zu den Terminen, der Job ist vorgewählt.
        konto = new StundenkontoAnsicht(service, studiengang.getId(), this::jobProfilEinrichten);
        jobs = new JobsAnsicht(service, studiengang.getId(), jobId -> {
            wechseln(termineKnopf);
            termine.neuerTermin(jobId);
        }, jobId -> {
            // "Zum Stundenkonto ›": der Tab mit diesem Job-Profil ausgewählt.
            wechseln(kontoKnopf);
            konto.jobWaehlen(jobId);
        });

        for (ToggleButton reiter : new ToggleButton[] {termineKnopf, jobsKnopf, kontoKnopf}) {
            reiter.getStyleClass().add("reiter-knopf"); // Pille wie die Schnellnavigation (CSS)
        }
        termineKnopf.setToggleGroup(gruppe);
        jobsKnopf.setToggleGroup(gruppe);
        kontoKnopf.setToggleGroup(gruppe);
        HBox leiste = new HBox(6, termineKnopf, jobsKnopf, kontoKnopf);
        HBox kopf = new HBox(16, Formularbausteine.ueberschrift("Arbeit"), leiste);
        kopf.setAlignment(Pos.CENTER_LEFT);

        // Eine Ansicht bleibt immer gewählt: Ein Klick auf den aktiven Knopf macht nichts.
        gruppe.selectedToggleProperty().addListener((o, alt, neu) -> {
            if (ignoriere) {
                return;
            }
            if (neu == null) {
                ignoriere = true;
                alt.setSelected(true);
                ignoriere = false;
                return;
            }
            // Beim Verlassen einer Ansicht mit ungespeicherten Änderungen: "Änderungen speichern?".
            if (aktuelle != null && !verlassenOk()) {
                ignoriere = true;
                alt.setSelected(true);
                ignoriere = false;
                return;
            }
            zeigen(neu == termineKnopf ? termine : neu == jobsKnopf ? jobs : konto);
        });
        setSpacing(10);
        setPadding(new Insets(15));
        VBox.setVgrow(inhalt, Priority.ALWAYS);
        getChildren().addAll(kopf, inhalt);
        gruppe.selectToggle(termineKnopf);
    }

    // Meldet jeden Wechsel des Reiters an die Schnellnavigation (null = niemand hört zu).
    private java.util.function.Consumer<Navigationsziel> reiterListener;

    /** Die Navigationsleiste hört auf den Reiter: Sie markiert den passenden Eintrag der Liste Arbeit. */
    void beiReiterwechsel(java.util.function.Consumer<Navigationsziel> listener) {
        this.reiterListener = listener;
    }

    /** Springt auf den Reiter (Einsätze, Job-Profile, Stundenkonto); ungespeicherte Änderungen fragt der normale Wechsel ab. */
    void reiterOeffnen(Navigationsziel ziel) {
        wechseln(switch (ziel) {
            case ARBEIT_JOBPROFILE -> jobsKnopf;
            case ARBEIT_STUNDENKONTO -> kontoKnopf;
            default -> termineKnopf;
        });
    }

    /** Seitenwechsel und Fenster schließen: Die sichtbare Ansicht (Einsätze oder Job-Profile) fragt bei Änderungen. */
    @Override
    public boolean verlassenErlaubt() {
        return aktuelle == null || verlassenOk();
    }

    private boolean verlassenOk() {
        return aktuelle == termine ? termine.verlassenOk() : aktuelle == jobs ? jobs.verlassenOk() : konto.verlassenOk();
    }

    /**
     * "Job-Profil einrichten" im leeren Stundenkonto: wechselt in den Tab "Job-Profile" und öffnet dort ein vorhandenes
     * Gehalt-Profil ohne vereinbarte Stunden zum Bearbeiten, sonst das Formular zum Hinzufügen.
     */
    private void jobProfilEinrichten() {
        wechseln(jobsKnopf);
        jobs.einrichtenOeffnen();
    }

    private void zeigen(HBox ansicht) {
        aktuelle = ansicht;
        if (reiterListener != null) {
            reiterListener.accept(ansicht == termine ? Navigationsziel.ARBEIT_EINSAETZE
                    : ansicht == jobs ? Navigationsziel.ARBEIT_JOBPROFILE : Navigationsziel.ARBEIT_STUNDENKONTO);
        }
        inhalt.getChildren().setAll(ansicht);
        VBox.setVgrow(ansicht, Priority.ALWAYS);
        // Jobs können sich geändert haben: Filter, Formular und Tabelle laden neu.
        if (ansicht == termine) {
            termine.aktualisieren();
        } else if (ansicht == jobs) {
            jobs.aktualisieren();
        } else {
            konto.aktualisieren();
        }
    }

    private void wechseln(ToggleButton knopf) {
        if (gruppe.getSelectedToggle() != knopf) {
            gruppe.selectToggle(knopf);
        }
    }
}
