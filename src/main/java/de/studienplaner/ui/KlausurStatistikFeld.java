package de.studienplaner.ui;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.Sprache;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.KlausurStatistik;
import de.studienplaner.service.Notenspiegel;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Polygon;

import static de.studienplaner.ui.Formularbausteine.abschnittskopf;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Inhalt "Klausur-Statistik" im festen rechten Feld der Klausurübersicht (Zustand 2: eine Zeile ist gewählt).
 * Aufbau wie bei allen Seitenfeldern: Titel, Abschnittsköpfe (KLAUSUR, NOTENSPIEGEL, LERNBILANZ), Inhalt.
 * Hier wird nichts berechnet: Alle Zahlen kommen im fertigen Record KlausurStatistik vom KlausurService.
 */
class KlausurStatistikFeld extends VBox {

    private final Runnable notenspiegelOeffnen;

    /** @param notenspiegelOeffnen öffnet das Versuch-Formular (mit aufgeklapptem Notenspiegel) */
    KlausurStatistikFeld(Runnable notenspiegelOeffnen) {
        super(6);
        this.notenspiegelOeffnen = notenspiegelOeffnen;
        getStyleClass().add(Leerklick.INHALTSFELD);
        setPadding(new Insets(10));
        setStyle("-fx-font-size: 12px;");
        leer();
    }

    private Runnable importOeffner;

    /** Hat der Versuch keinen Termin, steht hier der Hinweis mit Link zum Klausur-Termin-Import. */
    void importOeffnerSetzen(Runnable oeffnen) {
        this.importOeffner = oeffnen;
    }

    /** Ohne gewählten Versuch. */
    void leer() {
        getChildren().setAll(umbruch(Sprache.t("Wähle einen Versuch aus.", "Select an attempt.")));
    }

    void zeigen(KlausurStatistik s, Long versuchId) {
        // Kein Titel: Das Feld beginnt direkt mit dem ersten Abschnittskopf (ohne den 14-px-Abstand darüber).
        VBox erster = abschnittskopf(Sprache.t("Klausur", "Exam"));
        erster.setPadding(new Insets(0, 0, 6, 0));
        getChildren().setAll(erster);
        getChildren().add(umbruch(s.modulName() + " · "
                + (s.datum() == null ? Sprache.t("Kein Termin", "No event") : Datumsformat.datumMitWochentag(s.datum()))));
        getChildren().add(umbruch(s.semesterTermin()));
        if (s.datum() == null && importOeffner != null) {
            getChildren().add(HilfeLink.aktion(de.studienplaner.service.KlausurTerminText.HINWEIS_TERMINE, importOeffner));
        }
        getChildren().add(umbruch(s.versuchText()));

        if (s.ergebnis() == Versuchsergebnis.GEPLANT) {
            getChildren().add(umbruch(Sprache.t("Noch kein Ergebnis.", "No result yet.")));
        } else {
            getChildren().add(abschnittskopf(Sprache.t("Notenspiegel", "Grade distribution")));
            if (!s.hatNotenspiegel()) {
                Hyperlink link = new Hyperlink(AnsichtText.NOTENSPIEGEL_EINTRAGEN);
                link.setPadding(Insets.EMPTY);
                link.setOnAction(event -> notenspiegelOeffnen.run());
                getChildren().addAll(umbruch(Sprache.t("Kein Notenspiegel eingetragen.", "No grade distribution entered.")), link);
            } else {
                notenspiegelZeigen(s);
            }
        }
        // Immer da, auch bei GEPLANT: Platz für die spätere Lernstatistik aus dem Lernplaner.
        getChildren().add(abschnittskopf(Sprache.t("Lernbilanz", "Study balance")));
        lernbilanzZeigen(bilanzQuelle == null ? null : bilanzQuelle.apply(versuchId));
    }

    private java.util.function.Function<Long, de.studienplaner.service.LernbilanzPanel> bilanzQuelle;
    private Runnable lernplanOeffner;

