package de.studienplaner.ui;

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
 * Der Lern-Timer als Stoppuhr (Seite „Lern-Timer“ und Widget, beide mit derselben {@link TimerSteuerung}): Auswahl „Wähle eine Option“ (offene
 * Sache von heute oder überfällig, sonst „Lernzeit“ mit Modul), die {@link Stoppuhr}, runde Knöpfe Start, Pause, Stopp. Nach dem Stopp die kurze
 * Frage mit Speichern, bei einer offenen Sache „Fertig“ und „Bis Seite/Aufgabe“, und „Verwerfen“. Kompakt (Widget): kleinere Uhr, nur Symbole
 * (Text im Tooltip), alles bleibt sichtbar.
 */
final class TimerKarte extends VBox {

    /** Eintrag „Lernzeit“ im Dropdown (keine offene Sache). */
    private static final OffeneSache LERNZEIT = new OffeneSache(null, null, ProduktivText.LERNZEIT, "", null, null, null, false);
    private static final String PLAY = "M8 5v14l11-7z";
    private static final String PAUSE = "M6 5h4v14H6z M14 5h4v14h-4z";
    private static final String STOPP = "M6 6h12v12H6z";

    private final TimerSteuerung steuerung;
    private final Supplier<Long> profil;
    private final boolean kompakt;
    private final ComboBox<OffeneSache> sache = new ComboBox<>();
    private final ComboBox<ModulZeile> modul = new ComboBox<>();
    private final Stoppuhr uhr;
    private final Button start;
    private final Button pause;
    private final Button stopp;
    private final VBox frage = new VBox(6);
    private final Formularbausteine.GrundKnopf startGrund;
    private final Runnable aktualisieren = this::anzeigen;

    /**
     * @param profil das geöffnete Profil (null = keins; dann kann man nicht starten)
     */
    TimerKarte(TimerSteuerung steuerung, Supplier<Long> profil, boolean kompakt) {
        super(kompakt ? 6 : 12);
        this.steuerung = steuerung;
        this.profil = profil;
        this.kompakt = kompakt;
        getStyleClass().add("timer-karte");
        setAlignment(Pos.TOP_CENTER);
        uhr = new Stoppuhr(kompakt ? 96 : 220);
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
                return (s.ueberfaellig() ? "Überfällig: " : "") + text + (s.stand() == null ? "" : " (" + s.stand() + ")");
            }

