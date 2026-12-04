package de.studienplaner.ui;

import de.studienplaner.service.DialogFrage;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.Sprache;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.ModulZeile;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.value.ObservableBooleanValue;
import javafx.application.Platform;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.util.Callback;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TableRow;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Kleine Bausteine, die mehrere Ansichten brauchen: Überschriften, Formularraster,
 * Zahlenfelder und Tabellenspalten. So steht derselbe Code nur einmal im Projekt.
 */
final class Formularbausteine {

    // Höchstens drei Ziffern; leer ist erlaubt, damit man ein Feld löschen und neu tippen kann.
    private static final String NUR_ZIFFERN = "\\d{0,3}";
    // Eingabefelder werden höchstens so breit, damit Formulare kompakt bleiben.
    private static final double MAX_FELDBREITE = 400;
    // Feste Breite der Beschriftungsspalte in ALLEN Formularen: So beginnen die Felder überall an
    // derselben Stelle, egal wie lang die Beschriftungen eines Formulars sind.
    private static final double BESCHRIFTUNG_BREITE = 240;
    // Breite der Aktionsspalte pro Symbol-Knopf (✎, ↔, ✕).
    private static final double AKTIONS_BREITE_JE_KNOPF = 32;
    // Höchstbreite der Knopfzeile in Formularen (Speichern, Abbrechen ... Löschen).
    private static final double FORMULAR_KNOPF_BREITE = 560;

    private Formularbausteine() {
        // Nur statische Methoden, kein Objekt nötig.
    }

    /**
     * Sicherheitsabfrage vor gefährlichen Aktionen wie Löschen (Bestätigen oder Abbrechen). Die Frage nach ungespeicherten
     * Änderungen steht nicht hier, sondern im AenderungenDialog. "Abbrechen" ist der Standardknopf: Wer nur Enter drückt,
     * löst nichts aus.
     *
     * @return true nur, wenn der Benutzer ausdrücklich bestätigt hat
     */
    static boolean bestaetigen(String titel, String text, String bestaetigenText) {
        return bestaetigen(titel, text, bestaetigenText, Sprache.t("Abbrechen", "Cancel"));
    }

    /** Ein reiner Hinweis mit "OK" (zum Beispiel beim zweiten Start); wartet, bis er geschlossen ist. */
    static void hinweis(String titel, String text) {
        Alert info = new Alert(Alert.AlertType.INFORMATION, text, ButtonType.OK);
        frageAufbauen(info, DialogFrage.kurz(titel, text));
        info.showAndWait();
    }

    /** Wie oben mit eigenem Text für den ablehnenden Knopf (zum Beispiel "Später"); er bleibt der Standard. */
    static boolean bestaetigen(String titel, String text, String bestaetigenText, String ablehnenText) {
        return bestaetigen(DialogFrage.kurz(titel, text), bestaetigenText, ablehnenText, false);
    }

    /** Runde 13c: Löschen mit Rückfrage: Knöpfe "Löschen" (Gefahr-Stil) und "Abbrechen" (Standard). */
    static boolean loeschen(DialogFrage frage) {
        return bestaetigen(frage, Sprache.t("Löschen", "Delete"), Sprache.t("Abbrechen", "Cancel"), true);
    }

    /** Wie oben, nur die Frage ohne Punkte (zum Beispiel "„Mathe“ löschen?"). */
    static boolean loeschen(String frage) {
        return loeschen(DialogFrage.von(frage));
    }

    /**
     * Runde 13c: die eine Sicherheitsabfrage. Titel = die Frage, darunter höchstens drei Punkte; der ablehnende Knopf ist der
     * Standard (Enter löst nichts aus). {@code gefahr}: der bestätigende Knopf bekommt den Gefahr-Stil (Löschen, Verwerfen).
     *
     * @return true nur, wenn der Benutzer ausdrücklich bestätigt hat
     */
    static boolean bestaetigen(DialogFrage frage, String bestaetigenText, String ablehnenText, boolean gefahr) {
        ButtonType ja = new ButtonType(bestaetigenText, ButtonBar.ButtonData.OK_DONE);
        ButtonType abbrechen = new ButtonType(ablehnenText, ButtonBar.ButtonData.CANCEL_CLOSE);

        Alert abfrage = new Alert(Alert.AlertType.CONFIRMATION, frage.text(), ja, abbrechen);
        frageAufbauen(abfrage, frage);

        // JavaFX macht OK_DONE normalerweise zum Standardknopf. Wir drehen das um
        // und geben "Abbrechen" beim Öffnen auch den Fokus.
        Button jaKnopf = (Button) abfrage.getDialogPane().lookupButton(ja);
        Button abbrechenKnopf = (Button) abfrage.getDialogPane().lookupButton(abbrechen);
        jaKnopf.setDefaultButton(false);
        abbrechenKnopf.setDefaultButton(true);
        if (gefahr) {
            gefahr(abfrage, ja);
        }
        abfrage.setOnShown(event -> abbrechenKnopf.requestFocus());

        // showAndWait() hält an, bis der Dialog geschlossen ist.
        // Optional: leer, wenn das Fenster ohne Knopf geschlossen wurde (z. B. mit X).
        Optional<ButtonType> antwort = abfrage.showAndWait();
        return antwort.isPresent() && antwort.get() == ja;
    }

    /**
     * Runde 13c: der eine Aufbau jeder Rückfrage (auch in AenderungenDialog, EinsatzLoeschen, EntwurfDialoge): dunkles Design, die
     * Frage als Titel (auch im Fensterkopf), darunter die Punkte; kein Kopfbereich, kein Symbol. Stile: dialog-titel, dialog-punkt,
     * dialog-badge, dialog-leise.
     */
    static void frageAufbauen(Dialog<?> dialog, DialogFrage frage) {
        stylen(dialog.getDialogPane()); // Runde 10: dunkles Design auch im Dialog
        dialog.setTitle(frage.titel());
        dialog.setHeaderText(null);
        dialog.setGraphic(null);
        Label titel = new Label(frage.titel());
        titel.getStyleClass().add("dialog-titel");
        titel.setWrapText(true);
        VBox inhalt = new VBox(titel);
        inhalt.getStyleClass().add("dialog-inhalt");
        for (DialogFrage.Punkt punkt : frage.punkte()) {
            Label text = new Label(punkt.text());
            text.setWrapText(true);
            text.getStyleClass().add(punkt.leise() ? "dialog-leise" : "dialog-punkt");
            if (punkt.leise()) {
                inhalt.getChildren().add(text);
                continue;
            }
            Label vorne = new Label(punkt.zahl() == null ? "●" : punkt.zahl());
            vorne.getStyleClass().add(punkt.zahl() == null ? "dialog-punktzeichen" : "dialog-badge");
            vorne.setMinWidth(Region.USE_PREF_SIZE);
            HBox zeile = new HBox(vorne, text);
            zeile.getStyleClass().add("dialog-zeile");
            zeile.setAlignment(Pos.CENTER_LEFT);
            inhalt.getChildren().add(zeile);
        }
        dialog.getDialogPane().setContent(inhalt);
        dialog.getDialogPane().setMinHeight(Region.USE_PREF_SIZE); // Text bricht um und wird nie abgeschnitten
    }

