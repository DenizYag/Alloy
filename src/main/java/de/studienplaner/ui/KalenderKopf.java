package de.studienplaner.ui;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.IcsText;
import de.studienplaner.service.KalenderNavigation;
import de.studienplaner.service.KalenderNavigation.Ansicht;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;

/**
 * Kopfzeile über Tag, Woche und Monat: "Heute", ‹, ›, Titel und die Auswahlfelder Tag (nur Tag und Woche),
 * Monat und Jahr. Die Auswahlfelder zeigen immer den angezeigten Wert und scrollen beim Aufklappen zu ihm.
 * Die Kopfzeile rechnet nicht selbst: Navigation und Titel kommen aus KalenderNavigation.
 */
class KalenderKopf extends HBox {

    private final Button zurueck = new Button("‹");
    private final Button weiter = new Button("›");
    private final Label titel = new Label();
    private final ComboBox<Integer> tagAuswahl = new ComboBox<>();
    private final ComboBox<Month> monatAuswahl = new ComboBox<>();
    private final ComboBox<Integer> jahrAuswahl = new ComboBox<>();
    private final Consumer<LocalDate> springen;
    // Verhindert, dass das Setzen der Auswahlfelder durch setzen() selbst wieder springen() auslöst.
    private boolean aktualisiere;

    /**
     * @param heute       "Heute" wurde geklickt
     * @param verschieben ‹ (-1) oder › (+1) wurde geklickt
     * @param springen    ein Auswahlfeld wurde geändert; bekommt das gewählte Datum (Tag, Monat, Jahr)
     */
    KalenderKopf(Runnable heute, IntConsumer verschieben, Consumer<LocalDate> springen) {
        getStyleClass().add(Leerklick.KALENDERBEREICH);
        this.springen = springen;
        Button heuteKnopf = new Button(AnsichtText.HEUTE);
        heuteKnopf.setOnAction(event -> heute.run());
        zurueck.setOnAction(event -> verschieben.accept(-1));
        weiter.setOnAction(event -> verschieben.accept(1));
        titel.setFont(Font.font(null, FontWeight.BOLD, 16));
        titel.setPadding(new Insets(0, 0, 0, 8));

        monatAuswahl.getItems().setAll(Month.values());
        monatAuswahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(Month m) {
                return m == null ? "" : m.getDisplayName(TextStyle.FULL_STANDALONE, de.studienplaner.service.Sprache.locale());
            }

            @Override
            public Month fromString(String text) {
                return null;
            }
        });
        jahrAuswahl.getItems().setAll(IntStream.rangeClosed(KalenderNavigation.FRUEHESTES_DATUM.getYear(),
                KalenderNavigation.SPAETESTES_DATUM.getYear()).boxed().toList());
        for (ComboBox<?> auswahl : new ComboBox<?>[] {tagAuswahl, monatAuswahl, jahrAuswahl}) {
            Formularbausteine.beimAufklappenZumWertScrollen(auswahl);
            auswahl.valueProperty().addListener((eigenschaft, vorher, jetzt) -> auswahlGeaendert());
        }
        tagAuswahl.setPrefWidth(70);

        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        setSpacing(6);
        setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(heuteKnopf, zurueck, weiter, titel, abstand, tagAuswahl, monatAuswahl, jahrAuswahl);
    }

    /** Hängt hinten den Knopf „Als .ics speichern“ an (nur der Kalender, nicht die Termine-Ansicht). */
    void exportSetzen(Runnable export) {
        Button knopf = new Button(IcsText.EXPORT);
        knopf.setTooltip(TooltipFabrik.geteilt(IcsText.EXPORT_TIPP));
        knopf.setOnAction(event -> export.run());
        getChildren().add(knopf);
    }

    /**
     * Zeigt Titel und Auswahlfelder für die Ansicht.
     *
     * @param datum der angezeigte Tag (Tag, Woche) bzw. ein Tag im angezeigten Monat (Monat)
     */
    void setzen(Ansicht ansicht, LocalDate datum) {
        aktualisiere = true;
        // Die Pfeile haben keine Beschriftung: Der Tooltip sagt, was sie blättern.
        String einheit = switch (ansicht) {
            case TAG -> "Tag";
            case WOCHE -> "Woche";
            case MONAT -> "Monat";
        };
        String endung = ansicht == Ansicht.WOCHE ? "e" : "er";
        zurueck.setTooltip(TooltipFabrik.geteilt("Vorherig" + endung + " " + einheit));
        weiter.setTooltip(TooltipFabrik.geteilt("Nächst" + endung + " " + einheit));
        titel.setText(KalenderNavigation.titel(datum, ansicht));
        Formularbausteine.sichtbar(tagAuswahl, ansicht != Ansicht.MONAT);
        tagAuswahl.getItems().setAll(IntStream.rangeClosed(1, YearMonth.from(datum).lengthOfMonth()).boxed().toList());
        tagAuswahl.setValue(datum.getDayOfMonth());
        monatAuswahl.setValue(datum.getMonth());
        jahrAuswahl.setValue(datum.getYear());
        aktualisiere = false;
    }

    private void auswahlGeaendert() {
        if (aktualisiere || monatAuswahl.getValue() == null || jahrAuswahl.getValue() == null) {
            return;
        }
        YearMonth monat = YearMonth.of(jahrAuswahl.getValue(), monatAuswahl.getValue());
        int tag = tagAuswahl.getValue() == null ? 1 : Math.min(tagAuswahl.getValue(), monat.lengthOfMonth());
        springen.accept(monat.atDay(tag));
    }
}
