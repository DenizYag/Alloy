package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.TableView;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Das Muster "Statistik ↔ Formular" für Tabellen mit rechtem Feld (320 px): Ohne Formular zeigt das Feld die Statistik der
 * gewählten Zeile (ohne Auswahl eine Übersicht); "Hinzufügen" und ✎ ersetzen sie durch das Formular. Das Formular im
 * Bearbeiten-Modus gehört zur Auswahl der Tabelle ({@link FormularAuswahl}): Eine andere Zeile oder eine aufgehobene Auswahl
 * beendet es, bei ungespeicherten Änderungen erst nach "Änderungen speichern?". Der Neu-Modus bleibt bei einem Leerklick offen.
 * <p>
 * Dieselbe Reihenfolge wie bei den Job-Profilen der Arbeit. Die Klasse kennt keine Fachregeln, nur das Wechselspiel.
 *
 * @param <Z> die Zeile der Tabelle
 */
final class RechtspanelSteuerung<Z> {

    private final TableView<Z> tabelle;
    private final Function<Z, Long> id;
    private final Supplier<Node> uebersicht;
    private final Function<Z, Node> statistik;
    private final TrackerRechts rechts = new TrackerRechts();

    // Das offene Formular (Bearbeiten oder Neu), sonst null; bearbeiteteId ist null im Neu-Modus.
    private TrackerFormular formular;
    private Long bearbeiteteId;
    // true, solange das Programm selbst die Auswahl der Tabelle ändert (der Listener soll dann nichts tun).
    private boolean ignoriere;

    /**
     * @param uebersicht was ohne Auswahl rechts steht (nie leer)
     * @param statistik  was rechts zur gewählten Zeile steht
     */
    RechtspanelSteuerung(TableView<Z> tabelle, Function<Z, Long> id, Supplier<Node> uebersicht,
                         Function<Z, Node> statistik) {
        this.tabelle = tabelle;
        this.id = id;
        this.uebersicht = uebersicht;
        this.statistik = statistik;
        tabelle.getSelectionModel().selectedItemProperty().addListener((o, alt, neu) -> auswahlGeaendert(neu));
    }

    TrackerRechts rechts() {
        return rechts;
    }

    boolean formularOffen() {
        return formular != null;
    }

    Long bearbeiteteId() {
        return bearbeiteteId;
    }

    /** Zeigt die Statistik der Auswahl bzw. die Übersicht (nur ohne offenes Formular). */
    void anzeigen() {
        if (formular != null) {
            return;
        }
        Z gewaehlt = tabelle.getSelectionModel().getSelectedItem();
        rechts.zeige(gewaehlt == null ? uebersicht.get() : statistik.apply(gewaehlt));
    }

    /** Lädt die Zeilen neu; die Auswahl bleibt, solange es die Zeile gibt und kein Formular offen ist. */
    void laden(List<Z> zeilen) {
        Z vorher = tabelle.getSelectionModel().getSelectedItem();
        // Mit offenem Formular bleibt die bearbeitete Zeile gewählt, sonst die bisherige Auswahl.
        Long merke = formular != null ? bearbeiteteId : (vorher == null ? null : id.apply(vorher));
        ignoriere = true;
        try {
            tabelle.getItems().setAll(zeilen);
            tabelle.getSelectionModel().clearSelection();
            if (merke != null) {
                zeilen.stream().filter(z -> Objects.equals(id.apply(z), merke)).findFirst()
                        .ifPresent(tabelle.getSelectionModel()::select);
            }
        } finally {
            ignoriere = false;
        }
        anzeigen();
    }

    /**
     * Darf der Aufrufer ein Formular für {@code zeilenId} (null = Neu) aufbauen? Nein, wenn genau dieses Formular schon
     * offen ist (nichts wird neu geladen, die Eingaben bleiben) oder der Nutzer in der Rückfrage abbricht.
     */
    boolean darfOeffnen(Long zeilenId) {
        if (formular != null && zeilenId != null && Objects.equals(bearbeiteteId, zeilenId)) {
            return false;
        }
        return formular == null || aenderungenOk();
    }