    /**
     * Runde 14 (B7): eine Mitteilung im Stil der Rückfragen (Titel, Punkte mit dialog-badge) mit einer Aktion und „Schließen“ (der Standard), z. B. der
     * Semester-Rückblick mit „Neues Semester planen“.
     *
     * @return true, wenn der Nutzer die Aktion gewählt hat
     */
    static boolean mitteilungMitAktion(DialogFrage frage, String aktionText, String schliessenText) {
        ButtonType aktion = new ButtonType(aktionText, ButtonBar.ButtonData.OK_DONE);
        ButtonType schliessen = new ButtonType(schliessenText, ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert dialog = new Alert(Alert.AlertType.INFORMATION, frage.text(), aktion, schliessen);
        frageAufbauen(dialog, frage);
        return dialog.showAndWait().filter(aktion::equals).isPresent();
    }

    /** Runde 13c (Master-Detail): Liegt das Ziel eines Klicks in einem Knopf (✎, ✕ in der Zeile)? Dann lädt der einfache Klick nichts. */
    static boolean aufKnopf(Object ziel) {
        for (Node n = ziel instanceof Node k ? k : null; n != null; n = n.getParent()) {
            if (n instanceof javafx.scene.control.ButtonBase) {
                return true;
            }
        }
        return false;
    }

    /** Runde 13c: Gefahr-Stil (rot, dazu das Verb im Knopf; nie nur Farbe) für den Knopf einer gefährlichen Aktion. */
    static void gefahr(Dialog<?> dialog, ButtonType knopf) {
        dialog.getDialogPane().lookupButton(knopf).getStyleClass().add("knopf-gefahr");
    }

    /**
     * Rückfrage mit mehreren Knöpfen; der letzte ist der Abbruch und der Standard.
     *
     * @return der Index des gewählten Knopfes, -1 bei Abbrechen oder Schließen
     */
    static int waehlen(String titel, String text, String... knoepfe) {
        List<ButtonType> typen = new java.util.ArrayList<>();
        for (int i = 0; i < knoepfe.length; i++) {
            typen.add(new ButtonType(knoepfe[i], i == knoepfe.length - 1 ? ButtonBar.ButtonData.CANCEL_CLOSE : ButtonBar.ButtonData.OTHER));
        }
        Alert abfrage = new Alert(Alert.AlertType.CONFIRMATION, text, typen.toArray(new ButtonType[0]));
        frageAufbauen(abfrage, DialogFrage.kurz(titel, text));
        abfrage.getDialogPane().setMinWidth(Region.USE_PREF_SIZE);
        typen.forEach(t -> ((Button) abfrage.getDialogPane().lookupButton(t)).setDefaultButton(false));
        Button abbruch = (Button) abfrage.getDialogPane().lookupButton(typen.get(typen.size() - 1));
        abbruch.setDefaultButton(true);
        abfrage.setOnShown(event -> abbruch.requestFocus());
        Optional<ButtonType> antwort = abfrage.showAndWait();
        int index = antwort.map(typen::indexOf).orElse(-1);
        return index == typen.size() - 1 ? -1 : index;
    }

    /**
     * Aktuelles Semester mit Halbjahr, z. B. "S3 WiSe 26/27" (Namensformat: {@link de.studienplaner.service.SemesterName}).
     * Liest nur einfache Felder des Profils, kein LAZY.
     */
    static String semesterMitLage(Studiengang profil) {
        return semesterMitLage(profil, profil.getAktuellesSemester());
    }

    /** Ein beliebiges Semester mit Halbjahr, z. B. "S2 SoSe 27" (heute: die Systemuhr, wie der Planer im Profil). */
    static String semesterMitLage(Studiengang profil, int semester) {
        return de.studienplaner.service.SemesterName.name(semester, profil.getAktuellesSemester(), java.time.LocalDate.now());
    }

    /**
     * Koppelt Sichtbarkeit an eine Bedingung (Binding): visible = wird gezeichnet,
     * managed = belegt Platz. Beide folgen automatisch der Bedingung.
     */
    static void nurSichtbarWenn(ObservableBooleanValue bedingung, Node... elemente) {
        for (Node element : elemente) {
            element.visibleProperty().bind(bedingung);
            element.managedProperty().bind(bedingung);
        }
    }

    /**
     * Spalte mit der laufenden Nummer der Zeile (1, 2, 3 ...). Der Wert kommt nicht aus dem
     * Objekt, sondern aus der Position in der Tabelle (getIndex() beginnt bei 0).
     */
    static <T> TableColumn<T, Void> nummernSpalte(String titel) {
        TableColumn<T, Void> spalte = new TableColumn<>(titel);
        spalte.setSortable(false);
        spalte.setMinWidth(36);
        spalte.setPrefWidth(36);
        spalte.setMaxWidth(36);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(Void wert, boolean leer) {
                super.updateItem(wert, leer);
                // setText ist hier erlaubt: Wir sind selbst die Zelle und setzen ihren Text.
                setText(leer ? null : String.valueOf(getIndex() + 1));
            }
        });
        return spalte;
    }

    /**
     * Ein Knopf in der Aktionsspalte: Symbol, Tooltip, Farbe, Aktion und für welche Zeilen er gilt.
     *
     * @param mitKnopf true = der Knopf erscheint in dieser Zeile (sonst bleibt sein Platz leer)
     */
    record TabellenAktion<T>(String zeichen, String hinweis, String farbe, Consumer<T> aktion,
                             Predicate<T> mitKnopf) {
        /** Knopf in jeder Zeile. */
        TabellenAktion(String zeichen, String hinweis, String farbe, Consumer<T> aktion) {
            this(zeichen, hinweis, farbe, aktion, zeile -> true);
        }
    }

    // Stilklassen der Symbole (Farben stehen NUR in der CSS-Datei): dunkelgrau für Bearbeiten/Verschieben, rot für alles, was
    // etwas entfernt. Der Name "farbe" in TabellenAktion meint diese Klasse.
    static final String SYMBOL_GRAU = "aktion-bearbeiten";
    static final String SYMBOL_ROT = "aktion-loeschen";

    /**
     * Aktionsspalte ganz rechts in einer Tabelle: ✎ (Bearbeiten) und ✕ (Löschen) pro Zeile.
     * Die Spalte zeigt keinen Wert an, deshalb ist ihr Werttyp Void (= "nichts").
     *
     * @param bearbeiten wird mit dem Objekt der Zeile aufgerufen, wenn ✎ geklickt wird
     * @param loeschen   wird mit dem Objekt der Zeile aufgerufen, wenn ✕ geklickt wird
     */
    static <T> TableColumn<T, Void> aktionsSpalte(Consumer<T> bearbeiten, Consumer<T> loeschen) {
        return aktionsSpalte(List.of(
                new TabellenAktion<>(Symbole.BEARBEITEN, Sprache.t("Bearbeiten", "Edit"), SYMBOL_GRAU, bearbeiten),
                new TabellenAktion<>(Symbole.ENTFERNEN, Sprache.t("Löschen", "Delete"), SYMBOL_ROT, loeschen)));
    }

    /**
     * Aktionsspalte mit beliebig vielen Symbol-Knöpfen (z. B. im Planer ✎, ↔ und ✕).
     * Ein Knopf, der in einer Zeile nicht gilt, wird unsichtbar, behält aber seinen Platz:
     * So stehen gleiche Symbole in allen Zeilen genau untereinander.
     */
    static <T> TableColumn<T, Void> aktionsSpalte(List<TabellenAktion<T>> aktionen) {
        TableColumn<T, Void> spalte = new TableColumn<>("");
        spalte.setSortable(false);
        spalte.setReorderable(false);
        TabellenAufbau.rolleSetzen(spalte, TabellenAufbau.Rolle.AKTION);
        // Feste Breite: min = max = bevorzugt. Die übrigen Spalten teilen sich den Rest.
        double breite = AKTIONS_BREITE_JE_KNOPF * aktionen.size() + 8;
        spalte.setMinWidth(breite);
        spalte.setPrefWidth(breite);
        spalte.setMaxWidth(breite);

        // CellFactory: Für jede sichtbare Zeile erzeugt JavaFX eine Zelle. Jede Zelle bekommt
        // ihre eigenen Knöpfe (Knöpfe dürfen nicht zwischen Zellen geteilt werden).
        spalte.setCellFactory(s -> new TableCell<>() {
            private final List<Button> knoepfe = aktionen.stream()
                    .map(a -> symbolKnopf(a.zeichen(), a.hinweis(), a.farbe()))
                    .toList();
            private final HBox zeile = new HBox(2);

            // Initialisierungsblock: läuft einmal beim Erzeugen der Zelle.
            {
                zeile.setAlignment(Pos.CENTER);
                zeile.getChildren().addAll(knoepfe);
                for (int i = 0; i < aktionen.size(); i++) {
                    Consumer<T> aktion = aktionen.get(i).aktion();
                    // getIndex() ist die Zeilennummer; daraus holen wir das Objekt der Zeile.
                    knoepfe.get(i).setOnAction(event -> aktion.accept(getTableView().getItems().get(getIndex())));
                }
            }

            @Override
            protected void updateItem(Void wert, boolean leer) {
                super.updateItem(wert, leer);
                // Leere Zeilen unter dem letzten Eintrag bekommen keine Knöpfe.
                if (leer || getIndex() >= getTableView().getItems().size()) {
                    setGraphic(null);
                    return;
                }
                T objekt = getTableView().getItems().get(getIndex());
                boolean irgendeiner = false;
                for (int i = 0; i < aktionen.size(); i++) {
                    // Nur unsichtbar (visible), nicht entfernt (managed bleibt): Der Platz bleibt frei.
                    boolean sichtbar = aktionen.get(i).mitKnopf().test(objekt);
                    knoepfe.get(i).setVisible(sichtbar);
                    irgendeiner |= sichtbar;
                }
                // Eine Zeile ohne jede Aktion (Gruppenkopf, Trennzeile) hat gar keinen Inhalt und kann niedrig sein.
                setGraphic(irgendeiner ? zeile : null);
            }
        });
        return spalte;
    }

    /**
     * Spalte "Versuch" für Modultabellen: Text aus ModulZeile.versuchText, beim letzten
     * Versuch orange, bei aufgebrauchten Versuchen rot. Die Warnstufe berechnet der Service.
     * Bestandene Module zeigen nur die Nummer des bestandenen Versuchs (mit Tooltip), ohne Farbe.
     */
    static TableColumn<ModulZeile, ModulZeile> versuchSpalte() {
        TableColumn<ModulZeile, ModulZeile> spalte = new TableColumn<>(Sprache.t("Versuch", "Attempt"));
        spalte.setMinWidth(130);
        spalte.setPrefWidth(190);
        // Die ganze Zeile als Wert: Die Zelle braucht Text UND Warnstufe.
        spalte.setCellValueFactory(zeile -> new ReadOnlyObjectWrapper<>(zeile.getValue()));
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(ModulZeile modul, boolean leer) {
                super.updateItem(modul, leer);
                if (leer || modul == null) {
                    // Eine leere (wiederverwendete) Zelle behält nichts von der Zeile davor: auch die orange Markierung geht zurück.
                    setText(null);
                    setGraphic(null);
                    setStyle("");
                    setTooltip(null);
                    pseudoClassStateChanged(WARNFELD, false);
                    return;
                }
                setText(modul.versuchText());
                // Letzter Versuch oder alle verbraucht: die Zelle ist markiert (wie in den anderen Tabellen).
                pseudoClassStateChanged(WARNFELD, modul.warnstufe() != de.studienplaner.service.Warnstufe.KEINE);
                // Bestanden: Die Zelle zeigt nur die Nummer, der Tooltip sagt, was sie bedeutet.
                // Aufgebraucht: Der Tooltip nennt den Härtefallantrag (Text vom Service).
                if (modul.status() == ModulStatus.BESTANDEN) {
                    setTooltip(TooltipFabrik.geteilt(Sprache.englisch() ? "Passed on attempt " + modul.versuchNummer() : "Bestanden im " + modul.versuchNummer() + ". Versuch"));
                } else if (modul.haertefallHinweis() != null) {
                    setTooltip(TooltipFabrik.geteilt(de.studienplaner.service.ModulFeldText.ENDGUELTIG_VOLL + " " + modul.haertefallHinweis()));
                } else {
                    setTooltip(null);
                }
                setStyle(switch (modul.warnstufe()) {
                    case LETZTER_VERSUCH -> "-fx-text-fill: -token-hinweis; -fx-font-weight: bold;";
                    case AUFGEBRAUCHT -> "-fx-text-fill: -token-fehler; -fx-font-weight: bold;";
                    case KEINE -> "";
                });
            }
        });
        return spalte;
    }

    /**
     * Füllt eine Auswahlliste und stellt den grauen Hinweis ein: "hinweis", solange nichts
     * gewählt ist; bei leerer Liste gesperrt mit "leerHinweis". Startet ohne Auswahl.
     * Den Text der Einträge bestimmt der Converter der ComboBox (Standard: toString()).
     */
    static <T> void auswahlFuellen(ComboBox<T> auswahl, List<T> eintraege, String hinweis, String leerHinweis) {
        auswahl.getItems().setAll(eintraege);
        boolean leer = eintraege.isEmpty();
        auswahl.setDisable(leer);
        // Modena macht gesperrte Controls per -fx-opacity: 0.4 blasser. Inline-Style hat Vorrang.
        auswahl.setStyle(leer ? "-fx-opacity: 1;" : "");
        // Normaler Aufruf, keine Bindung: JavaFX setzt den Text der Zellen selbst.
        auswahl.setPromptText(leer ? leerHinweis : hinweis);
        auswahl.setValue(null);
        // Jedes Mal eine neue Zelle: So wird ein geänderter Hinweis sicher neu gezeichnet.
        auswahl.setButtonCell(new HinweisZelle<>(auswahl));
    }

    /**
     * Zelle für den geschlossenen Zustand einer ComboBox ("Button-Zelle").
     * Bei einer nicht bearbeitbaren ComboBox erscheint der PromptText nicht zuverlässig
     * wieder, nachdem schon einmal etwas gewählt war. Diese Zelle zeigt bei Wert null den
     * PromptText in Dunkelgrau. Wichtig: nur setText(), niemals textProperty().bind(...),
     * denn JavaFX ruft selbst setText() auf dieser Zelle auf.
     */
    private static final class HinweisZelle<T> extends ListCell<T> {
        private final ComboBox<T> auswahl;

        HinweisZelle(ComboBox<T> auswahl) {
            this.auswahl = auswahl;
        }

        @Override
        protected void updateItem(T eintrag, boolean leer) {
            super.updateItem(eintrag, leer);
            getStyleClass().remove("auswahl-platzhalter");
            if (leer || eintrag == null) {
                setText(auswahl.getPromptText());
                getStyleClass().add("auswahl-platzhalter");
            } else {
                setText(auswahl.getConverter().toString(eintrag));
            }
        }
    }

    /**
     * Flacher Knopf mit einem Symbol: ohne Hintergrund, beim Darüberfahren leicht grau.
     * Schrift "Segoe UI Symbol": Die Standardschrift unter Windows enthält ✎ und ✕ nicht
     * sicher; so werden sie nicht als Kästchen angezeigt.
     */
    static Button symbolKnopf(String zeichen, String hinweis, String stilklasse) {
        Button knopf = new Button(zeichen);
        knopf.setTooltip(TooltipFabrik.geteilt(hinweis));
        knopf.setAccessibleText(hinweis);
        // Schrift, Farbe und Hover stehen in der CSS-Datei (.symbol-knopf + .aktion-*): in jeder Zeile und jedem Zustand gleich.
        knopf.getStyleClass().addAll("symbol-knopf", stilklasse);
        // Runde 14: ein Symbol schrumpft nie zu „...“ (auch nicht in einer noch nicht ausgelegten Tabellenzeile)
        knopf.setMinWidth(Region.USE_PREF_SIZE);
        // Klicks hier "verbrauchen" (consume): Sonst wandern sie weiter zur Tabellenzeile,
        // und ein schneller Doppelklick auf ✎ würde zusätzlich den Doppelklick der Zeile auslösen.
        // Die Aktion des Knopfs läuft trotzdem (sie hängt am Loslassen, nicht am "Klick"-Ereignis).
        knopf.addEventHandler(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
        return knopf;
    }

    /**
     * Einheitliche Knopfzeile für alle Bearbeiten-Formulare:
     * links "Speichern" und "Abbrechen", rechts (flexibler Abstand dazwischen) der rote
     * Löschen-Knopf. Den gibt es nur, wenn loeschenOderNull nicht null ist (Modus "Bearbeiten").
     *
     * @param loeschenText Beschriftung, z. B. "Modul löschen"
     */
    static HBox formularKnoepfe(Runnable speichern, Runnable abbrechen, Runnable loeschenOderNull,
                                String loeschenText) {
        return formularKnoepfe(speichern, abbrechen, loeschenOderNull, loeschenText, null);
    }

    /**
     * Wie oben; ist loeschenGrund nicht null, ist der Löschen-Knopf ausgegraut und der Tooltip nennt
     * den Grund (GrundKnopf).
     */
    static HBox formularKnoepfe(Runnable speichern, Runnable abbrechen, Runnable loeschenOderNull,
                                String loeschenText, String loeschenGrund) {
        return formularKnoepfe(Sprache.t("Speichern", "Save"), speichern, abbrechen, loeschenOderNull, loeschenText, loeschenGrund);
    }

    /** Wie oben mit eigener Beschriftung des ersten Knopfs (z. B. "Einplanen" oder "Aktualisieren"). */
    static HBox formularKnoepfe(String speichernText, Runnable speichern, Runnable abbrechen,
                                Runnable loeschenOderNull, String loeschenText, String loeschenGrund) {
        return formularKnoepfe(speichernText, Sprache.t("Abbrechen", "Cancel"), speichern, abbrechen, loeschenOderNull, loeschenText, loeschenGrund);
    }

    /** Wie oben mit eigener Beschriftung auch des zweiten Knopfs (z. B. "Zurück"). */
    static HBox formularKnoepfe(String speichernText, String abbrechenText, Runnable speichern, Runnable abbrechen,
                                Runnable loeschenOderNull, String loeschenText, String loeschenGrund) {
        Button speichernKnopf = new Button(speichernText);
        speichernKnopf.getStyleClass().add("hauptknopf"); // die Hauptaktion ist in allen Formularen dezent hellblau
        speichernKnopf.setOnAction(event -> speichern.run());
        Button abbrechenKnopf = new Button(abbrechenText);
        abbrechenKnopf.setOnAction(event -> abbrechen.run());

        // Speichern ist ein GrundKnopf: Formulare können ihn mit Tooltip sperren (z. B. Versuch-Formular).
        GrundKnopf speichernMitGrund = new GrundKnopf(speichernKnopf);
        speichernMitGrund.bestehend(loeschenOderNull != null); // Löschen gibt es nur bei einem gespeicherten Datensatz
        HBox zeile = new HBox(10, speichernMitGrund, abbrechenKnopf);
        zeile.setAlignment(Pos.CENTER_LEFT);
        // Nicht über die ganze Fensterbreite: Der Löschen-Knopf bleibt in der Nähe des Formulars.
        zeile.setMaxWidth(FORMULAR_KNOPF_BREITE);
        if (loeschenOderNull != null) {
            // Leeres Element, das allen freien Platz nimmt: schiebt den Löschen-Knopf nach rechts.
            Region abstand = new Region();
            HBox.setHgrow(abstand, Priority.ALWAYS);
            Button loeschenKnopf = new Button(loeschenText);
            loeschenKnopf.setStyle("-fx-background-color: -token-fehler; -fx-text-fill: -token-auf-farbe;");
            loeschenKnopf.setOnAction(event -> loeschenOderNull.run());
            GrundKnopf loeschenMitGrund = new GrundKnopf(loeschenKnopf);
            loeschenMitGrund.setGrund(loeschenGrund);
            zeile.getChildren().addAll(abstand, loeschenMitGrund);
        }
        return zeile;
    }

    /**
     * Uhrzeit-Maske HH:mm für ein Textfeld: nur Ziffern, der Doppelpunkt kommt nach zwei Ziffern
     * von selbst ("1515" ergibt "15:15"), Rücktaste geht. Startwert "00:00", beim Fokus wird alles
     * markiert, beim Verlassen wird aufgefüllt ("9" wird "09:00", "930" wird "09:30").
     * Ob die Uhrzeit gültig ist (Stunde bis 23, Minute bis 59), prüft Datumsformat.uhrzeitLesen.
     */
    static void uhrzeitFeldEinrichten(TextField feld) {
        uhrzeitFeldEinrichten(feld, false);
    }

    /**
     * Wie oben; mit {@code optional} bleibt das Feld leer (Platzhalter "optional"): Leer bedeutet "keine Uhrzeit",
     * 00:00 ist nur dann eine Uhrzeit, wenn sie eingetragen wird. Gelesen wird mit Datumsformat.uhrzeitOptional.
     */
    static void uhrzeitFeldEinrichten(TextField feld, boolean optional) {
        feld.setPrefColumnCount(5);
        if (optional) {
            feld.setPromptText("00:00");
        }
        feld.setTextFormatter(new TextFormatter<String>(change -> {
            if (!change.isContentChange()) {
                return change;
            }
            String ziffern = change.getControlNewText().replaceAll("[^0-9]", "");
            if (ziffern.length() > 4) {
                ziffern = ziffern.substring(0, 4);
            }
            boolean loeschen = change.getControlNewText().length() < change.getControlText().length();
            String text;
            if (ziffern.length() > 2) {
                text = ziffern.substring(0, 2) + ":" + ziffern.substring(2);
            } else if (ziffern.length() == 2 && !loeschen) {
                text = ziffern + ":";
            } else {
                text = ziffern;
            }
            change.setRange(0, change.getControlText().length());
            change.setText(text);
            change.selectRange(text.length(), text.length());
            return change;
        }));
        feld.setText(optional ? "" : "00:00");
        feld.focusedProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (jetzt) {
                Platform.runLater(feld::selectAll);
            } else if (!optional || !feld.getText().isBlank()) {
                feld.setText(uhrzeitAufgefuellt(feld.getText()));
            }
        });
    }

    /** "" ergibt 00:00, "9" 09:00, "15" 15:00, "930" 09:30, "1515" 15:15. */
    static String uhrzeitAufgefuellt(String text) {
        String ziffern = text == null ? "" : text.replaceAll("[^0-9]", "");
        return switch (ziffern.length()) {
            case 0 -> "00:00";
            case 1 -> "0" + ziffern + ":00";
            case 2 -> ziffern + ":00";
            case 3 -> "0" + ziffern.charAt(0) + ":" + ziffern.substring(1);
            default -> ziffern.substring(0, 2) + ":" + ziffern.substring(2, 4);
        };
    }

    /**
     * Eine graue Zeile unter Feldern (Klasse {@code zusatz}, bricht um); zuerst ausgeblendet. Im Profilformular: "Aus Modulen: … ·
     * Gesamt: …" (nur im Bearbeiten-Modus), das berechnete Fachsemester und der Hinweis zur Regelstudienzeit.
     */
    static Label grauZeile() {
        Label zeile = new Label();
        zeile.getStyleClass().add("zusatz");
        zeile.setWrapText(true);
        sichtbar(zeile, false);
        return zeile;
    }

    /**
     * Macht ein Formular zur Seite mit einer Spalte: Das Formular bekommt die Klasse {@code formular-spalte} (bevorzugt und höchstens
     * 560 px, in schmalen Feldern so breit wie der Platz) und steht mittig. Für alle voll breiten Formulare.
     */
    static <F extends Region & Verlassbar> VBox formularSeite(F formular) {
        if (!formular.getStyleClass().contains("formular-spalte")) {
            formular.getStyleClass().add("formular-spalte");
        }
        return new FormularSeite(formular, formular);
    }

    /** Die Seite um ein voll breites Formular: mittig, mit Rand; das Verlassen-Prüfen (Änderungen speichern?) geht ans Formular. */
    private static final class FormularSeite extends VBox implements Verlassbar {
        private final Verlassbar formular;

        FormularSeite(Region inhalt, Verlassbar formular) {
            super(inhalt);
            this.formular = formular;
            setAlignment(Pos.TOP_CENTER);
            setPadding(new Insets(15));
        }

        @Override
        public boolean verlassenErlaubt() {
            return formular.verlassenErlaubt();
        }
    }

    // Breite eines Notenfelds: Der graue Hinweis "leer = unbenotet bestanden" passt ganz hinein.
    private static final double NOTENFELD_BREITE = 220;

    /**
     * Richtet ein Eingabefeld für eine Note einheitlich ein: grauer Hinweis (nur solange das Feld
     * leer ist, Standard von PromptText), Tooltip und eine feste Mindestbreite, damit der Hinweis
     * nicht abgeschnitten wird. Für alle Notenfelder (Neues Modul, Bestanden, Note korrigieren, ✎).
     */
    static void notenfeldEinrichten(TextField feld) {
        feld.setPromptText(OPTIONAL); // der Tooltip erklärt: leer = bestanden ohne Note
        feld.setTooltip(TooltipFabrik.geteilt(Notenformat.noteTooltip()));
        feld.setMinWidth(NOTENFELD_BREITE);
        feld.setPrefWidth(NOTENFELD_BREITE);
    }

    // Breite der Warnspalte ganz links: Das große ⚠ (18 px) passt ganz hinein.
    private static final double WARN_BREITE = 36;
    /** Stil des Warnzeichens: groß, fett, kräftiges Orange (überall gleich: Tabellen und Baum). */
    static final String WARN_STIL = "-fx-font-family: 'Segoe UI Symbol'; -fx-font-size: 14px; "
            + "-fx-font-weight: bold; -fx-text-fill: -token-hinweis;";
    /** Heller oranger Hintergrund für Zeilen mit Warnung. */
    static final String WARN_ZEILE = "-fx-background-color: -gruppe-frueher-grund;";

    /** Tooltip-Text mehrerer Warnungen: eine Zeile je Warnung mit "• " davor. */
    static String warnText(List<String> warnungen) {
        return warnungen.stream().map(w -> "• " + w).collect(java.util.stream.Collectors.joining("\n"));
    }

    /** Kurzname der Spalte, in der ein Warnfeld erscheint (Präfix im Tooltip der ⚠-Spalte). */
    static String feldName(de.studienplaner.service.WarnFeld feld) {
        return switch (feld) {
            case SEMESTER -> "Semester";
            case TERMIN -> Sprache.t("Termin", "Event");
            case ERGEBNIS -> Sprache.t("Ergebnis", "Result");
            case VERSUCH -> Sprache.t("Versuch", "Attempt");
            case DATUM -> Sprache.t("Datum", "Date");
            case UHRZEIT -> Sprache.t("Uhrzeit", "Time");
            case CP -> Leistungseinheit.name();
            case SEIT -> Sprache.t("Seit", "Since");
            case BIS -> Sprache.t("Bis", "Until");
            case TAETIGKEIT -> Sprache.t("Job-Profil", "Job profile");
            case IST -> Sprache.t("Ist", "Actual");
            case STATUS -> "Status";
            case MODUL -> Sprache.t("Modul", "Module");
        };
    }

    /** Tooltip der ⚠-Spalte: alle Warnungen der Zeile als "• Datum: …". */
    static String warnListe(List<de.studienplaner.service.Warnung> warnungen) {
        return warnText(warnungen.stream().map(w -> feldName(w.feld()) + ": " + w.text()).toList());
    }

    /** Tooltip einer markierten Zelle: nur ihre Warnung; bei mehreren je eine Zeile mit "• ". */
    static String zellText(List<String> warnungen) {
        return warnungen.size() == 1 ? warnungen.get(0) : warnText(warnungen);
    }

    /**
     * Wie warnSpalte, aber der Tooltip nennt vor jeder Warnung die Spalte ("• Datum: …"); die Zeile liefert dafür die
     * Warnungen mit Feld.
     */
    static <T> TableColumn<T, List<String>> warnSpalteMitFeld(
            Function<T, List<de.studienplaner.service.Warnung>> markierungen) {
        TableColumn<T, List<String>> spalte = warnSpalte(
                z -> markierungen.apply(z).stream().map(de.studienplaner.service.Warnung::text).toList());
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(List<String> liste, boolean leer) {
                super.updateItem(liste, leer);
                int index = getIndex();
                if (leer || liste == null || liste.isEmpty() || index < 0
                        || index >= getTableView().getItems().size()) {
                    setText(null);
                    setTooltip(null);
                    setStyle("");
                    return;
                }
                setText(warnZeichen(liste.size()));
                setStyle(WARN_STIL + " -fx-alignment: CENTER-LEFT; -fx-padding: 0 0 0 3;");
                setTooltip(warnTooltip(warnListe(markierungen.apply(getTableView().getItems().get(index)))));
            }
        });
        return spalte;
    }

    /** Beschriftung der Warnspalte: "⚠ n" mit der Anzahl der Warnungen. */
    static String warnZeichen(int anzahl) {
        return "⚠ " + anzahl;
    }

    /**
     * Spalte ganz links mit einem großen orangen "⚠ n" (n = Anzahl der Warnungen), wenn der Service
     * für die Zeile Warnungen liefert. Der Tooltip zeigt alle Warnungen sofort (ohne Verzögerung).
     * Nur eine Anzeige: Die App läuft normal weiter.
     *
     * @param warnungen liest die Warnungen der Zeile (leer = keine)
     */
    static <T> TableColumn<T, List<String>> warnSpalte(Function<T, List<String>> warnungen) {
        TableColumn<T, List<String>> spalte = spalte("", warnungen);
        spalte.setGraphic(warnKopf());
        spalte.setSortable(false);
        spalte.setReorderable(false);
        TabellenAufbau.rolleSetzen(spalte, TabellenAufbau.Rolle.WARNUNG);
        spalte.setMinWidth(WARN_BREITE);
        spalte.setPrefWidth(WARN_BREITE);
        spalte.setMaxWidth(WARN_BREITE);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(List<String> liste, boolean leer) {
                super.updateItem(liste, leer);
                if (leer || liste == null || liste.isEmpty()) {
                    setText(null);
                    setTooltip(null);
                    setStyle("");
                    return;
                }
                setText(warnZeichen(liste.size()));
                setStyle(WARN_STIL + " -fx-alignment: CENTER-LEFT; -fx-padding: 0 0 0 3;");
                setTooltip(warnTooltip(warnText(liste)));
            }
        });
        return spalte;
    }

    /** Spaltenkopf jeder Warnspalte: graues Symbole.WARNUNG mit dem Tooltip "Warnungen" (sofort sichtbar). */
    static Label warnKopf() {
        Label kopf = new Label(Symbole.WARNUNG);
        kopf.setStyle("-fx-text-fill: -token-text-grau; -fx-font-family: 'Segoe UI Symbol';");
        Tooltip hinweis = TooltipFabrik.geteilt(Sprache.t("Warnungen", "Warnings"));
        kopf.setTooltip(hinweis);
        return kopf;
    }

    /** Tooltip für Warnungen: erscheint sofort, bricht lange Texte um. */
    static Tooltip warnTooltip(String text) {
        Tooltip hinweis = TooltipFabrik.geteilt(text);
        hinweis.setWrapText(true);
        hinweis.setMaxWidth(450);
        return hinweis;
    }

    /**
     * Zeile einer Tabelle mit hellem orangem Hintergrund, wenn sie Warnungen hat. Ist die Zeile
     * ausgewählt, bleibt die normale Auswahlfarbe (sonst sähe man die Auswahl nicht).
     * Listener statt bind: Wir setzen nur den Style der Zeile, JavaFX setzt ihn sonst nicht.
     *
     * @param warnungen liest die Warnungen der Zeile (leer = keine)
     */
    static <T> void warnZeile(TableRow<T> zeile, Function<T, List<String>> warnungen) {
        Runnable anpassen = () -> {
            T objekt = zeile.getItem();
            boolean warnen = !zeile.isEmpty() && objekt != null && !warnungen.apply(objekt).isEmpty()
                    && !zeile.isSelected();
            zeile.setStyle(warnen ? WARN_ZEILE : "");
        };
        zeile.itemProperty().addListener((eigenschaft, vorher, jetzt) -> anpassen.run());
        zeile.emptyProperty().addListener((eigenschaft, vorher, jetzt) -> anpassen.run());
        zeile.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> anpassen.run());
    }

    /**
     * Stil einer Tabellenzeile, die gerade im Formular bearbeitet wird (Planer und Kalender): 2 px Rahmen in Bernstein
     * (#F9A825), Grund hellgelb (#FFF8E1); ist die Zeile auch ausgewählt, bleibt der Rahmen bernsteinfarben und der
     * Grund wird hellblau (#BBDEFB). Hintergrundebenen, nichts verschiebt sich. Null, wenn die Zeile nicht bearbeitet wird.
     */
    static String bearbeiteteZeileStil(boolean bearbeitet, boolean gewaehlt) {
        if (!bearbeitet) {
            return null;
        }
        return "-fx-background-color: -gruppe-frueher-grund, " + (gewaehlt ? "-gruppe-aktuell-grund" : "-karte-minus") + "; -fx-background-insets: 0, 2;"
                + " -fx-selection-bar: -gruppe-aktuell-grund; -fx-selection-bar-non-focused: -gruppe-aktuell-grund;"
                + " -fx-selection-bar-text: -token-aktiv-text; -fx-text-background-color: -token-aktiv-text;";
    }

    /**
     * Knopf, der bei Sperre ausgegraut ist UND den Grund als Tooltip zeigt. JavaFX zeigt an
     * deaktivierten Knöpfen keinen Tooltip; deshalb steckt der Knopf in einem StackPane, und der
     * Tooltip hängt am StackPane. Überall verwenden, wo ein Knopf aus einem Grund gesperrt sein kann.
     */
    static final class GrundKnopf extends StackPane {
        private final Button knopf;
        private final Tooltip grundHinweis = TooltipFabrik.neu();
        private final Tooltip dauerHinweis = TooltipFabrik.neu();
        private boolean gesperrt;
        // Fehlerkonzept: der Satz der Blase, die der Klick auf den grauen Knopf zeigt (null = kein Fehler)
        private String fehlerText;
        // Fehlerkonzept: gehört der Knopf zu einem gespeicherten Datensatz (dann haben Felder mit Fehler sofort den Rand)?
        private boolean bestehend;

        /** Gehört der Knopf zu einem gespeicherten Datensatz (Modus "Bearbeiten")? Dann zeigen leere Pflichtfelder sofort den roten Rand. */
        boolean bestehend() {
            return bestehend;
        }

        void bestehend(boolean wert) {
            bestehend = wert;
        }

        GrundKnopf(Button knopf) {
            this.knopf = knopf;
            dauerHinweis.setWrapText(true);
            dauerHinweis.setMaxWidth(320);
            getChildren().add(knopf);
            setAlignment(Pos.CENTER_LEFT);
            // Nur so groß wie der Knopf: Der Tooltip erscheint nur über dem Knopf.
            setMaxWidth(Region.USE_PREF_SIZE);
            setGrund(null);
        }

        Button knopf() {
            return knopf;
        }

        /**
         * Hinweis zum Knopf (Tooltip direkt am Knopf, nach 150 ms, 30 s sichtbar). Ist der Knopf gesperrt, steht
         * stattdessen der Grund der Sperre da.
         */
        void setHinweis(String text) {
            dauerHinweis.setText(text);
            Tooltip.uninstall(this, dauerHinweis);
            if (text != null && !gesperrt) {
                Tooltip.install(this, dauerHinweis);
            }
        }

        /**
         * Fehlerkonzept für einen Knopf ohne einzelnes Feld (Weiter im Import): Mit Satz ist der Knopf grau und bleibt klickbar, der Klick
         * zeigt den Satz als Blase am Knopf ({@link FehlerKonzept#amKnopf}); null = alles in Ordnung, die Hauptaktion.
         */
        void setFehler(String text) {
            fehlerText = text;
            setGrund(null);
            unvollstaendig(text != null);
            if (text == null) {
                Sprechblase.abgleichen(java.util.List.of());
            }
        }

        /** Der Satz, den der Klick als Blase zeigt; null = kein Fehler. */
        String fehler() {
            return fehlerText;
        }

        /**
         * Fehlerkonzept: Fehlen dem Formular Angaben, ist der Knopf grau und bleibt klickbar (der Klick zeigt die Sprechblasen), sonst die
         * Hauptaktion in Hellblau. Ohne Sperre per {@link #setGrund}: der Knopf ist nie gesperrt.
         */
        void unvollstaendig(boolean grau) {
            knopf.getStyleClass().removeAll("knopf-unvollstaendig", "hauptknopf");
            knopf.getStyleClass().add(grau ? "knopf-unvollstaendig" : "hauptknopf");
        }

        /** Der Grund der Sperre oder der Satz des Fehlers ({@link #setFehler}); null = Knopf aktiv. */
        String grund() {
            return gesperrt ? grundHinweis.getText() : fehlerText;
        }

        /** null = Knopf aktiv; sonst gesperrt, der Text erscheint als Tooltip. */
        void setGrund(String grund) {
            gesperrt = grund != null;
            knopf.setDisable(gesperrt);
            // Ein gesperrter Knopf gibt Mausereignisse an das StackPane weiter (dort hängt der Tooltip).
            knopf.setMouseTransparent(gesperrt);
            Tooltip.uninstall(this, grundHinweis);
            if (gesperrt) {
                grundHinweis.setText(grund);
                Tooltip.install(this, grundHinweis);
                Tooltip.uninstall(this, dauerHinweis);
            } else if (dauerHinweis.getText() != null && !dauerHinweis.getText().isEmpty()) {
                Tooltip.install(this, dauerHinweis);
            }
        }
    }

    /** Stil für kleine graue Hilfetexte. */
    static final String GRAUER_TEXT = "-fx-font-size: 11px; -fx-text-fill: -token-text-grau;";

    /** Kleiner grauer Hilfetext, der umbricht. */
    /** Runde 10 (4.4): Feldbreiten, nie über die ganze Breite (Zahl/Prozent, Datum/Auswahl, Name/Ort/Kasse); die Pixel stehen in der CSS. */
    enum Feldbreite {
        KURZ("feld-kurz"), MITTEL("feld-mittel"), LANG("feld-lang");
        final String klasse;

        Feldbreite(String klasse) {
            this.klasse = klasse;
        }
    }

    static <R extends Region> R feldBreite(R feld, Feldbreite breite) {
        feld.getStyleClass().removeIf(k -> k.startsWith("feld-kurz") || k.startsWith("feld-mittel") || k.startsWith("feld-lang"));
        feld.getStyleClass().add(breite.klasse);
        return feld;
    }

    /** Runde 10 (Teil 9): jeder Dialog bekommt das Stylesheet (sonst bliebe er hell); einmal je Dialog. */
    static void stylen(javafx.scene.control.DialogPane pane) {
        String css = Formularbausteine.class.getResource("/studienplaner.css").toExternalForm();
        if (!pane.getStylesheets().contains(css)) {
            pane.getStylesheets().add(css);
        }
        FensterRahmen.einrichten(pane); // Runde 15: eigene Titelleiste statt der Windows-Leiste
    }

    static Label grauerText(String text) {
        Label label = new Label(text);
        label.setStyle(GRAUER_TEXT);
        label.setWrapText(true);
        return label;
    }

    /**
     * Füllt die graue Übersichtszeile unter "Bereits erreichte CP" im Bearbeiten-Modus.
     * Alle Zahlen kommen aus dem StatistikService; hier wird nur Text gebaut.
     */
    static void cpUebersichtZeigen(Label uebersicht, int ausModulen, int gesamt, int ziel) {
        uebersicht.setText(Sprache.englisch()
                ? "From modules: " + ausModulen + " " + Leistungseinheit.name() + " (automatic) · Total: "
                + gesamt + " of " + ziel + " " + Leistungseinheit.name()
                : "Aus Modulen: " + ausModulen + " " + Leistungseinheit.name() + " (automatisch) · Gesamt: "
                + gesamt + " von " + ziel + " " + Leistungseinheit.name());
        sichtbar(uebersicht, true);
    }

    // Spalten mit freiem Text stehen linksbündig, alle anderen (kurze Werte) mittig.
    private static final Set<String> LINKS_SPALTEN = Set.of("Name", "Titel", "Kommentar", "Änderungsvermerk",
            "Bereich", "Modul", "Ort", "Art", "Profil", "Job", "Job-Profil", "Arbeitgeber", "Monat");

    // bleibt deutsch: Die Breiten- und Ausrichtungsregeln sind nach den deutschen Spaltentiteln benannt; englische Titel werden darauf abgebildet.
    private static final java.util.Map<String, String> TITEL_DEUTSCH = java.util.Map.ofEntries(
            java.util.Map.entry("Title", "Titel"), java.util.Map.entry("Comment", "Kommentar"),
            java.util.Map.entry("Change note", "Änderungsvermerk"), java.util.Map.entry("Area", "Bereich"),
            java.util.Map.entry("Module", "Modul"), java.util.Map.entry("Place", "Ort"), java.util.Map.entry("Type", "Art"),
            java.util.Map.entry("Profile", "Profil"), java.util.Map.entry("Job profile", "Job-Profil"),
            java.util.Map.entry("Employer", "Arbeitgeber"), java.util.Map.entry("Month", "Monat"),
            java.util.Map.entry("Result", "Ergebnis"), java.util.Map.entry("Attempt", "Versuch"),
            java.util.Map.entry("Event", "Termin"), java.util.Map.entry("Exam date", "Prüfungsdatum"),
            java.util.Map.entry("Offered", "Angeboten"), java.util.Map.entry("Grade", "Note"),
            java.util.Map.entry("Date", "Datum"), java.util.Map.entry("Time", "Uhrzeit"),
            java.util.Map.entry("Remaining", "Verbleibend"));

    /** Der deutsche Schlüssel eines Spaltentitels (im Deutschen der Titel selbst). */
    private static String deutscherTitel(String titel) {
        return titel == null || !Sprache.englisch() ? titel : TITEL_DEUTSCH.getOrDefault(titel, titel);
    }

    /**
     * Sperrt ein Formularfeld mit Grund: ausgegraut (aber lesbar) und ein Tooltip am umgebenden Wrapper nennt den
     * Grund (JavaFX zeigt an gesperrten Controls keinen Tooltip). {@code grund} null = Feld frei, kein Tooltip.
     */
    static void sperrGrund(Node wrapper, Node feld, String grund) {
        boolean gesperrt = grund != null;
        feld.setDisable(gesperrt);
        feld.setStyle(gesperrt ? "-fx-opacity: 1;" : "");
        Object alt = wrapper.getProperties().remove("sperrTipp");
        if (alt instanceof Tooltip tipp) {
            Tooltip.uninstall(wrapper, tipp);
        }
        if (gesperrt) {
            Tooltip tipp = TooltipFabrik.geteilt(grund);
            Tooltip.install(wrapper, tipp);
            wrapper.getProperties().put("sperrTipp", tipp);
        }
    }

    /**
     * Zentriert die Zellen einer Spalte. Das Zentrieren steckt in der Zelle selbst (nicht nur im Stil der
     * Spalte), damit es auch bei eigenen Zellen mit setStyle() erhalten bleibt. Mehrfaches Aufrufen schadet nicht.
     */
    /** Text der Zelle; der Tooltip zeigt ihn vollständig (für Texte des Nutzers, die mit "…" gekürzt werden können). */
    static <S> void textMitTooltip(TableColumn<S, String> spalte) {
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                setTooltip(leer || text == null || text.isEmpty() ? null : TooltipFabrik.geteilt(text));
            }
        });
    }

    /** Zahlen mit Einheit (Stunden, Beträge) stehen rechtsbündig; die Klasse sitzt an jeder Zelle der Spalte. */
    static <S, T> void rechts(TableColumn<S, T> spalte) {
        spalte.getProperties().put("zentriert", true);
        if (!spalte.getStyleClass().contains("spalte-rechts")) {
            spalte.getStyleClass().add("spalte-rechts");
        }
    }

    static <S, T> void zentriert(TableColumn<S, T> spalte) {
        if (Boolean.TRUE.equals(spalte.getProperties().get("zentriert"))) {
            return;
        }
        spalte.getProperties().put("zentriert", true);
        spalte.setStyle("-fx-alignment: CENTER;");
        Callback<TableColumn<S, T>, TableCell<S, T>> vorher = spalte.getCellFactory();
        spalte.setCellFactory(s -> {
            TableCell<S, T> zelle = vorher.call(s);
            zelle.setAlignment(Pos.CENTER);
            return zelle;
        });
    }

    /**
     * Ordnet die Spalten (TabellenAufbau) und richtet sie aus: Spalten mit freiem Text (Name, Titel, Kommentar, Bereich, Modul, Ort, Art ...)
     * linksbündig, alle anderen mittig. Spalten ohne Überschrift (Warnung, Aktionen) bleiben unverändert.
     * Eine Spalte kann mit getProperties().put("ausrichtung", "mitte") trotz Textüberschrift zentriert werden
     * (z. B. die Haken-Spalte "Kommentar"). Die Spaltenköpfe zentriert studienplaner.css.
     */
    static void ausrichten(TableView<?> tabelle) {
        // Jede Tabelle ruft dies am Ende ihres Aufbaus: ⚠ steht dann immer ganz links, die Aktionen ganz rechts.
        TabellenAufbau.ordnen(tabelle);
        for (TableColumn<?, ?> spalte : tabelle.getColumns()) {
            String titel = spaltenTitel(spalte);
            if (titel.isBlank() || Symbole.WARNUNG.equals(titel)) {
                continue;
            }
            if ("rechts".equals(spalte.getProperties().get("ausrichtung"))) {
                rechts(spalte);
                continue;
            }
            boolean mitte = "mitte".equals(spalte.getProperties().get("ausrichtung"));
            if (!mitte && LINKS_SPALTEN.contains(deutscherTitel(titel))) {
                continue;
            }
            zentriert(spalte);
        }
    }

    /**
     * Beim Aufklappen der Auswahlliste steht der gewählte Wert sichtbar in der Mitte der Liste
     * (gescrollt auf Index minus 3).
     */
    static void beimAufklappenZumWertScrollen(ComboBox<?> auswahl) {
        auswahl.showingProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!jetzt) {
                return;
            }
            Platform.runLater(() -> {
                if (auswahl.getSkin() instanceof javafx.scene.control.skin.ComboBoxListViewSkin<?> skin
                        && skin.getPopupContent() instanceof ListView<?> liste) {
                    int index = auswahl.getItems().indexOf(auswahl.getValue());
                    if (index >= 0) {
                        liste.scrollTo(Math.max(0, index - 3));
                    }
                }
            });
        });
    }

    /** Leere oder nicht gesetzte Werte erscheinen in Tabellen und Anzeigen als "–" (Gedankenstrich). */
    static String leerAlsStrich(String text) {
        return text == null || text.isBlank() ? "–" : text;
    }

    /** Kopf "Ergebnis" (fett, ca. 53 px) plus Innenabstand; der Inhalt ("✓ 1,7", "✗", "–") ist schmaler. */
    static final double ERGEBNIS_BREITE = 72;

    /**
     * Spalte "Ergebnis" für ALLE Tabellen (Planer, Klausurübersicht, Versuchstabelle): "✓ 2,0" / "✓ B" in Grün,
     * "✗" in Rot, "–" bei geplant; schmal (ERGEBNIS_BREITE) und zentriert, Tooltip auf dem Kopf. In einer gewählten Zeile
     * (blauer Hintergrund) ist die Schrift weiß. Die Formatierung steckt in Notenformat.ergebnisKurz.
     *
     * @param ergebnis liest das Ergebnis aus der Zeile
     * @param note     liest die Note aus der Zeile (null = B)
     */
    static <S> TableColumn<S, S> ergebnisSpalte(Function<S, de.studienplaner.model.Versuchsergebnis> ergebnis,
                                                Function<S, Double> note) {
        TableColumn<S, S> spalte = spalte(Sprache.t("Ergebnis", "Result"), z -> z);
        spalte.setMinWidth(ERGEBNIS_BREITE);
        spalte.setPrefWidth(ERGEBNIS_BREITE);
        spalte.setMaxWidth(ERGEBNIS_BREITE);
        spalte.setCellFactory(s -> new TableCell<>() {
            {
                tableRowProperty().addListener((eigenschaft, vorher, jetzt) -> {
                    if (jetzt != null) {
                        jetzt.selectedProperty().addListener((o, a, b) -> darstellen(getItem()));
                    }
                });
            }

            @Override
            protected void updateItem(S zeile, boolean leer) {
                super.updateItem(zeile, leer);
                darstellen(leer ? null : zeile);
            }

            private void darstellen(S zeile) {
                if (zeile == null) {
                    setText(null);
                    setStyle("");
                    return;
                }
                de.studienplaner.model.Versuchsergebnis e = ergebnis.apply(zeile);
                if (e == null) {
                    // z. B. Kopfzeilen der Semestergruppen: nichts anzeigen, auch kein "–"
                    setText(null);
                    setStyle("");
                    return;
                }
                setText(Notenformat.ergebnisKurz(e, note.apply(zeile)));
                boolean gewaehlt = getTableRow() != null && getTableRow().isSelected();
                setStyle(switch (e) {
                    case BESTANDEN -> "-fx-font-weight: bold; -fx-text-fill: " + (gewaehlt ? "-token-auf-farbe" : "-konto-plus") + ";";
                    case NICHT_BESTANDEN -> "-fx-font-weight: bold; -fx-text-fill: "
                            + (gewaehlt ? "-token-text" : "-token-fehler") + ";";
                    case GEPLANT -> "";
                });
            }
        });
        zentriert(spalte);
        return spalte;
    }

    /**
     * Abschnittskopf für alle Seitenfelder (Titel, Abschnittskopf, Inhalt): 11 px, grau (#757575), Großbuchstaben,
     * darunter eine 1-px-Linie (#DDDDDD), 14 px Abstand darüber und 6 px darunter. Der Titel ist {@link #ueberschrift}
     * (16 px fett).
     */
    static VBox abschnittskopf(String text) {
        Label name = new Label();
        name.getStyleClass().add("abschnittskopf-text");
        Region linie = new Region();
        linie.setMinHeight(1);
        linie.setPrefHeight(1);
        linie.setMaxHeight(1);
        linie.getStyleClass().add("abschnittskopf-linie");
        VBox kopf = new VBox(3, name, linie);
        kopf.setPadding(new Insets(14, 0, 6, 0));
        abschnittskopfText(kopf, text);
        return kopf;
    }

    /** Ändert den Text eines Abschnittskopfs (immer Großbuchstaben). */
    static void abschnittskopfText(VBox kopf, String text) {
        ((Label) kopf.getChildren().get(0)).setText(text == null ? "" : text.toUpperCase(java.util.Locale.GERMAN));
    }

    /** CSS-Pseudoklasse einer markierten Zelle (orange, siehe studienplaner.css). */
    static final javafx.css.PseudoClass WARNFELD = javafx.css.PseudoClass.getPseudoClass("warnfeld");

    /**
     * Runde 8: ein Geldfeld zeigt beim Verlassen (und bei Enter) den Betrag mit Tausenderpunkt und zwei Stellen: „10000“ wird „10.000,00“.
     * Unlesbares bleibt stehen (das Formular meldet den Fehler). Für alle Geldfelder der App.
     */
    static void geldFeld(javafx.scene.control.TextField feld) {
        Runnable formatieren = () -> geldText(feld.getText()).ifPresent(t -> {
            if (!t.equals(feld.getText())) {
                feld.setText(t);
            }
        });
        feld.focusedProperty().addListener((o, a, fokus) -> {
            if (!fokus) {
                formatieren.run();
            }
        });
        feld.addEventHandler(javafx.event.ActionEvent.ACTION, e -> formatieren.run());
    }

    /** „10000“ → „10.000,00“, „12,5“ → „12,50“, „1.234,5“ → „1.234,50“; leer oder unlesbar: leer. */
    static java.util.Optional<String> geldText(String text) {
        try {
            java.math.BigDecimal b = de.studienplaner.service.ArbeitRechnung.zahlLesen(text, true, "");
            return b == null ? java.util.Optional.empty()
                    : java.util.Optional.of(String.format(java.util.Locale.GERMAN, "%,.2f", b.setScale(2, java.math.RoundingMode.HALF_UP)));
        } catch (IllegalArgumentException unlesbar) {
            return java.util.Optional.empty();
        }
    }

    /** Der Spaltentitel einer Spalte (Text oder, wie bei "Ergebnis" mit Tooltip, die Beschriftung im Kopf). */
    static String spaltenTitel(TableColumn<?, ?> spalte) {
        String titel = spalte.getText();
        if ((titel == null || titel.isBlank()) && spalte.getGraphic() instanceof javafx.scene.control.Labeled kopf) { // Label, auch der Link "Im Plan"
            titel = kopf.getText();
        } else if ((titel == null || titel.isBlank()) && spalte.getGraphic() instanceof javafx.scene.control.CheckBox haken) {
            titel = haken.getText();
        } else if ((titel == null || titel.isBlank()) && spalte.getGraphic() instanceof VBox kopf
                && kopf.getChildren().get(0) instanceof Label text) {
            titel = text.getText(); // Kopf-Haken mit Beschriftung darüber ("Im Plan")
        } else if ((titel == null || titel.isBlank()) && spalte.getGraphic() instanceof HBox kopf
                && kopf.getChildren().get(0) instanceof Label text) {
            titel = text.getText(); // Titel mit "?" (erklaert)
        }
        return titel == null ? "" : titel;
    }

    /**
     * Die Spalte, in der ein Warnfeld markiert wird. Hat die Tabelle keine Spalte "Semester" (z. B. die
     * Klausurübersicht), steht das Semester-Problem beim Termin.
     */
    static String warnSpaltenName(de.studienplaner.service.WarnFeld feld, List<String> vorhandene) {
        List<String> kandidaten = switch (feld) {
            case SEMESTER -> List.of("Semester", Sprache.t("Termin", "Event"));
            case TERMIN -> List.of(Sprache.t("Termin", "Event"));
            case ERGEBNIS -> List.of(Sprache.t("Ergebnis", "Result"));
            case VERSUCH -> List.of(Sprache.t("Versuch", "Attempt"));
            case DATUM -> List.of(Sprache.t("Datum", "Date"));
            case UHRZEIT -> List.of(Sprache.t("Uhrzeit", "Time"), Sprache.t("Zeit", "Time"));
            case CP -> List.of(Leistungseinheit.name());
            case SEIT -> List.of(Sprache.t("Seit", "Since"));
            case BIS -> List.of(Sprache.t("Bis", "Until"));
            case TAETIGKEIT -> List.of(Sprache.t("Job-Profil", "Job profile"));
            case IST -> List.of(Sprache.t("Ist", "Actual"), Sprache.t("Angerechnet", "Credited"));
            case STATUS -> List.of("Status");
            case MODUL -> List.of(Sprache.t("Modul", "Module"));
        };
        return kandidaten.stream().filter(vorhandene::contains).findFirst().orElse(null);
    }

    /**
     * Markiert in einer Tabelle genau die Zellen, die eine Warnung verursachen: oranger Hintergrund (#FFE0B2) mit
     * 1 px Innenrand (#F57C00) als zweite Hintergrundebene (verschiebt nichts) und demselben Tooltip wie das ⚠ der
     * Zeile. Bei mehreren Problemen sind mehrere Zellen markiert. Die Zuordnung Warnung → Spalte steht in WarnFeld
     * und warnSpaltenName.
     *
     * @param quelle liefert die Warnungen mit Feld zur Zeile
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static <T> void warnFelder(TableView<T> tabelle, Function<T, List<de.studienplaner.service.Warnung>> quelle) {
        List<String> titel = tabelle.getColumns().stream().map(Formularbausteine::spaltenTitel).toList();
        for (TableColumn spalte : tabelle.getColumns()) {
            String name = spaltenTitel(spalte);
            boolean ziel = java.util.Arrays.stream(de.studienplaner.service.WarnFeld.values())
                    .anyMatch(f -> name.equals(warnSpaltenName(f, titel)));
            if (!ziel) {
                continue;
            }
            Callback<TableColumn, TableCell> alt = spalte.getCellFactory();
            spalte.setCellFactory(s -> {
                TableCell zelle = alt.call((TableColumn) s);
                Runnable aktualisieren = () -> markieren(tabelle, zelle, name, titel, quelle);
                zelle.indexProperty().addListener((o, a, b) -> aktualisieren.run());
                zelle.itemProperty().addListener((o, a, b) -> aktualisieren.run());
                zelle.emptyProperty().addListener((o, a, b) -> aktualisieren.run());
                zelle.tableRowProperty().addListener((o, a, zeile) -> {
                    if (zeile != null) {
                        ((TableRow) zeile).itemProperty().addListener((p, x, y) -> aktualisieren.run());
                    }
                });
                return zelle;
            });
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T> void markieren(TableView<T> tabelle, TableCell zelle, String spaltenName, List<String> titel,
                                      Function<T, List<de.studienplaner.service.Warnung>> quelle) {
        List<de.studienplaner.service.Warnung> alle = List.of();
        int index = zelle.getIndex();
        if (!zelle.isEmpty() && index >= 0 && index < tabelle.getItems().size()) {
            alle = quelle.apply(tabelle.getItems().get(index));
        }
        boolean hier = alle.stream().anyMatch(w -> spaltenName.equals(warnSpaltenName(w.feld(), titel)));
        zelle.pseudoClassStateChanged(WARNFELD, hier);
        Object alt = zelle.getProperties().remove("warnTipp");
        if (alt instanceof Tooltip tipp) {
            Tooltip.uninstall(zelle, tipp);
        }
        if (hier) {
            Tooltip tipp = warnTooltip(zellText(alle.stream()
                    .filter(w -> spaltenName.equals(warnSpaltenName(w.feld(), titel)))
                    .map(de.studienplaner.service.Warnung::text).toList()));
            Tooltip.install(zelle, tipp);
            zelle.getProperties().put("warnTipp", tipp);
        }
    }

    /** Eine leere, unsichtbare Meldung (zentrale Komponente für Fehler, Warnungen und Hinweise, siehe MeldungBox). */
    static MeldungBox meldung() {
        return new MeldungBox();
    }

    /** Eine fertige Meldung in diesem Typ. */
    static MeldungBox meldung(MeldungBox.Typ typ, String text) {
        return new MeldungBox(typ, text);
    }

    /** Überschrift einer Seite oder eines Formulars (CSS-Klasse "ueberschrift": 16 px, fett, #212121). */
    static Label ueberschrift(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("ueberschrift");
        return label;
    }

    /**
     * Beschriftung eines Formularfelds: die EINZIGE Fabrik dafür (CSS-Klasse "form-beschriftung": 12 px, normal, #212121).
     * Die Beschriftung sieht überall gleich aus, auch wenn das Feld gesperrt ist, einen Fehler oder eine Warnung hat; nur das
     * Eingabefeld selbst wird ausgegraut, nie seine Beschriftung.
     */
    static Label beschriftung(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("form-beschriftung");
        label.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE); // nie mit "…" gekürzt, auch wenn das Feld daneben Platz fordert
        return label;
    }

    /** Platzhalter optionaler Felder: genau dieses Wort. Wer mehr erklären will, nimmt den Tooltip ({@link #optional(TextInputControl, String)}). */
    static final String OPTIONAL = "optional";

    /** Macht ein Textfeld zum optionalen Feld (Platzhalter "optional"). */
    static void optional(javafx.scene.control.TextInputControl feld) {
        feld.setPromptText(OPTIONAL);
    }

    /** Wie oben mit einer Erklärung als Tooltip, z. B. "Leer = Name des Job-Profils." */
    static void optional(javafx.scene.control.TextInputControl feld, String erklaerung) {
        optional(feld);
        feld.setTooltip(TooltipFabrik.geteilt(erklaerung));
    }

    /** Optionales Datumsfeld (Platzhalter "optional", Erklärung als Tooltip am Feld). */
    static void optional(javafx.scene.control.DatePicker feld, String erklaerung) {
        feld.setPromptText(OPTIONAL);
        feld.setTooltip(TooltipFabrik.geteilt(erklaerung));
    }

    /** Der Speichern-Knopf (GrundKnopf) einer Knopfzeile aus {@code formularKnoepfe}. */
    static GrundKnopf speichernKnopf(HBox knoepfe) {
        return (GrundKnopf) knoepfe.getChildren().get(0);
    }

    /**
     * GridPane mit zwei Spalten (Beschriftung | Feld) für alle Formulare: Die Beschriftungsspalte ist
     * überall gleich breit (BESCHRIFTUNG_BREITE), die Felder stehen linksbündig untereinander, die
     * Feldspalte ist höchstens 400 px breit.
     */
    static GridPane formularRaster() {
        GridPane raster = new GridPane();
        raster.setHgap(10);
        raster.setVgap(8);
        ColumnConstraints beschriftung = new ColumnConstraints();
        // min = bevorzugt = max: Die Spalte wächst und schrumpft nie.
        beschriftung.setMinWidth(BESCHRIFTUNG_BREITE);
        beschriftung.setPrefWidth(BESCHRIFTUNG_BREITE);
        beschriftung.setMaxWidth(BESCHRIFTUNG_BREITE);
        beschriftung.setHalignment(HPos.LEFT);
        ColumnConstraints feld = new ColumnConstraints();
        feld.setMaxWidth(MAX_FELDBREITE);
        feld.setHalignment(HPos.LEFT);
        raster.getColumnConstraints().addAll(beschriftung, feld);
        // USE_PREF_SIZE: Das Raster wird nur so breit wie sein Inhalt
        // und nicht über die ganze Fensterbreite gezogen.
        raster.setMaxWidth(Region.USE_PREF_SIZE);
        return raster;
    }

    /**
     * Blendet ein Element ein oder aus. visible = wird gezeichnet,
     * managed = belegt Platz im Layout. Nur beides zusammen lässt es ganz verschwinden.
     */
    static void sichtbar(Node element, boolean sichtbar) {
        element.setVisible(sichtbar);
        element.setManaged(sichtbar);
    }

    /**
     * Textfeld für eine ganze Zahl ohne Pfeile: Es nimmt nur Ziffern an (TextFormatter).
     * Die Grenzen (z. B. 1 bis 20) prüft der Service.
     *
     * @param start Startwert, wird als Text eingetragen
     */
    static TextField zahlenFeld(int start) {
        TextField feld = new TextField(String.valueOf(start));
        feld.setTextFormatter(nurZiffern());
        return feld;
    }

    /** Setzt den Wert eines Zahlenfelds (immer über diese Methode, damit der Text einheitlich ist). */
    static void zahlSetzen(TextField feld, int wert) {
        feld.setText(String.valueOf(wert));
    }

    /** Liest ein PFLICHT-Zahlenfeld. Leer ist ein Fehler. */
    static int zahl(TextField feld) {
        String text = feld.getText();
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(Sprache.t("Bitte alle Pflichtfelder mit einer Zahl ausfüllen.", "Please fill in all required fields with a number."));
        }
        return Integer.parseInt(text.strip());
    }

    /** Liest ein OPTIONALES Zahlenfeld mit Standardwert 0: leer ergibt 0, kein Fehler. */
    static int zahlOderNull(TextField feld) {
        String text = feld.getText();
        return text == null || text.isBlank() ? 0 : Integer.parseInt(text.strip());
    }

    /** Textfeld für eine Zahl, die man auch leer lassen darf (leer = keine Vorgabe). */
    static TextField optionalesZahlenfeld() {
        TextField feld = new TextField();
        feld.setPromptText(OPTIONAL);
        feld.setTextFormatter(nurZiffern());
        return feld;
    }

    /** Liest ein optionales Zahlenfeld: leer ergibt null, sonst die Zahl. */
    /** Runde 8: eine ganze Zahl aus einem Text; leer oder unlesbar = null (ohne TextFormatter). */
    static Integer optionaleZahlSicher(String text) {
        try {
            return text == null || text.isBlank() ? null : Integer.valueOf(text.strip());
        } catch (NumberFormatException unlesbar) {
            return null;
        }
    }

    static Integer optionaleZahl(TextField feld) {
        String text = feld.getText();
        if (text == null || text.isBlank()) {
            return null;
        }
        // Integer.valueOf ist sicher, weil der TextFormatter nur Ziffern zulässt.
        return Integer.valueOf(text);
    }

    /**
     * Erzeugt eine Tabellenspalte. S ist der Typ einer Zeile (z. B. Studiengang),
     * T der Typ des angezeigten Werts. Die Funktion "wert" holt den Wert aus der Zeile.
     */
    static <S, T> TableColumn<S, T> spalte(String titel, Function<S, T> wert) {
        TableColumn<S, T> spalte = new TableColumn<>(titel);
        // Für jede Zeile ruft JavaFX diese Lambda-Funktion auf: zeile.getValue() ist das Zeilenobjekt.
        // ReadOnlyObjectWrapper verpackt den Wert so, wie die Tabelle ihn erwartet.
        spalte.setCellValueFactory(zeile -> new ReadOnlyObjectWrapper<>(wert.apply(zeile.getValue())));
        // Texte wie „14.11.2026“ oder „5,02 km“ sortieren nach Datum und Zahl, nicht nach Buchstaben (Runde 7)
        spalte.setComparator((a, b) -> a instanceof String x && b instanceof String y ? de.studienplaner.service.AnzeigeVergleich.vergleichen(x, y)
                : TableColumn.DEFAULT_COMPARATOR.compare(a, b));
        return spalte;
    }

    /**
     * Tooltip an der Spaltenüberschrift. Eine TableColumn ist kein Control und hat keinen Tooltip,
     * deshalb wird die Überschrift als Label (mit Tooltip) in die Kopfzeile gesetzt.
     */
    static void kopfTooltip(TableColumn<?, ?> spalte, String text) {
        HBox kopf = erklaert(new Label(spalte.getText()), text);
        spalte.setText("");
        spalte.setGraphic(kopf);
        // Das "?" braucht Platz: feste Spalten werden um seine Breite breiter, damit der Titel nie gekürzt wird.
        if (spalte.getMinWidth() == spalte.getMaxWidth() && spalte.getMaxWidth() > 0) {
            double breite = spalte.getMinWidth() + HILFE_PLATZ;
            spalte.setMinWidth(breite);
            spalte.setPrefWidth(breite);
            spalte.setMaxWidth(breite);
        }
    }

    /** So viel Platz braucht das "?" hinter einem Titel (Symbol plus Abstand). */
    static final double HILFE_PLATZ = 22;

    /**
     * DER Baustein für Erklärungen beim Hovern: Titel mit dem kleinen grauen "?" dahinter; die Erklärung erscheint als Tooltip am
     * ganzen Titel UND am Symbol (TooltipFabrik, 0,5 s). Titel, die keine Erklärung brauchen, bekommen weder Tooltip noch Symbol.
     */
    static HBox erklaert(Label titel, String erklaerung) {
        titel.setTooltip(TooltipFabrik.geteilt(erklaerung));
        HBox box = new HBox(4, titel, HilfeSymbol.neu(erklaerung));
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().add("erklaertes-label");
        return box;
    }

    /** Wie {@link #erklaert}, mit der Beschriftung eines Formularfelds. */
    static HBox erklaertesLabel(String text, String erklaerung) {
        return erklaert(beschriftung(text), erklaerung);
    }

    /** Wie spalte(), aber rechtsbündig, damit Zahlen untereinander stehen. */
    static <S> TableColumn<S, Integer> zahlenSpalte(String titel, Function<S, Integer> wert) {
        TableColumn<S, Integer> spalte = spalte(titel, wert);
        zentriert(spalte);
        return spalte;
    }

    /** "1. Termin" / "2. Termin" (Termin im Semester). */
    static String terminText(Integer terminNr) {
        return terminNr == null ? "–" : Sprache.englisch() ? "Event " + terminNr : terminNr + ". Termin";
    }

    /** Zusatz für Meldungen: nur der 2. Termin wird genannt, z. B. ", 2. Termin". */
    static String terminZusatz(Integer terminNr) {
        return terminNr != null && terminNr == 2 ? Sprache.t(", 2. Termin", ", event 2") : "";
    }

    /**
     * Füllt die Auswahl "Termin" (1. / 2. Termin) mit den Terminen, die der Service als wählbar liefert.
     * Die Auswahl ist nie ausgegraut und nie leer, außer bei Versuchen ohne Semester (dort zeigt sie "–").
     * Liefert der Service keinen Termin (oder ist noch kein Semester gewählt), stehen beide Termine in
     * der Liste; ungültige Wahlen lehnt der Service beim Speichern ab.
     * Vorauswahl: bevorzugt, sonst der 1. Termin, wenn er in der Liste steht, sonst der erste.
     *
     * @param ohneSemester true bei Versuchen ohne Semester: Auswahl gesperrt, zeigt "–"
     */
    static void terminAuswahlFuellen(ComboBox<Integer> auswahl, List<Integer> termine, Integer bevorzugt,
                                     boolean ohneSemester) {
        auswahl.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Integer termin) {
                return termin == null ? "–" : terminText(termin);
            }

            @Override
            public Integer fromString(String text) {
                return null;
            }
        });
        auswahl.setStyle("-fx-opacity: 1;");
        if (ohneSemester) {
            auswahl.getItems().clear();
            auswahl.setValue(null);
            platzhalterAuswahl(auswahl, "–");
            auswahl.setDisable(true);
            return;
        }
        List<Integer> liste = termine.isEmpty() ? List.of(1, 2) : termine;
        auswahl.setDisable(false);
        auswahl.getItems().setAll(liste);
        if (bevorzugt != null && liste.contains(bevorzugt)) {
            auswahl.setValue(bevorzugt);
        } else {
            auswahl.setValue(liste.contains(1) ? 1 : liste.get(0));
        }
    }

    /**
     * Spaltenbreiten für Tabellen: Nur "Name" (bzw. "Modul") und "Kommentar" wachsen und schrumpfen
     * (mindestens 80). Alle anderen bekannten Spalten haben eine feste Breite, die für ihren (vom
     * Programm erzeugten) Inhalt reicht, damit dort nie "…" steht: CP 46, Bereich 90, Ergebnis 105
     * ("Nicht bestanden"), Versuch 130, Termin 80, Prüfungsdatum 110, Semester 120, Note 50, Datum 105,
     * Uhrzeit 70, Verbleibend 100. Warn- und Aktionsspalte setzen ihre Breite selbst (36 bzw. 32 px pro
     * Symbol plus 8 px) und werden nie verdrängt. Nur Texte des Nutzers (Name, Bereich) dürfen mit "…"
     * gekürzt werden; dann zeigt ein Tooltip den ganzen Text. Spalten mit anderem Titel bleiben unverändert.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void spaltenBreiten(TableView<?> tabelle) {
        ausrichten(tabelle);
        for (TableColumn spalte : tabelle.getColumns()) {
            String titel = deutscherTitel(spalte.getText());
            // Die wachsenden Spalten: Name/Modul (Text des Nutzers) und Kommentar, mindestens 80.
            if ("Name".equals(titel) || "Modul".equals(titel)) {
                spalte.setMinWidth(80);
                spalte.setPrefWidth(140);
                nutzerTextMitTooltip(spalte);
                continue;
            }
            if ("Kommentar".equals(titel)) {
                spalte.setMinWidth(80);
                continue;
            }
            double fest = Leistungseinheit.name().equals(titel) ? 46 : switch (titel) {
                case "Bereich" -> 90;
                case "Ergebnis" -> ERGEBNIS_BREITE;
                case "Versuch" -> 130;
                case "Termin" -> 80;
                case "Prüfungsdatum" -> 110;
                case "Semester" -> 120;
                case "Angeboten" -> 120; // "Beide Semester" (Messung A2-B3: bei 90 px gekürzt)
                case "Note" -> 50;
                case "Datum" -> 105;
                case "Uhrzeit" -> 70;
                case "Verbleibend" -> 100;
                default -> 0;
            };
            if (fest > 0) {
                spalte.setMinWidth(fest);
                spalte.setPrefWidth(fest);
                spalte.setMaxWidth(fest);
            }
            if ("Bereich".equals(titel)) {
                nutzerTextMitTooltip(spalte);
            }
        }
    }

    /**
     * Eine Spalte mit vom Programm erzeugtem Text wächst auf die Breite ihres längsten Textes, damit dort nie "…" steht; nur diese
     * Spalte wird breiter (die Schrift kommt aus der Zelle, also aus der CSS).
     */
    static void spalteWaechstMit(TableCell<?, ?> zelle, String text) {
        if (zelle.getTableColumn() == null || text == null) {
            return;
        }
        javafx.scene.text.Text probe = new javafx.scene.text.Text(text);
        probe.setFont(zelle.getFont());
        double noetig = Math.ceil(probe.getLayoutBounds().getWidth() + zelle.getPadding().getLeft() + zelle.getPadding().getRight()) + 4;
        if (noetig > zelle.getTableColumn().getMinWidth()) {
            zelle.getTableColumn().setMinWidth(noetig);
            zelle.getTableColumn().setPrefWidth(noetig);
            if (zelle.getTableColumn().getMaxWidth() < noetig) {
                zelle.getTableColumn().setMaxWidth(noetig); // eine feste Spalte bleibt fest, nur eben breiter: Sie nimmt nie mehr Platz als ihr Inhalt
            }
        }
    }

    // Eine nie gezeigte Tabellenzelle zum Messen: Sie hat Schrift und Innenabstand aus studienplaner.css.
    /** Höchstbreite der Modul-Spalte nach Kürzel; ein längerer Anzeigename (Modul ohne Kürzel) wird gekürzt, der Tooltip zeigt den vollen Namen. */
    static final double MODUL_KUERZEL_MAX = 140;

    /**
     * Die Modul-Spalte ist fest so breit wie ihr längster Anzeigename (Kürzel, gemessen wie die Zelle), mindestens wie der Kopf "Modul", höchstens
     * {@link #MODUL_KUERZEL_MAX}: Sie wächst nie (Klausur-Planer und Klausurübersicht, eine Regel). {@code anzeigen} sind alle Anzeigenamen des Profils, damit die
     * Breite in jedem Semester gleich ist.
     */
    static void modulSpalteNachKuerzel(TableColumn<?, ?> spalte, java.util.Collection<String> anzeigen) {
        double breite = Math.max(zellenBreite(Sprache.t("Modul", "Module"), true), anzeigen.stream().filter(t -> t != null).mapToDouble(t -> zellenBreite(t, false)).max().orElse(0));
        breite = Math.min(MODUL_KUERZEL_MAX, breite);
        spalte.setMinWidth(breite);
        spalte.setPrefWidth(breite);
        spalte.setMaxWidth(breite);
    }

    private static TableCell<Object, Object> messZelle;

    /**
     * Die Breite, die ein Text in einer Tabellenzelle braucht (Schrift und Innenabstand der Zelle aus der CSS, mit 4 px Luft); {@code fett} für
     * Zellen mit fetter Warnschrift. So lässt sich eine Spalte vor dem Zeichnen auf ihren längsten Text legen (nichts wird gekürzt).
     */
    static double zellenBreite(String text, boolean fett) {
        if (messZelle == null) {
            messZelle = new TableCell<>();
            StackPane tabelle = new StackPane(messZelle);
            tabelle.getStyleClass().add("table-view"); // die CSS gibt Zellen nur in einer Tabelle ihren Innenabstand ("2 6 2 6")
            javafx.scene.Scene szene = new javafx.scene.Scene(tabelle);
            szene.getStylesheets().add(Formularbausteine.class.getResource("/studienplaner.css").toExternalForm());
        }
        messZelle.applyCss();
        javafx.scene.text.Font schrift = messZelle.getFont();
        javafx.scene.text.Text probe = new javafx.scene.text.Text(text);
        probe.setFont(fett ? javafx.scene.text.Font.font(schrift.getFamily(), javafx.scene.text.FontWeight.BOLD, schrift.getSize()) : schrift);
        return Math.ceil(probe.getLayoutBounds().getWidth() + messZelle.getPadding().getLeft() + messZelle.getPadding().getRight()) + 4;
    }

    /** Einfache Textspalte: "…" bei zu langem Text, der Tooltip zeigt ihn ganz. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void nutzerTextMitTooltip(TableColumn spalte) {
        if (spalte.getCellFactory() != TableColumn.DEFAULT_CELL_FACTORY) {
            return; // eigene Zelle (z. B. mit Farbe): nicht anfassen
        }
        spalte.setCellFactory(s -> new TableCell<Object, Object>() {
            @Override
            protected void updateItem(Object wert, boolean leer) {
                super.updateItem(wert, leer);
                String text = leer || wert == null ? null : wert.toString();
                setText(text);
                setTooltip(text == null || text.isEmpty() ? null : TooltipFabrik.geteilt(text));
            }
        });
    }

    /**
     * Früher hatte jede Seite ihren eigenen Leerklick-Filter. Heute gibt es genau EINE Lösung für die ganze App
     * (Leerklick.installieren, am Szenen-Filter in StudienplanerFx); diese Methode bleibt nur, damit die Aufrufe
     * der Seiten nichts mehr doppelt tun. Sie macht nichts.
     */
    static void auswahlBeiLeerklickLoeschen(Node wurzel, TableView<?> tabelle) {
        // absichtlich leer: siehe Leerklick
    }

    /**
     * Die EINE Zelle für Auswahllisten mit Platzhalter ("Wähle ein Job-Profil", "Wähle eine Zielnote", das unbekannte Kürzel im Klausur-Termin-Import):
     * Der Platzhalter ist dunkelgrau auf hellgrauem Grund, kursiv und nicht wählbar (CSS-Klasse {@code auswahl-platzhalter}); er wird
     * nie blau hinterlegt, auch nicht als gewählter Eintrag oder unter der Maus. Als Knopfzelle gesetzt ({@code knopf}) zeigt auch die gewählte
     * Anzeige ihn so.
     */
    static <T> ListCell<T> platzhalterZelle(Function<T, String> text, Predicate<T> istPlatzhalter, boolean knopf) {
        return platzhalterZelle(text, istPlatzhalter, knopf, null);
    }

    /** Wie oben; {@code leerText} (nur als Knopfzelle) steht grau da, solange nichts gewählt ist (null = die Box zeigt dann nichts). */
    static <T> ListCell<T> platzhalterZelle(Function<T, String> text, Predicate<T> istPlatzhalter, boolean knopf, String leerText) {
        return new ListCell<>() {
            @Override
            protected void updateItem(T eintrag, boolean leer) {
                super.updateItem(eintrag, leer);
                getStyleClass().remove("auswahl-platzhalter");
                boolean ohneEintrag = leer || eintrag == null;
                boolean platzhalter = ohneEintrag ? knopf && leerText != null : istPlatzhalter.test(eintrag);
                setText(ohneEintrag ? (platzhalter ? leerText : null) : text.apply(eintrag));
                setDisable(platzhalter && !knopf);
                if (platzhalter) {
                    getStyleClass().add("auswahl-platzhalter");
                }
            }
        };
    }

    /**
     * Die EINE Art, einer Auswahl ohne Vorgabe (Wert null) einen Platzhalter zu geben: Der Text steht grau (Klasse {@code auswahl-platzhalter})
     * in der Box, ist kein Eintrag der Liste und damit nie wählbar. Ersetzt {@code setPromptText} auf ComboBoxen (das zeigt in JavaFX
     * sonst schwarzen Text). Der Text der Einträge kommt aus dem Converter der Box. Der Prompt-Text wird hier (und nur hier) mitgesetzt,
     * weil JavaFX ihn nach jedem Update in die Knopfzelle schreibt; die Farbe kommt trotzdem von der Zelle.
     */
    static <T> void platzhalterAuswahl(ComboBox<T> box, String text) {
        box.setPromptText(text);
        Function<T, String> anzeige = eintrag -> box.getConverter() == null ? String.valueOf(eintrag) : box.getConverter().toString(eintrag);
        box.setCellFactory(liste -> platzhalterZelle(anzeige, eintrag -> false, false));
        box.setButtonCell(platzhalterZelle(anzeige, eintrag -> false, true, text));
    }

    /**
     * Ein Dropdown in einer Tabellenzelle: EINE kompakte Klasse (Schrift 12 px normal, feste Höhe, Zeilenhöhe der Tabelle passt dazu),
     * damit nichts abgeschnitten wird und Bereichs- und Modulzeilen gleich aussehen. Alle Dropdowns in Zellen gehen hierüber.
     */
    static void zellenAuswahl(TableCell<?, ?> zelle, ComboBox<?> box) {
        box.getStyleClass().add("zellen-auswahl");
        box.setMaxWidth(Double.MAX_VALUE);
        if (!zelle.getStyleClass().contains("auswahl-zelle")) {
            zelle.getStyleClass().add("auswahl-zelle");
        }
        zelle.setGraphic(box);
    }

    /** Lässt in einem Textfeld nur Ziffern zu. Jedes Feld braucht einen eigenen Formatter. */
    private static TextFormatter<String> nurZiffern() {
        return new TextFormatter<>(
                aenderung -> aenderung.getControlNewText().matches(NUR_ZIFFERN) ? aenderung : null);
    }
}
