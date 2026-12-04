package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.LernTimer;
import de.studienplaner.service.LernTimerService.OffeneSache;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.ProduktivText;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Der Lern-Timer als Stoppuhr (Seite „Lern-Timer“, mit der {@link TimerSteuerung}): Auswahl „Wähle eine Option“ (offene
 * Sache von heute oder überfällig, sonst „Lernzeit“ mit Modul), die {@link Stoppuhr}, runde Knöpfe Start, Pause, Stopp. Nach dem Stopp die kurze
 * Frage mit Speichern, bei einer offenen Sache „Fertig“ und „Bis Seite/Aufgabe“, und „Verwerfen“.
 */
final class TimerKarte extends VBox {

    /** Eintrag „Lernzeit“ im Dropdown (keine offene Sache). */
    private static final OffeneSache LERNZEIT = new OffeneSache(null, null, ProduktivText.LERNZEIT, "", null, null, null, false);
    private static final String PLAY = "M8 5v14l11-7z";
    private static final String PAUSE = "M6 5h4v14H6z M14 5h4v14h-4z";
    private static final String STOPP = "M6 6h12v12H6z";

    private final TimerSteuerung steuerung;
    private final Supplier<Long> profil;
    private final ComboBox<OffeneSache> sache = new ComboBox<>();
    private final ComboBox<ModulZeile> modul = new ComboBox<>();
    private final Stoppuhr uhr;
    private final Button start;
    private final Button pause;
    private final Button stopp;
    private final VBox frage = new VBox(6);
    private final Formularbausteine.GrundKnopf startGrund;
    private final Runnable aktualisieren = this::anzeigen;
    /** Runde 14 (B6): Pomodoro-Schalter, Phase („Fokus · Runde 2 von 4 · noch 12:30“) und Tagesziel mit Balken. */
    private final SchalterZelle pomodoroSchalter = new SchalterZelle(ProduktivText.POMODORO);
    private final Label phase = new Label();
    private final Label tageszielText = new Label();
    private final javafx.scene.control.ProgressBar tageszielBalken = new javafx.scene.control.ProgressBar(0);
    private final VBox tageszielBox = new VBox(4, tageszielText, tageszielBalken);
    private final Button zahnrad = new Button(ProduktivText.ZAHNRAD);
    private int heuteGespeichert;
    private int tagesziel;

