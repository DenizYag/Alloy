package de.studienplaner.ui;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.JobService.KontoGruppe;
import de.studienplaner.service.Stundenkonto;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import static de.studienplaner.ui.Formularbausteine.abschnittskopf;

/**
 * Die kleinen Stundenkonto-Teile außerhalb des Tabs "Stundenkonto": die Zusammenfassung im rechten Feld der Job-Profile
 * (Kontostand, Soll pro Monat, Link "Zum Stundenkonto ›"), der Hinweis "Jetzt einrichten" und die Konto-Gruppen in der
 * Statistik der Einsätze. Hier wird nichts berechnet: Alle Zahlen kommen fertig aus {@link Stundenkonto}. Plus steht mit "+"
 * und grünem Wert, Minus mit dem echten Minuszeichen "−" und gedämpftem Rot, Null neutral: Das Vorzeichen steht immer auch
 * als Zeichen da (nie nur Farbe). Die Klassen konto-plus, konto-minus und konto-null stehen in studienplaner.css.
 */
final class StundenkontoBlock {

    static final String HINWEIS = "Minusstunden kürzen dein Gehalt nicht, das Konto zeigt es nur an.";
    static final String EINRICHTEN = "Stundenkonto: Trage die vereinbarten Stunden pro Woche ein.";

    private StundenkontoBlock() {
    }

    /** Ein Wert mit Vorzeichen in der passenden Farbe, z. B. "+2,50 h" (grün) oder "−3,00 h" (gedämpftes Rot). */
    static Label wert(int minuten, boolean mitEinheit, String vorsatz) {
        Label label = new Label(vorsatz + (mitEinheit ? Stundenkonto.vorzeichenText(minuten)
                : Stundenkonto.vorzeichenZahl(minuten)));
        label.getStyleClass().add(switch (Stundenkonto.vorzeichen(minuten)) {
            case PLUS -> "konto-plus";
            case MINUS -> "konto-minus";
            case NULL -> "konto-null";
        });
        return label;
    }

    static HBox zeile(String name, Node wert) {
        Label links = new Label(name);
        links.setWrapText(true);
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox zeile = new HBox(6, links, abstand, wert);
        zeile.setAlignment(Pos.CENTER_LEFT);
        return zeile;
    }

    private static Label fett(Label label) {
        label.setStyle("-fx-font-weight: bold;");
        return label;
    }

    // ---------- Zusammenfassung im rechten Feld der Job-Profile ----------

    /**
     * Der Block STUNDENKONTO mit Kontostand (groß und fett), Soll pro Monat und dem Link-Knopf "Zum Stundenkonto ›". Die
     * Monatsliste steht im Tab "Stundenkonto".
     */
    static VBox zusammenfassung(Stundenkonto.Ergebnis konto, Runnable zumKonto) {
        VBox box = new VBox(4);
        box.getChildren().add(abschnittskopf("Stundenkonto"));
        Label stand = wert(konto.kontostandMinuten(), true, "");
        stand.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");
        StatusSymbol.hinweisAn(stand, "Startsaldo plus die Salden aller abgeschlossenen Monate.");
        box.getChildren().add(zeile("Kontostand", stand));
        box.getChildren().add(TrackerRechts.zeile("Soll pro Monat", Stundenkonto.stundenText(konto.sollProMonatMinuten())));
        Button link = new Button(AnsichtText.ZUM_STUNDENKONTO);
        link.setOnAction(event -> zumKonto.run());
        VBox.setMargin(link, new Insets(6, 0, 0, 0));
        box.getChildren().add(link);
        return box;
    }

    /** Ein Gehalt-Job-Profil ohne vereinbarte Stunden: Hinweis und der Link-Knopf "Jetzt einrichten". */
    static VBox einrichten(Runnable jetztEinrichten) {
        VBox box = new VBox(4);
        box.getChildren().add(abschnittskopf("Stundenkonto"));
        box.getChildren().add(TrackerRechts.hinweis(EINRICHTEN));
        Button link = new Button(AnsichtText.JETZT_EINRICHTEN);
        link.setOnAction(event -> jetztEinrichten.run());
        VBox.setMargin(link, new Insets(6, 0, 0, 0));
        box.getChildren().add(link);
        return box;
    }

    // ---------- Gruppen in der Statistik der Einsätze ----------

    /**
     * Eine kleine Gruppe je Job-Profil unter STUNDEN: Soll und Ist des gewählten Monats, bei einem abgeschlossenen Monat sein
     * Saldo, beim laufenden "Voraussichtlich", bei einem künftigen nur das Soll, dazu der Kontostand (abgeschlossene Monate).
     */
    static VBox gruppe(KontoGruppe g) {
        // Zwei Zeilen: "Stundenkonto · Name" mit dem Kontostand rechts, darunter Soll, Ist und Saldo (klein, grau).
        VBox box = new VBox(0);
        Label name = new Label(AnsichtText.stundenkontoTitel(g.jobName()));
        name.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: -token-aktiv-text;");
        name.setMinWidth(0);
        name.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(name, javafx.scene.layout.Priority.ALWAYS);
        HBox kopf = new HBox(6, name, fett(wert(g.kontostandMinuten(), true, "")));
        kopf.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        VBox.setMargin(kopf, new Insets(4, 0, 0, 0));
        box.getChildren().add(kopf);
        String soll = "Soll " + Stundenkonto.stundenText(g.sollMinuten());
        String detail = switch (g.art()) {
            case ABGESCHLOSSEN -> soll + " · Ist " + Stundenkonto.stundenText(g.istMinuten()) + " · Saldo "
                    + Stundenkonto.vorzeichenText(g.saldoMinuten());
            case LAUFEND -> soll + " · Ist bisher " + Stundenkonto.stundenText(g.istMinuten()) + " · ≈ "
                    + Stundenkonto.vorzeichenText(g.saldoMinuten());
            case ZUKUNFT -> soll; // ein künftiger Monat hat noch kein Ist und keinen Saldo
        };
        Label zeile = TrackerRechts.hinweis(detail);
        zeile.setTooltip(TooltipFabrik.geteilt("Kontostand = Stand nach den abgeschlossenen Monaten. "
                + (g.art() == KontoGruppe.Art.LAUFEND ? "≈ = voraussichtlicher Saldo zum Monatsende." : "")));
        box.getChildren().add(zeile);
        return box;
    }
}
