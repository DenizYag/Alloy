package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.PreisPrognose;
import de.studienplaner.service.WunschService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Wishlist (Lifestyle › Finanzen, nach Vermögensaufbau). Runde 10 (Teil 5): man fügt nur einen Link ein; Name und Preis liest die App im
 * Hintergrund (täglich, {@link WunschService#abrufFaellige}). Links die Artikel (Name per Klick umbenennbar, Preis, ▲/▼ seit einer Woche, Stand
 * des Abrufs), rechts für den gewählten Artikel Verlauf, Tief/Schnitt/Hoch (erst mit genug Daten), Prognose und die Sparrate. Die Seite rechnet
 * nichts.
 */
final class WishlistAnsicht extends BorderPane {

    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final WunschService dienst;
    private final Long profilId;
    private final VBox liste = new VBox(6);
    private final VBox rechts = new VBox(10);
    final TextField link = new TextField();
    private final Formularbausteine.GrundKnopf hinzufuegen;
    private final Label zuletzt = Formularbausteine.grauerText("");
    /** Runde 10 (Prüfung 22.11.): alle Preise jetzt neu lesen. */
    final Button aktualisieren = new Button(Symbole.AKTUALISIEREN + Sprache.t(" Aktualisieren", " Refresh"));
    private Long gewaehlt;

    WishlistAnsicht(WunschService dienst, Long profilId) {
        this.dienst = dienst;
        this.profilId = profilId;
        setPadding(new Insets(15));
        Button knopf = new Button(Symbole.HINZUFUEGEN + Sprache.t(" Hinzufügen", " Add"));
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> hinzufuegen());
        hinzufuegen = new Formularbausteine.GrundKnopf(knopf);
        link.setPromptText(Sprache.t("Link einfügen, z. B. von einer Shop-Seite", "Paste a link, e.g. from a shop page"));
        Formularbausteine.feldBreite(link, Formularbausteine.Feldbreite.LANG);
        link.textProperty().addListener((o, a, b) -> pruefen());
        link.setOnAction(e -> hinzufuegen());
        HBox eingabe = new HBox(8, link, hinzufuegen);
        eingabe.setAlignment(Pos.CENTER_LEFT);
        ScrollPane rollen = new ScrollPane(liste);
        rollen.setFitToWidth(true);
        rollen.getStyleClass().add("edge-to-edge");
        VBox.setVgrow(rollen, Priority.ALWAYS);
        aktualisieren.setTooltip(TooltipFabrik.neu(Sprache.t("Liest Name und Preis aller Artikel jetzt neu von den Shop-Seiten.", "Reads the name and price of all items again from the shop pages now.")));
        aktualisieren.setOnAction(e -> alleLesen());
        Region fussLuecke = new Region();
        HBox.setHgrow(fussLuecke, Priority.ALWAYS);
        HBox fuss = new HBox(8, zuletzt, fussLuecke, aktualisieren);
        fuss.setAlignment(Pos.CENTER_LEFT);
        VBox links = new VBox(10, LebenBausteine.kopf("Wishlist", Formularbausteine.grauerText(Sprache.t("Link einfügen, den Rest liest die App.", "Paste a link, the app reads the rest."))),
                eingabe, rollen, fuss);
        setCenter(links);
        rechts.setPrefWidth(LebenBausteine.RECHTS_BREITE + 80);
        rechts.setMinWidth(LebenBausteine.RECHTS_BREITE + 80);
        setRight(rechts);
        BorderPane.setMargin(rechts, new Insets(0, 0, 0, 16));
        neuLaden();
        pruefen();
    }

    private void pruefen() {
        hinzufuegen.setFehler(link.getText().isBlank() ? Sprache.t("Füg zuerst einen Link ein.", "Paste a link first.") : null);
    }

    boolean hinzufuegen() {
        if (hinzufuegen.fehler() != null) {
            FehlerKonzept.amKnopf(hinzufuegen.fehler(), hinzufuegen);
            return false;
        }
        Long id;
        try {
            id = dienst.anlegen(profilId, link.getText());
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(link, falsch.getMessage(), hinzufuegen);
            return false;
        }
        link.clear();
        gewaehlt = id;
        lesen(id);
        neuLaden();
        return true;
    }

    /** Liest Name und Preis im Hintergrund (nie im FX-Thread); die Zeile zeigt solange „Wird gelesen“. */
    private void lesen(Long id) {
        if (!dienst.abrufErlaubt(profilId)) {
            return;
        }
        HintergrundArbeit.starten(HintergrundArbeit.THREAD, () -> dienst.preisAbrufen(profilId, id), p -> neuLaden(), f -> neuLaden());
        Platform.runLater(this::neuLaden);
    }

    /** Alle Artikel im Hintergrund neu lesen; die Meldung nennt nur die Anzahl (keine Preise, keine Adressen). */
    private void alleLesen() {
        aktualisieren.setDisable(true);
        long mitLink = dienst.liste(profilId).stream().filter(z -> z.link() != null).count();
        HintergrundArbeit.starten(HintergrundArbeit.THREAD, () -> dienst.alleAbrufen(profilId), n -> {
            aktualisieren.setDisable(false);
            Statusband.zeigen(n == mitLink ? MeldungBox.Typ.ERFOLG : MeldungBox.Typ.HINWEIS, Sprache.englisch() ? "Prices read: " + n + " of " + mitLink + "." : "Preise gelesen: " + n + " von " + mitLink + ".");
            neuLaden();
        }, f -> {
            aktualisieren.setDisable(false);
            neuLaden();
        });
        Platform.runLater(this::neuLaden);
    }

    void neuLaden() {
        List<WunschService.Zeile> zeilen = dienst.liste(profilId);
        liste.getChildren().clear();
        if (zeilen.isEmpty()) {
            liste.getChildren().add(Formularbausteine.grauerText(Sprache.t("Noch nichts auf der Liste. Füg oben den Link zu deinem ersten Wunsch ein.", "Nothing on the list yet. Paste the link to your first wish above.")));
        }
        for (WunschService.Zeile z : zeilen) {
            liste.getChildren().add(zeile(z));
        }
        if (gewaehlt == null && !zeilen.isEmpty()) {
            gewaehlt = zeilen.get(0).id();
        }
        zeilen.stream().filter(z -> z.id().equals(gewaehlt)).findFirst().ifPresentOrElse(this::detail, () -> rechts.getChildren().clear());
        aktualisieren.setDisable(!dienst.abrufErlaubt(profilId) || zeilen.stream().noneMatch(z -> z.link() != null));
        zuletzt.setText(!dienst.abrufErlaubt(profilId) ? Sprache.t("Preise abrufen ist aus (Einstellungen › Allgemein).", "Fetching prices is off (Settings › General).")
                : dienst.zuletztAbgerufen(profilId).map(t -> Sprache.t("Zuletzt abgerufen: ", "Last fetched: ") + ZEIT.format(t)).orElse(""));
    }

    private VBox zeile(WunschService.Zeile z) {
        UmbenennEtikett name = new UmbenennEtikett(z.name(), null, neu -> {
            dienst.umbenennen(profilId, z.id(), neu);
            neuLaden();
        });
        name.getStyleClass().add("leben-wert");
        Label preis = new Label(z.preis() == null ? "" : LebenRechnung.euro(z.preis(), false));
        preis.getStyleClass().add("leben-wert");
        preis.setMinWidth(Region.USE_PREF_SIZE);
        Label woche = new Label(wocheText(z.seitWoche()));
        woche.getStyleClass().add(z.seitWoche() == null || z.seitWoche().signum() == 0 ? "optionen-erklaerung"
                : z.seitWoche().signum() < 0 ? "wunsch-billiger" : "wunsch-teurer");
        if (z.seitWoche() != null) {
            woche.setTooltip(TooltipFabrik.neu(Sprache.t("Seit einer Woche", "For a week")));
        }
        Region l = new Region();
        HBox.setHgrow(l, Priority.ALWAYS);
        Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, Sprache.t("Löschen", "Delete"), Formularbausteine.SYMBOL_ROT);
        weg.setOnAction(e -> {
            if (Formularbausteine.loeschen(de.studienplaner.service.RueckfrageText.artikelLoeschen(z.name()))) {
                dienst.loeschen(profilId, z.id());
                gewaehlt = null;
                neuLaden();
            }
        });
        HBox kopf = new HBox(8, name, l, woche, preis, weg);
        kopf.setAlignment(Pos.CENTER_LEFT);
        Label stand = new Label(z.abrufText());
        stand.setWrapText(true);
        stand.getStyleClass().add("optionen-erklaerung");
        VBox box = new VBox(2, kopf, stand);
        box.getStyleClass().addAll("wunsch-zeile", z.id().equals(gewaehlt) ? "wunsch-zeile-gewaehlt" : "wunsch-zeile-ruhe");
        box.setOnMouseClicked(e -> {
            gewaehlt = z.id();
            neuLaden();
        });
        return box;
    }

    /** ▲/▼ mit Betrag seit einer Woche (nie nur Farbe). */
    static String wocheText(BigDecimal diff) {
        if (diff == null || diff.signum() == 0) {
            return "";
        }
        return (diff.signum() < 0 ? "▼ " : "▲ ") + LebenRechnung.euro(diff.abs(), false);
    }

    /** Rechts: Verlauf (Punkte, heute markiert), Tief/Schnitt/Hoch erst mit genug Daten, Prognose, Sparrate, Kalender-Vorschlag. */
    private void detail(WunschService.Zeile z) {
        rechts.getChildren().clear();
        rechts.getChildren().add(Formularbausteine.abschnittskopf(z.name()));
        if (z.verlauf().size() >= 2) {
            Map<LocalDate, Double> punkte = new LinkedHashMap<>();
            z.verlauf().forEach(p -> punkte.put(p.datum(), p.preis().doubleValue()));
            Map<String, Map<LocalDate, Double>> linien = new LinkedHashMap<>();
            linien.put("Preis", punkte);
            javafx.scene.chart.LineChart<Number, Number> diagramm = LebenBausteine.linien("€", linien, true);
            diagramm.setLegendVisible(false);
            diagramm.setPrefHeight(220);
            LocalDate heute = z.verlauf().get(z.verlauf().size() - 1).datum();
            JetztMarke.zeitraum(diagramm, heute, heute);
            rechts.getChildren().add(diagramm);
        }
        z.prognose().ifPresentOrElse(p -> {
            if (p.genugDaten()) {
                rechts.getChildren().add(Formularbausteine.grauerText((Sprache.englisch() ? "Low " : "Tief ") + LebenRechnung.euro(p.tief(), false)
                        + (Sprache.englisch() ? " · Average " : " · Schnitt ") + LebenRechnung.euro(p.schnitt(), false)
                        + (Sprache.englisch() ? " · High " : " · Hoch ") + LebenRechnung.euro(p.hoch(), false) + " (" + PreisPrognose.TAGE
                        + Sprache.t(" Tage)", " days)")));
            } else {
                rechts.getChildren().add(Formularbausteine.grauerText(Sprache.t("Preis heute ", "Price today ") + LebenRechnung.euro(p.aktuell(), false)
                        + Sprache.t(". Der Verlauf erscheint nach ein paar Tagen.", ". The history appears after a few days.")));
            }
            Label satz = new Label(p.satz());
            satz.setWrapText(true);
            satz.getStyleClass().addAll("lauf-antwort", p.guterPreis() ? "lauf-antwort-gut" : "lauf-antwort-info");
            rechts.getChildren().add(satz);
            if (p.guterPreis()) {
                Button aufgabe = new Button(AnsichtText.ALS_AUFGABE_IN_DEN_KALENDER);
                aufgabe.setOnAction(e -> {
                    dienst.alsAufgabe(profilId, z.id());
                    Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.englisch() ? "Task “Buy: " + z.name() + "” is in the calendar." : "Aufgabe „Kaufen: " + z.name() + "“ im Kalender.");
                });
                rechts.getChildren().add(aufgabe);
            }
        }, () -> rechts.getChildren().add(Formularbausteine.grauerText(z.abrufText().isEmpty() ? Sprache.t("Noch kein Preis.", "No price yet.") : z.abrufText())));
        rechts.getChildren().add(handPreis(z.id()));
        if (z.plan() != null) {
            Label plan = new Label((z.plan().passt() ? "" : Symbole.WARNUNG + " ") + z.plan().satz());
            plan.setWrapText(true);
            plan.getStyleClass().add(z.plan().passt() ? "optionen-erklaerung" : "hinweis-warnung");
            rechts.getChildren().add(plan);
        }
    }

    /** Preis von Hand für heute, wenn der Shop ihn nicht automatisch hergibt (auch aus der Zwischenablage eingefügt, z. B. „47,99 €“). */
    private VBox handPreis(Long id) {
        TextField feld = new TextField();
        feld.setPromptText(Sprache.t("z. B. 47,99", "e.g. 47.99"));
        Formularbausteine.feldBreite(feld, Formularbausteine.Feldbreite.KURZ);
        Button knopf = new Button(AnsichtText.PREIS_EINTRAGEN);
        Formularbausteine.GrundKnopf eintragen = new Formularbausteine.GrundKnopf(knopf);
        eintragen.setFehler(Sprache.t("Gib zuerst einen Preis ein.", "Enter a price first."));
        feld.textProperty().addListener((o, a, b) -> eintragen.setFehler(b.isBlank() ? Sprache.t("Gib zuerst einen Preis ein.", "Enter a price first.") : null));
        Runnable speichern = () -> {
            if (eintragen.fehler() != null) {
                FehlerKonzept.amKnopf(eintragen.fehler(), eintragen);
                return;
            }
            try {
                dienst.preisVonHand(profilId, id, feld.getText());
            } catch (IllegalArgumentException falsch) {
                FehlerKonzept.amFeld(feld, falsch.getMessage(), eintragen);
                return;
            }
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.t("Preis für heute eingetragen.", "Price for today saved."));
            neuLaden();
        };
        knopf.setOnAction(e -> speichern.run());
        feld.setOnAction(e -> speichern.run());
        handPreisFeld = feld;
        HBox zeile = new HBox(8, feld, eintragen);
        zeile.setAlignment(Pos.CENTER_LEFT);
        return new VBox(4, Formularbausteine.erklaert(new Label(AnsichtText.PREIS_VON_HAND),
                "Für heute, wenn der Shop den Preis nicht automatisch hergibt. Du kannst ihn auch von der Shop-Seite kopieren und hier einfügen."),
                zeile);
    }

    /** Das Feld „Preis von Hand“ des gewählten Artikels (nur für Tests). */
    TextField handPreisFeld;

    VBox listeFuerTest() {
        return liste;
    }

    VBox rechtsFuerTest() {
        return rechts;
    }
}
