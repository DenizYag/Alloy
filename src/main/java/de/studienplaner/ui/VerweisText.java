package de.studienplaner.ui;

import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.TippText;
import javafx.scene.control.Hyperlink;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.function.Consumer;

/**
 * Ein Satz, in dem einzelne Wörter zu anderen Seiten führen (der EINE Baustein dafür): Im Text steht {@code [Wort|ZIEL]} wie bei den
 * Tipps (ZIEL ist der Name eines {@link Navigationsziel}); das Wort wird ein Text-Link (Stil text-link), der Klick geht über die
 * Navigation. Der übrige Text bricht um und wird nie abgeschnitten.
 */
final class VerweisText {

    /** Wann die Aktion läuft: nach dem Klick-Ereignis (die Seite mit dem Link wird dabei ersetzt). Tests setzen {@code Runnable::run}. */
    static java.util.function.Consumer<Runnable> spaeter = javafx.application.Platform::runLater;

    private VerweisText() {
    }

    static TextFlow bauen(String markup, String textKlasse, Consumer<Navigationsziel> navigation) {
        TextFlow fluss = new TextFlow();
        for (TippText.Teil teil : TippText.Tipp.aus(markup, null).teile()) {
            if (teil.istLink() && teil.ziel() != null) {
                Hyperlink link = new Hyperlink(teil.text());
                link.getStyleClass().add("text-link");
                // erst nach dem Ereignis wechseln: Die Seite, auf der der Link liegt, wird dabei ersetzt
                link.setOnAction(event -> spaeter.accept(() -> navigation.accept(teil.ziel())));
                fluss.getChildren().add(link);
            } else {
                Text text = new Text(teil.text());
                text.getStyleClass().add(textKlasse);
                fluss.getChildren().add(text);
            }
        }
        return fluss;
    }

    /** Ein Satz "<text><Wort>." mit einem Link-Wort am Ende (zum Beispiel der Name eines Plans); ohne weiteres Markup. */
    static TextFlow bauen(String text, String textKlasse, Consumer<Navigationsziel> navigation, String wort, Navigationsziel ziel) {
        TextFlow fluss = new TextFlow();
        Text anfang = new Text(text);
        anfang.getStyleClass().add(textKlasse);
        Hyperlink link = new Hyperlink(wort);
        link.getStyleClass().add("text-link");
        link.setOnAction(event -> spaeter.accept(() -> navigation.accept(ziel)));
        Text punkt = new Text(".");
        punkt.getStyleClass().add(textKlasse);
        fluss.getChildren().addAll(anfang, link, punkt);
        return fluss;
    }
}
