package de.studienplaner.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/**
 * Rechte Spalte mit einem Formular zum Aufklappen (Runde 5): oben ein Knopf „＋ Satz eintragen“; zu ist das Formular unsichtbar und die
 * Abschnitte darunter (z. B. Trainingstage, Sätze) haben den ganzen Platz. Offen steht das Formular unter dem Knopf, die Abschnitte sind auf
 * ihren Titel zugeklappt. Jeder Abschnitt lässt sich auch einzeln mit einem Klick auf den Titel auf- und zuklappen.
 */
final class Klappspalte extends VBox {

    private final Button knopf;
    private final String knopfText;
    private final Node formular;
    private final List<Abschnitt> abschnitte = new ArrayList<>();
    private boolean offen;

    Klappspalte(String knopfText, Node formular) {
        super(8);
        this.knopfText = knopfText;
        this.formular = formular;
        knopf = new Button();
        knopf.getStyleClass().add("klapp-knopf");
        knopf.setMaxWidth(Double.MAX_VALUE);
        knopf.setOnAction(e -> setOffen(!offen));
        getChildren().addAll(knopf, formular);
        setOffen(false);
    }

    /** Ein Abschnitt unter dem Formular; {@code wachsen}: bekommt die freie Höhe (Liste, Tabelle). */
    Abschnitt abschnitt(String titel, Node inhalt, boolean wachsen) {
        Abschnitt a = new Abschnitt(titel, inhalt, wachsen);
        abschnitte.add(a);
        getChildren().add(a);
        a.setAuf(!offen);
        return a;
    }

    boolean istOffen() {
        return offen;
    }

    /** Öffnet oder schließt das Formular; die Abschnitte klappen gegenläufig. */
    void setOffen(boolean offen) {
        this.offen = offen;
        knopf.setText((offen ? "−  " : "＋  ") + knopfText);
        Formularbausteine.sichtbar(formular, offen);
        abschnitte.forEach(a -> a.setAuf(!offen));
    }

    /** Ein Abschnitt mit Titel zum Klicken (▾ auf, ▸ zu) und Inhalt. */
    static final class Abschnitt extends VBox {
        private final Label titel = new Label();
        private String text;
        private final Node inhalt;
        private final boolean wachsen;
        private boolean auf = true;

        private Abschnitt(String text, Node inhalt, boolean wachsen) {
            super(4);
            this.text = text;
            this.inhalt = inhalt;
            this.wachsen = wachsen;
            titel.getStyleClass().add("klapp-titel");
            Region linie = new Region();
            linie.setMinHeight(1);
            linie.setPrefHeight(1);
            linie.setMaxHeight(1);
            linie.getStyleClass().add("abschnittskopf-linie");
            HBox.setHgrow(linie, Priority.ALWAYS);
            HBox kopf = new HBox(8, titel, linie);
            kopf.setAlignment(Pos.CENTER_LEFT);
            kopf.getStyleClass().add("klapp-kopf");
            kopf.setOnMouseClicked(e -> setAuf(!auf));
            getChildren().addAll(kopf, inhalt);
            if (inhalt instanceof Region r) {
                VBox.setVgrow(r, wachsen ? Priority.ALWAYS : Priority.NEVER);
            }
        }

        void setAuf(boolean auf) {
            this.auf = auf;
            titel.setText((auf ? "▾ " : "▸ ") + text.toUpperCase(java.util.Locale.GERMAN));
            Formularbausteine.sichtbar(inhalt, auf);
            VBox.setVgrow(this, auf && wachsen ? Priority.ALWAYS : Priority.NEVER);
        }

        /** Neuer Titel (z. B. „Sätze am 19.11.2026“). */
        void setTitel(String neu) {
            text = neu;
            setAuf(auf);
        }

        boolean istAuf() {
            return auf;
        }
    }
}
