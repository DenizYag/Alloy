package de.studienplaner.ui;

import de.studienplaner.service.LernplanText;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Eine Spalte mit mittig zentrierten Haken je Zeile. Der Kopftext "Im Plan" ist ein Link und schaltet alle wählbaren Zeilen an oder
 * (wenn alle schon an sind) aus. Gesperrte Zeilen haben einen gesperrten Haken mit Tooltip und werden vom Kopf nicht angefasst. Die Leertaste schaltet den Haken der gewählten Zeile. Die Spalte hält keinen Zustand:
 * Wer sie benutzt, ruft nach jeder Änderung {@link #aktualisieren}.
 */
final class HakenSpalte<S> {

    static final double BREITE = 84;
    /** Die Anzeige-Variante hat keinen Kopf-Link und braucht nur Platz für das Wort "Lernplan". */
    static final double ANZEIGE_BREITE = 72;

    private final TableColumn<S, Boolean> spalte = new TableColumn<>();
    private final Hyperlink kopf;
    private final Predicate<S> angehakt;
    private final Predicate<S> gesperrt;
    private final Function<S, String> sperrGrund;
    private final BiConsumer<S, Boolean> setzen;
    private Predicate<S> ohneHaken = z -> false;
    private List<S> zeilen = List.of();

    /**
     * @param sperrGrund  der Tooltip einer gesperrten Zeile
     * @param setzen      Haken einer Zeile geändert
     * @param alleSetzen  Kopf geklickt: alle wählbaren Zeilen an (true) oder aus (false)
     */
    HakenSpalte(Predicate<S> angehakt, Predicate<S> gesperrt, Function<S, String> sperrGrund, BiConsumer<S, Boolean> setzen,
                Consumer<Boolean> alleSetzen) {
        this(LernplanText.HAKEN_KOPF, LernplanText.HAKEN_ALLE_TIPP, angehakt, gesperrt, sperrGrund, setzen, alleSetzen);
    }

    /** Wie oben mit eigenem Kopftext und Tooltip (zum Beispiel im Klausur-Termin-Import). */
    HakenSpalte(String kopfText, String kopfTipp, Predicate<S> angehakt, Predicate<S> gesperrt, Function<S, String> sperrGrund,
                BiConsumer<S, Boolean> setzen, Consumer<Boolean> alleSetzen) {
        this.angehakt = angehakt;
        this.gesperrt = gesperrt;
        this.sperrGrund = sperrGrund;
        this.setzen = setzen;
        spalte.setSortable(false);
        spalte.setReorderable(false);
        spalte.setResizable(false);
        spalte.getProperties().put("zentriert", true); // der Kopf ist ein eigener Link, Formularbausteine.zentriert lässt ihn in Ruhe
        spalte.setMinWidth(BREITE);
        spalte.setPrefWidth(BREITE);
        spalte.setMaxWidth(BREITE);
        // Der Kopftext ist der Schalter: alle wählbaren Zeilen an, oder alle aus, wenn schon alle an sind (Enter und Leertaste bei Fokus).
        // Runde 8: ohne alleSetzen (null) schaltet der Kopf nichts (Finanzen „Fix“: ein Klick machte sonst alle Buchungen zu Fixkosten).
        kopf = HilfeLink.aktion(kopfText, () -> {
            if (alleSetzen != null) {
                alleSetzen.accept(!(wahlbar().allMatch(angehakt) && wahlbar().findAny().isPresent()));
                aktualisieren(zeilen);
            }
        });
        kopf.setTooltip(TooltipFabrik.geteilt(kopfTipp));
        if (alleSetzen != null) {
            spalte.setGraphic(kopf);
        } else {
            spalte.setGraphic(Formularbausteine.erklaert(new javafx.scene.control.Label(kopfText), kopfTipp));
        }
        spalte.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(angehakt.test(z.getValue())));
        spalte.setCellFactory(s -> new TableCell<>() {
            private final CheckBox hakenBox = new CheckBox();

            {
                setAlignment(Pos.CENTER);
                hakenBox.setFocusTraversable(false); // der Fokus bleibt auf der Tabelle: Die Leertaste schaltet die gewählte Zeile
                hakenBox.setOnAction(event -> {
                    S zeile = zeile();
                    if (zeile != null && !gesperrt.test(zeile)) {
                        setzen.accept(zeile, hakenBox.isSelected());
                    }
                });
            }

            private S zeile() {
                return getTableRow() == null ? null : getTableRow().getItem();
            }

            @Override
            protected void updateItem(Boolean wert, boolean leer) {
                super.updateItem(wert, leer);
                S zeile = leer ? null : zeile();
                if (zeile == null) {
                    setGraphic(null);
                    setTooltip(null);
                    return;
                }
                if (ohneHaken.test(zeile)) {
                    setGraphic(null);
                    setTooltip(TooltipFabrik.geteilt(sperrGrund.apply(zeile)));
                    return;
                }
                hakenBox.setSelected(angehakt.test(zeile));
                hakenBox.setDisable(gesperrt.test(zeile));
                // Der Tooltip hängt an der Zelle: Gesperrte Controls bekommen keine Mausereignisse.
                setTooltip(gesperrt.test(zeile) ? TooltipFabrik.geteilt(sperrGrund.apply(zeile)) : null);
                setGraphic(hakenBox);
            }
        });
    }

    /** Nur Anzeige: ein gesetzter Haken (nicht anklickbar) mit Tooltip je Zeile, gleiche Breite und Mitte wie die Haken der Spalte oben. */
    static <S> TableColumn<S, Boolean> anzeige(String titel, Predicate<S> an, Function<S, String> tooltip) {
        TableColumn<S, Boolean> spalte = new TableColumn<>(titel);
        spalte.setSortable(false);
        spalte.setReorderable(false);
        spalte.setResizable(false);
        spalte.setMinWidth(ANZEIGE_BREITE);
        spalte.setPrefWidth(ANZEIGE_BREITE);
        spalte.setMaxWidth(ANZEIGE_BREITE);
        spalte.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(an.test(z.getValue())));
        spalte.setCellFactory(s -> new TableCell<>() {
            private final CheckBox box = new CheckBox();

            {
                setAlignment(Pos.CENTER);
                box.setSelected(true);
                box.setMouseTransparent(true); // nur Anzeige; der Tooltip hängt an der Zelle
                box.setFocusTraversable(false);
            }

            @Override
            protected void updateItem(Boolean wert, boolean leer) {
                super.updateItem(wert, leer);
                S zeile = leer || getTableRow() == null ? null : getTableRow().getItem();
                boolean haken = zeile != null && an.test(zeile);
                setGraphic(haken ? box : null);
                setTooltip(haken ? TooltipFabrik.geteilt(tooltip.apply(zeile)) : null);
            }
        });
        return spalte;
    }

    /** Zeilen, die statt des gesperrten Hakens nur den Tooltip zeigen. */
    HakenSpalte<S> ohneHakenWenn(Predicate<S> bedingung) {
        this.ohneHaken = bedingung;
        return this;
    }

    TableColumn<S, Boolean> spalte() {
        return spalte;
    }

    Hyperlink kopfLink() {
        return kopf;
    }

    /** Die Leertaste schaltet den Haken der gewählten Zeile (Tabelle im Fokus). */
    void leertasteInstallieren(TableView<S> tabelle) {
        tabelle.addEventHandler(KeyEvent.KEY_PRESSED, event -> {
            S zeile = tabelle.getSelectionModel().getSelectedItem();
            if (event.getCode() == KeyCode.SPACE && !event.isConsumed() && zeile != null && !gesperrt.test(zeile)) {
                event.consume();
                setzen.accept(zeile, !angehakt.test(zeile));
            }
        });
    }

    /** Merkt die Zeilen für den Kopf-Link und sperrt ihn, wenn keine Zeile wählbar ist. */
    void aktualisieren(List<S> neueZeilen) {
        zeilen = neueZeilen;
        kopf.setDisable(wahlbar().findAny().isEmpty());
    }

    private java.util.stream.Stream<S> wahlbar() {
        return zeilen.stream().filter(gesperrt.negate());
    }
}
