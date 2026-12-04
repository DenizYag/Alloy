package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.model.Versuch;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TableCell;
import javafx.scene.control.Tooltip;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.time.LocalDate;

/**
 * Gemeinsame Bausteine der Zell-Editoren (Arbeit/Termine, Klausur-Termin-Import) und des Klicks außerhalb. Prüfungstermine (Klausur-Planer,
 * Klausurübersicht, Versuche) werden nur im Formular geändert (Lauf Nachbesserung 8): dort gibt es keine Zell-Bearbeitung mehr.
 */
final class ZellBearbeitung {

    private ZellBearbeitung() {
    }

    // ---------- Klick außerhalb beendet die Bearbeitung (für ALLE Tabellen) ----------

    /** Der gerade offene Editor einer Zellbearbeitung (höchstens einer) und was ein Klick außerhalb tut. */
    private record Offen(Node editor, Runnable beenden) {
    }

    private static Offen offen;

    /** Meldet einen geöffneten Editor an; {@code beenden} speichert oder verwirft wie bei einem Fokusverlust. */
    static void editorOffen(Node editor, Runnable beenden) {
        offen = new Offen(editor, beenden);
    }

    /** Der Editor ist fertig (gespeichert oder verworfen). */
    static void editorGeschlossen(Node editor) {
        if (offen != null && offen.editor() == editor) {
            offen = null;
        }
    }

    /**
     * Reine Regel: Liegt der Klick außerhalb des Editors? Ein Klick auf den Editor oder einen seiner Teile (Textfeld, Pfeilknopf
     * des Datumspickers) gehört dazu; der aufgeklappte Kalender des Pickers ist ein eigenes Fenster, seine Klicks erreichen die
     * Szene nie. Ein Ziel, das kein Knoten ist (die Szene selbst), und {@code null} zählen als außerhalb.
     */
    static boolean ausserhalb(Object ziel, Node editor) {
        for (Node knoten = ziel instanceof Node n ? n : null; knoten != null; knoten = knoten.getParent()) {
            if (knoten == editor) {
                return false;
            }
        }
        return true;
    }

    /**
     * Wird vom zentralen Klick-Filter der Szene bei jedem Mausklick gerufen (auch ins Leere, wo es keinen Fokuswechsel gibt): Ein
     * Klick außerhalb des offenen Editors beendet die Bearbeitung wie ein Fokusverlust.
     */
    static void klick(Object ziel) {
        Offen aktuell = offen;
        if (aktuell != null && ausserhalb(ziel, aktuell.editor())) {
            offen = null;
            aktuell.beenden().run();
        }
    }

    // ---------- reine Eingabelogik (testbar ohne Oberfläche) ----------

    /** Ort aus dem Eingabefeld: leer = kein Ort (null), sonst getrimmt; über 100 Zeichen wird abgelehnt. */
    static String ortLesen(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String ort = text.strip();
        if (ort.length() > Versuch.MAX_ORT_LAENGE) {
            throw new IllegalArgumentException(Sprache.englisch() ? "The place may have at most " + Versuch.MAX_ORT_LAENGE + " characters." : "Der Ort darf höchstens " + Versuch.MAX_ORT_LAENGE + " Zeichen haben.");
        }
        return ort;
    }

    /** Der Tooltip bearbeitbarer Zellen (in jeder Tabelle derselbe). */
    static final String TIPP = Sprache.t("Doppelklick zum Ändern", "Double-click to edit");

    /**
     * Die EINE Stelle, die eine Zelle als bearbeitbar kennzeichnet (alle Tabellen mit Zellbearbeitung): CSS-Klasse
     * "bearbeitbar" (Hover #F0F7FF, Textcursor) und der Tooltip Sprache.t("Doppelklick zum Ändern", "Double-click to edit") (nach 400 ms). Hat die Zelle schon
     * einen Warn-Tooltip, bleibt dieser (er erklärt das Problem). {@code zusatz} ist ein weiterer Satz im Tooltip
     * (z. B. "Verschoben, ursprünglich Mo 05.10."); null = keiner.
     */
    static void bearbeitbarSetzen(TableCell<?, ?> zelle, boolean ja, String zusatz) {
        zelle.getStyleClass().remove("bearbeitbar");
        Object alt = zelle.getProperties().remove("bearbeitTipp");
        if (alt instanceof Tooltip tipp) {
            Tooltip.uninstall(zelle, tipp);
        }
        if (ja) {
            zelle.getStyleClass().add("bearbeitbar");
            // Erst nach dem Markieren der Warnzellen prüfen, ob dort schon ein Tooltip hängt.
            Platform.runLater(() -> {
                if (zelle.getStyleClass().contains("bearbeitbar") && !zelle.getProperties().containsKey("warnTipp")
                        && !zelle.getProperties().containsKey("bearbeitTipp")) {
                    Tooltip tipp = TooltipFabrik.neu(zusatz == null ? TIPP : TIPP + "\n" + zusatz);
                    Tooltip.install(zelle, tipp);
                    zelle.getProperties().put("bearbeitTipp", tipp);
                }
            });
        }
    }

    /** Ein Datumsfeld für den Editor in einer Zelle (Format TT.MM.JJJJ, tippbar, strenge Prüfung beim Speichern). */
    static DatePicker datumFeld(LocalDate wert) {
        DatePicker feld = new DatePicker(wert);
        feld.setEditable(true);
        feld.setPromptText("TT.MM.JJJJ");
        feld.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate datum) {
                return Datumsformat.datum(datum);
            }

            @Override
            public LocalDate fromString(String text) {
                try {
                    return Datumsformat.datumLesen(text);
                } catch (IllegalArgumentException fehler) {
                    return null;
                }
            }
        });
        feld.getEditor().setText(wert == null ? "" : Datumsformat.datum(wert));
        return feld;
    }

    /** Bei einem Fehler: Die Zelle zeigt 1,5 Sekunden den roten Rahmen. */
    static void fehlerRahmen(TableCell<?, ?> zelle) {
        FehlerZelle.setzen(zelle, true);
        PauseTransition pause = new PauseTransition(Duration.seconds(1.5));
        pause.setOnFinished(event -> FehlerZelle.setzen(zelle, false));
        pause.play();
    }
}