    /**
     * @param profil das geöffnete Profil (null = keins; dann kann man nicht starten)
     */
    TimerKarte(TimerSteuerung steuerung, Supplier<Long> profil) {
        super(12);
        this.steuerung = steuerung;
        this.profil = profil;
        getStyleClass().add("timer-karte");
        setAlignment(Pos.TOP_CENTER);
        uhr = new Stoppuhr(220);
        start = knopf(ProduktivText.START, PLAY, "timer-start");
        pause = knopf(ProduktivText.PAUSE, PAUSE, "timer-pause");
        stopp = knopf(ProduktivText.STOPP, STOPP, "timer-stopp");
        sache.setConverter(new StringConverter<>() {
            @Override
            public String toString(OffeneSache s) {
                if (s == null) {
                    return "";
                }
                String text = s.titel() + (s.modulName() == null || s.titel().contains(s.modulName()) ? "" : " · " + s.modulName());
                return (s.ueberfaellig() ? Sprache.t("Überfällig: ", "Overdue: ") : "") + text + (s.stand() == null ? "" : " (" + s.stand() + ")");
            }

            @Override
            public OffeneSache fromString(String t) {
                return null;
            }
        });
        sache.setMaxWidth(420);
        Formularbausteine.platzhalterAuswahl(sache, ProduktivText.WAS_LERNEN);
        modul.setConverter(new StringConverter<>() {
            @Override
            public String toString(ModulZeile m) {
                return m == null ? "" : m.name();
            }

            @Override
            public ModulZeile fromString(String t) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(modul, Sprache.t("Modul", "Module"));
        modul.setMaxWidth(420);
        sache.valueProperty().addListener((o, a, n) -> anzeigen());
        modul.valueProperty().addListener((o, a, n) -> anzeigen());
        start.setOnAction(e -> starten());
        startGrund = new Formularbausteine.GrundKnopf(start);
        pause.setOnAction(e -> {
            if (steuerung.timer().map(LernTimer::laeuft).orElse(false)) {
                steuerung.pausieren();
            } else {
                steuerung.fortsetzen();
            }
        });
        stopp.setOnAction(e -> steuerung.stoppen());
        HBox knoepfe = new HBox(10, startGrund, pause, stopp);
        knoepfe.setAlignment(Pos.CENTER);
        frage.setAlignment(Pos.CENTER);
        pomodoroSchalter.setTooltip(TooltipFabrik.geteilt(ProduktivText.POMODORO_TIPP));
        pomodoroSchalter.selectedProperty().set(steuerung.pomodoro().isPresent());
        pomodoroSchalter.selectedProperty().addListener((o, a, an) -> {
            Long p = profil.get();
            if (an == steuerung.pomodoro().isPresent()) {
                return;
            }
            steuerung.pomodoroSetzen(an && p != null ? steuerung.dienst().pomodoro(p) : null);
        });
        phase.getStyleClass().add("timer-phase");
        tageszielText.getStyleClass().add("timer-tagesziel");
        tageszielText.setTooltip(TooltipFabrik.geteilt(ProduktivText.TAGESZIEL_TIPP));
        tageszielBalken.getStyleClass().add("timer-tagesziel-balken");
        tageszielBalken.setMaxWidth(260);
        tageszielBox.setAlignment(Pos.CENTER);
        // Runde 15: rechts neben dem Schalter das Zahnrad mit dem kleinen Fenster für Pomodoro und Tagesziel
        zahnrad.getStyleClass().add("symbol-knopf");
        zahnrad.setTooltip(TooltipFabrik.geteilt(ProduktivText.ZAHNRAD_TIPP));
        zahnrad.setAccessibleText(ProduktivText.ZAHNRAD_TIPP);
        zahnrad.setOnAction(e -> einstellungenOeffnen());
        HBox pomodoroZeile = new HBox(8, pomodoroSchalter, zahnrad);
        pomodoroZeile.setAlignment(Pos.CENTER);
        getChildren().addAll(sache, modul, pomodoroZeile, uhr, phase, knoepfe, frage, tageszielBox);
        steuerung.beobachten(aktualisieren);
        // nur angemeldet, solange die Karte in einer Szene steht (Seite verlassen: kein Beobachter bleibt hängen)
        sceneProperty().addListener((o, alt, neu) -> {
            if (neu == null) {
                steuerung.nichtMehrBeobachten(aktualisieren);
            } else {
                steuerung.beobachten(aktualisieren);
                anzeigen();
            }
        });
        listenLaden();
        anzeigen();
    }

    /** Ein runder Knopf mit Symbol und Text daneben. */
    private Button knopf(String text, String pfad, String klasse) {
        SVGPath symbol = new SVGPath();
        symbol.setContent(pfad);
        symbol.getStyleClass().add("timer-symbol");
        Button b = new Button(text, symbol);
        b.setContentDisplay(ContentDisplay.LEFT);
        b.getStyleClass().addAll("timer-knopf", klasse);
        b.setTooltip(TooltipFabrik.geteilt(text));
        b.setAccessibleText(text);
        return b;
    }

    /** Beim Entfernen der Karte (Seite verlassen) den Beobachter abmelden. */
    void abmelden() {
        steuerung.nichtMehrBeobachten(aktualisieren);
    }

    /** Offene Sachen und Module neu holen (Profilwechsel). */
    void listenLaden() {
        Long p = profil.get();
        OffeneSache vorher = sache.getValue();
        List<OffeneSache> liste = new ArrayList<>();
        if (p != null) {
            liste.addAll(steuerung.dienst().offeneSachen(p));
        }
        liste.add(LERNZEIT);
        sache.getItems().setAll(liste);
        sache.setValue(vorher != null && liste.contains(vorher) ? vorher : null); // nichts vorgewählt: man wählt bewusst
        modul.getItems().setAll(p == null ? List.of() : steuerung.dienst().lernModule(p));
        heuteGespeichert = p == null ? 0 : steuerung.dienst().heuteGelerntMinuten(p);
        tagesziel = p == null ? 0 : steuerung.dienst().tageszielMinuten(p);
    }

    private boolean lernzeit() {
        return sache.getValue() == LERNZEIT;
    }

    /** Runde 15: das kleine Fenster des Zahnrads; danach gelten Tagesziel und (bei eingeschaltetem Pomodoro) die neuen Zeiten sofort. */
    private void einstellungenOeffnen() {
        Long p = profil.get();
        if (p == null || !new TimerEinstellungen(steuerung.dienst(), p).zeigen(getScene() == null ? null : getScene().getWindow())) {
            return;
        }
        if (steuerung.pomodoro().isPresent()) {
            steuerung.pomodoroSetzen(steuerung.dienst().pomodoro(p));
        }
        listenLaden();
        anzeigen();
    }

    private void starten() {
        String grund = startGrund.fehler();
        if (grund != null) {
            FehlerKonzept.amKnopf(grund, startGrund);
            return;
        }
        try {
            // Runde 15: das Modul ist bei „Lernzeit“ freiwillig; eine offene Sache bringt ihr Modul selbst mit
            steuerung.starten(profil.get(), lernzeit() && modul.getValue() != null ? modul.getValue().id() : null, lernzeit() ? null : sache.getValue());
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), startGrund);
        }
    }

