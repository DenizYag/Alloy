package de.studienplaner.ui;

import de.studienplaner.service.Navigationsziel;
import javafx.scene.control.Hyperlink;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ein Satz, in dem einzelne Wörter zu anderen Seiten führen (der EINE Baustein dafür): Im Text steht {@code [Wort|ZIEL]} oder
 * {@code [Wort|ZIEL:Kontext]} (ZIEL ist der Name eines {@link Navigationsziel}, der Kontext zum Beispiel ein Reiter oder ein Semester);
 * das Wort wird ein Text-Link (Stil text-link), der Klick geht über die Navigation. Der übrige Text bricht um und wird nie abgeschnitten.
 */
final class VerweisText {

    /** Wann die Aktion läuft: nach dem Klick-Ereignis (die Seite mit dem Link wird dabei ersetzt). Tests setzen {@code Runnable::run}. */
    static java.util.function.Consumer<Runnable> spaeter = javafx.application.Platform::runLater;

    private static final Pattern LINK = Pattern.compile("\\[([^|\\]]+)\\|([A-Z_]+)(?::([^\\]]+))?]");

    private VerweisText() {
    }

    /** Ohne Kontext (die Navigation bekommt nur das Ziel). */
    static TextFlow bauen(String markup, String textKlasse, Consumer<Navigationsziel> navigation) {
        return bauenMitKontext(markup, textKlasse, (ziel, kontext) -> navigation.accept(ziel));
    }

    static TextFlow bauenMitKontext(String markup, String textKlasse, BiConsumer<Navigationsziel, Object> navigation) {
        TextFlow fluss = new TextFlow();
        Matcher m = LINK.matcher(markup);
        int pos = 0;
        while (m.find()) {
            textTeil(fluss, markup.substring(pos, m.start()), textKlasse);
            Navigationsziel ziel = Navigationsziel.valueOf(m.group(2));
            Object kontext = m.group(3);
            if (!de.studienplaner.service.AppBereiche.sichtbar(ziel)) { // Ziel in einem ausgeschalteten Bereich: das Wort bleibt, ohne Link
                textTeil(fluss, m.group(1), textKlasse);
                pos = m.end();
                continue;
            }
            Hyperlink link = new Hyperlink(m.group(1));
            link.getStyleClass().add("text-link");
            // erst nach dem Ereignis wechseln: Die Seite, auf der der Link liegt, wird dabei ersetzt
            link.setOnAction(event -> spaeter.accept(() -> navigation.accept(ziel, kontext)));
            fluss.getChildren().add(link);
            pos = m.end();
        }
        textTeil(fluss, markup.substring(pos), textKlasse);
        return fluss;
    }

    private static void textTeil(TextFlow fluss, String text, String textKlasse) {
        if (!text.isEmpty()) {
            Text t = new Text(text);
            t.getStyleClass().add(textKlasse);
            fluss.getChildren().add(t);
        }
    }

    /** Ein Satz "<text><Wort>." mit einem Link-Wort am Ende (zum Beispiel der Name eines Plans); ohne weiteres Markup. */
    static TextFlow bauen(String text, String textKlasse, Consumer<Navigationsziel> navigation, String wort, Navigationsziel ziel) {
        if (!de.studienplaner.service.AppBereiche.sichtbar(ziel)) { // kein toter Link: der Satz steht ohne Link da
            return bauen(text + wort + ".", textKlasse, z -> { });
        }
        return bauen(text, textKlasse, () -> navigation.accept(ziel), wort);
    }

    /** Wie oben, der Klick führt die Aktion aus (nach dem Klick-Ereignis). */
    static TextFlow bauen(String text, String textKlasse, Runnable aktion, String wort) {
        TextFlow fluss = new TextFlow();
        Text anfang = new Text(text);
        anfang.getStyleClass().add(textKlasse);
        Hyperlink link = new Hyperlink(wort);
        link.getStyleClass().add("text-link");
        link.setOnAction(event -> spaeter.accept(aktion));
        Text punkt = new Text(".");
        punkt.getStyleClass().add(textKlasse);
        fluss.getChildren().addAll(anfang, link, punkt);
        return fluss;
    }
}