    /** Woher die Lernbilanz kommt (nur der Dienst rechnet) und wohin der Link "Zum Lern-Planer" führt. */
    void lernbilanzSetzen(java.util.function.Function<Long, de.studienplaner.service.LernbilanzPanel> quelle, Runnable lernplanOeffnen,
                          java.util.function.Consumer<de.studienplaner.service.LernplanService.BestandenImPlan> ausPlanNehmen) {
        this.bilanzQuelle = quelle;
        this.lernplanOeffner = lernplanOeffnen;
        this.ausPlanNehmen = ausPlanNehmen;
    }

    private java.util.function.Consumer<de.studienplaner.service.LernplanService.BestandenImPlan> ausPlanNehmen;

    private void lernbilanzZeigen(de.studienplaner.service.LernbilanzPanel p) {
        if (p == null || p.zustand() == de.studienplaner.service.LernbilanzPanel.Zustand.KEIN_PLAN) {
            Label text = umbruch(de.studienplaner.service.LernbilanzText.PANEL_KEIN_PLAN);
            text.getStyleClass().add("materialplan-hinweis");
            getChildren().add(text);
            if (lernplanOeffner != null) {
                getChildren().add(HilfeLink.aktion(de.studienplaner.service.LernbilanzText.PANEL_LINK, lernplanOeffner));
            }
            return;
        }
        if (p.zustand() == de.studienplaner.service.LernbilanzPanel.Zustand.BESTANDEN) {
            Label warnung = umbruch("⚠ " + de.studienplaner.service.LernbilanzText.PANEL_BESTANDEN);
            warnung.getStyleClass().add("lern-ueberfaellig"); // orange, mit ⚠ (nie nur Farbe)
            getChildren().add(warnung);
            if (p.imPlan() != null && ausPlanNehmen != null) {
                javafx.scene.control.Button knopf = new javafx.scene.control.Button(de.studienplaner.service.LernbilanzText.AUS_PLAN_NEHMEN);
                knopf.setOnAction(event -> {
                    ausPlanNehmen.accept(p.imPlan());
                    getChildren().remove(knopf);
                    Statusband.zeigen(MeldungBox.Typ.ERFOLG, de.studienplaner.service.LernbilanzText.AUS_PLAN_GENOMMEN);
                });
                getChildren().add(knopf);
            }
            return;
        }
        getChildren().add(umbruch(de.studienplaner.service.LernbilanzText.zeile1(p.bilanz())));
        javafx.scene.layout.GridPane tabelle = new javafx.scene.layout.GridPane();
        tabelle.setHgap(10);
        tabelle.setVgap(2);
        int zeile = 0;
        for (de.studienplaner.service.LernbilanzText.Stufenzeile s : de.studienplaner.service.LernbilanzText.tabelle(p.bilanz())) {
            tabelle.addRow(zeile++, new Label(s.name()), new Label(s.ziel()), new Label(s.prozent()));
        }
        getChildren().add(tabelle);
        de.studienplaner.service.LernbilanzText.weitereZeilen(p).forEach(t -> getChildren().add(umbruch(t)));
    }

    private void notenspiegelZeigen(KlausurStatistik s) {
        getChildren().add(umbruch(Sprache.t("Teilnehmer: ", "Participants: ") + s.teilnehmer()));
        getChildren().add(umbruch(Sprache.t("Bestanden: ", "Passed: ") + s.bestanden() + " (" + s.bestandenProzent() + " %)"));
        getChildren().add(umbruch(Sprache.t("Durchgefallen: ", "Failed: ") + s.durchgefallen() + " (" + s.durchgefallenProzent() + " %)"));
        getChildren().add(umbruch(Sprache.t("Ø Note (alle): ", "Avg. grade (all): ") + zwei(s.durchschnittAlle())));
        getChildren().add(umbruch(Sprache.t("Ø Note (Bestandene): ", "Avg. grade (passed): ") + zwei(s.durchschnittBestandene())));
        Label eigene = umbruch(Sprache.t("Deine Note: ", "Your grade: ") + s.eigeneNote());
        eigene.setStyle("-fx-font-weight: bold;");
        getChildren().add(eigene);
        // Nur bei bestanden mit Note; bei nicht bestanden und bei B steht nichts über Top oder besser als.
        if (s.topProzent() != null && s.besserAlsProzent() != null) {
            getChildren().addAll(
                    Formularbausteine.erklaert(umbruch(Sprache.t("Unter den Bestandenen: Top ", "Among those who passed: top ") + s.topProzent() + " %"),
                            Sprache.t("Gezählt werden nur die Bestandenen.", "Only those who passed are counted.")),
                    Formularbausteine.erklaert(umbruch(Sprache.t("Von allen Teilnehmern warst du besser als ", "Of all participants you did better than ") + s.besserAlsProzent() + " %"),
                            Sprache.t("Gezählt werden alle Teilnehmer, auch die Durchgefallenen.", "All participants are counted, including those who failed.")));
        }
        getChildren().add(diagramm(s));
        Label grundlage = umbruch(Sprache.t("Grundlage: veröffentlichter Notenspiegel (nur Teilnehmer mit Note).", "Basis: published grade distribution (only participants with a grade)."));
        grundlage.setStyle(Formularbausteine.GRAUER_TEXT);
        getChildren().add(grundlage);
    }

