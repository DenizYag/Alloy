package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.service.EintragZeile;
import de.studienplaner.service.IcsText;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.ModulAuswahl;
import de.studienplaner.service.ModulZeile;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;

/**
 * Das Panel links im Kalender für einen importierten Termin (Kalender-Import ICS): Titel, Zeit und Ort stehen nur als Text (sie kommen aus der Datei und
 * ändern sich nur durch einen neuen Import, der Service lehnt jede andere Änderung ab). Änderbar sind das Modul und "Anwesenheitspflicht"; löschen geht mit
 * Rückfrage. Ändert sich das Modul und gibt es weitere Termine dieses Typs, fragt das Panel "Für alle n Termine dieses Typs übernehmen?" (Ja ist Standard,
 * "Nur diesen"). Die Oberfläche rechnet nichts: Sie ruft {@link KalenderService#importZuordnen}, {@link KalenderService#eintragLoeschen} und für alle gleichen
 * Termine {@link AlleZuordnen} (Kalender-Import-Service, der dabei die Zuordnung lernt).
 */
final class ImportTerminPanel extends VBox {

    private record Wahl(Long id, String text) {
    }

    private final KalenderService kalender;
    private final EintragZeile zeile;
    private final Runnable fertig;
    private final ComboBox<Wahl> modul = new ComboBox<>();
    private final SchalterZelle blockiert = new SchalterZelle(); // "Anwesenheitspflicht" (intern: blockiert die Lernzeit)
    private final Wahl keinModul = new Wahl(null, IcsText.MODUL_KEINEM);
    private final Long modulVorher;
    private final boolean blockiertVorher;
    private final Button speichern = new Button(IcsText.PANEL_SPEICHERN);
    private AlleZuordnen alle;

    /** Alle Termine dieses Typs (gleiche Quelle, gleicher Titelkern) einem Modul zuordnen und die Zuordnung lernen. */
    interface AlleZuordnen {
        /** Die Ids der Termine dieses Typs (der Termin selbst gehört dazu). */
        List<Long> gleiche(Long eintragId);

        void zuordnen(Long eintragId, Long modulId);
    }

    /** Die Rückfrage "Für alle n Termine" (Titel, Text, Ja, Nein); Tests ersetzen sie. */
    static java.util.function.Function<String[], Boolean> alleFrage = t -> Formularbausteine.bestaetigen(t[0], t[1], t[2], t[3]);

    void alleSetzen(AlleZuordnen alle) {
        this.alle = alle;
    }