    private void anzeigen() {
        boolean da = steuerung.timer().isPresent();
        boolean laeuft = steuerung.timer().map(LernTimer::laeuft).orElse(false);
        boolean fragt = steuerung.frageOffen();
        uhr.setzen(steuerung.millis(), laeuft);
        sache.setDisable(da);
        modul.setDisable(da);
        Formularbausteine.sichtbar(modul, !da && lernzeit());
        String grund = profil.get() == null ? Sprache.t("Öffne zuerst ein Profil.", "Open a profile first.") : sache.getValue() == null ? ProduktivText.ERST_WAEHLEN : null;
        startGrund.setFehler(da ? null : grund);
        Formularbausteine.sichtbar(startGrund, !da);
        Formularbausteine.sichtbar(pause, da && !fragt);
        Formularbausteine.sichtbar(stopp, da && !fragt);
        String pauseText = laeuft ? ProduktivText.PAUSE : ProduktivText.WEITER;
        ((SVGPath) pause.getGraphic()).setContent(laeuft ? PAUSE : PLAY);
        pause.setText(pauseText);
        pause.setTooltip(TooltipFabrik.geteilt(pauseText));
        pause.setAccessibleText(pauseText);
        frage.getChildren().clear();
        if (fragt) {
            frageZeigen();
        }
        pomodoroAnzeigen(laeuft);
    }

    /** Runde 14 (B6): Phase und Tagesziel; die laufende (noch nicht gespeicherte) Zeit des Timers zählt im Tagesziel mit. */
    private void pomodoroAnzeigen(boolean laeuft) {
        if (pomodoroSchalter.isSelected() != steuerung.pomodoro().isPresent()) {
            pomodoroSchalter.setSelected(steuerung.pomodoro().isPresent());
        }
        Long pauseRest = steuerung.pauseRestMillis();
        String text = steuerung.pomodoro().map(p -> pauseRest != null ? ProduktivText.pause(pauseRest)
                : laeuft ? ProduktivText.fokus(p.runde(steuerung.millis()), p.runden(), p.fokusRestMillis(steuerung.millis())) : "").orElse("");
        phase.setText(text);
        Formularbausteine.sichtbar(phase, !text.isEmpty());
        de.studienplaner.service.Pomodoro.Tagesziel z = new de.studienplaner.service.Pomodoro.Tagesziel(
                heuteGespeichert + (int) (steuerung.millis() / 60_000), tagesziel);
        tageszielText.setText(ProduktivText.tagesziel(z));
        tageszielBalken.setProgress(z.anteil());
        Formularbausteine.sichtbar(tageszielBox, z.an());
    }

