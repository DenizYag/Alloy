package de.studienplaner.ui;

import de.studienplaner.service.KarteikartenService;
import de.studienplaner.service.KarteikartenText;
import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.LernzeitText;
import de.studienplaner.service.ModulZeile;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.geometry.Insets;
import javafx.geometry.Pos;

import java.util.List;

/**
 * Die Seite Lern-Planer mit Reitern: "Pläne" (die bisherige Seite, {@link LernplanAnsicht}), "Heute" ({@link LernplanHeuteAnsicht}: Fortschritt,
 * Überfälliges, Nachholen) und Runde 15 "Karteikarten" ({@link KarteikartenAnsicht}). Der Reiter "Heute" lädt beim Öffnen neu. Rechts neben den
 * Reitern steht ein kleiner Link, solange Karteikarten heute fällig sind. Hier steht nur der Wechsel.
 */
final class LernplanSeite extends BorderPane implements Verlassbar {

    private final ReiterLeiste reiter;
    private final KarteikartenAnsicht karten;
    private final LernzeitAnsicht lernzeit;
    private final KarteikartenService kartenDienst;
    private final Long profilId;
    private final Hyperlink faelligLink = new Hyperlink();

    LernplanSeite(Node plaene, LernplanHeuteAnsicht heute, KarteikartenService kartenDienst, Long profilId, List<ModulZeile> module) {
        this.kartenDienst = kartenDienst;
        this.profilId = profilId;
        karten = new KarteikartenAnsicht(kartenDienst, profilId, module, this::hinweisAuffrischen);
        lernzeit = new LernzeitAnsicht(() -> kartenDienst.lernzeitAuswertung(profilId));
        List<Node> seiten = List.of(plaene, heute, karten, lernzeit);
        reiter = new ReiterLeiste(index -> {
            if (index == 1) {
                heute.neuLaden();
            }
            if (index == 2) {
                karten.laden();
            }
            if (index == 3) {
                lernzeit.laden();
            }
            setCenter(seiten.get(index));
        }, LernHeuteText.REITER_PLAENE, LernHeuteText.REITER_HEUTE, KarteikartenText.REITER, LernzeitText.REITER);
        faelligLink.setOnAction(e -> reiter.waehlen(2));
        faelligLink.setTooltip(TooltipFabrik.geteilt(KarteikartenText.ERKLAERUNG));
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox zeile = new HBox(10, reiter, abstand, faelligLink);
        zeile.setAlignment(Pos.CENTER_LEFT);
        VBox kopf = new VBox(zeile);
        kopf.setPadding(new Insets(15, 15, 0, 15));
        setTop(kopf);
        setCenter(plaene);
        hinweisAuffrischen();
    }

    /** Der Link „n Karteikarten heute fällig ›“; ohne fällige Karte unsichtbar. */
    private void hinweisAuffrischen() {
        int anzahl = kartenDienst.anzahlFaellig(profilId);
        faelligLink.setText(KarteikartenText.faelligLink(anzahl));
        Formularbausteine.sichtbar(faelligLink, anzahl > 0);
    }

    @Override
    public boolean verlassenErlaubt() {
        return karten.verlassenErlaubt();
    }

    ReiterLeiste reiterFuerTest() {
        return reiter;
    }

    KarteikartenAnsicht kartenFuerTest() {
        return karten;
    }

    Hyperlink faelligLinkFuerTest() {
        return faelligLink;
    }
}