    private static String zwei(java.math.BigDecimal wert) {
        return wert == null ? "–" : Notenformat.formatierenZweiStellen(wert);
    }

    /**
     * Kleines Balkendiagramm der Notenverteilung (11 Balken von 1,0 bis 5,0, einfache Rechtecke): Die Höhe richtet
     * sich nach der Anzahl, deine Note ist blau mit einem kleinen blauen Pfeil (▼) darüber, die 5,0 rötlich, alle
     * anderen grau. Oben sind 10 px für den Pfeil reserviert. Tooltip: "2,0: 31 Teilnehmer".
     */
    private static HBox diagramm(KlausurStatistik s) {
        int max = Math.max(1, Notenspiegel.NOTEN.stream().mapToInt(n -> anzahl(s, n)).max().orElse(1));
        HBox reihe = new HBox(3);
        reihe.setPadding(new Insets(6, 0, 0, 0));
        for (String stufe : Notenspiegel.NOTEN) {
            int anzahl = anzahl(s, stufe);
            boolean eigene = stufe.equals(s.eigeneStufe());
            Region balken = new Region();
            balken.setPrefWidth(20);
            balken.setMinWidth(20);
            balken.setMaxWidth(20);
            double hoehe = anzahl == 0 ? 1 : Math.max(2, 56.0 * anzahl / max);
            balken.setPrefHeight(hoehe);
            balken.setMinHeight(hoehe);
            balken.setMaxHeight(hoehe);
            String farbe = eigene ? "-token-akzent" : stufe.equals("5,0") ? "-token-fehler" : "-token-hover";
            balken.setStyle("-fx-background-color: " + farbe + ";");
            // Pfeil über dem Balken der eigenen Note; sonst bleibt der Platz (10 px) frei.
            StackPane pfeilPlatz = new StackPane();
            pfeilPlatz.setMinHeight(10);
            pfeilPlatz.setPrefHeight(10);
            pfeilPlatz.setMaxHeight(10);
            if (eigene) {
                Polygon pfeil = new Polygon(0.0, 0.0, 8.0, 0.0, 4.0, 7.0);
                pfeil.setFill(Tokenfarbe.von("-token-aktiv-text")); // Runde 10: Akzent auf dunkel
                pfeilPlatz.getChildren().add(pfeil);
            }
            Label name = new Label(stufe);
            name.setStyle("-fx-font-size: 9px;");
            name.setMinWidth(20);
            name.setAlignment(Pos.CENTER);
            VBox saeule = new VBox(2, pfeilPlatz, balken, name);
            saeule.setAlignment(Pos.BOTTOM_CENTER);
            saeule.setMinHeight(84);
            saeule.setPrefHeight(84);
            Tooltip.install(saeule, TooltipFabrik.geteilt(stufe + ": " + anzahl + Sprache.t(" Teilnehmer", " participants")));
            reihe.getChildren().add(saeule);
        }
        return reihe;
    }

    private static int anzahl(KlausurStatistik s, String stufe) {
        Integer n = s.verteilung() == null ? null : s.verteilung().get(stufe);
        return n == null ? 0 : n;
    }

    private static Label umbruch(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        return label;
    }
}
