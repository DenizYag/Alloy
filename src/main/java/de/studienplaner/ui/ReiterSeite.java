package de.studienplaner.ui;

import de.studienplaner.service.Navigationsziel;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Eine Seite mit Reitern (Lifestyle, Sport, Gewicht, Finanzen). Jeder Reiter wird beim Wählen frisch gebaut (immer aktuelle Daten); der Wechsel
 * fragt bei ungespeicherten Eingaben wie jedes Verlassen, abgebrochen bleibt der alte Reiter. Der Reiter meldet seine Seite, damit die Tipps
 * dazu passen; ein Unterreiter meldet nach seinem Oberreiter und gewinnt so.
 */
final class ReiterSeite extends BorderPane implements Verlassbar {

    /** Ein Reiter: Titel, die Seite für Tipps und Links, und wie sein Inhalt gebaut wird. */
    record Reiter(String titel, Navigationsziel ziel, Supplier<Node> bauen) {
    }

    private final List<Reiter> reiter;
    private final Consumer<Navigationsziel> gewechselt;
    private final ReiterLeiste leiste;
    private int gezeigt = -1;
    private Node inhalt;

    /**
     * @param start      der Reiter, der zuerst gezeigt wird
     * @param gewechselt bekommt die Seite des gezeigten Reiters (Tipps)
     */
    ReiterSeite(List<Reiter> reiter, int start, Consumer<Navigationsziel> gewechselt) {
        this(reiter, start, gewechselt, false);
    }

    /** @param unter Unterreiter in einer anderen Reiter-Seite: ohne Abstand oben (der Oberreiter hat ihn schon) */
    ReiterSeite(List<Reiter> reiter, int start, Consumer<Navigationsziel> gewechselt, boolean unter) {
        this.reiter = List.copyOf(reiter);
        this.gewechselt = gewechselt;
        leiste = new ReiterLeiste(index -> {
            if (index == gezeigt) {
                return;
            }
            if (!verlassenErlaubt()) {
                int alt = gezeigt;
                Platform.runLater(() -> waehlen(alt)); // die Rückfrage wurde abgebrochen: der alte Reiter bleibt gewählt
                return;
            }
            zeigen(index);
        }, reiter.stream().map(Reiter::titel).toArray(String[]::new));
        leiste.getStyleClass().add("seiten-reiter");
        VBox kopf = new VBox(leiste);
        kopf.setPadding(new Insets(unter ? 4 : 15, 15, 0, 15));
        if (unter) {
            leiste.getStyleClass().add("unter-reiter");
        }
        setTop(kopf);
        int erster = Math.max(0, Math.min(start, reiter.size() - 1));
        if (erster == 0) {
            zeigen(0);
        } else {
            leiste.waehlen(erster); // löst zeigen aus
        }
    }

    private void zeigen(int index) {
        gezeigt = index;
        Reiter r = reiter.get(index);
        gewechselt.accept(r.ziel()); // zuerst: ein Unterreiter im Inhalt meldet danach seine eigene Seite
        inhalt = r.bauen().get();
        setCenter(inhalt);
    }

    void waehlen(int index) {
        leiste.waehlen(index);
    }

    int gezeigt() {
        return gezeigt;
    }

    Node inhalt() {
        return inhalt;
    }

    @Override
    public boolean verlassenErlaubt() {
        return !(inhalt instanceof Verlassbar v) || v.verlassenErlaubt();
    }

    ReiterLeiste reiterFuerTest() {
        return leiste;
    }
}