    private void frageZeigen() {
        LernTimer t = steuerung.timer().orElseThrow();
        String modulName = steuerung.dienst().modulName(t.profilId(), t.modulId());
        Label text = new Label(ProduktivText.gelernt(steuerung.gestopptMinuten(), modulName));
        text.getStyleClass().add("timer-frage");
        text.setWrapText(true);
        text.setMaxWidth(420);
        Button speichern = new Button(ProduktivText.SPEICHERN);
        speichern.getStyleClass().add("hauptknopf");
        speichern.setOnAction(e -> speichern(false, null));
        Button weg = new Button(ProduktivText.NICHT_SPEICHERN);
        weg.setTooltip(TooltipFabrik.geteilt(ProduktivText.NICHT_SPEICHERN));
        weg.setOnAction(e -> steuerung.verwerfen());
        FlowPane zeile = new FlowPane(6, 6, speichern, weg);
        zeile.setAlignment(Pos.CENTER);
        zeile.setPrefWrapLength(420);
        frage.getChildren().addAll(text, zeile);
        if (t.eintragId() != null) {
            Button fertig = new Button(ProduktivText.FERTIG);
            fertig.setTooltip(TooltipFabrik.neu(Sprache.t("Speichert die Lernzeit und hakt die Sache im Kalender ab.", "Saves the study time and ticks the item off in the calendar.")));
            fertig.setOnAction(e -> speichern(true, null));
            zeile.getChildren().add(1, fertig);
            TextField bis = new TextField();
            bis.setPromptText(Sprache.t("z. B. Seite 12", "e.g. page 12"));
            bis.setPrefColumnCount(10);
            Button bisSpeichern = new Button(AnsichtText.STAND_SPEICHERN);
            bisSpeichern.setTooltip(TooltipFabrik.geteilt(Sprache.t("Speichert die Lernzeit und merkt, wie weit du gekommen bist.", "Saves the study time and remembers how far you got.")));
            bisSpeichern.setOnAction(e -> speichern(false, bis.getText()));
            HBox standZeile = new HBox(6, Formularbausteine.beschriftung(ProduktivText.BIS), bis, bisSpeichern);
            standZeile.setAlignment(Pos.CENTER);
            frage.getChildren().add(standZeile);
        }
    }

    private void speichern(boolean fertig, String stand) {
        LernTimer t = steuerung.timer().orElse(null);
        if (t == null) {
            return;
        }
        String modulName = steuerung.dienst().modulName(t.profilId(), t.modulId());
        try {
            int minuten = steuerung.speichern(fertig, stand);
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, ProduktivText.gespeichert(minuten, modulName));
            listenLaden();
            anzeigen(); // Tagesziel mit der eben gespeicherten Zeit
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), startGrund);
        }
    }

    // ---------- Tests

    ComboBox<OffeneSache> sacheFuerTest() {
        return sache;
    }

    ComboBox<ModulZeile> modulFuerTest() {
        return modul;
    }

    Label zeitFuerTest() {
        return uhr.zeitLabel();
    }

    VBox frageFuerTest() {
        return frage;
    }

    Button zahnradFuerTest() {
        return zahnrad;
    }

    SchalterZelle pomodoroFuerTest() {
        return pomodoroSchalter;
    }

    Label phaseFuerTest() {
        return phase;
    }

    Label tageszielFuerTest() {
        return tageszielText;
    }

    void startenFuerTest() {
        starten();
    }
}