            @Override
            public OffeneSache fromString(String t) {
                return null;
            }
        });
        sache.setMaxWidth(kompakt ? Double.MAX_VALUE : 420);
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
        Formularbausteine.platzhalterAuswahl(modul, "Modul");
        modul.setMaxWidth(kompakt ? Double.MAX_VALUE : 420);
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
        getChildren().addAll(sache, modul, uhr, knoepfe, frage);
        steuerung.beobachten(aktualisieren);
        // nur angemeldet, solange die Karte in einer Szene steht (Seite verlassen, Widget zu: kein Beobachter bleibt hängen)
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

    /** Ein runder Knopf mit Symbol; in der App mit Text daneben, im Widget nur das Symbol (Text im Tooltip). */
    private Button knopf(String text, String pfad, String klasse) {
        SVGPath symbol = new SVGPath();
        symbol.setContent(pfad);
        symbol.getStyleClass().add("timer-symbol");
        Button b = new Button(kompakt ? "" : text, symbol);
        b.setContentDisplay(kompakt ? ContentDisplay.GRAPHIC_ONLY : ContentDisplay.LEFT);
        b.getStyleClass().addAll("timer-knopf", klasse);
        b.setTooltip(TooltipFabrik.geteilt(text));
        b.setAccessibleText(text);
        return b;
    }

    /** Beim Entfernen der Karte (Seite verlassen, Widget zu) den Beobachter abmelden. */
    void abmelden() {
        steuerung.nichtMehrBeobachten(aktualisieren);
    }

    /** Offene Sachen und Module neu holen (Profilwechsel, Minutentakt des Widgets). */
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
    }

    private boolean lernzeit() {
        return sache.getValue() == LERNZEIT;
    }

    private void starten() {
        String grund = startGrund.fehler();
        if (grund != null) {
            FehlerKonzept.amKnopf(grund, startGrund);
            return;
        }
        try {
            steuerung.starten(profil.get(), lernzeit() ? modul.getValue().id() : null, lernzeit() ? null : sache.getValue());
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
        String grund = profil.get() == null ? "Öffne zuerst ein Profil." : sache.getValue() == null ? ProduktivText.ERST_WAEHLEN
                : lernzeit() && modul.getValue() == null ? ProduktivText.MODUL_WAEHLEN : null;
        startGrund.setFehler(da ? null : grund);
        Formularbausteine.sichtbar(startGrund, !da);
        Formularbausteine.sichtbar(pause, da && !fragt);
        Formularbausteine.sichtbar(stopp, da && !fragt);
        String pauseText = laeuft ? ProduktivText.PAUSE : ProduktivText.WEITER;
        ((SVGPath) pause.getGraphic()).setContent(laeuft ? PAUSE : PLAY);
        if (!kompakt) {
            pause.setText(pauseText);
        }
        pause.setTooltip(TooltipFabrik.geteilt(pauseText));
        pause.setAccessibleText(pauseText);
        frage.getChildren().clear();
        if (fragt) {
            frageZeigen();
        }
    }

    private void frageZeigen() {
        LernTimer t = steuerung.timer().orElseThrow();
        String modulName = steuerung.dienst().modulName(t.profilId(), t.modulId());
        Label text = new Label(kompakt ? LernTimer.stundenMinuten(steuerung.gestopptMinuten()) + " · " + modulName
                : ProduktivText.gelernt(steuerung.gestopptMinuten(), modulName));
        text.getStyleClass().add("timer-frage");
        text.setWrapText(true);
        text.setMaxWidth(kompakt ? 230 : 420);
        Button speichern = new Button(ProduktivText.SPEICHERN);
        speichern.getStyleClass().add("hauptknopf");
        speichern.setOnAction(e -> speichern(false, null));
        Button weg = new Button(kompakt ? ProduktivText.VERWERFEN : ProduktivText.NICHT_SPEICHERN);
        weg.setTooltip(TooltipFabrik.geteilt(ProduktivText.NICHT_SPEICHERN));
        weg.setOnAction(e -> steuerung.verwerfen());
        FlowPane zeile = new FlowPane(6, 6, speichern, weg);
        zeile.setAlignment(Pos.CENTER);
        zeile.setPrefWrapLength(kompakt ? 230 : 420);
        frage.getChildren().addAll(text, zeile);
        if (t.eintragId() != null) {
            Button fertig = new Button(ProduktivText.FERTIG);
            fertig.setTooltip(TooltipFabrik.neu("Speichert die Lernzeit und hakt die Sache im Kalender ab."));
            fertig.setOnAction(e -> speichern(true, null));
            zeile.getChildren().add(1, fertig);
            TextField bis = new TextField();
            bis.setPromptText(kompakt ? "Bis Seite" : "z. B. Seite 12");
            bis.setPrefColumnCount(kompakt ? 7 : 10);
            Button bisSpeichern = new Button(kompakt ? "Merken" : "Stand speichern");
            bisSpeichern.setTooltip(TooltipFabrik.geteilt("Speichert die Lernzeit und merkt, wie weit du gekommen bist."));
            bisSpeichern.setOnAction(e -> speichern(false, bis.getText()));
            HBox standZeile = kompakt ? new HBox(6, bis, bisSpeichern) : new HBox(6, Formularbausteine.beschriftung(ProduktivText.BIS), bis, bisSpeichern);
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

    void startenFuerTest() {
        starten();
    }
}