    /** Zeigt das Formular rechts; die Zeile {@code zeilenId} bleibt gewählt (null = Neu: nichts gewählt). */
    void zeigeFormular(TrackerFormular neu, Long zeilenId) {
        formular = neu;
        bearbeiteteId = zeilenId;
        auswahlSetzen(zeilenId);
        Node knoten = neu.knoten();
        if (knoten instanceof javafx.scene.layout.Region region) {
            region.setPadding(new Insets(10));
        }
        rechts.zeige(knoten);
    }

    /** Nach Speichern, Abbrechen oder Löschen: kein Formular, nichts gewählt, die Statistik kommt zurück. */
    void beenden() {
        formular = null;
        bearbeiteteId = null;
        ignoriere = true;
        try {
            tabelle.getSelectionModel().clearSelection();
        } finally {
            ignoriere = false;
        }
        anzeigen();
    }

    /** Seitenwechsel und Fenster schließen: bei Änderungen "Änderungen speichern?". */
    boolean verlassenOk() {
        if (!aenderungenOk()) {
            return false;
        }
        formular = null;
        bearbeiteteId = null;
        return true;
    }

    private boolean aenderungenOk() {
        if (formular == null || !formular.hatAenderungen()) {
            return true;
        }
        return FormularAuswahl.speichernOderBleiben(formular::speichern);
    }

    /**
     * Runde 13c (Master-Detail): Steht eine Zeile im Formular, lädt ein einfacher Klick auf eine andere Zeile diese über
     * {@code bearbeiten} (dasselbe wie ✎; es fragt über {@link #darfOeffnen} bei Änderungen). Ohne diesen Aufruf schließt eine andere
     * Zeile das Formular wie bisher.
     */
    void beiAuswahlBearbeiten(java.util.function.Consumer<Z> bearbeiten) {
        this.bearbeiten = bearbeiten;
    }

    private java.util.function.Consumer<Z> bearbeiten;

    private void auswahlGeaendert(Z neu) {
        if (ignoriere) {
            return;
        }
        Long neueId = neu == null ? null : id.apply(neu);
        boolean aenderungen = formular != null && formular.hatAenderungen();
        FormularAuswahl.Folge folge = bearbeiten == null ? FormularAuswahl.folge(formular != null, bearbeiteteId, neueId, aenderungen)
                : FormularAuswahl.folgeMitLaden(formular != null, bearbeiteteId, neueId, aenderungen);
        switch (folge) {
            case NICHTS -> anzeigen();
            case LADEN, FRAGEN_UND_LADEN -> FormularAuswahl.ladenOderZurueck(() -> bearbeiteteId, () -> bearbeiten.accept(neu), this::auswahlSetzen);
            case ZURUECKSETZEN -> schliessen();
            case FRAGEN -> {
                if (FormularAuswahl.speichernOderBleiben(formular::speichern)) {
                    // Das Speichern hat die Tabelle meist neu geladen: die neue Zeile über ihre Id wieder wählen.
                    schliessen();
                    if (neu != null) {
                        auswahlSetzen(id.apply(neu));
                        anzeigen();
                    }
                } else {
                    Long zurueck = bearbeiteteId;
                    Platform.runLater(() -> auswahlSetzen(zurueck));
                }
            }
        }
    }

    private void schliessen() {
        formular = null;
        bearbeiteteId = null;
        anzeigen();
    }

    private void auswahlSetzen(Long zeilenId) {
        ignoriere = true;
        try {
            tabelle.getSelectionModel().clearSelection();
            if (zeilenId != null) {
                tabelle.getItems().stream().filter(z -> Objects.equals(id.apply(z), zeilenId)).findFirst()
                        .ifPresent(tabelle.getSelectionModel()::select);
            }
        } finally {
            ignoriere = false;
        }
    }
}