    /**
     * @param quelle  "Stine" oder "Moodle" (für den Hinweis "Importiert aus ...")
     * @param fertig  nach Speichern, Löschen oder Abbrechen
     */
    ImportTerminPanel(KalenderService kalender, List<ModulZeile> module, EintragZeile zeile, String quelle, Runnable fertig, Runnable abbrechen) {
        super(8);
        this.kalender = kalender;
        this.zeile = zeile;
        this.fertig = fertig;
        setPadding(new Insets(0, 10, 0, 0));
        ModulAuswahl.Ergebnis auswahl = ModulAuswahl.fuer(module.stream().map(m -> new ModulAuswahl.Modul(m.id(), m.name(), m.status() == ModulStatus.BESTANDEN)).toList(),
                zeile.modulId());
        modul.getItems().add(keinModul);
        auswahl.module().forEach(m -> modul.getItems().add(new Wahl(m.id(), m.name())));
        modul.setConverter(new StringConverter<>() {
            @Override
            public String toString(Wahl w) {
                return w == null ? "" : w.text();
            }

            @Override
            public Wahl fromString(String t) {
                return null;
            }
        });
        modul.setMaxWidth(Double.MAX_VALUE);
        modulVorher = zeile.modulId();
        modul.setValue(modul.getItems().stream().filter(w -> java.util.Objects.equals(w.id(), modulVorher)).findFirst().orElse(keinModul));
        blockiertVorher = kalender.blockiertLernzeit(zeile.id());
        blockiert.setSelected(blockiertVorher);
        blockiert.setTooltip(TooltipFabrik.geteilt(IcsText.anwesenheitTipp(blockiertVorher)));
        blockiert.selectedProperty().addListener((o, alt, an) -> blockiert.setTooltip(TooltipFabrik.geteilt(IcsText.anwesenheitTipp(an))));
        if (auswahl.gesperrt()) {
            modul.setDisable(true);
            modul.setTooltip(TooltipFabrik.geteilt(ModulAuswahl.BESTANDEN_GRUND));
        }

        Label zeitLabel = text(zeitText(zeile));
        Label ort = text(zeile.ort() == null || zeile.ort().isBlank() ? "" : zeile.ort());
        Label herkunft = text(IcsText.quelleImTooltip(quelle));
        herkunft.getStyleClass().add("optionen-erklaerung");
        Label titel = Formularbausteine.beschriftung(zeile.titel());
        titel.setWrapText(true);
        getChildren().addAll(Formularbausteine.ueberschrift(IcsText.PANEL_TITEL), titel, zeitLabel);
        if (!ort.getText().isEmpty()) {
            getChildren().add(ort);
        }
        getChildren().add(herkunft);
        getChildren().addAll(Formularbausteine.beschriftung(IcsText.PANEL_MODUL), modul);
        if (zeile.art() == KalenderArt.LEHRVERANSTALTUNG) { // eine Frist hat keine Dauer und blockiert nichts
            HBox pflicht = new HBox(8, Formularbausteine.erklaertesLabel(IcsText.ANWESENHEIT, IcsText.ANWESENHEIT_ERKLAERUNG), blockiert);
            pflicht.setAlignment(Pos.CENTER_LEFT);
            getChildren().add(pflicht);
        }
        speichern.getStyleClass().add("hauptknopf");
        speichern.setOnAction(event -> speichern());
        Button loeschen = new Button(IcsText.PANEL_LOESCHEN);
        loeschen.setOnAction(event -> loeschen());
        Button zurueck = new Button(IcsText.LOESCHEN_NEIN);
        zurueck.setOnAction(event -> abbrechen.run());
        HBox knoepfe = new HBox(8, speichern, loeschen, zurueck);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        getChildren().add(knoepfe);
    }

    private static Label text(String inhalt) {
        Label label = new Label(inhalt);
        label.setWrapText(true);
        label.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        return label;
    }

    private static String zeitText(EintragZeile z) {
        var e = z.eingabe();
        if (e.faelligDatum() != null) {
            return IcsText.format(e.faelligDatum()) + " " + e.faelligUhrzeit();
        }
        boolean ganztags = e.beginn() != null && e.beginn().equals(java.time.LocalTime.MIN) && e.ende() != null && e.ende().equals(java.time.LocalTime.of(23, 59));
        return IcsText.format(e.startdatum()) + " " + (ganztags ? IcsText.GANZTAEGIG : e.beginn() + "–" + e.ende());
    }

    /** Hat der Nutzer Modul oder Schalter geändert (für die Rückfrage beim Verlassen)? */
    boolean hatAenderungen() {
        return !java.util.Objects.equals(modul.getValue() == null ? null : modul.getValue().id(), modulVorher) || blockiert.isSelected() != blockiertVorher;
    }

    boolean speichern() {
        try {
            Long neu = modul.getValue() == null ? null : modul.getValue().id();
            kalender.importZuordnen(zeile.id(), neu, zeile.art() == KalenderArt.LEHRVERANSTALTUNG && blockiert.isSelected());
            if (alle != null && !java.util.Objects.equals(neu, modulVorher)) {
                int n = alle.gleiche(zeile.id()).size();
                if (n > 1 && alleFrage.apply(new String[] {IcsText.ALLE_TITEL, IcsText.alleFrage(n), IcsText.ALLE_JA, IcsText.ALLE_NEIN})) {
                    alle.zuordnen(zeile.id(), neu);
                }
            }
            fertig.run();
            return true;
        } catch (IllegalArgumentException fehler) {
            FehlerKonzept.amKnopf(fehler.getMessage(), speichern);
            return false;
        }
    }

    private void loeschen() {
        if (Formularbausteine.loeschen(de.studienplaner.service.DialogFrage.kurz(IcsText.PANEL_LOESCHEN_FRAGE, IcsText.NICHT_RUECKGAENGIG))) {
            kalender.eintragLoeschen(zeile.id());
            fertig.run();
        }
    }

    // Für Tests
    ComboBox<?> modulFeld() {
        return modul;
    }

    SchalterZelle blockiertFeld() {
        return blockiert;
    }
}
